#!/usr/bin/env bash
# S1-004 run 8 — subset bring-up wrapper (ops aid, NOT a repo script change).
#
# Why: webconsole dist cannot be built because pnpm-lock.yaml (imported with the
# course baseline 27332bc) carries corrupted integrity hashes for a subset of
# packages; a lockfile fix is a Developer-owned change. This wrapper starts the
# app layer minus webconsole/swagger-ui using the SAME functions and compose
# file as script/xcontainers.sh (sourced verbatim, no repo file modified).
set -euo pipefail
SX_TAG=run8
RUN8_DIR="$(cd "$(dirname "$0")" && pwd)"
. "$RUN8_DIR/../../../../script/_deploy-common.sh"
cd "$SX_ROOT"
load_config
use_profile containers

echo "--- render env (documented command: xcontainers.sh render) ---"
bash script/xcontainers.sh render

echo "--- sanitize generated env files (ops workaround: drop Windows env vars with invalid compose keys) ---"
# generate_env dumps the whole shell environment minus a short exclude list; on
# Windows that includes keys like COMMONPROGRAMFILES(X86) which docker compose's
# env_file parser rejects (invalid variable name). Strip such lines from the
# GENERATED files only — repo files untouched.
for f in "$SX_GENERATED"/*.env; do
  [ -f "$f" ] || continue
  before=$(wc -l < "$f")
  sed -i '/^[A-Za-z_][A-Za-z0-9_]*=/!d' "$f"
  after=$(wc -l < "$f")
  echo "sanitized $(basename "$f"): $before -> $after lines"
done

echo "--- seed (idempotent; documented command) ---"
bash script/xinfra.sh --profile=containers seed

echo "--- app containers (11 of 12; webconsole blocked by lockfile defect) ---"
compose_app up -d --wait --wait-timeout 600 \
  core edge integration-executor report \
  transport-http transport-mqtt-1 transport-mqtt-2 \
  transport-coap transport-lwm2m transport-snmp \
  swagger-ui
compose_app ps --format 'table {{.Service}}\t{{.Status}}\t{{.Ports}}'

echo "--- core health ---"
wait_http "http://localhost:$CORE_HTTP_PORT/actuator/health" 60 3 && echo "core up: http://localhost:$CORE_HTTP_PORT"

echo "--- first-run setup (uses xaccount values; never printed) ---"
ensure_setup_complete
