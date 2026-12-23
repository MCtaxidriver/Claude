package ch.blockcity.debug;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.city.RoadNetwork;
import ch.blockcity.entity.Car;
import ch.blockcity.input.Controls;
import ch.blockcity.minigames.Minigames;
import ch.blockcity.vehicles.VehicleFactory;
import ch.blockcity.world.Aussenposten;
import com.badlogic.gdx.math.MathUtils;

/** Szenario "neuland": ARG=kurs fährt eine Runde im Kurvental, ARG=kaserne klaut einen Panzer in Wehrau. */
final class NeulandScenario {
    private static float t, naechstes = 4; private static int schritt, bild, punkt; private static Car auto;

    static void lauf(GameWorld w, Controls c, float dt) {
        t += dt;
        if ("kaserne".equals(System.getenv("BLOCKCITY_ARG"))) kaserne(w, c); else kurs(w, c);
    }
    private static void foto(String n) { System.setProperty("blockcity.foto", n); }
    private static void fertig(String s) { System.out.println("[NEU] " + s); System.setProperty("blockcity.fertig", "1"); schritt = 99; }

    /** Fotomodus: öffnen, wegfliegen, knipsen, schliessen. */
    static void foto(GameWorld w, Controls c, float dt) {
        t += dt;
        var f = ch.blockcity.GameScreen.current.foto; var to = TestScenario.touchRef; float W = com.badlogic.gdx.Gdx.graphics.getWidth(), H = com.badlogic.gdx.Gdx.graphics.getHeight();
        if (schritt == 0 && t > 2) { f.oeffnen(); schritt = 1; t = 0; }
        else if (schritt == 1 && t > .5f) { to.touchDown((int) (W * .2f), (int) (H * .5f), 0, 0); to.touchDragged((int) (W * .2f), (int) (H * .8f), 0); to.touchDown((int) (W * .6f), (int) (H * .5f), 1, 0); to.touchDragged((int) (W * .75f), (int) (H * .53f), 1); schritt = 2; t = 0; }
        else if (schritt == 2 && t > 1.5f) { foto("flug"); to.touchUp((int) (W * .2f), (int) (H * .8f), 0, 0); to.touchUp((int) (W * .7f), (int) (H * .4f), 1, 0); System.out.println("[NEU] Kamera " + w.camera.cam.position + " Spieler " + w.player.pos + " Pause " + w.paused); schritt = 3; t = 0; }
        else if (schritt == 3 && t > .5f) { f.knipsen(); schritt = 4; t = 0; }
        else if (schritt == 4 && t > 1.5f) { foto("geknipst"); schritt = 5; t = 0; }
        else if (schritt == 5 && t > .5f) { f.schliessen(); schritt = 6; t = 0; }
        else if (schritt == 6 && t > 1) { foto("danach"); fertig("Pause " + w.paused + " HUD weg " + ch.blockcity.GameScreen.current.hud.hideHud + " Fotos " + ch.blockcity.activities.CameraApp.shots); }
    }

    private static void kurs(GameWorld w, Controls c) {
        RoadNetwork r = w.city.roads;
        if (schritt == 0) {
            float x = Aussenposten.zielX() - 40, z = Aussenposten.zielZ();
            w.player.pos.set(x, w.groundHeight(x, z, 0), z);
            auto = VehicleFactory.create(w, "sports", x, z, MathUtils.HALF_PI);
            w.player.enterVehicle(w, auto); w.camera.snapTo(w);
            punkt = -1; schritt = 1; return;
        }
        if (schritt == 99) return;
        if (punkt == -1 && t < 5) { int hoch = 0, alle = 0; for (var b : w.city.buildings) if (ch.blockcity.city.Neuland.in(ch.blockcity.city.Neuland.HOCHWIL, b.x0, b.z0)) { alle++; if (b.height > 30) hoch++; } System.out.println("[NEU] Hochwil Häuser " + alle + ", über 30 m " + hoch); }
        // Punkte des Kurses vor mir
        int von = r.ePt0[r.streckeVon], bis = r.ePt0[r.streckeBis - 1];
        if (punkt < 0) { float best = 1e9f; for (int i = von; i < bis; i++) { float d = (r.ptX[i] - auto.pos.x) * (r.ptX[i] - auto.pos.x) + (r.ptZ[i] - auto.pos.z) * (r.ptZ[i] - auto.pos.z); if (d < best) { best = d; punkt = i; } } }
        for (int k = 0; k < 40 && CityMap.CELL > 0; k++) {
            float dx = r.ptX[punkt] - auto.pos.x, dz = r.ptZ[punkt] - auto.pos.z;
            if (dx * dx + dz * dz > 14 * 14) break;
            punkt = punkt + 1 >= bis ? von : punkt + 1;
        }
        float d = MathUtils.atan2(r.ptX[punkt] - auto.pos.x, r.ptZ[punkt] - auto.pos.z) - auto.yaw;
        d = MathUtils.atan2(MathUtils.sin(d), MathUtils.cos(d));
        c.moveX = MathUtils.clamp(-d * 2, -1, 1); c.moveY = Math.abs(d) > .3f && auto.speed > 26 ? -1 : auto.speed > 38 ? 0 : 1;
        if (t > naechstes) { naechstes += 12; foto("k" + bild++); System.out.printf("[NEU] %.0f s, Tempo %.0f, %s%n", t, auto.speed * 3.6f, w.system(Minigames.class).rennstand()); }
        if (Minigames.bestRundeMs > 0 && schritt == 1) { schritt = 2; naechstes = t + 1.5f; }
        else if (schritt == 2 && t > naechstes - .1f) { foto("ziel"); fertig("Runde in " + Minigames.bestRundeMs + " ms, " + w.system(Minigames.class).rennstand()); }
        if (t > 105) fertig("FEHLER keine Runde");
    }

    private static void kaserne(GameWorld w, Controls c) {
        if (schritt == 0 && t > 1) { float x = 452 * 8, z = 828 * 8 + 4; w.player.pos.set(x, w.groundHeight(x, z, 0), z - 2); w.camera.yaw = MathUtils.HALF_PI; w.camera.snapTo(w); schritt = 1; t = 0; }
        else if (schritt == 1 && t > 2) {
            foto("tor"); int n = 0, s = 0; for (var v : w.vehicles) if (v instanceof Car a && a.type != null && (a.panzer() || a.type.id.equals("armee"))) n++;
            for (var q : w.npcs) if (q instanceof ch.blockcity.npc.Pedestrian p && p.rolle == ch.blockcity.npc.Rolle.SOLDAT) s++;
            System.out.println("[NEU] Fahrzeuge " + n + ", Soldaten " + s); schritt = 2; t = 0;
        } else if (schritt == 2 && t > .5f) {
            for (var v : w.vehicles) if (v instanceof Car a && a.panzer()) { auto = a; break; }
            if (auto == null) { fertig("FEHLER kein Panzer"); return; }
            w.player.enterVehicle(w, auto); schritt = 3; t = 0;
        } else if (schritt == 3) {
            c.moveY = 1; c.fire = t % 3 < .2f;
            if (t > naechstes) { naechstes += 7; foto("p" + bild++); System.out.println("[NEU] Sterne " + w.wantedLevel + " Panzer " + auto.health + " bei " + auto.pos); }
            if (t > 26) fertig("Panzer gefahren, Sterne " + w.wantedLevel);
        }
    }
}
