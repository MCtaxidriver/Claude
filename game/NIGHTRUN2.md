# Nachtlauf 2 (16./17.12.) – Lead-Notizen

Regeln vom User: nur EIN Limit-Fenster (23:30 bis ca. 04:30), keine Wecker/kein Auto-Continue nach Reset.
Sonnet-Agents, meist 1-2 gleichzeitig. Lead meldet sich selten (sleep ~590 s). Nach jedem Schritt scripts/integrate.sh.
Um 04:30: letzte APK pushen, /root/.claude/nightrun-active löschen, fertig.

## Wünsche des Users (Priorität)
1. In fahrende Autos einsteigen
2. Polizei muss man loswerden können
3. Fadenkreuz zum Schiessen statt Auto-Aim
4. Karte: Inseln, Strassen mit Kurven (nicht nur gerade), Biome
5. Kartenansicht: Spiel pausiert, Zoom, Wegpunkt setzen, Pfeil zeigt Weg, eigene Position als Punkt
6. Autosteuerung: links/rechts Pfeile + Gas- und Bremspedal (kein Joystick)
7. Im Auto schiessen
8. Autotür-Knopf statt "E" zum Einsteigen
9. Statt Story-Missionen: Zombie-Knopf (Zombie-Modus), Basketball-Minigame (Punkte pro Korb), Bowling-Minigame,
   Autos stehlen und verkaufen, Taxi fahren. Geld -> Autohaus und Waffenladen.
10. Munition und sichtbare Waffen

## Wellen
- A: Steuerung/Kampf (1,3,6,7,8,10)   | B: Weltumbau Inseln/Kurven/Biome (4)
- C: Kartenansicht (5) | D: Minigames (9) | E: Polizei loswerden (2) | F: QA

## Steuerung/Kampf (Welle A, erledigt)
- Aktionsknopf = Tuer-Symbol (nur wenn Auto in Reichweite / im Fahrzeug). Systeme, die E beanspruchen: `player.claimAction("LABEL")` statt `actionClaimed = true` (Knopf zeigt dann das Label).
- Auto/Boot: Pfeile + GAS/BREMSE-Pedale + HANDBR. (TouchControls.driveMode), Flugzeuge unveraendert. NACHLADEN-Knopf (`controls.reloadPressed`).
- Fadenkreuz fest bei WeaponSystem.CROSS_X/Y, Kamerastrahl (`WeaponSystem.aimDirection()`), Schulterkamera bei gezogener Waffe.
