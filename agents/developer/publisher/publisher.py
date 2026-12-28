"""The sole dispatcher. Each external mutation has a durable, single-use intent."""
from contextlib import closing
import os
from pathlib import Path
import sqlite3
import subprocess
import sys
from tempfile import TemporaryDirectory
import time

from contract import Blocked, check_id, config, decode, digest, encode, need, order
from github_app import session

HERE = Path(__file__).resolve().parent


def environment(root, tools):
    env = {k: os.environ[k] for k in ("SystemRoot", "WINDIR", "COMSPEC", "PATHEXT") if k in os.environ}
    return dict(env, PATH=os.pathsep.join(str(Path(tools[k]).parent) for k in ("git", "pwsh"))
                + os.pathsep + str(Path(os.environ["SystemRoot"]) / "System32"),
                HOME=str(root), TEMP=str(root), TMP=str(root), NoDefaultCurrentDirectoryInExePath="1",
                GIT_CONFIG_NOSYSTEM="1", GIT_CONFIG_GLOBAL=os.devnull, GIT_ATTR_NOSYSTEM="1",
                GIT_TERMINAL_PROMPT="0", GIT_ALLOW_PROTOCOL="", GIT_NO_LAZY_FETCH="1",
                GIT_NO_REPLACE_OBJECTS="1")


class Authority:
    """host verifies Windows ACLs before reads. Separate trusted authors for each input."""
    def __init__(self, host, caller, key):
        check_id(key)
        self.host, self.key, self.caller = host, key, caller
        self.cfg = host.cfg
        config(self.cfg)
        self.job_raw = host.read("dispatcher", key + ".json")
        self.job = decode(self.job_raw)
        order(self.job, key, caller, self.cfg)
        self.approval = host.read("leader", key + ".json")
        self.pin = digest(encode([host.pin, digest(self.job_raw), digest(self.approval)]))
        self.guard()

    def guard(self):
        host, key = self.host, self.key
        host.active(key)
        need(host.read("dispatcher", key + ".json") == self.job_raw
             and host.read("leader", key + ".json") == self.approval, "changed")
        a = decode(self.approval)
        need(set(a) == set("id decision by scope issued expires job_sha256 config_sha256".split())
             and a["id"] == key and a["decision"] == "approved" and a["by"] == self.cfg["sids"]["leader"]
             and a["scope"] == "development-" + self.job["action"]
             and a["job_sha256"] == digest(self.job_raw) and a["config_sha256"] == host.pin
             and type(a["issued"]) is type(a["expires"]) is int
             and a["issued"] <= time.time() < a["expires"] <= a["issued"]+3600, "approval")

    def verify(self):
        with TemporaryDirectory(dir=self.host.state) as tmp:
            root = Path(tmp)
            (root / "tools.json").write_bytes(encode(self.cfg["tools"]))
            (root / "job.json").write_bytes(self.job_raw)
            for name, pin in self.job["files"].items():
                raw = self.host.read("observer", self.key, name)
                need(raw and digest(raw) == pin, "evidence")
                (root / name).write_bytes(raw)
            result = subprocess.run([sys.executable, "-I", "-B", "-X", "utf8", HERE / "gate.py"],
                                    env=environment(root, self.cfg["tools"]), cwd=root, timeout=240,
                                    stdin=subprocess.DEVNULL, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
            need(result.returncode == 0, "gate")
            if self.job["action"] != "start":
                return (root / "send.pack").read_bytes()

    def before_write(self):
        for name, pin in self.job["files"].items():
            need(digest(self.host.read("observer", self.key, name)) == pin, "evidence_changed")
        self.guard()


class Journal:
    def __init__(self, db, authority):
        self.db, self.a = db, authority
        db.execute("PRAGMA synchronous=FULL")
        db.execute("""CREATE TABLE IF NOT EXISTS receipts (
            id TEXT PRIMARY KEY, pin TEXT NOT NULL, branch TEXT, head TEXT, stage TEXT, receipt BLOB,
            UNIQUE(branch,head))""")
        self.stage = None
        self.pr = None
        row = db.execute("SELECT pin,stage,receipt FROM receipts WHERE id=?", (authority.key,)).fetchone()
        if row:
            need(row[0] == authority.pin, "approval_reused")
            self.stage = row[1]
            self.pr = decode(row[2]).get("number")

    def record(self, stage, **data):
        j = self.a.job
        if not self.stage:
            self.db.execute("INSERT INTO receipts VALUES (?,?,?,?,?,?)",
                            (self.a.key, self.a.pin, j["branch"], j["head_sha"], stage, encode(data)))
        else:
            self.db.execute("UPDATE receipts SET stage=?,receipt=? WHERE id=?",
                            (stage, encode(data), self.a.key))
        self.db.commit()
        self.stage = stage


def publish(gh, a, log, pack, cmd):
    j = a.job
    head, old, pr = j["head_sha"], j["old_sha"], j["pr"]
    target = gh.source(j)
    if j["action"] == "start":
        need(cmd == "start" and target is None and gh.pull(j, None) is None, "start")
        a.guard()
        return dict(state="verified", branch=j["branch"], source=j["source"], pack=j["files"]["objects.pack"])
    need(cmd in ("submit", "status"))
    if not log.stage:
        need(cmd == "submit" and target == old, "unexpected_ref")
        if pr:
            before = gh.pull(j, old)
            if old is None:
                need(before is None, "existing_pr")
            else:
                need(before and before["number"] == pr["number"] and digest(encode(before)) == pr["previous"],
                     "pr_changed")
        gh.advertise(j)
        need(gh.source(j) == old, "stale_ref")
        a.before_write()
        log.record("push_unknown")
        gh.push(j, pack)
        target = gh.source(j)
    need(target == head, "push_unknown")
    if not pr:
        suffix = j["source"][0].rsplit("-", 1)[1]
        revision = suffix if suffix.startswith("r") and suffix[1:].isdigit() else "r1"
        data = dict(state="frozen", source=j["source"], output=dict(test_sha=j["source"][2], revision=revision))
        a.guard()
        log.record("done", **data)
        return data

    row = gh.pull(j, head)
    if log.stage == "push_unknown":
        if old is None:
            need(row is None, "unexpected_pr")
        else:
            need(row and row["number"] == pr["number"] and digest(encode(row)) == pr["previous"], "pr_changed")
        if cmd == "status":
            return dict(state="pushed_pr_pending")
        need(gh.source(j) == head, "stale_ref")
        a.before_write()
        log.record("pr_unknown")
        log.pr = gh.publish_pr(j)
        row = gh.pull(j, head)
    need(row and row["title"] == pr["title"] and row["body"] == pr["body"]
         and (not pr["number"] or pr["number"] == row["number"])
         and (log.pr is None or log.pr == row["number"]), "pr_unknown")
    n = row["number"]
    result = dict(state="published", number=n, developer_id=a.cfg["github"]["developer_id"],
                  output=dict(pr=n, head_sha=head, base_sha=j["base_sha"]),
                  ci=gh.checks(head, a.cfg["reader"]["checks"]))
    need(gh.source(j) == head and gh.pull(j, head) == row, "changed")
    a.guard()
    log.record("done", **result)
    return result


def handle(host, caller, message):
    need(set(message) == {"op", "id"} and message["op"] in ("submit", "status", "start"), "operation")
    cmd = message["op"]
    a = Authority(host, caller, message["id"])
    need((cmd == "start") == (a.job["action"] == "start"), "operation")
    # Separate lock so committed intent survives process termination and mid-flight disconnects.
    with closing(sqlite3.connect(host.state / "lease.db", timeout=0)) as lock:
        lock.execute("BEGIN EXCLUSIVE")
        with closing(sqlite3.connect(host.state / "receipts.db")) as db:
            log = Journal(db, a)
            need(log.stage or cmd != "status", "no_attempt")
            pack = a.verify()
            write = a.job["role"] if cmd == "submit" and log.stage in (None, "push_unknown") else None
            a.guard()
            try:
                with session(host.cfg["github"], host.pem(), write, a.guard) as gh:
                    return publish(gh, a, log, pack, cmd)
            except Exception:
                if log.stage:
                    return dict(state="unconfirmed", phase=log.stage)
                raise


def dispatch(host, caller, message):
    try:
        return handle(host, caller, message)
    except Blocked as exc:
        return dict(state="blocked", reason=str(exc))
    except Exception:
        return dict(state="blocked", reason="unavailable")
