#!/usr/bin/env bash
# Samsung TV: every new version is a trial first. A pull request that raises the version in tizen/config.xml is tested,
# signed and published as the prerelease tizen-trial-vX.Y.Z, which only the owner's test devices are offered (dashboard,
# /v1/trial). After the merge the release publishes exactly those files. Used by .github/workflows/tizen-release.yml:
#   tizen-trial.sh source          fingerprint of everything that ends up in the TV app
#   tizen-trial.sh state SRC VER   "same" (the trial of VER was built from SRC), "other" (from something else) or "none"
#   tizen-trial.sh drop PR         deletes the trial of pull request number PR
# state and drop need GH_TOKEN and GH_REPO (the repository that holds the trials).
set -euo pipefail
APP='tizen/'
NOT_APP=$'\t(tizen/test/|tizen/[^\t]+\\.(md|ps1)$)'
about() { gh release download "$1" --pattern trial.json --output - 2>/dev/null; }

case "${1:-}" in
  source) git ls-tree -r HEAD | grep -E $'\t'"$APP" | grep -vE "$NOT_APP" | sha256sum | cut -d' ' -f1 ;;
  state)
    tags=$(gh api "repos/$GH_REPO/releases?per_page=100" --jq '.[].tag_name')
    if ! grep -Fxq "tizen-trial-v$3" <<< "$tags"; then echo none
    elif [ "$(about "tizen-trial-v$3" | jq -r .source)" = "$2" ]; then echo same
    else echo other; fi ;;
  drop)
    for tag in $(gh api "repos/$GH_REPO/releases?per_page=100" --jq '.[] | select(.prerelease) | .tag_name | select(startswith("tizen-trial-v"))'); do
      if [ "$(about "$tag" | jq -r .pr)" = "$2" ]; then gh release delete "$tag" --cleanup-tag --yes; echo "deleted $tag"; fi
    done ;;
  *) echo "usage: tizen-trial.sh source|state|drop"; exit 2 ;;
esac
