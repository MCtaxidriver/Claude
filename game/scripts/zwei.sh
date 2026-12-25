#!/usr/bin/env bash
# Zwei Spiele gleichzeitig ohne Bildschirm, sie treffen sich über das Netz. Zum Prüfen vom Mehrspieler.
#
# Nutzung: scripts/zwei.sh <sekunden> <ordner> "<ablauf gastgeber>" "<ablauf gast>"
#   <sekunden>  Zeiten für Bilder, zum Beispiel "20,40"
#   Ablauf      "3:ort,2076,2130;8:auftrag,3;12:karte", Befehle stehen in NetzScenario.
# SERVER=1 nimmt server/stadt_server.py statt dem ersten Spiel als Vermittler.
# SKIP_BUILD=1 nimmt den letzten Stand. Jedes Spiel hat eigene Speicherstände im Ordner.
set -euo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/common.sh"
SECS="$1"; OUT="$(mkdir -p "$2" && cd "$2" && pwd)"
[ "${SKIP_BUILD:-0}" = 1 ] || gradle_locked -q :lwjgl3:installDist
rm -f "$OUT"/a*.png "$OUT"/b*.png; rm -rf "$OUT/home-a" "$OUT/home-b"; mkdir -p "$OUT/home-a" "$OUT/home-b"
starte() { # name netz ablauf
    SKIP_BUILD=1 BLOCKCITY_NOTITLE=1 BLOCKCITY_SCENARIO=netz BLOCKCITY_WINDOW="${BLOCKCITY_WINDOW:-960x540}" LP_NUM_THREADS=1 \
        "$(dirname "${BASH_SOURCE[0]}")/screenshot.sh" "$SECS" "$OUT/$1.png" "BLOCKCITY_NETZ=$2" "BLOCKCITY_ABLAUF=$3" "-Duser.home=$OUT/home-$1" > "$OUT/$1.log" 2>&1
}
if [ "${SERVER:-0}" = 1 ]; then # beide treffen sich auf dem eigenen Server statt beim ersten Spiel
    python3 "$GAME_DIR/server/stadt_server.py" --port 8090 > "$OUT/server.log" 2>&1 & S=$!; trap 'kill $S' EXIT; sleep 1
    starte a 127.0.0.1:8090 "$3" & A=$!; sleep 6
    starte b 127.0.0.1:8090 "$4" & B=$!; wait $A $B || true; exit 0
fi
starte a oeffnen "$3" & A=$!
for _ in $(seq 60); do sleep 1; (exec 3<>/dev/tcp/127.0.0.1/8080) 2>/dev/null && break; done
starte b 127.0.0.1:8080 "$4" & B=$!
wait $A $B || true
grep -hiE "exception|error" "$OUT/a.log" "$OUT/b.log" | sort | uniq -c | head || true
