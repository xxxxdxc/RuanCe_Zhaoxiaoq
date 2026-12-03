# core

## Purpose

Platform core and background workers.

## Contents

- `src`: Maven multi-module backend (`application`, `common`, `dao`, `edgequery`,
  `integration`, `monitoring`, `migrator`, `report`, `rest-client`, `rule-engine`)
- Package root: `com.sconnect`
- Removed: commercial licensing, Angular UI, license tooling

## Boundaries

- Owns the main PostgreSQL and Cassandra access.
- Exposes REST and WebSocket to `webconsole`.
- Communicates with `connectivity` through Kafka and gRPC.
- Does not depend on other modules.

## Development

```bash
./script/run.sh
```

Windows:

```powershell
.\script\run.ps1
```
