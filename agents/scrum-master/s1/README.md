# S1 看板接续

使用[课程单用户模式](../../devops/profile_deploy/README.md)时，SM 独占指逻辑写入职责和串行化入口。五个 Profile 可共用一个 Windows 用户，必须保留独立目录、工具限制、授权与实际装载核验；共享 SID 无法阻止同一账户绕过入口。

适用 Hermes v1.0.8（`a6a705983d77be85fa50121eb5f7768f4f6c321d`）和 PowerShell 7.4+。组长批准部署后，由 SM 维护人从获批规则提交的干净检出运行。先核对实际共享看板、同板 dispatcher/notifier、角色 Profile 及各自工作目录和资源。控制目录置于仓库外，由 SM 身份独占写权限。看板写权限与角色隔离由宿主机落实。

```powershell
python -B agents/scrum-master/s1/resume.py --control-dir <SM受控目录>
```

下列调用共用同一个绝对控制目录和 SM 身份，由这个入口独占本段建卡。原生命令从指定 SM Profile 路由到指定看板，使用完成 run 的持久事件及 `wake` 订阅。

- **完成唤醒**。在持久 SM Gateway 会话加载本仓库 Scrum Master SOUL 和规划技能。SM 收到事件后回读审批及最新 run 原始证据，发布受控回读件，再执行上面的命令。事件内容只提示复查。核对 `notify-list` 的目标会话和 wake 模式，并现场验证该路由是否会向外发送 Agent 回复。外部发送须另获组长同意。
- **重启及漏投**。在批准后将同一条命令设为本地启动和定期复扫任务，等待 Gateway/看板可用。同一目录的 SQLite 锁串行化查询和派卡。每次复扫都从看板重算，创建结果未知时再次回读。已匹配原卡的 Profile、目录、正文、父卡均须相符。重复、归档、阻塞或目标角色有未登记的存量卡时停下核对。不得仅凭 `default/t_4211d8d3 @architect` 有心跳判定完成或补发。
- **输出**。CREATED 记录新卡，WAITING 复用在途卡，S1_BLOCKED 提示本地操作人核对证据。默认只派三类准备卡，PROPOSAL_REVIEW 将原卡交 Architect 维护人审核登记。经批准配置 [交付接续](#交付接续候选) 后，同一命令继续查原卡及后续门槛。

## 输入协议

每次接续访问看板前都要从同一控制目录核验[五个 Profile](../../../script/governance/README.md#五个-profile-的运行前核验)。缺少批准版或独立回读件时停派，保留原记录，请维护人复核后重扫。

`policy.json` 由 SM 维护人按批准范围配置。顶层有 `board`、`baseline_sha`、`goal`（id 为 GOAL-001、revision 为数字 2）、`rules`（leader、approval_source、d1_evidence_source、rules_version、rules_sha）、`roles`（devops、qa、architect 各填写 assignee 和独立 workspace 路径）、`wake`（platform、chat_id、profile，可选 thread_id）。规则 SHA 必须是当前检出，基线 SHA 是获批的产品复跑版本。使用已验证的 SM 会话路由。本入口核对只读快照及已知来源标识，来源真实性依赖受控回读。

`approval-readback.json` 由 SM 从授权原单核对批准人、撤销状态、适用制度和授权范围后原子更新。授权失效或不可回读即撤去该快照并暂停调度。

- `start_approval` 提供 by、source、ref、decision（approved）、scope（formal-sprint-start）、sprint（S1）、board、baseline_sha、rules_version、rules_sha。
- `d1` 提供独立 ref、source、rules_version、rules_sha。真实演练通过用 decision=passed、scope=d1-rehearsal 和 D1 证据来源。组长 S1 豁免用 decision=waived、scope=s1-start-d1-prerequisite，另填 by、sprint、baseline_sha。真实通过及豁免分别按其来源回读。PR 11 只批准目标及 ADR。

DevOps 和 QA 按卡完成时使用原生 `kanban_complete` 并附 metadata。字段为 role、sha、decision（passed 或 failed）、evidence_ref，QA 另含 `reviewed_run_ref`（卡中 DevOps 的 run_ref）。报告要含实际 Git 检出、环境、命令、观察和日志索引。SM 从原报告独立核对上述字段，核实 QA 由独立角色执行；原子发布 `evidence/<卡号>.json`，内容为相同证据字段加 board、card_id、run_id、assignee。入口要求最新 run 的 Profile、completed 事件及 metadata 与回读件一致。报告或回读件尚未就绪会暂停，补齐后复扫同一原卡。证据变化后先由 SM 核查既有下游，保留原 run 和初始交接。

本地验证入口为 `python -B -m unittest discover -s agents/scrum-master/s1 -v`。替身只模拟 Hermes JSON 和看板状态。正式主机仍需验证 Gateway 唤醒及重启入口、原报告读取、角色隔离和启动授权的实际可读性。

[固定版 Hermes CLI](https://github.com/NousResearch/hermes-agent/blob/a6a705983d77be85fa50121eb5f7768f4f6c321d/hermes_cli/kanban_parser.py) · [Gateway notifier](https://github.com/NousResearch/hermes-agent/blob/a6a705983d77be85fa50121eb5f7768f4f6c321d/gateway/kanban_watchers_notifier.py)

## 交付接续（候选）

人审后沿用上述 SM 唤醒、开机及周期复扫、单写者与同一绝对控制目录。每次重读整条链，最多建一张卡。现支持同板每轮一条串行交付链，其他成果依赖由评审清单和原卡列全。多链并行、未知存量卡、重复卡、S1R、目录重叠、丢失父卡或版本变化均暂停，按异常处理技能核对和恢复原卡。入口不操作解锁、撤销、签署、合并、外发或常驻调度。SM 仍需处理现场撤回和改版。

**受控配置**　在 policy 增加 delivery 对象。mode 为 manual 或 paused 时返回 HOLD，不写看板。auto 仅供已批准的宿主机，要求如下。

- rounds 取组长原单有序轮次，当前只接受与 SDP 一致的 S1 至 S4。reviewer_ref 为李佳雨的授权身份索引。原 roles 增加 developer，四个执行身份与角色同名，各用独立 Git 根目录，wake.profile 为 scrum-master。
- reader 为宿主机维护人批准的只读取证程序绝对路径，reader_sha256 为其独立锁定的 `sha256:<64 位小写十六进制>`。程序及依赖、policy、回读件和控制目录禁止执行角色写入。禁止从卡片接受程序、审批或原始证据路径。部署前核验 ACL、工具身份、审批撤销、工作树独占、事件投递与看板查询完整性。[只读程序](../evidence-reader/README.md)和[对话入口](../evidence-reader/dialogue.md)待审，尚无现场部署、审批连接或合并授权证明，缺失即停。哈希只核对文件和请求绑定，不能证明外部事实。
- 仅使用同版已批准检查。五角色核验先于看板访问，dispatch 传 -ControlDir，build 和 retest 传 -BuildPlan，report 要求 QA 实机 REPORT_RECHECK。缺门禁、版本未接通或取证超时保持 S1_BLOCKED，恢复原来源后复扫。合成测试使用替身，不能作为正式批准。

**取证接口**　[delivery.py](delivery.py) 每次以无参数子进程调用 reader，标准输入为 UTF-8 JSON，含 stage、context、checks、nonce 和该阶段附加字段。程序须独立按请求重查原卡、原件和授权，拒绝伪造、过期、撤销、范围或版本不符的输入。任一未接通即非零退出。成功时 stdout 仅返回 JSON，request_sha256 绑定 stdin 原字节，proofs 以每个必需检查名为键，含 decision=passed、受控索引 ref 和原证据 sha256。卡片和输出只用脱敏索引。下表列出额外返回字段，[合成回放](test_delivery.py) 示范数据传递，实际快照须满足[完整门禁](../checks/README.md)。

| 阶段 | 宿主机独立回读与执行 |
|---|---|
| start、create | 核轮次、启动、D1、Profile 和权限。派卡前再核 live-inputs、实际目录、checkout_sha、资源占用和本次授权，确保全板独占。准备卡沿用原格式。Architect 提案也须写完成证据，reviewed_run_ref 指向 QA 最新 run。 |
| design、red、development、review、build、retest | 分别回读 planning、design、red、review、build、retest 的 handoff 快照和接收方真实前置核验回执，未收件先由接收方核验。scope 含 task_id、allowed、window、deliverable、done_when，涵盖允许操作、路径、估时、端口与数据隔离。design 另给 plan 的 ref、pbi、version、base_sha。 |
| development、review | 受控运行端核 QA freeze 原版或 revision_of、发现与执行证据，运行 tdd_source.py start 及 Developer 同断言复现。评审前核 pr、GREEN、重构、架构 Lint 和 CI。 |
| build、retest | 回读评审指定的 build_plan 文件路径、tested_sha 干净 checkout 路径、handoff.build_task.dependencies 完整原卡依赖及 current_head、current_base。用 scope.task_id 关联计划任务与 Hermes 卡。复测另给 current_pr（在 handoff 内）、build_dir 和 artifact 绝对路径，绑定 candidate.json 七字段、manifest.md 的 candidate_sha256、plan_sha256、tested_tree 和实际包。 |
| report、acceptance | handoff 含同版 candidate、test_sha。SM 在批准的验收宿主机按该运行设置 SC_ACCEPTANCE_DIR、SC_ACCEPTANCE_PLAN_SHA256，按窗口复查。失效立即停验并按 QA 流程撤回。report 可返回唯一候选 offer 和 dialogue_status。核对 acceptance、original_acceptance_ref 与 latest-human-original 的同一入站事件摘要，复核李佳雨本人、候选及有效期。 |
| merge、merged | 分开读取受保护合并前 snapshot 和已执行的 merge（merge_sha、candidate、actor、target、ref）。由独立 SM 在本入口外按 SDP 6.2 执行。入口核真实父链、集成树和 origin/main 可达性。已合并轮次的 report 可附 merged_sha，此时 archive 必须从可信原存档核实该次受保护合并、原 REPORT_RECHECK 的 probe 及 report_sha256（对 handoff 采用 delivery.encode）。仍核验签署、合并前原快照和同一实际合并，禁止用当前部署补造旧证据。 |
| main、retrospective、next | DevOps 主线构建、冒烟、回归的 main 含 role、sha、ref。SM 复盘 snapshot 另含 merge_sha。下一轮另取 start_approval、真实 d1_pass_ref 及当次起点 main_sha。复扫历史轮取当时原件，新派卡还要求已同步的 origin/main 与计划相符。末轮只返回 CLOSED。 |

交付卡最新完成 run 的 metadata 及独立 evidence 文件均沿用准备卡字段，sha 为本轮基线，reviewed_run_ref 为卡中 parent.run_ref，另带 stage 和 output。按上述六张卡的顺序，output 分别含 srs_ref，test_sha 与 revision，pr、head_sha 与 base_sha，同三项加 tested_sha、tested_tree 和 plan_sha256，最后两张均含同一 candidate。任一阶段缺独立证据时先核对原单、原运行和缺少的检查，再从同一入口复扫。
