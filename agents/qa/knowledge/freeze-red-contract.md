# 冻结清单、执行覆盖与 RED 判定

[角色知识入口](README.md)

## 适用场景

- 适用版本：`standards/schemas/freeze.schema.json` 与准备分支已合入的 `script/check/freeze.sh`。历史样例用 `--example`，正式检查绑定实际运行证据。
- 适用对象：QA 从受信任的测试提交（如 S1-03 的 `b9773b1`）建立冻结清单；Developer 在候选提交上用 `freeze.sh` 证明未触碰冻结资产、冻结用例全部执行且未跳过。
- 限制：`freeze.sh` 不运行测试、不判断 pass/fail，也不校验 `discovery_command` / `run_command` 是否真能列出 `test_ids`；ID 口径、发现结果与运行日志仍由 QA 核对。结论只在对应 `test_sha` 与文件摘要下成立。

## 可复用做法

**冻结清单字段口径**

| 字段 | 口径 | 本仓库样例 |
|---|---|---|
| `test_sha` | 冻结时的测试提交完整 40 位 SHA | setup 基线 `17d4ec93…`；S1-03 `b9773b1…` |
| `files` | 冻结资产路径 + `sha256:<64 hex>`，覆盖测试文件、内置数据、被测运行/发现脚本；路径相对仓库根 | setup 基线 4 个；S1-03 7 个（含 `script/test/run.sh` 与 `ieee9_wscc.json`） |
| `test_ids` | 冻结用例 ID，非空、唯一；须能由 QA 从真实发现输出逐项映射 | setup 基线 44 个；S1-03 52 个 |
| `discovery_command` | 只列 ID 不执行（node TAP、`pytest --collect-only -q`、`mvn ... test`） | 见样例清单 |
| `run_command` | 候选复验实际执行的命令 | 见样例清单 |
| `reference_version` | 参考值版本、算例/参考包摘要、单位、阈值、舍入与错误码口径 | 见样例清单 |

**QA 修订与重新交接（SDP 5.3）**

初版沿用六字段模板。修订时保留原版、理由和差异，用新 `test_sha` 重算冻结摘要，在清单顶层增加下列 `revision_of` 对象（合成示例）。`original_manifest` 指向同轮原版清单，按 `sprints/S2/freeze-s2-001-demo.json` 命名，轮次 S1 至 S4，三位编号，可附小写字母或数字组成的短横线分段，不带修订后缀。

```json
{
  "original_test_sha": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
  "original_manifest": "sprints/S2/freeze-s2-001-demo.json",
  "reason": "修正测试数据定位错误",
  "defect_evidence": "sprints/S2/runs/S2-002/run.md + logs/probe.out"
}
```

四项必填。原测试 SHA 必须是与新版不同的非全零 40 位小写十六进制值，理由与缺陷证据索引用非空文本。仅修订版可在单个 `files[]` 的 `path`、`digest` 旁附非空字符串 `note`。备注参与整份清单的运行摘要绑定，不豁免任何检查。格式拒绝时退回 QA 核对并重新交接。格式通过仍须独立核对原版来源、缺陷依据和修订范围，按下文用新版清单原始字节绑定运行记录并正式复验。

**用例 ID 约定（QA 定义，写进清单与测试计划）**

- node:test（数据层/API/E2E）：取顶层 TAP 行 `ok N - <标题>` / `not ok N - <标题>` 的标题原文；参数化子测试是缩进行，不单列，受文件摘要保护。顶层标题需全局唯一，重复时在测试提交里改名。
- JUnit/Surefire（Java 契约）：`<classname>#<method>`，如 `com.sconnect.server.service.simulation.SimulationServiceContractTest#missingBusIsRejected`。
- pytest：`--collect-only -q` 的 node id，含参数后缀，如 `script/simulation/test_nine_node_reference.py::test_each_bus_voltage_within_tolerance_of_reference[5]`。

**`--results` 形状与覆盖/跳过口径（答复 PR #8 第 1 问）**

`{"executed":[...],"skipped":[...]}` 形状与口径可用，2026-12-23 用真实清单实测通过（见下表）。约定：

- `executed`：本次真实运行过、被测试框架报告执行的冻结 ID；通过或失败都算 executed。`freeze.sh` 不判断 pass/fail，失败用例属 RED 或缺陷，由报告与缺陷记录处理。允许包含非冻结的 Developer 自有用例 ID（Developer 单元测试不冻结，可以额外执行）。
- `skipped`：测试框架报告跳过的 ID（Node `t.skip(reason)`、pytest skip、JUnit skipped）。后端不可达时 API 用例 `t.skip`、E2E 前置环境不可用时 `t.skip`、`run.sh sim` 缺解释器时打印 `skipped:` 并退出 0——这些是环境故障，不构成执行，不写 RED。
- 判定：`test_ids ⊆ executed` 且 `test_ids ∩ skipped = ∅`。缺失 → `FAIL 缺失执行: <id>`；跳过 → `FAIL 被跳过: <id>`；同一 ID 同时在两边按「被跳过」拒绝；只在 skipped → 同时报缺失与跳过。额外 ID 不报错，重复 ID 不检查。
- 样例模式未提供 `--results`：可退出 0 但打印 `未验证执行范围（未提供 --results；test_ids ⊆ executed 与 skipped ∩ test_ids = ∅ 均未校验）`，结果行带「未验证执行范围」，不得当作覆盖通过写进报告。
- 格式错误或正式证据缺失退出 2。工具校验正式日志的摘要及版本绑定；QA 仍须核对实际发现输出、日志和 results JSON 的 ID 对应关系。

**有效 RED 与环境故障（SDP 5.3）**

| 类别 | 判定 | 处置 | 样例/证据 |
|---|---|---|---|
| 有效 RED | 健康基线（`baseline_sha`）加新测试提交（`test_sha`）运行时，失败来自缺失目标行为的断言，断言文字点名缺失行为 | 写 `red` 交接卡（15 字段，`recheck.conclusion=accepted`，`test_sha ≠ baseline_sha`），Developer 据此实现 | S1-03 三层：数据层 12 项 9 fail / 3 pass（`成功结果必须包含 buses 数组`）；Java 契约 10 项 7 fail / 3 pass（`expected: <false> but was: <true>`）；E2E 38 个结果点 0 pass / 38 fail（`九节点结果表缺失：页面未出现 [data-testid="nine-node-table"]`）→ [valid-red.sample.json](../examples/red/valid-red.sample.json) |
| 环境故障 | 依赖缺失、后端不可达、端口/浏览器/Playwright 不可用；用例在 setup 阶段异常或明确 skip，未触达目标断言 | 不写 RED，不记 executed/passed；转 DevOps（廖晨皓）修环境后原样重跑 | API `t.skip(skipReason)`、E2E `t.skip(envFailure)`、`run.sh sim` 打印 `skipped:`；`results.s1-03.api-skipped.json` 被 freeze 判 10 项违规 → [env-failure-not-red.sample.md](../examples/red/env-failure-not-red.sample.md) |
| 基线已通过 | 健康基线上目标断言本来通过（功能已存在或断言写错） | 不需 RED；核对是否重复用例或断言被放宽 | — |
| 无效用例 | 期望写错、断言弱化、mock 掉被测对象，无法证明真实行为 | 退回 QA 改用例，不得当 RED 交付 | — |

- 健康基线证明：在 `baseline_sha` 上既有测试全绿，新测试失败原因与缺失行为一致；环境错误保留原始日志，原始日志不入公开库。
- 失败断言必须点名缺失行为（如 `成功结果必须包含 buses 数组`），不能只有 `AssertionError: undefined`。

**候选独立复验步骤**

1. 在候选提交工作区确认 `git rev-parse HEAD` 等于候选 `tested_sha`，且 `test_sha` 是 HEAD 的祖先。
2. 逐层运行 `run_command` 并保留真实原始日志，核对 TAP/JUnit/pytest 的冻结 ID。可信执行端根据同一次运行生成 results JSON 与 [运行记录](../../developer/knowledge/tdd-freeze-evidence.md)，绑定 `run_id`、受检 SHA、有效基线、测试 SHA、参考版本，以及清单、结果和原始日志的字节摘要。
3. 执行 `script/check/freeze.sh --manifest <freeze.json> --base <test_sha> --results <results.json> --run-record <run.json> --run-log <run.log>`。使用实际冻结测试提交作为基线；工具还会验证它是受检提交的祖先。正式检查缺任一输入退出 2。
4. 核对未触碰冻结路径以及实际冻结 ID 都已执行且未跳过。带 `--example` 的输出只作演练；跳过冻结用例按原因登记并补跑。
5. 对照 [independent-criteria.md](independent-criteria.md) 核对数值判据、稳定性、单位与映射。

## 来源

- 制度：[SDP.md](../../../SDP.md) 5.3（冻结与 RED）、5.4（回归）、5.6（缺陷）
- Schema：[freeze.schema.json](../../../standards/schemas/freeze.schema.json)、[red.schema.json](../../../standards/schemas/red.schema.json)
- 工具：PR #8 `prep/developer-zhangxiaotong @ 5f4c894` 的 [freeze.py](https://github.com/xxxxdxc/RuanCe_Zhaoxiaoq/blob/5f4c89481891c00374fe6ac90443302190a2b118/script/check/freeze.py) 与 [freeze.sh](https://github.com/xxxxdxc/RuanCe_Zhaoxiaoq/blob/5f4c89481891c00374fe6ac90443302190a2b118/script/check/freeze.sh)，口径说明 [tdd-freeze-evidence.md](https://github.com/xxxxdxc/RuanCe_Zhaoxiaoq/blob/5f4c89481891c00374fe6ac90443302190a2b118/agents/developer/knowledge/tdd-freeze-evidence.md)
- 自检：[check.ps1](../../../script/governance/check.ps1) 的 `Assert-D1Handoff` / `Assert-D1FrozenIds` 与 [check.tests.ps1](../../../tests/governance/check.tests.ps1)
- S1-03 证据：测试提交 `b9773b1`（[commit](https://github.com/xxxxdxc/RuanCe_Zhaoxiaoq/commit/b9773b1ffcb60d9478e2bfc4129bb6963b265260)）；原始日志在受控环境，不入公开库
- 样例：[examples/freeze/](../examples/freeze/)、[examples/red/](../examples/red/)

## 历史验证

2026-12-23 在 prep 准备工作区（`prep/qa-xieheyong @ 17d4ec9`）与 S1-03 测试工作区（`b9773b1`）用 PR #8 的 `freeze.py` 实测；本机无 `python3`，以 `python script/check/freeze.py` 调用，与 `freeze.sh` 等价：

| 场景 | 清单 / 结果 | 退出码 | 关键输出 |
|---|---|---|---|
| 正例：setup 基线清单 + 全量 executed | `setup-baseline.freeze.json` + `results.setup-baseline.executed.json` | 0 | `OK   44 个冻结用例 ID 均已执行且未被跳过`；`结果: 通过（未校验 diff 路径）（退出码 0）` |
| 正例：同上加 `--base 17d4ec9`（当时 HEAD 即 17d4ec9） | 同上 | 0 | `diff 变更 0 个文件`；`OK   未触碰冻结路径`；`结果: 通过（退出码 0）` |
| 反例：跳过 1 项 | `results.setup-baseline.skipped.json` | 1 | `FAIL 被跳过: script/simulation/test_simulate.py::test_bus5_voltage_60hz` |
| 反例：缺 1 项 | `results.setup-baseline.missing.json` | 1 | `FAIL 缺失执行: shared API runtime forwards the per-call timeout without duplicating the API prefix` |
| 反例：文件被改 | 临时副本改动 `simulation-ui.test.mjs` | 1 | `FAIL script/test/simulation-ui.test.mjs 摘要不一致: … 实际 sha256:7dd81934…` |
| 缺省：未提供 `--results` | `setup-baseline.freeze.json` | 0 | `未验证执行范围（未提供 --results；…）`；`结果: 通过（未校验 diff 路径；未验证执行范围）（退出码 0）` |
| 正例：S1-03 清单 + `--base b9773b1` + 全量 executed | `s1-03-nine-node.freeze.json` + `results.s1-03.executed.json` | 0 | 7 个文件摘要 `OK`；`OK   未触碰冻结路径`；`OK   52 个冻结用例 ID 均已执行且未被跳过` |
| 反例：S1-03 API 层未跑（环境跳过） | `results.s1-03.api-skipped.json` | 1 | 10 项违规（5 `缺失执行` + 5 `被跳过`） |
| 反例：`--base` 取旧基线 `d769175` | `s1-03-nine-node.freeze.json` | 1 | 6 项 `冻结路径被 diff 触碰`（测试提交自身新增的冻结文件） |

提交 `ce23fbc` 后在本工作区复跑 setup 基线清单（`--base 17d4ec9`）：`diff 变更 20 个文件`（均为本次 QA 准备文档，不触碰冻结路径），仍输出 `OK   未触碰冻结路径`、`OK   44 个冻结用例 ID 均已执行且未被跳过`，退出码 0。

治理离线自检 `pwsh -NoProfile -File script/governance/check.ps1 -SelfTest` 另外用合成数据覆盖 `Assert-D1Handoff`（RED 缺字段、方向错、`return_to` 非空即非 accepted）与 `Assert-D1FrozenIds`（冻结 ID 遗漏即拒绝）；该自检只证明制度校验逻辑，不替代真实测试证据。
