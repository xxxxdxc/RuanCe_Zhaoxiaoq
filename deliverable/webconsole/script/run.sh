#!/usr/bin/env bash
set -euo pipefail

module_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
module_name="$(basename "$module_dir")"
config_dir="$module_dir/config/dev"

echo "[$module_name] development mode"
echo "config: $config_dir"

if [[ -f "$module_dir/pom.xml" ]]; then
  exec mvn -f "$module_dir/pom.xml" spring-boot:run
fi

if [[ -f "$module_dir/src/package.json" ]]; then
  exec npm --prefix "$module_dir/src" run dev
fi

echo "No runnable project found yet."
echo "Add pom.xml or src/package.json, or update script/run.sh."
exit 1
