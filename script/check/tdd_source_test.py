"""Isolated Git integration tests. No network, real cards or project changes."""
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch

import d1_regression_test as fixtures
from d1_regression_test import ENV, ROOT, digest

TEST = "script/test/contract.test.mjs"
FEATURE = "feat/s2-04-contract"
BRANCH = "test/s2-03-contract"
CASE = "TC01"
ASSERTION = "expected nine nodes but received one"


class SourceTests(unittest.TestCase):
    git = fixtures.GateTests.git
    write = fixtures.GateTests.write
    commit = fixtures.GateTests.commit

    def setUp(self):
        temp = tempfile.TemporaryDirectory(prefix="qa-source-")
        self.addCleanup(temp.cleanup)
        self.tmp = Path(temp.name)
        self.repo = self.tmp / "repo"
        self.repo.mkdir()
        protocols = patch.dict(ENV, GIT_ALLOW_PROTOCOL="file")
        protocols.start()
        self.addCleanup(protocols.stop)
        self.git("init", "-q", "-b", "main")
        # A separate bare origin prevents local test refs from counting as remote proof.
        self.origin = self.tmp / "origin.git"
        self.git("init", "--bare", "-q", str(self.origin))
        url = "https://github.com/xxxxdxc/RuanCe_Zhaoxiaoq.git"
        self.git("config", f"url.{self.origin.as_uri()}.insteadOf", url)
        self.git("remote", "add", "origin", url)
        self.write(self.origin / "objects/info/alternates", (self.repo / ".git/objects").as_posix() + "\n")
        self.write("deliverable/app", "old")
        self.baseline = self.commit("product baseline")
        self.write("docs/README.md", "governance")
        self.base = self.commit("main advanced")
        self.git("--git-dir", str(self.origin), "update-ref", "refs/heads/main", self.base)
        self.git("switch", "-qc", BRANCH, self.baseline)
        self.write(TEST, "test\n")
        self.test = self.commit("QA contract")
        self.manifest = dict(test_sha=self.test, reference_version="v1", test_ids=[CASE],
                             files=[dict(path=TEST, digest=digest(b"test\n"))],
                             discovery_command="list", run_command="run all")
        url = "https://github.com/xxxxdxc/RuanCe_Zhaoxiaoq/commit/" + self.test
        self.card = dict(requirement="PBI-1", criteria=["AC01"], test_case=CASE, producer="qa",
                         receiver="developer", baseline_sha=self.baseline, test_sha=self.test,
                         environment="isolated", reproduce="run test", observed=f"断言原文「{ASSERTION}」", evidence=url,
                         next_action="implement", return_to=None, artifacts=[dict(type="test_commit", url=url)],
                         recheck=dict(by="developer", conclusion="accepted", at="2026-01-01T00:00:00Z",
                                      note="replayed"))
        self.xml = ('<testsuite><properties><property name="run_id" value="qa-run"/>'
                    f'<property name="test_sha" value="{self.test}"/>'
                    f'<property name="baseline_sha" value="{self.baseline}"/>'
                    '<property name="reproduce" value="run test"/></properties>'
                    f'<testcase name="{CASE}"><failure type="AssertionError" message="{ASSERTION}"/>'
                    '</testcase></testsuite>')
        self.replay = self.write(self.tmp / "replay.xml", self.xml.replace("qa-run", "dev-run"))
        self.evidence()

    def evidence(self, branch=BRANCH):
        self.git("switch", "-qC", branch, self.test)
        folder = "sprints/S2/runs/S2-003/"
        self.write("sprints/S2/freeze-s2-003-contract.json", json.dumps(self.manifest))
        self.write(folder + "red.json", json.dumps(self.card))
        self.write(folder + "red.xml", self.xml)
        self.tip = self.commit("QA evidence")
        self.git("--git-dir", str(self.origin), "update-ref", "refs/heads/" + branch, self.tip)
        self.source = [branch, self.baseline, self.test, self.tip]
        self.git("switch", "-qC", FEATURE, self.test)

    def implement(self):
        self.write("deliverable/app", "new")
        self.write("deliverable/core/src/test/java/NewTest.java", "unit")
        return self.commit("implementation\n\nQA-Freeze: " + " ".join(self.source))

    def run_args(self, test, head):
        self.manifest["test_sha"] = test
        self.write(self.tmp / "freeze.json", json.dumps(self.manifest))
        record = dict(run_id="fixture", tested_sha=head, base_sha=test, test_sha=test,
                      reference_version="v1", manifest_digest=digest(json.dumps(self.manifest).encode()),
                      results_digest=digest(self.write(self.tmp / "results.json",
                                                       json.dumps(dict(executed=[CASE], skipped=[]))).read_bytes()),
                      log_digest=digest(self.write(self.tmp / "run.log", "run TC01").read_bytes()))
        self.write(self.tmp / "run.json", json.dumps(record))
        return ["--results", self.tmp / "results.json", "--run-record", self.tmp / "run.json",
                "--run-log", self.tmp / "run.log"]

    def check(self, stage, expected, *extra, head_ref=FEATURE, base_ref="main"):
        args = ["--base", self.base]
        if stage == "start":
            args += ["--source", *self.source]
        else:
            args += ["--head", self.git("rev-parse", "HEAD"), "--head-ref", head_ref, "--base-ref", base_ref]
        if stage != "source":
            args += ["--replay", self.replay]
        result = subprocess.run([sys.executable, "-B", ROOT / "script/check/tdd_source.py", stage, *args, *extra],
                                cwd=self.repo, env=ENV, capture_output=True, encoding="utf-8")
        output = result.stdout + result.stderr
        self.assertEqual(result.returncode, 0 if expected in ("OK", "N/A") else 1, output)
        self.assertIn(expected, output)

    def test_real_source_and_separate_pr_base(self):
        self.check("start", "OK")
        head = self.implement()
        self.check("source", "OK")
        self.check("pr", "OK", *self.run_args(self.test, head))
        self.check("pr", "run-record")
        self.write(self.tmp / "run.log", "substituted")
        self.check("pr", "log_digest", "--results", self.tmp / "results.json",
                   "--run-record", self.tmp / "run.json", "--run-log", self.tmp / "run.log")

    def test_cherry_pick_even_with_relabelled_local_manifest(self):
        self.git("switch", "-qC", FEATURE, self.base)
        self.git("cherry-pick", self.test)
        copy = self.git("rev-parse", "HEAD")
        self.assertNotEqual(self.test, copy)
        self.assertEqual(self.git("diff", self.test, copy, "--", TEST), "")
        head = self.implement()
        args = self.run_args(copy, head)
        # Existing freeze verifies the supplied identity, but cannot establish its QA origin.
        subprocess.run([sys.executable, ROOT / "script/check/freeze.py", "--base", copy,
                        "--manifest", self.tmp / "freeze.json", *args], env=ENV, cwd=self.repo, check=True)
        print("Reproduced: standalone freeze accepted the local copy", flush=True)
        self.check("pr", "test_sha", *args)
        self.git("merge", "--no-ff", "-qm", "late merge\n\nQA-Freeze: " + " ".join(self.source), self.test)
        self.check("source", "test_sha")
        self.source[2] = copy
        self.check("start", "test_sha")

    def test_wrong_ref_and_unrelated_changes(self):
        self.git("switch", "-qC", "docs", self.base)
        self.write("script/check/fixture.py", "fixture")
        self.commit("governance")
        self.check("source", "N/A", head_ref="docs")
        self.write("script/simulation/simulate.py", "product")
        self.commit("mixed")
        self.check("source", "feat/", head_ref="docs")
        self.check("source", "QA-Freeze")
        self.check("source", "main", base_ref="setup/d1-foundation")

    def test_wrong_branch_and_shallow_history(self):
        self.source[0] += "-r2"
        self.git("branch", self.source[0], self.tip)
        self.check("start", "origin")
        self.source[0] = BRANCH
        self.git("clone", "-q", "--depth=1", "--branch", BRANCH, self.origin.as_uri(), str(self.tmp / "shallow"))
        self.repo = self.tmp / "shallow"
        self.check("start", "shallow")

    def test_tampered_frozen_and_missing_replay(self):
        self.write(self.replay, self.xml)
        self.check("start", "独立复跑")
        self.replay.unlink()
        self.check("start", "replay")
        self.write(TEST, "weak")
        self.implement()
        self.check("source", TEST)
        self.write(TEST, "test\n")
        self.commit("restore\n\nQA-Freeze: " + " ".join(self.source))
        self.check("source", TEST)

    def test_environment_and_stale_evidence(self):
        self.write(self.replay, self.xml.replace("AssertionError", "ConnectionError"))
        self.check("start", "DevOps")
        self.write(self.replay, self.xml.replace(self.test, self.base))
        self.check("start", "RED")
        self.card["observed"] = "Connection refused"
        self.xml = self.xml.replace(ASSERTION, self.card["observed"])
        self.evidence(BRANCH + "-env")
        self.implement()
        self.check("source", "DevOps")

    def test_returned_or_mismatched_card(self):
        self.card.update(return_to="qa")
        self.card["recheck"]["conclusion"] = "returned"
        self.evidence(BRANCH + "-returned")
        self.implement()
        self.check("source", "RED")
        self.card.update(return_to=None, baseline_sha=self.base)
        self.card["recheck"]["conclusion"] = "accepted"
        self.evidence(BRANCH + "-mismatch")
        self.implement()
        self.check("source", "RED")


if __name__ == "__main__":
    unittest.main()
