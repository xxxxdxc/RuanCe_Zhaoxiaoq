#!/usr/bin/env bash
# S1-007 / D4a unit test: xcontainers.sh generate_env() must not emit
# environment keys that the compose env_file parser rejects (Windows exports
# keys like COMMONPROGRAMFILES(X86)), while keeping the rendered application
# configuration intact. The decisive check runs the real `docker compose
# config` against the generated env files.
set -uo pipefail
. "$(dirname "${BASH_SOURCE[0]}")/lib.sh"

# the extracted prefix keeps its relative `. _deploy-common.sh` source, so it
# must sit in the same directory as the real script to be sourceable
head_file="$T_ROOT/script/.xcontainers-head.$$.sh"
child="$(mktemp "${TMPDIR:-/tmp}/generate-env-child.XXXXXX")"
gen_dir="$T_ROOT/script/deploy/.generated/env"
cleanup() { rm -rf "$head_file" "$child"; }
trap cleanup EXIT

t_extract_head "$T_ROOT/script/xcontainers.sh" > "$head_file"
cat > "$child" <<EOF
#!/usr/bin/env bash
set -euo pipefail
# shellcheck disable=SC1090
. "$head_file"     # load_config + use_profile containers
generate_env
EOF

# start from a clean generated directory
mkdir -p "$gen_dir"
rm -f "$gen_dir"/*.env

# relaunch with Windows-style poisoned keys in the environment (env(1) accepts
# key names bash's export would reject)
env "COMMONPROGRAMFILES(X86)=C:\\Program Files (x86)\\Common Files" \
    "PROGRAMFILES=C:\\Program Files" \
    bash "$child" >/dev/null 2>&1
child_rc=$?

echo "== D4a: generated env files only contain valid POSIX keys"
t_assert "generate_env rendered all 10 service env files" \
  test "$(ls "$gen_dir"/*.env 2>/dev/null | wc -l)" -eq 10
# every line must be KEY=VALUE with KEY a POSIX identifier ([A-Za-z_][A-Za-z0-9_]*);
# compose rejects anything else in an env_file
invalid_keys="$(awk -F= '
  !/=/                 { print FILENAME ": no KEY=VALUE: " $0; bad=1 }
   /=/ && $1 !~ /^[A-Za-z_][A-Za-z0-9_]*$/ { print FILENAME ": invalid key: " $1; bad=1 }
  END { exit (bad ? 1 : 0) }' "$gen_dir"/*.env 2>/dev/null)"
t_assert "no generated line has an invalid env key" test -z "$invalid_keys"
t_assert "the poisoned Windows key did not leak into the rendered files" \
  bash -c "! grep -rqF 'COMMONPROGRAMFILES(X86)' '$gen_dir'"

echo "== D4a: rendered configuration stays intact"
t_assert "core.env still renders the container-internal postgres port" \
  grep -q '^INFRA_PG_PORT=5432$' "$gen_dir/core.env"
t_assert "core.env still renders the in-stack datasource URL" \
  grep -q '^SPRING_DATASOURCE_URL=jdbc:postgresql://postgres:5432/sconnect$' "$gen_dir/core.env"
t_assert "core.env still carries the credentials from script/xaccount" \
  grep -q '^INFRA_PG_PASSWORD=' "$gen_dir/core.env"

echo "== D4a: docker compose parses every generated env_file"
# relative paths from the repo root: native docker.exe cannot translate MSYS
# absolute paths (the D:\d\... mangling)
compose_err="$(cd "$T_ROOT" && docker compose --project-directory script/deploy \
  -f script/deploy/app.yml config --quiet 2>&1 >/dev/null)"
compose_rc=$?
if [ -n "$compose_err" ]; then
  printf '%s\n' "$compose_err" | tail -5
fi
t_assert "docker compose config accepts the generated env files" test "$compose_rc" -eq 0

t_done
