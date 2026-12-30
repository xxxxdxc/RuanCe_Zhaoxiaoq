#!/usr/bin/env bash
# Shared helpers for the deploy-script unit tests (script/test/deploy/*.test.sh).
# Sourced by the tests, never executed. Repo root is $T_ROOT.
T_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../.." && pwd)"
T_FAILS=0

t_assert() { # <description> <command...> — passes when the command exits 0
  local desc="$1"; shift
  if "$@"; then
    printf '  ok   %s\n' "$desc"
  else
    printf '  FAIL %s\n' "$desc"
    T_FAILS=$((T_FAILS + 1))
  fi
}

t_contains() { # <haystack> <needle>
  grep -qF -- "$2" <<<"$1"
}

t_not_contains() { # <haystack> <needle>
  ! grep -qF -- "$2" <<<"$1"
}

t_done() {
  if [ "$T_FAILS" -gt 0 ]; then
    printf '%s: %d assertion(s) failed\n' "$0" "$T_FAILS"
    exit 1
  fi
  printf '%s: all assertions passed\n' "$0"
  exit 0
}

# Print everything of a dispatch-style script up to (excluding) the final
# `case "$cmd" in` block, so the sourced prefix defines the functions without
# running the command dispatch.
t_extract_head() {
  sed -n '1,/^case "\$cmd" in/p' "$1" | sed '$d'
}
