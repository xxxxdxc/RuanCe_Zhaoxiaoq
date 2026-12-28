# 李佳雨与 Scrum Master 的验收对话

事项 91 的待审变更，默认关闭。沿用每轮本人的独立实操。取消飞书验收表，启动、制度评审、D1、权限、QA、Architect 评审、CI、分支保护及合并授权仍分别核验。按 SDP 9.4、9.5 完成分层人审与演练后才能切换。

## 李佳雨怎么用

在专属 Windows 登录会话打开获批的“SM 验收”入口。核对唯一候选摘要和各项操作、预期，在同一部署亲自逐项实测。以下为示意，任选一条回复即可。无需输入版本、哈希、JSON，也无需另行填表或签署。

```text
Scrum Master · 李佳雨，请核对 S1 PR #123 构建 S1-B2-abcdef1
head abcdef1234 / base 1234567890 / tested abcdef1234
产物 sha256:0123456789ab · QA QA-r2
AC01  登录并运行标准算例 → 九个节点各出现一次，电压单位正确
```

- 全部必选项实测符合预期时回复 `我已逐项实测，全部通过。` 或 `验收通过`。
- 发现问题回复 `退回，AC01 登录后只显示八个节点`。SM 在私有事件中查反馈，安排修复、另建构建、QA 重测。核对新候选并实操后回复 `复验通过`。
- 暂时无法判断回复 `暂缓，环境离线`，补齐后重新对话。
- 通过后需要撤回，重新打开同一候选的对话，回复 `撤销通过`。原通过立即失效。重新通过须核准新窗口并重验。窗口已失效、入口不可用、误发或未见回执时请立即让 SM 暂停并核查，不把发送成功当作放行。

系统只收一条至多 240 字的单行验收回复。通过采用整句匹配，条件句、转述、引用和疑问不放行。有保留意见请明确退回或暂缓。不要提供口令、账号、私聊或原始日志。组长转述、共享 Hermes CLI、普通聊天记录、Gateway 唤醒、模型输出都不能签发验收结论。

## 维护人部署预览

1. 先暂停调度。相关维护人分别复核规则、契约、实机 QA、事件权限和脱敏。组长审定制度版本、身份和适用范围。沿用 [Reader 的配置、独立原件与审批](README.md) 和 [交付接续](../s1/README.md)。旧飞书验收单、格式示例和历史产物原样保存，旧流程只在原已批准版本隔离查档，不把旧单导入新流程。在途任务另行决定迁移并重跑。
2. 专机上分离管理员、专用 broker 普通账号、只读 Reader 调用方、李佳雨专属普通账号及全部 Agent 身份。静态 reader.json 的 dialogue 按 [示例](reader.example.json) 配置。仅在审批后启用 enabled，person 固定为李佳雨，reviewer_ref 与政策一致。管理员当面核对 reviewer_sid、broker_sid 对应不同真实用户，登记当前登录会话编号及登录令牌 AuthenticationId。禁止登录共享和在该用户会话内运行模型、可自动输入的脚本或不受控客户端。管道证明 Windows 令牌与登录会话，无法单独证明键盘前的人。无法保障独占和应用白名单时保持关闭。
3. 管理员预建 control/dialogue 及其下 S1 至 S4 空目录。上层目录只有管理员及 SYSTEM 可替换，轮次目录只额外授予 broker 创建文件与读取权限。事件文件所有者须为 broker，限制覆写、删除和继承权限。Reader 与可信索引发布者只读。使用本机 NTFS，禁用重解析点、硬链接。检查父目录删除权限、服务账号、工具锁、路径及可信时间。由独立系统保全原件与索引，拒绝回滚。保留期和销毁策略按团队审批执行。
4. 在受控环境按 Reader 说明打包。新增 Windows 依赖为 pywin32，隔离环境实测 CPython 3.14、pywin32 312、psutil 7.2.2。三份文件均应双构建核对摘要、固定版本与执行权限。console 仅封入 broker SID，验收人无需访问控制目录。broker 只需读取可信 policy、当前上下文、调用锁定的 Reader 和追加事件，不给看板、GitHub 或飞书写权。

```powershell
$src = 'agents/scrum-master/evidence-reader'
$cfg = 'C:\SConnect\app\reader.json'
python -IB "$src/package_reader.py" $cfg C:\SConnect\app\reader.exe
python -IB "$src/package_reader.py" $cfg C:\SConnect\app\broker.exe --mode broker
python -IB "$src/package_reader.py" $cfg C:\SConnect\app\console.exe --mode console
```

5. 由原独立取证端登记以下输入。验收人不接触它们。每次只发布一个活动 report 上下文，切换时撤回原窗口。安全配置和原件必须与 Reader 的独立登记一致。

| 位置 | 发布内容 |
|---|---|
| control/dialogue-current.json | 本轮 delivery.close 请求 report 时的 context 对象，含 QA retest 父卡与完整候选。以独立登记的 report.json.binding 复核。 |
| reader-state/Sn/contract.json | Architect 原契约增加 manual_scope，按 required_ac 顺序逐项给出 ac、steps、expected，字段均为可显示的单行文本。纳入原交接摘要。 |
| 同目录 dialogue.json | 受控身份登记端提供 session、logon（均为正整数）、reviewer_sid、一次授权 id（32 位小写十六进制）、start 和 end（Unix 秒，窗口最长一小时）、report_binding。放入 index.files 锁原字节。有效时间仍受 QA、索引及凭证短租期限制。 |
| 同目录 ci.json、report.json、acceptance.json 等 | 沿用原阶段登记与 QA 运行证据。acceptance.json 仅登记请求 binding。撤销身份或授权立即撤走当前指针并按原协议标记 withdrawn。 |

6. 保持原 QA 探测窗口，在 broker 环境配置批准的 SC_ACCEPTANCE_DIR、SC_ACCEPTANCE_PLAN_SHA256 和只读 Reader 运行依赖。专用账号启动 broker.exe，李佳雨本人从专属会话启动 console.exe。两个程序均无参数，每次对话分别启动一次，最长 360 秒。管道只接受本机、首实例、指定用户。客户端核对所有者，服务端核对两次真实令牌、会话与一次随机挑战。通过前再次读取同一 Reader。回执只代表收录。此工具不安装服务、不派卡、不自动发通知。
7. broker 只追加 control/dialogue/Sn/000001.json 等连续事件。保留授权映射、摘要、范围、候选、QA 关联、单句原话、时间、挑战和前一摘要。独立采集端将最后原件字节的 SHA-256 以 sha256: 前缀登记到 index.dialogue_sha256，按已有协议原子发布索引，无需第二人签署验收。缺件、乱序、撤销、重复挑战、版本变化或新事件未被采集均阻塞。SM 回扫通过 report.dialogue_status 识别等待、退回、暂缓、撤销或失效。Reader 独立复算原话与候选，核验文件所有者和 ACL，两次读取链尾。仅对有效通过生成兼容原 schema 的 acceptance。checks 的步骤和预期来自契约，实际栏只表达本人整体验收结论。原话不进入公开报告。
8. 交付端复核 latest-human-original 与 dialogue/事件摘要。原独立合并授权和 pre-merge 快照取同一 Reader 返回的 acceptance、original_acceptance_ref 和 record_id，按原协议核摘要。审批时间不得早于事件。离线快照本身不能授权合并。执行服务仍须在写前重新核实撤销、独占及版本。无跨系统事务，服务未获批或 Ruleset 不兼容时停止。归档按实际合并时间、原 grant 和 QA 凭证复核，不能补签。

## 验证和回退

在仓库根按 [Reader 自测](README.md) 运行。test_dialogue.py 覆盖合成入站、错人、重放、退回复验及随机管道的 Windows 同账号传输。test_chain.py 用隔离 Git、进程、回环服务、合成身份和 ACL 替身验证真实打包 Reader、QA、SM 与归档。现场仍须另验两账号隔离、账户映射、程序白名单、目录 ACL、独立索引、撤销传播、凭据与真实服务。没有通过这些实测前不得上线。回退时停派、撤销当前窗口、保留原事件与授权历史，恢复此前独立批准的整套版本，禁止混用新旧核验件。
