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
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/**
 * Sammelt Boxen und erzeugt daraus EINEN Node mit je einem MeshPart pro Material
 * (statt eines Nodes pro Box): spart Draw Calls. Nur beim Modellbau benutzen.
 */
public final class ShellBuilder {
    private static final class Spec { Material m; float x, y, z, w, h, d; /** Acht Ecken eines schrägen Körpers, unten vier, oben vier. */ float[] p; /** Seiten einer Scheibe um die Querachse, 0 = keine. */ int n; }

    private final Array<Spec> specs = new Array<>();
    private final Array<Material> mats = new Array<>();

    public ShellBuilder box(Material m, float cx, float cy, float cz, float w, float h, float d) {
        Spec s = new Spec();
        s.m = m; s.x = cx; s.y = cy; s.z = cz; s.w = w; s.h = h; s.d = d;
        specs.add(s);
        if (!mats.contains(m, true)) mats.add(m);
        return this;
    }

    private Spec neu(Material m) { Spec s = new Spec(); s.m = m; specs.add(s); if (!mats.contains(m, true)) mats.add(m); return s; }

    /** Körper mit acht freien Ecken: unten hinten links, hinten rechts, vorn rechts, vorn links, dann oben gleich. */
    public ShellBuilder form(Material m, float... p) { neu(m).p = p; return this; }

    /** Quader, der oben schmaler ist: seite, vorn und hinten sagen, wie weit die Oberkante zurückweicht. */
    public ShellBuilder stumpf(Material m, float cx, float y0, float cz, float w, float h, float d, float seite, float vorn, float hinten) {
        float x0 = cx - w / 2, x1 = cx + w / 2, z0 = cz - d / 2, z1 = cz + d / 2, y1 = y0 + h;
        return form(m, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, x0 + seite, y1, z0 + hinten, x1 - seite, y1, z0 + hinten, x1 - seite, y1, z1 - vorn, x0 + seite, y1, z1 - vorn);
    }

    /** Schräger Balken von unten nach oben, auf beiden Seiten gespiegelt. */
    public void balken(Material m, float xa, float ya, float za, float xb, float yb, float zb, float w, float d) {
        float a = w / 2, c = d / 2;
        for (int s = -1; s <= 1; s += 2) form(m, s * xa - a, ya, za - c, s * xa + a, ya, za - c, s * xa + a, ya, za + c, s * xa - a, ya, za + c, s * xb - a, yb, zb - c, s * xb + a, yb, zb - c, s * xb + a, yb, zb + c, s * xb - a, yb, zb + c);
    }

    /** Scheibe mit n Seiten um die Querachse, von x bis x + breit. */
    public ShellBuilder scheibe(Material m, float x, float y, float z, float r, float breit, int n) { Spec s = neu(m); s.x = x; s.y = y; s.z = z; s.w = breit; s.h = r; s.n = n; return this; }

    private static final Vector3[] E = new Vector3[8]; static { for (int i = 0; i < 8; i++) E[i] = new Vector3(); }
    private static final Vector3 mitte = new Vector3(), u = new Vector3(), v = new Vector3(), nor = new Vector3();
    private static void viereck(MeshPartBuilder b, Vector3 a, Vector3 c, Vector3 d, Vector3 e) {
        nor.set(d).sub(a).crs(v.set(e).sub(c)); if (nor.len2() < 1e-9f) return; nor.nor(); u.set(a).add(c).add(d).add(e).scl(.25f).sub(mitte);
        if (nor.dot(u) < 0) { nor.scl(-1); b.rect(a, e, d, c, nor); } else b.rect(a, c, d, e, nor);
    }
    private static void male(MeshPartBuilder b, Spec s) {
        if (s.p != null) {
            mitte.setZero(); for (int i = 0; i < 8; i++) mitte.add(E[i].set(s.p[i * 3], s.p[i * 3 + 1], s.p[i * 3 + 2])); mitte.scl(.125f);
            viereck(b, E[0], E[1], E[2], E[3]); viereck(b, E[4], E[5], E[6], E[7]); viereck(b, E[0], E[1], E[5], E[4]); viereck(b, E[1], E[2], E[6], E[5]); viereck(b, E[2], E[3], E[7], E[6]); viereck(b, E[3], E[0], E[4], E[7]);
        } else if (s.n > 0) {
            float x1 = s.x + s.w; mitte.set((s.x + x1) / 2, s.y, s.z); float a0 = MathUtils.PI / s.n;
            for (int i = 0; i < s.n; i++) { float a = a0 + i * MathUtils.PI2 / s.n, c = a + MathUtils.PI2 / s.n, y0 = s.y + MathUtils.cos(a) * s.h, z0 = s.z + MathUtils.sin(a) * s.h, y1 = s.y + MathUtils.cos(c) * s.h, z1 = s.z + MathUtils.sin(c) * s.h; viereck(b, E[0].set(s.x, y0, z0), E[1].set(x1, y0, z0), E[2].set(x1, y1, z1), E[3].set(s.x, y1, z1)); }
            // Deckel als Streifen von Vierecken
            for (int k = 0; k < 2; k++) { float x = k == 0 ? s.x : x1; for (int i = 0; i < (s.n - 2) / 2; i++) { int[] q = {i, i + 1, s.n - 2 - i, s.n - 1 - i}; for (int j = 0; j < 4; j++) { float a = a0 + q[j] * MathUtils.PI2 / s.n; E[j].set(x, s.y + MathUtils.cos(a) * s.h, s.z + MathUtils.sin(a) * s.h); } viereck(b, E[0], E[1], E[2], E[3]); } }
        } else BoxShapeBuilder.build(b, s.x, s.y, s.z, s.w, s.h, s.d);
    }

    /** Ich fasse beide Seiten im selben Materialdurchlauf zusammen. */
    public void paar(Material m,float x,float y,float z,float w,float h,float d) {
        box(m,-x,y,z,w,h,d);
        box(m,x,y,z,w,h,d);
    }

    private static boolean separate(Material m) {
        String id = m.id;
        return id.equals("paint") || id.equals("glass") || id.equals("light") || id.equals("tail") || id.equals("sign");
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
                if (s.m == m) male(b, s);
            }
        }
        if (!anyTrim) return knoten;
        MeshPartBuilder b = mb.part(nodeId + "_trim", GL20.GL_TRIANGLES, Models.ATTR | VertexAttributes.Usage.ColorPacked,
                new Material("trim", ColorAttribute.createDiffuse(Color.WHITE)));
        for (int j = 0; j < specs.size; j++) {
            Spec s = specs.get(j);
            if (separate(s.m)) continue;
            b.setColor(((ColorAttribute) s.m.get(ColorAttribute.Diffuse)).color);
            male(b, s);
        }
        return knoten;
    }
}
