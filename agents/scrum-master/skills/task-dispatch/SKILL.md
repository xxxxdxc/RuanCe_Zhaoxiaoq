---
name: task-dispatch
description: 从批准的 Sprint Backlog 拆解任务、建立依赖和分配 Agent，产出共享 Kanban 任务卡。
---

# 拆卡与分配 Agent

**触发与输入**　得到批准的 Sprint Backlog 或经批准的范围修订。读取 [SDP](../../../../SDP.md) 3.3、[权限](../../../../standards/permissions.yaml)、看板现状和 [DevOps 装载记录](../../../devops/runtime.md)。

1. 逐条拆出设计、环境、QA 测试、实现、架构评审、构建及独立复测任务。画出依赖顺序，消除循环和单机资源冲突；门槛证据由 [handoff-check](../handoff-check/SKILL.md) 核验。设计任务按目标、基线与范围启动；实现任务保留依赖，等有效 RED 独立复现。
2. 通过宿主机提供的 Hermes Kanban UI 或已核验工具，以轮次、PBI/AC、阶段、角色和精确输入版本查询。记录查重索引，把查到的匹配任务号录入 [dispatch 快照](../../checks/README.md)。一条匹配复用原卡，两条及以上暂停并核对实际执行卡；未确认查询完成、写入超时或查询不可用时，回读结果前暂停新增。
3. 依授权在同一个看板建卡并分配角色。卡含任务号、模式、PBI/AC、依赖、执行角色、允许路径与操作、输入版本、基线、工作目录、估时、资源窗口、端口/数据前缀、交付物和完成条件。再次读取以校验任务号、角色、依赖、范围、版本和状态。

**产物与恢复**　Kanban 任务卡为状态来源，在 `sprints/<Sprint>/plan.md` 留范围和依赖快照，在 `runs/<任务号>/<运行号>.md` 存查重、分配和回读结果。获批启用[交付接续](../../s1/README.md#交付接续候选)后，唤醒、漏投和重启共用原入口，复核最新完成事件、独立回读件、父卡与实际工作树，保留手动暂停。任务失败或重复卡未决时转 [blocker-resolution](../blocker-resolution/SKILL.md)，恢复后再次查询同一输入再决定操作。
