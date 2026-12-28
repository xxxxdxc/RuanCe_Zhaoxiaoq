# S2-003 run-1 · S2 冻结测试与 RED 判定（QA，test/s2-freeze-r1）

| 项 | 值 |
|---|---|
| 任务 | S2-003（看板 t_1617221a）：S2 冻结测试——PBI-005 r1 视觉一致性 AC01–09 + PBI-002 r2 功能（RED 先行） |
| 角色 / 执行 | qa（Hermes Profile qa；GLM via Z.AI） |
| 冻结分支 | `test/s2-freeze-r1`，基座 `origin/main @ 3451d113bdce7f0a8097564b5adf672348ed21a2`（qa-source provenance：分叉点=当前 main，与 r4 无叠加） |
| 判据来源 | `sprints/S2/srs.md`（S2 r1）§7.0/§7.1 + `api-contract.md`（S2 r1）V1–V10/effective_loads/兼容性 + `sad.md` §2.1/§2.2；上游 `ui-consistency-spec.md` @6f3afec/d1a498e（CR-01~10，AC 化后以 SRS 为准） |
| SRS/契约版本 | S2 r1（Architect integration/d1-architect @6f3afec + r1 review fixes d1a498e） |
| 基线健康 | S1 已验收候选 `07b92baa`（integration/s1-final；行为语义=S2 功能基线，SRS §12 D1 记载 S1 代码载体待 SM/Developer 登记实现基底——**判据与载体无关**，本卡 RED 判定环境选 07b92baa 候选=「无 PBI-005 改造、无 load_overrides 实现」的当前产品） |
| RED 判定环境 | 统一部署链（S1R-05 配方原样）：infra compose 8 容器 Up healthy（12h+）→ 宿主机 core 28180（07b92baa 树 `mvn.cmd spring-boot:run`，gitcommitid skip，`SIMULATION_PYTHON_EXECUTABLE=devops/.venv-sim` Python 3.13.7 + pandapower 3.5.6）→ 前端 vite dev server 3005（`VITE_XY_TARGET=http://localhost:28180`，S1R-06 先例端口）；浏览器 Chrome（C:/Program Files/Google/Chrome）+ playwright-core（D:/Temp/s2-e2e-deps 独立安装，不动被测树依赖） |
| 冒烟 | 登录 tenant@sconnect.org ✓；真实运行 converged=true、run_id=41758a17-…、buses=9、check_node Bus 5 = 336.5379 kV（与 S1 独立参考逐位一致） |
| 环境故障单列 | bash 版 mvn classworlds 损坏（改 mvn.cmd 直调）；MSYS TMPDIR 路径 node 不可达（改绝对 Windows 路径）；均为执行器适配，不判 RED |

## 测试资产（全部新增，只增不改 S1 冻结断言 r4）

| 文件 | 覆盖 | 用例 |
|---|---|---|
| `script/test/ui/simulation-consistency-s2.e2e.mjs` | PBI-005/AC01–08（浏览器 DOM/计算样式/视口矩阵/i18n/aria） | 21 顶层用例 |
| `script/test/simulation-load-overrides-s2.test.mjs` | PBI-002/AC02–07 服务端契约面（V1–V10、effective_loads、兼容、401/403） | 24 顶层用例 |
| `script/test/ui/simulation-load-overrides-s2.e2e.mjs` | PBI-002/AC01 前端拦截 + AC02/06/07 页面面 | 7 顶层用例 |
| `script/test/s2-load-recompute.py` | AC02 独立复算工具：pandapower 3.5.6 按算例 spec 建网（独立于产品内核代码路径）；基线负荷复算与 PYPOWER 参考表逐位一致（336.5379 等） | — |

AC09（S1 验收集全量复跑）不在本卡执行：其判定对象是含候选实现的构建，执行入口=S1 冻结测试集（test/s1-remediation-r4 @e2e08e6c）在候选构建上复跑（SRS §7.0 AC09），随候选验证阶段执行并留证。

## RED 判定结果（2026-12-29，run-1 权威判定=test_sha 3faa579 定稿版复跑）

| 套件 | 统计 | 原始输出 |
|---|---|---|
| L4 API（PBI-002 服务端面） | 24 = **14 RED** + 9 GREEN + 1 单列跳过 | `logs/L4-api-red-tap.out` |
| L5 视觉一致性（PBI-005 AC01–08） | 22 = **12 RED** + 10 GREEN（回归保护型）+ 0 跳过 | `logs/L5-consistency-red-tap.out` |
| L5 PBI-002 前端面 | 7 = **4 RED** + 3 GREEN + 0 跳过 | `logs/L5-load-overrides-red-tap.out` |
| **合计** | **53 = 30 有效 RED + 22 GREEN + 1 环境单列** | |

有效 RED（失败断言均指向功能缺失，非环境错误）：

- **AC04 V1–V7 拒绝矩阵 11 例全 RED**：`应拒绝（400），实际 HTTP 200`——当前产品忽略 load_overrides 字段（截图/响应实证 load_overrides 未被校验，穿透至基线运行）。
- **AC04/V10 RED**：`超范围覆盖应不收敛（converged=false），实际 converged=true`——覆盖值被忽略后按基线运行。
- **AC02 effective_loads 2 例 RED**：含覆盖成功响应无 `effective_loads` 字段（加性字段未实现）。
- **视觉一致性 RED（12 例）**：AC01 自绘页头/壳（D4/D9）、AC02 明暗两轮主题令牌偏离（D1：`#f5f7fa ≠ --background`）、AC03 紫色系（D2）、AC03b 焦点环紫色（D2/D5）、AC04 28px 标题/圆角/标题区（D5/D6）、AC05 原生 select/裸 button（D3）、AC06 加载态无平台 loading 形态/语义色偏离/空态非令牌（CR-08/D7）、AC08 en_US 下内容区 174 个 CJK 字符（D8）。
- AC07 行为面在 RED 判定环境 **GREEN（9/8 档全过，回归保护型）**：四档×明暗均无横向滚动、移动断点行为与 device/list 一致——S1 自写 @media(640px) 恰好覆盖行为后果，其「源码消除」由架构评审保障（浏览器不可断言源码）；375 截图存证 `logs/ac07-shots/`（D1–D7 差异清晰可见：白底/紫色按钮/原生 select/自绘页头）。

GREEN（兼容面，验证 S1 行为保留）：AC03 三形态等同 S1 且无 effective_loads、S1 参考值逐节点 ≤0.5%（336.5379 等逐位一致）、V8 未知字段忽略、未知算例 404（stdin 0 次）、401/403 鉴权、AC06 元数据（UUID v4/tool/algorithm/elapsed_ms）。

单列跳过（环境/前置，不算 RED）：
- L4 `AC02/SC-02 独立复算`：RED 环境无 effective_loads，复算前置（复算输入与 effective_loads 逐字段一致）不满足——AC02 判据本体已由 SC-01/SC-03 RED 承载。
- L5 `AC08 i18n`：首跑语言切换 widget 定位失败，run-1 修正为逐按钮探测后重跑（见下）。

## 测试程序缺陷修正（冻结前，保留过程记录）

1. `${CONTENT_SCOPE} button` 逗号歧义（`.preview-shell` 分支脱离 button 限定命中容器）→ `scoped()` 生成器，两个 E2E 文件共 13 处。
2. AC02 body 断言过严（框架 body 非页面关键元素）→ 页面主容器背景断言。
3. AC08b role=alert 为失败分支条件渲染 → 初始态断 status/aria-busy/aria-live + 注入 5xx 后断 alert。
4. AC03b programmatic focus 不触发 :focus-visible → 键盘 Tab 真实用户路径。
5. AC06 空态灰度检测排除 slate 蓝灰（|r-b|<24 过严）→ spread<40 + --muted-foreground 运行时令牌命中。
6. AC06 加载态断言收紧为平台形态（ant-btn-loading + disabled，CR-08）。

## 结论

decision=RED 有效：S2 冻结测试对「无 PBI-005 改造、无 load_overrides 实现」的当前产品取得预期 RED 面（视觉一致性主体 + load_overrides 校验/响应面全 RED），兼容面 GREEN 证实 S1 行为保留；环境项单列未混入。test_sha 与冻结清单见 `sprints/S2/freeze-s2-r1.json`，Developer 复现命令与判据见清单 `run_command`。

## 局限注记

- RED 判定环境基于 07b92baa 候选（S1 验收行为），非基座 3451d11（其不含 S1 行为等价代码，SRS §12 D1——兼容性 GREEN 判定依赖 SRS §3 前置 2，故选 07b92baa）；Developer 在实现基底（合并 07b92baa 或等价移植）上复现同一 RED 面。
- AC07 的 D10「源码消除」与 AC05/AC06 平台控件改造在 RED 环境分别由架构评审与 AC01–05 其余 RED 承载，浏览器可观察面当前满足。
- core.log stdin 0 次日志面在 V1–V7 用例中因状态码断言先失败未独立留证（断言顺序）；404 用例该面独立验证通过。
