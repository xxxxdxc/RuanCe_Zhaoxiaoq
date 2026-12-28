# 实现说明

维护角色　Developer

轮次、任务及输入版本　S1 / S1R-03（看板 t_1ded8dfb，修复 AUD-09 PII 日志脱敏（AC04）与 AUD-10 run_id 请求级关联）；输入为 QA S1R-02 有效 RED（t_1d933119，17 用例 = 7 RED + 10 GREEN）、test_sha `c3c9f9b3a3fe13741bb8c83c144f2f0f41dcfab3`（r3 冻结 @ test/s1-remediation-r3 c3c9f9b，清单 freeze-s1-remediation-r3.json @ bb5b21e）、S1 r2 契约口径（api-contract §3.1 生成时机、SAD §3.4 失败路径可关联、SRS AC04 通用脱敏）。

## 关联任务、PR、基线与测试 SHA

- 关联任务: 看板 t_1ded8dfb（父卡 t_1d933119 S1R-02 已完成，单机串行合规；子卡 t_16f70478 S1R-04 将本分支列为集成序列最后一项）。
- 分支: `feat/s1r03-pbi001-pbi004-nine-node` 命名约定的整治版 `feat/s1r03-pii-runid-correlation`（本地，未推送——SM 禁推条款 2026-12-28，推送由 SM 报组长批准）。PR 随合并授权由 Scrum Master 走流程。
- 分支基点: `f903e4a1e33f2bad13575c39d369a48ff892f210`（feat/s1-008 head，已含 S1-007 全部；与 QA RED 判定候选同 SHA）。
- `test_sha`: `c3c9f9b3a3fe13741bb8c83c144f2f0f41dcfab3`（r3 冻结）。4 个新增测试文件以 `git checkout c3c9f9b -- <path>` 原样检出，HEAD blob 内容 sha256 与清单逐位一致（2228f0ab/0d827828/6881e559/2ae4968a）；r2 冻结文件零改写（HEAD 与基点零差异）。run.sh 处理偏离见下。

## 失败复现、最小实现与 GREEN 记录

RED→GREEN 全记录见 [runs/S1R-03/run-1.md](runs/S1R-03/run-1.md)（逐层命令、退出码、原始日志索引）。要点：

- RED 复现（实现前）：L3 9 用例 **3 失败**（PII INFO/WARN×2 + 内核失败路径 run_id×1，失败文本与 QA 同文）、L4 7 用例 **3 失败**（404 run_id 不可关联 + 授权/403 日志邮箱原文×2；28180 候选链只读复现）、L5 **1 失败**（预览区原文渲染邮箱）——7 条与 QA S1R-02 逐条同名单。
- AUD-09（→GREEN）：新增 `SimulationUserRefMasker`（SHA-256 截 12 hex 稳定 userRef）；控制器 INFO/拒绝 WARN/失败 WARN 三处日志改 userRef；前端 `mask-account.ts` 白名单演示名 + 通用掩码，预览区登录状态不再渲染邮箱原文；响应面保持零邮箱。
- AUD-10（→GREEN）：run_id 前移至收到请求时、调用服务前；失败路径 catch-log-rethrow（原样重抛保状态映射）；SLF4J MDC（key `run_id`）把 run_id 带进 `SimulationService` 内核派发日志行——**服务公共签名 `run(String)` 不变**（冻结 L3 以单参 stub/verify 定契约）；请求体伪 run_id 忽略维持。
- 自有单测（非冻结，显式命令运行）：`SimulationUserRefMaskerTest` 6/6、`script/test/simulation-mask-account.test.mjs` 3/3（vm harness 沿 L2 模式）。
- GREEN：L3 冻结 9/9 + 自有 6/6；应用模块注册测试回归 **46/46**；L4 真实 API **7/7**（本卡 28195 实例，devops .venv-sim 只读引用）；L5 E2E **1/1**（本卡 3011 preview→28195）。17 条 r3 用例全绿、0 跳过。

## 重构差异、复跑、单测、Lint 与架构结论

- 重构: 评审结论=最小单路径实现无行为性重构空间（掩码单工具类、run_id 单点 mint、MDC 单键；MDC key 双处字面量为 ARCH-01 约束下既定设计）。无独立重构提交；评审后复跑 L3 15/15、L4 7/7、L5 1/1（`logs/*-refactor-rerun.out`）。
- 架构 Lint（ARCH 规则 v1，`bash script/check/architecture.sh --base f903e4a`）: ARCH-01/02/03 全部 通过（`logs/check-architecture.out`；检查前运行残留目录按「移出→检查→原位移回」处置，字节未动）。
- scope: `bash script/check/scope.sh --base f903e4a --allow <10 glob>` → exit 0（12 改动文件全命中；`logs/check-scope-pre-evidence.out` / 终态 `logs/check-scope-final.out`）。
- typecheck: webconsole `pnpm -F webconsole typecheck`（vue-tsc）exit 0；dist 全量重建 exit 0。

## 影响范围、回滚与未验证项

- 改动文件（12，vs 基点）: 产品 5——`controller/SimulationController.java`、`controller/SimulationUserRefMasker.java`（新）、`service/simulation/SimulationService.java`、`views/preview/mask-account.ts`（新）、`views/preview/simulation.vue`；测试 5——QA r3 原样检出 4（PiiMasking/RunIdCorrelation java + L4 mjs + L5 e2e mjs）+ 自有 2（MaskerTest java、mask-account mjs）及 run.sh 注册行（计 12 文件合计）；记录 `sprints/S1/implementation.md`、`runs/S1R-03/*`。受保护路径零触碰。
- run.sh 偏差: 本分支 run.sh = S1-007 版 + r3 注册行（≠ 清单冻结 blob e154aee6…，差异=且仅=S1-007 hunks；QA r3 分支的 run.sh 基于 S1-007 前的 QA 线，整体 cherry-pick 必冲突）。冻结断言零改动；S1R-04 按预定裁决（S1-007 保留 + 注册行）机械合并。
- 回滚: revert `ea55685` + `a4d5ff5` 即回基点语义；无数据/配置迁移。
- 未验证项与移交: L1/L2/r1-r2 既有 L4/E2E 冻结套件本卡未跑（改动不触及对应资产；最终全套验证由 **S1R-06 在 S1R-04 统一集成候选**执行）；`SimulationUserRefMaskerTest` 与 mask-account mjs 登记 run.sh（维护方，现显式命令运行）；401 附加发现三项（refreshToken→500、裸 token→404、401/11 文案）维持 QA S1R-02 移交状态；展示层观察项（外壳账号菜单邮箱、权限授权页业务数据邮箱）移交 Architect 口径确认；验证期实例停止实测=Windows 链杀限制下孤儿进程留档运行（core 28195 winpid 19736、preview 3011 winpid 35264，测试端口不涉验收链，taskkill 处置配方移交操作方，详见 run-1.md §6）；28180 验收链全程只读未动。
