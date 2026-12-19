package ch.blockcity.missions;

import ch.blockcity.GameWorld;
import ch.blockcity.activities.Activities;
import ch.blockcity.activities.Gangs;
import ch.blockcity.activities.Gangster;
import ch.blockcity.aircraft.Aircraft;
import ch.blockcity.aircraft.AircraftSystem;
import ch.blockcity.aircraft.Airplane;
import ch.blockcity.aircraft.Helicopter;
import ch.blockcity.boats.Boat;
import ch.blockcity.city.CityGenerator;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.render.RenderContext;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/** Kapitel 2: acht neue Story-Missionen (Flug, Heli, Boot, Bandenkrieg, Stunts, Fallschirm, Polizei, Flughafen-Coup). */
public final class Chapter2 {
    private Chapter2() {}

    static final float CELL = CityMap.CELL;

    // ------------------------------------------------------------------ Hilfen
    static float runwayZ(int which) { return (CityGenerator.AP_Z0 + (which == 0 ? 20 : 55) + 2.5f) * CELL; }

    static Airplane plane(GameWorld w, Airplane.Spec s, int cellX, int runway, float yaw) {
        ch.blockcity.aircraft.AircraftModels.registerAll(w.models);
        return Airplane.create(w, s, (cellX + 0.5f) * CELL, runwayZ(runway), yaw);
    }

    /** Hohes Hochhaus der Innenstadt, bevorzugt in der Nähe von (nx, nz). */
    static CityMap.Building pickRoof(GameWorld w, float minH, float nx, float nz) {
        CityMap.Building best = null; float bd = 1e12f;
        for (int pass = 0; pass < 2 && best == null; pass++) {
            Array<CityMap.Building> bs = w.city.buildings;
            for (int i = 0; i < bs.size; i++) {
                CityMap.Building b = bs.get(i);
                if (b.height < minH || b.x1 - b.x0 < 3 || b.z1 - b.z0 < 3) continue;
                if (pass == 0 && b.kind != CityMap.D_DOWNTOWN) continue;
                float cx = (b.x0 + b.x1) * 0.5f * CELL, cz = (b.z0 + b.z1) * 0.5f * CELL;
                float d = (cx - nx) * (cx - nx) + (cz - nz) * (cz - nz) + w.rnd.nextFloat() * 90000f;
                if (d < bd) { bd = d; best = b; }
            }
        }
        return best;
    }

    static void heat(GameWorld w, float a) { ch.blockcity.police.WantedSystem.addHeat(w, a); }

    static float dist3(Vector3 a, float x, float y, float z) {
        float dx = a.x - x, dy = a.y - y, dz = a.z - z;
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    static boolean aircraftFlying(GameWorld w) {
        return w.player.vehicle instanceof Aircraft;
    }

    // ------------------------------------------------------------------ 1. Ringflug
    /** Flugzeug starten und durch Ringe fliegen. */
    public static class RingFlight extends Mission {
        final Array<Vector3> rings = new Array<>();
        final boolean finale;
        Airplane plane;
        int idx;
        Car getawayHint;

        public RingFlight(String id, String title, boolean finale) { super(id, title); this.finale = finale; }

        @Override protected boolean keepVehicleAfter(Vehicle v) { return finale && v == plane; }

        @Override protected void onStart() {
            rings.clear(); idx = 0; stage = 0;
            float yaw = -MathUtils.HALF_PI; // nach Westen
            int cell = finale ? 366 : 362;
            plane = plane(w, finale ? Airplane.JET : Airplane.PROP, cell, finale ? 1 : 0, yaw);
            ownVehicles.add(plane);
            float x = (cell + 0.5f) * CELL - 360f, z = plane.pos.z;
            int n = finale ? 4 : 6;
            float[] hs = finale ? new float[] {25f, 45f, 70f, 90f} : new float[] {14f, 26f, 38f, 42f, 28f, 16f};
            for (int i = 0; i < n; i++) {
                rings.add(new Vector3(x - i * (finale ? 260f : 130f), hs[i] + plane.gearH, z + (i % 2 == 0 ? 22f : -22f) * (finale ? 2f : 1f)));
            }
            targetPillar = true;
            setTarget(plane.pos.x, plane.pos.z, 8f);
            objective = "Geh zum Flugzeug auf der Piste (Flughafen, Osten)";
            if (finale) w.toast("Der Frachtjet steht auf der hinteren Piste.", 3f);
        }

        @Override public void update(float dt) {
            if (plane.dead || plane.exploded) { fail("Das Flugzeug ist Schrott. Der Pilotenschein auch."); return; }
            if (stage == 0) {
                setTarget(plane.pos.x, plane.pos.z, 8f);
                if (w.player.vehicle == plane) {
                    stage = 1;
                    timer = finale ? 360f : 240f;
                    clearTarget();
                    if (finale) { heat(w, 4.2f); w.toast("ALARM! Der Jet wird gestohlen!", 3f, Color.RED); }
                    else w.toast("Gas geben, Nase hoch, Ringe treffen!", 3f);
                }
                return;
            }
            if (w.player.vehicle != plane) {
                objective = "Zurück ins Flugzeug!";
                return;
            }
            if (idx < rings.size) {
                Vector3 r = rings.get(idx);
                objective = (finale ? "Jet-Ausbruch: Ring " : "Ring ") + (idx + 1) + " / " + rings.size;
                progress = idx / (float) (rings.size + (finale ? 1 : 0));
                if (dist3(plane.pos, r.x, r.y, r.z) < 15f) {
                    idx++;
                    timer += 8f;
                    w.toast("Ring! Weiter so!", 1f);
                    if (idx >= rings.size) {
                        if (!finale) { clearTarget(); succeed(); return; }
                    }
                }
            } else if (finale) {
                objective = "Raus aus der Stadt! Fliege nach Westen!";
                setTarget(60f, plane.pos.z, 30f);
                targetPillar = false;
                if (plane.pos.x < 170f && plane.altAgl > 15f) { clearTarget(); succeed(); }
            }
        }

        @Override public void render3d(RenderContext ctx, MarkerRenderer mr) {
            for (int i = idx; i < rings.size && i < idx + 2; i++) {
                Vector3 r = rings.get(i);
                Vector3 prev = i > 0 ? rings.get(i - 1) : plane.pos;
                float yaw = MathUtils.atan2(r.x - prev.x, r.z - prev.z);
                mr.ring(ctx, r.x, r.y, r.z, yaw, 13f, i == idx ? targetColor : Color.WHITE);
            }
        }
    }

    // ------------------------------------------------------------------ 2. Heli-Dachabholung
    public static class HeliPickup extends Mission {
        Helicopter heli;
        CityMap.Building roof;
        float roofY, rx, rz, hx, hz, landT;
        Character vip;

        public HeliPickup(String id, String title) { super(id, title); }

        @Override protected void onStart() {
            stage = 0; landT = 0;
            Vector3 p = w.player.pos;
            Places.randomRoadAround(w.city, w.rnd, p.x, p.z, 25, 60, tmp);
            heli = Helicopter.create(w, false, tmp.x, w.groundHeight(tmp.x, tmp.z, 0), tmp.z, 0f);
            ownVehicles.add(heli);
            roof = pickRoof(w, 45f, p.x, p.z);
            if (roof == null) { fail("Kein Hochhaus gefunden."); return; }
            roofY = roof.height;
            rx = (roof.x0 + roof.x1) * 0.5f * CELL; rz = (roof.z0 + roof.z1) * 0.5f * CELL;
            CityMap.PointOfInterest ap = w.city.nearestPoi("airport", w.player.pos);
            hx = ap != null ? ap.pos.x : 2400f; hz = ap != null ? ap.pos.z : 300f;
            vip = makePerson(rx + 2f, rz, new Color(0.15f, 0.15f, 0.2f, 1), new Color(0.1f, 0.1f, 0.12f, 1));
            vip.pos.y = roofY;
            setTarget(heli.pos.x, heli.pos.z, 5f);
            objective = "Steig in den Heli (steht neben dir)";
            w.toast("Der Heli steht gleich da vorne.", 2.5f);
        }

        @Override protected boolean keepVehicleAfter(Vehicle v) { return false; }

        @Override public void update(float dt) {
            if (heli.dead || heli.exploded) { fail("Der Heli ist als Konfetti geendet."); return; }
            if (stage == 0) {
                setTarget(heli.pos.x, heli.pos.z, 5f);
                if (w.player.vehicle == heli) {
                    stage = 1; timer = 300f;
                    setTarget(rx, rz, 12f);
                    target.y = roofY;
                }
            } else if (stage == 1) {
                objective = "Lande auf dem Dach des Hochhauses (Herr Knorr wartet)";
                setTarget(rx, rz, 12f); target.y = roofY;
                if (w.player.vehicle != heli) { objective = "Zurück in den Heli!"; return; }
                boolean down = heli.grounded && Math.abs(heli.pos.y - heli.gearH - roofY) < 4f && playerDist(rx, rz) < 14f;
                if (down) {
                    landT += dt;
                    info = "Er steigt ein... " + (int) (3f - landT + 1f);
                    if (landT > 3f) {
                        stage = 2; vip.pos.y = -100f; info = null;
                        w.toast("Herr Knorr: \"Fliegen Sie! Aber ohne Hupe, bitte.\"", 3.5f);
                        setTarget(hx, hz, 22f);
                        timer = 240f;
                    }
                } else { landT = 0; info = null; }
            } else {
                objective = "Flieg Herrn Knorr zum Flughafen und lande";
                setTarget(hx, hz, 22f);
                if (w.player.vehicle != heli) { objective = "Zurück in den Heli!"; return; }
                if (heli.grounded && playerDist(hx, hz) < 24f) { clearTarget(); succeed(); }
            }
        }

        @Override public void render3d(RenderContext ctx, MarkerRenderer mr) {
            if (stage < 2 && vip != null) drawPerson(ctx, vip);
            if (stage == 1) mr.groundRing(ctx, rx, roofY, rz, 8f, targetColor);
        }
    }

    // ------------------------------------------------------------------ 3. Boots-Verfolgung
    public static class BoatChase extends Mission {
        Boat mine, prey;
        final Vector3 wp = new Vector3();
        boolean haveWp;
        float closeT;
        int lastDist = -1;

        public BoatChase(String id, String title) { super(id, title); }

        private boolean waterLine(float x0, float z0, float x1, float z1) {
            for (int i = 1; i <= 8; i++) {
                float t = i / 8f;
                if (w.city.tileAt(x0 + (x1 - x0) * t, z0 + (z1 - z0) * t) != CityMap.WATER) return false;
            }
            return true;
        }

        private boolean findWater(float cx, float cz, Vector3 out) {
            for (int dz = 0; dz < 14; dz++) {
                float z = cz + dz * CELL;
                if (w.city.tileAt(cx, z) == CityMap.WATER && w.city.tileAt(cx, z + 8f) == CityMap.WATER
                        && w.city.tileAt(cx + 5f, z) == CityMap.WATER && w.city.tileAt(cx - 5f, z) == CityMap.WATER
                        && w.city.tileAt(cx, z - 8f) == CityMap.WATER) { out.set(cx, 0, z); return true; }
            }
            return false;
        }

        @Override protected void onStart() {
            stage = 0; closeT = 0; haveWp = false;
            CityMap.PointOfInterest bp = w.city.nearestPoi("boat_slot", w.player.pos);
            if (bp == null || !findWater(bp.pos.x, bp.pos.z - 2f * CELL, tmp)) { fail("Kein Hafenbecken gefunden."); return; }
            float zc = bp.pos.z;
            mine = Boat.create(w, Boat.SPEED, tmp.x, tmp.z, MathUtils.PI);
            ownVehicles.add(mine);
            float px = tmp.x, pz = tmp.z;
            if (!findWater(px + 6f * CELL, zc + 4f * CELL, tmp)) tmp.set(px + 40f, 0, pz + 20f);
            prey = Boat.create(w, Boat.JET, tmp.x, tmp.z, MathUtils.PI);
            prey.displayName = "Fluchtboot";
            ownVehicles.add(prey);
            Character d = new Character(); d.vehicle = prey; prey.driver = d;
            prey.maxHealth = prey.health = 110f;
            setTarget(mine.pos.x, mine.pos.z, 6f);
            targetPillar = true;
            objective = "Steig ins Rennboot am Steg";
            w.toast("Das Boot liegt am nächsten Steg.", 3f);
        }

        private void steerPrey(float dt) {
            float dx = wp.x - prey.pos.x, dz = wp.z - prey.pos.z;
            if (!haveWp || dx * dx + dz * dz < 25f * 25f || !waterLine(prey.pos.x, prey.pos.z, wp.x, wp.z)) {
                haveWp = false;
                for (int t = 0; t < 12 && !haveWp; t++) {
                    float a = w.rnd.nextFloat() * MathUtils.PI2, d = 60f + w.rnd.nextFloat() * 90f;
                    float nx = prey.pos.x + MathUtils.sin(a) * d, nz = prey.pos.z + MathUtils.cos(a) * d;
                    if (waterLine(prey.pos.x, prey.pos.z, nx, nz) && w.city.tileAt(nx, nz) == CityMap.WATER) { wp.set(nx, 0, nz); haveWp = true; }
                }
                if (!haveWp) { prey.drive(0, 0, true, dt); return; }
                dx = wp.x - prey.pos.x; dz = wp.z - prey.pos.z;
            }
            float diff = MathUtils.atan2(dx, dz) - prey.yaw;
            while (diff > MathUtils.PI) diff -= MathUtils.PI2;
            while (diff < -MathUtils.PI) diff += MathUtils.PI2;
            float steer = MathUtils.clamp(-diff * 2f, -1f, 1f);
            float tgt = prey.maxSpeed * 0.7f * (Math.abs(diff) > 0.7f ? 0.5f : 1f);
            prey.drive(prey.speed < tgt ? 1f : 0f, steer, false, dt);
        }

        @Override public void update(float dt) {
            if (stage == 0) {
                setTarget(mine.pos.x, mine.pos.z, 6f);
                if (w.player.vehicle == mine) {
                    stage = 1; timer = 220f; targetPillar = false;
                    objective = "Schnapp den Schmuggler!";
                    w.toast("Das Fluchtboot haut ab. Hinterher!", 2.5f);
                }
                return;
            }
            if (mine.dead || mine.exploded) { fail("Dein Boot ist abgesoffen."); return; }
            if (prey.dead || prey.exploded) {
                if (prey.driver != null) { prey.driver.vehicle = null; prey.driver = null; }
                clearTarget(); succeed(); return;
            }
            steerPrey(dt);
            setTarget(prey.pos.x, prey.pos.z, 1f);
            float d = playerDist(prey.pos);
            if (d > 420f) { fail("Der Schmuggler ist im Nebel verschwunden."); return; }
            if (w.player.vehicle != mine) objective = "Zurück ins Boot!";
            else objective = d < 18f ? "Rammen oder beschiessen! Dran bleiben!" : "Schnapp den Schmuggler!";
            if (w.player.vehicle == mine && d < 11f && Math.abs(mine.speed) > 6f) {
                closeT += dt;
                if (closeT > 4f) { clearTarget(); succeed(); }
            } else closeT = Math.max(0f, closeT - dt);
            int di = (int) d;
            if (di != lastDist) { lastDist = di; info = "Abstand: " + di + " m"; }
        }
    }

    // ------------------------------------------------------------------ 4. Bandenkrieg
    public static class GangWar extends Mission {
        final int defIdx;
        final Vector3 turf = new Vector3();
        Array<Gangster> crew;
        boolean found;

        public GangWar(String id, String title, int defIdx) { super(id, title); this.defIdx = defIdx; }

        @Override protected void onStart() {
            stage = 0; crew = null;
            Activities a = Activities.get(w);
            found = a != null && a.gangs.findTerritory(w, defIdx, w.player.pos.x, w.player.pos.z, turf);
            if (!found) { fail("Kein Revier gefunden."); return; }
            setTarget(turf, 25f);
            targetColor.set(1f, 0.3f, 0.2f, 1);
            timer = 400f;
            objective = "Fahr ins Revier der " + a.gangs.defName(defIdx);
            if (w.rnd.nextBoolean()) w.toast("Tipp: Waffen kaufen oder Zwerg-Karate lernen.", 3f);
        }

        @Override public void update(float dt) {
            if (stage == 0) {
                if (playerDist(turf) < 70f) {
                    Activities a = Activities.get(w);
                    crew = a.gangs.spawnWar(w, defIdx, turf.x, turf.z, 7);
                    stage = 1;
                    w.toast("Die " + a.gangs.defName(defIdx) + " greifen an! Zeigs ihnen!", 3f, Color.RED);
                    clearTarget();
                }
                return;
            }
            int alive = 0; float bd = 1e9f; Gangster near = null;
            for (int i = 0; i < crew.size; i++) {
                Gangster g = crew.get(i);
                if (g.dead) continue;
                if (g.removed) { fail("Die Bande ist abgehauen. Feiglinge!"); return; }
                alive++;
                float d = playerDist(g.pos.x, g.pos.z);
                if (d < bd) { bd = d; near = g; }
            }
            if (alive == 0) { extra.clear(); clearTarget(); succeed(); return; }
            extra.clear();
            for (int i = 0; i < crew.size; i++) if (!crew.get(i).dead) extra.add(crew.get(i).pos);
            objective = "Banden ausschalten: noch " + alive;
            progress = 1f - alive / (float) crew.size;
            if (bd > 140f) fail("Du bist weggelaufen. Die Bande lacht.");
        }
    }

    // ------------------------------------------------------------------ 5. Stunt-Serie
    public static class StuntRun extends Mission {
        final int need;
        int base, lastDone;
        Car car;
        int ramp;

        public StuntRun(String id, String title, int need) { super(id, title); this.need = need; }

        @Override protected boolean keepVehicleAfter(Vehicle v) { return v == car; }

        @Override protected void onStart() {
            Activities a = Activities.get(w);
            if (a == null || a.stunts.count == 0) { fail("Keine Rampen gefunden."); return; }
            base = a.stunts.stuntsDone; lastDone = base;
            ramp = nearestRamp(a);
            float rx = a.stunts.rx[ramp], rz = a.stunts.rz[ramp], yaw = a.stunts.ryaw[ramp];
            float cx = rx - MathUtils.sin(yaw) * 24f, cz = rz - MathUtils.cos(yaw) * 24f;
            car = VehicleSpawner.spawnCar(w, "sport", cx, cz, yaw, new Color(0.95f, 0.3f, 0.1f, 1));
            ownVehicles.add(car);
            for (int i = 0; i < a.stunts.count; i++) extra.add(new Vector3(a.stunts.rx[i], 0, a.stunts.rz[i]));
            setTarget(car.pos, 3f);
            stage = 0;
            timer = -1;
            objective = "Steig in den Stunt-Flitzer";
        }

        private int nearestRamp(Activities a) {
            int best = 0; float bd = 1e12f;
            for (int i = 0; i < a.stunts.count; i++) {
                float d = playerDist(a.stunts.rx[i], a.stunts.rz[i]);
                if (d < bd) { bd = d; best = i; }
            }
            return best;
        }

        @Override public void update(float dt) {
            Activities a = Activities.get(w);
            if (stage == 0) {
                setTarget(car.pos, 3f);
                if (w.player.vehicle == car) { stage = 1; timer = 150f; objective = "Drei Stuntsprünge! Rampen auf der Karte"; }
                return;
            }
            if (car.dead || car.exploded) { fail("Der Flitzer ist Geschichte."); return; }
            int done = a.stunts.stuntsDone - base;
            if (done != lastDone - base) { lastDone = a.stunts.stuntsDone; timer += 12f; w.toast("Sprung " + done + " / " + need + "!", 1.5f); }
            progress = Math.min(1f, done / (float) need);
            info = "Sprünge: " + Math.min(done, need) + " / " + need;
            if (done >= need) { extra.clear(); clearTarget(); succeed(); return; }
            // Nächste Rampe als Ziel
            ramp = nearestRamp(a);
            setTarget(a.stunts.rx[ramp], a.stunts.rz[ramp], 4f);
            targetPillar = true;
        }
    }

    // ------------------------------------------------------------------ 6. Fallschirm-Sprung
    public static class ChuteJump extends Mission {
        Helicopter heli;
        CityMap.Building roof;
        float roofY, rx, rz;
        boolean jumped;

        public ChuteJump(String id, String title) { super(id, title); }

        @Override protected void onStart() {
            stage = 0; jumped = false;
            Vector3 p = w.player.pos;
            Places.randomRoadAround(w.city, w.rnd, p.x, p.z, 25, 60, tmp);
            heli = Helicopter.create(w, false, tmp.x, w.groundHeight(tmp.x, tmp.z, 0), tmp.z, 0f);
            ownVehicles.add(heli);
            roof = pickRoof(w, 40f, p.x + 400f, p.z);
            if (roof == null) { fail("Kein Hochhaus gefunden."); return; }
            roofY = roof.height;
            rx = (roof.x0 + roof.x1) * 0.5f * CELL; rz = (roof.z0 + roof.z1) * 0.5f * CELL;
            setTarget(heli.pos.x, heli.pos.z, 5f);
            objective = "Steig in den Heli";
        }

        @Override public void update(float dt) {
            AircraftSystem as = AircraftSystem.get(w);
            if (stage == 0) {
                setTarget(heli.pos.x, heli.pos.z, 5f);
                if (w.player.vehicle == heli) { stage = 1; timer = 240f; }
                return;
            }
            setTarget(rx, rz, 9f); target.y = roofY;
            targetColor.set(0.4f, 0.9f, 1f, 1);
            Vehicle v = w.player.vehicle;
            if (v == heli) {
                objective = "Fliege hoch (mind. 120 m) über das Ziel-Dach und spring mit E!";
                info = "Dach-Abstand: " + (int) playerDist(rx, rz) + " m";
                return;
            }
            if (!jumped) {
                if (as != null && as.isParachuting()) jumped = true;
                else { objective = "Zurück in den Heli oder abspringen (E)!"; return; }
            }
            objective = "Lenk den Fallschirm aufs Dach!";
            info = "Dach-Abstand: " + (int) playerDist(rx, rz) + " m";
            Character p = w.player;
            if (p.onGround) {
                if (playerDist(rx, rz) < 11f && Math.abs(p.pos.y - roofY) < 3f) { clearTarget(); succeed(); }
                else fail("Daneben! Das Dach war woanders. Der Gehsteig nimmt es nicht persönlich.");
            }
        }

        @Override public void render3d(RenderContext ctx, MarkerRenderer mr) {
            if (stage > 0) mr.groundRing(ctx, rx, roofY, rz, 8f, targetColor);
        }
    }

    // ------------------------------------------------------------------ 7. Polizeijagd (3 Sterne überleben)
    public static class PoliceSurvive extends Mission {
        float surv, lastX, lastZ;
        final float need;

        public PoliceSurvive(String id, String title, float need) { super(id, title); this.need = need; }

        @Override protected boolean keepVehicleAfter(Vehicle v) { return true; }

        @Override protected void onStart() {
            surv = 0; hasTarget = false;
            if (w.player.vehicle == null) {
                Places.nearestRoad(w.city, w.player.pos.x, w.player.pos.z, tmp);
                Car c = VehicleSpawner.spawnCar(w, "sport", tmp.x, tmp.z, Places.roadYaw(w.city, tmp.x, tmp.z), new Color(0.1f, 0.1f, 0.12f, 1));
                ownVehicles.add(c);
                w.toast("Dein Fluchtauto steht auf der Strasse.", 3f);
            }
            heat(w, 3.4f);
            lastX = w.player.pos.x; lastZ = w.player.pos.z;
            objective = "Überlebe " + (int) need + " Sekunden mit 3 Sternen!";
        }

        @Override public void update(float dt) {
            float dx = w.player.pos.x - lastX, dz = w.player.pos.z - lastZ;
            lastX = w.player.pos.x; lastZ = w.player.pos.z;
            if (dx * dx + dz * dz > 60f * 60f && w.player.vehicle == null) { fail("Verhaftet! Die Handschellen sind aus Schokolade. Egal."); return; }
            if (w.wantedLevel < 3) { heat(w, 0.6f * dt + 0.05f); }
            surv += dt;
            progress = surv / need;
            timer = -1f; // MissionSystem darf nicht vor succeed() ablaufen
            objective = "Überleben: " + (int) (need - surv) + " s (" + w.wantedLevel + " Sterne)";
            if (surv >= need) { timer = -1; succeed(); }
        }
    }

    // ------------------------------------------------------------------ Debug (nur Testszenario)
    /** Erzwingt den Abschluss einer Kapitel-2-Mission (Testszenario c2). */
    public static void debugForce(Mission m, GameWorld w, float dt) {
        ch.blockcity.entity.Player p = w.player;
        if (m instanceof RingFlight) {
            RingFlight r = (RingFlight) m;
            if (r.stage == 0) { if (p.vehicle == null) p.enterVehicle(w, r.plane); }
            else if (r.idx < r.rings.size) { Vector3 v = r.rings.get(r.idx); r.plane.pos.set(v); }
            else { r.plane.pos.set(100f, 60f, r.plane.pos.z); }
        } else if (m instanceof HeliPickup) {
            HeliPickup h = (HeliPickup) m;
            if (h.stage == 0) { if (p.vehicle == null) p.enterVehicle(w, h.heli); }
            else if (h.stage == 1) { h.heli.pos.set(h.rx, h.roofY + h.heli.gearH, h.rz); h.heli.grounded = true; h.heli.speed = 0; }
            else { h.heli.pos.set(h.hx, w.groundHeight(h.hx, h.hz, 0) + h.heli.gearH, h.hz); h.heli.grounded = true; h.heli.speed = 0; }
        } else if (m instanceof BoatChase) {
            BoatChase b = (BoatChase) m;
            if (b.stage == 0) { if (p.vehicle == null) p.enterVehicle(w, b.mine); }
            else { b.prey.health = 0; b.prey.dead = true; }
        } else if (m instanceof GangWar) {
            GangWar g = (GangWar) m;
            if (g.stage == 0) { p.pos.set(g.turf.x - 30f, w.groundHeight(g.turf.x - 30f, g.turf.z, 0), g.turf.z); }
            else if (g.crew != null) for (int i = 0; i < g.crew.size; i++) { g.crew.get(i).health = 0; g.crew.get(i).dead = true; }
        } else if (m instanceof StuntRun) {
            StuntRun s = (StuntRun) m;
            if (s.stage == 0) { if (p.vehicle == null) p.enterVehicle(w, s.car); }
            else { Activities a = Activities.get(w); if ((int) (m.elapsed * 2) != (int) ((m.elapsed - dt) * 2)) a.stunts.stuntsDone++; }
        } else if (m instanceof ChuteJump) {
            ChuteJump c = (ChuteJump) m;
            if (c.stage == 0) { if (p.vehicle == null) p.enterVehicle(w, c.heli); }
            else if (p.vehicle == c.heli) { c.heli.pos.set(c.rx + chuteOff(), c.roofY + chuteH(), c.rz); if (c.heli.isAircraftAirborne() && chuteH() > 100f) w.controls.actionPressed = true; }
            else if (!c.jumped) { /* waiting for parachute */ }
            else if (playerDistXZ(p, c.rx, c.rz) > 6f) { p.pos.x = c.rx; p.pos.z = c.rz; }
        } else if (m instanceof PoliceSurvive) {
            PoliceSurvive ps = (PoliceSurvive) m;
            if (ps.surv > 5f && ps.surv < ps.need - 3f) ps.surv = ps.need - 3f;
        }
    }

    private static float chuteH() { try { return Float.parseFloat(System.getenv("BLOCKCITY_CHUTE_H")); } catch (Exception e) { return 150f; } }
    private static float chuteOff() { try { return Float.parseFloat(System.getenv("BLOCKCITY_CHUTE_OFF")); } catch (Exception e) { return 0f; } }
    private static float playerDistXZ(ch.blockcity.entity.Player p, float x, float z) { float dx = p.pos.x - x, dz = p.pos.z - z; return (float) Math.sqrt(dx * dx + dz * dz); }

    // ------------------------------------------------------------------ Liste
    /** Die acht Missionen von Kapitel 2 (nach dem Finale von Kapitel 1). */
    public static Mission[] create() {
        RingFlight c1 = new RingFlight("c2_ring", "Ringelreihen am Himmel", false);
        c1.giver = "Fluglehrerin Frau Wolkenmann";
        c1.intro = "Willkommen in Kapitel 2! Dein Pilotenschein ist leider Fantasie, aber die Ringe sind echt. Starte das Propellerflugzeug auf der Piste und flieg durch alle sechs Ringe. Gas mit GAS+, Nase hoch zum Steigen.";
        c1.successText = "Gelandet ist keiner, aber alle Ringe sind durchflogen. Frau Wolkenmann klatscht nervös.";
        c1.reward = 1800;

        HeliPickup c2 = new HeliPickup("c2_heli", "Dach-Taxi");
        c2.giver = "Herr Knorr, Hochhaus-Besitzer";
        c2.intro = "Mein Aufzug ist kaputt und die Treppe hat 62 Stockwerke. Holen Sie mich mit dem Heli vom Dach ab und bringen Sie mich zum Flughafen. Trinkgeld gibt es bei sanfter Landung.";
        c2.successText = "Herr Knorr steigt aus, zittert und zahlt. Er nimmt ab jetzt wieder den Aufzug.";
        c2.reward = 2000;

        BoatChase c3 = new BoatChase("c2_boot", "Die wilde Hafenrundfahrt");
        c3.giver = "Hafenmeister Brunner";
        c3.intro = "Ein Schmuggler flitzt mit Käsefondue-Pulver durchs Hafenbecken. Im Süden liegt ein Rennboot für dich. Hol ihn ein, ramm ihn oder versenk ihn. Versicherung? Nie gehört.";
        c3.successText = "Der Schmuggler schwimmt, das Pulver auch. Brunner ist zufrieden.";
        c3.reward = 2200;

        GangWar c4 = new GangWar("c2_krieg", "Revierkampf der Rostraben", 0);
        c4.giver = "Muskel-Marcel";
        c4.intro = "Die Rostraben im Industriegebiet halten sich für unbesiegbar. Sie haben sogar T-Shirts bedruckt. Mach sieben von ihnen platt. Wir wollen nicht unfreundlich sein, aber doch.";
        c4.successText = "Die Rostraben sind verrostet. Marcel hat die T-Shirts übernommen.";
        c4.reward = 7000;

        StuntRun c5 = new StuntRun("c2_stunt", "Der Mut-Mittwoch", 3);
        c5.giver = "Stuntmann Tschäggu";
        c5.intro = "Drei Rampen, drei Sprünge, eine Uhr. Ich nehme ein Auto ohne Höhenangst und mit viel Hoffnung. Jeder Sprung gibt dir Extra-Zeit. Die Landung ist optional.";
        c5.successText = "Drei Sprünge! Tschäggu weint vor Stolz und Schmerz.";
        c5.reward = 7500;

        ChuteJump c6 = new ChuteJump("c2_schirm", "Dachlandung mit Stil");
        c6.giver = "Fallschirm-Franz";
        c6.intro = "Heli nehmen, hoch über das Hochhaus, mit E abspringen und exakt aufs Dach landen. Der Schirm geht von selbst auf. Meistens.";
        c6.successText = "Perfekte Dachlandung! Franz verteilt Schoggi und Respekt.";
        c6.reward = 8500;

        PoliceSurvive c7 = new PoliceSurvive("c2_polizei", "Dreisternemenü", 90f);
        c7.giver = "Anwalt Dr. Schlauberger";
        c7.intro = "Für eine Studie muss jemand 90 Sekunden mit drei Sternen überleben. Nicht entkommen, nur überleben. Ich bin überzeugt, dass du genau der Richtige bist.";
        c7.successText = "90 Sekunden! Die Polizei ist erschöpft. Schlauberger schickt eine Rechnung für sich selbst.";
        c7.reward = 9500;

        RingFlight c8 = new RingFlight("c2_jet", "Der Flughafen-Coup", true);
        c8.giver = "Muskel-Marcel & Gino";
        c8.intro = "Letzter Auftrag: Der Frachtjet am Flughafen ist voll mit Gold, sagt Gino. Muskel-Marcel sagt: Käse. Klau ihn, flieg durch die Ringe und verlass die Stadt nach Westen. Die Polizei wird einen Kommentar haben.";
        c8.successText = "Ausgeflogen! Block City ist nur noch ein Punkt hinter dir. Du bist eine Legende der Lüfte.";
        c8.reward = 30000;
        return new Mission[] { c1, c2, c3, c4, c5, c6, c7, c8 };
    }
}
