"""Opt-in continuation inside resume.run's mutex. Only Hermes owns card state."""
import hashlib
from datetime import datetime
import json
from pathlib import Path
import re
import secrets
import subprocess


class Blocked(Exception):
    pass


# kind from Assert-SmDispatch, assignee, incoming handoff, independent host checks
STEPS = (
    ("design", "architect", "planning", "registered-plan"),
    ("red", "qa", "design", "srs-contract"),
    ("development", "developer", "red", "freeze tdd-start developer-replay"),
    ("review", "architect", "review", "tdd-pr green-refactor architecture-lint ci"),
    ("build", "devops", "build", "architect-review build-plan"),
    ("retest", "qa", "retest", "candidate-manifest deployment"),
)


def require(condition, message):
    if not condition:
        raise Blocked(message)


def text(value):
    return isinstance(value, str) and value.strip()


def sha(value):
    return text(value) and re.fullmatch("[0-9a-f]{40}", value) and value != "0" * 40


def digest(data):
    return "sha256:" + hashlib.sha256(data).hexdigest()


def encode(data):
    return json.dumps(data, ensure_ascii=False, sort_keys=True, allow_nan=False).encode()


def read_source(config, request):
    # One approved read-only host adapter, never a command from a card or a receipt.
    reader = Path(config.get("reader", ""))
    require(reader.is_absolute() and reader.is_file() and not reader.is_symlink()
            and reader.suffix.lower() not in (".cmd", ".bat")
            and digest(reader.read_bytes()) == config.get("reader_sha256"),
            "未接通获批只读回读工具，请 SM 核对路径、权限和批准摘要")
    raw = encode({**request, "nonce": secrets.token_hex(16)})
    result = subprocess.run([str(reader)], input=raw, capture_output=True, timeout=60)
    require(result.returncode == 0, f"{request['stage']} 原件不可核验，请恢复授权来源及对应检查")
    response = json.loads(result.stdout)
    require(response.get("request_sha256") == digest(raw), "过期或错绑回读，请重新查原单")
    return response


def verify(config, stage, context, checks, **extra):
    names = checks.split()
    data = read_source(config, dict(stage=stage, context=context, checks=names, **extra))
    for name in names:
        proof = data.get("proofs", {}).get(name, {})
        require(proof.get("decision") == "passed" and text(proof.get("ref"))
                and re.fullmatch("sha256:[0-9a-f]{64}", proof.get("sha256", "")),
                f"{stage} 缺 {name} 独立核验，请回读同版原件及实际执行日志")
    return data


def directory(path):
    path = Path(path)
    require(path.is_absolute() and path.is_dir(), "请核对独立工作树绝对路径")
    return path.resolve(strict=True)


def git(root, *args):
    result = subprocess.run(["git", "--no-optional-locks", "--no-replace-objects", *args], cwd=root,
                            capture_output=True, encoding="utf-8", timeout=30)
    require(result.returncode == 0, "请核对独立 Git 工作树和完整提交历史")
    return result.stdout.strip()


class Board:
    """Keep old preparation titles and bodies. Reject holes and foreign cards."""
    def __init__(self, board, policy):
        self.raw, self.policy = board, policy
        roles = policy["roles"]
        homes = []
        for role in ("architect", "qa", "developer", "devops"):
            home = directory(roles[role]["workspace"])
            require(roles[role]["assignee"] == role and not any(
                p == home or home in p.parents or p in home.parents for p in homes
            ), "核对角色 Profile，禁止共用或嵌套工作树")
            homes.append(home)
        self.all = {}
        for item in board.cards():
            key = item["id"]
            require(re.fullmatch("t_[0-9a-f]+", key) and key not in self.all,
                    "核对重复或无效原卡号")
            detail = board.show(key)
            task = detail["task"]
            require(all(item[k] == task[k] for k in ("id", "title", "assignee", "status"))
                    and task["status"] in ("ready", "running", "done", "todo")
                    and not task.get("archived_at") and task["title"].startswith("SConnect S")
                    and "S1R" not in task["title"] and task["assignee"] in roles,
                    f"{key} 暂停、未登记或状态变化，先由 SM 处理原卡，禁止自动解锁")
            require(task["workspace_kind"] == "dir" and directory(task["workspace_path"])
                    == directory(roles[task["assignee"]]["workspace"]),
                    f"{key} 目录冲突，请核对实际 dir 和占用")
            self.all[key] = detail
        self.remaining = set(self.all)

    def cards(self):
        return [d["task"] for d in self.all.values()
                if re.match(r"SConnect S1 (devops|qa|architect) ", d["task"]["title"])]

    def show(self, key):
        self.remaining.remove(key)
        return self.all[key]

    def clear(self):
        require(not self.remaining, "存在重复、未登记或越序卡，请核对已有卡及其工作树")

    def subscribe(self, key, wake):
        self.clear()
        self.raw.subscribe(key, wake)

    def create(self, title, key, role, body, workspace, parent):
        self.clear()
        root = directory(workspace)
        require(directory(git(root, "rev-parse", "--show-toplevel")) == root
                and not git(root, "status", "--porcelain", "--untracked-files=all"),
                "请核对独立工作树根目录和未提交改动")
        context = json.loads(body.splitlines()[-1])
        if "plan" in context:
            require(git(root, "rev-parse", "refs/remotes/origin/main") == context["plan"]["base_sha"],
                    "主线已移动或未同步，请核对 origin/main 后重审下游")
        verify(self.policy["delivery"], "create", context,
               "worktree live-inputs", role=role, workspace=str(root),
               checkout_sha=git(root, "rev-parse", "HEAD"), title=title)
        require(set(c["id"] for c in self.raw.cards()) == set(self.all)
                and all(self.raw.show(k) == d for k, d in self.all.items()),
                "派卡前看板发生变化，请复扫原卡和工作树")
        created = self.raw.create(title, key, role, body, workspace, parent)
        card_id = created["id"]
        require(re.fullmatch("t_[0-9a-f]+", card_id) and card_id not in self.all,
                "建卡回执异常，请查原卡")
        actual = self.raw.show(card_id)
        match(actual, card_id, title, role, workspace, body, parent)
        require(actual["task"]["status"] in ("ready", "running", "todo"),
                "新卡状态异常，请先核对执行记录")
        return actual["task"]


def match(detail, key, title, role, workspace, body, parent):
    task = detail["task"]
    require(task["id"] == key and task["title"] == title and task["assignee"] == role
            and task["workspace_kind"] == "dir" and directory(task["workspace_path"]) == directory(workspace)
            and task["body"] == body and detail["parents"] == ([parent] if parent else []),
            f"{key} 交接或工作树变化，请核对原卡、角色、版本和前序")


def result(detail, role, ctx, evidence, completion):
    item = completion(detail, role, evidence, ctx["board"], ("stage", "output"))
    key = detail["task"]["id"]
    require(item["sha"] == ctx["baseline_sha"] and item["decision"] == "passed"
            and item["reviewed_run_ref"] == ctx["parent"]["run_ref"] and text(item["evidence_ref"])
            and item["stage"] == ctx["stage"] and isinstance(item["output"], dict) and item["output"],
            f"{key} 请重核原报告、最新 run、前序、阶段和产物")
    return dict(item, card_id=key)


def bind(ctx, stage, parent):
    output = parent["output"]
    if stage == "design":
        require(text(output["srs_ref"]), "请补齐可测 SRS 与契约")
    elif stage == "red":
        require(sha(output["test_sha"]) and text(output["revision"])
                and output["test_sha"] != ctx["baseline_sha"], "请核对冻结修订和原测试提交")
        ctx["red"] = dict(task_id=ctx["scope"]["task_id"], kind="red", revision=output["revision"],
                          test_sha=output["test_sha"])
    elif stage == "development":
        require(sha(output["head_sha"]) and output["base_sha"] == ctx["plan"]["base_sha"]
                and type(output["pr"]) is int and output["pr"] > 0, "请核对实际 PR 与基线")
        ctx["pr"] = {k: output[k] for k in ("pr", "head_sha", "base_sha")}
        ctx["development"] = dict(task_id=ctx["scope"]["task_id"], kind="development", commit_sha=output["head_sha"])
    elif stage == "review":
        require(all(output[k] == v for k, v in ctx["pr"].items()) and sha(output["tested_sha"])
                and sha(output["tested_tree"]) and re.fullmatch("sha256:[0-9a-f]{64}", output["plan_sha256"]),
                "请 Architect 重审同一 PR、head、base 和输入清单")
        ctx["review"] = output
        ctx["review_ref"] = parent["evidence_ref"]
    elif stage == "build":
        candidate = output["candidate"]
        tested = ctx["review"]["tested_sha"]
        require(candidate == dict(ctx["pr"], sprint=ctx["sprint"], tested_sha=tested,
                                  build_id=candidate["build_id"], artifact_hash=candidate["artifact_hash"])
                and re.fullmatch(f"{ctx['sprint']}-B[1-9][0-9]*-{tested[:7]}", candidate["build_id"])
                and re.fullmatch("sha256:[0-9a-f]{64}", candidate["artifact_hash"]),
                "请核对候选七字段和构建号")
        ctx["candidate"] = candidate
    else:
        require(output["candidate"] == ctx["candidate"], "请 QA 在同一候选上复测")


def build_options(ctx, data):
    receipt = data["handoff"]
    task = receipt["build_task"]
    plan = Path(data["build_plan"]).resolve(strict=True)
    require(digest(plan.read_bytes()) == ctx["review"]["plan_sha256"]
            and receipt["current_head"] == ctx["pr"]["head_sha"]
            and receipt["current_base"] == ctx["pr"]["base_sha"]
            and all(any(dep.items() <= row.items() for row in task["dependencies"])
                    for dep in (ctx["red"], ctx["development"])),
            "请核对原构建卡依赖、QA 修订和 Architect 独立清单")
    options = dict(build_plan=plan, checkout=directory(data["checkout"]))
    if ctx["stage"] == "build":
        require(data["scope"]["task_id"] == task["task_id"], "请核对原构建任务号")
        ctx["build_task"] = task
    else:
        folder = directory(data["build_dir"])
        require(task == ctx["build_task"] and json.loads((folder / "candidate.json").read_bytes())
                == ctx["candidate"], "请回读同一构建卡与实际 candidate.json")
        options.update(build_dir=folder, artifact=Path(data["artifact"]).resolve(strict=True))
    return options


def close(cfg, ctx, check, following, root):
    candidate = ctx["candidate"]
    data = verify(cfg, "report", ctx, "independent-qa freeze acceptance-host")
    report = data["handoff"]
    require(report["envelope"]["stage"] == "report" and report["envelope"]["input_ref"] == candidate["build_id"]
            and report["candidate"] == candidate and report["test_sha"] == ctx["red"]["test_sha"]
            and report["envelope"]["requirement"] == ctx["plan"]["pbi"], "请核对 QA 同包交接")
    ctx["report_sha256"] = digest(encode(report))
    # A closed sprint must not re-probe a replacement deployment. Only a proven
    # past merge can use its original host check, never an active handoff.
    archived = data.get("merged_sha")
    if archived is None:
        probe = check("handoff", report)
    else:
        require(sha(archived), "请核对历史合并提交")
        original = verify(cfg, "archive", ctx, "protected-merge original-report-recheck",
                          merge_sha=archived)
        require(original["report_sha256"] == ctx["report_sha256"], "请核对原验收时的 QA 报告快照")
        probe = original["probe"]
    require(probe["test_sha"] == report["test_sha"] and text(probe["run_id"])
            and re.fullmatch("sha256:[0-9a-f]{64}", probe["plan_digest"]),
            "请核实受控 QA 运行号、测试提交和批准计划")
    ctx["probe"] = probe
    if archived is None and "dialogue_status" in data:
        state = data["dialogue_status"]
        require(state == "passed", {
            "waiting": "请李佳雨独立验收，在专属 SM 对话中报告结果",
            "returned": "人工退回，请核对原反馈，修复后另建候选并重新复测与验收",
            "pending": "人工暂缓，补齐证据后重新提请",
            "revoked": "人工结论已撤销，暂停并重新核准验收窗口",
        }.get(state, "人工对话失效，请重新核实同版 QA 与验收"))
    signed = verify(cfg, "acceptance", ctx, "latest-human-original")
    record = signed["acceptance"]
    require(text(cfg["reviewer_ref"]) and record["reviewer_ref"] == cfg["reviewer_ref"]
            and record["decision"] == "passed" and all(record[k] == v for k, v in candidate.items())
            and datetime.fromisoformat(record["at"].replace("Z", "+00:00")).timestamp() < probe["expires"]
            and re.fullmatch("[0-9a-f]{64}", record["record_id"])
            and signed["original_acceptance_ref"] == "dialogue/" + record["record_id"]
            == signed["proofs"]["latest-human-original"]["ref"]
            and signed["proofs"]["latest-human-original"]["sha256"] == "sha256:" + record["record_id"],
            "请李佳雨独立验收，在专属 SM 对话中报告实测结论，回读最新同包入站原件")
    ctx["acceptance_ref"] = signed["original_acceptance_ref"]
    pre = verify(cfg, "merge", ctx, "merge-authorization protection required-ci version-lock")["snapshot"]
    require(pre["kind"] == "formal" and pre["candidate"] == candidate and pre["acceptance"] == record
            and pre["original_acceptance_ref"] == ctx["acceptance_ref"]
            and pre["qa"]["report_ref"] == ctx["parent"]["evidence_ref"]
            and pre["review"]["evidence_ref"] == ctx["review_ref"] and pre["test_sha"] == ctx["red"]["test_sha"]
            and len({pre["merge_authorization_ref"], ctx["start_ref"], ctx["acceptance_ref"]}) == 3,
            "请分开核对启动、人验、合并授权与同版 QA 和评审")
    check("merge", pre)
    ctx["merge_authorization_ref"] = pre["merge_authorization_ref"]
    merged = verify(cfg, "merged", ctx, "protected-merge")["merge"]
    commit = merged["merge_sha"]
    require(sha(commit) and (archived is None or archived == commit)
            and merged["candidate"] == candidate and merged["actor"] == pre["actor"]
            and merged["target"] == "main" and text(merged["ref"])
            and git(root, "show", "-s", "--format=%P", commit).split()
            == [candidate["base_sha"], candidate["head_sha"]]
            and git(root, "rev-parse", commit + "^{tree}") == ctx["review"]["tested_tree"]
            == git(root, "rev-parse", candidate["tested_sha"] + "^{tree}"),
            "请 SM 核实受保护合并原单、父链及实际集成树")
    git(root, "merge-base", "--is-ancestor", commit, "refs/remotes/origin/main")
    ctx["merge_sha"] = commit
    main = verify(cfg, "main", ctx, "main-build smoke regression")["main"]
    require(main["role"] == "devops" and main["sha"] == commit and text(main["ref"]),
            "请 DevOps 在实际主线合并提交复跑")
    ctx["main_ref"] = main["ref"]
    retro = verify(cfg, "retrospective", ctx, "sm-report improvement")["snapshot"]
    require(retro["sprint"] == ctx["sprint"] and retro.get("next_sprint") == following
            and retro["merge_sha"] == commit, "请按批准轮次和实际主线核对复盘")
    check("retrospective", retro)
    return dict(mode="formal", sprint=ctx["sprint"], merge_sha=commit, main_verified_sha=commit,
                acceptance="passed", main_validation="passed", retrospective="passed",
                acceptance_ref=ctx["acceptance_ref"], merge_ref=merged["ref"],
                main_ref=main["ref"], retrospective_ref=retro["retrospective_ref"])


def advance(raw, policy, readback, evidence, check, prepare, completion):
    cfg = policy["delivery"]
    if cfg["mode"] in ("manual", "paused"):
        return "HOLD 保留原卡，由 SM 按原单人工处理"
    require(cfg["mode"] == "auto" and policy["wake"]["profile"] == "scrum-master",
            "请核对批准的调度模式与 SM 身份")
    rounds = cfg["rounds"]
    require(rounds == ["S1", "S2", "S3", "S4"], "轮次与现行 SDP 不符，请组长核对批准原单")
    base = dict(board=policy["board"], sprint="S1", baseline_sha=policy["baseline_sha"],
                rules_sha=policy["rules"]["rules_sha"], goal=policy["goal"])
    verify(cfg, "start", base, "rounds start d1 profile permissions", rounds=rounds,
           approval=readback["start_approval"], d1=readback["d1"], roles=policy["roles"])
    board = Board(raw, policy)
    status = prepare(board, policy, readback, evidence, check, continue_delivery=True)
    if isinstance(status, str):
        return status
    detail, qa = status
    proposal = completion(detail, "architect", evidence, policy["board"])
    require(proposal["sha"] == base["baseline_sha"] and proposal["decision"] == "passed"
            and proposal["reviewed_run_ref"] == qa["run_ref"]
            and text(proposal["evidence_ref"]), "请核验 Architect 提案、所阅 QA run 及维护人登记")
    parent = dict(proposal, card_id=detail["task"]["id"])
    prior = None
    for i, sprint in enumerate(rounds):
        ctx = dict(base, sprint=sprint, parent=parent, prior=prior)
        if prior:
            ctx["baseline_sha"] = prior["merge_sha"]
            start = verify(cfg, "next", ctx, "start d1-pass verified-main")
            approval = start["start_approval"]
            expected = dict(readback["start_approval"], sprint=sprint, baseline_sha=prior["merge_sha"])
            require(start["main_sha"] == prior["merge_sha"] and text(approval["ref"]) and approval["ref"] != expected["ref"]
                    and approval == dict(expected, ref=approval["ref"]) and text(start["d1_pass_ref"])
                    and start["d1_pass_ref"] != approval["ref"],
                    "请回读下轮启动原单和真实 D1 通过记录")
            check("planning", dict(ctx, mode="formal", start_approval_ref=approval["ref"],
                                   d1_pass_ref=start["d1_pass_ref"]))
            ctx["start_ref"] = approval["ref"]
        else:
            ctx["start_ref"] = readback["start_approval"]["ref"]
        for stage, role, handoff, checks in STEPS:
            ctx["stage"] = stage
            data = verify(cfg, stage, ctx, "handoff dispatch-scope " + checks)
            receipt = data["handoff"]
            envelope = receipt["envelope"]
            if stage == "design":
                ctx["plan"] = data["plan"]
                require(all(text(ctx["plan"][k]) for k in ("ref", "pbi", "version"))
                        and sha(ctx["plan"]["base_sha"]) and (not prior or
                        ctx["plan"]["base_sha"] == prior["merge_sha"]), "请核对批准计划和主线基线")
            require(envelope["stage"] == handoff and envelope["receiver"] == role
                    and envelope["requirement"] == ctx["plan"]["pbi"], "请核对交接方向及选定需求版本")
            if stage == "development":
                require(receipt["baseline_sha"] == ctx["baseline_sha"]
                        and envelope["input_ref"] == ctx["red"]["test_sha"], "请复核同版 RED 复现")
            if stage == "red":
                require(envelope["input_ref"] == ctx["parent"]["output"]["srs_ref"], "请核对 SRS 版本")
            if stage == "review":
                require(envelope["input_ref"] == ctx["pr"]["head_sha"], "请核对评审 head")
            options = build_options(ctx, data) if stage in ("build", "retest") else {}
            check("handoff", receipt, **options)
            ctx["handoff_ref"] = envelope["handoff_id"]
            ctx["input_ref"] = envelope["input_ref"]
            ctx["scope"] = data["scope"]
            require(all(text(ctx["scope"][k]) for k in ("task_id", "allowed", "window", "deliverable", "done_when")),
                    "请补齐授权范围、资源窗口、产物和完成条件")
            body = encode(ctx).decode()
            key = f"sconnect-{sprint.lower()}-{stage}-{digest(body.encode())[7:]}"
            title = f"SConnect {sprint} {stage} [{key}]"
            workspace = policy["roles"][role]["workspace"]
            upstream = ctx["parent"]["card_id"]
            matches = [k for k in board.remaining if board.all[k]["task"]["title"] == title]
            if not matches:
                board.clear()
                check("dispatch", dict(receipt, kind=stage, role=role,
                                       allowed=data["proofs"]["dispatch-scope"]["decision"] == "passed",
                                       dependencies_ready=board.all[upstream]["task"]["status"] == "done",
                                       evidence_ref=ctx["handoff_ref"],
                                       lookup_complete=True, matching_card_ids=[], lookup_ref=ctx["board"]),
                      control=evidence.parent)
                task = board.create(title, key, role, body, workspace, upstream)
                board.subscribe(task["id"], policy["wake"])
                return f"CREATED {stage} {task['id']}"
            require(len(matches) == 1, "请核对重复原卡")
            card_id = matches[0]
            detail = board.show(card_id)
            match(detail, card_id, title, role, workspace, body, upstream)
            if detail["task"]["status"] != "done":
                board.subscribe(card_id, policy["wake"])
                return f"WAITING {stage} {card_id}"
            parent = result(detail, role, ctx, evidence, completion)
            bind(ctx, stage, parent)
            ctx["parent"] = parent
        following = rounds[i+1] if i+1 < len(rounds) else None
        prior = close(cfg, ctx, check, following, policy["roles"]["devops"]["workspace"])
    board.clear()
    return f"CLOSED {sprint} {prior['merge_sha']}"
