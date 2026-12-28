"""Reconcile approved Hermes preparation cards and optional sprint delivery."""
import argparse
from contextlib import closing
import hashlib
import json
import os
from pathlib import Path
import re
import sqlite3
import subprocess
import sys
import tempfile

from delivery import Blocked, advance


CHECK = Path(__file__).resolve().parents[1] / "checks" / "check.ps1"
sys.path.insert(0, str(CHECK.parents[3] / "script/governance"))
import profile_gate

STAGES = ("devops", "qa", "architect")
EVIDENCE_FIELDS = ("role", "sha", "decision", "evidence_ref", "reviewed_run_ref")
DUTIES = {
    "devops": "在授权 SHA 的隔离环境复跑部署、启动和冒烟，记录实际检出、环境、命令和原始证据。失败须保留。",
    "qa": "独立复核同 SHA 的角色、鉴权、标准算例及现有行为，记录环境、命令、原始证据及复核的 DevOps run。失败须保留。",
    "architect": "根据同版 QA 与 DevOps 证据提交版本化候选提案，关联父目标修订、价值、AC 与风险，交 Architect 维护人登记。",
}


def read_json(path):
    return json.loads(path.read_text(encoding="utf-8-sig"))


class Hermes:
    def __init__(self, command, board, profile):
        if not re.fullmatch(r"[a-z0-9][a-z0-9_-]*", board) or not profile:
            raise Blocked("明确配置看板和 SM Profile")
        self.command = [command, "--profile", profile, "kanban", "--board", board]

    def call(self, *args, body=None, as_json=True):
        result = subprocess.run(
            [*self.command, *args, *(["--json"] if as_json else [])],
            input=body, capture_output=True, encoding="utf-8", timeout=60, check=False,
            env={**os.environ, "PYTHONIOENCODING": "utf-8"},
        )
        if result.returncode:
            raise Blocked(f"Hermes {args[0]} 失败。重新复扫前核对原卡")
        return json.loads(result.stdout) if as_json else None

    def cards(self):
        return self.call("list", "--archived")

    def show(self, card_id):
        return self.call("show", card_id)

    def create(self, title, key, role, body, workspace, parent):
        parents = ["--parent", parent] if parent else []
        return self.call(
            "create", title, "--assignee", role, "--workspace", f"dir:{workspace}",
            "--idempotency-key", key, "--body-file", "-", *parents, body=body,
        )

    def subscribe(self, card_id, wake):
        platform, chat, profile = (wake[k] for k in ("platform", "chat_id", "profile"))
        target = (platform, chat, profile, wake.get("thread_id") or None)

        def matching():
            return [
                sub for sub in self.call("notify-list", card_id)
                if (sub["platform"], sub["chat_id"], sub["notifier_profile"],
                    sub.get("thread_id") or None) == target
            ]

        subscriptions = matching()
        if not subscriptions:
            args = ["--thread-id", target[3]] if target[3] else []
            self.call(
                "notify-subscribe", card_id, "--platform", platform, "--chat-id", chat,
                "--notifier-profile", profile, "--delivery-mode", "wake", *args, as_json=False,
            )
            subscriptions = matching()
        if len(subscriptions) != 1 or subscriptions[0].get("delivery_mode") != "wake":
            raise Blocked(f"{card_id} 的 SM 唤醒订阅缺失或冲突")


def gate(name, snapshot, *, control=None, checkout=None, build_plan=None, build_dir=None, artifact=None):
    paths = {"ControlDir": control, "BuildPlan": build_plan, "BuildDir": build_dir, "Artifact": artifact}
    options = [arg for flag, path in paths.items() if path for arg in ("-" + flag, str(path))]
    with tempfile.TemporaryDirectory(prefix="sconnect-gate-") as directory:
        path = Path(directory) / "snapshot.json"
        path.write_text(json.dumps(snapshot), encoding="utf-8")
        result = subprocess.run(
            ["pwsh", "-NoProfile", "-File", str(CHECK), "-Gate", name, "-Snapshot", str(path), *options],
            cwd=checkout, capture_output=True, text=True, encoding="utf-8", timeout=60, check=False,
        )
    if result.returncode or not result.stdout.rstrip().endswith("OFFLINE_PASS: supplied snapshot only"):
        message = next((line for line in result.stdout.splitlines() if line.startswith("BLOCKED:")), "")
        raise Blocked(message or f"无法执行 {name} 检查，请核对获批检查入口与参数 {options[::2]}")
    if name == "handoff" and snapshot["envelope"]["stage"] == "report":
        probes = [line[16:] for line in result.stdout.splitlines() if line.startswith("REPORT_RECHECK: ")]
        if len(probes) != 1:
            raise Blocked("请接通批准的 QA 报告实机复查，撤回未验证的待验收状态")
        return json.loads(probes[0])


def completed_run(detail):
    card_id = detail["task"]["id"]
    if not re.fullmatch(r"t_[0-9a-f]+", card_id):
        raise Blocked("无效 Hermes 卡号")
    runs = detail["runs"]
    if not runs:
        raise Blocked(f"{card_id} 缺少 Hermes run")
    latest = max(runs, key=lambda run: int(run["id"]))
    run_id = latest["id"]
    if (latest["profile"] != detail["task"]["assignee"] or latest["outcome"] != "completed"
            or not any(event["kind"] == "completed" and event["run_id"] == run_id for event in detail["events"])):
        raise Blocked(f"{card_id} 最近 run 没有完成事件")
    return latest


def completion(detail, stage, evidence_dir, board, extra=()):
    card_id = detail["task"]["id"]
    latest = completed_run(detail)
    run_id = latest["id"]
    record = read_json(evidence_dir / f"{card_id}.json")
    if (record.get("board") != board or record.get("card_id") != card_id
            or str(record.get("run_id")) != str(run_id) or record.get("role") != stage
            or record.get("assignee") != detail["task"]["assignee"]):
        raise Blocked(f"{card_id} 的回读证据与完成 run 或角色不一致")
    claimed = latest.get("metadata") or {}
    evidence = {field: record.get(field) for field in EVIDENCE_FIELDS + extra}
    if any(claimed.get(field) != value for field, value in evidence.items()):
        raise Blocked(f"{card_id} 的 run metadata 与回读证据不一致")
    return {**evidence, "run_ref": f"kanban:{board}/{card_id}/runs/{run_id}"}


def reconcile(board, policy, readback, evidence_dir, check=gate):
    if "delivery" in policy:
        try:
            return advance(board, policy, readback, evidence_dir, check, prepare, completion)
        except (KeyError, TypeError, AttributeError, ValueError, OSError, subprocess.SubprocessError) as error:
            raise Blocked("复核当前阶段的原卡、受控回读件及检查入口后复扫") from error
    return prepare(board, policy, readback, evidence_dir, check)


def prepare(board, policy, readback, evidence_dir, check, *, continue_delivery=False):
    # Policy and readback come from the SM-controlled directory, never card text.
    snapshot = {
        "mode": "formal", "sprint": "S1", "baseline_sha": policy["baseline_sha"], "board": policy["board"],
        "policy": policy["rules"], "start_approval": readback["start_approval"], "d1": readback["d1"],
    }
    check("baseline-start", snapshot)
    goal = policy["goal"]
    if goal != {"id": "GOAL-001", "revision": 2}:
        raise Blocked("核对本轮适用的已批准目标及其修订")
    inputs = {
        "board": policy["board"], "sprint": "S1", "baseline_sha": policy["baseline_sha"],
        "rules_sha": policy["rules"]["rules_sha"], "rules_version": policy["rules"]["rules_version"],
        "goal": goal,
    }
    roles = policy["roles"]
    owners = {roles[stage]["assignee"] for stage in STAGES}
    homes = {Path(roles[stage]["workspace"]).resolve() for stage in STAGES}
    if len(owners) != len(STAGES) or len(homes) != len(STAGES) or not all(p.is_dir() for p in homes):
        raise Blocked("核对各角色独立 Profile 和工作目录")

    keys = {
        stage: "sconnect-s1-" + stage + "-" + hashlib.sha256(
            json.dumps({**inputs, "role": roles[stage]["assignee"]}, sort_keys=True).encode()
        ).hexdigest()
        for stage in STAGES
    }
    titles = {stage: f"SConnect S1 {stage} [{key}]" for stage, key in keys.items()}
    cards = board.cards()
    for card in cards:
        if card["assignee"] in owners and card["title"] not in titles.values():
            # A live or completed unmanaged card could be the same work. Resolve it out of band.
            raise Blocked(f"需先核对已有卡 {card['id']} 的任务和结果")

    parent = None
    for stage in STAGES:
        role = roles[stage]
        key = keys[stage]
        title = titles[stage]
        matches = [c for c in cards if c["title"] == title]
        if len(matches) > 1:
            raise Blocked(f"{stage} 有重复原卡")
        handoff = json.dumps({
            **inputs, "stage": stage, "parent_card": parent, "devops": snapshot.get("devops"),
            "qa": snapshot.get("qa"),
        }, sort_keys=True, ensure_ascii=False)
        body = f"{DUTIES[stage]}\n\n{handoff}"
        if matches:
            card = matches[0]
            detail = board.show(card["id"])
            card = detail["task"]
            if (card["title"] != title or card["assignee"] != role["assignee"]
                    or card["workspace_kind"] != "dir"
                    or Path(card["workspace_path"]).resolve() != Path(role["workspace"]).resolve()
                    or card["body"] != body or detail["parents"] != ([parent] if parent else [])):
                raise Blocked(f"{card['id']} 原卡范围、角色或上游证据不匹配")
        else:
            card = board.create(title, key, role["assignee"], body, role["workspace"], parent)
            board.subscribe(card["id"], policy["wake"])
            return f"CREATED {stage} {card['id']}"

        if card["status"] == "blocked" or card["status"] == "archived":
            raise Blocked(f"{card['id']} 卡状态为 {card['status']}")
        if card["status"] != "done":
            board.subscribe(card["id"], policy["wake"])
            return f"WAITING {stage} {card['id']} ({card['status']})"
        if stage == "architect":
            if continue_delivery:
                return detail, snapshot["qa"]
            completed_run(detail)
            return f"PROPOSAL_REVIEW {card['id']}，交 Architect 维护人核验登记"
        parent = card["id"]
        snapshot[stage] = completion(detail, stage, evidence_dir, policy["board"])
        check("baseline-review" if stage == "devops" else "planning", snapshot)
    raise AssertionError("unreachable")


def verify_checkout(directory, policy, readback):
    try:
        if profile_gate.preflight(CHECK.parents[3], directory) != (policy, readback):
            raise Blocked("Profile 核验期间控制记录变化，请重新回读后再复扫")
    except profile_gate.Blocked as error:
        raise Blocked(f"Profile 核验失败，暂停派卡，复核批准版与现场回读件。{error}") from None


def run(directory, hermes):
    try:
        profile_gate.check_control(CHECK.parents[3], directory)
    except profile_gate.Blocked as error:
        raise Blocked(f"Profile 核验失败，请核对仓库外 SM 受控目录。{error}") from None
    # A machine-local mutex shared by event and restart invocations. The board is the ledger.
    with closing(sqlite3.connect(directory / "reconcile-lock.sqlite", timeout=60)) as lock:
        lock.execute("BEGIN IMMEDIATE")
        try:
            policy = profile_gate.record(directory / "policy.json")
            readback = profile_gate.record(directory / "approval-readback.json")
        except (profile_gate.Blocked, OSError, ValueError, RecursionError):
            raise Blocked("Profile 控制记录缺失或无效，请重新回读审批和运行原件") from None
        verify_checkout(directory, policy, readback)
        return reconcile(
            Hermes(hermes, policy["board"], policy["wake"]["profile"]),
            policy, readback, directory / "evidence",
        )


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--control-dir", type=Path, required=True)
    parser.add_argument("--hermes", default="hermes")
    args = parser.parse_args()
    try:
        print(run(args.control_dir, args.hermes))
    except (Blocked, OSError, ValueError, KeyError, TypeError, sqlite3.Error, subprocess.SubprocessError) as error:
        print(f"S1_BLOCKED {error}")
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
