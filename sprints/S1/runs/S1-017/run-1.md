# 运行记录 · S1-017 · 运行 1

| 项 | 值 |
|---|---|
| 任务 | S1-017（t_80531c4f）修复 edge schema 安装链缺口（Developer，独立修复任务） |
| 角色 | Developer |
| 输入版本 | S1-015 缺陷移交（devops run-1.md 第 68 条：候选 edge 启动即查 `queue` 表、`sconnect_edge` 0 表、`ScEdgeInstallApplication` 全链路不被调用）；DevOps 绕行配方 `sprints/S1/runs/S1-015/edge_install_bypass.sh` + `logs/edge-install.out`（只读参照，未改 devops 工作区）；父卡 S1-016（t_b99a1fac）decision=passed；基线 `185efeda5fbf2e2630b4aac1e62ce420a00a772a`；无 QA test_sha（本卡 RED 为 Developer 自撰写探针，卡片明示可用 mock/轻量探针） |
| 模型 | glm-5.3-flash（zai） |
| 时间 | 2026-12-26（北京时间） |
| 生效制度 | SDP v0.11（D1 试运行稿）；Skill tdd-development / architecture-lint |

## 关键动作与结果

1. **分支与现场核对**：自基线 185efeda 新建 `feat/s1-017-edge-schema-install`（本卡工作树原检出 S1-013 分支已切走，其提交 4397cc8 完好）。确认基线不含 S1-007 的 D1–D4 修复（839bd0b 在未合并分支）：基线 install.sh 为无条件 D_INFRA_ 映射（D3 缺陷在场）、generate_env 为旧过滤（D4a 缺陷在场）——本卡不叠加、不重复修复，新代码自带 profile 感知（见第 5 条）。
2. **链路事实**（基线树逐文件核实）：`xcontainers.sh up --seed` 与 `xdev.sh up --seed` 都汇入 `xinfra.sh --profile=<p> seed`；do_seed 仅调 core 安装器（`SconnectInstallApplication`，经 install.sh）；`sconnect_edge` 库由 postgres init（`script/deploy/init/postgres-events.sql`）建空库；edge dao `sql/schema-entities.sql:282` 定义 `queue` 表；core dao 同名文件 ：276 也有 `queue`（不能作 edge 暂存判别标记，改用 edge 独有的 `cloud_event`/`sc_instance_registry`/`ts_kv_cloud_event`，94:91 表差）。
3. **RED（提交 41e0125，实现前基线树）**：新增自包含探针 `script/test/deploy/edge-schema-install.test.sh`——沙箱（仅 seed 链路所需 5 个脚本 + 数据/dao 资源 + 假 xaccount + target/classes 桩）+ mock docker/mvn/java，驱动真实 `bash script/xinfra.sh seed`。结果 **7 通过 / 14 失败、exit 1**，失败全部落在 edge 侧：安装器 0 次调起（A2/G3/D4）、edge 模块 classpath 缺失（B1）、暂存配方缺失（C1–C7）、datasource 不指向 `sconnect_edge`（D1/D3）、queue 表落位缺失（E1）；core 侧行为（exit 0、core 安装器恰一次、幂等守卫）在 RED 中完好——失败签名与 S1-015 移交缺陷精确对应。日志 `logs/RED-edge-schema-install.out`。
4. **实现（提交 c5d585c）**：
   - 新增 `script/deploy/install-edge.sh`（自包含，与 install.sh 平行）：暂存 = edge dao sql（8 文件）+ edge dao cassandra cql（3 文件）+ core data 目录整体覆盖（DevOps 绕行配方同款叠层，core data 无 sql/ 子目录故无覆盖冲突）；`mvn -o -pl application dependency:build-classpath` 解析 edge 模块 classpath；JDK argsfile 处理逐行镜像 install.sh 的 Windows 特有注释（`;` 分隔、`pwd -W`、引号包 classpath、反斜杠归一）；先 source xaccount 再 deploy.env，端口前缀按 `SX_PROFILE` 选（containers→`C_`，其余→`D_`）——新代码从一开始就 profile 感知，不复制 install.sh 的无条件 D_ 映射（D3 同族语义，与 S1-007 分支修复文本零交集）；source `env/edge.env`（宿主形态 INFRA_* 占位）后调 `java @args com.sconnect.server.ScEdgeInstallApplication --install.data_dir=<stage> --server.port=0`（sc-edge 配置名走应用默认，与绕行配方一致；datasource 由 edge.env 经 INFRA_* 解析，无需显式覆盖）。
   - `script/xinfra.sh`：新增 `edge_database_initialised()`（对 `sconnect_edge` 查 `to_regclass('public.queue')`，与 core 守卫同款守卫语义——安装器非幂等，只装空库）；do_seed 重构为 core/edge 独立守卫：core 已装不再阻断 edge 补装（正是 S1-015 现场形态），edge 已装跳过；edge 未编译先走 `edgeruntime/src/build.sh`（与 core 分支同构）。
5. **GREEN**：同一探针 **21/21、exit 0**（`logs/GREEN1-edge-schema-install.out`）；补邻近回归变体后最终套件 **24/24、exit 0**（`logs/GREEN2-final-suite.out`）：demo（默认 profile 与显式 `--profile=containers` 即 xcontainers.sh 形态）与 dev（`--profile=dev`）两栈形态、二次 seed 幂等（无任何安装器再调）、core 已装 edge 未装补装、暂存 8 sql 逐字节等于 edge dao 资源、classpath 含 edgeruntime application target/classes、URL `jdbc:postgresql://localhost:28250|28150/sconnect_edge` 随 profile 正确。重构轮：无代码重构（install-edge.sh 的自包含重复为刻意形态——抽共享函数须改 install.sh，即 S1-007 未合并分支的 hotspot 文件，卡片范围排除），最终套件复跑即差异复跑证据。
6. **任务 3（S1-015 会话污染教训固化）**：取证脚本真实渲染 generate_env（`logs/env-sanitizer-edge-coverage.out`，只记录键名不含值）：**edge.env 确被同一消毒循环覆盖**（渲染出容器形态 `SPRING_DATASOURCE_URL=jdbc:postgresql://postgres:5432/sconnect_edge`，已覆盖面成立）；但基线过滤器放行 4/4 植入宿主键——`COMMONPROGRAMFILES(X86)`（D4a 缺陷本体，修复在未合并 S1-007 分支）、`ORIGINAL_PATH` 与 `HERMES_*`（S1-015 事故键；POSIX 合法名，**连 D4a 的 POSIX 过滤也挡不住**）、任意宿主键（MY_APP_BENIGN_VAR）；全键清单显示生成文件混入约 200 个宿主键（含宿主 `LDSDT_API_KEY` 键名）。结论：循环覆盖＝已覆盖，按卡片只记录复跑证据；残留加固（生成 env 改允许清单/扩充拒绝清单）与 S1-007 合并顺序绑定（xcontainers.sh 为其 hotspot），移交 SM 安排，不在本卡扩散改动面。
7. **检查（最终 HEAD 7d9ecf6；清洁工作区约束经临时移出运行期 pid 文件满足——`deliverable/core/src/application/script/deploy/pids/simulation-kernel.pids` 属 S1-008 L4 实例运行期文件，sha256 备份→移出→检查→字节级还原 sha256 -c OK）**：`script/check/scripts.sh` exit 0（install-edge.sh 位于 script/deploy/ 子目录，pair 检查不覆盖，与基线一致）；`script/check/scope.sh --base 185efeda --allow script/xinfra.sh --allow script/deploy/install-edge.sh --allow 'script/test/deploy/**' --allow 'sprints/S1/runs/S1-017/**'` exit 0（7 文件全命中、受保护路径零触碰）；`script/check/architecture.sh --base 185efeda`（ARCH 规则 v1）ARCH-01/02/03 全部通过、exit 0，SDP 6.1.3 三段复检文本见 `../implementation.md` 与 `logs/ARCH-recheck.report`；`freeze.py --self-test` 16/16 仅证工具健康（本卡无 QA 冻结清单，正式 freeze 校验不适用；QA 冻结资产零触碰——本分支自基线新建，基线树本无 QA 测试文件，run.sh 未动）。
8. **未做真实端到端安装（记录原因）**：install-edge.sh 的真实 java/mvn 路径未在本机执行——本机 mvn 壳损坏需垫片（S1-013 环境事实）、edgeruntime 在本分支未编译、真实安装需可写的空 `sconnect_edge` 库。闭环依据改为：调用语义（同一主类、同一暂存配方、同一参数形态）已由 DevOps 在真实环境验证（S1-015 绕行配方，95 表落位含 queue，`logs/edge-install.out`）；本卡探针以 mock 验证链路接线/守卫/env 映射/argsfile 形态（mock java 真实解析 argsfile 第二行并校验 classpath 内容）。卡片明示「可用 mock/轻量探针，不必真起全栈」。

## 提交

- 分支 `feat/s1-017-edge-schema-install`（自基线 185efeda 新建；本地未推送 origin，凭据限制沿 S1-005 在案，推送后回填远端链接）。
- `41e0125` test(s1-017)：RED 探针（实现前基线树 14 失败签名）。
- `c5d585c` feat(deploy)：install-edge.sh + xinfra.sh seed 接线与守卫。
- `324d640` docs(s1-017)：任务 3 env 消毒覆盖取证。
- `7d9ecf6` test(s1-017)：显式 containers 形态变体 + 最终套件 GREEN2。
- 证据提交：本运行记录 + `sprints/S1/implementation.md`（基线无此文件，新建；与未合并分支同名文件合并冲突由 SM 处理，已标 hotspot）。

## 未覆盖 / 未测 / 移交

- **install-edge.sh 真实端到端**（第 8 条）：留待下一轮部署演练（DevOps 起栈）或 QA 部署版复测时实证；届时 `xcontainers.sh up --seed` 应一次完成 core+edge 双 schema。风险低：与 install.sh 平行的代码路径逐行镜像其已验证形态。
- **xinfra.ps1 的 PowerShell 镜像未接线**：`Invoke-Seed` 仍只调 install.sh（基线形态）。超出卡片指名的 sh 链范围；scripts.sh 的 pair 检查不覆盖 script/deploy 子目录故检查不受影响。建议随下一轮部署卡补齐（或 S1-007 合并后统一处理 .ps1 家族）。
- **生成 env 残留宿主键加固**（第 6 条）：S1-007 合并后由 SM 立卡；D4a 过滤不足以挡 `ORIGINAL_PATH`/`HERMES_*` 类 POSIX 合法名，建议允许清单方向。
- **run.sh 注册**：本测试未注册（run.sh 在 QA 冻结清单且 S1-007 分支已带注册 hunks，避免三向冲突）；显式运行 `bash script/test/deploy/edge-schema-install.test.sh`。待 S1-007 合并后由 SM 统一补登记。
- **合并拓扑**：与 S1-007 分支（839bd0b）文件级零交集（其 13 文件不含 xinfra.sh/install-edge.sh/本测试文件）；与 QA 分支在 script/test/deploy/ 目录仅同目录不同名新增，QA 的 `.gitattributes`（LF 防护）合并后将顺带保护本测试文件。
- **工作树遗留**：`deliverable/core/src/application/script/deploy/pids/` 运行期产物原样保留（未提交）；S1-008 L4 实例（44472）按其交接说明保留原状。
