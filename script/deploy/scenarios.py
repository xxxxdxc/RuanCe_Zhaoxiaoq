#!/usr/bin/env python3
"""Repeatable end-to-end scenarios, one per capability domain.

Each scenario provisions the fixtures it needs (idempotently), drives the running
topology through the public interfaces, asserts the observable outcome and leaves
the fixtures in place for the next run. Run one directly, or through
`script/deploy/smoke.sh --scenario=<name>`.

    python3 script/deploy/scenarios.py dashboard
    python3 script/deploy/scenarios.py alarm
    python3 script/deploy/scenarios.py rulechain
    python3 script/deploy/scenarios.py integrations
    python3 script/deploy/scenarios.py edge
    python3 script/deploy/scenarios.py --list
"""
import base64
import json
import os
import socket
import ssl
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
import uuid

CORE = os.environ.get("CORE_URL", "http://localhost:28080")
HTTP_TRANSPORT = os.environ.get("HTTP_TRANSPORT_URL", "http://localhost:28081")
EXECUTOR = os.environ.get("EXECUTOR_URL", "http://localhost:28091")
EDGE = "http://localhost:18080"

failures = 0


def pass_(text):
    print(f"  [ok]   {text}")


def skip(text):
    print(f"  [skip] {text}")


def fail(text):
    global failures
    failures += 1
    print(f"  [FAIL] {text}")


def call(method, path, body=None, token=None, base=CORE, raw=False):
    data = None
    headers = {"Content-Type": "application/json"}
    if body is not None:
        data = body if isinstance(body, bytes) else json.dumps(body).encode()
    if token:
        headers["X-Authorization"] = f"Bearer {token}"
    request = urllib.request.Request(base + path, data=data, method=method, headers=headers)
    try:
        with urllib.request.urlopen(request, timeout=25) as response:
            payload = response.read()
            if raw:
                return response.status, payload
            return response.status, (json.loads(payload) if payload else None)
    except urllib.error.HTTPError as error:
        payload = error.read()
        if raw:
            return error.code, payload
        try:
            return error.code, (json.loads(payload) if payload else None)
        except json.JSONDecodeError:
            return error.code, {"raw": payload.decode(errors="replace")}
    except urllib.error.URLError as error:
        return 0, {"error": str(error)}


def login():
    status, body = call("POST", "/api/auth/login", {"username": "tenant@sconnect.org", "password": "<demo-placeholder-masked>"})
    if status != 200:
        raise SystemExit(f"login failed: {status} {body}")
    return body["token"]


def current_user(token):
    status, body = call("GET", "/api/auth/user", token=token)
    return (body or {}).get("id", {}).get("id")


def find(kind, name, token):
    status, page = call("GET", f"/api/{kind}?pageSize=100&page=0", token=token)
    for item in (page or {}).get("data") or []:
        if item.get("name") == name or item.get("title") == name:
            return item
    return None


def ensure_device(token, name, profile_id=None):
    status, device = call(
        "GET", f"/api/tenant/devices?deviceName={urllib.parse.quote(name)}", token=token
    )
    if status == 200 and (device or {}).get("id"):
        return device
    body = {"name": name, "type": "default"}
    if profile_id:
        body["deviceProfileId"] = {"entityType": "DEVICE_PROFILE", "id": profile_id}
    status, device = call("POST", "/api/device", body, token=token)
    if status >= 400:
        raise SystemExit(f"device {name}: {status} {json.dumps(device)[:200]}")
    return device


def device_token(token, device_id):
    status, credentials = call("GET", f"/api/device/{device_id}/credentials", token=token)
    return (credentials or {}).get("credentialsId")


def publish(device_token_value, values):
    return call(
        "POST",
        f"/api/v1/{device_token_value}/telemetry",
        values,
        base=HTTP_TRANSPORT,
    )[0]


def latest(device_id, keys, token):
    status, body = call(
        "GET",
        f"/api/plugins/telemetry/DEVICE/{device_id}/values/timeseries?keys={','.join(keys)}",
        token=token,
    )
    values = {}
    for key, points in (body or {}).items():
        if isinstance(points, list) and points:
            values[key] = points[0].get("value")
    return values


def wait_for(description, predicate, timeout=25.0, interval=1.0):
    deadline = time.time() + timeout
    last = None
    while time.time() < deadline:
        last = predicate()
        if last:
            return last
        time.sleep(interval)
    fail(f"{description} (timed out after {int(timeout)}s)")
    return last


def ensure_profile(token, name, chain_id=None):
    existing = find("deviceProfiles", name, token)
    body = {
        "name": name,
        "type": "DEFAULT",
        "transportType": "DEFAULT",
        "profileData": {
            "configuration": {"type": "DEFAULT"},
            "transportConfiguration": {"type": "DEFAULT"},
        },
    }
    if chain_id:
        body["defaultRuleChainId"] = {"entityType": "RULE_CHAIN", "id": chain_id}
    if existing:
        body["id"] = existing["id"]
        body["createdTime"] = existing.get("createdTime")
        body["version"] = existing.get("version", 1)
    status, profile = call("POST", "/api/deviceProfile", body, token=token)
    if status >= 400:
        raise SystemExit(f"profile {name}: {status} {json.dumps(profile)[:200]}")
    return profile


def ensure_chain(token, name, nodes, connections=None):
    """Creates a rule chain with the given nodes; `nodes` are dicts without ids."""
    existing = find("ruleChains", name, token)
    if not existing:
        status, existing = call("POST", "/api/ruleChain", {"name": name, "type": "CORE", "debugMode": False}, token=token)
        if status >= 400:
            raise SystemExit(f"rule chain {name}: {status} {json.dumps(existing)[:200]}")
    chain_id = existing["id"]["id"]
    # Always overwrite: the nodes are sent without ids, so the save replaces the
    # previous configuration. Checking the node count is not enough, because a
    # changed script keeps the count and would silently keep the old one.
    body = {
        "ruleChainId": {"entityType": "RULE_CHAIN", "id": chain_id},
        "firstNodeIndex": 0,
        "nodes": nodes,
        "connections": connections or [],
        "ruleChainConnections": [],
    }
    status, saved = call("POST", "/api/ruleChain/metadata", body, token=token)
    if status >= 400:
        raise SystemExit(f"rule chain metadata: {status} {json.dumps(saved)[:300]}")
    return existing


def node(type_full_name, name, configuration, layout):
    return {
        "type": type_full_name,
        "name": name,
        "debugMode": False,
        "configurationVersion": 1,
        "configuration": configuration,
        "additionalInfo": layout,
    }


# --------------------------------------------------------------------------- ws
class WebSocket:
    """Minimal RFC 6455 client: enough for one authenticated subscription."""

    def __init__(self, url):
        parsed = urllib.parse.urlparse(url)
        secure = parsed.scheme == "wss"
        port = parsed.port or (443 if secure else 80)
        self.sock = socket.create_connection((parsed.hostname, port), timeout=10)
        if secure:
            self.sock = ssl.create_default_context().wrap_socket(self.sock, server_hostname=parsed.hostname)
        key = base64.b64encode(os.urandom(16)).decode()
        self.sock.sendall(
            (
                f"GET {parsed.path or '/'} HTTP/1.1\r\nHost: {parsed.hostname}:{port}\r\n"
                "Upgrade: websocket\r\nConnection: Upgrade\r\n"
                f"Sec-WebSocket-Key: {key}\r\nSec-WebSocket-Version: 13\r\n\r\n"
            ).encode()
        )
        response = b""
        while b"\r\n\r\n" not in response:
            chunk = self.sock.recv(1)
            if not chunk:
                raise RuntimeError("websocket handshake closed")
            response += chunk
        if b"101" not in response.split(b"\r\n", 1)[0]:
            raise RuntimeError(f"websocket handshake failed: {response[:80]!r}")

    def send(self, text):
        self._send_frame(0x1, text.encode())

    def _send_frame(self, opcode, payload):
        header = bytearray([0x80 | opcode])
        mask = os.urandom(4)
        length = len(payload)
        if length < 126:
            header.append(0x80 | length)
        elif length < 65536:
            header.append(0x80 | 126)
            header += length.to_bytes(2, "big")
        else:
            header.append(0x80 | 127)
            header += length.to_bytes(8, "big")
        header += mask
        self.sock.sendall(bytes(header) + bytes(byte ^ mask[i % 4] for i, byte in enumerate(payload)))

    def _read(self, count):
        data = b""
        while len(data) < count:
            chunk = self.sock.recv(count - len(data))
            if not chunk:
                raise RuntimeError("websocket closed")
            data += chunk
        return data

    def receive(self):
        """Next text message, answering control frames (the server pings)."""
        while True:
            first, second = self._read(2)
            opcode = first & 0x0F
            length = second & 0x7F
            if length == 126:
                length = int.from_bytes(self._read(2), "big")
            elif length == 127:
                length = int.from_bytes(self._read(8), "big")
            payload = self._read(length) if length else b""
            if opcode == 0x9:  # ping
                self._send_frame(0xA, payload)
                continue
            if opcode == 0xA:  # pong
                continue
            if opcode == 0x8:
                raise RuntimeError("websocket closed by the server")
            if opcode == 0x1:
                return json.loads(payload.decode(errors="replace"))

    def close(self):
        try:
            self.sock.close()
        except OSError:
            pass


def ws_connect(token):
    ws = WebSocket("ws://localhost:8080/api/ws")
    ws.send(json.dumps({"authCmd": {"cmdId": 0, "token": token}}))
    return ws


# ------------------------------------------------------------------- scenarios
def scenario_dashboard(token):
    """Alias resolution, time window and the live push of the dashboard widgets."""
    device = ensure_device(token, "Scenario Dashboard Device")
    device_id = device["id"]["id"]
    profile_id = device["deviceProfileId"]["id"]

    # Alias resolution: the viewer resolves a `deviceType` alias through
    # /api/tenant/deviceInfos, which is also what the table widget asks for.
    status, page = call(
        "GET",
        f"/api/tenant/deviceInfos?pageSize=100&page=0&deviceProfileId={profile_id}",
        token=token,
    )
    names = [item.get("name") for item in (page or {}).get("data") or []]
    if status == 200 and "Scenario Dashboard Device" in names:
        pass_("alias resolution finds the device")
    else:
        fail(f"alias resolution ({status}, {names[:3]})")

    # Time window: two points, only the recent one inside the window.
    now = int(time.time() * 1000)
    transport_token = device_token(token, device_id)
    publish(transport_token, {"windowKey": 1})
    time.sleep(0.2)
    publish(transport_token, {"windowKey": 2})
    start = now - 5000
    end = int(time.time() * 1000) + 5000
    status, points = call(
        "GET",
        f"/api/plugins/telemetry/DEVICE/{device_id}/values/timeseries"
        f"?keys=windowKey&startTs={start}&endTs={end}&limit=100",
        token=token,
    )
    count = len(((points or {}).get("windowKey")) or [])
    if status == 200 and count >= 2:
        pass_(f"time window returns the stored points ({count})")
    else:
        fail(f"time window ({status}, {count} points)")

    # Live push: subscribe like the widgets do and expect the value to arrive
    # without any polling.
    ws = None
    try:
        ws = ws_connect(token)
        subscription = 4242
        ws.send(
            json.dumps(
                {
                    "cmds": [
                        {
                            "type": "TIMESERIES",
                            "cmdId": subscription,
                            "entityType": "DEVICE",
                            "entityId": device_id,
                            "scope": "LATEST_TELEMETRY",
                        }
                    ]
                }
            )
        )
        deadline = time.time() + 15
        snapshot = None
        while time.time() < deadline:
            frame = ws.receive()
            if frame.get("subscriptionId") == subscription:
                snapshot = frame
                break
        if not snapshot:
            fail("websocket subscription snapshot")
            return
        pass_("websocket subscription snapshot")

        value = round((time.time() % 100) / 3, 2)
        publish(transport_token, {"pushKey": value})
        deadline = time.time() + 15
        pushed = None
        while time.time() < deadline:
            frame = ws.receive()
            point = ((frame.get("data") or {}).get("pushKey") or [[None, None]])[0]
            if point[1] is not None and abs(float(point[1]) - value) < 0.001:
                pushed = point
                break
        if pushed:
            pass_(f"websocket push carries the stored value ({pushed[1]})")
        else:
            fail("websocket push of a stored value")
    except Exception as error:  # noqa: BLE001 - the scenario reports the reason
        fail(f"websocket: {error}")
    finally:
        if ws:
            ws.close()


def alarm_rule_payload(device_id, type_name):
    """Alarm rule used by both alarm scenarios: MAJOR above 30, clear below 30."""
    return {
        "entityId": {"entityType": "DEVICE", "id": device_id},
        "type": "ALARM",
        "name": type_name,
        "debugSettings": {"failuresEnabled": True, "allEnabled": False, "allEnabledUntil": 0},
        "configurationVersion": 0,
        "configuration": {
            "type": "ALARM",
            "arguments": {"temperature": {"refEntityKey": {"key": "temperature", "type": "TS_LATEST"}}},
            "createRules": {
                "MAJOR": {
                    "condition": {
                        "type": "SIMPLE",
                        "expression": {
                            "type": "SIMPLE",
                            "operation": "AND",
                            "filters": [
                                {
                                    "argument": "temperature",
                                    "valueType": "NUMERIC",
                                    "operation": "AND",
                                    "predicates": [
                                        {"type": "NUMERIC", "operation": "GREATER", "value": {"staticValue": 30.0}}
                                    ],
                                }
                            ],
                        },
                        "schedule": None,
                    },
                    "alarmDetails": None,
                    "dashboardId": None,
                }
            },
            "clearRule": {
                "condition": {
                    "type": "SIMPLE",
                    "expression": {
                        "type": "SIMPLE",
                        "operation": "AND",
                        "filters": [
                            {
                                "argument": "temperature",
                                "valueType": "NUMERIC",
                                "operation": "AND",
                                "predicates": [
                                    {"type": "NUMERIC", "operation": "LESS", "value": {"staticValue": 30.0}}
                                ],
                            }
                        ],
                    },
                    "schedule": None,
                },
                "alarmDetails": None,
                "dashboardId": None,
            },
            "propagate": False,
            "propagateToOwner": False,
            "propagateToTenant": False,
        },
    }


def ensure_alarm_rule(token, device_id, type_name):
    status, saved = call("POST", "/api/alarm/rule", alarm_rule_payload(device_id, type_name), token=token)
    if status >= 400 and "already exists" in json.dumps(saved):
        return True
    return status < 400


def scenario_alarm(token):
    """Alarm rule: raise, acknowledge, assign, comment, clear on condition."""
    device = ensure_device(token, "Scenario Alarm Device")
    device_id = device["id"]["id"]
    transport_token = device_token(token, device_id)
    type_name = "Scenario High Temperature"

    # Ensure exactly one rule with this name.
    status, page = call("GET", "/api/calculatedFields?pageSize=100&page=0", token=token)
    for existing in (page or {}).get("data") or []:
        if existing.get("name") == type_name:
            call("DELETE", f"/api/calculatedField/{existing['id']['id']}", token=token)

    rule = alarm_rule_payload(device_id, type_name)
    status, saved = call("POST", "/api/alarm/rule", rule, token=token)
    if status >= 400 and "already exists" in json.dumps(saved):
        # The rule is keyed by name on the device, so a previous run left it in place.
        pass_("alarm rule already present")
    elif status >= 400:
        fail(f"alarm rule ({status}) {json.dumps(saved)[:200]}")
        return
    else:
        pass_("alarm rule created")
    time.sleep(2)

    def find_alarm():
        status, page = call(
            "GET",
            f"/api/alarms?pageSize=50&page=0&originatorId={device_id}&sortProperty=createdTime&sortOrder=DESC",
            token=token,
        )
        for alarm in (page or {}).get("data") or []:
            if alarm.get("type") == type_name:
                return alarm
        return None

    # Clear the alarms a previous run left behind: an open alarm of the same type
    # would otherwise be the one the assertions look at.
    status, page = call(
        "GET",
        f"/api/alarms?pageSize=50&page=0&originatorId={device_id}&sortProperty=createdTime&sortOrder=DESC",
        token=token,
    )
    for stale in (page or {}).get("data") or []:
        if stale.get("type") == type_name:
            call("DELETE", f"/api/alarm/{stale['id']['id']}", token=token)

    publish(transport_token, {"temperature": 55})
    alarm = wait_for("alarm raised", find_alarm)
    if not alarm:
        return
    if not alarm.get("cleared") and alarm.get("severity") == "MAJOR":
        pass_("alarm raised as MAJOR")
    else:
        fail(f"alarm state after the high value: {alarm.get('severity')}/{alarm.get('status')}")
        return

    alarm_id = alarm["id"]["id"]
    status, _ = call("POST", f"/api/alarm/{alarm_id}/ack", {}, token=token)
    status_user = current_user(token)
    assigned = call("POST", f"/api/alarm/{alarm_id}/assign/{status_user}", {}, token=token)[0]
    commented = call(
        "POST",
        f"/api/alarm/{alarm_id}/comment",
        {"comment": {"text": "Raised by script/deploy/scenarios.py"}},
        token=token,
    )[0]
    status, detail = call("GET", f"/api/alarm/{alarm_id}", token=token)
    acknowledged = (detail or {}).get("acknowledged")
    assignee = ((detail or {}).get("assigneeId") or {}).get("id")
    if status == 200 and acknowledged and assignee == status_user:
        pass_("acknowledged and assigned to the current user")
    else:
        fail(f"acknowledge/assign (ack={acknowledged}, assignee={assignee}, comment={commented})")
    status, comments = call("GET", f"/api/alarm/{alarm_id}/comment?pageSize=10&page=0", token=token)
    if status == 200 and ((comments or {}).get("data") or []):
        pass_("comment stored")
    else:
        fail(f"comment not stored ({status})")

    publish(transport_token, {"temperature": 10})
    cleared = wait_for("alarm cleared by the clear rule", lambda: (find_alarm() or {}).get("cleared") or None)
    if cleared:
        pass_("cleared automatically below the threshold")



def scenario_alarm_push(token):
    """A raised alarm reaches the dashboard over ALARM_DATA, without an interval reload.

    This is the proof for the alarm widget: it subscribes over the raw WebSocket, then
    publishes a value above the rule threshold and waits for the pushed update instead
    of re-reading the REST list.
    """
    device = ensure_device(token, "Scenario Push Device")
    device_id = device["id"]["id"]
    transport_token = device_token(token, device_id)
    type_name = "Scenario Push Alarm"

    if ensure_alarm_rule(token, device_id, type_name):
        pass_("alarm rule installed for the push scenario")
    else:
        fail("alarm rule for the push scenario")
        return

    # A leftover alarm of the same type would make the pushed update ambiguous.
    status, page = call(
        "GET",
        f"/api/alarms?pageSize=50&page=0&originatorId={device_id}&sortProperty=createdTime&sortOrder=DESC",
        token=token,
    )
    for stale in (page or {}).get("data") or []:
        if stale.get("type") == type_name:
            call("DELETE", f"/api/alarm/{stale['id']['id']}", token=token)

    ws = ws_connect(token)
    query = {
        "entityFilter": {"type": "entityList", "entityType": "DEVICE", "entityList": [device_id]},
        "pageLink": {
            "page": 0,
            "pageSize": 10,
            # A zero time window would make the server skip the refresh that carries
            # a newly raised alarm, so the scenario uses the same 24h window the
            # dashboard widget asks for.
            "timeWindow": 86400000,
            "sortOrder": {"key": {"type": "ALARM_FIELD", "key": "createdTime"}, "direction": "DESC"},
        },
        "alarmFields": [],
        "latestValues": [],
    }
    ws.send(json.dumps({"cmds": [{"type": "ALARM_DATA", "cmdId": 1, "query": query}]}))
    pushed = {}
    try:
        first = ws.receive()
        if (first or {}).get("data") is not None:
            pass_("ALARM_DATA snapshot received on subscribe")
        else:
            fail(f"first ALARM_DATA message: {json.dumps(first)[:200]}")
        time.sleep(2)

        publish(transport_token, {"temperature": 55})

        def find_push():
            try:
                message = ws.receive()
            except (socket.timeout, TimeoutError):
                return None
            # A change arrives either as an incremental `update` list or as a refreshed
            # `data` page, depending on whether the matching set changed.
            candidates = list((message or {}).get("update") or [])
            candidates += ((message or {}).get("data") or {}).get("data") or []
            for alarm in candidates:
                if alarm.get("type") == type_name:
                    pushed.update(alarm)
                    return alarm
            return None

        alarm = wait_for("alarm pushed over ALARM_DATA", find_push, timeout=40.0)
        if not alarm:
            return
        if alarm.get("severity") == "MAJOR" and not alarm.get("cleared"):
            pass_("pushed alarm carries severity and status")
        else:
            fail(f"pushed alarm state: {alarm.get('severity')}/{alarm.get('status')}")
        if alarm.get("id", {}).get("id"):
            pass_("pushed alarm carries an id the table can key on")
    finally:
        ws.close()

    # Leave the tenant as we found it: clearing the value clears the alarm.
    publish(transport_token, {"temperature": 10})
    alarm_id = (pushed.get("id") or {}).get("id")
    if alarm_id:
        time.sleep(2)
        call("DELETE", f"/api/alarm/{alarm_id}", token=token)



def report_template_payload(name):
    """Minimal CSV template: an entity table with a name column and an attribute column.

    The shape is not guessable: `format` is needed at template level *and* inside
    `configuration` (the config is a polymorphic interface discriminated by it), `type`
    is mandatory, and `DataKey.type` takes an `EntityKeyType` name - `timeseries` or
    `attribute`, not `TS_LATEST`.
    """
    return {
        "name": name,
        "format": "CSV",
        "type": "REPORT",
        "configuration": {
            "format": "CSV",
            "namePattern": "scenario-report",
            "timeDataPattern": "yyyy-MM-dd",
            "entityAliases": [
                {"id": "alias-devices", "alias": "Devices",
                 "filter": {"type": "entityType", "entityType": "DEVICE"}}
            ],
            "components": [
                {"type": "ENTITY_TABLE", "subType": "default", "showTableHeading": True,
                 "tableHeading": {"text": "Devices", "level": 1},
                 "dataSources": [
                     {"type": "entity", "entityAliasId": "alias-devices",
                      "dataKeys": [
                          {"name": "name", "type": "entityField", "label": "Name"},
                          {"name": "active", "type": "attribute", "label": "Active"},
                          {"name": "temperature", "type": "timeseries", "label": "Temperature"}]}]}
            ],
        },
    }


def scenario_report(token):
    """A report template renders to a document, with the columns the template asks for."""
    name = "Scenario report template"
    status, page = call(
        "GET", "/api/reportTemplateInfos/all?pageSize=100&page=0", token=token
    )
    for existing in (page or {}).get("data") or []:
        if existing.get("name") == name:
            call("DELETE", f"/api/reportTemplate/{existing['id']['id']}", token=token)

    device = ensure_device(token, "Scenario Push Device")
    # The latest telemetry column needs a value: publish one through the HTTP transport.
    transport_token = device_token(token, device["id"]["id"])
    publish(transport_token, {"temperature": 42.5})
    time.sleep(2)
    status, template = call("POST", "/api/reportTemplate", report_template_payload(name), token=token)
    if status >= 300:
        fail(f"report template ({status}) {json.dumps(template)[:200]}")
        return
    template_id = template["id"]["id"]
    pass_("report template created")

    try:
        status, body = call(
            "POST",
            "/api/v2/report/test",
            # The id must be an entity id object; a bare string fails deserialisation.
            {"reportTemplateId": {"entityType": "REPORT_TEMPLATE", "id": template_id},
             "timezone": "UTC"},
            token=token,
            raw=True,
        )
        if status == 200 and isinstance(body, bytes) and len(body) > 50:
            pass_(f"renderer returned a document ({len(body)} bytes)")
        else:
            fail(f"render ({status}) {str(body)[:200]}")
            return
        text = body.decode(errors="replace")
        lines = [line for line in text.splitlines() if line.strip()]
        header = next((line for line in lines if line.startswith("Name")), "")
        if "Name" in header and "Active" in header and "Temperature" in header:
            pass_(f"columns follow the template: {header}")
        else:
            fail(f"header row: {header!r}")
        device_row = next((line for line in lines if line.startswith(device["name"])), "")
        if "42.5" in device_row:
            pass_(f"latest telemetry value is rendered: {device_row!r}")
        else:
            fail(f"telemetry column is empty: {device_row!r}")
        if any(line.startswith(device["name"]) for line in lines):
            pass_(f"rendered a row for {device['name']}")
        else:
            fail("the rendered document has no row for the scenario device")
    finally:
        call("DELETE", f"/api/reportTemplate/{template_id}", token=token)


def scenario_schedule(token):
    """A scheduler event renders and stores a report on its own.

    This is the whole scheduling path: the event is persisted with type
    `generateReport`, the scheduler fires it, the report job runs the same renderer
    the console uses, and the document appears in the stored reports list without
    anybody clicking anything.
    """
    name = "Scenario scheduled template"
    status, page = call(
        "GET", "/api/reportTemplateInfos/all?pageSize=100&page=0", token=token
    )
    for existing in (page or {}).get("data") or []:
        if existing.get("name") == name:
            call("DELETE", f"/api/reportTemplate/{existing['id']['id']}", token=token)

    device = ensure_device(token, "Scenario Push Device")
    transport_token = device_token(token, device["id"]["id"])
    publish(transport_token, {"temperature": 36.6})
    time.sleep(2)

    status, template = call("POST", "/api/reportTemplate", report_template_payload(name), token=token)
    if status >= 300:
        fail(f"report template ({status}) {json.dumps(template)[:200]}")
        return
    template_id = template["id"]["id"]
    pass_("report template created")

    status, me = call("GET", "/api/auth/user", token=token)
    user_id = me["id"]["id"] if status == 200 else None
    if not user_id:
        fail(f"could not read the current user ({status})")
        call("DELETE", f"/api/reportTemplate/{template_id}", token=token)
        return

    # No repeat: the event fires once, two seconds from now, which keeps the scenario
    # short. The repeat rule is the same mechanism the console configures.
    event = {
        "name": "Scenario scheduled report",
        "type": "generateReport",
        "enabled": True,
        "schedule": {
            "startTime": int(time.time() * 1000) + 2000,
            "timezone": "UTC",
        },
        "configuration": {
            "reportTemplateId": {"entityType": "REPORT_TEMPLATE", "id": template_id},
            "userId": {"entityType": "USER", "id": user_id},
            "timezone": "UTC",
            "makePublic": False,
        },
    }
    status, saved = call("POST", "/api/schedulerEvent", event, token=token)
    if status >= 300:
        fail(f"scheduler event ({status}) {json.dumps(saved)[:200]}")
        call("DELETE", f"/api/reportTemplate/{template_id}", token=token)
        return
    event_id = saved["id"]["id"]
    pass_("scheduler event created")

    stored = None
    try:
        for _ in range(30):
            time.sleep(2)
            status, reports = call("GET", "/api/v2/reports?pageSize=50&page=0", token=token)
            stored = next(
                (report for report in (reports or {}).get("data") or []
                 if (report.get("templateId") or {}).get("id") == template_id),
                None,
            )
            if stored:
                break
        if stored:
            pass_(f"scheduler stored a report: {stored.get('name')}")
        else:
            fail("the scheduler did not store a report within 60 s")
            return

        status, scheduled = call("GET", "/api/scheduledReports?pageSize=50&page=0", token=token)
        names = [row.get("name") for row in (scheduled or {}).get("data") or []]
        if "Scenario scheduled report" in names:
            pass_("the event is listed as a scheduled report")
        else:
            fail(f"scheduled report list: {names}")
    finally:
        # Order matters: a stored report references its template, so the template goes
        # last or the foreign key refuses the delete and the fixture piles up.
        call("DELETE", f"/api/schedulerEvent/{event_id}", token=token)
        if stored and stored.get("id"):
            call("DELETE", f"/api/v2/report/{stored['id']['id']}", token=token)
        call("DELETE", f"/api/reportTemplate/{template_id}", token=token)


def scenario_rulechain(token):
    """Script transformation and script filter: a derived key only survives the filter.

    The nodes use TBEL (SC_EXPRESSION). The JavaScript variant of the same nodes does
    not process messages in this build - see the known issue in doc/parity.md - so
    the scenario pins the engine that works and the gap stays visible.
    """
    script = node(
        "com.sconnect.rule.engine.transform.ScTransformMsgNode",
        "Double the temperature",
        {
            "scriptLang": "SC_EXPRESSION",
            "scExpressionScript": (
                "msg.doubled = msg.temperature * 2; "
                "return {msg: msg, metadata: metadata, msgType: msgType};"
            ),
        },
        {"layoutX": 200, "layoutY": 100},
    )
    filter_node = node(
        "com.sconnect.rule.engine.filter.ScJsFilterNode",
        "Temperature above 50",
        {"scriptLang": "SC_EXPRESSION", "scExpressionScript": "msg.temperature > 50"},
        {"layoutX": 400, "layoutY": 100},
    )
    save = node(
        "com.sconnect.rule.engine.telemetry.ScMsgTimeseriesNode",
        "Save timeseries",
        {"defaultTTL": 0, "useServerTs": False, "processingSettings": {"type": "ON_EVERY_MESSAGE"}},
        {"layoutX": 600, "layoutY": 100},
    )
    connections = [
        {"fromIndex": 0, "toIndex": 1, "type": "Success"},
        {"fromIndex": 1, "toIndex": 2, "type": "True"},
    ]
    chain = ensure_chain(token, "Scenario Chain", [script, filter_node, save], connections)
    profile = ensure_profile(token, "Scenario Profile", chain["id"]["id"])
    device = ensure_device(token, "Scenario Chain Device", profile["id"]["id"])
    time.sleep(3)
    transport_token = device_token(token, device["id"]["id"])

    publish(transport_token, {"temperature": 60})
    high = wait_for("script node derives the doubled key", lambda: latest(device["id"]["id"], ["doubled"], token).get("doubled"))
    if high is not None and abs(float(high) - 120.0) < 0.01:
        pass_("script node produced doubled=120")
    else:
        fail(f"script node output: {high}")
        return

    publish(transport_token, {"temperature": 10})
    time.sleep(4)
    after = latest(device["id"]["id"], ["doubled"], token).get("doubled")
    if after is not None and abs(float(after) - 120.0) < 0.01:
        pass_("filter dropped the low value (doubled unchanged)")
    else:
        fail(f"filter did not drop the low value (doubled={after})")


def scenario_integrations(token):
    """Integration lifecycle: uplink, downlink, then disable and re-enable."""
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    import downlink_check  # noqa: PLC0415 - the fixture setup is shared

    if downlink_check.main() != 0:
        fail("downlink round trip")
        return
    pass_("downlink round trip")

    integration = find("integrations", downlink_check.INTEGRATION_NAME, token)
    if not integration:
        fail("integration fixtures are missing")
        return
    # Re-read before each update: the version moves on with every save and a stale
    # one is rejected, which used to make the re-enable a silent no-op.
    status, fresh = call("GET", f"/api/integration/{integration['id']['id']}", token=token)
    body = dict(fresh or integration)
    body["enabled"] = False
    call("POST", "/api/integration", body, token=token)
    code = 200
    deadline = time.time() + 25
    while time.time() < deadline:
        time.sleep(2)
        code = call(
            "POST",
            f"/api/v1/integrations/http/{downlink_check.ROUTING_KEY}",
            {"values": {"probe": 0}},
            base=EXECUTOR,
        )[0]
        if code >= 400 or code == 0:
            break
    if code >= 400 or code == 0:
        pass_(f"disabled integration rejects the webhook ({code})")
    else:
        fail(f"disabled integration still accepts the webhook ({code})")

    status, fresh = call("GET", f"/api/integration/{integration['id']['id']}", token=token)
    body = dict(fresh or body)
    body["enabled"] = True
    call("POST", "/api/integration", body, token=token)
    code = 0
    deadline = time.time() + 25
    while time.time() < deadline:
        time.sleep(2)
        code = call(
            "POST",
            f"/api/v1/integrations/http/{downlink_check.ROUTING_KEY}",
            {"values": {"probe": 1}},
            base=EXECUTOR,
        )[0]
        if code in (200, 204):
            break
    if code in (200, 204):
        pass_("re-enabled integration accepts the webhook again")
    else:
        fail(f"re-enabled integration answered {code}")


def scenario_edge(token):
    """Edge process health and its registration towards the core."""
    status, health = call("GET", "/actuator/health", base=EDGE)
    if status == 200:
        pass_("edge health endpoint")
    else:
        fail(f"edge health ({status})")
        return
    try:
        with socket.create_connection(("127.0.0.1", 11883), timeout=3):
            pass_("edge mqtt listener (11883)")
    except OSError as error:
        fail(f"edge mqtt listener: {error}")

    status, page = call("GET", "/api/edges?pageSize=10&page=0", token=token)
    edges = (page or {}).get("data") or []
    if status == 200 and edges:
        pass_(f"core knows {len(edges)} edge instance(s)")
    else:
        skip("no edge instance in this tenant")

    status, page = call("GET", "/api/tenant/deviceInfos?pageSize=5&page=0", token=token)
    if status == 200:
        pass_("core answers the tenant API while the edge is connected")
    else:
        fail(f"core tenant API ({status})")


SCENARIOS = {
    "dashboard": scenario_dashboard,
    "alarm": scenario_alarm,
    "alarm-push": scenario_alarm_push,
    "rulechain": scenario_rulechain,
    "report": scenario_report,
    "schedule": scenario_schedule,
    "integrations": scenario_integrations,
    "edge": scenario_edge,
}


def main():
    if "--list" in sys.argv:
        print("\n".join(sorted(SCENARIOS)))
        return 0
    names = [argument for argument in sys.argv[1:] if not argument.startswith("-")]
    if not names:
        print(f"usage: {sys.argv[0]} <{'|'.join(sorted(SCENARIOS))}>")
        return 2
    token = login()
    print(f"== scenario {names[0]}")
    scenario = SCENARIOS.get(names[0])
    if scenario is None:
        print(f"unknown scenario: {names[0]}")
        return 2
    scenario(token)
    if failures:
        print(f"\nscenario {names[0]}: {failures} check(s) failed")
        return 1
    print(f"\nscenario {names[0]}: all checks passed")
    return 0


if __name__ == "__main__":
    sys.exit(main())
