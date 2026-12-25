# Build from source

This page is for a clean source tree, including the archive produced by
`script/release-package.sh`. It builds every deployable artifact in one command.

## Prerequisites

| Tool | Version | Used for |
| --- | --- | --- |
| JDK | 25 | Maven reactor (`maven.compiler.release=25`) |
| Maven | 3.9+ | backend modules |
| Node.js | 22 | Vue console |
| pnpm | 9+ | console dependencies and build |
| Python | 3.8+ | source archive and the offline test suites |

The Maven build declares the repository `sconnect-public-repo` and the plugin
repository `sconnect-repo` (the upstream artifactory). If the local
`~/.m2/settings.xml` mirrors everything, exclude those ids:

```xml
<mirrorOf>*,!sconnect-public-repo,!sconnect-repo,!sconnect-repo-deploy,!gradle-releases</mirrorOf>
```

The console installs from the registry in `deliverable/webconsole/src/.npmrc`
(npmmirror by default). Two things can go wrong on a machine that has never built
the console:

- The root `prepare` script runs `lefthook install`, which needs a `.git`
  directory. The source archive has none, so the build script sets `CI=true` for
  `pnpm install`; `is-ci` then skips the hook. In any real checkout the hook
  does run, with side effects on every fresh `pnpm install` — in the main
  repository and in linked worktrees alike: it writes a `prepare-commit-msg`
  stub into the **shared** `.git/hooks` directory, embedding the absolute
  `node_modules` path of whichever workspace ran the install (the embedded path
  goes stale once that workspace is removed), and it creates a sample
  `lefthook.yml` at the repository root. The stubs only echo — they never block
  a commit — and they never take effect in this monorepo layout anyway, because
  lefthook resolves its config at the git root while the tracked `lefthook.yml`
  lives under `deliverable/webconsole/src/`. This is pollution, not breakage.
  What to do about it:

  - Avoid it: run `LEFTHOOK=0 pnpm install` instead of a bare `pnpm install`.
  - Clean it up: delete the root `lefthook.yml` and the non-`*.sample` files in
    `.git/hooks`.
  - The SDP 6.5.4 independent reproduction check requires an empty
    `git status --porcelain` in a clean worktree; a leftover root `lefthook.yml`
    is untracked residue that shows up in and interferes with that check.
- Some mirrors repack tarballs, so the frozen install reports
  `ERR_PNPM_TARBALL_INTEGRITY`. The build script retries with
  `--no-frozen-lockfile --update-checksums` for that build tree only and prints a
  warning. Set `SC_NPM_REGISTRY=https://registry.npmjs.org` to use another
  registry instead of rewriting checksums.

## One command

```bash
script/build-source.sh        # Linux, WSL, macOS (bash)
script\build-source.ps1       # Windows (PowerShell)
```

What it does, in this order:

1. `pnpm install --frozen-lockfile` when `deliverable/webconsole/src/node_modules`
   is missing (with the registry fallback described below).
2. `mvn -Dmaven.test.skip=true -Dpkg.package.phase=none clean install` in
   `deliverable/core/src`. This installs the parent POM and every core artifact
   into the local repository; the next steps resolve them from there.
3. `mvn -Dmaven.test.skip=true -Dpkg.package.phase=none clean package` in
   `deliverable/connectivity/src`.
4. `mvn -Dmaven.test.skip=true -Dpkg.package.phase=none clean package` in
   `deliverable/edgeruntime/src`.
5. `pnpm -F webconsole build` in `deliverable/webconsole/src`.

Two flags deserve an explanation:

- `-Dpkg.package.phase=none` produces the executable boot jars but skips the
  upstream Gradle OS packaging (deb/rpm/Windows zip). Those packages are not part
  of this deliverable, and skipping them avoids downloading a Gradle
  distribution. Set `SC_BUILD_OS_PACKAGES=1` to build them as well.
- `-Dmaven.gitcommitid.skip=true` is added automatically when the tree has no
  `.git` directory (a source archive never does); the git-commit-id plugin fails
  otherwise. In a working clone the flag is omitted and the commit id is embedded.

Tests are not part of this command; run `script/test/run.sh` and
`script/check/*.sh` separately.

## Artifacts

| Artifact | Path |
| --- | --- |
| Core executable jar | `deliverable/core/src/application/target/*-boot.jar` |
| Integration executor | `deliverable/core/src/integration/executor/target/*-boot.jar` |
| Report service | `deliverable/core/src/report/target/*-boot.jar` |
| Protocol gateways | `deliverable/connectivity/src/transport/*/target/*-boot.jar` |
| Edge runtime | `deliverable/edgeruntime/src/application/target/*-boot.jar` |
| Console bundle | `deliverable/webconsole/src/apps/console/dist` |

The container image `sconnect/app` copies exactly these boot jars, one jar per
container (`script/deploy/image/app.Dockerfile`).

## Source archive

```bash
script/release-package.sh      # -> release/sconnect-<version>.zip
```

The archive is built from the working tree, not from Git, and contains the
project under a top-level `sconnect-<version>/` folder. It deliberately leaves
out:

| Excluded | Why |
| --- | --- |
| `.git/` | history is not needed to build |
| `target/` | Maven output |
| `node_modules/`, `dist/` | frontend dependencies and output |
| `.tmp/` | assistant workspace / upstream reference copy |
| `release/` | the archive itself |
| `.vscode/`, `.idea/` | local editor state |
| `.env` | local overrides (tracked `.env.development` / `.env.production` stay) |
| `script/xaccount` | local credentials (only `script/xaccount.example` ships) |
| `script/deploy/logs/`, `pids/`, `.generated/`, `.runtime/` | local stack state |
| `*.log`, `*.pyc`, `*.class`, `*.iml` | artefacts |

Everything else — including all `script/` entry points, `doc/`, demo data,
Maven POMs and the pnpm lockfile — is included, so the archive builds with the
command above.

## Verification

```bash
script/test/run.sh                       # java, api, parity, ui (offline)
script/check/endpoints.sh                # console/controller contract
script/check/naming.sh                   # forbidden legacy names
script/check/scripts.sh                  # .sh/.ps1 pairing
script/check/service-types.sh            # service.type values
```

`script/check/openapi.sh` and `script/check/upstream-diff.sh` need a running core
or an upstream tree and skip themselves when those are absent.
