package ch.blockcity.boats;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Player;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.input.Controls;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/**
 * Boot (Schnellboot, Jetski, Fischerboot). Schwimmt auf Wasserhöhe (-0.6), wippt, gleitet bei hohem Tempo mit
 * angehobenem Bug und bewegt sich nur auf WATER-Zellen (Ufer/Stege sind fest).
 */
public class Boat extends Vehicle {
    public static final int SPEED = 0, JET = 1, FISH = 2, YACHT = 3;
    /** Darstellungsgrösse (Yacht = vergrössertes Schnellboot). */
    public float visScale = 1f;
    public static final float WATER_Y = -0.6f;

    public final int kind;
    public GameWorld world;
    public float maxSpeed, accel, turnRate, leanK;
    /** Querrutschen (m/s, positiv = links). */
    public float slip;
    /** 0..1: Gleitfahrt (Bug oben). */
    public float plane;
    public float wreckAge;
    /** Rest-Akkumulator für das Kielwasser (vom BoatSystem benutzt). */
    public float wakeAcc;
    /** Nur für Debug-Szenarien (Autopilot). */
    public float debugThrottle, debugSteer;
    private float seed, pitchUp, rollVis, latAcc, steerIn, sink;
    private final Node[] smoke = new Node[3], flame = new Node[2];
    private final Vector3 tmpV = new Vector3();

    public Boat(int kind, GameWorld w) {
        this.kind = kind;
        this.world = w;
        seed = MathUtils.random(0f, 100f);
        String model;
        switch (kind) {
            case JET:
                model = BoatModels.JET; displayName = "Aare Jetski"; price = 9000; maxSpeed = 19f; accel = 11f; turnRate = 2.5f;
                length = 2.6f; width = 1.0f; maxHealth = 300; leanK = 0.014f;
                riderY = -0.3f; riderZ = -0.5f; riderLegDeg = -55f; riderArmDeg = -60f; break;
            case FISH:
                model = BoatModels.FISH; displayName = "Fischerboot Möwe"; price = 16000; maxSpeed = 21f; accel = 6f; turnRate = 1.3f;
                length = 5.0f; width = 2.0f; maxHealth = 550; leanK = 0.004f; break;
            case YACHT:
                model = BoatModels.SPEED; displayName = "Yacht Seestern"; price = 150000; maxSpeed = 33f; accel = 10f; turnRate = 1.2f;
                length = 10f; width = 3.5f; maxHealth = 1200; leanK = 0.004f; visScale = 1.65f; break;
            default:
                model = BoatModels.SPEED; displayName = "Föhn Wellenreiter"; price = 38000; maxSpeed = 30f; accel = 9f; turnRate = 1.5f;
                length = 6.2f; width = 2.2f; maxHealth = 450; leanK = 0.007f;
                riderY = -0.2f; riderZ = -0.95f; riderLegDeg = -90f; riderArmDeg = -40f; break;
        }
        health = maxHealth;
        radius = Math.max(1.0f, length * 0.3f);
        instance = new ModelInstance(w.models.get(model));
        for (int i = 0; i < 3; i++) { smoke[i] = instance.getNode("smoke" + i); if (smoke[i] != null) smoke[i].scale.set(0.001f, 0.001f, 0.001f); }
        for (int i = 0; i < 2; i++) { flame[i] = instance.getNode("flame" + i); if (flame[i] != null) flame[i].scale.set(0.001f, 0.001f, 0.001f); }
    }

    /** Erzeugt ein Boot, trägt es in world.vehicles ein und färbt es zufällig. */
    public static Boat create(GameWorld w, int kind, float x, float z, float yaw) {
        BoatModels.registerAll(w.models);
        Boat b = new Boat(kind, w);
        float[][] pal = {{0.9f, 0.15f, 0.1f}, {0.1f, 0.4f, 0.9f}, {0.95f, 0.75f, 0.1f}, {0.1f, 0.65f, 0.4f}, {0.15f, 0.15f, 0.2f}};
        float[] c = pal[w.rnd.nextInt(pal.length)];
        b.instance.getMaterial("paint").set(ColorAttribute.createDiffuse(new Color(c[0], c[1], c[2], 1f)));
        b.pos.set(x, WATER_Y, z);
        b.yaw = yaw;
        w.vehicles.add(b);
        return b;
    }

    @Override public boolean showsRider() { return kind != FISH && kind != YACHT; }
    @Override public float cameraDistance() { return 7f + length * 0.45f; }
    @Override public float cameraHeight() { return 2.8f + length * 0.12f; }

    // ---------------- Fahren ----------------

    @Override
    public void updateDriven(GameWorld w, Controls c, float dt) {
        world = w;
        drive(c.moveY != 0 ? c.moveY : debugThrottle, c.moveX != 0 ? c.moveX : debugSteer, c.brake, dt);
    }

    @Override
    public void updateIdle(GameWorld w, float dt) {
        world = w;
        if (exploded) { wreckAge += dt; sink = Math.min(3f, sink + dt * 0.35f); if (wreckAge > 14f) removed = true; }
        drive(0, 0, false, dt);
    }

    public void drive(float throttle, float steer, boolean brake, float dt) {
        if (dt <= 0) return;
        if (exploded || dead) { throttle = 0; steer = 0; brake = false; }
        float fx = forwardX(), fz = forwardZ(), lx = fz, lz = -fx;
        if (throttle > 0.05f) {
            if (speed < maxSpeed) speed += accel * dt * throttle * (1f - 0.5f * Math.max(0, speed) / maxSpeed);
        } else if (throttle < -0.05f) {
            if (speed > 0.5f) speed += 12f * dt * throttle; else speed += accel * 0.4f * dt * throttle;
        } else speed *= Math.max(0, 1f - 0.4f * dt);
        speed -= speed * 0.06f * dt;
        if (brake) speed *= Math.max(0, 1f - 2.4f * dt);
        speed = Math.max(speed, -maxSpeed * 0.25f);
        float vx = fx * speed + lx * slip, vz = fz * speed + lz * slip;
        float sp = Math.abs(speed);
        float rate = -steer * turnRate * MathUtils.clamp(sp / 3f, 0f, 1f) * (1f - 0.35f * sp / maxSpeed) * Math.signum(speed);
        yaw += rate * dt;
        fx = forwardX(); fz = forwardZ(); lx = fz; lz = -fx;
        speed = vx * fx + vz * fz;
        slip = vx * lx + vz * lz;
        float cut = 6f * dt;
        slip -= MathUtils.clamp(slip, -cut, cut);
        latAcc = sp * rate;
        steerIn = steer;
        integrate(dt);
        animate(dt);
    }

    private boolean waterOk(float x, float z) {
        float lim = CityMap.WORLD_SIZE - 20f;
        if (x < 20f || z < 20f || x > lim || z > lim) return false;
        float fx = forwardX(), fz = forwardZ(), hl = length * 0.45f, hw = width * 0.5f;
        CityMap m = world.city;
        return wet(m.tileAt(x, z))
                && wet(m.tileAt(x + fx * hl, z + fz * hl))
                && wet(m.tileAt(x - fx * hl, z - fz * hl))
                && wet(m.tileAt(x + fz * hw, z - fx * hw))
                && wet(m.tileAt(x - fz * hw, z + fx * hw));
    }

    /** Wasser oder Bruecke (Boote fahren unter Bruecken durch). */
    private static boolean wet(byte t) { return t == CityMap.WATER || t == CityMap.BRIDGE; }

    private void integrate(float dt) {
        float fx = forwardX(), fz = forwardZ();
        float vx = fx * speed + fz * slip, vz = fz * speed - fx * slip;
        vel.set(vx, 0, vz);
        float nx = pos.x + vx * dt, nz = pos.z + vz * dt;
        if (!waterOk(pos.x, pos.z) || waterOk(nx, nz)) { pos.x = nx; pos.z = nz; return; }
        boolean okX = waterOk(nx, pos.z), okZ = waterOk(pos.x, nz);
        float impact = Math.abs(speed);
        if (okX) { pos.x = nx; speed *= 0.93f; }
        else if (okZ) { pos.z = nz; speed *= 0.93f; }
        else { speed *= -0.25f; slip *= 0.3f; }
        if (impact > 9f && !(okX || okZ)) damage((impact - 9f) * 2.5f, null);
    }

    private void animate(float dt) {
        float ph = seed + world.time;
        float sp = Math.abs(speed);
        plane = MathUtils.clamp((sp - 0.4f * maxSpeed) / (0.25f * maxSpeed), 0f, 1f);
        float rel = MathUtils.clamp(sp / (0.55f * maxSpeed), 0f, 1f);
        float hump = MathUtils.sin(rel * MathUtils.PI);
        float pt = 0.03f * MathUtils.sin(ph * 1.3f) + (kind == FISH ? 0.03f : 0.11f) * hump + 0.05f * plane * (kind == FISH ? 0f : 1f);
        float rt = -latAcc * leanK + 0.025f * MathUtils.sin(ph * 1.1f + 1.7f);
        float k = Math.min(1f, 5f * dt);
        pitchUp += (pt - pitchUp) * k;
        rollVis += (rt - rollVis) * k;
        if (!exploded) {
            float wave = 0.06f * MathUtils.sin(ph * 1.6f) + 0.03f * MathUtils.sin(ph * 2.7f + 1f);
            pos.y = WATER_Y + wave * (1f - 0.7f * plane) + 0.1f * plane;
        } else pos.y = WATER_Y - sink;
    }

    // ---------------- Schaden ----------------

    @Override
    protected void onDeath(Actor source) {
        exploded = true;
        dead = true;
        health = 0;
        speed *= 0.3f;
        Character d = driver;
        if (d != null) d.damage(d instanceof Player ? 35f : 1000f, source);
    }

    // ---------------- Aussteigen ----------------

    @Override
    public Vector3 exitPosition(Vector3 out) {
        CityMap m = world != null ? world.city : null;
        if (m != null) {
            // Steg/Ufer in der Nähe: dort hin aussteigen
            for (int i = 0; i < 8; i++) {
                float a = i * MathUtils.PI2 / 8f + yaw;
                float d = width * 0.5f + 2.2f;
                float x = pos.x + MathUtils.sin(a) * d, z = pos.z + MathUtils.cos(a) * d;
                byte t = m.tileAt(x, z);
                if (t != CityMap.WATER && t != CityMap.BUILDING && t != CityMap.TREE) return out.set(x, world.groundHeight(x, z, 0f), z);
            }
        }
        float rx = MathUtils.cos(yaw), rz = -MathUtils.sin(yaw);
        return out.set(pos.x + rx * (width * 0.5f + 0.9f), WATER_Y, pos.z + rz * (width * 0.5f + 0.9f));
    }

    // ---------------- Darstellung ----------------

    @Override
    public void syncInstance() {
        if (instance == null) return;
        float t = world != null ? world.time : 0f;
        instance.transform.setToTranslation(pos).rotate(Vector3.Y, yaw * MathUtils.radiansToDegrees);
        if (exploded) instance.transform.rotate(Vector3.Z, 14f).rotate(Vector3.X, 8f);
        else {
            instance.transform.rotate(Vector3.Z, rollVis * MathUtils.radiansToDegrees);
            instance.transform.rotate(Vector3.X, -pitchUp * MathUtils.radiansToDegrees);
        }
        if (visScale != 1f) instance.transform.scale(visScale, visScale, visScale);
        boolean fire = exploded && wreckAge < 7f;
        float hy = 0.9f, hz = -length * 0.25f;
        for (int i = 0; i < 3; i++) {
            Node n = smoke[i];
            if (n == null) continue;
            if (fire) {
                float ph = (t * 1.1f + i / 3f) % 1f;
                float s = 0.6f + ph * 1.3f;
                n.translation.set((i - 1) * 0.5f, hy + ph * 3.5f, hz - i * 0.4f);
                n.scale.set(s, s, s);
            } else n.scale.set(0.001f, 0.001f, 0.001f);
        }
        for (int i = 0; i < 2; i++) {
            Node n = flame[i];
            if (n == null) continue;
            if (fire) {
                float f = 0.5f + 0.5f * MathUtils.sin(t * (14f + i * 5f) + i * 2f);
                float s = 0.5f + f * 0.6f;
                n.translation.set(i == 0 ? -0.3f : 0.3f, hy + 0.1f + f * 0.3f, hz + i * 0.8f);
                n.scale.set(s, s * (1f + f), s);
            } else n.scale.set(0.001f, 0.001f, 0.001f);
        }
        instance.calculateTransforms();
    }

    /** Heck-Position in Weltkoordinaten (für Kielwasser). */
    public Vector3 sternPos(float side) {
        float fx = forwardX(), fz = forwardZ();
        return tmpV.set(pos.x - fx * length * 0.48f + fz * side, WATER_Y + 0.04f, pos.z - fz * length * 0.48f - fx * side);
    }
}
