#!/usr/bin/env bash
# Build a clean source tree (the content of the release archive) into deployable
# artifacts. Run from the repository root:
#
#   script/build-source.sh
#
# The order matters: connectivity and edgeruntime resolve the core artifacts from
# the local Maven repository, so core is installed first.
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
console="$root/deliverable/webconsole/src"

for tool in java mvn pnpm; do
  if ! command -v "$tool" >/dev/null 2>&1; then
    echo "missing build tool: $tool" >&2
    exit 1
  fi
done

# OS packages (deb/rpm/zip) are not part of the deliverable. Skipping them also
# avoids the Gradle distribution download; set SC_BUILD_OS_PACKAGES=1 to enable.
pkg_args=(-Dpkg.package.phase=none)
if [[ "${SC_BUILD_OS_PACKAGES:-0}" == "1" ]]; then
  pkg_args=()
fi

# A source archive has no .git; the git-commit-id plugin fails without one.
git_args=()
if [[ ! -d "$root/.git" ]]; then
  git_args=(-Dmaven.gitcommitid.skip=true)
fi

mvn_args=(-Dmaven.test.skip=true "${pkg_args[@]}" "${git_args[@]}")

if [[ ! -d "$console/node_modules" ]]; then
  echo "=== webconsole: install dependencies"
  registry_args=()
  if [[ -n "${SC_NPM_REGISTRY:-}" ]]; then
    registry_args=(--registry "$SC_NPM_REGISTRY")
  fi
  # CI=true skips the `prepare` hook (lefthook install), which needs a .git
  # directory that the source archive does not contain.
  if ! ( cd "$console" && CI=true pnpm install --frozen-lockfile --prefer-offline "${registry_args[@]}" ); then
    echo "warning: the lockfile integrity does not match the configured registry." >&2
    echo "warning: some mirrors repack tarballs; retrying with --update-checksums" >&2
    echo "warning: for this build tree only. Set SC_NPM_REGISTRY to use another registry." >&2
    ( cd "$console" && CI=true pnpm install --no-frozen-lockfile --update-checksums --prefer-offline "${registry_args[@]}" )
  fi
fi

echo "=== core: clean install (parent POM and all artifacts)"
( cd "$root/deliverable/core/src" && mvn "${mvn_args[@]}" clean install )

echo "=== connectivity: clean package"
( cd "$root/deliverable/connectivity/src" && mvn "${mvn_args[@]}" clean package )

echo "=== edgeruntime: clean package"
( cd "$root/deliverable/edgeruntime/src" && mvn "${mvn_args[@]}" clean package )

echo "=== webconsole: build"
( cd "$console" && pnpm -F webconsole build )

echo
echo "artifacts:"
find "$root/deliverable" -path "*/target/*-boot.jar" -printf '  %p\n' | sort
if [[ -d "$console/apps/console/dist" ]]; then
  echo "  $console/apps/console/dist"
fi
