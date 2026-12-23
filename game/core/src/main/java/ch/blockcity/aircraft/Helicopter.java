package ch.blockcity.aircraft;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.input.Controls;
import com.badlogic.gdx.math.MathUtils;

/**
 * Arcade-Helikopter: schwebt von selbst. Stick X = Gier (drehen), Stick Y = vor/zurück relativ zur Nase,
 * up/down = Steigen/Sinken. Landet auch auf Dächern.
 */
public class Helicopter extends Aircraft {
    public final boolean big;
    /** Höchsttempo, Steigen und Flughöhe. Das UFO kann mehr. */
    public boolean grounded() { return grounded; }
    protected float tempo = 32f, steigen = 9f, decke = 250f;
    private float rotorSpd;
    private static final float ROTOR_MAX = 32f;

    public Helicopter(GameWorld w, boolean big) {
        this.big = big;
        displayName = big ? "Transporthelikopter" : "Helikopter";
        price = big ? 350000 : 220000;
        gearH = big ? 1.6f : 1.2f;
        length = big ? 14f : 9f; width = 2.4f; radius = big ? 3.2f : 2.4f;
        exitSide = big ? 3.2f : 2.6f;
        health = maxHealth = big ? 900f : 700f;
        initModel(w, big ? "ac_heli_big" : "ac_heli");
    }

    /** Erzeugt einen Helikopter, dessen Kufen auf der Höhe baseY stehen. */
    public static Helicopter create(GameWorld w, boolean big, float x, float baseY, float z, float yaw) {
        Helicopter h = new Helicopter(w, big);
        h.yaw = yaw;
        h.pos.set(x, baseY + h.gearH, z);
        w.vehicles.add(h);
        return h;
    }

    @Override public float cameraDistance() { return big ? 20f : 15f; }
    @Override public float cameraHeight() { return 5f; }

    @Override
    public void updateDriven(GameWorld world, Controls c, float dt) {
        this.world = world;
        step(world, dt, c, true);
    }

    @Override
    public void updateIdle(GameWorld world, float dt) {
        this.world = world;
        if (wreckStep(dt)) return;
        if (grounded && rotorSpd < 0.1f) { speed = 0; vel.setZero(); return; }
        step(world, dt, null, false);
    }

    private void step(GameWorld w, float dt, Controls c, boolean driven) {
        if (dt > 0.05f) dt = 0.05f;
        float mx = driven ? c.moveX : 0f, my = driven ? c.moveY : 0f;
        float upIn = driven ? (c.up ? 1f : 0f) - (c.down ? 1f : 0f) : 0f;
        float g0 = w.groundHeight(pos.x, pos.z, pos.y - gearH);
        grounded = pos.y - gearH <= g0 + 0.05f;

        // Rotor
        float engT = driven ? 1f : (grounded ? 0f : 0.7f);
        rotorSpd += (engT * ROTOR_MAX - rotorSpd) * Math.min(1f, 0.8f * dt);
        float eng = rotorSpd / ROTOR_MAX;
        float lift = Math.min(1f, eng / 0.85f);
        engineOn = rotorSpd > 1f;
        throttle = eng;

        // Steigen/Sinken
        float vyT;
        if (!driven) vyT = grounded ? 0f : -3f;
        else vyT = upIn > 0 ? steigen * lift : (upIn < 0 ? -7f / 9f * steigen : 0f);
        if (!grounded && lift < 0.5f) vyT = Math.min(vyT, -6f);
        float vy = vel.y + (vyT - vel.y) * Math.min(1f, 2.5f * dt);

        // Gier + Vor/Zurück
        if (driven && lift > 0.6f) yaw -= mx * 1.6f * dt;
        float sT = 0f;
        if (driven && lift > 0.6f && (!grounded || vyT > 0)) sT = my > 0 ? my * tempo : my * tempo * 0.44f;
        speed += (sT - speed) * Math.min(1f, (grounded ? 4f : 1.3f) * dt);

        float wsz = CityMap.WORLD_SIZE;
        pos.x += forwardX() * speed * dt;
        pos.z += forwardZ() * speed * dt;
        pos.y += vy * dt;
        if (w.city.fremd == null) {
        if (pos.x < 6f) pos.x = 6f; else if (pos.x > wsz - 6f) pos.x = wsz - 6f;
        if (pos.z < 6f) pos.z = 6f; else if (pos.z > wsz - 6f) pos.z = wsz - 6f;
        }
        if (pos.y > decke) { pos.y = decke; if (vy > 0) vy = 0; }

        // Gebäude (seitlich)
        if (w.city.resolveCircle(pos, radius, null)) {
            if (Math.abs(speed) > 9f) { damage((Math.abs(speed) - 9f) * 4f, null); }
            speed *= 0.3f;
        }
        // Boden / Dach
        float g = w.groundHeight(pos.x, pos.z, pos.y - gearH);
        if (pos.y - gearH <= g) {
            if (vy < -9f && steigen <= 9f) damage((-vy - 9f) * 10f, null);
            pos.y = g + gearH;
            if (vy < 0) vy = 0;
            grounded = true;
        } else grounded = pos.y - gearH <= g + 0.05f;
        vel.set(forwardX() * speed, vy, forwardZ() * speed);
        altAgl = Math.max(0f, pos.y - gearH - g);

        // Darstellung
        float pt = grounded ? 0f : -(speed / tempo) * 0.22f;
        pitch += (pt - pitch) * Math.min(1f, 3f * dt);
        float rt = grounded ? 0f : mx * 0.28f * Math.min(1f, 0.4f + Math.abs(speed) / 20f);
        roll += (rt - roll) * Math.min(1f, 3f * dt);
        spinA += rotorSpd * dt;
        if (spinA > 628f) spinA -= 628f;
        spinB += rotorSpd * 1.6f * dt;
        if (spinB > 628f) spinB -= 628f;
    }
}
