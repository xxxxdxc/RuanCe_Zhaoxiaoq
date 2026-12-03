# Locked decisions

- Five modules: `core`, `connectivity`, `webconsole`, `edgeruntime`, `productservices`.
- Modules live under `deliverable/`.
- Every module has `config`, `doc`, `script`, `src`, `test`; `webconsole` and `edgeruntime` add `web`; modules with drivers, connections, or plugins add `connectivity`.
- No `src/test`; all tests live in `test/`.
- Each module has `script/run.sh` and `script/run.ps1` for development mode.
- Root `script/` is allowed for cross-module orchestration only.
- Naming: one or two lowercase English words, no separators, no `tb`, `thingsboard`, `msa`, `vc`, `js`, `edqs`.
- Package root: `com.sconnect`.
- Commercial licensing is removed from the whole platform.
- Only plain-text license information remains: `LICENSE`, `LICENSES`, SPDX headers, copyright notices.
- New files use `Copyright SConnect`; existing files keep their original copyright text.
- Security scanning uses policy A: local, offline, read-only; no runtime scanning and no code upload.
- Vue 3 frontend keeps GPL-3.0.
- Fresh database start, but database object names are inventoried and a migration script template is prepared.
- No degraded mode and no feature-disabling fallback.
