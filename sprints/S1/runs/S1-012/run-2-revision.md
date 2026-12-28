# S1-012 修订记录 — run 2（2026-12-26，冻结测试 PATH 可移植性缺陷修订，r2）

- Profile: qa ｜ 任务: t_b99a1fac（S1-016）内的 SM 授权修订项（comment 2026-12-26 01:02）
- 修订对象: `script/test/deploy/build-gitcommitid.test.sh`（r1 test_sha `7bfd45e647ee350b6307f23fe132cf939beea005`，零修改保留于本分支历史与本卡归档）
- 新 test_sha: 本分支修订提交（见 `git log`，manifest `freeze-s1-012-build-gitcommitid-r2.json` 已绑定）

## 1. 缺陷（测试缺陷，非实现缺陷、非环境问题）

- 现象：本机（Windows 11 + MSYS bash，会话全局 `MSYS2_ARG_CONV_EXCL=*`、`MSYS_NO_PATHCONV=1`）下 r1 测试的 `capture()` 以 `export PATH="$stub_dir:$PATH"` 挂载 mvn stub，而 `stub_dir` 由 `cygpath -m` 生成（`D:/...` Windows 风格）——MSYS bash PATH 查找不解析该形式，stub 被静默绕过，真实 mvn 顶替 → `mvn-args.txt` 恒缺 → 断言 1–4/7 恒失败、5/6 恒通过，与被测 build.sh 内容无关：GREEN 判据不可达，诊断签名失真。
- 发现链：Developer S1-013 run-1 §5 发现并附配方与修订建议（原版零修改）；QA 于 S1-016 独立复现（含 A/B/C 三组 + runner v1 自身复刻机制的对照，`../../S1-016/logs/S1-012-recheck-runs.out`）。

## 2. 修订内容（最小改动）

- `capture()` 内 PATH 前缀改为按平台转换：有 `cygpath` 时 `export PATH="$(cygpath -u "$stub_dir"):$PATH"`，否则保持原单行 export；文件头追加修订说明。
- 断言、fixture、`--list`、退出码语义零修改；`.gitattributes`（LF 防护）原样保留（摘要 5342d541… 与 r1 一致）。

## 3. 修订版验证（无任何环境修正；`../../S1-016/logs/S1-012-r2-verify.out`）

| 场景 | 被测 build.sh | 预期 | 实际 |
|---|---|---|---|
| GREEN 可达性 | feat/s1-013-worktree-build-fixes @4397cc8（含修复） | 7/7 exit 0 | **7/7 exit 0** |
| RED 语义保留 | 候选 f903e4a1（未含 S1-013 修复） | 5 失败 exit 1 | **5 失败 exit 1**（stub 真实记录 argv，失败归因于实现缺失） |

- r1 vs r2 diff：仅头部说明（10 行注释）+ PATH 块（1 行 → 7 行），无其他差异。
- 配方复跑结论不受影响：Developer 的 S1-013 GREEN（环境修正下 7/7）经 QA 独立复现成立（A2 组）；本修订使后续复跑无需环境修正即可达 GREEN 判据（S1-013 run-1「恢复条件」项闭环）。

## 4. 边界与移交

- r1（7bfd45e6）与其 RED/GREEN 证据链零修改保留；已按 5.3/6.2.1 以新分支承载修订，原分支不动。
- S1-013 修复（feat/s1-013-worktree-build-fixes）尚未合入主线/候选，其合并由 SM 统一安排；合入后的复跑可直接用 r2（无需环境修正）。
- 主仓库普通检出阴性对照（S1-011 回归三点之一）仍留 QA 在主仓库检出上执行（本卡避免污染共享工作区，沿 S1-013 移交说明）。
