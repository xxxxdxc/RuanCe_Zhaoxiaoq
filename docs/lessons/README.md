# 跨轮次经验

人工验收与质量度量负责人（团队共享知识库维护人）维护本索引。各角色在自己的知识目录和轮次记录写明观察与证据，经复核的经验可由维护人收录。独立主题页填写原轮次、触发条件、观察结果、复查方法、适用范围和限制。涉及制度或架构决策的提议循相应流程评审。

## 已收录经验

| 主题页 | 原轮次与来源 | 观察摘要 | 适用版本与状态 |
|---|---|---|---|
| [频率必须由输入契约显式传递（IEEE 9 节点）](explicit-frequency-ieee9.md) | 第一阶段人工预演与 GitHub Issue #2 复核；[simulate.py](../../script/simulation/simulate.py)、[test_simulate.py](../../script/simulation/test_simulate.py) | 同一份线路电容数据按 50 Hz 计算时 Bus 5 降到 333.8632 kV（低于 334.86 kV 验收下限），且不报错；60 Hz 为 336.5379 kV | `setup/d1-foundation` @ `17d4ec9`；2026-12-23 复核（已复核） |

[团队共享知识库](../README.md)

[复盘模板](../../templates/sprint/retrospective.md) · [SDP 知识归档](../../SDP.md#91-知识归档) · [角色入口](../../agents/README.md) · [共享导航](../../AGENTS.md)
