package ch.blockcity.betrieb;

import ch.blockcity.city.CityMap;
import ch.blockcity.npc.Tiere;
import ch.blockcity.world.Lichter;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;

/** Ein Bauernhof mit Feld, Weide, Käserei und bis zu vier Angestellten. Mit allen vieren läuft er von selber, auch wenn ich weit weg bin. */
public final class Hof {
    public static final int FAHRER = 0, MELKERIN = 1, KAESER = 2, CHAUFFEURIN = 3;
    /** Anstellen kostet einmal, der Lohn geht jede Minute weg. Pro Laib bekommt die Chauffeurin etwas weniger, als ich am Bahnhof selber bekäme. */
    public static final int ANSTELLEN = 4000, LOHN = 20, PRO_LAIB = 150, KESSEL_MAX = 4; static final float FELD = 5, NACHWACHSEN = 210, PAUSE = 58, WENDE = 3, TEMPO = 2.4f;

    public final int nr, preis, FX, FZ, kuehe; public final String name;
    /** Tür, Käserei, Feldecke, Weide, Abstellplatz für Traktor und Lieferwagen, alles in Weltmass. */
    public float X, Z, Y, tx, tz, kx, kz, fx, fz, wx0, wz0, wx1, wz1, px, pz, lx, lz;
    public boolean mein; public int milch, heu, laibe, dabei, stufe, verkauft; public float reift; public final boolean[] da = new boolean[4]; public boolean streik;
    final float[][] feld; final float[] voll; final Tiere.Tier[] kuh;
    /** Der Angestellte auf dem Traktor: Reihe, Richtung und Zeit in der Phase (warten, wenden, fahren). */
    int reihe, phase; float phaseT; private float melkT, lieferT, lohnT; int melkt = -1, melkZiel = -1; float melkRest;
    ModelInstance schild; Array<ModelInstance> licht; final Array<ch.blockcity.world.Statist> leute = new Array<>(); int leuteStand = -1; float rx, rz, ryaw, rollt;

    Hof(int nr, String name, int preis, int fx, int fz, int kuehe) { this.nr = nr; this.name = name; this.preis = preis; FX = fx; FZ = fz; this.kuehe = kuehe; feld = new float[fz][fx]; voll = new float[kuehe]; kuh = new Tiere.Tier[kuehe]; for (float[] f : feld) java.util.Arrays.fill(f, 1); java.util.Arrays.fill(voll, 1); for (int i = 0; i < kuehe; i++) { kuh[i] = new Tiere.Tier(); kuh[i].art = Tiere.KUH; } }

    // ---------------------------------------------------------------- Speichern
    private String k(String n) { return nr == 0 ? n : n + "_" + nr; }
    void lade(Preferences p) { mein = p.getBoolean(k("mein"), false); milch = p.getInteger(k("milch"), 0); heu = p.getInteger(k("heu"), 0); laibe = p.getInteger(k("laibe"), 0); dabei = p.getInteger(k("dabei"), 0); stufe = MathUtils.clamp(p.getInteger(k("stufe"), 0), 0, KESSEL_MAX); verkauft = p.getInteger(k("verkauft"), 0); reift = p.getFloat(k("reift"), 0); int l = p.getInteger(k("leute"), 0); for (int i = 0; i < 4; i++) da[i] = (l >> i & 1) == 1; }
    void merke(Preferences p) { int l = 0; for (int i = 0; i < 4; i++) if (da[i]) l |= 1 << i; p.putBoolean(k("mein"), mein); p.putInteger(k("milch"), milch); p.putInteger(k("heu"), heu); p.putInteger(k("laibe"), laibe); p.putInteger(k("dabei"), dabei); p.putInteger(k("stufe"), stufe); p.putInteger(k("verkauft"), verkauft); p.putFloat(k("reift"), reift); p.putInteger(k("leute"), l); }

    // ---------------------------------------------------------------- Rechnen
    public int angestellte() { int n = 0; for (boolean b : da) if (b) n++; return n; }
    public int proKessel() { return 2 + stufe; }
    public int kesselpreis() { return 15000 * (stufe + 1); }
    /** 70 Prozent von allem, was im Hof steckt, wie bei den Häusern. */
    public int verkaufswert() { int e = preis; for (int i = 0; i < stufe; i++) e += 15000 * (i + 1); return e / 10 * 7; }
    float zyklus() { return PAUSE + WENDE + (FX * FELD + 6) / TEMPO; }
    /** Was der Hof ohne mich in einer Minute bringt, Löhne schon weg. */
    public int proMinute() {
        if (!mein) return 0; float g = -LOHN * angestellte(); if (da[FAHRER]) g += 35 * Math.min(FX * 60 / zyklus(), FX * FZ * 60 / NACHWACHSEN);
        if (da[MELKERIN] && da[KAESER] && da[CHAUFFEURIN]) { boolean futter = da[FAHRER] || heu > 20; float liter = futter ? Math.min(6, kuehe * 60 / 70f) * 8.5f : kuehe * 60 / 90f * 5.4f; g += Math.min(1, liter / 20) * proKessel() * PRO_LAIB; } return Math.round(g / 10) * 10;
    }

    /** Was er mit allen vier Angestellten brächte. */
    public int mitAllen() { boolean[] alt = da.clone(); java.util.Arrays.fill(da, true); int g = proMinute(); System.arraycopy(alt, 0, da, 0, 4); return g; }

    /** Eine Runde Alltag. Gibt zurück, wie viel Geld gerade hereinkam oder als Lohn wegging. */
    int lauf(int kasse, float dt, Runnable fertig) {
        for (float[] f : feld) for (int i = 0; i < FX; i++) if (f[i] < 1) f[i] = Math.min(1, f[i] + dt / NACHWACHSEN); for (int i = 0; i < kuehe; i++) voll[i] = Math.min(1, voll[i] + dt / (heu > 0 ? 70 : 150)); if (reift > 0 && (reift -= dt) <= 0) { laibe += proKessel(); reift = 0; fertig.run(); }
        int n = angestellte(), geld = 0; if (n == 0) { streik = false; return 0; } if ((lohnT += dt) >= 60 || streik && kasse >= n * LOHN) { lohnT = 0; streik = kasse < n * LOHN; if (!streik) geld -= n * LOHN; } if (streik) return geld;
        if (da[FAHRER]) geld += traktor(dt); if (da[KAESER] && reift <= 0 && milch >= 20) { milch -= 20; reift = 60; }
        if (da[MELKERIN]) { if (melkZiel >= 0) { if ((melkRest -= dt) <= 0) { if (melkt != melkZiel && voll[melkZiel] > .5f && milch < 200) melke(melkZiel); melkZiel = -1; } } else if ((melkT += dt) > 3 && milch < 200) { int b = -1; for (int i = 0; i < kuehe; i++) if (i != melkt && voll[i] > .6f && (b < 0 || voll[i] > voll[b])) b = i; if (b >= 0) { melkZiel = b; melkRest = 7; melkT = 0; } } }
        if (da[CHAUFFEURIN] && (lieferT += dt) >= 60) { lieferT = 0; if (laibe > 0) { geld += laibe * PRO_LAIB; verkauft += laibe; laibe = 0; } } return geld;
    }
    int melke(int i) { int l = Math.round(3 + 4 * voll[i]) + (heu > 0 ? 2 : 0); milch += l; if (heu > 0) heu--; voll[i] = 0; return l; }
    /** Der Fahrer mäht Reihe um Reihe hin und zurück und macht am Rand Pause. */
    private int traktor(float dt) {
        phaseT += dt; float lang = FX * FELD + 6; boolean hin = reihe % 2 == 0; int geld = 0; float x0 = fx - 3, x1 = fx + FX * FELD + 3, z = fz + (reihe + .5f) * FELD;
        if (phase == 0) { rx = hin ? x0 : x1; rz = z; ryaw = hin ? MathUtils.HALF_PI : -MathUtils.HALF_PI; if (phaseT > PAUSE) { phase = 1; phaseT = 0; } }
        else if (phase == 1) { float t = Math.min(1, phaseT * TEMPO / lang); rx = hin ? x0 + lang * t : x1 - lang * t; rz = z; ryaw = hin ? MathUtils.HALF_PI : -MathUtils.HALF_PI; rollt = TEMPO; int i = MathUtils.floor((rx + (hin ? 2.4f : -2.4f) - fx) / FELD); if (i >= 0 && i < FX && feld[reihe][i] > .95f) { feld[reihe][i] = 0; if (heu < 99) heu++; geld += 35; } if (t >= 1) { phase = 2; phaseT = 0; } }
        else { int n = (reihe + 1) % FZ; boolean neu = n == 0; float t = Math.min(1, phaseT / (neu ? WENDE * 4 : WENDE)), s = t * t * (3 - 2 * t); float ende = hin ? x1 : x0, start = n % 2 == 0 ? x0 : x1, zn = fz + (n + .5f) * FELD; rx = MathUtils.lerp(ende, start, s) + (hin ? 2.2f : -2.2f) * MathUtils.sin(t * MathUtils.PI) * (neu ? 0 : 1); rz = MathUtils.lerp(z, zn, s); float a = hin ? MathUtils.HALF_PI : -MathUtils.HALF_PI, b = n % 2 == 0 ? MathUtils.HALF_PI : -MathUtils.HALF_PI; ryaw = neu ? MathUtils.PI : MathUtils.lerp(a, a > b ? a - MathUtils.PI : a + MathUtils.PI, s) + (hin ? -1 : 1) * 0; rollt = TEMPO; if (t >= 1) { reihe = n; phase = 0; phaseT = 0; } }
        if (phase == 0) rollt = 0; return geld;
    }
    boolean imBild(float x, float z, float weit) { return (x - X) * (x - X) + (z - Z) * (z - Z) < weit * weit; }
}
