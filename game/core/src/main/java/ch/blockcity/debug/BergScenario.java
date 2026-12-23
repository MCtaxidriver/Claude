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
        if (was.equals("bahn") || was.equals("gleit")) {
            if (was.equals("gleit") && schritt == 0) { if (t < 1) return; schritt = 3; t = 2; }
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
        if (was.equals("schlitten")) {
            var r = g.rennen;
            if (schritt == 0 && t > 1) { p.pos.set(r.startX(), w.groundHeight(r.startX(), r.startZ(), 0), r.startZ()); w.camera.snapTo(w); schritt = 1; t = 0; }
            else if (schritt == 1 && t > 1) { r.los(w); schritt = 2; t = 0; }
            else if (schritt == 2) {
                if (!r.aktiv) { foto("unten"); fertig("Schlitten: Tor " + r.naechstes + "/" + r.tore().length / 2 + " Zeit " + r.zeit + " Ziele " + r.ziel(3) + " " + r.ziel(2) + " " + r.ziel(1)); return; }
                Car s = r.schlitten();
                float dx = r.tore()[r.naechstes * 2] - s.pos.x, dz = r.tore()[r.naechstes * 2 + 1] - s.pos.z;
                float d = MathUtils.atan2(dx, dz) - s.yaw; d = MathUtils.atan2(MathUtils.sin(d), MathUtils.cos(d));
                c.moveX = MathUtils.clamp(-d * 2, -1, 1); c.moveY = Math.abs(d) > .6f && s.speed > 9 ? -1 : 1;
                if (t > naechstes) { naechstes += 5; foto("s" + bild++); System.out.printf("[BERG] Tor %d Tempo %.0f km/h%n", r.naechstes, s.speed * 3.6f); }
                if (t > 95) fertig("FEHLER Schlitten nicht im Tal, Tor " + r.naechstes);
            }
            return;
        }
        if (was.equals("tiere")) {
            var h = ch.blockcity.npc.Tiere.get(w).herden;
            if (schritt == 0) { int[] z = new int[3]; for (var o : h) z[o.art]++; System.out.println("[BERG] Herden Kuh/Schaf/Steinbock " + z[0] + " " + z[1] + " " + z[2]); schritt = 1; }
            if (schritt < 4 && t > naechstes) {
                int art = schritt - 1;
                for (var o : h) if (o.art == art) { p.pos.set(o.x - 9, w.groundHeight(o.x - 9, o.z, 0), o.z); p.yaw = w.camera.yaw = MathUtils.HALF_PI; w.camera.snapTo(w); break; }
                schritt++; naechstes = t + 11; bild = 0;
            } else if (schritt < 4 && schritt > 1 && bild == 0 && t > naechstes - 1) { bild = 1; foto("tier" + (schritt - 1));
            } else if (schritt == 4 && t > naechstes) { foto("tier3"); schritt = 5; naechstes = t + 1.5f; }
            else if (schritt == 5) { c.fire = true; if (t > naechstes) { foto("flucht"); fertig("Tiere gezeigt"); } }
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
