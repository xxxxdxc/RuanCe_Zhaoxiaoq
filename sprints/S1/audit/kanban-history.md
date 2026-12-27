# S1 Kanban 任务史（kanban-history）

来源：default 看板（Hermes Kanban SQLite）实际 task 表与事件流，SM 于 2026-12-28 回读整理。统计口径以 task 表为准（修正 trace.md 早期「13 张卡」的叙述错误，AUD-15）。

## 一、任务总表（含归档）

| 卡 ID | 编号 | assignee | 终态 | 完成时间(约) | 父依赖 | 备注 |
|---|---|---|---|---|---|---|
| t_4211d8d3 | S1-001 | architect | done | 12-24 20:31 | — | 候选需求 4 项版本化 |
| t_2056447c | S1-002 | architect | done | 12-24 22:47 | S1-001 | SRS/SAD/API |
| t_863477d3 | S1-003 | architect | done | 12-25 00:32 | S1-002 | T=0.5%+run_id 裁决落实 |
| t_2784fb79 | S1-004 | devops | done | 12-25 19:57（run 8） | — | run 1/2 环境阻塞→组长授权→run 7 供应商中断→run 8 通过 |
| t_eb82a686 | S1-005 | qa | done | 12-24 21:06 | S1-003 | 测试设计；RED 因环境未跑（如实标注） |
| t_c4615f37 | （归档） | qa | archived | 12-25 23:57 | — | S1-006 首建误用 scratch 工作区，归档重建 |
| t_ece42685 | （归档） | developer | archived | 12-25 23:57 | — | S1-007 后续卡首建误用 scratch，归档重建 |
| t_53e47645 | S1-006 | qa | done | 12-26 00:47（run 10） | S1-004 | RED 21 条；run 9 因 C 盘满 worker 挂死 3.5h，reclaim 重派 |
| t_ae17a93c | S1-007 | developer | done | 12-26 01:02 | S1-006 | D1–D4 修复；移交 t_3c3e78cb |
| t_3c3e78cb | S1-007移交 | scrum-master | done | 12-26 00:0x（run 13） | S1-007 | 两项基线问题处置：改派 S1-011/012/013（当时编号 008/009/010） |
| t_f008ffce | S1-011 | architect | done | 12-26 00:49 | — | 架构评估：问题1=修复、问题2=接受并记录；修正移交卡事实错误 |
| t_0c747587 | S1-012 | qa | done | 12-26 01:0x | S1-011 | RED 复现+冻结清单（test_sha 7bfd45e6） |
| t_cf6063a5 | S1-013 | developer | done | 12-26 00:5x | S1-011、S1-012 | build.sh 修复 RED→GREEN；曾误 spawn 与 S1-008 并行，SM reclaim+追加父依赖 |
| t_ea59acf8 | S1-014 | devops | done | 12-26 00:13 | S1-012 | doc/build-from-source.md 四要素记录 |
| t_f5f7d12a | S1-008 | developer | done | 12-26 00:42 | S1-007(经归档卡) | PBI 实现 21 RED→GREEN；分支叠合 S1-007 |
| t_994604ad | S1-015 | devops | done | 12-26 01:02→blocked→重派→完成 | S1-013 | 候选构建部署；两次引擎事故；edge schema 缺口发现+绕行 |
| t_b99a1fac | S1-016 | qa | done | 12-26 14:44 | S1-015 | 独立复测 passed；E2E r2；S1-012 PATH 缺陷闭环 |
| t_80531c4f | S1-017 | developer | done | 12-26 16:0x | S1-016 | edge schema 修复（Developer 自测，无 QA 独立复测） |

## 二、整改链（组长 2026-12-28 启动后建立，现全部 blocked/暂停）

| 卡 ID | 编号 | assignee | 状态 | 说明 |
|---|---|---|---|---|
| t_dc7fa202 | S1R-01 | devops | blocked | 统一验收环境（曾运行约 20 分钟后被组长暂停指令 reclaim） |
| t_1d933119 | S1R-02 | qa | todo(gated) | 测试补充与 RED |
| t_1ded8dfb | S1R-03 | developer | todo(gated) | PII/run_id 修复 |
| t_16f70478 | S1R-04 | scrum-master | todo(gated) | 最终候选集成 |
| t_1d9cff7c | S1R-05 | devops | todo(gated) | 候选重建 |
| t_daa68be6 | S1R-06 | qa | todo(gated) | 全套独立验证 |
| t_275b1563 | S1R-07 | scrum-master | todo(gated) | 交接门禁+改进实验 |
| t_dc62966e | S1R-08 | architect | blocked | SRS 三件套版本化（未开工即暂停） |
| t_b334f686 | S1R-09 | scrum-master | blocked | 过程文档版本化（未开工即暂停） |

## 三、归档链（2026-12-28 归档指令）

| 卡 ID | 编号 | assignee | 状态 | 说明 |
|---|---|---|---|---|
| t_7d5a3336 | S1A-01 | devops | running | S1-004/S1-014 证据补充提交 |
| t_cc4815ad | S1A-02 | developer | running | S1-017 未跟踪脚本核对 |
| t_0317b93c | S1A-03 | qa | running | S1-016 日志修改核对保存 |
| t_b3e17efc | S1A-04 | architect | running | SRS 三件套版本化 |

## 四、异常与介入记录（节选，完整见各卡 comment 与事件）
1. S1-004 run 7：DeepSeek（实际配置为 GLM，见 agent-runtime.md）供应商连接错误 exit 75，SM reclaim 重派。
2. S1-006 run 9：C 盘写满（Errno 28）worker 持久化失败挂死 3.5h；SM 清缓存（npm 2G→C 盘 2.3G→7.6G）、npm 缓存迁 D 盘、reclaim 重派 run 10。
3. S1-013 与 S1-008 同工作树并行风险：SM 发现后 reclaim S1-013 并追加父依赖 S1-008，串行化。
4. S1-015：两次 Docker 引擎事故（C 盘 0 字节 8 进程挂死→组长人工退出；WSL 内存→官方命令恢复）；npm ENOSPC；edge schema 缺口绕行（edge_install_bypass.sh）。
5. 编号撞号：S1-011/012/013 原编 S1-008/009/010，SM 改号并留映射（comment #14–16）。
6. 归档重复卡：t_c4615f37/t_ece42685 因工作区类型误配（scratch）归档重建，原因为工作区绑定错误，非任务重复执行。

## 五、语义限制（AUD-15 相关）
「done」= 角色任务卡闭环，**不等于** S1 交付完成：最终候选未集成（AUD-03）、分支未推送（AUD-06）、人工验收未通过。集成/推送/PR/人工验收无历史卡承接——由本轮归档后的整改链 R04–R07 承接（现暂停）。
