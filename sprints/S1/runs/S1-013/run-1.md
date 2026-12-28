# 运行记录 · S1-013 · 运行 1

| 项 | 值 |
|---|---|
| 任务 | S1-013（t_cf6063a5）实现：按 S1-011 决定修复模块 build.sh worktree 阻断（问题 2 判"接受并记录"，本卡不实现） |
| 角色 | Developer |
| 输入版本 | S1-011 处置决定（t_f008ffce comment_id 17）；S1-012 冻结测试 + 清单（t_0c747587，test_sha `7bfd45e647ee350b6307f23fe132cf939beea005`）；基线 `185efeda5fbf2e2630b4aac1e62ce420a00a772a` |
| 模型 | glm-5.3-flash（zai） |
| 时间 | 2026-12-26 00:24 – 01:10（北京时间） |
| 生效制度 | SDP v0.11（D1 试运行稿）；Skill tdd-development / architecture-lint |
| SM 改号 | 原编号 S1-010 撞号，SM 2026-12-25 23:55 改为 S1-013；分支随之命名 feat/s1-013-worktree-build-fixes（正文旧分支名 feat/s1-010-… 不再使用，避免复活撞号） |

## 关键动作与结果

1. **回读决定与 RED 资产**：S1-011 判问题 1＝修复（四份 build.sh 内联同款检测 + `MAVEN_GITCOMMITID_SKIP` 覆盖，不动 pom、不动 script/test/run.sh、不动 package.json）；S1-012 冻结清单 test_sha `7bfd45e6`（分支 test/s1-012-build-gitcommitid @80923bc，含 LF 防护 `.gitattributes`）。核对检测函数确实不在基线（Architect 事实修正属实），实现须自基线自包含。
2. **分支与测试资产检出**：在本卡工作树（原检出 S1-008 分支，其任务已完结）自基线 185efeda 新建 `feat/s1-013-worktree-build-fixes`；cherry-pick QA 三提交 `8bfb4a8`（测试+运行记录+日志）→ `7bfd45e6`（LF 防护）→ `80923bc`（冻结清单），原样零修改。
3. **CRLF 处置（可复现方法）**：本机 `core.autocrlf=true`，cherry-pick 顺序使工作树文件先于 `.gitattributes` 落地被 smudge 成 CRLF（摘要 8008e62e/706f3302 ≠ 冻结 2c7d6382/5342d541）。复现修复方法：`rm script/test/deploy/*.sh script/test/deploy/.gitattributes && git checkout HEAD -- script/test/deploy/`（恢复 *.sh/*.out/*.md 为 LF）＋对 `.gitattributes` 自身（其规则不覆盖自身）执行 `git cat-file blob HEAD:<path> > <path>` 写回 blob 原字节；核验两文件摘要与冻结清单全同（2c7d6382…/5342d541…）。blob 未动，非资产修改。
4. **RED 1（原样命令）**：`bash script/test/deploy/build-gitcommitid.test.sh` → 7 断言 **5 失败**、exit 1，签名与 QA RED1 归档逐条一致。日志 `logs/RED1-frozen-test.out`。
5. **环境发现（重要，移交 QA）**：RED1 的 5 失败签名在本机**与被测实现无关**——探针实测本机 MSYS bash 的 PATH 查找不解析 Windows 风格项（`/d/…` 可、`D:/…`/`C:/…` 不可），冻结测试 `cygpath -m` 生成的 PATH 前缀永不生效 → stub mvn 被绕过、真实损坏 mvn（classworlds 错误）顶替 → `mvn-args.txt` 永不生成 → capture 恒为空串 → 1-4/7 必失败、5/6 必通过。另测 `MSYS2_ARG_CONV_EXCL=*`/`MSYS_NO_PATHCONV=1` 在本会话全局设置，native git 拒收 MSYS 风格路径参数。结论：冻结测试文件与断言无缺陷，但其在本机的前提（"mvn 为 stub，不触 Java"）静默失效，GREEN 判据不可达；须以环境修正复跑（下条），**冻结测试零修改**。
6. **RED 1b（工作 stub 环境，实现前）**：对 QA 分支 @80923bc 工作树（read-only）以环境修正方式复跑同一命令——`cygpath` 垫片（仅对 `-m` 输出 `-u` 形式，使 PATH 前缀可解析）＋对该测试进程树 `env -u MSYS2_ARG_CONV_EXCL -u MSYS_NO_PATHCONV`（恢复参数转换，native git 接受测试内路径）。结果同为 **5 失败、exit 1**，且此时 stub 真实记录 argv——RED 判据与机制双重复现。日志 `logs/RED1b-frozen-test-working-stub.out`。运行后 QA 工作树无任何改动（测试 fixture 自建于临时目录）。
7. **实现（提交 0630455）**：四份 `deliverable/{core,connectivity,webconsole,edgeruntime}/script/build.sh` 在 mvn 调用前内联自包含 `gitcommitid_skip_args()`：`MAVEN_GITCOMMITID_SKIP=true|TRUE|1|yes` 强制加 `-Dmaven.gitcommitid.skip=true`；`false|FALSE|0|no` 强制不加；否则 worktree 检测（bash 内建 `cd "$module_dir"` 后 `git rev-parse --path-format=absolute --git-dir` ≠ `--git-common-dir`，任一失败即不加分）成立时加。调用点 `exec mvn -f "$pom" -DskipTests package ${skip_args:+"$skip_args"}`（空值零参数）。与 S1-007 `gitcommitid_skip_args()`（2c9b40a script/deploy/run.sh:62，只读参照）语义一致；不 source 未合入分支；不动 pom/npm 分支；四份保持同构（core 与 edgeruntime 逐字节相同；connectivity/webconsole 仅多两行"本 pom 无该插件，-D 为 Maven 无操作"注释，沿 S1-011 回归面第 5 条）。`bash -n` 四文件全过。已知与 S1-007 的微小差异：调用点用 `${var:+…}`（S1-007 用 `${var+…}`，空值时会产生一个空串参数；本卡按 S1-011"普通检出不加参数"从严）。
8. **GREEN 1（工作 stub 环境）**：实现后同一命令 → **7/7 通过、0 失败、exit 0**。日志 `logs/GREEN1-frozen-test.out`。原样（未修正环境）复跑另存 `logs/GREEN0-frozen-test-plain-stub-broken.out`（仍是 5 失败签名）作为第 5 条缺陷的对照证据。
9. **真实 Maven 验证**（垫片直调 `D:\Programming\apache-maven-3.9.14\bin\mvn.cmd`，Maven 3.9.14 + JDK 25.0.1，`JAVA_HOME=D:\Circumstance\java`）：
   - **NEG 1**：worktree 内、无 skip 参数直跑 QA RED2 同款命令 `mvn.cmd -f …/core/src/application/pom.xml -DskipTests package` → exit 1，`git-commit-id-maven-plugin:5.0.0:revision (get-the-git-infos) on project application: … Could not get HEAD Ref`（D4b 现场逐字同款）。日志 `logs/NEG1-real-mvn-no-flag-worktree.out`。
   - **GREEN 2**：同款命令 + `-Dmaven.gitcommitid.skip=true`（即修复后 build.sh 在 worktree 内自动追加的参数）→ **exit 0，BUILD SUCCESS**，产出 `sconnect-4.4.1-SNAPSHOT.jar`。日志 `logs/GREEN2-real-mvn-application-worktree-with-flag.out`。
   - **GREEN 3（build.sh 端到端）**：worktree 内 `bash deliverable/edgeruntime/script/build.sh`（自带 git-commit-id 插件的模块全 reactor common+dao+edgeapplication，经私有 mvn 垫片转发 mvn.cmd，垫片仅翻译 `-f` 路径，未入仓库）→ **exit 0，BUILD SUCCESS**（Total time 01:11）。日志 `logs/GREEN3-real-edgeruntime-build-sh-worktree.out`。
   - **NEG 2（逃逸门）**：`MAVEN_GITCOMMITID_SKIP=false bash deliverable/edgeruntime/script/build.sh` → build.sh 不加参数 → exit 1 于 `…revision (get-the-git-infos) on project edgeapplication: … Could not get HEAD Ref`。日志 `logs/NEG2-real-edgeruntime-build-sh-skip-false.out`。
   - core 全 reactor 未重跑：QA RED3（本分支 `sprints/S1/runs/S1-012/logs/RED3-full-reactor-env-block.out`）已证 `mvn -f deliverable/core/src/pom.xml` 在本机被 edgequery Gradle 发行版下载失败（services.gradle.org 不可达）先于 core application 阻断——环境问题（DevOps 项），与本修复无关；core 修复语义由 GREEN 2（D4b 同模块同插件）与冻结测试 core 断言覆盖。
10. **重构轮**：无代码重构（四份内联重复为 S1-011 决定的刻意形态，抽共享函数须 source 未合入分支或新建共享脚本，均被决定排除）；无差异复跑 `logs/GREEN1b-frozen-test-refactor-rerun.out` → 7/7 exit 0。
11. **检查（实现提交 0630455；最终 HEAD 复跑归档见 logs/CHECK-*.out）**：`script/check/scripts.sh` exit 0；`script/check/scope.sh --base 185efeda`（allow：`deliverable/*/script/build.sh`、`script/test/deploy/**`、`sprints/S1/**`）exit 0，12 文件全命中、受保护路径零触碰；`script/check/architecture.sh --base 185efeda`（ARCH 规则 v1）ARCH-01/02/03 全部通过、exit 0（SDP 6.1.3 三段复检文本见 implementation.md；清洁工作区约束通过临时移出运行期 pid 目录满足——`deliverable/core/src/application/script/deploy/pids/` 属 S1-008 L4 实例（pid 44472，端口 28195/29090/27070 仍在监听）的运行期文件，移出前 sha256 备份、检查后字节级还原（sha256 -c OK），运行实例零影响、未删未提交）；`freeze.py --self-test` 16/16、`--manifest … --example` exit 0（2 摘要 OK；正式 `--base/--results` 校验留待 QA 复核）。
12. **问题 2（判"接受并记录"，本卡不实现）**：确认记录落点存在——`doc/build-from-source.md` 第 27–32 行既有 lefthook 注意事项段（源码归档无 `.git` 场景 + `CI=true` 跳过 + tarball integrity 重试）。S1-011 要求补记的四要素（现象、`LEFTHOOK=0 pnpm install` 规避、清理配方、6.5.4 干净树检查干扰提示）尚未写入，写入责任在 S1-014（devops，t_ea59acf8），本卡零 package.json 改动。
13. **构建产物说明**：GREEN 2/3 产生的 target/ 构建输出留在工作树（untracked，未提交）；edgeruntime reactor 时间 01:11（依赖多为本机缓存）。

## 提交

- 分支 `feat/s1-013-worktree-build-fixes`（自基线 185efeda 新建；本地未推送 origin，凭据限制沿 S1-005/S1-012 记录）。
- `6a0f6c3` / `b7a41fb` / `df92e1a`：QA 资产 cherry-pick（test_sha `7bfd45e6` 原样检出 + 冻结清单 `80923bc`），零修改。
- `0630455`：实现——四份 build.sh 内联 worktree 检测 + `MAVEN_GITCOMMITID_SKIP` 覆盖。
- 证据提交：本运行记录 + 原始日志（本目录 logs/）+ sprints/S1/implementation.md；最终 HEAD 检查输出追加归档（CHECK-*.out）。

## 未覆盖 / 未测 / 移交

- **冻结测试 PATH 可移植性缺陷**（第 5 条）：本机 stub 被绕过使 GREEN 判据不可达；QA 修订建议——仅对 PATH 前缀做 `cygpath -u`（或对 stub_dir 单独转换），保持 git 调用路径不动。原版测试与断言零修改保留。本卡 GREEN 以环境修正复跑（第 6 条命令形态）为据，复现方法已在上文完整记录。
- **主仓库普通检出阴性对照**（QA 回归必测三点之一：修复后主仓库构建产物仍含 git.properties）：留 QA 复核执行；本卡未在主仓库（RuanCe_Zhaoxiaoq @main）构建，避免污染共享工作区。
- **core 全 reactor 现场.exit 0**：受 edgequery Gradle 下载环境问题阻断（DevOps），非本修复引入；见第 9 条末。
- **正式冻结校验**：`freeze.py --manifest … --base … --results … --run-record … --run-log …` 全参绑定校验由 QA 复核（本卡已过 example 模式）。
- **问题 2 四要素记录写入**：S1-014（devops）；本卡仅确认落点（第 12 条）。
- **script/test/run.sh 注册**：待 S1-007 合入后由 SM 统一安排（S1-011 决定）。
- **工作树遗留**：本卡工作树原 S1-008 分支检出已切走（该分支本体完好 @f903e4a）；S1-008 L4 实例（44472）按其交接说明保留原状，验证后可停；`sprints/S1/implementation.md` 在本分支新建（基线无此文件），与未合入的 S1-008 分支同名文件将在合并时由 SM 处理（已标 hotspot）。

## 恢复条件

- 远端推送：取得凭据后 `git push -u origin feat/s1-013-worktree-build-fixes`，并回填交接 evidence 为远端 commit 链接。
- edgequery Gradle 环境：DevOps 提供镜像/代理后，core `build.sh` 全 reactor 现场可自然 exit 0（届时第 9 条末的环境阻断解除）。
- 冻结测试修订：QA 出具修订版（PATH 项转换）后，后续复跑无需环境修正即可达 GREEN 判据；本卡证据链（RED1/RED1b/GREEN0/GREEN1）已完整留档。
