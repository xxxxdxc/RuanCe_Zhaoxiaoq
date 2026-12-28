"""Fail-closed regressions that need neither Hermes nor any real Profile."""

from pathlib import Path
import socket
import sqlite3
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parent))
import manage


class Guards(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name).resolve()
        self.control = self.root / "control"
        self.control.mkdir()
        self.home = self.root / "profiles" / "scrum-master"
        self.home.mkdir(parents=True)
        self.cfg = dict(host=socket.gethostname(), control=str(self.control), checkout=str(manage.REPO),
                        home=str(self.home), profile="scrum-master", kanban_home=str(self.root),
                        interval=30, session="local-test", board="default")
        self.config = self.control / "gateway.json"
        manage.save(self.config, self.cfg)

    def test_install_paused_no_overwrite_and_emergency_stop(self):
        self.assertEqual(manage.manage("install", self.control), "INSTALLED_PAUSED")
        with self.assertRaises(manage.Stop):
            manage.manage("install", self.control)
        with self.assertRaises(FileNotFoundError):
            manage.manage("enable", self.control)
        self.assertEqual(manage.manage("status", self.control), "PAUSED")
        self.config.unlink()
        for _ in range(2):
            self.assertEqual(manage.manage("disable", self.control), "PAUSED")
        manage.save(self.config, self.cfg)
        foreign = self.home / "plugins/sconnect/__init__.py"
        foreign.write_bytes(b"changed")
        with self.assertRaises(manage.Stop):
            manage.manage("uninstall", self.control)
        self.assertEqual(foreign.read_bytes(), b"changed")

    def test_host_session_role_and_control_binding(self):
        for patch in [dict(host=""), dict(session=""), dict(profile="architect"), dict(board="S1R"),
                      dict(control=str(self.root)), dict(checkout=str(self.root)), dict(interval=True)]:
            with self.subTest(patch=patch), self.assertRaises(manage.Stop):
                manage.save(self.config, dict(self.cfg, **patch))
                manage.manage("install", self.control)

    def test_no_legacy_dispatch_or_replayed_enable(self):
        manage.manage("install", self.control)
        manage.save(self.control / manage.STATE, dict(enabled=True, epoch="old"))
        manage.manage("disable", self.control)
        with self.assertRaisesRegex(manage.Stop, "PAUSED"):
            manage.scan(self.control, "old")
        self.assertFalse((self.root / "kanban.db").exists())

    def test_wrong_or_stale_subscription_blocks_before_list(self):
        db = sqlite3.connect(self.root / "kanban.db")
        self.addCleanup(db.close)
        db.executescript("""
            CREATE TABLE tasks (title, status);
            CREATE TABLE kanban_notify_subs (platform, chat_id, notifier_profile,
                delivery_mode, chat_type, thread_id, user_id, user_id_alt, delivery_metadata);
            INSERT INTO kanban_notify_subs VALUES
                ('sconnect','local-test','scrum-master','wake','dm','',NULL,NULL,NULL);
        """)
        manage.check_board(self.cfg)
        for column, value in (("chat_id", "other"), ("notifier_profile", "qa"),
                              ("thread_id", "foreign"), ("delivery_mode", "notify+wake")):
            db.execute(f"UPDATE kanban_notify_subs SET {column}=?", (value,))
            db.commit()
            with self.assertRaisesRegex(manage.Stop, "SUBSCRIPTION"):
                manage.check_board(self.cfg)
            db.execute("UPDATE kanban_notify_subs SET chat_id='local-test', notifier_profile='scrum-master', "
                       "thread_id='', delivery_mode='wake'")
        db.execute("INSERT INTO tasks VALUES ('SConnect S1R paused', 'todo')")
        db.commit()
        with self.assertRaisesRegex(manage.Stop, "QUARANTINE"):
            manage.check_board(self.cfg)


if __name__ == "__main__":
    unittest.main()
