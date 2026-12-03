#!/usr/bin/env bash
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
fail=0

check_pairs() {
  local dir="$1"
  [[ -d "$dir" ]] || return 0

  local file counterpart
  shopt -s nullglob

  for file in "$dir"/*.sh; do
    counterpart="${file%.sh}.ps1"
    if [[ ! -f "$counterpart" ]]; then
      echo "missing PowerShell counterpart: $counterpart"
      fail=1
    fi
  done

  for file in "$dir"/*.ps1; do
    counterpart="${file%.ps1}.sh"
    if [[ ! -f "$counterpart" ]]; then
      echo "missing shell counterpart: $counterpart"
      fail=1
    fi
  done

  shopt -u nullglob

  # Linux entry points must never invoke PowerShell.
  if grep -nE '^[[:space:]]*[^#]*(pwsh|powershell)(\.exe)?([[:space:]]|$)' "$dir"/*.sh 2>/dev/null; then
    echo "PowerShell invocation found in Linux scripts under $dir"
    fail=1
  fi
}

check_pairs "$root/script"

for module in core connectivity webconsole edgeruntime productservices; do
  check_pairs "$root/deliverable/$module/script"
  check_pairs "$root/deliverable/$module/test"
done

if (( fail )); then
  echo "Script pair check failed."
  exit 1
fi

echo "Script pairs are consistent."
