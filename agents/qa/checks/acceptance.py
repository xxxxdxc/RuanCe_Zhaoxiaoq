"""Read-only QA report check. Inputs come from an operator-selected local evidence directory."""
from datetime import datetime
import hashlib
from http.client import HTTPConnection, HTTPException
import json
import os
from pathlib import Path
import re
import socket
import sys
import time

try:
    import psutil
except ImportError:
    sys.exit("WITHDRAW: use the approved Python 3.11+ environment with psutil 6+")

sys.path.insert(0, str(Path(__file__).resolve().parents[3] / "script/check"))
import freeze


class Blocked(Exception):
    pass


def require(condition, recovery):
    if not condition:
        raise Blocked(recovery)


def unique(pairs):
    result = dict(pairs)
    require(len(pairs) == len(result), "remove ambiguous duplicate JSON keys at source")
    return result


def decode(raw):
    return json.loads(raw, object_pairs_hook=unique)


def file_hash(path):
    with path.open("rb") as stream:
        return "sha256:" + hashlib.file_digest(stream, "sha256").hexdigest()


def load_build(root, plan, data):
    raw = (root / "candidate.json").read_bytes()
    candidate = decode(raw)
    envelope = data["envelope"]
    require(candidate == data["candidate"] and type(candidate["pr"]) is int
            and candidate["build_id"] == envelope["input_ref"]
            and plan["candidate_digest"] == freeze.digest(raw)
            and candidate["artifact_hash"] == file_hash(root / "artifact"),
            "DevOps: restore reviewed candidate and matching package, then repeat QA")
    manifest = (root / "manifest.md").read_bytes()
    lines = manifest.decode("utf-8-sig").splitlines()
    require(plan["build_manifest_digest"] == freeze.digest(manifest)
            and [s for s in lines if s.startswith("candidate_sha256:")] ==
            ["candidate_sha256: " + plan["candidate_digest"]],
            "DevOps: reconcile manifest.md with candidate.json and the approved plan")
    return candidate


def verify_qa(root, data, candidate, plan, binding):
    frozen_raw, frozen = freeze.load_manifest(root / "freeze.json")
    result_raw, results = freeze.load_results(root / "results.json", example=False)
    run_raw = (root / "run.json").read_bytes()
    run = decode(run_raw)
    log = (root / "events.jsonl").read_bytes()
    # The existing freeze loaders validate schema and IDs. Also reject repeated JSON keys.
    decode(frozen_raw)
    decode(result_raw)
    require(plan["test_sha"] == frozen["test_sha"] == data["test_sha"]
            and freeze.digest(frozen_raw) == plan["manifest_digest"]
            and freeze.digest(run_raw) in data["envelope"]["artifacts"],
            "QA: restore the selected freeze revision, test_sha and report digest")
    expected = dict(binding, tested_sha=candidate["tested_sha"], base_sha=candidate["base_sha"],
                    reference_version=frozen["reference_version"],
                    manifest_digest=plan["manifest_digest"], results_digest=freeze.digest(result_raw),
                    log_digest=freeze.digest(log), anomalies=[], blocking_defects=[], decision="passed")
    delivered = datetime.fromisoformat(data["envelope"]["delivered_at"])
    require(delivered.tzinfo and run["finished"] <= delivered.timestamp() <= time.time()
            and run["independent"] is True and all(run[k] == v for k, v in expected.items()),
            "QA: resolve anomalies or mismatched evidence and repeat the independent run")
    ids = plan["test_ids"]
    required = set(ids)
    require(isinstance(ids, list) and all(isinstance(i, str) and i.strip() for i in ids)
            and len(ids) == len(required) and required.issuperset(frozen["test_ids"])
            and isinstance(run["discovered"], list) and len(run["discovered"]) == len(ids)
            and set(run["discovered"]) == required == results["executed"] and not results["skipped"],
            "QA: reconcile planned, frozen, discovered, executed and skipped IDs; rerun the full plan")
    seen = set()
    for line in log.splitlines():
        row = decode(line)
        key = row["id"]
        require(row == dict(binding, id=key, status="passed") and key in required and key not in seen,
                "QA: remove mixed revisions, failures or duplicates by rerunning the whole plan")
        seen.add(key)
    require(seen == required, "QA: restore missing test events or rerun the full plan")
    return run


def verify_smoke(plan, smoke, controller, binding):
    path = "/api/simulation/run"
    route = dict(binding, method="POST", status=200,
                 url=f"http://127.0.0.1:{plan['web_port']}{path}",
                 upstream=f"http://127.0.0.1:{plan['api_port']}{path}",
                 api_pid=plan["processes"]["api"]["pid"], kernel_pid=plan["processes"]["kernel"]["pid"])
    message = "DevOps/QA: repeat authorized UI simulation through the selected API and Python kernel"
    require(smoke == dict(route, at=smoke["at"], response=smoke["response"])
            and type(controller["observed"]) is int
            and abs(controller["observed"] - smoke["at"]) <= 5
            and controller == dict(binding, observed=controller["observed"], line=controller["line"],
                                   pid=route["api_pid"], kernel_pid=route["kernel_pid"],
                                   endpoint=route["upstream"]), message)
    body = smoke["response"]
    node = body.get("check_node", {})
    trace = re.fullmatch(r"Simulation run: user=<redacted>, case=ieee9_wscc, converged=true, "
                         r"node=5, voltage_kv=([0-9.]+), elapsed_ms=\d+", controller["line"])
    require(trace and "error" not in body and body["case_id"] == "ieee9_wscc" and body["converged"] is True
            and body["f_hz"] == 60 and re.fullmatch(r"3\.\d+\.\d+", body["python"])
            and re.fullmatch(r"pandapower \d+\.\d+\.\d+", body["tool"])
            and node["bus_id"] == 5 and node["unit"] == "kV"
            and 0 < node["voltage_kv"] == float(trace[1]) < float("inf"), message)


def get(port, path):
    # No proxy, redirect, credentials or URL supplied by the report.
    connection = HTTPConnection("127.0.0.1", port, timeout=3)
    try:
        connection.request("GET", path, headers={"Cache-Control": "no-cache"})
        response = connection.getresponse()
        raw = response.read(1048577)
        require(response.status == 200 and 0 < len(raw) <= 1048576,
                "DevOps: restore local UI/API responses and repeat QA")
        return raw
    finally:
        connection.close()


def probe(plan, started):
    web, api = plan["web_port"], plan["api_port"]
    recovery = "DevOps: restore the exact deployment and listeners, then repeat QA and smoke"
    processes = {}
    for role in ("web", "api", "kernel"):
        info = plan["processes"][role]
        require(type(info["pid"]) is int and info["pid"] > 0, recovery)
        proc = processes[role] = psutil.Process(info["pid"])
        require(round(proc.create_time() * 1000) == info["started_ms"] <= started * 1000, recovery)
        rel = freeze.canonical_path(info["file"])
        cwd = Path(proc.cwd()).resolve()
        deployed = cwd / rel
        require(deployed.resolve() == deployed and file_hash(deployed) == info["digest"], recovery)
        if role != "kernel":
            listeners = proc.net_connections(kind="tcp")
            require(any(conn.status == psutil.CONN_LISTEN and conn.laddr.ip in ("0.0.0.0", "127.0.0.1", "::")
                        and conn.laddr.port == plan[role + "_port"] for conn in listeners), recovery)
    require(len(set(processes.values())) == 3 and processes["api"] in processes["kernel"].parents()
            and processes["kernel"].name().lower().startswith("python"), recovery)
    require(freeze.digest(get(web, "/")) == plan["ui_digest"], recovery)
    state = "/api/noauth/setup/state"
    direct = decode(get(api, state))
    require(direct["status"] == "READY" and direct == decode(get(web, state))
            and all(proc.is_running() for proc in processes.values()), recovery)


def verify(root, data, plan_digest):
    try:
        withdrawn = root / "withdrawn"
        require(not withdrawn.exists(), "SM: withdrawn run; restore service and obtain a new QA run")
        raw = (root / "plan.json").read_bytes()
        require(freeze.digest(raw) == plan_digest,
                "SM: reread SC_ACCEPTANCE_PLAN_SHA256 from the approved source")
        plan = decode(raw)
        binding = dict(plan_digest=plan_digest, run_id=plan["run_id"], test_sha=plan["test_sha"])
        ports = (plan["web_port"], plan["api_port"])
        require(plan["server"] == "liao-chenhao-lab"
                and plan["host_digest"] == freeze.digest(socket.gethostname().encode())
                and all(type(p) is int and 1 <= p <= 65535 for p in ports) and ports[0] != ports[1]
                and re.fullmatch(r"[A-Za-z0-9._/-]+", plan["run_id"]),
                "DevOps: use the approved lab host, ports and run plan")
        candidate = load_build(root, plan, data)
        run = verify_qa(root, data, candidate, plan, binding)
        smoke = decode((root / "smoke.json").read_bytes())
        controller = decode((root / "controller.json").read_bytes())
        verify_smoke(plan, smoke, controller, binding)
        times = [plan["start"], run["started"], run["finished"], smoke["at"], plan["end"]]
        expires = min(plan["end"], min(smoke["at"], controller["observed"]) + 300)
        recovery = "reserve the environment, refresh authorized smoke and recheck within the window"
        require(all(type(t) is int for t in times) and times == sorted(times)
                and run["finished"] <= controller["observed"] <= time.time()
                and smoke["at"] <= time.time() < expires, recovery)
        probe(plan, run["started"])
        require(smoke["at"] <= time.time() < expires and raw == (root / "plan.json").read_bytes()
                and not withdrawn.exists(), recovery)
        return dict(executed=len(plan["test_ids"]), expires=expires, **binding)
    except (OSError, HTTPException, ValueError, KeyError, TypeError, AttributeError, psutil.Error,
            freeze.UsageError) as exc:
        raise Blocked("restore readable deployment, complete QA evidence and recent smoke, then recheck") from exc


if __name__ == "__main__":
    try:
        directory = Path(os.environ.get("SC_ACCEPTANCE_DIR", ""))
        require(directory.is_absolute(), "provide SC_ACCEPTANCE_DIR from the approved local source")
        pin = os.environ.get("SC_ACCEPTANCE_PLAN_SHA256")
        print(json.dumps(verify(directory, decode(sys.stdin.buffer.read()), pin), ensure_ascii=True))
    except (Blocked, ValueError) as error:
        print("WITHDRAW:", error if isinstance(error, Blocked) else "restore valid report JSON")
        sys.exit(1)
