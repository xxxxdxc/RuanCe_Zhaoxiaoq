# S1-015 运行记录 — run 1（2026-12-26，构建候选并部署）

- Profile: devops ｜ 任务: t_994604ad（S1-015 构建候选版本并部署）
- 授权依据: SM 派单（父卡 S1-013 t_cf6063a5 完成后放行）；源=feat/s1-008-pbi001-pbi004-nine-node @ f903e4a1e33f2bad13575c39d369a48ff892f210（本地未推送）
- 候选边界: 不合并、不推送；版本锁=full SHA（见下）；demo 栈 D5 形态限制维持已知

## 版本锁与环境

| 项 | 值 |
|---|---|
| 候选 head / 待测 SHA | `f903e4a1e33f2bad13575c39d369a48ff892f210`（feat/s1-008-pbi001-pbi004-nine-node HEAD） |
| base | `185efeda5fbf2e2630b4aac1e62ce420a00a772a`（S1 基线；分支叠加 S1-007 修复 2c9b40a 为其祖先） |
| 取源方式 | 临时独立 worktree `D:\lch\desktop\study\computer\ruance\SConnect-D1-worktrees\s1015-candidate-src`（detached HEAD @ f903e4a1…，`git status --porcelain` 干净，developer 工作树零接触） |
| 工具链 | JDK 25.0.1 / Maven 3.9.14 / Node 22.19.0 / pnpm 11.16.0（packageManager pin）/ Docker 29.8.0 |
| 仿真内核 | Python 3.13.7 + pandapower 3.5.6（devops 工作区 `.venv-sim`，requirements.txt 锁定） |

## 环境修正（本机，全部为 ops 垫片，未改仓库文件）

1. **会话环境污染**: terminal 会话持久化了 `MSYS_NO_PATHCONV=1` / `MSYS2_ARG_CONV_EXCL=*`（run 8 已知问题），已显式 unset；docker/pnpm/corepack 路径转换恢复正常。
2. **mvn 损坏**: 本机 `mvn` sh 包装器损坏（`ClassNotFoundException: org.codehaus.plexus.classworlds.launcher.Launcher`）。处置: PATH 前置私有垫片（转发 mvn.cmd，仅翻译 `-f` 参数；复用 S1-013 配方，副本 `logs/tools-mvn-shim.txt`）。
3. **corepack shim 损坏**: `corepack` 解析出 `D:\d\programming\nodejs\...corepack.js` MODULE_NOT_FOUND（run 8 同款）。处置: 不经 corepack，`npm install --prefix <scratch> pnpm@11.16.0` 后以显式原生路径 `node <C:/...>/pnpm.cjs` 调用（垫片 `s1015-pnpm-shim/pnpm`），版本核验 `11.16.0`。

## 构建过程

### 尝试 1（失败，已存证 `build-core.out` / `build-core.out.aborted-package-run`）

- 命令形态: `mvn -Dmaven.gitcommitid.skip=true -DskipTests install`（core/connectivity/edgeruntime 逐模块）。
- core reactor 47/68 模块后，`edgequery`（Entity Data Query Service Application）的 `gradle-maven-plugin:invoke` 失败: Gradle 报 `The specified project directory '...\deliverable\core\src\packaging\java' does not exist`（deb/rpm 打包子构建，`packaging/` 目录不在本仓库树内）。connectivity / edgeruntime 成功（exit 0）。
- 定性: 非网络问题（Gradle 发行版当次已下载解压成功 `.ok`）、非代码缺陷 —— 首次尝试未走仓库文档的构建入口。

### 尝试 2（按文档入口，进行中→结果见下）

- 改用 `script/build-source.sh`（doc/build-from-source.md「One command」），等效 Maven 参数: `-Dmaven.test.skip=true -Dpkg.package.phase=none [-Dmaven.gitcommitid.skip=true 自动附加: .git 为文件]` —— `pkg.package.phase=none` 产出 `*-boot.jar` 并跳过 Gradle OS 打包（文档明示该形态「avoids downloading a Gradle distribution」）。
- pnpm install 以 `CI=true` 跳过 lefthook prepare hook（S1-014 记录的副作用规避）；锁文件 integrity 预检 1925/1925 通过（npmmirror，`logs/lockfile_integrity_npmmirror.json`），不使用 `--update-checksums`、不覆盖 registry。
- 结果: 见「构建产物」节。

## 构建产物（build_id=S1-015-B2，2026-12-26 13:15–13:16）

| 项 | 值 |
|---|---|
| 镜像 `sconnect/app:local` | ID `47a453d46fda`，manifest `sha256:47a453d46fda46ea2bf2846047939524ee21e3e817d230899eeac1cf1ae2ef67`，创建 2026-12-26 13:15:40+08:00，FROM `eclipse-temurin:25-jre@sha256:daac5882…`（--build-arg 显式 25-jre，D1 修复实证） |
| 镜像 `sconnect/webconsole:local` | ID `dbc5d7ff9765`，manifest `sha256:dbc5d7ff97658c04a5a080d3590cef55c1333ff46f608a4dbf70fe3e6334cd5d`，创建 2026-12-26 13:16:33+08:00，FROM `nginx:1.27-alpine@sha256:65645c7b…`（**D2 修复实证：webconsole 镜像首次构建成功**） |
| 构建命令 | `bash script/xcontainers.sh build`（候选分支修复后路径，构建输出可见；日志 `logs/xcontainers-build-rebuild.out`，SHA-256 `b2b9b200…89268`） |
| jar 来源链 | B1 构建（01:38 `build-source.out`）产出 25 个 boot jar；9 个服务 jar 的 SHA-256 于 13:12 复核与 `logs/boot-jars.txt`（boot-jars.txt 自身 SHA-256 `31967aaa…ddc2`）全部一致后进入镜像 COPY 层 |
| console dist | 751 文件（B1 期 frozen 重建，锁文件零改动），进入 webconsole 镜像 COPY 层 |

### 勘误（对恢复阶梯第③步前置检查的修正）

run-1.md 原记录假定三个旧镜像为基线产物；rmi 前经 `docker inspect` created 时间戳核实：app=2026-12-25T15:10Z、webconsole=15:35Z（本地 23:10/23:35）——实为 S1-008 开发者在其 worktree 以 f903e4a 源构建的候选期产物（webconsole 镜像只有 D2 修复后才能产出）。仍按 SM 批准阶梯执行 rmi + builder prune（释放 14.45GB 构建缓存）+ 重建，以本卡构建日志建立可审计来源链。

## 部署记录（2026-12-26 13:08–14:16）

### 恢复阶梯执行（按 SM 批准顺序）

1. **引擎确认**：`docker version` Server 29.8.0 应答（13:08）。
2. **清理**：`docker rmi 227abf62f434 b2eab2b7bfd3 3026da2c1fc7` + `docker builder prune -f`（13:13，释放 14.45GB，日志 `logs/cleanup-rmi-prune.out`）。
3. **重建镜像**：`xcontainers.sh build` exit 0（13:15–13:16，D1/D2 实证见上节）。
4. **infra**：`xinfra.sh --profile=containers up` + `--profile=dev up`（13:17–13:18，16 容器 Healthy；既有数据卷完整复用——vhdx 迁移后镜像与卷均存活，**"保留数据"成立**，cassandra `sconnect` keyspace 与 postgres `admin_settings` 均在）。
5. **demo 应用层**：见下方波折 → 最终 `xcontainers.sh up` exit 0（13:50，12 服务 Up，core healthy）。
6. **冒烟**：`xcontainers.sh smoke` **exit 0**（13:50:54，core/transport-http/webconsole/swagger 全 200，日志 `logs/demo-smoke2.out`）；webconsole 可访问性：`GET /healthz-web→200`、`GET /→200`、dist 资源 `→200`（端口 28200）。
7. **dev 实例**：`xdev.sh up --seed --skip-webconsole`（13:52 起，core 28180 / transport 28181 / transport-mqtt-1 / integration-executor；worktree 内 git-commitid 自动跳过 → **D4b 修复实证**，run 8 同路径曾全部失败）。
8. **API 预检**：PASS（见下节）。
9. **收尾拓扑**（=run 8 收尾形态）：demo infra 8 容器 Up、demo app 容器 down（内存纪律）、dev infra 8 容器 Up、dev 宿主机进程 4 个 Up + 仿真内核 warm。D5（demo 容器化 core 无 Python 不能仿真）维持已知，未做仿真。

### 途中波折（均如实存证）

- **第二次引擎事故（内存）**：13:19 首次 demo 全栈启动时 cassandra 被 **OOMKilled(137)**（两 infra 栈 ~5.8GiB + 12 JVM 同时启动超 WSL VM 7.369GiB 上限）→ DNS 条目消失 → core 回落 127.0.0.1 → executor/transport 连锁退出；13:39 后 docker API 500（宿主机 commit 30.6/33.5GB，91%）。处置：改分阶段启动（先停 dev infra）+ `wsl --shutdown` + `docker desktop start`（13:46–13:48，官方管理命令，无强杀）；之后 demo 阶段与 dev 阶段分离执行，冒烟一次通过。`sconnect/app:local` 等 12 个应用容器随 VM 重启清空后由 compose 重新拉起，数据卷无损。
- **部署链缺口（移交 SM/Developer）**：候选 edge 启动即查 `queue` 表，但 `sconnect_edge` 库 0 表——`ScEdgeInstallApplication`（edge schema 安装器）存在于代码但 xinfra/xcontainers/install.sh 全链路从不调用；基线 edge 不在启动期查 queue 所以 run 8 未暴露。**绕行（DevOps 记录在案，未改仓库脚本）**：宿主机以 edge 模块 classpath 直跑 `ScEdgeInstallApplication`（fresh install，data dir=core data 目录+edge dao sql/cql 叠层，仅写 sconnect_edge 库）→ 95 表落位含 `queue`。绕行配方与日志：`edge_install_bypass.sh`、`logs/edge-install.out`。
- **会话环境污染（第二例，扩展 run 8 的已知教训）**：13:32 一次 `source script/deploy/.generated/env/edge.env`（D4a 修复后的生成文件仍混入宿主会话键，如 ORIGINAL_PATH/HERMES_*）把容器风格 `INFRA_KAFKA_HOSTS=kafka-1:29092,…` 经 `set -a` 写进持久会话 → 14:00 dev core 展开出宿主机不可解析的 bootstrap 失败。处置：启动命令显式 `env -u` 全部容器风格键。诊断存证：`diag_kafka_env.sh` 输出（no-useprofile/with-useprofile 对照）。
- 核心进程需两个内核覆盖变量（run 8 配方复用）：`SIMULATION_PYTHON_EXECUTABLE`（devops 工作区 `.venv-sim` Python 3.13.7）+ `SIMULATION_PYTHON_SCRIPT`（候选源绝对 Windows 路径，属性 `simulation.python.script` 默认相对 cwd 解析，dev 宿主机进程 cwd=deliverable/core/src/application 故必须绝对化）。

## API 预检（PASS，2026-12-26 14:16，dev 实例 28180，宿主机内核）

`precheck_api.sh`（配方同 run 8 http_checks.sh；凭据为 SetupDataService 公开演示占位值）：

| 检查 | 结果 | 判定 |
|---|---|---|
| T1 未登录 POST /api/simulation/run | 401 | 通过 |
| T7 tenant@sconnect.org 登录 | token len 564 | 通过 |
| T7 POST /api/simulation/run `{"case_id":"ieee9_wscc"}` | **HTTP 200** | 通过 |
| `converged` | true | 通过 |
| **`run_id`** | `c702bf69-a6c3-433a-b5a3-5d2cc63b5092`，正则校验 **UUIDv4**（version=4，variant=89ab） | 通过（**PBI-001/004 r1 行为变化实证**；S1-004 run 8 响应无 run_id） |
| **`buses`** | **9 节点**，check_node bus 5 | 通过 |

响应全文存证 `api-precheck-run-response.json`（SHA-256 `b5ed770c…07d6e`）：Bus 5 = 336.5379 kV / 0.975472 p.u.，与 S1-004 run 8 基线及独立参考表完全一致（nine-node 物理结果保持，响应结构按 r1 扩展）；tool=pandapower 3.5.6、python=3.13.7、f_hz=60.0。

dev 冒烟：core 28180 `/actuator/health` 200；transport-http 28181 200（14:16 复测）。

## 残留观察（不阻塞本卡，移交记录）

1. `.generated/env/*.env`（D4 修复后）仍混入宿主会话键（HERMES_*、ORIGINAL_PATH、LOCALAPPDATA 等）——功能无损但构成上述会话污染源，建议 Developer 在 generate_env 收紧过滤名单。
2. core 两库（demo/dev）缺候选 dao 新增表 `device_profile_firmware`（installer "already initialised" 整体跳过所致；core 启动未触及该表，运行无碍）——正式修复应走 installer upgrade 路径，归 Developer/后续任务。
3. `sprints/S1/runs/S1-004/` 与 `sprints/S1/deployment.md` 在 devops 工作区长期未纳入版本控制（git 未跟踪）；本卡仅提交 S1-015 自身证据与 deployment.md 更新，S1-004 历史证据是否补提交由 SM 决定。


## Docker 引擎事故（2026-12-26 ~01:58–02:50，已于 13:46–13:48 解除）

- 首次 `xcontainers.sh build`（01:41）在 app 镜像 COPY 第 11–12 层处 Docker Desktop 引擎管道 500（层已缓存）；重试构建在传输 757 MB context 后 daemon EOF。
- **根因定位: C: 盘 100% 满（0 字节可用）**——Docker Desktop 数据盘 `C:\Users\lch\AppData\Local\Docker`（docker_data.vhdx 29.7 GB）无增长空间，daemon 一切写入即死。构建本身与镜像层缓存无损。
- 恢复阶梯（全部存证于本文件与终端记录）: `wsl --shutdown` ×2、`docker desktop restart` ×5（每次 context deadline exceeded——backend/GUI 8 个进程自 01:56 起挂死）、graceful CloseMainWindow 与 powershell 均被审批门拦截、`taskkill /F` 被审批门拦截（单查询模式无人审批）、`com.docker.service` 未运行、LxssManager 服务名无效、WSL 侧手动 dockerd 不可行（数据盘仅由 backend 编排挂载，distro 内 /var/lib/docker 为空——防止误建空数据店破坏卷数据）。
- 已处置: 清理用户 Temp 释放 **3.67 GB**（C: 现 5 GB 可用）；`pnpm store prune`、`uv cache prune`。
- 恢复条件（解卡后按序执行）: ① 人工退出 Docker Desktop（GUI Quit）或重启机器 ② `docker desktop start` 等引擎 29.8.0 ③ `docker rmi 227abf62f434 b2eab2b7bfd3 3026da2c1fc7`（旧 app/webconsole/local-base，腾 vhdx 内部空间）+ `docker builder prune -f` ④ 重跑 `bash script/xcontainers.sh build`（层已缓存，分钟级）⑤ 按 run-1.md「部署记录」节继续栈重建与预检。
- 候选产物已安全落盘（不依赖引擎）: 25 个 boot jar + SHA-256（`logs/boot-jars.txt`）、console dist 751 文件 24 MB（npmjs 源 frozen 重建、锁文件零改动）、内核参考 31/31（`logs/L1-pytest-reference.out`）、锁文件 integrity 1925/1925（`logs/lockfile_integrity_npmmirror.json`）。
- 解除记录: 组长人工退出挂死的 Docker Desktop 并清理 C 盘（余 31G），SM 将 Docker disk image location 迁至 E 盘（余 217G）；镜像与数据卷随 vhdx 迁移完整存活。恢复执行见「部署记录」节。

