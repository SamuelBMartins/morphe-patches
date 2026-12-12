"""Set the Gradle release version before building the GitHub release artifacts."""

import re
import sys
from pathlib import Path


def set_version(path: Path, version: str) -> None:
    if not re.fullmatch(r"\d+\.\d+\.\d+(?:-[0-9A-Za-z.-]+)?", version):
        raise ValueError(f"Invalid release version: {version}")
    text = path.read_text()
    text, count = re.subn(r"(?m)^version\s*=.*$", f"version = {version}", text)
    if count == 0:
        text = text.rstrip("\n") + f"\nversion = {version}\n"
    path.write_text(text)


if __name__ == "__main__":
    set_version(Path("gradle.properties"), sys.argv[1])
