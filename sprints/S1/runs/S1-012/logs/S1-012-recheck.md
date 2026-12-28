# S1-016 · S1-012 冻结测试 PATH 可移植性缺陷 — QA 修正环境复跑记录（SM 追加项 1）

日期：2026-12-26 ｜ 执行：qa ｜ 任务：t_b99a1fac（S1-016）
输入：SM comment（t_b99a1fac，2026-12-26 01:02）+ S1-013 回传（t_cf6063a5）配方。

## 被复跑资产（零修改）

- 冻结测试 `script/test/deploy/build-gitcommitid.test.sh`（S1-012 test_sha 提交 `7bfd45e647ee350b6307f23fe132cf939beea005`）。
- 两棵 mini-tree（git archive 抽取，scratch，不落任何工作区分支）：
  - `fixed/`：`4397cc8`（feat/s1-013-worktree-build-fixes 最终 HEAD）的 `script/test/deploy/` + 四份 `deliverable/*/script/build.sh`（含修复）。
  - `unfixed/`：`f903e4a1`（候选，未含 S1-013 修复）的四份 `build.sh` + `7bfd45e6` 的 `script/test/deploy/`。
- 摘要核验：两树中测试文件 sha256 = `2c7d6382cc5185e443edc7ac932fca5f36dd3bb6ec31e492dd106c7f8362c66b`（与 S1-013 记录的冻结摘要一致）；fixed/unfixed 四份 build.sh 逐对 cmp 均 DIFF（修复仅在 4397cc8）。

## 修正配方（Developer，S1-013 run-1 第 6 条）

cygpath 垫片（`-m` → `-u`，见 `tools/shim/cygpath`）+ `env -u MSYS2_ARG_CONV_EXCL -u MSYS_NO_PATHCONV`；
垫片目录自身必须以 MSYS 风格（`/c/...`，经 `cygpath -u` 转换）加到 PATH 前缀。

## 复跑结果（5 组，原文见本目录 S1-012-*.out / *.rc）

| 组 | 树 | 配方 | 预期 | 实际 | 结论 |
|---|---|---|---|---|---|
| A | fixed @4397cc8 | 配方 | 7/7 exit 0 | **7/7 exit 0** | Developer GREEN 判定可独立复现 |
| A-v1 | fixed @4397cc8 | 配方（runner v1：垫片目录用 Windows 风格 PATH 项） | 7/7 exit 0 | 5 失败 exit 1 | runner 自身复刻了同一缺陷机制——垫片未生效，**再次独立确证「PATH 前缀含 Windows 风格项即失效」** |
| B | unfixed（f903e4a build.sh） | 配方 | 5 失败 exit 1（stub 真实记录） | 5 失败 exit 1 | 未修复实现确实不满足断言；RED 语义在 stub 正常工作时保留 |
| C | fixed @4397cc8 | 不修正 | 5 失败 exit 1（缺陷使 GREEN 不可达） | 5 失败 exit 1 | 缺陷独立复现：不修正环境时修复树与未修复树签名完全相同 |

## 判定

1. **GREEN 判定不受该缺陷影响的结论成立**——前提是按配方修正环境（A 组 7/7）；同时 C 组证明不修正时 GREEN 判据在本机不可达（修复/未修复签名相同，诊断价值为零）。
2. **修订必要性：需要。** 缺陷属冻结测试可移植性缺陷（测试缺陷，非实现缺陷）：本机（MSYS bash + 全局 `MSYS2_ARG_CONV_EXCL=*`/`MSYS_NO_PATHCONV=1`）下 stub 被静默绕过。按 SDP 5.3 / SM 指示走修订流程出新 test_sha（见 run-1.md §S1-012 修订节），原版零修改保留。
