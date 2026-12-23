# TDD 证据链、变更范围与冻结资产保护

[角色知识入口](README.md)

## 适用场景

- 适用版本：`setup/d1-foundation` 基线 `17d4ec9` 之后的准备分支；检查入口 `script/check/scope.sh`、`script/check/freeze.sh`；冻结清单格式见 `standards/schemas/freeze.schema.json`。
- 前提：`scope.sh` 需要 `--base <ref>` 与至少一个 `--allow <glob>`；`freeze.sh` 需要符合 `freeze.schema.json` 的清单 JSON；`--results` 为 `{"executed":[...], "skipped":[...]}`。
- 限制：`freeze.sh` 不执行 QA 的 `discovery_command` / `run_command`（执行结果由外部运行后经 `--results` 传入）；不做测试框架级「跳过检测」；`scope.sh` 只按 `git diff --name-only` 的文件路径判断，不看文件内容；受保护路径为内置常量，调整归共享策略维护角色。
- 待确认项：冻结清单字段口径与正式样例待与 QA（谢和泳）确认；目前用合成 fixtures 自检。

## 可复用做法

1. **TDD 证据链**：`test_sha`（S1-03 `b9773b1`）在基线 `d769175` 上 RED → 实现提交（S1-04 `bf1577a`）GREEN → 重构复跑仍 GREEN；每步的断言原文、命令与对应当前提交的输出记入 PR 与实现说明（`templates/sprint/implementation.md`）。
2. **单测边界**：Developer 可以新增或维护自己的单元测试；新增 Java 单测登记到 `script/test/run.sh` 的 `module_tests`。不得修改、删除、跳过或削弱 QA 冻结清单中的文件与断言。
3. **变更范围检查**：`bash script/check/scope.sh --base <基线 ref> --allow '<允许 glob>' [--allow '<glob>'...] [--report <file>]`。改动文件取 `git merge-base <base> HEAD`..HEAD 的 `git diff --name-only`；每个文件须命中某个 `--allow`，`standards/**`、`.github/**`、`tests/**`、`SDP.md`、`doc/baselines.md` 命中即拒（即使同时命中 allow）。退出码 0 通过 / 1 违规（逐行 `越界:` / `受保护路径:`）/ 2 用法或环境错误。
4. **冻结资产保护**：`bash script/check/freeze.sh --manifest <freeze.json> [--base <基线 ref>] [--results <results.json>] [--report <file>]`：
   - 校验 `files[].path` 存在且 sha256 等于清单 `digest`（不一致/缺文件退 1 并列出路径）；工作区文件仅换行被 Git 转为 CRLF 时，按 CRLF/LF 归一化后一致也判通过并标注「换行归一化后一致」（避免 `core.autocrlf=true` 的 Windows 检出假失败；内容改动仍失败）；
   - 给出 `--base` 时，diff 不得触碰任一冻结路径（即使摘要一致也拒）；
   - 给出 `--results` 时要求 `test_ids ⊆ executed` 且 `skipped ∩ test_ids = ∅`（列出 `缺失执行:` / `被跳过:`）；
   - **不提供 `--results` 时打印「未验证执行范围」**（执行覆盖与跳过均未校验，不得写成通过）；
   - 退出码 0 通过 / 1 违规 / 2 用法或环境错误（清单或 results 缺字段、非法 JSON、无效 `--base`、git 不可用）。
5. **自检**：`bash script/check/scope.sh --self-test` 与 `bash script/check/freeze.sh --self-test`（合成 fixtures，在系统临时目录建 git 仓库，不依赖当前仓库与网络）。

fixtures（`script/check/fixtures/scope/`、`script/check/fixtures/freeze/`，隔离样例，不是演练证据）：

| 样例 | 预期 |
|---|---|
| scope `allow-pass` | 退出 0（全部命中 allow） |
| scope `out-of-scope` | 退出 1（越界） |
| scope `protected-path` | 退出 1（受保护路径） |
| scope `missing-base` / `missing-allow` / `invalid-base` | 退出 2 |
| freeze 合法新增（`--base`，摘要一致） | 退出 0 |
| freeze 篡改摘要 / 缺冻结文件 | 退出 1 |
| freeze diff 触碰冻结路径（摘要仍一致） | 退出 1 |
| freeze `--results` 跳过或缺失冻结用例 | 退出 1 |
| freeze 无 `--results` | 退出 0 且输出 `未验证执行范围` |

## 来源

- 制度：[SDP.md](../../../SDP.md) 5.3（双层测试与变更权限）、6.1.2/6.1.3（门禁与复检格式）
- 冻结清单：[standards/schemas/freeze.schema.json](../../../standards/schemas/freeze.schema.json)、[templates/handoff/freeze.template.json](../../../templates/handoff/freeze.template.json)
- 检查入口：[script/check/scope.sh](../../../script/check/scope.sh)、[script/check/freeze.sh](../../../script/check/freeze.sh)
- 相关：[architecture-lint.md](architecture-lint.md)、[tdd-development SKILL](../skills/tdd-development/SKILL.md)

## 验证

2026-12-23 在 `prep/developer-zhangxiaotong`（基于 `setup/d1-foundation @ 17d4ec9`）实跑：

- `bash script/check/scope.sh --self-test` → 退出 0：`scope self-test: OK（6 个场景全部通过）`。
- `bash script/check/freeze.sh --self-test` → 退出 0：`freeze self-test: 18/18 通过`。
- `bash script/check/scope.sh --base setup/d1-foundation --allow 'script/check/**' --allow 'agents/developer/**' --allow 'templates/sprint/implementation.md'` → 退出 0：全部改动在允许范围。
- 适用范围：仅上述命令、口径与 fixtures；未提供 `--results` 时的执行范围校验明确标注未验证。
