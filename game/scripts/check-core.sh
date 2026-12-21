#!/bin/bash
# Schneller Compile-Check für core (ohne Gradle). Nutzung: scripts/check-core.sh [ausgabeordner]
GDX=$(find "${GRADLE_USER_HOME:-$HOME/.gradle}"/caches/modules-2/files-2.1/com.badlogicgames.gdx/gdx/1.14.2 -name "gdx-1.14.2.jar" | head -1)
OUT=${1:-/tmp/blockcity-check-$$}
mkdir -p "$OUT"
cd "$(dirname "$0")/.."
javac -nowarn -encoding UTF-8 --release 17 -d "$OUT" -cp "$GDX" $(find core/src/main/java -name '*.java') 2>&1 | grep -v -E "^Note:|^Picked up" | head -60
RC=${PIPESTATUS[0]}
rm -rf "$OUT"
[ "$RC" = "0" ] && echo "CORE OK"
exit $RC
