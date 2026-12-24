from concurrent.futures import ThreadPoolExecutor
import copy
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

import resume


class Board:
    """Offline stand-in for the v1.0.8 list/show JSON. Create has no dedup."""
    def __init__(self):
        self.details = {}
        self.subs = set()

    def cards(self):
        return [detail["task"].copy() for detail in self.details.values()]

    def show(self, card_id):
        return copy.deepcopy(self.details[card_id])

    def create(self, title, key, role, body, workspace, parent):
        card_id = f"t_{len(self.details) + 1:x}"
        self.details[card_id] = {
            "task": {"id": card_id, "title": title, "assignee": role, "body": body,
                     "status": "ready", "workspace_kind": "dir", "workspace_path": workspace},
            "parents": [parent] if parent else [], "runs": [], "events": [],
        }
        return self.details[card_id]["task"]

    def subscribe(self, card_id, wake):
        self.subs.add(card_id)


class Recovery(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        self.root = Path(temporary.name)
        self.evidence = self.root / "evidence"
        self.evidence.mkdir()
        self.board = Board()
        sha = "a" * 40
        rules_sha = "b" * 40
        roles = {}
        for stage in resume.STAGES:
            workspace = self.root / stage
            workspace.mkdir()
            roles[stage] = {"assignee": stage, "workspace": str(workspace)}
        self.policy = {
            "board": "fixture", "baseline_sha": sha, "goal": {"id": "GOAL-001", "revision": 2},
            "rules": {"leader": "test-leader", "approval_source": "test-authority",
                      "rules_version": "test-version", "rules_sha": rules_sha},
            "roles": roles, "wake": {"profile": "sm"},
        }
        approval = {
            "by": "test-leader", "source": "test-authority", "sprint": "S1",
            "baseline_sha": sha, "rules_version": "test-version", "rules_sha": rules_sha,
        }
        self.readback = {
            "start_approval": {**approval, "ref": "fixture/start", "board": "fixture",
                               "scope": "formal-sprint-start", "decision": "approved"},
            "d1": {**approval, "ref": "fixture/d1", "scope": "s1-start-d1-prerequisite", "decision": "waived"},
        }

    def scan(self):
        return resume.reconcile(self.board, self.policy, self.readback, self.evidence)

    def finish(self, card_id, **updates):
        detail = self.board.details[card_id]
        detail["task"]["status"] = "done"
        run_id = len(detail["runs"]) + int(card_id[2:], 16)
        role = detail["task"]["assignee"]
        metadata = {"role": role, "sha": self.policy["baseline_sha"], "decision": "passed",
                    "evidence_ref": f"report/{role}", **updates}
        detail["runs"].append({"id": run_id, "profile": role, "outcome": "completed", "metadata": metadata})
        detail["events"].append({"kind": "completed", "run_id": run_id})
        (self.evidence / f"{card_id}.json").write_text(json.dumps({
            **metadata, "card_id": card_id, "run_id": run_id, "assignee": role, "board": "fixture",
        }), encoding="utf-8")

    def test_concurrent_replay_and_restart_without_wake(self):
        for name, data in [("policy", self.policy), ("approval-readback", self.readback)]:
            (self.root / f"{name}.json").write_text(json.dumps(data), encoding="utf-8")
        with patch.object(resume, "Hermes", return_value=self.board), patch.object(resume, "verify_checkout"):
            with ThreadPoolExecutor(2) as workers:
                results = list(workers.map(lambda _: resume.run(self.root, "offline"), range(2)))
            self.assertEqual(sorted(results), ["CREATED devops t_1", "WAITING devops t_1 (ready)"])
            self.board.subs.clear()  # Subscription lost before its first delivery.
            self.assertEqual(resume.run(self.root, "offline"), "WAITING devops t_1 (ready)")
            self.assertIn("t_1", self.board.subs)
            self.finish("t_1")
            self.assertEqual(resume.run(self.root, "offline"), "CREATED qa t_2")
            self.finish("t_2", reviewed_run_ref="kanban:fixture/t_1/runs/1")
            self.assertEqual(resume.run(self.root, "offline"), "CREATED architect t_3")
            self.assertEqual(resume.run(self.root, "offline"), "WAITING architect t_3 (ready)")
            self.assertEqual(self.board.show("t_3")["parents"], ["t_2"])
            self.assertEqual(len(self.board.cards()), 3)

    def test_create_response_lost_reuses_persisted_card(self):
        create = self.board.create

        def lost_response(*args):
            create(*args)
            raise TimeoutError("response lost")

        with patch.object(self.board, "create", side_effect=lost_response):
            with self.assertRaisesRegex(TimeoutError, "response lost"):
                self.scan()
        self.assertEqual(self.scan(), "WAITING devops t_1 (ready)")
        self.assertEqual(len(self.board.cards()), 1)

    def test_unmanaged_live_architect_card_blocks(self):
        self.board.create("unknown earlier task", "", "architect", "", self.root / "architect", None)
        self.board.details["t_1"]["task"]["status"] = "running"
        with self.assertRaisesRegex(resume.Blocked, "已有卡 t_1"):
            self.scan()
        self.assertEqual(len(self.board.cards()), 1)

    def test_duplicate_and_archived_original_block(self):
        self.scan()
        original = self.board.show("t_1")
        duplicate = copy.deepcopy(original)
        duplicate["task"]["id"] = "t_f"
        self.board.details["t_f"] = duplicate
        with self.assertRaisesRegex(resume.Blocked, "重复原卡"):
            self.scan()
        del self.board.details["t_f"]
        self.board.details["t_1"]["task"]["status"] = "archived"
        with self.assertRaisesRegex(resume.Blocked, "archived"):
            self.scan()
        self.assertEqual(len(self.board.cards()), 1)

    def test_waiver_alone_cannot_start(self):
        self.readback["start_approval"]["ref"] = ""
        with self.assertRaisesRegex(resume.Blocked, "formal start evidence"):
            self.scan()
        self.assertEqual(self.board.cards(), [])

    def test_wrong_sha_blocks_qa(self):
        self.scan()
        self.finish("t_1", sha="d" * 40)
        with self.assertRaisesRegex(resume.Blocked, "DevOps baseline"):
            self.scan()
        self.assertEqual(len(self.board.cards()), 1)

    def test_wrong_devops_run_and_failed_qa_block_architect(self):
        self.scan()
        self.finish("t_1")
        self.scan()
        for reviewed_run_ref, decision in [("wrong", "passed"), ("kanban:fixture/t_1/runs/1", "failed")]:
            self.finish("t_2", reviewed_run_ref=reviewed_run_ref, decision=decision)
            with self.assertRaisesRegex(resume.Blocked, "independent QA"):
                self.scan()
            self.assertEqual(len(self.board.cards()), 2)

    def test_done_without_latest_completed_event_cannot_advance(self):
        self.scan()
        self.finish("t_1")
        self.board.details["t_1"]["events"].clear()
        with self.assertRaisesRegex(resume.Blocked, "完成事件"):
            self.scan()
        self.assertEqual(len(self.board.cards()), 1)

    def test_architect_ready_exit_requires_maintenance_review(self):
        self.scan()
        self.finish("t_1")
        self.scan()
        self.finish("t_2", reviewed_run_ref="kanban:fixture/t_1/runs/1")
        self.scan()
        self.finish("t_3")
        self.assertIn("PROPOSAL_REVIEW t_3", self.scan())
        self.assertEqual(len(self.board.cards()), 3)
