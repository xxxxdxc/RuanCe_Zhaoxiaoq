# S1 人工验收交接件（S1R-07 门禁核验后发起）

- 发起：scrum-master（Agent），2026-12-28 20:23 (+08:00)，依据父卡 S1R-05（部署）+ S1R-06（QA decision=passed）
- 验收人：**李佳雨**（人工结论由本人填写，任何 Agent 不代签）
- 完整核验记录：同目录 `run-1.md`（四项门禁实测原始输出与口径说明）

## 交付验收的候选（五项标识）

| 标识 | 值 |
|---|---|
| head_sha / tested_sha | `07b92baa18c29fc67db37c29ab58b360b51a0655`（integration/s1-final，tree 9bc4a29） |
| base_sha | `185efeda5fbf2e2630b4aac1e62ce420a00a772a` |
| build_id | S1-B3-07b92baa |
| app 镜像 | sha256:318ae30d…ed905e |
| webconsole 镜像 | sha256:de431e5a…14844 |

## 交接前强制核验结果（2026-12-28 20:1x 实测，全 PASS）

1. **3001 页面 200** ✓（监听 winpid 37952）
2. **28180 health 200** ✓ `{"status":"UP"}`（监听 winpid 30180 = SconnectServerApplication，jps 双证）
3. **页面与 API 版本一致** ✓：3001 实出 index.html sha256 `defa6285…682e` = S1-B3 dist 清单 = QA 报告注记逐位一致；运行源树 HEAD=07b92baa 零跟踪改动；盘上 boot jar sha256 = 清单 application 项。注：actuator build.time 为启动时 mvn 重新生成的时间戳（19:33），非候选构建时间，同一性以 sha256 指纹链为准（详见 run-1.md 口径说明）。
4. **QA 报告绑定同一 SHA** ✓：qa-report.md §1 head_sha=tested_sha=07b92baa、build_id=S1-B3-07b92baa、decision=passed（54/54+17/17+S1-013 7/7+S1-017 24/24，零新缺陷）。

## 验收指引

- 入口：http://localhost:3001 → 登录（演示账号公开值见 deployment.md）→ 建议走查：登录→仿真运行→九节点显示→运行记录 run_id 关联。
- 参考证据：QA 报告 `qa 树 sprints/S1/runs/S1R-06/qa-report.md` @ test/s1-remediation-r3 a15f642；部署 `devops 树 sprints/S1/runs/S1R-05/run-2.md` + 构建清单 `sprints/S1/builds/S1-B3-07b92baa/manifest.md` @ integration/d1-devops 2c69c2fa（均本地分支，未推送）。
- 已知非阻断遗留（QA 报告 in-case）：401 附加发现 A/B（S1R-02 在案，归类操作问题）、preview 哈希路由 vs 冻结 E2E pathname 判据、build.sh 直通出包缺口（S1R-05 已移交）。

## 验收窗口约定

- devops 健康留守在岗（30min 轮询+恢复阶梯+ALERT-WITHDRAW）；服务停止/版本变化/实例切换任一发生即撤回待验收状态并通知。
- 验收结束或中止后，由 SM 会同 devops 确认环境撤销（已建后续卡跟踪）。
