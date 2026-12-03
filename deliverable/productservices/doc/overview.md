# productservices

## Purpose

Optional adapters for external services that are not part of the core product.

## Status: inactive placeholder

The module is intentionally empty. The scope was reduced during the refactoring:

| Candidate | Decision |
| --- | --- |
| Update checks (platform / edge / agent version lookup) | **Dropped.** The outbound update adapter (`service/update`, `UpdateMessage`, `RestClient.checkUpdates`, `GET /api/admin/updates`) was deleted from `core`. |
| Marketplace adapter | **Dropped.** No source existed; nothing is planned. |
| IoT Hub | **Stays in `core`** (`com.sconnect.server.service.iot_hub`). |
| AI services | **Stays in `core`** (`com.sconnect.server.service.ai`). |
| Analytics / cloud adapter | Not implemented. Add it here if it is ever needed. |

## Boundaries

- No commercial license validation.
- No local license subscription, quota, or white-label gating.
- Uses its own database.
- Failures return explicit errors; there is no degraded mode.

## Development

There is nothing to build until the first adapter is added. When one is added, follow the module layout (`config`, `doc`, `script`, `src`, `test`) and wire it with `src/pom.xml`.
