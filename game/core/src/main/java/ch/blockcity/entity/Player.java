package ch.blockcity.entity;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.input.Controls;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Die Spielfigur. Laufen relativ zur Kamera, Ein-/Aussteigen, Tod und Respawn. */
public class Player extends Character {
    public float walkSpeed = 4.5f, runSpeed = 8.5f;
    public float respawnTimer;
    /** Wird vom Waffensystem gesetzt, wenn gerade gezielt/geschossen wird. */
    public boolean aiming;
    public float armor; // 0..100
    /** Von Systemen jeden Frame gesetzt, wenn E gerade für etwas anderes gebraucht wird (Shop, Missionsmarker). */
    public boolean actionClaimed;
    /** Schwimmt gerade (Wasserzelle, zu Fuss). */
    public boolean swimming;
    public float swimTime;
    private boolean swimWarned;
    private final Vector3 tmp = new Vector3();

    public Player(GameWorld world) {
        initModel(world, new Color(0.9f, 0.9f, 0.95f, 1), new Color(0.15f, 0.25f, 0.55f, 1), null);
        instance.getMaterial("hair").set(com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute.createDiffuse(new Color(0.1f, 0.07f, 0.05f, 1)));
        maxHealth = health = 100;
    }

    @Override
    protected boolean aimingPose() { return aiming; }

    @Override
    public void damage(float amount, Actor source) {
        if (dead) return;
        if (armor > 0) {
            float absorbed = Math.min(armor, amount * 0.7f);
            armor -= absorbed;
            amount -= absorbed;
        }
        super.damage(amount, source);
    }

    @Override
    protected void onDeath(Actor source) {
        respawnTimer = 4f;
        if (ch.blockcity.debug.TestScenario.instance != null) { System.out.println("[SCN] PLAYER DIED at " + pos + " source=" + (source == null ? "null" : source.getClass().getSimpleName()) + " veh=" + vehicle); new Throwable().printStackTrace(System.out); } // [DEBUG]
    }

    public void update(GameWorld world, Controls c, float dt) {
        boolean claimed = actionClaimed;
        actionClaimed = false;
        if (dead) {
            if (vehicle != null) exitVehicle(world);
            respawnTimer -= dt;
            vel.setZero();
            if (respawnTimer <= 0) world.respawnPlayer();
            return;
        }
        if (vehicle != null) {
            swimPose = false;
            vehicle.updateDriven(world, c, dt);
            pos.set(vehicle.pos);
            yaw = vehicle.yaw;
            if (c.actionPressed && Math.abs(vehicle.speed) < 8f && !vehicle.isAircraftAirborne()) exitVehicle(world);
            if (vehicle != null && vehicle.dead) exitVehicle(world);
            return;
        }
        if (c.actionPressed && !claimed) {
            Vehicle v = world.nearestVehicle(pos, 4.5f);
            if (v != null && !v.dead) { enterVehicle(world, v); return; }
        }
        // Laufen relativ zur Kamera
        float mx = c.moveX, my = c.moveY;
        float len = (float) Math.sqrt(mx * mx + my * my);
        if (len > 1) { mx /= len; my /= len; len = 1; }
        boolean run = c.sprint || len > 0.85f;
        swimming = world.city.tileAt(pos.x, pos.z) == CityMap.WATER && pos.y < 0.5f;
        swimPose = swimming;
        float speed = (run ? runSpeed : walkSpeed) * len * (swimming ? 0.38f : 1f);
        float cy = world.camera.yaw;
        // Kamera schaut in Richtung (sin(cy), cos(cy)); rechts davon ist (-cos(cy), sin(cy))
        float fx = MathUtils.sin(cy), fz = MathUtils.cos(cy);
        float rx = -fz, rz = fx;
        float wx = 0, wz = 0;
        if (len > 0.05f) {
            float dx = fx * my + rx * mx, dz = fz * my + rz * mx;
            float dl = (float) Math.sqrt(dx * dx + dz * dz);
            wx = dx / dl * speed; wz = dz / dl * speed;
        }
        if (c.jump && onGround) { vel.y = 7.5f; onGround = false; }
        moveWithVelocity(world, wx, wz, dt);
        if (aiming) yaw = cy; // beim Zielen in Blickrichtung drehen
        // Im Wasser: schwimmen (langsam), erst nach ~30 s Erschöpfung gibt es Schaden
        if (swimming) {
            swimTime += dt;
            if (swimTime > 22f && !swimWarned) { swimWarned = true; world.toast("Deine Kräfte lassen nach! Schwimm ans Ufer!", 3f); }
            if (swimTime > 30f) damage(8f * dt, null);
        } else { swimTime = Math.max(0f, swimTime - 4f * dt); if (swimTime < 5f) swimWarned = false; }
    }

    public void enterVehicle(GameWorld world, Vehicle v) {
        if (v.driver != null && v.driver != this) {
            // Fahrer rauswerfen (Carjacking)
            Character d = v.driver;
            d.vehicle = null;
            v.exitPosition(d.pos);
            d.knockdownTimer = 1.5f;
            world.onCarjack(v, d);
        }
        vehicle = v;
        v.driver = this;
        world.onPlayerEnteredVehicle(v);
    }

    public void exitVehicle(GameWorld world) {
        if (vehicle == null) return;
        Vehicle v = vehicle;
        v.exitPosition(tmp);
        v.driver = null;
        vehicle = null;
        pos.set(tmp.x, tmp.y, tmp.z);
        world.city.resolveCircle(pos, radius, null);
        vel.setZero();
    }

    @Override
    public void syncInstance() {
        if (swimming && vehicle == null) { // tief im Wasser: Körper abgesenkt, leichtes Wippen
            float oy = pos.y;
            pos.y -= 0.85f - 0.04f * MathUtils.sin(swimTime * 3f);
            super.syncInstance();
            pos.y = oy;
            return;
        }
        super.syncInstance();
    }
}
