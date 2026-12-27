#!/usr/bin/env bash
# S1-004 run 8 — HTTP-layer verification against demo core (28280).
# Read-only checks of existing behavior. Credentials sourced from script/xaccount
# and never printed. Usage: bash http_checks.sh [containers|dev]
set -uo pipefail
PROFILE="${1:-containers}"
REPO="$(cd "$(dirname "$0")/../../../.." && pwd)"
cd "$REPO"
SX_TAG=run8http
. "script/_deploy-common.sh"
load_config
use_profile "$PROFILE"
BASE="http://localhost:$CORE_HTTP_PORT"
OUT="sprints/S1/runs/S1-004/http_checks_$PROFILE.log"
: > "$OUT"

log() { printf '%s\n' "$*" | tee -a "$OUT"; }
code_of() { curl -s -o /dev/null -w '%{http_code}' "$@"; }
tok() { sed -n 's/.*"token":"\([^"]*\)".*/\1/p'; }

log "=== S1-004 HTTP checks $(date '+%F %T') base=$BASE ==="

# T1 — unauthenticated run -> expect 401
c=$(code_of -X POST "$BASE/api/simulation/run" -H 'Content-Type: application/json' -d '{"case_id":"ieee9_wscc"}')
log "T1 unauth run: $c (expect 401)"

# T2 — admin login (token kept in var)
ADMIN_TOKEN=$(curl -s --max-time 20 -X POST "$BASE/api/auth/login" -H 'Content-Type: application/json' \
  -d "{\"username\":\"$SC_ADMIN_EMAIL\",\"password\":\"$SC_ADMIN_PASSWORD\"}" | tok)
if [ -n "$ADMIN_TOKEN" ]; then log "T2 admin login: token received (len ${#ADMIN_TOKEN})"; else log "T2 admin login: FAILED"; fi

# T3 — customer login + run -> expect 403 (plain customer, read-only)
# demo credentials are hardcoded in SetupDataService (L98 CUSTOMER_CRED="<demo-placeholder-masked>",
# L153 tenant password "<demo-placeholder-masked>") — they are public course-demo placeholders, not secrets.
CUST_TOKEN=$(curl -s --max-time 20 -X POST "$BASE/api/auth/login" -H 'Content-Type: application/json' \
  -d '{"username":"customer@sconnect.org","password":"<demo-placeholder-masked>"}' | tok)
if [ -n "$CUST_TOKEN" ]; then
  log "T3 customer login: token received (len ${#CUST_TOKEN})"
  c=$(code_of -X POST "$BASE/api/simulation/run" -H 'Content-Type: application/json' \
      -H "X-Authorization: Bearer $CUST_TOKEN" -d '{"case_id":"ieee9_wscc"}')
  log "T3 customer run: $c (expect 403)"
else
  log "T3 customer login: FAILED"
fi

# T4 — invalid case id (uppercase fails [a-z0-9_]+) -> expect 400, as authorized caller
if [ -n "$ADMIN_TOKEN" ]; then
  c=$(code_of -X POST "$BASE/api/simulation/run" -H 'Content-Type: application/json' \
      -H "X-Authorization: Bearer $ADMIN_TOKEN" -d '{"case_id":"IEEE9"}')
  log "T4 invalid case id 'IEEE9': $c (expect 400)"
  c=$(code_of -X POST "$BASE/api/simulation/run" -H 'Content-Type: application/json' \
      -H "X-Authorization: Bearer $ADMIN_TOKEN" -d '{"case_id":"bad case!"}')
  log "T4 invalid case id 'bad case!': $c (expect 400)"
fi

# T5 — unknown but well-formed case -> expect 404
if [ -n "$ADMIN_TOKEN" ]; then
  c=$(code_of -X POST "$BASE/api/simulation/run" -H 'Content-Type: application/json' \
      -H "X-Authorization: Bearer $ADMIN_TOKEN" -d '{"case_id":"no_such_case_xyz"}')
  log "T5 unknown case 'no_such_case_xyz': $c (expect 404)"
fi

# T6 — authorized run attempt (tenant admin as candidate simulation engineer)
if [ -n "$ADMIN_TOKEN" ]; then
  curl -s --max-time 120 -X POST "$BASE/api/simulation/run" -H 'Content-Type: application/json' \
    -H "X-Authorization: Bearer $ADMIN_TOKEN" -d '{"case_id":"ieee9_wscc"}' > "$OUT" 2>/dev/null
  body_file="$OUT.body"; curl -s --max-time 120 -X POST "$BASE/api/simulation/run" -H 'Content-Type: application/json' \
    -H "X-Authorization: Bearer $ADMIN_TOKEN" -d '{"case_id":"ieee9_wscc"}' -o "$body_file" -w '%{http_code}' > "$OUT.code"
  log "T6 tenant-admin run ieee9_wscc: http=$(cat "$OUT.code")"
  log "T6 body (kernel-dependent; on demo core expect kernel-unavailable error):"
  sed 's/DM-REDACTED//' "$body_file" | head -c 600 | tee -a "$OUT"; log ""
fi

# T7 — tenant-admin login (for permission probing)
TENANT_TOKEN=$(curl -s --max-time 20 -X POST "$BASE/api/auth/login" -H 'Content-Type: application/json' \
  -d '{"username":"tenant@sconnect.org","password":"<demo-placeholder-masked>"}' | tok)
if [ -n "$TENANT_TOKEN" ]; then
  log "T7 tenant-admin login: token received (len ${#TENANT_TOKEN})"
  c=$(code_of -X POST "$BASE/api/simulation/run" -H 'Content-Type: application/json' \
      -H "X-Authorization: Bearer $TENANT_TOKEN" -d '{"case_id":"ieee9_wscc"}')
  log "T7 tenant-admin run: $c (200 = tenant admin carries SIMULATION:WRITE; 403 = needs grant)"
else
  log "T7 tenant-admin login: FAILED"
fi

log "=== end http checks ==="
