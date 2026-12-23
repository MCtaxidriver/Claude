package ch.blockcity.story;

import static ch.blockcity.story.Person.*;

import ch.blockcity.aircraft.Helicopter;
import ch.blockcity.boats.Boat;
import ch.blockcity.combat.Weapon;
import ch.blockcity.combat.WeaponSystem;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.innen.Tuer;
import ch.blockcity.missions.Places;
import ch.blockcity.missions.VehicleSpawner;
import ch.blockcity.story.Schritte.*;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import java.util.function.Supplier;

/** Die ganze Geschichte in fünf Kapiteln. Jede Mission ist eine Liste von Schritten. */
final class Kapitel {
    private Kapitel() { }

    private static final int ROSTRABEN = 0, NEBELWOELFE = 1, STRANDHAIE = 2;

    // ---------- Kleine Helfer ----------
    private static Supplier<Vehicle> auto(StoryMission m, String art, Vector3 q, int farbe) {
        return () -> VehicleSpawner.spawnCar(m.welt(), art, q.x, q.z, Places.roadYaw(m.welt().city, q.x, q.z), new Color((farbe << 8) | 255));
    }
    private static Supplier<Vehicle> heli(StoryMission m, Vector3 q) {
        return () -> Helicopter.create(m.welt(), false, q.x, m.welt().groundHeight(q.x, q.z, 0), q.z, 0);
    }
    private static Schritt nacht(StoryMission m) { return new Tu(() -> m.welt().dayTime = 23); }
    private static Schritt waffe(StoryMission m, int art, int schuss) { return new Tu(() -> WeaponSystem.get(m.welt()).giveWeapon(art, schuss)); }
    private static Schritt mit(StoryMission m, Person... p) { return new Tu(() -> { for (Person q : p) m.mit(q); }); }
    private static Schritt ohne(StoryMission m, Person... p) { return new Tu(() -> { for (Person q : p) m.ohne(q); }); }
    private static Supplier<Vector3> vor(Tuer t) { return () -> Orte.vor(t); }
    private static Supplier<Vector3> punkt(Vector3 v) { return () -> new Vector3(v); }
    private static Schritt gewaehlt(StoryMission m, String was, String wert, Schritt s) { return s.falls(() -> m.sys.wahl(was).equals(wert)); }

    static void alle(Array<StoryMission> a) {
        // ================================================================ 1. Ankommen
        a.add(new StoryMission("s1_anruf", 1, false, "Ein Anruf von Nadia", NADIA, 600,
                "Nadia plant Dinge, die andere nur träumen. Sie will dich treffen.", "Willkommen im Team.", (m, o) -> m
                .s(new Haus(o.basis, 0, "Triff Nadia im Lokal").dazu(NADIA, "Hoi. Ich habe deinen Namen von jemandem, der nicht mehr telefonieren darf.", NADIA, "Komm in mein Stammlokal. Und bitte unauffällig, falls du das kannst."))
                .s(new Treffe(NADIA, o.basis, 0))
                .s(new Rede(NADIA, "Setz dich. Oder steh, mir egal. Kennst du Luca?", DU, "Deinen Bruder? Klar. Der sitzt doch.", NADIA, "Wegen Rocco Bernasconi. Dem gehört halb Block City, und die andere Hälfte schuldet ihm Geld.", NADIA, "Ich will ihm alles wegnehmen. Dafür brauche ich jemanden mit ruhigen Händen."))
                .s(mit(m, NADIA))
                .s(new Hol(auto(m, "wagon", o.strasse(o.basis), 0x7a2038), "Steig in Nadias Kombi").halt())
                .s(new Gehe(() -> o.strasse(o.bank), 12, "Fahr mit Nadia zur Kantonalbank").wagen().dazu(NADIA, "Die Bank dort drüben wäscht Roccos Geld. Jeden Freitag, pünktlich wie die SBB.", DU, "Und die willst du ausrauben.", NADIA, "Nicht heute. Heute machen wir ein Foto."))
                .s(new Foto(vor(o.bank), 28, "den Eingang der Bank"))
                .s(new Rede(NADIA, "Schönes Bild. Kommt über mein Bett.", NADIA, "Ich melde mich. Und kauf dir etwas zum Anziehen, das nicht nach Tourist aussieht."))));

        a.add(new StoryMission("s1_toeff", 1, false, "Der rote Töff", BENI, 900,
                "Beni fährt alles, was Räder hat. Leider hat ihm jemand seinen Töff geklaut.", "Beni ist dabei. Er fährt, du haftest.", (m, o) -> {
            Vector3 lager = o.rand(o.werkstatt.x, o.werkstatt.z, 160, 260, 11);
            m.s(waffe(m, Weapon.PISTOL, 60))
                .s(new Kampf(punkt(lager), ROSTRABEN, 3, 1, "Hol Benis Töff bei den Rostraben").dazu(BENI, "Ciao, hier Beni. Nadia sagt, du löst Probleme. Meins ist rot, hat 140 PS und steht bei den Rostraben.", BENI, "Eine Pistole liegt bei deinen Sachen. Frag nicht, woher."))
                .s(new Hol(auto(m, "sportbike", Places.nearestRoad(o.w.city, lager.x, lager.z, new Vector3()), 0xd02020), "Schnapp dir den Töff").halt())
                .s(new Gehe(() -> o.strasse(o.werkstatt), 10, "Bring den Töff in die Werkstatt").wagen().frist(150).dazu(BENI, "Du hast ihn! Fahr zügig, die telefonieren schon.", BENI, "Und kein Kratzer! Ich sehe das."))
                .s(new Haus(o.werkstatt, 0, "Geh in Benis Werkstatt"))
                .s(new Treffe(BENI, o.werkstatt, 0))
                .s(new Rede(BENI, "Mein Baby! Da ist ein Kratzer.", DU, "Der war schon.", BENI, "Der war nicht schon. Aber gut, ich schulde dir eine Fahrt. Oder zehn."));
        }));

        a.add(new StoryMission("s1_schulden", 1, false, "Zinsen", NADIA, 1200,
                "Rocco lässt im Brockenhaus Schutzgeld abholen. Wir sind heute schneller.", "Rocco hat zum ersten Mal ein Loch in der Kasse.", (m, o) -> m
                .s(new Haus(o.pfand, 0, "Geh ins Geschäft von Herrn Lüthi").dazu(NADIA, "Der alte Lüthi zahlt jeden Monat an Rocco. Der Umschlag liegt schon bereit.", NADIA, "Nimm ihn mit. Lüthi weiss Bescheid und schaut in die andere Richtung."))
                .s(new Nimm(o.pfand, 0, 0.7f, "den Umschlag", "NEHMEN", 0xf0e8d0))
                .s(new Raus("Verlass das Geschäft").dazu(NADIA, "Achtung, Roccos Leute kommen zu früh. Das ist unhöflich.").halt())
                .s(new Kampf(vor(o.pfand), ROSTRABEN, 3, 2, "Wehr Roccos Geldeintreiber ab"))
                .s(new Gehe(vor(o.basis), 8, "Bring den Umschlag zu Nadia"))
                .s(new Haus(o.basis, 0, "Geh zu Nadia hinein"))
                .s(new Treffe(NADIA, o.basis, 0))
                .s(new Rede(NADIA, "Die Hälfte geht zurück an Lüthi. Wir sind Diebe, keine Unmenschen.", NADIA, "Jetzt fehlt noch jemand, der Schlösser versteht. Sie ist 74 und backt Zimtsterne."))));

        a.add(new StoryMission("s1_trudi", 1, false, "Trudi zieht um", TRUDI, 1500,
                "Trudi hat vierzig Jahre lang Tresore geöffnet. Jetzt soll sie ins Altersheim. Sie sieht das anders.", "Trudi wohnt jetzt über der Bar. Der Whisky sinkt bereits.", (m, o) -> m
                .s(new Haus(o.trudi, 0, "Besuch Trudi"))
                .s(new Treffe(TRUDI, o.trudi, 0))
                .s(new Rede(TRUDI, "Grüezi. Schuhe abziehen. Ach, lass sie an, ich gehe ja.", TRUDI, "Der Zügelwagen hat meine Kisten im ganzen Quartier verloren. Lehrlinge, wirklich.", TRUDI, "Aber zuerst zeigst du mir, ob du überhaupt Hände hast. Mach mir den Schrank dort auf."))
                .s(new Knack(o.trudi, 0, false, 0, 6, "das Schloss an Trudis Schrank"))
                .s(new Rede(TRUDI, "Gar nicht schlecht. Mein zweiter Mann hat dafür eine Stunde gebraucht. Und Dynamit."))
                .s(mit(m, TRUDI))
                .s(new Hol(auto(m, "van", o.strasse(o.trudi), 0xe8e4d8), "Steig in den Lieferwagen").halt())
                .s(new Sammle(() -> o.verstreut(new Vector3(o.trudi.x, 0, o.trudi.z), 6, 50, 170, 14), "Sammle Trudis Kisten ein", 6, 240, false, true).dazu(TRUDI, "In der einen ist Porzellan. In der anderen ist etwas, das tickt. Fahr also nicht wie ein Lehrling."))
                .s(new Gehe(() -> o.strasse(o.basis), 10, "Bring Trudi zur Bar").wagen())
                .s(new Rede(TRUDI, "Hier gefällt es mir. Man hört die Musik bis in den dritten Stock, und niemand will Bingo spielen."))));

        a.add(new StoryMission("s1_laden", 1, true, "COUP: Nacht im Laden", NADIA, 5000,
                "Der erste gemeinsame Bruch. Für das Museum brauchen wir Technik, und die steht im Schaufenster.", "Der erste Coup sitzt.", (m, o) -> m
                .s(new Rede(NADIA, "Heute Nacht holen wir im Laden Funkgeräte und eine Drohne. Rein, raus, heim.", TRUDI, "Hintertür, vier Stifte, italienisches Fabrikat. Eine Beleidigung für jedes Schloss."))
                .s(nacht(m)).s(mit(m, NADIA))
                .s(new Gehe(vor(o.elektro), 4, "Schleich dich zum Laden"))
                .s(new Knack(vor(o.elektro), false, 1, 4, "das Türschloss").halt())
                .s(new Haus(o.elektro, 0, "Geh in den Laden"))
                .s(new Nimm(o.elektro, 0, 0.8f, "die Funkgeräte", "EINPACKEN", 0x40a0e0))
                .s(new Nimm(o.elektro, 0, 0.35f, "die Drohne", "EINPACKEN", 0xe0e0e8).dazu(NADIA, "Beeil dich. Gegenüber ist Licht angegangen."))
                .s(new Raus("Raus hier!"))
                .s(new Hol(auto(m, "keil", o.strasse(o.elektro), 0x202830), "Beni wartet, steig ein").halt().dazu(BENI, "Taxi für zwei Diebe? Du fährst, ich habe eine Wurst in der Hand."))
                .s(new Weg(2.3f).dazu(NADIA, "Sirenen. Natürlich.", BENI, "Links! Nein, das andere Links!"))
                .s(new Gehe(() -> o.strasse(o.werkstatt), 10, "Bring die Beute in die Werkstatt").wagen())
                .s(new Rede(NADIA, "Sauber. Naja, fast sauber. Als Nächstes gehen wir ins Museum.", BENI, "Ich war noch nie im Museum.", NADIA, "Man merkt es."))));

        // ================================================================ 2. Das Museum
        a.add(new StoryMission("s2_fotos", 2, false, "Kulturinteressiert", NADIA, 1500,
                "Im Museum steht der Goldene Steinbock. Rocco hat ihn gestiftet, um sein Geld zu waschen.", "Nadia kennt jetzt jede Kamera beim Vornamen.", (m, o) -> m
                .s(new Foto(vor(o.museum), 24, "den Eingang des Museums").dazu(NADIA, "Der Steinbock ist aus massivem Gold. Rocco hat ihn dem Museum geschenkt, weil er so nett ist.", DU, "Und weil er ihn dort gratis bewachen lässt.", NADIA, "Du lernst schnell. Ich brauche Fotos vom Eingang."))
                .s(new Haus(o.museum, 0, "Geh hinein wie ein normaler Besucher"))
                .s(new Foto(() -> InnenPunkt.hinten(o.w), 7, "den Goldenen Steinbock").statue().dazu(NADIA, "Tu so, als würdest du den Text auf der Tafel lesen. Das macht sonst niemand."))
                .s(new Raus("Verlass das Museum"))
                .s(new Foto(() -> o.strasse(o.museum), 22, "die Strasse für die Flucht"))
                .s(new Rede(NADIA, "Perfekt. Zwei Wachen, ein Codeschloss, eine Einbahnstrasse. Das ist machbar."))));

        a.add(new StoryMission("s2_auto", 2, false, "Probefahrt", BENI, 2500,
                "Beni braucht für den Coup ein schnelles Auto. Der Besitzer weiss noch nichts davon.", "Der Wagen steht in Benis Werkstatt. Neue Farbe, neue Nummer, altes Problem.", (m, o) -> {
            Vector3 q = Places.nearestRoad(o.w.city, o.rand(o.werkstatt.x, o.werkstatt.z, 200, 330, 21).x, o.rand(o.werkstatt.x, o.werkstatt.z, 200, 330, 21).z, new Vector3());
            m.s(new Hol(auto(m, "supercar", q, 0x1c5fd0), "Klau den Föhn Orkan").dazu(BENI, "Föhn Orkan, 250 Sachen. Der Besitzer parkiert immer halb auf dem Trottoir.", BENI, "Moralisch gesehen ist das also gar kein Diebstahl."))
                .s(new Weg(2.2f).halt().dazu(BENI, "Der hat ja eine Alarmanlage! Wer macht denn so was?"))
                .s(new Sammle(() -> o.strecke(q, o.strasse(o.werkstatt), 7, 22), "Testfahrt: fahr durch die Ringe", 9, 170, true, true).dazu(BENI, "Und jetzt zeig, was er kann. Ich stoppe die Zeit."))
                .s(new Rede(BENI, "Nicht übel. Ich wäre schneller gewesen. Aber nicht übel."));
        }));

        a.add(new StoryMission("s2_karte", 2, false, "Zugangskarte", TRUDI, 2500,
                "Die Sicherheitsfirma des Museums sitzt im Hochhaus. Dort liegt die Karte für das Codeschloss.", "Mit der Karte geht im Museum fast jede Tür auf.", (m, o) -> m
                .s(new Haus(o.buero, 0, "Geh ins Bürohochhaus").dazu(TRUDI, "Früher hat man Schlösser gefeilt. Heute merkt man sich Farben. Das ist wie beim Jassen.", TRUDI, "Schau dir die Reihenfolge gut an und tippe sie nach."))
                .s(new Haus(o.buero, o.bueroStock, "Fahr zur Sicherheitsfirma"))
                .s(new Knack(o.buero, o.bueroStock, true, 1, 3, "den Schaltkasten").halt())
                .s(new Nimm(o.buero, o.bueroStock, 0.4f, "die Zugangskarte", "NEHMEN", 0x58d080))
                .s(new Raus("Verlass das Hochhaus").dazu(TRUDI, "Nimm noch einen Kugelschreiber mit. Man nimmt immer einen Kugelschreiber mit."))
                .s(new Gehe(vor(o.basis), 8, "Bring die Karte zu Trudi"))));

        a.add(new StoryMission("s2_museum", 2, true, "COUP: Der Goldene Steinbock", NADIA, 16000,
                "Alles ist vorbereitet. Jetzt musst du nur noch entscheiden, wie laut es wird.", "Der Steinbock steht jetzt bei Trudi auf dem Fernseher.", (m, o) -> m
                .s(new Haus(o.basis, 0, "Triff das Team in der Bar"))
                .s(new Treffe(NADIA, o.basis, 0))
                .s(new Wahl("museum", "Der Plan", "Wie holen wir den Steinbock?", "Leise", "Nachts, Code knacken, wenig Polizei", "leise", "Laut", "Tagsüber, Waffe in der Hand, +4000 CHF", "laut"))
                .s(gewaehlt(m, "museum", "leise", new Rede(NADIA, "Gut. Um elf, wenn die Wache ihren Kaffee holt.", TRUDI, "Ich habe die Karte manipuliert. Und Zimtsterne gemacht.")))
                .s(gewaehlt(m, "museum", "laut", new Rede(NADIA, "Mitten am Tag? Du bist verrückt. Gefällt mir.", BENI, "Endlich!")))
                .s(gewaehlt(m, "museum", "leise", nacht(m)))
                .s(gewaehlt(m, "museum", "laut", new Tu(() -> { m.welt().dayTime = 14; m.payout += 4000; WeaponSystem.get(m.welt()).giveWeapon(Weapon.SMG, 200); })))
                .s(mit(m, NADIA))
                .s(new Gehe(vor(o.museum), 5, "Geh zum Museum").halt())
                .s(new Haus(o.museum, 0, "Geh ins Museum"))
                .s(gewaehlt(m, "museum", "leise", new Knack(o.museum, 0, true, 2, 3, "die Vitrine")))
                .s(gewaehlt(m, "museum", "laut", new Tu(() -> ch.blockcity.police.WantedSystem.addHeat(m.welt(), 3f, 3f)).dazu(NADIA, "Alle auf den Boden! Das ist Kunst!")))
                .s(new Nimm(o.museum, 0, 0.75f, "den Goldenen Steinbock", "STEHLEN", 0xffc830))
                .s(new Raus("Raus mit dem Steinbock").dazu(NADIA, "Der ist schwerer, als er aussieht. Lauf!"))
                .s(new Hol(auto(m, "supercar", o.strasse(o.museum), 0x18181c), "Spring in den Orkan").halt())
                .s(gewaehlt(m, "museum", "leise", new Weg(2f)))
                .s(gewaehlt(m, "museum", "laut", new Weg(3.6f)))
                .s(new Gehe(() -> o.strasse(o.werkstatt), 10, "Fahr zu Beni").wagen())
                .s(new Rede(BENI, "Ein Geissbock? Dafür der ganze Aufwand?", NADIA, "Steinbock, Beni. Steinbock.", NADIA, "Rocco wird toben. Und jetzt holen wir meinen Bruder heim."))));

        // ================================================================ 3. Luca
        a.add(new StoryMission("s3_zbinden", 3, false, "Der nette Inspektor", NADIA, 3000,
                "Inspektor Zbinden hat Luca verhaftet. Nadia glaubt, dass er für Rocco arbeitet.", "Zbinden steht auf Roccos Lohnliste. Jetzt haben wir Bilder davon.", (m, o) -> {
            Vector3 treff = o.rand(o.polizei.x, o.polizei.z, 150, 260, 31);
            Beschatten b = new Beschatten(() -> o.strasse(o.polizei), "Inspektor Zbinden", 45);
            m.s(new Gehe(() -> o.strasse(o.polizei), 60, "Fahr zum Polizeiposten").dazu(NADIA, "Zbinden macht jeden Abend eine Spazierfahrt. Ich will wissen, wohin.", NADIA, "Folge ihm, aber kleb ihm nicht an der Stossstange."))
                .s(b.halt())
                .s(new Tu(() -> { m.stelle(ZBINDEN, treff.x, 0, treff.z); Vector3 r = Places.nearestWalkable(m.welt().city, treff.x + 1.6f, treff.z, new Vector3()); m.stelle(ROCCO, r.x, 0, r.z + 0.8f); }))
                .s(new Foto(punkt(treff), 26, "Zbinden und Rocco").dazu(NADIA, "Er trifft sich mit jemandem. Schleich dich an und mach ein Foto."))
                .s(new Rede(ROCCO, "Der Bub bleibt drin, bis ich etwas anderes sage.", ZBINDEN, "Das kostet extra, Herr Bernasconi.", NADIA, "Hast du das? Sag mir, dass du das hast.", DU, "Gestochen scharf. Sogar die Krawatte ist scheusslich scharf."));
        }));

        a.add(new StoryMission("s3_boot", 3, false, "Ware über Bord", BENI, 4000,
                "Roccos Leute haben ihre Schmuggelware ins Wasser geworfen, als die Seepolizei kam. Finderlohn für uns.", "Sechs Kisten Schweizer Uhren, eine davon läuft sogar.", (m, o) -> m
                .s(new Hol(() -> { Vector3 q = o.anleger(); return Boat.create(m.welt(), Boat.SPEED, q.x, q.z, 0); }, "Steig am Hafen ins Rennboot").dazu(BENI, "Ich werde seekrank, darum fährst du. Ich winke vom Steg."))
                .s(new Sammle(() -> o.bojen(6, 33), "Fisch die Kisten aus dem Wasser", 9, 230, false, true).halt())
                .s(new Gehe(() -> o.anleger(), 16, "Fahr zurück zum Steg").dazu(BENI, "Äh, komm zurück. Die Strandhaie stehen hier. Sie sehen nicht aus, als wollten sie baden."))
                .s(new Kampf(punkt(o.hafen), STRANDHAIE, 4, 1, "Schlag die Strandhaie zurück"))
                .s(new Rede(BENI, "Ich hatte alles unter Kontrolle.", DU, "Du hast dich in einem Fass versteckt.", BENI, "Unter Kontrolle!"))));

        a.add(new StoryMission("s3_befreiung", 3, true, "COUP: Besuchszeit", NADIA, 8000,
                "Luca sitzt in der Zelle im Posten. Besuchszeit ist vorbei, wir kommen trotzdem.", "Luca ist frei.", (m, o) -> m
                .s(waffe(m, Weapon.SMG, 240))
                .s(new Gehe(vor(o.polizei), 14, "Geh zum Polizeiposten").dazu(NADIA, "Beni wartet hinten mit laufendem Motor. Du gehst hinein und holst Luca.", TRUDI, "Zieh eine Schutzweste an. Und einen Schal."))
                .s(new Zelle(o.polizei, LUCA).halt())
                .s(new Rede(LUCA, "Wer bist du denn?", DU, "Ein Freund deiner Schwester. Kopf runter!"))
                .s(new Raus("Bring Luca hinaus"))
                .s(new Hol(auto(m, "suv", o.strasse(o.polizei), 0x303a30), "Steigt in die Gämse").halt())
                .s(new Weg(4f).dazu(LUCA, "Vier Jahre habe ich mir frische Luft gewünscht. Mit weniger Blei hatte ich gehofft."))
                .s(new Gehe(() -> o.strasse(o.basis), 10, "Bring Luca zu Nadia").wagen())
                .s(new Haus(o.basis, 0, "Geh mit Luca hinein"))
                .s(new Treffe(NADIA, o.basis, 0))
                .s(new Rede(NADIA, "Luca!", LUCA, "Schwesterherz. Du hast mir nie Guetzli geschickt.", NADIA, "Ich habe dir einen Fluchtwagen geschickt.", LUCA, "Hör zu. Ich weiss, wann Rocco sein Bargeld bewegt. Willst du es hören oder nicht?"))));

        a.add(new StoryMission("s3_transport", 3, true, "COUP: Der Geldtransporter", LUCA, 22000,
                "Luca kennt die Route von Roccos Geldtransporter. Er fährt nicht schnell, aber er hält viel aus.", "Rocco hat Kopfweh. Wir haben Geldsäcke.", (m, o) -> m
                .s(waffe(m, Weapon.RIFLE, 240))
                .s(new Hol(auto(m, "grat", o.strasse(o.werkstatt), 0x4a4a42), "Hol den Geländewagen bei Beni").dazu(LUCA, "Der Transporter ist gepanzert. Rammen hilft, schiessen auch. Reden eher nicht.", BENI, "Ich habe vorne eine Stange angeschweisst. Kunst am Bau."))
                .s(mit(m, LUCA))
                .s(new Jagd(() -> Places.nearestRoad(o.w.city, (o.bank.x + o.werkstatt.x) / 2 + 60, (o.bank.z + o.werkstatt.z) / 2, new Vector3()), "armored", "den Geldtransporter", 13, 700).halt())
                .s(new Sammle(() -> m.rundum(6, 6), "Sammle die Geldsäcke ein", 2.6f, 90, false, false).saecke().dazu(LUCA, "Schnell, schnell! Das ist unsere Altersvorsorge!"))
                .s(new Weg(3.2f))
                .s(new Gehe(vor(o.werkstatt), 10, "Bring das Geld in die Werkstatt"))
                .s(new Rede(LUCA, "Mit dir kann man arbeiten.", NADIA, "Das war nur das Taschengeld. Der Rest liegt in der Kantonalbank.", LUCA, "Alles? Auch die Konten aus dem Tessin?", NADIA, "Warum fragst du so genau?", LUCA, "Nur so."))));

        // ================================================================ 4. Die Bank
        a.add(new StoryMission("s4_plaene", 4, false, "Baupläne", TRUDI, 4000,
                "Der Tresorraum der Bank wurde umgebaut. Die Pläne liegen beim Architekten, weit oben im Turm.", "Trudi hat die Pläne an den Kühlschrank gehängt.", (m, o) -> {
            int[] h = ch.blockcity.innen.Stockwerke.halte(o.turm);
            int stock = h[h.length / 2];
            m.s(new Haus(o.turm, 0, "Geh in den Turm").dazu(TRUDI, "Der Architekt hat den Tresor von 1974 ersetzt. Das nehme ich persönlich.", TRUDI, "Bring mir die Pläne. Und schau, ob er Nussgipfel hat."))
                .s(new Haus(o.turm, stock, "Fahr zum Architekturbüro"))
                .s(new Knack(o.turm, stock, false, 2, 4, "den Planschrank").halt())
                .s(new Nimm(o.turm, stock, 0.5f, "die Baupläne", "EINROLLEN", 0x5a90e0))
                .s(new Haus(o.turm, 0, "Hinunter in die Lobby").dazu(TRUDI, "Da ist jemand unten in der Lobby. Es sind Roccos Leute, sie riechen bis hierher."))
                .s(new Raus("Raus aus dem Turm"))
                .s(new Kampf(vor(o.turm), ROSTRABEN, 4, 2, "Kämpf dich frei").halt())
                .s(new Gehe(vor(o.basis), 8, "Bring Trudi die Pläne"));
        }));

        a.add(new StoryMission("s4_versteck", 4, false, "Hausbesuch", NADIA, 5000,
                "Roccos Leute lagern Sprengstoff in ihrem Versteck. Den können wir für die Bank gut brauchen.", "Ein Versteck weniger, ein Rucksack Sprengstoff mehr.", (m, o) -> m
                .s(waffe(m, Weapon.SHOTGUN, 40)).s(mit(m, NADIA))
                .s(new Haus(o.versteck, 0, "Stürm das Versteck der Bande").dazu(NADIA, "Diesmal komme ich mit. Ich habe seit Tagen schlechte Laune."))
                .s(new Kampf(null, ROSTRABEN, 4, 2, "Räum das Versteck").im(o.versteck, 0).halt())
                .s(new Nimm(o.versteck, 0, 0.8f, "den Sprengstoff", "VORSICHTIG NEHMEN", 0xe05030))
                .s(new Raus("Verlass das Versteck").dazu(NADIA, "Nicht schütteln. Ich meine es ernst."))
                .s(new Gehe(vor(o.werkstatt), 9, "Bring den Sprengstoff zu Beni"))
                .s(new Rede(BENI, "Super, ich stelle ihn neben das Schweissgerät.", NADIA, "Beni.", BENI, "War ein Witz. Ich stelle ihn neben das Benzin."))));

        a.add(new StoryMission("s4_heli", 4, false, "Luftpost", BENI, 6000,
                "Falls in der Bank alles schiefgeht, brauchen wir einen zweiten Weg hinaus. Der führt nach oben.", "Der Heli steht bereit. Hoffentlich brauchen wir ihn nicht.", (m, o) -> {
            Vector3 q = Places.nearestRoad(o.w.city, o.rand(o.basis.x, o.basis.z, 120, 220, 43).x, o.rand(o.basis.x, o.basis.z, 120, 220, 43).z, new Vector3());
            m.s(new Kampf(punkt(q), NEBELWOELFE, 4, 1, "Nimm den Nebelwölfen den Heli ab").dazu(BENI, "Die Nebelwölfe haben einen Heli auf der Strasse stehen. Auf der Strasse! Mit Parkscheibe!"))
                .s(new Hol(heli(m, q), "Steig in den Heli").halt())
                .s(new Dach(o.buero, "Lande auf dem Dach des Bürohochhauses und steig aus").dazu(BENI, "Hoch mit HOCH, runter mit RUNTER. Mehr weiss ich auch nicht, ich fahre Autos."))
                .s(new Rede(BENI, "Du stehst! Auf einem Dach! Und nichts brennt!", LUCA, "Gute Arbeit. Den merke ich mir."));
        }));

        a.add(new StoryMission("s4_bank", 4, true, "COUP: Die Kantonalbank", NADIA, 60000,
                "Darauf haben wir hingearbeitet. Roccos ganzes Geld liegt unter der Bank.", "Der grösste Bankraub in der Geschichte von Block City.", (m, o) -> m
                .s(new Haus(o.basis, 0, "Triff das Team in der Bar"))
                .s(new Treffe(NADIA, o.basis, 0))
                .s(new Rede(NADIA, "Trudi hat zwei Pläne. Beide sind schlecht, einer ist nur weniger schlecht."))
                .s(new Wahl("bank", "Der Plan", "Wie kommen wir in den Tresor?", "Der stille Code", "Trudis Code, weniger Polizei", "leise", "Die Vordertür", "Tresor aufbrechen, +15000 CHF, 5 Sterne", "laut"))
                .s(new Wahl("fahrer", "Das Fluchtauto", "Wer bringt uns weg?", "Beni", "Schneller Wagen, er will 10000 CHF", "beni", "Luca", "Kastenwagen, will nichts dafür", "luca"))
                .s(new Tu(() -> { if (m.sys.wahl("bank").equals("laut")) m.payout += 15000; if (m.sys.wahl("fahrer").equals("beni")) m.payout -= 10000; }))
                .s(waffe(m, Weapon.RIFLE, 300))
                .s(gewaehlt(m, "fahrer", "luca", new Rede(LUCA, "Gratis, weil wir Familie sind.", TRUDI, "Gratis ist das teuerste Wort, das ich kenne.")))
                .s(mit(m, NADIA))
                .s(new Gehe(vor(o.bank), 8, "Geht zur Kantonalbank").halt())
                .s(new Haus(o.bank, 0, "Geht in die Bank"))
                .s(gewaehlt(m, "bank", "leise", new Knack(o.bank, 0, true, 2, 3, "die Alarmanlage").dazu(TRUDI, "Ich bin am Funk. Atme durch die Nase und merk dir die Farben.")))
                .s(gewaehlt(m, "bank", "leise", new Raub(o.bank, 6, true)))
                .s(gewaehlt(m, "bank", "laut", new Raub(o.bank, 8, false).dazu(NADIA, "Guten Tag, das ist ein Überfall! Wer sich hinlegt, ist vor dem Znacht wieder daheim.")))
                .s(new Raus("Raus aus der Bank!").dazu(NADIA, "Voll. Mehr kann ich nicht tragen. Los!"))
                .s(gewaehlt(m, "fahrer", "beni", new Hol(auto(m, "supercar", o.strasse(o.bank), 0xc02020), "Zu Benis Wagen!").halt()))
                .s(gewaehlt(m, "fahrer", "luca", new Hol(auto(m, "van", o.strasse(o.bank), 0x50585a), "Zu Lucas Kastenwagen!").halt()))
                .s(gewaehlt(m, "bank", "leise", new Weg(3.4f)))
                .s(gewaehlt(m, "bank", "laut", new Weg(5f)))
                .s(new Gehe(() -> o.strasse(o.werkstatt), 10, "Bringt das Geld in die Werkstatt").wagen())
                .s(new Rede(NADIA, "Wir haben es geschafft. Wir haben es wirklich geschafft!", LUCA, "Ich bringe das Geld ins Versteck. Ruht euch aus.", TRUDI, "Hm.", DU, "Was, hm?", TRUDI, "Nichts. Nur hm."))));

        // ================================================================ 5. Verrat
        a.add(new StoryMission("s5_falle", 5, false, "Der leere Tisch", TRUDI, 3000,
                "Das Geld ist weg. Luca auch. Trudi hat es gerochen.", "Luca hat uns an Rocco verkauft.", (m, o) -> {
            Vector3 q = o.rand(o.basis.x, o.basis.z, 170, 280, 51);
            m.s(new Gehe(punkt(q), 7, "Geh zu Lucas Treffpunkt").dazu(NADIA, "Luca hat geschrieben. Er will das Geld übergeben, aber nicht in der Bar.", TRUDI, "Nimm genug Munition mit, Bueb. Mein Knie zieht, und mein Knie irrt sich nie."))
                .s(new Rede(ROCCO, "Schau an. Der Steinbockdieb.", DU, "Wo ist Luca?", ROCCO, "Der Bub arbeitet wieder für mich. Eigentlich hat er nie damit aufgehört. Macht ihn fertig!"))
                .s(new Kampf(punkt(q), ROSTRABEN, 5, 3, "Überleb den Hinterhalt").halt())
                .s(new Weg(2f))
                .s(new Gehe(vor(o.basis), 8, "Zurück zur Bar"))
                .s(new Haus(o.basis, 0, "Sag es Nadia"))
                .s(new Treffe(NADIA, o.basis, 0))
                .s(new Rede(DU, "Es war Luca. Von Anfang an.", NADIA, "Ich habe meinen eigenen Bruder aus dem Gefängnis geholt, damit er mich ausraubt.", NADIA, "Gib mir fünf Minuten. Dann gehen wir ihn holen."));
        }));

        a.add(new StoryMission("s5_kurier", 5, false, "Roccos Kurier", BENI, 5000,
                "Ein Kurier bringt Rocco jeden Tag die Tresorcodes. Heute kommt er nicht an.", "Das Geld liegt ganz oben im Turm.", (m, o) -> m
                .s(new Hol(auto(m, "supercar", o.strasse(o.werkstatt), 0xe0a020), "Nimm Benis schnellsten Wagen").dazu(BENI, "Luca hat mir noch 50 Franken geschuldet. Das ist jetzt also persönlich."))
                .s(mit(m, BENI))
                .s(new Jagd(() -> o.strecke(o.strasse(o.werkstatt), o.strasse(o.turm), 2, 52).first(), "sports", "Roccos Kurier", 19, 420).halt().dazu(BENI, "Da vorne! Der gelbe Fleck am Horizont!"))
                .s(new Nimm(() -> Places.nearestWalkable(m.welt().city, m.ort.x + 3, m.ort.z + 3, new Vector3()), "das Handy des Kuriers", "NEHMEN", 0x303038))
                .s(new Rede(BENI, "Penthouse im Turm, Codes für den Lift, alles da.", BENI, "Und 312 ungelesene Nachrichten von seiner Mutter."))
                .s(new Weg(2.4f))
                .s(new Gehe(vor(o.basis), 8, "Bring das Handy zu Nadia"))));

        a.add(new StoryMission("s5_akte", 5, false, "Akte Zbinden", TRUDI, 6000,
                "Solange Zbinden Rocco deckt, kommen wir nie davon. Trudi kennt einen Redaktor.", "Zbinden steht morgen auf der Titelseite.", (m, o) -> m
                .s(new Haus(o.buero, 0, "Geh ins Bürohochhaus").dazu(TRUDI, "Zbinden hat im Hochhaus ein Büro gemietet. Ein Polizist mit Zweitbüro, dass ich nicht lache."))
                .s(new Haus(o.buero, o.bueroStock, "Fahr zu Zbindens Zweitbüro"))
                .s(new Knack(o.buero, o.bueroStock, false, 3, 4, "Zbindens Aktenschrank").halt())
                .s(new Knack(o.buero, o.bueroStock, true, 3, 3, "Zbindens Computer"))
                .s(new Nimm(o.buero, o.bueroStock, 0.4f, "die Akte", "NEHMEN", 0xd8c080))
                .s(new Haus(o.buero, 0, "Hinunter ins Erdgeschoss").halt().dazu(ZBINDEN, "Sie da! Legen Sie die Akte hin, dann reden wir über Ihre Zukunft.", DU, "Reden Sie lieber über Ihre."))
                .s(new Raus("Raus hier"))
                .s(new Weg(4f))
                .s(new Gehe(vor(o.pfand), 8, "Bring die Akte zu Herrn Lüthi"))
                .s(new Rede(TRUDI, "Lüthis Schwiegersohn ist beim Block-City-Blatt. So, und jetzt der Turm."))));

        a.add(new StoryMission("s5_turm", 5, true, "FINALE: Der Turm", NADIA, 120000,
                "Rocco und Luca sitzen mit unserem Geld im obersten Stock. Unten stehen seine Leute, also kommen wir von oben.", "Block City gehört wieder sich selbst. Und ein bisschen dir.", (m, o) -> m
                .s(new Tu(() -> { WeaponSystem s = WeaponSystem.get(m.welt()); s.giveWeapon(Weapon.RIFLE, 400); s.giveWeapon(Weapon.SHOTGUN, 60); }))
                .s(mit(m, NADIA))
                .s(new Hol(heli(m, o.strasse(o.basis)), "Steig mit Nadia in den Heli").dazu(NADIA, "Beni hat den Heli geholt. Frag nicht, wie er ihn auf die Strasse gebracht hat.", BENI, "Rückwärts!"))
                .s(new Dach(o.turm, "Lande auf dem Turm und steig aus").halt().dazu(NADIA, "Unten warten zwanzig Mann. Auf dem Dach wartet niemand, weil Rocco Angst vor der Höhe hat."))
                .s(new Haus(o.turm, o.turmStock, "Nimm den Lift hinunter ins Penthouse").halt())
                .s(new Kampf(null, ROSTRABEN, 4, 3, "Schalte Roccos Leibwache aus").im(o.turm, o.turmStock).dazu(ROCCO, "Was macht der Steinbockdieb in meinem Wohnzimmer?", NADIA, "Kündigen."))
                .s(new Treffe(LUCA, o.turm, o.turmStock).halt())
                .s(new Rede(LUCA, "Nicht schiessen! Rocco ist durch den Hinterausgang weg. Das Geld ist noch da.", NADIA, "Warum, Luca?", LUCA, "Ich habe ihm so viel geschuldet, dass vier Jahre Gefängnis der gute Teil waren.", NADIA, "Was machen wir mit ihm? Sag du es. Ich kann es nicht."))
                .s(new Wahl("ende", "Luca", "Er steht mit erhobenen Händen vor dem Geld.", "Lass ihn gehen", "Er bleibt Nadias Bruder", "gnade", "Übergib ihn der Polizei", "Du bekommst seinen Anteil, +30000 CHF", "strafe"))
                .s(gewaehlt(m, "ende", "gnade", new Rede(DU, "Verschwinde. Und schreib deiner Schwester eine Karte.", LUCA, "Danke. Wirklich.", NADIA, "Er wird nie schreiben. Aber danke.")))
                .s(gewaehlt(m, "ende", "strafe", new Rede(DU, "Der Lift geht nach unten, Luca. Dort warten Leute mit Handschellen.", LUCA, "Das ist wohl fair.", NADIA, "Diesmal schicke ich dir Guetzli.")))
                .s(new Tu(() -> { if (m.sys.wahl("ende").equals("strafe")) m.payout += 30000; m.ohne(LUCA); }))
                .s(new Nimm(o.turm, o.turmStock, 0.8f, "Roccos Geldkoffer", "NEHMEN", 0x5a3a20))
                .s(new Raus("Raus aus dem Turm, Lift ins Erdgeschoss"))
                .s(new Weg(4.5f).halt().dazu(ZBINDEN, "Hier spricht Inspektor Zbinden! Äh, Moment. Wer hat diese Zeitung gedruckt?"))
                .s(new Gehe(vor(o.basis), 8, "Zurück in die Bar"))
                .s(new Haus(o.basis, 0, "Geh hinein"))
                .s(new Treffe(TRUDI, o.basis, 0))
                .s(new Rede(TRUDI, "Da seid ihr ja. Die Zimtsterne sind kalt, der Whisky ist warm.", BENI, "Rocco hat man am Bahnhof verhaftet. Er wollte ohne Billett fahren!", NADIA, "Ausgerechnet.", NADIA, "Und du? Was machst du jetzt mit deinem Anteil?", DU, "Etwas zum Anziehen kaufen, das nicht nach Tourist aussieht."))));
    }

    /** Hinterer Teil des Raums, in dem ich gerade stehe. */
    private static final class InnenPunkt {
        static Vector3 hinten(ch.blockcity.GameWorld w) { return ch.blockcity.innen.InnenSystem.get(w).punkt(0.75f, new Vector3()); }
    }
}
