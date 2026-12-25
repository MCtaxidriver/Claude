package ch.blockcity.minigames;

import ch.blockcity.render.RenderContext;
import ch.blockcity.ui.Hud;
import ch.blockcity.weltraum.Bau;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Minigolf mit sechs Bahnen. Die Anlage steht in der Stadt, gespielt wird mit der gleichen Bedienung wie Billard. */
final class Minigolf extends Buehne {
    static final float HB = 1.25f, LANG = 9, R = .07f, LOCH = .14f, HOCH = .17f, TEE = .8f;
    static final int ZIEL = 0, KRAFT = 1, ROLLEN = 2, DRIN = 3, ENDE = 4;
    static final int[] PAR = {2, 3, 3, 3, 3, 3};
    static final String[] NAMEN = {"DER STEIN", "SLALOM", "WINDMÜHLE", "HÜGEL", "FLIPPER", "SCHIEBER"};
    /** Mitte (x) und Anfang (z) jeder Bahn ab der Mitte der Anlage. */
    static final float[][] BAHN = {{7, -10.4f}, {0, -10.4f}, {-7, -10.4f}, {-7, 1.4f}, {0, 1.4f}, {7, 1.4f}};
    static final float[][] ZIELE = {{0, 8.1f}, {.7f, 8.1f}, {0, 8.1f}, {0, 8.1f}, {-.5f, 8.1f}, {0, 8.2f}};
    /** Feste Hindernisse je Bahn: x0, z0, x1, z1. */
    static final float[][][] WAND = {
            {{-.45f, 4.3f, .45f, 4.75f}}, {{-HB, 3.1f, .35f, 3.3f}, {-.35f, 5.7f, HB, 5.9f}}, {{-HB, 4.2f, -.28f, 5}, {.28f, 4.2f, HB, 5}}, {}, {}, {{-HB, 6.4f, -.75f, 6.6f}, {.75f, 6.4f, HB, 6.6f}}};
    static final float[][] PILZE = {{0, 3.4f}, {-.65f, 4.5f}, {.65f, 4.5f}, {0, 5.6f}, {.75f, 6.7f}};
    static final float PILZ = .2f, H0 = 3.4f, H1 = 4.6f, H2 = 5.8f;

    int phase, bahn, schlaege, lohn;
    final int[] karte = new int[6];
    float x, z, vx, vz, winkel, kraft, richtung, t, warte, ab, rolle, altX, altZ;
    private ModelInstance ball, linie, fluegel, schieber, schlaeger;
    private Environment aussen;
    private final Vector3 cam = new Vector3(), blick = new Vector3(), v = new Vector3(), v2 = new Vector3();
    private boolean camNeu;

    Minigolf(Minigames mg) { super(mg); }

    static float hoehe(int bahn, float z) {
        if (bahn != 3 || z < H0 || z > H2) return 0;
        return .42f * (1 - Math.abs(z - H1) / (H1 - H0));
    }

    /** Die ganze Anlage als ein Modell, 24 x 24 m, Eingang bei -Z. */
    static Model anlage() {
        Bau b = new Bau();
        b.q(0x5a9a48, 0, .05f, 0, 23.6f, .1f, 23.6f).q(0xc8b890, 0, .09f, -11, 23, .06f, .9f).q(0xc8b890, 0, .09f, .5f, 23, .06f, 1.1f).q(0xc8b890, 3.5f, .092f, 0, 1.3f, .06f, 22.5f).q(0xc8b890, -3.5f, .092f, 0, 1.3f, .06f, 22.5f);
        for (int i = 0; i < 6; i++) {
            float bx = BAHN[i][0], bz = BAHN[i][1];
            b.ort(bx, 0, bz, 0);
            if (i == 3) {
                b.q(0x2f8a4c, 0, HOCH / 2, H0 / 2, HB * 2, HOCH, H0).q(0x2f8a4c, 0, HOCH / 2, (H2 + LANG) / 2, HB * 2, HOCH, LANG - H2);
                b.farbe(0x46a862).viereck(HB, HOCH, H0, -HB, HOCH, H0, -HB, HOCH + .42f, H1, HB, HOCH + .42f, H1);
                b.farbe(0x3a9a56).viereck(HB, HOCH + .42f, H1, -HB, HOCH + .42f, H1, -HB, HOCH, H2, HB, HOCH, H2);
                for (int s = -1; s <= 1; s += 2) { b.farbe(0xb03028); float a = s * HB; if (s > 0) b.dreieck(a, 0, H2, a, 0, H0, a, HOCH + .42f, H1); else b.dreieck(a, 0, H0, a, 0, H2, a, HOCH + .42f, H1); }
            } else b.q(0x2f8a4c, 0, HOCH / 2, LANG / 2, HB * 2, HOCH, LANG);
            for (int s = -1; s <= 1; s += 2) for (int k = 0; k < 9; k++) b.q(k % 2 == 0 ? 0xd03a30 : 0xf0ece0, s * (HB + .06f), .17f + hoehe(i, k + .5f), k + .5f, .12f, .34f, 1);
            b.q(0xd03a30, 0, .17f, -.06f, HB * 2 + .24f, .34f, .12f).q(0xd03a30, 0, .17f, LANG + .06f, HB * 2 + .24f, .34f, .12f);
            b.q(0xe8e4d8, 0, HOCH + .002f, TEE, .5f, .004f, .05f);
            float zx = ZIELE[i][0], zz = ZIELE[i][1];
            b.rohr(0xf0f0f0, zx, HOCH, zz, LOCH + .02f, HOCH + .004f, LOCH + .02f, 16).rohr(0x080808, zx, HOCH, zz, LOCH, HOCH + .007f, LOCH, 16);
            b.q(0xf0f0f0, zx, .8f, zz + .1f, .025f, 1.4f, .025f).farbe(0xf0c020).dreieck(zx, 1.5f, zz + .1f, zx - .4f, 1.38f, zz + .1f, zx, 1.25f, zz + .1f).dreieck(zx, 1.25f, zz + .1f, zx - .4f, 1.38f, zz + .1f, zx, 1.5f, zz + .1f);
            for (float[] q : WAND[i]) if (i != 2) b.q(i == 0 ? 0x8a8a90 : 0x9a5a30, (q[0] + q[2]) / 2, HOCH + .16f, (q[1] + q[3]) / 2, q[2] - q[0], .32f, q[3] - q[1]);
            if (i == 0) b.brocken(0x9a9aa0, 0, HOCH + .3f, 4.52f, .36f, new java.util.Random(4));
            if (i == 2) { // Windmühle mit Durchfahrt
                for (int s = -1; s <= 1; s += 2) b.q(0xf0e8d8, s * .765f, 1.05f, 4.6f, .97f, 1.9f, .8f);
                b.q(0xf0e8d8, 0, 1.25f, 4.6f, .58f, 1.5f, .8f);
                b.farbe(0xb84030).viereck(HB + .1f, 1.95f, 4.1f, -HB - .1f, 1.95f, 4.1f, -.05f, 2.85f, 4.6f, .05f, 2.85f, 4.6f).viereck(-HB - .1f, 1.95f, 5.1f, HB + .1f, 1.95f, 5.1f, .05f, 2.85f, 4.6f, -.05f, 2.85f, 4.6f)
                        .dreieck(HB + .1f, 1.95f, 5.1f, HB + .1f, 1.95f, 4.1f, .05f, 2.85f, 4.6f).dreieck(-HB - .1f, 1.95f, 4.1f, -HB - .1f, 1.95f, 5.1f, -.05f, 2.85f, 4.6f);
                for (int s = -1; s <= 1; s += 2) b.q(0x5a90c0, s * .75f, 1.3f, 4.19f, .35f, .4f, .03f);
            }
            if (i == 4) for (float[] p : PILZE) b.rohr(0xf0e8d8, p[0], HOCH, p[1], .12f, HOCH + .2f, .12f, 10).kugel((a, c, d) -> a * a + d * d > .2f && a * a + d * d < .5f && Math.abs(a * d) > .15f ? 0xffffff : 0xd83828, p[0], HOCH + .18f, p[1], PILZ + .02f, .8f, 12, 8, 0);
            b.q(0x7a5030, HB + .5f, .5f, .2f, .07f, 1, .07f).q(0xf0ece0, HB + .5f, 1.05f, .18f, .5f, .4f, .04f);
            for (int k = 0; k <= i; k++) b.q(0xd03a30, HB + .5f + (k % 3 - 1) * -.13f, 1.12f - k / 3 * .16f, .155f, .08f, .1f, .02f); // Bahnnummer als Punkte
        }
        b.ort();
        // Hecke rundum, Eingangsbogen, Riesenball und Bänke
        for (int s = -1; s <= 1; s += 2) { b.q(0x2f7038, s * 11.6f, .4f, 0, .4f, .8f, 23.4f).q(0x2f7038, 0, .4f, s * 11.6f, 23.4f, .8f, .4f); if (s < 0) b.q(0x5a9a48, 0, .41f, -11.6f, 0, 0, 0); }
        b.q(0xf0ece0, 1.6f, 1.3f, -11.6f, .25f, 2.6f, .5f).q(0xf0ece0, -1.6f, 1.3f, -11.6f, .25f, 2.6f, .5f).q(0xd03a30, 0, 2.75f, -11.6f, 3.7f, .5f, .5f);
        for (int s = -1; s <= 1; s += 2) b.kugel((a, c, d) -> 0xf8f8f8, s * 1.6f, 3.2f, -11.6f, .3f, 1, 12, 9, -1);
        for (int s = -1; s <= 1; s += 2) b.q(0x8a5a30, s * 3.5f, .45f, 5.8f, .5f, .07f, 1.8f).q(0x505050, s * 3.5f, .22f, 5.1f, .4f, .44f, .08f).q(0x505050, s * 3.5f, .22f, 6.5f, .4f, .44f, .08f)
                .rohr(0x7a5030, s * 3.5f, 0, -6, .14f, 1.3f, .1f, 7).kugel((a, c, d) -> c > .3f ? 0x4aa050 : 0x3a8a44, s * 3.5f, 2, -6, .95f, 1.1f, 9, 7, -1);
        return b.modell(Bau.matt());
    }
    static Model fluegelModell() {
        Bau b = new Bau().q(0x7a4a28, 0, 0, 0, .2f, .2f, .1f);
        for (int i = 0; i < 4; i++) { float s = MathUtils.sinDeg(i * 90), c = MathUtils.cosDeg(i * 90); b.q(0xf4f0e4, s * .8f + c * .1f, c * .8f - s * .1f, -.04f, Math.abs(s) > .5f ? 1.3f : .28f, Math.abs(s) > .5f ? .28f : 1.3f, .03f).q(0x7a4a28, s * .75f, c * .75f, -.02f, Math.abs(s) > .5f ? 1.5f : .06f, Math.abs(s) > .5f ? .06f : 1.5f, .04f); }
        return b.modell(Bau.matt());
    }

    @Override public void begin() {
        if (ball == null) {
            ball = kugel(0xffffff, R); linie = leuchtklotz(0xffe060);
            schlaeger = new ModelInstance(new Bau().q(0xb0b4bc, 0, .05f, 0, .22f, .1f, .05f).q(0x404048, .08f, .55f, -.02f, .025f, 1, .025f).q(0x202024, .08f, 1.05f, -.02f, .04f, .3f, .04f).modell(Bau.matt()));
        }
        ox = Freizeit.golfX; oz = Freizeit.golfZ; oy = Sites.ground(w, ox, oz) - .06f;
        for (int i = 0; i < 6; i++) karte[i] = 0;
        fertig = false; bahn = 0; camNeu = true; abschlag();
    }
    private void abschlag() { x = 0; z = TEE; vx = vz = 0; schlaege = 0; phase = ZIEL; winkel = MathUtils.atan2(ZIELE[bahn][0], ZIELE[bahn][1] - TEE); warte = 0; sag("BAHN " + (bahn + 1) + ": " + NAMEN[bahn], 2); }

    @Override public void layout(float W, float H) {
        leer();
        if (phase == ENDE) { knoepfeSchluss(W, H); return; }
        ende(W, H);
        if (phase == ZIEL) { Ui.setRect(mg.rLeft, W * .03f, H * .06f, W * .14f, H * .26f); Ui.setRect(mg.rRight, W * .16f, H * .06f, W * .27f, H * .26f); }
        if (phase == ZIEL || phase == KRAFT) Ui.setRect(mg.rMain, W * .68f, H * .06f, W * .97f, H * .28f);
    }

    @Override public void update(float dt) {
        t += dt; Freizeit.golfUhr = t;
        if (meldungT > 0) meldungT -= dt;
        if (phase == ENDE) { schluss(); return; }
        if (mg.exitPressed) { onBack(); return; }
        switch (phase) {
            case ZIEL -> {
                winkel -= mg.dragDx * .0034f * (720f / Math.max(400, com.badlogic.gdx.Gdx.graphics.getHeight()));
                if (mg.leftDown) winkel += .6f * dt;
                if (mg.rightDown) winkel -= .6f * dt;
                if (mg.mainPressed) { phase = KRAFT; kraft = 0; richtung = 1; }
            }
            case KRAFT -> {
                kraft += richtung * dt * .8f;
                if (kraft > 1) { kraft = 1; richtung = -1; } else if (kraft < 0) { kraft = 0; richtung = 1; }
                if (!mg.mainDown) schlagen(winkel, .7f + kraft * 6.6f);
            }
            case ROLLEN -> { boolean still = true; for (int i = 0; i < 6 && phase == ROLLEN; i++) still = schritt(dt / 6, t); if (still && phase == ROLLEN) liegt(); }
            case DRIN -> { ab += dt; if ((warte -= dt) <= 0) weiter(); }
            default -> { }
        }
        float s = MathUtils.sin(winkel), c = MathUtils.cos(winkel), bx = BAHN[bahn][0], bz = BAHN[bahn][1];
        w.player.pos.set(ox + bx + HB + .75f, oy + .1f, oz + bz + MathUtils.clamp(z - .6f, .3f, 8)); w.player.yaw = -MathUtils.PI / 2; w.player.vel.setZero();
        if (phase == ROLLEN || phase == DRIN) { v.set(bx + x * .5f + s * -.6f, 2.1f, bz + Math.min(z - 2.3f, 6)); v2.set(bx + x * .8f, .1f, bz + z + .9f); }
        else { v.set(bx + x - s * 2, 1.35f + hoehe(bahn, z), bz + z - c * 2); v2.set(bx + x + s * 1.5f, .15f, bz + z + c * 1.5f); }
        float k = camNeu ? 1 : Math.min(1, dt * (phase == ZIEL || phase == KRAFT ? 7 : 4)); camNeu = false;
        cam.lerp(v, k); blick.lerp(v2, k);
        kamera(cam.x, cam.y, cam.z, blick.x, blick.y, blick.z, 58);
    }

    void schlagen(float w0, float tempo) { altX = x; altZ = z; vx = MathUtils.sin(w0) * tempo; vz = MathUtils.cos(w0) * tempo; schlaege++; phase = ROLLEN; ton("klack", .8f); }

    /** Ein Zeitschritt auf der Bahn, true wenn der Ball liegt oder im Loch ist. */
    boolean schritt(float dt, float uhr) {
        float tempo = (float) Math.sqrt(vx * vx + vz * vz);
        if (bahn == 3 && z > H0 && z < H2) vz += (z < H1 ? -3.1f : 3.1f) * dt; // Hang
        else if (tempo < .04f) { vx = vz = 0; return true; }
        float neu = Math.max(0, tempo - (.75f + tempo * .16f) * dt);
        if (tempo > 0) { vx *= neu / tempo; vz *= neu / tempo; }
        x += vx * dt; z += vz * dt; rolle += neu * dt / R;
        if (Math.abs(x) > HB - R && x * vx > 0) { x = Math.signum(x) * (HB - R); vx *= -.72f; bande(tempo); }
        if (z < R && vz < 0) { z = R; vz *= -.72f; bande(tempo); }
        if (z > LANG - R && vz > 0) { z = LANG - R; vz *= -.72f; bande(tempo); }
        for (float[] q : WAND[bahn]) kasten(q[0], q[1], q[2], q[3], 0, tempo);
        if (bahn == 2 && fluegelZu(uhr)) kasten(-.28f, 4.05f, .28f, 4.15f, 0, tempo);
        if (bahn == 5) { float m = schieberX(uhr); kasten(m - .42f, 4.4f, m + .42f, 4.65f, MathUtils.cos(uhr * 1.5f) * 1.2f, tempo); }
        if (bahn == 4) for (float[] p : PILZE) {
            float dx = x - p[0], dz = z - p[1], d = (float) Math.sqrt(dx * dx + dz * dz);
            if (d >= PILZ + R || d < 1e-5f) continue;
            dx /= d; dz /= d; x = p[0] + dx * (PILZ + R); z = p[1] + dz * (PILZ + R);
            float n = vx * dx + vz * dz;
            if (n < 0) { vx -= 2.05f * n * dx; vz -= 2.05f * n * dz; bande(tempo); }
        }
        float lx = x - ZIELE[bahn][0], lz = z - ZIELE[bahn][1];
        if (lx * lx + lz * lz < LOCH * LOCH && neu < 3.4f) { vx = vz = 0; imLoch(); return true; }
        return false;
    }
    /** Die Mühle sperrt die Durchfahrt, wenn ein Flügel nach unten zeigt. */
    static boolean fluegelZu(float uhr) { float g = MathUtils.PI / 2, r = uhr * .9f % g; return r < .24f || r > g - .24f; }
    static float schieberX(float uhr) { return MathUtils.sin(uhr * 1.5f) * .8f; }
    private void bande(float tempo) { if (tempo > .4f) ton("step", Math.min(.8f, tempo * .2f)); }

    private void kasten(float x0, float z0, float x1, float z1, float schub, float tempo) {
        float nx = MathUtils.clamp(x, x0, x1), nz = MathUtils.clamp(z, z0, z1), dx = x - nx, dz = z - nz, d2 = dx * dx + dz * dz;
        if (d2 >= R * R) return;
        if (d2 < 1e-8f) { // Mitte steckt im Klotz: auf dem kürzesten Weg hinaus
            float a = x - x0, b = x1 - x, c = z - z0, e = z1 - z, m = Math.min(Math.min(a, b), Math.min(c, e));
            if (m == a) { x = x0 - R; vx = -Math.abs(vx) * .7f + Math.min(0, schub); } else if (m == b) { x = x1 + R; vx = Math.abs(vx) * .7f + Math.max(0, schub); } else if (m == c) { z = z0 - R; vz = -Math.abs(vz) * .7f; } else { z = z1 + R; vz = Math.abs(vz) * .7f; }
        } else {
            float d = (float) Math.sqrt(d2); dx /= d; dz /= d; x = nx + dx * R; z = nz + dz * R;
            float n = (vx - schub) * dx + vz * dz;
            if (n < 0) { vx -= 1.72f * n * dx; vz -= 1.72f * n * dz; }
        }
        bande(tempo);
    }

    private void liegt() {
        phase = ZIEL;
        winkel = MathUtils.atan2(ZIELE[bahn][0] - x, ZIELE[bahn][1] - z);
        if (schlaege >= 7) { sag("GENUG, WEITER ZUR NÄCHSTEN", 1.5f); karte[bahn] = 8; phase = DRIN; ab = 0; warte = 1.5f; }
    }
    private void imLoch() {
        karte[bahn] = schlaege; phase = DRIN; ab = 0; warte = 1.9f; ton("versenkt", 1);
        int d = schlaege - PAR[bahn];
        sag(schlaege == 1 ? "MIT EINEM SCHLAG!" : d < 0 ? "STARK, UNTER PAR" : d == 0 ? "PAR" : schlaege + " SCHLÄGE", 1.8f);
    }
    private void weiter() {
        if (++bahn < 6) { abschlag(); return; }
        bahn = 5; phase = ENDE; fertig = true;
        int s = summe();
        lohn = s <= 12 ? 500 : s <= 17 ? 300 : s <= 22 ? 150 : 60;
        w.addMoney(lohn, "Minigolf");
        if (Freizeit.golfRekord == 0 || s < Freizeit.golfRekord) Freizeit.golfRekord = s;
        mg.save();
    }
    @Override public String kennung() { return "minigolf"; }
    @Override public int wert() { return -summe(); }
    @Override public String stand() { return phase == ENDE ? summe() + " SCHLÄGEN" : "BAHN " + (bahn + 1) + ", " + summe() + " SCHLÄGE"; }
    @Override public boolean zuEnde() { return phase == ENDE; }
    int summe() { int s = 0; for (int k : karte) s += k; return s; }

    @Override void bild(RenderContext ctx) {
        aussen = ctx.env;
        float bx = BAHN[bahn][0], bz = BAHN[bahn][1], y = HOCH + R + hoehe(bahn, z) - (phase == DRIN && karte[bahn] < 8 ? Math.min(.2f, ab * .9f) : 0);
        ball.transform.setToTranslation(ox + bx + x, oy + y, oz + bz + z);
        ctx.batch.render(ball, aussen);
        if (phase != ZIEL && phase != KRAFT) return;
        float s = MathUtils.sin(winkel), c = MathUtils.cos(winkel);
        for (int i = 0; i < 9; i++) {
            float a = .2f + i * .26f, px = x + s * a, pz = z + c * a;
            if (Math.abs(px) > HB || pz > LANG) break;
            linie.transform.setToTranslation(ox + bx + px, oy + HOCH + .03f + hoehe(bahn, pz), oz + bz + pz).rotateRad(Vector3.Y, winkel).scale(.035f, .015f, .13f);
            ctx.batch.render(linie, aussen);
        }
        float zug = .14f + (phase == KRAFT ? kraft * .5f : 0);
        schlaeger.transform.setToTranslation(ox + bx + x - s * zug, oy + HOCH + hoehe(bahn, z), oz + bz + z - c * zug).rotateRad(Vector3.Y, winkel);
        ctx.batch.render(schlaeger, aussen);
    }

    @Override public void draw(Hud hud) {
        float W = hud.W(), H = hud.H();
        if (phase == ENDE) {
            StringBuilder b = new StringBuilder(); for (int k : karte) b.append(k).append("  ");
            tafel(hud, "RUNDE FERTIG", Ui.GOLD, "SCHLÄGE: " + summe() + "   (PAR 17)", "GEWINN: " + lohn + " CHF", b + "   REKORD: " + Freizeit.golfRekord, "NOCHMAL");
            return;
        }
        kopf(hud, "BAHN " + (bahn + 1) + "/6   SCHLAG " + (phase == ZIEL || phase == KRAFT ? schlaege + 1 : schlaege) + "   PAR " + PAR[bahn], "TOTAL " + (summe() + (phase == DRIN ? 0 : schlaege)) + (Freizeit.golfRekord > 0 ? "     REKORD " + Freizeit.golfRekord : ""));
        Ui.button(hud, mg.rExit, "ENDE", false, false, .8f);
        if (phase == ZIEL) {
            Ui.button(hud, mg.rLeft, "<", mg.leftDown, false, 1.4f); Ui.button(hud, mg.rRight, ">", mg.rightDown, false, 1.4f);
            Ui.button(hud, mg.rMain, "SCHLAGEN (HALTEN)", false, true, .75f);
            hud.drawText("WISCHEN = ZIELEN", W * .48f, H * .13f, .7f, Ui.WHITE, 1);
        } else if (phase == KRAFT) {
            Ui.button(hud, mg.rMain, "LOSLASSEN!", true, true, .9f);
            Ui.meter(hud, W * .3f, H * .1f, W * .34f, H * .06f, kraft, -1, 0, false);
        }
        meldung(hud);
    }
}
