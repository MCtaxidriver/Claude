package ch.blockcity.vehicles;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Player;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.systems.GameSystem;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;

/**
 * Stadtverkehr: KI-Autos auf dem Strassenraster (Rechtsverkehr, Abbiegen an Kreuzungen, Abstand halten),
 * parkierte Autos, Spawn/Despawn um den Spieler, Auto-gegen-Auto- und Auto-gegen-Fussgänger-Kollisionen.
 * Allokationsfrei im Update (ausser beim Spawnen).
 */
public class TrafficSystem implements GameSystem {
    private static final int BORDER = 6, BLOCK = 9;
    private static final float LANE = 1.6f, PARK_OFF = 3.7f;
    private static final int MAX_MOVING = 24, MAX_PARKED = 18;
    private static final float DESPAWN = 280f, SPAWN_MIN = 110f, SPAWN_MAX = 220f;

    /** KI-Zustand eines Autos. */
    static final class Ai {
        Character driverChar;
        int dx, dz;               // aktuelle Fahrtrichtung (Achse)
        int turn, ndx, ndz;       // 1 = Abbiegen geplant
        float px, pz;             // Eckpunkt des Abbiegens
        int decidedKey = -1;
        float cruise;
        float blockedT, ghostT, honkCd, stuckT, revT, revSteer;
        int stuckCount;
    }

    private float spawnT, cullT, time;
    private boolean first = true;
    private int moving, parked;
    private boolean alt;

    // Ausgestiegene Fahrer
    private final Character[] ej = new Character[24];
    private final float[] ejT = new float[24];
    private int ejN;

    @Override
    public void update(GameWorld w, float dt) {
        if (dt > 0.1f) dt = 0.1f;
        time += dt;
        Player pl = w.player;
        if (first) {
            first = false;
            for (int i = 0; i < 60 && moving < MAX_MOVING - 4; i++) spawnMoving(w, 30f, 200f);
            for (int i = 0; i < 40 && parked < MAX_PARKED - 4; i++) spawnParked(w, 15f, 200f);
        }
        spawnT -= dt;
        if (spawnT <= 0) {
            spawnT = 0.3f;
            alt = !alt;
            if (alt && moving < MAX_MOVING) spawnMoving(w, SPAWN_MIN, SPAWN_MAX);
            else if (parked < MAX_PARKED) spawnParked(w, SPAWN_MIN, SPAWN_MAX);
        }
        cullT -= dt;
        if (cullT <= 0) { cullT = 0.5f; cull(w); }

        // KI fahren
        for (int i = 0; i < w.vehicles.size; i++) {
            Vehicle v = w.vehicles.get(i);
            if (!(v instanceof Car)) continue;
            Car car = (Car) v;
            if (car.ai == null || car.removed) continue;
            Ai ai = (Ai) car.ai;
            Character d = ai.driverChar;
            if (car.driver != d || d == null || d.dead || d.removed || car.dead) { eject(w, car, ai); continue; }
            aiDrive(w, car, ai, dt);
            d.pos.set(car.pos);
        }

        collisions(w, pl);
        updateEjected(w, dt);
        if (pl.knockdownTimer > 0 && pl.vehicle == null && !pl.dead) pl.knockdownTimer -= dt;
    }

    // ---------------- Strassenraster ----------------

    private static float roadCenter(float c) {
        float k = (c / CityMap.CELL - 0.5f - BORDER) / BLOCK;
        return (BORDER + MathUtils.round(k) * BLOCK + 0.5f) * CityMap.CELL;
    }

    /** Mittelpunkt der nächsten Querstrasse in Richtung dir (+1/-1) vor c. */
    private static float nextCenter(float c, int dir) {
        float k = (c / CityMap.CELL - 0.5f - BORDER) / BLOCK;
        int m = dir > 0 ? MathUtils.floor(k) + 1 : MathUtils.ceil(k) - 1;
        return (BORDER + m * BLOCK + 0.5f) * CityMap.CELL;
    }

    // ---------------- Spawnen ----------------

    private boolean free(GameWorld w, float x, float z, float r) {
        float r2 = r * r;
        for (int i = 0; i < w.vehicles.size; i++) {
            Vehicle v = w.vehicles.get(i);
            float dx = v.pos.x - x, dz = v.pos.z - z;
            if (dx * dx + dz * dz < r2) return false;
        }
        return true;
    }

    private boolean spawnMoving(GameWorld w, float minD, float maxD) {
        float ang = w.rnd.nextFloat() * MathUtils.PI2;
        float d = minD + w.rnd.nextFloat() * (maxD - minD);
        float x = w.player.pos.x + MathUtils.sin(ang) * d, z = w.player.pos.z + MathUtils.cos(ang) * d;
        boolean alongZ = w.rnd.nextBoolean();
        int sgn = w.rnd.nextBoolean() ? 1 : -1;
        int dx = alongZ ? 0 : sgn, dz = alongZ ? sgn : 0;
        float px, pz;
        if (alongZ) {
            px = roadCenter(x) - dz * LANE;
            pz = z;
            if (Math.abs(pz - roadCenter(pz)) < 11f) return false;
        } else {
            pz = roadCenter(z) + dx * LANE;
            px = x;
            if (Math.abs(px - roadCenter(px)) < 11f) return false;
        }
        CityMap city = w.city;
        if (city.tileAt(px, pz) != CityMap.ROAD) return false;
        if (!free(w, px, pz, 9f)) return false;
        VehicleType t = VehicleType.randomTraffic(w.rnd, city.districtAt(px, pz));
        Car car = VehicleFactory.create(w, t.id, px, pz, MathUtils.atan2(dx, dz));
        car.trafficOwned = true;
        Ai ai = new Ai();
        ai.dx = dx; ai.dz = dz;
        ai.cruise = Math.min(t.maxSpeed * 0.6f, 9f + w.rnd.nextFloat() * 6f);
        car.speed = ai.cruise * 0.7f;
        Character drv = new Character();
        drv.initModel(w, randomColor(w), randomColor(w), null);
        drv.vehicle = car;
        drv.pos.set(car.pos);
        car.driver = drv;
        ai.driverChar = drv;
        car.ai = ai;
        w.npcs.add(drv);
        moving++;
        return true;
    }

    private boolean spawnParked(GameWorld w, float minD, float maxD) {
        float ang = w.rnd.nextFloat() * MathUtils.PI2;
        float d = minD + w.rnd.nextFloat() * (maxD - minD);
        float x = w.player.pos.x + MathUtils.sin(ang) * d, z = w.player.pos.z + MathUtils.cos(ang) * d;
        boolean alongZ = w.rnd.nextBoolean();
        int sgn = w.rnd.nextBoolean() ? 1 : -1;
        int dx = alongZ ? 0 : sgn, dz = alongZ ? sgn : 0;
        float px, pz;
        if (alongZ) {
            px = roadCenter(x) - dz * PARK_OFF; pz = z;
            if (Math.abs(pz - roadCenter(pz)) < 12f) return false;
        } else {
            pz = roadCenter(z) + dx * PARK_OFF; px = x;
            if (Math.abs(px - roadCenter(px)) < 12f) return false;
        }
        byte tile = w.city.tileAt(px, pz);
        if (tile != CityMap.ROAD && tile != CityMap.SIDEWALK) return false;
        if (!free(w, px, pz, 6f)) return false;
        VehicleType t = VehicleType.randomTraffic(w.rnd, w.city.districtAt(px, pz));
        if (t.style == VehicleType.STYLE_BUS || t.style == VehicleType.STYLE_TRUCK) t = VehicleType.get("sedan");
        Car car = VehicleFactory.create(w, t.id, px, pz, MathUtils.atan2(dx, dz));
        car.trafficOwned = true;
        parked++;
        return true;
    }

    private Color randomColor(GameWorld w) {
        return new Color(0.2f + w.rnd.nextFloat() * 0.7f, 0.2f + w.rnd.nextFloat() * 0.6f, 0.2f + w.rnd.nextFloat() * 0.7f, 1f);
    }

    // ---------------- Despawn ----------------

    private void cull(GameWorld w) {
        moving = 0; parked = 0;
        float px = w.player.pos.x, pz = w.player.pos.z;
        for (int i = 0; i < w.vehicles.size; i++) {
            Vehicle v = w.vehicles.get(i);
            if (!(v instanceof Car)) continue;
            Car car = (Car) v;
            float dx = car.pos.x - px, dz = car.pos.z - pz;
            float d2 = dx * dx + dz * dz;
            if (car.exploded && car.wreckAge > 60f && d2 > 900f && car.driver == null) { remove(car); continue; }
            if (!car.trafficOwned || car.removed) continue;
            if (car.driver == w.player) continue;
            boolean far = d2 > DESPAWN * DESPAWN;
            if (far && w.time - car.lastUsedTime > 60f) { remove(car); continue; }
            if (car.ai != null) moving++; else parked++;
        }
    }

    private void remove(Car car) {
        car.removed = true;
        if (car.ai != null) {
            Character d = ((Ai) car.ai).driverChar;
            if (d != null && car.driver == d) d.removed = true;
        }
    }

    // ---------------- KI ----------------

    private void eject(GameWorld w, Car car, Ai ai) {
        Character d = ai.driverChar;
        car.ai = null;
        if (d == null || d.removed) return;
        if (car.driver == d) car.driver = null;
        if (d.vehicle != null) {
            d.vehicle = null;
            car.exitPosition(d.pos);
            d.pos.y = car.pos.y;
        }
        if (car.driver instanceof Player) car.trafficOwned = false;
        if (ejN < ej.length) { ej[ejN] = d; ejT[ejN] = 0; ejN++; } else d.removed = true;
    }

    private void updateEjected(GameWorld w, float dt) {
        for (int i = ejN - 1; i >= 0; i--) {
            Character c = ej[i];
            ejT[i] += dt;
            boolean done = c.removed || ejT[i] > (c.dead ? 15f : 10f);
            if (!done && !c.dead) {
                if (c.knockdownTimer > 0) c.knockdownTimer -= dt;
                else {
                    float ax = c.pos.x - w.player.pos.x, az = c.pos.z - w.player.pos.z;
                    float l = (float) Math.sqrt(ax * ax + az * az);
                    if (l < 0.1f) { ax = 1; az = 0; l = 1; }
                    c.moveWithVelocity(w, ax / l * 5.5f, az / l * 5.5f, dt);
                }
            }
            if (done) {
                c.removed = true;
                ej[i] = ej[--ejN];
                ejT[i] = ejT[ejN];
                ej[ejN] = null;
            }
        }
    }

    private void decide(GameWorld w, Ai ai, int icx, int icz, float cx, float cz, int key) {
        ai.decidedKey = key;
        int dx = ai.dx, dz = ai.dz;
        int rx = -dz, rz = dx, lx = dz, lz = -dx;
        CityMap m = w.city;
        boolean st = m.isRoad(icx + dx, icz + dz), ri = m.isRoad(icx + rx, icz + rz), le = m.isRoad(icx + lx, icz + lz);
        float ws = st ? 0.55f : 0, wr = ri ? 0.22f : 0, wl = le ? 0.23f : 0;
        float tot = ws + wr + wl;
        if (tot <= 0) { // Sackgasse: wenden
            ai.dx = -dx; ai.dz = -dz;
            return;
        }
        float r = w.rnd.nextFloat() * tot;
        if (r < ws) return; // geradeaus
        int ndx, ndz;
        if (r < ws + wr) { ndx = rx; ndz = rz; } else { ndx = lx; ndz = lz; }
        ai.turn = 1; ai.ndx = ndx; ai.ndz = ndz;
        ai.px = cx + rx * LANE + (-ndz) * LANE;
        ai.pz = cz + rz * LANE + ndx * LANE;
    }

    private void aiDrive(GameWorld w, Car car, Ai ai, float dt) {
        float px = car.pos.x, pz = car.pos.z;
        float spd = car.speed;
        int dx = ai.dx, dz = ai.dz;
        float cx, cz;
        if (dx == 0) { cx = roadCenter(px); cz = nextCenter(pz, dz); } else { cz = roadCenter(pz); cx = nextCenter(px, dx); }
        float s = dx != 0 ? (cx - px) * dx : (cz - pz) * dz;
        int icx = CityMap.cellOf(cx), icz = CityMap.cellOf(cz);
        int key = icx * 1024 + icz;
        if (ai.turn == 0 && s < 16f && key != ai.decidedKey) {
            decide(w, ai, icx, icz, cx, cz, key);
            dx = ai.dx; dz = ai.dz;
        }
        // Ziel (Pure Pursuit)
        float look = 6f + Math.min(Math.abs(spd), 12f) * 0.5f;
        float tx, tz;
        boolean turning = false;
        if (ai.turn == 1) {
            float along = (ai.px - px) * dx + (ai.pz - pz) * dz;
            if (along > look) {
                if (dx == 0) { tx = roadCenter(px) - dz * LANE; tz = pz + dz * look; }
                else { tx = px + dx * look; tz = roadCenter(pz) + dx * LANE; }
            } else {
                float rem = look - along;
                tx = ai.px + ai.ndx * rem; tz = ai.pz + ai.ndz * rem;
                turning = true;
            }
            if ((px - ai.px) * ai.ndx + (pz - ai.pz) * ai.ndz > 3f) {
                ai.dx = ai.ndx; ai.dz = ai.ndz; ai.turn = 0;
            }
        } else if (dx == 0) { tx = roadCenter(px) - dz * LANE; tz = pz + dz * look; }
        else { tx = px + dx * look; tz = roadCenter(pz) + dx * LANE; }

        float err = Character.lerpAngle(car.yaw, MathUtils.atan2(tx - px, tz - pz), 1f) - car.yaw;
        float steer = MathUtils.clamp(-err * 1.8f, -1f, 1f);

        // Zielgeschwindigkeit
        float vT = ai.cruise;
        if (s < 14f && s > 0) vT = Math.min(vT, ai.turn == 1 ? 6f : 9f);
        if (turning) vT = Math.min(vT, 6f);
        float gap = obstacle(w, car, Math.abs(spd));
        boolean blocked = false;
        if (ai.ghostT > 0) {
            ai.ghostT -= dt;
            vT = Math.min(vT, 3f);
        } else if (gap < 1e8f) {
            float allowed = gap < 2.2f ? 0f : (float) Math.sqrt(12f * (gap - 2f));
            if (allowed < vT) { vT = allowed; blocked = vT < 1f; }
        }
        if (blocked && Math.abs(spd) < 0.8f) {
            ai.blockedT += dt;
            if (ai.honkCd > 0) ai.honkCd -= dt;
            if (ai.blockedT > 1.8f && ai.honkCd <= 0) {
                ai.honkCd = 4f;
                float ddx = car.pos.x - w.player.pos.x, ddz = car.pos.z - w.player.pos.z;
                car.honk(ddx * ddx + ddz * ddz < 900f);
            }
            if (ai.blockedT > 7f) { ai.ghostT = 4f; ai.blockedT = 0; }
        } else {
            ai.blockedT = Math.max(0, ai.blockedT - dt);
            if (ai.honkCd > 0) ai.honkCd -= dt;
        }
        // Festgefahren?
        if (!blocked && vT > 2f && Math.abs(spd) < 0.4f) ai.stuckT += dt; else ai.stuckT = Math.max(0, ai.stuckT - dt);
        if (ai.stuckT > 2.5f) {
            ai.stuckT = 0; ai.revT = 1.6f; ai.revSteer = w.rnd.nextBoolean() ? 1f : -1f;
            if (++ai.stuckCount > 4) {
                float ddx = car.pos.x - w.player.pos.x, ddz = car.pos.z - w.player.pos.z;
                if (ddx * ddx + ddz * ddz > 3600f) { remove(car); return; }
            }
        }
        float throttle;
        boolean hb = false;
        if (ai.revT > 0) {
            ai.revT -= dt;
            throttle = -0.8f; steer = ai.revSteer;
        } else {
            float e = vT - spd;
            throttle = e > 0 ? MathUtils.clamp(e * 0.5f, 0f, 1f) : MathUtils.clamp(e * 0.25f, -1f, 0f);
            hb = vT < 0.1f && Math.abs(spd) < 2.5f;
        }
        car.drive(w, throttle, steer, hb, dt);
    }

    /** Freier Abstand (m, Stossstange zu Hindernis) vor dem Auto, 1e9 = frei. */
    private float obstacle(GameWorld w, Car car, float spd) {
        float px = car.pos.x, pz = car.pos.z, fx = car.forwardX(), fz = car.forwardZ();
        float look = 5f + spd * 1.5f;
        float best = 1e9f;
        float half = car.width * 0.5f, hl = car.length * 0.5f;
        for (int i = 0; i < w.vehicles.size; i++) {
            Vehicle o = w.vehicles.get(i);
            if (o == car || o.removed || o instanceof Car == false) continue;
            float rx = o.pos.x - px, rz = o.pos.z - pz;
            if (Math.abs(rx) > look + 12f || Math.abs(rz) > look + 12f) continue;
            float f = rx * fx + rz * fz;
            if (f <= 0) continue;
            float lat = Math.abs(rx * fz - rz * fx);
            float ofx = o.forwardX(), ofz = o.forwardZ();
            float dot = Math.abs(fx * ofx + fz * ofz), sn = (float) Math.sqrt(Math.max(0f, 1f - dot * dot));
            float extF = dot * o.length * 0.5f + sn * o.width * 0.5f;
            float extL = dot * o.width * 0.5f + sn * o.length * 0.5f;
            float gap = f - hl - extF;
            if (gap > look) continue;
            float thr = o.driver == null ? half + extL * 0.6f - 0.2f : half + extL + 0.15f;
            if (lat < thr && gap < best) best = Math.max(gap, 0f);
        }
        for (int i = 0; i < w.npcs.size; i++) {
            Character c = w.npcs.get(i);
            if (c.vehicle != null || c.removed || c.dead) continue;
            float gp = footGap(car, c, fx, fz, look, half, hl);
            if (gp < best) best = gp;
        }
        Player p = w.player;
        if (p.vehicle == null && !p.dead) {
            float gp = footGap(car, p, fx, fz, look, half, hl);
            if (gp < best) best = gp;
        }
        return best;
    }

    private float footGap(Car car, Character c, float fx, float fz, float look, float half, float hl) {
        float rx = c.pos.x - car.pos.x, rz = c.pos.z - car.pos.z;
        if (Math.abs(rx) > look + 2f || Math.abs(rz) > look + 2f) return 1e9f;
        float f = rx * fx + rz * fz;
        if (f <= 0) return 1e9f;
        float lat = Math.abs(rx * fz - rz * fx);
        if (lat > half + 0.8f) return 1e9f;
        float gap = f - hl - c.radius;
        return gap > look ? 1e9f : Math.max(gap, 0f);
    }

    // ---------------- Kollisionen ----------------

    private void collisions(GameWorld w, Player pl) {
        Array<Vehicle> list = w.vehicles;
        for (int i = 0; i < list.size; i++) {
            Vehicle a = list.get(i);
            if (!(a instanceof Car) || a.removed) continue;
            Car ca = (Car) a;
            for (int j = i + 1; j < list.size; j++) {
                Vehicle b = list.get(j);
                if (!(b instanceof Car) || b.removed) continue;
                float dx = a.pos.x - b.pos.x, dz = a.pos.z - b.pos.z;
                float rr = (a.length + b.length) * 0.5f + 0.5f;
                if (dx * dx + dz * dz > rr * rr || Math.abs(a.pos.y - b.pos.y) > 2.5f) continue;
                Car.collide(ca, (Car) b);
            }
            if (Math.abs(ca.speed) > 2.5f && !ca.dead) hitCharacters(w, ca, pl);
        }
    }

    private void hitCharacters(GameWorld w, Car car, Player pl) {
        float sign = car.speed >= 0 ? 1f : -1f;
        float fx = car.forwardX() * sign, fz = car.forwardZ() * sign;
        float hl = car.length * 0.5f, hw = car.width * 0.5f;
        if (pl.vehicle == null && !pl.dead) hitOne(w, car, pl, fx, fz, hl, hw);
        for (int i = 0; i < w.npcs.size; i++) {
            Character c = w.npcs.get(i);
            // Fussgänger (Unterklassen) behandeln ihre Autokollision selbst.
            if (c.getClass() != Character.class || c.vehicle != null || c.dead || c.removed) continue;
            hitOne(w, car, c, fx, fz, hl, hw);
        }
    }

    private void hitOne(GameWorld w, Car car, Character c, float fx, float fz, float hl, float hw) {
        if (c.knockdownTimer > 0) return;
        float rx = c.pos.x - car.pos.x, rz = c.pos.z - car.pos.z;
        if (rx * rx + rz * rz > 36f) return;
        float f = rx * fx + rz * fz;
        float lat = rx * fz - rz * fx;
        if (Math.abs(f) > hl + c.radius || Math.abs(lat) > hw + c.radius) return;
        if (c.pos.y > car.pos.y + 1.8f) return;
        float sp = Math.abs(car.speed);
        c.damage(sp * 3f, car.driver != null ? car.driver : car);
        c.knockdownTimer = 2.5f;
        c.vel.x += fx * sp * 0.6f; c.vel.z += fz * sp * 0.6f; c.vel.y = 3f;
        car.speed *= 0.9f;
        if (car.driver == w.player) w.reportCrime("hit_and_run", c.pos, 1);
        if (c.dead && c != w.player) w.onActorKilled(c, car.driver != null ? car.driver : car);
    }
}
