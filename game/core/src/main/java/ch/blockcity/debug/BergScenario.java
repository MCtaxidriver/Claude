package ch.blockcity.debug;

import ch.blockcity.GameWorld;
import ch.blockcity.city.Gelaende;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Player;
import ch.blockcity.input.Controls;
import ch.blockcity.vehicles.VehicleFactory;
import ch.blockcity.world.Gipfel;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Szenario "berg": ARG=bahn fährt mit der Seilbahn hoch und mit dem Gleitschirm runter, ARG=auto fährt den Gipfelweg hinauf, ARG=fuss läuft ihn. */
final class BergScenario {
    private final GameWorld w;
    private final String was = System.getenv("BLOCKCITY_ARG") == null ? "bahn" : System.getenv("BLOCKCITY_ARG");
    private int schritt, ziel = 6, bild;
    private float t, fest, naechstes;
    private Car auto;
    private final Vector3 alt = new Vector3();
    BergScenario(GameWorld w) { this.w = w; }

    private void foto(String n) { System.setProperty("blockcity.foto", n); }
    private void fertig(String s) { System.out.println("[BERG] " + s); System.setProperty("blockcity.fertig", "1"); schritt = 99; }

    void lauf(Controls c, float dt) {
        t += dt;
        Player p = w.player;
        Gipfel g = Gipfel.get(w);
        if (was.equals("bahn")) {
            if (schritt == 0 && t > 1) { Vector3 s = g.seil.first(); p.pos.set(s.x, w.groundHeight(s.x, s.z, 1), s.z + 1); w.camera.yaw = MathUtils.atan2(g.seil.peek().x - s.x, g.seil.peek().z - s.z); w.camera.snapTo(w); System.out.println("[BERG] Tal " + s + " Seilpunkte " + g.seil); schritt = 1; t = 0; }
            else if (schritt == 1 && t > 2) { if (bild++ == 0) foto("tal"); c.actionPressed = !g.faehrt(); if (g.faehrt()) { schritt = 2; t = 0; System.out.println("[BERG] steige ein"); } }
            else if (schritt == 2) {
                if (t > 10 && bild < 100) { bild = 100; foto("fahrt1"); }
                if (t > 32 && bild < 200) { bild = 200; foto("fahrt2"); w.camera.yaw += 2.6f; }
                if (!g.faehrt()) { System.out.println("[BERG] oben " + p.pos); schritt = 3; t = 0; foto("oben"); }
            }
            else if (schritt == 3 && t > 1.5f) { var b = g.alle.first(); p.pos.set(b.x + 2, b.y, b.z + 3); w.camera.yaw = MathUtils.PI; schritt = 4; t = 0; }
            else if (schritt == 4 && t > 1.5f) { if (bild < 300) { bild = 300; foto("gipfel"); } if (t > 2) { c.actionPressed = true; schritt = 5; t = 0; w.camera.yaw = -2; } }
            else if (schritt == 5) {
                if (t > 3 && bild < 400) { bild = 400; foto("flug"); }
                if (t > 3 && p.onGround) fertig("gelandet nach " + t + " s bei " + p.pos + ", Gesundheit " + p.health);
                if (t > 90) fertig("FEHLER nie gelandet " + p.pos);
            }
            return;
        }
        // Weg hinauf, ab dem Tal
        int nr = System.getenv("BLOCKCITY_WEG") == null ? 0 : Integer.parseInt(System.getenv("BLOCKCITY_WEG"));
        int[] weg = w.city.gelaende.wege.get(nr);
        boolean fahren = was.equals("auto");
        if (schritt == 0 && t > 1) {
            float x = weg[2] % Gelaende.N * 8f, z = weg[2] / Gelaende.N * 8f;
            p.pos.set(x, w.groundHeight(x, z, 0), z);
            if (fahren) {
                auto = VehicleFactory.create(w, "suv", x, z, MathUtils.atan2(weg[6] % Gelaende.N * 8f - x, weg[6] / Gelaende.N * 8f - z));
                p.enterVehicle(w, auto);
            }
            w.camera.snapTo(w); schritt = 1; t = 0; alt.set(p.pos);
        }
        if (schritt != 1) return;
        if (ziel >= weg.length) { foto("ziel"); fertig("oben nach " + t + " s auf " + p.pos + " Schaden " + (auto == null ? 0 : auto.maxHealth - auto.health)); return; }
        float dx = weg[ziel] % Gelaende.N * 8f - p.pos.x, dz = weg[ziel] / Gelaende.N * 8f - p.pos.z;
        if (dx * dx + dz * dz < (fahren ? 49 : 16)) { ziel++; return; }
        float soll = MathUtils.atan2(dx, dz);
        if (fahren) {
            float d = MathUtils.atan2(MathUtils.sin(soll - auto.yaw), MathUtils.cos(soll - auto.yaw));
            c.moveX = MathUtils.clamp(-d * 2, -1, 1);
            c.moveY = auto.speed < (Math.abs(d) > .5f ? 4 : 9) ? 1 : 0;
        } else { w.camera.yaw = soll; c.moveX = 0; c.moveY = 1; }
        if (t > naechstes) { naechstes += 12; foto("weg" + bild++); }
        fest = p.pos.dst(alt) > 2 ? 0 : fest + dt;
        if (fest == 0) alt.set(p.pos);
        if (fest > 8) { foto("fest"); fertig("FEHLER steckt fest bei Punkt " + ziel + "/" + weg.length + " " + p.pos + " Zelle " + p.pos.x / 8 + "," + p.pos.z / 8); }
    }
}
