package ch.blockcity.weltraum;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.FloatArray;

/** Sammelt Dreiecke mit Farbe und flachem Licht und macht daraus Modelle. */
public final class Bau {
    private static final int WERTE = 7, PAKET = 60000;
    private FloatArray d = new FloatArray(4096);
    private final FloatArray wand = d, hell = new FloatArray(), dunkel = new FloatArray(), lampen = new FloatArray(); private int[] scheiben;
    private float farbe = Color.WHITE.toFloatBits();
    private float dx, dy, dz, sin = 0, cos = 1;

    private float alpha = 1;
    public Bau farbe(int rgb) { farbe = Color.toFloatBits((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, alpha); return this; }
    /** Alpha der folgenden Teile. Was es bedeutet, entscheidet der Shader. */
    public Bau alpha(float a) { alpha = a; return this; }
    /** Rohe Ecken zu je sieben Zahlen: Ort, Richtung, Farbe. */
    public float[] werte() { return d.items; }
    public int ecken() { return d.size / WERTE; }
    public Bau leeren() { d.clear(); lage = null; alpha = 1; return this; }
    private final com.badlogic.gdx.math.Matrix4 stab = new com.badlogic.gdx.math.Matrix4(), lage2 = new com.badlogic.gdx.math.Matrix4(); private final com.badlogic.gdx.math.Vector3 sx = new com.badlogic.gdx.math.Vector3(), sy = new com.badlogic.gdx.math.Vector3(), sz = new com.badlogic.gdx.math.Vector3();
    /** Vierkantstab von a nach b, w breit und h hoch. */
    public Bau balken(int rgb, float ax, float ay, float az, float bx, float by, float bz, float w, float h) {
        sz.set(bx - ax, by - ay, bz - az); float l = sz.len(); if (l < 1e-5f) return this; sz.scl(1 / l); sx.set(0, 1, 0).crs(sz); if (sx.len2() < 1e-4f) sx.set(1, 0, 0); sx.nor(); sy.set(sz).crs(sx).nor();
        stab.idt(); float[] t = stab.val; t[0] = sx.x; t[1] = sx.y; t[2] = sx.z; t[4] = sy.x; t[5] = sy.y; t[6] = sy.z; t[8] = sz.x; t[9] = sz.y; t[10] = sz.z; t[12] = (ax + bx) / 2; t[13] = (ay + by) / 2; t[14] = (az + bz) / 2; com.badlogic.gdx.math.Matrix4 alt = lage; if (alt != null) stab.mulLeft(alt); lage = stab; q(rgb, 0, 0, 0, w, h, l); lage = alt; return this;
    }
    /** Folgende Teile verschieben und um die Hochachse drehen. */
    public Bau ort(float x, float y, float z, float grad) { dx = x; dy = y; dz = z; sin = MathUtils.sinDeg(grad); cos = MathUtils.cosDeg(grad); return this; }
    public Bau ort() { return ort(0, 0, 0, 0); }

    private com.badlogic.gdx.math.Matrix4 lage; private final com.badlogic.gdx.math.Vector3 h = new com.badlogic.gdx.math.Vector3();
    /** Folgende Teile frei im Raum drehen, null hört damit auf. */
    public Bau lage(com.badlogic.gdx.math.Matrix4 m) { lage = m; return this; }
    private void ecke(float x, float y, float z, float nx, float ny, float nz) {
        if (lage != null) { h.set(x, y, z).mul(lage); x = h.x; y = h.y; z = h.z; h.set(nx, ny, nz).rot(lage).nor(); nx = h.x; ny = h.y; nz = h.z; }
        d.add(x * cos + z * sin + dx, y + dy, -x * sin + z * cos + dz);
        d.add(nx * cos + nz * sin, ny, -nx * sin + nz * cos);
        d.add(farbe);
    }

    /** Dreieck gegen den Uhrzeigersinn. */
    public Bau dreieck(float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz) {
        float ux = bx - ax, uy = by - ay, uz = bz - az, vx = cx - ax, vy = cy - ay, vz = cz - az;
        float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx, l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (l < 1e-9f) return this;
        nx /= l; ny /= l; nz /= l;
        ecke(ax, ay, az, nx, ny, nz); ecke(bx, by, bz, nx, ny, nz); ecke(cx, cy, cz, nx, ny, nz);
        return this;
    }
    public Bau viereck(float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float ex, float ey, float ez) {
        return dreieck(ax, ay, az, bx, by, bz, cx, cy, cz).dreieck(ax, ay, az, cx, cy, cz, ex, ey, ez);
    }

    /** Quader in diesen Farben sind Fensterscheiben: Sie spiegeln wie in der Stadt und nachts brennt hinter zwei von drei Licht. Danach mit haus() abschliessen. */
    public Bau scheiben(int... farben) { scheiben = farben; return this; }
    /** Quader um die Mitte (x, y, z). */
    public Bau q(int rgb, float x, float y, float z, float sx, float sy, float sz) {
        if (scheiben != null) for (int f : scheiben) if (f == rgb) { int[] merk = scheiben; scheiben = null; boolean an = MathUtils.sin(x * 12.9f + y * 78.2f + z * 37.7f) * 43758.5f % 1 > -.3f; d = an ? hell : dunkel; q(an ? 0xffffff : 0x1c2638, x, y, z, sx, sy, sz); d = wand; scheiben = merk; return this; }
        farbe(rgb);
        float a = x - sx / 2, b = x + sx / 2, c = y - sy / 2, e = y + sy / 2, f = z - sz / 2, g = z + sz / 2;
        viereck(a, c, g, b, c, g, b, e, g, a, e, g); viereck(b, c, f, a, c, f, a, e, f, b, e, f);
        viereck(b, c, g, b, c, f, b, e, f, b, e, g); viereck(a, c, f, a, c, g, a, e, g, a, e, f);
        viereck(a, e, g, b, e, g, b, e, f, a, e, f); return viereck(a, c, f, b, c, f, b, c, g, a, c, g);
    }

    /** Stehender Kegelstumpf mit Boden und Deckel. */
    public Bau rohr(int rgb, float x, float y0, float z, float r0, float y1, float r1, int ecken) {
        farbe(rgb);
        for (int i = 0; i < ecken; i++) {
            float a = MathUtils.PI2 * i / ecken, b = MathUtils.PI2 * (i + 1) / ecken;
            float ax = MathUtils.sin(a), az = MathUtils.cos(a), bx = MathUtils.sin(b), bz = MathUtils.cos(b);
            viereck(x + ax * r0, y0, z + az * r0, x + bx * r0, y0, z + bz * r0, x + bx * r1, y1, z + bz * r1, x + ax * r1, y1, z + az * r1);
            if (r1 > 0) dreieck(x, y1, z, x + ax * r1, y1, z + az * r1, x + bx * r1, y1, z + bz * r1);
            if (r0 > 0) dreieck(x, y0, z, x + bx * r0, y0, z + bz * r0, x + ax * r0, y0, z + az * r0);
        }
        return this;
    }

    /** Flache runde Scheibe an einer Wand, quer heisst: Die Wand schaut nach x. */
    public Bau rohrX(int rgb, float x, float y, float z, float r, float dick, boolean quer) { farbe(rgb); int n = 14; float t = (quer ? x : z) > 0 ? -dick : dick; for (int i = 0; i < n; i++) { float a = MathUtils.PI2 * i / n, b = MathUtils.PI2 * (i + 1) / n, ax = MathUtils.cos(a) * r, ay = MathUtils.sin(a) * r, bx = MathUtils.cos(b) * r, by = MathUtils.sin(b) * r; if (t < 0) { float h = ax; ax = bx; bx = h; h = ay; ay = by; by = h; } if (quer) dreieck(x + t, y, z, x + t, y + by, z + bx, x + t, y + ay, z + ax); else dreieck(x, y, z + t, x + ax, y + ay, z + t, x + bx, y + by, z + t); } return this; }

    public interface Farbwahl { int bei(float nx, float ny, float nz); }
    /** Kugel oder Kuppel (von, bis: Anteil der Höhe von -1 bis 1). */
    public Bau kugel(Farbwahl f, float x, float y, float z, float r, float hoch, int laenge, int breite, float von) {
        for (int j = 0; j < breite; j++) {
            float p0 = MathUtils.PI * (j / (float) breite - .5f), p1 = MathUtils.PI * ((j + 1) / (float) breite - .5f);
            if (MathUtils.sin(p1) <= von + .001f) continue;
            float y0 = MathUtils.sin(p0), y1 = MathUtils.sin(p1), c0 = MathUtils.cos(p0), c1 = MathUtils.cos(p1);
            for (int i = 0; i < laenge; i++) {
                float a = MathUtils.PI2 * i / laenge, b = MathUtils.PI2 * (i + 1) / laenge, m = (a + b) / 2, cm = MathUtils.cos((p0 + p1) / 2);
                float sa = MathUtils.sin(a), ca = MathUtils.cos(a), sb = MathUtils.sin(b), cb = MathUtils.cos(b);
                farbe(f.bei(MathUtils.sin(m) * cm, MathUtils.sin((p0 + p1) / 2), MathUtils.cos(m) * cm));
                viereck(x + sa * c0 * r, y + y0 * r * hoch, z + ca * c0 * r, x + sb * c0 * r, y + y0 * r * hoch, z + cb * c0 * r,
                        x + sb * c1 * r, y + y1 * r * hoch, z + cb * c1 * r, x + sa * c1 * r, y + y1 * r * hoch, z + ca * c1 * r);
            }
        }
        return this;
    }

    /** Kantiger Brocken. */
    public Bau brocken(int rgb, float x, float y, float z, float r, java.util.Random zufall) {
        float[] v = new float[24];
        for (int i = 0; i < 8; i++) {
            v[i * 3] = x + ((i & 1) == 0 ? -1 : 1) * r * (.55f + zufall.nextFloat() * .5f);
            v[i * 3 + 1] = y + ((i & 2) == 0 ? -1 : 1) * r * (.45f + zufall.nextFloat() * .5f);
            v[i * 3 + 2] = z + ((i & 4) == 0 ? -1 : 1) * r * (.55f + zufall.nextFloat() * .5f);
        }
        farbe(rgb);
        for (int[] s : new int[][]{{4, 5, 7, 6}, {1, 0, 2, 3}, {5, 1, 3, 7}, {0, 4, 6, 2}, {6, 7, 3, 2}, {0, 1, 5, 4}})
            viereck(v[s[0] * 3], v[s[0] * 3 + 1], v[s[0] * 3 + 2], v[s[1] * 3], v[s[1] * 3 + 1], v[s[1] * 3 + 2], v[s[2] * 3], v[s[2] * 3 + 1], v[s[2] * 3 + 2], v[s[3] * 3], v[s[3] * 3 + 1], v[s[3] * 3 + 2]);
        return this;
    }

    public static int heller(int rgb, float k) { return Math.min(255, (int) ((rgb >> 16 & 255) * k)) << 16 | Math.min(255, (int) ((rgb >> 8 & 255) * k)) << 8 | Math.min(255, (int) ((rgb & 255) * k)); }

    public boolean leer() { return d.size == 0; }

    /** Gebautes: dieselbe Körnung wie die Häuser der Stadt, damit nichts daneben glatt aussieht. */
    public static Material matt() { return ch.blockcity.render.Glanz.koernig(glatt()); }
    /** Blech, Stoff, Haut und Kleinkram ohne Körnung. */
    public static Material glatt() { return new Material(ColorAttribute.createDiffuse(Color.WHITE)); }
    public static Material glas(float a) { Material m = glatt(); m.set(new BlendingAttribute(true, a)); return m; }
    public static Material leuchten(float r, float g, float b) { Material m = glatt(); m.set(ColorAttribute.createEmissive(r, g, b, 1)); return m; }

    /** Leuchtet nur in der Nacht, genau wie die Köpfe der Strassenlaternen. */
    public Bau lampe(float x, float y, float z, float sx, float sy, float sz) { d = lampen; int[] m = scheiben; scheiben = null; q(0xfff2bf, x, y, z, sx, sy, sz); scheiben = m; d = wand; return this; }
    /** Fertiges Haus: Wände mit Körnung, Nässe und Schnee, dazu die Scheiben im selben Material wie die Fenster der Stadt. */
    public com.badlogic.gdx.graphics.g3d.ModelInstance haus() {
        ModelBuilder mb = new ModelBuilder(); mb.begin(); teil(mb, "fest", ch.blockcity.render.Glanz.koernig(glatt()));
        d = hell; if (!leer()) teil(mb, "hell", glatt()); d = dunkel; if (!leer()) teil(mb, "dunkel", glatt()); d = lampen; if (!leer()) teil(mb, "lampe", glatt()); d = wand;
        com.badlogic.gdx.graphics.g3d.ModelInstance i = new com.badlogic.gdx.graphics.g3d.ModelInstance(mb.end());
        for (var n : i.nodes) for (var p : n.parts) if (p.meshPart.id.startsWith("fest")) ch.blockcity.render.Glanz.draussen(p.material); else p.material.id = p.meshPart.id.startsWith("hell") ? "stadtfenster" : p.meshPart.id.startsWith("lampe") ? "stadtlampe" : "stadtglas";
        return ch.blockcity.render.Glanz.stadtscheiben(i);
    }
    public Model modell(Material m) {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        teil(mb, "fest", m);
        return mb.end();
    }
    /** Hängt die gesammelten Dreiecke als Teile an und leert den Sammler. */
    public void teil(ModelBuilder mb, String name, Material m) {
        int n = d.size / WERTE;
        for (int ab = 0; ab < n; ab += PAKET) {
            int k = Math.min(PAKET, n - ab);
            Mesh mesh = new Mesh(true, k, 0, new VertexAttributes(new VertexAttribute(Usage.Position, 3, "a_position"),
                    new VertexAttribute(Usage.Normal, 3, "a_normal"), VertexAttribute.ColorPacked()));
            mesh.setVertices(d.items, ab * WERTE, k * WERTE);
            mb.part(name + ab, mesh, GL20.GL_TRIANGLES, 0, k, m);
        }
        d.clear();
    }
}
