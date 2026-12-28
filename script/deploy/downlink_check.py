#!/usr/bin/env python3
"""Checks the integration downlink path end to end.

The fixtures are created on demand and reused on later runs:

  rule chain "Downlink Test" (one integration-downlink node)
  device profile "Downlink Profile" (that chain as the default rule chain)
  device "Downlink Device"
  converter "HTTP Downlink Encoder" (DOWNLINK, JS)
  integration "HTTP Downlink Probe" (HTTP, both converters, metadata.deviceName)

Publishing telemetry for the device runs the chain, the node pushes the message
to the executor and the executor keeps it for the device. The next uplink of that
device returns the encoded downlink as the HTTP response, which is what the last
step asserts.

Run it directly, or through `script/deploy/smoke.sh --downlink`.
"""
import json
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

CORE = "http://localhost:8080"
HTTP_TRANSPORT = "http://localhost:8081"
EXECUTOR = "http://localhost:8091"

CHAIN_NAME = "Downlink Test"
PROFILE_NAME = "Downlink Profile"
DEVICE_NAME = "Downlink Device"
CONVERTER_NAME = "HTTP Downlink Encoder"
INTEGRATION_NAME = "HTTP Downlink Probe"
ROUTING_KEY = "http-downlink"
UPLINK_CONVERTER_NAME = "HTTP Probe Uplink"

ENCODER = """
var payload = (typeof msg === 'string') ? JSON.parse(msg) : msg;
var meta = (typeof metadata === 'string') ? JSON.parse(metadata) : metadata;
var integ = (typeof integrationMetadata === 'string') ? JSON.parse(integrationMetadata) : integrationMetadata;
return {
  contentType: 'JSON',
  data: JSON.stringify({
    device: integ.deviceName || meta.deviceName || 'unknown',
    messageType: msgType,
    received: payload
  }),
  metadata: { source: 'downlink-converter' }
};
"""

failures = 0


def pass_(text):
    print(f"  [ok]   {text}")


def fail(text):
    global failures
    failures += 1
    print(f"  [FAIL] {text}")


def call(method, path, body=None, token=None, base=CORE):
    data = None if body is None else json.dumps(body).encode()
    headers = {"Content-Type": "application/json"}
    if token:
        headers["X-Authorization"] = f"Bearer {token}"
    request = urllib.request.Request(base + path, data=data, method=method, headers=headers)
    try:
        with urllib.request.urlopen(request, timeout=20) as response:
            raw = response.read()
            return response.status, (json.loads(raw) if raw else None)
    except urllib.error.HTTPError as error:
        raw = error.read()
        try:
            return error.code, json.loads(raw) if raw else None
        except json.JSONDecodeError:
            return error.code, None
    except urllib.error.URLError as error:
        return 0, {"error": str(error)}


def login():
    status, body = call(
        "POST",
        "/api/auth/login",
        {"username": "tenant@sconnect.org", "password": "<demo-placeholder-masked>"},
    )
    if status != 200 or not (body or {}).get("token"):
        return None
    return body["token"]


def find(path, name, token, field="name"):
    status, page = call("GET", f"/api/{path}?pageSize=100&page=0", token=token)
    for item in (page or {}).get("data") or []:
        if item.get(field) == name:
            return item
    return None


def ensure_converter(token, kind, name, script_field, script):
    existing = find("converters", name, token)
    body = {
        "name": name,
        "type": kind,
        "version": 1,
        "debugMode": False,
        "configuration": {"type": "JS", "scriptLang": "JS", script_field: script},
    }
    if existing:
        body["id"] = existing["id"]
        body["createdTime"] = existing.get("createdTime")
        # An update has to carry the stored version, otherwise the save is
        # rejected as a conflicting entity of the same name and type.
        body["version"] = existing.get("version", 1)
    status, saved = call("POST", "/api/converter", body, token=token)
    return status, saved


def ensure_chain(token, integration_id):
    chain = find("ruleChains", CHAIN_NAME, token)
    if not chain:
        status, chain = call(
            "POST", "/api/ruleChain", {"name": CHAIN_NAME, "type": "CORE", "debugMode": False}, token=token
        )
        if status >= 400:
            return status, chain
    chain_id = chain["id"]["id"]
    status, metadata = call("GET", f"/api/ruleChain/{chain_id}/metadata", token=token)
    nodes = (metadata or {}).get("nodes") or []
    if nodes:
        return 200, chain
    # A node with an id is treated as an existing one, so new nodes are sent without one.
    body = {
        "ruleChainId": {"entityType": "RULE_CHAIN", "id": chain_id},
        "firstNodeIndex": 0,
        "nodes": [
            {
                "type": "com.sconnect.rule.engine.integration.ScIntegrationDownlinkNode",
                "name": "Integration Downlink",
                "debugMode": False,
                "configurationVersion": 1,
                "configuration": {"integrationId": integration_id},
                "additionalInfo": {"layoutX": 200, "layoutY": 100},
            }
        ],
        "connections": [],
        "ruleChainConnections": [],
    }
    return call("POST", "/api/ruleChain/metadata", body, token=token)


def ensure_profile(token, chain_id):
    existing = find("deviceProfiles", PROFILE_NAME, token)
    body = {
        "name": PROFILE_NAME,
        "type": "DEFAULT",
        "transportType": "DEFAULT",
        "defaultRuleChainId": {"entityType": "RULE_CHAIN", "id": chain_id},
        "profileData": {
            "configuration": {"type": "DEFAULT"},
            "transportConfiguration": {"type": "DEFAULT"},
        },
    }
    if existing:
        body["id"] = existing["id"]
        body["createdTime"] = existing.get("createdTime")
        body["version"] = existing.get("version", 1)
    return call("POST", "/api/deviceProfile", body, token=token)


def ensure_device(token, profile_id):
    status, device = call(
        "GET", f"/api/tenant/devices?deviceName={urllib.parse.quote(DEVICE_NAME)}", token=token
    )
    if status == 200 and (device or {}).get("id"):
        return 200, device
    return call(
        "POST",
        "/api/device",
        {
            "name": DEVICE_NAME,
            "type": "default",
            "deviceProfileId": {"entityType": "DEVICE_PROFILE", "id": profile_id},
        },
        token=token,
    )


def main():
    token = login()
    if not token:
        fail("login as tenant@sconnect.org")
        return 1
    pass_("login")

    status, downlink = ensure_converter(token, "DOWNLINK", CONVERTER_NAME, "encoder", ENCODER)
    if status >= 400 or not downlink:
        fail(f"downlink converter ({status})")
        return 1
    pass_("downlink converter")

    uplink = find("converters", UPLINK_CONVERTER_NAME, token)
    if not uplink:
        fail(f"uplink converter {UPLINK_CONVERTER_NAME} is missing")
        return 1

    existing = find("integrations", INTEGRATION_NAME, token)
    body = {
        "name": INTEGRATION_NAME,
        "type": "HTTP",
        "routingKey": ROUTING_KEY,
        "enabled": True,
        "debugMode": False,
        "allowCreateDevicesOrAssets": True,
        "version": 1,
        "defaultConverterId": {"entityType": "CONVERTER", "id": uplink["id"]["id"]},
        "downlinkConverterId": {"entityType": "CONVERTER", "id": downlink["id"]["id"]},
        "configuration": {
            "type": "HTTP",
            "metadata": {"deviceName": DEVICE_NAME, "deviceType": "default"},
        },
    }
    if existing:
        body["id"] = existing["id"]
        body["createdTime"] = existing.get("createdTime")
        body["version"] = existing.get("version", 1)
    status, integration = call("POST", "/api/integration", body, token=token)
    if status >= 400 or not integration:
        fail(f"integration ({status}) {json.dumps(integration)[:200]}")
        return 1
    pass_("integration")

    status, chain = ensure_chain(token, integration["id"]["id"])
    if status >= 400 or not chain:
        fail(f"rule chain ({status}) {json.dumps(chain)[:200]}")
        return 1
    pass_("rule chain with the integration downlink node")

    status, profile = ensure_profile(token, chain["id"]["id"])
    if status >= 400 or not profile:
        fail(f"device profile ({status}) {json.dumps(profile)[:200]}")
        return 1
    pass_("device profile")

    status, device = ensure_device(token, profile["id"]["id"])
    if status >= 400 or not device:
        fail(f"device ({status}) {json.dumps(device)[:200]}")
        return 1
    pass_("device")

    status, credentials = call("GET", f"/api/device/{device['id']['id']}/credentials", token=token)
    device_token = (credentials or {}).get("credentialsId")
    if not device_token:
        fail("device credentials")
        return 1

    # Give the executor a moment to pick up a freshly created integration.
    time.sleep(8)
    value = int(time.time()) % 1000 / 4
    status, _ = call(
        "POST",
        f"/api/v1/{device_token}/telemetry",
        {"temperature": value},
        base=HTTP_TRANSPORT,
    )
    if status >= 400:
        fail(f"telemetry accepted by the http transport ({status})")
        return 1
    pass_("telemetry accepted by the http transport")
    time.sleep(5)

    status, downlink_body = call(
        "POST",
        f"/api/v1/integrations/http/{ROUTING_KEY}",
        {"values": {"probe": value}},
        base=EXECUTOR,
    )
    # The executor keeps the queued downlink messages until an uplink of that device
    # picks them up, and an earlier run (or the attribute write of the uplink
    # converter) may have left some behind, so drain a few and look for ours.
    echo = None
    for _ in range(10):
        if status == 204:
            # Nothing queued yet: the rule chain may still be reloading after the
            # profile update, so wait and ask again instead of failing.
            time.sleep(2)
        elif status != 200:
            break
        received = (downlink_body or {}).get("received") or {}
        if received.get("temperature") == value:
            echo = received
            break
        status, downlink_body = call(
            "POST",
            f"/api/v1/integrations/http/{ROUTING_KEY}",
            {"values": {"probe": value}},
            base=EXECUTOR,
        )
    if status != 200:
        fail(f"uplink carrying the downlink ({status}) {json.dumps(downlink_body)[:200]}")
        return 1
    if echo is None:
        fail(f"downlink payload does not echo the telemetry: {json.dumps(downlink_body)[:200]}")
        return 1
    pass_(f"downlink converter ran (received temperature={echo.get('temperature')})")

    if failures:
        print(f"\ndownlink: {failures} check(s) failed")
        return 1
    print("\ndownlink: all checks passed")
    return 0


if __name__ == "__main__":
    sys.exit(main())
