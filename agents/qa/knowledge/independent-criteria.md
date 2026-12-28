# 独立判据、版本与阈值

[角色知识入口](README.md)

## 适用场景

- 适用版本：`setup/d1-foundation @ 17d4ec9` 之后的准备分支与 S1 轮次；固定算例 IEEE 9 节点 WSCC `ieee9_wscc`（`f_hz=60.0`、`check_bus_id=5`）。
- 被测实现：仿真内核 pandapower 3.5.6（Python 3.11.9，`script/simulation/requirements.txt`）；不得用被测实现或页面输出反推预期。
- 独立参考：PYPOWER 5.1.21 对同一算例 60 Hz 独立复算的 9 个节点电压值；受控参考包 `reference_pypower.json`（第二版 60 Hz）sha256 `eb234a14c66b32a5bfcaed893a6b7e94ccf9a3040b541f52ff03cf56469929d7`，不入公开仓库，按版本与摘要引用。
- 限制：结论只在 60 Hz 下成立；50 Hz 只作频率契约反例（Bus 5 = 333.8632 kV，低于 334.86 kV 下限，证明频率必须取自契约而非默认值）。参考数据版本变化后原结论失效，须重新验证。
- 待确认：可选列（额定电压/标幺值，SC28）未实施不判 P0 失败；内核异常/超时/坏输出的精确 HTTP 码与错误结构尚未冻结（业务层按「不得返回坏成功」判定）。

## 可复用做法

**固定判据（S1-02/S1-03 冻结口径）**

| 项 | 判据 |
|---|---|
| 单位与字段 | kV（基准 345 kV）、p.u.、degree；`check_node.bus_id = 5`、`unit = kV`；`buses` 行没有 `unit` 是合法既有结构，若出现必须为 `kV` |
| 参考值（4 位小数） | Bus 1–9 = 345.0000, 345.0000, 345.0000, 340.5174, 336.5379, 346.1645, 340.0475, 343.6839, 330.3793 kV；Bus 5 = 0.975472 p.u. |
| 页面显示（2 位 half-up） | 345.00, 345.00, 345.00, 340.52, 336.54, 346.16, 340.05, 343.68, 330.38；336.5350 → 336.54，不截断、不丢尾零 |
| 容差 | 逐节点 `|实测 − 参考| ÷ 参考 × 100% ≤ 0.5%`；单节点越界即失败，不得用平均抵消（Bus 5 允许 334.86–338.22 kV）；刚超过 0.5% 的边界值必须被拒 |
| 稳定性 | 连续 5 次真实运行均成功、不追加结果，每节点电压极差 ≤ 0.000001 kV |
| 映射 | 按 `id` 识别不按数组下标；9 个节点各出现一次且为有限正数；编号或单位错位即使误差合格也判失败 |
| 成功语义 | `case_id === 'ieee9_wscc'`、`f_hz === 60`、`converged === true`，`check_node` 与 `buses` 中 Bus 5 一致；坏响应/未收敛不得进入成功态；失败重跑清空旧结果 |
| 权限与状态码 | 未登录 401；无权限 403；未知算例 404；参数缺失/越界 400；直接调用接口同样经服务端校验 |

**层次与真实/模拟边界**：内核 pytest 直接调用真实 `simulate.py`；真实 API 集成 `simulation-nine-node-api.test.mjs` 打真实后端；E2E 仅 `SC29/SC01` 走真实后端，其余用 `page.route` 固定响应（模拟，只证明界面/解析边界，不充当计算正确性证据），用例内标注「模拟」。

**判据版本化**：阈值、参考值与舍入规则在测试运行前写入测试计划与测试提交；判据常量、算例摘要、参考包摘要随冻结清单的 `reference_version` 记录；阈值调整必须由 QA 发布新修订并保留原版，Developer 不得放宽冻结断言。

## 来源

- 制度：[SDP.md](../../../SDP.md) 5.1、5.2、5.5 与附录 B（九节点展示演练）
- 独立参考与领域知识：[quality.md](../../../templates/acceptance/quality.md)、[docs/domain/README.md](../../../docs/domain/README.md)；共享知识库领域页 `ieee9-wscc-bus5.md` 见准备分支 `prep/acceptance-lijiayu`（[dab7760](https://github.com/xxxxdxc/RuanCe_Zhaoxiaoq/blob/dab776086c47a91737a00792288d937be1caccb3/docs/domain/ieee9-wscc-bus5.md)，待合入）
- 测试提交 `b9773b1`（[commit](https://github.com/xxxxdxc/RuanCe_Zhaoxiaoq/commit/b9773b1ffcb60d9478e2bfc4129bb6963b265260)）：[test_nine_node_reference.py](https://github.com/xxxxdxc/RuanCe_Zhaoxiaoq/blob/b9773b1ffcb60d9478e2bfc4129bb6963b265260/script/simulation/test_nine_node_reference.py)（内核参考/判定器）、[simulation-nine-node-api.test.mjs](https://github.com/xxxxdxc/RuanCe_Zhaoxiaoq/blob/b9773b1ffcb60d9478e2bfc4129bb6963b265260/script/test/simulation-nine-node-api.test.mjs)（真实 API）、[simulation-nine-node.test.mjs](https://github.com/xxxxdxc/RuanCe_Zhaoxiaoq/blob/b9773b1ffcb60d9478e2bfc4129bb6963b265260/script/test/simulation-nine-node.test.mjs)（数据/状态）、[simulation-nine-node.e2e.mjs](https://github.com/xxxxdxc/RuanCe_Zhaoxiaoq/blob/b9773b1ffcb60d9478e2bfc4129bb6963b265260/script/test/ui/simulation-nine-node.e2e.mjs)（E2E）、[SimulationServiceContractTest.java](https://github.com/xxxxdxc/RuanCe_Zhaoxiaoq/blob/b9773b1ffcb60d9478e2bfc4129bb6963b265260/deliverable/core/src/application/src/test/java/com/sconnect/server/service/simulation/SimulationServiceContractTest.java)（Java 契约）
- 固定算例：[ieee9_wscc.json](../../../deliverable/core/src/application/src/main/resources/simulation/ieee9_wscc.json)（sha256 `a95ab080fff82eeca71ec67005f9497cad9b78f2756b5d4d57bd01fdd6450cb6`）
- 冻结清单：[s1-03-nine-node.freeze.json](../examples/freeze/s1-03-nine-node.freeze.json)

## 验证

2026-12-23 在 `test/s1-03-nine-node`（`b9773b1`）检出工作区实际运行（Python 3.11.9 + pandapower 3.5.6；Node v22.19.0）：

- `python -m pytest script/simulation/test_nine_node_reference.py --collect-only -q` → 16 个 node id（`test_default_case_is_fixed_60hz_bus5`、`test_each_bus_voltage_within_tolerance_of_reference[1..9]`、`test_buses_have_unique_ids_and_positive_voltage`、`test_check_node_is_bus5_of_same_run`、`test_output_is_strict_json_without_nan_or_infinity`、`test_tolerance_boundary_rejects_just_over_half_percent`、`test_one_node_over_limit_cannot_be_averaged_away`、`test_swapped_node_values_fail_by_id_not_by_position`）；
- `node --experimental-vm-modules --test --test-reporter=tap script/test/simulation-nine-node.test.mjs` → 12 项：9 `not ok` / 3 `ok`（既有语义作回归保护），失败断言原文 `成功结果必须包含 buses 数组`；
- `python -m pytest script/simulation/test_simulate.py -q` → `15 passed`；`node --experimental-vm-modules --test script/test/simulation-ui.test.mjs` → 29 passed（既有前端回归）；
- **未在本次重跑**：S1-03 记录的内核 `31 passed`（既有 15 + 参考 16）、真实 API `5 passed`、Java 既有 6+2、静态契约 10/6/7，沿用 2026-12-15 基线日志；真实页面人工项（USER-B 403、切换账号、五次运行截图与耗时、日志关联、SC25/SC30）仍未测，不得记为通过；单机 Docker 非功能条件 2026-12-24 已与 DevOps 确认并锁定（见 [regression-and-nonfunctional.md](regression-and-nonfunctional.md)），尚未执行。
