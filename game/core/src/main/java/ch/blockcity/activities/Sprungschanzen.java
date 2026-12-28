package ch.blockcity.activities;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Car;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import java.util.Random;

/** Sprungschanzen: Keil-Rampen mit gelb/schwarzen Streifen, Flugphase fuer Autos, Stunt-Bonus fuer den Spieler. */
public class Sprungschanzen implements GameSystem {
    public static final int MAX = 15;
    static final float LEN = 12f, HALF_W = 3.2f, H = 3f, G = 14f, PAY_PER_M = 3f, FALL = 17f;
    private static final long ATTR = Usage.Position | Usage.Normal | Usage.ColorPacked;
    private static final int[] DX = {0, 1, 0, -1}, DZ = {1, 0, -1, 0};

    public int n;
    public final float[] rx = new float[MAX], rz = new float[MAX], rs = new float[MAX], rc = new float[MAX];
    public final float[] best = new float[MAX]; // Bestweite in m (nur Speicher)
    private final float[] cool = new float[MAX]; // Abkühlzeit pro Schanze: Geld nur alle 2 Minuten
    private final Model[] models = new Model[MAX];
    private final ModelInstance[] inst = new ModelInstance[MAX];
    private boolean built;

    // aktueller Stunt des Spielers
    private boolean flying; private int fromRamp; private float sx, sz, sYaw, airT;
    // Debug-Ausgabe
    public float lastDist, lastAir; public int lastPay;

    public static Sprungschanzen get(GameWorld w) { return w.system(Sprungschanzen.class); }

    // ---------------------------------------------------------------- Physik-Hook (aus Car.integrate)
    /** Setzt pos.y eines Autos: Rampe, Flug (Schwerkraft), Landung. gh = normale Bodenhoehe. */
    public static void applyY(GameWorld w, Car car, float gh, float dt) {
        if (w.city.fremd != null) { mondY(car, gh, w.city.fremd.schwerkraft(), dt); return; }
        Sprungschanzen s = get(w);
        float rh = s == null || s.n == 0 ? 0 : s.rampH(car.pos.x, car.pos.z, car.pos.y);
        float surf = Math.max(gh, rh);
        if (car.stAir) {
            float vor = car.pos.y; car.stVy = Math.max(-60, car.stVy - FALL * dt);
            if (car.stVy > 0) { // unter einer Brücke oder einem Vordach stosse ich mir den Kopf
                float dach = car.dachHoehe(), d = w.city.decke(car.pos.x, car.pos.z, car.pos.y + dach, car.pos.y + dach + car.stVy * dt + .05f, .3f);
                if (d < 1e6f) car.stVy = -1;
            }
            car.pos.y += car.stVy * dt;
            if (s != null && car == w.player.vehicle) s.airT += dt;
            // Schnelles Fallen darf keine Decke überspringen, darum schaue ich von der alten Höhe aus nach unten
            if (car.stVy < 0) surf = Math.max(rh, w.groundHeight(car.pos.x, car.pos.z, vor));
            if (car.pos.y <= surf && car.stVy <= 0) {
                float v = -car.stVy; car.pos.y = surf; car.stAir = false; car.stOnRamp = false; car.stVy = 0; car.grundV = 0; car.aufgesetzt(w, v); if (s != null) s.land(w, car);
            }
            return;
        }
        if (car.stOnRamp && rh == 0f && car.pos.y > gh + 0.5f && car.speed > 6f) {
            car.stAir = true; car.stVy = car.speed * (H / LEN);
            s.launch(w, car);
            return;
        }
        car.stOnRamp = rh > 0.05f;
        float weg = (float) Math.sqrt(car.speed * car.speed + car.slip * car.slip) * dt, faellt = car.pos.y - surf, v = -faellt / Math.max(dt, .001f);
        // Unter den Rädern ist nichts mehr: Ich falle, statt unten aufzutauchen
        if (faellt > .42f + weg * 1.15f) { car.stAir = true; car.stVy = 0; car.grundV = 0; return; }
        // Über eine steile Kuppe hebt mein Wagen ab
        if (car == w.player.vehicle && weg > 0) {
            float tempo = weg / dt; if (tempo > 15 && car.grundV > 4.5f && car.grundV > .26f * tempo && v < car.grundV * .35f && rh == 0) { car.stAir = true; car.stVy = car.grundV * .62f; car.grundV = 0; return; }
            car.grundV += (Math.max(-20, Math.min(20, v)) - car.grundV) * Math.min(1, 7 * dt);
        }
        car.pos.y = surf;
    }

    /** Auf dem Mond hebt der Rover an jeder Kuppe ab. */
    private static void mondY(Car car, float gh, float g, float dt) {
        float vorher = car.pos.y;
        car.stVy -= g * dt;
        car.pos.y += car.stVy * dt;
        if (car.pos.y <= gh) {
            car.stVy = Math.max(-8f, Math.min(7f, (gh - vorher) / Math.max(dt, 0.001f)));
            car.pos.y = gh;
        }
        car.stAir = car.pos.y > gh + 0.5f;
    }

    /** Rampenhoehe an (x,z) fuer einen Koerper auf Hoehe y (0 = keine Rampe). */
    float rampH(float x, float z, float y) {
        for (int i = 0; i < n; i++) {
            float dx = x - rx[i], dz = z - rz[i];
            if (dx > 9f || dx < -9f || dz > 9f || dz < -9f) continue;
            float u = dx * rs[i] + dz * rc[i], v = dx * rc[i] - dz * rs[i];
            if (u < -LEN / 2 || u > LEN / 2 || v < -HALF_W || v > HALF_W) continue;
            float h = (u + LEN / 2) / LEN * H;
            if (y < h - 0.8f) continue;
            return Math.max(h, 0.01f);
        }
        return 0f;
    }

    private int rampNear(float x, float z) {
        int b = 0; float bd = 1e9f;
        for (int i = 0; i < n; i++) { float d = (x - rx[i]) * (x - rx[i]) + (z - rz[i]) * (z - rz[i]); if (d < bd) { bd = d; b = i; } }
        return b;
    }

    private void launch(GameWorld w, Car car) {
        if (car != w.player.vehicle) return;
        flying = true; airT = 0; sx = car.pos.x; sz = car.pos.z; sYaw = car.yaw; fromRamp = rampNear(sx, sz);
    }

    private void land(GameWorld w, Car car) {
        if (!flying || car != w.player.vehicle) return;
        flying = false;
        float dist = (float) Math.sqrt((car.pos.x - sx) * (car.pos.x - sx) + (car.pos.z - sz) * (car.pos.z - sz));
        float dyaw = Math.abs(MathUtils.atan2(MathUtils.sin(car.yaw - sYaw), MathUtils.cos(car.yaw - sYaw)));
        boolean clean = dyaw < 0.8f; // ohne Drehung/Ueberschlag gelandet
        int pay = Math.round(dist * PAY_PER_M * (clean ? 2f : 1f));
        lastDist = dist; lastAir = airT; lastPay = pay;
        if (dist < 3f) return;
        if (cool[fromRamp] > 0f) {
            w.toast(String.format("Sprung %d m. Geld gibt es an dieser Schanze erst in %d s wieder.", Math.round(dist), (int) Math.ceil(cool[fromRamp])), 3f);
            if (dist > best[fromRamp] + 0.5f) best[fromRamp] = dist;
            return;
        }
        cool[fromRamp] = 120f;
        w.addMoney(pay, null);
        boolean rec = dist > best[fromRamp] + 0.5f;
        if (rec) best[fromRamp] = dist;
        System.out.println("[RAMP] ramp=" + fromRamp + " dist=" + dist + " air=" + airT + " pay=" + pay + " clean=" + clean + " record=" + rec);
        w.toast(String.format("STUNT! %d m, %.1f s +CHF %d%s", Math.round(dist), airT, pay, rec ? " Bestweite!" : ""), 4f, new Color(1f, 0.85f, 0.2f, 1f));
    }

    // ---------------------------------------------------------------- System
    public Sprungschanzen(GameWorld w) { place(w); }

    @Override
    public void update(GameWorld w, float dt) {
        if (!built) buildModels();
        for (int i = 0; i < n; i++) if (cool[i] > 0f) cool[i] -= dt;
        if (w.player.vehicle == null || !(w.player.vehicle instanceof Car)) flying = false;
        debug(w, dt);
    }

    @Override
    public void render3d(GameWorld w, RenderContext ctx) {
        Vector3 cam = ctx.cam.position;
        float lim = ctx.viewDistance + 12f;
        for (int i = 0; i < n; i++) {
            if (inst[i] == null) continue;
            float dx = rx[i] - cam.x, dz = rz[i] - cam.z;
            if (dx * dx + dz * dz > lim * lim) continue;
            tmp.set(rx[i], 1.5f, rz[i]);
            if (!ctx.cam.frustum.sphereInFrustum(tmp, 8f)) continue;
            ctx.batch.render(inst[i], ctx.env);
        }
    }
    private final Vector3 tmp = new Vector3();

    // ---------------------------------------------------------------- Platzierung
    private static boolean open(CityMap c, int x, int z) {
        if (!CityMap.inside(x, z)) return false;
        byte t = c.tile(x, z);
        if (t == CityMap.BUILDING || t == CityMap.WATER || t == CityMap.TREE || t == CityMap.RUNWAY || t == CityMap.BRIDGE) return false;
        return c.heightAt(x, z) <= 0.01f;
    }
    private static boolean freeT(CityMap c, int x, int z) {
        byte t = c.tile(x, z);
        return open(c, x, z) && t != CityMap.ROAD;
    }
    private static int roadNb(CityMap c, int x, int z) { int k = 0; for (int d = 0; d < 4; d++) if (c.isRoad(x + DX[d], z + DZ[d])) k++; return k; }

    private boolean tryAt(GameWorld w, CityMap c, int cx, int cz, int d, boolean roadRun) {
        // Rampenzelle und Nachbarn in Fahrtrichtung frei (kein Strassenbelag), Landezone offen
        if (!freeT(c, cx, cz) || !freeT(c, cx + DX[d], cz + DZ[d])) return false;
        int lx = DZ[d], lz = -DX[d]; // lateral
        for (int k = -1; k <= 6; k++) for (int l = -1; l <= 1; l++) if (!open(c, cx + DX[d] * k + lx * l, cz + DZ[d] * k + lz * l)) return false;
        int roads = 0;
        for (int k = 1; k <= 6; k++) {
            int x = cx - DX[d] * k, z = cz - DZ[d] * k;
            if (!open(c, x, z)) return false;
            if (c.isRoad(x, z)) { roads++; if (roadNb(c, x, z) > 2) return false; }
        }
        if (roadRun && roads < 5) return false;
        if (!roadRun && roads > 0) return false;
        if (c.districtAt(CityMap.cellCenter(cx), CityMap.cellCenter(cz)) == CityMap.D_AIRPORT) return false;
        float px = CityMap.cellCenter(cx), pz = CityMap.cellCenter(cz);
        for (int i = 0; i < n; i++) { float dx = rx[i] - px, dz = rz[i] - pz; if (dx * dx + dz * dz < 120f * 120f) return false; }
        if (c.roads != null && c.roads.andereFahrbahn(-1, px, pz, 5)) return false; // auch nicht auf den schrägen Strassen
        for (int i = 0; i < c.pois.size; i++) { CityMap.PointOfInterest p = c.pois.get(i); float dx = p.pos.x - px, dz = p.pos.z - pz; if (dx * dx + dz * dz < 30f * 30f) return false; }
        rx[n] = px; rz[n] = pz; rs[n] = DX[d]; rc[n] = DZ[d]; n++;
        c.plaetze.reserviere(ch.blockcity.city.Plaetze.platz("Schanze", px, pz, MathUtils.atan2(DX[d], DZ[d]), 0, 0, 3, 5));
        c.pois.add(new CityMap.PointOfInterest("ramp", "Sprungschanze", px, pz));
        return true;
    }

    private void place(GameWorld w) {
        CityMap c = w.city;
        Random r = new Random(c.seed * 7919L + 31);
        for (int pass = 0; pass < 2 && n < MAX; pass++) {
            for (int tries = 0; tries < 120000 && n < (pass == 0 ? 9 : MAX); tries++) {
                int cx = 12 + r.nextInt(CityMap.ALT - 24), cz = 12 + r.nextInt(CityMap.ALT - 24);
                tryAt(w, c, cx, cz, r.nextInt(4), pass == 0);
            }
        }
        System.out.println("[RAMP] ramps placed: " + n);
    }

    // ---------------------------------------------------------------- Modell
    private static final int YEL = 0xf2c418, BLK = 0x25252a, GREY = 0x8a8a90;
    private MeshPartBuilder p;
    private final Color col = new Color();
    private final Vector3 a = new Vector3(), b = new Vector3(), cc = new Vector3(), d = new Vector3(), nn = new Vector3();

    private void col(int rgb) { Color.rgba8888ToColor(col, (rgb << 8) | 0xff); p.setColor(col); }
    private Vector3 q(Vector3 o, float u, float v, float y) { return o.set(u, y, v); }

    private void buildModels() {
        built = true;
        ModelBuilder mb = new ModelBuilder();
        int strips = 6;
        for (int i = 0; i < n; i++) {
            mb.begin();
            p = mb.part("r", GL20.GL_TRIANGLES, ATTR, new Material("ramp", ColorAttribute.createDiffuse(Color.WHITE), com.badlogic.gdx.graphics.g3d.attributes.IntAttribute.createCullFace(GL20.GL_NONE)));
            // lokal: u = Fahrtrichtung (Z), v = seitlich (X); spaeter gedreht per Instanz
            float sl = LEN / strips, hl = LEN / 2;
            float ang = H / LEN;
            nn.set(0, 1f, -ang).nor();
            for (int s = 0; s < strips; s++) {
                float u0 = -hl + s * sl, u1 = u0 + sl;
                col(s % 2 == 0 ? YEL : BLK);
                // Oberflaeche (Normale nach oben/vorne-oben)
                p.rect(q(a, -HALF_W, u0, (u0 + hl) / LEN * H), q(b, HALF_W, u0, (u0 + hl) / LEN * H), q(cc, HALF_W, u1, (u1 + hl) / LEN * H), q(d, -HALF_W, u1, (u1 + hl) / LEN * H), nn);
            }
            col(GREY);
            // Seitenwaende
            p.rect(q(a, HALF_W, -hl, 0), q(b, HALF_W, hl, 0), q(cc, HALF_W, hl, H), q(d, HALF_W, -hl, 0.001f), nn.set(1, 0, 0));
            p.rect(q(a, -HALF_W, hl, 0), q(b, -HALF_W, -hl, 0), q(cc, -HALF_W, -hl, 0.001f), q(d, -HALF_W, hl, H), nn.set(-1, 0, 0));
            // Rueckwand
            col(BLK);
            p.rect(q(a, -HALF_W, hl, 0), q(b, HALF_W, hl, 0), q(cc, HALF_W, hl, H), q(d, -HALF_W, hl, H), nn.set(0, 0, 1));
            // Warnstreifen Rueckwand oben
            col(YEL);
            p.rect(q(a, -HALF_W, hl + 0.02f, H * 0.62f), q(b, HALF_W, hl + 0.02f, H * 0.62f), q(cc, HALF_W, hl + 0.02f, H * 0.82f), q(d, -HALF_W, hl + 0.02f, H * 0.82f), nn.set(0, 0, 1));
            models[i] = mb.end();
            inst[i] = new ModelInstance(models[i]);
            // Modell-Z ist Fahrtrichtung; X seitlich entspricht Welt (cos,-sin) -> vorwaerts +Z, rechts -X: Instanz um yaw drehen
            inst[i].transform.setToTranslation(rx[i], 0f, rz[i]).rotate(Vector3.Y, MathUtils.atan2(rs[i], rc[i]) * MathUtils.radDeg);
        }
    }

    // ---------------------------------------------------------------- Debug-Szenario (BLOCKCITY_SCENARIO=stunt)
    private float dbgT; private int dbgStep; private Car dbgCar;
    private void debug(GameWorld w, float dt) {
        String sc;
        try { sc = System.getenv("BLOCKCITY_SCENARIO"); } catch (RuntimeException e) { return; }
        if (sc == null || !sc.equals("stunt") || n == 0) return;
        dbgT += dt;
        if (dbgStep == 0) {
            dbgStep = 1;
            int i = 0;
            float startD = 36f;
            float px = rx[i] - rs[i] * startD, pz = rz[i] - rc[i] * startD;
            float yaw = MathUtils.atan2(rs[i], rc[i]);
            dbgCar = ch.blockcity.vehicles.VehicleFactory.create(w, "sports", px, pz, yaw);
            dbgCar.pos.y = w.groundHeight(px, pz, 0);
            w.player.pos.set(px, 0, pz);
            w.player.enterVehicle(w, dbgCar);
            dbgCar.speed = 8f;
            w.camera.yaw = yaw; w.camera.snapTo(w);
            System.out.println("[RAMP] debug start ramp0 at " + rx[i] + "," + rz[i] + " yaw=" + yaw);
        }
        if (dbgCar != null && w.player.vehicle == dbgCar) {
            w.controls.moveY = 1f;
            if (dbgT > 0.6f && !dbgCar.stAir && dbgT < 5f) dbgCar.speed = Math.max(dbgCar.speed, Math.min(28f, dbgCar.speed + 25f * dt)); // Gas halten (Debug)
            if (dbgT > 0.5f && ((int) (dbgT * 4)) != ((int) ((dbgT - dt) * 4))) System.out.println("[RAMP] t=" + dbgT + " y=" + dbgCar.pos.y + " spd=" + dbgCar.speed + " air=" + dbgCar.stAir);
        }
    }
}
