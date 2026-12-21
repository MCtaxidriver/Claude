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

    /** Ich fasse beide Seiten im selben Materialdurchlauf zusammen. */
    public void paar(Material m,float x,float y,float z,float w,float h,float d) {
        box(m,-x,y,z,w,h,d);
        box(m,x,y,z,w,h,d);
    }

    private static boolean separate(Material m) {
        String id = m.id;
        return id.equals("paint") || id.equals("light") || id.equals("tail") || id.equals("sign");
    }

    /**
     * Erzeugt den Node (mb.begin() muss bereits aufgerufen sein). Lack und die animierten Leuchtmaterialien bleiben eigene Parts,
     * alle uebrigen Materialien werden mit Vertexfarben zu EINEM Part "trim" verschmolzen.
     */
    public void build(ModelBuilder mb, String nodeId) {
        mb.node().id = nodeId;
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
        if (!anyTrim) return;
        MeshPartBuilder b = mb.part(nodeId + "_trim", GL20.GL_TRIANGLES, Models.ATTR | VertexAttributes.Usage.ColorPacked,
                new Material("trim", ColorAttribute.createDiffuse(Color.WHITE)));
        for (int j = 0; j < specs.size; j++) {
            Spec s = specs.get(j);
            if (separate(s.m)) continue;
            b.setColor(((ColorAttribute) s.m.get(ColorAttribute.Diffuse)).color);
            BoxShapeBuilder.build(b, s.x, s.y, s.z, s.w, s.h, s.d);
        }
    }
}
