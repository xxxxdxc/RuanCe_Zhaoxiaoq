#!/usr/bin/env bash
# S1R-05 — full-chain check THROUGH the 3001 console preview (proxy -> core -> kernel).
# Same recipe as S1R-01 logs/via-3001-check.out. DEMO_TENANT_PW via env at runtime;
# committed copy keeps <demo-placeholder-masked>; log records status codes only.
set -uo pipefail
BASE="http://localhost:3001"
HERE="$(cd "$(dirname "$0")" && pwd)"
OUT="$HERE/logs/via-3001-check.out"
RUN_JSON_WIN="$(cygpath -m "$HERE")/logs/via-3001-run.json"
PW="${DEMO_TENANT_PW:-<demo-placeholder-masked>}"
log() { printf '%s\n' "$*" | tee -a "$OUT"; }
tok() { sed -n 's/.*"token":"\([^"]*\)".*/\1/p'; }

log "=== S1R-05 via-3001 full chain $(date '+%F %T') base=$BASE src=07b92baa ==="
TOKEN=$(curl -s --max-time 20 -X POST "$BASE/api/auth/login" -H 'Content-Type: application/json' \
  -d "{\"username\":\"tenant@sconnect.org\",\"password\":\"$PW\"}" | tok)
[ -z "$TOKEN" ] && { log "login via 3001: FAILED"; exit 1; }
log "login via 3001: token received (len ${#TOKEN})"
code=$(curl -s --max-time 120 -o "$RUN_JSON_WIN" -w '%{http_code}' -X POST "$BASE/api/simulation/run" \
  -H 'Content-Type: application/json' -H "X-Authorization: Bearer $TOKEN" \
  -d '{"case_id":"ieee9_wscc"}')
log "run via 3001: HTTP $code (expect 200)"
VENVPY="$(cygpath -m '/d/lch/desktop/study/computer/ruance/SConnect-D1-worktrees/devops/.venv-sim/Scripts/python.exe')"
"$VENVPY" - "$RUN_JSON_WIN" <<'PY' | tee -a "$OUT"
import json, re, sys
d = json.loads(open(sys.argv[1], encoding='utf-8').read())
run_id = d.get('run_id'); buses = d.get('buses') or []
checks = {
    'converged==true': d.get('converged') is True,
    'run_id UUIDv4': bool(run_id) and bool(re.fullmatch(r'[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}', run_id)),
    'buses count == 9': len(buses) == 9,
    'check_node bus 5': (d.get('check_node') or {}).get('bus_id') == 5,
}
print("RESPONSE: converged=%s run_id=%s buses=%d" % (d.get('converged'), run_id, len(buses)))
for k, v in checks.items(): print(("PASS" if v else "FAIL"), k)
sys.exit(0 if all(checks.values()) else 1)
PY
v=$?
log "verdict: $([ $v -eq 0 ] && echo PASS || echo FAIL)"
log "=== end $(date '+%F %T') ==="
exit $v
