package ch.blockcity.debug;

import ch.blockcity.GameWorld;
import ch.blockcity.input.Controls;
import ch.blockcity.missions.Dienst;
import ch.blockcity.missions.MissionSystem;
import com.badlogic.gdx.math.MathUtils;

/** Szenario "orte": BLOCKCITY_ARG 0 bis 2 fährt eine Bahn, park springt Trampolin, feuer, bus und muell spielen einen Beruf durch, look dreht die Figur mit Frisuren. */
final class OrteScenario {
    private static float t, naechstes = 1.5f; private static int schritt, bild;
    private static void foto(String n) { System.setProperty("blockcity.foto", n); }

    static void lauf(GameWorld w, Controls c, float dt) {
        t += dt; String a = System.getenv("BLOCKCITY_ARG");
        if (a.length() == 1) bahn(w, c, a.charAt(0) - '0'); else if (a.equals("park")) park(w, c); else if (a.equals("look")) look(w);
        else if (a.equals("karte")) { if (schritt == 0 && t > 2) { schritt = 1; for (var p : w.city.pois) if (p.type.equals("miete") || p.type.equals("coiffeur") || p.type.equals("museum") || p.type.equals("park")) System.out.println("[ORT] " + p.type + " " + p.name + " " + p.pos); ch.blockcity.nav.MapScreen.instance.zeige(ch.blockcity.world.Orte.get(w).miet[1]); } }
        else if (a.equals("sammlung")) { if (schritt == 0 && t > 2) { schritt = 1; ch.blockcity.minigames.Freizeit.fische = 1; ch.blockcity.world.Sammlung.oeffnen(w); } } else beruf(w, a);
        if (t > naechstes) { naechstes += a.length() == 1 ? 2.5f : 3; foto(a + bild++); System.out.println("[ORT] " + t + " " + w.player.pos + " Geld " + w.money); }
    }
    private static void bahn(GameWorld w, Controls c, int i) {
        var r = ch.blockcity.minigames.Minigames.get(w).freizeit.rummel; float[][] e = {{0, -23.5f}, {8, 13}, {-12, 9.5f}};
        if (schritt == 0) { w.money = 500; float x = r.x + e[i][0], z = r.z + e[i][1]; w.player.pos.set(x, w.groundHeight(x, z, 0), z); w.camera.yaw = 0; w.camera.snapTo(w); schritt = 1; }
        else if (schritt == 1 && t > 4) { c.actionPressed = true; schritt = 2; }
    }
    private static void park(GameWorld w, Controls c) {
        if (schritt == 0) for (var p : w.city.pois) if (p.name.equals("Stadtpark")) { float x = p.pos.x + 9, z = p.pos.z + 17 - 10; w.player.pos.set(x, w.groundHeight(x, z, 0), z); w.camera.yaw = 0; w.camera.snapTo(w); schritt = 1; break; }
        if (t > 9 && schritt == 1) { schritt = 2; for (var p : w.city.pois) if (p.name.equals("Stadtpark")) { float x = p.pos.x - 4, z = p.pos.z + 17 + 1; w.player.pos.set(x, w.groundHeight(x, z, 0), z); w.camera.yaw = -.6f; w.camera.snapTo(w); break; } }
        if (t > 11 && schritt == 2) { c.actionPressed = true; schritt = 3; }
    }
    private static void look(GameWorld w) {
        w.player.yaw = w.camera.yaw + MathUtils.PI + .5f; int i = (int) (t / 3) % 9;
        w.player.frisieren(ch.blockcity.entity.HumanLook.SCHNITT[i], i % 3); w.player.aufsetzen(0, i % 7);
        w.camera.override = true; float x = w.player.pos.x, y = w.player.pos.y + 1.6f, z = w.player.pos.z, k = w.player.yaw + .4f;
        w.camera.overridePos.set(x + MathUtils.sin(k) * 1.6f, y + .15f, z + MathUtils.cos(k) * 1.6f); w.camera.overrideLook.set(x, y, z); w.camera.overrideFov = 50;
    }
    private static void beruf(GameWorld w, String a) {
        MissionSystem ms = MissionSystem.get(w);
        if (schritt == 0 && t > 1) { ms.begin(new Dienst(a.equals("feuer") ? 0 : a.equals("bus") ? 1 : 2)); schritt = 1; }
        var m = ms.active; if (m == null || schritt == 0) return;
        if (schritt == 1 && t > 4) { for (var v : w.vehicles) if (v.pos.dst2(m.target) < 4) { w.player.enterVehicle(w, v); schritt = 2; break; } }
        else if (schritt == 2 && t % 6 < .1f && w.player.vehicle != null) { // Zum Ziel versetzen statt fahren, der Weg ist hier egal
            var r = ch.blockcity.missions.Places.nearestRoad(w.city, m.target.x, m.target.z, new com.badlogic.gdx.math.Vector3());
            w.player.vehicle.pos.set(r.x, w.groundHeight(r.x, r.z, 0), r.z); w.player.vehicle.speed = 0; w.camera.snapTo(w);
        }
    }
}
