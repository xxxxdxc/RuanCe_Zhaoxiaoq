# S1-014 运行记录（devops）

- 任务：S1-014 记录 lefthook 副作用至 `doc/build-from-source.md`（t_ea59acf8，纯文档，无构建）
- Profile：devops　运行号：run-1　日期：2026-12-26
- 输入：
  - 基线 `185efeda5fbf2e2630b4aac1e62ce420a00a772a`（integration/d1-devops，与授权基线一致）
  - S1-011 决定原文（t_f008ffce comment_id 17，Architect，问题 2＝接受并记录，不改 package.json）
  - S1-012 核对缺口（t_0c747587：四要素记录缺失，移交本卡）
- 关键动作：
  1. 事实核验（基线上逐项）：`deliverable/webconsole/src/package.json:61` `"prepare": "is-ci || pnpm exec lefthook install"`；被跟踪 `deliverable/webconsole/src/lefthook.yml`；根目录无 lefthook.yml；共享 git 目录 `RuanCe_Zhaoxiaoq/.git/hooks` 现仅 `*.sample`（本 worktree `.git` 为文件，钩子写入主仓库共享 hooks，印证「共享」前提）；SDP 6.5.4 代码核对行要求 `git status --porcelain` 为空。
  2. 在既有 lefthook 注意事项项（第 28 行附近）扩充四要素：(a) 现象（任意全新 install 写共享 `.git/hooks` 内嵌当时工作区 node_modules 绝对路径的 prepare-commit-msg + 仓库根生成样例 lefthook.yml，主仓库与 worktree 皆然；仅 echo 不阻断提交、monorepo 布局下钩子从未生效）；(b) 规避 `LEFTHOOK=0 pnpm install`；(c) 清理配方（删根 lefthook.yml + 删 `.git/hooks` 非 `*.sample` 文件）；(d) SDP 6.5.4 独立复现检查要求 `git status --porcelain` 为空，根样例残留干扰该检查。
  3. 提交：`a57402200a91065401249496a5705368ebf84920`（`docs:` 类，仅 `doc/build-from-source.md` +18/−1），分支 `integration/d1-devops`，父提交＝基线 185efeda。未合并——合并由 SM 按授权执行。
- 边界核对：提交内仅 1 个文件；未动 package.json、钩子、pom；工作树遗留 untracked（`deliverable/core/src/application/script/`、`sprints/S1/deployment.md`、`sprints/S1/runs/`）为 S1-004/S1-007 既有产物，本卡未触碰。
- 验证：`git diff --stat 185efeda..a574022` = 1 file changed, 18 insertions(+), 1 deletion(-)；段落渲染核对（嵌套列表、行内代码未断行、CRLF 行尾保持）。
- 未覆盖内容：未实际执行全新 `pnpm install` 复现污染（决定要求只记录，避免污染共享 `.git/hooks`）；文档为英文与所在文件风格一致，四要素语义与 S1-011 决定中文原文逐条对应。
- 接收状态：待 QA（S1-012 决定 2 项）复核落点记录存在且指向正确（无需 RED）；合并由 SM 安排。
- 证据索引：
  - 提交：`integration/d1-devops @ a57402200a91065401249496a5705368ebf84920`
  - diff 存档：`sprints/S1/runs/S1-014/change.diff`
  - 看板：t_ea59acf8 完成评论（含 diff 与 metadata）
