# Skill 差异清单（skill-diff）

SM 于 2026-12-28 以 `diff`（main@185efeda 的 agents/<role>/skills/<name>/SKILL.md vs 各 Profile skills/<name>/SKILL.md）实测。**仅记录，不同步、不修复、不覆盖**（组长归档指令）。

## 总览
- SOUL.md：5/5 一致（SM/architect/developer/qa/devops 均与仓库哈希一致；SM 的 SOUL 于 12-25 已按启动授权二.2 同步过一次，旧版备份 scrum-master/backups/SOUL.md.bak-20261225-172422）。
- 角色 Skill：12 个中 7 个不一致、5 个一致。

## 一致（5）
sm/handoff-check、sm/sprint-retrospective、architect/requirements-design、developer/architecture-lint、qa/red-verification

## 不一致（7，profile 版均为「仓库版 + 追加经验段落」，无删除/改写仓库既有行）

| Skill | profile 多出行数 | 追加内容主题 | profile mtime | 判定来源 |
|---|---|---|---|---|
| sm/sprint-planning | +2 | 基线变化后接续预检与快进同步（references/sprint-resumption.md） | 12-25 18:46 | SM 会话（D1 启动期经验） |
| sm/task-dispatch | +2 | 原生 kanban_list/kanban_show 调用要点；workspace_kind=dir 显式绑定 | 12-26 00:12 | SM（S1-006 归档重建教训） |
| sm/merge-check | +1 | GitHub REST 查 check-runs 兜底（裸 merge SHA 404/422 时按 ref 查询） | 12-26 01:02 | SM（合并核验实操） |
| sm/blocker-resolution | +1 | 超时先查最后动作与依赖的处置要点 | 12-26 15:06 | SM worker（整改处置期） |
| developer/tdd-development | +5 | script/test/run.sh java 单测入口与登记要点 | 12-26 00:42 | developer（S1-008 期） |
| qa/independent-retest | +9 | Windows/MSYS 执行要点（cygpath 垫片、pnpm/npm registry、catalog 协议限制） | 12-26 14:44 | qa（S1-016 沉淀） |
| devops/candidate-build | +22 | S1-015 run 2 事故/资源/CSV 经验（引擎恢复阶梯、内存纪律、env 污染） | 12-26 14:19 | devops（S1-015 沉淀） |

## 定性（与审计 05 §2.2 一致）
- 差异全部为**追加式**经验文本，未发现权限放宽、身份变更或制度改写内容。
- 修改发生在 S1 执行过程中、未经评审、未回写仓库 → 实际行为无法由仓库基线复现（启动授权一.2 的「核对加载版本」未完全落实）。
- Gateway 缓存/热加载是否使某会话实际注入旧版未验证（审计 05 已声明）。

## 待组长裁决（不改现状）
1. 吸收回仓库：经验段落按角色整理成 PR（后续与归档分支同批评审）。
2. 或回退 Profile 至 main 基线（将丢失经验文本，本文件即其保全副本）。

## 校验值索引
逐文件 SHA-256 见本目录 source-governance-snapshot.md 生成命令可复算；Profile 侧路径 C:\Users\lch\AppData\Local\hermes\profiles\<role>\skills\<name>\SKILL.md。
