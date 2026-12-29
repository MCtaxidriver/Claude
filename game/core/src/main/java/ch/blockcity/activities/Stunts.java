package ch.blockcity.activities;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityGenerator;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Player;
import ch.blockcity.render.RenderContext;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;

import java.util.Random;

/** Stuntrampen auf geraden Strassenstücken. Ab ~15 m/s wird das Auto abgeschossen und fliegt einen Bogen. */
public class Stunts {
    public static final int RAMPS = 9;
    private static final float LEN = 9f, WIDTH = 5f;
    private static final int STEPS = 6;
    private static final int YELLOW = Boxes.rgba(0.95f, 0.8f, 0.1f), DARK = Boxes.rgba(0.15f, 0.15f, 0.17f),
            RED = Boxes.rgba(0.9f, 0.15f, 0.1f);

    private final Activities act;
    public final float[] rx = new float[RAMPS + 1], rz = new float[RAMPS + 1], ryaw = new float[RAMPS + 1];
    final float[] cooldown = new float[RAMPS + 1];
    public int count;
    public int stuntsDone;

    // Flugzustand
    private Car car;
    private float airTime, startX, startZ;
    private int rampIdx;

    Stunts(Activities a, GameWorld w) {
        act = a;
        generate(w);
        Preferences p = Activities.prefs();
        if (p != null) stuntsDone = p.getInteger("stunts", 0);
    }

    void save(Preferences p) { p.putInteger("stunts", stuntsDone); }

    private void generate(GameWorld w) {
        CityMap c = w.city;
        Random r = new Random(c.seed * 17 + 99);
        ch.blockcity.city.RoadNetwork net = c.roads;
        if (net == null || net.edgeCount == 0) return;
        ch.blockcity.city.RoadNetwork.Hit h = new ch.blockcity.city.RoadNetwork.Hit(), h2 = new ch.blockcity.city.RoadNetwork.Hit();
        int tries = 0;
        while (count < RAMPS && tries++ < 20000) {
            int e = r.nextInt(net.edgeCount);
            float len = net.eLen[e];
            if (len < 70f || net.eBridge[e]) continue;
            float s = len * (0.4f + r.nextFloat() * 0.2f);
            net.sampleForward(e, s, h);
            net.sampleForward(e, Math.max(0f, s - 18f), h2);
            float d1 = h.tx * h2.tx + h.tz * h2.tz;
            net.sampleForward(e, Math.min(len, s + 18f), h2);
            float d2 = h.tx * h2.tx + h.tz * h2.tz;
            if (d1 < 0.995f || d2 < 0.995f) continue; // nur gerade Stuecke
            if (!c.isRoad(CityMap.cellOf(h.x), CityMap.cellOf(h.z)) || c.tileAt(h.x, h.z) == CityMap.BRIDGE) continue;
            float px = h.x, pz = h.z;
            boolean far = true;
            for (int k = 0; k < count; k++) { float dx = rx[k] - px, dz = rz[k] - pz; if (dx * dx + dz * dz < 250f * 250f) { far = false; break; } }
            if (!far) continue;
            rx[count] = px; rz[count] = pz;
            ryaw[count] = MathUtils.atan2(h.tx, h.tz) + (r.nextBoolean() ? 0f : MathUtils.PI);
            c.pois.add(new CityMap.PointOfInterest("stunt", "Stunt-Rampe", px, pz)); // Symbol auf der Karte statt namenloser Punkt
            count++;
        }
    }

    private boolean einstieg;
    /** Eine zusätzliche Rampe auf einer geraden Strasse in der Nähe, von hier aus gut anzufahren. */
    public com.badlogic.gdx.math.Vector3 fuerEinstieg(GameWorld w, float x, float z) {
        ch.blockcity.city.RoadNetwork net = w.city.roads; ch.blockcity.city.RoadNetwork.Hit h = new ch.blockcity.city.RoadNetwork.Hit(), a = new ch.blockcity.city.RoadNetwork.Hit(), b = new ch.blockcity.city.RoadNetwork.Hit(); float best = 1e9f, bx = rx[0], bz = rz[0], by = ryaw[0];
        for (int e = 0; e < net.edgeCount; e++) { float l = net.eLen[e]; if (l < 70 || net.eBridge[e]) continue; net.sampleForward(e, l * .5f, h); float dx = h.x - x, dz = h.z - z, d = (float) Math.sqrt(dx * dx + dz * dz); if (d < 90 || d > 420) continue; net.sampleForward(e, l * .5f - 28, a); net.sampleForward(e, l * .5f + 28, b); if (h.tx * a.tx + h.tz * a.tz < .995f || h.tx * b.tx + h.tz * b.tz < .995f || w.city.tileAt(h.x, h.z) == CityMap.BRIDGE || !w.city.isRoad(CityMap.cellOf(h.x), CityMap.cellOf(h.z))) continue; float vor = Math.abs(h.tx * dx + h.tz * dz) / d, wert = d - vor * 160; if (wert < best) { best = wert; bx = h.x; bz = h.z; by = MathUtils.atan2(h.tx, h.tz) + (h.tx * dx + h.tz * dz > 0 ? 0 : MathUtils.PI); } }
        if (!einstieg) { einstieg = true; count++; } int i = count - 1; rx[i] = bx; rz[i] = bz; ryaw[i] = by; cooldown[i] = 0; return new com.badlogic.gdx.math.Vector3(bx, 0, bz);
    }

    boolean airborne() { return car != null; }

    void update(GameWorld w, float dt) {
        Player p = w.player;
        for (int i = 0; i < count; i++) {
            if (cooldown[i] > 0) cooldown[i] -= dt;
            float dx = rx[i] - p.pos.x, dz = rz[i] - p.pos.z;
            if (dx * dx + dz * dz < 160f * 160f) act.marker(rx[i], rz[i], 1f, 0.5f, 0.1f);
        }
        if (car != null) { fly(w, dt); return; }
        if (!(p.vehicle instanceof Car) || p.dead) return;
        Car c = (Car) p.vehicle;
        if (c.exploded || c.speed < 15f) return;
        float fx = c.forwardX(), fz = c.forwardZ();
        for (int i = 0; i < count; i++) {
            float dx = c.pos.x - rx[i], dz = c.pos.z - rz[i];
            if (dx * dx + dz * dz > 100f) continue;
            float sy = MathUtils.sin(ryaw[i]), cy = MathUtils.cos(ryaw[i]);
            float along = dx * sy + dz * cy, lat = dx * cy - dz * sy;
            if (Math.abs(lat) > WIDTH * 0.5f + 0.8f || along < LEN * 0.5f - 2.5f || along > LEN * 0.5f + 0.5f) continue;
            if (fx * sy + fz * cy < 0.6f) continue;
            launch(w, c, i);
            return;
        }
    }

    private void launch(GameWorld w, Car c, int i) {
        car = c; rampIdx = i;
        c.pos.y += .5f; c.stAir = true; c.stVy = MathUtils.clamp(5.5f + c.speed * 0.29f, 8.5f, 16f);
        airTime = 0; startX = c.pos.x; startZ = c.pos.z;
        w.toast("SPRUNG!", 1.2f, new Color(1f, 0.85f, 0.2f, 1));
        w.camera.shake(0.3f);
    }

    private void fly(GameWorld w, float dt) {
        Car c = car;
        if (c.removed || c.exploded || w.player.vehicle != c || w.player.dead) { car = null; return; }
        airTime += dt;
        w.camera.fovOffset += 14f;
        if (!c.stAir && airTime > .25f) { land(w, c); car = null; } // fliegen und landen rechnet das Auto selber
    }

    private void land(GameWorld w, Car c) {
        w.camera.shake(0.5f);
        float dx = c.pos.x - startX, dz = c.pos.z - startZ;
        float dist = (float) Math.sqrt(dx * dx + dz * dz);
        if (airTime < 0.7f) return;
        if (cooldown[rampIdx] > 0) { w.toast("Schöner Sprung (Rampe noch abgekühlt)", 2f); return; }
        cooldown[rampIdx] = 60f;
        int reward = 150;
        String extra = "";
        if (dist > 40f) { reward += 150; extra = "  WEITSPRUNG " + (int) dist + " m!"; }
        stuntsDone++;
        act.markDirty();
        w.addMoney(reward, null);
        w.toast("STUNT! +" + reward + " CHF" + extra, 3.5f, new Color(1f, 0.85f, 0.2f, 1));
        act.addRespect(2);
    }

    void render(GameWorld w, RenderContext ctx) {
        Boxes b = act.boxes;
        Player p = w.player;
        for (int i = 0; i < count; i++) {
            float dx = rx[i] - p.pos.x, dz = rz[i] - p.pos.z;
            if (dx * dx + dz * dz > 200f * 200f) continue;
            float yawDeg = ryaw[i] * MathUtils.radiansToDegrees;
            float sy = MathUtils.sin(ryaw[i]), cy = MathUtils.cos(ryaw[i]);
            float seg = LEN / STEPS;
            for (int s = 0; s < STEPS; s++) {
                float off = -LEN * 0.5f + seg * (s + 0.5f);
                float h = 0.3f * (s + 1);
                b.draw(ctx, w, (s & 1) == 0 ? YELLOW : DARK, false, rx[i] + sy * off, 0f, rz[i] + cy * off, WIDTH, h, seg + 0.02f, yawDeg);
            }
            // Kante oben: rote Leiste + Pfosten mit Leuchtfeld
            float top = LEN * 0.5f;
            b.draw(ctx, w, RED, true, rx[i] + sy * top, 1.8f, rz[i] + cy * top, WIDTH, 0.25f, 0.2f, yawDeg);
            b.draw(ctx, w, YELLOW, true, rx[i] - cy * (WIDTH * 0.5f) + sy * top, 0f, rz[i] + sy * (WIDTH * 0.5f) + cy * top, 0.2f, 2.4f, 0.2f, yawDeg);
            b.draw(ctx, w, YELLOW, true, rx[i] + cy * (WIDTH * 0.5f) + sy * top, 0f, rz[i] - sy * (WIDTH * 0.5f) + cy * top, 0.2f, 2.4f, 0.2f, yawDeg);
        }
    }
}
