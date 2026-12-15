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
        t += dt;
        if (name.equals("c2")) c2(w, dt);
        else if (name.equals("home")) ch.blockcity.home.HomeSystem.get(w).debugRun(w, dt);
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
