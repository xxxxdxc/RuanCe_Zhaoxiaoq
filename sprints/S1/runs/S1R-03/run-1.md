# S1R-03 run 1 — AUD-09 PII 日志脱敏（AC04）+ AUD-10 run_id 请求级关联：RED 复现 → 实现 → GREEN → 复跑 → 检查

角色　Developer（看板 t_1ded8dfb；父卡 S1R-02 t_1d933119 已完成，单机串行合规）
日期　2026-12-28
分支　`feat/s1r03-pii-runid-correlation`（自基线 `feat/s1-008-pbi001-pbi004-nine-node` @ `f903e4a` 新建，本地，按 SM 禁推条款全程未 push）
候选基点　`f903e4a1e33f2bad13575c39d369a48ff892f210`（与 QA S1R-02 RED 判定所用候选同 SHA）
test_sha　`c3c9f9b3a3fe13741bb8c83c144f2f0f41dcfab3`（QA r3 冻结，分支 `test/s1-remediation-r3` @ c3c9f9b；清单 `freeze-s1-remediation-r3.json` @ bb5b21e）

## 0. 结论速览

- r3 冻结 17 用例在修复树上 **17/17 GREEN、0 跳过**（L3 9 + L4 7 + L5 1），QA 7 条 RED 断言全部转绿；另完成应用模块回归 46/46（含既有 Controller/Service 契约测试）与自有单测 L3 6/6、L2 3/3。
- RED 三面复现与 QA S1R-02 **逐条同名单**：L3 3 失败（PII INFO/WARN×2 + 失败路径 run_id×1）、L4 3 失败（404 run_id + 授权/403 日志邮箱×2）、L5 1 失败（预览区原文渲染邮箱）。
- scope / architecture 检查 exit 0；webconsole typecheck exit 0。
- 全程无 git push/gh（SM 禁推条款 2026-12-28 合规）。

## 1. 输入与祖先核对（SM 恢复增量②③执行）

- 祖先实测：`2c9b40a`（S1-007）∈ `f903e4a`（git merge-base --is-ancestor 通过）——本卡自 `f903e4a` 续建，不叠加 007 分支；`f903e4a` 非 r3 测试分支祖先（merge-base `b8d8aba`），QA r3 资产以文件级原样检出方式引入（见 §2）。
- r3 冻结 4 新文件以 `git checkout c3c9f9b -- <path>` 原样检出，HEAD blob 内容 sha256 与冻结清单逐位一致：

| 文件 | HEAD blob sha256 | 清单值 |
|---|---|---|
| SimulationControllerPiiMaskingTest.java | `2228f0abbd38b000049df68e299fd02fc00c1ca8f8ba5ef79ed5b48cbb812de6` | 一致 |
| SimulationControllerRunIdCorrelationTest.java | `0d82782825b34502042c8633e78bdad039981645fe88a6bcadd52b7bebf357a0` | 一致 |
| simulation-runid-pii-r3.test.mjs | `6881e5591d2442c78ec4c5f9dce6ff2f54e5c8f4510ffb4f9bd2d3047158284b` | 一致 |
| simulation-pii-r3.e2e.mjs | `2ae4968a484d37d6e02dec5c504861778216122042d49294aefa4724bae74532` | 一致 |

（勘验注记：磁盘检出版 CRLF 不可直接哈希——摘要一律走 `git cat-file blob`，与 QA S1R-02 教训同口径。）

- **run.sh 处理（偏离声明）**：QA r3 分支的 run.sh 基于 S1-007 之前的 QA 线（含 S1-007 hunks 缺失），整体 cherry-pick 必冲突。本卡按 S1R-04 预定裁决（「run.sh 以 S1-007 修复保留 + r3 注册行为准」）取 f903e4a 版 run.sh（S1-007 完整保留）**仅叠加 r3 注册行 hunk**（application 行追加 `SimulationControllerPiiMaskingTest,SimulationControllerRunIdCorrelationTest`，与 QA r3 的注册行逐字符相同）。因此本分支 run.sh blob ≠ 清单冻结值 `e154aee6…`，差异=且仅=S1-007 hunks；冻结断言零触碰。S1R-04 集成时与 QA r3 分支的 run.sh 冲突按同一裁决可机械解决（双方注册行相同）。
- r2 七冻结文件在本分支 HEAD 与 f903e4a 零差异（`git diff f903e4a HEAD -- <6 文件>` 空；e2e 九节点文件属 QA r2 修订版差异，由 QA 线在 S1R-04 引入，非本卡范围）。

## 2. RED 复现（实现前，与 QA S1R-02 同断言）

QA r3 判定口径：17 用例 = 7 RED + 10 GREEN。本卡修复前三面复现结果：

| 层 | 命令（要点） | 结果 | 原始输出 |
|---|---|---|---|
| L3 | `mvn.cmd -Dmaven.gitcommitid.skip=true -f deliverable/core/src/pom.xml -pl application -Dtest='SimulationControllerPiiMaskingTest,SimulationControllerRunIdCorrelationTest' -DfailIfNoSpecifiedTests=false test`（在线模式，沿 S1-006/S1-016 偏差 2/3；缺陷树=本分支 a4d5ff5，产品代码仍为 f903e4a 原状） | 9 用例 **3 失败** exit 1：`successfulRunLogDoesNotContainUserEmail`、`deniedRunLogDoesNotContainUserEmail`、`kernelFailureStillEmitsRequestRunIdInLog`——失败断言文本与 QA `L3-r3-newtests.out` 同文 | `logs/L3-r3-red.out` |
| L4 | `S1_CORE_LOG=<28180 候选实例运行日志只读路径> S1_API_BASE=http://localhost:28180 node --test --test-reporter=tap script/test/simulation-runid-pii-r3.test.mjs`（S1R-01 固化链实例 @f903e4a，同源方法） | 7 用例 **3 失败** exit 1（pass 4 / fail 3 / skip 0，与 QA 完全一致）：404 失败日志零 run_id 可关联、授权运行增量含 `user=tenant@sconnect.org` 原文、403 拒绝增量含 customer 邮箱原文 | `logs/L4-r3-red.out` |
| L5 | `PLAYWRIGHT_CORE_PATH=<qa-s1016-candidate> S1_UI_BASE=http://localhost:3001 S1_E2E_USER=tenant@sconnect.org node --test --test-reporter=tap script/test/ui/simulation-pii-r3.e2e.mjs`（3001 preview 候选 dist 链） | 1 用例 **1 失败** exit 1：`仿真预览区不得包含账号邮箱原文`，命中上下文含 `tenant@sconnect.org` 原文渲染（#simulation-preview 内 preview-identity 块） | `logs/L5-r3-red.out` |

RED 合计 **7 条，与 QA S1R-02 判定逐条同名单、同断言、同失败消息**（SDP 5.3 判定表第 1 行，有效 RED）。10 条 GREEN 基线用例复现期同通过（见各输出 pass 计数），未虚报 RED。

## 3. 实现（提交 ea55685）

AUD-09（日志/响应/页面 PII 脱敏）：

1. 新增 `controller/SimulationUserRefMasker`（包私有工具类）：`userRef = "u-" + SHA-256(email)[0..6字节] 12 hex`，email 缺失回退 user id；确定性映射、不可逆推、不含邮箱任何子串。
2. `SimulationController` 运行 INFO 行与拒绝 WARN 行 `user=<email>` → `userRef=<masked>`；运行日志行保留 `run_id=` 前缀格式（L4 正则契约不变）。
3. 前端新增 `views/preview/mask-account.ts`：演示账号白名单映射（tenant/customer@sconnect.org → 演示租户/客户账号，smoke.sh 同源公开值），其余邮箱渲染「本地部分前两位 + *** + 域名」；`simulation.vue` 预览区登录状态改用掩码名。应用外壳账号菜单为展示层观察项（QA 口径），本卡不动。
4. 响应面：控制器从不向响应写邮箱（基线已 GREEN），修复后响应仍零邮箱（L4 断言保持）。

AUD-10（run_id 请求级生成与贯穿）：

1. `runId = UUID.randomUUID()` 前移至 **收到请求时、调用服务前**（权限检查后、`simulationService.run` 前 mint；请求体 `run_id` 仍被忽略——控制器只读 case_id）。
2. 失败路径：服务调用包 `try/catch (SconnectException | RuntimeException)`，失败记 `Simulation run failed: run_id=…, userRef=…, case=…, error=…` 后原样重抛（状态/errorCode 映射不变：400/31、404/32、5xx/GENERAL）。
3. 服务/内核阶段：控制器以 SLF4J MDC（key `run_id`）在同一请求线程发布 run_id，`SimulationService.run` 内核派发处新增 `Simulation kernel dispatch: run_id=…, case=…` 日志行（finally 清除，无跨请求继承）。**服务公共签名 `run(String)` 保持不变**——冻结 L3 以 `when/verify(simulationService).run("ieee9_wscc")` 单参桩定契约，改动签名即破坏冻结测试；MDC 为不扩签名携带请求级标识的标准机制。MDC key 字面量在服务侧复制持有并注释配对关系（服务不得 import controller 包，ARCH-01）。
4. 页面 run_id 渲染（`[data-testid="run-id"]`）基线已具备，修复后同值（响应=控制器日志=内核派发日志=页面，见 §4 抽查）。

自有单测（非冻结资产，未登记 run.sh——冻结清单文件不可改，登记提议移交）：

- `controller/SimulationUserRefMaskerTest`（6 用例：确定性/格式/不含邮箱/互异/无邮箱回退/null 兜底），显式 `mvn -Dtest=SimulationUserRefMaskerTest` 运行。
- `script/test/simulation-mask-account.test.mjs`（3 用例，vm.SourceTextModule 加载 TS，沿 L2 harness 模式），显式 `node --experimental-vm-modules --test` 运行。

## 4. GREEN（修复树 ea55685）

| 层 | 命令 | 结果 | 原始输出 |
|---|---|---|---|
| L3 | 同 §2 L3 命令 + `SimulationUserRefMaskerTest` | **15/15**（冻结 9 全绿 + 自有 6）BUILD SUCCESS exit 0 | `logs/L3-r3-green1.out` |
| L3 回归 | 应用模块全部注册测试类（含 SimulationControllerTest/ServiceContractTest/ReapTest 等） | **46/46** BUILD SUCCESS exit 0 | `logs/L3-app-module-green1.out` |
| L4 | 本卡新实例（见 §6）：`S1_CORE_LOG=<本实例 core.log> S1_API_BASE=http://localhost:28195 node --test …` | **7/7、0 跳过** exit 0 | `logs/L4-r3-green1.out` |
| L5 | 本卡新 preview 3011：`PLAYWRIGHT_CORE_PATH=… S1_UI_BASE=http://localhost:3011 node --test …` | **1/1** exit 0（页面预览区=演示租户账号，无邮箱；响应零邮箱；run_id 渲染） | `logs/L5-r3-green1.out` |

页面↔控制器日志↔内核日志同值抽查（`logs/core.log` 现场行，另存 `logs/spotcheck-runlog-lines.txt`）：

```
Simulation kernel dispatch: run_id=788fee42-bb9f-407d-8cf8-6babef5d6668, case=ieee9_wscc
Simulation run: run_id=788fee42-bb9f-407d-8cf8-6babef5d6668, userRef=u-35701aa8acca, case=ieee9_wscc, converged=true, node=5, voltage_kv=336.5379, elapsed_ms=249
Simulation run failed: run_id=f95e27c6-8d8d-4bd1-a415-57ad2fa2210d, userRef=u-35701aa8acca, case=no_such_case_r3, error=Unknown simulation case: no_such_case_r3
Simulation run denied: userRef=u-0eb9f20902be lacks SIMULATION:WRITE
```

- 控制器行与内核派发行 run_id 逐字符相同（788fee42…）；失败路径（404）同请求级 run_id 可关联（AUD-10 验收面）；userRef 稳定（tenant 两次运行同 `u-35701aa8acca`）；**实例全日志 grep 邮箱 0 命中**。

## 5. 重构评审与复跑

- 评审结论：实现保持最小单路径（掩码单工具类、run_id 单点 mint、MDC 单键），无行为性重构空间；MDC key 双处字面量为 ARCH-01 约束下的既定设计（已注释）。无独立重构提交（沿 S1-008「服务端保持最小无独立重构轮」先例，如实记录）。
- 复跑（评审后原样代码）：L3 15/15（`logs/L3-r3-refactor-rerun.out`）、L4 7/7（`logs/L4-r3-refactor-rerun.out`）、L5 1/1（`logs/L5-r3-refactor-rerun.out`），全部 exit 0。
- webconsole `pnpm -F webconsole typecheck`（vue-tsc）exit 0（`logs/ui-typecheck.out`）；dist 全量重建 exit 0（`logs/ui-build.out`）。

## 6. 环境与实例（验证期资源）

- L4 RED：28180 = S1R-01 固化验收链候选实例（s1015-candidate-src @f903e4a，只读使用：登录+API+日志只读增量窗口 `S1_CORE_LOG=…/s1015-candidate-src/script/deploy/logs/core.log`），未做任何写操作、未动 28180 进程；3001 preview 同链只读使用。
- L4/L5 GREEN 实例（本卡新建，S1-008 配方复用）：
  - core 28195：`use_profile dev` 之后固定 `CORE_HTTP_PORT=28195`，source `script/deploy/env/core.env`，再以 `-Dspring-boot.run.arguments="--server.port=28195 --integrations.rpc.port=29090 --edges.rpc.port=27070"` 覆盖硬编码 RPC 端口；内核解释器只读引用 devops `.venv-sim`（`SIMULATION_PYTHON_EXECUTABLE`/`SIMULATION_PYTHON_SCRIPT` 绝对路径覆盖）；`xaccount` 与 devops 版 sha256 逐位一致（无需同步）；dev 基础设施 8 容器 healthy；启动 54s，实例日志 `script/deploy/logs/core.log`，pid 记录 `script/deploy/pids/core-28195.pid`（Hermes 会话 proc_0680af7b8d07）。
  - preview 3011：`apps/console` 重建 dist 后 `VITE_XY_TARGET=http://localhost:28195 pnpm exec vite preview --port 3011 --strictPort --host 0.0.0.0`（会话 proc_84e197ce2cf7）；经 3011 代理 `/api/noauth/setup/state` → READY 实证转发。
  - 用后处置（实测结果）：验证完成后尝试停止——`pnpm exec` 包装与 mvn 包装会话结束，但 Windows 下链杀父不杀子（在案先例），**孤儿进程仍在运行并留档**：core java winpid **19736**（监听 28195/29090/27070，本卡修复构建 @ea55685）、preview node winpid **35264**（监听 3011，本卡 dist，代理→28195）。二者均为验证期测试端口（验收链 28180/3001/28181 不受影响，留守监控不受影响）；本机 MSYS kill 对 winpid 无效、`taskkill /F` 受无人值守审批门限制——处置配方移交操作方：`taskkill /F /PID 19736 /T`、`taskkill /F /PID 35264 /T`（或复用 `script/deploy/pids/core-28195.pid` 定位）。`logs/preview-3011.out` 提交 blob 为收口时点快照；孤儿存活期间磁盘文件可能继续增长，属运行期现象。残留文件（core.log/pids）为运行期产物，不提交。

## 7. 检查（scripts/scope/ARCH）

- scope：`bash script/check/scope.sh --base f903e4a --allow <10 glob>` → **exit 0**（12 改动文件全命中；受保护路径 standards/**、.github/**、tests/**、SDP.md、doc/baselines.md 零触碰）。证据：`logs/check-scope-pre-evidence.out`（12 产品/测试文件）；证据归档后终态复跑 `logs/check-scope-final.out`（30 文件含证据，exit 0）。
- 架构：`bash script/check/architecture.sh --base f903e4a` → **exit 0**，ARCH-01/02/03 全部「结果: 通过 / 复检结果: 通过」。正式记录=实现提交 `ea55685`（`logs/check-architecture.out`）；证据归档提交 `addeec5` 上复检同通过（`logs/check-architecture-final-head.out`，提交号 addeec5——其后仅证据文件追加提交，不影响受检源码/规则面）。勘验注记：检查要求 `deliverable/core/src` 工作区干净——运行残留目录（S1A-02 裁定保留的内核 pid 残留）两次均按「临时移出 scratch → 检查 → 原位移回」处置，文件字节未动，如实记录。

## 8. 偏差、未验证项与移交

1. **run.sh 偏差声明**：本分支 run.sh = S1-007 版 + r3 注册行（≠ QA 清单冻结 blob `e154aee6…`，差异=且仅=S1-007 hunks）。冻结断言零改动；S1R-04 集成冲突按预定裁决机械解决。
2. **本卡未跑**：L1 内核参考、L2 数据层、r1/r2 既有 L4/E2E 冻结套件——本卡改动不触及对应资产（服务校验器、数据层、九节点用例零变更），最终全套验证由 **S1R-06 在 S1R-04 统一集成候选**执行，不得以本卡结果拼接。
3. **登记提议（移交维护方）**：`SimulationUserRefMaskerTest`、`script/test/simulation-mask-account.test.mjs` 登记进 `script/test/run.sh` module_tests/ui 套件（run.sh 属 r3 冻结清单，本卡不可改；现以显式命令运行，已入 §4/§5 日志）。
4. **401 附加发现（S1R-02 移交）**：refreshToken→500、裸 token→404、401/11 文案口径三项不在本卡授权范围，维持 QA S1R-02 移交状态。
5. **展示层观察项**：app 外壳账号菜单仍显示登录邮箱原文（QA r3 口径=观察项不作断言，移交 Architect 做展示层口径确认）；仿真权限授权页（SimulationPermissions 路由）管理数据面含被授权用户邮箱，属授权管理业务数据展示，不在 AUD-09 运行页面口径内，一并提请 Architect 确认。
6. **权限约定**：全程无 git push/gh（SM 禁推条款）；本卡两提交 + 证据提交均本地。

## 9. 证据索引（sprints/S1/runs/S1R-03/）

| 文件 | 内容 |
|---|---|
| run-1.md | 本记录 |
| logs/L3-r3-red.out | L3 RED：9 用例 3 失败 BUILD FAILURE（与 QA 同名单） |
| logs/L4-r3-red.out | L4 RED：7 用例 4 pass 3 fail（28180 只读复现） |
| logs/L5-r3-red.out | L5 RED：预览区原文渲染邮箱命中上下文 |
| logs/L3-r3-green1.out | L3 GREEN 15/15（冻结 9 + 自有 6） |
| logs/L3-app-module-green1.out | 应用模块注册测试回归 46/46 |
| logs/L4-r3-green1.out | L4 GREEN 7/7（28195 实例） |
| logs/L5-r3-green1.out | L5 GREEN 1/1（3011 preview + 28195） |
| logs/L3-r3-refactor-rerun.out / L4-r3-refactor-rerun.out / L5-r3-refactor-rerun.out | 重构评审后复跑（全绿） |
| logs/spotcheck-runlog-lines.txt | 页面↔日志同值/失败路径/拒绝路径现场行摘录 |
| logs/ui-build.out / logs/ui-typecheck.out | dist 重建 exit 0 / vue-tsc exit 0 |
| logs/check-scope-pre-evidence.out / logs/check-scope-final.out | scope 检查 exit 0 |
| logs/check-architecture.out | ARCH-01/02/03 通过（SDP 6.1.3 格式） |
| logs/preview-3011.out | 本卡 preview 服务日志（启动头） |
