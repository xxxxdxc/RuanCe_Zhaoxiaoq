# 架构决策索引

Architect 遇到模块边界、外部契约或关键取舍变化时，先检索仓库既有 ADR，再按 [模板](../../templates/sprint/adr.md) 选未占用编号。保留原决策，双向引用替代关系。提案须标明状态。详细模块边界参阅 [架构说明](../../doc/architecture.md)。

D1 提案一项：在同一仓库的独立证据分支归档验收资料。原因是向已验收产品 PR 追加报告会改变来源提交，导致验收失效。启用前需明确审批、写入权限、保留期限和受控材料访问方式。当前只有[目录约定](../../templates/evidence/README.md)。

Architect 负责决策内容。人工验收与质量度量负责人（团队共享知识库维护人）负责本索引及归档维护。

## 索引（2026-12-24 核对）

| 编号 | 主题 | 状态 | 来源与内容位置 | 适用版本与备注 |
|---|---|---|---|---|
| ADR-0003 | ARCH-02 v1 仿真内核启动入口 | 已批准（2026-12-24） | [PR #11 获批版本的 ADR 正文](https://github.com/xxxxdxc/RuanCe_Zhaoxiaoq/blob/8abbbcc3be744a3fa3f34177843c7191f55a51e8/docs/adr/ADR-0003.md) · [组长审批](https://github.com/xxxxdxc/RuanCe_Zhaoxiaoq/pull/11#pullrequestreview-6491028836) | 应用侧仅允许 `SimulationService.java` 启动仿真内核；适用审批所指版本，架构规则的集成状态见 PR #11 |
| D1 提案（尚未编号） | 在同一仓库的独立证据分支归档验收资料 | 提案（未批准） | 见本页 D1 提案段落；[目录约定](../../templates/evidence/README.md) | 适用 `setup/d1-foundation` @ `17d4ec9`；编号与决策内容由 Architect 维护；批准前不作为有效决定引用 |


[团队共享知识库](../README.md) · [架构知识](../architecture/README.md) · [Architect 知识入口](../../agents/architect/knowledge/README.md)
