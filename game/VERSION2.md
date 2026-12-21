# Block City 2.0

[Android-APK herunterladen](dist/BlockCity2.apk) · [Karte in voller Grösse](docs/version2/map.png)

Ich habe Version 2 von Stand `539160b` auf `codex/block-city-2` abgetrennt. Ich installiere **Block City 2** mit der Kennung `ch.blockcity.v2` neben Block City. Ich übernehme keine alten Spielstände. Ich verwende den bisherigen Signaturschlüssel und behalte die Java-Pakete bei.

## Meine erste Runde auf dem Handy

1. Ich öffne **Block City 2** und prüfe, ob ich vor dem Haus die Strasse sehe. Ich tippe auf die Minikarte und zoome ganz heraus.
2. Ich wähle im Osten die **Werft Seeburg** als Ziel. Ich fahre über die Brücke, schaue mir die engen Gassen an und prüfe die Stege am Wasser.
3. Ich folge der Passstrasse nach **Felsenblick**. Auf dem Weg achte ich auf Verkehr, neue Gebäude am Horizont und kurze Ruckler beim Nachladen.
4. Ich öffne **Handy → Autos → Händler**. Ich tippe auf den Limmat Flink und folge der Route zum Autohaus. Beim Fahren wechsle ich mit **1P** auf die Fahrersicht.
5. Ich fahre langsam in den violetten Kreis eines Spritzwerks, wähle eine Farbe, stelle das Auto in die Garage und speichere über das Handy. Nach dem Neustart prüfe ich Farbe und Garage.

## Die Inselwelt

Ich habe die Karte von 512 × 512 auf 768 × 768 Zellen zu je acht Metern erweitert. Sie misst jetzt 6,144 km pro Seite und umfasst die 2,25-fache Fläche einschliesslich Wasser. Ich habe die bisherigen Inseln an ihren Koordinaten belassen und die neuen Strassen über zwei Anschlüsse angebunden.

![Gesamtkarte mit den fünf neuen Orten](docs/version2/map.png)

| Gebiet | Was ich dort gebaut habe |
| --- | --- |
| [Seeburg](docs/version2/stadt.png) | Ich habe enge Gassen, einen Marktplatz, farbige Fassaden und eine [Promenade mit Werft und drei Stegen](docs/version2/hafen.png) angelegt. |
| [Tannfels](docs/version2/land.png) | Ich habe das Dorf zwischen Wald und Felsgruppen gesetzt. Die [Passstrasse](docs/version2/pass.png) führt am Bergsee zum [Pavillon Felsenblick](docs/version2/blick.png). |
| [Eisenau](docs/version2/lager.png) | Ich habe Industriehallen, Silos, gepflasterte Höfe und Parkflächen gebaut. |
| [Kornried](docs/version2/feld.png) | Ich habe die Siedlung mit Feldern, Bauernhöfen und Überlandstrassen umgeben. |
| [Westfeld](docs/version2/terminal.png) | Ich habe den zweiten Flughafen mit Piste, Vorfeld, Terminal, Hangar und Flugzeughändler angelegt. |

Ich habe in jedem der fünf Orte eine Bank, ein Spital, eine Tankstelle, eine Polizeistelle, Läden und ein Spritzwerk eingerichtet. Ich habe Wohnhäusern, Sportplätzen, Bowlinghallen, Autoverwertungen, Labor, Casino, Schiessstand und Werkstätten eigene Strassenzufahrten gegeben. Ich halte die Einfahrten von Bäumen und parkierten Fahrzeugen frei. Ich habe die Kamera vor dem Starthaus und den Abstand zwischen Aktionstaste und Feuertaste korrigiert.

## Fahrzeuge

Ich habe Spiegel, Felgen, Stossstangen und Leuchten überarbeitet und die Kamerahöhe auf die Karosserie abgestimmt. Ich behalte die bisherigen Preisregeln beim Händler bei.

| Modell | Bauform | Ladenpreis | Fahrersicht |
| --- | --- | ---: | --- |
| [Limmat Flink](docs/version2/flinka.png) | kurzer Stadtwagen | 3'360 CHF | [1P](docs/version2/flinki.png) |
| [Reuss Kurier](docs/version2/kuriera.png) | kompakter Pickup | 10'800 CHF | [1P](docs/version2/kurieri.png) |
| [Seeburg Brise](docs/version2/brisea.png) | offener Zweisitzer | 25'600 CHF | [1P](docs/version2/brisei.png) |
| [Tannfels Grat](docs/version2/grata.png) | Geländewagen mit Dachträger | 31'600 CHF | [1P](docs/version2/grati.png) |
| [Gleiter Fernweh](docs/version2/feriena.png) | hoher Campingbus | 37'200 CHF | [1P](docs/version2/ferieni.png) |
| [Föhn Keil S](docs/version2/keila.png) | flacher Sportwagen | 92'800 CHF | [1P](docs/version2/keili.png) |

## Spielregeln

- Ich kaufe Fahrzeuge, Waffen und Munition vor Ort. Im Handy sehe ich die Preise und starte mit einem Tipp die Route zum passenden Händler. Meine eigenen Fahrzeuge verwalte ich weiterhin unter **Autos**.
- Ich lackiere im Spritzwerk für 300 CHF. Bei einem bis drei Sternen zahle ich 500 CHF und verliere die Fahndung. Ab vier Sternen lehnt die Werkstatt ab. Bei einem fremden Wagen gilt die Lackierung nur für dieses Fahrzeug.
- Ich bekomme Nitro bei gekauften Autos mitgeliefert. Für ein fremdes Auto zahle ich in der Tuning-Werkstatt 500 CHF.
- Ich erhalte beim Ladenüberfall sofort mindestens drei Sterne. Die Beute bleibt bei 100 bis 500 CHF. Bei Bank und Polizei erhalte ich sofort fünf Sterne.
- Ich zahle im Casino Goldklee keine Gebühr. Am Handy zahle ich pro Einsatz 5 %, auf den nächsten ganzen Franken gerundet. Beim Münzwurf erhalte ich bei Gewinn den doppelten Einsatz.

## Meine Tests

- Ich habe nach jedem Schritt den Core kompiliert. Ich habe beide JUnit-Tests mit Gradle erneut ausgeführt. Bei den fünf Startwerten 20261215, 45, 123, 846 und 9001 habe ich je 59 neue Zielpunkte geprüft. Ich fand zu jedem Ziel eine Route im Strassennetz, zu jedem Landziel einen Weg über begehbare Zellen und an den Bootsliegeplätzen Wasser. Ich fand keine Lücken bei der Brückenprüfung und keine mehrfach belegten Gebäudezellen.
- Ich habe mit dem Desktopspiel und `scripts/screenshot.sh` die Karte, alle neuen Regionen, die Grundstücke und alle sechs Fahrzeuge von aussen und in der Fahrersicht geprüft. Ich habe die Bilder während der Entwicklung aufgenommen. Die Testguthaben auf den Bildern stammen aus dem jeweiligen Testszenario.
- Ich habe alle sechs Modelle über die Kauffunktion erworben, eingelagert, nach einem Neustart abgeholt und auf der Piste beschleunigt. Ich habe ihre Auswahl für den Verkehr und die Händler geprüft. Beim Neustart habe ich die Garagendaten geprüft. Das Testszenario speichert den Kontostand nicht.
- Ich habe im Desktopspiel die GPS-Routen zu zwei Händlern ohne Abbuchung, Lackieren mit null und zwei Sternen, Ablehnung mit fünf Sternen, Nitro in einem fremden Auto sowie die Fahndung bei Laden und Bank geprüft.
- Ich habe beim Münzwurf für 100 CHF Einsatz gezielt einen Gewinn ausgelöst. Ich habe 95 CHF Nettogewinn online und 100 CHF vor Ort gemessen. Ich habe auch acht Blackjack-Hände sowie Automat und Roulette laufen lassen.
- Ich habe die Release-APK mit `scripts/build-apk.sh` gebaut und ihre Signatur mit `apksigner` geprüft. Ich habe dasselbe Zertifikat wie bei Version 1 gefunden. Ich habe alle 24 WAV-Dateien und die vier nativen libGDX-Bibliotheken byteweise mit der alten APK verglichen. Ich habe den App-Namen, Version 2.0 und die separate Provider-Kennung `ch.blockcity.v2.androidx-startup` im fertigen Paket geprüft. Ich habe die neuen Orts- und Fahrzeugnamen sowie Egg Race im kompilierten Code gefunden.

## Leistung

Ich habe je einen achtsekündigen Startlauf mit 864 × 486 Pixeln, Software-Rendering über llvmpipe und aktiviertem Profiler verglichen. Für den alten Kartenstand habe ich den abgetrennten Build vor der Erweiterung verwendet. Ich habe die Kamera am Start inzwischen korrigiert. Dadurch sind die Bildausschnitte unterschiedlich.

| Messung | 512 Zellen | 768 Zellen |
| --- | ---: | ---: |
| Initialisierung laut Desktop-Launcher | 1,42 s | 0,93 s |
| Belegter Java-Heap am Ende | 22 MB | 22 MB |
| Geladene Chunks am Ende | 25 | 25 |
| Vertices der Chunks | 149'000 | 151'000 |
| Vom Profiler gemeldete Vertices pro Bild im letzten Intervall | 247'671 | 265'997 |
| Grobe Dreiecksschätzung je Bild | 82'557 | 88'666 |
| Durchschnitt über den Startlauf | 30,7 FPS | 44,4 FPS |

Ich habe die gemeldeten Vertices durch drei geteilt. Der Zähler umfasst auch die Benutzeroberfläche und andere Zeichenbefehle. Ich habe keine exakte GPU-Dreieckszahl gemessen. Die Einzelmessungen erlauben keine Aussage zur Bildrate auf dem Handy. Vor der Optimierung habe ich 30 MB Java-Heap gesehen. Ich habe die doppelte Höhenkarte entfernt und speichere nur belegte Zellen für die Kollision mit Strassenobjekten.

## Grenzen und offene Prüfungen

- Ich habe die APK noch auf keinem Android-Gerät installiert. Ich habe Touchbedienung, parallele Installation, Klang, Temperatur und längere Fahrten auf dem Handy nicht getestet.
- Ich habe die Passstrasse mit Kurven, Felsen und Wald gestaltet. Die Fahrbahn bleibt im bisherigen Fahrmodell eben. Ich habe keine echten Steigungen eingebaut.
- Ich habe die Strassenverbindungen und die begehbaren Zellen automatisch geprüft. Ich bin nicht jede Strecke selbst gefahren. Ich habe keine vollständigen Flüge oder Bootsfahrten zwischen den neuen und alten Standorten getestet. Einzelne Überschneidungen oder Kamerafehler können noch vorkommen.
- Ich habe die Lackfarbe nach einem kompletten Android-Neustart und die Spielstände der bisherigen App auf dem Gerät nicht geprüft.
