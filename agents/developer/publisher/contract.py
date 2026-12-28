"""Local contract. Nothing supplied over IPC is a path, credential or Git command."""
import hashlib
import json
import re

REPO = "xxxxdxc/RuanCe_Zhaoxiaoq"
PIPE = r"\\.\pipe\SConnect-Development-v1"
SERVICE = "SConnectDevelopment"
ID = re.compile(r"[a-z][a-z0-9-]{2,62}")
SHA = re.compile("[0-9a-f]{40}")
DIGEST = re.compile("sha256:[0-9a-f]{64}")


class Blocked(Exception):
    pass


def need(ok, reason="invalid"):
    if not ok:
        raise Blocked(reason)


def encode(value):
    return json.dumps(value, sort_keys=True, separators=(",", ":"), allow_nan=False).encode()


def decode(raw):
    def unique(items):
        result = dict(items)
        need(len(result) == len(items))
        return result
    return json.loads(raw.decode("utf-8"), object_pairs_hook=unique)


def digest(data):
    return "sha256:" + hashlib.sha256(data).hexdigest()


def number(n):
    return type(n) is int and n > 0


def check_id(value):
    need(ID.fullmatch(value) and not re.fullmatch(r"con|prn|aux|nul|com[1-9]|lpt[1-9]", value))


def config(c):
    need(c["enabled"] is True and c["repo"] == REPO, "disabled")
    ids = c["sids"]
    need(set(ids) == {"service", "qa", "developer", "dispatcher", "leader", "observer"}
         and len(set(ids.values())) == len(ids)
         and all(re.fullmatch("S-1-5-[0-9-]+", s) for s in ids.values()), "principals")
    gh = c["github"]
    need(all(number(gh[k]) for k in ("repo_id", "app_id", "installation_id", "developer_id"))
         and re.fullmatch("[a-z0-9-]+", gh["slug"]))
    r = c["reader"]
    need(gh["repo_id"] == r["repo_id"] and gh["developer_id"] == r["developer_id"]
         and len({r["actor_id"], r["architect_id"], gh["developer_id"]}) == 3
         and gh["app_id"] != r["writer_app_id"] and gh["installation_id"] != r["installation_id"]
         and r["actor"] != gh["slug"] + "[bot]" and r["checks"], "reader_identity")
    for name, rule in r["checks"].items():
        need(name.strip() and number(rule["app_id"]) and rule["association"] in ("tested_sha", "head_sha"))


def order(job, key, caller, c):
    check_id(key)
    role = job["role"]
    need(role in ("qa", "developer") and caller == c["sids"][role] == job["sid"], "wrong_caller")
    need(set(job) == set("id task role sid repo base_ref base_sha source original_tip branch head_sha "
                         "old_sha allow pr files requirement action".split()))
    need(job["id"] == key and ID.fullmatch(job["task"]) and job["requirement"].strip()
         and job["repo"] == REPO and job["base_ref"] == "main")
    branch, baseline, test, tip = job["source"]
    sprint = re.fullmatch(r"test/(s[1-4])-[a-z0-9]+(?:-[a-z0-9]+)*", branch)
    need(sprint and baseline == job["base_sha"]
         and all(SHA.fullmatch(x) and x != "0"*40 for x in (baseline, test, tip, job["head_sha"]))
         and len({baseline, test, tip}) == 3, "source")
    suffix = re.search("-r([0-9]+)$", branch)
    if suffix:
        need(re.fullmatch("[2-9]|[1-9][0-9]+", suffix[1]) and SHA.fullmatch(job["original_tip"]))
    else:
        need(job["original_tip"] is None)
    allow = job["allow"]
    need(isinstance(allow, list) and len(allow) == len(set(allow)))
    files = {"objects.pack", "replay.xml", "red.xml", "discovery.json", "discovery.log"}
    pr, old = job["pr"], job["old_sha"]
    if role == "qa":
        need(job["action"] == "freeze" and job["branch"] == branch and job["head_sha"] == tip
             and old is pr is None and allow, "immutable")
    else:
        need(re.fullmatch("feat/" + sprint[1] + "-[a-z0-9]+(?:-[a-z0-9]+)+", job["branch"]), "branch")
        if job["action"] == "start":
            need(job["head_sha"] == test and old is pr is None and not allow)
        else:
            need(job["action"] == "develop" and allow and job["head_sha"] not in (baseline, test, tip))
            files.update(("green.json", "green.log", "results.json", "refactor.json", "refactor.log"))
            need(set(pr) == {"number", "title", "body", "previous"}
                 and all(isinstance(pr[k], str) and pr[k].strip() for k in ("title", "body")))
            if old is None:
                need(pr["number"] is pr["previous"] is None)
            else:
                need(SHA.fullmatch(old) and old != job["head_sha"] and number(pr["number"])
                     and DIGEST.fullmatch(pr["previous"]), "update")
    if suffix:
        files.add("revision-defect.log")
    need(set(job["files"]) == files and all(DIGEST.fullmatch(x) for x in job["files"].values()))
