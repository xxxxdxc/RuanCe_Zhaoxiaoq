#!/bin/bash
# S1-016 / S1-012 recheck runner (v2): the shim dir itself must be an
# MSYS-style PATH item, otherwise the shim is bypassed by the very same
# mechanism as the frozen-test defect.
# Usage: runner.sh <tree_root> <corrected: yes|no> <label>
set -u
TREE="$1"; CORR="$2"; LABEL="$3"
SHIM_WIN="C:/Users/lch/AppData/Local/hermes/profiles/qa/cache/scratch/s1016-s1012/shim"
SHIM="$(/usr/bin/cygpath -u "$SHIM_WIN")"
EV="D:/lch/desktop/study/computer/ruance/SConnect-D1-worktrees/qa/sprints/S1/runs/S1-016/logs"
cd "$TREE" || exit 9
echo "shim_dir(PATH)=$SHIM"
if [ "$CORR" = "yes" ]; then
  env -u MSYS2_ARG_CONV_EXCL -u MSYS_NO_PATHCONV PATH="$SHIM:$PATH" \
    bash script/test/deploy/build-gitcommitid.test.sh
else
  bash script/test/deploy/build-gitcommitid.test.sh
fi
rc=$?
echo "RC=$rc"
echo "EXIT_CODE=$rc" > "$EV/S1-012-$LABEL.rc"
exit 0
