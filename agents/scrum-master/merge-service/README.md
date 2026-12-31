# Windows Scrum Master 合并服务

交付给廖晨皓。服务固定处理课程仓库 **xxxxdxc/RuanCe_Zhaoxiaoq** 的正式 PR，目标分支固定为 `main`。**本版不能对 GitHub 执行真实合并。** 正式入口只允许 enable_merge=false，成功只表示 verified_dry_run。没有生产 PUT 路由、写令牌或个人账号后备。开发发布服务独立保管自己的 App 和授权。本版继承 PR #16 的 Windows 管道、证书与只读安装令牌，改用第 10 项对话 Reader。缺少第 10 项时拒绝，不回退到飞书验收表。对应 SDP 3.5、6.2、7.4。

## 准备与安装

1. 在批准的 Windows 主机核对 PowerShell 7.5 及以上版本、系统时间、GitHub 和只读取证来源的 HTTPS 连通性。登记经过审阅的发布提交和回滚版本。使用管理员控制的本地 NTFS 目录部署该提交的完整仓库快照。离线门槛还需要仓库的规则、schema 和布局文件。
2. 创建两个独立、非管理员的 Windows 账户。服务账户具备批处理登录权，由 Windows 任务计划程序启动。独立 SM 调用账户是唯一管道客户端。其余 Hermes 角色继续使用各自账号。配置使用系统解析所得 SID，禁止复用共享登录或凭据。管理员按站点策略关闭服务账户的交互与远程登录。证书由服务账户的 Windows 用户配置文件提供。
3. 建议使用 `C:\ProgramData\SConnectSM\app` 保存快照，`config` 保存实际 JSON，`state` 保存审计和待核对记录。用文件夹高级安全设置关闭继承，删除普通用户、Hermes 角色和宽泛组的 ACL。管理员及 SYSTEM 管理这三个目录，服务账户对 app 和 config 仅有读取执行权限，对 state 有修改权限。客户端只需读取部署副本的 app，或拥有单独的只读客户端快照。逐层检查父目录可写权限、继承、重解析点与目录所有者。日志及配置留在受控目录。
4. 由获授权人员按站点凭据流程，把与专用 GitHub App 公钥相配的签名密钥放入服务账户的 `CurrentUser\My` Windows CNG 证书，使用不可导出、用户级 RSA 密钥，至少 2048 位。若 App 的私钥需要转换为证书容器，使用批准的受控凭据引入流程，并确认引入材料的清理和签名权限。不导入 Development 的密钥。核对普通账户、SM 调用账户和其余角色无法打开签名密钥。禁用该进程的转录与敏感内容采集，由管理员限制调试、转储和备份读取。JSON 仅登记证书指纹，不写令牌。
5. 按下一节准备 Reader。从 [占位配置](config.example.json) 在 config 内建立实际 JSON。由组长与 DevOps 核对 App ID、slug、安装 ID、仓库 ID、Architect GitHub 数字 ID、QA 身份及李佳雨对话身份。保持 `enable_merge: false`。证书和身份一项缺失就暂停安装或核验。
6. 任务计划程序中创建 `SConnect SM Merge`，用户选择专用服务账户，选择无论用户是否登录都运行，保持最高权限关闭。由管理员通过任务计划程序的安全界面完成账户登录配置，确认批处理会话能读取自己的证书。操作程序填已安装的 `pwsh.exe` 绝对路径。参数填 `-NoLogo -NoProfile -NonInteractive -File "<app>\agents\scrum-master\merge-service\Start-SmMergeService.ps1" -ConfigPath "<config>\service.json"`。设置禁止并发实例、取消默认的固定运行时限，并按批准的主机运行窗口配置触发器。首次手动启动，检查状态与审计中的 `started`。

## 配置和取证

1. 由管理员在完整、不可被 Agent 改写的联合检出安装 Python 3.11+ x64、psutil、pywin32、含 distlib 的 pip、Git 和 PowerShell 7.5+。在管理员控制的目录按 [Reader](../evidence-reader/README.md) 和第 10 项 dialogue.md 准备 control、四棵树、独立采集与对话服务。验收人、对话服务、SM 服务和 SM 客户端分配独立 SID。给予 SM 服务读取 Reader 所需原件、只读库存、对话及 QA 进程证据的最小权限。不能满足时停用。若目录不存在、工具摘要不匹配或证据只允许发布服务读取，禁止通过复制旧快照放行。
2. 服务配置中的 github 整个对象须与打包的 Reader 配置相同，按独立登记填写数字 ID。repo_id、developer_id 与第 11 项一致，actor_id、architect_id、developer_id 各不相同，SM 的 App ID、安装 ID、bot、私钥均与 Development 隔离。核对每个检查的实际 workflow、rules_version、association 与 checkout，示例的关联方式不能用作证据。app_slug 对应 actor 的 [bot] 前缀。服务复核安装的仓库、账号、bot 数字 ID、未暂停、权限及单仓范围。当前只接受 Metadata、Contents、Pull requests、Checks、Administration 五项 read，拒绝安装权限过宽。服务签名只用于申请短期只读安装令牌，令牌经匿名 stdin 进入一次性子进程，不置入 argv、环境或审计。Reader 另用其独立只读身份。实际 API 不返回完整范围时拒绝。
3. 配置中 python、pwsh 使用受保护的绝对路径，分别把 'sha256:' 加 Get-FileHash 小写 SHA256 登记在相应字段。rules_sha 为制度完整提交，acceptance_reviewer、qa_reviewer 分别与 reviewer_ref、qa_ref 相同。为 Reader 和服务同时登记下述 guard，重新打包并独立核准 Reader 的 exe 路径和摘要，在既有 policy.delivery 和服务 delivery 同步配置。主机只读 CLI 始终用 Reader 指定的课程机器人核对组长启动、D1、合并等决定。验收通过、撤回、退回从 Windows 对话原件读取。
4. 受控核验只读查询如下。保留脱敏结果、读取时间、GitHub 身份及可见性、主线 SHA、当前与历史规则和生效差异，交组长按 SDP 9.4 复审。不得把服务账户登录为个人账号取证。以下命令仅用于独立管理员取证，服务不执行 gh。

~~~powershell
$r = 'repos/xxxxdxc/RuanCe_Zhaoxiaoq'
gh pr view 16 --repo xxxxdxc/RuanCe_Zhaoxiaoq --json state,headRefOid,reviewDecision,mergeable
gh api "$r/branches/main" --jq .commit.sha
gh api "$r/rules/branches/main?per_page=100"
gh api "$r/branches/main/protection"
gh api "$r/rulesets/30403140"
gh api "$r/rulesets/30403140/history?per_page=100" --jq '.[0].version_id'
gh api "$r/rulesets/30403140/history/64943386" --jq '.state'
~~~

### 规则分层与阻塞

本次只读观察到 30403140 更新于 2026-12-28T22:00:35.404+08:00，历史版本 64943386。上一份 Reader 固定的 07:07:58.416Z 已过期。现场为个人仓库，普通合并允许，自动合并、合并后删分支关闭。适用规则和版本原件包含删除、非快进、PR、必需检查四类，质量规则 bypass_actors 为空，读取者 current_user_can_bypass 为 never。PR 仍只准 merge，需一次批准、清除过期审批、最后推送另人批准、处理讨论和无归属变更额外批准。四个严格检查均为 GitHub Actions 15368。**经典保护 404 且未见独占更新限制，当前拒绝。** 未取得新版本的人审批准和主机独占证明。配置例中的 pending 及数字零有意阻断启动。

- 质量规则要求固定来源、active、仅 main、无例外。严格比较适用项、详情、最新历史版本 state、版本号、带时区更新时间和语义摘要。摘要按 delivery.digest(delivery.encode(...))，以类型为键，检查按名称映射 integration_id，详见 protection.check_ruleset。未知、不完整、重复、旁路、历史不可读、超过单页、权限不足均拒绝。独立公开诊断只给事实，缺批准不能放行。
- 按独立复核结果在受控配置登记 github.guard 的 ref、decision、approved_at、version_id、updated_at、semantics_sha256 和 writer。由独立批准端将同一 guard 对象以 UTF-8 发布到 control\main-guard.json，只允许该端修改，SM 只读。撤销时马上暂停调度并把原件 decision 改为 revoked 或隔离原件，保留历史。规则重发即使内容不变也要新版本、新批准、重新打包、轮换摘要、重核全部证据和逐次授权。不要只换时间或自动批准。approved_at 是带时区的批准时间，不能早于任何受控规则的更新时间。pre-merge.json 的 policy_ref 必须与批准原件一致，锁的开始时间和逐次授权时间不得早于新批准。
- 仓库独占还要核实经典保护强制管理员、无绕过、唯一 SM App 限制及全部质量门槛，或独立、单独批准的写入限制。后一种模拟配置把 writer 填成 {"id":601,"version_id":89,"updated_at":"2026-12-28T07:07:58.416Z"}，数字仅示例。该独立规则集仅能有 update 并禁 fetch-and-merge。按 [GitHub update 规则](https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-rulesets/available-rules-for-rulesets#restrict-updates)，允许主体在接口中使用 bypass_actors 表示。该独立 ACL 只接受唯一 SM Integration 的 pull_request 模式，拒绝 always、exempt、其他主体或混入质量规则。30403140 上任何例外均拒绝。不能独立证明此限制、站点不允许这种授权表示或账户没有所需能力时保留禁用，提交组长处理。此处没有调整保护的命令。
- [GitHub 普通合并](https://docs.github.com/en/rest/pulls/pulls#merge-a-pull-request)仅支持预期 head 条件。现场需独立证明 SM 主机、App 及签名权限无并行副本、旧令牌和其他写入路径，管理变更须在停机窗口。保留独占授权端 writer.json 的 installation_id、exclusive、expected_head、base、start、expires 和 authorization_ref，绑定当前候选与逐次批准。单机互斥、租约声明或一次 main 查询均不能代替仓库侧限制。无法锁住基线就拒绝。

## 调用、核对与回滚

客户端固定本机管道 SConnect.SM.Merge.v1，核对服务端所有者。服务只允许指定 SID、首实例、单连接，排除远程客户端。以下示例从独立登记的候选对象 $c 取六个字段。调用者不能指定规则、目标、授权人、Reader 路径、回环端口或写模式。

~~~powershell
$src = 'C:\ProgramData\SConnectSM\app\agents\scrum-master\merge-service'
pwsh -NoProfile -File "$src\Invoke-SmMerge.ps1" -ServiceSid $serviceSid -Pr $c.pr -HeadSha $c.head_sha -BaseSha $c.base_sha -TestedSha $c.tested_sha -BuildId $c.build_id -ArtifactHash $c.artifact_hash
~~~

从 build_id 确认轮次，核对 dialogue-current.json 与候选。使用 delivery.verify 临时 nonce 回读 report、acceptance、merge。受信 Reader 必须返回最新对话原件摘要、QA 与构建实证、当前逐次授权、保护、CI 和锁证明。CI 行按名称升序。重新验证 source.json 中的 test_sha 和追加证据 tip、冻结、RED、GREEN、重构和架构检查。服务以独立身份再次核对 PR、最新 Architect 审批、讨论、CI、tested 树与基线，重复 Reader 回读并比对撤销、当前租约、头与主线。90 秒快照上限内还需保留 15 秒执行余量。证据变化时重新走 QA、人工验收和授权。不能证明远程记录在最后一次读取与提交间绝对无变化，实机须另行验证串行控制。

按 ID 查 state\audit.jsonl。reconciliation_required、失败、超时或中断应先停调度。回环测试在 attempts.sqlite 以事务互斥并持久化候选、原授权摘要、树、来源、证据索引，随后只发一次锁头普通 merge。重试只查原 PR、merged_by、主线、来源分支、双亲顺序和树。拒绝或不确定时保留未决记录并阻塞其他候选，不自动重发或清表。由 SM 与 DevOps 核实原件并另行批准恢复，禁止把模拟库用于现场。来源分支始终保留。主线可达、构建、冒烟、回归仍须由独立采集端提供 merge-receipt.json 和 DevOps 三组同 SHA 日志，由 Reader 与 delivery.close 核验。服务不代填验收、主线验证、看板或对外发布。

停机时先停止接收新请求，核对在途记录后用管理员任务计划程序禁用并停止 SConnect SM Merge。紧急情况先挂起安装并撤回凭据，再核对 GitHub 实况。保留配置、审计、数据库、审批及撤销历史。回滚只恢复上一份已批准且禁写的程序、配置与对应 Reader，重核 ACL、摘要并重新隔离验证。旧 #16 不支持当前规则和对话时保持停机，不切个人账户。

## Windows 隔离复验

仓库根运行，使用真实 exe，PATH 首位为对应 Python 和 pwsh。联合测试需第 10 项对话提交及 pywin32。第 11 项测试另需 cryptography。独立分支会明确跳过两个对话联测，部署不允许以此代替联合测试。

~~~powershell
pwsh -NoProfile -File agents/scrum-master/merge-service/merge.tests.ps1
python -B -m unittest discover -s agents/scrum-master/merge-service -v
python -B -m unittest discover -s agents/scrum-master/evidence-reader -v
pwsh -NoProfile -File script/governance/check.ps1 -SelfTest
~~~

三方复验只在新建的临时 Git 副本执行。先只读审查并固定三个版本，排除用户全局 hook 和签名。每步错误立即停止。脚本中的临时提交无推送步骤。

~~~powershell
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
$tmp = Join-Path $env:TEMP ("sm93-" + [guid]::NewGuid().ToString('N'))
$merge = git rev-parse xxxxdxc/sconnect-merge-93
$publisher = git rev-parse xxxxdxc/sconnect-publisher-92
git clone --no-checkout --shared . $tmp
Push-Location $tmp
try {
    git switch --detach 2110ad5cafa8c73e18c341b107addc1334f544fc
    foreach ($rev in $merge,$publisher) {
        git -c user.name=fixture -c user.email=fixture@example.invalid merge --no-ff --no-edit $rev
    }
    python -B -m unittest discover -s agents/developer/publisher -v
    python -B -m unittest discover -s agents/scrum-master/merge-service -v
    python -B -m unittest discover -s agents/scrum-master/evidence-reader -v
    pwsh -NoProfile -File agents/scrum-master/merge-service/merge.tests.ps1
} finally { Pop-Location }
~~~

仅联测进程内允许 fixture 身份使用 127.0.0.1 的 HTTP PUT。GitHub、审批来源、服务及用户身份均为模拟。使用一次性 Windows 管道、打包 Reader、合成 QA 服务和临时本地 Git 执行普通合并。实机仍需验证跨账户和远程管道拒绝、ACL、证书、令牌、仅 SM 写入、禁止旁路、撤销时序、GitHub 真实接口与 CI、正式 QA 部署、任务重启和恢复。没有实际合并或安装授权。
