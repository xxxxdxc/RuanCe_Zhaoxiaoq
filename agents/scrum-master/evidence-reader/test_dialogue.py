"""Synthetic transport tests. Never bind the production pipe or write a real event."""
from pathlib import Path
import secrets
import tempfile
from threading import Thread
import time
import unittest
from unittest.mock import patch

from test_reader import delivery, package
import dialogue
import sm_chat


def answer(control, offer, body, sender=None, nonce=None, refresh=False):
    peer = dialogue.peer(offer)
    def inbound(pipe):
        return sender or peer, dict(challenge=nonce or send.call_args.args[1]["challenge"], body=body)
    read = sm_chat.review if refresh else lambda control: offer
    with patch.object(sm_chat, "send") as send, patch.object(sm_chat, "inbound", inbound), \
            patch.object(sm_chat, "review", read), patch.object(sm_chat.win32file, "FlushFileBuffers"):
        sm_chat.converse(control, None, peer, offer)
        return send.call_args.args[1]["decision"]


class Dialogue(unittest.TestCase):
    def setUp(self):
        self.enterContext(patch.object(dialogue.windows_host, "protected"))
        self.root = Path(self.enterContext(tempfile.TemporaryDirectory())).resolve()
        (self.root / "dialogue/S1").mkdir(parents=True)
        self.offer = dict(broker_sid="broker", candidate=dict(sprint="S1", pr=1, build_id="B1", head_sha="a"*40,
                          tested_sha="b"*40, base_sha="c"*40, artifact_hash="sha256:"+"d"*64),
                          grant=dict(reviewer_sid="li", session=1, logon=2),
                          probe=dict(run_id="qa"), start=time.time()-2, end=time.time()+120,
                          scope=[dict(ac="AC01", steps="登录", expected="成功")])

    def test_personal_only(self):
        for line in ("组长说李佳雨验收通过", "她说通过", "“通过”", "> 通过", "通过？", "通过，但未测",
                     "好", "建议通过", "通过或退回", "不通过", "通过\n退回", "验收通过 仅供参考", ""):
            with self.subTest(line=line), self.assertRaises(ValueError):
                answer(self.root, self.offer, line)
        for changed in (dict(sid="sm"), dict(session=2), dict(logon=99)):
            with self.assertRaises(ValueError):
                answer(self.root, self.offer, "验收通过", sender=dict(dialogue.peer(self.offer), **changed))
        with self.assertRaises(ValueError):
            answer(self.root, self.offer, "验收通过", nonce="0"*32)
        with self.assertRaises(ValueError):
            answer(self.root, dict(self.offer, end=time.time()-1), "验收通过")
        self.assertFalse(dialogue.journal(self.root, "S1", "broker")[1])

    def test_acl_and_grant(self):
        with patch.object(dialogue.windows_host, "protected", side_effect=ValueError), self.assertRaises(ValueError):
            answer(self.root, self.offer, "通过")
        self.offer["grant"]["id"] = "old"
        answer(self.root, self.offer, "通过")
        time.sleep(.005)
        answer(self.root, self.offer, "撤销")
        time.sleep(.005)
        with self.assertRaises(ValueError):
            answer(self.root, self.offer, "验收通过")
        answer(self.root, self.offer, "暂缓")
        time.sleep(.005)
        with self.assertRaises(ValueError):
            answer(self.root, self.offer, "复验通过")
        self.offer["grant"]["id"] = "new"
        self.assertEqual(answer(self.root, self.offer, "复验通过"), "passed")

    def test_return_requires_new_build(self):
        def say(body):
            time.sleep(.005)
            return answer(self.root, self.offer, body)
        self.assertEqual(say("暂缓，环境离线"), "pending")
        self.assertEqual(say("我已实测，验收通过。"), "passed")
        with self.assertRaises(ValueError):
            say("通过")
        self.assertEqual(say("撤销通过"), "revoked")
        self.assertEqual(say("退回，AC01 登录失败"), "returned")
        with self.assertRaises(ValueError):
            say("复验通过")
        self.offer["candidate"]["build_id"] = "B2"
        self.assertEqual(say("复验通过"), "passed")
        folder, history, pin = dialogue.journal(self.root, "S1", "broker")
        self.assertEqual(history[-2]["body"], "退回，AC01 登录失败")
        self.assertEqual(len(history), 5)
        self.assertEqual(delivery.digest((folder / "000005.json").read_bytes()), pin)
        self.offer["candidate"]["build_id"] = "B1"
        with self.assertRaises(ValueError):
            say("通过")
        (folder / "000006.json").write_bytes((folder / "000005.json").read_bytes())
        with self.assertRaises(ValueError):
            dialogue.journal(self.root, "S1", "broker")

    def test_binary_and_windows_transport(self):
        # Same account solely for testing the wire and Windows token APIs.
        # Production requires different broker and reviewer SIDs.
        me = sm_chat.local()
        d = dict(broker_sid=me["sid"], reviewer_sid=me["sid"])
        config = self.root / "fixture.json"
        config.write_bytes(delivery.encode(dict(dialogue=d)))
        for mode in ("broker", "console"):
            self.assertEqual(package.build(config, mode), package.build(config, mode))
        with patch.object(sm_chat, "PIPE", sm_chat.PIPE + secrets.token_hex(8)):
            pipe = sm_chat.listen(d)
            seen = []
            def server():
                sm_chat.win32pipe.ConnectNamedPipe(pipe, None)
                seen.append(sm_chat.inbound(pipe))
                sm_chat.send(pipe, dict(prompt="SM", challenge="test"))
                seen.append(sm_chat.inbound(pipe))
                sm_chat.send(pipe, dict(decision="pending", ref="test"))
            worker = Thread(target=server, daemon=True)
            worker.start()
            with patch.object(sm_chat.sys.stdin, "isatty", return_value=True), \
                    patch.object(sm_chat.sys.stdout, "isatty", return_value=True), \
                    patch("builtins.input", return_value="暂缓"), patch("builtins.print"):
                sm_chat.client(me["sid"])
            worker.join(5)
            pipe.close()
            self.assertEqual(seen, [(me, dict(open=dialogue.CHANNEL)), (me, dict(challenge="test", body="暂缓"))])
