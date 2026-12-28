#!/usr/bin/env bash
# S1R-05 acceptance-window guardian (30-min health checks + recovery ladder), recipe of S1R-01.
# Chain under guard: WebConsole(3001) -> Core(28180, candidate S1-B3-07b92baa) -> host Python kernel + dev infra.
# CSV: health/health-log.csv. Recovery ladder: L1 docker start exited infra container (volumes untouched)
#   -> L2 xdev.sh up --skip-webconsole (same candidate source/recipe) -> L3 console relaunch (same dist, same target).
# Version/instance never auto-changed; 2 consecutive failed rounds => ALERT-WITHDRAW for the operator.
set -u
RUN="$(cd "$(dirname "$0")" && pwd)"
CAND="/d/lch/desktop/study/computer/ruance/SConnect-D1-worktrees/s1r05-build"
LOG="$RUN/health/health-log.csv"
mkdir -p "$RUN/health"
[ -f "$LOG" ] || echo "ts,core28180,web3001,kafka1,kafka2,kafka3,action" > "$LOG"
export PATH="/d/Programming/apache-maven-3.9.14/bin:$PATH"
unset MSYS_NO_PATHCONV MSYS2_ARG_CONV_EXCL

code() { curl -s -o /dev/null -w '%{http_code}' --max-time 10 "$1" 2>/dev/null; }
cstate() { docker ps --format '{{.Names}} {{.Status}}' 2>/dev/null | grep -E "^$1 " | grep -q '^.*Up' && echo Up || echo Down; }

consec_fail=0
while :; do
  ts="$(date '+%F %T')"
  c28=$(code http://localhost:28180/actuator/health)
  c01=$(code http://localhost:3001/)
  k1=$(cstate sconnect_dev-kafka-1-1); k2=$(cstate sconnect_dev-kafka-2-1); k3=$(cstate sconnect_dev-kafka-3-1)
  act="-"
  if [ "$c28" != "200" ] || [ "$c01" != "200" ] || [ "$k1" != "Up" ] || [ "$k2" != "Up" ] || [ "$k3" != "Up" ]; then
    echo "$ts,$c28,$c01,$k1,$k2,$k3,ALERT" >> "$LOG"
    consec_fail=$((consec_fail + 1))
    for ctr in sconnect_dev-kafka-1-1 sconnect_dev-kafka-2-1 sconnect_dev-kafka-3-1 sconnect_dev-postgres-1 sconnect_dev-redis-1 sconnect_dev-cassandra-1 sconnect_dev-zookeeper-1 sconnect_dev-mailpit-1; do
      st=$(docker inspect -f '{{.State.Status}}' "$ctr" 2>/dev/null || echo missing)
      [ "$st" = "exited" ] && { docker start "$ctr" >/dev/null 2>&1 && act="$act L1:start:$ctr"; }
    done
    sleep 20
    if [ "$c28" != "200" ] || [ "$(cstate sconnect_dev-kafka-1-1)" != "Up" ]; then
      ( cd "$CAND" && env -u INFRA_KAFKA_HOSTS -u INFRA_CASSANDRA_HOST -u INFRA_REDIS_HOST \
        -u INFRA_ZOOKEEPER_HOST -u INFRA_DB_HOST -u SPRING_DATASOURCE_URL -u SPRING_DATASOURCE_USERNAME \
        -u SPRING_DATASOURCE_PASSWORD -u ZOOKEEPER_URL -u CASSANDRA_URL \
        SIMULATION_PYTHON_EXECUTABLE='D:/lch/desktop/study/computer/ruance/SConnect-D1-worktrees/devops/.venv-sim/Scripts/python.exe' \
        SIMULATION_PYTHON_SCRIPT='D:/lch/desktop/study/computer/ruance/SConnect-D1-worktrees/s1r05-build/script/simulation/simulate_worker.py' \
        bash script/xdev.sh up --skip-webconsole >>"$RUN/logs/recovery-xdev.out" 2>&1 )
      act="$act L2:xdev-up"
      sleep 30
    fi
    c28=$(code http://localhost:28180/actuator/health)
    if [ "$c01" != "200" ]; then
      ( cd "$CAND/deliverable/webconsole/src/apps/console" && VITE_XY_TARGET=http://localhost:28180 \
        nohup pnpm exec vite preview --port 3001 --strictPort --host 0.0.0.0 >>"$RUN/logs/webconsole-3001.out" 2>&1 & )
      act="$act L3:console-relaunch"
      sleep 15
      c01=$(code http://localhost:3001/)
    fi
    if [ "$consec_fail" -ge 2 ]; then
      act="$act ALERT-WITHDRAW"
      consec_fail=0
    fi
  else
    consec_fail=0
  fi
  echo "$ts,$c28,$c01,$k1,$k2,$k3,$act" >> "$LOG"
  sleep 1800
done
