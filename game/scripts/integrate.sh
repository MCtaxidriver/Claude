#!/bin/bash
# Lead-Integration: Compile-Check, APK bauen, committen, pushen. Nutzung: scripts/integrate.sh "Commit-Text"
cd "$(dirname "$0")/.." || exit 1
if [ "$(git branch --show-current)" != "codex/block-city-2" ]; then
  echo "Ich veröffentliche Block City 2 nur von codex/block-city-2 aus." >&2
  exit 1
fi
MSG=${1:-"Ich sichere den Zwischenstand von Block City 2"}
for i in 1 2 3 4; do
  if scripts/check-core.sh > /tmp/integrate-check.log 2>&1; then break; fi
  echo "[integrate] Compile-Fehler (Versuch $i), warte 60 s"; head -15 /tmp/integrate-check.log; sleep 60
  [ $i = 4 ] && { echo "[integrate] ABBRUCH: core kompiliert nicht"; exit 1; }
done
if ! scripts/build-apk.sh > /tmp/integrate-apk.log 2>&1; then echo "[integrate] APK-Build fehlgeschlagen"; tail -30 /tmp/integrate-apk.log; exit 1; fi
grep -E "size:" /tmp/integrate-apk.log
test -s dist/BlockCity2.apk || exit 1
git add -- . || exit 1
git commit -m "$MSG" || exit 1
git push origin HEAD:refs/heads/codex/block-city-2 || exit 1
git log --oneline -1
