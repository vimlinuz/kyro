"""Opt-in launcher checks. Use an unlocked phone with the default gestures."""

import argparse
import hashlib
import json
import re
import struct
import subprocess
import time
from pathlib import Path
from xml.etree import ElementTree

from performance import PKG, battery, foreground, gesture, home, shell


def hierarchy():
    foreground()
    return subprocess.check_output(
        ["adb", "exec-out", "uiautomator", "dump", "/dev/stdout"], text=True, timeout=30
    )


def settings_snapshot():
    # Hash only the static middle of Settings. Never write pixels or UI text.
    foreground()
    if "Home screen" not in hierarchy():
        raise RuntimeError("Expected the Kyro settings list")
    foreground()
    raw = subprocess.check_output(["adb", "exec-out", "screencap"], timeout=30)
    width, height, fmt = struct.unpack_from("<III", raw)
    if fmt not in (1, 2) or len(raw) != 16 + width * height * 4:
        raise RuntimeError("Expected a 32-bit Android screenshot")
    start = 16 + 4 * width * (height // 5)
    end = 16 + 4 * width * (height * 4 // 5)
    return hashlib.sha256(raw[start:end]).hexdigest()


def idle(seconds):
    foreground()
    start = battery()
    shell("dumpsys", "gfxinfo", PKG, "reset")
    time.sleep(seconds)
    foreground()
    data = shell("dumpsys", "gfxinfo", PKG)
    frames = int(re.search(r"Total frames rendered: (\d+)", data)[1])
    print(
        json.dumps(
            {"seconds": seconds, "frames": frames, "start": start, "end": battery()}
        )
    )
    # Allow clock changes. This guard is a rendering proxy, not an energy measurement.
    if frames > 5 + 3 * (seconds // 60):
        raise RuntimeError(
            "Unexpected idle redraws. Check music, wallpaper and widgets"
        )


def launch_calculator():
    # This opt-in test updates launch history. Never tap a partial result.
    foreground()
    dump = hierarchy()
    xml = dump[
        dump.index("<hierarchy") : dump.index("</hierarchy>") + len("</hierarchy>")
    ]
    rows = [
        node
        for node in ElementTree.fromstring(xml).iter("node")
        if node.get("text") == "Calculator" and node.get("package") == PKG
    ]
    if len(rows) != 1:
        raise RuntimeError("Expected exactly one Calculator result")
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", rows[0].attrib["bounds"]))
    gesture("tap", (x1 + x2) // 2, (y1 + y2) // 2)
    if not re.search(
        r"mCurrentFocus=.*(?:calculator|calculatormobile)",
        shell("dumpsys", "window"),
        re.IGNORECASE,
    ):
        raise RuntimeError("Expected Calculator in the foreground")


def memory(stage, cycle):
    info = shell("dumpsys", "meminfo", PKG)
    activity = shell("dumpsys", "activity", "top", PKG)
    sample = {"stage": stage, "cycle": cycle}
    for key, label in (
        ("pss_kib", "TOTAL PSS"),
        ("activities", "Activities"),
        ("graphics_kib", "Graphics"),
    ):
        match = re.search(rf"{label}:\s+(\d+)", info)
        if match:
            sample[key] = int(match[1])
    icons = re.search(r"KyroIcons (.*)", activity)
    if icons:
        for key, value in re.findall(r"(\w+)=(\d+)", icons[1]):
            sample["icon_" + key] = int(value)
    print(json.dumps(sample), flush=True)


def exercise(args):
    w, h = map(int, re.findall(r"(\d+)x(\d+)", shell("wm", "size"))[-1])
    home()
    y = h // 5
    if args.snapshot:
        gesture("swipe", w // 2, y, w // 2, y, 750)
        digest = settings_snapshot()
        if args.record:
            args.snapshot.parent.mkdir(exist_ok=True, parents=True)
            with args.snapshot.open("x") as output:
                output.write(digest)
        elif args.snapshot.read_text().strip() != digest:
            raise RuntimeError("Settings screenshot changed")
        home()
    if args.idle:
        idle(args.idle)
    pid = shell("pidof", PKG).strip()
    if args.memory:
        memory("home", 0)
    for cycle in range(args.cycles):
        gesture("swipe", w * 4 // 5, y, w // 5, y, 300)
        if "android.widget.EditText" not in hierarchy():
            raise RuntimeError("Search did not open")
        gesture("text", "calc")
        if "calc" not in hierarchy():
            raise RuntimeError("Search did not accept input")
        if args.memory:
            memory("search", cycle + 1)
        if args.launch and cycle == 0:
            launch_calculator()
        home()
        gesture("swipe", w // 5, y, w * 4 // 5, y, 320)
        gesture("swipe", w * 4 // 5, y, w // 5, y, 320)
        foreground()
        if shell("pidof", PKG).strip() != pid:
            raise RuntimeError("Launcher restarted during the run")
        if args.memory:
            memory("home", cycle + 1)
    print("Completed", args.cycles, "cycles")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--snapshot", type=Path)
    parser.add_argument("--record", action="store_true")
    parser.add_argument("--launch", action="store_true")
    parser.add_argument("--memory", action="store_true")
    parser.add_argument("--idle", type=int, default=0)
    parser.add_argument("--cycles", type=int, default=0)
    options = parser.parse_args()
    if options.record and not options.snapshot:
        parser.error("--record requires --snapshot")
    if options.launch and options.cycles < 1:
        parser.error("--launch requires --cycles")
    exercise(options)
