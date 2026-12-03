# Distributed deployment

This document is the multi-node plan. The single-host developer stack (Docker
Compose, `script/xcontainers.sh`) is described in `doc/deployment.md`; everything
here is derived from the same artifacts, environment variable names and ports, so
the two stay interchangeable.

Scope: everything that is in the repository today — one application image carrying
nine boot jars, one static console, an optional Swagger UI, and six kinds of
backing service — deployed on several machines with no shared local state.

## 1. Deployment units

| Unit | Artifact | Spring config name | `service.type` | State | Scale axis |
| --- | --- | --- | --- | --- | --- |
| `core` | `core.jar` (`application`) | `sconnect` | `monolith` or `sc-core` | PostgreSQL + Cassandra + Redis | replicas behind a load balancer |
| `rule-engine` (optional split) | `core.jar` | `sconnect` | `sc-rule-engine` | queue only | Kafka partitions |
| `transport-http` | `transport-http.jar` | `sc-http-transport` | `sc-transport` | none | replicas |
| `transport-mqtt` | `transport-mqtt.jar` | `sc-mqtt-transport` | `sc-transport` | none | replicas |
| `transport-coap` | `transport-coap.jar` | `sc-coap-transport` | `sc-transport` | none | replicas |
| `transport-lwm2m` | `transport-lwm2m.jar` | `sc-lwm2m-transport` | `sc-transport` | none | replicas |
| `transport-snmp` | `transport-snmp.jar` | `sc-snmp-transport` | `sc-transport` | none | replicas (outbound polling) |
| `integration-executor` | `integration-executor.jar` | `sc-integration-executor` | `sc-integration-executor` | none | Kafka consumer group |
| `report` | `report.jar` | `sc-report` | `sc-report` | PostgreSQL (stored documents) | Kafka consumer group |
| `webconsole` | nginx + static bundle | – | – | none | replicas |
| `swagger-ui` (optional) | `swaggerapi/swagger-ui` | – | – | none | replicas |
| `edgeruntime` | `edge.jar` | `sc-edge` | – (its own runtime) | local PostgreSQL | one per site |

`productservices` has no process today: its adapters live in `core`
(`deliverable/productservices/doc/overview.md`). Do not invent a deployment unit
for it.

Rules that shape the topology:

- Only `core` opens the main PostgreSQL and Cassandra databases. Gateways talk to
  `core` through Kafka and gRPC; they must never be given database credentials.
- Gateways are stateless, but the MQTT and CoAP/LwM2M listeners hold long-lived
  connections, so the load balancer must keep a session on one instance.
- `SERVICE_ID` must be unique per process. It is used in response topics and in
  the ZooKeeper discovery tree; a duplicate makes two instances answer for each
  other.
- ZooKeeper is not optional in a cluster: without it every transport instance
  believes it is alone and consumes every partition (this is exactly what the
  comment in `script/deploy/infra.yml` warns about).

## 2. Reference topologies

Sizes are for the JVM plus page cache; the values come from the memory budget in
`script/deploy/app.yml` (9,024 MB for the application layer) and
`script/deploy/infra.yml` (6,656 MB for the infrastructure layer) scaled out over
separate hosts.

| Profile | Devices (online) | Core | Gateways | Workers | Infrastructure |
| --- | --- | --- | --- | --- | --- |
| Small (HA, ≤ 10k) | up to 10k | 2 × 4 vCPU / 8 GB | 2 × 2 vCPU / 2 GB per protocol | 1 executor + 1 report (2 vCPU / 2 GB each) | 3 × (4 vCPU / 16 GB) mixed or managed services |
| Medium (≤ 100k) | 10k–100k | 3 × 8 vCPU / 16 GB | 3 × 4 vCPU / 4 GB per protocol | 2 executor + 2 report (4 vCPU / 4 GB) | 3 Kafka, 3 Cassandra, 3 ZooKeeper, PG primary + replica |
| Large (> 100k) | 100k+ | 4–6 × 16 vCPU / 32 GB, rule engine split to 3+ nodes | 6+ per protocol | 3+ executor, 2+ report | dedicated clusters, Cassandra RF 3 per DC, PG with read replicas or Citus |

Minimum viable cluster: **2 core instances** (otherwise an upgrade is a downtime
window), **2 gateways per protocol you expose**, **3 Kafka brokers** and **3
ZooKeeper nodes**. Cassandra is optional when `DATABASE_TS_TYPE=sql`, but then the
time-series load lands on PostgreSQL.

## 3. Network plan

| Process | Default port | Env var | Protocol | Exposure |
| --- | --- | --- | --- | --- |
| core (REST, WebSocket, actuator) | 8080 | `HTTP_BIND_PORT` | TCP/HTTP | through console proxy and ingress |
| core (edge RPC) | 7070 | `EDGES_RPC_PORT` | TCP/gRPC | private, keep-alives required |
| core (integration RPC) | 9090 | `INTEGRATIONS_RPC_PORT` | TCP/gRPC | private |
| transport-http | 8080 | `HTTP_BIND_PORT` (device API is served here) | TCP/HTTP | public |
| transport-mqtt | 1883 / 8883 | `MQTT_BIND_PORT` / `MQTT_SSL_BIND_PORT` | TCP | public, L4 |
| transport-coap | 5683 / 5684 | `COAP_BIND_PORT` / `COAP_DTLS_BIND_PORT` | UDP | public, L4, session affinity |
| transport-lwm2m | 5685 / 5686 | `LWM2M_BIND_PORT` / `LWM2M_SECURITY_BIND_PORT` | UDP | public, L4, session affinity |
| transport-lwm2m bootstrap | 5687 / 5688 | `LWM2M_BS_BIND_PORT` / `LWM2M_BS_SECURITY_BIND_PORT` | UDP | public |
| transport-snmp | disabled by default | `SNMP_BIND_PORT` (default `0`) | UDP | set a port explicitly or the listener stays off |
| transport/integration/report actuator | 8080 | `HTTP_BIND_PORT` | TCP/HTTP | private only |
| webconsole | 80 | container port | TCP/HTTP | public, ingress |
| edge runtime | 8080, 1883, 5683, 5685, 7070, 9090 | see `script/deploy/env/edge.env` | mixed | on site |

Actuator paths: `/actuator/health`, `/actuator/info`. Prometheus is added by
setting `METRICS_ENDPOINTS_EXPOSE=info,health,prometheus`.

Load-balancing rules (also in `doc/infrastructure.md`):

| Listener | Layer | Affinity |
| --- | --- | --- |
| webconsole / core REST | L7 | round robin; `/api/ws` needs upgrade, long read timeout, sticky |
| MQTT | L4 | sticky by client id (or source IP) |
| CoAP, LwM2M, SNMP | L4/UDP | sticky; DTLS sessions cannot move between instances |
| gRPC (7070, 9090) | L4 | consistent hashing |

## 4. Infrastructure contract

### PostgreSQL

- Two databases: `sconnect` (entities, attributes, relations, configuration) and
  `sconnect_events` (event log). Both are wired through
  `SPRING_DATASOURCE_URL` and `SPRING_EVENTS_DATASOURCE_URL`.
- 16.x is the tested major version (`postgres:16-alpine` in `infra.yml`).
- Read replicas are allowed; writes go to one primary. The Citus code path is
  present (`DATABASE_CITUS_*` keys) but is not required for a first cluster.
- Connection pool sizing is per core replica: total connections must stay below
  `max_connections`; with 4 replicas and a 40-connection pool each, size the
  server for ≥ 200 plus room for migrations and operators.

### Cassandra (optional, recommended above ~10k devices)

- Keyspace name `sconnect`, datacenter `datacenter1` by default; both are env
  driven (`CASSANDRA_KEYSPACE_NAME`, `CASSANDRA_LOCAL_DATACENTER`).
- The shipped template `script/deploy/init/cassandra-keyspace.cql` is single-node
  (`SimpleStrategy`, replication factor 1). For a cluster, replace it with
  `NetworkTopologyStrategy` and replication factor 3 per datacenter, and create
  the keyspace before the first core start.
- The defaults are `ONE` for read and write consistency. For a cluster, set
  `CASSANDRA_READ_CONSISTENCY_LEVEL=QUORUM` and
  `CASSANDRA_WRITE_CONSISTENCY_LEVEL=QUORUM` so a single node loss stays
  consistent.
- TTL is off by default (`TS_KV_TTL=0`). Set it when retention is a requirement.

### Redis

- `CACHE_TYPE=redis`, `REDIS_HOST`, `REDIS_PORT`. Holds credentials, sessions,
  profiles and rate-limit counters.
- It is a cache, not a database: losing it logs users out and rebuilds caches. If
  that is unacceptable, enable AOF on the Redis side; the application does not
  need persistence itself.

### Kafka

- `SC_QUEUE_TYPE=kafka`, `SC_KAFKA_SERVERS` (comma separated `host:port`).
- Three brokers, `SC_QUEUE_KAFKA_REPLICATION_FACTOR=3`, and topic properties with
  `min.insync.replicas:2`, so one broker can be lost without stopping writes.
- Topic groups and their shipped defaults (override per topic with the matching
  `SC_QUEUE_KAFKA_*_TOPIC_PROPERTIES` variable):

| Group | Config key | Override variable | Default partitions | Notes |
| --- | --- | --- | --- | --- |
| transport requests/responses | `transport-api` | `SC_QUEUE_KAFKA_TA_TOPIC_PROPERTIES` | 10 | scale with gateway instances |
| core | `core` | `SC_QUEUE_KAFKA_CORE_TOPIC_PROPERTIES` | 1 | `sc_core_updated` and friends |
| rule engine | `rule-engine` | `SC_QUEUE_KAFKA_RE_TOPIC_PROPERTIES` | 1 | increase only when the rule engine is split |
| script executor | `scriptexecutor` | `SC_QUEUE_KAFKA_JE_TOPIC_PROPERTIES` | 30 | one partition per parallel script |
| notifications | `notifications` | `SC_QUEUE_KAFKA_NOTIFICATIONS_TOPIC_PROPERTIES` | 1 | |
| OTA | `ota-updates` | `SC_QUEUE_KAFKA_OTA_TOPIC_PROPERTIES` | 10 | |
| version control | `version-control` | `SC_QUEUE_KAFKA_VC_TOPIC_PROPERTIES` | 1 | |
| integration API | `integration-api` | `SC_QUEUE_KAFKA_INTEGRATION_TOPIC_PROPERTIES` | 10 | |
| housekeeper | `housekeeper` | `SC_QUEUE_KAFKA_HOUSEKEEPER_TOPIC_PROPERTIES` | 10 | |
| housekeeper reprocessing | `housekeeper-reprocessing` | `SC_QUEUE_KAFKA_HOUSEKEEPER_REPROCESSING_TOPIC_PROPERTIES` | 1 | one reprocessing service at a time |
| edge | `edge` | `SC_QUEUE_KAFKA_EDGE_TOPIC_PROPERTIES` | 1 | per-tenant topics are appended |
| edge events | `edge-event` | `SC_QUEUE_KAFKA_EDGE_EVENT_TOPIC_PROPERTIES` | 1 | 30-day retention |
| calculated field | `calculated-field` | `SC_QUEUE_KAFKA_CF_TOPIC_PROPERTIES` | 1 | |

- `SC_QUEUE_PREFIX` prepends a namespace to every topic and consumer group; use
  it when several environments share one Kafka cluster.

### ZooKeeper

- `ZOOKEEPER_ENABLED=true`, `ZOOKEEPER_URL=host1:2181,host2:2181,host3:2181`.
- Owns service discovery, partition assignment and the rule-engine partition
  rebalance pause. Three nodes, one per failure domain.

### SMTP

- User activation, password reset and notification e-mail use the `mail.*` keys.
  The local stack ships Mailpit; production points at a real relay with TLS.

## 5. Configuration matrix

All platform keys share the `SC_` prefix. The ones that differ from a laptop
deployment:

| Variable | Cluster value | Why |
| --- | --- | --- |
| `SC_QUEUE_TYPE` | `kafka` | in-memory only works in one JVM |
| `SC_KAFKA_SERVERS` | `kafka-1:9092,kafka-2:9092,kafka-3:9092` | |
| `SC_QUEUE_KAFKA_REPLICATION_FACTOR` | `3` | |
| `ZOOKEEPER_ENABLED` | `true` | multi-instance discovery |
| `CACHE_TYPE` | `redis` | shared sessions and credentials |
| `REDIS_HOST` / `REDIS_PORT` | service endpoint | |
| `DATABASE_TS_TYPE` | `cassandra` or `sql` | time-series backend |
| `DATABASE_TS_LATEST_TYPE` | `sql` | |
| `CASSANDRA_URL` | `cassandra-1:9042,...` | |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://pg-primary:5432/sconnect` | |
| `SPRING_EVENTS_DATASOURCE_URL` | `jdbc:postgresql://pg-primary:5432/sconnect_events` | |
| `SERVICE_ID` | unique per pod, e.g. `${HOSTNAME}` | response topics, ZooKeeper |
| `SC_SERVICE_TYPE` | `sc-core` when split, else `monolith` | bean gating |
| `INSTALL_DATA_DIR` | path that contains `sql/`, `json/`, `upgrade/` | container core cannot see the module tree |
| `METRICS_ENDPOINTS_EXPOSE` | `info,health,prometheus` | |
| `JAVA_TOOL_OPTIONS` | `-XX:MaxRAMPercentage=75 -XX:InitialRAMPercentage=25 -XX:+ExitOnOutOfMemoryError` | heap follows the container limit |

Heaps in `script/deploy/run.sh` (`core` 1–2 GB, gateways 256–512 MB, workers
256–512 MB) are the single-host baseline. On dedicated hosts use the JVM
percentage form above and size the host around it.

Secrets (database passwords, `JWT_TOKEN_SIGNING_KEY`, TLS keystores, cloud
routing secrets for edge) come from a secret store. They are never committed; the
repository only ships `script/xaccount.example`.

## 6. Bootstrap and deployment order

1. **Infrastructure.** PostgreSQL (both databases), Redis, Kafka, ZooKeeper,
   Cassandra, SMTP. Verify DNS names used by the env files resolve from the
   application network.
2. **Schema and system data.** Run the installer once:
   - produce the data directory (`sql/`, `cassandra/`, `json/`, `upgrade/`),
   - run `com.sconnect.server.SconnectInstallApplication` with
     `--install.data_dir=<dir> --spring.config.name=sconnect --server.port=0`.
   The installer is **not** re-runnable. Later schema changes are applied by core
   itself at startup (`SqlDatabaseUpgradeService` executes
   `upgrade/**/schema_update.sql` from the data directory).
3. **Core.** Start all replicas; wait until `/actuator/health` is `UP` on each.
4. **Gateways.** Start transports. They join ZooKeeper, receive partition
   assignments and begin consuming; no data is served before that.
5. **Workers.** Integration executor and report service (Kafka consumer groups).
6. **Console.** nginx replicas with `CORE_HTTP_HOST` pointing at the core service
   (or an L7 LB in front of core). `/api/ws` must reach a core instance with
   upgrade support.
7. **Edges.** Provision an edge in the console, then start the on-site runtime
   with the printed routing key/secret; the runtime dials `CLOUD_RPC_HOST:7070`.
8. **Verification.** `script/deploy/smoke.sh` against the public endpoint
   (login, telemetry write, alarm, rule chain, edge, integration). Then
   `script/check/*.sh` and `script/test/run.sh api|parity|ui` in CI.

## 7. Kubernetes reference

The directory `script/deploy/kubernetes/` holds only a placeholder README today;
the manifests below are the starting point that matches the current images and
environment contract. Run stateful infrastructure with an operator (CloudNativePG,
Strimzi, K8ssandra) or as managed services; only the application layer is shown.

```yaml
apiVersion: v1
kind: ConfigMap
metadata: { name: sconnect-common, namespace: sconnect }
data:
  SC_QUEUE_TYPE: kafka
  SC_KAFKA_SERVERS: kafka-1:9092,kafka-2:9092,kafka-3:9092
  SC_QUEUE_KAFKA_REPLICATION_FACTOR: "3"
  ZOOKEEPER_ENABLED: "true"
  ZOOKEEPER_URL: zk-1:2181,zk-2:2181,zk-3:2181
  CACHE_TYPE: redis
  REDIS_HOST: redis.sconnect.svc
  DATABASE_TS_TYPE: cassandra
  DATABASE_TS_LATEST_TYPE: sql
  CASSANDRA_URL: cassandra-1:9042,cassandra-2:9042,cassandra-3:9042
  CASSANDRA_KEYSPACE_NAME: sconnect
  CASSANDRA_READ_CONSISTENCY_LEVEL: QUORUM
  CASSANDRA_WRITE_CONSISTENCY_LEVEL: QUORUM
  SPRING_DATASOURCE_URL: jdbc:postgresql://pg-primary:5432/sconnect
  SPRING_EVENTS_DATASOURCE_URL: jdbc:postgresql://pg-primary:5432/sconnect_events
  METRICS_ENDPOINTS_EXPOSE: info,health,prometheus
  INSTALL_DATA_DIR: /app/data
---
apiVersion: apps/v1
kind: Deployment
metadata: { name: core, namespace: sconnect }
spec:
  replicas: 3
  strategy: { type: RollingUpdate, rollingUpdate: { maxUnavailable: 0, maxSurge: 1 } }
  selector: { matchLabels: { app: core } }
  template:
    metadata: { labels: { app: core } }
    spec:
      terminationGracePeriodSeconds: 60
      containers:
        - name: core
          image: sconnect/app:4.4.1
          command: ["java", "-jar", "/app/jars/core.jar"]
          envFrom:
            - configMapRef: { name: sconnect-common }
            - secretRef: { name: sconnect-secrets }
          env:
            - name: SERVICE_ID
              valueFrom: { fieldRef: { fieldPath: metadata.name } }
            - name: SC_SERVICE_TYPE
              value: monolith
            - name: HTTP_BIND_PORT
              value: "8080"
            - name: JAVA_TOOL_OPTIONS
              value: "-XX:MaxRAMPercentage=75 -XX:InitialRAMPercentage=25 -XX:+ExitOnOutOfMemoryError"
          ports:
            - { name: http, containerPort: 8080 }
            - { name: edges-rpc, containerPort: 7070 }
            - { name: integrations-rpc, containerPort: 9090 }
          readinessProbe:
            httpGet: { path: /actuator/health, port: http }
            initialDelaySeconds: 40
            periodSeconds: 10
          livenessProbe:
            httpGet: { path: /actuator/health, port: http }
            initialDelaySeconds: 120
            periodSeconds: 20
          resources:
            requests: { cpu: "2", memory: 6Gi }
            limits: { cpu: "4", memory: 8Gi }
---
apiVersion: v1
kind: Service
metadata: { name: core, namespace: sconnect }
spec:
  selector: { app: core }
  ports:
    - { name: http, port: 8080, targetPort: http }
    - { name: edges-rpc, port: 7070, targetPort: edges-rpc }
    - { name: integrations-rpc, port: 9090, targetPort: integrations-rpc }
---
apiVersion: apps/v1
kind: Deployment
metadata: { name: transport-mqtt, namespace: sconnect }
spec:
  replicas: 3
  selector: { matchLabels: { app: transport-mqtt } }
  template:
    metadata: { labels: { app: transport-mqtt } }
    spec:
      containers:
        - name: transport-mqtt
          image: sconnect/app:4.4.1
          command: ["java", "-jar", "/app/jars/transport-mqtt.jar"]
          envFrom:
            - configMapRef: { name: sconnect-common }
            - secretRef: { name: sconnect-secrets }
          env:
            - name: SERVICE_ID
              valueFrom: { fieldRef: { fieldPath: metadata.name } }
            - name: SC_SERVICE_TYPE
              value: sc-transport
            - name: MQTT_BIND_PORT
              value: "1883"
            - name: HTTP_BIND_PORT
              value: "8080"
          ports:
            - { name: mqtt, containerPort: 1883, protocol: TCP }
            - { name: http, containerPort: 8080 }
          readinessProbe:
            httpGet: { path: /actuator/health, port: http }
            initialDelaySeconds: 30
            periodSeconds: 10
---
apiVersion: v1
kind: Service
metadata:
  name: mqtt
  namespace: sconnect
  annotations:
    service.beta.kubernetes.io/aws-load-balancer-type: nlb
spec:
  type: LoadBalancer
  externalTrafficPolicy: Local
  selector: { app: transport-mqtt }
  ports:
    - { name: mqtt, port: 1883, targetPort: mqtt, protocol: TCP }
```

Notes that matter more than the YAML:

- MQTT, CoAP, LwM2M and SNMP cannot live behind an L7 ingress. Use an L4
  `LoadBalancer`/`NodePort` with `externalTrafficPolicy: Local` and client-IP
  affinity; CoAP/LwM2M need UDP and DTLS session affinity.
- The console is a static bundle plus a proxy; a plain `Deployment` + `Service`
  + `Ingress` is enough, but `/api/ws` needs `proxy-read-timeout` above one hour
  and upgrade headers (the template is
  `script/deploy/image/webconsole.conf.template`).
- `maxUnavailable: 0` on core is deliberate: a core replica being drained must
  finish in-flight rule-engine work before the next one starts.
- Add a `PodDisruptionBudget` (`minAvailable: N-1`) for core and each gateway.
- Do not co-locate Kafka, Cassandra, ZooKeeper and PostgreSQL on one node group
  unless the node has dedicated disks; page cache pressure is what breaks these
  workloads first.

## 8. Scaling rules

- **Core**: stateless for REST; rule-engine work is partitioned through Kafka.
  Scale to the number of `rule-engine` partitions only. Splitting the rule engine
  (`SC_SERVICE_TYPE=sc-rule-engine`) lets API and rule processing scale
  independently; the API-only node then runs as `sc-core`.
- **Gateways**: scale freely per protocol. MQTT/CoAP/LwM2M benefit from more
  instances only when the L4 balancer distributes new connections; existing
  connections do not migrate.
- **Transport partitions**: `transport-api` starts at 10 partitions; keep it at or
  above the total gateway count, or some gateways idle.
- **Workers**: integration executor and report scale as consumer groups; report
  is CPU-bound (rendering) and usually needs vertical scaling before horizontal.
- **Console**: any number of replicas; it is static files plus a proxy.
- **Edge**: exactly one runtime per site (its local database is the source of
  truth while offline). Two runtimes on one site fight over MQTT/CoAP ports and
  the same local database.

## 9. Upgrade and rollback

1. Back up: PostgreSQL base backup + WAL, Cassandra snapshot of `sconnect`, the
   Kafka offsets if you need exact replay, and the config/secret store.
2. Drain one core replica (remove from the LB, wait for health to leave
   `READY`), upgrade gateways first only if the protocol contract did not change;
   otherwise core first.
3. Deploy the new core image. On startup it applies `upgrade/**/schema_update.sql`
   from `INSTALL_DATA_DIR`. Schema changes are additive in the shipped releases;
   verify the migration log before rolling the next replica.
4. Roll through core replicas one by one (`maxUnavailable: 0`).
5. Roll gateways and workers; they reconnect to ZooKeeper and rejoin consumer
   groups.
6. Run `script/deploy/smoke.sh`; keep the previous image tag for rollback.
7. Rollback: redeploy the previous tag. A schema downgrade is not shipped, so a
   rollback that crosses a destructive migration needs the database backup.

## 10. Backup and disaster recovery

| Data | Method | Suggested RPO / RTO |
| --- | --- | --- |
| PostgreSQL | continuous WAL archiving + daily base backup; PITR | 5 min / 1 h |
| Cassandra | daily snapshot + incremental backups; restore per node | 1 h / 4 h |
| Kafka | replication factor 3 covers broker loss; offsets are not a backup | – |
| Redis | rebuildable cache; optional AOF | 0 / 15 min |
| Configuration and secrets | versioned secret store export | on change |
| Edge local database | scheduled logical dump on site | 1 day / 1 h |

A restore drill must start core against the restored database **with the same
`INSTALL_DATA_DIR`** and then run `smoke.sh`; a database alone does not prove the
upgrade scripts and demo data are consistent.

## 11. Observability

- Every process exposes `/actuator/health` and `/actuator/info`; enable
  `prometheus` in `METRICS_ENDPOINTS_EXPOSE` and scrape each pod.
- Logs go to stdout (`logback.xml` per module); ship them with the platform
  collector and keep the correlation identifiers that cross Kafka and gRPC.
- Alert on: core health, Kafka consumer lag per group, Cassandra
  `PendingCompactions`, PostgreSQL replication lag and connection saturation,
  Redis evictions, gateway connection counts, and rule-engine partition
  ownership changes.
- The queue statistics page in the console reads the same Kafka admin data; it is
  a quick check during a rollout.

## 12. Security checklist

- Terminate TLS for the console, the REST API and MQTT(S) at the edge; keep
  plaintext only inside the cluster network.
- Rotate `JWT_TOKEN_SIGNING_KEY` through the secret store; a change invalidates
  sessions, which is expected.
- Keep gRPC ports 7070/9090 private; edge runtimes get a routing key and secret,
  not database credentials.
- Enable Kafka SSL/SASL (`SC_KAFKA_SSL_*`, `SC_QUEUE_KAFKA_CONFLUENT_*`) when the
  cluster is not on a private network.
- Enable Cassandra TLS and credentials (`CASSANDRA_USE_SSL`,
  `CASSANDRA_USE_CREDENTIALS`) for cross-network deployments.
- Put network policies around PostgreSQL, Cassandra, Redis, Kafka and ZooKeeper;
  only core and the workers need them.

## 13. Known limits of this plan

- `script/deploy/kubernetes/` is a placeholder; the manifests above are a
  reference, not yet a tested delivery.
- `productservices` is a placeholder; there is no separate deployment unit.
- The report service stores rendered documents in PostgreSQL; there is no object
  storage adapter in the code today.
- The installer is one-shot. A cluster that was installed by an older release
  must be upgraded through core startup scripts, not by re-running the installer.
- Single-host Compose limits (memory budgets, `restart: "no"`) do not apply to a
  cluster; do not copy those settings into production manifests.
