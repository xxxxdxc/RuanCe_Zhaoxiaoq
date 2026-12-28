---
name: red-verification
description: 在健康基线上证明目标行为缺失
---

# 在健康基线上证明目标行为缺失

输入为SRS、AC、基线与独立参考数据。先读取任务关联的版本与证据，核对授予本角色的 Git、看板和校验工具权限。

1. 按 AC 建测试，核对独立参考和基线健康，运行新用例。
2. 冻结用例、数据和发现规则，将命令、断言及日志附入 15 字段测试卡。
3. 按 templates/sprint 对应模板归档本次产物与原始记录的受控索引，向下游发送版本及复核方法。

## 不可变测试提交

已批准并部署[Development 服务](../../../developer/publisher/README.md)时，完成下文交接准备后，通过受管工具执行已安装的 `agent.py pack <新文件> <evidence_sha> [原版证据SHA]`，交独立采集端复核。取得本次精确冻结授权后执行 `agent.py submit <冻结单号>`。只有 `frozen` 回执的 `output` 可用于 red 交付，保留完整 `source` 供 Developer 和 Reader 核对。拒绝或失联时停在原卡，用 `agent.py status <冻结单号>` 核对，禁止改写分支、反复推送或改用个人账号。

## 交给 Developer

1. 从批准基线提交测试与数据，清单覆盖全部测试增量。把原始 `test_sha` 交 Developer 在独立工作树复跑。QA 与开发分别从受控运行结果导出脱敏 JUnit XML，`testsuite/properties` 写入各自的 `run_id` 和相同的 `baseline_sha`、`test_sha`、`reproduce`。目标 `testcase` 的 `name` 或 `classname#name` 等于冻结 ID，`failure` 保留断言类型和原始 `message`。TAP、pytest 按[用例 ID 约定](../../knowledge/freeze-red-contract.md)映射，不能把环境错误转写为断言。
2. [15 字段卡](../../../../templates/handoff/README.md)的 `test_case` 填该 ID，`observed` 填原文或用「」引出原文，`reproduce` 填单项复现命令。清单的 `run_command` 保留全量复验命令。收到 Developer 本人复核回执后，QA 在测试提交上追加一个独立证据提交，恰含同轮 `sprints/S2/freeze-s2-003-contract.json`、`sprints/S2/runs/S2-003/red.json` 和 `sprints/S2/runs/S2-003/red.xml`（按实际轮次和任务替换）。原始日志和开发复跑文件留在受控环境。
3. 将 `test/…` 分支、基线、测试提交和分支头 `evidence_sha` 的完整 SHA 交给[开发入口](../../../developer/skills/tdd-development/SKILL.md)。正式运行记录用清单 Git blob 原始字节计算摘要。修订保留原分支，另开同名加 `-r2` 的分支，从测试提交或批准基线重建测试，勿带入旧证据提交。按[修订约定](../../knowledge/freeze-red-contract.md)填写 `revision_of`，原版路径指向原分支证据提交，修订清单名在 `.json` 前加同一后缀。未启用修订格式检查或无法取回原版时暂停交接。

**停止条件**　环境问题转 DevOps，已通过的行为回查需求。保留失败原件，禁止将示例填成执行结果。
