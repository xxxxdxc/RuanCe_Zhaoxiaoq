# 实现说明

维护角色　Developer

轮次、任务及输入版本　S1 / S1-007（看板 t_ae17a93c，部署链缺陷修复 D1–D4）；输入为 S1-004 run 8 缺陷证据（devops 工作区 `sprints/S1/runs/S1-004/`）、S1-006 QA RED 验证 passed 回传（t_53e47645）与组长修复授权；无 SRS/API 契约变更，无测试卡新增（本卡为部署链缺陷修复，按「测试先行：先写可复现失败的验证，再修复转 GREEN」执行）。

## 关联任务、PR、基线与测试 SHA

- 关联任务: 看板 t_ae17a93c（父卡 t_53e47645 已 passed）；缺陷来源 t_2784fb79 run 8；D5（demo 栈 JRE 无 python）已转 Architect，不在本卡。
- 基线 `baseline_sha`: `185efeda5fbf2e2630b4aac1e62ce420a00a772a`（S1-006 QA 验证提交，`git merge-base` 已核为本分支祖先）。
- `test_sha`: 不适用远端冻结测试提交——本卡验证对象为部署脚本与锁文件，测试先行产物为本卡自建的 `script/test/deploy/`（实现提交 `839bd0b559ab2983ef635650229ca536c61123c2` 内），RED 均在该实现提交的父基线代码上复现后转 GREEN。QA 冻结资产（tests/**、QA 树）零修改。
- 实现提交: `839bd0b559ab2983ef635650229ca536c61123c2`（branch `feat/s1-007-deploy-chain-fixes`；本地未推送 origin，凭据限制沿 S1-005 记录，交付以本地分支+本记录为准）。

## 失败复现、最小实现与 GREEN 记录

四项缺陷的 RED→GREEN 全记录见 [runs/S1-007/run-1.md](runs/S1-007/run-1.md)（含命令、退出码、原始日志索引）。要点：

- D1: `xcontainers-build.test.sh`（mock docker）基线 4 断言失败 → 修复后 5/5 过；端到端 `bash script/xcontainers.sh build` exit 0——app 镜像 5.23GB（基座层前缀比对证实 25-jre）、webconsole 镜像 105MB 同轮建成，构建输出全程可见。
- D2: `lockfile_integrity_check.py` 全量 1925 项对照 npmjs 元数据，基线 19 项不符（exit 1）→ `--fix` 只重写 19 项（未用 `--update-checksums`）→ 复核 1925/1925（exit 0）；`pnpm install --frozen-lockfile` exit 0；`pnpm run build:sconnect` 产出 dist；webconsole 镜像 `sconnect/webconsole:local`（105MB）完整构建成功。
- D3: `install-ports.test.sh`（stub java 转储安装器环境）基线 containers 场景 3 断言失败 → 修复后 8/8 过（28250/28150/默认三分支）。
- D4a: `generate-env.test.sh` 基线非法键泄漏 + compose config 拒绝 → 修复后 7/7 过（真实 `docker compose config` 接受全部生成 env 文件）。
- D4b: `run-gitcommitid.test.sh` 基线缺 skip 标志 → 修复后 4/4 过；`script/test/run.sh java` 同款检测，worktree 内 exit 0（插件阻断在验证中现场复现，excerpt 证据 `runs/S1-007/logs/D4b-mvn-test-plugin-failure.excerpt.txt`）。

新增开发单测: `script/test/deploy/{xcontainers-build,install-ports,generate-env,run-gitcommitid}.test.sh` + `lib.sh` + `lockfile_integrity_check.py`；套件入口 `script/test/run.sh deploy|lockfile`（deploy 已入 `all`）。未改动 QA 冻结资产。

## 重构差异、复跑、单测、Lint 与架构结论

- 重构: 无独立重构轮（缺陷修复为主，实现保持最小；测试装置在 RED 记录后修正过两处装置缺陷——`mktemp -d`、head 提取路径、`set --` 清位置参数、fixture 补 deploy.env——修正后 RED 均以缺陷本体原因重录，见 run-1.md「D1 RED 重录」说明）。
- 架构 Lint（ARCH 规则 v1，提交号 839bd0b559ab2983ef635650229ca536c61123c2，命令 `bash script/check/architecture.sh --base 185efeda`）:

```Plaintext
规则编号: ARCH-01
提交号: 839bd0b559ab2983ef635650229ca536c61123c2
检查命令与规则版本: script/check/architecture.sh --base 185efeda（ARCH 规则 v1）
结果: 通过
违规位置: —
修复提交: —
复检结果: 通过
证据链接: —

规则编号: ARCH-02
提交号: 839bd0b559ab2983ef635650229ca536c61123c2
检查命令与规则版本: script/check/architecture.sh --base 185efeda（ARCH 规则 v1）
结果: 通过
违规位置: —
修复提交: —
复检结果: 通过
证据链接: —

规则编号: ARCH-03
提交号: 839bd0b559ab2983ef635650229ca536c61123c2
检查命令与规则版本: script/check/architecture.sh --base 185efeda（ARCH 规则 v1）
结果: 通过
违规位置: —
修复提交: —
复检结果: 通过
证据链接: —
```

- scope: `bash script/check/scope.sh --base 185efeda --allow <见 run-1.md>` → exit 0，13 改动文件全部命中允许范围，受保护路径（standards/**、.github/**、tests/**、SDP.md、doc/baselines.md）未触碰（`runs/S1-007/logs/check-scope.out`）。
- freeze: 不适用——本卡无 QA 冻结清单交付物（QA 冻结资产零修改由 scope 检查佐证）。
- 脚本配对: `script/check/scripts.sh` exit 0。
- 跳过项: PowerShell 侧语法解析检查（无人值守审批门禁 PowerShell 执行；已人工复核，逻辑与 .sh 镜像）；`run.sh lockfile` 依赖外网 npmjs（本机可达，已跑）。

## 影响范围、回滚与未验证项

- 改动文件（13）: `script/xcontainers.sh`、`script/xcontainers.ps1`、`script/deploy/install.sh`、`script/deploy/run.sh`、`script/deploy/run.ps1`、`script/test/run.sh`、`script/test/deploy/*`（6 新增）、`deliverable/webconsole/src/pnpm-lock.yaml`；影响模块: 部署链（demo/开发实例启动、schema 安装、镜像构建、webconsole 依赖锁定）。
- 回滚: `git revert 839bd0b`（单提交）或在分支上回退；pnpm-lock 19 处 integrity 可由 `lockfile_integrity_check.py --fix` 单向重建，无其他生成物。
- 未验证项与移交: 见 run-1.md「未验证项、风险与移交」——镜像 `up --wait` 冒烟未跑（栈面验证属 devops 演练面）、run.ps1 语法检查被审批门拦截、deliverable 模块 build.sh 的 worktree 阻断与 pnpm prepare lefthook 副作用已建移交卡 **t_3c3e78cb**（Scrum Master 派发）、nginx 基础镜像经 daocloud 镜像源（同 digest）。
