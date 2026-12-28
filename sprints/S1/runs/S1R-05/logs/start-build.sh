#!/usr/bin/env bash
# S1R-05 build runner — records tool versions then runs the documented build.
# Build target: integration/s1-final candidate 07b92baa (tree 9bc4a29).
# Worktree: SConnect-D1-worktrees/s1r05-build (detached, clean checkout).
# Steps: pnpm install --frozen-lockfile (webconsole workspace) -> bash script/build.sh
set -uo pipefail

BT="D:/lch/desktop/study/computer/ruance/SConnect-D1-worktrees/s1r05-build"
LOG_PREFIX="[s1r05-build]"

echo "=== build environment ==="
date -Iseconds
echo "worktree: $BT"
git -C "$BT" rev-parse HEAD
git -C "$BT" rev-parse HEAD^{tree}
git -C "$BT" status --porcelain | head -20
echo "java:    $(java -version 2>&1 | head -1)"
echo "maven:   $(mvn -v 2>/dev/null | head -1)"
echo "node:    $(node --version 2>&1)"
echo "pnpm:    $(pnpm --version 2>&1)"
echo "docker:  $(docker version --format '{{.Server.Version}}' 2>/dev/null)"
echo "lock:    $(sha256sum "$BT/deliverable/webconsole/src/pnpm-lock.yaml")"

echo ""
echo "$LOG_PREFIX step 1: pnpm install --frozen-lockfile (deliverable/webconsole/src)"
cd "$BT/deliverable/webconsole/src" || exit 1
pnpm install --frozen-lockfile
INSTALL_EXIT=$?
echo "$LOG_PREFIX pnpm install exit=$INSTALL_EXIT"
if [ "$INSTALL_EXIT" -ne 0 ]; then
  echo "$LOG_PREFIX BUILD_FAILED at pnpm install"
  exit 1
fi

echo ""
echo "$LOG_PREFIX step 2: bash script/build.sh (core/connectivity/webconsole/edgeruntime)"
cd "$BT" || exit 1
bash script/build.sh
BUILD_EXIT=$?
echo "$LOG_PREFIX script/build.sh exit=$BUILD_EXIT"

echo ""
echo "=== boot jars produced ==="
find "$BT/deliverable" -name "*-boot.jar" -newer "$BT/deliverable/core/src/pom.xml" -printf '%s\t%p\n' 2>/dev/null | sort -k2
find "$BT/deliverable" -name "*-boot.jar" -printf '%p\n' 2>/dev/null | wc -l

if [ "$BUILD_EXIT" -eq 0 ]; then
  echo "$LOG_PREFIX BUILD_DONE"
else
  echo "$LOG_PREFIX BUILD_FAILED at script/build.sh"
fi
exit "$BUILD_EXIT"
