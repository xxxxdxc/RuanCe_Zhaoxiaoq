"""Synthetic Hermes board only. No live profiles, approvals or services."""
from concurrent.futures import ThreadPoolExecutor
import json
from types import SimpleNamespace
import unittest
from unittest.mock import patch

import delivery
import resume
import test_resume

PROBE = dict(run_id="q2", test_sha="2"*40, plan_digest="sha256:"+"3"*64, expires=1800000000)


class Delivery(unittest.TestCase):
    finish = test_resume.Recovery.finish

    def setUp(self):
        test_resume.Recovery.setUp(self)
        developer = self.root / "developer"
        developer.mkdir()
        self.policy["roles"]["developer"] = {"assignee": "developer", "workspace": str(developer)}
        self.policy["wake"]["profile"] = "scrum-master"
        self.policy["delivery"] = {"mode": "auto", "rounds": ["S1", "S2", "S3", "S4"],
                                   "reviewer_ref": "fixture-human"}

    def scan(self):
        return resume.reconcile(self.board, self.policy, self.readback, self.evidence, self.check)

    def check(self, name, data, **kwargs):
        if name == "dispatch":
            self.assertEqual(kwargs["control"], self.root)
        if name == "handoff" and data["envelope"]["stage"] in ("build", "retest"):
            self.assertEqual(kwargs["build_plan"], self.plan)
        if name == "handoff" and data["envelope"]["stage"] == "report":
            return PROBE

    def test_manual_and_paused_never_write(self):
        for mode in ("manual", "paused"):
            self.policy["delivery"]["mode"] = mode
            self.assertIn("HOLD", self.scan())
            self.assertFalse(self.board.cards())

    def test_unconnected_checks_cannot_dispatch(self):
        with self.assertRaises(resume.Blocked):
            self.scan()
        self.assertFalse(self.board.cards())

    def test_reader_rejects_replayed_response_and_gate_requires_probe(self):
        reader = self.root / "fixture"
        reader.write_bytes(b"fixture")
        config = dict(reader=str(reader), reader_sha256=delivery.digest(reader.read_bytes()))
        reply = SimpleNamespace(returncode=0, stdout=b'{"request_sha256":"stale","passed":true}')
        with patch.object(delivery.subprocess, "run", return_value=reply):
            with self.assertRaisesRegex(resume.Blocked, "过期"):
                delivery.read_source(config, {"stage": "report"})
            reply.stdout = "OFFLINE_PASS: supplied snapshot only\n"
            report = dict(envelope=dict(stage="report"))
            with self.assertRaisesRegex(resume.Blocked, "实机复查"):
                resume.gate("handoff", report)
            reply.stdout = f"REPORT_RECHECK: {json.dumps(PROBE)}\n" + reply.stdout
            self.assertEqual(resume.gate("handoff", report), PROBE)

    def test_proposal_done_without_review_cannot_unlock(self):
        config = self.policy.pop("delivery")
        self.scan()
        self.finish("t_1")
        self.scan()
        self.finish("t_2", reviewed_run_ref="kanban:fixture/t_1/runs/1")
        self.scan()
        self.finish("t_3")
        self.policy["delivery"] = config
        with self.assertRaises(resume.Blocked):
            self.scan()
        self.assertEqual(len(self.board.cards()), 3)


class Replay(unittest.TestCase):
    finish = Delivery.finish
    scan = Delivery.scan
    check = Delivery.check

    def setUp(self):
        Delivery.setUp(self)
        self.plan = self.root / "plan.json"
        self.plan.write_bytes(b"{}")
        self.pr = dict(pr=7, head_sha="c" * 40, base_sha="a" * 40)
        self.tested = "d" * 40
        self.tree = "e" * 40
        self.merge = "f" * 40
        self.candidate = dict(self.pr, sprint="S1", tested_sha=self.tested,
                              build_id="S1-B1-ddddddd", artifact_hash="sha256:" + "1"*64)
        (self.root / "candidate.json").write_bytes(delivery.encode(self.candidate))
        self.output = dict(design=dict(srs_ref="srs-v1"), red=dict(revision="r2", test_sha="2"*40),
                           development=self.pr, review=dict(self.pr, tested_sha=self.tested,
                           tested_tree=self.tree, plan_sha256=delivery.digest(b"{}")),
                           build=dict(candidate=self.candidate), retest=dict(candidate=self.candidate))
        self.bad = None
        for key, fn in (("read_source", self.read), ("git", self.git)):
            swap = patch.object(delivery, key, side_effect=fn)
            swap.start()
            self.addCleanup(swap.stop)
        for i, stage in enumerate(resume.STAGES, 1):
            self.assertEqual(self.scan(), f"CREATED {stage} t_{i}")
            self.finish(f"t_{i}", reviewed_run_ref=f"kanban:fixture/t_{i-1}/runs/{i-1}" if i > 1 else None)

    def git(self, root, *args):
        if args[-1] == "--show-toplevel":
            return str(root)
        if args[0] == "status":
            return ""
        if args[0] == "show":
            return self.pr["base_sha"] + " " + self.pr["head_sha"]
        if args[-1] == "refs/remotes/origin/main" and len(self.board.details) >= 9:
            return self.merge
        return self.tree if args[-1].endswith("^{tree}") else self.pr["base_sha"]

    def read(self, config, request):
        stage, ctx = request["stage"], request["context"]
        data = {"proofs": {n: dict(ref="fixture/" + n, sha256=delivery.digest(n.encode()), decision="passed")
                           for n in request["checks"] if n != self.bad}}
        routes = {k: (role, route) for k, role, route, _ in delivery.STEPS}
        routes["report"] = ("scrum-master", "report")
        if stage in routes:
            role, route = routes[stage]
            inputs = dict(design="plan", red="srs-v1", development="2"*40, review="c"*40,
                          build=self.tested, retest=self.candidate["build_id"], report=self.candidate["build_id"])
            envelope = dict(stage=route, receiver=role, requirement="PBI-1", handoff_id=route,
                            input_ref=inputs[stage])
            data.update(plan=dict(ref="plan", pbi="PBI-1", version="v1", base_sha=ctx["baseline_sha"]),
                        scope=dict(task_id=stage+"-1", allowed="fixture", window="fixture",
                                   deliverable=stage, done_when=route),
                        handoff=dict(envelope=envelope, baseline_sha=ctx["baseline_sha"]))
            if stage in ("build", "retest"):
                data.update(build_plan=str(self.plan), checkout=str(self.root), build_dir=str(self.root),
                            artifact=str(self.plan))
                data["handoff"].update(current_head=self.pr["head_sha"], current_base=self.pr["base_sha"],
                                       build_task=dict(task_id="build-1", dependencies=[ctx["red"], ctx["development"]]))
        if stage == "report":
            data["handoff"].update(candidate=self.candidate, test_sha="2"*40)
            if getattr(self, "archived", None):
                data["merged_sha"] = self.archived
        if stage == "archive":
            data.update(probe=PROBE, report_sha256=ctx["report_sha256"])
        accepted = dict(self.candidate, record_id="a"*64, decision="passed", reviewer_ref="fixture-human", at="2026-01-01T00:02:00Z")
        if stage == "acceptance":
            if "latest-human-original" in data["proofs"]:
                data["proofs"]["latest-human-original"].update(ref="dialogue/" + "a"*64, sha256="sha256:" + "a"*64)
            data.update(acceptance=accepted, original_acceptance_ref="dialogue/" + "a"*64)
        if stage == "merge":
            data["snapshot"] = dict(kind="formal", actor="sm", candidate=self.candidate, acceptance=accepted,
                                    original_acceptance_ref="dialogue/" + "a"*64, merge_authorization_ref="merge-order",
                                    qa=dict(report_ref="report/qa"), review=dict(evidence_ref="report/architect"),
                                    test_sha="2"*40)
        if stage == "merged":
            data["merge"] = dict(merge_sha=self.merge, actor="sm", ref="merged", target="main",
                                 candidate=self.candidate)
        if stage == "main":
            data["main"] = dict(role="devops", sha=self.merge, ref="smoke")
        if stage == "retrospective":
            data["snapshot"] = dict(sprint="S1", next_sprint="S2", merge_sha=self.merge, retrospective_ref="retro")
        if stage == "next":
            data.update(start_approval=dict(self.readback["start_approval"], sprint="S2",
                                           baseline_sha=self.merge, ref="new-start"), d1_pass_ref="rehearsal",
                        main_sha=self.merge)
        return data

    def through(self, count):
        for i, (stage, role, _, _) in enumerate(delivery.STEPS[:count], 4):
            self.assertEqual(self.scan(), f"CREATED {stage} t_{i}")
            detail = self.board.show(f"t_{i}")
            self.assertEqual(detail["task"]["assignee"], role)
            self.assertEqual(detail["parents"], [f"t_{i-1}"])
            self.finish(f"t_{i}", stage=stage, output=self.output[stage],
                        reviewed_run_ref=f"kanban:fixture/t_{i-1}/runs/{i-1}")

    def test_external_steps_and_next_round(self):
        self.through(6)
        for self.bad in ("independent-qa", "acceptance-host", "latest-human-original", "merge-authorization",
                         "protection", "required-ci", "version-lock", "protected-merge", "smoke", "regression",
                         "sm-report", "improvement", "d1-pass", "verified-main"):
            with self.subTest(missing=self.bad), self.assertRaisesRegex(resume.Blocked, self.bad):
                self.scan()
            self.assertEqual(len(self.board.cards()), 9)
        self.bad = None
        self.assertEqual(self.scan(), "CREATED design t_a")
        item = json.loads(self.board.show("t_a")["task"]["body"])
        self.assertEqual((item["sprint"], item["baseline_sha"]), ("S2", self.merge))
        self.assertEqual(item["prior"]["merge_ref"], "merged")
        self.archived = self.merge
        self.assertEqual(self.scan(), "WAITING design t_a")
        self.archived = "3"*40
        with self.assertRaisesRegex(resume.Blocked, "合并原单"):
            self.scan()

    def test_missing_real_host_probe_or_expired_signature(self):
        self.through(6)
        with patch.dict(PROBE, expires=1), self.assertRaisesRegex(resume.Blocked, "独立验收"):
            self.scan()
        self.archived = self.merge
        self.bad = "original-report-recheck"
        with self.assertRaisesRegex(resume.Blocked, self.bad):
            self.scan()
        self.assertEqual(len(self.board.cards()), 9)

    def test_lost_create_response_and_changed_main(self):
        self.through(1)
        create = self.board.create

        def timeout(*args):
            create(*args)
            raise TimeoutError()

        with patch.object(self.board, "create", side_effect=timeout), self.assertRaises(resume.Blocked):
            self.scan()
        self.assertEqual(self.scan(), "WAITING red t_5")
        self.finish("t_5", stage="red", output=self.output["red"], reviewed_run_ref="kanban:fixture/t_4/runs/4")
        with patch.dict(self.pr, base_sha="4"*40), self.assertRaisesRegex(resume.Blocked, "主线"):
            self.scan()
        self.assertEqual(len(self.board.cards()), 5)

    def test_dropped_wake_concurrent_restart(self):
        self.through(2)
        for name, obj in (("policy", self.policy), ("approval-readback", self.readback)):
            (self.root / f"{name}.json").write_bytes(delivery.encode(obj))
        reconcile = resume.reconcile
        with patch.object(resume, "verify_checkout"), patch.object(resume, "Hermes", return_value=self.board), \
                patch.object(resume, "reconcile", side_effect=lambda *args: reconcile(*args, self.check)), \
                ThreadPoolExecutor(2) as workers:
            responses = workers.map(lambda _: resume.run(self.root, "offline"), range(2))
            self.assertEqual(sorted(responses), ["CREATED development t_6", "WAITING development t_6"])
            self.board.subs.clear()
            self.assertIn("WAITING", resume.run(self.root, "offline"))
            self.assertEqual(self.board.subs, {"t_6"})

    def test_untrusted_completion_and_dependency_change(self):
        self.through(2)
        detail = self.board.details["t_5"]
        for change in (dict(events=[]), dict(parents=["t_1"]), dict(runs=[])):
            with patch.dict(detail, change), self.assertRaises(resume.Blocked):
                self.scan()
        for change in (dict(reviewed_run_ref="old"), dict(output={"passed": True}), dict(stage="development")):
            with patch.dict(detail["runs"][0]["metadata"], change), self.assertRaises(resume.Blocked):
                self.scan()
        for self.bad in ("freeze", "tdd-start", "developer-replay", "handoff", "permissions", "profile"):
            with self.assertRaisesRegex(resume.Blocked, self.bad):
                self.scan()
        self.assertEqual(len(self.board.cards()), 5)

    def test_paused_s1r_and_directory_collisions(self):
        self.policy["delivery"]["rounds"].append("S5")
        with self.assertRaisesRegex(resume.Blocked, "轮次"):
            self.scan()
        self.policy["delivery"]["rounds"].pop()
        roles = self.policy["roles"]
        with patch.dict(roles["developer"], workspace=roles["qa"]["workspace"]), self.assertRaises(resume.Blocked):
            self.scan()
        self.board.create("S1R parked", "", "developer", "", roles["developer"]["workspace"], None)
        for state in ("blocked", "ready", "done"):
            self.board.details["t_4"]["task"]["status"] = state
            with self.assertRaisesRegex(resume.Blocked, "禁止自动解锁"):
                self.scan()
        self.assertNotIn("t_4", self.board.subs)

    def test_create_readback_wrong_dir_no_reissue(self):
        create = self.board.create

        def wrong(*args):
            task = create(*args)
            task["workspace_path"] = str(self.root)
            return task

        with patch.object(self.board, "create", side_effect=wrong), self.assertRaises(resume.Blocked):
            self.scan()
        with self.assertRaises(resume.Blocked):
            self.scan()
        self.assertEqual(len(self.board.cards()), 4)
