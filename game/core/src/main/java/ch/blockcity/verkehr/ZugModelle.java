package ch.blockcity.verkehr;

import ch.blockcity.weltraum.Bau;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;

/** Die Modelle der BLOCKBAHN: Triebzug mit runder Nase, Güterlok, Güterwagen und die Schiebetüren. */
final class ZugModelle {
    static final int ROT = 0xd02428, WEISS = 0xf2f3f5, SCHEIBE = 0x1c2a38, GRAU = 0x3a4048, STAHL = 0x9aa2aa, DUNKEL = 0x20242a;
    /** Querschnitt von unten nach oben: halbe Breite und Höhe. Dazwischen liegen die Farbbänder. */
    private static final float[] PX = {1.12f, 1.4f, 1.46f, 1.46f, 1.44f, 1.4f, 1.12f, .7f, 0}, PY = {.62f, .8f, 1.0f, 1.5f, 2.12f, 3.02f, 3.55f, 3.78f, 3.84f};
    private static final int[] BAND = {GRAU, ROT, ROT, WEISS, WEISS, WEISS, 0xd8dbe0, 0xb8bcc2};
    static final float L = 10.45f;
    /** Türen: Abstand von der Wagenmitte. */
    static final float[] TUER = {-6.6f, 6.6f};

    private ZugModelle() { }

    /** Ein Stück Aussenhaut zwischen zwei Schnitten. b und h schmälern und senken das Profil gegen die Nase. */
    private static void haut(Bau b, int[] band, float z0, float b0, float h0, float z1, float b1, float h1) {
        if (z1 < z0) { float t = z0; z0 = z1; z1 = t; t = b0; b0 = b1; b1 = t; t = h0; h0 = h1; h1 = t; }
        for (int k = 0; k < BAND.length; k++) for (int s = -1; s <= 1; s += 2) {
            float ua = s * PX[k] * b0, ub = s * PX[k] * b1, oa = s * PX[k + 1] * b0, ob = s * PX[k + 1] * b1, ya = PY[0] + (PY[k] - PY[0]) * h0, yb = PY[0] + (PY[k] - PY[0]) * h1, yc = PY[0] + (PY[k + 1] - PY[0]) * h0, yd = PY[0] + (PY[k + 1] - PY[0]) * h1;
            b.farbe(band[k]); if (s > 0) b.viereck(ub, yb, z1, ua, ya, z0, oa, yc, z0, ob, yd, z1); else b.viereck(ua, ya, z0, ub, yb, z1, ob, yd, z1, oa, yc, z0);
        }
    }
    /** Senkrechte Wand quer zum Wagen, zeigt nach vorn (t = 1) oder nach hinten. */
    private static void wand(Bau b, int f, float z, float br, float h, int t) {
        b.farbe(f); for (int k = 0; k < PX.length - 1; k++) { float ya = PY[0] + (PY[k] - PY[0]) * h, yb = PY[0] + (PY[k + 1] - PY[0]) * h, u = PX[k] * br * t, o = PX[k + 1] * br * t; b.viereck(-u, ya, z, u, ya, z, o, yb, z, -o, yb, z); }
    }
    /** Rad quer zum Gleis mit Lauffläche und Nabe. */
    static void rad(Bau b, float x, float y, float z, float r, float dick, int s) {
        int n = 12; float a = x - dick / 2, c = x + dick / 2, aus = s > 0 ? c : a; for (int i = 0; i < n; i++) { float p = i * MathUtils.PI2 / n, q = (i + 1) * MathUtils.PI2 / n, y0 = y + MathUtils.cos(p) * r, z0 = z + MathUtils.sin(p) * r, y1 = y + MathUtils.cos(q) * r, z1 = z + MathUtils.sin(q) * r; b.farbe(STAHL).viereck(a, y0, z0, a, y1, z1, c, y1, z1, c, y0, z0).farbe(i % 3 == 0 ? 0x4a5058 : 0x5a6068); if (s > 0) b.dreieck(aus, y, z, aus, y0, z0, aus, y1, z1); else b.dreieck(aus, y, z, aus, y1, z1, aus, y0, z0); } b.q(DUNKEL, x + s * dick * .55f, y, z, .05f, .2f, .2f);
    }
    /** Drehgestell: Rahmen, Federn, Bremsen und vier Räder. */
    static void gestell(Bau b, float z) {
        for (int k = -1; k <= 1; k += 2) { for (int d = -1; d <= 1; d += 2) { rad(b, k * .76f, .44f, z + d * 1.05f, .44f, .14f, k); b.q(0x2c3036, k * .98f, .44f, z + d * 1.05f, .18f, .3f, .34f).rohr(0xc8a030, k * 1.0f, .56f, z + d * .62f, .09f, .84f, .09f, 6); } b.q(0x2c3036, k * 1.0f, .62f, z, .14f, .22f, 2.9f).q(0x4a5058, k * 1.02f, .42f, z, .12f, .2f, .5f); } b.q(DUNKEL, 0, .6f, z, 1.7f, .24f, .6f);
    }
    /** Eine Fensterreihe mit Rahmen, Spiegelung und Türnischen. */
    private static void seite(Bau b, float von, float bis) {
        for (int k = -1; k <= 1; k += 2) { b.q(SCHEIBE, k * 1.425f, 2.58f, (von + bis) / 2, .06f, .86f, bis - von);
            for (float z = von + .95f; z < bis - .3f; z += 1.9f) { boolean tuer = false; for (float t : TUER) tuer |= Math.abs(z - t) < 1.2f; if (tuer) continue; b.q(0x3f5f7a, k * 1.45f, 2.78f, z + .25f, .03f, .34f, .7f); } for (float z = von; z <= bis + .01f; z += 1.9f) b.q(0x10161e, k * 1.452f, 2.58f, z, .03f, .88f, .14f);
            float z0 = von; for (int i = 0; i <= TUER.length; i++) { float z1 = i < TUER.length ? TUER[i] - .85f : bis; if (z1 > z0) b.q(ROT, k * 1.462f, 1.72f, (z0 + z1) / 2, .02f, .1f, z1 - z0); if (i < TUER.length) z0 = TUER[i] + .85f; }
            for (float t : TUER) b.q(0x0e1218, k * 1.41f, 2.0f, t, .12f, 2.2f, 1.5f).q(WEISS, k * 1.44f, 3.16f, t, .12f, .14f, 1.7f).q(WEISS, k * 1.44f, 2, t - .8f, .12f, 2.3f, .12f).q(WEISS, k * 1.44f, 2, t + .8f, .12f, 2.3f, .12f).q(STAHL, k * 1.52f, .9f, t, .24f, .08f, 1.5f).q(0x9ad0a0, k * 1.505f, 3.17f, t, .02f, .07f, .5f); }
    }
    /** art 0: Steuerwagen vorn, 1: Mittelwagen, 2: Steuerwagen hinten. */
    static ModelInstance wagen(int art) {
        Bau b = new Bau(); int t = art == 2 ? -1 : 1; boolean kopf = art != 1; float vorn = kopf ? 8.6f : L; // die Nase beginnt vor der ersten Achse
        float a = t > 0 ? -L : -vorn, e = t > 0 ? vorn : L; if (!kopf) { a = -L; e = L; } haut(b, BAND, a, 1, 1, e, 1, 1); seite(b, a + .7f, e - .7f); wand(b, GRAU, t > 0 ? -L : L, 1, 1, -t); if (!kopf) wand(b, GRAU, L, 1, 1, 1);
        // Faltenbalg, Übergang und Kupplung
        for (int k = -1; k <= 1; k += 2) { if (kopf && k == t) continue; for (int i = 0; i < 3; i++) b.q(i % 2 == 0 ? 0x2a2e34 : 0x3a4048, 0, 2.05f, k * (L + .04f + i * .13f), 2.5f - i % 2 * .16f, 2.7f - i % 2 * .16f, .12f); } gestell(b, -7); gestell(b, kopf ? t > 0 ? 6.4f : -6.4f : 7); if (kopf && t < 0) { gestell(b, 7); }
        // Technik unter dem Boden und auf dem Dach
        for (int k = -1; k <= 1; k += 2) b.q(0x4a5058, k * .95f, .58f, -1.8f, .7f, .56f, 2.6f).q(0x5a6068, k * .95f, .58f, 1.6f, .7f, .56f, 2.8f).q(DUNKEL, k * 1.31f, .6f, 1.6f, .02f, .3f, 2.2f);
        for (int i = -1; i <= 1; i++) { float z = i * 5.6f; if (kopf && i == t) z = t * 4.6f; b.q(0xc8ccd2, 0, 3.92f, z, 1.5f, .26f, 2.5f).q(0x6a7078, -.36f, 4.06f, z, .5f, .04f, 1.9f).q(0x6a7078, .36f, 4.06f, z, .5f, .04f, 1.9f); }
        if (kopf) {
            int[] nase = {GRAU, ROT, ROT, ROT, SCHEIBE, SCHEIBE, SCHEIBE, SCHEIBE}, front = {GRAU, ROT, ROT, WEISS, ROT, ROT, ROT, ROT}; int n = 8; float pz = vorn, pb = 1, ph = 1; for (int i = 1; i <= n; i++) { float q = i / (float) n, z = vorn + q * 3.5f, br = 1 - .5f * (float) Math.pow(q, 2.6f), h = 1 - .62f * (float) Math.pow(q, 1.7f); haut(b, i == 1 ? BAND : i <= 6 ? nase : front, t * pz, pb, ph, t * z, br, h); pz = z; pb = br; ph = h; } wand(b, ROT, t * pz, pb, ph, t);
            // Kupplung hinter der Klappe, Scheinwerfer, Schürze, Scheibenwischer
            b.q(0x9a1418, 0, 1.22f, t * (pz + .02f), .7f, .5f, .06f).q(DUNKEL, 0, .62f, t * (pz - .5f), 1.5f, .34f, 1.1f).q(STAHL, 0, .3f, t * (pz - .9f), 2.2f, .28f, .2f);
            for (int k = -1; k <= 1; k += 2) b.q(DUNKEL, k * .76f, 1.42f, t * (pz - .3f), .62f, .22f, .4f).q(t > 0 ? 0xfffbe0 : 0xff3020, k * .74f, 1.42f, t * (pz - .08f), .26f, .14f, .06f).q(t > 0 ? 0xfffbe0 : 0xff3020, k * 1.0f, 1.42f, t * (pz - .11f), .18f, .14f, .06f).q(DUNKEL, k * 1.53f, 2.65f, t * (vorn + .1f), .1f, .3f, .2f);
        }
        if (art == 0) { float z = -2.4f; b.q(0xb03028, .5f, 4.0f, z - .6f, .14f, .3f, .14f).q(0xb03028, -.5f, 4.0f, z - .6f, .14f, .3f, .14f); buegel(b, z); }
        return new ModelInstance(b.modell(Bau.matt()));
    }
    /** Stromabnehmer: Knie aus schrägen Stangen und Schleifleiste. */
    private static void buegel(Bau b, float z) { b.q(STAHL, 0, 4.16f, z, 1.3f, .08f, 1.3f); for (int i = 0; i < 8; i++) b.q(STAHL, 0, 4.24f + i * .085f, z - .5f - i * .13f, .1f, .1f, .18f); for (int i = 0; i < 8; i++) b.q(STAHL, 0, 4.9f + i * .095f, z - 1.4f + i * .13f, .1f, .1f, .18f); b.q(DUNKEL, 0, 5.62f, z - .4f, 1.9f, .06f, .16f).q(DUNKEL, 0, 5.62f, z - .1f, 1.9f, .06f, .16f).q(STAHL, .95f, 5.52f, z - .25f, .1f, .2f, .5f).q(STAHL, -.95f, 5.52f, z - .25f, .1f, .2f, .5f); }
    /** Türflügel, Nullpunkt an der Unterkante in der Mitte, aussen ist +x. */
    static ModelInstance tuer() { Bau b = new Bau(); b.q(ROT, 0, 1.08f, 0, .08f, 2.16f, .73f).q(SCHEIBE, .03f, 1.62f, 0, .05f, .86f, .46f).q(0x3f5f7a, .058f, 1.8f, .06f, .01f, .3f, .2f).q(0xf0d020, .045f, .3f, 0, .02f, .1f, .66f).q(DUNKEL, 0, 1.08f, .37f, .09f, 2.16f, .03f); return new ModelInstance(b.modell(Bau.matt())); }

    static ModelInstance gueterlok() {
        Bau b = new Bau(); int ro = 0xb81f24, hell = 0xd83038; b.q(GRAU, 0, .9f, 0, 2.7f, .34f, 19.6f).q(ro, 0, 2.05f, 0, 2.9f, 2, 15.2f).q(hell, 0, 2.95f, 0, 2.94f, .2f, 15.2f).q(0x8a8e94, 0, 3.4f, 0, 2.4f, .7f, 14.6f).q(0x7a7e84, 0, 3.8f, 0, 1.8f, .16f, 13.4f);
        for (int k = -1; k <= 1; k += 2) { for (int i = 0; i < 9; i++) for (int j = 0; j < 4; j++) b.q(0x6a1216, k * 1.455f, 2.15f + j * .19f, -5.2f + i * 1.3f, .04f, .1f, 1); b.q(0xf4f4f0, k * 1.462f, 1.45f, 0, .03f, .16f, 15.1f); for (int i = 0; i < 4; i++) b.q(STAHL, k * 1.48f, 1.25f + i * .42f, 7.1f, .06f, .05f, .5f); }
        for (int t = -1; t <= 1; t += 2) { // Führerstände mit schräger Front
            b.farbe(ro).viereck(-1.45f, 1.05f, t * 9.7f, t * 0 + 1.45f, 1.05f, t * 9.7f, 1.35f, 2.35f, t * 9.55f, -1.35f, 2.35f, t * 9.55f).viereck(1.45f, 1.05f, t * 9.7f, -1.45f, 1.05f, t * 9.7f, -1.35f, 2.35f, t * 9.55f, 1.35f, 2.35f, t * 9.55f);
            b.q(ro, 0, 1.7f, t * 8.55f, 2.9f, 1.32f, 2).q(SCHEIBE, 0, 2.85f, t * 8.4f, 2.7f, 1, 1.7f).q(ro, 0, 3.42f, t * 8.3f, 2.84f, .3f, 2.1f).q(ro, 0, 2.85f, t * 9.22f, .16f, 1, .1f).q(0xf4f4f0, 0, 1.45f, t * 9.68f, 2.8f, .16f, .08f).q(0xf0c020, 0, 1.0f, t * 9.75f, 2.7f, .2f, .1f); for (int k = -1; k <= 1; k += 2) b.q(ro, k * 1.38f, 2.85f, t * 9.2f, .14f, 1, .14f).q(ro, k * 1.38f, 2.85f, t * 7.7f, .14f, 1, .3f).rohr(DUNKEL, k * .85f, .75f, t * 9.95f, .24f, 1.0f, .24f, 8).q(t > 0 ? 0xfffbe0 : 0xff3020, k * .95f, 1.75f, t * 9.68f, .32f, .24f, .08f); b.q(0xfffbe0, 0, 3.4f, t * 9.36f, .3f, .2f, .06f); gestell(b, t * 6.4f); }
        gestell(b, 0); b.q(0x4a5058, 0, .6f, 3.2f, 1.9f, .5f, 1.6f).q(0x4a5058, 0, .6f, -3.2f, 1.9f, .5f, 1.6f); buegel(b, 5.4f); b.q(0xb03028, 0, 4, 1, .16f, .3f, .16f).q(0xb03028, 0, 4, -1, .16f, .3f, .16f).q(STAHL, 0, 4.16f, 0, .06f, .06f, 9); return new ModelInstance(b.modell(Bau.matt()));
    }
    /** 0 und 2: Container, 1: Baumstämme, 3: Kesselwagen, 4: Schotter, 5: Autos auf zwei Etagen. */
    static ModelInstance gueter(int i) {
        Bau b = new Bau(); java.util.Random r = new java.util.Random(i * 5 + 1); b.q(GRAU, 0, .92f, 0, 2.6f, .3f, 20).q(DUNKEL, 0, .7f, 0, .5f, .3f, 19); gestell(b, -7); gestell(b, 7); for (int t = -1; t <= 1; t += 2) for (int k = -1; k <= 1; k += 2) b.rohr(DUNKEL, k * .85f, .8f, t * 10.15f, .2f, 1.05f, .2f, 8);
        switch (i) {
            case 1 -> { for (int k = -1; k <= 1; k += 2) for (int j = 0; j < 6; j++) b.q(STAHL, k * 1.3f, 2.1f, -8.4f + j * 3.36f, .12f, 2.1f, .14f); for (int s = 0; s < 2; s++) for (int e = 0; e < 4; e++) for (int x = 0; x < 5 - e % 2; x++) { float q = .24f + r.nextFloat() * .04f, cx = (x - (4 - e % 2) / 2f) * .5f, cy = 1.32f + e * .44f, z = s == 0 ? -4.9f : 4.9f; stamm(b, cx, cy, z, q, 4.5f + r.nextFloat() * .25f); } }
            case 3 -> { stamm2(b, 0xe4e6e4, 0, 2.42f, 0, 1.36f, 9, 14); b.q(0xf08020, 0, 2.42f, 0, 2.76f, .3f, 12); for (int t = -1; t <= 1; t += 2) { b.q(0x5a6068, 0, 1.3f, t * 6.4f, 2.2f, .5f, .6f); for (int s = 0; s < 6; s++) b.q(STAHL, 1.46f, 1.2f + s * .42f, t * .3f, .06f, .06f, .06f); } for (int s = 0; s < 7; s++) b.q(STAHL, 1.46f, 1.2f + s * .42f, 0, .06f, .05f, .6f); b.q(STAHL, 0, 3.86f, 0, .9f, .08f, 7).rohr(STAHL, 0, 3.7f, 0, .45f, 4.05f, .45f, 10); }
            case 4 -> { int f = 0x7a5a3a; for (int k = -1; k <= 1; k += 2) { b.q(f, k * 1.3f, 1.95f, 0, .14f, 1.8f, 19.4f); for (int j = 0; j < 9; j++) b.q(Bau.heller(f, .8f), k * 1.4f, 1.95f, -9 + j * 2.25f, .1f, 1.8f, .2f); b.q(f, 0, 1.95f, k * 9.7f, 2.6f, 1.8f, .14f); } for (int j = 0; j < 60; j++) { float x = r.nextFloat() * 2 - 1, z = r.nextFloat() * 18 - 9; b.brocken(Bau.heller(0x8c8c88, .8f + r.nextFloat() * .4f), x, 2.5f + (1 - Math.abs(x)) * .7f, z, .55f, r); } b.q(0x80807c, 0, 2.2f, 0, 2.5f, 1, 19.2f); }
            case 5 -> { for (int k = -1; k <= 1; k += 2) { for (int j = 0; j < 6; j++) b.q(0x2f74b4, k * 1.36f, 2.4f, -9 + j * 3.6f, .12f, 2.8f, .2f); b.q(0x2f74b4, k * 1.36f, 2.75f, 0, .14f, .16f, 19.6f); } b.q(0x4a5058, 0, 2.7f, 0, 2.6f, .1f, 19.6f); int[] fa = {0xd83030, 0x3070c8, 0xf0f0ec, 0x2c3036, 0xe8b020, 0x3c9458}; for (int e = 0; e < 2; e++) for (int j = 0; j < 4; j++) { float z = -7.2f + j * 4.8f, y = 1.15f + e * 1.65f; int f = fa[r.nextInt(6)]; b.q(f, 0, y + .5f, z, 1.7f, .46f, 4.1f).q(SCHEIBE, 0, y + .92f, z - .2f, 1.5f, .42f, 2.1f).q(f, 0, y + 1.16f, z - .2f, 1.46f, .08f, 1.9f).q(0xfff4c8, .6f, y + .55f, z + 2.06f, .3f, .14f, .03f).q(0xfff4c8, -.6f, y + .55f, z + 2.06f, .3f, .14f, .03f); for (int k = -1; k <= 1; k += 2) for (int d = -1; d <= 1; d += 2) rad(b, k * .78f, y + .28f, z + d * 1.3f, .29f, .18f, k); } }
            default -> { int[] fa = {0xc04a28, 0x2a6aa8, 0x3a8a50, 0xd8a020}; for (int k = -1; k <= 1; k += 2) { int f = fa[(i + (k > 0 ? 1 : 0)) % 4]; float z = k * 4.9f; b.q(f, 0, 2.42f, z, 2.5f, 2.7f, 9.3f); for (int s = -1; s <= 1; s += 2) for (int j = 0; j < 13; j++) b.q(Bau.heller(f, .82f), s * 1.27f, 2.42f, z - 4.3f + j * .717f, .06f, 2.36f, .3f); for (int j = 0; j < 8; j++) b.q(Bau.heller(f, .86f), 0, 3.785f, z - 4 + j * 1.14f, 2.3f, .04f, .5f); for (int s = -1; s <= 1; s += 2) for (int d = -1; d <= 1; d += 2) b.q(Bau.heller(f, .7f), s * 1.22f, 2.42f, z + d * 4.6f, .16f, 2.76f, .16f); for (int s = -1; s <= 1; s += 2) b.q(0xf4f4f0, s * 1.31f, 3.1f, z + 2.6f, .03f, .5f, 1.6f).q(f, s * 1.33f, 3.1f, z + 2.6f, .02f, .16f, 1.2f); } }
        }
        return new ModelInstance(b.modell(Bau.matt()));
    }
    private static void stamm(Bau b, float x, float y, float z, float r, float halb) { stamm2(b, 0x7a5230, x, y, z, r, halb, 7); b.q(0xe0bc84, x, y, z, r * 1.35f, r * 1.35f, halb * 2 + .03f); }
    /** Liegender Zylinder längs zum Gleis. */
    private static void stamm2(Bau b, int f, float x, float y, float z, float r, float halb, int n) { for (int k = 0; k < n; k++) { float p = k * MathUtils.PI2 / n, q = (k + 1) * MathUtils.PI2 / n, x0 = x + MathUtils.sin(p) * r, y0 = y + MathUtils.cos(p) * r, x1 = x + MathUtils.sin(q) * r, y1 = y + MathUtils.cos(q) * r; b.farbe(f).viereck(x0, y0, z + halb, x1, y1, z + halb, x1, y1, z - halb, x0, y0, z - halb).dreieck(x, y, z + halb, x1, y1, z + halb, x0, y0, z + halb).dreieck(x, y, z - halb, x0, y0, z - halb, x1, y1, z - halb); } }
}
