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

## 其他角色已有约定

| 来源 | Architect 引用口径 |
|---|---|
| [Developer PR #8](https://github.com/xxxxdxc/RuanCe_Zhaoxiaoq/pull/8) | 已给出 ARCH-01～03 命令、退出码、违规定位、`--report` 和正反例，证据固定到 `5f4c894`。脚本扫描范围和限制见[架构检查说明](knowledge/architecture-boundaries.md#验证)。`SimulationService` 精确白名单的设计依据见 [ADR-0003 草案](../../docs/adr/ADR-0003.md)。 |
| [QA PR #9](https://github.com/xxxxdxc/RuanCe_Zhaoxiaoq/pull/9) | 已给出独立判据、冻结 ID 及 RED 与环境故障的区分，证据固定到 `d56f911`。该 PR 记录 `d769175` 的既有内核 15 项和前端 29 项复跑；第一阶段人工冒烟和账号回归另绑 `8278062`。按记录版本引用，S1-03 新增冻结与旧 PR #6 的实现证据继续隔离。 [判据](https://github.com/xxxxdxc/RuanCe_Zhaoxiaoq/blob/d56f911a1055a29cdffcc7db63a34b53ee8c66b4/agents/qa/knowledge/independent-criteria.md) · [回归记录](https://github.com/xxxxdxc/RuanCe_Zhaoxiaoq/blob/d56f911a1055a29cdffcc7db63a34b53ee8c66b4/agents/qa/knowledge/regression-and-nonfunctional.md) |
| [人工验收 PR #10](https://github.com/xxxxdxc/RuanCe_Zhaoxiaoq/pull/10) | `dab7760` 已登记 60 Hz 独立复算、原始值比较与页面舍入口径、同一候选构建的验收绑定。共享索引接收来源及版本链接，受控原单由指定验收人签署。 [领域页](https://github.com/xxxxdxc/RuanCe_Zhaoxiaoq/blob/dab776086c47a91737a00792288d937be1caccb3/docs/domain/ieee9-wscc-bus5.md) · [验收与复算](https://github.com/xxxxdxc/RuanCe_Zhaoxiaoq/blob/dab776086c47a91737a00792288d937be1caccb3/templates/acceptance/quality.md) |

以上为尚未合入的 PR 约定及作者记录，统一主机和 CI 的核验结果另按集成 SHA 登记。

## 待其他角色约定

| 角色 | 所需约定 |
|---|---|
| Scrum Master | 确认 `GOAL-001 r2` 和审批记录、空候选请求的 Hermes 卡及反馈位置，并审阅 [ADR-0003 草案](../../docs/adr/ADR-0003.md)。 |
| QA | 确认[离线样例](knowledge/requirements-traceability.md)的三条 AC 及版本不一致退回口径可用于设计接收。 |
| 人工验收与共享知识库维护人 | 登记 ADR-0003 草案，并修正 #10 退回样例的越界数值（335.10 kV 对 336.5379 kV 的相对误差约 0.427%，在示例容差内）。 [退回样例](https://github.com/xxxxdxc/RuanCe_Zhaoxiaoq/blob/dab776086c47a91737a00792288d937be1caccb3/templates/acceptance/examples/record.returned.example.json) |
| DevOps | 确认集成 SHA、Architect Profile、工具权限和工作目录的装载记录位置，并确认架构检查的 CI 接入与报告留存。 |

## 准备自检

| 场景 | 命令、结果与证据 |
|---|---|
| 离线结构检查及候选正反例 | 补充 PR 约定和 ADR 后，于 2026-12-23 用 PowerShell 7.7.0 复跑 `pwsh -NoProfile -File script/governance/check.ps1 -SelfTest`，退出码 0。空 Backlog、有效内存候选及交接正反例通过，重复编号、无效父目标修订和空验收草案按预期拒绝。 [自测入口](../../tests/governance/check.tests.ps1) |
| Architect 固定样例 | 读取[样例 PBI](knowledge/requirements-traceability.md)并用 `Assert-D1Backlog` 校验。完整 PBI 通过，孤立、旧修订及重复候选被拒绝。核对三条 AC 后，用 `Assert-D1Handoff` 验证模拟回执结构，按版本一致性得到接收、退回、补交接收三种结果。此次只运行内存样例，未调用平台接口。 |
| ARCH-02 白名单核对 | 用 `git show origin/pr/8:script/check/architecture.py` 读取 `KERNEL_ADAPTER_WHITELIST`，唯一文件路径与 [ADR-0003](../../docs/adr/ADR-0003.md) 一致且源码文件存在。 |
| 改动空白及链接检查 | `git diff --check` 通过。相对文件链接可解析，固定到 #8、#9、#10 提交的文件链接已用 `git cat-file -e <commit>:<path>` 核对。 |
