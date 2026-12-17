# Block City

Klötzchen-Open-World für Android: Stadt mit gut 3 x 3 km, Autos, Fussgänger, Polizei, Waffen, Shops, Missionen, Jobs und Tuning.
Ich habe das Spiel in einer Nacht mit mehreren Claude-Agents gebaut, nur für den privaten Gebrauch.

## Installieren
1. APK auf dem Handy herunterladen: [dist/BlockCity.apk](https://github.com/MCtaxidriver/Claude/raw/claude/focused-heisenberg-pys5tz/game/dist/BlockCity.apk)
2. Öffnen und „Installation aus unbekannten Quellen“ für den Browser bzw. die Dateien-App erlauben.
3. Bei einem Update einfach die neue APK drüber installieren (gleiche Signatur).

## Spielinhalt
- Offene Stadt mit Autos, Motorrädern, Booten, Flugzeugen und Helis
- Spezialisierte Händler auf den grossen Inseln: Autohaus, Luxus-Autohaus, Töff-Laden, Bootshändler, Flugzeughändler
- Waffenläden mit 11 Waffen (neu: Katana, Minigun, Revolver) sowie Erste Hilfe, Schutzweste und Granaten. Dazu Kleiderläden und eine Tuning-Werkstatt (Motor, Panzerung, Nitro, Lack, Reparatur)
- Aktivitäten: Taxi, Strassenrennen, Pizza-Kurier, Schiessstand, Zombies, Basketball, Bowling
- Handy als Tablet mit 16 Apps: Aufgaben, Mein Auto, Taxi rufen, Anwalt, Aktivitäten, Tastatur, Notizen, Statistik, Cheats, Auto kaufen (das Auto erscheint direkt), Bank, Wetter, Kamera, Casino (Blackjack, Spielautomat, Roulette), Schatzsuche, Immobilien (Mieteinnahmen pro Spieltag)
- Karte mit Symbolen, Filtern (Alle, Shops, Aktivitäten, Wichtig) und Routenanzeige. Der Pfeil zeigt nur bei gewähltem Ziel
- 10 Sehenswürdigkeiten und 4 begehbare Gebäude (Nachtclub, Supermarkt, Feuerwache, Burger-Bude) mit 44 versteckten Geldkoffern, dazu 30 kleine Geldbündel in Parks und Hinterhöfen
- Überfälle: mit Waffe in der Hand vor Bank oder Kleiderladen AUSRAUBEN gedrückt halten. Gibt Geld und Fahndungssterne
- Brunnen, Blumenbeete, Bushaltestellen, Kioske und Werbetafeln auf den Dächern
- Strassenereignisse: Verfolgungsjagd, Bankräuber, Strassenmusiker, Unfall
- Cheats: Unsterblichkeit, unzerstörbares Auto, unendlich Munition, keine Polizei, Geld, Zeit, Mondgravitation
- Spielerleben 200, Fahrzeuge sind deutlich robuster
- Polizei, Banden, Bank, Immobilien, Erfolge

## Steuerung (Touch)
- Links: Joystick zum Laufen, im Auto Pfeile zum Lenken
- Rechts wischen: Kamera drehen
- Türknopf: ein- und aussteigen, Shops betreten
- Im Auto: Tacho oben rechts, GAS und BREMSE, NITRO-Flamme, P als Handbremse, AUSSTEIGEN neben dem Tacho
- Fadenkreuz zielt, FEUER schiesst (auch aus dem Auto), WAFFE, LADEN, SPRUNG
- Minikarte antippen: grosse Karte. Symbol antippen und ROUTE wählen. ZIEL LÖSCHEN (X) unter der Minikarte
- JOB: Aktivitäten, HANDY: Apps, II: Pause

## Bauen
```
cd game
scripts/build-apk.sh        # signierte APK nach dist/BlockCity.apk
scripts/screenshot.sh 5 /tmp/shot.png   # Desktop-Screenshot (Xvfb)
```
