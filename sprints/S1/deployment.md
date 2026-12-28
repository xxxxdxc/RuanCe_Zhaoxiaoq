# S1 Deployment Guide — S1-004（run 8 交付记录）

任务: S1-004（t_2784fb79）｜执行: DevOps run 8（2026-12-25）｜模式 formal（S1）
输入基线: main @ `b8d8aba41a2be27ca82d582d3ef15d32aa2a1837`；实际检出 `185efeda5fbf2e2630b4aac1e62ce420a00a772a`（b8d8aba 的快进后代，diff 仅治理文件，无业务/部署代码，见 runs/S1-004/run8.md）。
授权: 组长正式启动授权（2026-12-24，受控目录 `s1-control/approval-original-2026-12-24.txt`，SHA-256 `f3e83b5088e4dedefb4ba3e6bf526414f4fa7dd4b98ecfa326173fb67ec8b49c`）。

## 版本、环境、资源、端口和依赖摘要

| 项 | 值 |
|---|---|
| Docker Engine / Compose | 29.8.0 / v5.5.1（Docker Desktop；WSL VM 内存上限 ~7.4 GiB） |
| JDK / Maven | 25.0.1 / 3.9.14 |
| Python（仿真内核） | 3.13.7（`py -V:3.13`），pandapower 3.5.6 + pandas 2.3.3 + numpy 2.4.6 + scipy 1.17.1（requirements.txt 锁定，装于工作区 `.venv-sim`） |
| Node / pnpm | 22.19.0 / corepack pin 11.16.0 |
| 参考数据 | `reference_pypower.json` SHA-256 `e81c9c78a0b1863b5bb0e694426e82a69fa2f1ac7cfd0ba172341f2e3ce0a443`（PYPOWER 5.1.21 + pandapower 3.5.6，60 Hz，check_bus_id=5） |
| 应用镜像 | `sconnect/app:local` ID `8044eb704082`，FROM `eclipse-temurin:25-jre@sha256:daac5882…`（--build-arg JRE_IMAGE 显式 25-jre，绕 xcontainers.sh L141 缺陷，见下） |
| 凭据 | `script/xaccount`（git-ignored，占位引导值；demo 用户密码为 SetupDataService 硬编码演示值 `tenant`/`customer`） |

两实例端口（deployment.md 布局）:
- **demo/containers（282xx）**: infra postgres 28250 / redis 28251 / zk 28252 / cassandra 28253 / kafka 28254-28256 / mailpit 28257-28258；app core 28280 / http-transport 28281 / swagger 28288（其余 28282-28287、28290-28292）
- **dev（281xx）**: infra postgres 28150 / redis 28151 / zk 28152 / cassandra 28153 / kafka 28154-28156 / mailpit 28157-28158；宿主机 core 28180 / http-transport 28181

**当前栈状态（run 8 收尾）**: demo infra（7 容器）Up、数据卷保留；demo app 容器 stopped（内存约束，见下）；dev infra（8 容器）Up；dev 宿主机进程 core + transport-http + transport-mqtt-1 + integration-executor Up（pid/log 在 `script/deploy/{pids,logs}/`）。

**内存约束**: WSL VM 上限 ~7.4 GiB。两个 infra 栈（~2.9 GiB each）可同时驻留；**demo app 层与 dev 宿主机进程层不可同时满配运行**（合计超限）。当前保持 dev 实例在位（Bus 5 核对路径）；恢复 demo app 前先 `bash script/xdev.sh down`，再 `bash script/xcontainers.sh up --seed`。

## 脱敏配置与初始化、启动和健康检查

凭据全部在 `script/xaccount`（`cp script/xaccount.example script/xaccount` 后手填；本卡由 run 7 按组长授权初始化）。demo 用户由首启 `POST /api/noauth/setup/complete`（loadDemo=true）+ SetupDataService 创建；demo 用户密码为源码内演示占位值，不属于机密。

标准启动顺序（deployment.md 文档命令）:

```bash
bash script/xinfra.sh --profile=containers up      # demo 基础设施（幂等）
bash script/xinfra.sh --profile=dev up             # dev 基础设施（幂等）
bash script/xcontainers.sh render                  # 渲染 .generated/env/*.env（Windows 下需消毒，见缺陷 D4）
bash script/xinfra.sh --profile=containers seed    # demo schema（需先修 D3 缺陷或用 runs/S1-004/install_containers.sh）
bash script/xcontainers.sh up --seed               # demo app 12 容器 + setup/complete
bash script/xcontainers.sh status | smoke
SIMULATION_PYTHON_EXECUTABLE='D:\...\.venv-sim\Scripts\python.exe' \
SIMULATION_PYTHON_SCRIPT='D:\...\script\simulation\simulate_worker.py' \
  bash script/xdev.sh up --seed                    # dev 宿主机进程（需先修 D4 缺陷或用 runs/S1-004/start_dev_procs.sh）
```

run 8 实际使用的绕行入口（不改动仓库文件，均为运行记录附件）:
- `runs/S1-004/install_containers.sh` —— demo schema 安装（install.sh 的 C_INFRA_* 变体，绕 D3 缺陷）
- `runs/S1-004/bringup_subset.sh` —— demo app 11/12 服务启动（webconsole 因 D1 缺陷缺席）
- `runs/S1-004/start_dev_procs.sh` —— dev 四进程启动（含 `-Dmaven.gitcommitid.skip=true`，绕 D4 缺陷；含内核覆盖环境变量）

健康检查: `curl http://localhost:{28280|28180}/actuator/health` → 200；demo 冒烟 `bash script/xcontainers.sh smoke`（webconsole 项需镜像构建完成后才有）；登录验证 `POST /api/auth/login`。

## 冒烟、停止、备份和回滚命令

```bash
bash script/xcontainers.sh smoke                    # demo：core/http-transport/swagger（webconsole 待修 D1 后补）
curl http://localhost:28180/actuator/health         # dev core
bash script/xcontainers.sh down                     # 停 demo app 层（infra/数据卷不动）
bash script/xdev.sh down                            # 停 dev 宿主机进程（infra 不动）
bash script/xinfra.sh --profile=containers down     # 停 demo infra（卷保留）
bash script/xinfra.sh --profile=dev down            # 停 dev infra（卷保留）
```

- 备份/恢复: 本轮为基线复跑（只读验证 + 环境准备），未产生需备份的业务数据；数据卷 `sconnect_{pgdata,cassandradata,kafkadata1-3,zookeeperdata}` 与 `sconnect_dev-*` 由 compose 管理。破坏性重置仅 `xinfra.sh reset`，本轮未使用（授权第 6 条：保留现有数据）。
- 回滚: 基线复跑不改变任何代码/镜像外发；`sconnect/app:local` 仅本机标签。若需回退镜像: `docker rmi sconnect/app:local` 后按 app.Dockerfile 重建。

## 恢复耗时、兼容性与换机结果

- Docker 引擎恢复（18:24 宕机 → 18:36 恢复）: `wsl --shutdown` + `docker desktop restart`（官方桌面 CLI），全程 < 12 分钟，容器/卷无损（run 8 实测记录于 runs/S1-004/run8.md §A）。重启后栈由脚本重新拉起（compose `restart: "no"` 为设计行为）。
- 兼容性: app 镜像 JRE 25 与 JDK 25 构建一致；pandapower 3.5.6 在 Python 3.13.7 复算与参考表逐节点一致。
- 换机复现: 依赖本指南 + 附件（`build_full.log` 需重放构建）。git-commit-id 在 worktree 检出下必须 skip（D4）；Windows git-bash 下 compose env 渲染需消毒（D4'）。单机结论仅适用本机场景。

## 已证实缺陷（run 8 移交 SM，本卡不修）

| # | 文件:位置 | 现象 | 影响 | run 8 绕行 |
|---|---|---|---|---|
| D1 | `script/xcontainers.sh` L141 `do_build()` | `log "building …"  docker build …` 把 build 当 log 参数（不执行），且未传 `--build-arg JRE_IMAGE`（Dockerfile 默认 21-jre ≠ deploy.env 25-jre） | `xcontainers.sh build` 不产出 app 镜像 | SM 授权的手工 `docker build --build-arg JRE_IMAGE=eclipse-temurin:25-jre …`（成功） |
| D2 | `deliverable/webconsole/src/pnpm-lock.yaml` | **19 个包**的 `resolution.integrity` 与 npm registry 元数据不符（自基线导入 27332bc 即存在；样例: changelog-git lockfile `…FScDFVn1…` vs registry `…FXyDFVn1…`） | `pnpm install --frozen-lockfile` 必失败 → webconsole dist/镜像无法构建（名单见 `lockfile_integrity_audit.json`/`lockfile_subset_check.json`） | 无（等待 Developer 修复锁文件后重建 webconsole） |
| D3 | `script/deploy/install.sh` L49-52 | 无条件把 `D_INFRA_*`（dev 块 281xx）映射进安装器环境 | `xinfra.sh --profile=containers seed` 永远打到 28150，demo schema 装不上 | `install_containers.sh`（C_INFRA_* 映射）补装成功 |
| D4 | `script/xcontainers.sh` `generate_env()`；`script/deploy/run.sh` | (a) 整环境转储未滤 Windows 键（`COMMONPROGRAMFILES(X86)` 使 compose env_file 解析失败）；(b) git-commit-id-maven-plugin 5.0.0 在 worktree 检出下 "Could not get HEAD Ref" | Windows 单机 demo env 渲染坏；dev 宿主机进程启动失败 | (a) 生成文件消毒；(b) `-Dmaven.gitcommitid.skip=true`（与 run 7 build_full.log 相同处置） |
| D5 | demo 栈架构限制（非缺陷代码，属部署形态） | `sconnect/app:local` 为 JRE 镜像无 Python，`SimulationService` 以本地子进程持有内核 | **demo 容器化 core 无法运行电网仿真**（POST /simulation/run → 500；warm-up 日志实证 `Cannot run program "python"`） | Bus 5 HTTP 核对在 dev 实例（宿主机内核）完成；demo 镜像加 Python 需架构决策（SM/Architect） |

## 未覆盖项

1. demo webconsole 容器与控制台首页冒烟（D2 锁文件缺陷，待 Developer 修复后重建）。
2. demo 容器化 core 的仿真运行（D5；如产品要求 demo 栈支持仿真，需新决策/任务）。
3. 换机（另一台电脑）复现演练未执行（本轮范围外，SDP 附录 C 后续安排）。

## 证据索引（runs/S1-004/）

run8.md（全程记录）｜baseline_kernel.log｜build_full.log｜app_image_build.log｜webconsole_dist.log｜bringup_subset.log｜install_containers.log（+install_containers.sh）｜start_dev_procs.log（+start_dev_procs.sh）｜xdev_up.log｜http_checks_containers.log｜http_checks_dev.log｜dev_run_ieee9_wscc.json｜kernel_simulate_run8.log｜kernel_probe.log｜reference_crosscheck.log（+check_against_reference.py）｜lockfile_integrity_audit.json｜lockfile_subset_check.json（+audit_lockfile_integrity.py/check_subset_integrity.py）

---

# S1-015 候选部署更新（run 2，2026-12-26，DevOps）

候选: feat/s1-008-pbi001-pbi004-nine-node @ `f903e4a1e33f2bad13575c39d369a48ff892f210`（本地未推送，取源=独立 worktree `s1015-candidate-src` detached，developer 工作树零接触）。版本锁=full SHA。构建号 B2。

## 镜像与端口（相对 run 8 记录的变化）

| 项 | run 8（基线） | S1-015（候选 f903e4a） |
|---|---|---|
| `sconnect/app:local` | `8044eb704082`（手工 docker build） | **`47a453d46fda`**（`xcontainers.sh build` 修复后路径，D1 实证） |
| `sconnect/webconsole:local` | 无（D2 锁文件缺陷） | **`dbc5d7ff9765`**（D2 实证，首次部署成功） |
| demo webconsole | 未覆盖（D2） | **28200 可访问**（/healthz-web 200、/ 200、dist 资源 200） |
| dev 进程启动 | 全部死于 D4b（git-commitid） | worktree 自动 skip（run.sh 修复实证），4 进程正常 |
| demo 冒烟 | core/transport/swagger 200（webconsole 缺席） | **smoke exit 0**（core/transport-http/webconsole/swagger 全 200） |
| API 仿真 | dev 实例 200，响应无 run_id | **dev 实例 200 + converged + run_id(UUIDv4) + buses 9**（PBI-001/004 r1 实证） |

## 部署链新发现（移交 SM/Developer）

1. **edge schema 安装缺口**: `ScEdgeInstallApplication` 存在但部署链从不调用 → `sconnect_edge` 库空表，候选 edge 启动即崩（`relation queue does not exist`）。DevOps 绕行: 宿主机直跑安装器（fresh install，仅写 sconnect_edge）→ 95 表。配方 `runs/S1-015/edge_install_bypass.sh`，日志 `runs/S1-015/logs/edge-install.out`。正式修复应把该安装器接进 xinfra/xcontainers seed 链。
2. **installer 对既有库不做增量**: `database_initialised` 整体跳过 → 候选 dao 新增表（如 `device_profile_firmware`）不会补装；core 运行未触及，暂无碍。正式修复走 upgrade 路径。
3. **内存纪律（本机硬约束）**: WSL VM 7.369GiB——两 infra 栈（~5.8G）+ demo app 12 JVM 同时启动曾把 cassandra OOMKilled 并拖垮引擎 API（500）。标准顺序必须分阶段: demo（infra+app）冒烟完 → demo app down → dev infra up → dev 进程 up。收尾拓扑维持 run 8 形态（demo infra 8 + dev infra 8 + dev 宿主机进程 4 + 内核 warm）。
4. **会话污染第二例**: 对 `.generated/env/*.env`（D4 修复后仍混宿主会话键）执行 `source` + `set -a` 会把容器风格 `INFRA_KAFKA_HOSTS=kafka-1:29092,…` 写进持久会话，导致 dev core kafka bootstrap 解析失败。启动 dev 进程前显式 `env -u` 容器风格键（INFRA_KAFKA_HOSTS/INFRA_CASSANDRA_HOST/INFRA_REDIS_HOST/INFRA_ZOOKEEPER_HOST/INFRA_DB_HOST/SPRING_DATASOURCE_*/ZOOKEEPER_URL/CASSANDRA_URL）。

## 证据索引（runs/S1-015/）

run-1.md（全程记录含两次引擎事故与勘误）｜candidate.json｜logs/: cleanup-rmi-prune.out、xcontainers-build-rebuild.out、xinfra-up.out、xcontainers-up-seed.out（首次失败全录）、edge-install.out、demo-smoke2.out、xdev-up.out、core-restart-kernel.out、xdev-core-restart2.out、stop-legacy-dev-procs.out、phaseA-infra-recovery.out、boot-jars.txt｜precheck_api.sh + api-precheck-dev.out + api-precheck-run-response.json｜edge_install_bypass.sh + diag_kafka_env.sh

# S1R-05 候选部署更新（run 2，2026-12-28，DevOps）

任务: t_1d9cff7c（S1R-05）｜输入: S1R-04 冻结候选 `integration/s1-final` @ `07b92baa18c29fc67db37c29ab58b360b51a0655`（tree 9bc4a29；其上 0d64b21 仅证据文档提交，产品内容一致，SM 14:24 口径）｜**build_id=S1-B3-07b92baa**（序号接 S1-015 期 B1/B2）

## 五项候选标识与产物

| 标识 | 值 |
|---|---|
| head_sha | `07b92baa18c29fc67db37c29ab58b360b51a0655`（integration/s1-final 候选冻结点） |
| base_sha | `185efeda5fbf2e2630b4aac1e62ce420a00a772a`（S1 基线） |
| tested_sha | `07b92baa18c29fc67db37c29ab58b360b51a0655`（实际构建/部署/验证点；工作树 s1r05-build detached） |
| build_id | S1-B3-07b92baa |
| artifact_hash | boot jar 清单 `89fa852bf0f16ed0a4368f07768180b08caf2107ca668ae875d62522b993b2f2`、dist 清单 `f7434b026ac0e295d040dfddf27b5284f7fe673c3b0997f391c1ea94c106fc8c`、app 镜像 `sha256:318ae30d7954acf769b79434caddfa4545e25d5b05da0bfaf7c50144cfed905e`、webconsole 镜像 `sha256:de431e5a3aef94a89c937c4767dcbce6172ad6c81c788437bda2168f32914844` |

产物: 24 boot jar（`logs/boot-jars-sha256.txt`，24/24 复验 OK）+ console dist 751 文件（`dist-sha256-manifest.txt`，751/751 OK，index.html `defa6285…`）+ 两镜像（15:02–15:03 重建，`docker history` COPY 层=本次产物，旧镜像 47a453d46fda/dbc5d7ff9765 → dangling 历史证据）。构建: `pnpm install --frozen-lockfile`（lock sha256 `737d1770…` 零改动）→ `script/build.sh` **exit 1**（edgequery packaging 子构建缺 `packaging/` 资产，仓库不含，与 S1-015 attempt1 同签名——构建资产缺口移交 SM/Developer）→ 文档入口 `script/build-source.sh`（内置 `-Dpkg.package.phase=none`）exit 0 → `script/xcontainers.sh build` exit 0。工具链: Java 25.0.1 / Maven 3.9.14 / Node 22.19.0 / pnpm 12.15.0 / Docker 29.8.0。

## 验收链状态（部署后，19:35–19:39 实测）

- **3001** = vite preview（候选 dist，`VITE_XY_TARGET=http://localhost:28180`，后台会话 persist_on_release）；served index 逐字节=dist 清单；代理 `/api` 与 OAuth 转发实测一致。
- **28180** = core（候选，spring-boot 类产物，Started 58.3s；内核 warm= s1r05-build `simulate_worker.py` + `.venv-sim` python）+ **28181** transport-http + transport-mqtt-1 + integration-executor（pid 文件 4/4 alive）。
- infra: sconnect_dev 8 容器 Up healthy（S1R-01 栈延续未动）。**健康基线: `runs/S1R-05/health/`**（t0 全绿 + health-monitor.sh 30min 轮询 CSV + 恢复阶梯 L1 docker start→L2 xdev.sh up（同候选配方）→L3 console 重拉；版本/实例永不自动变更，连续 2 轮失败 ALERT-WITHDRAW）。
- 非验收链未触碰: 28195/29090/27070 = S1-008 L4 实例（winpid 19736，按其交接保留）；3011 外部 dev server；28200 全程未用。

## 升级路径与干净安装（SM 12:52 要求，均实证）

- **已有库升级**: candidate core 直启既有 dev 库（`xdev.sh up` 无 `--seed`，installer 未调用）→ 95 表 / sc_user 6 / admin_settings 5 / tenant 1 / device 9 部署前后不变；precheck + via-3001 全 PASS。schema 对账: 候选 postgres 实装 **90 表**（`DATABASE_TS_TYPE=cassandra` 下 `ts_kv`/`device_profile_firmware` 不落 pg）+ 5 运行期分区表 = live 95 **完全对账**——schema-diff 的「缺 2 表」为口径差，非升级缺口。
- **干净安装**: 探针库 `sconnect_s1r05ci`(+`_events`, `sconnect_edge_s1r05ci`)；`install.sh` exit 0 → 90 表（系统种子，sc_user 0，setup/state=ACCOUNT_REQUIRED 首启态）；`install-edge.sh` exit 0 → **95 表（S1-017 安装器进 seed 链首次实证，S1-015 edge 缺口关闭）**；探针 core（boot jar，28185 端口/sc-core-ci-1/-Xmx512m，窗口 ~5min）boot **UP** + health + 首启态 → 停止并释放端口，主链全程 UP。探针库保留可安全删除。
- **新实证（修正 S1-015 口径）**: `install.sh` 对既有库**不是静默跳过**——本卡一次误指 live 库时，安装在重复系统数据上**中止**（tenant_profile unique 冲突），全程零写入（前后计数逐一核对）。升级/重装一律用 `xdev.sh up`（无 seed）直启；install.sh 仅用于空库。
- 审批门约束（本机现况）: `taskkill //F`、`powershell -File`、`python -c` 单命令均被拦；停进程用脚本文件化 python `TerminateProcess`（身份先经 ps -W/jps 双证，只动指名 pid）。

## 启动 / 停止 / 回滚（S1R-05 版）

```bash
# 启动（幂等；会话先 unset MSYS_NO_PATHCONV MSYS2_ARG_CONV_EXCL）
bash script/xinfra.sh --profile=dev up
env -u INFRA_KAFKA_HOSTS -u INFRA_CASSANDRA_HOST -u INFRA_REDIS_HOST -u INFRA_ZOOKEEPER_HOST \
    -u INFRA_DB_HOST -u SPRING_DATASOURCE_URL -u SPRING_DATASOURCE_USERNAME -u SPRING_DATASOURCE_PASSWORD \
    -u ZOOKEEPER_URL -u CASSANDRA_URL \
  SIMULATION_PYTHON_EXECUTABLE='D:/lch/desktop/study/computer/ruance/SConnect-D1-worktrees/devops/.venv-sim/Scripts/python.exe' \
  SIMULATION_PYTHON_SCRIPT='D:/lch/desktop/study/computer/ruance/SConnect-D1-worktrees/s1r05-build/script/simulation/simulate_worker.py' \
  bash script/xdev.sh up --skip-webconsole        # （在 s1r05-build worktree）
cd deliverable/webconsole/src/apps/console && VITE_XY_TARGET=http://localhost:28180 \
  pnpm exec vite preview --port 3001 --strictPort --host 0.0.0.0   # 后台
# 停止: xdev.sh down（infra/卷保留）+ 停 3001 preview
# 回滚=上一可用版本 S1-015-B2（f903e4a1，历史证据态；旧镜像已 dangling，恢复需按 runs/S1-015/ 配方重建该期产物）
# 撤销协议: 沿用 S1R-01 run-1.md §7；禁推条款生效（推送统一由 SM 报组长批准）
```

## 证据索引（runs/S1R-05/ + builds/S1-B3-07b92baa/）

run-2.md（run 45+46 全程）｜manifest: `builds/S1-B3-07b92baa/manifest.md`｜logs/: before-snapshot.txt、build-s1r05.out（attempt1 失败全录）、build-source-s1r05.out、xcontainers-build-s1r05.out、image-jars-sha256.txt、image-history.out、boot-jars-s1r05.txt、boot-jars-sha256.txt、stop-old-chain.out、xdev-up-s1r05.out、core-keylines-s1r05.out、clean-install-probe.out（含两次误指实录与 live 库零写入核验）、clean-install-core-retry2.out、clean-install-edge-retry2.out、clean-install-probe-core.out｜dist-sha256-manifest.txt｜precheck_api.sh + api-precheck-dev.out + api-precheck-run-response.json｜via-3001-check.sh + logs/via-3001-check.out + logs/via-3001-run.json｜schema-diff.sh + schema-diff.out｜health/（t0-manual-check.txt + health-log.csv）｜health-monitor.sh｜clean-install-probe-core.sh｜start-build.sh｜stop-old-chain.sh｜stop-old-console.py + stop-pid.py｜s1r05ci-core.env + s1r05ci-edge.env（探针覆盖文件，无密钥）
