#!/usr/bin/env bash
# Regenerate the console's typed API declarations from the running server.
#
#   script/gen/openapi-client.sh                # fetch /v3/api-docs (needs a token)
#   script/gen/openapi-client.sh --report       # rewrite doc/api-client.md
#   script/gen/openapi-client.sh --spec FILE    # use a saved document, no network
#
# The document is served by core at /v3/api-docs and requires an authenticated
# request; set SC_TOKEN or write the token to /tmp/tok4 (the smoke scenarios use
# the same file).
set -euo pipefail
cd "$(dirname "$0")/../.."
exec python3 script/gen/openapi-client.py "$@"
