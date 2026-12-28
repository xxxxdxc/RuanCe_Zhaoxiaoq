"""One no-argument, one-request reader. All decisions fail closed."""
import hashlib
import json
import os
from pathlib import Path
import re
import sys
import threading
import time

import delivery
import profile_gate
import protection
import tdd_source
from reader_sources import (Feishu, GitHub, board, checked, checkout, decode, file_digest, git, instant,
                       raw, require, same, tool_digest)

# The two packaged upstream modules insert their source-layout directories.
_initial = sys.path[:]
import resume
sys.path[:] = _initial
from originals import Originals
sys.path[:] = _initial

ROUNDS = ["S1", "S2", "S3", "S4"]
STEPS = {s: (role, route) for s, role, route, _ in delivery.STEPS}
CHECKS = {
    "start": "rounds start d1 profile permissions", "create": "worktree live-inputs",
    **{s: "handoff dispatch-scope " + extra for s, _, _, extra in delivery.STEPS},
    "report": "independent-qa freeze acceptance-host",
    "archive": "protected-merge original-report-recheck", "acceptance": "latest-human-original",
    "merge": "merge-authorization protection required-ci version-lock", "merged": "protected-merge",
    "main": "main-build smoke regression", "retrospective": "sm-report improvement",
    "next": "start d1-pass verified-main",
}
EXTRA = {"start": "rounds approval d1 roles", "create": "role workspace checkout_sha title",
         "archive": "merge_sha"}


def parse(data):
    q = decode(data)
    stage = q["stage"]
    same(q["checks"], CHECKS[stage].split())
    require(set(q) == {"nonce", "stage", "checks", "context", *EXTRA.get(stage, "").split()}
            and q["context"]["sprint"] in ROUNDS and re.fullmatch("[a-f0-9]{32}", q.pop("nonce")))
    return q


def configure(path, pin):
    data = raw(path)
    require(hashlib.sha256(data).hexdigest() == pin)
    cfg = decode(data)
    control = checked(cfg["control"], True)
    rules = checked(cfg["rules"], True)
    tools = cfg["tools"]
    require(set(tools) == {"git", "pwsh", "python", "lark"} and delivery.text(cfg["reviewer_ref"])
            and len({cfg["github"][k] for k in ("developer_id", "architect_id", "actor_id")}) == 3
            and len({cfg["reviewer_ref"], cfg["qa_ref"], cfg["github"]["actor"]}) == 3)
    for name, tool in tools.items():
        require(tool_digest(tool["path"]) == tool["sha256"] and Path(tool["path"]).suffix.lower() == ".exe")
    require(Path(tools["python"]["path"]) == Path(sys.executable).resolve()
            and Path(tools["git"]["path"]).name.lower() == "git.exe"
            and Path(tools["pwsh"]["path"]).name.lower() == "pwsh.exe")
    # No inherited Git overrides, credential helpers, proxy or Lark profile selection.
    keep = {"SYSTEMROOT", "WINDIR", "USERPROFILE", "LOCALAPPDATA", "APPDATA", "TEMP", "TMP",
            "SC_ACCEPTANCE_DIR", "SC_ACCEPTANCE_PLAN_SHA256"}
    for name in list(os.environ):
        if name.upper() not in keep:
            del os.environ[name]
    os.environ.update(PATH=os.pathsep.join([str(Path(tools[n]["path"]).parent)
                                           for n in ("git", "pwsh", "python")] +
                                          [str(Path(os.environ["SYSTEMROOT"]) / "System32")]),
                      GIT_NO_REPLACE_OBJECTS="1", GIT_CONFIG_NOSYSTEM="1", GIT_CONFIG_GLOBAL=os.devnull,
                      GIT_CONFIG_COUNT="2", GIT_CONFIG_KEY_0="core.fsmonitor", GIT_CONFIG_VALUE_0="false",
                      GIT_CONFIG_KEY_1="core.hooksPath", GIT_CONFIG_VALUE_1=os.devnull,
                      GIT_ALLOW_PROTOCOL="", GIT_TERMINAL_PROMPT="0", GIT_OPTIONAL_LOCKS="0")
    os.chdir(control)
    # The packaged checks normally invoke "git" and "pwsh" by name. Resolve
    # these before CreateProcess can look in the working directory.
    import subprocess
    execute = subprocess.run

    def pinned(command, *args, **kwargs):
        exe, *rest = command
        if exe in ("git", "pwsh"):
            exe = tools[exe]["path"]
        require(exe in (t["path"] for t in tools.values()) and not kwargs.get("shell"))
        return execute([exe, *rest], *args, **kwargs)

    subprocess.run = pinned
    tdd_source.ROOT = rules
    return cfg, control, rules


class Reader:
    def __init__(self, q, cfg, control, rules):
        self.q, self.cfg, self.control = q, cfg, control
        self.ctx, self.stage = ctx, stage = q["context"], q["stage"]
        self.sprint = sprint = ctx["sprint"]
        self.policy, self.back = p, back = profile_gate.preflight(rules, control)
        self.rules = rules
        require(p["rules"]["rules_sha"] == ctx["rules_sha"] == cfg["rules_sha"]
                and p["board"] == ctx["board"] == cfg["board"] and delivery.sha(ctx["baseline_sha"])
                and p["delivery"]["mode"] == "auto" and p["delivery"]["rounds"] == ROUNDS
                and p["delivery"]["reviewer_ref"] == cfg["reviewer_ref"]
                and Path(p["delivery"]["reader"]) == Path(sys.argv[0])
                and p["delivery"]["reader_sha256"] == file_digest(sys.argv[0]))
        same(ctx["goal"], {"id": "GOAL-001", "revision": 2})
        same(ctx["goal"], p["goal"])
        if sprint == "S1":
            same(ctx["baseline_sha"], p["baseline_sha"])
        self.files = f = Originals(control, ctx)
        kind = stage
        if stage == "create":
            require(ctx["stage"] in {*STEPS, *resume.STAGES})
            kind += "-" + ctx["stage"]
        self.record = f.evidence(kind, q)
        self.kind = kind
        self.cards = board(cfg, p)
        self.lark = Feishu(cfg, control)
        self.pins = f.index["records"]
        self.approval = self.authority()
        self.deadlines = []
        self.gh = GitHub(cfg["github"], control)
        self.trees = cfg["trees"][sprint]
        self.pr = None
        self.archived = None
        if "pr" in ctx or f.index["merged"]:
            self.identity = ctx.get("pr") or f.read("merge-receipt.json")["candidate"]
            self.pr = self.gh.pull(self.identity)
            same(self.pr["merged"], f.index["merged"])
            if self.pr["merged"]:
                self.archived = self.archive()
        else:
            require(self.gh.main == f.index["base_sha"])
        if "plan" in ctx:
            same(ctx["plan"], f.read("plan.json"))
            require(ctx["plan"]["base_sha"] == f.index["base_sha"]
                    and (sprint == "S1" or ctx["baseline_sha"] == f.index["base_sha"]))
        if "parent" in ctx:
            self.parent(ctx["parent"])

    def authority(self):
        q, p, back = self.q, self.policy, self.back
        start = self.lark.read(self.sprint + "/start", self.pins, "leader")
        rules = p["rules"]
        same(start, dict(by=rules["leader"], source=rules["approval_source"], ref=start["ref"],
                         decision="approved", scope="formal-sprint-start", sprint=self.sprint, board=p["board"],
                         baseline_sha=self.ctx["baseline_sha"], rules_version=rules["rules_version"],
                         rules_sha=rules["rules_sha"]))
        require(delivery.text(start["ref"]) and self.ctx.get("start_ref", start["ref"]) == start["ref"])
        self.d1 = d1 = self.lark.read(self.sprint + "/d1", self.pins, "leader")
        require(delivery.text(d1["ref"]) and d1["ref"] != start["ref"]
                and d1["rules_sha"] == rules["rules_sha"] and d1["rules_version"] == rules["rules_version"])
        if d1["decision"] == "waived":
            require(self.sprint == "S1" and d1["scope"] == "s1-start-d1-prerequisite"
                    and d1["by"] == rules["leader"] and d1["source"] == rules["approval_source"]
                    and d1["sprint"] == "S1" and d1["baseline_sha"] == p["baseline_sha"])
        else:
            require(d1["decision"] == "passed" and d1["scope"] == "d1-rehearsal"
                    and d1["source"] == rules["d1_evidence_source"])
            self.files.path("d1.log")
        if self.sprint == "S1":
            same(start, back["start_approval"])
            same(d1, back["d1"])
        if self.stage == "start":
            require(self.sprint == "S1")
            same(q["roles"], p["roles"])
            same(q["approval"], start)
            same(q["d1"], d1)
            same(q["rounds"], ROUNDS)
            same(self.lark.read("rounds", self.pins, "leader"),
                 dict(rounds=ROUNDS, start_ref=start["ref"], rules_sha=rules["rules_sha"], board=p["board"]))
            same(self.lark.read("profiles", self.pins, "leader"),
                 decode(raw(self.control / "profile-approval.json")))
        return start

    def parent(self, parent):
        key = parent["card_id"]
        detail = self.cards[key]
        task = detail["task"]
        require(task["status"] == "done" and task["assignee"] == parent["role"])
        extra = ("stage", "output") if "stage" in parent else ()
        original = self.files.read(f"runs/{key}.json")
        same(original["task"], task)
        same(original["parents"], detail["parents"])
        require(original["log_digest"] == file_digest(self.files.path(f"runs/{key}.log")))
        same(original["completion"], parent)
        checked(self.control / "evidence" / f"{key}.json")
        actual = resume.completion(detail, parent["role"], self.control / "evidence", self.ctx["board"], extra)
        same(parent, dict(actual, card_id=key))
        require(parent["decision"] == "passed" and delivery.text(parent["evidence_ref"]))

    def create(self):
        q, ctx = self.q, self.ctx
        stage, role = ctx["stage"], q["role"]
        require(not self.files.index["merged"] and all(
            row["task"]["status"] == "done" and row["task"]["title"] != q["title"]
            for row in self.cards.values()))
        for parent in self.record["completed"]:
            self.parent(parent)
        same(sorted(p["card_id"] for p in self.record["completed"]), sorted(self.cards))
        require(q["workspace"] == self.policy["roles"][role]["workspace"])
        root = checkout(q["workspace"], q["checkout_sha"])
        require(git(root, "rev-parse", "refs/remotes/origin/main") == self.gh.main)
        lease = self.files.read("lease.json")
        self.deadlines.append(lease["end"])
        require(lease["role"] == role and lease["workspace"] == str(root) and lease["title"] == q["title"]
                and lease["checkout_sha"] == q["checkout_sha"] and lease["conflicts"] == []
                and lease["start"] <= time.time() < lease["end"] and lease["exclusive"] is True)
        if stage in resume.STAGES:
            inputs = {k: ctx[k] for k in ("board", "sprint", "rules_sha", "rules_version", "baseline_sha", "goal")}
            key = hashlib.sha256(json.dumps(dict(inputs, role=role), sort_keys=True).encode()).hexdigest()
            require(q["title"] == f"SConnect S1 {role} [sconnect-s1-{role}-{key}]"
                    and ctx["rules_version"] == self.policy["rules"]["rules_version"])
            require(stage == role and self.sprint == "S1" and q["checkout_sha"] == ctx["baseline_sha"])
            expected = resume.STAGES.index(stage)
            require(len(self.cards) == expected)
            for name in ("devops", "qa"):
                if ctx[name]:
                    self.parent(dict(ctx[name], card_id=next(k for k, v in self.cards.items()
                                                             if v["task"]["assignee"] == name)))
            require(not expected or ctx["parent_card"] in self.cards)
        else:
            require(role == STEPS[stage][0] and q["title"] == f"SConnect {self.sprint} {stage} "
                    f"[sconnect-{self.sprint.lower()}-{stage}-{delivery.digest(delivery.encode(ctx))[7:]}]")
            receipt = self.handoff(stage, self.files.read(stage + ".json"))
            same(ctx["scope"], receipt["scope"])
            require(ctx["handoff_ref"] == receipt["handoff"]["envelope"]["handoff_id"]
                    and ctx["input_ref"] == receipt["handoff"]["envelope"]["input_ref"])
        return {}

    def handoff(self, stage, record):
        ctx, f = self.ctx, self.files
        role, route = STEPS.get(stage, ("scrum-master", "report"))
        data = f.read("handoffs/" + stage + ".json")
        env = data["envelope"]
        same(env["receipt"], f.read("receipts/" + stage + ".json"))
        require(env["stage"] == route and env["receiver"] == role
                and env["receipt"]["by"] == role and env["receipt"]["conclusion"] == "accepted"
                and instant(env["delivered_at"]) <= instant(env["receipt"]["first_action_at"])
                and env["input_ref"] == data["expected_input_ref"] and data["evidence_verified"] is True)
        plan = f.read("plan.json")
        require(plan["pbi"] == env["requirement"] and plan["base_sha"] == f.index["base_sha"])
        out = dict(handoff=data)
        if stage != "report":
            scope = record["scope"]
            require(all(delivery.text(scope[k]) for k in ("task_id", "allowed", "window", "deliverable", "done_when")))
            out["scope"] = scope
        if stage == "design":
            out["plan"] = plan
            require(env["input_ref"] == plan["ref"] and delivery.text(plan["version"]))
            same(f.read("registration.json"), dict(plan=plan, proposal=ctx["parent"]["evidence_ref"],
                                                   goal=ctx["goal"], start_ref=self.approval["ref"]))
        elif stage == "red":
            require(env["input_ref"] == ctx["parent"]["output"]["srs_ref"])
            for name in ("srs.md", "contract.json"):
                require(file_digest(f.path(name)) in env["artifacts"])
            require(f.read("contract.json")["required_ac"] and f.read("contract.json")["pbi"] == plan["pbi"])
        elif stage == "development":
            require(env["input_ref"] == ctx["red"]["test_sha"] and data["baseline_sha"] == ctx["baseline_sha"])
            f.test_source(self.trees, ctx, self.gh, None, data)
        elif stage == "review":
            require(env["input_ref"] == ctx["pr"]["head_sha"])
            f.test_source(self.trees, ctx, self.gh, self.pr)
            self.gh.ci(dict(ctx["pr"], tested_sha=record["tested_sha"]), f.read("review-ci.json"))
        elif stage in ("build", "retest"):
            review = self.gh.review(self.pr)
            same(review["id"], record["github_review_id"])
            out.update(f.candidate(self.trees, ctx, data))
            if stage == "retest":
                require(data["current_pr"] == ctx["pr"]["pr"])
                deployment = f.log("deployment", "devops", ctx["candidate"]["tested_sha"])
                same(deployment["candidate"], ctx["candidate"])
        return out

    def archive(self):
        ctx, pr = self.ctx, self.pr
        commit = pr["merge_commit_sha"]
        repo = checked(self.trees["main"], True)
        require(git(repo, "show", "-s", "--format=%P", commit).split()
                == [self.identity["base_sha"], self.identity["head_sha"]]
                and git(repo, "rev-parse", "refs/remotes/origin/main") == self.gh.main)
        git(repo, "merge-base", "--is-ancestor", commit, self.gh.main)
        receipt = self.files.read("merge-receipt.json")
        require(delivery.sha(receipt["candidate"]["tested_sha"])
                and receipt["candidate"]["sprint"] == self.sprint
                and receipt["candidate"]["base_sha"] == self.files.index["base_sha"]
                and receipt["merge_sha"] == commit and receipt["actor"] == pr["merged_by"]["login"]
                and receipt["target"] == "main" and delivery.text(receipt["ref"])
                and receipt["protected"] is True and receipt["bypassed"] is False
                and receipt["tree_sha"] == git(repo, "rev-parse", commit + "^{tree}")
                == git(repo, "rev-parse", receipt["candidate"]["tested_sha"] + "^{tree}")
                and receipt["merged_at"] == pr["merged_at"])
        if "candidate" in ctx:
            same(receipt["candidate"], ctx["candidate"])
            same(receipt["tree_sha"], ctx["review"]["tested_tree"])
        return commit

    def signed(self, probe):
        ctx, cfg = self.ctx, self.cfg
        slot = self.sprint + "/acceptance"
        record = self.lark.read(slot, self.pins, "li_jiayu")
        ref = "acceptance/" + record["record_id"]
        same(record, dict(ctx["candidate"], **{k: record[k] for k in
             ("record_id", "reviewer_ref", "at", "decision", "checks", "defects")}))
        require(re.fullmatch("[A-Za-z0-9_-]+", record["record_id"])
                and record["reviewer_ref"] == cfg["reviewer_ref"] and record["decision"] == "passed"
                and instant(self.report["envelope"]["delivered_at"]) <= instant(record["at"])
                <= self.pins[slot]["modified"] / 1000 < probe["expires"]
                and ctx.get("acceptance_ref", ref) == ref)
        checks = record["checks"]
        require(checks and all(all(delivery.text(c[k]) for k in ("ac", "steps", "actual", "expected", "evidence_ref"))
                               for c in checks)
                and set(self.files.read("contract.json")["required_ac"]) <= {c["ac"] for c in checks})
        return dict(acceptance=record, original_acceptance_ref=ref)

    def merge(self, signed):
        cfg, ctx, f = self.cfg["github"], self.ctx, self.files
        c = ctx["candidate"]
        if cfg.get("guard") and not self.archived:
            # Recheck the immutable test tip, RED replay, freeze, GREEN and
            # architecture lint at the write boundary, not just at handoff.
            f.test_source(self.trees, ctx, self.gh, self.pr)
        snap = f.read("pre-merge.json")
        approval, (checks, ci) = self.gh.protection(c, self.pr, f.read("ci.json"),
                                                     snap["review"]["github_review_id"])
        lock = f.read("writer.json")
        auth = self.lark.read(self.sprint + "/merge", self.pins, "leader")
        if cfg.get("guard"):
            # Republishing a rule, even with identical semantics, must not
            # re-activate a grant issued under the previous approval.
            approved_at = protection.approval_time(cfg["guard"])
            require(snap["policy_ref"] == cfg["guard"]["ref"]
                    and approved_at <= lock["start"]
                    and approved_at * 1000 <= self.pins[self.sprint + "/merge"]["modified"])
        same(auth, dict(candidate=c, actor=cfg["actor"], decision="approved", ref=auth["ref"],
                        acceptance_sha256=delivery.digest(delivery.encode(signed["acceptance"])),
                        report_sha256=ctx["report_sha256"], rules_sha=ctx["rules_sha"]))
        require(delivery.text(auth["ref"]) and len({auth["ref"], ctx["start_ref"], ctx["acceptance_ref"]}) == 3
                and auth["ref"] == ctx.get("merge_authorization_ref", auth["ref"]))
        when = instant(self.pr["merged_at"]) if self.archived else time.time()
        if not self.archived:
            self.deadlines.append(lock["expires"])
        require(lock["installation_id"] == cfg["installation_id"] and lock["exclusive"] is True
                and lock["expected_head"] == c["head_sha"] and lock["base"] == c["base_sha"]
                and lock["start"] <= when < lock["expires"] and lock["authorization_ref"] == auth["ref"])
        require(self.pins[self.sprint + "/acceptance"]["modified"] <= self.pins[self.sprint + "/merge"]["modified"]
                <= instant(snap["observed_at"]) * 1000)
        if self.archived:
            receipt = f.read("merge-receipt.json")
            require(receipt["snapshot_sha256"] == file_digest(f.path("pre-merge.json"))
                    and receipt["authorization_ref"] == auth["ref"] and instant(snap["observed_at"]) <= when)
        else:
            require(self.pr["mergeable"] is True and self.pr["mergeable_state"] == "clean"
                    and 0 <= when - instant(snap["observed_at"]) <= 90)
        same(snap["acceptance"], signed["acceptance"])
        same(snap["candidate"], c)
        same(snap["required_checks"], checks)
        same(snap["ci"], ci)
        qa, review = snap["qa"], snap["review"]
        same(qa["candidate"], c)
        same(qa["required_ac"], f.read("contract.json")["required_ac"])
        same(snap["integration"]["candidate"], c)
        require(qa["reviewer_ref"] == self.cfg["qa_ref"] and qa["independent"] is True
                and qa["decision"] == qa["smoke"] == qa["regression"] == "passed"
                and qa["blocking_defects_open"] == 0 and qa["report_ref"] == ctx["parent"]["evidence_ref"]
                and review["github_review_id"] == approval["id"] and review["at"] == approval["submitted_at"]
                and review["reviewer_ref"] == snap["expected_architect"] == approval["user"]["login"]
                and review["evidence_ref"] == ctx["review_ref"] and review["head_sha"] == c["head_sha"]
                and snap["integration"]["tree_sha"] == ctx["review"]["tested_tree"]
                and snap["test_branch"] == f.read("source.json")["source"][0]
                and snap["test_sha"] == ctx["red"]["test_sha"] and snap["pr_author"] == self.pr["user"]["login"]
                and snap["original_acceptance_ref"] == signed["original_acceptance_ref"]
                and snap["latest_record_id"] == signed["acceptance"]["record_id"]
                and snap["expected_reviewer"] == self.cfg["reviewer_ref"]
                and snap["actor"] == snap["authorized_actor"] == cfg["actor"]
                and snap["exclusive_writer_installation_id"] == cfg["installation_id"]
                and snap["exclusive_host_verified"] is True and snap["merge_authorization_ref"] == auth["ref"])
        return snap

    def process(self):
        stage, ctx, f = self.stage, self.ctx, self.files
        if stage == "start":
            return {}
        if stage == "create":
            return self.create()
        if stage == "next":
            prior = ctx["prior"]
            same(prior, f.read("prior.json"))
            require(self.sprint != "S1" and self.d1["decision"] == "passed"
                    and prior["merge_sha"] == prior["main_verified_sha"] == ctx["baseline_sha"] == f.index["base_sha"])
            git(checked(self.trees["main"], True), "merge-base", "--is-ancestor", prior["merge_sha"], self.gh.main)
            return dict(main_sha=prior["merge_sha"], start_approval=self.approval, d1_pass_ref=self.d1["ref"])
        if stage in STEPS:
            require(ctx["stage"] == stage)
            return self.handoff(stage, self.record)
        options = f.candidate(self.trees, ctx)
        self.report = self.handoff("report", self.record)["handoff"]
        probe = f.report(options["build_dir"], ctx, self.report, self.archived)
        if not self.archived:
            self.deadlines.append(probe["expires"])
        if stage == "report":
            return dict(handoff=self.report, merged_sha=self.archived)
        same(ctx["report_sha256"], delivery.digest(delivery.encode(self.report)))
        if stage == "archive":
            require(self.archived and self.archived == self.q["merge_sha"])
            return dict(probe=probe, report_sha256=ctx["report_sha256"])
        same(ctx["probe"], probe)
        signed = self.signed(probe)
        if stage == "acceptance":
            return signed
        snapshot = self.merge(signed)
        if stage == "merge":
            out = dict(snapshot=snapshot)
            if self.cfg["github"].get("guard"):
                out["github_sha256"] = delivery.digest(delivery.encode(self.cfg["github"]))
            return out
        require(self.archived)
        receipt = f.read("merge-receipt.json")
        if stage == "merged":
            return dict(merge={k: receipt[k] for k in ("merge_sha", "candidate", "actor", "target", "ref")})
        require(ctx["merge_sha"] == self.archived)
        runs = [f.log(k, "devops", self.archived) for k in ("main-build", "smoke", "regression")]
        require(len({r["run_id"] for r in runs}) == 3 and all(
            r["started"] >= instant(self.pr["merged_at"]) for r in runs))
        main = dict(role="devops", sha=self.archived, ref=runs[0]["ref"])
        if stage == "main":
            return dict(main=main)
        retro = self.record["snapshot"]
        require(ctx["main_ref"] == main["ref"] and retro["merge_sha"] == self.archived
                and retro["sprint"] == self.sprint)
        for name, ref in (("sprint-report.md", retro["report_ref"]), ("retrospective.md", retro["retrospective_ref"]),
                          ("before.log", retro["improvement"]["before_ref"]),
                          ("after.log", retro["improvement"]["after_ref"])):
            require(f.index["references"][ref] == file_digest(f.path(name)))
        return dict(snapshot=retro)

    def proof(self, name):
        # Reference actual source bytes, not a re-encoded decision or a caller's assertion.
        slot = {"start": "start", "d1": "d1", "d1-pass": "d1",
                "latest-human-original": "acceptance", "merge-authorization": "merge"}.get(name)
        if slot or name in {"rounds", "profile"}:
            key = self.sprint + "/" + slot if slot else ("profiles" if name == "profile" else name)
            return dict(decision="passed", ref="decision/" + key, sha256=self.pins[key]["sha256"])
        if name == "permissions":
            return dict(decision="passed", ref="profile/runtime",
                        sha256=file_digest(self.control / "profile-runtime.json"))
        source = {
            "worktree": "lease.json", "handoff": f"handoffs/{self.stage}.json",
            "registered-plan": "registration.json", "srs-contract": "contract.json",
            "freeze": "freeze.json", "tdd-start": "source.json", "developer-replay": "replay.xml",
            "tdd-pr": "green.json", "green-refactor": "refactor.log",
            "architecture-lint": "architecture-lint.log", "ci": "review-ci.json",
            "build-plan": "build-plan.json", "deployment": "deployment.log",
            "protected-merge": "merge-receipt.json", "original-report-recheck": "report-recheck.json",
            "protection": "pre-merge.json", "required-ci": "ci.json", "version-lock": "writer.json",
            "main-build": "main-build.log", "smoke": "smoke.log", "regression": "regression.log",
            "sm-report": "sprint-report.md", "improvement": "retrospective.md", "verified-main": "prior.json",
        }.get(name, self.kind + ".json")
        if name in {"independent-qa", "acceptance-host", "candidate-manifest"}:
            part = {"independent-qa": "run.json", "acceptance-host": "plan.json",
                    "candidate-manifest": "manifest.md"}[name]
            source = f"builds/{self.ctx['candidate']['build_id']}/{part}"
        return dict(decision="passed", ref=f"reader/{self.sprint}/{source}",
                    sha256=file_digest(self.files.path(source)))

    def respond(self, data):
        answer = self.process()
        self.files.current()
        same(self.cards, board(self.cfg, self.policy))
        same(list(profile_gate.preflight(self.rules, self.control)), [self.policy, self.back])
        same(self.gh.branch("main"), self.gh.main)
        if self.pr:
            same(self.gh.pull(self.identity), self.pr)
        same(Feishu(self.cfg, self.control).rows, self.lark.rows)
        self.files.current()
        proofs = {k: self.proof(k) for k in self.q["checks"]}
        require(all(time.time() < end for end in self.deadlines))
        return dict(answer, proofs=proofs, request_sha256=delivery.digest(data))


def main(path, pin):
    timer = threading.Timer(54, os._exit, [2])
    timer.daemon = True
    timer.start()
    try:
        require(len(sys.argv) == 1)
        data = sys.stdin.buffer.read(1048577)
        require(len(data) <= 1048576)
        reply = Reader(parse(data), *configure(path, pin)).respond(data)
        sys.stdout.buffer.write(delivery.encode(reply))
    except protection.Denied as error:
        print("READER_BLOCKED", json.dumps(error.facts, sort_keys=True), file=sys.stderr)
        raise SystemExit(1) from None
    except Exception:
        print("READER_BLOCKED", file=sys.stderr)
        raise SystemExit(1) from None
    finally:
        timer.cancel()
