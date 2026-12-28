#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")" && pwd)"
cd "$ROOT_DIR"

echo "==> [1/3] Syncing & verifying www/index.html -> assets/www/index.html"
cp www/index.html android/app/src/main/assets/www/index.html
cp www/manifest.json android/app/src/main/assets/www/manifest.json
cp www/sw.js android/app/src/main/assets/www/sw.js
cp www/icon-192.png android/app/src/main/assets/www/icon-192.png
cp www/icon-512.png android/app/src/main/assets/www/icon-512.png

if ! command -v gradle >/dev/null 2>&1; then
  echo "ERROR: gradle not found. Install Gradle 8.7 + JDK 17 + Android SDK 34, or push to GitHub Actions."
  exit 1
fi

echo "==> [2/3] Building Debug APK with Gradle..."
(cd android && gradle assembleDebug --no-daemon)

echo "==> [3/3] Output APK:"
APK_PATH="android/app/build/outputs/apk/debug/app-debug.apk"
ls -lh "$APK_PATH"
sha256sum "$APK_PATH"
