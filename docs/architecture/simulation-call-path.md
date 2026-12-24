# 仿真计算链路与依赖边界

来源与适用版本　[架构说明](../../doc/architecture.md) · [架构规则](../../standards/architecture.yaml) · [版本基线](../../doc/baselines.md) · 源码：SimulationController、SimulationService、webconsole 仿真视图、`script/simulation/` · 适用版本：`setup/d1-foundation` @ `17d4ec9`（2026-12-23 核对）

维护角色　人工验收与质量度量负责人（团队共享知识库维护人）维护本页索引。架构决策与规则由 Architect 负责；实现说明由 Developer、运行环境由 DevOps 核实；技术判断有冲突时由原作者核实。

## 模块与调用链

| 层 | 组件与文件 | 职责 | 出处 |
|---|---|---|---|
| 页面 | `deliverable/webconsole/src/apps/console/src/views/preview/simulation.vue`（`use-simulation.ts`、`api/console/simulation.ts`、`simulation-access.ts`） | 选择算例、发起运行、展示节点电压与单位 | [webconsole 目录](../../deliverable/webconsole/src/apps/console/src/views/preview/) |
| 接口 | `POST /api/simulation/run`（SimulationController） | 接收含字符串 `case_id` 的 JSON 对象；校验登录角色（`TENANT_ADMIN` / `CUSTOMER_USER`）与服务端权限 `SIMULATION:WRITE`（仿真工程师 GENERIC 角色）。未登录返回 401，合法请求无权限返回 403，授权请求的请求体或参数不合法返回 400，格式合法但不存在的算例返回 404。计算响应体为仿真契约原文，运行日志记录 user、case、converged、node、voltage_kv、elapsed_ms | [SimulationController.java](../../deliverable/core/src/application/src/main/java/com/sconnect/server/controller/SimulationController.java)、[验收清单](../../templates/acceptance/checklist.md) |
| 仿真服务 | SimulationService（core） | 从 classpath `simulation/<caseId>.json` 读取算例；通过长期运行的 Python 内核子进程（行分隔 JSON，stdin/stdout）执行计算；读超时 60s、启动超时 180s；内核 PID 落盘管理；替换内核只需重写该类 | [SimulationService.java](../../deliverable/core/src/application/src/main/java/com/sconnect/server/service/simulation/SimulationService.java)、[script/simulation/README.md](../../script/simulation/README.md) |
| 计算内核 | `script/simulation/simulate_worker.py`（常驻）、`script/simulation/simulate.py`（单次） | pandapower 交流潮流；频率取输入契约 `f_hz`；不收敛返回 `converged=false` + `error`，不输出伪造电压；stdout 只输出 JSON | [simulate.py](../../script/simulation/simulate.py)、[script/simulation/README.md](../../script/simulation/README.md) |
| 算例契约 | `deliverable/core/src/application/src/main/resources/simulation/ieee9_wscc.json` | 工具无关输入：`case_id`、`base_mva`、`f_hz`、`check_bus_id`、节点/线路/负荷/发电机 | [ieee9_wscc.json](../../deliverable/core/src/application/src/main/resources/simulation/ieee9_wscc.json)、[领域知识页](../domain/ieee9-wscc-bus5.md) |

## 依赖边界与架构约束

摘自 [standards/architecture.yaml](../../standards/architecture.yaml)（规则版本 version 1，状态 proposed）。模块归属：`core` → deliverable/core；`webconsole` → deliverable/webconsole；其余见 architecture.yaml。`core` 不依赖其他模块（[doc/architecture.md](../../doc/architecture.md)）。

| 规则 | 要求 | 违规示例 | 合规示例 |
|---|---|---|---|
| ARCH-01 | 模块依赖遵守 doc/architecture.md，仿真领域不得反向依赖 Web 控制器 | service.simulation 导入 controller | 控制器调用服务接口 |
| ARCH-02 | [已批准的 ADR-0003](../adr/README.md) 指定 `SimulationService.java` 为应用侧唯一的仿真内核启动入口 | 控制器直接启动 Python 计算进程 | 控制器仅调用仿真服务 |
| ARCH-03 | 不得引入新的包、模块或文件依赖环 | simulation → scenario → simulation | 两者只依赖共享契约 |

## 检查方法与已知限制

- 架构规则当前以 standards/architecture.yaml 的 `proposed` 版本为准，`enforcement` 为 `pending-source-analyzer`；可执行的架构 Lint 入口以 Developer 准备内容为准（本分支尚未包含，待集成后在此补链）。
- 验证方法：静态检查依赖方向与 ARCH-01～03 规则；`script/simulation/test_simulate.py` 覆盖计算契约与数值。
- 已知限制：本页为源码阅读整理，适用于 `setup/d1-foundation` @ `17d4ec9` 的现有骨架；运行环境、启动与恢复见 DevOps 交付说明与 [checklist.md](../../templates/acceptance/checklist.md)。
- 待确认项：接口契约或架构决策变化时，按 [docs/adr/README.md](../adr/README.md) 与 [SDP 9.4](../../SDP.md) 更新；本索引维护人不改技术决策内容。
