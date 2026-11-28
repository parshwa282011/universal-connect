#!/usr/bin/env bash
# Switch the Stonecutter source state in src/ to another node (to edit code as that version sees it).
#   scripts/switch.sh 26.3-fabric
#   scripts/switch.sh            -> back to the primary node (do this before committing)
set -euo pipefail
cd "$(dirname "$0")/.."
PRIMARY=$(grep -E '^primary=' build-targets.properties | cut -d= -f2 | tr -d ' ')
NODE=${1:-$PRIMARY}
exec ./gradlew "-Puc.targets=$NODE" "Set active project to $NODE"
