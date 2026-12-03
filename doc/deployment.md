# Deployment

## Development mode

Each module runs independently:

```bash
cd deliverable/core
./script/run.sh
```

Windows:

```powershell
cd deliverable\core
.\script\run.ps1
```

The run script checks prerequisites, loads `config/dev`, starts local dependencies when needed, starts the module in development mode, and prints the access addresses.

## Build, test, package

Per module:

```bash
cd deliverable/core
./script/build.sh
./test/run.sh
./script/package.sh
```

Cross-module orchestration:

```bash
./script/build.sh
./script/test.sh
./script/package.sh
```

## Configuration

- `config/dev`: local development templates.
- `config/prod`: production templates.
- Secrets are never committed. Use environment variables or a secret store.
- Configuration files are external to the artifact and are loaded at runtime.

## Three run layers, two independent instances

The same three scripts drive two instances that can run side by side, each with
its own **complete** infrastructure stack (own containers, volumes, network and
port block):

| Instance | Script | Ports | Compose project |
|---|---|---|---|
| Demo (application in containers) | `script/xcontainers.sh` | **282xx** | `sconnect` |
| Development (application on the host) | `script/xdev.sh` | **281xx** | `sconnect_dev` |

The two blocks share the same suffix pattern, and so do the two XLink blocks
(`xlink dev 181xx` / `xlink containers 182xx`), so a port translates by eye.

Both get their backing services from `script/xinfra.sh`, which takes a profile:

```bash
bash script/xinfra.sh up                       # demo stack      (28250-28258)
bash script/xinfra.sh --profile=dev up         # development stack (28150-28158)

bash script/xcontainers.sh up     # demo: core 28280, console 28200, transports 28281-28287
bash script/xdev.sh up            # dev : core 28180, console 28100, transports 28181-28187
```

Nothing is shared: separate PostgreSQL, Cassandra, ZooKeeper and Kafka. That is
what makes `xcontainers.sh` (demo) and `xdev.sh` (debugging) safe to run together
— no mutual-exclusion lock is involved any more.

Ports live in `script/deploy/deploy.env` as two blocks (`C_*` and `D_*`); the
scripts export the selected block under the generic names (`CORE_HTTP_PORT`, …)
that the compose files and `script/deploy/env/*.env` already consume.

### Accounts and credentials

Every password lives in **`script/xaccount`**, which is git-ignored:

```bash
cp script/xaccount.example script/xaccount   # then fill it in by hand
```

The scripts refuse to start without it. The file holds the platform
administrator, the demo tenant/customer users and the infrastructure credentials
(PostgreSQL, Redis, Cassandra, Kafka, Mailpit) — nowhere else.

`script/xinfra.sh seed` installs the schema and the demo data into a running
database; it is idempotent (every statement is `CREATE ... IF NOT EXISTS`) and is
the step that restores demonstration content after `xinfra.sh reset`.

Host ports: the demo front door is **28280** (`CORE_HTTP_PORT`), the console
**28200**, the transports 28281–28287, edge 28290, executor 28291, report 28292,
swagger 28288. The development instance uses the same layout on **281xx**
(core 28180, console 28100, transports 28181–28187).

`script/deploy/compose.yml` is an aggregator that includes both layers for the
one-shot `docker compose up -d`; `script/deploy/up.sh` and `down.sh` delegate to
`xinfra.sh`.

For a multi-node installation (several core instances, separate gateways,
managed Kafka/Cassandra/PostgreSQL, load balancers, Kubernetes, upgrades and
backup targets) see `doc/deployment-distributed.md`. The single-host stack and the
cluster plan share the same images, environment variable names and ports.

Module-specific deployment assets stay in each module's `script/deploy/`.

