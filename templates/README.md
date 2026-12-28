# 模板使用顺序

1. 在当前工作目录之外的受控归档工作区，按 [目录提案](evidence/README.md) 复制需要的 [文档](sprint/)。模板均未执行。
2. 在看板建立 [通用交接](handoff/envelope.template.json)。QA 交给 Developer 时另附 [RED 复核](handoff/red.template.json) 和 [冻结清单](handoff/freeze.template.json)。
3. 由 DevOps 从构建事实填入 [候选标识](evidence/candidate.template.json)。李佳雨本人实操后通过[专属 SM 对话](../agents/scrum-master/evidence-reader/dialogue.md)报告结果，Reader 独立回读。
4. 文件名为 *.template.json 的内容故意留空，不满足实际记录的 [schema](../standards/schemas/)。只将通过校验并核验来源的实例放入归档，禁止用占位值放行。
