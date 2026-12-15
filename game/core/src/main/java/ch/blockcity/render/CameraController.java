package ch.blockcity.render;

import ch.blockcity.GameWorld;
import ch.blockcity.entity.Vehicle;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Third-Person-Kamera. yaw = Blickrichtung (gleiche Konvention wie Actor.yaw). */
public class CameraController {
    public final PerspectiveCamera cam;
    public float yaw, pitch = 0.32f;
    public float distance = 6f, height = 2.2f;
    /** Zeit seit letzter manueller Drehung (für automatisches Ausrichten im Auto). */
    private float sinceLook = 10f;
    private final Vector3 target = new Vector3(), desired = new Vector3(), dir = new Vector3();

    public CameraController() {
        cam = new PerspectiveCamera(67, 1280, 720);
        cam.near = 0.3f;
        cam.far = 420f;
    }

    public void resize(int w, int h) {
        cam.viewportWidth = w; cam.viewportHeight = h;
        cam.update();
    }

    public void snapTo(GameWorld w) {
        yaw = w.player.yaw;
        update(w, 10f);
    }

    public void update(GameWorld w, float dt) {
        float sens = 0.005f;
        if (w.controls.lookDX != 0 || w.controls.lookDY != 0) sinceLook = 0; else sinceLook += dt;
        yaw -= w.controls.lookDX * sens;
        pitch = MathUtils.clamp(pitch + w.controls.lookDY * sens, -0.2f, 1.2f);

        Vehicle v = w.player.vehicle;
        float dist = distance, h = height;
        if (v != null) {
            target.set(v.pos).add(0, 1.5f, 0);
            dist = v.cameraDistance(); h = v.cameraHeight();
            // Im Fahrzeug automatisch hinter das Auto schwenken
            if (sinceLook > 1.2f && Math.abs(v.speed) > 2f) {
                yaw = ch.blockcity.entity.Character.lerpAngle(yaw, v.yaw, Math.min(1f, 2.5f * dt));
            }
        } else {
            target.set(w.player.pos).add(0, 1.6f, 0);
        }
        float cp = MathUtils.cos(pitch), sp = MathUtils.sin(pitch);
        dir.set(-MathUtils.sin(yaw) * cp, sp, -MathUtils.cos(yaw) * cp); // vom Ziel zur Kamera
        float hitDist = w.city.raycast(target, dir, dist + h * 0.5f);
        float d = Math.max(1.2f, Math.min(dist + h * 0.5f, hitDist - 0.4f));
        desired.set(target).mulAdd(dir, d);
        if (desired.y < 0.4f) desired.y = 0.4f;
        float k = dt >= 1f ? 1f : Math.min(1f, 18f * dt);
        cam.position.lerp(desired, k);
        cam.direction.set(target).sub(cam.position).nor();
        cam.up.set(Vector3.Y);
        cam.update();
    }
}
