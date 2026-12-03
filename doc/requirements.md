# Requirements specification

Status: baseline for the SConnect product as it exists in this repository
(2026-11-26). It is the "what" document; `doc/parity.md` is the live evidence
matrix and `doc/deployment-distributed.md` is the "where it runs" document.

The requirement inventory follows the upstream documentation set of the release
this product is derived from (ThingsBoard PE 4.4.1: Concepts, User guide, Rule
engine, Installation). Each upstream capability is either kept with parity,
kept with a documented difference, or listed as a gap in `doc/parity.md`.

## 1. Purpose and scope

SConnect is an IoT platform assembled from five independently buildable modules:

| Module | Scope |
| --- | --- |
| `core` | entities, telemetry, alarms, rule engine, query service, migration, background workers |
| `connectivity` | protocol gateways and the MQTT client library; the integration executor and plugins live in `core` |
| `webconsole` | the only user interface (Vue 3) |
| `edgeruntime` | on-site runtime with a local database, offline queue and cloud sync |
| `productservices` | external service adapters (placeholder today) |

In scope: multi-tenant device management, data ingestion over standard IoT
protocols, rule-based processing, dashboards, alarms, notifications, edge
computing, integrations, reporting, and the operational surface (queues,
monitoring, backup, upgrade).

Out of scope: commercial licence enforcement, the original Angular UI, Trendz as
a bundled product, and any SaaS-only capability that requires a hosted service.

## 2. Actors

| Actor | Description |
| --- | --- |
| System administrator | Installs the platform, owns global settings, creates the first tenant. |
| Tenant administrator | Owns a tenant, its users, customers, devices and dashboards. |
| Customer user | Sees only the entities assigned to its customer. |
| Device | Connects over HTTP, MQTT, CoAP, LwM2M or SNMP and exchanges telemetry, attributes, RPC. |
| Edge runtime | On-site agent that buffers data offline and synchronises with the cloud. |
| External system | Talks to the platform through integrations (HTTP, MQTT, Kafka, …) or the REST API. |
| Operator | Runs and observes the deployment (metrics, logs, backups, upgrades). |

## 3. Conventions

- **MUST / SHOULD / MAY** follow RFC 2119.
- **Status** is one of: `covered` (implemented and verified), `partial`
  (implemented, verification or UI missing), `gap` (missing or unverified).
  The authoritative status lives in `doc/parity.md`; the values here are a
  summary and must not be used as evidence.
- Every requirement has an identifier `FR-<domain>-<n>` or `NFR-<domain>-<n>` so
  tests, gaps and pull requests can reference it.

## 4. Functional requirements

### 4.1 Authentication, sessions and security — `FR-AUTH`

| ID | Requirement | Priority | Status |
| --- | --- | --- | --- |
| FR-AUTH-01 | A user MUST log in with e-mail and password and receive an access token and a refresh token. | MUST | covered |
| FR-AUTH-02 | The session MUST be refreshable without re-entering credentials, and logout MUST invalidate it. | MUST | covered |
| FR-AUTH-03 | Public self-registration MUST be configurable per installation. | SHOULD | partial |
| FR-AUTH-04 | Two-factor authentication MUST be available per user. | SHOULD | partial |
| FR-AUTH-05 | OAuth2 client and domain administration MUST remain available through the API; the console login page offers password login only (product decision). | SHOULD | partial |
| FR-AUTH-06 | Users MUST be able to mint long-lived API keys for automation. | MUST | partial |
| FR-AUTH-07 | Permissions MUST be evaluated per resource and operation, including group-scoped permissions. | MUST | covered |
| FR-AUTH-08 | Every request MUST be attributable to a tenant, user and customer scope in the audit log. | MUST | partial |
| FR-AUTH-09 | Secrets (JWT signing key, keystores, database passwords) MUST come from configuration or a secret store, never from the repository. | MUST | covered |

Acceptance: unauthenticated calls to protected routes return 401; a customer user
cannot read another customer's entities; audit records carry tenant and user.

### 4.2 Tenancy and subscription usage — `FR-TEN`

| ID | Requirement | Priority | Status |
| --- | --- | --- | --- |
| FR-TEN-01 | A system administrator MUST create, suspend and delete tenants. | MUST | covered |
| FR-TEN-02 | A tenant profile MUST define limits (devices, assets, users, customers, edges, …) and rate limits. | MUST | covered |
| FR-TEN-03 | Exceeding a profile limit MUST fail the operation with an explicit error, never silently degrade. | MUST | partial |
| FR-TEN-04 | Usage statistics (API usage, device counts) MUST be recorded and queryable per tenant. | MUST | partial |
| FR-TEN-05 | The hierarchy tenant → customer → user MUST be enforced on every entity lookup. | MUST | covered |

### 4.3 Users, customers and ownership — `FR-ORG`

| ID | Requirement | Priority | Status |
| --- | --- | --- | --- |
| FR-ORG-01 | A tenant administrator MUST manage users, roles and activation state. | MUST | covered |
| FR-ORG-02 | A tenant administrator MUST manage customers and assign devices, assets, entity views and dashboards to them, including a public customer. | MUST | covered |
| FR-ORG-03 | De-assignment MUST preserve the entity and clear its owner. | MUST | covered |
| FR-ORG-04 | Group and entity-group permissions MUST be manageable through the API. | SHOULD | partial |

### 4.4 Devices, assets and entity model — `FR-ENT`

| ID | Requirement | Priority | Status |
| --- | --- | --- | --- |
| FR-ENT-01 | The platform MUST provide devices, assets, entity views, device profiles and asset profiles with CRUD, search and paging. | MUST | covered |
| FR-ENT-02 | Device credentials MUST support access token, MQTT basic, X.509 and provisioning; credentials MUST be rotatable. | MUST | covered |
| FR-ENT-03 | Device claiming MUST be supported so an end user can bind a pre-provisioned device. | SHOULD | partial |
| FR-ENT-04 | Relations MUST be typed, directional and queryable in both directions. | MUST | covered |
| FR-ENT-05 | Every entity MUST expose attributes, telemetry and audit events with the same permission model. | MUST | covered |

### 4.5 Connectivity and protocol gateways — `FR-CON`

| ID | Requirement | Priority | Status |
| --- | --- | --- | --- |
| FR-CON-01 | Device HTTP API and MQTT 3.1.1 MUST be available, including TLS variants. | MUST | covered |
| FR-CON-02 | CoAP, LwM2M and SNMP MUST be available as separate gateway processes. | SHOULD | partial |
| FR-CON-03 | Gateways MUST authenticate devices against core and MUST NOT open the main database. | MUST | covered |
| FR-CON-04 | Payload formats MUST include JSON; Protobuf MUST be supported where the upstream release supports it. | MUST | covered |
| FR-CON-05 | Per-tenant and per-device rate limits MUST be enforceable at the gateway. | SHOULD | partial |
| FR-CON-06 | Gateways MUST be horizontally scalable; a new instance MUST join discovery and receive partitions without a restart of the others. | MUST | covered |
| FR-CON-07 | Device sessions and subscriptions MUST survive a gateway restart through the shared cache. | MUST | partial |

### 4.6 Telemetry, attributes and calculated fields — `FR-TS`

| ID | Requirement | Priority | Status |
| --- | --- | --- | --- |
| FR-TS-01 | Time-series data MUST be storable in SQL and in Cassandra, selectable by configuration. | MUST | covered |
| FR-TS-02 | Latest values MUST be readable with one query per entity set. | MUST | covered |
| FR-TS-03 | Attribute scopes (tenant, customer, device, shared, server) MUST be honoured on read and write. | MUST | covered |
| FR-TS-04 | Retention MUST be configurable (`TS_KV_TTL`); zero means keep forever. | MUST | covered |
| FR-TS-05 | Calculated fields MUST be definable per entity and evaluated on ingest. | SHOULD | partial |
| FR-TS-06 | Time-series queries MUST support aggregation, interval and ordering. | MUST | covered |

### 4.7 Alarms — `FR-ALM`

| ID | Requirement | Priority | Status |
| --- | --- | --- | --- |
| FR-ALM-01 | Alarm rules MUST be creatable per device profile, entity type and severity. | MUST | covered |
| FR-ALM-02 | An alarm MUST support active/cleared acknowledgement, severity change and comments. | MUST | covered |
| FR-ALM-03 | Alarm changes MUST be pushed to subscribers over WebSocket. | MUST | covered |
| FR-ALM-04 | Alarm queries MUST support status, severity, type and time filters with paging. | MUST | covered |

### 4.8 Rule engine — `FR-RE`

| ID | Requirement | Priority | Status |
| --- | --- | --- | --- |
| FR-RE-01 | Rule chains MUST be editable as a graph with filter, enrichment, transformation, action and external nodes. | MUST | covered |
| FR-RE-02 | The root rule chain MUST process every ingested message unless a device profile overrides it. | MUST | covered |
| FR-RE-03 | Script nodes MUST run in an isolated executor with a time and size limit. | MUST | covered |
| FR-RE-04 | Rule nodes MUST expose descriptors so the console can render their configuration forms. | MUST | covered |
| FR-RE-05 | Rule-engine processing MUST scale by Kafka partitions and survive a node loss without losing acknowledged messages. | MUST | covered |
| FR-RE-06 | Debug events MUST be collectable per rule node for troubleshooting. | SHOULD | partial |

### 4.9 Dashboards and widgets — `FR-DASH`

| ID | Requirement | Priority | Status |
| --- | --- | --- | --- |
| FR-DASH-01 | Dashboards MUST support multiple states, grids and aliases. | MUST | covered |
| FR-DASH-02 | The console MUST render entity tables, charts, maps, alarms and control widgets from widget bundles. | MUST | partial |
| FR-DASH-03 | Widgets MUST subscribe to telemetry and alarm updates over WebSocket. | MUST | covered |
| FR-DASH-04 | SCADA symbols MUST be usable in dashboards. | SHOULD | partial |
| FR-DASH-05 | Dashboards MUST be assignable to customers, including public dashboards. | MUST | covered |

### 4.10 Notifications — `FR-NOTIF`

| ID | Requirement | Priority | Status |
| --- | --- | --- | --- |
| FR-NOTIF-01 | Notification templates, targets and rules MUST be configurable per tenant. | MUST | partial |
| FR-NOTIF-02 | The notification centre MUST deliver in-app notifications over WebSocket and e-mail through SMTP. | MUST | partial |
| FR-NOTIF-03 | Delivery state MUST be tracked per recipient. | SHOULD | partial |

### 4.11 RPC, OTA and jobs — `FR-OPS-FEAT`

| ID | Requirement | Priority | Status |
| --- | --- | --- | --- |
| FR-OPS-01 | Server-side and client-side RPC MUST be supported with request/response correlation and timeouts. | MUST | covered |
| FR-OPS-02 | Persistent RPC MUST be queued for devices that reconnect later. | SHOULD | partial |
| FR-OPS-03 | OTA packages MUST be uploadable, assignable and downloadable by devices. | MUST | partial |
| FR-OPS-04 | Scheduled events MUST be creatable and executed without an external scheduler. | SHOULD | gap |
| FR-OPS-05 | Reports MUST be generated on demand and on schedule and stored for later download. | SHOULD | gap (API present, UI and scheduling missing) |

### 4.12 Integrations — `FR-INT`

| ID | Requirement | Priority | Status |
| --- | --- | --- | --- |
| FR-INT-01 | Integrations MUST support HTTP, MQTT, Kafka, CoAP, OPC-UA, RabbitMQ, Pulsar, Pub/Sub, AWS, Azure, Tuya and TCP/UDP (the plugins under `core/src/integration`). | MUST | covered |
| FR-INT-02 | Uplink and downlink converters MUST be configurable per integration. | MUST | covered |
| FR-INT-03 | Integration traffic MUST run in a separate process (`integration-executor`) and scale by consumer group. | MUST | covered |
| FR-INT-04 | A failed integration MUST NOT block device ingestion. | MUST | covered |

### 4.13 Edge computing — `FR-EDGE`

| ID | Requirement | Priority | Status |
| --- | --- | --- | --- |
| FR-EDGE-01 | An edge MUST be creatable per tenant with its own routing key and secret. | MUST | covered |
| FR-EDGE-02 | The edge runtime MUST keep a local database and continue processing while offline. | MUST | covered |
| FR-EDGE-03 | Telemetry, attributes, alarms and entity changes MUST synchronise in both directions after reconnection. | MUST | covered |
| FR-EDGE-04 | Edge instructions and assigned entities MUST be manageable from the console. | MUST | covered |
| FR-EDGE-05 | An edge MUST expose its local MQTT/CoAP/LwM2M listeners for on-site devices. | SHOULD | partial |

### 4.14 AI assistance — `FR-AI`

| ID | Requirement | Priority | Status |
| --- | --- | --- | --- |
| FR-AI-01 | AI chat and solution generation MUST be callable through the core API with per-tenant usage accounting. | SHOULD | partial |
| FR-AI-02 | AI features MUST require an explicit configuration (endpoint, token provider) and MUST fail clearly when unavailable. | MUST | covered |
| FR-AI-03 | AI MUST NOT block ingestion or rule-engine processing. | MUST | covered |

### 4.15 Version control, import/export and templates — `FR-DATA`

| ID | Requirement | Priority | Status |
| --- | --- | --- | --- |
| FR-DATA-01 | Entities MUST be exportable and importable as a versioned document. | SHOULD | partial |
| FR-DATA-02 | Git-backed version control of entities MUST be available through the API. | SHOULD | gap |
| FR-DATA-03 | Solution templates (smart retail, water metering, fleet tracking, …) MUST be installable. | SHOULD | gap |
| FR-DATA-04 | The IoT Hub catalogue MUST be browsable and installable. | MAY | gap |

### 4.16 Administration and operations — `FR-ADM`

| ID | Requirement | Priority | Status |
| --- | --- | --- | --- |
| FR-ADM-01 | Queue configuration and queue statistics MUST be visible to the administrator. | MUST | partial |
| FR-ADM-02 | Each process MUST expose a health endpoint and metrics. | MUST | covered |
| FR-ADM-03 | Database schema upgrades MUST run automatically at core startup from the shipped upgrade scripts. | MUST | covered |
| FR-ADM-04 | The installer MUST create the schema and system data exactly once. | MUST | covered |
| FR-ADM-05 | White-labelling (logo, title, colour) MUST be configurable per tenant. | MAY | gap |

### 4.17 Audit and events — `FR-AUD`

| ID | Requirement | Priority | Status |
| --- | --- | --- | --- |
| FR-AUD-01 | Every create, update and delete MUST produce an audit record with tenant, user, entity and outcome. | MUST | covered |
| FR-AUD-02 | Audit records MUST be queryable per entity and per tenant with paging. | MUST | covered |
| FR-AUD-03 | Entity lifecycle events (created, updated, deleted, assigned) MUST be publishable to the rule engine. | MUST | covered |
| FR-AUD-04 | An external audit sink (for example Elasticsearch) MUST be configurable. | MAY | partial |

### 4.18 Mobile application support — `FR-MOB`

| ID | Requirement | Priority | Status |
| --- | --- | --- | --- |
| FR-MOB-01 | The platform MUST expose mobile application bundles and their versions through the API. | SHOULD | partial |
| FR-MOB-02 | The console MUST be able to show the QR/deep links configured for the mobile app. | MAY | partial |

## 5. Non-functional requirements

### 5.1 Performance — `NFR-PERF`

| ID | Requirement |
| --- | --- |
| NFR-PERF-01 | For every capability kept from the upstream release, throughput and latency MUST meet or beat the upstream figures measured with the same scenario, dataset and hardware. Evidence is recorded per release. |
| NFR-PERF-02 | Ingestion MUST remain linear when gateway instances are added, up to the number of `transport-api` partitions. |
| NFR-PERF-03 | A telemetry write MUST NOT wait for rule-engine processing to finish. |
| NFR-PERF-04 | Dashboard updates MUST reach a subscribed browser within one second on a local cluster (observed target: ~150 ms in the single-host stack). |
| NFR-PERF-05 | Report rendering MUST be bounded and cancellable; a slow report MUST NOT exhaust the executor. |

### 5.2 Availability and resilience — `NFR-AVL`

| ID | Requirement |
| --- | --- |
| NFR-AVL-01 | Losing one core, gateway, worker, Kafka broker, ZooKeeper node or Cassandra node MUST NOT stop ingestion or the API. |
| NFR-AVL-02 | Lost Kafka messages are not acceptable: replication 3 with `min.insync.replicas=2` is the production baseline. |
| NFR-AVL-03 | There MUST be no degraded mode and no silent feature disabling; an unavailable dependency produces an explicit error. |
| NFR-AVL-04 | Retries apply only to idempotent operations; callers are protected by circuit breakers. |
| NFR-AVL-05 | An upgrade MUST be possible without downtime when the schema change is additive. |

### 5.3 Scalability — `NFR-SCL`

| ID | Requirement |
| --- | --- |
| NFR-SCL-01 | Core, gateways, workers and console MUST be horizontally scalable independently. |
| NFR-SCL-02 | The rule engine MUST be splittable from the API (`SC_SERVICE_TYPE=sc-rule-engine` / `sc-core`). |
| NFR-SCL-03 | Scaling a gateway MUST NOT require restarting the other instances. |
| NFR-SCL-04 | The platform MUST support at least 100k online devices per cluster with the topology in `doc/deployment-distributed.md`. |

### 5.4 Security — `NFR-SEC`

| ID | Requirement |
| --- | --- |
| NFR-SEC-01 | Secrets MUST NOT be stored in the repository or in built images. |
| NFR-SEC-02 | TLS MUST be available for HTTP, MQTT, CoAP/LwM2M (DTLS), Cassandra and Kafka. |
| NFR-SEC-03 | Access tokens MUST be short-lived and refreshable; API keys MUST be revocable. |
| NFR-SEC-04 | Tenant isolation MUST be enforced in every query path, including exports and reports. |
| NFR-SEC-05 | Security scanning MUST stay local and offline (policy A in `doc/principles.md`). |

### 5.5 Operability — `NFR-OPS`

| ID | Requirement |
| --- | --- |
| NFR-OPS-01 | Every script MUST exist as a `.sh` and a `.ps1` pair; Linux runs only `.sh`, Windows only `.ps1`. |
| NFR-OPS-02 | `script/test/run.sh` and every `script/check/*.sh` MUST pass offline before a change is complete. |
| NFR-OPS-03 | Logs MUST go to stdout and carry correlation identifiers across modules. |
| NFR-OPS-04 | Backup and restore procedures MUST be documented and drilled; RPO/RTO targets are in `doc/deployment-distributed.md`. |
| NFR-OPS-05 | Configuration MUST be external to the artifacts and loaded at runtime. |

### 5.6 Maintainability and naming — `NFR-MNT`

| ID | Requirement |
| --- | --- |
| NFR-MNT-01 | No module may import source from another module; cross-module use goes through versioned artifacts or APIs. |
| NFR-MNT-02 | Package root `com.sconnect`, class prefix `Sc`, environment prefix `SC_`; the product name does not appear in identifiers (`doc/naming.md`). |
| NFR-MNT-03 | Licence text stays plain text only: `LICENSE`, `LICENSES`, SPDX headers. No header tooling, no licence plugins. |
| NFR-MNT-04 | Every module build, test, package and deploy step MUST be runnable on its own. |
| NFR-MNT-05 | Java 25 is the compile and runtime baseline; Vue 3 is the only UI. |

### 5.7 Compatibility and usability — `NFR-UX`

| ID | Requirement |
| --- | --- |
| NFR-UX-01 | The REST API MUST remain compatible with the upstream 4.4.x shape for kept routes; differences are recorded in `doc/parity.md`. |
| NFR-UX-02 | The console MUST be usable on current Chromium and Firefox, with the existing English and Chinese bundles. |
| NFR-UX-03 | Errors shown to an operator MUST name the failing configuration key or dependency, not a generic failure. |

## 6. Constraints and assumptions

- The upstream release is fixed at 4.4.1; moving to a newer upstream requires a
  new parity baseline and a new `doc/upstream-diff.md` run.
- Upstream Maven coordinates (`org.thingsboard:*`) stay as they are: renaming
  them breaks dependency resolution.
- The Angular UI is not maintained. `webconsole` is the only UI.
- The installer runs once per database. A second run aborts by design.
- Historical upgrade scripts and demo assets under
  `core/src/application/src/main/data` keep the upstream names on purpose.
- No external SaaS is required for build, test or security scanning.

## 7. Out of scope

| Item | Reason |
| --- | --- |
| Licence validation, quotas, white-label gating, heartbeat | removed by `doc/principles.md` |
| Angular console (`ui-ngx`) | replaced by `webconsole` |
| Trendz as a bundled product | external product; only the proxy route remains |
| A hosted marketplace backend | no service in this deployment exists to back it |
| Multi-region active/active | not designed; the plan covers one region with HA |

## 8. Acceptance and traceability

A requirement is satisfied only when all three hold:

1. `doc/parity.md` marks the capability `done`, or the gap is recorded with a
   decision;
2. an automated check covers it (`script/test/run.sh api|parity|ui`,
   `script/deploy/smoke.sh`, or a module test);
3. `doc/changelog.md` records the change.

Run before release:

```bash
./script/test/run.sh
./script/check/endpoints.sh
./script/check/naming.sh
./script/check/scripts.sh
./script/check/service-types.sh
./script/check/widgets.sh
```

`script/check/openapi.sh` needs a running core; `script/check/upstream-diff.sh`
needs an upstream tree and is skipped when none is present.

## 9. Open gaps

The following capabilities are delivered by the API but not end-to-end yet; they
are tracked in `doc/parity.md` and block a "full parity" claim:

| Area | Gap |
| --- | --- |
| Reports | API present; console module and scheduling missing |
| Scheduler events | no console module |
| Secrets and encryption keys | no console module |
| White labelling | no console module |
| Agent applications | API only |
| Solution templates, IoT Hub, export/import | API only |
| Git version control | API only |
| Trendz | proxy route only |
| CoAP / LwM2M / SNMP | smoke-tested, not covered by the offline suites |
