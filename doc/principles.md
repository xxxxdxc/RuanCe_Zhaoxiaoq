# Principles

## 1. License policy

Keep license information as plain text only:

- `LICENSE` contains the BUSL-1.1 full text.
- `LICENSES` contains the Apache-2.0 full text.
- SPDX headers and copyright notices stay in existing source files.

Do not add, restore, or run any executable license tooling:

- no header check scripts
- no header templates used by build tooling
- no license Maven plugins
- no license CI workflows
- no pre-commit hooks, IDE watchers, or npm scripts for license headers

New files use `SPDX-FileCopyrightText: Copyright SConnect`.
Existing files keep their original copyright text.

## 2. Commercial licensing

Commercial licensing is removed from the whole platform.

Remove license validation, subscription, quota, white-label gating, watermark mode, heartbeat, usage reporting, and all related configuration, UI, tests, and deployment assets.

Keep only the plain-text license files and SPDX notices.

## 3. Security scanning

Use policy A: local, offline, read-only scanning.

Allowed:

- secret scanning of the repository and git history
- dependency vulnerability scanning with an internal or offline vulnerability database
- static code analysis
- container image scanning of locally built images

Not allowed:

- uploading code to an external SaaS
- scanning running servers, databases, or networks
- dynamic scanning or penetration testing without explicit written approval
- using credentials or keys to access any system
- reading, generating, or modifying SPDX headers

Scanners run on the developer machine or internal CI only. They scan the repository, dependency manifests, and built images. They do not scan a running system.

## 4. Naming

- No `tb`, `thingsboard`, `msa`, `vc`, `js`, or `edqs` in code, configuration, scripts, build files, image names, or deployment unit names.
- One or two English words, lowercase, concatenated without separators.
- No `-` or `_` in file or folder names.
- Allowed license text: `LICENSE`, `LICENSES`, SPDX headers, copyright notices.
- Do not flag ordinary words such as `stable`, `table`, or `debug`.

The package root is `com.sconnect`.

## 5. Runtime behavior

- No degraded mode and no feature-disabling fallback.
- Fail fast with a clear error.
- Retry only idempotent calls.
- Do not hide features because a dependency is unavailable.

## 6. Documentation

Every implementation step updates the relevant files under `doc/` and adds an entry to `doc/changelog.md`.

## 7. Script execution boundary

- Linux and WSL run only `.sh` scripts, through `/bin/bash`.
- Windows runs only `.ps1` scripts, through PowerShell.
- Linux treats `.ps1` files as deliverables: it checks that they exist and are paired with a `.sh` file, but never executes or syntax-validates them.
- Windows treats `.sh` files the same way: existence only, no execution.
- No Linux script may call `pwsh`, `powershell`, or `powershell.exe`.
- VS Code automation and terminal profiles use bash on Linux; PowerShell must not be the default terminal in WSL.
- CI uses an explicit matrix: Ubuntu runs the shell checks and tests, Windows parses and runs the PowerShell scripts.
