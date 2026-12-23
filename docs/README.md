# 团队共享知识库

人工验收与质量度量负责人（团队共享知识库维护人）统一维护本目录下的索引、归档、来源版本、链接和过期标记。

## 四类共享资料索引

| 类别 | 索引 | 已收录主题页 | 来源与适用版本 | 核对日期与状态 |
|---|---|---|---|---|
| 电网领域 | [domain/README.md](domain/README.md) | [IEEE 9 节点（WSCC）算例与 Bus 5 电压](domain/ieee9-wscc-bus5.md) | [算例契约](../deliverable/core/src/application/src/main/resources/simulation/ieee9_wscc.json)、[仿真内核与算例入口](../script/simulation/README.md)、MATPOWER case9 / PYPOWER 5.1.21、pandapower 3.5.6；适用 `setup/d1-foundation` @ `17d4ec9` | 2026-12-23 已核对；新增算例或换版本时重核 |
| 架构知识 | [architecture/README.md](architecture/README.md) | [仿真计算链路与依赖边界](architecture/simulation-call-path.md) | [doc/architecture.md](../doc/architecture.md)、[standards/architecture.yaml](../standards/architecture.yaml)、core 仿真源码与 `script/simulation/`；适用 `setup/d1-foundation` @ `17d4ec9` | 2026-12-23 已核对；架构 Lint 入口待集成后补链 |
| 架构决策 | [adr/README.md](adr/README.md) | 暂无已编号 ADR 文件；索引保留 D1 提案 1 项（见 adr/README.md） | 提案来源：[docs/adr/README.md](adr/README.md)（2026-12-16 骨架）；适用 `setup/d1-foundation` @ `17d4ec9` | 提案（未批准）；编号与决策内容由 Architect 负责 |
| 跨轮次经验 | [lessons/README.md](lessons/README.md) | [频率必须由输入契约显式传递（IEEE 9 节点）](lessons/explicit-frequency-ieee9.md) | 第一阶段人工预演与 GitHub Issue #2 复核；[simulate.py](../script/simulation/simulate.py)、[test_simulate.py](../script/simulation/test_simulate.py)；适用 `setup/d1-foundation` @ `17d4ec9` | 2026-12-23 复核；仅适用于含线路电容的交流潮流算例 |

## 维护规则

- 各角色在自己的 `knowledge/` 目录填写知识页。在各自的 PR 中提供专业内容、来源版本和验证记录，涉及共享索引时在同一 PR 附上待收录链接，由共享知识库维护人更新索引。无需另收材料。
- 本目录只收录可追溯来源与适用版本的条目。索引表的“来源与适用版本”必须能回到具体文件、提交或外部标准版本；缺来源或缺版本的内容只作待确认项，不作为已验证结论。
- 技术判断有冲突时由原作者核实；架构决策内容仍由 Architect 负责。人工验收与质量度量负责人整理归档、合并重复条目、标注过期内容。
- 示例与模板（如 [templates/acceptance/quality.md](../templates/acceptance/quality.md) 中的样例数据、各索引里的“待填写/待确认”项）不作为已验证结论；过期条目在“状态”列标注“过期”并链接新版本。
- 适用版本变化（`setup/d1-foundation` 后续提交或新基线）时重新核对并更新“核对日期与状态”。
- 具体条款见 [SDP 9.1](../SDP.md) 与 [六人填写导航](../agents/README.md)。

[六人填写导航](../agents/README.md) · [人工验收与质量度量](../templates/acceptance/README.md) · [共享导航](../AGENTS.md)
