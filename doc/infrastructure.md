# Infrastructure

## Required services

| Service | Purpose | Used by |
|---|---|---|
| PostgreSQL | entities, attributes, configuration | core, edgeruntime local, productservices |
| Cassandra | time-series storage in hybrid mode | core, optional |
| Kafka | message queue between modules | core, connectivity, workers |
| Redis | shared cache for credentials, sessions, profiles, rate limits | core, connectivity |
| Zookeeper | cluster membership and partition assignment | core in cluster mode |
| HAProxy or Nginx | load balancing for HTTP, WebSocket, MQTT, CoAP, LwM2M | webconsole, core, gateways |

## Per-module usage

| Module | PostgreSQL | Cassandra | Kafka | Redis | Zookeeper |
|---|---|---|---|---|---|
| core | read/write | read/write when hybrid | produce/consume | yes | yes in cluster |
| connectivity | no direct access | no | produce/consume | yes | no |
| webconsole | no | no | no | no | no |
| edgeruntime | local read/write | optional | optional local queue | optional | no |
| productservices | own database | optional | no | optional | no |

## Load balancing

- `webconsole`: HTTP layer 7, round robin.
- `core`: HTTP and WebSocket layer 7; internal gRPC routing uses consistent hashing.
- `mqttgateway`: TCP layer 4 with long-lived connections; consistent hashing by client identifier is recommended.
- `httpgateway`: HTTP layer 7, round robin.
- `coapgateway` and `lwm2mgateway`: UDP layer 4 with session affinity for DTLS.
- `snmpgateway`: outbound polling, no inbound load balancer.
- Workers (integration executor, report) and transports: no external load balancer; scale with Kafka consumer groups.
- `productservices`: HTTP layer 7, multiple replicas with a shared database.

## Database object naming

The schema is created fresh, but all table, schema, and column names are checked for forbidden prefixes before release. A migration script template lives under `script/database/` for future use. The fresh installation does not run historical data migration.
