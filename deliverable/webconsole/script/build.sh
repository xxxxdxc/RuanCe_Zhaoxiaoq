#!/usr/bin/env bash
set -euo pipefail

module_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
module_name="$(basename "$module_dir")"

echo "[$module_name] build"

if [[ -f "$module_dir/pom.xml" ]]; then
  exec mvn -f "$module_dir/pom.xml" -DskipTests package
fi

if [[ -f "$module_dir/src/package.json" ]]; then
  exec npm --prefix "$module_dir/src" run build
fi

echo "No buildable project found yet."
exit 1
