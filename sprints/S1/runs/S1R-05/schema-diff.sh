#!/usr/bin/env bash
# S1R-05 — upgrade-path schema diff: candidate CREATE TABLE list vs live dev DB.
# Non-destructive: reads the candidate dao SQL from the build worktree and the
# live postgres (dev profile, port 28150) via docker exec psql. Writes nothing.
set -uo pipefail
BT="/d/lch/desktop/study/computer/ruance/SConnect-D1-worktrees/s1r05-build"
HERE="$(cd "$(dirname "$0")" && pwd)"
OUT="$HERE/schema-diff.out"

log() { printf '%s\n' "$*" | tee -a "$OUT"; }
: > "$OUT"

log "=== S1R-05 schema diff $(date '+%F %T') ==="
log "candidate tree: $BT (07b92baa)"

# Candidate core schema tables (from dao sql resources, tracked files only)
CORE_SQL=$(ls "$BT"/deliverable/core/src/dao/src/main/resources/sql/*.sql 2>/dev/null | head -1)
log "core schema file: $CORE_SQL"
CAND_CORE=$(grep -hoiE 'CREATE TABLE (IF NOT EXISTS )?[a-zA-Z_][a-zA-Z0-9_]*' "$BT"/deliverable/core/src/dao/src/main/resources/sql/*.sql 2>/dev/null \
  | sed -E 's/CREATE TABLE (IF NOT EXISTS )?//I' | tr 'A-Z' 'a-z' | sort -u)
log "candidate core CREATE TABLE count: $(echo "$CAND_CORE" | grep -c . )"

# Candidate edge schema tables
CAND_EDGE=$(grep -hoiE 'CREATE TABLE (IF NOT EXISTS )?[a-zA-Z_][a-zA-Z0-9_]*' "$BT"/deliverable/edgeruntime/src/dao/src/main/resources/sql/*.sql 2>/dev/null \
  | sed -E 's/CREATE TABLE (IF NOT EXISTS )?//I' | tr 'A-Z' 'a-z' | sort -u)
log "candidate edge CREATE TABLE count: $(echo "$CAND_EDGE" | grep -c .)"

# Live DB tables
LIVE_CORE=$(docker exec sconnect_dev-postgres-1 psql -U postgres -d sconnect -tAc \
  "SELECT tablename FROM pg_tables WHERE schemaname='public';" 2>/dev/null | tr 'A-Z' 'a-z' | sort)
LIVE_EDGE=$(docker exec sconnect_dev-postgres-1 psql -U postgres -d sconnect_edge -tAc \
  "SELECT tablename FROM pg_tables WHERE schemaname='public';" 2>/dev/null | tr 'A-Z' 'a-z' | sort)
log "live sconnect table count: $(echo "$LIVE_CORE" | grep -c .)"
log "live sconnect_edge table count: $(echo "$LIVE_EDGE" | grep -c .)"

log ""
log "--- candidate core tables MISSING from live sconnect (installer will skip these on the existing DB) ---"
MISS=$(comm -23 <(echo "$CAND_CORE") <(echo "$LIVE_CORE") | grep . )
if [ -n "$MISS" ]; then echo "$MISS" | tee -a "$OUT"; else log "(none)"; fi

log ""
log "--- live sconnect tables not in candidate schema (legacy, informational) ---"
EXTRA=$(comm -13 <(echo "$CAND_CORE") <(echo "$LIVE_CORE") | grep .)
if [ -n "$EXTRA" ]; then echo "$EXTRA" | tee -a "$OUT"; else log "(none)"; fi

log ""
log "--- candidate edge tables MISSING from live sconnect_edge (S1-017 installer will create these) ---"
EMISS=$(comm -23 <(echo "$CAND_EDGE") <(echo "$LIVE_EDGE") | grep .)
if [ -n "$EMISS" ]; then echo "$EMISS" | wc -l | tee -a "$OUT"; else log "(none)"; fi

log ""
log "=== end schema diff ==="
