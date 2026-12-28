#!/usr/bin/env bash
# End-to-end smoke test for the full topology.
#
#   script/deploy/smoke.sh                 # assert everything that is running
#   script/deploy/smoke.sh --provision-edge # also create an edge and print its
#                                           # routing key/secret for env/edge.env
#   script/deploy/smoke.sh --downlink       # alias of --scenario=integrations
#   script/deploy/smoke.sh --scenario=alarm # run one capability scenario, see
#                                           # script/deploy/scenarios.py --list
#
# Each section maps to one module and fails on its own assertion, so a broken
# link in the chain is reported instead of a single opaque FAILED.
set -uo pipefail

deploy_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
root="$(cd "$deploy_dir/../.." && pwd)"
# shellcheck disable=SC1091
set -a; . "$deploy_dir/deploy.env"; set +a

core_url="${CORE_URL:-http://localhost:${CORE_HTTP_PORT}}"
http_transport_url="${HTTP_TRANSPORT_URL:-http://localhost:${TRANSPORT_HTTP_PORT}}"
mqtt_transport_url="http://localhost:${TRANSPORT_MQTT1_HTTP_PORT}"
edge_url="http://localhost:${EDGE_HTTP_PORT}"

tenant_user="${SC_TENANT_USER:-tenant@sconnect.org}"
tenant_password="${SC_TENANT_PASSWORD:-<demo-placeholder-masked>}"

failures=0
pass() { printf '  [ok]   %s\n' "$1"; }
fail() { printf '  [FAIL] %s\n' "$1"; failures=$((failures + 1)); }
skip() { printf '  [skip] %s\n' "$1"; }

docker_cmd() {
  if docker info >/dev/null 2>&1; then
    docker "$@"
  else
    sg docker -c "docker $(printf '%q ' "$@")"
  fi
}

json_field() {
  python3 -c 'import json,sys;print(json.load(sys.stdin).get(sys.argv[1],""))' "$1" 2>/dev/null
}

http_code() {
  curl -s -o /dev/null -w '%{http_code}' --max-time 10 "$@" 2>/dev/null
}

echo "== dependency layer"
if docker_cmd compose -f "$compose" ps -a --format '{{.Service}} {{.State}}' >/tmp/sc-stack-ps 2>/dev/null; then
  for svc in postgres redis zookeeper cassandra cassandra-init kafka-1 kafka-2 kafka-3; do
    state="$(awk -v s="$svc" '$1 == s {print $2}' /tmp/sc-stack-ps | head -n1)"
    if [[ -z "$state" ]]; then
      fail "$svc not created"
    elif [[ "$svc" == "cassandra-init" ]]; then
      # One-shot schema job: running means it is still applying, exited means done.
      if [[ "$state" == "running" ]]; then
        pass "$svc running"
      else
        code="$(docker_cmd inspect --format '{{.State.ExitCode}}' sconnect-stack-cassandra-init-1 2>/dev/null)"
        if [[ "${code:-1}" == "0" ]]; then pass "$svc (exit 0)"; else fail "$svc (exit ${code:-unknown})"; fi
      fi
    elif [[ "$state" == "running" ]]; then
      pass "$svc running"
    else
      fail "$svc $state"
    fi
  done
else
  fail "docker compose unavailable"
fi

echo "== core"
login_body="$(curl -s --max-time 10 -X POST "$core_url/api/auth/login" \
  -H 'Content-Type: application/json' \
  -d "{\"username\":\"$tenant_user\",\"password\":\"$tenant_password\"}" 2>/dev/null)"
token="$(printf '%s' "$login_body" | json_field token)"
if [[ -n "$token" ]]; then
  pass "login as $tenant_user"
else
  fail "login as $tenant_user (check core log: script/deploy/logs/core.log)"
fi

if [[ "$(http_code "$core_url/actuator/health")" == "200" ]]; then
  pass "health endpoint"
else
  fail "health endpoint"
fi

echo "== connectivity"
# Only the http transport exposes an actuator endpoint; mqtt is checked on its
# socket below, because its process does not start a web server.
if [[ "$(http_code "$http_transport_url/actuator/health")" == "200" ]]; then
  pass "http transport"
else
  fail "http transport ($http_transport_url)"
fi
for name in coap lwm2m snmp; do
  if [[ -f "$deploy_dir/pids/transport-$name.pid" ]]; then
    pass "$name transport process started"
  else
    skip "$name transport not started"
  fi
done

# coap, lwm2m and snmp only open UDP sockets and start no web server, so the
# port is the evidence - a pid file says nothing about a listener that failed to
# bind after startup.
udp_listening() {
  ss -lun 2>/dev/null | grep -q ":$1 "
}
declare -A udp_ports=([coap]=5683 [lwm2m]=5685 [snmp]=1620)
for name in coap lwm2m snmp; do
  if [[ -f "$deploy_dir/pids/transport-$name.pid" ]]; then
    if udp_listening "${udp_ports[$name]}"; then
      pass "$name listener (${udp_ports[$name]}/udp)"
    else
      fail "$name listener (${udp_ports[$name]}/udp)"
    fi
  fi
done

# The MQTT transport has no HTTP endpoint, so liveness has to be probed on the
# socket itself. Without this a dead listener stays invisible for the whole run.
if (timeout 2 bash -c '</dev/tcp/127.0.0.1/1883') 2>/dev/null; then
  pass "mqtt listener (1883)"
else
  fail "mqtt listener (1883)"
fi

echo "== integration executor"
# The executor is started by script/deploy/run.sh, not by compose: it carries the
# integration library and runs the integrations the core stores.
if [[ -f "$deploy_dir/pids/integration-executor.pid" ]]; then
  pass "integration executor process started"
  if (timeout 2 bash -c '</dev/tcp/127.0.0.1/8091') 2>/dev/null; then
    pass "integration executor http (8091)"
  else
    fail "integration executor http (8091)"
  fi
  if [[ -n "$token" ]]; then
    if [[ "$(http_code -H "X-Authorization: Bearer $token" "$core_url/api/integrations?pageSize=10&page=0")" == "200" ]]; then
      pass "integration list api"
    else
      fail "integration list api"
    fi
    # A webhook to an unknown routing key must be rejected, which proves the HTTP
    # integration controller is wired without depending on provisioning one. The
    # key cannot be resolved to a tenant, so the error surfaces as 500 rather than
    # 404; any non-2xx answer proves the endpoint is live and guarded.
    code="$(http_code -X POST -H 'Content-Type: application/json' -d '{"probe":1}' \
      "http://localhost:8091/api/v1/integrations/http/smoke-unknown-key")"
    if [[ "$code" == 2* ]]; then
      fail "http integration endpoint accepted an unknown routing key ($code)"
    elif [[ -n "$code" && "$code" != "000" ]]; then
      pass "http integration endpoint rejects unknown routing key ($code)"
    else
      fail "http integration endpoint unreachable"
    fi
  fi
else
  skip "integration executor not started"
fi

echo "== device data path (transport -> kafka -> core -> cassandra)"
if [[ -n "$token" ]]; then
  device_body="$(curl -s --max-time 10 -X POST "$core_url/api/device" \
    -H "X-Authorization: Bearer $token" -H 'Content-Type: application/json' \
    -d '{"name":"smoke-device","type":"default"}' 2>/dev/null)"
  device_id="$(printf '%s' "$device_body" | python3 -c 'import json,sys;d=json.load(sys.stdin);print(d.get("id",{}).get("id",""))' 2>/dev/null)"

  if [[ -n "$device_id" ]]; then
    pass "device created ($device_id)"
  else
    # Re-use the previous run's device so the script stays idempotent.
    device_id="$(curl -s --max-time 10 "$core_url/api/tenant/devices?deviceName=smoke-device" \
      -H "X-Authorization: Bearer $token" | python3 -c 'import json,sys;d=json.load(sys.stdin);print(d.get("id",{}).get("id",""))' 2>/dev/null)"
    [[ -n "$device_id" ]] && pass "device found ($device_id)" || fail "device create/find"
  fi

  access_token="$(curl -s --max-time 10 "$core_url/api/device/$device_id/credentials" \
    -H "X-Authorization: Bearer $token" | json_field credentialsId)"
  if [[ -n "$access_token" ]]; then
    pass "device credentials"
  else
    fail "device credentials"
  fi

  if [[ -n "$access_token" ]]; then
    if [[ "$(http_code -X POST "$http_transport_url/api/v1/$access_token/telemetry" \
        -H 'Content-Type: application/json' -d '{"temperature":42}')" == "200" ]]; then
      pass "telemetry accepted by http transport"
    else
      fail "telemetry accepted by http transport"
    fi

    value=""
    for _ in 1 2 3 4 5 6 7 8 9 10; do
      sleep 1
      value="$(curl -s --max-time 10 \
        "$core_url/api/plugins/telemetry/DEVICE/$device_id/values/timeseries?keys=temperature" \
        -H "X-Authorization: Bearer $token" \
        | python3 -c 'import json,sys;d=json.load(sys.stdin);v=(d.get("temperature") or [{}])[0].get("value");print("" if v is None else v)' 2>/dev/null)"
      [[ -n "$value" ]] && break
    done
    if [[ -n "$value" ]]; then
      pass "timeseries read back (temperature=$value)"
    else
      fail "timeseries read back"
    fi

    # Same round trip through the MQTT listener: a socket probe alone would not
    # tell whether the broker accepts and routes a real PUBLISH.
    if python3 "$deploy_dir/mqtt_publish.py" 127.0.0.1 1883 "$access_token" \
        v1/devices/me/telemetry '{"mqttTemperature":43}' 2>/dev/null; then
      pass "telemetry accepted by mqtt transport"
    else
      fail "telemetry accepted by mqtt transport"
    fi

    value=""
    for _ in 1 2 3 4 5 6 7 8 9 10; do
      sleep 1
      value="$(curl -s --max-time 10 \
        "$core_url/api/plugins/telemetry/DEVICE/$device_id/values/timeseries?keys=mqttTemperature" \
        -H "X-Authorization: Bearer $token" \
        | python3 -c 'import json,sys;d=json.load(sys.stdin);v=(d.get("mqttTemperature") or [{}])[0].get("value");print("" if v is None else v)' 2>/dev/null)"
      [[ -n "$value" ]] && break
    done
    if [[ -n "$value" ]]; then
      pass "mqtt timeseries read back (mqttTemperature=$value)"
    else
      fail "mqtt timeseries read back"
    fi
  fi
else
  skip "device data path (no token)"
fi

echo "== edgeruntime"
if [[ "$(http_code "$edge_url/actuator/health")" == "200" ]]; then
  pass "edge health endpoint"
else
  skip "edge not started"
fi

# The edge publishes what its devices report, so its own MQTT listener is part of
# the sync contract and needs the same socket level check.
if (timeout 2 bash -c '</dev/tcp/127.0.0.1/11883') 2>/dev/null; then
  pass "edge mqtt listener (11883)"
else
  skip "edge mqtt listener (11883) not listening"
fi

scenarios=()
for argument in "$@"; do
  case "$argument" in
    --scenario=*) scenarios+=("${argument#*=}") ;;
    --downlink) scenarios+=(integrations) ;;
  esac
done

for scenario in "${scenarios[@]:-}"; do
  [[ -n "$scenario" ]] || continue
  # Each scenario provisions its own fixtures and is safe to re-run, so this is a
  # capability regression check that needs no browser.
  if python3 "$deploy_dir/scenarios.py" "$scenario"; then
    pass "scenario $scenario"
  else
    fail "scenario $scenario"
  fi
done

if [[ "${1:-}" == "--provision-edge" ]]; then
  echo "== edge provisioning"
  if [[ -n "$token" ]]; then
    edge_body="$(curl -s --max-time 10 -X POST "$core_url/api/edge" \
      -H "X-Authorization: Bearer $token" -H 'Content-Type: application/json' \
      -d '{"name":"smoke-edge","type":"default","routingKey":"smoke-edge","secret":"smoke-edge-secret"}' 2>/dev/null)"
    routing_key="$(printf '%s' "$edge_body" | json_field routingKey)"
    secret="$(printf '%s' "$edge_body" | json_field secret)"
    if [[ -n "$routing_key" && -n "$secret" ]]; then
      pass "edge created"
      printf '\n  put these into script/deploy/env/edge.env:\n'
      printf '    CLOUD_ROUTING_KEY=%s\n    CLOUD_ROUTING_SECRET=%s\n\n' "$routing_key" "$secret"
    else
      fail "edge create"
    fi
  else
    skip "edge create (no token)"
  fi
fi

echo
if (( failures > 0 )); then
  echo "smoke: $failures check(s) failed"
  exit 1
fi
echo "smoke: all checks passed"
