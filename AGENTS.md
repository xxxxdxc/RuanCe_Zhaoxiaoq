# SConnect 研发导航

本分支搭建 D1 演练骨架。先看 [SDP](SDP.md) 的状态与 [基线](doc/baselines.md)，再读 [贡献规则](CONTRIBUTING.md)、[角色源](agents/README.md) 与当次 Hermes 任务。未批准的制度、示例和演练结果都不能放行正式迭代。

| 任务 | 接着读 | 交付 |
|---|---|---|
| 选择增量 | [目标](product-backlog.yaml)、上轮实际交付与风险 | [计划](templates/sprint/plan.md) 与依赖卡 |
| 分析与设计 | [架构](doc/architecture.md)、[ADR](docs/adr/README.md)、[约束](standards/architecture.yaml) | SRS、SAD、API 契约 |
| 测试先行 | SRS 中的 AC、[测试索引](tests/index.md)、[交接](templates/handoff/README.md) | 测试提交、冻结清单和可重放 RED |
| 实现或修复 | 指定 test_sha、[权限约定](standards/permissions.yaml)、架构约束 | 单测、GREEN、重构复跑、检查和 PR |
| 构建与验收 | [证据布局](templates/evidence/README.md)、[人工验收](templates/acceptance/README.md) | 同一候选的 QA 报告与人工结论 |
| 验证骨架 | [离线检查](script/governance/README.md) | 保存命令及输出，注明未覆盖内容 |

只按当前角色、允许范围和可验证版本工作。任务冲突、证据不可取、验收失效或权限不足时，保留原记录并阻塞，不自行降级。禁止把模型密钥、真实账号、原始私聊、未脱敏日志及私有链接写入公开仓库。
