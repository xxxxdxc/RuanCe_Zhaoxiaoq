# 需求规格说明书（SRS）· S1

| 项目 | 内容 |
|---|---|
| 轮次 / 任务 | S1 / S1-003（落实裁决，修订 S1-002） |
| 维护角色 | Architect |
| 产品目标 | GOAL-001 r2（组长夏章程 2026-12-24 批准） |
| 选定候选 | PBI-001 r1（九节点全量电压展示）+ PBI-004 r1（运行标识与收敛证据展示） |
| 基线 | `main @ b8d8aba41a2be27ca82d582d3ef15d32aa2a1837` |
| 计划入口 | S1-001 附件 `s1-001-candidates.json`（PBI-001/AC01–05、PBI-004/AC01–04 草案） |
| 适用 ADR | ADR-0003（已批准，SimulationService 单文件白名单，ARCH-02） |
| SRS 版本 | S1 r2（落实组长裁决 Q1/Q3/Q4；对 PBI-001 r1 + PBI-004 r1） |

> 本 SRS 只描述本轮选定行为，不由实现倒推，也不引用旧 PR #6（`bf1577a`）的实现/测试/日志。逐节点独立参考值仅作 QA 判据来源，不作为本轮页面功能（PBI-003 未选入）。Q1/Q3/Q4 三项待澄清项已由组长夏章程于 2026-12-24 裁决，生效版本为 **S1 r2**（结论见 §11）。

---

## 1. 目标、用户故事与范围边界

### 1.1 用户故事

- **US-001（九节点全量电压展示）**　作为「授权仿真工程师」，在既有仿真入口运行标准算例 `ieee9_wscc` 后，我希望页面按节点编号展示全部 9 个节点的电压（编号、电压、单位一一对应，保留 Bus 5 单独标识），以获得对整网电压分布的可理解视图，避免以单一节点误判负荷变化对电网的影响。
- **US-002（运行标识与收敛证据展示）**　作为「授权仿真工程师」，在每次运行后，我希望看到本次运行的算例、运行标识/时间、收敛状态、求解器与内核版本、耗时等关联信息，失败时能区分失败原因且不看到上一次的旧结果，以确认页面数字确实来自我刚才那次真实计算。

### 1.2 业务目的

消除 G1（单点展示丢弃其余 8 节点）与 G4（页面数字与真实计算难对应）两项差距，直接支撑 GOAL-001 r2 的可理解性、可信度与可用性目标。后端真实计算链路已具备（`SimulationService → simulate_worker.py → simulate.py`），内核已返回 `buses[]` 与运行元数据；本轮改动集中在前端契约扩展、结果完整性校验与元数据透出，不引入新求解器或新入口。

### 1.3 范围边界

**纳入本轮**

1. `ieee9_wscc` 全 9 节点电压在页面按编号展示，保留 Bus 5 单独标识（PBI-001）。
2. 后端对内核返回结果的完整性校验（buses 数量、编号唯一、电压为正且有限），坏输出不得以 `converged=true` 成功返回（PBI-001/AC04）。
3. 页面展示本次运行的算例、收敛状态、求解器/内核版本与耗时，失败区分原因且不展示旧结果（PBI-004）。
4. 响应新增 `buses[]` 透出（内核已产生，前端契约扩展）、`elapsed_ms`（控制器注入）与 `run_id`（控制器注入，UUID v4，服务端生成），全部为加性字段。

**不做范围（本轮不承诺）**

- 自定义负荷输入（PBI-002 r1，未选入）。
- 逐节点独立参考对照作为页面功能（PBI-003 r1，未选入；参考值仅作 QA 判据）。
- 电压预警、电网拓扑可视化、新的 HTTP 内核服务、新的算例或求解器。
- 修改算例定义、内核算法（`nr`）、`check_node` 既有字段或鉴权方式。
- 修改 `product-backlog.yaml`、产品目标或任何业务代码（本设计阶段只写产物，不改代码）。

---

## 2. 参与者与权限矩阵

| 参与者 | 前置身份 | 可执行动作 | 失败时的可观察结果 |
|---|---|---|---|
| 授权仿真工程师 | 平台已登录 + 通用权限 `SIMULATION:WRITE`（角色 `SIMULATION_ENGINEER` 以 GENERIC 类型创建，承载 `{"SIMULATION":["WRITE"]}`） | 运行 `ieee9_wscc`，查看 9 节点与运行元数据 | —（正常 200） |
| 已登录无权限账号 | 平台已登录，但无通用 `SIMULATION:WRITE`（如只读普通用户；含未授权运行仿真的 `TENANT_ADMIN`） | 仅可访问页面，无法运行仿真 | 直连接口 → HTTP 403 `PERMISSION_DENIED`，`SimulationService.run` 调用 0 次 |
| 未登录用户 | 无有效认证 | 无法取得结果 | 直连接口 → HTTP 401（未认证） |
| （管理侧）租户管理员 | `TENANT_ADMIN` | 仿真权限授权页（既有功能，非本轮改动对象） | — |

**权限要点**

- 后端鉴权分两层：`@PreAuthorize("hasAnyAuthority('TENANT_ADMIN','CUSTOMER_USER')")`（入口身份）与 `checkSimulationAccess` 的通用 `SIMULATION:WRITE`（动作权限）。二者都满足才进入计算。
- 后端鉴权不被前端菜单隐藏替代：直接调用 `POST /api/simulation/run` 同样须经服务端校验（PBI-001/AC05）。
- **Q3 已裁决（S1 r2）**：权限保持现状，不新增豁免——`TENANT_ADMIN` **不豁免** `SIMULATION:WRITE`，未持有时调用仍返回 403。

---

## 3. 前置状态

1. 平台可登录，账号矩阵就绪（未登录 / 无权限账号 / 已授权仿真工程师），见 `standards/permissions.yaml` 与 QA 受控测试账号矩阵。
2. 仿真内核（`simulate_worker.py`，import pandapower 约 8–17 s）已启动并完成 `ready` 握手；首次请求可能触发内核预热，属正常等待。
3. 算例资源 `ieee9_wscc.json` 存在（`simulation/ieee9_wscc.json`），`f_hz=60`、`base_mva=100`、`check_bus_id=5`、节点 1–9。
4. 环境健康：PostgreSQL/Redis/ZooKeeper 等平台依赖就绪（单机 Docker，见 `deployment.md` 当轮版本）。
5. 测试数据来源：标准算例 `ieee9_wscc`；独立参考值来自独立来源（pandapower 3.5.6 / PYPOWER 5.1.21 逐节点参考表 `reference_pypower.json`），Bus 5 参考值为 **336.5379 kV（0.975472 p.u.）**，非被测实现输出。

---

## 4. 输入范围、单位、精度与默认值

| 字段 | 类型 | 必填 | 允许值 / 范围 | 单位 / 精度 | 默认值 |
|---|---|---|---|---|---|
| `case_id`（请求体唯一字段） | string | 是 | 匹配 `[a-z0-9_]+`；本轮合法值为 `ieee9_wscc` | — | 无默认；缺失/空白/非字符串 → 400 |

**计算层精度（内核产出，接口原样透传，不做二次换算）**

| 字段 | 单位 | 接口精度（舍入到） | 说明 |
|---|---|---|---|
| `voltage_kv` | kV | 4 位小数 | 由 `vm_pu × vn_kv` 得出，内核 `round(…, 4)` |
| `vm_pu` | p.u.（标幺，无量纲） | 6 位小数 | 内核 `round(…, 6)` |
| `va_degree` | °（度） | 4 位小数 | 内核 `round(…, 4)` |
| `elapsed_ms` | ms | 整数 | 控制器墙钟（请求开始到收到结果），`System.currentTimeMillis()` 差值 |
| `run_id` | — | 字符串 | UUID v4（服务端生成，无单位/精度） |

**显示层精度（页面，与接口精度区分）**

- 电压统一按十进制 **half-up 保留 2 位小数**：`336.5379 kV → 336.54 kV`（与既有 Bus 5 显示行为一致）。所有 9 节点同口径。
- 单位统一标注 `kV`（字段名 `voltage_kv` 已隐含；`check_node.unit` 亦为 `"kV"`）。
- 页面另行保留「后端原始电压（保留返回精度，供核对）」的脚注行为，与既有 Bus 5 一致，扩展到全节点。

---

## 5. 可观察输出（概述，完整契约见 `api-contract.md`）

成功（HTTP 200，`converged=true`）响应包含且至少包含：

- `case_id`、`converged`、`check_node`（`bus_id=5`、`voltage_kv`、`vm_pu`、`unit="kV"`）——**既有字段保留**。
- `run_id`：UUID v4 字符串，服务端生成，本次运行唯一标识（响应顶层，S1 r2 新增）。
- `buses[]`：长度 9，每项 `{ id: 1..9, vm_pu, va_degree, voltage_kv }`，`id` 唯一且与算例节点编号一致，`voltage_kv` 为正且有限。
- 运行元数据：`tool`（如 `"pandapower 3.5.6"`）、`python`、`algorithm`（`"nr"`）、`base_mva`、`f_hz`、`performance`（内核已产出）；`elapsed_ms`（控制器注入，本次新增）。
- 页面可见：9 节点表（编号、电压、单位，Bus 5 单独标识）、本次 `case_id`、`run_id`、收敛状态、`tool`/`algorithm`、`elapsed_ms`。

失败（业务未收敛，HTTP 200）：`{ case_id?, run_id, converged: false, error: "<原因>" }`。

异常（HTTP 非 200）：400 / 401 / 403 / 404 / 5xx，见 `api-contract.md` §错误行为。

---

## 6. 场景 SC

| 编号 | 类型 | 前置状态 | 事件序列 | 期望响应 / 可观察结果 |
|---|---|---|---|---|
| SC-01 | 正常 | 授权账号、健康环境、`ieee9_wscc` | 运行一次 | HTTP 200，`converged=true`，`buses[]` 长度 9、编号 1–9 各一次；页面展示 9 节点 + 元数据；日志出现同一 `run_id/user/case/converged/elapsed_ms` 一行 |
| SC-02 | 正常（逐节点核对） | 有完整结果 + 独立参考表 | 按编号比较接口值与参考值 | 每节点相对误差 ≤ 0.5%（T=0.5%，已裁决）；页面按 2 位 half-up 显示；平均值不得掩盖单项失败 |
| SC-03 | 失败（未收敛） | 先成功，再构造 `converged=false` 或 `error` | 再次运行 | 页面明确提示失败（未收敛），不展示上一次成功结果；允许恢复后重试 |
| SC-04 | 异常（缺项） | 内核返回 `buses` 缺失或长度 ≠ 9 | 解析结果 | 后端校验拒绝，不以 `converged=true` 成功返回；页面报错，不呈现部分数据 |
| SC-05 | 异常（编号重复） | `buses[]` 出现重复 `id` | 解析结果 | 同上，拒绝并报错 |
| SC-06 | 异常（错位） | 两个不同节点电压互换 / 编号与电压错配 | 解析结果 | 按编号而非下标校验，编号或单位不符即使数值合格也判失败 |
| SC-07 | 正常（重复运行） | 相同版本、环境、输入 | 连续运行两次 | 结果替换不追加，输入输出归属本次；切换算例或账号时旧结果清除；每次运行 `run_id` 不同（服务端唯一） |
| SC-08 | 权限（未登录） | 未登录 | 直达接口 `POST /api/simulation/run` | HTTP 401，无计算结果 |
| SC-09 | 权限（无权限） | 已登录但无 `SIMULATION:WRITE`（含未授权的 `TENANT_ADMIN`） | 直达接口（合法 `case_id`） | HTTP 403，`SimulationService.run` 调用 0 次 |
| SC-10 | 失败（服务异常/超时/坏输出） | 内核崩溃 / 读超时 / 非 JSON / 电压非正 | 运行 | 服务异常（5xx）与「未收敛（200）」可区分；页面提示「后端服务异常」而非「计算未收敛」，且不展示旧结果 |

---

## 7. 验收条件 AC（可测判据）

> 稳定编号沿用 PBI-001/ACxx、PBI-004/ACxx。每条给出可判定的数量 / 值 / 单位 / 状态 / 权限 / 版本。

### 7.1 PBI-001（九节点全量电压展示）

| AC | 参与者与前置 | 输入与动作 | 可观察预期（可测判据） | 设计 / 契约 / 复核方法 |
|---|---|---|---|---|
| PBI-001/AC01 | 授权仿真工程师，健康环境 | 运行 `ieee9_wscc` 一次 | 接口返回 `buses[]` 长度恰为 **9**；`id` 集合恰为 `{1,2,3,4,5,6,7,8,9}`（每个出现一次，不重复、不缺失）；页面渲染 9 行，每行编号、电压（kV，2 位小数）、单位 kV 一一对应（按 `id` 匹配，不按数组下标） | `api-contract.md` §输出结构；QA 断言 `buses.length===9` 且 `id` 去重后集合等于 1–9 |
| PBI-001/AC02 | 有独立参考表（pandapower/PYPOWER 逐节点） | 按编号比较接口 `voltage_kv`（未舍入）与参考值 | 每节点相对误差 `|实测 − 参考| ÷ 参考 × 100%` **≤ 0.5%（T=0.5%，已裁决，S1 r2）**；**逐节点独立判定，不用平均值抵消单项失败**；页面显示值 = `round_half_up(接口值, 2)`（Bus 5 `336.5379 → 336.54`） | `api-contract.md` §精度与舍入；QA 用未舍入参考值逐节点计算相对误差并断言 ≤ 0.5%，再核对页面 2 位显示 |
| PBI-001/AC03 | 同上 | 检查 Bus 5 | `check_node.bus_id === 5`；`check_node.voltage_kv` 与 `buses[]` 中 `id===5` 的 `voltage_kv` **完全相等**（同一次计算、同值）；页面 Bus 5 行单独标识且与 `check_node` 展示值一致，单位同为 kV | 保留 `check_node` 兼容字段；QA 断言二者数值严格相等（不因舍入产生差异） |
| PBI-001/AC04 | 构造坏输出样例（模拟） | 内核返回缺项（buses 缺失或长度≠9）、`id` 重复、`voltage_kv` 为 null/字符串/≤0/非有限、或非 JSON | 后端不返回 `converged=true` 成功：缺项/重复/非正 → `SimulationService` 抛 `SconnectException(GENERAL)`（→ 5xx）或返回 `converged=false`；页面**不把部分数据当成功**，按约定报错 | `sad.md` §结果校验；QA 用桩数据构造 4 类坏输出，断言无「成功」展示且错误可观察 |
| PBI-001/AC05 | 已登录无 `SIMULATION:WRITE`（含未授权 `TENANT_ADMIN`）；未登录 | 直接调用接口（合法 `case_id`） | 已登录无权限 → **HTTP 403**；未登录 → **HTTP 401**；两者 `SimulationService.run` 调用 **0 次**；不被前端菜单隐藏替代（绕过前端直连仍被拒） | `api-contract.md` §认证与权限；QA 直连接口断言状态码与计算入口调用数 |

### 7.2 PBI-004（运行标识与收敛证据展示）

| AC | 参与者与前置 | 输入与动作 | 可观察预期（可测判据） | 设计 / 契约 / 复核方法 |
|---|---|---|---|---|
| PBI-004/AC01 | 授权账号，成功运行 | 运行一次 | 页面展示：本次 `run_id`（UUID v4 字符串）、`case_id`、收敛状态 `converged=true`、求解器/内核版本 `tool`（含 pandapower 版本）与 `algorithm`（`"nr"`）、耗时 `elapsed_ms`（整数，ms）；上述值与本次接口响应一致；日志出现同一 `run_id/user/case/converged/elapsed_ms` 一行（`Simulation run: run_id=… user=… case=… converged=… … elapsed_ms=…`），页面 `run_id` 与日志 `run_id` **严格相等**，据此互查（强于 `(user, case, converged, elapsed_ms)` 组合） | `api-contract.md` §输出结构、§run_id、§时限与关联；QA 断言页面字段等于响应字段，日志含同 `run_id` + 同 case + 同 elapsed_ms |
| PBI-004/AC02 | 先成功后失败 | 先成功，再触发未收敛或服务异常 | 失败时页面**明确区分原因**：`converged=false` → 提示「计算未收敛」；5xx/异常 → 提示「后端服务异常」；**不展示上一次成功结果**（结果区为空/无旧值，输入输出不串） | `api-contract.md` §错误行为；QA 断言失败后无旧 9 节点残留，错误文案对应失败类型 |
| PBI-004/AC03 | 相同环境连续运行 | 连续运行两次 / 切换算例或账号 | 结果**替换不追加**，仅呈现最后一次的 9 节点与元数据；切换算例或账号（session key 变化）时旧结果清除；两次运行的 `run_id` 不同（服务端唯一） | `sad.md` §前端状态复位（`use-simulation.reset`）；QA 断言第二次结果覆盖第一次、无追加，且 `run_id` 互不相同 |
| PBI-004/AC04 | 任意登录账号 | 观察页面与日志 | 页面与日志**不暴露** token / 密码 / `Authorization` 头 / 敏感账号；账号名脱敏（公开演示账号名），不出现真实邮箱等 PII；`run_id` 为无 PII 的 UUID，可安全展示 | `sad.md` §日志脱敏；QA 抽查页面与日志无凭据/真实邮箱，账号为演示名 |

---

## 8. 异常与边界

| 输入/状态 | 结果 | HTTP | 说明 |
|---|---|---|---|
| `case_id` 缺失、空白、非字符串 | 参数错误 | 400 `BAD_REQUEST_PARAMS` | `extractCaseId` 拒绝，不进入计算 |
| `case_id` 不匹配 `[a-z0-9_]+` | 参数错误 | 400 | `loadCase` 校验 |
| 未知算例（如 `nope`） | 找不到资源 | 404 `ITEM_NOT_FOUND` | 算例资源不存在 |
| 未登录 | 未认证 | 401 | Spring Security 默认 |
| 已登录无 `SIMULATION:WRITE`（含未授权 `TENANT_ADMIN`） | 无权限 | 403 `PERMISSION_DENIED` | `AccessDeniedException` → `SconnectErrorResponseHandler` |
| 潮流不收敛 | 业务失败 | 200 `converged=false` + `error`（含 `run_id`） | 结果非错误，页面按「未收敛」渲染 |
| 内核崩溃 / 读超时 / 非 JSON / 握手失败 | 服务异常 | 5xx `GENERAL` | `SimulationService` 抛 `SconnectException` |
| `buses` 缺项 / 编号重复 / 电压非正或非有限 | 坏输出 | 5xx（校验抛 `SconnectException(GENERAL)`）或 `converged=false` | **不得**以 `converged=true` 成功返回 |
| NaN 电压 | 内核已拦截 | `converged=false` + `error` | `simulate.py` 在 `json.dumps` 前拦截非有限值 |

**边界**：`buses[]` 长度以算例 `bus_vn_kv` 键数为准（本轮 `ieee9_wscc` = 9）；`check_bus_id` 必须落在 `buses` 编号集合内；`voltage_kv` 必须 `> 0` 且有限。

---

## 9. 独立判据

- 逐节点相对误差公式：`|实测值 − 参考值| ÷ 参考值 × 100%`，逐节点计算，**≤ 0.5%（T=0.5%，已裁决，S1 r2）**，且**不用平均值抵消单项失败**；编号或单位不符即使误差合格也判失败。
- 独立参考值来源：pandapower 3.5.6 / PYPOWER 5.1.21 逐节点参考表（`reference_pypower.json`，SHA-256 见 `agents/architect/knowledge/simulation-contract.md`）；Bus 5 参考值 336.5379 kV（0.975472 p.u.）。参考数据版本变化后原结论失效，按新版本重新核对。
- 容差阈值 **T=0.5%** 已由组长裁决（Q1，S1 r2）：逐节点相对误差 ≤ 0.5%，作为 PBI-001/AC02 数值判据正式生效，QA 可据以写逐节点容差断言。

---

## 10. 兼容行为

- `POST /api/simulation/run` 的方法 / 路径 / 输入 / 认证不变；`check_node` 字段保留，旧调用者（仅读 Bus 5）不感知变化。
- 新增 `run_id`、`buses[]`、`elapsed_ms` 及元数据均为**加性字段**，不删除既有字段，不改既有字段语义与单位。
- Bus 5 的既有显示行为（2 位 half-up、脚注原始值）保留并扩展。
- 真实计算链路、真实鉴权、原有角色权限与业务功能保持可用（Q3 不新增豁免）。

---

## 11. 待澄清项与裁决状态

> Q1 / Q3 / Q4 已由组长夏章程于 2026-12-24 裁决，生效版本 **S1 r2**；Q2 保持冻结。裁决结论与组长裁决一致，不另行改动。

| 编号 | 主题 | 状态 | 裁决结论 / 现状（生效版本） | 影响与落实位置 |
|---|---|---|---|---|
| Q1 | **容差阈值 T** | ✅ 已裁决 | **T=0.5% 正式生效**：逐节点相对误差 `|实测 − 参考| ÷ 参考 × 100% ≤ 0.5%`，逐节点独立判定，不用平均值抵消单项失败 | PBI-001/AC02 数值判据生效；§9 独立判据同步；`api-contract.md` §6 |
| Q2 | **舍入口径** | 🔒 已冻结 | 接口 4 位小数（来自内核）；页面 2 位 half-up（`336.5379→336.54`）按既有 Bus 5 行为冻结。变更走 4.5 | PBI-001/AC01、AC02 显示判据 |
| Q3 | **权限矩阵（TENANT_ADMIN 是否豁免）** | ✅ 已裁决 | **保持现状，不新增豁免**：任何身份均须通用 `SIMULATION:WRITE`；`TENANT_ADMIN` **不豁免**，未持有 → 403 | PBI-001/AC05、SC-09、§2 权限矩阵 |
| Q4 | **运行元数据字段取舍** | ✅ 已裁决 | **新增服务端唯一 `run_id`**（UUID v4，string，控制器收到请求时生成，响应顶层返回，随运行日志关联） | PBI-004/AC01、AC03（S1 r2）；`api-contract.md` §3/§5；`sad.md` §1/§2/§3.4 |

---

## 12. 歧义记录及变更依据

- 无已登记歧义。若 QA 对同一输入写出不同预期，按 SDP 4.2 登记歧义并修订，不先写代码猜答案。
- 涉及范围、精度、权限或验收判据变化时按 SDP 4.5 报批，不因消除红灯或追赶排期单方修改验收标准。
- Q1 / Q3 / Q4 已于 **S1 r2** 裁决（结论见 §11），生效；Q2 保持冻结。
