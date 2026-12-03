# SConnect

> Project identifier: **`sconnect`** (repository folder, image and Compose project names).
> Display name: **SConnect**.

## Project definition

This repository is a **refactor of the ThingsBoard 4.4.1 Professional Edition (PE)
codebase** into a self-owned, license-free product:

- the commercial licensing layer is removed (see `doc/principles.md`);
- the application is rebuilt as five independently buildable, testable, and
  deployable modules (`core`, `connectivity`, `webconsole`, `edgeruntime`,
  `productservices`);
- the original Angular web interface is **replaced by an open-source Vue
  project** (`webconsole`, Vben-based), which stays the only UI of the product.

### Core objective

**Full parity with ThingsBoard in both functionality and performance.** Every
PE capability that is kept must behave like the original, and the runtime must
meet or beat the original platform's performance figures; anything intentionally
dropped is documented instead of silently degrading.

The scale for this claim is [`doc/parity.md`](doc/parity.md): one row per PE
capability with its API, UI and verification status. A capability counts as done
only when its row points at evidence that runs.

An IoT platform organized into five independently buildable, testable, and deployable modules.

## Modules

| Module | Responsibility |
|---|---|
| `core` | Platform core, storage, rule engine, query service, migration, background workers, integration executor and plugins |
| `connectivity` | Protocol gateways (HTTP, MQTT, CoAP, LwM2M, SNMP) and the MQTT client library |
| `webconsole` | Vue 3 web console |
| `edgeruntime` | On-site runtime with local database, offline queue, cloud synchronization |
| `productservices` | External service adapters: update, analytics, marketplace, cloud |

## Repository layout

```text
deliverable/      five modules
doc/              global documentation and assistant process notes
script/           cross-module orchestration only
release/          generated source archive, ignored by git
LICENSE           BUSL-1.1 full text
LICENSES          Apache-2.0 full text
.tmp/             temporary assistant workspace, ignored by git
```

## Module layout

Every module contains:

```text
config/    external runtime configuration templates
doc/       module documentation
script/    run.sh, run.ps1, build, package, deploy
src/       production source code
test/      all test code, test scripts, fixtures
```

`webconsole` and `edgeruntime` also contain `web/`.
Modules that need drivers, connections, or plugins also contain `connectivity/`.

## Development

Each module can run independently in development mode:

```bash
cd deliverable/core
./script/run.sh
```

Windows:

```powershell
cd deliverable\core
.\script\run.ps1
```

## Build

One command builds every deployable artifact from a clean tree:

```bash
script/build-source.sh        # Linux, WSL, macOS
script\build-source.ps1       # Windows
```

It writes the boot jars under `deliverable/**/target/` and the console bundle to
`deliverable/webconsole/src/apps/console/dist`. Prerequisites and the OS-packaging
switch are in `doc/build-from-source.md`.

Create the source archive with:

```bash
script/release-package.sh     # -> release/sconnect-<version>.zip
```

## Documentation

Start with `doc/principles.md`, then `doc/requirements.md`, `doc/naming.md`,
`doc/architecture.md`, `doc/modules.md`, `doc/deployment.md`,
`doc/deployment-distributed.md` (the cluster plan), and
`doc/build-from-source.md` (clean build and source archive). `.old` reference
trees are no longer part of the repository; the upstream baseline used by the
parity suite lives in `script/test/parity-baseline.json`.
