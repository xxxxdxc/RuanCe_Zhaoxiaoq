# 实现说明

维护角色　Developer

轮次、任务及输入版本　S1 / S1-017（t_80531c4f，独立修复）；输入＝S1-015 缺陷移交与 DevOps 绕行配方（sprints/S1/runs/S1-015/，只读参照）、父卡 S1-016 复测结论（t_b99a1fac，decision=passed）、基线 `185efeda5fbf2e2630b4aac1e62ce420a00a772a`；无 QA test_sha（本卡 RED 为 Developer 自撰写 mock 探针，任务卡明示不必真起全栈；测试提交＝`41e0125`）。

## 关联任务、PR、基线与测试 SHA

- 关联任务　S1-015 部署链缺口（DevOps 移交第 68 条）→ 本卡独立修复；父卡 S1-016。
- PR　本地分支未推送 origin（凭据限制沿 S1-005 在案），推送后回填 PR 链接。
- `baseline_sha`　185efeda5fbf2e2630b4aac1e62ce420a00a772a
- `test_sha`　无（QA 冻结清单不适用本卡）；测试提交 `41e0125`（RED 探针 script/test/deploy/edge-schema-install.test.sh，24 断言终版 @`7d9ecf6`）
- 实现提交　分支 head `7d9ecf60c793213cc532ced7b3634b6b962f1fff`（feat/s1-017-edge-schema-install；实现本体 `c5d585c`）

## 失败复现、最小实现与 GREEN 记录

- **RED 复现（提交 41e0125，实现前基线树）**　命令 `bash script/test/deploy/edge-schema-install.test.sh`；探针以 mock docker/mvn/java 驱动真实 `bash script/xinfra.sh seed`（两栈形态、幂等重跑、core 已装 edge 未装共 4 场景 21+3 断言）。失败断言原文摘录：`FAIL A2 edge installer invoked exactly once (expected [1], got [0])`、`FAIL D1 edge installer targets sconnect_edge on the containers port (expected [jdbc:postgresql://localhost:28250/sconnect_edge], got [])`、`FAIL E1 sconnect_edge reports installed (queue table marker)` 等——**7 通过 / 14 失败，exit 1**，失败全部落在 edge 侧，core 侧行为（exit 0、core 安装器恰一次、幂等守卫）在 RED 中完好。日志 `sprints/S1/runs/S1-017/logs/RED-edge-schema-install.out`。
- **最小实现（提交 c5d585c）**　`script/deploy/install-edge.sh`（新）：暂存 edge dao sql/cql 于 core data 目录之上（DevOps 绕行配方同款叠层）→ `mvn -o -pl application dependency:build-classpath` 解析 edge 模块 classpath → JDK argsfile（镜像 install.sh 的 Windows 处理）→ `java @… com.sconnect.server.ScEdgeInstallApplication --install.data_dir=<stage> --server.port=0`；端口映射按 `SX_PROFILE` 选 `C_`/`D_` 前缀（新代码即 profile 感知，与 S1-007 对 install.sh 的 D3 修复文本零交集）。`script/xinfra.sh`：新增 `edge_database_initialised()`（`sconnect_edge` 库 `to_regclass('public.queue')` 守卫）；`do_seed` 改为 core/edge 独立守卫、独立安装器。
- **GREEN（提交 c5d585c）**　同一命令 **21/21、exit 0**（`logs/GREEN1-edge-schema-install.out`）；邻近回归变体后终版 **24/24、exit 0** @`7d9ecf6`（`logs/GREEN2-final-suite.out`）：demo（默认与显式 `--profile=containers`）/dev（`--profile=dev`）两栈形态、二次 seed 幂等、core 已装 edge 未装补装、暂存 sql 逐字节等于 edge dao 资源、classpath 含 edgeruntime application target/classes、datasource URL 随 profile 正确（28250/28150）。
- 新增/修改的开发单测　`script/test/deploy/edge-schema-install.test.sh`（新增，24 断言；未注册 run.sh——该文件在 QA 冻结清单且 S1-007 分支已带注册 hunks，显式运行，登记留 SM 合并后统一处理）。QA 冻结资产未改动（本分支自基线新建，基线树无 QA 测试文件；scope.sh 证实受保护路径零触碰）。

## 重构差异、复跑、单测、Lint 与架构结论

- **重构轮**　无代码重构：install-edge.sh 与 install.sh 的自包含重复为刻意形态（抽共享函数须修改 install.sh＝S1-007 未合并分支 hotspot，卡片范围排除）。最终套件复跑（GREEN2）即差异复跑：24/24、exit 0。
- **架构 Lint 复检（SDP 6.1.3 格式，命令 `bash script/check/architecture.sh --base 185efeda --report sprints/S1/runs/S1-017/logs/ARCH-recheck.report`，受检提交 `7d9ecf6`，有效基线 `185efeda`，ARCH 规则 v1，exit 0）**
  - 规则编号　ARCH-01／提交号 `7d9ecf60c793213cc532ced7b3634b6b962f1fff`／检查命令与规则版本　上行命令（ARCH 规则 v1）／结果　通过／违规位置　—／修复提交　—／复检结果　通过／证据链接　—
  - 规则编号　ARCH-02／提交号　同上／检查命令与规则版本　同上／结果　通过／违规位置　—／修复提交　—／复检结果　通过／证据链接　—
  - 规则编号　ARCH-03／提交号　同上／检查命令与规则版本　同上（含 `--base`，判新增边）／结果　通过／违规位置　—／修复提交　—／复检结果　通过／证据链接　—
  - 报告全文　`logs/ARCH-recheck.report`；清洁工作区约束经临时移出运行期 pid 文件满足（sha256 备份/字节级还原核验 OK）。
- **scope.sh**　`bash script/check/scope.sh --base 185efeda --allow script/xinfra.sh --allow script/deploy/install-edge.sh --allow 'script/test/deploy/**' --allow 'sprints/S1/runs/S1-017/**'` → exit 0（7 个改动文件全命中，受保护路径 standards/**、.github/**、tests/**、SDP.md、doc/baselines.md 零触碰）。
- **scripts.sh**　`bash script/check/scripts.sh` → exit 0（Script pairs are consistent）。
- **freeze.sh**　不适用：本卡无 QA 冻结清单（无 test_sha 绑定对象）；`freeze.py --self-test` 16/16 通过仅证工具健康。正式 `--manifest/--base/--results` 校验留 QA 对候选部署版复核。
- 跳过的检查项与原因　install-edge.sh 真实 java/mvn 端到端未在本机执行（mvn 壳损坏需垫片＋edgeruntime 未编译＋需可写空库）；调用语义已由 DevOps S1-015 真实绕行验证（95 表落位含 queue），本卡探针验证链路接线/守卫/env 映射/argsfile 形态。未验证项在下节登记。

## 影响范围、回滚与未验证项

- **改动文件**　`script/xinfra.sh`（守卫+do_seed 接线）、`script/deploy/install-edge.sh`（新增）、`script/test/deploy/edge-schema-install.test.sh`（新增）、`sprints/S1/runs/S1-017/**`（证据）、`sprints/S1/implementation.md`（新建）。影响模块＝部署链 seed 流（demo 与 dev 两栈共享）；生产 Java/前端代码零改动。
- **回滚方式**　revert 分支三个实现/测试提交（41e0125 之后），或 SM 不合并本分支——基线行为不受影响（改动全部增量、无删除性变更；do_seed 对 core 的既有分支逻辑保持原语义）。
- **未验证项**　① install-edge.sh 真实端到端（见上）；② xinfra.ps1 的 PowerShell seed 未接线（基线形态，超出卡片 sh 链范围，移交后续卡）；③ 生成 env 残留宿主键加固（任务 3 按卡片仅记录证据：循环覆盖成立，但 ORIGINAL_PATH/HERMES_* 类 POSIX 合法键连 D4a 过滤也放行——S1-007 合并后由 SM 立卡，`logs/env-sanitizer-edge-coverage.out` 为据）。
- **已知风险与后续责任**　合并拓扑：与 S1-007 分支文件级零交集（其 13 文件不含本卡改动文件）；与 QA 分支在 script/test/deploy/ 仅同目录不同名新增。QA 部署版复测时 `xcontainers.sh up --seed` 应一次完成 core+edge 双 schema（候选 edge 启动即查 queue 的行为在 S1-015 已实证，本卡补齐其前提）。推送 origin 与 PR 创建：凭据限制在案，由 SM 安排后回填链接。
