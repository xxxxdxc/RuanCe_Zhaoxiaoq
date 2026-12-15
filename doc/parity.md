# Parity matrix

Status of every ThingsBoard 4.4.1 PE capability in this product. This file is the
scale that decides whether "full parity" is reached, and it is the input for
planning: an area is only "done" when its row says so and the evidence column
points at something that runs.

## How to read this file

2026-12-08 frontend update: simulation remains `part` pending real-account browser integration. The production-registered simulation workspace menu contains grid simulation and tenant-admin permission management pages. Effective generic SIMULATION:WRITE (including supported ALL wildcards) controls menu visibility, engineer identity and page guards. Legacy dev URLs use the same guards. Existing backend role/group APIs grant scoped permissions; offline tests cover grants, conflicts, menus and route access. No backend changes are included.

Course extension (2026-12-07): grid simulation is `part`. The development page at
`/dev/simulation` now calls the authenticated simulation API from the separate
backend branch, validates results, and displays loading, success and error states.
It no longer supplies sample voltages. Offline tests cover request/state handling;
real backend calls and role/permission behaviour are not verified. The API is absent
from this branch's core until backend integration; contract checks should report
that gap. No exception is added to conceal it.

The development entrance at `/dev/entrance` displays the current platform session
and a login link. Formal role-aware menu integration is still pending. The manual
OpenApiPaths augmentation in `api/console/simulation.ts` is temporary and must be
removed when the backend OpenAPI declarations are regenerated.

| Column | Meaning |
| --- | --- |
| API | `yes` when a REST controller exists and is reachable in the running core |
| UI | `yes` fully wired in the Vue console, `part` when only parts exist, `no` when the console has no module |
| Verified | `smoke` covered by `script/deploy/smoke.sh`, `e2e` covered by `deliverable/webconsole/test`, `manual` exercised by hand with a recorded command, `-` never exercised since the refactor |
| Status | `done` = API + UI + verified; `part` = API complete but UI or verification missing; `gap` = missing or unverified capability |
| Module | Owning module from `readme.md` |

Rules that keep the matrix honest:

- A row moves to `done` only together with evidence; "the controller exists" is
  not evidence that the feature works.
- Anything intentionally dropped must appear in [Explicitly dropped](#explicitly-dropped)
  with a reason. Silent degradation is a defect.
- Every change to this file is recorded in `doc/changelog.md`.

Legend: ✔ yes · ◐ part · ✖ no · – not applicable

## Findings from the first console pass

The console was pointed at the running core (`pnpm dev`, `VITE_XY_TARGET` →
`http://localhost:8080`) and driven through the first user journeys. Results:

| Journey | Result | Note |
| --- | --- | --- |
| Login as tenant admin | ok | redirects to the home page with live counters (10 devices, 1 online, 9 notifications) |
| Home dashboard summary | ok | device/alarm/dashboard tiles read from the core |
| Device list | fixed | called `GET /api/tenant/deviceInfos`, which did not exist in the core; the request fell through to `/api/tenant/{tenantId}` and failed with `Invalid UUID string: deviceInfos`. The endpoint was added to `DeviceController` |
| Device details | ok | all tabs render (Details, Attributes, Telemetry, API, Calculated fields, Alarm rules, Alarms, Events, Relations, Audit logs) |
| Device telemetry tab | ok | shows `temperature=42`, `mqttTemperature=43` with last update times |
| Rule chain list | ok | `Root Rule Chain` and `Thermostat` listed with root markers |
| Rule chain editor | ok | `/ruleChains/{id}` renders the canvas (Input, Save Timeseries, Message Type Switch, filters) and the node palette (Filter 12 / Enrichment 11 / Transformation 12 / Action 30 / External 16) |
| Dashboard list | ok | four dashboards listed |
| Dashboard viewer | fixed | `/dashboards/{id}` renders the state tabs, the grids and the widgets (entity table, chart, alarms, map) and updates from the WebSocket push within ~150 ms |
| Alarm list | ok | loads with the empty state, filters and column set |
| Edge instances | ok | loads `No data` for the default tenant, which is correct because the smoke edge belongs to the smoke tenant || Integrations | fixed | the executor process now runs; the console lists, creates and deletes integrations with their webhook URL, and a webhook created the device and stored the telemetry |
| WebSocket `/api/ws` | ok | reconnects automatically; the only failures observed were during a core restart |

Open issues found during the pass:

- the integration editor must not send `remote`: the flag decides whether the
  platform hands the messages to an external peer over gRPC instead of starting
  the integration in the executor pool, and it belongs to that peer's session.
  A payload with `remote=true` was stored, listed and never started. Fixed in the
  core: `saveIntegration` forces `false` when creating and keeps the stored value
  when updating, and the console leaves the field out;
- the dashboard entity table used to rely on a 5 s poll: the `TIMESERIES`
  WebSocket subscription delivered the snapshot but the later updates were
  dropped. The cause was a client-side bug - the update handler mutated the raw
  row object handed to the `ref`, which bypasses the reactive proxy, so nothing
  re-rendered. The handler now writes through the proxy, the chart appends the
  pushed points the same way, and both widgets only keep a 60 s reload as a
  safety net. A published value shows up in about 150 ms;
- **rule node scripts work with TBEL but not with JavaScript in this build.** A
  chain whose first node is `script` with `scriptLang=JS` processes no message:
  the core logs `Failed to process message ... Last Rule Node: [RuleChain: X|RuleNode: Y]`
  and the message is dropped at that node. The same node with
  `scriptLang=SC_EXPRESSION` works, so `scenarios.py rulechain` pins TBEL and the JS
  path stays an open defect (the local engine serialises object results now, which
  was one cause, but something else still fails);
- the telemetry tab rendered the value type of numeric keys as `String`. Fixed:
  the REST layer serialises every value as a string, so
  `getAttributeValueType` now parses JSON scalars and objects before labelling
  the column (`temperature=42` shows `Integer` again);
- `intlify` reported a missing `OAuth 2.0` key; gone together with the OAuth2
  menu entry;
- the login page and the dev server banner still carried upstream author
  attribution (WeChat QR, GitHub/Gitee links, an ICP filing number and a
  contact e-mail). Removed: `tech-support.vue`, `GITHUB_URL`/`GITEE_URL`, the
  copyright defaults of the framework and the banner entry. The product
  placeholder filing number is `上海ICP备1023456号-1`.
- the map widget only looked for `latitude`/`longitude` as *shared attributes*
  with a hard-coded key pair, so a dashboard that publishes coordinates as
  telemetry showed "no coordinates to show" while the entity table next to it
  listed them. It now reads the widget's configured keys from attributes first and
  latest telemetry second. The missing base map tiles stay a known gap:
  [`doc/widgets.md`](widgets.md) is the generated matrix of what each widget type
  does and does not render.
- the generated API client found method drift that the endpoint check could not
  see, because that check compared paths only. Fixed: `api/console/relation.ts` now
  calls the published `/relations/info/from|to/{type}/{id}` and `/v2/relation`
  instead of the hidden v1 routes, `EventController` publishes its all-event-types
  listing again, and `SystemInfoController` publishes `/system/params` (its build
  info stays hidden). The drift report has no method mismatch left.
- four list pages called routes that do not exist: assets, edges, entity views and
  the user picker used `/tenant/assetInfos`, `/tenant/edgeInfos`,
  `/tenant/entityViewInfos` and paged `/users`. The first three fell through to
  `/tenant/{tenantId}` (`Invalid UUID string: assetInfos`), the last was missing a
  required parameter. They now call `/assetInfos/all`, `/edgeInfos/all`,
  `/entityViewInfos/all` and `/userInfos/all`. This is the same defect class as the
  `/tenant/deviceInfos` failure below, so the endpoint check needs to compare methods
  and exact segments (recorded in [`doc/gaps.md`](gaps.md)).
- the report service did not start: `SconnectReportApplication` scanned
  `com.sconnect.script.api.scExpression` instead of `...scexpression`, so its context
  aborted on a missing `ScExpressionInvokeService`. It boots now; generation still
  needs a template fixture and the console flow, tracked in
  [`doc/gaps.md`](gaps.md).

## Entity assignment is complete

`script/check/endpoints.sh` compares every console call with the controller
mappings, verb and exact segments included. The allowlist in
`script/check/endpoints-allowlist.txt` is now empty:

| Call | State |
| --- | --- |
| `POST`/`DELETE /api/customer/{customerId}/{entity}/{id}` | devices, assets, entity views and dashboards; a dashboard may be assigned to several customers |
| `POST`/`DELETE /api/customer/public/{entity}/{id}` | the four types again, against the tenant's public customer (`findOrCreatePublicCustomer(tenantId, tenantId)`) |
| `POST /api/dashboard/{id}/customers[/add|/remove]` | gone from the core (a 3.x shape); the console fans out over the per-customer routes and keeps its own function signatures |
| unassign | stores `CustomerId.NULL_UUID`, which is what the existing rows use |

Verified by API: assign answers `200`, a second assign is idempotent, unassign
answers `200`, and `/api/customer/{customerId}/dashboards` lists the dashboard
afterwards.

## Product decisions


| Decision | Effect |
| --- | --- |
| No OAuth2 sign-in in the web console | the login page only offers e-mail and password. The `oauth2-login` component, its API helper and the dashboard shortcuts are gone; the OAuth2 administration pages remain (mobile app bundles still reference OAuth2 clients) but are hidden from the sidebar |


## Summary

| Domain | API | UI | Verified | Status |
| --- | --- | --- | --- | --- |
| Authentication, sessions, 2FA | ✔ | ✔ | manual | part |
| Tenants, tenant profiles, subscription usage | ✔ | ✔ | - | part |
| Users, roles, group permissions, API keys | ✔ | ✔ | - | part |
| Customers and owners | ✔ | ✔ | - | part |
| Devices, device profiles, credentials, connectivity | ✔ | ✔ | smoke, manual | done |
| Assets, asset profiles, entity views, relations | ✔ | ✔ | - | part |
| Telemetry, attributes, calculated fields | ✔ | ✔ | smoke, manual | part |
| Alarms, alarm rules, comments | ✔ | ✔ | - | part |
| Rule engine, rule chains, component descriptors | ✔ | ✔ | manual | part |
| Dashboards, widget bundles, SCADA symbols | ✔ | ✔ | - | part |
| Notifications (templates, targets, rules, centre) | ✔ | ✔ | - | part |
| Queues, queue stats, monitoring | ✔ | ✔ | - | part |
| OTA packages | ✔ | ✔ | - | part |
| Edge management, edge events, sync | ✔ | ✔ | smoke, manual | done |
| Integrations and data forwarding | ✔ | ✔ | manual | done | the executor process runs, the console lists and creates integrations, an HTTP webhook lands as telemetry and the downlink converter answers the next uplink |
| Reports | ✔ | ✖ | - | gap |
| Secrets and encryption keys | ✔ | ✖ | - | gap |
| White labelling | ✔ | ✖ | - | gap |
| Mobile applications and bundles | ✔ | ✔ | - | part |
| AI (models, chat, solutions, tools) | ✔ | ◐ | - | part |
| Agent (apps, profiles, applications, bulk actions) | ✔ | ✖ | - | gap |
| Scheduler events | ✔ | ✖ | - | gap |
| Solution templates, IoT Hub, export/import | ✔ | ✖ | - | gap |
| Git version control of entities | ✔ | - | - | gap |
| Trendz (external product) | ◐ | ✖ | - | gap |
| Protocol transports: HTTP, MQTT | ✔ | – | smoke | done |
| Protocol transports: CoAP, LwM2M, SNMP | ✔ | – | smoke | part* |

\* the listeners bind and answer, but no message has yet travelled through
CoAP/LwM2M/SNMP into the rule engine; see the transport rows below.

## Authentication, sessions and security

| Capability | API | UI | Verified | Status | Next step |
| --- | --- | --- | --- | --- | --- |
| Username/password login, refresh token, logout | ✔ | ✔ | smoke | done | — |
| Public sign-up / self registration | ✔ | ✔ | - | part | e2e case |
| Two-factor authentication | ✔ | ✔ | - | part | e2e case |
| OAuth2 (clients, domains, templates) | ✔ | ◐ | - | part | login entry removed by product decision; admin pages hidden from the sidebar |
| User token access, API keys | ✔ | ✔ | - | part | e2e case |

## Tenancy

| Capability | API | UI | Verified | Status | Next step |
| --- | --- | --- | --- | --- | --- |
| Tenant CRUD and tenant profile | ✔ | ✔ | - | part | e2e case |
| Usage / subscription limits enforced | ✔ | ✔ | - | part | verify limit rejection path |
| Owners hierarchy (tenant → customer → user) | ✔ | ◐ | - | part | UI tree on customer page |

## Devices and connectivity

| Capability | API | UI | Verified | Status | Next step |
| --- | --- | --- | --- | --- | --- |
| Device CRUD, credentials, server-side attributes | ✔ | ✔ | smoke, manual | done | — |
| Device profile, provisioning strategies, alarms | ✔ | ✔ | - | part | e2e case |
| Device connectivity events / activity state | ✔ | ✔ | - | part | e2e case for connect/disconnect/inactivity |
| RPC to device (v1 REST, MQTT, gateway) | ✔ | ◐ | - | part | e2e case with MQTT client |
| Gateway API (gateway device impersonating children) | ✔ | ✖ | - | gap | protocol test with a gateway payload |

## Assets, entity views, relations

| Capability | API | UI | Verified | Status | Next step |
| --- | --- | --- | --- | --- | --- |
| Asset and asset profile CRUD | ✔ | ✔ | - | part | e2e case |
| Entity view (telemetry/attribute copy) | ✔ | ✔ | - | part | e2e case |
| Relations CRUD and query | ✔ | ✔ | - | part | e2e case |
| Entity group membership and permissions | ✔ | ◐ | - | part | e2e case |

## Telemetry and attributes

| Capability | API | UI | Verified | Status | Next step |
| --- | --- | --- | --- | --- | --- |
| Timeseries write/read (HTTP, MQTT) | ✔ | ✔ | smoke, manual | done | the console device page shows the latest values of a live device |
| Attributes write/read, scopes | ✔ | ◐ | manual | part | e2e case |
| Latest values cache and WebSocket subscription | ✔ | ◐ | - | part | e2e case |
| Calculated fields (simple, script, geofence, alarm) | ✔ | ✔ | - | part | e2e case per type |
| Telemetry deletion and TTL | ✔ | ◐ | - | part | e2e case |

## Alarms

| Capability | API | UI | Verified | Status | Next step |
| --- | --- | --- | --- | --- | --- |
| Alarm create/update from rule engine | ✔ | ✔ | manual | done | alarm rule (calculated field) created on a device; publishing telemetry above the threshold created a MAJOR alarm |
| Alarm rules (create/clear, propagation) | ✔ | ✔ | manual | done | the rule raised `High Temperature` above 30 °C and cleared it automatically when the value went back below |
| Ack / clear / assign, comments | ✔ | ✔ | manual | done | acknowledged and cleared from the dialog (`ackTs`, `clearTs`), assigned to a user and commented; the assignee change is recorded in the activity log |

## Rule engine

| Capability | API | UI | Verified | Status | Next step |
| --- | --- | --- | --- | --- | --- |
| Rule chain CRUD, root chain per tenant/profile | ✔ | ✔ | scenario | done | `scenarios.py rulechain` builds a chain (script + filter + save), assigns it to a profile and asserts the derived key is stored only when the filter passes |
| Component descriptors (filter/enrichment/transform/action/external) | ✔ | ✔ | - | part | count nodes, compare with PE inventory |
| Script nodes (SC_EXPRESSION / JS) | ✔ | ◐ | manual | part | decide where JS runs (in-process vs script runner) |
| Queue selection per node | ✔ | ◐ | - | part | e2e case |
| Debug events and events query | ✔ | ✔ | - | part | e2e case |

## Dashboards

| Capability | API | UI | Verified | Status | Next step |
| --- | --- | --- | --- | --- | --- |
| Dashboard CRUD, assignment to customers | ✔ | ✔ | manual | done | e2e case |
| Dashboard viewer (widgets, aliases, time window) | ✔ | ✔ | `smoke.sh --scenario=dashboard` | done | table and chart update from the WebSocket push; the alarm widget now streams over `ALARM_DATA` (verified by `--scenario=alarm-push`) |
| Widget support matrix (`typeFullFqn` → full / degraded / none) | - | ✔ | `script/check/widgets.sh --check` | done | [`doc/widgets.md`](widgets.md) is generated from `viewer/widget-support.ts`; unknown widget types render the reason instead of an empty box |
| Dashboard designer (add/move/resize widgets, edit data keys, save) | ✔ | ✔ | manual | done | `/dashboards/{id}/designer`: palette (the `full`/`degraded` entries of the matrix only), drag to move, resize handle, per-widget data keys, save through `POST /api/dashboard` (verified: title change persisted, version 1 → 2) |
| Typed API client generated from the OpenAPI document | ✔ | - | `script/check/openapi.sh` | part | [`doc/api-client.md`](api-client.md): declarations regenerate from `/v3/api-docs` (706 paths, 837 operations); 2 of 40 hand-written modules migrated, the rest is the recorded backlog |
| Widget bundles and widget types | ✔ | ✔ | - | part | e2e case |
| Widget editor / aliases / time window | ✔ | ◐ | - | part | UI walk-through |
| SCADA symbols | ✔ | ✔ | - | part | e2e case |
| Report templates and preview render | ✔ | ✔ | `smoke.sh --scenario=report` | done | a template renders to CSV through `POST /api/v2/report/test` (telemetry columns included, after the hybrid TS fix), the console downloads it or stores it with `POST /api/v2/report`, and the list below the toolbar shows the stored documents |
| Scheduled reports | ✔ | ✔ | `smoke.sh --scenario=schedule` | done | a `generateReport` scheduler event fires on its repeat, the report job renders the current template and stores the document, and the console lists the schedule with pause/delete |

## Notifications

| Capability | API | UI | Verified | Status | Next step |
| --- | --- | --- | --- | --- | --- |
| Notification templates/targets/rules | ✔ | ✔ | - | part | e2e case (Mailpit is already in the stack) |
| Notification centre, unread counters | ✔ | ✔ | - | part | e2e case |

## Edge runtime

| Capability | API | UI | Verified | Status | Next step |
| --- | --- | --- | --- | --- | --- |
| Edge CRUD, assignment of entity groups | ✔ | ✔ | manual | part | e2e case for assign/unassign |
| First sync (tenant, groups, profiles, devices, attributes) | ✔ | – | smoke | done | — |
| Downlink: cloud → edge entity updates | ✔ | – | manual | done | e2e case |
| Uplink: edge → cloud telemetry and attributes | ✔ | – | smoke | done | — |
| Edge RPC, alarms, rule engine on the edge | ✔ | ◐ | - | part | verify rule chain on edge |
| Local queue durability while offline | ✔ | – | - | gap | kill the link, then reconnect |
| Edge CoAP/LwM2M listeners | ✔ | – | - | gap | disabled in `edge.env`; decide if supported |

## Transports

| Capability | API | UI | Verified | Status | Next step |
| --- | --- | --- | --- | --- | --- |
| HTTP transport | ✔ | – | smoke | done | — |
| MQTT transport (v3.1.1/5, SSL, Sparkplug) | ✔ | – | smoke | part | Sparkplug B case, SSL case |
| CoAP transport | ✔ | – | smoke | part | publish a real CoAP message and read it back |
| LwM2M transport | ✔ | – | smoke | part | register a device, read an object |
| SNMP transport | ✔ | – | smoke | part | one GET/TRAP exchange |

## Integrations

| Capability | API | UI | Verified | Status | Next step |
| --- | --- | --- | --- | --- | --- |
| Integration host process | – | – | smoke | done | `integration-executor` runs as its own JVM (`script/deploy/run.sh start integration-executor`), binds HTTP 8082 (28091 in the local stack) and RPC 9091, registers in ZooKeeper and reports the plugin set to the core |
| Integration CRUD and uplink/downlink converters | ✔ | ✔ | manual | done | CRUD verified through the API and the console; a JS uplink converter decoded a webhook body with `decodeToString(payload)`, created the device and stored the telemetry; a DOWNLINK encoder answers the next uplink with the queued message (`script/deploy/downlink_check.py`) |
| Integration plugins (HTTP, MQTT, Kafka, OPC-UA, Azure, AWS, GCP, RabbitMQ, Pulsar, Tuya) | ◐ | ✖ | smoke | part | the host registers 26 types (HTTP, MQTT, KAFKA, OPC_UA, RABBITMQ, APACHE_PULSAR, COAP, TUYA, AWS_IOT, AWS_SQS, AWS_KINESIS, AZURE_EVENT_HUB, AZURE_IOT_HUB, AZURE_SERVICE_BUS, PUB_SUB and the LoRaWAN vendor types); only HTTP is exercised end to end |

## Platform services

| Capability | API | UI | Verified | Status | Next step |
| --- | --- | --- | --- | --- | --- |
| Reports and report templates | ✔ | ✔ | manual + `--scenario=report` | done | the console lists, renders, stores, downloads and deletes reports; the separate report service stays unused because the renderer runs in-core |
| Report scheduling | ✔ | ✔ | manual + `--scenario=schedule` | done | "Schedule…" on the report page creates a `generateReport` scheduler event (every N minutes/hours/days until a date); the list below offers pause and delete |
| Secrets / encryption keys | ✔ | ✖ | - | gap | UI, rotation test |
| White labelling | ✔ | ✖ | - | gap | decide: keep, or drop explicitly |
| AI models, chat, solutions, tools | ✔ | ◐ | - | part | decide scope, then UI |
| Agent (applications, profiles, bulk actions) | ✔ | ✖ | - | gap | decide scope; `webconsole/apps/agent` exists but is not wired |
| Scheduler events | ✔ | ✖ | - | gap | UI + e2e |
| Solution templates / IoT Hub / export-import | ✔ | ✖ | - | gap | decide whether the marketplace stays |
| Git version control of entities | ✔ | ✖ | - | gap | UI + repository test |
| Trendz | ◐ | ✖ | - | gap | external product: proxy only, document the boundary |

## Performance

Parity is also a performance claim, so it needs its own measurement file
(`doc/performance.md`, created in P2.1). Until that exists, every performance
statement in this repository is unverified.

Planned targets:

| Workload | Metric | Target |
| --- | --- | --- |
| Telemetry ingest | messages/s sustained, p99 write latency | to be set from the first baseline run |
| REST API | p99 latency at 50 rps for entity CRUD | to be set from the first baseline run |
| WebSocket subscription | push latency after write | to be set from the first baseline run |
| Edge first sync | duration for 1 000 devices | to be set from the first baseline run |

## Explicitly dropped

Nothing is dropped yet. Every entry added here needs a reason and a date, and
must be reflected in `readme.md`.

- 2026-12-09：前端仿真权限查询失败时保留基础账号登录，默认不授予仿真能力。离线登录回归覆盖超时、网络/HTTP 错误、认证失效、普通账号及切换账号；实际浏览器故障注入验证待完成。

- 2026-12-14：仿真页面与授权表单复用全局主题令牌，随平台明暗模式更新，不维护独立主题状态。
