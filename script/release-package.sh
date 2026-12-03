#!/usr/bin/env bash
# Build release/sconnect-<version>.zip from the working tree.
#
# The archive is source only: Maven output, frontend dependencies, .tmp, .git
# and the local credentials file are left out. Every build script is included.
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

python=""
for candidate in python3 python; do
  if command -v "$candidate" >/dev/null 2>&1; then
    python="$candidate"
    break
  fi
done
if [[ -z "$python" ]]; then
  echo "python3 is required to build the archive" >&2
  exit 1
fi

exec "$python" "$root/script/release_zip.py" "$root"
