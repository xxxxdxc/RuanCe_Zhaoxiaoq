# 环境故障不是 RED（样例）

> 样例，不是 Sprint 证据；实际分类与处置以当次运行日志和缺陷/交接记录为准。

## 场景

基线或候选复验时环境不可用，测试框架明确跳过或 setup 阶段异常，未触达目标行为断言。例如：

- 后端不可达时 `simulation-nine-node-api.test.mjs` 用 `t.skip(skipReason)` 报告跳过；
- 前端/Playwright 不可用时 `simulation-nine-node.e2e.mjs` 用 `t.skip(envFailure)` 报告跳过；
- `script/test/run.sh sim` 缺 pytest/pandapower 时打印 `skipped:` 并以 0 退出；
- 冷启动 `allowedPermissions` 超过 5s 导致 `/403`（OBS-01）。

## 判定（SDP 5.3）

| 现象 | 归类 | 处置 |
|---|---|---|
| API 层 `t.skip`（后端不可达） | 环境故障 | 不写 RED，不记 executed/passed；转 DevOps（廖晨皓）修环境后原样重跑 |
| E2E 层 `t.skip(envFailure)` | 环境故障 | 同上 |
| `run.sh sim` 输出 `skipped:` 退出 0 | 环境故障 | 不计入 executed；补齐依赖后重跑 |
| OBS-01 冷启动 `/403` | 已知观察项 | 重跑确认是否稳定出现；稳定复现再按缺陷流程处理，不直接算功能 RED |
| 断言失败但同一日志存在环境错误 | 先按环境故障 | 修环境重跑；重跑仍以目标缺失断言失败才写有效 RED |

有效 RED 的样例见 [valid-red.sample.json](valid-red.sample.json)：健康基线 + 新测试提交，失败断言点名缺失行为（如「成功结果必须包含 buses 数组」）。

## 实测：跳过不能凑覆盖率

在包含 `b9773b1` 的工作区用 `results.s1-03.api-skipped.json`（把 API 层 5 个 ID 从 executed 移入 skipped）运行 `freeze.py`，退出码 1：

```
[3] 冻结用例执行范围
  FAIL 缺失执行: 真实 API 成功响应包含完整九节点、60 Hz 与一致的 Bus 5（SC31-01/TC-SC31-01）
  FAIL 缺失执行: 九节点逐项与独立参考值相对误差均 ≤ 0.5%（SC31-02 / SC02）
  FAIL 缺失执行: 连续五次真实运行均成功、无追加且每节点电压稳定（SC05 / AC04）
  FAIL 缺失执行: Bus 5 旧查询语义保持兼容（SC31-03 / SC03）
  FAIL 缺失执行: 请求校验与鉴权保持原语义：400/404/401（SC33 / SC36）
  FAIL 被跳过: 真实 API 成功响应包含完整九节点、60 Hz 与一致的 Bus 5（SC31-01/TC-SC31-01）
  FAIL 被跳过: 九节点逐项与独立参考值相对误差均 ≤ 0.5%（SC31-02 / SC02）
  FAIL 被跳过: 连续五次真实运行均成功、无追加且每节点电压稳定（SC05 / AC04）
  FAIL 被跳过: Bus 5 旧查询语义保持兼容（SC31-03 / SC03）
  FAIL 被跳过: 请求校验与鉴权保持原语义：400/404/401（SC33 / SC36）

结果: 违规 10 项（退出码 1）
```

同一 ID 同时在 executed 与 skipped 按「被跳过」拒绝；只在 skipped 时同时报「缺失执行」与「被跳过」。环境修好后用真实运行结果替换 results 文件重跑，不修改冻结清单。
