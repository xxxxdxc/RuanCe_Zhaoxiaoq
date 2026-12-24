#!/usr/bin/env bash
# Checks frozen Git blobs and version-bound QA execution evidence.
# See --help for formal inputs and explicit --example mode.
# Exit codes: 0 pass, 1 violation, 2 input/environment error.
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
cd "$root"

exec python3 "$root/script/check/freeze.py" "$@"
