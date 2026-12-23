# 五个角色的安装与试运行

每个子目录是独立的配置源。维护人先审阅差异，将指定版本的 SOUL.md 与 skills 子目录同步到各自同名 Hermes Profile。保留运行环境原有私密配置，凭据在本机单独提供。新会话分别核对加载的角色、技能版本、模型标识和工具清单。实际启用状态以演练记录为准。

| Profile | 起步技能 | 人类职责 |
|---|---|---|
| [scrum-master](scrum-master/SOUL.md) | sprint-planning、merge-check | 组长审定制度、配置合并边界 |
| [architect](architect/SOUL.md) | requirements-design | 架构负责人维护契约及规则 |
| [developer](developer/SOUL.md) | tdd-development | 开发负责人接入编码检查 |
| [qa](qa/SOUL.md) | red-verification、independent-retest | QA 负责人维护独立判据 |
| [devops](devops/SOUL.md) | candidate-build | 交付负责人维护环境 |

D1 在同一项目看板建演练卡，分别分配 Profile 与独立工作目录、端口和数据前缀。验证依赖解锁、失败退回、恢复、等待人工结论及陈旧证据拒绝。禁止直接在正式 main 上演练合并。人工验收人独立于五个 Agent。

SOUL 与技能不形成安全隔离。权限须由宿主机、受控凭据、独立检查与分支保护实施。禁止把含私钥、记忆、会话或数据库的整个 Profile 提交到 Git。
