#!/usr/bin/env bash
# SConnect — infrastructure layer: check, start, stop, initialise.
#
#   bash script/xinfra.sh [--profile=containers|dev] check
#   bash script/xinfra.sh [--profile=dev] up
#   bash script/xinfra.sh [--profile=dev] status | logs [service] | down
#   bash script/xinfra.sh [--profile=dev] reset [--up] [--seed]
#   bash script/xinfra.sh [--profile=dev] seed
#
# Two independent stacks exist, one per instance, sharing nothing:
#
#   containers  282xx  project sconnect       used by xcontainers.sh
#   dev         292xx  project sconnect_dev   used by xdev.sh
#
# That is what lets the demo instance and the development instance run at the
# same time: own containers, own volumes, own network, own ports.

SX_TAG=xinfra
# shellcheck source=_deploy-common.sh
. "$(dirname "${BASH_SOURCE[0]}")/_deploy-common.sh"

PROFILE=containers
args=()
for arg in "$@"; do
  case "$arg" in
    --profile=*) PROFILE="${arg#*=}" ;;
    *)           args+=("$arg") ;;
  esac
done
cmd="${args[0]:-}"
if [ ${#args[@]} -gt 0 ]; then set -- "${args[@]:1}"; else set --; fi

load_config
use_profile "$PROFILE"

# The stack used to run under the compose project name `sconnect-stack`. Its
# containers own the same host ports, so they have to go before this one starts.
# Volumes are removed too: the demo data is rebuilt by `xinfra.sh seed`.
adopt_legacy_stack() {
  local legacy=sconnect-stack containers volumes networks
  containers="$(docker ps -aq --filter "label=com.docker.compose.project=$legacy")"
  volumes="$(docker volume ls -q --filter "label=com.docker.compose.project=$legacy")"
  networks="$(docker network ls -q --filter "label=com.docker.compose.project=$legacy")"
  if [ -z "$containers$volumes$networks" ]; then
    log "no legacy '$legacy' project found"
    return 0
  fi
  warn "removing legacy project '$legacy' (containers + volumes + network)"
  [ -n "$containers" ] && docker rm -f $containers >/dev/null || true
  [ -n "$volumes" ] && docker volume rm $volumes >/dev/null || true
  [ -n "$networks" ] && docker network rm $networks >/dev/null || true
  log "legacy project removed; demo data will be rebuilt by 'bash script/xinfra.sh seed'"
}

do_check() {
  require_docker
  log "profile:         $SX_PROFILE"
  log "compose project: $COMPOSE_PROJECT_NAME"
  log "network:         $INFRA_NETWORK"

  local image missing=0
  for image in postgres:16-alpine redis:7-alpine zookeeper:3.9 cassandra:4.1 \
               apache/kafka:3.9.0 axllent/mailpit:v1.20; do
    if docker image inspect "$image" >/dev/null 2>&1; then
      log "image ok:        $image"
    else
      warn "image missing (pulled by 'up'): $image"
      missing=1
    fi
  done

  local var port
  for var in INFRA_PG_PORT INFRA_REDIS_PORT INFRA_ZOOKEEPER_PORT INFRA_CASSANDRA_PORT \
             INFRA_KAFKA1_PORT INFRA_KAFKA2_PORT INFRA_KAFKA3_PORT; do
    port="$(eval "printf '%s' \"\${$var}\"")"
    [ -n "$port" ] || continue
    if port_open "$port" && ! docker ps --format '{{.Ports}}' | grep -q ":$port->"; then
      warn "host port $port ($var) is already in use by another process"
    fi
  done

  legacy_stack_note
  if infra_running; then log "state:           running"; else log "state:           stopped"; fi
  [ "$missing" = 0 ] || warn "one-time network access is needed to pull the missing images"
}

do_up() {
  local adopt=0 arg
  for arg in "$@"; do
    case "$arg" in
      --adopt-legacy) adopt=1 ;;
      *) die "unknown option: $arg" ;;
    esac
  done
  if [ "$adopt" = 1 ]; then
    adopt_legacy_stack
  fi
  do_check
  log "starting infrastructure"
  compose_infra up -d --wait --wait-timeout 300
  compose_infra ps --format 'table {{.Service}}\t{{.Status}}\t{{.Ports}}'
  wait_infra_healthy 120 2 && log "infrastructure is healthy" || warn "not all services report healthy yet"
  log "host endpoints: postgres :$INFRA_PG_PORT, redis :$INFRA_REDIS_PORT, zookeeper :$INFRA_ZOOKEEPER_PORT,"
  log "                cassandra :$INFRA_CASSANDRA_PORT, kafka :$INFRA_KAFKA1_PORT/:$INFRA_KAFKA2_PORT/:$INFRA_KAFKA3_PORT"
  log "                mailpit :$INFRA_MAILPIT_UI_PORT"
}

do_status() {
  load_config
  compose_infra ps --format 'table {{.Service}}\t{{.Status}}\t{{.Ports}}'
  if infra_healthy; then log "infrastructure ($SX_PROFILE): healthy"
  elif infra_running; then log "infrastructure ($SX_PROFILE): starting or unhealthy"
  else log "infrastructure ($SX_PROFILE): not running"; fi
  log "application mode: $(current_mode || echo none)"
}

do_logs() {
  load_config
  compose_infra logs -f --tail=50 "$@"
}

do_down() {
  load_config
  log "stopping infrastructure (volumes kept)"
  # No --remove-orphans: application containers share the compose project and
  # would be removed with it.
  compose_infra down
  clear_mode containers
  clear_mode dev
}

do_reset() {
  local recreate=0 seed=0 arg
  for arg in "$@"; do
    case "$arg" in
      --up)   recreate=1 ;;
      --seed) seed=1 ;;
      *) die "unknown option: $arg" ;;
    esac
  done
  load_config
  warn "deleting data volumes — the database will be empty"
  compose_infra down -v --remove-orphans
  clear_mode containers
  clear_mode dev
  if [ "$recreate" = 1 ]; then
    do_up
    [ "$seed" = 1 ] && do_seed
  else
    log "next: bash script/xinfra.sh up  &&  bash script/xinfra.sh seed"
  fi
}

# The schema SQL is idempotent (every statement is CREATE ... IF NOT EXISTS), but
# SconnectInstallService is not: a second run aborts on `Admin settings with such
# name already exists`, leaving the database half set up. So the guard is here —
# install only into an empty database.
#
# It is also the loader of the demo data under data/json, which is how a wiped
# database gets its demonstration content back.
database_initialised() {
  local container out
  container="$(infra_container postgres)"
  out="$(docker exec "$container" psql -U "$INFRA_PG_USER" -d "$INFRA_PG_DB" -tAc \
    "select case when to_regclass('public.admin_settings') is null then 'empty'
                 else (select count(*)::text from admin_settings) end" 2>/dev/null || true)"
  case "$out" in
    ''|empty|0) return 1 ;;
    *) return 0 ;;
  esac
}

# Same guard, same non-idempotence, for the edge runtime's own database: its
# schema is installed by script/deploy/install-edge.sh (ScEdgeInstallApplication),
# and the edge queries the `queue` table at startup, so a fresh environment must
# not start the edge container before this reports installed (S1-015: the edge
# database stayed at 0 tables because nothing in the chain ever ran the edge
# installer). Guarded on the `queue` table, which only the edge schema defines
# in that database.
edge_database_initialised() {
  local container out
  container="$(infra_container postgres)"
  out="$(docker exec "$container" psql -U "$INFRA_PG_USER" -d sconnect_edge -tAc \
    "select case when to_regclass('public.queue') is null then 'empty' else 'ready' end" 2>/dev/null || true)"
  [ "$out" = "ready" ]
}

do_seed() {
  require_infra
  local app_dir="$SX_ROOT/deliverable/core/src/application"

  # Core and edge databases are guarded independently: a core database that is
  # already installed must not block the edge schema from being installed (the
  # live S1-015 situation — core seeded, edge schema never installed).
  if database_initialised; then
    log "database of $SX_PROFILE already contains an installation — nothing to do"
  else
    if [ ! -d "$app_dir/target/classes" ]; then
      log "core is not compiled yet — building it first (this takes a few minutes)"
      bash "$SX_ROOT/deliverable/core/script/build.sh"
    fi
    log "running installer (schema + system data) against localhost:$INFRA_PG_PORT"
    SC_ENV_FILE="$SX_ENV_DIR/core.env" bash "$SX_DEPLOY/install.sh"
  fi

  # The edge schema rides the same seed: the edge queries its `queue` table at
  # startup, so seeding only the core database still crash-loops the edge
  # container on a fresh environment (S1-015).
  local edge_app_dir="$SX_ROOT/deliverable/edgeruntime/src/application"
  if edge_database_initialised; then
    log "edge database sconnect_edge already contains its schema — nothing to do"
  else
    if [ ! -d "$edge_app_dir/target/classes" ]; then
      log "edgeruntime is not compiled yet — building it first (this takes a few minutes)"
      bash "$SX_ROOT/deliverable/edgeruntime/src/build.sh"
    fi
    log "running edge installer (schema + system data) against localhost:$INFRA_PG_PORT/sconnect_edge"
    SC_ENV_FILE="$SX_ENV_DIR/edge.env" bash "$SX_DEPLOY/install-edge.sh"
  fi

  log "next: the administrator account and the demo content are created by the"
  log "      application layer once core is up (xcontainers.sh up --seed)"
}

case "$cmd" in
  check)  do_check ;;
  up)     do_up "$@" ;;
  status) do_status ;;
  logs)   do_logs "$@" ;;
  down)   do_down ;;
  reset)  do_reset "$@" ;;
  seed)   do_seed ;;
  ""|-h|--help) print_layers ;;
  *) die "unknown command: $cmd" ;;
esac
