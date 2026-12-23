# 归档布局提案

D1 只生成演练记录。正式归档位置经审批后使用独立的 evidence 工作区，禁止把验收报告追加回已锁定的产品 PR。证据分支不合入 main。每次写入以新提交保留旧版本，索引使用不可变版本。

```text
runs/D1-<场景>/<运行号>.md
sprints/<轮次>/
  plan.md  srs.md  sad.md  api-contract.md  test-cases.md
  implementation.md  deployment.md  trace.md  review.md
  retrospective.md  sprint-report.md
  runs/<任务号>/<运行号>.md
  builds/<构建号>/
    manifest.md  candidate.json  test-report.md
releases/<版本>/index.md
```

从 [模板集](../sprint/) 按需实例化。test-plan 纳入 plan，run 按运行号归档，adr 归档至 docs/adr。候选清单同时记录 [机器可读取的标识](../../standards/schemas/candidate.schema.json)，同源生成，避免手填两份。每轮从 AC 抽查是否能找到测试、提交、构建、人工验收与复盘并反向定位。

发布索引登记轮次、PR、候选、merge_sha、合并前后代码树、主线验证、审批引用和恢复入口。所有组内敏感信息保留在受控环境，公开仓库只留脱敏索引和校验值。
