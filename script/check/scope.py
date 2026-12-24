#!/usr/bin/env python3
"""Checks that every changed file stays inside the allowed scope.

The changed files are the paths from `git diff --name-only` between the
merge-base of `--base` and HEAD and HEAD itself. Every changed file must match
at least one `--allow` glob. The built-in protected globs (`standards/**`,
`.github/**`, `tests/**`, `SDP.md`, `doc/baselines.md`) are always rejected,
even when an allow glob also matches the same file.

Globs are anchored at the repository root: `*` and `?` never cross `/`, `**`
does. Exit code 0 when every changed file is allowed, 1 when at least one
file is out of scope or protected, 2 on usage or environment errors.
"""
import json
import os
import pathlib
import re
import shutil
import subprocess
import sys
import tempfile

PROTECTED_GLOBS = (
    "standards/**",
    ".github/**",
    "tests/**",
    "SDP.md",
    "doc/baselines.md",
)

USAGE = (
    "用法: script/check/scope.sh --base <ref> --allow <glob> [--allow <glob>]... "
    "[--report <file>] | script/check/scope.sh --self-test [--report <file>]"
)


class UsageError(Exception):
    """Raised when the command line cannot be understood."""


def configure_streams() -> None:
    """Keep stdout/report byte-identical on every platform."""
    for stream in (sys.stdout, sys.stderr):
        try:
            stream.reconfigure(encoding="utf-8", errors="replace", newline="\n")
        except (AttributeError, ValueError):
            pass


def compile_glob(pattern: str) -> re.Pattern:
    """Translates a root-anchored glob (`*` within a segment, `**` across)."""
    parts = []
    index = 0
    length = len(pattern)
    while index < length:
        char = pattern[index]
        if char == "*":
            if index + 1 < length and pattern[index + 1] == "*":
                index += 2
                if index < length and pattern[index] == "/":
                    parts.append("(?:.*/)?")
                    index += 1
                else:
                    parts.append(".*")
                continue
            parts.append("[^/]*")
            index += 1
            continue
        if char == "?":
            parts.append("[^/]")
            index += 1
            continue
        if char == "[":
            end = index + 1
            if end < length and pattern[end] in "!^":
                end += 1
            if end < length and pattern[end] == "]":
                end += 1
            while end < length and pattern[end] != "]":
                end += 1
            if end >= length:
                parts.append(re.escape(char))
                index += 1
                continue
            body = pattern[index + 1:end]
            if body.startswith(("!", "^")):
                body = "^" + body[1:]
            body = body.replace("\\", "\\\\")
            parts.append("[" + body + "]")
            index = end + 1
            continue
        parts.append(re.escape(char))
        index += 1
    return re.compile("^" + "".join(parts) + "$")


def emit(lines, report_path, code):
    """Prints the result and mirrors the same text to --report, if given."""
    text = "".join(line + "\n" for line in lines)
    sys.stdout.write(text)
    sys.stdout.flush()
    if report_path:
        try:
            target = pathlib.Path(report_path)
            if target.parent and not target.parent.exists():
                target.parent.mkdir(parents=True, exist_ok=True)
            with open(target, "w", encoding="utf-8", newline="\n") as handle:
                handle.write(text)
        except OSError as exc:
            sys.stderr.write(f"scope: 无法写入报告 {report_path}: {exc}\n")
            return 2
    return code


def parse_args(argv):
    opts = {
        "base": None,
        "allow": [],
        "report": None,
        "self_test": False,
        "help": False,
    }
    index = 0
    while index < len(argv):
        arg = argv[index]
        if arg == "--self-test":
            opts["self_test"] = True
            index += 1
        elif arg in ("-h", "--help"):
            opts["help"] = True
            index += 1
        elif arg in ("--base", "--allow", "--report") or any(
            arg.startswith(name + "=") for name in ("--base", "--allow", "--report")
        ):
            name, sep, inline = arg.partition("=")
            if sep:
                value = inline
                index += 1
            else:
                if index + 1 >= len(argv) or argv[index + 1].startswith("--"):
                    raise UsageError(f"{name} 缺少参数值")
                value = argv[index + 1]
                index += 2
            if value == "":
                raise UsageError(f"{name} 的参数值不能为空")
            if name == "--base":
                if opts["base"] is not None:
                    raise UsageError("--base 只能指定一次")
                opts["base"] = value
            elif name == "--allow":
                opts["allow"].append(value)
            else:
                if opts["report"] is not None:
                    raise UsageError("--report 只能指定一次")
                opts["report"] = value
        else:
            raise UsageError(f"未知参数: {arg}")
    return opts


def git(root, *args):
    return subprocess.run(
        ["git", *args],
        cwd=root,
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
        text=True,
        encoding="utf-8",
        errors="replace",
    )


def run_check(opts):
    lines = []
    report = opts["report"]

    top = subprocess.run(
        ["git", "rev-parse", "--show-toplevel"],
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
        text=True,
        encoding="utf-8",
        errors="replace",
    )
    if top.returncode != 0 or not top.stdout.strip():
        lines.append("scope: 环境错误: 当前目录不是 git 仓库（或 Git 不可用）")
        return emit(lines, report, 2)

    root = top.stdout.strip().splitlines()[0].strip()

    head = git(root, "rev-parse", "--verify", "HEAD")
    if head.returncode != 0:
        lines.append("scope: 环境错误: 无法解析 HEAD")
        return emit(lines, report, 2)

    merge_base_proc = git(root, "merge-base", opts["base"], "HEAD")
    if merge_base_proc.returncode != 0 or not merge_base_proc.stdout.strip():
        detail = (merge_base_proc.stderr or "").strip() or merge_base_proc.stdout.strip() or "未知原因"
        lines.append(f"scope: 环境错误: 无法计算 merge-base({opts['base']}, HEAD): {detail}")
        return emit(lines, report, 2)
    merge_base = merge_base_proc.stdout.strip().splitlines()[0].strip()

    diff = git(root, "diff", "--name-only", "--no-renames", "-z", merge_base, "HEAD")
    if diff.returncode != 0:
        detail = (diff.stderr or "").strip() or "未知原因"
        lines.append(f"scope: 环境错误: git diff 失败: {detail}")
        return emit(lines, report, 2)

    changed = sorted({path for path in diff.stdout.split("\0") if path})

    try:
        allow_matchers = [(glob, compile_glob(glob)) for glob in opts["allow"]]
    except re.error as exc:
        return emit([f"scope: 无效 --allow glob: {exc}"], report, 2)
    protected_matchers = [(glob, compile_glob(glob)) for glob in PROTECTED_GLOBS]

    violations = []
    allowed_count = 0
    for path in changed:
        protected_hit = next(
            (glob for glob, matcher in protected_matchers if matcher.match(path)), None
        )
        if protected_hit is not None:
            violations.append(f"受保护路径: {path}（命中 {protected_hit}）")
            continue
        if not any(matcher.match(path) for _, matcher in allow_matchers):
            violations.append(f"越界: {path}")
            continue
        allowed_count += 1

    lines.append(f"scope: base={opts['base']} merge-base={merge_base} changed={len(changed)}")
    for glob in opts["allow"]:
        lines.append(f"  allow: {glob}")
    lines.append(f"  protected: {' '.join(PROTECTED_GLOBS)}")
    if violations:
        lines.extend(violations)
        lines.append(
            f"scope: FAILED（{len(violations)} 项违规，"
            f"{allowed_count}/{len(changed)} 个改动文件在允许范围内）"
        )
        return emit(lines, report, 1)

    lines.append(f"scope: OK（{len(changed)} 个改动文件均在允许范围内）")
    return emit(lines, report, 0)


def run_self_test_scenario(fixture):
    files = fixture.get("files", [])
    allow = fixture.get("allow", [])
    expect_exit = fixture.get("expect_exit", 0)
    must_have = fixture.get("expect_output_contains", [])
    must_not = fixture.get("expect_output_not_contains", [])
    check_report = bool(fixture.get("check_report", True))

    env = os.environ.copy()
    for key in ("GIT_DIR", "GIT_WORK_TREE", "GIT_INDEX_FILE", "GIT_COMMON_DIR"):
        env.pop(key, None)
    identity = (
        "-c", "user.name=scope-selftest",
        "-c", "user.email=scope-selftest@example.invalid",
        "-c", "commit.gpgsign=false",
    )

    with tempfile.TemporaryDirectory(prefix="scope-selftest-") as tmp:
        repo = pathlib.Path(tmp)

        def git_in_repo(*args):
            return subprocess.run(
                ["git", *args],
                cwd=str(repo),
                stdout=subprocess.PIPE,
                stderr=subprocess.PIPE,
                text=True,
                encoding="utf-8",
                errors="replace",
                env=env,
            )

        init = git_in_repo("init", "-q")
        if init.returncode != 0:
            return False, f"git init 失败: {(init.stderr or '').strip()}"

        (repo / "fixture-base.txt").write_text("base\n", encoding="utf-8")
        add = git_in_repo("add", "-A")
        if add.returncode != 0:
            return False, f"git add 基线文件失败: {(add.stderr or '').strip()}"
        base_commit = git_in_repo(*identity, "commit", "-q", "-m", "fixture base")
        if base_commit.returncode != 0:
            return False, f"基线提交失败: {(base_commit.stderr or '').strip()}"
        base_sha = git_in_repo("rev-parse", "HEAD").stdout.strip()

        for relative in files:
            target = repo / relative
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_text("changed\n", encoding="utf-8")
        add = git_in_repo("add", "-A")
        if add.returncode != 0:
            return False, f"git add 改动文件失败: {(add.stderr or '').strip()}"
        change_commit = git_in_repo(
            *identity, "commit", "-q", "--allow-empty", "-m", "fixture change"
        )
        if change_commit.returncode != 0:
            return False, f"改动提交失败: {(change_commit.stderr or '').strip()}"

        command = [sys.executable, str(pathlib.Path(__file__).resolve())]
        if not fixture.get("omit_base", False):
            command += ["--base", str(fixture.get("base_ref", base_sha))]
        for glob in allow:
            command += ["--allow", glob]
        report_file = None
        if check_report:
            report_file = repo / ".scope-selftest-report.txt"
            command += ["--report", str(report_file)]

        proc = subprocess.run(
            command,
            cwd=str(repo),
            stdout=subprocess.PIPE,
            stderr=subprocess.PIPE,
            text=True,
            encoding="utf-8",
            errors="replace",
            env=env,
        )
        combined = proc.stdout + proc.stderr
        problems = []
        if proc.returncode != expect_exit:
            problems.append(f"退出码 {proc.returncode} != 期望 {expect_exit}")
        for needle in must_have:
            if needle not in combined:
                problems.append(f"输出缺少 {needle!r}")
        for needle in must_not:
            if needle in combined:
                problems.append(f"输出不应包含 {needle!r}")
        if check_report:
            if not report_file.is_file():
                problems.append("未写出 --report 文件")
            elif report_file.read_text(encoding="utf-8") != proc.stdout:
                problems.append("--report 文件内容与 stdout 不一致")

        if problems:
            snippet = " | ".join(line.strip() for line in combined.strip().splitlines()[:4])
            detail = "; ".join(problems)
            if snippet:
                detail += f"；实际输出: {snippet}"
            return False, detail
        return True, str(proc.returncode)


def run_self_test(report_path):
    lines = []
    fixtures_dir = pathlib.Path(__file__).resolve().parent / "fixtures" / "scope"
    if not fixtures_dir.is_dir():
        lines.append(f"scope self-test: 缺少 fixtures 目录 {fixtures_dir}")
        return emit(lines, report_path, 2)
    fixtures = sorted(fixtures_dir.glob("*.json"))
    if not fixtures:
        lines.append(f"scope self-test: {fixtures_dir} 下没有 fixture")
        return emit(lines, report_path, 2)
    if shutil.which("git") is None:
        lines.append("scope self-test: 环境中找不到 git")
        return emit(lines, report_path, 2)

    lines.append(f"scope self-test: {len(fixtures)} 个场景")
    failures = []
    for fixture_path in fixtures:
        try:
            fixture = json.loads(fixture_path.read_text(encoding="utf-8"))
        except (OSError, ValueError) as exc:
            failures.append(f"{fixture_path.name}: {exc}")
            lines.append(f"  FAIL {fixture_path.stem}: fixture 无法读取: {exc}")
            continue
        name = fixture.get("name", fixture_path.stem)
        passed, detail = run_self_test_scenario(fixture)
        if passed:
            lines.append(f"  PASS {name}: exit {detail}")
        else:
            lines.append(f"  FAIL {name}: {detail}")
            failures.append(f"{name}: {detail}")

    if failures:
        lines.append(f"scope self-test: FAILED（{len(failures)}/{len(fixtures)} 个场景未通过）")
        return emit(lines, report_path, 1)
    lines.append(f"scope self-test: OK（{len(fixtures)} 个场景全部通过）")
    return emit(lines, report_path, 0)


def main(argv):
    configure_streams()
    try:
        opts = parse_args(argv)
    except UsageError as exc:
        return emit([f"scope: 用法错误: {exc}", USAGE], None, 2)

    if opts["help"]:
        return emit([USAGE], opts["report"], 0)
    if opts["self_test"]:
        return run_self_test(opts["report"])

    problems = []
    if opts["base"] is None:
        problems.append("缺少 --base <ref>")
    if not opts["allow"]:
        problems.append("缺少 --allow <glob>")
    if problems:
        return emit(
            [f"scope: 用法错误: {'；'.join(problems)}", USAGE],
            opts["report"],
            2,
        )
    return run_check(opts)


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
