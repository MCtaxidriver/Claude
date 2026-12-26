package ch.blockcity.audio;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectMap;

/** Verzeichnis aller Klänge mit Varianten, Rang, Reichweite und Pegel. Hier steht, was es gibt und wie es entsteht. */
final class Klaenge {
    private Klaenge() {}

    interface Bau { float[] an(Synth s, int variante); }

    static final class Klang {
        final String name; final int varianten; final boolean schleife; final int sr; final Bau bau;
        /** Rang 0 (verzichtbar) bis 3 (muss zu hören sein). */
        int rang = 1;
        /** So viele gleichzeitig, danach verstummt der älteste. */
        int gleich = 2;
        /** Mindestabstand in Millisekunden und Reichweite in Metern. */
        int abstand = 60; float weit = 60;
        /** Grundpegel im Spiel und zufällige Tonhöhe. */
        float laut = 1, streu = 0.04f;
        // Laufzeit, vom AudioSystem gefüllt
        com.badlogic.gdx.audio.Sound[] toene; float[] dauer; int letzte = -1, geladen; long zuletzt;
        Klang(String name, int varianten, boolean schleife, int sr, Bau bau) { this.name = name; this.varianten = varianten; this.schleife = schleife; this.sr = sr; this.bau = bau; toene = new com.badlogic.gdx.audio.Sound[varianten]; dauer = new float[varianten]; }
        Klang wie(int rang, int gleich, int abstand, float weit, float laut) { this.rang = rang; this.gleich = gleich; this.abstand = abstand; this.weit = weit; this.laut = laut; return this; }
        Klang fest() { streu = 0; return this; }
        float[] mach(int v) { return bau.an(new Synth(sr, name.hashCode() * 31 + v * 7919), v); }
        String datei(int v) { return name + v; }
    }

    /** Alte und kurze Namen aus dem Rest des Spiels. */
    private static final String[][] ALIAS = {{"shot", "pistole"}, {"shot_heavy", "schrot"}, {"shotgun", "schrot"}, {"punch", "faust"}, {"hit", "faust"}, {"step", "schritt_asphalt"}, {"footstep", "schritt_asphalt"},
            {"cash", "kasse"}, {"ding", "kasse"}, {"door", "tuer_auf"}, {"crash", "aufprall1"}, {"horn", "hupe_limo"}, {"reload", "laden_pistole"}, {"empty", "leer"}, {"fail", "gescheitert"}, {"wanted", "fahndung"},
            {"thunder", "donner"}, {"splash", "platsch"}, {"rocket", "rakete"}};

    static final String[] MOTOR = {"drei", "vier", "diesel", "sechs", "boxer", "v8", "renn", "v10", "zwoelf", "elektro", "laster", "zwei", "toeff", "roller", "boot", "jetski"};
    static final String[] ZUSTAND = {"leer", "last", "hoch", "schub"};
    static final String[] WAFFE = {null, null, "pistole", "mp", "schrot", "gewehr", "scharf", "panzerfaust", null, null, "minigun", "revolver"};
    static final String[] BODEN = {"asphalt", "gras", "sand", "kies", "holz", "teppich", "fliesen", "metall", "wasser"};

    private static final Array<Klang> liste = new Array<>();
    static synchronized Array<Klang> neu() {
        liste.clear();
        // Was ich sofort brauche, erzeuge ich zuerst
        for (String n : new String[]{"click", "back", "tippen", "handy_auf", "handy_zu", "app_auf", "app_zu", "verboten"}) eins(n, 1, s -> Welt.zeichen(s, n)).wie(2, 2, 40, 0, 0.8f).fest();
        for (String n : BODEN) mehr("schritt_" + n, 4, (s, v) -> Leute.schritt(s, n)).wie(1, 3, 60, 22, 0.5f).streu = 0.08f;
        for (String n : MOTOR) for (String z : ZUSTAND) kreis("motor_" + n + "_" + z, Synth.SR, s -> Motoren.motor(s, n, z));
        for (String n : new String[]{"asphalt", "kies", "gras", "sand", "nass", "wasser", "wind"}) kreis("rollen_" + n, Synth.SR, s -> Motoren.rollen(s, n));
        kreis("quietschen", Synth.SR, s -> Motoren.rutschen(s, false)); kreis("scharren", Synth.SR, s -> Motoren.rutschen(s, true));
        for (String n : new String[]{"pkw", "laster", "toeff"}) { eins("autotuer_" + n, 1, s -> Motoren.tuer(s, n)).wie(2, 2, 150, 45, 0.8f); eins("anlassen_" + n, 1, s -> Motoren.anlassen(s, n)).wie(2, 1, 400, 45, 0.7f); }
        for (int i = 0; i < 3; i++) { int st = i; mehr("aufprall" + i, i == 2 ? 2 : 3, (s, v) -> Motoren.aufprall(s, st)).wie(i == 0 ? 1 : 3, 2, 110, 60 + 35 * i, 1); }
        for (String n : new String[]{"klein", "limo", "sport", "laster", "toeff", "roller", "boot"}) eins("hupe_" + n, 1, s -> Motoren.hupe(s, n)).wie(2, 1, 250, 90, 0.75f).fest();
        mehr("holper", 3, Motoren::holper).wie(1, 2, 70, 40, 0.8f); mehr("stein", 4, (s, v) -> Motoren.stein(s)).wie(0, 2, 60, 25, 0.6f); eins("turbo", 1, Motoren::turbo).wie(0, 1, 300, 30, 0.5f);
        eins("schalten", 1, Motoren::schalten).wie(0, 1, 200, 20, 0.5f); eins("bremsen", 1, Motoren::bremsen).wie(0, 1, 900, 35, 0.6f); eins("druckluft", 1, Motoren::druckluft).wie(1, 1, 900, 45, 0.7f); eins("nitro", 1, Motoren::nitro).wie(3, 1, 900, 60, 0.9f);
        // Schiessen
        for (String n : new String[]{"pistole", "mp", "schrot", "gewehr", "scharf", "minigun", "revolver"}) mehr(n, n.equals("scharf") || n.equals("schrot") || n.equals("revolver") ? 2 : 4, (s, v) -> Waffen.schuss(s, n)).wie(3, n.equals("minigun") || n.equals("mp") ? 4 : 3, 35, 130, n.equals("minigun") ? 0.7f : n.equals("mp") ? 0.8f : 0.95f);
        mehr("fern_klein", 3, (s, v) -> Waffen.fern(s, false)).wie(1, 3, 70, 260, 0.8f); mehr("fern_gross", 2, (s, v) -> Waffen.fern(s, true)).wie(1, 2, 90, 320, 0.9f);
        mehr("raumhall", 2, (s, v) -> Waffen.raumhall(s)).wie(1, 2, 90, 40, 0.8f);
        eins("leer", 1, Waffen::leer).wie(2, 1, 100, 20, 0.8f);
        for (String n : WAFFE) if (n != null) eins("laden_" + n, 1, s -> Waffen.laden(s, n)).wie(2, 1, 300, 25, 0.8f).fest();
        eins("rakete", 1, Waffen::rakete).wie(3, 2, 200, 150, 1);
        mehr("schwung", 2, (s, v) -> Waffen.schwung(s, false)).wie(1, 2, 80, 20, 0.7f); eins("schwung_schwer", 1, s -> Waffen.schwung(s, true)).wie(1, 2, 80, 20, 0.8f); mehr("granate", 2, (s, v) -> Waffen.granate(s)).wie(1, 2, 60, 35, 0.8f);
        for (String n : new String[]{"faust", "knueppel", "klinge"}) mehr(n, n.equals("faust") ? 3 : 2, (s, v) -> Waffen.schlag(s, n)).wie(2, 2, 60, 30, 0.9f);
        for (String n : new String[]{"mensch", "blech", "glas", "beton", "holz", "erde", "wasser", "quer", "vorbei"}) mehr("treffer_" + n, n.equals("glas") || n.equals("holz") || n.equals("wasser") ? 2 : 3, (s, v) -> Waffen.einschlag(s, n)).wie(n.equals("vorbei") ? 2 : 1, 2, 55, n.equals("glas") ? 55 : 45, 0.8f);
        mehr("explosion", 2, (s, v) -> Waffen.explosion(s, false)).wie(3, 2, 120, 190, 1); mehr("explosion_fern", 2, (s, v) -> Waffen.explosion(s, true)).wie(2, 2, 250, 420, 1);
        // Leute und Tiere
        eins("springen", 1, Leute::springen).wie(1, 1, 150, 20, 0.6f); mehr("landen", 2, (s, v) -> Leute.landen(s)).wie(1, 1, 150, 25, 0.8f);
        for (String r : new String[]{"tief", "hoch"}) for (String a : new String[]{"schreck", "schmerz", "tod", "gruss", "ruf", "plaudern"}) mehr("stimme_" + r + "_" + a, a.equals("tod") || a.equals("ruf") ? 1 : 2, (s, v) -> Leute.stimme(s, r, a, v)).wie(a.equals("plaudern") ? 0 : a.equals("gruss") ? 1 : 2, a.equals("schreck") ? 3 : 2, 180, a.equals("plaudern") || a.equals("gruss") ? 14 : 45, 0.75f).streu = 0;
        mehr("hund", 3, Leute::hund).wie(1, 2, 200, 45, 0.7f); mehr("vogel", 5, (s, v) -> Leute.vogel(s, v % 4)).wie(0, 2, 300, 50, 0.45f); mehr("moewe", 2, (s, v) -> Leute.moewe(s)).wie(0, 1, 600, 60, 0.5f);
        eins("alphorn", 1, Leute::alphorn).wie(3, 1, 4000, 160, 1);
        eins("muh", 2, Leute::muh).wie(0, 1, 2000, 60, 0.6f); mehr("kuhglocke", 3, (s, v) -> Leute.kuhglocke(s)).wie(0, 2, 500, 60, 0.5f);
        // Umgebung
        for (String n : new String[]{"stadt", "meer", "wind", "regen_drin", "raum"}) kreis("gegend_" + n, Synth.HALB, s -> Welt.gegend(s, n));
        for (String n : new String[]{"wald", "feld", "grillen", "regen"}) kreis("gegend_" + n, Synth.SR, s -> Welt.gegend(s, n));
        kreis("gugge", Synth.HALB, s -> Welt.gegend(s, "gugge")); kreis("alarm", Synth.SR, s -> Welt.gegend(s, "alarm")); kreis("sirene", Synth.SR, Motoren::sirene);
        mehr("donner", 2, Welt::donner).wie(2, 1, 800, 0, 0.9f); eins("kirche", 1, Welt::kirche).wie(0, 3, 500, 0, 0.35f).fest(); mehr("platsch", 2, (s, v) -> Welt.platsch(s)).wie(2, 1, 400, 50, 0.9f);
        kreis("rotor", Synth.SR, Motoren::rotor); kreis("propeller", Synth.SR, Motoren::propeller); kreis("duese", Synth.SR, Motoren::duese);
        kreis("ufo", Synth.SR, Motoren::ufo); eins("laser", 1, Waffen::laser).wie(2, 3, 70, 60, 0.7f);
        mehr("klack", 3, (s, v) -> Welt.spiel(s, "klack")).wie(1, 4, 25, 25, 0.8f); for (String n : new String[]{"versenkt", "dart", "gong", "peitsche"}) eins(n, 1, s -> Welt.spiel(s, n)).wie(2, 2, 60, 30, 0.9f);
        // Innenräume und Meldungen
        for (String n : new String[]{"tuer_auf", "tuer_zu", "treppe", "zug_vorbei", "schiffshorn", "pfeife", "sonar", "miau", "gack", "maeh", "jodeln", "lift_tuer", "lift_fahrt", "lift_gong", "kasse", "geld", "tresor", "gitter", "schloss_ok", "schloss_falsch", "schloss_auf", "bohren", "schere", "rascheln", "essen", "heilen"})
            eins(n, 1, s -> Welt.ding(s, n)).wie(n.startsWith("ra") || n.equals("bohren") ? 1 : 2, 1, n.equals("kasse") || n.equals("geld") ? 350 : 140, 35, 0.8f);
        for (String n : new String[]{"nachricht", "foto", "pickup", "auftrag", "mission", "gescheitert", "erfolg", "fahndung"}) eins(n, 1, s -> Welt.zeichen(s, n)).wie(n.equals("pickup") ? 2 : 3, 1, n.equals("pickup") ? 90 : 600, 0, 0.85f).fest();
        return new Array<>(liste);
    }
    private interface Eins { float[] an(Synth s); }
    private static Klang eins(String n, int v, Eins b) { return mehr(n, v, (s, i) -> b.an(s)); }
    private static Klang mehr(String n, int v, Bau b) { Klang k = new Klang(n, v, false, Synth.SR, b); liste.add(k); return k; }
    private static void kreis(String n, int sr, Eins b) { Klang k = new Klang(n, 1, true, sr, (s, i) -> b.an(s)); k.wie(3, 1, 0, 80, 1).fest(); liste.add(k); }

    static ObjectMap<String, Klang> verzeichnis(Array<Klang> alle) {
        ObjectMap<String, Klang> m = new ObjectMap<>();
        for (Klang k : alle) m.put(k.name, k);
        for (String[] a : ALIAS) m.put(a[0], m.get(a[1]));
        return m;
    }
}
