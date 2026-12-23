# 仿真接口与算例口径

[角色知识入口](README.md)

## 已有接口

适用源码基线为 `d7691757bda68d0fe93fe6f47223e1297e90e830`。以下是源码能够确认的契约。

| 项目 | 当前口径 | 来源 |
|---|---|---|
| 入口与权限 | `POST /api/simulation/run` 接受 `{"case_id":"ieee9_wscc"}`。登录身份须符合控制器的角色检查，服务端还要求通用 `SIMULATION:WRITE` 权限。已登录、满足角色检查但无该权限的普通用户，在合法输入下被拒绝为 403。 | [SimulationController](../../../deliverable/core/src/application/src/main/java/com/sconnect/server/controller/SimulationController.java) |
| 节点编号 | `check_node.bus_id` 和 `buses[].id` 表示 IEEE 算例节点编号。默认算例用 1–9，Bus 5 按编号匹配。基线前端读取 `check_node`，全节点结果由内核返回。 | [计算内核](../../../script/simulation/simulate.py) · [Web API 解析](../../../deliverable/webconsole/src/apps/console/src/api/console/simulation.ts) |
| 单位与精度 | 算例 `f_hz=60`。内核电压 `voltage_kv` 按 kV 保留四位小数精度，`vm_pu` 为标幺值、保留六位；JSON 数值不要求补齐末尾零。当前页面对 Bus 5 展示两位小数，例如 336.5379 显示 336.54 kV。 | [算例输入](../../../deliverable/core/src/application/src/main/resources/simulation/ieee9_wscc.json) · [计算内核](../../../script/simulation/simulate.py) · [Bus 5 页面](../../../deliverable/webconsole/src/apps/console/src/views/preview/simulation.vue) |
| 失败与异常 | 缺失、空白、错误类型的 `case_id` 进入参数错误；未知算例走找不到资源分支。业务未收敛返回 `converged=false` 和 `error`；内核崩溃、超时和无法解析的输出走服务异常。验收断言应区分这些路径。 | [控制器](../../../deliverable/core/src/application/src/main/java/com/sconnect/server/controller/SimulationController.java) · [服务适配](../../../deliverable/core/src/application/src/main/java/com/sconnect/server/service/simulation/SimulationService.java) · [进程协议](../../../script/simulation/README.md) |

## 算例证据

李佳雨第一阶段第二版 60 Hz 交付包的 `outputs/run_log.txt` 记录了平台外的真实计算。pandapower 3.5.6 与 PYPOWER 5.1.21 对应 Bus 5 均为 **336.5379 kV（0.975472 p.u.）**。参考来源为同包 `outputs/reference_pypower.json`。交付包 SHA-256 为 `a6da126391bf1c38396413c77cd462991c80cf62eb28b5efaa36c86d8ced0464`，可用于定位版本。原始包留在团队受控材料中。

该数值可作为 [D1 离线演练](requirements-traceability.md) 的固定输入。正式 QA 判据由 QA 与人工验收负责人核对参考包版本、未舍入参考值和容差后确认。本次角色准备只记录源码核对、已有算例证据和本地样例结果。
