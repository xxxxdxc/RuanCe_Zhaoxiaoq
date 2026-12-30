# Windows 单机 SM Gateway 接续

适用于项目记录的 Hermes v1.0.8，按 Git 提交 [a6a705983d77be85fa50121eb5f7768f4f6c321d](https://github.com/NousResearch/hermes-agent/tree/a6a705983d77be85fa50121eb5f7768f4f6c321d) 锁定。裸源码包的版本占位值和安装器的版本戳可能不同。仅在独立主机获批后部署。安装默认暂停，仓库没有有效授权、自动启动项或飞书通知。

## 事件与恢复路径

[原生平台扩展](https://github.com/NousResearch/hermes-agent/blob/a6a705983d77be85fa50121eb5f7768f4f6c321d/hermes_cli/plugins_context.py) 注册 `sconnect`。由已有的独占 SM Gateway 装载。沿用 [resume.Hermes](../s1/resume.py) 的 `notify-subscribe --delivery-mode wake` 与 `notify-list`。[notifier](https://github.com/NousResearch/hermes-agent/blob/a6a705983d77be85fa50121eb5f7768f4f6c321d/gateway/kanban_watchers_notifier.py) 从持久任务事件认领游标，经 [deliver_wake](https://github.com/NousResearch/hermes-agent/blob/a6a705983d77be85fa50121eb5f7768f4f6c321d/gateway/wake.py) 投递到专用 DM 路由。固定 profile、平台和 chat_id 组成此处的会话身份。必须新建独占路由，不复用真人聊天、线程、API raw session 或已有对话历史。该版有已提交真人会话时可能优先进入会话 FIFO。

适配器只接受内部 `kanban_wake` 并合并并发提醒。忽略正文，不调用模型，不发送回复。接受回执只代表已排队。Gateway 重连、进程重启后重新装载、管理员申请复扫和每次检查结束后间隔 30–3600 秒的复核都重新查原卡，不依赖游标、通知送达或心跳。适配器只随已有 Gateway 运行，关机期间不能复核。开机恢复依赖现场已有的唯一 SM Gateway 自启动机制。

每次复核启动隔离 Python 子进程，使用 [resume.reconcile](../s1/resume.py)、[delivery.advance](../s1/delivery.py) 及原 `reconcile-lock.sqlite`。只允许 `delivery.mode=auto`。先核验审批摘要、五角色、启动与 D1，再由现有 delivery 实际调用只读 reader。每次 list、create、notify-subscribe 前重读授权与运行快照、查询原生父进程及两把锁的归属。list 会重算 ready，故还在 list 前以只读模式查固定版 SQLite 表，遇 S1R、阻塞、归档、异板任务或错绑订阅立即停下。无自动解锁、补写证据、恢复人验或执行合并的功能。

## 部署前

下列独立 Windows 账号与跨账号 ACL 要求适用于多账户 Profile。[课程单用户模式](../../devops/profile_deploy/README.md)允许同一用户运行 SM Gateway 和五个 Profile，按实际工具与受控入口限制写入，不声称操作系统隔离。仍须核对 Gateway 授权、SM 专属路由、锁、看板、Reader 和每次派卡前的门禁。

1. DevOps 与 SM 核对批准主机、PowerShell 7.4+、Git、Hermes 干净源码及同版可执行文件、独立 SM 服务身份和 Python 环境（含 Hermes 所需的 psutil）。确认 PATH 中的 git、python、pwsh 以及 CLI、reader 及其加载路径受信任。用 `git -C <源码根> rev-parse HEAD` 和安装记录核对版本。运行环境需能从该检出导入 hermes_cli。所有路径均用本地绝对物理路径，避开重解析点、共享盘及链接。
2. 按 [五角色门禁](../../../script/governance/README.md) 和 [交付协议](../s1/README.md) 准备同一个仓库外控制目录。policy、授权、运行回读、原始证据、安装文件及配置仅授权维护人可改，Gateway 身份只读。授予其在控制目录创建临时健康文件、原子替换 gateway-health.json、更新 reconcile-lock.sqlite 及其日志的必要权限。逐文件检查 NTFS ACL 和继承，禁止执行角色及其工具写控制件、插件、规则、凭据或获得 SM 令牌。无法隔离则保持暂停。用 `icacls <路径>` 复核。不能只靠 Profile 名称实现 OS 隔离。
3. 仅允许已批准的 SM Gateway 持有此根的 [原生 dispatcher 锁](https://github.com/NousResearch/hermes-agent/blob/a6a705983d77be85fa50121eb5f7768f4f6c321d/gateway/kanban_watchers.py)。禁用其他 Gateway 的 dispatch，排除 kanban daemon、外部 dispatcher、并行 resume.py 和定时建卡。不要为了装插件而开启第二个 Gateway。共享根 `HERMES_KANBAN_HOME` 使用独立路径，五角色使用同一根。预建且仅启用目标板，若是命名板，内置 default 必须为空。禁止 DB 覆盖、worker 上下文、multiplex 和跨板订阅。核对在途卡，尤其 S1R 保持人工暂停。原生 dispatcher 自己也会处理存量 ready 卡，插件的暂停只停止接续建卡，不停止工作进程。
4. 在 SM 的配置中按现场原值合并下列片段。先由维护人独立核对原生派卡授权和存量工作，未经批准保持 Gateway 停止或原配置不变。工具只安装插件目录，不改 config.yaml、服务、计划任务或环境变量。

```yaml
plugins:
  enabled: [sconnect]  # 保留其他已审批项
platforms:
  sconnect:
    enabled: true
kanban:
  notify_in_gateway: true
  dispatch_in_gateway: true
```

## 同一控制目录

- 按 [gateway.example.json](gateway.example.json) 填写 gateway.json。host 取 `python -c "import socket; print(socket.gethostname())"`。home 是 SM Profile 根。session 是 8–64 位小写字母、数字、下划线或连字符组成的专用本地 chat_id，首位为字母或数字。hermes_sha256 绑定经核验的 CLI。计算本模块摘要用 `(Get-FileHash -Algorithm SHA256 -LiteralPath $path).Hash.ToLowerInvariant()`，不带前缀。
- policy.json 的 board 必须同名。wake 使用 `{"platform":"sconnect","profile":"scrum-master","chat_id":"sconnect-sm-private"}`，chat_id 与 session 一致。roles 包含 devops、qa、architect、developer 四个同名执行身份。沿用既有 delivery 的 rounds、reviewer_ref、reader 及带 `sha256:` 前缀的 reader_sha256。安装时可保持 paused。启用前需先按批准范围将 delivery 切至 auto 并重新核准摘要。审批撤回立即禁用。
- SM 维护人从组长独立部署原单回读 [gateway-approval.json](gateway-approval.example.json)。scope 固定 gateway-wake，by 和 source 对应 rules.leader 与 approval_source，ref 必须独立于 Profile、启动和 D1。decision 为 approved 且 expires_at 为未来 Unix 秒，config_sha256 和 policy_sha256 分别绑定 gateway.json 与 policy.json 原始字节。工具不生成批准件。现场原单的真伪及撤销同步依赖维护人和受控来源。此件不代替 approval-readback.json 或 reader。
- 安装、核准及更新时由单个维护人串行操作。先禁用并等待在途命令结束，再原子发布更新。控制目录中 gateway-state.json 保存启用代次与审批摘要，gateway-request.json 仅表示复扫请求。均不得从卡片或通知生成。

## Windows 操作与回滚

```powershell
$entry = 'D:\SConnect\rules\agents\scrum-master\gateway\manage.py'
$control = 'D:\SConnect\control'
python -IB $entry install --control-dir $control
python -IB $entry status --control-dir $control
```

应见 INSTALLED_PAUSED、PAUSED。安装拒绝覆盖原目录。维护人按已批准的既有启动机制重载单个 SM Gateway，核对插件发现、独占锁、同板及专用路由。完成独立授权后逐条执行，切勿整段无人审核运行。

```powershell
python -IB $entry enable --control-dir $control
python -IB $entry status --control-dir $control
python -IB $entry rescan --control-dir $control
```

ARMED_PENDING_GATEWAY 与 REQUESTED 仅表示写入控制状态。status 核对当前代次、最近结果、进程记录和审批，过期或未就绪退出 1。gateway-health.json 记录本地 Unix 秒、进程号、代次、原因、结果与该实例接收次数。SCANNING 表示在途，完成后查 CREATED、WAITING 或 CLOSED，并以实际看板和证据为准。心跳无法证明模型调用或原单有效。

| 现象 | 恢复 |
|---|---|
| NOT_OWNER、STALE、无健康文件 | 查 SM Gateway 进程、插件装载、时钟、锁、专用根和看板、通知和派卡开关。禁止删除锁文件或起第二套进程。 |
| HOLD、CHANGED、BLOCKED、FAILED 或证据不足 | 禁用，保留原卡和运行号，按[阻塞流程](../skills/blocker-resolution/SKILL.md)查审批、来源、Profile 漂移、实际 reader 和现场检查。更换授权后重新 enable。 |
| QUARANTINE、OTHER_BOARD、SUBSCRIPTION | 查原板状态、会话及角色。由维护人处理冲突，禁止自动解锁、重派或清理 S1R。 |
| 超时、未知建卡结果、漏投 | 等待在途命令结束并查原卡、父卡、工作树和 notify-list。恢复原来源后由原 Gateway rescan。部分安装只留暂存目录时，核对后由维护人归档。 |

```powershell
python -IB $entry disable --control-dir $control
# 核对在途 CLI 和原卡，按批准流程停止该 Gateway 或卸载其适配器后再执行
python -IB $entry uninstall --control-dir $control
```

disable 可重复，配置损坏也可执行。已进入 Hermes 的写操作不能撤销。uninstall 先停派再比对安装件内容，将本插件目录移出 plugins，保留带随机后缀的备份。若配置或代码变更导致拒绝，先恢复同版文件核对，不覆盖异物。人工恢复 config.yaml 原片段，核对残留 wake 订阅，保留控制记录与看板。回退旧版需重新走安装、审批和启用。

## 隔离复验

```powershell
python -IB agents/scrum-master/gateway/test_guards.py -v
$env:SC_TEST_HERMES_SOURCE = 'D:\isolated\hermes-agent'
& 'D:\isolated\venv\Scripts\python.exe' -IB agents/scrum-master/gateway/test_native.py -v
python -B -m unittest discover -s agents/scrum-master/s1 -v
pwsh -NoProfile -File script/governance/check.ps1 -SelfTest
pwsh -NoProfile -File agents/scrum-master/checks/check.tests.ps1
```

原生测试需独立干净的固定提交、可编辑安装的 Hermes 和同环境 Scripts 下的 hermes.exe、pip（测试用 distlib 生成临时 reader）、Gateway 运行依赖。未指定源码会跳过。专用进程会重定向 HOME、Profile、看板和各角色 Git 根。调用真实插件发现、GatewayRunner、原生 dispatcher 取锁与竞争拒绝、notifier、CLI、PowerShell 及既有交付代码。测试不启动 dispatcher 循环、模型、Windows 服务或外部通知。授权输入和仅允许临时首卡的 reader 都是隔离测试件。现场仍需核实安装版、权限与撤销、实际 reader、持久启动、真实 worker 完成、意外断电和端到端移交。
