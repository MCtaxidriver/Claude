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

    static void run(String name, GameWorld w, Controls c, float dt) {
        ch.blockcity.aircraft.AircraftModels.registerAll(w.models);
        t += dt;
        if (name.equals("c2")) c2(w, dt);
        else if (name.equals("dialog")) dialog(w, dt);
        else if (name.equals("looks")) looks(w);
        else if (name.equals("boat") && arg() == 1) boatexit(w);
        else if (name.equals("menuclose")) { if (t > 2f && step == 0) { w.controls.menuPressed = true; step = 1; } if (t > 1f && t - lastLog > 1f) { lastLog = t; System.out.println("[SCN2] menu paused=" + w.paused + " t=" + (int) t); } }
        else if (name.equals("swim")) swim(w, c, dt);
        else if (name.equals("misc") || name.equals("gang") || name.startsWith("event")) ch.blockcity.activities.Activities.get(w).debugRun(w, name, dt);
        else if (name.equals("home")) ch.blockcity.home.HomeSystem.get(w).debugRun(w, dt);
    }

    private static void swim(GameWorld w, Controls c, float dt) {
        if (step == 0) { w.player.pos.set(1708f, 0f, 2990f); w.player.vel.setZero(); w.camera.snapTo(w); step = 1; t = 0; }
        c.moveY = 1f;
        w.camera.yaw = 0f;
        if (t - lastLog > 2f) { lastLog = t; System.out.println("[SCN2] swim pos=" + w.player.pos + " swimming=" + w.player.swimming + " hp=" + w.player.health + " st=" + w.player.swimTime); }
    }

    private static void dialog(GameWorld w, float dt) {
        MissionSystem ms = MissionSystem.get(w);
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

    private static int arg() { try { return Integer.parseInt(System.getenv("BLOCKCITY_SCN_ARG")); } catch (Exception e) { return 0; } }

    private static void c2(GameWorld w, float dt) {
        MissionSystem ms = MissionSystem.get(w);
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
        if (t > Float.parseFloat(System.getenv().getOrDefault("BLOCKCITY_FORCE_AT", "6"))) Chapter2.debugForce(m, w, dt);
    }
}
