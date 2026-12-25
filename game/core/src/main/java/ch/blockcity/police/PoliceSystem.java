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


/** Polizeieinheiten: Streifenwagen, Fusstruppen, Strassensperren, Helikopter, Verhaftung. */
public class PoliceSystem implements GameSystem {
    private static final int[] CARS = {0, 1, 2, 3, 4, 5};
    private static final int[] FOOT = {0, 2, 3, 4, 6, 7};

    /** Zustand eines Streifenwagens. */
    static final class PCar {
        Vehicle v;
        Officer driver;
        boolean roadblock, gone;
        float schussT = 4f, reverseT, stuckT, ramCd, steerMem, headT, heading, wreckT, checkX, checkZ, checkT = 0.6f, steer;
        boolean hasHeading;
        Material sl, sr;
        ModelInstance bar; // nur falls das Modell kein eigenes Blaulicht hat
    }

    private final GameWorld world;
    private final Array<Officer> officers = new Array<>();
    private final Array<PCar> cars = new Array<>();
    public PoliceHeli heli;
    /** Nach einem Abschuss dauert es, bis der nächste Helikopter kommt. */
    public float heliPause;
    private WantedSystem ws;
    private float spawnTimer = 2f, roadblockTimer = 8f, idleTimer, arrestTimer;
    /** Ausgeschaltete Polizisten seit der letzten Verschnaufpause. */
    private int gefallen;
    /** Mein Teil der Einheiten, wenn mehrere von uns am gleichen Ort sind. */
    private float anteil = 1;
    private final Vector3 tmp = new Vector3(), refPos = new Vector3();

    public PoliceSystem(GameWorld w) {
        world = w;
        PoliceModels.ensure(w.models);
    }

    /**
     * Ich habe einen Polizisten ausgeschaltet. Ersatz kommt nicht sofort, und nach jeder besiegten Welle sammelt sich
     * die Polizei neu. Vorher rückte so schnell Nachschub an, dass die Gegner unsterblich wirkten.
     */
    void verlust(GameWorld w) {
        gefallen++;
        spawnTimer = Math.max(spawnTimer, 3.5f);
        if (gefallen < 5 + w.wantedLevel) return;
        gefallen = 0;
        spawnTimer = 22f - 2f * w.wantedLevel;
        w.toast("Welle geschafft! Die Polizei sammelt sich neu.", 3.5f, new Color(0.6f, 1f, 0.6f, 1));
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
        if (stars < 5) { armeeDa = false; panzerZeit = 14f; }
        else if (!p.dead) {
            if (!armeeDa) { armeeDa = true; w.toast("Die Armee rückt aus!", 4f, new Color(1f, 0.45f, 0.35f, 1)); }
            if (ws.contact && (panzerZeit -= dt) <= 0) { panzerZeit = 8f; if (!panzerDa()) { spawnCar(w, "panzer"); if (panzerDa()) { panzerZeit = 45f; w.toast("Panzer im Anmarsch!", 3f, new Color(1f, 0.45f, 0.35f, 1)); } } }
        }
        if (stars == 0) gefallen = 0;
        anteil = ch.blockcity.netz.Netz.anteil(130);
        if (stars > 0 && !p.dead) {
            spawnTimer -= dt;
            roadblockTimer -= dt;
            if (spawnTimer <= 0) {
                spawnTimer = 1.6f;
                balance(w, stars);
            }
            if (stars >= 3 && ws.contact && roadblockTimer <= 0) {
                roadblockTimer = 24f - 3f * stars;
                trySpawnRoadblock(w);
            }
            if (heliPause > 0) heliPause -= dt;
            if (stars >= 5 && heli == null && heliPause <= 0) {
                float a = w.rnd.nextFloat() * MathUtils.PI2;
                heli = new PoliceHeli(w, ws.targetX + MathUtils.cos(a) * 220f, ws.targetZ + MathUtils.sin(a) * 220f);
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
            if (o.update(w, dt, stars)) { if (o.ziel == p) arrested = true; else ch.blockcity.netz.Netz.verhaften(o.ziel); }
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

    private boolean armeeDa;
    private float panzerZeit = 14f;
    private boolean panzerDa() { for (int i = 0; i < cars.size; i++) if (cars.get(i).v instanceof Car c && c.panzer() && !c.exploded) return true; return false; }
    /** Wie viele Einheiten der Armee unterwegs sind, für die Prüfläufe: Soldaten, Geländewagen, Panzer. */
    public String armee() { int s = 0, g = 0, z = 0; for (Officer o : officers) if (o.soldat && !o.dead) s++; for (PCar c : cars) if (c.v instanceof Car a && a.type != null) { if (a.panzer()) z++; else if (a.type.id.equals("armee")) g++; } return s + " Soldaten, " + g + " Geländewagen, " + z + " Panzer, " + cars.size + " Wagen, " + officers.size + " Leute"; }

    private boolean shouldDespawn(GameWorld w, float x, float z, int stars, float ttl, boolean block) {
        if (ttl <= 0) return true;
        float dx = x - w.player.pos.x, dz = z - w.player.pos.z;
        float d2 = dx * dx + dz * dz;
        if (d2 > 260f * 260f) return true;
        // ohne Sichtkontakt: weit entfernte, unsichtbare Einheiten wegräumen
        if (stars > 0 && ws != null && !ws.contact && !block && d2 > 150f * 150f && !visible(w, x, 1f, z, 2f)) return true;
        if (stars == 0 && ch.blockcity.netz.Netz.gesuchtNah(x, z, 110)) return false;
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
        boolean full = ws.contact;
        int wantCars = full ? CARS[stars] : (CARS[stars] + 1) / 2, wantFoot = full ? FOOT[stars] : (FOOT[stars] + 1) / 2;
        if (anteil < .99f) { wantCars = Math.max(1, Math.round(wantCars * (anteil + .15f))); wantFoot = Math.round(wantFoot * (anteil + .15f)); }
        if (cars.size < 9 && activeCars < wantCars) { spawnCar(w, stars >= 5 && w.rnd.nextFloat() < 0.6f ? "armee" : "police"); return; }
        if (foot < wantFoot) spawnOfficer(w);
    }

    private void spawnOfficer(GameWorld w) {
        Player p = w.player;
        for (int t = 0; t < 12; t++) {
            refPos.set(ws.targetX, p.pos.y, ws.targetZ);
            if (!w.city.randomSidewalkNear(tmp, refPos, 110f, w.rnd)) continue;
            float dx = tmp.x - p.pos.x, dz = tmp.z - p.pos.z;
            float d2 = dx * dx + dz * dz;
            if (d2 < 60f * 60f || d2 > 150f * 150f) continue;
            if (visible(w, tmp.x, 1f, tmp.z, 1f) && d2 < 120f * 120f) continue;
            if (inPath(w, tmp.x, tmp.z)) continue;
            Officer o = w.wantedLevel >= 5 && w.rnd.nextFloat() < 0.6f ? new Officer().initSoldat(w) : new Officer().init(w);
            o.placeAt(w, tmp.x, tmp.z);
            o.yaw = MathUtils.atan2(-dx, -dz);
            officers.add(o);
            w.npcs.add(o);
            return;
        }
    }

    private Vehicle makeCar(GameWorld w, float x, float z, float yaw) { return makeCar(w, "police", x, z, yaw); }
    private Vehicle makeCar(GameWorld w, String art, float x, float z, float yaw) {
        Car car = ch.blockcity.vehicles.VehicleFactory.create(w, art, x, z, yaw);
        if (car == null) {
            car = new Car();
            car.modelName = "police_car";
            car.initModel(w, null);
            car.maxSpeed = 40f; car.accel = 16f; car.turnRate = 2.3f;
            car.length = PoliceModels.CAR_L; car.width = PoliceModels.CAR_W;
            car.maxHealth = car.health = 750f;
        }
        car.police = true;
        if (art.equals("police")) car.displayName = "Streifenwagen";
        car.turmYaw = yaw;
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
            if (v instanceof Car a && a.type != null && !a.type.siren) { cars.add(c); return c; } // die Armee fährt ohne Blaulicht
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

    private final ch.blockcity.city.RoadNetwork.Hit hit = new ch.blockcity.city.RoadNetwork.Hit();

    private void spawnCar(GameWorld w, String art) {
        Player p = w.player;
        CityMap city = w.city;
        for (int t = 0; t < 16; t++) {
            if (city.roads == null || !city.roads.randomPointNear(ws.targetX, ws.targetZ, 80f, 150f, w.rnd, hit)) continue;
            float x = hit.x, z = hit.z;
            float r = (float) Math.sqrt((x - p.pos.x) * (x - p.pos.x) + (z - p.pos.z) * (z - p.pos.z));
            if (r < 100f || inPath(w, x, z)) continue;
            if (city.tileAt(x, z) == CityMap.BRIDGE && r > 100f) continue;
            if (r < 130f && visible(w, x, 1.5f, z, 3f)) continue;
            if (nearVehicle(w, x, z, 7f)) continue;
            float sg = (hit.tx * (p.pos.x - x) + hit.tz * (p.pos.z - z)) >= 0 ? 1f : -1f;
            float yaw = MathUtils.atan2(hit.tx * sg, hit.tz * sg);
            x += -hit.tz * sg * 1.6f; z += hit.tx * sg * 1.6f; // rechte Spur
            Vehicle v = makeCar(w, art, x, z, yaw);
            PCar c = track(w, v);
            Officer drv = art.equals("police") ? new Officer().init(w) : new Officer().initSoldat(w);
            drv.pos.set(v.pos);
            drv.vehicle = v;
            v.driver = drv;
            c.driver = drv;
            officers.add(drv);
            w.npcs.add(drv);
            return;
        }
    }

    /** true, wenn (x,z) ungefähr vor dem fahrenden Spieler liegt (keine Spawns direkt im Weg). */
    private boolean inPath(GameWorld w, float x, float z) {
        Player p = w.player;
        float vx, vz;
        if (p.vehicle != null) { vx = MathUtils.sin(p.vehicle.yaw) * p.vehicle.speed; vz = MathUtils.cos(p.vehicle.yaw) * p.vehicle.speed; }
        else { vx = p.vel.x; vz = p.vel.z; }
        float sp = (float) Math.sqrt(vx * vx + vz * vz);
        if (sp < 3f) return false;
        float dx = x - p.pos.x, dz = z - p.pos.z;
        float d = (float) Math.sqrt(dx * dx + dz * dz);
        if (d > 170f || d < 1f) return false;
        return (dx * vx + dz * vz) / (d * sp) > 0.8f;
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
            if (city.roads == null || !city.roads.nearestEdgePoint(x, z, 8f, hit)) continue;
            if (city.tileAt(hit.x, hit.z) == CityMap.BRIDGE) continue;
            float cxw = hit.x, czw = hit.z;
            if (nearVehicle(w, cxw, czw, 10f)) return;
            // Autos quer zur Strasse, nebeneinander entlang der Querachse
            float nxq = -hit.tz, nzq = hit.tx;
            float yaw = MathUtils.atan2(nxq, nzq);
            for (int k = -1; k <= 1; k++) {
                float px = cxw + nxq * k * 5.2f, pz = czw + nzq * k * 5.2f;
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
                o.placeAt(w, cxw + sx + nxq * lateral, czw + sz + nzq * lateral);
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
        float dx = ws.targetX - v.pos.x, dz = ws.targetZ - v.pos.z;
        float d2 = dx * dx + dz * dz;
        float d = (float) Math.sqrt(d2);
        float pdx = p.pos.x - v.pos.x, pdz = p.pos.z - v.pos.z;
        float dp = (float) Math.sqrt(pdx * pdx + pdz * pdz);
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
        if (pdx * pdx + pdz * pdz > 240f * 240f || shouldDespawn(w, v.pos.x, v.pos.z, stars, 99f, false)) { c.driver.vehicle = null; c.driver.removed = true; v.removed = true; return false; }
        boolean panzer = v instanceof Car pz && pz.panzer();
        if (panzer) kanone(w, c, (Car) v, dt, dp);
        // Aussteigen
        if (!panzer && (p.vehicle == null || !ws.contact) && d < 24f && Math.abs(v.speed) < 10f) {
            exitOfficers(w, c);
            return true;
        }
        if (!(v instanceof Car)) return true;
        Car car = (Car) v;
        c.ramCd -= dt;
        // Vorhalten: Ich fahre nicht dorthin, wo der Spieler ist, sondern wohin er fährt. Jeder Wagen hält anders vor
        Vehicle flucht = p.vehicle;
        if (ws.contact && flucht != null && Math.abs(flucht.speed) > 7f && dp > 12f) {
            float vor = MathUtils.clamp(dp / 24f, 0.3f, 2.6f) * (0.5f + 0.35f * (cars.indexOf(c, true) % 3)) * flucht.speed;
            dx += flucht.forwardX() * vor; dz += flucht.forwardZ() * vor;
        } else if (!ws.contact) { // Suche: Jeder Wagen kämmt eine andere Ecke des Kreises ab
            float a = cars.indexOf(c, true) * 2.4f + w.time * 0.05f, r = 0.55f * ws.searchRadius;
            dx += MathUtils.cos(a) * r; dz += MathUtils.sin(a) * r;
        }
        d = (float) Math.sqrt(dx * dx + dz * dz);
        boolean ram = stars >= 3 && ws.contact && !panzer;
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
        if (panzer ? dp < 24f && ws.contact : !ram && d < 14f) desired = 0f;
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
            if (dp < rr) {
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

    private final Vector3 rohr = new Vector3(), schuss = new Vector3();
    /** Der Panzer dreht den Turm zum Spieler und schiesst dorthin, wo er vor einem Moment stand. Wer in Bewegung bleibt, wird selten getroffen. */
    private void kanone(GameWorld w, PCar c, Car pz, float dt, float dp) {
        Player p = w.player;
        c.schussT -= dt;
        if (!ws.contact || dp > 110f) return;
        float rest = pz.turmNach(MathUtils.atan2(p.pos.x - pz.pos.x, p.pos.z - pz.pos.z), dt * 0.7f);
        if (c.schussT > 0 || rest > 0.08f || dp < 7f) return;
        pz.muendung(rohr);
        if (!ch.blockcity.npc.NpcNav.canSee(w.city, rohr.x, rohr.y, rohr.z, p.pos.x, p.pos.y + 1.2f, p.pos.z)) { c.schussT = 0.5f; return; }
        c.schussT = 4.5f + w.rnd.nextFloat() * 1.5f;
        schuss.set(p.pos).add(0, 0.5f, 0).sub(rohr).nor();
        CombatUtil.scatter(schuss, 0.035f);
        WeaponSystem wsys = WeaponSystem.get(w);
        if (wsys != null) wsys.kanone(pz, c.driver, rohr, schuss, 62f, 5f);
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
            Officer o = d.soldat ? new Officer().initSoldat(w) : new Officer().init(w);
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
            if (bad(t1)) score -= 3f; else if (!CityMap.roadTile(t1)) score -= 0.5f * k;
            if (bad(t2)) score -= 1.5f; else if (!CityMap.roadTile(t2)) score -= 0.3f * k;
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

    /** Ein Polizist aus der Stadt eines Mitspielers hat mich erwischt. */
    public void verhaften(GameWorld w) { if (ws == null) ws = WantedSystem.get(w); if (!w.player.dead && ws != null) arrest(w); }

    private void arrest(GameWorld w) {
        Player p = w.player;
        if (p.vehicle != null) p.exitVehicle(w);
        int fee = Math.min(5000, Math.max(50, (int) (w.money * 0.15f)));
        if (fee > 0) w.spendMoney(fee, "Busse");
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
        w.toast("Verhaftet! Busse bezahlt.", 4f, new Color(0.5f, 0.7f, 1f, 1f));
    }

    // ---------- Darstellung ----------
    /** Blaulicht eines Streifenwagens, den ein Mitspieler rechnet. */
    public static void blinken(Material l, Material r, boolean an, float zeit) {
        boolean on = zeit * 3.2f % 1f < 0.5f;
        PoliceModels.setSiren(l, true, an && on); PoliceModels.setSiren(r, false, an && !on);
    }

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
