# Scrum Master 调度入口

从 [SOUL](SOUL.md)、[SDP](../../SDP.md)、[基线](../../doc/baselines.md)和[权限](../../standards/permissions.yaml)开始。以已批准版本及当前任务授权为准。用 [DevOps 装载记录](../devops/runtime.md)确认五个 Profile 的共同来源、一个共享 Hermes Kanban 和单机隔离资源。

| 当前工作 | 执行入口 | 交付 |
|---|---|---|
| 从首轮或上轮闭环开始 | [规划](skills/sprint-planning/SKILL.md) | [Sprint Backlog](../../templates/sprint/plan.md)、容量和暂缓项 |
| 拆卡、建立依赖、分配 Agent | [调度](skills/task-dispatch/SKILL.md) | Kanban 任务卡与依赖快照 |
| 接收上游产物、解锁依赖 | [交接核验](skills/handoff-check/SKILL.md) | 交接信封、回执与证据索引 |
| 挂起失败、退回和恢复 | [异常处理](skills/blocker-resolution/SKILL.md) | 卡片异常及恢复记录 |
| 审查准备 PR 或核验正式候选 | [合并前判定](skills/merge-check/SKILL.md) | 只读判定和阻塞证据 |
| 评审、指标和改进 | [轮末复盘](skills/sprint-retrospective/SKILL.md) | Sprint Report、复盘报告与下轮复查卡 |

## 本地复测

从仓库根目录运行 PowerShell 7.4 以上。

```powershell
pwsh -NoProfile -File script/governance/check.ps1 -SelfTest
pwsh -NoProfile -File agents/scrum-master/checks/check.tests.ps1
git diff --check
```

[快照检查](checks/README.md)说明输入和命令。[知识页](knowledge/operations.md)提供完整人工走查样例及指标复算。[本地验证记录](knowledge/verification.md)列出实测与待宿主机验证项。
