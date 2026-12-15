# Block City

Klötzchen-Open-World für Android: Stadt mit gut 3 x 3 km, Autos, Fussgänger, Polizei, Waffen, Shops, Missionen, Jobs und Flugzeuge.
Ich habe das Spiel in einer Nacht mit mehreren Claude-Agents gebaut, nur für den privaten Gebrauch.

## Installieren
1. APK auf dem Handy herunterladen: [dist/BlockCity.apk](https://github.com/MCtaxidriver/Claude/raw/claude/focused-heisenberg-pys5tz/game/dist/BlockCity.apk)
2. Öffnen und „Installation aus unbekannten Quellen“ für den Browser bzw. die Dateien-App erlauben.
3. Bei einem Update einfach die neue APK drüber installieren (gleiche Signatur).

## Steuerung (Touch)
- Links: Joystick zum Laufen und Fahren
- Rechts wischen: Kamera drehen
- FEUER, SPRUNG/BREMSE, E (einsteigen, Shops), WAFFE, KARTE, JOB, II (Pause)

## Bauen
```
cd game
scripts/build-apk.sh        # signierte APK nach dist/BlockCity.apk
scripts/screenshot.sh 5 /tmp/shot.png   # Desktop-Screenshot (Xvfb)
```
