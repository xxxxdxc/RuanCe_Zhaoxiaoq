#!/usr/bin/env python3
"""Create the source release archive.

The archive contains the working tree as source code only:

* no Git history (`.git`),
* no Maven output (`target`),
* no frontend dependencies or output (`node_modules`, `dist`),
* no assistant workspace (`.tmp`),
* no local credentials (`script/xaccount`) or local settings (`.vscode`, `.env`).

Everything needed to build is included, including every `script/` entry point.

Usage:
    python3 script/release_zip.py [repository-root]
"""

from __future__ import annotations

import os
import re
import sys
import zipfile
from pathlib import Path

EXCLUDE_DIRS = {
    ".git",
    ".tmp",
    "release",
    "target",
    "node_modules",
    "dist",
    ".idea",
    ".vscode",
    ".gradle",
    "__pycache__",
    ".pytest_cache",
    ".mypy_cache",
    ".ruff_cache",
    ".venv",
    "venv",
}

# Runtime state produced by the local stack; never part of the source.
EXCLUDE_PREFIXES = (
    "script/deploy/logs",
    "script/deploy/pids",
    "script/deploy/.generated",
    "script/deploy/.runtime",
)

# Local files that must not leave the machine.
EXCLUDE_PATHS = {
    "script/xaccount",
}

EXCLUDE_NAMES = {".DS_Store", "Thumbs.db", ".env"}
EXCLUDE_SUFFIXES = {".log", ".pyc", ".pyo", ".class", ".iml"}


def project_version(root: Path) -> str:
    pom = root / "deliverable" / "core" / "src" / "pom.xml"
    text = pom.read_text(encoding="utf-8")
    match = re.search(r"<artifactId>sconnect</artifactId>\s*<version>([^<]+)</version>", text)
    if not match:
        raise SystemExit(f"cannot read the project version from {pom}")
    return match.group(1)


def keep(rel: Path) -> bool:
    rel_text = rel.as_posix()
    if any(part in EXCLUDE_DIRS for part in rel.parts):
        return False
    if rel_text in EXCLUDE_PATHS:
        return False
    if any(rel_text == prefix or rel_text.startswith(prefix + "/") for prefix in EXCLUDE_PREFIXES):
        return False
    if rel.name in EXCLUDE_NAMES or rel.suffix in EXCLUDE_SUFFIXES:
        return False
    return True


def main() -> int:
    root = Path(sys.argv[1] if len(sys.argv) > 1 else Path(__file__).resolve().parents[1]).resolve()
    version = project_version(root)
    top = f"sconnect-{version}"
    output = root / "release" / f"{top}.zip"
    output.parent.mkdir(parents=True, exist_ok=True)
    if output.exists():
        output.unlink()

    files = 0
    source_bytes = 0
    with zipfile.ZipFile(output, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=6) as archive:
        for dirpath, dirnames, filenames in os.walk(root):
            current = Path(dirpath)
            rel_dir = current.relative_to(root)
            dirnames[:] = sorted(
                name for name in dirnames if keep(rel_dir / name if rel_dir.parts else Path(name))
            )
            for name in sorted(filenames):
                rel = rel_dir / name if rel_dir.parts else Path(name)
                if not keep(rel):
                    continue
                full = current / name
                archive.write(full, arcname=f"{top}/{rel.as_posix()}")
                files += 1
                source_bytes += full.stat().st_size

    zip_bytes = output.stat().st_size
    print(f"archive:  {output}")
    print(f"folder:   {top}/")
    print(f"files:    {files}")
    print(f"source:   {source_bytes / 1024 / 1024:.1f} MiB")
    print(f"zip:      {zip_bytes / 1024 / 1024:.1f} MiB")
    print("excluded: .git .tmp target node_modules dist release script/xaccount .vscode .env")
    return 0


if __name__ == "__main__":
    sys.exit(main())
