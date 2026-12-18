# Block City

Klötzchen-Open-World für Android: Stadt mit gut 3 x 3 km, Autos, Fussgänger, Polizei, Waffen, Shops, Aktivitäten und Tuning.
Ich habe das Spiel in einer Nacht mit mehreren Claude-Agents gebaut, nur für den privaten Gebrauch.

## Installieren
1. APK auf dem Handy herunterladen: [dist/BlockCity.apk](https://github.com/MCtaxidriver/Claude/raw/claude/focused-heisenberg-pys5tz/game/dist/BlockCity.apk)
2. Öffnen und „Installation aus unbekannten Quellen“ für den Browser bzw. die Dateien-App erlauben.
3. Bei einem Update einfach die neue APK drüber installieren (gleiche Signatur).

## Spielinhalt
- Offene Stadt mit Autos, Motorrädern, Booten, Flugzeugen und Helis
- Spezialisierte Händler auf den grossen Inseln: Autohaus, Luxus-Autohaus, Töff-Laden, Bootshändler, Flugzeughändler
- Waffenläden mit 11 Waffen (neu: Katana, Minigun, Revolver) sowie Erste Hilfe, Schutzweste und Granaten. Dazu Kleiderläden und eine Tuning-Werkstatt (Motor, Panzerung, Nitro, Lack, Reparatur)
- Missionen gibt es nur in der Handy-App MISSIONEN: drei mittelgrosse Aufträge zur Wahl, immer wieder neue. Lieferung, Fahrgast, Auto zurückholen, Sammeln zu Fuss, Schuldner, Fotoauftrag. Belohnung CHF 300 bis 2500, mit Zeitlimit und Gegnern, wird mit der Zeit schwieriger
- Aktivitäten: Taxi, Strassenrennen, Pizza-Kurier, Schiessstand, Zombies, Basketball, Bowling
- Handy als Tablet mit 17 Apps: Aufgaben, Mein Auto, Taxi rufen, Anwalt, Aktivitäten, Tastatur, Notizen, Statistik, Cheats, Auto kaufen (das Auto erscheint direkt), Bank, Wetter, Kamera, Casino (Blackjack, Spielautomat, Roulette), Schatzsuche, Immobilien (Mieteinnahmen pro Spieltag), Missionen
- Karte mit Symbolen, Filtern (Alle, Shops, Aktivitäten, Wichtig) und Routenanzeige. Der Pfeil zeigt nur bei gewähltem Ziel
- 10 Sehenswürdigkeiten und 4 begehbare Gebäude (Nachtclub, Supermarkt, Feuerwache, Burger-Bude) mit 44 versteckten Geldkoffern, dazu 30 kleine Geldbündel in Parks und Hinterhöfen
- Überfälle: mit Waffe in der Hand vor Bank oder Kleiderladen AUSRAUBEN gedrückt halten. Gibt Geld und Fahndungssterne
- Brunnen, Blumenbeete, Bushaltestellen, Kioske und Werbetafeln auf den Dächern
- Strassenereignisse: Verfolgungsjagd, Bankräuber, Strassenmusiker, Unfall
- Cheats: Unsterblichkeit, unzerstörbares Auto, unendlich Munition, keine Polizei, Geld, Zeit, Mondgravitation
- Spielerleben 200, Fahrzeuge sind deutlich robuster
- Polizei, Banden, Bank, Immobilien, Erfolge

## Steuerung (Touch)
- Links: Joystick zum Laufen. Am Rand des Joysticks rennt die Figur
- Rechts wischen: Kamera drehen
- FEUER schiesst zur Bildschirmmitte, AIM schaltet den Zielmodus ein (Schulterkamera, Zoom, Fadenkreuz). Mit Fäusten gibt es kein AIM
- Oben rechts: Waffenfeld mit ◀ ▶ zum Wechseln. Antippen lädt nach, bei leerem Magazin lädt das Spiel selbst
- SPRUNG unten rechts. Der Türknopf rechts in der Mitte steigt ein und aus, betritt Shops und raubt aus
- Im Auto: Pfeile links, GAS und BREMSE rechts, die Bremsscheibe ist die Handbremse. Tacho oben rechts, Auto-Leben (orange) unter der Minikarte. Schiessen aus dem Auto geht nicht
- Minikarte antippen: grosse Karte. Symbol antippen und ROUTE wählen. ZIEL LÖSCHEN (X) unter der Minikarte
- Handy-Knopf links: Apps und Aktivitäten. II: Pause

## Bauen
```
cd game
scripts/build-apk.sh        # signierte APK nach dist/BlockCity.apk
scripts/screenshot.sh 5 /tmp/shot.png   # Desktop-Screenshot (Xvfb)
```
