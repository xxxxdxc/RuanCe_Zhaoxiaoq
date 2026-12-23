# 软件测试与质量保证 · SConnect 电网仿真项目

本仓库用于六人小组课程作业。开发起点是老师提供的物联网平台 `sconnect-4.4.1-SNAPSHOT`。小组将在平台中新增“仿真工程师”角色，接入一款开源电网与电路仿真工具，让用户能在控制台提交算例并查看计算结果。

小组先人工走通一个算例的需求、测试、开发与验收，再搭建项目经理、需求分析、开发和测试四类 Agent。在后续 3～5 个 Sprint 中，以测试驱动开发，保留原有功能的回归结果、新功能的验证证据，以及每个版本的质量改进记录。

## 小组维护准则

**所有组员通过 Pull Request（PR）向组长提交改动。只有组长审核并合并到 `main`。** 代码、测试、文档和 Agent 配置都走同一流程。组员只向自己的任务分支推送提交。

1. **开始任务。** 从最新 `main` 创建任务分支，一个分支围绕一项可验收的改动。分支名可用 `feat/simulation-role`、`test/grid-case` 或 `docs/test-plan`。
2. **开发和自测。** 功能改动先写能描述预期行为的测试，再实现并运行相关回归用例。提交前检查差异，只纳入本任务的文件。密钥、个人账号配置和本地运行产物留在本机。
3. **发起 PR。** 在 GitHub 选择目标分支 `main` 和自己的任务分支，按模板写明改动目的、验收条件、测试命令与实际结果，列出尚未验证的部分。页面改动可附截图，仿真计算可附算例与参考值。请求组长 [@xxxxdxc](https://github.com/xxxxdxc) 审核。
4. **处理评审。** 组长提出修改意见后，在原分支继续提交，PR 会自动更新。由组长核对验收条件、测试结果和相关检查，决定是否合并。组员开始下一项任务前先同步 `main`。

首次参与时先克隆仓库。下面以负责“仿真工程师角色”的同学为例：

```bash
git clone https://github.com/xxxxdxc/RuanCe_Zhaoxiaoq.git
cd RuanCe_Zhaoxiaoq
git switch main
git pull --ff-only origin main
git switch -c feat/simulation-role
```

完成修改和测试后，用 `git diff` 检查改动，用 `git add` 选择本次文件并提交，再运行 `git push -u origin feat/simulation-role`。随后在 GitHub 点击 **Compare & pull request**。

## 源码与文档入口

| 位置 | 用途 |
| --- | --- |
| [原版平台说明](SCONNECT.md) | 老师源码包随附的 README，包含模块划分、目录说明及运行入口 |
| [deliverable/](deliverable/) | 平台核心、协议网关、Web 控制台、边缘运行时和外部服务适配模块 |
| [部署说明](doc/deployment.md) · [测试脚本](script/test/) | 启动原平台、盘点已有检查和建立回归基线的起点 |
| [源码贡献规范](CONTRIBUTING.md) · [PR 模板](.github/pull_request_template.md) | 修改平台代码时的工程约定和提交评审说明 |
| [D1 六人填写导航](agents/README.md) | 准备类 PR 的角色入口、模板和自查 |
