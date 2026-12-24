#!/usr/bin/env bash
# Builds the signed release APK and copies it to game/dist/BlockCity3.apk
# Usage: scripts/build-apk.sh [extra gradle args]
set -euo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/common.sh"

# Zuerst die Browser-Version, sie kommt mit ins Paket. Der Ordner sfx heisst dort toene, weil das Paket sfx auslässt
"$GAME_DIR/scripts/build-web.sh"
WEB="$GAME_DIR/web/build/dist/js/webapp"
ZIEL="$GAME_DIR/web/build/apk/web"
[ -s "$WEB/app.js" ] && [ -s "$WEB/assets/sfx/liste.txt" ] || { echo "[apk] ERROR: Browser-Version unvollständig. Das Desktop-Spiel muss einmal gelaufen sein" >&2; exit 1; }
rm -rf "$ZIEL" && mkdir -p "$ZIEL"
cp -r "$WEB/." "$ZIEL/"
rm -rf "$ZIEL/WEB-INF"
mv "$ZIEL/assets/sfx" "$ZIEL/assets/toene"

gradle_locked :android:assembleRelease "$@"

APK="$GAME_DIR/android/build/outputs/apk/release/android-release.apk"
if [ ! -f "$APK" ]; then
    echo "[apk] ERROR: $APK not found" >&2
    exit 1
fi
mkdir -p "$GAME_DIR/dist"
cp -f "$APK" "$GAME_DIR/dist/BlockCity3.apk.tmp"
mv -f "$GAME_DIR/dist/BlockCity3.apk.tmp" "$GAME_DIR/dist/BlockCity3.apk"
# Derselbe Inhalt unter dem alten Namen, damit der bisherige Link weiter funktioniert
cp -f "$GAME_DIR/dist/BlockCity3.apk" "$GAME_DIR/dist/BlockCity2.apk"
OUT="$GAME_DIR/dist/BlockCity3.apk"

# sanity checks: natives present for every ABI, signature valid
LISTING="$(unzip -l "$OUT")"
missing=0
for abi in armeabi-v7a arm64-v8a x86 x86_64; do
    if ! grep -q "assets/web/app.js" <<<"$LISTING" || ! grep -q "assets/web/assets/toene/liste.txt" <<<"$LISTING"; then echo "[apk] ERROR: Browser-Version fehlt" >&2; missing=1; fi
    if ! grep -q "lib/$abi/libgdx.so" <<<"$LISTING"; then
        echo "[apk] ERROR: lib/$abi/libgdx.so missing from APK" >&2
        missing=1
    fi
done
[ "$missing" = 0 ] || exit 1
echo "[apk] natives OK: $(grep -o 'lib/[^ ]*\.so' <<<"$LISTING" | tr '\n' ' ')"

APKSIGNER="$(ls -d "$ANDROID_HOME"/build-tools/*/apksigner 2>/dev/null | sort -V | tail -1 || true)"
if [ -n "$APKSIGNER" ]; then
    "$APKSIGNER" verify "$OUT" 2> >(grep -v '^Picked up ' >&2) && echo "[apk] signature OK"
fi

SIZE_BYTES=$(stat -c %s "$OUT")
echo "[apk] $OUT"
echo "[apk] size: $(numfmt --to=iec-i --suffix=B "$SIZE_BYTES") ($SIZE_BYTES bytes)"
