# 频率必须由输入契约显式传递（IEEE 9 节点算例）

原轮次　第一阶段人工预演与复核（GitHub Issue #2，2026-12-06）；D1 准备阶段沿用同一算例契约与单元测试（2026-12-23 核对）

来源与适用版本　[script/simulation/README.md](../../script/simulation/README.md)、[simulate.py](../../script/simulation/simulate.py)、[test_simulate.py](../../script/simulation/test_simulate.py)；适用 `setup/d1-foundation` @ `17d4ec9`（[算例契约](../../deliverable/core/src/application/src/main/resources/simulation/ieee9_wscc.json)）

状态　已复核（2026-12-23 独立复算：pandapower 3.5.6 与 PYPOWER 5.1.21）

## 触发条件

使用含线路充电电容 `c_nf_per_km` 的电网算例做交流潮流，输入契约需要给出系统频率。本算例为 IEEE 9 节点（WSCC）60 Hz 系统。

## 观察结果

- 60 Hz 时 Bus 5 = **336.5379 kV**（0.975472 p.u.）；
- 同一份线路电容数据按 **50 Hz** 计算，Bus 5 = **333.8632 kV**，低于本轮验收下限 334.86 kV，且**不会报任何错**；
- 原因：线路并联电纳 `b = 2πf·C` 随频率变化，`c_nf_per_km` 是物理电容而非电纳；
- 结论：频率必须来自输入契约 `f_hz`，不得依赖工具默认值（不同库默认 50 或 60 Hz 不一）。

## 复查方法

1. 经 [simulate.py](../../script/simulation/simulate.py) 运行 [算例契约](../../deliverable/core/src/application/src/main/resources/simulation/ieee9_wscc.json)，`f_hz=60` 时 `check_node.voltage_kv = 336.5379`；把 `f_hz` 改为 `50` 后应为 `333.8632`。
2. 独立实现 PYPOWER 5.1.21 `runpf(case9())` 复算 Bus 5 = 0.975472 p.u. × 345 kV = 336.5379 kV（与工具无关）。
3. 运行 [test_simulate.py](../../script/simulation/test_simulate.py) 的 `test_bus5_voltage_60hz` 与 `test_frequency_comes_from_contract` 两条护栏。
4. 判定按 SDP 附录 B 的相对误差公式，不用页面输出反推。

## 适用范围与限制

- 适用于含线路电容的交流潮流算例的输入契约与接口设计：频率必须显式传递并在输出中回显/可核对。
- 不替代每轮验收判据；0.5% 容差为示例，以当轮批准的验收依据为准。
- 其他工具或新增算例须重新复核后才能收录到共享知识库。

## 待确认项

真实轮次（12 月 24 日联合测试后）若新增其他算例或频率，需由仿真维护人或 QA 提供来源与版本后更新本页。
