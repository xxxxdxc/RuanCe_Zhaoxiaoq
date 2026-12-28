# 运行记录 · S1-012 · 运行 1

| 项 | 值 |
|---|---|
| 任务 | S1-012（t_0c747587）测试先行：build.sh worktree 阻断与 lefthook 污染的 RED 复现与冻结清单 |
| 角色 | QA |
| 输入版本 | S1-011 处置决定（t_f008ffce comment_id 17，含事实修正）；基线 `185efeda5fbf2e2630b4aac1e62ce420a00a772a` |
| 模型 | glm-5.3-flash（zai） |
| 时间 | 2026-12-25 23:40 – 2026-12-26 00:05（北京时间） |
| 生效制度 | SDP v0.11（D1 试运行稿）；Skill red-verification |
| SM 改号 | 原编号 S1-009 与在跑实现卡撞号，SM 于 2026-12-25 23:55 改为 S1-012；卡片正文旧编号引用以 SM 改号说明为准 |

## 关键动作与结果

1. **回读决定**（任务卡要求动手前回读）：S1-011（t_f008ffce）两条处置——问题 1（四份模块 build.sh 的 worktree 阻断）判**修复**：四份 build.sh 内联同款 worktree 检测（`git rev-parse --path-format=absolute --git-dir` ≠ `--git-common-dir`）+ `MAVEN_GITCOMMITID_SKIP=true|false` 显式覆盖，不动 pom；测试侧新增独立文件 `script/test/deploy/build-gitcommitid.test.sh`，样式只读参照 S1-007 同目录 run-gitcommitid.test.sh @2c9b40a，**不改动** `script/test/run.sh`。问题 2（pnpm prepare lefthook 副作用）判**接受并记录**：落点 `doc/build-from-source.md` 既有 lefthook 注意事项段，QA 按卡第 3 条核对记录，无需 RED。
2. **事实核对（与 S1-011 决定一致）**：Architect 已修正 SM 卡一处事实——同款检测函数不在基线 185efeda 上，实际位于未合入的 S1-007 分支 @2c9b40a（`script/deploy/run.sh:62`、`script/test/run.sh:91`）。本卡独立验证：基线 `git grep -n git-commit-id -- '*/pom.xml'` 命中 4 处（core/src/pom.xml:915、core/src/application/pom.xml:510、edgeruntime/src/pom.xml:837、edgeruntime/src/application/pom.xml:522）；基线 `script/test/deploy/` 目录不存在（`git ls-tree` 为空）；四份 build.sh 均直连 `mvn -f <pom> -DskipTests package`，无任何检测。**因此冻结测试完全自包含（断言助手内联），不 source 未合入分支代码。**
3. **工作树恢复（授权偏差处置）**：接手时 qa worktree 实际检出上一任务遗留分支 `test/s1-005-nine-node-metadata` @6eb7927，且 `integration/d1-qa` 落后于基线（b8d8aba，为 185efeda 的祖先）。按 SDP 6.2.1（QA 测试分支从当前基线新建），从 185efeda 新建并检出 `test/s1-012-build-gitcommitid`；`integration/d1-qa` 分支未动（不属本卡权限），移交 SM 决定是否快进。上轮冻结分支 `test/s1-005-nine-node-metadata` 原样保留。
4. **冻结测试**：`script/test/deploy/build-gitcommitid.test.sh`（自包含，7 条断言，`--list` 可列 ID）。fixture：临时目录内 `git init` 普通仓 + 真实 `git worktree add` linked worktree，四份 build.sh 原样副本 + pom 占位；mvn 以 stub 替换（仅记录 argv，不触 Java），与 S1-007 参考样式同款；fixture 守卫校验 linked 确为 `git-dir ≠ git-common-dir`（守卫失败按环境故障退出 2，不冒充 RED）。
5. **RED 1（冻结测试）**：基线上运行 7 条断言，**5 条失败**（四份 build.sh 在 linked worktree 均不传 `-Dmaven.gitcommitid.skip=true`；`MAVEN_GITCOMMITID_SKIP=true` 在普通检出也不强制）exit 1——失败断言点名缺失行为（worktree 构建阻断 = 目标行为缺失）。原始输出：`logs/RED1-frozen-test.out`。
6. **RED 2（真实 Maven，D4b 现场同款）**：qa worktree 本身是 linked worktree（`git-dir` = 主仓 `.git/worktrees/qa` ≠ `git-common-dir`），`unset MAVEN_GITCOMMITID_SKIP` 后对受影响模块 application 执行 `mvn -f deliverable/core/src/application/pom.xml -DskipTests package`，复现 **`git-commit-id-maven-plugin:5.0.0:revision (get-the-git-infos) on project application: … Could not get HEAD Ref`**，与 S1-007 现场日志（2c9b40a:sprints/S1/runs/S1-007/logs/D4b-mvn-test-plugin-failure.excerpt.txt）失败文本逐字一致。exit 1。原始输出：`logs/RED2-real-mvn-application-worktree.out`。
7. **RED 3 尝试（build.sh 调用链现场）——未完成，如实记录**：`build.sh` 同款命令全 reactor 跑法（`mvn -f deliverable/core/src/pom.xml -DskipTests package`）在本机被**环境问题**挡住：edgequery 的 application 子模块经 gradle-maven-plugin 下载 Gradle 9.3.1 发行版失败（services.gradle.org 不可达），先于 core application 失败退出（`logs/RED3-full-reactor-env-block.out`，reactor summary 55/68 处 FAILURE）。改用 `doc/build-from-source.md` 官方开关 `-Dpkg.package.phase=none` 绕过 Gradle OS 打包重跑同一命令（`logs/RED4-build-sh-line-terminated.out`），进程于 rule-engine-components testCompile 半途终止（exit 137，日志 252 KB 截断），未达 git-commit-id 断言点，**不作为 RED 证据**。目标缺陷断言由 RED 2（真实 Maven，D4b 现场逐字同款）与 RED 1（冻结测试，build.sh 调用链行为语义）承担：git-commit-id 失败发生于 application 模块内部，RED 2 的模块级调用与 build.sh 聚合调用命中同一插件同一模块的同一缺陷。
8. **问题 2 核对（判"接受并记录"，无需 RED）**：`doc/build-from-source.md` 第 28–35 行既有 lefthook 注意事项段**仅覆盖源码归档（无 `.git`）场景 + `CI=true` 跳过说明 + tarball integrity 重试**。S1-011 决定要求记录的四要素——(a) 现象（任意全新 `pnpm install` 向共享 `.git/hooks` 写入内嵌当时工作区绝对路径的钩子 + 仓库根生成样例 lefthook.yml，worktree 与主仓库皆然）；(b) `LEFTHOOK=0 pnpm install` 规避；(c) 清理配方（删根 lefthook.yml + 删 `.git/hooks` 非 sample 文件）；(d) 6.5.4 独立复现 `git status --porcelain` 干净树检查受根样例残留干扰的提示——**均未写入**。核对结论：**记录缺失（不通过）**。QA 无产品文档写入权限（standards/permissions.yaml qa.writes 不含产品 doc），移交 SM 指派写入责任方；未做主动 `pnpm install` 复现（决策无需 RED，且执行将真实污染共享 `.git/hooks`）。
9. **环境事实（复现必读）**：
   - 本机 MSYS bash 下 `mvn`（sh 包装）损坏：classpath 以 `/d/...` 形式传给 Windows java.exe → `ClassNotFoundException: org.codehaus.plexus.classworlds.launcher.Launcher`。**须直调 `<MAVEN_HOME>\bin\mvn.cmd`**（本机 `D:\Programming\apache-maven-3.9.14\bin\mvn.cmd`，已验证 Maven 3.9.14 + Java 25.0.1）。
   - `mvn.cmd` 收到 MSYS 风格路径参数（如 build.sh 内部 `mvn -f /d/...`）会报 POM 不存在；经参数转发（`cygpath -m` 转换）后正常。Developer 复现 RED 2 时直接给 Windows 风格路径即可（见下卡 reproduce）。
   - 工具链：git 2.56.1.windows.1；bash 的 MSYS 路径转换在本会话被禁用。

10. **冻结摘要稳定性处置（Windows CRLF 风险）**：本仓库 `core.autocrlf=true`，git 重新 checkout 会把测试文件 smudge 成 CRLF——实测 sha256 由 `2c7d6382…` 变为 `8008e62e…`，冻结清单摘要必然失配。处置：新增子目录级 `script/test/deploy/.gitattributes`（`*.sh text eol=lf` 等，仅约束本目录 QA 冻结资产），checkout 后实测摘要回归 `2c7d6382cc5185e443edc7ac932fca5f36dd3bb6ec31e492dd106c7f8362c66b`。该文件属测试资产配套（保障 freeze 校验可复现），未触碰仓库根 `.gitattributes` 与任何全局 git 配置。

## 15 字段测试卡（qa → developer）

```yaml
requirement: S1-011-comment-17-decision-1-build-sh-worktree-block
criteria: [S1-011/dec1/worktree-build-not-blocked, S1-011/dec1/MAVEN_GITCOMMITID_SKIP-override]
test_case: TC-S1-012-RED1
producer: qa
receiver: developer
baseline_sha: "185efeda5fbf2e2630b4aac1e62ce420a00a772a"
test_sha: "7bfd45e647ee350b6307f23fe132cf939beea005（分支 test/s1-012-build-gitcommitid 测试资产 tip；冻结清单 sprints/S1/freeze-s1-012-build-gitcommitid.json 同值）"
environment: "Windows 11 + git-bash(MSYS)；git 2.56.1.windows.1；JDK 25.0.1（本机 D:\\Circumstance\\java）；Maven 3.9.14（本机 D:\\Programming\\apache-maven-3.9.14；bash 下 mvn sh 包装损坏，须直调 bin\\mvn.cmd）；冻结测试本身仅需 git+bash（mvn 为 stub，不触 Java）；独立目录：任意 worktree 原样运行，fixture 自建于系统临时目录"
reproduce: "bash script/test/deploy/build-gitcommitid.test.sh  # 断言级 RED，5 断言失败 exit 1；真实 mvn 同款：unset MAVEN_GITCOMMITID_SKIP; <MAVEN_HOME>\\bin\\mvn.cmd -f deliverable/core/src/application/pom.xml -DskipTests package  # 复现 Could not get HEAD Ref"
observed: "冻结测试 5/7 断言失败（core/edgeruntime/connectivity/webconsole 在 linked worktree 均未传 -Dmaven.gitcommitid.skip=true；MAVEN_GITCOMMITID_SKIP=true 未强制），exit 1；真实 Maven 在 linked worktree 失败于 git-commit-id-maven-plugin:5.0.0:revision (get-the-git-infos) on project application: Could not complete Mojo execution...: Error: Could not get HEAD Ref（与 S1-007 D4b 现场逐字同款）。均指向缺失行为：worktree 场景下 build.sh 无 git-commit-id 跳过处理，构建被插件阻断"
evidence: "本地分支 test/s1-012-build-gitcommitid 提交（D1 本地演练：HTTPS 推送 origin 无凭据，同上轮 test/s1-005 处理，远端链接待凭据补推）；原始日志 4 份随本目录 logs/ 提交：RED1-frozen-test.out、RED2-real-mvn-application-worktree.out、RED3-full-reactor-env-block.out、RED4-build-sh-line-terminated.out（RED3/RED4 为环境受限尝试记录，非 RED 证据）"
next_action: "在测试提交（test_sha）独立 worktree 复现同一断言失败（5 assertion(s) failed）后，按 S1-011 决定实现：四份 build.sh 内联 worktree 检测 + MAVEN_GITCOMMITID_SKIP 覆盖，不改 pom、不改 script/test/run.sh、不动 package.json"
return_to: null
recheck: {conclusion: null, by: null, at: null, note: null}
artifacts: "D1 本地演练无远端 GitHub run；以本地测试提交 + 本目录原始日志为据（远端可访问性偏差在交接时注明，同 SDP 3.4 反例口径的 D1 变通）"
```

## 提交

- 分支 `test/s1-012-build-gitcommitid`（自基线 185efeda 新建；QA 冻结分支，推送后不改写）。
- 提交 1：冻结测试 + 本运行记录 + 原始日志。
- 提交 2：冻结清单 `sprints/S1/freeze-s1-012-build-gitcommitid.json`（`test_sha` = 提交 1）+ 本记录 test_sha 回填。
- 推送 origin：未完成（HTTPS 无凭据，同上轮 test/s1-005-nine-node-metadata 处理；恢复条件见下）。

## 未覆盖 / 未测 / 移交

- **edgequery application 模块 Gradle 发行版下载失败**（services.gradle.org 不可达）：环境问题，转 DevOps 评估（镜像/代理）。它使 `build.sh` 全 reactor 现场无法在本机自然触达 core application；RED 2/3 以官方开关与精准路径覆盖目标断言。
- **问题 2 记录写入**：四要素记录缺失，移交 SM 指派（落点 `doc/build-from-source.md` 既有段）。QA 未执行 `pnpm install` 主动污染复现。
- **integration/d1-qa 落后基线**（b8d8aba，为 185efeda 祖先，未分叉）：移交 SM 决定是否快进；本卡按 6.2.1 从基线新建测试分支，不依赖该分支。
- 冻结测试注册进 `script/test/run.sh` 总入口：按 S1-011 决定待 S1-007 合入后由 SM 统一安排。
- 真实 `pnpm install` 污染现象复现：判"接受并记录"，无需 RED，未执行。

## 恢复条件

- 远端推送：取得推送凭据（HTTPS PAT 或 SSH）后 `git push -u origin test/s1-012-build-gitcommitid`，并回填交接卡 evidence/artifacts 为远端 commit 链接。
- edgequery Gradle 环境：DevOps 提供 Gradle 发行版镜像/代理后，`build.sh` 全 reactor 现场可自然复现（届时 RED1c 的开关绕行不再是必需）。
