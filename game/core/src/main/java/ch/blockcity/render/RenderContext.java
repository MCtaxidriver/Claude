package ch.blockcity.render;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.Vector3;

/** Wird an GameSystem.render3d übergeben, damit Module eigene 3D-Objekte zeichnen können. */
public class RenderContext {
    public PerspectiveCamera cam;
    public ModelBatch batch;
    public Environment env;
    /** Licht in Innenräumen, unabhängig von Tageszeit und Wetter. */
    public Environment envInnen;
    public float viewDistance = 380f;
    private final Vector3 tmp = new Vector3();

    /** Zeichnet die Instanz, falls sie in Sichtweite und im Sichtfeld liegt. */
    public void draw(ModelInstance inst, Vector3 pos, float radius) {
        if (pos.dst2(cam.position) > viewDistance * viewDistance) return;
        if (!cam.frustum.sphereInFrustum(pos, radius)) return;
        batch.render(inst, env);
    }
}
