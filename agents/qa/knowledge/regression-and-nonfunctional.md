# 原版回归盘点、非功能条件与报告口径

[角色知识入口](README.md)

## 适用场景

- 适用版本：第一阶段记录来自 2026-12-10 `integration/simulation @ 8278062`；S1-03 基线 `d769175`（测试提交 `b9773b1`，2026-12-15 记录，2026-12-23 部分复核）；非功能条件 2026-12-24 确认，适用 `main @ b8d8aba`（D1 集成后），尚未执行。
- 适用对象：QA 盘点原版回归、和 DevOps（廖晨皓）确定非功能测试条件、填写 `templates/sprint/test-plan.md` / `test-cases.md` / `test-report.md`。
- 限制：4.4.1 原版「原始功能清单与全量回归用例」尚未由课程或仓库提供；非功能单机 Docker 条件 2026-12-24 已与 DevOps 确认并锁定，尚未执行，未测项一律不得写成通过。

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

**非功能测试条件（SDP 5.5，2026-12-24 与 DevOps 确认并锁定，尚未执行）**

- 2026-12-24 廖晨皓在飞书回复确认下列条件。QA 将本表写入 S1 测试计划，开跑前锁定，运行后按原判据记录；阈值、并发、负载、恢复时间与日志条件运行后不得放宽。
- 环境前提：单机 Docker 演示栈 `sconnect`，独占 282xx 端口；主机规格按 [runtime.md](../../devops/runtime.md)，开跑前由 DevOps 补录 Docker 实际可用的 CPU、内存和磁盘。

| 项 | 判据（已确认） | 环境、采集与责任 |
|---|---|---|
| 服务恢复 | 先停应用 `bash script/xcontainers.sh down`，再停依赖 `bash script/xinfra.sh --profile=containers down`；恢复时先起依赖再起应用。从最后一个 down 完成后立即开始重启，到 `bash script/xcontainers.sh smoke` 四项全部通过（core `28280/actuator/health`、http transport `28281/actuator/health`、web console `28200/healthz-web`、swagger `28288/`），不超过 **15 分钟**。恢复后重跑九节点算例并与恢复前结果核对，Bus 5 按 **336.5379 kV、容差 ±0.5%**（334.86–338.22 kV）判定 | DevOps 提供环境并执行启停；记录起止时间戳、命令、退出码、smoke 与九节点输出、容器日志；QA 判定 |
| 升级失败回滚 | DevOps 提供上一可用版本及对应备份，开跑前在部署记录登记提交号、镜像摘要、备份范围和校验值。在隔离环境单独演练回滚；恢复后重跑四项冒烟和九节点算例（Bus 5 同判据）。备份或版本未核实前，这项记**待测** | 部署记录（提交号、镜像摘要、备份范围、校验值）、隔离演练记录、冒烟与九节点输出；DevOps 提供版本与备份，QA 判定 |
| 固定负载性能 | 算例 `ieee9_wscc`；预热后 **10 并发、共 100 次请求**；成功率 **≥99%**；单次耗时 **≤3 秒**。预热样本单列，超时和错误保留在原始结果里 | 固定构建、环境和日志由 DevOps 提供；压测脚本由 QA 维护并执行；原始结果（含超时和错误）归档，QA 判定 |
| 权限与访问 | 未登录 401、无权限 403、越权 403，直接调用接口经同样校验；关键操作日志可关联到用户/请求 | 接口与页面记录、日志摘录（脱敏后）；QA 判定 |
| 日志 | DevOps 在 down 前和恢复后用 `docker logs --timestamps` 导出相关容器的测试时段日志，并保存启停与冒烟输出。保留时间戳、请求或运行 ID、脱敏账号标识、操作、状态和耗时。检查原始日志是否输出口令、令牌、Cookie、认证头或连接串密码。原始日志放受控目录，建议测试结束后留存 30 天；PR 和测试报告只引用脱敏摘录 | 原始日志、启停与冒烟输出；DevOps 导出，QA 检查脱敏并判定 |

- 条件不具备、缺少日志或环境未交付时记为**未测**，不估算、不写通过；QA 判定结果，DevOps 负责环境。
- 截至 2026-12-24，上述条件已确认并锁定，但均未执行，记**待测**；升级失败回滚在备份或版本未核实前记待测。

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
- 非功能条件确认：2026-12-24 廖晨皓飞书回复（QA 谢和泳记录）；主机规格 [runtime.md](../../devops/runtime.md)；启停与冒烟入口 [single-host-recovery.md](../../devops/knowledge/single-host-recovery.md)、[xcontainers.sh](../../../script/xcontainers.sh)、[deploy.env](../../../script/deploy/deploy.env)

## 验证

- 2026-12-23 复核：`pwsh -NoProfile -File script/governance/check.ps1 -SelfTest` 通过（输出 `D1 layout and backlog checks passed. No runtime or release approval.` 与 `Synthetic D1 contract checks passed.`），只证明文档与制度校验，不代表测试执行。
- 2026-12-23 在 S1-03 工作区（`b9773b1`）复跑自动化基线：`python -m pytest script/simulation/test_simulate.py -q` → `15 passed`；`node --experimental-vm-modules --test script/test/simulation-ui.test.mjs` → 29 passed。
- 未在本次重跑：第一阶段 F1–F8、RG1–RG12 人工记录，静态契约 10/6/7（沿用 2026-12-15 日志）；单机 Docker 非功能四项条件 2026-12-24 已确认并锁定，尚未执行，记待测。
