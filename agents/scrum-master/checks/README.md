# 离线快照检查

在与 Profile 同版本的仓库根目录执行。只读取 JSON 和仓库内已有检查脚本及 schema。用 PowerShell 7.4 以上运行，从已批准来源核验后整理快照，运行命令及 stdout 记入轮次运行证据。

```powershell
pwsh -NoProfile -File agents/scrum-master/checks/check.ps1 -Gate baseline-start -Snapshot <快照路径>
pwsh -NoProfile -File agents/scrum-master/checks/check.ps1 -Gate baseline-review -Snapshot <快照路径>
pwsh -NoProfile -File agents/scrum-master/checks/check.ps1 -Gate planning -Snapshot <快照路径>
pwsh -NoProfile -File agents/scrum-master/checks/check.ps1 -Gate dispatch -Snapshot <快照路径> -ControlDir <SM受控目录>
pwsh -NoProfile -File agents/scrum-master/checks/check.ps1 -Gate handoff -Snapshot <快照路径>
pwsh -NoProfile -File agents/scrum-master/checks/check.ps1 -Gate blocker -Snapshot <快照路径>
pwsh -NoProfile -File agents/scrum-master/checks/check.ps1 -Gate merge -Snapshot <快照路径>
pwsh -NoProfile -File agents/scrum-master/checks/check.ps1 -Gate retrospective -Snapshot <快照路径>
```

将路径占位替换为本机具体文件。退出码 1 或 `BLOCKED` 时按失败原因退回。`REUSE_EXISTING` 指示查询到一条原卡，回读并复用。`OFFLINE_PASS` 只表明所给快照满足对应离线规则。`PREPARATION_ONLY` 只确认准备 PR 的目的分支，仍应按准备审阅流程。真实身份、审批、权限、保护、最新性及证据真实性须从原来源复核。字段使用 JSON 布尔、数字、数组和对象，时间用带时区的 ISO 8601，SHA 用完整小写十六进制。

## 输入约定

字段是只读判断的本地输入。派卡与复用前另核对[五角色批准版与运行回读件](../../../script/governance/README.md#五个-profile-的运行前核验)。信封、RED、冻结、构建和验收沿用各自 schema。完整合成输入见 [测试](check.tests.ps1)，测试里的示例证据索引无法用于正式流程。

| 门槛 | 输入及对应来源 |
|---|---|
| planning | `mode` 为 rehearsal/formal，`sprint` 为 S1–S4，`baseline_sha` 为实际计划基线。正式 S1 附 policy、start_approval、d1，见 [S1 输入协议](../s1/README.md)。正式 S1 的 baseline-start 只核授权及 D1 条件，baseline-review 再核 DevOps，planning 另核独立同版 QA。演练 S1 使用 baseline 的 sha、decision、evidence_ref。S2 起正式模式继续回读覆盖当轮的 start_approval_ref 和真实 d1_pass_ref，另提供 `prior` 的 sprint、mode、merge_sha、main_verified_sha、acceptance、main_validation、retrospective 及 acceptance_ref、merge_ref、main_ref、retrospective_ref。通过状态用 passed。 |
| dispatch | 看板查重输入 `lookup_complete`、`lookup_ref`、`matching_card_ids`。无匹配时检查 `kind`、`role`、布尔 `allowed`、`dependencies_ready` 和卡片 `evidence_ref`。development 创建/解锁检查沿用 handoff 的 RED 字段。也可预先在看板登记有硬依赖的实现待办，保持未解锁。 |
| handoff | 交接 `envelope`、`expected_input_ref`、布尔 `evidence_verified`；信封内含接收方的接受回执及首次实际动作时间。仅 red 阶段还需 `red`、`freeze`、`failure_kind`、`baseline_sha`、Developer 的 `reproduced_test_sha` 与 `reproduction_ref`。RED 的信封 input_ref 使用完整测试提交 SHA，与预期输入、RED、冻结和复现版本一致。RED 的 test_case 使用冻结清单里的精确 ID。环境错误标 environment，已确认目标断言失败标 functional。 |
| blocker | `task_id`、`owner`、`cause`、`status`（blocked/returned）、`input_ref`、`incident_ref`、`action`（record/resume）。恢复另需 `recovered_input_ref`、`recovery_ref`、`readback_ref`。environment/offline 附 `environment_check_ref`、`replay_ref`、`replay_decision: passed`；notification/permission/criteria 附 `decision_ref`；quota 附 `probe_ref` 和布尔 `budget_covers_next`。其他原因用恢复记录说明故障已解除。 |
| merge · 准备 | `kind: preparation`、`target: setup/d1-foundation`。 |
| merge · 候选和验收 | `kind: formal`、`target: main`、`candidate` 与最新有效的 `acceptance`。`qa` 含 candidate、decision、independent、report_ref、at、required_ac。通过状态用 passed。附 `candidate_at`、`observed_at`、`original_acceptance_ref`、`latest_record_id`、`expected_reviewer`。从授权源回读同轮适用的人工验收身份与最新原单。 |
| merge · PR 与交付 | `current_pr`、`current_head`、`current_base`、`test_branch`、`test_sha`、`test_ancestor`、`has_implementation`、`source_ref`、`state`、`mergeable`、`unresolved_reviews`。 `review` 含 decision、role、reviewer_ref、head_sha、at、evidence_ref，另附已核对的 `expected_architect`。 `integration` 含 decision、candidate、evidence_ref。 |
| merge · CI 与权限 | `policy_ref` 指当前保护配置，`required_checks` 每项含 name、checkout（head_sha 或 tested_sha）、rules_version，`ci` 每项为当前适用运行的 name、result、checkout_sha、rules_version、evidence_ref。只接受 success。提供 `pr_author`、`actor`、`authorized_actor`、`merge_authorization_ref`、`protected`、`base_locked`、`expected_head_enforced` 和 `merge_method: merge`。 |
| retrospective | `sprint`、`retrospective_ref`、`report_ref`、`improvement`。改进含 id、owner、issue_ref、baseline_version、changed_version、baseline_input、changed_input、baseline_environment、changed_environment、before_ref、after_ref、decision（adopted/reverted/redesign）。S1–S3 另需顶层 `next_sprint`，改进需 followup_sprint、followup_ref。S4 提供顶层 `final_review_ref`。 |

开始前确认选择的是当次实际来源。快照检查只比较输入时间顺序及版本，现场每次判定都重新读取实时来源。旧 run、旧签署、已取消审批或无法验证的必选检查均应在录入前阻塞。公开产物使用脱敏示例，快照原件按授权存放。
