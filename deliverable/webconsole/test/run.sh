#!/usr/bin/env bash
set -euo pipefail

module_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
module_name="$(basename "$module_dir")"

echo "[$module_name] test"

if [[ -f "$module_dir/pom.xml" ]]; then
  exec mvn -f "$module_dir/pom.xml" test
fi

if [[ -f "$module_dir/src/package.json" ]]; then
  exec npm --prefix "$module_dir/src" test
fi

echo "No testable project found yet."
exit 1
