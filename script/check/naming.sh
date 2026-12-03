#!/usr/bin/env bash
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
cd "$root"

pattern='thingsboard|\bTB_[A-Za-z0-9_]+\b|\btb[._-][A-Za-z0-9]|\bTb[A-Z][A-Za-z0-9]*'

echo "Checking forbidden names in deliverable/ and script/ ..."

# Upstream compatibility assets are the only exclusion left, and they are
# tracked in doc/naming.md: `application/src/main/data` holds historical
# upgrade scripts (they must address the old table names of the release they
# migrate) and demo assets copied from the upstream release. Source code,
# scripts, and build files stay strict.
#
# SQL and CQL are intentionally part of the scan: the schema, the migration
# helpers in script/database and the test fixtures were the blind spot that let
# tb_user/tb_cluster/tb_rule_engine survive a whole refactor.
#
# The parity test suite (`script/test/parity-*`, `test_parity.py`) and its README are
# excluded: comparing against the upstream release means naming it and its identifiers.
find deliverable script -type f \
  ! -path '*/node_modules/*' \
  ! -path '*/dist/*' \
  ! -path '*/target/*' \
  ! -path 'script/deploy/logs/*' \
  ! -path 'script/deploy/pids/*' \
  ! -path 'script/check/naming.sh' \
  ! -path 'script/test/parity-*' \
  ! -path 'script/test/README.md' \
  ! -path 'script/test/test_parity.py' \
  ! -path 'script/check/upstream-diff.sh' \
  ! -path '*/application/src/main/data/*' \
  ! -name 'LICENSE' \
  ! -name 'LICENSES' \
  -print0 |
  xargs -0 grep -InE "$pattern" 2>/dev/null |
  grep -vE 'SPDX-|Copyright ThingsBoard' |
  # Third-party coordinates and artefacts are not ours to rename.
  grep -vE 'org\.thingsboard|repo\.thingsboard\.io|thingsboard-[a-z0-9-]+\.(jar|pom)' |
  # Lockfile integrity hashes are opaque base64.
  grep -vE 'integrity: sha512-' |
  # Third-party AI client API type names: the library keeps its own `Tb`
  # prefix and our code has to reference those types.
  grep -vE 'TbAiClient|TbAiResponse|TbAiHeaders|TbAiChannelClient|TbAiClaims|TbHttpRequest|TbHttpResponse|TB_REQUEST|TB_RESPONSE|TB_VERSION|TbAiTokenFactory' > /tmp/naming-violations.txt || true

if [ -s /tmp/naming-violations.txt ]; then
  cat /tmp/naming-violations.txt
  echo "Forbidden names found."
  exit 1
fi

echo "No forbidden names found."
