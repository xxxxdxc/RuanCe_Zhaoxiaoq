"""Local-only Windows checks. No user creation, ACL edits or real process inspection."""
import importlib.util
import os
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import Mock, patch

sys.path.insert(0, str(Path(__file__).resolve().parent))
import deploy as d


@unittest.skipUnless(os.name == "nt" and importlib.util.find_spec("win32security")
                     and importlib.util.find_spec("psutil"), "requires pywin32 and psutil")
class Boundary(unittest.TestCase):
    def test_probe_uses_os_drive_and_isolated_environment(self):
        import win32api
        expected = Path(win32api.GetWindowsDirectory()).drive
        with patch.dict(os.environ, {"SystemDrive": "untrusted", "SECRET_TEST_VALUE": "private",
                                    "HERMES_HOME": "other", "USERPROFILE": "other"}):
            env = d.probe_environment(Path("profile"), "isolated")
        self.assertEqual(env["SystemDrive"], expected)
        self.assertNotIn("SECRET_TEST_VALUE", env)
        self.assertEqual(env["HERMES_HOME"], "profile")
        for key in ("HOME", "USERPROFILE", "APPDATA", "LOCALAPPDATA"):
            self.assertEqual(env[key], "isolated")
        with patch.object(win32api, "GetWindowsDirectory", return_value="relative"), \
                self.assertRaisesRegex(d.gate.Blocked, "system drive"):
            d.probe_environment(Path("profile"), "isolated")

    def test_real_token_owner_and_lease(self):
        import pywintypes
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp) / "profile.lock"
            path.touch()
            me = d.win.current()
            with self.assertRaisesRegex(d.gate.Blocked, "owner"):
                d.win.protected(path, [me], owner="S-1-0-0")
            with d.win.lease(path), self.assertRaises(pywintypes.error):
                with d.win.lease(path):
                    self.fail("second lease succeeded")

    def test_identity_and_acl(self):
        import win32security
        me = d.win.current()
        with self.assertRaisesRegex(d.gate.Blocked, "user SIDs"):
            d.win.principals({"identities": {"observer": me, "installer": me}}, "installer")
        with patch.object(d.win, "current", return_value="other"), self.assertRaises(d.gate.Blocked):
            d.win.principals({"identities": {"observer": me}}, "observer")
        acl = win32security.ACL()
        acl.AddAccessAllowedAce(2, 0x40, win32security.ConvertStringSidToSid("S-1-1-0"))
        descriptor = win32security.SECURITY_DESCRIPTOR()
        descriptor.SetSecurityDescriptorOwner(win32security.ConvertStringSidToSid(me), False)
        descriptor.SetSecurityDescriptorDacl(True, acl, False)
        with patch.object(win32security, "GetFileSecurity", return_value=descriptor), \
                self.assertRaisesRegex(d.gate.Blocked, "untrusted access"):
            d.win.protected("temporary", [me])

    def test_running_and_indeterminate(self):
        import psutil
        process = Mock(pid=0)
        with patch.object(psutil, "process_iter", return_value=[process]):
            process.name.return_value = "hermes.exe"
            with self.assertRaisesRegex(d.gate.Blocked, "running"):
                d.win.idle({"identities": {}})
            process.name.side_effect = psutil.AccessDenied()
            with self.assertRaises(psutil.AccessDenied):
                d.win.idle({"identities": {}})
