#!/usr/bin/env bash
# S1R-05 clean-install probe core — boots the candidate boot jar against the probe DBs.
# Temporary verification instance: port 28185, SERVICE_ID sc-core-ci-1, -Xmx512m,
# separate RPC ports (17170/19090) so the acceptance chain on 28180 is untouched.
# Secrets composed at runtime from git-ignored script/xaccount; never echoed.
set -euo pipefail
cd "$(dirname "$0")" && cd ../../../../s1r05-build 2>/dev/null || cd /d/lch/desktop/study/computer/ruance/SConnect-D1-worktrees/s1r05-build
unset MSYS_NO_PATHCONV MSYS2_ARG_CONV_EXCL
set -a
. script/xaccount
set +a
export INFRA_PG_HOST=localhost INFRA_PG_PORT=28150
export SPRING_DATASOURCE_URL="jdbc:postgresql://localhost:28150/sconnect_s1r05ci"
export SPRING_DATASOURCE_USERNAME="$INFRA_PG_USER"
export SPRING_DATASOURCE_PASSWORD="$INFRA_PG_PASSWORD"
export SPRING_EVENTS_DATASOURCE_URL="jdbc:postgresql://localhost:28150/sconnect_s1r05ci_events"
export DATABASE_TS_TYPE=cassandra CASSANDRA_URL="localhost:28153" CASSANDRA_KEYSPACE_NAME=sconnect
export SC_QUEUE_TYPE=kafka SC_KAFKA_SERVERS="localhost:28154,localhost:28155,localhost:28156"
export ZOOKEEPER_ENABLED=true ZOOKEEPER_URL="localhost:28152"
export CACHE_TYPE=redis REDIS_HOST=localhost REDIS_PORT=28151
export HTTP_BIND_PORT=28185 SERVICE_ID=sc-core-ci-1 EDGES_RPC_PORT=17170 INTEGRATIONS_RPC_PORT=19090
export HTTP_ENABLED=false MQTT_ENABLED=false COAP_ENABLED=false LWM2M_ENABLED=false SNMP_ENABLED=false COAP_SERVER_ENABLED=false
export METRICS_ENDPOINTS_EXPOSE=info,health
exec java -Xms256m -Xmx512m -jar deliverable/core/src/application/target/sconnect-4.4.1-SNAPSHOT-boot.jar
