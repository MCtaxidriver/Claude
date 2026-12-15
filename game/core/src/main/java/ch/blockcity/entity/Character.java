package ch.blockcity.entity;

import ch.blockcity.GameWorld;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Menschliche Figur (Spieler, Fussgänger, Polizist). Kümmert sich um Laufen, Schwerkraft, Kollision, Animation. */
public class Character extends Actor {
    public float walkPhase;
    public boolean onGround = true;
    /** Liegt am Boden (umgefahren/tot). */
    public float knockdownTimer;
    /** Vereinfachtes Fern-Modell (3 statt 7 Teile), wird vom WorldRenderer lazy erzeugt. */
    public ModelInstance lod;
    public Vehicle vehicle; // in welchem Fahrzeug die Figur sitzt (null = zu Fuss)
    private final Vector3 tmp = new Vector3();

    public Character() { radius = 0.35f; }

    public void initModel(GameWorld world, Color shirt, Color pants, Color skin) {
        instance = new ModelInstance(world.models.get("human"));
        setColors(shirt, pants, skin);
    }

    public void setColors(Color shirt, Color pants, Color skin) {
        if (instance == null) return;
        lod = null;
        if (shirt != null) instance.getMaterial("shirt").set(ColorAttribute.createDiffuse(shirt));
        if (pants != null) instance.getMaterial("pants").set(ColorAttribute.createDiffuse(pants));
        if (skin != null) instance.getMaterial("skin").set(ColorAttribute.createDiffuse(skin));
    }

    /**
     * Bewegt die Figur mit Wunschgeschwindigkeit (wx, wz) in m/s, inkl. Schwerkraft und Gebäudekollision.
     */
    public void moveWithVelocity(GameWorld world, float wx, float wz, float dt) {
        float accel = onGround ? 12f : 3f;
        vel.x = MathUtils.lerp(vel.x, wx, Math.min(1f, accel * dt));
        vel.z = MathUtils.lerp(vel.z, wz, Math.min(1f, accel * dt));
        vel.y -= 25f * dt;
        pos.mulAdd(vel, dt);
        float ground = world.groundHeight(pos.x, pos.z, pos.y);
        if (pos.y <= ground) { pos.y = ground; vel.y = 0; onGround = true; } else onGround = pos.y - ground < 0.05f;
        world.city.resolveCircle(pos, radius, null);
        float sp = (float) Math.sqrt(vel.x * vel.x + vel.z * vel.z);
        if (sp > 0.3f) {
            float targetYaw = MathUtils.atan2(vel.x, vel.z);
            yaw = lerpAngle(yaw, targetYaw, Math.min(1f, 12f * dt));
            walkPhase += sp * dt * 2.2f;
        } else {
            walkPhase = MathUtils.lerp(walkPhase, MathUtils.round(walkPhase / MathUtils.PI) * MathUtils.PI, Math.min(1, 10 * dt));
        }
    }

    public static float lerpAngle(float a, float b, float t) {
        float d = b - a;
        while (d > MathUtils.PI) d -= MathUtils.PI2;
        while (d < -MathUtils.PI) d += MathUtils.PI2;
        return a + d * t;
    }

    @Override
    public void syncInstance() {
        if (instance == null) return;
        instance.transform.setToTranslation(pos).rotate(Vector3.Y, yaw * MathUtils.radiansToDegrees);
        if (dead || knockdownTimer > 0) {
            // flach hinlegen
            instance.transform.translate(0, 0.2f, 0).rotate(Vector3.X, -90f);
        }
        float s = MathUtils.sin(walkPhase) * 40f;
        rot(instance.getNode("legL"), s);
        rot(instance.getNode("legR"), -s);
        rot(instance.getNode("armL"), -s * 0.8f);
        rot(instance.getNode("armR"), aimingPose() ? -85f : s * 0.8f);
        instance.calculateTransforms();
    }

    /** Überschreiben, damit der rechte Arm beim Zielen nach vorne zeigt. */
    protected boolean aimingPose() { return false; }

    private static void rot(Node n, float deg) {
        if (n != null) n.rotation.set(Vector3.X, deg);
    }
}
