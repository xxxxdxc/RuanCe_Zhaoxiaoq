# Build Manifest — S1-B3-07b92baa

构建时间: 2026-12-28 14:46:59–14:59:20（源码构建）／15:02:28–15:03:06（镜像）｜构建者: DevOps（t_1d9cff7c S1R-05，run 1+2）｜候选分支: `integration/s1-final`

## 五项候选标识（7.4）

| 标识 | 值 |
|---|---|
| head_sha | `07b92baa18c29fc67db37c29ab58b360b51a0655`（integration/s1-final 候选冻结点，S1R-04 产出） |
| base_sha | `185efeda5fbf2e2630b4aac1e62ce420a00a772a`（S1 基线） |
| tested_sha | `07b92baa18c29fc67db37c29ab58b360b51a0655`（实际构建、部署与验证点） |
| build_id | **S1-B3-07b92baa**（轮内序号接 S1-015 期 B1/B2，不复用） |
| artifact_hash | 见下「产物校验值」 |

**口径注（SM 2026-12-28 14:24）**: 本候选从候选冻结点 `07b92baa`（detached 工作树 s1r05-build）构建；分支 tip `0d64b21` 仅证据文档提交，产品内容与冻结点一致。构建记录如实以 07b92baa 为准。

## 集成关系与代码树

- `integration/s1-final` @ `07b92baa`（tree `9bc4a29ebf9c166ac63dcd2d49e04716264dfa53`）= S1R-04 按序合入七分支（S1-007→008→013→QA E2E r2→S1-012 r2→S1-017→S1R-03）的冻结候选，零代码冲突、blob 逐位核验（见 sprints/S1/runs/S1R-04/）。
- 构建工作树 `SConnect-D1-worktrees/s1r05-build`（detached @07b92baa），检出干净；未跟踪项仅 `lefthook.yml`（pnpm install postinstall 生成的示例配置）与运行期 `script/deploy/{pids,logs}`，均非源改动。

## 构建命令（实际执行，未改仓库脚本）

1. `cd deliverable/webconsole/src && pnpm install --frozen-lockfile` — pnpm 12.15.0 / Node 22.19.0；锁文件零改动，`pnpm-lock.yaml` sha256 `737d17702214e17167c4478088fd3537044793fd9d483bd15b17cb4f549a1eca`
2. `bash script/build.sh` — **exit 1**：edgequery gradle 打包子构建缺 `packaging/` 目录（仓库不含该资产，与 S1-015 attempt1 同签名；构建资产缺口移交 SM/Developer，未绕过、已存证 logs/build-s1r05.out）
3. `bash script/build-source.sh` — 文档入口（doc/build-from-source.md:40；脚本内置 `-Dpkg.package.phase=none`）→ **exit 0**（BUILD_SOURCE_EXIT=0 @ 14:59:20）：24 boot jar + console dist 751 文件
4. `bash script/xcontainers.sh build` — **exit 0**（XCONTAINERS_BUILD_EXIT=0）：`sconnect/app:local` + `sconnect/webconsole:local`

## 产物与校验值

| 产物 | 数量/标识 | SHA-256 |
|---|---|---|
| boot jar | 24（core application/edgequery/migrator/monitoring/report + connectivity 5 transport + core integration 14 + edgeruntime） | 逐件 `logs/boot-jars-sha256.txt`；清单聚合 `89fa852bf0f16ed0a4368f07768180b08caf2107ca668ae875d62522b993b2f2`；24/24 复验 OK |
| webconsole dist | 751 文件（apps/console/dist） | 逐件 `dist-sha256-manifest.txt`（聚合 `f7434b026ac0e295d040dfddf27b5284f7fe673c3b0997f391c1ea94c106fc8c`）；751/751 复验 OK；index.html `defa6285e5b562572bb0c0845f95d5d765b96b620b8d407f447852860237682e` |
| app 镜像 | `sconnect/app:local` | `sha256:318ae30d7954acf769b79434caddfa4545e25d5b05da0bfaf7c50144cfed905e`（created 2026-12-28T07:02:28Z） |
| webconsole 镜像 | `sconnect/webconsole:local` | `sha256:de431e5a3aef94a89c937c4767dcbce6172ad6c81c788437bda2168f32914844`（created 2026-12-28T07:03:06Z） |

镜像可追溯链: `logs/image-jars-sha256.txt`（9 项 = app 镜像 COPY 集，与 boot jar 清单逐位一致）+ `logs/image-history.out`（docker history COPY 层实录：app=9 boot jar+data，webconsole=dist+nginx 模板）+ `logs/xcontainers-build-s1r05.out`（构建日志，旧镜像 47a453d46fda/dbc5d7ff9765 → dangling 历史证据）。旧候选 f903e4a1/S1-015-B2 不作为验收版本（AUD-03/04）。

## 环境与依赖锁定

Java 25.0.1 / Maven 3.9.14 / Node 22.19.0 / pnpm 12.15.0 / Docker 29.8.0（WSL VM 7.37GiB 上限）；前端=pnpm frozen lockfile（见上）；Java=pom 锁定版本 + 本地 `.m2`（-o 离线解析）；仿真内核=工作区 `.venv-sim`（Python 3.13.7 + pandapower 3.5.6 等，requirements.txt 锁定沿 S1-004）。

## 构建后验证（本卡实测）

- 产物: sha256 全量复验通过（上表）。
- 部署与冒烟: 统一验收链 3001→28180→宿主机内核+compose infra 贯通；precheck（401 护栏+登录+ieee9_wscc converged/UUIDv4 run_id/9 buses/bus 5）PASS；via-3001 全链 PASS；升级路径（既有库直启、数据不变）与干净安装探针（install.sh+install-edge.sh exit 0、90/95 表、探针 core UP）均实证 —— 详见 `sprints/S1/deployment.md` S1R-05 节与 `runs/S1R-05/run-2.md`。
- 健康留守: `runs/S1R-05/health-monitor.sh`（30min CSV + 恢复阶梯）在岗。
- 范围说明: 本卡交付候选构建级冒烟与部署验证；候选级完整回归/E2E 由 QA 子卡执行，本卡不签署 QA 或人工结论。

## 未执行项

- `script/build.sh` 直通出包（见上 packaging 资产缺口，以文档入口 `build-source.sh` 出包，不受阻）。
- demo 链（`xcontainers.sh up --seed`）未重启（组长裁决宿主机链为验收路径；demo 栈保持历史证据态）。
- 依赖漏洞扫描（pnpm audit 等）未执行（超本卡范围）。

## 原始日志索引

`sprints/S1/runs/S1R-05/logs/`: before-snapshot.txt｜build-s1r05.out（attempt1 失败全录）｜build-source-s1r05.out（成功构建）｜xcontainers-build-s1r05.out｜image-jars-sha256.txt｜image-history.out｜boot-jars-s1r05.txt｜boot-jars-sha256.txt｜stop-old-chain.out｜xdev-up-s1r05.out｜core-keylines-s1r05.out｜clean-install-probe.out（含误指实录与 live 库零写入核验）｜clean-install-core-retry2.out｜clean-install-edge-retry2.out｜clean-install-probe-core.out；`dist-sha256-manifest.txt`（runs 根）；`health/`（t0 + CSV）；脚本: precheck_api.sh、via-3001-check.sh、schema-diff.sh、health-monitor.sh、clean-install-probe-core.sh、start-build.sh、stop-old-chain.sh、stop-old-console.py、stop-pid.py、s1r05ci-core.env、s1r05ci-edge.env（均无密钥，密码运行时经 git-ignored script/xaccount 注入）。
