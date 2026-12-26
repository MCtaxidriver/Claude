package ch.blockcity.firma;

import ch.blockcity.GameWorld;
import ch.blockcity.economy.Boerse;
import ch.blockcity.economy.Markt;
import ch.blockcity.economy.MenuPanel;
import ch.blockcity.economy.MenuUi;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;

/** Entscheidungen aus dem Firmenalltag. Jede hat Folgen für Kasse, Stimmung, Ruf oder den Markt, und nicht jede ist sauber. */
final class Ereignisse {
    private Ereignisse() { }
    private static final Color ROT = new Color(1f, .5f, .4f, 1), GRUEN = new Color(.5f, 1f, .6f, 1), GOLD = new Color(1f, .85f, .25f, 1);
    static final int ANZAHL = 18;
    private static final Array<Integer> letzte = new Array<>();

    static void zufall(Firma f, GameWorld w) {
        for (int k = 0; k < 20; k++) { int i = MathUtils.random(ANZAHL - 1); if (letzte.contains(i, false) || !passt(f, i)) continue; letzte.add(i); if (letzte.size > 9) letzte.removeIndex(0); zeige(f, w, i); return; }
    }
    private static boolean passt(Firma f, int i) {
        return switch (i) { case 0 -> f.moral < 55 && f.leute[0] >= 8; case 1 -> !f.chef[5]; case 3 -> f.sparteVon(Markt.RUESTUNG) != null; case 4, 14 -> f.leute[1] > 2; case 7 -> f.alle() > 30; case 9 -> f.kasse > 200000; case 11 -> f.sparteVon(Markt.ESSEN) != null; case 12 -> f.bau[Firma.WERK] >= 2; case 16 -> f.alle() > 12; default -> true; };
    }
    private static void folge(GameWorld w, Firma f, String t, boolean gut) { f.allen(t, gut ? GRUEN : ROT); MenuUi.close(); f.sichern(); }
    private static MenuPanel.Item o(MenuPanel m, String was, String sub, Runnable r) { MenuPanel.Item i = m.add(was, null, pp -> r.run()); i.sub = sub; return i; }
    private static boolean glueck(double p) { return MathUtils.random() < p; }

    static void zeige(Firma f, GameWorld w, int i) {
        MenuPanel m = new MenuPanel(f.name); double g = Math.max(8000, f.umsatz[23]); double klein = g * .08, mittel = g * .3, gross = g * .8; String kl = Firma.chf(klein), mi = Firma.chf(mittel), gr = Firma.chf(gross);
        Markt k = Markt.get(w); Firma.Sparte s = f.sparten.first(); String prod = Firma.PRODUKT[s.sektor][s.stufe - 1];
        switch (i) {
            case 0 -> { m.text = "STREIK! Die Leute stehen vor dem Tor und grillieren. Sie wollen mehr Lohn und bessere Bratwürste.";
                o(m, "Lohn um 10 % erhöhen", "Stimmung steigt deutlich", () -> { f.lohn = Math.min(1.8f, f.lohn + .1f); f.moral = Math.min(100, f.moral + 25); folge(w, f, "Der Streik ist vorbei, die Würste sind gegessen", true); });
                o(m, "Mitgrillieren und zuhören", "Kostet " + kl + ", hilft meistens", () -> { f.kasse -= klein; boolean ja = glueck(.65); f.moral = Math.min(100, f.moral + (ja ? 18 : 4)); folge(w, f, ja ? "Man mag dich. Man arbeitet wieder" : "Die Wurst war gut, die Stimmung nicht", ja); });
                o(m, "Aussitzen", "Kostet einen halben Monat Umsatz", () -> { f.kasse -= g * .5; f.moral = Math.max(5, f.moral - 10); f.ruf = Math.max(0, f.ruf - 5); folge(w, f, "Nach zwei Wochen kamen alle zurück. Niemand grüsst mehr", false); }); }
            case 1 -> { m.text = "HACKERANGRIFF! Alle Bildschirme zeigen einen lachenden Steinbock. Er verlangt Lösegeld.";
                o(m, "Zahlen", mi + ", und hoffen", () -> { f.kasse -= mittel; boolean ja = glueck(.7); if (!ja) f.kasse -= mittel; folge(w, f, ja ? "Die Daten sind zurück, der Steinbock bedankt sich" : "Bezahlt, und trotzdem ist alles weg", ja); });
                o(m, "Backup einspielen", f.technik[4] > 0 ? "Eure Sicherheit ist vorbereitet" : "Habt ihr überhaupt eines?", () -> { boolean ja = glueck(.3 + .3 * f.technik[4]); if (!ja) { f.kasse -= gross; for (Firma.Sparte q : f.sparten) q.forschung *= .5f; } folge(w, f, ja ? "Backup gefunden, nach zehn Minuten läuft alles" : "Das Backup war von 2009. Verlust " + gr, ja); }); }
            case 2 -> { m.text = "Eine Journalistin vom BLOCK ANZEIGER will wissen, warum die Firma so schnell wächst.";
                o(m, "Offen Auskunft geben", "Ruf hängt von der Stimmung im Betrieb ab", () -> { boolean ja = f.moral > 55; f.ruf = MathUtils.clamp(f.ruf + (ja ? 9 : -6), 0, 100); folge(w, f, ja ? "Schlagzeile: Hier arbeitet man gern" : "Schlagzeile: Kaffee nur auf Antrag", ja); });
                o(m, "Ganzseitiges Inserat buchen", mi + ", dafür freundlicher Artikel", () -> { f.kasse -= mittel; f.ruf = Math.min(100, f.ruf + 5); folge(w, f, "Der Artikel ist sehr freundlich. Das Inserat auch", true); });
                o(m, "Kein Kommentar", "Macht neugierig", () -> { f.ruf = Math.max(0, f.ruf - 3); k.verdacht = Math.min(99, k.verdacht + 6); folge(w, f, "Kein Kommentar steht jetzt auf Seite eins", false); }); }
            case 3 -> { m.text = "Ein Herr mit Sonnenbrille möchte " + prod + " kaufen. Sein Land steht auf der Sperrliste. Er zahlt bar.";
                o(m, "Ablehnen", "Ruf steigt", () -> { f.ruf = Math.min(100, f.ruf + 6); folge(w, f, "Anständig geblieben. Bern schickt eine Karte", true); });
                o(m, "Liefern, aber als Gartengerät deklariert", "Bringt " + Firma.chf(gross * 1.5) + ", riecht nach Ärger", () -> { f.kasse += gross * 1.5; if (glueck(.4)) { double b = gross * 2.4; f.kasse -= b; f.ruf = Math.max(0, f.ruf - 18); k.sperre[Markt.RUESTUNG] = Math.max(k.sperre[Markt.RUESTUNG], 6); w.wantedLevel = Math.max(w.wantedLevel, 3); w.reportCrime("fraud", w.player.pos, 3); folge(w, f, "Der Zoll hat noch nie so grosse Gartengeräte gesehen. Busse " + Firma.chf(b), false); } else folge(w, f, "Niemand hat gefragt. Diesmal", true); }); }
            case 4 -> { m.text = "Die beste Forscherin hat ein Angebot von " + Boerse.FIRMA[MathUtils.random(Boerse.N - 1)] + ". Sie bringt es gleich mit.";
                o(m, "Mehr bieten", mi, () -> { f.kasse -= mittel; f.moral = Math.min(100, f.moral + 4); s.forschung += Firma.produktKosten(s) * .12f; folge(w, f, "Sie bleibt und hat sogar eine neue Idee", true); });
                o(m, "Gehen lassen", "Forschung verliert Schwung", () -> { f.leute[1] = Math.max(0, f.leute[1] - 1); s.forschung *= .75f; folge(w, f, "Sie nahm auch die Kaffeemaschine mit", false); }); }
            case 5 -> { m.text = "Jemand verkauft dir die Pläne eines Konkurrenten. Auf dem USB Stick klebt noch Fondue.";
                o(m, "Kaufen und nachbauen", mi + ", grosser Sprung in der Forschung", () -> { f.kasse -= mittel; if (glueck(.3)) { f.kasse -= gross; f.ruf = Math.max(0, f.ruf - 12); folge(w, f, "Klage wegen Werkspionage: " + gr, false); } else { s.forschung += Firma.produktKosten(s) * .4f; folge(w, f, "Die Pläne sind gut. Du hast sie nie gesehen", true); } });
                o(m, "Den Konkurrenten warnen", "Ruf steigt, er revanchiert sich", () -> { f.ruf = Math.min(100, f.ruf + 7); Markt.Meldung q = k.tipp(); w.toast("Zum Dank ein Hinweis: " + Boerse.FIRMA[q.firma] + " wird " + (q.staerke > 0 ? "steigen" : "fallen"), 8, GOLD); folge(w, f, "Ehrlich währt am längsten", true); }); }
            case 6 -> { m.text = "Beim Produkt " + prod + " fällt nach zwei Wochen der Deckel ab. Bisher hat es niemand gemerkt.";
                o(m, "Rückruf für alle", mi + ", Ruf bleibt sauber", () -> { f.kasse -= mittel; f.ruf = Math.min(100, f.ruf + 5); s.qualitaet = Math.min(100, s.qualitaet + 6); folge(w, f, "Vorbildlicher Rückruf. Die Kundschaft staunt", true); });
                o(m, "Leim mitliefern", kl, () -> { f.kasse -= klein; boolean ja = glueck(.5); f.ruf = MathUtils.clamp(f.ruf + (ja ? 2 : -9), 0, 100); folge(w, f, ja ? "Der Leim ist jetzt beliebter als das Produkt" : "Es gibt ein Video. Es hat vier Millionen Klicks", ja); });
                o(m, "Schweigen", "Kostet nichts. Vielleicht", () -> { if (glueck(.55)) { f.kasse -= gross; f.ruf = Math.max(0, f.ruf - 16); folge(w, f, "Sammelklage! " + gr + " weg", false); } else folge(w, f, "Offenbar mögen alle das Produkt ohne Deckel", true); }); }
            case 7 -> { m.text = "Die Gewerkschaft schlägt die Viertagewoche vor. Freitag wäre dann Wandertag.";
                o(m, "Einführen", "Stimmung stark, 8 % weniger Leute an den Linien nötig", () -> { f.moral = Math.min(100, f.moral + 22); f.kasse -= klein; f.ruf = Math.min(100, f.ruf + 6); folge(w, f, "Am Freitag grüssen sich alle auf dem Wanderweg", true); });
                o(m, "Ablehnen", "Stimmung sinkt", () -> { f.moral = Math.max(5, f.moral - 12); folge(w, f, "Am Freitag husten jetzt auffällig viele", false); }); }
            case 8 -> { m.text = "Die Bank bietet eine Absicherung gegen Zinsen an. Leitzins heute: " + Markt.prozent(k.leitzins) + ".";
                o(m, "Wette auf steigende Zinsen", "Einsatz " + mi, () -> zinswette(w, f, mittel, true)); o(m, "Wette auf sinkende Zinsen", "Einsatz " + mi, () -> zinswette(w, f, mittel, false)); o(m, "Nein, wir produzieren Dinge", null, () -> folge(w, f, "Langweilig. Vernünftig. Gut", true)); }
            case 9 -> { m.text = "Ein Berater im engen Anzug kennt eine Insel, auf der es sehr sonnig ist und kaum Steuern gibt.";
                o(m, "Einen Viertel der Kasse verschieben", "Die Fahndung schläft nicht jeden Monat", () -> { double x = f.kasse * .25; f.kasse -= x; f.schwarzgeld += (int) Math.min(1e9, x); folge(w, f, Firma.chf(x) + " sind jetzt sehr sonnig angelegt", true); });
                o(m, "Hinauswerfen", "Ruf steigt", () -> { f.ruf = Math.min(100, f.ruf + 4); folge(w, f, "Der Berater hat seinen Schirm vergessen", true); }); }
            case 10 -> { m.text = "Der FC Block City sucht einen Hauptsponsor. Letzte Saison: Platz neun von zehn.";
                o(m, "Hauptsponsor werden", mi + ", Ruf steigt, wenn sie gewinnen", () -> { f.kasse -= mittel; boolean ja = glueck(.5); f.ruf = MathUtils.clamp(f.ruf + (ja ? 14 : 3), 0, 100); folge(w, f, ja ? "Cupsieg! Dein Name ist in jedem Wohnzimmer" : "0 zu 6. Aber das Trikot sah gut aus", ja); });
                o(m, "Lieber den Jodelklub", kl, () -> { f.kasse -= klein; f.ruf = Math.min(100, f.ruf + 5); folge(w, f, "Der Jodelklub singt jetzt am Montag im Büro", true); }); o(m, "Kein Sponsoring", null, () -> folge(w, f, "Gespart", true)); }
            case 11 -> { m.text = "Eine Milchlieferung ist sauer. Der Käsermeister sagt: Das kann man auch als Spezialität verkaufen.";
                o(m, "Neue Sorte: Wilder Föhn", "Mutig", () -> { boolean ja = glueck(.6); f.kasse += ja ? gross : -mittel; folge(w, f, ja ? "Kult! Schlangen bis zum Bahnhof" : "Drei Kantone riechen es immer noch", ja); }); o(m, "Entsorgen", kl, () -> { f.kasse -= klein; folge(w, f, "Die Fische im See sind verwirrt", true); }); }
            case 12 -> { m.text = "In der Werkhalle nistet ein seltener Alpensegler. Der Naturschutz will die Halle zwei Monate schliessen.";
                o(m, "Nest schützen und umbauen", mi, () -> { f.kasse -= mittel; f.ruf = Math.min(100, f.ruf + 9); folge(w, f, "Der Vogel heisst jetzt Dividende und hat drei Junge", true); }); o(m, "Ganz leise weiterproduzieren", "Wenn es niemand merkt", () -> { boolean ja = glueck(.5); if (!ja) { f.kasse -= gross; f.ruf = Math.max(0, f.ruf - 10); } folge(w, f, ja ? "Der Vogel mag das Brummen" : "Busse und böse Leserbriefe: " + gr, ja); }); }
            case 13 -> { m.text = "Ein Start-up aus der Nachbarhalle ist pleite. Du könntest es für wenig Geld übernehmen.";
                o(m, "Übernehmen", mi, () -> { f.kasse -= mittel; boolean ja = glueck(.6); if (ja) { f.leute[1] = Math.min(f.platzLabor(), f.leute[1] + 3); s.forschung += Firma.produktKosten(s) * .25f; } folge(w, f, ja ? "Drei kluge Köpfe und ein Töggelikasten gehören jetzt dir" : "Übrig war nur der Töggelikasten", ja); }); o(m, "Nein danke", null, () -> folge(w, f, "Die Nachbarhalle ist jetzt ein Escape Room", true)); }
            case 14 -> { m.text = "Die Forschung hat aus Versehen etwas erfunden, das nach Zimt riecht und schwebt.";
                o(m, "Weiterforschen", "Alles oder nichts", () -> { if (glueck(.4)) { s.forschung = Math.max(s.forschung, Firma.produktKosten(s) * .92f); folge(w, f, "Durchbruch! Der Zimt war die Lösung", true); } else { s.forschung *= .6f; f.kasse -= klein; folge(w, f, "Es schwebte davon. Durchs Dach", false); } }); o(m, "Idee verkaufen", "Bringt " + mi, () -> { f.kasse += mittel; folge(w, f, "Verkauft an einen Mann mit Bart", true); }); }
            case 15 -> { m.text = "Der Stadtrat will vor dem Werk Tempo 20 und einen Blumentrog. Die Lastwagen passen nicht mehr durch.";
                o(m, "Stadtrat zum Essen einladen", kl + ", völlig legal", () -> { f.kasse -= klein; boolean ja = glueck(.75); if (!ja) k.verdacht = Math.min(99, k.verdacht + 12); folge(w, f, ja ? "Der Blumentrog steht jetzt vor der Konkurrenz" : "Es gibt Fotos vom Dessert", ja); }); o(m, "Kleinere Lastwagen", mi, () -> { f.kasse -= mittel; f.ruf = Math.min(100, f.ruf + 5); folge(w, f, "Die Kinder winken den kleinen Lastwagen", true); }); }
            case 16 -> { m.text = "Der Kaffee im Büro ist ein Skandal. Es gibt eine Petition mit " + Math.max(9, f.alle() * 2 / 3) + " Unterschriften.";
                o(m, "Italienische Maschine", kl, () -> { f.kasse -= klein; f.moral = Math.min(100, f.moral + 12); folge(w, f, "Produktivität plus elf Prozent, Zittern plus vierzig", true); }); o(m, "Tee ist auch gut", "Mutig", () -> { f.moral = Math.max(5, f.moral - 9); folge(w, f, "Man hat dir den Stuhl verstellt", false); }); }
            default -> { m.text = "Ein grosser Kunde zahlt erst in sechs Monaten. Oder sofort, mit 30 % Rabatt.";
                o(m, "Sofort mit Rabatt", "+ " + mi, () -> { f.kasse += mittel; folge(w, f, "Geld ist da", true); }); o(m, "Warten", "Vielleicht " + Firma.chf(mittel * 1.6) + ", vielleicht nichts", () -> { boolean ja = glueck(.72); if (ja) f.kasse += mittel * 1.6; folge(w, f, ja ? "Der Kunde hat gezahlt, sogar mit Karte" : "Der Kunde wohnt jetzt auf den Bananeninseln", ja); }); }
        }
        f.frage(m);
    }
    private static void zinswette(GameWorld w, Firma f, double e, boolean hoch) {
        f.kasse -= e; Markt k = Markt.get(w); float alt = k.leitzins; k.zinsentscheid(k.teuerung > 2 ? glueck(.7) ? .25f : -.25f : glueck(.55) ? -.25f : .25f); boolean ja = hoch == k.leitzins > alt && k.leitzins != alt;
        if (ja) f.kasse += e * 2.1; folge(w, f, ja ? "Zinswette gewonnen: + " + Firma.chf(e * 1.1) : "Zinswette verloren", ja);
    }
}
