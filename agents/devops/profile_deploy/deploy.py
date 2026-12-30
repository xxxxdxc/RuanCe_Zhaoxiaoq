"""Five-profile deployment. Default action only compares files and controlled evidence."""
import argparse
import base64
from contextlib import closing, contextmanager
import hashlib
from itertools import combinations
import json
import os
from pathlib import Path
import secrets
import sqlite3
import subprocess
import sys
import tempfile
import time

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(ROOT / "script/governance"))
sys.path.insert(0, str(HERE))
import profile_gate as gate
from profile_gate import checked, record, require
import windows_host as win

HERMES = "a6a705983d77be85fa50121eb5f7768f4f6c321d"
ROLES = sorted(gate.ROLES)
ACTIONS = {"audit": "audit", "rehearse": "installer", "install": "installer",
           "rollback": "installer", "observe": "observer", "withdraw": "publisher",
           "publish": "publisher"}


def digest(data):
    return hashlib.sha256(data).hexdigest()


def encode(value):
    return (json.dumps(value, sort_keys=True, allow_nan=False) + "\n").encode()


def sha(path):
    return digest(checked(path).read_bytes())


def directory(path):
    return checked(Path(path), directory=True)


def create(path, data):
    with path.open("xb") as stream:
        stream.write(data)
        stream.flush()
        os.fsync(stream.fileno())
    require(sha(path) == digest(data), "write verification failed")


def replace(path, data):
    temp = path.with_name(".sc-" + secrets.token_hex(12))
    stream = temp.open("xb")
    try:
        with stream:
            stream.write(data)
            stream.flush()
            os.fsync(stream.fileno())
        require(sha(temp) == digest(data), "temporary write verification failed")
        os.replace(temp, path)
    except BaseException:
        temp.unlink(missing_ok=True)
        raise


def checkout(path, commit):
    require(not gate.git(path, "rev-parse", "--show-prefix").strip() and
            gate.git(path, "rev-parse", "HEAD").strip() == commit and
            not gate.git(path, "status", "--porcelain", "--untracked-files=all"),
            "version drift or dirty checkout")


def disjoint(paths):
    for left, right in combinations(paths, 2):
        require(not left.is_relative_to(right) and not right.is_relative_to(left),
                "overlapping roots")


def vocabulary(permissions):
    grants = {gate.KNOWLEDGE, gate.LESSONS, *permissions["human_only"]}
    for role in permissions["roles"].values():
        for values in role.values():
            grants.update(values)
    groups = {"SCGrant-" + digest(item.encode())[:16]: item for item in grants}
    require(len(groups) == len(grants), "ambiguous grants")
    return groups


def file_state(path):
    try:
        path.lstat()
    except FileNotFoundError:
        return None
    return sha(path)


def probe_environment(home, isolated):
    env = {k: os.environ[k] for k in ("SystemRoot", "TEMP", "TMP", "WINDIR", "PATH", "COMSPEC")
           if k in os.environ}
    if os.name == "nt":
        # With an unexpanded %SystemDrive%, Windows can create relative cache paths
        # under the role's cwd. Use the OS drive, not a caller-provided path.
        import win32api
        drive = Path(win32api.GetWindowsDirectory()).drive
        require(len(drive) == 2 and drive[0].isascii() and drive[0].isalpha()
                and drive[1] == ":", "unknown Windows system drive")
        env["SystemDrive"] = drive
    env.update(HERMES_HOME=str(home), HERMES_DISABLE_LAZY_INSTALLS="1")
    env.update(dict.fromkeys(("USERPROFILE", "LOCALAPPDATA", "APPDATA", "HOME"), isolated))
    return env


class Site:
    def __init__(self, control, action):
        gate.check_control(ROOT, control)
        self.control = control
        self.host_file = checked(control / "profile-host.json")
        self.host_hash = sha(self.host_file)
        host = self.host = record(self.host_file, self.host_hash)
        self.mode = gate.identity_mode(host)
        self.single = self.mode == "single-user"
        trusted = [win.current()] if self.single else []
        win.protected(self.host_file, trusted)
        ids = self.ids = host["identities"]
        win.principals(host, ACTIONS[action])
        self.publisher = [ids["publisher"]]
        self.installer = [ids["installer"]]
        self.observer = [ids["observer"]]
        win.protected(control, self.publisher)
        require(directory(host["control"]) == control, "control path mismatch")
        self.readback = control / "approval-readback.json"
        self.receipt = control / "profile-observed.json"
        if action == "withdraw":
            return  # revocation must still work with missing runtime or broken checkout
        require(directory(host["rules"]) == ROOT, "rules path mismatch")
        self.root = directory(host["profiles"])
        self.backups = directory(host["backups"])
        self.outbox = directory(host["outbox"])
        self.hermes = directory(host["hermes"])
        self.python = checked(Path(host["python"]))
        require(sha(self.python) == host["python_sha256"], "interpreter changed")
        self.work = {r: directory(host["workspaces"][r]) for r in ROLES}
        disjoint([ROOT, control, self.root, self.backups, self.outbox, self.hermes, *self.work.values()])
        require(all(not gate.git(path, "rev-parse", "--show-prefix").strip()
                    for path in self.work.values()), "role must use worktree root")
        win.protected(self.root, self.installer)
        win.protected(self.outbox, self.observer)
        win.protected(self.hermes, trusted)
        win.protected(self.python, trusted)
        if ACTIONS[action] == "installer":
            win.protected(self.backups, self.installer, private=True)
        self.policy_path = checked(control / "policy.json")
        win.protected(self.policy_path, self.publisher)
        self.policy_hash = sha(self.policy_path)
        p = self.policy = record(self.policy_path, self.policy_hash)
        self.rules = rules = p["rules"]
        self.pin = rules.get("profile_approval_sha256")
        require(p["wake"]["profile"] == "scrum-master" and
                {"devops", "qa", "architect"} <= set(p["roles"]) <= gate.ROLES and
                all(cfg["assignee"] == r and directory(cfg["workspace"]) == self.work[r]
                    for r, cfg in p["roles"].items()), "SM routing mismatch")
        self.rules_sha = rules["rules_sha"]
        checkout(ROOT, self.rules_sha)
        checkout(self.hermes, HERMES)
        self.permissions = record(ROOT / "standards/permissions.yaml")
        self.groups = {} if self.single else vocabulary(self.permissions)
        self.source = {r: gate.inventory(ROOT / "agents" / r) for r in ROLES}
        self.files = {f"{role}/{name}": value for role, files in self.source.items()
                      for name, value in files.items()}
        self.approval_path = control / "profile-approval.json"
        self.runtime = control / "profile-runtime.json"

    def scan(self):
        states, extras, missing = {}, {}, []
        for role in ROLES:
            folder = directory(self.root / role)
            win.protected(folder, self.installer)
            children = {p.name for p in folder.iterdir()}
            require("SOUL.md" in children or not (folder / "SOUL.md").exists(), "SOUL case")
            skills = folder / "skills"
            if "skills" in children:
                win.protected(directory(skills), self.installer)
                for child in skills.iterdir():
                    if child.name in {".usage.json", ".usage.json.lock"}:
                        win.protected(checked(child), self.installer)
                        continue  # Hermes telemetry and skill locks, never skill payloads
                    rel = f"{role}/skills/{child.name}/SKILL.md"
                    if rel not in self.files:
                        checked(child, directory=child.is_dir())
                        extras.setdefault(role, []).append(digest(child.name.encode()))
                    else:
                        win.protected(directory(child), self.installer)
                        names = {p.name for p in child.iterdir()}
                        require(names <= {"SKILL.md"}, "preserve and review skill attachments")
            else:
                require(not skills.exists(), "skills case")
                missing.append(f"{role}/skills")
            for name in self.source[role]:
                rel = f"{role}/{name}"
                path = self.root / rel
                if name != "SOUL.md":
                    if path.parent.exists():
                        win.protected(directory(path.parent), self.installer)
                        require(path.parent.name in {p.name for p in skills.iterdir()}, "skill case")
                    else:
                        missing.append(str(Path(rel).parent.as_posix()))
                states[rel] = file_state(path)
                if states[rel] is not None:
                    win.protected(path, self.installer)
        return dict(files=states, missing=sorted(missing), extras={r: sorted(v) for r, v in extras.items()})

    def approve(self):
        win.protected(checked(self.approval_path), [self.ids["leader"]],
                      owner=None if self.single else self.ids["leader"])
        a = record(self.approval_path, self.pin)
        rules = self.rules
        require(all(map(gate.text, [self.pin, rules["leader"], rules["approval_source"],
                                    rules["profile_source"], rules["profile_approval_ref"],
                                    self.policy["board"]])) and
                a["by"] == rules["leader"] and a["by"] not in ROLES and
                a["source"] == rules["approval_source"] != rules["profile_source"] and
                a["ref"] == rules["profile_approval_ref"] and a["scope"] == "profiles" and
                a["decision"] == "approved" and a["rules_sha"] == self.rules_sha and
                a["board"] == self.policy["board"] and set(a["profiles"]) == gate.ROLES,
                "human approval mismatch")
        d = a["deployment"]
        require(d["host_sha256"] == self.host_hash and type(d["expires_at"]) is int
                and d["expires_at"] > time.time(), "host or approval expiry")
        for role, expected in a["profiles"].items():
            gate.check_role(role, self.permissions, expected, expected)
            require(expected["files"] == self.source[role], "unapproved source")
        return a

    def stable(self):
        checkout(ROOT, self.rules_sha)
        checkout(self.hermes, HERMES)
        require(sha(self.python) == self.host["python_sha256"], "interpreter changed")
        require(self.policy_hash == sha(self.policy_path) and self.host_hash == sha(self.host_file)
                and self.pin == sha(self.approval_path), "changed authorization")
        self.approve()

    def audit(self):
        state = self.scan()
        report = dict(rules_sha=self.rules_sha, host_sha256=self.host_hash,
                      before_sha256=digest(encode(state)), approval_sha256=self.pin,
                      approval_actual_sha256=file_state(self.approval_path),
                      hermes_sha=HERMES, directories="checked",
                      extra_counts={r: len(v) for r, v in state["extras"].items()},
                      files={k: [state["files"][k], v] for k, v in self.files.items()},
                      identity_mode=self.mode, grants=self.host["role_permissions"] if self.single else self.groups,
                      runtime="unverified")
        try:
            approved = self.approve()
            report["approval"] = "verified"
            report["before_matches"] = approved["deployment"]["before_sha256"] == report["before_sha256"]
        except (OSError, ValueError, KeyError, TypeError, gate.Blocked):
            report["approval"] = "blocked"
            return report
        report["roles"] = {}
        observed = {}
        try:
            pin = record(self.readback)["profiles"]
            prior = record(self.runtime, pin["sha256"])
            if prior["ref"] == pin["ref"] and prior["source"] == self.rules["profile_source"]:
                observed = prior["profiles"]
        except (OSError, ValueError, KeyError, TypeError, gate.Blocked):
            pass
        for role, expected in approved["profiles"].items():
            fields = ("provider", "model", "tools", "permissions", "files")
            def matches(field):
                if not isinstance(observed, dict) or not isinstance(observed.get(role), dict):
                    return False
                actual = observed[role].get(field)
                if field in ("tools", "permissions"):
                    return (isinstance(actual, list) and all(map(gate.text, actual))
                            and sorted(actual) == sorted(expected[field]))
                return actual == expected[field]

            report["roles"][role] = {
                "approved": {k: expected[k] for k in fields if k != "files"},
                "snapshot_missing_or_different": [k for k in fields if not matches(k)],
                ("permission_match" if self.single else "group_match"):
                    self.grants(role) == sorted(expected["permissions"])}
        try:
            gate.preflight(ROOT, self.control)
            report["runtime"] = "gate-match"
        except gate.Blocked:
            pass
        return report

    def grants(self, role):
        if self.single:
            return sorted(self.host["role_permissions"][role])
        return win.grants(self.ids[role], self.groups)

    def offline(self):
        win.idle(self.host)
        if self.readback.exists():
            require("profiles" not in record(self.readback), "withdraw previous readback first")

    def ready(self):
        state = self.scan()
        require(state["files"] == self.files and not state["extras"], "incomplete or extra skills")
        return state

    def install(self, confirm, rehearsal):
        approval = self.approve()
        plan = approval["deployment"]
        require(rehearsal or (confirm == self.pin and plan["install"] is True),
                "explicit approved install required")
        for role in ROLES:
            require(self.grants(role) == sorted(approval["profiles"][role]["permissions"]),
                    "role grant drift")
        before = self.scan()
        require(not before["extras"], "preserve and review additional skills")
        changed = [p for p in self.files if before["files"][p] != self.files[p]]
        if not changed:
            return {"status": "unchanged"}
        require(plan["before_sha256"] == digest(encode(before)), "unapproved local changes")
        self.offline()
        run = secrets.token_hex(16)
        backup = self.backups / run
        backup.mkdir()
        win.protected(backup, self.installer, private=True)
        for name in changed:
            if before["files"][name] is not None:
                original = checked(self.root / name).read_bytes()
                require(digest(original) == before["files"][name], "preimage drift")
                create(backup / digest(name.encode()), original)
            content = checked(ROOT / "agents" / name).read_bytes()
            require(digest(content) == self.files[name], "source changed")
            create(backup / ("new-" + digest(name.encode())), content)
        create(backup / "journal.json", encode(dict(before=before, approval=self.pin,
                                                    rehearsal=rehearsal)))
        if rehearsal:
            return dict(status="rehearsed", run=run)
        require(before == self.scan(), "deployment raced")
        self.stable()
        self.offline()
        try:
            for name in changed:
                source = checked(backup / ("new-" + digest(name.encode()))).read_bytes()
                require(digest(source) == self.files[name], "staging changed")
                path = self.root / name
                path.parent.mkdir(parents=True, exist_ok=True)
                directory(path.parent)
                require(file_state(path) == before["files"][name], "target changed")
                replace(path, source)
            self.ready()
            self.stable()
            self.offline()
            create(backup / "done", b"installed")
        except BaseException:
            try:
                self.restore(backup, before)
            except BaseException:
                raise gate.Blocked(f"manual recovery required {run}") from None
            raise gate.Blocked(f"rolled back {run}") from None
        return dict(status="installed", run=run)

    def rollback(self, run, confirm):
        plan = self.approve()["deployment"]
        require(confirm == self.pin and run and len(run) == 32
                and all(c in "0123456789abcdef" for c in run), "invalid rollback request")
        backup = directory(self.backups / run)
        win.protected(backup, self.installer, private=True)
        journal = record(backup / "journal.json")
        before = journal["before"]
        require(journal["approval"] == self.pin and journal["rehearsal"] is False
                and digest(encode(before)) == plan["before_sha256"] and plan["install"] is True,
                "rollback not authorized")
        self.restore(backup, before)
        return dict(status="restored", run=run)

    def restore(self, backup, before):
        self.offline()
        state = self.scan()
        require(not state["extras"] and set(before["files"]) == set(self.files), "unexpected files")
        undo = {}
        for name, old in before["files"].items():
            now = state["files"][name]
            if now == old:
                continue
            require(now == self.files[name], "refuse to overwrite newer work")
            data = None if old is None else checked(backup / digest(name.encode())).read_bytes()
            require(data is None or digest(data) == old, "damaged backup")
            undo[name] = data
        for name, data in reversed(list(undo.items())):
            path = self.root / name
            require(sha(path) == self.files[name], "rollback raced")
            if data is None:
                path.unlink()
            else:
                replace(path, data)
        for name in reversed(before["missing"]):
            require(name in {str(Path(p).parent.as_posix()) for p in self.files} |
                    {f"{r}/skills" for r in ROLES}, "invalid backup directory")
            path = self.root / name
            if path.exists():
                directory(path).rmdir()  # empty and created by this install
        require(before == self.scan(), "recovery incomplete")

    def launch(self, role):
        home = self.root / role
        win.protected(checked(home / "config.yaml"), self.installer)
        challenge = secrets.token_hex(32)
        with tempfile.TemporaryDirectory() as isolated:
            data = subprocess.run(
                [str(self.python), "-I", "-B", str(HERE / "probe.py"), str(self.hermes), challenge],
                cwd=self.work[role], env=probe_environment(home, isolated),
                stdin=subprocess.DEVNULL, stderr=subprocess.DEVNULL,
                stdout=subprocess.PIPE, check=True, timeout=90).stdout
        live = json.loads(data, object_pairs_hook=gate.unique)
        require(live.pop("challenge") == challenge and directory(live.pop("home")) == home
                and directory(live.pop("workspace")) == self.work[role]
                and live["profile"] == role, "session binding mismatch")
        return live

    def clean_workspaces(self):
        for role, root in self.work.items():
            require(not gate.git(directory(root), "status", "--porcelain", "--untracked-files=all"),
                    f"dirty {role} workspace")

    def observe(self):
        approval = self.approve()
        self.ready()
        self.offline()
        self.clean_workspaces()
        now = int(time.time())
        ref = secrets.token_hex(16)
        batch = self.outbox / ref
        batch.mkdir()
        win.protected(batch, self.observer)
        if self.single:
            configs = gate.config_hashes(self.host)
        profiles, sessions = {}, {}
        for role in ROLES:
            live = self.launch(role)
            session, pid = live.pop("session"), live.pop("pid")
            require(gate.text(session) and type(pid) is int and pid > 0, "missing process evidence")
            sessions[role] = dict(pid=pid, session_sha256=digest(session.encode()))
            files = live.pop("originals")
            require(set(files) == set(self.source[role]), "incomplete loaded originals")
            for name, data in files.items():
                target = batch / "loaded" / role / name
                target.parent.mkdir(parents=True, exist_ok=True)
                raw = base64.b64decode(data, validate=True)
                require(digest(raw) == sha(self.root / role / name), "loaded bytes changed")
                create(target, raw)
            live["files"] = gate.inventory(batch / "loaded" / role)
            live["permissions"] = self.grants(role)
            gate.check_role(role, self.permissions, approval["profiles"][role], live)
            require(live["files"] == self.source[role], "unapproved originals")
            profiles[role] = live
        self.clean_workspaces()
        self.ready()
        self.stable()
        expiry = min(approval["deployment"]["expires_at"], now + 600)
        require(expiry > time.time(), "probe expired")
        runtime = dict(source=self.rules["profile_source"], ref=ref, approval_ref=approval["ref"],
                       expires_at=expiry, board=self.policy["board"], rules_sha=self.rules_sha,
                       profiles=profiles, sessions=sessions, observed_at=now, hermes_sha=HERMES,
                       approval_sha256=self.pin, observer=self.ids["observer"])
        if self.single:
            require(configs == gate.config_hashes(self.host), "Profile configuration drift")
            runtime.update(identity_mode=self.mode, config_sha256=configs)
        data = encode(runtime)
        create(batch / self.runtime.name, data)
        if self.single:
            if self.receipt.exists():
                win.protected(checked(self.receipt), self.observer)
            replace(self.receipt, encode(dict(ref=ref, sha256=digest(data))))
        return dict(status="observed", run=ref)

    @contextmanager
    def publishing(self):
        mutex = self.control / "reconcile-lock.sqlite"
        if mutex.exists():
            checked(mutex)
        with closing(sqlite3.connect(mutex, timeout=5)) as lock:
            lock.execute("BEGIN IMMEDIATE")
            win.protected(checked(self.readback), self.publisher)
            yield record(self.readback)

    def withdraw(self):
        with self.publishing() as prior:
            if "profiles" in prior:
                prior.pop("profiles")
                replace(self.readback, encode(prior))
        return dict(status="withdrawn")

    def publish(self, run):
        require(run and len(run) == 32 and all(c in "0123456789abcdef" for c in run),
                "invalid observation")
        approval = self.approve()
        batch = directory(self.outbox / run)
        owner = None if self.single else self.ids["observer"]
        win.protected(batch, self.observer, owner=owner)
        runtime = checked(batch / self.runtime.name)
        win.protected(runtime, self.observer, owner=owner)
        data = runtime.read_bytes()
        if self.single:
            win.protected(checked(self.receipt), self.observer)
            require(record(self.receipt) == dict(ref=run, sha256=digest(data)), "observation changed")
        live = json.loads(data, object_pairs_hook=gate.unique)
        require(live["ref"] == run and live["approval_sha256"] == self.pin
                and live["observer"] == self.ids["observer"] and live["hermes_sha"] == HERMES
                and set(live["sessions"]) == gate.ROLES and live["observed_at"] <= time.time()
                < live["expires_at"] <= min(live["observed_at"] + 600,
                                           approval["deployment"]["expires_at"]),
                "untrusted observation")
        self.ready()
        with self.publishing() as prior:
            require("profiles" not in prior, "withdraw previous readback first")
            stage = self.control / ("profile-" + run)
            stage.mkdir()  # never reuse a previously published run, even after withdrawal
            for path in (self.policy_path, self.approval_path, self.host_file):
                create(stage / path.name, path.read_bytes())
            create(stage / self.runtime.name, data)
            require({p.name for p in directory(batch / "loaded").iterdir()} == gate.ROLES,
                    "unknown profile evidence")
            for role in ROLES:
                folder = directory(batch / "loaded" / role)
                require({p.name for p in folder.iterdir()} == {"SOUL.md", "skills"}
                        and gate.inventory(folder) == self.source[role]
                        and self.grants(role) == sorted(live["profiles"][role]["permissions"]),
                        "stale role evidence")
                for name in self.source[role]:
                    origin = checked(folder / name)
                    win.protected(origin, self.observer, owner=owner)
                    target = stage / "loaded" / role / name
                    target.parent.mkdir(parents=True, exist_ok=True)
                    create(target, origin.read_bytes())
            readback = dict(prior, profiles=dict(ref=run, sha256=sha(stage / self.runtime.name)))
            create(stage / self.readback.name, encode(readback))
            gate.preflight(ROOT, stage, staging_for=self.control)
            self.stable()
            self.ready()
            require(record(self.readback) == prior, "readback changed")
            old = self.control / "loaded"
            if old.exists():
                directory(old).rename(stage / "previous-loaded")
            if self.runtime.exists():
                checked(self.runtime).rename(stage / "previous-runtime.json")
            (stage / "loaded").rename(old)
            (stage / self.runtime.name).rename(self.runtime)
            # The commit point is the pin. Before this point every failure keeps SM blocked.
            try:
                replace(self.readback, encode(readback))
                gate.preflight(ROOT, self.control)
            except BaseException:
                replace(self.readback, encode(prior))
                raise
        return dict(status="published", run=run)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--control-dir", required=True, type=Path)
    parser.add_argument("action", nargs="?", choices=ACTIONS, default="audit")
    parser.add_argument("--confirm", help="full human approval digest")
    parser.add_argument("--run", help="backup or observation id")
    args = parser.parse_args()
    try:
        if args.action == "audit":
            result = Site(args.control_dir, args.action).audit()
        else:
            gate.check_control(ROOT, args.control_dir)
            with win.lease(checked(args.control_dir / "profile.lock")):
                site = Site(args.control_dir, args.action)
                if args.action in {"install", "rehearse"}:
                    result = site.install(args.confirm, args.action == "rehearse")
                elif args.action == "rollback":
                    result = site.rollback(args.run, args.confirm)
                elif args.action == "publish":
                    result = site.publish(args.run)
                elif args.action == "withdraw":
                    result = site.withdraw()
                else:
                    result = site.observe()
        print(encode(result).decode(), end="")
        return int(result.get("approval") == "blocked")
    except Exception as error:
        reason = str(error) if isinstance(error, gate.Blocked) else type(error).__name__
        print(f"PROFILE_BLOCKED {args.action}: {reason}. Keep dispatch paused.")
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
