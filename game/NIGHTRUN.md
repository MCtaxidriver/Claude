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

- Leben (Nachtrun 2): Spieler 200 (+100 %), Autos/Boote/Flugzeuge x5 (+400 %, VehicleFactory.HP_MULT, Boat 300/550/450, Flugzeug 600, Heli 700/900); Erste-Hilfe/Gesundheits-Pickups skalieren mit maxHealth; Polizei/NPC/Banden-Schaden unveraendert. Cheats: Handy > CHEATS (activities/Cheats).
Fahrzeuge (km/h Spitze, Beschleunigung a0 m/s^2 mit Abregelung bei hoher Geschwindigkeit; Lenkung nimmt mit Tempo quadratisch ab):
Pico 140/3.9 (0-100 ca. 9 s), Limousine 150/4.3, Kombi 150/4.0, Blitz GT 200/6.5 (0-100 ca. 5 s), Orkan R 250/8.3,
Praesident 190/4.7, Gaemse 160/3.6, Pickup 150/3.4, Kastenwagen 130/3.0, Lastwagen 100/1.8, Bus 85/1.5,
Streifenwagen 170/5.2, Ambulanz 140/3.4, Feuerwehr 105/1.9, Toeff 170/6.1. Traffic-KI nutzt eigene Zielgeschwindigkeit (max 60 % bzw. 9-15 m/s).
Kleiderladen Accessoires (CHF): Cap 150, Cowboyhut 400, Zylinder 900, Helm 600, Krone 25000; Sonnenbrille 120, Skibrille 300. Einmal kaufen, danach gratis wechseln; gespeichert in SaveSystem.
Polizei: 1 Stern = Verhaftung (Beamter 2 s neben stehendem Spieler), kein Schuss; 2 = Schuesse (Streuung x2.4, 3.8 Schaden, ca. 1.5 s Takt);
3 = Rammen, mehr Einheiten; 4 = Strassensperren, Streuung x1.15; 5 = Heli, Streuung x0.8, 6.5 Schaden. Weste absorbiert 60 %.
Sprungschanzen (activities/Sprungschanzen, 15 Keil-Rampen 12 m lang, 3 m hoch, Schwerkraft 14 m/s^2; Hook Car.integrate -> Sprungschanzen.applyY): Stunt-Bonus CHF 10 pro Meter Weite, x2 bei sauberer Landung (Drehung < 46 Grad); Bestweite pro Rampe nur im Speicher; Karte: POI "ramp" (Typ 19, Aktivitaeten). Test: 28 m/s mit Blitz GT = ca. 26 m, 1.3 s, CHF 530.
Handy: Auto liefern CHF 100, Taxi zum Wegpunkt CHF 2 pro 100 m (min 2, nicht mit Fahndung), Anwalt CHF 500 pro Stern (nicht solange Polizei Sichtkontakt hat).
Tagesaufgaben (Handy: AUFGABEN): 3 gleichzeitig, Belohnung CHF 150-800 (Stunt 150, Rennen-Sieg 800), neue Aufgabe 10 s nach Erledigung.
Kosten: Spital 10 % (min 100, max 3000), Verhaftung 15 % (min 50, max 5000), Waffen bleiben erhalten.
Waffen (Preis / Munitionspaket): Schlaeger 150, Pistole 400 (+36 Schuss 60), MP 1500 (+90 = 120), Schrot 2200 (+18 = 100), Sturmgewehr 4000 (+90 = 200), Sniper 6000 (+15 = 250), Rakete 12000 (+4 = 600), Granate 1000 (+3 = 300, max 10), Weste 500 (absorbiert 60 %), Erste Hilfe 150. Waffenladen zeigt pro Waffe Kaufpreis bzw. "+N = CHF x" Nachfuellung.
Neue Waffen (IDs 9-11, angehaengt): Katana Klinge 800 (Nahkampf, 62 Schaden, Reichweite 3.0, 0.5 s), Minigun Hagel 25000 (9 Schaden, 0.04 s Takt, Magazin 200, Reload 4.5 s, +200 = 900), Revolver Kobold 2800 (70 Schaden, 6 Schuss, +24 = 90). Waffenladen 4x4 Raster.
Einkommen (Stand Nacht 2, Ziel ca. 300-400 CHF/Min mit Minigames, spaeter 600-900 mit Zombie-Wellen/Autoverwertung):
 Schiessstand 8 CHF/Punkt (60 s, Mitte 3 / sonst 1 Punkt, ca. 30-60 Punkte = 250-500 CHF),
 Basketball 18 CHF/Punkt (60 s, ca. 200-350/Runde), Bowling 9 CHF/Punkt (ca. 700-1100/Spiel), Zombie 10+2*Welle pro Kill + 60*Welle Wellenbonus,
 Taxi 70 + 0.3/m + Zeitbonus pro Fahrt (Ambulanz 150 + 0.3/m), Autoverwertung 6-22 % des Neupreises (je nach Zustand, Wunschliste +50 %, Polizeiauto min 3000 x1.4),
 Strassenrennen (7 Checkpoints, Auto noetig): Gold 600 / Silber 350 / Bronze 200 / sonst 50 CHF (~2-3 Min).
 Pizza-Kurier (5 Lieferungen, Vespina gratis, Limit 15 s + 1 s/12 m): 60 CHF/Pizza + bis 40 Trinkgeld (~300-500 pro Runde, ~1.5 Min).
 Fussgaenger 5-55, Immobilien siehe unten. Story-Missionen (falls aktiv) 400-15000.
Meilensteine: nach ca. 10 Min Minigames: Pistole + Munition + Brünig Pico (3000); nach ca. 45 Min: Säntis Gämse 26k / Pickup 18k bzw. Blitz GT 34k (mit Autoverwertung);
 nach einigen Stunden: Präsident 70k, Orkan R 150k, Stadtbus 150k; Flugzeuge: Propeller 90k, Kunstflug 140k, Jet 400k, Heli 220k/350k (Preise nur im Flughafen/Aircraft, nicht im Autohaus).
Autos (Autohaus, CHF): Pico 3000, Limousine 9000, Kombi 10000, Taxi 9000, Vespina 1500, Töff 8000, Blitzrad 12000, Kastenwagen 16000, Pickup 18000, Gämse 26000, Blitz GT 34000, Lastwagen 60000, Präsident 70000, Orkan R 150000, Bus 150000.
Gekaufte Autos werden gespeichert (SaveSystem "mycars": Typ, Farbe, letzte Position) und beim Laden wieder auf die Strasse gestellt; verkauft/zerstoert = weg aus der Liste.
Immobilien (Einnahmen/Min, Amortisation ca. 2.5 h): Kiosk 15k/100, Waschstrasse 40k/270, Club 110k/730, Hotel 280k/1800.
Wohnungen 45k/90k/160k.
Tuning-Werkstatt (CHF): Reparieren 30-600 (nach Schaden), Motor 2500/6000/12000, Panzerung 2000/5000/10000, Nitro 4000 (2 s Schub, 10 s Pause), Lack 800.
HUD-Layout: Alle Knoepfe in Bildschirmhoehen-Einheiten + 3 % sicherer Rand (TouchControls.SAFE/safeX, Hud.safeX()); Texte in PixelFont; obere Knopfreihe (HANDY/JOB/KARTE/II) bei y=0.905H, r=0.06H.
Neu: VehicleFactory.findSafeSpot (Auto wird automatisch aus Gebaeuden geschoben); Waffen-HUD-Label im Titel/Menue und in Flugzeugen/Booten versteckt.
Überfälle (economy/Robbery): Waffe in der Hand + Knopf AUSRAUBEN halten an Bank (12 s, CHF 3000-6000, +4 Sterne) bzw. Kleiderladen/Immobilie (5 s, CHF 300-800, +2 Sterne; 1 Stern beim Start, Rest bei Abschluss); 10 Min Sperre pro Ort; loslassen/weggehen bricht ab. Mit Waffe öffnet der Laden nicht (Waffe wegstecken).
Handy-App IMMOBILIEN (economy/Immobilien, activities/ImmobilienApp): Wohnung Altstadt 25k/400, Loft 60k/1000, Villa 120k/2100, Penthouse 200k/3600, Einkaufszentrum 300k/5300, Hotel am Strand 400k/7000 pro Spieltag (Auszahlung bei Mitternacht, Toast "Mieteinnahmen"); gespeichert in SaveSystem ("immo"). Debug: Szenarien rob (0 Laden, 1 Bank), immo (0, 1 = gekauft + Zahltag).

## Update Dezember (Session 2)
Autos (CHF): Vespina 1200, Pico 2500, Limousine 8000, Taxi 8000, Kombi 9000, Kastenwagen 14000, Blitzrad 15000, Pickup 16000, Gämse 28000, Blitz GT 45000, Lastwagen 55000, Präsident 85000, Bus 120000, Orkan R 220000.
Waffen (CHF): Schläger 100, Pistole 500, Katana 1200, Granate 1500, MP 2500, Revolver 3000, Schrot 3500, Sturmgewehr 7000, Sniper 9000, Rakete 25000, Minigun 50000.
Verkehr: Gewicht x1.6 bis CHF 9000, x0.3 ab 25000, x0.12 ab 60000 (ausser Lastwagen/Bus).
Autoverwertung: 5 % + 10 % x Zustand vom Neupreis, max. 6000, Polizei min. 1500 x1.2, Wunschliste +50 %.
Nitro: jedes gekaufte Auto (EconomySystem.isMine), 2 s, 12 s Pause. Kein Nitro mehr in der Werkstatt.
Optik (VehicleFactory): ab 25k Chromfelgen/Schweller/Doppelauspuff, ab 60k Unterboden-Neon/Chromleiste, ab 120k Doppelstreifen/Leuchtband.
Orte (minigames/Sites, Minigames): je 3 Bowlinghallen, Basketballplätze, Autoverwertungen (Anker: Start, Autohäuser, Spitäler, min. 400 m Abstand). Zombie-Labor (POI "lab", Knopf am Pult), Casino Goldklee (POI "casino", öffnet die Casino-App).

## Update Dezember (Session 2, Runde 2)
Garagen (home/HomeSystem): Startwohnung 1 Platz, Strandhaus 45k 2, Penthouse 160k 3, Villa 90k 4, Anwesen am See 320k 6. Gekaufte Autos gehören immer zu einem Platz (Autohaus und App nur mit freiem Platz). Aussteigen auf dem blauen Garagenplatz parkiert das Auto ein. Zerstört = beschädigt zurück in die Garage. Nach Neustart stehen alle Autos in der Garage.
Handy-App AUTOS (activities/GarageApp): Liste, Hierher bringen (CHF 200), Zurück in die Garage, Verschieben, Verkaufen (50 % vom Neupreis x Zustand, min. 40 %), Auto kaufen (CarShopApp eingebettet). MEIN AUTO und AUTO KAUFEN sind darin aufgegangen.
Polizei: Schiessen allein gibt keine Fahndung mehr, erst Treffer auf Menschen (Pedestrian.damage). Strassenereignisse und Auto-Taxi-Job aus.
Marker: MarkerRenderer.pillar zeichnet nur noch einen Bodenpunkt. Schiessstand: Scheiben fest vor dem Stand, Abbruch ab 12 m, Ergebnis schliesst nach 5 s, X-Knopf oben rechts (zombieEnd).

## Update Dezember (Session 2, Runde 3)

- Häuser: Jedes Haus ist jetzt ein eigenes, begehbares Gebäude mit Bett, Garderobe, Möbeln und Garage (HouseBuilder). Auf der Karte haben eigene Häuser, Häuser zum Kaufen und Mietobjekte eigene Symbole.
- Start: Ich spawne im zuletzt besuchten Haus. Mit mehreren Häusern frage ich beim Start, wo es losgehen soll.
- Immobilien heissen jetzt Mietobjekte, damit man sie nicht mit den eigenen Häusern verwechselt.
- Welten: Es gibt 5 Welten (Worlds.java). SPIELEN öffnet die Weltenliste, dort erstelle ich eine neue Welt mit Cheats an oder aus, lade oder lösche eine bestehende. Im Pausemenü führt HAUPTMENÜ zurück. Welt 1 übernimmt den alten Spielstand. Ein Weltwechsel startet die App neu (Android), damit nichts aus der alten Welt hängen bleibt.
- Nicht auf dem Handy getestet: der Neustart beim Weltwechsel.

## Update Dezember (Session 2, Runde 4)

- Häuser: Das Dach ist ganz geschlossen und verschwindet, sobald ich im Haus stehe.
- Knöpfe: Nitro sitzt über der Handbremse. Im Hochformat skaliere ich die Knöpfe kleiner. TouchControls prüft jetzt bei jedem Frame, ob sich sichtbare Knöpfe überdecken, und schreibt das ins Log ("[UI] Knoepfe ueberlappen"). Getestet in 1280x720, 1600x720, 405x720 und 720x1280.
- Pausemenü: nur noch WEITER, EINSTELLUNGEN, HILFE, STATISTIK, HAUPTMENÜ. Die Erfolge sind jetzt eine App im Handy.
- Handy: AUFGABEN heisst jetzt TAGESZIELE. AUTOS und MIETOBJEKTE haben endlich ein Symbol.
- Boote: Jedes Boot kann man nur einmal kaufen, gekaufte holt man beim Bootshändler gratis her. Neu gibt es die Yacht Seestern (CHF 150'000, 10 m). Gratis-Boote am Hafen gibt es keine mehr.
- Karte: Spritzwerke haben ein eigenes violettes Symbol statt dem Haus-Symbol.
- Brücken: Bei schrägen und kurvigen Brücken fehlten Brückenkacheln, Autos prallten dort wie an einer Wand ab (auch die NPC-Autos). Über Wasser rastere ich jetzt breiter. Die Debug-Ausgabe "[CITY] Brückenlücken" zählt Wasser auf der Fahrbahn: vorher 581, jetzt 0.
- Flughafen: Am Flughafen tauchen keine Fussgänger mehr auf. Flugzeuge und Helis kauft man nur einmal und holt sie beim Händler gratis aufs Vorfeld.

## Update Dezember (Session 2, Runde 5)

- Waffen: einfache, einheitliche Namen (Knüppel, Pistole, Revolver, Maschinenpistole, Schrotflinte, Sturmgewehr, Scharfschützengewehr, Panzerfaust, Granaten, Katana, Minigun), gleich in Laden, App und Anzeige. Jeder Waffenladen führt nur 4 Waffen (WeaponShops.java). Im Laden 20 % günstiger als in der neuen App WAFFEN, die alles liefert und anzeigt, welcher Laden die Waffe führt. Hat man die Waffe schon, kauft man Munition.
- Autos: im Autohaus 20 % günstiger als in der App AUTOS, die App zeigt Händlertyp und Ladenpreis. Lieferung per App ist im Preis drin.
- Minikarte: Polizei (auch Streifenwagen) rot, Banden gelb, Zombies grün. Bandenreviere sind auf der Karte in Bandenfarbe getönt und beschriftet.
- Immobilien-App: drei Reiter, GELD: MIETOBJEKTE, GELD: GESCHÄFTE, WOHNEN: HÄUSER (bringen kein Geld). Einnahmen einheitlich pro Spieltag (1 Tag = 20 Minuten).
- Geld: Ich habe die Einnahmen an die Preise angepasst. Ziel ca. CHF 20'000 bis 40'000 pro Spielstunde mit Missionen, Mietobjekte und Geschäfte amortisieren sich in ca. 2.5 Stunden. Missionen CHF 1'000 bis 9'000 (gut sichtbar in der App), Rennen bis 3'000, Pizza ca. 2'000 pro Runde, Taxi 300 bis 1'500, Tagesziele 500 bis 2'500.

## Session 2, Runde 6

- Speichern nur noch von Hand: Geld, Käufe, Häuser und Garagen speichere ich nur, wenn man im Handy die neue App SPEICHERN öffnet und JETZT SPEICHERN tippt. Kein Autospeichern mehr, auch nicht beim Wechsel in den Hintergrund oder über HAUPTMENÜ. Das Pausenmenü zeigt, wann zuletzt gespeichert wurde.
- Rekorde, Erfolge, Tagesziele, Bandenrespekt und entdeckte Orte speichern sich weiterhin selbst.
- Taxi (Handy-Fahrt und Taxi rufen) gibt es nur noch ohne Fahndung, ohne Streit mit einer Bande und nicht während der Zombie-Apokalypse. Das Handy sagt jeweils, warum kein Taxi kommt.
- Banden: Nur im Revier sein provoziert keine Bande mehr. Angriff nur noch bei Zielen, Schiessen in der Nähe oder Verletzen.
- NPCs (Passanten, Banden, Polizei, Zombies) kommen nicht mehr in Wohnhäuser und Garagen (eigene Sperrzonen nur für NPCs). Hauswände und Wahrzeichenwände blockieren jetzt Sichtlinie und Kugeln, vorher schossen Banden durch die Wand.
- Waffen teurer: im Laden CHF 5'000 (Knüppel) bis 20'000 (Minigun), in der App 25 % mehr. Munition kostet doppelt so viel wie vorher.
- Tuning-Werkstatt: Im Auto zeigt der Knopf vor der Werkstatt jetzt TUNING statt AUSSTEIGEN (vorher sah man nicht, dass es dort etwas gibt). Zu Fuss erklärt die Werkstatt, dass man mit dem Auto hineinfahren muss. Reparatur kostet jetzt bis 12 % vom Neupreis (mindestens CHF 1'500 bei Totalschaden).
- Garage: Jedes Auto zeigt den Zustand in Prozent. Man kann es dort rausholen oder reparieren lassen (25 % teurer als in der Werkstatt). Getestet: ein Auto mit 40 % kommt mit 40 % wieder aus der Garage.
- Keine Gratis-Flugzeuge und Helis mehr am Flughafen und auf den Dächern. Fliegen geht nur noch mit gekauften Fliegern (Flugzeughändler oder App). Die Helipads bleiben stehen.
- Jede Tuning-Werkstatt hat eine sichtbare Einfahrt: oranger Ring am Strassenrand und Säule. Dort anhalten, dann zeigt der Knopf TUNING.
- Neue Welt: zwei klare Knöpfe ERSTELLEN: OHNE CHEATS und ERSTELLEN: MIT CHEATS statt eines Umschalters, der beim Tippen auf AN sprang. In Welten ohne Cheats funktionieren auch die Tastatur-Codes nicht mehr. Getestet: neue Welt nach Neustart mit cheatsOn=false.
- Fix Weltwechsel auf Android: libGDX speichert mit apply() im Hintergrund, der harte Neustart (Runtime.exit) hat das abgebrochen. Darum ging eine neu erstellte Welt verloren. Jetzt schreibe ich vor dem Neustart alle Preferences mit commit() fest.
- Geldsystem neu (viel knapper): Ziel ca. CHF 6'000 bis 10'000 pro Stunde mit Missionen, Minispiele sind Taschengeld. Basketball 5 pro Punkt, Bowling 1 pro Punkt, Schiessstand 3 pro Punkt, Rennen Gold 800, Pizza ca. 400 pro Runde, Taxi 100 bis 400, Autoverwertung höchstens 2'500, Zombies 2 plus Welle pro Zombie. Missionen 300 bis 3'000, Story-Missionen etwa ein Drittel. Überfälle Bank 2'500 bis 4'500, Laden 300 bis 600. Stunts 150, Sprungschanzen 3 pro Meter und nur alle 2 Minuten pro Schanze (vorher endlos wiederholbar). Tagesziele, Strassenereignisse, Zwerge und Geldkoffer etwa ein Drittel. Bankzins 0.05 % pro Minute (höchstens 250, vorher 1 % pro Minute). Mietobjekte und Geschäfte amortisieren sich erst nach ca. 8 Stunden. Münzwurf im Casino zahlt 1.9-fach.
- Karte: Überlappende Symbole blendete ich bisher aus (darum fehlte z.B. die Autoverwertung, obwohl sie in der Legende stand). Jetzt schiebe ich sie daneben, mit einer kurzen Linie zum echten Ort, und man kann sie dort antippen.
- Karte: Die namenlosen Punkte waren Startpunkte der Strassenrennen, Stunt-Rampen und doppelte Marker von Orten mit Symbol. Strassenrennen haben jetzt ein Zielflaggen-Symbol (Legende: Aktivitäten), Stunt-Rampen das Rampen-Symbol. Doppelte Punkte und Gartenzwerg-Hinweise zeige ich auf der grossen Karte nicht mehr.
- Springen: nur noch beim Drücken (vorher hüpfte die Figur beim Halten dauernd), ein Tipp wird kurz gepuffert und an Kanten gibt es etwas Kulanz, damit Sprünge auf unebenem Boden nicht verloren gehen. Im Wasser kein Springen mehr.
- Rennen und Pizza: Das Ergebnisfenster hat jetzt einen echten FERTIG-Knopf (vorher stand dort "ENDE-KNOPF", den es nicht gab, und das Pizza-Ergebnis ging nie zu). Es schliesst sich nach 10 bzw. 8 Sekunden auch selbst. Der Abbrechen-Knopf heisst jetzt ENDE und liegt im Auto links neben der Lenkung, vorher war er unter dem Tacho versteckt.
- Taxi, Ambulanz, Paketdienst: Der Hinweis nannte einen JOB-Knopf, den es auf dem Handy nicht gibt. Jetzt startet man die Schicht über Handy, AKTIVITÄTEN. Ambulanz-Dienst und Paketdienst waren auf dem Handy vorher gar nicht startbar.

## Absturz beim Bandenkampf
Ursache: libGDX-Arrays erlauben nur zwei verschachtelte for-each-Schleifen. Ein getöteter Gangster löst onActorKilled aus, das zahlt Geld (onMoneyChanged), darin sucht ein System per system(...) ein anderes. Das ist die dritte Ebene und wirft "#iterator() cannot be used nested". Ich habe die Listener-Schleifen, system() und nearestVehicle in GameWorld auf Index-Schleifen umgestellt und beim Start Collections.allocateIterators eingeschaltet, damit keine Liste mehr diesen Fehler werfen kann.

## Ego-Perspektive (First Person)
Ich habe eine Ego-Perspektive eingebaut. Der runde Knopf oben neben der Minimap schaltet um (Aufschrift 1P oder 3P, am PC Taste V), die Wahl bleibt gespeichert. Zu Fuss sitzt die Kamera auf Augenhöhe, die eigene Figur ist ausgeblendet, die Waffe hängt rechts unten im Bild und das Fadenkreuz ist immer sichtbar. Im Auto sitzt die Kamera auf Fahrerhöhe mit der Motorhaube im Bild, auf Motorrad und Boot am Kopf des Fahrers. Nach dem Umschauen schwenkt die Sicht im Fahrzeug von selbst nach vorn. Beim Tod und bei Minigames mit fester Kamera bleibt die normale Kamera.

## Minimap ohne namenlose Punkte
Auf der Minimap klebten Marker ohne Symbol als farbige Punkte am Rand (nächste Mission, Minigame-Orte, Rampen, Aktivitätsziele). Ich zeige Marker jetzt nur noch im sichtbaren Ausschnitt und als Stecknadel. Liegt an der Stelle schon ein Ort mit Symbol, fällt der Marker ganz weg. Den Weg zu Zielen ausserhalb zeigt die GPS-Route. Auf der grossen Karte sind die Ziele ebenfalls Stecknadeln. Rote, gelbe und grüne Punkte für Polizei, Gangster und Zombies bleiben.

## Gartenzwerge und Schutzweste entfernt, Geldkoffer selten
Ich habe die 50 Gartenzwerge entfernt. Die Tagesaufgabe "Finde 2 Gartenzwerge" heisst jetzt "Finde einen Geldkoffer". Aus den Erfolgen Zwerg-Fan und Zwerg-Meister wurden Schatzsucher (5 Koffer) und Schatzkönig (alle Koffer). Die Story-Mission mit den Zwergen sammelt jetzt Geldsäcke ein. Die Schutzweste gibt es nicht mehr: Sie ist aus dem Waffenladen, von den Polizeiwachen, aus den Parks und aus dem Cheat 5150 entfernt, und alte Spielstände starten ohne Weste. Statt 44 Geldkoffern gibt es nur noch 16, weit über die Stadt verteilt, und die 30 Geldbündel sind weg.

## Revier-Namen auf der Karte
Die roten Revier-Namen lagen über Symbolen und Ortsnamen. Ich zeichne sie jetzt zuletzt und nur an einer freien Stelle nahe der Bezirksmitte (auch nicht unter der Filterleiste). Ist nirgends Platz, lasse ich den Namen bei diesem Zoom weg.

## Eindeutige Kartensymbole
Mehrere Orte teilten sich ein Symbol: Casino und Zombie-Labor liefen als Wahrzeichen (Stern), Bank und Geschäft hatten dieselbe Münze, Flughafen und Flugzeughändler dasselbe Flugzeug, Mein Haus und Haus zu kaufen dasselbe Haus, Tuning und Spritzwerk denselben Schlüssel, Sprungschanze und Stunt-Rampe denselben Keil. Jetzt hat jeder Ort ein eigenes Symbol und einen eigenen Eintrag in der Legende: Casino (Karte und Würfel, grün), Zombie-Labor (Totenkopf), Stunt-Rampe (oranger Keil mit Stern), Geschäft (Ladenfront mit Vordach), Flughafen (Kontrollturm), Haus zu kaufen (Haus mit Verkaufsschild), Spritzwerk (Spraydose).

## Autoverwertung billiger, Tausender-Zeichen
Ein Föhn Blitz GT brachte in der Autoverwertung 3750 CHF (Deckel 2500 plus 50 % Wunschliste). Das war zu viel für ein geklautes Auto. Jetzt zahlt der Hehler 0.4 bis 1.2 % des Neupreises, höchstens 340 CHF, mit Wunschliste etwa 500 CHF. Polizeiautos bringen mindestens 180 CHF. Ausserdem zeigte das Handy "14□168 CHF", weil die Schweizer Sprache ein anderes Tausender-Zeichen liefert. Ich formatiere Beträge jetzt unabhängig von der Handy-Sprache.

## Überfälle, Spital, Polizeiposten, Tankstelle, Spritzwerk
- Bank: Der Überfall gibt sofort beim Start 5 Sterne, bringt 500 bis 1500 CHF und ist pro Bank alle 20 Minuten möglich.
- Polizeiposten: Ein blauer Kreis liegt vor dem Eingang. Mit Waffe in der Hand den Knopf BEFREIEN 8 Sekunden halten. Das gibt sofort 5 Sterne, der Häftling zahlt 500 bis 1000 CHF, 20 Minuten Sperrfrist.
- Läden: Kleiderladen, Tankstelle, Autohaus, Luxus-Autohaus, Töff-, Boots- und Flugzeughändler und die Tuning-Werkstatt lassen sich mit Waffe ausrauben (5 s, 100 bis 500 CHF, 1 bis 2 Sterne, 10 Minuten Sperrfrist).
- Spital: Ein roter Kreis liegt vor dem Eingang. HEILEN kostet 80 CHF für volle Gesundheit, aber nur ohne Fahndung. Die Gratis-Pakete beim Spital habe ich entfernt.
- Tankstelle: Jetzt ein Shop ohne Benzin. Sandwich +25 % (40 CHF), Kebab-Menü +60 % (100 CHF), Energydrink und Riegel +100 % (150 CHF). Das ist teurer als im Spital, geht aber auch mit Fahndung.
- Spritzwerk: Ein violetter Kreis liegt vor der Einfahrt, mit Hinweis im Auto. Es funktioniert nur bis 3 Sterne, damit Bank und Befreiung schwer bleiben. Ausserdem habe ich einen Fehler behoben: Die neue Farbe wurde sofort wieder überschrieben, jetzt bleibt sie.

## GPS-Pfeil direkt, Strassenrennen gegen die Uhr
Der 3D-Pfeil zeigte auf den nächsten Punkt der Strassenroute und drehte deshalb oft zur Seite. Jetzt zeigt er immer in Luftlinie aufs Ziel, auch bei Rennen und Aufträgen. Die Route auf der Karte folgt weiter den Strassen. Beim Strassenrennen habe ich die Gegner und die Anzeige "Platz 1/3" entfernt. Es ist jetzt ein reines Rennen gegen die Uhr. Unter der Zeit steht, bis wann es noch Gold, Silber oder Bronze gibt. Die Auszahlung beträgt neu 400 / 250 / 120 CHF (vorher 800 / 450 / 250 plus Siegbonus). Das zufällige Strassenrennen-Ereignis gibt 200 statt 400 CHF. Die Tagesaufgabe heisst "Hol Gold im Strassenrennen".

## Egg Race auf dem Handy
Ich habe auf der zweiten Handyseite Egg Race eingebaut. Ich springe mit einem Tipp, tippe in der Luft für den zweiten Sprung und ducke mich unter Schildern. Weisse Eier zählen einfach, braune fünffach. Ich behalte den Rekord während der Spielsitzung. Ich habe den Core kompiliert und mit einem simulierten Lauf beide Eierwerte, Hürden, Ducken, Pause, Kollision und Neustart geprüft. Ohne Android-SDK konnte ich keine APK bauen oder die Touchsteuerung auf dem Handy testen.

## Android-Update für Egg Race
Ich habe die 24 Tondateien aus der bisherigen APK für den Bau wiederhergestellt und die neue APK signiert. Ich habe den Core kompiliert, den Aufruf von Egg Race im Handy der fertigen APK geprüft und Paketname, Signaturzertifikat, Tondateien und native Bibliotheken mit der bisherigen APK verglichen. Ich habe die Installation auf Android noch nicht getestet.

## Ich trenne Block City 2 ab
Ich habe die App mit eigener Kennung und dem bisherigen Schlüssel gebaut. Ich habe alle 24 Töne aus der alten APK gesichert. Ich habe Paketnamen, Versionsnummer, Beschriftung und Signatur geprüft.

## Ich erweitere die Inselwelt auf 768 Zellen
Ich habe Seeburg, Tannfels, Eisenau, Kornried und Westfeld mit zwei Anschlüssen an das alte Netz gebaut. Ich habe bei fünf Startwerten je 58 neue Zielpunkte über den Strassengraphen geprüft und keine Lücke in den Brücken gefunden. Bei 9001 fehlte eine alte Wüstenwerkstatt. Die Passstrasse folgt wie alle Strassen dem ebenen Fahrmodell. Ich habe die Kartentextur auf einen Pixel pro Zelle begrenzt und prüfe nur sichtnahe Chunks.

## Ich gebe den Orten eigene Grundstücke
Ich habe die Hausgaragen, Sportplätze, Hallen, das Labor, das Casino, die Autoverwertung und die Werkstätten an Strassen gesetzt. Ich halte die Zufahrt frei und zeichne die Hofmauern in den nahen Chunks. Ich habe die Dächer, Schaufenster, Balkone, Silos und die Promenade im Desktopspiel angeschaut. Bei fünf Startwerten habe ich alle 59 neuen Ziele über das Strassennetz erreicht und keine doppelt belegte Gebäudezelle gefunden. Ich habe die Werkstatt auf der Wüsteninsel bei der Standortsuche berücksichtigt.

## Ich erweitere den Fuhrpark
Ich habe Flink, Kurier, Brise, Grat, Fernweh und Keil S eingebaut. Ich habe die Spiegel, Felgen, Leuchten und die Höhe der Fahrerkamera angepasst. Ich habe jedes Modell im Desktopspiel über die Kauffunktion erworben, eingelagert, gespeichert und nach einem Neustart aus der Garage geholt. Ich habe jedes Auto auf der Piste beschleunigt und die Aussenansicht und die Sicht vom Fahrersitz geprüft. Ich habe die Auswahl für Verkehr und Händler mit einem festen Zufallswert geprüft. Ich habe dabei die Garagendaten geprüft, den Kontostand speichert dieses Testszenario nicht.

## Ich korrigiere die Kartenübersicht und die Aktionstaste
Ich lasse beim Herauszoomen oben Platz für die Filter. Ich habe den ganzen Inselbogen und die getrennten Knöpfe am Basketballplatz auf neuen Bildern geprüft. Mit dem neuen Kartentest prüfe ich bei fünf Startwerten zusätzlich die begehbaren Zellen vom Start bis zu allen neuen Landzielen. Ich prüfe bei den Booten die Wasserzellen. Beide JUnit-Tests bestehen.

## Ich überarbeite Spritzwerk, Nitro und Überfälle
Ich habe die zehn Lackfarben ins Spritzwerk verschoben. Ich habe im Desktopspiel von 1000 CHF ohne Fahndung 300 CHF und mit zwei Sternen 500 CHF bezahlt. Bei fünf Sternen habe ich die Absage geprüft. Ich habe in einem fremden Auto Nitro für 500 CHF eingebaut und den Schub ausgelöst. Ich habe bei einem Kleiderladen sofort drei Sterne und 300 CHF Beute sowie beim Start des Banküberfalls fünf Sterne gesehen.

## Ich spare Speicher bei den Kartendaten
Ich lese die Höhe am Gebäude ab und speichere nur belegte Zellen für die Kollision mit Strassenobjekten. Ich habe die Höhen in fünf Welten mit JUnit geprüft und den achtsekündigen Desktoplauf wiederholt. Am Ende meldete der Profiler 21 statt 30 MB Java-Heap. Ich habe jeweils 25 geladene Chunks gesehen.

## Ich mache die Handylisten zu Wegweisern
Ich habe den Onlinekauf für Fahrzeuge und Waffen entfernt. Ich zeige den Ladenpreis, den Bestand bei Waffen und das nächste passende Geschäft. Ich habe beide Listen im Desktopspiel angeschaut und je eine Route ausgelöst. Das GPS fand den Töff-Laden Rocky und Waffen Bruno. Das Testguthaben blieb in beiden Fällen gleich.

## Ich trenne Online-Casino und Casino Goldklee
Ich berechne am Handy pro Einsatz 5 % Gebühr und runde auf ganze Franken. Im Gebäude entfällt die Gebühr. Ich habe bei einem erzwungenen Gewinn mit 100 CHF Einsatz je 200 CHF Auszahlung geprüft. Online blieben 95 CHF Gewinn, vor Ort 100 CHF. Ich habe ausserdem den Automaten, Roulette und acht Blackjack-Hände im Desktopspiel laufen lassen.

## Ich halte den Blick beim Spielstart frei
Auf dem ersten Startbild verdeckte die Hauswand die Figur. Ich starte jetzt auf der Einfahrt und prüfe die Kameradistanz auch gegen die Wände begehbarer Gebäude. Ich habe das Tutorial und beide Ladenrouten vom neuen Startplatz aus angeschaut. Ich nutze beim Core-Test den konfigurierten Gradle-Cache und lasse das Integrationsskript nur auf dem neuen Branch laufen. Ich habe die Shell-Syntax geprüft.

## Ich veröffentliche die signierte Version 2.0
Ich habe die beiden JUnit-Tests erneut ausgeführt, die aktuelle APK gebaut und die Kennung, den Provider, den Signaturschlüssel sowie die Inhalte der fertigen APK geprüft. Alle 24 Töne und vier nativen Bibliotheken stimmen mit der alten APK überein. Ich habe den Leistungsvergleich, die Bilder, meine Entscheidungen und die offenen Handytests in VERSION2.md festgehalten.

## Ich begrenze die Fussgänger auf bewohnte Gebiete
Ich nutze Trottoirs, Plätze und die markierten Übergänge. Ich prüfe das Kamerabild auch beim Platzieren an Bänken und Haltestellen. Ich habe die Dichte für fünf Karten geprüft. Im Desktopspiel erschienen zwei Beamte und zwei Polizeiautos sowie im Bandentest fünf Gegner. Die Taxi-Mission nahm Fahrgäste mit. Ich habe die Desktop-Bildserie für die Inselprüfung eingerichtet und den Android-Versionscode auf 2 erhöht.

## Ich zeichne die Küsten der fünf neuen Inseln neu
Ich habe die neuen Küsten aus überlappenden Landzungen mit dem Geländerauschen der Hauptinsel geformt. Zwischen Eisenau und Kornried verläuft jetzt ein Meeresarm. Ich habe die Gesamtkarte angesehen, Küstenfelsen und Strände angelegt und die Routen, Gebäude, Liegeplätze und Brücken auf fünf Karten geprüft.

### Runde 2, Westfeld

Ich habe das Vorfeld von 3915 auf 840 Zellen verkleinert, den Rollweg mit der Piste verbunden und sechs Stände mit zwei benutzbaren Maschinen gebaut. Ich habe den Tiefenfehler im Luftbild und einen Fehler beim Aufsetzen behoben. Im Desktoptest westflug habe ich die Propellermaschine vom Stand auf die Piste gesetzt, bin mit Gas und Höhenruder auf 12 m gestiegen, auf derselben Piste gelandet und bis zum Stillstand gebremst. Ich habe die Zufahrt mit der neuen Fuhrparkprüfung und die Insel im Desktopspiel kontrolliert.

### Kornried

Ich habe unterschiedlich grosse Felder, Feldwege, Baumreihen und Hecken angelegt. Ich habe Scheunen, Silos, Windräder, Strohballen und Traktoren in Hofgruppen gesetzt. Beim Blick von der Oststrasse habe ich zwei falsch gesetzte Felsen gefunden und die Uferprüfung korrigiert. Ich habe die acht Ansichten auf Augenhöhe und die Luftbilder nach der Korrektur kontrolliert und beide Testklassen ausgeführt.

### Tannfels

Ich habe einen Bach mit zwei Holzbrücken, Waldgruppen, Hütten, eine Sägerei, Seilbahnstationen und eine offene Galerie am Pass gebaut. Ich habe die Kontur der Felsen und die Anschlüsse der Strassen in Kurven überarbeitet. Bei der Bildkontrolle habe ich die Laternen unter der Galerie entfernt und die Sicht auf die Gondel freigehalten. Ich habe zehn Bodenansichten, ein Nahbild der Seilbahn, zwei Luftbilder und die Tests für Wege und Fuhrpark verwendet. Die Strasse steigt in diesem Stand noch nicht.

### Seeburg

Ich habe die Uferstrasse um Vororte, Villen auf Sockeln, Aussichtspunkte, Camping, Reben, einen Strand und einen Leuchtturm ergänzt. Nach den ersten Bildern habe ich den Strand bis zum Wasser geführt und die leere Promenade mit kleinen Kiosken und Holzstegen ausgestattet. Ich habe zehn Bodenbilder und zwei Luftbilder geprüft. Im Inseltest prüfe ich für fünf Startwerte zusätzlich den Wasserweg von allen drei Bootsplätzen zum Meer und die Strasse vor allen fünf Garageneinfahrten.

### Eisenau

Ich habe einen Güterhof mit drei Gleisen, Wagen und Portalkranen, Containerplätze, Kieswerke, Tanks und Hochkamine gebaut. In der ersten Bildserie sah ich einen blauen Spalt neben dem Trottoir. Ich schliesse nun die Höhenunterschiede am Rand jeder erhöhten Bodenzelle der neuen Inseln. Eine Kamera lag in der Kieshalde. Ich habe sie vor die Halde versetzt und neun Bodenbilder und zwei Luftbilder erneut geprüft. Beide Testklassen sind durchgelaufen.

### Höhenversuch und Abschluss der zweiten Runde

Ich habe auf dem lokalen Zweig codex/block-city-2-hoehen zwei Kuppen erprobt. Die erste Variante hob Wasserzellen an. In der zweiten bin ich mit Verkehr über die Kuppe durch die Galerie gefahren. Bei 599,351 sah ich unter einem Felsen hindurch. Ich habe rechnerisch bis zu 1,57 m Abstand an der Unterkante und Missionspunkte bis zu 13,28 m unter dem Boden gefunden. Ich habe den Versuch nicht übernommen.

Ich habe auf codex/block-city-2 die 52 Nahaufnahmen wiederholt und die Gesamtkarte neu aufgenommen. Ich habe in Westfeld Start, Landung und Stillstand bestätigt. Ich habe Polizei, fünf Bandenmitglieder und die Aufnahme des Fahrgasts im Taxi geprüft. Für fünf Startwerte fand ich jeweils 59 erreichbare Ziele und keine Brückenlücken. Beide Testklassen liefen erneut durch. Ich habe die APK mit Versionscode 2 gebaut, den Signaturschlüssel mit der alten APK verglichen und alle 24 Töne, vier Varianten der nativen Bibliothek und die neuen Ortsmodelle im Paket geprüft. Ich habe kein Android-Gerät zum Testen verwendet.
