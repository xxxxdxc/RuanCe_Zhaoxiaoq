#!/usr/bin/env bash
# S1-015 — real API precheck against the dev instance (host kernel, 28180).
# Behavior change under test (PBI-001/004 r1): response now carries run_id (UUIDv4)
# and the full 9-bus result for ieee9_wscc. Demo credentials are public course
# placeholders (SetupDataService), same recipe as S1-004 run 8 http_checks.sh.
set -uo pipefail
BASE="http://localhost:28180"
OUT="$(cd "$(dirname "$0")" && pwd)/api-precheck-dev.out"
RUN_JSON_WIN="$(cygpath -m "$(cd "$(dirname "$0")" && pwd)")/api-precheck-run-response.json"
log() { printf '%s\n' "$*" | tee -a "$OUT"; }
code_of() { curl -s -o /dev/null -w '%{http_code}' "$@"; }
tok() { sed -n 's/.*"token":"\([^\"]*\)".*/\1/p'; }

log "=== S1-015 API precheck $(date '+%F %T') base=$BASE ==="

# T1 — unauthenticated run -> 401 (guard still intact)
c=$(code_of -X POST "$BASE/api/simulation/run" -H 'Content-Type: application/json' -d '{"case_id":"ieee9_wscc"}')
log "T1 unauth run: $c (expect 401)"

# T7 — tenant login + run ieee9_wscc -> expect 200 + converged + run_id UUIDv4 + 9 buses
TENANT_TOKEN=$(curl -s --max-time 20 -X POST "$BASE/api/auth/login" -H 'Content-Type: application/json' \
  -d '{"username":"tenant@sconnect.org","password":"<demo-placeholder-masked>"}' | tok)
if [ -z "$TENANT_TOKEN" ]; then log "T7 tenant login: FAILED"; exit 1; fi
log "T7 tenant login: token received (len ${#TENANT_TOKEN})"

http_code=$(curl -s --max-time 120 -o "$RUN_JSON_WIN" -w '%{http_code}' -X POST "$BASE/api/simulation/run" \
  -H 'Content-Type: application/json' -H "X-Authorization: Bearer $TENANT_TOKEN" \
  -d '{"case_id":"ieee9_wscc"}')
log "T7 run ieee9_wscc: HTTP $http_code (expect 200)"

python - "$RUN_JSON_WIN" <<'PY' | tee -a "$OUT"
import json, re, sys
raw = open(sys.argv[1], encoding='utf-8').read()
d = json.loads(raw)
run_id = d.get('run_id')
buses = d.get('buses') or []
uuid4 = bool(run_id) and bool(re.fullmatch(r'[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}', run_id))
checks = {
    'converged==true': d.get('converged') is True,
    'run_id present': bool(run_id),
    'run_id is UUIDv4': uuid4,
    'buses count == 9': len(buses) == 9,
    'check_node bus 5': (d.get('check_node') or {}).get('bus_id') == 5,
}
log_format = "RESPONSE: converged=%s run_id=%s buses=%d tool=%s python=%s" % (
    d.get('converged'), run_id, len(buses), d.get('tool'), d.get('python'))
print(log_format)
for k, v in checks.items():
    print(("PASS" if v else "FAIL"), k)
sys.exit(0 if all(checks.values()) else 1)
PY
v=$?
log "verdict: $([ $v -eq 0 ] && echo PASS || echo FAIL) (exit=$v)"
exit $v
