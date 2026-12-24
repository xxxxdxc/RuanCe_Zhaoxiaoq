#!/usr/bin/env bash
# Checks SDP 6.1.3 over tracked Java sources at a clean Git commit.
# --base is required for package-edge comparison and --self-test uses local Git fixtures.
# --report mirrors stdout. Exit codes: 0 pass, 1 violation, 2 input/environment error.
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
cd "$root"

args="$*"
export ARCH_LINT_COMMAND="script/check/architecture.sh${args:+ $args}"

exec python3 script/check/architecture.py "$@"
