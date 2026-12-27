#!/usr/bin/env bash
# S1-004 run 8 — dev-instance launcher (ops aid; NO repo file modified).
#
# Replicates script/deploy/run.sh start() for the default xdev process set
# (core, transport-http, transport-mqtt-1, integration-executor), adding
# -Dmaven.gitcommitid.skip=true: in this D1 worktree the .git is a worktree
# pointer file and git-commit-id-maven-plugin 5.0.0 cannot resolve HEAD from it
# ("Could not get HEAD Ref"). Run 7 hit the same failure and recorded the same
# workaround in build_full.log ("core full install (gitcommitid skip)").
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "$0")/../../../.." && pwd)"
cd "$REPO_ROOT"
SX_TAG=run8dev
# shellcheck source=../../../script/_deploy-common.sh
. "script/_deploy-common.sh"
load_config
use_profile dev

pid_dir="$SX_DEPLOY/pids"
log_dir="$SX_DEPLOY/logs"
mkdir -p "$pid_dir" "$log_dir"

start_proc() {
  local name="$1" pom="$2" module="$3" heap="$4" extra_args="$5"
  local env_file="$SX_ENV_DIR/$name.env"
  [[ -f "$env_file" ]] || { echo "missing env file: $env_file"; exit 1; }

  if [[ -f "$pid_dir/$name.pid" ]] && kill -0 "$(cat "$pid_dir/$name.pid")" 2>/dev/null; then
    echo "[$name] already running (pid $(cat "$pid_dir/$name.pid"))"
    return 0
  fi

  set -a
  # shellcheck disable=SC1090
  source "$env_file"
  set +a

  echo "[$name] starting (module $module)"
  # shellcheck disable=SC2086
  nohup mvn -f "$pom" -pl "$module" spring-boot:run \
    -Dmaven.gitcommitid.skip=true \
    -Dspring-boot.run.jvmArguments="-XX:+UseZGC -XX:+ExitOnOutOfMemoryError $heap" \
    $extra_args \
    >"$log_dir/$name.log" 2>&1 &
  echo $! >"$pid_dir/$name.pid"
}

# --- kernel override (documented SIMULATION_PYTHON_* config, absolute Windows paths)
export SIMULATION_PYTHON_EXECUTABLE="$(cygpath -w "$REPO_ROOT/.venv-sim/Scripts/python.exe")"
export SIMULATION_PYTHON_SCRIPT="$(cygpath -w "$REPO_ROOT/script/simulation/simulate_worker.py")"

start_proc core "$REPO_ROOT/deliverable/core/src/pom.xml" application "-Xms1g -Xmx2g" ""
start_proc transport-http "$REPO_ROOT/deliverable/connectivity/src/pom.xml" transport/http "-Xms256m -Xmx512m" ""
start_proc transport-mqtt-1 "$REPO_ROOT/deliverable/connectivity/src/pom.xml" transport/mqtt "-Xms256m -Xmx512m" ""
start_proc integration-executor "$REPO_ROOT/deliverable/core/src/pom.xml" integration/executor "-Xms256m -Xmx512m" ""

echo "--- waiting for dev core health ---"
if wait_http "http://localhost:$CORE_HTTP_PORT/actuator/health" 120 3; then
  log "core is up: http://localhost:$CORE_HTTP_PORT"
else
  warn "core did not answer yet — check: tail script/deploy/logs/core.log"
  exit 1
fi

echo "--- first-run setup for the dev instance ---"
ensure_setup_complete
