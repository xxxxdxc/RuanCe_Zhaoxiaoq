"""Temporary repository, disposable Profiles and no external approvals or model calls."""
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

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import deploy as d
sys.path.insert(0, str(d.ROOT / "agents/scrum-master/s1"))
import resume


def save(path, obj):
    path.write_bytes(d.encode(obj))
    return d.sha(path)


def git(path, *args):
    return subprocess.check_output(
        ["git", "-c", "core.autocrlf=false", "-c", "user.name=test", "-c",
         "user.email=unit@example.invalid", "-c", "commit.gpgsign=false", *args],
        cwd=path, stderr=subprocess.PIPE).decode().strip()


class Deployment(unittest.TestCase):
    def mock(self, obj, name, *args, **kwargs):
        change = patch.object(obj, name, *args, **kwargs)
        self.addCleanup(change.stop)
        return change.start()

    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.base = Path(tmp.name).resolve()
        if getattr(self, "native_user", False):
            # Give only the current user access to the new empty test tree.
            import win32security as security
            acl = security.ACL()
            acl.AddAccessAllowedAceEx(2, 3, 0x1F01FF, security.ConvertStringSidToSid(d.win.current()))
            security.SetNamedSecurityInfo(str(self.base), security.SE_FILE_OBJECT,
                                          security.DACL_SECURITY_INFORMATION |
                                          security.PROTECTED_DACL_SECURITY_INFORMATION,
                                          None, None, acl, None)
        control = self.control = self.base / "control"
        self.root = self.base / ".hermes/profiles"
        repo = self.repo = self.base / "rules"
        work = {r: str(self.base / r) for r in d.ROLES}
        self.outbox = self.base / "outbox"
        self.backups = self.base / "backups"
        for path in [control, self.root, repo, self.backups, self.outbox, *map(Path, work.values())]:
            path.mkdir(parents=True)
        for path in work.values():
            git(path, "init", "-q")
        shutil.copytree(d.ROOT / "standards", repo / "standards")
        profiles = {}
        for r in d.ROLES:
            origin = d.ROOT / "agents" / r
            role = repo / "agents" / r
            shutil.copytree(origin / "skills", role / "skills")
            shutil.copyfile(origin / "SOUL.md", role / "SOUL.md")
            home = self.root / r
            home.mkdir()
            (home / "SOUL.md").write_bytes(b"local experience")
            (home / "knowledge").mkdir()
            (home / "knowledge/note").write_bytes(b"keep")
            save(home / "config.yaml", dict(
                model=dict(default="hermes-test-local", provider="custom",
                           base_url="http://127.0.0.1:1/v1", api_key="offline-only"),
                platform_toolsets=dict(cli=["skills"]),
                skills=dict(auto_load=sorted(p.name for p in (role / "skills").iterdir()))))
            profiles[r] = dict(files=d.gate.inventory(role), profile=r, provider="custom",
                               model="hermes-test-local", permissions=["knowledge:write"],
                               tools=["skill_manage", "skill_view", "skills_list"])
        git(repo, "init", "-q")
        git(repo, "add", ".")
        git(repo, "commit", "-qm", "fixture")
        sha = git(repo, "rev-parse", "HEAD")
        self.mock(d, "ROOT", repo)
        self.mock(resume, "CHECK", repo / "agents/scrum-master/checks/check.ps1")
        self.acl = self.mock(d.win, "protected")
        self.principals = self.mock(d.win, "principals")
        self.idle = self.mock(d.win, "idle")
        self.grants = self.mock(d.win, "grants", return_value=["knowledge:write"])
        hermes = os.getenv("SC_TEST_HERMES")
        if not hermes:
            hermes = self.base / "hermes"
            hermes.mkdir()
            git(hermes, "init", "-q")
            git(hermes, "commit", "--allow-empty", "-qm", "fixture")
            self.mock(d, "HERMES", git(hermes, "rev-parse", "HEAD"))
        python = Path(sys.executable).resolve()
        if not os.getenv("SC_TEST_HERMES"):
            python = self.base / "unused-python"
            python.write_bytes(b"never run")
        self.host = dict(rules=str(repo), control=str(control), profiles=str(self.root),
                         backups=str(self.backups), outbox=str(self.outbox), hermes=str(hermes),
                         python=str(python), python_sha256=d.sha(python), workspaces=work,
                         identities={r: "id-" + r for r in
                                     [*d.ROLES, "publisher", "leader", "observer", "installer"]})
        self.host_sha = save(control / "profile-host.json", self.host)
        self.policy = dict(rules=dict(leader="human", approval_source="leader-record",
                                     profile_source="host", profile_approval_ref="a/1", rules_sha=sha),
                           roles={r: dict(assignee=r, workspace=w) for r, w in work.items()
                                  if r != "scrum-master"},
                           wake=dict(profile="scrum-master"), board="offline")
        save(control / "policy.json", self.policy)
        self.prior = dict(start_approval={"preserve": 1}, d1={"preserve": 2})
        save(control / "approval-readback.json", self.prior)
        self.approved = dict(by="human", decision="approved", source="leader-record", scope="profiles",
                             rules_sha=sha, board="offline", ref="a/1", profiles=profiles,
                             deployment=dict(install=True, expires_at=int(time.time()) + 1800,
                                             host_sha256=self.host_sha,
                                             before_sha256=self.site().audit()["before_sha256"]))
        self.pin()

    def site(self, action="audit"):
        return d.Site(self.control, action)

    def pin(self):
        self.confirm = save(self.control / "profile-approval.json", self.approved)
        self.policy["rules"]["profile_approval_sha256"] = self.confirm
        save(self.control / "policy.json", self.policy)

    @unittest.skipUnless(os.getenv("SC_TEST_HERMES"), "needs isolated pinned Hermes checkout and dependencies")
    def test_real_hermes(self):
        self.site("install").install(self.confirm, False)
        site = self.site("observe")
        # These disposable repositories contain only .git. Check the filesystem too:
        # ignored files or empty cache directories would escape a porcelain-only assertion.
        for work in site.work.values():
            self.assertEqual({p.name for p in work.iterdir()}, {".git"})
        batch = site.observe()
        for role, work in site.work.items():
            with self.subTest(role=role):
                self.assertEqual({p.name for p in work.iterdir()}, {".git"})
                self.assertFalse(git(work, "status", "--porcelain", "--untracked-files=all"))
        self.site("publish").publish(batch["run"])
        policy, readback = d.gate.preflight(self.repo, self.control)
        resume.verify_checkout(self.control, policy, readback)
        self.assertEqual(len(d.record(self.control / "profile-runtime.json")["sessions"]), 5)
        self.assertEqual({k: readback[k] for k in self.prior}, self.prior)
        self.site("withdraw").withdraw()
        self.assertEqual(d.record(self.control / "approval-readback.json"), self.prior)
        self.assertFalse(list(self.root.glob("*/skills/.usage*")))
        config = self.root / "qa/config.yaml"
        value = d.record(config)
        value["skills"]["auto_load"].pop()
        save(config, value)
        with self.assertRaises(subprocess.CalledProcessError):
            self.site("observe").launch("qa")

    def test_existing_dirt_blocks_before_probe_and_is_preserved(self):
        self.site("install").install(self.confirm, False)
        site = self.site("observe")
        work = site.work["scrum-master"]
        local = work / "in-progress.md"
        local.write_bytes(b"operator work")
        with patch.object(site, "launch") as launch, self.assertRaisesRegex(
                d.gate.Blocked, "dirty scrum-master workspace"):
            site.observe()
        launch.assert_not_called()
        self.assertEqual(local.read_bytes(), b"operator work")
        self.assertFalse(list(self.outbox.iterdir()))

    def test_inventory_and_rehearsal_are_non_mutating(self):
        site = self.site()
        before = site.scan()
        report = site.audit()
        self.assertTrue(report["before_matches"])
        self.assertEqual(len(report["files"]), 17)
        self.assertEqual(report["runtime"], "unverified")
        self.assertFalse(list(self.backups.iterdir()))
        site.install(None, True)
        self.assertEqual(before, site.scan())
        self.assertEqual(len(list(self.backups.iterdir())), 1)
        with self.assertRaises(d.gate.Blocked):
            site.install(None, False)

    def test_backup_idempotence_and_recovery(self):
        site = self.site()
        before = site.scan()
        run = site.install(self.confirm, False)["run"]
        self.assertEqual(site.install(self.confirm, False)["status"], "unchanged")
        self.assertEqual(len(list(self.backups.iterdir())), 1)
        site.rollback(run, self.confirm)
        site.rollback(run, self.confirm)
        self.assertEqual(before, site.scan())
        self.assertEqual((self.root / "qa/knowledge/note").read_bytes(), b"keep")

    def test_refuse_newer_work_and_corrupt_backup(self):
        site = self.site()
        run = site.install(self.confirm, False)["run"]
        path = self.root / "qa/SOUL.md"
        saved = path.read_bytes()
        path.write_bytes(b"new local experience")
        with self.assertRaises(d.gate.Blocked):
            site.rollback(run, self.confirm)
        self.assertEqual(path.read_bytes(), b"new local experience")
        path.write_bytes(saved)
        (self.backups / run / d.digest(b"qa/SOUL.md")).write_bytes(b"bad")
        with self.assertRaises(d.gate.Blocked):
            site.rollback(run, self.confirm)
        site.ready()

    def test_failure_midway(self):
        site = self.site()
        before = site.scan()
        once = []
        original = os.replace

        def inject(temp, path):
            if path == self.root / "devops/SOUL.md" and not once:
                once.append(path)
                raise OSError("disk failure")
            original(temp, path)
        with patch.object(os, "replace", inject), self.assertRaisesRegex(d.gate.Blocked, "rolled back"):
            site.install(self.confirm, False)
        self.assertEqual(len(once), 1)
        self.assertEqual(before, site.scan())
        self.assertFalse(list(self.root.rglob(".sc-*")))

    def test_missing_approval_wrong_identity_drift(self):
        for obj, key, value in [
                (self.approved, "by", "qa"), (self.approved, "decision", "revoked"),
                (self.approved["deployment"], "install", False),
                (self.approved["deployment"], "expires_at", 0),
                (self.approved["deployment"], "host_sha256", "x"),
                (self.approved["profiles"]["qa"], "permissions", ["approve-rules"])]:
            with self.subTest(key=key), patch.dict(obj, {key: value}):
                self.pin()
                with self.assertRaises(d.gate.Blocked):
                    self.site().install(self.confirm, False)
        self.pin()
        with (self.control / "profile-approval.json").open("ab") as f:
            f.write(b" ")
        with self.assertRaises(d.gate.Blocked):
            self.site().install(self.confirm, False)
        (self.control / "profile-approval.json").unlink()
        self.assertEqual(self.site().audit()["approval"], "blocked")
        with self.assertRaises(FileNotFoundError):
            self.site().install(self.confirm, False)
        self.assertFalse(list(self.backups.iterdir()))

    def test_process_acl_and_permission_guards(self):
        site = self.site()
        self.idle.side_effect = d.gate.Blocked("running")
        with self.assertRaisesRegex(d.gate.Blocked, "running"):
            site.install(self.confirm, False)
        self.idle.side_effect = None
        self.grants.return_value = ["sign-acceptance"]
        with self.assertRaisesRegex(d.gate.Blocked, "grant"):
            site.install(self.confirm, False)
        self.acl.side_effect = d.gate.Blocked("untrusted access")
        with self.assertRaisesRegex(d.gate.Blocked, "untrusted"):
            self.site()
        self.assertFalse(list(self.backups.iterdir()))

    def test_source_workspace_and_preimage_changes(self):
        with patch.dict(self.host["workspaces"], qa=self.host["workspaces"]["architect"]):
            save(self.control / "profile-host.json", self.host)
            with self.assertRaisesRegex(d.gate.Blocked, "overlapping"):
                self.site()
        save(self.control / "profile-host.json", self.host)
        (self.root / "qa/SOUL.md").write_bytes(b"edit after review")
        with self.assertRaisesRegex(d.gate.Blocked, "unapproved local"):
            self.site().install(self.confirm, False)
        (self.repo / "agents/architect/SOUL.md").write_bytes(b"dirty")
        with self.assertRaisesRegex(d.gate.Blocked, "drift"):
            self.site()
        git(self.repo, "commit", "-am", "drift")
        with self.assertRaisesRegex(d.gate.Blocked, "drift"):
            self.site()

    def test_no_links_or_extra_skill_loss(self):
        site = self.site()
        extra = self.root / "qa/skills/local/SKILL.md"
        extra.parent.mkdir(parents=True)
        extra.write_bytes(b"local")
        self.assertEqual(site.audit()["extra_counts"], {"qa": 1})
        with self.assertRaisesRegex(d.gate.Blocked, "additional"):
            site.install(self.confirm, False)
        self.assertEqual(extra.read_bytes(), b"local")
        (self.base / "alias").hardlink_to(self.root / "architect/SOUL.md")
        with self.assertRaisesRegex(d.gate.Blocked, "hard link"):
            site.scan()

    def test_no_proof_no_pin(self):
        site = self.site()
        site.install(self.confirm, False)
        with patch.object(site, "launch", return_value=dict(session="x", pid=1, originals={})):
            with self.assertRaisesRegex(d.gate.Blocked, "incomplete"):
                site.observe()
        self.assertEqual(d.record(site.readback), self.prior)
        self.assertFalse(list(self.outbox.glob("*/profile-runtime.json")))
        with self.assertRaises(d.gate.Blocked):
            d.gate.preflight(self.repo, self.control)

    def test_publish_drift_and_commit_failure(self):
        # Synthetic process records here only exercise packaging and the gate's rejection paths.
        site = self.site()
        site.install(self.confirm, False)

        def sample(role):
            data = dict(self.approved["profiles"][role], pid=1, session="unit")
            data["originals"] = {k: d.base64.b64encode((self.root / role / k).read_bytes()).decode()
                                 for k in data.pop("files")}
            return data
        with patch.object(site, "launch", side_effect=sample):
            run = site.observe()["run"]
        runtime = self.outbox / run / "profile-runtime.json"
        for key, value in [("model", "new"), ("tools", ["other"]), ("provider", "other")]:
            original = d.record(runtime)
            data = d.record(runtime)
            data["profiles"]["qa"][key] = value
            save(runtime, data)
            with self.assertRaises(d.gate.Blocked):
                site.publish(run)
            save(runtime, original)
            with patch.object(site, "launch", side_effect=sample):
                run = site.observe()["run"]
            runtime = self.outbox / run / "profile-runtime.json"
        with patch.object(d, "replace", side_effect=OSError("refused")), self.assertRaises(OSError):
            site.publish(run)
        self.assertEqual(d.record(site.readback), self.prior)
        with self.assertRaises(d.gate.Blocked):
            d.gate.preflight(self.repo, self.control)

        def dirty_probe(role):
            if role == "qa":
                (site.work[role] / "unexpected.db").write_bytes(b"preserve")
            return sample(role)

        completed = set(self.outbox.glob("*/profile-runtime.json"))
        with patch.object(site, "launch", side_effect=dirty_probe), self.assertRaisesRegex(
                d.gate.Blocked, "dirty qa workspace"):
            site.observe()
        self.assertEqual(completed, set(self.outbox.glob("*/profile-runtime.json")))
        self.assertEqual((site.work["qa"] / "unexpected.db").read_bytes(), b"preserve")

        # The legacy deployment has no mode field or single-user receipt.
        (site.work["qa"] / "unexpected.db").unlink()
        with patch.object(site, "launch", side_effect=sample):
            run = site.observe()["run"]
        site.publish(run)
        self.assertFalse(site.receipt.exists())
        self.assertTrue(self.grants.called)
        resume.verify_checkout(self.control, *d.gate.preflight(self.repo, self.control))
