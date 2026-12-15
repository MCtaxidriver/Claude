#!/bin/bash
# Lead-Integration: Compile-Check, APK bauen, committen, pushen. Nutzung: scripts/integrate.sh "Commit-Text"
cd "$(dirname "$0")/.."
MSG=${1:-"Block City: Zwischenstand Nachtlauf"}
for i in 1 2 3 4; do
  if scripts/check-core.sh > /tmp/integrate-check.log 2>&1; then break; fi
  echo "[integrate] Compile-Fehler (Versuch $i), warte 60 s"; head -15 /tmp/integrate-check.log; sleep 60
  [ $i = 4 ] && { echo "[integrate] ABBRUCH: core kompiliert nicht"; exit 1; }
done
if ! scripts/build-apk.sh > /tmp/integrate-apk.log 2>&1; then echo "[integrate] APK-Build fehlgeschlagen"; tail -30 /tmp/integrate-apk.log; exit 1; fi
grep -E "size:" /tmp/integrate-apk.log
cd ..
git add game
git commit -q -m "$MSG

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>
Claude-Session: https://claude.ai/code/session_01DdSMnwB6V5b5Z9r9sK4wZt" || { echo "[integrate] nichts zu committen"; exit 0; }
for i in 1 2 3 4; do git push -q origin claude/focused-heisenberg-pys5tz && break; sleep $((i*4)); done
git log --oneline -1
