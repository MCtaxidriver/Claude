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
