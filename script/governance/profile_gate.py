"""Read-only comparison for the SM control directory. Never installs or starts a Profile."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import stat
import subprocess
import time


ROLES = {"scrum-master", "architect", "developer", "qa", "devops"}
HOST_DUTIES = {"leader", "installer", "observer", "publisher"}
KNOWLEDGE = "knowledge:write"
LESSONS = "lessons:propose"


class Blocked(Exception):
    pass


def require(condition, reason):
    if not condition:
        raise Blocked(reason)


def text(value):
    return isinstance(value, str) and bool(value.strip())


def unique(pairs):
    result = dict(pairs)
    require(len(result) == len(pairs), "duplicate JSON key")
    return result


def checked(path, directory=False):
    # Inspect ancestors too. resolve() alone would hide junctions and in-tree links.
    require(path.is_absolute() and ".." not in path.parts, "unsafe path")
    for part in (*reversed(path.parents), path):
        info = part.lstat()
        require(not stat.S_ISLNK(info.st_mode) and
                not getattr(info, "st_file_attributes", 0) & stat.FILE_ATTRIBUTE_REPARSE_POINT,
                "link or reparse point")
    require(stat.S_ISDIR(info.st_mode) if directory else
            stat.S_ISREG(info.st_mode) and info.st_nlink == 1, "unexpected file type or hard link")
    return path


def record(path, pin=None):
    data = checked(path).read_bytes()
    if pin is not None:
        require(hashlib.sha256(data).hexdigest() == pin, "controlled digest mismatch")
    obj = json.loads(data.decode("utf-8-sig"), object_pairs_hook=unique)
    require(isinstance(obj, dict), "invalid record")
    return obj


def check_control(repo, control):
    try:
        checked(control, directory=True)
        require(not control.is_relative_to(repo), "use external SM control directory")
    except OSError:
        raise Blocked("unavailable control directory") from None


def git(repo, *args):
    return subprocess.run(["git", "--no-optional-locks", *args], cwd=repo, capture_output=True, timeout=30,
                          check=True).stdout.decode("utf-8")


def inventory(root, *, installed=False):
    skills = checked(root / "skills", directory=True)
    paths = ["SOUL.md"]
    for folder in skills.iterdir():
        if installed and folder.name in {".usage.json", ".usage.json.lock"}:
            checked(folder)
            continue
        require(re.fullmatch("[a-z0-9-]+", folder.name) and
                [p.name for p in checked(folder, directory=True).iterdir()] == ["SKILL.md"],
                "unexpected skill layout")
        paths.append(f"skills/{folder.name}/SKILL.md")
    require(len(paths) > 1, "empty skill inventory")
    return {p: hashlib.sha256(checked(root / p).read_bytes()).hexdigest() for p in paths}


def identity_mode(host):
    mode = host.get("identity_mode", "dedicated")
    require(mode in ("dedicated", "single-user"), "unknown identity mode")
    ids = host["identities"]
    require(isinstance(ids, dict) and set(ids) == ROLES | HOST_DUTIES
            and all(map(text, ids.values())), "identity mapping incomplete")
    if mode == "single-user":
        require(len(set(ids.values())) == 1, "single-user requires one SID")
        grants = host.get("role_permissions")
        require(isinstance(grants, dict) and set(grants) == ROLES and all(
            isinstance(items, list) and items and all(map(text, items))
            and len(items) == len(set(items)) for items in grants.values()),
            "incomplete role permissions")
    else:
        require(len(set(ids.values())) == len(ids) and "role_permissions" not in host,
                "dedicated user SIDs required")
    return mode


def config_hashes(host):
    return {r: hashlib.sha256(checked(Path(host["profiles"]) / r / "config.yaml").read_bytes()).hexdigest()
            for r in ROLES}


def check_deployment(repo, control, policy, approved, live, pin, gateway, staging_for):
    # Older, independent offline collectors have no Windows host mapping.
    path = control / "profile-host.json"
    if "deployment" not in approved and not path.exists() and "identity_mode" not in live:
        return
    plan = approved["deployment"]
    require(text(plan["host_sha256"]), "missing host pin")
    host = record(path, plan["host_sha256"])
    mode = identity_mode(host)
    require(live.get("identity_mode", "dedicated") == mode, "identity mode mismatch")
    if mode == "dedicated":
        return
    run = pin["ref"]
    root = checked(Path(host["control"]), directory=True)
    require(re.fullmatch("[0-9a-f]{32}", run) and Path(host["rules"]) == repo
            and (control == root if staging_for is None else
                 staging_for == root and control == root / ("profile-" + run)),
            "wrong deployment directory or run")
    if gateway is not None:
        require(Path(gateway["home"]) == Path(host["profiles"]) / "scrum-master"
                and Path(gateway["hermes_source"]) == Path(host["hermes"]), "Gateway Profile mismatch")
    # Check the last completed observation and its original, even during staging.
    # A compromised operator with write access to all sources remains trusted.
    receipt = record(root / "profile-observed.json")
    require(receipt == {"ref": run, "sha256": pin["sha256"]}
            and live["approval_sha256"] == policy["rules"]["profile_approval_sha256"]
            and live["observer"] == host["identities"]["observer"]
            and type(live["observed_at"]) is int and type(plan["expires_at"]) is int
            and live["observed_at"] <= time.time() < live["expires_at"]
            <= min(plan["expires_at"], live["observed_at"] + 600), "untrusted observation")
    record(Path(host["outbox"]) / run / "profile-runtime.json", pin["sha256"])
    sessions = live["sessions"]
    require(set(sessions) == ROLES and all(
        type(s["pid"]) is int and s["pid"] > 0 and re.fullmatch("[0-9a-f]{64}", s["session_sha256"])
        for s in sessions.values()) and len({s["session_sha256"] for s in sessions.values()}) == len(ROLES),
        "missing or reused session")
    require(live["config_sha256"] == config_hashes(host), "Profile configuration drift")
    work = {r: checked(Path(host["workspaces"][r]), directory=True) for r in ROLES}
    require(len(set(work.values())) == len(ROLES) and all(
        Path(cfg["workspace"]) == work[r] for r, cfg in policy["roles"].items()),
        "SM workspace mismatch")
    for role in ROLES:
        profile = live["profiles"][role]
        require(sorted(profile["permissions"]) == sorted(host["role_permissions"][role])
                and inventory(Path(host["profiles"]) / role, installed=True) == profile["files"],
                "installed Profile or grant drift")


def check_role(role, policy, approved, live):
    fields = {"profile", "model", "provider", "tools", "permissions", "files"}
    require(set(approved) == set(live) == fields and approved["profile"] == live["profile"] == role,
            f"{role} Profile identity or fields")
    for key in ("model", "provider"):
        require(text(approved[key]) and approved[key] == live[key], f"{role} {key} mismatch")
    for key in ("tools", "permissions"):
        for values in (approved[key], live[key]):
            require(isinstance(values, list) and values and all(map(text, values))
                    and len(set(values)) == len(values), f"{role} incomplete {key}")
        require(set(approved[key]) == set(live[key]), f"{role} {key} mismatch")
    rules = policy["roles"][role]
    grants = set(live["permissions"])
    require(grants <= {*rules["writes"], *rules.get("restricted", []), KNOWLEDGE, LESSONS}
            and grants.isdisjoint(policy["human_only"]) and grants.isdisjoint(rules.get("deny", [])),
            f"{role} unauthorized permission")


def check_knowledge(tree, sha, role, grants):
    """A dedicated knowledge change may only contain non-executable data pages."""
    checked(tree, directory=True)
    require(not git(tree, "rev-parse", "--show-prefix").strip(), "use worktree root")
    paths = set(git(tree, "ls-files", "--others", "-z").split("\0")[:-1])
    for target in (["HEAD"], ["--cached"], []):
        diff = git(tree, "diff", "--raw", "-z", "--no-renames", sha, *target).split("\0")[:-1]
        for header, name in zip(diff[::2], diff[1::2]):
            require(header.split()[1] == "100644" and header.endswith((" A", " M")),
                    "knowledge cannot delete, link or execute")
            require(not name.startswith("docs/lessons/") or header.endswith(" A"),
                    "lesson changes require the human maintainer")
            paths.add(name)
    require(paths, "no knowledge changes found")
    for name in paths:
        parts = name.split("/")
        require(all(re.fullmatch(r"[\w-][\w.-]*", part) and not part.endswith(".")
                    and part.lower() not in {"agents.md", "soul.md", "skill.md", "sdp.md"}
                    for part in parts) and name.endswith(".md"), "unsafe knowledge path")
        own = name.startswith(f"agents/{role}/knowledge/") and KNOWLEDGE in grants
        proposal = name.startswith("docs/lessons/") and parts[-1].lower() != "readme.md" and LESSONS in grants
        require(own or proposal, "outside authorized knowledge or lesson scope")
        page = checked(tree / name)
        require(not page.stat().st_mode & 0o111, "executable knowledge page")


def verify(repo, control, role=None, tree=None, *, gateway=None, staging_for=None):
    check_control(repo, control)
    policy = record(control / "policy.json")
    readback = record(control / "approval-readback.json")
    rules, pin = policy["rules"], readback["profiles"]
    sha = rules["rules_sha"]
    require(git(repo, "rev-parse", "HEAD").strip() == sha, "rules checkout mismatch")
    require(not git(repo, "status", "--porcelain", "--untracked-files=all"), "dirty rules checkout")
    for value in (policy["board"], rules["leader"], rules["approval_source"], rules["profile_source"],
                  rules["profile_approval_ref"], rules["profile_approval_sha256"], pin["ref"], pin["sha256"]):
        require(text(value), "missing trusted reference or digest")
    approved = record(control / "profile-approval.json", rules["profile_approval_sha256"])
    live = record(control / "profile-runtime.json", pin["sha256"])
    require(approved["by"] == rules["leader"] and approved["by"] not in ROLES
            and approved["source"] == rules["approval_source"] and approved["scope"] == "profiles"
            and approved["decision"] == "approved"
            and approved["ref"] == rules["profile_approval_ref"] == live["approval_ref"],
            "human approval mismatch")
    require(live["source"] == rules["profile_source"] != approved["source"]
            and live["ref"] == pin["ref"] != approved["ref"]
            and type(live["expires_at"]) is int and live["expires_at"] > time.time(),
            "runtime source, run or expiry mismatch")
    require(approved["rules_sha"] == live["rules_sha"] == sha
            and approved["board"] == live["board"] == policy["board"]
            and set(approved["profiles"]) == set(live["profiles"]) == ROLES,
            "rules, board or five-role coverage mismatch")
    require(policy["wake"]["profile"] == "scrum-master"
            and {"devops", "qa", "architect"} <= set(policy["roles"]) <= ROLES
            and all(cfg["assignee"] == r for r, cfg in policy["roles"].items()),
            "wrong SM or assignee Profile")
    check_deployment(repo, control, policy, approved, live, pin, gateway, staging_for)
    permissions = record(repo / "standards/permissions.yaml")
    loaded_root = checked(control / "loaded", directory=True)
    require({p.name for p in loaded_root.iterdir()} == ROLES, "unexpected loaded Profile inventory")
    drift = []
    for name in sorted(ROLES):
        expected, actual = approved["profiles"][name], live["profiles"][name]
        check_role(name, permissions, expected, actual)
        source = inventory(repo / "agents" / name)
        folder = checked(loaded_root / name, directory=True)
        require({p.name for p in folder.iterdir()} == {"SOUL.md", "skills"}, "unexpected loaded file")
        loaded = inventory(folder)
        require(source == expected["files"], f"{name} unapproved source inventory")
        if source != loaded:
            drift.extend(f"{name}/{p}" for p in sorted(source.keys() | loaded.keys())
                         if source.get(p) != loaded.get(p))
        else:
            require(loaded == actual["files"], f"{name} loaded digest mismatch")
    require(not drift, "loaded file drift: " + ", ".join(drift))
    if role is not None:
        require(pin["knowledge_role"] == role, "knowledge actor mismatch")
        check_knowledge(tree, sha, role, approved["profiles"][role]["permissions"])
    return policy, readback


def preflight(*args, gateway=None, staging_for=None):
    try:
        return verify(*args, gateway=gateway, staging_for=staging_for)
    except (OSError, ValueError, KeyError, TypeError, AttributeError, RecursionError, subprocess.SubprocessError):
        raise Blocked("missing or invalid control, checkout or loaded evidence") from None


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--control-dir", type=Path, required=True)
    parser.add_argument("--knowledge-role", choices=sorted(ROLES))
    parser.add_argument("--worktree", type=Path)
    args = parser.parse_args()
    if bool(args.knowledge_role) != bool(args.worktree):
        parser.error("supply both --knowledge-role and --worktree")
    try:
        preflight(Path(__file__).resolve().parents[2], args.control_dir, args.knowledge_role, args.worktree)
    except Blocked as error:
        print(f"PROFILE_BLOCKED: {error}. Pause dispatch. Recheck human approval and refresh controlled evidence.")
        raise SystemExit(1)
    print("PROFILE_MATCH: offline comparison only. No execution or approval.")
