#!/usr/bin/env bash
# Checks the architecture rules ARCH-01, ARCH-02 and ARCH-03 of SDP 6.1.3.
#
# The rules are defined in standards/architecture.yaml (read only, never edited
# here). The implementation lives in script/check/architecture.py:
#   ARCH-01  service.simulation must not import controller
#   ARCH-02  only SimulationService may reference ProcessBuilder / Runtime.exec /
#            kernel script paths (whitelisted in the script, cites ADR-0003)
#   ARCH-03  only cycles closed by import edges added since --base (merge-base)
#
# Exit codes: 0 pass, 1 violation, 2 usage or environment error.
# `--report <file>` writes the same text as stdout to the file.
# `--self-test` runs the fixtures under script/check/fixtures/architecture
# without git or network.
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
cd "$root"

args="$*"
export ARCH_LINT_COMMAND="script/check/architecture.sh${args:+ $args}"

exec python3 script/check/architecture.py "$@"
