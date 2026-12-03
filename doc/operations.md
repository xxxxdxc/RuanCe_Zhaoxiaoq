# Operations

## Health checks

Every deployable exposes a health endpoint. Load balancers and orchestrators use it to remove unhealthy instances.

## Metrics and logs

- Prometheus metrics are exposed by each service.
- Logs are written to standard output and collected by the platform logging stack.
- Correlation identifiers are passed across module boundaries.

## Sizing a single machine

The local topology runs the whole dependency layer plus up to nine JVMs on one
host, so the memory budget matters:

| Consumer | Budget |
| --- | --- |
| Docker layer (3x Kafka, Cassandra, PostgreSQL, Redis, ZooKeeper) | ~7 GB |
| Core (`-Xms1g -Xmx2g`) | ~3 GB |
| Edge (`-Xms512m -Xmx1g`) | ~2 GB |
| Transports (`-Xms256m -Xmx512m` each) | ~1 GB each |
| Integration executor (`-Xms256m -Xmx512m`) | ~1 GB |
| Editor / build tooling | ~2-4 GB |

The process list lives in `script/deploy/run.sh`: `core`, `edge`,
`integration-executor` and one entry per transport, each with its own environment
file under `script/deploy/env/`. The integration executor is not part of the
compose dependency layer because it is our code, only its backends are.

`script/xdev.sh up` starts the default subset through that same script (core, http
transport, mqtt transport #1, integration executor) plus a Vite dev server; `--all`
adds the rest. The container equivalent is `script/xcontainers.sh up`, and the
backing services come from `script/xinfra.sh up`. Only one of the two application
modes may run at a time — they share host ports and the same database.

## Smoke and downlink checks
`script/deploy/smoke.sh` asserts the running topology. Two optional flows create
fixtures on demand and can be added to the same run:

- `--provision-edge` creates an edge and prints the routing key and secret for
  `env/edge.env`;
- `--downlink` provisions a rule chain with an integration-downlink node, a device
  profile, a device and a `DOWNLINK` converter, then asserts that the message
  travels back through the integration executor as the response to the next uplink
  (`script/deploy/downlink_check.py` does the same on its own).

On WSL the default is 50% of the host memory, which is not enough for this mix:
the kernel then kills the largest process and the editor server usually goes
with it, which shows up as an endless `Reconnecting...`. `~/.wslconfig` must
raise the limit, for example:

```ini
[wsl2]
memory=24GB
swap=12GB
autoMemoryReclaim=gradual
vmIdleTimeout=86400000
```

`vmIdleTimeout` matters on WSL 2.7: the utility VM otherwise shuts down after
60 seconds of inactivity, which also tears down every process inside it.

## Backup

- PostgreSQL: regular logical or physical backups.
- Cassandra: snapshot before upgrades.
- Edge local database: scheduled backup on site.

## Upgrade

1. Back up databases.
2. Run the database migration job.
3. Deploy new service versions.
4. Verify health checks and key dashboards.
5. Roll back if a critical check fails.

## Failure handling

- No degraded mode and no silent feature disabling.
- Unavailable dependencies produce explicit errors.
- Retries apply only to idempotent operations.
- Circuit breakers protect callers from repeated failures.

## Script execution

- On Linux and WSL, run `script/build.sh`, `script/test.sh`, and `script/package.sh`.
- On Windows, run `script/build.ps1`, `script/test.ps1`, and `script/package.ps1`.
- `script/check/scripts.sh` verifies that every entry script has both a `.sh` and a `.ps1` counterpart, and that Linux scripts never invoke PowerShell.
- The CI matrix runs shell checks on Ubuntu and PowerShell parsing on Windows.

## Local toolchain (WSL, no sudo)

All tools are user-level. `source /home/haidescs/envs/sconnect/activate.sh` puts them on `PATH`; `~/.bashrc` sources it automatically.

| Tool | Location |
| --- | --- |
| Node.js 22.22.0 | `/home/haidescs/tools/node22` |
| pnpm | `/home/haidescs/.local/bin` |
| JDK 25 | `/home/haidescs/tools/jdk25/usr/lib/jvm/java-25-openjdk-amd64` |
| Maven 3.9.9 | `/home/haidescs/tools/maven39` |

## Build verification

```bash
# clean tree (source archive or fresh clone): every boot jar + console bundle
script/build-source.sh

# backend: every reactor module compiles, tests compile too
cd deliverable/core/src && mvn -DskipTests -Dpkg.skip=true test-compile

# frontend: production bundle
cd deliverable/webconsole/src && pnpm --filter webconsole build
```

All of them must finish green before a change is considered complete.
`script/build-source.sh` skips the upstream Gradle OS packaging (deb/rpm) and only
builds the boot jars; `pnpm --filter webconsole typecheck` runs the Vue type checker
separately.

### Toolchain notes

- Java 25 disables annotation processing by default; the reactor passes `-proc:full` and lets Lombok load from the compile classpath. Do not add `annotationProcessorPaths` for Lombok: the processor then cannot resolve `org.springframework.context.annotation.Lazy`, which `lombok.config` lists as copyable, and field-level `@Getter` handlers are silently skipped.
- Any "cannot find symbol" cascade in a module should first be checked for a file whose public type name does not match its file name. That error is raised before annotation processing, so it disables Lombok for the whole module.
- Upstream artefacts keep their upstream coordinates (`org.thingsboard:tbel`, `org.thingsboard.ai:common`, `org.thingsboard:gradle-maven-plugin`, `org.thingsboard:protobuf-dynamic`, `org.thingsboard.langchain4j`, `org.thingsboard:springdoc-openapi-starter-webmvc-ui`). Renaming them breaks dependency resolution.

### Maven repository id

The build declares `sconnect-public-repo` in `deliverable/core/src/pom.xml` and
`deliverable/edgeruntime/src/pom.xml`, `sconnect-repo` as a plugin repository, and
`sconnect-repo-deploy` as a distribution repository, all pointing at the upstream
artifactory. `~/.m2/settings.xml` must exclude those ids from any wildcard mirror:

```xml
<mirrorOf>*,!sconnect-public-repo,!sconnect-repo,!sconnect-repo-deploy,!gradle-releases</mirrorOf>
```

If the local cache was populated under the project's previous repository id,
offline resolution fails with `present, but unavailable` for the imported BOMs.
Fix the tracking metadata once instead of deleting the cache:

```bash
grep -rl '<previous-id>' ~/.m2/repository --include=_remote.repositories \
  | xargs -r sed -i 's/<previous-id>/sconnect-public-repo/g'
```


## Contract checks

`script/check/` holds the mechanical checks that guard the rewrite. They run
without network access and are cheap enough to run before every commit:

| Script | What it prevents |
| --- | --- |
| `naming.sh` | upstream brand and coordinates in source, SQL and scripts |
| `scripts.sh` | a `.sh` or `.ps1` entry point without its counterpart |
| `service-types.sh` | a `service.type` value spelled out again, or one that no `ServiceType` accepts |
| `endpoints.sh` | a console call that no controller serves (see `endpoints-allowlist.txt` for the documented gaps) |
| `widgets.sh` | a widget type the viewer cannot render, or `doc/widgets.md` drifting from `viewer/widget-support.ts` (`--write` regenerates, `--check` fails) |
| `openapi.sh` | the generated API declarations drifting from `/v3/api-docs`; skipped with a notice when core is not reachable |
| `upstream-diff.sh` | silent divergence from the upstream behaviour; needs `SC_UPSTREAM_DIR` or an `upstream/4.4.1` ref, see `doc/upstream-diff.md` |

## Time series storage

Core runs in hybrid mode, and that is deliberate:

```
DATABASE_TS_TYPE=cassandra        # raw time series (ts_kv_cf)
DATABASE_TS_LATEST_TYPE=sql       # latest values (ts_kv_latest)
```

`POST /api/entitiesQuery/find` resolves latest values with a SQL join, so with
`DATABASE_TS_LATEST_TYPE=cassandra` every telemetry column in an entity query comes back
as `{"ts": 0, "value": ""}` — the symptom was empty telemetry columns in reports. Keep
latest on SQL whenever the entity query or the report renderer is used; Cassandra still
holds the raw history.

## Generated API client

The console's request and response types come from the server, not from memory:

```bash
script/gen/openapi-client.sh            # fetch /v3/api-docs (needs SC_TOKEN or /tmp/tok4)
script/gen/openapi-client.sh --report   # rewrite doc/api-client.md
script/check/openapi.sh                 # fail when the committed files are stale
```

Output lives in `deliverable/webconsole/src/apps/console/src/api/generated/`: `schema.d.ts`
(1025 schemas), `paths.ts` (706 paths, 837 operations) and the hand-written `client.ts`
that reuses `requestClient`. The document is only served at `/v3/api-docs` (not
`/api/v3/api-docs`) and requires an authenticated request.

`doc/api-client.md` lists every hand-written module with how many of its calls the
document describes, so `pnpm`-free review of “are we drifting?” is one command. Two known
limits are recorded there: handlers annotated `@Hidden` are absent from the document, and
handlers distinguished only by query parameters collapse into one entry.

Both the core and the integration executor print their contract at startup, so a
missing piece is visible in the log rather than in the first failing request:

```
[self-check] service.type=monolith (SC_CORE, mono=true) beans=2011 restEndpoints=900
[self-check] service.type=sc-integration-executor (SC_INTEGRATION_EXECUTOR) integrationTypeEnums=29 jsEngine=NashornJsInvokeService beans=469
[js] local engine globals: atob=function btoa=function decodeToString=function
```
