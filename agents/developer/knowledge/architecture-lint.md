# 架构 Lint（ARCH-01～03）与正反例自检

[角色知识入口](README.md)

## 适用场景

- 适用版本：`standards/architecture.yaml` 的 `version: 1`（输出 `ARCH 规则 v1`）；实现为 `script/check/architecture.sh` + `script/check/architecture.py`。
- 前提：`python3` 可用；ARCH-03 需要 git 与 `--base <ref>`（内部取 `git merge-base <ref> HEAD`）。`--self-test` 只用 fixtures，使用本地 Git，无需网络。
- 扫描范围：`deliverable/core/src/**/src/main/java` 主代码（本次 61 个主代码根、5432 个 Java 文件、801 个包），排除 `src/test` 与 `target`。
- 限制与未覆盖：前端 `webconsole`（前端循环另由 `pnpm check:circular` 检查）、非 Java 配置、模块级跨模块依赖（如 `connectivity` 直连主库）、字节码/运行期依赖均未覆盖；ARCH-01 只限 `service.simulation → controller`，存量其他 `service.* → controller.*` 不检查；ARCH-02 为按行文本扫描，注释或字符串中的同名文本也会命中；ARCH-03 比较两份 Git 树的包级依赖边，仅报新增边闭合的环。规则元数据按 JSON 解析 `standards/architecture.yaml`（当前为 JSON 子集），若 Architect 改为含注释的 YAML 将退 2，需同步调整解析。
- 待确认项：规则口径与白名单归 Architect（`standards/architecture.yaml`；白名单依据取 SDP 6.1.3 示例的 ADR-0003，仓库 `docs/adr/` 尚无该条目，待 Architect 补）；Developer 只运行检查，不自扩口径、不改白名单。

## 可复用做法

1. 编码或重构后运行 `bash script/check/architecture.sh --base setup/d1-foundation`（换成任务基线 ref）；源代码、规则及检查脚本工作区须干净。报告绑定完整 HEAD 和有效基线，使用对应 Git blob。需要落盘时加 `--report <file>`，报告文本与 stdout 一致。
2. 退出码 0 通过、1 违规、2 用法或环境错误。每条规则按 SDP 6.1.3 输出复检文本：规则编号 / 提交号 / 检查命令与规则版本 / 结果 / 违规位置 / 修复提交（`—`）/ 复检结果 / 证据链接。`结果` 为 `通过 | 违规`、`复检结果` 为 `通过 | 仍违规 | 未复检`；`证据链接` 固定填 `—`（SDP 6.1.3 该字段只接受 CI run / PR 评论 / 飞书链接，本机路径不作证据）；`--report <file>` 写出的路径单列在输出末行 `报告: <路径>`。缺 `--base` 时 ARCH-03 输出「需要 --base <ref>」并退 2，不可当作通过。
3. 违规位置格式：
   - ARCH-01：`<文件>:<行号>；依赖边 service.simulation → controller`（仿真包 import 了 controller 包）；
   - ARCH-02：`<文件>:<行号>；命中符号 <ProcessBuilder 或 Runtime.getRuntime().exec 或 script/simulation 或 simulate_worker.py>`（白名单外的主代码）；
   - ARCH-03：`环路径 A → B → A；首条边 <文件>:<行号>`（新 import 边闭合的包级环）。
4. 修复方向：ARCH-01 把依赖下沉为服务接口或 `common` 契约；ARCH-02 改经 `SimulationService` 适配层；ARCH-03 提取共享契约到 `common` 或单向 `api` 包。不得改 fixtures、白名单或 `standards/architecture.yaml` 来「变绿」。
5. 修改检查脚本后运行 `bash script/check/architecture.sh --self-test`：断言 fixtures 中每条规则合规样例退 0、违规样例退 1 且含预期定位，并验证缺 `--base` 退 2。

fixtures（`script/check/fixtures/architecture/`，隔离样例，不是演练证据）：

| 样例 | 预期 | 定位要点 |
|---|---|---|
| `arch01/pass` | 退出 0 | 控制器单向调用 `SimulationService` |
| `arch01/fail` | 退出 1 | `LoadScenarioService.java:18；依赖边 service.simulation → controller` |
| `arch02/pass` | 退出 0 | `SimulationService.java` 白名单命中；`src/test` 中的 `ProcessBuilder` 不扫 |
| `arch02/fail` | 退出 1 | `SimulationController.java:10` 命中 `ProcessBuilder`/`script/simulation`/`simulate_worker.py`；`ScenarioRunner.java:11` 命中 `Runtime.getRuntime().exec`；`availableProcessors()` 不误报 |
| `arch03/pass` | 退出 0 | 新增 `simulation → scenario` 单向边；存量 `legacy.a ↔ legacy.b` 环不报 |
| `arch03/fail` | 退出 1 | `环路径 service.scenario → service.simulation → service.scenario；首条边 .../ScenarioService.java:5` |
| 缺 `--base` | 退出 2 | ARCH-03 输出「需要 --base <ref>」 |

## 来源

- 规则与版本：[standards/architecture.yaml](../../../standards/architecture.yaml)；复检格式：[SDP.md](../../../SDP.md) 6.1.3。
- 检查入口：[script/check/architecture.sh](../../../script/check/architecture.sh)、[script/check/architecture.py](../../../script/check/architecture.py)。
- 正反例：[script/check/fixtures/architecture/](../../../script/check/fixtures/architecture/)。
- 内核适配白名单依据：SDP 6.1.3 示例的 ADR-0003；[ADR 索引](../../../docs/adr/README.md)（仓库暂未收录该 ADR，待 Architect 补）。
- 技能说明：[architecture-lint](../skills/architecture-lint/SKILL.md)。
- 来源版本：`setup/d1-foundation` 基线 `17d4ec9`。

## 验证

2026-12-23 在 `prep/developer-zhangxiaotong` 基线 `17d4ec9` 的工作区实跑（新增脚本尚未单独接入 CI，接入建议交 DevOps）：

- `bash script/check/architecture.sh --self-test` → 退出 0：`架构 Lint 自检：8/8 通过`（三条规则各 1 合规退 0 + 1 违规退 1，另有缺 `--base` 退 2 与非 ASCII 新增路径 quotePath 用例）。
- `bash script/check/architecture.sh --base setup/d1-foundation` → 退出 0：ARCH-01、ARCH-02、ARCH-03 三段复检文本 `结果: 通过`，0 违规。
- `bash script/check/architecture.sh` → 退出 2：ARCH-01/02 通过，ARCH-03 输出 `说明: 需要 --base <ref>`，`结果: 未复检`。
- 适用范围：仅上述扫描范围与三条最小口径；未覆盖项见「适用场景」，不得写成已覆盖。
