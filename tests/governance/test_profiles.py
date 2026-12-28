"""Offline Profile drift and dispatch regressions. No Hermes installation required."""
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import time
import unittest
from unittest.mock import patch


ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "agents/scrum-master/s1"))
import resume


def write(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    data = json.dumps(value).encode()
    path.write_bytes(data)
    return hashlib.sha256(data).hexdigest()


class Profiles(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        base = Path(temp.name).resolve()
        self.repo, self.control = base / "repo", base / "control"
        self.repo.mkdir()
        self.git("init", "-q")
        shutil.copytree(ROOT / "script/governance", self.repo / "script/governance")
        permissions = json.loads((ROOT / "standards/permissions.yaml").read_bytes())
        write(self.repo / "standards/permissions.yaml", permissions)
        profiles = {}
        for role, policy in permissions["roles"].items():
            files = {}
            for path in ["SOUL.md", *(f"skills/skill-{n}/SKILL.md" for n in range(
                    {"scrum-master": 6, "developer": 2, "qa": 2}.get(role, 1)))]:
                files[path] = write(self.repo / "agents" / role / path, [role, path])
                write(self.control / "loaded" / role / path, [role, path])
            profiles[role] = dict(profile=role, model="model-a", provider="provider-a",
                                  tools=["read", role], permissions=[*policy["writes"], "knowledge:write"],
                                  files=files)
        self.git("add", ".")
        self.git("commit", "-qm", "fixture")
        sha = self.git("rev-parse", "HEAD")
        self.policy = dict(board="offline", wake={"profile": "scrum-master"},
                           roles={r: {"assignee": r} for r in resume.STAGES},
                           rules=dict(rules_sha=sha, leader="human", approval_source="review",
                                      profile_approval_ref="review/1", profile_source="observer"))
        self.approved = dict(by="human", source="review", ref="review/1", decision="approved",
                             scope="profiles", rules_sha=sha, board="offline", profiles=profiles)
        self.live = dict(source="observer", ref="run/1", approval_ref="review/1", rules_sha=sha,
                         board="offline", expires_at=int(time.time()) + 300,
                         profiles=json.loads(json.dumps(profiles)))
        self.publish()

    def git(self, *args, cwd=None):
        return subprocess.check_output(
            ["git", "-c", "user.name=fixture", "-c", "user.email=fixture@example.invalid",
             "-c", "commit.gpgsign=false", "-c", "core.autocrlf=false", *args], cwd=cwd or self.repo
        ).decode().strip()

    def publish(self):
        self.policy["rules"]["profile_approval_sha256"] = write(
            self.control / "profile-approval.json", self.approved)
        write(self.control / "policy.json", self.policy)
        digest = write(self.control / "profile-runtime.json", self.live)
        write(self.control / "approval-readback.json",
              {"profiles": {"ref": "run/1", "sha256": digest, "knowledge_role": "qa"}})

    def scan(self, *args, ok=False):
        result = subprocess.run([sys.executable, "-I", "-B", "script/governance/profile_gate.py",
                                 "--control-dir", str(self.control), *args], cwd=self.repo,
                                capture_output=True, encoding="utf-8")
        self.assertEqual(result.returncode, 0 if ok else 1, result)
        self.assertIn("PROFILE_MATCH" if ok else "PROFILE_BLOCKED", result.stdout)
        self.assertNotIn(str(self.control), result.stdout + result.stderr)
        return result.stdout

    def test_dispatch_without_evidence(self):
        snapshot = self.control / "card.json"
        write(snapshot, dict(kind="design", role="architect", allowed=True, dependencies_ready=True,
                             evidence_ref="fixture", lookup_complete=True, lookup_ref="fixture",
                             matching_card_ids=[], profiles_passed=True))
        result = subprocess.run(["pwsh", "-NoProfile", "-File", str(resume.CHECK), "-Gate",
                                 "dispatch", "-Snapshot", str(snapshot)], capture_output=True)
        self.assertIn(b"BLOCKED:", result.stdout)
        self.assertNotEqual(result.returncode, 0)

    def test_resume_before_board(self):
        (self.control / "profile-runtime.json").unlink()
        with patch.object(resume, "CHECK", self.repo / "agents/scrum-master/checks/check.ps1"), \
                patch.object(resume, "Hermes") as board, patch.object(resume, "reconcile") as advance:
            with self.assertRaisesRegex(resume.Blocked, "Profile"):
                resume.run(self.control, "offline")
            board.assert_not_called()
            self.publish()
            resume.run(self.control, "offline")
            advance.assert_called_once()

    def test_five_profiles_and_seven_of_twelve(self):
        self.scan(ok=True)
        changed = []
        for role, count in [("scrum-master", 4), ("developer", 1), ("qa", 1), ("devops", 1)]:
            for n in range(count):
                path = f"{role}/skills/skill-{n}/SKILL.md"
                write(self.control / "loaded" / path, "drift")
                changed.append(path)
        output = self.scan()
        for path in changed:
            self.assertIn(path, output)

    def test_runtime_drift(self):
        for key, value in [("model", "model-b"), ("provider", "provider-b"), ("profile", "qa"),
                           ("tools", ["admin"]), ("permissions", ["approve-rules"]), ("files", {})]:
            with self.subTest(key=key):
                with patch.dict(self.live["profiles"]["developer"], {key: value}):
                    self.publish()
                    self.scan()
        self.live["profiles"].pop("architect")
        self.publish()
        self.scan()

    def test_untrusted_or_stale(self):
        for record, key, value in [(self.approved, "by", "developer"), (self.approved, "ref", "proposal"),
                                   (self.approved, "decision", "revoked"), (self.live, "expires_at", 1),
                                   (self.live, "source", "qa"), (self.live, "ref", "old"),
                                   (self.policy["wake"], "profile", "qa"),
                                   (self.policy["roles"]["qa"], "assignee", "developer")]:
            with self.subTest(key=key), patch.dict(record, {key: value}):
                self.publish()
                self.scan()
        self.publish()
        for name in ["profile-approval", "profile-runtime"]:
            with (self.control / f"{name}.json").open("ab") as file:
                file.write(b" ")
            self.scan()
            self.publish()

    def test_loaded_files_and_rules(self):
        write(self.control / "loaded/qa/skills/unlisted/SKILL.md", "extra")
        self.scan()
        shutil.rmtree(self.control / "loaded/qa/skills/unlisted")
        write(self.control / "loaded/architect/SOUL.md", "drift")
        self.scan()
        write(self.control / "loaded/architect/SOUL.md", ["architect", "SOUL.md"])
        write(self.repo / "standards/permissions.yaml", {"approved": True})
        self.scan()

    def test_reapproved_model_and_forbidden_grant(self):
        self.live["profiles"]["qa"]["model"] = "model-b"
        self.publish()
        self.scan()
        self.policy["rules"]["profile_approval_ref"] = self.approved["ref"] = self.live["approval_ref"] = "review/2"
        self.approved["profiles"]["qa"]["model"] = "model-b"
        self.publish()
        self.scan(ok=True)
        for record in (self.approved, self.live):
            record["profiles"]["qa"]["permissions"].append("sign-acceptance")
        self.publish()
        self.scan()

    def test_traversal_and_linked_evidence(self):
        self.scan("--control-dir", str(self.control / "loaded/.."))
        soul = self.control / "loaded/qa/SOUL.md"
        soul.unlink()
        soul.hardlink_to(self.repo / "agents/qa/SOUL.md")
        self.scan()

    def test_redirected_directory(self):
        folder = self.control / "loaded/architect/skills"
        target = self.control / "redirect"
        folder.rename(target)
        if os.name == "nt":
            subprocess.run(["pwsh", "-NoProfile", "-Command",
                            "New-Item -ItemType Junction -Path $env:LINK -Target $env:DEST -ErrorAction Stop"],
                           env={**os.environ, "LINK": str(folder), "DEST": str(target)},
                           check=True, capture_output=True)
        else:
            folder.symlink_to(target, target_is_directory=True)
        self.assertIn("link or reparse point", self.scan())

    def test_knowledge_and_governance(self):
        tree = self.repo.parent / "knowledge"
        self.git("clone", "-q", "--no-hardlinks", ".", str(tree))
        root = tree / "agents/qa/knowledge"
        write(root / "cases/回放.md", {"decision": "approved", "model": "model-b"})
        args = ["--knowledge-role", "qa", "--worktree", str(tree)]
        self.scan(*args, ok=True)
        self.scan("--knowledge-role", "developer", "--worktree", str(tree))
        for path in ["agents/developer/knowledge/test.md", "agents/qa/knowledge/SKILL.md",
                     "SDP.md", ".github/workflows/rule.yml", "docs/lessons/lesson.md"]:
            write(tree / path, "proposal")
            self.scan(*args)
            (tree / path).unlink()
        for record in self.approved, self.live:
            record["profiles"]["qa"]["permissions"].append("lessons:propose")
        self.publish()
        write(tree / "docs/lessons/lesson.md", "proposal")
        self.git("add", ".", cwd=tree)
        self.git("commit", "-qm", "case", cwd=tree)
        self.scan(*args, ok=True)
        # Git link mode works even on Windows hosts without symlink privileges.
        path = "agents/qa/knowledge/cases/回放.md"
        blob = self.git("rev-parse", "HEAD:" + path, cwd=tree)
        self.git("update-index", "--cacheinfo", f"120000,{blob},{path}", cwd=tree)
        self.scan(*args)
        self.git("add", path, cwd=tree)
        write(tree / "agents/qa/SOUL.md", "replace")
        self.git("add", ".", cwd=tree)
        self.git("commit", "-qm", "unauthorized", cwd=tree)
        self.scan(*args)
