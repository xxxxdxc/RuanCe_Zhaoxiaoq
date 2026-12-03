#!/usr/bin/env bash
# Stops the dependency layer. Volumes are kept; pass --volumes to drop state.
#
# Thin alias for script/xinfra.sh, kept because existing notes call this path.
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"

if [[ "${1:-}" == "--volumes" ]]; then
  exec bash "$root/script/xinfra.sh" reset
fi
exec bash "$root/script/xinfra.sh" down
