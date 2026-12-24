# 原版回归盘点、非功能条件与报告口径

[角色知识入口](README.md)

## 适用场景

- 适用版本：第一阶段记录来自 2026-12-10 `integration/simulation @ 8278062`；S1-03 基线 `d769175`（测试提交 `b9773b1`，2026-12-15 记录，2026-12-23 部分复核）。
- 适用对象：QA 盘点原版回归、和 DevOps（廖晨皓）确定非功能测试条件、填写 `templates/sprint/test-plan.md` / `test-cases.md` / `test-report.md`。
- 限制：4.4.1 原版「原始功能清单与全量回归用例」尚未由课程或仓库提供；非功能单机 Docker 条件尚未与 DevOps 确认，未测项一律不得写成通过。

## 可复用做法

**原版回归盘点（已知范围，不代表 4.4.1 全量）**

| 套件 | 已有记录 | 结果 | 说明 |
|---|---|---|---|
| 第一阶段功能冒烟 F1–F8 | 2026-12-10 人工预演，`integration/simulation @ 8278062` | 8/8 通过 | F1 九节点页面端到端运行、F2 后端日志、F3 无权限 403、F4 未登录 401、F5 参数 400/404、F6 租户管理员授权流程、F7 未授权页面跳转 /403、F8 容差判定 336.5379 ∈ 334.86–338.22 kV |
| 第一阶段账号回归 RG1–RG12 | 同上 | 12/12 通过 | 三种账号登录、错密码、登出、登录 API、未登录 401、跨用户 403 / 同租户 200、个人资料 API、customerB 仿真 403 |
| 自动化基线（内核） | `script/simulation/test_simulate.py`，基线 `d769175` | 15 passed | 2026-12-23 在 S1-03 工作区复跑仍为 15 passed |
| 自动化基线（前端） | `script/test/simulation-ui.test.mjs`，基线 `d769175` | 29 passed | 2026-12-23 复跑仍为 29 passed（需在含 `deliverable/webconsole/src/node_modules` 的工作区运行） |
| 静态契约 | api / ui / parity 三套 | 10 / 6 / 7 | 沿用 2026-12-15 基线日志，2026-12-23 未重跑 |
| S1-03 新增冻结用例 | [s1-03-nine-node.freeze.json](../examples/freeze/s1-03-nine-node.freeze.json) | 52 个 ID | 数据层 12、API 5、E2E 9（顶层标题，含参数化子测试共 38 个结果点）、Java 契约 10、内核参考 pytest 16 |

**缺口（必须在计划/报告中单列）**

- 4.4.1 原版全量回归无法完成盘点：原始功能清单与全量用例集未提供；上表只覆盖九节点仿真与账号/权限路径，不能写成「原版回归全通过」。
- 工作台、设备、告警、遥测、规则链等模块未覆盖（无已有用例记录）；后续 Sprint 按模块扩充冒烟与回归。
- 原有失败与新回归必须分开记录；每次构建跑冒烟、已定义回归及受影响用例，候选还须全面验证（见 [tests/index.md](../../../tests/index.md)）。
- 真实页面人工项（USER-B 403、切换账号、五次运行截图与耗时、日志关联、SC25/SC30）仍未测，不得记为通过。

**非功能测试条件草案（SDP 5.5，待 DevOps 廖晨皓确认）**

| 项 | QA 判据 | 环境与采集 | 待确认 |
|---|---|---|---|
| 服务恢复 | 单机 Docker 停止/重启后，服务在运行前约定的时间内可登录并跑通九节点仿真 | 记录重启起点/恢复完成时间戳、容器日志、健康检查输出 | compose 启动入口、健康检查地址、机器规格、恢复时间阈值 |
| 固定负载性能 | 约定并发与请求数下跑登录与九节点仿真，记录 p50/p95 延迟与错误率，逐项满足运行前约定的阈值 | 独立压测脚本、请求日志、机器规格与时间窗 | 压测脚本归属、并发档位、负载时长、阈值 |
| 权限与安全 | 未登录 401、无权限 403、越权 403，直接调用接口经同样校验；关键操作日志可关联到用户/请求，日志不含口令、令牌、Cookie | 接口与页面记录、日志摘录（脱敏后） | 日志留存与脱敏范围、审计字段口径 |

- 阈值、并发、负载与恢复时间必须在测试运行**前**写入测试计划并由 QA 发布；运行后不得放宽。
- 条件不具备、缺少日志或环境未交付时记为**未测**，不估算、不写通过；QA 判定结果，DevOps 负责环境。
- 截至 2026-12-23，单机 Docker 非功能条件尚未确定，三项均未测。

**报告模板口径（`templates/sprint/test-report.md`）**

- 记录五项候选标识：`head_sha`、`base_sha`、`tested_sha`、`build_id`、`artifact_hash`，以及 `sprint`、`pr`、轮次；与 `standards/schemas/candidate.schema.json` 对齐。
- 冻结覆盖结论引用 `freeze.sh --results` 的输出：`test_ids ⊆ executed`、`test_ids ∩ skipped = ∅`；未提供 results 或出现 `未验证执行范围` 时不得写覆盖通过。
- 跳过（skipped）、环境故障、未测单列，均不计通过；失败区分为有效 RED（已交接）/ 新缺陷 / 原有失败。
- 证据只放 `github.com/xxxxdxc/RuanCe_Zhaoxiaoq` 的 commit / pull / actions runs 链接；原始日志留受控环境，摘录脱敏。

## 来源

- 制度：[SDP.md](../../../SDP.md) 5.4（回归）、5.5（非功能）、5.6（缺陷）、8.4
- 资产索引：[tests/index.md](../../../tests/index.md)；模板：[test-plan.md](../../../templates/sprint/test-plan.md)、[test-cases.md](../../../templates/sprint/test-cases.md)、[test-report.md](../../../templates/sprint/test-report.md)
- 第一阶段记录：受控环境证据目录中的第一阶段功能测试记录与旧功能回归记录（谢和泳，2026-12-10）；S1-03 记录：受控环境中的《S1-03 基线 RED 证据与交接》（原始材料不入公开库）
- 冻结工具与 ID 口径：[freeze-red-contract.md](freeze-red-contract.md)

## 验证

- 2026-12-23 复核：`pwsh -NoProfile -File script/governance/check.ps1 -SelfTest` 通过（输出 `D1 layout and backlog checks passed. No runtime or release approval.` 与 `Synthetic D1 contract checks passed.`），只证明文档与制度校验，不代表测试执行。
- 2026-12-23 在 S1-03 工作区（`b9773b1`）复跑自动化基线：`python -m pytest script/simulation/test_simulate.py -q` → `15 passed`；`node --experimental-vm-modules --test script/test/simulation-ui.test.mjs` → 29 passed。
- 未在本次重跑：第一阶段 F1–F8、RG1–RG12 人工记录，静态契约 10/6/7（沿用 2026-12-15 日志）；单机 Docker 非功能三项未确定条件、未测。
