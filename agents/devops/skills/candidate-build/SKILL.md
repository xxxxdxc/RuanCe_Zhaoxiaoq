---
name: candidate-build
description: 评审通过后制作可复现候选
---

# 评审通过后制作可复现候选

输入为评审通过的版本、运行环境与测试计划。先读取任务关联的版本与证据，核对授予本角色的 Git、看板和校验工具权限。

1. 读 [宿主机准备](../../runtime.md) 和任务指定的测试计划。在独立检出根目录按[候选版本核验](../../../scrum-master/checks/README.md#候选版本核验)对 build 信封运行 `-Gate candidate`，复核批准范围、父链、冻结修订和文件。记录构建工具版本及候选的 base、head 和待测 SHA。
2. 按 [单机运行与恢复](../../knowledge/single-host-recovery.md) 检查依赖、端口和隔离范围。分配唯一构建号，构建后计算产物摘要。执行冒烟、回归及受影响的检查，保留命令、退出码和失败或跳过原因。
3. 填 [候选清单](../../../../templates/evidence/candidate.template.json) 和 [部署记录](../../../../templates/sprint/deployment.md)，在 manifest.md 记录两份清单摘要与代码树。对 retest 信封运行同一版本检查并附构建目录和产物，核对后将受控的原始证据索引与同一构建交 QA 独立复核。重新构建时使用新构建号和摘要，并重新核对需要更新的证据。

**停止条件**　失败保存首个错误并按环境或代码分流，不出具通过结论。保留失败原件，禁止将示例填成执行结果。
