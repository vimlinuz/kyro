"""Time isolated Kyro launches on an unlocked test phone after dismissing setup."""

import argparse
import json
import re
import statistics
import sys
import time

from performance import PKG, shell

PACKAGE = PKG + ".startup"
COMPONENT = PACKAGE + "/" + PKG + ".MainActivity"


def elapsed(output, mode):
    if f"LaunchState: {mode}" not in output or "Status: ok" not in output:
        raise RuntimeError(f"Expected {mode} launch, got {output}")
    return int(re.search(r"TotalTime: (\d+)", output)[1])


def launch(mode):
    flags = {
        "COLD": ["-S"],
        "WARM": ["-f", "0x10008000"],
        "HOT": [],
    }
    # Samsung sometimes returns UNKNOWN with no TotalTime on task reuse.
    for attempt in range(3):
        shell("input", "keyevent", "HOME")
        time.sleep(1)
        output = shell("am", "start", "-W", *flags[mode], "-n", COMPONENT)
        if "LaunchState: UNKNOWN" not in output or attempt == 2:
            break
        print(f"Retrying unclassified {mode} launch", file=sys.stderr)
        time.sleep(2)
    duration = elapsed(output, mode)
    time.sleep(2)
    return duration


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--cycles", type=int, default=10)
    args = parser.parse_args()
    if args.cycles < 1:
        parser.error("cycles must be positive")
    result = shell(
        "am",
        "broadcast",
        "-a",
        "androidx.profileinstaller.action.INSTALL_PROFILE",
        "-n",
        PACKAGE + "/androidx.profileinstaller.ProfileInstallReceiver",
    )
    if not re.search(r"result=1\b", result):
        raise RuntimeError(result)
    shell("am", "force-stop", PACKAGE)
    shell("cmd", "package", "compile", "-f", "-m", "speed-profile", PACKAGE)
    if "status=speed-profile" not in shell("dumpsys", "package", PACKAGE):
        raise RuntimeError("ART did not compile the installed profile")
    samples = {mode: [] for mode in ("COLD", "WARM", "HOT")}
    for _ in range(args.cycles):
        for mode, runs in samples.items():
            runs.append(launch(mode))
    print(
        json.dumps(
            {
                m: {"ms": r, "median_ms": statistics.median(r)}
                for m, r in samples.items()
            },
            indent=2,
        )
    )
