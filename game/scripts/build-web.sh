#!/usr/bin/env bash
# Baut die Browser-Version nach game/web/build/dist. Voraussetzung: Das Desktop-Spiel lief einmal, dann liegen die Klänge in assets/sfx.
set -euo pipefail
cd "$(dirname "$0")/.."
./gradlew -q :core:classes
A=web/build/assets/sfx
rm -rf web/build/assets && mkdir -p "$A" && cp -r assets/sprache web/build/assets/
GDX=$(find ~/.gradle -name 'gdx-1.14.2.jar' | head -1)
java -cp "core/build/classes/java/main:$GDX" ch.blockcity.audio.KlangListe 2>/dev/null | while read -r name ver art; do
  q="assets/sfx/${name}_${ver}.wav"
  [ -f "$q" ] || { echo "fehlt: $q" >&2; continue; }
  d=$(( ($(stat -c %s "$q") - 44) / 2 ))
  sr=$(od -An -tu4 -j24 -N4 "$q" | tr -d ' ')
  # Schleifen bleiben WAV, weil MP3 am Übergang eine Lücke hätte
  if [ "$art" = mp3 ]; then echo "$q $A/$name.mp3" >> web/build/mp3.txt; else cp "$q" "$A/$name.wav"; fi
  LC_ALL=C awk -v n="$name" -v a="$art" -v d="$d" -v s="$sr" 'BEGIN { printf "%s %s %.3f\n", n, a, d / s }' >> "$A/liste.txt"
done
xargs -P 4 -L 1 sh -c 'ffmpeg -nostdin -loglevel error -y -i "$0" -b:a 56k "$1"' < web/build/mp3.txt
rm web/build/mp3.txt
(cd web && ../gradlew -p . gdx_teavm_web_js_build "$@")
