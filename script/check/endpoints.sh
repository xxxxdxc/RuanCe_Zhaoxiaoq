#!/usr/bin/env bash
# Checks that every path the console calls is served by a controller.
#
# The console is a rewrite, so nothing keeps its API layer in sync with the
# controllers; the check reads the Spring mappings and the requestClient calls and
# matches them segment by segment. Unserved calls come from
# script/check/endpoints-allowlist.txt, and every entry there is a gap that also
# has to appear in doc/parity.md.
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
cd "$root"

exec python3 script/check/endpoints.py
