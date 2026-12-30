"""Deploy the SConnect SM adapter. Never start a Gateway, daemon or worker."""
import argparse
from contextlib import closing
import hashlib
import json
import os
from pathlib import Path
import re
import secrets
import socket
import sqlite3
import sys
import tempfile
import time

HERE = Path(__file__).resolve().parent
REPO = HERE.parents[2]
sys.path.insert(0, str(HERE.parent / "s1"))
import resume
from resume import profile_gate as pg

REV = "a6a705983d77be85fa50121eb5f7768f4f6c321d"
SM = "scrum-master"
NAME = "sconnect"
STATE = "gateway-state.json"
HEALTH = "gateway-health.json"


class Stop(Exception):
    pass


def need(ok, reason):
    if not ok:
        raise Stop(reason)


def digest(path):
    return hashlib.sha256(pg.checked(path).read_bytes()).hexdigest()


def save(path, obj):
    with tempfile.NamedTemporaryFile(dir=path.parent, delete=False) as f:
        f.write(json.dumps(obj).encode())
    os.replace(f.name, path)


def config(control):
    cfg = pg.record(control / "gateway.json")
    need(cfg["host"] == socket.gethostname() and Path(cfg["control"]) == control
         and Path(cfg["checkout"]) == REPO and cfg["profile"] == SM, "IDENTITY")
    need(type(cfg["interval"]) is int and 30 <= cfg["interval"] <= 3600
         and re.fullmatch("[a-z0-9][a-z0-9_-]*", cfg["board"])
         and "s1r" not in cfg["board"].lower()
         and re.fullmatch("[a-z0-9][a-z0-9_-]{7,63}", cfg["session"]), "ROUTE")
    home = pg.checked(Path(cfg["home"]), True)
    need(home.parts[-2:] == ("profiles", SM), "PROFILE")
    pg.checked(Path(cfg["kanban_home"]), True)
    return cfg


def package(control, cfg):
    binding = dict(control=str(control), entry=str(HERE / "manage.py"),
                   config_sha256=digest(control / "gateway.json"), **{
                       k: cfg[k] for k in ("home", "kanban_home", "host", "session", "board", "interval")})
    return {"binding.json": json.dumps(binding, sort_keys=True).encode(),
            "__init__.py": (HERE / "adapter.py").read_bytes(),
            "plugin.yaml": (HERE / "plugin.yaml").read_bytes()}


def installed(control, cfg):
    folder = Path(cfg["home"]) / "plugins" / NAME
    for name, data in package(control, cfg).items():
        need(pg.checked(folder / name).read_bytes() == data, "INSTALL_DRIFT")
    return folder


def validate(control, cfg, pin):
    """Read the deployment approval separately from the formal start and D1."""
    approval = pg.record(control / "gateway-approval.json", pin)
    need(approval["config_sha256"] == digest(control / "gateway.json")
         and config(control) == cfg, "CONFIG_DRIFT")
    policy = pg.record(control / "policy.json", approval["policy_sha256"])
    rules = policy["rules"]
    need(approval["scope"] == "gateway-wake" and approval["decision"] == "approved"
         and approval["source"] == rules["approval_source"] and approval["by"] == rules["leader"]
         and pg.text(approval["ref"]) and type(approval["expires_at"]) is int
         and approval["expires_at"] > time.time(), "APPROVAL")
    need(policy["board"] == cfg["board"] and policy["wake"] == {
        "profile": SM, "platform": NAME, "chat_id": cfg["session"]}, "ROUTE")
    delivery = policy.get("delivery") or {}
    need(delivery.get("mode") == "auto" and delivery.get("rounds") == ["S1", "S2", "S3", "S4"]
         and pg.text(delivery.get("reviewer_ref")), "HOLD")
    need(set(policy["roles"]) == pg.ROLES - {SM}, "ROLES")
    reader = Path(delivery["reader"])
    need(reader.suffix.lower() not in (".bat", ".cmd")
         and "sha256:" + digest(reader) == delivery["reader_sha256"], "READER")
    exe = Path(cfg["hermes"])
    need(exe.name.lower() in ("hermes.exe", "hermes") and digest(exe) == cfg["hermes_sha256"], "CLI")
    src = pg.checked(Path(cfg["hermes_source"]), True)
    need(pg.git(src, "rev-parse", "HEAD").strip() == REV
         and not pg.git(src, "status", "--porcelain", "-uno"), "HERMES_VERSION")
    installed(control, cfg)
    actual, rb = pg.preflight(REPO, control, gateway=cfg)
    need(actual == policy and approval["ref"] not in (
        rb["start_approval"]["ref"], rb["d1"]["ref"], rules["profile_approval_ref"]), "SCOPE")
    return policy, rb


def start_gate(policy, rb):
    resume.gate("baseline-start", dict(mode="formal", sprint="S1", board=policy["board"],
                baseline_sha=policy["baseline_sha"], policy=policy["rules"],
                start_approval=rb["start_approval"], d1=rb["d1"]))


def disable(control):
    save(control / STATE, {"enabled": False})


def manage(action, control):
    pg.check_control(REPO, control)
    if action in ("disable", "uninstall"):
        disable(control)  # Always possible even when approvals or the installation are broken.
        if action == "disable":
            return "PAUSED"
    cfg = config(control)
    home = Path(cfg["home"])
    if action == "install":
        plugin_dir = home / "plugins"
        plugin_dir.mkdir(exist_ok=True)
        pg.checked(plugin_dir, True)
        need(not (plugin_dir / NAME).exists(), "OCCUPIED")
        disable(control)
        stage = Path(tempfile.mkdtemp(prefix=".sconnect-", dir=home))
        for name, data in package(control, cfg).items():
            (stage / name).write_bytes(data)
        stage.rename(plugin_dir / NAME)
        return "INSTALLED_PAUSED"
    folder = installed(control, cfg)
    if action == "uninstall":
        backup = home / ("sconnect-disabled-" + secrets.token_hex(8))
        folder.rename(backup)
        return "UNINSTALLED " + backup.name
    if action == "enable":
        disable(control)
        pin = digest(control / "gateway-approval.json")
        policy, rb = validate(control, cfg, pin)
        start_gate(policy, rb)
        save(control / STATE, dict(enabled=True, approval=pin, epoch=secrets.token_hex(16)))
        return "ARMED_PENDING_GATEWAY"
    state = pg.record(control / STATE)
    if state["enabled"] is not True:
        return "PAUSED"
    if action == "rescan":
        # A request to the owning Gateway only. No CLI dispatch path.
        save(control / "gateway-request.json", dict(epoch=state["epoch"], id=secrets.token_hex(16)))
        return "REQUESTED"
    health = pg.record(control / HEALTH)
    need(health["epoch"] == state["epoch"] and 0 <= time.time() - health["at"] <= cfg["interval"] + 30,
         "STALE")
    need(health["result"] in ("WAITING", "CREATED", "CLOSED"), "UNHEALTHY " + health["result"])
    need(pg.record(home / "gateway.lock")["pid"] == health["pid"], "STALE")
    validate(control, cfg, state["approval"])
    return json.dumps(health)


class BoundBoard(resume.Hermes):
    def __init__(self, cfg, guard):
        super().__init__(cfg["hermes"], cfg["board"], SM)
        self.guard = guard

    def call(self, *args, **kwargs):
        # list can recompute ready. Check before it as well as create/subscribe.
        if args[0] in ("list", "create", "notify-subscribe"):
            self.guard()
        data = super().call(*args, **kwargs)
        if args[0] == "notify-list":
            need(len(data) <= 1 and all(
                s["platform"] == NAME and s["chat_id"] == self.session and not s.get("thread_id")
                and s["notifier_profile"] == SM and s["delivery_mode"] == "wake"
                and s["chat_type"] == "dm" and not s.get("user_id") for s in data), "SUBSCRIPTION")
        return data

    def subscribe(self, card_id, wake):
        self.session = wake["chat_id"]
        super().subscribe(card_id, wake)


def check_board(cfg):
    # Native list recomputes ready. Refuse quarantined work BEFORE the first list.
    root, board = Path(cfg["kanban_home"]), cfg["board"]
    selected = root if board == "default" else root / "kanban" / "boards" / board
    for directory in {root, selected}:
        db = directory / "kanban.db"
        if directory != selected and not db.exists():
            continue
        with closing(sqlite3.connect(pg.checked(db).as_uri() + "?mode=ro", uri=True)) as conn:
            if directory != selected:
                need(not conn.execute("SELECT 1 FROM tasks LIMIT 1").fetchone(), "OTHER_BOARD")
                continue
            need(not conn.execute("SELECT 1 FROM tasks WHERE upper(title) LIKE '%S1R%' "
                                  "OR status IN ('blocked', 'archived') LIMIT 1").fetchone(), "QUARANTINE")
            conn.row_factory = sqlite3.Row
            for row in conn.execute("SELECT * FROM kanban_notify_subs"):
                need(row["platform"] == NAME and row["chat_id"] == cfg["session"]
                     and row["notifier_profile"] == SM and row["delivery_mode"] == "wake"
                     and row["chat_type"] == "dm" and not row["thread_id"]
                     and not row["user_id"] and not row["user_id_alt"]
                     and not row["delivery_metadata"], "SUBSCRIPTION")


def check_parent(control, cfg, epoch):
    # The child runs with the Gateway interpreter. A Windows venv launcher can be
    # an intermediate parent, so check the full process chain and the native lock.
    import psutil
    owner = pg.record(Path(cfg["home"]) / "gateway.lock")
    current = pg.record(control / HEALTH)
    need(owner["pid"] == current["pid"] and not owner.get("purpose")
         and current["epoch"] == epoch and current["result"] == "SCANNING"
         and current["pid"] in {p.pid for p in psutil.Process().parents()}, "NOT_OWNER")


def scan(control, epoch):
    pg.check_control(REPO, control)
    state = pg.record(control / STATE)
    need(state.get("enabled") is True and state["epoch"] == epoch, "PAUSED")
    cfg = config(control)
    check_parent(control, cfg, epoch)
    with closing(sqlite3.connect(control / "reconcile-lock.sqlite", timeout=60)) as lock:
        lock.execute("BEGIN IMMEDIATE")
        policy, rb = validate(control, cfg, state["approval"])
        start_gate(policy, rb)

        def guard():
            need(validate(control, cfg, state["approval"]) == (policy, rb)
                 and pg.record(control / STATE) == state, "CHANGED")
            # The live parent checks Gateway ownership immediately before each mutation.
            check_parent(control, cfg, epoch)
            check_board(cfg)
            print("LIVE?", flush=True)
            need(input() == epoch and pg.record(control / STATE) == state, "NOT_OWNER")

        board = BoundBoard(cfg, guard)
        outcome = resume.reconcile(board, policy, rb, control / "evidence")
        return outcome.split()[0]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("action", choices=["install", "enable", "status", "disable", "rescan", "uninstall"])
    parser.add_argument("--control-dir", required=True, type=Path)
    args = parser.parse_args()
    print(manage(args.action, args.control_dir))


if __name__ == "__main__":
    try:
        if sys.argv[1:] == ["--gateway-pipe"]:
            request = json.loads(input())
            print(scan(Path(request["control"]), request["epoch"]))
        else:
            main()
    except Stop as exc:
        print(exc)
        sys.exit(1)
    except pg.Blocked:
        print("BLOCKED_PROFILE_OR_PATH")
        sys.exit(1)
    except resume.Blocked:
        print("BLOCKED_DELIVERY")
        sys.exit(1)
    except (Exception, KeyboardInterrupt) as exc:
        # Never forward subprocess output, paths, evidence or private refs.
        print("BLOCKED_" + type(exc).__name__)
        sys.exit(1)
