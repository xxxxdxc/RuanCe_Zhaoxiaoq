# 知识入口与准备自检

[角色知识页与填写模板](knowledge/README.md)

知识入口　[测试索引](../../tests/index.md)、[交接](../../templates/handoff/README.md)、[用例模板](../../templates/sprint/test-cases.md)、[权限](../../standards/permissions.yaml)。

- 独立判据来源、版本、单位和阈值　PYPOWER 5.1.21 对固定算例 `ieee9_wscc` 60 Hz 独立复算（参考包 `reference_pypower.json` sha256 `eb234a14c66b32a5bfcaed893a6b7e94ccf9a3040b541f52ff03cf56469929d7`，不入公开库）；被测 pandapower 3.5.6 / Python 3.11.9；单位 kV（基准 345 kV）、p.u.、degree；逐节点相对误差 ≤0.5%（Bus 5 允许 334.86–338.22 kV，不得平均抵消），连续 5 次极差 ≤0.000001 kV，`vm_pu` 6 位小数，页面 2 位 half-up；50 Hz 只作频率契约反例（Bus 5 = 333.8632 kV）。详见[独立判据、版本与阈值](knowledge/independent-criteria.md)。
- 冻结测试提交、数据摘要、发现命令、执行命令及覆盖范围　S1-03 测试提交 `b9773b1` 的正式清单 [s1-03-nine-node.freeze.json](examples/freeze/s1-03-nine-node.freeze.json)（7 个文件摘要，含 `script/test/run.sh` 与 `ieee9_wscc.json`；52 个 ID = 数据 12 + API 5 + E2E 顶层 9 + Java 10 + pytest 16），setup 基线可跑样例 [setup-baseline.freeze.json](examples/freeze/setup-baseline.freeze.json)（`17d4ec9`，4 个文件、44 个 ID）；ID 约定、发现/执行命令、`--results` 覆盖口径与实测见[冻结清单、执行覆盖与 RED 判定](knowledge/freeze-red-contract.md)与 [examples/freeze](examples/freeze/README.md)。
- 健康基线证明、RED 的失败断言及候选复验方式　基线 `d769175` 上既有内核 15 passed、前端 29 passed（2026-12-23 复跑）；S1-03 有效 RED：数据层 12 项 9 fail / 3 pass（断言「成功结果必须包含 buses 数组」）、Java 契约 10 项 7 fail / 3 pass（`expected: <false> but was: <true>`）、E2E 38 个结果点 0 pass / 38 fail（「九节点结果表缺失：页面未出现 [data-testid="nine-node-table"]」）；候选复验用 逐层运行 `run_command`、保存原始日志并整理运行记录，再按[正式冻结复验](knowledge/freeze-red-contract.md#候选独立复验步骤)绑定同一候选与证据并核对判据，见 [examples/red](examples/red/README.md)。
- 知识页索引与原版回归/非功能缺口　[原版回归盘点、非功能条件与报告口径](knowledge/regression-and-nonfunctional.md)：第一阶段 F1–F8、RG1–RG12 通过；4.4.1 原版全量未取得，工作台/设备/告警/遥测/规则链未覆盖；单机 Docker 非功能条件 2026-12-24 已与 DevOps（廖晨皓）确认并锁定（恢复 ≤15 分钟、回滚演练、10 并发 100 次成功率 ≥99% 且单次 ≤3 秒、日志导出与脱敏），尚未执行，记待测。

| 场景 | 结果 |
|---|---|
| 设计交 QA 可收件，冻结后提供可复现的有效 RED | 制度自检 `pwsh -NoProfile -File script/governance/check.ps1 -SelfTest` → 通过（`D1 layout and backlog checks passed. No runtime or release approval.` 与 `Synthetic D1 contract checks passed.`），覆盖 `Assert-D1Handoff`（RED 可收件条件）与 `Assert-D1FrozenIds`（冻结 ID 遗漏拒绝）；真实 RED 复现：2026-12-23 在 S1-03 工作区复跑 `node --experimental-vm-modules --test --test-reporter=tap script/test/simulation-nine-node.test.mjs` → 12 项 9 `not ok` / 3 `ok`，失败断言原文「成功结果必须包含 buses 数组」，证据为测试提交 [b9773b1](https://github.com/xxxxdxc/RuanCe_Zhaoxiaoq/commit/b9773b1ffcb60d9478e2bfc4129bb6963b265260) 与 [valid-red.sample.json](examples/red/valid-red.sample.json) |
| 环境故障不当作 RED，冻结用例遗漏或跳过时拒绝通过 | 冻结样例实测（历史记录及当前 `--example` 用法见[样例说明](examples/freeze/README.md)）：正例 exit 0（setup 基线 `OK   44 个冻结用例 ID 均已执行且未被跳过`；S1-03 `--base b9773b1` 输出 `OK   未触碰冻结路径` 与 `OK   52 个冻结用例 ID 均已执行且未被跳过`）；跳过 1 项 exit 1 `FAIL 被跳过: …test_bus5_voltage_60hz`；缺 1 项 exit 1 `FAIL 缺失执行: …`；API 层 5 项 `t.skip` 场景 10 项违规 exit 1；未提供 `--results` 时输出「未验证执行范围」不得记为覆盖通过；环境故障判定见 [env-failure-not-red.sample.md](examples/red/env-failure-not-red.sample.md) |
