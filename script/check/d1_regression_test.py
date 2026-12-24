#!/usr/bin/env python3
"""Independent regression scenarios using synthetic repositories and run evidence."""
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
JAVA = "deliverable/core/src/app/src/main/java/com/sconnect/server/"
ENV = dict(os.environ, GIT_CONFIG_NOSYSTEM="1", GIT_CONFIG_GLOBAL=os.devnull,
           PYTHONIOENCODING="utf-8", GIT_AUTHOR_NAME="fixture", GIT_COMMITTER_NAME="fixture",
           GIT_AUTHOR_EMAIL="fixture@example.invalid", GIT_COMMITTER_EMAIL="fixture@example.invalid")


def digest(data):
    return "sha256:" + hashlib.sha256(data).hexdigest()


class GateTests(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory(prefix="d1-check-regression-")
        self.addCleanup(temp.cleanup)
        self.repo = Path(temp.name)
        self.git("init", "-q")
        self.git("config", "core.autocrlf", "false")

    def git(self, *args):
        return subprocess.check_output(["git", *args], cwd=self.repo, env=ENV, text=True).strip()

    def write(self, path, data):
        dest = self.repo / path
        dest.parent.mkdir(parents=True, exist_ok=True)
        dest.write_bytes(data.encode("utf-8") if isinstance(data, str) else data)
        return dest

    def json(self, path, value):
        return self.write(path, json.dumps(value).encode("utf-8"))

    def commit(self, message):
        self.git("add", "-A")
        self.git("commit", "-qm", message)
        return self.git("rev-parse", "HEAD")

    def run_gate(self, gate, code, *args, needle=None, installed=False, report=False):
        root = self.repo if installed else ROOT
        command = [sys.executable, str(root / f"script/check/{gate}.py"), *args]
        if report:
            dest = self.repo / "report.txt"
            command += ["--report", str(dest)]
        proc = subprocess.run(command, cwd=self.repo, env=ENV, capture_output=True,
                              encoding="utf-8", check=False)
        self.assertEqual(code, proc.returncode, proc.stdout + proc.stderr)
        if needle:
            self.assertIn(needle, proc.stdout)
        if report:
            self.assertEqual(proc.stdout, dest.read_text(encoding="utf-8"))
        return proc.stdout

    def install_architecture(self):
        for rel in ("script/check/architecture.py", "standards/architecture.yaml"):
            self.write(rel, (ROOT / rel).read_bytes())

    def test_arch03_only_new_edges_package_move_and_dirty_gate(self):
        self.install_architecture()
        self.write(JAVA + "a/A.java",
                   "package com.sconnect.server.a;\nimport com.sconnect.server.b.B;\nclass A {}\n")
        self.write(JAVA + "b/B.java",
                   "package com.sconnect.server.b;\nimport com.sconnect.server.a.A;\nclass B {}\n")
        self.write(JAVA + "b/Extra.java", "package com.sconnect.server.b;\nclass Extra {}\n")
        self.write(JAVA + "c/C.java", "package com.sconnect.server.c;\nclass C {}\n"
                   )
        self.write(JAVA + "d/D.java",
                   "package com.sconnect.server.d;\nimport com.sconnect.server.c.C;\nclass D {}\n")
        self.write(JAVA + "a/Adapter.java",
                   "package com.sconnect.server.a;\nimport com.sconnect.server.d.D;\nclass Adapter {}\n")
        base = self.commit("baseline with an existing cycle")
        a = JAVA + "a/A.java"
        original = (self.repo / a).read_bytes()
        self.write(a, original.replace(b"class A", b"import com.sconnect.server.b.Extra;\nclass A"))
        clean = self.commit("same edge, extra import")
        result = self.run_gate("architecture", 0, "--base", base, installed=True, report=True)
        self.assertIn(base, result)
        self.assertIn(clean, result)
        self.write(JAVA + "a/Adapter.java", "package com.sconnect.server.c;\n"
                   "import com.sconnect.server.d.D;\nclass Adapter {}\n")
        self.commit("package move adds edge without changing its import")
        self.run_gate("architecture", 1, "--base", base, installed=True, needle="c → d → c")
        self.git("switch", "--detach", clean)
        self.write(a, original)
        self.run_gate("architecture", 2, "--base", base, installed=True, needle="工作区干净", report=True)

    def test_arch01_qualified_reference_and_arch02_processes(self):
        self.install_architecture()
        sim = JAVA + "service/simulation/Bridge.java"
        self.write(sim, "package com.sconnect.server.service.simulation;\n"
                   "class Bridge { String note = \"com.sconnect.server.controller.Ignore\"; }\n")
        launcher = JAVA + "a/Launcher.java"
        self.write(launcher, "package com.sconnect.server.a;\n"
                   "class Launcher { void run() { new ProcessBuilder(\"git\", \"status\"); } }\n")
        base = self.commit("ordinary command and reference in string")
        self.run_gate("architecture", 0, "--base", base, installed=True)
        self.write(sim, "package com.sconnect.server.service.simulation;\n"
                   "class Bridge { com.sconnect.server.controller.Controller reference; }\n")
        self.write(launcher, "package com.sconnect.server.a;\n"
                   "class Launcher { void run() { new ProcessBuilder(\n"
                   "    \"python3\", \"script/simulation/simulate_worker.py\"); } }\n")
        self.commit("forbidden references")
        output = self.run_gate("architecture", 1, "--base", base, installed=True)
        for needle in ("service.simulation → controller", "Launcher.java:2", "simulate_worker.py"):
            self.assertIn(needle, output)

    def freeze_input(self, raw=b"test\n", attrs="tests/text text eol=crlf\n", path="tests/text"):
        self.write(".gitattributes", attrs)
        self.write(path, raw)
        self.base = self.commit("freeze")
        self.manifest = dict(test_sha=self.base, reference_version="fixture-1",
                             files=[dict(path=path, digest=digest(raw))], test_ids=["test"],
                             discovery_command="fixture discovery", run_command="fixture run")
        self.write("implementation", "change\n")
        self.head = self.commit("implementation")
        self.results = {"executed": ["test"], "skipped": []}

    def freeze(self, code, needle, *, record_override=None, missing=None):
        manifest = self.json("freeze.json", self.manifest)
        results = self.json("results.json", self.results)
        log = self.write("run.log", "executed: test\n")
        record = dict(run_id="fixture/run-1", tested_sha=self.head, base_sha=self.base,
                      test_sha=self.manifest["test_sha"], reference_version=self.manifest["reference_version"],
                      manifest_digest=digest(manifest.read_bytes()), results_digest=digest(results.read_bytes()),
                      log_digest=digest(log.read_bytes()))
        record.update(record_override or {})
        self.json("run.json", record)
        inputs = {"--manifest": "freeze.json", "--base": self.base, "--results": "results.json",
                  "--run-record": "run.json", "--run-log": "run.log"}
        if missing:
            del inputs[missing]
        args = [value for entry in inputs.items() for value in entry]
        return self.run_gate("freeze", code, *args, needle=needle, report=True)

    def test_freeze_run_binding_and_required_arguments(self):
        self.freeze_input()
        self.freeze(0, "结果: 通过")
        for option in ("--base", "--results", "--run-record", "--run-log"):
            self.freeze(2, "正式检查需要", missing=option)
        for field in ("tested_sha", "base_sha", "reference_version", "results_digest",
                      "manifest_digest", "log_digest", "test_sha"):
            with self.subTest(field=field):
                self.freeze(2, f"不匹配: {field}", record_override={field: "stale"})
        self.results = {"executed": [], "skipped": ["test"]}
        self.freeze(1, "被跳过")
        self.run_gate("freeze", 1, "--example", "--manifest", "freeze.json",
                      "--results", "results.json", needle="样例模式")
        self.results = {"executed": ["test"], "skipped": []}
        self.freeze(0, "结果: 通过")
        sample = self.run_gate("freeze", 0, "--example", "--manifest", "freeze.json",
                               "--results", "results.json", needle="仅集合自检")
        self.assertNotIn("结果: 通过", sample)

    def test_frozen_blob_ancestor_path_and_checkout_conversion(self):
        self.freeze_input()
        self.write("tests/text", b"test\r\n")
        self.freeze(0, "Git 文本检出换行转换")
        self.write("tests/text", b"changed\r\n")
        self.manifest["files"][0]["digest"] = digest(b"changed\r\n")
        self.freeze(1, "与冻结 Git blob 不一致")
        self.manifest["files"][0]["digest"] = digest(b"test\n")
        self.manifest["files"][0]["path"] = "tests/../tests/text"
        self.freeze(2, "规范的仓库相对路径")
        self.manifest["files"][0]["path"] = "tests/text"
        self.manifest["test_sha"] = "0" * 40
        self.freeze(2, "冻结测试提交无效")
        self.manifest["test_sha"] = self.base
        self.git("switch", "--detach", self.base)
        self.write("side-only", "change\n")
        unrelated = self.commit("side")
        self.git("switch", "--detach", self.head)
        self.manifest["test_sha"] = unrelated
        self.freeze(2, "不是受检 HEAD 的祖先")

    def test_binary_text_disabled_and_protected_rename(self):
        self.freeze_input(b"\x00test\n", "tests/binary -text\n", "tests/binary")
        self.write("tests/binary", b"\x00test\r\n")
        self.freeze(1, "摘要不一致")
        self.write("tests/binary", b"\x00test\n")
        self.freeze(0, "结果: 通过")
        self.git("mv", "tests/binary", "otherwise-allowed")
        self.head = self.commit("rename")
        self.freeze(1, "冻结路径被 diff 触碰")
        self.run_gate("scope", 1, "--base", self.base, "--allow", "**", needle="受保护路径: tests/binary")
        self.run_gate("scope", 2, "--base", self.base, "--allow", "[z-a]", needle="无效", report=True)


if __name__ == "__main__":
    unittest.main()
