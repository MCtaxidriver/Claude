package ch.blockcity.economy;

import ch.blockcity.GameWorld;
import ch.blockcity.systems.GameSystem;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;

/** Börse mit elf erfundenen Firmen, Lotto mit täglicher Ziehung und das Tagesgeschenk für jeden Tag, an dem ich spiele. */
public final class Boerse implements GameSystem {
    public static final String PREFS = "blockcity-boerse";
    public static final String[] FIRMA = {"BRÜNIG MOTOREN", "KÄSE UNION", "ALPENBAHN", "FALKE AEROSPACE", "SEEBURG BANK", "NEBEL ENERGIE", "SILIZIA CHIPS", "MORGARTEN WEHR", "RHYTAL PHARMA", "ZIFFERWERK UHREN", "EIGER SOFTWARE"};
    private static final float[] BASIS = {120, 48, 85, 420, 210, 18, 310, 95, 260, 540, 64}, UNRUHE = {.0072f, .0036f, .0048f, .0156f, .006f, .024f, .0132f, .0084f, .006f, .0072f, .012f};
    /** Gebühr beim Kaufen und beim Verkaufen. Ohne sie wäre ständiges Hin und Her die beste Geldquelle im Spiel. */
    public static final float GEBUEHR = .01f;
    /** Dividende pro Spieltag, Anteil vom Kurs. */
    public static final float[] DIVIDENDE = {.01f, .02f, .015f, 0, .018f, 0, .004f, .02f, .016f, .012f, 0};
    /** Branche nach {@link Markt}, -1 ist die Bank. */
    public static final int[] SEKTOR = {Markt.AUTOS, Markt.ESSEN, Markt.BAU, Markt.RAUMFAHRT, -1, Markt.ENERGIE, Markt.CHIPS, Markt.RUESTUNG, Markt.PHARMA, Markt.UHREN, Markt.SOFTWARE};
    public static final int N = 11, VERLAUF = 60;
    private static final Color GOLD = new Color(1f, .85f, .25f, 1), GRUEN = new Color(.4f, 1f, .5f, 1);
    public final float[] kurs = BASIS.clone(), trend = new float[N];
    public final float[][] verlauf = new float[N][VERLAUF];
    public final int[] stueck = new int[N]; public final float[] einstand = new float[N];
    /** Stücke, die ich mit einem Tipp gekauft habe, und zu welchem Kurs. */
    private final int[] heiss = new int[N]; private final float[] heissPreis = new float[N];
    /** Lose für die nächste Ziehung und der Jackpot. */
    public int lose, jackpot = 50000; public String ziehung = "NOCH KEINE ZIEHUNG";
    public int serie; private int letzterTag;
    public String nachricht = "DIE BÖRSE IST OFFEN";
    private float takt, tag = 1200, saveT;
    private final Preferences p;
    private final GameWorld w;
    public static Boerse get(GameWorld w) { return w.system(Boerse.class); }

    public Boerse(GameWorld w) {
        this.w = w;
        p = Gdx.app == null ? null : Gdx.app.getPreferences(ch.blockcity.Worlds.prefs(PREFS));
        for (int i = 0; i < N; i++) {
            if (p != null) { kurs[i] = p.getFloat("k" + i, BASIS[i]); stueck[i] = p.getInteger("s" + i, 0); einstand[i] = p.getFloat("e" + i, 0); }
            float t = kurs[i]; for (int k = VERLAUF - 1; k >= 0; k--) { verlauf[i][k] = t; t *= 1 + (MathUtils.random() - .5f) * 2 * UNRUHE[i]; } // ein Stück Vorgeschichte
        }
        if (p != null) { lose = p.getInteger("lose", 0); jackpot = p.getInteger("jackpot", 50000); serie = p.getInteger("serie", 0); letzterTag = p.getInteger("tag", 0); }
    }
    private void sichern() {
        if (p == null || ch.blockcity.debug.TestScenario.env() != null) return;
        for (int i = 0; i < N; i++) { p.putFloat("k" + i, kurs[i]); p.putInteger("s" + i, stueck[i]); p.putFloat("e" + i, einstand[i]); }
        p.putInteger("lose", lose); p.putInteger("jackpot", jackpot); p.putInteger("serie", serie); p.putInteger("tag", letzterTag); p.flush();
    }

    public int preis(int i, int n) { return (int) Math.min(GameWorld.MAX_GELD, Math.ceil((double) kurs[i] * n * (1 + GEBUEHR))); }
    public long depot() { long s = 0; for (int i = 0; i < N; i++) s += (long) (kurs[i] * stueck[i]); return s; }
    /** Kauft n Stück, bei n = 0 so viele wie möglich. */
    public boolean kaufen(int i, int n) {
        if (n == 0) n = (int) Math.min(HOECHSTENS, w.money / Math.max(1, kurs[i] * (1 + GEBUEHR) + .01f));
        n = Math.min(n, HOECHSTENS - stueck[i]);
        if (n <= 0 || w.money < preis(i, n)) return false;
        w.money -= preis(i, n);
        if (Markt.get(w).insider(i)) { heissPreis[i] = (heissPreis[i] * heiss[i] + kurs[i] * n) / (heiss[i] + n); heiss[i] += n; }
        einstand[i] = (einstand[i] * stueck[i] + kurs[i] * n) / (stueck[i] + n); stueck[i] += n; sichern();
        return true;
    }
    public int verkaufen(int i, int n) {
        if (n == 0) n = stueck[i];
        n = Math.min(n, stueck[i]);
        if (n <= 0) return 0;
        int g = (int) Math.min(GameWorld.MAX_GELD, (double) kurs[i] * n * (1 - GEBUEHR));
        stueck[i] -= n; w.addMoney(g, FIRMA[i] + " verkauft");
        if (g - einstand[i] * n > 50000) ch.blockcity.missions.Achievements.gib(w, "Börsenfuchs");
        int h = Math.min(n, heiss[i]);
        if (h > 0) { heiss[i] -= h; Markt.get(w).insiderGewinn((long) ((kurs[i] - heissPreis[i]) * h), 0); }
        if (Markt.get(w).insider(i) && stoesse[i] < 0) Markt.get(w).insiderGewinn((long) (kurs[i] * n * .12f), 0); // vor schlechten Nachrichten abgestossen
        if (stueck[i] == 0) einstand[i] = 0;
        sichern();
        return g;
    }
    public static final int LOSPREIS = 100;
    public boolean los(int n) { if (!w.spendMoney(LOSPREIS * n, "Lotto")) return false; lose += n; jackpot = Math.min(50000000, jackpot + 5 * n); sichern(); return true; }

    /** Was von einer bekannten Meldung zu erwarten ist, für die Aufsicht. */
    private final float[] stoesse = new float[N];
    /** Kurssprung durch eine Meldung. Fast alles passiert sofort, wer erst danach kauft, ist zu spät. */
    public void stoss(int i, float staerke) { trend[i] += staerke * (.05f + UNRUHE[i]); schreiben(i, 1 + staerke * .9f); }
    /** Alle Firmen einer Branche. */
    public void branche(int sektor, float staerke) { for (int i = 0; i < N; i++) if (SEKTOR[i] == sektor) stoss(i, staerke); }
    /** Zinsschritt: Banken freuen sich über hohe Zinsen, alle anderen nicht. */
    public void zins(float um) { for (int i = 0; i < N; i++) trend[i] += SEKTOR[i] < 0 ? um * .05f : -um * .03f; }
    private void schreiben(int i, float mal) { kurs[i] = MathUtils.clamp(kurs[i] * mal, BASIS[i] * .08f, BASIS[i] * 12); }
    /** Fairer Wert: Grundwert mal Nachfrage der Branche. */
    private float fair(int i) { Markt m = Markt.get(w); return m == null ? BASIS[i] : BASIS[i] * (SEKTOR[i] < 0 ? .8f + m.leitzins * .12f : (float) Math.pow(m.nachfrage[SEKTOR[i]], .8)); }
    /** Börsenwert einer Firma, für Übernahmen. */
    public long wert(int i) { return (long) (kurs[i] * AKTIEN); }
    /** Mehr als zehn Prozent einer Firma verkauft mir niemand, sonst wächst grosses Geld von allein ins Endlose. */
    public static final int AKTIEN = 400000, HOECHSTENS = AKTIEN / 10;
    @Override public void update(GameWorld world, float dt) {
        if ((takt -= dt) <= 0) {
            takt = 5;
            for (int i = 0; i < N; i++) {
                float zug = (float) Math.log(fair(i) / kurs[i]) * .008f; // auf lange Sicht zurück zum fairen Wert
                schreiben(i, 1 + trend[i] + zug + (MathUtils.random() - .5f) * 2 * UNRUHE[i]);
                trend[i] *= .8f;
                System.arraycopy(verlauf[i], 1, verlauf[i], 0, VERLAUF - 1); verlauf[i][VERLAUF - 1] = kurs[i];
            }
        }
        java.util.Arrays.fill(stoesse, 0);
        for (Markt.Meldung q : Markt.get(w).kommt) if (q.bekannt && q.firma >= 0) stoesse[q.firma] = q.staerke;
        if ((tag -= dt) <= 0) { tag = 1200; feierabend(); }
        if ((saveT += dt) > 45) { saveT = 0; sichern(); }
        geschenk();
    }
    /** Einmal pro Spieltag: Dividenden und Ziehung. */
    private void feierabend() {
        long d = 0;
        for (int i = 0; i < N; i++) d += (long) (kurs[i] * stueck[i] * DIVIDENDE[i]);
        if (d > 0) w.addMoney((int) Math.min(GameWorld.MAX_GELD, d), "Dividenden");
        if (lose == 0) return;
        int gewinn = 0, treffer = 0;
        for (int k = 0; k < Math.min(lose, 2000); k++) {
            float r = MathUtils.random();
            if (r < .0004f) { gewinn = Math.min(GameWorld.MAX_GELD, gewinn + jackpot); jackpot = 50000; treffer++; ch.blockcity.missions.Achievements.gib(w, "Lottokönig"); w.toast("JACKPOT!", 8, GOLD); }
            else if (r < .006f) { gewinn += 5000; treffer++; } else if (r < .05f) { gewinn += 500; treffer++; } else if (r < .2f) { gewinn += 150; treffer++; }
        }
        ziehung = lose + (lose == 1 ? " LOS, " : " LOSE, ") + treffer + (treffer == 1 ? " TREFFER, CHF " : " TREFFER, CHF ") + gewinn;
        w.toast("LOTTO: " + ziehung, 5, gewinn > 0 ? GRUEN : Color.LIGHT_GRAY);
        if (gewinn > 0) w.addMoney(gewinn, "Lotto");
        lose = 0; sichern();
    }
    public int bisZiehung() { return Math.max(1, MathUtils.ceil(tag / 60)); }
    /** Test: Ziehung sofort. */
    public void debugTag() { feierabend(); }

    private float wart = 25;
    /** Jeden echten Tag ein Geschenk, an aufeinanderfolgenden Tagen immer grösser. */
    private void geschenk() {
        if (wart <= 0 || (wart -= com.badlogic.gdx.Gdx.graphics.getDeltaTime()) > 0) return;
        int heute = (int) (com.badlogic.gdx.utils.TimeUtils.millis() / 86400000L);
        if (heute <= letzterTag || ch.blockcity.debug.TestScenario.env() != null) return;
        if (MenuUi.isOpen() || w.player.dead || ch.blockcity.ui.Tutorial.sichtbar) { wart = 5; return; }
        serie = heute == letzterTag + 1 ? serie + 1 : 1; letzterTag = heute;
        int g = Math.min(50000, 1000 + 1500 * (serie - 1));
        MenuPanel m = new MenuPanel("Tagesgeschenk");
        m.text = "Tag " + serie + " in Folge. Morgen gibt es noch mehr.";
        m.add("Auspacken", MenuUi.chf(g), pp -> MenuUi.close());
        w.addMoney(g, "Tagesgeschenk");
        MenuUi.open(m); sichern();
    }
    @Override public void render3d(GameWorld world, ch.blockcity.render.RenderContext ctx) { }
}
