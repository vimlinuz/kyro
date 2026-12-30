"""Exercise a configured Kyro phone without resetting device-wide battery history."""

import argparse
import json
import re
import subprocess
import time
from pathlib import Path

PKG = "io.github.vimlinuz.kyro"


def shell(*args):
    return subprocess.check_output(
        ["adb", "shell", *map(str, args)], text=True, timeout=45
    )


def foreground():
    if not re.search(
        r"mCurrentFocus=.*" + re.escape(PKG) + r"/", shell("dumpsys", "window")
    ):
        raise RuntimeError("Unlock the phone and keep Kyro in front")


def gesture(*args):
    foreground()
    shell("input", *args)
    time.sleep(0.75)


def home():
    shell("am", "start", "-W", "-n", PKG + "/io.github.vimlinuz.kyro.MainActivity")
    time.sleep(1)
    foreground()


def battery():
    uid = re.search(
        r"uid:(\d+)", shell("pm", "list", "packages", "--user", "current", "-U", PKG)
    )[1]
    stats = shell("dumpsys", "batterystats", "--charged", PKG)
    label = f"u{int(uid) // 100000}a{int(uid) % 100000 - 10000}"
    power = re.search(r"Uid " + label + r":\s+([\d.]+)", stats, re.IGNORECASE)
    return {
        "uid": uid,
        "estimated_mAh": float(power[1]) if power else None,
        "charging": "powered: true" in shell("dumpsys", "battery"),
    }


def measure(name, actions, count):
    shell("dumpsys", "gfxinfo", PKG, "reset")
    for _ in range(count):
        for action in actions:
            gesture(*action)
    data = shell("dumpsys", "gfxinfo", PKG)

    def read(key):
        return int(re.search(key + r": (\d+)", data)[1])

    frames = read("Total frames rendered")
    if not frames:
        raise RuntimeError("No frames recorded")
    result = {
        "scenario": name,
        "frames": frames,
        "missed": read("Janky frames"),
        "p95_ms": read("95th percentile"),
    }
    print(json.dumps(result), flush=True)


def profile(startup=False):
    shell(
        "am",
        "broadcast",
        "-a",
        "androidx.profileinstaller.action.SAVE_PROFILE",
        "-n",
        PKG + "/androidx.profileinstaller.ProfileInstallReceiver",
    )
    time.sleep(3)
    shell("pm", "dump-profiles", "--dump-classes-and-methods", PKG)
    raw = shell("cat", f"/data/misc/profman/{PKG}-primary.prof.txt")
    rules = sorted(
        {
            line.split("+")[0]
            for line in raw.splitlines()
            if re.match(r"^[HSP]*Lio/github/vimlinuz/kyro/", line)
            and "$$ExternalSynthetic" not in line
        }
    )
    if startup:
        if not all(
            any(method in rule for rule in rules)
            for method in ("MainActivity;->onCreate(", "HomeKt;->Clock(")
        ):
            raise RuntimeError(
                "Missing startup methods. Use the unminified collection build."
            )
        if any(
            "DrawerKt;->Drawer(" in rule or "SearchKt;->Search(" in rule
            for rule in rules
        ):
            raise RuntimeError(
                "Startup capture includes navigation. Reset the collection profile."
            )
        Path("app/src/main/baselineProfiles/startup-prof.txt").write_text(
            "\n".join(rules) + "\n"
        )
        print(len(rules), "Kyro startup rules")
        return
    if not any("DrawerKt;->Drawer(" in rule for rule in rules) or not any(
        "SearchKt;->Search(" in rule for rule in rules
    ):
        raise RuntimeError(
            "Missing application methods. Install the unminified collection build and check gestures."
        )
    Path("app/src/main/baseline-prof.txt").write_text("\n".join(rules) + "\n")
    print(len(rules), "Kyro profile rules")


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--isolated", action="store_true")
    parser.add_argument("--profile", action="store_true")
    parser.add_argument("--left", action="store_true")
    parser.add_argument("--cycles", type=int, default=3)
    args = parser.parse_args()
    if args.isolated:
        PKG += ".startup"
    if args.profile and args.isolated:
        # Keep the bundled baseline out of both captures.
        skip = shell(
            "am",
            "broadcast",
            "-a",
            "androidx.profileinstaller.action.SKIP_FILE",
            "--es",
            "EXTRA_SKIP_FILE_OPERATION",
            "WRITE_SKIP_FILE",
            "-n",
            PKG + "/androidx.profileinstaller.ProfileInstallReceiver",
        )
        if not re.search(r"result=10\b", skip):
            raise RuntimeError(skip)
        shell("am", "force-stop", PKG)
        home()
        profile(startup=True)
    w, h = map(int, re.findall(r"(\d+)x(\d+)", shell("wm", "size"))[-1])
    x = int(w * 0.055) if args.left else int(w * 0.945)
    if args.cycles < 1:
        parser.error("cycles must be positive")
    home()
    before = battery()
    swipe = ("swipe", x, int(h * 0.65), x, int(h * 0.28), 550)
    back = ("keyevent", "BACK")
    left = ("swipe", int(w * 0.82), int(h * 0.42), int(w * 0.14), int(h * 0.42), 320)
    right = ("swipe", *left[3:5], *left[1:3], 320)
    measure("first drawer", [swipe, back], 1)
    measure("drawer", [swipe, back], args.cycles)
    measure("search", [left, ("text", "calc"), right], args.cycles)
    measure("widgets", [right, left], args.cycles)
    print(
        json.dumps(
            {
                "before": before,
                "after": battery(),
                "pss_kb": int(
                    re.search(r"TOTAL PSS:\s+(\d+)", shell("dumpsys", "meminfo", PKG))[
                        1
                    ]
                ),
            }
        )
    )
    if args.profile:
        profile()
