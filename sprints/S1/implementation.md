# 实现说明

维护角色　Developer

轮次、任务及输入版本　S1 · S1-013（t_cf6063a5；SM 2026-12-25 23:55 由原编号 S1-010 改号）· 输入：S1-011 处置决定（t_f008ffce comment_id 17）、S1-012 冻结测试与清单（t_0c747587，test_sha `7bfd45e647ee350b6307f23fe132cf939beea005`）、基线 `185efeda5fbf2e2630b4aac1e62ce420a00a772a`（GOAL-001 r2 授权）。

## 关联任务、PR、基线与测试 SHA

- 关联：S1-011（决定）→ S1-012（QA RED + 冻结清单）→ 本卡 S1-013；移交 SM 移交卡 t_3c3e78cb 收口。
- `baseline_sha`：`185efeda5fbf2e2630b4aac1e62ce420a00a772a`。
- `test_sha`：`7bfd45e647ee350b6307f23fe132cf939beea005`（本地分支 test/s1-012-build-gitcommitid 测试资产 tip；以 cherry-pick `8bfb4a8`、`7bfd45e6`、`80923bc` 三提交原样检出，零修改；D1 本地演练无远端，同 QA 侧凭据限制）。
- 分支：`feat/s1-013-worktree-build-fixes`（自基线 185efeda 新建；卡片正文旧名 feat/s1-010-worktree-build-fixes 按 SM 改号说明改用新任务号，避免与撞号历史混淆）。D1 本地演练未推送 origin（凭据限制沿 S1-005 记录），合并由 SM 授权。
- 实现提交：`0630455cfd1763c79ef94fd6d5ed1fc7e7b9da66`（四份 build.sh）；证据提交见 runs/S1-013/run-1.md「提交」节。

## 失败复现、最小实现与 GREEN 记录

- RED 复现（动手前）：`bash script/test/deploy/build-gitcommitid.test.sh`（原样命令）→ **7 断言 5 失败、exit 1**，失败断言与 QA 归档签名逐条一致（worktree×4 + `MAVEN_GITCOMMITID_SKIP=true` 强制×1）。日志 `sprints/S1/runs/S1-013/logs/RED1-frozen-test.out`。
- 复现中发现并验证的环境事实：本机 MSYS bash 不解析 Windows 风格 PATH 项（探针实测 `/d/…` 可解析、`D:/…` 与 `C:/…` 均不可），冻结测试的 `cygpath -m` PATH 前缀因此不生效，stub mvn 被绕过、真实 mvn（本机损坏的 sh 包装）顶替执行——任何 build.sh 内容下都得到同样的"5 失败"签名。为让测试文档前提（"mvn 为 stub，不触 Java"）真实成立，另以环境修正方式（cygpath -m→-u 垫片 + 对测试进程树恢复 MSYS 参数转换，**不改冻结测试文件与断言**）复跑：QA 分支 @80923bc（实现前）`RED1b-frozen-test-working-stub.out` 同为 5 失败 exit 1，证明 RED 判据与机制双重成立；本分支实现后 `GREEN1-frozen-test.out` **7/7 通过 exit 0**。该可移植性缺陷移交 QA 修订（建议仅对 PATH 项做 `cygpath -u` 转换），原版冻结测试保留未动。
- 最小实现（提交 0630455，仅 S1-011 允许清单内四份文件）：`deliverable/{core,connectivity,webconsole,edgeruntime}/script/build.sh` 在 mvn 调用前内联自包含 `gitcommitid_skip_args()`——`MAVEN_GITCOMMITID_SKIP=true|false` 显式覆盖优先；否则 worktree 检测（`git rev-parse --path-format=absolute --git-dir` ≠ `--git-common-dir`，bash 内建 cd 后取绝对路径比较）成立时为 mvn 追加 `-Dmaven.gitcommitid.skip=true`；普通检出不加参数（调用点用 `${skip_args:+…}` 保证空值零参数）。语义与 S1-007 `gitcommitid_skip_args()`（2c9b40a，只读参照）完全一致；不 source 未合入分支代码，不动 pom，不动 npm 分支，四份脚本保持同构（core 与 edgeruntime 逐字节相同）。未新增开发单测（行为单测即 QA 冻结用例；未改动 QA 冻结资产——`freeze.py --example` 两文件摘要 OK）。
- GREEN：冻结测试 7/7 exit 0（GREEN1）+ 重构复跑 GREEN1b exit 0；真实 Maven（D1 环境垫片直调 mvn.cmd，Maven 3.9.14 + JDK 25.0.1）：
  - worktree 内 `bash deliverable/edgeruntime/script/build.sh`（自带 git-commit-id 插件的模块全 reactor）→ **exit 0，BUILD SUCCESS**（GREEN3，Total time 01:11）；
  - QA RED2 同款命令 + build.sh 所供参数：`mvn.cmd -f …/core/src/application/pom.xml -DskipTests package -Dmaven.gitcommitid.skip=true` → exit 0（GREEN2）；不加参数的同款命令 → exit 1 于 `git-commit-id-maven-plugin:5.0.0:revision … Could not get HEAD Ref`（NEG1，D4b 现场逐字同款）。

## 重构差异、复跑、单测、Lint 与架构结论

- 重构差异：**无代码重构**——S1-011 决定明确"四份 build.sh 内联同款自包含检测"，四份重复是该决定的刻意形态；抽公共函数需引入共享脚本或 source 未合入分支，均被决定排除。重构轮为无差异复跑：GREEN1b 7/7 exit 0。
- 架构 Lint（SDP 6.1.3 复检，提交 0630455，命令 `bash script/check/architecture.sh --base 185efeda`，ARCH 规则 v1）：ARCH-01 通过／违规位置 —／修复提交 —／复检通过；ARCH-02 通过／—／—／通过；ARCH-03 通过／—／—／通过。exit 0（本机 `git status` 清洁约束以临时移出运行期 pid 目录、事毕字节级还原方式满足，见 run-1.md；运行中实例未受任何影响）。
- `bash script/check/scope.sh --base 185efeda --allow 'deliverable/*/script/build.sh' --allow 'script/test/deploy/**' --allow 'sprints/S1/**'` → exit 0（12 个改动文件全命中，受保护路径零触碰）。
- `bash script/check/scripts.sh` → exit 0（脚本配对一致）。
- `python3 script/check/freeze.py --manifest sprints/S1/freeze-s1-012-build-gitcommitid.json --example` → exit 0（2 冻结文件摘要 OK；`--self-test` 16/16 通过）。正式 `--base/--results` 绑定校验留待 QA 复核（同 S1-008 先例）。
- 跳过项：`script/test/run.sh java` 未跑——本卡零 Java 改动，且冻结测试按 S1-011 决定不注册进总入口（待 S1-007 合入后 SM 统一安排）；主仓库普通检出构建产 git.properties 阴性对照属 QA 回归必测三点（S1-011 决定），未在本机主仓库构建以免污染共享工作区。

## 影响范围、回滚与未验证项

- 改动文件：四份 `deliverable/*/script/build.sh`（实现，114 行新增/4 行删除）+ QA 资产原样检出（script/test/deploy/ 两文件、sprints/S1/runs/S1-012/、freeze 清单）+ 本说明与运行记录。影响模块：四模块源码包构建入口；根聚合 script/build.sh 透明继承；CI 普通检出行为不变（检出非 worktree → 零新增参数）。
- 回滚：`git revert 0630455`（实现单提交，无其他产品文件改动）。
- 未验证项/风险：① core 全 reactor 在本机被 edgequery Gradle 发行版下载（services.gradle.org 不可达）先于 core application 阻断——环境问题沿 QA RED3 证据（DevOps 项），非本修复引入；修复后 core 的 mvn 语义经 GREEN2（D4b 同模块同插件）与冻结测试覆盖。② 问题 2（pnpm prepare lefthook）按 S1-011 判"接受并记录"，本卡不实现；已确认落点 `doc/build-from-source.md` 第 27–32 行既有 lefthook 注意事项段（含 CI=true 跳过与 tarball integrity 说明），四要素记录由 S1-014（devops）写入。③ 冻结测试 PATH 可移植性缺陷（本机 stub 被绕过）移交 QA 修订，原版未动。④ 分支未推送 origin（凭据），恢复条件沿 run-1.md。
