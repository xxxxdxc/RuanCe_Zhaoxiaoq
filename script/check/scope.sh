#!/usr/bin/env bash
# Checks that every file changed between a base ref and HEAD stays inside the
# allowed scope, and that built-in protected paths are never touched.
#
#   script/check/scope.sh --base <ref> --allow <glob> [--allow <glob>]... \
#       [--report <file>] [--self-test]
#
# Changed files are the paths from `git diff --name-only` between the
# merge-base of <ref> and HEAD and HEAD itself. Each of them must match at
# least one `--allow` glob; a file matching a protected glob (standards/**,
# .github/**, tests/**, SDP.md, doc/baselines.md) is rejected even if an
# allow glob also matches it.
#
# Exit codes: 0 all changed files allowed, 1 out-of-scope or protected path,
# 2 usage or environment error (missing --base / --allow, no merge-base, ...).
# `--report <file>` writes the same text as stdout to <file>.
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
cd "$root"

exec python3 script/check/scope.py "$@"
