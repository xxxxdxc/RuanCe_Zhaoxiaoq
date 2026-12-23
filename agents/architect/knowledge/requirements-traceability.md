# 需求追踪与 QA 交接

[角色知识入口](README.md)

## 离线演练输入

用于 D1 Agent 团队准备。Scrum Master 从 [Product Backlog](../../../product-backlog.yaml) 读取 `GOAL-001` 修订和空候选列表，在演练任务卡请求 Architect 提案。下方样例用固定的 `GOAL-001 r2`，在内存中校验。生产候选继续留空。

### 候选提案样例

```json
{
  "id": "PBI-999",
  "revision": 1,
  "parent_goal": "GOAL-001",
  "parent_goal_revision": 2,
  "baseline_sha": "d7691757bda68d0fe93fe6f47223e1297e90e830",
  "value": "帮助 QA 区分权限拒绝、输入错误与计算结果，保护既有仿真入口",
  "dependencies": ["既有 SIMULATION:WRITE 权限约定", "ieee9_wscc 60 Hz 脱敏样例"],
  "risks": ["模拟状态码不能证明平台鉴权通过", "按数组下标取结果可能错认 Bus 5"],
  "outcome": "通过离线样例明确 Bus 5 展示、权限拒绝和非法输入的可观察判据",
  "acceptance_draft": [
    "AC-DEMO-01：用授权角色样例提交 ieee9_wscc；模拟响应含 bus_id=5、336.5379 kV，显示 336.54 kV。",
    "AC-DEMO-02：无 SIMULATION:WRITE 的已登录普通用户提交合法算例；模拟预期为 HTTP 403，计算入口调用 0 次。",
    "AC-DEMO-03：用授权角色提交空 case_id；模拟预期为 HTTP 400，计算入口调用 0 次。"
  ]
}
```

依据见 [仿真接口知识](simulation-contract.md)。本样例使用历史算例结果作为固定输入值。完整 PBI 加入内存 Backlog 后应通过；把父目标改为不存在编号、把父修订改为 1、或重复登记同一 PBI 均应拒绝。

## 追踪与交接

假定演练计划选定 `PBI-999 r1`。把样例目标修订、基线、PBI 和 AC 填进 [双向追踪模板](../../../templates/sprint/trace.md)，以同一修订的 SRS、SAD、接口契约为设计交接附件。

| AC | SRS 要求 | SAD / 契约位置 | QA 可观察的预期 |
|---|---|---|---|
| AC-DEMO-01 | 授权样例显示所选算例的 Bus 5 | 接口响应的 `check_node`；按节点编号定位 | 成功样例 ID 为 5、原值 336.5379、显示 336.54 kV。 |
| AC-DEMO-02 | 普通账号无仿真写权限时拒绝请求 | 计算调用前的写权限校验 | 样例为 403，调用次数为 0。 |
| AC-DEMO-03 | 身份有权但算例 ID 为空时拒绝请求 | 请求字段校验 | 样例为 400，调用次数为 0。 |

演练 design 卡的 `producer=architect`、`receiver=qa`、`requirement=AC-DEMO-01, AC-DEMO-02, AC-DEMO-03`。附 `input_ref=PBI-999 r1` 和带版本的 SRS、SAD、接口路径，送达时 `receipt=null`。

| 对照样例 | QA 结论与处理 |
|---|---|
| 输入修订及文档版本一致，三条 AC 有可观察预期 | 记录 `accepted`；可用样例编写用例。 |
| 卡片选择 r1，附件却引用该 PBI 的 r2 | 按接收清单记录 `returned`，原因是计划与产物版本不一致，保留原卡。 |
| 修正版补齐一致的修订和附件 | 发新交接编号并关联原卡，由 QA 复核后记录 `accepted`。 |

## 复核方法

运行 [D1 离线检查](../../../script/governance/README.md)，其中包含父目标、重复候选和交接方向正反例。复核本页时对照候选输入和追踪表，使用 [design 交接协议](../../../templates/handoff/README.md)检查卡片结构与接收记录。设计产物是否对应获选修订由接收清单判断。所有角色、HTTP 和回执均为演练设定，真实 PBI 和 QA 回执待正式任务产生后登记。

[QA 的冻结及 RED 口径（PR #9）](https://github.com/xxxxdxc/RuanCe_Zhaoxiaoq/blob/d56f911a1055a29cdffcc7db63a34b53ee8c66b4/agents/qa/knowledge/freeze-red-contract.md)用于正式下游交接。QA 从可信的 `test_sha` 冻结测试文件与用例 ID，确认覆盖时所有冻结 ID 均须实际执行且未被跳过。设计交接只要求可测 AC 和版本化产物。QA 交 Developer 时才要求健康基线上的可复现 RED，依赖缺失、后端不可用等环境故障单列。
