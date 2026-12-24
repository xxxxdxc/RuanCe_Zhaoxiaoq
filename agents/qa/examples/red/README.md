# RED 与环境故障样例

> 样例，不是正式 Sprint 交接记录；正式 RED 用 `templates/handoff/red.template.json` 与 `standards/schemas/red.schema.json` 提交。

| 文件 | 用途 |
|---|---|
| [valid-red.sample.json](valid-red.sample.json) | 有效 RED 样例（S1-03 数据层：基线 `d769175`、测试提交 `b9773b1`，12 项 9 fail / 3 pass，断言原文「成功结果必须包含 buses 数组」）；`test_case` 使用冻结清单中的精确 TAP 标题，`recheck` 字段为示意值，真实回执以交接记录为准 |
| [env-failure-not-red.sample.md](env-failure-not-red.sample.md) | 环境故障（`t.skip` / `run.sh sim` `skipped:` / OBS-01）不写 RED 的判定表，以及 `results.s1-03.api-skipped.json` 被 freeze 判 10 项违规的实测 |

S1-03 另外两层有效 RED 的要点（原始日志在受控环境）：Java `SimulationServiceContractTest` 10 项 7 fail / 3 pass（`expected: <false> but was: <true>`）；E2E 38 个结果点 0 pass / 38 fail（`九节点结果表缺失：页面未出现 [data-testid="nine-node-table"]`）。

口径详见 [freeze-red-contract.md](../../knowledge/freeze-red-contract.md)。
