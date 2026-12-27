# S1-008 派发记录（SM run-1，2026-12-25）

## 来源
S1-007（t_ae17a93c）验证期移交卡 t_3c3e78cb：两项基线问题超出其授权范围（部署链四文件+测试入口），移交 SM 派发处置。

## 现场核验（developer 工作树 feat/s1-007-deploy-chain-fixes @ 2c9b40a）
- 四份 `deliverable/{core,connectivity,webconsole,edgeruntime}/script/build.sh` 均无 git-commit-id skip 处理（直接 `mvn -f <pom> -DskipTests package`）。
- 插件位置：core/src/pom.xml:915（pluginManagement）、core/src/application/pom.xml:510、edgeruntime/src/pom.xml:837、edgeruntime/src/application/pom.xml:522。
- 同款检测已存在：script/deploy/run.sh `gitcommitid_skip_args()`、script/test/run.sh `mvn_gitcommitid_args()`（worktree 检测 + `MAVEN_GITCOMMITID_SKIP` 覆盖）。
- `deliverable/webconsole/src/package.json`：`"prepare": "is-ci || pnpm exec lefthook install"`（L61），`packageManager: pnpm@11.16.0`；worktree 全新 install 会向共享 `.git/hooks` 写 prepare-commit-msg 并生成根 lefthook.yml（污染非破坏）。

## 查重
看板（kanban.db）关键字扫描（build.sh / lefthook / worktree）：无重复处置卡；LEFTHOOK 字样仅见于本移交卡与 S1-007 记录。任务号序列至 S1-007，新卡从 S1-008 起。

## 派发（assignee 均经 `hermes profile list` 核验）
| 卡 | 任务号 | 角色 | 依赖 | workspace |
|---|---|---|---|---|
| t_f008ffce | S1-008 | architect | —（ready） | worktrees/architect（dir） |
| t_0c747587 | S1-009 | qa | t_f008ffce | worktrees/qa（dir） |
| t_cf6063a5 | S1-010 | developer | t_f008ffce, t_0c747587 | worktrees/developer（dir） |

处置路线（SM 决定，写入各卡）：两项均先由 Architect 出处置决定（修复/接受并记录；默认倾向＝问题1 修复（build.sh 同款配置化、不动 pom）、问题2 接受并记录或轻量修复）；"修复"项走 QA RED 先行（S1-009）→ Developer test-first 实现（S1-010）；"接受并记录"项由 QA 核对文档记录。Developer 从基线 185efeda 新建 feat/s1-010 分支，不叠未合并的 S1-007 分支；S1-007 分支（2c9b40a，本地）为只读参照，合并顺序由 SM 统一安排。

## 回读
- 三卡创建返回 ok；S1-008 ready、S1-009/010 gated_by t_f008ffce——依赖门控与单机串行符合预期。
- 派发触发：gateway 未自动拾取（S1-008 ready 停留 >90s 无 spawned 事件）；SM worker 子上下文执行 `hermes kanban dispatch` 被拒（"delegate_task child contexts cannot mutate Kanban tasks via the CLI"，HERMES_DELEGATED_CHILD_CONTEXT 保护，不做绕过）。**下次复核点：由组长或宿主机非 worker shell 执行 `hermes kanban dispatch` spawn S1-008（t_f008ffce）；S1-008 完成后 SM 回读决定 comment，S1-009/S1-010 随父卡完成自动解锁，再同法触发派发。**
