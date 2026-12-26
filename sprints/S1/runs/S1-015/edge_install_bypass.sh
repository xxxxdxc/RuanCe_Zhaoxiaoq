#!/usr/bin/env bash
# S1-015 bypass step 2: stage an edge install data dir and run ScEdgeInstallApplication.
# The repo ships no edge data directory; the shared installer reads system JSON
# (widget bundles / edge templates) from <data_dir>/json, which exists only under
# core's data dir, and the edge schema SQL from <data_dir>/sql (edge dao). So the
# stage = core data dir + edge dao sql/cql layered on top. Fresh-install path only
# touches the target edge database; the main sconnect DB is not read or written.
# Usage: bash edge_install_bypass.sh <pg_port> <pg_db>
set -euo pipefail
PORT="${1:?port}"
DB="${2:?db}"
CAND="D:/lch/desktop/study/computer/ruance/SConnect-D1-worktrees/s1015-candidate-src"
cd "$CAND"
export JAVA_HOME='D:\Circumstance\java'
EDGE_APP=deliverable/edgeruntime/src/application
EDGE_DAO=deliverable/edgeruntime/src/dao/src/main/resources
CORE_DATA=deliverable/core/src/application/src/main/data
STAGE="$EDGE_APP/target/sc-data-edge"

rm -rf "$STAGE"
mkdir -p "$STAGE/sql" "$STAGE/cassandra"
cp "$EDGE_DAO/sql/"*.sql "$STAGE/sql/"
cp "$EDGE_DAO/cassandra/"*.cql "$STAGE/cassandra/"
cp -r "$CORE_DATA/." "$STAGE/"
echo "[stage] sql=$(ls "$STAGE/sql" | wc -l) files, json dirs: $(ls "$STAGE/json" 2>/dev/null | tr '\n' ' ')"

win_target="$(cd "$EDGE_APP/target" && pwd -W)"
cp_value="${win_target}/classes;$(cat "$EDGE_APP/target/cp.txt")"
cp_value="${cp_value//\\//}"
stage_win="$(cd "$STAGE" && pwd -W)"
{
  printf -- '-cp\n'
  printf '"%s"\n' "$cp_value"
} > "$EDGE_APP/target/edge-install-cp.args"

env_file="script/deploy/.generated/env/edge.env"
pg_user="$(grep -E '^SPRING_DATASOURCE_USERNAME=' "$env_file" | head -1 | cut -d= -f2-)"
pg_pass="$(grep -E '^SPRING_DATASOURCE_PASSWORD=' "$env_file" | head -1 | cut -d= -f2-)"
echo "[bypass] pg_user=$pg_user passlen=${#pg_pass} stage=$stage_win"

java "@$EDGE_APP/target/edge-install-cp.args" \
  com.sconnect.server.ScEdgeInstallApplication \
  --server.port=0 \
  --install.data_dir="$stage_win" \
  --spring.datasource.url="jdbc:postgresql://localhost:${PORT}/${DB}" \
  --spring.datasource.username="$pg_user" \
  --spring.datasource.password="$pg_pass"
echo "[bypass] installer exit=$?"
