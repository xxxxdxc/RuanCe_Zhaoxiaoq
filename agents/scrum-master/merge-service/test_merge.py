"""Offline GitHub REST/GraphQL over 127.0.0.1. Creates no non-fixture refs."""
from contextlib import closing
from copy import deepcopy
from http.client import HTTPConnection
import json
import os
from pathlib import Path
import sqlite3
import sys
import time
import unittest
from unittest.mock import patch

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent / "evidence-reader"))
import test_chain
import test_reader
import test_protection
import reader_sources
import merge_service as sm
from test_reader import digest, encode, write, iso
import protection as policy


def setup_api(t):
    rules, detail = test_protection.guard()
    detail.update(bypass_actors=[], current_user_can_bypass="never", updated_at=iso(t.now-180))
    facts = {"reasons": []}
    policy.check_ruleset(rules, detail, dict.fromkeys(policy.CONTEXTS, 15368), facts)
    assert not facts["reasons"]
    acl = dict(type="update", parameters=dict(update_allows_fetch_and_merge=False))
    rules.append(policy.row_for(acl, 601))
    writer = dict(detail, id=601, rules=[acl], bypass_actors=[
        dict(actor_type="Integration", actor_id=90, bypass_mode="pull_request")])
    guard = dict(decision="approved", approved_at=iso(t.now-120), ref="review-1", updated_at=detail["updated_at"], version_id=73,
                 semantics_sha256=facts["semantics_sha256"],
                 writer=dict(id=601, updated_at=detail["updated_at"], version_id=89))
    cfg = t.cfg["github"]
    cfg.update(actor="sm[bot]", guard=guard, checks={})
    write(t.control / "main-guard.json", guard)
    t.pages[t.prefix].update(delete_branch_on_merge=False)
    t.pull.update(mergeable=True, auto_merge=None, mergeable_state="clean", merge_commit_sha=t.tested,
                  merged_at=None)
    t.ref(t.pull["head"]["ref"], t.head)
    t.pages.pop(t.prefix + policy.CLASSIC, None)
    t.pages[t.prefix + policy.RULES] = rules
    t.pages[t.prefix + policy.DETAIL] = detail
    t.pages[t.prefix + policy.DETAIL + policy.HISTORY] = [dict(version_id=73)]
    t.pages[t.prefix + policy.DETAIL + "/history/73"] = dict(version_id=73, state=deepcopy(detail))
    t.pages[t.prefix + "/rulesets/601/history/89"] = dict(version_id=89, state=deepcopy(writer))
    t.pages[t.prefix + "/rulesets/601"] = writer
    t.pages[t.prefix + "/rulesets/601" + policy.HISTORY] = [dict(version_id=89)]
    t.pages[t.prefix + "/git/commits/" + t.tested] = dict(
        sha=t.tested, tree=dict(sha=t.tree), parents=[dict(sha=t.fix.base), dict(sha=t.head)])
    jobs, runs = {}, []
    for i, name in enumerate(sorted(policy.CONTEXTS), 1):
        cfg["checks"][name] = dict(app_id=15368, association="head_sha", checkout="tested_sha",
                                    rules_version="v1", workflow="ci@v1")
        runs.append(dict(t.check, id=i, name=name, app=dict(id=15368)))
        jobs[name] = dict(t.job, github_check_id=i, checkout_sha=t.tested)
    t.pages[t.prefix + f"/commits/{t.head}/check-runs?filter=latest&per_page=100"] = dict(
        total_count=4, check_runs=runs)
    t.put("ci.json", jobs)
    t.install()
    t.publish()
    return dict(control=str(t.control), state_directory=str(t.control), github=cfg, delivery=t.delivery,
                app_slug="sm", enable_merge=False, qa_reviewer="qa", acceptance_reviewer="human",
                rules_sha=t.sha), jobs


class Merge(unittest.TestCase):
    def setUp(self):
        t = self.t = test_chain.Chain()
        self.addCleanup(t.doCleanups)
        t.setUp()
        self.enterContext(patch.object(reader_sources, "HTTPSConnection",
            lambda host, timeout: HTTPConnection("127.0.0.1", int(t.port), timeout=timeout)))
        self.cfg, self.jobs = setup_api(t)
        self.q = {k: t.c[k] for k in sm.FIELDS}
        self.sent, self.mode = [], "success"
        test = self

        def handle(handler):
            body = json.loads(handler.rfile.read(int(handler.headers["Content-Length"])))
            test.sent.append(body)
            if (handler.path != t.prefix + "/pulls/1/merge" or body != dict(sha=t.head, merge_method="merge")
                    or handler.headers["Authorization"] != "Bearer simulation" or test.mode == "reject"):
                handler.send_error(409)
                return
            git = t.fix.git
            git("update-ref", "refs/heads/main", t.fix.base)
            git("update-ref", "refs/heads/" + t.pull["head"]["ref"], t.head)
            main = t.fix.tmp / "main-merge"
            git("worktree", "add", "-q", str(main), "main")
            git("-C", str(main), "merge", "-qm", "approved", "--no-ff", body["sha"])
            commit = git("-C", str(main), "rev-parse", "HEAD")
            parents = git("show", "-s", "--format=%P", commit).split()
            tree = git("rev-parse", commit + "^{tree}")
            if test.mode == "bad-tree":
                tree = "0"*40
            if test.mode == "bad-parents":
                parents.reverse()
            t.ref("main", commit)
            t.ref(t.pull["head"]["ref"], git("rev-parse", "refs/heads/" + t.pull["head"]["ref"]))
            t.pull.update(state="closed", merged=True, merged_by=dict(login="sm[bot]", id=88),
                          merge_commit_sha=commit, merged_at=iso(time.time()))
            t.pages[t.prefix + "/git/commits/" + commit] = dict(sha=commit, tree=dict(sha=tree),
                                                                parents=[dict(sha=p) for p in parents])
            if test.mode != "lost":
                handler.send_response(200)
                handler.end_headers()
                handler.wfile.write(encode(dict(merged=True, sha="e"*40 if test.mode == "bad-reply" else commit)))

        self.enterContext(patch.object(test_reader.Handler, "do_PUT", handle, create=True))

    def run_merge(self):
        return sm.decide(self.cfg, self.q, "fixture", rehearsal_port=int(self.t.port))

    def test_guard(self):
        t = self.t
        gh = sm.GitHub(self.cfg["github"], t.control, installation_token="fixture")
        sm.guard(gh)
        pages = t.pages
        for target, change in [
            (gh.cfg["guard"], dict(approved_at=iso(t.now-200))),
            (pages[t.prefix + policy.DETAIL], dict(bypass_actors=[dict(actor_id=90)])),
            (pages[t.prefix + policy.DETAIL], dict(current_user_can_bypass="always")),
            (pages[t.prefix + policy.DETAIL + policy.HISTORY][0], dict(version_id=74)),
            (pages[t.prefix + policy.RULES][0], dict(extra=True)),
            (pages[t.prefix + "/rulesets/601"]["bypass_actors"][0], dict(actor_id=91)),
            (pages[t.prefix + "/rulesets/601"]["bypass_actors"][0], dict(bypass_mode="always")),
            (pages[t.prefix + policy.DETAIL]["rules"][2]["parameters"], dict(allowed_merge_methods=["squash"])),
            (pages, {t.prefix + policy.CLASSIC: 403}),
            (pages, {t.prefix + policy.RULES: []}),
            (pages, {t.prefix + policy.RULES: pages[t.prefix + policy.RULES][:-1]}),
            (pages[t.prefix], dict(delete_branch_on_merge=True)),
        ]:
            with self.subTest(change=change), patch.dict(target, change), self.assertRaises(ValueError):
                sm.guard(gh)
        write(t.control / "main-guard.json", dict(gh.cfg["guard"], decision="revoked"))
        with self.assertRaises(ValueError):
            sm.guard(gh)
        # An unchanged reissue needs an explicit new pin and current approval.
        pages[t.prefix + policy.DETAIL + policy.HISTORY][0]["version_id"] = 74
        pages[t.prefix + policy.DETAIL + "/history/74"] = dict(
            version_id=74, state=deepcopy(pages[t.prefix + policy.DETAIL]))
        gh.cfg["guard"].update(version_id=74, ref="review-2", approved_at=iso(t.now-5))
        write(t.control / "main-guard.json", gh.cfg["guard"])
        sm.guard(gh)

    def evidence(self):
        t = self.t
        return dict(snapshot=dict(integration=dict(tree_sha=t.tree), review=dict(github_review_id=4,
                    reviewer_ref="arch", at=iso(t.now-120)), pr_author="dev", original_acceptance_ref="dialogue/test",
                    merge_authorization_ref="order", **self.checks()), proofs={}, ci=self.jobs, end=t.now+150)

    def checks(self):
        return dict(required_checks=[dict(name=n, checkout="tested_sha", rules_version="v1") for n in self.jobs],
                    ci=[dict(r, name=n, result="success") for n, r in self.jobs.items()])

    def test_transport(self):
        with patch.object(sm, "fence"), patch.object(sm, "verify", side_effect=lambda *_: self.evidence()):
            self.assertEqual(sm.decide(self.cfg, self.q, "fixture")["status"], "verified_dry_run")
            self.assertFalse(self.sent)
            for mode in ("reject", "bad-tree", "bad-parents", "bad-reply", "lost", "success"):
                with self.subTest(mode=mode):
                    t = self.t
                    self.mode = mode
                    dest = t.control / mode
                    dest.mkdir()
                    self.cfg["state_directory"] = str(dest)
                    self.sent.clear()
                    main = t.fix.tmp / "main-merge"
                    with patch.dict(t.pages, {}), patch.dict(t.pull, {}):
                        result = self.run_merge()
                        self.assertEqual(result, self.run_merge())
                        self.assertEqual(self.sent, [dict(sha=t.head, merge_method="merge")])
                        self.assertEqual(result["status"], "merged" if mode in ("lost", "success") else "denied")
                        if main.exists():
                            t.fix.git("worktree", "remove", str(main))

    def test_no_authority(self):
        for cfg, q in [(dict(self.cfg, enable_merge=True), self.q),
                       (self.cfg, dict(self.q, actor="self")), (self.cfg, dict(self.q, pr=True)),
                       (self.cfg, dict(self.q, build_id="bad")), (self.cfg, dict(self.q, base_sha="f"*40))]:
            with self.assertRaises(ValueError):
                sm.decide(cfg, q, "fixture", rehearsal_port=int(self.t.port))
        with self.assertRaises(ValueError):
            sm.decide(self.cfg, self.q, "other", rehearsal_port=int(self.t.port))
        with self.assertRaises(FileNotFoundError):
            self.run_merge()
        with patch.dict(self.t.pull["user"], id=17), self.assertRaises(ValueError):
            self.run_merge()
        with patch.object(sm, "verify", side_effect=[self.evidence(), ValueError("withdrawn")]):
            with self.assertRaises(ValueError):
                self.run_merge()
        with closing(sqlite3.connect(self.t.control / "attempts.sqlite")) as db:
            db.execute("BEGIN IMMEDIATE")
            with self.assertRaises(sqlite3.OperationalError):
                self.run_merge()
        self.assertFalse(self.sent)

    def test_main_drift(self):
        def moved(*_):
            self.t.ref("main", "a"*40)
            return self.evidence()

        with patch.object(sm, "verify", side_effect=moved), self.assertRaises(ValueError):
            self.run_merge()
        self.assertFalse(self.sent)

    @unittest.skipUnless(hasattr(test_chain, "dialogue"), "requires item 10 dialogue Reader")
    def test_dialogue_reader(self):
        self.dialogue_case(False)

    @unittest.skipUnless(hasattr(test_chain, "dialogue"), "requires item 10 dialogue Reader")
    def test_dialogue_revocation(self):
        self.dialogue_case(True)

    def dialogue_case(self, withdraw):
        """Full item 10 executable, live QA fixture, real Git and ephemeral HTTP providers."""
        t, qa = self.t, test_chain.test_acceptance
        import psutil
        import subprocess
        from http.server import HTTPServer
        from threading import Thread
        from test_dialogue import answer

        t.ctx.update(plan=t.plan, red=t.red, development=t.dev, pr=t.pr, review=t.review,
                     review_ref="review", build_task=t.task, candidate=t.c, stage="retest")
        t.parent("retest", "qa")
        t.fix.run_args(t.fix.test, t.head)
        for src, dest in (("run.log", "green.log"), ("results.json", "results.json")):
            t.put(dest, (t.fix.tmp / src).read_bytes())
        green = json.loads((t.fix.tmp / "run.json").read_bytes())
        t.put("green.json", dict(green, role="developer", sha=t.head, exit_code=0,
                                 discovered=["TC01"], started=t.now-1, finished=t.now))
        for name in ("refactor", "architecture-lint"):
            t.log(name, "developer", t.head)
        api = self.enterContext(HTTPServer(("127.0.0.1", 0), qa.Handler))
        Thread(target=api.serve_forever, daemon=True).start()
        self.addCleanup(api.shutdown)
        web = self.enterContext(subprocess.Popen([sys.executable, "-B", qa.__file__, "--web", str(api.server_port)],
                                                 cwd=t.control, stdout=subprocess.PIPE))
        self.addCleanup(web.terminate)
        kernel = self.enterContext(subprocess.Popen([sys.executable, "-I", "-c", "input()"],
                                                    cwd=t.control, stdin=subprocess.PIPE))
        self.addCleanup(kernel.terminate)
        port = int(web.stdout.readline())
        server = qa.fixture_server(web, port)
        if server.pid != web.pid:
            self.addCleanup(server.terminate)
        processes = {}
        for role, pid in (("api", os.getpid()), ("web", server.pid), ("kernel", kernel.pid)):
            proc = psutil.Process(pid)
            path = Path(__file__).resolve() if role == "api" else t.control / role
            if role != "api":
                path.write_bytes(role.encode())
            processes[role] = dict(pid=pid, started_ms=round(proc.create_time()*1000),
                                   file=path.relative_to(Path(proc.cwd()).resolve()).as_posix(),
                                   digest=digest(path.read_bytes()))
        time.sleep(1.1)
        report = t.qa_report((port, api.server_port, processes))
        self.enterContext(patch.dict(os.environ, SC_ACCEPTANCE_DIR=str(t.build_dir),
                                     SC_ACCEPTANCE_PLAN_SHA256=t.index["approved_qa_plan"]))
        t.invitation()
        offer = test_chain.sm_chat.review(t.control)
        answer(t.control, offer, "验收通过")
        t.ctx.update(probe=offer["probe"], report_sha256=digest(encode(report)))
        t.index["dialogue_sha256"] = test_chain.dialogue.journal(
            t.control, "S2", t.cfg["dialogue"]["broker_sid"])[2]
        signed = t.verify(t.bind("acceptance"))
        record = signed["acceptance"]
        ref = t.ctx["acceptance_ref"] = signed["original_acceptance_ref"]
        review = t.pages[t.prefix + "/pulls/1/reviews?per_page=100"][0]
        t.now = int(time.time())
        actor = "sm[bot]"
        t.row("S2/merge", dict(candidate=t.c, actor=actor, decision="approved", ref="order",
                               acceptance_sha256=digest(encode(record)), report_sha256=t.ctx["report_sha256"],
                               rules_sha=t.sha))
        t.put("writer.json", dict(installation_id=91, exclusive=True, expected_head=t.head, base=t.fix.base,
                                  start=t.now-5, expires=t.now+250, authorization_ref="order"))
        snap = dict(kind="formal", target="main", current_pr=1, current_base=t.fix.base, current_head=t.head,
                    candidate=t.c, acceptance=record, original_acceptance_ref=ref, latest_record_id=record["record_id"],
                    expected_reviewer="human", observed_at=iso(t.now), candidate_at=iso(offer["start"]-1),
                    pr_author="dev", actor=actor, authorized_actor=actor, expected_architect="arch",
                    merge_authorization_ref="order", protected=True, base_locked=True, expected_head_enforced=True,
                    merge_method="merge", mergeable=True, unresolved_reviews=0, state="open",
                    test_branch=t.fix.source[0], test_sha=t.fix.test, test_ancestor=True, has_implementation=True,
                    source_ref="source", exclusive_writer_installation_id=91, exclusive_host_verified=True,
                    integration=dict(decision="passed", candidate=t.c, evidence_ref="integration", tree_sha=t.tree),
                    review=dict(decision="passed", role="architect", reviewer_ref="arch", head_sha=t.head,
                                evidence_ref="review", github_review_id=4, at=review["submitted_at"]),
                    qa=dict(candidate=t.c, reviewer_ref="qa", report_ref="retest", decision="passed", independent=True,
                            blocking_defects_open=0, smoke="passed", regression="passed", required_ac=["AC01"],
                            at=iso(offer["start"])), policy_ref="review-1", **self.checks())
        t.put("pre-merge.json", snap)
        t.bind("merge")
        self.assertFalse(self.sent)
        if not withdraw:
            self.assertEqual(self.run_merge()["status"], "merged")
            self.assertEqual(self.run_merge()["status"], "merged")
            self.assertEqual(len(self.sent), 1)
            return
        # A new dialogue event after the first complete read invalidates the old
        # index even when pre-merge.json and the current approval are unchanged.
        original = sm.verify
        calls = []

        def revoke(*args):
            evidence = original(*args)
            calls.append(answer(t.control, offer, "撤销通过"))
            return evidence
        with patch.object(sm, "verify", side_effect=revoke), self.assertRaises((sm.delivery.Blocked, ValueError)):
            self.run_merge()
        self.assertFalse(self.sent)
        self.assertEqual(calls, ["revoked"])
