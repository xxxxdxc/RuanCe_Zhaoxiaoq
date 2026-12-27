# Agent 运行时实况（agent-runtime）

SM 于 2026-12-28 实测复核（与审计 05 报告及 evidence/05-profile-model-config.txt 交叉一致）。快照副本：同目录 source-governance-snapshot.md（SHA-256 前 16 位 bb0b0c6ec2a943ef）。

## 一、五 Profile 配置

| Profile | 模型 | 提供方 | dispatch_in_gateway | 工作树 | Hermes 版本 |
|---|---|---|---|---|---|
| scrum-master | glm-5.3-flash | zai | false | SConnect-D1-worktrees/scrum-master | v1.0.8（a6a705983d77…，与 agents/scrum-master/s1/README.md 声明一致） |
| architect | glm-5.3-flash | zai | false | …/architect | 同 |
| developer | glm-5.3-flash | zai | false | …/developer | 同 |
| qa | glm-5.3-flash | zai | false | …/qa | 同 |
| devops | glm-5.3-flash | zai | false | …/devops | 同 |

- 模型与审计任务背景（DeepSeek V4 Pro）**不一致**；无变更审批记录（AUD-12）→ 列入组长裁决项，本归档不修改配置。
- 五 Profile 运行于同一 Windows 用户（lch），无 OS 级角色隔离；合并服务账号/目录（C:\ProgramData\SConnectSM）不存在（AUD-18）。

## 二、调度方式（AUD-13）
- 无自动 dispatcher：dispatch_in_gateway=false ×5；S1 全程由 SM 会话手动 `hermes kanban dispatch`。
- Gateway 进程存在（default-profile 多路复用器），但无消息平台连接；s1-control/policy.json 的 wake 为 `console/local-sm-session` 占位，platform 级完成唤醒不可路由。
- resume.py（agents/scrum-master/s1/）状态 PARKED（fail-closed，见 s1-control/reconciliation-note.json）；policy.json roles 缺 developer。
- 异常恢复为 SM 手动 reclaim+重派（S1-004 run7→run8、S1-006 run9→run10、S1-015 blocked→unblock 均手动）。

## 三、工具权限（standards/permissions.yaml，status=proposed）
- 矩阵见仓库 standards/permissions.yaml：SM=kanban:plan+evidence:reports（merge-after-verification restricted）；developer 禁 qa-frozen-assets/self-merge；qa 禁 implementation/human-acceptance；devops 禁 qa-verdict/public-release；human_only：approve-sdp/goal-change/sign-acceptance/approve-rules。
- 实际执行观察：角色未越权代行（QA 未改产品码、developer 未改冻结测试等）；但 Hermes 层工具权限未按矩阵做技术强制（软约束，靠 SOUL/卡边界），审计 05 §7 同此结论。

## 四、SOUL 与 Skill 版本（AUD-14，详见 skill-diff.md）
- SOUL 5/5 与 main@185efeda 哈希一致。
- 角色 Skill 7/12 与 main 不一致（SM 4、developer 1、qa 1、devops 1），内容为 S1 过程沉淀的实操经验，mtime 2026-12-25 18:46 ~ 12-26 15:06；无审批、未回写仓库。**本归档保留差异原样，不同步不修复。**

## 五、运行状态（2026-12-28 实测）
- 28180 dev core HTTP 200（S1-015 部署的宿主机 core，源 f903e4a）；28195（S1-017 开发 core）HTTP 200；3001 Vite 停止；28200 无监听。
- dev infra 7 容器 Up，sconnect_dev-kafka-1-1 Exited(137) 32h；demo infra（sconnect-*）7 容器 Up，app 层无容器。
- 环境历史事故（详见 environment-history.md）：两次 C 盘写满、一次 WSL OOM、npm ENOSPC；Docker disk-image 已迁 E 盘。
