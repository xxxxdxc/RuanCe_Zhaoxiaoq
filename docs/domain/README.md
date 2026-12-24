# 电网仿真领域知识

人工验收与质量度量负责人（团队共享知识库维护人）维护本索引。主题页记录电网术语、算例条件、频率和单位、节点与量测对应关系，以及结果判读的适用范围。填写定义、来源与版本、验证方法和待确认项。

## 主题页

| 主题页 | 内容 | 来源与适用版本 | 状态 |
|---|---|---|---|
| [IEEE 9 节点（WSCC）算例与 Bus 5 电压](ieee9-wscc-bus5.md) | 算例条件、指定节点、单位/容差/舍入、独立参考值与复算方法 | [算例契约](../../deliverable/core/src/application/src/main/resources/simulation/ieee9_wscc.json)、[仿真内核与算例入口](../../script/simulation/README.md)、MATPOWER case9 / PYPOWER 5.1.21、pandapower 3.5.6；适用 `setup/d1-foundation` @ `17d4ec9` | 2026-12-23 已核对（来源可追溯） |

[团队共享知识库](../README.md)

[仿真内核与算例入口](../../script/simulation/README.md) · [独立参考值模板](../../templates/acceptance/quality.md) · [架构知识](../architecture/README.md) · [共享导航](../../AGENTS.md)
