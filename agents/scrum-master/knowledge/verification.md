# Issue #7 本地验证

开发基线 `17d4ec9349525c6afbe432a483a5b118e4ac60ce`，来自 `origin/setup/d1-foundation`。本地分支 `feat/issue-7-scrum-master`。此记录仅涉及准备工作。

| 验证 | 结果 |
|---|---|
| 骨架命令 `pwsh -NoProfile -File script/governance/check.ps1 -SelfTest` | 通过布局、Backlog 及 17 个合成拒绝样例。 |
| 初始角色命令 `pwsh -NoProfile -File agents/scrum-master/checks/check.tests.ps1` | 实现前退出 1。首轮通过断言失败，原输出 `Expected [], got [planning rule pending]`。 |
| 实现后相同角色命令 | 退出 0。首轮、后续轮、设计、有效 RED 复现交接、正式 PR 和准备 PR 路由共 6 个合成通过样例。拒绝 23 个合成输入，覆盖复跑失败、正式授权缺失、上轮验证不一致、缺 RED、环境错误、复现测试提交不符、head/base 推进、换包、过期签署、身份与保护、冲突、评审未决、CI 待定/失败、QA 报告缺失/版本不符、缺人工验收和准备 PR 误指 main。 |
| CLI 与格式 | `check.ps1` 对首轮有效 JSON 返回 0，对缺候选的正式 PR 返回 1。14 个改动文件在授权范围内，61 个相对链接可解析，`git diff --check` 通过，新增文件行尾检查通过。 |

## 六项技能续作

沿用同一分支与基线。新增样例先执行 `pwsh -NoProfile -File agents/scrum-master/checks/check.tests.ps1`，退出 1，首个新增断言显示 `Assert-SmHandoff` 尚未实现。完成后同命令退出 0，13 个正例和 32 个拒绝例通过。覆盖设计无 RED、有效 RED 的开发交接、环境错误转交、重复派单复用及多重匹配拦截、同版阻塞恢复、人工签署缺失和版本漂移拒绝、复盘对照与下轮复查。骨架 17 个拒绝例仍通过。

保留根 README 原文，目录树逐项核对 57 个路径，改动文档的 174 个相对链接可解析，`git diff --check` 通过。

## 集成验证

- DevOps 需从同一集成提交装载五个 Profile，核对实际模型、权限、共享看板、单机调度、依赖解锁、异常恢复及通知回读。
- QA、Developer 和 Architect 需提供真实的冻结、复现、检查与独立评审。DevOps 需证明必需 CI、实际 checkout SHA、集成版本与产物、分支保护和版本锁。组长需确认正式起点、有效制度和独立授权身份。
- 人工验收负责人需验证专属 SM 对话入站原件的身份、访问、待验/退回/复验、版本变化后的失效与指标复算。组长需单独批准正式启动及对外发布。
