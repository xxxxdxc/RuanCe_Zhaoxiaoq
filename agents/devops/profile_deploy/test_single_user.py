"""Disposable Windows host, synthetic probe replies and an in-memory board."""
import base64
import importlib.util
import os
from pathlib import Path
import shutil
import socket
import sys
import time
import unittest
from unittest.mock import patch
import venv

sys.path.insert(0, str(Path(__file__).resolve().parent))
import test_deploy
from test_deploy import d, git, resume, save
from test_resume import Board
ROOT = d.ROOT
sys.path.insert(0, str(ROOT / "agents/scrum-master/gateway"))
import manage


class SingleUser(unittest.TestCase):
    mock = test_deploy.Deployment.mock
    pin = test_deploy.Deployment.pin
    site = test_deploy.Deployment.site
    test_real_hermes = test_deploy.Deployment.test_real_hermes

    def setUp(self):
        self.native_user = (os.name == "nt" and importlib.util.find_spec("win32security")
                            and not os.getenv("SC_TEST_HERMES"))
        protected, principals = d.win.protected, d.win.principals
        test_deploy.Deployment.setUp(self)
        if self.native_user:
            self.acl.side_effect = protected
            self.principals.side_effect = principals
        else:
            self.mock(d.win, "current", return_value="test-user")
        self.host.update(identity_mode="single-user",
                         identities=dict.fromkeys(self.host["identities"], d.win.current()),
                         role_permissions={r: ["knowledge:write"] for r in d.ROLES})
        self.grants.side_effect = AssertionError("unexpected group lookup")
        self.approved["deployment"]["host_sha256"] = save(self.control / "profile-host.json", self.host)
        self.pin()

    def probe(self, role):
        config = d.record(self.root / role / "config.yaml")
        return dict(profile=role, provider=config["model"]["provider"], model=config["model"]["default"],
                    tools=["skill_manage", "skill_view", "skills_list"], session="session-" + role,
                    pid=100 + d.ROLES.index(role), originals={
                        k: base64.b64encode((self.root / role / k).read_bytes()).decode()
                        for k in d.gate.inventory(self.root / role)})

    def observe(self):
        with patch.object(d.Site, "launch", side_effect=self.probe):
            return self.site("observe").observe()["run"]

    @unittest.skipUnless(os.name == "nt" and importlib.util.find_spec("win32security")
                         and not os.getenv("SC_TEST_HERMES"), "requires pywin32 and disposable interpreter")
    def test_windows_host(self):
        lock = self.control / "profile.lock"
        lock.touch()
        with d.win.lease(lock):
            self.assertEqual(self.site().audit()["identity_mode"], "single-user")
            self.site("rehearse").install(None, True)
            run = self.site("install").install(self.confirm, False)["run"]
            batch = self.observe()
            self.site("publish").publish(batch)
            resume.verify_checkout(self.control, *d.gate.preflight(self.repo, self.control))
            self.site("withdraw").withdraw()
            with self.assertRaises(FileExistsError):
                self.site("publish").publish(batch)
            self.site("rollback").rollback(run, self.confirm)
            self.assertTrue(self.site().audit()["before_matches"])

    def test_bad_mode_mixed_users_and_grants(self):
        for changes in [dict(identity_mode="auto"), dict(identity_mode=None),
                        dict(identity_mode="dedicated"), dict(identities={"qa": "test-user"}),
                        dict(identities=dict(self.host["identities"], qa="other")),
                        dict(role_permissions={}), dict(role_permissions=dict(
                            self.host["role_permissions"], qa=["knowledge:write"] * 2))]:
            with self.subTest(changes=list(changes)), self.assertRaises(d.gate.Blocked):
                d.gate.identity_mode(dict(self.host, **changes))
        self.host["role_permissions"]["qa"] = ["sign-acceptance"]
        self.approved["deployment"]["host_sha256"] = save(self.control / "profile-host.json", self.host)
        self.pin()
        with self.assertRaisesRegex(d.gate.Blocked, "grant"):
            self.site("install").install(self.confirm, False)
        self.approved["profiles"]["qa"]["permissions"] = ["sign-acceptance"]
        self.pin()
        with self.assertRaisesRegex(d.gate.Blocked, "unauthorized"):
            self.site("install").install(self.confirm, False)

    def test_missing_or_forged_sources(self):
        self.site("install").install(self.confirm, False)
        approved = self.control / "profile-approval.json"
        approved.unlink()
        with self.assertRaises(FileNotFoundError):
            self.observe()
        save(approved, dict(self.approved, by="qa"))
        with self.assertRaisesRegex(d.gate.Blocked, "digest"):
            self.observe()
        self.pin()
        for obj, key, value in ((self.approved, "by", "qa"), (self.approved, "decision", "revoked"),
                                (self.policy["rules"], "profile_source", "leader-record")):
            with patch.dict(obj, {key: value}), self.assertRaisesRegex(d.gate.Blocked, "human approval"):
                self.pin()
                self.observe()
        self.pin()
        site = self.site("observe")
        for key, value in (("profile", "developer"), ("tools", ["shell"]), ("model", "other")):
            def drift(role):
                reply = self.probe(role)
                if role == "qa":
                    reply[key] = value
                return reply
            with self.subTest(key=key), patch.object(site, "launch", side_effect=drift):
                with self.assertRaises(d.gate.Blocked):
                    site.observe()
                self.assertFalse(site.receipt.exists())
        old = self.observe()
        run = self.observe()
        with self.assertRaisesRegex(d.gate.Blocked, "observation changed"):
            self.site("publish").publish(old)
        runtime = self.outbox / run / "profile-runtime.json"
        receipt = self.control / "profile-observed.json"
        original = d.record(receipt)
        receipt.unlink()
        with self.assertRaises(FileNotFoundError):
            self.site("publish").publish(run)
        save(receipt, original)
        data = d.record(runtime)
        data["sessions"]["qa"]["pid"] += 1
        save(runtime, data)
        with self.assertRaisesRegex(d.gate.Blocked, "observation changed"):
            self.site("publish").publish(run)
        data["sessions"]["qa"] = data["sessions"]["developer"]
        save(receipt, dict(ref=run, sha256=save(runtime, data)))
        with self.assertRaisesRegex(d.gate.Blocked, "session"):
            self.site("publish").publish(run)
        self.assertEqual(d.record(self.control / "approval-readback.json"), self.prior)

    def use_offline_probe(self):
        # Exercise launch, isolation and challenge checks in five real processes.
        # Stand in only for the external Hermes loader, never read the approval.
        self.mock(d, "HERE", self.base)
        (self.base / "probe.py").write_text("""
import base64, json, os, secrets, sys
from pathlib import Path
home = Path(os.environ['HERMES_HOME'])
config = json.loads((home / 'config.yaml').read_bytes())
assert config['platform_toolsets']['cli'] == ['skills']
files = ['SOUL.md'] + ['skills/' + n + '/SKILL.md' for n in config['skills']['auto_load']]
print(json.dumps(dict(profile=home.name, home=str(home), workspace=os.getcwd(), challenge=sys.argv[2],
                      model=config['model']['default'], provider=config['model']['provider'],
                      tools=['skill_manage', 'skill_view', 'skills_list'], session=secrets.token_hex(16),
                      pid=os.getpid(), originals={p: base64.b64encode((home/p).read_bytes()).decode()
                                                  for p in files})))
""", encoding="utf-8")
        # A developer's interpreter may inherit unrelated writers. Keep the test
        # launcher inside the same private tree as the disposable Profiles.
        if os.name == "nt":
            venv.EnvBuilder(with_pip=False).create(self.base / "probe-env")
            python = self.base / "probe-env/Scripts/python.exe"
        else:
            python = Path(sys.executable).resolve()
        self.host.update(python=str(python), python_sha256=d.sha(python))
        self.approved["deployment"]["host_sha256"] = save(self.control / "profile-host.json", self.host)

    def test_resume_dispatch_and_drift(self):
        if not os.getenv("SC_TEST_HERMES"):
            if os.name == "nt" and not self.native_user:
                self.mock(d.Site, "launch", side_effect=self.probe)
            else:
                self.use_offline_probe()
        for path in ("agents", "templates", "script/governance"):
            shutil.copytree(ROOT / path, self.repo / path, dirs_exist_ok=True,
                            ignore=shutil.ignore_patterns("__pycache__"))
        for path in ("product-backlog.yaml", "AGENTS.md", "SDP.md", "doc/baselines.md",
                     "docs/adr/README.md", "tests/index.md"):
            (self.repo / path).parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(ROOT / path, self.repo / path)
        git(self.repo, "add", ".")
        git(self.repo, "commit", "-qm", "offline gates")
        sha = git(self.repo, "rev-parse", "HEAD")
        self.approved["rules_sha"] = sha
        self.policy["rules"].update(rules_sha=sha, rules_version="v1", d1_evidence_source="demo")
        self.policy.update(baseline_sha=sha, goal=dict(id="GOAL-001", revision=2),
                           wake=dict(profile="scrum-master", platform="sconnect", chat_id="test-only"))
        self.pin()
        order = dict(by="human", source="leader-record", ref="start", decision="approved", board="offline",
                     scope="formal-sprint-start", sprint="S1", baseline_sha=sha, rules_version="v1", rules_sha=sha)
        demo = dict(ref="d1", source="demo", decision="passed", scope="d1-rehearsal",
                    rules_version="v1", rules_sha=sha)
        save(self.control / "approval-readback.json", dict(start_approval=order, d1=demo))
        self.site("install").install(self.confirm, False)
        run = self.site("observe").observe()["run"]
        self.site("publish").publish(run)
        resume.gate("dispatch", dict(kind="environment", role="devops", allowed=True, dependencies_ready=True,
                                     evidence_ref="offline", lookup_complete=True, lookup_ref="board",
                                     matching_card_ids=[]), control=self.control)
        board = Board()
        with patch.object(resume, "Hermes", return_value=board):
            self.assertEqual(resume.run(self.control, "offline"), "CREATED devops t_1")
            self.assertEqual(resume.run(self.control, "offline"), "WAITING devops t_1 (ready)")
        self.assertEqual(len(board.cards()), 1)
        self.assertEqual(board.subs, {"t_1"})
        self.check_gateway()
        copied = self.base / "control-copy"
        shutil.copytree(self.control, copied)
        with self.assertRaisesRegex(d.gate.Blocked, "deployment directory"):
            d.gate.preflight(self.repo, copied)
        for target in (self.root / "qa/config.yaml", self.root / "qa/SOUL.md",
                       self.root / "qa/skills/red-verification/SKILL.md",
                       self.outbox / run / "profile-runtime.json", self.control / "profile-observed.json",
                       self.control / "profile-host.json", self.control / "profile-runtime.json",
                       self.control / "profile-approval.json", self.control / "loaded/qa/SOUL.md"):
            raw = target.read_bytes()
            if target.name == "profile-observed.json":
                save(target, dict(ref=run, sha256="0" * 64))
            else:
                target.write_bytes(raw + b" ")
            with self.subTest(file=target.name), patch.object(resume, "Hermes") as cli:
                with self.assertRaises(resume.Blocked):
                    resume.run(self.control, "offline")
                cli.assert_not_called()
            target.write_bytes(raw)
        for field in ("assignee", "workspace"):
            with patch.dict(self.policy["roles"]["qa"], {field: self.policy["roles"]["developer"][field]}):
                save(self.control / "policy.json", self.policy)
                with self.assertRaises(d.gate.Blocked):
                    d.gate.preflight(self.repo, self.control)
        save(self.control / "policy.json", self.policy)
        self.site("withdraw").withdraw()
        with patch.object(resume, "Hermes") as cli, self.assertRaises(resume.Blocked):
            resume.run(self.control, "offline")
        cli.assert_not_called()

    def check_gateway(self):
        # Validate the offline binding only. No worker, native dispatcher or network.
        cli = self.base / "hermes.exe"
        reader = self.base / "reader.exe"
        for path in (cli, reader):
            path.write_bytes(b"offline fixture, never executed")
        cfg = dict(host=socket.gethostname(), home=str(self.root / "scrum-master"), profile="scrum-master",
                   board="offline", control=str(self.control), checkout=str(self.repo), interval=60,
                   session="test-only", kanban_home=str(self.base), hermes_source=self.host["hermes"],
                   hermes=str(cli), hermes_sha256=d.sha(cli))
        delivery = dict(mode="auto", rounds=["S1", "S2", "S3", "S4"], reviewer_ref="offline",
                        reader=str(reader), reader_sha256="sha256:" + d.sha(reader))
        config_pin = save(self.control / "gateway.json", cfg)
        policy_pin = save(self.control / "policy.json", dict(self.policy, delivery=delivery))
        approval = dict(by="human", source="leader-record", scope="gateway-wake", decision="approved",
                        ref="gateway", expires_at=int(time.time()) + 600,
                        policy_sha256=policy_pin, config_sha256=config_pin)
        pin = save(self.control / "gateway-approval.json", approval)
        with patch.object(manage, "REPO", self.repo), patch.object(manage, "REV", d.HERMES):
            self.assertEqual(manage.manage("install", self.control), "INSTALLED_PAUSED")
            manage.start_gate(*manage.validate(self.control, cfg, pin))
            other = self.base / "other/profiles/scrum-master"
            other.mkdir(parents=True)
            cfg["home"] = str(other)
            approval["config_sha256"] = save(self.control / "gateway.json", cfg)
            pin = save(self.control / "gateway-approval.json", approval)
            manage.manage("install", self.control)
            with self.assertRaisesRegex(d.gate.Blocked, "Gateway Profile mismatch"):
                manage.validate(self.control, cfg, pin)
        save(self.control / "policy.json", self.policy)
