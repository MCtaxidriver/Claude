package ch.blockcity.police;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.combat.CombatUtil;
import ch.blockcity.combat.WeaponSystem;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Player;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

import java.lang.reflect.Method;

/** Polizeieinheiten: Streifenwagen, Fusstruppen, Strassensperren, Helikopter, Verhaftung. */
public class PoliceSystem implements GameSystem {
    private static final int[] CARS = {0, 1, 2, 3, 5, 6};
    private static final int[] FOOT = {0, 2, 3, 5, 6, 8};

    /** Zustand eines Streifenwagens. */
    static final class PCar {
        Vehicle v;
        Officer driver;
        boolean roadblock, gone;
        float reverseT, stuckT, ramCd, steerMem, headT, heading, wreckT, checkX, checkZ, checkT = 0.6f, steer;
        boolean hasHeading;
        Material sl, sr;
        ModelInstance bar; // nur falls das Modell kein eigenes Blaulicht hat
    }

    private final GameWorld world;
    private final Array<Officer> officers = new Array<>();
    private final Array<PCar> cars = new Array<>();
    public PoliceHeli heli;
    private WantedSystem ws;
    private float spawnTimer = 2f, roadblockTimer = 8f, idleTimer, arrestTimer;
    private final Vector3 tmp = new Vector3();
    private static Method factory;
    private static boolean factoryTried;

    public PoliceSystem(GameWorld w) {
        world = w;
        PoliceModels.ensure(w.models);
    }

    private static boolean visible(GameWorld w, float x, float y, float z, float r) {
        return w.camera.cam.frustum.sphereInFrustum(x, y, z, r);
    }

    @Override
    public void update(GameWorld w, float dt) {
        if (ws == null) ws = WantedSystem.get(w);
        if (ws == null) return;
        Player p = w.player;
        int stars = w.wantedLevel;
        if (stars > 0 && !p.dead) {
            spawnTimer -= dt;
            roadblockTimer -= dt;
            if (spawnTimer <= 0) {
                spawnTimer = 1.6f;
                balance(w, stars);
            }
            if (stars >= 4 && roadblockTimer <= 0) {
                roadblockTimer = 14f;
                trySpawnRoadblock(w);
            }
            if (stars >= 5 && heli == null) {
                float a = w.rnd.nextFloat() * MathUtils.PI2;
                heli = new PoliceHeli(w, p.pos.x + MathUtils.cos(a) * 220f, p.pos.z + MathUtils.sin(a) * 220f);
            }
        }
        if (heli != null) {
            heli.update(w, dt, stars >= 5 && !p.dead);
            if (heli.gone) heli = null;
        }
        // Fusspolizisten
        boolean arrested = false;
        for (int i = officers.size - 1; i >= 0; i--) {
            Officer o = officers.get(i);
            if (o.removed) { officers.removeIndex(i); continue; }
            if (o.vehicle != null) continue;
            if (o.update(w, dt, stars)) arrested = true;
            if (shouldDespawn(w, o.pos.x, o.pos.z, stars, o.dead ? 10f - o.deadTimer : 99f, o.block)) {
                o.removed = true;
                officers.removeIndex(i);
            }
        }
        for (int i = cars.size - 1; i >= 0; i--) {
            PCar c = cars.get(i);
            if (!updateCar(w, c, dt, stars)) cars.removeIndex(i);
        }
        if (arrested && stars <= 1 && !p.dead) arrest(w);
    }

    private boolean shouldDespawn(GameWorld w, float x, float z, int stars, float ttl, boolean block) {
        if (ttl <= 0) return true;
        float dx = x - w.player.pos.x, dz = z - w.player.pos.z;
        float d2 = dx * dx + dz * dz;
        if (d2 > 260f * 260f) return true;
        if (stars == 0 && (d2 > 130f * 130f || !visible(w, x, 1f, z, 2f)) && d2 > 25f * 25f) return true;
        return false;
    }

    // ---------- Spawns ----------

    private void balance(GameWorld w, int stars) {
        int activeCars = 0, foot = 0;
        for (int i = 0; i < cars.size; i++) {
            PCar c = cars.get(i);
            if (!c.roadblock && c.driver != null) activeCars++;
        }
        for (int i = 0; i < officers.size; i++) {
            Officer o = officers.get(i);
            if (!o.dead && !o.block && o.vehicle == null) foot++;
        }
        if (cars.size < 12 && activeCars < CARS[stars]) { spawnCar(w); return; }
        if (foot < FOOT[stars]) spawnOfficer(w);
    }

    private void spawnOfficer(GameWorld w) {
        Player p = w.player;
        for (int t = 0; t < 12; t++) {
            if (!w.city.randomSidewalkNear(tmp, p.pos, 110f, w.rnd)) continue;
            float dx = tmp.x - p.pos.x, dz = tmp.z - p.pos.z;
            float d2 = dx * dx + dz * dz;
            if (d2 < 55f * 55f || d2 > 120f * 120f) continue;
            if (visible(w, tmp.x, 1f, tmp.z, 1f) && d2 < 120f * 120f) continue;
            Officer o = new Officer().init(w);
            o.placeAt(w, tmp.x, tmp.z);
            o.yaw = MathUtils.atan2(-dx, -dz);
            officers.add(o);
            w.npcs.add(o);
            return;
        }
    }

    private Vehicle makeCar(GameWorld w, float x, float z, float yaw) {
        if (!factoryTried) {
            factoryTried = true;
            try {
                Class<?> k = Class.forName("ch.blockcity.vehicles.VehicleFactory");
                factory = k.getMethod("create", GameWorld.class, String.class, float.class, float.class, float.class);
            } catch (Throwable ignored) { factory = null; }
        }
        Car car = null;
        if (factory != null) {
            try {
                Object r = factory.invoke(null, w, "police", x, z, yaw);
                if (r instanceof Car) car = (Car) r;
            } catch (Throwable ignored) { factory = null; }
        }
        if (car == null) {
            car = new Car();
            car.modelName = "police_car";
            car.initModel(w, null);
            car.maxSpeed = 40f; car.accel = 16f; car.turnRate = 2.3f;
            car.length = PoliceModels.CAR_L; car.width = PoliceModels.CAR_W;
            car.maxHealth = car.health = 160f;
        }
        car.police = true;
        car.displayName = "Streifenwagen";
        car.pos.set(x, w.groundHeight(x, z, 0.5f), z);
        car.yaw = yaw;
        car.speed = 0;
        if (!w.vehicles.contains(car, true)) w.vehicles.add(car);
        return car;
    }

    private PCar track(GameWorld w, Vehicle v) {
        PCar c = new PCar();
        c.v = v;
        if (v.instance != null) {
            c.sl = v.instance.getMaterial("sirenL");
            c.sr = v.instance.getMaterial("sirenR");
            if (c.sl == null) {
                c.bar = new ModelInstance(w.models.get("police_lightbar"));
                c.sl = c.bar.getMaterial("sirenL");
                c.sr = c.bar.getMaterial("sirenR");
            }
        }
        cars.add(c);
        return c;
    }

    private void spawnCar(GameWorld w) {
        Player p = w.player;
        CityMap city = w.city;
        for (int t = 0; t < 16; t++) {
            float a = w.rnd.nextFloat() * MathUtils.PI2, r = 80f + w.rnd.nextFloat() * 70f;
            float x = p.pos.x + MathUtils.cos(a) * r, z = p.pos.z + MathUtils.sin(a) * r;
            if (city.tileAt(x, z) != CityMap.ROAD) continue;
            if (r < 130f && visible(w, x, 1.5f, z, 3f)) continue;
            if (nearVehicle(w, x, z, 7f)) continue;
            float yaw = alignedYaw(p.pos.x - x, p.pos.z - z);
            Vehicle v = makeCar(w, x, z, yaw);
            PCar c = track(w, v);
            Officer drv = new Officer().init(w);
            drv.pos.set(v.pos);
            drv.vehicle = v;
            v.driver = drv;
            c.driver = drv;
            officers.add(drv);
            w.npcs.add(drv);
            return;
        }
    }

    private boolean nearVehicle(GameWorld w, float x, float z, float r) {
        for (int i = 0; i < w.vehicles.size; i++) {
            Vehicle v = w.vehicles.get(i);
            float dx = v.pos.x - x, dz = v.pos.z - z;
            if (dx * dx + dz * dz < r * r) return true;
        }
        return false;
    }

    private static float alignedYaw(float dx, float dz) {
        float best = 0, bd = -2;
        for (int i = 0; i < 4; i++) {
            float a = i * MathUtils.HALF_PI;
            float dot = MathUtils.sin(a) * dx + MathUtils.cos(a) * dz;
            if (dot > bd) { bd = dot; best = a; }
        }
        return best;
    }

    private void trySpawnRoadblock(GameWorld w) {
        Player p = w.player;
        Vehicle pv = p.vehicle;
        if (pv == null || Math.abs(pv.speed) < 8f) return;
        int blocks = 0;
        for (int i = 0; i < cars.size; i++) if (cars.get(i).roadblock) blocks++;
        if (blocks >= 6) return;
        float fx = Math.signum(pv.speed) * MathUtils.sin(pv.yaw), fz = Math.signum(pv.speed) * MathUtils.cos(pv.yaw);
        CityMap city = w.city;
        for (float dist = 120f; dist <= 180f; dist += 8f) {
            float x = p.pos.x + fx * dist, z = p.pos.z + fz * dist;
            int cx = CityMap.cellOf(x), cz = CityMap.cellOf(z);
            if (city.tile(cx, cz) != CityMap.ROAD) continue;
            if (nearVehicle(w, CityMap.cellCenter(cx), CityMap.cellCenter(cz), 10f)) return;
            boolean alongX = city.tile(cx - 1, cz) == CityMap.ROAD && city.tile(cx + 1, cz) == CityMap.ROAD
                    && !(city.tile(cx, cz - 1) == CityMap.ROAD && city.tile(cx, cz + 1) == CityMap.ROAD);
            float cxw = CityMap.cellCenter(cx), czw = CityMap.cellCenter(cz);
            // Strasse längs x: Autos quer (Längsachse z), nebeneinander in z; sonst umgekehrt
            float yaw = alongX ? 0f : MathUtils.HALF_PI;
            for (int k = -1; k <= 1; k++) {
                float ox = alongX ? 0 : k * 5.2f, oz = alongX ? k * 5.2f : 0;
                float px = cxw + ox, pz = czw + oz;
                if (city.tileAt(px, pz) == CityMap.BUILDING || city.tileAt(px, pz) == CityMap.WATER) continue;
                Vehicle v = makeCar(w, px, pz, yaw + (k == 0 ? 0.12f : 0f));
                PCar c = track(w, v);
                c.roadblock = true;
            }
            for (int k = 0; k < 2; k++) {
                Officer o = new Officer().init(w);
                o.standGuard = true; o.block = true;
                float sx = fx * 3.5f, sz = fz * 3.5f;
                float lateral = (k == 0 ? -2.2f : 2.2f);
                o.placeAt(w, cxw + sx + (alongX ? 0 : lateral), czw + sz + (alongX ? lateral : 0));
                o.yaw = MathUtils.atan2(-fx, -fz);
                officers.add(o);
                w.npcs.add(o);
            }
            w.toast("Strassensperre voraus!", 2.5f, new Color(1f, 0.5f, 0.4f, 1));
            return;
        }
    }

    // ---------- Streifenwagen ----------

    /** @return false, wenn der Eintrag entfernt werden soll. */
    private boolean updateCar(GameWorld w, PCar c, float dt, int stars) {
        Vehicle v = c.v;
        Player p = w.player;
        if (v.removed) {
            if (c.driver != null) { c.driver.vehicle = null; c.driver.removed = true; }
            return false;
        }
        if (v == p.vehicle || (v.driver != null && v.driver != c.driver)) {
            // vom Spieler übernommen
            if (c.driver != null && c.driver.vehicle == v) { c.driver.vehicle = null; }
            return false;
        }
        if (v.exploded || v.dead) {
            if (c.driver != null) { c.driver.vehicle = null; c.driver.removed = true; c.driver = null; v.driver = null; }
            c.wreckT += dt;
            if (c.wreckT > 15f) { v.removed = true; return false; }
            return true;
        }
        float dx = p.pos.x - v.pos.x, dz = p.pos.z - v.pos.z;
        float d2 = dx * dx + dz * dz;
        float d = (float) Math.sqrt(d2);
        // Wegräumen
        if (v.driver == null || c.roadblock) {
            if (shouldDespawn(w, v.pos.x, v.pos.z, stars, 99f, c.roadblock)) {
                if (v.driver == null) { v.removed = true; return false; }
            }
            return true;
        }
        if (stars == 0 || p.dead) {
            if (shouldDespawn(w, v.pos.x, v.pos.z, 0, 99f, false)) {
                c.driver.vehicle = null; c.driver.removed = true; v.removed = true; return false;
            }
            ((Car) v).drive(w, 0, 0, true, dt);
            return true;
        }
        if (d2 > 240f * 240f) { c.driver.vehicle = null; c.driver.removed = true; v.removed = true; return false; }
        // Aussteigen
        if (p.vehicle == null && d < 24f && Math.abs(v.speed) < 10f) {
            exitOfficers(w, c);
            return true;
        }
        if (!(v instanceof Car)) return true;
        Car car = (Car) v;
        c.ramCd -= dt;
        boolean ram = stars >= 3;
        // Fahrtrichtung alle 0.15 s wählen
        c.headT -= dt;
        float tx = p.pos.x, tz = p.pos.z;
        if (c.headT <= 0 || !c.hasHeading) {
            c.headT = 0.15f;
            c.heading = chooseHeading(w, v, MathUtils.atan2(dx, dz), ram, c);
            c.hasHeading = true;
        }
        float diff = c.heading - v.yaw;
        while (diff > MathUtils.PI) diff -= MathUtils.PI2;
        while (diff < -MathUtils.PI) diff += MathUtils.PI2;
        float desired;
        float maxS = car.maxSpeed * Math.min(1f, 0.5f + 0.1f * stars);
        if (!ram && d < 14f) desired = 0f;
        else desired = Math.min(maxS, 7f + d * 0.7f);
        if (Math.abs(diff) > 0.8f) desired *= 0.55f;
        float throttle;
        if (v.speed < desired - 1f) throttle = 1f;
        else if (v.speed > desired + 2f) throttle = -0.7f;
        else throttle = 0.2f;
        float steer = MathUtils.clamp(-diff * 2.2f, -1f, 1f);
        // Hängenbleiben
        c.checkT -= dt;
        if (c.checkT <= 0) {
            c.checkT = 0.6f;
            float mx = v.pos.x - c.checkX, mz = v.pos.z - c.checkZ;
            c.checkX = v.pos.x; c.checkZ = v.pos.z;
            if (desired > 3f && mx * mx + mz * mz < 0.7f * 0.7f) {
                c.stuckT += 1f;
                if (c.stuckT >= 2f) { c.reverseT = 1.3f; c.stuckT = 0; c.steerMem = steer == 0 ? 1f : -Math.signum(steer); }
            } else c.stuckT = 0;
        }
        if (c.reverseT > 0) {
            c.reverseT -= dt;
            throttle = -1f;
            steer = c.steerMem;
        }
        car.drive(w, throttle, steer, false, dt);
        // Rammen
        if (ram && c.ramCd <= 0 && Math.abs(v.speed) > 5f) {
            Vehicle pv = p.vehicle;
            float rr = v.radius + (pv != null ? pv.radius : 0.6f) + 0.5f;
            if (d < rr) {
                c.ramCd = 1.1f;
                float dmg = Math.min(45f, Math.abs(v.speed) * 1.6f);
                if (pv != null) {
                    CombatUtil.applyDamage(w, pv, dmg, v);
                    pv.speed *= 0.6f;
                } else {
                    p.damage(Math.min(30f, dmg * 0.7f), v);
                    p.knockdownTimer = 1.2f;
                }
                v.speed *= 0.5f;
            }
        }
        return true;
    }

    private void exitOfficers(GameWorld w, PCar c) {
        Vehicle v = c.v;
        Officer d = c.driver;
        if (d == null) return;
        v.exitPosition(tmp);
        d.vehicle = null;
        d.pos.set(tmp.x, w.groundHeight(tmp.x, tmp.z, 0.5f), tmp.z);
        w.city.resolveCircle(d.pos, d.radius, null);
        d.nav.reset();
        v.driver = null;
        c.driver = null;
        if (officers.size < 14) {
            Officer o = new Officer().init(w);
            float rx = -(float) Math.cos(v.yaw), rz = (float) Math.sin(v.yaw);
            o.placeAt(w, v.pos.x + rx * (v.width * 0.5f + 0.8f), v.pos.z + rz * (v.width * 0.5f + 0.8f));
            w.city.resolveCircle(o.pos, o.radius, null);
            officers.add(o);
            w.npcs.add(o);
        }
    }

    private static boolean bad(byte t) {
        return t == CityMap.BUILDING || t == CityMap.WATER || t == CityMap.TREE;
    }

    private float chooseHeading(GameWorld w, Vehicle v, float h0, boolean ram, PCar c) {
        CityMap city = w.city;
        float best = -1e9f, bestH = h0;
        float k = ram ? 0.5f : 1f;
        float look1 = 12f + Math.abs(v.speed) * 0.4f, look2 = look1 * 2f;
        for (int i = -4; i <= 4; i++) {
            float off = i * 0.4f;
            float h = h0 + off;
            float sx = MathUtils.sin(h), sz = MathUtils.cos(h);
            float score = -Math.abs(off) * 0.9f;
            byte t1 = city.tileAt(v.pos.x + sx * look1, v.pos.z + sz * look1);
            byte t2 = city.tileAt(v.pos.x + sx * look2, v.pos.z + sz * look2);
            byte t0 = city.tileAt(v.pos.x + sx * 5f, v.pos.z + sz * 5f);
            if (bad(t0)) score -= 5f;
            if (bad(t1)) score -= 3f; else if (t1 != CityMap.ROAD) score -= 0.5f * k;
            if (bad(t2)) score -= 1.5f; else if (t2 != CityMap.ROAD) score -= 0.3f * k;
            // aktuelle Richtung leicht bevorzugen
            float dd = h - v.yaw;
            while (dd > MathUtils.PI) dd -= MathUtils.PI2;
            while (dd < -MathUtils.PI) dd += MathUtils.PI2;
            score -= Math.abs(dd) * 0.15f;
            if (score > best) { best = score; bestH = h; }
        }
        return bestH;
    }

    // ---------- Verhaftung ----------

    private void arrest(GameWorld w) {
        Player p = w.player;
        if (p.vehicle != null) p.exitVehicle(w);
        int fee = (int) (w.money * 0.15f);
        if (fee > 0) w.spendMoney(fee, "Busse");
        WeaponSystem wsys = WeaponSystem.get(w);
        if (wsys != null) wsys.removeAllWeapons();
        CityMap.PointOfInterest poi = w.city.nearestPoi("police", p.pos);
        if (poi != null) {
            p.pos.set(poi.pos.x, w.groundHeight(poi.pos.x, poi.pos.z, 0.5f), poi.pos.z + 3f);
            w.city.resolveCircle(p.pos, p.radius, null);
        }
        p.vel.setZero();
        WantedSystem.clear(w);
        ws.arrestNotice = 3.5f;
        w.camera.snapTo(w);
        for (int i = 0; i < officers.size; i++) officers.get(i).removed = true;
        officers.clear();
        for (int i = 0; i < cars.size; i++) {
            PCar c = cars.get(i);
            if (c.driver != null) { c.driver.vehicle = null; c.driver.removed = true; }
            if (c.v.driver == null || c.v.driver == c.driver) c.v.removed = true;
        }
        cars.clear();
        w.toast("Verhaftet! Waffen konfisziert.", 4f, new Color(0.5f, 0.7f, 1f, 1f));
    }

    // ---------- Darstellung ----------

    @Override
    public void render3d(GameWorld w, RenderContext ctx) {
        float phase = (w.time * 3.2f) % 1f;
        boolean on = phase < 0.5f;
        for (int i = 0; i < cars.size; i++) {
            PCar c = cars.get(i);
            Vehicle v = c.v;
            if (v.removed || v.instance == null) continue;
            if (v.pos.dst2(ctx.cam.position) > 250f * 250f) continue;
            PoliceModels.setSiren(c.sl, true, on);
            PoliceModels.setSiren(c.sr, false, !on);
            if (c.bar != null && !v.exploded) {
                c.bar.transform.setToTranslation(v.pos.x, v.pos.y + PoliceModels.CAR_ROOF_Y, v.pos.z)
                        .rotate(Vector3.Y, v.yaw * MathUtils.radiansToDegrees);
                ctx.draw(c.bar, v.pos, 3f);
            }
        }
        if (heli != null) heli.draw(w, ctx, phase);
    }
}
