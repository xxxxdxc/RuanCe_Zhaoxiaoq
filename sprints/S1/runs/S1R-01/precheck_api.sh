#!/usr/bin/env bash
# S1R-01 — API precheck + 401-repro attempt against the dev instance (host kernel, 28180).
# Same recipe as S1-015 precheck_api.sh (public SetupDataService demo placeholders).
# DEMO_TENANT_PW is passed via environment at run time and is NEVER written to this
# file or to the .out log; the committed copy keeps <demo-placeholder-masked>.
set -uo pipefail
BASE="http://localhost:28180"
HERE="$(cd "$(dirname "$0")" && pwd)"
OUT="$HERE/api-precheck-dev.out"
RUN_JSON_WIN="$(cygpath -m "$HERE")/api-precheck-run-response.json"
VENVPY="$(cygpath -m "${VENVPY:-/d/lch/desktop/study/computer/ruance/SConnect-D1-worktrees/devops/.venv-sim/Scripts/python.exe}")"
PW="${DEMO_TENANT_PW:-<demo-placeholder-masked>}"
log() { printf '%s\n' "$*" | tee -a "$OUT"; }
code_of() { curl -s -o /dev/null -w '%{http_code}' "$@"; }
tok() { sed -n 's/.*"token":"\([^"]*\)".*/\1/p'; }

log "=== S1R-01 API precheck $(date '+%F %T') base=$BASE instance=dev-host-core(28180) src=f903e4a ==="

# T1 — unauthenticated run -> 401 (guard intact)
c=$(code_of -X POST "$BASE/api/simulation/run" -H 'Content-Type: application/json' -d '{"case_id":"ieee9_wscc"}')
log "T1 unauth run: $c (expect 401)"

# T2 — unauthenticated GET on an authenticated API -> 401
c=$(code_of "$BASE/api/auth/user")
log "T2 unauth GET /api/auth/user: $c (expect 401)"

# T7 — tenant login + run ieee9_wscc -> 200 + converged + run_id UUIDv4 + 9 buses
TENANT_TOKEN=$(curl -s --max-time 20 -X POST "$BASE/api/auth/login" -H 'Content-Type: application/json' \
  -d "{\"username\":\"tenant@sconnect.org\",\"password\":\"$PW\"}" | tok)
if [ -z "$TENANT_TOKEN" ]; then log "T7 tenant login: FAILED"; exit 1; fi
log "T7 tenant login: token received (len ${#TENANT_TOKEN})"

http_code=$(curl -s --max-time 120 -o "$RUN_JSON_WIN" -w '%{http_code}' -X POST "$BASE/api/simulation/run" \
  -H 'Content-Type: application/json' -H "X-Authorization: Bearer $TENANT_TOKEN" \
  -d '{"case_id":"ieee9_wscc"}')
log "T7 run ieee9_wscc: HTTP $http_code (expect 200)"

"$VENVPY" - "$RUN_JSON_WIN" <<'PY' | tee -a "$OUT"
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
print("RESPONSE: converged=%s run_id=%s buses=%d" % (d.get('converged'), run_id, len(buses)))
for k, v in checks.items():
    print(("PASS" if v else "FAIL"), k)
sys.exit(0 if all(checks.values()) else 1)
PY
v=$?
log "T7 verdict: $([ $v -eq 0 ] && echo PASS || echo FAIL) (exit=$v)"

# T8 — SM-restore point 3: after a normal login on the SAME instance, fire several
# subsequent authenticated requests and record desensitized status codes (401 repro attempt).
log "T8 401-repro attempt: subsequent authenticated requests after normal login"
for i in 1 2 3 4; do
  ts=$(date '+%T')
  c=$(code_of -X POST "$BASE/api/simulation/run" -H 'Content-Type: application/json' \
      -H "X-Authorization: Bearer $TENANT_TOKEN" -d '{"case_id":"ieee9_wscc"}')
  log "T8 seq=$i t=$ts POST /api/simulation/run (auth): $c"
  sleep 8
done
log "T8 verdict: codes above are desensitized status codes; 401 NOT reproduced if all are 200"
log "=== end $(date '+%F %T') ==="
exit 0
