# 需求追踪与 QA 交接

[角色知识入口](README.md)

## 适用场景

适用于 D1 准备和正式轮次的需求设计。首轮以授权的基线复跑和当前 `GOAL-001` 修订为输入，后续使用上一轮验收及主线验证。正式范围以轮次计划选定的 PBI 修订为准。

## 可复用做法

1. 在提案卡保留目标修订、基线 SHA、差距证据和验收草案。将获选 PBI 修订和计划入口写入 SRS。
2. 每条 AC 写明参与者、前置状态、输入与单位、动作及可观察结果。权限、非法输入、未收敛和输出精度按当轮范围分别明确。
3. 用同一 AC 编号连接 SAD 的模块或时序、API 契约的请求与响应、适用 ADR 及 QA 的实际测试编号。交 QA 前核对输入和各产物版本，QA 接收后追加回执。

## 来源

- [基线清单](../../../doc/baselines.md)、[Product Backlog](../../../product-backlog.yaml)和 [S1 产物入口](../../../sprints/S1/README.md)。
- [SRS](../../../templates/sprint/srs.md)、[SAD](../../../templates/sprint/sad.md)、[API 契约](../../../templates/sprint/api-contract.md)和 [design 交接协议](../../../templates/handoff/README.md)。

## 验证

以下为离线走查样例。候选、AC 和交接记录均为演练占位。

| 环节 | 用同一版本复核的内容 |
|---|---|
| 目标到 SRS | 取[自检中的内存候选](../../../tests/governance/check.tests.ps1) `PBI-999 r1`，其父目标修订来自当前 `GOAL-001`。假定 Scrum Master 选定该修订，在样例 SRS 引用该选择并登记 `AC-DEMO-01`。 |
| AC 到可执行观察 | 例如，演练账户已登录但未获仿真权限，提交样例契约定义的有效算例。样例预期为 HTTP 403 且计算入口未被调用。前者查询响应，后者通过测试替身验证；任何一项不符即失败。 |
| 设计、契约与交接 | SAD 标出鉴权先于计算调用，API 样例写明相同输入及预期状态码。design 卡的 `requirement` 引用 `AC-DEMO-01`，`input_ref` 引用演练候选修订，`artifacts` 引用对应 SRS、SAD 和接口版本。QA 接收前记录 `receipt: null`。 |

待首轮 PBI 修订选定后填写真实 AC、QA 用例引用和接收证据。
