#!/usr/bin/env bash
# Expand build-target tokens into nodes, using build-targets.properties.
#
#   scripts/targets.sh beta                 -> 1.21.1-fabric 1.21.1-neoforge 26.3-fabric 26.3-neoforge
#   scripts/targets.sh 26.3 1.21.1-neoforge
#   scripts/targets.sh --json main          -> ["1.21.1-fabric", ...]   (for CI matrices)
#   scripts/targets.sh --preset-for-branch feature/x  -> beta|alpha|main
#
# Mirrors the resolution logic in settings.gradle.kts.
set -euo pipefail
cd "$(dirname "$0")/.."
PROPS=build-targets.properties

prop() { grep -E "^$1=" "$PROPS" | head -1 | cut -d= -f2- | tr -d ' '; }
csv()  { prop "$1" | tr ',' ' '; }

read -r -a VERSIONS <<<"$(csv versions)"
read -r -a LOADERS  <<<"$(csv loaders)"
ALL=(); for v in "${VERSIONS[@]}"; do for l in "${LOADERS[@]}"; do ALL+=("$v-$l"); done; done
OLDEST=${VERSIONS[0]}; LATEST=${VERSIONS[${#VERSIONS[@]}-1]}

has() { local x=$1; shift; for e in "$@"; do [[ $e == "$x" ]] && return 0; done; return 1; }

resolve() {
  local t=$1 n
  case $t in
    all)    printf '%s\n' "${ALL[@]}" ;;
    latest) for n in "${ALL[@]}"; do if [[ $n == "$LATEST-"* ]]; then echo "$n"; fi; done ;;
    oldest) for n in "${ALL[@]}"; do if [[ $n == "$OLDEST-"* ]]; then echo "$n"; fi; done ;;
    *)
      if grep -qE "^preset\.$t=" "$PROPS"; then
        for x in $(csv "preset.$t"); do resolve "$x"; done
      elif has "$t" "${ALL[@]}"; then echo "$t"
      elif has "$t" "${VERSIONS[@]}"; then for n in "${ALL[@]}"; do if [[ $n == "$t-"* ]]; then echo "$n"; fi; done
      elif has "$t" "${LOADERS[@]}"; then for n in "${ALL[@]}"; do if [[ $n == *"-$t" ]]; then echo "$n"; fi; done
      else echo "Unknown target '$t'. Valid: all latest oldest <preset> ${VERSIONS[*]} ${LOADERS[*]} <version>-<loader>" >&2; exit 1
      fi ;;
  esac
}

if [[ ${1:-} == --preset-for-branch ]]; then
  case ${2:?branch required} in main|alpha|beta) echo "$2" ;; *) echo beta ;; esac
  exit 0
fi

JSON=0; [[ ${1:-} == --json ]] && { JSON=1; shift; }
[[ $# -eq 0 ]] && set -- all

# Resolve, de-duplicate, keep matrix order.
WANT=$(for t in "$@"; do resolve "$t"; done)
OUT=(); for n in "${ALL[@]}"; do grep -qx -- "$n" <<<"$WANT" && OUT+=("$n"); done

if (( JSON )); then
  printf '['; sep=''; for n in "${OUT[@]}"; do printf '%s"%s"' "$sep" "$n"; sep=','; done; printf ']\n'
else
  printf '%s\n' "${OUT[@]}"
fi
