#!/usr/bin/env bash
# One-time database installation for the core process.
#
# The installer reads <install.data_dir>/sql/*.sql and <install.data_dir>/json,
# and the schema files live in the dao module resources, so the data directory is
# staged under target/ before the installer runs. No files are duplicated in the
# repository.
set -euo pipefail

deploy_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
root="$(cd "$deploy_dir/../.." && pwd)"
core_src="$root/deliverable/core/src"
app_dir="$core_src/application"
stage_dir="$app_dir/target/sc-data"

env_file="${SC_ENV_FILE:-$deploy_dir/env/core.env}"
[[ -f "$env_file" ]] || { echo "missing env file: $env_file"; exit 1; }

echo "[install] staging data directory"
mkdir -p "$stage_dir/sql" "$stage_dir/cassandra"
cp -r "$app_dir/src/main/data/." "$stage_dir/"
cp "$core_src/dao/src/main/resources/sql"/*.sql "$stage_dir/sql/"
# The keyspace and table definitions for the timeseries backend are loaded from
# the data directory as well when DATABASE_TS_TYPE=cassandra.
cp "$core_src/dao/src/main/resources/cassandra"/*.cql "$stage_dir/cassandra/"

echo "[install] resolving runtime classpath"
mvn -o -q -f "$core_src/pom.xml" -pl application dependency:build-classpath \
  -Dmdep.outputFile="$app_dir/target/cp.txt" >/dev/null

# xaccount has to come first: core.env refers to ${INFRA_PG_PASSWORD} and falls back
# to the literal 'postgres' when it is unset, which authenticates against nothing.
# The other deploy scripts source it; this one did not.
set -a
# shellcheck disable=SC1091
. "$root/script/xaccount"
# deploy.env carries the port assignments as D_*; core.env expects them unprefixed,
# and INFRA_PG_PORT in particular is not in xaccount at all — without this the URL
# falls back to 5432 while the container listens on 28150.
# shellcheck disable=SC1091
. "$deploy_dir/deploy.env"
set +a
# deploy.env declares every host-side port twice, one block per instance:
# C_INFRA_* (demo stack, 282xx) and D_INFRA_* (development stack, 281xx).
# core.env refers to the unprefixed names and falls back to the
# container-internal defaults (5432, 9042) when they are absent, so the mapping
# must pick the block that matches the instance being installed. xinfra.sh
# exports SX_PROFILE (containers|dev) before calling this script; a standalone
# run keeps the historical dev mapping.
case "${SX_PROFILE:-dev}" in
  containers) _infra_prefix=C_ ;;
  *)          _infra_prefix=D_ ;;
esac
for _v in $(compgen -v 2>/dev/null | grep "^${_infra_prefix}INFRA_" || true); do
  export "${_v#"$_infra_prefix"}=${!_v}"
done
unset _infra_prefix _v
export INFRA_PG_HOST="${INFRA_PG_HOST:-localhost}"
export INFRA_CASSANDRA_HOST="${INFRA_CASSANDRA_HOST:-127.0.0.1}"
set -a
# shellcheck disable=SC1090
source "$env_file"
set +a

echo "[install] running installer against $SPRING_DATASOURCE_URL"
# The installer is not a server: binding the shared HTTP port would collide with
# a running core container (or a host-run core) that already owns it. Port 0
# keeps Spring's web context but picks a free port.
# The classpath is ~64 KB on Windows (640 jars), past the 32 KB command-line limit,
# so it goes through a JDK argument file instead. Without this the installer dies
# with "Argument list too long" and the database never gets its schema.
cp_args="$app_dir/target/install-cp.args"
# Two Windows-specific details here, both fatal if wrong:
#   - the separator is ';', not ':' — with ':' the drive letter in C://... splits the entry
#   - the classes directory is given in Windows form; pwd returns /d/... under Git Bash
#   - the whole classpath is quoted in the JDK argument file, so a space in any
#     path component stays inside the single -cp argument (java @file splits on
#     whitespace otherwise)
win_target="$(cd "$app_dir/target" && pwd -W 2>/dev/null || pwd)"
# cp.txt is produced by Maven on Windows and always uses ';'. The separator must
# follow that, not the shape of win_target: if pwd -W is unavailable the fallback
# is /d/... (MSYS form), which is still a Windows classpath and still needs ';'.
# Only a genuine POSIX path (not /x/... drive form) uses ':'.
cp_sep=":"
case "$win_target" in
  [A-Za-z]:*|/[A-Za-z]/*) cp_sep=";" ;;
esac
{
  printf -- '-cp\n'
  cp_value="$win_target/classes${cp_sep}$(cat "$app_dir/target/cp.txt")"
  # Java argument files treat backslash as an escape character inside quotes;
  # mvn emits Windows paths with backslashes, so normalize them to forward slashes.
  printf '"%s"\n' "${cp_value//\\//}"
} > "$cp_args"

java "@$cp_args" \
  com.sconnect.server.SconnectInstallApplication \
  "--install.data_dir=$stage_dir" \
  "--server.port=0" \
  "--spring.config.name=sconnect"
