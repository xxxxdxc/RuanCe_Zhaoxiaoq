# S1R-04 最终候选集成运行记录（run-1）

- 执行角色　Scrum Master（看板 t_16f70478；父卡 t_1ded8dfb S1R-03 已完成）
- 执行日期　2026-12-28（廖晨皓实验机，本机）
- 集成分支　`integration/s1-final`（新建于主仓库 RuanCe_Zhaoxiaoq，独立工作树 `SConnect-D1-worktrees/integration-s1`）
- **冻结候选 SHA　`07b92baa18c29fc67db37c29ab58b360b51a0655`（tree `9bc4a29ebf9c166ac63dcd2d49e04716264dfa53`）**
- 边界　全部为本地集成分支操作：零 `git push`、零 `gh` 调用、不合入 main（SM 禁推条款 2026-12-28 + 组长指令八）。
- 基点选择　自 `185efeda5fbf2e2630b4aac1e62ce420a00a772a`（GOAL-001 r2 授权基线）。ancestry 事实：f903e4a 已含 S1-007 全部提交（merge-base 核实 007 ⊂ 008）；S1-013/S1-017/S1R-03 等自基线独立；QA r2 分支基点为旧基线 b8d8aba（合并时由 git 以真实 merge-base 处理）。

## 1. 合并序列（逐分支 merge-base / 冲突 / 裁决）

| # | 源分支 @SHA | merge-base | 冲突 | 裁决 | 合并提交 |
|---|---|---|---|---|---|
| 1 | feat/s1-007-deploy-chain-fixes @ `2c9b40a` | 185efeda | 无（干净） | — | `ad704954bbc4acc3f9f719dc34fbff84f184079b` |
| 2 | feat/s1-008-pbi001-pbi004-nine-node @ `f903e4a`（已含 007） | 2c9b40a | 无（干净） | — | `d30f5a61048fcddb08e313f01b2a12543d4c8391` |
| 3 | feat/s1-013-worktree-build-fixes @ `4397cc8` | 185efeda | `sprints/S1/implementation.md`（add/add） | 按 SM 预定裁决取 developer 树 blob（f04975a 版 `f59a2c98808c6fbf7563ee08ac3d2975a57d7f7d`）；S1-013 版 blob `7505f361f48a6135ed5a3a3c78e28c0dcba6465c` 与 f903e4a 版 `2b1eee210b21d68e4f486971b7b04a6329f75fd0` 均在案可考，S1-013 完整记录已随 runs/S1-013/run-1.md 进树，无实质证据丢失 | `93de828e8f85b2e74c51ae236d0b0799f07b562b` |
| 4 | test/s1-005-nine-node-metadata-r2 @ tip `b3062184` | b8d8aba（QA 旧基线） | `script/test/ui/simulation-nine-node.e2e.mjs`、`sprints/S1/test-cases.md`、`sprints/S1/test-plan.md` | 按 SM 预定裁决「QA r2 为准」取 b3062184 版。合并 tip 而非冻结点 17b237db 的依据：17b237db..tip 三提交仅新增 QA 证据（S1-016 复测记录 + r2 冻结清单），E2E 测试文件与 17b237db 零差异（`git diff --name-only 17b237db b3062184` 全部落在 sprints/S1/） | `dee6cf07956699a7ebfc4750ae7e3fa42dda4c8e` |
| 5 | test/s1-012-build-gitcommitid-r2 @ `46c3050` | 185efeda | `script/test/deploy/build-gitcommitid.test.sh` | 取 46c3050（QA r2 修订版：仅 capture() 内 PATH stub 项 cygpath -u 转换，修 S1-013 移交的可移植性缺陷；断言/fixture/语义零改动，文件头注明唯一差异） | `60eeeb18fcad4ef77a0d03f17a1f79f1e6416d42` |
| 6 | feat/s1-017-edge-schema-install @ `c4001e2` | 185efeda | `sprints/S1/implementation.md`（add/add） | 同 #3 裁决取 developer 树 blob；S1-017 版 blob `0d10b945feba96589230ac427acc4ae7d8a11022` 在案可考，完整记录已随 runs/S1-017/run-1.md 进树 | `10227e5d86a7aef93ecf5bc9578efae334992526` |
| 7 | feat/s1r03-pii-runid-correlation @ `f04975a`（S1R-03 修复分支） | f903e4a | 无（干净；implementation.md 与 run.sh 因 #3 已取同 blob 而自然一致） | — | `07b92baa18c29fc67db37c29ab58b360b51a0655` |

**代码冲突数　0**——全部冲突落在文档/测试文件且均按卡面预定裁决机械解决，无需建 developer 子卡（任务第 5 项未触发）。

pnpm-lock.yaml 热点：本轮七分支中无一方改动该文件（S1-007 修复已在 2c9b40a 解决），未出现冲突。

## 2. 集成后自检（§3–§5）

### 3. 七分支可达性

2c9b40a / f903e4a / 4397cc8 / b3062184 / 46c3050 / c4001e2 / f04975a 经 `git merge-base --is-ancestor` 全部确认为 HEAD 祖先。

### 4. 修复 blob 与源分支逐位一致（git blob SHA 比对）

- S1-013：四份 `deliverable/{core,connectivity,webconsole,edgeruntime}/script/build.sh` blob 与 4397cc8 全同（core 与 edgeruntime 同 blob c8de7199，符合该分支刻意同构声明）。
- S1-017：`script/deploy/install-edge.sh`（6d4252c0）、`script/xinfra.sh`（184fb960）、`script/test/deploy/edge-schema-install.test.sh`（966da25a）与 c4001e2 全同。
- S1R-03（PII/run_id）：`SimulationUserRefMasker.java`（新）、`SimulationController.java`、`SimulationService.java`、`mask-account.ts`（新）、`simulation.vue` 与 f04975a 全同。
- QA r2 E2E：`script/test/ui/simulation-nine-node.e2e.mjs` blob `32f04c9a` 与 b3062184（及冻结点 17b237db）全同。
- run.sh：HEAD blob `9821eec3700c1410c7ce1d628a2d80837daa0e22` ＝ f04975a 版（S1-007 版 + r3 注册行；含 `SimulationControllerPiiMaskingTest` 注册行 grep=1）。

### 5. r3 冻结清单内容 SHA-256 核对（对照 freeze-s1-remediation-r3.json @ bb5b21e）

| 文件 | HEAD 内容 sha256 | 清单期望 | 判定 |
|---|---|---|---|
| SimulationControllerPiiMaskingTest.java | 2228f0ab…12de6 | 2228f0ab…12de6 | 一致 |
| SimulationControllerRunIdCorrelationTest.java | 0d827828…f357a0 | 0d827828…f357a0 | 一致 |
| script/test/simulation-runid-pii-r3.test.mjs | 6881e559…158284b | 6881e559…158284b | 一致 |
| script/test/ui/simulation-pii-r3.e2e.mjs | 2ae4968a…bae74532 | 2ae4968a…bae74532 | 一致 |
| SimulationServiceContractTest.java（r2 零改写复核） | 8f58bfae…45b90d1e | 8f58bfae…45b90d1e | 一致 |
| script/simulation/test_nine_node_reference.py | 5dd57b2f…ed8c891b | 5dd57b2f…ed8c891b | 一致 |
| script/test/simulation-nine-node.test.mjs | 2d614286…bedc17dd5 | 2d614286…bedc17dd5 | 一致 |
| script/test/simulation-nine-node-api.test.mjs | aa1e7f5d…16fea15 | aa1e7f5d…16fea15 | 一致 |
| script/test/ui/simulation-nine-node.e2e.mjs | 9981734f…5bf566b5 | 9981734f…5bf566b5 | 一致 |
| ieee9_wscc.json | a95ab080…6450cb6 | a95ab080…6450cb6 | 一致 |
| script/test/run.sh | ceeeffba…85772df8 | e154aee6…ad342fb | **预定偏差**（S1-013/S1R-03 在案：差异=且仅=S1-007 hunks + r3 注册行；冻结断言零触碰，见 f04975a 交接 frozen_integrity 字段） |

### 6. 本集成自检的边界与移交

- 本卡为**纯树级集成**：未构建、未运行任何测试。17 用例/回归/检查的候选级验证按计划由 QA（S1R-06）在本冻结 SHA 上独立执行；重建与部署由 devops（S1R-05，源=本 SHA）执行。
- **r3 冻结清单 `freeze-s1-remediation-r3.json` 不在集成树内**：该清单位于 QA r3 分支 `test/s1-remediation-r3` @ `bb5b21e`，而该分支不在卡面七分支序列内。r3 四测试文件本体已随 f04975a 进树并逐位核对通过。QA 复测时需从 bb5b21e 取清单（本记录 §5 已代抄全部期望值）。
- implementation.md 集成树终态 = developer 树版本（S1R-03 记录）。S1-013/S1-017 的 implementation.md 副本 blob 已在 §1 表内在案；如 Architect 需要单一维护版实现说明，建议后续任务改造为分节累积结构（本卡不动制度，按裁决保留 developer 树为准）。

## 3. tested_sha / test_sha 对应关系（冻结）

| 关系 | 值 |
|---|---|
| 集成候选（tested_sha，待验证） | `07b92baa18c29fc67db37c29ab58b360b51a0655` @ integration/s1-final |
| 候选包含的 r3 冻结 test_sha | `c3c9f9b3a3fe13741bb8c83c144f2f0f41dcfab3`（test/s1-remediation-r3，QA 冻结） |
| 候选包含的 S1-005 r2 test_sha | `17b237db17d5ab94bb3de197951b87858930f655`（test/s1-005-nine-node-metadata-r2 冻结点） |
| 候选包含的 S1-012 test_sha | `7bfd45e647ee350b6307f23fe132cf939beea005`（S1-013 经 cherry-pick 原样检出；集成树内 build-gitcommitid.test.sh 为 r2 修订版 46c3050，见 §1 #5 裁决） |
| S1-017 测试提交 | `41e0125`（RED 探针）/ `7d9ecf6`（终版 24 断言） |
| QA r2 冻结清单提交 | `998e6c9`（test_sha 声明 17b237db） |

## 4. 旧候选转历史证据（口径变更）

- 旧候选 `f903e4a1`（build_id S1-015-B2；app 镜像 47a453d46fda、webconsole 镜像 dbc5d7ff9765）自本记录起**转为历史证据，不再作为验收版本**。其 QA 结论（r1 48/48、E2E r2 6/6）与部署记录保留于 runs/S1-015、runs/S1-016，作为过程证据引用。
- 唯一有效候选＝本卡冻结 SHA `07b92baa`。SM 管理文档口径已同步：本分支新增 live 版 `sprints/S1/trace.md`（archive/s1-before-remediation 上的旧 trace.md 为审计冻结快照，不改写）。

## 5. 合规与登记

- 全程零 push / 零 gh / 零 main 写操作（本记录与证据提交是 integration/s1-final 上仅有的追加提交）。
- S1R-03 验证期孤儿进程（core winpid 19736、preview winpid 35264）与本卡无关未触碰；28180 验收链全程只读。
- 证据：本文件 + blob-summary.md（同目录）。证据提交落在集成分支（见 `git log` 尾部 docs(s1r-04) 提交）。
