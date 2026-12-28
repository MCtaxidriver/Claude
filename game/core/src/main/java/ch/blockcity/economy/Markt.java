package ch.blockcity.economy;

import ch.blockcity.GameWorld;
import ch.blockcity.netz.Mitspieler;
import ch.blockcity.netz.Netz;
import ch.blockcity.systems.GameSystem;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;

/**
 * Die Wirtschaft im Hintergrund: Leitzins, Teuerung, Konjunktur, Rohstoffe und die Nachfrage in zehn Branchen.
 * Börse, Bank, Kredite und Firmen hängen alle daran. Meldungen stehen schon Minuten vorher fest, darum kann ein Tipp wirklich stimmen.
 * Eine Minute Spielzeit ist ein Monat.
 */
public final class Markt implements GameSystem {
    public static final String PREFS = "blockcity-markt";
    public static final int CHIPS = 0, RUESTUNG = 1, AUTOS = 2, UHREN = 3, PHARMA = 4, ESSEN = 5, SOFTWARE = 6, ENERGIE = 7, RAUMFAHRT = 8, BAU = 9, N = 10;
    public static final String[] BRANCHE = {"HALBLEITER", "RÜSTUNG", "AUTOS", "UHREN", "PHARMA", "KÄSE UND SCHOGGI", "SOFTWARE", "ENERGIE", "RAUMFAHRT", "BAU"};
    /** Wie stark eine Branche schwankt und wie sie auf die Konjunktur und auf den Zins reagiert. */
    private static final float[] UNRUHE = {.03f, .018f, .02f, .016f, .012f, .006f, .024f, .026f, .03f, .014f}, KONJ = {1.1f, .1f, 1, 1.2f, .2f, .2f, .8f, .6f, .5f, 1}, ZINS = {.05f, .01f, .06f, .02f, .02f, .01f, .06f, .02f, .06f, .09f};
    private static final Color GOLD = new Color(1f, .85f, .25f, 1), ROT = new Color(1f, .5f, .4f, 1), BLAU = new Color(.5f, .8f, 1f, 1);

    /** Leitzins und Teuerung in Prozent pro Jahr, Konjunktur und Rohstoffpreise um 1. */
    public float leitzins = 1.5f, teuerung = 1.4f, konjunktur = 1, rohstoff = 1, strom = 1;
    public final float[] nachfrage = new float[N], schub = new float[N];
    /** Zuschuss des Staates pro Branche als Anteil am Umsatz und Exportsperre in Monaten. */
    public final float[] foerderung = new float[N]; public final int[] sperre = new int[N];
    /** Gewinnsteuer für Firmen, Anteil. */
    public float steuer = .18f;
    public int monat, kredit, naechsterEntscheid = 6;
    public final float[] zinsVerlauf = new float[40];

    /** Eine Meldung, die noch kommt. sektor oder firma ist -1, wenn sie nicht zählen. */
    public static final class Meldung { public String text; public int sektor = -1, firma = -1; public float staerke, in; public boolean bekannt; }
    public final Array<Meldung> kommt = new Array<>();
    public final Array<String> ticker = new Array<>();
    /** Wie genau die Börsenaufsicht hinschaut, 0 bis 100, und was ich mit Tipps verdient habe. */
    public float verdacht; public long insiderGewinn; public int bussen;

    private float takt, minute = 60;
    private final GameWorld w;
    private final Preferences p;
    public static Markt get(GameWorld w) { return w.system(Markt.class); }

    public Markt(GameWorld w) {
        this.w = w;
        p = Gdx.app == null ? null : Gdx.app.getPreferences(ch.blockcity.Worlds.prefs(PREFS));
        java.util.Arrays.fill(nachfrage, 1);
        if (p != null) {
            leitzins = p.getFloat("leitzins", leitzins); teuerung = p.getFloat("teuerung", teuerung); konjunktur = p.getFloat("konjunktur", 1); rohstoff = p.getFloat("rohstoff", 1); strom = p.getFloat("strom", 1); steuer = p.getFloat("steuer", steuer);
            monat = p.getInteger("monat", 0); kredit = p.getInteger("kredit", 0); verdacht = p.getFloat("verdacht", 0); bussen = p.getInteger("bussen", 0); insiderGewinn = p.getLong("insider", 0);
            for (int i = 0; i < N; i++) { nachfrage[i] = p.getFloat("n" + i, 1); foerderung[i] = p.getFloat("f" + i, 0); sperre[i] = p.getInteger("x" + i, 0); }
        }
        java.util.Arrays.fill(zinsVerlauf, leitzins);
        ticker.add("WILLKOMMEN AM MARKT");
        while (kommt.size < 4) planen(60 + kommt.size * 70);
    }
    public void sichern() {
        if (p == null || ch.blockcity.debug.TestScenario.env() != null) return;
        p.putFloat("leitzins", leitzins); p.putFloat("teuerung", teuerung); p.putFloat("konjunktur", konjunktur); p.putFloat("rohstoff", rohstoff); p.putFloat("strom", strom); p.putFloat("steuer", steuer);
        p.putInteger("monat", monat); p.putInteger("kredit", kredit); p.putFloat("verdacht", verdacht); p.putInteger("bussen", bussen); p.putLong("insider", insiderGewinn);
        for (int i = 0; i < N; i++) { p.putFloat("n" + i, nachfrage[i]); p.putFloat("f" + i, foerderung[i]); p.putInteger("x" + i, sperre[i]); }
        p.flush();
    }

    // ---------- Meldungen ----------
    private static final String[][] FIRMENNEWS = {{"%s: REKORDGEWINN", ".09"}, {"%s STELLT NEUES MODELL VOR", ".06"}, {"GROSSAUFTRAG FÜR %s", ".08"}, {"%s KAUFT EINEN KONKURRENTEN", ".07"}, {"%s: CHEF TRITT ZURÜCK", "-.07"},
            {"RÜCKRUF BEI %s", "-.09"}, {"STREIK BEI %s", "-.06"}, {"%s ENTTÄUSCHT DIE ANLEGER", "-.05"}, {"HACKERANGRIFF AUF %s", "-.07"}};
    /** Branche, Text, Stärke. */
    private static final Object[][] BRANCHENNEWS = {
            {CHIPS, "WELTWEITER CHIPMANGEL", .5f}, {CHIPS, "ZU VIELE CHIPS AUF LAGER", -.4f}, {CHIPS, "KÜNSTLICHE INTELLIGENZ BRAUCHT NOCH MEHR CHIPS", .45f}, {RUESTUNG, "MEHRERE LÄNDER RÜSTEN AUF", .5f}, {RUESTUNG, "ABRÜSTUNGSVERTRAG IN SICHT", -.5f},
            {AUTOS, "ALLE WOLLEN NEUE AUTOS", .35f}, {AUTOS, "BENZIN WIRD TEURER", -.3f}, {UHREN, "UHREN SIND WIEDER MODE", .4f}, {UHREN, "TOURISTEN BLEIBEN AUS", -.35f}, {PHARMA, "GRIPPEWELLE IM ANMARSCH", .4f}, {PHARMA, "PATENT LÄUFT AB", -.35f},
            {ESSEN, "FONDUE ERREICHT DIE WELT", .35f}, {ESSEN, "MILCHPREIS EXPLODIERT", -.3f}, {SOFTWARE, "JEDER WILL EINE APP", .4f}, {SOFTWARE, "BLASE PLATZT, APPS SIND OUT", -.45f}, {ENERGIE, "KALTER WINTER ERWARTET", .45f}, {ENERGIE, "STAUSEEN RANDVOLL", -.35f},
            {RAUMFAHRT, "NEUER WETTLAUF ZUM MOND", .5f}, {RAUMFAHRT, "RAKETE BLEIBT AM BODEN", -.4f}, {BAU, "WOHNUNGSNOT, ES WIRD GEBAUT", .4f}, {BAU, "BAUSTELLEN STEHEN STILL", -.35f}};
    private void planen(float in) {
        Meldung m = new Meldung(); m.in = in;
        if (MathUtils.randomBoolean(.6f)) { m.firma = MathUtils.random(Boerse.N - 1); String[] n = FIRMENNEWS[MathUtils.random(FIRMENNEWS.length - 1)]; m.text = n[0].replace("%s", Boerse.FIRMA[m.firma]); m.staerke = Float.parseFloat(n[1]); }
        else { Object[] n = BRANCHENNEWS[MathUtils.random(BRANCHENNEWS.length - 1)]; m.sektor = (Integer) n[0]; m.text = (String) n[1]; m.staerke = (Float) n[2]; }
        kommt.add(m);
    }
    /** Etwas passiert in einer Branche: Nachfrage und Kurse reagieren. staerke etwa -1 bis 1. Von mir ausgelöst, sehen es auch die Freunde. */
    public void ereignis(String text, int sektor, float staerke) { ereignis(text, sektor, staerke, true); }
    private void ereignis(String text, int sektor, float staerke, boolean weiter) {
        melden(text);
        if (sektor >= 0) { schub[sektor] += staerke * .35f; nachfrage[sektor] = MathUtils.clamp(nachfrage[sektor] * (1 + staerke * .3f), .25f, 3.5f); Boerse b = Boerse.get(w); if (b != null) b.branche(sektor, staerke * .1f); }
        if (weiter && Netz.zusammen()) Netz.inst.sende("$M|" + sektor + "|" + Math.round(staerke * 100) + "|" + text.replace('|', ' '));
    }
    public void melden(String text) { ticker.insert(0, text); if (ticker.size > 12) ticker.pop(); Boerse b = Boerse.get(w); if (b != null) b.nachricht = text; }
    public void lies(Mitspieler m, String[] q) { int s = Integer.parseInt(q[2]); if (s < -1 || s >= N) return; ereignis(q[4], s, MathUtils.clamp(Integer.parseInt(q[3]) / 100f, -1.5f, 1.5f), false); w.toast(m.name + ": " + q[4], 4, m.farbe); }

    /** Verrät die nächste Meldung, die ich noch nicht kenne, oder null. */
    public Meldung tipp() {
        Meldung b = null;
        for (Meldung m : kommt) if (!m.bekannt && m.firma >= 0 && m.in > 15 && (b == null || m.in < b.in)) b = m;
        if (b == null) { planen(MathUtils.random(70, 140)); Meldung m = kommt.peek(); if (m.firma < 0) { m.sektor = -1; m.firma = MathUtils.random(Boerse.N - 1); String[] n = FIRMENNEWS[MathUtils.random(FIRMENNEWS.length - 1)]; m.text = n[0].replace("%s", Boerse.FIRMA[m.firma]); m.staerke = Float.parseFloat(n[1]); } b = m; }
        b.bekannt = true; b.staerke *= 1.8f; // was man flüstert, ist meistens gross
        return b;
    }
    /** Weiss ich etwas über diese Firma, das noch niemand weiss? */
    public boolean insider(int firma) { for (Meldung m : kommt) if (m.bekannt && m.firma == firma) return true; return false; }

    // ---------- Börsenaufsicht ----------
    /** Gewinn aus einem Geschäft mit Insiderwissen. Kleine Gewinne fallen kaum auf, grosse sofort. */
    public void insiderGewinn(long gewinn, float schutz) {
        if (gewinn <= 0) return;
        insiderGewinn += gewinn;
        long v = Math.max(200000, Grundbuch.get(w).vermoegen());
        verdacht = Math.min(130, verdacht + (6 + Math.min(70, 400f * gewinn / v) + Math.min(25, gewinn / 200000f)) * (1 - schutz));
        if (verdacht >= 100 || MathUtils.random() < verdacht * verdacht / 40000f) razzia();
        else if (verdacht > 60) w.toast("Die Börsenaufsicht stellt Fragen. Verdacht " + Math.round(verdacht) + " von 100", 5, ROT);
        else if (verdacht > 25) w.toast("Jemand hat deinen Handel notiert. Verdacht " + Math.round(verdacht) + " von 100", 4, GOLD);
        sichern();
    }
    /** Busse wird sofort abgebucht, dazu fünf Sterne. */
    public void razzia() {
        long busse = Math.max(50000, insiderGewinn * 3 / 2);
        EconomySystem es = EconomySystem.get(w);
        int bar = (int) Math.min(Math.max(0, w.money), busse); w.addMoney(-bar, "Busse der Börsenaufsicht"); busse -= bar;
        int konto = (int) Math.min(es.bank, busse); es.bank -= konto; busse -= konto;
        int rest = (int) Math.min(busse, 5000000); kredit += rest; // was fehlt, bleibe ich schuldig
        bussen++; verdacht = 35; insiderGewinn = 0;
        for (Meldung m : kommt) m.bekannt = false;
        w.wantedLevel = 5; w.reportCrime("fraud", w.player.pos, 5); w.wantedLevel = 5;
        melden("RAZZIA WEGEN INSIDERHANDEL IN BLOCK CITY");
        ch.blockcity.audio.AudioSystem.play(w, "fahndung", 1);
        w.toast("RAZZIA! Insiderhandel. Busse " + MenuUi.chf(bar + konto + rest) + " eingezogen, fünf Sterne", 9, ROT);
        sichern();
    }

    // ---------- Bank ----------
    /** Zins auf dem Konto und für private Kredite, Prozent pro Jahr. */
    public float sparzins() { return Math.max(0, leitzins * .5f); }
    public float kreditzins() { return MathUtils.clamp(leitzins + 4.5f, 5, 7); } // eine Firma ganz auf Kredit soll auf Stufe 1 gerade noch etwas übrig lassen
    /** Was der Kredit jede Minute kostet, eine Minute ist ein Monat. */
    public int zinsProMinute(long schuld) { return schuld <= 0 ? 0 : (int) Math.max(1, Math.round(schuld * (double) kreditzins() / 1200)); }
    /**
     * Was die Bank höchstens leiht: bis CHF 25'000 eigenem Guthaben noch einmal gleich viel, ab CHF 100'000 das Anderthalbfache, dazwischen steigt es gleichmässig.
     * Guthaben ist Bargeld und Konto ohne geliehenes Geld, sonst könnte ich mir endlos leihen. Wer viel Besitz hat, aber wenig Bargeld, kann ihn verpfänden.
     */
    public int kreditLimite() { return kreditLimite(0); }
    /** Die Limite, wenn ich so viel mehr eigenes Geld hätte. */
    public int kreditLimite(int mehr) { EconomySystem e = EconomySystem.get(w); return kreditLimite((long) w.money + (e == null ? 0 : e.bank) - kredit + mehr, Grundbuch.get(w).vermoegen() - kredit + mehr); }
    static int kreditLimite(long eigen, long besitz) { double faktor = 1 + .5 * MathUtils.clamp((eigen - 25000) / 75000f, 0, 1); return (int) Math.min(500000000, Math.max(Math.max(0, Math.round(eigen * faktor)), (besitz - 100000) * 3 / 5)); }
    public boolean aufnehmen(int n) { if (n <= 0 || (long) kredit + n > kreditLimite()) return false; kredit += n; w.addMoney(n, "Kredit der Bank"); sichern(); return true; }
    public int tilgen(int n) { n = Math.min(n, Math.min(kredit, Math.max(0, w.money))); if (n <= 0) return 0; kredit -= n; w.money -= n; sichern(); return n; }

    // ---------- Takt ----------
    @Override public void update(GameWorld world, float dt) {
        for (int i = kommt.size - 1; i >= 0; i--) {
            Meldung m = kommt.get(i);
            if ((m.in -= dt) > 0) continue;
            kommt.removeIndex(i);
            if (m.firma >= 0) { melden(m.text); Boerse.get(w).stoss(m.firma, m.staerke); if (m.bekannt || Boerse.get(w).stueck[m.firma] > 0) w.toast("BÖRSE: " + m.text, 4, GOLD); }
            else ereignis(m.text, m.sektor, m.staerke, false);
        }
        while (kommt.size < 4) planen(kommt.size == 0 ? 60 : MathUtils.random(90, 330));
        if ((takt -= dt) <= 0) {
            takt = 5;
            for (int i = 0; i < N; i++) {
                float ziel = 1 + (konjunktur - 1) * KONJ[i] - (leitzins - 1.5f) * ZINS[i] + schub[i]; schub[i] *= .985f;
                nachfrage[i] = MathUtils.clamp(nachfrage[i] + (ziel - nachfrage[i]) * .03f + (MathUtils.random() - .5f) * UNRUHE[i], .2f, 3.5f);
            }
            rohstoff = MathUtils.clamp(rohstoff + (1 + (konjunktur - 1) * .6f - rohstoff) * .02f + (MathUtils.random() - .5f) * .02f, .5f, 2.5f);
            strom = MathUtils.clamp(strom + (1 + (nachfrage[ENERGIE] - 1) * .5f - strom) * .04f + (MathUtils.random() - .5f) * .02f, .5f, 2.5f);
        }
        if ((minute -= dt) <= 0) { minute = 60; monat(); }
    }
    private void monat() {
        monat++;
        konjunktur = MathUtils.clamp(konjunktur + (1 - konjunktur) * .06f - (leitzins - 1.5f) * .006f + (MathUtils.random() - .5f) * .05f, .6f, 1.5f);
        teuerung = MathUtils.clamp(teuerung + ((konjunktur - 1) * 5 + (rohstoff - 1) * 4 + 1.5f - teuerung) * .12f + (MathUtils.random() - .5f) * .25f, -1.5f, 12);
        verdacht = Math.max(0, verdacht - 1.6f);
        for (int i = 0; i < N; i++) { if (sperre[i] > 0 && --sperre[i] == 0) melden("EXPORTSPERRE AUFGEHOBEN: " + BRANCHE[i]); foerderung[i] *= .985f; if (foerderung[i] < .004f) foerderung[i] = 0; }
        if (--naechsterEntscheid <= 0) { naechsterEntscheid = 6; zinsentscheid(teuerung > 2.6f ? .5f : teuerung > 1.9f ? .25f : teuerung < .3f || konjunktur < .85f ? -.25f : 0); }
        System.arraycopy(zinsVerlauf, 1, zinsVerlauf, 0, zinsVerlauf.length - 1); zinsVerlauf[zinsVerlauf.length - 1] = leitzins;
        if (kredit > 0) {
            int z = zinsProMinute(kredit);
            EconomySystem es = EconomySystem.get(w);
            if (w.money >= z) w.money -= z; else if (es.bank >= z) es.bank -= z; else { kredit = (int) Math.min(GameWorld.MAX_GELD, (long) kredit + z); w.toast("Kein Geld für den Kreditzins, die Schuld wächst", 3, ROT); }
        }
        sichern();
    }
    /** Die Nationalbank bewegt den Leitzins. */
    public void zinsentscheid(float um) {
        float alt = leitzins; leitzins = MathUtils.clamp(Math.round((leitzins + um) * 4) / 4f, -.75f, 9);
        if (leitzins == alt) { melden("NATIONALBANK LÄSST DEN LEITZINS BEI " + prozent(leitzins)); return; }
        ereignis("LEITZINS " + (leitzins > alt ? "STEIGT" : "SINKT") + " AUF " + prozent(leitzins), -1, 0, false);
        Boerse.get(w).zins(leitzins - alt);
        w.toast("Nationalbank: Leitzins jetzt " + prozent(leitzins), 4, BLAU);
    }
    public static String prozent(float f) { int z = Math.round(Math.abs(f) * 100); return (f < -.004f ? "-" : "") + z / 100 + "." + (z % 100 < 10 ? "0" : "") + z % 100 + " %"; }
    public void debugMonat() { minute = 0; }
    @Override public void render3d(GameWorld world, ch.blockcity.render.RenderContext ctx) { }
}
