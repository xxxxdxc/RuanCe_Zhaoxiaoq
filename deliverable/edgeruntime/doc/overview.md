# edgeruntime

## Purpose

On-site runtime with local data processing, offline operation, and cloud synchronization.

## Contents

- `src`: local service, storage, rule engine integration, sync
- `web`: local console assets
- `connectivity`: on-site drivers and cloud adapters

## Boundaries

- Runs with a local PostgreSQL database.
- Queues events while offline and synchronizes when connected.
- Connects to a cloud `core` over gRPC.
- Can reuse artifacts from `core` and `connectivity`, but is deployed independently.

## Development

```bash
./script/run.sh
```
