#!/usr/bin/env bash
# S1-007 / D1 unit test: `xcontainers.sh build` must EXECUTE `docker build` for
# the app image with `--build-arg JRE_IMAGE` (deploy.env pins
# eclipse-temurin:25-jre; the Dockerfile default is 21-jre), instead of only
# printing the build command inside a log message. Docker is mocked, no daemon
# needed.
set -uo pipefail
. "$(dirname "${BASH_SOURCE[0]}")/lib.sh"

# the extracted prefix keeps its relative `. _deploy-common.sh` source, so it
# must sit in the same directory as the real script to be sourceable
head_file="$T_ROOT/script/.xcontainers-head.$$.sh"
dist="$T_ROOT/deliverable/webconsole/src/apps/console/dist"
calls="$(mktemp "${TMPDIR:-/tmp}/xcontainers-docker.XXXXXX")"
# do_build takes its webconsole path when the dist directory exists; create it
# for the scenario but never delete a dist that was already there (a real
# build artifact from 'pnpm run build:sconnect')
if [ -d "$dist" ]; then
  dist_created_here=0
else
  mkdir -p "$dist"
  dist_created_here=1
fi
cleanup() {
  rm -rf "$head_file" "$calls"
  [ "$dist_created_here" = 1 ] && rm -rf "$dist"
  return 0
}
trap cleanup EXIT

t_extract_head "$T_ROOT/script/xcontainers.sh" > "$head_file"
mkdir -p "$dist"   # fake prebuilt dist: do_build takes the direct webconsole path

run_build() { # <JRE_IMAGE-value> <outfile>
  local jre="$1" out="$2"
  : > "$out"
  (
    set --                   # the script prefix parses "$@" as subcommand options
    export JRE_IMAGE="$jre"
    docker() { printf '%s\n' "$*" >> "$out"; }
    log() { printf '[test] %s\n' "$*"; }
    # shellcheck disable=SC1090
    . "$head_file"          # runs load_config + use_profile containers
    jars_ready() { return 0; }
    do_build
  ) >/dev/null 2>&1
}

echo "== D1: app image build (JRE_IMAGE default 25-jre)"
run_build "eclipse-temurin:25-jre" "$calls"
t_assert "docker build for the app image is executed (not swallowed by log)" \
  grep -q "build .*app.Dockerfile" "$calls"
t_assert "app image build passes --build-arg JRE_IMAGE=eclipse-temurin:25-jre" \
  grep -q -- "--build-arg JRE_IMAGE=eclipse-temurin:25-jre" "$calls"
t_assert "app image build targets the committed Dockerfile and app image tag" \
  grep -q -- "-f .*script/deploy/image/app.Dockerfile -t sconnect/app:local" "$calls"
t_assert "webconsole image build is executed when dist exists" \
  grep -q -- "-t sconnect/webconsole:local" "$calls"

echo "== D1: JRE_IMAGE is passed through, not hardcoded"
run_build "example.test/jre:999" "$calls"
t_assert "a custom JRE_IMAGE reaches the app image build as build-arg" \
  grep -q -- "--build-arg JRE_IMAGE=example.test/jre:999" "$calls"

t_done
