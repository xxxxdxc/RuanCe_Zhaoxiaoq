# S1 分支清单（branch-inventory）

盘点时间：2026-12-28（SM 归档任务，以实际 git 回读为准；审计输入：S1-audit-20261227-221909/01）
仓库：https://github.com/xxxxdxc/RuanCe_Zhaoxiaoq　远端 main @ `185efeda5fbf2e2630b4aac1e62ce420a00a772a`（本地一致）
排除项：人工预演 PR #6（head `bf1577a7fe8d9129afe06d4fda8da9d8844f0bd4`），按 SDP 1.2/6.5.2 隔离，不计正式证据。

## 一、S1 研发分支（七组核心成果）

| # | 分支 | 完整 SHA | 基线/祖先 | 角色 | 任务 | 主要变更 | 已集成 | 测试/构建 |
|---|---|---|---|---|---|---|---|---|
| 1 | feat/s1-007-deploy-chain-fixes | `2c9b40a0025f9662583e9ac4f67739b3d2dc6261` | 185efeda | developer | S1-007（t_ae17a93c） | D1–D4 部署链修复（xcontainers.sh/app 镜像 JRE/pnpm-lock 19 包/install.sh 端口/env 消毒+gitcommitid） | 是：为 S1-008 祖先 | QA S1-012 r2 复跑 7/7（但不在 f903e4a 后的最终候选重测范围，见 evidence-matrix） |
| 2 | feat/s1-008-pbi001-pbi004-nine-node | `f903e4a1e33f2bad13575c39d369a48ff892f210` | 含 #1 | developer | S1-008（t_f5f7d12a） | PBI-001 r1 + PBI-004 r1 实现（21 RED→GREEN） | 否（唯一构建源） | QA S1-016：L1-L4 48/48、E2E r2 6/6；构建 S1-015-B2（app 47a453d46fda / webconsole dbc5d7ff9765） |
| 3 | feat/s1-013-worktree-build-fixes | `4397cc8ba8c406843349e978c7a1a0c695944235` | 185efeda | developer | S1-013（t_cf6063a5） | 四份模块 build.sh worktree 检测+MAVEN_GITCOMMITID_SKIP | 否 | QA 配方复跑 7/7 + r2 修订双验证 |
| 4 | feat/s1-017-edge-schema-install | `c4001e270ea9b0dbfb44c869d23d21af696eb89a` | 185efeda | developer | S1-017（t_80531c4f） | install-edge.sh 接入 edge schema 安装链 + xinfra do_seed 守卫 | 否 | Developer 自测 24/24（无 QA 独立复测，AUD-16） |
| 5 | test/s1-005-nine-node-metadata | `6eb79275036bf142bc8ca752f5af0813d5e4bbc6` | b8d8aba | qa | S1-005（t_eb82a686） | 冻结测试 r1（test_sha 0e4e581…） | 否 | S1-006 RED 21 条实测 |
| 6 | test/s1-005-nine-node-metadata-r2 | `b3062184c16895b6afc99e9fd84cd2518b5bfd72`（含 r2 测试提交 17b237db…；549dcb3 为复测记录提交） | #5 | qa | S1-016（t_b99a1fac）/S1A-03 | E2E r2 修订 + 复测记录 + 归档追加（E2E 日志运行后追加 b306218） | 否 | E2E 6/6（r2）；L1-L4 48/48 在 f903e4a 上 |
| 7 | test/s1-012-build-gitcommitid-r2 | `46c3050c3aeaeefc66a946b2e24007c5963f7fbb`（r1 `80923bc90539f99d5f0662a9acb1b7d785b7642b`，test_sha 7bfd45e6…） | 185efeda | qa | S1-012（t_0c747587） | build-gitcommitid 冻结测试 + r2 PATH 修订 | 否 | r1 RED 5 失败；r2 GREEN 7/7 / RED5 双验证 |
| 8 | integration/d1-devops | `6a36b5af7c4e0b00a57dd01deec2d6700c25007a` | 185efeda | devops | S1-015/S1-014/A-01/A-05 | 构建部署证据、deployment.md、build-from-source 记录、S1-004/S1-014 证据补存（6d7a75f）、演示密码脱敏（6a36b5a，原始证据异地留存） | 否 | 构建证据本身 |

补充：`test/s1-005-nine-node-metadata` r1 冻结提交 `0e4e5810531e46862556c0e57d53bf5ec24a6d7c`；S1-012 r1 冻结 `7bfd45e6…`。

## 二、其他本地分支（无独有 S1 内容或历史性质）

| 分支 | SHA | 说明 |
|---|---|---|
| integration/d1-architect | `6c255bfdef0c70ce1d0d613f200bda0807d336d2` | 185efeda | S1A-04：SRS/SAD/API 三件套版本化提交 6c255bf（164+171+若干行，归档口径） |
| integration/d1-developer / integration/d1-scrum-master | 185efeda | 与 main 同 |
| integration/d1-qa | b8d8aba | 与旧基线同（QA 冻结工作在 test/* 分支） |
| prep/devops-liaochenhao | eda39433f51c43baadca23c7d909192884aaebb5 | D1 准备期提交（Docker/Hermes host checks），历史性质，随清单一并归档 |
| main | 185efeda | 已推送（远端一致），**本次不动** |

## 三、Worktree（10 个）

| 路径 | 检出 | 归属 |
|---|---|---|
| ruance/RuanCe_Zhaoxiaoq | 185efed [main] | 主树 |
| SConnect-D1-run | 185efed detached | SM 运行树 |
| SConnect-D1-worktrees/{architect,developer,qa,devops,scrum-master} | 各角色分支 | 角色工作树 |
| SConnect-D1-worktrees/qa-s1016-candidate | f903e4a detached | S1-016 候选执行树（QA 留守备复查，6.3 待清理项） |
| SConnect-D1-worktrees/s1015-candidate-src | f903e4a detached | S1-015 构建源树 |
| SConnect-PR16-merge-service | e08e22a detached | PR #16 合并服务（AUD-07：未部署、与 Rulesets 不兼容，不合入） |

## 四、祖先关系实测（git merge-base --is-ancestor）
- 2c9b40a ⊂ f903e4a：是（S1-007 已含于 S1-008）
- 185efeda ⊂ 4397cc8 / c4001e2：是
- 4397cc8 / c4001e2 / 17b237db ⊄ f903e4a：**最终候选未集成三者**（AUD-03）

## 五、推送授权与执行（2026-12-28）
组长授权自主推送 11 条分支（排除 prep/devops-liaochenhao）；devops 日志演示密码已脱敏（6a36b5a）；GitHub 身份=GCM 已存 YunMu63。

## 六、冲突热点（本次不强行合并，按组长指令）
- sprints/S1/implementation.md：三份不同 blob（S1-007/S1-008/S1-013 各自版本）add/add
- script/test/run.sh（S1-007 改）、pnpm-lock.yaml（S1-007 改）与其他分支的潜在重叠
- sprints/S1/ 下各角色 runs/、builds/ 为纯新增，无冲突
