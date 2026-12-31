"""SCM entry. Run with an isolated system Python installation, never an Agent's interpreter."""
from contextlib import closing
import os
from pathlib import Path
import stat
import sys
import threading
import time

import servicemanager
import win32api
import win32file
import win32pipe
import win32security as security
import win32service
import win32serviceutil

sys.path.insert(0, str(Path(__file__).resolve().parent))
from contract import PIPE, SERVICE, config, decode, digest, encode, need
from publisher import dispatch

ROOT = Path(r"C:\SConnectDevelopment")
SYSTEM = {"S-1-5-18", "S-1-5-32-544"}


def sid(value):
    return security.ConvertSidToStringSid(value)


def principal(token):
    return sid(security.GetTokenInformation(token, security.TokenUser)[0])


def current():
    with closing(security.OpenProcessToken(win32api.GetCurrentProcess(), 8)) as token:
        return principal(token)


def protected(path, writers=(), readers=None, owner=None):
    info = path.lstat()
    need(not info.st_file_attributes & stat.FILE_ATTRIBUTE_REPARSE_POINT
         and (stat.S_ISDIR(info.st_mode) or stat.S_ISREG(info.st_mode) and info.st_nlink == 1), "file")
    sd = security.GetFileSecurity(str(path), security.OWNER_SECURITY_INFORMATION | security.DACL_SECURITY_INFORMATION)
    actual = sid(sd.GetSecurityDescriptorOwner())
    allowed = SYSTEM | set(writers)
    need(actual in allowed and (owner is None or owner == actual), "owner")
    acl = sd.GetSecurityDescriptorDacl()
    need(acl is not None)
    for i in range(acl.GetAceCount()):
        (kind, _), mask, trustee = acl.GetAce(i)
        need(kind in (0, 1))
        if kind == 0 and sid(trustee) not in allowed:
            need(not mask & 0x500D0156 and (readers is None or sid(trustee) in readers), "acl")


class Host:
    def __init__(self, stop):
        self.stop = stop
        protected(ROOT)
        protected(ROOT / "host.json")
        data = (ROOT / "host.json").read_bytes()
        self.pin, self.cfg = digest(data), decode(data)
        config(self.cfg)
        self.ids = self.cfg["sids"]
        service = self.ids["service"]
        need(service == current() == sid(security.LookupAccountName(None, "NT SERVICE\\" + SERVICE)[0]))
        for name, value in self.ids.items():
            if name != "service":
                user = security.ConvertStringSidToSid(value)
                need(sid(user) == value and value.startswith("S-1-5-21-")
                     and security.LookupAccountSid(None, user)[2] == 1)
        self.state = ROOT / "state"
        protected(self.state, [service], [])
        for name in ("git", "pwsh"):
            path = Path(self.cfg["tools"][name])
            need(path.is_absolute() and path.drive.lower() == "c:" and path.name.lower() == name + ".exe")
            need(digest(path.read_bytes()) == self.cfg["tools"][name + "_sha256"], "tool")

    def active(self, key):
        need(not self.stop.is_set() and digest((ROOT / "host.json").read_bytes()) == self.pin)
        for marker in (ROOT / "paused", ROOT / "leader" / (key + ".revoked"),
                       ROOT / "dispatcher" / (key + ".revoked")):
            try:
                marker.lstat()
            except FileNotFoundError:
                continue
            need(False, "revoked")

    def read(self, role, *parts):
        path = ROOT / role
        writer = self.ids[role]
        readers = [self.ids["service"]]
        protected(path, [writer], readers)
        for i, part in enumerate(parts):
            path = path / part
            protected(path, [writer], readers, writer if i+1 == len(parts) else None)
        need(path.stat().st_size <= (256*1024*1024 if path.name == "objects.pack" else 8*1024*1024))
        return path.read_bytes()

    def pem(self):
        key = ROOT / "app.pem"
        protected(key, readers=[self.ids["service"]])
        return key.read_bytes()


def listen(ids):
    attrs = security.SECURITY_ATTRIBUTES()
    attrs.SECURITY_DESCRIPTOR = security.ConvertStringSecurityDescriptorToSecurityDescriptor(
        "D:P(A;;GA;;;" + ids["service"] + ")" +
        "".join("(A;;0x120183;;;" + ids[k] + ")" for k in ("qa", "developer")), 1)
    # FIRST_PIPE_INSTANCE, no FILE_CREATE_PIPE_INSTANCE for clients, reject network clients.
    return win32pipe.CreateNamedPipe(PIPE, win32pipe.PIPE_ACCESS_DUPLEX | 0x80000,
        win32pipe.PIPE_TYPE_MESSAGE | win32pipe.PIPE_READMODE_MESSAGE | 8, 1, 65536, 4096, 0, attrs)


def receive(pipe):
    status, data = win32file.ReadFile(pipe, 4096)
    need(status == 0)
    security.ImpersonateNamedPipeClient(pipe)
    try:
        with closing(security.OpenThreadToken(win32api.GetCurrentThread(), 8, True)) as token:
            caller = principal(token)
    finally:
        try:
            security.RevertToSelf()
        except Exception:
            os._exit(2)
    return caller, decode(data)


def serve(host):
    with closing(listen(host.ids)) as pipe:
        while not host.stop.is_set():
            try:
                try:
                    win32pipe.ConnectNamedPipe(pipe, None)
                except win32api.error as exc:
                    if exc.winerror != 535:  # already connected
                        raise
                deadline = time.monotonic() + 5
                while not win32pipe.PeekNamedPipe(pipe, 0)[1]:
                    need(time.monotonic() < deadline and not host.stop.wait(.05))
                try:
                    caller, msg = receive(pipe)
                    reply = dispatch(host, caller, msg)
                except Exception:
                    reply = {"state": "blocked"}
                data = encode(reply)
                need(len(data) < 65536)
                win32file.WriteFile(pipe, data)
                # Client acknowledges consumption. Never wait indefinitely on FlushFileBuffers.
                deadline = time.monotonic() + 3
                while not win32pipe.PeekNamedPipe(pipe, 0)[1] and time.monotonic() < deadline:
                    time.sleep(.02)
            except Exception:
                pass
            finally:
                win32pipe.DisconnectNamedPipe(pipe)


class Development(win32serviceutil.ServiceFramework):
    _svc_name_ = SERVICE
    _svc_display_name_ = "SConnect Development"

    def __init__(self, args):
        super().__init__(args)
        self.stop = threading.Event()

    def SvcStop(self):
        self.ReportServiceStatus(win32service.SERVICE_STOP_PENDING)
        self.stop.set()

    def SvcDoRun(self):
        def worker():
            try:
                serve(Host(self.stop))
            except Exception:
                servicemanager.LogErrorMsg("Development unavailable. Check configuration and isolation.")
                self.stop.set()
        thread = threading.Thread(target=worker, daemon=True)
        thread.start()
        self.stop.wait()
        thread.join(2)


if __name__ == "__main__":
    need(sys.flags.isolated and len(sys.argv) == 1)
    servicemanager.Initialize()
    servicemanager.PrepareToHostSingle(Development)
    servicemanager.StartServiceCtrlDispatcher()
