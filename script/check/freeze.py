#!/usr/bin/env python3
"""Checks that QA-frozen test assets are protected.

Checks frozen Git blobs, worktree bytes, changed paths and execution evidence.
Use --example for historical QA samples and unversioned ID sets.
Exit codes: 0 verified pass or explicit example pass, 1 violation, 2 invalid or incomplete evidence.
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

USAGE = """用法: script/check/freeze.sh --manifest <json> --base <ref> --results <json> --run-record <json> --run-log <file> [--report <file>]
       script/check/freeze.sh --example --manifest <json> [--base <ref>] [--results <json>] [--report <file>]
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
ORIGINAL_MANIFEST = re.compile(r"sprints/S([1-4])/freeze-s\1-[0-9]{3}(?:-(?!r[0-9]+\.json)[a-z0-9]+)*\.json")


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
        "example": False,
        "run_record": None,
        "run_log": None,
        "help": False,
    }
    errors: list[str] = []
    index = 0
    while index < len(argv):
        arg = argv[index]
        if arg == "--self-test":
            opts["self_test"] = True
            index += 1
        elif arg == "--example":
            opts["example"] = True
            index += 1
        elif arg in ("-h", "--help"):
            opts["help"] = True
            index += 1
        elif arg in ("--manifest", "--base", "--results", "--run-record", "--run-log", "--report") or any(
            arg.startswith(name + "=") for name in ("--manifest", "--base", "--results", "--run-record", "--run-log", "--report")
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
            key = name[2:].replace("-", "_")
            if opts[key] is not None:
                errors.append(f"{name} 重复指定")
                continue
            opts[key] = value
        else:
            errors.append(f"未知参数: {arg}")
            index += 1
    return opts, errors


def read_json(path_text: str, label: str) -> tuple[bytes, dict]:
    try:
        raw = pathlib.Path(path_text).read_bytes()
        data = json.loads(raw.decode("utf-8"))
    except (OSError, ValueError) as exc:
        raise UsageError(f"无法读取{label} {path_text}: {exc}") from exc
    if not isinstance(data, dict):
        raise UsageError(f"{label}顶层必须是 JSON 对象")
    return raw, data


def validate_revision(revision, test_sha: str) -> None:
    fields = {"original_test_sha", "original_manifest", "reason", "defect_evidence"}
    if not isinstance(revision, dict):
        raise UsageError("请由 QA 提供 revision_of 对象")
    if set(revision) != fields:
        raise UsageError("请由 QA 补齐或移除 revision_of 差异字段: " + ", ".join(sorted(fields ^ set(revision))))
    original = revision["original_test_sha"]
    if (not isinstance(original, str) or not SHA_PATTERN.fullmatch(original)
            or original in ("0" * 40, test_sha)):
        raise UsageError("revision_of.original_test_sha 请填写与本版不同的原测试提交 40 位小写十六进制 SHA")
    path = revision["original_manifest"]
    if not isinstance(path, str) or not ORIGINAL_MANIFEST.fullmatch(path):
        raise UsageError("revision_of.original_manifest 请填写原版清单路径，如 sprints/S2/freeze-s2-001-demo.json")
    for key in ("reason", "defect_evidence"):
        if not isinstance(revision[key], str) or not revision[key].strip():
            raise UsageError(f"revision_of.{key} 请填写非空文本")


def load_manifest(path_text: str) -> tuple[bytes, dict]:
    raw, data = read_json(path_text, "清单")
    missing = [key for key in REQUIRED_FIELDS if key not in data]
    if missing:
        raise UsageError("清单缺少字段: " + ", ".join(missing))
    unknown = sorted(set(data) - set(REQUIRED_FIELDS) - {"revision_of"})
    if unknown:
        raise UsageError("清单含未知字段: " + ", ".join(unknown))

    test_sha = data["test_sha"]
    if not isinstance(test_sha, str) or not SHA_PATTERN.fullmatch(test_sha):
        raise UsageError("清单字段 test_sha 必须是 40 位小写十六进制 commit SHA")
    revised = "revision_of" in data
    if revised:
        validate_revision(data["revision_of"], test_sha)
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
        extra = sorted(set(entry) - {"path", "digest", "note"})
        if extra:
            raise UsageError(f"清单 files[{index}] 含未知字段: " + ", ".join(extra))
        if "note" in entry:
            note = entry["note"]
            if not revised or not isinstance(note, str) or not note.strip():
                raise UsageError(f"请核对 files[{index}].note，仅修订版可附非空文本备注")
        file_path = entry.get("path")
        digest = entry.get("digest")
        if not isinstance(file_path, str) or not file_path.strip():
            raise UsageError(f"清单 files[{index}].path 必须是非空字符串")
        if not isinstance(digest, str) or not DIGEST_PATTERN.fullmatch(digest):
            raise UsageError(
                f"清单 files[{index}].digest 必须匹配 sha256:<64 位小写十六进制>"
            )
        normalised = canonical_path(file_path)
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

    return raw, data


def load_results(path_text: str, example: bool) -> tuple[bytes, dict[str, set[str]]]:
    raw, data = read_json(path_text, "结果文件")
    values = {}
    for key in ("executed", "skipped"):
        items = data.get(key)
        if not isinstance(items, list) or not all(isinstance(item, str) and item.strip() for item in items):
            raise UsageError(f"结果文件字段 {key} 必须是非空字符串的数组")
        if not example and len(set(items)) != len(items):
            raise UsageError(f"结果文件字段 {key} 含重复项")
        values[key] = set(items)
    if not example and set(data) != set(values):
        raise UsageError("正式结果只接受 executed/skipped，版本身份须由运行记录提供")
    return raw, values


def canonical_path(value: str) -> str:
    parts = value.split("/")
    if (any(part in ("", ".", "..") or part.casefold() == ".git" or part.rstrip(" .") != part for part in parts)
            or any(char in value for char in '\\:<>"|?*')
            or any(ord(char) < 32 for char in value)):
        raise UsageError(f"冻结路径须为规范的仓库相对路径: {value!r}")
    return value


def digest(raw: bytes) -> str:
    return "sha256:" + hashlib.sha256(raw).hexdigest()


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


def git_bytes(*args: str) -> bytes:
    try:
        proc = subprocess.run(["git", *args], capture_output=True)
    except OSError as exc:
        raise UsageError(f"无法执行 git: {exc}") from exc
    if proc.returncode:
        raise UsageError(proc.stderr.decode("utf-8", "replace").strip() or f"git {args[0]} 失败")
    return proc.stdout


def resolve_commit(ref: str) -> str:
    return git_bytes("rev-parse", "--verify", "--end-of-options", f"{ref}^{{commit}}").decode("ascii").strip()


def diff_since_base(base: str, head: str) -> tuple[str, set[str]]:
    base_sha = git_bytes("merge-base", resolve_commit(base), head).decode("ascii").strip()
    changed = git_bytes("diff", "--name-only", "--no-renames", "-z", base_sha, head)
    return base_sha, set(changed.decode("utf-8", "strict").rstrip("\0").split("\0")) - {""}


def frozen_blob(commit: str, rel: str) -> bytes:
    entry = git_bytes("--literal-pathspecs", "ls-tree", "-z", commit, "--", rel)
    if not entry.startswith((b"100644 blob ", b"100755 blob ")):
        raise UsageError(f"冻结提交缺少普通文件: {rel}")
    return git_bytes("cat-file", "blob", f"{commit}:{rel}")


def checkout_equivalent(head: str, rel: str, blob: bytes, actual: bytes) -> bool:
    # Consult Git's built-in checkout conversion only. Never invoke a configured external filter.
    if b"\x00" in blob or b"\x00" in actual or actual.replace(b"\r\n", b"\n") != blob:
        return False
    attr_source = f"--attr-source={head}"
    attrs = git_bytes(attr_source, "check-attr", "-z", "filter", "ident", "working-tree-encoding", "--", rel)
    fields = attrs.split(b"\0")
    if any(value not in (b"unspecified", b"unset") for value in fields[2::3]):
        return False
    return actual == git_bytes(attr_source, "cat-file", "--filters", f"--path={rel}", f"{head}:{rel}")


def verify_run(opts: dict, manifest: dict, manifest_raw: bytes, results_raw: bytes,
               head: str, base: str) -> str:
    _, record = read_json(opts["run_record"], "运行记录")
    log = pathlib.Path(opts["run_log"]).read_bytes()
    expected = {
        "tested_sha": head,
        "base_sha": base,
        "test_sha": manifest["test_sha"],
        "reference_version": manifest["reference_version"],
        "manifest_digest": digest(manifest_raw),
        "results_digest": digest(results_raw),
        "log_digest": digest(log),
    }
    run_id = record.get("run_id")
    if not log.strip() or not isinstance(run_id, str) or not re.fullmatch(r"[A-Za-z0-9._/-]+", run_id):
        raise UsageError("运行记录缺少有效 run_id 或运行日志为空")
    for name, value in expected.items():
        if record.get(name) != value:
            raise UsageError(f"运行记录与本次检查不匹配: {name}")
    return run_id


def evaluate(opts: dict, out: "Output") -> int:
    manifest_raw, manifest = load_manifest(opts["manifest"])
    if "revision_of" in manifest:
        out.add("r2 清单格式已核对，原版来源与缺陷依据须另行复核，备注不豁免冻结检查")
    example = opts["example"]
    required = ("base", "results", "run_record", "run_log")
    if not example and any(not opts[key] for key in required):
        raise UsageError("正式检查需要 --base、--results、--run-record、--run-log；旧 QA 样例请用 --example")
    if example and (opts["run_record"] or opts["run_log"]):
        raise UsageError("--example 不接受正式运行记录或日志")
    results_raw, results = load_results(opts["results"], example) if opts["results"] else (b"", None)
    head, base_sha, run_id = None, None, None
    changed = set()
    if opts["base"]:
        if git_bytes("rev-parse", "--show-prefix").strip():
            raise UsageError("请在仓库根目录运行")
        head = resolve_commit("HEAD")
        base_sha, changed = diff_since_base(opts["base"], head)
    test_sha = manifest["test_sha"]
    if not example:
        try:
            test_sha = resolve_commit(test_sha)
        except UsageError as exc:
            raise UsageError(f"冻结测试提交无效: {test_sha} ({exc})") from exc
        if run_git(["merge-base", "--is-ancestor", test_sha, head]).returncode:
            raise UsageError("冻结测试提交不是受检 HEAD 的祖先")
        run_id = verify_run(opts, manifest, manifest_raw, results_raw, head, base_sha)
        _, changed_since_freeze = diff_since_base(test_sha, head)
        changed.update(changed_since_freeze)

    out.add("冻结资产保护检查")
    out.add(f"清单: {opts['manifest']}")
    out.add(f"受检提交: {head or '未校验'}；有效基线: {base_sha or '未校验'}")
    out.add(f"冻结提交: {test_sha}；参考版本: {manifest['reference_version']}")
    out.add(f"运行标识: {run_id or '未校验'}")
    if example:
        out.add("样例模式，仅集合自检和文件检查，未验证运行、冻结提交及证据版本")
    violations = 0
    test_ids = manifest["test_ids"]
    out.add("[1] 冻结文件 sha256 摘要")
    for entry in manifest["files"]:
        rel, expected = entry["path"], entry["digest"]
        target = pathlib.Path(rel)
        if not example:
            blob = frozen_blob(test_sha, rel)
            if digest(blob) != expected:
                violations += 1
                out.add(f"  FAIL {rel} 清单摘要与冻结 Git blob 不一致")
                continue
        if not target.is_file() or target.resolve() != pathlib.Path.cwd().resolve() / target:
            violations += 1
            out.add(f"  FAIL {rel} 文件不存在或不是规范工作区文件")
            continue
        actual = target.read_bytes()
        if digest(actual) == expected:
            out.add(f"  OK   {rel} {expected}")
        elif example and head and rel not in changed and b"\r\n" in actual:
            blob = actual.replace(b"\r\n", b"\n")
            if digest(blob) == expected and checkout_equivalent(head, rel, blob, actual):
                out.add(f"  OK   {rel} {expected}（Git 文本检出换行转换）")
            else:
                violations += 1
                out.add(f"  FAIL {rel} 摘要不一致: 期望 {expected} 实际 {digest(actual)}")
        elif not example and rel not in changed and checkout_equivalent(head, rel, blob, actual):
            out.add(f"  OK   {rel} {expected}（Git 文本检出换行转换）")
        else:
            violations += 1
            out.add(f"  FAIL {rel} 摘要不一致: 期望 {expected} 实际 {digest(actual)}")
    out.add("[2] 冻结路径不得被 diff 触碰")
    touched = sorted(changed.intersection(entry["path"] for entry in manifest["files"]))
    for path in touched:
        violations += 1
        out.add(f"  FAIL 冻结路径被 diff 触碰: {path}")
    if base_sha and not touched:
        out.add("  OK   未触碰冻结路径")
    elif not base_sha:
        out.add("  未校验 diff 路径（未提供 --base）")

    out.add("[3] 冻结用例执行范围")
    if results is not None:
        executed, skipped = results["executed"], results["skipped"]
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
    if example:
        out.add("结果: 样例检查通过（正式冻结及运行证据未验证）（退出码 0）")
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
        [sys.executable, str(SCRIPT), "--example", *args],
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
            code == 0 and "结果: 样例检查通过" in out and "未验证执行范围" not in out,
            f"exit={code}\nstdout:\n{out}\nstderr:\n{err}",
        )

        code, out, err = run_freeze(ws, "--manifest", str(manifest))
        check(
            "无 --results 时打印「未验证执行范围」且退 0",
            code == 0
            and "未验证执行范围" in out
            and "结果: 样例检查通过（" in out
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
            code == 0 and "结果: 样例检查通过" in out,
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
    if opts["help"] and not errors:
        print(USAGE)
        return 0
    if opts["self_test"] and not errors:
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
    except (UsageError, OSError, UnicodeError) as exc:
        out.add(f"错误: {exc}")
        emit(out, opts["report"])
        return 2

    if not emit(out, opts["report"]):
        return 2
    return code


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
