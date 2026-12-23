# 知识入口与准备自检

[角色知识页与填写模板](knowledge/README.md)

## 基线、差距与候选提案

- 版本以[基线清单](../../doc/baselines.md)为准。首轮指定起点为 `d7691757bda68d0fe93fe6f47223e1297e90e830`。从 Scrum Master 的基线复跑卡读取实际检出 SHA、场景、观察结果和证据索引，核对角色、工作台、真实鉴权、标准算例和 Bus 5 展示。后续轮次读取上一轮同一候选的验收、合并及主线验证记录。
- 提案对照 [Product Backlog](../../product-backlog.yaml) 中的人类目标，将用户问题、观察差距、可观察结果及验收草案写入 Scrum Master 分派的 Hermes 任务卡。附基线 SHA、证据索引、依赖、风险及待确认项。没有可核对复跑时，在原卡记录阻塞。
- Architect 维护人审核后按 [Backlog schema](../../standards/schemas/backlog.schema.json)登记 `id`、`revision`、`parent_goal`、`parent_goal_revision`、`outcome` 和 `acceptance_draft`，并关联提案证据。每个 PBI 只保留一条当前记录，修订递增，父目标编号和修订须与当前人类目标匹配。YAML 沿用兼容 JSON 子集。

| 待办 | 触发条件与下一步 |
|---|---|
| 首轮候选 | 待 Scrum Master 提供基线复跑证据及任务卡入口。Architect Agent 据实际差距提出候选，由维护人审核登记。当前 `candidates` 为空。 |
| 正式需求与设计 | 待 Scrum Master 在轮次计划记录选定的 PBI 修订。Architect 再填写轮次产物、建立 SRS 到可测 AC 的追踪，按设计交接卡交 QA。 |
| Hermes 与架构检查 | 待 DevOps 装载 Profile 后核对角色、技能、模型、工具权限和指定工作目录。向 Developer 提供[架构路径和正反例](knowledge/architecture-boundaries.md)，待源码检查接入后复核实际结果。 |

## 设计与交接入口

- 轮次产物使用 [SRS](../../templates/sprint/srs.md)、[SAD](../../templates/sprint/sad.md)、[API 契约](../../templates/sprint/api-contract.md)和适用 [ADR](../../templates/sprint/adr.md)。SRS 定义 AC，设计、契约和测试追踪引用同一 AC 编号及适用版本。关键决策先查 [ADR 索引](../../docs/adr/README.md)。
- 使用 [design 交接卡](../../templates/handoff/README.md)附已选定的输入版本、SRS、AC、SAD、接口及适用 ADR，记录 QA 的接收或退回。评审记录绑定 head、base 和实际检查版本。

## 准备自检

| 场景 | 命令、结果与证据 |
|---|---|
| 离线结构检查及候选正反例 | PowerShell 7.7.0 执行 `pwsh -NoProfile -File script/governance/check.ps1 -SelfTest`，退出码 0。空 Backlog 和有效内存候选通过；重复编号、父目标缺失或版本陈旧、验收草案为空或仅含空白均按预期拒绝。证据入口为[测试定义与预期输出](../../tests/governance/check.tests.ps1)。 |
| 候选选定后从 SRS 追踪到可测 AC 并交 QA | 用内存样例核对 PBI 修订、AC 编号，以及 SRS、SAD 和接口的预期一致性，再调用 `Assert-D1Handoff` 校验 design 交接，通过。[走查场景](knowledge/requirements-traceability.md)可供复核。正式交接和 QA 回执待选定 PBI 后记录。 |
| 改动空白检查 | `git diff --check` 通过。 |
