# IEEE 9 节点（WSCC）算例与 Bus 5 电压

来源与适用版本　[算例契约](../../deliverable/core/src/application/src/main/resources/simulation/ieee9_wscc.json) · [仿真内核与算例入口](../../script/simulation/README.md) · [仿真单元测试](../../script/simulation/test_simulate.py) · 外部来源：MATPOWER case9（IEEE 9-bus WSCC 标准算例；P. M. Anderson & A. A. Fouad《Power System Control and Stability》）· 独立复算：PYPOWER 5.1.21 · 被测工具：pandapower 3.5.6（[requirements.txt](../../script/simulation/requirements.txt) 锁定）· 适用版本：`setup/d1-foundation` @ `17d4ec9`（2026-12-23 核对）

维护角色　人工验收与质量度量负责人（团队共享知识库维护人）维护本页。算例与判据的技术内容由仿真维护人、QA 核实；技术判断有冲突时由原作者核实。

## 算例条件

| 项 | 值 | 来源 |
|---|---|---|
| 算例标识 `case_id` | `ieee9_wscc` | [算例契约](../../deliverable/core/src/application/src/main/resources/simulation/ieee9_wscc.json) |
| 节点数 / 基准电压 | 9 节点 / 345 kV | 同上 |
| 基准容量 `base_mva` | 100 MVA | 同上 |
| 系统频率 `f_hz` | **60 Hz**（必须由输入契约显式传递，不得依赖工具默认值） | 同上；[经验页](../lessons/explicit-frequency-ieee9.md) |
| 平衡节点 | Bus 1（slack，vm 1.0 p.u.，va 0°） | 同上 |
| PV 发电机 | Bus 2：163 MW，vm 1.0 p.u.；Bus 3：85 MW，vm 1.0 p.u. | 同上 |
| 负荷 | Bus 5：90 MW + j30 MVar；Bus 7：100 MW + j35 MVar；Bus 9：125 MW + j50 MVar | 同上 |
| 支路 | 9 条（含线路充电电容 `c_nf_per_km`） | 同上 |
| 指定检查节点 `check_bus_id` | **Bus 5** | 同上 |

## 参考值与单位（60 Hz）

独立参考值来自 MATPOWER case9 / PYPOWER 5.1.21 复算，与被测工具 pandapower 3.5.6 经 [simulate.py](../../script/simulation/simulate.py) 的结果一致。

| 量 | 参考值 | 单位 | 说明 |
|---|---|---|---|
| Bus 5 电压（有名值） | **336.5379 kV** | kV | 基准电压 345 kV；存储/比较用未舍入值 |
| Bus 5 电压（标幺值） | **0.975472 p.u.** | p.u. | 6 位小数（输出契约） |
| Bus 5 相角 | −4.0173° | degree | 4 位小数（输出契约） |
| 全网节点电压（kV） | Bus1 345.0000；Bus2 345.0000；Bus3 345.0000；Bus4 340.5174；**Bus5 336.5379**；Bus6 346.1645；Bus7 340.0475；Bus8 343.6839；Bus9 330.3793 | kV | 便于编号与数值对应核查 |

**容差（验收判据示例，按当轮批准的验收依据执行）**　相对误差 `|实测值 − 参考值| ÷ 参考值 × 100% ≤ 0.5%`。
- 以 kV 计：±0.5% × 336.5379 kV ≈ ±1.68 kV，允许区间 **334.86–338.22 kV**。
- 以 p.u. 计：允许区间 **0.9706–0.9803**。
- 判定顺序：先比较未舍入值，再核对页面显示；编号或单位不符，即使误差合格也判失败（SDP 附录 B）。
- 页面显示：kV 保留 2 位小数（336.5379 → 显示 **336.54 kV**）；p.u. 若显示保留 4 位（0.9755）。
- 频率前提：上述参考值仅适用于 **60 Hz**；按 50 Hz 计算 Bus 5 为 333.8632 kV，低于 334.86 kV 下限，且不会报错。

## 独立复算方法（保留，不用待测页面输出反推）

1. **独立来源**：运行 MATPOWER case9 的独立实现 PYPOWER 5.1.21：`runpf(case9())`，读取 Bus 5（1-based 编号）的 `Vm` 与 `baseKV`：`Vm = 0.975472 p.u.`，`Vm × 345 kV = 336.5379 kV`。
2. **被测工具复算**：以 [算例契约](../../deliverable/core/src/application/src/main/resources/simulation/ieee9_wscc.json) 为 stdin 运行 [simulate.py](../../script/simulation/simulate.py)，在 `f_hz=60` 下应返回 `check_node = {bus_id: 5, voltage_kv: 336.5379, vm_pu: 0.975472, unit: "kV"}`；2026-12-23 本机实测结果一致。
3. **回归护栏**：[test_simulate.py](../../script/simulation/test_simulate.py) 中 `test_bus5_voltage_60hz` 锁定 336.5379 kV；`test_frequency_comes_from_contract` 验证 50 Hz 时结果变为 333.8632 kV（防止使用默认频率）。
4. **独立于页面**：不以页面或接口输出反推正确答案；页面只用于核对显示与单位。

## 适用范围与限制

- 仅适用于本页锁定的 `ieee9_wscc` 算例、Bus 5 节点、60 Hz 与给定容差；换算法例、换节点或换频率须重新登记参考值与来源。
- 0.5% 为示例容差，实际轮次以当轮批准的验收条件为准；数值合格不等于通过，编号、单位、权限与异常处理还须按验收清单核对。
- 本页是准备阶段的领域知识整理，不是任何轮次的验收结论。
- 待确认项：新增算例或节点的领域知识，由仿真维护人或 QA 提供来源与版本后，由本索引维护人登记；技术判断有冲突时由原作者核实。
