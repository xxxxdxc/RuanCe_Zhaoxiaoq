# QA 独立验证报告 — S1R-06（最终统一候选全套独立验证）

| 项目 | 值 |
|---|---|
| 任务 | t_daa68be6（S1R-06）· 组长指令六 + 审计 AUD-04/08/11/16/19 · SM 恢复增量（2026-12-28 12:52）+ 复验启动确认（19:51） |
| 执行 | QA Agent run 1（2026-12-28 19:56–20:3x 北京时间）· Skill independent-retest / red-verification |
| **结论** | **技术验证通过（decision = passed）**——原 54 项 54/54 全过 0 跳过；r3 新增 17/17 全过 0 跳过；S1-013 独立验证 7/7；S1-017 独立验证 24/24；401/脱敏/反例/真链路证据全部成立；**零新登记产品缺陷、零未关闭阻塞缺陷** |
| 边界 | 本报告为 QA 技术验证结论，**不替代人工验收**（人工验收由人工验收人独立实操）；全程零 git push/gh（SM 禁推条款） |

## 1. 候选绑定（五项标识 + 测试版本，7.4 口径）

| 标识 | 值 |
|---|---|
| head_sha | `07b92baa18c29fc67db37c29ab58b360b51a0655`（integration/s1-final 候选冻结点，S1R-04 产出） |
| base_sha | `185efeda5fbf2e2630b4aac1e62ce420a00a772a`（GOAL-001 r2 授权基线；AUD-19 测试基线口径已写入 test-plan §9） |
| tested_sha | `07b92baa18c29fc67db37c29ab58b360b51a0655`（实际构建/部署/本卡验证点，tree 9bc4a29） |
| build_id | **S1-B3-07b92baa**（devops S1R-05；boot jar 24 清单聚合 sha256 `89fa852b…b2f2`、dist 751 文件 `f7434b02…fc8c`、index.html `defa6285…682e`——3001 实出文件逐字节一致实测） |
| artifact_hash | app 镜像 `sha256:318ae30d7954…905e`、webconsole 镜像 `sha256:de431e5a3aef…4844`（候选产物，docker history COPY 层可考；本卡消费部署态未重建） |
| **最终 test_sha** | `c3c9f9b3a3fe13741bb8c83c144f2f0f41dcfab3`（test/s1-remediation-r3；冻结清单 `freeze-s1-remediation-r3.json`） |

**测试修订演进（r1/r2/r3 关系，防拼接口径）**：r1 `0e4e581`（54 用例 ID 初版）→ r2 `17b237db`（仅 E2E SC29 一条断言查找范围修订，测试缺陷修订流程，其余零改写）→ **r3 `c3c9f9b`（最终）**：r2 的 54 用例 ID 原样保留（承载 6 文件在候选树 blob 级一致，L0 实测）+ 新增 17 项（AUD-09/10 测试先行）。本卡全部结果出自**同一候选 07b92baa + 同一 test_sha c3c9f9b + 统一部署环境**（S1R-05 部署链 3001→28180→宿主机内核+compose infra），无跨版本拼接。

**独立参考数据**：PYPOWER 5.1.21 60 Hz 参考（reference_pypower.json，r2 清单 reference_version）；执行内核 venv 与部署内核同源（devops/.venv-sim，Python 3.13.7 + pandapower 3.5.6）；逐节点相对误差 ≤0.5%（T=0.5%）；run_id UUID v4 小写。

## 2. 执行汇总（四态）

| 套件 | 执行 | 通过 | 失败 | 跳过 | 判定 |
|---|---|---|---|---|---|
| 原 54 项完整复跑（L1 16 + L2 15 + L3 10 + L4 7 + L5 6 顶层/32 子例） | 54 | 54 | 0 | **0** | 通过 |
| r3 新增 17 项（L3 9 + L4 7 + L5 1） | 17 | 17 | 0 | **0** | 通过（含修复前 7 RED 全部转 GREEN） |
| S1-013 独立验证（S1-012 r2 测试 `089d9d80`，候选树 blob 一致） | 7 | 7 | 0 | 0 | 通过（exit 0） |
| S1-017 独立验证（终版测试 `7d9ecf6` 24 断言，候选树 blob 一致） | 24 | 24 | 0 | 0 | 通过（exit 0；权威=串行复跑，首轮并发窗口失败留档归类环境干扰） |
| 401 受控复现（诊断，非 AC 断言） | 10 形态 | — | — | — | §5：归类维持「操作问题高度可能」 |

环境项单列（不算失败不算 RED，详见 run-1.md §4）：①E2E 首跑 3001 preview 6 skip（哈希路由 vs pathname 判据，同条件复生产留档）→ 按冻结 run_command 预设形态（dev server）复跑 0 跳过；②S1-017 首轮与 mvn 编译并发窗口 15 失败（诊断副本 24/24 + 串行复跑 24/24）。

## 3. 逐条 AC 正反用例与真实/模拟标记（归层按 S1R-10 映射表 `58a3ad8` §3/§5）

### PBI-001/AC01 九节点结构（数量 9、编号 {1..9}、按 id 匹配）
- 正向：L2「成功运行把全部九个节点结果交给页面」· L4「真实 API 成功响应包含完整九节点…」**[真实]** · L5 SC29 **[真实]** — 全过
- 反向：L2 缺项拒绝（SC09→SC-04）· 编号重复/越界/类型拒绝（SC10→SC-05）· L3 `missingBusIsRejected`/`duplicateBusIdIsRejected` · L5 SC09-SC13 清空（23 子例）**[模拟]** — 全过

### PBI-001/AC02 对外精度（逐节点 ≤0.5% + 页面 2 位 half-up）
- 正向：L1 16 项（含逐节点容差 [1..9]）· L4 逐节点 **0.0000%** **[真实]** · L5 SC26 五组舍入边界 **[模拟]** — 全过
- 反向：L1 容差边界（超 0.5% 拒绝）· 单点超限不可平均值抵消 — 全过

### PBI-001/AC03 Bus 5 一致性（严格相等，独立 AC）
- 正向：L1 `test_check_node_is_bus5_of_same_run` · L2 check_node==buses[5] · L4 Bus 5 旧查询兼容 **[真实]** · L5 SC29 legacy 区域 336.54 **[真实]** · r3 L4 vm_pu 同值（p.u. 6 位）**[真实]** — 全过
- 反向：L3 `checkNodeMismatchIsRejected` · L2/L5 check_node 错配拒绝（L5 子例 **[模拟]**） — 全过

### PBI-001/AC04 异常输出拒绝成功化（坏输出不当成功）
- 反向（主面）：L3 契约 10/10（缺项/重复/null/非正/字符串电压、case/f_hz 错配、非 JSON、未收敛非成功）· L2 非法电压/乱序/单位面 · L5 SC09-SC13 **[模拟]** — 全过
- 正向：L3 `validKernelOutputIsReturnedAsCompleteSuccess` — 全过

### PBI-001/AC05 权限（401/403 服务端校验）
- 正向：L4 授权 tenant 运行 200 **[真实]** — 全过
- 反向：L4 未登录 401 **[真实]** · L4 customer 403 且无计算字段 **[真实]** · **r3 TC-13 TENANT_ADMIN 403 + `SimulationService.run` 零调用（verifyNoInteractions）** · L4 错误结构矩阵 401/10、403/20 **[真实]** · 401 受控复现（诊断单列 §5） — 全过

### PBI-004/AC01 run_id/收敛证据元数据
- 正向：L2 UUID v4 校验 · L4 run_id+元数据（tool/algorithm/elapsed_ms）**[真实]** · L5 页面展示 **[模拟]** · r3 响应 run_id==日志行（L3+L4）**[真实]** — 全过
- 反向：L2 缺失/非 UUID v4 拒绝 · r3 伪 run_id 请求体被忽略 — 全过

### PBI-004/AC02 失败区分与旧结果清空
- 反向：L2 未收敛含 run_id/不成功（SC08）· 失败清空 · L5 SC03/SC10 文案互斥 **[模拟]** · r3 L3/L4 内核失败路径 run_id 关联（修复前 RED→GREEN）**[真实]** — 全过

### PBI-004/AC03 重复运行（替换不追加 + run_id 唯一）
- 正向：L2 替换不追加 · L4 连续五次真实运行（Bus 5 全 336.5379 range=0、耗时 280/288/273/290/295ms、run_id 互异）**[真实]** — 全过

### PBI-004/AC04 交叉·脱敏（通用口径，映射表 §2.5）
- 三面自动化（r3 TC-12）：L3 控制器日志+响应（探针邮箱）· L4 core.log 增量窗口两面 **[真实]** · L5 部署链 3001 页面预览区 **[真实]** — 全 GREEN
- 全量日志面：部署实例 core.log（19:35 起）邮箱原文 **0** 命中、token（eyJ）**0** 命中；账号字段=脱敏 userRef（`u-35701aa8acca`/`u-0eb9f20902be`）

**九节点真实仿真 + 运行标识 + 收敛证据（卡面项 8）**：五次运行全收敛且稳定；core.log 全量 24 个 run_id 全部互异（各恰 1 次），controller 行与 kernel dispatch 行同 id 关联（请求级生成贯穿内核，AUD-10 修复实证）；via-3001 全链 PASS（run 5eed2c34，200/converged/UUIDv4/9 buses/bus5）**[真实]**。

## 4. 测试基线口径（AUD-19）

- 测试运行基线 = `185efeda5fbf2e2630b4aac1e62ce420a00a772a`（七分支集成共同基点）；已写入 `sprints/S1/test-plan.md` §9（S1R-06 节，本卡追加，前八节零改写）。
- 冻结完整性：blob 级核验（`logs/L0-frozen-integrity.out`）——候选树 r3 清单 10/10 SAME + run.sh 预期偏差逐字一致；S1-012 r2（089d9d80）与 S1-017 终版（7d9ecf6）测试文件在候选树逐位一致；QA 工作区资产=冻结点 c3c9f9b 逐位一致。

## 5. 401 受控复现（R3-e 复测确认；诊断报告，不混入 AC 判定）

按 S1R-02 固化配方在最终候选 28180 复现（`logs/401-repro.out`，token 全程不回显、grep eyJ=0）：
- **标准路径（S1R-01 固化的正常登录+后续请求）未复现 401**：T1 `X-Authorization: Bearer` 200 / T2 `Authorization: Bearer` 200 / T3 真实仿真 200。
- 形态矩阵：T4 无令牌=401/10；**T5 垃圾令牌=401/10 "Invalid username or password"（与人工验收所见形态逐字一致）**；**T6 签名篡改 JWT=401/11 "Token has expired"（401/11 形态可复现）**；T7 refreshToken 当 access token=500/2（附加发现 A，沿 S1R-02）；T8 裸 token=404/32（附加发现 B，沿 S1R-02）；T9 customer=403/20。
- **根因归类（维持并强化）**：操作问题（token/格式使用不当）高度可能；服务缺陷未复现。与 S1R-01 T8、S1R-02 复现三次独立印证。不构成 AC05 失败。

## 6. 缺陷与遗留

- **新登记缺陷：无**。原 54 项回归零失败；r3 修复面（AUD-09 五面、AUD-10 失败路径）在最终候选全部转 GREEN。
- 遗留观察（非缺陷、不阻断）：① 401 附加发现 A/B（S1R-02 在案，本卡复测形态不变，归属 Developer/SM 既有处置）；② 部署链 3001 preview 为哈希路由而冻结 E2E 登录判据为 pathname——冻结测试零修改，按其预设 UI 形态（dev server）执行；如需 preview 形态覆盖属新测试需求（走修订流程）；③ S1-017 冻结测试 harness 每场景状态目录复用，失败现场会被后续场景覆盖（可观测性注记）；④ `script/build.sh` 直通出包失败（edgequery packaging 资产缺口）为 S1R-05 在案移交项，本卡未触碰。
- 缺陷复测结论：S1-012（build.sh worktree 阻断）经 r2 测试 7/7 **关闭确认**；S1-015 edge 安装缺口经 S1-017 套件 24/24 **关闭确认**（部署链首证由 S1R-05 干净安装 install-edge.sh exit 0 补充）；AUD-09/AUD-10 修复经 r3 断言 **关闭确认**。

## 7. 证据索引与可复核性

全部原始日志归档 `sprints/S1/runs/S1R-06/`（run-1.md §9 索引）；冻结清单 `sprints/S1/freeze-s1-remediation-r3.json`（test_sha c3c9f9b）与 r2 清单 `freeze-s1-005-nine-node-metadata-r2.json`（test_sha 17b237db，54 ID）；AC↔TC 权威映射 `sprints/S1/ac-tc-mapping.md`（architect `58a3ad8`）；构建标识 `sprints/S1/builds/S1-B3-07b92baa/manifest.md`（integration/d1-devops @2c69c2fa，devops 区）。复核方法：在任意干净 worktree 检出 07b92baa，按 run-1.md §1.1 命令原样执行（L0 blob 核验先行）。
