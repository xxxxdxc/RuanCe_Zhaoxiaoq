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

## 项目目录导航

- **参与研发**　从 [AGENTS.md](AGENTS.md) 确认当次任务入口与权限，按 [SDP.md](SDP.md) 查看当前 D1 准备、正式 Sprint 及各自的分支和验收门槛。[Product Backlog](product-backlog.yaml) 存团队目标和版本化候选，分工与准备自查见 [六人填写导航](agents/README.md)。
- **查平台原理或轮次证据**　[doc/](doc/) 是平台技术文档入口，提供架构、部署、模块和基线说明。[docs/](docs/) 是李佳雨维护的团队共享知识库。[templates/](templates/) 提供待填格式，[sprints/](sprints/) 保存各轮入口及实际产物索引。按实际证据判定各轮进度。
- **选测试入口**　[script/test/](script/test/) 是平台测试和回归入口，[script/simulation/](script/simulation/) 提供仿真验证脚本，[script/check/](script/check/) 提供工程规则检查；[治理自检](script/governance/README.md)执行 [tests/governance/](tests/governance/) 的离线规则样例。真实服务、候选构建、Hermes 调度和人工验收各需对应运行证据。[tests/index.md](tests/index.md) 索引测试资产。
- **改模块**　平台代码在 [deliverable/](deliverable/)。从所属模块的概览开始阅读。可查[核心平台](deliverable/core/doc/overview.md)、[协议接入](deliverable/connectivity/doc/overview.md)、[边缘运行](deliverable/edgeruntime/doc/overview.md)、[产品服务](deliverable/productservices/doc/overview.md)和 [Web 控制台](deliverable/webconsole/doc/overview.md)。

```text
.
├── AGENTS.md                     研发入口、任务阅读顺序与权限边界
├── SDP.md                        项目开发流程、质量门槛与治理
├── product-backlog.yaml           产品目标与带版本候选
├── agents/                       五个 Hermes Profile 的仓库配置源
│   ├── README.md                 六人分工、准备提交与自查入口
│   ├── scrum-master/             夏章程，规划、调度、合并核验与复盘
│   ├── architect/                郝建文，需求、契约与架构
│   ├── developer/                张小桐，测试驱动实现及开发检查
│   ├── qa/                       谢和泳，测试冻结、RED 与独立复测
│   └── devops/                   廖晨皓，宿主机、构建和交付
├── docs/                         李佳雨维护的团队共享知识库
│   ├── adr/                      架构决策记录
│   ├── architecture/             团队架构知识
│   ├── domain/                   仿真领域知识
│   └── lessons/                  质量经验与复盘知识
├── standards/                    项目规则与数据契约
│   ├── architecture.yaml         架构约束定义
│   ├── permissions.yaml          角色权限约定
│   └── schemas/                  Backlog、交接、冻结、候选及验收格式
├── templates/                    轮次工作和证据记录的待填模板
│   ├── sprint/                   计划、设计、测试、复盘和轮末报告
│   ├── handoff/                  交接信封、冻结清单和 RED 记录
│   ├── evidence/                 候选标识与证据布局
│   └── acceptance/               人工验收与质量度量格式
├── sprints/                      按轮次归档产物及证据索引
│   ├── S1/                       首轮入口
│   ├── S2/                       第二轮入口
│   ├── S3/                       第三轮入口
│   └── S4/                       第四轮入口
├── script/                       构建、部署和验证脚本
│   ├── governance/               骨架与治理契约离线检查
│   ├── simulation/               仿真验证和算例脚本
│   ├── check/                    命名、接口和源码规则检查
│   ├── test/                     平台功能检查与回归脚本
│   ├── deploy/                   启停、部署、冒烟与 Compose 配置
│   ├── database/                 数据库维护脚本
│   ├── gen/                      工程生成脚本
│   └── templates/                脚本使用的配置模板
├── tests/                        项目测试资产索引及治理用例
│   └── governance/               D1 离线自测的合成用例
├── .github/                       GitHub 工作流与审阅格式
│   ├── workflows/                平台 CI 与 D1 骨架 CI
│   │   ├── ci.yml                 平台 CI 配置
│   │   └── d1-foundation.yml      D1 离线自检配置
│   └── pull_request_template.md   PR 审阅模板
├── doc/                           原技术文档、部署与开发基线
└── deliverable/                   平台源码与模块文档
    ├── core/                      核心平台与服务端
    │   └── doc/overview.md        核心平台概览
    ├── connectivity/              协议接入和网关
    │   └── doc/overview.md        接入模块概览
    ├── edgeruntime/               边缘运行时
    │   └── doc/overview.md        边缘模块概览
    ├── productservices/           产品服务与外部服务适配
    │   └── doc/overview.md        产品服务概览
    └── webconsole/                Web 控制台
        └── doc/overview.md        前端模块概览
```
