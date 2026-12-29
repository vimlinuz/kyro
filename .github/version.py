"""Compare the entire push or pull request, including multi-commit version bumps."""

import re
import subprocess
import sys
from pathlib import Path

BUILD = "app/build.gradle.kts"


def version(source, *, previous=False):
    name = re.findall(r'^\s*versionName\s*=\s*"([\w.-]+)"\s*$', source, re.M | re.ASCII)
    code = re.findall(r"^\s*versionCode\s*=\s*(\d+)\s*$", source, re.M)
    # Kyro originally used a two-part name. Normalize only the old baseline.
    if previous and name == ["0.1"] and code == ["1"]:
        return "0.1.0", 1
    if (
        len(name) != 1
        or len(code) != 1
        or not re.fullmatch(
            r"\d+\.\d+\.\d+(?:-[0-9A-Za-z]+(?:[.-][0-9A-Za-z]+)*)?", name[0]
        )
    ):
        raise ValueError(
            "Expected one literal versionName (X.Y.Z or X.Y.Z-rc.1) and versionCode"
        )
    return name[0], int(code[0])


def changed(previous, current):
    name, code = version(current)
    old_name, old_code = version(previous, previous=True)
    if name == old_name and code == old_code:
        return ""
    if name == old_name or code <= old_code:
        raise ValueError("Change versionName and increase versionCode together")
    return f"version={name}\ncode={code}"


if __name__ == "__main__":
    base = sys.argv[1]
    if base != "0" * 40:
        previous = subprocess.check_output(
            ["git", "show", f"{base}:{BUILD}"], text=True
        )
        print(changed(previous, Path(BUILD).read_text()))
