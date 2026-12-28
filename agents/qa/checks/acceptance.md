# QA 报告交接与单机复验（候选，待人审）

沿用 SDP 3.5、7.4、8.4 和 [report 信封](../../../templates/handoff/README.md)。仅廖晨皓实验机作为验收服务器，QA 和李佳雨在该机使用同一构建、前端、API 和 Python 内核。DevOps 从部署到本人报告结论或明确退回前保留环境和数据，预约覆盖整个窗口，禁止换包、重启、改代理或并行切库。示例为 127.0.0.1 的 3001 → 28180，端口由本次计划指定。不能拿 28200 的静态检查配另一套 API。

## 实机步骤

1. SM 从授权源核对唯一主机登记、评审与部署，DevOps 核对启动命令、进程、目录、配置、包及各组件摘要。复用 `builds/<build_id>/candidate.json` 七字段与 `manifest.md` 原字节、实际产物。构建来源、测试祖先及冻结文件保护仍走原检查。QA 从已批准的[测试计划](../../../templates/sprint/test-plan.md)和本次冻结修订导出下表中的 `plan.json`，含回归与增补项。**开跑前**从受控源独立登记计划摘要，不能从报告或调用时的待检目录反算后自批。
2. QA 用指定 `test_sha` 完整独立执行并保存原始记录。归一化逐例事件须由同次运行的采集方记录，跨框架可共用本次 run_id，不能补录旧批次。复核发现清单、失败与未测、阻塞缺陷、报告及必选 AC。保留旧版失败。
3. 经授权从同一 UI 发起真实的 60 Hz 九节点仿真，禁用拦截和模拟。核对浏览器请求、代理实际目标、Java 控制器日志与 Python 子进程，按下表分别提取短期凭证。无授权、登录失败、401、无内核日志或无法取证均停止。该检查器只 GET 回环地址，不登录、不发 POST、不读口令。只保留脱敏索引，不提交私有目录、原日志、请求头或个人信息。
4. QA 发出前以草案预检。SM 独立回读后核对接收回执并复查。李佳雨实操前、回复前及窗口内至少在输出 `expires` 到期前刷新业务凭证并复查，操作期间保持原部署。超时、退出非零、缺输出、主机离线、探测失败或版本变化，立即停验，SM 撤回待验收、登记阻塞并在受控运行目录追加 `withdrawn` 标记，停用该计划摘要。保留旧证据。DevOps 恢复，换包另建构建号，QA 另开运行和目录全量重验，SM 复核后再交李佳雨独立实操、本人通过[专属 SM 对话](../../scrum-master/evidence-reader/dialogue.md)报告结论。受保护合并仍由 SM 按 SDP 6.2 核验。

## 调用

在获批检查版本的仓库根目录使用 PowerShell 7.4+，PATH 中的 Python 3.11+ 须能在隔离模式导入 psutil 6+。本次进程指定两个输入，勿写入 Profile。SM 的 `handoff` 仅在 `report` 回执后调用本检查。快照沿用原字段，增加顶层 `candidate`、`test_sha`，`input_ref` 和 `expected_input_ref` 均为 build_id，`artifacts` 含 run.json 的原字节摘要。QA 预检可用空回执，SM 仍需真实接收回执。

```powershell
$env:SC_ACCEPTANCE_DIR = $controlledRunDirectory
$env:SC_ACCEPTANCE_PLAN_SHA256 = $independentlyApprovedDigest
Get-Content -Raw -Encoding utf8 -LiteralPath $draft | python -I -B agents/qa/checks/acceptance.py
# SM 回读最新证据及回执后另行执行
pwsh -NoProfile -File agents/scrum-master/checks/check.ps1 -Gate handoff -Snapshot $received
```

成功输出示意为 `REPORT_RECHECK: {"executed":54,"expires":...,"plan_digest":"sha256:...","run_id":"QA-r2","test_sha":"..."}`。只在当前窗口且两份业务凭证均未满 300 秒时有效。原有 `OFFLINE_PASS` 只表示快照检查通过。任一阻塞按撤回处置。工具只读，无保活、定时调度、看板写入或签署能力。

## 受控运行目录

目录为绝对路径，按来源提供只读文件或受控挂载。JSON 为 UTF-8，摘要为 `sha256:<64 位小写十六进制>`，提交号 40 位。除 started_ms 外时间为 Unix 整秒，交接时间沿用带时区 ISO 8601。字段及合成夹具见 [fixture 和本地回放](test_acceptance.py)。

| 来源和文件 | 核对内容 |
|---|---|
| DevOps 的 candidate.json、manifest.md、artifact | 实际包映射为 artifact。核对 artifact_hash 和 manifest 单行 `candidate_sha256: <摘要>`。整个 manifest 摘要锁住 plan_sha256、tested_tree 等原始记录。 |
| 测试计划的 plan.json | server 固定 `liao-chenhao-lab`。host_digest 为登记主机 socket.gethostname() UTF-8 摘要。web_port、api_port、ui_digest 对应实际端口和 GET / 原始响应。processes 的 web/api/kernel 各有 pid、started_ms（psutil 创建时间乘 1000 取整到最近毫秒）、file（相对该进程工作目录的关键部署文件，如代理配置、JAR、内核脚本）、digest。另含 start、end、run_id、test_sha、test_ids、candidate_digest、build_manifest_digest、manifest_digest，末三项分别绑定候选 JSON、构建清单、freeze.json。 |
| QA 的 freeze.json、results.json、run.json、events.jsonl | 复用 [freeze](../../../script/check/freeze.py) 严格清单、executed/skipped 和运行记录字段。run.json 增加 plan_digest、started、finished、discovered、independent、decision、anomalies、blocking_defects。log_digest 绑定 events.jsonl，每行仅共同字段 run_id、test_sha、plan_digest 加 id 和 status。每个计划 ID 恰好一条 passed。 |
| 授权 UI 冒烟的 smoke.json、DevOps 独立提取的 controller.json | 两者均含共同字段。前者另含 at、method、url、upstream、status、api_pid、kernel_pid、response。后者另含 observed、endpoint、pid、kernel_pid、line，时间相差最多 5 秒，line 从 SimulationController 的 Simulation run 行提取，用户替换为 `<redacted>`。核对收敛、Python、pandapower、Bus 5 单位与日志电压一致。计算正确性另按 QA 独立判据。 |

主机名摘要仅辅助比对。受控来源的身份、审批、进程实际加载文件、代理转发和日志真实性须在现场核实。实时 GET 只核对 UI 字节和直连、代理的 `/api/noauth/setup/state`，同为 READY 不能证明调用了同一内核。若容器隔离等原因无法核验进程归属，停止并交 DevOps 处理。

本地自检用 `python -B -m unittest discover -s agents/qa/checks -v`。临时回环 HTTP 服务、Python 子进程替身、合成业务凭证只验证检查逻辑。
