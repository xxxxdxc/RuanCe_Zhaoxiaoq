"""Offline preparation on an isolated review copy. Never approves or accesses GitHub."""
import argparse
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parent))
from contract import config, decode, digest, encode, need, order


def review(host, reader, template, evidence):
    raw = host.read_bytes()
    cfg = decode(raw)
    config(cfg)
    need(cfg["reader"] == decode(reader.read_bytes())["github"], "reader_identity")
    j = decode(template.read_bytes())
    j["files"] = {p.name: digest(p.read_bytes()) for p in evidence.iterdir() if p.is_file()}
    order(j, j["id"], cfg["sids"][j["role"]], cfg)
    return encode(j), dict(config_sha256=digest(raw), job_sha256=digest(encode(j)),
                           scope="development-" + j["action"], id=j["id"])


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    for arg in ("host", "reader", "template", "evidence", "new_job"):
        parser.add_argument(arg, type=Path)
    a = parser.parse_args()
    data, info = review(a.host, a.reader, a.template, a.evidence)
    with a.new_job.open("xb") as out:
        out.write(data)
    print(encode(info).decode())
