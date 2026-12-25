#!/usr/bin/env bash
# S1-007 / D3 unit test: script/deploy/install.sh must map the INFRA_* host
# ports of the SELECTED profile (SX_PROFILE, exported by xinfra.sh use_profile),
# not unconditionally the dev block. mvn/java are stubbed and the installer
# environment is captured at the point the real java stub would run.
set -uo pipefail
. "$(dirname "${BASH_SOURCE[0]}")/lib.sh"

stub_dir="$(mktemp -d "${TMPDIR:-/tmp}/install-stub.XXXXXX")"
dump_dir="$(mktemp -d "${TMPDIR:-/tmp}/install-dump.XXXXXX")"
trap 'rm -rf "$stub_dir" "$dump_dir"' EXIT

cat > "$stub_dir/mvn" <<'EOF'
#!/usr/bin/env bash
# stub: satisfy dependency:build-classpath by writing the output file
for arg in "$@"; do
  case "$arg" in
    -Dmdep.outputFile=*)
      out="${arg#-Dmdep.outputFile=}"
      mkdir -p "$(dirname "$out")"
      printf 'stub-dep.jar\n' > "$out"
      ;;
  esac
done
exit 0
EOF
cat > "$stub_dir/java" <<EOF
#!/usr/bin/env bash
# stub: dump the environment the installer would have launched java with
env | LC_ALL=C sort > "$dump_dir/env.txt"
exit 0
EOF
chmod +x "$stub_dir/mvn" "$stub_dir/java"

run_install() { # <SX-profile-or-empty> <dump-name>
  local profile="$1" name="$2"
  (
    export PATH="$stub_dir:$PATH"
    if [ -n "$profile" ]; then export SX_PROFILE="$profile"; fi
    cd "$T_ROOT" || exit 1
    SC_ENV_FILE="$T_ROOT/script/deploy/env/core.env" \
      bash script/deploy/install.sh >/dev/null 2>&1
  )
  mv "$dump_dir/env.txt" "$dump_dir/$name.txt"
}

echo "== D3: containers profile (demo stack) must target 28250"
run_install "containers" "containers"
t_assert "INFRA_PG_PORT mapped to the containers block (28250)" \
  grep -q '^INFRA_PG_PORT=28250$' "$dump_dir/containers.txt"
t_assert "SPRING_DATASOURCE_URL points at localhost:28250" \
  grep -q '^SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:28250/' "$dump_dir/containers.txt"
t_assert "INFRA_CASSANDRA_PORT mapped to the containers block (28253)" \
  grep -q '^INFRA_CASSANDRA_PORT=28253$' "$dump_dir/containers.txt"

echo "== D3: dev profile must keep the dev block (28150)"
run_install "dev" "dev"
t_assert "INFRA_PG_PORT mapped to the dev block (28150)" \
  grep -q '^INFRA_PG_PORT=28150$' "$dump_dir/dev.txt"
t_assert "SPRING_DATASOURCE_URL points at localhost:28150" \
  grep -q '^SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:28150/' "$dump_dir/dev.txt"

echo "== D3: standalone run (no SX_PROFILE) keeps the historical dev mapping"
run_install "" "default"
t_assert "INFRA_PG_PORT defaults to the dev block (28150)" \
  grep -q '^INFRA_PG_PORT=28150$' "$dump_dir/default.txt"

t_done
