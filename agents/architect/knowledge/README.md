# Architect 知识页

记录需求追踪、契约、架构约束和设计取舍的依据。

由 Architect 维护。复制[知识页模板](page.template.md)到本目录的独立主题文件，通过角色 PR 提交。关联共享资料的改动建议交给[对应维护人](../../README.md#共用文件的唯一维护边界)。

| 主题 | 用途 |
|---|---|
| [需求追踪与 QA 交接](requirements-traceability.md) | 固定候选、可测 AC 及设计接收、退回和补交的离线演练。 |
| [仿真接口与算例口径](simulation-contract.md) | 核对节点、单位、精度、鉴权、异常行为和既有算例证据。 |
| [仿真模块与架构边界](architecture-boundaries.md) | 核对 ARCH-01～03 的源码路径、检查范围及正反例。 |
| [ADR-0003 草案](../../../docs/adr/ADR-0003.md) | 说明 ARCH-02 的 `SimulationService` 白名单路径、适用范围和验证方式。 |

[角色入口](../README.md) · [SOUL](../SOUL.md) · [共享导航](../../../AGENTS.md) · [Product Backlog](../../../product-backlog.yaml) · [架构知识](../../../docs/architecture/README.md) · [ADR](../../../docs/adr/README.md)
