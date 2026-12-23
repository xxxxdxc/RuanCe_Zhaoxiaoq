# 候选验证报告

维护角色　QA

轮次、任务及输入版本　待填写

## 五项候选标识、PR 与轮次

待填写，附对应依据或记录不适用原因。（`head_sha`、`base_sha`、`tested_sha`、`build_id`、`artifact_hash` 与 `sprint`、`pr`、轮次，与 `standards/schemas/candidate.schema.json` 对齐。）

## 环境、命令、原始日志索引

待填写，附对应依据或记录不适用原因。（逐层记录 `run_command` 与退出码；引用 `freeze.sh --manifest … --base … --results …` 的输出；原始日志留受控环境，公开库只放脱敏摘要与 GitHub commit/pull/actions 链接。）

## 执行、通过、失败、跳过、未测与阻塞项

待填写，附对应依据或记录不适用原因。（写入 `test_ids ⊆ executed`、`test_ids ∩ skipped = ∅` 结论；`skipped`、环境故障、未测单列且不计通过；失败区分有效 RED、新缺陷与原有失败；出现「未验证执行范围」不得写覆盖通过。）

## 缺陷编号、复验、独立结论与依据

待填写，附对应依据或记录不适用原因。（引用 RED/缺陷编号与 Developer 复验回执；独立结论只基于独立判据，注明未测与限制条件，不把模拟用例当作计算正确性证据。）
