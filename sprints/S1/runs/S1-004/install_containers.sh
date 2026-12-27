#!/usr/bin/env bash
# S1-004 run 8 — schema installer for the CONTAINERS profile (28250).
#
# Why this exists: script/deploy/install.sh unconditionally maps D_INFRA_*
# (development block, 281xx) into the installer environment, so
# `xinfra.sh --profile=containers seed` targets the wrong database port and
# fails with "Connection to localhost:28150 refused" when the dev PG is down.
# That mapping choice belongs to the repo, so this wrapper is an ops-side
# workaround with the C_INFRA_* mapping; NO repository file is modified.
# Defect details are reported to the SM for a Developer fix task.
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "$0")/../../../.." && pwd)"

deploy_dir="$REPO_ROOT/script/deploy"
root="$REPO_ROOT"
core_src="$root/deliverable/core/src"
app_dir="$core_src/application"
stage_dir="$app_dir/target/sc-data"

env_file="$deploy_dir/env/core.env"
[[ -f "$env_file" ]] || { echo "missing env file: $env_file"; exit 1; }

echo "[install] staging data directory"
mkdir -p "$stage_dir/sql" "$stage_dir/cassandra"
cp -r "$app_dir/src/main/data/." "$stage_dir/"
cp "$core_src/dao/src/main/resources/sql"/*.sql "$stage_dir/sql/"
cp "$core_src/dao/src/main/resources/cassandra"/*.cql "$stage_dir/cassandra/"

echo "[install] resolving runtime classpath"
mvn -o -q -f "$core_src/pom.xml" -pl application dependency:build-classpath \
  -Dmdep.outputFile="$app_dir/target/cp.txt" >/dev/null

# --- environment (same order as install.sh, C_ block instead of D_) ---------
set -a
# shellcheck disable=SC1091
. "$root/script/xaccount"
# shellcheck disable=SC1091
. "$deploy_dir/deploy.env"
set +a
for _v in $(compgen -v 2>/dev/null | grep '^C_INFRA_' || true); do
  export "${_v#C_}=${!_v}"
done
export INFRA_PG_HOST="localhost"
export INFRA_CASSANDRA_HOST="127.0.0.1"
set -a
# shellcheck disable=SC1090
source "$env_file"
set +a

echo "[install] running installer against $SPRING_DATASOURCE_URL"

cp_args="$app_dir/target/install-cp.args"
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

java "@$cp_args" \
  com.sconnect.server.SconnectInstallApplication \
  "--install.data_dir=$stage_dir" \
  "--server.port=0" \
  "--spring.config.name=sconnect"

echo "[install] done"
