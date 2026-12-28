# S1R-02 run 1 — r3 测试补充与有效 RED（AUD-08/09/10/11）

任务: t_1d933119（S1R-02）｜执行: QA run 1（2026-12-28 13:0x–13:5x）｜模式: 组长指令六 + 审计 AUD-08/09/10/11 修复方案 + SM 恢复增量①–⑥（2026-12-28 12:52）

候选源: `feat/s1-008` @ `f903e4a1e33f2bad13575c39d369a48ff892f210`（DevOps S1R-01 固化验收链 28180+3001 在位，健康留守中）。
测试版本: r3 分支 `test/s1-remediation-r3`（自 r2 分支 `test/s1-005-nine-node-metadata-r2` 续，基点 b306218；r2 七冻结文件零改写）。
需求/契约口径: S1 r2 三件套（`integration/d1-architect @6c255bf`）+ **S1R-10 AC↔TC 映射表（architect `58a3ad8`）**——SM 增量⑥的「先对照再冻结」已执行：r3 断言口径全部取自映射表 §2.5（通用脱敏）/§2.6（失败 run_id 逐类表与三条使用规则）/§2.7（vm_pu 落 L3/L4、L2 三键=展示层收窄）/§4（R3-a…f 计划映射）。

## 0. 基线完整性核验（开工前）

- 工作区检出分支树与 `17b237db` 对 7 冻结文件路径 `git diff` 为空（test 文件零差异）。
- 冻结清单摘要按 **blob 内容（LF）** 计：`git show 17b237db:<path> | sha256sum` 与 r2 manifest 逐位一致（注意：工作区文件为 CRLF 检出，直接 sha256sum 磁盘文件会误报 DIFF——S1R-02 勘察教训，核验必须走 blob）。
- run.sh：分支 blob = `ca594c35…`（=r2 冻结值）；候选树 f903e4a blob = `e549954c…`（S1-007 合法 hunks，与 r2 manifest 注记一致）。

## 1. r3 新增资产（只增不改）

| 文件 | 内容 | 对应 |
|---|---|---|
| `deliverable/core/src/application/src/test/java/com/sconnect/server/controller/SimulationControllerPiiMaskingTest.java` | TC-12 日志/响应 PII（Logback ListAppender 捕获，探针标记邮箱）+ TC-13 TENANT_ADMIN/CUSTOMER_USER 反例 + `verifyNoInteractions` 零调用计数 | R3-a / R3-b |
| `deliverable/core/src/application/src/test/java/com/sconnect/server/controller/SimulationControllerRunIdCorrelationTest.java` | TC-14 失败路径 run_id 日志关联 + 未收敛 200 run_id + TC-15 响应==日志行 / 伪 run_id 忽略 | R3-c / R3-d |
| `script/test/simulation-runid-pii-r3.test.mjs` | L4：伪 run_id 忽略、响应↔core.log 行严格相等、404 失败日志增量 run_id、非 200 错误结构矩阵（400/31、404/32、401/10、403/20，不作 run_id 断言）、vm_pu 契约面、日志文件面 PII（S1_CORE_LOG 增量窗口） | R3-a/c/d/f |
| `script/test/ui/simulation-pii-r3.e2e.mjs` | L5 页面面：真实运行后 `#simulation-preview` 与运行响应不含账号邮箱；app 外壳账号菜单只记 diagnostic 不作断言（观察项移交 Architect） | R3-a |
| `script/test/run.sh` | **仅追加** module_tests application 行注册 2 个新 L3 类（SDP 6.1.1 注册要求）；其余零改动，冻结命令语义无影响 | — |
| `sprints/S1/test-cases.md` §5 / `sprints/S1/test-plan.md` §8 | r3 用例定义、判据、口径登记与结果（只增章节） | — |

## 2. 执行与结果（17 用例 = 7 RED + 10 GREEN + 0 跳过）

### L3（候选源工作区 `qa-s1016-candidate @f903e4a1`，mvn.cmd 直调/在线，沿 S1-006/S1-016 偏差）

- 命令：`mvn.cmd -Dmaven.gitcommitid.skip=true -f deliverable/core/src/pom.xml -pl application -Dtest=SimulationControllerPiiMaskingTest,SimulationControllerRunIdCorrelationTest -DfailIfNoSpecifiedTests=false test`
- 结果：9 run，**3 FAILURE**（有效 RED）+ 6 pass。
- **关键：L3 必须在候选树执行**——首轮误在 qa 工作区（test 分支基线树）编译出基线版控制器（无 run_id 注入、旧日志格式），输出已改名 `L3-r3-newtests.baseline-tree-INVALID.out` 留档、**不作 RED 依据**（环境/树错误，非功能 RED）。测试文件复制入候选树运行后已移出恢复原状（运行副本存 `tools/L3-candidate-tree-run-copy-*.java`，sha256 与提交版一致）。

RED×3 原始失败断言（`logs/L3-r3-newtests.out`）：
1. `successfulRunLogDoesNotContainUserEmail`：actual `"Simulation run: run_id=57aae31c-4f9f-441d-99d3-a2571a85463e, user=pii.probe.r3@sconnect-demo.invalid, case=ieee9_wscc, …"` not to contain 邮箱 —— **AUD-09 INFO 行**。
2. `deniedRunLogDoesNotContainUserEmail`：actual `"Simulation run denied: user=pii.probe.r3@sconnect-demo.invalid lacks SIMULATION:WRITE"` —— **AUD-09 WARN 拒绝行**（审计点名的 :84-90 之外第二处泄漏点）。
3. `kernelFailureStillEmitsRequestRunIdInLog`：`Expecting value to be true but was false`（服务抛 GENERAL 后捕获日志无任何 UUID v4）—— **AUD-10 失败路径**。

### L4（28180 实测，S1_CORE_LOG=候选实例运行日志，只读增量窗口）

- 命令：`S1_CORE_LOG=<core.log> node --test --test-reporter=tap script/test/simulation-runid-pii-r3.test.mjs`
- 结果：7 用例，**3 fail（有效 RED）** + 4 pass + 0 skip。
- RED：`内核域失败（404）后日志仍可关联请求级 run_id`（候选 404 窗口日志零行——连 Simulation 行都无）；`授权运行的日志增量…邮箱原文`（core.log 增量含 `Simulation run: … user=tenant@sconnect.org` 原文）；`权限拒绝（403）的日志增量…邮箱原文`（`Simulation run denied: user=customer@sconnect.org` 原文）。
- GREEN：伪 run_id 忽略；成功响应 run_id==日志行（TC-11 日志面自动化落地）；错误结构矩阵 400/31、404/32、401/10、403/20（401→errorCode=10、403→20 实证，为 R3-e 判据背书）；vm_pu 契约面。

### L5（3001 vite preview，真实登录 + 真实运行）

- 命令：`PLAYWRIGHT_CORE_PATH=<qa-s1016-candidate 根> S1_UI_BASE=http://localhost:3001 node --test --test-reporter=tap script/test/ui/simulation-pii-r3.e2e.mjs`
- 结果：1 用例 **FAIL（有效 RED）**——`仿真预览区不得包含账号邮箱原文（命中上下文: …SConnect / 电网仿真 用 tenant@sconnect.org 仿真工程师 · 可运行仿真…）`——**页面预览区原文渲染账号邮箱**，AUD-09 页面面（S1R-03 修复口径「响应与页面同样不暴露」的直接证据）。
- 环境适配（探针实证，记录于文件头注释与 `tools/e2e-login-probe*`）：preview 构建为哈希路由（登录后 pathname 停留 `/auth/login`、hash 变 `#/home`），冻结 E2E 的 pathname 登录判据在 preview 下不适用；r3 文件改用「应用外壳导航出现（仿真工作台）」判据 + hash 路由优先、pathname 回退。登录按钮无 `type=submit`，回车提交（截图 `logs/e2e-login-probe.png`）。**此为 r3 新文件的适配，未改冻结 E2E。**

### 401 有控复现（R3-e，SM 增量⑤改法）

- `tools/401-repro.mjs` 于 28180 实测：正常登录 `token` 字段（564 字符，不回显）→ T1–T3 全 200（X-Authorization / Authorization 双头均通 + 真实仿真 200）→ **未复现 401**；T5 垃圾令牌 → 401/10 "Invalid username or password"（与验收员所见形态逐字一致）；T6 签名篡改 JWT → 401/11 "Token has expired"（401/11 形态实证可复现）；T9 customer → 403/20。
- **结论：操作问题（token/格式）高度可能，服务缺陷未复现**（与 AUD-08 假设一致且升级为实证；与 S1R-01 T8 两次独立印证）。详见 `401-root-cause-classification.md`（含逐形态矩阵、附加发现 A/B/C、人工复核清单）。

## 3. RED 判定与移交

- **7 条 RED 全部为有效 RED**（SDP 5.3 判定表第 1 行）：失败断言点名候选缺陷行为——AUD-09（五面：L3 INFO/WARN、L4 日志文件两处、L5 页面预览区）与 AUD-10（L3+L4 失败路径 run_id 不可关联）。无环境故障冒充（0 跳过；基线树误执行单列留档）。
- 10 条 GREEN 为补覆盖回归锁定（TC-13/TC-15/TC-16 在候选已通过 → 无需 RED，SDP 5.3 第 3 行，如实记录不虚报）。
- **test_sha**：`c3c9f9b3a3fe13741bb8c83c144f2f0f41dcfab3`（本分支第一笔提交，纯测试资产）；冻结清单 `sprints/S1/freeze-s1-remediation-r3.json`；Developer（S1R-03）在修复分支复现同断言失败后实现，GREEN 基线为修复后候选；最终全套验证由 S1R-06 在 S1R-04 统一集成候选执行。

## 4. 边界与合规

- r1/r2 冻结断言与 SC29 修订史零改写（§0 核验）；产品代码零修改（候选树测试文件运行后已移除恢复原状）。
- 401 复现限 28180 既有实例与公开演示账号（tenant/customer，smoke.sh 同源），未新建账号、未改权限；token 全程不回显不落盘。
- 单机串行：父卡 S1R-01 完成后开工；执行期间未占用 28200/demo 栈。
- **SM 禁推条款（2026-12-28）**：本卡全程无任何 `git push` / `gh` 操作，产物只本地提交；推送由 SM 汇总报组长批准。
- L4/T3 与复现脚本共产生 4 次真实仿真计算与 2 次登录（tenant/customer 各若干，见 401-repro.out）——组长指令六批准的只读标准复现窗口内。

## 5. 证据索引（sprints/S1/runs/S1R-02/）

| 文件 | 内容 |
|---|---|
| `401-root-cause-classification.md` | 人工 401 根因归类报告（结论：操作问题高度可能；附加发现单列） |
| `logs/L3-r3-newtests.out` | 候选树 L3 全文（mvn：Tests run 9, Failures 3——3 RED 原始断言） |
| `logs/L3-r3-newtests.baseline-tree-INVALID.out` | 基线树误执行留档（不作 RED 依据，树错误） |
| `logs/L4-r3-runid-pii.out` | L4 TAP 全文（7 用例：3 RED + 4 GREEN） |
| `logs/L5-r3-pii-e2e.out` | L5 TAP 全文（1 用例 RED，含命中上下文） |
| `logs/401-repro.out` | 401 逐形态矩阵原始输出（无 token 内容） |
| `logs/e2e-login-probe.png` + `tools/e2e-login-probe.mjs` / `tools/e2e-hashflow-probe.mjs` | preview 哈希路由与登录适配探针（一次性诊断，非冻结资产） |
| `tools/401-repro.mjs` | 401 有控复现脚本（只读标准复现） |
| `tools/L3-candidate-tree-run-copy-*.java` | 候选树运行副本归档（与提交版逐位一致） |

## 6. 安全自查与证据修正记录

- 首跑 `401-repro.mjs` 的掩码函数打印了 token 前 4 字符（JWT 通用前缀 `eyJh`，不含账号/签名信息）——虽无信息量，仍违反本卡「不回显 token」边界；**已修正为纯长度掩码并重跑**，`logs/401-repro.out` 现版本零 token 字符；全量 `grep eyJ` 复检证据目录通过（2026-12-28）。脚本修正发生在本卡提交前，历史输出未进入任何提交。
- 截图 `logs/e2e-login-probe.png` 为登录前/后页面壳，仅含公开演示账号名（tenant@sconnect.org，仓库 README/smoke.sh 同源公开值），无凭据。
