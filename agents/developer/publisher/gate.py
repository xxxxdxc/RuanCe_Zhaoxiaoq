"""Offline worker in a fresh repository. Only installed checkers are imported."""
from argparse import Namespace
import os
from pathlib import Path
import re
import subprocess
import sys
import time

HERE = Path(__file__).resolve().parent
sys.path[:0] = [str(HERE), str(HERE.parents[2] / "script/check")]
import architecture
import freeze
import tdd_source as tdd
from contract import REPO, decode, digest, need


def pin_tools(tools):
    execute = subprocess.run

    def pinned(argv, **opts):
        program, *args = argv
        need(program in ("git", "pwsh") and not opts.get("shell"))
        opts.setdefault("timeout", 120)
        return execute([tools[program], *args], **opts)

    subprocess.run = pinned


def git(*args, data=None):
    return subprocess.run(["git", *args], input=data, check=True, capture_output=True, timeout=120).stdout


def init(pack):
    git("init", "-q", "--template=", "-b", "main")
    git("config", "core.autocrlf", "false")
    git("config", "core.protectNTFS", "true")
    git("config", "core.longpaths", "true")
    git("config", "remote.origin.url", "https://github.com/" + REPO + ".git")
    git("index-pack", "--strict", "--stdin", data=pack)


def history(base, head, kind):
    """Check each new commit, including edits reverted before the tip."""
    seen = set()
    commits = tdd.git("rev-list", "--reverse", "--parents", base + ".." + head).splitlines()
    need(0 < len(commits) <= 100)
    for row in commits:
        node, *parents = row.split()
        need(parents == [base], "nonlinear")
        paths = tdd.changed(base, node)
        need(paths)
        for path in paths:
            low = path.casefold()
            need(all(p and not p.startswith(".") and not p.endswith((" ", ".")) for p in path.split("/"))
                 and "\\" not in path and ":" not in path and "~" not in path)
            if kind == "qa":
                need(tdd.test_path(path) and low != "script/test/run.sh")
            else:
                need((low.startswith("deliverable/") or re.fullmatch("script/test/[^/]+[.]test[.]mjs", low)
                      or low.startswith("script/simulation/") or low == "templates/sprint/implementation.md")
                     and not low.endswith(("/agents.md", "/conftest.py", "/pytest.ini", "/surefire.xml")))
        seen |= paths
        base = node
    need(base == head)
    return seen


def regular(sha):
    entries = tdd.git("ls-tree", "-r", "-z", sha).split("\0")
    keys = set()
    for e in filter(None, entries):
        meta, path = e.split("\t", 1)
        need(meta.split()[0] in ("100644", "100755") and path.casefold() not in keys)
        keys.add(path.casefold())


def run_record(root, name, role, sha):
    record = decode((root / (name + ".json")).read_bytes())
    log = (root / (name + ".log")).read_bytes()
    need(record["sha"] == sha and record["role"] == role and record["run_id"].strip()
         and type(record["exit_code"]) is int and record["exit_code"] == 0
         and 0 < record["started"] <= record["finished"] <= time.time()
         and log.strip() and record["log_digest"] == digest(log))
    return record


def verify(root, job):
    branch, base, test, tip = job["source"]
    action, head = job["action"], job["head_sha"]
    init((root / "objects.pack").read_bytes())
    refs = {"main": base, branch: tip}
    if job["original_tip"]:
        refs[branch.rsplit("-r", 1)[0]] = job["original_tip"]
    original = freeze.git_bytes

    def transport(*args):
        # Online caller has checked these exact refs. Only the pending QA ref is prospective.
        if args[:3] == ("ls-remote", "--refs", "origin"):
            return "".join(f"{refs[r.removeprefix('refs/heads/')]}\t{r}\n" for r in args[3:]).encode()
        return original(*args)

    freeze.git_bytes = transport
    need(tdd.git("show", "-s", "--format=%P", tip) == test)
    tests = history(base, test, "qa")
    evidence = tdd.changed(test, tip)
    sprint = branch[5:7].upper()
    need(all(p.startswith("sprints/" + sprint + "/") for p in evidence))
    if action == "freeze":
        need(tests | evidence == set(job["allow"]))
    regular(test)
    regular(tip)
    feature = "feat/verify-test" if action == "freeze" else job["branch"]
    git("switch", "-q", "-c", feature, test)
    args = Namespace(stage="start", base=base, source=job["source"], replay=root / "replay.xml",
                     head=head, head_ref=feature, base_ref="main")
    path = root / "freeze.json"
    tdd.check(args, path)
    raw, manifest = freeze.load_manifest(str(path))
    need(tests <= {item["path"] for item in manifest["files"]})
    red, = [p for p in evidence if p.endswith("/red.xml")]
    need(freeze.frozen_blob(tip, red) == (root / "red.xml").read_bytes())
    card = decode(freeze.frozen_blob(tip, red[:-3] + "json"))
    need(card["requirement"] == job["requirement"])
    discovery = run_record(root, "discovery", "qa", test)
    need(sorted(discovery["ids"]) == sorted(manifest["test_ids"])
         and discovery["manifest_digest"] == digest(raw))
    if job["original_tip"]:
        need((root / "revision-defect.log").read_bytes().strip())
    if action == "develop":
        changed = history(test, head, "developer")
        need(changed == set(job["allow"]) and any(map(tdd.product, changed)))
        old = job["old_sha"]
        if old:
            need(old in tdd.git("rev-list", head, "^" + test).splitlines())
        regular(head)
        git("switch", "--detach", "-q", head)
        args.stage = "pr"
        args.results = str(root / "results.json")
        args.run_record = str(root / "green.json")
        args.run_log = str(root / "green.log")
        need(tdd.pr_source(args, head) == job["source"])
        tdd.check(args, path)
        green = run_record(root, "green", "developer", head)
        refactor = run_record(root, "refactor", "developer", head)
        results = decode((root / "results.json").read_bytes())
        need(green["run_id"] != refactor["run_id"] and green["finished"] <= refactor["started"]
             and not results["skipped"] and sorted(results["executed"]) == sorted(green["discovered"]))
        need(architecture.main(["--root", str(Path.cwd()), "--base", base]) == 0)
    if action != "start":
        # Never forward the supplied pack. Export only reachable objects for one approved update.
        exclude = job["old_sha"] or (base if action == "freeze" else test)
        payload = git("pack-objects", "--stdout", "--revs", "--no-reuse-delta",
                      data=f"{head}\n^{exclude}\n".encode())
        (root / "send.pack").write_bytes(payload)


if __name__ == "__main__":
    try:
        folder = Path.cwd()
        pin_tools(decode((folder / "tools.json").read_bytes()))
        os.mkdir("repo")
        os.chdir("repo")
        verify(folder, decode((folder / "job.json").read_bytes()))
    except Exception:
        sys.exit(1)
