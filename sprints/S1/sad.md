# 架构设计（SAD）· S1

| 项目 | 内容 |
|---|---|
| 轮次 / 任务 | S1 / S1-003（落实裁决，修订 S1-002） |
| 维护角色 | Architect |
| PBI 修订 | PBI-001 r1 + PBI-004 r1 |
| 基线 | `main @ b8d8aba41a2be27ca82d582d3ef15d32aa2a1837` |
| SRS 版本 | S1 r2（`srs.md`） |
| 适用 AC | PBI-001/AC01–05、PBI-004/AC01–04 |
| 适用 ADR | ADR-0003（已批准） |
| SAD 版本 | S1 r2 |

---

## 1. 模块职责与允许依赖

受影响模块与源码路径（按 `doc/architecture.md` 的模块映射与 `standards/architecture.yaml`）：

| 模块 | 组件 | 源码路径 | 本轮职责变化 |
|---|---|---|---|
| webconsole | 页面 `simulation.vue` + 状态 `use-simulation.ts` | `deliverable/webconsole/src/apps/console/src/views/preview/simulation.vue` · `…/use-simulation.ts` | 扩展渲染：9 节点表 + 运行元数据（含 `run_id`）；失败区分、旧结果清除（既有） |
| webconsole | 前端契约 `simulation.ts` | `deliverable/webconsole/src/apps/console/src/api/console/simulation.ts` | **扩展** `SimulationSuccess` 增加 `run_id: string`、`buses[]` 与元数据解析/校验 |
| core | 控制器 `SimulationController` | `deliverable/core/…/controller/SimulationController.java` | **扩展**：请求收到时生成并注入 `run_id`（UUID v4）；注入 `elapsed_ms`（已计算，改为随响应返回）；日志加关联字段（见 §5） |
| core | 服务 `SimulationService` | `deliverable/core/…/service/simulation/SimulationService.java` | **扩展**：`run()` 返回前增加结果完整性校验（buses 数量/编号/电压），坏输出抛 `SconnectException(GENERAL)` |
| 内核 | `simulate.py` / `simulate_worker.py` | `script/simulation/simulate.py` · `simulate_worker.py` | **不改**：`buses[]`、`tool/python/algorithm/performance` 已产出，本轮仅消费 |

**依赖方向（ARCH-01）**：`webconsole ──REST──► core`（单向）；`SimulationController → SimulationService.run(caseId)`（服务领域不得反向依赖控制器）；`SimulationService` 经子进程 + 行协议调用 `simulate_worker.py`（`script/simulation/`）。不新增模块间依赖。

**内核访问边界（ARCH-02，ADR-0003）**：只有 `SimulationService.java`（白名单单文件）启动 / 持有内核进程。控制器与前端不得直接启动 Python 或调用内核脚本。**结果完整性校验逻辑放置在该同一文件内**（新增私有方法或就地校验），不引入新的内核启动入口，因此**无需新增 ADR**——校验是纯 Java，不启动进程，保持在 ARCH-02 白名单文件内即可。

**依赖环（ARCH-03）**：校验逻辑只依赖 `JsonNode` 与已有 `SconnectException`，不依赖控制器、不新增包间 import 环。`run_id` 由控制器层 `java.util.UUID.randomUUID()` 生成，不引入新依赖。

---

## 2. 正常与失败时序

### 2.1 成功调用链（含鉴权、校验、返回）

```mermaid
sequenceDiagram
    autonumber
    participant U as 授权仿真工程师
    participant V as 页面 simulation.vue / use-simulation
    participant API as 前端契约 simulation.ts (apiCall)
    participant C as SimulationController
    participant S as SimulationService (ARCH-02 白名单)
    participant K as simulate_worker.py → simulate.py (内核)

    U->>V: 选择 ieee9_wscc，点击「运行仿真」
    V->>V: reset() 清空旧 result/error，running=true
    V->>API: runSimulation(caseId)
    API->>C: POST /api/simulation/run {case_id:"ieee9_wscc"}
    C->>C: run_id = UUID.randomUUID()（服务端生成，本次运行唯一）
    C->>C: extractCaseId(body) 校验非空字符串
    C->>C: getCurrentUser() + checkSimulationAccess(SIMULATION:WRITE)
    alt 无权限 / 未登录
        C-->>API: 403 PERMISSION_DENIED / 401
        API-->>V: describeError → 提示
    end
    C->>S: simulationService.run(caseId)
    S->>S: loadCase(caseId)（校验 [a-z0-9_]+，读取/缓存算例）
    S->>K: 写 spec JSON 行；读结果行（readResult，跳过 ready 握手）
    K-->>S: 输出契约 JSON（converged, check_node, buses[], tool/python/algorithm/performance …）
    S->>S: 结果完整性校验（buses 长度/编号唯一/电压正且有限/check_node 一致）
    S-->>C: JsonNode result
    C->>C: elapsed = now - started；构造响应（注入 run_id + elapsed_ms）；写运行日志一行（含 run_id）
    C-->>API: 200 + 完整 JSON
    API->>API: parseResult 校验 converged/check_node/buses/run_id/元数据
    API-->>V: SimulationSuccess（含 run_id, buses[], elapsed_ms, tool, algorithm …）
    V->>U: 渲染 9 节点表 + Bus 5 标识 + 运行元数据（含 run_id）
```

### 2.2 失败 / 异常分支

```mermaid
sequenceDiagram
    autonumber
    participant API as 前端契约
    participant C as SimulationController
    participant S as SimulationService
    participant K as 内核

    Note over C: 参数 / 权限 / 资源失败
    C-->>API: 400（case_id 缺失/非法）· 403（无 SIMULATION:WRITE）· 401（未登录）· 404（未知算例）

    Note over S,K: 业务未收敛（结果，非错误）
    K-->>S: {converged:false, error:"power flow did not converge"}
    S-->>C: 原样返回（200）
    C-->>API: 200 + run_id + converged=false + error
    API-->>V: 页面提示「计算未收敛」，不展示旧结果

    Note over S,K: 服务异常 / 坏输出
    K--xS: 内核崩溃 / 读超时 / 非 JSON / 握手失败
    S-->>C: SconnectException(GENERAL) → 5xx
    S->>S: 结果完整性校验失败（buses 缺项/重复/电压非正）→ SconnectException(GENERAL)
    S-->>C: SconnectException(GENERAL) → 5xx
    C-->>API: 5xx
    API-->>V: 页面提示「后端服务异常」，与「未收敛」可区分，不展示旧结果
```

**时序要点（SDP 4.3）**

- 鉴权在计算之前：`checkSimulationAccess` 先于 `simulationService.run`，无权限/未登录时计算入口调用 0 次。
- `run_id` 在控制器收到请求时生成（先于鉴权与计算），请求级唯一，随成功/未收敛 200 响应返回，并写入运行日志（见 §3.4）。
- 结果校验在返回之前：`SimulationService` 在把内核 JSON 交给控制器前完成完整性校验，坏输出不流入前端。
- 前端二次解析：`parseResult` 再次校验 `converged/check_node/buses/run_id`，双保险；但前端校验不得替代服务端鉴权与校验。
- 前端不代鉴权、页面模拟数据不代真实计算证据。

---

## 3. 受影响边界

### 3.1 前端契约扩展（`simulation.ts`）

- `SimulationSuccess` 增加字段：`run_id: string`、`buses: Bus[]`、`elapsed_ms?: number`、`tool?: string`、`algorithm?: string`（及可选 `python?/base_mva?/f_hz?/performance?`）。
- `Bus` 类型：`{ id: number; vm_pu: number; va_degree: number; voltage_kv: number }`（`voltage_kv` 单位 kV）。
- `parseResult` 在 `converged===true` 时校验：`run_id` 为字符串且匹配 UUID v4 正则；`buses` 为数组且长度 9、`id` 唯一且为 1–9 的整数、每项 `voltage_kv` 为正有限数、`check_node.bus_id` 落在 buses 编号内；任一不满足 → 抛「后端返回的节点结果不完整或错位，未展示结果」。
- 兼容：旧响应（无 `buses`）解析为失败/不完整，不渲染为成功（新前端必须校验 `buses`，旧后端不会出现——内核已产 `buses`，但校验兜底）。

### 3.2 SimulationService 结果校验（新增，位于 ARCH-02 白名单文件内）

校验规则（`converged===true` 时必须全部满足，否则抛 `SconnectException(…, SconnectErrorCode.GENERAL)`）：

1. `buses` 存在且为数组，长度 == 算例 `bus_vn_kv` 键数（`ieee9_wscc` = 9）。
2. `buses[].id` 为整数、唯一，且集合 == 算例节点编号集合 {1..9}。
3. 每项 `voltage_kv` 为有限数且 `> 0`；`vm_pu` 为有限数。
4. `check_node.bus_id` 在 buses 编号集合内，且 `check_node.voltage_kv` 与对应 `buses[].voltage_kv` 一致（同一次计算）。

失败处理：缺项 / 重复 / 非正 / 非有限 / 无法解析 → 服务异常（5xx），**不**包装为 `converged=true`。未收敛（`converged=false` + `error`）是结果，原样返回（200），不属于校验失败。

### 3.3 内核输出 buses[] / 元数据的使用（不改内核）

- `buses[]`：前端展示与后端校验的输入，字段语义见 `api-contract.md`。
- `tool` / `python` / `algorithm`：作为「求解器与内核版本」展示（`tool` 含 pandapower 版本，`algorithm="nr"`）。
- `performance.runtime_ms_each/avg`：内核计算耗时，可选展示；页面「耗时」以控制器 `elapsed_ms`（墙钟）为准，与日志同口径。
- `base_mva` / `f_hz`：算例参数，可选展示。

### 3.4 run_id 生成与注入（控制器层，Q4 已裁决，S1 r2）

- **生成位置**：`SimulationController` 收到请求时（在调用 `SimulationService.run` 之前），以 `java.util.UUID.randomUUID().toString()` 生成，请求级唯一。
- **注入位置**：响应顶层字段 `run_id`（成功与未收敛 200 响应均含）；运行日志行追加 `run_id=<uuid>` 字段。
- **边界**：`run_id` 由控制器层生成，不进入内核、不改变 ARCH-02 白名单边界、不新增模块间依赖，**无需新 ADR**。

---

## 4. 契约版本与关联 ADR

| 关联 | 位置 | 版本 / 状态 |
|---|---|---|
| AC ↔ 契约 | `api-contract.md` §6 映射表 | S1 r2 |
| 内核启动边界 | ADR-0003（SimulationService 单文件白名单，ARCH-02） | 已批准（2026-12-24） |
| 模块依赖 | `doc/architecture.md` + `standards/architecture.yaml`（ARCH-01/02/03） | v1（proposed） |

**无新 ADR**：本轮不引入新的内核启动入口、不改变模块边界、不新增外部契约端点；结果校验在 ARCH-02 白名单文件内以纯 Java 完成，`run_id` 由控制器层纯 Java 生成，均无新的关键取舍，故按 SDP「没有新架构取舍时在 SAD 引用现有 ADR」。

---

## 5. 风险、验证方式与回退

| 风险 | 影响 | 验证方式 | 回退触发 / 恢复 |
|---|---|---|---|
| 节点编号与电压错位 | 误展示错误电压 | AC01 + SC-06：按 `id` 匹配不按下标；QA 用「错位样例」断言失败 | 校验失败即回退前端渲染逻辑 |
| 页面二次舍入与接口值混淆 | 精度争议 | AC02：接口 4 位 vs 页面 2 位分层核对；逐节点相对误差 ≤ 0.5% | 恢复 2 位 half-up 口径 |
| 坏输出未拦截被误显为成功 | 误判结果可信 | AC04：服务端校验 + 前端二次解析双保险 | 校验抛异常，不渲染成功 |
| 失败后残留旧结果 | 串结果 | AC02(PBI-004)：`use-simulation.reset` 清空；session key 变化即清 | 恢复 reset 语义 |
| 运行标识泄露账号隐私 | 隐私 | AC04(PBI-004)：日志/页面脱敏，演示账号名；`run_id` 为无 PII UUID | 回退日志字段 |
| 校验新增代码越出 ARCH-02 白名单 | 架构违规 | ARCH-02 检查（`script/check/architecture.sh`）命中 `SimulationService.java` 单一文件 | 校验逻辑保持在白名单文件内，否则新建 ADR |
| `run_id` 缺失或非 UUID 格式 | 页面↔日志无法强关联 | AC01(PBI-004) + `parseResult` 校验 UUID v4 正则 | 前端拒绝渲染为成功，提示运行标识不完整 |

**验证方式（D1 复用）**：`script/test/run.sh java`（含 `SimulationServiceContractTest` 扩展坏输出用例）、`node --test script/test/simulation-nine-node.test.mjs`（数据层字段与非法值拒绝，含 `run_id` 格式与唯一性）、`script/test/ui/…`（浏览器舍入与 9 节点渲染，需候选后端 + 前端 + Chrome）。ARCH-01~03 按 `script/check/architecture.sh --self-test / --base <ref>` 复检，记录规则版本与 head/base。
