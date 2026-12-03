#!/usr/bin/env bash
set -euo pipefail

module_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
module_name="$(basename "$module_dir")"

echo "[$module_name] build"

pom=""
for candidate in "$module_dir/src/pom.xml" "$module_dir/pom.xml"; do
  if [[ -f "$candidate" ]]; then
    pom="$candidate"
    break
  fi
done

if [[ -n "$pom" ]]; then
  exec mvn -f "$pom" -DskipTests package
fi

if [[ -f "$module_dir/src/package.json" ]]; then
  exec npm --prefix "$module_dir/src" run build
fi

echo "No buildable project found yet."
exit 1
