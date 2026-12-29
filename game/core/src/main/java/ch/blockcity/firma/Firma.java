package ch.blockcity.firma;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.economy.Boerse;
import ch.blockcity.economy.Grundbuch;
import ch.blockcity.economy.Markt;
import ch.blockcity.economy.MenuPanel;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.economy.SaveSystem;
import ch.blockcity.home.HomeSystem;
import ch.blockcity.missions.Achievements;
import ch.blockcity.netz.Mitspieler;
import ch.blockcity.netz.Netz;
import ch.blockcity.systems.GameSystem;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;

/**
 * Die eigene Firma, so einfach wie möglich: Sie hat eine Stufe von 1 bis 10 und zahlt jede Minute einen festen Betrag aus.
 * Verlust und Konkurs gibt es nicht. Mit einem Knopf baue ich aus, wer mag, fährt mit dem Lastwagen Ware aus ({@link Lieferung}).
 * Zu mehreren gehört sie allen Teilhabern. Gerechnet wird auf dem Gerät des Gründers, die anderen bekommen den Stand.
 */
public final class Firma implements GameSystem {
    public static final String PREFS = "blockcity-firma";
    private static final Color GOLD = new Color(1f, .85f, .25f, 1), ROT = new Color(1f, .5f, .4f, 1), BLAU = new Color(.6f, .85f, 1f, 1);

    // ---------------------------------------------------------------- Tabellen
    public static final int STUFEN = 10, GRUENDUNG = 50000; private static final float BAUZEIT = 20;
    /** Jede weitere Firma kostet mehr, sonst wäre viermal klein anfangen immer besser als eine grosse. */
    private static final int[] GRUENDEN = {GRUENDUNG, 150000, 400000, 1000000};
    /** Auszahlung pro Minute je Stufe und Preis, um auf diese Stufe zu kommen. Ein Ausbau ist unten nach 25 Minuten bezahlt, ganz oben nach zwei Stunden. */
    private static final int[] GEWINN = {0, 300, 700, 1400, 2600, 4500, 7500, 12000, 19000, 29000, 42000}, AUSBAU = {0, 0, 10000, 25000, 55000, 110000, 200000, 350000, 620000, 1000000, 1600000};
    /** Ein Produkt je Stufe, vom ersten Versuch bis zum Traum. Reihenfolge wie {@link Markt#BRANCHE}. */
    public static final String[][] PRODUKT = {
            {"SENSORCHIP", "WECKERCHIP", "SPEICHERCHIP", "GRAFIKCHIP", "PROZESSOR 7 NM", "ROBOTERHIRN", "KI CHIP 3 NM", "LICHTCHIP", "MONDCHIP", "QUANTENCHIP"},
            {"FELDFLASCHE", "WANDERZELT", "FUNKGERÄT", "FELDKÜCHE", "DROHNE", "SCHNEEMOBIL", "PANZER GOTTHARD", "ABWEHRSYSTEM IGEL", "TAUCHBOOT", "TARNJET"},
            {"TRETAUTO", "TÖFFLI", "KLEINWAGEN", "LIEFERWAGEN", "ELEKTRO KOMBI", "CABRIO", "SPORTWAGEN", "ROBOTAXI", "RENNWAGEN", "FLUGAUTO"},
            {"PLASTIKUHR", "WECKER", "QUARZUHR", "KUCKUCKSUHR", "AUTOMATIK", "TAUCHERUHR", "CHRONOGRAPH", "MONDPHASE", "TOURBILLON", "EWIGER KALENDER"},
            {"HUSTENSIRUP", "HEFTPFLASTER", "KOPFWEHTABLETTE", "SONNENCREME", "GRIPPEMITTEL", "GELENKSALBE", "VITAMINE", "HEUSCHNUPFENSPRAY", "GENTHERAPIE", "JUNGBRUNNEN"},
            {"MILCHSCHOGGI", "BIBERLI", "FONDUE IM GLAS", "NUSSTORTE", "PROTEINRIEGEL", "ALPENKÄSE", "TRUFFES", "LABORFONDUE", "GOLDSCHOGGI", "SCHOGGI OHNE KALORIEN"},
            {"TASCHENRECHNER", "NOTIZBUCH APP", "WETTER APP", "KOCH APP", "HANDYSPIEL", "BÜROSOFTWARE", "ONLINELADEN", "KI ASSISTENT", "ROBOTERSTIMME", "DENKENDE STADT"},
            {"BRENNHOLZ", "PELLETS", "SOLARPANEL", "WÄRMEPUMPE", "WASSERKRAFT", "WINDPARK", "GROSSBATTERIE", "ERDWÄRME", "STAUDAMM", "FUSIONSREAKTOR"},
            {"WETTERBALLON", "MODELLRAKETE", "KLEINSATELLIT", "TELESKOP", "RAKETE EDELWEISS", "RAUMANZUG", "RAUMKAPSEL", "RAUMSTATION", "MONDBASIS", "MARSFLUG"},
            {"GARTENHAUS", "BAUMHAUS", "EINFAMILIENHAUS", "BERGHÜTTE", "WOHNBLOCK", "SCHULHAUS", "BRÜCKE", "HOCHHAUS", "STADION", "GOTTHARD DREI"}};
    public static final int BUERO = 0, WERK = 1, LABOR = 2, LAGER = 3, KANTINE = 4, KRAFTWERK = 5, HAUPTSITZ = 6, BAUTEN = 7;
    /** So sieht das Gelände je Stufe aus. Spalten wie oben. */
    private static final int[][] GELAENDE = {{0, 0, 0, 0, 0, 0, 0}, {1, 1, 0, 1, 0, 0, 0}, {1, 1, 0, 1, 1, 0, 0}, {2, 2, 1, 1, 1, 0, 0}, {2, 2, 1, 3, 1, 0, 0}, {3, 3, 2, 3, 2, 1, 0}, {5, 3, 3, 3, 2, 1, 0}, {5, 4, 3, 4, 2, 2, 1}, {5, 6, 4, 5, 3, 3, 1}, {6, 6, 5, 6, 4, 4, 3}, {6, 6, 6, 6, 5, 6, 6}};
    /** Was beim Ausbau auf diese Stufe neu entsteht. */
    private static final int[] NEUBAU = {0, 0, KANTINE, LABOR, LAGER, KRAFTWERK, BUERO, HAUPTSITZ, WERK, HAUPTSITZ, HAUPTSITZ};
    private static final String[] NEU = {"", "", "KANTINE", "LABOR", "GROSSES LAGER", "KRAFTWERK", "HOHES BÜRO", "TURM MIT DEINEM NAMEN", "GROSSE WERKHALLE", "HÖHERER TURM", "HÖCHSTER TURM WEIT UND BREIT"};
    private static final String[] VORNE = {"ALPEN", "HELVETIA", "EDEL", "BERN", "GOTTHARD", "MATTER", "NORD", "EIDGE", "SILBER", "ROTE", "GIPFEL", "LIMMAT", "BLOCK", "QUANTEN", "MUTZ", "TELL"}, HINTEN = {" AG", "WERK AG", " GMBH", " HOLDING", " DYNAMICS", " INDUSTRIES", " UND SÖHNE", " LABS", " TECHNIK", " GRUPPE"};
    public static final int[] FARBEN = {0xd83030, 0x3080e0, 0x30b070, 0xe8a020, 0x9050d0, 0x20b8c0, 0xe85890, 0xe8e8e8};

    public static final class Teilhaber { public String name; public float anteil; public double guthaben; }

    // ---------------------------------------------------------------- Stand
    public boolean da;
    public String name = ""; public int farbe, platz = -1, vorne, hinten, sektor, stufe;
    /** Restliche Bauzeit in Sekunden, 0 = es wird nicht gebaut. */
    public float baut;
    /** Ein Grosskunde wartet: Die nächste Tour bringt so viel mal mehr. */
    public int grosskunde;
    /** Belieferte Kunden und Minuten seit der Gründung. */
    public int kunden, minuten;
    public final Array<Teilhaber> teilhaber = new Array<>();
    // Laufendes, nicht gespeichert
    /** Gründer auf einem anderen Gerät, 0 = ich rechne selber. */
    public int gastgeber; private float gastT;
    /** Sekunden bis zur nächsten Auszahlung, eine Uhr für alle meine Firmen. */
    private float minute = 60, sendeT; private final Array<MenuPanel> fragen = new Array<>();
    /** Als Teilhaber bezahlter Ausbau, der noch nicht bestätigt ist. */
    private int offenPreis, offenStufe; private float offenT;
    /** Stand aus Versionen vor 4.7, ich rechne ihn beim ersten Bild um. */
    private String alt;
    private final GameWorld w; private final Preferences p;
    /** Firmen der anderen für ihre Bauten. */
    public static final class Fremd { public int nr, slot, platz, farbe, sektor, stufe; public String name; public float alter; }
    public final Array<Fremd> fremde = new Array<>();

    /** Bis zu vier Firmen. Die erste steht im Spiel als System und rechnet die anderen mit. Apps sehen die gewählte. */
    public static final int PLAETZE = 4; public Firma[] konzern; public int gewaehlt; public final int nummer;
    public static Firma erste(GameWorld w) { return w.system(Firma.class); }
    public static Firma get(GameWorld w) { Firma e = erste(w); return e == null ? null : e.konzern[e.gewaehlt]; }
    public void waehle(int i) { Firma e = erste(w); e.gewaehlt = MathUtils.clamp(i, 0, PLAETZE - 1); if (p != null) { p.putInteger("gewaehlt", e.gewaehlt); p.flush(); } }
    public int meineFirmen() { int n = 0; for (Firma f : konzern) if (f.da) n++; return n; }
    public boolean platzFrei(int i, int anzahl) { for (Firma f : konzern) if (f.da && Math.floorMod(f.platz, anzahl) == Math.floorMod(i, anzahl)) return false; return true; }
    private String fach() { return nummer == 0 ? "stand" : "stand" + nummer; }
    public Firma(GameWorld w) { this(w, 0, null); konzern[0] = this; for (int i = 1; i < PLAETZE; i++) konzern[i] = new Firma(w, i, konzern); if (p != null) gewaehlt = MathUtils.clamp(p.getInteger("gewaehlt", 0), 0, PLAETZE - 1); }
    private Firma(GameWorld w, int nummer, Firma[] alle) {
        this.nummer = nummer; konzern = alle == null ? new Firma[PLAETZE] : alle;
        this.w = w; p = Gdx.app == null ? null : Gdx.app.getPreferences(ch.blockcity.Worlds.prefs(PREFS)); ladenEigene();
    }
    private void ladenEigene() { if (p != null) try { String s = p.getString(fach(), ""); if (s.startsWith("1;")) { leer(); alt = s; } else lesen(s); } catch (RuntimeException e) { System.out.println("[FIRMA] Stand unlesbar: " + e); leer(); } }
    /** Speichert zusammen mit dem Geld, damit beides immer zueinander passt. */
    void sichern() { sendeT = 0; SaveSystem s = SaveSystem.get(w); if (s != null) s.save(); }
    /** Wird von SaveSystem aufgerufen, wenn der Spielstand geschrieben wird. */
    public void schreibePrefs() {
        if (p == null || ch.blockcity.debug.TestScenario.env() != null) return;
        for (Firma f : konzern) if (f.gastgeber == 0 && f.alt == null) p.putString(f.fach(), f.da ? f.schreiben() : ""); p.flush();
    }

    // ---------------------------------------------------------------- Fragen
    public static String chf(double d) {
        double a = Math.abs(d); String v = d < 0 ? "-" : "";
        if (a >= 1e9) return v + komma(a / 1e9) + " MRD"; if (a >= 1e6) return v + komma(a / 1e6) + " MIO"; return v + MenuUi.chf((int) Math.round(a)).replace(" CHF", "");
    }
    private static String komma(double x) { int t = x < 10 ? 100 : 10, z = (int) Math.round(x * t); String r = String.valueOf(z % t); while (r.length() < (t == 100 ? 2 : 1)) r = "0" + r; return z / t + "." + r; }
    public static String stil(int v, int h) { return VORNE[Math.floorMod(v, VORNE.length)] + HINTEN[Math.floorMod(h, HINTEN.length)]; }
    /** Was die Firma pro Minute auszahlt. Fest, ohne Schwankung. */
    public int gewinn() { return GEWINN[stufe]; }
    public int gewinnNachher() { return stufe >= STUFEN ? gewinn() : GEWINN[stufe + 1]; }
    public int ausbauPreis() { return stufe >= STUFEN ? 0 : AUSBAU[stufe + 1]; }
    public String neuNachher() { return stufe >= STUFEN ? "" : NEU[stufe + 1]; }
    public String produkt() { return PRODUKT[sektor][Math.max(0, stufe - 1)]; }
    public float bauFortschritt() { return baut <= 0 ? 0 : 1 - baut / BAUZEIT; }
    public int bauGebaeude() { return stufe >= STUFEN ? -1 : NEUBAU[stufe + 1]; }
    public static int[] gelaende(int stufe) { return GELAENDE[MathUtils.clamp(stufe, 0, STUFEN)]; }
    /** Verdienst pro Kunde auf einer Lieferfahrt. */
    public int proKunde() { return (700 + gewinn() / 10) * Math.max(1, grosskunde); }
    public float bisAuszahlung() { return erste(w).minute; }
    private static int bezahlt(int stufe) { int x = GRUENDUNG; for (int i = 2; i <= stufe; i++) x += AUSBAU[i]; return x; }
    /** Was ein Käufer für die Firma zahlt: 60 Prozent von allem, was hineingesteckt wurde. */
    public int wert() { return !da ? 0 : (bezahlt(stufe) + (baut > 0 ? ausbauPreis() : 0)) / 5 * 3; }
    public float meinAnteil() { Teilhaber t = ich(); return t == null ? 0 : t.anteil; }
    public Teilhaber ich() { if (teilhaber.size == 0) return null; return gastgeber == 0 ? teilhaber.first() : finde(meinName()); }
    private static String meinName() { return Netz.inst == null ? "SPIELER 1" : Netz.inst.meinName(); }
    private Teilhaber finde(String n) { for (Teilhaber t : teilhaber) if (t.name.equals(n)) return t; return null; }
    private Mitspieler da(Teilhaber t) { if (Netz.zusammen()) for (Mitspieler m : Netz.inst.leute) if (m.name.equals(t.name)) return m; return null; }
    public boolean anwesend(Teilhaber t) { return t == ich() || da(t) != null || gastgeber != 0 && t == teilhaber.first(); }

    /** Was mir zum Gründen fehlt. Die Bank leiht es mir nur, wenn meine Kreditlimite reicht, also ab CHF 25'000 eigenem Geld. */
    public int fehlt() { return Math.max(0, gruendung() - w.money); }
    /** Was die nächste Firma kostet. */
    public int gruendung() { return GRUENDEN[Math.min(PLAETZE - 1, meineFirmen())]; }
    public boolean bezahlbar() { return fehlt() == 0 || (long) Markt.get(w).kredit + fehlt() <= Markt.get(w).kreditLimite(); }

    /** So viel eigenes Geld brauche ich noch, bis die Bank den Rest leiht. */
    public int nochSparen() { Markt m = Markt.get(w); int u = 0, o = fehlt(); while (o - u > 1) { int d = (u + o) / 2; if ((long) m.kredit + fehlt() - d <= m.kreditLimite(d)) o = d; else u = d; } return (o + 99) / 100 * 100; }

    // ---------------------------------------------------------------- Die drei Dinge, die ich tun kann
    public boolean gruenden(int v, int h, int farbe, int sektor, int platz) {
        if (da || !bezahlbar()) return false; if (fehlt() > 0 && !Markt.get(w).aufnehmen(fehlt())) return false; if (!w.spendMoney(gruendung(), "Firma gegründet")) return false;
        if (meineFirmen() == 0) erste(w).minute = 60; leer(); da = true; stufe = 1; vorne = v; hinten = h; name = stil(v, h); this.farbe = farbe; this.sektor = sektor; this.platz = platz;
        Teilhaber t = new Teilhaber(); t.name = meinName(); t.anteil = 1; teilhaber.add(t);
        w.toast(name + " ist gegründet und bringt dir CHF " + gewinn() + " pro Minute.", 6, GOLD); AudioSystem.play(w, "erfolg", 1);
        Markt.get(w).melden("NEU AM MARKT: " + name); Achievements.gib(w, "Gründer"); if (meineFirmen() >= 3) Achievements.gib(w, "Konzernchef"); sichern(); return true;
    }
    /** Baut eine Stufe aus. Gibt zurück, was nicht geht, sonst null. */
    public String ausbauen() {
        if (!da || stufe >= STUFEN) return "Höher geht es nicht"; if (baut > 0 || offenT > 0) return "Es wird gerade gebaut"; int k = ausbauPreis(); if (w.money < k) return "Dir fehlen CHF " + chf(k - w.money);
        if (!w.spendMoney(k, name + " ausgebaut")) return "Zu wenig Geld";
        if (gastgeber != 0) { offenPreis = k; offenStufe = stufe + 1; offenT = 8; Netz.inst.sende("$C|" + gastgeber + "|A|" + offenStufe); } else bauen(); return null;
    }
    private void bauen() { baut = BAUZEIT; allen("Baubeginn: " + NEU[stufe + 1].charAt(0) + NEU[stufe + 1].substring(1).toLowerCase(java.util.Locale.ROOT), BLAU); AudioSystem.play(w, "treffer_blech", .6f); sichern(); }
    private void gebaut() {
        baut = 0; stufe++; allen("Stufe " + stufe + "! Ab jetzt CHF " + chf(gewinn()) + " pro Minute", GOLD); AudioSystem.play(w, "erfolg", 1); Markt.get(w).melden(name + " STELLT VOR: " + produkt());
        if (stufe >= 7) Achievements.gib(w, "Industriekapitän"); if (stufe >= STUFEN) Achievements.gib(w, "Weltneuheit"); sichern();
    }
    /** Verkauft die Firma. Nur wer sie gegründet hat, kann das. */
    public void verkaufen() {
        if (!da || gastgeber != 0) return; double g = wert(); for (Teilhaber t : teilhaber) auszahlen(t, g * t.anteil, name + " verkauft");
        Markt.get(w).melden(name + " HAT EINEN NEUEN BESITZER"); leer(); sichern(); if (nummer == 0 && Netz.zusammen()) Netz.inst.sende("$C|0|W");
    }
    /** Ein Kunde ist beliefert. Gezählt wird beim Gründer. */
    void gezaehlt() { if (gastgeber != 0) Netz.inst.sende("$C|" + gastgeber + "|K"); kunden++; if (kunden >= 30) Achievements.gib(w, "Ausgeliefert"); }
    /** Nimmt den Grosskunden für die Tour, die jetzt startet. */
    void nimmGrosskunde() { if (grosskunde == 0) return; grosskunde = 0; if (gastgeber != 0) Netz.inst.sende("$C|" + gastgeber + "|B"); else sichern(); }
    /** Jemand Wichtiges bestellt: Die nächste Tour bringt dreimal so viel. */
    public void auftrag(String kunde) { if (!da) return; grosskunde = 3; if (gastgeber != 0) Netz.inst.sende("$C|" + gastgeber + "|O"); else sichern(); w.toast(kunde + " bestellt bei " + name + ". Deine nächste Lieferung bringt dreimal so viel.", 6, GOLD); }
    private void leer() { da = false; alt = null; teilhaber.clear(); stufe = kunden = minuten = grosskunde = 0; baut = 0; }

    // ---------------------------------------------------------------- Geld
    /** Zahlt jemandem Geld aus. Wer nicht da ist, bekommt es beim nächsten Besuch. */
    private void auszahlen(Teilhaber t, double g, String grund) {
        g += t.guthaben; t.guthaben = 0; if (g < 1) { t.guthaben = g; return; }
        if (t == teilhaber.first()) { w.addMoney((int) Math.min(GameWorld.MAX_GELD, Math.round(g)), grund); return; }
        Mitspieler m = da(t); if (m == null) t.guthaben = g; else Netz.inst.sende("$C|" + m.nr + "|G|" + Math.round(g) + "|" + grund);
    }
    /** Jede Minute: Alle meine Firmen zahlen zusammen aus, das gibt nur eine Meldung. */
    private void zahltag() {
        double mein = 0; int n = 0; String wer = "";
        for (Firma f : konzern) if (f.da && f.gastgeber == 0) { n++; wer = f.name; f.minuten++; mein += f.gewinn() * f.teilhaber.first().anteil; for (int i = 1; i < f.teilhaber.size; i++) f.auszahlen(f.teilhaber.get(i), f.gewinn() * f.teilhaber.get(i).anteil, "Gewinn von " + f.name); if (f.minuten >= 12) Achievements.gib(w, "Selbstläufer"); f.sendeT = 0; }
        if (n > 0) w.addMoney((int) Math.round(mein), n > 1 ? "Gewinn deiner " + n + " Firmen" : "Gewinn von " + wer);
    }

    // ---------------------------------------------------------------- Pro Bild
    private long bild;
    /** Im Handy steht die Welt still, Bau und Auszahlung sollen aber weiterlaufen, wenn ich zuschaue. */
    void zuschauen() { if (Gdx.graphics.getFrameId() - bild > 1) { long b = bild; update(w, Math.min(.1f, Gdx.graphics.getDeltaTime())); bild = b; } }
    @Override public void update(GameWorld world, float dt) {
        bild = Gdx.graphics == null ? 0 : Gdx.graphics.getFrameId();
        for (int i = fremde.size - 1; i >= 0; i--) if ((fremde.get(i).alter += dt) > 25) fremde.removeIndex(i);
        for (Firma f : konzern) f.schritt(dt);
        if ((minute -= dt) <= 0) { minute += 60; zahltag(); }
        fragenZeigen();
    }
    private void schritt(float dt) {
        if (alt != null) umrechnen();
        if (gastgeber != 0) {
            if (offenT > 0 && (offenT -= dt) <= 0) { offenT = 0; w.addMoney(offenPreis, "Ausbau hat nicht geklappt"); }
            if (baut > 0) baut = Math.max(.01f, baut - dt); if ((gastT += dt) > 20 || !Netz.zusammen()) { if (offenT > 0) { offenT = 0; w.addMoney(offenPreis, "Ausbau hat nicht geklappt"); } gastgeber = 0; ladenEigene(); } return;
        }
        if (!da) return; if (baut > 0 && (baut -= dt) <= 0) gebaut();
        if (Netz.zusammen() && (sendeT -= dt) <= 0) { sendeT = teilhaber.size > 1 ? 3 : 8; Netz.inst.sende("$C|0|N|" + nummer + "|" + schreiben()); for (Teilhaber t : teilhaber) if (t.guthaben >= 1 && t != teilhaber.first() && da(t) != null) auszahlen(t, 0, "Gewinn von " + name); }
    }
    private void allen(String t, Color c) { w.toast(name + ": " + t, 4, c); if (teilhaber.size > 1 && Netz.zusammen()) for (Teilhaber q : teilhaber) { Mitspieler m = da(q); if (m != null) Netz.inst.sende("$C|" + m.nr + "|T|" + (name + ": " + t).replace('|', ' ')); } }
    private void fragenZeigen() {
        if (fragen.size == 0 || MenuUi.isOpen() || w.player.dead || w.wantedLevel > 0 || w.paused || w.player.vehicle != null && Math.abs(w.player.vehicle.speed) > 4 || ch.blockcity.missions.MissionSystem.get(w).active != null || ch.blockcity.minigames.Minigames.get(w).isBusy() || ch.blockcity.activities.PhoneHud.istOffen()) return;
        AudioSystem.play(w, "gong", .8f); MenuUi.open(fragen.removeIndex(0));
    }

    // ---------------------------------------------------------------- Zusammen
    /** Lädt jemanden ein. Alle Teilhaber bekommen gleich viel. */
    public void einladen(Mitspieler m) { if (nummer == 0 && da && gastgeber == 0 && Netz.zusammen()) Netz.inst.sende("$C|" + m.nr + "|F|" + Math.round(100f / (teilhaber.size + 1)) + "|" + gewinn() + "|" + name); }
    /** Nimmt jemanden heraus und zahlt ihm seinen Teil vom Wert. */
    public String heraus(int i) {
        if (gastgeber != 0) { Netz.inst.sende("$C|" + gastgeber + "|R"); return "Du steigst aus"; } if (i < 1 || i >= teilhaber.size) return null; Teilhaber t = teilhaber.get(i); int g = abfindung(t); if (!w.spendMoney(g, "Abfindung für " + t.name)) return "Dafür fehlt dir Geld";
        auszahlen(t, g, "Abfindung von " + name); austritt(t); return t.name + " ist nicht mehr dabei";
    }
    public int abfindung(Teilhaber t) { return Math.round(wert() * t.anteil); }
    private void austritt(Teilhaber t) { teilhaber.removeValue(t, true); gleich(); sichern(); }
    private void gleich() { for (Teilhaber t : teilhaber) t.anteil = 1f / teilhaber.size; }

    public void lies(Mitspieler m, String[] q) {
        int an = Integer.parseInt(q[2]); if (an != 0 && an != Netz.inst.ich) return;
        switch (q[3]) {
            case "N" -> stand(m, MathUtils.clamp(i(q[4]), 0, PLAETZE - 1), q[5]);
            case "A" -> { if (gastgeber == 0 && da && finde(m.name) != null && baut <= 0 && i(q[4]) == stufe + 1) bauen(); sendeT = 0; }
            case "B" -> { if (finde(m.name) != null) { grosskunde = 0; sendeT = 0; } }
            case "O" -> { if (finde(m.name) != null) { grosskunde = 3; sendeT = 0; } }
            case "K" -> { if (gastgeber == 0 && finde(m.name) != null) kunden++; }
            case "R" -> { Teilhaber t = finde(m.name); if (gastgeber != 0 || t == null || t == teilhaber.first()) return; auszahlen(t, 0, "Gewinn von " + name); austritt(t); w.toast(m.name + " ist aus " + name + " ausgestiegen", 4, BLAU); }
            case "T" -> w.toast(q[4], 4, BLAU);
            case "G" -> w.addMoney((int) Math.max(0, Math.min(GameWorld.MAX_GELD, Long.parseLong(q[4]))), q[5]);
            case "F" -> {
                MenuPanel k = new MenuPanel("Einladung von " + m.name); k.text = m.name + " will die Firma " + q[6] + " mit dir teilen. Sie bringt CHF " + chf(i(q[5])) + " pro Minute, du bekommst " + MathUtils.clamp(i(q[4]), 1, 50) + " % davon. Das kostet dich nichts." + (da ? "\nDein erster Platz ist schon mit deiner eigenen Firma besetzt. Verkaufe sie zuerst." : "");
                if (!da) k.add("Mitmachen", "GRATIS", pp -> { MenuUi.close(); Netz.inst.sende("$C|" + m.nr + "|J"); }); k.add(da ? "Schliessen" : "Nein danke", null, pp -> MenuUi.close()); if (fragen.size < 3) fragen.add(k);
            }
            case "J" -> { if (!da || gastgeber != 0 || finde(m.name) != null) return; Teilhaber t = new Teilhaber(); t.name = m.name; teilhaber.add(t); gleich(); allen(m.name + " ist jetzt dabei. Jeder bekommt gleich viel", GOLD); sichern(); }
            case "W" -> { for (int i = fremde.size - 1; i >= 0; i--) if (fremde.get(i).nr == m.nr && fremde.get(i).slot == 0) fremde.removeIndex(i); if (gastgeber == m.nr) gastT = 99; }
            default -> { }
        }
    }
    private void stand(Mitspieler m, int nr, String roh) {
        String[] t = roh.split(";", -1); if (!t[0].equals("2")) return; Fremd f = null; for (Fremd q : fremde) if (q.nr == m.nr && q.slot == nr) f = q; if (f == null) { f = new Fremd(); f.nr = m.nr; f.slot = nr; fremde.add(f); }
        f.alter = 0; f.name = stil(i(t[1]), i(t[2])); f.farbe = i(t[3]); f.platz = i(t[4]); f.sektor = i(t[5]); f.stufe = i(t[6]); if (nr != 0) return;
        if (!roh.contains("~" + meinName() + "^")) { if (gastgeber == m.nr) { gastgeber = 0; ladenEigene(); w.toast("Du gehörst nicht mehr zur Firma", 3, ROT); } return; }
        if (da && gastgeber == 0) return; // ich habe schon eine eigene
        boolean neu = gastgeber != m.nr; gastgeber = m.nr; gastT = 0; lesen(roh); if (offenT > 0 && (stufe >= offenStufe || baut > 0)) offenT = 0; if (neu) w.toast("Du bist jetzt bei " + name + " dabei", 4, GOLD);
    }

    // ---------------------------------------------------------------- Schreiben und Lesen
    private static int i(String s) { return Integer.parseInt(s); } private static double d(String s) { return Double.parseDouble(s); }
    private String schreiben() {
        StringBuilder b = new StringBuilder("2"); for (int x : new int[]{vorne, hinten, farbe, platz, sektor, stufe, MathUtils.ceil(Math.max(0, baut)), grosskunde, kunden, minuten}) b.append(';').append(x); b.append(';');
        for (Teilhaber t : teilhaber) b.append('~').append(t.name.replace(';', ' ').replace('^', ' ').replace('~', ' ')).append('^').append(Math.round(t.anteil * 1e5) / 1e5).append('^').append(Math.round(t.guthaben)); return b.toString();
    }
    private void lesen(String s) {
        leer(); if (s == null || !s.startsWith("2;")) return; String[] t = s.split(";", -1);
        vorne = i(t[1]); hinten = i(t[2]); name = stil(vorne, hinten); farbe = i(t[3]); platz = i(t[4]); sektor = MathUtils.clamp(i(t[5]), 0, Markt.N - 1); stufe = MathUtils.clamp(i(t[6]), 1, STUFEN); baut = i(t[7]); grosskunde = i(t[8]); kunden = i(t[9]); minuten = i(t[10]); leute(t[11]); da = teilhaber.size > 0;
    }
    private void leute(String s) { for (String x : s.split("~")) if (!x.isEmpty()) { String[] q = x.split("\\^"); Teilhaber h = new Teilhaber(); h.name = q[0]; h.anteil = (float) d(q[1]); h.guthaben = d(q[2]); teilhaber.add(h); } }

    // ---------------------------------------------------------------- Umstieg von Version 4.6 und älter
    private static final int[] ALT_BAU = {60000, 90000, 110000, 45000, 50000, 140000, 900000}, ALT_LINIE = {260, 210, 190, 120, 230, 80, 60, 280, 420, 110};
    /** Macht aus einer alten Firma die passende Stufe. Was sie mehr wert war, zahle ich aus, Häuser und Läden gehen an den Gründer. */
    private void umrechnen() {
        String[] t = alt.split(";", -1); alt = null;
        try {
            leer(); vorne = i(t[1]); hinten = i(t[2]); name = stil(vorne, hinten); farbe = i(t[3]); platz = i(t[4]); minuten = i(t[5]); double x = d(t[6]) - d(t[7]);
            String[] q = t[9].split(","); for (int k = 0; k < BAUTEN; k++) for (int j = 0; j < i(q[k]); j++) x += ALT_BAU[k] * Math.pow(1.95, j) * .7;
            q = t[14].split(","); double g = 0; int n = Math.min(6, Math.max(1, minuten)); for (int k = 0; k < n; k++) g += d(q[23 - k]) / n; x += 14 * Math.max(0, g);
            boolean erst = true; for (String z : t[16].split("/")) if (!z.isEmpty()) { q = z.split(","); if (erst) sektor = i(q[0]); erst = false; x += i(q[2]) * ALT_LINIE[i(q[0])] * 600.0; }
            leute(t[17]); x += d(t[20].split(",")[3]); q = t[21].split(","); for (int k = 0; k < Math.min(q.length, Boerse.N); k++) if (!q[k].isEmpty()) x += d(q[k]) * Boerse.get(w).wert(k);
            stufe = 1; da = teilhaber.size > 0; while (stufe < STUFEN && bezahlt(stufe + 1) * .6 <= x) stufe++; double rest = Math.max(0, x - wert()); if (rest >= 1) for (Teilhaber h : teilhaber) auszahlen(h, rest * h.anteil, name + " umgestellt");
            for (String b : t[22].split(",")) if (b.startsWith("h:")) { for (HomeSystem.Home h : HomeSystem.get(w).homes) if (h.id.equals(b.substring(2))) h.owned = true; } else if (b.startsWith("g:")) { Grundbuch.Objekt o = Grundbuch.get(w).finde(b.substring(2)); if (o != null) Grundbuch.get(w).uebernehmen(o); }
            HomeSystem.get(w).schilder(); w.toast(name + " ist jetzt viel einfacher: Stufe " + stufe + ", CHF " + chf(gewinn()) + " pro Minute.", 8, GOLD); sichern();
        } catch (RuntimeException e) { System.out.println("[FIRMA] Alter Stand unlesbar: " + e); leer(); }
    }

    // ---------------------------------------------------------------- Prüfläufe
    public void debugStufe(int s) { stufe = MathUtils.clamp(s, 1, STUFEN); baut = 0; sendeT = 0; }
    public void debugMinute(float s) { erste(w).minute = s; }
    public void debugAlt(String s) { alt = s; }
    @Override public void render3d(GameWorld world, ch.blockcity.render.RenderContext ctx) { }
}
