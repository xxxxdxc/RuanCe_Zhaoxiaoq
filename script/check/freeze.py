#!/usr/bin/env python3
"""Checks that QA-frozen test assets are protected.

Reads a freeze manifest shaped like standards/schemas/freeze.schema.json and
verifies three things:

1. every frozen file exists and its sha256 matches the manifest digest;
2. with --base, the diff between merge-base(base, HEAD) and HEAD touches no
   frozen path (even when the final content matches the digest);
3. with --results, every frozen test id is in `executed` and none is in
   `skipped`; without --results the execution scope is reported as unverified.

Exit codes: 0 pass, 1 violation, 2 usage or environment error.
"""
import contextlib
import hashlib
import io
import json
import os
import pathlib
import re
import shutil
import subprocess
import sys
import tempfile

ROOT = pathlib.Path(__file__).resolve().parents[2]
FIXTURES = ROOT / "script/check/fixtures/freeze"
SCRIPT = ROOT / "script/check/freeze.py"

USAGE = """用法: script/check/freeze.sh --manifest <json> [--base <ref>] [--results <json>] [--report <file>]
       script/check/freeze.sh --self-test [--report <file>]
退出码: 0 通过 / 1 违规 / 2 用法或环境错误"""

REQUIRED_FIELDS = (
    "test_sha",
    "files",
    "test_ids",
    "discovery_command",
    "run_command",
    "reference_version",
)
SHA_PATTERN = re.compile(r"[0-9a-f]{40}")
DIGEST_PATTERN = re.compile(r"sha256:[0-9a-f]{64}")


class UsageError(Exception):
    """Usage or environment error that maps to exit code 2."""


# --------------------------------------------------------------------------
# inputs


def parse_args(argv: list[str]):
    opts = {
        "manifest": None,
        "base": None,
        "results": None,
        "report": None,
        "self_test": False,
        "help": False,
    }
    errors: list[str] = []
    index = 0
    while index < len(argv):
        arg = argv[index]
        if arg == "--self-test":
            opts["self_test"] = True
            index += 1
        elif arg in ("-h", "--help"):
            opts["help"] = True
            index += 1
        elif arg in ("--manifest", "--base", "--results", "--report") or any(
            arg.startswith(name + "=") for name in ("--manifest", "--base", "--results", "--report")
        ):
            name, sep, inline = arg.partition("=")
            if sep:
                value = inline
                index += 1
            else:
                if index + 1 >= len(argv) or argv[index + 1].startswith("--"):
                    errors.append(f"{name} 缺少参数值")
                    break
                value = argv[index + 1]
                index += 2
            if value == "":
                errors.append(f"{name} 的参数值不能为空")
                continue
            key = name[2:]
            if opts[key] is not None:
                errors.append(f"{name} 重复指定")
                continue
            opts[key] = value
        else:
            errors.append(f"未知参数: {arg}")
            index += 1
    return opts, errors


def load_manifest(path_text: str) -> dict:
    path = pathlib.Path(path_text)
    if not path.is_file():
        raise UsageError(f"清单不存在: {path_text}")
    try:
        data = json.loads(path.read_text(encoding="utf-8"))
    except (OSError, UnicodeDecodeError) as exc:
        raise UsageError(f"无法读取清单 {path_text}: {exc}")
    except json.JSONDecodeError as exc:
        raise UsageError(f"清单不是合法 JSON: {path_text}: {exc}")
    if not isinstance(data, dict):
        raise UsageError("清单顶层必须是 JSON 对象")

    missing = [key for key in REQUIRED_FIELDS if key not in data]
    if missing:
        raise UsageError("清单缺少字段: " + ", ".join(missing))
    unknown = sorted(set(data) - set(REQUIRED_FIELDS))
    if unknown:
        raise UsageError("清单含未知字段: " + ", ".join(unknown))

    test_sha = data["test_sha"]
    if not isinstance(test_sha, str) or not SHA_PATTERN.fullmatch(test_sha):
        raise UsageError("清单字段 test_sha 必须是 40 位小写十六进制 commit SHA")
    for key in ("discovery_command", "run_command", "reference_version"):
        value = data[key]
        if not isinstance(value, str) or not value.strip():
            raise UsageError(f"清单字段 {key} 必须是非空字符串")

    files = data["files"]
    if not isinstance(files, list) or not files:
        raise UsageError("清单字段 files 必须是非空数组")
    seen_paths: set[str] = set()
    for index, entry in enumerate(files):
        if not isinstance(entry, dict):
            raise UsageError(f"清单 files[{index}] 必须是对象")
        extra = sorted(set(entry) - {"path", "digest"})
        if extra:
            raise UsageError(f"清单 files[{index}] 含未知字段: " + ", ".join(extra))
        file_path = entry.get("path")
        digest = entry.get("digest")
        if not isinstance(file_path, str) or not file_path.strip():
            raise UsageError(f"清单 files[{index}].path 必须是非空字符串")
        if not isinstance(digest, str) or not DIGEST_PATTERN.fullmatch(digest):
            raise UsageError(
                f"清单 files[{index}].digest 必须匹配 sha256:<64 位小写十六进制>"
            )
        normalised = normalise_path(file_path)
        if normalised in seen_paths:
            raise UsageError(f"清单 files 含重复路径: {file_path}")
        seen_paths.add(normalised)

    test_ids = data["test_ids"]
    if not isinstance(test_ids, list) or not test_ids:
        raise UsageError("清单字段 test_ids 必须是非空数组")
    for test_id in test_ids:
        if not isinstance(test_id, str) or not test_id.strip():
            raise UsageError("清单字段 test_ids 的每一项必须是非空字符串")
    if len(set(test_ids)) != len(test_ids):
        raise UsageError("清单字段 test_ids 含重复项")

    return data


def load_results(path_text: str) -> tuple[set[str], set[str]]:
    path = pathlib.Path(path_text)
    if not path.is_file():
        raise UsageError(f"结果文件不存在: {path_text}")
    try:
        data = json.loads(path.read_text(encoding="utf-8"))
    except (OSError, UnicodeDecodeError) as exc:
        raise UsageError(f"无法读取结果文件 {path_text}: {exc}")
    except json.JSONDecodeError as exc:
        raise UsageError(f"结果文件不是合法 JSON: {path_text}: {exc}")
    if not isinstance(data, dict):
        raise UsageError("结果文件顶层必须是 JSON 对象")
    values: dict[str, set[str]] = {}
    for key in ("executed", "skipped"):
        if key not in data:
            raise UsageError(f"结果文件缺少字段: {key}")
        items = data[key]
        if not isinstance(items, list) or not all(isinstance(item, str) for item in items):
            raise UsageError(f"结果文件字段 {key} 必须是字符串数组")
        values[key] = set(items)
    return values["executed"], values["skipped"]


# --------------------------------------------------------------------------
# checks


def normalise_path(path_text: str) -> str:
    normalised = path_text.replace("\\", "/")
    while normalised.startswith("./"):
        normalised = normalised[2:]
    return normalised


def sha256_bytes(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def sha256_file(path: pathlib.Path) -> str:
    return sha256_bytes(path.read_bytes())


def normalised_digests(raw: bytes) -> set[str]:
    """Digests of the same bytes with CRLF/LF line endings normalised both ways.

    Manifest digests are computed from the git blob (LF on Linux); a Windows
    checkout with core.autocrlf=true turns the same file into CRLF. Comparing
    the normalised bytes avoids a false "digest mismatch" while still rejecting
    any real content edit.
    """
    lf = raw.replace(b"\r\n", b"\n")
    crlf = lf.replace(b"\n", b"\r\n")
    return {"sha256:" + sha256_bytes(lf), "sha256:" + sha256_bytes(crlf)}


def run_git(args: list[str]) -> subprocess.CompletedProcess:
    try:
        return subprocess.run(
            ["git", *args],
            capture_output=True,
            text=True,
            encoding="utf-8",
            errors="replace",
        )
    except OSError as exc:
        raise UsageError(f"无法执行 git: {exc}")


def git_failure(proc: subprocess.CompletedProcess) -> str:
    message = (proc.stderr or proc.stdout).strip()
    return message or f"git 退出码 {proc.returncode}"


def diff_since_base(base: str) -> tuple[str, list[str]]:
    merge_base = run_git(["merge-base", base, "HEAD"])
    if merge_base.returncode != 0:
        raise UsageError(
            f"无法计算 merge-base（--base {base}）: {git_failure(merge_base)}"
        )
    base_sha = merge_base.stdout.strip()
    if not base_sha:
        raise UsageError(f"无法计算 merge-base（--base {base}）: 输出为空")
    # -z disables path quoting, so non-ASCII (e.g. Chinese) names stay intact.
    diff = run_git(["diff", "--name-only", "--no-renames", "-z", base_sha, "HEAD"])
    if diff.returncode != 0:
        raise UsageError(f"无法获取 diff（--base {base}）: {git_failure(diff)}")
    changed = [normalise_path(path) for path in diff.stdout.split("\0") if path]
    return base_sha, changed


def evaluate(opts: dict, out: "Output") -> int:
    manifest = load_manifest(opts["manifest"])
    results = load_results(opts["results"]) if opts.get("results") else None
    diff_info = diff_since_base(opts["base"]) if opts.get("base") else None

    entries = manifest["files"]
    test_ids = manifest["test_ids"]
    violations = 0

    out.add("冻结资产保护检查")
    out.add(f"清单: {opts['manifest']}")
    out.add(f"冻结文件: {len(entries)} 个；冻结用例 ID: {len(test_ids)} 个")
    out.add()

    # 1. frozen file digests
    out.add("[1] 冻结文件 sha256 摘要")
    for entry in entries:
        rel = entry["path"]
        expected = entry["digest"]
        target = pathlib.Path(rel)
        if not target.is_file():
            violations += 1
            out.add(f"  FAIL {rel} 文件不存在")
            continue
        raw = target.read_bytes()
        actual = "sha256:" + sha256_bytes(raw)
        if actual == expected:
            out.add(f"  OK   {rel} {expected}")
        elif expected in normalised_digests(raw):
            out.add(f"  OK   {rel} {expected}（工作区换行与清单不同，按换行归一化后一致）")
        else:
            violations += 1
            out.add(f"  FAIL {rel} 摘要不一致: 期望 {expected} 实际 {actual}")
    out.add()

    # 2. diff must not touch frozen paths
    out.add("[2] 冻结路径不得被 diff 触碰")
    if diff_info is not None:
        base_sha, changed = diff_info
        changed_set = set(changed)
        frozen_paths = [normalise_path(entry["path"]) for entry in entries]
        out.add(
            f"  --base {opts['base']}: 比较 {base_sha}..HEAD，diff 变更 {len(changed_set)} 个文件"
        )
        touched = [path for path in frozen_paths if path in changed_set]
        if touched:
            for path in touched:
                violations += 1
                out.add(f"  FAIL 冻结路径被 diff 触碰: {path}")
        else:
            out.add("  OK   未触碰冻结路径")
    else:
        out.add("  跳过: 未提供 --base，未校验 diff 是否触碰冻结路径")
    out.add()

    # 3. frozen test ids must all be executed and none skipped
    out.add("[3] 冻结用例执行范围")
    if results is not None:
        executed, skipped = results
        missing_ids = [test_id for test_id in test_ids if test_id not in executed]
        skipped_ids = [test_id for test_id in test_ids if test_id in skipped]
        for test_id in missing_ids:
            violations += 1
            out.add(f"  FAIL 缺失执行: {test_id}")
        for test_id in skipped_ids:
            violations += 1
            out.add(f"  FAIL 被跳过: {test_id}")
        if not missing_ids and not skipped_ids:
            out.add(f"  OK   {len(test_ids)} 个冻结用例 ID 均已执行且未被跳过")
    else:
        out.add(
            "  未验证执行范围（未提供 --results；test_ids ⊆ executed 与 skipped ∩ test_ids = ∅ 均未校验）"
        )
    out.add()

    if violations:
        out.add(f"结果: 违规 {violations} 项（退出码 1）")
        return 1
    unverified = []
    if diff_info is None:
        unverified.append("未校验 diff 路径")
    if results is None:
        unverified.append("未验证执行范围")
    if unverified:
        out.add(f"结果: 通过（{'；'.join(unverified)}）（退出码 0）")
    else:
        out.add("结果: 通过（退出码 0）")
    return 0


# --------------------------------------------------------------------------
# output


class Output:
    def __init__(self) -> None:
        self.lines: list[str] = []

    def add(self, text: str = "") -> None:
        self.lines.append(text)

    def text(self) -> str:
        return "\n".join(self.lines) + "\n"


def write_report(report_path: str | None, text: str) -> bool:
    if not report_path:
        return True
    path = pathlib.Path(report_path)
    try:
        if str(path.parent) not in ("", "."):
            path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text, encoding="utf-8")
    except OSError as exc:
        print(f"错误: 无法写入报告 {report_path}: {exc}", file=sys.stderr)
        return False
    return True


def emit(out: Output, report_path: str | None) -> bool:
    text = out.text()
    sys.stdout.write(text)
    sys.stdout.flush()
    return write_report(report_path, text)


# --------------------------------------------------------------------------
# self-test


def digest_of(path: pathlib.Path) -> str:
    return "sha256:" + hashlib.sha256(path.read_bytes()).hexdigest()


def run_freeze(cwd: pathlib.Path, *args: str):
    env = dict(os.environ)
    env.setdefault("PYTHONIOENCODING", "utf-8")
    proc = subprocess.run(
        [sys.executable, str(SCRIPT), *args],
        cwd=str(cwd),
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
        env=env,
    )
    return proc.returncode, proc.stdout, proc.stderr


def git(cwd: pathlib.Path, *args: str) -> None:
    env = dict(os.environ)
    env.update(
        {
            "GIT_AUTHOR_NAME": "freeze-self-test",
            "GIT_AUTHOR_EMAIL": "selftest@example.invalid",
            "GIT_COMMITTER_NAME": "freeze-self-test",
            "GIT_COMMITTER_EMAIL": "selftest@example.invalid",
        }
    )
    proc = subprocess.run(
        ["git", "-c", "commit.gpgsign=false", *args],
        cwd=str(cwd),
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
        env=env,
    )
    if proc.returncode != 0:
        raise RuntimeError(f"git {' '.join(args)} failed: {proc.stderr.strip()}")


def write_manifest(
    dest: pathlib.Path, digest: str, path: str = "tests/frozen_test.txt"
) -> None:
    template = (FIXTURES / "manifest.template.json").read_text(encoding="utf-8")
    text = template.replace("{{DIGEST}}", digest).replace("tests/frozen_test.txt", path)
    dest.write_text(text, encoding="utf-8")


def self_test() -> int:
    failures: list[str] = []
    passed = 0

    def check(name: str, cond: bool, detail: str = "") -> None:
        nonlocal passed
        if cond:
            passed += 1
            print(f"  PASS {name}")
        else:
            print(f"  FAIL {name}")
            if detail:
                for line in detail.strip().splitlines()[-12:]:
                    print(f"       {line}")
            failures.append(name)

    print("freeze self-test:")

    if shutil.which("git") is None:
        print("  FAIL 环境缺少 git")
        return 2

    with tempfile.TemporaryDirectory(prefix="freeze-selftest-") as raw_tmp:
        tmp = pathlib.Path(raw_tmp)

        # ---- plain workspace (no git): digests and results ----------------
        ws = tmp / "ws"
        (ws / "tests").mkdir(parents=True)
        frozen = ws / "tests/frozen_test.txt"
        shutil.copyfile(FIXTURES / "frozen/frozen_test.txt", frozen)
        manifest = tmp / "freeze.json"
        write_manifest(manifest, digest_of(frozen))

        code, out, err = run_freeze(
            ws, "--manifest", str(manifest), "--results", str(FIXTURES / "results.valid.json")
        )
        check(
            "合法清单与执行结果通过 (0)",
            code == 0 and "结果: 通过" in out and "未验证执行范围" not in out,
            f"exit={code}\nstdout:\n{out}\nstderr:\n{err}",
        )

        code, out, err = run_freeze(ws, "--manifest", str(manifest))
        check(
            "无 --results 时打印「未验证执行范围」且退 0",
            code == 0
            and "未验证执行范围" in out
            and "结果: 通过（" in out
            and "结果: 通过（退出码 0）" not in out,
            f"exit={code}\nstdout:\n{out}\nstderr:\n{err}",
        )

        report = tmp / "report" / "freeze-report.txt"
        code, out, err = run_freeze(ws, "--manifest", str(manifest), "--report", str(report))
        report_ok = (
            code == 0
            and report.is_file()
            and report.read_text(encoding="utf-8") == out
        )
        check(
            "--report 写入与 stdout 相同的文本",
            report_ok,
            f"exit={code}\nstdout:\n{out}\nstderr:\n{err}",
        )

        original = frozen.read_bytes()
        original_digest = digest_of(frozen)
        lf = original.replace(b"\r\n", b"\n")
        crlf = lf.replace(b"\n", b"\r\n")
        write_manifest(manifest, "sha256:" + sha256_bytes(lf))
        frozen.write_bytes(crlf)
        code, out, err = run_freeze(ws, "--manifest", str(manifest))
        check(
            "工作区 CRLF 与 LF 清单摘要归一化后一致，通过 (0)",
            code == 0 and "换行归一化后一致" in out and "结果: 通过" in out,
            f"exit={code}\nstdout:\n{out}\nstderr:\n{err}",
        )
        frozen.write_bytes(crlf + b"// tampered\n")
        code, out, err = run_freeze(ws, "--manifest", str(manifest))
        check(
            "CRLF 工作区篡改内容仍失败 (1)",
            code == 1 and "摘要不一致" in out,
            f"exit={code}\nstdout:\n{out}\nstderr:\n{err}",
        )
        frozen.write_bytes(original)
        write_manifest(manifest, original_digest)

        frozen.write_bytes(original + b"tampered\n")
        code, out, err = run_freeze(ws, "--manifest", str(manifest))
        check(
            "篡改冻结文件摘要失败 (1) 并列出路径",
            code == 1 and "摘要不一致" in out and "tests/frozen_test.txt" in out,
            f"exit={code}\nstdout:\n{out}\nstderr:\n{err}",
        )
        frozen.write_bytes(original)

        frozen.unlink()
        code, out, err = run_freeze(ws, "--manifest", str(manifest))
        check(
            "冻结文件缺失失败 (1) 并列出路径",
            code == 1 and "文件不存在" in out and "tests/frozen_test.txt" in out,
            f"exit={code}\nstdout:\n{out}\nstderr:\n{err}",
        )
        frozen.write_bytes(original)

        code, out, err = run_freeze(
            ws, "--manifest", str(manifest), "--results", str(FIXTURES / "results.skipped.json")
        )
        check(
            "results 跳过冻结用例失败 (1) 并列出 ID",
            code == 1 and "被跳过" in out and "freeze.beta" in out and "未验证执行范围" not in out,
            f"exit={code}\nstdout:\n{out}\nstderr:\n{err}",
        )

        code, out, err = run_freeze(
            ws, "--manifest", str(manifest), "--results", str(FIXTURES / "results.missing.json")
        )
        check(
            "results 缺失冻结用例失败 (1) 并列出 ID",
            code == 1 and "缺失执行" in out and "freeze.beta" in out,
            f"exit={code}\nstdout:\n{out}\nstderr:\n{err}",
        )

        code, out, err = run_freeze(ws, "--manifest", str(FIXTURES / "manifest.malformed.json"))
        check(
            "清单格式错误退 2",
            code == 2,
            f"exit={code}\nstdout:\n{out}\nstderr:\n{err}",
        )

        code, out, err = run_freeze(ws, "--manifest", str(tmp / "does-not-exist.json"))
        check(
            "清单不存在退 2",
            code == 2,
            f"exit={code}\nstdout:\n{out}\nstderr:\n{err}",
        )

        code, out, err = run_freeze(
            ws, "--manifest", str(manifest), "--results", str(FIXTURES / "results.malformed.json")
        )
        check(
            "结果文件格式错误退 2",
            code == 2,
            f"exit={code}\nstdout:\n{out}\nstderr:\n{err}",
        )

        code, out, err = run_freeze(ws)
        check(
            "缺少 --manifest 退 2",
            code == 2,
            f"exit={code}\nstdout:\n{out}\nstderr:\n{err}",
        )

        code, out, err = run_freeze(ws, "--manifest", str(manifest), "--base", "HEAD")
        check(
            "非 git 仓库使用 --base 退 2",
            code == 2,
            f"exit={code}\nstdout:\n{out}\nstderr:\n{err}",
        )

        # ---- isolated git repo: --base diff protection --------------------
        repo = tmp / "repo"
        repo.mkdir()
        git(repo, "init", "-q")
        git(repo, "config", "core.autocrlf", "false")
        (repo / "tests").mkdir()
        repo_frozen = repo / "tests/frozen_test.txt"
        shutil.copyfile(FIXTURES / "frozen/frozen_test.txt", repo_frozen)
        git(repo, "add", "tests/frozen_test.txt")
        git(repo, "commit", "-q", "-m", "base: frozen asset")
        git(repo, "tag", "base")

        manifest_repo = tmp / "freeze-repo.json"
        write_manifest(manifest_repo, digest_of(repo_frozen))

        # legal addition: a new (non-frozen) test is added, frozen file untouched
        (repo / "tests/NewUnitTest.txt").write_text("new test\n", encoding="utf-8")
        git(repo, "add", "tests/NewUnitTest.txt")
        git(repo, "commit", "-q", "-m", "test: add new unit test")
        code, out, err = run_freeze(
            repo, "--manifest", str(manifest_repo), "--base", "base",
            "--results", str(FIXTURES / "results.valid.json"),
        )
        check(
            "合法新增非冻结测试通过 (0, --base)",
            code == 0 and "结果: 通过" in out,
            f"exit={code}\nstdout:\n{out}\nstderr:\n{err}",
        )

        # diff touches a frozen path while the content matches the manifest
        # digest: the digest check passes, the diff check must still reject it.
        repo_frozen.write_bytes(b"frozen-asset-v2-after-edit\n")
        git(repo, "add", "tests/frozen_test.txt")
        git(repo, "commit", "-q", "-m", "test: touch frozen asset")
        manifest_touched = tmp / "freeze-touched.json"
        write_manifest(manifest_touched, digest_of(repo_frozen))
        code, out, err = run_freeze(
            repo, "--manifest", str(manifest_touched), "--base", "base"
        )
        check(
            "diff 触碰冻结路径失败 (1) 即使摘要一致",
            code == 1
            and "冻结路径被 diff 触碰" in out
            and "tests/frozen_test.txt" in out
            and "摘要不一致" not in out,
            f"exit={code}\nstdout:\n{out}\nstderr:\n{err}",
        )

        # frozen file with a non-ASCII path: git C-quotes such paths in the
        # default diff output, so the diff check must still detect the touch.
        zh_frozen = repo / "tests/冻结测试.txt"
        zh_frozen.write_text("frozen-asset-zh-v1\n", encoding="utf-8")
        git(repo, "add", "tests/冻结测试.txt")
        git(repo, "commit", "-q", "-m", "test: add non-ASCII frozen asset")
        git(repo, "tag", "zh-base")
        zh_frozen.write_text("frozen-asset-zh-v2\n", encoding="utf-8")
        git(repo, "add", "tests/冻结测试.txt")
        git(repo, "commit", "-q", "-m", "test: touch non-ASCII frozen asset")
        manifest_zh = tmp / "freeze-zh.json"
        write_manifest(manifest_zh, digest_of(zh_frozen), "tests/冻结测试.txt")
        code, out, err = run_freeze(
            repo, "--manifest", str(manifest_zh), "--base", "zh-base"
        )
        check(
            "非 ASCII 冻结路径被 diff 触碰失败 (1) 即使摘要一致",
            code == 1
            and "冻结路径被 diff 触碰" in out
            and "tests/冻结测试.txt" in out
            and "摘要不一致" not in out,
            f"exit={code}\nstdout:\n{out}\nstderr:\n{err}",
        )

        code, out, err = run_freeze(repo, "--manifest", str(manifest_repo), "--base", "no-such-ref")
        check(
            "--base 引用无效退 2",
            code == 2,
            f"exit={code}\nstdout:\n{out}\nstderr:\n{err}",
        )

    total = passed + len(failures)
    if failures:
        print(f"freeze self-test: {passed}/{total} 通过，失败 {len(failures)} 项")
        return 1
    print(f"freeze self-test: {passed}/{total} 通过")
    return 0


# --------------------------------------------------------------------------
# entry point


def main(argv: list[str]) -> int:
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")
    opts, errors = parse_args(argv)
    if opts["help"]:
        print(USAGE)
        return 0
    if opts["self_test"]:
        buffer = io.StringIO()
        with contextlib.redirect_stdout(buffer):
            code = self_test()
        text = buffer.getvalue()
        sys.stdout.write(text)
        sys.stdout.flush()
        if not write_report(opts["report"], text):
            return 2
        return code

    out = Output()
    if errors:
        out.add("错误: " + "；".join(errors))
        emit(out, opts["report"])
        return 2
    if not opts["manifest"]:
        out.add("错误: 缺少 --manifest <json>")
        out.add(USAGE)
        emit(out, opts["report"])
        return 2

    try:
        code = evaluate(opts, out)
    except UsageError as exc:
        out.add(f"错误: {exc}")
        emit(out, opts["report"])
        return 2

    if not emit(out, opts["report"]):
        return 2
    return code


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
