#!/usr/bin/env bash
# Publish an alpha or main GitHub release to Modrinth + CurseForge by triggering
# the "Publish" workflow on GitHub (tokens live in the repo's secrets, not on your machine).
#
#   scripts/publish.sh                          newest alpha or main release, both platforms
#   scripts/publish.sh 1.0.0                    a specific main release
#   scripts/publish.sh alpha-0.2.0-1a2b3c4      a specific alpha release
#   scripts/publish.sh --dry-run 1.0.0          resolve everything, upload nothing
#   scripts/publish.sh --only modrinth 1.0.0    one platform
#   scripts/publish.sh --list                   show recent releases
#
# Requires the GitHub CLI (gh), logged in.
set -euo pipefail
cd "$(dirname "$0")/.."

DRY=false; PLATFORMS=both
while [[ $# -gt 0 ]]; do
  case $1 in
    --dry-run) DRY=true; shift ;;
    --only)    PLATFORMS=$2; shift 2 ;;
    --list)    gh release list --limit 20; exit 0 ;;
    -h|--help) sed -n '2,13p' "$0"; exit 0 ;;
    *) break ;;
  esac
done
TAG=${1:-}

if [[ -n $TAG ]]; then
  scripts/version.sh --platform "$TAG" >/dev/null   # rejects beta / malformed tags early
  gh release view "$TAG" >/dev/null || { echo "No GitHub release '$TAG'." >&2; exit 1; }
fi

echo "▶ Publish ${TAG:-<newest alpha/main>} → $PLATFORMS (dry run: $DRY)"
gh workflow run publish.yml --ref main -f "release=$TAG" -f "platforms=$PLATFORMS" -f "dry_run=$DRY"

# Wait for the run to register, then follow it.
sleep 5
RUN_ID=$(gh run list --workflow publish.yml --limit 1 --json databaseId --jq '.[0].databaseId')
gh run watch "$RUN_ID" --exit-status
