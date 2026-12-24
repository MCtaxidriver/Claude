package ch.blockcity.weltraum;

import ch.blockcity.GameWorld;
import ch.blockcity.combat.WeaponSystem;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.input.Controls;
import com.badlogic.gdx.math.MathUtils;

/**
 * Prüfläufe im All. BLOCKCITY_ALL: Ort (start, flug, mond, station) und auf Wunsch ",x,z,grad,neigung[,y]" relativ zur Mitte.
 * BLOCKCITY_TUN: rover, rennen, golf, ufo, jagd, vor, drehen, kampf, heim, strahl.
 */
public final class AllScenario {
    private static boolean da, gedrueckt;
    private static float seit, logT;
    private static final String TUN = System.getenv("BLOCKCITY_TUN") == null ? "" : System.getenv("BLOCKCITY_TUN");

    private static float hoch;
    public static void lauf(GameWorld w, Controls c, float t, float dt) {
        if (t < 1) return;
        Weltraum all = Weltraum.get(w);
        String[] p = System.getenv("BLOCKCITY_ALL").split(",");
        if (!da) {
            da = true;
            all.test(p[0]);
            Fremdwelt f = w.city.fremd;
            if (f != null && p.length > 2) {
                w.player.pos.set(f.mx + Float.parseFloat(p[1]), 0, f.mz + Float.parseFloat(p[2]));
                w.player.pos.y = p.length > 5 ? Float.parseFloat(p[5]) : w.groundHeight(w.player.pos.x, w.player.pos.z, 9);
                w.player.yaw = w.camera.yaw = p.length > 3 ? Float.parseFloat(p[3]) * MathUtils.degreesToRadians : 0;
                if (p.length > 4) w.camera.pitch = Float.parseFloat(p[4]);
                w.camera.snapTo(w);
            }
            if (TUN.equals("rover")) for (Vehicle v : w.vehicles) if (v instanceof Rover && w.player.vehicle == null) w.player.enterVehicle(w, v);
            if (TUN.equals("ufo") || TUN.equals("strahl")) for (Vehicle v : w.vehicles) if (v instanceof Ufo && w.player.vehicle == null) w.player.enterVehicle(w, v);
            if (TUN.equals("kampf")) { WeaponSystem s = WeaponSystem.get(w); s.giveWeapon("rifle", 200); }
            if (TUN.equals("heim")) all.los(false, true);
        }
        seit += dt;
        if ((logT -= dt) < 0) {
            logT = 1;
            System.out.printf("[ALL] %.0f fremd=%s pos=%.1f,%.1f,%.1f veh=%s hp=%.0f chf=%d %s%n", seit, w.city.fremd == null ? "-" : w.city.fremd.getClass().getSimpleName(), w.player.pos.x, w.player.pos.y, w.player.pos.z,
                    w.player.vehicle == null ? "-" : w.player.vehicle.displayName, w.player.health, w.money, all.stand());
        }
        switch (TUN) {
            case "rover" -> { c.moveY = 1; c.moveX = MathUtils.sin(seit * .5f) * .4f; }
            case "rennen", "golf", "jagd" -> { if (seit > .5f && !gedrueckt) { gedrueckt = true; c.actionPressed = true; } all.testLenken(c, seit); }
            case "vor" -> c.moveY = 1;
            case "hoch" -> { c.jump = seit % 1.7f > .3f; if (w.player.pos.y > hoch) System.out.printf("[ALL] hoch %.2f bei %.1f,%.1f%n", hoch = w.player.pos.y, w.player.pos.x, w.player.pos.z); }
            case "jet" -> { c.jump = seit > .5f && seit < 6; c.moveY = 1; }
            case "meer" -> all.testTauchen(c, seit);
            case "raus" -> { c.moveY = seit < 7 ? 1 : 0; }
            case "drehen" -> c.lookDX = 260 * dt;
            case "ufo" -> { c.up = seit > 1; if (seit < 14) c.moveY = .3f; if (w.city.fremd == null) { c.up = false; } }
            case "strahl" -> { c.up = seit > 4 && seit < 6; c.fire = seit > 1 && seit < 12; }
            case "kampf" -> { if (seit < .1f) c.aimPressed = true; c.fire = seit > 1; }
            default -> { }
        }
    }
}
