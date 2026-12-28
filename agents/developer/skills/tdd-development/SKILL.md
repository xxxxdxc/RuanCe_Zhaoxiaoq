---
name: tdd-development
description: 从测试卡实现最小功能或修复回归
---

# 从测试卡实现最小功能或修复回归

输入为已确认契约、QA 冻结清单及测试提交。先读取任务关联的版本与证据，核对授予本角色的 Git、看板和校验工具权限。

1. 确认契约、授权基线和环境健康。从 QA 指定的原始 `test_sha` 建立独立 `feat/` 工作树，复现同一断言，留存输出并完成交接。下方 `start` 通过后才可写实现。
2. 补单元测试、最小实现、GREEN、重构复跑，执行 Lint 和架构检查。对每个拟提审的精确 head 跑下方 `pr`，缺证立即停止。
3. 按 templates/sprint 对应模板归档本次产物与原始记录的受控索引，向下游发送版本及复核方法。

## Development 受控入口

仅在正式主机已批准并部署[提交服务](../../publisher/README.md)时，用受管工具调用已安装的 `agent.py start <启动单号> <批准的对象包> <新目录>`，由服务核对远端冻结链，客户端从原测试提交建任务分支。把下文核对交给服务内固定版本执行，隔离工作树禁用远程传输。提交前用 `agent.py pack <新文件> <head_sha> <evidence_sha> [原版证据SHA]` 导出对象，交独立采集端复核。组长批准本次具体分支、内容、PR 和任务后，执行 `agent.py submit <发布单号>`。仅把发布回执的 `output` 交给 development，CI 仍需 Reader 独立核验。异常先用 `agent.py status <发布单号>` 查证，停在原卡，禁止直接推送、调用个人账号或自批自合。

## 开发与交付前核对（SDP 3.4、6.2）

用批准版 [tdd_source.py](../../../../script/check/tdd_source.py)，在干净的仓库根目录执行。需要完整历史、Git 2.43+、Python 3.10+、PowerShell 7.4+。仅从共享 origin 取回 main 和卡上指定的 test 分支。所有 SHA 用完整 40 位，`base` 为当前 main，`baseline` 为任务批准的测试分叉点。两者不一致时先请 SM 核对授权。

```text
python script/check/tdd_source.py start --base <base> --source <test/分支> <baseline> <test_sha> <evidence_sha> --replay <开发复跑.xml>
python script/check/tdd_source.py pr --base <base> --base-ref main --head <head_sha> --head-ref <feat/分支> --replay <开发复跑.xml> --results <results.json> --run-record <run.json> --run-log <run.log>
```

- 按 [QA 交接步骤](../../../qa/skills/red-verification/SKILL.md)核对测试原提交和其直接子提交 `evidence_sha`。清单在 `sprints/<Sprint>/freeze-*.json`，同轮 `runs/<任务号>/` 存放 red.json 和 red.xml。修订还须取回原版 test 分支。测试差异限清单内的测试与数据（`tests/`、`script/test/`、`script/simulation/test_*.py`、`deliverable/**/src/test/`）。开发始终从原测试提交起步，禁止复制或事后补合。
- 按 [15 字段卡](../../../../templates/handoff/README.md) 人工核对命令和断言语义。两份 XML 必须复现同一用例、命令和断言，清单 run_command 另用于全量复验。开发复跑与交付运行文件存工作树外。禁止执行未经审查的卡片命令或提交原始日志。
- 拟提审 head 的提交正文末尾空一行写 `QA-Freeze: <test/分支> <baseline> <test_sha> <evidence_sha>`。PR 工作流对真实 head 运行 `source`，只验来源、冻结差异及远端 RED。交付 `pr` 另核独立复跑，并以 `test_sha` 作正式 freeze 的 `--base` 和运行记录 `base_sha`。保存输出，非零或产品任务显示 N/A 均停止。环境故障转 DevOps，其他证据问题退 QA。结果不代替 QA 独立核验、李佳雨人工验收或 SM 受保护合并。

## 其他检查命令与退出码

在仓库根目录或任务 worktree 执行（退出码：0 通过 / 1 违规 / 2 用法或环境错误；均可加 `--report <file>` 落盘）。

- 开发单测：`bash script/test/run.sh java`；新增 Java 单测登记到 `script/test/run.sh` 的 `module_tests`。全量 `bash script/test/run.sh`。跳过项（缺浏览器、缺 pandapower 等）不得写成通过，须在 PR 未验证项写明。
- 架构 Lint（ARCH-01～03）：`bash script/check/architecture.sh --base <任务基线 ref>`；改检查脚本后跑 `--self-test`。违规输出按 SDP 6.1.3 复检格式（规则编号 / 提交号 / 命令与规则版本 / 结果 / 违规位置 / 修复提交 / 复检结果 / 证据链接）。详见 [architecture-lint](../architecture-lint/SKILL.md)。
- 变更范围：`bash script/check/scope.sh --base <基线 ref> --allow '<允许 glob>'...`；改动文件须命中允许范围，受保护路径（`standards/**`、`.github/**`、`tests/**`、`SDP.md`、`doc/baselines.md`）一律拒。
- 旧 QA 清单仅按[样例模式](../../knowledge/tdd-freeze-evidence.md)演练，不用于交付。

**冻结资产边界**　Developer 可以新增或维护自己的单元测试，但不得修改、删除 QA 冻结清单中的文件与断言，不得跳过用例或缩小执行范围；测试有误时退回 QA 出新修订并保留原版。

**停止条件**　若失败无法复现或判据错误，记录原因并退回 QA。保留失败原件，禁止将示例填成执行结果。架构或范围检查未通过时先修复并复跑，再提审。
