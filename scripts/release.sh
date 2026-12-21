#!/usr/bin/env bash
set -euo pipefail

TAG="${1:?Usage: ./scripts/release.sh v0.2.2}"
VERSION="${TAG#v}"
IFS=. read -r MAJOR MINOR PATCH <<< "$VERSION"
export VERSION_NAME="$VERSION"
# Keep versionCode above the 20000-series builds installed from older releases.
export VERSION_CODE=$((20000 + MINOR * 100 + PATCH))

./gradlew assembleRelease
cp app/build/outputs/apk/release/app-release.apk pickle-release.apk
gh release create "$TAG" pickle-release.apk \
  --target main \
  --title "Pickle $TAG" \
  --generate-notes