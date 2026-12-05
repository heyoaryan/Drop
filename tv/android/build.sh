#!/usr/bin/env bash
# Builds the Android TV / Google TV / Fire TV APK on your own computer.
#   Needs: JDK 17, Android SDK (ANDROID_HOME), Gradle 8.9+   e.g.
#     brew install openjdk@17 gradle && brew install --cask android-commandlinetools
#
# First run creates a signing key at ~/.drop-tv/release.jks and reuses it after,
# so every new APK installs as an UPDATE over the old one (same key = upgrade).
# Back that file up — lose it and TVs must uninstall Drop before updating.
set -euo pipefail
cd "$(dirname "$0")"

KS_DIR="$HOME/.drop-tv"
export DROP_KEYSTORE="${DROP_KEYSTORE:-$KS_DIR/release.jks}"
if [[ ! -f "$DROP_KEYSTORE" ]]; then
  mkdir -p "$KS_DIR"
  PASS="$(LC_ALL=C tr -dc 'A-Za-z0-9' </dev/urandom | head -c 24)"
  keytool -genkeypair -v -keystore "$DROP_KEYSTORE" -alias drop -keyalg RSA -keysize 2048 \
    -validity 10000 -storepass "$PASS" -keypass "$PASS" -dname "CN=Drop TV" >/dev/null
  echo "$PASS" > "$KS_DIR/password.txt" && chmod 600 "$KS_DIR/password.txt" "$DROP_KEYSTORE"
  echo "✓ Created signing key: $DROP_KEYSTORE"
fi
export DROP_KEYSTORE_PASSWORD="${DROP_KEYSTORE_PASSWORD:-$(cat "$KS_DIR/password.txt")}"
export DROP_KEY_ALIAS="${DROP_KEY_ALIAS:-drop}"
export VERSION_CODE="${VERSION_CODE:-$(date +%s | cut -c1-9)}"   # always increases

URL="$(tr -d ' \r\n' < ../app-url.txt)"
[[ "${DROP_URL:-$URL}" == *YOUR-DROP-URL* ]] && { echo "✗ Set your live site URL in tv/app-url.txt first."; exit 1; }

GRADLE="gradle"; [[ -x ./gradlew ]] && GRADLE="./gradlew"
$GRADLE --no-daemon assembleRelease

APK="$(ls app/build/outputs/apk/release/*.apk | head -1)"
mkdir -p ../dist && cp "$APK" ../dist/
echo "✓ APK ready: tv/dist/$(basename "$APK")"
command -v adb >/dev/null && echo "  Install on TV:  adb connect <TV-IP> && adb install -r \"tv/dist/$(basename "$APK")\""
