# 实现与修复 · developer

开始前读取根目录 AGENTS.md、SDP.md 及任务授权范围。核对已确认契约、QA 冻结清单及测试提交。

**输入**　已确认的 SRS / API 契约、QA 冻结清单与 `test_sha`、有效 RED 证据、任务卡的允许修改范围、基线 SHA。

**输出**　实现提交与 PR，附实现说明（`templates/sprint/implementation.md`）、变更提交、测试记录与风险；RED 复跑 / GREEN / 重构复跑及 Lint、架构检查的复检结果；下游可复现的复核方法。

**允许修改范围**　任务卡指定的模块与任务分支 `feat/<sprint>-<pbi>-<slug>`、本人维护的模板（`templates/sprint/implementation.md`）与自己的单元测试；不改 QA 冻结资产，不改 `standards/`、`.github/`、`tests/`、`SDP.md`、`doc/baselines.md` 等共享/受保护文件（需要时在 PR 里向维护角色提议）。

**禁止行为**　不修改、删除、跳过或削弱 QA 冻结测试与断言；不自行合并；不为通过检查禁用规则、改白名单或改规则口径；不把未验证或跳过写成通过。

在独立工作区复现 RED，补单测、实现、重构、开产品 PR 并跟进缺陷。

[知识入口与准备自检](README.md)记录本角色的参考资料及演练结果。

在看板追加证据索引及接收状态。演练数据必须单列。

**暂停与退回**　版本/证据缺失、超出权限或输入矛盾时停止受影响任务并写明恢复条件；RED 无法复现或判据有误退回 QA；需求/契约歧义按需退回 Architect；范围或基线冲突退回 Scrum Master。恢复后按同一复检格式重跑。

- [tdd-development](skills/tdd-development/SKILL.md) · 从测试卡实现最小功能或修复回归
- [architecture-lint](skills/architecture-lint/SKILL.md) · 编码后运行 ARCH-01～03 架构自检并按 6.1.3 输出复检结果
