"""Fixed Agent tool. Client never accepts a remote, account, role, credential or server address."""
import argparse
from contextlib import closing
import os
from pathlib import Path
import subprocess
import sys

sys.path.insert(0, str(Path(__file__).resolve().parent))
from contract import PIPE, REPO, SERVICE, SHA, check_id, decode, digest, encode, need


def request(op, key):
    import win32file
    import win32pipe
    import win32security as security
    check_id(key)
    need(op in ("submit", "status", "start"))
    service = security.LookupAccountName(None, "NT SERVICE\\" + SERVICE)[0]
    with closing(win32file.CreateFile(PIPE, 0x120183, 0, None, 3, 0x110000, None)) as pipe:
        sd = security.GetSecurityInfo(pipe, security.SE_KERNEL_OBJECT, security.OWNER_SECURITY_INFORMATION)
        need(sd.GetSecurityDescriptorOwner() == service)
        win32pipe.SetNamedPipeHandleState(pipe, win32pipe.PIPE_READMODE_MESSAGE, None, None)
        win32file.WriteFile(pipe, encode(dict(op=op, id=key)))
        status, data = win32file.ReadFile(pipe, 65536)
        need(status == 0)
        win32file.WriteFile(pipe, b"ok")
        return decode(data)


def git(root, *args, data=None):
    env = {k: v for k, v in os.environ.items() if not k.upper().startswith("GIT_")}
    env.update(GIT_CONFIG_NOSYSTEM="1", GIT_CONFIG_GLOBAL=os.devnull, GIT_ATTR_NOSYSTEM="1",
               GIT_NO_REPLACE_OBJECTS="1", GIT_NO_LAZY_FETCH="1", GIT_ALLOW_PROTOCOL="",
               GIT_TERMINAL_PROMPT="0")
    return subprocess.run(["git", "-c", "credential.helper=", *args], cwd=root, env=env, check=True,
                          input=data, capture_output=True, timeout=180).stdout


def pack(output, commits):
    need(1 <= len(commits) <= 4 and all(SHA.fullmatch(x) for x in commits))
    raw = git(Path.cwd(), "pack-objects", "--stdout", "--revs", data=("\n".join(commits)+"\n").encode())
    with output.open("xb") as file:
        file.write(raw)
    return dict(state="packed", sha256=digest(raw))


def start(result, source, root):
    raw = source.read_bytes()
    need(result["state"] == "verified" and digest(raw) == result["pack"])
    branch, base, test, tip = result["source"]
    root.mkdir()
    git(root, "init", "-q", "--template=", "-b", "main")
    git(root, "config", "core.longpaths", "true")
    git(root, "config", "credential.helper", "")
    git(root, "config", "protocol.allow", "never")
    git(root, "config", "remote.origin.url", "https://github.com/" + REPO + ".git")
    git(root, "index-pack", "--strict", "--stdin", data=raw)
    git(root, "update-ref", "refs/remotes/origin/main", base)
    git(root, "update-ref", "refs/remotes/origin/" + branch, tip)
    git(root, "switch", "-q", "-c", result["branch"], test)
    need(git(root, "rev-parse", "HEAD").decode().strip() == test and not git(root, "status", "--porcelain"))
    return dict(state="ready", source=result["source"], branch=result["branch"])


def main():
    parser = argparse.ArgumentParser(allow_abbrev=False)
    sub = parser.add_subparsers(dest="op", required=True)
    for name in ("submit", "status", "start"):
        item = sub.add_parser(name)
        item.add_argument("id")
        if name == "start":
            item.add_argument("pack", type=Path)
            item.add_argument("new_directory", type=Path)
    item = sub.add_parser("pack")
    item.add_argument("output", type=Path)
    item.add_argument("commits", nargs="+")
    args = parser.parse_args()
    try:
        if args.op == "pack":
            result = pack(args.output, args.commits)
        else:
            result = request(args.op, args.id)
            if args.op == "start" and result["state"] == "verified":
                result = start(result, args.pack, args.new_directory)
    except Exception:
        result = dict(state="blocked", reason="check_status")
    print(encode(result).decode())
    return int(result["state"] not in ("ready", "published", "frozen", "packed"))


if __name__ == "__main__":
    sys.exit(main())
