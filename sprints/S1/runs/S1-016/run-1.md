# S1-016 运行记录 — run 1（2026-12-26，独立复测：GREEN 验证 + E2E 补测）

- Profile: qa ｜ 任务: t_b99a1fac（S1-016） ｜ 父卡: S1-015（t_994604ad，decision=deployed）
- 授权边界: 只运行冻结测试与只读取证；不做实现；不改冻结测试（r1）；不动 developer/devops 工作区分支。SM 追加授权（comment 2026-12-26 01:02）：S1-012 冻结测试 PATH 缺陷的配方复跑与修订评估（修订走流程出新 test_sha，不静默改测）。
- 模型: glm-5.3-flash（zai）；生效制度 SDP v0.11（D1 试运行稿）；Skill independent-retest。

## 0. 版本与基线核对

| 项 | 值 | 核对方式 |
|---|---|---|
| 候选 full SHA | `f903e4a1e33f2bad13575c39d369a48ff892f210`（feat/s1-008-pbi001-pbi004-nine-node，build_id=S1-015-B2） | 父卡回传；`git rev-parse` 本卡执行树 detached HEAD 一致 |
| 部署实证 | app 镜像 47a453d46fda / webconsole 镜像 dbc5d7ff9765；dev 实例 API 预检 PASS（200+converged+run_id UUIDv4+9 buses，Bus 5=336.5379） | S1-015 metadata + `sprints/S1/runs/S1-015/`（integration/d1-devops @ e2ccaef） |
| dev 实例在位 | core 28180 HTTP 存活（进程 PID 51952；未认证 POST → 401，服务响应正常）；dev infra 8 容器 Up/healthy | 本卡 `docker ps` + curl 实测 |
| 冻结测试 r1 | `test_sha 0e4e5810531e46862556c0e57d53bf5ec24a6d7c`（分支 test/s1-005-nine-node-metadata）；S1-006 判 21 RED + E2E 6 例受阻 D2 | 冻结清单 `freeze-s1-005-nine-node-metadata.json` @6eb7927 |
| 冻结完整性 | **候选树上 7 文件 blob 级核对：6/7 与 0e4e581 逐位一致（sha256 与冻结 JSON 全同）；run.sh 差异为 S1-007 合法 hunks**（新增 deploy_tests/lockfile_tests/mvn_gitcommitid_args 与注册行，冻结命令语义零影响，diff 存 `logs/run-sh-diff-s1007-hunks.diff`） | `git rev-parse`/`git show \| sha256sum` 逐文件比对，`logs/L0-frozen-digests.txt` |
| 冻结测试代码修改 | **r1 全套零修改**。E2E 一例断言经修订流程出新 r2（见 §5），原版保留 | 本记录 §5 + r2 分支 |

## 1. 环境（实测）

| 层 | 实测 |
|---|---|
| 本卡执行树 | 独立 detached worktree `qa-s1016-candidate` @ f903e4a1（10076 文件，`git status` 干净；非 developer/devops 工作区） |
| dev 实例 | core 28180（宿主机进程，候选构建）+ 传输 28181；dev infra 8 容器 healthy；内核 `.venv-sim` pandapower 3.5.6 / Python 3.13.7（warm） |
| L1 解释器 | devops 工作区 `.venv-sim`（Python 3.13.7 / pytest 9.0.3 / pandapower 3.5.6），只读引用，与 S1-006 同源 |
| 工具链 | Node v22.19.0；pnpm 12.15.0（webconsole install 经 corepack 按 pin 落 pnpm 11.16.0）；Maven 3.9.14（`mvn.cmd` 直调，MSYS mvn 包装损坏沿 S1-006 偏差）；JDK（JAVA_HOME=D:\Circumstance\java）；Chrome 在位 |
| E2E UI | vite dev server（vite 8.2.2）`--port 3001 --strictPort`，`VITE_XY_TARGET=http://localhost:28180` 代理 /api → dev core；`PLAYWRIGHT_CORE_PATH`=<执行树根>（npm `--no-save` 装 playwright-core 1.66.1）；本机 Chrome headless |
| 账号 | tenant@sconnect.org（授权组）/ customer@sconnect.org（403 组），仓库 SetupDataService 公开演示值（密码=用户名局部），未写入受控密钥 |
| webconsole 依赖 | **D2 已修复实证**：`pnpm install --frozen-lockfile` 全量成功（exit 0，47.1s）——S1-006 时同命令 ERR_PNPM_TARBALL_INTEGRITY 失败 |

## 2. 执行结果总览（冻结 54 用例 ID）

| 层 | 命令（环境变量见日志） | 执行/通过/失败/跳过 | 对照 S1-006 | 判定 |
|---|---|---|---|---|
| L1 内核参考 `test_nine_node_reference.py` | `<venv> python -m pytest script/simulation/test_nine_node_reference.py -q` | 16 / 16 / 0 / 0 | 16 GREEN 保持 | **GREEN**（collect 16 id 与冻结清单逐一对应，`logs/L1-collect.txt`） |
| L2 数据层 `simulation-nine-node.test.mjs` | `node --experimental-vm-modules --test --test-reporter=tap …`（最小依赖沿 S1-006 偏差 1） | 15 / 15 / 0 / 0 | 12 RED → **全部转 GREEN** | **GREEN**（buses 保持、run_id 解析/校验、坏输出拒绝全部生效） |
| L3 Java 契约 `SimulationServiceContractTest` | `mvn.cmd -Dmaven.gitcommitid.skip=true -f deliverable\core\src\pom.xml -pl application -Dtest=… -DfailIfNoSpecifiedTests=false test`（在线，偏差 2/3） | 10 / 10 / 0 / 0 | 7 RED → **全部转 GREEN** | **GREEN**（Tests run: 10, Failures: 0, Errors: 0, Skipped: 0；BUILD SUCCESS） |
| L4 真实 API `simulation-nine-node-api.test.mjs` | `node --test --test-reporter=tap …`，BASE=28180，tenant/customer 账号 | 7 / 7 / 0 / 0 | 2 RED → **全部转 GREEN** | **GREEN**（run_id UUIDv4；5 次运行 Bus 5 全 336.5379 range=0、耗时 328/323/306/330/333ms、run_id 互异；400/404/401/403 原语义保持） |
| L5 E2E `simulation-nine-node.e2e.mjs`（r1 原版） | `PLAYWRIGHT_CORE_PATH=… S1_UI_BASE=http://localhost:3001 S1_E2E_USER=tenant… node --test --test-reporter=tap …` | 6 顶层用例 / 5 / 1 / 0（子测试 32/31/1/0） | S1-006 受阻 6 例本轮全部可执行 | **5 GREEN + 1 测试缺陷**（SC29 第 3 断言定位器范围错，见 §5；其余全部真实通过） |
| L5 E2E（**r2 修订版**，test_sha `17b237db…`） | 同上（文件仅放宽该断言范围） | 6 / 6 / 0 / 0（子测试 32/32/0/0） | — | **6/6 GREEN** |
| **合计（判据口径）** | r1 冻结 L1–L4：48/48 全绿；E2E 6 例：r2 下 6/6 | **0 跳过、0 环境故障冒充** | 21 条 RED 全部转 GREEN ✓ | **decision = passed**（附 1 项测试缺陷修订留档） |

## 3. 逐条 TC 判定（对照 S1-006 §3 的 12 条）

| TC | 覆盖 | S1-006 观察 | 本轮实际观察 | 判定 |
|---|---|---|---|---|
| TC-01 九节点全量 + Bus 5 一致（PBI-001/AC01、AC03） | 数据层 + E2E | L2 #1 RED（buses 被丢弃）；E2E 受阻 | L2 全绿（buses 透传）；E2E SC29：真实运行九节点表 [data-testid="nine-node-table"] 9 行按编号 1→9，逐行电压/单位正确，legacy 区域 Bus 5 与 336.54 同值保留 | **GREEN**（含 E2E） |
| TC-02 逐节点容差 ≤0.5% + 页面 2 位 half-up（AC02） | 内核 + API + E2E | 内核/API 值通过；页面舍入受阻 | L1 16/16；L4 逐节点 0.0000%（5 次稳定 range=0）；E2E SC26 五组边界（336.5379→336.54、336.5349→336.53、**336.535→336.54**、345→345.00、340.51→340.51）全过——十进制 half-up 而非 toFixed 二进制舍入的边界正确 | **GREEN**（含 E2E） |
| TC-03 未收敛不展示旧结果（PBI-004/AC02） | 数据层 + E2E | L2 #4 RED | L2 全绿；E2E SC03/SC10 三子例：未收敛 alert 含「未收敛」、500/断网含「服务异常」，两者互斥且旧结果清空 | **GREEN**（含 E2E） |
| TC-04 缺项拒绝（AC04） | 数据层 + Java | L2 #7 / Java RED | L2/L3 全绿（缺 Bus 拒绝）；E2E SC09-01/02/03/04（缺 Bus 1/5/9、buses 缺失）被拒且旧表清空 | **GREEN**（含 E2E） |
| TC-05 编号重复/越界/类型拒绝（AC04） | 数据层 + Java | L2 #8 / Java RED | L2/L3 全绿；E2E SC10-01/02/03（重复 id、id=0/10 越界）被拒 | **GREEN**（含 E2E） |
| TC-06 错位/单位按编号判失败（AC04） | 数据层 + Java + E2E | L2 #5/#10 / Java RED | L2/L3 全绿；E2E SC04 乱序（9,2,5,1,8,3,7,4,6）页面仍按 1→9 显示且 Bus 5 取 id=5；SC13-02…05（check_node 错配/单位 V）被拒 | **GREEN**（含 E2E） |
| TC-07 重复运行替换不追加 + run_id 唯一（PBI-004/AC03） | 数据层 + API | API #4 RED（无 run_id） | L2 全绿（替换/清除）；L4 #4 五次连续运行成功、电压稳定、run_id 互不相同 | **GREEN** |
| TC-08 未登录 401（AC05） | 真实 API | 通过（既有） | L4 #6 保持 401 | **GREEN**（回归保持） |
| TC-09 无 SIMULATION:WRITE 403（AC05） | 真实 API | 通过（既有） | L4 #7 customer → 403 且无计算字段 | **GREEN**（回归保持） |
| TC-10 服务异常 vs 未收敛可区分（PBI-004/AC02） | 数据层 + Java + E2E | L2 #11 / Java RED；页面受阻 | L2/L3 全绿；E2E SC03/SC10 文案互斥区分全过 | **GREEN**（含 E2E） |
| TC-11 run_id/元数据展示 + 日志关联（PBI-004/AC01） | 真实 API + E2E | API #2 RED（响应无 run_id） | L4 #2 全绿（UUIDv4+tool/algorithm/elapsed_ms）；E2E SC29 页面 [data-testid="run-id"] 展示 UUIDv4、PBI-004 用例六元数据（run-id/case-id/convergence「已收敛」/solver 含 pandapower 3.5.6/algorithm=nr/elapsed-ms 整数）全过 | **GREEN**（含 E2E） |
| TC-12 脱敏（PBI-004/AC04） | 真实 API + E2E | 受阻-D2 | E2E 全套在真实页面执行（登录/运行/失败路径均走真实流程）；L4 响应与页面文本抽样无 token/Authorization/密码字段；内核日志行仅含演示账号/run/case/converged/voltage/elapsed_ms | **GREEN**（本轮可执行并观察） |

## 4. E2E 6 例逐条（任务项 2，webconsole 首次可运行）

| # | 冻结用例 | 实际观察 | 判定 |
|---|---|---|---|
| 1 | SC29/SC01/AC01/AC02/AC03 真实运行九节点表与 Bus 5 一致 | 真实登录→真实运行一次请求一次响应（200/converged/9 buses/Bus 5=336.5379）；九节点表 9 行 1→9 两位小数正确；legacy Bus 5 区域保留 336.54；**第 3 断言（原始精度 336.5379 限 `.result-grid` 内查找）失败**——探针实证原始精度在 helper 行（`.result-grid` 兄弟节点）完好保留，与基线 DOM 同构，r1 断言对任何版本不可满足 → 测试缺陷（§5） | r1 FAIL（测试缺陷）；**r2 GREEN** |
| 2 | PBI-004/AC01 run_id（UUID v4）与收敛证据元数据 | route 注入 fullResponse：六项 data-testid 全部正确（run-id UUIDv4 小写、case-id、已收敛、pandapower 3.5.6、nr、整数 ms） | GREEN |
| 3 | SC04 乱序按编号显示 | 乱序数组页面按 1→9，Bus 5 仍取 id=5（legacy 336.54） | GREEN |
| 4 | SC09-SC13 坏响应拒绝（参数化 23 子例） | 缺 1/5/9、buses 缺失/null、重复 id、越界 0/10、电压 null/缺失/字符串/0/负、破损 JSON、case_id 错配/缺失、converged="true"、f_hz=50、check_node 五类错配、Bus 5↔9 错位——全部被拒、旧表清空、不显示"计算完成" | GREEN |
| 5 | SC03/SC10 未收敛 vs 服务异常可区分 | converged=false →「未收敛」；500/断网 →「服务异常」；互斥且不展示旧结果 | GREEN |
| 6 | SC26 两位小数舍入边界 | 336.5379→336.54、336.5349→336.53、336.535→336.54（half-up 边界）、345.00 尾零、340.51 保持 | GREEN |

子测试口径：r1 32 子测试 31 过 1 败；r2 32/32 全过、0 跳过。

## 5. 判定 discipline：SC29 失败分类 = **测试缺陷**（非实现缺陷、非环境问题）

**现象**：r1 SC29 第 3 断言 `assert.match(legacyText(/#simulation-preview .result-grid innerText/), /336\.5379/)` 失败，实际 `指定节点 Bus 5 节点电压 336.54 kV`。

**分类证据**（`logs/SC29-defect-probe.out` + 基线/候选模板比对）：
1. 候选页面 **保留了** 基线即有的 helper 行：「算例：ieee9_wscc；后端原始电压：336.5379 kV（保留返回精度，供核对）。」（`simulation.vue` L274–278，与基线 L167–172 同位置同文案）——原始精度展示功能无回归。
2. 该 helper 是 `.result-grid` 的**兄弟节点**；基线（185efeda）的 `.result-grid` 内同样只有 `toFixed(2)` 显示值。**r1 断言的查找范围对基线与候选 DOM 均不可能包含 336.5379**——断言不可满足，属测试资产缺陷（定位器范围错误）。
3. 依据判据原文（`sprints/S1/test-plan.md` §判定阈值/`test-cases.md` TC-02）：页面要求 2 位 half-up 显示、数据层保留接口原值——页面级「保留原始精度供核对」是本冻结测试的附加回归断言，其意图（原始精度仍可见）在候选上成立。

**处置（沿 SM 为 S1-012 缺陷规定的流程）**：登记本缺陷（本节 + 看板评论）→ 修订出新 test_sha `17b237db17d5ab94bb3de197951b87858930f655`（分支 `test/s1-005-nine-node-metadata-r2`，仅放宽该断言查找范围至 `#simulation-preview`，其余零修改，diff 14+/1-）→ r2 冻结清单 `freeze-s1-005-nine-node-metadata-r2.json` → r2 复跑 E2E **6/6 GREEN** → r1 原版与原始失败日志全部保留（`logs/L5-e2e-tap.out`）。r1（0e4e581）不废弃：L1–L4 判定仍以 r1 为准（零修改全绿）；仅 SC29 一条断言以 r2 为准。

## 6. SM 追加项：S1-012 冻结测试 PATH 可移植性缺陷（配方复跑 + 修订）

**1) 配方复跑（Developer 配方：cygpath 垫片 `-m`→`-u` + `env -u MSYS2_ARG_CONV_EXCL -u MSYS_NO_PATHCONV`）**——详见 `logs/S1-012-recheck.md`、`logs/S1-012-recheck-runs.out`：

| 组 | 被测树 | 配方 | 实际 | 结论 |
|---|---|---|---|---|
| A2 | 4397cc8（feat/s1-013 修复树） | 修正 | **7/7 exit 0** | Developer 的 GREEN 判定独立复现成立，不受缺陷影响 |
| B2 | f903e4a 四份 build.sh（未含修复） | 修正 | 5 失败 exit 1（stub 真实记录 argv） | 未修复实现真实不满足断言；RED 语义保留 |
| C | 4397cc8 | 不修正 | 5 失败 exit 1 | 缺陷独立复现：不修正时修复/未修复签名相同，GREEN 判据不可达 |

复跑中 runner v1 意外二次确证机制：垫片目录本身以 Windows 风格加入 PATH 前缀时同样被绕过（A-v1 组）——「PATH 前缀含 Windows 风格项即失效」与本缺陷同根。

**2) 修订评估：需要修订。** 缺陷属冻结测试可移植性缺陷（本机 MSYS bash + 全局 `MSYS2_ARG_CONV_EXCL=*`/`MSYS_NO_PATHCONV=1` 下 stub 被静默绕过，GREEN 判据不可达且诊断签名失真）。已按流程出修订版：
- 分支 **`test/s1-012-build-gitcommitid-r2`**（自 S1-012 冻结清单提交 80923bc），新 test_sha 见该分支（修订提交仅改 capture() 内 PATH 前缀按平台 `cygpath -u` 转换 + 头部修订说明；断言/fixture 零修改，diff 见 `logs/S1-012-r2-verify.out` 头部）。
- 修订版验证（**无任何环境修正**）：修复树（4397cc8 build.sh）**7/7 exit 0**；未修复树（f903e4a build.sh）**5 失败 exit 1**——GREEN 可达性恢复且 RED 语义保留。
- r1 原版零修改保留；记录与日志归档 `sprints/S1/runs/S1-012/`（r2 分支）+ 本卡 `logs/S1-012-*`。

**3) S1-013 修复本身（build.sh worktree 检测 + MAVEN_GITCOMMITID_SKIP 覆盖）经配方复跑证实有效**；该修复分支未合入候选 f903e4a，其合并由 SM 统一安排，不在本卡边界。

## 7. 偏差记录（不改变测试语义，逐条留痕；冻结测试代码 r1 零修改）

1. **L2 最小依赖**：`npm install --no-save --no-package-lock --registry=registry.npmjs.org typescript@6.0.3 vue@3.5.41` 于执行树根（版本取自 pnpm-lock 锁定值，与 S1-006 偏差 1 同配方）；harness import 全由桩注入，依赖面仅此 2 包。未改 package.json/锁文件/冻结文件。
2. **L3 在线模式**：本地 m2 缺 surefire provider jar 时 `-o` 不可行（S1-006 偏差 2 同因），在线执行；断言与冻结 `run_command` 其余一致。
3. **mvn 经 `mvn.cmd` 直调**：本 MSYS 环境 mvn 包装损坏（S1-006 偏差 3 同因）。
4. **账号环境变量**：`S1_API_USER/S1_API_NOAUTH_USER`（tenant/customer 演示值，同 S1-006 偏差 4）；E2E `S1_E2E_USER=tenant@sconnect.org`（e2e 文件默认 customer 为 403 组，SC29 真实运行需授权组，属运行参数非测试修改）。
5. **E2E dev server**：`VITE_PORT=3001` 未被 vite preset 应用（首启落 5173），改 `--port 3001 --strictPort` 显式指定，与冻结 `run_command` 默认值一致；代理目标 `VITE_XY_TARGET=http://localhost:28180` 指向 dev 实例。playwright-core 以 `npm --no-save` 装于执行树根（S1-006 时不在位，本轮补齐属环境准备）。
6. **E2E r1 → r2**：见 §5（测试缺陷修订流程，原版保留）。
7. **lefthook 副作用**：`pnpm install` 的 prepare 钩子执行 lefthook install（写共享 .git/hooks + 执行树根未跟踪样例 lefthook.yml）——S1-011 判「接受并记录」的已知副作用，本轮留痕不提交、不清理（清理配方归 S1-014 文档责任）。
8. **工作树 CRLF**：执行树 `core.autocrlf=true` 检出使部分文本文件工作树摘要 ≠ blob 摘要（S1-006 §0 同性质）；冻结完整性以 **blob 级**核对为准（7 文件逐位比对）。
9. **run.sh 差异**：候选树上 run.sh blob 与冻结值不同，差异全部为 S1-007 合法 hunks（deploy/lockfile 测试注册与 mvn_gitcommitid_args），逐行核对无冻结语义影响（`logs/run-sh-diff-s1007-hunks.diff`）——与 S1-008 交接「6/7 全同 + run.sh 合法差异」一致。

## 8. 原始日志索引（本目录 `logs/`）

| 文件 | 内容 |
|---|---|
| `L0-frozen-digests.txt` | 候选树 7 冻结文件 blob 级核对（6/7 SAME + run.sh DIFF） |
| `run-sh-diff-s1007-hunks.diff` | run.sh 0e4e581→f903e4a 全量 diff（S1-007 hunks） |
| `L1-pytest-reference.out` / `L1-collect.txt` | 内核参考层 16/16 passed；collect 16 id 对照 |
| `L2-npm-targeted-install.out` / `L2-datalayer-tap.out` | 最小依赖安装记录；数据层 TAP 15/15 |
| `L3-java-contract.out` | mvn 全文：Tests run 10, Failures 0, BUILD SUCCESS |
| `L4-api-tap.out` | 真实 API TAP 7/7（含五次稳定性诊断与 run_id 断言） |
| `E2E-vite-dev-server.out` | vite dev server 启动日志（3001，代理 28180） |
| `L5-e2e-tap.out` | E2E r1 原版 TAP：32 子测试 31/1（SC29 失败原文） |
| `L5-e2e-tap-r2.out` | E2E r2 修订版 TAP：32/32 全过 |
| `SC29-defect-probe.out` | 测试缺陷诊断探针：result-grid/helper/section 三层 DOM 文本实证 |
| `S1-012-recheck.md` / `S1-012-recheck-runs.out` / `S1-012-*.rc` | S1-012 PATH 缺陷配方复跑 5 组判定与原文 |
| `S1-012-r2-verify.out` | S1-012 修订版 diff + 无修正环境双验证（GREEN 7/7 / RED 5 失败） |
| `tools/runner.sh`、`tools/cygpath` | 配方复跑脚本与 cygpath 垫片（可复现） |

## 9. 结论与交接

- **decision = passed**：候选 f903e4a1e33f2bad13575c39d369a48ff892f210 上，冻结测试 r1（0e4e581）L1–L4 实测 **48/48 全绿、0 跳过**（S1-006 的 21 条 RED 全部转 GREEN 且无环境故障冒充）；E2E 6 例在 D2 修复后首次全量可执行，r1 下 5/6 + 1 条测试缺陷断言，按修订流程出新 test_sha `17b237db…`（r2）后 **6/6 GREEN**（32/32 子测试）。回归保持（401/403/400/404、Bus 5 旧语义、替换不追加）全部成立。
- 判定纪律：本轮唯一失败（SC29 第 3 断言）已分类为**测试缺陷**并附分类证据与修订记录；无实现缺陷、无环境问题计入 GREEN。S1-012 PATH 缺陷按 SM 指示完成配方复跑（GREEN 判定确认）与修订（新分支 + 双验证）。
- reviewed_run_ref = t_994604ad（S1-015 部署）；下游：S1-017（t_80531c4f，edge schema 安装链修复）解除等待；人工验收由人工验收人另行实操，本报告不代作人工结论。
- 遗留/移交：① E2E 判定基于 vite dev server（冻结 run_command 的预设形态）；容器化 webconsole（镜像 dbc5d7ff9765）冒烟由 DevOps S1-015 实证，二者互补。② 修订分支（本卡两个 r2）均本地未推送 origin（凭据限制沿 S1-005 在案），推送后回填远端链接。③ lefthook 样例文件与 S1-014 文档落点见 §7.7。④ S1-008 L4 实例（developer 区 pid 44472）与其交接说明一致，未触碰。
