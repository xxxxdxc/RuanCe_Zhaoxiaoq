# Tests

One command runs everything here, and none of it starts ThingsBoard:

```bash
script/test/run.sh            # all suites
script/test/run.sh java       # module tests (JUnit, mocked, no database)
script/test/run.sh api        # project-level API contracts
script/test/run.sh parity     # alignment with the upstream release
script/test/run.sh ui         # interface contracts, plus browser tests when installed
script/test/run.sh list       # the same list as below, from the runner
```

The suites are independent: a failure names the suite, and every suite prints the check
that failed rather than a bare assertion.

## What each suite covers

| Suite | Layer | Runs |
| --- | --- | --- |
| `java` | module logic: permissions, scheduling, protocol parsing, controller contracts | JUnit 5 + Mockito, in-process |
| `api` | system-internal API: console calls, generated client, controller mappings | Python, reads sources |
| `parity` | alignment with the upstream release this product is derived from | Python, reads sources + a committed baseline |
| `ui` | human interface wiring: routes, handlers, imports, translations | Python, parses components |
| `ui` (browser, optional) | rendered pages against a mocked API | Playwright |

The runtime behaviour of a whole deployment — real transports, a real database, a real
browser — stays where it was: `script/deploy/scenarios.py` (`dashboard`, `alarm`,
`alarm-push`, `rulechain`, `integrations`, `edge`, `report`, `schedule`) and
`script/deploy/smoke.sh`. Those need the stack; the suites here do not.

## Module tests (`java`)

| Module | Test | What it pins |
| --- | --- | --- |
| `common/data` | `PermissionModelTest` | every resource has an operation set; `ALL` reaches `CREATE` for collection resources (the shape that made storing a report answer 403); group types resolve to a writable resource |
| `common/data` | `SchedulerScheduleTest` | descriptor parsing, one-shot and timer repeats, `isReportProducing`, `ReportConfig` deserialisation, a schedule without a timezone |
| `common/transport/mqtt` | `MqttTopicMatchingTest` | exact, `+` and `#` filters, the default device filters, request/response topics stay distinct |
| `common/transport/lwm2m` | `LwM2MTopicParsingTest` | versioned paths (`/3_1.0/0/1`), version fallback, the bootstrap/registration trigger paths |
| `application` | `ReportStoreContractTest` | `POST /api/v2/report` takes tenant and author from the session *before* the permission check, ignores them in the request body, stores the document byte for byte |
| `application` | `CustomerAssignmentRoutesTest` | the four dashboard assignment routes exist, are tenant-admin only, and call the DAO with the dashboard tenant; un-publishing without a public customer is a no-op |

Add a module test next to the module (`src/test/java/...`) and register it in
`script/test/run.sh` under `module_tests` so the runner picks it up. `script/test/run.sh
java-all` runs the whole inherited reactor for a deeper check; parts of that need
Cassandra and Kafka.

The `java` suite runs `mvn -pl <module>` without `-am`, so the sibling reactor
artifacts must already be in the local Maven repository. After a coordinate or
version change, install them once:

```bash
cd deliverable/core/src && mvn -DskipTests -Dpkg.skip=true install
```

## API contracts (`api`)

`test_api_contract.py` answers three questions, each as its own test:

1. is every call the console makes served by a controller, with that verb?
2. does every path the generated client declares exist in the controllers?
3. does any console module still call `requestClient` directly, bypassing the document?

Two list files make the answers reviewable instead of absolute:

- `undocumented-routes.txt` — routes served but deliberately absent from the OpenAPI
  document (`@Hidden`, legacy aliases), each with the replacement to use;
- `generated-exceptions.txt` — routes in the document that no controller serves (the
  Spring Security login, the Trendz proxy).

Both are checked in both directions: an unrecorded difference fails, and so does a stale
entry.

## Upstream parity (`parity`)

`parity-baseline.json` is the inventory of ThingsBoard 4.4.1 — routes, entity types,
permission resources — extracted once from the upstream sources. The tests compare this
core against that file, so **the upstream tree is not needed and ThingsBoard never runs**:

- every upstream route is served here or listed in `parity-gaps.txt` with the decision
  behind it;
- a gap that has been implemented fails until its line is deleted;
- every upstream entity type and permission resource still exists, with renames declared
  in `parity-renames.txt` (`TB_RESOURCE = SC_RESOURCE`);
- the console's entity enum covers the core's entity types.

Regenerate the baseline after moving to a newer upstream release:

```bash
python3 script/test/test_parity.py --write-baseline   # needs .tmp/source/thingsboard-master
```

## Interface contracts (`ui`)

The UI suite also runs `simulation-ui.test.mjs` with Node's test runner (frontend
dependencies must be installed). It verifies the simulation API request, response
validation, timeouts, error states, clearing stale results, duplicate clicks and
cancelling requests on account changes or leaving the page. It uses an in-memory
transport, requires no backend and does not prove real API integration:

It also covers granting SIMULATION:WRITE with existing backend APIs: current-tenant
validation, minimal role permissions, dedicated group ownership, idempotent retries,
and rejection of groups containing other accounts or unrelated permissions.

```bash
node --experimental-vm-modules --test script/test/simulation-ui.test.mjs
```

`test_ui_contract.py` parses the components and the router, so it needs no browser and no
dev server. It catches the mistakes that a TypeScript build does not: an event handler
that was renamed, an import of an API function that no longer exists, a route that points
at a moved page, a translation key the operator would see as `console.menu.report`.

The rendered-page tests are `ui/reports.spec.mjs`, written against `@playwright/test`.
They mock every `/api/**` call, so they also run without a backend:

```bash
pnpm add -D @playwright/test
pnpm exec playwright install chromium
pnpm dev:sconnect                       # console on :3001
script/test/run.sh ui                 # the runner skips them while Playwright is absent
```

## Adding a test

- **Module behaviour** → JUnit next to the code, then add it to `module_tests`.
- **A route or a client call** → it is already covered by `api`; if it is a deliberate
  exception, record it in the right list file.
- **A capability that exists upstream** → `parity` covers it; a new gap gets a line and a
  reason.
- **A page** → handler/import/translation coverage is automatic; add a browser test in
  `ui/` when the behaviour, not the wiring, is what matters.

Simulation login regression also exercises the real auth store and user mapping: permission timeout/network/HTTP failures preserve ordinary login without simulation access; invalid credentials and authentication expiry still reject login, and switching accounts clears old capabilities.
