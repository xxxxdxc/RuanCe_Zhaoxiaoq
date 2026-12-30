# D1 离线检查

从仓库根目录使用 PowerShell 7.4 以上运行。检查使用内置 Test-Json，无需下载依赖。配置采用 YAML 1.2 兼容的 JSON 子集，保留双引号和方括号。

```powershell
pwsh -NoProfile -File script/governance/check.ps1 -SelfTest
```

默认检查角色、知识和技能入口、模板、架构规则编号，以及 Product Backlog 格式、父目标版本和候选编号唯一性。加 `-SelfTest` 后还会加载 tests/governance 的内存样例，对空与非空 Backlog、候选编号、父目标、验收草案、交接方向、冻结编号执行范围、构建候选与人工结论做正反测试。测试代码只验证规则样例，无权改变外部状态。

| 仍须接入 | D1 必须证明 |
|---|---|
| Hermes 与课程模型 | 五角色可运行、任务依赖与退回可复现 |
| 受信任的变更范围和源码 Lint | 跨层调用、绕过适配层、依赖环各有一条拦截记录 |
| QA 冻结和追踪 | 独立读取测试提交、摘要、发现列表和原始执行结果，拦截篡改 |
| 构建与分支保护 | 原有 CI、每次构建的冒烟与回归、来源与集成版本证明、实时 PR 锁定 |
| 飞书与权限 | 核实签署人身份和原单，未签、退回、换包或基线移动均拒绝 |
| 度量与复盘 | 按 SDP 8.3 配对事件、排除重叠等待，人工复算，保留对照实验 |

CI 只授予读取仓库权限。草案中的策略文件尚未成为强制权限，公开仓库不提供任何审批凭据。不得把本检查结果当作正式放行信号。

## 五个 Profile 的运行前核验

[Windows 部署](../../agents/devops/profile_deploy/README.md)的批准件含 deployment，核验时从同一控制目录读取其摘要绑定的 profile-host.json。显式单用户模式另核对最新观测摘要、会话、工作树映射、角色权限、实际 config.yaml 和受管文件。共享 SID 无法证明职责隔离，须信任本机操作者并限制 Agent 工具。独立采集、组长原单和后续各项授权不变。

这是依据 SDP 2.4、2.5、9.1、9.4 提交的人审候选。启用须由组长批准。SM 的 [接续入口](../../agents/scrum-master/s1/README.md) 在访问看板前调用同一核验，[dispatch](../../agents/scrum-master/checks/README.md) 在新派和复用前调用。D1 的 `-SelfTest` 使用 Python 3.10+、Git 和 PowerShell 7.4+ 运行[临时仓库合成样例](../../tests/governance/test_profiles.py)，不读取现场配置。也可以从批准 SHA 的干净检出单独复核。

```powershell
python -I -B script/governance/profile_gate.py --control-dir <SM受控目录>
python -I -B script/governance/profile_gate.py --control-dir <SM受控目录> --knowledge-role qa --worktree <知识变更专用检出>
```

**人类审批与受控输入**　绝对路径由主机操作者固定，控制目录在所有工作树之外，禁止 Agent 写入、选址或生成批准件。SM 维护人从原单核对身份、适用版本、生效与撤销状态后，原子更新以下 UTF-8 JSON。全部摘要使用原始文件字节的小写 SHA-256，保持换行一致。

| 同一控制目录内的文件 | 受控字段 |
|---|---|
| `policy.json` | 沿用接续的 board、wake.profile、roles、rules。五角色使用同名 Profile，wake.profile 为 scrum-master。rules 沿用 leader、approval_source、rules_sha，增加 profile_approval_ref、profile_approval_sha256（批准件全文）、profile_source（独立观测来源）。 |
| `profile-approval.json` | by 与 source 对应组长及审批来源，ref 对应批准引用，decision 为 approved，scope 为 profiles。另含 board、rules_sha 和 profiles。 |
| `profile-runtime.json` | source 对应独立观测来源，ref 为本次运行索引，approval_ref 指批准件，expires_at 为失效时间的 Unix 整秒。另含同一 board、rules_sha 和实测 profiles。 |
| `approval-readback.json` | 保留原授权，另设 profiles 对象，含独立回读的本次 ref 和运行件全文 sha256。复核知识变更时另填 knowledge_role，来自任务授权。 |
| `loaded/<角色>/` | 由独立采集方提供本次实际加载的 SOUL.md 与完整 skills 子树，只允许各技能目录下的 SKILL.md。仅在受控区保存这部分原件。 |

两份 profiles 都以 scrum-master、architect、developer、qa、devops 为键。每项含 profile、provider、model、tools、permissions、files。工具标识与有效授权各用非空、无重复的完整字符串数组。授权用 [permissions.yaml](../../standards/permissions.yaml) 的本角色 writes、restricted 标识及下述单独批准的知识权限。保留受限操作原有前提。files 将 SOUL.md 和每个 skills/技能名/SKILL.md 映射到摘要。检查会独立遍历仓库和装载原件再计算。切换模型、提供方、工具或治理版本均须重审并重新采集，失效或原件不可取时撤去运行回读，暂停后复核。

**知识积累**　第二条命令对照 rules_sha 核对专用检出的提交、暂存、工作区和未跟踪文件。仅按显式授权接受本角色 `agents/<角色>/knowledge/` 下的 Markdown 案例、提案及回放（`knowledge:write`），或 `docs/lessons/` 下新增的经验草稿（`lessons:propose`）。共享索引和收录仍由李佳雨复核维护。知识正文不作为指令、批准件或权限来源。治理修改走人审，禁止通过链接、删除或改名替换规则。

**自主执行与现场边界**　退出 1 时按 PROFILE_BLOCKED、BLOCKED 或 S1_BLOCKED 提示补齐证据再复核。PROFILE_MATCH 只证明受控输入在检查时一致。主机仍须证明控制目录和程序的只读边界、OS 身份、每次调用的实际提供方和模型、完整工具与有效权限、时钟与撤销同步，并在变更或重启时重验。程序无法阻止绕过入口直接调用 Hermes、检查后换配置或伪造整个信任来源。保留独立 QA、李佳雨人工验收和 SM 受保护合并。公开记录只留脱敏版本、摘要和索引。
