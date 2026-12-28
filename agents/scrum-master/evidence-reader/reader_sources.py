"""Read-only SConnect adapters. No endpoints, commands, credentials or paths from a request."""
from contextlib import closing
from datetime import datetime
import hashlib
from http.client import HTTPSConnection
import json
import os
from pathlib import Path
import re
import sqlite3
import subprocess
import time

import delivery
import profile_gate

REPO = "xxxxdxc/RuanCe_Zhaoxiaoq"
APP = "cli_aabfba2647385bd3"
PROFILE = "course-software-testing"
LIMIT = 8 << 20


def require(value):
    if not value:
        raise ValueError("unverified source")


def same(a, b):
    require(delivery.encode(a) == delivery.encode(b))


def instant(s):
    value = datetime.fromisoformat(s.replace("Z", "+00:00"))
    require(value.tzinfo and value.timestamp() <= time.time())
    return value.timestamp()


def decode(raw):
    return json.loads(raw.decode("utf-8-sig"), object_pairs_hook=profile_gate.unique,
                      parse_constant=lambda _: require(False))


def checked(path, directory=False):
    path = Path(path)
    require(path.drive and not path.drive.startswith("\\") if os.name == "nt" else path.is_absolute())
    require(all(":" not in p and not p.endswith((" ", ".")) for p in path.parts[1:]))
    return profile_gate.checked(path, directory)


def raw(path):
    path = checked(path)
    require(path.stat().st_size <= LIMIT)
    return path.read_bytes()


def file_digest(path):
    with checked(path).open("rb") as f:
        return "sha256:" + hashlib.file_digest(f, "sha256").hexdigest()


def tool_digest(path):
    # Git for Windows hardlinks cmd/git.exe. Require the approved bytes and an
    # administrator-owned installation, still reject junctions and symlinks.
    path = Path(path)
    checked(path.parent, True)
    require(path.is_file() and not path.lstat().st_file_attributes & 0x400)
    return delivery.digest(path.read_bytes())


def run(command, cwd):
    proc = subprocess.run(command, cwd=cwd, stdin=subprocess.DEVNULL, capture_output=True,
                          timeout=12, check=True)
    require(len(proc.stdout) <= LIMIT)
    return proc.stdout


def git(root, *args):
    return run(["git", "--no-optional-locks", "--no-replace-objects", *args], root).decode().strip()


def checkout(root, sha):
    root = checked(root, True)
    require(delivery.sha(sha) and Path(git(root, "rev-parse", "--show-toplevel")) == root
            and git(root, "rev-parse", "HEAD") == sha
            and git(root, "rev-parse", "--is-shallow-repository") == "false"
            and git(root, "remote", "get-url", "origin") in
            {f"https://github.com/{REPO}.git", f"https://github.com/{REPO}"}
            and not git(root, "status", "--porcelain", "--untracked-files=all"))
    return root


def board(config, policy):
    slug = policy["board"]
    require(re.fullmatch("[a-z0-9][a-z0-9_-]*", slug) and slug == config["board"]
            and config["hermes_revision"] == "a6a705983d77be85fa50121eb5f7768f4f6c321d")
    root = checked(config["hermes_root"], True)
    path = checked((root if slug == "default" else root / "kanban/boards" / slug) / "kanban.db")
    for suffix in ("-wal", "-shm", "-journal"):
        sidecar = path.with_name(path.name + suffix)
        if os.path.lexists(sidecar):
            checked(sidecar)
    # The native list command calls recompute_ready. Never call it here.
    with closing(sqlite3.connect(path.as_uri() + "?mode=ro", uri=True, timeout=2)) as db:
        db.row_factory = sqlite3.Row
        db.execute("PRAGMA query_only=ON")
        db.execute("PRAGMA trusted_schema=OFF")
        db.execute("BEGIN")
        cards = {}
        for row in db.execute("SELECT id,title,assignee,status,workspace_kind,workspace_path,body,"
                              "claim_lock,worker_pid,current_run_id FROM tasks LIMIT 29"):
            task = dict(row)
            key = task["id"]
            require(re.fullmatch("t_[0-9a-f]+", key) and key not in cards and len(cards) < 27
                    and task["status"] in {"done", "todo", "running", "ready"}
                    and task["workspace_kind"] == "dir"
                    and task["workspace_path"] == policy["roles"][task["assignee"]]["workspace"])
            parents = [r[0] for r in db.execute("SELECT parent_id FROM task_links WHERE child_id=?", (key,))]
            cards[key] = dict(task=task, parents=parents)
            if task["status"] == "done":
                require(not any(task[k] for k in ("claim_lock", "worker_pid", "current_run_id")))
                latest = dict(db.execute("SELECT id,profile,outcome,metadata,ended_at FROM task_runs "
                                         "WHERE task_id=? ORDER BY id DESC LIMIT 1", (key,)).fetchone())
                require(latest["profile"] == task["assignee"] and latest["outcome"] == "completed"
                        and 0 < latest["ended_at"] <= time.time())
                latest["metadata"] = decode(latest["metadata"].encode())
                events = db.execute("SELECT kind,run_id FROM task_events WHERE task_id=? AND run_id=? "
                                    "AND kind='completed'", (key, latest["id"])).fetchall()
                require(len(events) == 1)
                cards[key].update(runs=[latest], events=[dict(events[0])])
        require(len({v["task"]["title"] for v in cards.values()}) == len(cards))
        return cards


def field(value):
    if isinstance(value, str):
        return value
    require(isinstance(value, list) and len(value) == 1 and value[0]["type"] == "text")
    return value[0]["text"]


class Feishu:
    """One dedicated, append-only decision table. Never use a person column as identity."""
    def __init__(self, config, control):
        self.cfg = config["feishu"]
        self.control = control
        self.command = [config["tools"]["lark"]["path"], "--profile", PROFILE]
        people = self.cfg["people"]
        require(len(set(people.values())) == len(people) and
                all(re.fullmatch("ou_[A-Za-z0-9_-]+", p) for p in people.values()))
        self.identity()
        app, table = self.cfg["base"], self.cfg["table"]
        require(all(re.fullmatch("[A-Za-z0-9]+", s) for s in (app, table)))
        path = f"/open-apis/bitable/v1/apps/{app}/tables/{table}/records/search"
        # This POST searches records only. No generic command or endpoint is exposed.
        response = decode(run([*self.command, "api", "POST", path, "--as", "bot", "--params",
                               '{"user_id_type":"open_id","page_size":500}', "--data",
                               '{"automatic_fields":true,"field_names":["slot","payload"]}'], control))
        same(response["code"], 0)
        data = response["data"]
        self.rows = data["items"]
        require(data["has_more"] is False and 0 < len(self.rows) == data["total"] <= 500
                and len({r["record_id"] for r in self.rows}) == len(self.rows))
        self.identity()

    def identity(self):
        who = decode(run([*self.command, "whoami", "--as", "bot"], self.control))
        require(who["appId"] == APP and who["profile"] == PROFILE and who["identity"] == "bot"
                and who["brand"] == "feishu" and who["available"] is True)

    def read(self, slot, pins, person):
        rows = [r for r in self.rows if field(r["fields"]["slot"]) == slot]
        row = max(rows, key=lambda r: r["created_time"])
        modified = row["last_modified_time"]
        require(all(r is row or r["last_modified_time"] < row["created_time"] for r in rows)
                and 0 < row["created_time"] <= modified <= time.time() * 1000
                and row["created_by"]["id"] == row["last_modified_by"]["id"] == self.cfg["people"][person])
        content = field(row["fields"]["payload"]).encode()
        same(pins[slot], dict(id=row["record_id"], modified=modified, sha256=delivery.digest(content)))
        return decode(content)


class ResponseError(ValueError):
    def __init__(self, status):
        self.status = status
        super().__init__("GitHub read failed")


def request(token, path, body=None):
    headers = {"Accept": "application/vnd.github+json", "User-Agent": "SConnect-Evidence-Reader",
               "Cache-Control": "no-cache", "Content-Type": "application/json"}
    if token is not None:
        headers["Authorization"] = "Bearer " + token
    with closing(HTTPSConnection("api.github.com", timeout=6)) as conn:
        conn.request("GET" if body is None else "POST", path, body, headers)
        res = conn.getresponse()
        if res.status != 200:
            raise ResponseError(res.status)
        require("next" not in res.getheader("Link", ""))
        data = res.read(LIMIT + 1)
        require(len(data) <= LIMIT)
        return decode(data)


class GitHub:
    def __init__(self, cfg, control, *, installation_token=None):
        self.cfg, self.control = cfg, control
        self.token = (raw(control / "reader.github").decode("ascii").strip()
                      if installation_token is None else installation_token)
        require(re.fullmatch("[a-zA-Z0-9_]+", self.token))
        self.repo = self.get("")
        require(self.repo["id"] == cfg["repo_id"] and self.repo["full_name"] == REPO)
        self.main = self.branch("main")

    def get(self, suffix):
        return request(self.token, "/repos/" + REPO + suffix)

    def branch(self, ref):
        require(ref == "main" or re.fullmatch("(?:test|feat)/[a-zA-Z0-9._-]+", ref))
        result = self.get("/git/ref/heads/" + ref)
        require(result["ref"] == "refs/heads/" + ref and result["object"]["type"] == "commit"
                and delivery.sha(result["object"]["sha"]))
        return result["object"]["sha"]

    def pull(self, identity):
        n = identity["pr"]
        require(type(n) is int and n > 0)
        pr = self.get(f"/pulls/{n}")
        require(type(pr["number"]) is int and type(pr["user"]["id"]) is int and pr["number"] == n and pr["base"]["ref"] == "main" and pr["head"]["ref"].startswith("feat/")
                and pr["user"]["id"] == self.cfg["developer_id"] and pr["draft"] is False)
        for key in ("head", "base"):
            require(type(pr[key]["repo"]["id"]) is int and pr[key]["repo"]["id"] == self.cfg["repo_id"] and pr[key]["repo"]["full_name"] == REPO
                    and delivery.sha(pr[key]["sha"]) and pr[key]["sha"] == identity[key + "_sha"])
        if pr["merged"] is False:
            require(pr["state"] == "open" and self.main == identity["base_sha"])
        else:
            require(pr["merged"] is True and pr["state"] == "closed"
                    and pr["merged_by"]["id"] == self.cfg["actor_id"]
                    and pr["merged_by"]["login"] == self.cfg["actor"]
                    and delivery.sha(pr["merge_commit_sha"]))
        return pr

    def review(self, pr):
        rows = self.get(f"/pulls/{pr['number']}/reviews?per_page=100")
        owners = {}
        require(len({r["id"] for r in rows}) == len(rows) < 100)
        for r in sorted(rows, key=lambda row: row["id"]):
            require(type(r["id"]) is int and r["id"] > 0 and
                    r["state"] in ("APPROVED", "CHANGES_REQUESTED", "DISMISSED", "PENDING", "COMMENTED"))
            require(type(r["user"]["id"]) is int and r["user"]["id"] > 0)
            if r["state"] != "COMMENTED":
                owners[r["user"]["id"]] = r
        review = owners[self.cfg["architect_id"]]
        require(review["state"] == "APPROVED" and review["commit_id"] == pr["head"]["sha"]
                and review["user"]["id"] != pr["user"]["id"]
                and review["user"]["login"] not in (self.cfg["actor"], pr["user"]["login"])
                and not any(r["state"] in ("CHANGES_REQUESTED", "PENDING") for r in owners.values()))
        query = """query($n:Int!){repository(owner:"xxxxdxc",name:"RuanCe_Zhaoxiaoq"){
          pullRequest(number:$n){headRefOid reviewDecision reviewThreads(first:100){
          pageInfo{hasNextPage} nodes{isResolved}}}}}"""
        result = request(self.token, "/graphql", delivery.encode(
            dict(query=query, variables=dict(n=pr["number"]))))
        item = result["data"]["repository"]["pullRequest"]
        threads = item["reviewThreads"]
        require(not result.get("errors") and item["headRefOid"] == review["commit_id"]
                and (pr["merged"] or item["reviewDecision"] == "APPROVED")
                and threads["pageInfo"]["hasNextPage"] is False
                and all(t["isResolved"] is True for t in threads["nodes"]))
        return review

    def classic(self, p):
        r, checks = p["required_pull_request_reviews"], p["required_status_checks"]
        grants = p["restrictions"]
        require(self.repo["allow_merge_commit"] is True and self.repo["allow_auto_merge"] is False
                and grants["users"] == grants["teams"] == [] and len(grants["apps"]) == 1
                and type(grants["apps"][0]["id"]) is int and grants["apps"][0]["id"] == self.cfg["writer_app_id"]
                and all(r["bypass_pull_request_allowances"][k] == [] for k in ("users", "teams", "apps"))
                and r["dismiss_stale_reviews"] is True and r["require_last_push_approval"] is True
                and type(r["required_approving_review_count"]) is int and r["required_approving_review_count"] >= 1 and checks["strict"] is True
                and p["required_conversation_resolution"]["enabled"] is True
                and p["enforce_admins"]["enabled"] is True and p["allow_force_pushes"]["enabled"] is False
                and p["allow_deletions"]["enabled"] is False)
        registered = self.cfg["checks"]
        require(registered and len(checks["checks"]) == len(registered)
                and sorted(checks["contexts"]) == sorted(registered))
        same({c["context"]: c["app_id"] for c in checks["checks"]},
             {n: rule["app_id"] for n, rule in registered.items()})

    def protection(self, candidate, pr, originals, review_id):
        """Read the complete policy and candidate twice, including the independent writer ACL."""
        import protection
        registered = {n: rule["app_id"] for n, rule in self.cfg["checks"].items()}

        def snapshot():
            facts, classic = protection.inspect(self.get, registered, self.cfg)
            reasons = facts["reasons"]
            if self.cfg.get("guard") is not None:
                # The packaged pin is an upper bound. Removing or revoking the live
                # approval takes effect without waiting for a binary rebuild.
                same(decode(raw(self.control / "main-guard.json")), self.cfg["guard"])
                require(self.get("")["delete_branch_on_merge"] is False)
            if classic is not None:
                try:
                    self.classic(classic)
                except (KeyError, TypeError, ValueError, AttributeError):
                    reasons.append("classic_requirements_failed")
            if self.repo["allow_merge_commit"] is not True or self.repo["allow_auto_merge"] is not False:
                reasons.append("repository_merge_policy")
            approval, ci = None, None
            try:
                same(self.branch("main"), self.main)
                same(self.pull(candidate), pr)
            except (KeyError, TypeError, ValueError):
                reasons.append("main_or_pr_changed")
            try:
                approval = self.review(pr)
                same(approval["id"], review_id)
                facts["review_verified"] = True
            except (KeyError, TypeError, ValueError):
                reasons.append("architect_approval_unverified")
            try:
                ci = self.ci(candidate, originals)
                facts["checks_verified"] = True
            except (KeyError, TypeError, ValueError):
                reasons.append("latest_checks_unverified")
            return facts, approval, ci

        first = snapshot()
        facts, approval, ci = second = snapshot()
        if first != second:
            facts["reasons"].append("protection_or_candidate_changed")
        if facts["reasons"]:
            raise protection.Denied(facts)
        return approval, ci

    def ci(self, identity, originals):
        # GitHub association SHA and the runner's actual checkout may differ.
        expected, runs = [], []
        queried = {}
        for name in sorted(self.cfg["checks"]):
            rule = self.cfg["checks"][name]
            key, binding = rule["checkout"], rule["association"]
            require({key, binding} <= {"head_sha", "tested_sha"})
            sha = identity[binding]
            require(delivery.sha(sha))
            if sha not in queried:
                page = self.get(f"/commits/{sha}/check-runs?filter=latest&per_page=100")
                require(0 < len(page["check_runs"]) == page["total_count"] < 100)
                queried[sha] = page["check_runs"]
            check, = [r for r in queried[sha] if r["name"] == name]
            require(type(check["id"]) is int and check["id"] > 0 and check["head_sha"] == sha
                    and type(check["app"]["id"]) is int and check["app"]["id"] == rule["app_id"]
                    and check["status"] == "completed" and check["conclusion"] == "success")
            row = originals[name]
            same(row, dict(github_check_id=check["id"], github_check_sha=sha, checkout_sha=identity[key],
                           workflow=rule["workflow"], rules_version=rule["rules_version"],
                           evidence_ref=row["evidence_ref"]))
            require(delivery.text(row["evidence_ref"]))
            expected.append(dict(name=name, checkout=key, rules_version=rule["rules_version"]))
            runs.append(dict(row, name=name, result="success"))
        require(expected and set(originals) == set(self.cfg["checks"]))
        return expected, runs
