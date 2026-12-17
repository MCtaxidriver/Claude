package ch.blockcity.render;

import ch.blockcity.GameWorld;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.ui.Settings;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/**
 * Third-Person-Kamera. yaw = Blickrichtung (gleiche Konvention wie Actor.yaw).
 * Extras: {@link #shake(float)} (Explosionen, Treffer), FOV-Kick bei hoher Geschwindigkeit,
 * Orbit-Modus für den Titelbildschirm ({@link #orbit}).
 */
public class CameraController {
    public final PerspectiveCamera cam;
    public float yaw, pitch = 0.32f;
    public float distance = 6f, height = 2.2f;
    /** Basis-Sichtfeld in Grad (FOV-Kick wird addiert). */
    public float baseFov = 67f;
    /** Zusätzliches FOV, das Module pro Frame setzen können (z.B. Zielen = negativ). Wird jeden Frame auf 0 zurückgesetzt. */
    public float fovOffset;
    /** Vom Waffensystem pro Frame gesetzt: Über-die-Schulter-Kamera (zielen). */
    public boolean shoulderWanted;
    private float shoulder;

    /** Orbit-Modus (Titelbildschirm): Kamera kreist langsam um orbitCenter. */
    public boolean orbit;
    public final Vector3 orbitCenter = new Vector3();
    public float orbitAngle, orbitRadius = 70f, orbitHeight = 45f, orbitSpeed = 0.05f;

    /** Zeit seit letzter manueller Drehung (für automatisches Ausrichten im Auto). */
    private float sinceLook = 10f;
    private float trauma, shakeTime, fovKick;
    private final Vector3 target = new Vector3(), desired = new Vector3(), dir = new Vector3(), smoothTarget = new Vector3();
    private boolean hasSmooth;

    // [MINIGAMES] Kamera-Override (Basketball/Bowling): feste Kamera statt Verfolgerkamera
    public boolean override;
    public final Vector3 overridePos = new Vector3(), overrideLook = new Vector3();
    public float overrideFov = 60f;

    public CameraController() {
        cam = new PerspectiveCamera(67, 1280, 720);
        cam.near = 0.3f;
        cam.far = 420f;
    }

    public void resize(int w, int h) {
        cam.viewportWidth = w; cam.viewportHeight = h;
        cam.update();
    }

    /**
     * Kamera wackeln lassen. intensity 0..1 (0.2 = leichter Treffer, 0.6 = Explosion in der Nähe, 1 = sehr stark).
     * Mehrere Aufrufe addieren sich (max. 1).
     */
    public void shake(float intensity) {
        trauma = Math.min(1f, trauma + Math.max(0f, intensity));
    }

    /** Explosion bei pos: Wackeln abhängig von der Distanz zur Kamera. */
    public void shakeAt(Vector3 pos, float intensity, float radius) {
        float d = pos.dst(cam.position);
        if (d < radius) shake(intensity * (1f - d / radius));
    }

    public void snapTo(GameWorld w) {
        yaw = w.player.yaw;
        hasSmooth = false;
        update(w, 10f);
    }

    public void update(GameWorld w, float dt) {
        if (orbit) { updateOrbit(dt); return; }
        if (override) { // [MINIGAMES]
            cam.position.set(overridePos);
            cam.direction.set(overrideLook).sub(overridePos).nor();
            cam.up.set(Vector3.Y);
            cam.fieldOfView = overrideFov;
            hasSmooth = false;
            cam.update();
            return;
        }
        float sens = 0.005f * Settings.sensitivity;
        if (w.controls.lookDX != 0 || w.controls.lookDY != 0) sinceLook = 0; else sinceLook += dt;
        yaw -= w.controls.lookDX * sens;
        float dy = w.controls.lookDY * sens * (Settings.invertLook ? -1f : 1f);
        pitch = MathUtils.clamp(pitch + dy, -0.2f, 1.2f);

        Vehicle v = w.player.vehicle;
        float dist = distance, h = height;
        float speedKick = 0f;
        if (v != null) {
            target.set(v.pos).add(0, 1.5f, 0);
            dist = v.cameraDistance(); h = v.cameraHeight();
            // Im Fahrzeug automatisch hinter das Auto schwenken
            if (sinceLook > 1.2f && (Math.abs(v.speed) > 2f || v.isAircraft())) {
                yaw = ch.blockcity.entity.Character.lerpAngle(yaw, v.yaw, Math.min(1f, 2.5f * dt));
            }
            float sp = Math.abs(v.speed);
            if (sp > 14f) speedKick = Math.min(14f, (sp - 14f) * 0.45f);
            // bei hoher Geschwindigkeit etwas weiter weg
            dist += Math.min(2.5f, sp * 0.05f);
        } else {
            target.set(w.player.pos).add(0, 1.6f, 0);
            dist = MathUtils.lerp(dist, 3.1f, shoulder); h = MathUtils.lerp(h, 1.3f, shoulder);
        }
        // Ziel leicht glätten (gegen Ruckeln bei Stufen/Kollisionen), aber nicht seitlich schwammig
        if (!hasSmooth || dt >= 1f || smoothTarget.dst2(target) > 100f) { smoothTarget.set(target); hasSmooth = true; }
        else {
            float ky = Math.min(1f, 12f * dt), kxz = Math.min(1f, 30f * dt);
            smoothTarget.x += (target.x - smoothTarget.x) * kxz;
            smoothTarget.z += (target.z - smoothTarget.z) * kxz;
            smoothTarget.y += (target.y - smoothTarget.y) * ky;
        }
        target.set(smoothTarget);
        shoulder += ((shoulderWanted && v == null ? 1f : 0f) - shoulder) * Math.min(1f, 7f * Math.min(dt, 0.1f));
        shoulderWanted = false;
        if (shoulder > 0.005f) { target.x += MathUtils.cos(yaw) * 0.85f * shoulder; target.z -= MathUtils.sin(yaw) * 0.85f * shoulder; } // Kamera über der Waffenschulter (Waffe bleibt sichtbar)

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

        // FOV-Kick (geglättet)
        fovKick += (speedKick - fovKick) * Math.min(1f, 3f * Math.min(dt, 0.1f));
        cam.fieldOfView = baseFov + fovKick + fovOffset;
        fovOffset = 0f;

        applyShake(Math.min(dt, 0.1f));
        cam.update();
    }

    private void applyShake(float dt) {
        if (trauma <= 0.001f) { trauma = 0; return; }
        shakeTime += dt;
        float s = trauma * trauma;
        float t = shakeTime * 28f;
        float ox = (MathUtils.sin(t * 1.3f) + MathUtils.sin(t * 2.9f + 1.7f) * 0.5f) * 0.25f * s;
        float oy = (MathUtils.sin(t * 1.7f + 0.5f) + MathUtils.sin(t * 3.3f + 0.3f) * 0.5f) * 0.25f * s;
        float roll = MathUtils.sin(t * 1.1f + 2.1f) * 0.05f * s;
        // seitlich zur Blickrichtung verschieben
        float rx = cam.direction.z, rz = -cam.direction.x;
        float rl = (float) Math.sqrt(rx * rx + rz * rz);
        if (rl > 1e-4f) { rx /= rl; rz /= rl; }
        cam.position.add(rx * ox, oy, rz * ox);
        cam.up.set(Vector3.Y).mulAdd(dir.set(rx, 0, rz), roll).nor();
        trauma = Math.max(0f, trauma - dt * 1.4f);
    }

    private void updateOrbit(float dt) {
        orbitAngle += orbitSpeed * Math.min(dt, 0.1f);
        float x = orbitCenter.x + MathUtils.sin(orbitAngle) * orbitRadius;
        float z = orbitCenter.z + MathUtils.cos(orbitAngle) * orbitRadius;
        cam.position.set(x, orbitCenter.y + orbitHeight, z);
        cam.direction.set(orbitCenter).sub(cam.position).nor();
        cam.up.set(Vector3.Y);
        cam.fieldOfView = baseFov;
        hasSmooth = false;
        cam.update();
    }
}
