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
