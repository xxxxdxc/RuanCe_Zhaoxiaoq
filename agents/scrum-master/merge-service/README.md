# Windows Scrum Master 合并服务

交付给廖晨皓。服务固定处理课程仓库 **xxxxdxc/RuanCe_Zhaoxiaoq** 的正式 PR，目标分支固定为 `main`。默认只核验，成功返回 `verified_dry_run`。签名、GitHub 安装令牌和证据回读均在服务进程内。合并授权以 SDP 6.2 和 7.4 为准。

## 准备与安装

1. 在批准的 Windows 主机核对 PowerShell 7.5 及以上版本、系统时间、GitHub 和受控证据服务的 HTTPS 连通性。登记经过审阅的发布提交和回滚版本。使用管理员控制的本地 NTFS 目录部署该提交的完整仓库快照。离线门槛还需要仓库的规则、schema 和布局文件。
2. 创建两个独立、非管理员的 Windows 账户。服务账户具备批处理登录权，由 Windows 任务计划程序启动。独立 SM 调用账户是唯一管道客户端。其余 Hermes 角色继续使用各自账号。配置使用系统解析所得 SID，禁止复用共享登录或凭据。管理员按站点策略关闭服务账户的交互与远程登录。证书由服务账户的 Windows 用户配置文件提供。
3. 建议使用 `C:\ProgramData\SConnectSM\app` 保存快照，`config` 保存实际 JSON，`state` 保存审计和待核对记录。用文件夹高级安全设置关闭继承，删除普通用户、Hermes 角色和宽泛组的 ACL。管理员及 SYSTEM 管理这三个目录，服务账户对 app 和 config 仅有读取执行权限，对 state 有修改权限。客户端只需读取部署副本的 app，或拥有单独的只读客户端快照。逐层检查父目录可写权限、继承、重解析点与目录所有者。日志及配置留在受控目录。
4. 由获授权人员按站点凭据流程，把与专用 GitHub App 公钥相配的签名密钥放入服务账户的 `CurrentUser\My` Windows CNG 证书，使用不可导出、用户级 RSA 密钥，至少 2048 位。若 App 的私钥需要转换为证书容器，使用批准的受控凭据引入流程，并确认引入材料的清理和签名权限。另配置证据服务的 mTLS 客户端证书。核对普通账户、SM 调用账户和其余角色无法打开签名密钥。禁用该进程的转录与敏感内容采集，由管理员限制调试、转储和备份读取。JSON 只登记证书指纹及批准的服务地址。
5. 从 [占位配置](config.example.json) 在 config 内建立实际 JSON。由组长与 DevOps 核对 App ID、slug、安装 ID、仓库 ID、Architect GitHub 数字 ID、QA 身份及李佳雨飞书签署身份。保持 `enable_merge: false`。证书和身份一项缺失就暂停安装或核验。
6. 任务计划程序中创建 `SConnect SM Merge`，用户选择专用服务账户，选择无论用户是否登录都运行，保持最高权限关闭。由管理员通过任务计划程序的安全界面完成账户登录配置，确认批处理会话能读取自己的证书。操作程序填已安装的 `pwsh.exe` 绝对路径。参数填 `-NoLogo -NoProfile -NonInteractive -File "<app>\agents\scrum-master\merge-service\Start-SmMergeService.ps1" -ConfigPath "<config>\service.json"`。设置禁止并发实例、取消默认的固定运行时限，并按批准的主机运行窗口配置触发器。首次手动启动，检查状态与审计中的 `started`。

## GitHub 最小权限和基线串行条件

App 安装限定为选中的唯一课程仓库。App 授权包括 Metadata 读、Administration 读、Checks 读、Pull requests 读和 Contents 写。核验令牌只申请读，只有开启真实合并且核验成功才另发 Contents 写与 Metadata 读的令牌。服务复核安装和令牌仓库范围、权限及有效期。

当前实现只接受可完整回读的经典分支保护。需要管理员也受规则约束、严格的必需检查及每项来源 App、过期审批作废、最后推送另人批准、会话已解决、只允许该 App 写受保护分支，并启用 PR 合并提交。需要关闭自动合并、禁用强推与删除、排除适用 ruleset 和合并队列，所有 PR 绕过名单为空。仓库套餐、所有者类型或实际权限无法提供这些条件时保持关闭。

GitHub PR 合并接口检查预期 head。基线一致性依赖主机和仓库共同满足独占写入。现场须证明专用 App 在该仓库的写能力只由这份服务控制、只在一台主机运行、没有历史或其他凭据写入路径、没有并行服务、管理员临时改规则有受控停机窗口。受控证据服务须对当前请求回读这份授权。Windows 原生命名管道使用首实例限制、单实例串行和远程拒绝。服务在发出合并前重读保护、PR 和 main，并在合并后回读双亲与集成树。现场独占性无法确认时继续禁用真实合并。若仓库目前无法提供条件，交组长和 DevOps 记录阻塞。

## 受控证据接口

部署仍需接入组长批准的 mTLS HTTPS 证据服务。该服务应安装在独立受控环境，直接使用只读授权回读 DevOps 构建/产物、QA 原始报告和李佳雨飞书原单，以及团队身份与主机独占授权登记。候选分支、调用账户和普通 Agent 必须无法修改证据服务及其批准规则。每次 POST 接收与管道相同的候选标识，应实时取得最新有效记录、处理撤回和替代、校验来源与 signer，校验实际产物摘要、必选 AC、冻结与 RED、QA 缺陷状态、集成树及规则版本。任何失败用非 2xx 返回。

响应使用 [SM merge 离线快照字段](../checks/README.md)。另需以下字段，由证据适配服务从实际来源核对后填入。服务会本地再次交叉检查 GitHub PR、保护、审批、会话、测试与集成提交及必需检查。GitHub check ID 需与真正运行、实际 checkout SHA、适用工作流和规则版本关联，单靠检查名或 PR 提供的描述无法建立该关联。

| 扩展字段 | 要求 |
|---|---|
| `observed_at` | 本次回读结束的 ISO 8601 时间，服务最多接受 90 秒前的回读 |
| `qa.reviewer_ref` | 已批准的独立 QA 系统身份 |
| `qa.blocking_defects_open`、`qa.smoke`、`qa.regression` | 分别为整数 0、`passed`、`passed` |
| `review.github_review_id` | Architect 绑定本次 head 的 GitHub 审批编号 |
| `integration.tree_sha` | 实际集成构建的完整 Git tree SHA |
| `ci[].github_check_id`、`ci[].github_check_sha` | GitHub 实际最新 check run 数字 ID 及 API 记录的关联 SHA，实际 checkout SHA 另填 `checkout_sha` |
| `exclusive_writer_installation_id`、`exclusive_host_verified` | 当前已批准的唯一写入安装 ID 及主机独占核验结果 |

证据端须验证请求来自服务证书，响应禁止缓存。每次实际部署限定 HTTPS 信任根及服务地址。QA 和飞书接口的访问凭据由证据服务管理。仓库中只有调用契约和合成测试，真实证据适配、信任根和身份映射待现场接入。

## 调用、停机和回滚

以独立 SM Windows 账户运行，从批准的主机登记读取服务账户 SID，并代入完整候选标识。客户端先核对管道对象所有者的 SID，再发送请求。调用者无法指定仓库、分支、证据来源或每次请求的合并模式。

```powershell
pwsh -NoProfile -File .\agents\scrum-master\merge-service\Invoke-SmMerge.ps1 -ServiceSid <服务账户SID> -Pr 123 -HeadSha <40位> -BaseSha <40位> -TestedSha <40位> -BuildId <构建号> -ArtifactHash sha256:<64位>
```

按 JSON 中的请求 ID 查阅 state 下的脱敏审计。权限、来源、版本、时间或 GitHub 状态不符时，核对对应门槛。更换 head、base、集成或产物后按 SDP 重走适用步骤。若出现 `reconciliation_required`、超时或进程异常，先暂停调度，由 SM 和 DevOps 核对 PR、main、合并提交及审计。确认结果并归档 `pending.json` 后再恢复。对已合并提交按 SDP 比对树并进行主线构建、冒烟与回归。实际合并结果失败由组长按 SDP 7.5 决策。

停机前暂停 SM 请求，等正在处理的请求结束，再停止并禁用计划任务。应急停止后按待核对流程处理。回滚时保留 state 和配置，改回上一批准的 app 快照，先以关闭合并启动并核验。证书轮换、卸载任务及撤销 App 授权由管理员按批准窗口完成。

## 现场验收记录

仓库自测覆盖合成请求、SID 校验、过宽的令牌范围或权限、旧证据、默认只读、基线漂移、模拟合并以及合并后树不一致。Windows 自测创建随机名称的一次性管道，验证首实例、帧传输与 OS SID 回读。

下列项目须由廖晨皓和 SM 在批准的宿主机及演练范围分别登记结果，再决定是否开启实际合并。

- 以两个不同账户实测允许连接、普通角色拒绝、远程 SMB 管道连接拒绝、签名密钥读取拒绝，以及任务启动、重启和回滚。
- 用正式受控证据源核对正确候选、撤回审批、QA 失败、原单错人、换包及取证故障各分支。
- 回读实际 GitHub App 安装、令牌权限与有效期、保护规则和全部写入主体。在隔离演练范围验证其他主体无法推进基线、提交时 head 变动被 GitHub 拦截、独占授权缺失被服务拒绝。
- 按批准窗口演练一个可合并候选，登记实际返回、双亲、树、主线复验和中断后人工核对流程。

参考 [GitHub PR 合并 API](https://docs.github.com/en/rest/pulls/pulls#merge-a-pull-request)、[GitHub 保护分支 API](https://docs.github.com/en/rest/branches/branch-protection#get-branch-protection) 和 [Windows 本地命名管道](https://learn.microsoft.com/en-us/windows/win32/api/namedpipeapi/nf-namedpipeapi-createnamedpipew)。
