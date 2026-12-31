"""Windows integration tests. Only synthetic operators, local Git and loopback HTTP."""
from contextlib import closing
from datetime import datetime, timezone
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import json
import os
from pathlib import Path
import shutil
import sqlite3
import subprocess
import sys
import threading
import time
import unittest
from unittest.mock import patch

import package_reader as package

ROOT = package.ROOT
sys.path.extend(str(p.parent) for p in package.MODULES)
sys.path.append(str(ROOT / "tests/governance"))
import reader
import test_profiles
import test_acceptance
import tdd_source_test
import delivery
import resume
from reader_sources import board, file_digest, REPO

encode, digest = delivery.encode, delivery.digest


def write(path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(obj if isinstance(obj, bytes) else encode(obj))
    return file_digest(path)


def iso(epoch):
    return datetime.fromtimestamp(epoch, timezone.utc).isoformat()


class Handler(BaseHTTPRequestHandler):
    def log_message(self, *args):
        pass

    def do_GET(self):
        result = self.server.pages.get(self.path)
        self.send_response(result if type(result) is int else 404 if result is None else 200)
        self.end_headers()
        self.wfile.write(encode(result))

    def do_POST(self):
        data = json.loads(self.rfile.read(int(self.headers["Content-Length"])))
        if self.path == "/graphql" and "reviewThreads" in data["query"]:
            self.do_GET()
        else:
            self.send_error(400)


FAKE_LARK = b"""
import sys, json, http.client
assert sys.argv[1:3] == ['--profile','course-software-testing']
if sys.argv[3:] == ['whoami','--as','bot']:
    path = '/whoami'
else:
    assert sys.argv[3:8] == ['api','POST','/open-apis/bitable/v1/apps/base0/tables/table0/records/search',
                             '--as','bot']
    assert json.loads(sys.argv[-1])['automatic_fields'] is True
    path = '/records'
c = http.client.HTTPConnection('127.0.0.1', PORT)
c.request('GET', path)
sys.stdout.buffer.write(c.getresponse().read())
"""


class Sandbox(unittest.TestCase):
    git = test_profiles.Profiles.git
    publish = test_profiles.Profiles.publish

    def setUp(self):
        self.enterContext(patch.dict(os.environ, GIT_CONFIG_GLOBAL=os.devnull, GIT_CONFIG_NOSYSTEM="1",
                                     GIT_ALLOW_PROTOCOL="file", GIT_TERMINAL_PROMPT="0"))
        test_profiles.Profiles.setUp(self)
        self.server = ThreadingHTTPServer(("127.0.0.1", 0), Handler)
        threading.Thread(target=self.server.serve_forever, daemon=True).start()
        self.addCleanup(self.server.server_close)
        self.addCleanup(self.server.shutdown)
        self.server.pages = self.pages = {}
        self.prefix = "/repos/" + REPO
        port = str(self.server.server_port)
        self.pages["/whoami"] = dict(profile="course-software-testing", appId="cli_aabfba2647385bd3",
                                     brand="feishu", available=True, identity="bot")
        self.rows = []
        self.pages["/records"] = dict(code=0, data=dict(items=self.rows, total=0, has_more=False))
        lark = self.control / "lark.exe"
        write(lark, package.launcher({"__main__.py": FAKE_LARK.replace(b"PORT", port.encode())}))
        tools = {}
        for k, path in dict(lark=lark, git=shutil.which("git"), pwsh=shutil.which("pwsh"),
                            python=sys.executable).items():
            path = Path(path).resolve()
            tools[k] = dict(path=str(path), sha256=reader.tool_digest(path))
        self.sha = self.policy["rules"]["rules_sha"]
        self.config = self.control / "reader.json"
        self.home = self.control.parent / "hermes"
        self.sprint = "S1"
        self.state = self.control / "reader-state/S1"
        self.cfg = dict(tools=tools, rules=str(self.repo), rules_sha=self.sha, control=str(self.control),
                        board="offline", hermes_root=str(self.home), reviewer_ref="human", qa_ref="qa",
                        hermes_revision="a6a705983d77be85fa50121eb5f7768f4f6c321d",
                        feishu=dict(base="base0", table="table0", people=dict(leader="ou_a")),
                        dialogue=dict(enabled=True, person="李佳雨", reviewer_ref="human",
                                      broker_sid="S-1-5-21-1-2-3-1001", reviewer_sid="S-1-5-21-1-2-3-1002"),
                        github=dict(repo_id=9, architect_id=17, developer_id=12, actor_id=88,
                                    actor="sm", writer_app_id=90, installation_id=91,
                                    checks=dict(test=dict(app_id=6, association="head_sha", checkout="head_sha",
                                                          workflow="ci@v1", rules_version="v1"))),
                        trees={"S1": {}})
        self.pages[self.prefix] = dict(id=9, full_name=REPO, allow_merge_commit=True, allow_auto_merge=False)
        self.ref("main", self.sha)
        self.now = int(time.time())
        self.policy["rules"].update(rules_version="v1", d1_evidence_source="d1")
        self.policy.update(goal=dict(id="GOAL-001", revision=2), baseline_sha=self.sha)
        for role in (*resume.STAGES, "developer"):
            home = self.control.parent / role
            home.mkdir()
            self.policy["roles"][role] = dict(assignee=role, workspace=str(home))
        self.exe = self.control / "reader.exe"
        self.port = port
        self.ctx = dict(board="offline", sprint="S1", rules_sha=self.sha, baseline_sha=self.sha,
                        goal=self.policy["goal"])
        self.index = dict(self.ctx, base_sha=self.sha, issued=self.now-1, expires=self.now+285,
                          merged=False, records={}, files={})
        self.db = self.home / "kanban/boards/offline/kanban.db"
        self.db.parent.mkdir(parents=True)
        with closing(sqlite3.connect(self.db)) as db:
            db.executescript("""
            CREATE TABLE tasks(id,title,assignee,status,workspace_kind,workspace_path,body,
                               claim_lock,worker_pid,current_run_id);
            CREATE TABLE task_links(parent_id,child_id);
            CREATE TABLE task_runs(id,task_id,profile,outcome,metadata,ended_at);
            CREATE TABLE task_events(task_id,run_id,kind);
            """)
        write(self.control / "reader.github", b"fixture")
        self.install()
        self.order()
        self.start = self.bind("start", rounds=reader.ROUNDS, approval=self.approval,
                               d1=self.d1, roles=self.policy["roles"])

    def ref(self, name, sha):
        self.pages[self.prefix + "/git/ref/heads/" + name] = {
            "ref": "refs/heads/" + name, "object": dict(type="commit", sha=sha)}

    def install(self):
        write(self.config, self.cfg)
        # Transport substitution exists only inside this temporary test binary.
        original = package.launcher

        def isolated(modules):
            # Temporary directories use the test user, never a real broker or production ACL.
            modules["windows_host.py"] = b"def protected(*args, **kwargs): pass"
            modules["reader_sources.py"] = modules["reader_sources.py"].replace(
                b'HTTPSConnection("api.github.com", timeout=6)',
                b'__import__("http.client").client.HTTPConnection("127.0.0.1", ' + self.port.encode() + b')')
            return original(modules)

        with patch.object(package, "launcher", isolated):
            binary = package.build(self.config)
            self.assertEqual(binary, package.build(self.config))
        write(self.exe, binary)
        self.policy["delivery"] = self.delivery = dict(mode="auto", reviewer_ref="human",
            rounds=reader.ROUNDS, reader=str(self.exe), reader_sha256=digest(binary))

    def order(self):
        self.approval = dict(by="human", source="review", ref="start", decision="approved", board="offline",
                             scope="formal-sprint-start", sprint="S1", baseline_sha=self.ctx["baseline_sha"],
                             rules_version="v1", rules_sha=self.sha)
        self.d1 = dict(ref="demo", source="d1", decision="passed", scope="d1-rehearsal",
                       rules_version="v1", rules_sha=self.sha)
        self.rows.clear()
        self.row("S1/start", self.approval)
        self.row("S1/d1", self.d1)
        self.row("rounds", dict(rounds=reader.ROUNDS, start_ref="start", rules_sha=self.sha, board="offline"))
        self.row("profiles", self.approved)
        self.put("d1.log", b"demo")
        self.publish()
        path = self.control / "approval-readback.json"
        write(path, dict(json.loads(path.read_bytes()), start_approval=self.approval, d1=self.d1))

    def row(self, slot, payload, who="ou_a", offset=0):
        name = f"rec{len(self.rows)}"
        data = encode(payload)
        at = (self.now + offset) * 1000
        self.rows.append(dict(record_id=name, fields=dict(slot=slot, payload=data.decode()),
                              created_by=dict(id=who), last_modified_by=dict(id=who),
                              created_time=at, last_modified_time=at))
        self.pages["/records"]["data"]["total"] = len(self.rows)
        self.index["records"][slot] = dict(id=name, modified=at, sha256=digest(data))

    def put(self, path, obj):
        pin = write(self.state / path, obj)
        self.index["files"][path] = pin
        return pin

    def bind(self, stage, record=None, **extra):
        q = dict(stage=stage, context=self.ctx.copy(), checks=reader.CHECKS[stage].split(), **extra)
        name = stage + ("-" + self.ctx["stage"] if stage == "create" else "")
        self.put(name + ".json", dict(record or {}, binding=digest(encode(q))))
        write(self.state / "index.json", self.index)
        return q

    def verify(self, q):
        return delivery.verify(self.delivery, q["stage"], q["context"], " ".join(q["checks"]),
                               **{k: v for k, v in q.items() if k not in ("stage", "context", "checks")})

    def blocked(self, q):
        with self.assertRaises(delivery.Blocked):
            self.verify(q)


class Protocol(Sandbox):
    def test_start_and_create(self):
        result = self.verify(self.start)
        self.assertEqual(set(result["proofs"]), set(self.start["checks"]))
        workspace = self.policy["roles"]["devops"]["workspace"]
        self.git("worktree", "add", "--detach", workspace, self.sha)
        self.git("remote", "add", "origin", "https://github.com/" + REPO + ".git")
        self.git("update-ref", "refs/remotes/origin/main", self.sha)
        inputs = dict(self.ctx, rules_version="v1")
        key = "sconnect-s1-devops-" + digest(json.dumps(dict(inputs, role="devops"), sort_keys=True).encode())[7:]
        title = f"SConnect S1 devops [{key}]"
        lease = dict(role="devops", title=title, workspace=workspace, checkout_sha=self.sha)
        self.ctx.update(stage="devops", parent_card=None, devops=None, qa=None, rules_version="v1")
        self.put("lease.json", dict(lease, conflicts=[], exclusive=True, start=self.now-1, end=self.now+60))
        create = self.bind("create", dict(completed=[]), **lease)
        self.verify(create)
        self.blocked(dict(create, workspace=str(self.control)))
        write(Path(workspace) / "dirty", b"changed")
        self.blocked(create)

    def test_protocol(self):
        data = b"\n " + encode(dict(self.start, nonce="3"*32)) + b"\r\n"
        result = subprocess.run([self.exe], input=data, capture_output=True, check=True)
        self.assertEqual(json.loads(result.stdout)["request_sha256"], digest(data))
        self.assertEqual(result.stderr, b"")
        for bad in (data.replace(b"3"*32, b"bad"), b'{"nonce":"0",' + data[3:], data[:20]):
            proc = subprocess.run([self.exe], input=bad, capture_output=True)
            self.assertFalse(proc.stdout)
            self.assertNotEqual(proc.returncode, 0)
        with patch.object(delivery.subprocess, "run", return_value=result):
            self.blocked(self.start)
        self.blocked(dict(self.start, checks=["start"]))
        self.blocked(dict(self.start, command="ignored"))
        self.blocked(dict(self.start, context=dict(self.ctx, board="other")))
        write(self.config, dict(self.cfg, board="other"))
        self.blocked(self.start)

    def test_revocation(self):
        self.pages["/whoami"]["appId"] = "wrong"
        self.blocked(self.start)
        self.pages["/whoami"]["appId"] = "cli_aabfba2647385bd3"
        self.rows[0]["last_modified_by"]["id"] = "ou_b"
        self.blocked(self.start)
        self.rows[0]["last_modified_by"]["id"] = "ou_a"
        self.rows[0]["fields"]["payload"] = encode(dict(self.approval, decision="withdrawn")).decode()
        self.blocked(self.start)
        self.rows[0]["fields"]["payload"] = encode(self.approval).decode()
        self.pages["/records"]["data"]["has_more"] = True
        self.blocked(self.start)
        self.pages["/records"]["data"]["has_more"] = False
        self.index["expires"] = self.now
        write(self.state / "index.json", self.index)
        self.blocked(self.start)
