# SConnect 研发导航

本分支搭建 D1 演练骨架。准备工作从[六人填写导航](agents/README.md)开始，再核对 [SDP](SDP.md)、[基线](doc/baselines.md)、[贡献规则](CONTRIBUTING.md)与当次 Hermes 任务。正式迭代须经组长批准。

轮次索引见 [S1](sprints/S1/README.md)、[S2](sprints/S2/README.md)、[S3](sprints/S3/README.md)、[S4](sprints/S4/README.md)。[团队共享知识库](docs/README.md)由[人工验收与质量度量负责人（团队共享知识库维护人）](templates/acceptance/README.md)维护。另见[工程规范](standards/)与[模板](templates/README.md)。

人类团队确定 GOAL-001 和约束，Architect 维护人管理 [Product Backlog](product-backlog.yaml)。首轮允许候选为空。Scrum Master 按授权发起基线复跑，用可复核的结果代替尚未产生的上轮报告；复跑失败先登记阻塞。Architect Agent 据目标和复跑结果提交带版本的候选提案，保留人类目标。Scrum Master 在 Sprint Backlog 记录本轮选中的候选版本，Architect 再写 SRS。后续轮次使用上轮验收、合并及主线验证记录。

| 任务 | 接着读 | 交付 |
|---|---|---|
| 选择增量 | [目标](product-backlog.yaml)、首轮复跑或上轮实际交付与风险 | [计划](templates/sprint/plan.md) 与依赖卡 |
| 分析与设计 | [架构](doc/architecture.md)、[ADR](docs/adr/README.md)、[约束](standards/architecture.yaml) | SRS、SAD、API 契约 |
| 测试先行 | SRS 中的 AC、[测试索引](tests/index.md)、[交接](templates/handoff/README.md) | 测试提交、冻结清单和可重放 RED |
| 实现或修复 | 指定 test_sha、[权限约定](standards/permissions.yaml)、架构约束 | 单测、GREEN、重构复跑、检查和 PR |
| 构建与验收 | [证据布局](templates/evidence/README.md)、[人工验收](templates/acceptance/README.md) | 同一候选的 QA 报告与人工结论 |
| 验证骨架 | [离线检查](script/governance/README.md) | 保存命令及输出，注明未覆盖内容 |

需求和设计交 QA 时提交可测 AC 和适用契约。实现须等 QA 提供有效 RED 并由 Developer 复现。人工验收通过后，Scrum Master 按 SDP 6.2 核验同一候选及各项门槛，在授权范围内合并。

只按当前角色、允许范围和可验证版本工作。任务冲突、证据不可取、验收失效或权限不足时，保留原记录并阻塞，不自行降级。禁止把模型密钥、真实账号、原始私聊、未脱敏日志及私有链接写入公开仓库。
