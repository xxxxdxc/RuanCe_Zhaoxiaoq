#!/usr/bin/env bash
# Shared helpers for script/xinfra.sh / xcontainers.sh / xdev.sh.
#
# Sourced, never executed.

set -euo pipefail

SX_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SX_DEPLOY="$SX_ROOT/script/deploy"
SX_ENV_DIR="$SX_DEPLOY/env"
SX_GENERATED="$SX_DEPLOY/.generated/env"
SX_RUNTIME="$SX_DEPLOY/.runtime"
SX_MODE_FILE="$SX_RUNTIME/mode"
SX_PID_DIR="$SX_DEPLOY/pids"
SX_LOG_DIR="$SX_DEPLOY/logs"

log()  { printf '[%s] %s\n' "${SX_TAG:-sconnect}" "$*"; }
warn() { printf '[%s] WARN: %s\n' "${SX_TAG:-sconnect}" "$*" >&2; }
die()  { printf '[%s] ERROR: %s\n' "${SX_TAG:-sconnect}" "$*" >&2; exit 1; }

mkdir -p "$SX_RUNTIME" "$SX_GENERATED"

load_account() {
  local file="$SX_ROOT/script/xaccount"
  if [ ! -f "$file" ]; then
    die "missing script/xaccount — run: cp script/xaccount.example script/xaccount  (then fill it in)"
  fi
  if grep -qE '^(SC_ADMIN_EMAIL|INFRA_PG_PASSWORD)=$' "$file"; then
    die "script/xaccount is not filled in — set SC_ADMIN_EMAIL and INFRA_PG_PASSWORD first"
  fi
  set -a
  # shellcheck disable=SC1090
  . "$file"
  set +a
}

load_config() {
  [ -f "$SX_DEPLOY/deploy.env" ] || die "missing $SX_DEPLOY/deploy.env"
  load_account
  set -a
  # shellcheck disable=SC1090
  . "$SX_DEPLOY/deploy.env"
  set +a
}

# Two independent instances exist per project, each with its own complete
# infrastructure stack and its own port block:
#
#   containers  demo instance, 282xx, compose project sconnect
#   dev         development instance, 281xx, compose project sconnect_dev
#
# Selecting a profile exports the generic names (CORE_HTTP_PORT, INFRA_PG_PORT, …)
# that the compose files and the env files consume, so nothing downstream needs to
# know which instance it is serving.
use_profile() {
  local profile="$1" prefix v name
  case "$profile" in
    containers) prefix=C ;;
    dev)        prefix=D ;;
    *)          die "unknown profile: $profile (containers|dev)" ;;
  esac
  # `${VAR-}` because a name may exist in one profile only.
  v() { eval "printf '%s' \"\${${prefix}_$1-}\""; }

  export SX_PROFILE="$profile"
  export COMPOSE_PROJECT_NAME="$(v PROJECT)"
  export INFRA_NETWORK="$(v NETWORK)"
  for name in CORE_HTTP_PORT WEBCONSOLE_PORT TRANSPORT_HTTP_PORT \
              TRANSPORT_MQTT1_HTTP_PORT TRANSPORT_COAP_HTTP_PORT \
              TRANSPORT_LWM2M_HTTP_PORT TRANSPORT_SNMP_HTTP_PORT \
              TRANSPORT_MQTT2_HTTP_PORT SWAGGER_PORT EDGE_HTTP_PORT \
              EXECUTOR_HTTP_PORT REPORT_HTTP_PORT MQTT1_BIND_PORT \
              MQTT2_BIND_PORT EDGE_MQTT_BIND_PORT INFRA_PG_PORT \
              INFRA_REDIS_PORT INFRA_ZOOKEEPER_PORT INFRA_CASSANDRA_PORT \
              INFRA_KAFKA1_PORT INFRA_KAFKA2_PORT INFRA_KAFKA3_PORT \
              INFRA_SMTP_PORT INFRA_MAILPIT_UI_PORT; do
    export "$name=$(v "$name")"
  done
  unset -f v
}

require_docker() {
  docker info >/dev/null 2>&1 || die "docker engine unreachable (is Docker Desktop running?)"
}

compose_infra() { docker compose --project-directory "$SX_DEPLOY" -f "$SX_DEPLOY/infra.yml" "$@"; }
compose_app()   { docker compose --project-directory "$SX_DEPLOY" -f "$SX_DEPLOY/app.yml" "$@"; }

# --- mode lock -------------------------------------------------------------
# containers and dev cannot run together: both bind the same host ports and both
# use the same database.
current_mode() { [ -f "$SX_MODE_FILE" ] && cat "$SX_MODE_FILE" || true; }
write_mode()   { printf '%s\n' "$1" >"$SX_MODE_FILE"; }
clear_mode()   { [ "$(current_mode)" = "$1" ] && rm -f "$SX_MODE_FILE" || true; }

refuse_if_mode() {
  local mode now
  mode="$1"; now="$(current_mode)"
  [ "$now" = "$mode" ] || return 0
  die "$2"
}

# --- probes ----------------------------------------------------------------
port_open() { (exec 3<>"/dev/tcp/127.0.0.1/$1") >/dev/null 2>&1 && { exec 3>&-; return 0; } || return 1; }

http_ok() { curl -fsS --max-time "${2:-5}" "$1" >/dev/null 2>&1; }

wait_http() {
  local url="$1" tries="${2:-60}" gap="${3:-2}" i
  for ((i = 1; i <= tries; i++)); do
    http_ok "$url" 3 && return 0
    sleep "$gap"
  done
  return 1
}

infra_container() { printf '%s-%s-1' "${COMPOSE_PROJECT_NAME:-sconnect}" "$1"; }

infra_running() {
  local name
  for name in postgres redis zookeeper cassandra kafka-1 kafka-2 kafka-3; do
    docker ps --format '{{.Names}}' | grep -q "^$(infra_container "$name")$" || return 1
  done
  return 0
}

infra_healthy() {
  local name status
  for name in postgres redis zookeeper cassandra kafka-1 kafka-2 kafka-3; do
    status="$(docker inspect -f '{{if .State.Health}}{{.State.Health.Status}}{{else}}none{{end}}' \
      "$(infra_container "$name")" 2>/dev/null || echo missing)"
    case "$status" in
      healthy) ;;
      none)    docker ps --format '{{.Names}}' | grep -q "^$(infra_container "$name")$" || return 1 ;;
      *)       return 1 ;;
    esac
  done
  return 0
}

wait_infra_healthy() {
  local tries="${1:-90}" gap="${2:-2}" i
  for ((i = 1; i <= tries; i++)); do
    infra_healthy && return 0
    sleep "$gap"
  done
  return 1
}

require_infra() {
  infra_running || die "infrastructure is not up — run: bash script/xinfra.sh up"
  wait_infra_healthy 120 2 || die "infrastructure is not healthy — run: bash script/xinfra.sh status"
}

# Warn about the pre-rename compose project (`sconnect-stack`): its containers hold
# the same host ports, so starting this stack next to it fails on port binding.
legacy_stack_note() {
  if docker ps -a --format '{{.Label "com.docker.compose.project"}}' | grep -qx 'sconnect-stack'; then
    warn "legacy compose project 'sconnect-stack' still exists and owns ports 5432/6379/2181/9042/9092-9094"
    warn "remove it once: docker compose -p sconnect-stack down -v   (it is the pre-rename name of this stack)"
  fi
}

# --- first-run bootstrap ---------------------------------------------------
# The installer only loads schema + system data. The administrator account and
# the demo content come from the setup endpoint, which requires a running core.
setup_state() {
  curl -fsS --max-time 10 "http://localhost:$CORE_HTTP_PORT/api/noauth/setup/state" 2>/dev/null \
    | sed -n 's/.*"status"[[:space:]]*:[[:space:]]*"\([A-Z_]*\)".*/\1/p' | head -1
}

# Idempotent: does nothing once a system administrator exists.
ensure_setup_complete() {
  local state
  state="$(setup_state)"
  case "$state" in
    '')            warn "cannot read setup state — is core listening on :$CORE_HTTP_PORT?"; return 1 ;;
    ACCOUNT_REQUIRED)
      log "completing first-run setup (${SC_ADMIN_EMAIL}, loadDemo=${SC_LOAD_DEMO})"
      curl -fsS --max-time 120 -X POST \
        "http://localhost:$CORE_HTTP_PORT/api/noauth/setup/complete" \
        -H 'Content-Type: application/json' \
        -d "{\"email\":\"${SC_ADMIN_EMAIL}\",\"password\":\"${SC_ADMIN_PASSWORD}\",\"loadDemo\":${SC_LOAD_DEMO}}" \
        >/dev/null || { warn "setup/complete failed"; return 1; }
      log "setup complete"; return 0 ;;
    *)
      log "setup not required (state: $state)"; return 0 ;;
  esac
}

print_layers() {
  cat <<'EOF'
layers:
  infrastructure  bash script/xinfra.sh       check|up|status|logs|down|reset|seed
  containers      bash script/xcontainers.sh  check|build|up|status|logs|smoke|down
  development     bash script/xdev.sh         check|up|status|logs|down
EOF
}
