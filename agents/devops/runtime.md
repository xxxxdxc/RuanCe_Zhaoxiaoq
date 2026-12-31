# DevOps 单机装载与交付

独立 Scrum Master 合并服务的部署、停机及现场验收见 [Windows 合并服务手册](../scrum-master/merge-service/README.md)。

## 执行主机预检

2026-12-23 北京时间，在廖晨皓的 Windows 检出环境进行只读预检。主机执行 `git fetch origin` 成功，确认准备改动基于 `origin/setup/d1-foundation` 的 `17d4ec9349525c6afbe432a483a5b118e4ac60ce`。正式集成 SHA 待准备 PR 合入后登记。

| 项目 | 预检结果 |
|---|---|
| 系统与资源 | Windows NT 10.0.26300.0，当前进程可见 16 个逻辑处理器，.NET 报告可用内存上限约 15.2 GiB。系统卷剩余约 7.5 GiB，仓库所在卷约 24.4 GiB。构建前复查 Docker 数据盘及镜像、日志、备份的空间。 |
| 电源与时段 | 电源计划在接电时未设置自动睡眠，电池供电时为 30 分钟。正式运行前复查接电状态并与夏章程确认北京时间运行窗口和暂停条件。 |
| 工具链 | PowerShell 7.7.0、Git 2.51.0.windows.1、Node.js 22.19.0、npm 10.9.3。当前会话能找到 Bash、Java、Maven、pnpm 和 Python 入口。产品构建版本以 [CI](../../.github/workflows/ci.yml) 和仓库构建配置为准，正式构建前复核。 |
| Docker 与 WSL | Docker CLI 29.8.0、Compose v5.5.1。主机 PowerShell 执行 `docker info --format '{{.ServerVersion}}'` 返回 29.8.0，确认引擎可达。`wsl --status` 显示默认发行版 Ubuntu、默认版本 2。Compose 静态结构检查通过，完整配置待初始化和渲染后检查。容器启动、冒烟、备份和恢复均待复核。 |
| 网络与端口 | 主机已成功拉取 GitHub 更新。预检会话的端口监听枚举被拒。启动前由主机操作者核对 [部署端口表](../../script/deploy/deploy.env) 中的 24 项 `C_*PORT`、实际容器网络和 Hermes 配置。 |
| Hermes 与课程模型 | 主机 PowerShell 已验证 Windows 原生 Hermes Agent v1.0.8（stable，`a6a705983d77`），Git 安装位于 `%LOCALAPPDATA%/hermes/hermes-agent`，内置 Python 3.14.9。Profile 列表仅有 `default`，其 Gateway 显示运行中，Kanban 帮助可用。课程模型调用、五个角色装载和共享看板待核验。课程模型和项目凭据在夏章程确认授权后由获授权人员写入本机配置。 |

## 一次集成提交，五个 Profile

准备 PR 经审阅汇入 `setup/d1-foundation` 后，DevOps 在自己的授权宿主机从该分支选取一个完整集成 SHA，记录在下表。使用独立检出目录，确认 `git rev-parse HEAD` 与选定 SHA 一致且工作目录干净。全部角色从这份检出装载。配置发生变化时重新登记同一来源及其验证记录。

批准的集成 SHA、实际检出、Hermes 版本与装载时间在首次主机核验时登记。基线分开记录：

| 提交 | 用途 |
|---|---|
| `27332bc391498df2d541cd9a2d7101401ee19ef0` | 4.4.1 原版回归参照 |
| `d7691757bda68d0fe93fe6f47223e1297e90e830` | SDP 指定的产品起点，包含 Bus 5 展示 |
| `2c9cf9ddca47a76f2509ef2487b60ee3a0e7e432` | D1 初始骨架 |

| Profile | 仓库配置源 | 宿主机实际 Profile 目录、任务工作目录、隔离资源 | 装载核对结果 |
|---|---|---|---|
| scrum-master | [agents/scrum-master](../scrum-master/README.md) | 同名 Profile，独立 `SCONNECT_SCRUM_MASTER_WORKDIR` | 待主机装载 |
| architect | [agents/architect](../architect/README.md) | 同名 Profile，独立 `SCONNECT_ARCHITECT_WORKDIR` | 待主机装载 |
| developer | [agents/developer](../developer/README.md) | 同名 Profile，独立 `SCONNECT_DEVELOPER_WORKDIR` | 待主机装载 |
| qa | [agents/qa](../qa/README.md) | 同名 Profile，独立 `SCONNECT_QA_WORKDIR` | 待主机装载 |
| devops | [agents/devops](README.md) | 同名 Profile，独立 `SCONNECT_DEVOPS_WORKDIR` | 待主机装载 |

先根据本机 Hermes 版本核对 Profile 实际配置路径及重载方法。保留原配置副本，按映射同步 SOUL.md 和 skills，把同 SHA 的仓库资料作为知识入口。使用独立 Git Worktree 承接任务，用 `git worktree list --porcelain` 核对路径和任务分支，保持集成检出干净。分别开启新会话回读角色、技能来源、知识目录和有效权限。主机记录逐角色填写实际来源 SHA、工具权限、自检结论、缺项和预计补齐时间。公开 PR 使用相对路径或脱敏占位，本机映射和凭据留在受控配置。

## 共享 Hermes Kanban

| 填写项 | 本机配置及核验 |
|---|---|
| 一个准备看板的标识和五个 Profile 的映射 | 在唯一正式执行主机绑定 `SCONNECT_HERMES_KANBAN_ID`。核验期间关闭自动派单，逐角色回读看板和身份。实际标识待核验。 |
| 各角色读写边界、工作目录、端口和数据前缀 | 每个 Profile 使用独立 Worktree、日志目录和数据前缀，申请额外监听端口时在主机登记。逐一核对宿主机权限和看板授权。 |
| 依赖解锁、退回重试和等待人工验收的演练记录 | 经授权后用演练卡分别验证三类状态，记录卡片、执行角色、输入版本和观察结果。目前待运行。 |
| 环境示例变量到本机配置的对应关系 | 按 [环境示例](hermes.env.example) 逐项映射实际值，装载后回读。示例是登记清单，具体配置入口按本机 Hermes 版本确认。 |

参考[权限](../../standards/permissions.yaml)、[交接卡](../../templates/handoff/README.md)与[环境示例](hermes.env.example)。DevOps 配置看板与映射，Scrum Master 编排任务。装载核对完成后按批准范围演练。

停机前先暂停派单，登记卡片状态、运行号、已执行动作、任务提交、已有构建和日志索引，再停相关执行进程。恢复时保持派单暂停，依次确认集成 SHA、Docker 与 Hermes 状态、看板卡片、远端提交和构建记录。仍在运行或已有产物的卡沿用原记录，状态或版本不一致时保留证据并交 Scrum Master 处理。获授权后从尚未执行的步骤恢复。

## CI 与单机 Docker

| 环节 | 原有入口 | 本机或 CI 待填写 |
|---|---|---|
| 骨架 | [D1 CI](../../.github/workflows/d1-foundation.yml)、[离线检查](../../script/governance/README.md) | push 和 pull_request 时检查实际检出 SHA、待测代码树并运行离线自测。归档工作流运行号、SHA 和检查结果。GitHub 运行证据待采集。 |
| 产品 CI | [现有 CI](../../.github/workflows/ci.yml) | 核对 shell、Java、PowerShell 检查及适用的架构与冻结资产检查。把实际受测 SHA、规则版本、构建号和产物摘要绑定到候选。 |
| 仓库权限与通知 | [权限草案](../../standards/permissions.yaml)、[人工验收](../../templates/acceptance/README.md) | 与夏章程核对实际分支保护、必需检查、写入范围、通知失败处理和验收原单读取权限。缺证据、无法读取验收或换包时阻塞交接。实际授权待核对。 |
| 单机 Docker | [部署手册](../../doc/deployment.md)、[运行和恢复知识页](knowledge/single-host-recovery.md) | 核对 Docker 引擎、端口、数据隔离和构建来源，再记录启动、冒烟、QA 回归、日志及恢复结果。上一可用版本由实测通过的提交和镜像摘要标识，目前未确认。 |

先检查本机依赖、冲突和数据保留范围，再从部署手册选择命令并在 [部署记录](../../templates/sprint/deployment.md)填写实测结果。除启动冒烟外，与 QA 分别登记角色与鉴权、标准算例、Bus 5 以及失败或跳过的项目。独立复验交付时提供匹配的提交、构建号、镜像或产物摘要、脱敏启动步骤和复验命令。
