---
name: tdd-development
description: 从测试卡实现最小功能或修复回归
---

# 从测试卡实现最小功能或修复回归

输入为已确认契约、QA 冻结清单及测试提交。先读取任务关联的版本与证据，核对授予本角色的 Git、看板和校验工具权限。

1. 确认基线祖先关系、test_sha 可取和环境健康。复现同一断言，保留输出。
2. 从测试提交建立实现分支，补单元测试、最小实现、GREEN、重构复跑，执行 Lint 和架构检查后提审。
3. 按 templates/sprint 对应模板归档本次产物与原始记录的受控索引，向下游发送版本及复核方法。

## 检查命令与退出码

在仓库根目录或任务 worktree 执行（退出码：0 通过 / 1 违规 / 2 用法或环境错误；均可加 `--report <file>` 落盘）。

- 开发单测：`bash script/test/run.sh java`；新增 Java 单测登记到 `script/test/run.sh` 的 `module_tests`。全量 `bash script/test/run.sh`。跳过项（缺浏览器、缺 pandapower 等）不得写成通过，须在 PR 未验证项写明。
- 架构 Lint（ARCH-01～03）：`bash script/check/architecture.sh --base <任务基线 ref>`；改检查脚本后跑 `--self-test`。违规输出按 SDP 6.1.3 复检格式（规则编号 / 提交号 / 命令与规则版本 / 结果 / 违规位置 / 修复提交 / 复检结果 / 证据链接）。详见 [architecture-lint](../architecture-lint/SKILL.md)。
- 变更范围：`bash script/check/scope.sh --base <基线 ref> --allow '<允许 glob>'...`；改动文件须命中允许范围，受保护路径（`standards/**`、`.github/**`、`tests/**`、`SDP.md`、`doc/baselines.md`）一律拒。
- 冻结保护：`bash script/check/freeze.sh --manifest <freeze.json> --base <基线 ref> --results <results.json> --run-record <run.json> --run-log <run.log>`。正式检查绑定受检提交、冻结 Git blob、有效基线和 QA 运行。旧 QA 清单按 [样例模式](../../knowledge/tdd-freeze-evidence.md) 演练。

**冻结资产边界**　Developer 可以新增或维护自己的单元测试，但不得修改、删除 QA 冻结清单中的文件与断言，不得跳过用例或缩小执行范围；测试有误时退回 QA 出新修订并保留原版。

**停止条件**　若失败无法复现或判据错误，记录原因并退回 QA。保留失败原件，禁止将示例填成执行结果。架构或范围检查未通过时先修复并复跑，再提审。
