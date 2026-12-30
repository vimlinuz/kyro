"""Validate R8 outputs, launcher entry points and the packaged ART profile."""

import re
import sys
from pathlib import Path
from zipfile import ZipFile

apk = Path(sys.argv[1])
# AGP can succeed with an empty merge directory if the source is misplaced.
startup = (
    apk.parents[3]
    / "intermediates/merged_startup_profile/release/mergeReleaseStartupProfile/startup-prof.txt"
)
if not startup.is_file() or "MainActivity;->onCreate(" not in startup.read_text():
    sys.exit("Missing Kyro startup rules in the merged release Startup Profile")
mapping = apk.parents[2] / "mapping" / "release"
rules = (mapping / "configuration.txt").read_text()
names = (mapping / "mapping.txt").read_text()
if re.search(r"(?m)^-(dontoptimize|dontobfuscate|dontshrink)\b", rules):
    sys.exit("Release disables an R8 optimization stage")
if not (mapping / "usage.txt").stat().st_size:
    sys.exit("No shrinking report")
for entry in ("MainActivity", "MediaAccess", "HomeGestures", "WidgetRestore"):
    name = "io.github.vimlinuz.kyro." + entry
    if f"{name} -> {name}:" not in names:
        sys.exit(f"Missing or renamed manifest component {name}")
with ZipFile(apk) as archive:
    for suffix in ("prof", "profm"):
        if not archive.getinfo("assets/dexopt/baseline." + suffix).file_size:
            sys.exit("Empty Baseline Profile")

if len(sys.argv) > 2:
    badging = Path(sys.argv[2]).read_text()
    approved = {
        "android.permission.READ_CONTACTS",
        "android.permission.VIBRATE",
        "android.permission.RECORD_AUDIO",
        "android.permission.MODIFY_AUDIO_SETTINGS",
        "com.android.alarm.permission.SET_ALARM",
        "io.github.vimlinuz.kyro.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
    }
    requested = set(re.findall(r"(?m)^uses-permission[^:]*: name='([^']+)'", badging))
    if not requested or requested - approved:
        sys.exit(
            f"Review release permissions and privacy policy {sorted(requested - approved)}"
        )
