package ch.blockcity.firma;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.economy.Boerse;
import ch.blockcity.economy.EconomySystem;
import ch.blockcity.economy.Grundbuch;
import ch.blockcity.economy.Markt;
import ch.blockcity.economy.MenuPanel;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.home.HomeSystem;
import ch.blockcity.netz.Mitspieler;
import ch.blockcity.netz.Netz;
import ch.blockcity.systems.GameSystem;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;

/**
 * Die eigene Firma. Eine Minute ist ein Monat. Gerechnet wird in kleinen Schritten: Leute produzieren an Linien, der Verkauf
 * bringt Ware auf den Markt, die Forschung hebt das Produkt auf die nächste Stufe, und am Monatsende stehen Löhne, Miete, Strom, Zins und Steuern an.
 * Zu mehreren gehört die Firma allen Teilhabern. Gerechnet wird auf dem Gerät des Gründers, die anderen schicken Aufträge und bekommen den Stand.
 */
public final class Firma implements GameSystem {
    public static final String PREFS = "blockcity-firma";
    private static final Color GOLD = new Color(1f, .85f, .25f, 1), GRUEN = new Color(.5f, 1f, .6f, 1), ROT = new Color(1f, .5f, .4f, 1), BLAU = new Color(.6f, .85f, 1f, 1);

    // ---------------------------------------------------------------- Tabellen
    /** Sechs Stufen pro Branche, vom ersten Versuch bis zum Traum. Reihenfolge wie {@link Markt#BRANCHE}. */
    public static final String[][] PRODUKT = {
            {"SENSORCHIP", "SPEICHERCHIP", "PROZESSOR 7 NM", "KI CHIP 3 NM", "LICHTCHIP", "QUANTENCHIP"},
            {"FELDFLASCHE", "FUNKGERÄT", "DROHNE", "PANZER GOTTHARD", "ABWEHRSYSTEM IGEL", "TARNJET"},
            {"TRETAUTO", "KLEINWAGEN", "ELEKTRO KOMBI", "SPORTWAGEN", "ROBOTAXI", "FLUGAUTO"},
            {"PLASTIKUHR", "QUARZUHR", "AUTOMATIK", "CHRONOGRAPH", "TOURBILLON", "EWIGER KALENDER"},
            {"HUSTENSIRUP", "KOPFWEHTABLETTE", "GRIPPEIMPFUNG", "GELENKSALBE", "GENTHERAPIE", "JUNGBRUNNEN"},
            {"MILCHSCHOGGI", "FONDUE IM GLAS", "PROTEINRIEGEL", "ALPENKÄSE", "LABORFONDUE", "SCHOGGI OHNE KALORIEN"},
            {"TASCHENRECHNER", "WETTER APP", "HANDYSPIEL", "BÜROSOFTWARE", "KI ASSISTENT", "DENKENDE STADT"},
            {"BRENNHOLZ", "SOLARPANEL", "WASSERKRAFT", "WINDPARK", "GROSSBATTERIE", "FUSIONSREAKTOR"},
            {"WETTERBALLON", "KLEINSATELLIT", "RAKETE EDELWEISS", "RAUMKAPSEL", "MONDBASIS", "MARSFLUG"},
            {"GARTENHAUS", "EINFAMILIENHAUS", "WOHNBLOCK", "BRÜCKE", "HOCHHAUS", "GOTTHARD DREI"}};
    /** Stückpreis der ersten Stufe, Materialanteil, Markt in Millionen pro Monat, Preis einer Linie in Tausend, Stromhunger, Forschungsaufwand. */
    public static final float[][] WERTE = {{42, .3f, 26, 260, 1.6f, 1.35f}, {30, .38f, 18, 210, 1, 1.25f}, {160, .46f, 30, 190, 1.2f, 1.1f}, {25, .24f, 12, 120, .5f, .9f}, {14, .2f, 22, 230, .8f, 1.5f},
            {6, .42f, 14, 80, .7f, .7f}, {4, .06f, 24, 60, .6f, 1}, {90, .34f, 28, 280, .2f, 1.2f}, {900, .4f, 10, 420, 1.3f, 1.6f}, {4200, .48f, 26, 110, .6f, .75f}};
    public static final int BUERO = 0, WERK = 1, LABOR = 2, LAGER = 3, KANTINE = 4, KRAFTWERK = 5, HAUPTSITZ = 6, BAUTEN = 7, HOCH = 6;
    public static final String[] BAU = {"BÜRO", "WERKHALLE", "LABOR", "LAGERHAUS", "KANTINE", "KRAFTWERK", "HAUPTSITZ"};
    public static final String[] BAU_TEXT = {"PLATZ FÜR VERKAUF UND VERWALTUNG", "PLATZ FÜR PRODUKTIONSLINIEN", "PLATZ FÜR FORSCHUNG, JEDE STUFE +15 % TEMPO", "MEHR WARE AN LAGER", "BESSERE STIMMUNG", "EIGENER STROM, BIS ZU 90 %", "RUF, HÖHERER FIRMENWERT, EIGENER TURM"};
    private static final int[] BAU_PREIS = {60000, 90000, 110000, 45000, 50000, 140000, 900000}, MIETE = {900, 1500, 1700, 600, 800, 700, 6000};
    private static final int[] PLATZ_BUERO = {0, 10, 24, 50, 90, 150, 240}, PLATZ_WERK = {0, 2, 4, 8, 14, 22, 34}, PLATZ_LABOR = {0, 6, 14, 28, 50, 80, 130};
    public static final String[] TECHNIK = {"QUALITÄT", "ROBOTER", "WENIGER ABFALL", "STROM SPAREN", "SICHERHEIT", "EXPORT", "PATENTE", "MARKE", "BETRIEBSARZT", "RECHT"};
    public static final String[] TECHNIK_TEXT = {"BESSERE WARE, HÖHERER PREIS", "JE STUFE 22 % MEHR PRO KOPF", "MATERIAL 8 % BILLIGER", "STROM 15 % WENIGER", "SCHUTZ VOR HACKERN UND DIEBEN", "GRÖSSERER MARKT", "KONKURRENZ WIRD SCHWÄCHER", "WERBUNG WIRKT BESSER", "STIMMUNG STEIGT", "BUSSEN UND VERDACHT SINKEN"};
    public static final String[] CHEF = {"BETRIEBSLEITER", "FINANZCHEFIN", "FORSCHUNGSCHEF", "WERBEGENIE", "ANWALT", "SICHERHEITSCHEF"};
    public static final String[] CHEF_TEXT = {"STELLT SELBER LEUTE EIN UND BAUT LINIEN AUS", "STEUERN -4 PUNKTE, ZINS -1 PUNKT", "FORSCHUNG +25 %", "NACHFRAGE +20 %", "VERDACHT WÄCHST 40 % LANGSAMER", "KEINE DIEBE, KAUM HACKER"};
    private static final int[] CHEF_LOHN = {4500, 7500, 6500, 6000, 8000, 4000};
    public static final String[] BERUF = {"PRODUKTION", "FORSCHUNG", "VERKAUF", "VERWALTUNG"};
    private static final int[] LOHN = {520, 780, 650, 560};
    private static final String[] VORNE = {"ALPEN", "HELVETIA", "EDEL", "BERN", "GOTTHARD", "MATTER", "NORD", "EIDGE", "SILBER", "ROTE", "GIPFEL", "LIMMAT", "BLOCK", "QUANTEN", "MUTZ", "TELL"}, HINTEN = {" AG", "WERK AG", " GMBH", " HOLDING", " DYNAMICS", " INDUSTRIES", " UND SÖHNE", " LABS", " TECHNIK", " GRUPPE"};
    public static final int[] FARBEN = {0xd83030, 0x3080e0, 0x30b070, 0xe8a020, 0x9050d0, 0x20b8c0, 0xe85890, 0xe8e8e8};

    /** Ein Geschäftsbereich: Branche, Stufe des Produkts, Linien, Lager und Preis. */
    public static final class Sparte { public int sektor, stufe = 1, linien = 1; public float lager, preis = 1, forschung, qualitaet = 40, anteil; public double umsatz, umsatzAlt; }
    public static final class Teilhaber { public String name; public float anteil; public double guthaben; }
    public static final class Auftrag { public String kunde; public int sparte, monate; public float menge, geliefert, mal; }

    // ---------------------------------------------------------------- Stand
    public boolean da;
    public String name = ""; public int farbe, platz = -1, monat, vorne, hinten;
    public double kasse, schuld;
    public final int[] leute = new int[4], bau = new int[BAUTEN]; public final float[] baut = new float[BAUTEN];
    public final int[] technik = new int[TECHNIK.length]; public final boolean[] chef = new boolean[CHEF.length];
    public final Array<Sparte> sparten = new Array<>();
    public final Array<Teilhaber> teilhaber = new Array<>();
    public final Array<Auftrag> auftraege = new Array<>(); public Auftrag angebot;
    public float moral = 70, ruf = 20, lohn = 1, ausschuettung = .2f; public int werbung = 1000;
    /** Wohin die Forschung geht: 0 bis 9 Technik, ab 100 das nächste Produkt der Sparte. */
    public int ziel = 100; public float punkte;
    public final double[] gewinn = new double[24], umsatz = new double[24]; public final double[] posten = new double[10];
    public static final String[] POSTEN = {"UMSATZ", "FÖRDERUNG", "MATERIAL", "LÖHNE", "MIETE UND UNTERHALT", "STROM", "WERBUNG", "ZINS", "ANDERES", "STEUERN"};
    public boolean boerse; public float frei; public double kurs;
    /** Anteil an fremden Firmen der Börse, 0 bis 1. Ab der Hälfte gehört sie zum Konzern. */
    public final float[] beteiligung = new float[Boerse.N];
    /** Häuser und Läden der Firma: h: für Häuser, g: für Einträge im Grundbuch. */
    public final Array<String> besitz = new Array<>();
    public int schwarzgeld;
    /** Wer führt: 0 von selbst und wachsen, 1 von selbst und Gewinn auszahlen, 2 ich selber (Profi). */
    public int modus; public static final int WACHSEN = 0, KASSIEREN = 1, SELBER = 2;
    // Laufendes, nicht gespeichert
    private final double[] jetzt = new double[10];
    /** Gründer auf einem anderen Gerät, 0 = ich rechne selber. */
    public int gastgeber; private float gastT;
    private float tag, minute = 60, sendeT, ereignisT = 150, auftragT = 90; private final Array<MenuPanel> fragen = new Array<>();
    private final GameWorld w; private final Preferences p;
    /** Firmen der anderen für ihre Bauten: Platz, Name, Farbe, Branche, Stufen. */
    public static final class Fremd { public int nr, slot, platz, farbe, sektor; public String name; public int[] bau = new int[BAUTEN]; public float alter; }
    public final Array<Fremd> fremde = new Array<>();

    /** Der Konzern: bis zu vier Firmen. Die erste steht im Spiel als System und rechnet die anderen mit. Apps und Gäste sehen die gewählte. */
    public static final int PLAETZE = 4; public Firma[] konzern; public int gewaehlt; public final int nummer;
    public static Firma erste(GameWorld w) { return w.system(Firma.class); }
    public static Firma get(GameWorld w) { Firma e = erste(w); return e == null ? null : e.konzern[e.gewaehlt]; }
    public void waehle(int i) { Firma e = erste(w); e.gewaehlt = MathUtils.clamp(i, 0, PLAETZE - 1); if (p != null) { p.putInteger("gewaehlt", e.gewaehlt); p.flush(); } }
    /** Wie viele meiner Firmen laufen und was sie zusammen wert sind. */
    public int meineFirmen() { int n = 0; for (Firma f : konzern) if (f.da) n++; return n; }
    public double konzernWert() { double x = 0; for (Firma f : konzern) if (f.da) x += f.wert() * f.meinAnteil(); return x; }
    public boolean platzFrei(int i, int anzahl) { for (Firma f : konzern) if (f.da && Math.floorMod(f.platz, anzahl) == Math.floorMod(i, anzahl)) return false; return true; }
    private String fach() { return nummer == 0 ? "stand" : "stand" + nummer; }
    public Firma(GameWorld w) { this(w, 0, null); konzern[0] = this; for (int i = 1; i < PLAETZE; i++) konzern[i] = new Firma(w, i, konzern); if (p != null) gewaehlt = MathUtils.clamp(p.getInteger("gewaehlt", 0), 0, PLAETZE - 1); }
    private Firma(GameWorld w, int nummer, Firma[] alle) {
        this.nummer = nummer; konzern = alle == null ? new Firma[PLAETZE] : alle;
        this.w = w; p = Gdx.app == null ? null : Gdx.app.getPreferences(ch.blockcity.Worlds.prefs(PREFS));
        if (p != null) try { lesen(p.getString(fach(), "")); } catch (RuntimeException e) { System.out.println("[FIRMA] Stand unlesbar: " + e); da = false; }
        if (nummer == 0 && teilhaber.size > 1 && p != null && p.getInteger("gast", 0) != 0) da = false;
    }
    public void sichern() { if (p == null || gastgeber != 0 || ch.blockcity.debug.TestScenario.env() != null) return; p.putString(fach(), da ? schreiben() : ""); p.flush(); }

    /** Schutz vor der Börsenaufsicht durch Anwalt und Rechtsabteilung. */
    public static float schutz(GameWorld w) { Firma e = erste(w); float s = 0; if (e != null) for (Firma f : e.konzern) if (f.da) s = Math.max(s, Math.min(.75f, (f.chef[4] ? .4f : 0) + .12f * f.technik[9])); return s; }

    // ---------------------------------------------------------------- Fragen
    public static String chf(double d) {
        double a = Math.abs(d); String v = d < 0 ? "-" : "";
        if (a >= 1e9) return v + komma(a / 1e9) + " MRD"; if (a >= 1e6) return v + komma(a / 1e6) + " MIO"; if (a >= 1e5) return v + Math.round(a / 1e3) + "'000"; return MenuUi.chf((int) Math.round(d)).replace(" CHF", "");
    }
    private static String komma(double x) { int z = (int) Math.round(x * (x < 10 ? 100 : 10)); int t = x < 10 ? 100 : 10; String r = String.valueOf(z % t); while (r.length() < (t == 100 ? 2 : 1)) r = "0" + r; return z / t + "." + r; }
    public static String stil(int v, int h) { return VORNE[Math.floorMod(v, VORNE.length)] + HINTEN[Math.floorMod(h, HINTEN.length)]; }
    public int alle() { return leute[0] + leute[1] + leute[2] + leute[3]; }
    public int platzBuero() { return PLATZ_BUERO[bau[BUERO]]; } public int platzWerk() { return PLATZ_WERK[bau[WERK]]; } public int platzLabor() { return PLATZ_LABOR[bau[LABOR]]; }
    public int linien() { int n = 0; for (Sparte s : sparten) n += s.linien; return n; }
    public int maxLeute(int b) { return b == 0 ? linien() * 10 : b == 1 ? platzLabor() : Math.max(0, platzBuero() - leute[5 - b]); }
    public static double stueckpreis(Sparte s) { return WERTE[s.sektor][0] * Math.pow(2.2, s.stufe - 1); }
    /** Was eine Person im Monat an Ware herstellt, in Franken. */
    private static final float[] KOPF = {1.55f, 1.4f, 1.5f, 1.1f, 1.35f, 1.05f, .95f, 1.55f, 2, 1.3f}; // teure Linien bringen auch mehr
    private double proKopf(Sparte s) { return 2600 * KOPF[s.sektor] * Math.pow(1.35, s.stufe - 1) * (1 + .22 * technik[1]) * eifer(); }
    /** Arbeitslust und Ordnung zusammen. */
    public float eifer() { float v = Math.min(1, leute[3] * 14f / Math.max(1, alle())); return (.55f + .65f * moral / 100) * (.6f + .4f * v); }
    public double lagerPlatz() { return 60000 * Math.pow(2.1, bau[LAGER]); }
    public int linienPreis(int sektor) { return Math.round(WERTE[sektor][3] * 1000 * (1 + .04f * linien())); }
    public int bauPreis(int b) { double x = BAU_PREIS[b] * Math.pow(1.95, bau[b]) * (sparteVon(Markt.BAU) != null && sparteVon(Markt.BAU).stufe >= 3 ? .8 : 1); return (int) Math.round(x / 1000) * 1000; }
    public float bauzeit(int b) { return 35 + 22 * bau[b]; }
    public Sparte sparteVon(int sektor) { for (Sparte s : sparten) if (s.sektor == sektor) return s; return null; }
    public static float marktstufe(int monat) { return Math.min(5.4f, 1.2f + monat / 22f); }
    public float forschungProMonat() { return leute[1] * (1 + .15f * bau[LABOR]) * (.5f + moral / 120) * (chef[2] ? 1.25f : 1); }
    public float zielKosten() { return ziel >= 100 ? ziel - 100 < sparten.size ? produktKosten(sparten.get(ziel - 100)) : 1e9f : technikKosten(ziel); }
    public static float produktKosten(Sparte s) { return s.stufe >= 6 ? 1e9f : (float) (30 * Math.pow(2.5, s.stufe - 1)) * WERTE[s.sektor][5]; }
    public float technikKosten(int t) { return technik[t] >= 3 ? 1e9f : new float[]{25, 80, 220}[technik[t]]; }
    public String zielName() { return ziel >= 100 ? ziel - 100 < sparten.size && sparten.get(ziel - 100).stufe < 6 ? PRODUKT[sparten.get(ziel - 100).sektor][sparten.get(ziel - 100).stufe] : "-" : TECHNIK[ziel] + " " + (technik[ziel] + 1); }
    public int neueSparte() { return (int) (200000 * Math.pow(2.6, sparten.size - 1)); }
    public double anlagen() { double x = 0; for (int i = 0; i < BAUTEN; i++) for (int k = 0; k < bau[i]; k++) x += BAU_PREIS[i] * Math.pow(1.95, k) * (k == 0 && (i == BUERO || i == WERK || i == LAGER) ? .07 : .7); // die ersten drei gab es bei der Gründung fast geschenkt
        for (Sparte s : sparten) x += (s == sparten.first() ? Math.max(0, s.linien - 1) : s.linien) * WERTE[s.sektor][3] * 600 + s.lager * stueckpreis(s) * .5; return x; }
    public double schnitt() { double s = 0; int n = Math.min(6, Math.max(1, monat)); for (int i = 0; i < n; i++) s += gewinn[23 - i]; return s / n; }
    /** Firmenwert: Anlagen, Kasse, Immobilien und das, was sie in den nächsten Monaten verdient. */
    public double wert() {
        double x = kasse - schuld + anlagen() + 14 * Math.max(0, schnitt()) * (1 + .06 * bau[HAUPTSITZ]) * (.8 + ruf / 250);
        for (String b : besitz) x += preisVon(b) * .8; for (int i = 0; i < Boerse.N; i++) if (beteiligung[i] > 0) x += beteiligung[i] * Boerse.get(w).wert(i);
        return Math.max(0, x);
    }
    public double kreditLimite() { return Math.max(50000, (anlagen() + 6 * Math.max(0, schnitt())) * .6); }
    public float kreditzins() { return Math.max(1, Markt.get(w).leitzins + 4 - ruf / 50 - (chef[1] ? 1 : 0)); }
    public float meinAnteil() { Teilhaber t = ich(); return t == null ? 0 : t.anteil; }
    public Teilhaber ich() { if (teilhaber.size == 0) return null; if (gastgeber == 0) return teilhaber.first(); for (Teilhaber t : teilhaber) if (t.name.equals(meinName())) return t; return null; }
    private static String meinName() { return Netz.inst == null ? "SPIELER 1" : Netz.inst.meinName(); }
    public int verpflichtet() { int n = 0; for (int i = 0; i < CHEF.length; i++) if (chef[i]) n++; return n; }

    // ---------------------------------------------------------------- Aufträge an die Firma: lokal oder über das Netz
    /** Führt etwas aus. Bin ich nur Teilhaber, macht es das Gerät des Gründers. */
    public void tu(String was, int a, double b) { if (gastgeber != 0) Netz.inst.sende("$C|" + gastgeber + "|K|" + was + "|" + a + "|" + b); else { String t = befehl(was, a, b, null); if (t != null) meldung = t; meldungT = 3; } }
    public String meldung = ""; public float meldungT;

    /** Büro, Werk, Lager, sechs Leute und ein kleines Polster in der Kasse. */
    public static final int GRUENDUNG = 50000; private static final int POLSTER = 38000;
    public boolean gruenden(int v, int h, int farbe, int sektor, int platz) {
        if (da || !w.spendMoney(GRUENDUNG, "Firma gegründet")) return false;
        leer(); da = true; vorne = v; hinten = h; name = stil(v, h); this.farbe = farbe; this.platz = platz; kasse = POLSTER;
        bau[BUERO] = bau[WERK] = bau[LAGER] = 1; leute[0] = 4; leute[2] = 1; leute[3] = 1; Sparte s = new Sparte(); s.sektor = sektor; sparten.add(s);
        Teilhaber t = new Teilhaber(); t.name = meinName(); t.anteil = 1; teilhaber.add(t);
        w.toast(name + " ist gegründet. Eine Minute ist ein Monat.", 6, GOLD); AudioSystem.play(w, "erfolg", 1);
        Markt.get(w).melden("NEU AM MARKT: " + name); ch.blockcity.missions.Achievements.gib(w, "Gründer"); if (meineFirmen() >= 3) ch.blockcity.missions.Achievements.gib(w, "Konzernchef"); sichern(); sendeT = 0;
        return true;
    }
    private void leer() {
        da = false; sparten.clear(); teilhaber.clear(); auftraege.clear(); angebot = null; besitz.clear(); java.util.Arrays.fill(leute, 0); java.util.Arrays.fill(bau, 0); java.util.Arrays.fill(baut, 0); java.util.Arrays.fill(technik, 0); java.util.Arrays.fill(chef, false);
        java.util.Arrays.fill(gewinn, 0); java.util.Arrays.fill(umsatz, 0); java.util.Arrays.fill(posten, 0); java.util.Arrays.fill(jetzt, 0); java.util.Arrays.fill(beteiligung, 0);
        moral = 70; ruf = 20; lohn = 1; ausschuettung = .2f; werbung = 1000; ziel = 100; punkte = 0; boerse = false; frei = 0; monat = 0; schuld = 0; schwarzgeld = 0; modus = 0; ereignisT = 150; auftragT = 90;
    }
    private boolean zahlen(double x) { if (kasse < x) return false; kasse -= x; jetzt[8] -= x; return true; }

    /** Alle Knöpfe der App laufen hier durch. Gibt eine kurze Antwort zurück. */
    private String befehl(String was, int a, double b, Mitspieler von) {
        if (!da) return null;
        switch (was) {
            case "LEUTE" -> { // a: Beruf, b: wie viele mehr oder weniger
                int n = (int) b, neu = MathUtils.clamp(leute[a] + n, 0, Math.max(leute[a], maxLeute(a)));
                if (neu == leute[a]) return a == 0 ? "Zuerst eine neue Linie bauen" : a == 1 ? "Kein Platz im Labor" : "Kein Platz im Büro";
                if (neu > leute[a]) { double k = (neu - leute[a]) * 400; if (!zahlen(k)) return "Zu wenig in der Kasse"; } else { moral = Math.max(5, moral - 30f * (leute[a] - neu) / Math.max(4, alle())); ruf = Math.max(0, ruf - .5f); zahlen(Math.min(kasse, (leute[a] - neu) * 500)); }
                leute[a] = neu; return null;
            }
            case "FUELLEN" -> { int n = Math.max(0, maxLeute(0) - leute[0]); if (n == 0) return "Alle Linien sind besetzt"; int k = (int) Math.min(n, kasse / 400); if (k <= 0 || !zahlen(k * 400)) return "Zu wenig in der Kasse"; leute[0] += k; return k + " Leute eingestellt"; }
            case "LINIE" -> { if (a >= sparten.size) return null; if (linien() >= platzWerk()) return "Kein Platz, bau die Werkhalle aus"; if (!zahlen(linienPreis(sparten.get(a).sektor))) return "Zu wenig in der Kasse"; sparten.get(a).linien++; return "Neue Linie läuft an"; }
            case "LINIEWEG" -> { if (a >= sparten.size || linien() <= 1 || sparten.get(a).linien < 1) return "Eine Linie muss bleiben"; Sparte s = sparten.get(a); s.linien--; kasse += WERTE[s.sektor][3] * 400; leute[0] = Math.min(leute[0], linien() * 10); return "Linie verkauft"; }
            case "PREIS" -> { if (a < sparten.size) sparten.get(a).preis = MathUtils.clamp(Math.round((sparten.get(a).preis + (float) b) * 20) / 20f, .5f, 2); return null; }
            case "SPARTE" -> { if (a < 0 || a >= Markt.N || sparteVon(a) != null) return "Diese Branche hast du schon"; if (sparten.size >= 4) return "Vier Branchen sind genug"; if (linien() >= platzWerk()) return "Kein Platz, bau die Werkhalle aus"; if (!zahlen(neueSparte())) return "Zu wenig in der Kasse"; Sparte s = new Sparte(); s.sektor = a; sparten.add(s); return "Neue Branche: " + Markt.BRANCHE[a]; }
            case "BAU" -> { if (bau[a] >= HOCH) return "Höher geht es nicht"; if (baut[a] > 0) return "Da wird schon gebaut"; if (a == HAUPTSITZ && bau[BUERO] < 3) return "Zuerst Büro Stufe 3"; if (!zahlen(bauPreis(a))) return "Zu wenig in der Kasse"; baut[a] = bauzeit(a); return "Baubeginn: " + BAU[a]; }
            case "ZIEL" -> { ziel = a; return null; }
            case "LOHN" -> { float alt = lohn; lohn = MathUtils.clamp(Math.round((lohn + (float) b) * 20) / 20f, .6f, 1.8f); if (lohn < alt) moral = Math.max(5, moral - 6); else if (lohn > alt) moral = Math.min(100, moral + 3); return null; }
            case "WERBUNG" -> { werbung = (int) MathUtils.clamp((float) b, 0, 5000000); return null; }
            case "DIVIDENDE" -> { ausschuettung = MathUtils.clamp(Math.round((ausschuettung + (float) b) * 20) / 20f, 0, 1); return null; }
            case "CHEF" -> { chef[a] = !chef[a]; if (chef[a] && !zahlen(CHEF_LOHN[a] * 3)) { chef[a] = false; return "Die Antrittsprämie von " + chf(CHEF_LOHN[a] * 3) + " fehlt"; } return chef[a] ? CHEF[a] + " verpflichtet" : CHEF[a] + " entlassen"; }
            case "KREDIT" -> { if (b > 0) { if (schuld + b > kreditLimite()) return "Die Bank gibt höchstens " + chf(kreditLimite()); schuld += b; kasse += b; return "Kredit erhalten"; } double z = Math.min(-b, Math.min(schuld, kasse)); if (z <= 0) return "Nichts zu tilgen"; schuld -= z; kasse -= z; return chf(z) + " getilgt"; }
            case "EINLAGE" -> { kasse += b; if (teilhaber.size > 1) { Teilhaber t = von == null ? teilhaber.first() : finde(von.name); if (t != null) { double v = Math.max(100000, wert() - b); float neu = (float) (b / (v + b)); for (Teilhaber q : teilhaber) q.anteil *= 1 - neu; t.anteil += neu; } } return chf(b) + " einbezahlt"; }
            case "ENTNAHME" -> {
                Teilhaber t = von == null ? teilhaber.first() : finde(von.name); if (t == null) return null;
                double max = Math.max(0, kasse - schuld) * t.anteil; if (b > max) return schuld > 0 ? "Zuerst den Kredit tilgen. Frei sind " + chf(max) : "Dir stehen höchstens " + chf(max) + " zu"; // jeder nur seinen Teil
                kasse -= b; auszahlen(t, b, "Entnahme aus " + name); return chf(b) + " ausbezahlt";
            }
            case "ANNEHMEN" -> { if (angebot == null) return null; auftraege.add(angebot); angebot = null; return "Auftrag angenommen"; }
            case "ABLEHNEN" -> { angebot = null; return null; }
            case "BOERSE" -> {
                if (!boerse) { if (monat < 12 || wert() < 3e6) return "Erst nach 12 Monaten und ab 3 MIO Firmenwert"; boerse = true; kurs = wert() / 1e6; Markt.get(w).ereignis("BÖRSENGANG: " + name, sparten.first().sektor, .3f); ruf = Math.min(100, ruf + 10); ch.blockcity.missions.Achievements.gib(w, "Börsengang"); return "Willkommen an der Börse"; }
                if (b > 0) { if (frei + b > .491f) return "Du behältst mindestens 51 %"; double g = wert() * b * .96; frei += (float) b; kasse += g; return chf(g) + " für neue Aktien"; }
                if (frei + b < -.001f) return "Es sind keine Aktien mehr draussen"; double g = wert() * -b * 1.05; if (!zahlen(g)) return "Zu wenig in der Kasse"; frei = Math.max(0, frei + (float) b); return "Aktien zurückgekauft";
            }
            case "ANTEIL" -> {
                if (b < 0) { if (beteiligung[a] <= 0) return null; double g = beteiligung[a] * Boerse.get(w).wert(a) * .97; beteiligung[a] = 0; kasse += g; return Boerse.FIRMA[a] + " verkauft"; }
                if (beteiligung[a] > .99f) return "Gehört schon ganz dir"; double g = b * Boerse.get(w).wert(a) * (beteiligung[a] < .5f && beteiligung[a] + b >= .5f ? 1.25 : 1.05); if (!zahlen(g)) return "Das kostet " + chf(g);
                boolean vorher = beteiligung[a] >= .5f; beteiligung[a] = Math.min(1, beteiligung[a] + (float) b); Boerse.get(w).stoss(a, .06f);
                if (!vorher && beteiligung[a] >= .5f) { Markt.get(w).melden("ÜBERNAHME: " + name + " KAUFT " + Boerse.FIRMA[a]); ruf = Math.min(100, ruf + 6); return Boerse.FIRMA[a] + " gehört jetzt zum Konzern!"; } return "Anteil erhöht";
            }
            case "SCHWARZ" -> { if (b > 0) { double g = Math.min(kasse, b); kasse -= g; schwarzgeld += (int) g; return chf(g) + " liegen jetzt auf den Bananeninseln"; } kasse += schwarzgeld; schwarzgeld = 0; return "Das Geld ist zurück"; }
            case "MODUS" -> { modus = MathUtils.clamp(a, 0, 2); if (modus != SELBER) { angebot = null; ausschuettung = modus == KASSIEREN ? .9f : .2f; } sichern(); return modus == WACHSEN ? "Die Firma wächst. 20 % vom Gewinn gehen an dich" : modus == KASSIEREN ? "Kein Ausbau. 90 % vom Gewinn gehen an dich" : "Jetzt führst du selber"; }
            case "FEST" -> { double k = 60.0 * alle() + 1000; if (!zahlen(k)) return "Zu wenig in der Kasse"; moral = Math.min(100, moral + 14); return "Firmenfest! Der Chef hat getanzt."; }
            case "NAME" -> { vorne = a; hinten = (int) b; name = stil(vorne, hinten); return null; }
            case "FARBE" -> { farbe = a; return null; }
            case "VERKAUFEN" -> { return besitzWeg(a); }
            case "RAUS" -> { Teilhaber t = a >= 0 && a < teilhaber.size && a > 0 ? teilhaber.get(a) : von == null ? null : finde(von.name); if (t == null || t == teilhaber.first()) return null; double g = Math.min(kasse, wert() * t.anteil * .6); kasse -= g; auszahlen(t, g + t.guthaben, "Abfindung von " + name); teilhaber.removeValue(t, true); float s = 0; for (Teilhaber q : teilhaber) s += q.anteil; for (Teilhaber q : teilhaber) q.anteil /= s; return t.name + " ist ausgestiegen"; }
            default -> { return null; }
        }
    }
    private Teilhaber finde(String n) { for (Teilhaber t : teilhaber) if (t.name.equals(n)) return t; return null; }
    /** Zahlt jemandem Geld aus. Wer nicht da ist, bekommt es beim nächsten Besuch. */
    private void auszahlen(Teilhaber t, double g, String grund) {
        g += t.guthaben; t.guthaben = 0; if (g < 1) { t.guthaben = g; return; }
        if (t == teilhaber.first()) { w.addMoney((int) Math.min(GameWorld.MAX_GELD, g), grund); return; }
        Mitspieler m = da(t); if (m == null) t.guthaben = g; else Netz.inst.sende("$C|" + m.nr + "|G|" + (long) g + "|" + grund);
    }
    private Mitspieler da(Teilhaber t) { if (Netz.zusammen()) for (Mitspieler m : Netz.inst.leute) if (m.name.equals(t.name)) return m; return null; }
    public boolean anwesend(Teilhaber t) { return t == ich() || da(t) != null || gastgeber != 0 && t == teilhaber.first(); }

    /** Firma auflösen und alles verkaufen. Nur der Gründer kann das. */
    public void aufloesen() {
        if (!da || gastgeber != 0) return;
        double g = Math.max(0, kasse + schwarzgeld - schuld + anlagen() * .55); for (String b : besitz) g += preisVon(b) * .7; for (int i = 0; i < Boerse.N; i++) g += beteiligung[i] * Boerse.get(w).wert(i) * .95;
        g *= 1 - frei; for (Teilhaber t : teilhaber) auszahlen(t, g * t.anteil, name + " aufgelöst");
        Markt.get(w).melden(name + " SCHLIESST DIE TORE"); hausRechte(false); leer(); sichern(); sendeT = 0; if (nummer == 0 && Netz.zusammen()) Netz.inst.sende("$C|0|W");
    }

    // ---------------------------------------------------------------- Häuser und Läden der Firma
    public double preisVon(String id) {
        if (id.startsWith("h:")) { for (HomeSystem.Home h : HomeSystem.get(w).homes) if (h.id.equals(id.substring(2))) return h.price; return 0; }
        Grundbuch.Objekt o = Grundbuch.get(w).finde(id.substring(2)); return o == null ? 0 : o.preis;
    }
    public String nameVon(String id) {
        if (id.startsWith("h:")) { for (HomeSystem.Home h : HomeSystem.get(w).homes) if (h.id.equals(id.substring(2))) return h.name; return id; }
        Grundbuch.Objekt o = Grundbuch.get(w).finde(id.substring(2)); return o == null ? id : o.name;
    }
    /** Kauft ein Haus oder einen Laden aus der Firmenkasse. Danach dürfen alle Teilhaber hinein. */
    public void kaufe(String id) { if (gastgeber != 0) { Netz.inst.sende("$C|" + gastgeber + "|K|KAUFE:" + id + "|0|0"); return; } String t = kaufeHier(id); w.toast(t, 3.5f, GOLD); }
    private String kaufeHier(String id) {
        if (!da) return "Diese Firma gibt es nicht"; for (Firma f : konzern) if (f.da && f.besitz.contains(id, false)) return f == this ? "Das gehört der Firma schon" : "Das gehört schon deiner " + f.name;
        if (id.startsWith("g:")) { Grundbuch.Objekt o = Grundbuch.get(w).finde(id.substring(2)); if (o == null || Grundbuch.get(w).mein(o) || Grundbuch.get(w).besitzer(o) != null) return "Das ist nicht zu haben"; }
        else for (HomeSystem.Home h : HomeSystem.get(w).homes) if (h.id.equals(id.substring(2)) && h.owned) return "Das Haus gehört dir schon privat";
        double k = preisVon(id); if (k <= 0) return "Das ist nicht zu haben"; if (kasse < k) return "In der Firmenkasse fehlen " + chf(k - kasse);
        kasse -= k; besitz.add(id); hausRechte(true); sichern(); sendeT = 0; return nameVon(id) + " gehört jetzt der Firma";
    }
    private String besitzWeg(int i) { if (i < 0 || i >= besitz.size) return null; String id = besitz.get(i); hausRechte(false); besitz.removeIndex(i); hausRechte(true); double g = preisVon(id) * .7; kasse += g; return nameVon(id) + " verkauft, " + chf(g); }
    /** Schlüssel für alle Häuser der Firma verteilen oder einziehen. */
    private void hausRechte(boolean ja) {
        Array<String> b = new Array<>(); for (Firma f : konzern) if (f != null && f.da && (f != this || ja)) b.addAll(f.besitz); // jede Firma des Konzerns zählt
        for (HomeSystem.Home h : HomeSystem.get(w).homes) if (h.firma && !b.contains("h:" + h.id, false)) { h.firma = false; h.owned = false; }
        for (Grundbuch.Objekt o : Grundbuch.get(w).alle()) o.firma = b.contains("g:" + o.id, false);
        for (HomeSystem.Home h : HomeSystem.get(w).homes) if (b.contains("h:" + h.id, false) && !h.owned) { h.owned = true; h.firma = true; }
        HomeSystem.get(w).schilder();
    }

    // ---------------------------------------------------------------- Rechnen
    @Override public void update(GameWorld world, float dt) {
        if (nummer == 0) for (int i = 1; i < PLAETZE; i++) konzern[i].update(world, dt);
        for (int i = fremde.size - 1; i >= 0; i--) if ((fremde.get(i).alter += dt) > 25) fremde.removeIndex(i);
        if (gastgeber != 0) { if ((gastT += dt) > 20 || !Netz.zusammen()) { hausRechte(false); leer(); gastgeber = 0; ladenEigene(); } fragenZeigen(); return; }
        if (!da) { fragenZeigen(); return; }
        if (!rechte) { rechte = true; hausRechte(true); }
        for (int i = 0; i < BAUTEN; i++) if (baut[i] > 0 && (baut[i] -= dt) <= 0) { baut[i] = 0; bau[i]++; allen(BAU[i] + " Stufe " + bau[i] + " ist fertig", GRUEN); AudioSystem.play(w, "erfolg", .7f); ruf = Math.min(100, ruf + (i == HAUPTSITZ ? 6 : 1)); sichern(); }
        if ((tag -= dt) <= 0) { tag = 2; schritt(1 / 30f); }
        if ((minute -= dt) <= 0) { minute = 60; monatsende(); }
        if ((ereignisT -= dt) <= 0) { ereignisT = MathUtils.random(170, 300); if (monat >= 2 && modus == SELBER) Ereignisse.zufall(this, w); }
        if ((auftragT -= dt) <= 0) { auftragT = MathUtils.random(130, 260); if (modus == SELBER && angebot == null && auftraege.size < 4) neuesAngebot(null, 1); }
        if (Netz.zusammen() && (sendeT -= dt) <= 0) { sendeT = teilhaber.size > 1 ? 3 : 8; Netz.inst.sende(nummer == 0 ? "$C|0|S|" + schreiben() : "$C|0|Z|" + nummer + "|" + schreiben()); for (Teilhaber t : teilhaber) if (t.guthaben >= 1 && t != teilhaber.first() && da(t) != null) auszahlen(t, 0, "Gewinnanteil von " + name); }
        fragenZeigen();
    }
    private boolean rechte;
    private void ladenEigene() { if (p != null) try { lesen(p.getString(fach(), "")); rechte = false; } catch (RuntimeException e) { da = false; } }
    void allen(String t, Color c) { if (modus != SELBER && c == GRUEN) return; w.toast(name + ": " + t, 4, c); if (teilhaber.size > 1 && Netz.zusammen()) for (Teilhaber q : teilhaber) { Mitspieler m = da(q); if (m != null) Netz.inst.sende("$C|" + m.nr + "|T|" + t.replace('|', ' ')); } }

    /** Ein Dreissigstel Monat: herstellen, verkaufen, forschen. */
    private void schritt(float dt) {
        Markt m = Markt.get(w); int alleLinien = Math.max(1, linien());
        double verkaufMax = leute[2] * 60000.0 * (.6 + ruf / 125) * dt, wunsch = 0; double[] will = new double[sparten.size];
        for (int i = 0; i < sparten.size; i++) {
            Sparte s = sparten.get(i); float[] v = WERTE[s.sektor]; double sp = stueckpreis(s);
            float hier = Math.min(s.linien * 10, leute[0] * (float) s.linien / alleLinien);
            double neu = hier * proKopf(s) * dt, frei = Math.max(0, lagerPlatz() / sparten.size - s.lager * sp); neu = Math.min(neu, frei);
            double mat = neu * v[1] * m.rohstoff * (1 - .08 * technik[2]) * (1 - .04 * (meineFirmen() - 1)); if (kasse < mat) { neu *= Math.max(0, kasse) / Math.max(1, mat); mat = Math.max(0, kasse); }
            s.lager += neu / sp; kasse -= mat; jetzt[2] -= mat;
            float zielQ = 34 + 13 * technik[0] + moral * .22f + (lohn - 1) * 18 + 2 * bau[LABOR]; s.qualitaet += (MathUtils.clamp(zielQ, 5, 100) - s.qualitaet) * .05f;
            // Aufträge zuerst
            for (Auftrag a : auftraege) if (a.sparte == i && s.lager > 0 && a.geliefert < a.menge) { float n = Math.min(s.lager, a.menge - a.geliefert); a.geliefert += n; s.lager -= n; double g = n * sp * a.mal; kasse += g; jetzt[0] += g; s.umsatz += g; }
            double reiz = Math.pow(s.qualitaet / 50, .8) * Math.pow(1.5, s.stufe - marktstufe(monat)) * Math.pow(s.preis, -1.9) * (.5 + ruf / 90) * (1 + (.16 + .05 * technik[7]) * Math.log(1 + werbung / 2500.0)) * (chef[3] ? 1.2 : 1);
            double gegner = 3 - .35 * technik[6]; for (int k = 0; k < Boerse.N; k++) if (Boerse.SEKTOR[k] == s.sektor && beteiligung[k] >= .5f) gegner *= .6;
            double markt = v[2] * 1e6 * m.nachfrage[s.sektor] * (1 + .15 * technik[5]) * (m.sperre[s.sektor] > 0 ? .4 : 1);
            s.anteil += ((float) (reiz / (reiz + gegner)) - s.anteil) * .04f;
            will[i] = Math.min(markt * s.anteil * dt, s.lager * sp * s.preis); wunsch += will[i];
        }
        double teil = wunsch > verkaufMax ? verkaufMax / wunsch : 1;
        for (int i = 0; i < sparten.size; i++) { Sparte s = sparten.get(i); double g = will[i] * teil; s.lager = Math.max(0, s.lager - (float) (g / (stueckpreis(s) * s.preis))); double f = g * m.foerderung[s.sektor]; kasse += g + f; jetzt[0] += g; jetzt[1] += f; s.umsatz += g; }
        // Forschung
        float f = forschungProMonat() * dt;
        if (f > 0) {
            if (ziel >= 100 && ziel - 100 < sparten.size) { Sparte s = sparten.get(ziel - 100); if (s.stufe < 6 && (s.forschung += f) >= produktKosten(s)) { s.forschung = 0; s.lager *= .45f; s.stufe++; neuesProdukt(s); } }
            else if (ziel < 100 && technik[ziel] < 3 && (punkte += f) >= technikKosten(ziel)) { punkte = 0; technik[ziel]++; allen("Technik " + TECHNIK[ziel] + " Stufe " + technik[ziel] + " gelernt", GRUEN); if (technik[ziel] >= 3) ziel = 100; }
        }
        float zielM = 58 + (lohn - 1) * 90 + 5 * bau[KANTINE] + 5 * technik[8] - (leute[3] * 16 < alle() ? 14 : 0) + (schnitt() > 0 ? 5 : -8); moral += (MathUtils.clamp(zielM, 5, 100) - moral) * .025f;
    }
    private void neuesProdukt(Sparte s) {
        String t = PRODUKT[s.sektor][s.stufe - 1]; allen("Neues Produkt: " + t, GOLD); AudioSystem.play(w, "erfolg", 1); ruf = Math.min(100, ruf + 5);
        Markt.get(w).ereignis(name + " STELLT VOR: " + t, s.sektor, .15f);
        if (s.stufe == 6) { ch.blockcity.missions.Achievements.gib(w, "Weltneuheit"); w.addMoney(500000, "Preis für die Weltneuheit"); }
    }
    private void monatsende() {
        monat++; Markt m = Markt.get(w); double lo = 0; for (int i = 0; i < 4; i++) lo += leute[i] * LOHN[i]; lo *= lohn; for (int i = 0; i < CHEF.length; i++) if (chef[i]) lo += CHEF_LOHN[i];
        double mi = 0; for (int i = 0; i < BAUTEN; i++) for (int k = 0; k < bau[i]; k++) mi += MIETE[i] * Math.pow(1.6, k); mi += anlagen() * .0008;
        double st = 0; for (Sparte s : sparten) st += s.linien * 420 * WERTE[s.sektor][4]; st = (st + alle() * 9) * m.strom * (1 - .15 * technik[3]) * (1 - .15 * bau[KRAFTWERK]);
        double zi = schuld * kreditzins() / 1200, we = werbung; jetzt[3] -= lo; jetzt[4] -= mi; jetzt[5] -= st; jetzt[6] -= we; jetzt[7] -= zi; kasse -= lo + mi + st + we + zi;
        for (int i = 0; i < Boerse.N; i++) if (beteiligung[i] > 0) { double g = Boerse.get(w).wert(i) * beteiligung[i] * .006; jetzt[0] += g; kasse += g; }
        Grundbuch gb = Grundbuch.get(w); double im = 0; for (String b : besitz) if (b.startsWith("g:")) { Grundbuch.Objekt o = gb.finde(b.substring(2)); if (o != null) im += gb.ertrag(o); } jetzt[0] += im; kasse += im;
        // Aufträge: Frist und Strafe
        for (int i = auftraege.size - 1; i >= 0; i--) {
            Auftrag a = auftraege.get(i);
            if (a.geliefert >= a.menge - .5f) { auftraege.removeIndex(i); ruf = Math.min(100, ruf + 4); allen("Auftrag erfüllt: " + a.kunde, GRUEN); continue; }
            if (--a.monate > 0) continue;
            auftraege.removeIndex(i); double q = (a.menge - a.geliefert) * stueckpreis(sparten.get(Math.min(a.sparte, sparten.size - 1))) * .4; kasse -= q; jetzt[8] -= q; ruf = Math.max(0, ruf - 7); allen("Auftrag nicht geschafft, Strafe " + chf(q) + " an " + a.kunde, ROT);
        }
        double erg = 0; for (int i = 0; i < 9; i++) if (i != 8) erg += jetzt[i]; double betrieb = erg;
        double steuer = betrieb > 0 ? betrieb * Math.max(.02, m.steuer - (chef[1] ? .04 : 0)) : 0; jetzt[9] = -steuer; kasse -= steuer;
        double rein = betrieb - steuer;
        System.arraycopy(gewinn, 1, gewinn, 0, 23); gewinn[23] = rein; System.arraycopy(umsatz, 1, umsatz, 0, 23); umsatz[23] = jetzt[0]; System.arraycopy(jetzt, 0, posten, 0, 10); java.util.Arrays.fill(jetzt, 0);
        for (Sparte s : sparten) { s.umsatzAlt = s.umsatz; s.umsatz = 0; }
        if (rein > 0 && ausschuettung > 0 && kasse > 0) { double a = Math.min(kasse, rein * ausschuettung); kasse -= a; double fuer = a * (1 - frei); for (Teilhaber t : teilhaber) auszahlen(t, fuer * t.anteil, "Gewinnanteil " + name); }
        if (schwarzgeld > 0 && MathUtils.random() < .012f + schwarzgeld / 4e8f) { double b = schwarzgeld * (1.6 - .3 * technik[9]); schwarzgeld = 0; kasse -= b; ruf = Math.max(0, ruf - 20); allen("Die Steuerfahndung hat das Konto auf den Bananeninseln gefunden. Busse " + chf(b), ROT); w.wantedLevel = Math.max(w.wantedLevel, 3); w.reportCrime("fraud", w.player.pos, 3); }
        if (modus != SELBER) { fuehren(); if (monat >= 12) ch.blockcity.missions.Achievements.gib(w, "Selbstläufer"); } else if (chef[0]) leitung();
        ruf = MathUtils.clamp(ruf + (rein > 0 ? .3f : -.4f) + .1f * bau[HAUPTSITZ], 0, 100);
        if (boerse) kurs += (wert() / 1e6 * (.94 + MathUtils.random() * .12) - kurs) * .5;
        if (kasse < 0) { if (++minus >= 4 && -kasse > wert() * .5) { pleite(); return; } allen(minus >= 3 ? "Zahlungsunfähig! Noch ein Monat bis zum Konkurs" : "Die Kasse ist im Minus. Kredit, Einlage oder sparen", ROT); } else minus = 0;
        if (rein > 1e6) ch.blockcity.missions.Achievements.gib(w, "Industriekapitän");
        sichern(); sendeT = 0;
    }
    private int minus;
    /** Die Firma führt sich selber: Plätze füllen, verkaufen, forschen und, wenn sie wachsen soll, ausbauen. Geht es schlecht, spart sie. */
    private void fuehren() {
        double r = 20000 + alle() * 1100; boolean wachsen = modus == WACHSEN;
        if (kasse < 0 && alle() > 4) { int k = MathUtils.ceil(leute[0] * .25f); leute[0] -= k; if (leute[1] > 0) leute[1] -= MathUtils.ceil(leute[1] * .3f); werbung = Math.max(500, werbung / 2); if (schuld + 20000 < kreditLimite()) { double k2 = Math.min(kreditLimite() - schuld, -kasse + 20000); schuld += k2; kasse += k2; } return; }
        if (schuld > 0 && kasse > r * 1.5) { double z = Math.min(schuld, kasse - r); schuld -= z; kasse -= z; }
        if (kasse > r) befehl("FUELLEN", 0, 0, null);
        if (leute[3] * 14 < alle() + 6) if (platzBuero() > leute[2] + leute[3]) befehl("LEUTE", 3, 1, null); else if (wachsen && kasse > r + bauPreis(BUERO)) befehl("BAU", BUERO, 0, null);
        double wa = 0; for (Sparte s : sparten) wa += s.lager * stueckpreis(s); if (wa > lagerPlatz() * .4) { befehl("LEUTE", 2, 1 + alle() / 40, null); if (wachsen && platzBuero() <= leute[2] + leute[3] && kasse > r + bauPreis(BUERO)) befehl("BAU", BUERO, 0, null); if (werbung < umsatz[23] * .04) befehl("WERBUNG", 0, Math.max(1000, werbung * 1.5), null); }
        if (kasse > r) befehl("LEUTE", 1, 2, null); Sparte p = sparten.first(); if (ziel >= 100) { for (Sparte s : sparten) if (s.stufe < 6 && (p.stufe >= 6 || s.stufe < p.stufe)) p = s; ziel = 100 + sparten.indexOf(p, true); if (p.stufe >= 6) for (int t = 0; t < 10; t++) if (technik[t] < 3) { ziel = t; break; } }
        if (!wachsen) return;
        if (bau[LABOR] == 0 ? kasse > r + bauPreis(LABOR) * 1.2 && monat > 5 : bau[LABOR] < bau[WERK] && kasse > r + bauPreis(LABOR) * 1.5) befehl("BAU", LABOR, 0, null);
        Sparte b = sparten.first(); for (Sparte s : sparten) if (s.umsatzAlt / Math.max(1, s.linien) > b.umsatzAlt / Math.max(1, b.linien)) b = s; if (linien() < platzWerk()) { if (kasse > r + linienPreis(b.sektor) && wa < lagerPlatz() * .5) befehl("LINIE", sparten.indexOf(b, true), 0, null); } else if (kasse > r + bauPreis(WERK) + linienPreis(b.sektor)) befehl("BAU", WERK, 0, null);
        if (bau[LAGER] < bau[WERK] - 1) befehl("BAU", LAGER, 0, null);
    }
    /** Ein Satz dazu, was die Firma gerade macht. */
    public String lage() {
        if (kasse < 0) return "DIE KASSE IST LEER. ZAHL ETWAS EIN"; for (int i = 0; i < BAUTEN; i++) if (baut[i] > 0) return "BAUT GERADE: " + BAU[i]; if (monat < 3) return "DER START KOSTET GELD. GIB IHR EIN PAAR MINUTEN";
        if (gewinn[23] < 0) return "DIESEN MONAT MACHT SIE VERLUST"; return modus == KASSIEREN ? "LÄUFT GUT, DER GEWINN GEHT AN DICH" : "LÄUFT GUT UND SPART FÜR DEN NÄCHSTEN AUSBAU";
    }
    /** Der Betriebsleiter hält Linien, Büro und Labor besetzt. */
    private void leitung() {
        double reserve = 15000 + alle() * 900; if (kasse < reserve) return;
        int n = Math.min(6 + alle() / 8, maxLeute(0) - leute[0]); if (n > 0 && kasse > reserve + n * 900) { leute[0] += n; kasse -= n * 400; }
        if (leute[3] * 14 < alle() && platzBuero() - leute[2] > leute[3]) leute[3]++;
        double warten = 0; for (Sparte s : sparten) warten += s.lager * stueckpreis(s); if (warten > lagerPlatz() * .5 && platzBuero() - leute[3] > leute[2]) leute[2] += Math.min(1 + alle() / 40, platzBuero() - leute[3] - leute[2]);
        if (schnitt() > 0 && linien() < platzWerk() && leute[0] >= linien() * 10 && warten < lagerPlatz() * .4) { Sparte b = sparten.first(); for (Sparte s : sparten) if (s.umsatzAlt / s.linien > b.umsatzAlt / b.linien) b = s; if (kasse > reserve + linienPreis(b.sektor) * 1.5) { kasse -= linienPreis(b.sektor); b.linien++; } }
    }
    private void pleite() { if (sparten.size == 0) return; allen("Konkurs. Die Gläubiger räumen das Büro.", ROT); Markt.get(w).ereignis("KONKURS: " + name, sparten.first().sektor, -.2f); for (Teilhaber t : teilhaber) auszahlen(t, 0, name); hausRechte(false); leer(); sichern(); }

    private static final String[] KUNDEN = {"KANTON HOCHWIL", "SPITAL SEEBURG", "HANDELSHAUS EISENAU", "STADT WESTFELD", "KETTE BRATWURST PLUS", "REEDEREI NORDWIND", "HOTEL SCHNEEHORN", "ARMEE WEHRAU"};
    /** Grosser Auftrag. mal hebt den Preis, kunde darf null sein. */
    public void neuesAngebot(String kunde, float mal) {
        if (!da || sparten.size == 0) return;
        Auftrag a = new Auftrag(); a.sparte = MathUtils.random(sparten.size - 1); Sparte s = sparten.get(a.sparte); a.kunde = kunde == null ? KUNDEN[MathUtils.random(KUNDEN.length - 1)] : kunde; a.monate = MathUtils.random(3, 6);
        double kann = Math.max(6000, leute[0] * (double) s.linien / Math.max(1, linien()) * proKopf(s)) * a.monate * MathUtils.random(.35f, .75f) * Math.min(3, mal); a.menge = Math.max(1, Math.round(kann / stueckpreis(s))); a.mal = MathUtils.random(1.15f, 1.5f) * (.9f + .1f * mal);
        if (modus != SELBER) { auftraege.add(a); allen("Grosser Auftrag von " + a.kunde, GOLD); return; }
        angebot = a; allen("Anfrage von " + a.kunde + ": " + Math.round(a.menge) + " mal " + PRODUKT[s.sektor][s.stufe - 1] + ". Handy, FIRMA", BLAU); AudioSystem.play(w, "nachricht", .8f);
    }

    // ---------------------------------------------------------------- Fenster
    void frage(MenuPanel m) { if (fragen.size < 3) fragen.add(m); }
    private void fragenZeigen() {
        if (fragen.size == 0 || MenuUi.isOpen() || w.player.dead || w.wantedLevel > 0 || w.paused || w.player.vehicle != null && Math.abs(w.player.vehicle.speed) > 4 || ch.blockcity.missions.MissionSystem.get(w).active != null || ch.blockcity.minigames.Minigames.get(w).isBusy() || ch.blockcity.activities.PhoneHud.istOffen()) return;
        AudioSystem.play(w, "gong", .8f); MenuUi.open(fragen.removeIndex(0));
    }
    public void einladen(Mitspieler m, int prozent, double preis) { if (nummer != 0) { w.toast("Teilhaber gibt es nur bei deiner ersten Firma.", 4, ROT); return; } if (da && gastgeber == 0 && Netz.zusammen()) { Netz.inst.sende("$C|" + m.nr + "|E|" + prozent + "|" + (long) preis + "|" + name); w.toast("Einladung an " + m.name + " geschickt", 3, BLAU); } }

    // ---------------------------------------------------------------- Netz
    public void lies(Mitspieler m, String[] q) {
        int an = Integer.parseInt(q[2]); if (an != 0 && an != Netz.inst.ich) return;
        switch (q[3]) {
            case "S" -> {
                String roh = q[4]; bauten(m, roh, 0);
                boolean dabei = roh.contains("~" + meinName() + "^") && !roh.startsWith("0"); if (!dabei) { if (gastgeber == m.nr) { hausRechte(false); leer(); gastgeber = 0; ladenEigene(); w.toast("Du gehörst nicht mehr zur Firma", 3, ROT); } return; }
                if (da && gastgeber == 0) return; // ich habe schon eine eigene
                boolean neu = gastgeber != m.nr; gastgeber = m.nr; gastT = 0; String alt = String.join(",", besitz); lesen(roh); if (neu || !alt.equals(String.join(",", besitz))) hausRechte(true); if (neu) w.toast("Du bist Teilhaber von " + name, 4, GOLD);
            }
            case "Z" -> bauten(m, q[5], MathUtils.clamp(i(q[4]), 1, PLAETZE - 1));
            case "K" -> { if (gastgeber != 0 || finde(m.name) == null) return; String t = q[4].startsWith("KAUFE:") ? kaufeHier(q[4].substring(6)) : befehl(q[4], Integer.parseInt(q[5]), Double.parseDouble(q[6]), m); if (t != null) Netz.inst.sende("$C|" + m.nr + "|T|" + t); sendeT = Math.min(sendeT, .3f); }
            case "T" -> { meldung = q[4]; meldungT = 3; w.toast(q[4], 3, BLAU); }
            case "G" -> w.addMoney((int) Math.max(0, Math.min(GameWorld.MAX_GELD, Long.parseLong(q[4]))), q[5]);
            case "E" -> {
                int pr = MathUtils.clamp(Integer.parseInt(q[4]), 1, 90); long preis = Math.max(0, Long.parseLong(q[5])); MenuPanel k = new MenuPanel("Einladung von " + m.name);
                k.text = m.name + " bietet dir " + pr + " % an der Firma " + q[6] + " an. Teilhaber entscheiden mit, bekommen ihren Gewinnanteil und dürfen in alle Häuser der Firma." + (da ? "\nDu hast schon eine eigene Firma. Löse sie zuerst auf." : "");
                MenuUi.priceTag(k.add("Einsteigen", MenuUi.chf((int) Math.min(GameWorld.MAX_GELD, preis)), pp -> { MenuUi.close(); if (da || !w.spendMoney((int) Math.min(GameWorld.MAX_GELD, preis), "Anteil an " + q[6])) return; Netz.inst.sende("$C|" + m.nr + "|J|" + pr + "|" + preis); }), w.money, (int) Math.min(GameWorld.MAX_GELD, preis));
                k.add("Nein danke", null, pp -> MenuUi.close()); fragen.add(k);
            }
            case "J" -> {
                if (!da || gastgeber != 0 || finde(m.name) != null) return; float an2 = MathUtils.clamp(Integer.parseInt(q[4]), 1, 90) / 100f; double g = Math.max(0, Double.parseDouble(q[5]));
                for (Teilhaber t : teilhaber) t.anteil *= 1 - an2; Teilhaber t = new Teilhaber(); t.name = m.name; t.anteil = an2; teilhaber.add(t); kasse += g; allen(m.name + " ist jetzt Teilhaber, " + Math.round(an2 * 100) + " %", GOLD); sichern(); sendeT = 0;
            }
            case "W" -> { for (int i = fremde.size - 1; i >= 0; i--) if (fremde.get(i).nr == m.nr) fremde.removeIndex(i); if (gastgeber == m.nr) gastT = 99; }
            default -> { }
        }
    }
    private void bauten(Mitspieler m, String roh, int nr) {
        String[] t = roh.split(";", -1); if (t[0].equals("0")) return; Fremd f = null; for (Fremd q : fremde) if (q.nr == m.nr && q.slot == nr) f = q; if (f == null) { f = new Fremd(); f.nr = m.nr; f.slot = nr; fremde.add(f); }
        f.alter = 0; f.name = stil(i(t[1]), i(t[2])); f.farbe = i(t[3]); f.platz = i(t[4]); String[] b = t[9].split(","); for (int k = 0; k < BAUTEN; k++) f.bau[k] = i(b[k]); f.sektor = i(t[16].split("/")[0].split(",")[0]);
    }

    // ---------------------------------------------------------------- Schreiben und Lesen
    private static int i(String s) { return Integer.parseInt(s); } private static float f(String s) { return Float.parseFloat(s); } private static double d(String s) { return Double.parseDouble(s); }
    private static String r(double x) { return String.valueOf(Math.round(x * 100) / 100.0); }
    public String schreiben() {
        StringBuilder b = new StringBuilder(); b.append(da ? 1 : 0).append(';').append(vorne).append(';').append(hinten).append(';').append(farbe).append(';').append(platz).append(';').append(monat).append(';').append(Math.round(kasse)).append(';').append(Math.round(schuld)).append(';');
        for (int x : leute) b.append(x).append(','); b.append(';'); for (int x : bau) b.append(x).append(','); b.append(';'); for (float x : baut) b.append(Math.round(x)).append(','); b.append(';'); for (int x : technik) b.append(x).append(','); b.append(';'); for (boolean x : chef) b.append(x ? 1 : 0).append(','); b.append(';');
        b.append(r(moral)).append(',').append(r(ruf)).append(',').append(r(lohn)).append(',').append(r(ausschuettung)).append(',').append(werbung).append(',').append(ziel).append(',').append(r(punkte)).append(';');
        for (double x : gewinn) b.append(Math.round(x)).append(','); b.append(';'); for (double x : posten) b.append(Math.round(x)).append(','); b.append(';');
        for (Sparte s : sparten) b.append(s.sektor).append(',').append(s.stufe).append(',').append(s.linien).append(',').append(r(s.lager)).append(',').append(r(s.preis)).append(',').append(r(s.forschung)).append(',').append(r(s.qualitaet)).append(',').append(Math.round(s.anteil * 1e4) / 1e4).append(',').append(Math.round(s.umsatzAlt)).append('/'); b.append(';');
        for (Teilhaber t : teilhaber) b.append('~').append(t.name.replace(';', ' ').replace('^', ' ').replace('~', ' ')).append('^').append(Math.round(t.anteil * 1e5) / 1e5).append('^').append(Math.round(t.guthaben)); b.append(';');
        for (Auftrag a : auftraege) auftrag(b, a); b.append(';'); if (angebot != null) auftrag(b, angebot); b.append(';');
        b.append(boerse ? 1 : 0).append(',').append(r(frei)).append(',').append(r(kurs)).append(',').append(schwarzgeld).append(';'); for (float x : beteiligung) b.append(r(x)).append(','); b.append(';'); b.append(String.join(",", besitz)).append(';').append(modus);
        return b.toString();
    }
    private static void auftrag(StringBuilder b, Auftrag a) { b.append(a.kunde).append(',').append(a.sparte).append(',').append(a.monate).append(',').append(r(a.menge)).append(',').append(r(a.geliefert)).append(',').append(r(a.mal)).append('/'); }
    private static Auftrag auftrag(String s) { String[] q = s.split(","); Auftrag a = new Auftrag(); a.kunde = q[0]; a.sparte = i(q[1]); a.monate = i(q[2]); a.menge = f(q[3]); a.geliefert = f(q[4]); a.mal = f(q[5]); return a; }
    private void lesen(String s) {
        leer(); if (s == null || s.isEmpty() || s.startsWith("0")) return; String[] t = s.split(";", -1);
        vorne = i(t[1]); hinten = i(t[2]); name = stil(vorne, hinten); farbe = i(t[3]); platz = i(t[4]); monat = i(t[5]); kasse = d(t[6]); schuld = d(t[7]);
        String[] q = t[8].split(","); for (int k = 0; k < 4; k++) leute[k] = i(q[k]); q = t[9].split(","); for (int k = 0; k < BAUTEN; k++) bau[k] = i(q[k]); q = t[10].split(","); for (int k = 0; k < BAUTEN; k++) baut[k] = f(q[k]); q = t[11].split(","); for (int k = 0; k < technik.length; k++) technik[k] = i(q[k]); q = t[12].split(","); for (int k = 0; k < chef.length; k++) chef[k] = q[k].equals("1");
        q = t[13].split(","); moral = f(q[0]); ruf = f(q[1]); lohn = f(q[2]); ausschuettung = f(q[3]); werbung = i(q[4]); ziel = i(q[5]); punkte = f(q[6]);
        q = t[14].split(","); for (int k = 0; k < 24; k++) gewinn[k] = d(q[k]); q = t[15].split(","); for (int k = 0; k < 10; k++) posten[k] = d(q[k]);
        for (String x : t[16].split("/")) if (!x.isEmpty()) { q = x.split(","); Sparte p0 = new Sparte(); p0.sektor = i(q[0]); p0.stufe = i(q[1]); p0.linien = i(q[2]); p0.lager = f(q[3]); p0.preis = f(q[4]); p0.forschung = f(q[5]); p0.qualitaet = f(q[6]); p0.anteil = f(q[7]); p0.umsatzAlt = d(q[8]); sparten.add(p0); }
        for (String x : t[17].split("~")) if (!x.isEmpty()) { q = x.split("\\^"); Teilhaber h = new Teilhaber(); h.name = q[0]; h.anteil = f(q[1]); h.guthaben = d(q[2]); teilhaber.add(h); }
        for (String x : t[18].split("/")) if (!x.isEmpty()) auftraege.add(auftrag(x)); if (!t[19].isEmpty()) angebot = auftrag(t[19].split("/")[0]);
        q = t[20].split(","); boerse = q[0].equals("1"); frei = f(q[1]); kurs = d(q[2]); schwarzgeld = i(q[3]); q = t[21].split(","); for (int k = 0; k < Math.min(q.length, beteiligung.length); k++) beteiligung[k] = f(q[k]);
        if (!t[22].isEmpty()) for (String x : t[22].split(",")) besitz.add(x);
        if (t.length > 23 && !t[23].isEmpty()) modus = i(t[23]);
        da = sparten.size > 0;
    }
    /** Test: Zeit vorspulen. */
    public void debugMonate(int n) { for (int k = 0; k < n; k++) { for (int i = 0; i < 30; i++) schritt(1 / 30f); for (int i = 0; i < BAUTEN; i++) if (baut[i] > 0) { baut[i] = 0; bau[i]++; } monatsende(); if (!da) return; } }
    /** Test: eine vernünftige Chefin spielt n Monate und schreibt jedes Jahr eine Zeile. */
    public void debugBot(int n) {
        for (int k = 0; k < n && da; k++) {
            debugMonate(1); if (monat % 12 == 0 && da) System.out.println(String.format("[BOT] %s Jahr %d kasse %s gewinn %s wert %s leute %d/%d/%d/%d linien %d stufe %d anteil %.1f%% moral %.0f ruf %.0f privat %.2f MIO", Markt.BRANCHE[sparten.first().sektor], monat / 12, chf(kasse), chf(gewinn[23]), chf(wert()), leute[0], leute[1], leute[2], leute[3], linien(), sparten.first().stufe, sparten.first().anteil * 100, moral, ruf, w.money / 1e6));
        }
        if (!da) System.out.println("[BOT] pleite");
    }
    public void debugFrage(int i) { Ereignisse.zeige(this, w, i); }
    public GameWorld welt() { return w; }
    public void debugVoll() { java.util.Arrays.fill(bau, 5); }
    @Override public void render3d(GameWorld world, ch.blockcity.render.RenderContext ctx) { }
}
