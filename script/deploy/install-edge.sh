#!/usr/bin/env bash
# One-time database installation for the edge runtime process (sconnect_edge).
#
# The edge runtime owns its own database. `sconnect_edge` is created empty by
# script/deploy/init/postgres-events.sql on the first postgres volume
# initialisation, and its schema must be installed before the edge container
# starts: the candidate edge queries the `queue` table at startup and
# crash-loops on a fresh environment otherwise (S1-015). ScEdgeInstallApplication
# always existed for this, but no deployment script ever invoked it; this script
# is the missing chain step, wired into `script/xinfra.sh seed` which both the
# demo (xcontainers.sh up --seed) and the development (xdev.sh up --seed) flows
# funnel through.
#
# The shared installer reads system JSON from <install.data_dir>/json — which
# exists only under core's data dir — and the edge schema SQL/CQL from the edge
# dao resources. So the stage layers the edge dao schema files on top of a copy
# of core's data dir, the exact recipe DevOps validated by hand in S1-015
# (sprints/S1/runs/S1-015/edge_install_bypass.sh). A fresh install only touches
# the sconnect_edge database; the main sconnect database is not read or written
# (verified in S1-015, logs/edge-install.out: 95 tables land, incl. queue).
#
# Unlike the hand-run bypass, no datasource overrides are passed on the command
# line: env/edge.env resolves SPRING_DATASOURCE_URL through the same INFRA_*
# variables install.sh maps for core.env, so the installer reaches the
# published host port of the stack it seeds. ScEdgeInstallApplication defaults
# its spring config name to sc-edge, so none is passed either.
#
# Standalone use (outside xinfra.sh seed): set SX_PROFILE=containers|dev to
# pick the port block; unset it defaults to dev (D_), matching install.sh's
# semantics. Run this only against an empty sconnect_edge database — the
# installer is not idempotent (see the guard comment in script/xinfra.sh); the
# seed flow guards the call with edge_database_initialised.
set -euo pipefail

deploy_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
root="$(cd "$deploy_dir/../.." && pwd)"
edge_src="$root/deliverable/edgeruntime/src"
app_dir="$edge_src/application"
core_src="$root/deliverable/core/src"
stage_dir="$app_dir/target/sc-data-edge"

env_file="${SC_ENV_FILE:-$deploy_dir/env/edge.env}"
[[ -f "$env_file" ]] || { echo "missing env file: $env_file"; exit 1; }

echo "[install-edge] staging data directory (edge dao schema over core data)"
rm -rf "$stage_dir"
mkdir -p "$stage_dir/sql" "$stage_dir/cassandra"
cp "$edge_src/dao/src/main/resources/sql"/*.sql "$stage_dir/sql/"
cp "$edge_src/dao/src/main/resources/cassandra"/*.cql "$stage_dir/cassandra/"
cp -r "$core_src/application/src/main/data/." "$stage_dir/"

echo "[install-edge] resolving runtime classpath"
mvn -o -q -f "$edge_src/pom.xml" -pl application dependency:build-classpath \
  -Dmdep.outputFile="$app_dir/target/cp.txt" >/dev/null

# xaccount has to come first, same as install.sh: core.env and edge.env refer
# to ${INFRA_PG_PASSWORD} and fall back to the literal 'postgres' when it is
# unset, which authenticates against nothing.
set -a
# shellcheck disable=SC1091
. "$root/script/xaccount"
# deploy.env carries the port assignments as D_* (dev) and C_* (containers).
# install.sh copies the D_ block across unconditionally — defect D3 of S1-004
# run 8, fixed on the S1-007 branch by choosing the prefix from SX_PROFILE.
# This script is new code: it picks the prefix the same way from the start, so
# seeding the demo stack reaches the published demo port, not the dev one.
# shellcheck disable=SC1091
. "$deploy_dir/deploy.env"
set +a
_prefix=D_
case "${SX_PROFILE:-}" in
  containers) _prefix=C_ ;;
esac
for _v in $(compgen -v 2>/dev/null | grep "^${_prefix}INFRA_" || true); do
  export "${_v#${_prefix}}=${!_v}"
done
export INFRA_PG_HOST="${INFRA_PG_HOST:-localhost}"
export INFRA_CASSANDRA_HOST="${INFRA_CASSANDRA_HOST:-127.0.0.1}"
set -a
# shellcheck disable=SC1090
. "$env_file"
set +a

echo "[install-edge] running edge installer against $SPRING_DATASOURCE_URL"
# Same Windows-specific handling as install.sh: the classpath is far past the
# 32 KB command-line limit, so it goes through a JDK argument file; the
# separator is ';' (mvn emits Windows classpaths), the classes dir is in
# Windows form, and the whole classpath is quoted so spaces stay inside one
# argument. Backslashes are normalized because Java argument files treat them
# as escape characters.
cp_args="$app_dir/target/edge-install-cp.args"
win_target="$(cd "$app_dir/target" && pwd -W 2>/dev/null || pwd)"
cp_sep=":"
case "$win_target" in
  [A-Za-z]:*|/[A-Za-z]/*) cp_sep=";" ;;
esac
{
  printf -- '-cp\n'
  cp_value="$win_target/classes${cp_sep}$(cat "$app_dir/target/cp.txt")"
  printf '"%s"\n' "${cp_value//\\//}"
} > "$cp_args"

# The installer is not a server: --server.port=0 keeps Spring's web context on
# a free port, so it cannot collide with a running edge container.
java "@$cp_args" \
  com.sconnect.server.ScEdgeInstallApplication \
  "--install.data_dir=$stage_dir" \
  "--server.port=0"
