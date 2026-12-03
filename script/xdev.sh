#!/usr/bin/env bash
# SConnect — development mode: application processes on the WSL host.
#
#   bash script/xdev.sh check
#   bash script/xdev.sh up [--all] [--skip-webconsole]
#   bash script/xdev.sh status
#   bash script/xdev.sh logs <process>
#   bash script/xdev.sh down
#
# Only the infrastructure stays in Docker (script/xinfra.sh). Everything else runs
# as a plain JVM through `mvn spring-boot:run` (via script/deploy/run.sh, which
# also owns the pid/log files) plus a Vite dev server for the web console.
#
# Default process set = core, http transport, mqtt transport #1, integration
# executor (what script/deploy/smoke.sh asserts). `--all` adds edge, report and
# the remaining transports.

SX_TAG=xdev
# shellcheck source=_deploy-common.sh
. "$(dirname "${BASH_SOURCE[0]}")/_deploy-common.sh"

# This script always drives the development instance: 292xx, project
# sconnect_dev, with its own infrastructure stack. The demo instance
# (xcontainers.sh) runs on 282xx, so both can be up at the same time.
load_config
use_profile dev

cmd="${1:-}"
shift || true

RUN="$SX_DEPLOY/run.sh"
CONSOLE_PID="$SX_PID_DIR/webconsole.pid"
CONSOLE_LOG="$SX_LOG_DIR/webconsole.log"

ALL=0
SKIP_CONSOLE=0
SEED=0
for arg in "$@"; do
  case "$arg" in
    --all) ALL=1 ;;
    --skip-webconsole) SKIP_CONSOLE=1 ;;
    --seed) SEED=1 ;;
    *) die "unknown option: $arg" ;;
  esac
done

default_processes() {
  echo "core transport-http transport-mqtt-1 integration-executor"
}

selected_processes() {
  if [ "$ALL" = 1 ]; then
    # keep the documented order but drop the typo-prone placeholder list
    echo "core transport-http transport-mqtt-1 transport-mqtt-2 transport-coap transport-lwm2m transport-snmp integration-executor edge report"
  else
    default_processes
  fi
}

console_alive() { [ -f "$CONSOLE_PID" ] && kill -0 "$(cat "$CONSOLE_PID")" 2>/dev/null; }

do_check() {
  require_docker
  load_config

  command -v java >/dev/null || die "java not found (JDK 21 required)"
  command -v mvn  >/dev/null || die "mvn not found (Maven 3.9+ required)"
  log "java:  $(java -version 2>&1 | head -1)"
  log "maven: $(mvn -v 2>/dev/null | head -1)"

  if command -v pnpm >/dev/null 2>&1; then
    log "pnpm:  $(pnpm --version)"
  else
    warn "pnpm not found — the web console dev server will be skipped"
  fi

  if infra_healthy; then log "infrastructure: healthy"
  elif infra_running; then warn "infrastructure: starting or unhealthy"
  else warn "infrastructure: NOT running — run 'bash script/xinfra.sh up' first"; fi

  local port
  for port in "$CORE_HTTP_PORT" "$TRANSPORT_HTTP_PORT" "$TRANSPORT_MQTT1_HTTP_PORT" "$WEBCONSOLE_PORT"; do
    if port_open "$port"; then warn "host port $port already in use"; fi
  done
  local mode; mode="$(current_mode)"
  [ -n "$mode" ] && log "current application mode: $mode"
  return 0
}

start_console() {
  if [ "$SKIP_CONSOLE" = 1 ]; then return 0; fi
  if console_alive; then log "webconsole already running (pid $(cat "$CONSOLE_PID"))"; return 0; fi
  command -v pnpm >/dev/null 2>&1 || { warn "pnpm missing — web console not started"; return 0; }

  log "starting web console dev server on :$WEBCONSOLE_PORT"
  (
    cd "$SX_ROOT/deliverable/webconsole/src"
    VITE_XY_TARGET="http://localhost:$CORE_HTTP_PORT" PORT="$WEBCONSOLE_PORT" \
      nohup pnpm -F webconsole dev >"$CONSOLE_LOG" 2>&1 &
    echo $! >"$CONSOLE_PID"
  )
}

stop_console() {
  console_alive || { rm -f "$CONSOLE_PID"; return 0; }
  local pid; pid="$(cat "$CONSOLE_PID")"
  pkill -P "$pid" 2>/dev/null || true
  kill "$pid" 2>/dev/null || true
  rm -f "$CONSOLE_PID"
  log "webconsole stopped"
}

do_up() {
  do_check
  require_infra

  # The development instance has its own database, so it needs its own schema.
  # The administrator account and the demo content are then created through the
  # setup endpoint once core answers (see below).
  if [ "$SEED" = 1 ]; then
    bash "$SX_ROOT/script/xinfra.sh" --profile=dev seed
  fi

  local name
  for name in $(selected_processes); do
    log "starting $name"
    if [ "$name" = core ]; then
      # Same reason as in app.yml: the setup step reads the demo rule chains
      # from the data directory instead of guessing the module layout.
      export INSTALL_DATA_DIR="$SX_ROOT/deliverable/core/src/application/src/main/data"
    fi
    bash "$RUN" start "$name"
  done
  start_console

  if wait_http "http://localhost:$CORE_HTTP_PORT/actuator/health" 120 3; then
    log "core is up: http://localhost:$CORE_HTTP_PORT"
    [ "$SEED" = 1 ] && ensure_setup_complete || true
  else
    warn "core did not answer yet — check: bash script/xdev.sh logs core"
  fi
}

do_status() {
  load_config
  bash "$RUN" status || true
  if console_alive; then
    printf 'webconsole running (pid %s)\n' "$(cat "$CONSOLE_PID")"
  else
    printf 'webconsole stopped\n'
  fi
  log "mode file says: $SX_PROFILE"
}

do_logs() {
  load_config
  local name="${1:-}"
  [ -n "$name" ] || die "usage: bash script/xdev.sh logs <process>"
  if [ "$name" = webconsole ]; then
    tail -f "$CONSOLE_LOG"
  else
    tail -f "$SX_LOG_DIR/$name.log"
  fi
}

do_down() {
  load_config
  local name
  for name in $(selected_processes | tr ' ' '\n' | tac); do
    bash "$RUN" stop "$name" || true
  done
  stop_console
}

case "$cmd" in
  check)  do_check ;;
  up)     do_up ;;
  status) do_status ;;
  logs)   do_logs "${1:-}" ;;
  down)   do_down ;;
  ""|-h|--help) print_layers ;;
  *) die "unknown command: $cmd" ;;
esac
