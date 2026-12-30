# Windows 五角色部署与独立回读

供获批的单机维护窗口使用。入口是 [deploy.py](deploy.py)，默认 **audit 只读**。程序不创建账号、审批、看板、计划任务或凭据，不启动 Gateway，不发模型请求和消息。仅在独立观测阶段启动短生命周期的 Hermes Python 会话。须先暂停派单并取得组长授权。

沿用 [Profile 门禁](../../../script/governance/README.md)、[SM 接续](../../scrum-master/s1/README.md) 的同一个绝对 `--control-dir`，保持现有 policy、approval-readback、profile-approval、profile-runtime、loaded 及 reconcile-lock.sqlite 接口。角色固定为 scrum-master、architect、developer、qa、devops。每个同名目录只同步 SOUL.md 和该角色全部 skills/*/SKILL.md，含 Developer 的 architecture-lint。当前合计五份 SOUL 和十二份技能。

## 课程单机切换

1. 停派、停止相关 Gateway 和工人，保全旧映射、批准原件和配置。有已发布的回读时先用原模式 `withdraw`。保留原有五个 Profile、各自独立 Git 根、仓库外控制目录、空的 `profile.lock`、备份和观测目录。沿用下述工具版本与路径检查。
2. 对照[样例](profile-host.example.json)，在现有 `profile-host.json` 增加 `"identity_mode": "single-user"` 和五项 `role_permissions`。九项 identities 均填 `[System.Security.Principal.WindowsIdentity]::GetCurrent().User.Value` 的同一个实际值，已对齐的无需改。无需新用户、SCGrant 组或跨账号授权。缺省或 `dedicated` 沿用下节多账户要求，禁止附带 role_permissions。模式拼错、缺项、混用 SID 或当前身份不符都阻塞。
3. 维护人按执行端实际限制填写各角色非空、无重复的逻辑授权，逐项核对允许和拒绝的动作。样例只列 [permissions.yaml](../../../standards/permissions.yaml) 中的 writes。该清单由主机摘要锁定，独立与组长批准名单、仓库上限比对，不能证明 OS、GitHub 或看板的实际权限。工具清单、模型、提供方与装载原件仍由五次独立 Hermes 会话实测。不得用批准件填充实测值。
4. 按下文运行 `audit`，组长从真实原单核准新主机摘要和规则版本，维护人更新批准摘要并重跑 audit，确认 `identity_mode`、`approval`、`before_matches` 和各角色 `permission_match`。文件完全一致可省去安装，否则按下文演练、安装。在同一登录下依次 `observe`、`publish --run <观测号>`、运行 profile_gate。观测自动写入控制目录 `profile-observed.json`，只接受最近一次完成的运行件。门禁重读该摘要、outbox 原始运行件、主机映射、配置摘要和受管字节，派卡期间须保留这些文件。角色、工作区、配置或审批变化须撤回重验。使用自动交付时按原流程重打包内含门禁的 Reader 并更新其摘要。核对 Gateway 使用观测的 SM 目录和 Hermes 源码，复核绑定 policy 摘要的 Gateway 授权、启动和 D1，确认后才恢复唯一派卡入口。
5. 回退先停派并 `withdraw`，需要恢复受管文件时先在当前映射和有效批准下按原安装号 rollback，再还原旧配置。切回多账户须恢复原 SID、组和权限边界，重新批准、观测、发布并验证。旧映射若本来就无法通过，保持停派。禁止恢复过期回读直接启动。

**信任限制**　同一 SID 只代表受信任的本机操作者。leader 映射是本地保管职责，组长身份与撤销状态仍须在独立原单核实。主机文件、程序、控制目录和备份仍检查所有者及非受信用户权限，单用户允许当前用户、管理员与 SYSTEM 管理，备份不得向其他普通用户开放。用受控工具限制角色写入范围，禁止 Agent 写控制件、程序、原件或获取凭据。共享用户可改写全部本机材料，摘要能发现局部漂移，无法抵御同账户恶意重写或证明多方独立。不能信任该用户或约束工具时停派。本模式不适用于独立验收、GitHub 发布或合并服务的身份隔离。

## 通用环境

1. 使用 Windows 本机 NTFS、Git、PowerShell 7.4+、受控 Python 3.14 环境，安装 pywin32、psutil 和 Hermes 固定提交 `a6a705983d77be85fa50121eb5f7768f4f6c321d` 的依赖。Hermes 源目录及规则目录各用一个干净的独立检出，虚拟环境放在源码外。所有目录用本机绝对路径，禁止链接、联接、硬链接、嵌套、共享工作目录或可写搜索路径。检查父目录及程序、依赖、Git 配置、PATH、插件和自动加载项的 ACL，限制 Agent 的工具，防止替换这些文件。多账户模式另须从 OS 权限上禁止执行账号替换。使用明确的 Git 和 Python 安装，运行前清除 Git 重定向环境变量。仅用经维护人审查的 Profile，Hermes 初始化会读取本机配置、插件与上下文，可能写会话缓存。
2. 由获批维护人配置 [profile-host.json](profile-host.example.json) 和空的 `profile.lock`，放在控制目录。样例中全部路径、SID 及 Python 文件摘要都需替换。锁文件供安装、观测和发布读取。每个工作目录都必须是独立 Git 根。policy.roles 中登记的路径与映射一致，SM 仍由 wake.profile 指定。预建同名 Profile 和 config.yaml，按现场安全要求单独提供凭据，禁止把真实配置提交仓库。程序不改 config、会话、知识或私密文件。

## 仅多账户模式

删除样例中的 identity_mode 和 role_permissions，或只保留显式的 `"identity_mode": "dedicated"`。宿主映射由管理员或 SYSTEM 所有且仅他们可写。九个 SID 分属九个独立的本地普通用户。控制目录采用简单 DACL，关闭宽泛写继承，按表逐项核对所有者、修改权、父目录删除子项权限和新文件继承。管理员与 SYSTEM 是机器信任根。发布前用 `Get-Acl -LiteralPath $path | Format-List Owner,AccessToString` 检查，再从各角色账号验证越权读写会被拒绝。角色进程不得使用维护身份，由管理员保证调度期与维护期互斥。

| 身份 | 所有权和访问要求 |
| --- | --- |
| leader | 对照组长原单后独立签发 profile-approval.json，必须是该文件所有者和唯一普通写者，文件单独设置 ACL 后交付。核实人的身份、原单、适用期和撤销由维护人承担。 |
| publisher | SM 维护人，独写 control、policy、readback、SQLite、发布区。只读批准件、配置映射、观测区、受管角色原件。不能使用 Agent 服务账号。 |
| installer | 独写 profiles、各 Profile 根及受管文件。独占 backups，其他普通账号无文件读取权。其他操作人只需能确认该目录路径存在。 |
| observer | 独写 outbox，publisher 只读。对受管文件、config、目录和工作区只读。预建必要的 Hermes 缓存/日志子目录，隔离写权，禁止修改加载源。 |
| 五个角色 | 对自己的工作区按角色授权。对受管原件只读，运行状态用单独子目录。不能写控制目录、观测区、规则或程序。 |

**权限实测来源**　本部署适用于以本地组作为能力授权来源的主机。每个权限字符串对应 `SCGrant-` 加 UTF-8 SHA-256 小写前 16 位。audit 显示完整词表。必须由管理员将实际执行端的访问控制绑定到这些组，独立验证角色实际允许和拒绝的动作。观测通过 NetUserGetLocalGroups 读取角色 SID 对应用户的实际本地组（含间接成员），拒绝未映射的能力和额外用户组，仅允许普通 Users、Remote Desktop Users 作为基础组。再由门禁按 standards/permissions.yaml 限制并与批准列表全量比对。仅建立同名空组不能证明资源隔离。若主机未采用这种授权方式、仍有其他凭据授权路径或未完成实际权限复核，保持停派，不能据此认定 GitHub、看板或合并权限已验证。

## 盘点与人工批准

```powershell
$py = 'D:\SC\venv\Scripts\python.exe'
$control = 'D:\SC\control'
$tool = 'D:\SC\rules\agents\devops\profile_deploy\deploy.py'
& $py -I -B $tool --control-dir $control
```

先提供 policy 与受控主机映射。缺批准仍能输出本机差异和摘要，approval 为 blocked 并非零退出。files 数组依次为现场摘要（缺失为 null）、规则检出摘要。报告仅在主机查看。snapshot_missing_or_different 表示已固定回读件与批准字段的差异，runtime 为 unverified 时不能作为当前状态。audit 不发起新装载。额外技能保留并阻塞同步，维护人先在受控区完整保全，另走批准处置后再盘点。任何同名技能附件均阻塞。Hermes 的 .usage.json 和 .usage.json.lock 仅校验文件类型与 ACL，不作为技能，不被部署覆盖。

组长逐角色核对差异、全部 files、profile、provider、model、tools、permissions 及允许保全和替换的范围。在现有 profile-approval.json 顶层增加如下扩展。before_sha256 固定本次授权替换的现场文件与缺失目录，host_sha256 固定整份主机映射。两者取第一次 audit。expires_at 为 Unix 整秒，样例故意失效。install 必须明确为 true，且安装人还须输入整份批准件的摘要。禁止执行身份自行生成批准件或改为自动放行。

```json
{
  "deployment": {
    "host_sha256": "<audit.host_sha256>",
    "before_sha256": "<audit.before_sha256>",
    "expires_at": 0,
    "install": false
  }
}
```

policy.rules 的 profile_approval_sha256 由 SM 维护人从获批原件独立计算，使用原始字节 SHA-256 小写十六进制。profile_approval_ref、approval_source、leader、rules_sha、board 及独立的 profile_source 按既有协议设置。审批字段与字节不符、撤销或到期时不得继续。启动、D1 等其他授权仍由原负责方维护。所有 readback 写者须共用 reconcile-lock.sqlite 的 BEGIN IMMEDIATE，更新时保留其他来源字段。

## 操作顺序

以下按逻辑职责列出，只有多账户模式按表切换账号并核对 group_match。单用户按上节核对 permission_match。每次查看退出码，非零即保持停派。未明确操作时仅运行 audit。

1. **publisher** 暂停派单，核实无人绕过入口。撤去旧 profiles 回读，保留原件与其他授权。先由维护人按原流程提供合法的 approval-readback.json。withdraw 不依赖安装版本可用。

```powershell
& $py -I -B $tool --control-dir $control withdraw
```

2. **installer** 在有批准的维护窗口停掉相关 Gateway 和工人，确认工具、配置、备份空间及恢复计划。入口以 Windows 独占文件句柄串行化维护动作，另查 Hermes 和受控用户的 Python/uv 进程，进程信息不可取时停止。该检查不能阻止其他启动途径或捕获改名的进程。主机必须禁用自动拉起并限制其他进程启动。按最终 audit 再核对 before_matches 以及当前模式的权限匹配结果。rehearse 只在 installer 私有区按随机运行号保全原字节、生成候选副本、核对摘要、写 journal.json。install 会重新执行这些检查并使用新备份，不复用演练结果。

```powershell
& $py -I -B $tool --control-dir $control rehearse
# 人工核对通过后，输入已批准原件的完整摘要
$pin = (Get-FileHash -Algorithm SHA256 -LiteralPath "$control\profile-approval.json").Hash.ToLowerInvariant()
& $py -I -B $tool --control-dir $control install --confirm $pin
```

只替换发生变化的受管文件。保存 install 的 run 作为回滚号。保留原字节的备份文件名为角色相对路径的 SHA-256，可由 journal.before.files 核实内容。重复安装返回 unchanged。发布前保持停派，管理员配置本机 Hermes 的 model.provider、model.default、platform_toolsets.cli 及 skills.auto_load。后者必须逐个列出同角色的全部批准技能。例如 QA 用 `["independent-retest", "red-verification"]`。工具须包括 skill_view，禁用未受控的外部技能、动态工具代理、额外插件与回退路由。所有配置变化都需重新复核权限和批准范围。

3. **observer** 在停派状态运行，不接受外部 JSON 或调用方提供的装载件。记录返回的 run。

观测开始前和生成运行件前，五个 Git 工作树必须全部干净，含暂存、未暂存和未跟踪文件。探针仍在角色实际工作目录启动。Windows 子进程从系统 API 返回的 Windows 目录取盘符，只补入 SystemDrive，继续使用环境白名单和临时用户目录。若发现字面量 `%SystemDrive%` 目录或其他变更，保留原树并阻塞取证。不要添加忽略项、移动或删除缓存来让检查通过。详见[五树与联合复验记录](windows-stack-check.md)。

```powershell
& $py -I -B $tool --control-dir $control observe
```

[probe.py](probe.py) 通过固定的 Python、独立工作目录和 HERMES_HOME 各启动一次真实 Hermes AIAgent。用临时用户目录隔离观察员个人配置。通过运行时 provider 解析、agent.model/provider、agent.tools 和 valid_tool_names、真实会话号及进程号读取本次状态。随机挑战绑定每次子进程响应。核对 [固定版提示构建](https://github.com/NousResearch/hermes-agent/blob/a6a705983d77be85fa50121eb5f7768f4f6c321d/agent/system_prompt.py)、[技能装载](https://github.com/NousResearch/hermes-agent/blob/a6a705983d77be85fa50121eb5f7768f4f6c321d/agent/skill_commands.py) 的打开记录、实际正文、目录、完整可见列表和自动加载结果。原件按现场原始字节保全，仅在提示词比对时允许 CRLF 归一化及首尾空白。缺失、截断、来源不符、额外可用技能和配置回退阻塞取证。主进程逐个复读现场，比较字节及权限。五个角色通过后才在独立 outbox/<run> 写 profile-runtime.json 完成标志，最长有效十分钟。

**取证边界**　观测记录的是五个探针子进程新建的 CLI 会话实际装载的内容。共享用户没有独立的系统身份，不推断已运行的 Gateway、卡片或之后每一次推理使用了同样配置。现场须核对执行端同版解释器、同一 CLI 配置和身份权限、课程模型实际调用及工具可用性。若执行端改用不同平台、按账号覆盖工具/环境或不能确认一致，不能发布此结果作其证据。审批撤销、启动、重启、角色权限或版本变化立即撤回回读，重新取证。

4. **publisher** 独立核实观测来源和上述适用条件。发布时输入观测号，不得填写安装号。

```powershell
$observation = Read-Host '输入独立观测号'
& $py -I -B $tool --control-dir $control publish --run $observation
if ($LASTEXITCODE -ne 0) { throw '发布失败，保持停派' }
& $py -I -B D:\SC\rules\script\governance\profile_gate.py --control-dir $control
```

发布端重查观测目录与原件所有者、批准摘要、权限、时效及现场版本。使用 SM 的 SQLite 锁，在控制目录私有暂存区执行原门禁。撤回状态下先切换 loaded 和 runtime，最后原子替换 readback 的 profiles.ref 与 profiles.sha256，并再跑原门禁。保留其他顶层字段，不能继承旧 knowledge_role。旧装载件、旧运行件和核验副本留在 profile-<观测号>，按受控证据保留策略管理。重复使用观测号会阻塞。PROFILE_MATCH 不触发派卡、人工验收或合并。SM 仍按既有接续流程核验后续批准。

## 故障与回滚

- 缺字段、SID、受控文件、权限、装载能力或进程状态不确定时，保留现场并停止。受控区不得放在任何工作树内。遇到链接、技能附件或未批准的额外技能时不自动删除、覆盖或跟随。先由维护人单独归档并复核本地经验，重新批准。
- 写入中途失败会按备份逐一恢复，只删除本次新增且内容仍与部署版一致的文件，以及本次新建的空技能目录。保留所有备份。意外掉电时先查最近的 journal.json 和 done 标记。恢复前核对运行号、文件及批准件。在批准仍有效、版本未动的条件下，publisher 先 withdraw，installer 确认停机后执行下列命令。

```powershell
$installation = Read-Host '输入原安装号'
& $py -I -B $tool --control-dir $control rollback --run $installation --confirm $pin
if ($LASTEXITCODE -ne 0) { throw '回滚失败，保持停派' }
& $py -I -B $tool --control-dir $control
```

- 备份损坏、目标出现新修改、进程重启、审批过期或版本已变时，不覆盖现场。保持停派，保存受控日志及 journal，交组长复核原始备份、现有版本和新的恢复授权，由维护人在隔离目录核对后处理。回滚恢复受管字节，按受控父目录继承权限。上线前另做 ACL、缓存、服务状态检查及新取证。发布中断时先确认 profiles 已撤回并保留旧证据，再取新观测号。不可手填运行回读。
- 控制区、隔离备份、真实账号映射、会话和日志均不得提交仓库。命令只输出摘要、状态和索引。临时样例也不是许可证或审批。

## 隔离复验

```powershell
python -I -B -m unittest discover -s agents/devops/profile_deploy -v
pwsh -NoProfile -File script/governance/check.ps1 -SelfTest
python -B -m unittest discover -s agents/scrum-master/s1 -v
# 另在专用虚拟环境运行，指向干净的固定版 Hermes 源码
$env:SC_TEST_HERMES = 'D:\Isolated\hermes-agent'
& 'D:\Isolated\venv\Scripts\python.exe' -I -B -m unittest discover -s agents/devops/profile_deploy -v -k test_real_hermes
```

测试用临时仓库、合成批准件和离线本地模型配置。常规用例覆盖拒绝、故障和恢复，Windows 测试需 pywin32 和 psutil。未设 SC_TEST_HERMES 时，单用户 Windows 测试用当前令牌、临时私有目录、真实 ACL 和独占锁，替代进程清单与探针响应。接续用例启动五个独立 Python 子进程，以离线脚本替代 Hermes 加载器，实测工作目录、Profile 和挑战响应绑定。另跑 PowerShell 派卡门禁、内存看板重复复扫和 Gateway 离线绑定校验，不启动服务。指定隔离 Hermes 的两种模式联测启用实际五个子进程并走 profile_gate.preflight 和 SM verify_checkout，再删除自动加载配置中的一个技能验证拒绝。联测替代现场身份、ACL、进程清单及授权组查询，不操作课程账号或连接模型。缺依赖跳过的测试必须另跑后才能报告验证结果。
