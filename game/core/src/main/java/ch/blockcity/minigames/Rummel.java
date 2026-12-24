package ch.blockcity.minigames;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.missions.MarkerRenderer;
import ch.blockcity.render.RenderContext;
import ch.blockcity.ui.Hud;
import ch.blockcity.weltraum.Bau;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Vergnügungspark mit Achterbahn, Freifallturm und Kettenkarussell. Die Welt bleibt während der Fahrt sichtbar. */
public final class Rummel implements Minigames.Game {
    static final int BAHN = 0, TURM = 1, KARUSSELL = 2, PREIS = 10, N = 900;
    private static final String[] NAME = {"ACHTERBAHN", "FREIFALLTURM", "KARUSSELL"};
    /** Eingang jeder Bahn, relativ zur Mitte des Platzes. */
    private static final float[][] EIN = {{0, -23.5f}, {8, 13}, {-12, 9.5f}};
    private static final float TX = 8, TZ = 18, KX = -13, KZ = 16;
    /** Stützpunkte der Strecke: x, y, z und die Richtung, in die der Kopf zeigt. */
    private static final float[][] P = {
            {-12, 2, -19.5f, 0, 1, 0}, {0, 2, -19.5f, 0, 1, 0}, {12, 2, -19.5f, 0, 1, 0}, {22, 2.2f, -16.5f, -.3f, 1, .2f}, {27, 4, -8, 0, 1, 0}, {27, 10, 1, 0, 1, 0}, {27, 17, 10, 0, 1, 0},
            {26.5f, 23, 18, 0, 1, 0}, {22, 25, 25, -.4f, 1, -.3f}, {13, 23, 27.5f, 0, 1, -.2f}, {3, 13, 27.5f, 0, 1, 0}, {-8, 4, 27.5f, 0, 1, 0}, {-19, 4, 26, .5f, 1, -.5f}, {-26, 8, 19, 1, 1, 0}, {-27, 9, 11, .9f, 1, .3f},
            {-22, 5, 4, .4f, 1, .5f}, {-14, 2.4f, 1, 0, 1, 0}, {-4, 2.2f, 1, 0, 1, 0}, {3, 8.5f, 2, -1, 0, 0}, {-4, 15, 3, 0, -1, 0}, {-11, 8.5f, 4, 1, 0, 0}, {-4, 2.2f, 5, 0, 1, 0}, {7, 2.6f, 5.5f, 0, 1, 0},
            {16, 7, 4, -.3f, 1, -.6f}, {20, 9.5f, -3, -1, 1, 0}, {14, 8, -9.5f, -.3f, 1, .7f}, {5, 4, -10.5f, 0, 1, 0}, {-5, 8.5f, -10.5f, 0, 1, 0}, {-15, 3.5f, -10.5f, 0, 1, 0}, {-23, 4, -13, .7f, 1, -.1f}, {-22, 2.6f, -18, .5f, 1, .3f}};

    private final Minigames mg;
    private final GameWorld w;
    public float x, z;
    public boolean da;
    private float y;
    private final Vector3[] ort = new Vector3[N], kopf = new Vector3[N];
    private float lang;
    private ModelInstance platz, wagen, gondel, dreh, sitz;
    private int art;
    private float s, v, t, hoehe, uhr;
    private boolean faehrt;
    private final Vector3 a = new Vector3(), b = new Vector3(), c = new Vector3(), q = new Vector3();

    Rummel(Minigames mg) {
        this.mg = mg; w = mg.w;
        CityMap m = w.city;
        float[] o = new float[2];
        for (int[] g : new int[][]{{CityMap.cellOf(m.playerSpawn.x) - 20, CityMap.cellOf(m.playerSpawn.z) + 20}, {600, 430}, {640, 200}, {560, 560}, {640, 640}, {240, 620}}) {
            if (!Sites.find(m, CityMap.cellCenter(g[0]), CityMap.cellCenter(g[1]), 8, 8, 1, 130, -1, o)) continue;
            float tief = 1e9f, hoch = -1e9f;
            for (int i = -4; i <= 4; i++) for (int j = -4; j <= 4; j++) { float h = w.groundHeight(o[0] + i * 7.9f, o[1] + j * 7.9f, 0); tief = Math.min(tief, h); hoch = Math.max(hoch, h); }
            if (hoch - tief > .5f) continue;
            da = true; x = o[0]; z = o[1]; break;
        }
        if (System.getenv("BLOCKCITY_SCENARIO") != null) System.out.println("[RUMMEL] " + da + " " + CityMap.cellOf(x) + "," + CityMap.cellOf(z));
        strecke();
        if (!da) return;
        Sites.belegen(m, o, 8, 8, false);
        y = Sites.ground(w, x, z) - .06f;
        m.pois.add(new CityMap.PointOfInterest("park", "Vergnügungspark", x, z - 27));
        m.fest(x + TX - 1.6f, y, z + TZ - 1.6f, x + TX + 1.6f, y + 42, z + TZ + 1.6f);
        m.fest(x + KX - 1, y, z + KZ - 1, x + KX + 1, y + 9, z + KZ + 1);
        for (int i = -1; i <= 1; i += 2) { m.fest(x + i * 8 - 1.6f, y, z - 29.6f, x + i * 8 + 1.6f, y + 3, z - 26.6f); m.fest(x + i * 3.4f - .3f, y, z - 31, x + i * 3.4f + .3f, y + 6, z - 30.4f); }
        m.fest(x - 13, y, z - 22, x + 13, y + .9f, z - 20.8f); m.fest(x - 13, y, z - 18.2f, x + 13, y + .9f, z - 17);
    }

    private static float spline(float p, float q, float r, float s, float t) { return .5f * (2 * q + (r - p) * t + (2 * p - 5 * q + 4 * r - s) * t * t + (3 * q - p - 3 * r + s) * t * t * t); }

    /** Tastet die Kurve fein ab und verteilt danach die Punkte in gleichen Abständen. */
    private void strecke() {
        int n = P.length, fein = 60;
        float[][] roh = new float[n * fein + 1][7];
        for (int i = 0; i <= n * fein; i++) {
            int k = i / fein % n; float u = i % fein / (float) fein;
            float[] r = roh[i];
            for (int j = 0; j < 6; j++) r[j] = spline(P[(k + n - 1) % n][j], P[k][j], P[(k + 1) % n][j], P[(k + 2) % n][j], u);
            if (i > 0) { float[] l = roh[i - 1]; r[6] = l[6] + Vector3.dst(r[0], r[1], r[2], l[0], l[1], l[2]); }
        }
        lang = roh[n * fein][6];
        int k = 0;
        for (int i = 0; i < N; i++) {
            float d = lang * i / N;
            while (roh[k + 1][6] < d) k++;
            float u = (d - roh[k][6]) / Math.max(1e-5f, roh[k + 1][6] - roh[k][6]);
            ort[i] = new Vector3(MathUtils.lerp(roh[k][0], roh[k + 1][0], u), MathUtils.lerp(roh[k][1], roh[k + 1][1], u), MathUtils.lerp(roh[k][2], roh[k + 1][2], u));
            kopf[i] = new Vector3(roh[k][3], roh[k][4], roh[k][5]);
        }
        for (int i = 0; i < N; i++) { a.set(ort[(i + 1) % N]).sub(ort[i]).nor(); kopf[i].mulAdd(a, -kopf[i].dot(a)).nor(); }
    }
    private void bei(float weg, Vector3[] liste, Vector3 aus) {
        float f = (weg / lang % 1 + 1) % 1 * N; int i = (int) f % N;
        aus.set(liste[i]).lerp(liste[(i + 1) % N], f - (int) f);
    }

    boolean angebot(float dt) {
        uhr += dt;
        if (!da || w.wantedLevel > 0 || w.player.vehicle != null) return false;
        Vector3 p = w.player.pos;
        for (int i = 0; i < 3; i++) if (Vector3.dst2(p.x, 0, p.z, x + EIN[i][0], 0, z + EIN[i][1]) < 2.6f * 2.6f) {
            w.player.claimAction(NAME[i]);
            if (w.controls.actionPressed) { w.controls.actionPressed = false; if (w.spendMoney(PREIS, NAME[i])) { art = i; mg.startGame(this); return true; } }
        }
        return false;
    }

    @Override public void begin() { s = 11; v = 0; t = 0; hoehe = 0; faehrt = true; w.player.verreist = true; kamera(); }
    @Override public void layout(float W, float H) {}
    @Override public void onBack() { faehrt = w.player.verreist = false; mg.endGame(); }

    @Override public void update(float dt) {
        t += dt; uhr += dt;
        if (art == BAHN) {
            bei(s, ort, a); bei(s + 1, ort, b);
            boolean lift = s > lang * .1f && s < lang * .26f;
            if (lift) v = MathUtils.lerp(v, 6.5f, Math.min(1, 2.5f * dt));
            else { v += (-(b.y - a.y) * 12.5f - .012f * v * v * .25f) * dt; if (t < 4) v = Math.max(v, 5.5f * Math.min(1, t)); v = Math.max(v, 5); }
            if (s > lang * .985f) v = MathUtils.lerp(v, 3.5f, Math.min(1, 4 * dt));
            s += v * dt;
            if (s > lang + 9) ende();
        } else if (art == TURM) {
            if (t < 9) hoehe = 36 * MathUtils.clamp(t / 9, 0, 1);
            else if (t < 11) hoehe = 36;
            else { float f = t - 11; hoehe = Math.max(36 - 4.9f * f * f, f > 2.4f ? Math.max(0, 7.8f - (f - 2.4f) * 6.5f) : 0); if (f > 3.9f) ende(); }
        } else if (t > 22) ende();
        kamera();
    }
    private void ende() { if (!faehrt) return; faehrt = w.player.verreist = false; mg.endGame(); w.player.health = Math.min(w.player.maxHealth, w.player.health + 10); w.toast(art == TURM ? "Der Magen kommt gleich nach." : art == BAHN ? "Nochmal!" : "Schön war es da oben.", 2.5f); }

    private float karussellTempo() { return art == KARUSSELL && faehrt ? MathUtils.clamp(Math.min(t / 4, (22 - t) / 4), 0, 1) : .35f; }
    private void kamera() {
        Vector3 pos = w.camera.overridePos, look = w.camera.overrideLook, up = w.camera.overrideUp;
        w.camera.overrideFov = art == BAHN ? 72 + Math.min(12, v * .5f) : 70;
        if (art == BAHN) {
            bei(s, ort, a); bei(s, kopf, up); bei(s + 3.4f, ort, b); bei(s + 3.4f, kopf, c);
            pos.set(a).mulAdd(up.nor(), 1.35f).add(x, y, z); look.set(b).mulAdd(c.nor(), 1.05f).add(x, y, z);
        } else if (art == TURM) {
            pos.set(x + TX, y + 1.9f + hoehe, z + TZ - 2.6f); look.set(pos).add(0, t > 9 && t < 11.2f ? -.55f : -.15f, -1);
        } else {
            float k = karussellTempo(), w0 = winkel(), r = 4 + 2.2f * k;
            pos.set(x + KX + MathUtils.sin(w0) * r, y + 3 + 1.6f * k, z + KZ + MathUtils.cos(w0) * r); look.set(pos).add(MathUtils.cos(w0) + MathUtils.sin(w0) * .35f, -.12f, -MathUtils.sin(w0) + MathUtils.cos(w0) * .35f);
        }
    }
    private float fahrt;
    private float letzte;
    private float winkel() { float d = uhr - letzte; letzte = uhr; if (d > 0 && d < .3f) fahrt += d * (.25f + 1.5f * karussellTempo()); return fahrt % MathUtils.PI2; }

    @Override public void draw(Hud hud) {
        float H = hud.H();
        String tx = art == BAHN ? Math.round(v * 3.6f) + " KM/H" : art == TURM ? Math.round(hoehe) + " M" : "";
        hud.drawText(tx, hud.W() / 2, H * .93f, 1.3f, Color.WHITE, 1);
        if (t < 3) hud.drawText("ZURÜCK BEENDET DIE FAHRT", hud.W() / 2, H * .1f, .8f, Color.WHITE, 1);
    }

    private void bauen() {
        Bau g = new Bau();
        g.q(0xa8a296, 0, .03f, 0, 63.4f, .06f, 63.4f).q(0xc8bca4, 0, .07f, -25, 60, .04f, 9).q(0xc8bca4, -2, .07f, 9, 26, .04f, 7).q(0xc8bca4, -20, .07f, -4, 4, .04f, 34);
        // Tor
        for (int i = -1; i <= 1; i += 2) g.q(0xd83a58, i * 3.4f, 3, -30.7f, .6f, 6, .6f).kugel((p, q, r) -> 0xffd040, i * 3.4f, 6.4f, -30.7f, .55f, 1, 8, 6, -1);
        g.q(0x3a68d0, 0, 5.4f, -30.7f, 7.4f, 1.1f, .4f);
        for (int i = 0; i < 11; i++) g.q(i % 2 == 0 ? 0xffe060 : 0xffffff, -3.3f + i * .66f, 5.4f, -30.95f, .28f, .28f, .1f);
        for (int i = -1; i <= 1; i += 2) { // Buden
            g.q(0xf0e8dc, i * 8, .6f, -28.1f, 3.2f, 1.2f, 3).q(0x6a4a30, i * 8, 1.25f, -28.1f, 3.5f, .12f, 3.3f);
            for (int k = 0; k < 4; k++) g.q(0x606060, i * 8 + (k % 2 * 2 - 1) * 1.5f, 2, -28.1f + (k / 2 * 2 - 1) * 1.4f, .1f, 1.5f, .1f);
            for (int k = 0; k < 7; k++) g.q(k % 2 == 0 ? (i < 0 ? 0xe84060 : 0x40a0e8) : 0xffffff, i * 8 - 1.62f + k * .54f, 2.9f, -28.1f, .54f, .25f, 3.8f);
            for (int k = 0; k < 4; k++) g.kugel((p, q, r) -> i(p), i * 8 - 1 + k * .66f, 1.65f, -28.6f, .26f, 1, 7, 5, -1);
        }
        // Bahnhof
        g.q(0x7a5a40, 0, .45f, -21.4f, 26, .9f, 1.2f).q(0x7a5a40, 0, .45f, -17.6f, 26, .9f, 1.2f).q(0xd83a58, 0, 5.6f, -19.5f, 24, .3f, 6);
        for (int i = 0; i < 5; i++) for (int k = -1; k <= 1; k += 2) g.q(0xf0f0f0, -11 + i * 5.5f, 3.2f, -19.5f + k * 2.6f, .25f, 4.8f, .25f);
        // Schienen, Schwellen und Stützen
        for (int i = 0; i < N; i++) {
            int j = (i + 1) % N;
            a.set(ort[j]).sub(ort[i]).nor(); c.set(a).crs(kopf[i]).nor(); q.set(ort[(j + 1) % N]).sub(ort[j]).nor().crs(kopf[j]).nor();
            for (int k = -1; k <= 1; k += 2) balken(g, 0xe03848, ort[i], c, k * .55f, kopf[i], ort[j], q, k * .55f, kopf[j], .1f);
            balken(g, 0x2a4a9a, ort[i], c, 0, kopf[i], ort[j], q, 0, kopf[j], .17f);
            if (i % 3 == 0) { b.set(ort[i]).mulAdd(a, .22f); g.farbe(0xf0f0f0); quer(g, ort[i], b, c, kopf[i]); }
            if (i % 24 == 0 && kopf[i].y > .3f && ort[i].y > 2.4f && frei(i)) g.rohr(0xf0f0f0, ort[i].x, 0, ort[i].z, .22f, ort[i].y - .3f, .16f, 6);
        }
        // Freifallturm
        for (int i = 0; i < 4; i++) g.q(0xf0f0f0, TX + (i % 2 * 2 - 1) * 1.1f, 20, TZ + (i / 2 * 2 - 1) * 1.1f, .3f, 40, .3f);
        for (int i = 0; i < 20; i++) g.q(i % 2 == 0 ? 0xe03848 : 0xffc030, TX, 1 + i * 2, TZ, 2.3f, .25f, 2.3f);
        g.q(0x2a4a9a, TX, 40.5f, TZ, 3, 1.4f, 3).kugel((p, q, r) -> 0xffd040, TX, 42, TZ, 1, 1, 10, 8, -1);
        // Karussellmast
        g.rohr(0xf0e8dc, KX, 0, KZ, 1, 8.6f, .7f, 10).rohr(0xd83a58, KX, 0, KZ, 3.2f, .3f, 3.2f, 16);
        platz = ch.blockcity.render.Glanz.draussen(new ModelInstance(g.modell(Bau.matt())));
        for (int i = 0; i < 12; i++) { float w0 = i * MathUtils.PI2 / 12, w1 = w0 + MathUtils.PI2 / 12; g.farbe(i % 2 == 0 ? 0xe84060 : 0xfff0c0).dreieck(0, 10.4f, 0, MathUtils.sin(w0) * 5, 8.4f, MathUtils.cos(w0) * 5, MathUtils.sin(w1) * 5, 8.4f, MathUtils.cos(w1) * 5).dreieck(0, 8.3f, 0, MathUtils.sin(w1) * 5, 8.4f, MathUtils.cos(w1) * 5, MathUtils.sin(w0) * 5, 8.4f, MathUtils.cos(w0) * 5); }
        dreh = new ModelInstance(g.modell(Bau.matt()));
        sitz = new ModelInstance(g.q(0x40a0e8, 0, 0, 0, .6f, .1f, .5f).q(0x40a0e8, 0, .3f, -.25f, .6f, .6f, .08f).q(0x909090, -.28f, 2.7f, 0, .03f, 5, .03f).q(0x909090, .28f, 2.7f, 0, .03f, 5, .03f).modell(Bau.matt()));
        gondel = new ModelInstance(g.q(0xffc030, 0, .35f, -2, 4.4f, .3f, 1).q(0xffc030, 0, .35f, 2, 4.4f, .3f, 1).q(0xffc030, -2, .35f, 0, 1, .3f, 3.2f).q(0xffc030, 2, .35f, 0, 1, .3f, 3.2f)
                .q(0xe03848, 0, 1.1f, -1.6f, 4.2f, 1.3f, .25f).q(0xe03848, 0, 1.1f, 1.6f, 4.2f, 1.3f, .25f).modell(Bau.matt()));
        wagen = new ModelInstance(g.q(0xffc030, 0, .45f, 0, 1.5f, .35f, 2.2f).q(0x2a4a9a, -.72f, .8f, 0, .12f, .5f, 2.2f).q(0x2a4a9a, .72f, .8f, 0, .12f, .5f, 2.2f).q(0xe03848, 0, .8f, 1.1f, 1.5f, .6f, .2f)
                .q(0x303030, 0, .95f, -.75f, 1.2f, .9f, .2f).q(0x303030, 0, .7f, -.3f, 1.2f, .2f, .8f).modell(Bau.matt()));
    }
    private static int i(float p) { return p > 0 ? 0xff90c0 : 0xffb0d8; }
    /** Eine Stütze darf keine andere Schiene durchstossen. */
    private boolean frei(int i) {
        for (int k = 0; k < N; k += 2) if (Math.min(Math.abs(k - i), N - Math.abs(k - i)) > 12 && ort[k].y < ort[i].y && Vector3.dst2(ort[k].x, 0, ort[k].z, ort[i].x, 0, ort[i].z) < 2.2f) return false;
        return Math.abs(ort[i].z + 19.5f) > 2.4f || Math.abs(ort[i].x) > 13;
    }
    private static void balken(Bau g, int rgb, Vector3 a, Vector3 ra, float sa, Vector3 ua, Vector3 b, Vector3 rb, float sb, Vector3 ub, float d) {
        g.farbe(rgb);
        float tief = Math.abs(sa) < .01f ? -.35f : 0;
        float[] e = new float[24];
        for (int k = 0; k < 8; k++) {
            boolean hin = k >= 4; Vector3 o = hin ? b : a, r = hin ? rb : ra, u = hin ? ub : ua;
            float x = (hin ? sb : sa) + ((k & 1) == 0 ? -d : d), h = tief + ((k & 2) == 0 ? -d : d);
            e[k * 3] = o.x + r.x * x + u.x * h; e[k * 3 + 1] = o.y + r.y * x + u.y * h; e[k * 3 + 2] = o.z + r.z * x + u.z * h;
        }
        // Ansicht in Fahrtrichtung: rechts ist +r, oben +u
        for (int[] f : new int[][]{{2, 3, 7, 6}, {1, 0, 4, 5}, {3, 1, 5, 7}, {0, 2, 6, 4}}) g.viereck(e[f[0] * 3], e[f[0] * 3 + 1], e[f[0] * 3 + 2], e[f[1] * 3], e[f[1] * 3 + 1], e[f[1] * 3 + 2], e[f[2] * 3], e[f[2] * 3 + 1], e[f[2] * 3 + 2], e[f[3] * 3], e[f[3] * 3 + 1], e[f[3] * 3 + 2]);
    }
    private static void quer(Bau g, Vector3 a, Vector3 b, Vector3 r, Vector3 u) {
        float s = .62f, h = -.14f;
        float[] p = {a.x - r.x * s + u.x * h, a.y - r.y * s + u.y * h, a.z - r.z * s + u.z * h, a.x + r.x * s + u.x * h, a.y + r.y * s + u.y * h, a.z + r.z * s + u.z * h,
                b.x + r.x * s + u.x * h, b.y + r.y * s + u.y * h, b.z + r.z * s + u.z * h, b.x - r.x * s + u.x * h, b.y - r.y * s + u.y * h, b.z - r.z * s + u.z * h};
        g.viereck(p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7], p[8], p[9], p[10], p[11]).viereck(p[9], p[10], p[11], p[6], p[7], p[8], p[3], p[4], p[5], p[0], p[1], p[2]);
    }

    @Override public void render3d(RenderContext ctx) {}
    public void schatten(com.badlogic.gdx.graphics.g3d.ModelBatch batch, Vector3 m, float r) { if (platz != null && Vector3.dst2(m.x, 0, m.z, x, 0, z) < r * r) batch.render(platz); }
    void zeichnen(RenderContext ctx) {
        if (!da) return;
        float d = Vector3.dst2(x, 0, z, ctx.cam.position.x, 0, ctx.cam.position.z);
        if (d > 420 * 420) return;
        if (platz == null) bauen();
        platz.transform.setToTranslation(x, y, z); ctx.draw(platz, q.set(x, y + 10, z), 50);
        if (d > 260 * 260) return;
        boolean ich = faehrt && mg.laeuft(this);
        float zug = ich && art == BAHN ? s : bummel();
        for (int i = 0; i < 4; i++) { // Der vorderste Wagen ist meiner
            float o = zug - i * 2.5f + (ich && art == BAHN ? .4f : 0);
            bei(o, ort, a); bei(o + .5f, ort, b); bei(o, kopf, c);
            b.sub(a).nor(); q.set(c).crs(b).nor(); c.set(b).crs(q).nor();
            float[] m = wagen.transform.idt().val;
            m[0] = q.x; m[1] = q.y; m[2] = q.z; m[4] = c.x; m[5] = c.y; m[6] = c.z; m[8] = b.x; m[9] = b.y; m[10] = b.z; m[12] = x + a.x; m[13] = y + a.y; m[14] = z + a.z;
            ctx.draw(wagen, q.set(m[12], m[13], m[14]), 3);
        }
        float h = ich && art == TURM ? hoehe : turmVonSelbst();
        gondel.transform.setToTranslation(x + TX, y + h, z + TZ); ctx.draw(gondel, q.set(x + TX, y + h, z + TZ), 4);
        float k = karussellTempo(), w0 = winkel();
        dreh.transform.setToTranslation(x + KX, y, z + KZ).rotateRad(Vector3.Y, w0); ctx.draw(dreh, q.set(x + KX, y + 8, z + KZ), 7);
        for (int i = 0; i < 10; i++) {
            if (i == 0 && ich && art == KARUSSELL) continue;
            sitz.transform.setToTranslation(x + KX, y + 8.4f, z + KZ).rotateRad(Vector3.Y, w0 + i * MathUtils.PI2 / 10).translate(0, 0, 4).rotateRad(Vector3.X, -(.12f + .55f * k)).translate(0, -5.2f, 0).rotateRad(Vector3.Y, MathUtils.PI / 2);
            ctx.draw(sitz, q.set(x + KX, y + 5, z + KZ), 9);
        }
        if (d < 60 * 60 && !ich) for (float[] e : EIN) MarkerRenderer.get().groundRing(ctx, x + e[0], y + .16f, z + e[1], 1.9f, Color.SKY);
    }
    /** Ohne mich dreht der leere Zug gemütlich seine Runden und wartet dazwischen im Bahnhof. */
    private float bummel() { float u = uhr % (lang / 11 + 8); return u < 8 ? 11 : 11 + (u - 8) * 11; }
    private float turmVonSelbst() { float u = uhr % 24; return u < 8 ? 0 : u < 17 ? (u - 8) * 4 : u < 18.5f ? 36 : Math.max(0, 36 - 4.9f * (u - 18.5f) * (u - 18.5f)); }
}
