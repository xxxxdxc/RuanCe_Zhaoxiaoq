# D1 六人填写导航

获组长批准发布公共骨架后，每人从最新 `setup/d1-foundation` 建各自的准备分支，原位填写角色文件，向 GitHub 的 `setup/d1-foundation` 提一份 PR。按 [PR 模板](../.github/pull_request_template.md)记录修改范围、自检、脱敏证据和缺项。补充直接更新原 PR，无需线下重复交付。

## 按角色填写

| 角色 | 本人填写路径与模板 | 自查 |
|---|---|---|
| Scrum Master | [角色自检和授权](scrum-master/README.md)、[SOUL](scrum-master/SOUL.md)、[启动与调度](scrum-master/skills/sprint-planning/SKILL.md)、[合并门槛](scrum-master/skills/merge-check/SKILL.md)、[Sprint Backlog](../templates/sprint/plan.md) | 跟踪空候选首轮从复跑到选择的链路，检查缺授权或人工验收时的阻塞 |
| Architect | [知识与自检](architect/README.md)、[SOUL](architect/SOUL.md)、[需求与设计技能](architect/skills/requirements-design/SKILL.md)、[Product Backlog](../product-backlog.yaml)、[SRS](../templates/sprint/srs.md)、[SAD](../templates/sprint/sad.md)、[接口](../templates/sprint/api-contract.md)、[ADR](../templates/sprint/adr.md) | 用内存样例验证候选及父目标校验，复核 SRS 到可测 AC |
| Developer | [Lint 与单测接入位](developer/README.md)、[SOUL](developer/SOUL.md)、[TDD 技能](developer/skills/tdd-development/SKILL.md)、[实现记录](../templates/sprint/implementation.md) | 核对 RED、GREEN、重构后复跑、单测与架构 Lint 的证据和拒绝路径 |
| QA | [判据与自检](qa/README.md)、[SOUL](qa/SOUL.md)、[RED](qa/skills/red-verification/SKILL.md)、[复验](qa/skills/independent-retest/SKILL.md)、[测试计划片段](../templates/sprint/test-plan.md)、[用例](../templates/sprint/test-cases.md)、[冻结](../templates/handoff/freeze.template.json)、[测试报告](../templates/sprint/test-report.md) | 验证设计可收件、缺 RED 阻塞实现、冻结用例遗漏被拒绝 |
| DevOps | [知识与自检](devops/README.md)、[SOUL](devops/SOUL.md)、[构建技能](devops/skills/candidate-build/SKILL.md)、[宿主机装载与单机准备](devops/runtime.md)、[环境示例](devops/hermes.env.example)、[D1 CI](../.github/workflows/d1-foundation.yml)、[部署记录](../templates/sprint/deployment.md) | 核对五个 Profile 来源一致、看板共用、环境隔离，记录 CI 和 Docker 验证缺项 |
| 人工验收与质量度量负责人（团队共享知识库维护人） | [验收说明](../templates/acceptance/README.md)、[验收与复验记录](../templates/acceptance/record.template.json)、[参考值与质量度量](../templates/acceptance/quality.md)、[团队共享知识库](../docs/README.md) | 核对独立来源、同一候选、退回复验、度量复算及知识来源版本。该角色由人执行 |

每人运行[离线检查](../script/governance/README.md)及 `git diff --check`，并在角色自检表记录正反结果或待运行原因。公开提交使用脱敏数据和证据索引。

角色知识填写入口：[Scrum Master](scrum-master/knowledge/README.md)、[Architect](architect/knowledge/README.md)、[Developer](developer/knowledge/README.md)、[QA](qa/knowledge/README.md)、[DevOps](devops/knowledge/README.md)。各自在自己的目录按模板填写，并使用同一角色 PR 提交。

## 共用文件的唯一维护边界

| 范围 | 维护角色 |
|---|---|
| [仓库入口](../README.md)、[AGENTS](../AGENTS.md)、本导航、[SDP](../SDP.md)、[基线](../doc/baselines.md)、[PR 模板](../.github/pull_request_template.md)、[权限规则](../standards/permissions.yaml)、[交接协议及 schema](../standards/schemas/handoff.schema.json)、[模板索引](../templates/README.md)、计划与阶段门槛 | Scrum Master 汇总提议和审批。QA 维护自己的 Test Plan 片段，由 Scrum Master 纳入轮次计划 |
| Product Backlog 及 [schema](../standards/schemas/backlog.schema.json)、设计模板、[架构规则](../standards/architecture.yaml)与 [ADR 决策内容](../docs/adr/README.md) | Architect 维护人。GOAL-001 的目标与约束由人类团队批准。运行时 Architect Agent 提交版本化候选提案 |
| 架构 Lint 与开发单测 | Developer。规则口径由 Architect 维护，冻结资产由 QA 维护 |
| [测试资产索引](../tests/index.md)、RED 与冻结模板及其 schema | QA |
| [候选清单](../templates/evidence/candidate.template.json)及其 schema、[证据布局](../templates/evidence/README.md)、离线检查器与自测、D1 CI、宿主机映射与环境 | DevOps。各领域规则变更由对应维护角色提出 |
| [人工验收区](../templates/acceptance/README.md)、[验收 schema](../standards/schemas/acceptance.schema.json)和[团队共享知识库](../docs/README.md) | 人工验收与质量度量负责人（团队共享知识库维护人）。验收结论由指定验收人本人签署 |
| [S1](../sprints/S1/README.md)、[S2](../sprints/S2/README.md)、[S3](../sprints/S3/README.md)、[S4](../sprints/S4/README.md)索引 | Scrum Master 汇总。各角色填写自己的轮次产物 |

发现公共文件需要变更时，在角色 PR 写明提议与依赖，由表中维护角色提交对应变更。共享 Hermes Kanban 由 DevOps 配置，Scrum Master 维护任务与调度状态，各 Agent 按授权更新自己的卡。

## 五个 Profile 的安装与试运行

每个子目录是独立的配置源。维护人先审阅差异，将指定版本的 SOUL.md 与 skills 子目录同步到各自同名 Hermes Profile。保留运行环境原有私密配置，凭据在本机单独提供。新会话分别核对加载的角色、技能版本、模型标识和工具清单。实际启用状态以演练记录为准。

| Profile | 起步技能 | 人类职责 |
|---|---|---|
| [scrum-master](scrum-master/SOUL.md) | sprint-planning、merge-check | 组长审定制度、配置合并边界 |
| [architect](architect/SOUL.md) | requirements-design | 架构负责人维护契约及规则 |
| [developer](developer/SOUL.md) | tdd-development | 开发负责人接入编码检查 |
| [qa](qa/SOUL.md) | red-verification、independent-retest | QA 负责人维护独立判据 |
| [devops](devops/SOUL.md) | candidate-build | 交付负责人维护环境 |

D1 在同一项目看板建演练卡，分别分配 Profile 与独立工作目录、端口和数据前缀。验证依赖解锁、失败退回、恢复、等待人工结论及陈旧证据拒绝。禁止直接在正式 main 上演练合并。人工验收人独立于五个 Agent。

SOUL 与技能不形成安全隔离。权限须由宿主机、受控凭据、独立检查与分支保护实施。禁止把含私钥、记忆、会话或数据库的整个 Profile 提交到 Git。
