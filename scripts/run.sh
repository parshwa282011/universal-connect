#!/usr/bin/env bash
# Launch a Minecraft client for one node with the mod loaded.
#   scripts/run.sh 1.21.1-neoforge
#   scripts/run.sh 26.3-fabric
# Each node gets its own game directory: run/<version>-<loader>/
set -euo pipefail
cd "$(dirname "$0")/.."
NODE=${1:?usage: scripts/run.sh <version>-<loader>}
[[ $(scripts/targets.sh "$NODE") == "$NODE" ]] || { echo "Pass exactly one node, e.g. 1.21.1-neoforge" >&2; exit 1; }
exec ./gradlew "-Puc.targets=$NODE" ":$NODE:runClient"
