# 人工验收原单与受控副本

人工验收与质量度量负责人（团队共享知识库维护人）维护本区与[团队共享知识库](../../docs/README.md)。先按[参考值与质量度量模板](quality.md)登记独立来源与复算口径，再用[验收记录模板](record.template.json)登记结果和复验。

由指定人工验收人在同一构建实操，逐条记录输入、步骤、预期、实测、证据和缺陷。飞书原单只能由本人签署，复验新增记录并引用前次退回原因。

按 [验收格式](../../standards/schemas/acceptance.schema.json) 核对 [候选标识](../../standards/schemas/candidate.schema.json)。decision 映射为 passed 通过、returned 退回、pending 待验证。reviewer_ref 仅用于受控身份校验。公开报告只留脱敏索引。

格式及版本匹配不等于真实授权。独立身份和原单不可核验、存在阻塞缺陷、QA 未通过或实时版本变化时停止。不得凭本地 JSON 自动批准或合并。

## 本区文件与用途

| 文件 | 用途 | 状态 |
|---|---|---|
| [quality.md](quality.md) | 独立参考值、复验样例与指标复算 | 准备阶段示例已填（合成/示例数据；**非真实轮次结论**） |
| [record.template.json](record.template.json) | 验收记录空白模板（故意不满足 schema） | 模板，未执行 |
| [examples/](examples/README.md) | 通过 / 退回 / 待验证 / 复验 / 换包样例与样例指标数据（合成） | 合成样例，仅用于格式与判定自检 |
| [checklist.md](checklist.md) | 授权、未授权、正常和异常场景操作清单；D1 环境检查与漏写步骤记录 | 清单与记录；未执行正式验收 |

## 使用顺序

1. 在 [quality.md](quality.md) 登记独立参考值：参考算例、工具版本、输入、参考来源及版本、独立推导或测量步骤、预期/单位/容差/舍入、证据索引。保留复算方法，不用待测页面输出反推正确答案。
2. 取得 DevOps 给出的同一候选构建（`candidate.json`，字段须满足 [candidate.schema.json](../../standards/schemas/candidate.schema.json)）。
3. 在指定候选构建上由指定人工验收人本人操作，按 [checklist.md](checklist.md) 清单逐项记录；产生 `decision` 为 `passed` / `returned` / `pending` 的验收记录（结构见 [examples/](examples/README.md) 与 schema）。
4. 退回修复后的新构建必须新增复验记录，引用前次退回原因（样例见 `examples/record.reaccept.example.json`）；不得沿用旧结论。
5. 每次提交前运行本区自检（见下表），并在 PR 中记录命令、结果与未运行原因。

## 准备自检（2026-12-23）

自检只核对格式、口径与样例；准备阶段不签正式验收结论、不启动真实合并。

| 场景 | 样例/命令 | 预期 | 实际结果 | 状态/证据 |
|---|---|---|---|---|
| 通过：同一候选标识与验收记录一致 | [examples/candidate.example.json](examples/candidate.example.json) + [examples/record.passed.example.json](examples/record.passed.example.json)，按 `Assert-D1CandidateMatch` 同等规则核对 | 接受（`decision=passed`，7 项绑定字段逐项相等） | 通过：`sprint/pr/head_sha/base_sha/tested_sha/build_id/artifact_hash` 全部一致；两文件符合各自 schema | 2026-12-23 用 JSON Schema（draft 2020-12）校验两文件合法；脚本逐字段比对无差异 |
| 换包：候选构建与验收记录不一致 | [examples/candidate.changed.example.json](examples/candidate.changed.example.json) + [examples/record.passed.example.json](examples/record.passed.example.json) | 拒绝（识别版本不一致，不得沿用旧结论） | 识别不一致字段：`head_sha`、`tested_sha`、`build_id`、`artifact_hash`（与 `Assert-D1CandidateMatch` 同类规则） | 2026-12-23 脚本复现；与 `script/governance/check.tests.ps1` 的内存样例同类（本机离线检查见下） |
| 退回与待验证样例 | [examples/record.returned.example.json](examples/record.returned.example.json)、[examples/record.pending.example.json](examples/record.pending.example.json)、[examples/record.reaccept.example.json](examples/record.reaccept.example.json) | 符合 `acceptance.schema.json`；`returned`/`pending` 不进入合并；复验引用前次退回记录与缺陷并绑定新候选 | 通过：三个样例 schema 合法；`decision` 分别为 `returned`/`pending`/`passed`；复验记录 `REC-EXAMPLE-004` 引用 `REC-EXAMPLE-002` 与 `DEF-EXAMPLE-001`，与 `candidate.changed.example.json` 7 项一致 | 2026-12-23 JSON Schema 校验与字段核对通过 |
| 独立参考值复算 | `python script/simulation/simulate.py`（stdin 为 `ieee9_wscc` 契约）；独立实现 PYPOWER 5.1.21 `runpf(case9())` | Bus 5 = 336.5379 kV / 0.975472 p.u.；50 Hz 为 333.8632 kV | 通过：60 Hz 336.5379 kV（PYPOWER 336.5379 kV）；50 Hz 333.8632 kV | 2026-12-23 本机实测；详见 [quality.md](quality.md) 与 [领域页](../../docs/domain/ieee9-wscc-bus5.md) |
| 指标复算样例 | [quality.md](quality.md) 指标表与 [examples/metrics.sample.json](examples/metrics.sample.json) | 各指标按 SDP 8.3 口径可复算，缺失/计划内审批单列 | 通过：退回率 2/4=50.0%；净等待 10/15/15/40，中位数 15、最大 40（T-104，qa→developer）；额外人工介入 1 次（E-01），计划内 E-02/E-03 单列；Q1 8/9≈88.9%；检出率 66.7%→100% | 2026-12-23 复算；样例为合成数据，真实轮次样本未产生（未执行项见 quality.md） |
| 离线检查 `script/governance/check.ps1 -SelfTest` | `pwsh -NoProfile -File script/governance/check.ps1 -SelfTest` | 退出 0 且输出含 `Synthetic D1 contract checks passed.` | **待运行**：本机仅有 Windows PowerShell 5.1，脚本要求 PowerShell 7.4+（`#Requires -Version 7.4`），未安装 `pwsh` | 待运行原因已记录；待有 pwsh 7.4 的成员或 D1 CI 复核 |
| `git diff --check` | `git diff --check` | 无输出、退出 0 | 通过（2026-12-23 提交前执行） | 见 PR 描述 |
| 独立启动已有版本（说明与环境） | 按 [doc/deployment.md](../../doc/deployment.md) 与 [checklist.md](checklist.md) 检查本机 | 能按说明启动并记录漏写步骤 | **未执行**：Docker 守护进程未运行、缺 `script/xaccount`、缺 Java/Maven、交付说明多处「待填写」 | 环境检查与漏写步骤见 [checklist.md](checklist.md)；未签任何正式验收结论 |

> 上表“独立参考值复算”“换包识别”“指标复算”是准备阶段的自检证据，**不是任何 Sprint 的验收结论**；正式验收结论以指定人工验收人签署的飞书原单和受控记录为准。

## 与 SDP 的对应

- 验收结论三种状态、逐项记录与复验新增记录：[SDP 3.5 / 8.4](../../SDP.md)。
- 独立参考值、容差与判定顺序：[SDP 附录 B](../../SDP.md)。
- 指标口径（退回率、净等待、额外人工介入、计划内审批单列）：[SDP 8.3](../../SDP.md)、[8.1](../../SDP.md)、[8.2](../../SDP.md)、[8.5](../../SDP.md)。
- 准入与版本变更处理：[SDP 7.4](../../SDP.md)、[6.2](../../SDP.md)。
