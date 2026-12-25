package ch.blockcity.home;

import ch.blockcity.city.CityMap;
import ch.blockcity.minigames.Freizeit;
import ch.blockcity.minigames.Minigames;
import ch.blockcity.weltraum.Bau;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import java.util.Random;

/**
 * Einrichtung meiner Häuser in sieben Stilen. Die Möbel stehen in jedem Stil am gleichen Ort, damit Bett, Schrank und
 * Spieltische immer funktionieren. Farben, Formen und die Dekoration wechseln.
 */
final class Einrichtung {
    static final String[] NAMEN = {"Klassisch", "Modern", "Chalet", "Luxus", "Gamer", "Strand", "Weltraum"};
    static final String[] INFO = {"Warmes Holz und rote Teppiche", "Weiss, Beton und klare Linien", "Täfer, Felle und Kuhglocken", "Marmor, Gold und ein Flügel", "Neonlicht und drei Bildschirme", "Blau, Weiss und Treibholz", "Wie in der Raumstation"};
    /** Wand, Sockel, Boden, Boden 2, Holz, Polster, Decke, Teppich, Akzent, Lampenlicht. */
    static final int[][] F = {
            {0xe8dcc0, 0x8a5a34, 0x9a6a3c, 0x8c5e34, 0x7a4a28, 0x7a3a34, 0x3a5a9a, 0x9a2f36, 0xd8b060, 0xffe2a8},
            {0xf0f0ee, 0xd8d8d6, 0xb8b8b6, 0xacacaa, 0x2c2c30, 0x4c525c, 0x9aa4ae, 0xe0e0dc, 0xe87830, 0xfff4e0},
            {0xb0783f, 0x8a5628, 0x9c6430, 0x8c5626, 0x6a3e1c, 0xa83028, 0xc8302a, 0xe8e0d0, 0x2f6a3c, 0xffd890},
            {0xf4ead8, 0xe0c890, 0xf2eee6, 0x30302e, 0x4a2418, 0xe8dcc4, 0x5a1f3a, 0x6a1f34, 0xe0b440, 0xfff0c8},
            {0x24222e, 0x34304a, 0x2a2a34, 0x24242c, 0x18181e, 0x2c2c38, 0x5a28b8, 0x3a1f78, 0x30f0c8, 0xb060ff},
            {0xf6faf8, 0x9cc8d8, 0xd8c09a, 0xccb48c, 0xd8d0c0, 0x3a80b0, 0x58a8c8, 0xf0e4c8, 0xe86a50, 0xfff4d8},
            {0xd8dce4, 0x9aa2b0, 0x6a7080, 0x626878, 0xeceef2, 0x3a5aa0, 0xe88828, 0x2a3048, 0xe8a020, 0xc8f0ff}};

    private final Bau b = new Bau(), l = new Bau();
    private final HouseBuilder.Spec s;
    private final int st;
    private final int wand, sockel, boden, boden2, holz, polster, decke, teppich, akzent, lampe;
    private final float x0, x1, z0, z1, cx, cz;
    private final Random zf;
    private static final float Y = .12f, H = 3.5f;

    private Einrichtung(HouseBuilder.Spec s, int st) {
        this.s = s; this.st = st;
        int[] f = F[st];
        wand = f[0]; sockel = f[1]; boden = f[2]; boden2 = f[3]; holz = f[4]; polster = f[5]; decke = f[6]; teppich = f[7]; akzent = f[8]; lampe = f[9];
        x0 = s.x0() + .3f; x1 = s.x0() + s.w - .3f; z0 = s.zf() + .3f; z1 = s.zf() + s.d - .3f; cx = (x0 + x1) / 2; cz = (z0 + z1) / 2;
        zf = new Random(s.cells * 31L + st);
    }

    static Model bauen(HouseBuilder.Spec s, int stil) {
        Einrichtung e = new Einrichtung(s, stil);
        e.huelle(); e.schlafen(); e.wohnen(); e.kueche(); e.spiel(); e.trophaeen(); e.dekoration(); if (s.form > 0) e.luxus(); Etagen.lifttuer(e.b, e.l, s);
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        e.b.teil(mb, "moebel", Bau.matt());
        if (!e.l.leer()) e.l.teil(mb, "licht", Bau.leuchten(.32f, .32f, .3f));
        return mb.end();
    }

    // ---------- Plätze ----------
    static float sofaX(HouseBuilder.Spec s) { return s.x0() + s.w - 2.3f; }
    static float sofaZ(HouseBuilder.Spec s) { return s.zf() + Math.max(3.1f, s.d * .34f); }
    static boolean gross(HouseBuilder.Spec s) { return s.cells >= 3; }
    /** Mitte des Billardtischs in grossen Häusern. */
    static float tischX(HouseBuilder.Spec s) { return s.x0() + s.w * .6f; }
    static float tischZ(HouseBuilder.Spec s) { return s.zf() + s.d * .66f; }
    /** Dartscheibe an der Rückwand, zwischen Bett und Schrank. */
    static float dartX(HouseBuilder.Spec s) { return s.x0() + s.w * (gross(s) ? .42f : .56f); }
    static float dartZ(HouseBuilder.Spec s) { return s.zf() + s.d - .3f; }

    /** Möbel, an denen ich anstosse. Bei jedem Stil gleich. */
    static void koerper(CityMap m, HouseBuilder.Spec s, float ox, float oy, float oz) {
        float bx = ox + s.bedX() + .6f, bz = oz + s.bedZ(), sx = ox + sofaX(s), sz = oz + sofaZ(s), kx = ox + s.x0() + .3f, kz = oz + s.zf() + .5f;
        m.fest(bx - 1, oy, bz - 1.2f, bx + 1, oy + .62f, bz + 1.4f);
        m.fest(sx - 1.3f, oy, sz - .1f, sx + 1.3f, oy + .55f, sz + .85f); m.fest(sx - 1.3f, oy, sz + .65f, sx + 1.3f, oy + .98f, sz + .85f);
        m.fest(sx - 1.1f, oy, oz + s.zf() + .3f, sx + 1.1f, oy + .55f, oz + s.zf() + .75f);
        m.fest(kx, oy, kz, kx + .62f, oy + 1.02f, kz + (gross(s) ? 4.2f : 2.6f));
        float rz = oz + Math.min(s.zf() + s.d * .7f + .75f, s.wardZ() - 1.35f), rx = ox + s.x0() + s.w - .3f;
        m.fest(rx - .38f, oy, rz - .78f, rx, oy + 2, rz + .78f); // Regal mit den Andenken
        if (s.form > 0) for (float[] t : luxusteile(s)) m.fest(ox + t[0] - t[2], oy, oz + t[1] - t[3], ox + t[0] + t[2], oy + t[4], oz + t[1] + t[3]);
        if (gross(s)) { float tx = ox + tischX(s), tz = oz + tischZ(s); m.fest(tx - .8f, oy, tz - 1.4f, tx + .8f, oy + .9f, tz + 1.4f); m.fest(kx + 1.75f, oy, kz + 1.2f, kx + 2.45f, oy + .95f, kz + 3.2f); }
    }

    /** Zusätzliche Stücke der grossen Villen: Esstisch, Flügel, Kino, Aquarium und Säulen. Mitte x, z, halbe Masse, Höhe. */
    private static float[][] luxusteile(HouseBuilder.Spec s) {
        float a = s.x0(), z = s.zf(), w = s.w, d = s.d;
        return new float[][]{{a + w * .3f, z + d * .24f, 1.9f, .6f, .8f}, {a + w * .74f, z + d * .84f, .95f, .9f, 1}, {a + w * .62f, z + .75f, 1.3f, .32f, 1.9f}, {a + w * .22f, z + d - .75f, 1.1f, .3f, 1.5f}, {a + w * .5f - 2.6f, z + d * .5f, .28f, .28f, 3.5f}, {a + w * .5f + 2.6f, z + d * .36f, .28f, .28f, 3.5f}};
    }
    private void luxus() {
        float[][] t = luxusteile(s);
        float x = t[0][0], z = t[0][1]; // Esstisch mit acht Stühlen und Leuchter
        q(teppich, x, -.01f, z, 5, .03f, 3); q(holz, x, .68f, z, 3.8f, .1f, 1.2f); for (int i = -1; i <= 1; i += 2) q(ton(holz, .7f), x + i * 1.3f, 0, z, .2f, .68f, .9f);
        for (int i = 0; i < 4; i++) for (int k = -1; k <= 1; k += 2) { float sx = x - 1.35f + i * .9f, sz = z + k * .95f; q(polster, sx, .4f, sz, .46f, .1f, .46f); q(holz, sx, 0, sz, .38f, .4f, .38f); q(polster, sx, .5f, sz + k * .2f, .46f, .6f, .08f); q(0xf4f4f0, sx, .78f, z + k * .38f, .26f, .02f, .26f); }
        q(akzent, x, .78f, z, .16f, .3f, .16f); q(0x3f9a48, x, 1.05f, z, .4f, .3f, .4f); q(akzent, x, 2.6f, z, 1.8f, .06f, .5f); for (int i = 0; i < 5; i++) hell(lampe, x - .8f + i * .4f, 2.42f, z, .1f, .18f, .1f);
        x = t[1][0]; z = t[1][1]; // Flügel
        int fl = st == 3 ? 0x17171a : ton(holz, .6f); q(fl, x, .72f, z, 1.9f, .28f, 1.3f); q(fl, x + .25f, .72f, z + .75f, 1.3f, .28f, .3f); q(fl, x + .1f, 1.25f, z + .2f, 1.6f, .04f, 1.3f); for (float[] b : new float[][]{{-.8f, -.5f}, {.8f, -.5f}, {.2f, .7f}}) q(fl, x + b[0], 0, z + b[1], .12f, .72f, .12f); q(0xf4f4ee, x, .92f, z - .7f, 1.5f, .05f, .24f); for (int i = 0; i < 10; i++) q(0x101012, x - .68f + i * .15f, .96f, z - .66f, .06f, .03f, .14f); q(polster, x, .4f, z - 1.25f, .8f, .12f, .4f); q(fl, x, 0, z - 1.25f, .6f, .4f, .3f);
        x = t[2][0]; z = t[2][1]; // Bücherwand mit Lichtleiste
        q(ton(holz, .8f), x, 0, z, 2.6f, 1.9f, .5f); for (int r = 0; r < 4; r++) for (int i = 0; i < 12; i++) q(new int[]{0xa83028, 0x2f6a3c, 0x3a5a9a, 0xd8b060, 0xe8e0d0}[zf.nextInt(5)], x - 1.15f + i * .2f, .12f + r * .45f, z + .24f, .14f, .26f + zf.nextFloat() * .1f, .06f);
        x = t[3][0]; z = t[3][1]; // Aquarium
        q(ton(holz, .7f), x, 0, z, 2.2f, .6f, .6f); hell(0x2a90d0, x, .6f, z, 2.1f, .85f, .5f); q(ton(holz, .7f), x, 1.45f, z, 2.2f, .08f, .6f); for (int i = 0; i < 7; i++) q(new int[]{0xf08020, 0xf0d020, 0xe03050}[i % 3], x - .85f + i * .28f, .75f + zf.nextFloat() * .5f, z - .27f, .16f, .09f, .04f); q(0x2f9a50, x - .6f, .62f, z - .26f, .08f, .5f, .03f); q(0x2f9a50, x + .7f, .62f, z - .26f, .08f, .35f, .03f);
        for (int i = 4; i < 6; i++) { x = t[i][0]; z = t[i][1]; q(sockel, x, 0, z, .7f, .2f, .7f); q(ton(wand, .97f), x, .2f, z, .5f, H - .5f, .5f); q(sockel, x, H - .32f, z, .7f, .2f, .7f); }
        q(teppich, s.doorX(), -.01f, s.zf() + s.d * .4f, 1.8f, .025f, s.d * .62f); // Läufer durch die Halle
    }

    /** Grosse Stücke, die nur zu einem Stil gehören: Mitte x, z und halbe Masse. HomeSystem schiebt mich dort hinaus. */
    static float[] stueck(HouseBuilder.Spec s, int stil) {
        float vorn = s.zf() + .3f;
        return switch (stil) {
            case 3 -> gross(s) ? new float[]{s.x0() + s.w - 1.75f, sofaZ(s) + 2.3f, 1, .65f} : null;
            case 4 -> new float[]{Math.max(s.doorX() - 1.45f, s.x0() + 1.9f), vorn + .75f, .65f, .7f};
            case 6 -> new float[]{s.doorX() + 1.5f, vorn + .35f, .45f, .27f};
            default -> null;
        };
    }

    private void q(int f, float x, float y, float z, float sx, float sy, float sz) { b.q(f, x, Y + y + sy / 2, z, sx, sy, sz); }
    private void hell(int f, float x, float y, float z, float sx, float sy, float sz) { l.q(f, x, Y + y + sy / 2, z, sx, sy, sz); }
    private static int ton(int f, float k) { return Math.min(255, (int) ((f >> 16 & 255) * k)) << 16 | Math.min(255, (int) ((f >> 8 & 255) * k)) << 8 | Math.min(255, (int) ((f & 255) * k)); }

    // ---------- Boden und Wände ----------
    private void huelle() {
        float w = x1 - x0, d = z1 - z0;
        if (st == 1 || st == 3 || st == 6) { // Platten
            int nx = Math.round(w / 1.05f), nz = Math.round(d / 1.05f);
            q(ton(boden, .82f), cx, -.03f, cz, w, .02f, d);
            for (int i = 0; i < nx; i++) for (int j = 0; j < nz; j++) q(st == 3 ? (i + j) % 2 == 0 ? boden : boden2 : zf.nextBoolean() ? boden : boden2, x0 + (i + .5f) * w / nx, -.02f, z0 + (j + .5f) * d / nz, w / nx - .025f, .02f, d / nz - .025f);
        } else { // Riemen, versetzt verlegt
            int nx = Math.round(w / .42f);
            q(ton(boden, .7f), cx, -.03f, cz, w, .02f, d);
            for (int i = 0; i < nx; i++) for (int j = -1; j < d / 2.4f; j++) {
                float a = Math.max(z0, z0 + j * 2.4f + i % 3 * .8f), e = Math.min(z1, z0 + (j + 1) * 2.4f + i % 3 * .8f);
                if (e - a > .05f) q(ton(zf.nextBoolean() ? boden : boden2, .95f + zf.nextFloat() * .1f), x0 + (i + .5f) * w / nx, -.02f, (a + e) / 2, w / nx - .012f, .02f, e - a - .012f);
            }
        }
        float tl = s.doorX() - .92f, tr = s.doorX() + .92f;
        flaeche(x0, z0 + .02f, tl, z0 + .02f); flaeche(tr, z0 + .02f, x1, z0 + .02f); flaeche(x0, z1 - .02f, x1, z1 - .02f); flaeche(x0 + .02f, z0, x0 + .02f, z1); flaeche(x1 - .02f, z0, x1 - .02f, z1);
        q(wand, s.doorX(), 2.3f, z0 + .02f, 1.84f, H - 2.4f, .04f);
        fenster(true); if (gross(s)) fenster(false);
        // Lampen: je eine über Sofa und Küche
        haengelampe(sofaX(s), sofaZ(s) - .6f); haengelampe(x0 + 1.9f, z0 + 2);
        if (gross(s)) { haengelampe(tischX(s), tischZ(s) - .6f); haengelampe(tischX(s), tischZ(s) + .6f); }
    }
    /** Wandverkleidung mit Sockel, je nach Stil mit Täfer, Goldleiste oder Lichtband. */
    private void flaeche(float ax, float az, float bx, float bz) {
        float w = Math.abs(bx - ax), d = Math.abs(bz - az), mx = (ax + bx) / 2, mz = (az + bz) / 2, dick = .04f;
        boolean laengs = w > d; float lang = Math.max(w, d);
        q(wand, mx, 0, mz, laengs ? w : dick, H - .1f, laengs ? dick : d);
        q(sockel, mx, 0, mz, laengs ? w : dick + .03f, .12f, laengs ? dick + .03f : d);
        if (st == 0 || st == 2 || st == 5) {
            float hoch = st == 2 ? H - .2f : 1; int n = Math.max(1, Math.round(lang / .34f));
            for (int i = 0; i < n; i++) { float t = -lang / 2 + (i + .5f) * lang / n; q(ton(st == 5 ? wand : sockel, i % 2 == 0 ? 1 : .93f), laengs ? mx + t : mx, .1f, laengs ? mz : mz + t, laengs ? lang / n - .02f : dick + .02f, hoch - .1f, laengs ? dick + .02f : lang / n - .02f); }
            q(ton(sockel, .8f), mx, hoch, mz, laengs ? w : dick + .05f, .06f, laengs ? dick + .05f : d);
        }
        if (st == 3) { q(akzent, mx, 2.95f, mz, laengs ? w : dick + .04f, .05f, laengs ? dick + .04f : d); q(akzent, mx, .9f, mz, laengs ? w : dick + .03f, .03f, laengs ? dick + .03f : d); }
        if (st == 4) hell(mx < cx ? 0x30f0c8 : 0xc040ff, mx, 2.7f, mz, laengs ? w : dick + .05f, .05f, laengs ? dick + .05f : d);
        if (st == 6) { hell(0xa0e8ff, mx, 2.5f, mz, laengs ? w : dick + .05f, .07f, laengs ? dick + .05f : d); int n = Math.max(1, Math.round(lang / 1.3f)); for (int i = 0; i <= n; i++) { float t = -lang / 2 + i * lang / n; q(sockel, laengs ? mx + t : mx, 0, laengs ? mz : mz + t, laengs ? .1f : dick + .06f, H - .1f, laengs ? dick + .06f : .1f); } }
    }
    private void fenster(boolean links) {
        float x = links ? x0 + .06f : x1 - .06f, d = s.d * .4f, m = s.zf() + s.d / 2, v = links ? .03f : -.03f;
        hell(st == 6 ? 0x0a1028 : 0xb8e0f8, x, 1.05f, m, .03f, 1.15f, d);
        if (st == 6) for (int i = 0; i < 26; i++) hell(0xffffff, x + v, 1.1f + zf.nextFloat() * 1.05f, m + (zf.nextFloat() - .5f) * (d - .1f), .012f, .025f, .025f);
        q(st == 3 ? akzent : ton(holz, 1.1f), x + v, 1, m, .06f, .07f, d + .16f); q(st == 3 ? akzent : ton(holz, 1.1f), x + v, 2.2f, m, .06f, .07f, d + .16f);
        for (int i = -1; i <= 1; i++) q(st == 3 ? akzent : ton(holz, 1.1f), x + v, 1, m + i * d / 2, .055f, 1.25f, .07f);
        if (st != 6 && st != 1) for (int i = -1; i <= 1; i += 2) for (int k = 0; k < 4; k++) q(ton(st == 5 ? 0xf4f8fa : st == 4 ? 0x3a2a60 : teppich, k % 2 == 0 ? 1 : .88f), x + v * 2.2f, .35f, m + i * (d / 2 + .08f + k * .1f), .06f, 2.2f, .1f);
    }
    private void haengelampe(float x, float z) {
        q(0x202020, x, 2.75f, z, .02f, .7f, .02f);
        if (st == 3) { b.rohr(akzent, x, Y + 2.55f, z, .34f, Y + 2.62f, .34f, 12); for (int i = 0; i < 6; i++) l.q(lampe, x + (float) Math.sin(i * 1.047f) * .3f, Y + 2.7f, z + (float) Math.cos(i * 1.047f) * .3f, .05f, .14f, .05f); }
        else if (st == 1) l.kugel((a, c, d) -> lampe, x, Y + 2.6f, z, .17f, 1, 10, 7, -1);
        else if (st == 4 || st == 6) hell(lampe, x, 2.72f, z, st == 4 ? .1f : .9f, .06f, 1.1f);
        else { b.rohr(st == 5 ? 0xe0c890 : teppich, x, Y + 2.45f, z, .3f, Y + 2.75f, .1f, 10); l.kugel((a, c, d) -> lampe, x, Y + 2.46f, z, .1f, 1, 8, 6, -1); }
    }

    // ---------- Bett und Schrank ----------
    private void schlafen() {
        float x = s.bedX() + .6f, z = s.bedZ();
        matte(x + .5f, z - .5f, 3.4f, 2.6f);
        if (st == 6) { b.rohr(0xe0e4ec, x, Y, z, .95f, Y + .4f, 1.1f, 14); hell(0x60d0ff, x, .1f, z - 1.3f, 1.6f, .05f, .03f); }
        else q(holz, x, st == 1 ? .1f : 0, z, 2, .32f, 2.6f);
        q(0xf8f6f0, x, .32f, z, 1.9f, .22f, 2.5f);
        q(decke, x, .4f, z - .42f, 1.96f, .2f, 1.7f); q(ton(decke, 1.25f), x, .605f, z + .36f, 1.96f, .02f, .24f);
        if (st == 2) for (int i = 0; i < 4; i++) { q(0xf0f0f0, x - .7f + i * .47f, .602f, z - .42f, .06f, .01f, 1.7f); q(0xf0f0f0, x, .603f, z - 1.1f + i * .42f, 1.96f, .01f, .06f); }
        for (int i = -1; i <= 1; i += 2) { q(0xffffff, x + i * .45f, .54f, z + .92f, .74f, .16f, .42f); q(akzent, x + i * .45f, .64f, z + .7f, .42f, .3f, .12f); }
        float kopf = st == 3 ? 1.7f : st == 1 ? .95f : 1.25f;
        q(st == 3 ? polster : holz, x, 0, z + 1.36f, 2.1f, kopf, .12f);
        if (st == 3) { for (int i = 0; i < 5; i++) for (int j = 0; j < 3; j++) q(akzent, x - .8f + i * .4f, .8f + j * .3f, z + 1.29f, .04f, .04f, .02f); q(akzent, x, kopf, z + 1.36f, 2.2f, .07f, .16f); }
        if (st == 4) hell(0xff40b0, x, 1.3f, z + 1.36f, 2.1f, .05f, .06f);
        // Nachttisch mit Lampe und Buch
        float nx = x + 1.35f, nz = z + 1.1f;
        q(holz, nx, 0, nz, .5f, .5f, .45f); q(ton(holz, 1.3f), nx, .28f, nz - .23f, .4f, .15f, .02f); q(akzent, nx, .34f, nz - .25f, .1f, .03f, .02f);
        q(0x303030, nx, .5f, nz + .05f, .14f, .03f, .14f); q(0x303030, nx, .53f, nz + .05f, .03f, .2f, .03f); hell(lampe, nx, .72f, nz + .05f, .24f, .2f, .24f); q(akzent, nx - .1f, .5f, nz - .12f, .16f, .04f, .12f);
        // Schrank: gleiche Masse wie der Körper in HouseBuilder
        float wx = s.wardX(), wz = s.wardZ();
        q(holz, wx, 0, wz, 1.2f, 2.3f, .78f);
        for (int i = -1; i <= 1; i += 2) { q(st == 3 ? 0xd8e4e8 : ton(holz, 1.25f), wx + i * .29f, .12f, wz - .4f, .53f, 2.05f, .03f); q(akzent, wx + i * .06f, 1.05f, wz - .43f, .03f, .25f, .03f); }
    }
    private void matte(float x, float z, float w, float d) {
        x = Math.max(x0 + w / 2 + .05f, Math.min(x1 - w / 2 - .05f, x)); z = Math.min(z1 - d / 2 - .05f, z);
        q(teppich, x, 0, z, w, .015f, d); q(ton(teppich, st == 4 ? 1.6f : .78f), x, .014f, z, w - .3f, .004f, d - .3f); q(teppich, x, .017f, z, w - .42f, .004f, d - .42f);
        if (st == 0 || st == 3) for (int i = 0; i < 3; i++) q(akzent, x - w * .28f + i * w * .28f, .02f, z, .3f, .003f, .3f);
    }

    // ---------- Stube ----------
    private void wohnen() {
        float x = sofaX(s), z = sofaZ(s), zt = z0 + .3f;
        matte(x, (z + zt) / 2, 3, 2.3f);
        // Sofa schaut zur Vorderwand
        q(ton(polster, .8f), x, .08f, z + .35f, 2.6f, .3f, .9f);
        for (int i = -1; i <= 1; i++) { q(polster, x + i * .73f, .36f, z + .26f, .7f, .17f, .68f); q(ton(polster, 1.12f), x + i * .73f, .5f, z + .66f, .7f, .46f, .2f); }
        for (int i = -1; i <= 1; i += 2) { q(ton(polster, .92f), x + i * 1.22f, .08f, z + .35f, .18f, .58f, .92f); q(akzent, x + i * .85f, .54f, z + .46f, .38f, .34f, .13f); }
        if (st == 1 || st == 3) for (int i = -1; i <= 1; i += 2) for (int k = 0; k < 2; k++) q(st == 3 ? akzent : 0xb8b8bc, x + i * 1.15f, 0, z + k * .7f, .06f, .09f, .06f);
        // Salontisch
        float tz = z - .75f;
        if (st == 1 || st == 3) { q(0x9ac0c8, x, .38f, tz, 1.2f, .03f, .6f); for (int i = -1; i <= 1; i += 2) q(st == 3 ? akzent : holz, x + i * .5f, 0, tz, .06f, .38f, .5f); }
        else if (st == 2) { b.rohr(0x8a5a30, x, Y, tz, .36f, Y + .4f, .38f, 9).rohr(0xc89a60, x, Y + .4f, tz, .35f, Y + .41f, .35f, 9); }
        else { q(holz, x, .32f, tz, 1.2f, .07f, .6f); for (int i = -1; i <= 1; i += 2) for (int k = -1; k <= 1; k += 2) q(holz, x + i * .5f, 0, tz + k * .22f, .07f, .32f, .07f); }
        q(akzent, x - .3f, .41f, tz, .22f, .03f, .3f); q(0xf0f0e8, x + .25f, .41f, tz + .08f, .1f, .1f, .1f); q(0x202024, x + .05f, .41f, tz - .12f, .06f, .025f, .2f);
        // Fernsehmöbel mit Bildschirm
        q(holz, x, 0, zt, 2.2f, .5f, .42f); for (int i = -1; i <= 1; i++) q(ton(holz, 1.3f), x + i * .72f, .08f, zt + .215f, .66f, .34f, .02f);
        float gb = st == 4 ? 2.5f : st == 2 ? 1.5f : 2;
        q(0x101014, x, .78f, z0 + .1f, gb, 1.1f, .07f); hell(st == 4 ? 0x5a2ad0 : 0x3a88c8, x, .83f, z0 + .145f, gb - .1f, 1, .02f);
        hell(0x7ad068, x, .83f, z0 + .16f, gb - .1f, .3f, .01f); hell(0xf0d060, x + gb * .28f, 1.45f, z0 + .16f, .16f, .16f, .01f); hell(0xe85040, x - gb * .2f, 1.1f, z0 + .165f, .3f, .22f, .01f);
        for (int i = -1; i <= 1; i += 2) { q(0x18181c, x + i * (gb / 2 + .2f), .5f, zt, .2f, .55f, .22f); q(0x505058, x + i * (gb / 2 + .2f), .62f, zt + .115f, .12f, .12f, .01f); q(0x505058, x + i * (gb / 2 + .2f), .82f, zt + .115f, .12f, .12f, .01f); }
        stehlampe(x1 - .4f, z + 1.3f);
        pflanze(x1 - .45f, z0 + .45f, 1); pflanze(x0 + .4f, s.bedZ() - 1.75f, .8f);
        bild(x0 + .07f, 1.7f, s.bedZ() + .3f, false); bild(s.bedX() + .6f, 1.9f, z1 - .07f, true);
    }
    private void stehlampe(float x, float z) {
        b.rohr(0x303034, x, Y, z, .17f, Y + .04f, .17f, 10); q(st == 3 ? akzent : 0x303034, x, .04f, z, .035f, 1.5f, .035f);
        l.rohr(lampe, x, Y + 1.45f, z, .24f, Y + 1.8f, .15f, 10);
    }
    private void pflanze(float x, float z, float k) {
        if (st == 6) { b.rohr(0xe8ecf0, x, Y, z, .22f, Y + .5f, .22f, 10); l.kugel((a, c, d) -> 0x60e0a0, x, Y + .75f, z, .26f, 1, 9, 7, -1); return; }
        b.rohr(st == 1 ? 0xf0f0f0 : st == 3 ? akzent : 0xb8683c, x, Y, z, .16f * k, Y + .34f * k, .22f * k, 9);
        if (st == 5) { q(0x9a7a50, x, .3f, z, .09f, 1.1f * k, .09f); for (int i = 0; i < 7; i++) blatt(x, Y + 1.45f * k, z, i * .9f, .75f * k, -.25f, 0x3a9a4a); }
        else for (int i = 0; i < 11; i++) blatt(x, Y + .3f * k, z, i * 1.9f, (.35f + i % 3 * .1f) * k, (.7f + i % 4 * .16f) * k, i % 2 == 0 ? 0x3a8a40 : 0x4aa04a);
    }
    private void blatt(float x, float y, float z, float w, float r, float hoch, int f) {
        float sx = (float) Math.sin(w), sz = (float) Math.cos(w), h = r * .28f, ex = x + sx * r, ez = z + sz * r, ey = y + hoch, mx = x + sx * r * .5f, mz = z + sz * r * .5f, my = y + hoch * .75f + .08f;
        b.farbe(f).viereck(x, y, z, mx - sz * h, my, mz + sx * h, ex, ey, ez, mx + sz * h, my, mz - sx * h); b.farbe(ton(f, .85f)).viereck(x, y, z, mx + sz * h, my, mz - sx * h, ex, ey, ez, mx - sz * h, my, mz + sx * h);
    }
    /** Bild an der Rückwand (hinten) oder an der linken Wand. */
    private void bild(float x, float y, float z, boolean hinten) {
        float w = 1.1f, h = .75f; int rahmen = st == 3 ? akzent : ton(holz, .9f);
        teil(rahmen, x, y, z, w + .12f, h + .12f, 0, 0, .03f, hinten);
        int[] m = switch (st) { case 2 -> new int[]{0x8ac0e8, 0xf4f4f8, 0x3a7a40}; case 5 -> new int[]{0xf8c878, 0x2a80b8, 0xf0e0a8}; case 6 -> new int[]{0x0a0e20, 0x4a80c8, 0xc8c8cc}; case 4 -> new int[]{0x180a30, 0xff40b0, 0x30f0c8}; case 1 -> new int[]{0xf4f4f0, 0xe87830, 0x2c2c30}; case 3 -> new int[]{0x4a2a20, 0xe0b880, 0x6a1f34}; default -> new int[]{0xa8d0e8, 0xe8c050, 0x5a9048}; };
        teil(m[0], x, y, z, w, h, 0, 0, .05f, hinten); teil(m[1], x, y, z, w * .4f, h * .45f, -.12f, .04f, .06f, hinten); teil(m[2], x, y, z, w, h * .28f, 0, -h * .36f, .065f, hinten);
    }
    private void teil(int f, float x, float y, float z, float w, float h, float a, float o, float v, boolean hinten) {
        if (hinten) b.q(f, x + a, Y + y + o, z - v / 2, w, h, v); else b.q(f, x + v / 2, Y + y + o, z + a, v, h, w);
    }

    // ---------- Küche ----------
    private void kueche() {
        float x = x0 + .31f, z = z0 + .2f, lang = gross(s) ? 4.2f : 2.6f; int n = Math.round(lang / .65f); float e = lang / n;
        int front = st == 0 || st == 2 ? ton(holz, 1.25f) : st == 3 ? 0x2c3a34 : st == 5 ? 0x9cc8d8 : st == 4 ? 0x2c2a38 : 0xf4f4f4, platte = st == 3 ? 0xf0ece4 : st == 1 || st == 6 ? 0x3c4048 : st == 4 ? 0x141418 : 0xc8a878;
        q(ton(front, .8f), x, 0, z + lang / 2, .56f, .9f, lang); q(platte, x + .01f, .9f, z + lang / 2, .64f, .05f, lang + .04f);
        for (int i = 0; i < n; i++) { q(front, x + .285f, .1f, z + (i + .5f) * e, .02f, .76f, e - .04f); q(st == 3 ? akzent : 0xb8b8bc, x + .305f, .74f, z + (i + .5f) * e, .02f, .03f, .24f); }
        // Herd mit Pfannen, Spülbecken, Kühlschrank am Ende
        float hz = z + e * 1.5f, sz2 = z + lang - e * 1.2f;
        q(0x141416, x, .95f, hz, .5f, .01f, .55f); for (int i = 0; i < 4; i++) hell(i == 1 ? 0xff5030 : 0x3a3a40, x - .11f + i % 2 * .22f, .96f, hz - .13f + i / 2 * .26f, .13f, .006f, .13f);
        b.rohr(0xb0b0b8, x - .11f, Y + .965f, hz + .13f, .09f, Y + 1.1f, .09f, 10); q(0x202020, x + .05f, 1.06f, hz + .13f, .2f, .02f, .03f);
        q(0xb8bcc4, x, .945f, sz2, .42f, .012f, .5f); q(0x7a8088, x, .952f, sz2, .32f, .01f, .4f); q(0xc8ccd4, x - .24f, .95f, sz2, .03f, .28f, .03f); q(0xc8ccd4, x - .16f, 1.2f, sz2, .18f, .03f, .03f);
        // Oberschränke und Dunstabzug, das Fenster beginnt weiter hinten
        float oben = Math.min(lang, s.d * .3f - .55f);
        q(front, x - .12f, 1.55f, z + oben / 2, .34f, .75f, oben); q(ton(front, .8f), x + .055f, 1.57f, z + oben / 2, .01f, .7f, .02f); hell(lampe, x - .05f, 1.53f, z + oben / 2, .1f, .02f, oben - .1f);
        q(0xe8e4d8, x - .15f, .95f, z + .25f, .16f, .24f, .16f); q(akzent, x + .05f, .95f, z + .22f, .1f, .16f, .1f); q(0xd83830, x - .05f, .95f, z + lang - .2f, .12f, .1f, .12f); q(0xf0b030, x + .08f, .95f, z + lang - .15f, .1f, .09f, .1f);
        if (gross(s)) { // Kochinsel mit Barhockern
            float ix = x + 1.79f, iz = z + 2.2f;
            q(front, ix, 0, iz, .6f, .88f, 1.9f); q(platte, ix, .88f, iz, .8f, .06f, 2.1f);
            for (int i = -1; i <= 1; i++) { b.rohr(0x505058, ix + .75f, Y, iz + i * .65f, .16f, Y + .03f, .16f, 9); q(0x505058, ix + .75f, 0, iz + i * .65f, .05f, .62f, .05f); b.rohr(polster, ix + .75f, Y + .62f, iz + i * .65f, .19f, Y + .7f, .19f, 10); }
            b.rohr(0xf0f0e8, ix, Y + .94f, iz, .12f, Y + 1.05f, .22f, 12); for (int i = 0; i < 4; i++) b.kugel((a, c, d) -> 0xe08828, ix - .08f + i % 2 * .15f, Y + 1.08f, iz - .07f + i / 2 * .14f, .07f, 1, 7, 5, -1);
        }
    }

    // ---------- Billard und Darts ----------
    private void spiel() {
        if (gross(s)) {
            float x = tischX(s), z = tischZ(s); int tuch = st == 4 ? 0x5a28b8 : st == 3 ? 0x7a1f34 : st == 5 ? 0x2a80a8 : 0x1f8050;
            matte(x, z, 3.2f, 4);
            q(holz, x, .6f, z, 1.58f, .24f, 2.8f); q(tuch, x, .84f, z, 1.3f, .02f, 2.52f);
            for (int i = -1; i <= 1; i += 2) { q(ton(holz, 1.2f), x + i * .72f, .84f, z, .14f, .06f, 2.8f); q(ton(holz, 1.2f), x, .84f, z + i * 1.33f, 1.58f, .06f, .14f); for (int k = -1; k <= 1; k += 2) q(ton(holz, .8f), x + i * .6f, 0, z + k * 1.15f, .16f, .6f, .16f); }
            int[] f = {0xf8f6ec, 0xd02a22, 0x2450c8, 0xd02a22, 0x2450c8, 0x16161a, 0xd02a22, 0x2450c8};
            for (int i = 0; i < 8; i++) { int fb = f[i]; b.kugel((a, c, d) -> fb, x - .4f + zf.nextFloat() * .8f, Y + .895f, z - 1 + i * .27f, .035f, 1, 8, 6, -1); }
            b.q(0xd8a860, x + .2f, Y + .92f, z - .2f, .025f, .025f, 1.45f);
        }
        float x = dartX(s), z = z1 - .05f;
        q(ton(holz, .7f), x, 1.15f, z, .86f, .95f, .04f);
        b.q(0x141414, x, Y + 1.63f, z - .04f, .56f, .56f, .04f).q(0xe8dcb8, x, Y + 1.63f, z - .065f, .42f, .42f, .02f).q(0x141414, x, Y + 1.63f, z - .077f, .3f, .3f, .01f).q(0xb82a22, x, Y + 1.63f, z - .085f, .2f, .2f, .01f).q(0x1f8a48, x, Y + 1.63f, z - .092f, .08f, .08f, .01f);
        q(0xf0f0e0, x, 0, z - 2.3f, .8f, .006f, .05f);
    }

    // ---------- Vitrine mit Erinnerungen ----------
    private void trophaeen() {
        float x = x1 - .19f, z = cz + s.d * .2f + .75f; // neben dem Fenster
        z = Math.min(z, s.wardZ() - 1.35f);
        q(holz, x, 0, z, .34f, .06f, 1.5f); q(ton(holz, .8f), x + .15f, 0, z, .04f, 2, 1.5f); for (int i = -1; i <= 1; i += 2) q(holz, x, 0, z + i * .75f, .34f, 2, .05f);
        for (int r = 1; r <= 3; r++) q(holz, x, r * .5f, z, .34f, .04f, 1.5f); q(holz, x, 2, z, .36f, .05f, 1.55f); hell(lampe, x + .1f, 1.95f, z, .04f, .03f, 1.4f);
        int n = 0;
        n = pokal(n, x, z, Freizeit.golfRekord > 0, 0); n = pokal(n, x, z, Freizeit.billardSiege > 0, 1); n = pokal(n, x, z, Freizeit.dartSiege > 0, 2); n = pokal(n, x, z, Freizeit.boxStufe > 0, 3);
        n = pokal(n, x, z, Freizeit.fische > 0, 4); n = pokal(n, x, z, ch.blockcity.weltraum.Weltraum.warOben(), 5); n = pokal(n, x, z, Minigames.bestRaceMs > 0, 6); n = pokal(n, x, z, Minigames.bestBowl > 0, 7); n = pokal(n, x, z, Minigames.bestBasket > 0, 8);
        for (int i = 0; i < 9; i++) if (i >= n) for (int k = 0; k < 3; k++) q(new int[]{0xa03030, 0x305a90, 0x3a7a4a, 0xc0a040, 0x7a4a90}[zf.nextInt(5)], x, 1.54f - i / 3 * .5f, z - .55f + i % 3 * .5f + k * .07f, .2f, .26f + zf.nextFloat() * .1f, .055f);
    }
    /** Jede Freizeitart hinterlässt ein Andenken. Leere Plätze füllen Bücher. */
    private int pokal(int n, float x, float z, boolean da, int art) {
        if (!da) return n;
        float y = 1.54f - n / 3 * .5f, zz = z - .48f + n % 3 * .48f, yy = Y + y;
        int gold = 0xe8bc40;
        switch (art) {
            case 0 -> { q(0x2f8a4c, x, y, zz, .2f, .03f, .2f); q(0xf0f0f0, x, y + .03f, zz, .015f, .3f, .015f); q(0xd83a30, x, y + .24f, zz + .06f, .01f, .09f, .11f); b.kugel((a, c, d) -> 0xffffff, x - .06f, yy + .06f, zz - .05f, .03f, 1, 7, 5, -1); }
            case 1 -> b.kugel((a, c, d) -> a < -.72f ? 0xf8f8f8 : 0x141418, x, yy + .13f, zz, .13f, 1, 12, 9, -1);
            case 2 -> { q(0x303030, x, y, zz, .16f, .05f, .16f); b.rohr(0xc8c8d0, x, yy + .05f, zz, .008f, yy + .2f, .016f, 6); q(0xd83028, x, y + .2f, zz, .01f, .12f, .11f); q(0xd83028, x, y + .2f, zz, .11f, .12f, .01f); }
            case 3 -> { q(0x202020, x, y + .08f, zz, .04f, .14f, .42f); q(gold, x - .03f, y + .04f, zz, .03f, .22f, .2f); q(0xd02828, x - .05f, y + .11f, zz, .02f, .08f, .08f); }
            case 4 -> { q(0x7a5030, x, y, zz, .1f, .04f, .36f); q(0x6a8048, x, y + .1f, zz, .07f, .13f, .26f); q(0x8aa060, x, y + .08f, zz + .17f, .03f, .17f, .08f); }
            case 5 -> { q(0x303848, x, y, zz, .2f, .04f, .2f); l.brocken(0x50e0ff, x, yy + .16f, zz, .1f, new Random(3)); }
            case 6 -> { b.rohr(gold, x, yy, zz, .08f, yy + .04f, .08f, 9).rohr(gold, x, yy + .04f, zz, .02f, yy + .16f, .02f, 7).rohr(gold, x, yy + .16f, zz, .04f, yy + .33f, .1f, 10); for (int i = -1; i <= 1; i += 2) q(gold, x, y + .2f, zz + i * .11f, .02f, .09f, .04f); }
            case 7 -> b.rohr(0xf4f4f0, x, yy, zz, .04f, yy + .1f, .065f, 9).rohr(0xf4f4f0, x, yy + .1f, zz, .065f, yy + .22f, .025f, 9).rohr(0xd02828, x, yy + .22f, zz, .026f, yy + .24f, .026f, 9).kugel((a, c, d) -> 0xf4f4f0, x, yy + .28f, zz, .045f, 1, 8, 6, -1);
            default -> b.kugel((a, c, d) -> Math.abs(a) < .12f || Math.abs(d) < .12f ? 0x20140c : 0xe07828, x, yy + .13f, zz, .13f, 1, 14, 9, -1);
        }
        return n + 1;
    }

    // ---------- Was jeden Stil ausmacht ----------
    private void dekoration() {
        float mx = gross(s) ? s.x0() + s.w * .38f : cx, mz = z1 - .5f;
        switch (st) {
            case 0 -> { // Kaminecke mit Uhr neben der Tür
                float x = s.doorX() + 1.35f; q(holz, x, 0, z0 + .2f, .4f, 1.9f, .3f); q(0xf4eed8, x, 1.4f, z0 + .36f, .28f, .28f, .02f); q(0x202020, x, 1.53f, z0 + .375f, .02f, .11f, .01f); q(akzent, x, .7f, z0 + .36f, .1f, .5f, .02f);
            }
            case 1 -> { q(akzent, s.doorX() - 1.4f, 0, z0 + .4f, .5f, .45f, .5f); b.kugel((a, c, d) -> 0x2c2c30, s.doorX() - 1.4f, Y + .72f, z0 + .4f, .26f, 1, 10, 8, -1); }
            case 2 -> { // Kuhglocken, Ski und ein Hirschgeweih
                for (int i = 0; i < 4; i++) { float x = s.bedX() - .2f + i * .5f, k = 1 + i * .15f; q(0x2a1a10, x, 2.72f, z1 - .12f, .1f, .3f, .03f); b.rohr(0xc8963a, x, Y + 2.5f, z1 - .16f, .13f * k, Y + 2.74f, .07f * k, 9); }
                for (int i = 0; i < 2; i++) { q(0xd03030, s.doorX() + 1.25f + i * .16f, 0, z0 + .12f, .1f, 1.85f, .03f); q(0xf0f0f0, s.doorX() + 1.25f + i * .16f, .8f, z0 + .14f, .1f, .3f, .02f); }
                float x = sofaX(s); q(0x7a5030, x, 2.25f, z0 + .1f, .3f, .4f, .06f); q(0xb08050, x, 2.32f, z0 + .22f, .16f, .24f, .24f);
                for (int i = -1; i <= 1; i += 2) { q(0xe8dcc0, x + i * .2f, 2.56f, z0 + .2f, .3f, .04f, .04f); q(0xe8dcc0, x + i * .33f, 2.56f, z0 + .2f, .04f, .3f, .04f); q(0xe8dcc0, x + i * .2f, 2.56f, z0 + .2f, .04f, .2f, .04f); }
                q(0xf0ece0, sofaX(s) - .3f, .02f, sofaZ(s) - .75f, 1.7f, .02f, 1.2f);
            }
            case 3 -> { // Säulen, Büste, in grossen Häusern ein Flügel
                for (int i = -1; i <= 1; i += 2) { float x = s.doorX() + i * 1.3f; b.rohr(0xf4f0e8, x, Y, z0 + .35f, .2f, Y + .12f, .2f, 12).rohr(0xf4f0e8, x, Y + .12f, z0 + .35f, .14f, Y + 2.9f, .12f, 12).rohr(akzent, x, Y + 2.9f, z0 + .35f, .13f, Y + 3.05f, .21f, 12); }
                if (gross(s)) {
                    float x = x1 - 1.3f, z = sofaZ(s) + 2.3f; q(0x101012, x, .62f, z, 1.5f, .3f, 1.3f); q(0x101012, x - .85f, .6f, z, .3f, .1f, 1.3f); q(0xf8f8f4, x - .86f, .7f, z, .2f, .02f, 1.2f); for (int i = 0; i < 14; i++) if (i % 7 != 2 && i % 7 != 6) q(0x101012, x - .82f, .72f, z - .55f + i * .085f, .12f, .015f, .04f);
                    for (int i = -1; i <= 1; i++) q(0x101012, x + (i == 0 ? .6f : -.6f), 0, z + i * .5f, .08f, .62f, .08f);
                    b.farbe(0x18181c).viereck(x - .7f, Y + .93f, z + .62f, x + .74f, Y + .93f, z + .62f, x + .74f, Y + 1.7f, z + .1f, x - .7f, Y + 1.7f, z + .1f); b.farbe(0x202026).viereck(x - .7f, Y + 1.7f, z + .1f, x + .74f, Y + 1.7f, z + .1f, x + .74f, Y + .93f, z + .62f, x - .7f, Y + .93f, z + .62f);
                    q(polster, x - 1.4f, .4f, z, .4f, .1f, .8f); q(0x101012, x - 1.4f, 0, z, .3f, .4f, .6f);
                }
            }
            case 4 -> { // Spielplatz mit drei Bildschirmen und Rennsitz
                float x = s.doorX() - 1.45f, z = z0 + .42f; if (x < x0 + 1.6f) x = x0 + 1.6f;
                q(holz, x, .72f, z, 1.3f, .05f, .65f); for (int i = -1; i <= 1; i += 2) q(0x30303a, x + i * .58f, 0, z, .06f, .72f, .55f);
                for (int i = -1; i <= 1; i++) { q(0x101014, x + i * .43f, .92f, z - .18f, .41f, .28f, .03f); hell(new int[]{0xff40b0, 0x30f0c8, 0x5a80ff}[i + 1], x + i * .43f, .94f, z - .16f, .38f, .24f, .01f); }
                hell(0xff40b0, x, .772f, z + .16f, .5f, .02f, .16f); q(0x18181e, x + .5f, .77f, z, .2f, .4f, .4f); hell(0x30f0c8, x + .5f, .85f, z + .205f, .1f, .24f, .01f);
                q(0xd02848, x, .42f, z + .85f, .5f, .1f, .48f); q(0xd02848, x, .5f, z + 1.1f, .5f, .8f, .12f); q(0x18181e, x, .1f, z + .85f, .07f, .34f, .07f); q(0x18181e, x, .04f, z + .85f, .5f, .05f, .5f);
                for (int i = 0; i < 3; i++) hell(new int[]{0xff40b0, 0x5a80ff, 0x30f0c8}[i], sofaX(s) - .8f + i * .8f, 2.2f, z0 + .06f, .5f, .3f, .03f);
            }
            case 5 -> { // Surfbretter, Rettungsring, Steuerrad
                for (int i = 0; i < 2; i++) { float x = s.doorX() + 1.35f + i * .42f; if (x > sofaX(s) - 1.35f) break; int f = i == 0 ? 0xe86a50 : 0xf0c840; q(f, x, .1f, z0 + .14f, .36f, 1.7f, .06f); q(f, x, 1.8f, z0 + .14f, .22f, .22f, .06f); q(0xffffff, x, .1f, z0 + .175f, .05f, 1.8f, .02f); }
                float x = s.bedX() + 1.9f; for (int i = 0; i < 12; i++) { double a = i * Math.PI / 6; b.q(i % 3 == 0 ? 0xe84a3a : 0xf8f8f8, x + (float) Math.sin(a) * .3f, Y + 2.35f + (float) Math.cos(a) * .3f, z1 - .1f, .17f, .17f, .09f); }
                q(0xc8a070, mx, 0, mz - 1.9f, .01f, .01f, .01f);
            }
            case 6 -> { // Schaltpult mit Globus und ein kleiner Rover auf dem Sockel
                float x = s.doorX() + 1.5f; q(sockel, x, 0, z0 + .35f, .9f, .8f, .5f); for (int i = 0; i < 10; i++) hell(new int[]{0xff5040, 0x50ff80, 0x50c0ff, 0xffd040}[zf.nextInt(4)], x - .34f + i % 5 * .17f, .8f, z0 + .25f + i / 5 * .2f, .08f, .03f, .08f);
                l.kugel((a, c, d) -> Math.sin(a * 5 + c * 3) + Math.cos(d * 6) > .4f ? 0x4aa050 : 0x2a68c0, x, Y + 1.35f, z0 + .35f, .24f, 1, 14, 10, -1);
                float zz = s.bedZ() - .2f; for (int i = 0; i < 8; i++) hell(0x50c0ff, x0 + .1f, 1.7f + i % 2 * .25f, zz - .5f + i / 2 * .3f, .03f, .14f, .2f);
            }
            default -> { }
        }
    }
}
