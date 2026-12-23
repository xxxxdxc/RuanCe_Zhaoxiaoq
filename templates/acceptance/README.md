# 人工验收原单与受控副本

人工验收与质量度量负责人（团队共享知识库维护人）维护本区与[团队共享知识库](../../docs/README.md)。先按[参考值与质量度量模板](quality.md)登记独立来源与复算口径，再用[验收记录模板](record.template.json)登记结果和复验。

由指定人工验收人在同一构建实操，逐条记录输入、步骤、预期、实测、证据和缺陷。飞书原单只能由本人签署，复验新增记录并引用前次退回原因。

按 [验收格式](../../standards/schemas/acceptance.schema.json) 核对 [候选标识](../../standards/schemas/candidate.schema.json)。decision 映射为 passed 通过、returned 退回、pending 待验证。reviewer_ref 仅用于受控身份校验。公开报告只留脱敏索引。

格式及版本匹配不等于真实授权。独立身份和原单不可核验、存在阻塞缺陷、QA 未通过或实时版本变化时停止。不得凭本地 JSON 自动批准或合并。
