# 接口契约（API Contract）· S1

| 项目 | 内容 |
|---|---|
| 轮次 / 任务 | S1 / S1-003（落实裁决，修订 S1-002） |
| 维护角色 | Architect |
| PBI 修订 | PBI-001 r1 + PBI-004 r1 |
| 关联 SRS / AC | `srs.md`；PBI-001/AC01–05、PBI-004/AC01–04 |
| 基线 | `main @ b8d8aba41a2be27ca82d582d3ef15d32aa2a1837` |
| 契约版本 | S1 r2（复用 + 扩展；响应新增 `run_id`，无新增端点） |

> 本契约描述 `POST /api/simulation/run` 的当轮约定。**复用**方法 / 路径 / 输入 / 认证；**扩展**响应字段（加性，兼容旧调用者）；**新增**无端点。旧调用者（仅读 `check_node`）不感知变化，`check_node` 保留。`run_id` 为本轮（S1 r2）落实 Q4 裁决新增的服务端唯一运行标识。

---

## 1. 方法、路径、授权和兼容性

| 项 | 约定 |
|---|---|
| 方法 / 路径 | `POST /api/simulation/run`（复用，不变） |
| 版本 | 无 URL 版本号；以响应字段加性扩展表达兼容 |
| 认证 | 平台登录（Bearer / Cookie，由平台统一认证）；未登录 → 401 |
| 权限 | 入口 `@PreAuthorize("hasAnyAuthority('TENANT_ADMIN','CUSTOMER_USER')")` + 动作 `checkSimulationAccess` 要求通用 `SIMULATION:WRITE`；不满足 → 403。**Q3 已裁决**：`TENANT_ADMIN` 不豁免 `SIMULATION:WRITE`，未持有 → 403 |
| 兼容 | `check_node` 字段保留；新增 `run_id`、`buses[]`、`elapsed_ms` 及元数据均为加性字段；不删除/不改变既有字段语义与单位 |

**分类**：复用（端点、输入、认证、`check_node`）｜扩展（`run_id` 注入、`buses[]` 透出、`elapsed_ms` 注入、元数据透出、前端类型扩展）｜新增（无）。

---

## 2. 请求

| 字段 | 类型 | 必填 | 约束 | 说明 |
|---|---|---|---|---|
| `case_id` | string | 是 | 非空、非空白、匹配 `[a-z0-9_]+`；本轮合法值 `ieee9_wscc` | 缺 / 空白 / 非字符串 → 400 |

请求样例：

```json
{ "case_id": "ieee9_wscc" }
```

> `run_id` **不接受客户端传入**，由服务端生成并返回（见 §3.1）。请求体中出现的任何 `run_id` 字段被忽略，不作为响应标识来源。

---

## 3. 响应（成功，HTTP 200，`converged=true`）

响应体为内核输出契约**原样透传** + 控制器注入字段（`run_id`、`elapsed_ms`）。字段与单位、精度如下：

| 字段 | 类型 | 单位 / 精度 | 来源 | 说明 |
|---|---|---|---|---|
| `run_id` | string | UUID v4 | 控制器（**服务端生成，本轮新增**） | 本次运行唯一标识；位置：响应顶层（与 `case_id`/`converged` 同级）；见 §3.1 |
| `case_id` | string | — | 内核 | 与请求一致 |
| `tool` | string | — | 内核 | 求解器/内核版本，如 `"pandapower 3.5.6"` |
| `python` | string | — | 内核 | Python 版本（可选展示） |
| `algorithm` | string | — | 内核 | 固定 `"nr"` |
| `base_mva` | number | MVA | 内核 | 算例基准容量（100.0） |
| `f_hz` | number | Hz | 内核 | 算例频率（60.0） |
| `converged` | boolean | — | 内核 | `true` |
| `check_node` | object | kV / p.u. | 内核 | `{ bus_id, voltage_kv, vm_pu, unit }`，**保留** |
| `check_node.bus_id` | integer | — | 内核 | 检查节点编号（5） |
| `check_node.voltage_kv` | number | kV，4 位小数 | 内核 | 检查节点电压 |
| `check_node.vm_pu` | number | p.u.，6 位小数 | 内核 | 检查节点标幺 |
| `check_node.unit` | string | — | 内核 | 固定 `"kV"` |
| `buses[]` | array | — | 内核 | 长度 = 算例节点数（9）；每项见下 |
| `buses[].id` | integer | — | 内核 | 节点编号 1–9，唯一 |
| `buses[].vm_pu` | number | p.u.，6 位小数 | 内核 | 标幺电压 |
| `buses[].va_degree` | number | °，4 位小数 | 内核 | 电压相角 |
| `buses[].voltage_kv` | number | kV，4 位小数 | 内核 | 线电压，`> 0` 且有限 |
| `totals` | object | MW / Mvar，4 位小数 | 内核 | 潮流总量（可选展示） |
| `performance` | object | ms | 内核 | `{ runs, runtime_ms_each[], runtime_ms_avg }`（内核计算耗时，可选展示） |
| `elapsed_ms` | integer | ms | 控制器（**本轮注入**） | 墙钟耗时（请求开始 → 收到结果），与运行日志同口径 |

成功响应样例（脱敏，字段语义完整；数值为 Bus 5 参考锚点，其余节点以独立参考表为准）：

```json
{
  "run_id": "1b9d6bcd-bbfd-4b2d-9b5d-ab8dfbbd4bed",
  "case_id": "ieee9_wscc",
  "tool": "pandapower 3.5.6",
  "python": "3.x.y",
  "algorithm": "nr",
  "base_mva": 100.0,
  "f_hz": 60.0,
  "converged": true,
  "check_node": { "bus_id": 5, "voltage_kv": 336.5379, "vm_pu": 0.975472, "unit": "kV" },
  "buses": [
    { "id": 1, "vm_pu": 1.0,       "va_degree": 0.0,     "voltage_kv": 345.0 },
    { "id": 2, "vm_pu": 1.0,       "va_degree": -0.0,    "voltage_kv": 345.0 },
    { "id": 3, "vm_pu": 1.0,       "va_degree": -0.0,    "voltage_kv": 345.0 },
    { "id": 4, "vm_pu": 0.985403,  "va_degree": -0.0,    "voltage_kv": 339.964 },
    { "id": 5, "vm_pu": 0.975472,  "va_degree": -0.0,    "voltage_kv": 336.5379 },
    { "id": 6, "vm_pu": 1.0,       "va_degree": -0.0,    "voltage_kv": 345.0 },
    { "id": 7, "vm_pu": 1.0,       "va_degree": -0.0,    "voltage_kv": 345.0 },
    { "id": 8, "vm_pu": 1.0,       "va_degree": -0.0,    "voltage_kv": 345.0 },
    { "id": 9, "vm_pu": 1.0,       "va_degree": -0.0,    "voltage_kv": 345.0 }
  ],
  "totals": { "p_gen_mw": 0.0, "p_load_mw": 0.0, "p_loss_mw": 0.0, "q_gen_mvar": 0.0, "q_load_mvar": 0.0 },
  "performance": { "runs": 1, "runtime_ms_each": [21.34], "runtime_ms_avg": 21.34 },
  "elapsed_ms": 62
}
```

> **精度与舍入（必读）**：`voltage_kv` 接口保留 4 位小数（内核 `round(…,4)`）；页面显示统一 **2 位 half-up**（`336.5379 → 336.54`）。数值判定用接口未舍入值对独立参考逐节点比较，再用页面 2 位显示核对。样例中的 `buses[2..9]` 电压为占位值，不得当作参考；逐节点参考以 `reference_pypower.json` 为准。

### 3.1 `run_id` 字段定义（Q4 已裁决，S1 r2）

| 项 | 约定 |
|---|---|
| 字段名 | `run_id`（响应顶层字段，与 `case_id`/`converged` 同级） |
| 类型 | `string` |
| 格式 | **UUID v4**（RFC 4122），规范小写 `8-4-4-4-12` 十六进制。正则：`^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$`。示例：`1b9d6bcd-bbfd-4b2d-9b5d-ab8dfbbd4bed` |
| 来源 | **服务端生成**：不接受客户端传入，不用内核值；由控制器层 `java.util.UUID.randomUUID().toString()` 生成 |
| 生成时机 | `SimulationController` **收到请求时**生成一次（请求级关联 id，在调用 `SimulationService.run` 之前） |
| 出现范围 | 成功（`converged=true`）与未收敛（`converged=false`）的 HTTP 200 响应均含 `run_id`；非 200 错误响应不承诺返回 `run_id` |
| 唯一性 | 每次运行生成不同 `run_id`；服务端保证单次运行内唯一（UUID v4 碰撞概率可忽略） |
| 日志关联 | 运行日志行追加 `run_id=<uuid>` 字段；页面展示 `run_id`，二者按 `run_id` **严格相等**互查（见 §5） |

---

## 4. 错误行为

| 场景 | HTTP | 响应体 | 客户端可观察行为 |
|---|---|---|---|
| `case_id` 缺失 / 空白 / 非字符串 | 400 | 平台错误结构，`BAD_REQUEST_PARAMS` | 「仿真请求参数不正确，请核对算例标识」 |
| `case_id` 不匹配 `[a-z0-9_]+` | 400 | 同上 | 同上 |
| 未知算例 | 404 | 平台错误结构，`ITEM_NOT_FOUND` | 「仿真接口或算例不存在…」 |
| 未登录 | 401 | 平台错误结构 | 「登录已失效…」 |
| 已登录无 `SIMULATION:WRITE`（含未授权 `TENANT_ADMIN`） | 403 | 平台错误结构，`PERMISSION_DENIED` | 「当前账号没有仿真权限…」 |
| 潮流未收敛 | 200 | `{ "run_id": "<uuid>", "case_id"?, "converged": false, "error": "power flow did not converge" }` | 「计算未收敛」；不展示旧结果 |
| 内核崩溃 / 读超时 / 非 JSON / 握手失败 | 5xx | 平台错误结构，`GENERAL` | 「后端服务异常…」；与「未收敛」可区分 |
| `buses` 缺项 / 编号重复 / 电压非正或非有限（坏输出） | 5xx（校验抛 `SconnectException(GENERAL)`） | 平台错误结构 | 「后端服务异常」；不呈现部分数据为成功 |

**未收敛（200）与非法输入 / 服务异常（非 200）区分**：未收敛是结果（HTTP 200，`converged=false`），不能据状态码认定计算成功；服务异常 / 坏输出是错误（非 200）。

---

## 5. 时限与关联

| 项 | 值 | 说明 |
|---|---|---|
| 前端客户端超时 | 250 000 ms | 内核启动 180 s + 计算 60 s + HTTP 余量（既有） |
| 服务读超时 | 60 s | `simulation.python.read-timeout-seconds`，超时杀内核并抛 `GENERAL` |
| 内核启动超时 | 180 s | `simulation.python.startup-timeout-seconds`，握手失败抛 `GENERAL` |
| 运行标识关联 | 日志一行：`Simulation run: run_id=<uuid>, user=<演示账号>, case=…, converged=…, node=…, voltage_kv=…, elapsed_ms=…` | 页面 `run_id` 与日志 `run_id` **严格相等**，据此互查（Q4 已裁决，S1 r2）；`elapsed_ms` 仍同口径，可按 `(run_id, user, case, converged, elapsed_ms)` 交叉核对 |
| 取消边界 | 前端 `AbortController` 中断在途请求；`reset()` / session key 变化即清旧结果 | 防止旧账号 / 过期请求结果串入 |

---

## 6. 契约测试编号与版本（AC ↔ 契约用例映射）

| AC | 契约点 | 用例关注 | 用例编号（QA 接收后填） |
|---|---|---|---|
| PBI-001/AC01 | 响应 `buses[]` 长度 9、id 集合 {1..9} | 数量 / 编号 / 单位对应 | TC 待 QA 分配 |
| PBI-001/AC02 | `voltage_kv` 4 位、页面 2 位 half-up、逐节点相对误差 ≤ 0.5%（T=0.5%，S1 r2） | 精度 / 舍入 / 容差 | 同上 |
| PBI-001/AC03 | `check_node` 与 `buses[5]` 同值同单位 | 一致性 | 同上 |
| PBI-001/AC04 | 缺项 / 重复 / 非正 / 非 JSON → 5xx 或 `converged=false`，不呈现成功 | 错误行为 | 同上 |
| PBI-001/AC05 | 未登录 401 / 无权限 403（含未授权 `TENANT_ADMIN`），计算入口 0 次 | 权限 | 同上 |
| PBI-004/AC01 | 响应含 `run_id`/`case_id`/`converged`/`tool`/`algorithm`/`elapsed_ms`，与日志按 `run_id` 严格相等对应 | 元数据 / 运行标识 | 同上 |
| PBI-004/AC02 | 未收敛 200 vs 异常 5xx 区分，无旧结果 | 失败区分 | 同上 |
| PBI-004/AC03 | 重复运行替换不追加，`run_id` 互不相同 | 状态复位 / 唯一性 | 同上 |
| PBI-004/AC04 | 页面 / 日志无凭据、账号脱敏 | 脱敏 | 同上 |

**类型与生成**：`SimulationSuccess` / `Bus` 类型随前端契约扩展（`SimulationSuccess` 增加 `run_id: string`）；接口声明变化须重新生成客户端类型，不手改生成文件掩盖契约缺失。变更契约时保留旧版本引用（本版本 S1 r2）。
