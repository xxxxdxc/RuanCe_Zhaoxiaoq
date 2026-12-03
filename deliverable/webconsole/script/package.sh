#!/usr/bin/env bash
set -euo pipefail

module_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
module_name="$(basename "$module_dir")"

echo "[$module_name] package"

if [[ -f "$module_dir/script/Dockerfile" ]]; then
  exec docker build -t "$module_name" "$module_dir"
fi

echo "No Dockerfile found at script/Dockerfile."
exit 1
