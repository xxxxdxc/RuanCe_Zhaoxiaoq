"""Synthetic report handoff. Never use operator environment or deployed services."""
import hashlib
from http.client import HTTPConnection
from http.server import BaseHTTPRequestHandler, HTTPServer
import json
import os
from pathlib import Path
import socket
import subprocess
import sys
import tempfile
from threading import Thread
import time
import unittest
from unittest.mock import patch

import psutil


HERE = Path(__file__).resolve().parent
CHECK = HERE.parents[1] / "scrum-master/checks/check.ps1"


def handoff(root, snapshot, pin=None):
    path = root / "snapshot.json"
    path.write_text(json.dumps(snapshot), encoding="utf-8")
    plan = root / "plan.json"
    env = dict(os.environ, SC_ACCEPTANCE_DIR=str(root),
               SC_ACCEPTANCE_PLAN_SHA256=pin or (digest(plan.read_bytes()) if plan.exists() else ""),
               PATH=str(Path(sys.executable).parent) + os.pathsep + os.environ["PATH"])
    return subprocess.run(["pwsh", "-NoProfile", "-File", str(CHECK), "-Gate", "handoff",
                           "-Snapshot", str(path)], capture_output=True, text=True, env=env, timeout=30)


def report():
    return dict(expected_input_ref="S2-B1-ddddddd", evidence_verified=True,
                envelope=dict(handoff_id="fixture", stage="report", producer="qa",
                              receiver="scrum-master", requirement="PBI-999",
                              input_ref="S2-B1-ddddddd", artifacts=["run/claims-passed"],
                              done_when="independent retest", next_action="review",
                              delivered_at="2026-01-01T00:00:00Z",
                              receipt=dict(by="scrum-master", conclusion="accepted",
                                           note="ok", first_action_at="2026-01-01T00:01:00Z")))


def fixture_server(web, port):
    # A Windows venv can start a second interpreter. Select the unique
    # listener inside this fixture's process tree, never another port owner.
    launcher = psutil.Process(web.pid)
    server, = [proc for proc in [launcher, *launcher.children(recursive=True)]
               if any(c.status == psutil.CONN_LISTEN and c.laddr.port == port
                      for c in proc.net_connections(kind="tcp"))]
    return server


class ReportTest(unittest.TestCase):
    def test_claim_and_receipt_do_not_prove_readiness(self):
        with tempfile.TemporaryDirectory() as tmp:
            result = handoff(Path(tmp), report())
            self.assertEqual(1, result.returncode, result.stdout + result.stderr)
            self.assertIn("WITHDRAW", result.stdout)

    def test_local_handoff_then_withdraw(self):
        # API stand-in runs here. UI proxy and kernel stand-in are separate child processes.
        with tempfile.TemporaryDirectory() as tmp, HTTPServer(("127.0.0.1", 0), Handler) as api:
            root = Path(tmp).resolve()
            api_port = api.server_port
            Thread(target=api.serve_forever, daemon=True).start()
            try:
                with subprocess.Popen([sys.executable, "-B", __file__, "--web", str(api_port)],
                                      stdin=subprocess.PIPE, stdout=subprocess.PIPE, cwd=root) as web, \
                     subprocess.Popen([sys.executable, "-I", "-c", "input()"],
                                      stdin=subprocess.PIPE, cwd=root) as kernel:
                    server = None
                    try:
                        web_port = int(web.stdout.readline())
                        server = fixture_server(web, web_port)
                        processes = {}
                        for role, pid in (("api", os.getpid()), ("web", server.pid), ("kernel", kernel.pid)):
                            process = psutil.Process(pid)
                            file = Path(__file__).resolve() if role == "api" else root / role
                            if role != "api":
                                file.write_bytes(role.encode())
                            processes[role] = dict(pid=pid, started_ms=round(process.create_time()*1000),
                                                   file=file.relative_to(Path(process.cwd()).resolve()).as_posix(),
                                                   digest=digest(file.read_bytes()))
                        time.sleep(1.05)
                        data = fixture(root, web_port, api_port, processes)
                        result = handoff(root, data)
                        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
                        self.assertIn("REPORT_RECHECK", result.stdout)
                        self.assertIn("WITHDRAW", handoff(root, data, digest(b"other")).stdout)
                        (root / "web").write_bytes(b"replacement")
                        self.assertIn("WITHDRAW", handoff(root, data).stdout)
                        (root / "web").write_bytes(b"web")
                        kernel.stdin.write(b"stop\n")
                        kernel.stdin.flush()
                        kernel.wait(timeout=5)
                        self.assertIn("WITHDRAW", handoff(root, data).stdout)
                    finally:
                        if server and server.pid != web.pid and server.is_running():
                            server.terminate()
                        for child in (web, kernel):
                            if child.poll() is None:
                                child.terminate()
            finally:
                api.shutdown()


class Handler(BaseHTTPRequestHandler):
    def log_message(self, *args):
        pass

    def do_GET(self):
        if self.path == "/":
            body = b"<html>fixture</html>"
        elif hasattr(self.server, "upstream"):
            conn = HTTPConnection("127.0.0.1", self.server.upstream, timeout=2)
            conn.request("GET", self.path)
            body = conn.getresponse().read()
            conn.close()
        else:
            body = b'{"status":"READY"}'
        self.send_response(200)
        self.end_headers()
        self.wfile.write(body)


def digest(raw):
    return "sha256:" + hashlib.sha256(raw).hexdigest()


def write(path, obj):
    raw = json.dumps(obj).encode()
    path.write_bytes(raw)
    return digest(raw)


def fixture(root, web=3001, api=28180, processes=None):
    now = int(time.time())
    ids = [f"case-{i}" for i in range(54)]
    (root / "artifact").write_bytes(b"demo package")
    candidate = dict(sprint="S2", pr=1, build_id="S2-B1-ddddddd", head_sha="c"*40,
                     base_sha="a"*40, tested_sha="d"*40, artifact_hash=digest(b"demo package"))
    frozen = dict(test_sha="b"*40, files=[dict(path="demo", digest=digest(b"demo"))],
                  discovery_command="list", run_command="run", reference_version="v2", test_ids=ids)
    plan = dict(server="liao-chenhao-lab", host_digest=digest(socket.gethostname().encode()),
                web_port=web, api_port=api, ui_digest=digest(b"<html>fixture</html>"),
                processes=processes, candidate_digest=write(root / "candidate.json", candidate),
                manifest_digest=write(root / "freeze.json", frozen), test_sha=frozen["test_sha"],
                test_ids=ids, run_id="QA-r2", start=now-120, end=now+600)
    manifest = f"candidate_sha256: {plan['candidate_digest']}\n".encode()
    (root / "manifest.md").write_bytes(manifest)
    plan["build_manifest_digest"] = digest(manifest)
    plan["processes"] = processes or dict(api=dict(pid=102), kernel=dict(pid=103))
    binding = dict(plan_digest=write(root / "plan.json", plan), run_id=plan["run_id"],
                   test_sha=plan["test_sha"])
    events = [dict(**binding, id=key, status="passed") for key in ids]
    log = b"".join(json.dumps(row).encode()+b"\n" for row in events)
    (root / "events.jsonl").write_bytes(log)
    run = dict(**binding, decision="passed", independent=True, anomalies=[], blocking_defects=[],
               started=now-60, finished=now-10, discovered=ids,
               reference_version="v2", manifest_digest=plan["manifest_digest"], log_digest=digest(log),
               results_digest=write(root / "results.json", dict(executed=ids, skipped=[])),
               tested_sha=candidate["tested_sha"], base_sha=candidate["base_sha"])
    data = dict(report(), candidate=candidate, test_sha=plan["test_sha"])
    at = time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime(now))
    data["envelope"]["delivered_at"] = data["envelope"]["receipt"]["first_action_at"] = at
    data["envelope"]["artifacts"] = [write(root / "run.json", run)]
    body = dict(case_id="ieee9_wscc", converged=True, python="3.11.9", tool="pandapower 3.5.6",
                f_hz=60, check_node=dict(bus_id=5, voltage_kv=336.5379, unit="kV"))
    smoke = dict(**binding, at=now-5, url=f"http://127.0.0.1:{web}/api/simulation/run",
                 upstream=f"http://127.0.0.1:{api}/api/simulation/run", method="POST",
                 status=200, response=body, kernel_pid=103, api_pid=102,
                 controller="Simulation run: user=<redacted>, case=ieee9_wscc, converged=true, "
                            "node=5, voltage_kv=336.5379, elapsed_ms=64")
    if processes:
        run.update(started=now, finished=now)
        data["envelope"]["artifacts"] = [write(root / "run.json", run)]
        smoke.update(at=now, api_pid=processes["api"]["pid"], kernel_pid=processes["kernel"]["pid"])
    write(root / "controller.json", dict(**binding, observed=smoke["at"], pid=smoke["api_pid"],
          kernel_pid=smoke["kernel_pid"], endpoint=smoke["upstream"], line=smoke.pop("controller")))
    write(root / "smoke.json", smoke)
    return data


class EvidenceTest(unittest.TestCase):
    def setUp(self):
        import acceptance
        self.gate = acceptance
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.data = fixture(self.root)

    def change(self, name, **fields):
        path = self.root / name
        value = dict(json.loads(path.read_bytes()), **fields)
        hashed = write(path, value)
        if name == "run.json":
            self.data["envelope"]["artifacts"] = [hashed]
        return hashed

    def check(self):
        with patch.object(self.gate, "probe"):
            return self.gate.verify(self.root, self.data, digest((self.root / "plan.json").read_bytes()))

    def test_complete(self):
        self.assertEqual(self.check()["executed"], 54)

    def test_mixed_revisions_and_bad_outcomes_even_with_new_digests(self):
        rows = [json.loads(row) for row in (self.root / "events.jsonl").read_bytes().splitlines()]
        for fields in (dict(run_id="QA-r1"), dict(plan_digest=digest(b"r1")), dict(test_sha="a"*40),
                       dict(status="failed"), dict(status="error"), dict(id="case-52")):
            with self.subTest(fields=fields), self.assertRaises(self.gate.Blocked):
                log = b"".join(json.dumps(dict(row, **fields) if i < 48 else row).encode()+b"\n"
                               for i, row in enumerate(rows))
                (self.root / "events.jsonl").write_bytes(log)
                self.change("run.json", log_digest=digest(log))
                self.check()

    def test_incomplete_or_inconsistent(self):
        for fields in (dict(anomalies=["timeout"]), dict(blocking_defects=["open"]),
                       dict(discovered=["case-0"]), dict(independent=False), dict(test_sha="f"*40),
                       dict(decision="returned"), dict(finished=int(time.time())+1)):
            with self.subTest(fields=fields), self.assertRaises(self.gate.Blocked):
                self.data = fixture(self.root)
                self.change("run.json", **fields)
                self.check()
        ids = [f"case-{i}" for i in range(54)]
        for executed, skipped in [(ids[:-1], []), (ids, ids[:1]), (ids+["extra"], [])]:
            with self.subTest(count=len(executed)), self.assertRaises(self.gate.Blocked):
                self.data = fixture(self.root)
                self.change("run.json", results_digest=self.change("results.json",
                            executed=executed, skipped=skipped))
                self.check()

    def test_wrong_host_package_and_handoff(self):
        for key in self.data["candidate"]:
            with self.subTest(key=key), self.assertRaises(self.gate.Blocked):
                self.data = fixture(self.root)
                self.data["candidate"][key] = "changed"
                self.check()
        for path in ("artifact", "manifest.md", "controller.json", "smoke.json", "events.jsonl",
                     "freeze.json", "run.json"):
            with self.subTest(path=path), self.assertRaises(self.gate.Blocked):
                self.data = fixture(self.root)
                (self.root / path).write_bytes(b"changed")
                self.check()
        self.data = fixture(self.root)
        with patch.object(socket, "gethostname", return_value="other"), self.assertRaises(self.gate.Blocked):
            self.check()
        (self.root / "withdrawn").touch()
        with self.assertRaises(self.gate.Blocked):
            self.check()

    def test_static_health_wrong_chain_and_expiry(self):
        for fields in (dict(response={"status": "UP"}), dict(status=401), dict(method="GET"), dict(mock=True),
                       dict(url="http://127.0.0.1:28200/api/simulation/run"), dict(kernel_pid=777),
                       dict(upstream="http://127.0.0.1:28280/api/simulation/run"),
                       dict(plan_digest=digest(b"old")), dict(at=int(time.time())+120)):
            with self.subTest(fields=fields), self.assertRaises(self.gate.Blocked):
                self.data = fixture(self.root)
                self.change("smoke.json", **fields)
                self.check()
        for fields in (dict(observed=1), dict(line="ok"), dict(pid=104), dict(endpoint="other")):
            with self.subTest(fields=fields), self.assertRaises(self.gate.Blocked):
                self.data = fixture(self.root)
                self.change("controller.json", **fields)
                self.check()
        self.data = fixture(self.root)
        for delay in (301, 610):
            with patch.object(time, "time", return_value=time.time()+delay), self.assertRaises(self.gate.Blocked):
                self.check()


if __name__ == "__main__":
    if sys.argv[1:2] == ["--web"]:
        with HTTPServer(("127.0.0.1", 0), Handler) as server:
            server.upstream = int(sys.argv[2])
            print(server.server_port, flush=True)
            server.serve_forever()
    else:
        unittest.main()
