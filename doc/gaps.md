# Closing the four open gaps

The previous phase left four gaps on purpose, because each one is a decision rather than
a chore. This document turns them into work with a root cause, a fix, a verification and
an order. Two of the root causes turned out to be different from what the gap list
assumed; both are corrected below with the evidence that changed the picture.

Status legend: `done` (verified here), `next` (queued, recipe written), `decided`
(a decision is needed before code).

## Progress from the first pass

| Item | Before | After |
| --- | --- | --- |
| Report service starts | context failed on a missing bean | starts, Tomcat on 8092, task consumers attached |
| Console calls described by the document | 255 of 294 | 264 of 295 |
| Calls whose path exists with another method | 3 | 0 |
| Broken list pages (assets, edges, entity views, users) | 4 routes answered 400 | all four call published routes |

Changes made:

- `SconnectReportApplication` scans the real package (`…scexpression`), so
  `DefaultScExpressionInvokeService` is registered and `RemoteScReportCtxProvider` can
  be built.
- `EventController` publishes `GET /events/{entityType}/{entityId}` again (it was hidden
  although it is the only "all event types" listing) with an `@ApiOperation` note.
- `SystemInfoController` is no longer hidden as a class: `/system/params` is published
  because the console calls it at login, while `/system/info` and
  `/noauth/system/development` stay `@Hidden`.
- `relation.ts` uses the published `/relations/info/from|to/{type}/{id}` and
  `/v2/relation` routes, as two literal paths so the drift check can match them.
- `asset.ts`, `edge.ts`, `entity-view.ts` and `user.ts` call the routes the controllers
  actually publish (`/assetInfos/all`, `/edgeInfos/all`, `/entityViewInfos/all`,
  `/userInfos/all`) instead of `/tenant/assetInfos`, `/tenant/edgeInfos`,
  `/tenant/entityViewInfos` and paged `/users`.
- `paths.ts`/`schema.d.ts` and `doc/api-client.md` regenerated from the restarted core
  (707 paths, 1027 schemas).


## Summary

| Gap | Real root cause | Status | Effort left |
| --- | --- | --- | --- |
| 40 hand-written API modules | the client predates the generator; transport and models are mixed per module | `next` | 4 batches, ~1–2 days |
| Documentation incomplete | three different causes: deliberately `@Hidden` deprecated routes, a whole hidden controller, and four routes the trim renamed or dropped | `done` | — |
| Alarm widget polls | the console only ever subscribed `TIMESERIES`; the server already implements `ALARM_DATA` — and an alarm query needs a non-zero `timeWindow`, otherwise the server skips the refresh that carries a new alarm | `done` | — |
| Reports blocked | the report application scanned a misspelled package, so its context failed to start; the renderer itself is present | `part` (service boots, `/report/test` renders a CSV, stored templates still fail) | ~1 day |

## Gap 4 — report generation (`part`)

**Progress in the second pass.** The renderer runs: `POST /api/v2/report/test` with an
inline `reportTemplateConfig` answers `200` with a rendered CSV document. The fixture
shape that finally deserialises is:

```json
{
  "name": "Tenant devices (CSV)",
  "format": "CSV",
  "type": "REPORT",
  "configuration": {
    "format": "CSV",
    "namePattern": "devices",
    "timeDataPattern": "yyyy-MM-dd",
    "entityAliases": [
      {"id": "alias-devices", "alias": "Devices",
       "filter": {"type": "entityType", "entityType": "DEVICE"}}
    ],
    "components": [
      {"type": "ENTITY_TABLE", "subType": "default", "showTableHeading": true,
       "dataSources": [{"type": "entity", "entityAliasId": "alias-devices",
                        "dataKeys": [{"name": "temperature", "type": "timeseries"}]}]}
    ]
  }
}
```

Three facts cost a round each and are now recorded instead of rediscovered:

1. `format` is needed twice — at template level and inside `configuration` (the config is
   a polymorphic interface discriminated by `format`), and `type` (`REPORT` /
   `SUB_REPORT`) is mandatory as well;
2. `DataKey.type` is an `EntityKeyType` name (`attribute`, `timeseries`,
   `entityField`, …), **not** `TS_LATEST`; the renderer reports
   `Unsupported entity key type : TS_LATEST` inside the CSV instead of failing the call;
3. **correction**: rendering from a stored template does work — the earlier
   `TextNode cannot be cast to ObjectNode` came from sending `reportTemplateId` as a bare
   string; the endpoint expects the entity id object
   (`{"entityType": "REPORT_TEMPLATE", "id": "..."}`). The JSONB round trip is lossless.

**Done since:** a template renders to a CSV with the columns the template asks for
(`Name`, `Active`), one row per device, `--scenario=report` asserts it, and the console's
"Generate report" button is wired: it lists templates from
`/api/reportTemplateInfos/all`, renders through `POST /api/v2/report/test` and downloads
the document (verified in the browser: `200`, `text/csv`, 638 bytes).

**Telemetry columns — fixed.** The report showed empty telemetry columns because
`POST /api/entitiesQuery/find` answered `{"ts": 0, "value": ""}` for latest
`TIME_SERIES` keys. The cause was configuration, not code: core ran with
`DATABASE_TS_TYPE=cassandra` **and** `DATABASE_TS_LATEST_TYPE=cassandra`, so latest values
were written to Cassandra's `ts_kv_latest_cf` (234 rows) while the SQL entity query joins
the PostgreSQL `ts_kv_latest` (0 rows). Switching core to the documented hybrid mode —
Cassandra for raw time series, SQL for latest — makes the query return the value, and
`--scenario=report` now asserts it: `Scenario Push Device,true,42.5`.

**Stored reports — closed, and the earlier diagnosis was wrong.** The 403 was not a
missing `REPORT` permission: `Resource.REPORT` is in `operationsByResource`, in the
tenant-admin authority set, and in the `ALL` role the tenant administrator holds.
`POST /api/v2/report` answered 403 because `ReportController.createReport` ran
`checkPermission(..., Resource.REPORT, CREATE, null, report)` **before** filling the
server-owned fields, and `tenantStandaloneEntityPermissionChecker` starts with
`user.getTenantId().equals(entity.getTenantId())` — with `tenantId` null in the `info`
part that comparison is always false. The controller now sets `tenantId`, `userId` and
(test) `customerId` from the session before the check, so a caller sends only `name`,
`format` and `templateId`.

Verified end to end: a template created over `POST /api/reportTemplate`, then
`POST /api/v2/report` with `info` + `file` answers `200` and `GET /api/v2/reports`
lists the document. The console's report page has a "Store in list" button that renders
the template and uploads the result, and the table below it lists stored documents.

**Scheduling — closed.** A scheduled report is a scheduler event of type
`generateReport` whose `configuration` carries a `ReportConfig` (template, user,
timezone) and whose `schedule` carries a start, a timezone and a repeat rule. The core
already had every piece: the event CRUD (`/api/schedulerEvent`), the scheduler that fires
it (`DefaultSchedulerService`), the report job processor and the renderer. What was
missing was a caller: no console module mentioned a scheduler event, so nothing ever
created one.

The console now has `api/console/scheduler-event.ts` and the report page offers
"Schedule…" (every N minutes/hours/days until a date), a list of scheduled reports with a
pause switch and delete. `--scenario=schedule` proves the loop end to end: event created,
scheduler fired it, the document appeared in `/api/v2/reports`, the event appeared in
`/api/scheduledReports`.

## Gap 4 (background) — why it was listed as blocked

**Root cause.** `SconnectReportApplication` scanned `com.sconnect.script.api.scExpression`
(capital `E`) while the bean lives in `com.sconnect.script.api.scexpression`. Nothing
registered `ScExpressionInvokeService`, so `RemoteScReportCtxProvider` failed at
construction and the process exited:

```
Parameter 0 of constructor in ...RemoteScReportCtxProvider required a bean of type
'com.sconnect.script.api.scexpression.ScExpressionInvokeService' that could not be found.
```

The renderer was never missing: `common/report` carries `ScReportService`,
`PdfReportService`, `CsvReportService`, `ReportTaskProcessor` and the component
renderers, plus iText helpers.

**Fix applied.** The scan string is corrected to `com.sconnect.script.api.scexpression`.
Verified: the process starts, Tomcat listens on 8092, and the task consumers attach to
`tasks.report.{1,3,5,7,9,11}` and `sc_report.notifications.sc-report-1`.

**Remaining work.** The console button is still disabled behind an amber banner, and no
report has been rendered yet, so the row stays `part` until:

1. create one report template fixture (CSV, a single `entityTable` component) through
   `POST /api/reportTemplate` — the JSON shape is
   `configuration: { format: "CSV", components: [...], entityAliases: {...} }` under
   `common/data/.../report/configuration`;
2. prove the renderer: `POST /api/v2/report/test` with `{reportTemplateId, userId}`
   returns bytes; then `POST /api/v2/report` (multipart) stores one and
   `GET /api/v2/report/{id}/download` returns it;
3. enable the console flow — template picker, request, poll `reportInfos` for the status,
   download — and drop the amber banner;
4. add `scenario_report` to `script/deploy/scenarios.py` (rule #3: a rewrite ships a
   scenario);
5. split PDF into its own parity row: it goes through iText and font resolution, so it
   deserves separate evidence rather than riding on the CSV success.

## Gap 2 — the documentation cannot prove method-level zero drift (`done`)

**Result.** `script/check/endpoints.py` now compares the HTTP method as well as the path
and segments. Run against the console it immediately found four calls whose route exists
with another verb (`DELETE /customer/{asset,device,entityView}/{}`, `POST
/dashboard/{}/customers`), which the path-only check had accepted. `script/check/openapi.sh
--check` now also fails when a console call is neither described by the document nor
listed in `script/check/endpoints-allowlist.txt`, and the report shows that allowlisted
set as "calls to recorded feature gaps" instead of hiding it.

Eleven calls remain on the allowlist: the customer-assignment, make-public and
dashboard-to-customer flows. They are real feature gaps, not drift, and the reasons live
next to them. Implementing them needs a service-level `save(entity, user)` path that this
trimmed build does not have (the device/asset/entity-view services only expose
`save(entity, accessToken, entityGroups, user)`), so it is its own piece of work — the
allowlist is what keeps the check honest until then.

## Gap 2 (background) — the original analysis

**Root cause, three distinct cases** (the earlier list treated them as one):

1. **Deliberately hidden deprecated routes.** `EntityRelationController` marks the
   parameter-discriminated v1 handlers `@Hidden` and publishes v2 equivalents
   (`/v2/relation`, `/relations/info/from|to/{type}/{id}`). The console was calling the
   v1 routes. *Fixed*: `api/console/relation.ts` now uses the published variants, which
   take the same arguments. `EventController.getEventsDeprecated` was `@Hidden` as well;
   it is the only way to list events of **all** types, so it is published again with an
   `@ApiOperation` note and the console keeps calling it.
2. **A whole hidden controller.** `SystemInfoController` is `@Hidden` at class level
   (line 55), so `/system/info` and `/system/params` never reach the document. The
   console uses `/system/params` for the setup banner.
3. **Routes the trim renamed or dropped**, which the endpoint check did not catch
   because it compared paths loosely (it accepted `/api/tenant/{tenantId}` as a match for
   `/api/tenant/assetInfos`):
   - `GET /tenant/assetInfos` — the controller publishes `/tenant/assets`;
   - `GET /tenant/edgeInfos` — publishes `/edgeInfos/all`;
   - `GET /tenant/entityViewInfos` — publishes `/entityViewInfos/all`;
   - `GET /users` with paging — only `?userIds=` exists. This is the same defect class as
     `/tenant/deviceInfos`, which was restored earlier.

   These four calls fail at runtime (400 from the swallowing `/tenant/{tenantId}` route or
   a missing required parameter), so the asset, edge, entity-view and user list pages are
   broken today.

**Fix plan.**

1. ~~Restore the four paged handlers the console needs~~ — *done differently*: the
   controllers already publish paged equivalents, so the console now calls
   `/assetInfos/all`, `/edgeInfos/all`, `/entityViewInfos/all` and `/userInfos/all`;
   the user picker only needs `id`/`email`/name, which `UserInfo` carries.
2. ~~Decide `system/params`~~ — *done*: class-level `@Hidden` moved to the two routes that
   expose build internals; `/system/params` is published with an `@ApiOperation`.
3. **Next**: upgrade `script/check/endpoints.py` to compare **method as well as path**
   with path segments matched one-for-one. It currently accepts `/api/tenant/{tenantId}`
   as the handler for `/api/tenant/assetInfos`, which is why it reported "every console
   call is served" while four pages were failing.
4. **Next**: make `doc/api-client.md` a gate — `script/check/openapi.sh --check` should
   fail when the *not described* bucket is non-empty unless the route is listed in an
   allowlist with a reason. The 14 remaining entries are all the customer-assignment and
   make-public routes that `doc/parity.md` already records as missing features, so the
   allowlist can reference those rows instead of hiding them.
5. **Decided**: the 14 calls either get their endpoints implemented
   (`POST /customer/{customerId}/{entity}/{id}`, `POST /customer/public/{entity}/{id}`,
   `POST /dashboard/{id}/customers/add|remove`) or the actions are removed from the
   console. Today they are visible buttons that fail — the worst of the three options.

**Verification so far.** `doc/api-client.md`: 264 of 295 calls described, and the
"another method" bucket is empty (it had three entries). `doc/gaps.md` keeps the two open
items above.

## Gap 3 — the alarm widget polls (`done`)

**Result.** `alarms-table.vue` subscribes to `ALARM_DATA` scoped to the entities the
dashboard alias resolved to, and `--scenario=alarm-push` proves a raised alarm arrives
over the socket (snapshot, then the pushed row with severity and id).

Two findings came out of it and both are fixed:

- an alarm query with `timeWindow: 0` makes the server skip the refresh that carries a
  newly raised alarm, so the widget asks for the dashboard window (24 h fallback);
- a query without `latestValues` crashed the subscription with
  `Cannot invoke "java.util.List.forEach(...)" because "keys" is null`; `ScAbstractDataSubCtx`
  now treats a missing list as empty, and the client sends `[]`.

The raw WebSocket client in `scenarios.py` also had to answer ping frames, which the
previous one-subscription scenarios never lived long enough to see.

## Gap 3 (background) — why it was listed as polling

**Root cause.** The console's WebSocket client subscribes to `TIMESERIES` only. The
server side already exists: `WsCmdType.ALARM_DATA` / `ALARM_COUNT`,
`WsCommandsWrapper` registrations, `DefaultWebSocketService` handler wiring
(`cmdsHandlers.put(WsCmdType.ALARM_DATA, …)`), and the update payloads `AlarmDataUpdate` /
`AlarmCountUpdate`.

**Fix plan.**

1. Add `subscribeAlarms(query)` / `unsubscribeAlarms()` to the console WS client and an
   `ALARM_DATA` branch in the update handler (`AlarmDataUpdate.data` carries the changed
   alarms; merge by id, delete on `deleted`).
2. Wire `alarms-table` and the dashboard alarm widget to it; keep the 30 s reload as a
   safety net but stop describing it as "the" mechanism.
3. Add `scenario_alarm_push`: raise an alarm through the rule chain, then assert that a
   `ALARM_DATA` update arrives on the raw WebSocket within N seconds — the raw client
   already exists in `scenarios.py` for `dashboard`.
4. Flip the parity note from "refreshes on an interval" to "pushes", and regenerate
   `doc/widgets.md` (the alarms-table note changes level).

**Verification.** Scenario green, and a new alarm appears in the widget without waiting
for the interval.

## Gap 1 — 40 hand-written API modules (`next`, mechanical)

**Root cause.** `api/console/*.ts` mixes three jobs: the transport call, the response
model and per-call shaping. The generated client removes the first two, but the third has
to be migrated by hand, which is why this is a batch job and not a flag day.

**Target state.** `api/console/*.ts` imports only `apiCall`/`apiDownload` and re-exports
generated types; `runtime` shaping (ids that arrive as `{id, entityType}`) lives in one
helper. When the last module is migrated, `script/check/openapi.sh --strict` fails on any
`requestClient` import under `api/console`.

**Batches** (ascending call count, from `doc/api-client.md`):

| Batch | Modules | Notes |
| --- | --- | --- |
| 1 | `system-info`, `usage`, `relation`, `oauth2`, `queue`, `event`, `notification-rule`, `notification-template`, `ota-package`, `widget-type` | 1–4 calls each; proves the pattern on ten modules |
| 2 | `alarm`, `device`, `entity-view`, `dashboard`, `rule-chain`, `user`, `tenant`, `asset` | 10–14 calls; the pages are exercised by existing scenarios |
| 3 | `telemetry` | the helper-built URLs become literal documented paths, which also removes the "cannot be checked statically" bucket |
| 4 | the rest (`admin`, `mobile-app`, `notification`, `edge`, `device-profile`, …) | long tail |

**Per module.** Replace the call, delete the local model, re-export the generated type,
let `vue-tsc` list the assumptions, fix them in the page. One commit per batch; the
progress is visible as the backlog table shrinking.

**Drift found during the migration has been fixed.** `QueueController` now spells the
service types with the underscores the enum uses (`SC_RULE_ENGINE`, `SC_CORE`,
`SC_TRANSPORT`, `JS_EXECUTOR`), and `WidgetTypeController` declares `sortOrder` as the
union `"ASC" | "DESC"` instead of the single literal `"ASC, DESC"`. The generated
client is regenerated from the corrected annotations, so neither parameter needs a cast.

**Non-mechanical cases to expect.**

- ids arrive as `{id, entityType}` in the document while pages hold strings — the helper
  keeps the conversion in one place;
- `page/pageSize` are typed `String` by some controllers (`/api/integrations`), so the
  module converts and a comment records why;
- endpoints whose response the spec can only describe as `JsonNode`
  (`/device-connectivity/{id}`) keep a narrow local interface with a single cast at the
  boundary, as that module already does.

**Definition of done.** Backlog table empty, strict check green, `vue-tsc` clean, and the
scenarios still pass (they cover the paths the migrated modules call).

## Order

1. **Gap 2** — it fixes four broken pages now and it is the precondition for gap 1
   (migrating calls to routes that do not exist would bake the bug into the generated
   types).
2. **Gap 4** — the startup fix is in; the remaining work is a fixture, a UI flow and a
   scenario.
3. **Gap 3** — self-contained client work plus one scenario.
4. **Gap 1** — four batches, each its own commit, guarded by the strict check.

## What "zero drift" means after this

- `script/check/endpoints.sh` — every console call resolves to a handler with that exact
  method.
- `script/check/openapi.sh` — the generated declarations match the running document, and
  the drift report has no unexplained entry.
- `pnpm exec vue-tsc --noEmit` — the pages agree with the generated types.
- `script/deploy/smoke.sh --scenario=…` — the behaviour behind the calls still works.

A rename, a trim or a rewrite that forgets a call site now fails one of the four.
