# 验收样例（合成数据，仅用于格式与判定自检）

本目录的文件全部是**合成样例**（`synthetic`），用于演示和自检验收记录格式、换包识别与指标复算。**不得**当作真实轮次的验证或验收证据，也不得据此自动批准或合并。

## 文件清单

| 文件 | 类型 | 用途 | 说明 |
|---|---|---|---|
| `candidate.example.json` | 候选标识（符合 [candidate.schema.json](../../../standards/schemas/candidate.schema.json)） | 与通过/退回/待验证记录对应的候选 | `build_id=example-build-1` |
| `candidate.changed.example.json` | 候选标识（换包样例） | 模拟同一 PR 的新构建；与旧记录核对时应被识别为换包 | 相对 `candidate.example.json` 变化：`head_sha`、`tested_sha`、`build_id`、`artifact_hash` |
| `record.passed.example.json` | 验收记录（[acceptance.schema.json](../../../standards/schemas/acceptance.schema.json)） | **通过**样例（`decision=passed`） | 与 `candidate.example.json` 的 7 项绑定字段逐项一致 |
| `record.returned.example.json` | 验收记录 | **退回**样例（`decision=returned`），带缺陷 `DEF-EXAMPLE-001` | 实测越界（示例） |
| `record.pending.example.json` | 验收记录 | **待验证**样例（`decision=pending`） | 缺有效证据，未测 |
| `record.reaccept.example.json` | 验收记录（复验） | 复验通过样例 | 绑定新候选 `candidate.changed.example.json`；在 `steps`/`defects` 引用前次退回记录 `REC-EXAMPLE-002` 与缺陷 `DEF-EXAMPLE-001` |
| `metrics.sample.json` | 指标样例数据（非 schema） | 用于 [quality.md](../quality.md) 的指标复算与质量评估示例 | 4 个交接样例、3 个介入事件样例 |

## 绑定字段与换包识别

候选与验收记录的绑定字段：`sprint`、`pr`、`head_sha`、`base_sha`、`tested_sha`、`build_id`、`artifact_hash`。按 `script/governance/check.tests.ps1` 中 `Assert-D1CandidateMatch` 的规则，只有 `decision=passed` 且上述字段全部相等才匹配。

2026-12-23 自检结果（合成样例）：

| 检查 | 预期 | 实际 |
|---|---|---|
| `candidate.example.json` 校验 candidate schema | 合法 | 通过 |
| `candidate.changed.example.json` 校验 candidate schema | 合法 | 通过 |
| 4 个记录校验 acceptance schema | 合法 | 全部通过 |
| `candidate.example.json` vs `record.passed.example.json` | 7 项一致 | 无差异 |
| `candidate.changed.example.json` vs `record.passed.example.json`（换包） | 识别不一致 | 不一致字段：`head_sha`、`tested_sha`、`build_id`、`artifact_hash`（不得沿用旧结论） |
| `candidate.changed.example.json` vs `record.reaccept.example.json` | 7 项一致 | 无差异 |
| `record.returned` / `record.pending` | 不得进入合并 | `decision` 分别为 `returned` / `pending`（仅格式样例） |

> 上述自检只验证格式、字段匹配与示例数值，不代表真实授权、独立身份或飞书原单核验；正式验收仍以指定人工验收人签署的飞书原单和受控记录为准。
