# 仿真计算内核

被 `SimulationService` 以子进程方式调用，用 pandapower 跑交流潮流。

## 文件

| 文件 | 用途 |
|---|---|
| `simulate.py` | 单次计算：stdin 读输入契约，stdout 写输出契约 |
| `simulate_worker.py` | 常驻内核：一次启动、循环处理，供后端复用（**后端实际调用的是这个**） |

## 依赖

```
pip install -r requirements.txt
```

版本由组员 2 锁定（`pandapower==3.5.6` 等），不要随意升级——潮流结果对求解器版本敏感。

## 后端配置

后端通过两个配置项定位内核（Spring 的 relaxed binding，可用环境变量覆盖）：

| 配置项 | 环境变量 | 默认值 |
|---|---|---|
| `simulation.python.executable` | `SIMULATION_PYTHON_EXECUTABLE` | `python` |
| `simulation.python.script` | `SIMULATION_PYTHON_SCRIPT` | `script/simulation/simulate_worker.py` |
| `simulation.python.read-timeout-seconds` | `SIMULATION_PYTHON_READ_TIMEOUT_SECONDS` | `60` |
| `simulation.python.startup-timeout-seconds` | `SIMULATION_PYTHON_STARTUP_TIMEOUT_SECONDS` | `180` |

**默认的 `python` 必须是一个装了 `requirements.txt` 依赖的解释器**，否则每次调用都会返回 500。生产/演示环境应显式指定虚拟环境的解释器路径：

```bash
export SIMULATION_PYTHON_EXECUTABLE="C:/path/to/venv/Scripts/python.exe"
```

脚本路径是相对路径，因此 core 的工作目录必须是仓库根（`D:\sconnect\RuanCe_Zhaoxiaoq`）。从别处启动时用绝对路径覆盖 `SIMULATION_PYTHON_SCRIPT`。

## 协议

行分隔 JSON，一问一答：

```
启动      -> stdout: {"ready": true}
请求      -> stdin : {"case_id":"ieee9_wscc","f_hz":60.0,...}
响应      <- stdout: {"case_id":"ieee9_wscc","converged":true,"check_node":{...}}
```

`stdout` 只输出 JSON；诊断信息一律写 `stderr`（后端已配置为继承，直接进 core 日志）。

## 两条硬约束

1. **频率必须来自契约的 `f_hz`，不能用任何默认值。** IEEE 9 节点是 60 Hz 系统；按 50 Hz 算，Bus 5 会从 336.5379 kV 降到 333.8632 kV，低于验收下限 334.86 kV，且**不会报任何错**。
2. **不收敛不等于服务故障。** 潮流不收敛返回 `converged=false` + `error`（页面显示"运行失败"）；内核崩溃/超时才抛异常（HTTP 5xx）。

## 算例文件

算例契约放在后端资源目录：`deliverable/core/src/application/src/main/resources/simulation/<caseId>.json`。
新增算例只需加一个同格式文件，代码不用改（`caseId` 只允许 `[a-z0-9_]+`）。
