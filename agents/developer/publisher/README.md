# Development 提交服务（Windows）

服务默认停用。仅适用 `xxxxdxc/RuanCe_Zhaoxiaoq`，执行 [SDP 3.4、5.3、6.2、6.4](../../../SDP.md)。QA 可新建测试分支，Developer 可从测试原提交建任务分支、按批准的旧 SHA 快进并创建或更新一个指向 main 的 PR。其余角色没有发布入口。这里的发布授权只覆盖指定 Git 写入和 PR，不代表启动迭代、评审、合并或对外发布批准。

## 信任边界

- [服务](windows_service.py)只听本机命名管道。首实例独占，客户端不能创建实例，双向核验服务所有者和 Windows 线程令牌。消息只允许 op、id。不得把多个角色映射到同一账户。每张派工单绑定 SID、角色、任务、需求、仓库、来源、目标、精确路径、PR 文案和全部输入摘要。组长用独立账户批准原始字节，最长一小时。撤回或改动即停。
- [离线检查](gate.py)在私有临时目录建立全新 Git 库，从独立采集的对象包导入，使用安装版 tdd_source、freeze、architecture 和 RED schema。拒绝挂钩、替换对象、外部协议、用户或系统 Git 配置，不执行卡上命令和提交中的代码。逐提交核对测试范围、证据直接父链、完整首父链、冻结文件及尾注。交付前复核 GREEN、重构、零跳过和 ARCH-01～03。当前实现保守地只接收最新 main 等于测试基线且无合并的连续提交。基线前移时暂停，由 SM 重核并安排新版冻结及交接，不改写已发布历史。
- [App 客户端](github_app.py)仅请求固定 GitHub 主机，使用系统 TLS、不跟随重定向。检查 App、安装、单仓库 ID、权限、有效期、bot 登录名与数字 user ID。按请求签发[安装令牌](https://docs.github.com/en/apps/creating-github-apps/authenticating-with-a-github-app/generating-an-installation-access-token-for-a-github-app)，用后调用撤销接口。私钥仅服务与主机管理员可读。令牌只在进程内存和加密请求头中使用，不进命令行、环境、URL、文件、Agent 或日志。故障时撤销可能未到达 GitHub，应由管理员查证或暂停安装。生产禁用调试跟踪、进程转储与非受控交换和备份。
- 通过 [Git receive-pack](https://git-scm.com/docs/gitprotocol-pack) 仅提交一条带旧 SHA 的命令，对新分支旧值为零。每次重新导出所需对象，拒绝强推、删分支、改 main、任意 ref 和远端命令。服务没有 review、merge、Admin 或 Actions 写入口。GitHub 的 Contents / Pull requests 写权限本身不能实现这层分工。必须另由维护人核实服务独占身份、main 保护、无旁路、test 分支禁止更新删除、feat 禁强推，以及 App 不在绕过名单中。未确认保持停用。
- GitHub 不提供跨主线、分支、PR 的整体事务。每次实际写入前重读授权、源和目标，写后再次核验。PR 编辑接口没有旧 SHA 条件，须保证独占写入和变更窗口。发现竞态只报告未确认，禁止自动改回。

## 安装与启用（仅供另行批准的主机）

1. 在独立 Windows x64 NTFS 主机，用管理员维护的完整只读仓库快照和独立系统级 Python 3.11+（含 pywin32、cryptography）、Git 2.43+ 和 PowerShell 7.4+。使用真实 exe 绝对路径。管理员核验签名、版本、依赖及所有父目录 ACL，排除用户可写 DLL、site、PATH、钩子和启动目录。服务不读 Agent 的 Git 工作区。Agent 获得独立的只读 agent.py、contract.py 和 Python/pywin32，不得访问服务控制区、个人 GCM、SSH、gh、GitHub 写网络或 SM 密钥。开发工具经已批准的 Hermes 工具白名单调用固定入口。变更两个 Skill 后重新核对 Profile 文件摘要与观测回读。
2. 准备五个不同的非管理员专用用户。dispatcher 是独立的受信派工登记人，observer 是核实原始运行证据的独立采集人，leader 为组长，另两位为 QA、Developer。Dispatcher、Observer、Leader 均不得由执行 Agent 控制。使用管理员 PowerShell 7.4+，在批准版目录执行下列安装操作。脚本仅新建禁用服务，拒绝覆盖已有目录或服务。

```powershell
$src = 'C:\SCApproved\agents\developer\publisher'
$python = 'C:\SCRuntime\python.exe'
& "$src\install.ps1" -Python $python -LeaderSid $leaderSid -DispatcherSid $dispatcherSid -ObserverSid $observerSid
sc.exe qc SConnectDevelopment
sc.exe showsid SConnectDevelopment
icacls.exe C:\SConnectDevelopment /T
```

3. 复核服务运行账户为 `NT SERVICE\SConnectDevelopment` 虚拟账户，禁止交互登录与管理员权限，予批准运行时和规则目录 RX，服务控制区只读，仅 state 可写。三个写入者只读写各自子目录，文件必须由对应账号新建且继承专用 ACL。服务检查属主、允许 ACE、硬链接和重解析点。管理员和 SYSTEM 属信任根。注册失败时保持停用，先查部分创建的文件与服务。
4. 管理员在控制根新建仅服务可读、管理员及 SYSTEM 可管的 app.pem，不使用从其他目录移动而保留旧 ACL 的文件。独立 Development App 只安装到指定仓库，授予 Contents 写、Pull requests 写、Checks 读，保留必要 metadata 读。配置 [host.json](host.example.json)，github.developer_id 用实际 `<slug>[bot]` 的 user ID，区别于 App 和 installation ID。reader 整段取自批准版 [Reader 配置](../../scrum-master/evidence-reader/reader.example.json) 的 github 对象。Reader 的 developer_id 和 repo_id 必须与 Development 相同，writer_app_id、installation_id 和 actor 属于独立 SM。禁用示例数值。核对各工具 SHA-256、服务 SID、两角色 OS SID、App 与 Reader 现场回读。保障工具和控制区只由授权者管理。
5. 先运行下文隔离验证。实机启动、生产写试验和迭代启动分别取得批准后才可将 enabled 设为 true，并执行下列命令。配置变更需停止、重核和重签任务。SCM 显示 Running 后，用无效任务核对默认阻塞，再用不同真实账户核验拒绝路径。

```powershell
Set-Service SConnectDevelopment -StartupType Manual
Start-Service SConnectDevelopment
Get-Service SConnectDevelopment
& $python -I -B "$src\agent.py" status missing-ticket
```

## 从任务到回执

所有 JSON 均为 UTF-8 无 BOM，文件摘要均用 `sha256:` 加 64 位小写十六进制，Git SHA 用 40 位小写十六进制。id 使用小写字母开头的 3～63 位字母、数字、连字符。每个操作使用新 id。

| 操作 | 模板中需要填写的字段 | 调用 |
|---|---|---|
| QA 冻结 | role=qa、action=freeze、branch 与 source[0] 相同、head_sha=evidence_sha、old_sha 和 pr 为 null。allow 恰含全部测试增量和三份证据路径 | `agent.py submit <id>` |
| Developer 启动 | role=developer、action=start、branch 为新 feat 名、head_sha=test_sha、old_sha 和 pr 为 null、allow 为空数组 | `agent.py start <id> <批准的objects.pack> <全新目录>` |
| Developer 提审 | [任务样例](job.example.json)中的 action=develop。allow 为从测试提交开始历次修改的精确路径并集，包含开发单测。新 PR 的 old_sha、pr.number、pr.previous 均为 null | `agent.py submit <id>` |
| Developer 更新 | 同一 feat，old_sha 为其实际旧头，pr.number 为唯一开放 PR，pr.previous 为旧 `{"body":...,"number":...,"title":...}` 按 contract.encode 排序紧凑编码后的摘要。不能重开已关闭 PR | `agent.py submit <新id>` |
| 重新查证 | 原单、当前身份、原审批仍有效，只读远端内容。短令牌仍按次签发和撤销 | `agent.py status <id>` |

1. 在任务仓库执行 `python -I -B <已安装agent.py> pack <新文件> <head_sha> <evidence_sha> [原版evidence_sha]`。QA 和启动只需证据头及适用的原版头，均要有完整历史。Agent 启动使用独立新仓库，保留 origin 标识并禁用网络协议。启动前的独立复跑和原版证据由已有交接流程提供。
2. observer 独立复核 Git 提交、可复现命令、实际失败、Dev 复跑、发现列表和执行日志，按 [Reader 原件](../../scrum-master/evidence-reader/originals.py) 在 `observer\<id>\` 保存 objects.pack、red.xml（与 QA Git blob 完全一致）、replay.xml、discovery.json、discovery.log。develop 另需 results.json、green.json、green.log、refactor.json、refactor.log。日志记录至少有 role、sha、run_id、started、finished（Unix 秒）、exit_code、log_digest。discovery 另需 ids、manifest_digest，green 还须符合 freeze.py 的正式记录并含 discovered。修订新开同名 -r2 等分支，original_tip 钉原版证据头，补 revision-defect.log，清单按原规则记 revision_of。服务验证这些原件与关系，业务断言语义、采集人可信度和原始执行环境须独立核实。不可把 Agent 自报 JSON 当成运行原件。
3. 在独立复核副本用 `python -I -B preview.py host.json reader.json template.json <仅证据目录> <新任务.json>` 填摘要并比对 Reader 身份。dispatcher 从可信任务核实角色、范围与依赖，将相同字节写入 `dispatcher\<id>.json`。组长独立复核全部提交和差异、分支、PR 目标和逐字内容、原始证据与配置摘要后，从[批准件模板](approval.example.json)填写 decision=approved、实际组长 SID、issued/expires 整数秒和输出摘要，亲自在 `leader\<id>.json` 写入。工具不代签。任意变化都须重新核对并使用新单。
4. 受管工具按表调用，只有 frozen、ready、published 分别表示冻结、启动、提审成功。将 frozen 或 published 的 output 交回现有 [delivery.bind](../../scrum-master/s1/delivery.py)，后者只有 pr、head_sha、base_sha。回执还给出可信 developer_id 与 ci。状态 pending、not_passed 或 await_tested_sha 均不能放行。Reader 独立读取 PR 作者、CI 和实际 checkout。Architect 另交 tested_sha，DevOps 实际构建后补 build_id、artifact_hash。服务不写看板，不生成测试合并、构建或验收结论。

## 中断、停用与回滚

- 服务独占管道和 SQLite 互斥，发送前将意图持久化到 state\receipts.db。超时、失联和非零退出先 status。push_unknown / pr_unknown 只核对同一远端，不重发未知步骤。若已证实推送成功且 PR 请求尚未发出，status 返回 pushed_pr_pending，经核实原授权仍有效后同单 submit 只执行余下步骤。done 后仍会复核远端及 CI。状态始终不明、原单过期、GitHub 有不同内容或撤销失败时暂停，管理员独立查证并保留台账，不能通过清库重试。确证没落地时，重走新提交和审批。禁止个人回退。
- 组长或登记人可在各自目录新建 `<id>.revoked`，管理员可新建根目录 paused。已发出的网络请求可能继续完成，须核对远端。停机用 `Stop-Service SConnectDevelopment` 和 `Set-Service SConnectDevelopment -StartupType Disabled`，必要时由 App 管理员暂停安装、撤令牌、轮换密钥。留存受控台账、原件和批准记录。
- 备份当前控制件并核对在途写入。恢复批准的上一版只读代码和配置、保留最新台账，核验哈希与 ACL，重作隔离测试、Profile 回读和授权。卸载前再次核实服务路径与 SID，停用后由管理员执行 `sc.exe delete SConnectDevelopment`。不自动删除任何分支、PR 或证据。远端错误交负责人另行批准纠正。

## 本地验证和联测

从仓库根运行，限隔离测试主机。测试采用临时密钥、假 SID 与审批、合成 JUnit、回环 GitHub API、真实本地 Git receive-pack 及随机私有管道。覆盖 #27/#28 类来源错误，不取历史 PR 内容。联测在新建的临时仓库合入三份本地提交，独立执行交付链、管道、对话与 SM 测试，完成后清理。只传入审过的本地提交。若第 12 项测试入口变化，按对方交付更新最后一条测试命令。

```powershell
$src = 'agents/developer/publisher'
python -B -m unittest discover -s $src -v
python -B "$src/integration.py" (git rev-parse xxxxdxc/sconnect-publisher-92) (git rev-parse xxxxdxc/sconnect-merge-93)
```

实机待验包括 SCM 安装及重启、分账户 ACL 和拒绝矩阵、真实 App 核验与回收、GitHub 网络和保护规则、Hermes 实际工具授权、原件采集、真实 CI、独立 Reader 和 SM 联调。回环通过不授予生产写权。
