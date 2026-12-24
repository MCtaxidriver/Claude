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
    private final FloatArray d = new FloatArray(4096);
    private float farbe = Color.WHITE.toFloatBits();
    private float dx, dy, dz, sin = 0, cos = 1;

    public Bau farbe(int rgb) { farbe = Color.toFloatBits((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, 1); return this; }
    /** Folgende Teile verschieben und um die Hochachse drehen. */
    public Bau ort(float x, float y, float z, float grad) { dx = x; dy = y; dz = z; sin = MathUtils.sinDeg(grad); cos = MathUtils.cosDeg(grad); return this; }
    public Bau ort() { return ort(0, 0, 0, 0); }

    private void ecke(float x, float y, float z, float nx, float ny, float nz) {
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

    /** Quader um die Mitte (x, y, z). */
    public Bau q(int rgb, float x, float y, float z, float sx, float sy, float sz) {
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

    public static Material matt() { return new Material(ColorAttribute.createDiffuse(Color.WHITE)); }
    public static Material glas(float a) { Material m = matt(); m.set(new BlendingAttribute(true, a)); return m; }
    public static Material leuchten(float r, float g, float b) { Material m = matt(); m.set(ColorAttribute.createEmissive(r, g, b, 1)); return m; }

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
