# 人工验收操作清单与环境检查（D1 准备）

维护角色　人工验收与质量度量负责人（团队共享知识库维护人）
适用版本　`setup/d1-foundation` @ `17d4ec9`（2026-12-23 核对）
状态　准备阶段清单与检查记录；**未执行正式验收，不签验收结论**；正式结论以指定人工验收人签署的飞书原单与受控记录为准。

## 1. 场景操作清单（待环境就绪后执行）

| 场景 | 前置条件 | 操作步骤 | 预期结果 | 记录点/证据 | 依据 |
|---|---|---|---|---|---|
| 授权 · 正常算例 | 仿真工程师账号（GENERIC 角色带 `SIMULATION:WRITE`）；同一候选构建已启动 | 1) 用仿真工程师登录；2) 打开仿真页面；3) 选择 `ieee9_wscc`；4) 点击运行；5) 查看 Bus 5 电压与单位 | 页面显示 Bus 5 ≈ **336.54 kV**、单位 **kV**；未舍入实测在 336.5379 kV 的 ±0.5%（334.86–338.22 kV）内；后端日志有本次运行记录（user、case、converged、node、voltage_kv、elapsed_ms） | 页面文本/截图；后端运行日志；候选构建标识（`head_sha`/`tested_sha`/`build_id`/`artifact_hash`） | [SimulationController.java](../../deliverable/core/src/application/src/main/java/com/sconnect/server/controller/SimulationController.java)、[quality.md](quality.md) |
| 未授权 · 普通账号 | 普通客户账号（无 `SIMULATION:WRITE`） | 1) 以普通账号登录；2) 尝试进入仿真页面或调用 `POST /api/simulation/run` | 拒绝：服务端返回 **403 / PERMISSION_DENIED**；页面/接口不可运行；不出现结果数值 | HTTP 状态与错误码、账号角色、时间（不记录密码/令牌） | SimulationController 的 `checkSimulationAccess`；[SDP 3.5 / 8.4](../../SDP.md) |
| 异常 · 参数错误与未知算例 | 已登录且有 `SIMULATION:WRITE` | 分别发送不合法请求体（如无请求体、非对象或语法错误的 JSON）、缺失/空白/非字符串 `case_id`、格式非法的标识，以及格式合法但不存在的算例 | 不合法请求体及参数错误返回 **400**；符合 `[a-z0-9_]+` 但不存在的算例返回 **404** | 脱敏请求体、HTTP 状态、响应和时间 | [控制器](../../deliverable/core/src/application/src/main/java/com/sconnect/server/controller/SimulationController.java)、[仿真服务](../../deliverable/core/src/application/src/main/java/com/sconnect/server/service/simulation/SimulationService.java) |
| 异常 · 未收敛与内核故障 | 已登录且有 `SIMULATION:WRITE`；具备受控故障样例或注入环境 | 分别触发求解未收敛及内核崩溃、超时或输出无法解析；记录页面与接口表现 | 未收敛返回 `converged=false` 和 `error`；内核故障进入服务异常路径（5xx，精确状态码及错误结构以冻结契约为准）；页面显示失败，不展示电压结果 | 脱敏请求、响应、内核日志及时间；无法触发时记录待验证，环境故障单列 | [内核协议](../../script/simulation/README.md)、[仿真服务](../../deliverable/core/src/application/src/main/java/com/sconnect/server/service/simulation/SimulationService.java) |
| 异常 · 接口鉴权 | 未登录；已登录且具备接口角色但无 `SIMULATION:WRITE` | 以两种身份分别使用有效请求体 `{"case_id":"ieee9_wscc"}` 调用 `POST /api/simulation/run` | 未登录返回 **401**；已登录无权限返回 **403**；均无计算结果 | HTTP 状态与时间 | SimulationController `@PreAuthorize` / `checkSimulationAccess` |
| 复验 · 退回后新构建 | 前次退回记录与缺陷；新候选构建（标识变化） | 1) 核对新候选的 `head_sha`/`base_sha`/`tested_sha`/`build_id`/`artifact_hash`；2) 在新构建重跑同一验收项 | 只对新候选出具新记录；旧结论失效；引用前次退回记录与缺陷 | 新记录编号、前次退回记录/缺陷引用、新候选标识 | [examples/README.md](examples/README.md)、[SDP 8.4](../../SDP.md) |

说明：以上为准备清单，**本次（2026-12-23）未执行**；执行后按 [quality.md](quality.md) 与验收单记录证据，不得以清单代替证据。

## 2. 独立启动已有版本：环境检查与漏写步骤（2026-12-23，李佳雨本机）

**结论**　未能按现有说明在本机独立启动已有版本；本次仅检查说明与环境，未签任何正式验收结论。以下记录供交付维护人（DevOps，廖晨皓）补齐，随后再复查。

| 检查项 | 依据 | 实际结果 | 状态 |
|---|---|---|---|
| 交付维护人的交付说明 | [agents/devops/runtime.md](../../agents/devops/runtime.md)、[templates/sprint/deployment.md](../../templates/sprint/deployment.md) | 两处仍为「待填写」；未给出统一集成提交、上一可用版本、测试账号准备方法、启动命令与恢复步骤 | **缺项（待 DevOps 补齐）** |
| 现有部署说明 | [README.md](../../README.md)、[doc/deployment.md](../../doc/deployment.md)、[script/deploy/up.ps1](../../script/deploy/up.ps1)、[smoke.ps1](../../script/deploy/smoke.ps1)、[down.ps1](../../script/deploy/down.ps1) | 有开发/容器两种层次、端口表与脚本入口；但未写验收机所需的具体版本与最少启动步骤 | 可参考，缺验收版“交付说明” |
| Docker 环境 | `docker info` | **Docker Desktop 已安装但守护进程未运行**：`failed to connect to the docker API at npipe:////./pipe/dockerDesktopLinuxEngine … cannot find the file specified`（版本/CPU/内存输出为空） | 未通过（需先启动 Docker Desktop） |
| 测试账号与配置 | [doc/deployment.md](../../doc/deployment.md)（`cp script/xaccount.example script/xaccount`） | `script/xaccount` 不存在（仅有 `script/xaccount.example`）；账号/密码需人工填写且不入库；未提供测试账号获取方式 | 未通过（待提供受控账号方式） |
| 构建/运行工具 | 仓库脚本与说明 | 本机：`java` 未找到、`mvn` 未找到、`pnpm` 未找到；`node v24.15.0`、`python 3.11.9`、`bash 5.2` 可用 | 缺项（若按容器部署可减少依赖，但仍需 Docker） |
| 离线检查工具 | [script/governance/check.ps1](../../script/governance/check.ps1) | 需要 PowerShell 7.4+（`#Requires -Version 7.4`）；本机仅 Windows PowerShell 5.1，无 `pwsh` | 未运行（待有 pwsh 7.4 的成员/CI 复核） |

**漏写步骤（按现有 [doc/deployment.md](../../doc/deployment.md) 走查发现的缺口）**

1. 「已有版本」没有写明具体版本标识：哪个提交/构建号/镜像摘要，以及「上一可用版本」是哪一个；无法确认应启动哪个版本。
2. 没有给出验收机的**最少启动步骤**：先执行哪条命令（`xinfra.sh up`、`xcontainers.sh up`、`xdev.sh up` 或 `up.ps1`）、需要哪些前置、预计耗时、如何确认健康检查通过；Windows 下 bash 脚本与 `up.ps1`/`compose.yml` 的关系未说明。
3. `script/xaccount` 由谁提供、测试账号（仿真工程师/普通客户）如何准备、密码如何受控交接，未写明。
4. 启动后的冒烟/健康检查命令与预期输出未列；上一可用版本的恢复/回滚具体命令与验证点未给出。
5. 非功能测试与验收所需的数据保存位置、清理方式未写明。

**后续责任角色**　DevOps（廖晨皓）在 `agents/devops/runtime.md`、`templates/sprint/deployment.md` 补交付说明与上一可用版本；补齐后在具备 Docker 与依赖的机器上由人工验收人复查并更新本页。
