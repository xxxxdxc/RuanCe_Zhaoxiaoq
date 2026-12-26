#!/usr/bin/env bash
# S1-012 RED freeze test (QA, t_0c747587): the four module build.sh scripts
# (deliverable/{core,connectivity,webconsole,edgeruntime}/script/build.sh)
# must pass -Dmaven.gitcommitid.skip=true to Maven when invoked inside a
# linked git worktree (the git-commit-id plugin cannot resolve HEAD there and
# aborts the build with "Could not get HEAD Ref"), and must pass no skip flag
# in a normal checkout. The MAVEN_GITCOMMITID_SKIP=true|false environment
# override wins either way. Semantics frozen from the S1-011 architecture
# decision (t_f008ffce comment_id 17), identical to S1-007's
# gitcommitid_skip_args() (feat/s1-007-deploy-chain-fixes @2c9b40a,
# script/deploy/run.sh:62; read-only style reference: the same directory's
# run-gitcommitid.test.sh).
#
# Self-contained on purpose: script/test/deploy/lib.sh does NOT exist on the
# S1-012 baseline 185efeda (it lands with the unmerged S1-007 branch), so the
# assertion helpers are inlined and this file must never source unmerged
# branch code. mvn is stubbed; no Java is executed.
#
# S1-012-r2 revision (QA, t_b99a1fac S1-016): the only change versus the
# frozen 7bfd45e6 version is inside capture(): the mvn stub dir added to
# PATH is converted with `cygpath -u` when cygpath exists, because MSYS bash
# PATH lookup silently skips Windows-style items (C:/..., produced by the
# `cygpath -m` tmp conversion above), which bypassed the stub on Windows
# (defect reported by Developer in S1-013 run-1 §5 and independently
# reproduced by QA; see sprints/S1/runs/S1-016/logs/S1-012-recheck.md).
# No assertion, fixture, or semantics change; non-MSYS platforms keep the
# original single-line export.
#
# Usage:
#   script/test/deploy/build-gitcommitid.test.sh          # run assertions
#   script/test/deploy/build-gitcommitid.test.sh --list   # print assertion IDs only
set -uo pipefail

if [ "${1:-}" = "--list" ]; then
  cat <<'IDS'
core build.sh passes -Dmaven.gitcommitid.skip=true to mvn in a linked worktree
edgeruntime build.sh passes -Dmaven.gitcommitid.skip=true to mvn in a linked worktree
connectivity build.sh passes -Dmaven.gitcommitid.skip=true to mvn in a linked worktree
webconsole build.sh passes -Dmaven.gitcommitid.skip=true to mvn in a linked worktree
core build.sh passes no gitcommitid skip flag in a normal checkout
MAVEN_GITCOMMITID_SKIP=false in a linked worktree removes the skip flag (core)
MAVEN_GITCOMMITID_SKIP=true in a normal checkout forces the skip flag (core)
IDS
  exit 0
fi

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../.." && pwd)"

tmp_raw="$(mktemp -d "${TMPDIR:-/tmp}/s1-012-gitcommitid.XXXXXX")"
# native git.exe cannot resolve MSYS /tmp paths; convert once when available
if command -v cygpath >/dev/null 2>&1; then
  tmp="$(cygpath -m "$tmp_raw")"
else
  tmp="$tmp_raw"
fi
trap 'rm -rf "$tmp_raw"' EXIT

stub_dir="$tmp/stub"
scratch="$tmp/fixture"
mkdir -p "$stub_dir"

# mvn stub: record argv, never touch Java/Maven
printf '#!/bin/sh\nprintf "%%s\\n" "$*" >> "%s/mvn-args.txt"\n' "$tmp" > "$stub_dir/mvn"
chmod +x "$stub_dir/mvn"

# --- fixture: normal repo with the four real build.sh copies + pom markers
mkdir -p "$scratch"
cd "$scratch" || exit 2
git init -q -b main
git config user.email s1-012-unit-test@example.invalid
git config user.name s1-012-unit-test
for m in core connectivity edgeruntime; do
  mkdir -p "deliverable/$m/script" "deliverable/$m/src"
  cp "$repo_root/deliverable/$m/script/build.sh" "deliverable/$m/script/build.sh"
  : > "deliverable/$m/src/pom.xml"
done
mkdir -p deliverable/webconsole/script
cp "$repo_root/deliverable/webconsole/script/build.sh" deliverable/webconsole/script/build.sh
: > deliverable/webconsole/pom.xml
git add -A
git commit -qm "fixture: normal checkout with the four module build.sh copies"

# --- linked worktree of the same fixture repo
git worktree add -q "$tmp/linked" -b linked-wt || exit 2

# fixture guard: linked must be a real linked worktree (git-dir != common-dir);
# a guard failure is an environment fault, not a RED assertion.
guard="$( cd "$tmp/linked" || exit 2
  gd="$(git rev-parse --path-format=absolute --git-dir)"
  gcd="$(git rev-parse --path-format=absolute --git-common-dir)"
  if [ "$gd" != "$gcd" ]; then echo ok; else echo bad; fi )"
if [ "$guard" != ok ]; then
  echo "fixture guard failed: linked worktree detection unusable (git-dir == git-common-dir)"
  exit 2
fi

pass=0
fail=0
t_assert() { # <desc> <ok|FAIL>
  if [ "$2" = ok ]; then
    echo "  ok   $1"
    pass=$((pass+1))
  else
    echo "  FAIL $1"
    fail=$((fail+1))
  fi
}

capture() { # <build.sh-path> [KEY=VAL...] -> recorded mvn argv
  rm -f "$tmp/mvn-args.txt"
  local target="$1"
  shift
  local kv
  (
    # r2: PATH items must be MSYS-style to resolve under MSYS bash PATH
    # lookup; cygpath -m output (C:/...) is silently skipped on Windows.
    if command -v cygpath >/dev/null 2>&1; then
      export PATH="$(cygpath -u "$stub_dir"):$PATH"
    else
      export PATH="$stub_dir:$PATH"
    fi
    for kv in "$@"; do export "${kv%%=*}"="${kv#*=}"; done
    cd /
    # build.sh self-locates via BASH_SOURCE; the neutral cwd proves the
    # detection must come from git, not from where the caller stands
    bash "$target" >/dev/null 2>&1
  )
  cat "$tmp/mvn-args.txt" 2>/dev/null
}

echo "== S1-012: four module build.sh must skip git-commit-id in a linked worktree"
for m in core edgeruntime connectivity webconsole; do
  args="$(capture "$tmp/linked/deliverable/$m/script/build.sh")"
  case "$args" in
    *-Dmaven.gitcommitid.skip=true*) t_assert "$m build.sh passes -Dmaven.gitcommitid.skip=true to mvn in a linked worktree" ok ;;
    *) t_assert "$m build.sh passes -Dmaven.gitcommitid.skip=true to mvn in a linked worktree" FAIL ;;
  esac
done

echo "== S1-012: normal checkout must not pass the skip flag"
args="$(capture "$scratch/deliverable/core/script/build.sh")"
case "$args" in
  *-Dmaven.gitcommitid.skip=true*) t_assert "core build.sh passes no gitcommitid skip flag in a normal checkout" FAIL ;;
  *) t_assert "core build.sh passes no gitcommitid skip flag in a normal checkout" ok ;;
esac

echo "== S1-012: MAVEN_GITCOMMITID_SKIP overrides the worktree detection"
args="$(capture "$tmp/linked/deliverable/core/script/build.sh" MAVEN_GITCOMMITID_SKIP=false)"
case "$args" in
  *-Dmaven.gitcommitid.skip=true*) t_assert "MAVEN_GITCOMMITID_SKIP=false in a linked worktree removes the skip flag (core)" FAIL ;;
  *) t_assert "MAVEN_GITCOMMITID_SKIP=false in a linked worktree removes the skip flag (core)" ok ;;
esac
args="$(capture "$scratch/deliverable/core/script/build.sh" MAVEN_GITCOMMITID_SKIP=true)"
case "$args" in
  *-Dmaven.gitcommitid.skip=true*) t_assert "MAVEN_GITCOMMITID_SKIP=true in a normal checkout forces the skip flag (core)" ok ;;
  *) t_assert "MAVEN_GITCOMMITID_SKIP=true in a normal checkout forces the skip flag (core)" FAIL ;;
esac

echo "script/test/deploy/build-gitcommitid.test.sh: $fail assertion(s) failed"
[ "$fail" -eq 0 ]
