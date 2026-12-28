# S1R-07 run-1 — 人工验收交接门禁核验记录（SM，只读）

- 时间：2026-12-28 20:15–20:23 (+08:00)
- 执行：scrum-master（Agent），性质=只读核验，零写入部署链、零 git push
- 触发：父卡 S1R-05（t_1d9cff7c，部署）与 S1R-06（t_daa68be6，QA 技术验证 decision=passed）先后完成，按卡面进入交接前强制核验
- 范围口径：按本卡 2026-12-28 12:52 拆分说明，仅执行①（人工验收交接门禁与留守）；②过程改进实验已转出由组长自行负责

## 候选绑定（照抄自权威证据，未改动）

| 标识 | 值 |
|---|---|
| head_sha / tested_sha | `07b92baa18c29fc67db37c29ab58b360b51a0655`（integration/s1-final 冻结点，tree `9bc4a29ebf9c166ac63dcd2d49e04716264dfa53`） |
| base_sha | `185efeda5fbf2e2630b4aac1e62ce420a00a772a` |
| build_id | **S1-B3-07b92baa**（devops S1R-05） |
| app 镜像 | `sha256:318ae30d7954acf769b79434caddfa4545e25d5b05da0bfaf7c50144cfed905e` |
| webconsole 镜像 | `sha256:de431e5a3aef94a89c937c4767dcbce6172ad6c81c788437bda2168f32914844` |

## 门禁四项核验（本次实测）

| # | 门禁项 | 结果 | 实测证据（2026-12-28 20:1x） |
|---|---|---|---|
| 1 | 3001 页面 200 | **PASS** | `curl -o /dev/null -w %{http_code}` → HTTP 200；监听者 winpid 37952（node，19:32:10 启动） |
| 2 | 28180 health 200 | **PASS** | `GET /actuator/health` → `{"status":"UP"}` + HTTP 200；监听者 winpid 30180 = `com.sconnect.server.SconnectServerApplication`（jps 双证），mqtt/http/integration-executor 传输进程同窗启动 |
| 3 | 页面与 API 版本一致 | **PASS**（详见下方指纹说明） | 3001 实出 `index.html` sha256 = `defa6285e5b562572bb0c0845f95d5d765b96b620b8d407f447852860237682e`，与 S1-B3 manifest dist 清单及 QA 报告注记逐位一致；`s1r05-build` 工作树 `git rev-parse HEAD` = `07b92baa…`（tree `9bc4a29…`），跟踪区零改动；盘上 boot jar sha256 = `b973a34049991a9f58bb120ff2c76bca2efc066949cfb7bcde748b221684ce2a` = S1-B3 boot-jars 清单 application 项 |
| 4 | QA 报告绑定同一 SHA | **PASS** | `qa/test…/runs/S1R-06/qa-report.md` §1：head_sha=tested_sha=`07b92baa…`、build_id=S1-B3-07b92baa、结论 decision=**passed**（54/54 + 17/17 + S1-013 7/7 + S1-017 24/24，零新缺陷），其注记 index.html `defa6285…682e`「3001 实出文件逐字节一致实测」 |

## 版本指纹口径说明（两处易误读点，如实记录）

1. **`/actuator/info` 的 build.time=2026-12-28T11:33:07.677Z（=本地 19:33:07）不是候选 jar 构建时间。** 部署链为 xdev.sh up 经 mvn 直启（4 个 maven Launcher 19:33:04–06 启动），启动时 build-info 插件重新生成 `target/classes/META-INF/build-info.properties`（文件 mtime 19:33 实证，内容与该值一致）。该字段语义=最近一次构建信息生成时间，仅证明「运行中进程=该源树本次构建」，候选同一性由下方指纹链证明：源树 HEAD=07b92baa → 盘上 boot jar sha256=清单项 → dist index.html sha256=清单项=3001 实出。三环均逐位一致。
2. **前端资产版本串 4.4.0（`/_app-config-4.4.0-*.js`）与后端 4.4.1-SNAPSHOT 并非不一致**：前后端版本线独立，均为同一候选树产物；同一性判据是上述 sha256 指纹链，而非跨端 semver 相等。留作观察项，如需统一口径走修订流程。

## 浏览器真链路前提（交接条件，引用既有证据）

- S1R-05（重启后现链）：precheck（401 护栏+登录+ieee9_wscc 200/converged/UUIDv4 run_id/9 buses/bus 5）PASS、via-3001 全链 PASS（devops run-2.md）。
- S1R-06（同候选同链）：r3 TC-12 E2E 于部署链 3001 preview 真实登录真实运行、九节点 5 次运行 24 个 run_id 互异且内核日志同 id 关联（qa-report.md）。
- 两者合并满足拆分说明「浏览器实际跑通登录→仿真→九节点显示→运行记录关联后才可交接」的前置证据；最终浏览器判断归验收人本人。

## 留守协议（验收窗口内持续有效）

- devops 健康留守在岗：`health-monitor.sh` 30min CSV 轮询 + 恢复阶梯 L1/L2/L3（后台会话 proc_458894edd3c3，日志 runs/S1R-05/health/health-log.csv）；连续 2 轮失败 ALERT-WITHDRAW；版本/实例永不自动变更。
- 撤回条件（任一触发即撤回待验收状态并通知）：服务停止、版本变化、实例切换。
- infra 现态（20:1x 实测）：sconnect_dev 8 容器 Up（6 healthy）7 小时未动；28195/29090/27070（S1-008 L4）、3011、28200 未触碰。

## 结论与移交

- 门禁四项全 PASS，交接前提成立：**可提请人工验收**。人工验收人=李佳雨；人工结论由验收人本人填写，任何 Agent 不代签。
- 交接入口：http://localhost:3001（演示账号公开值见 deployment.md/SRS，不落本档）。
- 验收结束/中止后环境撤销确认：另行建卡跟踪（本次交接不含撤销动作）。
- 边界合规：零 push、零 gh、未改 SKILL/SOUL/SDP/permissions、未写入服务端状态、未触碰非验收实例。
