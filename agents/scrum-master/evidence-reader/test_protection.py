"""Actual REST/GraphQL paths over loopback, with the public SConnect rule shape."""
from copy import deepcopy
from http.client import HTTPConnection
from unittest.mock import patch

from test_reader import REPO, Sandbox
import protection
import reader_sources


def guard():
    rules = [
        dict(type="deletion"), dict(type="non_fast_forward"),
        dict(type="pull_request", parameters=dict(required_approving_review_count=1,
             dismiss_stale_reviews_on_push=True, required_reviewers=[], require_code_owner_review=False,
             require_last_push_approval=True, required_review_thread_resolution=True,
             require_extra_approval_for_unattributed_changes=True, allowed_merge_methods=["merge"])),
        dict(type="required_status_checks", parameters=dict(strict_required_status_checks_policy=True,
             do_not_enforce_on_create=False, required_status_checks=[dict(context=name, integration_id=15368)
             for name in ("foundation", "shell", "powershell", "java")]))]
    effective = [dict(r, ruleset_source_type="Repository", ruleset_source=REPO, ruleset_id=30403140)
                 for r in deepcopy(rules)]
    detail = dict(id=30403140, name="SConnect main guard", source_type="Repository", source=REPO,
                  target="branch", enforcement="active", updated_at="2026-12-28T07:07:58.416Z",
                  conditions=dict(ref_name=dict(include=["refs/heads/main"], exclude=[])), rules=rules)
    return effective, detail


class Guard(Sandbox):
    def setUp(self):
        super().setUp()
        self.enterContext(patch.object(reader_sources, "HTTPSConnection",
            lambda host, timeout: HTTPConnection("127.0.0.1", int(self.port), timeout=timeout)))
        prefix = self.prefix
        self.rules, self.detail = guard()
        self.pages[prefix + protection.RULES] = self.rules
        self.pages[prefix + protection.DETAIL] = self.detail
        head = "c"*40
        self.candidate = dict(pr=21, head_sha=head, base_sha=self.sha, tested_sha="d"*40)
        repo = dict(id=9, full_name=REPO)
        self.pull = dict(number=21, state="open", draft=False, merged=False, user=dict(id=12, login="dev"),
                         head=dict(sha=head, ref="feat/demo", repo=repo), base=dict(sha=self.sha, ref="main", repo=repo))
        self.pages[prefix + "/pulls/21"] = self.pull
        self.reviews = [dict(id=7, state="APPROVED", user=dict(id=17, login="arch"), commit_id=head)]
        self.pages[prefix + "/pulls/21/reviews?per_page=100"] = self.reviews
        self.thread = dict(isResolved=True)
        self.pages["/graphql"] = dict(data=dict(repository=dict(pullRequest=dict(
            headRefOid=head, reviewDecision="APPROVED", reviewThreads=dict(nodes=[self.thread],
            pageInfo=dict(hasNextPage=False))))))
        config = self.cfg["github"]
        config["checks"] = {}
        self.jobs, self.runs = {}, []
        for i, name in enumerate(protection.CONTEXTS, 1):
            config["checks"][name] = dict(app_id=15368, association="head_sha", checkout="tested_sha",
                                          rules_version="r1", workflow=name)
            self.runs.append(dict(id=i, name=name, head_sha=head, status="completed", conclusion="success",
                                  app=dict(id=15368)))
            self.jobs[name] = dict(github_check_id=i, github_check_sha=head, checkout_sha="d"*40, rules_version="r1",
                                   evidence_ref="job", workflow=name)
        self.pages[prefix + f"/commits/{head}/check-runs?filter=latest&per_page=100"] = dict(
            total_count=4, check_runs=self.runs)
        self.gh = reader_sources.GitHub(config, self.control)

    def refused(self, reason):
        with self.assertRaises(protection.Denied) as error:
            self.gh.protection(self.candidate, deepcopy(self.pull), self.jobs, 7)
        facts = error.exception.facts
        self.assertIn(reason, facts["reasons"])
        return facts

    def test_public_shape_and_visibility(self):
        facts = self.refused("service_16_rejects_active_rulesets")
        self.assertEqual(facts["classic_http"], 404)
        self.assertTrue(all(facts[k] for k in ("source_verified", "constraints_verified",
                                              "checks_verified", "review_verified")))
        self.assertIn("bypass_actors_not_visible", facts["reasons"])
        self.detail["bypass_actors"] = []
        self.refused("ruleset_has_no_exclusive_update_restriction")
        self.detail["bypass_actors"].append(dict(actor_type="RepositoryRole"))
        self.refused("bypass_not_empty")
        with patch.dict(self.pages, {self.prefix + protection.RULES: []}):
            self.refused("no_verified_main_protection")
        with patch.dict(self.pages, {self.prefix + protection.DETAIL: None}):
            self.refused("detail_unreadable")
        with patch.dict(self.pages, {self.prefix + protection.DETAIL: 403}):
            self.assertEqual(self.refused("detail_unreadable")["detail_http"], 403)

    def test_policy_and_candidate_drift(self):
        for item, bad, reason in [
            (self.detail, dict(enforcement="evaluate"), "wrong_scope_or_source"),
            (self.detail, dict(conditions=dict(ref_name=dict(include=["~ALL"], exclude=[]))), "wrong_scope_or_source"),
            (self.detail, dict(updated_at="later"), "unapproved_ruleset_revision"),
            (self.rules[0], dict(ruleset_source="other/repo"), "wrong_scope_or_source"),
            (self.rules[0], dict(type="non_fast_forward"), "missing_duplicate_or_different_rules"),
            (self.reviews[0], dict(state="DISMISSED"), "architect_approval_unverified"),
            (self.reviews[0], dict(commit_id="9"*40), "architect_approval_unverified"),
            (self.thread, dict(isResolved=False), "architect_approval_unverified"),
            (self.pull["head"], dict(sha="9"*40), "main_or_pr_changed"),
            (self.runs[1], dict(app=dict(id=99)), "latest_checks_unverified"),
            (self.runs[1], dict(id=88), "latest_checks_unverified"),
            (self.runs[1], dict(conclusion="cancelled"), "latest_checks_unverified"),
            (self.jobs["java"], dict(checkout_sha="5"*40), "latest_checks_unverified"),
        ]:
            with self.subTest(bad=bad), patch.dict(item, bad):
                self.refused(reason)
        self.reviews.insert(0, dict(self.reviews[0], id=8, state="CHANGES_REQUESTED"))
        self.refused("architect_approval_unverified")
        self.reviews.pop(0)
        for index, changed, reason in [
            (2, dict(require_last_push_approval=False), "review_policy_changed"),
            (3, dict(strict_required_status_checks_policy=False), "required_checks_changed"),
        ]:
            with patch.dict(self.rules[index]["parameters"], changed), \
                    patch.dict(self.detail["rules"][index]["parameters"], changed):
                self.refused(reason)
        self.ref("main", "9"*40)
        self.refused("main_or_pr_changed")

    def test_mid_read_change(self):
        original = self.gh.get
        seen = []

        def get(path):
            data = original(path)
            if path == protection.DETAIL:
                seen.append(path)
                if len(seen) == 2:
                    data["updated_at"] = "changed"
            return data

        with patch.object(self.gh, "get", get):
            self.refused("protection_or_candidate_changed")
        self.assertEqual(len(seen), 2)
