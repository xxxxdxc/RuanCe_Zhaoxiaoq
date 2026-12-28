"""Build a deterministic Windows x64 console launcher. Never edits policy or installs anything."""
import argparse
import hashlib
from io import BytesIO
from pathlib import Path
import sys
import zipfile

from pip._vendor import distlib


HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
MODULES = (ROOT / "agents/devops/profile_deploy/windows_host.py", HERE / "dialogue.py",
           HERE / "reader.py", HERE / "reader_sources.py", HERE / "originals.py", HERE / "protection.py",
           ROOT / "script/governance/profile_gate.py", ROOT / "script/check/freeze.py",
           ROOT / "script/check/tdd_source.py", HERE.parent / "s1/delivery.py",
           HERE.parent / "s1/resume.py", ROOT / "agents/qa/checks/acceptance.py")


def launcher(modules):
    # distlib's native t64 stub passes stdin/stdout, exit status and arguments through.
    stub = Path(distlib.__file__).with_name("t64.exe").read_bytes()
    archive = BytesIO()
    with zipfile.ZipFile(archive, "w") as z:
        for name, data in sorted(modules.items()):
            z.writestr(zipfile.ZipInfo(name), data)
    return stub + f'#!"{sys.executable}" -I -B\n'.encode() + archive.getvalue()


def build(config, mode="reader"):
    pin = hashlib.sha256(config.read_bytes()).hexdigest()
    modules = {p.name: p.read_bytes().replace(b"\r\n", b"\n") for p in MODULES}
    modules["__main__.py"] = (
        f"from reader import main\nmain({str(config)!r}, {pin!r})\n").encode()
    if mode in ("broker", "console"):
        import json
        owner = json.loads(config.read_bytes())["dialogue"]["broker_sid"]
        args = f"owner={owner!r}" if mode == "console" else f"{str(config)!r}, {pin!r}"
        modules["sm_chat.py"] = (HERE / "sm_chat.py").read_bytes().replace(b"\r\n", b"\n")
        modules["__main__.py"] = f"from sm_chat import main\nmain({args})\n".encode()
    return launcher(modules)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("configuration", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--mode", choices=("reader", "broker", "console"), default="reader")
    args = parser.parse_args()
    binary = build(args.configuration.resolve(strict=True), args.mode)
    with args.output.open("xb") as target:
        target.write(binary)
    print("sha256:" + hashlib.sha256(binary).hexdigest())
