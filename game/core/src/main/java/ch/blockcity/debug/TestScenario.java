package ch.blockcity.debug;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.aircraft.Aircraft;
import ch.blockcity.aircraft.Airplane;
import ch.blockcity.aircraft.Helicopter;
import ch.blockcity.city.CityMap;
import ch.blockcity.combat.Weapon;
import ch.blockcity.combat.WeaponSystem;
import ch.blockcity.economy.MenuPanel;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.input.Controls;
import ch.blockcity.missions.Jobs;
import ch.blockcity.missions.Mission;
import ch.blockcity.missions.MissionSystem;
import ch.blockcity.police.Officer;
import ch.blockcity.police.WantedSystem;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.vehicles.VehicleFactory;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;

/**
 * Debug-Testmodus (nur Desktop): BLOCKCITY_SCENARIO=drive|shoot|wanted5|fly|heli|mission|shops|soak.
 * Treibt das Spiel ueber Controls und loggt jede Sekunde den Zustand nach System.out.
 */
public class TestScenario implements GameSystem {
    public static TestScenario instance;
    public static ch.blockcity.input.TouchControls touchRef;
    private static final int speed = Math.max(1, argEnv("BLOCKCITY_SCN_SPEED"));
    private static int argEnv(String k) { try { return Integer.parseInt(System.getenv(k)); } catch (Exception e) { return 1; } }
    private final GameWorld w;
    private final String name;
    private float t, logT, fpsAcc; private int fpsN;
    private int step;
    private float stepT;
    private float noMoveT; private int restarts;

    /** Umgebungsvariable mit Ersatzwert. */
    public static String wert(String name, String sonst) { String v = System.getenv(name); return v == null ? sonst : v; }

    public static String env() {
        try {
            if (Gdx.app == null || Gdx.app.getType() != com.badlogic.gdx.Application.ApplicationType.Desktop) return null;
        } catch (Throwable e) { return null; }
        String s = System.getenv("BLOCKCITY_SCENARIO");
        return s == null || s.isEmpty() ? null : s;
    }

    public static TestScenario create(GameWorld w) {
        String s = env();
        if (s == null) return null;
        instance = new TestScenario(w, s);
        return instance;
    }

    private TestScenario(GameWorld w, String name) { this.w = w; this.name = name; System.out.println("[SCN] scenario " + name); }

    /** Vor world.update aufgerufen (nach Eingabequellen). */
    public static void pre(GameWorld w, Controls c, float dt) {
        if (instance != null) {
            try { instance.script(c, dt); }
            catch (RuntimeException e) { System.out.println("[SCN] EXCEPTION in script"); e.printStackTrace(System.out); }
            // Zeitraffer: zusaetzliche Welt-Updates mit denselben (gehaltenen) Eingaben
            for (int k = 1; k < speed; k++) {
                boolean a = c.actionPressed, wn = c.weaponNextPressed, mp = c.menuPressed, mi = c.missionPressed, h = c.hornPressed, mm = c.mapPressed;
                c.actionPressed = c.weaponNextPressed = c.menuPressed = c.missionPressed = c.hornPressed = c.mapPressed = false;
                try { instance.script(c, dt); w.update(dt); }
                catch (RuntimeException e) { System.out.println("[SCN] EXCEPTION in fast update"); e.printStackTrace(System.out); }
            }
        }
    }

    private void log(String extra) {
        Vehicle v = w.player.vehicle;
        WantedSystem ws = WantedSystem.get(w);
        System.out.printf("[SCN] t=%.0f pos=(%.0f,%.1f,%.0f) veh=%s spd=%.1f hp=%.0f $=%d wanted=%d heat=%.1f npcs=%d veh#=%d fps=%.0f %s%n",
                t, w.player.pos.x, w.player.pos.y, w.player.pos.z, v == null ? "-" : v.getClass().getSimpleName() + ":" + v.displayName,
                v == null ? 0f : v.speed, w.player.health, w.money, w.wantedLevel, ws == null ? 0f : ws.heat, w.npcs.size, w.vehicles.size,
                fpsN == 0 ? 0f : fpsAcc / fpsN, extra);
        fpsAcc = 0; fpsN = 0;
        if (Float.isNaN(w.player.pos.x) || Float.isNaN(w.player.pos.y) || Float.isNaN(w.player.pos.z)) System.out.println("[SCN] !!! NaN player pos");
        int nan = 0;
        for (Vehicle x : w.vehicles) if (Float.isNaN(x.pos.x + x.pos.y + x.pos.z + x.speed)) nan++;
        for (Character x : w.npcs) if (Float.isNaN(x.pos.x + x.pos.y + x.pos.z)) nan++;
        if (nan > 0) System.out.println("[SCN] !!! NaN actors: " + nan);
        int sn = 0, sv = 0, pnv = 0;
        for (Character x : w.npcs) if (!x.dead && x.vehicle == null && !(x instanceof ch.blockcity.npc.Pedestrian q && q.state == ch.blockcity.npc.Pedestrian.State.TUER) && solidAt(x)) { sn++; System.out.println("[SCN] steckt: " + x.getClass().getSimpleName() + " " + (x instanceof ch.blockcity.npc.Pedestrian r ? r.state : "") + " " + x.pos); }
        for (Vehicle x : w.vehicles) if (!x.isAircraft() && solidAt(x)) sv++;
        if (sn > 0 || sv > 0) System.out.println("[SCN] !!! inside solid: npcs=" + sn + " vehicles=" + sv);
        if (sn > 0 || sv > 0) {
            for (Character x : w.npcs) if (!x.dead && x.vehicle == null && solidAt(x)) System.out.println("[SCN]   npc " + x.getClass().getSimpleName() + " at " + x.pos + " tile=" + w.city.tileAt(x.pos.x, x.pos.z) + " h=" + w.city.heightAt(CityMap.cellOf(x.pos.x), CityMap.cellOf(x.pos.z)));
            for (Vehicle x : w.vehicles) if (!x.isAircraft() && solidAt(x)) System.out.println("[SCN]   veh " + x.displayName + " police=" + x.police + " at " + x.pos + " spd=" + x.speed + " dead=" + x.dead + " drv=" + x.driver + " tile=" + w.city.tileAt(x.pos.x, x.pos.z) + " h=" + w.city.heightAt(CityMap.cellOf(x.pos.x), CityMap.cellOf(x.pos.z)));
        }
    }

    @Override public boolean auchImAll() { return true; }

    @Override
    public void update(GameWorld world, float dt) {
        logT += dt;
        fpsAcc += dt > 0 ? 1f / dt : 0; fpsN++;
        if (logT >= (name.equals("mission") ? 5f : 1f)) { logT = 0; log(info()); }
    }

    private String info() {
        StringBuilder sb = new StringBuilder("step=" + step);
        MissionSystem ms = MissionSystem.get(w);
        if (ms != null && ms.active != null) sb.append(" mission='").append(ms.active.title).append("' obj='").append(ms.active.objective).append("' st=").append(ms.active.state);
        ch.blockcity.npc.PickupSystem ps0 = w.system(ch.blockcity.npc.PickupSystem.class);
        if (ps0 != null) { int cash = 0, other = 0; for (ch.blockcity.npc.PickupSystem.Pickup p : ps0.all()) if (p.active) { if ("cash".equals(p.type)) cash++; else other++; } sb.append(" pickups(cash/other)=" + cash + "/" + other); }
        int deadN = 0; for (Character n : w.npcs) if (n.dead) deadN++;
        sb.append(" deadNpcs=" + deadN);
        for (Character n : w.npcs) if (n.dead && n instanceof ch.blockcity.npc.Pedestrian) sb.append(" [" + n.getClass().getSimpleName() + " cash=" + ((ch.blockcity.npc.Pedestrian) n).cash + "]");
        for (Character n : w.npcs) if (n.dead && !(n instanceof ch.blockcity.npc.Pedestrian)) sb.append(" [" + n.getClass().getSimpleName() + "]");
        WantedSystem wsx = WantedSystem.get(w);
        if (wsx != null && w.wantedLevel > 0) {
            int pc = 0, off = 0;
            for (Vehicle v : w.vehicles) if (v.police && !v.removed && !v.exploded) pc++;
            for (Character n : w.npcs) if (n instanceof Officer && !n.dead) off++;
            sb.append(String.format(" [WANTED contact=%b search=%b disg=%b timer=%.1f/%.0f r=%.0f last=(%.0f,%.0f) pcars=%d off=%d]",
                    wsx.contact, wsx.searching, wsx.disguised, wsx.searchTimer, wsx.searchNeeded, wsx.searchRadius, wsx.lastX, wsx.lastZ, pc, off));
        }
        if (w.paused) sb.append(" PAUSED");
        if (MenuUi.isOpen()) sb.append(" menu=").append(MenuUi.current().title);
        return sb.toString();
    }

    private boolean solidAt(ch.blockcity.entity.Actor x) {
        int cx = CityMap.cellOf(x.pos.x), cz = CityMap.cellOf(x.pos.z);
        return w.city.tile(cx, cz) != CityMap.TREE && w.city.isSolid(cx, cz, x.pos.y);
    }

    private void tp(float x, float z) {
        w.player.pos.set(x, w.groundHeight(x, z, 0), z);
        w.player.vel.setZero();
        w.camera.snapTo(w);
    }

    private BergScenario berg;
    private boolean tpDone;
    private int tourIdx; private float tourT = 99f;
    private static final int[][] TOUR = {{262, 259}, {95, 100}, {462, 215}, {400, 415}, {410, 64}, {233, 378}, {140, 200}, {262, 100}};

    /** Debug: BLOCKCITY_SCENARIO=worldtour besucht alle Inseln und meldet Verkehr auf der Strasse. */
    private void worldtour() {
        tourT += 1f / 60f;
        if (tourT < 12f) return;
        if (tourIdx > 0) {
            int ai = 0, on = 0, parked = 0;
            for (Vehicle v : w.vehicles) {
                if (!(v instanceof Car)) continue;
                Car cc = (Car) v;
                if (cc.ai != null) { ai++; if (CityMap.roadTile(w.city.tileAt(cc.pos.x, cc.pos.z))) on++; } else parked++;
            }
            System.out.println("[TOUR] " + tourIdx + " at " + w.player.pos + " aiCars=" + ai + " onRoad=" + on + " other=" + parked + " npcs=" + w.npcs.size);
        }
        if (tourIdx >= TOUR.length) { tourT = -1e9f; return; }
        tourT = 0;
        int[] p = TOUR[tourIdx++];
        tp((p[0] + 0.5f) * CityMap.CELL, (p[1] + 0.5f) * CityMap.CELL);
    }

    private void next() { step++; stepT = 0; }

    private void script(Controls c, float dt) {
        t += dt; stepT += dt;
        if (!tpDone) { // Debug: BLOCKCITY_TP=zelleX,zelleZ[,radius,hoehe,winkel] teleportiert (mit Radius: Orbit-Kamera)
            tpDone = true;
            if (name.equals("view")) for (CityMap.PointOfInterest ort : w.city.pois)
                System.out.println("[ORT] "+ort.type+" "+(ort.pos.x/8-.5f)+","+(ort.pos.z/8-.5f));
            String tpe = System.getenv("BLOCKCITY_TP");
            if (tpe != null) {
                try {
                    String[] a = tpe.split(",");
                    float wx = (Float.parseFloat(a[0]) + 0.5f) * CityMap.CELL, wz = (Float.parseFloat(a[1]) + 0.5f) * CityMap.CELL;
                    tp(wx, wz);
                    if (System.getenv("BLOCKCITY_CARROW") != null) { // Debug: alle Autotypen nebeneinander
                        int n = 0;
                        for (ch.blockcity.vehicles.VehicleType vt : ch.blockcity.vehicles.VehicleType.all()) {
                            if (!vt.buyable || vt.style == ch.blockcity.vehicles.VehicleType.STYLE_BIKE) continue;
                            ch.blockcity.entity.Car cc = ch.blockcity.vehicles.VehicleFactory.create(w, vt.id, wx - 13f + (n % 6) * 5.2f, wz + 9f + (n / 6) * 7f, 1.2f);
                            cc.trafficOwned = false; n++;
                        }
                        w.player.yaw = 0f; w.camera.yaw = 0f; w.camera.pitch = 0.25f;
                    }
                    if (a.length >= 4) {
                        w.camera.orbit = true;
                        w.camera.orbitCenter.set(wx, 1f, wz);
                        w.camera.orbitRadius = Float.parseFloat(a[2]); w.camera.orbitHeight = Float.parseFloat(a[3]);
                        w.camera.orbitSpeed = 0f; w.camera.orbitAngle = a.length >= 5 ? Float.parseFloat(a[4]) : 0.5f;
                    }
                } catch (RuntimeException e) { System.out.println("[SCN] bad BLOCKCITY_TP"); }
            }
        }
        switch (name) {
            case "view": break;
            case "worldtour": worldtour(); break;
            case "drive": drive(c); break;
            case "drivetouch": driveTouch(); break;
            case "shoot": shoot(c); break;
            case "schnee": schnee(c); break;
            case "tierpark": tierpark(c); break;
            case "newweap": newWeap(c); break;
            case "wanted5": wanted5(c); break;
            case "armee": armee(c); break;
            case "westflug": westflug(c); break;
            case "fly": fly(c); break;
            case "heli": heli(c); break;
            case "mission": mission(c); break;
            case "soak": soak(c); break;
            case "evade": evade(c); break;
            case "carjack": carjack(c); break;
            case "loot": loot(c); break;
            case "hitdach": case "hitbruecke": case "hitverkehr": case "hitlm": case "hitauto": case "hitflug": HitboxScenario.lauf(w, c, name, Integer.parseInt(ch.blockcity.debug.TestScenario.wert("BLOCKCITY_SCN_ARG", "0")), dt); break;
            case "foto": NeulandScenario.foto(w, c, dt); break;
            case "neuland": NeulandScenario.lauf(w, c, dt); break;
            case "orte": OrteScenario.lauf(w, c, dt); break;
            case "netz": NetzScenario.lauf(w, c, dt); break;
            case "berg": if (berg == null) berg = new BergScenario(w); berg.lauf(c, dt); break;
            default: TestScenario2.run(name, w, c, dt); break;
        }
    }

    private Car enterCar(String type) {
        Car car = null;
        for (Vehicle v : w.vehicles) if (v instanceof Car && !v.dead && (car == null || v.pos.dst2(w.player.pos) < car.pos.dst2(w.player.pos))) car = (Car) v;
        if (type != null || car == null || car.pos.dst(w.player.pos) > 30) {
            com.badlogic.gdx.math.Vector3 rp = ch.blockcity.missions.Places.nearestRoad(w.city, w.player.pos.x, w.player.pos.z, new com.badlogic.gdx.math.Vector3());
            car = VehicleFactory.create(w, type == null ? "sports" : type, rp.x, rp.z, ch.blockcity.missions.Places.roadYaw(w.city, rp.x, rp.z));
        }
        if (type != null && "drive".equals(name)) // freie Strecke: Verkehr rundherum entfernen
            for (Vehicle ov : w.vehicles) if (ov != car && ov.pos.dst2(car.pos) < 45f * 45f) ov.removed = true;
        w.player.enterVehicle(w, car);
        return car;
    }

    // ---------------- drive ----------------
    /** Lenkung entlang der Strasse (Tangente an der naechsten Strassenkante), fuer Fahr-Szenarien. */
    private float roadSteer(Vehicle v) {
        float ry = ch.blockcity.missions.Places.roadYaw(w.city, v.pos.x, v.pos.z);
        float d = MathUtils.atan2(MathUtils.sin(ry - v.yaw), MathUtils.cos(ry - v.yaw));
        if (d > MathUtils.HALF_PI) d -= MathUtils.PI; else if (d < -MathUtils.HALF_PI) d += MathUtils.PI;
        return MathUtils.clamp(d * 2.5f, -1f, 1f);
    }

    /** Echte Touch-Pedale (GAS) per TouchControls-API druecken: Auto muss beschleunigen. */
    private boolean gasDown;
    private void driveTouch() {
        if (step == 0) { enterCar("sports"); next(); return; }
        if (step == 99) return;
        Vehicle v = w.player.vehicle;
        if (v == null || touchRef == null) return;
        ch.blockcity.input.TouchControls.TouchButton gas = touchRef.get("gas"), sr = touchRef.get("steerR"), sl = touchRef.get("steerL"), pb = touchRef.get("pedalBrake");
        if (!gasDown) { gasDown = true; touchRef.layout(); boolean r = touchRef.touchDown((int) gas.x, (int) (com.badlogic.gdx.Gdx.graphics.getHeight() - gas.y), 7, 0); System.out.println("[SCN] real touchDown on GAS -> handled=" + r + " held=" + gas.held); }
        if (stepT >= 6f && stepT <= 9f) { if (gas.held) touchRef.touchUp(0, 0, 7, 0); pb.held = true; } else { pb.held = false; if (stepT > 9f) gas.held = true; }
        float rs = roadSteer(v); sr.held = rs > 0.2f; sl.held = rs < -0.2f;
        if (stepT > 1f && stepT < 1.03f) System.out.println("[SCN] touch gas held=" + gas.held + " driveMode=" + touchRef.driveMode + " active=" + touchRef.active(gas) + " speed=" + v.speed);
        if (stepT > 12f) { System.out.println("[SCN] touchdrive end speed=" + v.speed); step = 99; stepT = 0; }
    }

    private void drive(Controls c) {
        if (step == 0) { enterCar("sports"); next(); }
        Vehicle v = w.player.vehicle;
        if (v == null) {
            if (step >= 20) return;
            if (stepT > 2 && !w.player.dead) { System.out.println("[SCN] player left vehicle at step " + step + " (dead=" + w.player.dead + ") restart"); restarts++; if (restarts > 3) step = 20; else { step = 0; stepT = 0; } }
            return;
        }
        if (step == 1 && stepT > 1f && stepT < 1.03f) { Car cc = (Car) v; System.out.println("[SCN] car " + cc.pos + " dead=" + cc.dead + " expl=" + cc.exploded + " max=" + cc.maxSpeed + " acc=" + cc.accel + " mY=" + c.moveY + " spd=" + cc.speed + " slip=" + cc.slip + " yaw=" + cc.yaw + " onplayer=" + w.player.pos + " tile=" + w.city.tileAt(cc.pos.x, cc.pos.z)); }
        if (step == 1) { c.moveY = 1; c.moveX = roadSteer(v); if (stepT > 8) next(); }
        else if (step == 2) { c.moveY = 1; c.moveX = 0.9f; c.brake = true; if (stepT > 3) next(); }  // drift
        else if (step == 3) { c.moveY = -1; if (stepT > 3) next(); } // reverse / brake
        else if (step == 4) { c.moveY = 1; c.moveX = roadSteer(v); if (stepT > 14) next(); } // der Strasse folgen
        else if (step == 5) { c.actionPressed = true; next(); }
        else if (step == 6) { c.moveX = 0.5f; if (stepT > 3 && w.player.vehicle != null) { System.out.println("[SCN] could not exit car at speed " + v.speed); } if (w.player.vehicle == null) next(); if (stepT > 10) next(); }
        else if (step == 7) { c.moveY = 1; if (stepT > 3) next(); }
        else if (step == 8) { // respawn after wrecking
            if (stepT > 1) { enterCar(null); next(); }
        }
        else if (step == 9) { c.moveY = 1; if (stepT > 6) { Car cc = (Car) w.player.vehicle; if (cc != null) cc.damage(5000, null); next(); } }
        else if (step == 10) { if (stepT > 3) System.out.println("[SCN] after explosion: dead=" + w.player.dead + " veh=" + w.player.vehicle); if (stepT > 8) next(); }
        else if (step == 11) { if (stepT == stepT && stepT > 0) { c.actionPressed = true; } }
        if (v != null && Math.abs(v.speed) < 0.3f && step >= 1 && step <= 4 && c.moveY != 0) {
            noMoveT += 1f / 60; if (noMoveT > 3) { System.out.println("[SCN] car stuck?! step=" + step); noMoveT = 0; }
        } else noMoveT = 0;
    }

    // ---------------- shoot ----------------
    private Character nearestNpc(boolean police) {
        Character best = null;
        for (Character n : w.npcs) {
            if (n.dead || n.removed) continue;
            if ((n instanceof Officer) != police) continue;
            if (!police && !(n instanceof ch.blockcity.npc.Pedestrian)) continue;
            if (best == null || n.pos.dst2(w.player.pos) < best.pos.dst2(w.player.pos)) best = n;
        }
        return best;
    }

    private void newWeap(Controls c) {
        WeaponSystem wsys = WeaponSystem.get(w);
        int a = argInt();
        int id = a == 0 ? Weapon.KATANA : a == 1 ? Weapon.MINIGUN : Weapon.REVOLVER;
        if (step == 0) {
            w.money = 100000;
            w.player.health = w.player.maxHealth = 200;
            if (a == 3) {
                CityMap.PointOfInterest p = w.city.nearestPoi("weapon_shop", w.player.pos);
                if (p != null) { tp(p.pos.x, p.pos.z); wsys.openShop(p); }
                System.out.println("[SCN] newweap shop open=" + (wsys.shopOpen != null));
                step = 9; return;
            }
            wsys.giveWeapon(id, 400); wsys.select(id);
            System.out.println("[SCN] newweap " + Weapon.ALL[id].name + " owned=" + wsys.hasWeapon(id) + " clip=" + wsys.clip[id]);
            next();
        } else if (step == 1) {
            if (stepT < 0.2f) { Character n = nearestNpc(false); if (n != null) tp(n.pos.x - (id == Weapon.KATANA ? 1.8f : 8f), n.pos.z); }
            Character n = nearestNpc(false);
            if (n == null) return;
            float dx = n.pos.x - w.player.pos.x, dz = n.pos.z - w.player.pos.z;
            w.camera.yaw = MathUtils.atan2(dx, dz);
            c.fire = stepT > 0.5f;
            if (stepT > 0.9f && (int) (stepT * 4) % 4 == 0) System.out.println("[SCN] newweap t=" + stepT + " npcHp=" + n.health + " clip=" + wsys.clip[id] + " res=" + wsys.reserve[id] + " cur=" + wsys.current);
            if (stepT > 4) next();
        }
    }

    /** Schneebälle auf den nächsten Passanten. */
    /** Der Reihe nach alle Gehege füttern (oder nur eines mit BLOCKCITY_SCN_ARG). */
    private void tierpark(Controls c) {
        ch.blockcity.world.Tierpark p = w.system(ch.blockcity.world.Tierpark.class);
        String arg = wert("BLOCKCITY_SCN_ARG", null);
        int a = arg != null && !arg.isEmpty() ? Integer.parseInt(arg) : step / 2;
        if (a > 3) { if (stepT < .05f) System.out.println("[TIERPARK] gefüttert " + p.gefuettert() + " Geld " + w.money); return; }
        if (step % 2 == 0) {
            com.badlogic.gdx.math.Vector3 o = p.davor(a);
            tp(o.x, o.z); w.player.yaw = w.camera.yaw = o.y; w.camera.pitch = .3f; next();
        } else {
            if (stepT > .7f && stepT < .8f) c.actionPressed = true;
            if (arg == null && stepT > 1.5f) next();
        }
    }

    private void schnee(Controls c) {
        Character n = nearestNpc(false);
        if (n == null) return;
        float dx = n.pos.x - w.player.pos.x, dz = n.pos.z - w.player.pos.z, l = (float) Math.sqrt(dx * dx + dz * dz);
        if (step == 0 && stepT > 2) { tp(n.pos.x - 8, n.pos.z); c.aimPressed = true; next(); return; }
        if (step == 0) return;
        if (l > 25) tp(n.pos.x - 8, n.pos.z);
        com.badlogic.gdx.graphics.PerspectiveCamera k = w.camera.cam;
        float zx = n.pos.x - k.position.x, zz = n.pos.z - k.position.z;
        w.camera.yaw += MathUtils.sin(MathUtils.atan2(zx, zz) - MathUtils.atan2(k.direction.x, k.direction.z));
        w.camera.pitch += ((k.position.y - n.pos.y - 1.2f) / Math.max(1, (float) Math.sqrt(zx * zx + zz * zz)) + k.direction.y) * .5f;
        c.fire = stepT > 1;
    }

    private void shoot(Controls c) {
        WeaponSystem wsys = WeaponSystem.get(w);
        if (step == 0) {
            for (int i = 0; i < Weapon.ALL.length; i++) wsys.giveWeapon(i, 200);
            wsys.select(Weapon.PISTOL);
            w.player.health = w.player.maxHealth = 100;
            next();
            System.out.println("[SCN] weapons given");
        }
        if (step == 1) { // teleport next to nearest ped, shoot
            if (stepT < 0.2f) { Character n = nearestNpc(false); if (n != null) tp(n.pos.x - 6, n.pos.z); }
            Character n = nearestNpc(false);
            if (n == null) { if (stepT > 5) next(); return; }
            float dx = n.pos.x - w.player.pos.x, dz = n.pos.z - w.player.pos.z;
            if (dx * dx + dz * dz > 40 * 40) tp(n.pos.x - 6, n.pos.z);
            w.camera.yaw = MathUtils.atan2(dx, dz);
            c.fire = true;
            if ((int) (stepT * 3) % 20 == 0) wsys.select(((int) stepT / 6) % 2 == 0 ? Weapon.PISTOL : Weapon.SMG);
            if (stepT > 25 || w.wantedLevel >= 3) next();
        } else if (step == 2) { // wait for police, stand still, fire at officers
            Character o = nearestNpc(true);
            if (o != null) {
                float dx = o.pos.x - w.player.pos.x, dz = o.pos.z - w.player.pos.z;
                w.camera.yaw = MathUtils.atan2(dx, dz);
                c.fire = true;
            }
            if (w.player.dead) { System.out.println("[SCN] player died, waiting for respawn"); next(); }
            if (stepT > 40) next();
        } else if (step == 3) { // respawn
            if (!w.player.dead && stepT > 1) { System.out.println("[SCN] respawned hp=" + w.player.health + " pos=" + w.player.pos); next(); }
            if (stepT > 10) { System.out.println("[SCN] !!! never respawned"); next(); }
        } else if (step == 4) { // kill player manually to test death
            w.player.damage(1000, null);
            next();
        } else if (step == 5) {
            if (!w.player.dead && stepT > 2) { System.out.println("[SCN] respawn2 ok money=" + w.money + " wanted=" + w.wantedLevel); next(); }
            if (stepT > 10) { System.out.println("[SCN] !!! never respawned 2"); next(); }
        }
    }

    // ---------------- wanted5 ----------------
    private Car pz;
    /** Armee bei fünf Sternen. BLOCKCITY_ARG: fuss (zu Fuss stehen), panzer (selber einen fahren), modell (nur anschauen). */
    private void armee(Controls c) {
        String art = ch.blockcity.debug.TestScenario.wert("BLOCKCITY_ARG", "fuss");
        var p = w.player;
        if (step == 0 && stepT > 1) {
            pz = enterCar(art.equals("panzer") || art.equals("modell") ? "panzer" : null);
            if (!art.equals("panzer")) p.exitVehicle(w);
            if (art.equals("modell")) { pz.turmYaw = pz.yaw + 0.7f; VehicleFactory.create(w, "armee", pz.pos.x + pz.forwardX() * 8, pz.pos.z + pz.forwardZ() * 8, pz.yaw); }
            if (!art.equals("modell")) WantedSystem.addHeat(w, 500);
            next();
        } else if (step == 1) {
            if (System.getenv("BLOCKCITY_STERBLICH") == null) p.health = p.maxHealth;
            if (!art.equals("modell") && w.wantedLevel < 5) WantedSystem.addHeat(w, 100);
            if (art.equals("panzer")) { c.fire = stepT > 5 && stepT % 3 < 0.1f; w.camera.yaw += 0.004f; c.moveY = stepT % 12 < 4 ? 0.6f : 0; }
            if (System.getenv("BLOCKCITY_WEIT") != null) {
                w.camera.override = true; w.camera.overrideFov = 60;
                w.camera.overridePos.set(p.pos.x + (art.equals("modell") ? 7 : 13), p.pos.y + (art.equals("modell") ? 4 : 13), p.pos.z + (art.equals("modell") ? 9 : 17)); w.camera.overrideLook.set(p.pos.x, p.pos.y + 0.8f, p.pos.z);
            }
            if (stepT % 4 < 0.02f) System.out.println("[SCN] " + w.system(ch.blockcity.police.PoliceSystem.class).armee() + " Leben " + (int) p.health + (p.dead ? " tot" : "") + " Sterne " + w.wantedLevel);
        }
    }

    private void wanted5(Controls c) {
        if (step == 0 && stepT > 1) {
            WantedSystem.addHeat(w, 500);
            System.out.println("[SCN] heat added -> wanted=" + w.wantedLevel);
            Car car = enterCar("sports");
            next();
        }
        if (step == 1) {
            w.player.health = w.player.maxHealth; if (w.player.vehicle != null) w.player.vehicle.health = w.player.vehicle.maxHealth;
            c.moveY = 1; c.moveX = w.player.vehicle != null ? roadSteer(w.player.vehicle) : 0f;
            if ((int) t % 5 == 0 && stepT % 1 < 0.02f) {
                int pc = 0, off = 0;
                for (Vehicle v : w.vehicles) if (v.police) pc++;
                for (Character n : w.npcs) if (n instanceof Officer) off++;
                System.out.println("[SCN] policeCars=" + pc + " officers=" + off + " wanted=" + w.wantedLevel);
            }
            if (w.wantedLevel < 5 && stepT % 3 < 0.02f) WantedSystem.addHeat(w, 100);
            if (stepT > 60) next();
        } else if (step == 2) {
            WantedSystem.clear(w);
            if (stepT > 5) next();
        }
    }

    // ---------------- fly ----------------
    private Aircraft findAircraft(Class<?> cls) {
        Aircraft best = null;
        for (Vehicle v : w.vehicles) if (cls.isInstance(v) && !v.removed && (best == null || v.pos.dst2(w.player.pos) < best.pos.dst2(w.player.pos))) best = (Aircraft) v;
        return best;
    }

    private final int flyArg = argInt();
    private void westflug(Controls c) {
        if (step==0) {
            tp(CityMap.cellCenter(144),CityMap.cellCenter(599)+4);
            for (Vehicle v:w.vehicles) if (v instanceof Airplane a && a.spec==Airplane.PROP && a.pos.dst2(w.player.pos)<100) {
                w.player.enterVehicle(w,a);
                a.pos.set(CityMap.cellCenter(82),a.gearH,CityMap.cellCenter(581));
                a.yaw=MathUtils.HALF_PI;
                w.camera.snapTo(w);
                next();
                return;
            }
            return;
        }
        if (!(w.player.vehicle instanceof Airplane a) || a.exploded) throw new IllegalStateException("Ich habe die Maschine verloren");
        c.up=step==1;
        c.down=step==2 && a.throttle>.61f || step>=3;
        float ziel=step==1?.17f:step==2?-.085f:0;
        c.moveY=MathUtils.clamp((a.pitch-ziel)*6,-.7f,.7f);
        if (step==1 && a.altAgl>=12 && !a.grounded || step==2 && a.grounded || step==3 && a.speed<.05f) {
            if (w.city.tileAt(a.pos.x,a.pos.z)!=CityMap.RUNWAY) throw new IllegalStateException("Ich bin neben der Piste");
            System.out.println("[Westfeld] "+step+" Ort "+a.pos+" Höhe "+a.altAgl+" Tempo "+a.speed);
            next();
        }
    }

    private void fly(Controls c) {
        if (step == 0) {
            CityMap.PointOfInterest ap = w.city.nearestPoi("airport", w.player.pos);
            tp(ap.pos.x, ap.pos.z);
            if (stepT > 1) {
                Aircraft a = null;
                for (Vehicle v : w.vehicles) if (v instanceof Airplane && ((Airplane) v).spec == (flyArg == 2 ? Airplane.JET : flyArg == 1 ? Airplane.STUNT : Airplane.PROP)) a = (Aircraft) v;
                if (a == null) { System.out.println("[SCN] !!! no airplane found"); next(); step = 99; return; }
                System.out.println("[SCN] plane at " + a.pos + " yaw=" + a.yaw + " dist=" + a.pos.dst(w.player.pos));
                tp(a.pos.x, a.pos.z + 3);
                w.player.enterVehicle(w, a);
                next();
            }
        } else if (step == 1) {
            c.moveY = 0; c.up = false;
            if (stepT > 1) next();
        } else if (step == 2) { // takeoff roll: throttle (moveY? up?)
            c.up = true; c.moveY = 0.0f;
            Aircraft a = (Aircraft) w.player.vehicle;
            if (a != null && stepT > 5 && stepT % 5 < 0.02f) System.out.println("[SCN] roll spd=" + a.speed + " grounded=" + a.grounded + " alt=" + a.altAgl + " thr=" + a.throttle);
            if (a != null && !a.grounded) { System.out.println("[SCN] airborne after " + stepT + "s"); next(); }
            else if (stepT > 40) { System.out.println("[SCN] !!! could not take off, spd=" + (a == null ? -1 : a.speed)); next(); }
            if (a != null && a.speed > 30) c.moveY = -0.6f; // pull up (stick back = negative)
        } else if (step == 3) {
            c.up = true; c.moveY = -0.4f;
            Aircraft a = (Aircraft) w.player.vehicle;
            if (a == null) { next(); return; }
            if (a.altAgl > 80 || stepT > 25) { System.out.println("[SCN] climbed alt=" + a.altAgl + " spd=" + a.speed); next(); }
        } else if (step == 4) {
            c.up = true; c.moveX = 0.6f; c.moveY = 0;
            if (flyArg >= 10) { c.moveY = 1f; }
            if (stepT > 8) next();
        } else if (step == 5) {
            c.actionPressed = true; next();
        } else if (step == 6) {
            if (stepT > 40 || (w.player.onGround && stepT > 2)) { System.out.println("[SCN] landed? onGround=" + w.player.onGround + " chute=" + ch.blockcity.aircraft.AircraftSystem.get(w).isParachuting() + " y=" + w.player.pos.y); next(); }
        }
    }

    // ---------------- heli ----------------
    private void heli(Controls c) {
        if (step == 0) {
            CityMap.PointOfInterest ap = w.city.nearestPoi("airport", w.player.pos);
            tp(ap.pos.x + 200, ap.pos.z + 40);
            if (stepT > 1.5f) {
                Aircraft a = findAircraft(Helicopter.class);
                if (a == null) { System.out.println("[SCN] !!! no heli found"); step = 99; return; }
                System.out.println("[SCN] heli at " + a.pos);
                tp(a.pos.x + 2, a.pos.z);
                w.player.enterVehicle(w, a);
                next();
            }
        } else if (step == 1) { c.up = true; if (stepT > 8) next(); }
        else if (step == 2) { c.moveY = 1; c.up = stepT < 3; if (stepT > 10) next(); }
        else if (step == 3) { c.moveX = 1; if (stepT > 5) next(); }
        else if (step == 4) { c.down = true; Aircraft a = (Aircraft) w.player.vehicle; if (a != null && a.grounded) next(); if (stepT > 40) { System.out.println("[SCN] !!! could not land"); next(); } }
        else if (step == 5) { c.actionPressed = true; next(); }
        else if (step == 6) { if (stepT > 2) { System.out.println("[SCN] after landing exit: veh=" + w.player.vehicle); next(); } }
    }

    // ---------------- mission ----------------
    private int mIdx = argInt();
    private static int argInt() { try { return Integer.parseInt(System.getenv("BLOCKCITY_SCN_ARG")); } catch (Exception e) { return 0; } } private String lastObj = ""; private float mT;
    private void mission(Controls c) {
        MissionSystem ms = MissionSystem.get(w);
        WeaponSystem wsys = WeaponSystem.get(w);
        if (!wsys.hasWeapon(Weapon.SMG)) { wsys.giveWeapon(Weapon.SMG, 900); wsys.select(Weapon.SMG); } if (wsys.reserve[Weapon.SMG] < 100) wsys.addAmmo(Weapon.SMG, 500); if (wsys.current != Weapon.SMG) wsys.select(Weapon.SMG);
        w.player.health = w.player.maxHealth;
        if (w.player.dead) return;
        if (step == 0) {
            if (mIdx >= ms.story.length) { step = 2; stepT = 0; return; }
            ms.begin(ms.story[mIdx]); mT = 0;
            System.out.println("[SCN] START story " + mIdx + " '" + ms.story[mIdx].title + "' money=" + w.money);
            step = 1; stepT = 0;
        } else if (step == 1) {
            Mission m = ms.active; mT += 1f / 60;
            if (m == null) { System.out.println("[SCN] END story " + mIdx + " completed=" + ms.completedCount() + " money=" + w.money + " banner=" + ms.bannerTitle + " / " + ms.bannerText); mIdx++; step = 0; stepT = 0; return; }
            if (!m.objective.equals(lastObj)) { lastObj = m.objective; System.out.println("[SCN]   obj: " + lastObj + " target=" + m.hasTarget + (m.hasTarget ? " " + m.target : "") + " veh=" + w.player.vehicle); }
            String ol = m.objective.toLowerCase();
            boolean wantCar = ol.contains("klaue") || ol.contains("steig") || ol.contains("auto") || ol.contains("wagen");
            if (wantCar && w.player.vehicle == null && stepT > 2f) {
                Vehicle best = null;
                for (Vehicle v : w.vehicles) if (!v.dead && v.driver == null && (best == null || v.pos.dst2(m.hasTarget ? m.target : w.player.pos) < best.pos.dst2(m.hasTarget ? m.target : w.player.pos))) best = v;
                if (best != null) { tp(best.pos.x + 2, best.pos.z); w.player.enterVehicle(w, best); System.out.println("[SCN]   entered " + best.displayName); }
                stepT = 0;
            } else if (m.hasTarget && ol.contains("ausschalten")) {
                float dx = m.target.x - w.player.pos.x, dz = m.target.z - w.player.pos.z;
                if (dx * dx + dz * dz > 20 * 20 || w.player.vehicle != null) { if (w.player.vehicle != null) w.player.exitVehicle(w); tp(m.target.x - 9, m.target.z); }
                w.camera.yaw = MathUtils.atan2(dx, dz); c.fire = true;
                if ((int) (mT * 60) % 120 == 0) { Vehicle nv = w.nearestVehicle(m.target, 5f); WeaponSystem ws2 = WeaponSystem.get(w); System.out.println("[SCN]   chase: dist=" + (int) Math.sqrt(dx * dx + dz * dz) + " vehHp=" + (nv == null ? "none" : nv.displayName + ":" + nv.health + " spd=" + nv.speed) + " tgt=" + (ws2.target == null ? "null" : ws2.target.getClass().getSimpleName()) + " clip=" + ws2.clip[ws2.current] + " res=" + ws2.reserve[ws2.current] + " wpn=" + ws2.current + " reload=" + ws2.reloading); }
            } else if (m.hasTarget && stepT > 2f) { tp(m.target.x, m.target.z); if (w.player.vehicle != null) { w.player.vehicle.pos.set(w.player.pos); } stepT = 1.0f; }
            if (mT > 50) { System.out.println("[SCN] !!! mission timeout idx=" + mIdx + " obj=" + m.objective + " st=" + m.state); ms.cancelActive(); mIdx++; step = 0; stepT = 0; }
        } else if (step == 2) {
            System.out.println("[SCN] now taxi job");
            com.badlogic.gdx.math.Vector3 rp2 = ch.blockcity.missions.Places.nearestRoad(w.city, w.player.pos.x, w.player.pos.z, new com.badlogic.gdx.math.Vector3());
            Car taxi = VehicleFactory.create(w, "taxi", rp2.x, rp2.z, ch.blockcity.missions.Places.roadYaw(w.city, rp2.x, rp2.z));
            w.player.enterVehicle(w, taxi);
            ms.begin(Jobs.taxi());
            step = 3; stepT = 0; mT = 0;
        } else if (step == 3) {
            Mission m = ms.active; mT += 1f / 60;
            if (m == null) { System.out.println("[SCN] taxi ended money=" + w.money); step = 4; return; }
            if (!m.objective.equals(lastObj)) { lastObj = m.objective; System.out.println("[SCN]   taxi obj: " + lastObj); }
            if (m.hasTarget && stepT > 1.5f) { Car cc = (Car) w.player.vehicle; if (cc != null) cc.speed = 0; w.player.pos.set(m.target.x, 0, m.target.z); if (cc != null) { cc.pos.set(m.target.x, 0, m.target.z); } stepT = 0; }
            if (mT > 40) { System.out.println("[SCN] taxi done money=" + w.money + " earned? "); ms.cancelActive(); step = 4; }
        }
    }

    // ---------------- loot ----------------
    private int lootMoney0, kills0;
    private void loot(Controls c) {
        WeaponSystem wsys = WeaponSystem.get(w);
        ch.blockcity.npc.PickupSystem ps = w.system(ch.blockcity.npc.PickupSystem.class);
        if (step == 0) { wsys.giveWeapon(Weapon.PISTOL, 200); wsys.select(Weapon.PISTOL); lootMoney0 = w.money; next(); }
        else if (step == 1) {
            Character n = nearestNpc(false);
            if (n == null) return;
            float dx = n.pos.x - w.player.pos.x, dz = n.pos.z - w.player.pos.z;
            if (dx * dx + dz * dz > 14 * 14) tp(n.pos.x - 7, n.pos.z);
            w.camera.yaw = MathUtils.atan2(dx, dz); c.fire = true;
            int active = 0; for (ch.blockcity.npc.PickupSystem.Pickup p : ps.all()) if (p.active && p.type.equals("cash")) active++;
            if (active > 0) { System.out.println("[SCN] cash pickups on ground: " + active + " (kills ok)"); next(); }
            if (stepT > 40) { System.out.println("[SCN] !!! no cash dropped in 40s"); next(); }
        } else if (step == 2) {
            ch.blockcity.npc.PickupSystem.Pickup best = null;
            for (ch.blockcity.npc.PickupSystem.Pickup p : ps.all()) if (p.active && p.type.equals("cash") && (best == null || p.pos.dst2(w.player.pos) < best.pos.dst2(w.player.pos))) best = p;
            if (best == null) { System.out.println("[SCN] looted: money " + lootMoney0 + " -> " + w.money); next(); return; }
            tp(best.pos.x, best.pos.z);
            if (stepT > 6) { System.out.println("[SCN] !!! pickup not collected at " + best.pos + " player " + w.player.pos + " active=" + best.active); next(); }
        }
    }

    // ---------------- carjack / exit ----------------
    private Car jacked;
    private void carjack(Controls c) {
        if (step == 0) {
            Car best = null;
            for (Vehicle v : w.vehicles) if (v instanceof Car && v.driver != null && !v.police && Math.abs(v.speed) > 3 && (best == null || v.pos.dst2(w.player.pos) < best.pos.dst2(w.player.pos))) best = (Car) v;
            if (best == null) { if (stepT > 10) { System.out.println("[SCN] !!! no moving traffic car with driver found"); step = 99; } return; }
            jacked = best; System.out.println("[SCN] target car " + best.displayName + " spd=" + best.speed + " driver=" + best.driver.getClass().getSimpleName());
            tp(best.pos.x - best.forwardX() * 3, best.pos.z - best.forwardZ() * 3); next();
        } else if (step == 1) {
            // stand next to the car, press E when it is close
            if (jacked.pos.dst(w.player.pos) < 4f || stepT > 3) { c.actionPressed = true; next(); }
            else tp(jacked.pos.x + 1.5f, jacked.pos.z);
        } else if (step == 2) {
            System.out.println("[SCN] after E: playerVeh=" + w.player.vehicle + " driver=" + jacked.driver + " wanted=" + w.wantedLevel + " same=" + (w.player.vehicle == jacked));
            next();
        } else if (step == 3) {
            c.moveY = 1; if (stepT > 5) next();
        } else if (step == 4) {
            c.moveY = -1; if (Math.abs(jacked.speed) < 2 || stepT > 6) next();
        } else if (step == 5) {
            c.actionPressed = true; next();
        } else if (step == 6) {
            System.out.println("[SCN] after exit: veh=" + w.player.vehicle + " pos=" + w.player.pos + " car=" + jacked.pos + " spd=" + jacked.speed);
            if (stepT > 1.0f) { c.actionPressed = true; next(); }
        } else if (step == 7) {
            System.out.println("[SCN] re-enter: veh=" + w.player.vehicle); next();
        }
    }

    // ---------------- evade ----------------
    // BLOCKCITY_EVADE_LEVEL=1..5 (Standard 3), BLOCKCITY_EVADE_MODE=stand|drive (Standard drive)
    private float evHeading, evStart;
    private void evade(Controls c) {
        int lvl = 3; try { lvl = Integer.parseInt(System.getenv("BLOCKCITY_EVADE_LEVEL")); } catch (Exception e) { }
        boolean stand = "stand".equals(System.getenv("BLOCKCITY_EVADE_MODE"));
        w.player.health = w.player.maxHealth;
        if (w.player.vehicle != null) w.player.vehicle.health = w.player.vehicle.maxHealth;
        if (step == 0 && stepT > 1) {
            if (!stand) enterCar("sports");
            WantedSystem.addHeat(w, lvl - 0.2f);
            evHeading = w.player.vehicle != null ? w.player.vehicle.yaw : 0f;
            System.out.println("[SCN] EVADE start mode=" + (stand ? "stand" : "drive") + " level=" + w.wantedLevel);
            next();
        } else if (step == 1) {
            if (!stand) evDrive(c);
            if (w.wantedLevel == 0) { System.out.println("[SCN] EVADE RESULT: wanted cleared after " + stepT + "s (" + (stand ? "stand" : "drive") + ", level " + lvl + ")"); next(); }
            else if (stepT > (stand ? 70 : 160)) { System.out.println("[SCN] EVADE RESULT: still wanted=" + w.wantedLevel + " after " + stepT + "s (" + (stand ? "stand" : "drive") + ", level " + lvl + ")"); next(); }
            if (w.player.dead) { System.out.println("[SCN] EVADE RESULT: player died after " + stepT + "s"); next(); }
        }
    }

    /** Fahrt mit festem Zielwinkel, bevorzugt Strassenfelder voraus. */
    private void evDrive(Controls c) {
        Vehicle v = w.player.vehicle;
        if (v == null) { evNoVeh += 1f / 60; if (evNoVeh > 1.5f && !w.player.dead) { evNoVeh = 0; enterCar("sports"); evStuck = 0; } return; }
        evNoVeh = 0;
        float best = -1e9f, bestH = v.yaw;
        for (int i = -5; i <= 5; i++) {
            float h = v.yaw + i * 0.25f;
            float sx = MathUtils.sin(h), sz = MathUtils.cos(h);
            float sc = -Math.abs(i) * 0.4f;
            for (int k = 1; k <= 3; k++) {
                byte tt = w.city.tileAt(v.pos.x + sx * 12f * k, v.pos.z + sz * 12f * k);
                if (CityMap.roadTile(tt)) sc += 2f; else if (tt == CityMap.BUILDING || tt == CityMap.WATER || tt == CityMap.TREE) sc -= 4f;
            }
            float dd = h - evHeading;
            while (dd > MathUtils.PI) dd -= MathUtils.PI2;
            while (dd < -MathUtils.PI) dd += MathUtils.PI2;
            sc -= Math.abs(dd) * 0.6f;
            if (sc > best) { best = sc; bestH = h; }
        }
        float diff = bestH - v.yaw;
        c.moveY = 1;
        c.moveX = MathUtils.clamp(evSign * diff * 2f, -1f, 1f);
        // Ziel-Winkel langsam drehen, falls es nicht weitergeht
        if (Math.abs(v.speed) < 2f) { evStuck += 1f / 60; if (evStuck > 2f) { evHeading += 1.2f; evStuck = 0; c.moveY = -1; } } else evStuck = 0;
    }
    private float evStuck, evNoVeh; private final float evSign = -1f;

    // ---------------- soak ----------------
    private void soak(Controls c) {
        c.moveY = 1; c.moveX = 0.3f * MathUtils.sin(t * 0.3f);
        c.lookDX += 1.5f * MathUtils.sin(t * 0.2f);
        if ((int) (t * 2) % 17 == 0) c.sprint = true;
        if (stepT > 6) {
            stepT = 0;
            switch (w.rnd.nextInt(6)) {
                case 0: c.actionPressed = true; break;
                case 1: c.jump = true; break;
                case 2: c.hornPressed = true; break;
                case 3: WantedSystem.addHeat(w, 60); break;
                case 4: { WeaponSystem ws = WeaponSystem.get(w); ws.giveWeapon(Weapon.PISTOL, 100); ws.select(Weapon.PISTOL); break; }
                default: if (w.player.vehicle == null) enterCar(null); break;
            }
        }
        if (w.player.vehicle == null && w.rnd.nextInt(600) == 0) c.fire = true;
        if (w.player.vehicle != null && noMoveT > 20) { c.actionPressed = true; noMoveT = 0; }
        noMoveT += 1f / 60;
    }
}
