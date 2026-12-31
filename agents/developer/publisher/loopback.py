"""Test fixture only. A real bare Git receiver behind loopback HTTP, synthetic GitHub metadata."""
from base64 import b64decode, urlsafe_b64decode
from datetime import datetime, timezone
from http.client import HTTPConnection
from http.server import BaseHTTPRequestHandler, HTTPServer
import os
from pathlib import Path
import secrets
import shutil
import subprocess
import threading
import time
from unittest.mock import patch
from urllib.parse import urlsplit

from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import padding, rsa

import agent
from contract import REPO, decode, digest, encode
import github_app as api

ENV = dict(os.environ, GIT_CONFIG_GLOBAL=os.devnull, GIT_CONFIG_NOSYSTEM="1", GIT_ALLOW_PROTOCOL="",
           GIT_AUTHOR_NAME="fixture", GIT_COMMITTER_NAME="fixture", GIT_AUTHOR_EMAIL="fixture@example.invalid",
           GIT_COMMITTER_EMAIL="fixture@example.invalid")
QA = "test/s2-03-contract"
DEV = "feat/s2-04-contract"
TEST = "script/test/contract.test.mjs"
JAVA = "deliverable/core/src/app/src/main/java/com/sconnect/server/a/A.java"
FILES = ["sprints/S2/freeze-s2-003-contract.json", "sprints/S2/runs/S2-003/red.json",
         "sprints/S2/runs/S2-003/red.xml"]
BOT = dict(id=12, login="fixture[bot]", type="Bot")
REPO_INFO = dict(id=9, full_name=REPO)


def git(path, *args, data=None):
    return subprocess.run(["git", *args], input=data, check=True, capture_output=True, cwd=path, env=ENV).stdout


def put(root, name, data):
    path = root / name
    path.parent.mkdir(exist_ok=True, parents=True)
    path.write_bytes(data if isinstance(data, bytes) else encode(data))


def commit(path, msg):
    git(path, "add", "-A")
    git(path, "commit", "-qm", msg)
    return git(path, "rev-parse", "HEAD").decode().strip()


def objects(path, *commits):
    return git(path, "pack-objects", "--stdout", "--revs", data=("\n".join(commits)+"\n").encode())


class Host:
    stopped = False

    def __init__(self, tmp):
        self.state = tmp / "state"
        self.state.mkdir()
        self.key = rsa.generate_private_key(public_exponent=65537, key_size=2048)
        self.ids = {k: f"S-1-5-21-{i}" for i, k in enumerate(
            ("service", "qa", "developer", "dispatcher", "leader", "observer"), 1)}
        self.cfg = dict(enabled=True, repo=REPO, sids=self.ids,
                        github=dict(repo_id=9, app_id=55, installation_id=66, slug="fixture", developer_id=12),
                        reader=dict(repo_id=9, developer_id=12, actor_id=87, architect_id=88, actor="sm[bot]",
                                    writer_app_id=123, installation_id=124,
                                    checks=dict(test=dict(app_id=6, association="head_sha"))),
                        tools=dict(git=shutil.which("git"), pwsh=shutil.which("pwsh")))
        self.pin = digest(encode(self.cfg))
        self.records = {}

    def read(self, role, *parts):
        return self.records[(role, *parts)]

    def active(self, key):
        if self.stopped or self.pin != digest(encode(self.cfg)):
            raise ValueError

    def pem(self):
        return self.key.private_bytes(serialization.Encoding.PEM, serialization.PrivateFormat.PKCS8,
                                      serialization.NoEncryption())

    def grant(self, job, files):
        key = job["id"]
        job["files"] = {k: digest(v) for k, v in files.items()}
        self.records["dispatcher", key+".json"] = encode(job)
        now = int(time.time())
        self.records["leader", key+".json"] = encode(dict(id=key, by=self.ids["leader"],
            scope="development-"+job["action"], job_sha256=digest(encode(job)), config_sha256=self.pin,
            issued=now, expires=now+600, decision="approved"))
        for name, data in files.items():
            self.records["observer", key, name] = data


class Fixture:
    def __init__(self, tmp):
        self.tmp = tmp
        self.host = Host(tmp)
        self.repo, self.remote = tmp / "local", tmp / "bare"
        for path, flags in ((self.repo, []), (self.remote, ["--bare"])):
            path.mkdir()
            git(path, "init", "-q", "-b", "main", *flags)
        put(self.repo, JAVA, b"package com.sconnect.server.a;\nclass A {}\n")
        put(self.repo, "deliverable/app", b"old")
        self.base = commit(self.repo, "base")
        git(self.remote, "index-pack", "--stdin", data=objects(self.repo, self.base))
        self.ref("main", self.base)
        put(self.repo, TEST, b"test\n")
        self.test = commit(self.repo, "test")
        self.freeze()
        self.implement()

    def ref(self, name, sha=None):
        ref = "refs/heads/" + name
        if sha:
            git(self.remote, "update-ref", ref, sha)
        try:
            return git(self.remote, "rev-parse", "--verify", ref).decode().strip()
        except subprocess.CalledProcessError:
            return None

    def freeze(self, branch=QA, assertion="expected nine nodes but received one"):
        self.branch = branch
        git(self.repo, "switch", "--detach", "-q", self.test)
        self.manifest = dict(test_sha=self.test, reference_version="v1", test_ids=["TC01"],
                             files=[dict(path=TEST, digest=digest((self.repo / TEST).read_bytes()))],
                             discovery_command="list", run_command="run all")
        url = "https://github.com/" + REPO + "/commit/" + self.test
        self.xml = ('<testsuite><properties><property name="run_id" value="qa-run"/>'
                    f'<property name="test_sha" value="{self.test}"/>'
                    f'<property name="baseline_sha" value="{self.base}"/>'
                    '<property name="reproduce" value="run test"/></properties>'
                    f'<testcase name="TC01"><failure type="AssertionError" message="{assertion}"/>'
                    '</testcase></testsuite>').encode()
        card = dict(requirement="PBI-1", criteria=["AC01"], test_case="TC01", producer="qa",
                    receiver="developer", baseline_sha=self.base, test_sha=self.test,
                    environment="isolated", reproduce="run test", observed=assertion, evidence=url,
                    next_action="implement", return_to=None, artifacts=[dict(type="test_commit", url=url)],
                    recheck=dict(by="developer", conclusion="accepted", at="2026-01-01T00:00:00Z", note="replayed"))
        self.original = None
        self.paths = FILES.copy()
        if branch.endswith("-r2"):
            self.original = self.tip
            self.paths[0] = FILES[0][:-5] + "-r2.json"
            self.manifest["revision_of"] = dict(original_test_sha=self.source[2], original_manifest=FILES[0],
                                                 reason="new assertion", defect_evidence="defect-1")
        for name, data in zip(self.paths, [self.manifest, card, self.xml]):
            put(self.repo, name, data)
        self.tip = commit(self.repo, "evidence")
        self.source = [branch, self.base, self.test, self.tip]

    def implement(self, value=b"new", trailer=True, initial=True):
        if initial:
            git(self.repo, "switch", "--detach", "-q", self.test)
        put(self.repo, "deliverable/app", value)
        msg = "implementation"
        if trailer:
            msg += "\n\nQA-Freeze: " + " ".join(self.source)
        self.head = commit(self.repo, msg)

    def job(self, action, key, old=None, previous=None):
        qa = action == "freeze"
        role = "qa" if qa else "developer"
        head = dict(start=self.test, freeze=self.tip, develop=self.head)[action]
        refs = [head, self.tip] + ([self.original] if self.original else [])
        files = {"objects.pack": objects(self.repo, *refs), "red.xml": self.xml,
                 "replay.xml": self.xml.replace(b"qa-run", b"dev-run")}
        if self.original:
            files["revision-defect.log"] = b"defect"
        log = b"TC01"
        raw = dict(started=1, finished=1, log_digest=digest(log), exit_code=0)
        files["discovery.log"] = log
        pin = digest(encode(self.manifest))
        files["discovery.json"] = encode(dict(raw, run_id="discovery", role="qa", sha=self.test,
                                               ids=["TC01"], manifest_digest=pin))
        pr = None
        allow = [TEST, *self.paths] if qa else []
        if action == "develop":
            allow = ["deliverable/app"]
            pr = dict(title="Update" if old else "Create", body="body", number=7 if old else None, previous=previous)
            files["green.log"] = files["refactor.log"] = log
            files["results.json"] = encode(dict(executed=["TC01"], skipped=[]))
            files["refactor.json"] = encode(dict(raw, run_id="refactor", role="developer", sha=head))
            files["green.json"] = encode(dict(raw, run_id="green", role="developer", sha=head, tested_sha=head,
                test_sha=self.test, base_sha=self.test, reference_version="v1", manifest_digest=pin,
                results_digest=digest(files["results.json"]), discovered=["TC01"]))
        job = dict(id=key, task="t-03", role=role, sid=self.host.ids[role], repo=REPO,
                   base_ref="main", base_sha=self.base, source=self.source, original_tip=self.original,
                   branch=self.branch if qa else DEV, head_sha=head, old_sha=old, allow=allow,
                   pr=pr, requirement="PBI-1", action=action)
        self.host.grant(job, files)
        return job, files


class Loopback:
    pr = None
    fail = None
    bot = BOT
    duplicate = False
    ci_app = 6

    def __init__(self, fixture):
        self.f = fixture
        self.writes = []
        self.tokens = set()
        self.secrets = []
        self.errors = []
        app = self

        class Handler(BaseHTTPRequestHandler):
            def log_message(self, *args):
                pass

            def call(self):
                raw = self.rfile.read(int(self.headers.get("Content-Length", 0)))
                try:
                    code, value = app.route(self.command, urlsplit(self.path).path, self.headers["Authorization"], raw)
                except Exception as exc:
                    app.errors.append(type(exc).__name__)
                    code, value = 500, {}
                if app.fail == self.command + " " + urlsplit(self.path).path:
                    app.fail = None
                    self.close_connection = True
                    return
                self.send_response(code)
                self.end_headers()
                self.wfile.write(value if isinstance(value, bytes) else encode(value))

            do_POST = do_GET = do_DELETE = do_PATCH = call

        self.server = HTTPServer(("127.0.0.1", 0), Handler)
        self.thread = threading.Thread(target=self.server.serve_forever, args=(.02,), daemon=True)
        self.thread.start()
        self.patch = patch.object(api, "HTTPSConnection", lambda host, timeout:
                                  HTTPConnection("127.0.0.1", self.server.server_port, timeout=timeout))
        self.patch.start()

    def close(self):
        self.patch.stop()
        self.server.shutdown()
        self.server.server_close()
        self.thread.join()

    def route(self, method, path, auth, raw):
        verb, token = auth.split()
        if path in ("/app", api.ROOT+"/installation", "/app/installations/66/access_tokens"):
            data, signature = token.rsplit(".", 1)
            self.f.host.key.public_key().verify(urlsafe_b64decode(signature+"=="), data.encode(),
                                                padding.PKCS1v15(), hashes.SHA256())
            self.secrets.append(token.encode())
            if path == "/app":
                return 200, dict(id=55, slug="fixture")
            if path.endswith("/installation"):
                return 200, dict(id=66, app_id=55, account=dict(login="xxxxdxc"), suspended_at=None,
                                 repository_selection="selected")
            assert decode(raw)["repository_ids"] == [9]
            value = secrets.token_hex(20)
            self.tokens.add(value)
            self.secrets.append(value.encode())
            return 201, dict(token=value, permissions=decode(raw)["permissions"],
                             expires_at=datetime.fromtimestamp(time.time()+3500, timezone.utc).isoformat())
        if verb == "Basic":
            token = b64decode(token).decode().split(":")[1]
        assert token in self.tokens
        if path == "/installation/token":
            self.tokens.remove(token)
            return 204, b""
        if path == "/installation/repositories":
            return 200, dict(total_count=1, repositories=[REPO_INFO])
        if path == "/users/fixture%5Bbot%5D":
            return 200, self.bot
        if path == api.ROOT:
            return 200, REPO_INFO
        if path.startswith(api.ROOT + "/git/ref/heads/"):
            name = path.split("/heads/")[1]
            sha = self.f.ref(name)
            if not sha:
                return 404, {}
            return 200, dict(ref="refs/heads/"+name, object=dict(type="commit", sha=sha))
        if path == api.GIT + "info/refs":
            return 200, b"001f# service=git-receive-pack\n0000" + git(
                self.f.remote, "receive-pack", "--stateless-rpc", "--advertise-refs", ".")
        if path == api.GIT + "git-receive-pack":
            self.writes.append("push")
            return 200, git(self.f.remote, "receive-pack", "--stateless-rpc", ".", data=raw)
        if path == api.ROOT + "/pulls" and method == "GET":
            return 200, [dict(number=7)] * (2 if self.duplicate else int(bool(self.pr)))
        if path.startswith(api.ROOT + "/pulls"):
            if method in ("POST", "PATCH"):
                self.writes.append(method)
                body = decode(raw)
                self.pr = dict(number=7, title=body["title"], body=body["body"])
                return (201 if method == "POST" else 200), self.pr
            return 200, dict(self.pr, state="open", merged=False, draft=False, user=self.bot,
                base=dict(repo=REPO_INFO, ref="main", sha=self.f.ref("main")),
                head=dict(repo=REPO_INFO, ref=DEV, sha=self.f.ref(DEV)))
        if path.endswith("/check-runs"):
            return 200, dict(total_count=1, check_runs=[dict(name="test", head_sha=self.f.ref(DEV),
                app=dict(id=self.ci_app), id=32, status="completed", conclusion="success")])
        raise ValueError
