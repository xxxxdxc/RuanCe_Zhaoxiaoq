#!/usr/bin/env python3
"""SDP 6.1.3 lint over tracked core Java sources at a clean Git commit.

ARCH-01 checks simulation-to-controller imports and qualified references.
ARCH-02 checks known kernel scripts and process launches, flagging unresolved
commands for review. ARCH-03 detects cycles closed by new package edges.
Fixture runs are synthetic. Exit codes: 0 pass, 1 violation, 2 input/environment.
"""
from __future__ import annotations

import argparse
import collections
import contextlib
import io
import json
import os
import pathlib
import re
import subprocess
import sys
import tempfile

ROOT = pathlib.Path(__file__).resolve().parents[2]
STANDARDS = ROOT / "standards/architecture.yaml"
MAIN_GLOB = "deliverable/core/src/**/src/main/java"
FIXTURES = ROOT / "script/check/fixtures/architecture"

PACKAGE_PREFIX = "com.sconnect.server."
SIMULATION_PACKAGE = "com.sconnect.server.service.simulation"
CONTROLLER_PACKAGE = "com.sconnect.server.controller"

# ADR-0003 (SDP 6.1.3 example): the simulation kernel is reached only through the approved adapter.
# Starting a kernel process or naming a kernel script anywhere else is a bypass.
KERNEL_ADAPTER_WHITELIST = frozenset(
    {
        "deliverable/core/src/application/src/main/java/com/sconnect/server/"
        "service/simulation/SimulationService.java",
    }
)

# Preserve line numbers while removing comments and, where needed, literals.
JAVA_TOKEN = re.compile(
    r'"""[\s\S]*?"""|"(?:\\.|[^"\\])*"|\x27(?:\\.|[^\x27\\])*\x27|//[^\n]*|/\*[\s\S]*?\*/'
)
PROCESS_CALL = re.compile(
    r"(?P<ProcessBuilder>\bnew\s+ProcessBuilder)\s*\(|"
    r"(?P<Runtime>\bRuntime\s*\.\s*getRuntime\s*\(\s*\)\s*\.\s*exec)\s*\("
)
FIRST_COMMAND = re.compile(r'\s*(?:new\s+String\s*\[\s*\]\s*\{\s*)?"([^"\n]+)"(?=\s*[,)}])')
KERNEL_EXECUTABLE = re.compile(r'(?:^|[/\\\s])(?:python(?:[23](?:\.\d+)?)?|py)(?:\.exe)?(?:\s|$)', re.I)
KERNEL_SCRIPTS = ("script/simulation", "simulate_worker.py")
QUALIFIED = re.compile(r"\b(com\.sconnect\.server(?:\.[a-z_]\w*)*)\.[A-Z]\w*")
PACKAGE_RE = re.compile(r"^\s*package\s+([A-Za-z0-9_.]+)\s*;")
IMPORT_RE = re.compile(r"^\s*import\s+(static\s+)?([A-Za-z0-9_.]+(?:\.\*)?)\s*;")
HUNK_RE = re.compile(r"^@@ -\d+(?:,\d+)? \+(\d+)(?:,\d+)? @@")

RULE_ORDER = ("ARCH-01", "ARCH-02", "ARCH-03")
EXIT_PASS, EXIT_VIOLATION, EXIT_USAGE = 0, 1, 2


class UsageError(Exception):
    """Usage or environment problem; maps to exit code 2."""


def relative_to_root(root: pathlib.Path, path: pathlib.Path) -> str:
    return path.relative_to(root).as_posix()


def main_roots(root: pathlib.Path) -> list[pathlib.Path]:
    roots = []
    for candidate in root.glob(MAIN_GLOB):
        if not candidate.is_dir():
            continue
        rel = candidate.relative_to(root).as_posix()
        if rel.endswith("/src/test") or "/target/" in rel:
            continue
        roots.append(candidate)
    return sorted(roots)


def java_files(root: pathlib.Path) -> list[pathlib.Path]:
    files = []
    for base in main_roots(root):
        for path in sorted(base.rglob("*.java")):
            rel = path.relative_to(root).as_posix()
            if "/src/test/" in rel or "/target/" in rel:
                continue
            files.append(path)
    return files


def package_from_rel(rel: str) -> str | None:
    marker = "/src/main/java/"
    if marker not in rel:
        return None
    tail = rel.split(marker, 1)[1]
    directory = pathlib.PurePosixPath(tail).parent.as_posix()
    if directory in ("", "."):
        return None
    return directory.replace("/", ".")


def java_text(text: str, *, literals: bool = False) -> str:
    def replace(match: re.Match) -> str:
        token = match.group()
        if literals and not token.startswith(("//", "/*")):
            return token
        return "".join("\n" if char == "\n" else " " for char in token)
    return JAVA_TOKEN.sub(replace, text)


def package_of(lines: list[str], rel: str) -> str:
    for line in lines:
        match = PACKAGE_RE.match(line)
        if match:
            return match.group(1)
    return package_from_rel(rel) or ""


def target_package(import_path: str, static: bool) -> str:
    """Package an import points at, dropping class/member/wildcard suffixes."""
    value = import_path.strip()
    star = value.endswith(".*")
    if star:
        value = value[:-2]
    parts = value.split(".")
    if static and not star:
        parts.pop()
    if not star or static:
        while parts and parts[-1][:1].isupper():
            parts.pop()
    return ".".join(parts)


def short_package(package: str) -> str:
    if package.startswith(PACKAGE_PREFIX):
        return package[len(PACKAGE_PREFIX) :]
    return package


def parse_sources(sources: dict[str, str]) -> list[tuple[str, str, list[str]]]:
    parsed = []
    for rel, text in sources.items():
        lines = java_text(text).splitlines()
        parsed.append((rel, package_of(lines, rel), lines))
    return parsed


def dependencies(line: str) -> set[str]:
    match = IMPORT_RE.match(line)
    if match:
        return {target_package(match.group(2), bool(match.group(1)))}
    if PACKAGE_RE.match(line):
        return set()
    return {match.group(1) for match in QUALIFIED.finditer(line)}


def check_arch01(parsed) -> list[str]:
    violations = []
    for rel, package, lines in parsed:
        if package != SIMULATION_PACKAGE and not package.startswith(SIMULATION_PACKAGE + "."):
            continue
        for number, line in enumerate(lines, 1):
            for target in sorted(dependencies(line)):
                if target == CONTROLLER_PACKAGE or target.startswith(CONTROLLER_PACKAGE + "."):
                    violations.append(f"{rel}:{number}；依赖边 {short_package(package)} → {short_package(target)}")
    return violations


def check_arch02(sources: dict[str, str]) -> list[str]:
    violations = []
    for rel, text in sources.items():
        if rel in KERNEL_ADAPTER_WHITELIST:
            continue
        clean = java_text(text, literals=True)
        code = java_text(text)
        for number, line in enumerate(clean.splitlines(), 1):
            for symbol in KERNEL_SCRIPTS:
                if symbol in line:
                    violations.append(f"{rel}:{number}；命中符号 {symbol}")
        for match in PROCESS_CALL.finditer(code):
            first = FIRST_COMMAND.match(clean, match.end())
            if first and not KERNEL_EXECUTABLE.search(first.group(1)):
                continue
            symbol = "ProcessBuilder" if match.lastgroup == "ProcessBuilder" else "Runtime.getRuntime().exec"
            number = clean.count("\n", 0, match.start()) + 1
            violations.append(f"{rel}:{number}；命中符号 {symbol}")
    return violations


def package_graph(parsed):
    packages = {package for _, package, _ in parsed}
    locations = {}
    for rel, package, lines in parsed:
        for number, line in enumerate(lines, 1):
            for target in sorted(dependencies(line)):
                if target != package and target in packages:
                    locations.setdefault((package, target), (rel, number))
    return packages, locations


def shortest_path(edges: dict[str, set[str]], start: str, goal: str) -> list[str] | None:
    if start == goal:
        return [start]
    previous: dict[str, str | None] = {start: None}
    queue = collections.deque([start])
    while queue:
        node = queue.popleft()
        for neighbour in sorted(edges.get(node, ())):
            if neighbour in previous:
                continue
            previous[neighbour] = node
            if neighbour == goal:
                path = [goal]
                while previous[path[-1]] is not None:
                    path.append(previous[path[-1]])
                return list(reversed(path))
            queue.append(neighbour)
    return None


def canonical_cycle(cycle: list[str]) -> tuple[str, ...]:
    nodes = cycle[:-1] if len(cycle) > 1 and cycle[0] == cycle[-1] else cycle
    rotations = [tuple(nodes[index:] + nodes[:index]) for index in range(len(nodes))]
    return min(rotations)


def added_import_lines(diff_text: str) -> list[tuple[str, int, str, bool]]:
    """(path, line number, import path, static) for added Java import lines in a unified diff."""
    added = []
    path: str | None = None
    new_line = 0
    for raw in diff_text.splitlines():
        if raw.startswith("diff --git "):
            path = None
            continue
        if raw.startswith("+++ "):
            target = raw[4:].strip()
            if target.startswith("b/"):
                target = target[2:]
            path = None if target == "/dev/null" else target
            continue
        if raw.startswith("--- "):
            continue
        if raw.startswith("@@ "):
            match = HUNK_RE.match(raw)
            new_line = int(match.group(1)) if match else 0
            continue
        if path is None:
            continue
        if raw.startswith("+"):
            content = raw[1:]
            match = IMPORT_RE.match(content)
            if match:
                added.append((path, new_line, match.group(2), bool(match.group(1))))
            new_line += 1
        elif raw.startswith(" "):
            new_line += 1
        # `-` lines and `\ No newline` markers do not advance the new file.
    return added


def check_arch03(parsed, baseline, fixture_edges=()) -> list[str]:
    _, current = package_graph(parsed)
    edges = collections.defaultdict(set)
    for source, target in current:
        edges[source].add(target)
    if baseline is None:
        candidates = {}
        by_file = {rel: package for rel, package, _ in parsed}
        for rel, line, import_path, static in fixture_edges:
            edge = (by_file.get(rel), target_package(import_path, static))
            if edge in current:
                candidates[edge] = (rel, line)
    else:
        _, before = package_graph(baseline)
        candidates = {edge: loc for edge, loc in current.items() if edge not in before}
    violations = []
    reported = set()
    for (source, target), (rel, number) in candidates.items():
        path_back = shortest_path(edges, target, source)
        if not path_back:
            continue
        cycle = [source] + path_back
        key = canonical_cycle(cycle)
        if key not in reported:
            reported.add(key)
            chain = " → ".join(short_package(package) for package in cycle)
            violations.append(f"环路径 {chain}；首条边 {rel}:{number}")
    return violations


def run_git(args: list[str], root: pathlib.Path) -> subprocess.CompletedProcess:
    try:
        return subprocess.run(
            ["git", *args],
            cwd=str(root),
            capture_output=True,
            text=True,
            encoding="utf-8",
            errors="replace",
        )
    except OSError as exc:  # git missing
        raise UsageError(f"无法执行 git: {exc}") from exc


def git_output(root: pathlib.Path, *args: str) -> str:
    proc = run_git(list(args), root)
    if proc.returncode:
        raise UsageError(proc.stderr.strip() or f"git {args[0]} 失败")
    return proc.stdout


def git_merge_base(root: pathlib.Path, base: str, head: str) -> str:
    ref = git_output(root, "rev-parse", "--verify", "--end-of-options", f"{base}^{{commit}}").strip()
    return git_output(root, "merge-base", ref, head).strip()


def git_sources(root: pathlib.Path, commit: str, cache: dict[str, str], metadata=False):
    paths = ["deliverable/core/src"]
    if metadata:
        paths.append("standards/architecture.yaml")
    entries = {}
    for entry in git_output(root, "ls-tree", "-r", "-z", commit, "--", *paths).split("\0"):
        if not entry:
            continue
        meta, rel = entry.split("\t", 1)
        mode, kind, oid = meta.split()
        java = (rel.endswith(".java") and "/src/main/java/" in rel and "/target/" not in rel)
        if (java or rel == "standards/architecture.yaml") and kind == "blob":
            if mode not in ("100644", "100755"):
                raise UsageError(f"源码或规则文件须为普通 Git blob: {rel}")
            entries[rel] = oid
    missing = list(dict.fromkeys(oid for oid in entries.values() if oid not in cache))
    if missing:
        proc = subprocess.run(["git", "cat-file", "--batch"], cwd=root, capture_output=True,
                              input=("\n".join(missing) + "\n").encode("ascii"), check=False)
        if proc.returncode:
            raise UsageError("无法读取 Git 源码快照")
        stream = io.BytesIO(proc.stdout)
        for oid in missing:
            header = stream.readline().split()
            if len(header) != 3 or header[:2] != [oid.encode("ascii"), b"blob"]:
                raise UsageError(f"无法读取 Git blob: {oid}")
            content = stream.read(int(header[2]))
            if stream.read(1) != b"\n":
                raise UsageError(f"Git blob 读取不完整: {oid}")
            cache[oid] = content.decode("utf-8")
    return {rel: cache[oid] for rel, oid in entries.items()}


def load_rule_metadata(raw: str) -> tuple[int, list[str]]:
    try:
        data = json.loads(raw)
    except (OSError, json.JSONDecodeError) as exc:
        raise UsageError(f"无法读取规则元数据 {STANDARDS.relative_to(ROOT).as_posix()}: {exc}") from exc
    if not isinstance(data, dict) or not isinstance(data.get("rules"), list):
        raise UsageError("架构规则元数据格式无效")
    version = data.get("version")
    if not isinstance(version, int):
        raise UsageError("standards/architecture.yaml 缺少整数 version 字段")
    rule_ids = [
        rule.get("id")
        for rule in data.get("rules", [])
        if isinstance(rule, dict) and isinstance(rule.get("id"), str)
    ]
    missing = [rule_id for rule_id in RULE_ORDER if rule_id not in rule_ids]
    if missing:
        raise UsageError(f"standards/architecture.yaml 缺少规则: {', '.join(missing)}")
    return version, rule_ids


def command_display() -> str:
    entry = os.environ.get("ARCH_LINT_COMMAND")
    if entry:
        return entry
    argv0 = pathlib.Path(sys.argv[0])
    try:
        shown = argv0.resolve().relative_to(ROOT).as_posix()
    except ValueError:
        shown = sys.argv[0]
    rest = " ".join(sys.argv[1:])
    return f"{shown} {rest}".strip()


def format_block(
    rule_id: str,
    commit: str,
    command: str,
    version: int,
    violations: list[str],
    report: str | None,
    note: str | None = None,
) -> str:
    usage_problem = note is not None and not violations
    if violations:
        result = "违规"
    elif usage_problem:
        result = "未复检"
    else:
        result = "通过"
    if usage_problem:
        recheck = "未复检"
    elif violations:
        recheck = "仍违规"
    else:
        recheck = "通过"
    lines = [
        f"规则编号: {rule_id}",
        f"提交号: {commit}",
        f"检查命令与规则版本: {command}（ARCH 规则 v{version}）",
        f"结果: {result}",
    ]
    if violations:
        if len(violations) == 1:
            lines.append(f"违规位置: {violations[0]}")
        else:
            lines.append("违规位置:")
            lines.extend(f"  {violation}" for violation in violations)
    else:
        lines.append("违规位置: —")
    if note:
        lines.append(f"说明: {note}")
    lines.extend(
        [
            "修复提交: —",
            f"复检结果: {recheck}",
            "证据链接: —",
        ]
    )
    if report:
        lines.append(f"报告: {report}")
    return "\n".join(lines)


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        prog="architecture.sh",
        allow_abbrev=False,
        description="SDP 6.1.3 架构规则检查（ARCH-01/02/03），退出码 0 通过 / 1 违规 / 2 用法或环境错误。",
    )
    parser.add_argument("--base", metavar="<ref>", help="ARCH-03 的比较基线；内部取 git merge-base <ref> HEAD")
    parser.add_argument("--self-test", action="store_true", help="跑 script/check/fixtures/architecture 正反例，不依赖 git")
    parser.add_argument("--report", metavar="<file>", help="把与 stdout 相同的文本写入文件")
    # Fixture seams used by --self-test and isolated runs.
    parser.add_argument("--rule", choices=list(RULE_ORDER), help=argparse.SUPPRESS)
    parser.add_argument("--root", help=argparse.SUPPRESS)
    parser.add_argument("--diff-file", help=argparse.SUPPRESS)
    return parser


def self_test() -> int:
    """Run the isolated fixtures through the real CLI; no git, no network."""
    cases = [
        ("ARCH-01", "arch01/pass", None, EXIT_PASS, (), ("依赖边",)),
        (
            "ARCH-01",
            "arch01/fail",
            None,
            EXIT_VIOLATION,
            (
                "deliverable/core/src/application/src/main/java/com/sconnect/server/service/simulation/"
                "LoadScenarioService.java:18；依赖边 service.simulation → controller",
            ),
            (),
        ),
        ("ARCH-02", "arch02/pass", None, EXIT_PASS, (), ("命中符号", "ProcessBuilder")),
        (
            "ARCH-02",
            "arch02/fail",
            None,
            EXIT_VIOLATION,
            (
                "SimulationController.java:10；命中符号 ProcessBuilder",
                "SimulationController.java:10；命中符号 script/simulation",
                "SimulationController.java:10；命中符号 simulate_worker.py",
                "ScenarioRunner.java:11；命中符号 Runtime.getRuntime().exec",
            ),
            ("ScenarioRunner.java:10", "availableProcessors"),
        ),
        ("ARCH-03", "arch03/pass", "added-imports.patch", EXIT_PASS, (), ("环路径",)),
        (
            "ARCH-03",
            "arch03/fail",
            "added-imports.patch",
            EXIT_VIOLATION,
            (
                "环路径 service.scenario → service.simulation → service.scenario；"
                "首条边 deliverable/core/src/application/src/main/java/com/sconnect/server/"
                "service/scenario/ScenarioService.java:5",
            ),
            (),
        ),
    ]
    child_env = {key: value for key, value in os.environ.items() if key != "ARCH_LINT_COMMAND"}
    script = str(pathlib.Path(__file__).resolve())
    results: list[tuple[str, bool, list[str]]] = []

    def run_case(name: str, args: list[str], expect_code: int, contains, absent):
        proc = subprocess.run(
            [sys.executable, script, *args],
            cwd=str(ROOT),
            capture_output=True,
            text=True,
            encoding="utf-8",
            errors="replace",
            env=child_env,
        )
        output = proc.stdout + proc.stderr
        problems = []
        if proc.returncode != expect_code:
            problems.append(f"退出码 {proc.returncode}，期望 {expect_code}")
        for needle in contains:
            if needle not in output:
                problems.append(f"输出缺少 {needle!r}")
        for needle in absent:
            if needle in output:
                problems.append(f"输出不应包含 {needle!r}")
        results.append((f"{name}（退出码 {proc.returncode}）", not problems, problems))
        if problems:
            print(f"[失败] {name}: {'；'.join(problems)}")
            print("--- 子进程输出 ---")
            print(output.rstrip())
            print("------------------")

    for rule_id, sample, patch, expect_code, contains, absent in cases:
        fixture_root = FIXTURES / sample
        args = ["--rule", rule_id, "--root", fixture_root.relative_to(ROOT).as_posix()]
        if patch:
            args += ["--diff-file", (fixture_root / patch).relative_to(ROOT).as_posix()]
        run_case(f"{rule_id} {sample}", args, expect_code, contains, absent)

    run_case(
        "ARCH-03 缺 --base 用法错误",
        ["--rule", "ARCH-03", "--root", (FIXTURES / "arch03/pass").relative_to(ROOT).as_posix()],
        EXIT_USAGE,
        ("需要 --base",),
        (),
    )

    # ARCH-03 non-ASCII path regression: without core.quotepath=false git C-quotes
    # non-ASCII paths in `+++` lines, which would silently skip a new import edge.
    with tempfile.TemporaryDirectory() as tmp:
        repo = pathlib.Path(tmp) / "repo"
        java_root = repo / "deliverable/core/src/application/src/main/java/com/sconnect/server"
        sim = java_root / "service/simulation/SimulationService.java"
        scen = java_root / "service/scenario/ScenarioService.java"
        sim.parent.mkdir(parents=True)
        scen.parent.mkdir(parents=True)
        sim.write_text(
            "package com.sconnect.server.service.simulation;\n"
            "import com.sconnect.server.service.scenario.ScenarioService;\n"
            "class SimulationService {}\n",
            encoding="utf-8",
        )
        scen.write_text(
            "package com.sconnect.server.service.scenario;\n"
            "class ScenarioService {}\n",
            encoding="utf-8",
        )
        git_env = dict(os.environ)
        git_env.update(
            {
                "GIT_AUTHOR_NAME": "arch-self-test",
                "GIT_AUTHOR_EMAIL": "selftest@example.invalid",
                "GIT_COMMITTER_NAME": "arch-self-test",
                "GIT_COMMITTER_EMAIL": "selftest@example.invalid",
            }
        )

        def run_git_in(repo_dir: pathlib.Path, *git_args: str) -> None:
            subprocess.run(
                ["git", *git_args],
                cwd=str(repo_dir),
                capture_output=True,
                text=True,
                encoding="utf-8",
                errors="replace",
                env=git_env,
                check=True,
            )

        run_git_in(repo, "init", "-q")
        run_git_in(repo, "add", ".")
        run_git_in(repo, "commit", "-q", "-m", "base")
        non_ascii = java_root / "service/scenario/中文.java"
        non_ascii.write_text(
            "package com.sconnect.server.service.scenario;\n"
            "import com.sconnect.server.service.simulation.SimulationService;\n"
            "class 中文 {}\n",
            encoding="utf-8",
        )
        run_git_in(repo, "add", ".")
        run_git_in(repo, "commit", "-q", "-m", "add non-ascii import")
        run_case(
            "ARCH-03 非 ASCII 新增路径（quotePath）",
            ["--rule", "ARCH-03", "--root", repo.as_posix(), "--base", "HEAD~1"],
            EXIT_VIOLATION,
            ("环路径", "中文.java"),
            (),
        )

    for line, passed, _ in results:
        print(f"[{'通过' if passed else '失败'}] {line}")
    passed_count = sum(1 for _, passed, _ in results if passed)
    print(f"架构 Lint 自检：{passed_count}/{len(results)} 通过（fixtures: script/check/fixtures/architecture）")
    return EXIT_PASS if passed_count == len(results) else EXIT_VIOLATION


def write_report(report: str | None, text: str) -> bool:
    if not report:
        return True
    report_path = pathlib.Path(report)
    try:
        if report_path.parent and not report_path.parent.exists():
            report_path.parent.mkdir(parents=True, exist_ok=True)
        report_path.write_text(text, encoding="utf-8")
    except OSError as exc:
        print(f"架构 Lint: 无法写入报告 {report}: {exc}", file=sys.stderr)
        return False
    return True


def main(argv: list[str] | None = None) -> int:
    parser = build_parser()
    args = parser.parse_args(argv)
    if args.self_test:
        buffer = io.StringIO()
        with contextlib.redirect_stdout(buffer):
            code = self_test()
        text = buffer.getvalue()
        sys.stdout.write(text)
        sys.stdout.flush()
        if not write_report(args.report, text):
            return EXIT_USAGE
        return code

    try:
        root = ROOT if args.root is None else pathlib.Path(args.root)
        if not root.is_absolute():
            root = ROOT / root
        root = root.resolve()
        if not root.is_dir():
            raise UsageError(f"扫描根目录不存在: {args.root}")
        commit = "合成样例"
        base_sha = None
        cache = {}
        if args.root is None or args.base:
            if args.diff_file:
                raise UsageError("Git 检查不能与 fixture diff 混用")
            commit = git_output(root, "rev-parse", "--verify", "HEAD^{commit}").strip()
            if git_output(root, "status", "--porcelain", "--untracked-files=all", "--",
                          "deliverable/core/src", "standards/architecture.yaml", "script/check"):
                raise UsageError("架构检查要求源码、规则及检查脚本的工作区干净")
            sources = git_sources(root, commit, cache, metadata=args.root is None)
        else:
            sources = {relative_to_root(root, path): path.read_text(encoding="utf-8")
                       for path in java_files(root)}
        rules = sources.pop("standards/architecture.yaml", None)
        if args.root is None and rules is None:
            raise UsageError("受检提交缺少 standards/architecture.yaml")
        if not sources:
            raise UsageError(f"未找到 Java 主代码（{MAIN_GLOB}）")
        version, rule_ids = load_rule_metadata(rules if rules is not None else STANDARDS.read_text(encoding="utf-8"))
        selected = [args.rule] if args.rule else [rid for rid in rule_ids if rid in RULE_ORDER]
        parsed = parse_sources(sources)
        command = command_display()
        report = args.report
        exit_code = EXIT_PASS
        blocks: list[str] = []

        for rule_id in selected:
            violations: list[str] = []
            note: str | None = None
            if rule_id == "ARCH-01":
                violations = check_arch01(parsed)
            elif rule_id == "ARCH-02":
                violations = check_arch02(sources)
            elif rule_id == "ARCH-03":
                try:
                    if args.base:
                        base_sha = git_merge_base(root, args.base, commit)
                        baseline = parse_sources(git_sources(root, base_sha, cache))
                        violations = check_arch03(parsed, baseline)
                    elif args.diff_file and args.root:
                        diff_path = pathlib.Path(args.diff_file)
                        if not diff_path.is_absolute():
                            diff_path = ROOT / diff_path
                        imports = added_import_lines(diff_path.read_text(encoding="utf-8"))
                        violations = check_arch03(parsed, None, imports)
                    else:
                        raise UsageError("需要 --base <ref>：ARCH-03 比较新增包级依赖边")
                except UsageError as exc:
                    note = str(exc)
                    exit_code = EXIT_USAGE
            blocks.append(
                format_block(rule_id, commit, command, version, violations, report, note)
            )
            if violations:
                exit_code = EXIT_VIOLATION if exit_code == EXIT_PASS else exit_code

        text = f"有效基线: {base_sha or '未比较'}\n\n" + "\n\n".join(blocks) + "\n"
        if not write_report(report, text):
            return EXIT_USAGE
        sys.stdout.write(text)
        return exit_code
    except (UsageError, OSError, UnicodeError) as exc:
        message = f"架构 Lint: {exc}\n"
        sys.stdout.write(message)
        write_report(args.report, message)
        return EXIT_USAGE


if __name__ == "__main__":
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")
    if hasattr(sys.stderr, "reconfigure"):
        sys.stderr.reconfigure(encoding="utf-8")
    sys.exit(main())
