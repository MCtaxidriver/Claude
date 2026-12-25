package ch.blockcity.debug;

import ch.blockcity.GameWorld;
import ch.blockcity.input.Controls;
import ch.blockcity.missions.Chapter2;
import ch.blockcity.missions.Mission;
import ch.blockcity.missions.MissionSystem;

/** QA2: Szenarien fuer neuere Features (Kapitel 2 usw.). Aufruf aus TestScenario.script (default-Zweig). */
final class TestScenario2 {
    private TestScenario2() {}
    private static float t, lastLog;
    private static int step;
    private static String lastObj = "";

    private static final int[][] VERKEHR = {{267,267},{231,204},{213,303},{613,178},{667,205},{602,435},{614,650},{438,624},{160,681},{327,645},{440,240},{404,400},{94,99},{581,96},{700,300},{470,190}};
    private static final java.util.IdentityHashMap<Object, float[]> steht = new java.util.IdentityHashMap<>();
    private static int ort = -1, autos, stau, knaeuel, fertig;
    private static float messT;
    /** Ich fahre alle Gebiete ab und zähle Autos, die lange stehen oder ineinander stecken. */
    private static void verkehr(GameWorld w, float dt) {
        int k = (int) (t / 30f);
        if (k != ort) {
            if (ort >= 0 && ort < VERKEHR.length) System.out.println("[VERKEHR] " + VERKEHR[ort][0] + "," + VERKEHR[ort][1] + " autos=" + autos + " stehen=" + stau + " ineinander=" + knaeuel);
            ort = k; steht.clear(); autos = stau = knaeuel = 0;
            if (k >= VERKEHR.length) { if (fertig++ == 0) System.out.println("[VERKEHR] fertig"); return; }
            w.player.pos.set(ch.blockcity.city.CityMap.cellCenter(VERKEHR[k][0] + 1), 0, ch.blockcity.city.CityMap.cellCenter(VERKEHR[k][1] + 1));
        }
        w.player.health = w.player.maxHealth;
        if (k >= VERKEHR.length || (messT -= dt) > 0) return;
        messT = 1f; autos = Math.max(autos, w.vehicles.size);
        for (int i = 0; i < w.vehicles.size; i++) {
            var a = w.vehicles.get(i);
            float[] s = steht.computeIfAbsent(a, q -> new float[3]);
            if (Math.abs(a.pos.x - s[0]) + Math.abs(a.pos.z - s[1]) < .4f) s[2]++; else { s[0] = a.pos.x; s[1] = a.pos.z; s[2] = 0; }
            if (s[2] == 18 && w.city.roads.andereFahrbahn(-1, a.pos.x, a.pos.z, -1.2f)) { stau++; System.out.println("[VERKEHR]  steht " + a.displayName + " " + a.pos.x / 8 + "," + a.pos.z / 8 + " fahrer=" + (a.driver != null)); }
            if (a.isAircraft()) continue;
            for (int j = i + 1; j < w.vehicles.size; j++) {
                var b = w.vehicles.get(j);
                float dx = a.pos.x - b.pos.x, dz = a.pos.z - b.pos.z;
                if (!b.isAircraft() && Math.abs(a.pos.y - b.pos.y) < 1 && dx * dx + dz * dz < 2.2f) { knaeuel++; System.out.println("[VERKEHR]  ineinander " + a.displayName + "/" + b.displayName + " " + a.pos.x / 8 + "," + a.pos.z / 8); }
            }
        }
    }

    static void run(String name, GameWorld w, Controls c, float dt) {
        ch.blockcity.aircraft.AircraftModels.registerAll(w.models);
        t += dt;
        if (name.equals("c2")) c2(w, dt);
        else if (name.equals("verkehr")) verkehr(w, dt);
        else if (name.equals("dialog")) dialog(w, dt);
        else if (name.equals("cheats")) {
            if (step == 0 && t > 1f) {
                step = 1;
                ch.blockcity.activities.PhoneHud.debugToggle(0);
                float h0 = w.player.health; w.player.damage(50f, null);
                System.out.println("[SCN2] godmode max=" + w.player.maxHealth + " before=" + h0 + " after=" + w.player.health);
                ch.blockcity.activities.PhoneHud.debugToggle(3);
                ch.blockcity.activities.PhoneHud.debugCheats();
            }
        }
        else if (name.equals("landmarks")) {
            if (step == 0 && t > 1f) {
                step = 1;
                ch.blockcity.world.Landmarks lm = ch.blockcity.world.Landmarks.get(w);
                int a = arg(); com.badlogic.gdx.math.Vector3 v = new com.badlogic.gdx.math.Vector3(); float[] yaw = {0};
                for (int i = 0; i < lm.list.size; i++) System.out.println("[LM] " + i + " " + lm.list.get(i).name + " " + (int) lm.list.get(i).x + "," + (int) lm.list.get(i).z);
                if (a == 200) { for (int i = 0; i < lm.list.size; i++) { ch.blockcity.world.Landmarks.Lm l = lm.list.get(i); com.badlogic.gdx.math.Vector3 q = new com.badlogic.gdx.math.Vector3(l.x, l.y, l.z + 0f); } int n = w.city.extraBoxes.size / 5; float[] b = w.city.extraBoxes.items; int hits = 0; for (int i = 0; i < n; i++) { com.badlogic.gdx.math.Vector3 q = new com.badlogic.gdx.math.Vector3((b[i*5]+b[i*5+2])/2f, 0.2f, (b[i*5+1]+b[i*5+3])/2f); float x0 = q.x, z0 = q.z; if (w.city.resolveCircle(q, 0.5f, null)) hits++; } System.out.println("[LM] colliders=" + n + " pushedOut=" + hits); }
                boolean ok = a >= 100 && a < 200 ? lm.debugKofferNear(a - 100, v) : lm.debugViewpoint(a - 1, v, yaw);
                System.out.println("[LM] scenario arg=" + a + " ok=" + ok + " count=" + lm.list.size);
                if (ok) { w.player.pos.set(v.x, v.y + 0.2f, v.z); w.player.yaw = yaw[0]; w.camera.yaw = yaw[0]; w.camera.snapTo(w); }
            }
        }
        else if (name.equals("props")) props(w);
        else if (name.equals("benchsit")) {
            if (step == 0 && t > 1f) {
                step = 1;
                float[] o = new float[3];
                int cnt = 0;
                for (int x = 20; x < 380 && step == 1; x++) for (int z = 20; z < 380 && step == 1; z++)
                    if (ch.blockcity.render.CityRenderer.sidewalkBenchSeat(w.city, x, z, o) && ++cnt > 3) {
                        for (int k = 0; k < 3; k++) {
                            ch.blockcity.npc.Pedestrian p = new ch.blockcity.npc.Pedestrian(w);
                            p.placeAt(o[0] + k * 0.6f - 0.6f * 0, o[1]);
                            p.startSit(o[0], o[1], o[2], 200f); p.sitPose = true;
                            w.npcs.add(p);
                            break;
                        }
                        float bx = (float) Math.sin(o[2]), bz = (float) Math.cos(o[2]);
                        w.player.pos.set(o[0] + bx * 3.5f + bz * 2.5f, 0.3f, o[1] + bz * 3.5f - bx * 2.5f);
                        w.player.yaw = o[2] + 3.1416f - 0.6f; w.camera.yaw = w.player.yaw; w.camera.snapTo(w);
                        System.out.println("[BENCH] at " + o[0] + "," + o[1]);
                        step = 2;
                    }
            }
        }
        else if (name.equals("busstop")) busstopDog(w, false);
        else if (name.equals("dogwalk")) busstopDog(w, true);
        else if (name.equals("jogger")) jogCase(w);
        else if (name.equals("looks")) looks(w);
        else if (name.equals("outfit")) {
            if (step == 0) { step = 1; ch.blockcity.economy.EconomySystem.get(w).debugEquip(arg() > 0 ? arg() : 2, 1); w.player.yaw = w.camera.yaw + 3.14159f; }
        }
        else if (name.equals("armor")) {
            if (step == 0 && t > 1f) { step = 1; w.money = 1000; ch.blockcity.combat.WeaponSystem.get(w).buyArmor(); System.out.println("[ARM] bought armor=" + w.player.armor + " money=" + w.money); }
            else if (step == 1 && t > 4f) { step = 2; w.player.damage(20f, null); System.out.println("[ARM] after hit armor=" + w.player.armor + " hp=" + w.player.health); }
        }
        else if (name.equals("economy")) economy(w);
        else if (name.equals("wpn")) wpn(w);
        else if (name.equals("grenade")) grenade(w, c);
        else if (name.equals("boat") && arg() == 1) boatexit(w);
        else if (name.equals("menuclose")) { if (t > 2f && step == 0) { w.controls.menuPressed = true; step = 1; } if (t > 1f && t - lastLog > 1f) { lastLog = t; System.out.println("[SCN2] menu paused=" + w.paused + " t=" + (int) t); } }
        else if (name.equals("bike")) bike(w, c);
        else if (name.equals("svc")) svc(w, c);
        else if (name.equals("racering")) racering(w);
        else if (name.equals("swim")) swim(w, c, dt);
        else if (name.equals("map")) map(w, c, dt);
        else if (name.equals("dealers")) {
            ch.blockcity.city.CityMap.PointOfInterest p = w.city.nearestPoi("plane_shop", w.player.pos);
            if (p != null && step == 0 && t > 1.5f) { w.money = 500000; w.player.pos.set(p.pos.x, 0, p.pos.z); w.camera.snapTo(w); step = 1; t = 0; }
            else if (p != null && step == 1 && t > 1f) { c.actionPressed = true; step = 2; System.out.println("[SCN2] dealers menu " + p.name); for (ch.blockcity.city.CityMap.PointOfInterest q : w.city.pois) if (q.type.endsWith("_shop")) System.out.println("[SCN2] poi " + q.type + " " + q.name + " " + (int) q.pos.x + "," + (int) q.pos.z); }
        }
        else if (name.equals("misc") || name.equals("gang") || name.startsWith("event")) ch.blockcity.activities.Activities.get(w).debugRun(w, name, dt);
        else if (name.equals("shopw") || name.equals("shopc")) shopMenu(w, c, name.equals("shopw"));
        else if (name.equals("tuning")) tuning(w);
        else if (name.equals("showroom")) { if (step == 0 && t > 1.5f) { ch.blockcity.city.CityMap.PointOfInterest p = w.city.nearestPoi("car_shop", w.player.pos); if (p != null) { w.player.pos.set(p.pos.x + 3f, 0, p.pos.z + 5f); w.player.yaw = 3.14f; w.camera.yaw = 3.14f; w.camera.snapTo(w); } step = 1; } }
        else if (name.equals("phone")) phone(w);
        else if (name.equals("casino")) { if (step == 0 && t > 1f) { step = 1; ch.blockcity.activities.PhoneHud.debugCasino(arg()); if (arg() == 1) { ch.blockcity.activities.PhoneHud.debugHands(8); ch.blockcity.activities.PhoneHud.debugCasino(arg()); } } }
        else if (name.equals("missions")) missions(w);
        else if (name.equals("apps")) apps(w);
        else if (name.equals("storyapp")) { if (step == 0 && t > 1.5f) { step = 1; ch.blockcity.activities.PhoneHud.debugOeffne("STORY"); } }
        else if (name.startsWith("leute_")) LeuteScenario.lauf(w, c, name.substring(6), t, dt, arg());
        else if (name.equals("leute")) { // Nach zehn Sekunden vor die nächste laufende Person stellen
            if (step == 0 && t > 10) { step = 1;
                ch.blockcity.npc.Pedestrian n = null; int viele = -1;
                var ps = w.system(ch.blockcity.npc.PedestrianSystem.class).peds;
                for (var q : ps) { int k = 0; for (var r : ps) if (r.pos.dst2(q.pos) < 400) k++; if (k > viele && q.state == ch.blockcity.npc.Pedestrian.State.WALK) { viele = k; n = q; } }
                if (n != null) { w.player.pos.set(n.pos.x + com.badlogic.gdx.math.MathUtils.sin(n.yaw) * 7, 0, n.pos.z + com.badlogic.gdx.math.MathUtils.cos(n.yaw) * 7); w.player.yaw = n.yaw + com.badlogic.gdx.math.MathUtils.PI; w.camera.snapTo(w); }
                System.out.println("[STAND] Leute " + viele); }
        }
        else if (name.equals("stand")) { // Vor den Stand Nummer BLOCKCITY_SCN_ARG stellen und nach einer Weile etwas kaufen
            var alle = ch.blockcity.npc.Staende.get(w).alle;
            var q = alle.get(Integer.parseInt(ch.blockcity.debug.TestScenario.wert("BLOCKCITY_SCN_ARG", "0")) % alle.size);
            if (step == 0 && t > 0.5f) { step = 1; System.out.println("[STAND] " + alle.size + " Stände, Art " + q.art + " bei " + (int) q.x + "," + (int) q.z);
                w.player.pos.set(q.x + com.badlogic.gdx.math.MathUtils.sin(q.yaw) * 2.1f + com.badlogic.gdx.math.MathUtils.cos(q.yaw) * 0.8f, 0, q.z + com.badlogic.gdx.math.MathUtils.cos(q.yaw) * 2.1f - com.badlogic.gdx.math.MathUtils.sin(q.yaw) * 0.8f); w.player.yaw = q.yaw + com.badlogic.gdx.math.MathUtils.PI; w.camera.snapTo(w); w.player.health = 50; }
            if (step == 1 && t > 4) { step = 2; c.actionPressed = true; System.out.println("[STAND] Knopf " + w.player.actionContextLabel + " Leben " + w.player.health + " Geld " + w.money); }
            if (step == 2 && t > 4.5f) { step = 3; System.out.println("[STAND] danach Leben " + w.player.health + " Geld " + w.money); }
        }
        else if (name.equals("story")) ch.blockcity.story.StorySystem.get(w).probe(c, dt, System.getenv("BLOCKCITY_MISSION"));
        else if (name.equals("all")) ch.blockcity.weltraum.AllScenario.lauf(w, c, t, dt);
        else if (name.startsWith("innen")) InnenScenario.lauf(w, c, name, t, dt);
        else if (name.equals("handy")) HandyScenario.lauf(w, arg());
        else if (name.equals("immo")) immo(w);
        else if (name.equals("qa")) qa(w);
        else if (name.equals("hudtest")) {
            // arg 0 = zu Fuss (Sturmgewehr, Weste, Schaden), 1 = zu Fuss (Sniper, mit BLOCKCITY_AIM=1 zielend), 2 = im Auto
            if (step == 0 && t > 1.5f) {
                step = 1;
                ch.blockcity.combat.WeaponSystem ws = ch.blockcity.combat.WeaponSystem.get(w);
                ws.giveWeapon(ch.blockcity.combat.Weapon.RIFLE, 90);
                ws.giveWeapon(ch.blockcity.combat.Weapon.SNIPER, 15);
                ws.select(arg() == 1 ? ch.blockcity.combat.Weapon.SNIPER : ch.blockcity.combat.Weapon.RIFLE);
                w.player.armor = 60f; w.player.health = w.player.maxHealth * 0.7f; w.money = 12345;
                if (arg() == 2) {
                    ch.blockcity.entity.Car car = ch.blockcity.vehicles.VehicleFactory.create(w, "sedan", w.player.pos.x + 3, w.player.pos.z, 0f);
                    if (!w.vehicles.contains(car, true)) w.vehicles.add(car);
                    w.player.enterVehicle(w, car);
                    car.health = car.maxHealth * 0.6f;
                }
            }
        }
        else if (name.equals("tasks")) { if (step == 0 && t > 1f) { step = 1; ch.blockcity.activities.Challenges.get(w).debugComplete(0); ch.blockcity.activities.PhoneHud.openAuftraege(); ((ch.blockcity.activities.AuftraegeApp) ch.blockcity.activities.PhoneHud.debugNach("AUFTRÄGE")).debugReiter(3); } }
        else if (name.equals("saveload")) { if (step == 0 && t > 2f) { step = 1; saveload(w); } }
        else if (name.equals("heim")) ch.blockcity.home.HomeSystem.get(w).debugHeim(w);
        else if (name.equals("home")) ch.blockcity.home.HomeSystem.get(w).debugRun(w, dt);
    }

    private static boolean fails;
    private static void chk(String f, Object b, Object a) {
        boolean ok = String.valueOf(b).equals(String.valueOf(a));
        if (!ok) fails = true;
        System.out.println("[SAVE] " + f + "=" + b + "/" + a + (ok ? "" : " MISMATCH"));
    }

    /** Zweiter Start mit demselben Ordner (BLOCKCITY_SCN_ARG=zwei): Ist alles aus Version 3.3 wieder da? */
    private static void neustart(GameWorld w) {
        var g = ch.blockcity.economy.Grundbuch.get(w); int n = 0, stufen = 0; for (var o : g.alle()) if (g.mein(o)) { n++; stufen += o.stufe; }
        var h = ch.blockcity.home.HomeSystem.get(w).homes; int autos = 0, haeuser = 0; for (var q : h) { autos += q.count; if (q.owned) haeuser++; }
        System.out.println("[SAVE2] geld=" + w.money + " objekte=" + n + " stufen=" + stufen + " haeuser=" + haeuser + " autos=" + autos + " koennen=" + ch.blockcity.activities.Faehigkeiten.gesamt() + " falke=" + ch.blockcity.world.Falke.besitzt + "/" + ch.blockcity.world.Falke.an + " erbe=" + ch.blockcity.activities.Erbe.stufe() + " wo=" + (int) (w.player.pos.x / 8) + "," + (int) (w.player.pos.z / 8));
    }
    private static void saveload(GameWorld w) {
        if ("zwei".equals(System.getenv("BLOCKCITY_SCN_ARG"))) { neustart(w); return; }
        w.money = 99000000; var g = ch.blockcity.economy.Grundbuch.get(w); int kauf = 0; for (var o : g.alle()) if (kauf < 7 && g.kaufen(o)) { kauf++; g.ausbauen(o); }
        g.kaufen(g.finde("p3")); g.kaufen(g.finde("m11")); g.ausbauen(g.finde("m11"));
        for (var q : ch.blockcity.home.HomeSystem.get(w).homes) if (q.id.equals("klippe") || q.id.equals("turm")) ch.blockcity.home.HomeSystem.get(w).kaufen(q);
        for (int i = 0; i < 12; i++) ch.blockcity.home.HomeSystem.get(w).addCar("sports", -1, null);
        for (int i = 0; i < 5; i++) ch.blockcity.activities.Faehigkeiten.trainieren(w, i);
        ch.blockcity.world.Falke.besitzt = ch.blockcity.world.Falke.an = true; ch.blockcity.activities.PhoneHud.debugCode("242424");
        ch.blockcity.economy.EconomySystem es = ch.blockcity.economy.EconomySystem.get(w);
        ch.blockcity.combat.WeaponSystem ws = ch.blockcity.combat.WeaponSystem.get(w);
        ch.blockcity.economy.SaveSystem ss = ch.blockcity.economy.SaveSystem.get(w);
        w.money = 12345;
        es.debugOwnCar("sedan", 100f, 100f);
        ch.blockcity.economy.TuningShop.get(w).debugTune(es.myCar(es.myCarCount() - 1));
        ws.giveWeapon(ch.blockcity.combat.Weapon.PISTOL, 40);
        w.player.haare(0x3a78d8);
        es.hatsOwned = 1 | 4; es.glassesOwned = 1 | 2; es.hat = 2; es.glasses = 1;
        ch.blockcity.minigames.Minigames.bestBasket = 77;
        int pistolAmmo = ws.totalAmmo(ch.blockcity.combat.Weapon.PISTOL);
        ss.saveNow();
        w.money = 0; w.player.haarfarbe = -1; es.hatsOwned = 0; es.glassesOwned = 0; es.hat = 0; es.glasses = 0;
        ch.blockcity.minigames.Minigames.bestBasket = 0;
        ws.removeAllWeapons();
        ss.load();
        chk("money", 12345, w.money);
        chk("haare", 0x3a78d8, w.player.haarfarbe);
        chk("pistolOwned", true, ws.hasWeapon(ch.blockcity.combat.Weapon.PISTOL));
        chk("pistolAmmo", pistolAmmo, ws.totalAmmo(ch.blockcity.combat.Weapon.PISTOL));
        chk("hatsOwned", 5, es.hatsOwned); chk("glassesOwned", 3, es.glassesOwned);
        chk("hat", 2, es.hat); chk("glasses", 1, es.glasses);
        chk("bestBasket", 77, ch.blockcity.minigames.Minigames.bestBasket);
        System.out.println("[SAVE] RESULT " + (fails ? "FAIL" : "OK"));
    }

    /** Tuning-Werkstatt: Spieler im Auto vor der Werkstatt, Menue offen. */
    private static void bike(GameWorld w, Controls c) {
        if (step == 0) {
            com.badlogic.gdx.math.Vector3 rp = ch.blockcity.missions.Places.nearestRoad(w.city, w.player.pos.x, w.player.pos.z, new com.badlogic.gdx.math.Vector3());
            ch.blockcity.entity.Car car = ch.blockcity.vehicles.VehicleFactory.create(w, "sportbike", rp.x, rp.z, ch.blockcity.missions.Places.roadYaw(w.city, rp.x, rp.z));
            w.player.enterVehicle(w, car); w.camera.snapTo(w); step = 1;
        }
        c.moveY = 0.6f;
    }

    private static void racering(GameWorld w) {
        if (step == 1 && t > 2f && "done".equals(System.getenv("BLOCKCITY_SCN_ARG"))) { step = 3; ch.blockcity.minigames.Minigames.get(w).debugRaceStart(); }
        if (step == 3 && t > 7f) { step = 2; ch.blockcity.minigames.Minigames.get(w).debugRaceFinish(); }
        if (step != 0) return;
        com.badlogic.gdx.math.Vector3 p = new com.badlogic.gdx.math.Vector3();
        if (!ch.blockcity.minigames.Minigames.get(w).raceStart(0, p)) return;
        float yaw = ch.blockcity.missions.Places.roadYaw(w.city, p.x, p.z);
        float d = 22f;
        ch.blockcity.entity.Car car = ch.blockcity.vehicles.VehicleFactory.create(w, "sedan", p.x - (float) Math.sin(yaw) * d, p.z - (float) Math.cos(yaw) * d, yaw);
        w.player.enterVehicle(w, car); w.camera.snapTo(w); step = 1;
    }

    private static void tuning(GameWorld w) {
        ch.blockcity.city.CityMap.PointOfInterest p = w.city.nearestPoi("tuning_shop", w.player.pos);
        if (p == null) { if (step == 0) { System.out.println("[SCN2] kein tuning_shop"); step = 9; } return; }
        if (step == 0) {
            System.out.println("[TUN] cell " + ch.blockcity.city.CityMap.cellOf(p.pos.x) + "," + ch.blockcity.city.CityMap.cellOf(p.pos.z));
            boolean look = "look".equals(System.getenv("BLOCKCITY_SCN_ARG")); // Einfahrt von der Strasse aus ansehen (zu Fuss)
            if (look) { w.player.pos.set(p.pos.x - 6f, 0, p.pos.z - 16f); w.player.yaw = 0.3f; w.camera.snapTo(w); step = 9; return; }
            float cx = look ? p.pos.x + 30f : p.pos.x, cz = look ? p.pos.z - 8f : p.pos.z + 3f;
            w.money = 9000; w.player.pos.set(cx, 0, cz);
            ch.blockcity.entity.Car car = ch.blockcity.vehicles.VehicleFactory.create(w, "sedan", cx, cz, look ? -(float) Math.PI / 2f : 0f);
            car.health = car.maxHealth * 0.6f;
            w.player.enterVehicle(w, car);
            w.camera.snapTo(w); step = 1; t = 0;
        } else if (step == 1 && t > 1.5f && !"look".equals(System.getenv("BLOCKCITY_SCN_ARG"))) { w.controls.actionPressed = true; step = 2; System.out.println("[SCN2] tuning menu " + p.name); }
        if (arg() == 1 && step == 2 && t > 2 && ch.blockcity.economy.MenuUi.isOpen()) {
            ch.blockcity.economy.MenuUi.current().select(3);
            ch.blockcity.economy.MenuUi.close();
            step = 3;
        }
        if (step == 3 && t > 2.5f) {
            w.controls.nitroPressed = true;
            step = 4;
        }
        if (step == 4 && t > 3f) {
            System.out.println("[TUN] Geld=" + w.money + " Beschleunigung=" + ((ch.blockcity.entity.Car) w.player.vehicle).accel);
            step = 5;
        }
    }

    /** Screenshot-Hilfe: Waffenladen (mit 500 CHF und Pistole) bzw. Autohaus (3500 CHF) oeffnen. */
    private static void shopMenu(GameWorld w, Controls c, boolean weapon) {
        ch.blockcity.city.CityMap.PointOfInterest p = w.city.nearestPoi(weapon ? "weapon_shop" : "car_shop", w.player.pos);
        if (p == null) return;
        if (step == 0) { w.money = weapon ? 500 : 3500; w.player.pos.set(p.pos.x, 0, p.pos.z); w.camera.snapTo(w); step = 1; t = 0; }
        else if (step == 1 && t > 1f) {
            if (weapon) { ch.blockcity.combat.WeaponSystem ws = ch.blockcity.combat.WeaponSystem.get(w); ws.openShop(p); ws.buy(ch.blockcity.combat.Weapon.PISTOL); }
            else ch.blockcity.economy.EconomySystem.get(w).katalog(p);
            step = 2;
        }
    }

    /** Karten-/GPS-Test: arg 1 = Karte offen + Wegpunkt, 2 = Zielliste, 3 = nur GPS-Pfeil im Spiel, 4 = Minimap gedreht, 5 = hineingezoomt. */
    private static void map(GameWorld w, Controls c, float dt) {
        ch.blockcity.nav.Navigator nav = ch.blockcity.nav.Navigator.get(w);
        ch.blockcity.nav.MapScreen ms = ch.blockcity.nav.MapScreen.instance;
        int a = arg();
        if (step == 0 && t > 1f) {
            ch.blockcity.city.CityMap.PointOfInterest p = w.city.nearestPoi(a == 3 ? "car_shop" : "weapon_shop", w.player.pos);
            if (a == 4) { ch.blockcity.ui.Settings.rotateMinimap = true; w.player.yaw = 1.2f; w.camera.yaw = 1.2f; }
            if (p != null && a < 8) { nav.setWaypoint(p.pos.x, p.pos.z, p.name); nav.refresh(w); System.out.println("[SCN2] map wp=" + p.name + " route=" + nav.rn + " ok=" + nav.routeOk + " rem=" + nav.remaining); }
            if (a == 1 || a == 2 || a == 5 || a == 6 || a >= 8) { ms.debugOpen(true); step = 1; t = 1.2f; } else step = 2;
        } else if (step == 1 && t > 1.5f) {
            if (a == 5) ms.debugZoom(14f); else ms.debugZoom(a == 1 ? 3f : 5f);
            if (a == 11) { ms.cx = ms.cz = ch.blockcity.city.CityMap.SIZE / 2f; ms.debugZoom(0.1f); }
            if (a == 2) ms.debugGoals(true);
            if (a == 8) { ms.debugZoom(4f); ms.debugSelect(w.city.pois.indexOf(w.city.nearestPoi("car_shop", w.player.pos), true)); }
            if (a == 9 || a == 10) { ms.debugZoom(a == 10 ? 3.5f : 2.5f); ms.debugFilter(a == 10 ? 2 : 1); }
            step = 2;
            System.out.println("[SCN2] map open paused=" + w.paused);
        }
        if (a == 6) mapInput(w, c, nav, ms);
        if (a == 7 && step == 2 && t > 2f && !tapped && ch.blockcity.debug.TestScenario.touchRef != null) {
            tapped = true; ch.blockcity.input.TouchControls tc = ch.blockcity.debug.TestScenario.touchRef;
            boolean r = tc.touchDown((int) (tc.mapHitX + tc.mapHitS / 2), (int) (com.badlogic.gdx.Gdx.graphics.getHeight() - tc.mapHitY - tc.mapHitS / 2), 3, 0);
            tc.touchUp(0, 0, 3, 0); System.out.println("[SCN2] minimap tap handled=" + r);
        }
        if (a == 7 && tapped && c.mapPressed) System.out.println("[SCN2] mapPressed seen open=" + ms.open);
        if (step == 2 && t - lastLog > 1f) { lastLog = t; System.out.println("[SCN2] map t=" + (int) t + " paused=" + w.paused + " rem=" + (int) nav.remaining + " active=" + nav.active); }
    }

    private static boolean tapped;
    private static int mi; private static float mt0;
    /** Simuliert Touch-Eingaben auf der Karte: Pinch, Pan, Tippen (Wegpunkt setzen/loeschen), Zurueck-Taste. */
    private static void mapInput(GameWorld w, Controls c, ch.blockcity.nav.Navigator nav, ch.blockcity.nav.MapScreen ms) {
        if (step != 2) return;
        float W = com.badlogic.gdx.Gdx.graphics.getWidth(), H = com.badlogic.gdx.Gdx.graphics.getHeight();
        if (mi == 0) { nav.clearWaypoint(); nav.refresh(w); mt0 = t; mi = 1; System.out.println("[SCN2] input start zoom=" + ms.zoom + " open=" + ms.open + " paused=" + w.paused); }
        else if (mi == 1 && t - mt0 > 0.3f) { ms.down(W / 2 - 40, H / 2, 0); ms.down(W / 2 + 40, H / 2, 1); mi = 2; mt0 = t; }
        else if (mi == 2 && t - mt0 > 0.2f) { ms.drag(W / 2 - 120, H / 2, 0); ms.drag(W / 2 + 120, H / 2, 1); mi = 3; mt0 = t; }
        else if (mi == 3 && t - mt0 > 0.2f) { ms.up(W / 2 - 120, H / 2, 0); ms.up(W / 2 + 120, H / 2, 1); System.out.println("[SCN2] after pinch zoom=" + ms.zoom); mi = 4; mt0 = t; }
        else if (mi == 4 && t - mt0 > 0.2f) { float cx0 = ms.cx; ms.down(500, 300, 0); ms.drag(560, 300, 0); ms.drag(620, 340, 0); ms.up(620, 340, 0); System.out.println("[SCN2] pan cx " + cx0 + " -> " + ms.cx + " wp=" + nav.hasWp); mi = 5; mt0 = t; }
        else if (mi == 5 && t - mt0 > 0.2f) { ms.down(W / 2 + 100, H / 2 - 80, 0); ms.up(W / 2 + 100, H / 2 - 80, 0); System.out.println("[SCN2] tap -> wp=" + nav.hasWp + " " + nav.wpName + " rem=" + nav.remaining + " routeOk=" + nav.routeOk); mi = 6; mt0 = t; }
        else if (mi == 6 && t - mt0 > 0.5f) { ms.mapTap(W / 2 + 100, H / 2 - 80); System.out.println("[SCN2] pin tap -> wp=" + nav.hasWp); mi = 7; mt0 = t; }
        else if (mi == 7 && t - mt0 > 0.5f) { c.menuPressed = true; mi = 8; mt0 = t; }
        else if (mi == 8 && t - mt0 > 0.5f) { System.out.println("[SCN2] after back: open=" + ms.open + " paused=" + w.paused + " mapHandler=" + (ch.blockcity.GameScreen.current.touch.mapHandler != null) + " hideHud=" + ch.blockcity.GameScreen.current.hud.hideHud); mi = 9; }
    }

    private static void swim(GameWorld w, Controls c, float dt) {
        if (step == 0) { w.player.pos.set(1708f, 0f, 2990f); w.player.vel.setZero(); w.camera.snapTo(w); step = 1; t = 0; }
        c.moveY = 1f;
        w.camera.yaw = 0f;
        if (t - lastLog > 2f) { lastLog = t; System.out.println("[SCN2] swim pos=" + w.player.pos + " swimming=" + w.player.swimming + " hp=" + w.player.health + " st=" + w.player.swimTime); }
    }

    private static void dialog(GameWorld w, float dt) {
        MissionSystem ms = MissionSystem.get(w);
        if (ms.story.length < 8) { if (step == 0) { System.out.println("[SCN2] dialog: story empty, skipped"); step = 99; } return; }
        if (step == 0) {
            int first = ms.story.length - 8;
            for (int i = 0; i < first; i++) ms.completed.add(ms.story[i].id);
            for (int i = 0; i < 8; i++) {
                com.badlogic.gdx.math.Vector3 s = ms.starts[first + i];
                boolean solid = w.city.isSolid(ch.blockcity.city.CityMap.cellOf(s.x), ch.blockcity.city.CityMap.cellOf(s.z), s.y + 0.5f);
                System.out.println("[SCN2] start " + i + " " + s + " tile=" + w.city.tileAt(s.x, s.z) + " solid=" + solid);
            }
            for (int i = 0; i < arg(); i++) ms.completed.add(ms.story[first + i].id);
            com.badlogic.gdx.math.Vector3 s = ms.starts[first + arg()];
            w.player.pos.set(s.x + 6f, w.groundHeight(s.x + 6f, s.z, 0), s.z); w.camera.snapTo(w);
            step = 1; t = 0;
        } else if (step == 1 && t > 1f) {
            com.badlogic.gdx.math.Vector3 s = ms.starts[ms.story.length - 8 + arg()];
            w.player.pos.set(s.x, w.groundHeight(s.x, s.z, 0), s.z); step = 2;
        }
    }

    /** Waffen-Sichtbarkeit: arg = Waffen-ID in der Hand (alle anderen im Besitz), Kamera schaut nach +Z. */
    private static ch.blockcity.entity.Car grCar;
    private static void grenade(GameWorld w, Controls c) {
        ch.blockcity.combat.WeaponSystem ws = ch.blockcity.combat.WeaponSystem.get(w);
        if (step == 0 && t > 1f) {
            ws.giveWeapon(ch.blockcity.combat.Weapon.GRENADE, 5);
            ws.select(ch.blockcity.combat.Weapon.GRENADE);
            w.camera.yaw = 0f; w.player.yaw = 0f;
            float x = w.player.pos.x, z = w.player.pos.z + 10f;
            grCar = ch.blockcity.vehicles.VehicleFactory.create(w, "sedan", x, z, 1.57f);
            System.out.println("[SCN2] grenade car hp=" + grCar.health + " id=" + grCar);
            step = 1; lastLog = t;
        } else if (step == 1 && t - lastLog > 1.2f) { c.fire = true; step = 2; lastLog = t; }
        else if (step == 2) { c.fire = false; if (t - lastLog > 4f) { System.out.println("[SCN2] grenade car hp=" + grCar.health + " removed=" + grCar.removed); step = 3; } }
    }

    private static void wpn(GameWorld w) {
        ch.blockcity.combat.WeaponSystem ws = ch.blockcity.combat.WeaponSystem.get(w);
        if (step == 0) {
            for (int i = 0; i < ch.blockcity.combat.Weapon.ALL.length; i++) ws.giveWeapon(i, 100);
            ws.select(Math.max(0, Math.min(8, arg() % 10)));
            w.camera.yaw = 0f; step = 1;
        }
        int mode = arg() / 10; // 1 = von der Seite, 2 = von vorne (Rueckenansicht der Gegenseite)
        if (mode > 0) {
            ch.blockcity.entity.Player p = w.player;
            w.camera.override = true; w.camera.overrideFov = 55f;
            w.camera.overridePos.set(p.pos.x + (mode == 1 ? 3.2f : 0f), p.pos.y + 1.5f, p.pos.z + (mode == 1 ? 0f : mode == 3 ? -3.2f : 3.5f));
            w.camera.overrideLook.set(p.pos.x, p.pos.y + 1.1f, p.pos.z);
        }
    }

    private static void looks(GameWorld w) {
        if (step != 0) return;
        step = 1;
        ch.blockcity.npc.PedestrianSystem ps = w.system(ch.blockcity.npc.PedestrianSystem.class);
        float x0 = w.player.pos.x, z0 = w.player.pos.z;
        for (int i = 0; i < 12; i++) {
            ch.blockcity.npc.Pedestrian p = ps.spawnAt(w, x0 - 6f + (i % 6) * 2.2f, z0 + 6f + (i / 6) * 3f);
            p.yaw = 3.14159f; p.setScripted(true);
        }
        w.camera.yaw = 0f;
    }

    private static void boatexit(GameWorld w) {
        if (step == 0) { System.setProperty("x", "1"); step = 1; }
        ch.blockcity.boats.Boat b = null;
        for (ch.blockcity.entity.Vehicle v : w.vehicles) if (v instanceof ch.blockcity.boats.Boat && ((ch.blockcity.boats.Boat) v).driver == w.player) b = (ch.blockcity.boats.Boat) v;
        if (t > 6f && b != null) { b.debugThrottle = 0f; b.debugSteer = 0f; if (Math.abs(b.speed) < 7f) w.controls.actionPressed = true; }
        if (t - lastLog > 1.5f) { lastLog = t; System.out.println("[SCN2] boatexit t=" + (int) t + " veh=" + w.player.vehicle + " pos=" + w.player.pos + " swimming=" + w.player.swimming + " bspd=" + (b == null ? -1 : b.speed)); }
    }

    private static void phone(GameWorld w) {
        int a = arg();
        if (step == 0 && t > 1f) {
            step = 1; w.money = Math.max(w.money, 5000);
            if (a == 0) ch.blockcity.activities.PhoneHud.debugOpen();
            else if (a == 1) { ch.blockcity.economy.EconomySystem.get(w).debugOwnCar("sedan", w.player.pos.x + 400f, w.player.pos.z + 300f); ch.blockcity.activities.PhoneHud.debugPage(4); }
            else if (a == 2) { ch.blockcity.nav.Navigator.get(w).setWaypoint(w.player.pos.x + 600f, w.player.pos.z + 200f, "Test"); ch.blockcity.activities.PhoneHud.debugPage(5); }
            else if (a == 3) { w.wantedLevel = 2; ch.blockcity.activities.PhoneHud.debugPage(6); }
            else if (a == 4) ch.blockcity.activities.PhoneHud.debugPage(0);
            System.out.println("[PH] open money=" + w.money + " pos=" + w.player.pos + " wanted=" + w.wantedLevel);
        } else if (step == 1 && t > 3f && a >= 1 && a <= 3) {
            step = 2;
            ch.blockcity.activities.PhoneHud.debugDo();
            ch.blockcity.economy.EconomySystem e = ch.blockcity.economy.EconomySystem.get(w);
            System.out.println("[PH] done money=" + w.money + " wanted=" + w.wantedLevel + " pos=" + w.player.pos + (a == 1 ? " car=" + e.myCar(0).pos : ""));
        } else if (step == 2 && t > 5f) { step = 3; System.out.println("[PH] after money=" + w.money + " wanted=" + w.wantedLevel + " pos=" + w.player.pos); }
    }

    /** Debug "svc": Spritzwerk mit arg 3 bis 6. Spital und Läden prüft jetzt das Szenario innen_kauf. */
    private static void svc(GameWorld w, Controls c) {
        int a = arg();
        if (a >= 3) { // Spritzwerk: 3 mit zwei Sternen, 4 mit fünf, 5 ohne, 6 nur Menü
            ch.blockcity.police.WantedSystem ws = ch.blockcity.police.WantedSystem.get(w);
            if (ws.garages().size == 0) return;
            ch.blockcity.city.CityMap.PointOfInterest g = ws.garages().get(0);
            if (step == 0 && t > 1f) {
                step = 1; w.money = 1000; ch.blockcity.activities.Cheats.noPolice = false;
                ch.blockcity.entity.Vehicle v = ch.blockcity.vehicles.VehicleFactory.create(w, "sedan", g.pos.x, g.pos.z + 2f, 0f);
                if (v != null) w.player.enterVehicle(w, v);
                w.wantedLevel = a == 3 ? 2 : a == 4 ? 5 : 0;
            }
            if (step == 1 && t > 2f && a != 6 && ch.blockcity.economy.MenuUi.isOpen()) {
                var menue = ch.blockcity.economy.MenuUi.current();
                if ("Spritzwerk".equals(menue.title)) menue.select(1);
            }
            if (step == 1 && t > 3f) { step = 2; System.out.println("[SVC] garage wanted=" + w.wantedLevel + " money=" + w.money); }
            return;
        }
    }

    private static void immo(GameWorld w) {
        ch.blockcity.economy.Immobilien im = ch.blockcity.economy.Immobilien.get(w);
        if (step == 0 && t > 1f) {
            step = 1; w.money = 130000;
            if (arg() >= 1) { im.buy(0); im.buy(1); }
            if (arg() == 2) ch.blockcity.activities.ImmobilienApp.startTab = 1;
            ch.blockcity.activities.PhoneHud.debugApp(6);
            System.out.println("[IMMO] money=" + w.money + " mask=" + im.mask());
        } else if (step == 1 && t > 3f && arg() >= 1) {
            step = 2; int before = w.money; im.debugPayDay();
            System.out.println("[IMMO] payday " + before + " -> " + w.money + " daily=" + im.dailyIncome());
        }
    }

    private static int mMoney;
    private static ch.blockcity.missions.MissionGen.Offer mOffer;
    private static void missions(GameWorld w) {
        int a = arg();
        ch.blockcity.missions.MissionSystem ms = ch.blockcity.missions.MissionSystem.get(w);
        ch.blockcity.activities.MissionenApp app = ch.blockcity.activities.PhoneHud.debugMissions();
        if (step == 0 && t > 1f && app != null) {
            step = 1; w.money = Math.max(w.money, 500);
            if (a == 0) {
                app.debugRegen(w, 42L);
                ch.blockcity.activities.PhoneHud.debugApp(7);
                for (int i = 0; i < 10; i++) {
                    ch.blockcity.missions.MissionGen.Offer o = ch.blockcity.missions.MissionGen.make(w, 1000L + i * 77, i * 2, i % 6);
                    if (o == null) { System.out.println("[MIS] offer " + i + " null"); continue; }
                    System.out.println("[MIS] offer " + i + " " + ch.blockcity.missions.MissionGen.KIND[o.template] + " | " + o.title + " | " + o.desc + " | " + ch.blockcity.missions.MissionGen.fmtDist(o.dist) + " CHF " + o.reward + " stars=" + o.stars + " limit=" + (int) o.limit + " " + o.meta);
                }
            } else {
                mOffer = ch.blockcity.missions.MissionGen.make(w, 7000L + a, a * 4, a - 1);
                System.out.println("[MIS] start " + (mOffer == null ? "null" : mOffer.title + " reward=" + mOffer.reward + " dist=" + mOffer.dist));
                if (mOffer == null) return;
                if (a == 2) { ch.blockcity.entity.Car car = ch.blockcity.vehicles.VehicleFactory.create(w, "sedan", w.player.pos.x + 3, w.player.pos.z, 0f); if (!w.vehicles.contains(car, true)) w.vehicles.add(car); w.player.enterVehicle(w, car); }
                mMoney = w.money;
                app.accept(ms, mOffer);
            }
        }
        if (a == 0 || mOffer == null || step == 0 || t < 9f) return;
        if (ms.active == null) {
            if (step == 1) { step = 2; System.out.println("[MIS] finished: money " + mMoney + " -> " + w.money + " (+" + (w.money - mMoney) + ") offerReward=" + mOffer.reward + " done=" + ch.blockcity.activities.MissionenApp.done); }
            return;
        }
        if (t - lastLog < 0.7f) return;
        lastLog = t;
        ch.blockcity.missions.Mission m = ms.active;
        System.out.println("[MIS] t=" + (int) t + " obj=" + m.objective + " timer=" + (int) m.timer);
        ch.blockcity.entity.Player p = w.player;
        for (ch.blockcity.entity.Actor n : w.npcs) if (n instanceof ch.blockcity.activities.Gangster && !n.dead) n.damage(500f, p);
        if (a == 3 && p.vehicle == null) {
            ch.blockcity.entity.Vehicle best = null; float bd = 400f;
            for (ch.blockcity.entity.Vehicle v : w.vehicles) { float d = v.pos.dst2(m.target); if (d < bd && v instanceof ch.blockcity.entity.Car) { bd = d; best = v; } }
            if (best != null && !best.removed && m.hasTarget && p.pos.dst2(best.pos) > 400f) p.pos.set(best.pos.x + 2f, best.pos.y, best.pos.z);
            if (best != null && p.pos.dst2(best.pos) < 400f) { p.enterVehicle(w, best); return; }
        }
        if (a == 6) ch.blockcity.activities.CameraApp.shots++;
        if (m.hasTarget) {
            if (p.vehicle != null) { p.vehicle.pos.set(m.target.x, m.target.y + 0.5f, m.target.z); p.vehicle.speed = 0f; }
            p.pos.set(m.target.x, m.target.y + 0.3f, m.target.z);
        }
    }

    private static void apps(GameWorld w) {
        int a = arg();
        if (a == 100) {
            w.money = Math.max(w.money, 60000);
            int k = (int) ((t - 1f) / 0.6f);
            if (k >= 0 && k != step - 10 && k < 40) {
                step = k + 10;
                ch.blockcity.activities.PhoneHud.debugClose();
                if (k % 2 == 0 && k / 2 < ch.blockcity.activities.PhoneHud.debugAppCount()) { ch.blockcity.activities.PhoneHud.debugApp(k / 2); System.out.println("[APPS] opened app " + (k / 2)); }
            }
            return;
        }
        if (step == 0 && t > 1f) {
            step = 1; w.money = Math.max(w.money, 60000);
            ch.blockcity.activities.PhoneHud h = null;
            if (a == 0) ch.blockcity.activities.PhoneHud.debugHomePage(0);
            else if (a == 1) ch.blockcity.activities.PhoneHud.debugHomePage(1);
            else if (a == 2) ch.blockcity.activities.PhoneHud.debugApp(0);
            else if (a == 3 || a == 6) ch.blockcity.activities.PhoneHud.debugKatalog();
            else if (a == 4) ch.blockcity.activities.PhoneHud.debugApp(1);
            else if (a == 5 || a == 7) ch.blockcity.activities.PhoneHud.debugApp(2);
        } else if (step == 1 && t > 3f && (a == 3 || a == 7)) {
            step = 2;
            int vorher = w.money;
            ch.blockcity.activities.PhoneHud.debugRoute(a == 3);
            var gps = ch.blockcity.nav.Navigator.get(w);
            if (vorher != w.money || !gps.hasWp || !gps.routeOk) throw new AssertionError("Ladenroute");
            System.out.println("[LADEN] " + gps.wpName + " Geld=" + w.money);
        }
    }

    private static int qaN;
    private static void qa(GameWorld w) {
        try {
            ch.blockcity.economy.EconomySystem es = ch.blockcity.economy.EconomySystem.get(w);
            if (arg() == 1 && step == 0 && t > 1.5f) {
                step = 1;
                ch.blockcity.entity.Car car = ch.blockcity.vehicles.VehicleFactory.create(w, "sedan", w.player.pos.x + 3, w.player.pos.z, 0f);
                if (!w.vehicles.contains(car, true)) w.vehicles.add(car);
                w.player.enterVehicle(w, car);
                System.out.println("[QA] car hp " + car.health + "/" + car.maxHealth + " player " + w.player.health + "/" + w.player.maxHealth);
                ch.blockcity.activities.PhoneHud.debugToggle(1);
                car.damage(100f, null); System.out.println("[QA] carGod ON hp=" + car.health + " (expect unchanged)");
                ch.blockcity.activities.PhoneHud.debugToggle(1);
                car.damage(100f, null); System.out.println("[QA] carGod OFF hp=" + car.health + " (expect -100)");
                ch.blockcity.combat.WeaponSystem ws = ch.blockcity.combat.WeaponSystem.get(w);
                ch.blockcity.activities.PhoneHud.debugToggle(2);
                ws.giveWeapon(ch.blockcity.combat.Weapon.PISTOL, 40);
                ch.blockcity.activities.PhoneHud.debugToggle(3);
                ch.blockcity.police.WantedSystem.addHeat(w, 3f); System.out.println("[QA] noPolice ON wanted=" + w.wantedLevel);
                ch.blockcity.activities.PhoneHud.debugToggle(3);
                ch.blockcity.police.WantedSystem.addHeat(w, 3f); System.out.println("[QA] noPolice OFF wanted=" + w.wantedLevel);
                ch.blockcity.activities.PhoneHud.debugToggle(0);
                w.player.exitVehicle(w); w.player.damage(500f, null); System.out.println("[QA] god ON player hp=" + w.player.health);
                ch.blockcity.activities.PhoneHud.debugCheats();
                return;
            }
            if (arg() == 2 && step == 0 && t > 1.5f) {
                step = 1; ch.blockcity.activities.Cheats.ammo = true;
                ch.blockcity.entity.Car car = ch.blockcity.vehicles.VehicleFactory.create(w, "sedan", w.player.pos.x + 3, w.player.pos.z, 0f);
                if (!w.vehicles.contains(car, true)) w.vehicles.add(car);
                w.player.enterVehicle(w, car); car.speed = 25f;
            }
            if (arg() == 2) { if (t - lastLog > 1f) { lastLog = t; System.out.println("[QA] hp=" + w.player.health + "/" + w.player.maxHealth + " veh=" + w.player.vehicle); } return; }
            if (arg() == 1) return;
            if (step == 0 && t > 1.5f) {
                step = 1; w.money = 2000000;
                int a = arg();
                for (String ty : new String[]{"boat_shop", "plane_shop"}) {
                    ch.blockcity.city.CityMap.PointOfInterest sh = w.city.nearestPoi(ty, w.player.pos);
                    if (sh == null) { System.out.println("[QA] no " + ty); continue; }
                    int n = ty.equals("boat_shop") ? 3 : 5;
                    if (ty.equals("boat_shop")) { float bd = 1e9f; for (float dz = -300; dz <= 300; dz += 4) for (float dx = -300; dx <= 300; dx += 4) if (w.city.tileAt(sh.pos.x + dx, sh.pos.z + dz) == ch.blockcity.city.CityMap.WATER) bd = Math.min(bd, (float) Math.hypot(dx, dz)); System.out.println("[QA] nearest water to boat shop " + bd + " tile=" + w.city.tileAt(sh.pos.x, sh.pos.z)); }
                    for (int k = 0; k < n; k++) {
                        java.lang.reflect.Method m = es.getClass().getDeclaredMethod(ty.equals("boat_shop") ? "buyBoat" : "buyAircraft", ch.blockcity.city.CityMap.PointOfInterest.class, int.class);
                        m.setAccessible(true);
                        int before = w.vehicles.size;
                        m.invoke(es, sh, k);
                        if (w.vehicles.size > before) {
                            ch.blockcity.entity.Vehicle v = w.vehicles.get(w.vehicles.size - 1);
                            w.player.pos.set(v.pos.x + 2f, 0, v.pos.z);
                            w.player.enterVehicle(w, v);
                            System.out.println("[QA] " + ty + " kind=" + k + " " + v.getClass().getSimpleName() + " pos=" + v.pos + " tile=" + w.city.tileAt(v.pos.x, v.pos.z) + " shop=" + (int) sh.pos.x + "," + (int) sh.pos.z + " entered=" + (w.player.vehicle == v));
                            w.player.exitVehicle(w);
                        } else System.out.println("[QA] " + ty + " kind=" + k + " NOT SPAWNED");
                    }
                }
            }
        } catch (Throwable e) { e.printStackTrace(System.out); step = 9; }
    }

    private static int arg() { try { return Integer.parseInt(System.getenv("BLOCKCITY_SCN_ARG")); } catch (Exception e) { return 0; } }

    private static void c2(GameWorld w, float dt) {
        MissionSystem ms = MissionSystem.get(w);
        if (ms.story.length < 8) { if (step == 0) { System.out.println("[SCN2] c2: story empty, skipped"); step = 2; } return; }
        w.player.health = w.player.maxHealth;
        if (step == 2) return;
        if (step == 0) {
            ch.blockcity.aircraft.AircraftModels.registerAll(w.models);
            int first = ms.story.length - 8;
            for (int i = 0; i < first; i++) ms.completed.add(ms.story[i].id);
            Mission m = ms.story[first + arg()];
            ms.begin(m);
            System.out.println("[SCN2] START " + m.title + " st=" + m.state);
            step = 1; t = 0;
            return;
        }
        Mission m = ms.active;
        if (m == null) {
            System.out.println("[SCN2] END banner=" + ms.bannerTitle + " / " + ms.bannerText + " money=" + w.money + " done=" + ms.completedCount());
            step = 2;
            return;
        }
        if (!m.objective.equals(lastObj)) { lastObj = m.objective; System.out.println("[SCN2] obj: " + lastObj + " st=" + m.state + " t=" + (int) t); }
        if (t - lastLog > 5f) { lastLog = t; System.out.println("[SCN2] t=" + (int) t + " veh=" + w.player.vehicle + " pos=" + w.player.pos + " info=" + m.info + " wanted=" + w.wantedLevel); }
        if (t > Float.parseFloat(ch.blockcity.debug.TestScenario.wert("BLOCKCITY_FORCE_AT", "6"))) Chapter2.debugForce(m, w, dt);
    }

    private static Object fld(Object o, String n) throws Exception { java.lang.reflect.Field f = o.getClass().getDeclaredField(n); f.setAccessible(true); return f.get(o); }
    private static void eco(GameWorld w, String s) { System.out.println("[ECO] step=" + s + " money=" + w.money); }
    private static float ecoT;
    private static Object pz;
    /** Geldkreislauf: Pizza -> Waffenladen -> Basketball -> Auto -> Tuning -> Speichern. */
    private static void economy(GameWorld w) {
        try {
            ch.blockcity.economy.EconomySystem es = ch.blockcity.economy.EconomySystem.get(w);
            ch.blockcity.combat.WeaponSystem ws = ch.blockcity.combat.WeaponSystem.get(w);
            if (step == 0 && t > 1.5f) { eco(w, "start"); pz = fld(ch.blockcity.minigames.Minigames.get(w), "pizza");
                java.lang.reflect.Method m = pz.getClass().getDeclaredMethod("start"); m.setAccessible(true); m.invoke(pz); step = 1; ecoT = t; }
            else if (step == 1 && (Boolean) fld(pz, "active") && !(Boolean) fld(pz, "done") && w.player.vehicle != null && t - ecoT > 1.5f) {
                ecoT = t; w.player.vehicle.pos.set((Float) fld(pz, "tx"), w.player.vehicle.pos.y, (Float) fld(pz, "tz")); w.player.vehicle.speed = 2f;
                System.out.println("[ECO] pizza idx=" + fld(pz, "idx") + " delivered=" + fld(pz, "delivered") + " money=" + w.money);
            }
            else if (step == 1 && (Boolean) fld(pz, "done")) { eco(w, "pizza_done earned=" + fld(pz, "earned")); step = 2; }
            else if (step == 2) {
                int before = w.money;
                if (w.money < 460) { System.out.println("[ECO] NOTE pizza round too small for pistol+ammo; topping up to 460"); w.money = 460; }
                boolean a = ws.buy(ch.blockcity.combat.Weapon.PISTOL); eco(w, "buy_pistol ok=" + a);
                int amm = ws.totalAmmo(ch.blockcity.combat.Weapon.PISTOL);
                boolean b = ws.buy(ch.blockcity.combat.Weapon.PISTOL); eco(w, "buy_ammo ok=" + b + " ammo " + amm + "->" + ws.totalAmmo(ch.blockcity.combat.Weapon.PISTOL));
                step = 3;
            }
            else if (step == 3) {
                int before = w.money; w.addMoney(5 * 18, "Basketball"); eco(w, "basketball_payout +" + (w.money - before));
                if (w.money < 3000 + 2600) { System.out.println("[ECO] NOTE not enough for Pico(3000)+tuning; topping up to 6000"); w.money = 6000; }
                java.lang.reflect.Method m = es.getClass().getDeclaredMethod("buyCar", ch.blockcity.city.CityMap.PointOfInterest.class, ch.blockcity.vehicles.VehicleType.class, com.badlogic.gdx.graphics.Color.class);
                m.setAccessible(true);
                ch.blockcity.city.CityMap.PointOfInterest poi = w.city.nearestPoi("car_shop", w.player.pos);
                ch.blockcity.vehicles.VehicleType vt = ch.blockcity.vehicles.VehicleType.get("compact");
                m.invoke(es, poi, vt, com.badlogic.gdx.graphics.Color.RED);
                eco(w, "buy_pico cars=" + es.myCarCount()); step = 4;
            }
            else if (step == 4) {
                ch.blockcity.entity.Car car = es.myCar(0); ch.blockcity.economy.TuningShop ts = ch.blockcity.economy.TuningShop.get(w);
                float v0 = car.maxSpeed;
                java.lang.reflect.Method m = ts.getClass().getDeclaredMethod("buy", ch.blockcity.entity.Car.class, int.class, String.class, Runnable.class);
                m.setAccessible(true);
                Object tune = ts.getClass().getDeclaredMethod("tuneOf", ch.blockcity.entity.Car.class); 
                java.lang.reflect.Method to = ts.getClass().getDeclaredMethod("tuneOf", ch.blockcity.entity.Car.class); to.setAccessible(true);
                final Object tn = to.invoke(ts, car);
                java.lang.reflect.Field mf = tn.getClass().getDeclaredField("motor"); mf.setAccessible(true);
                java.lang.reflect.Field pr = ts.getClass().getDeclaredField("MOTOR_PRICE"); pr.setAccessible(true);
                int price = ((int[]) pr.get(null))[0];
                m.invoke(ts, car, price, "Motor Stufe 1", (Runnable) () -> { try { mf.setInt(tn, 1); } catch (Exception e) { throw new RuntimeException(e); } });
                eco(w, "tune_motor1 maxSpeed " + v0 + "->" + car.maxSpeed);
                String csv = es.carsCsv(); System.out.println("[ECO] saved carsCsv=" + csv + " pistolOwned=" + ws.owned[ch.blockcity.combat.Weapon.PISTOL] + " ammo=" + ws.totalAmmo(ch.blockcity.combat.Weapon.PISTOL));
                ch.blockcity.economy.SaveSystem ss = ch.blockcity.economy.SaveSystem.get(w); ss.saveNow(); ss.load();
                eco(w, "save_load (prefs disabled in test env -> save/load are no-ops) cars=" + es.myCarCount());
                step = 5;
            }
        } catch (Throwable e) { e.printStackTrace(); step = 99; }
    }

    private static float ph(int a, int b, int s) {
        int h = a * 374761393 + b * 668265263 + s * 1442695041;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xffff) / 65535f;
    }

    /** arg: 1 Brunnen, 2 Bushaltestelle, 3 Kiosk, 4 Geldbuendel (laeuft hinein), n+10 = n-tes Vorkommnis. */
    private static void props(GameWorld w) {
        if (step != 0 || t < 1f) {
            if (step == 1 && t > 4f) { step = 2; System.out.println("[PROPS] after walk money=" + w.money); }
            return;
        }
        step = 1;
        int a = arg(), kind = a % 10, skip = a / 10;
        ch.blockcity.city.CityMap c = w.city;
        final float CELL = ch.blockcity.city.CityMap.CELL;
        float tx = -1, tz = -1, px = 0, pz = 0;
        if (kind == 4) {
            com.badlogic.gdx.math.Vector3 v = new com.badlogic.gdx.math.Vector3();
            ch.blockcity.world.Landmarks lm = ch.blockcity.world.Landmarks.get(w);
            if (!lm.debugBundle(skip, v, false)) { System.out.println("[PROPS] no bundle " + skip); return; }
            w.money = 0;
            w.player.pos.set(v.x, v.y + 0.2f, v.z); w.player.yaw = (float) Math.atan2(-5f, 0f) + 1.5708f; w.camera.yaw = w.player.yaw; w.camera.snapTo(w);
            lm.debugBundle(skip, v, true);
            System.out.println("[PROPS] bundle at " + v + " moneyBefore=" + w.money);
            w.player.pos.set(v.x, v.y, v.z);
            return;
        }
        int found = 0;
        outer:
        for (int z = 20; z < ch.blockcity.city.CityMap.SIZE - 20; z++) for (int x = 20; x < ch.blockcity.city.CityMap.SIZE - 20; x++) {
            byte t0 = c.tiles[ch.blockcity.city.CityMap.idx(x, z)];
            float wx = x * CELL, wz = z * CELL;
            if (kind == 1 && t0 == ch.blockcity.city.CityMap.PLAZA && c.district[ch.blockcity.city.CityMap.idx(x, z)] == ch.blockcity.city.CityMap.D_PARK
                    && c.tile(x - 1, z) == t0 && c.tile(x + 1, z) == t0 && c.tile(x, z - 1) == t0 && c.tile(x, z + 1) == t0) {
                if (found++ < skip) continue;
                tx = wx + 4; tz = wz + 4; px = tx; pz = tz + 14; break outer;
            }
            if ((kind == 2 || kind == 3) && t0 == ch.blockcity.city.CityMap.SIDEWALK) {
                int bo = 6, bl = 9;
                int lx = (x - bo - 1) % bl, lz = (z - bo - 1) % bl;
                if (lx != 4 || (lz != 0 && lz != 7)) continue;
                float h = ph(x, z, 72);
                if (h < 0.86f || (kind == 2) != (h < 0.94f)) continue;
                if (found++ < skip) continue;
                float sg = lz == 0 ? -1 : 1;
                tx = wx + 4; tz = lz == 0 ? wz + 1.5f : wz + CELL - 1.5f; px = tx + 3f; pz = tz - sg * (skip >= 5 ? 5f : -9f); break outer;
            }
        }
        if (tx < 0) { System.out.println("[PROPS] none kind=" + kind); return; }
        w.player.pos.set(px, 0.2f, pz);
        float yaw = (float) Math.atan2(tx - px, tz - pz);
        w.player.yaw = yaw; w.camera.yaw = yaw; w.camera.snapTo(w);
        System.out.println("[PROPS] kind=" + kind + " target=" + tx + "," + tz + " player=" + px + "," + pz);
    }

    private static ch.blockcity.npc.PedestrianSystem pedSys(GameWorld w) {
        for (int k = 0; k < w.systems.size; k++) if (w.systems.get(k) instanceof ch.blockcity.npc.PedestrianSystem) return (ch.blockcity.npc.PedestrianSystem) w.systems.get(k);
        return null;
    }

    private static void busstopDog(GameWorld w, boolean dog) {
        if (step != 0 || t < 1f) return;
        step = 1;
        if (dog) { spawnSpecial(w, true); return; }
        float[] o = new float[3];
        for (int x = 20; x < 380 && step == 1; x++) for (int z = 20; z < 380 && step == 1; z++)
            if (ch.blockcity.render.CityRenderer.busStopSpot(w.city, x, z, o)) {
                ch.blockcity.npc.Pedestrian p = new ch.blockcity.npc.Pedestrian(w);
                p.placeAt(o[0], o[1]);
                p.startBusWait(o[0], o[1], o[2], 200f);
                w.npcs.add(p);
                float bx = (float) Math.sin(o[2]), bz = (float) Math.cos(o[2]);
                w.player.pos.set(o[0] + bx * 4.5f + bz * 2f, 0.3f, o[1] + bz * 4.5f - bx * 2f);
                w.player.yaw = o[2] + 3.1416f - 0.3f; w.camera.yaw = w.player.yaw; w.camera.snapTo(w);
                System.out.println("[BUSSTOP] at " + o[0] + "," + o[1]);
                step = 2;
            }
    }

    /** Erzeugt einen (aktiv simulierten) Hundehalter bzw. Jogger neben dem Spieler. */
    private static void spawnSpecial(GameWorld w, boolean dog) {
        ch.blockcity.npc.Pedestrian p;
        int n = 0;
        do { p = new ch.blockcity.npc.Pedestrian(w, dog ? null : ch.blockcity.npc.Rolle.JOGGER); } while (++n < 2000 && (dog ? p.dogType < 0 : !p.jogger));
        float px = w.player.pos.x, pz = w.player.pos.z;
        float fx = (float) Math.sin(w.player.yaw), fz = (float) Math.cos(w.player.yaw);
        p.placeAt(px + fx * 6f, pz + fz * 6f);
        w.npcs.add(p);
        ch.blockcity.npc.PedestrianSystem ps = pedSys(w);
        if (ps != null) ps.peds.add(p);
        System.out.println("[SPECIAL] dog=" + dog + " tries=" + n + " dogType=" + p.dogType + " jogger=" + p.jogger);
    }

    private static void jogCase(GameWorld w) {
        if (step != 0 || t < 1f) return;
        step = 1;
        spawnSpecial(w, false);
    }
}
