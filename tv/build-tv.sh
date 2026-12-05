#!/usr/bin/env bash
# Builds the Samsung (Tizen) and LG (webOS) TV apps into tv/dist/.
#
#   ./tv/build-tv.sh            # both
#   ./tv/build-tv.sh webos      # just LG
#   ./tv/build-tv.sh tizen      # just Samsung
#
# The site URL comes from tv/app-url.txt (or the DROP_URL env var).
# LG .ipk needs:      npm i -g @webos-tools/cli
# Samsung .wgt needs: Tizen Studio CLI + a Samsung certificate profile
#                     (TIZEN_PROFILE env var = profile name, default "drop")
set -euo pipefail
cd "$(dirname "$0")"

URL="${DROP_URL:-$(tr -d ' \r\n' < app-url.txt)}"
case "$URL" in
  *YOUR-DROP-URL*|"") echo "✗ Set your live site URL in tv/app-url.txt first."; exit 1 ;;
  https://*) ;;
  *) echo "✗ URL must start with https:// (got: $URL)"; exit 1 ;;
esac
case "$URL" in */|*\?*|*.html) ;; *) URL="$URL/" ;; esac

VERSION="${VERSION_NAME:-1.0.0}"
WHAT="${1:-all}"
rm -rf dist && mkdir -p dist

make_shell() { # $1 platform, $2 out dir
  sed -e "s#__DROP_URL__#${URL}#g" -e "s#__PLATFORM__#$1#g" wrapper.html > "$2/index.html"
}

if [[ "$WHAT" == all || "$WHAT" == webos ]]; then
  D=dist/webos-app; mkdir -p "$D"
  cp webos/appinfo.json webos/icon.png webos/largeIcon.png webos/splash.png "$D/"
  sed -i.bak "s#\"version\": \"[^\"]*\"#\"version\": \"$VERSION\"#" "$D/appinfo.json" && rm -f "$D/appinfo.json.bak"
  make_shell webos "$D"
  if command -v ares-package >/dev/null; then
    ares-package "$D" -o dist >/dev/null
    echo "✓ LG webOS:  $(ls dist/*.ipk)"
  else
    (cd dist && zip -qr Drop-webOS-app.zip webos-app)
    echo "• LG webOS folder ready: tv/dist/webos-app  (install @webos-tools/cli to get an .ipk)"
  fi
fi

if [[ "$WHAT" == all || "$WHAT" == tizen ]]; then
  D=dist/tizen-app; mkdir -p "$D"
  cp tizen/config.xml tizen/icon.png "$D/"
  sed -i.bak "s#version=\"1.0.0\"#version=\"$VERSION\"#" "$D/config.xml" && rm -f "$D/config.xml.bak"
  make_shell tizen "$D"
  if command -v tizen >/dev/null; then
    tizen package -t wgt -s "${TIZEN_PROFILE:-drop}" -- "$D" -o "$PWD/dist" >/dev/null
    echo "✓ Samsung Tizen:  $(ls dist/*.wgt)"
  else
    (cd dist && zip -qr Drop-Tizen-app.zip tizen-app)
    echo "• Samsung Tizen folder ready: tv/dist/tizen-app  (needs Tizen Studio to sign → .wgt)"
  fi
fi
