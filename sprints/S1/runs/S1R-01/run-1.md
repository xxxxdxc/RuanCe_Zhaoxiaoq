# S1R-01 run 1 — 统一验收环境：3001→28180→宿主机内核单链固化与健康留守

任务: t_dc7fa202（S1R-01）｜执行: DevOps run 1（2026-12-28 12:53–13:10）｜模式: 组长指令四单链统一 + 审计 AUD-01/02/17 + SM 恢复增量（12:52 四点）

候选源: `feat/s1-008` @ `f903e4a1e33f2bad13575c39d369a48ff892f210`（S1-015 部署版，build_id=S1-015-B2，app 镜像 47a453d46fda / webconsole 镜像 dbc5d7ff9765）。本卡不重建镜像（S1R-05 边界）、不推送、不改部署脚本。

## 0. 起点（启动前状态，logs/before-snapshot.txt）

- Docker Desktop **完全停止**（引擎 npipe 不存在，WSL 发行版 docker-desktop/Ubuntu 均 Stopped）→ `docker desktop start`（官方命令）恢复，引擎 29.8.0。
- 20 容器全部 Exited：dev infra 8（含 **kafka-1-1 Exited(137) 45h**，任务书来源记 32h，以实测为准）+ demo infra 8 + 一次性 init×2 + 2 个旧 greenmail 测试容器（保持现状）。
- 28180/28195/3001/28200/28100 **全部无监听**；本机无任何 java 进程 → 归档暂停期后整条验收链处于停止状态，28195 无须执行停止动作（见 §2）。
- 会话污染第三例（skill 教训直接命中）：本 run 终端会话进入即携带 `MSYS_NO_PATHCONV=1` / `MSYS2_ARG_CONV_EXCL=*`，首次 `xinfra.sh up` 报 compose 路径畸变 `D:\d\lch\...`（引擎收到未转换 POSIX 路径）→ 显式 unset 后重试成功。处置已固化进本 run 全部启动命令。

## 1. 28180 实例与版本核验（任务 1）

**源身份**：独立 worktree `SConnect-D1-worktrees/s1015-candidate-src`，detached @ `f903e4a1e33f2bad13575c39d369a48ff892f210`（git rev-parse 实测），`git status --porcelain` 仅 1 项未跟踪 `deliverable/core/src/application/script/deploy/pids/simulation-kernel.pids`（内核 warm 残留，不属于源改动）。

**启动命令**（实际执行，未改仓库任何脚本）：

```bash
# 基础设施（幂等）
bash script/xinfra.sh --profile=dev up          # 8 容器 Started，全部 Healthy，cassandra-init exit 0
# 宿主机进程（无 --seed：既有库不清数据）
env -u INFRA_KAFKA_HOSTS -u INFRA_CASSANDRA_HOST -u INFRA_REDIS_HOST -u INFRA_ZOOKEEPER_HOST \
    -u INFRA_DB_HOST -u SPRING_DATASOURCE_URL -u SPRING_DATASOURCE_USERNAME -u SPRING_DATASOURCE_PASSWORD \
    -u ZOOKEEPER_URL -u CASSANDRA_URL \
  SIMULATION_PYTHON_EXECUTABLE='D:/lch/.../devops/.venv-sim/Scripts/python.exe' \
  SIMULATION_PYTHON_SCRIPT='D:/lch/.../s1015-candidate-src/script/simulation/simulate_worker.py' \
  bash script/xdev.sh up --skip-webconsole      # core / transport-http / transport-mqtt-1 / integration-executor
```

**进程身份**（jps + pid 文件 + netstat，logs/after-snapshot.txt）：

| 进程 | Windows PID（jps） | 端口 | 堆 |
|---|---|---|---|
| core `SconnectServerApplication` | 26180 | **28180** | -Xms1g -Xmx2g |
| transport-http `SconnectHttpTransportApplication` | 25004 | 28181 | 512m |
| transport-mqtt-1 `SconnectMqttTransportApplication` | 30940 | — | 512m |
| integration-executor `SconnectIntegrationExecutorApplication` | 3380 | — | 512m |

（mvn spring-boot:run Launcher JVM×4 为父进程；pid 文件于候选源 worktree `script/deploy/pids/`，4/4 alive。）

**内核 warm 实证**（logs/core.log，由 run.sh 重定向实况）：

```
13:02:58 SimulationService - Simulation kernel started: D:/.../devops/.venv-sim/Scripts/python.exe D:/.../s1015-candidate-src/script/simulation/simulate_worker.py
13:03:16 SimulationService - Simulation kernel warmed up (同上)
```

**API 预检 PASS**（`precheck_api.sh` → `api-precheck-dev.out`，2026-12-28 13:03）：T1 未登录 run 401 / T2 未登录 GET 401 / T7 tenant 登录 token 564 + run ieee9_wscc **HTTP 200 + converged=true + run_id=4f41327a(…) UUIDv4 + buses=9 + check bus 5**。

## 2. 非验收链处置（任务 2）

| 对象 | 实测 | 处置 |
|---|---|---|
| 28195（S1-017 开发分支 core） | 无监听；无 java 进程；developer worktree 残留 `core.pid=16367`、`core-28195.pid=16942` **均已死**（kill -0 no） | **已处于停运状态，优雅停止无对象**；镜像/分支未删未动；developer worktree 文件按 6.3.4 越界约束不触碰，残留 pid 文件如实记录 |
| 28200 / 28100 / 28280 | 无监听 | demo 链仅历史证据，未启动；demo 栈容器保持现状（全 Exited，未扩容未启停） |

单链固化确认（after-snapshot）：监听集 = {28180, 28181, 3001}，无任何非验收链端口。

## 3. dev Kafka 恢复（任务 3）

- `sconnect_dev-kafka-1-1` Exited(137)（45h）→ `xinfra.sh --profile=dev up` 重拉 → **Up**，三实例 kafka-1/2/3 全 Up（13:08 实测 Up 8 minutes；xinfra 等待阶段 kafka-1-1 Healthy）。
- 依赖说明：仿真核心路径 = core → Python 子进程（行协议），**不直接依赖 Kafka**；Kafka 承载 transports/executor/integration 事件面。本次恢复后 Kafka Up 且 T7/T8 仿真链实测通过——无需书面豁免；若 Kafka 后续退出，监控按 L1 处置（`docker start`，卷无损）。

## 4. 3001 前端（任务 4）

- **dist 来源（可追溯）**：候选源 worktree `deliverable/webconsole/src/apps/console/dist`，**751 文件**，时间戳 2026-12-26 01:09–01:41 = S1-015 B1 期构建窗口（run-1.md 记录「console dist 751 文件（B1 期 frozen 重建，锁文件零改动）进入 webconsole 镜像 dbc5d7ff9765 COPY 层」）。本次直接复用该产物，**未重新构建**（无新构建输入，不触发 6.5.3 失效规则）。SHA-256 全量清单 751 条：`dist-sha256-manifest.txt`（index.html `9f539d31…705a5`）。
- **服务方式**：`vite preview --port 3001 --strictPort --host 0.0.0.0`（同一 vite.config；**实测 preview 继承 server.proxy**）。后台会话运行，日志 `logs/webconsole-3001.out`。
- **端口依据**：deploy.env `D_WEBCONSOLE_PORT=28100` 为 dev profile 容器化默认，与组长指令四 WebConsole(3001) 冲突时**以指令为准**（SM ①「端口以实际部署记录为准」）；故 console 不经 `xdev.sh start_console`（其固定绑 28100），单独以 PORT=3001 启动，`VITE_XY_TARGET=http://localhost:28180`。
- **API 指向核验**：
  - `GET http://localhost:3001/` → 200，页面引用 `_app-config-4.4.0-7362080d.js`（与 dist 文件清单一致 = 本候选构建产物）；
  - `GET /api/noauth/setup/state` 经 3001 → `{"status":"READY"}` 200，与直连 28180 一致（代理转发实证）；
  - OAuth 路径 `/oauth2/authorization/…` 经 3001 与直连 28180 同码（转发一致）；
  - **完整链路经 3001**：登录（token 564）→ POST /api/simulation/run → 200 + converged + run_id=b8b361e2(…) UUIDv4 + buses 9 + bus 5（`logs/via-3001-run.json`、`logs/via-3001-check.out`）。

## 5. 资源预算与健康检查（任务 5）

- **WSL VM 7.369GiB**：dev infra 实测合计 ≈ **3.93GiB**（docker stats：cassandra 1.408G + kafka-3 1002M + kafka-2 768M + kafka-1 672M + zk 96M + pg 69M + mailpit 16M + redis 7M），VM 余量 ≈ 3.4GiB；宿主机 JVM 堆 core 2g + 三小进程各 512m + vite preview（node）。demo 栈全停未占 VM。宿主物理总量本 shell 无法直读（systeminfo 输出编码受限、psapi 结构取值不全）→ 以 commit **64.1%**（host_memory.py）+ S1-015 记录 commit limit 33.5GB 参照，如实注明测量局限。
- **健康检查**：t0 全绿（`health/t0-manual-check.txt`：28180 `{"status":"UP"}`、3001 200、kafka×3 Up）；30 分钟留守监控在岗（`health-monitor.sh`，后台会话 `proc_c0c7426c8097`，persist_on_release）→ `health/health-log.csv`（首轮 13:07:51 全绿）。恢复阶梯内建：L1 容器级 docker start（卷无损）→ L2 进程级 xdev.sh up（同源同配方幂等）→ L3 console 重拉（同 dist 同指参数）；**版本/实例永不自动变更**；连续 2 轮失败记 `ALERT-WITHDRAW` 提示操作方撤回待验收状态（SM ④）。

## 6. SM 恢复增量四点核对（2026-12-28 12:52）

| # | 要求 | 结果 |
|---|---|---|
| ① | 前端本次构建 dist、后端对应 JAR，接真实 Python 内核+Docker 依赖；优先核对 3001→28180，禁止混用 28200/28180 | ✅ §1/§4；后端=候选源 f903e4a 编译产物（spring-boot:run，target/ 为 S1-015 B2 期构建），前端=候选 B1 期 dist；单链端口核查通过 |
| ② | 验证干净安装与已有数据库升级，不清空现有数据 | 已有库升级路径=本次启动即既有 dev 库（S1-015 期初始化）+ 候选 core（installer 对既有库 skip 行为不变，S1-015 发现）+ 数据未清空（demo 账号登录成功即数据在证）；**干净安装未覆盖**（需新建库，超出本卡授权与「不清空现有数据」边界，属 QA 判据，移交） |
| ③ | 401 复现：同一实例正常登录后用后续请求复现，记录脱敏状态码与实例信息；未复现则保留待查 | 实例=dev-host-core(28180)@f903e4a；正常登录（token 564）后 25s 窗口连续 4 次后续请求**全部 200**（T8，api-precheck-dev.out）→ **401 未复现，保留待查**；不推断验收人操作错误 |
| ④ | 留守协议不变；服务停止/版本变化/实例切换立即撤回待验收状态 | 监控在岗（§5）；撤销协议见 §7 |

## 7. 留守与撤销协议（任务 6）

**留守**：验收窗口内环境持续可用（监控 + 恢复阶梯自动处置并记录）；SM/人工验收人可随时读 `health/health-log.csv` 判环境状态。

**撤销可验收状态**（验收结束或中止时执行）：
1. 停 3001：结束 vite preview（后台会话或 PID，端口 3001 释放）；
2. `bash script/xdev.sh down`（候选源 worktree；4 进程优雅停 + console 清理）；
3. 按需 `bash script/xinfra.sh --profile=dev down`（数据卷保留）；demo 栈保持现状；
4. 在本卡/看板登记撤销时间与执行者，待验收状态撤回（SM ④）。

**恢复（重新交接前必须复核）**：`docker desktop start` → `xinfra.sh --profile=dev up` → xdev 覆盖变量 `xdev.sh up --skip-webconsole` → 3001 relaunch → t0 健康检查全绿 + precheck 抽查，并对照本 run 记录核验版本未变（仍 f903e4a 链）。

## 8. 未覆盖项

0. 工作日志截断说明：`script/deploy/run.sh start` 按仓库既有设计以 `>` 覆盖写工作日志——本次启动使 S1-015 期现场工作日志（core.log 6.7GB 等）被覆盖，未删改任何归档证据（runs/*/logs 副本完好）。脚本未改动，行为如实记录。

1. 干净安装验证（新建库安装路径）——属 QA 判据，超出本卡授权（SM ② 部分）。
2. webconsole 镜像层内 dist 抽样比对（审批门拦截 `docker run --rm` 探针）——追溯链以 751 文件数 + B1 时间窗 + run-1.md COPY 层记录构成。
3. 验收窗口结束后的撤销动作——验收进行中，不在本 run 执行。
4. 宿主物理内存总量直读（工具受限，已以 commit 比率与既有记录替代并注明）。

## 9. 证据索引（sprints/S1/runs/S1R-01/）

| 文件 | 内容 |
|---|---|
| logs/before-snapshot.txt | 启动前环境快照（引擎停/20 容器 Exited/端口/进程/内存） |
| logs/after-snapshot.txt | 启动后快照（容器表/内存/端口/进程身份/单链固化核查） |
| logs/xdev-up.out | dev 四进程启动全程输出 |
| logs/core-keylines.out | core 运行关键行摘录（内核 warm×2 / Tomcat 28180 / Started / kafka collector 初始化）。现场全量日志位于候选源 worktree `script/deploy/logs/core.log`（本次 1.8M，不提交）；**run.sh 启动按设计以 `>` 重定向截断旧工作日志**（S1-015 期 6.7GB 工作日志被本次启动覆盖——其关键证据早已归档于 runs/S1-004、runs/S1-015 副本，工作日志非唯一证据源，如实记录） |
| precheck_api.sh + api-precheck-dev.out + api-precheck-run-response.json | API 预检 + 401 复现尝试（凭据经环境变量传入，文件与日志均无明文） |
| dist-sha256-manifest.txt | 候选 dist 751 文件 SHA-256 清单 |
| logs/webconsole-3001.out | 3001 vite preview 服务日志 |
| logs/via-3001-run.json + via-3001-check.out | 经 3001 的完整登录+仿真链证据 |
| host_memory.py | 宿主 commit 内存测量脚本（psapi） |
| health-monitor.sh + health/health-log.csv + health/t0-manual-check.txt | 留守监控 + 健康日志 |
| health/ + logs/recovery-xdev.out（预留） | 恢复阶梯动作记录位 |
