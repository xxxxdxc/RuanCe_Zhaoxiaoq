# S1 看板接续

适用 Hermes v1.0.8（`a6a705983d77be85fa50121eb5f7768f4f6c321d`）和 PowerShell 7.4+。组长批准部署后，由 SM 维护人从获批规则提交的干净检出运行。先核对实际共享看板、同板 dispatcher/notifier、角色 Profile 及各自工作目录和资源。控制目录置于仓库外，由 SM 身份独占写权限。看板写权限与角色隔离由宿主机落实。

```powershell
python -B agents/scrum-master/s1/resume.py --control-dir <SM受控目录>
```

下列调用共用同一个绝对控制目录和 SM 身份，由这个入口独占本段建卡。原生命令从指定 SM Profile 路由到指定看板，使用完成 run 的持久事件及 `wake` 订阅。

- **完成唤醒**。在持久 SM Gateway 会话加载本仓库 Scrum Master SOUL 和规划技能。SM 收到事件后回读审批及最新 run 原始证据，发布受控回读件，再执行上面的命令。事件内容只提示复查。核对 `notify-list` 的目标会话和 wake 模式，并现场验证该路由是否会向外发送 Agent 回复。外部发送须另获组长同意。
- **重启及漏投**。在批准后将同一条命令设为本地启动和定期复扫任务，等待 Gateway/看板可用。同一目录的 SQLite 锁串行化查询和派卡。每次复扫都从看板重算，创建结果未知时再次回读。已匹配原卡的 Profile、目录、正文、父卡均须相符。重复、归档、阻塞或目标角色有未登记的存量卡时停下核对。不得仅凭 `default/t_4211d8d3 @architect` 有心跳判定完成或补发。
- **输出**。CREATED 记录新卡，WAITING 复用在途卡，S1_BLOCKED 通知本地操作人核对证据，PROPOSAL_REVIEW 将原卡交 Architect 维护人审核登记，随后按规划技能选范围。人工验收与合并依旧经过现有门槛。入口只派发本段三类准备卡。

## 输入协议

每次接续访问看板前都要从同一控制目录核验[五个 Profile](../../../script/governance/README.md#五个-profile-的运行前核验)。缺少批准版或独立回读件时停派，保留原记录，请维护人复核后重扫。

`policy.json` 由 SM 维护人按批准范围配置。顶层有 `board`、`baseline_sha`、`goal`（id 为 GOAL-001、revision 为数字 2）、`rules`（leader、approval_source、d1_evidence_source、rules_version、rules_sha）、`roles`（devops、qa、architect 各填写 assignee 和独立 workspace 路径）、`wake`（platform、chat_id、profile，可选 thread_id）。规则 SHA 必须是当前检出，基线 SHA 是获批的产品复跑版本。使用已验证的 SM 会话路由。本入口核对只读快照及已知来源标识，来源真实性依赖受控回读。

`approval-readback.json` 由 SM 从授权原单核对批准人、撤销状态、适用制度和授权范围后原子更新。授权失效或不可回读即撤去该快照并暂停调度。

- `start_approval` 提供 by、source、ref、decision（approved）、scope（formal-sprint-start）、sprint（S1）、board、baseline_sha、rules_version、rules_sha。
- `d1` 提供独立 ref、source、rules_version、rules_sha。真实演练通过用 decision=passed、scope=d1-rehearsal 和 D1 证据来源。组长 S1 豁免用 decision=waived、scope=s1-start-d1-prerequisite，另填 by、sprint、baseline_sha。真实通过及豁免分别按其来源回读。PR 11 只批准目标及 ADR。

DevOps 和 QA 按卡完成时使用原生 `kanban_complete` 并附 metadata。字段为 role、sha、decision（passed 或 failed）、evidence_ref，QA 另含 `reviewed_run_ref`（卡中 DevOps 的 run_ref）。报告要含实际 Git 检出、环境、命令、观察和日志索引。SM 从原报告独立核对上述字段，核实 QA 由独立角色执行；原子发布 `evidence/<卡号>.json`，内容为相同证据字段加 board、card_id、run_id、assignee。入口要求最新 run 的 Profile、completed 事件及 metadata 与回读件一致。报告或回读件尚未就绪会暂停，补齐后复扫同一原卡。证据变化后先由 SM 核查既有下游，保留原 run 和初始交接。

本地验证入口为 `python -B -m unittest discover -s agents/scrum-master/s1 -v`。替身只模拟 Hermes JSON 和看板状态。正式主机仍需验证 Gateway 唤醒及重启入口、原报告读取、角色隔离和启动授权的实际可读性。

[固定版 Hermes CLI](https://github.com/NousResearch/hermes-agent/blob/a6a705983d77be85fa50121eb5f7768f4f6c321d/hermes_cli/kanban_parser.py) · [Gateway notifier](https://github.com/NousResearch/hermes-agent/blob/a6a705983d77be85fa50121eb5f7768f4f6c321d/gateway/kanban_watchers_notifier.py)
