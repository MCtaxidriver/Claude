package ch.blockcity.boats;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityGenerator;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Player;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/** Spawnt Boote am Hafen (Stege) und am Strand, respawnt sie und zeichnet das Kielwasser (gepoolte weisse Boxen). */
public class BoatSystem implements GameSystem {
    private static final int POOL = 40;

    private static final class Slot { int kind; float x, z, yaw; Boat boat; }

    private final Array<Slot> slots = new Array<>();
    private boolean inited;
    private float timer;

    // Partikel (Pool, keine Allokation im Update)
    private final ModelInstance[] inst = new ModelInstance[POOL];
    private final float[] px = new float[POOL], py = new float[POOL], pz = new float[POOL];
    private final float[] vx = new float[POOL], vy = new float[POOL], vz = new float[POOL];
    private final float[] age = new float[POOL], life = new float[POOL], size = new float[POOL];
    private int next;
    private final Vector3 tmpV = new Vector3();

    public static BoatSystem get(GameWorld w) { return w.system(BoatSystem.class); }

    private void init(GameWorld w) {
        inited = true;
        BoatModels.registerAll(w.models);
        for (int i = 0; i < POOL; i++) { inst[i] = new ModelInstance(w.models.get("box")); age[i] = life[i] = 0; }
        int n = 0;
        for (CityMap.PointOfInterest poi : w.city.pois) {
            if (!"boat_slot".equals(poi.type)) continue;
            addSlot(w, n % 3, poi.pos.x, poi.pos.z, MathUtils.PI * 0.5f * (n % 4));
            n++;
        }
        // Gratis-Boote am Hafen nur noch in Debug-Szenarien: sonst gibt es nur gekaufte Boote
        if (!debugBoats()) return;
        for (int i = 0; i < slots.size; i++) spawn(w, slots.get(i));
    }

    private static boolean debugBoats() { String sc = System.getenv("BLOCKCITY_SCENARIO"); return sc != null && (sc.startsWith("boat") || sc.startsWith("vehshow")); }

    private void addSlot(GameWorld w, int kind, float x, float z, float yaw) {
        // nur auf Wasser
        for (int dz = 0; dz < 6; dz++) {
            float zz = z + dz * CityMap.CELL;
            if (w.city.tileAt(x, zz) == CityMap.WATER && w.city.tileAt(x, zz + 6f) == CityMap.WATER
                    && w.city.tileAt(x, zz - 6f) == CityMap.WATER && w.city.tileAt(x + 3.5f, zz) == CityMap.WATER
                    && w.city.tileAt(x - 3.5f, zz) == CityMap.WATER) {
                Slot s = new Slot();
                s.kind = kind; s.x = x; s.z = zz; s.yaw = yaw;
                slots.add(s);
                return;
            }
        }
    }

    private void spawn(GameWorld w, Slot s) {
        s.boat = Boat.create(w, s.kind, s.x, s.z, s.yaw);
    }

    private float dbgT;
    private boolean dbgDone;

    /** Debug: BLOCKCITY_SCENARIO=boat -> Spieler steigt in ein Boot und fährt im Kreis. */
    private void debug(GameWorld w, float dt) {
        String sc = System.getenv("BLOCKCITY_SCENARIO");
        if (sc == null || slots.size == 0) return;
        Player p = w.player;
        if (sc.startsWith("vehshow")) { // alle Fahrzeugtypen in zwei Reihen (nur Debug)
            dbgT += dt;
            if (!dbgDone) {
                dbgDone = true;
                int start = 0;
                try { start = Integer.parseInt(System.getenv("BLOCKCITY_VSLICE")); } catch (RuntimeException ignored) { }
                float rz = (CityGenerator.CZ + 20f) * CityMap.CELL, rx = (CityGenerator.CX - 30f) * CityMap.CELL;
                int k = 0;
                for (ch.blockcity.vehicles.VehicleType vt : ch.blockcity.vehicles.VehicleType.all()) {
                    ch.blockcity.entity.Car cc = ch.blockcity.vehicles.VehicleFactory.create(w, vt.id, rx + k * 6.5f, rz, MathUtils.PI * 0.75f);
                    if (System.getenv("BLOCKCITY_VRIDE") != null && vt.id.equals("motorbike")) { p.enterVehicle(w, cc); cc.speed = 0.1f; }
                    k++;
                }
                p.pos.set(rx + start * 6.5f, 0, rz + 20f);
                w.camera.orbit = true;
                w.camera.orbitCenter.set(rx + (start + 1.5f) * 6.5f, 1f, rz);
                w.camera.orbitRadius = 17f; w.camera.orbitHeight = 5f; w.camera.orbitSpeed = 0f; w.camera.orbitAngle = 0.5f;
            }
            return;
        }
        if (!sc.startsWith("boat")) return;
        dbgT += dt;
        int idx = sc.length() > 4 ? Math.min(slots.size - 1, sc.charAt(4) - '0') : 0;
        Boat b = slots.get(idx).boat;
        if (!dbgDone && b != null) {
            dbgDone = true;
            p.pos.set(b.pos.x, 0f, b.pos.z - 6f);
            p.enterVehicle(w, b);
            w.camera.snapTo(w);
        }
        if (b != null && b.driver == p) {
            b.debugThrottle = dbgT > 1.5f ? 1f : 0f;
            b.debugSteer = dbgT > 6f ? 0.5f : 0f;
        }
    }

    @Override
    public void update(GameWorld w, float dt) {
        if (!inited) init(w);
        debug(w, dt);
        Player p = w.player;
        timer += dt;
        if (timer > 1.5f) {
            timer = 0;
            for (int i = 0; i < slots.size; i++) {
                Slot s = slots.get(i);
                float hx = p.pos.x - s.x, hz = p.pos.z - s.z;
                float homeD2 = hx * hx + hz * hz;
                Boat b = s.boat;
                if (b == null || b.removed) {
                    if (debugBoats() && homeD2 > 120f * 120f) spawn(w, s);
                } else if (b.driver == null) {
                    float dx = p.pos.x - b.pos.x, dz = p.pos.z - b.pos.z;
                    if (dx * dx + dz * dz > 320f * 320f && homeD2 > 160f * 160f) b.removed = true;
                }
            }
        }
        // Kielwasser
        for (int i = 0; i < slots.size; i++) {
            Boat b = slots.get(i).boat;
            if (b == null || b.removed || b.exploded) continue;
            float sp = Math.abs(b.speed);
            if (sp < 2.5f) continue;
            float dx = p.pos.x - b.pos.x, dz = p.pos.z - b.pos.z;
            if (dx * dx + dz * dz > 140f * 140f) continue;
            float rate = 6f + sp * 0.9f; // Partikel/s
            float acc = b.wakeAcc + rate * dt;
            while (acc >= 1f) {
                acc -= 1f;
                emitWake(b, sp);
            }
            b.wakeAcc = acc;
        }
        if (p.vehicle instanceof ch.blockcity.entity.Wunderwagen a && a.art == ch.blockcity.entity.Wunderwagen.SCHWIMMT) schaum(a, dt); // auch das Schwimmauto zieht Schaum hinter sich her
        for (int i = 0; i < POOL; i++) {
            if (life[i] <= 0) continue;
            age[i] += dt;
            if (age[i] >= life[i]) { life[i] = 0; continue; }
            vy[i] -= (vy[i] != 0 ? 9f : 0f) * dt;
            px[i] += vx[i] * dt; pz[i] += vz[i] * dt; py[i] += vy[i] * dt;
            if (vy[i] != 0 && py[i] < Boat.WATER_Y + 0.02f) life[i] = 0;
        }
    }

    private void emit(float x, float y, float z, float vx0, float vy0, float vz0, float life0, float size0) {
        int i = next;
        next = (next + 1) % POOL;
        px[i] = x; py[i] = y; pz[i] = z; vx[i] = vx0; vy[i] = vy0; vz[i] = vz0;
        age[i] = 0; life[i] = life0; size[i] = size0;
    }

    private float schaumT;
    /** Im Stand plätschert es rund um den Wagen, in Fahrt kommt das Kielwasser vom Heck und eine Welle vom Bug. */
    private void schaum(ch.blockcity.entity.Vehicle a, float dt) {
        float sp = Math.abs(a.speed), fx = a.forwardX(), fz = a.forwardZ(); schaumT += dt * (5 + sp * 1.6f);
        while (schaumT >= 1) {
            schaumT -= 1; float s = MathUtils.randomBoolean() ? 1 : -1, l = sp > 3 ? MathUtils.randomBoolean(.6f) ? -a.length * .5f : a.length * .45f : MathUtils.random(-.5f, .5f) * a.length, q = s * (sp > 3 && l < 0 ? MathUtils.random(.2f, a.width * .55f) : a.width * .56f), k = sp > 3 ? .5f + sp * .06f : .12f;
            emit(a.pos.x + fx * l + fz * q, Boat.WATER_Y + .04f, a.pos.z + fz * l - fx * q, fz * s * k, 0, -fx * s * k, sp > 3 ? 1.5f : 1.1f, (sp > 3 ? .3f : .16f) + MathUtils.random() * .2f);
        }
    }
    private void emitWake(Boat b, float sp) {
        float side = (MathUtils.random() - 0.5f) * b.width * 0.9f;
        Vector3 s = b.sternPos(side);
        float fx = b.forwardX(), fz = b.forwardZ();
        // Schaum am Heck, driftet seitlich weg
        float lat = side > 0 ? 0.6f : -0.6f;
        emit(s.x, s.y, s.z, fz * lat, 0f, -fx * lat, 1.3f, 0.35f + MathUtils.random() * 0.25f);
        if (b.plane > 0.3f && MathUtils.randomBoolean(0.5f)) {
            // Gischt am Bug
            float bx = b.pos.x + fx * b.length * 0.42f, bz = b.pos.z + fz * b.length * 0.42f;
            float sd = MathUtils.randomBoolean() ? 1f : -1f;
            emit(bx, Boat.WATER_Y + 0.1f, bz, fz * sd * 2.2f - fx * 2f, 2.4f + MathUtils.random(), -fx * sd * 2.2f - fz * 2f, 0.7f, 0.2f);
        }
    }

    @Override
    public void render3d(GameWorld w, RenderContext ctx) {
        for (int i = 0; i < POOL; i++) {
            if (life[i] <= 0) continue;
            float t = age[i] / life[i];
            float sz = size[i] * (vy[i] != 0 ? 1f - t * 0.5f : (t < 0.2f ? 0.5f + t * 2.5f : 1f - (t - 0.2f) * 1.1f));
            if (sz <= 0.02f) continue;
            tmpV.set(px[i], py[i], pz[i]);
            ModelInstance m = inst[i];
            m.transform.setToTranslation(tmpV).scale(sz, vy[i] != 0 ? sz : 0.08f, sz);
            ctx.draw(m, tmpV, 1f);
        }
    }
}
