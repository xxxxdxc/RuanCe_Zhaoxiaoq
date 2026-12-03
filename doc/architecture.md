# Architecture

## Modules

```text
webconsole ──REST/WS──► core ◄──Kafka── connectivity ──► external systems
                          │
                          ├──► PostgreSQL
                          ├──► Cassandra (optional)
                          ├──► Redis
                          └──► Zookeeper (cluster)

edgeruntime ◄──gRPC──► core
core ──REST──► productservices ──► external services
```

## Responsibilities

- `core` owns entity data, telemetry, alarms, rule engine, query service, database migration, background workers, the integration executor and the integration plugins. Only `core` accesses the main PostgreSQL and Cassandra databases.
- `connectivity` owns protocol gateways and the MQTT client library. It communicates with `core` through the message queue and gRPC, not through direct database access.
- `webconsole` is a Vue 3 application served by a web server. It talks to `core` over REST and WebSocket only.
- `edgeruntime` runs on site with its own local database and offline queue. It synchronizes with a cloud `core` over gRPC.
- `productservices` adapts external services such as update checks, analytics, marketplace, and cloud APIs. It has its own database and no local license validation.

## Dependency rules

- `core` depends on no other module.
- `connectivity` depends on `core` contracts only.
- `webconsole` depends on the `core` REST and WebSocket API.
- `edgeruntime` depends on `core` and `connectivity` artifacts.
- `productservices` depends on `core` contracts only.
- Cyclic dependencies are forbidden.

## Data flow

1. A device connects to a gateway in `connectivity`.
2. The gateway authenticates the device and publishes a message to Kafka.
3. `core` consumes the message, runs the rule engine, and persists telemetry or alarms.
4. `core` pushes real-time updates to `webconsole` over WebSocket.
5. Background workers consume queue messages for scripts, reports, version control, and rendering.
6. `edgeruntime` processes data locally and synchronizes with the cloud when connected.
7. `productservices` handles external service calls without blocking core data ingestion.
