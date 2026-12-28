# 运行记录 · S1-005 · 运行 5

| 项 | 值 |
|---|---|
| 任务 | S1-005（t_eb82a686）测试先行：测试设计与有效 RED |
| 角色 | QA（谢和泳） |
| 输入版本 | SRS/API 契约/SAD S1 r2；基线 `main @ b8d8aba41a2be27ca82d582d3ef15d32aa2a1837` |
| 模型/会话 | deepseek-v4-pro；session `local-ba451e8ad348f84b3cc064a140e6af2dc93027db6f0f0f749278e9101def2354` |
| 时间 | 2026-12-24（北京时间） |
| 生效制度 | SDP v0.11（D1 试运行稿）；Skill red-verification / independent-retest |

## 关键动作与结果

1. 核对输入：SRS/SAD/API 契约 S1 r2（architect 工作树）、S1-003 裁决（T=0.5%、run_id=UUID v4、TENANT_ADMIN 不豁免）、S1-004 基线复跑结论（内核 PASS、应用层 blocked）、独立参考表 `reference_pypower.json`。
2. 核对参考数据：`reference_pypower.json` SHA-256 实测 = `e81c9c78a0b1863b5bb0e694426e82a69fa2f1ac7cfd0ba172341f2e3ce0a443`，与任务输入一致；逐节点值与 QA 知识库「第二版」数值一致（版本迁移记录，不混用）。
3. 编写 Test Plan（`sprints/S1/test-plan.md`）与 Test Cases（`sprints/S1/test-cases.md`）：12 条 TC 覆盖 9 条 AC 与四类场景（正常/异常缺项·重复·错位/权限 401·403/失败未收敛 vs 服务异常），每条含准备/执行/断言/恢复。
4. 编写不可变测试代码（分支 `test/s1-005-nine-node-metadata`）：内核参考 pytest（16 用例）、数据/状态层 node:test（15）、真实 API node:test（7）、Java 契约（10）、E2E（6）；注册 `SimulationServiceContractTest` 进 `script/test/run.sh`。
5. 编写冻结清单 `sprints/S1/freeze-s1-005-nine-node-metadata.json`（7 文件、54 用例 ID，test_sha `0e4e5810`）；`freeze.py --example` 自检：7 文件摘要 OK、冻结路径未被触碰、执行范围未验证（未提供 --results，因环境阻塞）。
6. RED：**待环境**。S1-004 应用层 blocked（`script/xaccount` 凭据缺失），HTTP/E2E 测试未运行，不产生有效 RED；环境故障不记 RED。

## 提交

- 分支 `test/s1-005-nine-node-metadata`（本地，推送 origin 未完成——HTTPS 推送无凭据/超时）。
- 提交链：`0e4e5810`（测试代码+文档）→ `b479825`（冻结清单）→ `9ad441d`（test_sha 回填）；分支 tip `9ad441de6315486fed20eaee10265d1c7874e763`。

## 未覆盖/未测

- 真实 HTTP（登录/401/403/404）与真实页面（9 节点表/run_id/元数据/失败区分/切换账号清结果/日志关联）因环境阻塞未执行。
- 单机 Docker 非功能（恢复/性能/权限安全）条件未确认，未测。
- 4.4.1 原版全量回归与工作台/设备/告警/遥测/规则链未覆盖。
- 脱敏（TC-12）依赖真实页面/日志，环境未恢复时仅契约级设计。

## 恢复与下一步

环境恢复（S1-004：补齐 `script/xaccount`，`xinfra.sh up → xcontainers.sh up --seed → smoke`）后：
1. 在同基线 `b8d8aba` 复跑 5 层测试，记录失败断言（九节点缺失、无 run_id/元数据）→ 有效 RED。
2. 补 `--results` 走正式冻结校验，推送 `test/s1-005-nine-node-metadata` 到 origin。
3. 以 15 字段测试卡交接 Developer（S1-006）。
