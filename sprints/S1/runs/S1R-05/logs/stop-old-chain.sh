#!/usr/bin/env bash
# S1R-05 — stop the OLD acceptance chain (S1R-01 deployment, candidate f903e4a)
# before bringing up the new candidate 07b92baa on the same ports (28180/3001).
# Stop order: health monitor -> 3001 vite preview -> host processes (xdev.sh down).
# Foreign instances (28195 developer core, 3011 foreign preview) are NOT touched.
# Data: nothing deleted; dev infra containers and volumes stay up untouched.
set -uo pipefail
OLD="/d/lch/desktop/study/computer/ruance/SConnect-D1-worktrees/s1015-candidate-src"
HERE="$(cd "$(dirname "$0")" && pwd)"
OUT="$HERE/stop-old-chain.out"
log() { printf '%s\n' "$*" | tee -a "$OUT"; }
: > "$OUT"

log "=== S1R-05 stop old chain $(date '+%F %T') ==="

# 1. old S1R-01 health monitor (pids from ps -ef; the writer of S1R-01 health-log.csv)
log "--- kill old health monitor ---"
for p in $(ps -ef | grep "S1R-01/health-monitor.sh" | grep -v grep | awk '{print $2}'); do
  log "kill monitor pid $p: $(kill "$p" 2>&1 && echo ok || echo fail)"
done
for p in $(ps -ef | grep "sleep 1800" | grep -v grep | awk '{print $2}'); do
  log "kill stray sleep pid $p: $(kill "$p" 2>&1 && echo ok || echo fail)"
done

# 2. old 3001 vite preview (S1R-01, serving s1015-candidate-src dist)
log "--- kill old 3001 vite preview ---"
for p in $(ps -ef | grep -E "vite.*preview --port 3001" | grep -v grep | awk '{print $2}'); do
  log "kill vite pid $p: $(kill "$p" 2>&1 && echo ok || echo fail)"
done
sleep 3
log "port 3001 after kill: $(netstat -ano | grep ':3001 ' | grep LISTEN | head -2 || echo 'released')"

# 3. old host processes via the old worktree's own stop entry (same recipe as S1R-01 §7)
log "--- xdev.sh down (s1015-candidate-src) ---"
cd "$OLD" || exit 1
unset MSYS_NO_PATHCONV MSYS2_ARG_CONV_EXCL
bash script/xdev.sh down 2>&1 | tee -a "$OUT"
sleep 5

# 4. verify
log "--- verification ---"
log "jps after stop:"
jps -l 2>/dev/null | grep -v Jps | tee -a "$OUT"
log "port check (expect 28180/28181 gone; 28195/3011 foreign remain):"
netstat -ano | grep -E ':(28180|28181|3001|28195|3011) ' | grep LISTEN | tee -a "$OUT" || log "(no acceptance ports listening)"
log "=== end stop old chain $(date '+%F %T') ==="
