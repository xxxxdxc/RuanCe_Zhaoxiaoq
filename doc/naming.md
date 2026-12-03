# Naming rules

## Project name

The project is identified as **`sconnect`** (lowercase, no separators) in the
directory, image and Compose project names. The display name is **SConnect**.

Inside the code the package root is `com.sconnect`, Java class names that carry
a product prefix use `Sc`, and environment variables that belong to the platform
use the `SC_` prefix. The retired brand never appears in an identifier, a file
name, or a configuration key outside the licence text.

## Rules

1. One or two English words, lowercase, concatenated.
2. No `-` or `_` separators.
3. No `tb`, `thingsboard`, `msa`, `vc`, `js`, or `edqs`.
4. Protocol names are allowed: `mqtt`, `http`, `coap`, `lwm2m`, `snmp`, `git`, `api`.
5. Package root: `com.sconnect`.
6. Product prefix in Java class names: `Sc` for new names (`ScMsg`, `ScServiceTypes`) and `Sconnect` for names that carry the full word (`SconnectException`, `SconnectErrorCode`). Both forms are accepted; neither is an identifier for the retired brand.
7. Product prefix in environment variables: `SC_` (for example `SC_QUEUE_TYPE`).
8. License text and SPDX headers are exempt.
9. Third-party coordinates and their API names are exempt: they cannot be renamed.

## Enforcement

`script/check/naming.sh` scans `deliverable/` and `script/`. It ignores:

- build output (`target/`, `dist/`), `node_modules/`, and lockfile integrity hashes;
- third-party coordinates and artefacts (`org.thingsboard`, `repo.thingsboard.io`, `thingsboard-*.jar`);
- third-party API type names that our code must reference (`TbAiClient`, `TbAiResponse`, `TbAiHeaders`, `TbHttpRequest`, `ChannelProtocol.TB_REQUEST`, …).

SQL, CQL, test fixtures and the migration helpers in `script/database` are in
scope. They used to be excluded, and that is exactly where `tb_user`,
`tb_cluster`, `tb_schema_settings` and the `tb_rule_engine.main` queue survived a
whole refactor while the build stayed green.

## Upstream compatibility assets

One directory is deliberately left out of the check: `core/src/application/src/main/data`.
It holds the historical upgrade scripts (which must name the tables of the release
they migrate) and the demo assets copied from the upstream release. Those are data,
not our source code; rewriting them would break the upgrade path and the demo
content, so the check excludes the directory and this file records why.

Everything else was renamed in the 2026-11-26 pass: the dead `thingsboard.yml` and
`thingsboard-openapi.properties` copies were deleted, the five `*TbAi*` classes that
belonged to us became `*ScAi*`, and the package root, environment prefixes, image
names, and class prefixes all use `sconnect` / `SC_` / `Sc`.

## Module names

| Module | Responsibility |
|---|---|
| `core` | Platform core and background workers |
| `connectivity` | Protocol gateways and the MQTT client library |
| `webconsole` | Vue 3 web console |
| `edgeruntime` | On-site runtime |
| `productservices` | External service adapters |

## Upstream module mapping

The right column is the path in this repository, not a rename plan.

| Upstream | Here |
|---|---|
| msa, tb-node | `core` (`application`, `common`, `dao`, …) |
| tb-mqtt-transport | `connectivity/src/transport/mqtt` |
| tb-http-transport | `connectivity/src/transport/http` |
| tb-coap-transport | `connectivity/src/transport/coap` |
| tb-lwm2m-transport | `connectivity/src/transport/lwm2m` |
| tb-snmp-transport | `connectivity/src/transport/snmp` |
| netty-mqtt | `connectivity/src/netty-mqtt` |
| integration-executor | `core/src/integration/executor` (`service.type=sc-integration-executor`) |
| js-executor | `core` worker (`service.type=js-executor`) |
| vc-executor | `core` worker (`service.type=sc-vc-executor`) |
| edqs | `core/src/edgequery` |
| migrator | `core/src/migrator` |
| monitoring | `core/src/monitoring` |
| report, web-report | `core/src/report` (`service.type=sc-report`) |
| rule-engine | `core/src/rule-engine` |
| rest-client | `core/src/rest-client` |
| dao | `core/src/dao` |
| common | `core/src/common` |
| web-ui, ui-ngx | `webconsole` |
| tb-edge | `edgeruntime` |
| tb-product | `productservices` (placeholder) |
| black-box-tests | `script/test` and `script/deploy/scenarios.py` |
| packaging | removed; boot jars only (`script/build-source.sh`) |
| tools | `script/` |

The `service.type` values the code accepts are `monolith`, `sc-core`,
`sc-rule-engine`, `sc-transport`, `sc-integration-executor`, `sc-vc-executor`,
`sc-report`, `js-executor`, and `task-processor`.

## Package mapping

| Old package | New package |
|---|---|
| org.thingsboard.common | com.sconnect.common |
| org.thingsboard.server | com.sconnect.server |
| org.thingsboard.dao | com.sconnect.server.dao |
| org.thingsboard.queue | com.sconnect.server.queue |
| org.thingsboard.rule.engine | com.sconnect.rule.engine |
| org.thingsboard.edge | com.sconnect.edge |
| org.thingsboard.mqtt | com.sconnect.mqtt |
| org.thingsboard.rest.client | com.sconnect.rest |
| org.thingsboard.script | com.sconnect.script |
| org.thingsboard.monitoring | com.sconnect.monitoring |
| org.thingsboard.migrator | com.sconnect.migrator |
| org.thingsboard.license | removed |

## Build and runtime names

| Old | New |
|---|---|
| groupId org.thingsboard | groupId com.sconnect |
| parent artifactId thingsboard | parent artifactId sconnect |
| `TB_*` environment variables | `SC_*` environment variables |
| `thingsboard/tb-node` image | `sconnect/app` image, container command `core.jar` |
| `tb-*` module directories | `core`, `connectivity`, `edgeruntime`, `webconsole`, `productservices` |

## Checking

Run the naming check from the repository root:

```bash
./script/check/naming.sh
```

The check skips `LICENSE`, `LICENSES`, SPDX lines, `.tmp/`, `doc/assistant/`, the
parity fixtures, and the upstream compatibility assets under
`core/src/application/src/main/data`.
