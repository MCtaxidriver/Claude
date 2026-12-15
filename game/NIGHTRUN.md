# Block City – Nachtlauf (Swarm-Regeln)

Ziel: Open-World-Sandbox im Klötzchen-Stil für Android (APK zum Sideloaden). Eigenes Spiel, eigener Name,
eigene Figuren. Inspiriert vom Genre (Autos, NPCs, Geld, Waffen, Missionen, Polizei, Shops, Flugzeuge),
KEINE Kopie eines bestehenden Spiels (keine fremden Namen, Figuren, Logos, Texte).

Zeitplan (Schweizer Zeit): bis 03:40 durcharbeiten, dann harter Stopp. Nach 04:00 läuft nichts mehr.

## Architektur (game/core/src/main/java/ch/blockcity)
- `GameWorld` – zentraler Zustand: city, player, vehicles, npcs, systems, listeners, money, wantedLevel, toasts.
  Systeme in `registerSystems()` im eigenen Abschnitt eintragen (`// [VEHICLES]` usw.).
- `GameScreen` – Frame: Controls -> world.update -> WorldRenderer -> Hud.
- `UiHooks.install(screen)` – HUD-Overlays (`hud.overlays`) und Touch-Knöpfe (`screen.touch.addButton`) im eigenen Abschnitt.
- `systems/GameSystem` (update + optional render3d), `systems/GameListener` (Ereignisse: onCrime, onActorKilled, ...).
- `city/CityMap` (Raster 384x384 Zellen à 8 m = 3 km), `city/CityGenerator` (prozedural, Seed).
- `entity/Actor` -> `Character` (Mensch) -> `Player`; `Actor` -> `Vehicle` -> `Car`.
  Vorwärts = (sin(yaw), 0, cos(yaw)). Modelle: vorwärts +Z, Boden y=0.
- `render/Models` (Klötzchen-Modelle, Materialien per ID umfärbbar), `render/CityRenderer` (Chunks),
  `render/WorldRenderer`, `render/CameraController`, `render/RenderContext`.
- `input/Controls` (abstrakte Eingaben), `input/TouchControls` (Joystick + Knöpfe), `input/KeyboardControls`.
- `ui/Hud` (Geld, Leben, Sterne, Minimap, Karte, Toasts, Overlays, Marker via `hud.markers`).

## Regeln für alle Agents
1. Nur eigene Dateien anlegen/ändern. Gemeinsame Dateien (GameWorld, UiHooks, Player, Hud, TouchControls, Models)
   nur minimal und gezielt ändern, vorher frisch lesen, nie ganze Datei überschreiben.
2. Code muss immer kompilieren. Prüfen mit `game/scripts/check-core.sh` (javac, ~5 s).
   Fehler in fremden Dateien: 30-60 s warten und erneut prüfen, nicht selbst reparieren.
3. Kein Gradle-Build und kein Git-Commit/Push durch Agents. Das macht der Lead.
4. Performance fürs Handy: wenig Objekte pro Frame, keine Allokationen im Update-Loop, Sichtweite beachten,
   NPCs/Autos nur im Umkreis des Spielers simulieren (Spawn/Despawn).
5. Texte im Spiel auf Deutsch (Schweizer Schreibweise, ss statt ß), Währung CHF.
6. Keine externen Assets (kein Download). Alles aus Klötzen/Code generieren. Sounds optional per Code-Synthese.
7. Desktop-Screenshot zum Prüfen: `game/scripts/screenshot.sh` (falls vorhanden, sparsam nutzen, CPU ist knapp).

## Lead-Plan ab 23:00 (Tempo drosseln: Limit war mit 8 Opus-Agents in 15 min weg)
- Immer nur 2 Agents gleichzeitig, Modell Sonnet. Lead meldet sich nur alle ~10 min (sleep 540).
- Welle 1 (23:05-00:20): Fahrzeuge/Verkehr + Fussgänger/Kampf
- Welle 2: Polizei/Fahndung + Missionen/Jobs/Shops/Speichern (Teilcode in police/, missions/, economy/)
- Welle 3: Flugzeuge/Heli (Teilcode aircraft/) + UI/Menüs/Audio (Teilcode ui/Settings, audio/Synth)
- Welle 4: Stadt-Grafik/Tag-Nacht + Bugfix/Balancing-Pass
- Nach jeder Welle: scripts/integrate.sh "Text" (Build, APK, Commit, Push)
- 03:40 harter Stopp: Agents stoppen, Trigger löschen, /root/.claude/nightrun-active löschen.

## Balancing
Fahrzeuge (km/h Spitze, Beschleunigung a0 m/s^2 mit Abregelung bei hoher Geschwindigkeit; Lenkung nimmt mit Tempo quadratisch ab):
Pico 140/3.9 (0-100 ca. 9 s), Limousine 150/4.3, Kombi 150/4.0, Blitz GT 200/6.5 (0-100 ca. 5 s), Orkan R 250/8.3,
Praesident 190/4.7, Gaemse 160/3.6, Pickup 150/3.4, Kastenwagen 130/3.0, Lastwagen 100/1.8, Bus 85/1.5,
Streifenwagen 170/5.2, Ambulanz 140/3.4, Feuerwehr 105/1.9, Toeff 170/6.1. Traffic-KI nutzt eigene Zielgeschwindigkeit (max 60 % bzw. 9-15 m/s).
Polizei: 1 Stern = Verhaftung (Beamter 2 s neben stehendem Spieler), kein Schuss; 2 = Schuesse (Streuung x2.4, 3.8 Schaden, ca. 1.5 s Takt);
3 = Rammen, mehr Einheiten; 4 = Strassensperren, Streuung x1.15; 5 = Heli, Streuung x0.8, 6.5 Schaden. Weste absorbiert 70 %.
Kosten: Spital 10 % (min 100, max 3000), Verhaftung 15 % (min 50, max 5000), Waffen bleiben erhalten.
Waffen (Preis): Schlaeger 150, Pistole 400, MP 1500, Schrot 2200, Sturmgewehr 4000, Sniper 6000, Rakete 12000, Granate 1000, Weste 250.
Einkommen: Start 500 CHF; Fussgaenger 5-55 (10 % bis 220); Taxi ca. 40+0.18/m pro Fahrt; Story-Missionen 400-15000 (ca. 35k), Kapitel 2 5000-30000 (ca. 80k).
Immobilien (Einnahmen/Min, Amortisation ca. 2.5 h): Kiosk 15k/100, Waschstrasse 40k/270, Club 110k/730, Hotel 280k/1800.
Wohnungen 45k/90k/160k, Autos 6.5k (Pico) bis 165k (Orkan), Bus 180k.
Neu: VehicleFactory.findSafeSpot (Auto wird automatisch aus Gebaeuden geschoben); Waffen-HUD-Label im Titel/Menue und in Flugzeugen/Booten versteckt.
