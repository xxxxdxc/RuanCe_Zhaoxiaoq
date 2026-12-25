#!/usr/bin/env bash
set -euo pipefail

module_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
module_name="$(basename "$module_dir")"

# git-commit-id resolves HEAD through .git; in a linked worktree checkout (.git
# is a file pointing into <main>/.git/worktrees/) the plugin cannot find the
# HEAD ref and aborts the build with "Could not get HEAD Ref" (S1-007 D4b
# family; disposition S1-011, t_f008ffce comment_id 17). Skip the plugin there.
# MAVEN_GITCOMMITID_SKIP=true|false overrides the detection. Semantics are
# identical to S1-007's gitcommitid_skip_args() (feat/s1-007-deploy-chain-fixes
# @2c9b40a, script/deploy/run.sh:62), inlined self-contained because that
# helper does not exist on this branch's baseline and must not be sourced from
# the unmerged branch. This pom carries no git-commit-id plugin today, so the
# extra -D is a no-op for Maven (kept so the four build.sh stay isomorphic).
gitcommitid_skip_args() {
  case "${MAVEN_GITCOMMITID_SKIP:-}" in
    true|TRUE|1|yes)  printf '%s' '-Dmaven.gitcommitid.skip=true';  return ;;
    false|FALSE|0|no) return ;;
  esac
  # native git.exe cannot take MSYS-style paths in -C, so cd (a bash builtin)
  # first; --path-format=absolute makes git print both paths in its own form so
  # the comparison is style-independent (git 2.31+)
  local git_dir common_dir
  git_dir="$(cd "$module_dir" && git rev-parse --path-format=absolute --git-dir 2>/dev/null)" || return 0
  common_dir="$(cd "$module_dir" && git rev-parse --path-format=absolute --git-common-dir 2>/dev/null)" || return 0
  if [ "$git_dir" != "$common_dir" ]; then
    printf '%s' '-Dmaven.gitcommitid.skip=true'
  fi
  return 0
}

echo "[$module_name] build"

pom=""
for candidate in "$module_dir/src/pom.xml" "$module_dir/pom.xml"; do
  if [[ -f "$candidate" ]]; then
    pom="$candidate"
    break
  fi
done

if [[ -n "$pom" ]]; then
  skip_args="$(gitcommitid_skip_args)"
  exec mvn -f "$pom" -DskipTests package ${skip_args:+"$skip_args"}
fi

if [[ -f "$module_dir/src/package.json" ]]; then
  exec npm --prefix "$module_dir/src" run build
fi

echo "No buildable project found yet."
exit 1
