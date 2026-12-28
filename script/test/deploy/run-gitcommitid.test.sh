#!/usr/bin/env bash
# S1-007 / D4b unit test: script/deploy/run.sh must pass
# -Dmaven.gitcommitid.skip=true to Maven when the checkout is a linked git
# worktree (the git-commit-id plugin cannot resolve HEAD there and aborts every
# process start), and not pass it for a normal checkout. The
# MAVEN_GITCOMMITID_SKIP=true|false environment override wins either way. mvn
# is stubbed; no Java is executed.
set -uo pipefail
. "$(dirname "${BASH_SOURCE[0]}")/lib.sh"

stub_dir="$(mktemp -d "${TMPDIR:-/tmp}/gitcommitid-stub.XXXXXX")"
scratch="$(mktemp -d "${TMPDIR:-/tmp}/gitcommitid-repo.XXXXXX")"
trap 'rm -rf "$stub_dir" "$scratch"; rm -f "$T_ROOT/script/deploy/pids/"*.pid "$T_ROOT/script/deploy/logs/"core.log' EXIT

printf '#!/usr/bin/env bash\nprintf "%%s\\n" "$*" >> "%s/mvn-args.txt"\n' "$scratch" > "$stub_dir/mvn"
printf '#!/usr/bin/env bash\nexec "$@"\n' > "$stub_dir/nohup"
chmod +x "$stub_dir/mvn" "$stub_dir/nohup"

# a normal (non-worktree) git checkout, with the pieces run.sh needs
normal="$scratch/normal"
mkdir -p "$normal/script/deploy" "$normal/script"
cp -r "$T_ROOT/script/deploy/env" "$normal/script/deploy/env"
cp "$T_ROOT/script/deploy/deploy.env" "$normal/script/deploy/deploy.env"
cp "$T_ROOT/script/deploy/run.sh" "$normal/script/deploy/run.sh"
cp "$T_ROOT/script/xaccount" "$normal/script/xaccount"
# native git.exe cannot resolve MSYS paths with -C; cd (a bash builtin) first
(
  cd "$normal" || exit 1
  git init -q -b main
  git -c user.email=unit-test@example.invalid -c user.name=unit-test add -A
  git -c user.email=unit-test@example.invalid -c user.name=unit-test commit -qm "normal checkout fixture"
)

capture_args() { # <path-to-run.sh> [extra-env KEY=VAL...] → mvn arguments
  rm -f "$scratch/mvn-args.txt" "$T_ROOT/script/deploy/pids/core.pid"
  local target="$1"; shift
  (
    export PATH="$stub_dir:$PATH"
    local kv
    for kv in "$@"; do export "${kv%%=*}"="${kv#*=}"; done
    cd "$scratch" || exit 1
    bash "$target" start core >/dev/null 2>&1
  )
  # the mvn stub is backgrounded; give it a moment to land its capture
  local i
  for i in 1 2 3 4 5 6 7 8 9 10; do
    [ -f "$scratch/mvn-args.txt" ] && break
    sleep 0.2
  done
  cat "$scratch/mvn-args.txt" 2>/dev/null
}

echo "== D4b: linked worktree checkout (this repo) must skip git-commit-id"
wt_args="$(capture_args "$T_ROOT/script/deploy/run.sh")"
t_assert "worktree start passes -Dmaven.gitcommitid.skip=true" \
  t_contains "$wt_args" "-Dmaven.gitcommitid.skip=true"

echo "== D4b: normal checkout must not skip"
normal_args="$(capture_args "$normal/script/deploy/run.sh")"
t_assert "normal checkout starts without the gitcommitid skip flag" \
  t_not_contains "$normal_args" "-Dmaven.gitcommitid.skip=true"

echo "== D4b: MAVEN_GITCOMMITID_SKIP overrides the detection"
forced="$(capture_args "$normal/script/deploy/run.sh" "MAVEN_GITCOMMITID_SKIP=true")"
t_assert "MAVEN_GITCOMMITID_SKIP=true forces the skip flag in a normal repo" \
  t_contains "$forced" "-Dmaven.gitcommitid.skip=true"
off="$(capture_args "$T_ROOT/script/deploy/run.sh" "MAVEN_GITCOMMITID_SKIP=false")"
t_assert "MAVEN_GITCOMMITID_SKIP=false disables the skip flag in a worktree" \
  t_not_contains "$off" "-Dmaven.gitcommitid.skip=true"

t_done
