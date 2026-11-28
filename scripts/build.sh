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
#   --channel release|alpha|beta   version suffix (default: release)
#   --build N                      build number for alpha/beta suffix
#   --clean                        clean the selected nodes first
#
# Jars land in build/libs/<mod version>/. Only the selected nodes (plus the
# primary node Stonecutter always needs) are configured, so this stays fast.
set -euo pipefail
cd "$(dirname "$0")/.."

ARGS=(); CLEAN=0
while [[ $# -gt 0 ]]; do
  case $1 in
    --channel) ARGS+=("-Puc.channel=$2"); shift 2 ;;
    --build)   ARGS+=("-Puc.build=$2");   shift 2 ;;
    --clean)   CLEAN=1; shift ;;
    -h|--help) sed -n '2,17p' "$0"; exit 0 ;;
    *) break ;;
  esac
done
[[ $# -eq 0 ]] && set -- all

NODES=$(scripts/targets.sh "$@")
TARGETS=$(paste -sd, - <<<"$NODES")
echo "▶ Building: $(tr '\n' ' ' <<<"$NODES")"

TASKS=()
if (( CLEAN )); then while read -r n; do TASKS+=(":$n:clean"); done <<<"$NODES"; fi
TASKS+=(buildTargets)

./gradlew "-Puc.targets=$TARGETS" ${ARGS[@]+"${ARGS[@]}"} "${TASKS[@]}"
echo "✔ Jars: $(ls -d build/libs/*/ 2>/dev/null | tail -1)"
