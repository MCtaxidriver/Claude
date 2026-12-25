package ch.blockcity.home;

import ch.blockcity.city.CityMap;
import ch.blockcity.weltraum.Bau;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import java.util.Random;

/**
 * Alles, was in einem Haus über und unter dem Erdgeschoss liegt: Zimmer im Obergeschoss, Turmzimmer, Dachterrassen,
 * Turmplattformen und das Labor unter dem Falkenhorst. Mit dem Lift neben der Haustür komme ich überall hin.
 * Zimmer stehen am richtigen Ort im Haus, durch die Fenster sehe ich die echte Stadt.
 */
final class Etagen {
    private Etagen() { }
    static final int ZIMMER = 0, OFFEN = 1, LABOR = 2;
    private static final float H = HouseBuilder.H;

    /** Masse ab der Mitte des Grundstücks. r > 0: runder Raum mit so vielen Ecken. lx, lz: Lifttür. */
    static final class Etage {
        final String name; final int art; final float x, y, z, w, d, hoch;
        float r, lx, lz; int ecken; boolean turm;
        /** Bett in diesem Raum, NaN = keins. */
        float bx = Float.NaN, bz;
        Etage(String name, int art, float x, float y, float z, float w, float d, float hoch) {
            this.name = name; this.art = art; this.x = x; this.y = y; this.z = z; this.w = w; this.d = d; this.hoch = hoch; lx = x - w / 2 + .95f; lz = z;
        }
        Etage rund(float r, int ecken) { this.r = r; this.ecken = ecken; lx = x - r + .9f; return this; }
        Etage lift(float x, float z) { lx = x; lz = z; return this; }
        Etage turm() { turm = true; return this; }
    }
    private static Etage zimmer(String n, float x, float y, float z, float w, float d, float h) { return new Etage(n, ZIMMER, x, y, z, w, d, h); }
    private static Etage offen(String n, float x, float y, float z, float lx, float lz) { return new Etage(n, OFFEN, x, y, z, 0, 0, 0).lift(lx, lz); }

    /** Ecke, an der ein einfaches Haus sein Obergeschoss beginnt. */
    private static float absatz(HouseBuilder.Spec s) { return s.zf() + s.d * .45f; }

    static Etage[] liste(HouseBuilder.Spec s) {
        if (s.etagen != null) return s.etagen;
        Array<Etage> l = new Array<>(Etage.class);
        float x0 = s.x0(), zf = s.zf(), W = s.w, D = s.d, cx = x0 + W / 2, cz = zf + D / 2, x1 = x0 + W, z1 = zf + D;
        switch (s.form) {
            case 0 -> {
                if (!s.upper) break;
                if (HouseBuilder.giebel(s)) l.add(zimmer("Obergeschoss", cx, H + .12f, cz, W - .4f, D - .4f, 2.6f));
                else {
                    float v = absatz(s) + .25f; l.add(zimmer("Obergeschoss", cx, H + .32f, (v + z1 - .4f) / 2, W - .8f, z1 - .4f - v, 2.7f));
                    l.add(offen("Dachterrasse", cx, H + .3f, (zf + absatz(s)) / 2, cx, absatz(s) - .1f));
                }
            }
            case 1 -> { l.add(zimmer("Obergeschoss über dem Pool", cx + 4.4f, H + .37f, cz - 2, W - 1.4f, D - 4.4f, 2.9f)); l.add(offen("Dachterrasse", cx, H + .35f, cz + 4, cx + 1, cz + 2.05f)); }
            case 2 -> l.add(zimmer("Obergeschoss", cx, H + .37f, cz, W - .5f, D - .5f, 2.7f));
            case 3 -> {
                l.add(zimmer("Obergeschoss", cx, H + .37f, cz, W - .5f, D - .5f, 2.6f));
                l.add(zimmer("Turmzimmer", x1 + 2.4f, 8.4f, z1 - 2, 6.6f, 6.6f, 3.5f).rund(3.3f, 18).turm());
                l.add(offen("Turm, ganz oben", x1 + 2.4f, 12.6f, z1 - 2, x1 + 2.4f, z1 - 2));
            }
            case 4 -> {
                l.add(zimmer("Erste Etage", cx, H + .42f, zf + .2f + (D - .2f) / 2, W - 1, D - .6f, 3)); l.add(offen("Terrasse", cx, H + .4f, zf - 1.4f, cx, zf + .15f));
                l.add(zimmer("Zweite Etage", cx, H + 3.92f, zf + 3.4f + (D - 3.4f) / 2, W - 3.5f, D - 3.8f, 3)); l.add(offen("Dachgarten mit Pool", cx, H + 7.4f, cz + 1, cx - 6, z1 - 3));
            }
            case 5 -> { float r = Math.max(W, D) / 2 + .2f; l.add(zimmer("Obergeschoss", cx, H + .57f, cz, 2 * r, 2 * r, 2.85f).rund(r - .2f, 36)); l.add(offen("Rundterrasse", cx, H + .55f, cz, cx, cz - r - .1f)); }
            case 6 -> {
                l.add(zimmer("Rittersaal", cx, H + .37f, cz, W - .5f, D - .5f, 4.8f));
                l.add(offen("Turm vorne links, Aussicht", x0 - 1, 12.2f, zf + .8f, x0 - 1, zf + .8f));
                l.add(zimmer("Turmzimmer vorne rechts", x1 + .4f, 9.25f, zf + .8f, 5.4f, 5.4f, 2.3f).rund(2.72f, 18).turm());
                l.add(zimmer("Turmzimmer hinten links", x0 - 1, 9.25f, z1 - .8f, 5.4f, 5.4f, 2.3f).rund(2.72f, 18).turm());
                l.add(offen("Turm hinten rechts, Aussicht", x1 + 1, 12.2f, z1 - .8f, x1 + 1, z1 - .8f));
            }
            case 7 -> { l.add(zimmer("Kommandobrücke", cx, H + .42f, cz, 16, 16, 3.3f).rund(8.3f, 6)); l.add(new Etage("Labor im Felsen", LABOR, cx, -6.6f, cz + 1, 24, 17, 5.2f)); }
            default -> { }
        }
        return s.etagen = l.toArray();
    }

    /** Lift im Erdgeschoss, innen an der Vorderwand links der Haustür. */
    static float liftX(HouseBuilder.Spec s) { return s.doorX() - (s.w > 11 ? 3.1f : 2.35f); }
    static float liftZ(HouseBuilder.Spec s) { return s.zf() + .95f; }

    /** Platz des Fluganzugs und der Startschacht im Labor. */
    static float[] anzug(Etage e) { return new float[]{e.x, e.z + 3.6f}; }
    static float[] schacht(Etage e) { return new float[]{e.x + 8.4f, e.z}; }

    // ---------- Physik ----------
    static CityMap.Keller raum(Etage e, float ox, float oy, float oz, FloatArray fest) {
        CityMap.Keller k = new CityMap.Keller(ox + e.x - e.w / 2, oz + e.z - e.d / 2, ox + e.x + e.w / 2, oz + e.z + e.d / 2, oy + e.y, e.hoch);
        if (e.r > 0) { k.rx = ox + e.x; k.rz = oz + e.z; k.r = e.ecken == 6 ? e.r * .866f : e.r; }
        float[] f = fest.toArray();
        for (int i = 0; i < f.length; i += 4) { f[i] += ox + e.x; f[i + 2] += ox + e.x; f[i + 1] += oz + e.z; f[i + 3] += oz + e.z; }
        k.fest = f;
        return k;
    }

    /** Böden und Brüstungen der offenen Etagen. */
    static void koerper(CityMap m, HouseBuilder.Spec s, float ox, float oy, float oz) {
        float x0 = ox + s.x0(), zf = oz + s.zf(), W = s.w, D = s.d, cx = x0 + W / 2, cz = zf + D / 2, x1 = x0 + W, z1 = zf + D, t = oy + H;
        switch (s.form) {
            case 0 -> { if (s.upper && !HouseBuilder.giebel(s)) gelaender(m, x0 - .2f, zf - .2f, x1 + .2f, oz + absatz(s) + .1f, t + .3f, true, false); }
            case 1 -> gelaender(m, x0 + .1f, cz + 2, x1 - .1f, z1 - .1f, t + .35f, false, true);
            case 3 -> turmkranz(m, x1 + 2.4f, z1 - 2, 3.9f, oy + 12.6f);
            case 4 -> {
                float w = W + 1; m.fest(cx - w / 2, t, zf - 3.2f, cx + w / 2, t + .4f, zf); gelaender(m, cx - w / 2, zf - 3.1f, cx + w / 2, zf + .2f, t + .4f, true, false);
                w = W - 1.5f; gelaender(m, cx - w / 2, zf + .3f, cx + w / 2, zf + 3.4f, t + 3.9f, true, false);
                w = W - 4; gelaender(m, cx - w / 2, zf + 3.5f, cx + w / 2, z1 - .1f, t + 7.4f, true, true); m.fest(cx - 4.5f, t + 7.4f, z1 - 5.2f, cx + 4.5f, t + 7.9f, z1 - .8f);
            }
            case 5 -> {
                float r = Math.max(W, D) / 2 + 3.4f; // runde Terrasse aus Streifen
                for (int i = -6; i < 6; i++) { float a = i * r / 6, b = a + r / 6, h = (float) Math.sqrt(Math.max(0, r * r - Math.min(a * a, b * b))); m.fest(cx + a, t + .1f, cz - h, cx + b, t + .55f, cz + h); }
                kranz(m, cx, cz, r + .3f, t + .55f, 32);
            }
            case 6 -> { turmkranz(m, x0 - 1, zf + .8f, 3.3f, oy + 12.2f); turmkranz(m, x1 + 1, z1 - .8f, 3.3f, oy + 12.2f); }
            default -> { }
        }
    }
    private static void gelaender(CityMap m, float x0, float z0, float x1, float z1, float y, boolean vorn, boolean hinten) {
        float d = .12f, h = 1;
        m.fest(x0, y, z0, x0 + d, y + h, z1); m.fest(x1 - d, y, z0, x1, y + h, z1);
        if (vorn) m.fest(x0, y, z0, x1, y + h, z0 + d); if (hinten) m.fest(x0, y, z1 - d, x1, y + h, z1);
    }
    private static void turmkranz(CityMap m, float x, float z, float r, float y) { float q = r * .74f, a = r * .96f, c = r * .5f; m.fest(x - q, y - .5f, z - q, x + q, y, z + q); m.fest(x - a, y - .5f, z - c, x + a, y, z + c); m.fest(x - c, y - .5f, z - a, x + c, y, z + a); kranz(m, x, z, r, y, 16); }
    private static void kranz(CityMap m, float x, float z, float r, float y, int n) { float b = r * MathUtils.PI / n * .8f; for (int i = 0; i < n; i++) { float a = i * MathUtils.PI2 / n, px = x + MathUtils.sin(a) * r, pz = z + MathUtils.cos(a) * r; m.fest(px - b, y, pz - b, px + b, y + 1, pz + b); } }

    // ---------- Aussen: Brüstungen, Lifthäuschen, Zinnen (gehört zum Dachmodell) ----------
    static void aussen(HouseBuilder.Spec s) {
        float x0 = s.x0(), zf = s.zf(), W = s.w, D = s.d, cx = x0 + W / 2, cz = zf + D / 2, x1 = x0 + W, z1 = zf + D;
        switch (s.form) {
            case 0 -> { if (s.upper && !HouseBuilder.giebel(s)) { glas(x0 - .2f, zf - .2f, x1 + .2f, absatz(s) + .1f, H + .3f, true, false); moebel(cx - W * .28f, H + .3f, zf + 1.6f); HouseBuilder.col(0x3a8040); HouseBuilder.box(x1 - .8f, H + .3f, zf + .7f, .8f, .9f, .8f); } }
            case 1 -> { glas(x0 + .1f, cz + 2, x1 - .1f, z1 - .1f, H + .35f, false, true); moebel(cx - 4, H + .35f, cz + 4); moebel(cx + 5, H + .35f, cz + 4); }
            case 4 -> { float w = W + 1; glas(cx - w / 2, zf - 3.1f, cx + w / 2, zf + .2f, H + .4f, false, false); w = W - 1.5f; glas(cx - w / 2, zf + .3f, cx + w / 2, zf + 3.4f, H + 3.9f, false, false); w = W - 4; glas(cx - w / 2, zf + 3.5f, cx + w / 2, z1 - .1f, H + 7.4f, true, true); moebel(cx + 5.5f, H + 7.4f, zf + 5.6f); moebel(cx - 2, H + 7.4f, zf + 5.6f); }
            case 5 -> { float r = Math.max(W, D) / 2 + 3.4f; HouseBuilder.col(0x9ad4f0, .3f); for (int i = 0; i < 32; i++) { float a = i * MathUtils.PI2 / 32; HouseBuilder.box(cx + MathUtils.sin(a) * (r + .3f), H + .55f, cz + MathUtils.cos(a) * (r + .3f), .14f, 1, .14f); } HouseBuilder.col(s.trim); }
            default -> { }
        }
        for (Etage e : liste(s)) if (e.art == OFFEN) {
            boolean turm = s.form == 3 || s.form == 6;
            if (turm) { HouseBuilder.col(0x7a4a28); HouseBuilder.box(e.lx, e.y, e.lz, 1.3f, .07f, 1.3f); HouseBuilder.col(0x50545a); HouseBuilder.box(e.lx, e.y + .05f, e.lz + .4f, .5f, .06f, .1f); HouseBuilder.box(e.lx, e.y + .05f, e.lz - .4f, .9f, .05f, .08f); }
            else { boolean frei = s.form == 4 && e.y > H + 5; if (frei) { HouseBuilder.col(s.wall); HouseBuilder.box(e.lx, e.y, e.lz + 1.1f, 2.2f, 2.6f, 1.8f); HouseBuilder.col(s.trim); HouseBuilder.box(e.lx, e.y + 2.6f, e.lz + 1.1f, 2.5f, .2f, 2.1f); }
                HouseBuilder.col(0x30363e); HouseBuilder.box(e.lx, e.y, e.lz + .14f, 1.5f, 2.35f, .1f); HouseBuilder.col(0xbfe4f4, .35f); HouseBuilder.box(e.lx - .34f, e.y + .06f, e.lz + .08f, .6f, 2.2f, .06f); HouseBuilder.box(e.lx + .34f, e.y + .06f, e.lz + .08f, .6f, 2.2f, .06f); }
        }
    }
    private static void glas(float x0, float z0, float x1, float z1, float y, boolean vorn, boolean hinten) {
        for (int i = 0; i < 2; i++) {
            float h = i == 0 ? .92f : .06f, u = y + (i == 0 ? 0 : .92f), b = i == 0 ? .06f : .12f;
            HouseBuilder.col(i == 0 ? 0x9ad4f0 : 0xd8dce0, i == 0 ? .3f : 0);
            HouseBuilder.box(x0 + .06f, u, (z0 + z1) / 2, b, h, z1 - z0); HouseBuilder.box(x1 - .06f, u, (z0 + z1) / 2, b, h, z1 - z0);
            if (vorn) HouseBuilder.box((x0 + x1) / 2, u, z0 + .06f, x1 - x0, h, b); if (hinten) HouseBuilder.box((x0 + x1) / 2, u, z1 - .06f, x1 - x0, h, b);
        }
    }
    private static void moebel(float x, float y, float z) {
        HouseBuilder.col(0x8a5c36); HouseBuilder.box(x, y, z, 1.9f, .35f, .75f); HouseBuilder.box(x - 1.7f, y, z, .6f, .45f, .6f);
        HouseBuilder.col(0xf4f0e4); HouseBuilder.box(x, y + .35f, z, 1.8f, .12f, .7f); HouseBuilder.box(x + .75f, y + .45f, z, .35f, .4f, .7f);
        HouseBuilder.col(0xe86a50); HouseBuilder.box(x - .3f, y + 2.2f, z, 2, .1f, 2); HouseBuilder.col(0xd8dce0); HouseBuilder.box(x - .3f, y, z + .5f, .07f, 2.2f, .07f);
    }
    /** Zinnen und Fahnenmast einer offenen Turmspitze. */
    static void zinnen(float x, float y, float z, float r, int stein, int fahne) {
        HouseBuilder.col(stein); for (int i = 0; i < 16; i++) { float a = i * MathUtils.PI2 / 16; HouseBuilder.box(x + MathUtils.sin(a) * r, y, z + MathUtils.cos(a) * r, i % 4 == 0 ? .9f : .8f, i % 2 == 0 ? 1.25f : .7f, i % 4 == 0 ? .9f : .8f); }
        HouseBuilder.col(0xd8dce0); HouseBuilder.box(x + r * .7f, y, z + r * .55f, .1f, 4.6f, .1f); HouseBuilder.col(fahne); HouseBuilder.box(x + r * .7f - .85f, y + 3.5f, z + r * .55f, 1.6f, 1, .05f); HouseBuilder.col(0xffffff); HouseBuilder.box(x + r * .7f - .85f, y + 3.9f, z + r * .55f, 1.6f, .2f, .07f);
    }

    // ---------- Innen ----------
    /** Lifttür im Erdgeschoss, gehört zu den Möbeln. */
    static void lifttuer(Bau b, Bau l, HouseBuilder.Spec s) {
        if (liste(s).length == 0) return;
        float x = liftX(s), z = s.zf() + .36f; tuer(b.ort(x, .1f, z, 0), l.ort(x, .1f, z, 0)); b.ort(); l.ort();
    }
    /** Aufzugtür, Blick nach +Z. */
    private static void tuer(Bau b, Bau l) {
        b.q(0x3a424c, 0, 1.2f, 0, 1.5f, 2.4f, .1f).q(0xc4ccd4, -.31f, 1.12f, .05f, .6f, 2.16f, .06f).q(0xc4ccd4, .31f, 1.12f, .05f, .6f, 2.16f, .06f).q(0x8a929c, 0, 1.12f, .06f, .03f, 2.16f, .06f);
        l.q(0xffd070, 0, 2.3f, .06f, .5f, .1f, .04f).q(0x40e080, .66f, 1.2f, .06f, .07f, .16f, .04f);
    }

    private static final class Innen {
        final Bau b = new Bau(), l = new Bau(); final FloatArray fest = new FloatArray(); final Etage e; final HouseBuilder.Spec s; final Random zf; final int[] f;
        float mx, mz; boolean um;
        Innen(Etage e, HouseBuilder.Spec s, int stil) { this.e = e; this.s = s; f = s.form == 7 ? new int[]{0x56606c, 0xc87a44, 0x363d46, 0x3e4650, 0x2a3038, 0x8a4a2c, 0xc87a44, 0x1f4a54, 0xc87a44, 0xe8f8ff} : Einrichtung.F[stil]; zf = new Random((long) (e.x * 31 + e.y * 7) + stil); }
        int wand() { return f[0]; } int sockel() { return f[1]; } int holz() { return f[4]; } int polster() { return f[5]; } int decke() { return f[6]; } int teppich() { return f[7]; } int akzent() { return f[8]; } int lampe() { return f[9]; }

        void ort(float x, float z, boolean um) { mx = x; mz = z; this.um = um; b.ort(x, 0, z, um ? 180 : 0); l.ort(x, 0, z, um ? 180 : 0); }
        void q(int c, float x, float y, float z, float w, float h, float d) { b.q(c, x, y + h / 2, z, w, h, d); }
        void hell(int c, float x, float y, float z, float w, float h, float d) { l.q(c, x, y + h / 2, z, w, h, d); }
        /** Hier stosse ich an: Mitte und ganze Masse. */
        void stoss(float x, float z, float w, float d) { float k = um ? -1 : 1, x0 = mx + k * x, z0 = mz + k * z; fest.addAll(x0 - w / 2, z0 - d / 2, x0 + w / 2, z0 + d / 2); }

        // ----- Hülle -----
        void huelle() {
            float h = e.hoch, bruest = .85f, sturz = .45f;
            ort(0, 0, false);
            if (e.r > 0) {
                b.rohr(f[2], 0, -.12f, 0, e.r + .1f, 0, e.r + .1f, e.ecken); b.rohr(teppich(), 0, 0, 0, e.r * .55f, .02f, e.r * .55f, 28); b.rohr(Bau.heller(wand(), 1.05f), 0, h, 0, e.r + .1f, h + .12f, e.r + .1f, e.ecken);
                int n = e.ecken == 6 ? 18 : e.ecken; float dreh = 0;
                for (int i = 0; i < n; i++) { // Brüstung, Sturz und Pfosten rundum, dazwischen ist offen
                    float ax, az, bx, bz;
                    if (e.ecken == 6) { int k = i / 3; float a = k * MathUtils.PI2 / 6, c = a + MathUtils.PI2 / 6, t0 = (i % 3) / 3f, t1 = t0 + 1 / 3f, px = MathUtils.sin(a), pz = MathUtils.cos(a), qx = MathUtils.sin(c), qz = MathUtils.cos(c); ax = (px + (qx - px) * t0) * e.r; az = (pz + (qz - pz) * t0) * e.r; bx = (px + (qx - px) * t1) * e.r; bz = (pz + (qz - pz) * t1) * e.r; }
                    else { float a = i * MathUtils.PI2 / n + dreh, c = a + MathUtils.PI2 / n; ax = MathUtils.sin(a) * e.r; az = MathUtils.cos(a) * e.r; bx = MathUtils.sin(c) * e.r; bz = MathUtils.cos(c) * e.r; }
                    boolean zu = Math.abs((az + bz) / 2) < 1 && ax + bx < 0; // beim Lift geschlossen
                    b.farbe(wand()); wandstueck(ax, az, bx, bz, 0, zu ? h : bruest); wandstueck(ax, az, bx, bz, h - sturz, h);
                    if (i % (e.ecken == 36 ? 2 : 1) == 0) q(sockel(), ax * .985f, 0, az * .985f, .16f, h, .16f);
                }
            } else {
                float a = e.w / 2, c = e.d / 2;
                q(f[2], 0, -.12f, 0, e.w, .12f, e.d); int n = MathUtils.ceil(e.d / 1.1f); for (int i = 0; i < n; i += 2) q(f[3], 0, -.115f, -c + (i + .5f) * e.d / n, e.w, .12f, e.d / n);
                q(Bau.heller(wand(), 1.05f), 0, h, 0, e.w, .12f, e.d);
                q(wand(), -a - .06f, 0, 0, .12f, h, e.d);
                for (int s = -1; s <= 1; s += 2) {
                    q(wand(), 0, 0, s * (c + .06f), e.w, bruest, .12f); q(wand(), 0, h - sturz, s * (c + .06f), e.w, sturz, .12f); q(sockel(), 0, bruest, s * (c + .02f), e.w, .05f, .22f); q(sockel(), 0, 0, s * (c - .01f), e.w, .14f, .04f);
                    int k = Math.max(2, Math.round(e.w / 2.6f)); for (int i = 0; i <= k; i++) { q(wand(), -a + i * e.w / k, 0, s * (c + .06f), i == 0 || i == k ? .5f : .3f, h, .13f); if (i < k) q(0xf4f4f0, -a + (i + .5f) * e.w / k, bruest, s * (c + .08f), .05f, h - sturz - bruest, .05f); }
                }
                q(wand(), a + .06f, 0, 0, .12f, bruest, e.d); q(wand(), a + .06f, h - sturz, 0, .12f, sturz, e.d); q(sockel(), a + .02f, bruest, 0, .22f, .05f, e.d);
                int k = Math.max(2, Math.round(e.d / 2.6f)); for (int i = 0; i <= k; i++) q(wand(), a + .06f, 0, -c + i * e.d / k, .13f, h, i == 0 || i == k ? .5f : .3f);
            }
            float x = e.lx - e.x - .82f; b.ort(x, 0, e.lz - e.z, 90); l.ort(x, 0, e.lz - e.z, 90); tuer(b, l); ort(0, 0, false);
        }
        private void wandstueck(float ax, float az, float bx, float bz, float u, float o) { b.viereck(bx, u, bz, ax, u, az, ax, o, az, bx, o, bz); b.viereck(ax * 1.02f, u, az * 1.02f, bx * 1.02f, u, bz * 1.02f, bx * 1.02f, o, bz * 1.02f, ax * 1.02f, o, az * 1.02f); b.viereck(ax, o, az, ax * 1.02f, o, az * 1.02f, bx * 1.02f, o, bz * 1.02f, bx, o, bz); }
        void lampen(int nx, int nz, float w, float d) { ort(0, 0, false); for (int i = 0; i < nx; i++) for (int k = 0; k < nz; k++) { float x = ((i + .5f) / nx - .5f) * w, z = ((k + .5f) / nz - .5f) * d; hell(lampe(), x, e.hoch - .1f, z, .9f, .08f, .9f); q(akzent(), x, e.hoch - .04f, z, 1.05f, .05f, 1.05f); } }

        // ----- Bausteine, je rund 4.4 x 4.2 m, die Rückwand liegt bei z = 2.1 -----
        void bild(float x, float y, float z, float w, float h) { q(holz(), x, y, z, w, h, .06f); int[] c = {0x2f6a9a, 0xe0a050, 0x9a3a50, 0x4a8a5a, 0xf0e8d8}; int g = zf.nextInt(5); q(c[g], x, y + .08f, z - .03f, w - .16f, h - .16f, .04f); for (int i = 0; i < 4; i++) q(c[(g + 1 + i) % 5], x - w * .3f + zf.nextFloat() * w * .6f, y + .15f + zf.nextFloat() * (h - .6f), z - .05f - i * .004f, .2f + zf.nextFloat() * w * .25f, .15f + zf.nextFloat() * .3f, .03f); }
        void pflanze(float x, float z) { q(0xd8d0c4, x, 0, z, .45f, .5f, .45f); q(0x3f8a3c, x, .5f, z, .8f, .6f, .8f); q(0x55a34a, x + .1f, 1, z - .05f, .5f, .5f, .5f); stoss(x, z, .5f, .5f); }
        void bett() {
            q(teppich(), 0, 0, .3f, 3.6f, .03f, 3); q(holz(), 0, .05f, .85f, 2.2f, .32f, 2.3f); q(0xf4f4f0, 0, .37f, .85f, 2.1f, .22f, 2.2f); q(decke(), 0, .5f, .5f, 2.16f, .14f, 1.5f); q(holz(), 0, 0, 2.02f, 2.6f, 1.3f, .12f);
            for (int i = -1; i <= 1; i += 2) { q(0xffffff, i * .5f, .59f, 1.6f, .8f, .16f, .5f); q(holz(), i * 1.45f, 0, 1.75f, .5f, .5f, .5f); q(akzent(), i * 1.45f, .5f, 1.75f, .1f, .25f, .1f); hell(lampe(), i * 1.45f, .75f, 1.75f, .3f, .28f, .3f); }
            stoss(0, .85f, 2.2f, 2.4f); stoss(-1.45f, 1.75f, .5f, .5f); stoss(1.45f, 1.75f, .5f, .5f);
            e.bx = e.x + mx; e.bz = e.z + mz + (um ? -.85f : .85f);
        }
        void buero() {
            q(holz(), 0, .7f, 1.55f, 2.4f, .08f, .9f); q(holz(), -1.1f, 0, 1.55f, .1f, .7f, .8f); q(holz(), 1.1f, 0, 1.55f, .1f, .7f, .8f); stoss(0, 1.55f, 2.4f, .9f);
            for (int i = -1; i <= 1; i += 2) { q(0x202226, i * .5f, .95f, 1.75f, .9f, .55f, .06f); hell(i < 0 ? 0x3a80c0 : 0x50b070, i * .5f, .99f, 1.71f, .82f, .46f, .04f); q(0x202226, i * .5f, .78f, 1.75f, .1f, .2f, .1f); } q(0xe8e8ec, 0, .78f, 1.35f, .7f, .03f, .22f);
            q(polster(), 0, .45f, .7f, .55f, .12f, .55f); q(polster(), 0, .55f, .45f, .55f, .65f, .1f); q(0x30343a, 0, 0, .7f, .1f, .45f, .1f); q(0x30343a, 0, 0, .7f, .55f, .06f, .55f); stoss(0, .6f, .5f, .5f);
            q(holz(), 1.75f, 0, 1.9f, .7f, 1.9f, .4f); for (int r = 0; r < 4; r++) for (int i = 0; i < 4; i++) q(new int[]{0xa83028, 0x2f6a3c, 0x3a5a9a, 0xd8b060}[zf.nextInt(4)], 1.5f + i * .16f, .12f + r * .45f, 1.68f, .11f, .3f, .05f); stoss(1.75f, 1.9f, .7f, .4f);
        }
        void kino() {
            q(0x18181c, 0, .5f, 2.08f, 4, 1.8f, .08f); hell(0x3a6ab0, 0, .56f, 2.03f, 3.86f, 1.66f, .04f); hell(0xf0c060, -.9f, .7f, 2, .8f, .8f, .03f); hell(0x50b0e0, .6f, 1.2f, 2, 1.6f, .5f, .03f); q(0x24262c, 0, .2f, 1.95f, 2.6f, .18f, .2f);
            for (int r = 0; r < 2; r++) for (int i = 0; i < 3; i++) { float x = -1.3f + i * 1.3f, z = -.1f - r * 1.35f; q(polster(), x, 0, z, 1.1f, .42f, .8f); q(polster(), x, .4f, z - .38f, 1.1f, .6f, .2f); q(akzent(), x - .58f, 0, z, .12f, .62f, .8f); stoss(x, z, 1.2f, .8f); }
            q(0xc02a28, 1.95f, 0, 1.3f, .5f, 1.2f, .5f); hell(0xffe0a0, 1.95f, 1.2f, 1.3f, .46f, .5f, .46f); stoss(1.95f, 1.3f, .5f, .5f);
        }
        void fitness() {
            q(0x33363c, 0, 0, 0, 4.2f, .03f, 4); q(0xb8d4e4, -.4f, .3f, 2.08f, 3, 1.7f, .05f);
            q(0x24262c, -1.3f, .03f, .3f, .8f, .2f, 1.9f); q(0x4a4e56, -1.3f, .2f, .2f, .6f, .05f, 1.6f); q(0x24262c, -1.7f, .2f, 1.1f, .08f, 1.1f, .08f); q(0x24262c, -.9f, .2f, 1.1f, .08f, 1.1f, .08f); hell(0x40d0a0, -1.3f, 1.15f, 1.12f, .7f, .3f, .08f); stoss(-1.3f, .4f, .9f, 1.8f);
            q(polster(), .7f, .4f, .4f, .4f, .1f, 1.4f); q(0x9aa2ac, .7f, 0, .1f, .3f, .4f, .1f); q(0x9aa2ac, .1f, 0, 1, .08f, 1.1f, .08f); q(0x9aa2ac, 1.3f, 0, 1, .08f, 1.1f, .08f); q(0xd8dce0, .7f, 1.1f, 1, 2, .05f, .05f); for (int i = -1; i <= 1; i += 2) { q(0x202226, .7f + i * .85f, .85f, 1, .12f, .55f, .55f); q(akzent(), .7f + i * .72f, .92f, 1, .08f, .4f, .4f); } stoss(.7f, .6f, 1.5f, 1.4f);
            q(0x3a3e46, 1.7f, 0, -1.2f, .5f, .7f, 1.5f); for (int i = 0; i < 5; i++) q(i % 2 == 0 ? 0x202226 : akzent(), 1.7f, .7f, -1.75f + i * .28f, .45f, .16f, .16f); stoss(1.7f, -1.2f, .5f, 1.5f);
        }
        void bar() {
            q(holz(), 0, 0, .7f, 3.2f, 1.02f, .55f); q(Bau.heller(holz(), 1.4f), 0, 1.02f, .7f, 3.4f, .07f, .7f); hell(akzent(), 0, .12f, .41f, 3.1f, .05f, .03f); stoss(0, .7f, 3.3f, .65f);
            q(holz(), 0, 0, 1.98f, 3.2f, 2.2f, .25f); for (int r = 0; r < 3; r++) { hell(0xffe8b0, 0, .92f + r * .42f, 1.84f, 3, .03f, .05f); for (int i = 0; i < 12; i++) q(new int[]{0x2f8a4a, 0xc07a28, 0xe8e0d0, 0x8a2838, 0x3a6ab0}[zf.nextInt(5)], -1.4f + i * .255f, .95f + r * .42f, 1.8f, .09f, .24f + zf.nextFloat() * .08f, .09f); } stoss(0, 1.98f, 3.2f, .25f);
            for (int i = 0; i < 4; i++) { float x = -1.2f + i * .8f; q(0xb8bcc2, x, 0, -.05f, .08f, .7f, .08f); q(0xb8bcc2, x, 0, -.05f, .4f, .04f, .4f); q(polster(), x, .7f, -.05f, .42f, .12f, .42f); stoss(x, -.05f, .3f, .3f); }
            for (int i = 0; i < 3; i++) q(0xd0f0ff, -.8f + i * .7f, 1.09f, .6f, .08f, .16f, .08f);
        }
        void lounge() {
            q(teppich(), 0, 0, -.1f, 3.8f, .03f, 3.4f); q(polster(), 0, .08f, -1.3f, 2.8f, .4f, .9f); q(polster(), 0, .45f, -1.68f, 2.8f, .5f, .2f); q(polster(), -1.7f, .08f, .1f, .9f, .4f, 1.5f); q(polster(), -2.05f, .45f, .1f, .2f, .5f, 1.5f); for (int i = -1; i <= 1; i++) q(i == 0 ? akzent() : decke(), i * .9f, .5f, -1.5f, .45f, .35f, .16f);
            q(holz(), .2f, .3f, 0, 1.4f, .08f, .8f); q(holz(), .2f, 0, 0, .9f, .3f, .4f); q(akzent(), .2f, .38f, 0, .3f, .12f, .3f); stoss(0, -1.35f, 2.8f, 1); stoss(-1.8f, .1f, 1, 1.5f); stoss(.2f, 0, 1.4f, .8f);
            q(0x8a8478, 0, 0, 1.95f, 2.4f, 1.3f, .35f); q(0x16140f, 0, .2f, 1.76f, 1.5f, .75f, .05f); hell(0xff8a28, -.2f, .22f, 1.72f, .5f, .45f, .05f); hell(0xffc040, .25f, .22f, 1.71f, .35f, .3f, .05f); q(holz(), 0, 1.3f, 1.9f, 2.7f, .1f, .5f); bild(0, 1.55f, 2.08f, 1.5f, .85f); stoss(0, 1.9f, 2.4f, .5f);
        }
        void musik() {
            int k = 0x17171a; q(k, -.5f, .7f, .8f, 1.6f, .3f, 1.9f); q(k, -.5f, 1.3f, 1, 1.5f, .04f, 1.4f); q(0xf4f4ee, -.5f, .82f, -.25f, 1.5f, .06f, .25f); for (float[] p : new float[][]{{-1.2f, 0}, {.2f, 0}, {-.5f, 1.6f}}) q(k, p[0], 0, p[1], .12f, .7f, .12f); q(polster(), -.5f, .35f, -.85f, .9f, .12f, .4f); q(k, -.5f, 0, -.85f, .7f, .35f, .3f); stoss(-.5f, .8f, 1.7f, 2.1f); stoss(-.5f, -.85f, .9f, .4f);
            for (int i = 0; i < 3; i++) { float x = 1 + i * .45f; q(new int[]{0xc83028, 0xe0b040, 0x3060b0}[i], x, .35f, 1.8f, .34f, .45f, .1f); q(0x5a3a20, x, .8f, 1.82f, .08f, .75f, .06f); } q(0x24262c, 1.5f, 0, .6f, .9f, .75f, .5f); hell(0xff5030, 1.85f, .6f, .34f, .06f, .06f, .03f); stoss(1.5f, .6f, .9f, .5f); stoss(1.45f, 1.8f, 1.3f, .3f);
        }
        void bad() {
            q(0xe8eef0, 0, 0, 0, 4.2f, .025f, 4); q(0xffffff, -1, 0, 1.4f, 2, .6f, 1); hell(0x58b8e0, -1, .5f, 1.4f, 1.8f, .06f, .8f); q(0xc8ccd0, -1.9f, .6f, 1.4f, .08f, .35f, .08f); stoss(-1, 1.4f, 2, 1);
            q(holz(), 1.2f, 0, 1.8f, 1.6f, .8f, .55f); q(0xffffff, 1.2f, .8f, 1.8f, 1.7f, .08f, .6f); q(0x9ad4f0, 1.2f, .86f, 1.75f, .6f, .04f, .4f); q(0xc4dcea, 1.2f, 1.1f, 2.07f, 1.4f, .95f, .05f); hell(0xfff4e0, 1.2f, 2.1f, 2.04f, 1.4f, .08f, .08f); stoss(1.2f, 1.8f, 1.7f, .6f);
             q(0xc8ccd0, 1.95f, 0, -1.2f, .08f, 2.2f, .08f); q(0xc8ccd0, 1.8f, 2.15f, -1.2f, .4f, .06f, .4f); q(0xf4f0e4, -1.6f, 0, -1, .6f, .45f, .6f); pflanze(-1.8f, -.1f);
        }
        void spiel() {
            for (int i = 0; i < 3; i++) { float x = -1.3f + i * 1.1f; int c = new int[]{0x5a28b8, 0xc83028, 0x2878c8}[i]; q(c, x, 0, 1.7f, .8f, 1.9f, .7f); hell(new int[]{0x40e0a0, 0xffc040, 0xff60a0}[i], x, 1.05f, 1.34f, .62f, .5f, .04f); hell(0xffffff, x, 1.68f, 1.34f, .7f, .16f, .04f); q(0x202226, x, .85f, 1.2f, .7f, .08f, .35f); hell(0xff4040, x - .15f, .93f, 1.2f, .08f, .06f, .08f); hell(0x40ff60, x + .1f, .93f, 1.2f, .08f, .06f, .08f); stoss(x, 1.6f, .8f, .9f); }
            q(0x2f6a3c, .1f, .75f, -.7f, 1.3f, .06f, .72f); q(holz(), .1f, .55f, -.7f, 1.5f, .2f, .9f); q(holz(), .1f, .75f, -.29f, 1.5f, .14f, .08f); q(holz(), .1f, .75f, -1.11f, 1.5f, .14f, .08f); for (int i = -1; i <= 1; i += 2) for (int k = -1; k <= 1; k += 2) q(holz(), .1f + i * .6f, 0, -.7f + k * .35f, .1f, .55f, .1f); for (int i = 0; i < 4; i++) { q(0xd8dce0, -.4f + i * .34f, .92f, -.7f, .03f, .03f, 1.4f); for (int k = -1; k <= 1; k++) q(i % 2 == 0 ? 0xc83028 : 0x2858c8, -.4f + i * .34f, .8f, -.7f + k * .2f, .06f, .16f, .06f); } stoss(.1f, -.7f, 1.5f, 1);
        }
        void baustein(int nr) { switch (nr) { case 0 -> bett(); case 1 -> lounge(); case 2 -> kino(); case 3 -> bar(); case 4 -> fitness(); case 5 -> buero(); case 6 -> spiel(); case 7 -> musik(); default -> bad(); } }

        /** Füllt einen rechteckigen Raum mit Bausteinen. Zwei Reihen, die Rückwände liegen aussen, in der Mitte bleibt ein Gang. */
        void fuellen(int[] plan) {
            float links = 2.9f, breit = e.w - links - .3f; int nx = Math.max(1, (int) (breit / 4.5f)), nz = e.d > 9 ? 2 : 1;
            for (int i = 0, k = 0; i < nx; i++) for (int r = 0; r < nz; r++, k++) {
                float x = -e.w / 2 + links + (i + .5f) * breit / nx, z = r == 0 ? e.d / 2 - 2.2f : -e.d / 2 + 2.2f;
                ort(x, z, r == 1); baustein(plan[k % plan.length]);
            }
            ort(0, 0, false); pflanze(-e.w / 2 + .5f, e.d / 2 - .5f); if (e.d > 6) pflanze(-e.w / 2 + .5f, -e.d / 2 + .5f);
            lampen(nx, nz, e.w, e.d);
        }
        void turmzimmer() {
            ort(0, 0, false); float r = e.r;
            q(0xd8b060, .3f, 1.15f, r * .5f, .22f, .22f, 1.1f); q(0x2a2c30, .3f, 1.18f, r * .5f + .6f, .3f, .3f, .2f); for (int i = -1; i <= 1; i += 2) q(holz(), .3f + i * .25f, 0, r * .5f, .06f, 1.15f, .06f); q(holz(), .3f, 0, r * .5f - .3f, .06f, 1.15f, .06f); stoss(.3f, r * .5f, .6f, .9f); // Fernrohr
            q(polster(), r * .5f, .1f, -r * .3f, .9f, .38f, .9f); q(polster(), r * .5f + .38f, .45f, -r * .3f, .2f, .6f, .9f); q(akzent(), r * .5f, .1f, -r * .3f - .45f, .9f, .55f, .12f); stoss(r * .5f, -r * .3f, .9f, .9f);
            q(holz(), 0, .5f, -r * .62f, 1.4f, .06f, .5f); q(holz(), 0, 0, -r * .62f, .2f, .5f, .3f); q(0xa83028, -.3f, .56f, -r * .62f, .3f, .08f, .22f); q(0x3a5a9a, -.28f, .64f, -r * .62f, .28f, .06f, .2f); hell(lampe(), .4f, .56f, -r * .62f, .22f, .35f, .22f); stoss(0, -r * .62f, 1.4f, .5f);
            hell(lampe(), 0, e.hoch - .7f, 0, .5f, .35f, .5f); q(akzent(), 0, e.hoch - .35f, 0, .06f, .35f, .06f);
        }
        void rittersaal() {
            ort(0, 0, false); float w = e.w, d = e.d, h = e.hoch;
            q(0x8a2430, 1, 0, 0, w - 5, .03f, 3.4f); q(akzent(), 1, 0, 1.75f, w - 5, .035f, .12f); q(akzent(), 1, 0, -1.75f, w - 5, .035f, .12f);
            q(holz(), 1, .78f, 0, 11, .12f, 1.5f); for (int i = -2; i <= 2; i++) q(Bau.heller(holz(), .7f), 1 + i * 2.5f, 0, 0, .3f, .78f, 1.1f); stoss(1, 0, 11, 1.5f);
            for (int i = 0; i < 9; i++) for (int k = -1; k <= 1; k += 2) { float x = -3.4f + i * 1.1f; q(holz(), x, 0, k * 1.2f, .55f, .48f, .5f); q(holz(), x, .48f, k * 1.42f, .55f, .8f, .08f); q(0x8a2430, x, .48f, k * 1.2f, .48f, .07f, .44f); q(0xd8dce0, x, .9f, k * .5f, .3f, .02f, .3f); q(akzent(), x + .22f, .9f, k * .3f, .09f, .18f, .09f); }
            for (int i = -1; i <= 1; i++) { q(akzent(), 1 + i * 3.4f, .9f, 0, .12f, .5f, .12f); for (int k = -1; k <= 1; k++) hell(0xffd080, 1 + i * 3.4f + k * .18f, 1.4f, 0, .06f, .16f, .06f); }
            for (int i = 0; i < 2; i++) { float x = -3 + i * 8; q(0x3a3a3e, x, h - 1.9f, 0, .06f, 1.9f, .06f); for (int k = 0; k < 8; k++) { float a = k * MathUtils.PI / 4; q(0x3a3a3e, x + MathUtils.sin(a) * .9f, h - 2, MathUtils.cos(a) * .9f, .3f, .1f, .3f); hell(0xffd080, x + MathUtils.sin(a) * .9f, h - 1.9f, MathUtils.cos(a) * .9f, .1f, .22f, .1f); } q(0x3a3a3e, x, h - 1.98f, 0, 1.9f, .06f, .08f); q(0x3a3a3e, x, h - 1.98f, 0, .08f, .06f, 1.9f); }
            // Kamin an der rechten Wand, Thron davor am Kopf der Tafel
            float kx = w / 2 - .6f; q(0x9a9284, kx, 0, 0, 1.1f, 2.4f, 3.6f); q(0x9a9284, kx + .1f, 2.4f, 0, .9f, h - 2.4f, 2.4f); q(0x14120e, kx - .54f, 0, 0, .06f, 1.5f, 2.2f); hell(0xff8020, kx - .56f, .05f, -.3f, .06f, .9f, .7f); hell(0xffc040, kx - .57f, .05f, .35f, .06f, .65f, .6f); stoss(kx, 0, 1.3f, 3.6f);
            q(akzent(), 7.2f, 0, 0, 1, .5f, 1); q(0x8a2430, 7.2f, .5f, 0, .9f, .12f, .9f); q(akzent(), 7.65f, .5f, 0, .15f, 1.6f, 1); q(0x8a2430, 7.55f, .7f, 0, .1f, 1.2f, .8f); stoss(7.2f, 0, 1, 1);
            for (int i = 0; i < 6; i++) for (int k = -1; k <= 1; k += 2) { // Rüstungen und Banner an den Pfeilern
                float x = -w / 2 + 3.4f + i * 3.2f, z = k * (d / 2 - .55f); if (x > w / 2 - 2) continue;
                if (i % 2 == 0) { q(0x6a6458, x, 0, z, .7f, .25f, .7f); q(0xa8b0b8, x, .25f, z, .4f, .8f, .28f); q(0xb8c0c8, x, 1.05f, z, .56f, .65f, .36f); q(0xb8c0c8, x, 1.72f, z, .3f, .34f, .32f); q(0x20242a, x, 1.86f, z - k * .17f, .24f, .05f, .03f); q(0x8a2430, x, 2.06f, z, .08f, .24f, .3f); q(0x7a5a30, x + .42f, .1f, z - k * .1f, .05f, 2.4f, .05f); q(0xd8dce0, x + .42f, 2.4f, z - k * .1f, .2f, .35f, .04f); stoss(x, z, .7f, .7f); }
                else { q(i % 4 == 1 ? 0x2e4468 : 0x8a2430, x, 1.6f, k * (d / 2 - .12f), 1.1f, 2.6f, .05f); q(akzent(), x, 2.6f, k * (d / 2 - .16f), .5f, .5f, .05f); q(akzent(), x, 4.2f, k * (d / 2 - .12f), 1.3f, .08f, .1f); }
            }
        }
        void bruecke() {
            ort(0, 0, false); int d = 0x2a3038, k = 0xc87a44, t = 0x50d8f0;
            b.rohr(d, 0, 0, 0, 1.7f, .8f, 1.3f, 6); b.rohr(k, 0, .8f, 0, 1.5f, .9f, 1.5f, 6); l.rohr(t, 0, .9f, 0, 1.3f, .93f, 1.3f, 6); stoss(0, 0, 2.7f, 2.7f);
            for (int i = 0; i < 26; i++) { float a = i * 2.4f, r = .15f + i * .042f; hell(i % 5 == 0 ? 0xffb050 : t, MathUtils.sin(a) * r, .95f, MathUtils.cos(a) * r, .13f, .1f + (i * 7 % 5) * .13f, .13f); } hell(0xffffff, 0, 1.9f, 0, .05f, .05f, .05f); // Stadt als Hologramm
            for (int i = -2; i <= 2; i++) { float a = i * .36f, x = MathUtils.sin(a) * 5.4f, z = MathUtils.cos(a) * 5.4f; b.ort(x, 0, z, a * MathUtils.radiansToDegrees); l.ort(x, 0, z, a * MathUtils.radiansToDegrees); q(d, 0, 0, 0, 1.7f, .85f, .6f); q(k, 0, .85f, 0, 1.8f, .06f, .7f); hell(i % 2 == 0 ? t : 0xffb050, 0, 1, .2f, 1.5f, .6f, .04f); q(0x3c444e, 0, .4f, -1, .6f, .12f, .6f); q(0x3c444e, 0, .5f, -1.28f, .6f, .75f, .1f); q(0x202226, 0, 0, -1, .12f, .4f, .12f); ort(0, 0, false); stoss(x, z, 1.3f, .9f); }
            ort(0, -4.6f, true); lounge(); ort(0, 0, false);
            for (int i = 0; i < 6; i++) { float a = i * MathUtils.PI / 3 + .52f; hell(0xe8f8ff, MathUtils.sin(a) * 4.4f, e.hoch - .08f, MathUtils.cos(a) * 4.4f, 1, .06f, 1); }
        }
        void labor() {
            ort(0, 0, false); float w = e.w, d = e.d, h = e.hoch; int wand = 0x353c46, dun = 0x20262e, k = 0xc87a44, t = 0x50e8f0;
            q(dun, 0, -.12f, 0, w, .12f, d); for (int i = 1; i < 8; i++) hell(0x0c2c34, -w / 2 + i * w / 8, -.01f, 0, .05f, .02f, d); for (int i = 1; i < 6; i++) hell(0x0c2c34, 0, -.01f, -d / 2 + i * d / 6, w, .02f, .05f);
            q(0x4a525c, 0, h, 0, w, .15f, d); for (int i = 0; i < 4; i++) for (int j = -1; j <= 1; j += 2) hell(0xf0faff, -w / 2 + (i + .5f) * w / 4, h - .08f, j * d * .25f, 3.4f, .08f, .35f);
            for (int i = -1; i <= 1; i += 2) { q(wand, 0, 0, i * (d / 2 + .06f), w, h, .12f); q(wand, i * (w / 2 + .06f), 0, 0, .12f, h, d); for (int j = 0; j < 7; j++) q(0x5c5248, -w / 2 + 1 + j * 3.6f, 0, i * (d / 2 - .05f), .6f, h, .25f); hell(t, 0, 3.4f, i * (d / 2 - .02f), w, .06f, .04f); }
            float x = e.lx - e.x - .82f; b.ort(x, 0, 0, 90); l.ort(x, 0, 0, 90); tuer(b, l); ort(0, 0, false);
            // Podest für den Anzug mit vier Greifarmen
            float[] a = anzug(e); float ax = a[0] - e.x, az = a[1] - e.z; b.rohr(0x3a424c, ax, 0, az, 2.4f, .12f, 2.2f, 6); l.rohr(t, ax, .12f, az, 2.1f, .14f, 2.1f, 6); b.rohr(0x2a3038, ax, .13f, az, 1.9f, .16f, 1.9f, 6);
            for (int i = -1; i <= 1; i += 2) for (int j = -1; j <= 1; j += 2) { float px = ax + i * 2.1f, pz = az + j * 1.5f; q(0x50565e, px, 0, pz, .5f, .4f, .5f); q(k, px, .4f, pz, .24f, 1.6f, .24f); q(0x50565e, px - i * .45f, 1.9f, pz - j * .15f, 1.1f, .2f, .2f); q(k, px - i * .95f, 1.45f, pz - j * .3f, .16f, .6f, .16f); hell(0xffb050, px - i * .95f, 1.36f, pz - j * .3f, .1f, .1f, .1f); stoss(px, pz, .5f, .5f); }
            // Wand aus Bildschirmen und Steuerpult
            for (int i = 0; i < 5; i++) for (int j = 0; j < 2; j++) { q(0x14181e, -6 + i * 2.2f, 1.3f + j * 1.25f, -d / 2 + .12f, 2.05f, 1.1f, .12f); hell(new int[]{0x1f6a8a, 0x1c5a4a, 0x7a4a1c, 0x1f4a7a, 0x5a2a5a}[(i + j * 2) % 5], -6 + i * 2.2f, 1.36f + j * 1.25f, -d / 2 + .2f, 1.93f, .98f, .03f); for (int n = 0; n < 5; n++) hell(n % 2 == 0 ? t : 0xffc070, -6.7f + i * 2.2f + n * .33f, 1.5f + j * 1.25f, -d / 2 + .23f, .14f, .15f + zf.nextFloat() * .6f, .03f); }
            q(0x2a3038, -1.6f, 0, -d / 2 + 1.8f, 8, .9f, .8f); q(k, -1.6f, .9f, -d / 2 + 1.8f, 8.2f, .06f, .95f); for (int i = 0; i < 9; i++) hell(i % 3 == 0 ? 0xff7050 : t, -5 + i * .85f, .96f, -d / 2 + 1.7f, .5f, .03f, .3f); stoss(-1.6f, -d / 2 + 1.8f, 8.2f, .95f);
            // Werkbank mit einem halb gebauten Flügel
            q(0x6a4a30, -8, .85f, d / 2 - 1.2f, 4, .12f, 1.3f); q(0xa8302a, -9.4f, 0, d / 2 - 1.2f, 1, .85f, 1.1f); q(0xa8302a, -6.6f, 0, d / 2 - 1.2f, 1, .85f, 1.1f); stoss(-8, d / 2 - 1.2f, 4, 1.3f); for (int i = 0; i < 4; i++) q(0xe8f0f2, -8.6f + i * .36f, 1 + i * .05f, d / 2 - 1.3f, .3f, .05f, 1 - i * .14f); q(0x0f5a68, -9, 1, d / 2 - 1.3f, .4f, .16f, .9f); hell(0xffb050, -7.1f, 1.1f, d / 2 - 1, .1f, .2f, .1f); q(0x50565e, -8, 1.8f, d / 2 - .1f, 3.8f, 1.4f, .08f); for (int i = 0; i < 9; i++) q(i % 3 == 0 ? k : 0xc4ccd4, -9.6f + i * .4f, 2, d / 2 - .18f, .09f, .7f + (i * 5 % 3) * .15f, .08f);
            // Rechner und ein zerlegtes Triebwerk
            for (int i = 0; i < 4; i++) { float px = -9.6f + i * 1.1f; q(0x14181e, px, 0, -d / 2 + .7f, 1, 2.6f, .9f); for (int n = 0; n < 9; n++) hell((n * 3 + i) % 4 == 0 ? 0xffa040 : 0x40e090, px - .3f + (n * 5 % 7) * .1f, .3f + n * .25f, -d / 2 + 1.16f, .07f, .05f, .02f); if (i < 2) stoss(px, -d / 2 + .7f, 1.1f, .9f); }
            for (int i = 0; i < 4; i++) b.rohr(i % 2 == 0 ? 0x8a929c : k, 6.4f, .9f + i * .5f, d / 2 - 1.6f, .75f - i * .1f, 1.35f + i * .5f, .7f - i * .1f, 14); q(0x50565e, 6.4f, 0, d / 2 - 1.6f, 1.2f, .9f, 1.2f); stoss(6.4f, d / 2 - 1.6f, 1.4f, 1.4f);
            // Startschacht
            float[] c = schacht(e); float sx = c[0] - e.x, sz = c[1] - e.z; b.rohr(0x3a424c, sx, 0, sz, 2, .1f, 1.9f, 24); l.rohr(0xffb050, sx, .1f, sz, 1.75f, .12f, 1.75f, 24); b.rohr(0x20262e, sx, .11f, sz, 1.55f, .14f, 1.55f, 24); for (int i = 0; i < 4; i++) { float g = i * MathUtils.HALF_PI + .78f; q(k, sx + MathUtils.sin(g) * 1.95f, 0, sz + MathUtils.cos(g) * 1.95f, .2f, h, .2f); }
            for (int i = 0; i < 14; i++) { float g = i * MathUtils.PI2 / 14; q(0x14181e, sx + MathUtils.sin(g) * 1.8f, h - .5f, sz + MathUtils.cos(g) * 1.8f, .85f, .5f, .85f); hell(t, sx + MathUtils.sin(g) * 1.4f, h - .52f, sz + MathUtils.cos(g) * 1.4f, .2f, .05f, .2f); }
        }
    }

    /** Baut den Raum in seinen eigenen Koordinaten, Ursprung = Mitte am Boden. fest bekommt alles, woran ich anstosse. */
    static Model bauen(HouseBuilder.Spec s, Etage e, int stil, FloatArray fest) {
        Innen i = new Innen(e, s, stil);
        if (e.art == LABOR) i.labor();
        else {
            i.huelle();
            float vx = s.x0() - e.x, vz = s.zf() - e.z; i.ort(0, 0, false); // runde Türme, die an der Hausecke ins Zimmer ragen
            if (s.form == 3 && !e.turm) { i.stoss(vx + s.w + 2.4f, vz + s.d - 2, 6.6f, 5); i.stoss(vx - .6f, vz + 2.4f, 3.7f, 2.8f); }
            if (s.form == 6 && !e.turm) for (float[] t : new float[][]{{-1, .8f}, {s.w + .4f, .8f}, {-1, s.d - .8f}, {s.w + 1, s.d - .8f}}) { i.stoss(vx + t[0], vz + t[1], 5.6f, 3.6f); i.stoss(vx + t[0], vz + t[1], 3.6f, 5.6f); }
            if (e.turm) i.turmzimmer();
            else if (s.form == 7) i.bruecke();
            else if (s.form == 6) i.rittersaal();
            else if (e.r > 0) { // rund: vier Ecken, die Rückwände zeigen nach aussen
                int[] p = {0, 3, 1, 2}; for (int k = 0; k < 4; k++) { i.ort(k % 2 == 0 ? 2.9f : -2.6f, k < 2 ? 4.1f : -4.1f, k > 1); i.baustein(p[k]); }
                i.lampen(3, 3, 11, 11);
            } else i.fuellen(switch (s.form) { case 0 -> new int[]{0, 5, 8, 1}; case 1 -> new int[]{0, 1, 3}; case 2 -> new int[]{0, 8, 1, 2, 7, 5}; case 3 -> new int[]{0, 5, 1, 7}; default -> e.y > H + 3 ? new int[]{2, 3, 4, 6, 7, 1} : new int[]{0, 8, 1, 5, 4, 6}; });
        }
        fest.addAll(i.fest);
        i.b.ort(); i.l.ort();
        ModelBuilder mb = new ModelBuilder(); mb.begin();
        i.b.teil(mb, "raum", Bau.matt()); if (!i.l.leer()) i.l.teil(mb, "licht", Bau.leuchten(.24f, .24f, .23f));
        return mb.end();
    }
}
