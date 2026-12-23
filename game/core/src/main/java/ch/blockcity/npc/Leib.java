package ch.blockcity.npc;

import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.Renderable;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.graphics.g3d.model.NodePart;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Pool;

/**
 * Körper aus einem Netz mit Knochen (Leute und Hunde). Ich rechne die Knochen selber der Reihe nach aus,
 * statt wie libGDX jeden Ast mit eigenen Iteratoren abzulaufen. Das spart pro Bild einige Hundert kleine Objekte.
 */
public final class Leib extends ModelInstance {
    /** Eltern stehen immer vor ihren Kindern. */
    private Node[] knochen;
    private Matrix4[] ruhe;
    public Node koerper;
    public NodePart teil;

    public Leib(Model m) {
        super(m);
        koerper = getNode("koerper");
        teil = koerper.parts.first();
        int n = teil.invBoneBindTransforms.size;
        knochen = new Node[n]; ruhe = new Matrix4[n];
        for (int i = 0; i < n; i++) { knochen[i] = teil.invBoneBindTransforms.keys[i]; ruhe[i] = teil.invBoneBindTransforms.values[i]; }
        calculateTransforms();
    }

    /** Wie ModelInstance.calculateTransforms für Modelle ohne Knochen, aber ohne für jeden Ast ein Iterator-Objekt anzulegen. */
    public static void rechne(ModelInstance m) { for (int i = 0; i < m.nodes.size; i++) rechne(m.nodes.get(i)); }
    private static void rechne(Node n) {
        n.calculateLocalTransform(); n.calculateWorldTransform();
        for (int i = 0, k = n.getChildCount(); i < k; i++) rechne(n.getChild(i));
    }

    @Override
    public void calculateTransforms() {
        if (knochen == null) { super.calculateTransforms(); return; } // während der Grundklasse baut
        for (int i = 0; i < knochen.length; i++) {
            knochen[i].calculateLocalTransform();
            knochen[i].calculateWorldTransform();
            teil.bones[i].set(knochen[i].globalTransform).mul(ruhe[i]);
        }
    }

    @Override
    public void getRenderables(Array<Renderable> liste, Pool<Renderable> vorrat) {
        liste.add(getRenderable(vorrat.obtain(), koerper, teil));
    }
}
