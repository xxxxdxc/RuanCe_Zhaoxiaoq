"""Opt-in native protocol test. No Gateway service, daemon, model or worker is started."""
import asyncio
from hashlib import sha256
import json
import os
from pathlib import Path
import shutil
import socket
import subprocess
import sys
import tempfile
import time
import unittest

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]


def write(path, obj):
    data = json.dumps(obj).encode()
    path.write_bytes(data)
    return sha256(data).hexdigest()


def git(folder, *args):
    return subprocess.check_output(["git", "-c", "user.email=test@example.invalid", "-c", "user.name=test",
                                    "-c", "commit.gpgsign=false", "-c", "core.autocrlf=false", *args],
                                   cwd=folder, stderr=subprocess.PIPE).decode().strip()


def fixture_reader(folder):
    # A test-only executable, scoped to this random temporary directory. Exercise the
    # unmodified nonce/digest protocol and refuse all stages beyond the first create.
    script = folder / "fixture.py"
    script.write_text('''#!python
import hashlib, json, pathlib, sys
root = pathlib.Path(''' + repr(str(folder)) + ''')
raw = sys.stdin.buffer.read()
req = json.loads(raw)
allowed = {"start":["rounds","start","d1","profile","permissions"], "create":["worktree","live-inputs"]}
if req["context"]["board"] != "test-only" or req["checks"] != allowed[req["stage"]]:
    sys.exit(1)
if req["stage"] == "create" and pathlib.Path(req["workspace"]) != root / "devops":
    sys.exit(1)
digest = lambda data: "sha256:" + hashlib.sha256(data).hexdigest()
proof = (root / "test-input").read_bytes()
if proof != b"isolated":
    sys.exit(1)
print(json.dumps(dict(request_sha256=digest(raw), proofs={name:dict(
    decision="passed",ref="fixture",sha256=digest(proof)) for name in req["checks"]})))
''', encoding="utf8")
    if os.name == "nt":
        from pip._vendor.distlib.scripts import ScriptMaker
        maker = ScriptMaker(str(folder), str(folder))
        maker.force = True
        return Path(maker.make(script.name)[0])
    script.write_text(script.read_text().replace("#!python", "#!" + sys.executable))
    script.chmod(0o700)
    return script


@unittest.skipUnless(os.getenv("SC_TEST_HERMES_SOURCE"), "supply isolated Hermes checkout")
class Native(unittest.TestCase):
    def setUp(self):
        src = Path(os.environ["SC_TEST_HERMES_SOURCE"]).resolve()
        self.assertEqual(git(src, "rev-parse", "HEAD"), "a6a705983d77be85fa50121eb5f7768f4f6c321d")
        tmp = tempfile.TemporaryDirectory(ignore_cleanup_errors=True)
        self.addCleanup(tmp.cleanup)
        base = Path(tmp.name).resolve()
        control = self.control = base / "control"
        control.mkdir()
        (control / "evidence").mkdir()
        home = base / ".hermes" / "profiles" / "scrum-master"
        home.mkdir(parents=True)
        kanban = base / "boards"
        kanban.mkdir()
        safe = {k: v for k, v in os.environ.items() if k.upper() in (
            "PATH", "SYSTEMROOT", "WINDIR", "TEMP", "TMP", "COMSPEC", "PATHEXT", "SYSTEMDRIVE")}
        safe.update(HOME=str(base), USERPROFILE=str(base), HERMES_HOME=str(home),
                    HERMES_KANBAN_HOME=str(kanban), PYTHONDONTWRITEBYTECODE="1", PYTHONUTF8="1",
                    APPDATA=str(base / "roaming"), LOCALAPPDATA=str(base / "local"))
        old = os.environ.copy()
        self.addCleanup(os.environ.update, old)
        self.addCleanup(os.environ.clear)
        os.environ.clear()
        os.environ.update(safe)
        (home / "config.yaml").write_text(
            "plugins: {enabled: [sconnect]}\nplatforms: {sconnect: {enabled: true}}\n"
            "kanban: {notify_in_gateway: true, dispatch_in_gateway: true}\n", encoding="utf8")
        repo = base / "repo"
        for item in ["agents", "script/governance", "standards"]:
            shutil.copytree(ROOT / item, repo / item, ignore=shutil.ignore_patterns("__pycache__"))
        shutil.copytree(ROOT / "templates", repo / "templates")
        for item in ("product-backlog.yaml", "AGENTS.md", "SDP.md", "doc/baselines.md",
                     "docs/adr/README.md", "tests/index.md"):
            (repo / item).parent.mkdir(parents=True, exist_ok=True)
            shutil.copy(ROOT / item, repo / item)
        git(repo, "init", "-q")
        git(repo, "add", ".")
        git(repo, "commit", "-qm", "fixture")
        sha = git(repo, "rev-parse", "HEAD")
        self.entry = repo / "agents/scrum-master/gateway/manage.py"
        sys.path.insert(0, str(src))
        self.addCleanup(sys.path.remove, str(src))
        cli = Path(sys.executable).resolve().parent / ("hermes.exe" if os.name == "nt" else "hermes")
        self.cfg = dict(home=str(home), host=socket.gethostname(), profile="scrum-master",
                        checkout=str(repo), control=str(control), session="test-only", interval=30,
                        board="test-only", hermes_source=str(src), kanban_home=str(kanban),
                        hermes=str(cli), hermes_sha256=sha256(cli.read_bytes()).hexdigest())
        cd = write(control / "gateway.json", self.cfg)
        self.admin("install")
        self.admin("disable")
        self.admin("disable")
        self.admin("enable", ok=False)
        roles, profiles = {}, {}
        for name, rights in json.loads((repo / "standards/permissions.yaml").read_bytes())["roles"].items():
            orig = repo / "agents" / name
            target = control / "loaded" / name
            shutil.copytree(orig / "skills", target / "skills")
            shutil.copy(orig / "SOUL.md", target)
            files = {f.relative_to(target).as_posix(): sha256(f.read_bytes()).hexdigest()
                     for f in target.rglob("*.md")}
            profiles[name] = dict(profile=name, model="fixture", provider="local", tools=["read"],
                                  permissions=rights["writes"], files=files)
            if name != "scrum-master":
                git(base, "clone", "-q", str(repo), name)
                roles[name] = dict(assignee=name, workspace=str(base / name))
        scope = dict(board="test-only", rules_sha=sha)
        owner = dict(by="fixture-owner", source="fixture")
        profile_pin = write(control / "profile-approval.json", dict(
            **owner, **scope, ref="roles", scope="profiles", decision="approved", profiles=profiles))
        live = dict(**scope, ref="runtime", approval_ref="roles", expires_at=int(time.time()) + 1800,
                    profiles=profiles, source="local")
        runtime = write(control / "profile-runtime.json", live)
        reader = fixture_reader(base)
        self.policy = dict(board="test-only", baseline_sha=sha, goal=dict(id="GOAL-001", revision=2),
                           roles=roles, wake=dict(platform="sconnect", profile="scrum-master", chat_id="test-only"),
                           rules=dict(leader="fixture-owner", approval_source="fixture", profile_source="local",
                                      d1_evidence_source="independent", rules_sha=sha, rules_version="test",
                                      profile_approval_ref="roles", profile_approval_sha256=profile_pin),
                           delivery=dict(mode="auto", rounds=["S1", "S2", "S3", "S4"], reviewer_ref="test-human",
                                         reader=str(reader), reader_sha256="sha256:" + sha256(reader.read_bytes()).hexdigest()))
        self.approval = dict(**owner, ref="deploy", scope="gateway-wake", decision="approved",
                             config_sha256=cd, expires_at=live["expires_at"])
        self.publish(self.policy)
        self.rb = dict(profiles=dict(ref="runtime", sha256=runtime),
                       start_approval=dict(**owner, **scope, sprint="S1", baseline_sha=sha,
                                           ref="start", rules_version="test", scope="formal-sprint-start", decision="approved"),
                       d1=dict(rules_sha=sha, rules_version="test", ref="d1", source="independent",
                               scope="d1-rehearsal", decision="passed"))
        write(control / "approval-readback.json", self.rb)

    def publish(self, policy):
        pin = write(self.control / "policy.json", policy)
        write(self.control / "gateway-approval.json", dict(self.approval, policy_sha256=pin))

    def admin(self, action, ok=True):
        result = subprocess.run([sys.executable, "-IB", self.entry, action, "--control-dir", self.control],
                                capture_output=True, text=True, timeout=60)
        self.assertEqual(result.returncode, int(not ok), result.stdout + result.stderr)
        return result.stdout.strip()

    def test_gateway(self):
        from hermes_cli.plugins import discover_plugins
        from hermes_cli import kanban_db as kb
        from gateway.status import acquire_gateway_runtime_lock, release_gateway_runtime_lock
        from gateway.config import load_gateway_config, Platform
        from gateway.run import GatewayRunner
        self.assertEqual(kb.kanban_home().resolve(), Path(self.cfg["kanban_home"]))
        kb.create_board("test-only")
        discover_plugins()
        cfg = load_gateway_config(strict=True)
        platform = Platform("sconnect")
        self.assertIn(platform, cfg.get_connected_platforms())
        self.assertTrue(acquire_gateway_runtime_lock())
        self.addCleanup(release_gateway_runtime_lock)
        runner = GatewayRunner(cfg)
        runner._running = True
        self.assertIsNotNone(runner._kanban_dispatcher_boot())
        self.addCleanup(runner._release_kanban_dispatcher_lock)
        self.assertTrue(runner._owns_kanban_dispatcher_lock())
        self.assertIsNone(GatewayRunner(cfg)._kanban_dispatcher_boot())
        asyncio.run(self.exercise(runner, platform))
        self.admin("disable")
        self.admin("disable")
        self.assertEqual(self.admin("status"), "PAUSED")
        self.admin("uninstall")
        self.assertFalse((Path(self.cfg["home"]) / "plugins/sconnect").exists())

    async def exercise(self, runner, platform):
        from hermes_cli import kanban_db as kb, kanban_db_connect as db
        from gateway.session import SessionSource
        from gateway.wake import deliver_wake, WakeNotAccepted
        home = self.control
        health = home / "gateway-health.json"

        def cards():
            with db.connect_closing(board="test-only") as conn:
                return kb.list_tasks(conn, include_archived=True)

        async def wait_result(reason, previous=None):
            async with asyncio.timeout(300):
                while True:
                    await asyncio.sleep(.25)
                    if health.exists():
                        value = json.loads(health.read_bytes())
                        if value != previous and value["reason"] == reason and value["result"] != "SCANNING":
                            print(reason, value["result"], flush=True)
                            return value

        async def connect():
            instance = runner._create_adapter(platform, runner.config.platforms[platform])
            runner.adapters[platform] = instance
            self.assertTrue(await instance.connect())
            return instance

        notifier = asyncio.create_task(runner._kanban_notifier_watcher(interval=.5))
        adapter = await connect()
        try:
            for bad in [dict(self.policy, delivery=None), dict(self.policy, delivery={"mode":"paused"}),
                        dict(self.policy, wake=dict(self.policy["wake"], profile="qa")),
                        dict(self.policy, delivery=dict(self.policy["delivery"], reader="missing"))]:
                self.publish(bad)
                self.admin("enable", ok=False)
            self.publish(self.policy)
            write(home / "approval-readback.json", dict(self.rb, d1={}))
            self.admin("enable", ok=False)
            write(home / "approval-readback.json", self.rb)
            self.admin("enable")
            denied = await wait_result("startup")
            self.assertTrue(denied["result"].startswith("BLOCKED"), denied)
            self.assertFalse(cards())
            (home.parent / "test-input").write_bytes(b"isolated")
            self.admin("rescan")
            created = await wait_result("rescan")
            self.assertEqual(created["result"], "CREATED")
            self.assertEqual(len(cards()), 1)
            self.admin("status")
            card = cards()[0]
            self.assertEqual(card.assignee, "devops")
            source = SessionSource(platform=platform, chat_id="test-only", profile="qa", chat_type="dm")
            with self.assertRaises(WakeNotAccepted):
                await deliver_wake(adapter, text="ignored", source=source)
            source.profile = "scrum-master"
            await asyncio.gather(*(deliver_wake(adapter, text="ignored", source=source) for _ in range(5)))
            waiting = await wait_result("wake")
            self.assertEqual(waiting["result"], "WAITING")
            self.assertEqual(len(cards()), 1)
            with db.connect_closing(board="test-only") as conn:
                self.assertTrue(kb.complete_task(conn, card.id, result="fixture", fire_lifecycle_hook=False))
            missing = await wait_result("wake", waiting)
            self.assertGreater(missing["wakes"], waiting["wakes"])
            self.assertTrue(missing["result"].startswith("BLOCKED"))
            self.assertEqual(len(cards()), 1)
            await adapter.disconnect()
            adapter = await connect()
            restart = await wait_result("startup")
            self.assertTrue(restart["result"].startswith("BLOCKED"))
            # No subscription on this out-of-band paused card. Only the timed sweep can see it.
            with db.connect_closing(board="test-only") as conn:
                quarantine = kb.create_task(conn, title="SConnect S1R paused", assignee="architect",
                                            initial_status="blocked")
            periodic = await wait_result("periodic")
            self.assertEqual(periodic["result"], "QUARANTINE")
            self.assertEqual(periodic["wakes"], 0)
            self.assertEqual({t.id: t.status for t in cards()}, {card.id: "done", quarantine: "blocked"})
            self.admin("disable")
            self.admin("disable")
            await deliver_wake(adapter, text="ignored", source=source)
            await asyncio.sleep(3.2)
            self.assertEqual(json.loads(health.read_bytes()), periodic)
            self.assertEqual(len(cards()), 2)
        finally:
            notifier.cancel()
            await asyncio.gather(notifier, return_exceptions=True)
            await adapter.disconnect()


if __name__ == "__main__":
    unittest.main()
