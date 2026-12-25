# S1-006 有效 RED 验证 · 完成摘要（run 1，2026-12-25）

- decision = **passed**：有效 RED 成立（21 条失败断言全部指向 PBI-001 r1 / PBI-004 r1 缺失行为，0 环境故障冒充）。
- 环境：dev 实例 core http://localhost:28180（S1-004 run 8 在位，main @ 185efeda 构建，pandapower 3.5.6 / Python 3.13.7 宿主机内核）；health UP；tenant/customer/匿名账号矩阵实测可用。
- 基线登记：185efeda5fbf2e2630b4aac1e62ce420a00a772a（b8d8aba→185efeda 仅治理文件，deliverable/ 与 script/ 零变更，git 实测）。
- test_sha：0e4e5810531e46862556c0e57d53bf5ec24a6d7c（冻结清单 7 文件 blob 级 sha256 全对上；2 个工作树级差异系 autocrlf 检出转换）。

## 执行 48/54（0 跳过）

| 层 | 执行/通过/失败 | RED 断言示例 |
|---|---|---|
| L2 数据层 | 15 / 3 / **12** | 「成功结果必须包含 buses 数组」「未收敛响应也必须包含 run_id」「应拒绝该响应（缺 Bus 1），但被当作成功结果接受了」 |
| L3 Java 契约 | 10 / 3 / **7** | 「服务端不得把坏内核输出作为 converged=true 成功返回（缺 Bus 5 / 重复 id / null·0·字符串电压 / case_id 错配 / check_node 不一致）」 |
| L4 真实 API | 7 / 5 / **2** | 「成功响应必须包含 run_id」「第 1 次 run_id 必须为 UUID v4」——28180 实测 200 响应无 run_id |
| L1 内核参考 | 16 / 16 / 0 | GREEN（基线健康回归保护） |
| L5 E2E | 0 执行 | **6 用例环境受阻-D2**（pnpm-lock 19 包 integrity，live 复现；dev server 3001 无法启动） |

- 权限复核：TC-08 401 / TC-09 403 live 实测通过，与 run 8 http_checks T1/T3 一致；9 节点 T=0.5% 逐节点独立判定全 0.0000%。
- 受阻 TC：TC-01/02/10/11 的页面部分 + TC-12 → D2；D5 不涉及（计算核对走 dev 实例）。
- 偏差留痕：L2 依赖最小绕行（typescript@6.0.3+vue@3.5.41，--no-save，锁文件未动）；L3 去 `-o` 在线补拉 surefire-junit-platform:3.5.4；mvn shell 包装损坏改 mvn.cmd 直调。
- 冻结测试代码零修改；无测试代码缺陷退回事项。

**原始记录**：qa 工作树 `sprints/S1/runs/S1-006/run-1.md` + logs/（git 54267bf + b03efaa，分支 test/s1-005-nine-node-metadata；本地提交，推送 origin 沿 S1-005 记录的凭据限制未完成）。后续：S1-007（t_ae17a93c）Developer 修 D1–D4，D2 修复后按原冻结清单补跑 E2E 6 用例。
