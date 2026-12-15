package ch.blockcity.aircraft;

import ch.blockcity.GameWorld;
import ch.blockcity.combat.WeaponSystem;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Vehicle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Gemeinsame Basis für Flugzeuge und Helikopter: Darstellung, Absturz, Wrack, HUD-Werte. */
public abstract class Aircraft extends Vehicle {
    public GameWorld world;
    /** Abstand Schwerpunkt -> Radunterkante. */
    public float gearH = 1.5f;
    /** Seitlicher Abstand beim Aussteigen. */
    public float exitSide = 3f;
    public float throttle;
    public boolean grounded = true;
    public boolean stalled;
    /** Höhe über Grund (Radunterkante). */
    public float altAgl;
    /** Nase hoch = positiv (Bogenmass), Rechtsneigung = positiv. */
    public float pitch, roll;
    public float wreckAge;
    public boolean engineOn;
    protected Node propNode, rotorNode, tailNode;
    protected float spinA, spinB;
    private boolean burnt;

    protected Aircraft() {
        health = maxHealth = 120f;
        price = 80000;
    }

    protected void initModel(GameWorld w, String modelName) {
        this.world = w;
        instance = new ModelInstance(w.models.get(modelName));
        propNode = instance.getNode("prop");
        rotorNode = instance.getNode("rotor");
        tailNode = instance.getNode("tailrotor");
    }

    @Override public boolean isAircraft() { return true; }
    @Override public boolean isAircraftAirborne() { return !grounded && altAgl > 2f && !exploded; }

    /** Radunterkante über dem Boden an (x, z). */
    protected float groundAt(float x, float z) {
        return world.groundHeight(x, z, pos.y - gearH);
    }

    @Override
    public Vector3 exitPosition(Vector3 out) {
        float rx = MathUtils.cos(yaw), rz = -MathUtils.sin(yaw);
        float x = pos.x + rx * exitSide, z = pos.z + rz * exitSide;
        float g = world == null ? 0 : world.groundHeight(x, z, pos.y - gearH);
        return out.set(x, Math.max(0f, g), z);
    }

    @Override
    protected void onDeath(Actor source) { crash(source); }

    /** Absturz: Explosion, Wrack, Pilot wird verletzt (Player.update wirft ihn danach raus). */
    public void crash(Actor source) {
        if (exploded) return;
        exploded = true; dead = true; health = 0; throttle = 0; stalled = false;
        speed *= 0.3f;
        burn();
        GameWorld w = world;
        if (w == null) return;
        if (driver != null) driver.damage(driver == w.player ? 35f : 1000f, source);
        WeaponSystem.spawnExplosion(w, pos, 10f, 25f, null);
        w.camera.shake(0.8f);
    }

    private void burn() {
        if (burnt || instance == null) return;
        burnt = true;
        Color c = new Color(0.08f, 0.08f, 0.09f, 1);
        String[] ids = {"paint", "trim", "skin"};
        for (String id : ids) {
            com.badlogic.gdx.graphics.g3d.Material m = instance.getMaterial(id);
            if (m != null) m.set(ColorAttribute.createDiffuse(c));
        }
    }

    /** Wrack: fällt zu Boden, verschwindet nach 40 s. Gibt true zurück, wenn das Fahrzeug ein Wrack ist. */
    protected boolean wreckStep(float dt) {
        if (!exploded) return false;
        wreckAge += dt;
        speed = 0;
        if (!grounded) {
            vel.y -= 22f * dt;
            pos.y += vel.y * dt;
            float g = groundAt(pos.x, pos.z);
            if (pos.y - gearH <= g) { pos.y = g + gearH; vel.y = 0; grounded = true; }
        }
        if (wreckAge > 40f) removed = true;
        return true;
    }

    public float kmh() { return speed * 3.6f; }

    /** Pro Frame: Positions-Transform + drehende Teile. */
    @Override
    public void syncInstance() {
        if (instance == null) return;
        instance.transform.setToTranslation(pos).rotate(Vector3.Y, yaw * MathUtils.radiansToDegrees);
        if (pitch != 0) instance.transform.rotate(Vector3.X, -pitch * MathUtils.radiansToDegrees);
        if (roll != 0) instance.transform.rotate(Vector3.Z, roll * MathUtils.radiansToDegrees);
        if (propNode != null) propNode.rotation.set(Vector3.Z, spinA * MathUtils.radiansToDegrees);
        if (rotorNode != null) rotorNode.rotation.set(Vector3.Y, spinA * MathUtils.radiansToDegrees);
        if (tailNode != null) tailNode.rotation.set(Vector3.X, spinB * MathUtils.radiansToDegrees);
        instance.calculateTransforms();
    }
}
