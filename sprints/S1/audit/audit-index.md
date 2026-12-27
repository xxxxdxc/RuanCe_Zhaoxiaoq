# 归档索引（audit-index）

S1 整改前审计归档总索引。归档分支：archive/s1-before-remediation（SM 维护，2026-12-28）。性质标注：**S1 整改前审计快照，尚未通过正式人工验收**。

## 一、本目录文件（sprints/S1/audit/）
| 文件 | 内容 | 主要来源 | 版本/校验 |
|---|---|---|---|
| branch-inventory.md | 17 分支/10 worktree/7 组成果清单+祖先关系 | git 实测回读 | 提交 SHA 见文内 |
| kanban-history.md | 全部任务编号/状态/依赖/异常/介入 | 看板 task 表与事件流 | 看板 default（Hermes SQLite） |
| agent-runtime.md | 五 Profile 模型/调度/权限/运行状态 | 实测 config.yaml+进程/端口探测 | — |
| skill-diff.md | SOUL/Skill 与仓库差异逐项（7/12） | diff 实测 | mtime+行数明细在文内 |
| handoff-history.md | 交接/退回/人工介入史 | 卡 comment+SM 会话 | — |
| environment-history.md | A/B/C 三链+事故时间线+版本绑定 | 审计 04+run 记录+实测 | — |
| evidence-matrix.md | AC↔任务↔分支↔测试↔构建↔验收映射+缺口 | 交叉引用 | — |
| known-issues.md | AUD-01..19 事实/推测分列+未决事项 | 审计 06+SM 复核 | — |
| source-governance-snapshot.md | 治理快照原始件 | s1-control/governance/ | SHA-256 bb0b0c6ec2a943ef… |
| source-start-approval-2026-12-24.txt | 启动授权原文副本 | s1-control/ | SHA-256 f3e83b5088e4dede…（完整值见 s1-control 记录） |

## 二、独立审计输入（只读，不在本仓库）
- 目录：D:\lch\desktop\study\computer\ruance\S1-audit-20261227-221909\（00-summary ~ 06-remediation-plan + evidence/；组长 2026-12-27 提供）
- 更早审计：S1-audit-20261227（同规则另名目录，未覆盖）

## 三、SM 受控目录（仓库外，索引）
C:\Users\lch\AppData\Local\hermes\profiles\scrum-master\s1-control\：
- approval-original-2026-12-24.txt / approval-readback.json / policy.json / reconciliation-note.json
- evidence\S1-004.json / S1-006.json / S1-016.json（SM 6.2 核验回读件）
- governance\runtime-governance-snapshot-20261228.md

## 四、各角色成果位置（分支引用，不在本分支重复集成）
- 代码/修复：见 branch-inventory.md 七组
- 运行证据：各角色工作树 sprints/S1/runs/<任务号>/（随对应分支推送；分支清单见 branch-inventory）
- 构建：S1-015-B2（builds 记录在 integration/d1-devops 分支 sprints/S1/ 下；manifest/deployment 见该分支）
- QA 报告：test/s1-005-nine-node-metadata-r2 分支 runs/S1-016/

## 五、sprints/S1/ 本分支覆盖状态（对照 SDP 9.1）
plan.md ✅（SM 树原有）｜trace.md ✅（归档时点版）｜srs/sad/api-contract ⏳（S1A-04 提交于 architect 分支，本分支引用）｜test-cases/test-plan ⏳（QA 分支已有）｜implementation.md ⚠️ 三份冲突版本不强行合并（branch-inventory §五）｜deployment.md ⏳（devops 分支）｜sprint-report/review/retrospective ❌ 未完成——如实标注待整改完成后补｜runs/ ⏳（各角色分支）｜builds/ ⏳（devops 分支）

## 六、推送与核对
推送清单、安全检查结果、远端核对方法：见归档任务交付与组长确认流程（2026-12-28）。推送后以 `git fetch origin && git rev-parse origin/<branch>` 核对 SHA 一致性。
