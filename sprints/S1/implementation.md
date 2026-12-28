# 实现说明

维护角色　Developer

轮次、任务及输入版本　S1 / S1-008（看板 t_f5f7d12a，实现 PBI-001 r1 九节点全量电压展示 + PBI-004 r1 运行标识与收敛证据展示）；输入为 S1-006 有效 RED（t_53e47645 run 10 passed，21 条失败断言）、test_sha `0e4e5810531e46862556c0e57d53bf5ec24a6d7c`、Architect SRS r2（T=0.5% 逐节点独立判定、run_id UUIDv4 控制器生成、加性字段）与冻结清单。

## 关联任务、PR、基线与测试 SHA

- 关联任务: 看板 t_f5f7d12a（父卡 t_ae17a93c S1-007 已完成，串行开工）；RED 来源 t_53e47645（S1-006）。
- 分支: `feat/s1-008-pbi001-pbi004-nine-node`（permissions.yaml `feat/<sprint>-<pbi>-<slug>`；本地，未推送 origin，凭据/网络限制沿 S1-005/S1-007 记录）。PR 随合并授权由 Scrum Master 走流程。
- 分支基点: `2c9b40a0025f9662583e9ac4f67739b3d2dc6261`（feat/s1-007 head——本卡依赖 S1-007 修 D2 后 webconsole 可安装/构建）。
- `test_sha`: `0e4e5810531e46862556c0e57d53bf5ec24a6d7c`（分支 test/s1-005-nine-node-metadata）；冻结测试以 cherry-pick 原样检出（`3106232` 测试代码 + `9f07427` 冻结清单），7 文件 blob sha256 与清单逐一核对，6/7 全同，`script/test/run.sh` 差异仅为 S1-007 非测试 hunks（QA 冻结行原样在位，说明 `runs/S1-008/logs/run-sh-frozen-line.txt`）。
- 本卡实现提交: `6238a9d`（前端数据层/状态/视图）→ `a0977fa`（服务端校验 + run_id/elapsed_ms 注入 + 开发单测）→ `9bedef4`（重构：抽取 parseBusRows）。HEAD `9bedef4`。

## 失败复现、最小实现与 GREEN 记录

RED→GREEN 全记录见 [runs/S1-008/run-1.md](runs/S1-008/run-1.md)（含逐层命令、退出码、原始日志索引）。要点：

- RED 复现（实现前）：L2 15 执行 **12 失败**、L3 10 执行 **7 失败**、L4 7 执行 **2 失败**——与 S1-006 QA 判定逐条一致（L4 两条失败消息同文；L4 打在 QA 同源的 run 8 dev 实例 28180 上，Java 运行时等价）；L1 内核参考 16/16 GREEN（回归保护）。
- 服务端（L3 7 条→GREEN）：`SimulationService.validateKernelOutput`——坏内核输出（缺项/重复/越界/非法电压/check_node 错配/case_id 或频率错配/非布尔 converged）抛 `SconnectException(GENERAL)`→5xx，不得以 converged=true 成功返回；未收敛按契约透传。冻结契约测试 10/10。
- API（L4 2 条→GREEN）：控制器每次请求生成 UUIDv4 `run_id` 与整数 `elapsed_ms` 加性注入响应顶层（成功与未收敛均注入），日志行带同一 run_id（页面↔日志互查实证：`919da84e-…` 两侧一致）。冻结 API 测试 7/7。
- 前端（L2 12 条→GREEN）：数据层完整校验 + buses/run_id/tool/algorithm/elapsed_ms 原值透传，坏响应抛错拒绝；状态层新增 errorKind（未收敛 vs 服务异常文案区分，error 保留原文）；视图新增九节点表（编号 1→9、两位十进制 half-up、kV）、运行元数据区与失败告警。冻结数据层测试 15/15。
- 新增开发单测：`SimulationServiceOutputValidationTest`（校验器 12 用例，纯逻辑）+ `SimulationControllerTest` 新增注入用例（run_id 唯一/格式、elapsed_ms、失败语义不变）。前者**未登记** `script/test/run.sh` module_tests（run.sh 属冻结清单文件本卡不可改）——登记提议移交维护方，当前显式 `-Dtest=` 运行（已入日志）。

## 重构差异、复跑、单测、Lint 与架构结论

- 重构: `9bedef4` 前端数据层抽取 `parseBusRows`（无行为变化）；复跑 L2 15/15 + typecheck 过（`runs/S1-008/logs/L2-datalayer-tap-refactor.out`）。服务端保持最小实现无独立重构轮。
- 架构 Lint（ARCH 规则 v1，提交号 9bedef4，命令 `bash script/check/architecture.sh --base 2c9b40a`）: ARCH-01/02/03 全部 通过（输出存 `runs/S1-008/logs/check-architecture.out`，逐规则复检文本见 run-1.md §4）。
- scope: `bash script/check/scope.sh --base 2c9b40a --allow <16 文件 glob>` → exit 0（16 改动文件全命中，受保护路径零触碰；`runs/S1-008/logs/check-scope.out`）。
- 配对: `script/check/scripts.sh` exit 0。全量模块套件 `bash script/test/run.sh java` exit 0（5 模块含冻结契约测试；`runs/S1-008/logs/run-sh-java.out`）。
- 跳过项: E2E 6 用例未执行（D2 已解但按 S1-006 交接属 QA 补跑范围；页面已按 E2E 约定实现）；PowerShell 侧检查未跑（无人值守审批门，同 S1-007）。

## 影响范围、回滚与未验证项

- 改动文件（实现 7 + 冻结检出 7 + 记录 3）: `deliverable/webconsole/src/apps/console/src/api/console/simulation.ts`、`views/preview/{use-simulation.ts,simulation.vue}`；`deliverable/core/src/application/src/main/java/com/sconnect/server/service/simulation/SimulationService.java`、`controller/SimulationController.java`；测试 `controller/SimulationControllerTest.java`、`service/simulation/SimulationServiceOutputValidationTest.java`（新）；冻结检出 `script/test/run.sh`、`script/test/simulation-nine-node*.test.mjs`、`script/test/ui/simulation-nine-node.e2e.mjs`、`script/simulation/test_nine_node_reference.py`、`sprints/S1/{test-plan,test-cases,freeze-*.json}.md/json`；记录 `sprints/S1/implementation.md`、`runs/S1-008/*`。全部加性或本卡范围，受保护路径未触碰。
- 回滚: revert `9bedef4`/`a0977fa`/`6238a9d` 三提交即可回到分支点语义；无数据/配置迁移。
- 未验证项与移交: E2E 补跑（QA，按原冻结清单）；`run.sh` 冻结 blob 与清单差异（S1-007 hunks 所致，QA 复跑冻结校验需沿 run-1.md §5.6 豁免）；`SimulationServiceOutputValidationTest` 登记 run.sh（维护方）；验证期实例 28195/29090/27070 用后可停（pid `script/deploy/pids/core-28195.pid`），run 8 老实例（28180）保留原状供 QA。
