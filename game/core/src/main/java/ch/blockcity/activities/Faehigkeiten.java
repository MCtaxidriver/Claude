package ch.blockcity.activities;

import ch.blockcity.GameWorld;
import ch.blockcity.combat.WeaponSystem;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Player;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.systems.GameListener;
import ch.blockcity.systems.GameSystem;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Vector3;

/**
 * Fähigkeiten ohne Obergrenze. Ich werde besser in dem, was ich tue, oder zahle für ein Training.
 * Jede Stufe braucht etwas mehr Erfahrung als die letzte. Tempo und Sprung nähern sich einer Grenze, sonst wäre das Spiel
 * irgendwann unspielbar. Schaden, Leben und Geld wachsen immer weiter.
 */
public final class Faehigkeiten implements GameSystem, GameListener {
    public static final int AUSDAUER = 0, SPRUNG = 1, HERZ = 2, HAUT = 3, HEILUNG = 4, KRAFT = 5, SCHUETZE = 6, NACHLADEN = 7, FAHRER = 8, SCHWIMMER = 9,
            FLIEGER = 10, HAENDLER = 11, VERMIETER = 12, ARBEITER = 13, GLUECK = 14, TARNUNG = 15, N = 16;
    public static final String[] NAME = {"AUSDAUER", "SPRUNGKRAFT", "STARKES HERZ", "PANZERHAUT", "HEILUNG", "KRAFT", "SCHÜTZE", "SCHNELLE HÄNDE", "FAHRER", "SCHWIMMER", "FLIEGER", "HÄNDLER", "VERMIETER", "ARBEITER", "GLÜCK", "TARNUNG"};
    public static final String[] WIE = {"Zu Fuss unterwegs sein", "Springen", "Schaden überleben", "Schaden einstecken", "Verletzt durchhalten", "Mit Fäusten treffen", "Mit Waffen treffen", "Nachladen", "Auto fahren", "Schwimmen", "Fliegen", "Einkaufen", "Einnahmen aus Immobilien", "Aufträge und Berufe", "Aufträge und Casino", "Der Polizei entkommen"};
    private static final int[] stufe = new int[N];
    private static final float[] xp = new float[N];
    /** Freie Punkte: je einer pro zehn Stufen insgesamt. */
    public static int punkte;
    private static int belohnt;
    private static final Color BLAU = new Color(.5f, .85f, 1f, 1);

    private final GameWorld w;
    private final Vector3 alt = new Vector3();
    private float leben = -1, ruhe; private int sterne; private boolean oben = true;

    public Faehigkeiten(GameWorld w) { this.w = w; }

    // ---------- Speicher ----------
    static void neu() { java.util.Arrays.fill(stufe, 0); java.util.Arrays.fill(xp, 0); punkte = belohnt = 0; }
    public static void leeren() { neu(); }
    public static void schreiben(Preferences p) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < N; i++) b.append(stufe[i]).append(':').append(Math.round(xp[i])).append(',');
        p.putString("koennen", b.toString()); p.putInteger("koennenP", punkte); p.putInteger("koennenB", belohnt);
    }
    public static void lesen(Preferences p) {
        neu();
        String[] q = p.getString("koennen", "").split(",");
        for (int i = 0; i < Math.min(N, q.length); i++) if (q[i].contains(":")) { String[] t = q[i].split(":"); stufe[i] = Integer.parseInt(t[0]); xp[i] = Float.parseFloat(t[1]); }
        punkte = p.getInteger("koennenP", 0); belohnt = p.getInteger("koennenB", 0);
    }

    // ---------- Wirkung ----------
    public static int stufe(int i) { return stufe[i]; }
    public static int gesamt() { int s = 0; for (int k : stufe) s += k; return s; }
    public static float brauche(int i) { return 60 + 24 * (float) Math.pow(stufe[i], 1.45); }
    public static float fortschritt(int i) { return Math.min(1, xp[i] / brauche(i)); }
    /** Nähert sich mit jeder Stufe der Grenze: halb da bei Stufe h. */
    private static float satt(int i, float grenze, float h) { return grenze * stufe[i] / (stufe[i] + h); }
    public static float tempo() { return 1 + satt(AUSDAUER, 1.1f, 28); }
    public static float sprung() { return 1 + satt(SPRUNG, .9f, 25); }
    public static float leben() { return 200 + 10 * stufe[HERZ]; }
    public static float schutz() { return 1 / (1 + .035f * stufe[HAUT]); }
    /** Leben pro Sekunde, sobald mich eine Weile niemand trifft. */
    public static float heilung() { return .5f * stufe[HEILUNG]; }
    public static float schaden(boolean faust) { return 1 + (faust ? .08f * stufe[KRAFT] : .05f * stufe[SCHUETZE]); }
    public static float nachladen() { return 1 + satt(NACHLADEN, 3, 25); }
    public static float fahrer() { return 1 + satt(FAHRER, .55f, 35); }
    public static float schwimmer() { return 1 + satt(SCHWIMMER, 2.2f, 20); }
    public static float flieger() { return 1 + satt(FLIEGER, 1, 30); }
    public static float rabatt() { return satt(HAENDLER, .5f, 35); }
    public static float vermieter() { return 1 + .04f * stufe[VERMIETER]; }
    public static float arbeiter() { return 1 + .05f * stufe[ARBEITER]; }
    public static float glueck() { return satt(GLUECK, .6f, 30); }
    public static float tarnung() { return 1 + .06f * stufe[TARNUNG]; }

    private static int pz(float f) { return Math.round((f - 1) * 100); }
    public static String wirkung(int i) {
        return switch (i) {
            case AUSDAUER -> "Lauftempo +" + pz(tempo()) + " %";
            case SPRUNG -> "Sprunghöhe +" + pz(sprung() * sprung()) + " %";
            case HERZ -> Math.round(leben()) + " Lebenspunkte";
            case HAUT -> Math.round((1 - schutz()) * 100) + " % weniger Schaden";
            case HEILUNG -> stufe[i] == 0 ? "Heilt von selbst" : "Heilt " + Math.round(heilung() * 10) / 10f + " pro Sekunde";
            case KRAFT -> "Schläge +" + pz(schaden(true)) + " %";
            case SCHUETZE -> "Waffenschaden +" + pz(schaden(false)) + " %";
            case NACHLADEN -> "Nachladen +" + pz(nachladen()) + " % schneller";
            case FAHRER -> "Autotempo +" + pz(fahrer()) + " %";
            case SCHWIMMER -> "Schwimmen +" + pz(schwimmer()) + " %, länger Luft";
            case FLIEGER -> "Jetpack und Fluganzug +" + pz(flieger()) + " %";
            case HAENDLER -> Math.round(rabatt() * 100) + " % Rabatt überall";
            case VERMIETER -> "Einnahmen +" + pz(vermieter()) + " %";
            case ARBEITER -> "Lohn +" + pz(arbeiter()) + " %";
            case GLUECK -> Math.round(glueck() * 100) + " % Chance auf doppelten Lohn";
            default -> "Fahndung endet +" + pz(tarnung()) + " % schneller";
        };
    }

    // ---------- Lernen ----------
    private static Faehigkeiten inst;
    public static void lerne(int i, float menge) {
        if (menge <= 0) return;
        xp[i] += Math.min(menge, 400);
        while (xp[i] >= brauche(i)) { xp[i] -= brauche(i); auf(i); }
    }
    private static void auf(int i) {
        stufe[i]++;
        Faehigkeiten f = inst;
        if (f != null) {
            f.w.toast(NAME[i] + " STUFE " + stufe[i] + ": " + wirkung(i), 3, BLAU);
            ch.blockcity.audio.AudioSystem.play(f.w, "ding", .8f);
        }
        while (gesamt() / 10 > belohnt) { belohnt++; punkte++; if (f != null) f.w.toast("Fähigkeitspunkt erhalten. Setz ihn am Handy ein, App FÄHIGKEITEN.", 4, new Color(1, .85f, .25f, 1)); }
    }
    public static int trainingspreis(int i) { return (int) Math.min(50000000L, Math.round((400 + 260 * Math.pow(stufe[i], 1.7)) / 50) * 50L); }
    public static boolean trainieren(GameWorld w, int i) {
        if (punkte > 0) { punkte--; auf(i); return true; }
        if (w.money < trainingspreis(i)) return false;
        w.money -= trainingspreis(i); auf(i);
        return true;
    }
    /** Zuschlag auf jeden Lohn aus Aufträgen und Berufen. */
    public static int lohn(int betrag) {
        lerne(ARBEITER, 12 + betrag / 60f); lerne(GLUECK, 8);
        float mehr = betrag * (arbeiter() - 1);
        if (com.badlogic.gdx.math.MathUtils.random() < glueck()) mehr += betrag;
        return Math.round(mehr);
    }

    @Override public void update(GameWorld world, float dt) {
        inst = this;
        Player p = w.player;
        p.maxHealth = Math.max(1, leben());
        if (leben < 0) { leben = p.health; alt.set(p.pos); if (p.health >= 200) p.health = p.maxHealth; }
        float weg = Vector3.dst(p.pos.x, 0, p.pos.z, alt.x, 0, alt.z);
        if (weg < 14 && !p.dead) {
            if (p.vehicle != null) { Vehicle v = p.vehicle; if (v.isAircraft()) lerne(FLIEGER, weg * .012f); else lerne(FAHRER, weg * .016f); }
            else if (p.swimming) lerne(SCHWIMMER, weg * .3f);
            else if (p.duese || ch.blockcity.world.Falke.fliegt()) lerne(FLIEGER, weg * .02f);
            else lerne(AUSDAUER, weg * .055f);
        }
        alt.set(p.pos);
        if (oben && !p.onGround && p.vel.y > 5 && p.vehicle == null) lerne(SPRUNG, 2.2f);
        oben = p.onGround;
        if (p.health < leben - .5f) { float d = Math.min(120, leben - p.health); lerne(HERZ, d * .35f); lerne(HAUT, d * .4f); ruhe = 5; }
        if ((ruhe -= dt) <= 0 && !p.dead && p.health < p.maxHealth) { lerne(HEILUNG, dt * .5f); p.health = Math.min(p.maxHealth, p.health + heilung() * dt); }
        leben = p.health;
        if (w.wantedLevel == 0 && sterne > 0 && !p.dead) lerne(TARNUNG, 25 * sterne);
        sterne = w.wantedLevel;
    }
    public static void getroffen(GameWorld w, float schaden, Actor wen) {
        WeaponSystem ws = WeaponSystem.get(w);
        boolean faust = ws == null || ws.current <= ch.blockcity.combat.Weapon.BAT;
        lerne(faust ? KRAFT : SCHUETZE, Math.min(12, .4f + schaden * .1f));
    }
    /** Schadensfaktor des Spielers, je nachdem was er in der Hand hat. */
    public static float schaden(GameWorld w) { WeaponSystem ws = WeaponSystem.get(w); return schaden(ws == null || ws.current <= ch.blockcity.combat.Weapon.BAT); }
    @Override public void onMoneyChanged(GameWorld world, int delta) { if (delta < 0) lerne(HAENDLER, Math.min(150, 2 + (float) Math.sqrt(-delta) * .5f)); }
    @Override public void render3d(GameWorld world, ch.blockcity.render.RenderContext ctx) { }
}
