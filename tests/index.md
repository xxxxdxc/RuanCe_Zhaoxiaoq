# 测试资产入口

下表是建库顺序，非运行结果。实际用例登记编号、来源、适用版本、需求、路径、运行命令及结果索引。每次构建跑冒烟、已定义回归及受影响用例，候选还须完成全面验证。

| 套件 | 起点 | 补齐要求 |
|---|---|---|
| 4.4.1 原版回归 | 原始版本与 `script/test/run.sh` | 逐模块盘点，分开记录原有失败与新回归 |
| 人工预演 | 权限、工作台、真实调用及 Bus 5 | 仅供基线复现 |
| 正式新增功能 | 每条 AC 与 QA 测试提交 | 覆盖边界、错误、鉴权、独立数值判据 |
| 最终完整回归 | 原版、新增、历史缺陷复现 | 去重并复验最终版本，未测单列 |
| 非功能 | 单机 Docker 与宿主机 | 恢复耗时、性能、身份权限与资源边界 |
| D1 制度 | [离线自测](../script/governance/README.md) | 另须完成真实集成演练 |

QA 从受信任的测试提交建立[冻结清单](../standards/schemas/freeze.schema.json)，覆盖数据和测试发现配置。Developer 可维护自己的单元测试，禁止缩减冻结范围。

## 盘点与冻结口径（2026-12-23 准备）

- 原版回归已知范围（2026-12-10，`integration/simulation @ 8278062`）：功能冒烟 F1–F8 8/8 通过、账号回归 RG1–RG12 12/12 通过；自动化基线 `d769175` 内核 15 passed、前端 29 passed（2026-12-23 复跑仍通过），静态契约 api/ui/parity 10/6/7（沿用 2026-12-15 日志）。
- 缺口：4.4.1 原版原始功能清单与全量用例未取得；工作台、设备、告警、遥测、规则链未覆盖；真实页面人工项未测；单机 Docker 非功能条件 2026-12-24 已与 DevOps 确认并锁定，尚未执行（记待测）。详见 [agents/qa/knowledge/regression-and-nonfunctional.md](../agents/qa/knowledge/regression-and-nonfunctional.md)。
- 冻结清单样例：S1-03 正式口径 [s1-03-nine-node.freeze.json](../agents/qa/examples/freeze/s1-03-nine-node.freeze.json)（`test_sha` `b9773b1`，7 文件摘要，52 个 ID）；setup 基线可跑样例 [setup-baseline.freeze.json](../agents/qa/examples/freeze/setup-baseline.freeze.json)（`17d4ec9`，44 个 ID）。运行方式与 PR #8 `freeze.sh` 实测见 [agents/qa/examples/freeze/README.md](../agents/qa/examples/freeze/README.md)。
- RED 与环境故障样例：[agents/qa/examples/red/README.md](../agents/qa/examples/red/README.md)；ID 约定与 `--results` 覆盖口径见 [freeze-red-contract.md](../agents/qa/knowledge/freeze-red-contract.md)。
