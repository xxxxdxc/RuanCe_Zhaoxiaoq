# 人工 401 根因归类报告（S1R-02 R3-e）

| 项目 | 内容 |
|---|---|
| 任务 | S1R-02（t_1d933119）· 组长指令六第 5 条 + SM 恢复增量⑤（2026-12-28） |
| 执行 | QA run 1，2026-12-28 13:4x–13:5x（北京时间） |
| 实例 | dev-host-core **28180** @ `f903e4a1e33f2bad13575c39d369a48ff892f210`（DevOps S1R-01 固化验收链，健康留守中） |
| 方法 | 只读标准复现（SM 增量⑤改法）：正常登录取 `token` 字段 → `X-Authorization: Bearer` / `Authorization: Bearer` 双头对照 → 逐形态复现错误（401/10、401/11、403），不回显 token，只记录状态码/errorCode/message |
| 账号 | 仓库公开演示账号 `tenant@sconnect.org`、`customer@sconnect.org`（smoke.sh 同源）；未新建账号、未改权限 |
| 原始输出 | `logs/401-repro.out`（脚本 `tools/401-repro.mjs`；token 全程不落文件） |
| 关联 | 审计 AUD-08（P1，28180 人工 401 高度可能是请求 token/格式问题）；S1R-01 T8（正常登录后 25s 内 4 请求全 200，未复现） |
| 边界说明 | 本报告是**诊断报告（R3-e）**，不是 AC 断言（S1R-10 §4）：结论单列，不混入 AC04/AC05 判定 |

## 1. 结论（根因归类）

**归类：操作问题（token/格式使用不当）高度可能；服务缺陷未复现。**

- 以登录响应 `token` 字段为 access token、`Bearer` 前缀正确时，**无论用 `X-Authorization` 还是 `Authorization` 双头**，`GET /api/auth/user` 与 `POST /api/simulation/run` 均 **HTTP 200**（T1–T3；与 S1R-01 T8 相互印证）。28180 实例在标准用法下不存在 401。
- 验收员所述错误形态 **`401 errorCode=10 "Invalid username or password"`** 与 **T5（令牌为非 JWT 垃圾串）逐字一致**——即所发的 `Bearer` 值不是有效 JWT（错字段、截断、旧会话残留值等均会落此形态）。
- **`401 errorCode=11 "Token has expired"`** 形态已实证可复现：**JWT 签名被篡改**（格式合法但签名校验不过）即落 401/11（T6）。此为 401/10 与 401/11 的判别口径：10=令牌根本无效/缺失（AUTHENTICATION），11=JWT 校验/时效失败（JWT_TOKEN_EXPIRED）。
- 未在窗口内用「真实过期的 token」复现（无历史过期样本、不造账号/密钥）；401/11 的存在性由 T6（同码同文案路径）证实，真实过期归入同一代码路径（`SconnectErrorCode.JWT_TOKEN_EXPIRED=11`）。

**因此 AUD-08 维持「操作问题」判定且升级为有实证支撑**：人工验收 401 不是 S1 产品回归，不构成 AC05 失败；建议人工验收按 §4 复核清单执行标准登录取 `token` 字段。

## 2. 逐形态实测矩阵（2026-12-28，实例 28180 @ f903e4a）

| # | 形态 | 结果 | 判读 |
|---|---|---|---|
| T1 | 正常登录 `token` 字段 → `X-Authorization: Bearer ***` | **200** | 标准用法通过 |
| T2 | 同 token → `Authorization: Bearer ***`（双头对照） | **200** | 双头均被接受 |
| T3 | `POST /api/simulation/run`（X-Authorization） | **200** converged=true, run_id=d9240805… | 仿真链路同实例可用 |
| T4 | 无任何令牌 | **401/10** "Authentication failed" | 缺失令牌形态 |
| T5 | `Bearer not-a-jwt-garbage` | **401/10** "Invalid username or password" | **与验收员所见形态一致** |
| T6 | 格式合法、签名篡改的 JWT | **401/11** "Token has expired" | JWT 校验失败/过期形态 |
| T7 | 把 `refreshToken` 当 access token 用 | **500/2** "Cannot invoke Boolean.booleanValue()…" | ⚠ 附加发现 A |
| T8 | 裸 token（无 `Bearer ` 前缀） | **404/32** "No static resource index.html." | ⚠ 附加发现 B |
| T9 | customer（已登录无 SIMULATION:WRITE） | **403/20** "You don't have permission…" | 权限形态（AC05 一致） |

错误码定义（`SconnectErrorCode`）：10=AUTHENTICATION、11=JWT_TOKEN_EXPIRED、20=PERMISSION_DENIED、2=GENERAL、32=ITEM_NOT_FOUND。

## 3. 附加发现（超出 AUD-08 范围，单列交裁决）

| 编号 | 发现 | 证据 | 初步定级与归属建议 |
|---|---|---|---|
| A | `GET /api/auth/user` 携带 **refreshToken**（当 access token）→ **HTTP 500 GENERAL**，服务端未处理异常（NPE 文案） | T7，`logs/401-repro.out` | 平台基线鉴权面（非 S1 变更域）；建议登记一般级平台缺陷/加固项，由 SM/Architect 裁决是否开卡（QA 未自行开缺陷单） |
| B | `X-Authorization: <裸 token>`（缺 `Bearer ` 前缀）→ **404** "No static resource index.html." 而非 401 | T8 | 同上；运维提示价值：人工排障时「少了 Bearer 前缀」会得到误导性 404 |
| C | 401/11 的文案为 "Token has expired"，但**签名篡改**（非真实过期）同样落入该形态 | T6 | 平台错误映射口径（JwtException→JWT_TOKEN_EXPIRED），排障时不能据 11 文案断定「真过期」 |

## 4. 人工验收/排障复核清单（依据本矩阵固化）

1. 登录 `POST /api/auth/login` → 取响应 **`token` 字段**（不是 `refreshToken`，不是整段响应）。
2. 后续请求头：`X-Authorization: Bearer <token>` 或 `Authorization: Bearer <token>`（**必须带 `Bearer ` 前缀**；缺前缀会得 404 而非 401）。
3. 401/10「Invalid username or password」→ 检查所发值是否为完整未截断的 `token` 字段值；401/11「Token has expired」→ 重新登录取新 token（旧 token 过期或被破坏）。
4. 403/20 → 账号无 `SIMULATION:WRITE`（见 AC05/T9；TENANT_ADMIN 不豁免，Q3 裁决）。
5. 复现仍异常时，按 AUD-08 修复后的验证方法保存 debug 日志与账号状态，转服务缺陷处理。

## 5. 与既有记录的一致性

- S1R-01（t_dc7fa202）T8：正常登录后 25s 窗口 4 请求全 200 → 本轮 T1–T3 相同结论，两次独立复现互相印证。
- 审计 AUD-08 的「候选核心日志无 401/Invalid username 记录」与 T4–T6 落在本轮实例上同样成立：复现后对 core.log 全量检索 `401|Invalid username|Authentication failed`，仅时间戳数字「13:03:01,401 / 13:03:09,401」两处误命中，无任何认证失败相关日志行——与「服务侧未经历异常」一致。

## 6. 边界与未覆盖

- 未实测真实过期样本（无历史 token；不伪造密钥/账号）——401/11 存在性经 T6 同码路径证实，真实过期形态单列。
- 本轮登录产生会话/审计写入（组长指令六已批准的只读标准复现窗口内）；未新建账号、未改任何账号权限、未触碰 28180 之外的实例。
- token 全程不回显、不落盘；`logs/401-repro.out` 仅含状态码/errorCode/message 与纯长度掩码（不含任何 token 字符；首跑脚本曾打印 JWT 通用前缀 4 字符，已修正脚本并重跑消除，见 run-1.md §6）。
