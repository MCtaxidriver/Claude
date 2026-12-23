package ch.blockcity.debug;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.city.Gelaender;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.input.Controls;
import ch.blockcity.vehicles.VehicleFactory;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Ich laufe und fahre gegen Dinge und schaue, wo ich stehen bleibe. */
final class HitboxScenario {
    private static int schritt; private static float seit; private static Car auto; private static float weit;
    private static Vector3 ziel = new Vector3();

    static void lauf(GameWorld w, Controls c, String name, int arg, float dt) {
        seit += dt;
        if (name.equals("hitdach")) dach(w, c, arg);
        else if (name.equals("hitbruecke")) bruecke(w, c, arg);
        else if (name.equals("hitauto")) zuFuss(w, c, dt);
        else if (name.equals("hitlm")) wahrzeichen(w, arg);
        else verkehr(w);
    }

    /** Ein hohes Haus mit niedrigem Klimakasten: dagegen laufen, hinaufspringen, stehen bleiben. */
    private static void dach(GameWorld w, Controls c, int arg) {
        CityMap m = w.city;
        if (schritt == 0 && seit > 1) {
            int n = 0;
            for (var b : m.buildings) {
                if (b.kind != CityMap.D_DOWNTOWN || b.height < 30 || b.name != null) continue;
                for (float x = b.x0 * 8 + 4; x < b.x1 * 8 - 3 && schritt == 0; x += 1) for (float z = b.z0 * 8 + 4; z < b.z1 * 8 - 3; z += 1)
                    if (Math.abs(m.oben(x, z, 1e4f) - b.height - 1.6f) < .01f) { if (n++ >= arg) { ziel.set(x, b.height, z); schritt = 1; } break; }
                if (schritt == 1) break;
            }
            w.player.pos.set(ziel.x, ziel.y + .6f, ziel.z - 3.5f); w.player.vel.setZero(); w.camera.yaw = 0; w.camera.snapTo(w); seit = 0;
            System.out.println("[HIT] Dach " + ziel);
        } else if (schritt == 1) {
            w.camera.yaw = 0;
            if (seit > .5f && seit < 2.5f) c.moveY = .6f;
            if (seit > 2.4f) { System.out.println("[HIT] vor dem Kasten: Abstand " + (ziel.z - w.player.pos.z) + " Höhe " + (w.player.pos.y - ziel.y)); schritt = 2; seit = 0; }
        } else if (schritt == 2) {
            w.camera.yaw = 0;
            if (seit > 3) c.moveY = seit < 3.75f ? .6f : 0;
            c.jump = seit > 3 && seit < 3.2f;
            if (seit > 5) { System.out.println("[HIT] nach dem Sprung: Abstand " + (ziel.z - w.player.pos.z) + " Höhe " + (w.player.pos.y - ziel.y)); schritt = 3; }
        }
    }

    /** Mit Vollgas in mehreren Winkeln gegen beide Geländer der Brücke zur Wüste. */
    private static void bruecke(GameWorld w, Controls c, int arg) {
        float[] g = w.city.gelaender().g.items;
        int n = w.city.gelaender().g.size / 6;
        float[] winkel = {.25f, .6f, 1.1f, 1.5f};
        if (schritt / 2 >= 8) return;
        int nr = -1, i = 0, seite = schritt / 2 % 2, treffer = 0;
        // das Stück, das dem Punkt auf der Brücke am nächsten liegt, auf beiden Seiten
        float bd = 1e9f, px = arg == 0 ? 3180 : 1500, pz = arg == 0 ? 1700 : 1500;
        for (int k = 0; k < n; k++) { float d = Vector3.dst2(g[k * 6], 0, g[k * 6 + 1], px, 0, pz); if (d < bd) { bd = d; nr = k; } }
        nr = Math.max(4, Math.min(n - 6, nr)) + seite;
        i = nr * 6;
        float mx = (g[i] + g[i + 2]) / 2, mz = (g[i + 1] + g[i + 3]) / 2, aussen = MathUtils.atan2(-g[i + 4], -g[i + 5]);
        if (schritt % 2 == 0 && seit > (schritt == 0 ? 2 : 0)) {
            for (Vehicle v : w.vehicles) if (v != auto && v.pos.dst2(mx, 0, mz) < 3600) v.removed = true;
            if (auto == null) { auto = VehicleFactory.create(w, "sedan", mx, mz, 0); w.player.enterVehicle(w, auto); }
            float yaw = aussen + MathUtils.HALF_PI - winkel[schritt / 4 % 4];
            auto.yaw = yaw; auto.pos.set(mx + g[i + 4] * 4 - MathUtils.sin(yaw) * 5, 0, mz + g[i + 5] * 4 - MathUtils.cos(yaw) * 5);
            auto.speed = 14; auto.slip = 0; auto.health = auto.maxHealth;
            w.camera.yaw = yaw; w.camera.snapTo(w);
            schritt++; seit = 0; weit = -99;
        } else if (schritt % 2 == 1) {
            c.moveY = 1; auto.health = auto.maxHealth;
            float fx = auto.forwardX(), fz = auto.forwardZ();
            for (int s = 0; s < n; s++) for (int k = 0; k < 4; k++) {
                float o = (k < 2 ? .5f : -.5f) * auto.length, q = ((k & 1) == 0 ? .5f : -.5f) * auto.width, x = auto.pos.x + fx * o + fz * q - g[s * 6], z = auto.pos.z + fz * o - fx * q - g[s * 6 + 1];
                float dx = g[s * 6 + 2] - g[s * 6], dz = g[s * 6 + 3] - g[s * 6 + 1], t = (x * dx + z * dz) / (dx * dx + dz * dz), d = -(x * g[s * 6 + 4] + z * g[s * 6 + 5]);
                if (t >= 0 && t <= 1 && d < 4) weit = Math.max(weit, d + Gelaender.HALB);
            }
            if (seit > 2) { System.out.printf("[HIT] Winkel %.0f Grad, Seite %d: ragt höchstens %.2f m, Tempo %.1f, Zelle %d,%d%n", winkel[schritt / 4 % 4] * 57.3f, seite, weit, auto.speed, (int) (auto.pos.x / 8), (int) (auto.pos.z / 8)); schritt++; seit = 0; }
        }
    }

    /** Zu Fuss von vier Seiten gegen ein Auto und einen Töff, danach einsteigen. */
    private static void zuFuss(GameWorld w, Controls c, float dt) {
        if (schritt == 0) { if (seit < 1.5f) return; ziel.set(w.city.playerSpawn); schritt = 1; seit = 99; }
        if (schritt > 9) return;
        if (seit > 2.5f) {
            if (schritt > 1) {
                float x = w.player.pos.x - auto.pos.x, z = w.player.pos.z - auto.pos.z, f = Math.abs(x * auto.forwardX() + z * auto.forwardZ()) - auto.length / 2, q = Math.abs(x * auto.forwardZ() - z * auto.forwardX()) - auto.width / 2;
                System.out.printf("[HIT] Seite %d: Luft bis zum Blech %.2f m%n", schritt, Math.max(f, q));
            }
            if (schritt == 9) { c.actionPressed = true; schritt = 10; System.out.println("[HIT] einsteigen möglich: " + (w.player.reachVehicle == auto)); return; }
            if (schritt == 1 || schritt == 5) { if (auto != null) auto.removed = true; auto = VehicleFactory.create(w, schritt == 1 ? "sedan" : "motorbike", ziel.x, ziel.z, .7f); }
            float a = .7f + schritt * MathUtils.HALF_PI;
            w.player.pos.set(auto.pos.x - MathUtils.sin(a) * 4.5f, auto.pos.y, auto.pos.z - MathUtils.cos(a) * 4.5f); w.player.vel.setZero();
            w.camera.yaw = a; w.camera.snapTo(w);
            schritt++; seit = 0;
        }
        c.moveY = .6f; w.camera.yaw = .7f + (schritt - 1) * MathUtils.HALF_PI;
    }

    /** Blick auf ein Wahrzeichen und zu Fuss vom Rand her zu jedem Fund: Kommt eine Figur überall hin? */
    private static void wahrzeichen(GameWorld w, int arg) {
        if (seit < 1) return;
        ch.blockcity.world.Landmarks lm = null;
        for (var s : w.systems) if (s instanceof ch.blockcity.world.Landmarks l) lm = l;
        if (schritt == 0) {
            schritt = 1;
            Vector3 q = new Vector3();
            int fest = 0, zu = 0;
            for (int i = 0; i < 60; i++) if (lm.debugKofferNear(i, q)) {
                q.x -= 4; q.y += .3f; fest++;
                if (w.city.resolveCircle(q, .35f, null) || !erreichbar(w, q)) { zu++; System.out.println("[HIT] Koffer " + i + " unerreichbar bei " + q); }
            }
            System.out.println("[HIT] Koffer " + fest + ", unerreichbar " + zu);
        }
        float[] yaw = new float[1];
        if (seit > 2 && schritt == 1 && lm.debugViewpoint(arg, w.player.pos, yaw)) { schritt = 2; w.camera.yaw = yaw[0]; w.camera.snapTo(w); }
    }

    /** Suche in Halbmeterschritten mit derselben Kollision wie die Figur, bis ich 40 m weit draussen bin. */
    private static boolean erreichbar(GameWorld w, Vector3 von) {
        int n = 201; boolean[] war = new boolean[n * n]; int[] offen = new int[n * n]; int a = 0, b = 0;
        Vector3 p = new Vector3();
        offen[b++] = 100 * n + 100; war[100 * n + 100] = true;
        while (a < b) {
            int k = offen[a++], i = k % n, j = k / n;
            if (Math.abs(i - 100) > 78 || Math.abs(j - 100) > 78) return true;
            for (int d = 0; d < 4; d++) {
                int x = i + (d == 0 ? 1 : d == 1 ? -1 : 0), z = j + (d == 2 ? 1 : d == 3 ? -1 : 0);
                if (war[z * n + x]) continue;
                war[z * n + x] = true;
                p.set(von.x + (x - 100) * .5f, von.y, von.z + (z - 100) * .5f);
                p.y = w.groundHeight(p.x, p.z, von.y + 1) + 1.06f; // mit Sprung
                if (p.y > von.y + 3 || w.city.resolveCircle(p, .3f, null)) continue;
                offen[b++] = z * n + x;
            }
        }
        return false;
    }

    /** Verkehr auf den Brücken zählen und schauen, ob jemand stehen bleibt. */
    private static void verkehr(GameWorld w) {
        if (schritt == 0 && seit > 1) {
            schritt = 1; seit = 0;
            float[] g = w.city.gelaender().g.items;
            int i = w.city.gelaender().g.size / 12 * 6;
            w.player.pos.set(g[i] + g[i + 4], 0, g[i + 1] + g[i + 5]); w.camera.snapTo(w);
        }
        if (schritt < 1 || seit < 5) return;
        seit = 0; schritt++;
        int n = 0, steht = 0, stau = 0; float tempo = 0;
        for (Vehicle v : w.vehicles) if (v instanceof Car q && q.ai != null && w.city.tileAt(q.pos.x, q.pos.z) == CityMap.BRIDGE) { n++; tempo += q.speed; if (q.speed < 1) steht++; }
        for (Vehicle v : w.vehicles) if (v instanceof Car q && q.ai != null) stau += q.speed < 1 ? 1 : 0;
        System.out.printf("[HIT] Brücke %d Autos, %d stehen, Schnitt %.1f m/s, überall stehen %d von %d%n", n, steht, n == 0 ? 0 : tempo / n, stau, w.vehicles.size);
    }
}
