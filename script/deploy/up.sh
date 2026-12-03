#!/usr/bin/env bash
# Starts the dependency layer.
#
# Kept as a thin alias for the infrastructure script: `up.sh` used to be the only
# entry point, and the container/development split is what replaced it.
#
#   bash script/xinfra.sh up        infrastructure (this script)
#   bash script/xcontainers.sh up   application in containers
#   bash script/xdev.sh up          application as host processes
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
exec bash "$root/script/xinfra.sh" up
