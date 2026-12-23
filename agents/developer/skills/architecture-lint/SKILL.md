---
name: architecture-lint
description: 编码后运行 ARCH-01～03 架构 Lint，按 SDP 6.1.3 输出复检结果并处理违规
---

# 架构规则检查（ARCH-01～03）

在补单测、最小实现、重构复跑之后，提交评审之前运行；证据按 SDP 6.1.3 复检结果格式记入 PR。[架构约束](../../../../standards/architecture.yaml) 由 Architect 维护，Developer 只运行检查，不改规则口径或白名单。

## 何时运行

- 编码或重构后、提交评审前：`bash script/check/architecture.sh --base setup/d1-foundation`（`--base` 换成任务基线 ref）。
- 只检查 ARCH-01/02（不判新增环）：`bash script/check/architecture.sh`；此时 ARCH-03 报「需要 --base」并返回 2，不可当作通过。
- 修改检查脚本或 fixtures 后：`bash script/check/architecture.sh --self-test`。
- 落盘报告：追加 `--report <file>`；报告文本与 stdout 相同，输出末行 `报告: <路径>`；`证据链接` 固定填 `—`（SDP 6.1.3 该字段只接受 CI run / PR 评论 / 飞书链接，本机路径不作证据）。

## 规则口径与违规位置

| 规则 | 检查内容 | 违规位置格式 |
|---|---|---|
| ARCH-01 | `com.sconnect.server.service.simulation` 包不得 `import com.sconnect.server.controller.*`。最小口径：存量其他 `service.* → controller.*` 不在范围 | `<文件>:<行号>；依赖边 service.simulation → controller` |
| ARCH-02 | 只允许 `service/simulation/SimulationService.java`（脚本常量白名单，注释引用 SDP 6.1.3 示例 ADR-0003）出现 `ProcessBuilder`、`Runtime.getRuntime().exec`、`script/simulation`、`simulate_worker.py`；只扫 `deliverable/core/src/**/src/main/java`，不扫 `src/test` | `<文件>:<行号>；命中符号 <ProcessBuilder 等>` |
| ARCH-03 | 以 `git merge-base <--base> HEAD` 为基线，仅判本次新增 import 边闭合的包级环；存量包级环不报 | `环路径 A → B → A；首条边 <文件>:<行号>` |

规则编号与版本从 `standards/architecture.yaml` 读取（输出 `（ARCH 规则 v1）`），不改该文件；口径确需调整时提交给 Architect。

## 输出与退出码

每条规则输出一段 SDP 6.1.3 复检文本：规则编号 / 提交号 / 检查命令与规则版本 / 结果 / 违规位置 / 修复提交 / 复检结果 / 证据链接。无违规填 `—`，`修复提交` 填 `—`，`证据链接` 固定填 `—`（CI run / PR 评论 / 飞书链接由评审记录引用）。用法错误（如 ARCH-03 缺 `--base`）时该规则输出 `结果: 未复检` 与 `说明`。

- 退出码 `0` 通过、`1` 违规、`2` 用法或环境错误（缺 `--base`、merge-base 失败、规则元数据缺失、扫描根不存在）。
- 退出码非 0 时阻塞提交评审：修复后按同一命令复跑，把复跑输出、修复提交与报告路径写进 PR。

## 违规修复

- ARCH-01：去掉反向 import，把仿真需要的控制器能力下沉为服务接口或 `common` 契约，保持控制器调用服务的方向。
- ARCH-02：删除对内核进程或脚本路径的直接引用，改为经 `SimulationService`（约定适配接口）启动；不得把违规文件加入白名单，不得把违规写法挪进 `src/test` 规避检查。
- ARCH-03：停止在互相依赖的包之间新增边；把共享契约提取到 `common` 或 `service.simulation.api` 等单向依赖的包，再用带 `--base` 的命令复跑。

## 自检与边界

`bash script/check/architecture.sh --self-test` 用 `script/check/fixtures/architecture/` 的隔离样例断言三条规则各有合规（退 0）与违规（退 1 且含定位）样例，并验证缺 `--base` 退 2；不依赖 git 与网络。

未覆盖（不得写成已覆盖）：前端 `webconsole`（前端循环另由 `pnpm check:circular` 检查）、非 Java 配置、模块级跨模块依赖（如 `connectivity` 直连主库）、字节码与运行期依赖；ARCH-02 为按行文本扫描（注释或字符串中的同名文本也会命中）；ARCH-03 不建基线快照，也不重报存量环。

**停止条件**　发现违规或无法计算 merge-base 时，不以「准备后续修复」推进评审；记录违规位置与命令输出，修复并复跑通过后再提审。
