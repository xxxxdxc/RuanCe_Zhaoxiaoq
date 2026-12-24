# 架构知识

人工验收与质量度量负责人（团队共享知识库维护人）维护本索引。主题页说明模块协作、数据流、接口和依赖边界，用相对链接指向现行说明与约束。填写适用版本、模块与契约出处、检查方法及已知限制。关键取舍在 ADR 记录。

## 主题页

| 主题页 | 内容 | 来源与适用版本 | 状态 |
|---|---|---|---|
| [仿真计算链路与依赖边界](simulation-call-path.md) | 页面→接口→仿真服务→Python 内核的调用链、接口与权限、ARCH-01～03 约束、检查方法与已知限制 | [doc/architecture.md](../../doc/architecture.md)、[standards/architecture.yaml](../../standards/architecture.yaml)、core 仿真源码与 `script/simulation/`；适用 `setup/d1-foundation` @ `17d4ec9` | 2026-12-23 已核对；架构 Lint 入口待集成后补链 |

[团队共享知识库](../README.md)

[现行模块、依赖和数据流](../../doc/architecture.md) · [架构规则](../../standards/architecture.yaml) · [架构决策](../adr/README.md) · [电网领域知识](../domain/README.md) · [共享导航](../../AGENTS.md)
