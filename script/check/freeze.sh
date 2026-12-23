#!/usr/bin/env bash
# Checks that QA-frozen test assets are protected.
#
# Verifies frozen file digests, that the diff since --base does not touch a
# frozen path, and that every frozen test id was executed and none was skipped.
# Exit codes: 0 pass, 1 violation, 2 usage or environment error.
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
cd "$root"

exec python3 "$root/script/check/freeze.py" "$@"
