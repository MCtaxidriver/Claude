package ch.blockcity.minigames;

import ch.blockcity.render.RenderContext;
import ch.blockcity.ui.Hud;
import ch.blockcity.weltraum.Bau;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import java.util.Random;

/**
 * Skirennen am Schneehorn: 1200 m Abfahrt mit Toren, Bäumen und Schanzen. Links und rechts steuern, beide zusammen heisst Hocke.
 * Der Fahrer bleibt auf der Bühne stehen und der Berg zieht unter ihm durch.
 */
final class Ski extends Buehne {
    static final float LANG = 1200, BREIT = 15, WEIT = 170, STUECK = 30;
    static final int TORE = 24, BAUM = 0, FELS = 1, SCHANZE = 2;
    static final int WARTEN = 0, FAHRT = 1, STURZ = 2, ENDE = 3;

    int phase, tor, getroffen, medaille, lohn;
    float s, x, v, winkel, hoch, vy, zeit, t, best;
    boolean luft, hocke, neuerRekord;
    private float sturz, schub, wackel;
    final float[][] tore = new float[TORE][3];
    final float[][] dinge = new float[300][4];
    int nDinge;
    private ModelInstance[] piste;
    private ModelInstance fahrer, skiL, skiR, stangeR, stangeB, tuch, tuchB, baum, fels, schanze, himmel, ziel, wolke;
    private final float[][] staub = new float[26][4];

    Ski(Minigames mg) {
        super(mg);
        licht.set(new ColorAttribute(ColorAttribute.AmbientLight, .55f, .6f, .7f, 1));
        Random z = new Random(1928);
        for (int i = 0; i < TORE; i++) { tore[i][0] = 70 + i * 46; tore[i][1] = mitte(tore[i][0]) + (i % 2 == 0 ? -1 : 1) * (3 + z.nextFloat() * 4.5f); }
        for (int i = 0; i < 3; i++) ding(SCHANZE, 260 + i * 322, mitte(260 + i * 322), 1);
        for (float q = 40; q < LANG - 40; q += 9) {
            for (int k = -1; k <= 1; k += 2) ding(BAUM, q + z.nextFloat() * 6, mitte(q) + k * (BREIT + 1 + z.nextFloat() * 5), .8f + z.nextFloat() * .7f);
            if (((int) q / 9) % 9 == 4 && q > 200) { // einzelne Felsen auf der Piste, nie in der Ideallinie zwischen zwei Toren
                float a = linie(q), seite = a > mitte(q) ? -1 : 1;
                boolean nah = false;
                for (int i = 0; i < 3; i++) nah |= Math.abs(q - 260 - i * 322) < 30;
                if (!nah) ding(FELS, q, mitte(q) + seite * (6 + z.nextFloat() * 4), .8f + z.nextFloat() * .5f);
            }
        }
    }
    private void ding(int art, float q, float x, float g) { if (nDinge < dinge.length) dinge[nDinge++] = new float[]{art, q, x, g}; }

    /** Mitte der Piste und Höhe des Hangs an der Strecke q. */
    static float mitte(float q) { return 16 * MathUtils.sin(q * .011f) + 7 * MathUtils.sin(q * .027f + 1); }
    static float hoehe(float q) { return -.27f * q + 3.2f * MathUtils.sin(q * .035f) + 1.1f * MathUtils.sin(q * .11f); }
    float linie(float q) {
        for (int i = 0; i < TORE; i++) if (tore[i][0] > q) { float a = i == 0 ? 0 : tore[i - 1][0], b = tore[i][0], xa = i == 0 ? mitte(0) : tore[i - 1][1], k = (q - a) / (b - a); return MathUtils.lerp(xa, tore[i][1], k * k * (3 - 2 * k)); }
        return mitte(q);
    }

    private void bauen() {
        if (piste != null) return;
        Bau b = new Bau();
        Random z = new Random(5);
        int n = (int) ((LANG + 240) / STUECK);
        piste = new ModelInstance[n];
        float[] rand = {-95, -60, -36, -BREIT - 2, -BREIT, -7, 0, 7, BREIT, BREIT + 2, 36, 60, 95};
        for (int i = 0; i < n; i++) { // Jedes Stück liegt relativ zu seinem Anfang
            float q0 = i * STUECK - 60, h0 = hoehe(q0), m0 = mitte(q0);
            for (int k = 0; k < 6; k++) for (int j = 0; j + 1 < rand.length; j++) {
                float a = q0 + k * 5, e = a + 5;
                boolean bahn = j >= 3 && j < 9;
                float g = bahn ? .96f - (k % 2) * .022f : .9f - z.nextFloat() * .05f;
                int r = (int) (g * 236), bl = (int) (g * 255);
                b.farbe(r << 16 | (int) (g * 244) << 8 | bl);
                float x0 = mitte(a) - m0, x1 = mitte(e) - m0;
                b.viereck(x0 + rand[j], y(a, rand[j]) - h0, a - q0, x1 + rand[j], y(e, rand[j]) - h0, e - q0, x1 + rand[j + 1], y(e, rand[j + 1]) - h0, e - q0, x0 + rand[j + 1], y(a, rand[j + 1]) - h0, a - q0);
            }
            for (int k = 0; k < 12; k++) { // Wald neben der Piste
                float q = q0 + z.nextFloat() * STUECK, w = (z.nextBoolean() ? 1 : -1) * (BREIT + 9 + z.nextFloat() * 60);
                tanne(b, mitte(q) - m0 + w, y(q, w) - h0 - .2f, q - q0, .9f + z.nextFloat() * .9f);
            }
            for (int s = -1; s <= 1; s += 2) for (int k = 0; k < 3; k++) { float q = q0 + k * 10; b.q(k % 2 == 0 ? 0xd83a30 : 0x2a60b8, mitte(q) - m0 + s * BREIT, y(q, 0) - h0 + .5f, q - q0, .1f, 1, .1f); }
            piste[i] = new ModelInstance(b.modell(Bau.glatt()));
        }
        tanne(b, 0, -.2f, 0, 1); baum = new ModelInstance(b.modell(Bau.glatt()));
        b.brocken(0x70747c, 0, .5f, 0, 1.1f, z).q(0xf4f8ff, 0, 1.2f, 0, 1.2f, .3f, 1.2f); fels = new ModelInstance(b.modell(Bau.glatt()));
        b.farbe(0xd8e8f8).viereck(-3.5f, 0, -4, -3.5f, 1.7f, 2, 3.5f, 1.7f, 2, 3.5f, 0, -4); b.farbe(0xe86a20).viereck(3.5f, 0, 2, 3.5f, 1.7f, 2, -3.5f, 1.7f, 2, -3.5f, 0, 2);
        for (int k = -1; k <= 1; k += 2) b.q(0xe86a20, k * 3.5f, 1, 2, .2f, 2.2f, .2f);
        schanze = new ModelInstance(b.modell(Bau.glatt()));
        stangeR = klotz(0xe02820); stangeB = klotz(0x2050d0); tuch = klotz(0xe02820); tuchB = klotz(0x2050d0);
        // Fahrer in Hocke mit Helm und Stöcken, die Skier getrennt
        b.q(0x24283a, -.16f, .32f, 0, .19f, .5f, .24f).q(0x24283a, .16f, .32f, 0, .19f, .5f, .24f).q(0xd82a22, 0, .82f, .12f, .56f, .62f, .4f).q(0xffffff, 0, .86f, -.09f, .3f, .1f, .02f).q(0xffffff, 0, .86f, -.09f, .1f, .3f, .02f);
        for (int k = -1; k <= 1; k += 2) b.q(0xd82a22, k * .38f, .8f, .28f, .17f, .2f, .56f).q(0x202020, k * .4f, .78f, .58f, .16f, .16f, .16f).q(0xc8c8d0, k * .42f, .62f, .1f, .03f, .03f, 1.1f);
        b.kugel((a, c, d) -> d > .55f && Math.abs(c) < .45f ? 0x30c8f0 : Math.abs(a) < .2f ? 0xffffff : 0xd82a22, 0, 1.32f, .22f, .24f, 1, 14, 10, -1);
        fahrer = new ModelInstance(b.modell(Bau.glatt()));
        for (int k = 0; k < 2; k++) { b.q(0xf0c020, 0, .05f, .1f, .11f, .04f, 1.75f).q(0xf0c020, 0, .1f, 1.02f, .11f, .04f, .22f).q(0x202020, 0, .1f, 0, .13f, .1f, .34f); ModelInstance m = new ModelInstance(b.modell(Bau.glatt())); if (k == 0) skiL = m; else skiR = m; }
        // Bergkulisse
        for (int i = 0; i < 26; i++) {
            float a = -2.2f + i * .18f, d = 330, r = 50 + z.nextFloat() * 50, h = 55 + z.nextFloat() * 95, px = MathUtils.sin(a) * d, pz = MathUtils.cos(a) * d;
            for (int k = 0; k < 6; k++) { float c0 = k * 1.0472f, c1 = c0 + 1.0472f, ax = MathUtils.sin(c0) * r, az = MathUtils.cos(c0) * r, bx = MathUtils.sin(c1) * r, bz = MathUtils.cos(c1) * r, sch = .52f;
                b.farbe(k % 2 == 0 ? 0x7888a0 : 0x68788f).viereck(px + ax, -130, pz + az, px + bx, -130, pz + bz, px + bx * (1 - sch), -130 + (h + 60) * sch, pz + bz * (1 - sch), px + ax * (1 - sch), -130 + (h + 60) * sch, pz + az * (1 - sch));
                b.farbe(k % 2 == 0 ? 0xf0f6ff : 0xd8e4f4).dreieck(px + ax * (1 - sch), -130 + (h + 60) * sch, pz + az * (1 - sch), px + bx * (1 - sch), -130 + (h + 60) * sch, pz + bz * (1 - sch), px, h - 70, pz); }
        }
        int[] blau = {0xdcecf8, 0xc4e0f8, 0x98c8f4, 0x70b0ec, 0x5a9ee4}; // Himmel als Ring rundherum
        for (int k = 0; k < 5; k++) for (int i = 0; i < 20; i++) {
            float a = i * MathUtils.PI2 / 20, c = a + MathUtils.PI2 / 20, y0 = k == 0 ? -260 : -40 + k * 60, y1 = 20 + k * 60, r = 435;
            b.farbe(blau[k]).viereck(MathUtils.sin(c) * r, y0, MathUtils.cos(c) * r, MathUtils.sin(a) * r, y0, MathUtils.cos(a) * r, MathUtils.sin(a) * r, y1, MathUtils.cos(a) * r, MathUtils.sin(c) * r, y1, MathUtils.cos(c) * r);
        }
        himmel = new ModelInstance(b.modell(Bau.glatt()));
        for (int k = -1; k <= 1; k += 2) b.q(0x303840, k * 9, 3, 0, .5f, 6, .5f);
        b.q(0xd82a22, 0, 6, 0, 19, 1.8f, .4f); for (int i = 0; i < 24; i++) b.q((i + i / 12) % 2 == 0 ? 0xffffff : 0x181818, -5.5f + i % 12, 5.6f + i / 12 * .8f, -.22f, 1, .8f, .05f);
        for (int i = 0; i < 40; i++) { float k = i % 2 == 0 ? -1 : 1; b.q(new int[]{0xe04040, 0x40a0e0, 0xf0c030, 0x50b060, 0xa050c0}[i % 5], k * (11 + i % 6 * .8f), .8f, -8 + i * .45f, .5f, 1.5f, .35f).q(0xf0c8a0, k * (11 + i % 6 * .8f), 1.75f, -8 + i * .45f, .3f, .35f, .3f); }
        ziel = new ModelInstance(b.modell(Bau.glatt()));
        wolke = kugel(0xffffff, 1);
    }
    /** Hang quer zur Fahrt: Die Piste ist flach, daneben steigt es an. */
    private static float y(float q, float w) { float a = Math.max(0, Math.abs(w) - BREIT - 1); return hoehe(q) + Math.min(a, 40) * .16f + Math.max(0, a - 40) * .7f; }
    private static void tanne(Bau b, float x, float y, float z, float g) {
        b.rohr(0x5a4030, x, y, z, .22f * g, y + 1.1f * g, .18f * g, 6);
        for (int i = 0; i < 3; i++) { float u = y + (.9f + i * 1.25f) * g, r = (1.75f - i * .45f) * g; b.rohr(i % 2 == 0 ? 0x2a5a48 : 0x32664f, x, u, z, r, u + 1.9f * g, .05f, 7).rohr(0xf4f8ff, x, u + .95f * g, z, r * .55f, u + 1.95f * g, .04f, 7); }
    }

    @Override public void begin() {
        bauen();
        ox = X; oz = Z; oy = Y + 60;
        phase = WARTEN; s = 0; x = mitte(0); v = 0; winkel = 0; hoch = vy = 0; luft = false; zeit = t = 0; tor = getroffen = 0; fertig = false; schub = sturz = 0;
        for (float[] q : tore) q[2] = 0;
        for (float[] q : staub) q[3] = 0;
    }

    @Override public void layout(float W, float H) {
        leer();
        if (phase == ENDE) { knoepfeSchluss(W, H); return; }
        Ui.setRect(mg.rLeft, 0, 0, W * .5f, H * .8f); Ui.setRect(mg.rRight, W * .5f, 0, W, H * .8f);
        ende(W, H);
    }

    @Override public void update(float dt) {
        t += dt; meldungT -= dt;
        if (phase == ENDE) { schluss(); if (phase != ENDE) return; }
        else if (mg.exitPressed) { mg.endGame(); return; }
        if (phase == WARTEN) {
            if (t > 3) { phase = FAHRT; v = 6; ton("gong", .8f); sag("LOS!", 1); }
            else { int c = 3 - (int) t; sag(Integer.toString(c), .2f); }
        } else if (phase == FAHRT) fahren(dt);
        else if (phase == STURZ) { sturz -= dt; v *= Math.max(0, 1 - 4 * dt); zeit += dt; s += v * dt; if (sturz <= 0) { phase = FAHRT; v = 5; x = linie(s); winkel = 0; } }
        else { v = Math.max(0, v - 14 * dt); s += v * dt; }
        for (float[] q : staub) if (q[3] > 0) q[3] -= dt;
        float weg = 5.6f + v * .06f, y = hoehe(s) + hoch;
        wackel += (x - wackel) * Math.min(1, 6 * dt);
        kamera(0, 0, 0, 0, 0, 0, 62 + v * .45f);
        w.camera.overridePos.set(ox + wackel - x, oy + 2.7f + (hoehe(s - weg) - y) * .9f, oz - weg);
        w.camera.overrideLook.set(ox + (linie(s + 14) - x) * .25f, oy + hoehe(s + 9) - y + 1.1f, oz + 9);
    }

    private void fahren(float dt) {
        zeit += dt;
        boolean l = mg.leftDown, r = mg.rightDown;
        hocke = l && r;
        // Kamera schaut nach +Z, links auf dem Schirm ist +X
        float soll = hocke ? 0 : l ? .72f : r ? -.72f : 0;
        winkel += (soll - winkel) * Math.min(1, (luft ? 1.2f : 5.5f) * dt);
        float hang = (hoehe(s) - hoehe(s + 1));
        float a = 9.81f * hang * 1.15f - .0042f * (hocke ? .62f : 1) * v * v - Math.abs(winkel) * 3.4f;
        if (Math.abs(x - mitte(s)) > BREIT) a -= 9;
        v = MathUtils.clamp(v + a * dt, 4, 32);
        s += v * MathUtils.cos(winkel) * dt; x += v * MathUtils.sin(winkel) * dt;
        x = MathUtils.clamp(x, mitte(s) - BREIT - 5, mitte(s) + BREIT + 5);
        if (luft) {
            vy -= 12 * dt; hoch += vy * dt;
            if (hoch <= 0) { hoch = 0; luft = false; ton("landen", .7f); for (int i = 0; i < 8; i++) stauben(); }
        } else if (Math.abs(winkel) > .3f && MathUtils.randomBoolean(Math.min(1, 30 * dt))) stauben();
        while (tor < TORE && s > tore[tor][0]) {
            boolean gut = Math.abs(x - tore[tor][1]) < 2.9f;
            tore[tor][2] = gut ? 1 : 2;
            if (gut) { getroffen++; ton("pickup", .7f); } else { zeit += 2; sag("TOR VERPASST  +2 S", 1.2f); ton("punch", .3f); }
            tor++;
        }
        for (int i = 0; i < nDinge; i++) {
            float[] q = dinge[i];
            float dz = q[1] - s, dx = q[2] - x;
            if (Math.abs(dz) > 3) continue;
            if (q[0] == SCHANZE) { if (!luft && Math.abs(dz) < 1 && Math.abs(dx) < 3.6f) { luft = true; hoch = .6f; vy = 4.5f + v * .16f; sag("SPRUNG!", .9f); ton("peitsche", .7f); } }
            else if (hoch < 1.2f && Math.abs(dz) < .7f && Math.abs(dx) < (q[0] == BAUM ? .55f : 1) * q[3]) { phase = STURZ; sturz = 1.5f; luft = false; hoch = 0; ton("punch", 1); sag("AUTSCH!", 1.2f); for (int k = 0; k < 14; k++) stauben(); return; }
        }
        if (s >= LANG) zielEinlauf();
    }
    private void stauben() { for (float[] q : staub) if (q[3] <= 0) { q[0] = x + MathUtils.random(-.5f, .5f); q[1] = s - MathUtils.random(.2f, .9f); q[2] = MathUtils.random(.1f, .5f); q[3] = .7f; return; } }

    static final float GOLD = 55, SILBER = 61, BRONZE = 72;
    private void zielEinlauf() {
        phase = ENDE; fertig = true; t = 0;
        medaille = zeit < GOLD ? 3 : zeit < SILBER ? 2 : zeit < BRONZE ? 1 : 0;
        int ms = Math.round(zeit * 1000);
        neuerRekord = Freizeit.skiMs == 0 || ms < Freizeit.skiMs;
        if (neuerRekord) Freizeit.skiMs = ms;
        lohn = new int[]{40, 150, 300, 600}[medaille] + (getroffen == TORE ? 200 : 0);
        w.addMoney(lohn, "Skirennen");
        ton("erfolg", .9f);
    }

    @Override public String kennung() { return "ski"; }
    @Override public int wert() { return -Math.round(zeit * 1000); }
    @Override public String stand() { int z = Math.round(zeit * 10); return z / 10 + "." + z % 10 + " S"; }
    @Override public boolean zuEnde() { return phase == ENDE; }

    @Override public void onBack() { mg.endGame(); }

    @Override public void draw(Hud hud) {
        float W = hud.W(), H = hud.H();
        if (phase == ENDE) {
            tafel(hud, new String[]{"IM ZIEL", "BRONZE", "SILBER", "GOLD"}[medaille], Ui.GOLD, String.format(java.util.Locale.ROOT, "%.2f S     TORE %d/%d", zeit, getroffen, TORE), "CHF " + lohn,
                    neuerRekord ? "NEUE BESTZEIT" : String.format(java.util.Locale.ROOT, "BESTZEIT %.2f S", Freizeit.skiMs / 1000f), "NOCHMAL");
            return;
        }
        kopf(hud, String.format(java.util.Locale.ROOT, "%.1f S     %d KM/H", zeit, Math.round(v * 3.6f * 1.3f)), "TOR " + tor + "/" + TORE + "     NOCH " + Math.max(0, Math.round(LANG - s)) + " M");
        if (t < 7 && phase != STURZ) hud.drawText("LINKS ODER RECHTS DRÜCKEN, BEIDE: HOCKE", W / 2, H * .12f, .8f, Ui.WHITE, 1);
        Ui.button(hud, mg.rExit, "ENDE", false, false, .8f);
        meldung(hud);
    }

    @Override void bild(RenderContext ctx) {
        float h = hoehe(s) + hoch;
        float weit = Math.min(300, ctx.viewDistance * .5f), gross = ctx.viewDistance * .95f / 440;
        himmel.transform.setToTranslation(ctx.cam.position.x, oy + 6, ctx.cam.position.z).scale(gross, gross, gross); ctx.batch.render(himmel, licht);
        for (int i = 0; i < piste.length; i++) { float q = i * STUECK - 60; if (q + STUECK < s - 14 || q > s + weit) continue; zeichne(ctx, piste[i], mitte(q) - x, hoehe(q) - h, q - s); }
        for (int i = 0; i < nDinge; i++) {
            float[] q = dinge[i]; float dz = q[1] - s;
            if (dz < -10 || dz > Math.min(WEIT, weit)) continue;
            ModelInstance m = q[0] == BAUM ? baum : q[0] == FELS ? fels : schanze;
            m.transform.setToTranslation(ox + q[2] - x, oy + y(q[1], q[2] - mitte(q[1])) - h, oz + dz);
            if (q[0] == SCHANZE) m.transform.rotateRad(Vector3.X, .27f); else m.transform.scale(q[3], q[3], q[3]);
            ctx.batch.render(m, licht);
        }
        for (int i = 0; i < TORE; i++) {
            float[] q = tore[i]; float dz = q[0] - s;
            if (dz < -8 || dz > WEIT) continue;
            ModelInstance st = i % 2 == 0 ? stangeR : stangeB, tu = i % 2 == 0 ? tuch : tuchB;
            for (int k = -1; k <= 1; k += 2) {
                float px = ox + q[1] + k * 3 - x, py = oy + hoehe(q[0]) - h, neig = q[2] == 1 ? .25f * MathUtils.sin(t * 14) * Math.max(0, 1 + dz / 8) : 0;
                st.transform.setToTranslation(px, py + 1.4f, oz + dz).rotateRad(Vector3.X, neig).scale(.1f, 2.8f, .1f); ctx.batch.render(st, licht);
                st.transform.setToTranslation(px + k * 1.6f, py + 1.4f, oz + dz).scale(.1f, 2.8f, .1f); ctx.batch.render(st, licht);
                tu.transform.setToTranslation(px + k * .8f, py + 2.1f, oz + dz).scale(1.6f, 1.2f, .04f); ctx.batch.render(tu, licht);
            }
        }
        zeichne(ctx, ziel, mitte(LANG) - x, hoehe(LANG) - h, LANG - s);
        float neigung = MathUtils.atan2(hoehe(s) - hoehe(s + 1), 1), boden = luft ? .1f : 0;
        if (phase == STURZ) fahrer.transform.setToTranslation(ox, oy + .4f, oz).rotateRad(Vector3.Y, sturz * 7).rotateRad(Vector3.X, 1.4f);
        else fahrer.transform.setToTranslation(ox, oy, oz).rotateRad(Vector3.X, neigung - boden * 2).rotateRad(Vector3.Y, winkel).rotateRad(Vector3.Z, winkel * -.55f).scale(1, hocke ? .78f : 1, 1);
        ctx.batch.render(fahrer, licht);
        for (int k = -1; k <= 1; k += 2) {
            ModelInstance m = k < 0 ? skiL : skiR;
            if (phase == STURZ) m.transform.setToTranslation(ox + k * 1.4f, oy + .2f, oz - .5f).rotateRad(Vector3.Y, k * 1.1f + sturz);
            else m.transform.setToTranslation(ox, oy, oz).rotateRad(Vector3.X, neigung - boden * 3).rotateRad(Vector3.Y, winkel).translate(k * .17f, 0, 0);
            ctx.batch.render(m, licht);
        }
        for (float[] q : staub) if (q[3] > 0) { float g = .1f + (.7f - q[3]) * .5f; wolke.transform.setToTranslation(ox + q[0] - x, oy + hoehe(q[1]) - h + q[2], oz + q[1] - s).scale(g, g, g); ctx.batch.render(wolke, licht); }
    }
}
