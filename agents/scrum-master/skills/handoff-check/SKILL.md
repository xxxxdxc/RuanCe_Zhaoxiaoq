---
name: handoff-check
description: 检查上下游交付条件、版本和接收动作，记录接受、等待或退回。
---

# 核验角色交接

**触发与输入**　收到上游交付、准备解锁依赖或收到修订交付。读取 [SDP](../../../../SDP.md) 3.4–3.5、[交接协议](../../../../templates/handoff/README.md)、当前卡的预期输入与产物。

1. 核对交接路线、上下游职责、批准范围、输入版本和证据是否可访问。用[信封模板](../../../../templates/handoff/envelope.template.json)记录交接号、双方、需求、输入、产物、完成条件、下一步和送达时间。首次送达 receipt 留空，同版通知沿用原编号，修订交付以新编号链接旧记录。
2. 接收方做实际核对并追加 receipt，留实际处理人、首次人工或 Agent 核验动作时间、接受/退回与理由。需求设计交接核对可测 AC、SRS、SAD、适用契约和 ADR，无需 RED。环境准备交接核对隔离环境、健康、基线冒烟和恢复证据。
3. 开发交接须附 QA [RED](../../../../templates/handoff/red.template.json)和[冻结清单](../../../../templates/handoff/freeze.template.json)。Developer 在独立目录核对测试提交、实际发现列表、冻结摘要、基线和运行命令，重放同一断言失败，写复现和 recheck。环境错误转 DevOps，断言错误交 QA，契约歧义交 Architect。审批或证据未知时保持等待。
4. 实现交评审前核对同一断言 GREEN、重构复跑、邻近回归、单测与架构 Lint。Architect 对精确 head 做业务及架构评审，DevOps 对固定 head/base 形成候选，QA 核对候选、冻结范围并独立复测。SM 核对 QA 同包报告、必选 AC 与已关闭阻塞缺陷后，整理操作说明、证据和候选，置待人工验收。由李佳雨本人实操后向专属 SM 对话报告结论，SM 经 Reader 回读，无需填表。

**检查、产物与恢复**　运行 [handoff 离线检查](../../checks/README.md)。build 和 retest 按[候选版本核验](../../checks/README.md#候选版本核验)从构建卡回读完整依赖、批准排除项与所选 QA 修订，附评审指定的输入清单。看板 done 只说明卡状态。将原始交接与回执索引写入 `sprints/<Sprint>/runs/<任务号>/<运行号>.md`，在 `trace.md` 链接 AC、测试和候选。证据变化、退回或核验失败由 [blocker-resolution](../blocker-resolution/SKILL.md) 处理，修订后复查受影响门槛再解锁。
