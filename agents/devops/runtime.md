# DevOps 单机装载与交付

## 一次集成提交，五个 Profile

准备 PR 经审阅汇入 `setup/d1-foundation` 后，DevOps 在自己的授权宿主机从该分支选取一个完整集成 SHA，记录在下表。使用独立检出目录，确认 `git rev-parse HEAD` 与选定 SHA 一致且工作目录干净。全部角色从这份检出装载。配置发生变化时重新登记同一来源及其验证记录。

集成 SHA、检出目录、Hermes 版本与装载日期　待填写

| Profile | 仓库配置源 | 宿主机实际 Profile 目录、任务工作目录、隔离资源 | 装载核对结果 |
|---|---|---|---|
| scrum-master | [agents/scrum-master](../scrum-master/README.md) | 待填写 | 待填写 |
| architect | [agents/architect](../architect/README.md) | 待填写 | 待填写 |
| developer | [agents/developer](../developer/README.md) | 待填写 | 待填写 |
| qa | [agents/qa](../qa/README.md) | 待填写 | 待填写 |
| devops | [agents/devops](README.md) | 待填写 | 待填写 |

先根据本机 Hermes 版本核对 Profile 实际配置路径及重载方法。保留原配置副本，按映射同步 SOUL.md 和 skills，把同 SHA 的仓库资料作为知识入口。新会话回读角色、技能来源、知识目录与有效权限。公开 PR 使用相对路径或脱敏占位，本机映射和凭据留在受控配置。

## 共享 Hermes Kanban

| 填写项 | 本机配置及核验 |
|---|---|
| 一个准备看板的标识和五个 Profile 的映射 | 待填写 |
| 各角色读写边界、工作目录、端口和数据前缀 | 待填写 |
| 依赖解锁、退回重试和等待人工验收的演练记录 | 待填写 |
| 环境示例变量到本机配置的对应关系 | 待填写 |

参考[权限](../../standards/permissions.yaml)、[交接卡](../../templates/handoff/README.md)与[环境示例](hermes.env.example)。DevOps 配置看板与映射，Scrum Master 编排任务。装载核对完成后按批准范围演练。

## CI 与单机 Docker

| 环节 | 原有入口 | 本机或 CI 待填写 |
|---|---|---|
| 骨架 | [D1 CI](../../.github/workflows/d1-foundation.yml)、[离线检查](../../script/governance/README.md) | 触发条件、检查 SHA、成功与拒绝证据 |
| 产品 CI | [现有 CI](../../.github/workflows/ci.yml) | 集成版本、必需检查与证据 |
| 单机 Docker | [部署手册](../../doc/deployment.md)、[启动脚本](../../script/deploy/up.ps1)、[冒烟脚本](../../script/deploy/smoke.ps1)、[停止脚本](../../script/deploy/down.ps1) | Docker 和 Compose 版本、容量、端口、数据隔离、实际启动与恢复命令、冒烟和回归证据 |

先检查本机依赖、冲突和数据保留范围，再从部署手册选择命令并在 [部署记录](../../templates/sprint/deployment.md)填写实测结果。实际安装、CI 和容器检查均需独立证据。
