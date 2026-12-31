"""Local Windows pipe transport only. No SCM operations or live endpoint."""
from contextlib import closing
from pathlib import Path
import secrets
import sys
import threading
import time
from types import SimpleNamespace
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parent))
import agent
from contract import encode


@unittest.skipUnless(sys.platform == "win32", "Windows only")
class Transport(unittest.TestCase):
    def test_service_protocol(self):
        import windows_service as w
        caller = w.current()
        private = w.PIPE + "-" + secrets.token_hex(12)
        host = SimpleNamespace(ids=dict(service=caller, developer=caller, qa=caller), stop=threading.Event())
        seen = []

        def reply(host, sid, msg):
            seen.append((sid, msg))
            host.stop.set()
            return {"state": "blocked"}

        sid = w.security.ConvertStringSidToSid(caller)
        with patch.object(w, "PIPE", private), patch.object(agent, "PIPE", private), \
                patch.object(w, "dispatch", reply), \
                patch.object(w.security, "LookupAccountName", return_value=(sid, "fixture", 1)):
            thread = threading.Thread(target=w.serve, args=(host,), daemon=True)
            thread.start()
            for _ in range(50):
                try:
                    w.win32pipe.WaitNamedPipe(private, 100)
                    break
                except w.win32api.error:
                    time.sleep(.01)
            self.assertEqual(agent.request("submit", "task-2"), {"state": "blocked"})
            thread.join(5)
            self.assertFalse(thread.is_alive())
            self.assertEqual(seen, [(caller, {"op": "submit", "id": "task-2"})])

    def test_real_caller_and_squatting(self):
        import windows_service as w
        caller = w.current()
        ids = dict(service=caller, developer=caller, qa=caller)
        private = w.PIPE + "-" + secrets.token_hex(12)
        with patch.object(w, "PIPE", private), patch.object(agent, "PIPE", private):
            pipe = w.listen(ids)
            with self.assertRaises(w.win32api.error):
                w.listen(ids)
            seen = []

            def receive():
                with closing(pipe):
                    respond()

            def respond():
                try:
                    w.win32pipe.ConnectNamedPipe(pipe, None)
                except w.win32api.error as exc:
                    if exc.winerror != 535:
                        raise
                seen.append(w.receive(pipe))
                w.win32file.WriteFile(pipe, encode(dict(state="blocked")))
                w.win32file.ReadFile(pipe, 8)

            thread = threading.Thread(target=receive, daemon=True)
            thread.start()
            sid = w.security.ConvertStringSidToSid(caller)
            with patch.object(w.security, "LookupAccountName", return_value=(sid, "fixture", 1)):
                self.assertEqual(agent.request("status", "task-1"), {"state": "blocked"})
            thread.join(5)
            self.assertEqual(seen, [(caller, {"op": "status", "id": "task-1"})])


if __name__ == "__main__":
    unittest.main()
