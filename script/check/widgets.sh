#!/usr/bin/env bash
# Widget support matrix check.
#
#   script/check/widgets.sh            print the matrix
#   script/check/widgets.sh --write    regenerate doc/widgets.md from the registry
#   script/check/widgets.sh --check    fail when the matrix or the registry drifted
set -euo pipefail
cd "$(dirname "$0")/../.."
exec python3 script/check/widgets.py "$@"
