# 人工参考值、复验与质量度量

轮次、输入版本、候选清单索引与验收记录编号　**准备阶段示例（合成数据，非真实轮次结论）**；适用骨架 `setup/d1-foundation` @ `17d4ec9`（2026-12-23 核对）；示例轮次 S1、候选与记录见 [examples/](examples/README.md)。真实轮次填写时替换为当轮编号、受控候选清单索引与验收记录编号。

## 独立参考值（固定参考算例、工具版本、输入、独立来源、单位、容差与舍入）

- **固定参考算例**：`ieee9_wscc`（IEEE 9 节点 WSCC），输入契约见 [算例文件](../../deliverable/core/src/application/src/main/resources/simulation/ieee9_wscc.json)（含 `f_hz: 60`、`check_bus_id: 5`）。
- **工具版本**：pandapower 3.5.6（[requirements.txt](../../script/simulation/requirements.txt) 锁定，Python 3.11.9）；独立对照实现 PYPOWER 5.1.21。
- **独立数据来源**：MATPOWER case9（IEEE 9-bus WSCC 标准算例；P. M. Anderson & A. A. Fouad《Power System Control and Stability》），经 PYPOWER 5.1.21 独立复算；详述见 [领域知识页](../../docs/domain/ieee9-wscc-bus5.md)。
- **单位**：kV（基准 345 kV）、p.u.、degree。
- **容差**：相对误差 `|实测值 − 参考值| ÷ 参考值 × 100% ≤ 0.5%`（示例；当轮以批准的验收依据为准）。
- **舍入**：先比较未舍入值，再核对页面显示；kV 存储 4 位小数、页面显示 2 位小数（336.5379 → 336.54 kV）；p.u. 6 位；相角 4 位。
- **频率前提**：仅 60 Hz；按 50 Hz 计算 Bus 5 为 333.8632 kV，低于 334.86 kV 下限且不报错。

| AC / TC | 参考来源及版本 | 独立推导或测量步骤 | 预期、单位和容差 | 证据索引 |
|---|---|---|---|---|
| AC02 / TC-02（编号按 SDP 附录 B 示例；真实轮次按当轮编号替换） | MATPOWER case9（IEEE 9-bus WSCC）；PYPOWER 5.1.21 独立复算；被测工具 pandapower 3.5.6（requirements.txt） | 1) 独立实现 PYPOWER 5.1.21 `runpf(case9())` 读取 Bus 5 的 `Vm` 与 `baseKV`：0.975472 p.u. × 345 kV = 336.5379 kV；2) 以算例契约为 stdin 运行 [simulate.py](../../script/simulation/simulate.py)（`f_hz=60`）复算；3) 不以页面输出反推答案 | Bus 5 = **336.5379 kV**（**0.975472 p.u.**）；单位 **kV**；容差 **±0.5%**（允许 334.86–338.22 kV）；页面 2 位小数显示 **336.54 kV**；先比较未舍入值；编号或单位错位即使误差合格也判失败 | [test_simulate.py](../../script/simulation/test_simulate.py)（`test_bus5_voltage_60hz`）；[算例文件](../../deliverable/core/src/application/src/main/resources/simulation/ieee9_wscc.json)；[领域知识页](../../docs/domain/ieee9-wscc-bus5.md)；2026-12-23 复算：simulate.py 60 Hz → 336.5379 kV，PYPOWER → 336.5379 kV |
| AC-F（频率前提；示例） | 同上；SDP 附录 B；[经验页](../../docs/lessons/explicit-frequency-ieee9.md) | 将输入契约 `f_hz` 改为 50.0 后运行 `simulate.py`（同一份线路电容数据） | 60 Hz 应为 336.5379 kV；按 50 Hz 得 333.8632 kV（低于 334.86 kV 下限，判失败）；频率必须来自契约 `f_hz`，不得依赖默认值 | [test_simulate.py](../../script/simulation/test_simulate.py)（`test_frequency_comes_from_contract`）；2026-12-23 实测 50 Hz → 333.8632 kV |

## 复验记录（样例）

| 原记录和缺陷 | 本次候选与版本变化 | 步骤、预期与实测 | 通过、退回或待验证 | 证据索引 |
|---|---|---|---|---|
| `record.returned.example.json`（`decision=returned`，缺陷 `DEF-EXAMPLE-001`：Bus 5 显示 335.10 kV 越界，合成样例） | 新候选 `candidate.changed.example.json`：`head_sha`、`tested_sha`、`build_id`（example-build-2）、`artifact_hash` 变更（其余同 `candidate.example.json`） | 在新候选重跑同一验收项：预期页面显示 336.54 kV（未舍入 336.5379 kV，±0.5%）；实测 336.54 kV（未舍入 336.5379 kV，相对误差 0.000%）；记录引用前次退回记录 `REC-EXAMPLE-002` 与缺陷 `DEF-EXAMPLE-001` | **通过（示例）**；复验记录 `record.reaccept.example.json`（`decision=passed`，`defects` 保留前次缺陷引用）；不得沿用旧结论 | [record.returned.example.json](examples/record.returned.example.json) · [record.reaccept.example.json](examples/record.reaccept.example.json) |

## 质量、测试能力与 Agent 协作指标（样例复算）

按 [SDP 8.3 和 8.4](../../SDP.md)复核，引用受控的看板事件和运行记录。交接按编号去重，缺失或倒序样本单列。净等待扣除交接区间内各排除时段的并集。计划内人工验收、复验和审批单列。以下为**合成样例数据**（`examples/metrics.sample.json`），不是真实运行记录；真实数据在联合测试后按同一口径填入。

| 指标 | 原样本、分子分母或计算过程 | 复算结果及缺项 |
|---|---|---|
| 交接退回率 | 有效交接编号 4 个（H-001…H-004；按任务、阶段、发送方、接收方、交付版本去重）；被退回唯一交接 2 个（H-001、H-003）；同版重试沿用原编号不重复计，修订后重新送达生成新编号 | 2 ÷ 4 × 100% = **50.0%**；未决样本 0（单列：无）。样例数据 |
| Agent 净等待中位数 | 有效净等待样本 4 个（分钟）：H-001 = 10（总等待 20 − 限流 8 − 环境阻塞 5 + 重叠 3）；H-002 = 15；H-003 = 15（总等待 40 − 人工验收 25）；H-004 = 40（总等待 60 − 限流 20）。排序 10, 15, 15, 40，偶数取中间两项均值 | (15 + 15) ÷ 2 = **15 分钟**（n=4）；缺失/倒序样本 0（单列：无）。样例数据 |
| Agent 最长净等待 | 同一组有效样本最大值 H-004 = 40 分钟：任务 T-104，交接方向 qa→developer，原因：等待实现 | **40 分钟**（任务 T-104，qa→developer）；样例数据 |
| 额外人工介入次数 | 介入事件 3 条：E-01 临时找回提交（计划外，计 1）；E-02 人工验收（计划内，单列不计）；E-03 权限审批（计划内，单列不计）。按事件编号去重 | **1 次**（E-01）；计划内人工验收 1 次、权限审批 1 次单列；样例数据 |
| 本轮质量评估及对照 | 样例：必选条件 9 项，通过 8、失败 1 → Q1 = 8/9 ≈ **88.9%**（未达全部通过，判退回）；未关闭阻塞缺陷 Q2 = 1；Q3 非功能结果缺失单列未测；测试能力对照（4 样例：正常 1 + 故障 3）：改进前检出 2/3、误报 0/1，改进后检出 3/3、误报 0/1 | Q1 88.9% → **退回**（不入正式增量）；Q2=1 → 阻断准入；Q3 未测（缺原始条件/日志，待验证）；检出率 66.7% → **100%**，误报率 0% → 0%。缺项：真实轮次样本尚未产生（12/24 联合测试后补）；非功能原始记录未执行 |

**未执行项**　真实轮次的看板事件、运行日志与飞书多维表格记录尚未产生（12/24 联合测试启动后填入）；本轮指标复算仅为口径与公式样例。飞书原单签署与正式验收结论不在准备阶段进行。
