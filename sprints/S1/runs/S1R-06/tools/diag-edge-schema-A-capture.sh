#!/usr/bin/env bash
# S1-017 probe: the deployment chain must install the edge schema.
#
# The candidate edge runtime queries its own database's `queue` table at
# startup. ScEdgeInstallApplication (the edge schema installer) exists in the
# code, but neither xinfra.sh nor xcontainers.sh nor install.sh ever invokes it
# (S1-015), so on a fresh environment the edge container crash-loops. This
# probe drives the real chain entry point (`bash script/xinfra.sh seed` for
# both profiles) inside a sandbox whose docker/mvn/java are mocks, and asserts:
#
#   A. seeding a fresh containers-profile environment invokes
#      com.sconnect.server.ScEdgeInstallApplication (exit 0)
#   B. the invocation runs on the edge module classpath
#      (deliverable/edgeruntime/src/application/target/classes)
#   C. the installer's --install.data_dir stage carries the edge dao SQL —
#      schema-entities.sql byte-identical to the edge dao resource, defining
#      the `queue` table and `cloud_event` (a table only the edge schema
#      defines; core's dao also has `queue`) — plus core's system JSON and the
#      edge cassandra CQL: the staging recipe DevOps validated by hand in
#      S1-015 (sprints/S1/runs/S1-015/edge_install_bypass.sh)
#   D. the invocation's SPRING_DATASOURCE_URL targets the sconnect_edge
#      database on the profile's own published port (28250 containers /
#      28150 dev)
#   E. after the mocked installer ran, the edge database reports installed
#      (queue table marker) — the real installer's outcome (95 tables incl
#      queue, DevOps logs/edge-install.out), simulated
#   F. re-seeding is idempotent: no installer runs again
#   G. seeding a core-initialised / edge-empty database (the live S1-015
#      situation) still installs the edge schema
#   H. the core installer (SconnectInstallApplication) still runs exactly once
#      on a fresh core database — the chain's existing behaviour must not
#      regress
#
# Exit codes: 0 every assertion passes, 1 at least one failed.
# Not registered in script/test/run.sh (QA-frozen); run directly:
#   bash script/test/deploy/edge-schema-install.test.sh
set -uo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../.." && pwd)"

pass=0
fail=0
sandbox=""
state=""

ok()  { pass=$((pass + 1)); printf 'PASS  %s\n' "$1"; }
bad() { fail=$((fail + 1)); printf 'FAIL  %s\n' "$1"; }

assert_eq() { # label actual expected
  if [ "$2" = "$3" ]; then ok "$1"; else bad "$1 (expected [$3], got [$2])"; fi
}

assert_file() {
  if [ -e "$2" ]; then ok "$1"; else bad "$1 (missing: $2)"; fi
}

assert_grep() { # label pattern file
  if [ -f "$3" ] && grep -qE "$2" "$3"; then ok "$1"
  else bad "$1 (pattern [$2] not found in $3)"; fi
}

# --- sandbox -----------------------------------------------------------------
# Only the files the seed path reads are staged: script/xinfra.sh and its
# helpers, deploy.env, install.sh, the (optional) install-edge.sh under test,
# the data/schema trees the installers stage, and compiled-module markers so
# the seed flow skips build.sh. The account file is a fake: load_config only
# requires SC_ADMIN_EMAIL and INFRA_PG_PASSWORD to be non-empty, so no real
# credential ever enters the sandbox.
build_sandbox() {
  sandbox="$(mktemp -d "${TMPDIR:-/tmp}/s1017-edge-schema.XXXXXX")"
  state="$sandbox/state"
  mkdir -p "$sandbox/script/deploy" "$sandbox/mocks" "$sandbox/state/java" "$sandbox/state/db"

  cp "$root/script/xinfra.sh" "$root/script/_deploy-common.sh" "$sandbox/script/"
  cp "$root/script/deploy/deploy.env" "$root/script/deploy/install.sh" "$sandbox/script/deploy/"
  mkdir -p "$sandbox/script/deploy/env"
  cp "$root/script/deploy/env/core.env" "$root/script/deploy/env/edge.env" "$sandbox/script/deploy/env/"
  [ ! -f "$root/script/deploy/install-edge.sh" ] || \
    cp "$root/script/deploy/install-edge.sh" "$sandbox/script/deploy/"

  cat > "$sandbox/script/xaccount" <<'EOF'
SC_ADMIN_EMAIL=deploy-test@sconnect.org
SC_ADMIN_PASSWORD=deploy-test-password
INFRA_PG_USER=postgres
INFRA_PG_PASSWORD=deploy-test-password
INFRA_PG_DB=sconnect
EOF

  mkdir -p "$sandbox/deliverable/core/src/application/src/main/data"
  cp -r "$root/deliverable/core/src/application/src/main/data/." \
    "$sandbox/deliverable/core/src/application/src/main/data/"
  for mod in core edgeruntime; do
    mkdir -p "$sandbox/deliverable/$mod/src/dao/src/main/resources"
    cp -r "$root/deliverable/$mod/src/dao/src/main/resources/sql" \
      "$sandbox/deliverable/$mod/src/dao/src/main/resources/"
    cp -r "$root/deliverable/$mod/src/dao/src/main/resources/cassandra" \
      "$sandbox/deliverable/$mod/src/dao/src/main/resources/"
  done
  mkdir -p "$sandbox/deliverable/core/src/application/target/classes"
  mkdir -p "$sandbox/deliverable/edgeruntime/src/application/target/classes"

  write_mocks
}

reset_state() {
  rm -rf "$sandbox/state"
  mkdir -p "$sandbox/state/java" "$sandbox/state/db"
}

# --- mocks -------------------------------------------------------------------
write_mocks() {
  # docker: infra probes answer "all seven services running and healthy";
  # psql probes report per-database installation state from $state/db.
  cat > "$sandbox/mocks/docker" <<'MOCK'
#!/usr/bin/env bash
set -uo pipefail
state="${SC_DEPLOY_TEST_STATE:?SC_DEPLOY_TEST_STATE not set}"
cmd="${1:-}"; shift || true
case "$cmd" in
  ps)
    proj="${COMPOSE_PROJECT_NAME:-sconnect}"
    for s in postgres redis zookeeper cassandra kafka-1 kafka-2 kafka-3; do
      echo "$proj-$s-1"
    done
    ;;
  inspect)
    echo healthy
    ;;
  exec)
    db=""
    sql=""
    prev=""
    for a in "$@"; do
      [ "$prev" = "-d" ] && db="$a"
      sql="$a"
      prev="$a"
    done
    if [ -z "$db" ]; then
      echo "mock docker exec: no -d <db> in: $*" >&2
      exit 64
    fi
    # Faithful psql answers: the edge guard selects 'ready'/'empty', the core
    # guard selects 'empty' or a row count; both keyed on the same state dir.
    if [ -e "$state/db/$db" ]; then
      if [ "${sql#*to_regclass}" != "$sql" ]; then echo ready; else echo 1; fi
    else
      echo empty
    fi
    ;;
  *)
    echo "mock docker: unsupported command: $cmd" >&2
    exit 64
    ;;
esac
MOCK

  # mvn: only dependency:build-classpath is expected; write the requested
  # output file (the classpath file the installers turn into a JDK args file).
  cat > "$sandbox/mocks/mvn" <<'MOCK'
#!/usr/bin/env bash
set -uo pipefail
state="${SC_DEPLOY_TEST_STATE:?SC_DEPLOY_TEST_STATE not set}"
out=""
pom=""
prev=""
for a in "$@"; do
  case "$a" in
    -Dmdep.outputFile=*) out="${a#-Dmdep.outputFile=}" ;;
  esac
  [ "$prev" = "-f" ] && pom="$a"
  prev="$a"
done
if [ -z "$out" ]; then
  echo "mock mvn: no -Dmdep.outputFile in: $*" >&2
  exit 64
fi
printf '%s' "$state/stub.jar" > "$out"
printf 'mvn -f %s %s\n' "$pom" "$*" >> "$state/mvn.log"
MOCK

  # java: record main class, classpath, arguments and installer-relevant env
  # into $state/java.log (one ===INV=== block per invocation); simulate the
  # installer outcome by marking the target database installed, the edge one
  # specifically with a `queue` table marker.
  cat > "$sandbox/mocks/java" <<'MOCK'
#!/usr/bin/env bash
set -uo pipefail
state="${SC_DEPLOY_TEST_STATE:?SC_DEPLOY_TEST_STATE not set}"
cp_value=""
main=""
declare -a args=()
for a in "$@"; do
  case "$a" in
    @*)
      f="${a#@}"
      if [ ! -f "$f" ]; then
        echo "mock java: args file missing: $f" >&2
        exit 64
      fi
      cp_value="$(sed -n '2{s/^"//;s/"$//;p}' "$f")"
      ;;
    -*) args+=("$a") ;;
    *)
      if [ -z "$main" ]; then main="$a"; else args+=("$a"); fi
      ;;
  esac
done
if [ -z "$main" ]; then
  echo "mock java: no main class in: $*" >&2
  exit 64
fi
{
  echo "===INV==="
  echo "main=$main"
  echo "cp=$cp_value"
  for a in "${args[@]}"; do echo "arg $a"; done
  for v in SPRING_DATASOURCE_URL SPRING_DATASOURCE_USERNAME INSTALL_DATA_DIR \
           SPRING_CONFIG_NAME SPRING_PROFILES_ACTIVE SX_PROFILE; do
    eval "val=\${$v-}"
    echo "env $v=$val"
  done
} >> "$state/java.log"

data_dir="$(printf '%s\n' "${args[@]}" | sed -n 's/^--install.data_dir=//p' | head -1)"
case "$main" in
  com.sconnect.server.SconnectInstallApplication)
    : > "$state/db/sconnect"
    printf 'core staged sql files: %s\n' "$(ls "$data_dir/sql" 2>/dev/null | wc -l)" >> "$state/java.log"
    ;;
  com.sconnect.server.ScEdgeInstallApplication)
    mkdir -p "$state/db/sconnect_edge"
    : > "$state/db/sconnect_edge/queue"
    printf 'edge staged sql files: %s\n' "$(ls "$data_dir/sql" 2>/dev/null | wc -l)" >> "$state/java.log"
    printf 'edge staged CREATE TABLE: %s\n' \
      "$(cat "$data_dir"/sql/*.sql 2>/dev/null | grep -cE '^CREATE TABLE' || true)" >> "$state/java.log"
    ;;
esac
echo "mock java: $main"
MOCK
  chmod +x "$sandbox/mocks/docker" "$sandbox/mocks/mvn" "$sandbox/mocks/java"
}

# --- harness -----------------------------------------------------------------
run_seed() { # $1: extra xinfra args ("" | "--profile=dev")
  (
    cd "$sandbox" || exit 64
    export PATH="$sandbox/mocks:$PATH"
    export SC_DEPLOY_TEST_STATE="$state"
    bash script/xinfra.sh $1 seed
  ) >"$state/seed.out" 2>"$state/seed.err"
}

count_inv() { # $1: main class fqcn
  [ -f "$state/java.log" ] || { echo 0; return 0; }
  awk -v RS='===INV===' -v m="main=$1" 'index($0, m) { n++ } END { print n + 0 }' \
    "$state/java.log"
}

inv_field() { # $1: main class fqcn, $2: record field ("arg ..." / "env X")
  [ -f "$state/java.log" ] || return 0
  awk -v RS='===INV===' -v m="main=$1" -v f="$2" '
    index($0, m) {
      n = split($0, lines, "\n")
      for (i = 1; i <= n; i++)
        if (index(lines[i], f) == 1) { print substr(lines[i], length(f) + 1); exit }
    }' "$state/java.log"
}

cleanup() { [ -z "$sandbox" ] || rm -rf "$sandbox"; }
sandbox_dump() { printf 'sandbox kept for inspection: %s\n' "$sandbox"; }

# === scenario A–B, H: fresh containers-profile environment =====================
echo "=== A/B/H: containers profile, fresh databases ==="
build_sandbox
reset_state

run_seed ""
seed_rc=$?
# === S1R-06 QA diagnostic capture (frozen file untouched; copy-only probe) ===
diag="$sandbox-diag"; mkdir -p "$diag"
cp -f "$state/seed.out"  "$diag/seed-A.out"  2>/dev/null
cp -f "$state/seed.err"  "$diag/seed-A.err"  2>/dev/null
cp -f "$state/java.log"  "$diag/java-A.log"  2>/dev/null
cp -f "$state/mvn.log"   "$diag/mvn-A.log"   2>/dev/null
ls -laR "$state" > "$diag/ls-A.txt" 2>/dev/null
echo "DIAG: scenario A seed_rc=$seed_rc captured to $diag"

assert_eq "A1 seed exits 0" "$seed_rc" "0"
assert_eq "H1 core installer invoked exactly once" \
  "$(count_inv com.sconnect.server.SconnectInstallApplication)" "1"
assert_eq "A2 edge installer invoked exactly once" \
  "$(count_inv com.sconnect.server.ScEdgeInstallApplication)" "1"

edge_cp="$(inv_field com.sconnect.server.ScEdgeInstallApplication "cp=")"
case "$edge_cp" in
  *edgeruntime/src/application/target/classes*) ok "B1 edge classpath is the edge module" ;;
  *) bad "B1 edge classpath is the edge module (cp: $edge_cp)" ;;
esac

edge_stage="$(inv_field com.sconnect.server.ScEdgeInstallApplication "arg --install.data_dir=")"
if [ -n "$edge_stage" ] && [ -d "$edge_stage" ]; then
  ok "C1 edge installer given an existing --install.data_dir"
  assert_eq "C2 stage carries the 8 edge dao sql files" \
    "$(ls "$edge_stage/sql" 2>/dev/null | wc -l)" "8"
  assert_eq "C3 stage schema-entities.sql is byte-identical to the edge dao resource" \
    "$(cmp -s "$edge_stage/sql/schema-entities.sql" \
      "$root/deliverable/edgeruntime/src/dao/src/main/resources/sql/schema-entities.sql" \
      && echo same || echo differs)" "same"
  assert_grep "C4 staged schema defines the queue table" \
    'CREATE TABLE IF NOT EXISTS queue \(' "$edge_stage/sql/schema-entities.sql"
  assert_grep "C5 staged schema defines the edge-only cloud_event table" \
    'CREATE TABLE IF NOT EXISTS cloud_event \(' "$edge_stage/sql/schema-entities.sql"
  assert_file "C6 stage carries core system json (data dir overlay)" "$edge_stage/json"
  assert_eq "C7 stage carries the edge cassandra cql" \
    "$(ls "$edge_stage/cassandra" 2>/dev/null | wc -l)" "3"
else
  bad "C1 edge installer given an existing --install.data_dir (got: $edge_stage)"
  for n in C2 C3 C4 C5 C6 C7; do bad "$n (skipped: no stage)"; done
fi

edge_url="$(inv_field com.sconnect.server.ScEdgeInstallApplication "env SPRING_DATASOURCE_URL=")"
assert_eq "D1 edge installer targets sconnect_edge on the containers port" \
  "$edge_url" "jdbc:postgresql://localhost:28250/sconnect_edge"

assert_file "E1 sconnect_edge reports installed (queue table marker)" \
  "$state/db/sconnect_edge/queue"

# B: second seed must not run any installer again
cp "$state/java.log" "$state/java.log.run1"
run_seed ""
assert_eq "F1 second seed exits 0" "$?" "0"
if cmp -s "$state/java.log.run1" "$state/java.log"; then
  ok "F2 second seed runs no installer (idempotent)"
else
  bad "F2 second seed runs no installer (idempotent)"
fi

# === scenario G: core installed, edge empty (live S1-015 situation) ============
echo "=== G: core database initialised, edge database empty ==="
reset_state
: > "$state/db/sconnect"
run_seed ""
assert_eq "G1 seed exits 0" "$?" "0"
assert_eq "G2 core installer not invoked again" \
  "$(count_inv com.sconnect.server.SconnectInstallApplication)" "0"
assert_eq "G3 edge installer invoked" \
  "$(count_inv com.sconnect.server.ScEdgeInstallApplication)" "1"

# === D-dev: fresh dev-profile environment =============================
echo "=== D-dev: dev profile, fresh databases ==="
reset_state
run_seed "--profile=dev"
assert_eq "D2 dev seed exits 0" "$?" "0"
dev_url="$(inv_field com.sconnect.server.ScEdgeInstallApplication "env SPRING_DATASOURCE_URL=")"
assert_eq "D3 edge installer targets sconnect_edge on the dev port" \
  "$dev_url" "jdbc:postgresql://localhost:28150/sconnect_edge"
assert_eq "D4 dev seed installs the edge schema" \
  "$(count_inv com.sconnect.server.ScEdgeInstallApplication)" "1"

# === D-containers: explicit --profile=containers (the xcontainers.sh up
# --seed shape, which passes the profile instead of relying on the default) ===
echo "=== D-containers: explicit --profile=containers, fresh databases ==="
reset_state
run_seed "--profile=containers"
assert_eq "D5 explicit containers seed exits 0" "$?" "0"
assert_eq "D6 explicit containers profile installs the edge schema" \
  "$(count_inv com.sconnect.server.ScEdgeInstallApplication)" "1"
cnt_url="$(inv_field com.sconnect.server.ScEdgeInstallApplication "env SPRING_DATASOURCE_URL=")"
assert_eq "D7 explicit containers profile targets the containers port" \
  "$cnt_url" "jdbc:postgresql://localhost:28250/sconnect_edge"

echo
echo "=== summary: $pass passed, $fail failed ==="
if [ "$fail" -gt 0 ]; then
  echo "seed stdout: $state/seed.out"
  echo "seed stderr: $state/seed.err"
  echo "java log:    $state/java.log"
  sandbox_dump
  exit 1
fi
cleanup
exit 0
