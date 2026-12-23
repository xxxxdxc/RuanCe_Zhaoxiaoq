# 仿真模块与架构边界

[角色知识入口](README.md)

## 适用场景

用于准备源码检查、梳理仿真调用路径和评审 D1 的设计边界。路径按准备分支基线 `17d4ec9349525c6afbe432a483a5b118e4ac60ce` 核对，正式评审需重新绑定实际 head、base 和规则版本。

## 可复用做法

- 以[模块映射](../../../standards/architecture.yaml)定位五个源码根，以[架构说明](../../../doc/architecture.md)核对允许依赖。Web 控制台通过 REST/WebSocket 访问 core，connectivity 和 productservices 依赖 core 契约，edgeruntime 依赖 core 与 connectivity 构件。
- 在现有源码中，[Web API 调用](../../../deliverable/webconsole/src/apps/console/src/api/console/simulation.ts)进入 [SimulationController](../../../deliverable/core/src/application/src/main/java/com/sconnect/server/controller/SimulationController.java)，控制器调 [SimulationService](../../../deliverable/core/src/application/src/main/java/com/sconnect/server/service/simulation/SimulationService.java)，该服务持有当前进程适配逻辑并启动 [Python worker](../../../script/simulation/simulate_worker.py)。检查新改动时保留这条边界；迁移适配入口时记录适用 ADR。

| 规则 | 应通过 | 应拒绝 | 复核输出 |
|---|---|---|---|
| ARCH-01 | 控制器依赖仿真服务，跨模块依赖符合架构说明。 | 仿真服务导入 Web 控制器，或 connectivity 直接访问主数据库。 | 路径、行号、源与目标依赖。 |
| ARCH-02 | 仅经批准的适配逻辑启动内核进程。 | 控制器或前端绕过适配层启动 Python 或直调内核脚本。 | 路径、行号、调用符号或脚本路径。 |
| ARCH-03 | 两个组件只依赖共享契约，依赖方向无环。 | 新增 `simulation → scenario → simulation` 等包、模块或文件依赖环。 | 组成环的依赖路径与位置。 |

## 来源

[规则定义](../../../standards/architecture.yaml) · [SDP §6.1.3](../../../SDP.md) · [ADR 索引](../../../docs/adr/README.md)

## 验证

用上表向 Developer 交付检查范围和正反例。源码检查接入前按规则人工复核，记录实际提交、规则编号、命中位置及结论。离线检查验证规则编号；源码与 CI 的拦截证据待 Developer 接入后补录。
