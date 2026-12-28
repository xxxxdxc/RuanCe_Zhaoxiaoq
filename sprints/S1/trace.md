# S1 集成追踪（live 版，2026-12-28 SM 登记）

> 本文件为 S1R-04 起的 live 口径。历史快照 `archive/s1-before-remediation` 分支上的 sprints/S1/trace.md（2026-12-25/26 口径）为审计归档，不改写、仅作过程证据引用。

## 唯一有效候选（S1R-04 冻结）

- 集成分支　`integration/s1-final`
- 冻结候选 SHA　`07b92baa18c29fc67db37c29ab58b360b51a0655`（tree 9bc4a29）
- 集成序列　S1-007(2c9b40a) → S1-008(f903e4a) → S1-013(4397cc8) → QA E2E r2(b3062184，冻结点 17b237db) → S1-012 r2(46c3050) → S1-017(c4001e2) → S1R-03(f04975a)；逐分支 merge-base/冲突/裁决见 runs/S1R-04/run-1.md §1
- 后续动作　S1R-05（devops，源=本 SHA 重构与部署）→ QA 候选级独立验证（S1R-06）→ 人工验收 → 推送/合并（SM 报组长批准）

## 历史证据（不再作为验收版本）

- 旧候选 `f903e4a1`（S1-015-B2，镜像 47a453d46fda / dbc5d7ff9765）：QA r1/r2 结论与部署记录保留于 runs/S1-015、runs/S1-016，仅作过程证据。
- 旧 QA r1 冻结（0e4e581）、SC29 测试缺陷、S1-004 证据包：原记录在案。

## 复盘候选改进项（沿旧 trace 保留待登记）

- lefthook 配置死布局（S1-011 决定 comment_id 17）：现状处置=接受并记录（doc/build-from-source.md，S1-014），候选方向须单独评审。
- implementation.md 多分支 add/add 副本问题：S1R-04 按「developer 树为准」裁决，终态为 S1R-03 版；建议后续改造为分节累积结构（Architect 口径）。

## 看板与轮次状态（2026-12-28）

- S1 整改轮（S1R-*）：S1R-01 环境固化 done、S1R-02 QA RED done、S1R-03 修复 done、S1R-04 集成 done（本卡）；S1R-05 部署 done（devops run-2 @ integration/d1-devops 2c69c2fa，build_id S1-B3-07b92baa）、S1R-06 QA 候选级验证 done（decision=passed，qa-report @ test/s1-remediation-r3 a15f642）、S1R-07 交接门禁＋交接件发起 done（SM @ integration/d1-scrum-master 58b155b，验收人李佳雨，四项全 PASS）、S1R-08 验收结论回读 done（SM eca0124：组长令通知通过，签署件待补证 S1B-01；门禁复测无漂移）、S1R-09 收尾文档 done（SM：sprint-report/review/retrospective/quality-metrics @ integration/d1-scrum-master 1fced50；lessons 提案四篇 @ proposal/s1r09-lessons 6fbb27f）。S1A 审计脱敏系列：devops 树 integration/d1-devops 线性追加（S1A-05~08），与本集成线独立。
- 人工验收状态：组长 2026-12-28 收尾令通知验收通过（转述）；**李佳雨正式验收记录待补证（S1B-01），Agent 不代签**；补证前 Q1 与正式增量入库保持待验证。
- 剩余关卡：验收签署件归档（S1B-01）→ 推送/PR/合并（组长批准；SM 禁推条款下全部本地）。
