"""One local SM conversation. The broker and the console run as different Windows users."""
from contextlib import closing
import hashlib
import os
from pathlib import Path
import secrets
import sys
import threading
import time

import win32api
import win32file
import win32pipe
import win32security as security

import delivery
import dialogue
from reader_sources import checked, decode, raw, require, same

PIPE = r"\\.\pipe\SConnect-SM-Review-v1"


def principal(token):
    info = security.GetTokenInformation
    return dict(sid=security.ConvertSidToStringSid(info(token, security.TokenUser)[0]),
                session=info(token, security.TokenSessionId),
                logon=info(token, security.TokenStatistics)["AuthenticationId"])


def local():
    with closing(security.OpenProcessToken(win32api.GetCurrentProcess(), 8)) as token:
        return principal(token)


def receive(pipe):
    status, data = win32file.ReadFile(pipe, 65536)
    require(status == 0)
    return decode(data)


def send(pipe, obj):
    data = delivery.encode(obj)
    require(len(data) < 65536 and win32file.WriteFile(pipe, data) == (0, len(data)))


def inbound(pipe):
    message = receive(pipe)
    security.ImpersonateNamedPipeClient(pipe)
    try:
        with closing(security.OpenThreadToken(win32api.GetCurrentThread(), 8, True)) as token:
            sender = principal(token)
    finally:
        security.RevertToSelf()
    require(sender["session"] == win32pipe.GetNamedPipeClientSessionId(pipe))
    return sender, message


def listen(d):
    # No FILE_CREATE_PIPE_INSTANCE for caller. Reject remote clients and name squatting.
    sa = security.SECURITY_ATTRIBUTES()
    sa.SECURITY_DESCRIPTOR = security.ConvertStringSecurityDescriptorToSecurityDescriptor(
        f"D:P(A;;GA;;;{d['broker_sid']})(A;;0x120183;;;{d['reviewer_sid']})", 1)
    return win32pipe.CreateNamedPipe(PIPE, win32pipe.PIPE_ACCESS_DUPLEX | 0x80000,
        win32pipe.PIPE_TYPE_MESSAGE | win32pipe.PIPE_READMODE_MESSAGE | 8, 1, 65536, 65536, 0, sa)


def review(control):
    ctx = decode(raw(control / "dialogue-current.json"))
    policy = decode(raw(control / "policy.json"))["delivery"]
    reply = delivery.verify(policy, "report", ctx, "independent-qa freeze acceptance-host")
    require(reply["merged_sha"] is None)
    return reply["offer"]


def converse(control, pipe, sender, offer):
    same(sender, dialogue.peer(offer))
    sprint = offer["candidate"]["sprint"]
    folder, events, previous = dialogue.journal(control, sprint, offer["broker_sid"])
    challenge = secrets.token_hex(16)
    prompt = dialogue.prompt(offer)
    shown = time.time()
    require(offer["start"] <= shown < offer["end"])
    send(pipe, dict(challenge=challenge, prompt=prompt))
    actual, reply = inbound(pipe)
    at = time.time()
    same(actual, sender)
    same(reply, dict(challenge=challenge, body=reply["body"]))
    decision = dialogue.classify(reply["body"])
    dialogue.transition(events, offer, decision)
    require(shown <= at < offer["end"] and (not events or events[-1]["at"] < shown))
    # A failed QA refresh must never suppress an authenticated stop.
    if decision == "passed":
        same(review(control), offer)
        require(time.time() < offer["end"])
    same(dialogue.journal(control, sprint, offer["broker_sid"])[2], previous)
    event = dict(previous=previous, offer=offer, direction="inbound", channel=dialogue.CHANNEL,
                 decision=decision, peer=sender, shown=shown, at=at, prompt_sha256=delivery.digest(prompt.encode()),
                 **reply)
    path = folder / f"{len(events)+1:06}.json"
    with path.open("xb") as target:
        target.write(delivery.encode(event))
        target.flush()
        os.fsync(target.fileno())
    pin = delivery.digest(delivery.encode(event))
    same(dialogue.journal(control, sprint, offer["broker_sid"])[2], pin)
    send(pipe, dict(decision=decision, ref=pin[7:19]))
    win32file.FlushFileBuffers(pipe)


def broker(cfg):
    d = dialogue.identity(cfg)
    require(local()["sid"] == d["broker_sid"])
    dialogue.windows_host.principals({"identities": {"broker": d["broker_sid"], "reviewer": d["reviewer_sid"]}},
                                     "broker")
    control = checked(cfg["control"], True)
    with closing(listen(d)) as pipe:
        win32pipe.ConnectNamedPipe(pipe, None)
        sender, hello = inbound(pipe)
        same(hello, {"open": dialogue.CHANNEL})
        require(sender["sid"] == d["reviewer_sid"])
        offer = review(control)
        require(offer["broker_sid"] == d["broker_sid"])
        converse(control, pipe, sender, offer)


def client(broker_sid):
    require(sys.stdin.isatty() and sys.stdout.isatty())
    # SECURITY_IDENTIFICATION only. Verify pipe owner before sending even the hello.
    with closing(win32file.CreateFile(PIPE, 0x120183, 0, None, 3, 0x110000, None)) as pipe:
        sd = security.GetSecurityInfo(pipe, security.SE_KERNEL_OBJECT, security.OWNER_SECURITY_INFORMATION)
        require(security.ConvertSidToStringSid(sd.GetSecurityDescriptorOwner()) == broker_sid)
        win32pipe.SetNamedPipeHandleState(pipe, win32pipe.PIPE_READMODE_MESSAGE, None, None)
        send(pipe, {"open": dialogue.CHANNEL})
        message = receive(pipe)
        print(message["prompt"])
        send(pipe, dict(challenge=message["challenge"], body=input("李佳雨 > ")))
        receipt = receive(pipe)
        print("Scrum Master · 已收录", {"passed": "通过，待独立核验", "returned": "退回，须换包复验",
              "pending": "暂缓", "revoked": "已撤销"}[receipt["decision"]], receipt["ref"])


def main(path=None, pin=None, owner=None):
    timer = threading.Timer(360, os._exit, [2])
    timer.daemon = True
    timer.start()
    try:
        require(len(sys.argv) == 1)
        if owner is not None:
            client(owner)
        else:
            data = raw(path)
            require(hashlib.sha256(data).hexdigest() == pin)
            broker(decode(data))
    except Exception:
        print("未确认收录，请暂停并核对原件、身份、有效期和回复。", file=sys.stderr)
        raise SystemExit(1) from None
    finally:
        timer.cancel()
