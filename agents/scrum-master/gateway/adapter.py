"""Hermes a6a70598 platform plugin. A dedicated, non-conversational DM route."""
import asyncio
import hashlib
import json
import os
from pathlib import Path
import socket
import sys
import tempfile
import time

from gateway.config import Platform
from gateway.platforms.base import BasePlatformAdapter, SendResult
from gateway.status import owns_gateway_runtime_lock
from hermes_cli import kanban_db as kb
from hermes_cli.profiles import get_active_profile_name
from hermes_constants import get_hermes_home


def register(ctx):
    ctx.register_platform(name="sconnect", label="SConnect SM", adapter_factory=Adapter,
                          check_fn=lambda: True, validate_config=lambda c: c.enabled,
                          is_connected=lambda c: c.enabled)


class Adapter(BasePlatformAdapter):
    def __init__(self, config):
        super().__init__(config=config, platform=Platform("sconnect"))
        self.folder = Path(__file__).resolve().parent
        self.binding = json.loads((self.folder / "binding.json").read_bytes())
        self.control = Path(self.binding["control"])
        self.pending = asyncio.Event()
        self.task = None
        self.request_id = None
        self.wakes = 0

    def identity(self):
        b = self.binding
        return (socket.gethostname() == b["host"] and get_active_profile_name() == "scrum-master"
                and get_hermes_home().resolve() == Path(b["home"])
                and self.folder == Path(b["home"]) / "plugins" / "sconnect"
                and kb.kanban_home().resolve() == Path(b["kanban_home"])
                and not os.environ.get("HERMES_KANBAN_DB") and not os.environ.get("HERMES_KANBAN_TASK")
                and Path(kb.__file__).resolve().parents[1] == Path(self.config_data()["hermes_source"])
                and owns_gateway_runtime_lock() and not self.gateway_runner.config.multiplex_profiles)

    def config_data(self):
        raw = (self.control / "gateway.json").read_bytes()
        if hashlib.sha256(raw).hexdigest() != self.binding["config_sha256"]:
            raise ValueError("configuration drift")
        return json.loads(raw.decode("utf-8-sig"))

    def ready(self):
        runner = self.gateway_runner
        lock = getattr(runner, "_kanban_dispatcher_lock_handle", None)
        board = self.binding["board"]
        # The native notifier is shared across boards. Keep this root dedicated.
        return (self._running and runner._running and not getattr(runner, "_draining", False)
                and self.identity() and runner.adapters.get(self.platform) is self
                and getattr(runner, "_kanban_notifier_profile", None) == "scrum-master"
                and runner._owns_kanban_dispatcher_lock() and not lock.closed
                and Path(lock.name).resolve() == kb.kanban_home() / "kanban" / ".dispatcher.lock"
                and {m["slug"] for m in kb.list_boards(include_archived=False)} == {"default", board}
                and kb.kanban_db_path(board).is_file()
                and kb.kanban_db_path(board).resolve() == self.expected_db(board))

    def expected_db(self, board):
        root = Path(self.binding["kanban_home"])
        return (root if board == "default" else root / "kanban" / "boards" / board) / "kanban.db"

    async def connect(self, *, is_reconnect=False):
        from hermes_cli.config import load_config
        switches = load_config().get("kanban", {})
        if (not self.identity() or self.task is not None or switches.get("notify_in_gateway") is not True
                or switches.get("dispatch_in_gateway") is not True):
            return False
        self._mark_connected()
        self.task = asyncio.create_task(self.service())
        return True

    async def disconnect(self):
        self._mark_disconnected()
        self.pending.set()
        if self.task:
            await self.task
            self.task = None

    async def send(self, chat_id, content, reply_to=None, metadata=None, **kwargs):
        return SendResult(success=False, error="outbound disabled")

    async def get_chat_info(self, chat_id):
        return {"name": "SConnect", "type": "dm"}

    async def handle_message(self, event):
        source = event.source
        if (event.internal is True and event.turn_origin() == "kanban_wake"
                and source.platform == self.platform and source.profile == "scrum-master"
                and source.chat_type == "dm" and source.chat_id == self.binding["session"]
                and not any((source.thread_id, source.user_id, source.user_id_alt,
                             source.scope_id, source.parent_chat_id))
                and self.task and not self.task.done() and self.ready()):
            self.wakes += 1
            self.pending.set()  # Never parse text or hand it to a model.
            event._gateway_accepted = True

    def health(self, epoch, reason, result):
        with tempfile.NamedTemporaryFile(dir=self.control, delete=False) as f:
            f.write(json.dumps(dict(at=int(time.time()), pid=os.getpid(), epoch=epoch, reason=reason,
                                    result=result, wakes=self.wakes)).encode())
        os.replace(f.name, self.control / "gateway-health.json")

    async def scan(self, epoch):
        process = await asyncio.create_subprocess_exec(
            sys.executable, "-IB", self.binding["entry"], "--gateway-pipe",
            stdin=asyncio.subprocess.PIPE, stdout=asyncio.subprocess.PIPE, stderr=asyncio.subprocess.DEVNULL)
        try:
            request = dict(control=str(self.control), epoch=epoch)
            process.stdin.write(json.dumps(request).encode() + b"\n")
            result = "FAILED"
            while line := await process.stdout.readline():
                code = line.decode("ascii").strip()
                if code == "LIVE?":
                    process.stdin.write((epoch if self.ready() else "STOP").encode() + b"\n")
                    await process.stdin.drain()
                elif code.isidentifier():
                    result = code
            rc = await process.wait()
            return "FAILED" if rc and result in ("WAITING", "CREATED", "CLOSED") else result
        finally:
            if process.returncode is None:
                process.kill()
                await process.wait()

    async def service(self):
        due = 0
        previous = None
        while self._running:
            epoch, reason = None, "startup"
            try:
                state = json.loads((self.control / "gateway-state.json").read_bytes())
                epoch = state.get("epoch") if state.get("enabled") is True else None
                request = self.control / "gateway-request.json"
                req = json.loads(request.read_bytes()) if request.exists() else {}
                manual = epoch and req.get("epoch") == epoch and req.get("id") != self.request_id
                if epoch and self.ready():
                    if self.pending.is_set() or epoch != previous or manual or time.monotonic() >= due:
                        if self.pending.is_set():
                            reason = "wake"
                        elif manual and previous == epoch:
                            reason = "rescan"
                        elif previous == epoch:
                            reason = "periodic"
                        self.pending.clear()
                        self.request_id = req.get("id")
                        self.health(epoch, reason, "SCANNING")
                        result = await self.scan(epoch)
                        self.health(epoch, reason, result)
                        due = time.monotonic() + self.binding["interval"]
                        previous = epoch
                else:
                    self.pending.clear()
                    if epoch:
                        self.health(epoch, reason, "NOT_OWNER")
                    previous = None
            except Exception:
                self.pending.clear()
                try:
                    self.health(epoch, reason, "FAILED")
                except OSError:
                    pass
                due = time.monotonic() + self.binding["interval"]
                previous = epoch
            if self._running:
                try:
                    await asyncio.wait_for(self.pending.wait(), timeout=3)
                except TimeoutError:
                    pass
