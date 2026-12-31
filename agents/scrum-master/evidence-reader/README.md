# SConnect Windows 只读取证程序

仅适配 [delivery.py](../s1/delivery.py) 的无参子进程协议。一次请求、一次原件回读、一次退出。当前实现供人审与隔离演练。它没有派卡、改表、发消息、合并、部署、切换 Profile、签发授权或刷新控制记录的入口。外部来源和独占写入未通过现场核验前，保持原调度暂停。

## Windows 复验与打包

在 x64 Windows、管理员批准的独立 Python 3.11 环境中使用。复验组合为 CPython 3.11.15、pip 26.1.2（内含 distlib t64.exe）、psutil 7.2.2、Git for Windows、PowerShell 7.7.1。配置真实 exe 绝对路径，在测试终端 PATH 最前面放相同版本，不能用 WindowsApps 别名、cmd 或 ps1 包装。测试只连接回环地址，使用临时目录中的数据库、Git 仓库、假身份、假 CLI 和测试专用 HTTP 传输。测试打包的程序禁止安装。

```powershell
$src = 'agents/scrum-master/evidence-reader'
python -B -m unittest discover -s $src -v
python -B -m unittest discover -s agents/scrum-master/s1 -v
python -B -m unittest discover -s tests/governance -v
python -B -m unittest discover -s agents/qa/checks -v
pwsh -NoProfile -File script/governance/check.ps1 -SelfTest
```

发布时从批准的干净规则检出打包。先按 [静态配置例](reader.example.json) 在仓库外新建 reader.json，替换全部路径、示例数字、身份和必需检查。control 指向现有 SM 控制目录，rules 是规则检出。工具摘要为原 exe 文件 SHA-256，使用 sha256: 加 64 位小写十六进制。仅由管理员在已批准的位置操作。示例命令需要已存在的目标目录、同一解释器和尚未占用的输出名。

```powershell
$cfg = 'C:\SConnect\app\reader.json'
$one = 'C:\SConnect\app\reader.exe'
$two = 'C:\SConnect\app\reader-verify.exe'
python -I -B "$src/package_reader.py" $cfg $one
python -I -B "$src/package_reader.py" $cfg $two
if ((Get-FileHash $one).Hash -cne (Get-FileHash $two).Hash) { throw 'Rebuild differs' }
'sha256:' + (Get-FileHash $one).Hash.ToLowerInvariant()
```

打包器固定 ZIP 元数据、顺序和源码换行，封装本目录实现以及 #20 Profile、#22 验收、#23 delivery/resume、freeze 和 tdd_source 的原始代码。生成 Windows console exe，直接启动指定的 python.exe -I -B，无需项目 PYTHONPATH。程序内固定 reader.json 绝对路径与原字节摘要。同一源码、解释器路径、启动 stub、配置路径和字节才能复现。发布前从独立批准来源核对源码、解释器、pip 发行包与 stub 及其许可证，保留相应许可。部署审批通过后由 SM 在现有 policy.json 的 delivery.reader 和 reader_sha256 登记第一份结果，沿用四轮、reviewer_ref 和现有启停协议。只改配置也须重新打包和锁摘要。

**权限边界**

日常派卡采用[课程单用户 Profile](../../devops/profile_deploy/README.md)时，下述执行角色按 Profile、工作树和工具区分，不要求一角色一个 Windows 账号。SM 仍须从独立原单与采集端核对证据，不能由执行角色自证。此例外不改变 Reader 的只读职责、凭据隔离、验收或对外写入服务的要求。

- 在本机 NTFS 上分开管理员、SM 读者、可信采集端和四个执行身份。管理员及 SYSTEM 独占静态配置、应用、解释器和全部依赖的写权。SM 读者仅有读取执行权限。使用安全的启动目录和 PATH，逐级检查所有者、继承 ACL、程序搜索目录、Python site、DLL、Git 工具与配置、证书信任根、时间同步和临时目录。exe 摘要不能保护先于 Python 代码加载的解释器、site 钩子或原生库。Git for Windows 安装的工具可有硬链接，所有链接都必须受保护。普通证据、配置和看板文件拒绝硬链接和重解析点。
- 与 [S1](../s1/README.md) 共用同一控制目录。按 #20 准备五角色实际回读件、已批准权限与 loaded 清单。调度者所需 SQLite 锁写权由原入口管理。reader-state、evidence、运行日志和快照只允许经批准的独立采集方或 SM 维护人从原来源发布，按来源隔离权限。执行角色不得发布自身的可信原件、操作 Git 管理目录或替换工具。所有者和 ACL 必须现场核对。reader 本身只在私有临时目录做 TDD 清单校验。
- 四个角色工作树及保留的 test、head、tested、main 检出必须由管理员配置，完整历史，origin 使用课程 HTTPS 地址。test 在 feat/ 分支的原测试提交，head 在评审 head，tested 在集成提交，main 可访问最新 origin/main 和全部历史合并。由独立同步端准备，禁止本地 URL 重写、外部过滤器、可执行 Git 配置、未批准的对象替换或克隆自动下载。reader 禁用 Git 网络协议及交互，TDD 的 ls-remote 由等价的 GitHub Git refs 查询提供。已合并轮次用经真实双亲和主线可达性验证的历史 base。
- Hermes 固定 [v1.0.8 源码及表结构](https://github.com/NousResearch/hermes-agent/blob/a6a705983d77be85fa50121eb5f7768f4f6c321d/hermes_cli/kanban_db.py)。核验安装版本、共享根、板名、调度进程与无数据库重定向后只授予 DB、WAL 和 SHM 的读取权限。default 用根下 kanban.db，其他板用 kanban/boards/板名/kanban.db。用 mode=ro 的独立事务读取两次，不用会调用 recompute_ready 的 [list 命令](https://github.com/NousResearch/hermes-agent/blob/a6a705983d77be85fa50121eb5f7768f4f6c321d/hermes_cli/kanban.py)。限专板、三张准备卡及四轮各六卡。
> 以下 reader.github 条目保留 #16 初版的拒绝行为供追溯。事项 93 已按下一节和[合并服务手册](../merge-service/README.md)改为核对规则版本、实际约束、实时撤销及独占写入证明。CI 清单按检查名升序登记。实际合并始终关闭。

- reader.github 是控制目录下的短效只读令牌文件，单仓库，Metadata、Contents、Checks、Pull requests 和 Administration 读权限。由站点凭据管理端轮换，禁止放入配置或版本库。固定 api.github.com，REST GET 和只查询审批线程的 GraphQL POST。检查 [Check Runs](https://docs.github.com/en/rest/checks/runs)、[审批](https://docs.github.com/en/rest/pulls/reviews)、[保护](https://docs.github.com/en/rest/branches/branch-protection)及 [Rulesets](https://docs.github.com/en/rest/repos/rules)。与 #16 经典保护限制一致，存在生效 Ruleset 就阻塞。reader 无服务私钥、合并令牌、写权限、管道和 mTLS 服务端。不能据此开启 #16。
- 只允许 lark-cli 1.0.98 的现有 course-software-testing Profile。固定 --as bot，调用 [whoami](https://github.com/larksuite/cli/blob/v1.0.98/cmd/whoami/whoami.go) 前后核 appId=cli_aabfba2647385bd3、品牌和身份。仅授予对应多维表读取权限。固定 POST [records/search](https://open.feishu.cn/document/server-docs/docs/bitable-v1/app-table-record/search) 读取系统自动字段。维护人须独立核实该应用下组长与李佳雨的 open_id 映射，禁止拿显示名、人员列或卡片中的 reviewer_ref 代替。使用专用追加记录表，两个文本字段 slot 和 payload，后者是单段 JSON 原文。禁止删改历史、隐藏行、移动 slot 或静默覆盖撤销。确认 CLI 的授权、审计、缓存与本地文件行为。看不到系统创建人和修改人、查询不完整、表超过 500 行、审批或检查超过单页、来源限流均停。无换应用或发送路径。

## 保护规则取证

独立只读诊断使用 `python -IB agents/scrum-master/evidence-reader/protection.py`。它只访问固定仓库的公开 GitHub API，不加载 reader.github、飞书或控制目录。两次检查 [main 生效规则](https://api.github.com/repos/xxxxdxc/RuanCe_Zhaoxiaoq/rules/branches/main)、[仓库规则集详情](https://api.github.com/repos/xxxxdxc/RuanCe_Zhaoxiaoq/rulesets/30403140) 与经典保护，并对照前后的 main SHA。退出 1 表示存在阻塞原因，2 表示无法稳定取证或参数错误。独立诊断始终输出 merge_authorized=false，不检查具体 PR。规则事实和正式授权分开记录。

| 核验点 | 本版所核项目形状及失败处理 |
|---|---|
| 身份与范围 | 仅接受指定仓库的 30403140、active、branch、仅 refs/heads/main、无排除。逐项核对生效规则、详情、最新历史版本号及其 state、批准时间与规范化摘要。重发后需重新审批。比较生效项与详情，新增规则、来源不符、版本变化、缺失及重复均需复审。 |
| PR | 核对删除与非快进限制、一次批准、旧审批作废、最后推送另人审批、会话解决、无归属变更额外批准及只允许 merge。规则不指定 Architect，reader 另核固定数字身份、最新评审、PR head、审批 ID 和线程。 |
| CI | 严格检查 foundation、shell、powershell、java，均为 integration_id=15368。reader.example.json 的 example 仅展示格式，正式登记须完整匹配，并独立指定每项工作流、规则版本、关联 SHA 和实际检出。每项必须是唯一最新成功的同来源运行，检查 ID 和 runner 原件一致。 |
| 正式拒绝 | 经典保护 404 不说明 Ruleset 有效，也不证明独占写入。401/403 表示无法核验。[GitHub 对 bypass_actors 有可见性限制](https://docs.github.com/en/rest/repos/rules#get-a-repository-ruleset)，缺字段不能当空名单。当前四类规则没有独占更新限制。另需独立的写入限制证明。每次核对部署时的批准版本和当前受控原件，writer.json 不能单独证明仓库独占。 |

打包 reader 在合并相关阶段另对照当前 main、PR、审批和 CI，双读发生变化即阻塞。失败时退出非零，stdout 为空，stderr 的 READER_BLOCKED 可附不含令牌和原单的事实与原因码。delivery 仍按原约定只给调用方阻塞结果。规则改变时暂停并重新核对原件、规则版本与批准范围，禁止把旧快照当作新规则的通过记录。

## 联合复验第 7、8、9 项

从本分支工作树根运行。准备独立、干净的固定 Hermes 检出及对应可编辑安装的 Python 3.14 虚拟环境，Scripts 中有 hermes.exe、pip、psutil、Gateway 和 Profile 运行依赖，终端 PATH 上有实际 pwsh.exe 与 Git。按提交号核验 Hermes，固定源码中的 pyproject.toml 包版本字符串是 1.0.6，不能单凭该字符串判断版本。以下只解包到新临时目录，不切换或合并分支。先设置 SC_TEST_HERMES_SOURCE 和激活测试虚拟环境。

```powershell
$tmp = New-Item -ItemType Directory -Path (Join-Path ([IO.Path]::GetTempPath()) ([guid]::NewGuid().ToString('N')))
$pieces = @(
  @('HEAD','agents','script','standards','templates','tests/governance','AGENTS.md','SDP.md','product-backlog.yaml','doc/baselines.md','docs/adr/README.md','tests/index.md'),
  @('5a8d647b750344270234f0e0c2854351d1550707','agents/devops/profile_deploy'),
  @('3bd515ff92d72b3f5fa26f61463cccdc8c1e40e2','agents/scrum-master/gateway')
)
foreach ($piece in $pieces) {
  $archive = Join-Path $tmp ($piece[0] + '.tar')
  git archive -o $archive @piece
  if ($LASTEXITCODE) { throw 'archive failed' }
  tar -xf $archive -C $tmp
  if ($LASTEXITCODE) { throw 'extract failed' }
}
python -IB (Join-Path $tmp 'agents/scrum-master/evidence-reader/stack_check.py') -v
```

[联合用例](stack_check.py) 调用 #8 的 install、五进程 observe、publish 和 withdraw，#9 的安装、GatewayRunner、真实插件和进程锁、唤醒与复扫，随后进入未改动的 delivery 与锁定的 reader.exe。验证缺 D1 时不建卡、补齐后创建一张 DevOps 卡、重复唤醒仍只有原卡、启动单和 Profile 撤回后停派。仅启用临时根下的看板和进程内适配器，不启动派工循环、系统服务、正式模型、合并或消息外发。测试替代 Windows 身份、ACL 与进程清单，GitHub 的 HTTPS 传输在测试包中指向回环 HTTP，飞书 CLI 使用隔离测试程序。所有业务查询及判定仍由 reader 执行，测试程序不可发布。

**Windows 现场阻塞**　5a8d647 的 deploy.py 在角色 Git 根启动探针，传给子进程的环境白名单缺少 SystemDrive。本机五个测试工作树在 observe 后均出现未跟踪的字面路径 `%SystemDrive%/ProgramData/Microsoft/Windows/Caches/*.db`，导致 delivery.py 的建卡前检查拒绝。联合用例只在自己新建的临时目录校验这些缓存的路径和类型，移至测试工作树外保留，再检查每个工作树完全干净。输出 PRESERVED_TEST_CACHE 表示发生过此隔离步骤。现场先暂停，由第 8 项维护人核实探针环境和工作树观测前后差异，禁止靠新增忽略项放行。本次固定 Hermes 在 SQLite 3.50.4 上选用了 DELETE 日志模式，不能据此推断 WAL 并发行为。

## 受控原件

具体字段及可执行合成例见 [启动和派卡](test_reader.py)、[六段交接和归档](test_chain.py)。禁止把测试产物当作真实授权。以下额外输入全部放在 control/reader-state/Sn，路径固定。stage 和 context 只用于核对已登记范围。未经独立审阅登记的请求不会返回证据。

1. 采集方最后原子发布 index.json，含 sprint、board、rules_sha、baseline_sha、base_sha、merged 布尔、issued 和 expires（Unix 秒，租期最多 300 秒）、files、records。files 按目录相对路径和正斜线登记每个原件的原字节摘要，排除 index 自身。records 按 slot 登记 {id,modified,sha256}，分别为最新系统 record_id、last_modified_time 毫秒和 payload UTF-8 摘要。表中任一新单、原单变动、身份变化、删除、撤销或改期先停，核清后再发布。只有最新有效单能通过。人工签署和合并授权须在实际窗口内按先后顺序发生。未合并轮次需维护新鲜运行件，历史轮次只更新独立核验的索引租期，不改原件。
2. 每个阶段用 stage.json，create 用 create-实际阶段.json，含 binding，等于 delivery.digest(delivery.encode(获批请求去掉 nonce))。按 delivery 当前字段和检查顺序从授权、卡链、版本及原件独立计算。不得对未知调用自动签回。请求中的 nonce 必须为 32 位小写十六进制，返回 request_sha256 对完整 stdin 字节计算。原协议由调用方产生新随机 nonce 并核摘要。无状态读者对相同输入再次执行所有查询，不保留 nonce 数据库，不能保证外部调用方自己不重用 nonce。禁止缓存响应。54 秒内部截止，调用方仍有 60 秒超时，失败非零，stdout 不发部分证明。每项 proof 是原件索引及其摘要，在线检查另与原件交叉核实。
3. 启动用 S1/start、S1/d1、rounds、profiles 四个飞书 slot。前两项同 approval-readback，后两项分别为 {rounds,start_ref,rules_sha,board} 及 profile-approval.json 内容。后续用 Sn/start 和 Sn/d1，D1 通过需 d1.log，首轮豁免不得跨轮。next 查 prior.json 原闭环和历史提交。create 还需 lease.json 的 role、workspace、title、checkout_sha、exclusive、conflicts、start、end 与实际独占一致，create 登记的 completed 数组覆盖全部完成卡。父卡附 runs/t_编号.json 中的 task（见 reader_sources.board 选择列）、parents、completion（含 card_id 和 run_ref）、log_digest，另附同名 .log 和 #23 的 evidence/t_编号.json。
4. 六段登记另含 scope，review 含 tested_sha，build 与 retest 含 github_review_id。handoffs/阶段.json 用原交接快照，receipts/阶段.json 为接收人独立回执。plan.json 依 #23，registration.json 给 plan、proposal、goal、start_ref，srs.md 和 contract.json（含 pbi、required_ac）原摘要入信封。source.json 给 source 四元组、revision、reproduction_ref。保留 freeze.json、replay.xml、修订时的 revision-defect.log、results.json、discovery、green、refactor、architecture-lint、deployment 各运行原件。运行原件为同名 .log 和 .json，后者含 role、sha、run_id、started、finished、exit_code、log_digest。discovery 另含 ids、manifest_digest，green 沿用 freeze 运行记录并附 discovered，deployment 附 candidate。受控采集端必须直接记录 runner 退出码、发现结果、版本和输出，不能采信卡片的 passed 文本。reader 不执行卡片中的复现命令。
5. build-plan.json 与 build-task.json 来自 Architect 和批准计划的完整依赖原单。builds/构建号 内沿用 [构建检查](../checks/README.md) 和 [#22 运行目录](../../qa/checks/acceptance.md)，原包固定名 artifact。index.approved_qa_plan 来自开跑前批准摘要。调用方给 SC_ACCEPTANCE_DIR 和 SC_ACCEPTANCE_PLAN_SHA256 同一目录和摘要。未合并时复用 #22 的实际进程和 UI/API 回环探测。归档依赖 report-recheck.json 的原 probe、report_sha256、merge_sha、at（复查时 Unix 秒），复查原始构建、逐例事件和双端冒烟，不访问替代部署。
6. Sn/acceptance 是李佳雨本人填写的验收 schema JSON，返回 acceptance/record_id 脱敏索引。Sn/merge 为组长单独签署的 {candidate,actor,decision,ref,acceptance_sha256,report_sha256,rules_sha}，两个摘要按 delivery.encode 对验收对象和报告信封快照计算。review-ci.json 和 ci.json 按检查名记录可信 runner 的 github_check_id、github_check_sha、checkout_sha、workflow、rules_version、evidence_ref。前者供评审，后者供合并。GitHub 关联 SHA 不能证明实际 checkout，必须独立保存 runner 的版本和工作流证据。
7. pre-merge.json 是 [SM merge 快照](../checks/README.md)，带 #16 扩展字段及精确 CI 行，测试一例见 Chain.protected。writer.json 是独立授权端的 installation_id、exclusive、expected_head、base、start、expires、authorization_ref，不能用本进程运行状态推断独占。merge-receipt.json 给 merge_sha、candidate、actor、target、ref、protected、bypassed、tree_sha、merged_at、authorization_ref、snapshot_sha256（原快照文件）。读者复查真实 PR、保护、最新检查、审批、主线、父链及集成树。只有服务侧原件能证明当时的锁和执行路径，当前查询不能证明历史没有瞬时绕过。
8. 主线 main-build、smoke、regression 三组 DevOps 运行件绑定真实 merge_sha，main-build 另有 ref。retrospective.json 附 snapshot，index.references 用其报告、复盘、改进前后 ref 索引 sprint-report.md、retrospective.md、before.log、after.log 的摘要。检查脚本仍由 delivery 执行，不能只摘出 reader 的通过行放行。

## 故障与回滚

非零、超时、证据失效或任何上游变化，保留原卡和运行记录，SM 暂停调度。按阶段在受控端查租期、系统时钟、权限、Git 同步、表中最新单和回执、CI 最新 ID、主线父链、主机窗口和版本。运行失效按 #22 撤回，SM 在对应目录加 withdrawn，整轮亦可在 Sn 下加 withdrawn。换包另开构建号并重验。修复源后由维护人原子发布新索引，再由原入口重扫。不要覆盖旧单、补造报告、自动降级或直接重派。回滚时保持暂停，恢复上一批准的程序、依赖、配置、规则和 policy 锁值，保留全部原始记录，重新验证授权和隔离后再由组长决定恢复。

本地自测不验证课程仓库实时保护、真实飞书主体、实际 Hermes 安装和并发写入、Windows 账户 ACL、外部采集链与撤销传递时延、实验机业务和真实合并。跨服务读取无分布式事务，独立服务在执行前必须再次核验授权及版本。
