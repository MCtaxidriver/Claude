package ch.blockcity.vehicles;

import ch.blockcity.render.Models;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;

/**
 * Sammelt Boxen und erzeugt daraus EINEN Node mit je einem MeshPart pro Material
 * (statt eines Nodes pro Box): spart Draw Calls. Nur beim Modellbau benutzen.
 */
public final class ShellBuilder {
    private static final class Spec { Material m; float x, y, z, w, h, d; }

    private final Array<Spec> specs = new Array<>();
    private final Array<Material> mats = new Array<>();

    public ShellBuilder box(Material m, float cx, float cy, float cz, float w, float h, float d) {
        Spec s = new Spec();
        s.m = m; s.x = cx; s.y = cy; s.z = cz; s.w = w; s.h = h; s.d = d;
        specs.add(s);
        if (!mats.contains(m, true)) mats.add(m);
        return this;
    }

    /** Grosse, klare Klötze: aufrechte Teile sind ein Quader, nur flache Sportwagen bekommen eine Stufe. */
    public static int stufen(float h, float weit) { return weit < .3f || h < .3f ? 1 : 2; }

    /** Klotz, der nach oben in Stufen schmaler wird: seite, vorn und hinten sagen, wie weit die Oberkante zurückweicht. */
    public ShellBuilder stumpf(Material m, float cx, float y0, float cz, float w, float h, float d, float seite, float vorn, float hinten) {
        int n = stufen(h, Math.max(Math.abs(vorn), Math.abs(hinten))); float s = h / n;
        for (int i = 0; i < n; i++) { float t = (i + .5f) / n, z0 = cz - d / 2 + hinten * t, z1 = cz + d / 2 - vorn * t; box(m, cx, y0 + s * (i + .5f), (z0 + z1) / 2, w - 2 * seite * t, s, z1 - z0); }
        return this;
    }

    /** Pfosten von unten nach oben in den gleichen Stufen, auf beiden Seiten. */
    public void balken(Material m, float xa, float ya, float za, float xb, float yb, float zb, float w, float d) {
        int n = stufen(yb - ya, Math.abs(zb - za)); float s = (yb - ya) / n; for (int i = 0; i < n; i++) { float t = (i + .5f) / n; paar(m, xa + (xb - xa) * t, ya + s * (i + .5f), za + (zb - za) * t, w, s, d); }
    }

    /** Rad aus Klötzen: drei Quader übereinander ergeben ein Rund mit Stufen. Von x bis x + breit. */
    public ShellBuilder scheibe(Material m, float x, float y, float z, float r, float breit) { float c = x + breit / 2; box(m, c, y, z, breit, r * 2, r * 1.1f); box(m, c, y, z, breit, r * 1.1f, r * 2); return box(m, c, y, z, breit, r * 1.62f, r * 1.62f); }

    /** Rumpf aus Klötzen entlang der Längsachse. Jeder Abschnitt: z von, z bis, Breite, Höhe, Mitte y. */
    public ShellBuilder rumpf(Material m, float[]... teil) { for (float[] r : teil) box(m, 0, r[4], (r[0] + r[1]) / 2, r[2], r[3], Math.abs(r[1] - r[0])); return this; }
    /** Flügel aus Klötzen, die nach aussen schmaler werden, auf beiden Seiten: x von, x bis, y, z Mitte, Tiefe, Dicke. */
    public ShellBuilder fluegel(Material m, float[]... teil) { for (float[] r : teil) paar(m, (r[0] + r[1]) / 2, r[2], r[3], r[1] - r[0], r[5], r[4]); return this; }

    /** Wie scheibe, aber die Achse zeigt nach vorn: Triebwerke und Motoren. Von z bis z + lang. */
    public ShellBuilder scheibeZ(Material m, float x, float y, float z, float r, float lang) { float c = z + lang / 2; box(m, x, y, c, r * 2, r * 1.1f, lang); box(m, x, y, c, r * 1.1f, r * 2, lang); return box(m, x, y, c, r * 1.62f, r * 1.62f, lang); }

    /** Ich fasse beide Seiten im selben Materialdurchlauf zusammen. */
    public void paar(Material m,float x,float y,float z,float w,float h,float d) {
        box(m,-x,y,z,w,h,d);
        box(m,x,y,z,w,h,d);
    }

    private static boolean separate(Material m) {
        String id = m.id;
        return id.equals("paint") || id.equals("glass") || id.equals("light") || id.equals("tail") || id.equals("sign") || id.equals("white");
    }

    /**
     * Erzeugt den Node (mb.begin() muss bereits aufgerufen sein). Lack und die animierten Leuchtmaterialien bleiben eigene Parts,
     * alle uebrigen Materialien werden mit Vertexfarben zu EINEM Part "trim" verschmolzen.
     */
    public com.badlogic.gdx.graphics.g3d.model.Node build(ModelBuilder mb, String nodeId) {
        com.badlogic.gdx.graphics.g3d.model.Node knoten = mb.node(); knoten.id = nodeId;
        boolean anyTrim = false;
        for (int i = 0; i < mats.size; i++) {
            Material m = mats.get(i);
            if (!separate(m)) { anyTrim = true; continue; }
            MeshPartBuilder b = mb.part(nodeId + "_" + m.id, GL20.GL_TRIANGLES, Models.ATTR, m);
            for (int j = 0; j < specs.size; j++) {
                Spec s = specs.get(j);
                if (s.m == m) BoxShapeBuilder.build(b, s.x, s.y, s.z, s.w, s.h, s.d);
            }
        }
        if (!anyTrim) return knoten;
        MeshPartBuilder b = mb.part(nodeId + "_trim", GL20.GL_TRIANGLES, Models.ATTR | VertexAttributes.Usage.ColorPacked,
                new Material("trim", ColorAttribute.createDiffuse(Color.WHITE)));
        for (int j = 0; j < specs.size; j++) {
            Spec s = specs.get(j);
            if (separate(s.m)) continue;
            b.setColor(((ColorAttribute) s.m.get(ColorAttribute.Diffuse)).color);
            BoxShapeBuilder.build(b, s.x, s.y, s.z, s.w, s.h, s.d);
        }
        return knoten;
    }
}
