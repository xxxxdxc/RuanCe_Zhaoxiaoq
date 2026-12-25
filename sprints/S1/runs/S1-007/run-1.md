# S1-007 运行记录 — run 1（2026-12-25，部署链缺陷修复 D1–D4）

- Profile: developer ｜ 任务: t_ae17a93c（S1-007 部署链缺陷修复 D1–D4，独立修复任务）
- 授权依据: 组长对 S1-004 run 8 四项部署脚本缺陷的修复授权（父卡 S1-006 QA RED 验证 passed 后开工）
- 基线: `185efeda5fbf2e2630b4aac1e62ce420a00a772a`（S1-006 QA 验证所用 main 快进后代，与本分支起点一致）
- 实现提交: `839bd0b559ab2983ef635650229ca536c61123c2`（branch `feat/s1-007-deploy-chain-fixes`，本地未推送 origin，凭据限制沿 S1-005/S1-006 记录）
- 冻结资产: QA 冻结测试与断言零修改；本卡全部改动见 `script/check/scope.sh` 复检报告（35 个改动文件=13 代码+22 证据文档，均命中允许范围）

## 缺陷与修复对照（修复前 → 修复后）

### D1 `script/xcontainers.sh` do_build L141（配对 xcontainers.ps1）
- 缺陷: `log "building $APP_IMAGE" docker build …` 把 docker build 当作 log 的参数仅打印不执行；且未传 `--build-arg JRE_IMAGE`（Dockerfile 默认 21-jre，deploy.env 钉 25-jre）。
- 修复: docker build 独立成命令执行（构建输出保持可见），显式 `--build-arg "JRE_IMAGE=$JRE_IMAGE"`；xcontainers.ps1 L94 同步补传。
- RED: `bash script/test/deploy/xcontainers-build.test.sh`（mock docker，无守护进程依赖）→ 4 断言失败（docker 零次执行 / 缺 build-arg / 缺 Dockerfile+tag / 自定义 JRE 未透传）。证据: `logs/RED-D1-xcontainers-build.out`
- GREEN: 同命令 exit 0，5/5 断言过（含自定义 JRE_IMAGE 透传，证未写死）。证据: `logs/GREEN-xcontainers-build.out`
- 端到端: `bash script/xcontainers.sh build`（真实 docker，见下文「真实镜像构建」）。

### D2 `deliverable/webconsole/src/pnpm-lock.yaml` 19 包 integrity
- 缺陷: 基线导入即损坏的 19 个 digest（与 registry 元数据仅差 1–2 字符；devops 全量审计正则漏掉未加引号键只报 9 项，pnpm 实际失败集 19 项）。
- 修复: 自研核查器 `script/test/deploy/lockfile_integrity_check.py` 解析 packages: 段全部 1925 条 integrity，逐项对照 `https://registry.npmjs.org/<pkg>/<ver>` 的 dist.integrity；`--fix` 只重写 19 个损坏项（19 个版本均在架，无需替代版本；未使用 `--update-checksums`）。
- RED: 核查器 exit 1，`total=1925 ok=1906 mismatch=19 fetch_error=0`，19 项与 pnpm 失败集完全一致。证据: `logs/RED-D2-lockfile-audit.out` / `RED-D2-lockfile-audit.json`
- 修复: `--fix` 重写 19 项。证据: `logs/fix-D2-lockfile-rewrite.out`
- GREEN: 复核 `total=1925 ok=1925 mismatch=0`，exit 0。证据: `logs/GREEN-D2-lockfile-audit.out` / `GREEN-D2-lockfile-audit.json`
- 端到端: `pnpm install --frozen-lockfile` exit 0（35.2s，pnpm 11.16.0，npmmirror 钉定源 tarball 校验通过）；`pnpm run build:sconnect` 产出 dist。日志: `logs/GREEN-D2-pnpm-install.log` / `GREEN-D2-dist-build.log`（QA 在 qa 树的 live RED 复现 `logs/L2-pnpm-install.log` @ qa b03efaa 为修复前对照）
- webconsole 镜像: 见「真实镜像构建」。

### D3 `script/deploy/install.sh` 无条件映射 D_INFRA_*
- 缺陷: 无论哪个实例 seed，install.sh 都把 dev 块（281xx）映射进安装器环境 → `xinfra.sh --profile=containers seed` 打到 28150。
- 修复: 前缀按 `SX_PROFILE` 选择（containers→C_，其余→D_）；独立运行保持历史 dev 语义。与 devops 工作区 `install_containers.sh`（C_INFRA_ 变体，[install] done 成功）的映射口径一致。
- RED: `bash script/test/deploy/install-ports.test.sh`（stub mvn/java，java 桩转储安装器环境）→ containers 场景 3 断言失败（INFRA_PG_PORT=28150 ≠ 28250；SPRING_DATASOURCE_URL 打 localhost:28150）。证据: `logs/RED-D3-install-ports.out`
- GREEN: exit 0，8/8 断言过（containers→28250/28253、dev→28150、无 SX_PROFILE→28150）。证据: `logs/GREEN-install-ports.out`

### D4a `generate_env()` 未滤 Windows 环境键
- 缺陷: 整环境转储泄漏 `COMMONPROGRAMFILES(X86)` 等键 → compose env_file 解析失败（本机复现报错原文: `line 8: unexpected character "(" in variable name …`，与 run 8 一致）。证据: `logs/RED-D4a-compose-error.txt`
- 修复: 先过 `^[A-Za-z_][A-Za-z0-9_]*=`（compose 只接受 POSIX 标识符键）再减 shell/终端内部键。
- RED: `bash script/test/deploy/generate-env.test.sh`（env(1) 注入带括号键后由真实 generate_env 渲染）→ 非法键泄漏 + compose config 拒绝。证据: `logs/RED-D4a-generate-env.out`
- GREEN: exit 0，7/7 断言过：10 个服务 env 文件全渲染、键全部合法、毒化键未泄漏、`INFRA_PG_PORT=5432`/`SPRING_DATASOURCE_URL=jdbc:postgresql://postgres:5432/sconnect` 等容器内配置完好、**真实 `docker compose config` 接受全部生成 env 文件**。证据: `logs/GREEN-generate-env.out`

### D4b git-commit-id 插件 worktree 检出必失败
- 缺陷: `.git` 为指向 `<main>/.git/worktrees/<name>` 的文件时插件报 `Could not get HEAD Ref`，run.sh start 四进程全灭（run 8 实证）；本卡验证中再次现场复现——`script/test/run.sh java` 在 application 模块被同一插件阻断（`logs/check-java-tests-first-attempt.out` 记录于 GREEN-jars-build 同期终端输出，见 `logs/`）。
- 修复: run.sh / run.ps1 start 前检测 linked worktree（`git rev-parse --path-format=absolute --git-dir` ≠ `--git-common-dir`）→ 追加 `-Dmaven.gitcommitid.skip=true`；`MAVEN_GITCOMMITID_SKIP=true|false` 双向覆盖。同款检测加入 `script/test/run.sh java`（本卡验证入口；deliverable/*/script/build.sh 与 pom 未动，见「未验证项与移交」）。
- RED: `bash script/test/deploy/run-gitcommitid.test.sh` → worktree 场景缺 skip 标志、强制 true 场景缺标志（修复前机制不存在）。证据: `logs/RED-D4b-gitcommitid.out`
- GREEN: exit 0，4/4 断言过（worktree→skip、normal→无标志、强制 true→有标志、强制 false→无标志；normal 夹具为临时真实 git 仓库）。证据: `logs/GREEN-run-gitcommitid.out`
- 端到端: `bash script/test/run.sh java` exit 0（"all suites passed"），5 组 Java 模块单测在 worktree 内直接可跑。证据: `logs/check-java-tests.out`

## 真实镜像构建（docker 29.8.0）

| 步骤 | 命令 | 结果 | 日志 |
|---|---|---|---|
| nginx 基础镜像 | `docker pull docker.m.daocloud.io/library/nginx:1.27-alpine` + `docker tag … nginx:1.27-alpine` | 成功（docker.io 直连被墙，走镜像源；digest sha256:65645c…） | `logs/GREEN-D2-webconsole-image.log` |
| boot jars | core/edgeruntime/connectivity 三个 reactor `mvn -q -DskipTests -Dmaven.gitcommitid.skip=true package`（经 `cmd /c mvn.cmd`，git-bash mvn 包装器有 classworlds 环境坑） | edgeruntime/connectivity 成功；core 首跑离线缺 maven-assembly-plugin:3.0.0（在线补拉）；整反应堆再遇 edgequery 模块在线拉 Gradle 9.3.1 被墙——最终以 `-pl application,integration/executor,report -am` 精准构建成功（boot jar 恰只需这三模块） | `logs/GREEN-jars-build.log` |
| 双镜像构建（修复后脚本真实路径） | `bash script/xcontainers.sh build`（unset MSYS2_ARG_CONV_EXCL 后运行，见下文风险 7） | **exit 0**：app 镜像 `sconnect/app:local` sha256:227abf62…（5.23GB，与 devops run 8 手工绕行构建同尺寸）；webconsole 镜像 `sconnect/webconsole:local` sha256:b2eab2b7…（105MB，D2 修复后首次建成）；构建日志两行 `building sconnect/app:local` / `building sconnect/webconsole:local` 可见，docker build 全程输出落日志 | `logs/GREEN-D1-xcontainers-build-real.log` |
| JRE 基座证明 | `docker image inspect` 层前缀比对 | sconnect/app:local 的 RootFS 前 6 层与本地 `eclipse-temurin:25-jre` 完全一致（17 层 = 6 基座 + ENV + 9 个 COPY）——`--build-arg JRE_IMAGE=eclipse-temurin:25-jre` 确已生效（若走 Dockerfile 默认 21-jre，基座层 digest 必不同） | 本表 |

补充: 首次后台构建在镜像导出完成后、unpack 阶段遭遇 Docker Desktop 引擎管道 500（与 run 8 A 节同款引擎失稳）；按 run 8 官方恢复路径 `docker desktop restart`/`start` 恢复引擎（29.8.0）后重跑，层缓存命中，`REBUILD_EXIT=0`。镜像容器级冒烟（docker run java -version 等）被无人值守审批门拦截（禁止容器创建/删除），以层前缀比对 + 构建日志替代证明。

## 检查复检结果（SDP 6.1.3 格式，完整文本在报告文件）

- 脚本配对: `bash script/check/scripts.sh` → exit 0 "Script pairs are consistent."（`logs/check-scripts-pairs.out`）
- 架构: `bash script/check/architecture.sh --base 185efeda` → ARCH-01/02/03 全部通过（检查执行时 head `a38ec90a03628e4001ff7eb7bdea7bf857433bf4`；最终 head 见分支顶端，下游按同一命令复跑即得最新提交号；ARCH 规则 v1，`logs/check-architecture.out`）
- 范围: `bash script/check/scope.sh --base 185efeda --allow …` → exit 0，35 个改动文件（13 代码+22 证据文档）全部命中允许范围，受保护路径未触碰（`logs/check-scope.out`）
- Java 回归: `bash script/test/run.sh java` → exit 0（`logs/check-java-tests.out`）
- lockfile 套件: `bash script/test/run.sh lockfile`（联网）→ exit 0（即 GREEN-D2-lockfile-audit）

## 未验证项、风险与移交

1. **webconsole/app 镜像端到端 `up --wait` 冒烟未跑**: 本卡验证到镜像构建与 `compose config` 渲染层；完整 demo 栈起停属 devops 演练面，且 QA dev 栈在位避免资源冲突（调度约束）。后续验证者可用 `bash script/xcontainers.sh up --seed` + `smoke`（修复后 D3 保证 containers seed 打 28250）。
2. **run.ps1 语法解析检查被审批门拦截**: 无人值守会话禁止执行 PowerShell（含 -File）；已人工复核修改区域并保持与 run.sh 逻辑镜像。bash 侧有单测覆盖，ps1 侧为配对同步修改。
3. **deliverable/*/script/build.sh 与模块 pom 的 worktree 阻断**: D4b 缺陷同样命中模块构建链（`mvn package` 全生命周期）；本卡按授权只改部署链四文件+测试入口，模块 build.sh 未动（构建时以 `-Dmaven.gitcommitid.skip=true` 命令行绕过）。移交卡 t_3c3e78cb（Scrum Master 派发）。
4. **lefthook 副作用清理**: pnpm prepare 在共享 `.git/hooks` 写入 prepare-commit-msg（指向本工作区 node_modules 绝对路径）并生成根目录示例 lefthook.yml；两者已删除恢复原状。基线问题（worktree 下 prepare 无条件装钩子）已并入移交卡 t_3c3e78cb。
5. **nginx 基础镜像经 daocloud 镜像源拉取**: docker.io 直连超时（IPv6 connectex 失败）；同 digest 校验，内容等价。
6. Java 单测回归以套件退出码记录（mvn -q 下 surefire 明细不落 run.sh 输出）；冻结测试语义健康由 S1-006 QA 48/54 用例判定背书。
7. **本机环境坑（不影响仓库代码，复现者须知）**: ① git-bash 下 `mvn` shell 包装器 classworlds 启动即失败——用 `cmd /c mvn.cmd`（QA 已记录）；② Hermes 终端全局 `MSYS2_ARG_CONV_EXCL='*'` 禁用 MSYS 路径转换，`xcontainers.sh build` 的 docker 调用会收到 `/d/...` 原样路径而失败——运行前 `unset MSYS2_ARG_CONV_EXCL MSYS_NO_PATHCONV`（run 8 B 节同款）；③ docker.io/services.gradle.org 直连被墙（走 daocloud 镜像源/离线缓存绕行）；④ Docker Desktop 引擎在高负载构建后可能管道 500——`docker desktop restart` 官方命令恢复；⑤ 无人值守审批门禁止 PowerShell 执行与 docker 容器创建/删除。

## 证据索引（本目录 logs/）

| 文件 | 内容 |
|---|---|
| RED-D1-xcontainers-build.out | D1 修复前失败断言（基线代码，测试装置修正后重录） |
| RED-D2-lockfile-audit.out/.json | 19 项 integrity 不符全量清单（npmjs 元数据） |
| RED-D3-install-ports.out | containers 场景打 28150 的失败断言 |
| RED-D4a-generate-env.out / RED-D4a-compose-error.txt | 非法键泄漏 + compose 拒绝原文 |
| RED-D4b-gitcommitid.out | worktree 缺 skip 标志失败断言 |
| fix-D2-lockfile-rewrite.out/.json | 19 项外科重写记录 |
| GREEN-D2-lockfile-audit.out/.json | 1925/1925 全量复核通过 |
| GREEN-D2-pnpm-install.log | `pnpm install --frozen-lockfile` exit 0 |
| GREEN-D2-dist-build.log / GREEN-D2-dist-rebuild.log | `build:sconnect` 产出 dist |
| GREEN-D2-webconsole-image.log | webconsole 镜像构建（含 nginx 镜像源拉取） |
| GREEN-xcontainers-build.out / GREEN-install-ports.out / GREEN-generate-env.out / GREEN-run-gitcommitid.out | 四项单测全绿 |
| GREEN-jars-build.log | 三 reactor jar 构建（含 core 在线补拉） |
| check-scripts-pairs.out / check-architecture.out / check-scope.out / check-java-tests.out | 四项检查 |
