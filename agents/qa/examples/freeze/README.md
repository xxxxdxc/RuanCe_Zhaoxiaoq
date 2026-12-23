# 冻结清单样例与实测记录

> 本目录是样例与工具实测记录，不是正式 Sprint 证据；正式冻结以候选版本对应的测试提交、运行日志与 QA 报告为准。

## 文件说明

| 文件 | 用途 |
|---|---|
| `setup-baseline.freeze.json` | 在 `setup/d1-foundation @ 17d4ec9` 上可直接实测：4 个冻结文件（`simulation-ui.test.mjs`、`test_simulate.py`、`script/test/run.sh`、`ieee9_wscc.json`），44 个用例 ID（29 个 node:test 顶层标题 + 15 个 pytest node id） |
| `s1-03-nine-node.freeze.json` | S1-03 九节点正式口径样例：`test_sha` = `b9773b1`，7 个冻结文件（Java 契约、内核参考 pytest、数据层/API/E2E 测试、`script/test/run.sh`、`ieee9_wscc.json`），52 个 ID（数据 12 + API 5 + E2E 顶层 9 + Java 10 + pytest 16） |
| `results.setup-baseline.executed.json` | 44 项全部 executed、skipped 为空（正例；对应 2026-12-23 实跑 `simulation-ui.test.mjs` 29 passed 与 `test_simulate.py` 15 passed，文件与 setup 分支一致） |
| `results.setup-baseline.skipped.json` | 反例：跳过 `test_bus5_voltage_60hz` |
| `results.setup-baseline.missing.json` | 反例：缺首个 node:test 顶层用例 |
| `results.s1-03.executed.json` | 52 项全部 executed（用于演示候选全量执行的通过路径，不是执行记录本身） |
| `results.s1-03.api-skipped.json` | 反例：API 层 5 项因后端不可达以 `t.skip` 报告，演示环境故障被拒 |

用例 ID 约定与 `--results` 口径见 [freeze-red-contract.md](../../knowledge/freeze-red-contract.md)。

## 运行方式

冻结保护工具来自 PR #8（`prep/developer-zhangxiaotong @ 5f4c894` 的 `script/check/freeze.sh` + `script/check/freeze.py`）。合并前可用该提交的 `freeze.py`；脚本按**当前工作目录**解析清单里的文件路径并调用 `git`，所以要在包含被冻结文件的工作区根目录运行。本机没有 `python3`，以 `python` 调用，与 `freeze.sh` 等价。

setup 基线清单（在 `prep/qa-xieheyong` / `setup/d1-foundation @ 17d4ec9` 工作区）：

```bash
python script/check/freeze.py \
  --manifest agents/qa/examples/freeze/setup-baseline.freeze.json \
  --base 17d4ec9349525c6afbe432a483a5b118e4ac60ce \
  --results agents/qa/examples/freeze/results.setup-baseline.executed.json
```

S1-03 清单（在含 `b9773b1` 的工作区，用 PR #8 的 `freeze.py` 绝对路径）：

```bash
python <freeze.py 路径> \
  --manifest <本目录>/s1-03-nine-node.freeze.json \
  --base b9773b1ffcb60d9478e2bfc4129bb6963b265260 \
  --results <本目录>/results.s1-03.executed.json
```

`--base` 取清单的 `test_sha`（候选复验时 HEAD 应基于该测试提交）；若取更早基线 `d769175`，测试提交自身新增的冻结文件会被判为 `冻结路径被 diff 触碰`（实测 6 项）。在 setup 分支工作区运行 S1-03 清单会因文件不存在失败，这是预期。

## 实测记录（2026-12-23，`python script/check/freeze.py`）

| 场景 | 清单 / 结果 | 退出码 | 关键输出 |
|---|---|---|---|
| 正例：setup 基线 + `--base 17d4ec9` | setup-baseline + executed | 0 | 4 文件摘要 OK；`diff 变更 0 个文件`；`OK   未触碰冻结路径`；`OK   44 个冻结用例 ID 均已执行且未被跳过`；`结果: 通过（退出码 0）` |
| 正例：setup 基线不带 `--base` | setup-baseline + executed | 0 | `跳过: 未提供 --base…`；`OK   44 个冻结用例 ID 均已执行且未被跳过`；`结果: 通过（未校验 diff 路径）（退出码 0）` |
| 反例：跳过 1 项 | setup-baseline + skipped | 1 | `FAIL 被跳过: script/simulation/test_simulate.py::test_bus5_voltage_60hz`；`结果: 违规 1 项（退出码 1）` |
| 反例：缺 1 项 | setup-baseline + missing | 1 | `FAIL 缺失执行: shared API runtime forwards the per-call timeout without duplicating the API prefix`；`结果: 违规 1 项（退出码 1）` |
| 反例：文件被改 | 临时副本改动 `simulation-ui.test.mjs` | 1 | `FAIL script/test/simulation-ui.test.mjs 摘要不一致: 期望 … 实际 sha256:7dd819344c3cd0b2bdc522d42f876b373e19aabcee730ad6a189b150ef66aeaf` |
| 缺省：未提供 `--results` | setup-baseline | 0 | `未验证执行范围（未提供 --results；…）`；`结果: 通过（未校验 diff 路径；未验证执行范围）（退出码 0）` |
| 正例：S1-03 + `--base b9773b1` | s1-03-nine-node + executed | 0 | 7 文件摘要 OK；`OK   未触碰冻结路径`；`OK   52 个冻结用例 ID 均已执行且未被跳过` |
| 反例：S1-03 API 层跳过 | s1-03-nine-node + api-skipped | 1 | 10 项违规：5 项 `缺失执行` + 5 项 `被跳过`（API 5 个 ID） |
| 反例：S1-03 + `--base d769175` | s1-03-nine-node + executed | 1 | 6 项 `冻结路径被 diff 触碰`（测试提交自身新增的冻结文件） |

提交 QA 准备文档后（`ce23fbc`）在同一分支复跑 setup 基线清单 `--base 17d4ec9`：`diff 变更 20 个文件`（均为 QA 文档，不触碰冻结路径），仍通过（退出码 0），说明 `--base` 只看冻结路径是否被改。

正式候选复验可直接把 `--manifest` / `--results` 换成候选轮次的真实文件；`freeze.sh` 只校验资产与执行范围，不判断用例通过与否，数值判据见 [independent-criteria.md](../../knowledge/independent-criteria.md)。
