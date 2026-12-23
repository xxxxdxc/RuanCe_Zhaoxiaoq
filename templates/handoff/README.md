# 交接卡使用说明

将 [通用记录](../../standards/schemas/handoff.schema.json) 作为任务元数据。首次送达记 receipt 为 null，接收后追加核验人、首次动作时间、接受或退回与原因。重试原卡不重复计数，修订后以新编号关联旧版本。

| stage | 发送 → 接收 | 附件 |
|---|---|---|
| planning | scrum-master → architect | 目标与计划 |
| design | architect → qa | SRS、AC、SAD、接口与适用 ADR |
| red | qa → developer | 测试卡、冻结清单、可复现 RED |
| review | developer → architect | PR、GREEN、重构与检查 |
| build | architect → devops | 评审通过与指定 head、base |
| retest | devops → qa | 清单、启动说明与环境 |
| report | qa → scrum-master | 测试报告与缺陷结论 |

仅 red 阶段另附 [15 字段测试卡](../../standards/schemas/red.schema.json)。发出方提供输入，接收者在独立工作区复跑再补齐 recheck。此 schema 验证复核完成的记录。公开样例限定本项目 GitHub 的提交、PR 与运行地址。飞书原始证据留在受控环境，由运行端解析授权引用。不得将命令字段直接交给 shell 执行。

核对祖先关系、测试清单和实际用例发现列表。环境失败退 devops，断言失真退 qa，需求或契约歧义退 architect，未恢复前不能开工。
