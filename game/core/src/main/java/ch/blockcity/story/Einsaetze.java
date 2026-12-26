package ch.blockcity.story;

import static ch.blockcity.story.Person.*;

import ch.blockcity.GameWorld;
import ch.blockcity.aircraft.Airplane;
import ch.blockcity.aircraft.Helicopter;
import ch.blockcity.boats.Boat;
import ch.blockcity.combat.Weapon;
import ch.blockcity.combat.WeaponSystem;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.input.Controls;
import ch.blockcity.missions.Places;
import ch.blockcity.missions.VehicleSpawner;
import ch.blockcity.story.Schritte.*;
import ch.blockcity.verkehr.Bahn;
import ch.blockcity.verkehr.Linie;
import ch.blockcity.verkehr.Schiffe;
import ch.blockcity.verkehr.Traeger;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import java.util.function.Supplier;

/** Dreizehn Einsätze auf Schiene, Wasser und in der Luft. Alle drei Reihen sind von Anfang an offen, am Schluss kommt alles zusammen. */
final class Einsaetze {
    private Einsaetze() { }

    /** Mit Zug oder Fähre an einen bestimmten Halt reisen. */
    static final class Reise extends Schritt {
        private final Supplier<Linie> welche; private final String nach, text; private Linie l; private int ziel;
        Reise(Supplier<Linie> welche, String nach, String text) { this.welche = welche; this.nach = nach; this.text = text; }
        @Override void start() { l = welche.get(); l.zuletzt = -1; ziel = stelleVon(l, nach); }
        @Override boolean lauf(float dt) {
            if (l.zuletzt == ziel) return true; if (l.unterwegs()) { m.keinZiel(); m.objective = "Geniess die Fahrt. ANKOMMEN überspringt sie"; return false; }
            Vector3 b = null; for (int i = 0; i < l.halte.size; i++) { Vector3 q = l.halte.get(i).tief; if (i != ziel && (b == null || q.dst2(w.player.pos) < b.dst2(w.player.pos))) b = q; } m.ziel(b.x, b.y, b.z, 4); m.objective = text; return false;
        }
        @Override void probe(Controls c, float dt) { if (t < 2) return; if (w.player.vehicle != null) { w.player.exitVehicle(w); return; } if (!l.unterwegs()) { if (t % 14 < dt || t < 2.2f && t - dt < 2) l.kaufen((ziel + 1) % l.halte.size, ziel, false); } else if (t % 3 < dt) l.debugAnkommen(); }
    }
    static int stelleVon(Linie l, String n) { for (int i = 0; i < l.halte.size; i++) if (l.halte.get(i).name.equals(n)) return i; return 0; }
    private static Supplier<Vector3> unten(StoryMission m, String n) { return () -> { Bahn b = Bahn.get(m.welt()); return new Vector3(b.halte.get(stelleVon(b, n)).tief); }; }
    private static Supplier<Vector3> perron(StoryMission m, String n) { return () -> { Bahn b = Bahn.get(m.welt()); return new Vector3(b.halte.get(stelleVon(b, n)).platz); }; }
    private static Supplier<Vector3> pier(StoryMission m, String n) { return () -> { Schiffe b = Schiffe.get(m.welt()); return new Vector3(b.halte.get(stelleVon(b, n)).platz); }; }
    private static Supplier<Vector3> deck(StoryMission m, float dx, float dz) { return () -> new Vector3(Traeger.X + dx, Traeger.DECK, Traeger.Z + dz); }
    private static Supplier<Linie> zug(StoryMission m) { return () -> Bahn.get(m.welt()); }
    private static Supplier<Linie> faehre(StoryMission m) { return () -> Schiffe.get(m.welt()); }
    private static Supplier<Vehicle> auto(StoryMission m, String typ, Supplier<Vector3> wo) { return () -> { Vector3 q = wo.get(), v = Places.nearestRoad(m.welt().city, q.x, q.z, new Vector3()); return VehicleSpawner.spawnCar(m.welt(), typ, v.x, v.z, Places.roadYaw(m.welt().city, v.x, v.z), null); }; }
    private static Supplier<Vehicle> boot(StoryMission m, Orte o, int art) { return () -> { Vector3 q = o.anleger(); return Boat.create(m.welt(), art, q.x, q.z, 0); }; }
    private static Supplier<Vehicle> heli(StoryMission m, Supplier<Vector3> wo, boolean gross) { return () -> { Vector3 q = Places.nearestRoad(m.welt().city, wo.get().x, wo.get().z, new Vector3()); return Helicopter.create(m.welt(), gross, q.x, m.welt().groundHeight(q.x, q.z, 0), q.z, 0); }; }
    private static Supplier<Vehicle> jet(StoryMission m) { return () -> Traeger.get(m.welt()).jetStellen(); }
    /** Auf den Träger kommen: Fähre, eigenes Boot oder Flugzeug, alles zählt. */
    private static Schritt anBord(StoryMission m) { return new Bis("Komm auf den Flugzeugträger, zum Beispiel mit der Fähre", () -> Traeger.get(m.welt()).anDeck(m.welt().player.pos) && m.welt().player.vehicle == null && !Schiffe.get(m.welt()).unterwegs(), () -> { GameWorld w = m.welt(); if (w.player.vehicle != null) w.player.exitVehicle(w); Vector3 q = Traeger.get(w).landeplatz(); Schritte.hin(w, q.x, q.y, q.z); }) { @Override boolean lauf(float dt) { m.ziel(Traeger.X, Traeger.DECK, Traeger.Z, 10); return super.lauf(dt); } }; }
    private static Schritt katapult(StoryMission m, String text) { return new Bis(text, () -> m.wagen != null && m.wagen.pos.y > Traeger.DECK + 14, () -> { GameWorld w = m.welt(); if (w.player.vehicle != m.wagen) w.player.enterVehicle(w, m.wagen); else if (m.wagen.speed < 5) w.controls.actionPressed = true; }) { @Override boolean lauf(float dt) { if (m.wagen == null || m.wagen.dead || m.wagen.removed) { m.scheitern("Der Jet ist weg. Die Marine seufzt."); return false; } if (w.player.vehicle != m.wagen) { m.objective = "Steig in den Jet"; m.ziel(m.wagen.pos.x, m.wagen.pos.y, m.wagen.pos.z, 3); return false; } m.keinZiel(); return super.lauf(dt); } }; }
    private static Schritt deckLandung(StoryMission m) { int[] vorher = {-1}; return new Bis("Lande auf dem Träger: von Westen, knapp über Deck, Gas ganz weg", () -> { Traeger t = Traeger.get(m.welt()); if (vorher[0] < 0) vorher[0] = t.landungen; return t.landungen > vorher[0]; }, () -> { GameWorld w = m.welt(); if (w.player.vehicle != m.wagen) { w.player.enterVehicle(w, m.wagen); return; } Airplane a = (Airplane) m.wagen; if (a.pos.x > Traeger.X + 90 || a.pos.x < Traeger.X - 200 || Math.abs(a.pos.z - Traeger.Z) > 30) { a.pos.set(Traeger.X - 160, Traeger.DECK + a.gearH + 7, Traeger.Z - 5); a.yaw = MathUtils.HALF_PI; a.pitch = -.03f; a.roll = 0; a.speed = 55; } a.throttle = 0; }) { @Override boolean lauf(float dt) { if (m.wagen == null || m.wagen.dead || m.wagen.removed) { m.scheitern("Der Jet ist weg. Die Marine seufzt."); return false; } m.ziel(Traeger.X - 60, Traeger.DECK, Traeger.Z - 5, 10); m.info = "Deck " + Math.round(Traeger.DECK) + " m, du " + Math.round(w.player.pos.y) + " m"; return super.lauf(dt); } @Override void ende() { m.info = null; } }; }
    private static Supplier<Array<Vector3>> kreis(float x, float z, float r, float y, float hub, int n, float ab) { return () -> { Array<Vector3> a = new Array<>(); for (int i = 0; i < n; i++) { float g = ab + i * MathUtils.PI2 / n; a.add(new Vector3(x + MathUtils.sin(g) * r, y + MathUtils.sin(i * 1.3f) * hub, z + MathUtils.cos(g) * r)); } return a; }; }
    private static Schritt stelle(StoryMission m, Person p, Supplier<Vector3> wo) { return new Tu(() -> { Vector3 v = wo.get(); m.stelle(p, v.x, Schritte.boden(m.welt(), v), v.z); }); }

    static void alle(Array<StoryMission> a) {
        // ---------- Schiene
        a.add(new StoryMission("e_koffer", 11, false, "Der falsche Koffer", GERBER, 5000, "Im Zug zum Flughafen ist ein Koffer stehen geblieben. Er tickt. Zugchefin Gerber tickt auch bald.", "Es war ein Wecker. Und sehr viele Socken.", (m, o) -> m
                .s(new Gehe(unten(m, "BLOCK CITY HB"), 7, "Fahr zum Bahnhof Block City HB").dazu(GERBER, "Gerber, BLOCKBAHN. In Wagen zwei tickt ein Koffer. Ich habe ihn am Flughafen auf das Perron gestellt. Ganz vorsichtig. Mit dem Fuss."))
                .s(new Reise(zug(m), "FLUGHAFEN", "Nimm den Zug zum Flughafen").halt())
                .s(new Nimm(perron(m, "FLUGHAFEN"), "den tickenden Koffer", "NEHMEN", 0x8a3a2a))
                .s(new Wahl("koffer", "Er tickt", "Der Koffer tickt immer schneller. Was tust du?", "Öffnen", "Mut", "auf", "Kräftig schütteln", "Auch eine Methode", "schuettel"))
                .s(new Rede(DU, "Ein Wecker. Und vierzig linke Socken.", GERBER, "Nur linke? Dann war es kein Verbrecher. Dann war es ein Waschsalon.").falls(() -> m.sys.wahl("koffer").equals("auf")))
                .s(new Rede(DU, "Jetzt tickt er nicht mehr. Jetzt klingelt er.", GERBER, "Schalten Sie ihn aus! Die Leute meinen, der Zug sei pünktlich!").falls(() -> !m.sys.wahl("koffer").equals("auf")))
                .s(new Kampf(unten(m, "FLUGHAFEN"), 1, 3, 1, "Unten wollen drei Leute den Koffer zurück").halt().dazu(GERBER, "Achtung, die Nebelwölfe suchen auch Socken!"))
                .s(new Rede(GERBER, "Der Besitzer hat sich gemeldet. Er sucht seit drei Jahren die rechten."))).baum(0, 1));
        a.add(new StoryMission("e_kontrolle", 11, false, "Billette bitte!", GERBER, 6000, "Der Kontrolleur ist im Speisewagen eingeschlafen. Du übernimmst seine Mütze und drei schwierige Fälle.", "Drei Fälle, drei Urteile. Du wärst ein guter Kondukteur. Oder ein gefürchteter.", (m, o) -> m
                .s(new Reise(zug(m), "WESTFELD", "Fahr mit dem Zug nach Westfeld").dazu(GERBER, "Sie sind heute Kontrolleur. Freundlich schauen, streng zählen."))
                .s(new Rede(GERBER, "Fahrgast eins hat ein Billett. Aber für die Fähre."))
                .s(new Wahl("k1", "Fahrgast eins", "Mein Billett ist für das Schiff. Aber es hat geregnet, das ist doch fast das Gleiche?", "Gilt", "Wasser ist Wasser", "nett", "90 Franken, bitte", "Regeln sind Regeln", "streng"))
                .s(new Rede(GERBER, "Fahrgast zwei fährt mit einer Ente. Die Ente hat ein Billett. Er nicht."))
                .s(new Wahl("k2", "Fahrgast zwei", "Die Ente nimmt mich mit. Ich bin ihr Begleitmensch.", "Die Ente entscheidet", "Sie nickt", "nett", "Der Mensch zahlt", "Die Ente schaut weg", "streng"))
                .s(new Rede(GERBER, "Fahrgast drei behauptet, er sei der Lokführer.", DU, "Und wer fährt dann?", GERBER, "Eine sehr gute Frage."))
                .s(new Wahl("k3", "Fahrgast drei", "Ich mache nur kurz Pause. Der Zug kennt den Weg.", "Zurück ans Steuer!", "Sofort", "streng", "Dann guten Appetit", "Es sind ja Schienen", "nett"))
                .s(new Tu(() -> { int n = 0; for (String k : new String[]{"k1", "k2", "k3"}) if (m.sys.wahl(k).equals("streng")) n++; if (n > 0) o.w.addMoney(90 * n, "Bussen"); }))
                .s(new Rede(GERBER, "Der Fahrplan hält, die Ente ist zufrieden. Hier sind Ihre Mütze und Ihr Lohn."))).baum(1, 1, "e_koffer"));
        a.add(new StoryMission("e_rennen", 11, false, "Schneller als der Zug", GERBER, 9000, "Gerber wettet, dass kein Auto den IC 7 schlägt. Du hast einen Sportwagen und zu viel Selbstvertrauen.", "Der Zug war pünktlich. Du warst pünktlicher.", (m, o) -> m
                .s(new Hol(auto(m, "supercar", unten(m, "BLOCK CITY HB")), "Steig beim Bahnhof in den Sportwagen").dazu(GERBER, "Abfahrt Block City HB, Ziel Flughafen. Der Verlierer putzt die Lokomotive."))
                .s(new Gehe(unten(m, "FLUGHAFEN"), 26, "Sei vor dem Zug am Flughafen!").wagen().frist(150).halt().dazu(GERBER, "Und los! Kleiner Tipp: Ich habe keine Ampeln."))
                .s(new Rede(GERBER, "Unmöglich. Wo sind Sie durchgefahren?", DU, "Möchten Sie das wirklich wissen?", GERBER, "Nein. Ich hole den Schwamm."))).baum(2, 1, "e_kontrolle"));
        a.add(new StoryMission("e_hochzeit", 11, false, "Ja auf Gleis eins", GERBER, 12000, "Zwei Lokführer heiraten auf dem Perron in Hochwil. Leider sind Ringe, Torte und Trauzeuge verteilt auf drei Orte.", "Sie haben Ja gesagt. Danach kam die Durchsage, dass das Ja etwa fünf Minuten Verspätung hat.", (m, o) -> { m
                .s(new Gehe(() -> Orte.vor(o.pfand), 6, "Hol die Ringe beim Pfandhaus").dazu(GERBER, "Die Ringe liegen beim Pfandleiher. Fragen Sie nicht."))
                .s(new Nimm(() -> Orte.vor(o.pfand), "die Ringe", "EINSTECKEN", 0xffd24a))
                .s(new Hol(auto(m, "van", () -> Orte.vor(o.pfand)), "Steig in den Lieferwagen mit der Torte").halt().dazu(GERBER, "Die Torte hat sieben Stockwerke. Fahren Sie, als wären es acht."))
                .s(new Gehe(unten(m, "BLOCK CITY HB"), 24, "Bring die Torte ganz zum Bahnhof").wagen().frist(320))
                .s(new Reise(zug(m), "HOCHWIL SÜD", "Fahr mit Torte und Ringen im Zug nach Hochwil Süd").halt())
                .s(new Treffe(BENI, perron(m, "HOCHWIL SÜD"))).s(new Rede(BENI, "Ich bin der Trauzeuge! Ich habe eine Rede vorbereitet. Sie dauert zwei Stunden.", GERBER, "Der Zug fährt in neun Sekunden.", BENI, "Ich liebe euch. Ende.", GERBER, "Perfekt. Alle einsteigen!")); }).baum(3, 1, "e_rennen"));

        // ---------- Wasser
        a.add(new StoryMission("e_lotse", 11, false, "Lotsendienst", MOSER, 5000, "Kapitän Moser hat ein Schiff mit 400 Containern und eine Karte von 1870. Jemand muss vorausfahren.", "Angekommen, und das Ufer ist noch dort, wo es war.", (m, o) -> { Array<Vector3> b = o.bojen(7, 811); m
                .s(new Hol(boot(m, o, Boat.SPEED), "Steig am Hafen ins Lotsenboot").dazu(MOSER, "Hier Moser. Auf meiner Karte ist hier ein Wald. Ich sehe aber Wasser. Bitte kommen."))
                .s(new Sammle(() -> new Array<>(b), "Fahr dem Frachter voraus, Boje für Boje", 13, 260, true, true).halt().dazu(MOSER, "Ich folge Ihnen. Bitte nicht bremsen. Ich brauche dafür vier Kilometer."))
                .s(new Rede(MOSER, "Wunderbar! Und ich habe nur ein einziges Ruderboot erschreckt.", DU, "War jemand drin?", MOSER, "Jetzt nicht mehr. Er schwimmt sehr gut.")); }).baum(0, 0));
        a.add(new StoryMission("e_seenot", 11, false, "Mann über Bord, Frau auch", MOSER, 8000, "Ein Pedalo ist gekentert, dann das Rettungsboot, dann das Boot, das geschaut hat, was los ist.", "Alle gerettet. Einer will gleich wieder hinein, es war so erfrischend.", (m, o) -> { Array<Vector3> b = o.bojen(6, 823); m
                .s(new Hol(boot(m, o, Boat.SPEED), "Steig ins Rettungsboot").dazu(MOSER, "Seenot! Sechs Leute im Wasser. Einer davon hält noch sein Glace hoch."))
                .s(new Sammle(() -> new Array<>(b), "Zieh alle aus dem Wasser", 11, 210, false, true).halt().dazu(DU, "Hand her!", MOSER, "Zuerst die mit dem Glace. Es schmilzt."))
                .s(new Gehe(() -> o.anleger(), 16, "Bring alle zurück zum Hafen").wagen())
                .s(new Rede(MOSER, "Sechs von sechs. Dafür gibt es eine Decke, einen Tee und das Glace.")); }).baum(1, 0, "e_lotse"));
        a.add(new StoryMission("e_kaese", 11, false, "Käse über Bord", MOSER, 11000, "Bei Sturm sind acht Container ins Wasser gefallen. Inhalt: Käse. Der See riecht bereits nach Fondue.", "Der Käse ist gerettet. Die Fische sind enttäuscht.", (m, o) -> { Array<Vector3> b = o.bojen(8, 839); m
                .s(new Tu(() -> { if (o.w.dayTime < 7 || o.w.dayTime > 18) o.w.dayTime = 9; }))
                .s(new Hol(boot(m, o, Boat.SPEED), "Steig ins Bergungsboot").dazu(MOSER, "Container schwimmen etwa vier Minuten. Käse schwimmt länger, aber dann ist es Raclette."))
                .s(new Sammle(() -> new Array<>(b), "Berg die Container mit dem Käse", 11, 240, false, true).halt())
                .s(new Wahl("kaese", "Der letzte Laib", "Ein Laib hat Wasser abbekommen. Moser schaut weg.", "Abliefern", "Ehrlich währt am längsten", "ehrlich", "Behalten", "Er ist ja nass", "nass"))
                .s(new Tu(() -> { if (m.sys.wahl("kaese").equals("nass")) o.w.player.health = o.w.player.maxHealth; else o.w.addMoney(800, "Finderlohn für Käse"); }))
                .s(new Rede(MOSER, "Ich zähle acht. Oder sieben und einen, der sehr glücklich aussieht.")); }).baum(2, 0, "e_seenot"));
        a.add(new StoryMission("e_geist", 11, false, "Licht auf dem Geisterschiff", BRUN, 16000, "Jede Nacht um elf brennt auf dem leeren Teil des Trägers ein Licht. Die Mannschaft sagt, es spukt.", "Es war kein Geist. Geister rauchen nicht.", (m, o) -> m
                .s(new Tu(() -> { o.w.dayTime = 23; WeaponSystem.get(o.w).giveWeapon(Weapon.PISTOL, 80); }))
                .s(anBord(m).halt().dazu(BRUN, "Brun, Flugzeugträger Helvetia. Kommen Sie leise. Und falls es wirklich ein Geist ist: Er muss sich trotzdem anmelden."))
                .s(new Kampf(deck(m, 74, -6), 1, 4, 2, "Stell die Schmuggler auf dem Deck").halt())
                .s(new Knack(deck(m, 88, 4), true, 2, 4, "die Kiste der Schmuggler"))
                .s(new Rede(DU, "Lauter geschmuggelte Sonnencreme.", BRUN, "Auf einem See im Nebel? Das ist das Dümmste, was ich je gehört habe.", BRUN, "Ich nehme zwei. Für die Beweise."))).baum(3, 0, "e_kaese"));

        // ---------- Luft
        a.add(new StoryMission("e_post", 11, false, "Luftpost", HEIRI, 6000, "Pöstler Heiri hat Höhenangst und fünf Pakete für Leute, die sehr weit oben oder sehr weit weg wohnen.", "Fünf Pakete, null Beulen. Heiri weint vor Glück. Oder vor Angst.", (m, o) -> m
                .s(new Hol(heli(m, unten(m, "FLUGHAFEN"), false), "Steig beim Flughafen in den Postheli").dazu(HEIRI, "Heiri von der Post! Ich fliege nie wieder. Ich habe es auch noch nie getan. Können Sie?"))
                .s(new Sammle(() -> { Array<Vector3> l = new Array<>(); Vector3 q = unten(m, "FLUGHAFEN").get(); for (int i = 0; i < 5; i++) l.add(Places.nearestRoad(o.w.city, q.x - 260 + i % 2 * 330, q.z + 120 + i * 190, new Vector3())); return l; }, "Lande bei den Kunden und liefere aus", 11, 420, false, true).halt())
                .s(new Rede(HEIRI, "Alle zugestellt! Nur Frau Keller war nicht zu Hause.", DU, "Ich bin in ihrem Garten gelandet.", HEIRI, "Dann weiss sie Bescheid."))).baum(0, -1));
        a.add(new StoryMission("e_berg", 11, false, "Zu hoch gewandert", HEIRI, 9000, "Heiri hat den falschen Weg genommen und steht jetzt auf dem Schneehorn. In Sandalen.", "Heiri ist unten. Er will nun Briefe nur noch faxen.", (m, o) -> m
                .s(new Hol(heli(m, unten(m, "SEEBURG"), true), "Steig bei Seeburg in den Rettungsheli").dazu(HEIRI, "Hallo? Hier ist die Aussicht sehr schön und der Boden sehr weit weg."))
                .s(new Gehe(() -> gipfel(o), 26, "Flieg auf das Schneehorn zu Heiri").wagen().halt())
                .s(new Tu(() -> m.mit(HEIRI))).s(new Rede(HEIRI, "Sie kommen aber spät! Ich habe schon drei Postkarten geschrieben. An mich.", DU, "Einsteigen. Und nicht nach unten schauen.", HEIRI, "Ich habe nach unten geschaut."))
                .s(new Gehe(unten(m, "SEEBURG"), 26, "Bring Heiri ins Tal nach Seeburg").wagen().halt())
                .s(new Rede(HEIRI, "Fester Boden! Ich nenne ihn Boden."))).baum(1, -1, "e_post"));
        a.add(new StoryMission("e_traeger", 11, false, "Landen, wo es wackelt", BRUN, 14000, "Offizierin Brun sucht Piloten. Letzte Woche hat sich einer gemeldet, aber er wollte nur die Mütze.", "Du bist jetzt offiziell Marineflieger eines Landes ohne Meer.", (m, o) -> m
                .s(anBord(m).dazu(BRUN, "Sie haben Heiri vom Berg geholt? Dann können Sie auch auf 200 Metern landen. Kommen Sie an Bord."))
                .s(new Hol(jet(m), "Steig in den Jet am Katapult").halt().dazu(BRUN, "Der gehört der Marine. Bitte ganz zurückbringen. Oder wenigstens in grossen Stücken."))
                .s(katapult(m, "Tippe auf KATAPULT und zieh hoch"))
                .s(new Agentenfall.Ringe(kreis(Traeger.X, Traeger.Z, 620, 90, 26, 7, 1.2f), "Flieg die Runde um den Träger", 240, false).halt())
                .s(deckLandung(m).dazu(BRUN, "Und jetzt zurück. Von Westen, tief, Gas weg. Das Seil macht den Rest."))
                .s(new Rede(BRUN, "Gelandet! Und das Deck ist noch ganz!", DU, "Kriege ich jetzt die Mütze?", BRUN, "Sie kriegen zwei."))).baum(2, -1, "e_berg"));
        a.add(new StoryMission("e_staffel", 11, false, "Flugschau Helvetia", BRUN, 20000, "Die ganze Stadt steht am Ufer und schaut nach oben. Die anderen vier Jets sind in der Werkstatt. Du bist die Staffel.", "Tausend Leute haben geklatscht. Einer hat ein Bier verschüttet. Das zählt als Volltreffer.", (m, o) -> m
                .s(anBord(m).dazu(BRUN, "Flugschau! Die Staffel besteht heute aus Ihnen. Fliegen Sie bitte so, dass es nach fünf aussieht."))
                .s(new Hol(jet(m), "Steig in den Jet am Katapult").halt()).s(katapult(m, "Tippe auf KATAPULT und zieh hoch"))
                .s(new Agentenfall.Ringe(kreis(Traeger.X, Traeger.Z + 200, 950, 130, 60, 10, 1.1f), "Flieg das grosse Programm", 230, false).halt().dazu(BRUN, "Höher! Tiefer! Und jetzt lächeln!"))
                .s(new Agentenfall.Ringe(() -> { Array<Vector3> l = new Array<>(); for (int i = 0; i < 4; i++) l.add(new Vector3(Traeger.X - 420 + i * 230, 58 + i * 9, Traeger.Z - 60)); return l; }, "Vorbeiflug am Träger", 150, false).halt())
                .s(deckLandung(m).dazu(BRUN, "Zum Schluss die Landung. Alle filmen. Kein Druck."))
                .s(new Rede(BRUN, "Der Bürgermeister fragt, ob es das auch in leise gibt.", DU, "Ja. Es heisst Segelflug."))).baum(3, -1, "e_traeger"));

        // ---------- Finale
        a.add(new StoryMission("e_finale", 11, true, "Der letzte Güterzug", GERBER, 200000, "Der Baron von Nebel ist aus dem Heim für pensionierte Bösewichte entwischt. Er will den ganzen Verkehr stilllegen, damit alle bei ihm Ballonfahrten buchen.", "Züge, Schiffe und Jets fahren wieder. Der Baron sitzt im Heim und bastelt Fahrpläne. Zur Strafe pünktliche.", (m, o) -> m
                .s(new Tu(() -> { WeaponSystem.get(o.w).giveWeapon(Weapon.PISTOL, 120); o.w.player.armor = 100; }))
                .s(new Gehe(unten(m, "BLOCK CITY OST"), 8, "Fahr zum Bahnhof Block City Ost").dazu(GERBER, "Alle Signale stehen auf Rot! Das war der Baron. Er hat auf jedes einen Smiley gemalt."))
                .s(new Kampf(unten(m, "BLOCK CITY OST"), 1, 4, 2, "Befrei den Bahnhof").halt())
                .s(new Reise(zug(m), "EISENAU", "Fahr mit dem Zug nach Eisenau").halt().dazu(GERBER, "Der Güterzug mit den Ballons steht in Eisenau. Los!"))
                .s(new Knack(unten(m, "EISENAU"), true, 2, 4, "das Schloss der Ballonkiste"))
                .s(new Rede(DU, "Leer! Nur ein Zettel: Bin auf dem Schiff. Ätsch.", MOSER, "Hier Moser! Auf dem Träger landet gerade ein Mann in Weiss. Er hat meine Mütze beleidigt!"))
                .s(new Reise(faehre(m), "FLUGZEUGTRÄGER", "Nimm die Fähre zum Flugzeugträger").halt())
                .s(new Kampf(deck(m, 60, -8), 1, 5, 2, "Räum das Deck").halt())
                .s(stelle(m, NEBEL, deck(m, 84, 0)))
                .s(new Treffe(NEBEL, deck(m, 84, 0)))
                .s(new Rede(NEBEL, "Bohne! Schon wieder! In einer Minute steigen meine Ballone, und niemand fährt mehr pünktlich!", DU, "Das fällt hier niemandem auf.", NEBEL, "Doch! Genau hier fällt es auf! Das ist ja das Schlimme!", BRUN, "Der Jet ist bereit. Holen Sie die Ballone herunter!"))
                .s(new Hol(jet(m), "Steig in den Jet").halt()).s(katapult(m, "Tippe auf KATAPULT und zieh hoch"))
                .s(new Agentenfall.Ringe(kreis(Traeger.X, Traeger.Z, 560, 105, 32, 7, 1.2f), "Ramm die Nebelballone", 330, true).halt().dazu(NEBEL, "Nicht die Ballone! Die sind gemietet!"))
                .s(deckLandung(m))
                .s(new Tu(() -> { ch.blockcity.missions.Achievements.gib(o.w, "Alles fährt"); ch.blockcity.politik.Politik.get(o.w).beliebter(10); }))
                .s(new Rede(NEBEL, "Meine Kaution für die Ballone!", GERBER, "Alle Signale auf Grün. Erster Zug: pünktlich. Zweiter Zug: auch. Mir kommen die Tränen.", MOSER, "Schiff läuft.", BRUN, "Luftraum frei.", DU, "Dann gehe ich jetzt zu Fuss nach Hause."))).baum(4, 0, "e_hochzeit", "e_geist", "e_staffel"));
    }
    private static Vector3 gipfel(Orte o) { for (var p : o.w.city.pois) if (p.name != null && p.name.contains("Schneehorn")) return new Vector3(p.pos.x + 9, 0, p.pos.z + 9); return new Vector3(Traeger.X, 0, Traeger.Z); }
}
