"""Opt-in Windows test in the combined disposable source tree. See README."""
import asyncio
import hashlib
import json
import os
from pathlib import Path
import shutil
import socket
import sys
import time
import unittest
from unittest.mock import patch


HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path[:0] = [str(HERE), str(HERE.parent / "gateway"), str(ROOT / "agents/devops/profile_deploy")]
import test_reader as t
import test_deploy as profiles
import test_native as gateway


class Stack(unittest.TestCase):
    admin = gateway.Native.admin
    mock = profiles.Deployment.mock
    site = profiles.Deployment.site
    pin = profiles.Deployment.pin

    def setUp(self):
        src = Path(os.environ["SC_TEST_HERMES_SOURCE"]).resolve()
        self.assertEqual(gateway.git(src, "rev-parse", "HEAD"), profiles.d.HERMES)
        safe = {k: v for k, v in os.environ.items() if k.upper() in
                ("PATH", "SYSTEMROOT", "WINDIR", "TEMP", "TMP", "COMSPEC", "PATHEXT", "SYSTEMDRIVE")}
        safe.update(SC_TEST_HERMES=str(src), GIT_CONFIG_NOSYSTEM="1", GIT_CONFIG_GLOBAL=os.devnull,
                    GIT_ALLOW_PROTOCOL="file", PYTHONDONTWRITEBYTECODE="1", PYTHONUTF8="1",
                    HERMES_DISABLE_LAZY_INSTALLS="1")
        self.enterContext(patch.dict(os.environ, safe, clear=True))
        # The #8 fixture substitutes only Windows identities, permissions and process inventory.
        profiles.Deployment.setUp(self)
        home = self.root / "scrum-master"
        boards = self.base / "boards"
        boards.mkdir()
        os.environ.update(HOME=str(self.base), USERPROFILE=str(self.base), HERMES_HOME=str(home),
                          HERMES_KANBAN_HOME=str(boards), APPDATA=str(self.base / "roaming"),
                          LOCALAPPDATA=str(self.base / "local"))
        for folder in ("agents", "templates", "script/governance"):
            shutil.copytree(ROOT / folder, self.repo / folder, dirs_exist_ok=True,
                            ignore=shutil.ignore_patterns("__pycache__"))
        for name in ("product-backlog.yaml", "AGENTS.md", "SDP.md", "doc/baselines.md",
                     "docs/adr/README.md", "tests/index.md"):
            (self.repo / name).parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(ROOT / name, self.repo / name)
        profiles.git(self.repo, "add", ".")
        profiles.git(self.repo, "commit", "-qm", "combined fixture")
        sha = profiles.git(self.repo, "rev-parse", "HEAD")
        devops = self.host["workspaces"]["devops"]
        profiles.git(devops, "fetch", "-q", str(self.repo), "HEAD")
        profiles.git(devops, "checkout", "-q", "--detach", sha)
        profiles.git(devops, "remote", "add", "origin", "https://github.com/" + t.REPO + ".git")
        profiles.git(devops, "update-ref", "refs/remotes/origin/main", sha)
        settings = profiles.d.record(home / "config.yaml")
        settings.update(plugins=dict(enabled=["sconnect"]), platforms=dict(sconnect=dict(enabled=True)),
                        kanban=dict(notify_in_gateway=True, dispatch_in_gateway=True))
        profiles.save(home / "config.yaml", settings)
        self.approved["rules_sha"] = sha
        self.policy["rules"].update(rules_sha=sha, rules_version="v1", d1_evidence_source="d1")
        self.policy.update(baseline_sha=sha, goal=dict(id="GOAL-001", revision=2),
                           wake=dict(profile="scrum-master", platform="sconnect", chat_id="test-only"))
        self.pin()
        self.site("install").install(self.confirm, False)
        batch = self.site("observe").observe()
        self.site("publish").publish(batch["run"])
        runtime = profiles.d.record(self.control / "profile-runtime.json")
        self.assertEqual(len(runtime["sessions"]), 5)
        print("PROFILES 5", flush=True)
        # #8 omits SystemDrive in its Windows child environment. Preserve the
        # resulting OS caches outside these disposable repos, never ignore dirty files.
        for role, folder in self.host["workspaces"].items():
            tree = Path(folder)
            self.assertEqual(tree.resolve(), self.base / role)
            cache = tree / "%SystemDrive%"
            if cache.exists():
                self.assertEqual(cache.resolve(), cache)
                for entry in cache.rglob("*"):
                    self.assertEqual(entry.resolve(), entry)
                    if entry.is_file():
                        self.assertEqual(entry.parent, cache / "ProgramData/Microsoft/Windows/Caches")
                        self.assertEqual(entry.suffix, ".db")
                cache.rename(self.base / ("saved-cache-" + role))
                print("PRESERVED_TEST_CACHE", role, flush=True)
            self.assertFalse(profiles.git(folder, "status", "--porcelain", "--untracked-files=all"))

        # Reuse only the loopback providers and test launcher. No fake board/reader in this control.
        stub = self.stub = t.Sandbox()
        self.addCleanup(stub.doCleanups)
        stub.setUp()
        stub.control = self.control
        stub.state = self.control / "reader-state/S1"
        stub.cfg.update(control=str(self.control), rules=str(self.repo), rules_sha=sha, hermes_root=str(boards))
        stub.config = self.control / "reader.json"
        stub.exe = self.control / "reader.exe"
        stub.policy = self.policy
        stub.ctx.update(rules_sha=sha, baseline_sha=sha)
        stub.index.update(stub.ctx, base_sha=sha, files={}, records={})
        stub.ref("main", sha)
        stub.install()
        profiles.save(self.control / "policy.json", self.policy)
        t.write(self.control / "reader.github", b"fixture")
        self.control.joinpath("evidence").mkdir()
        order = dict(by="human", source="leader-record", ref="start", decision="approved", board="offline",
                     scope="formal-sprint-start", sprint="S1", baseline_sha=sha, rules_version="v1", rules_sha=sha)
        d1 = dict(ref="demo", source="d1", decision="passed", scope="d1-rehearsal", rules_version="v1", rules_sha=sha)
        rb = profiles.d.record(self.control / "approval-readback.json")
        profiles.save(self.control / "approval-readback.json", dict(rb, start_approval=order, d1=d1))
        stub.rows.clear()
        stub.row("S1/start", order)
        stub.row("S1/d1", d1)
        stub.row("rounds", dict(rounds=t.reader.ROUNDS, start_ref="start", rules_sha=sha, board="offline"))
        stub.row("profiles", self.approved)
        stub.put("d1.log", b"offline demo")
        stub.bind("start", rounds=t.reader.ROUNDS, approval=order, d1=d1, roles=self.policy["roles"])
        inputs = dict(stub.ctx, rules_version="v1")
        key = hashlib.sha256(json.dumps(dict(inputs, role="devops"), sort_keys=True).encode()).hexdigest()
        lease = dict(role="devops", title=f"SConnect S1 devops [sconnect-s1-devops-{key}]",
                     workspace=devops, checkout_sha=sha)
        stub.ctx.update(stage="devops", parent_card=None, devops=None, qa=None, rules_version="v1")
        stub.put("lease.json", dict(lease, conflicts=[], exclusive=True, start=stub.now-1, end=stub.now+285))
        stub.bind("create", dict(completed=[]), **lease)
        # Missing D1 evidence is intentional for the initial scan.
        (stub.state / "d1.log").rename(stub.state / "held.log")
        cli = Path(sys.executable).resolve().with_name("hermes.exe")
        self.cfg = dict(home=str(home), host=socket.gethostname(), profile="scrum-master", checkout=str(self.repo),
                        control=str(self.control), session="test-only", interval=120, board="offline",
                        hermes_source=str(src), kanban_home=str(boards), hermes=str(cli),
                        hermes_sha256=profiles.d.sha(cli))
        self.entry = self.repo / "agents/scrum-master/gateway/manage.py"
        pin = gateway.write(self.control / "gateway.json", self.cfg)
        gateway.write(self.control / "gateway-approval.json", dict(
            by="human", source="leader-record", ref="deploy", scope="gateway-wake", decision="approved",
            config_sha256=pin, policy_sha256=profiles.d.sha(self.control / "policy.json"),
            expires_at=runtime["expires_at"]))
        self.admin("install")
        sys.path.insert(0, str(src))
        self.addCleanup(sys.path.remove, str(src))

    def test_stack(self):
        from hermes_cli.plugins import discover_plugins
        from hermes_cli import kanban_db as kb
        from gateway.status import acquire_gateway_runtime_lock, release_gateway_runtime_lock
        from gateway.config import load_gateway_config, Platform
        from gateway.run import GatewayRunner
        self.assertEqual(kb.kanban_home().resolve(), self.base / "boards")
        kb.create_board("offline")
        discover_plugins()
        config = load_gateway_config(strict=True)
        self.assertTrue(acquire_gateway_runtime_lock())
        self.addCleanup(release_gateway_runtime_lock)
        runner = GatewayRunner(config)
        self.addCleanup(runner.close_all_session_db_handles)
        self.addCleanup(runner.session_store.close_all_db_handles)
        runner._running = True
        self.assertIsNotNone(runner._kanban_dispatcher_boot())
        self.addCleanup(runner._release_kanban_dispatcher_lock)
        asyncio.run(self.exercise(runner, Platform("sconnect")))
        self.admin("disable")

    async def exercise(self, runner, platform):
        from hermes_cli import kanban_db as kb, kanban_db_connect as db
        from gateway.session import SessionSource
        from gateway.wake import deliver_wake
        health = self.control / "gateway-health.json"
        notifier = asyncio.create_task(runner._kanban_notifier_watcher(interval=.5))
        adapter = runner._create_adapter(platform, runner.config.platforms[platform])
        runner.adapters[platform] = adapter

        async def result(reason, expected, count):
            async with asyncio.timeout(180):
                while True:
                    await asyncio.sleep(.25)
                    if health.exists():
                        data = json.loads(health.read_bytes())
                        if data["reason"] == reason and data["result"] != "SCANNING":
                            break
            with db.connect_closing(board="offline") as conn:
                cards = kb.list_tasks(conn, include_archived=True)
            print(reason, data["result"], "wakes", data["wakes"], "cards", len(cards), flush=True)
            self.assertEqual(data["result"], expected)
            self.assertEqual(len(cards), count)
            return [c.id for c in cards]

        try:
            self.assertTrue(await adapter.connect())
            self.admin("enable")
            await result("startup", "BLOCKED_DELIVERY", 0)
            state = self.stub.state
            (state / "held.log").rename(state / "d1.log")
            self.admin("rescan")
            ids = await result("rescan", "CREATED", 1)
            source = SessionSource(platform=platform, chat_id="test-only", profile="scrum-master", chat_type="dm")
            await asyncio.gather(*(deliver_wake(adapter, text="ignored", source=source) for _ in range(5)))
            self.assertEqual(await result("wake", "WAITING", 1), ids)
            self.assertEqual(json.loads(health.read_bytes())["wakes"], 5)
            self.stub.rows[0]["fields"]["payload"] = '{"decision":"revoked"}'
            self.admin("rescan")
            self.assertEqual(await result("rescan", "BLOCKED_DELIVERY", 1), ids)
            self.site("withdraw").withdraw()
            await deliver_wake(adapter, text="ignored", source=source)
            self.assertEqual(await result("wake", "BLOCKED_PROFILE_OR_PATH", 1), ids)
        finally:
            notifier.cancel()
            await asyncio.gather(notifier, return_exceptions=True)
            await adapter.disconnect()


if __name__ == "__main__":
    unittest.main()
