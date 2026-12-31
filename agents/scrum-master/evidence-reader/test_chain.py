"""Real execution through delivery.verify, build_options and close; no external services."""
from contextlib import closing
from http.server import HTTPServer
import json
import os
from pathlib import Path
import shutil
import sqlite3
import subprocess
import sys
from threading import Thread
import time
from unittest.mock import patch

import psutil

from test_reader import (Sandbox, ROOT, REPO, board, delivery, digest, encode, iso, reader, resume,
                         tdd_source_test, test_acceptance, write)
import dialogue
import sm_chat
from test_dialogue import answer


class Chain(Sandbox):
    def setUp(self):
        super().setUp()
        self.enterContext(patch.object(dialogue.windows_host, "protected"))
        fixture = tdd_source_test.SourceTests()
        fixture.setUp()
        self.addCleanup(fixture.doCleanups)
        self.fix = fixture
        # S2 starts exactly on the verified S1 commit.
        fixture.base = fixture.baseline
        self.sprint = "S2"
        self.state = self.control / "reader-state/S2"
        self.ctx.update(sprint="S2", baseline_sha=fixture.baseline, start_ref="second")
        self.index.update(self.ctx, base_sha=fixture.base, files={})
        self.row("S2/start", dict(self.approval, sprint="S2", baseline_sha=fixture.baseline, ref="second"))
        self.row("S2/d1", self.d1)
        self.put("d1.log", b"passed")
        self.ref("main", fixture.base)
        self.ref(fixture.source[0], fixture.tip)
        freeze_pin = self.put("freeze.json", json.dumps(fixture.manifest).encode())
        self.log("discovery", "qa", fixture.test, ids=fixture.manifest["test_ids"], manifest_digest=freeze_pin)
        self.put("source.json", dict(source=fixture.source, revision="r1", reproduction_ref="replay"))
        self.put("replay.xml", fixture.replay.read_bytes())
        self.head = fixture.implement()
        fixture.git("config", "--unset", f"url.{fixture.origin.as_uri()}.insteadOf")
        root = fixture.repo
        fixture.git("update-ref", "refs/remotes/origin/main", fixture.base)
        test = fixture.tmp / "test"
        fixture.git("worktree", "add", "-q", "-b", "feat/replay", str(test), fixture.test)
        tested = fixture.tmp / "tested"
        fixture.git("worktree", "add", "-q", "--detach", str(tested), fixture.base)
        fixture.git("-C", str(tested), "merge", "--no-ff", "-qm", "candidate", self.head)
        self.tested = fixture.git("-C", str(tested), "rev-parse", "HEAD")
        self.tree = fixture.git("-C", str(tested), "rev-parse", "HEAD^{tree}")
        self.cfg["trees"]["S2"] = dict(test=str(test), head=str(root), main=str(root), tested=str(tested))
        schema = "standards/schemas/red.schema.json"
        (self.repo / schema).parent.mkdir(parents=True)
        shutil.copyfile(ROOT / schema, self.repo / schema)
        self.git("add", schema)
        self.git("commit", "-qm", "schema")
        self.sha = self.git("rev-parse", "HEAD")
        for obj in (self.policy["rules"], self.live, self.approved, self.cfg, self.ctx, self.index):
            obj["rules_sha"] = self.sha
        for row in self.rows[-2:]:
            data = encode(dict(json.loads(row["fields"]["payload"]), rules_sha=self.sha))
            row["fields"]["payload"] = data.decode()
            self.index["records"][row["fields"]["slot"]]["sha256"] = digest(data)
        self.install()
        self.publish()
        self.plan = dict(pbi="PBI-1", version="v1", ref="plan", base_sha=fixture.base)
        self.put("plan.json", self.plan)
        self.pr = dict(pr=1, head_sha=self.head, base_sha=fixture.base)
        repo = dict(id=9, full_name=REPO)
        self.pull = dict(number=1, draft=False, state="open", merged=False, user=dict(id=12, login="dev"),
                         base=dict(repo=repo, ref="main", sha=fixture.base),
                         head=dict(repo=repo, ref=tdd_source_test.FEATURE, sha=self.head))
        self.pages[self.prefix + "/pulls/1"] = self.pull
        self.pages[self.prefix + "/pulls/1/reviews?per_page=100"] = [
            dict(id=4, user=dict(id=17, login="arch"), state="APPROVED", commit_id=self.head,
                 submitted_at=iso(self.now-120))]
        self.pages["/graphql"] = dict(data=dict(repository=dict(pullRequest=dict(
            headRefOid=self.head, reviewDecision="APPROVED",
            reviewThreads=dict(pageInfo=dict(hasNextPage=False), nodes=[dict(isResolved=True)])))))
        self.check = dict(id=32, name="test", status="completed", conclusion="success",
                          app=dict(id=6), head_sha=self.head)
        self.pages[self.prefix + f"/commits/{self.head}/check-runs?filter=latest&per_page=100"] = dict(
            total_count=1, check_runs=[self.check])
        self.job = dict(github_check_id=32, github_check_sha=self.head, checkout_sha=self.head,
                        workflow="ci@v1", rules_version="v1", evidence_ref="job")
        self.put("review-ci.json", dict(test=self.job))
        self.put("ci.json", dict(test=self.job))
        self.red = dict(task_id="red", kind="red", revision="r1", test_sha=fixture.test)
        self.dev = dict(task_id="development", kind="development", commit_sha=self.head)
        self.task = dict(task_id="build", dependencies=[self.red, self.dev])
        plan = dict(task_id="build", sprint="S2", tested_sha=self.tested, base_sha=fixture.base,
                    head_sha=self.head, excluded_inputs=[], required_inputs=[
                        dict(task_id="red", revision="r1", freeze=fixture.manifest),
                        dict(task_id="development", commit_sha=self.head,
                             files=[dict(path="deliverable/app", digest=digest(b"new"))])])
        self.pin = self.put("build-plan.json", plan)
        self.put("build-task.json", self.task)
        self.review = dict(self.pr, tested_sha=self.tested, tested_tree=self.tree, plan_sha256=self.pin)
        self.c = dict(self.pr, sprint="S2", tested_sha=self.tested, build_id="S2-B1-" + self.tested[:7],
                      artifact_hash=digest(b"demo package"))
        self.contract = dict(pbi="PBI-1", required_ac=["AC01"],
                             manual_scope=[dict(ac="AC01", steps="打开页面", expected="显示结果")])
        self.attachment = self.put("contract.json", self.contract)
        self.output = dict(design=dict(srs_ref="srs"), red=dict(test_sha=fixture.test, revision="r1"),
                           development=self.pr, review=self.review, build=dict(candidate=self.c),
                           retest=dict(candidate=self.c))

    def parent(self, stage, role):
        key = "t_a"
        meta = dict(sha=self.fix.baseline, role=role, decision="passed", evidence_ref=stage,
                    stage=stage, output=self.output.get(stage, {}), reviewed_run_ref="upstream")
        parent = dict(meta, run_ref="kanban:offline/t_a/runs/1", card_id=key)
        self.ctx["parent"] = parent
        with closing(sqlite3.connect(self.db)) as db:
            db.executescript("DELETE FROM tasks; DELETE FROM task_runs; DELETE FROM task_events;")
            db.execute("INSERT INTO tasks VALUES(?,?,?,'done','dir',?,'body',NULL,NULL,NULL)",
                       (key, "SConnect S2 " + stage, role, self.policy["roles"][role]["workspace"]))
            db.execute("INSERT INTO task_runs VALUES(1,?,?,'completed',?,?)", (key, role, json.dumps(meta), self.now))
            db.execute("INSERT INTO task_events VALUES(?,1,'completed')", (key,))
            db.commit()
        detail = board(self.cfg, self.policy)[key]
        write(self.control / "evidence/t_a.json", dict(meta, card_id=key, assignee=role, run_id=1, board="offline"))
        self.put("runs/t_a.json", dict(completion=parent, task=detail["task"], parents=[],
                                       log_digest=self.put("runs/t_a.log", b"run")))

    def log(self, name, role, sha, **extra):
        self.put(name + ".json", dict(role=role, sha=sha, run_id=name, started=self.now, finished=self.now,
                 log_digest=self.put(name + ".log", name.encode()), exit_code=0, **extra))

    def handoff(self, stage, value, artifacts, **extra):
        self.ctx["stage"] = stage
        role, route = reader.STEPS[stage]
        by = dict(design="scrum-master", red="architect", development="qa", review="developer",
                  build="architect", retest="devops")[stage]
        receipt = dict(by=role, conclusion="accepted", note="received", first_action_at=iso(self.now))
        env = dict(producer=by, receiver=role, stage=route, handoff_id=stage, requirement="PBI-1",
                   artifacts=artifacts, done_when="ok", next_action="next", input_ref=value,
                   delivered_at=iso(self.now), receipt=receipt)
        data = dict(envelope=env, expected_input_ref=value, evidence_verified=True, **extra)
        self.put("receipts/" + stage + ".json", receipt)
        self.put("handoffs/" + stage + ".json", data)
        scope = dict(task_id=stage, allowed="path", window="window", deliverable="delivery", done_when="ok")
        q = self.bind(stage, dict(scope=scope, github_review_id=4, tested_sha=self.tested))
        out = self.verify(q)
        self.assertEqual(out["handoff"], data)
        options = delivery.build_options(self.ctx, out) if stage in ("build", "retest") else {}
        resume.gate("handoff", out["handoff"], **options)
        self.ctx["scope"] = scope
        return q

    def test_delivery_handoffs(self):
        self.parent("proposal", "architect")
        self.ctx["prior"] = dict(sprint="S1", mode="formal", merge_sha=self.fix.base,
                                 main_verified_sha=self.fix.base, acceptance="passed", main_validation="passed",
                                 retrospective="passed", acceptance_ref="accepted", main_ref="main",
                                 merge_ref="merged", retrospective_ref="retro")
        self.put("prior.json", self.ctx["prior"])
        self.assertEqual(self.verify(self.bind("next"))["main_sha"], self.fix.base)
        self.put("registration.json", dict(plan=self.plan, proposal="proposal", goal=self.ctx["goal"], start_ref="second"))
        self.handoff("design", "plan", ["registered"])
        self.ctx.update(plan=self.plan)
        self.parent("design", "architect")
        self.handoff("red", "srs", [self.put("srs.md", b"requirements"), self.attachment])
        self.ctx.update(red=self.red)
        self.parent("red", "qa")
        q = self.handoff("development", self.fix.test, ["red"], red=self.fix.card, freeze=self.fix.manifest,
                         failure_kind="functional", baseline_sha=self.fix.baseline,
                         reproduced_test_sha=self.fix.test, reproduction_ref="replay")
        self.put("replay.xml", self.fix.xml.encode())
        write(self.state / "index.json", self.index)
        self.blocked(q)
        self.put("replay.xml", self.fix.replay.read_bytes())
        self.parent("development", "developer")
        self.ctx.update(pr=self.pr, development=self.dev)
        self.fix.run_args(self.fix.test, self.head)
        for src, dest in (("run.log", "green.log"), ("run.json", "green.json"), ("results.json", "results.json")):
            self.put(dest, (self.fix.tmp / src).read_bytes())
        green = json.loads((self.fix.tmp / "run.json").read_bytes())
        self.put("green.json", dict(green, role="developer", sha=self.head, exit_code=0,
                                    discovered=["TC01"], started=self.now-1, finished=self.now))
        for name in ("refactor", "architecture-lint"):
            self.log(name, "developer", self.head)
        q = self.handoff("review", self.head, ["green"])
        self.check["conclusion"] = "failure"
        self.blocked(q)
        self.check["conclusion"] = "success"
        self.ctx.update(review=self.review, review_ref="review")
        self.parent("review", "architect")
        common = dict(build_task=self.task, current_base=self.fix.base, current_head=self.head)
        self.handoff("build", self.tested, [self.pin], **common)
        self.ctx.update(candidate=self.c)
        self.parent("build", "devops")
        self.log("deployment", "devops", self.tested, candidate=self.c)
        self.build()
        q = self.handoff("retest", self.c["build_id"], [self.pin], current_pr=1, **common)
        write(self.build_dir / "artifact", b"other")
        self.blocked(q)

    def build(self, args=()):
        self.build_dir = self.state / "builds" / self.c["build_id"]
        self.build_dir.mkdir(parents=True)
        data = test_acceptance.fixture(self.build_dir, *args)
        pin = write(self.build_dir / "candidate.json", self.c)
        text = f"candidate_sha256: {pin}\nplan_sha256: {self.pin}\ntested_tree: {self.tree}\n"
        manifest = write(self.build_dir / "manifest.md", text.encode())
        for name in ("candidate.json", "manifest.md", "artifact"):
            self.put(f"builds/{self.c['build_id']}/{name}", (self.build_dir / name).read_bytes())
        return data, pin, manifest

    def qa_report(self, active=()):
        data, pin, manifest = self.build(active)
        if active:
            self.now = int(time.time()) + 5
        root, c = self.build_dir, self.c
        data.update(candidate=c, test_sha=self.fix.test, expected_input_ref=c["build_id"])
        handoff_at = iso(self.now - (5 if active else 4))
        data["envelope"].update(input_ref=c["build_id"], requirement="PBI-1", delivered_at=handoff_at)
        data["envelope"]["receipt"]["first_action_at"] = handoff_at
        frozen = write(root / "freeze.json", json.dumps(self.fix.manifest).encode())
        plan = json.loads((root / "plan.json").read_bytes())
        plan.update(test_ids=["TC01"], test_sha=self.fix.test, candidate_digest=pin, build_manifest_digest=manifest,
                    manifest_digest=frozen, start=self.now-120, end=self.now+300)
        self.index["approved_qa_plan"] = write(root / "plan.json", plan)
        binding = dict(plan_digest=self.index["approved_qa_plan"], test_sha=self.fix.test, run_id=plan["run_id"])
        for name in ("smoke.json", "controller.json"):
            at = {"at" if name == "smoke.json" else "observed": self.now-5}
            write(root / name, dict(json.loads((root / name).read_bytes()), **binding, **at))
        run = dict(json.loads((root / "run.json").read_bytes()), **binding)
        run.update(tested_sha=self.tested, base_sha=self.fix.base, manifest_digest=frozen,
                   discovered=["TC01"], started=self.now-5 if active else self.now-60,
                   finished=self.now-5 if active else self.now-10, reference_version="v1",
                   results_digest=write(root / "results.json", dict(executed=["TC01"], skipped=[])),
                   log_digest=write(root / "events.jsonl", dict(binding, id="TC01", status="passed")))
        data["envelope"]["artifacts"] = [write(root / "run.json", run)]
        for path in root.iterdir():
            self.put(path.relative_to(self.state).as_posix(), path.read_bytes())
        self.put("handoffs/report.json", data)
        self.put("receipts/report.json", data["envelope"]["receipt"])
        if active:
            return data
        probe = dict(binding, executed=1, expires=self.now+295)
        self.put("report-recheck.json", dict(probe=probe, report_sha256=digest(encode(data)), merge_sha=self.commit,
                                      at=self.now-4))
        return probe, digest(encode(data))

    def invitation(self):
        self.bind("report")
        grant = dict(session=7, logon=33, id="e"*32, start=self.now-90, end=self.now+200,
                     reviewer_sid=self.cfg["dialogue"]["reviewer_sid"],
                     report_binding=json.loads((self.state / "report.json").read_bytes())["binding"])
        self.put("dialogue.json", grant)
        write(self.control / "dialogue-current.json", self.ctx)
        (self.control / "dialogue/S2").mkdir(parents=True)
        write(self.state / "index.json", self.index)
        return grant

    def protected(self, report_pin, probe):
        self.pages[self.prefix + "/rules/branches/main?per_page=100"] = []
        yes, no = dict(enabled=True), dict(enabled=False)
        self.pages[self.prefix + "/branches/main/protection"] = dict(
            required_status_checks=dict(strict=True, checks=[dict(context="test", app_id=6)], contexts=["test"]),
            required_pull_request_reviews=dict(dismiss_stale_reviews=True, require_last_push_approval=True,
                required_approving_review_count=1, bypass_pull_request_allowances=dict(users=[], apps=[], teams=[])),
            restrictions=dict(users=[], teams=[], apps=[dict(id=90)]), required_conversation_resolution=yes,
            enforce_admins=yes, allow_force_pushes=no, allow_deletions=no)
        c, at = self.c, self.now
        offer = dict(channel=dialogue.CHANNEL, reviewer_ref="human", broker_sid=self.cfg["dialogue"]["broker_sid"],
                     grant=self.invitation(), scope=self.contract["manual_scope"], candidate=c, start=float(at-4),
                     end=at+200, probe=probe, report_sha256=report_pin, qa_ref="retest", contract_sha256=self.attachment,
                     run_sha256=self.index["files"][f"builds/{c['build_id']}/run.json"], rules_sha=self.sha,
                     start_ref="second")
        with patch("sm_chat.time.time", return_value=at-3):
            answer(self.control, offer, "验收通过")
        _, events, pin = dialogue.journal(self.control, "S2", self.cfg["dialogue"]["broker_sid"])
        self.index["dialogue_sha256"] = pin
        record = dialogue.project(events[-1], pin)["acceptance"]
        self.dialogue_ref = "dialogue/" + record["record_id"]
        self.row("S2/merge", dict(candidate=c, actor="sm", decision="approved", ref="order",
                                 acceptance_sha256=digest(encode(record)), report_sha256=report_pin,
                                 rules_sha=self.sha), offset=-2)
        self.put("writer.json", dict(installation_id=91, exclusive=True, expected_head=self.head, base=self.fix.base,
                                     start=at-5, expires=at+120, authorization_ref="order"))
        snap = dict(kind="formal", target="main", current_pr=1, current_base=self.fix.base, current_head=self.head,
                    candidate=c, acceptance=record, original_acceptance_ref=self.dialogue_ref,
                    latest_record_id=record["record_id"],
                    expected_reviewer="human", observed_at=iso(at-2), candidate_at=iso(at-110), pr_author="dev",
                    actor="sm", authorized_actor="sm", expected_architect="arch", merge_authorization_ref="order",
                    protected=True, base_locked=True, expected_head_enforced=True, merge_method="merge",
                    mergeable=True, unresolved_reviews=0, state="open", test_branch=self.fix.source[0],
                    test_sha=self.fix.test, test_ancestor=True, has_implementation=True, source_ref="source",
                    exclusive_writer_installation_id=91, exclusive_host_verified=True,
                    integration=dict(decision="passed", candidate=c, evidence_ref="integration", tree_sha=self.tree),
                    review=dict(decision="passed", role="architect", reviewer_ref="arch", head_sha=self.head,
                                evidence_ref="review", github_review_id=4, at=iso(at-120)),
                    qa=dict(candidate=c, reviewer_ref="qa", report_ref="retest", decision="passed", independent=True,
                            blocking_defects_open=0, smoke="passed", regression="passed", required_ac=["AC01"],
                            at=iso(at-4)), policy_ref="protection", required_checks=[
                        dict(name="test", checkout="head_sha", rules_version="v1")],
                    ci=[dict(self.job, name="test", result="success")])
        snapshot_pin = self.put("pre-merge.json", snap)
        self.put("merge-receipt.json", dict(merge_sha=self.commit, actor="sm", target="main", ref="merge",
                 protected=True, bypassed=False, tree_sha=self.tree, candidate=c, merged_at=self.pull["merged_at"],
                 authorization_ref="order", snapshot_sha256=snapshot_pin))

    def test_archived_delivery_close(self):
        self.ctx.update(plan=self.plan, red=self.red, development=self.dev, pr=self.pr, review=self.review,
                        review_ref="review", build_task=self.task, candidate=self.c, stage="retest")
        self.parent("retest", "qa")
        self.commit = self.fix.git("commit-tree", self.tree, "-p", self.fix.base, "-p", self.head, "-m", "main")
        self.fix.git("update-ref", "refs/remotes/origin/main", self.commit)
        self.ref("main", self.commit)
        self.pull.update(merged=True, state="closed", merged_by=dict(login="sm", id=88),
                         merge_commit_sha=self.commit, merged_at=iso(self.now-1))
        self.index["merged"] = True
        probe, pin = self.qa_report()
        self.protected(pin, probe)
        original = self.ctx.copy()
        self.bind("report")
        self.ctx.update(report_sha256=pin)
        self.bind("archive", merge_sha=self.commit)
        self.ctx.update(probe=probe)
        acceptance = self.bind("acceptance")
        self.ctx.update(acceptance_ref=self.dialogue_ref)
        merge = self.bind("merge")
        self.ctx.update(merge_authorization_ref="order")
        self.bind("merged")
        self.ctx.update(merge_sha=self.commit)
        for name in ("main-build", "smoke", "regression"):
            self.log(name, "devops", self.commit, ref="main")
        self.bind("main")
        self.ctx.update(main_ref="main")
        retro = dict(sprint="S2", merge_sha=self.commit, next_sprint="S3", retrospective_ref="retro", report_ref="report",
                     improvement=dict(id="imp", owner="qa", issue_ref="issue", baseline_version="v1", changed_version="v2",
                                      baseline_input="case", changed_input="case", baseline_environment="lab",
                                      changed_environment="lab", before_ref="before", after_ref="after",
                                      decision="adopted", followup_sprint="S3", followup_ref="follow"))
        self.index["references"] = {ref: self.put(name, ref.encode()) for ref, name in
            dict(retro="retrospective.md", report="sprint-report.md", before="before.log", after="after.log").items()}
        self.bind("retrospective", dict(snapshot=retro))
        prior = delivery.close(self.delivery, original, resume.gate, "S3", self.fix.repo)
        self.assertEqual(prior["merge_sha"], self.commit)
        self.pages[self.prefix + "/rules/branches/main?per_page=100"] = [{"type": "pull_request"}]
        self.blocked(merge)
        # Exercise the installed reader's denial channel with the real project rule shape.
        from test_protection import guard
        import protection
        rules, detail = guard()
        self.pages[self.prefix + protection.RULES] = rules
        self.pages[self.prefix + protection.DETAIL] = detail
        self.pages.pop(self.prefix + protection.CLASSIC)
        result = subprocess.run([self.exe], input=encode(dict(merge, nonce="e"*32)),
                                capture_output=True, timeout=60)
        self.assertEqual((result.returncode, result.stdout), (1, b""))
        facts = json.loads(result.stderr.removeprefix(b"READER_BLOCKED "))
        self.assertEqual(facts["classic_http"], 404)
        self.assertIn("runner_registry_mismatch", facts["reasons"])
        self.assertIn("service_16_rejects_active_rulesets", facts["reasons"])
        self.pages[self.prefix + "/rules/branches/main?per_page=100"] = []
        path = self.control / "dialogue/S2/000001.json"
        saved = json.loads(path.read_bytes())
        write(path, dict(saved, direction="outbound"))
        self.blocked(acceptance)
        write(path, saved)
        self.index.pop("dialogue_sha256")
        write(self.state / "index.json", self.index)
        self.blocked(acceptance)

    def test_live_report(self):
        self.ctx.update(plan=self.plan, red=self.red, development=self.dev, pr=self.pr, review=self.review,
                        review_ref="review", build_task=self.task, candidate=self.c, stage="retest")
        self.parent("retest", "qa")
        api = self.enterContext(HTTPServer(("127.0.0.1", 0), test_acceptance.Handler))
        Thread(target=api.serve_forever, daemon=True).start()
        self.addCleanup(api.shutdown)
        api_port = api.server_port
        web = self.enterContext(subprocess.Popen(
            [sys.executable, "-B", test_acceptance.__file__, "--web", str(api_port)],
            cwd=self.control, stdout=subprocess.PIPE))
        self.addCleanup(web.terminate)
        kernel = self.enterContext(subprocess.Popen([sys.executable, "-I", "-c", "input()"],
                                                    cwd=self.control, stdin=subprocess.PIPE))
        self.addCleanup(kernel.terminate)
        port = int(web.stdout.readline())
        server = test_acceptance.fixture_server(web, port)
        if server.pid != web.pid:
            self.addCleanup(server.terminate)
        processes = {}
        for role, pid in (("api", os.getpid()), ("web", server.pid), ("kernel", kernel.pid)):
            proc = psutil.Process(pid)
            path = Path(__file__).resolve() if role == "api" else self.control / role
            if role != "api":
                path.write_bytes(role.encode())
            processes[role] = dict(pid=pid, started_ms=round(proc.create_time()*1000),
                                   file=path.relative_to(Path(proc.cwd()).resolve()).as_posix(),
                                   digest=digest(path.read_bytes()))
        time.sleep(1.1)
        report = self.qa_report((port, api_port, processes))
        self.invitation()
        q = self.bind("report")
        with patch.dict(os.environ, SC_ACCEPTANCE_DIR=str(self.build_dir),
                        SC_ACCEPTANCE_PLAN_SHA256=self.index["approved_qa_plan"]):
            offer = sm_chat.review(self.control)
            self.assertEqual(offer["candidate"], self.c)
            self.assertEqual(self.verify(q)["dialogue_status"], "waiting")
            self.assertIn("AC01", dialogue.prompt(offer))
            answer(self.control, offer, "我已逐项实测，全部通过。", refresh=True)
            self.ctx.update(probe=offer["probe"], report_sha256=offer["report_sha256"])
            self.index["dialogue_sha256"] = dialogue.journal(self.control, "S2", self.cfg["dialogue"]["broker_sid"])[2]
            acceptance = self.bind("acceptance")
            self.assertEqual(self.verify(acceptance)["acceptance"]["decision"], "passed")
            current = self.control / "dialogue-current.json"
            saved = current.read_bytes()
            write(current, dict(candidate=self.c, sprint="S2"))
            self.blocked(acceptance)
            write(current, saved)
            self.check["conclusion"] = "failure"
            self.blocked(acceptance)
            self.check["conclusion"] = "success"
            answer(self.control, offer, "撤销通过")
            self.blocked(acceptance)
            self.assertEqual(self.verify(q)["dialogue_status"], "revoked")
            self.index["dialogue_sha256"] = dialogue.journal(self.control, "S2", self.cfg["dialogue"]["broker_sid"])[2]
            write(self.state / "index.json", self.index)
            self.blocked(acceptance)
            self.assertEqual(resume.gate("handoff", report)["executed"], 1)
            (self.control / "web").write_bytes(b"replaced")
            self.blocked(q)
