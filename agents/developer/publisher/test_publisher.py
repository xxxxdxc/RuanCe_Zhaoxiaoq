from pathlib import Path
import sys
import tempfile
import threading
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parent))
import agent
import github_app
import publisher
from contract import decode, encode, digest
from loopback import Fixture, Loopback, QA, DEV, TEST, BOT, commit, git, put

ROOT = Path(__file__).resolve().parents[3]
sys.path.extend(str(ROOT / d) for d in ("agents/scrum-master/evidence-reader",
                                        "agents/scrum-master/s1", "script/governance"))
import reader_sources
import delivery


class Publishing(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory(prefix="sc-publisher-")
        self.addCleanup(temp.cleanup)
        self.f = Fixture(Path(temp.name))
        self.h = self.f.host
        self.server = Loopback(self.f)
        self.addCleanup(self.server.close)

    def tearDown(self):
        self.assertEqual(self.server.errors, [])
        self.assertFalse(self.server.tokens)
        for p in self.h.state.glob("*db*"):
            data = p.read_bytes()
            self.assertFalse(any(s in data for s in self.server.secrets))

    def call(self, job, op="submit", who=None):
        result = publisher.dispatch(self.h, who or job["sid"], dict(op=op, id=job["id"]))
        self.assertFalse(any(s in encode(result) for s in self.server.secrets))
        return result

    def freeze(self):
        job, _ = self.f.job("freeze", "qa-one")
        result = self.call(job)
        self.assertEqual(result["state"], "frozen", result)
        self.assertEqual(self.f.ref(QA), self.f.tip)
        return job

    def test_chain(self):
        self.freeze()
        start, files = self.f.job("start", "dev-start")
        reply = self.call(start, "start")
        self.assertEqual(reply["state"], "verified", reply)
        put(self.f.tmp, "offline.pack", files["objects.pack"])
        work = self.f.tmp / "dev"
        agent.start(reply, self.f.tmp / "offline.pack", work)
        self.assertEqual(git(work, "rev-parse", "HEAD").decode().strip(), self.f.test)
        self.assertEqual(git(work, "branch", "--show-current").decode().strip(), DEV)
        job, _ = self.f.job("develop", "dev-one")
        result = self.call(job)
        self.assertEqual(result.get("output"), dict(pr=7, base_sha=self.f.base, head_sha=self.f.head), result)
        self.assertEqual(result["ci"], {"test": "success"})
        ctx = dict(plan=dict(base_sha=self.f.base), scope=dict(task_id=job["task"]), sprint="S2")
        delivery.bind(ctx, "development", result)
        with github_app.session(self.h.cfg["github"], self.h.pem(), None, lambda: None) as gh:
            reader = reader_sources.GitHub.__new__(reader_sources.GitHub)
            reader.cfg, reader.get, reader.main = self.h.cfg["reader"], gh.get, gh.ref("main")
            self.assertEqual(reader.pull(ctx["pr"])["user"]["id"], result["developer_id"])
            reader.cfg = dict(reader.cfg, developer_id=123)
            with self.assertRaises(ValueError):
                reader.pull(ctx["pr"])
        git(work, "switch", "--detach", "-q", self.f.base)
        git(work, "index-pack", "--stdin", data=self.h.read("observer", "dev-one", "objects.pack"))
        git(work, "merge", "-q", "--no-ff", "-m", "test integration", self.f.head)
        tested = git(work, "rev-parse", "HEAD").decode().strip()
        review = dict(ctx["pr"], tested_sha=tested, tested_tree=git(work, "rev-parse", "HEAD^{tree}").decode().strip(),
                      plan_sha256=digest(b"fixture"))
        delivery.bind(ctx, "review", dict(output=review, evidence_ref="test"))
        candidate = dict(ctx["pr"], sprint="S2", tested_sha=tested, build_id="S2-B1-"+tested[:7],
                         artifact_hash=digest(b"artifact"))
        delivery.bind(ctx, "build", dict(output=dict(candidate=candidate)))
        self.assertEqual(ctx["candidate"], candidate)
        self.assertEqual(self.call(job), result)
        old = self.f.head
        self.f.implement(b"fix", initial=False)
        job, _ = self.f.job("develop", "dev-two", old, digest(encode(self.server.pr)))
        result = self.call(job)
        self.assertEqual(result["state"], "published", result)
        self.assertEqual(self.f.ref(DEV), self.f.head)
        self.assertEqual(self.server.writes, ["push", "push", "POST", "push", "PATCH"])
        self.assertEqual(self.f.ref("main"), self.f.base)

    def test_power_and_caller(self):
        job, files = self.f.job("freeze", "blocked")
        self.assertEqual(self.call(job, who=self.h.ids["developer"])["reason"], "wrong_caller")
        self.assertEqual(self.call(job, "merge")["reason"], "operation")
        self.assertEqual(publisher.dispatch(self.h, job["sid"], dict(id="blocked", op="submit", role="qa"))
                         ["reason"], "operation")
        self.h.stopped = True
        self.assertEqual(self.call(job)["state"], "blocked")
        self.h.stopped = False
        ticket = ("leader", "blocked.json")
        approval = self.h.records.pop(ticket)
        self.assertEqual(self.call(job)["state"], "blocked")
        self.h.records[ticket] = encode(dict(decode(approval), expires=1))
        self.assertEqual(self.call(job)["reason"], "approval")
        self.h.records[ticket] = approval
        self.h.records["dispatcher", "blocked.json"] = encode(dict(job, requirement="PBI-2"))
        self.assertEqual(self.call(job)["reason"], "approval")
        self.h.grant(job, files)
        self.h.records["observer", "blocked", "replay.xml"] = b"changed"
        self.assertEqual(self.call(job)["reason"], "evidence")
        self.h.cfg["enabled"] = False
        self.assertEqual(self.call(job)["reason"], "disabled")
        self.h.cfg["enabled"] = True
        self.h.cfg["reader"]["developer_id"] = 7
        self.assertEqual(self.call(job)["reason"], "reader_identity")
        del self.h.cfg["github"]
        self.assertEqual(self.call(job)["state"], "blocked")
        self.assertEqual(self.server.secrets, [])

    def test_new_revision_and_no_overwrite(self):
        self.freeze()
        job, _ = self.f.job("freeze", "try-again")
        self.assertEqual(self.call(job)["reason"], "unexpected_ref")
        original = self.f.tip
        git(self.f.repo, "switch", "--detach", "-q", self.f.base)
        put(self.f.repo, TEST, b"corrected\n")
        self.f.test = commit(self.f.repo, "correct tests")
        self.f.freeze(QA+"-r2")
        job, _ = self.f.job("freeze", "revision-two")
        result = self.call(job)
        self.assertEqual(result["state"], "frozen", result)
        self.assertEqual(self.f.ref(QA), original)
        self.assertEqual(self.f.ref(QA+"-r2"), self.f.tip)

    def test_pr27_wrong_parent_and_pr28_wrong_source(self):
        # Synthetic provenance failures, no reads of historical PR content.
        git(self.f.repo, "switch", "--detach", "-q", self.f.base)
        put(self.f.repo, TEST, b"test\n")
        commit(self.f.repo, "same tests on unrelated commit")
        self.f.implement(initial=False)
        job, _ = self.f.job("develop", "copy-tests")
        self.assertEqual(self.call(job)["reason"], "gate")
        git(self.f.repo, "merge", "--no-ff", "-q", "-m", "late\n\nQA-Freeze: " + " ".join(self.f.source),
            self.f.test)
        self.f.head = git(self.f.repo, "rev-parse", "HEAD").decode().strip()
        job, _ = self.f.job("develop", "late-merge")
        self.assertEqual(self.call(job)["reason"], "gate")
        put(self.f.repo, "docs/late", b"unrelated")
        self.f.tip = commit(self.f.repo, "not the direct child")
        self.f.source[-1] = self.f.tip
        job, _ = self.f.job("freeze", "bad-parent")
        self.assertEqual(self.call(job)["reason"], "gate")
        self.f.freeze()
        self.f.implement(trailer=False)
        job, _ = self.f.job("develop", "missing-trailer")
        self.assertEqual(self.call(job)["reason"], "gate")
        self.f.implement()
        self.f.source[0] = QA + "-other"
        job, _ = self.f.job("develop", "wrong-source")
        self.assertEqual(self.call(job)["reason"], "gate")
        self.assertEqual(self.server.writes, [])

    def test_red_and_scope(self):
        job, files = self.f.job("freeze", "bad-replay")
        self.h.grant(job, dict(files, **{"replay.xml": self.f.xml}))
        self.assertEqual(self.call(job)["reason"], "gate")
        self.f.freeze(assertion="Connection refused")
        job, _ = self.f.job("freeze", "env-error")
        self.assertEqual(self.call(job)["reason"], "gate")
        self.f.freeze()
        job, files = self.f.job("develop", "bad-scope")
        job["allow"] = ["tests/data"]
        self.h.grant(job, files)
        self.assertEqual(self.call(job)["reason"], "gate")
        self.assertEqual(self.server.writes, [])

    def test_architecture_and_frozen(self):
        illegal = "deliverable/core/src/app/src/main/java/com/sconnect/server/service/simulation/LoadScenarioService.java"
        source = Path(__file__).resolve().parents[3] / "script/check/fixtures/architecture/arch01/fail"
        put(self.f.repo, illegal, next(source.rglob("LoadScenarioService.java")).read_bytes())
        self.f.implement(b"late", initial=False)
        job, files = self.f.job("develop", "bad-arch")
        job["allow"].append(illegal)
        self.h.grant(job, files)
        self.assertEqual(self.call(job)["reason"], "gate")
        git(self.f.repo, "switch", "--detach", "-q", self.f.test)
        put(self.f.repo, TEST, b"weaken")
        self.f.implement(initial=False)
        job, files = self.f.job("develop", "frozen")
        job["allow"].append(TEST)
        self.h.grant(job, files)
        self.assertEqual(self.call(job)["reason"], "gate")
        self.assertEqual(self.server.writes, [])

    def test_branch_bot_base_and_duplicate(self):
        job, files = self.f.job("freeze", "wrong-branch")
        for branch in ("main", DEV, "test/../../escape", "refs/tags/a"):
            self.h.grant(dict(job, branch=branch), files)
            self.assertEqual(self.call(job)["state"], "blocked")
        self.h.grant(job, files)
        self.server.bot = dict(BOT, id=99)
        self.assertEqual(self.call(job)["reason"], "bot")
        self.server.bot = BOT
        self.freeze()
        job, _ = self.f.job("develop", "wrong-base")
        self.f.ref("main", self.f.test)
        self.assertEqual(self.call(job)["reason"], "base_changed")
        self.f.ref("main", self.f.base)
        self.server.duplicate = True
        self.assertEqual(self.call(job)["reason"], "duplicate")
        self.assertEqual(self.server.writes, ["push"])

    def test_lost_responses_reconcile_read_only(self):
        job, _ = self.f.job("freeze", "lose-push")
        self.server.fail = "POST " + github_app.GIT + "git-receive-pack"
        self.assertEqual(self.call(job), dict(state="unconfirmed", phase="push_unknown"))
        self.assertEqual(self.call(job, "status")["state"], "frozen")
        job, _ = self.f.job("develop", "lose-pr")
        self.server.fail = "POST " + github_app.ROOT + "/pulls"
        self.assertEqual(self.call(job), dict(state="unconfirmed", phase="pr_unknown"))
        self.server.ci_app = 99
        self.assertEqual(self.call(job, "status")["state"], "unconfirmed")
        self.server.ci_app = 6
        self.assertEqual(self.call(job, "status")["state"], "published")
        self.assertEqual(self.server.writes, ["push", "push", "POST"])

    def test_concurrent_and_unknown_no_replay(self):
        job, _ = self.f.job("freeze", "unknown")
        entered, resume = threading.Event(), threading.Event()
        result = []

        def timeout(*args):
            entered.set()
            resume.wait(10)
            raise TimeoutError

        with patch.object(github_app.Github, "push", timeout):
            other = threading.Thread(target=lambda: result.append(self.call(job)))
            other.start()
            try:
                self.assertTrue(entered.wait(90))
                self.assertEqual(self.call(job)["state"], "blocked")
            finally:
                resume.set()
                other.join()
        self.assertEqual(result, [dict(state="unconfirmed", phase="push_unknown")])
        self.assertEqual(self.call(job), result[0])
        self.assertEqual(self.server.writes, [])

    def test_revoked_immediately_before_write(self):
        job, _ = self.f.job("freeze", "withdraw")
        real = github_app.Github.advertise

        def revoke(gh, j):
            real(gh, j)
            self.h.stopped = True
        with patch.object(github_app.Github, "advertise", revoke):
            self.assertEqual(self.call(job)["state"], "blocked")
        self.assertEqual(self.server.writes, [])



if __name__ == "__main__":
    unittest.main()
