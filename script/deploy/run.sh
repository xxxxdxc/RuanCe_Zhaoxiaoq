#!/usr/bin/env bash
# Starts or stops one SConnect process with its own environment file.
#
#   script/deploy/run.sh start core
#   script/deploy/run.sh start transport-mqtt-1
#   script/deploy/run.sh stop  core
#   script/deploy/run.sh status
#
# Processes run as plain JVMs (or a node dev server) so they can be attached to a
# debugger; only the backing services live in Docker.
set -euo pipefail

deploy_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
root="$(cd "$deploy_dir/../.." && pwd)"
log_dir="$deploy_dir/logs"
pid_dir="$deploy_dir/pids"
mkdir -p "$log_dir" "$pid_dir"

# Ports, infra addresses and credentials come from one place, so the host-run
# mode and the container mode cannot drift apart.
# shellcheck disable=SC1091
set -a
. "$root/script/xaccount"
. "$deploy_dir/deploy.env"
set +a

# reactor pom, module to run, jvm arguments
#
# The heaps are sized for a single machine running the whole topology next to
# VS Code and Docker: the previous -Xmx3g/-Xmx1536m pair plus the dependency
# layer exceeded the WSL memory budget, and the kernel then kills whichever
# process is largest - often the editor server.
process_spec() {
  case "$1" in
    core)
      echo "$root/deliverable/core/src/pom.xml application -Xms1g -Xmx2g" ;;
    edge)
      echo "$root/deliverable/edgeruntime/src/pom.xml application -Xms512m -Xmx1g" ;;
    transport-http)
      echo "$root/deliverable/connectivity/src/pom.xml transport/http -Xms256m -Xmx512m" ;;
    transport-mqtt-1|transport-mqtt-2)
      echo "$root/deliverable/connectivity/src/pom.xml transport/mqtt -Xms256m -Xmx512m" ;;
    transport-coap)
      echo "$root/deliverable/connectivity/src/pom.xml transport/coap -Xms256m -Xmx512m" ;;
    transport-lwm2m)
      echo "$root/deliverable/connectivity/src/pom.xml transport/lwm2m -Xms256m -Xmx512m" ;;
    transport-snmp)
      echo "$root/deliverable/connectivity/src/pom.xml transport/snmp -Xms256m -Xmx512m" ;;
    integration-executor)
      echo "$root/deliverable/core/src/pom.xml integration/executor -Xms256m -Xmx512m" ;;
    report)
      echo "$root/deliverable/core/src/pom.xml report -Xms256m -Xmx512m" ;;
    *)
      return 1 ;;
  esac
}

# git-commit-id resolves HEAD through .git; in a linked worktree checkout (.git
# is a file pointing into <main>/.git/worktrees/) the plugin cannot find the
# HEAD ref and aborts every process start (S1-004 run 8, defect D4b). Skip the
# plugin there. MAVEN_GITCOMMITID_SKIP=true|false overrides the detection.
gitcommitid_skip_args() {
  case "${MAVEN_GITCOMMITID_SKIP:-}" in
    true|TRUE|1|yes)  printf '%s' '-Dmaven.gitcommitid.skip=true';  return ;;
    false|FALSE|0|no) return ;;
  esac
  # native git.exe cannot take MSYS-style paths in -C, so cd (a bash builtin)
  # first; --path-format=absolute makes git print both paths in its own form so
  # the comparison is style-independent (git 2.31+)
  local git_dir common_dir
  git_dir="$(cd "$root" && git rev-parse --path-format=absolute --git-dir 2>/dev/null)" || return 0
  common_dir="$(cd "$root" && git rev-parse --path-format=absolute --git-common-dir 2>/dev/null)" || return 0
  if [ "$git_dir" != "$common_dir" ]; then
    printf '%s' '-Dmaven.gitcommitid.skip=true'
  fi
  return 0
}

start() {
  local name="$1"
  local spec pom module heap
  spec="$(process_spec "$name")" || { echo "unknown process: $name"; exit 1; }
  read -r pom module heap <<<"$spec"

  local env_file="$deploy_dir/env/$name.env"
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
  skip_args="$(gitcommitid_skip_args)"
  nohup mvn -f "$pom" -pl "$module" spring-boot:run \
    ${skip_args:+"$skip_args"} \
    -Dspring-boot.run.jvmArguments="-XX:+UseZGC -XX:+ExitOnOutOfMemoryError $heap" \
    >"$log_dir/$name.log" 2>&1 &
  echo $! >"$pid_dir/$name.pid"
}

stop() {
  local name="$1"
  local pid_file="$pid_dir/$name.pid"
  [[ -f "$pid_file" ]] || { echo "[$name] not running"; return 0; }
  local pid
  pid="$(cat "$pid_file")"
  if ! kill -0 "$pid" 2>/dev/null; then
    rm -f "$pid_file"
    echo "[$name] not running"
    return 0
  fi
  # Guard against a stale pid file: only a process whose command line belongs to
  # this module may be terminated, and only its own children are taken down.
  local cmdline
  cmdline="$(tr '\0' ' ' <"/proc/$pid/cmdline" 2>/dev/null || true)"
  if [[ "$cmdline" != *"$name"* && "$cmdline" != *"spring-boot:run"* ]]; then
    rm -f "$pid_file"
    echo "[$name] stale pid file removed"
    return 0
  fi
  pkill -P "$pid" 2>/dev/null || true
  kill "$pid" 2>/dev/null || true
  rm -f "$pid_file"
  echo "[$name] stopped"
}

status() {
  local name pid_file
  for pid_file in "$pid_dir"/*.pid; do
    [[ -f "$pid_file" ]] || continue
    name="$(basename "$pid_file" .pid)"
    if kill -0 "$(cat "$pid_file")" 2>/dev/null; then
      echo "$name running"
    else
      echo "$name stale"
    fi
  done
}

action="${1:-}"
name="${2:-}"

case "$action" in
  start) start "$name" ;;
  stop) stop "$name" ;;
  status) status ;;
  *)
    echo "usage: $0 {start|stop} <process> | status"
    echo "processes: core edge integration-executor report transport-http transport-mqtt-1 transport-mqtt-2 transport-coap transport-lwm2m transport-snmp"
    exit 1 ;;
esac
