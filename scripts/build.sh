#!/usr/bin/env bash
# Singular / selective builder.
#
#   scripts/build.sh 1.21.1-neoforge        one node
#   scripts/build.sh 26.3                   both loaders for 26.3
#   scripts/build.sh fabric                 every Fabric node
#   scripts/build.sh beta                   preset (see build-targets.properties)
#   scripts/build.sh                        everything (same as `all`)
#
# Options (before targets):
#   --version V        version string baked into the jars (default: dev-<commit>)
#   --as-branch B      use the version B's next release would get (main|alpha|beta)
#   --clean            clean the selected nodes first
#
# Jars land in build/libs/<version>/. Only the selected nodes (plus the
# primary node Stonecutter always needs) are configured, so this stays fast.
set -euo pipefail
cd "$(dirname "$0")/.."

VERSION=""; CLEAN=0
while [[ $# -gt 0 ]]; do
  case $1 in
    --version)   VERSION=$2; shift 2 ;;
    --as-branch) VERSION=$(scripts/version.sh "$2"); shift 2 ;;
    --clean)     CLEAN=1; shift ;;
    -h|--help)   sed -n '2,17p' "$0"; exit 0 ;;
    *) break ;;
  esac
done
[[ -z $VERSION ]] && VERSION=$(scripts/version.sh dev 2>/dev/null || echo dev)
[[ $# -eq 0 ]] && set -- all

NODES=$(scripts/targets.sh "$@")
TARGETS=$(paste -sd, - <<<"$NODES")
echo "▶ Building $VERSION: $(tr '\n' ' ' <<<"$NODES")"

TASKS=()
if (( CLEAN )); then while read -r n; do TASKS+=(":$n:clean"); done <<<"$NODES"; fi
TASKS+=(buildTargets)

./gradlew "-Puc.targets=$TARGETS" "-Puc.version=$VERSION" "${TASKS[@]}"
echo "✔ Jars: build/libs/$VERSION/"
