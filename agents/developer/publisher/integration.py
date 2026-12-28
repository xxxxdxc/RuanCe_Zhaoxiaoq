"""Assemble only in a temporary local repository. Run after review of all three pinned revisions."""
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[3]
BASE = "3451d113bdce7f0a8097564b5adf672348ed21a2"
DIALOGUE = "2110ad5cafa8c73e18c341b107addc1334f544fc"


def main(publisher, merge):
    revisions = [publisher, DIALOGUE, merge]
    if not all(re.fullmatch("[0-9a-f]{40}", s) for s in revisions):
        raise ValueError("Provide reviewed local commit IDs")
    env = {k: v for k, v in os.environ.items() if not k.upper().startswith("GIT_")}
    env.update(GIT_CONFIG_GLOBAL=os.devnull, GIT_CONFIG_NOSYSTEM="1", GIT_ALLOW_PROTOCOL="file",
               GIT_NO_LAZY_FETCH="1", GIT_TERMINAL_PROMPT="0", GIT_AUTHOR_NAME="integration",
               GIT_COMMITTER_NAME="integration", GIT_AUTHOR_EMAIL="local@example.invalid",
               GIT_COMMITTER_EMAIL="local@example.invalid", PYTHONDONTWRITEBYTECODE="1")
    with tempfile.TemporaryDirectory(prefix="sc-stack-") as tmp:
        def run(*args):
            subprocess.run(args, cwd=tmp, env=env, check=True, timeout=480)

        run("git", "init", "-q", "--template=", "-b", "local")
        run("git", "config", "core.longpaths", "true")
        run("git", "fetch", "-q", "--no-tags", "--no-recurse-submodules", str(ROOT), BASE, *revisions)
        run("git", "switch", "-q", "--detach", BASE)
        for rev in revisions:
            run("git", "merge-base", "--is-ancestor", BASE, rev)
            run("git", "merge", "-q", "--no-edit", "--no-ff", rev)
        print("Merged in temporary repository", *revisions, flush=True)
        run(sys.executable, "-B", "agents/developer/publisher/test_publisher.py", "-v", "Publishing.test_chain")
        run(sys.executable, "-B", "agents/developer/publisher/test_pipe.py", "-v")
        run(sys.executable, "-B", "-m", "unittest", "discover", "-s", "agents/scrum-master/evidence-reader",
            "-p", "test_dialogue.py", "-v")
        run("pwsh", "-NoProfile", "-NonInteractive", "-File", "agents/scrum-master/merge-service/merge.tests.ps1")


if __name__ == "__main__":
    main(*sys.argv[1:])
