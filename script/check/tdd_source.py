#!/usr/bin/env python3
"""SDP 3.4/6.2. Verify Git provenance before implementation and on the exact PR head."""
import argparse
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET

import freeze

ROOT = Path(__file__).resolve().parents[2]
ENV_FAILURE = re.compile(
    r"connection (?:refused|reset|timed out)|econn|eaddrinuse|enotfound|enoent|timeout|"
    r"no module named|module.?not.?found|cannot find module|command not found|unreachable|"
    r"service unavailable|address already in use|环境故障|不可达|端口占用|连接失败|超时|依赖缺失", re.I)


def require(ok, message):
    if not ok:
        raise ValueError(message)


def git(*args):
    return freeze.git_bytes(*args).decode("utf-8").rstrip("\n")


def commit(sha):
    require(freeze.SHA_PATTERN.fullmatch(sha) and git("cat-file", "-t", sha) == "commit",
            "请取回完整 40 位 commit SHA")
    return sha


def changed(base, head):
    return set(git("diff", "--no-renames", "--name-only", "-z", base, head, "--").split("\0")) - {""}


def test_path(path):
    return (path.startswith(("script/test/", "tests/")) or
            (path.startswith("deliverable/") and "/src/test/" in path) or
            re.fullmatch(r"script/simulation/test_[^/]+\.py", path))


def product(path):
    return path.startswith(("deliverable/", "script/")) and not path.startswith(
        ("script/check/", "script/governance/")) and not test_path(path)


def pr_source(args, head):
    require(args.head == head and args.head_ref and args.base_ref, "请检出 PR 的精确 head 并提供 PR 两端分支")
    files = changed(git("merge-base", args.base, head), head)
    lines = git("log", "-1", "--format=%(trailers:key=QA-Freeze,valueonly)", head).splitlines()
    if not lines and not any(map(product, files)):
        print("N/A: 无产品实现差异，不作为产品 PR 放行证据")
        return None
    require(args.base_ref == "main" and args.head_ref.startswith("feat/"), "产品 PR 应从 feat/ 提交到 main")
    require(len(lines) == 1 and len(lines[0].split()) == 4,
            "请在 head 提交末尾填写唯一 QA-Freeze: test/分支 baseline_sha test_sha evidence_sha")
    return lines[0].split()


def provenance(source, base, head, start):
    branch, baseline, test, tip = source
    require(re.fullmatch(r"test/[A-Za-z0-9][A-Za-z0-9._-]*", branch), "请向 QA 索取 test/ 冻结分支")
    ref = "refs/heads/" + branch
    git("check-ref-format", ref)
    require(re.fullmatch(r"(?:https://github\.com/|git@github\.com:)xxxxdxc/RuanCe_Zhaoxiaoq(?:\.git)?",
                         git("config", "--get", "remote.origin.url"), re.I), "请核对共享仓库 origin 地址")
    try:
        remote = set(git("ls-remote", "--refs", "origin", "refs/heads/main", ref).splitlines())
    except freeze.UsageError as exc:
        raise ValueError("无法读取 origin，恢复只读访问后重试") from exc
    require(f"{base}\trefs/heads/main" in remote and f"{tip}\t{ref}" in remote,
            "origin/main 或 QA 远端冻结引用缺失或已移动，重新取证并向 SM / QA 核对")
    commit(test)
    commit(baseline)
    require(git("show", "-s", "--format=%P", commit(tip)) == test,
            "远端 QA 证据必须直接绑定唯一父提交 test_sha，请向 QA 取原版")
    require(test != baseline and git("merge-base", base, test) == baseline,
            "baseline_sha 与 main、测试分叉点不符，请向 SM 核对基线")
    if start:
        require(head == test and git("branch", "--show-current").startswith("feat/"),
                "请从原 test_sha 创建干净的 feat/ 工作树后复跑")
    else:
        require(test in git("rev-list", "--first-parent", head, "^" + base).splitlines(),
                "test_sha 不在开发分支第一父链，请从 QA 原提交重建，禁止 cherry-pick 或事后补合")
        require(any(map(product, changed(test, head))), "缺少 test_sha 后的实现，请核对 PR")
    print(f"head_sha={head} base_sha={base} baseline_sha={baseline} test_sha={test} {branch}@{tip}")


def verify_failure(raw, card):
    # Accept only the matching assertion in the controlled runner's JUnit extract.
    suite = ET.fromstring(raw)
    props = {p.get("name"): p.get("value") for p in suite.findall("./properties/property")}
    require(suite.tag == "testsuite" and props.get("run_id", "").strip()
            and len(props) == len(suite.findall("./properties/property"))
            and all(props.get(k) == card[k] for k in
            ("test_sha", "baseline_sha", "reproduce")), "RED 运行版本或命令不匹配，请按原卡重跑")
    cases = [c for c in suite.findall("testcase") if card["test_case"] in
             (c.get("name"), f'{c.get("classname")}#{c.get("name")}')]
    require(len(cases) == 1, "RED 缺少唯一目标用例，退 QA 核对发现范围")
    failures = cases[0].findall("failure")
    require(not suite.findall(".//error") and not suite.findall(".//skipped")
            and all(suite.get(k, "0") == "0" for k in ("errors", "skipped"))
            and len(failures) == 1
            and failures[0].get("type") in ("AssertionError", "java.lang.AssertionError",
                                            "org.opentest4j.AssertionFailedError")
            and not ENV_FAILURE.search(ET.tostring(failures[0], encoding="unicode") + card["observed"]),
            "缺少有效断言或出现环境异常，暂停并转 DevOps 核对环境后重跑")
    message = failures[0].get("message", "")
    require(message.strip() and (message == card["observed"] or f"「{message}」" in card["observed"]),
            "RED 断言不一致，请退 QA 核对")
    return props["run_id"].strip(), message


def verify_red(raw, xml, manifest, baseline, replay):
    schema = ROOT / "standards/schemas/red.schema.json"
    # Same Test-Json engine as governance/check.ps1. Never execute a card's reproduce field.
    proc = subprocess.run(["pwsh", "-NoProfile", "-NonInteractive", "-Command",
                           "if (!(Test-Json -Json ([Console]::In.ReadToEnd()) "
                           "-SchemaFile $env:RED_SCHEMA)) {exit 1}"],
                          input=raw, env=dict(os.environ, RED_SCHEMA=str(schema)), capture_output=True)
    require(proc.returncode == 0, "RED 卡不符合 red.schema.json，请退 QA 补全")
    card = json.loads(raw)
    link = "https://github.com/xxxxdxc/RuanCe_Zhaoxiaoq/commit/" + manifest["test_sha"]
    require(card["baseline_sha"] == baseline and card["test_sha"] == manifest["test_sha"]
            and card["recheck"]["conclusion"] == "accepted" and card["return_to"] is None
            and card["test_case"] in manifest["test_ids"]
            and {"type": "test_commit", "url": link} in card["artifacts"],
            "RED 版本、用例、命令、链接或回执不匹配，退 QA 重新交接")
    # The targeted RED command is bound by both XML reports. run_command covers the full suite.
    qa_run, assertion = verify_failure(xml, card)
    if replay:
        dev_run, actual = verify_failure(replay.read_bytes(), card)
        require(dev_run != qa_run and actual == assertion, "请独立复跑 RED，禁止复用 QA 运行记录或更换断言")


def verify_revision(branch, path, manifest, temp):
    revision = manifest.get("revision_of")
    suffix = re.search(r"-r[0-9]+$", branch)
    if not revision and not suffix:
        return
    require(revision and suffix and path == revision["original_manifest"].removesuffix(".json") + suffix[0] + ".json",
            "修订分支、清单文件名与 revision_of 不一致，请 QA 核对原版和修订号")
    ref = "refs/heads/" + branch[:suffix.start()]
    rows = git("ls-remote", "--refs", "origin", ref).splitlines()
    require(len(rows) == 1 and rows[0].endswith("\t" + ref), "请 QA 恢复原版远端 test 分支")
    tip = commit(rows[0].split("\t")[0])
    original = revision["original_test_sha"]
    require(git("show", "-s", "--format=%P", tip) == original, "原版分支与 original_test_sha 不符，退 QA")
    temp.write_bytes(freeze.frozen_blob(tip, revision["original_manifest"]))
    _, prior = freeze.load_manifest(str(temp))
    require(prior["test_sha"] == original and "revision_of" not in prior, "原版清单与 original_test_sha 不符，退 QA")


def check(args, manifest_path):
    require(not git("rev-parse", "--show-prefix"), "请从仓库根目录运行")
    require(git("rev-parse", "--is-shallow-repository") == "false", "shallow 仓库请先取回完整历史")
    head = git("rev-parse", "HEAD")
    commit(args.base)
    start = args.stage == "start"
    source = args.source if start else pr_source(args, head)
    if not start and not source:
        return
    require(source, "开发前请提供 --source 分支 baseline_sha test_sha evidence_sha")
    require(not git("status", "--porcelain", "-z"), "请在干净工作树复核，证据放到工作树外")
    provenance(source, args.base, head, start)
    branch, baseline, test, tip = source

    paths = changed(test, tip)
    folder = next((p.removesuffix("red.json") for p in paths
                   if re.fullmatch(r"sprints/S[1-4]/runs/[^/]+/red\.json", p)), "")
    sprint = folder.partition("/runs/")[0]
    path = next((p for p in paths if re.fullmatch(r"sprints/S([1-4])/freeze-s\1-[^/]+\.json", p)), "")
    require(folder and path.startswith(sprint + "/") and paths == {path, folder + "red.json", folder + "red.xml"},
            "请 QA 单独提交同轮 sprints/Sn/freeze-*.json 与 runs/任务号 下的 red.json 和 red.xml")
    manifest_path.write_bytes(freeze.frozen_blob(tip, path))
    _, manifest = freeze.load_manifest(str(manifest_path))
    require(manifest["test_sha"] == test, "冻结清单 test_sha 不符，请退 QA")
    verify_revision(branch, path, manifest, manifest_path.with_name("original.json"))
    frozen = {entry["path"] for entry in manifest["files"]}
    tests = changed(baseline, test)
    require(tests and tests <= frozen and all(map(test_path, tests)),
            "测试增量须仅含清单覆盖的测试与数据，退 QA 核对路径")
    # A later revert must not conceal an edit to an immutable file.
    touched = frozen.intersection(git("log", "--first-parent", "--diff-merges=first-parent", "--no-renames",
                                      "--format=", "--name-only", "-z", test + ".." + head).split("\0"))
    require(not touched, f"恢复 QA 冻结路径，修订交 QA 处理: {sorted(touched)}")
    if args.stage != "pr":
        for entry in manifest["files"]:
            path = entry["path"]
            require(freeze.digest(freeze.frozen_blob(test, path)) == entry["digest"],
                    f"冻结摘要不符，请 QA 核对 {path}")
    require(args.stage == "source" or args.replay, "请提供独立复跑的 --replay 文件")
    verify_red(freeze.frozen_blob(tip, folder + "red.json"), freeze.frozen_blob(tip, folder + "red.xml"),
               manifest, baseline, args.replay)
    if args.stage == "pr":
        require(args.results and args.run_record and args.run_log, "请补齐 --results --run-record --run-log")
        result = freeze.main(["--manifest", str(manifest_path), "--base", test,
                              "--results", args.results, "--run-record", args.run_record, "--run-log", args.run_log])
        require(result == 0, "正式冻结检查失败，恢复资产或请 QA 按当前 head 重跑")
    print(f"OK {args.stage}: Git 来源与 RED 核对完成，不能替代 GREEN、独立 QA 或人工验收")


def main():
    parser = argparse.ArgumentParser(description=__doc__, allow_abbrev=False)
    parser.add_argument("stage", choices=["start", "source", "pr"])
    parser.add_argument("--base", required=True, help="origin/main full SHA")
    parser.add_argument("--source", nargs=4, metavar=("BRANCH", "BASELINE", "TEST", "EVIDENCE"))
    parser.add_argument("--replay", type=Path)
    for name in ("head", "base-ref", "head-ref", "results", "run-record", "run-log"):
        parser.add_argument("--" + name)
    args = parser.parse_args()
    os.environ["GIT_NO_REPLACE_OBJECTS"] = "1"
    try:
        with tempfile.TemporaryDirectory() as temp:
            check(args, Path(temp) / "freeze.json")
    except (OSError, ValueError, ET.ParseError, freeze.UsageError) as exc:
        print(f"BLOCKED: {exc}。请核对环境、取回完整提交及证据再复跑。", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
