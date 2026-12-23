#!/usr/bin/env python3
"""Architecture lint for the SDP 6.1.3 rules ARCH-01, ARCH-02 and ARCH-03.

Why this exists
---------------
`standards/architecture.yaml` defines three architecture rules with no executable
check. This script turns the agreed minimum definitions into a repeatable check:

* ARCH-01 -- `com.sconnect.server.service.simulation` must not import from
  `com.sconnect.server.controller`. The rule is deliberately narrow: the two
  legacy `service.* -> controller.*` references elsewhere are out of scope and
  stay untouched.
* ARCH-02 -- only the approved simulation adapter may start the kernel:
  `ProcessBuilder`, `Runtime.getRuntime().exec` and kernel script path literals
  (`script/simulation`, `simulate_worker.py`) are allowed only in
  `SimulationService`. `src/test` is not scanned (its ProcessBuilder is a test
  stub). The whitelist below is the only exemption and cites ADR-0003 (SDP 6.1.3 example).
* ARCH-03 -- only a cycle closed by an import edge added since `--base` counts.
  The package graph is built from the main Java tree, and the two pre-existing
  package cycles in the repository are therefore never reported.

Scope
-----
* Main sources only: every `deliverable/core/src/**/src/main/java` root under the
  repository root (61 roots on 2026-12-23). `src/test` and `target/` are skipped.
  The console (webconsole) and non-Java configuration are not covered.
* Metadata (rule ids and version) comes from `standards/architecture.yaml`;
  the check never writes to it.

Exit codes: 0 pass, 1 violation, 2 usage or environment error.
`--report <file>` writes the same text as stdout to the file.

`--rule`, `--root` and `--diff-file` are fixture seams used by `--self-test`
(and for isolated runs); they never touch git or the network.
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

# Symbol reported in the violation line, and the pattern that detects it.
KERNEL_ACCESS_PATTERNS = (
    ("ProcessBuilder", re.compile(r"\bProcessBuilder\b")),
    ("Runtime.getRuntime().exec", re.compile(r"\bRuntime\s*\.\s*getRuntime\s*\(\s*\)\s*\.\s*exec\s*\(")),
    ("script/simulation", re.compile(r"script/simulation")),
    ("simulate_worker.py", re.compile(r"simulate_worker\.py")),
)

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


def read_lines(path: pathlib.Path) -> list[str]:
    return path.read_text(encoding="utf-8", errors="ignore").splitlines()


def package_of(path: pathlib.Path, rel: str) -> str:
    for line in read_lines(path):
        match = PACKAGE_RE.match(line)
        if match:
            return match.group(1)
    fallback = package_from_rel(rel)
    if fallback is None:
        raise UsageError(f"无法确定包名: {rel}")
    return fallback


def target_package(import_path: str, static: bool) -> str:
    """Package an import points at, dropping class/member/wildcard suffixes."""
    value = import_path.strip()
    star = value.endswith(".*")
    if star:
        value = value[:-2]
    parts = value.split(".")
    if star:
        if static:
            # `import static a.b.Type.*;` targets the package `a.b`.
            while parts and parts[-1][:1].isupper():
                parts.pop()
            if parts and not parts[-1][:1].isupper():
                parts.pop()
        return ".".join(parts)
    if static and parts and not parts[-1][:1].isupper():
        parts.pop()  # static member
    while parts and parts[-1][:1].isupper():
        parts.pop()  # class (or nested class)
    return ".".join(parts)


def short_package(package: str) -> str:
    if package.startswith(PACKAGE_PREFIX):
        return package[len(PACKAGE_PREFIX) :]
    return package


def check_arch01(root: pathlib.Path) -> list[str]:
    """Simulation package must not import the web controller package."""
    violations = []
    for path in java_files(root):
        rel = relative_to_root(root, path)
        package = package_of(path, rel)
        if not (package == SIMULATION_PACKAGE or package.startswith(SIMULATION_PACKAGE + ".")):
            continue
        for number, line in enumerate(read_lines(path), 1):
            match = IMPORT_RE.match(line)
            if not match:
                continue
            target = target_package(match.group(2), bool(match.group(1)))
            if target == CONTROLLER_PACKAGE or target.startswith(CONTROLLER_PACKAGE + "."):
                violations.append(
                    f"{rel}:{number}；依赖边 {short_package(package)} → {short_package(target)}"
                )
    return violations


def check_arch02(root: pathlib.Path) -> list[str]:
    """Only the approved adapter may reference the kernel process or its scripts."""
    violations = []
    for path in java_files(root):
        rel = relative_to_root(root, path)
        if rel in KERNEL_ADAPTER_WHITELIST:
            continue
        for number, line in enumerate(read_lines(path), 1):
            for symbol, pattern in KERNEL_ACCESS_PATTERNS:
                if pattern.search(line):
                    violations.append(f"{rel}:{number}；命中符号 {symbol}")
    return violations


def package_graph(root: pathlib.Path) -> tuple[set[str], dict[str, set[str]]]:
    """Package-level import graph over the main Java tree, edges to existing packages."""
    files = java_files(root)
    packages: set[str] = set()
    parsed = []
    for path in files:
        rel = relative_to_root(root, path)
        package = package_of(path, rel)
        packages.add(package)
        parsed.append((path, package))
    edges: dict[str, set[str]] = collections.defaultdict(set)
    for path, package in parsed:
        for line in read_lines(path):
            match = IMPORT_RE.match(line)
            if not match:
                continue
            target = target_package(match.group(2), bool(match.group(1)))
            if target != package and target in packages:
                edges[package].add(target)
    return packages, edges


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


def check_arch03(root: pathlib.Path, new_imports: list[tuple[str, int, str, bool]]) -> list[str]:
    """Report only cycles that a newly added import edge closes."""
    packages, edges = package_graph(root)
    violations = []
    reported: set[tuple[str, ...]] = set()
    for rel, line_number, import_path, static in new_imports:
        if not rel.endswith(".java") or not rel.startswith("deliverable/core/src/"):
            continue
        if "/src/main/java/" not in rel:
            continue
        path = root / rel
        if not path.is_file():
            continue
        source = package_of(path, rel)
        target = target_package(import_path, static)
        if target == source or target not in packages:
            continue
        path_back = shortest_path(edges, target, source)
        if not path_back:
            continue
        cycle = [source] + path_back
        key = canonical_cycle(cycle)
        if key in reported:
            continue
        reported.add(key)
        chain = " → ".join(short_package(package) for package in cycle)
        violations.append(f"环路径 {chain}；首条边 {rel}:{line_number}")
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


def git_commit(root: pathlib.Path) -> str:
    if root.resolve() != ROOT.resolve():
        return "—"
    result = run_git(["rev-parse", "HEAD"], root)
    if result.returncode != 0 or not result.stdout.strip():
        return "—"
    return result.stdout.strip()


def git_merge_base(root: pathlib.Path, base: str) -> str:
    result = run_git(["merge-base", base, "HEAD"], root)
    sha = result.stdout.strip()
    if result.returncode != 0 or not sha:
        detail = result.stderr.strip() or f"退出码 {result.returncode}"
        raise UsageError(f"无法计算 merge-base（--base {base}）: {detail}")
    return sha


def git_added_imports(root: pathlib.Path, merge_base: str) -> list[tuple[str, int, str, bool]]:
    result = run_git(
        ["-c", "core.quotepath=false", "diff", "--unified=0", f"{merge_base}..HEAD", "--", "*.java"],
        root,
    )
    if result.returncode != 0:
        detail = result.stderr.strip() or f"退出码 {result.returncode}"
        raise UsageError(f"无法读取 git diff: {detail}")
    return added_import_lines(result.stdout)


def load_rule_metadata() -> tuple[int, list[str]]:
    try:
        data = json.loads(STANDARDS.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as exc:
        raise UsageError(f"无法读取规则元数据 {STANDARDS.relative_to(ROOT).as_posix()}: {exc}") from exc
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
        if not main_roots(root):
            raise UsageError(
                f"未找到 Java 主代码目录（{MAIN_GLOB}）: {args.root or '仓库根目录'}"
            )
        version, rule_ids = load_rule_metadata()
        selected = [args.rule] if args.rule else [rid for rid in rule_ids if rid in RULE_ORDER]
        commit = git_commit(root)
        command = command_display()
        report = args.report
        exit_code = EXIT_PASS
        blocks: list[str] = []

        for rule_id in selected:
            violations: list[str] = []
            note: str | None = None
            if rule_id == "ARCH-01":
                violations = check_arch01(root)
            elif rule_id == "ARCH-02":
                violations = check_arch02(root)
            elif rule_id == "ARCH-03":
                try:
                    if args.base:
                        merge_base = git_merge_base(root, args.base)
                        imports = git_added_imports(root, merge_base)
                    elif args.diff_file:
                        diff_path = pathlib.Path(args.diff_file)
                        if not diff_path.is_absolute():
                            diff_path = ROOT / diff_path
                        if not diff_path.is_file():
                            raise UsageError(f"diff 文件不存在: {args.diff_file}")
                        imports = added_import_lines(
                            diff_path.read_text(encoding="utf-8", errors="replace")
                        )
                    else:
                        raise UsageError(
                            "需要 --base <ref>：ARCH-03 只判定 --base 以来新增 import 边引入的依赖环"
                        )
                    violations = check_arch03(root, imports)
                except UsageError as exc:
                    note = str(exc)
                    exit_code = EXIT_USAGE
            blocks.append(
                format_block(rule_id, commit, command, version, violations, report, note)
            )
            if violations:
                exit_code = EXIT_VIOLATION if exit_code == EXIT_PASS else exit_code

        text = "\n\n".join(blocks) + "\n"
        if not write_report(report, text):
            return EXIT_USAGE
        sys.stdout.write(text)
        return exit_code
    except UsageError as exc:
        print(f"架构 Lint: {exc}", file=sys.stderr)
        return EXIT_USAGE


if __name__ == "__main__":
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")
    if hasattr(sys.stderr, "reconfigure"):
        sys.stderr.reconfigure(encoding="utf-8")
    sys.exit(main())
