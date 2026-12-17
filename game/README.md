# Block City

Klötzchen-Open-World für Android: Stadt mit gut 3 x 3 km, Autos, Fussgänger, Polizei, Waffen, Shops, Missionen, Jobs und Tuning.
Ich habe das Spiel in einer Nacht mit mehreren Claude-Agents gebaut, nur für den privaten Gebrauch.

## Installieren
1. APK auf dem Handy herunterladen: [dist/BlockCity.apk](https://github.com/MCtaxidriver/Claude/raw/claude/focused-heisenberg-pys5tz/game/dist/BlockCity.apk)
2. Öffnen und „Installation aus unbekannten Quellen“ für den Browser bzw. die Dateien-App erlauben.
3. Bei einem Update einfach die neue APK drüber installieren (gleiche Signatur).

## Spielinhalt
- Offene Stadt mit Autos, Motorrädern, Booten, Flugzeugen und Helis
- Waffenladen (Erste Hilfe, Schutzweste, Granaten), Kleiderladen (Hüte, Brillen), Autohaus mit Ausstellungsautos
- Tuning-Werkstatt: Motor, Panzerung, Nitro, Lack, Reparatur
- Aktivitäten: Taxi, Strassenrennen, Pizza-Kurier, Schiessstand, Zombies, Basketball, Bowling
- Handy mit Apps: Mein Auto, Taxi rufen, Anwalt, Aktivitäten, Aufgaben (Tagesaufgaben)
- Polizei, Banden, Bank, Immobilien, Erfolge

## Steuerung (Touch)
- Links: Joystick zum Laufen, im Auto Pfeile sowie GAS und BREMSE
- Rechts wischen: Kamera drehen
- Türknopf: ein- und aussteigen, Shops betreten
- FEUER (Fadenkreuz zielt), WAFFE, LADEN, SPRUNG, NITRO im Auto
- Minikarte antippen: grosse Karte, antippen setzt einen Wegpunkt
- JOB: Aktivitäten, HANDY: Apps, II: Pause

## Bauen
```
cd game
scripts/build-apk.sh        # signierte APK nach dist/BlockCity.apk
scripts/screenshot.sh 5 /tmp/shot.png   # Desktop-Screenshot (Xvfb)
```
