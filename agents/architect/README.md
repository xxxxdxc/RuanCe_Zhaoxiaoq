# 知识入口与准备自检

[角色知识页与填写模板](knowledge/README.md)

## 基线、差距与候选提案

| 版本 | 完整 SHA | 用途 |
|---|---|---|
| 4.4.1 原版 | `27332bc391498df2d541cd9a2d7101401ee19ef0` | 功能和回归参照。 |
| 业务基线 | `d7691757bda68d0fe93fe6f47223e1297e90e830` | 核对真实鉴权、既有仿真入口、计算链路及 Bus 5 展示。 |
| 初始 D1 骨架 | `2c9cf9ddca47a76f2509ef2487b60ee3a0e7e432` | 追溯 Agent 角色、模板与离线检查的初始版本。 |
| 本次准备分支起点 | `17d4ec9349525c6afbe432a483a5b118e4ac60ce` | 建分支时的 `setup/d1-foundation` 骨架。主机装载版本以公共准备 PR 合入后的集成 SHA 为准。 |

参见[共享基线清单](../../doc/baselines.md)。旧 PR #6 的实现、测试和原始运行材料保持隔离。[仿真接口知识](knowledge/simulation-contract.md)记录了源码核对与既有 60 Hz 算例日志。D1 Agent 搭建阶段使用[固定离线样例](knowledge/requirements-traceability.md)演练空候选请求、候选校验和设计交接。平台端到端实测留到具备环境的阶段。

- [Product Backlog](../../product-backlog.yaml) 的 `GOAL-001 r2` 草案明确保留既有入口、真实鉴权和计算链路、提升结果的可信度、可理解性和可用性。人类团队确认前，审批人与证据留待登记。
- Architect Agent 将用户问题、基线 SHA、差距证据、预期结果、价值、依赖、风险和验收草案写入 Scrum Master 分派的 Hermes 任务卡。维护人审核后按 [Backlog schema](../../standards/schemas/backlog.schema.json)登记 `id`、`revision`、`parent_goal`、`parent_goal_revision`、`outcome` 和 `acceptance_draft`，并关联提案证据。每个 PBI 保留一条当前记录，修订递增，父目标及修订须匹配。
- 正式候选在获得正式任务输入和可核对的基线证据后提出。当前 `candidates` 为空，D1 样例在知识页独立维护。

## 设计与交接入口

- 使用 [SRS](../../templates/sprint/srs.md)、[SAD](../../templates/sprint/sad.md)、[API 契约](../../templates/sprint/api-contract.md)、[双向追踪](../../templates/sprint/trace.md)和适用 [ADR](../../templates/sprint/adr.md)。SRS 定义 AC，设计、契约和测试追踪引用同一编号与版本。关键决策先查 [ADR 索引](../../docs/adr/README.md)。
- 使用 [design 交接卡](../../templates/handoff/README.md)附获选的 PBI 修订、SRS、AC、SAD、接口和适用 ADR，保留 QA 回执。版本不一致时退回，修订后以新编号关联原卡。评审记录绑定 head、base 和实际检查版本。

## 待其他角色约定

| 角色 | 所需约定 |
|---|---|
| Scrum Master | 确认正式目标修订、边界及审批证据，约定空候选请求的 Hermes 卡、输入修订和反馈位置。正式轮次再登记获选 PBI。 |
| QA | 确认设计交接的接收、退回和补交条件，并核对 AC 到测试编号的追踪。 |
| 人工验收与共享知识库维护人 | 确认正式参考包、未舍入值及容差的引用位置，收录适用版本的架构和接口资料。 |
| Developer | 核对 [ARCH-01～03 路径与正反例](knowledge/architecture-boundaries.md)，约定本地及 CI 检查入口、失败定位和报告位置。 |
| DevOps | 约定集成 SHA、Architect Profile、工具权限和独立工作目录在统一装载记录中的入口。 |

## 准备自检

| 场景 | 命令、结果与证据 |
|---|---|
| 离线结构检查及候选正反例 | PowerShell 7.7.0 执行 `pwsh -NoProfile -File script/governance/check.ps1 -SelfTest`，退出码 0。空 Backlog、有效内存候选及交接正反例通过，重复编号、无效父目标修订和空验收草案按预期拒绝。[自测入口](../../tests/governance/check.tests.ps1) |
| Architect 固定样例 | 读取[样例 PBI](knowledge/requirements-traceability.md)并用 `Assert-D1Backlog` 校验。完整 PBI 通过，孤立、旧修订及重复候选被拒绝。核对三条 AC 后，用 `Assert-D1Handoff` 验证模拟回执结构，按版本一致性得到接收、退回、补交接收三种结果。此次只运行内存样例，未调用平台接口。 |
| 改动空白检查 | `git diff --check` 通过，新增和变更的 Markdown 相对文件链接可解析。 |
