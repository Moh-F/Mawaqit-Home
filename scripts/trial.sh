#!/usr/bin/env bash
# Every new version is a trial first: a pull request that raises VERSION_NAME (gradle.properties) is built, signed and published as the
# prerelease trial-v<version>-b<build>, which only the owner's test devices are offered (dashboard, /v1/trial).
# After the merge the release publishes exactly that file. Used by .github/workflows/build.yml:
#   trial.sh source            fingerprint of everything that ends up in the app
#   trial.sh find SOURCE VER   tag of the newest trial of version VER built from SOURCE (nothing if there is none)
#   trial.sh clean BUILD       deletes the trials up to and including BUILD
#   trial.sh drop PR           deletes the trials of pull request number PR
#   trial.sh try OLD NEW       on a running emulator: start OLD, install NEW over it, start NEW
# find, clean and drop need GH_TOKEN and GH_REPO (the repository that holds the trials).
set -euo pipefail

# files that never change the Android app itself. The notes are read again when it is published.
NOT_APP='^(tizen/|tizen-test/|docs/|release_notes/|\.claude/|scripts/[^/]+\.(ps1|sh)$|[^/]+\.md$|LICENSE$|\.github/)'

trials() { # "build tag", newest first
  gh api "repos/$GH_REPO/releases?per_page=100" --jq '.[] | select(.prerelease) | .tag_name' |
    sed -nE 's/^(trial-v[0-9.]+-b([0-9]+))$/\2 \1/p' | sort -rn
}
manifest() { gh release download "$1" --pattern latest.json --output -; }
delete() { gh release delete "$1" --cleanup-tag --yes; echo "deleted $1"; }

launch() { # package, name for the messages
  adb logcat -c
  adb shell monkey -p "$1" -c android.intent.category.LAUNCHER 1 > /dev/null
  sleep 25
  if adb logcat -d -b crash | grep -F "Process: $1"; then adb logcat -d -b crash | tail -60; echo "::error::$2 crashed"; exit 1; fi
  adb shell pidof "$1" > /dev/null || { echo "::error::$2 is not running after its start"; exit 1; }
  echo "$2 runs"
}

case "${1:-}" in
  source)
    git ls-tree -r HEAD | while IFS=$'\t' read -r meta path; do
      [[ "$path" =~ $NOT_APP ]] || printf '%s\t%s\n' "$meta" "$path"
    done | sha256sum | cut -d' ' -f1 ;;
  find)
    while read -r _ tag; do
      [[ "$tag" == "trial-v$3-b"* ]] || continue
      if [ "$(manifest "$tag" | jq -r .source)" = "$2" ]; then echo "$tag"; exit 0; fi
    done <<< "$(trials)" ;;
  clean) while read -r build tag; do [ -n "$tag" ] || continue; if [ "$build" -le "$2" ]; then delete "$tag"; fi; done <<< "$(trials)" ;;
  drop) while read -r _ tag; do [ -n "$tag" ] || continue; if [ "$(manifest "$tag" | jq -r .pr)" = "$2" ]; then delete "$tag"; fi; done <<< "$(trials)" ;;
  try)
    pkg=$("$(ls "$ANDROID_HOME"/build-tools/*/aapt2 | tail -1)" dump packagename "$3")
    adb install "$2"; launch "$pkg" "The published version"
    adb install -r "$3"; launch "$pkg" "The trial, installed over it" ;;
  *) echo "usage: trial.sh source|find|clean|drop|try"; exit 2 ;;
esac
