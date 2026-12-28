"""Verify original files on the SM-controlled volume against independent inventory pins."""
from argparse import Namespace
from contextlib import redirect_stdout
from io import BytesIO, TextIOWrapper
import os
from pathlib import Path
import re
import tempfile
import time

import delivery
import freeze
import tdd_source
import acceptance
from reader_sources import checkout, decode, file_digest, git, raw, require, same, checked


class Originals:
    def __init__(self, control, context):
        self.root = control / "reader-state" / context["sprint"]
        self.inventory = raw(self.root / "index.json")
        self.index = decode(self.inventory)
        for key in ("sprint", "board", "rules_sha", "baseline_sha"):
            same(self.index[key], context[key])
        self.current()

    def current(self):
        require(self.index["issued"] <= time.time() < self.index["expires"] <= self.index["issued"] + 300
                and raw(self.root / "index.json") == self.inventory
                and not os.path.lexists(self.root / "withdrawn"))

    def path(self, name):
        require(all(re.fullmatch("[a-zA-Z0-9_-][a-zA-Z0-9_.-]*", part) for part in name.split("/")))
        path = checked(self.root / name)
        require(path.stat().st_size and file_digest(path) == self.index["files"][name])
        return path

    def read(self, name):
        data = raw(self.path(name))
        same(delivery.digest(data), self.index["files"][name])
        return decode(data)

    def evidence(self, stage, obj):
        # Scope and receipts come from an independent registry, never from the card.
        record = self.read(stage + ".json")
        same(record["binding"], delivery.digest(delivery.encode(obj)))
        return record

    def log(self, name, role, sha):
        run = self.read(name + ".json")
        path = self.path(name + ".log")
        require(run["role"] == role and run["sha"] == sha and delivery.sha(sha)
                and run["log_digest"] == file_digest(path) and delivery.text(run["run_id"])
                and 0 < run["started"] <= run["finished"] <= time.time())
        same(run["exit_code"], 0)
        return run

    def test_source(self, cfg, ctx, github, pull, handoff=None):
        # The same code runs against separate, preserved test and PR checkouts.
        source = self.read("source.json")
        branch, baseline, test, tip = source["source"]
        require(delivery.sha(tip) and delivery.sha(test) and test == ctx["red"]["test_sha"]
                and baseline == ctx["baseline_sha"] and source["revision"] == ctx["red"]["revision"]
                and re.fullmatch(f"test/{ctx['sprint'].lower()}-[a-z0-9][a-z0-9-]*", branch))
        frozen = self.read("freeze.json")
        discovery = self.log("discovery", "qa", test)
        same(sorted(discovery["ids"]), sorted(frozen["test_ids"]))
        require(discovery["manifest_digest"] == file_digest(self.path("freeze.json")))
        if "revision_of" in frozen:
            require(re.search("-r[0-9]+$", branch) and branch.endswith("-" + source["revision"]))
            self.path("revision-defect.log")
        start = pull is None
        head = test if start else ctx["pr"]["head_sha"]
        root = checkout(cfg["test" if start else "head"], head)
        replay = self.path("replay.xml")
        base = ctx["plan"]["base_sha"]
        args = Namespace(stage="start" if start else "pr", base=base, source=source["source"],
                         replay=replay, head=head, base_ref="main", head_ref=None if start else pull["head"]["ref"])
        if not start:
            args.results = str(self.path("results.json"))
            args.run_record = str(self.path("green.json"))
            args.run_log = str(self.path("green.log"))
            green = self.log("green", "developer", head)
            results = self.read("results.json")
            require(green["tested_sha"] == head and green["test_sha"] == test and results["skipped"] == []
                    and sorted(results["executed"]) == sorted(green["discovered"])
                    and set(green["discovered"]) >= set(frozen["test_ids"]))
            refactor = self.log("refactor", "developer", head)
            lint = self.log("architecture-lint", "developer", head)
            require(len({green["run_id"], refactor["run_id"], lint["run_id"]}) == 3
                    and green["finished"] <= refactor["started"] <= refactor["finished"] <= lint["started"])
        previous, original = Path.cwd(), freeze.git_bytes

        def git_bytes(*args):
            # Only replace ls-remote transport. Do not execute helpers from a Git remote.
            if args[:3] != ("ls-remote", "--refs", "origin"):
                return original(*args)
            rows = []
            for ref in args[3:]:
                require(ref.startswith("refs/heads/"))
                value = github.branch(ref[11:]) if ref != "refs/heads/main" else github.main
                if ref == "refs/heads/main" and self.index["merged"]:
                    # Old PRs use their independently verified original base.
                    value = base
                rows.append(f"{value}\t{ref}\n")
            return "".join(rows).encode()

        try:
            os.chdir(root)
            freeze.git_bytes = git_bytes
            with tempfile.TemporaryDirectory() as d, redirect_stdout(TextIOWrapper(BytesIO(), encoding="utf-8")) as output:
                manifest = Path(d) / "freeze.json"
                tdd_source.check(args, manifest)
                output.flush()
                require(("OK " + args.stage + ":").encode() in output.buffer.getvalue()
                        and raw(manifest) == raw(self.path("freeze.json")))
            if start:
                red_path, = [p for p in tdd_source.changed(test, tip) if p.endswith("/red.json")]
                require(red_path.startswith("sprints/" + ctx["sprint"] + "/runs/"))
                same(handoff["red"], decode(freeze.frozen_blob(tip, red_path)))
                same(handoff["freeze"], self.read("freeze.json"))
                require(handoff["failure_kind"] == "functional" and handoff["reproduced_test_sha"] == test
                        and handoff["reproduction_ref"] == source["reproduction_ref"])
            else:
                same(tdd_source.pr_source(args, head), source["source"])
        finally:
            freeze.git_bytes = original
            os.chdir(previous)

    def candidate(self, cfg, ctx, receipt=None):
        review = ctx["review"]
        sha = review["tested_sha"]
        tree = checkout(cfg["tested"], sha)
        require(git(tree, "rev-parse", "HEAD^{tree}") == review["tested_tree"])
        plan = self.read("build-plan.json")
        for key in ("sprint", "head_sha", "base_sha", "tested_sha"):
            same(plan[key], ctx["sprint"] if key == "sprint" else review[key])
        plan_path = self.path("build-plan.json")
        require(file_digest(plan_path) == review["plan_sha256"])
        task = self.read("build-task.json")
        require(task["task_id"] == plan["task_id"] and all(
            any(dep.items() <= row.items() for row in task["dependencies"])
            for dep in (ctx["red"], ctx["development"])))
        if receipt:
            same(receipt["build_task"], task)
            require(review["plan_sha256"] in receipt["envelope"]["artifacts"]
                    and receipt["current_head"] == review["head_sha"]
                    and receipt["current_base"] == review["base_sha"])
        result = dict(checkout=str(tree), build_plan=str(plan_path))
        if "candidate" not in ctx:
            return result
        same(ctx["build_task"], task)
        c = ctx["candidate"]
        same(c, dict(ctx["pr"], sprint=ctx["sprint"], tested_sha=sha, build_id=c["build_id"],
                     artifact_hash=c["artifact_hash"]))
        require(re.fullmatch(f"{ctx['sprint']}-B[1-9][0-9]*-{sha[:7]}", c["build_id"]))
        prefix = f"builds/{c['build_id']}/"
        same(self.read(prefix + "candidate.json"), c)
        lines = raw(self.path(prefix + "manifest.md")).decode("utf-8-sig").splitlines()
        for key, value in dict(candidate_sha256=file_digest(self.path(prefix + "candidate.json")),
                               plan_sha256=review["plan_sha256"], tested_tree=review["tested_tree"]).items():
            same([line for line in lines if line.startswith(key + ":")], [key + ": " + value])
        package = self.path(prefix + "artifact")
        require(file_digest(package) == c["artifact_hash"])
        return dict(result, artifact=str(package), build_dir=str(package.parent))

    def report(self, root, ctx, data, archived):
        root = Path(root)
        same(data["candidate"], ctx["candidate"])
        require(data["test_sha"] == ctx["red"]["test_sha"] and not os.path.lexists(root / "withdrawn"))
        for name in ("plan.json", "freeze.json", "results.json", "run.json", "events.jsonl",
                     "smoke.json", "controller.json"):
            self.path((root / name).relative_to(self.root).as_posix())
        require(raw(root / "freeze.json") == raw(self.path("freeze.json")))
        pin = self.index["approved_qa_plan"]
        require(pin == file_digest(root / "plan.json"))
        if not archived:
            require(os.environ["SC_ACCEPTANCE_PLAN_SHA256"] == pin
                    and Path(os.environ["SC_ACCEPTANCE_DIR"]) == root)
            return acceptance.verify(root, data, pin)
        # Closed deployments are not probed again. Re-read all original run bytes.
        plan = decode(raw(root / "plan.json"))
        candidate = acceptance.load_build(root, plan, data)
        binding = dict(plan_digest=pin, run_id=plan["run_id"], test_sha=plan["test_sha"])
        run = acceptance.verify_qa(root, data, candidate, plan, binding)
        smoke, controller = [decode(raw(root / k)) for k in ("smoke.json", "controller.json")]
        acceptance.verify_smoke(plan, smoke, controller, binding)
        archived_run = self.read("report-recheck.json")
        probe = dict(binding, executed=len(plan["test_ids"]),
                     expires=min(plan["end"], min(smoke["at"], controller["observed"]) + 300))
        same(archived_run["probe"], probe)
        require(plan["server"] == "liao-chenhao-lab"
                and plan["start"] <= run["started"] <= run["finished"] <= min(smoke["at"], controller["observed"])
                and max(smoke["at"], controller["observed"]) <= archived_run["at"] < probe["expires"]
                and archived_run["report_sha256"] == delivery.digest(delivery.encode(data))
                and archived_run["merge_sha"] == archived)
        return probe
