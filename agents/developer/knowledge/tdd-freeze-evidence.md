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
4. **冻结资产保护**：`bash script/check/freeze.sh --manifest <freeze.json> --base <基线 ref> --results <results.json> --run-record <run.json> --run-log <run.log> --report <file>`。
   - 路径使用 Git 仓库相对路径，以 `/` 分隔，拒绝绝对路径、反斜线和 `.` / `..` 别名。正式检查解析完整 HEAD 和有效比较基线，要求 `test_sha` 存在且为 HEAD 祖先，冻结 Git blob 与清单摘要相符，冻结路径在两个比较中均未改动。
   - 工作区摘要按原始字节校验。只有 Git 为该提交路径实际配置的文本检出 CRLF 转换可通过，二进制严格按字节校验。
   - 保留 QA #9 的 `{"executed":[...],"skipped":[...]}` 形状。可信执行端在同一次运行中写结果、原始日志和运行记录。运行记录填写 `run_id`、`tested_sha`（受检 HEAD）、`base_sha`（解析后的 merge-base）、`test_sha`、`reference_version`，以及 `manifest_digest`、`results_digest`、`log_digest`（对应文件原始字节的 `sha256:<64 位十六进制>`）。
   - 检查器核对运行记录关联和工件摘要。QA 或 CI 负责提供可信的执行记录与日志。跳过或缺失冻结用例退 1。缺任一正式参数、无效提交或证据身份不符退 2。
   - 旧样例使用 `bash script/check/freeze.sh --example --manifest <freeze.json> --base <ref> --results <results.json>`。允许省略基线或 results，输出标注样例及未验证项。样例退出 0 仅表示所选检查通过。Git 文本检出转换的正式检查需要 Git 2.43 或更新版本。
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
| 正式 freeze 缺版本、基线或运行证据 | 退出 2，标出缺失项 |
| `--example` 无 `--results` | 样例退出 0，标注未验证执行范围 |

## 来源

- 制度：[SDP.md](../../../SDP.md) 5.3（双层测试与变更权限）、6.1.2/6.1.3（门禁与复检格式）
- 冻结清单：[standards/schemas/freeze.schema.json](../../../standards/schemas/freeze.schema.json)、[templates/handoff/freeze.template.json](../../../templates/handoff/freeze.template.json)
- 检查入口：[script/check/scope.sh](../../../script/check/scope.sh)、[script/check/freeze.sh](../../../script/check/freeze.sh)
- 相关：[architecture-lint.md](architecture-lint.md)、[tdd-development SKILL](../skills/tdd-development/SKILL.md)

## 验证

在待评审提交运行三组 `--self-test` 和 `python3 script/check/d1_regression_test.py`。使用准确的目标基线复跑真实架构与变更范围检查，在 PR 记录完整 HEAD、有效基线和报告。合成样例结果应另列。
