---
name: merge-check
description: 区分准备与正式 PR，回读人工验收和实时版本后生成无副作用的合并前判定。
---

# 核对合并前条件

**触发与输入**　准备 PR 请求审阅，或收到李佳雨对正式候选的独立人工验收结论。以 [SDP](../../../../SDP.md) 6.2.3、7.4、[权限](../../../../standards/permissions.yaml)、[候选清单](../../../../templates/evidence/candidate.template.json)及[SM 验收对话](../../evidence-reader/dialogue.md)为准。

1. 从仓库实际 PR 页面或已授权的 GitHub 只读工具回读目标及 PR 类型。准备 PR 应指向 `setup/d1-foundation`，交准备审阅，保留骨架和角色自检结果。正式 PR 应指向 `main`，继续逐项检查。
2. 从 DevOps 构建清单、独立 QA 原始报告和独立 Reader 核实的 SM 对话入站原件回读轮次、PR、head_sha、base_sha、tested_sha、build_id、artifact_hash。核查每份记录均可访问，QA 报告覆盖同一候选及必选 AC，阻塞缺陷已关闭。核对入站消息来自李佳雨本人的专属 Windows 身份和授权登录会话、最新有效结论为通过、时间处于该候选构建及 QA 复测之后。核对所有必选 AC 的展示步骤、预期与本人结论。使用独立批准的身份映射和真实会话来源；手工摘抄的字段仅供离线核对。
3. 实时读取 PR 编号、head/base、分支保护、操作者身份和授权范围。核对 QA 冻结分支来源，使用 `git merge-base --is-ancestor <test_sha> <head_sha>` 检查精确提交，检查 PR 确实包含测试提交与后续实现。核对绑定 head 的 Architect 阶段②评审、未决阻塞意见及冲突。取受保护分支对应的必需检查列表；逐项核对最新运行的链接、实际 checkout SHA、规则版本和状态，任一失败、待定、缺失或跳过即暂停。独立核对集成提交来自该 head/base，实际集成验证通过；记录树及产物摘要的来源。
4. 核对独立 Scrum Master 身份、保护已开启、保留提交历史的方式、预期 head 条件及能锁住目标 base 的保护或串行机制。整理只读 [离线快照](../../checks/README.md)并运行检查。通过只形成核验记录。实际权限、实时读证和锁是否有效需在宿主机单独证明。发现 head 或 base 移动、换包、冲突修复或重新集成，撤销旧核验，从失效阶段重跑检查、构建、复测和人工验收；权限和保护不明则保持暂停，交组长及 DevOps。
5. 在 `sprints/<Sprint>/runs/<任务号>/<运行号>.md` 保存合并核验记录及受控索引，更新 `review.md` 的相关版本与判定，拒绝原因交 [异常处理](../blocker-resolution/SKILL.md)。本技能与检查器只读。正式获授权的流程如有后续合并，由独立 SM 身份在保留保护和版本条件下执行；执行前重读 PR 和授权。已有合并时记录 merge_sha、原 PR、五项标识、验收单和时间，交 DevOps 对比 `git rev-parse <merge_sha>^{tree}` 与 `git rev-parse <tested_sha>^{tree}`（Shell 中引用完整参数），再在 main 上构建、冒烟和回归。树不一致或主线验证失败时暂停下轮，按 SDP 7.5 处置。发布授权由组长另签。
