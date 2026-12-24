package ch.blockcity.debug;

import ch.blockcity.GameWorld;
import ch.blockcity.combat.WeaponSystem;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.input.Controls;
import ch.blockcity.netz.Mitspieler;
import ch.blockcity.netz.Netz;
import com.badlogic.gdx.math.MathUtils;

/** Zwei Spiele treffen sich. BLOCKCITY_ARG: steht, geht, faehrt, fliegt, welt, hin, schiesst, mit, fangis, rennen, app. */
final class NetzScenario {
    private NetzScenario() { }
    private static final String A = TestScenario.wert("BLOCKCITY_ARG", "steht");
    private static float t, log;
    private static int schritt;
    private static Vehicle auto;
    private static boolean waffe;

    static void lauf(GameWorld w, Controls c, float dt) {
        t += dt;
        Netz n = Netz.inst;
        if (t < 1 || n == null) return;
        if (schritt == 0) {
            schritt = 1;
            float ab = A.equals("steht") || A.equals("app") ? 0 : A.equals("schiesst") ? 9 : A.equals("mit") ? 4 : 5;
            w.player.pos.set(2076 + ab, 0, 2130);
            w.player.pos.y = w.groundHeight(w.player.pos.x, w.player.pos.z, 9);
            w.player.yaw = w.camera.yaw = A.equals("schiesst") ? -MathUtils.HALF_PI : A.equals("steht") ? MathUtils.HALF_PI : 0;
            w.camera.snapTo(w);
            if (A.equals("faehrt")) { auto = ch.blockcity.vehicles.VehicleFactory.create(w, TestScenario.wert("BLOCKCITY_AUTO", "suv"), 2084, 2126, 0); w.player.enterVehicle(w, auto); }
            if (A.equals("ufo")) w.player.enterVehicle(w, auto = new ch.blockcity.weltraum.Ufo(w, 2090, 2126, 0));
            if (A.equals("fliegt")) for (Vehicle v : w.vehicles) if (v.isAircraft() && v.length < 14 && auto == null) { auto = v; v.pos.set(2084, w.groundHeight(2084, 2126, 5), 2126); w.player.enterVehicle(w, v); }
            if (A.equals("schiesst")) { WeaponSystem ws = WeaponSystem.get(w); ws.giveWeapon("rifle", 200); }
            for (Vehicle v : w.vehicles) if (v != auto && v.pos.dst2(w.player.pos) < 900) v.removed = true;
        }
        Mitspieler m = n.leute.size > 0 ? n.leute.first() : null;
        if ((log -= dt) < 0) {
            log = 2;
            System.out.printf("[NETZ] %s t=%.0f ich=%d leute=%d hp=%.0f pos=%.0f,%.1f,%.0f veh=%s faenger=%d rennen=%b | %s%n", A, t, n.ich, n.leute.size, w.player.health, w.player.pos.x, w.player.pos.y, w.player.pos.z,
                    w.player.vehicle == null ? "-" : w.player.vehicle.getClass().getSimpleName(), n.faenger, n.rennen, m == null ? "-" : m.name + " bei " + Math.round(m.pos.x) + "," + Math.round(m.pos.z) + " hp=" + m.health + " auto=" + (m.geist == null ? "-" : m.geist.art) + " waffe=" + m.waffe);
        }
        if (m == null) return;
        switch (A) {
            case "geht" -> { c.moveY = MathUtils.sin(t) * .7f; c.moveX = MathUtils.cos(t) * .7f; if (schritt == 1 && t > 12) { schritt = 2; n.nenne("Bruder"); n.sage(1); } }
            case "welt" -> { if (schritt == 1 && t > 9) { schritt = 2; System.out.println("[NETZ] andere Welt"); ch.blockcity.Worlds.load(0); } }
            case "fliegt", "ufo" -> { if (t > 14) { c.moveY = t > 19 ? .6f : 0; c.up = true; } }
            case "steht2" -> { }
            case "faehrt" -> { if (t > 14 && t < 15) { c.moveY = 1; c.moveX = .35f; } }
            case "schiesst", "schnee" -> { if (t > 6) { if (!w.player.aiming) c.aimPressed = true; var k = w.camera.cam; float zx = m.pos.x - k.position.x, zz = m.pos.z - k.position.z, l = (float) Math.sqrt(zx * zx + zz * zz); w.camera.yaw += MathUtils.sin(MathUtils.atan2(zx, zz) - MathUtils.atan2(k.direction.x, k.direction.z)); w.camera.pitch += ((k.position.y - m.pos.y - 1.1f) / l + k.direction.y) * .5f; c.fire = t > 8 && t < 12; } }
            case "mit" -> { if (t > 7 && w.player.vehicle == null && m.geist != null && schritt == 1) { c.actionPressed = ((int) (t * 4) & 1) == 0; if (!c.actionPressed) return; } if (t > 16 && schritt == 2 && w.player.vehicle != null) { schritt = 3; c.actionPressed = true; System.out.println("[NETZ] aussteigen"); return; } if (w.player.vehicle != null && schritt < 3) { schritt = 2; WeaponSystem ws = WeaponSystem.get(w); if (!waffe) { waffe = true; ws.giveWeapon("smg", 200); } c.fire = t % 4 < 2; c.lookDX = 6; } }
            case "fangis" -> { if (schritt == 1 && t > 6) { schritt = 2; n.fangenStarten(); } if (n.faenger == n.ich) { w.camera.yaw = MathUtils.atan2(m.pos.x - w.player.pos.x, m.pos.z - w.player.pos.z); c.moveY = 1; } }
            case "rennen" -> { if (schritt == 1 && t > 6) { schritt = 2; n.rennenStarten(); } if (n.rennen && n.rennStart < -4) { w.player.pos.set(n.rennX + 6, 0, n.rennZ); w.player.pos.y = w.groundHeight(n.rennX + 6, n.rennZ, 9); } }
            case "hin" -> { if (schritt == 0 || t < 6) w.player.pos.set(2600, 0, 2130); else if (schritt == 1) { schritt = 2; System.out.println("[NETZ] hin " + n.hin(m.nr)); } }
            case "app" -> { if (schritt == 1 && t > 6) { schritt = 2; ch.blockcity.activities.PhoneHud.debugOeffne("FREUNDE"); } }
            default -> { }
        }
    }
}
