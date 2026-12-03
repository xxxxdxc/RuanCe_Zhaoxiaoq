#!/usr/bin/env bash
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

for module in core connectivity webconsole edgeruntime; do
  echo "=== $module ==="
  "$root/deliverable/$module/script/package.sh"
done
