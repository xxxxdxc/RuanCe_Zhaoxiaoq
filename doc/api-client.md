# Generated API client

`src/api/generated/schema.d.ts` and `src/api/generated/paths.ts` are generated from the
server's OpenAPI document. `src/api/generated/client.ts` is the hand-written typed runtime
(it reuses `requestClient`, so authentication, the `/api` base URL and error handling stay
unchanged). Regenerate after any backend controller change:

```bash
script/gen/openapi-client.sh                 # fetch /v3/api-docs, rewrite the files
script/gen/openapi-client.sh --report        # rewrite this document from the module scan
script/check/openapi.sh                      # fail when the generated files are stale
```

The document describes 718 paths and 852 operations.

## Hand-written modules

A module that still calls `requestClient` directly is compared here statically: the literal
path and method of every call must appear in the document. This is stricter than
`script/check/endpoints.sh`, which only proves that *some* handler serves the path.

| Module | Calls | Typed | Path and method in the document | Uses generated client |
| --- | --- | --- | --- | --- |
| `admin.ts` | 11 | 11 | 11 | yes |
| `ai-model.ts` | 5 | 5 | 5 | yes |
| `alarm-rule.ts` | 8 | 8 | 8 | yes |
| `alarm.ts` | 12 | 12 | 12 | yes |
| `api-key.ts` | 5 | 5 | 5 | yes |
| `asset-profile.ts` | 5 | 5 | 5 | yes |
| `asset.ts` | 12 | 12 | 12 | yes |
| `audit-log.ts` | 4 | 4 | 4 | yes |
| `auth.ts` | 2 | 2 | 2 | yes |
| `calculated-field.ts` | 7 | 7 | 7 | yes |
| `customer.ts` | 4 | 4 | 4 | yes |
| `dashboard.ts` | 13 | 13 | 13 | yes |
| `device-connectivity.ts` | 1 | 1 | 1 | yes |
| `device-profile.ts` | 8 | 8 | 8 | yes |
| `device.ts` | 14 | 14 | 14 | yes |
| `edge.ts` | 6 | 6 | 6 | yes |
| `entity-query.ts` | 6 | 6 | 6 | yes |
| `entity-view.ts` | 10 | 10 | 10 | yes |
| `event.ts` | 4 | 4 | 4 | yes |
| `image.ts` | 11 | 11 | 11 | yes |
| `integration.ts` | 5 | 5 | 5 | yes |
| `mobile-app.ts` | 10 | 10 | 10 | yes |
| `notification-rule.ts` | 4 | 4 | 4 | yes |
| `notification-target.ts` | 5 | 5 | 5 | yes |
| `notification-template.ts` | 4 | 4 | 4 | yes |
| `notification.ts` | 15 | 15 | 15 | yes |
| `oauth2.ts` | 11 | 11 | 11 | yes |
| `ota-package.ts` | 6 | 6 | 6 | yes |
| `queue.ts` | 4 | 4 | 4 | yes |
| `relation.ts` | 4 | 4 | 4 | yes |
| `report.ts` | 6 | 6 | 6 | yes |
| `resource.ts` | 8 | 8 | 8 | yes |
| `rule-chain.ts` | 14 | 14 | 14 | yes |
| `scheduler-event.ts` | 6 | 6 | 6 | yes |
| `system-info.ts` | 1 | 1 | 1 | yes |
| `telemetry.ts` | 16 | 16 | 16 | yes |
| `tenant-profile.ts` | 9 | 9 | 9 | yes |
| `tenant.ts` | 7 | 7 | 7 | yes |
| `two-factor-auth.ts` | 9 | 9 | 9 | yes |
| `usage.ts` | 2 | 2 | 2 | yes |
| `user.ts` | 12 | 12 | 12 | yes |
| `widget-type.ts` | 4 | 4 | 4 | yes |
| `widgets-bundle.ts` | 4 | 4 | 4 | yes |

Total: 43 modules, 314 calls (314 through the typed helpers), 314 described by the document.

## Calls the document does not describe

The path is absent from `/v3/api-docs`. Two causes exist and the document cannot tell
them apart: the handler is annotated `@Hidden` (or sits on a controller springdoc skips),
or the console calls a route nobody serves. `script/check/endpoints.sh` answers that
question, because it reads the Spring mappings instead of the published document.

This is why both checks exist: this one catches *method* drift, the endpoints check
catches routes that were never wired.

_None._

## Calls to recorded feature gaps

The console calls these routes, the core does not serve them, and
`script/check/endpoints-allowlist.txt` records each one with a reason.
They are missing features rather than drift: the console buttons exist for
flows the trimmed core never had (customer assignment, make-public,
dashboard-to-customer). Removing such a line from the allowlist means the
route was implemented or the caller is gone.

_None._

## Paths described with another method

springdoc publishes one operation per path and method, so controllers that distinguish
handlers by query parameters (for example `@GetMapping(value = "/relations/info", params =
{"fromId", "fromType"})`) collapse into a single entry and the others disappear from the
document. A gap here is a documentation bug on the server, not automatically a console
bug — confirm against the controller before changing the call.

_None._

## Calls that cannot be checked statically

The path is built from a helper (`entityUrl(entityId)`), so there is no literal to compare.
Migrating the module to `apiCall` with a declared path removes this blind spot.

_None._

## Migration backlog

Every module calls the typed helpers, so no call site can name a path or a method the document does not contain. A new module starts here again: add it with `requestClient` and this section lists it until it migrates.


### How to migrate one module

1. Find the operation in `src/api/generated/paths.ts` (`operationId` is the controller method name).
2. Replace the call: `apiCall('get', '/api/alarm/{alarmId}', { params: { alarmId } })`.
3. Re-export the generated type the page needs (`export type AlarmInfo = ...`) and delete the local copy.
4. `pnpm exec vue-tsc --noEmit` lists every place that assumed the old shape.
5. Re-run `script/gen/openapi-client.sh --report`; the module leaves this table.
