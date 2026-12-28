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


def inventory(root):
    skills = checked(root / "skills", directory=True)
    paths = ["SOUL.md"]
    for folder in skills.iterdir():
        require(re.fullmatch("[a-z0-9-]+", folder.name) and
                [p.name for p in checked(folder, directory=True).iterdir()] == ["SKILL.md"],
                "unexpected skill layout")
        paths.append(f"skills/{folder.name}/SKILL.md")
    require(len(paths) > 1, "empty skill inventory")
    return {p: hashlib.sha256(checked(root / p).read_bytes()).hexdigest() for p in paths}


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


def verify(repo, control, role=None, tree=None):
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


def preflight(*args):
    try:
        return verify(*args)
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
