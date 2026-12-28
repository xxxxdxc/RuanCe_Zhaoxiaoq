# S1R-06 run 1 — 最终候选全套独立验证（54 + r3 17 + S1-013 + S1-017 + AC04/反例/401/E2E）

任务: t_daa68be6（S1R-06）｜执行: QA run 1（2026-12-28 19:56–20:3x，北京时间）
模式: 组长指令六 + 审计 AUD-04/08/11/16/19 + SM 恢复增量（12:52）+ 复验启动确认（19:51）｜边界: 单机串行父卡 S1R-05；SM 禁推条款全程合规（零 git push/gh）

## 0. 版本与环境绑定（QA 独立核对）

| 项 | 值 | 核对方式 |
|---|---|---|
| 候选 tested_sha | `07b92baa18c29fc67db37c29ab58b360b51a0655`（integration/s1-final 冻结点，tree 9bc4a29） | 父卡 S1R-05 handoff + `git rev-parse` 实测 |
| build_id | S1-B3-07b92baa（boot jar 24 清单聚合 sha256 89fa852b…；dist 751 文件 f7434b02…；index.html defa6285…） | devops `builds/S1-B3-07b92baa/manifest.md` + 3001 实出 index.html sha256 实测逐字节一致 |
| 镜像 | app `sha256:318ae30d…905e` / webconsole `sha256:de431e5a…4844` | manifest（本卡未重建，消费部署态） |
| 测试运行基线（AUD-19） | `185efeda5fbf2e2630b4aac1e62ce420a00a772a` | S1R-04 集成记录（七分支共同基点） |
| 最终 test_sha | `c3c9f9b3a3fe13741bb8c83c144f2f0f41dcfab3`（test/s1-remediation-r3） | 冻结清单 `freeze-s1-remediation-r3.json` |
| 统一环境 | 3001 vite preview（候选 dist）→ 28180 宿主机 core（S1R-05 部署，健康留守中）→ 宿主机内核 devops/.venv-sim（Python 3.13.7 + pandapower 3.5.6，core.log warm 行实测）+ compose infra 8 容器 Up healthy | 本卡实测：28180 setup/state 200、3001 200、docker ps、jps、core.log warm 行 |
| QA 执行树 | detached worktree `qa-s1r06-candidate @07b92baa`（非 developer/devops 工作区；全程零跟踪文件改动，收工时 `git status` 干净+已知 lefthook.yml 未跟踪项） | 本卡创建并核验 |

**L0 冻结完整性（blob 级，`logs/L0-frozen-integrity.out`）**：
- 候选树 r3 冻结清单 11 文件 **10/10 SAME** + run.sh = S1R-04 §5 记录的预期偏差值（内容 sha256 `ceeeffba…72df8c` = S1-007 hunks + r3 注册行，逐字一致）。
- 候选树 S1-012 r2 测试与 `089d9d80` 逐位一致（git blob d36d429c… 两侧全同）；S1-017 终版测试与 `7d9ecf6` 逐位一致（blob 966da25a… 两侧全同）。
- QA 工作区（bb5b21e）r3 测试资产与冻结点 c3c9f9b 逐位一致；r2 冻结点 17b237db 的 54 项承载 6 文件在候选树逐位一致（防拼接双记）。
- L1 参考判据 PYPOWER reference 与 r2 清单 reference_version 一致（collect 16 ID 与冻结清单逐一对应，`logs/L1-collect.txt`）。

## 1. 执行结果总览（四态：通过/失败/跳过/未测）

| # | 范围 | 层 | 执行/通过/失败/跳过 | 判定 |
|---|---|---|---|---|
| 1 | 原 54 项（r2 用例 ID @r3 分支原样承载）完整复跑 | L1 | 16/16/0/0 | **通过** |
| 1 | 同上 | L2 | 15/15/0/0 | **通过** |
| 1 | 同上 | L3 | 10/10/0/0（Tests run 10, Failures 0, BUILD SUCCESS） | **通过** |
| 1 | 同上 | L4 | 7/7/0/0 | **通过** |
| 1 | 同上 | L5 | 6/6/0/0（顶层；32/32 子例） | **通过** |
| 2 | S1-013 独立验证（S1-012 r2 测试 089d9d80） | deploy | 7/7/0/0（exit 0，0 assertion failed） | **通过** |
| 3 | S1-017 独立验证（终版测试 7d9ecf6） | deploy | 24/24/0/0（exit 0；首轮并发窗口 15 失败留档见 §4.2） | **通过**（权威=串行复跑） |
| 4 | r3 新增 17 项（S1R-02 冻结） | L3 | 9/9/0/0（5+4，BUILD SUCCESS） | **通过**（含 7 条修复前 RED 全部转 GREEN） |
| 4 | 同上 | L4 | 7/7/0/0 | **通过** |
| 4 | 同上 | L5 | 1/1/0/0（部署链 3001 preview 本体） | **通过** |
| 7 | 401 受控复现（S1R-02 配方） | 诊断 | S0–T9 全形态执行，零 token 落盘 | §5（归类不变） |
| 8/9 | 真链路补充证据 | 链路 | via-3001 PASS + 内核日志关联表 | §6 |

**合计：原 54 项 54/54 全过、0 跳过、0 失败（本候选单一版本完整复跑，非拼接）；r3 17/17 全过；S1-013 7/7；S1-017 24/24。**

### 1.1 原 54 项逐层命令与证据

| 层 | 命令（执行树 qa-s1r06-candidate） | 日志 |
|---|---|---|
| L1 内核参考 | `devops/.venv-sim/Scripts/python.exe -m pytest script/simulation/test_nine_node_reference.py -q`（16 passed in 3.46s） | `L1-pytest-reference.out` / `L1-collect.txt` |
| L2 数据层 | `node --experimental-vm-modules --test --test-reporter=tap script/test/simulation-nine-node.test.mjs`（15 pass） | `L2-datalayer-tap.out` / `L2-npm-targeted-install.out` |
| L3 Java 契约 | `mvn.cmd -Dmaven.gitcommitid.skip=true -f deliverable/core/src/pom.xml -pl application -Dtest=SimulationServiceContractTest -DfailIfNoSpecifiedTests=false test`（Tests run 10, BUILD SUCCESS；在线模式沿 S1-006/S1-016 偏差 2/3） | `L3-java-contract.out` |
| L4 真实 API | `S1_API_BASE=http://localhost:28180 S1_API_USER=tenant@sconnect.org S1_API_NOAUTH_USER=customer@sconnect.org node --test …simulation-nine-node-api.test.mjs`（7 pass） | `L4-api-tap.out` |
| L5 E2E | `PLAYWRIGHT_CORE_PATH=<执行树> S1_UI_BASE=http://localhost:3005 S1_E2E_USER=tenant@sconnect.org node --test …simulation-nine-node.e2e.mjs`（6 顶层/32 子例全过） | `L5-e2e-tap.out` |

关键数值：逐节点相对误差 **0.0000%**（对照 PYPOWER 独立参考）；Bus 5 = 336.5379 kV；连续五次运行 Bus 5 全 336.5379（range=0）、耗时 280/288/273/290/295 ms、run_id 互异；400/404/401/403 原语义保持；E2E SC29 九节点表按编号 1→9、SC26 五组舍入边界（含 336.535→336.54 half-up）全过。

## 2. 任务项逐条对应（卡面范围 1–10）

| 卡面项 | 结果 | 证据 |
|---|---|---|
| 1. 原 54 项完整复跑（最终 test_sha；演进关系明确；零跳过） | **54/54 通过 0 跳过**（单一候选 07b92baa 单树执行；演进 r1 0e4e581→r2 17b237db（仅 SC29 断言范围）→r3 c3c9f9b（只增不改），54 用例 ID 在 r3 分支原样保留且候选树 blob 级一致） | §1.1 + `L0-frozen-integrity.out` |
| 2. S1-013 独立验证（S1-012 r2 测试 089d9d80 7/7） | **7/7 exit 0**（并发窗口与串行复跑均 7/7；r2 版免环境修正） | `S1-013-r2-test.out` / `S1-013-r2-test-serial.out` |
| 3. S1-017 独立验证（24 项冻结范围） | **24/24 exit 0**（串行权威；首轮并发窗口失败归类见 §4.2） | `S1-017-24test.out`（原始失败留档）/ `S1-017-24test-serial-rerun.out`（权威）/ `S1-017-diag-A-capture.out`（诊断） |
| 4. PBI-004 AC04 脱敏（日志/响应/页面；日志文件自动化断言 r3 TC-12） | **全过**：L3 响应面+控制器日志面（ListAppender 探针邮箱）GREEN；L4 core.log 增量窗口两面（授权运行/403 拒绝）GREEN；L5 部署链 3001 页面预览区 GREEN；附加全量 core.log（19:35 部署起）扫描：邮箱原文 0、eyJ 0 | `L3-r3-newtests.out` / `L4-r3-runid-pii.out` / `L5-r3-pii-e2e-3001.out` / `kernel-log-correlation.out` §A |
| 5. 未授权 TENANT_ADMIN 反例（403 + SimulationService.run 零次调用） | **通过**：`tenantAdminWithoutSimulationWriteIsRejectedWithZeroServiceCalls` GREEN（Mockito verifyNoInteractions 零调用计数）；customer 反例同 GREEN；L4 403/20 错误结构实测 | `L3-r3-newtests.out` / `L4-r3-runid-pii.out`（#4） |
| 6. 失败响应 run_id 与未授权零次计算验证（r3 负向） | **通过**：L3 `kernelFailureStillEmitsRequestRunIdInLog`（修复前 RED→GREEN）、`nonConvergedResponseContainsRunIdEqualToLogLine` GREEN；L4 未知算例 404 后日志增量仍含请求级 run_id GREEN；零调用=项 5 断言 | 同上 |
| 7. 401 受控复现（S1R-02 配方；归类根因；不回显 token） | **未复现 401 于标准路径**（T1–T3 全 200）；T5=401/10 "Invalid username or password"（与验收员所见形态逐字一致）、T6=401/11 "Token has expired"（签名篡改形态可复现）；归类维持 **操作问题（token/格式）高度可能、服务缺陷未复现**；token 零落盘（`grep eyJ`=0） | `401-repro.out` + §5 |
| 8. 九节点真实仿真 + 运行标识 + 收敛证据 | **通过**：5 次运行 Bus 5 全 336.5379（range=0）、run_id 互异（L4 #4）；core.log 全量 24 个 run_id 全部互异（各恰好 1 次）且 controller 行与 kernel dispatch 行同 id 关联、userRef 已脱敏 | `L4-api-tap.out` / `kernel-log-correlation.out` |
| 9. 浏览器→真实内核完整端到端（真实/模拟标记） | **通过**（分层标记见 §7）：真实链路=L5 #1（真实登录+真实运行→页面九节点表）、r3 TC-12 E2E（部署链 3001 preview 真实登录真实运行）、via-3001 全链 PASS（20:13:35 新 run 5eed2c34）；route 注入用例（#2–#6）单列标「模拟」（仅构造边界输入） | `L5-e2e-tap.out` / `L5-r3-pii-e2e-3001.out` / `via3001/via-3001-run.out` |
| 10. 测试基线口径写明 185efeda（AUD-19） | **已写入** `sprints/S1/test-plan.md` §9（基线 185efeda + 候选/test_sha/演进关系） | test-plan §9 |

## 3. r3 17 项逐条（对照 S1R-02 修复前判定）

| r3 用例 | 修复前（f903e4a，S1R-02） | 最终候选（07b92baa，本卡） |
|---|---|---|
| L3 成功运行日志不含探针邮箱（AUD-09 INFO） | RED | **GREEN** |
| L3 拒绝日志不含探针邮箱（AUD-09 WARN） | RED | **GREEN** |
| L3 运行响应不含账号邮箱 | GREEN | **GREEN** |
| L3 TENANT_ADMIN 403 + 零调用 | GREEN | **GREEN** |
| L3 CUSTOMER_USER 403 + 零调用 | GREEN | **GREEN** |
| L3 成功响应 run_id==日志行 | GREEN | **GREEN** |
| L3 内核失败仍发请求级 run_id（AUD-10） | RED | **GREEN** |
| L3 未收敛 200 run_id==日志行 | GREEN | **GREEN** |
| L3 请求体伪 run_id 被忽略 | GREEN | **GREEN** |
| L4 伪 run_id 忽略 | GREEN | **GREEN** |
| L4 成功响应 run_id==core.log 行 | GREEN | **GREEN** |
| L4 404 失败日志增量 run_id（AUD-10） | RED | **GREEN** |
| L4 非 200 错误结构矩阵（400/31·404/32·401/10·403/20） | GREEN | **GREEN** |
| L4 check_node.vm_pu 契约面（p.u. 6 位） | GREEN | **GREEN** |
| L4 授权运行日志增量无邮箱原文（AC04） | RED | **GREEN** |
| L4 403 拒绝日志增量无邮箱原文（AC04） | RED | **GREEN** |
| L5 部署链页面预览区+响应无账号邮箱（TC-12 页面面） | RED（f903e4a preview） | **GREEN**（07b92baa 部署链 3001 preview） |

## 4. 偏差与环境项（单列，不算失败不算 RED；全部留痕）

1. **E2E UI 形态**：54 项 L5 首跑打部署链 3001（vite preview，生产构建=哈希路由，S1R-02 已实证）→ 冻结 E2E 的 pathname 登录判据不可满足 → 6 例被测试自身「环境未就绪」门跳过（skip 签名逐例为 `waitForFunction: Timeout 60000ms exceeded`）。**证据修正披露**：原首跑日志因与权威复跑同名而被覆盖，现档 `L5-e2e-first-attempt-3001preview.out` 为**同条件真实复生产**（文件头注明，非原文件），skip 签名与首跑一致。**处置**：不改冻结测试、不动 DevOps 部署链——按冻结 run_command 的预设 UI 形态（vite dev server，S1-016 判定口径）在 QA 执行树起 dev server **3005**（`--strictPort`，代理 → 28180），复跑 **32/32 全过、0 跳过**。3001 preview 全程原样（健康监控在岗）。
2. **S1-017 首轮并发窗口失败**：首轮与 L3 mvn 编译（同候选树 19:58–20:00）及 S1-013 并行执行，场景 A（默认 profile）seed exit 1、15 断言失败（`S1-017-24test.out` 原文留档）。诊断：诊断副本（仅加状态转储，冻结文件零改动）单跑 **24/24**、场景 A seed_rc=0（`S1-017-diag-A-capture.out`）→ 归类**执行窗口环境干扰**（并发 mvn 编译 + 并行套件），非候选缺陷、非测试缺陷。**串行复跑（冻结原版）24/24 exit 0 = 权威判定**。局限注记：该测试 harness 的每场景状态目录复用（后跑场景覆盖前场景 state），首轮逐场景现场未能事后取證，已如实记录。
3. **S1-013 双跑**：并发窗口 7/7 + 串行复跑 7/7 一致（r2 版免环境修正，S1-016 修订结论复现成立）。
4. **L2 最小依赖**：npm --no-save 装 typescript@6.0.3 / vue@3.5.41 / playwright-core@1.66.1 于执行树根（S1-016 偏差 1 同配方，版本取自锁文件口径）；未改 package.json/锁文件。
5. **L3 在线模式 + mvn.cmd 直调**（S1-006/S1-016 偏差 2/3 沿用）。
6. **lefthook 副作用**：pnpm install prepare 钩子写执行树未跟踪 lefthook.yml（S1-011 判「接受并记录」已知项，留痕不清理）。
7. **内核 venv**：L1 与部署内核同源（devops/.venv-sim 只读引用；core.log warm 行实测=该 venv）。与 r2 清单 reference_version（pandapower 3.5.6 / Python 3.13.7）一致。
8. **via-3001 脚本落点**：复制 devops 版脚本至本卡 tools/ 执行（原卡区零写入）；DEMO_TENANT_PW 运行时注入（公开演示值）。

## 5. 401 受控复现（R3-e 复测确认，最终候选 28180 @07b92baa）

| # | 形态 | 结果 | 判读 |
|---|---|---|---|
| S0 | 正常登录 tenant | 200（token len=564，不回显） | 登录面正常 |
| T1 | `X-Authorization: Bearer <token>` | **200** | 标准用法通过 |
| T2 | `Authorization: Bearer <token>` | **200** | 双头均通 |
| T3 | `POST /api/simulation/run` | **200** converged=true run_id=104b2c44… | 真实仿真链路可用 |
| T4 | 无令牌 | 401/10 "Authentication failed" | 缺失令牌形态 |
| T5 | 垃圾令牌 | **401/10 "Invalid username or password"** | **与人工验收所见形态逐字一致** |
| T6 | 签名篡改 JWT | **401/11 "Token has expired"** | JWT 校验失败/时效形态可复现 |
| T7 | refreshToken 当 access token | 500/2（附加发现 A，沿 S1R-02 不变） | 非 401 |
| T8 | 裸 token 无 Bearer 前缀 | 404/32（附加发现 B，沿 S1R-02 不变） | 非 401 |
| T9 | customer 运行 | 403/20 | AC05 权限形态 |

**归类（维持 S1R-02 结论，在最终候选复测成立）**：操作问题（token/格式使用不当）高度可能；服务缺陷未复现。不构成 AC05 失败，不混入 AC 判定（诊断报告单列）。

## 6. 内核日志关联与 run_id 唯一性（项 8 补充证据，`kernel-log-correlation.out`）

- 本候选实例 core.log（19:35 部署起）controller `Simulation run:` 行共 **24 个 run_id，全部互异**（各恰出现 1 次）。
- 同一 run_id 同时出现在 `SimulationService` kernel dispatch 行与 `SimulationController` 运行行（请求级生成贯穿计算内核，AUD-10 修复实证）；样例：via-3001 run `5eed2c34-f19a-48dd-962f-ff22745f395e`、401-T3 run `104b2c44-57a9-49ff-8dff-627ba70ab9e3`。
- 日志账号字段为脱敏 userRef（tenant→`u-35701aa8acca`，customer→`u-0eb9f20902be`），零邮箱原文。

## 7. E2E 真实/模拟标记（项 9，对照映射表 §2.5 通用脱敏与 SRS 边界口径）

| 用例 | 链路 | 标记 |
|---|---|---|
| L5 #1 SC29/AC01/AC02/AC03 | 真实登录→真实运行（一次请求一次响应）→页面九节点表/Bus 5 | **真实** |
| L5 #2 PBI-004 元数据 | route 注入 fullResponse（元数据展示） | 模拟 |
| L5 #3 SC04 乱序 | route 注入乱序数组 | 模拟 |
| L5 #4 SC09-SC13 坏响应拒绝 | route 注入 23 类坏响应 | 模拟 |
| L5 #5 SC03/SC10 未收敛/服务异常 | route 注入失败响应 | 模拟 |
| L5 #6 SC26 舍入边界 | route 注入边界值 | 模拟 |
| r3 TC-12 页面面 | 部署链 3001 preview：真实登录+真实运行，断言页面预览区与响应无邮箱 | **真实** |
| via-3001-check | 部署链 3001→28180→内核：登录+运行全链（200/converged/UUIDv4/9 buses/bus5） | **真实** |

真链路判据不受模拟用例影响：真实标记用例全部走 浏览器/客户端 → 3001/3005 页面或代理 → 28180 → 宿主机内核（core.log 同 run_id 可查）。

## 8. 合规与边界

- 全程零 git push / 零 gh（SM 禁推条款）；产物仅本地提交于 `test/s1-remediation-r3`。
- 冻结资产零改写：r1/r2/r3 冻结文件 blob 级核验（L0）；诊断副本仅存于本卡 tools/ 并明确标注；候选树零跟踪文件改动。
- 单机串行边界：未触碰 28195/29090/27070（S1-008 L4 实例）、3011 外部 dev server、28200；3001/28180/infra 只读使用；3005 为本卡临时 E2E UI（收工停止）。
- 账号：仓库公开演示值 tenant/customer；401 复现不回显 token（`401-repro.out` 全文 grep eyJ=0）。
- 本卡结论为**技术验证**；人工验收由人工验收人独立实操，Agent 不代签。

## 9. 证据索引（sprints/S1/runs/S1R-06/）

| 文件 | 内容 |
|---|---|
| `qa-report.md` | QA 报告（绑定候选/镜像/test_sha；AC 正反用例与真实/模拟标记） |
| `logs/L0-frozen-integrity.out` | blob 级冻结核验（r3 清单 11 文件 + S1-012 r2 + S1-017 + r2 承载 6 文件） |
| `logs/L1-pytest-reference.out` / `L1-collect.txt` | L1 16/16 + collect ID 对照 |
| `logs/L2-datalayer-tap.out` / `L2-npm-targeted-install.out` | L2 15/15 TAP + 最小依赖安装 |
| `logs/L3-java-contract.out` / `L3-r3-newtests.out` | L3 10/10 与 r3 9/9（mvn 全文） |
| `logs/L4-api-tap.out` / `L4-r3-runid-pii.out` | L4 7/7 与 r3 7/7（TAP，含五次稳定性） |
| `logs/L5-e2e-first-attempt-3001preview.out` | 3001 preview 首跑 6 skip 留档（环境项） |
| `logs/L5-e2e-tap.out` | L5 32/32 TAP（dev server 3005） |
| `logs/L5-r3-pii-e2e-3001.out` | r3 TC-12 页面面 TAP（部署链 3001） |
| `logs/E2E-pnpm-install.out` / `E2E-vite-dev-server-3005.out` | webconsole frozen install + dev server 启动日志 |
| `logs/S1-013-r2-test.out` / `S1-013-r2-test-serial.out` | S1-013 独立验证 7/7（双窗口） |
| `logs/S1-017-24test.out` / `S1-017-24test-serial-rerun.out` / `S1-017-diag-A-capture.out` | S1-017 首轮失败留档 / 串行权威 24/24 / 诊断副本输出 |
| `logs/401-repro.out` | 401 逐形态矩阵（零 token 字符） |
| `logs/kernel-log-correlation.out` | run_id 唯一性 + 关联样例 + PII 扫描 |
| `logs/via3001/via-3001-run.out` / `tools/logs/via-3001-run.json` | via-3001 全链 PASS 原始输出与 run JSON |
| `tools/l0-frozen-integrity.sh` / `tools/401-repro.mjs` / `tools/via-3001-check.sh` / `tools/diag-edge-schema-A-capture.sh` / `tools/venv-probe.py` | 可复现脚本（诊断副本已标注） |
