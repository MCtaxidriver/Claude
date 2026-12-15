package ch.blockcity.render;

import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.g3d.Renderable;
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute;
import com.badlogic.gdx.graphics.g3d.utils.RenderableSorter;
import com.badlogic.gdx.math.Vector3;
import java.util.Comparator;

/** Sortiert opake Teile nach Shader (weniger Programmwechsel), dann vorn nach hinten; Transparentes zuletzt hinten nach vorn. */
public class ShaderSorter implements RenderableSorter, Comparator<Renderable> {
    private Camera camera;
    private final Vector3 t1 = new Vector3(), t2 = new Vector3();

    @Override
    public void sort(Camera camera, com.badlogic.gdx.utils.Array<Renderable> renderables) {
        this.camera = camera;
        renderables.sort(this);
    }

    private float dist(Renderable r, Vector3 t) {
        r.worldTransform.getTranslation(t);
        if (r.meshPart.center != null) t.add(r.meshPart.center);
        return camera.position.dst2(t);
    }

    @Override
    public int compare(Renderable a, Renderable b) {
        boolean ba = a.material.has(BlendingAttribute.Type) && ((BlendingAttribute) a.material.get(BlendingAttribute.Type)).blended;
        boolean bb = b.material.has(BlendingAttribute.Type) && ((BlendingAttribute) b.material.get(BlendingAttribute.Type)).blended;
        if (ba != bb) return ba ? 1 : -1;
        if (!ba) {
            int ha = System.identityHashCode(a.shader), hb = System.identityHashCode(b.shader);
            if (ha != hb) return ha < hb ? -1 : 1;
        }
        float da = dist(a, t1), db = dist(b, t2);
        int c = da < db ? -1 : da > db ? 1 : 0;
        return ba ? -c : c;
    }
}
