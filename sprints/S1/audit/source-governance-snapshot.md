# S1 整改前治理快照（SM 独立复核，2026-12-28）
对齐审计 S1-audit-20261227-221909 的 AUD-12/13/14/17，全部为本机实测：

## 模型/提供方（AUD-12，已证实）
五 Profile（scrum-master/architect/developer/qa/devops）config.yaml 均为 model.default=glm-5.3-flash, provider=zai；与审计任务背景 DeepSeek V4 Pro 不一致，无变更审批记录。→ 组长裁决项。

## 调度（AUD-13，已证实）
五 Profile dispatch_in_gateway=false；s1-control wake=console/local-sm-session 占位；resume.py PARKED；policy.json roles 缺 developer；S1 全程 SM 手动 dispatch。

## Skills（AUD-14，已证实）
SOUL 5/5 与 main@185efed 一致；角色 Skill 7/12 DIFF（内容均为 S1 过程中沉淀的实操经验段落，非权限变更）：
- sm/sprint-planning +2 行（接续预检，mtime 12-25 18:46）
- sm/task-dispatch +2 行（kanban_list/workspace 实操，12-26 00:12）
- sm/merge-check +1 行（12-26 01:02）
- sm/blocker-resolution +1 行（超时排查要点，12-26 15:06）
- developer/tdd-development +5 行（run.sh java 登记要点，12-26 00:42）
- qa/independent-retest +9 行（S1-016 MSYS 执行要点，12-26 14:44）
- devops/candidate-build +22 行（S1-015 事故/资源/CSV 教训，12-26 14:19）
处置：保留现况不改（组长裁决吸收回仓库或回退 Profile）；本快照即差异证据。

## 运行实况（对齐 AUD-01/17）
- 28180 dev core：HTTP 200 在跑；28195（S1-017 开发分支 core）：HTTP 200 在跑（非候选）；3001 Vite：停止；28200：无监听。
- dev infra 7 容器 Up 但 sconnect_dev-kafka-1-1 Exited(137) 32h；demo infra（sconnect-*）7 容器 Up。
- 历史两次 C 盘写满 + WSL OOM；Docker disk-image 已迁 E 盘（余 217G）。
