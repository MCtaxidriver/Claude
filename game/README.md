# Block City 2

Ich erkunde in Block City 2 eine Inselwelt von 6,144 × 6,144 km. Die [Versionsnotizen mit Bildern und Testbericht](VERSION2.md) beschreiben die neuen Gebiete, Fahrzeuge und Spielregeln.

## Installieren
1. APK auf dem Handy herunterladen: [dist/BlockCity2.apk](https://github.com/MCtaxidriver/Claude/raw/codex/block-city-2/game/dist/BlockCity2.apk)
2. Öffnen und „Installation aus unbekannten Quellen“ für den Browser bzw. die Dateien-App erlauben.
3. Ich installiere Block City 2 separat. Die bisherige App und ihre Spielstände bleiben auf dem Gerät. Für spätere Updates von Version 2 verwende ich denselben Schlüssel.

## Spielinhalt
- Offene Stadt mit Autos, Motorrädern, Booten, Flugzeugen und Helis
- Spezialisierte Händler auf den grossen Inseln: Autohaus, Luxus-Autohaus, Töff-Laden, Bootshändler, Flugzeughändler
- Jedes Haus hat eine Tür und einen Innenraum, von der Wohnung über das Büro bis zur Lagerhalle. Die Räume entstehen aus 77 Vorlagen. Hochhäuser haben einen Lift mit Stockwerken und Dach, kleinere Häuser eine Treppe
- Ich gehe in den Laden, schaue die Ware an und kaufe sie direkt am Regal. Das gilt auch für Autos, Boote, Flugzeuge, Kleider und Essen
- Ich kaufe Waffen und Munition im Laden, rüste Motor, Panzerung und Nitro in der Werkstatt nach und wähle den Lack im Spritzwerk.
- Missionen gibt es nur in der Handy-App MISSIONEN: drei mittelgrosse Aufträge zur Wahl, immer wieder neue. Lieferung, Fahrgast, Auto zurückholen, Sammeln zu Fuss, Schuldner, Fotoauftrag. Belohnung CHF 300 bis 2500, mit Zeitlimit und Gegnern, wird mit der Zeit schwieriger
- Aktivitäten: Taxi, Strassenrennen, Pizza-Kurier, Schiessstand, Zombies, Basketball, Bowling
- Im Handy finde ich unter anderem meine Garage, den Händlerkatalog, meine Waffen, die Bank, Missionen, Immobilien, das Casino und Egg Race. Ich tippe auf ein Fahrzeug oder eine Waffe, um die Route zum nächsten passenden Händler zu starten.
- Karte mit Symbolen, Filtern (Alle, Shops, Aktivitäten, Wichtig) und Routenanzeige. Der Pfeil zeigt nur bei gewähltem Ziel
- Ich finde Sehenswürdigkeiten, begehbare Gebäude und versteckte Geldkoffer.
- Überfälle: mit gezogener Waffe hineingehen, auf das Personal zielen oder an der Kasse AUSRAUBEN tippen. Danach Kasse leeren und Ware klauen. In der Bank breche ich den Tresor auf, im Polizeiposten eine Zelle. Wachen schiessen zurück und die Polizei kommt ins Haus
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
- SPRUNG unten rechts. Der Türknopf rechts in der Mitte steigt ein und aus, öffnet Haustüren und bedient im Haus, was gelb eingerahmt ist. Bei Kasse, Tresor und Schränken halte ich ihn gedrückt
- Im Auto: Pfeile links, GAS und BREMSE rechts, die Bremsscheibe ist die Handbremse. Tacho oben rechts, Auto-Leben (orange) unter der Minikarte. Schiessen aus dem Auto geht nicht
- Minikarte antippen: grosse Karte. Symbol antippen und ROUTE wählen. ZIEL LÖSCHEN (X) unter der Minikarte
- Handy-Knopf links: Apps und Aktivitäten. II: Pause

## Bauen
```
cd game
scripts/build-apk.sh        # signierte APK nach dist/BlockCity2.apk
scripts/screenshot.sh 5 /tmp/shot.png   # Desktop-Screenshot (Xvfb)
```
