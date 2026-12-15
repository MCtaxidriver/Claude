package ch.blockcity.activities;

import ch.blockcity.GameWorld;
import ch.blockcity.render.RenderContext;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.IntMap;

/** Zeichnet farbige Klötze (Einheitsbox, Unterkante bei y). Eine ModelInstance pro Farbe, keine Allokation pro Frame. */
final class Boxes {
    private final IntMap<ModelInstance> map = new IntMap<>();
    private final Vector3 c = new Vector3();
    private final Color col = new Color();

    private ModelInstance inst(GameWorld w, int rgba, boolean glow) {
        int key = rgba ^ (glow ? 0x5A5A5A5A : 0);
        ModelInstance mi = map.get(key);
        if (mi == null) {
            mi = new ModelInstance(w.models.get("box"));
            Color.rgba8888ToColor(col, rgba);
            mi.getMaterial("color").set(ColorAttribute.createDiffuse(col));
            if (glow) mi.getMaterial("color").set(ColorAttribute.createEmissive(col.r * 0.8f, col.g * 0.8f, col.b * 0.8f, 1f));
            map.put(key, mi);
        }
        return mi;
    }

    void draw(RenderContext ctx, GameWorld w, int rgba, boolean glow, float x, float y, float z,
              float sx, float sy, float sz, float yawDeg) {
        ModelInstance mi = inst(w, rgba, glow);
        mi.transform.setToTranslation(x, y, z).rotate(Vector3.Y, yawDeg).scale(sx, sy, sz);
        c.set(x, y + sy * 0.5f, z);
        ctx.draw(mi, c, Math.max(Math.max(sx, sz), sy) * 0.9f + 0.3f);
    }

    static int rgba(float r, float g, float b) { return Color.rgba8888(r, g, b, 1f); }
}
