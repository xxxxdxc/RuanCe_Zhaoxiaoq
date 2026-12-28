# 测试计划片段（Test Plan）· S1

| 项目 | 内容 |
|---|---|
| 轮次 / 任务 | S1 / S1-005（测试先行：测试设计与有效 RED） |
| 维护角色 | QA（谢和泳） |
| 输入版本 | SRS/API 契约/SAD **S1 r2**（S1-003 落实组长裁决 Q1/Q3/Q4：T=0.5%、run_id=UUID v4 服务端生成、TENANT_ADMIN 不豁免） |
| 选定候选 | PBI-001 r1（九节点全量电压展示）+ PBI-004 r1（运行标识与收敛证据展示） |
| 基线 | `main @ b8d8aba41a2be27ca82d582d3ef15d32aa2a1837` |
| 测试计划版本 | S1 r1（初版，随本轮规划保存；后续修改保留原因与差异） |

> 本计划只描述测试范围、输入基线、环境、数据、预期与阈值、停止恢复与退出条件。数值判据在测试运行前写入并随冻结清单 `reference_version` 冻结，运行后不得放宽。测试代码与有效 RED 见 [test-cases.md](test-cases.md)。

---

## 1. 基线、环境、真实内核与模拟边界

**输入基线与版本**

| 项 | 值 |
|---|---|
| `baseline_sha` | `b8d8aba41a2be27ca82d582d3ef15d32aa2a1837`（main，本轮测试先行起点） |
| `test_sha` | `0e4e5810531e46862556c0e57d53bf5ec24a6d7c`（QA 不可变测试分支 `test/s1-005-nine-node-metadata` 测试代码提交；冻结清单提交 `b47982556b4ddc003426f88fdc01156d455d1908`。当前为本地提交，推送 origin 未完成（无凭据/网络），RED 证据待环境恢复后连同推送补齐） |
| 候选 `tested_sha` / `build_id` / `artifact_hash` | 本轮测试先行阶段不适用（候选构建由 Developer/DevOps 后续产生） |
| SRS / API 契约 / SAD | S1 r2（srs.md / api-contract.md / sad.md） |
| 参考数据版本 | PYPOWER 5.1.21 逐节点参考表 `reference_pypower.json`，SHA-256 `e81c9c78a0b1863b5bb0e694426e82a69fa2f1ac7cfd0ba172341f2e3ce0a443`（见 §3） |

**环境清单（运行 HTTP/E2E 前须就绪，由 DevOps 提供；当前 S1-004 阻塞待恢复）**

| 层 | 组件与版本 | 端口 / 就绪检查 |
|---|---|---|
| 单机 Docker | PostgreSQL 16-alpine、Redis 7-alpine、ZooKeeper 3.9、Cassandra 4.1、Kafka、Mailpit（按 deployment.md 当轮版本） | 28150–28158；健康检查通过 |
| 宿主机 core | JDK / Maven / core 服务（28180 或分配端口） | 登录可用 |
| 前端 dev server | Node / pnpm / Vite（3001 或分配端口，前端代理指向 core） | 页面可访问 |
| Python 内核 | pandapower 3.5.6（Python 3.11.9）、PYPOWER 5.1.21 | `simulate_worker.py` 完成 `{"ready":true}` 握手 |
| 受控账号矩阵 | 未登录 / 无 `SIMULATION:WRITE` 已登录（含未授权 `TENANT_ADMIN`）/ 已授权仿真工程师（`SIMULATION_ENGINEER` 角色承载 `{"SIMULATION":["WRITE"]}`） | 见 `standards/permissions.yaml` |

> **环境阻塞记录（2026-12-24）**：S1-004（t_2784fb79）报告 Docker 应用层启动被 `script/xaccount` 凭据文件缺失阻断（`xinfra.sh`/`xcontainers.sh` 在 `load_account` 处失败）。**仿真内核与独立参考数据已 PASS（Bus 5 = 336.5379 kV、converged=true、pandapower 3.5.6 + PYPOWER 5.1.21、参考表 SHA-256 已核对）**；HTTP 层（登录/401/403/算例加载 404）与真实页面未执行。故本轮 HTTP/E2E 测试与有效 RED **暂不运行**，待环境恢复后在同基线补跑。环境故障不记为有效 RED。

**真实内核 vs 模拟边界（SDP 5.1）**

| 层 | 真实/模拟 | 说明 |
|---|---|---|
| 内核参考 pytest（`script/simulation/test_nine_node_reference.py`） | **真实**：直接调用 `simulate.py` 的 `run()` | 证明计算正确性，逐节点对独立参考判容差 |
| 真实 API 集成（`script/test/simulation-nine-node-api.test.mjs`） | **真实**：打真实后端 `POST /api/simulation/run` | 证明契约、状态码、run_id 与元数据透出 |
| 数据/状态层（`script/test/simulation-nine-node.test.mjs`） | **模拟**：以固定响应/桩数据构造边界与异常（缺项/重复/错位/非法电压/坏 run_id） | 只证明前端解析与状态逻辑，不充当计算正确性证据，用例内标注「模拟」 |
| Java 契约（`SimulationServiceContractTest.java`） | **模拟**：可控 Python 替身内核经真实 stdin/stdout 行协议应答 | 证明服务端坏输出校验，不启动真实 pandapower |
| E2E（`script/test/ui/simulation-nine-node.e2e.mjs`） | SC-01/SC-02 走真实后端，其余用 `page.route` 固定响应 | 证明页面渲染/舍入/失败区分/旧结果清除；模拟只证界面边界 |

---

## 2. 风险、层次、覆盖目标和用例集

**已盘点回归与缺口（沿用 QA 知识库盘点，S1 起点）**

- 原版回归已知范围：功能冒烟 F1–F8 8/8、账号回归 RG1–RG12 12/12（2026-12-10 人工预演）；自动化基线内核 `test_simulate.py` 15 passed、前端 `simulation-ui.test.mjs` 29 passed（`d769175`，2026-12-23 复跑仍通过）。**本轮不改动既有回归，作为回归保护。**
- 缺口（计划中单列，不记为通过）：4.4.1 原版全量功能清单与用例未提供；工作台/设备/告警/遥测/规则链未覆盖；真实页面人工项、单机 Docker 非功能条件未确定（未测）。

**覆盖目标（按风险，四类场景 + 9 条 AC）**

本轮新增行为集中在两处：① 页面由「仅 check_node（Bus 5）」扩展为「九节点全量 + Bus 5 单独标识」（PBI-001）；② 响应与页面透出本次运行标识（run_id）与收敛证据元数据（PBI-004）。风险最高的是**节点编号与电压错位**、**坏输出被误显为成功**、**失败后残留旧结果**、**运行标识缺失导致页面与日志无法互查**。

**AC → TC 映射（9 条 AC 全覆盖；四类场景 正常/异常/权限/失败）**

| AC | 场景类别 | 用例编号 | 覆盖点 |
|---|---|---|---|
| PBI-001/AC01 | 正常 | TC-01 | buses[] 长度 9、id 集合 {1..9} 各一次、页面 9 行按 id 匹配 |
| PBI-001/AC02 | 正常 | TC-02 | 逐节点相对误差 ≤ 0.5%、页面 2 位 half-up、不得用平均值抵消 |
| PBI-001/AC03 | 正常 | TC-01（含 TC-02） | check_node.bus_id=5、与 buses[5] 电压/标幺完全相等、单位 kV |
| PBI-001/AC04 | 异常（缺项/重复/错位） | TC-04、TC-05、TC-06 | 坏输出不返回 converged=true 成功，按编号校验、编号/单位不符判失败 |
| PBI-001/AC05 | 权限（401/403） | TC-08、TC-09 | 未登录 401、无 SIMULATION:WRITE（含未授权 TENANT_ADMIN）403、run 调用 0 次 |
| PBI-004/AC01 | 正常 | TC-11 | run_id（UUID v4）/case_id/converged/tool/algorithm/elapsed_ms 与响应一致，日志同 run_id 严格相等 |
| PBI-004/AC02 | 失败（未收敛 vs 服务异常） | TC-03、TC-10 | converged=false→「计算未收敛」；5xx/坏输出→「后端服务异常」；无旧结果 |
| PBI-004/AC03 | 正常（重复运行） | TC-07 | 结果替换不追加、切换算例/账号清旧结果、两次 run_id 不同 |
| PBI-004/AC04 | 交叉（脱敏） | TC-12 | 页面/日志无 token/密码/Authorization 头/真实 PII，账号为演示名，run_id 无 PII |

**SC → TC 映射（SC-01~10 全覆盖）**：SC-01→TC-01/TC-11、SC-02→TC-02、SC-03→TC-03、SC-04→TC-04、SC-05→TC-05、SC-06→TC-06、SC-07→TC-07、SC-08→TC-08、SC-09→TC-09、SC-10→TC-10；TC-12 为 AC04(PBI-004) 交叉检查，无独立 SC。

**测试层次与新增用例集（文件路径，随 `test_sha` 冻结）**

| 层 | 新增文件 | 用例 ID 口径 | 预期基线状态 |
|---|---|---|---|
| 内核参考 | `script/simulation/test_nine_node_reference.py` | pytest node id（16 个） | **GREEN**（内核已返回 buses，非本轮失败点） |
| 数据/状态 | `script/test/simulation-nine-node.test.mjs` | node:test 顶层 TAP 标题 | **RED**（前端丢弃 buses、无 run_id/元数据解析） |
| 真实 API | `script/test/simulation-nine-node-api.test.mjs` | node:test 顶层 TAP 标题 | **RED**（响应缺 run_id/elapsed_ms 透出；403 待实测） |
| Java 契约 | `deliverable/core/.../SimulationServiceContractTest.java` | JUnit `classname#method` | **RED**（服务端无坏输出校验） |
| E2E | `script/test/ui/simulation-nine-node.e2e.mjs` | node:test 顶层 TAP 标题 | **RED**（页面无九节点表/run_id/元数据） |

---

## 3. 参考数据、阈值和独立判据

**独立参考值（非被测输出；版本可追溯）**

- 来源：PYPOWER 5.1.21 对 IEEE 9-bus WSCC（`ieee9_wscc`，`f_hz=60`、`base_mva=100`、`check_bus_id=5`）独立复算的逐节点电压表，pandapower 3.5.6 对照一致；`reference_pypower.json` **SHA-256 `e81c9c78a0b1863b5bb0e694426e82a69fa2f1ac7cfd0ba172341f2e3ce0a443`**（S1-004 已核对，与任务输入一致）。
- 逐节点参考值（接口 4 位小数口径）：

| Bus | vm_pu（6 位） | voltage_kv（4 位） | 页面显示（2 位 half-up） |
|---|---|---|---|
| 1 | 1.000000 | 345.0000 | 345.00 |
| 2 | 1.000000 | 345.0000 | 345.00 |
| 3 | 1.000000 | 345.0000 | 345.00 |
| 4 | 0.987007 | 340.5174 | 340.52 |
| 5 | 0.975472 | 336.5379 | 336.54 |
| 6 | 1.003375 | 346.1645 | 346.16 |
| 7 | 0.985645 | 340.0475 | 340.05 |
| 8 | 0.996185 | 343.6839 | 343.68 |
| 9 | 0.957621 | 330.3793 | 330.38 |

**阈值与判据（运行前冻结，运行后不得放宽）**

| 判据 | 值 |
|---|---|
| 逐节点相对误差 | `|实测 − 参考| ÷ 参考 × 100% ≤ 0.5%`（T=0.5%，组长裁决，S1 r2）；逐节点独立判定，**不用平均值抵消单项失败** |
| 编号/单位 | 即使误差合格，编号错位或单位非 `kV`（check_node）仍判失败；按 `id` 匹配不按数组下标 |
| 页面舍入 | 电压统一十进制 half-up 保留 2 位小数（`336.5379→336.54`，不截断、不丢尾零）；数据层保留接口 4 位原值 |
| run_id | 字符串，UUID v4 小写，正则 `^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$`；每次运行不同；服务端生成、不接收客户端传入 |
| elapsed_ms | 整数 ms（≥ 0），墙钟口径 |
| 元数据 | `tool` 以 `pandapower 3.5.6` 开头、`algorithm === "nr"`、`base_mva === 100.0`、`f_hz === 60` |
| 状态码/权限 | 未登录 401；无 `SIMULATION:WRITE`（含未授权 `TENANT_ADMIN`）403 且 `SimulationService.run` 0 次；参数缺失/空白/非字符串/非法 400；未知算例 404；坏输出/内核异常 5xx 或 converged=false，**不得** converged=true 成功 |
| 失败区分 | 未收敛（200 + converged=false + error + run_id）＝「计算未收敛」；5xx/坏输出＝「后端服务异常」；失败后不展示上一次成功结果 |
| 稳定性 | 连续 5 次真实运行均成功、不追加，每节点电压极差 ≤ 0.000001 kV |
| 脱敏 | 页面与日志无 token/密码/`Authorization`/`X-Authorization` 头/真实邮箱 PII；账号为演示名；run_id 无 PII |

> 参考数据版本变化后原结论失效（SDP 8.4），按新版本重新核对。本计划引用 `e81c9c78…` 版本；历史 `eb234a14…`（QA 知识库「第二版 60 Hz」）数值一致但摘要不同，作为版本迁移记录，不混用。

---

## 4. 停止与恢复、退出条件、未测风险

**停止与恢复（SDP 9.2 / 3.4.3）**

| 触发 | 动作 | 恢复条件 |
|---|---|---|
| 环境未启动/端口冲突/依赖缺失/后端不可达/浏览器不可用 | 立即停止 HTTP/E2E 测试，转 DevOps（廖晨皓），保存原始日志；用例在 setup 阶段 `t.skip` 或整体跳过，不记 executed/passed，不写 RED | DevOps 修复环境、健康检查与基线冒烟通过后，QA 原样重跑原用例 |
| 测试断言写错/与 SRS 不符/覆盖已有行为/参考值错 | QA 修订，新建 `test/s1-005-*-r2` 保留原提交与理由，不改写原不可变测试提交 | Architect 复核需求/契约后重发交接 |
| 需求/契约歧义（字段单位、显示精度、错误行为） | 登记歧义，退 Architect（4.2/4.5） | 澄清后同步断言并复跑 |

**退出条件**

- 必选 9 条 AC 的用例全部设计完成且每条可执行、可断言（本轮交付目标）。
- 有效 RED：环境恢复后，在同基线 `b8d8aba` 上运行新测试，冻结清单 `test_ids ⊆ executed` 且 `test_ids ∩ skipped = ∅`；失败断言点名缺失行为（九节点缺失、无 run_id/元数据），环境故障不记 RED。
- 候选独立复测（后续卡）：同一候选 `tested_sha` 上冻结用例全绿、无跳过、缺陷已记录，方判技术验证通过。

**未测风险（本轮如实单列）**

- 真实 HTTP 层（登录/401/403/算例 404）与真实页面（9 节点表、run_id、元数据、失败区分、切换账号清结果、日志关联）因 S1-004 环境阻塞**未执行**，不记为通过。
- 单机 Docker 非功能（服务恢复/固定负载/权限安全）条件未与 DevOps 确认，三项均未测。
- 4.4.1 原版全量回归与工作台/设备/告警/遥测/规则链未覆盖。
- 脱敏（TC-12）依赖真实页面与日志，环境未恢复时只做契约级设计，不判通过。

**人工验收建议（SDP 3.5，仅供人工验收人参考，不替代其独立实操）**

1. 授权登录 → 运行 `ieee9_wscc` → 核对页面 9 行（编号/电压/单位 kV），Bus 5 单独标识且电压 336.54 kV。
2. 核对本次 run_id（UUID）与运行日志同 run_id 严格相等、tool/algorithm/elapsed_ms 与接口响应一致。
3. 切换无权限账号/未登录直连接口，核对 403/401 且无计算结果。
4. 连续运行两次核对结果替换不追加、run_id 互不相同；切换账号核对旧结果清除。

---

## 8. S1R-02 r3 补充（2026-12-28，任务 t_1d933119；只增不改前七节）

**范围**：审计 AUD-08/09/10/11 修复方案的测试先行——TC-12 落地（脱敏三面自动化）、TC-13 未授权 TENANT_ADMIN 反例 + 零内核调用、TC-14 失败响应 run_id 关联（含逐类口径）、TC-15 run_id 请求级生成（伪 run_id 忽略 + 响应↔日志互查）、TC-16 `check_node.vm_pu` 契约面、R3-e 401 有控复现诊断报告。详细用例定义见 `test-cases.md` §5。

**输入基线与口径**：候选 `feat/s1-008 @f903e4a`；测试分支 `test/s1-remediation-r3`（自 r2 分支续，r2 七文件零改写）；断言口径以 S1R-10 AC↔TC 映射表（architect `58a3ad8`）§2.5/§2.6/§2.7 为准——已对照后冻结（SM 增量⑥）。

**环境**：dev-host-core 28180 @ f903e4a（DevOps S1R-01 固化验收链）+ 3001 vite preview（候选 dist 751 文件）；宿主机 .venv-sim 内核（Python 3.13.7 + pandapower 3.5.6）；L3 于候选源工作区 `qa-s1016-candidate @f903e4a1` 离线源编译运行（mvn.cmd 直调、在线模式，沿 S1-006/S1-016 偏差 2/3）；日志文件面以 `S1_CORE_LOG` 指向实例运行日志 `script/deploy/logs/core.log`（只读）。

**判据与 RED 判定**：
- 有效 RED 判据不变（同 §3）：失败断言点名功能缺失/缺陷，环境故障单列不记 RED。
- r3 共 17 用例（L3 9 + L4 7 + L5 1）：**7 RED + 10 GREEN + 0 跳过**；7 条 RED 全部指向候选缺陷——AUD-09（日志 INFO/WARN 两处邮箱原文、日志文件面两处、页面预览区原文渲染）与 AUD-10（内核失败路径 run_id 不可关联，L3+L4 双层）。
- TC-13/TC-15/TC-16 在基线已通过 → 无需 RED（SDP 5.3 判定表第 3 行），作为 AC05/AC03/契约面的补覆盖回归锁定如实记录，不虚报 RED。

**退出条件**：r3 冻结清单（`freeze-s1-remediation-r3.json`）+ 新 test_sha + RED 原始日志（`runs/S1R-02/`）+ 401 复现报告齐备，交 Developer（S1R-03）在修复分支复现同断言失败后实现；GREEN 基线为 S1R-03 修复后候选，最终全套验证由 S1R-06 在统一集成候选上执行。

**边界**：不修改 r1/r2 冻结断言与 SC29 修订史；不改产品代码；401 复现限 28180 既有实例与公开演示账号，不新建账号权限；推送按 SM 禁推条款（2026-12-28）本地提交，统一报批。

---

## 9. S1R-06 最终候选全套独立验证（2026-12-28，任务 t_daa68be6；只增不改前八节）

**范围（组长指令六 + 审计 AUD-04/08/11/16/19；SM 恢复增量 12:52 + 复验启动确认 19:51）**：在最终统一候选 + 统一环境（S1R-04 集成 SHA + S1R-05 部署）上独立执行完整验证，禁止拼接不同候选版本的结果。零跳过（原 54 项）。

**测试基线口径（AUD-19）**：测试运行基线 = `185efeda5fbf2e2630b4aac1e62ce420a00a772a`（GOAL-001 r2 授权基线，即 S1R-04 七分支集成的共同基点）；候选 = `07b92baa18c29fc67db37c29ab58b360b51a0655`（integration/s1-final 冻结点，tree 9bc4a29）。

**版本绑定**：
- build_id = `S1-B3-07b92baa`（devops S1R-05；boot jar 24 件清单 sha256 聚合 89fa852b…、dist 751 文件 f7434b02…）。
- 镜像：app `sha256:318ae30d…905e`、webconsole `sha256:de431e5a…4844`（候选产物，docker history COPY 层可考）。
- 最终 test_sha = `c3c9f9b3a3fe13741bb8c83c144f2f0f41dcfab3`（test/s1-remediation-r3）：承载原 54 项（r2 `17b237db` 用例 ID 原样保留）+ r3 新增 17 项；演进关系 r1 `0e4e581`（54 ID 初版）→ r2 `17b237db`（仅 E2E SC29 一条断言查找范围修订）→ r3 `c3c9f9b`（只增不改，AUD-09/10 测试先行）。
- S1-013 独立验证用 S1-012 r2 测试 `089d9d80`（候选树内 blob 逐位一致）；S1-017 独立验证用其终版测试 `7d9ecf6`（24 断言）。

**环境**：统一验收链 3001（vite preview，候选 dist）→ 28180（宿主机 core）→ 宿主机内核（devops/.venv-sim，Python 3.13.7 + pandapower 3.5.6）+ compose infra 8 容器；L1/L2/L3 于 QA detached 候选执行树 `qa-s1r06-candidate @07b92baa`（blob 级冻结核验全同后执行）；54 项 E2E 以冻结 run_command 的预设 UI 形态 vite dev server 执行（候选树起 3005，代理指向 28180；部署链 3001 preview 原样保留）；r3 TC-12 页面面与 via-3001 全链检查直接打部署链 3001。

**判据**：四态记录（通过/失败/跳过/未测），环境项单列不算失败不算 RED；AC↔TC 归层以 S1R-10 映射表（architect `58a3ad8`）§3/§5 为准；E2E 标注真实/模拟（route 注入仅用于构造边界输入，不充当真链路通过证据）。

**结果（2026-12-28 实测）**：原 54 项 **54/54 全过、0 跳过**（L1 16 + L2 15 + L3 10 + L4 7 + L5 6 顶层/32 子例）；r3 新增 17 项 **17/17 全过、0 跳过**（S1R-02 的 7 条 RED 在最终候选全部转 GREEN）；S1-013 独立验证 **7/7 exit 0**；S1-017 独立验证 **24/24 exit 0**（首轮并发窗口 15 失败留档，串行复跑为权威判定）；AC04 脱敏三面 + 全量 core.log 扫描零命中；TENANT_ADMIN 403 + SimulationService.run 零调用断言通过；失败路径 run_id 关联通过；401 受控复现维持「操作问题高度可能」归类；九节点 5 次运行 Bus 5 全 336.5379（range=0）、24 个 run_id 互异且 controller/dispatch 日志同 id 关联；via-3001 真链路 PASS。详见 `runs/S1R-06/run-1.md` 与 `runs/S1R-06/qa-report.md`。

**退出条件**：本卡结论为技术验证（QA 独立复测），不替代人工验收；产物本地提交于 test/s1-remediation-r3（SM 禁推条款，零 push/gh）。
