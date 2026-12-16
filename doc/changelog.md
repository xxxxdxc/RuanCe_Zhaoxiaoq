# Changelog

## 2026-12-16

- Added the nine-node voltage result table to the simulation page: Bus 1-9 with the
  actual voltage in kV (two decimals, with a separate kV unit column) and the
  per-unit value `vm_pu` (six decimals). Rows default to bus-number ascending order,
  including when the backend returns the buses out of order.
- Added sorting by bus number or voltage, ascending and descending. Sorting compares
  the raw numeric voltages, breaks ties by bus number ascending, never triggers a
  new calculation, and a new run resets the order to bus number ascending.
- Added the frontend total elapsed time (two-decimal seconds, frozen at the terminal
  state and still recorded for failed runs).
- Kept the existing Bus 5 result block and still show its raw voltage precision
  (`336.5379`) for verification.
- The server now validates the kernel output against the result contract: malformed
  or inconsistent output fails explicitly instead of returning a bad result marked
  `converged=true`.
- Updated the grid simulation parity description (nine-node results, sorting,
  elapsed time, result contract validation and current verification evidence).

## 2026-12-08

- Added a simulation workspace parent menu with grid simulation and tenant-admin-only permission management pages, using existing backend APIs.
- Display the simulation engineer identity from effective generic permissions. Guard both formal and legacy dev URLs, and register routes in production builds.
- Added scoped-grant, retry, role/menu and route-guard tests. Real-account browser integration remains to be verified.

## 2026-12-07

- Replaced simulation preview values with authenticated `POST /api/simulation/run`
  calls using the shared client. Added loading, HTTP/calculation error handling,
  result validation, raw voltage precision and cancellation on session changes.
- Added offline simulation UI tests. Real backend, permission and menu integration
  remain pending; the development routes are still separate from the real menu.

## 2026-12-06

- Added development-only entrance and simulation previews at `/dev/entrance` and `/dev/simulation`, with a labeled preview identity, sidebar navigation, a fixed IEEE 9-node case, sample Bus 5 voltage (336.54 kV), and an error-message placeholder. No authentication or computation is performed; real permissions and API integration remain pending.
- Documented backend-free preview startup and the distinction between preview routes and the real platform initialization flow in the console README.

## 2026-11-26 (source release archive and clean-build entry point)

- Added `script/release-package.sh` (and the PowerShell counterpart) with
  `script/release_zip.py`. It writes `release/sconnect-<version>.zip` from the
  working tree under a top-level `sconnect-<version>/` folder, leaving out
  `.git`, `.tmp`, `target`, `node_modules`, `dist`, `.vscode`, `.env`, the local
  `script/xaccount`, and the local stack state.
- Added `script/build-source.sh` (and the PowerShell counterpart) for a clean
  source tree: `pnpm install` when needed, then core `clean install` (parent POM
  and artifacts), connectivity and edgeruntime `clean package`, and the console
  build. The order matters because connectivity and edgeruntime resolve the core
  artifacts from the local Maven repository. It skips the upstream Gradle OS
  packaging (`-Dpkg.package.phase=none`, enable with `SC_BUILD_OS_PACKAGES=1`),
  so it only needs the boot jars and no Gradle distribution. When the tree has no
  `.git` (source archive), it passes `-Dmaven.gitcommitid.skip=true`; the console
  install runs with `CI=true` so the `prepare` hook does not need Git either.
- Verified the whole path from the archive: extract the zip, run
  `script/build-source.sh`, and it produces `sconnect-4.4.1-SNAPSHOT-boot.jar`,
  the gateway, executor and report jars, `sc-edge-4.4.1-SNAPSHOT-boot.jar`, and
  `apps/console/dist`.
- Added `doc/build-from-source.md` with the prerequisites, the one-command build,
  the artifact paths, the archive exclusions and the verification commands.
- The core POM now declares `gradle-releases` as a plugin repository: the
  packaging plugin depends on `org.gradle:gradle-tooling-api`, which Maven
  Central does not publish. A wildcard mirror must therefore exclude
  `sconnect-public-repo`, `sconnect-repo`, `sconnect-repo-deploy` and
  `gradle-releases`.
- `release/` is ignored by Git so the archive is never committed.
- Audited the documentation after the rename and corrected the stale parts:
  module ownership (the integration executor and its plugins belong to `core`),
  the core/connectivity module trees in `doc/modules.md` and the module
  overviews, the package/module mapping in `doc/naming.md`, the two
  API-annotation drifts in `doc/gaps.md` (both are fixed in the code), the
  normalisation mapping in `doc/upstream-diff.md`, the integration-executor
  ports in `doc/parity.md`, the worker wording in `doc/infrastructure.md`, and
  the build commands in `readme.md`, `doc/modules.md` and `doc/operations.md`.
  `doc/assistant/licensenotes.md` is marked as a historical log.

## 2026-11-26 (brand rename to sconnect, archive removal, new docs)

- Deleted `.old/` (349 MB: the seven archived upstream trees `tbmq`,
  `thingsboard`, `thingsboard-edge`, `thingsboard-pe-docker-compose`,
  `thingsboard-pe-k8s`, `thingsboard-pe-ui-help`, `thingsboard-ui-vue3`). Nothing
  referenced them; the parity baseline is committed under `script/test/`.
- Removed the last dead upstream copies: `thingsboard.yml` and
  `thingsboard-openapi.properties` in `core/src/application/src/main/resources`.
  Both had been superseded by `sconnect.yml` / `sconnect-openapi.properties` and
  were referenced by nothing.
- Renamed the five AI classes that still carried the upstream prefix:
  `ChannelTbAiOperations` → `ChannelScAiOperations`, `ChannelTbAiTransport` →
  `ChannelScAiTransport`, `DefaultTbAiService` → `DefaultScAiService`,
  `LocalTbAiTokenProvider` → `LocalScAiTokenProvider`,
  `OnPremiseTbAiTokenProvider` → `OnPremiseScAiTokenProvider`. Third-party AI
  client types (`TbAiClient`, `TbAiResponse`, `TbHttpRequest`, …) keep their
  names; they are the library API.
- Replaced the previous brand with SConnect: package root `com.sconnect` (99 package
  directories), class prefix `Sc` (903 identifiers), environment prefix `SC_`,
  CSS/component prefix `sc-`, SQL/CQL schema and queue names `sc_*`, image and
  Compose project names, and the `build:sconnect` / `dev:sconnect` console
  scripts. 6,703 files and 992 paths were rewritten; the Vue console type check
  and the `common/data` plus `application` Maven modules compile afterwards.
- Tightened `script/check/naming.sh`: `sconnect.yml`, `sconnect.conf` and
  `local_opcua_server.py` are back in scope, and only the third-party `TbAi*`
  types plus the historical upgrade assets under `application/src/main/data`
  remain excluded.
- Added `doc/requirements.md` (complete requirement specification) and
  `doc/deployment-distributed.md` (multi-node cluster plan that matches the
  current images, ports, service types and configuration keys).
- The Maven repository declared in the POMs is now `sconnect-public-repo`.
  `~/.m2/settings.xml` must exclude it from the mirror, and local caches that
  still track the previous repository id must be relabelled or the offline build
  reports `present, but unavailable` (the command is in `doc/operations.md`).
  Install the core reactor once (`mvn -DskipTests -Dpkg.skip=true install`)
  before `script/test/run.sh java`, because the suite resolves sibling artifacts
  from the local repository.

## 2026-11-15 (three run scripts: infrastructure, containers, development)

- Deployment is split into three layers with one entry point each:
  `script/xinfra.sh` (postgres, redis, zookeeper, cassandra, kafka ×3, mailpit),
  `script/xcontainers.sh` (12 application containers) and `script/xdev.sh` (the
  same JVMs as host processes plus a Vite console). PowerShell counterparts carry
  the same commands.
- `script/deploy/compose.yml` is now an aggregator over `infra.yml` + `app.yml`.
  The new compose project is `sconnect` (was `sconnect-stack`) and joins the
  fixed network `sconnect_net`; `xinfra.sh up --adopt-legacy` removes the
  pre-rename stack, whose containers own the same host ports.
- Transport modules now produce a boot jar (`<finalName>-boot.jar`) like the core
  modules did, which is what makes an image startable with `java -jar`. Without
  it they could only run through `mvn spring-boot:run`.
- Front door moved to 28080 (was 8080) so the sibling `sconnect_xlink` stack can run
  on 18080 at the same time. Ports live in `script/deploy/deploy.env`; the env
  files under `script/deploy/env/` expand `${…:-default}` so the same file serves
  host mode (localhost) and container mode (postgres, cassandra, kafka-1:29092).
- Two real defects were found while wiring this up and are fixed:
  `install.sh` bound the shared HTTP port (now `--server.port=0`), so seeding
  failed whenever core was running; and `down --remove-orphans` deleted the other
  layer's containers, because both layers share one compose project.
- The installer is *not* re-runnable: the schema SQL is idempotent, but
  `SconnectInstallService` aborts on a second run (`Admin settings with such name
  already exists`). `xinfra.sh seed` therefore refuses to run on a database that
  already holds an installation; `reset --up --seed` is the rebuild path. Demo
  content is created by `POST /api/noauth/setup/complete` (`loadDemo=true`), not
  by the installer, and core needs `INSTALL_DATA_DIR` in a container to find the
  demo rule chains.

## 2026-11-14 (project renamed to sconnect)

- The project is named **`sconnect`** in the directory, image and Compose
  project names, and **SConnect** in display text — the same split the
  `sconnect_xlink` sibling uses. Only the project identifier changed: package roots
  stay `com.sconnect`, the Compose project stays `sconnect-stack`, and no source, build
  or runtime identifier was touched, so this cannot change behaviour.

## 2026-11-10 (telemetry columns in reports: the storage mode was wrong)

- Report telemetry columns render now. `POST /api/entitiesQuery/find` answered
  `{"ts": 0, "value": ""}` for latest `TIME_SERIES` keys because core ran with
  `DATABASE_TS_TYPE=cassandra` *and* `DATABASE_TS_LATEST_TYPE=cassandra`: latest values
  went to Cassandra's `ts_kv_latest_cf` (234 rows) while the SQL entity query joins
  PostgreSQL's `ts_kv_latest` (0 rows). Core now runs the documented hybrid mode
  (Cassandra for raw series, SQL for latest), and `--scenario=report` asserts a real
  value: `Scenario Push Device,true,42.5`.
- The decision and its symptom are recorded in `doc/operations.md`, so the next person
  changing `DATABASE_TS_LATEST_TYPE` knows what breaks.
- Stored reports are still blocked, now with a precise reason: `POST /api/v2/report`
  answers 403 because the default roles in this build carry no `REPORT` permissions at
  all. Adding them to the role templates plus a tenant migration is the next step.

## 2026-11-10 (report templates render, and the console can download them)

- A report template renders: `POST /api/v2/report/test` turns a template into a CSV with
  the columns the template declares and one row per device, and the console's "Generate
  report" button now lists templates (`/api/reportTemplateInfos/all`) and downloads the
  rendered document (verified in the browser: 200, `text/csv`, 638 bytes).
  `smoke.sh --scenario=report` asserts the render end to end and cleans its template up.
- The template shape is documented in `doc/gaps.md` because it is not guessable:
  `format` appears at template level *and* inside `configuration`, `type` is mandatory,
  `DataKey.type` takes an `EntityKeyType` name (`timeseries`, not `TS_LATEST`), and
  `reportTemplateId` must be an entity id object — a bare string fails deserialisation
  with a misleading `TextNode cannot be cast to ObjectNode`. The earlier note that the
  stored configuration was lossy was wrong and is corrected.
- Still open: telemetry columns render empty because `POST /api/entitiesQuery/find`
  returns `{"ts": 0, "value": ""}` for latest `TIME_SERIES` values while attributes come
  back correctly (the same values are present through
  `/api/plugins/telemetry/.../values/timeseries`); and stored/scheduled reports are not
  wired, so the document list stays empty.

## 2026-11-10 (customer assignment endpoints, report renderer proven)

- Nine customer-assignment routes now exist, so the console buttons for
  "assign / unassign / make public" work instead of failing: devices, assets and
  entity views each get `POST /api/customer/{customerId}/{entity}/{id}`,
  `DELETE /api/customer/{entity}/{id}` and `POST /api/customer/public/{entity}/{id}`
  (upstream paths). Verified by API for all three entities, make-public is idempotent
  and a bogus id returns 404. The console allowlist dropped from 11 entries to 5; only
  the dashboard-to-customer routes are still missing.
- Two findings: the DAO keys the tenant public customer by `owner == tenant`, so passing
  the user id makes the second call collide on the unique title; and unassigning stores
  `CustomerId.NULL_UUID`, which is what every device in this database already carries.
- The report renderer is proven: `POST /api/v2/report/test` returns a rendered CSV for an
  inline template config. The template shape (with `format` both at template level and
  inside `configuration`, plus `type`) and the `DataKey.type` values (`timeseries`, not
  `TS_LATEST`) are recorded in `doc/gaps.md`. Rendering from a **stored** template still
  fails with `TextNode cannot be cast to ObjectNode`, and the content is still empty
  cells, so the console button stays disabled and the gap is `part`.

## 2026-11-10 (alarm push, and two checks that can now prove themselves)

- The dashboard alarm widget streams instead of polling: it subscribes to
  `ALARM_DATA` scoped to the dashboard alias and merges the pushed rows, keeping a
  60 s REST reload only as a safety net. `smoke.sh --scenario=alarm-push` proves it
  (snapshot on subscribe, then the pushed alarm with severity and id).
- Two defects surfaced on the way and are fixed: an alarm query with
  `timeWindow: 0` makes the server skip the refresh that carries a new alarm, and a
  query without `latestValues` crashed the subscription
  (`Cannot invoke "java.util.List.forEach(...)" because "keys" is null`).
  `ScAbstractDataSubCtx` now treats a missing list as empty.
- `script/check/endpoints.py` compares the HTTP method as well as the path. It
  immediately found four calls whose route only exists with another verb
  (`DELETE /customer/{asset,device,entityView}/{}`, `POST /dashboard/{}/customers`),
  which the path-only version had accepted.
- `script/check/openapi.sh --check` now fails when a console call is neither
  described by the OpenAPI document nor recorded in
  `script/check/endpoints-allowlist.txt`, and `doc/api-client.md` shows that set as
  "calls to recorded feature gaps" with their reasons instead of hiding them.
- `doc/gaps.md` records the two gaps as done and names what the other two still
  need: the report generation flow (service boots, no template fixture yet) and the
  40-module migration, plus the eleven assignment/make-public calls that need a
  service-level `save(entity, user)` this build does not have.

## 2026-11-09 (first pass on the four open gaps)

- The report service starts again: `SconnectReportApplication` scanned
  `com.sconnect.script.api.scExpression` while the bean lives in `...scexpression`, so
  `ScExpressionInvokeService` was never registered and `RemoteScReportCtxProvider`
  aborted the context. The process now boots on 8092 and attaches to `tasks.report.*`.
  Report *generation* still needs a template fixture and the console flow; the plan is
  in `doc/gaps.md`.
- Four list pages were calling routes the controllers do not publish: assets, edges,
  entity views and the user picker used `/tenant/assetInfos`, `/tenant/edgeInfos`,
  `/tenant/entityViewInfos` and paged `/users`. The first three landed on
  `/tenant/{tenantId}` and failed with `Invalid UUID string`, the fourth was missing a
  required parameter. They now call `/assetInfos/all`, `/edgeInfos/all`,
  `/entityViewInfos/all` and `/userInfos/all`.
- Method-level API drift is now zero: `relation.ts` uses the published
  `/relations/info/from|to/{type}/{id}` and `/v2/relation` instead of the hidden v1
  routes, `EventController` publishes its all-event-types listing again, and
  `SystemInfoController` publishes `/system/params` (the build info stays hidden). The
  drift report went from 255/294 described with 3 method mismatches to 264/295 with none.
- `doc/gaps.md` turns the four remaining gaps into work with root causes, verification
  and an order; the 14 calls that still point at unpublished routes are the
  customer-assignment and make-public features `doc/parity.md` already records as missing.

## 2026-11-09 (widget matrix, generated API client, contribution rules)

- Widget support is now a single list: `viewer/widget-support.ts` maps every
  `typeFullFqn` to `full`, `degraded` or `none` with a note. The viewer, the
  designer palette and the placeholder all read it, so a widget can only be added
  once it can be rendered, and an unknown type shows *why* instead of an empty box.
  `script/check/widgets.sh --write` generates `doc/widgets.md` (1 full, 3 degraded,
  3 not rendered) and `--check` fails when the document or the registry drifts.
- The console now has a typed API client generated from the server: `schema.d.ts`
  (1025 schemas) and `paths.ts` (706 paths, 837 operations) come from
  `/v3/api-docs`, with a hand-written `client.ts` that reuses `requestClient`.
  `api/console/report.ts` and `api/console/device-connectivity.ts` are migrated;
  `script/gen/openapi-client.sh --report` writes `doc/api-client.md`, which compares
  all 40 remaining hand-written modules against the document (294 calls, 255
  described) and records the three ways a call can differ.
- The comparison found real drift, which the endpoint check had missed because it
  only matched paths: the document lists `POST /api/relations/info` while the
  console calls `GET`, `DELETE /api/relation` is documented as `GET` only, and
  `GET /events/{type}/{id}` is missing. The causes are on the server side
  (`@Hidden` handlers and springdoc collapsing `params`-discriminated handlers), so
  they are recorded in `doc/api-client.md` rather than papered over in the console.
- The map widget now reads `latitude`/`longitude` as shared attributes first and
  latest telemetry second, using the keys configured on the widget instead of a
  hard-coded pair. Before, a dashboard that publishes coordinates as telemetry (the
  Thermostats one does) rendered "no coordinates to show".
- `CONTRIBUTING.md` and `.github/pull_request_template.md` make the refactor
  provable: a rename-only commit may not change behaviour (semantic renames plus
  constant consolidation), a trim must delete the configuration and build
  references in the same change, and a rewrite must ship a scenario. The pull
  request template asks for the class, the three rules and the checks that ran.

## 2026-11-09 (capability scenarios)

- `script/deploy/scenarios.py` turns the one-off downlink check into five repeatable
  scenarios: `dashboard` (aliases, time window, and a raw WebSocket client that
  waits for a pushed value), `alarm` (raise, acknowledge, assign, comment, clear on
  condition), `rulechain` (script node + script filter), `integrations` (uplink,
  downlink, disable, re-enable) and `edge` (health, MQTT listener, core API).
  `smoke.sh --scenario=<name>` runs them; `--downlink` is an alias for
  `integrations`. Every scenario is idempotent and was run twice in a row.
- Finding while writing them: a rule node with `scriptLang=JS` drops every message
  in this build, while the same node with TBEL works. The engine now serialises
  object results to JSON (one cause), but the JS path still fails, so the scenario
  pins TBEL and the defect is recorded in doc/parity.md.

## 2026-11-09 (dashboard designer and the reports page)

- New designer at `/dashboards/{id}/designer`, linked from the dashboard list and
  from the viewer ("Edit layout"): a widget palette, drag to move, a resize
  handle, per-widget title, entity alias and data keys, delete, and save through
  `POST /api/dashboard`. It edits the stored configuration in place, so keys it
  does not know survive a save. Verified by renaming a widget and checking the
  stored configuration (version 1 → 2).
- New page at `/reports` that lists, downloads and deletes reports. Generation is
  disabled: the report service module did build only after the upstream packaging
  plugin was dropped, but the process fails to start because
  `RemoteScReportCtxProvider` needs the TBEL bean and no wiring provides it, so
  the gap is documented instead of faked.
- The console's API layer now reaches 283 calls, all served by a controller; the
  endpoint check learned to read nested generics (`get<PageData<X>>`).

## 2026-11-09 (contract checks and the upstream baseline)

- `ScServiceTypes` is now the only place that spells the `service.type` values.
  The 91 literals in the gating annotations were rewritten to reference it, code
  comparisons use the constants, and `ServiceType.of()` maps `monolith`,
  `sc-integration` and `sc-versioncontrol-executor` instead of throwing a raw
  `IllegalArgumentException`. `ScServiceTypesTest` pins the round trip and
  `script/check/service-types.sh` fails the build when a value reappears.
- The core and the integration executor print a self-check line at startup
  (`service.type`, resolved enum, bean count, REST endpoints / integration types,
  JS engine), and the local JS engine prints which globals it registered.
- `script/check/endpoints.sh` compares the console calls with the controller
  mappings: 216 calls, all served, with seven documented gaps (entity
  "make public", incremental dashboard assignment) recorded in
  `endpoints-allowlist.txt` and `doc/parity.md`.
- `doc/upstream-diff.md` and `script/check/upstream-diff.sh` describe and
  automate the audit against an upstream 4.4.1 checkout (the build machine has no
  network access to github.com, so the baseline is passed in, not fetched).
- Sixteen poms still ran the installer resource copy that referenced the removed
  `packaging/java/filters` directory; they now skip it, so the whole reactor
  builds again.

## 2026-11-09 (the remote flag is normalised)

- `POST /api/integration` no longer trusts `remote`. The flag means "hand the
  messages to an external peer over gRPC instead of starting the integration in
  the executor pool" and is set by that peer's session together with the shared
  secret; a payload with `remote=true` used to leave an integration that was
  stored, listed and never started. A new integration is now always local and an
  update keeps the state the platform has, so the trap is gone even for clients
  that send the field.

## 2026-11-09 (live widgets and downlink)

- The dashboard widgets are live through the WebSocket again. The `TIMESERIES`
  push had always arrived; the update handler wrote into the raw row object that
  was handed to the `ref`, which bypasses the reactive proxy and therefore never
  re-rendered. The handler now writes through the proxy, the time series chart
  appends the pushed points the same way, and both widgets keep a 60 s reload as
  a safety net instead of the 5 s/15 s polls. A published value appears in about
  150 ms.
- `script/deploy/downlink_check.py` (also `script/deploy/smoke.sh --downlink`)
  provisions the downlink fixtures and asserts the round trip: telemetry for the
  device runs a rule chain with an integration-downlink node, the executor runs
  the DOWNLINK converter and the next uplink of that device returns the encoded
  message as the HTTP response.
- The rest of the alarm capabilities are verified too: the rule clears the alarm
  when the value falls back below the threshold, and the details dialog assigns
  the alarm to a user and stores a comment.

## 2026-11-09 (integrations in the console)

- New console page at `/integrations`: it lists integrations with their type,
  routing key and state, creates and deletes them, and copies the webhook URL,
  which is built from `VITE_INTEGRATION_EXECUTOR_URL` (default
  `http://localhost:8091`). The editor also sets the `metadata` an integration
  needs to name the device its converter creates.
- Creating an integration from the console and posting to its webhook created
  the device and stored `temperature`/`humidity`, so the chain works from the UI
  and not only from `curl`.
- Note for whoever touches the payload next: sending `remote` is wrong. The flag
  comes from the integration configuration; with `remote=true` the record is
  listed but never started and the webhook answers 500.

## 2026-11-09 (integration host)

- The integration executor now runs. `deliverable/core/src/integration/executor`
  builds as its own process, is started by `script/deploy/run.sh start
  integration-executor` with `script/deploy/env/integration-executor.env` (HTTP
  8091, integration RPC 9091), registers in ZooKeeper as
  `SC_INTEGRATION_EXECUTOR` and reports 26 supported integration types to the
  core.
- Building it needed two pom fixes: the `gradle-maven-plugin` step and the
  installer packaging executions (whose filter files no longer exist) are gone.
- The local JS engine (`js.evaluator=local`, Nashorn) now defines `atob`, `btoa`
  and `decodeToString` as globals, so a converter or script node written for the
  remote Node executor also runs here. `decodeToString(payload)` is what the
  integration converter templates expect.
- Verified end to end: `POST /api/v1/integrations/http/{routingKey}` with a JSON
  body created the device, stored `temperature`/`humidity` and wrote the
  converter's attributes; `script/deploy/smoke.sh` grew four checks for the
  executor (process, HTTP port, integration list API, guarded webhook).

## 2026-11-09 (alarm chain verified end to end)

- The alarm chain works through the console: an alarm rule (a calculated field
  of type `ALARM`) created on a device, telemetry above the threshold produced a
  `MAJOR` alarm `High Temperature` for `Thermostat T1`, the alarm list and its
  details dialog show it, and `Acknowledge` / `Clear` set `acknowledged`,
  `ackTs`, `cleared` and `clearTs` accordingly.
- `doc/parity.md` now records the dashboard viewer and the alarm rows as done
  with that evidence.

## 2026-11-09 (login simplification and telemetry value types)

- OAuth2 sign-in is no longer offered in the web console: the login page only
  accepts e-mail and password. The `oauth2-login` component, its
  `noauth/oauth2Clients` helper and the two dashboard shortcuts were removed;
  the OAuth2 administration pages stay reachable because mobile app bundles
  reference OAuth2 clients, but they are hidden from the sidebar.
- The telemetry and attribute tables labelled every numeric value as `String`.
  The REST layer serialises values as strings, so `getAttributeValueType` now
  parses JSON scalars and objects before labelling the column; `temperature=42`
  shows `Integer` again.
- The framework copyright defaults and the app preferences now carry the product
  name and a placeholder filing number (`上海ICP备1023456号-1`) instead of the
  upstream project's company, site and ICP number.
- Second console pass: the rule chain editor renders the canvas and the node
  palette, and the alarm list and edge instance pages load with tenant scoping.
  The dashboard viewer is missing - `/dashboards/{id}` has no route and "Edit
  dashboard" only opens a metadata modal - which is now recorded as the largest
  UI gap in `doc/parity.md`.

## 2026-11-09 (console wired to the core)

- `GET /api/tenant/deviceInfos` was missing from `DeviceController`. The console
  device list calls it, the URL fell through to `/api/tenant/{tenantId}` and the
  page failed with `Invalid UUID string: deviceInfos`. Added, mirroring the
  customer variant, so the list, the filters and the device counters work.
- The console was run against the live core for the first time (`pnpm dev`,
  proxy to `http://localhost:8080`): login, home counters, device list, device
  details with the telemetry tab, and the rule chain list all render real data.
  The journeys and the open issues are recorded in `doc/parity.md`.
- Upstream author attribution removed from the UI: the login page no longer
  shows the WeChat/GitHub/Gitee block, the framework defaults no longer inject
  an ICP filing number or the upstream company name, and the dev server banner
  points at the product documentation instead of a private contact address.
- `script/deploy/up.sh` retries services that stop right after a Windows reboot.
  Docker Desktop starts the containers before the WSL bind mounts are visible
  and postgres exits with code 127; `up -d` alone treated the container as
  created and never brought it back.

## 2026-11-09 (protocol coverage and the parity scale)

- The core was starting an embedded CoAP server on UDP 5683 even with
  `COAP_ENABLED=false`: that flag only guards `transport.coap.enabled`, while
  the server itself is a separate bean behind `coap.server.enabled`, which
  defaults to `true`. The standalone CoAP transport therefore failed with
  `BindException: Address already in use`. `core.env` now sets
  `COAP_SERVER_ENABLED=false`.
- CoAP, LwM2M and SNMP transports are started by the deploy scripts and checked
  by `smoke.sh` on their UDP ports (5683, 5685, 1620) instead of trusting a pid
  file. All three bind and answer; no message has travelled through them into
  the rule engine yet.
- `doc/parity.md` is the new scale for "full parity": one row per PE capability
  with API/UI/verification status and the owning module. It is the input for
  the remaining work, and it lists the areas that are still gaps (integrations
  host, reports, secrets, white labelling, agent, scheduler, solution templates,
  git version control, Trendz).

## 2026-11-09 (edge first sync and bidirectional uplink)

- Edge entity sync now reaches the last missing entity type, and the reason was
  product behaviour rather than a defect: the edge receives only the entity
  groups that are explicitly assigned to it (`EDGE_ENTITY_GROUP_<TYPE>`
  relation). Assigning the reserved `All` group is a no-op by design
  (`EdgeEventSourcingListener` skips `isGroupAll()`), so a device reaches an edge
  once it belongs to a named group that is assigned to that edge.
- `EntityGroupService` gained `saveEntityGroup(tenantId, parentEntityId,
  entityGroup, doValidate)`; the edge entity group processor uses the
  `doValidate=false` variant because the cloud sends the group with its own id
  and the regular path treated that as an update of a row that did not exist yet.
- The edge rule engine queue table needs the `Main` queue definition; without it
  every attribute and telemetry message failed with
  `Partitions info for queue QK(Main,SC_RULE_ENGINE,system) is missing`.
- The `push to cloud` rule node was a stub in the shared rule engine components
  (`buildEvent`/`getIgnoredMessageSource` returned `null`, so `onMsg` threw an
  NPE before the message was ever converted). The runtime dependent part now
  lives behind `ScPushToCloudHandler`: the node delegates, and the edge registers
  `PushToCloudHandler`, which stores telemetry in `ts_kv_cloud_event` and other
  events in `cloud_event`. Verified end to end: MQTT telemetry and attributes
  published to the edge appear in the core, and core-side device updates appear
  on the edge.
- `script/check/naming.sh` now checks the SQL and CQL resources too, including
  `dao/src/test/resources` and `script/database`, which is how four separate
  naming defects reached a green build: the test fixtures still seeded
  `tb_user`, `tb_cluster`, `tb_schema_settings` and the `tb_rule_engine.main`
  queue, and the test properties still pointed at the `thingsboard` keyspace,
  the `/thingsboard` ZooKeeper folder, the old dialect class and the old
  Testcontainers init function. The core DAO test sources now carry
  `PostgreSqlInitializer` / `TimescaleSqlInitializer`, so the init function the
  test properties reference actually resolves.
- `script/deploy/smoke.sh` probes the MQTT listeners on the socket, because the
  MQTT transport (1883) and the edge (11883) expose no HTTP endpoint, and it now
  publishes a real message through the MQTT transport and reads the value back
  from the core, so a listener that accepts the connection but drops the
  PUBLISH is reported as a failure.

## 2026-11-09 (local full topology)

- `script/deploy/` now carries a runnable local stack:
  - `compose.yml` brings up PostgreSQL (3 databases), Cassandra, ZooKeeper, Redis,
    Kafka x3 (KRaft, RF=3 / minISR=2), Mailpit and a Swagger UI service;
  - `up.sh` / `down.sh` start and stop it, `run.sh` starts one process with its own
    env file, `install.sh` installs the SQL/CQL schema, `smoke.sh` asserts the chain.
- One OpenAPI specification per module (`springdoc.group-configs`, 14 groups) and
  CORS for `/v3/api-docs/**`, so the Swagger UI service can list every module.
- Transport default HTTP ports no longer collide: mqtt 8082, coap 8084, lwm2m 8085,
  snmp 8086; health endpoints are exposed on core, edge and all transports.
- Runtime-only defects fixed (compile-clean but boot-broken):
  - SQL schema still named `tb_schema_settings` / `tb_user` / `tb_cluster` while the
    code queries `sc_*`, and still created the removed `tb_instance_registry` table;
  - HQL constructor expressions referenced `data.edgeQuery.fields.*` (24 repositories)
    while the package is `edgequery`;
  - the Cassandra CQL hard-coded `thingsboard.` while the runtime replaces the token
    `sconnect`, so timeseries tables landed in the wrong keyspace;
  - `api_usage_state` column `tbel_exec` vs the entity's `scExpression_exec` (now
    `sc_expression_exec` on both sides);
  - the translation service required UI locale bundles on the backend classpath and
    now degrades to an empty translation;
  - connectivity modules still bound packaging phases to the absent `packaging/`
    tree, which made a plain `spring-boot:run` fail.
- `edgeruntime` no longer ships duplicate DAO implementations: it consumes the core
  `dao` and the edge-specific DAO classes only (`cloud`, `sql/cloud`, eventsourcing,
  cloud stats), removing `dao/resource`, `dao/sql/resource`, `dao/tenant` and `dao/wl`.

## 2026-11-09 (edge application build)

- `deliverable/edgeruntime/src` now builds end to end:
  `mvn -o -DskipTests package` produces `application/target/sc-edge-<version>-boot.jar`.
- Cloud-event support moved from the forked edge trees into `core` instead of
  being copied: `CloudEventMsgProto` (with a `seqId` field), `CloudNotificationMsgProto`,
  `ToCloudEventMsg`, `CloudEventService`, the cloud-event provider API, the
  `CloudEvent` <-> proto mappers in `ProtoUtils`, and
  `EdgeMsgConstructorUtils.mergeAndFilterUplinkDuplicates(List<CloudEvent>)`.
- `EncryptionService` gained `save(TenantId, EncryptionKey)` so the edge can adopt
  the tenant key pushed by the cloud instead of generating its own; both `save`
  and `deleteEncryptionKeyByTenantId` evict the cached encryptor.
- Edge call sites adapted to the `core` API: `CloudEventSourcingListener` writes
  through `CloudEventService.saveCloudEventAsync` (the `ScClusterService`
  notification overloads only existed in the edge fork), `BaseGrpcClientManager`
  overrides `onScApplicationEvent`, `saveIntegration`/`saveSecret` drop their
  trailing boolean, and `constructEdgeConfiguration` no longer receives a licence
  version.
- Removed the remaining OS-packaging paths: the `org.thingsboard:gradle-maven-plugin`
  declaration and executions, the assembly descriptors built from the absent
  `packaging/` tree, the `.deb` enforcer rules and `.deb` copies in the Docker
  modules, and the `copy-winsw-service` step. `service/sc-edge` and
  `service/sc-edge-node` (Docker wrappers around a deb) are deleted, together with
  their aggregator; the black-box integration tests that lived there moved to
  `edgeruntime/test`.

## 2026-11-09 (module split)

- `connectivity` is now a buildable Maven reactor:
  - `connectivity/src/pom.xml` aggregates `netty-mqtt` and `transport`.
  - `transport` and `netty-mqtt` moved out of `core/src`; `core` consumes the MQTT client as a versioned artifact instead of compiling it.
  - `mvn -DskipTests -Dpkg.skip=true package` succeeds for the module.
- `productservices` is documented as intentionally empty: the update adapter and the planned marketplace adapter are dropped, IoT Hub and AI stay in `core`.
- Removed the outbound update adapter from `core`: `service/update`, `UpdateMessage`, `RestClient.checkUpdates`, `GET /api/admin/updates`, and the `NewPlatformVersionTrigger` that only that adapter produced.
- Removed the leftover `common/edqs` module (empty shell with a forbidden name) and the duplicated `core/src/transport`, `core/src/netty-mqtt` trees.
- Kept edge-only domain classes reachable from `core` so the edge module can consume them later: `CloudUtils`, `data/cloud/*`, `data/edge/EdgeConstants`, `edge/EdgeSettings`, `id/CloudEventId`, the `CLOUD_EVENT_*` model constants, and `EDGE_SETTINGS_ATTR_KEY`.
- Fixed the package casing the earlier bulk rename left behind: package and import paths are lower case again (`msg.edgequery`, `data.edgequery`, `script.api.scexpression`), while identifiers keep camel case (`getEdgeQueryReady`, `getScExpressionInvokeState`).
- Removed the last license artefacts from configuration:
  - `conf/thingsboard.conf` → `conf/sconnect.conf`, license/non-production instructions removed.
  - The `licenseLogAppender` disappeared from `logback.xml`.
  - `pom.xml` no longer carries a `<licenses>` block or the Mycila `license-maven-plugin` in `edgeruntime`.
- `edgeruntime` POM work:
  - Root POM trimmed to the modules that exist (`common`, `dao`, `application`, `service`), version aligned with the reactor, upstream coordinates restored (`tbel`, `org.thingsboard.ai`, `protobuf-dynamic`, `langchain4j`, `gradle-maven-plugin`, `springdoc`), licence plugin and metadata dropped.
  - License sources removed: `dao/instance/registry`, `dao/subscription`, the addon notification infos and their `NotificationType` entries, `edgeLicenseKey` writers, and the subscription-driven device/asset limits in `BaseEdgeConfigurationHandler`; `BaseGrpcClientManager` no longer initialises a subscription before connecting.
  - `common/data`, the edge-api wrapper, and `dao` compile against `core` artifacts. `application` still does not: its cloud-event code needs the edge-side copies of `common/queue`, `common/message`, and `common/proto` (which carry the cloud-event queue/proto types), and those module trees are not in this repository yet.

## 2026-11-09

- Backend build is green again: `mvn -DskipTests -Dpkg.skip=true test-compile` reports `BUILD SUCCESS` for all 76 reactor modules of `deliverable/core/src`.
- Root cause of the "Lombok stopped working" cluster: a public type whose file name did not match (`sync/JsonTbEntity.java` declaring `public @interface ScEntity`) makes javac fail during *enter*, which aborts annotation processing for the whole module. Every Lombok-generated getter/builder then disappears and produces hundreds of unrelated "cannot find symbol" errors.
  - Renamed the file to match its type; the same class of defect was fixed for `InMemoryEdgeQueryComponent`, `KafkaEdgeQueryComponent`, and the Edge runtime `ToCoreEdgeQueryMsg` / `ToCoreEdgeQueryRequest` / `DummyEdgeQuery*` files.
  - Consequence: no Lombok workaround is needed. `maven-compiler-plugin` keeps a single `-proc:full` compiler argument, `annotationProcessorPaths` was dropped so Lombok loads from the compile classpath (it needs `org.springframework.context.annotation.Lazy` for `lombok.copyableAnnotations`), and the duplicate `ThingsBoardScheduledThreadPoolExecutor`/`SconnectScheduledThreadPoolExecutor` pair was removed.
- External artifacts are never renamed. Restored, with their upstream coordinates:
  - `org.thingsboard:tbel` (expression engine) and its `MVEL.executeTbExpression` call sites.
  - `org.thingsboard.ai:common` and its types (`TbAiClient`, `TbAiChannelClient`, `TbAiHeaders`, `TbAiResponse`, `TbHttpRequest`/`TbHttpResponse`, `ChannelProtocol.TB_REQUEST`/`TB_RESPONSE`).
  - `org.thingsboard:gradle-maven-plugin` and `org.thingsboard:springdoc-openapi-starter-webmvc-ui`.
- Removed the leftover `service` aggregator: it declared ten child modules that had already been merged (or dropped) and blocked the root reactor from being read. Its two stale shells (`service/transport`, `service/integration`, POM-only, no sources) were deleted in favour of the merged `transport/` and `integration/` trees.
- Project-internal identifier casing was normalised where a bulk rename had split one word inconsistently: `scexpression*` → `scExpression*` and `edgequery*` → `edgeQuery*` (fields, builder methods, and call sites), so Lombok-generated accessors match their callers again.
- Removed the non-production watermark, the last licensing artifact in the reporting path:
  - Deleted `NonProductionImageNotice` and `NonProductionPdfNotice` plus their tests.
  - `PdfReportService`, `CsvReportService`, and `DefaultDashboardReportService` now return the rendered artifact unchanged; the content-type sniffing that only existed to choose a stamp is gone.
- Report module fixes: `ScPiePlot` referenced a variable that the rename had split in two (`xy` / `sconnect`), and `ScReportCtx` exposed `getScExpressionInvokeService` only after the field was renamed to match its callers.

## 2026-11-08

- Installed a user-level toolchain under `/home/haidescs` (no system `sudo`):
  - Node.js `22.22.0` and pnpm in `/home/haidescs/tools/node22` and `/home/haidescs/.local`.
  - A reusable environment at `/home/haidescs/envs/sconnect` (`activate.sh`, pnpm store, bin links).
  - OpenJDK `25.0.4.1` and Maven `3.9.9` under `/home/haidescs/tools`.
  - A generated Java trust store from the system CA certificates.
- Vue 3 frontend:
  - `pnpm install --frozen-lockfile` succeeds.
  - `pnpm --filter webconsole build` succeeds.
  - `pnpm --filter webconsole typecheck` succeeds.
  - Restored the pnpm lockfile integrity hashes that the earlier bulk rename had altered.
- Maven:
  - Configured Maven to use Maven Central and the product repository only.
  - Restored external dependency coordinates that must not be renamed: `org.thingsboard.langchain4j`, `org.thingsboard:protobuf-dynamic`, and `https://repo.thingsboard.io/...`.
  - Removed the remaining PE client dependency.
  - `test-compile` reaches dependency resolution; full compilation is still pending because the source tree is incomplete and several artifacts download slowly.
- Migrated source trees:
  - `connectivity/src`: transports, Netty MQTT, service transport, and service integration.
  - `edgeruntime/src`: Edge runtime application/common/dao plus naming migration and removal of the main license packages.
  - `productservices`: still a skeleton; its adapters remain inside `core` until the module boundary and build wiring are finished.
- Set the VS Code Linux terminal profile and automation profile to bash, so tasks no longer start PowerShell in WSL.
- Defined the script execution boundary: Linux/WSL runs only `.sh`, Windows runs only `.ps1`; Linux checks `.ps1` existence only.
- Added `script/check/scripts.sh` to enforce `.sh`/`.ps1` pairing and reject PowerShell invocations in Linux scripts.
- Added a GitHub Actions matrix: Ubuntu for shell syntax, script pairing, and naming checks; Windows for PowerShell parsing.

## 2026-11-07

- Locked the refactoring plan.
- Archived existing reference repositories under `.old/`.
- Created `deliverable/` with five modules: `core`, `connectivity`, `webconsole`, `edgeruntime`, `productservices`.
- Created module folders: `config`, `doc`, `script`, `src`, `test`; added `web` and `connectivity` where required.
- Created root `doc/`, `script/`, `LICENSE`, and `LICENSES`.
- Added naming rules, principles, architecture, module, infrastructure, deployment, and operations documentation.
- Added cross-module orchestration scripts and module run/test/build/package templates.
- Verified all shell scripts with `bash -n`.
- Verified `script/check/naming.sh` reports no forbidden names in `deliverable/` and `script/`.
- Verified a module run script stops with a clear message until a build file exists.
- PowerShell is not installed on this machine, so `.ps1` scripts were not executed.
- Added `script/database` with a read-only legacy-name inventory query and a migration placeholder.
- Added module test subfolders for Java tests, resources, fixtures, and frontend unit/e2e tests.
- Cloned the Vue 3 frontend reference into `.old/thingsboard-ui-vue3`; it is a pnpm monorepo with `apps/web-ui`.
- Node 22 is available through the Windows interop binary; pnpm is not installed yet.
- Initial rename scope: 269 `thingsboard` references and 1060 `tb`/`TB_` references in the Vue project.

## 2026-11-08

- Backend licensing removal, step 1 (offline, source-only; no external license service):
  - Removed the license claim, key, preview, clear, and non-production confirmation flows.
  - Simplified `SystemSetupService` and `SystemSetupController` to the account-required / ready flow.
  - Removed license-based feature gating from controllers (`checkFeatureAllowed` is gone).
  - Removed license checks from solution provisioning and Edge session handling.
  - Removed `edgeLicenseKey` and `licenseVersion` from the Edge and system-parameter models.
  - Deleted the license service package, the subscription DAO package, the license DTOs, the non-production header filter, the license capacity upgrade preflight, and the instance registry.
  - Removed license checks from edge, device, asset, and agent validators, entity import/export, IoT Hub, reports, AI token provisioning, and installation.
  - Removed the Mycila license Maven plugin and the `org.thingsboard.license:client` dependency.
  - Removed the `license:` configuration block and all `TB_LICENSE_*` / `NON_PRODUCTION_USE` settings.
  - Kept only plain-text license assets (`LICENSE`, `LICENSES`, SPDX headers); no executable license tooling is copied into `deliverable/`.
- Moved the remaining add-on selection enum to `common/data/addon` so no `subscription` package remains.
- Verification in the sparse reference checkout: no `org.thingsboard.license`, `dao.subscription`, `service.license`, `EdgeLicenseService`, `licenseVersion`, or `edgeLicenseKey` references remain in Java sources.
- Ran one-off offline migration helpers (kept under `.tmp/migrate/`, not shipped) for the repository-wide neutral-name rename. They only touched a target directory and made no network calls.

## 2026-11-09

- Replaced the Angular frontend with the Vue 3 reference project:
  - Copied the Vue 3 monorepo into `deliverable/webconsole/src` (no `.git`, `node_modules`, or build output).
  - Renamed the product, edition and API namespaces to `SConnect` / `sconnect` / `webconsole`.
  - Renamed the application directory from `apps/web-ui` to `apps/console` and updated the Dockerfile, pnpm lockfile, and package name.
  - Renamed the `tb` API and view namespaces to `console`, and `edqs` to `edgequery`.
  - Removed all `thingsboard` / `ThingsBoard` / `THINGSBOARD` strings from the copied source.
- Frontend build validation is still pending because `pnpm` is not installed in this WSL environment; Node 22 is available through the Windows interop binary.

## 2026-11-10

- Imported the cleaned backend into `deliverable/core/src` and renamed:
  - Java package root to `com.sconnect` (directories and declarations moved together).
  - Product/edition names to `SConnect` / `sconnect`, `Tb*` classes to `Xy*`.
  - `Tb*`/`Tbel*` files, `msa` to `service`, `edqs` to `edgequery`, `vc` packages to `versioncontrol`.
  - Module names `js-executor` to `scriptexecutor`, `web-ui` to `console`, `web-report` to `webreport`.
  - Existing SPDX copyright lines were restored to their original `ThingsBoard` attribution; only new names were changed.
- Removed the Angular UI module, the `ui-ngx` Maven dependency, the `tools` module dependency, and the PE client dependency from the POM.
- The full backend checkout could not be completed: GitHub was unreachable during two attempts (`GnuTLS recv error`, then connection timeout). `deliverable/core/src` therefore currently contains the modules that were available in the sparse checkout; missing modules and SQL resources must be re-imported when the network is available.

- 2026-12-09：仿真权限查询增加 5 秒超时与失败降级，保留普通登录并隐藏仿真能力；保留认证失效处理，补充真实登录流程的离线回归测试。
