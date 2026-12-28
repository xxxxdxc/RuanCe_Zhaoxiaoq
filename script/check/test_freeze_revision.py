"""Synthetic QA revisions consumed by the formal Developer gate."""
import unittest

if __package__:
    from . import d1_regression_test as d1, freeze
else:
    import d1_regression_test as d1
    import freeze


class FreezeRevisionTests(unittest.TestCase):
    def setUp(self):
        # Reuse the isolated repository, run-record writer and CLI assertions.
        gate = self.gate = d1.GateTests()
        self.addCleanup(gate.doCleanups)
        gate.setUp()
        gate.write("tests/text", "original\n")
        original = gate.commit("QA original")
        gate.freeze_input(attrs="tests/text -text\n")
        self.revision = dict(original_test_sha=original,
                             original_manifest="sprints/S2/freeze-s2-001-demo.json",
                             reason="Correct fixture lookup",
                             defect_evidence="sprints/S2/runs/S2-002/run.md + logs/probe.out")
        gate.manifest["revision_of"] = self.revision
        self.entry = gate.manifest["files"][0]

    def test_formal_revisions_with_and_without_note(self):
        gate = self.gate
        output = gate.freeze(0, "结果: 通过")
        self.assertIn("r2 清单格式已核对", output)
        old_digest = d1.digest((gate.repo / "freeze.json").read_bytes())
        self.entry["note"] = "解释原冻结值，仍须核对摘要"
        gate.freeze(2, "不匹配: manifest_digest", record_override={"manifest_digest": old_digest})
        gate.freeze(0, "结果: 通过")
        gate.freeze(2, "正式检查需要", missing="--run-log")
        gate.git("switch", "--detach", gate.base)
        gate.write("unrelated", "other branch\n")
        gate.manifest["test_sha"] = gate.commit("side branch")
        gate.git("switch", "--detach", gate.head)
        gate.freeze(2, "不是受检 HEAD 的祖先")

    def test_revision_shape(self):
        def reject(manifest, field):
            path = self.gate.json("invalid.json", manifest)
            with self.assertRaisesRegex(freeze.UsageError, field):
                freeze.load_manifest(str(path))

        data = self.gate.manifest
        reject(dict(data, revision_of=None), "revision_of")
        for key in self.revision:
            partial = self.revision.copy()
            del partial[key]
            reject(dict(data, revision_of=partial), key)
        for key, value in (
            ("original_test_sha", "abc"), ("original_test_sha", "0" * 40),
            ("original_test_sha", data["test_sha"]), ("original_test_sha", 42),
            ("original_manifest", "../freeze.json"), ("original_manifest", "sprints/S2/other.json"),
            ("original_manifest", "sprints/S2/freeze-s2-001-demo-r2.json"),
            ("original_manifest", "sprints/S2/freeze-s1-001-demo.json"),
            ("reason", "  "), ("defect_evidence", []), ("defect_evidence", ""),
            ("override", True),
        ):
            with self.subTest(key=key, value=value):
                reject(dict(data, revision_of={**self.revision, key: value}), key)
        reject(dict(data, note="wrong level"), "未知字段.*note")
        reject(dict(data, files=[dict(self.entry, skip=True)]), "未知字段.*skip")
        for note in (None, True, [], " \t"):
            reject(dict(data, files=[dict(self.entry, note=note)]), "note")
        del data["revision_of"]
        reject(dict(data, files=[dict(self.entry, note="r1")]), "note")

    def test_note_cannot_exempt_frozen_content_or_execution(self):
        gate = self.gate
        self.entry["note"] = "approved"
        self.entry["path"] = "tests/../tests/text"
        gate.freeze(2, "规范的仓库相对路径")
        self.entry["path"] = "tests/text"
        self.entry["digest"] = d1.digest(b"other")
        gate.freeze(1, "与冻结 Git blob 不一致")
        self.entry["digest"] = d1.digest(b"test\n")
        gate.results["executed"] = []
        gate.freeze(1, "缺失执行")
        gate.results["skipped"] = ["test"]
        gate.freeze(1, "被跳过")
        gate.results = {"executed": ["test"], "skipped": []}
        gate.write("tests/text", "changed\n")
        gate.head = gate.commit("touch frozen file")
        gate.freeze(1, "冻结路径被 diff 触碰")


if __name__ == "__main__":
    unittest.main()
