#!/usr/bin/env bash
# Compares this product with an upstream ThingsBoard checkout.
#
#   SC_UPSTREAM_DIR=/path/to/thingsboard script/check/upstream-diff.sh
#
# Without a baseline the script explains what is missing and exits 0, so it can
# stay in the check suite: the build machine has no network access to github.com.
#
# The comparison normalises the rename (Tb->Xy, thingsboard->sconnect, TB_->SC_)
# before diffing, because a rename must be a no-op. Files that differ after
# normalisation are behaviour changes and are listed for review.
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
cd "$root"

baseline="${SC_UPSTREAM_DIR:-}"
ref="${SC_UPSTREAM_REF:-upstream/4.4.1}"

if [[ -z "$baseline" ]]; then
  if git rev-parse --verify --quiet "$ref" >/dev/null 2>&1; then
    baseline="git:$ref"
  else
    echo "upstream-diff: no baseline; set SC_UPSTREAM_DIR or fetch $ref"
    echo "  see doc/upstream-diff.md for the commands"
    exit 0
  fi
fi

work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT

# upstream path prefix -> path here
pairs=(
  "msa/tb-node/src/main/java/org/thingsboard/server/controller|deliverable/core/src/application/src/main/java/com/sconnect/server/controller"
  "msa/tb-node/src/main/java/org/thingsboard/server/service|deliverable/core/src/application/src/main/java/com/sconnect/server/service"
  "application/src/main/java/org/thingsboard/server/controller|deliverable/core/src/application/src/main/java/com/sconnect/server/controller"
  "application/src/main/java/org/thingsboard/server/service|deliverable/core/src/application/src/main/java/com/sconnect/server/service"
  "rule-engine/rule-engine-components/src/main/java/org/thingsboard/rule/engine|deliverable/core/src/rule-engine/rule-engine-components/src/main/java/com/sconnect/rule/engine"
  "common/integration|deliverable/core/src/common/integration"
  "common/queue/src/main/java/org/thingsboard/server/queue|deliverable/core/src/common/queue/src/main/java/com/sconnect/server/queue"
)

read_tree() {
  local base="$1" prefix="$2"
  if [[ "$base" == git:* ]]; then
    git ls-tree -r --name-only "${base#git:}" -- "$prefix" 2>/dev/null || true
  else
    (cd "$base" && find "$prefix" -type f -name '*.java' 2>/dev/null || true)
  fi
}

read_file() {
  local base="$1" path="$2"
  if [[ "$base" == git:* ]]; then
    git show "${base#git:}:$path" 2>/dev/null || true
  else
    cat "$base/$path" 2>/dev/null || true
  fi
}

normalise() {
  sed -e 's/ThingsBoard/SConnect/g' -e 's/thingsboard/sconnect/g' -e 's/TB_/SC_/g' \
      -e 's/\bTb\([A-Z]\)/Xy\1/g' -e 's/org\.sconnect/com.sconnect/g'
}

missing=0
changed=0

for pair in "${pairs[@]}"; do
  up_prefix="${pair%%|*}"
  our_prefix="${pair##*|}"

  echo "== $our_prefix"

  # Capabilities that do not exist here at all.
  while IFS= read -r up_file; do
    [[ -n "$up_file" ]] || continue
    name="$(basename "$up_file" .java)"
    ours="$(find "$our_prefix" -name "${name/Tb/Xy}.java" -o -name "$name.java" 2>/dev/null | head -n1)"
    if [[ -z "$ours" ]]; then
      echo "  [gone]    $(echo "$name" | sed 's/^Tb/Xy/')"
      missing=$((missing + 1))
    fi
  done < <(read_tree "$baseline" "$up_prefix" | grep '\.java$' || true)

  # Files that still exist but whose content moved beyond a rename.
  while IFS= read -r up_file; do
    [[ -n "$up_file" ]] || continue
    name="$(basename "$up_file" .java)"
    ours="$(find "$our_prefix" -name "${name/Tb/Xy}.java" -o -name "$name.java" 2>/dev/null | head -n1)"
    [[ -n "$ours" ]] || continue
    read_file "$baseline" "$up_file" | normalise >"$work/up.norm"
    normalise <"$ours" >"$work/our.norm"
    if ! cmp -s "$work/up.norm" "$work/our.norm"; then
      lines="$(diff -u "$work/up.norm" "$work/our.norm" | grep -cE '^[+-][^+-]' || true)"
      echo "  [changed] $(echo "$name" | sed 's/^Tb/Xy/') (+-$lines lines)"
      changed=$((changed + 1))
    fi
  done < <(read_tree "$baseline" "$up_prefix" | grep '\.java$' || true)
done

echo
echo "upstream-diff: $missing file(s) gone, $changed file(s) changed beyond a rename"
echo "  every 'gone' needs an owner or a line in doc/parity.md"
