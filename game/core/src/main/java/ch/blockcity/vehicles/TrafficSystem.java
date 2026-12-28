package ch.blockcity.vehicles;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.city.RoadFollower;
import ch.blockcity.city.RoadNetwork;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Player;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.npc.PedestrianSystem;
import ch.blockcity.netz.FremdAuto;
import ch.blockcity.netz.Netz;
import ch.blockcity.npc.Aussehen;
import ch.blockcity.npc.Rolle;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.systems.GameSystem;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;

/**
 * Stadtverkehr: KI-Autos auf dem Strassenraster (Rechtsverkehr, Abbiegen an Kreuzungen, Abstand halten),
 * parkierte Autos, Spawn/Despawn um den Spieler, Auto-gegen-Auto- und Auto-gegen-Fussgänger-Kollisionen.
 * Allokationsfrei im Update (ausser beim Spawnen).
 */
public class TrafficSystem implements GameSystem {
    private static final float LANE = RoadNetwork.LANE, PARK_OFF = 3.7f;
    private static final int MAX_MOVING_BASE = 24, MAX_PARKED_BASE = 18;
    private static int maxMoving() { return Math.max(6, Math.round(MAX_MOVING_BASE * ch.blockcity.ui.Settings.trafficScale())); }
    private static int maxParked() { return Math.max(4, Math.round(MAX_PARKED_BASE * ch.blockcity.ui.Settings.trafficScale())); }
    private static final float DESPAWN = 280f, SPAWN_MIN = 110f, SPAWN_MAX = 220f;

    /** KI-Zustand eines Autos. */
    static final class Ai {
        Character driverChar;
        final RoadFollower fol = new RoadFollower();
        float cruise, reattachT;
        float blockedT, ghostT, honkCd, stuckT, revT, revSteer;
        int stuckCount;
        /** Läuft nach einem Blechschaden mit mir: danach steigt der Fahrer aus. */
        float wut = -1f;
        /** So lange rast er davon. */
        float eile;
    }

    private float spawnT, cullT, time;
    private boolean first = true;
    private int moving, parked;
    private boolean alt;
    /** Mein Teil am Verkehr, wenn Mitspieler in der Nähe fahren. */
    private float anteil = 1, anteilT;

    // Ausgestiegene Fahrer
    private final Character[] ej = new Character[24];
    private final float[] ejT = new float[24];
    private int ejN;

    @Override
    public void update(GameWorld w, float dt) {
        if (dt > 0.1f) dt = 0.1f;
        time += dt;
        Player pl = w.player;
        anWagen(w, pl);
        if (first) {
            first = false;
            for (int i = 0; i < 60 && moving < maxMoving() - 4; i++) spawnMoving(w, 30f, 200f);
            for (int i = 0; i < 40 && parked < maxParked() - 4; i++) spawnParked(w, 15f, 200f);
        }
        spawnT -= dt;
        if ((anteilT -= dt) <= 0) { anteilT = .5f; anteil = Netz.anteil(230); }
        if (spawnT <= 0 && !ch.blockcity.minigames.Minigames.zombieActive) { // [MINIGAMES] kein neuer Verkehr im Zombie-Modus
            spawnT = 0.3f;
            alt = !alt;
            if (alt && moving < Math.ceil(maxMoving() * anteil)) spawnMoving(w, SPAWN_MIN, SPAWN_MAX);
            else if (parked < Math.ceil(maxParked() * anteil)) spawnParked(w, SPAWN_MIN, SPAWN_MAX);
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
            if (ai.wut > 0 && blechschaden(w, car, ai, dt)) continue;
            if (ai.eile > 0) ai.eile -= dt;
            aiDrive(w, car, ai, dt);
            d.pos.set(car.pos);
        }

        collisions(w, pl);
        updateEjected(w, dt);
        if (pl.knockdownTimer > 0 && pl.vehicle == null && !pl.dead) pl.knockdownTimer -= dt;
    }

    private final RoadNetwork.Hit hit = new RoadNetwork.Hit();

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
        CityMap city = w.city;
        RoadNetwork net = city.roads;
        if (net == null || !net.randomPointNear(w.player.pos.x, w.player.pos.z, minD, maxD, w.rnd, hit)) return false;
        float len = net.eLen[hit.edge];
        if (len < 24f || hit.s < 10f || hit.s > len - 10f) return false;
        int dir = w.rnd.nextBoolean() ? 0 : 1;
        float tx = dir == 0 ? hit.tx : -hit.tx, tz = dir == 0 ? hit.tz : -hit.tz;
        float px = hit.x - tz * LANE, pz = hit.z + tx * LANE;
        if (!CityMap.roadTile(city.tileAt(px, pz))) return false;
        if (!free(w, px, pz, 9f) || Netz.freundSieht(px, pz, 80, 190)) return false;
        VehicleType t = VehicleType.randomTraffic(w.rnd, city.districtAt(px, pz));
        Car car = VehicleFactory.create(w, t.id, px, pz, MathUtils.atan2(tx, tz));
        car.trafficOwned = true;
        Ai ai = new Ai();
        ai.fol.attachAt(net, hit, dir);
        ai.cruise = Math.min(t.maxSpeed * 0.6f, 9f + w.rnd.nextFloat() * 6f);
        car.speed = Math.min(ai.cruise, net.eSpeed[hit.edge]) * 0.7f;
        setzeFahrer(w, car, ai);
        return true;
    }

    /** Der Fahrer ist im Auto nicht zu sehen und braucht darum noch kein Aussehen. */
    private void setzeFahrer(GameWorld w, Car car, Ai ai) {
        Character drv = new Character();
        drv.vehicle = car;
        drv.pos.set(car.pos);
        car.driver = drv;
        ai.driverChar = drv;
        car.ai = ai;
        w.npcs.add(drv);
        moving++;
    }

    /** Ein ausgestiegener Fahrer kommt zurück und fährt weiter. */
    public boolean einsteigen(GameWorld w, Car car) {
        RoadNetwork net = w.city.roads;
        Ai ai = new Ai();
        if (net == null || car.dead || car.driver != null || !ai.fol.attach(net, car.pos.x, car.pos.z, car.forwardX(), car.forwardZ(), 60f)) return false;
        ai.cruise = 10f + w.rnd.nextFloat() * 3f; ai.eile = 3f;
        setzeFahrer(w, car, ai);
        AudioSystem.playAt("door", car.pos, 0.6f);
        return true;
    }

    /** Ich habe ihn gerammt: er bremst, hupt und steigt dann aus. Manche fahren lieber davon. */
    private boolean blechschaden(GameWorld w, Car car, Ai ai, float dt) {
        ai.wut -= dt;
        car.drive(w, 0f, 0f, true, dt);
        ai.driverChar.pos.set(car.pos);
        if (ai.wut > 0) return true;
        ai.wut = -1f;
        PedestrianSystem ps = w.system(PedestrianSystem.class);
        float dx = car.pos.x - w.player.pos.x, dz = car.pos.z - w.player.pos.z;
        if (ps == null || w.wantedLevel > 0 || dx * dx + dz * dz > 60f * 60f || w.rnd.nextFloat() < 0.35f) { ai.eile = 9f; return false; }
        Character d = ai.driverChar;
        car.ai = null; car.driver = null; d.vehicle = null;
        car.exitPosition(d.pos);
        car.lastUsedTime = w.time;
        ps.aussteigen(w, d, car).aergern(car);
        AudioSystem.playAt("door", car.pos, 0.7f);
        ps.vorfall(car.pos.x, car.pos.z);
        return true;
    }

    private boolean spawnParked(GameWorld w, float minD, float maxD) {
        CityMap city = w.city;
        RoadNetwork net = city.roads;
        if (net == null || !net.randomPointNear(w.player.pos.x, w.player.pos.z, minD, maxD, w.rnd, hit)) return false;
        float len = net.eLen[hit.edge];
        if (len < 28f || hit.s < 12f || hit.s > len - 12f || net.eBridge[hit.edge]) return false;
        float side = w.rnd.nextBoolean() ? 1f : -1f;
        float tx = hit.tx * side, tz = hit.tz * side; // Fahrtrichtung dieser Seite, rechts = parkiert
        float off = net.eWidth[hit.edge] * 0.5f - 0.45f - 0.9f;
        float px = hit.x - tz * off, pz = hit.z + tx * off;
        byte tile = city.tileAt(px, pz);
        if (tile != CityMap.ROAD && tile != CityMap.SIDEWALK) return false;
        int cx=CityMap.cellOf(px), cz=CityMap.cellOf(pz);
        for (int i=-1;i<=1;i++) for(int j=-1;j<=1;j++)
            if (city.tile(cx+i,cz+j)==CityMap.EINFAHRT) return false;
        if (!free(w, px, pz, 6f) || Netz.freundSieht(px, pz, 80, 190)) return false;
        VehicleType t = VehicleType.randomTraffic(w.rnd, city.districtAt(px, pz));
        if (t.style == VehicleType.STYLE_BUS || t.style == VehicleType.STYLE_TRUCK) t = VehicleType.get("sedan");
        Car car = VehicleFactory.create(w, t.id, px, pz, MathUtils.atan2(tx, tz));
        car.trafficOwned = true;
        parked++;
        return true;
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
            if (far && w.time - car.lastUsedTime > 60f) { Netz.abgeben(car, 230); remove(car); continue; }
            // Zu zweit am gleichen Ort wäre es doppelt so voll: ausser Sicht räume ich meinen Überschuss weg
            if (anteil < .99f && d2 > 60 * 60 && (car.ai != null ? moving >= Math.ceil(maxMoving() * anteil) + 2 : parked >= Math.ceil(maxParked() * anteil) + 2) && w.time - car.lastUsedTime > 60f
                    && !w.camera.cam.frustum.sphereInFrustum(car.pos.x, car.pos.y + 1, car.pos.z, 4) && !Netz.freundSieht(car.pos.x, car.pos.z, 60, 200)) { remove(car); continue; }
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
        PedestrianSystem ps = w.system(PedestrianSystem.class);
        if (!d.dead && ps != null) {
            boolean geklaut = car.driver == w.player || car.driver instanceof ch.blockcity.netz.Mitspieler;
            ch.blockcity.npc.Pedestrian p = ps.aussteigen(w, d, car);
            if (geklaut) p.beklaut(); else p.startFlee(car.pos.x, car.pos.z, 8f);
            return;
        }
        d.anziehen(Aussehen.fuer(w, Rolle.PASSANT, w.rnd));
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

    private void aiDrive(GameWorld w, Car car, Ai ai, float dt) {
        float px = car.pos.x, pz = car.pos.z;
        float spd = car.speed;
        RoadNetwork net = w.city.roads;
        RoadFollower f = ai.fol;
        ai.reattachT -= dt;
        if (!f.attached() || ai.reattachT <= 0f) {
            ai.reattachT = 2.5f;
            boolean off = !f.attached();
            if (!off) {
                net.sample(f.edge, f.dir, f.s, hit);
                float dx = hit.x - px, dz = hit.z - pz;
                off = dx * dx + dz * dz > 14f * 14f;
            }
            if (off && !f.attach(net, px, pz, car.forwardX(), car.forwardZ(), 60f)) {
                float ddx = px - w.player.pos.x, ddz = pz - w.player.pos.z;
                if (ddx * ddx + ddz * ddz > 3600f) { remove(car); return; }
                car.drive(w, 0f, 0f, true, dt);
                return;
            }
        }
        f.update(net, px, pz, w.rnd, false, 0f, 0f);
        float look = 6f + Math.min(Math.abs(spd), 12f) * 0.5f;
        f.target(net, look, LANE);
        float tx = f.tx, tz = f.tz;
        float rem = f.remaining(net);
        boolean turning = f.curve > 0.5f;
        float err = Character.lerpAngle(car.yaw, MathUtils.atan2(tx - px, tz - pz), 1f) - car.yaw;
        float steer = MathUtils.clamp(-err * 1.8f, -1f, 1f);

        // Zielgeschwindigkeit
        float vT = Math.min(ai.cruise, net.eSpeed[f.edge]) * (ai.eile > 0 ? 1.5f : 1f);
        vT /= 1f + f.curve * 2.0f;
        vT = Math.max(vT, Math.min(ai.cruise, 4.5f));
        if (rem < 14f) vT = Math.min(vT, f.curve > 0.4f ? 6f : 9f);
        if (turning) vT = Math.min(vT, 6f);
        float gap = obstacle(w, car, Math.abs(spd));
        boolean blocked = false;
        if (ai.ghostT > 0) {
            ai.ghostT -= dt;
            vT = Math.min(vT, 3f);
            if (gap < 1.4f) vT = 0f; // auch beim Aufloesen eines Staus nie in ein anderes Auto hineinfahren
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
            if (ai.blockedT > 4f + (System.identityHashCode(car) & 3)) { // Stau/Gegenverkehr auf der Kreuzung aufloesen
                ai.blockedT = 0;
                float ddx = car.pos.x - w.player.pos.x, ddz = car.pos.z - w.player.pos.z;
                if (ddx * ddx + ddz * ddz > 50f * 50f) { remove(car); return; }
                ai.revT = 1.4f; ai.revSteer = w.rnd.nextBoolean() ? 1f : -1f; ai.ghostT = 3f;
            }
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
            if (o == car || o.removed || !(o instanceof Car) && !(o instanceof ch.blockcity.netz.Geist)) continue;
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
                if (!(b instanceof Car) || b.removed || a instanceof FremdAuto && b instanceof FremdAuto || a.zug == b || b.zug == a) continue;
                float dx = a.pos.x - b.pos.x, dz = a.pos.z - b.pos.z;
                float rr = (a.length + b.length) * 0.5f + 0.5f;
                if (dx * dx + dz * dz > rr * rr || Math.abs(a.pos.y - b.pos.y) > (ca.stAir || ((Car) b).stAir ? 1.25f : 2.5f)) continue;
                if (Autopilot.faehrt(ca) || Autopilot.faehrt((Car) b)) continue; // auf Schienen komme ich an allen vorbei
                float wucht = Car.collide(ca, (Car) b);
                if (wucht > 1 && Netz.inst != null) { if (a instanceof FremdAuto f && b.driver == pl) Netz.inst.umfeld.gestossen(f); else if (b instanceof FremdAuto f && a.driver == pl) Netz.inst.umfeld.gestossen(f); }
                // Was unter die Ketten kommt, geht kaputt
                if (wucht > 1.5f && ca.panzer() != ((Car) b).panzer()) { Car opfer = ca.panzer() ? (Car) b : ca, pz = ca.panzer() ? ca : (Car) b; if (Math.abs(pz.speed) > 1.5f) opfer.damage(30f + wucht * 25f, pz.driver != null ? pz.driver : pz); }
                if (wucht > 3f && (ca.driver == pl || ((Car) b).driver == pl)) gerammt(w, ca.driver == pl ? (Car) b : ca);
            }
            if (Math.abs(ca.speed) > 2.5f && !ca.dead && !ca.display) hitCharacters(w, ca, pl);
        }
    }

    private float unfallPause;
    /** Für die Prüfläufe: tut so, als hätte ich dieses Auto gerammt. */
    public void debugRammen(GameWorld w, Car opfer) { unfallPause = 0; gerammt(w, opfer); }

    private void gerammt(GameWorld w, Car opfer) {
        if (opfer.ai == null || opfer.dead || opfer.police || time < unfallPause) return;
        Ai ai = (Ai) opfer.ai;
        if (ai.wut > 0 || ai.eile > 0) return;
        unfallPause = time + 6f;
        ai.wut = 1.4f;
        opfer.honk(true);
    }

    private void hitCharacters(GameWorld w, Car car, Player pl) {
        float sign = car.speed >= 0 ? 1f : -1f;
        float fx = car.forwardX() * sign, fz = car.forwardZ() * sign;
        float hl = car.length * 0.5f, hw = car.width * 0.5f;
        if (pl.vehicle == null && !pl.dead) hitOne(w, car, pl, fx, fz, hl, hw);
        if (car instanceof FremdAuto) return; // alle anderen fährt er auf seinem eigenen Gerät um
        for (int i = 0; i < w.npcs.size; i++) {
            Character c = w.npcs.get(i);
            // Fussgänger (Unterklassen) behandeln ihre Autokollision selbst.
            if (c.getClass() != Character.class && !(c instanceof ch.blockcity.netz.Mitspieler && car.driver == pl) || c.vehicle != null || c.dead || c.removed) continue;
            hitOne(w, car, c, fx, fz, hl, hw);
        }
    }

    private static final com.badlogic.gdx.math.Vector2 schub = new com.badlogic.gdx.math.Vector2();
    /** Wie weit ein Kreis aus dem Umriss eines Fahrzeugs hinaus muss. Der Umriss ist ein Rechteck, von hinten bis vorn in Fahrtrichtung. */
    private static boolean raus(Vehicle v, float hinten, float vorn, float breite, float x, float z, float r) {
        float fx = v.forwardX(), fz = v.forwardZ(), mitte = (vorn + hinten) * .5f, hl = (vorn - hinten) * .5f, hw = breite * .5f;
        float rx = x - v.pos.x, rz = z - v.pos.z, f = rx * fx + rz * fz - mitte, q = rx * fz - rz * fx;
        float df = Math.max(0, Math.abs(f) - hl), dq = Math.max(0, Math.abs(q) - hw), d = (float) Math.sqrt(df * df + dq * dq);
        if (d >= r) return false;
        float vf = 0, vq = 0;
        if (d > 1e-3f) { float k = (r - d) / d; vf = df * k * Math.signum(f); vq = dq * k * Math.signum(q); }
        else if (hw - Math.abs(q) < hl - Math.abs(f)) vq = (hw - Math.abs(q) + r) * (q < 0 ? -1 : 1);
        else vf = (hl - Math.abs(f) + r) * (f < 0 ? -1 : 1);
        schub.set(fx * vf + fz * vq, fz * vf - fx * vq);
        return true;
    }

    /** Rumpf eines Flugzeugs oder Helis, der Heckausleger des Helis ist schmal. */
    private static boolean rumpf(Vehicle v, float x, float z, float r) {
        float hl = v.length * .5f;
        if (!(v instanceof ch.blockcity.aircraft.Helicopter)) return raus(v, -hl, hl, v.width, x, z, r);
        return raus(v, -hl * .35f, hl * .6f, v.width, x, z, r) || raus(v, -hl, -hl * .35f, 0.6f, x, z, r);
    }

    /** Zu Fuss laufe ich um Autos, Töffs, Boote und Flugzeuge herum statt hindurch. Auch mein Auto fährt nicht durch ein Flugzeug. */
    private static void anWagen(GameWorld w, Player pl) {
        if (pl.dead || w.city.innen != null && w.city.innen.drin(pl.pos)) return;
        Car meins = pl.vehicle instanceof Car c ? c : null;
        if (pl.vehicle != null && meins == null) return;
        for (int i = 0; i < w.vehicles.size; i++) {
            Vehicle v = w.vehicles.get(i);
            if (v == meins || v.removed || Math.abs(v.speed) > 4) continue;
            float rx = pl.pos.x - v.pos.x, rz = pl.pos.z - v.pos.z, weit = v.length * .5f + 8;
            if (rx * rx + rz * rz > weit * weit) continue;
            float unten = v instanceof ch.blockcity.aircraft.Aircraft a ? a.pos.y - a.gearH : v.pos.y, y = pl.pos.y - unten;
            if (v.isAircraft()) {
                if (y > 2f || y < -1.6f || v.isAircraftAirborne()) continue;
                if (meins == null) { if (rumpf(v, pl.pos.x, pl.pos.z, pl.radius)) { pl.pos.x += schub.x; pl.pos.z += schub.y; w.city.resolveCircle(pl.pos, pl.radius, null); } continue; }
                float r = meins.bumperRadius(), o = Math.max(0, meins.length * .5f - r);
                for (int k = -1; k <= 1; k++) if (rumpf(v, meins.pos.x + meins.forwardX() * o * k, meins.pos.z + meins.forwardZ() * o * k, r)) {
                    meins.pos.x += schub.x; meins.pos.z += schub.y;
                    schub.nor();
                    float vx = meins.worldVx(), vz = meins.worldVz(), an = vx * schub.x + vz * schub.y;
                    if (an < 0) meins.setWorldVel(vx - 1.2f * an * schub.x, vz - 1.2f * an * schub.y);
                }
            } else if (meins == null && y <= 1.2f && y >= -1.6f && raus(v, -v.length * .5f, v.length * .5f, v.width, pl.pos.x, pl.pos.z, pl.radius)) {
                pl.pos.x += schub.x; pl.pos.z += schub.y;
                w.city.resolveCircle(pl.pos, pl.radius, null);
            }
        }
    }

    private void hitOne(GameWorld w, Car car, Character c, float fx, float fz, float hl, float hw) {
        if (c.knockdownTimer > 0 || Autopilot.faehrt(car)) return; // die Leute springen zur Seite
        float rx = c.pos.x - car.pos.x, rz = c.pos.z - car.pos.z;
        if (rx * rx + rz * rz > 36f) return;
        float f = rx * fx + rz * fz;
        float lat = rx * fz - rz * fx;
        if (Math.abs(f) > hl + c.radius || Math.abs(lat) > hw + c.radius) return;
        if (c.pos.y > car.pos.y + 1.8f || car.pos.y > c.pos.y + 1.5f) return;
        float sp = Math.abs(car.speed);
        c.damage(sp * 3f, car.driver != null ? car.driver : car);
        c.knockdownTimer = 2.5f;
        c.vel.x += fx * sp * 0.6f; c.vel.z += fz * sp * 0.6f; c.vel.y = 3f;
        car.speed *= 0.9f;
        if (car.driver == w.player) w.reportCrime("hit_and_run", c.pos, 1);
        if (c.dead && c != w.player) w.onActorKilled(c, car.driver != null ? car.driver : car);
    }
}
