# S1-006 运行记录 — run 1（2026-12-25，有效 RED 验证：冻结测试实际执行）

- Profile: qa ｜ 任务: t_53e47645（S1-006 有效 RED 验证，环境已就绪）
- 授权边界: 只运行冻结测试与只读取证；不做实现；不修部署脚本缺陷（D1–D5 已另卡派 Developer，本卡完成后开工）；不动 devops 工作区；不修改冻结测试代码。
- 输入: S1-004（t_2784fb79）run 8 证据 `devops/sprints/S1/runs/S1-004/run8.md`；S1-005 测试设计（test-plan.md / test-cases.md / freeze-s1-005-nine-node-metadata.json）。

## 0. 版本与基线核对

| 项 | 值 | 核对方式 |
|---|---|---|
| 基线（登记值） | `185efeda5fbf2e2630b4aac1e62ce420a00a772a`（main HEAD） | kanban 任务指定；`git merge-base --is-ancestor b8d8aba 185efeda` = 真 |
| 测试计划原记基线 | `b8d8aba41a2be27ca82d582d3ef15d32aa2a1837` | b8d8aba→185efeda 共 12 文件，全部为 SDP.md、agents/scrum-master/*、docs/adr/ADR-0003.md、product-backlog.yaml；**deliverable/ 与 script/ 零变更**（`git diff --name-only b8d8aba 185efeda` 实测），运行时等价，测试计划无需重写 |
| test_sha | `0e4e5810531e46862556c0e57d53bf5ec24a6d7c`（分支 `test/s1-005-nine-node-metadata`） | 本工作树 HEAD=`71b3895`（其上仅冻结清单 b479825 + 记录 9ad441d/71b3895 三个 docs/test 资产提交） |
| 冻结清单完整性 | **7/7 文件通过**（blob 级 sha256 与 freeze JSON 一致） | 工作树级 2 个文件（run.sh、ieee9_wscc.json）字节不符系 `core.autocrlf=true` 检出换行转换所致；`git show HEAD:<path> \| sha256sum` 逐项核对全部一致。原始核对见 `logs/L0-frozen-digests.txt`（含 blob 级复算） |
| 参考数据 | PYPOWER 5.1.21 参考表，SHA-256 `e81c9c78…a443`（与任务输入、run 8 三方一致） | 数值嵌入冻结测试文件（REFERENCE_KV/VM_PU），未使用被测输出充当预期 |

## 1. 环境（实测描述）

| 层 | 实测 |
|---|---|
| dev 实例 core | `http://localhost:28180` HTTP 运行时在位（PID 36616）；`/actuator/health` = `{"status":"UP"}`；由 devops run 8 从 main @ 185efeda 构建启动（宿主机进程 + 内核 `.venv-sim`：pandapower 3.5.6 / Python 3.13.7） |
| 账号矩阵 | tenant@sconnect.org（SIMULATION 权限，HTTP 200 组）；customer@sconnect.org（无 SIMULATION:WRITE，403 组）；匿名（401 组）。登录实测成功，与 run 8 T1/T3/T7 一致 |
| 本工作树 | Windows 11 + git-bash(MSYS)；Node v22.19.0；pnpm 12.15.0（packageManager pin 11.16.0）；Maven 3.9.14（**mvn shell 包装在本 MSYS 环境损坏**——classworlds ClassNotFound，与本次改动无关，plain 调用即失败；改用 `cmd /c mvn.cmd` 原生直调）；JDK 25.0.1；pytest 9.0.3（devops/.venv-sim，只读引用其解释器）；Chrome 在位；playwright-core 不在位 |
| webconsole 依赖 | **整树安装被 D2 阻断（live 复现）**：`pnpm install --frozen-lockfile` 因锁文件 19 包 integrity 与 registry 元数据不符失败（ERR_PNPM_TARBALL_INTEGRITY，exit=1，日志 `logs/L2-pnpm-install.log`）；node_modules 0 包装上 |

## 2. 执行结果总览（冻结 54 用例 ID）

| 层 | 命令（环境变量见日志） | 执行/通过/失败/跳过 | 判定 |
|---|---|---|---|
| L1 内核参考 `script/simulation/test_nine_node_reference.py` | `<venv> python -m pytest script/simulation/test_nine_node_reference.py -q` | 16 / 16 / 0 / 0 | **GREEN**（回归保护，符合计划预期：内核已返回 buses，非本轮失败点）；collect-only 16 id 与冻结清单逐一对应 |
| L2 数据层 `script/test/simulation-nine-node.test.mjs` | `node --experimental-vm-modules --test --test-reporter=tap …` | 15 / 3 / 12 / 0 | **12 RED**（断言点名前端丢弃 buses、无 run_id 解析/校验、坏输出被当成功） |
| L3 Java 契约 `SimulationServiceContractTest` | `mvn.cmd -Dmaven.gitcommitid.skip=true -f deliverable\core\src\pom.xml -pl application -Dtest=… test`（在线；见偏差记录） | 10 / 3 / 7 / 0 | **7 RED**（全部为「服务端不得把坏内核输出作为 converged=true 成功返回（…）」） |
| L4 真实 API `script/test/simulation-nine-node-api.test.mjs` | `node --test --test-reporter=tap …`，BASE=28180，S1_API_USER=tenant，S1_API_NOAUTH_USER=customer | 7 / 5 / 2 / 0 | **2 RED**（断言点名响应缺 `run_id`） |
| L5 E2E `script/test/ui/simulation-nine-node.e2e.mjs` | 未执行 | 0 / 0 / 0 / 6 | **6 用例环境受阻（缺陷 D2）**：webconsole 整树依赖无法安装 → vite dev server（3001）无法启动；playwright-core 亦不在位 |
| **合计** | | **48 执行 / 27 通过 / 21 失败 / 0 跳过；6 受阻** | 有效 RED 成立（21 条失败断言全部指向 PBI-001 r1 / PBI-004 r1 验收点，无环境故障冒充） |

冻结退出条件核对：`test_ids ⊆ executed` **部分满足**（48/54）；`test_ids ∩ skipped = ∅` 满足（0 跳过）；受阻 6 id 单列并挂 D2，不计通过。

## 3. 逐条 TC 判定（12 条）

| TC | 覆盖 | 实际观察（层→结果） | 判定 |
|---|---|---|---|
| TC-01 九节点全量 + Bus 5 一致（PBI-001/AC01、AC03） | 数据层 + E2E | API #1 GREEN：后端已返回 buses 9 节点、id 1–9 各一次、check_node=Bus 5 同次相等；L2 #1 **RED**：「成功结果必须包含 buses 数组」——前端状态丢弃 buses（undefined）；E2E 受阻 | **RED**（数据层有效）；E2E 部分受阻-D2 |
| TC-02 逐节点容差 ≤0.5% + 页面 2 位 half-up（AC02） | 内核 + API + E2E | L1 16/16 GREEN（内核逐节点参考对照）；API #3 GREEN：9 节点相对误差全 0.0000%（诊断行见 L4 日志）；页面舍入（SC26）属 E2E | 接口/内核值判定**通过**；页面舍入部分**受阻-D2** |
| TC-03 未收敛不展示旧结果（PBI-004/AC02） | 数据层 + E2E | L2 #4 **RED**：「未收敛响应也必须包含 run_id」；L2 #12 GREEN（未收敛即使附带 buses 也不算成功——既有行为） | **RED**（有效） |
| TC-04 缺项拒绝（AC04） | 数据层 + Java | L2 #7 **RED**：「应拒绝该响应（缺 Bus 1），但被当作成功结果接受了」；Java missingBusIsRejected **RED**（缺 Bus 5 同型） | **RED**（有效） |
| TC-05 编号重复/越界/类型拒绝（AC04） | 数据层 + Java | L2 #8 **RED**（id 4 重复且缺 5 被接受）；Java duplicateBusIdIsRejected **RED** | **RED**（有效） |
| TC-06 错位/单位按编号判失败（AC04） | 数据层 + Java | L2 #5 **RED**（乱序仍按 id——前端 buses 缺失致 length undefined，同一根因）；L2 #10 **RED**（check_node.voltage_kv 与 Bus 5 不同被接受）；Java checkNodeMismatchIsRejected **RED** | **RED**（有效） |
| TC-07 重复运行替换不追加 + run_id 唯一（PBI-004/AC03） | 数据层 + API | L2 #14/#15 GREEN（替换不追加、失败清除——既有状态行为）；API #4 **RED**：「第 1 次 run_id 必须为 UUID v4」（响应无 run_id；五次稳定性断言因此未达，属 RED 首因） | **RED**（PBI-004 部分，有效） |
| TC-08 未登录 401（AC05） | 真实 API | API #6 内置匿名请求 → **401** 通过；独立复核与 run 8 http_checks T1（401）一致；run 调用 0 次（run 8 T7' 内核启动计数 0，本次 L4 日志 401 响应无计算字段） | **通过**（既有行为保持） |
| TC-09 无 SIMULATION:WRITE 403（AC05） | 真实 API | API #7（customer 令牌）→ **403 且无 converged 字段**；与 run 8 T3（403）一致；core 日志 `Simulation run denied`（run 8 证据） | **通过**（既有行为保持） |
| TC-10 服务异常 vs 未收敛可区分（PBI-004/AC02） | 数据层 + Java + E2E | L2 #11 **RED**（f_hz=50 被当成功接受）；Java wrongCaseIdOrFrequencyIsRejected **RED**（case_id 错配被接受）；nonConvergedKernelResultIsNotSuccess GREEN（未收敛正确不算成功）；页面文案区分属 E2E | **RED**（服务端校验缺失，有效）；页面区分受阻-D2 |
| TC-11 run_id/元数据展示 + 日志关联（PBI-004/AC01） | 真实 API + E2E | API #2 **RED**：「成功响应必须包含 run_id」（expected true / actual false，28180 实测 200 响应无 run_id/tool 算法链/elapsed_ms 透出）；页面展示与日志同 run_id 关联属 E2E | **RED**（PBI-004/AC01 核心，有效）；页面部分受阻-D2 |
| TC-12 脱敏（PBI-004/AC04） | 真实 API + E2E | 页面与日志抽样依赖真实页面（E2E）——受阻；记录性观察：L4 实测 200 响应文本无 token/Authorization/密码字段；run 8 日志行仅含演示账号名/run/case/converged/voltage/elapsed_ms | **受阻-D2**（不计通过） |

**受阻 TC 与缺陷编号**：TC-01/TC-02/TC-10/TC-11 的 E2E 页面部分及 TC-12 → **D2**（webconsole 依赖锁文件 19 包 integrity 损坏，dist/镜像/dev server 均无法构建，run 8 已实证、本次 live 复现 `logs/L2-pnpm-install.log`）。D5（demo 栈无 Python）与本轮无关——计算层核对全部走 dev 实例 28180 宿主机内核。

## 4. 有效 RED 判定依据（SDP 5.3）

- **失败断言点名缺失行为**：21 条失败断言分别指向 ①前端状态不承载九节点结果（PBI-001 r1 AC01）；②响应与前端均无 run_id 解析/校验（PBI-004 r1 AC01/AC02）；③服务端缺坏输出校验——缺项/重复/越界/类型错/非正电压/字符串电压/check_node 错配/case_id 错配均被 `converged=true` 成功接受（PBI-001 r1 AC04）。原文见 `logs/L2-datalayer-tap.out`、`logs/L3-java-contract.out`（surefire XML 同目录）。
- **非环境故障**：三层失败均发生在请求/解析/校验逻辑内部，环境前置（28180 health UP、登录、内核 ready、pytest 依赖）全部满足；无 Connection refused / MODULE_NOT_FOUND / 5xx 冒充。
- **基线健康**：L1 16/16 GREEN + L4 Bus 5 旧语义 GREEN + 400/404/401/403 GREEN，证明基线既有行为未破坏（RED 不是把已有行为测红）。

## 5. 偏差记录（不改变测试语义，逐条留痕）

1. **L2 依赖最小化绕行 D2**：pnpm 整树安装失败后，以 `npm install --no-save --no-package-lock --registry=registry.npmjs.org typescript@6.0.3 vue@3.5.41` 在**仓库根**装仅 2 个包（版本取自 pnpm-lock 锁定值；数据层 harness 的全部 import 均由桩注入，实际依赖面仅此 2 包）。未改 package.json/锁文件/冻结文件，未用 `--update-checksums`；产物为 gitignored 临时 node_modules（`.gitignore:5` 覆盖），可随时删除。L2 结论适用范围：数据层逻辑判定不受影响。
2. **L3 去掉 `-o`（在线模式）**：本地 m2 仓库缺 `surefire-junit-platform:3.5.4` 提供者 jar，离线模式无法执行；在线补拉后运行。测试断言与命令其余部分与冻结 `run_command` 一致。
3. **mvn shell 包装损坏**：本 MSYS 环境 `mvn`（脚本版）启动即 ClassNotFound（plain 调用即复现，先于本次任何改动）；改用 `cmd /c mvn.cmd` 原生直调。
4. **L4 账号环境变量**：`S1_API_USER=tenant@sconnect.org`（授权组）、`S1_API_NOAUTH_USER=customer@sconnect.org`（403 组），凭据为仓库 SetupDataService 公开演示值（run 8 证据同源），未写入任何受控密钥。

## 6. 原始日志索引（本工作树 `sprints/S1/runs/S1-006/logs/`）

| 文件 | 内容 |
|---|---|
| `L0-frozen-digests.txt` | 冻结 7 文件工作树级 sha256（含 2 个 autocrlf 差异文件；blob 级复算在本记录 §0，7/7 一致） |
| `L1-collect.txt` | pytest collect-only：16 id 与冻结清单逐一对应 |
| `L1-pytest-reference.out` | 内核参考层 16/16 passed in 2.54s |
| `L2-pnpm-install.log` | D2 live 复现：ERR_PNPM_TARBALL_INTEGRITY，exit=1 |
| `L2-npm-targeted-install.log` | 最小依赖绕行安装记录（含首次 catalog: 与网络错误重试） |
| `L2-datalayer-tap.out` | 数据层 TAP 全文：15 执行，3 pass / 12 fail，失败断言原文 |
| `L3-java-contract.out` | Java 契约 mvn 全文：Tests run 10, Failures 7, Errors 0, Skipped 0；surefire 报告另存 `deliverable/core/src/application/target/surefire-reports/`（XML 含逐条失败消息） |
| `L4-api-tap.out` | 真实 API TAP 全文：7 执行，5 pass / 2 fail；含 9 节点 0.0000% 诊断行与 run_id 断言原文 |
| 上次尝试残留 | `L1-pytest-reference.out`/`L2-*` 为 run 9（被回收）旧探针产物，本轮全部重跑覆盖，结论以本轮为准 |

## 7. 结论与交接

- **decision = passed**：有效 RED 在 L2/L3/L4 三层成立（21 条失败断言，0 环境冒充），Developer 可据此在测试提交 `0e4e5810` 上复现同一失败后开始实现 PBI-001 r1 / PBI-004 r1。
- 受阻 6 用例（E2E）挂 D2，待 D2 修复后按原冻结清单补跑；补跑前 E2E 覆盖不得记为通过。
- 冻结测试代码零修改；无测试代码缺陷退回事项。
- 交接要点（15 字段卡所需）：`test_sha=0e4e5810531e46862556c0e57d53bf5ec24a6d7c`；`baseline_sha=185efeda5fbf2e2630b4aac1e62ce420a00a772a`（测试计划原记 b8d8aba，运行时等价）；reproduce 命令 = 冻结清单 `run_command` + §5 偏差 1–3；observed = §3/§4；测试分支推送 origin 仍未完成（S1-005 记录在案的凭据/网络限制，属上游 DevOps 事项，不在本卡边界）。
