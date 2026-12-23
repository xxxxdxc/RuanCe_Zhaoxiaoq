# 知识入口与准备自检

[角色知识页与填写模板](knowledge/README.md)

知识入口　[宿主机准备](runtime.md)、[单机运行与恢复](knowledge/single-host-recovery.md)、[候选清单](../../templates/evidence/candidate.template.json)、[离线检查](../../script/governance/README.md)、[权限](../../standards/permissions.yaml)。

## 准备自检

本地工作树基于 `17d4ec9349525c6afbe432a483a5b118e4ac60ce`，检查日期为 2026-12-23（北京时间）。

| 检查 | 结果与证据 |
|---|---|
| 骨架与候选可追溯的正反例 | `pwsh -NoProfile -File script/governance/check.ps1 -SelfTest` 退出 0。骨架和合格内存样例通过，候选的 head、base、tested SHA、产物摘要或构建号不匹配时被拒绝。 |
| CI 检出校验的正反例 | 本地执行 [D1 CI](../../.github/workflows/d1-foundation.yml) 的同一校验步骤。事件 SHA 与当前 HEAD 一致时输出 SHA 和代码树，全零的错误 SHA 触发拒绝。GitHub Actions 实际运行待验证。 |
| Docker 配置与启动前提 | `docker compose -f script/deploy/compose.yml config --no-env-resolution --quiet` 退出 0。完整配置校验缺少渲染后的服务 env 文件。当前检出无 `script/xaccount`，Docker 引擎连接失败，启动与冒烟待验证。 |
| 同一集成提交装载五个 Profile 并读取同一看板 | 待 DevOps 在主机刷新远端、确认集成 SHA 和 Hermes 安装后逐角色核验。 |
| 混版、环境不就绪和重复调度阻塞 | 本地 CI 校验证明提交不匹配会报错。真实 Profile 混版及调度阻塞待 DevOps 在准备看板演练，Scrum Master 核对退回与恢复结果。 |

集成核验时逐角色补充实际版本、命令、预期与观察结果、缺项及责任人。首轮调度前由夏章程确认启动条件，由廖晨皓操作主机。
