#!/usr/bin/env bash
# Fail when the generated API client is stale.
#
# Compares the committed declarations with the document the running server
# publishes. Requires core on :8080 and a token (SC_TOKEN or /tmp/tok4). When the
# server is not reachable the check is skipped instead of failed, so a workstation
# without the stack can still run `script/check/*`; the skip is printed and easy
# to spot in CI logs.
#
#   script/check/openapi.sh                 # check the declarations
#   script/check/openapi.sh --spec FILE     # check against a saved document
set -uo pipefail
cd "$(dirname "$0")/../.."

output=$(python3 script/gen/openapi-client.py --check "$@" 2>&1)
status=$?
echo "$output"
if [[ $status -eq 2 ]]; then
  echo "openapi: skipped (no document available; start core and set SC_TOKEN)"
  exit 0
fi
exit "$status"
