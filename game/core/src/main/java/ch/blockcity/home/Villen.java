package ch.blockcity.home;

import static ch.blockcity.home.HouseBuilder.*;

import ch.blockcity.city.CityMap;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder;
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.CylinderShapeBuilder;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import ch.blockcity.weltraum.Bau;

/**
 * Die grossen Villen. Der Wohnraum im Erdgeschoss bleibt ein Rechteck, damit Bett, Schrank und Möbel stimmen.
 * Drumherum baue ich Flügel, Türme, Terrassen, Glas und Dächer. Alles ist eigene Form, keine Kopie eines echten Hauses.
 */
final class Villen {
    private Villen() { }
    private static final Matrix4 mt = new Matrix4();
    private static final Vector3 v1 = new Vector3(), v2 = new Vector3(), v3 = new Vector3(), nn = new Vector3();
    private static final int GLAS = 0x8cc4e0, WEISS = 0xf2f2ee, RASEN = 0x4e9242;

    // ---------- Grundformen ----------
    static void zyl(float x, float y, float z, float r, float h, int ecken) { zyl(x, y, z, r, r, h, ecken); }
    static void zyl(float x, float y, float z, float rx, float rz, float h, int ecken) {
        mt.setToTranslation(x, y + h / 2, z); b.setVertexTransform(mt);
        CylinderShapeBuilder.build(b, rx * 2, h, rz * 2, ecken);
        b.setVertexTransform(null);
    }
    static void kegel(float x, float y, float z, float r, float h, int ecken) {
        mt.setToTranslation(x, y + h / 2, z); b.setVertexTransform(mt);
        com.badlogic.gdx.graphics.g3d.utils.shapebuilders.ConeShapeBuilder.build(b, r * 2, h, r * 2, ecken);
        b.setVertexTransform(null);
    }
    /** Dreieck, von beiden Seiten sichtbar. */
    static void drei(float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz) {
        for (int i = 0; i < 2; i++) {
            v1.set(ax, ay, az);
            if (i == 0) { v2.set(bx, by, bz); v3.set(cx, cy, cz); } else { v2.set(cx, cy, cz); v3.set(bx, by, bz); }
            nn.set(v2).sub(v1).crs(v3.x - v1.x, v3.y - v1.y, v3.z - v1.z).nor();
            short p = b.vertex(v1, nn, null, null), q = b.vertex(v2, nn, null, null), r = b.vertex(v3, nn, null, null);
            b.triangle(p, q, r);
        }
    }
    static void vier(float... p) { drei(p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7], p[8]); drei(p[0], p[1], p[2], p[6], p[7], p[8], p[9], p[10], p[11]); }
    /** Fenster auf einem runden Turm, nur von aussen sichtbar. Winkel 0 schaut nach -Z. */
    static void turmfenster(float x, float y, float z, float r, float a, float w, float h) {
        float nx = MathUtils.sin(a), nz = -MathUtils.cos(a), tx = -nz * w / 2, tz = nx * w / 2, k = r + .05f;
        v1.set(x + nx * k, y, z + nz * k); nn.set(nx, 0, nz);
        b.rect(new Vector3(v1).add(tx, 0, tz), new Vector3(v1).add(-tx, 0, -tz), new Vector3(v1).add(-tx, h, -tz), new Vector3(v1).add(tx, h, tz), nn);
    }
    /** Satteldach: First längs Z, oder längs X mit quer. */
    static void giebel(float x, float y, float z, float w, float h, float d, boolean quer, int dach, int wand) {
        float a = w / 2, c = d / 2;
        col(dach);
        if (!quer) {
            vier(x - a, y, z - c, x, y + h, z - c, x, y + h, z + c, x - a, y, z + c); vier(x + a, y, z - c, x, y + h, z - c, x, y + h, z + c, x + a, y, z + c);
            vier(x - a, y - .18f, z - c, x, y + h - .18f, z - c, x, y + h, z - c, x - a, y, z - c); vier(x + a, y - .18f, z - c, x, y + h - .18f, z - c, x, y + h, z - c, x + a, y, z - c);
            col(wand); float k = .5f; drei(x - a + k, y, z - c + .55f, x + a - k, y, z - c + .55f, x, y + h - .25f, z - c + .55f); drei(x - a + k, y, z + c - .55f, x + a - k, y, z + c - .55f, x, y + h - .25f, z + c - .55f);
        } else {
            vier(x - a, y, z - c, x - a, y + h, z, x + a, y + h, z, x + a, y, z - c); vier(x - a, y, z + c, x - a, y + h, z, x + a, y + h, z, x + a, y, z + c);
            col(wand); float k = .5f; drei(x - a + .55f, y, z - c + k, x - a + .55f, y, z + c - k, x - a + .55f, y + h - .25f, z); drei(x + a - .55f, y, z - c + k, x + a - .55f, y, z + c - k, x + a - .55f, y + h - .25f, z);
        }
    }
    /** Walmdach. */
    static void walm(float x, float y, float z, float w, float h, float d, int dach) {
        float a = w / 2, c = d / 2, f = Math.max(0, a - c * .9f), g = Math.max(0, c - a * .9f);
        col(dach);
        vier(x - a, y, z - c, x - f, y + h, z - g, x + f, y + h, z - g, x + a, y, z - c); vier(x - a, y, z + c, x - f, y + h, z + g, x + f, y + h, z + g, x + a, y, z + c);
        vier(x - a, y, z - c, x - f, y + h, z - g, x - f, y + h, z + g, x - a, y, z + c); vier(x + a, y, z - c, x + f, y + h, z - g, x + f, y + h, z + g, x + a, y, z + c);
    }
    private static void fensterreihe(float x0, float x1, float y, float z, int n, float w, float h) { col(GLAS, .3f); for (int i = 0; i < n; i++) box(x0 + (x1 - x0) * (i + .5f) / n, y, z, w, h, .08f); }
    private static void fensterseite(float x, float z0, float z1, float y, int n, float w, float h) { col(GLAS, .3f); for (int i = 0; i < n; i++) box(x, y, z0 + (z1 - z0) * (i + .5f) / n, .08f, h, w); }
    private static void baum(float x, float z, float g) { col(0x6a4a2c); box(x, 0, z, .35f * g, 2 * g, .35f * g); col(0x3f8a3c); box(x, 1.8f * g, z, 2.2f * g, 1.5f * g, 2.2f * g); box(x, 3.1f * g, z, 1.4f * g, .9f * g, 1.4f * g); }
    private static void palme(float x, float z) { col(0x8a6a40); box(x, 0, z, .3f, 4.2f, .3f); col(0x3f9a48); for (int i = 0; i < 4; i++) { float a = i * MathUtils.HALF_PI; box(x + MathUtils.cos(a) * 1.1f, 4.1f, z + MathUtils.sin(a) * 1.1f, i % 2 == 0 ? 2.2f : .5f, .16f, i % 2 == 0 ? .5f : 2.2f); } }
    private static void hecke(float x, float z, float w, float d) { col(0x3a7a36); box(x, 0, z, w, 1, d); }
    private static void pool(float x, float z, float w, float d) { col(0xe8e4d8); box(x, .02f, z, w + 1.2f, .12f, d + 1.2f); col(0x2a9ae0, .08f); box(x, .06f, z, w, .1f, d); col(0xffffff); box(x - w * .3f, .1f, z + d / 2 + 1.6f, 1.8f, .3f, .7f); box(x + w * .1f, .1f, z + d / 2 + 1.6f, 1.8f, .3f, .7f); }
    private static void saeule(float x, float z, float h) { zyl(x, 0, z, .28f, h, 10); box(x, h - .25f, z, .8f, .25f, .8f); box(x, 0, z, .8f, .25f, .8f); }

    // ---------- Garage ----------
    /** Bis drei Autos: markierte Plätze unter freiem Himmel. */
    static void parkplaetze(Spec s) {
        float L = s.lot();
        for (int k = 0; k < s.plaetze; k++) {
            float x = s.platzX(k), z = s.platzZ(k), w = s.platzB(k), v = z - 2.7f, h = z + 2.7f;
            col(0x5c5f66); box(x, 0, (h - L / 2) / 2, w + .1f, .07f, h + L / 2);
            col(0xf4f4f0);
            box(x - w / 2 + .06f, .02f, z, .12f, .07f, 5.4f); box(x + w / 2 - .06f, .02f, z, .12f, .07f, 5.4f); box(x, .02f, h - .06f, w, .07f, .12f);
            box(x, .02f, v + .45f, .16f, .07f, .7f); // Strich vorne: hier geht es hinein
            for (int i = 0; i <= k; i++) box(x - .3f * k + i * .6f, .02f, h - .75f, .22f, .07f, .7f); // Platznummer als Striche
        }
        float x = s.plaetze == 1 ? s.garX() + 1.8f : s.lot() / 2 - .3f, z = s.zf() + 4.3f;
        col(0x9aa0a8); box(x, 0, z, .1f, 2.3f, .1f); col(0x2458c8, .3f); box(x, 1.7f, z - .06f, .7f, .7f, .06f); col(0xffffff, .5f); box(x - .12f, 1.8f, z - .1f, .1f, .5f, .04f); box(x + .02f, 2.18f, z - .1f, .3f, .1f, .04f); box(x + .02f, 1.98f, z - .1f, .3f, .1f, .04f); box(x + .14f, 2.08f, z - .1f, .08f, .2f, .04f);
    }
    /** Ab vier Autos: Rampe mit Portal zur Tiefgarage. */
    static void einfahrt(Spec s) {
        float x = s.garX(), z = s.zf(), w = s.gw;
        col(0x4a4e56); box(x - w / 2 + .3f, 0, z + 2, .6f, 3, 4.6f); box(x + w / 2 - .3f, 0, z + 2, .6f, 3, 4.6f); box(x, 0, z + 4.2f, w, 3, .4f);
        col(s.form == 7 ? 0x2a3038 : s.trim); box(x, 3, z + 1.9f, w + .5f, .35f, 5.2f);
        col(0x101216); box(x, .06f, z + 3.95f, w - 1.2f, 2.9f, .1f);
        col(0x26292e); for (int i = 0; i < 5; i++) box(x, .06f, z - .1f + i * .8f, w - 1.2f, .05f, .5f);
        col(0xf0c020, .35f); box(x, 2.6f, z - .35f, w - 1.2f, .22f, .1f); box(x - w / 2 + .3f, .4f, z - .33f, .3f, 1.4f, .06f); box(x + w / 2 - .3f, .4f, z - .33f, .3f, 1.4f, .06f);
        col(0x2458c8, .35f); box(x, 3.4f, z - .3f, 1.1f, 1.1f, .12f); col(0xffffff, .6f); box(x + .2f, 3.55f, z - .4f, .14f, .8f, .06f); box(x, 4.2f, z - .4f, .5f, .14f, .06f); box(x, 3.88f, z - .4f, .5f, .14f, .06f); box(x - .2f, 4.03f, z - .4f, .12f, .32f, .06f);
    }
    static void einfahrtKoerper(CityMap m, Spec s, float ox, float oy, float oz) {
        float x = ox + s.garX(), z = oz + s.zf(), w = s.gw;
        m.fest(x - w / 2, oy, z - .3f, x - w / 2 + .6f, oy + 3, z + 4.3f); m.fest(x + w / 2 - .6f, oy, z - .3f, x + w / 2, oy + 3, z + 4.3f);
        m.fest(x - w / 2, oy, z + 3.8f, x + w / 2, oy + 3, z + 4.4f); m.fest(x - w / 2 - .25f, oy + 3, z - .7f, x + w / 2 + .25f, oy + 3.35f, z + 4.5f);
        m.addNpcBox(x - w / 2 - .2f, z - .6f, x + w / 2 + .2f, z + 4.6f);
    }

    // ---------- Erdgeschoss und Garten (immer sichtbar) ----------
    static void unten(Spec s) {
        float L = s.lot(), x0 = s.x0(), zf = s.zf(), W = s.w, D = s.d, cx = x0 + W / 2, cz = zf + D / 2, x1 = x0 + W, z1 = zf + D, hinten = L / 2;
        // Gartenmauer und Hecke rund ums Grundstück, vorne offen für Weg und Einfahrt
        if (s.form != 7) { hecke(-L / 2 + .5f, 0, .7f, L - 1); hecke(L / 2 - .5f, 0, .7f, L - 1); hecke(0, L / 2 - .5f, L - 1, .7f); }
        switch (s.form) {
            case 1 -> {
                col(0x9a6a40); box(cx, .02f, z1 + 2.2f, W + 2, .1f, 4.2f); // Holzterrasse
                col(s.trim); for (int i = 0; i < 3; i++) box(x1 + 6.2f, 0, zf - 2 + i * 5, .35f, 3.7f, .35f);
                pool(x1 + 4.4f, z1 + 1.8f, 5.5f, 4);
                baum(-L / 2 + 2.2f, -L / 2 + 4, 1); baum(L / 2 - 2.6f, hinten - 3.4f, 1.2f); palme(-L / 2 + 2, hinten - 3);
            }
            case 2 -> {
                float fl = 7, vz = -L / 2 + 5, ld = zf + 4 - vz; // zwei Flügel bilden den Hof
                for (int i = -1; i <= 1; i += 2) {
                    float x = cx + i * (W / 2 + fl / 2 - .2f);
                    if (i > 0 && x + fl / 2 > s.garX() - s.gw / 2 - .3f) x = s.garX() - s.gw / 2 - .4f - fl / 2;
                    col(s.wall); box(x, 0, vz + ld / 2, fl, 3.6f, ld);
                    fensterseite(x - i * (fl / 2 + .03f), vz + .5f, zf - .5f, .9f, 3, 1.3f, 1.8f); fensterreihe(x - fl / 2, x + fl / 2, .9f, vz - .03f, 2, 1.5f, 1.8f);
                    col(s.trim); box(x, 3.4f, vz + ld / 2, fl + .3f, .25f, ld + .3f);
                    walm(x, 3.6f, vz + ld / 2, fl + 1, 2.2f, ld + 1, s.roof);
                }
                col(0xd8ccb0); box(cx, .02f, zf - 5, W - .6f, .06f, 9.8f);
                col(0xc8c0b0); zyl(cx - 4.6f, 0, zf - 5.6f, 1.7f, .55f, 16); zyl(cx - 4.6f, .5f, zf - 5.6f, .3f, 1.1f, 8); zyl(cx - 4.6f, 1.5f, zf - 5.6f, .9f, .15f, 12); col(0x4ab0e8, .4f); zyl(cx - 4.6f, .5f, zf - 5.6f, 1.45f, .1f, 16);
                col(s.trim); for (int i = 0; i < 6; i++) { float x = x0 + 1 + i * (W - 2) / 5; if (Math.abs(x - s.doorX()) > 1.2f) saeule(x, zf - 1.7f, 3.4f); }
                pool(cx, z1 + 3.6f, 9, 4); baum(x0 - 4, z1 + 3, 1.1f); baum(x1 + 5, z1 + 4, 1.1f);
            }
            case 3 -> {
                float r = 3.6f, tx = x1 + 2.4f, tz = z1 - 2;
                col(0x8a8478); zyl(tx, 0, tz, r + .3f, 1.2f, 18); col(s.wall); zyl(tx, 1.2f, tz, r, 11, 18);
                col(GLAS, .4f); for (int i = 0; i < 6; i++) { float a = i * 1.05f - .4f; for (int k = 0; k < 3; k++) turmfenster(tx, 2.4f + k * 3.2f, tz, r, a, 1.1f, 1.6f); }
                col(s.trim); zyl(tx, 12.1f, tz, r + .5f, .5f, 18);
                // Offene Aussicht unter dem Kegeldach: Pfosten und Brüstung
                for (int i = 0; i < 8; i++) { float a = i * MathUtils.PI / 4 + .2f; box(tx + MathUtils.sin(a) * (r + .25f), 12.6f, tz + MathUtils.cos(a) * (r + .25f), .22f, 2.9f, .22f); }
                for (int i = 0; i < 24; i++) { float a = i * MathUtils.PI / 12; box(tx + MathUtils.sin(a) * (r + .3f), 12.6f, tz + MathUtils.cos(a) * (r + .3f), .1f, .95f, .1f); box(tx + MathUtils.sin(a) * (r + .3f), 13.5f, tz + MathUtils.cos(a) * (r + .3f), 1, .1f, .3f); }
                zyl(tx, 15.4f, tz, r + .6f, .2f, 18); col(s.roof); kegel(tx, 15.6f, tz, r + 1, 6, 18); col(0xe0b440); box(tx, 21.4f, tz, .1f, 1.4f, .1f); box(tx + .4f, 22.3f, tz, .8f, .4f, .06f);
                float ux = x0 - .6f, uz = zf + 2.4f; col(s.wall); zyl(ux, 0, uz, 2, 8, 14); col(s.trim); zyl(ux, 7.9f, uz, 2.3f, .35f, 14); col(s.roof); kegel(ux, 8.2f, uz, 2.6f, 4.4f, 14); col(GLAS, .4f); box(ux, 2, uz - 2, .8f, 1.6f, .3f); box(ux, 5.2f, uz - 2, .8f, 1.6f, .3f);
                col(0x8a8478); box(cx, .02f, zf - 3, 4, .08f, 6);
                baum(-L / 2 + 2.4f, hinten - 4, 1.4f); baum(2, hinten - 3.2f, 1.2f); baum(L / 2 - 3, hinten - 3, 1.3f);
            }
            case 4 -> {
                col(s.trim); for (int i = 0; i < 4; i++) box(x0 + 1.2f + i * (W - 2.4f) / 3, 0, zf - 2.6f, .3f, 3.6f, .3f);
                pool(cx + 1, z1 + 4, 12, 4.4f); palme(x0 - 2, zf - 3); palme(x1 + 1.5f, z1 + 3); palme(x0 - 2, z1 + 4); hecke(x0 + 3, -L / 2 + 1.4f, 5, .8f);
            }
            case 5 -> {
                float r = Math.max(W, D) / 2 + 3.4f; // Rundbau: Säulenring trägt das grosse Dach
                col(0xeadfc4); zyl(cx, .01f, cz, r + 1.4f, .06f, 36);
                col(s.trim); for (int i = 0; i < 14; i++) { float a = i * MathUtils.PI2 / 14 + .22f, x = cx + MathUtils.sin(a) * (r - .6f), z = cz - MathUtils.cos(a) * (r - .6f); if (Math.abs(x - s.doorX()) > 1.6f || z > cz) zyl(x, 0, z, .3f, 3.7f, 10); }
                pool(cx + 1, z1 + 8, 9, 4); palme(-L / 2 + 2.4f, hinten - 4); palme(L / 2 - 3, hinten - 5); palme(-L / 2 + 2.4f, -L / 2 + 4); palme(x1 + 4.4f, z1 + 4);
            }
            case 6 -> {
                float r = 3;
                for (int i = 0; i < 4; i++) {
                    float x = i % 2 == 0 ? x0 - 1 : x1 + 1, z = i < 2 ? zf + .8f : z1 - .8f;
                    if (i == 1) x = x1 + .4f;
                    col(0xc8bca8); zyl(x, 0, z, r + .25f, 1, 18); col(s.wall); zyl(x, 1, z, r, 11, 18); col(s.trim); zyl(x, 11.6f, z, r + .45f, .6f, 18);
                    if (i == 0 || i == 3) Etagen.zinnen(x, 12.2f, z, r + .15f, s.wall, i == 0 ? 0xb02a30 : 0x2e4468);
                    else { col(s.roof); kegel(x, 12.2f, z, r + .9f, 6, 18); col(0xe0b440); box(x, 18.1f, z, .1f, 1.2f, .1f); }
                    col(GLAS, .4f); for (int k = 0; k < 3; k++) for (int n = -1; n <= 1; n++) turmfenster(x, 2.4f + 3.1f * k, z, r, (i < 2 ? 0 : MathUtils.PI) + n * 1.05f, .8f, 1.7f);
                }
                // Mauer mit Zinnen und Torbogen
                float mz = -L / 2 + 3; col(s.wall);
                float tl = s.doorX() - 2.2f, tr = s.doorX() + 2.2f, me = s.garX() - s.gw / 2 - .6f;
                box((-L / 2 + 1 + tl) / 2, 0, mz, tl + L / 2 - 1, 2.4f, .7f); box((tr + me) / 2, 0, mz, me - tr, 2.4f, .7f);
                for (float x = -L / 2 + 1.6f; x < me; x += 1.6f) if (x < tl || x > tr) box(x, 2.4f, mz, .8f, .7f, .7f);
                box(tl - .6f, 0, mz, 1.4f, 4.6f, 1.4f); box(tr + .6f, 0, mz, 1.4f, 4.6f, 1.4f); box(s.doorX(), 3.8f, mz, 4.4f, 1.1f, 1);
                col(0xb02a30); box(tl - .6f, 2.4f, mz - .75f, .8f, 1.8f, .06f); box(tr + .6f, 2.4f, mz - .75f, .8f, 1.8f, .06f);
                col(0xc8c0b0); zyl(s.doorX() - 6, 0, zf - 7, 2, .6f, 18); zyl(s.doorX() - 6, .5f, zf - 7, .35f, 1.6f, 8); zyl(s.doorX() - 6, 2, zf - 7, 1, .15f, 14); col(0x4ab0e8, .4f); zyl(s.doorX() - 6, .55f, zf - 7, 1.7f, .1f, 18);
                for (int i = 0; i < 4; i++) { baum(-L / 2 + 5 + i * 9.5f, hinten - 4.6f, 1.2f); hecke(-L / 2 + 5 + i * 9.5f, hinten - 9, 5, .8f); }
            }
            case 7 -> falkenhorst(s);
            default -> { }
        }
    }

    /** Falkenhorst: sechseckige Basaltkörper, Kupfer und ein Dach wie zwei ausgebreitete Schwingen über dem Meer. */
    private static void falkenhorst(Spec s) {
        float L = s.lot(), x0 = s.x0(), zf = s.zf(), W = s.w, D = s.d, cx = x0 + W / 2, z1 = zf + D, h = L / 2;
        col(0x6c727a); box(0, .02f, 0, L - .6f, .05f, L - .6f);
        col(0x50565e); for (int i = 0; i < 6; i++) box(0, .05f, -h + 5 + i * 10, L - .8f, .03f, .14f);
        col(RASEN); box(-h + 6, .05f, 6, 9, .08f, 34); box(h - 6, .05f, 20, 9, .08f, 20);
        // Vorne Mauer mit Durchgang zur Haustür und breitem Schiebetor für die Autos
        float[] mau = vordermauer(s);
        for (int i = 0; i < mau.length; i += 2) { float m = (mau[i] + mau[i + 1]) / 2, w = mau[i + 1] - mau[i]; col(s.wall); box(m, 0, TOR_Z - h, w, 1.5f, .5f); col(0xc87a44); box(m, 1.5f, TOR_Z - h, w + .1f, .12f, .62f); }
        for (float x : new float[]{s.doorX() - 2, s.doorX() + 2, s.garX() - TOR_B, s.garX() + TOR_B}) { col(0x2a3038); zyl(x, 0, TOR_Z - h, .55f, 2.7f, 6); col(0x40e0ff, .8f); zyl(x, 2.7f, TOR_Z - h, .4f, .25f, 6); col(0xc87a44); zyl(x, 2.95f, TOR_Z - h, .6f, .12f, 6); }
        // Aussichtsdeck über der Klippe
        col(0x9c6a42); box(cx, .04f, z1 + 7.5f, W + 12, .1f, 13);
        for (int i = 0; i < 3; i++) { col(0x3a424c); zyl(cx - 15 + i * 15, .02f, z1 + 13, 5.4f, .16f, 6); }
        pool(cx - 4, z1 + 5, 13, 5);
        col(0x9ad4f0, .35f); box(cx, .1f, h - 1, L - 3, 1.05f, .1f); box(-h + 1, .1f, 8, .1f, 1.05f, L - 18); col(0xc87a44); box(cx, 1.12f, h - 1, L - 3, .1f, .2f);
        // Seitenflügel aus Sechsecken
        for (int i = 0; i < 2; i++) {
            float x = i == 0 ? x0 - 5.6f : s.x0() + W + 5.4f, z = zf + D - 5.5f;
            col(s.wall); zyl(x, 0, z, 6.2f, 4.2f, 6); col(GLAS, .45f); zyl(x, 1, z, 6.26f, 2, 6); col(s.trim); zyl(x, 4.2f, z, 6.6f, .35f, 6);
            col(s.wall); zyl(x, 4.5f, z, 4.4f, 3.4f, 6); col(GLAS, .45f); zyl(x, 5.4f, z, 4.46f, 1.6f, 6); col(s.trim); zyl(x, 7.9f, z, 4.8f, .3f, 6);
        }
        // Landeplatz
        float lx = -h + 9, lz = -h + 10; col(0x2c3138); zyl(lx, .02f, lz, 6.5f, .14f, 6); col(0xf0c020, .4f); box(lx - 1.3f, .1f, lz, .4f, .1f, 3.4f); box(lx + 1.3f, .1f, lz, .4f, .1f, 3.4f); box(lx, .1f, lz, 2.4f, .1f, .4f);
        for (int i = 0; i < 6; i++) { float a = i * MathUtils.PI / 3; col(0x40e0ff, .8f); box(lx + MathUtils.sin(a) * 6, .1f, lz + MathUtils.cos(a) * 6, .3f, .2f, .3f); }
        col(0x40d8ff, .7f); for (int i = 0; i < 7; i++) { box(s.doorX() - 1.3f, .06f, zf - 2 - i * 2.2f, .3f, .1f, .3f); box(s.doorX() + 1.3f, .06f, zf - 2 - i * 2.2f, .3f, .1f, .3f); }
        baum(-h + 5, 2, 1.2f); baum(-h + 6, 14, 1.4f); baum(h - 6, 16, 1.3f); baum(h - 5, 27, 1.1f);
    }

    // ---------- Dach und Obergeschosse (weg, solange ich drin bin) ----------
    static void oben(Spec s) {
        float x0 = s.x0(), zf = s.zf(), W = s.w, D = s.d, cx = x0 + W / 2, cz = zf + D / 2, x1 = x0 + W, z1 = zf + D;
        switch (s.form) {
            case 1 -> {
                col(s.roof); box(cx, H, cz, W + 1.2f, .35f, D + 1.2f);
                // Obergeschoss ragt nach rechts und nach vorne hinaus
                col(s.wall); box(cx + 4.4f, H + .35f, cz - 2, W - 1, 3.1f, D - 4); col(GLAS, .3f); box(cx + 4.4f, H + .8f, cz - 2 - (D - 4) / 2 - .03f, W - 3, 2.2f, .08f); box(cx + 4.4f + (W - 1) / 2 + .03f, H + .8f, cz - 2, .08f, 2.2f, D - 6);
                col(s.trim); box(cx - 1.4f, H + .35f, cz - 2 - (D - 4) / 2 - .05f, 2.2f, 3.1f, .12f); col(s.roof); box(cx + 4.4f, H + 3.4f, cz - 2, W + .2f, .35f, D - 2.8f);
                col(0x9ad4f0, .3f); box(cx - 3, H + .35f, z1 - .1f, W - 6, .9f, .08f); col(0x3a8040); for (int i = 0; i < 4; i++) box(x0 + 1 + i * 1.4f, H + .35f, z1 - 1, 1, .7f, .7f);
            }
            case 2 -> {
                col(s.trim); box(cx, H - .1f, zf - 1, W + .6f, .35f, 2.4f);
                col(s.wall); box(cx, H, cz, W, 3.2f, D); fensterreihe(x0, x1, H + .8f, zf - .03f, 5, 1.4f, 1.7f); fensterreihe(x0, x1, H + .8f, z1 + .03f, 5, 1.4f, 1.7f); fensterseite(x0 - .03f, zf, z1, H + .8f, 3, 1.4f, 1.7f); fensterseite(x1 + .03f, zf, z1, H + .8f, 3, 1.4f, 1.7f);
                col(s.trim); box(cx, H + 3.05f, cz, W + .5f, .3f, D + .5f);
                walm(cx, H + 3.3f, cz, W + 1.6f, 3.4f, D + 1.6f, s.roof);
                giebel(cx, H + 3.3f, zf + .6f, 6, 2.4f, 3.4f, false, s.roof, s.wall);
            }
            case 3 -> {
                col(s.wall); box(cx, H, cz, W, 3, D); fensterreihe(x0 + 1, x1 - 1, H + .7f, zf - .03f, 3, 1.3f, 1.7f); fensterreihe(x0 + 1, x1 - 1, H + .7f, z1 + .03f, 3, 1.3f, 1.7f);
                col(s.trim); for (int i = 0; i <= 5; i++) box(x0 + i * W / 5, H, zf - .05f, .25f, 3, .12f); box(cx, H + 1.3f, zf - .05f, W, .2f, .12f); box(cx, H, zf - .05f, W, .25f, .14f);
                giebel(cx, H + 3, cz, W + 1.4f, 7, D + 1.4f, false, s.roof, s.wall);
                col(GLAS, .4f); box(cx, H + 4.4f, zf - .12f, 1.6f, 1.8f, .1f);
                col(0x8a5040); box(cx + 4, H + 5, cz + 2, 1.1f, 5, 1.1f);
            }
            case 4 -> {
                for (int k = 0; k < 3; k++) { // jede Etage springt zurück, davor Garten und Glasbrüstung
                    float y = H + k * 3.5f, v = zf + k * 3.2f - 3, t = z1 - v, w = W + 1 - k * 2.5f;
                    col(s.roof); box(cx, y, v + t / 2, w + 1, .4f, t + .6f); col(0x9ad4f0, .3f); box(cx, y + .4f, v, w + .6f, .9f, .08f);
                    col(0x3a8040); for (int i = 0; i < 6 - k; i++) box(cx - w / 2 + 1.2f + i * (w - 2.4f) / (5 - k), y + .4f, v + .7f, 1.4f, .5f + (i * 7 % 3) * .25f, .7f);
                    if (k == 2) break;
                    float rz = v + 3.2f, rt = z1 - rz; col(s.wall); box(cx, y + .4f, rz + rt / 2, w - 1.6f, 3.1f, rt); col(GLAS, .35f); box(cx, y + .6f, rz - .04f, w - 3, 2.5f, .08f);
                    col(s.trim); for (int i = 0; i < 5; i++) box(cx - w / 2 + 1.5f + i * (w - 3) / 4, y + .4f, rz - .08f, .14f, 3.1f, .1f);
                }
                col(0xe8e4d8); box(cx, H + 7.4f, z1 - 3, 9, .5f, 4.4f); col(0x2a9ae0, .08f); box(cx, H + 7.85f, z1 - 3, 8, .1f, 3.4f);
            }
            case 5 -> {
                float r = Math.max(W, D) / 2 + 3.4f;
                col(s.roof); zyl(cx, H + .1f, cz, r + .8f, .45f, 40);
                col(s.wall); zyl(cx, H + .5f, cz, r - 3.2f, 3, 36); col(GLAS, .4f); zyl(cx, H + 1, cz, r - 3.14f, 1.9f, 36); col(s.trim); for (int i = 0; i < 16; i++) { float a = i * MathUtils.PI2 / 16; box(cx + MathUtils.sin(a) * (r - 3.1f), H + .5f, cz + MathUtils.cos(a) * (r - 3.1f), .3f, 3, .3f); }
                col(s.roof); zyl(cx, H + 3.5f, cz, r - 1.8f, .4f, 36); col(s.wall); zyl(cx, H + 3.9f, cz, r * .42f, 2.2f, 28); col(GLAS, .5f); zyl(cx, H + 4.3f, cz, r * .42f + .05f, 1.3f, 28);
                col(s.trim); kegel(cx, H + 6.1f, cz, r * .5f, 2.4f, 28);
                col(0x3a8040); for (int i = 0; i < 12; i++) { float a = i * MathUtils.PI2 / 12 + .2f; box(cx + MathUtils.sin(a) * (r - .3f), H + .5f, cz + MathUtils.cos(a) * (r - .3f), 1.1f, .7f, 1.1f); }
            }
            case 6 -> {
                col(s.wall); box(cx, H, cz, W, 5.4f, D); fensterreihe(x0 + 3, x1 - 3, H + .6f, zf - .03f, 5, 1.2f, 2); fensterreihe(x0 + 3, x1 - 3, H + 3.2f, zf - .03f, 5, 1.2f, 1.5f); fensterreihe(x0 + 3, x1 - 3, H + 1, z1 + .03f, 5, 1.2f, 2.4f);
                col(s.trim); box(cx, H - .1f, zf, W + .3f, .3f, .5f); box(cx, H + 5.2f, cz, W + .5f, .35f, D + .5f);
                walm(cx, H + 5.5f, cz, W - 5.8f, 5, D + 1, s.roof); walm(cx, H + 5.5f, cz, W + 1, 4, D - 7.8f, s.roof); // kreuzförmig, die Ecken gehören den Türmen
                col(s.wall); box(cx, H, zf - .8f, 6, 7.5f, 2); col(GLAS, .4f); box(cx, H + 1.4f, zf - 1.85f, 2.2f, 4, .1f); giebel(cx, H + 7.5f, zf + .4f, 7, 3.4f, 5.4f, false, s.roof, s.wall);
                col(0x2a3a30); zyl(cx, H + 8.2f, zf - 1.95f, .7f, .1f, 12);
            }
            case 7 -> {
                col(s.roof); box(cx, H, cz, W + .8f, .4f, D + .8f);
                col(s.wall); zyl(cx, H + .4f, cz, 8.4f, 3.6f, 6); col(GLAS, .5f); zyl(cx, H + 1, cz, 8.46f, 2.4f, 6);
                // Schwingen: zwei grosse schräge Flächen mit Kupferkante, sie steigen zum Meer hin an
                float y = H + 3.8f, vz = zf - 5, hz = z1 + 9;
                for (int i = -1; i <= 1; i += 2) {
                    col(s.roof);
                    vier(cx, y + .6f, vz + 3, cx + i * 10, y + 2.4f, vz + 5, cx + i * 21, y + 6.4f, cz + 3, cx, y + 1.4f, cz + 4);
                    vier(cx, y + 1.4f, cz + 4, cx + i * 21, y + 6.4f, cz + 3, cx + i * 15, y + 5.6f, hz - 3, cx, y + 3.4f, hz);
                    col(s.trim);
                    vier(cx + i * 10, y + 2.4f, vz + 5, cx + i * 21, y + 6.4f, cz + 3, cx + i * 21, y + 6, cz + 3, cx + i * 10, y + 2, vz + 5);
                    vier(cx + i * 21, y + 6.4f, cz + 3, cx + i * 15, y + 5.6f, hz - 3, cx + i * 15, y + 5.2f, hz - 3, cx + i * 21, y + 6, cz + 3);
                    vier(cx + i * 15, y + 5.6f, hz - 3, cx, y + 3.4f, hz, cx, y + 3, hz, cx + i * 15, y + 5.2f, hz - 3);
                    vier(cx, y + .6f, vz + 3, cx + i * 10, y + 2.4f, vz + 5, cx + i * 10, y + 2, vz + 5, cx, y + .2f, vz + 3);
                    col(0x40d8ff, .8f); box(cx + i * 20.6f, y + 6.1f, cz + 3, .4f, .4f, .4f);
                }
                col(s.trim); vier(cx - 1.6f, y + .8f, vz + 3.4f, cx, y - .4f, vz - 1.5f, cx, y + 1.2f, vz + .5f, cx, y + 1.4f, vz + 5); vier(cx + 1.6f, y + .8f, vz + 3.4f, cx, y - .4f, vz - 1.5f, cx, y + 1.2f, vz + .5f, cx, y + 1.4f, vz + 5);
                col(s.wall); for (int i = -1; i <= 1; i += 2) { box(cx + i * 9, H, z1 + 5, .5f, 6, .5f); box(cx + i * 9, H - 3.6f, z1 + 5, .6f, 3.8f, .6f); }
            }
            default -> { }
        }
    }

    // ---------- Festes ----------
    static void koerper(CityMap m, Spec s, float ox, float oy, float oz) {
        float x0 = ox + s.x0(), zf = oz + s.zf(), W = s.w, D = s.d, x1 = x0 + W, z1 = zf + D, top = oy + H, dl = ox + s.doorX() - .9f, dr = dl + 1.8f, cx = x0 + W / 2, cz = zf + D / 2, L = s.lot();
        m.fest(x0, oy, zf, dl, top, zf + .3f); m.fest(dr, oy, zf, x1, top, zf + .3f); m.fest(dl, oy + 2.4f, zf, dr, top, zf + .3f);
        m.fest(x0, oy, zf, x0 + .3f, top, z1); m.fest(x1 - .3f, oy, zf, x1, top, z1); m.fest(x0, oy, z1 - .3f, x1, top, z1);
        m.fest(ox + s.wardX() - .6f, oy, oz + s.wardZ() - .4f, ox + s.wardX() + .6f, oy + 2.4f, oz + s.wardZ() + .4f);
        Einrichtung.koerper(m, s, ox, oy, oz);
        if (s.tief()) einfahrtKoerper(m, s, ox, oy, oz);
        m.addNpcBox(x0 - .2f, zf - .6f, x1 + .2f, z1 + .2f);
        m.fest(x0, top, zf, x1, top + .35f, z1);
        if (s.form != 7) { m.fest(ox - L / 2 + .15f, oy, oz - L / 2, ox - L / 2 + .85f, oy + 1, oz + L / 2); m.fest(ox + L / 2 - .85f, oy, oz - L / 2, ox + L / 2 - .15f, oy + 1, oz + L / 2); m.fest(ox - L / 2, oy, oz + L / 2 - .85f, ox + L / 2, oy + 1, oz + L / 2 - .15f); }
        switch (s.form) {
            case 1 -> { m.fest(cx + 4.4f - (W - 1) / 2, top + .35f, cz - 2 - (D - 4) / 2, cx + 4.4f + (W - 1) / 2, top + 3.75f, cz - 2 + (D - 4) / 2); for (int i = 0; i < 3; i++) m.fest(x1 + 6, oy, zf - 2.2f + i * 5, x1 + 6.4f, oy + 3.7f, zf - 1.8f + i * 5); }
            case 2 -> {
                float fl = 7, vz = oz - L / 2 + 5;
                for (int i = -1; i <= 1; i += 2) { float x = cx + i * (W / 2 + fl / 2 - .2f), g = ox + s.garX() - s.gw / 2; if (i > 0 && x + fl / 2 > g - .3f) x = g - .4f - fl / 2; m.fest(x - fl / 2, oy, vz, x + fl / 2, oy + 5, zf + (Math.abs(x - cx) < W / 2 + fl / 2 - .4f ? 0 : 4)); }
                m.fest(x0, top + .35f, zf, x1, top + 5, z1); m.fest(cx - 6.3f, oy, zf - 7.3f, cx - 2.9f, oy + .6f, zf - 3.9f);
                for (int i = 0; i < 6; i++) { float x = x0 + 1 + i * (W - 2) / 5; if (Math.abs(x - ox - s.doorX()) > 1.2f) m.fest(x - .3f, oy, zf - 2, x + .3f, oy + 3.4f, zf - 1.4f); }
            }
            case 3 -> { turm(m, x1 + 2.4f, oy, z1 - 2, 3.6f, 12.6f); turm(m, x0 - .6f, oy, zf + 2.4f, 2, 8.2f); m.fest(x0, top + .35f, zf, x1, top + 3, z1); for (int i = 0; i < 6; i++) m.fest(cx - (W + 1) / 2 * (1 - i / 6f), top + 3 + i * 1.16f, zf, cx + (W + 1) / 2 * (1 - i / 6f), top + 4.16f + i * 1.16f, z1); }
            case 4 -> { for (int k = 0; k < 2; k++) { float w = W + 1 - k * 2.5f; m.fest(cx - w / 2 + .8f, top + k * 3.5f + .4f, zf + k * 3.2f, cx + w / 2 - .8f, top + k * 3.5f + 3.5f, z1); } m.fest(cx - W / 2, top + 7, zf + 3.4f, cx + W / 2, top + 7.4f, z1); for (int i = 0; i < 4; i++) m.fest(x0 + 1 + i * (W - 2.4f) / 3, oy, zf - 2.8f, x0 + 1.4f + i * (W - 2.4f) / 3, oy + 3.6f, zf - 2.4f); }
            case 5 -> { float r = Math.max(W, D) / 2 + 3.4f, q = r * .72f; m.fest(cx - q, top + .1f, cz - q, cx + q, top + .55f, cz + q); m.fest(cx - q * .72f, top + .5f, cz - q * .72f, cx + q * .72f, top + 3.9f, cz + q * .72f); for (int i = 0; i < 14; i++) { float a = i * MathUtils.PI2 / 14 + .22f, x = cx + MathUtils.sin(a) * (r - .6f), z = cz - MathUtils.cos(a) * (r - .6f); if (Math.abs(x - ox - s.doorX()) > 1.6f || z > cz) m.fest(x - .25f, oy, z - .25f, x + .25f, oy + 3.7f, z + .25f); } }
            case 6 -> {
                turm(m, x0 - 1, oy, zf + .8f, 3, 12.2f); turm(m, x1 + .4f, oy, zf + .8f, 3, 12.2f); turm(m, x0 - 1, oy, z1 - .8f, 3, 12.2f); turm(m, x1 + 1, oy, z1 - .8f, 3, 12.2f);
                m.fest(x0, top + .35f, zf, x1, top + 5.5f, z1);
                float mz = oz - L / 2 + 3, tl = ox + s.doorX() - 2.2f, tr = tl + 4.4f, me = ox + s.garX() - s.gw / 2 - .6f;
                m.fest(ox - L / 2 + 1, oy, mz - .35f, tl, oy + 2.8f, mz + .35f); m.fest(tr, oy, mz - .35f, me, oy + 2.8f, mz + .35f); m.fest(ox + s.doorX() - 8, oy, zf - 9, ox + s.doorX() - 4, oy + .6f, zf - 5);
            }
            case 7 -> {
                for (int i = 0; i < 2; i++) { float x = i == 0 ? x0 - 5.6f : x1 + 5.4f, z = z1 - 5.5f; m.fest(x - 5.2f, oy, z - 4.6f, x + 5.2f, oy + 4.5f, z + 4.6f); m.fest(x - 3.6f, oy + 4.5f, z - 3.2f, x + 3.6f, oy + 8.2f, z + 3.2f); }
                m.fest(cx - 7, top + .35f, cz - 6, cx + 7, top + 4, cz + 6);
                float[] mau = vordermauer(s); float mz = oz - L / 2 + TOR_Z; for (int i = 0; i < mau.length; i += 2) m.fest(ox + mau[i], oy, mz - .25f, ox + mau[i + 1], oy + 1.6f, mz + .25f);
                for (float x : new float[]{s.doorX() - 2, s.doorX() + 2, s.garX() - TOR_B, s.garX() + TOR_B}) m.fest(ox + x - .5f, oy, mz - .5f, ox + x + .5f, oy + 3, mz + .5f);
                float h = oz + L / 2 - 1; m.fest(ox - L / 2 + 1, oy, h - .1f, ox + L / 2 - 1, oy + 1.2f, h + .1f); m.fest(ox - L / 2 + .9f, oy, oz - L / 2 + 17, ox - L / 2 + 1.1f, oy + 1.2f, h);
                for (int i = -1; i <= 1; i += 2) m.fest(cx + i * 9 - .3f, oy, z1 + 4.7f, cx + i * 9 + .3f, oy + 9.6f, z1 + 5.3f);
            }
            default -> { }
        }
    }
    /** Runder Turm als zwei gekreuzte Quader. */
    private static void turm(CityMap m, float x, float y, float z, float r, float h) { float a = r * .92f, c = r * .55f; m.fest(x - a, y, z - c, x + a, y + h, z + c); m.fest(x - c, y, z - a, x + c, y + h, z + a); }

    /** Tor des Falkenhorsts: Abstand vom vorderen Rand und halbe Breite. */
    static final float TOR_Z = 1, TOR_B = 5.2f;
    /** Mauerstücke vorne: von, bis, von, bis. */
    private static float[] vordermauer(Spec s) { float h = s.lot() / 2 - .4f, d = s.doorX(), g = s.garX(); return new float[]{-h, d - 2, d + 2, g - TOR_B, g + TOR_B, h}; }
    /** Ein Torflügel, die Kante innen liegt im Ursprung, er reicht nach +X. */
    static Model torfluegel() {
        Bau b = new Bau(), l = new Bau();
        b.q(0x2a3038, TOR_B / 2, .2f, 0, TOR_B, .22f, .16f); b.q(0xc87a44, TOR_B / 2, 1.95f, 0, TOR_B, .12f, .18f); for (int i = 0; i < 12; i++) b.q(0x3c444e, .22f + i * (TOR_B - .4f) / 11, 1.05f, 0, .14f, 1.7f, .1f); b.q(0x2a3038, .06f, 1.05f, 0, .12f, 1.9f, .18f); l.q(0x40e0ff, TOR_B / 2, 1.1f, 0, TOR_B - .3f, .06f, .13f);
        com.badlogic.gdx.graphics.g3d.utils.ModelBuilder mb = new com.badlogic.gdx.graphics.g3d.utils.ModelBuilder(); mb.begin(); b.teil(mb, "t", Bau.matt()); l.teil(mb, "l", Bau.leuchten(.3f, .8f, .9f)); return mb.end();
    }

    // ---------- Tiefgarage ----------
    static final float TIEFE = 4.8f, HOCH = 3.7f;
    /** Halle unter dem Grundstück, lokale Masse: x0, z0, x1, z1. Je zwei Reihen, dazwischen die Gasse. */
    static float[] halle(Spec s) {
        int n = (s.plaetze + 1) / 2; float L = s.lot(), w = Math.min(L - 1.2f, n * 3.3f + 4.6f + schau(s));
        return new float[]{-w / 2, -L / 2 + 5.6f, w / 2, -L / 2 + 5.6f + 17.6f};
    }
    /** In den grossen Villen ist die Halle rechts länger. Dort steht das Superauto auf einer Drehscheibe. */
    static float schau(Spec s) { return s.form > 0 ? 6.4f : 0; }
    static float[] drehscheibe(Spec s) { float[] h = halle(s); return new float[]{h[2] - 3.2f, (h[1] + h[3]) / 2}; }
    /** Breite eines Stellplatzes in der Halle. */
    static float platzbreite(Spec s) { float[] h = halle(s); return (h[2] - h[0] - 4 - schau(s)) / ((s.plaetze + 1) / 2); }
    /** Platz k in der Halle: x, z, Blickrichtung. */
    static float[] hallenplatz(Spec s, int k) {
        float[] h = halle(s); int n = (s.plaetze + 1) / 2, i = k / 2; float b = platzbreite(s), x = h[0] + 3.8f + (i + .5f) * b;
        return new float[]{x, k % 2 == 0 ? h[3] - 3 : h[1] + 3, k % 2 == 0 ? MathUtils.PI : 0};
    }
    /** Lifttür links in der Halle. */
    static float[] lift(Spec s) { float[] h = halle(s); return new float[]{h[0] + 1, (h[1] + h[3]) / 2}; }
    static Model hallenmodell(Spec s) {
        Bau b = new Bau(), l = new Bau();
        float[] h = halle(s); float w = h[2] - h[0], d = h[3] - h[1], mx = (h[0] + h[2]) / 2, mz = (h[1] + h[3]) / 2;
        int akzent = s.form == 7 ? 0xc87a44 : 0xf0c020, wand = s.form == 7 ? 0x3a424c : 0xd8dade;
        b.q(0x6a6e74, mx, -.1f, mz, w, .2f, d); b.q(0x565a60, mx, .005f, mz, w, .02f, 6.2f);
        b.q(0x8a8e94, mx, HOCH + .1f, mz, w, .2f, d);
        b.q(wand, mx, HOCH / 2, h[1] - .1f, w, HOCH, .2f); b.q(wand, mx, HOCH / 2, h[3] + .1f, w, HOCH, .2f); b.q(wand, h[0] - .1f, HOCH / 2, mz, .2f, HOCH, d); b.q(wand, h[2] + .1f, HOCH / 2, mz, .2f, HOCH, d);
        b.q(akzent, mx, 1.1f, h[1] + .01f, w, .25f, .03f); b.q(akzent, mx, 1.1f, h[3] - .01f, w, .25f, .03f); b.q(akzent, h[2] - .01f, 1.1f, mz, .03f, .25f, d);
        int n = (s.plaetze + 1) / 2; float br = platzbreite(s);
        if (s.form > 0) { // Drehscheibe mit Lichtring und Scheinwerfern
            float[] t = drehscheibe(s); b.rohr(0x2a2e34, t[0], 0, t[1], 3, .1f, 2.9f, 32); l.rohr(0x40e0ff, t[0], .1f, t[1], 2.8f, .12f, 2.8f, 32); b.rohr(0x3c4148, t[0], .11f, t[1], 2.65f, .15f, 2.65f, 32);
            b.q(0x15181c, h[2] - .05f, 1.75f, t[1], .1f, 2.9f, 7.4f); for (int i = 0; i < 4; i++) l.q(i % 2 == 0 ? 0x40e0ff : 0xe8f8ff, h[2] - .12f, .7f + i * .7f, t[1], .04f, .06f, 6.6f - i * .9f);
            for (int i = -1; i <= 1; i += 2) for (int k = -1; k <= 1; k += 2) { b.q(0x202428, t[0] + i * 1.6f, HOCH - .2f, t[1] + k * 1.8f, .3f, .35f, .3f); l.q(0xffffff, t[0] + i * 1.6f, HOCH - .4f, t[1] + k * 1.8f, .22f, .04f, .22f); }
        }
        for (int k = 0; k < s.plaetze; k++) {
            float[] p = hallenplatz(s, k);
            for (int i = -1; i <= 1; i += 2) b.q(0xf4f4f0, p[0] + i * br / 2, .015f, p[1], .1f, .02f, 5.4f);
            int zehn = (k + 1) / 5, eins = (k + 1) % 5; float z = p[1] + (k % 2 == 0 ? -2.3f : 2.3f);
            for (int i = 0; i < zehn; i++) b.q(akzent, p[0] - .7f + i * .4f, .02f, z, .28f, .02f, .6f);
            for (int i = 0; i < eins; i++) b.q(0xf4f4f0, p[0] + .1f + i * .22f, .02f, z, .1f, .02f, .6f);
            if (k % 2 == 0) for (int i = 0; i < 2; i++) { float t = i * 6.4f; l.q(0xfff8e8, p[0], HOCH - .06f, h[1] + 5.6f + t, br * .7f, .06f, .3f); }
        }
        for (int i = 0; i <= n; i += 3) for (int k = -1; k <= 1; k += 2) { float x = h[0] + 3.8f + i * br; b.q(0xb8bcc2, x, HOCH / 2, mz + k * 3.4f, .5f, HOCH, .5f); b.q(akzent, x, .6f, mz + k * 3.4f, .53f, .3f, .53f); }
        // Lift und Werkbank
        b.q(0x9aa2ac, h[0], 1.35f, mz, .1f, 2.7f, 2.6f); b.q(0xc8d0d8, h[0] + .04f, 1.2f, mz - .5f, .06f, 2.3f, .95f); b.q(0xc8d0d8, h[0] + .04f, 1.2f, mz + .5f, .06f, 2.3f, .95f); l.q(0x40e080, h[0] + .07f, 1.3f, mz + 1.15f, .04f, .2f, .12f); l.q(0xffffff, h[0] + .07f, 2.52f, mz, .04f, .22f, 1);
        b.q(0x7a4a28, h[0] + 1.6f, .9f, h[3] - .5f, 2.4f, .1f, .8f); b.q(0xc02a28, h[0] + 1, .45f, h[3] - .5f, 1, .9f, .7f); b.q(0x2a2c30, h[0] + 2.4f, .45f, h[3] - .5f, .7f, .9f, .7f); b.q(0x50545a, h[0] + 1.6f, 1.9f, h[3] - .06f, 2.4f, 1.2f, .06f); for (int i = 0; i < 5; i++) b.q(0xd8dce0, h[0] + .7f + i * .45f, 1.9f, h[3] - .12f, .08f, .7f, .06f);
        b.q(0x202226, h[0] + 1.4f, .35f, h[1] + .8f, .9f, .7f, .9f); b.q(0x202226, h[0] + 2.4f, .35f, h[1] + .8f, .9f, .7f, .9f); b.q(0x303338, h[0] + 1.9f, 1.05f, h[1] + .8f, .9f, .7f, .9f);
        com.badlogic.gdx.graphics.g3d.utils.ModelBuilder mb = new com.badlogic.gdx.graphics.g3d.utils.ModelBuilder();
        mb.begin(); b.teil(mb, "halle", Bau.matt()); l.teil(mb, "licht", Bau.leuchten(.9f, .9f, .85f));
        return mb.end();
    }
}
