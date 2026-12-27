## 复盘候选改进项（S1 复盘时登记，来源 S1-011 决定 comment_id 17）
- lefthook 配置死布局：deliverable/webconsole/src/lefthook.yml（27332bc 原版导入）定义的 pre-commit/commit-msg/post-merge 钩子在 monorepo 布局下从未生效（lefthook 仅在 git 根解析配置）；prepare 钩子在任意全新 pnpm install 时向共享 .git/hooks 写入污染。候选方向：配置提至仓库根启用 commitlint，或显式移除 prepare。均须单独评审。现状处置：接受并记录（doc/build-from-source.md，S1-014）。

## S1 看板状态快照（2026-12-25 24:00 SM 登记）
- 完成：S1-001..007、S1-011（架构评估）；S1-006 RED passed（21 RED 指向 PBI-001/004 r1，test_sha 0e4e581…）。
- 运行中：S1-008 实现（t_f5f7d12a，developer）。
- 就绪/排队：S1-012 QA RED（t_0c747587）→ S1-013 实现（t_cf6063a5）→ S1-014 文档（devops）。
- 编号映射：S1-011/012/013 原编 S1-008/009/010（t_3c3e78cb worker 派发撞号，SM 改号，comment #14-16）。
- 版本备注：S1-007 修复分支 feat/s1-007-deploy-chain-fixes @2c9b40a 与 S1-013 分支 feat/s1-010-worktree-build-fixes 均本地未合入；合并顺序由 SM 统一安排（pnpm-lock.yaml 与 script/test/run.sh 为热点）。

## S1 候选验收包（2026-12-26 15:05 SM 整理）
- 候选版本：f903e4a1e33f2bad13575c39d369a48ff892f210（build_id S1-015-B2；app 镜像 47a453d46fda、webconsole 镜像 dbc5d7ff9765；源分支 feat/s1-008-pbi001-pbi004-nine-node，含 S1-007 修复）
- 部署形态：demo 栈（infra 7 容器 + webconsole 28200）与 dev 栈（infra 8 容器 + core 28180/transport 28181 + 宿主机内核 .venv-sim）
- 测试结论：QA 冻结测试 r1 0e4e581 L1-L4 48/48 GREEN；E2E r2（17b237db）6/6；r1 原版与 SC29 测试缺陷记录保留（修订 test/s1-005-nine-node-metadata-r2 @549dcb3）
- 独立参考：Bus 5 = 336.5379 kV（0.975472 p.u.），reference_pypower.json SHA-256 e81c9c78…a443；run_id 实测 c702bf69-a6c3-433a-b5a3-5d2cc63b5092（UUIDv4）
- 证据索引：s1-control/evidence/{S1-004,S1-006,S1-016}.json；qa 树 runs/S1-016/run-1.md；devops 树 runs/S1-015/run-1.md、candidate.json
- 待人工验收项（建议）：①浏览器打开 webconsole（demo 28200）核对九节点电压表（2 位 half-up，Bus 5=336.54）与 run_id/收敛证据展示；②dev 实例登录 tenant 运行算例核对页面与 API 一致；③customer 账户验证 403 提示；④对照 SRS r2 AC01-AC05 逐条勾验
- 合并顺序（SM 预排）：1) feat/s1-007（2c9b40a）→ 2) feat/s1-008（f903e4a，含前者）→ 3) feat/s1-013（4397cc8）→ 4) integration/d1-devops（a574022 文档 + e2ccaef 部署记录）→ 5) QA 修订分支 test/s1-005-nine-node-metadata-r2、test/s1-012-build-gitcommitid-r2 随对应实现；S1-017 分支完成后再排
- 阻塞依赖：推送需宿主机凭据（agent push 实测挂起）；人工验收由组长/验收人实操

## S1-017 收口（2026-12-26 16:20）
- feat/s1-017-edge-schema-install（本地）：install-edge.sh 接入安装链 + xinfra do_seed 守卫；RED 14 失败（基线树）→ GREEN 24/24；env 消毒取证（edge.env 循环覆盖成立，残留宿主键穿透仅键名级）。
- 合并顺序第 6 位（在 S1-013 之后均可，文件与 S1-007/S1-008 不相交）。
- 看板状态：S1 全部 13 张卡 done（S1-001..017 含改号）。剩余关卡＝人工验收 + 推送/PR/合并（均需组长侧动作）。
