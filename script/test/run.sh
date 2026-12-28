#!/usr/bin/env bash
# Every automated test this repository has, behind one command.
#
#   script/test/run.sh              # all suites
#   script/test/run.sh java         # module tests (JUnit, no server, no database)
#   script/test/run.sh api          # project-level API contracts
#   script/test/run.sh parity       # alignment with the upstream release
#   script/test/run.sh ui           # interface contracts (+ browser tests when available)
#   script/test/run.sh sim          # simulation kernel behaviour (needs pandapower)
#   script/test/run.sh list         # what each suite covers
#
# Nothing here starts ThingsBoard. The Java tests use mocks, the Python suites read
# sources, and the optional browser tests answer every `/api/**` call from fixtures.
set -uo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
cd "$root"

# The tests added for this product. The inherited upstream suite is larger and needs
# infrastructure (Cassandra, Kafka) for parts of it, so it is opt-in through `java-all`.
module_tests=(
  "common/data:PermissionModelTest,SchedulerScheduleTest"
  "common/transport/mqtt:MqttTopicMatchingTest"
  "common/transport/lwm2m:LwM2MTopicParsingTest"
  "application:ReportStoreContractTest,CustomerAssignmentRoutesTest,SimulationControllerTest,SimulationServiceReapTest,SimulationServiceContractTest,SimulationControllerPiiMaskingTest,SimulationControllerRunIdCorrelationTest"
  "common/queue:PropertyUtilsTest,QueueKeyTest,PartitionChangeEventTest"
)

failed=()
passed=()

run_suite() {
  local name="$1"
  shift
  echo
  echo "=== $name"
  if "$@"; then
    passed+=("$name")
  else
    failed+=("$name")
  fi
}

deploy_tests() {
  local status=0 test
  for test in "$root"/script/test/deploy/*.test.sh; do
    [[ -e "$test" ]] || return 0
    echo "--- $(basename "$test")"
    if ! bash "$test"; then
      status=1
    fi
  done
  return $status
}

lockfile_tests() {
  # Needs network access to the npm registry. Evidence for S1-007/D2 lives in
  # sprints/S1/runs/S1-007/logs/ (pass --report on manual invocations).
  python3 script/test/deploy/lockfile_integrity_check.py
}

java_tests() {
  local status=0
  # Local runs use offline Maven (deps are already cached). CI sets
  # SC_TEST_ONLINE=1 because a fresh runner has not downloaded surefire's
  # runtime provider or the build plugins yet — offline mode fails there.
  local mvn_mode=(-o)
  if [ "${SC_TEST_ONLINE:-0}" = "1" ]; then mvn_mode=(); fi
  # git-commit-id cannot resolve HEAD in a linked worktree checkout and aborts
  # the application module (S1-004 run 8 / S1-007 D4b); skip it there.
  # MAVEN_GITCOMMITID_SKIP=true|false overrides the detection.
  local skip_args
  skip_args="$(mvn_gitcommitid_args)"
  for entry in "${module_tests[@]}"; do
    local module="${entry%%:*}"
    local tests="${entry#*:}"
    echo "--- $module: $tests"
    if ! mvn "${mvn_mode[@]}" -q -f deliverable/core/src/pom.xml -pl "$module" \
        $skip_args -Dtest="$tests" -DfailIfNoSpecifiedTests=false test >/tmp/sc-test.log 2>&1; then
      echo "    FAILED"
      grep -E "Tests run:|ERROR\]|FAILURE" /tmp/sc-test.log | head -20
      status=1
    else
      grep -E "Tests run:" /tmp/sc-test.log | tail -1
    fi
  done
  return $status
}

# See java_tests: worktree-aware skip of the git-commit-id plugin.
mvn_gitcommitid_args() {
  case "${MAVEN_GITCOMMITID_SKIP:-}" in
    true|TRUE|1|yes)  printf '%s' '-Dmaven.gitcommitid.skip=true';  return ;;
    false|FALSE|0|no) return ;;
  esac
  local git_dir common_dir
  git_dir="$(cd "$root" && git rev-parse --path-format=absolute --git-dir 2>/dev/null)" || return 0
  common_dir="$(cd "$root" && git rev-parse --path-format=absolute --git-common-dir 2>/dev/null)" || return 0
  if [ "$git_dir" != "$common_dir" ]; then
    printf '%s' '-Dmaven.gitcommitid.skip=true'
  fi
  return 0
}

java_tests_all() {
  echo "--- full reactor (upstream tests included; needs the backing services)"
  mvn -o -f deliverable/core/src/pom.xml test
}

api_tests() {
  python3 -m unittest discover -s script/test -p 'test_api_contract.py' -v
}

parity_tests() {
  python3 -m unittest discover -s script/test -p 'test_parity.py' -v
}

ui_contract_tests() {
  python3 -m unittest discover -s script/test -p 'test_ui_contract.py' -v
}

# The simulation kernel's own behaviour tests live next to the kernel, not under
# script/test, because they import the kernel module directly. They need pandapower,
# so they run only when a suitable interpreter is configured or on PATH.
simulation_tests() {
  local py="${SIMULATION_PYTHON_EXECUTABLE:-python3}"
  if ! command -v "$py" >/dev/null 2>&1 && [[ ! -x "$py" ]]; then
    echo "skipped: \$SIMULATION_PYTHON_EXECUTABLE is not an executable path"
    return 0
  fi
  if ! "$py" -c "import pytest, pandapower" >/dev/null 2>&1; then
    echo "skipped: $py lacks pytest or pandapower (see script/simulation/README.md)"
    return 0
  fi
  "$py" -m pytest script/simulation -q
}

ui_simulation_tests() {
  node --experimental-vm-modules --test script/test/simulation-ui.test.mjs
}

ui_browser_tests() {
  if [[ ! -e "deliverable/webconsole/src/node_modules/@playwright/test" ]]; then
    echo "skipped: @playwright/test is not installed"
    echo "  pnpm add -D @playwright/test && pnpm exec playwright install chromium"
    return 0
  fi
  if ! curl -fsS -o /dev/null "http://localhost:3001"; then
    echo "skipped: the console dev server is not on http://localhost:3001 (pnpm dev:sconnect)"
    return 0
  fi
  ( cd deliverable/webconsole/src && \
    PLAYWRIGHT_BASE_URL=http://localhost:3001 pnpm exec playwright test ../../script/test/ui )
}

usage() {
  # The header comment only: stop at the first non-comment line.
  sed -n '2,${/^[^#]/q;p;}' "${BASH_SOURCE[0]}" | sed 's/^# \{0,1\}//'
}

case "${1:-all}" in
  list)
    usage
    echo
    echo "module tests:"
    for entry in "${module_tests[@]}"; do echo "  ${entry%%:*}: ${entry#*:}"; done
    exit 0
    ;;
  java) run_suite "java module tests" java_tests ;;
  java-all) run_suite "java reactor" java_tests_all ;;
  deploy) run_suite "deploy script unit tests" deploy_tests ;;
  lockfile) run_suite "webconsole lockfile integrity (network)" lockfile_tests ;;
  api) run_suite "api contracts" api_tests ;;
  parity) run_suite "upstream parity" parity_tests ;;
  ui) run_suite "interface contracts" ui_contract_tests; run_suite "simulation UI behaviour" ui_simulation_tests; run_suite "browser tests" ui_browser_tests ;;
  sim) run_suite "simulation kernel" simulation_tests ;;
  all)
    run_suite "java module tests" java_tests
    run_suite "api contracts" api_tests
    run_suite "upstream parity" parity_tests
    run_suite "interface contracts" ui_contract_tests
    run_suite "simulation UI behaviour" ui_simulation_tests
    run_suite "browser tests" ui_browser_tests
    run_suite "simulation kernel" simulation_tests
    run_suite "deploy script unit tests" deploy_tests
    ;;
  *) usage; exit 2 ;;
esac

echo
echo "== summary"
for name in "${passed[@]:-}"; do [[ -n "$name" ]] && echo "  ok      $name"; done
for name in "${failed[@]:-}"; do [[ -n "$name" ]] && echo "  FAILED  $name"; done
if [[ ${#failed[@]} -gt 0 ]]; then
  exit 1
fi
echo "all suites passed"
