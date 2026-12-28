# 测试设计与索引（Test Cases）· S1

| 项目 | 内容 |
|---|---|
| 轮次 / 任务 | S1 / S1-005 |
| 维护角色 | QA（谢和泳） |
| 输入版本 | SRS / API 契约 / SAD **S1 r2** |
| 基线 | `main @ b8d8aba41a2be27ca82d582d3ef15d32aa2a1837` |
| 用例版本 | S1 r1 |

> 预期由独立参考与契约推导，不取自被测实现或页面输出。用例编号与冻结清单 `test_ids` 一一对应。每 TC 给出准备、执行、断言、恢复。

---

## 1. AC、用户场景与用例编号

| AC | 场景（SC） | TC | 测试层次 | 类别 |
|---|---|---|---|---|
| PBI-001/AC01 | SC-01 | TC-01 | 数据层 + E2E | 正常 |
| PBI-001/AC02 | SC-02 | TC-02 | 内核参考 + 真实 API + E2E | 正常 |
| PBI-001/AC03 | SC-01（+SC-02） | TC-01 / TC-02 | 数据层 + 真实 API | 正常 |
| PBI-001/AC04 | SC-04 / SC-05 / SC-06 | TC-04 / TC-05 / TC-06 | 数据层（模拟）+ Java 契约（模拟） | 异常 |
| PBI-001/AC05 | SC-08 / SC-09 | TC-08 / TC-09 | 真实 API | 权限 |
| PBI-004/AC01 | SC-01（补充） | TC-11 | 真实 API + E2E | 正常 |
| PBI-004/AC02 | SC-03 / SC-10 | TC-03 / TC-10 | 数据层（模拟）+ 真实 API + E2E | 失败 |
| PBI-004/AC03 | SC-07 | TC-07 | 数据层（模拟）+ 真实 API | 正常 |
| PBI-004/AC04 | （交叉，无独立 SC） | TC-12 | 真实 API + E2E | 脱敏 |

四类场景覆盖：**正常**（TC-01/02/07/11）、**异常·缺项/编号重复/错位**（TC-04/05/06）、**权限·401/403**（TC-08/09）、**失败·未收敛 vs 服务异常**（TC-03/10）。

---

## 2. 初始状态、输入、操作和独立预期

> 通用前置（Prepare）：平台可登录，受控账号矩阵就绪（未登录 / 无 `SIMULATION:WRITE` 已登录含未授权 `TENANT_ADMIN` / 已授权仿真工程师）；仿真内核完成 `ready` 握手；`ieee9_wscc.json` 存在。独立参考值见 [test-plan.md](test-plan.md) §3，逐节点 4 位小数与 2 位 half-up 显示表。**数值判定一律用接口未舍入值对独立参考逐节点比较，页面显示单独核对。**

### TC-01　SC-01 正常：九节点全量展示 + Bus 5 一致性（PBI-001/AC01、AC03）

- **准备**：授权仿真工程师登录；真实内核就绪；前端契约模块可加载（数据层以桩响应模拟，E2E 走真实后端）。
- **执行**：运行 `ieee9_wscc` 一次，取得接口响应与页面渲染。
- **断言**：
  1. `buses` 为数组且 `length === 9`；`id` 集合去重后严格等于 `{1..9}`（每节点一次，不重复、不缺失）。
  2. 页面渲染 9 行，每行编号、电压（kV，2 位小数）、单位一一对应，按 `id` 匹配不按数组下标（乱序数组仍按 1→9 显示）。
  3. `check_node.bus_id === 5`、`check_node.unit === "kV"`；`check_node.voltage_kv` 与 `buses` 中 `id===5` 的 `voltage_kv` **严格相等**（同一次计算），`check_node.vm_pu` 同。
  4. 页面 Bus 5 行单独标识，显示值与 `check_node` 展示值一致。
- **恢复**：无需；失败时保留响应原文与截图。

### TC-02　SC-02 正常：逐节点容差 ≤ 0.5% + 页面 2 位 half-up（PBI-001/AC02）

- **准备**：有完整结果 + 独立参考表 `reference_pypower.json`（SHA-256 `e81c9c78…`）。
- **执行**：按编号比较接口 `voltage_kv`（未舍入）与参考值；再核对页面显示字符串。
- **断言**：
  1. 逐节点 `|实测 − 参考| ÷ 参考 × 100% ≤ 0.5%`；单节点越界即失败，**不得用平均值抵消**。
  2. 页面显示值 = `round_half_up(接口值, 2)`：`336.5379→336.54`；`340.5174→340.52`；`346.1645→346.16`；`343.6839→343.68`；`330.3793→330.38`；不截断、不丢尾零（`345.00` 保留两位）。
  3. 数据层保留接口 4 位原值，不得提前舍入。
  4. 编号或单位不符即使误差合格也判失败（与 TC-06 交叉）。
- **恢复**：无需。

### TC-03　SC-03 失败（未收敛）：不展示旧结果（PBI-004/AC02）

- **准备**：先成功运行一次；再构造 `converged=false + error`（数据层桩；E2E 用 `page.route` 模拟）。
- **执行**：再次运行。
- **断言**：页面明确提示「计算未收敛」（区别于「后端服务异常」）；结果区为空，**不展示上一次成功结果**；允许恢复后重试。
- **恢复**：重发正常响应，核对新结果替换旧状态。

### TC-04　SC-04 异常（缺项）：坏输出不得成为成功（PBI-001/AC04）

- **准备**：桩响应构造 `buses` 缺失、`buses:null`、`buses` 非数组、长度 ≠ 9（缺 Bus 1/5/9）。
- **执行**：走解析/服务校验路径。
- **断言**：后端不得以 `converged=true` 成功返回（抛 `SconnectException(GENERAL)`→5xx 或 `converged=false`）；页面不把部分数据当成功，按约定报错。
- **恢复**：无需。

### TC-05　SC-05 异常（编号重复）：拒绝（PBI-001/AC04）

- **准备**：桩响应构造 `buses` 长度仍 9 但 `id` 重复（如 id 4 重复、缺 5）、越界（0/10）、类型错误（字符串/null）。
- **执行**：走解析/服务校验路径。
- **断言**：拒绝，不返回成功；按编号而非下标校验。
- **恢复**：无需。

### TC-06　SC-06 异常（错位）：按编号不按下标，编号/单位不符判失败（PBI-001/AC04）

- **准备**：桩响应构造两节点电压互换（Bus 5↔Bus 9 电压互换）；或 `check_node.unit`/`buses[].unit` 为 `"V"`。
- **执行**：逐节点按 `id` 比较；核对单位。
- **断言**：即使电压数值集合相同、误差合格，编号错位仍判失败（`id=5` 的电压与参考 Bus 5 不符）；单位非 `kV` 判失败。
- **恢复**：无需。

### TC-07　SC-07 正常（重复运行）：替换不追加 + run_id 唯一（PBI-004/AC03）

- **准备**：相同环境连续运行；切换算例或账号（session key 变化）。
- **执行**：连续运行两次；切换算例/账号后再运行。
- **断言**：结果**替换不追加**，仅呈现最后一次的 9 节点与元数据（第二次仍是 9 行而非 18 行）；切换算例/账号时旧结果清除；两次运行的 `run_id` **互不相同**。
- **恢复**：无需。

### TC-08　SC-08 权限：未登录 401（PBI-001/AC05）

- **准备**：无有效认证，直达接口。
- **执行**：`POST /api/simulation/run`，body `{"case_id":"ieee9_wscc"}`，不带令牌。
- **断言**：HTTP 401，无计算结果；`SimulationService.run` 调用 0 次（鉴权先于计算）。
- **恢复**：无需。

### TC-09　SC-09 权限：无 SIMULATION:WRITE 403（含未授权 TENANT_ADMIN）（PBI-001/AC05）

- **准备**：已登录但无通用 `SIMULATION:WRITE` 的账号（含未授权 `TENANT_ADMIN`），直达接口（合法 `case_id`）。
- **执行**：`POST /api/simulation/run`。
- **断言**：HTTP 403 `PERMISSION_DENIED`；`SimulationService.run` 调用 0 次；不被前端菜单隐藏替代（绕过前端直连仍被拒）。
- **恢复**：无需。

### TC-10　SC-10 失败（服务异常/超时/坏输出）vs 未收敛可区分（PBI-004/AC02）

- **准备**：桩/替身构造内核崩溃、读超时、非 JSON、电压非正（NaN/0/负/Infinity）。
- **执行**：运行。
- **断言**：5xx（`GENERAL`）与未收敛（200 `converged=false`）**可区分**；页面提示「后端服务异常」而非「计算未收敛」；不展示旧结果。
- **恢复**：无需。

### TC-11　SC-01 补充：运行标识与元数据展示 + 日志关联（PBI-004/AC01）

- **准备**：授权账号成功运行一次；可读取运行日志。
- **执行**：核对页面字段与接口响应；核对日志。
- **断言**：
  1. 页面展示 `run_id`（UUID v4 小写）、`case_id`、`converged=true`、`tool`（含 pandapower 3.5.6）、`algorithm === "nr"`、`elapsed_ms`（整数 ms），均与本次接口响应一致。
  2. `run_id` 匹配 `^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$`；`converged=false` 的 200 响应也含 `run_id`。
  3. 日志出现 `Simulation run: run_id=… user=… case=… converged=… … elapsed_ms=…` 一行，页面 `run_id` 与日志 `run_id` **严格相等**（据此互查）。
  4. 请求体中的 `run_id` 字段被忽略（不接受客户端传入）。
- **恢复**：无需。

### TC-12　脱敏：页面/日志不暴露凭据（PBI-004/AC04）

- **准备**：任意登录账号运行；取得页面与日志（脱敏后摘录）。
- **执行**：抽查页面文本与日志行。
- **断言**：无 token/密码/`Authorization`/`X-Authorization` 头/真实邮箱等 PII；账号为演示名；`run_id` 为无 PII 的 UUID。
- **恢复**：无需。

---

## 3. 判据版本、文件路径、触发命令与测试数据版本

| 测试文件 | 用例 ID 口径 | 触发/发现命令 |
|---|---|---|
| `script/simulation/test_nine_node_reference.py` | pytest node id（16 个） | `<venv>/python -m pytest script/simulation/test_nine_node_reference.py --collect-only -q`（发现）/ `-q`（运行） |
| `script/test/simulation-nine-node.test.mjs` | node:test 顶层 TAP 标题 | `node --experimental-vm-modules --test --test-reporter=tap script/test/simulation-nine-node.test.mjs` |
| `script/test/simulation-nine-node-api.test.mjs` | node:test 顶层 TAP 标题 | `node --test script/test/simulation-nine-node-api.test.mjs`（`S1_API_BASE`/`S1_API_USER`/`S1_API_PASSWORD` 覆盖） |
| `deliverable/core/src/application/src/test/java/com/sconnect/server/service/simulation/SimulationServiceContractTest.java` | JUnit `classname#method` | `mvn -o -q -f deliverable/core/src/pom.xml -pl application -Dtest=SimulationServiceContractTest -DfailIfNoSpecifiedTests=false test` |
| `script/test/ui/simulation-nine-node.e2e.mjs` | node:test 顶层 TAP 标题 | `PLAYWRIGHT_CORE_PATH=<路径> S1_UI_BASE=http://localhost:<前端端口> node --test script/test/ui/simulation-nine-node.e2e.mjs` |

**测试数据版本**：算例 `deliverable/core/src/application/src/main/resources/simulation/ieee9_wscc.json`（sha256 `a95ab080fff82eeca71ec67005f9497cad9b78f2756b5d4d57bd01fdd6450cb6`）；独立参考包 `reference_pypower.json`（PYPOWER 5.1.21，sha256 `e81c9c78a0b1863b5bb0e694426e82a69fa2f1ac7cfd0ba172341f2e3ce0a443`）。与冻结清单 `reference_version` 一致。

---

## 4. 实际发现编号、冻结清单及 RED 记录

**ID 口径（QA 定义，写入冻结清单）**：node:test 取顶层 TAP 标题；JUnit 取 `classname#method`；pytest 取 `--collect-only -q` node id（含参数后缀）。

**冻结清单**：`test_sha` = `0e4e5810531e46862556c0e57d53bf5ec24a6d7c`（测试代码提交，分支 `test/s1-005-nine-node-metadata`）；`files`（7 文件 sha256 摘要）、`test_ids`（54 个，数据层 15 + API 7 + E2E 6 + Java 契约 10 + 内核参考 16）、`discovery_command`、`run_command`、`reference_version` 见 `sprints/S1/freeze-s1-005-nine-node-metadata.json`。后续 Developer 不得修改 QA 冻结资产（SDP 5.3）。

**RED 记录（当前状态：待环境）**：环境阻塞（S1-004），本轮**未运行** HTTP/E2E 测试，不产生有效 RED，不记 executed/passed。环境恢复后在同基线 `b8d8aba` 复跑，预期失败断言点名缺失行为：

- 数据层：「成功结果必须包含 buses 数组」/「缺少 Bus 1…9」——页面丢弃 `buses[]` 仅显示 `check_node`。
- 真实 API：「buses 必须是数组」「响应缺少 run_id」「响应缺少 elapsed_ms/tool/algorithm」——后端未透出 `run_id`/元数据。
- Java 契约：`expected: <false> but was: <true>`（坏输出被当作 converged=true 成功）——服务端无结果校验。
- E2E：「九节点结果表缺失：页面未出现 [data-testid="nine-node-table"]」——页面仅渲染 Bus 5。

环境故障（`t.skip`、`run.sh sim` 打印 `skipped:`、401 因服务未起）**不记 RED**，转 DevOps。

---

## 5. S1R-02 r3 新增用例（2026-12-28，任务 t_1d933119；只增不改 r1/r2 冻结断言）

**输入**：审计 AUD-08/09/10/11 + 组长指令六 + SM 恢复增量①–⑥；口径依据 S1R-10 AC↔TC 映射表（architect `58a3ad8`）§2.5/§2.6/§2.7/§4。**分支**：`test/s1-remediation-r3`（自 r2 分支续）。

| TC | 内容（断言口径） | 层次与文件 | 基线预期 | S1R-10 §4 对照 |
|---|---|---|---|---|
| TC-12 | PII 脱敏三面：①控制器日志（成功 INFO 行 + 拒绝 WARN 行）不得出现账号邮箱原文（探针标记邮箱 `pii.probe.r3@sconnect-demo.invalid` / 演示账号全称）；②运行响应体不含邮箱；③页面仿真预览区 `#simulation-preview` 渲染文本不含邮箱。app 外壳账号菜单不在断言范围（展示层口径观察项，见 S1R-10 §2.5 备注） | L3 `SimulationControllerPiiMaskingTest` + L4 `simulation-runid-pii-r3.test.mjs`（日志文件面）+ L5 `simulation-pii-r3.e2e.mjs`（页面面） | **RED**（AUD-09：`SimulationController` 两处 `currentUser.getEmail()` 日志 + 页面预览区原文渲染） | R3-a |
| TC-13 | 未授权 TENANT_ADMIN 反例：无 SIMULATION:WRITE 的 TENANT_ADMIN / CUSTOMER_USER 直连运行 → AccessDeniedException（403），且 `SimulationService.run` 调用计数 = 0（Mockito `verifyNoInteractions` 替身计数） | L3 `SimulationControllerPiiMaskingTest` | 预期 GREEN（行为已在，补自动化覆盖；Q3 裁决回归锁定）。L4 真 TENANT_ADMIN 反例因环境无「未授权 TENANT_ADMIN 账号」且不新建账号（任务边界）→ 单列环境受限，由 L3 计数断言承载 AC05 判据 | R3-b |
| TC-14 | 失败响应 run_id 关联：内核域失败（未知算例 404）后日志增量必须出现请求级 UUID v4 run_id；非 200 响应按契约「不承诺」只断言状态码 + errorCode 结构（31/32/10/20），**不作 run_id 存在性/缺席断言**；未收敛 200 必含 run_id 且与日志严格相等（L3） | L3 `SimulationControllerRunIdCorrelationTest` + L4（404 日志增量 + 错误结构矩阵） | **RED**（AUD-10：候选 run_id 在 `service.run` 之后生成，失败路径无 run_id 可关联） | R3-c |
| TC-15 | run_id 请求级生成来源：①请求体伪 run_id（`00000000-0000-4000-8000-000000000000`）被忽略，响应为服务端 UUID v4；②成功响应 run_id 与控制器日志行严格相等（契约 §3.1 日志关联的自动化落地） | L3 `SimulationControllerRunIdCorrelationTest` + L4 | 预期 GREEN（成功面行为已在，补覆盖） | R3-d |
| TC-16 | `check_node.vm_pu` / `buses[].vm_pu` 契约面：响应保留标幺字段（数值有限、≤6 位小数、check_node 与 buses[5] 同值同源）——契约不变，L2 三键为展示层收窄（S1R-10 §2.7 已确认） | L4 `simulation-runid-pii-r3.test.mjs` | 预期 GREEN（回归锁定；登记口径见下） | R3-f |
| R3-e | 401 有控复现（诊断活动，非 AC 断言）：正常登录 `token` 字段 → 双头对照 → 401/10 vs 401/11 vs 403 逐形态复现；不回显 token | `runs/S1R-02/tools/401-repro.mjs` + `401-root-cause-classification.md` | 结论：操作问题（token/格式）高度可能，服务缺陷未复现；附加发现 refreshToken 误用 → 500、裸 token 无 Bearer → 404（单列交 SM/Architect 裁决） | R3-e |

**r3 执行结果（候选 f903e4a，2026-12-28）**：17 用例 = **7 RED + 10 GREEN + 0 跳过**。
- RED×7（全部指向候选真实缺陷，非环境故障）：TC-12 日志面×2（L3 成功行/拒绝行含邮箱）+ TC-12 日志文件面×2（L4 授权运行/403 拒绝增量含邮箱）+ TC-12 页面面×1（L5 预览区原文渲染邮箱）+ TC-14 失败路径×2（L3 内核失败无 run_id；L4 404 日志增量无 run_id）。
- GREEN×10：TC-13×2（TENANT_ADMIN/CUSTOMER 零调用）、TC-14 未收敛 run_id 与错误结构矩阵、TC-15×2（伪 run_id 忽略 + 响应==日志行）、TC-16（vm_pu 契约面）、TC-12 响应面（L3/L4）。
- 原始日志：`runs/S1R-02/logs/`（L3/L4/L5 全量 TAP/mvn 输出；`L3-r3-newtests.baseline-tree-INVALID.out` 为误在基线树的一次执行，留档不作 RED 依据）。

**口径登记（交 Architect 确认，QA 不改契约）**：
1. `check_node.vm_pu`：API 契约要求响应含 6 位小数标幺（L4 已证）；前端数据层 `parseSuccess` 收窄为三键属**展示层自由度**（S1R-10 §2.7 已登记），r3 在 L4 层冻结服务端响应面，未来若页面需展示标幺值须走 SDP 4.5。
2. 页面 app 外壳账号菜单显示登录账号邮箱：平台基线行为、非本轮 AC 断言对象；r3 以 diagnostic 记录（`logs/e2e-login-probe.png` 及探针输出），是否纳入 AC04 断言范围由 Architect/组长按 SDP 4.5 裁决。
3. 401 复现附加发现（refreshToken 误用 → 500 GENERAL NPE；裸 token 无 Bearer → 404）：平台基线鉴权面，QA 未自行开缺陷单，见 `401-root-cause-classification.md` §3。
