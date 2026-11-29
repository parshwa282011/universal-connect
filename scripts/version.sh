#!/usr/bin/env bash
# Compute the release version for a branch from existing git tags.
#
#   scripts/version.sh beta    -> beta-0.0.4-1a2b3c4   (bumps 3rd number)
#   scripts/version.sh alpha   -> alpha-0.2.0-1a2b3c4  (bumps 2nd, resets 3rd)
#   scripts/version.sh main    -> 1.0.0                (bumps 1st, resets 2nd + 3rd)
#   scripts/version.sh other   -> dev-1a2b3c4          (local / PR builds, never released)
#
#   scripts/version.sh --current             highest released X.Y.Z (any branch)
#   scripts/version.sh --is-released [ref]   exit 0 if ref already carries a release tag
#   scripts/version.sh --platform <tag>      Modrinth/CurseForge version: 1.0.0 | alpha-0.2.0
#
# Every release is a git tag, so the next number is always derived from the
# highest X.Y.Z across main, alpha and beta tags. Options: --sha <ref>.
set -euo pipefail
cd "$(dirname "$0")/.."

TAG_RE='^((alpha|beta)-)?[0-9]+\.[0-9]+\.[0-9]+(-[0-9a-f]{7,40})?$'

current() {
  git tag -l | grep -E "$TAG_RE" | sed -E 's/^(alpha|beta)-//; s/-[0-9a-f]+$//' \
    | sort -t. -k1,1n -k2,2n -k3,3n | tail -1 | grep . || echo 0.0.0
}

case ${1:-} in
  --current) current; exit 0 ;;
  --is-released)
    git tag --points-at "${2:-HEAD}" | grep -qE "$TAG_RE"; exit $? ;;
  --platform)
    t=${2:?tag required}
    [[ $t =~ $TAG_RE ]] || { echo "Not a release tag: $t" >&2; exit 1; }
    [[ $t == beta-* ]] && { echo "Beta releases are GitHub-only and are not published to Modrinth/CurseForge" >&2; exit 1; }
    sed -E 's/-[0-9a-f]{7,40}$//' <<<"$t"; exit 0 ;;
esac

BRANCH=${1:?usage: scripts/version.sh <branch> [--sha <ref>]}
SHA_REF=HEAD; [[ ${2:-} == --sha ]] && SHA_REF=${3:?}
SHORT=$(git rev-parse --short=7 "$SHA_REF")

IFS=. read -r X Y Z <<<"$(current)"
case $BRANCH in
  main)  echo "$((X + 1)).0.0" ;;
  alpha) echo "alpha-$X.$((Y + 1)).0-$SHORT" ;;
  beta)  echo "beta-$X.$Y.$((Z + 1))-$SHORT" ;;
  *)     echo "dev-$SHORT" ;;
esac
