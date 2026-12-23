## What this change is

<!-- One paragraph. Say which class it belongs to (see CONTRIBUTING.md): rename, trim, rewrite, feat, fix, docs or check. -->

Class: `rename` / `trim` / `rewrite` / `feat` / `fix` / `docs` / `check`

<!-- Link the parity row(s) or documentation this change affects. -->

Refs:

## The three hard rules

- [ ] **Rename-only** — if this commit renames, it changes no behaviour: semantic renames
      and constant consolidation only. No reordered fields, no changed defaults, no
      "while I was here" edits.
- [ ] **Trim** — if this commit removes something, the configuration and build references
      went with it: pom modules and dependencies, `service.type` and `script/deploy/env/*.env`,
      ports in `doc/operations.md`, rows in `doc/parity.md`.
- [ ] **Rewrite** — if this commit re-implements existing behaviour, it ships a scenario in
      `script/deploy/scenarios.py` that fails without the change.

## Checks run

- [ ] `script/check/naming.sh`
- [ ] `script/check/scripts.sh`
- [ ] `script/check/service-types.sh`
- [ ] `script/check/endpoints.sh`
- [ ] `script/check/widgets.sh --check`
- [ ] `script/check/openapi.sh` (skips when core is not running)
- [ ] `pnpm exec vue-tsc --noEmit` in `deliverable/webconsole/src/apps/console`
- [ ] `script/deploy/smoke.sh --scenario=____` (name the scenarios you ran)

## Behaviour

<!-- What changes for a user? If nothing changes for a user, say so and explain why the change is still needed. -->

## Gaps left open

<!-- Anything this change deliberately does not do, and where it is recorded (normally a doc/parity.md row). -->

## Generated files

- [ ] I did not hand-edit a generated file; I regenerated it with the script named in
      `CONTRIBUTING.md` (API declarations, `doc/widgets.md`, `doc/api-client.md`,
      `doc/upstream-diff.md`).

## SConnect 迭代记录（适用时按阶段补齐）

- 类型与追踪：D1 演练 / 正式增量 / 其他，关联 PBI、AC、TC 和任务。
- 提审：test_sha、RED 复现、GREEN、重构后复跑、冻结清单、Lint 与 ARCH-01～03。注明未覆盖项及原因。
- 评审：head_sha、base_sha、实际检查版本、Architect 结论和阻塞项。
- 评审通过后：tested_sha、build_id、artifact_hash、集成日志和 QA 独立结论索引。
- 验收后：受控人工验收记录编号、版本核验、合并后代码树与主线验证。

仅填写已发生的步骤。证据单独归档，禁止在公开 PR 中粘贴账号、密钥或内部链接。
