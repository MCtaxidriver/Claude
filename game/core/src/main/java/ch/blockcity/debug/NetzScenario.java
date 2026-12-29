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
        if (ABLAUF != null) { ablauf(w, c, n, dt); return; }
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

    // ---------------- Ablauf nach Drehbuch ----------------
    /** BLOCKCITY_ABLAUF="3:ort,2076,2130;8:auftrag;12:karte" führt Befehle zu festen Zeiten aus. */
    private static final String ABLAUF = System.getenv("BLOCKCITY_ABLAUF");
    private static String[] plan; private static int nr;
    private static String halten = "";
    private static float arbeitT, tippT, torT, leben0, tempo0, ringLog; private static int pi = -1; private static final com.badlogic.gdx.math.Vector3 torO = new com.badlogic.gdx.math.Vector3();
    private static void ablauf(GameWorld w, Controls c, Netz n, float dt) {
        if (hohl != null) hohlPruefen(w);
        if (plan == null) plan = ABLAUF.split(";");
        while (nr < plan.length && t >= Float.parseFloat(plan[nr].substring(0, plan[nr].indexOf(':')))) {
            String[] b = plan[nr].substring(plan[nr].indexOf(':') + 1).split(",");
            nr++;
            try { befehl(w, n, b); } catch (RuntimeException e) { System.out.println("[NETZ] FEHLER bei " + b[0]); e.printStackTrace(System.out); }
        }
        if (halten.contains("tor") && (torT -= dt) < 0) { torT = .1f; if (ch.blockcity.minigames.Minigames.get(w).debugTor(torO) && w.player.vehicle != null) { w.player.vehicle.pos.set(torO.x, w.groundHeight(torO.x, torO.z, 50), torO.z); w.player.vehicle.speed = 0; } }
        if (halten.contains("ring") && w.player.vehicle != null && ch.blockcity.minigames.Minigames.debugPfad() != null) { // mit Vollgas der Mittellinie nach
            var p = ch.blockcity.minigames.Minigames.debugPfad(); Vehicle v = w.player.vehicle; int nk = p.size / 2;
            if (pi < 0) pi = 0;
            for (int k = 0; k < 40; k++) { int a = pi, z = (pi + 1) % nk; if (Math.hypot(p.get(z * 2) - v.pos.x, p.get(z * 2 + 1) - v.pos.z) < Math.hypot(p.get(a * 2) - v.pos.x, p.get(a * 2 + 1) - v.pos.z)) pi = z; else break; }
            int vor = (pi + 2 + (int) (Math.abs(v.speed) * .045f)) % nk, nach = (vor + 1) % nk;
            float tx = p.get(vor * 2), tz = p.get(vor * 2 + 1), rx = p.get(nach * 2) - tx, rz = p.get(nach * 2 + 1) - tz, rl = Math.max(.1f, (float) Math.hypot(rx, rz));
            tx -= rz / rl * 3; tz += rx / rl * 3; // auf der rechten Spur
            float d = MathUtils.atan2(tx - v.pos.x, tz - v.pos.z) - v.yaw; while (d > MathUtils.PI) d -= MathUtils.PI2; while (d < -MathUtils.PI) d += MathUtils.PI2;
            c.moveY = 1; c.moveX = MathUtils.clamp(-d * 3, -1, 1);
            if (v.health < leben0 - 1 || v.speed < tempo0 - 8) { Vehicle nah = null; for (Vehicle q : w.vehicles) if (q != v && (nah == null || q.pos.dst2(v.pos) < nah.pos.dst2(v.pos))) nah = q; System.out.printf("[WER] %s %.0f m%n", nah == null ? "-" : nah.displayName, nah == null ? 0 : nah.pos.dst(v.pos)); } if (v.health < leben0 - 1 || v.speed < tempo0 - 8) System.out.printf("[STOSS] t=%.0f bei %d,%d tempo %.0f -> %.0f leben %.0f%n", t, (int) (v.pos.x / 8), (int) (v.pos.z / 8), tempo0, v.speed, v.health);
            leben0 = v.health; tempo0 = v.speed; v.health = v.maxHealth; leben0 = v.health;
            if ((ringLog -= dt) < 0) { ringLog = 10; System.out.printf("[FAHRT] t=%.0f punkt %d/%d tempo %.0f km/h %s%n", t, pi, nk, v.speed * 3.6f, ch.blockcity.minigames.Minigames.get(w).rennstand()); }
        }
        if (halten.contains("ring")) ch.blockcity.spass.Luft.get(w).probe();
        if (halten.contains("gleit")) { w.player.vel.setZero(); w.player.pos.x += com.badlogic.gdx.math.MathUtils.sin(w.player.yaw) * 120 / 30f; w.player.pos.z += com.badlogic.gdx.math.MathUtils.cos(w.player.yaw) * 120 / 30f; w.player.pos.y = w.city.oben(w.player.pos.x, w.player.pos.z, 500) + .1f; w.camera.snapTo(w); }
        if (halten.contains("vor")) c.moveY = 1; if (halten.contains("nitro")) c.sprint = true; if (halten.contains("hoch")) c.jump = true; if (halten.contains("zug")) c.moveY = -1; if (halten.contains("gas")) c.up = true; if (halten.contains("sinke")) c.down = true; if (halten.contains("rechts")) c.moveX = .8f; if (halten.contains("links")) c.moveX = -.8f; if (halten.contains("hand")) c.brake = true; if (halten.contains("hopp") && (int) (t * 10) % 25 == 0) c.hopp = true;
        if (halten.contains("log") && w.player.vehicle instanceof ch.blockcity.entity.Car q) System.out.printf("[AUTO] t=%.2f y=%.2f boden=%.2f v=%.1f slip=%.1f vy=%.1f luft=%b drift=%.2f gier=%.2f leben=%.0f%n", t, q.pos.y, w.groundHeight(q.pos.x, q.pos.z, q.pos.y), q.speed, q.slip, q.stVy, q.stAir, q.drift, q.yaw, q.health);
        if (halten.contains("tippt") && (tippT -= dt) <= 0) { tippT = 2.6f; ch.blockcity.minigames.Minigames.get(w).debugMain = .25f + (nr * 7 + (int) (t * 3)) % 5 * .12f; }
        if (halten.contains("schiess") && !w.npcs.isEmpty()) { zielen(w, c, n); c.fire = t % 1.5f < 1; }
        if (halten.contains("arbeite") && (arbeitT -= dt) <= 0) {
            var m0 = ch.blockcity.missions.MissionSystem.get(w).active;
            if (m0 != null && m0.hasTarget && Math.hypot(m0.target.x - w.player.pos.x, m0.target.z - w.player.pos.z) > m0.targetRadius * .6f) {
                float y = w.groundHeight(m0.target.x, m0.target.z, w.city.boden(m0.target.x, m0.target.z) + 1);
                Vehicle v = w.player.vehicle;
                if (v != null) { v.speed = 0; v.pos.set(m0.target.x + 1, y, m0.target.z + 1); }
                w.player.pos.set(m0.target.x + 1, y, m0.target.z + 1);
            }
            if (m0 != null && w.player.vehicle == null && m0.objective.startsWith("Steig in")) for (Vehicle v : w.vehicles) if (v instanceof ch.blockcity.entity.Car a && m0.gehoert(a) && a.pos.dst(w.player.pos) < 9) { w.player.enterVehicle(w, a); break; }
            arbeitT = 1.1f;
        }
        if ((log -= dt) > 0) return;
        log = 2;
        var ms = ch.blockcity.missions.MissionSystem.get(w); var mg = ch.blockcity.minigames.Minigames.get(w);
        System.out.printf("[NETZ] t=%.0f ich=%d pos=%.0f,%.0f hp=%.0f sterne=%d geld=%d veh=%s | %s | auftrag=%s spiel=%s chef=%d duell=%d angebote=%d zeit=%.2f wetter=%d/%.2f%n", t, n.ich, w.player.pos.x, w.player.pos.z, w.player.health, w.wantedLevel, w.money,
                w.player.vehicle == null ? "-" : w.player.vehicle.getClass().getSimpleName(), bestand(w), ms.active == null ? "-" : ms.active.getClass().getSimpleName() + ":" + ms.active.objective, mg.spiel() + "/" + mg.isBusy(), n.truppe.chef, n.truppe.duell, n.truppe.angebote.size, w.dayTime, ch.blockcity.weather.WeatherSystem.get(w).state(), ch.blockcity.weather.WeatherSystem.naesse);
        for (Mitspieler m : n.leute) System.out.printf("[NETZ]    %d %s pos=%.0f,%.0f hp=%.0f sterne=%d chef=%d duell=%d/%s ziel=%b raum=%d%n", m.nr, m.name, m.pos.x, m.pos.z, m.health, m.sterne, m.chef, m.duell, m.duellText, m.hatZiel, m.raum());
    }
    /** Eigene und fremde Figuren, dazu eine Prüfliste der nächsten Fremden mit Nummer und Ort. Beide Geräte müssen dasselbe zeigen. */
    private static String bestand(GameWorld w) {
        int pe = 0, pf = 0, ce = 0, cf = 0, oe = 0, of = 0, xf = 0;
        for (var a : w.npcs) {
            boolean f = a instanceof ch.blockcity.netz.Fremd;
            if (a instanceof ch.blockcity.police.Officer) { if (f) of++; else oe++; } else if (a instanceof ch.blockcity.npc.Pedestrian) { if (f) pf++; else pe++; } else if (f) xf++;
        }
        for (var a : w.vehicles) if (a instanceof ch.blockcity.entity.Car car && !car.display) { if (a instanceof ch.blockcity.netz.Fremd) cf++; else ce++; }
        return "leute " + pe + "+" + pf + " autos " + ce + "+" + cf + " polizei " + oe + "+" + of + " andere +" + xf;
    }
    private static com.badlogic.gdx.utils.Array<ch.blockcity.city.CityMap.Building> hohl;
    private static int hohlI, hohlT, hohlBild;
    /** Fliegt alle ausgewählten Häuser von fünf Seiten an und zählt pinke Bildpunkte (Prüfansicht BLOCKCITY_HOHL). */
    private static void hohlPruefen(GameWorld w) {
        if (hohlI >= hohl.size * 5) { hohl = null; System.out.println("[HOHL] fertig"); return; }
        var h = hohl.get(hohlI / 5); int seite = hohlI % 5; float z = ch.blockcity.city.CityMap.CELL;
        float mx = (h.x0 + h.x1) * z / 2, mz = (h.z0 + h.z1) * z / 2, bx = (h.x1 - h.x0) * z / 2, bz = (h.z1 - h.z0) * z / 2, y = w.city.boden(mx, mz);
        if (hohlT == 0) {
            float d = 5 + Math.min(h.height, 14) * .5f, dx = seite == 0 ? 1 : seite == 1 ? -1 : seite == 4 ? .8f : 0.02f, dz = seite == 2 ? 1 : seite == 3 ? -1 : seite == 4 ? .7f : 0.02f;
            w.player.pos.set(mx + bx + 3, w.groundHeight(mx + bx + 3, mz, 9), mz);
            w.camera.override = true;
            w.camera.overridePos.set(mx + dx * (bx + d), y + (seite == 4 ? h.height + 9 : Math.min(h.height * .7f, 5)), mz + dz * (bz + d));
            if (seite < 4) { boolean zu = false; for (float f = 0.05f; f < 1; f += .15f) if (w.city.heightAt(ch.blockcity.city.CityMap.cellOf(mx + dx * (bx + d * f + .3f)), ch.blockcity.city.CityMap.cellOf(mz + dz * (bz + d * f + .3f))) > 0) zu = true; if (zu) { hohlI++; return; } }
            w.camera.overrideLook.set(mx, y + (seite == 4 ? h.height * .8f : Math.min(h.height * .5f, 5)), mz);
        }
        if (++hohlT < (seite == 0 ? 5 : 3)) return;
        int W = com.badlogic.gdx.Gdx.graphics.getBackBufferWidth(), H = com.badlogic.gdx.Gdx.graphics.getBackBufferHeight(), n = 0;
        var px = com.badlogic.gdx.graphics.Pixmap.createFromFrameBuffer(0, 0, W, H); var bb = px.getPixels();
        for (int i = 0; i < W * H; i++) if ((bb.get(i * 4) & 255) > 250 && (bb.get(i * 4 + 1) & 255) < 5 && (bb.get(i * 4 + 2) & 255) > 250) n++;
        if (n > W * H / 900) {
            System.out.printf("[HOHL] %.1f%% kind=%d name=%s bei %.0f,%.0f h=%.1f seite=%d bild=%d%n", n * 100f / W / H, h.kind, h.name, mx, mz, h.height, seite, hohlBild);
            if (hohlBild < 80) com.badlogic.gdx.graphics.PixmapIO.writePNG(com.badlogic.gdx.Gdx.files.absolute("/tmp/hohl/" + hohlBild++ + ".png"), px, 1, true);
        }
        px.dispose(); hohlT = 0; hohlI++;
    }
    private static void zielen(GameWorld w, Controls c, Netz n) {
        ch.blockcity.entity.Character best = null; float bd = 3600;
        for (var a : w.npcs) {
            boolean ok = halten.contains("freund") ? a instanceof Mitspieler : a instanceof ch.blockcity.netz.Fremd || a instanceof ch.blockcity.police.Officer || a instanceof ch.blockcity.minigames.Zombie;
            if (!ok || a.dead || a.removed) continue;
            float d = a.pos.dst2(w.player.pos); if (d < bd) { bd = d; best = a; }
        }
        if (best == null) return;
        if (!w.player.aiming) c.aimPressed = true;
        var k = w.camera.cam; float zx = best.pos.x - k.position.x, zz = best.pos.z - k.position.z, l = (float) Math.sqrt(zx * zx + zz * zz);
        w.camera.yaw += MathUtils.sin(MathUtils.atan2(zx, zz) - MathUtils.atan2(k.direction.x, k.direction.z)); w.camera.pitch += ((k.position.y - best.pos.y - 1.1f) / l + k.direction.y) * .5f;
    }
    private static final com.badlogic.gdx.utils.Array<ch.blockcity.entity.Character> probe = new com.badlogic.gdx.utils.Array<>();
    private static void befehl(GameWorld w, Netz n, String[] b) {
        System.out.printf("[NETZ] t=%.1f > %s%n", t, String.join(",", b));
        var ms = ch.blockcity.missions.MissionSystem.get(w); var mg = ch.blockcity.minigames.Minigames.get(w);
        switch (b[0]) {
            case "oben" -> { float ox = Float.parseFloat(b[1]), oz = Float.parseFloat(b[2]), oy = w.city.oben(ox, oz, 1e6f); System.out.println("[OBEN] " + oy + " boden " + w.city.boden(ox, oz)); if (b.length > 3) { var g = ch.blockcity.vehicles.VehicleFactory.create(w, "gletscher", w.player.pos.x + 4, w.player.pos.z, 0); w.player.enterVehicle(w, g); g.pos.set(ox, oy + 12, oz); ((ch.blockcity.entity.Wunderwagen) g).inDieLuft(oy + 12); ((ch.blockcity.entity.Wunderwagen) g).umschalten(w); } }
            case "ort" -> { w.camera.override = false; if (w.player.vehicle != null) w.player.exitVehicle(w); w.player.pos.set(Float.parseFloat(b[1]), 0, Float.parseFloat(b[2])); w.player.pos.y = w.groundHeight(w.player.pos.x, w.player.pos.z, 9); if (b.length > 3) w.player.yaw = w.camera.yaw = Float.parseFloat(b[3]); w.camera.snapTo(w); }
            case "auto" -> { auto = ch.blockcity.vehicles.VehicleFactory.create(w, b[1], w.player.pos.x + 3, w.player.pos.z, 0); w.player.enterVehicle(w, auto); }
            case "aus" -> { if (w.player.vehicle != null) w.player.exitVehicle(w); }
            case "finger" -> { // echter kurzer Tipp auf einen Knopf, wie auf dem Handy
                var tc = ch.blockcity.GameScreen.current.touch; var k = tc.get(b[1]); int y = com.badlogic.gdx.Gdx.graphics.getHeight() - (int) k.y;
                tc.touchDown((int) k.x, y, 7, 0); tc.touchUp((int) k.x, y, 7, 0);
            }
            case "wo" -> System.out.printf("[WO] t=%.1f %.1f %.2f %.1f%n", t, w.player.pos.x, w.player.pos.y, w.player.pos.z);
            case "profil" -> { float x = Float.parseFloat(b[1]), z0 = Float.parseFloat(b[2]), z1 = Float.parseFloat(b[3]); StringBuilder q = new StringBuilder(); for (float z = z0; z <= z1; z += .5f) q.append(String.format("%.1f:%.2f/%.2f ", z, w.city.oben(x, z, 50), w.city.oben(x, z, 0))); System.out.println("[WO] " + q); }
            case "schwarz" -> System.out.println(ch.blockcity.betrieb.Hinterzimmer.get(w).debug(b[1]));
            case "fenster" -> { var m = new ch.blockcity.economy.MenuPanel("Probefenster"); m.text = "Der Wirt nickt langsam. Drei Generationen haben hier gekocht, und jetzt fragt er dich, ob du übernehmen willst. Überleg es dir gut, die Rösti bleibt so oder so auf der Karte!"; for (int i = 0; i < Integer.parseInt(b[1]); i++) m.add("Angebot " + (i + 1), "CHF 100", q -> { }).sub = "Kleingedrucktes dazu"; ch.blockcity.economy.MenuUi.open(m); }
            case "kopf" -> { ch.blockcity.render.CameraController.testBlick = b.length > 2; if (b.length > 2) { ch.blockcity.render.CameraController.testB = Float.parseFloat(b[1]) * MathUtils.degreesToRadians; ch.blockcity.render.CameraController.testP = Float.parseFloat(b[2]) * MathUtils.degreesToRadians; } }
            case "geruecht" -> ch.blockcity.world.Geheim.get(w).geruecht();
            case "fern" -> { // fern,<Name|hof0..|x:z>,<Abstand>,<Höhe>,<Grad>
                float fx = 0, fz = 0, fy = 0; if (b[1].contains(":")) { fx = Float.parseFloat(b[1].split(":")[0]); fz = Float.parseFloat(b[1].split(":")[1]); } else if (b[1].startsWith("hof")) { var h = ch.blockcity.betrieb.Bauernhof.get(w).ort(b[1].charAt(3) - '0'); fx = h.x; fz = h.z; } else if (b[1].startsWith("home")) { for (var h : ch.blockcity.home.HomeSystem.get(w).homes) if (h.id.equals(b[1].substring(5))) { fx = h.poi.pos.x; fz = h.poi.pos.z; } } else for (var h : w.city.buildings) if (b[1].equals(h.name)) { fx = (h.x0 + h.x1) * 4; fz = (h.z0 + h.z1) * 4; break; }
                float a = Float.parseFloat(b[4]) * MathUtils.degreesToRadians, d = Float.parseFloat(b[2]), h = Float.parseFloat(b[3]); fy = Math.max(0, w.city.boden(fx, fz)); w.camera.overrideLook.set(fx, fy + 12, fz); w.camera.overridePos.set(fx + MathUtils.sin(a) * d, fy + h, fz + MathUtils.cos(a) * d); w.camera.overrideFov = b.length > 5 ? Float.parseFloat(b[5]) : 24; w.camera.override = true; System.out.println("[FERNBLICK] " + b[1] + " " + fx + " " + fz); }
            case "stil" -> { var hs = ch.blockcity.home.HomeSystem.get(w); for (int i = 0; i < hs.homes.length; i++) if (hs.homes[i].id.equals(b[1])) hs.debugStil(i, Integer.parseInt(b[2])); }
            case "art" -> { for (var t : w.city.tueren.alle) if (t.stock == 0 && t.haus != null && t.vorlage != null && t.vorlage.name().equals(b[1])) { float weit = Float.parseFloat(b[2]), sx = Float.parseFloat(b[3]), ax = t.x - t.nx * weit + t.tx * sx, az = t.z - t.nz * weit + t.tz * sx, y = w.groundHeight(ax, az, 9); w.player.pos.set(ax - t.nx * 4, y, az - t.nz * 4); w.camera.overridePos.set(ax, y + 1.6f, az); w.camera.overrideLook.set(t.x + t.tx * sx * 1.1f, y + 1.5f, t.z + t.tz * sx * 1.1f); w.camera.overrideFov = 60; w.camera.override = true; System.out.println("[ART] " + b[1] + " " + t.x + " " + t.z); break; } }
            case "fensterzu" -> ch.blockcity.economy.MenuUi.close();
            case "geheim" -> System.out.println(ch.blockcity.world.Geheim.get(w).debug(b[1], Integer.parseInt(b[2])));
            case "adresse" -> System.out.println(ch.blockcity.world.Adressen.get(w).debug(b[1]));
            case "kran" -> System.out.println(ch.blockcity.verkehr.Hafenkran.get(w).debug(b[1]));
            case "lose" -> System.out.println(ch.blockcity.world.LoseSachen.get(w).debug(b[1]));
            case "leiter" -> System.out.println(ch.blockcity.innen.Leitern.get(w).debug(b[1]));
            case "schnee" -> ch.blockcity.world.Winter.vorgabe = Integer.parseInt(b[1]);
            case "ebenen" -> System.out.println(ch.blockcity.render.CityRenderer.letzter.ebenen(Float.parseFloat(b[1])));
            case "sitzen" -> { ch.blockcity.npc.Pedestrian best = null; float bd = 1e9f; for (var np : w.npcs) if (np instanceof ch.blockcity.npc.Pedestrian pe && pe.state == ch.blockcity.npc.Pedestrian.State.SIT && !pe.standWait) { float dd = pe.pos.dst2(w.player.pos); if (dd < bd) { bd = dd; best = pe; } } System.out.println("[SITZEN] " + (best == null ? "niemand" : best.pos + " boden " + w.city.boden(best.pos.x, best.pos.z))); if (best != null) { w.player.pos.set(best.pos.x + com.badlogic.gdx.math.MathUtils.sin(best.yaw + .7f) * 3, best.pos.y, best.pos.z + com.badlogic.gdx.math.MathUtils.cos(best.yaw + .7f) * 3); w.player.yaw = w.camera.yaw = com.badlogic.gdx.math.MathUtils.atan2(best.pos.x - w.player.pos.x, best.pos.z - w.player.pos.z); w.player.yaw += 1.2f; w.camera.yaw += .25f; w.camera.snapTo(w); } }
            case "luft" -> System.out.println(ch.blockcity.spass.Luft.get(w).debug(rest(b)));
            case "abriss" -> System.out.println(ch.blockcity.spass.Abriss.get(w).debug(rest(b)));
            case "versteck" -> System.out.println(ch.blockcity.spass.Versteckis.get(w).debug(rest(b)));
            case "film" -> System.out.println(ch.blockcity.spass.Wiederholung.get().debug(b[1]));
            case "schatz" -> System.out.println(ch.blockcity.spass.Schatzkarten.get(w).debug(b[1]));
            case "foto" -> { if (b[1].equals("auf")) ch.blockcity.GameScreen.current.foto.oeffnen(); else if (b[1].equals("zu")) ch.blockcity.GameScreen.current.foto.schliessen(); else if (b[1].equals("knips")) ch.blockcity.GameScreen.current.foto.knipsen(); else System.out.println(ch.blockcity.spass.Fotojagd.get(w).debug(b[1])); }
            case "leihen" -> { var kr = ch.blockcity.economy.Markt.get(w); int kn = Integer.parseInt(b[1]); System.out.println("[LEIHEN] " + kn + " " + kr.aufnehmen(kn) + " kredit " + kr.kredit + " limite " + kr.kreditLimite() + " geld " + w.money); }
            case "effekte" -> { ch.blockcity.ui.Settings.effekte = b[1].equals("an"); }
            case "messen" -> { if (b[1].equals("an")) { ch.blockcity.render.CityRenderer.letzter.messwerte(); ch.blockcity.render.CityRenderer.messung = true; } else System.out.println(ch.blockcity.render.CityRenderer.letzter.messwerte()); }
            case "stuecke" -> System.out.println(ch.blockcity.render.CityRenderer.letzter.alleBauen());
            case "punkte" -> System.out.println("[PUNKTE] " + ch.blockcity.render.CityRenderer.statVerts + " in " + ch.blockcity.render.CityRenderer.statLive + " fps " + com.badlogic.gdx.Gdx.graphics.getFramesPerSecond());
            case "tempo" -> w.player.vehicle.speed = Float.parseFloat(b[1]);
            case "aufdach" -> { float x = Float.parseFloat(b[1]), z = Float.parseFloat(b[2]); var v = w.player.vehicle; v.pos.set(x, w.city.oben(x, z, 1e6f), z); v.yaw = Float.parseFloat(b[3]); v.speed = 0; w.player.pos.set(v.pos); w.camera.yaw = v.yaw; w.camera.snapTo(w); System.out.println("[AUTO] Dach " + v.pos); }
            case "hoch" -> { w.player.pos.y += Float.parseFloat(b[1]); }
            case "ziele" -> { // eine Reihe Autos und Banditen vor mir
                float sx = MathUtils.sin(w.camera.yaw), cz = MathUtils.cos(w.camera.yaw); float d = Float.parseFloat(b[1]);
                for (int i = -2; i <= 2; i++) { var g = new ch.blockcity.activities.Gangster(); g.initModel(w, com.badlogic.gdx.graphics.Color.RED, com.badlogic.gdx.graphics.Color.BLACK, null); g.pos.set(w.player.pos.x + sx * d + cz * i * 4, 0, w.player.pos.z + cz * d - sx * i * 4); g.pos.y = w.groundHeight(g.pos.x, g.pos.z, 9); w.npcs.add(g); probe.add(g); }
            }
            case "stand" -> { int tot = 0; float nah = 1e9f; for (var g : probe) { if (g.dead) tot++; } int autos = 0, leute = 0; for (var v : w.vehicles) if (v.exploded || v.dead) autos++; for (var c : w.npcs) if (c.dead) leute++; System.out.printf("[STAND] Banditen tot %d/%d, Autos kaputt %d, Leute tot %d, Sterne %d, ich y=%.1f hp=%.0f liegt=%.1f heli=%b pause=%.0f%n", tot, probe.size, autos, leute, w.wantedLevel, w.player.pos.y, w.player.health, w.player.knockdownTimer, w.system(ch.blockcity.police.PoliceSystem.class).heli != null, w.system(ch.blockcity.police.PoliceSystem.class).heliPause); }
            case "leer" -> { for (var g : probe) g.removed = true; probe.clear(); }
            case "spritz" -> { var hs = ch.blockcity.home.HomeSystem.get(w); ch.blockcity.economy.TuningShop.get(w).openPaint((ch.blockcity.entity.Car) w.player.vehicle, 100); var it = ch.blockcity.economy.MenuUi.current().items.get(3); it.action.run(null); }
            case "heim" -> { var hs = ch.blockcity.home.HomeSystem.get(w); for (var h : hs.homes) if (h.id.equals(b[1])) { h.owned = true; hs.debugParken(h); } }
            case "geh" -> { float d = Float.parseFloat(b[2]); w.player.pos.add(Float.parseFloat(b[1]), 0, d); }
            case "menu" -> { var m = ch.blockcity.economy.MenuUi.current(); if (m == null) System.out.println("[MENU] keins"); else { StringBuilder l = new StringBuilder("[MENU] " + m.title + ":"); for (var it : m.items) l.append(" [").append(it.label).append(it.enabled ? "]" : " x]"); System.out.println(l); if (b.length > 1) for (var it : m.items) if (it.label.startsWith(b[1])) { it.action.run(m); break; } } }
            case "wagen" -> { var v = w.player.vehicle; System.out.printf("[WAGEN] %s %.0f km/h leben %.0f/%.0f pos %.0f,%.0f,%.0f geld %d%n", v == null ? "-" : v.displayName, v == null ? 0 : v.speed * 3.6f, v == null ? 0 : v.health, v == null ? 0 : v.maxHealth, w.player.pos.x, w.player.pos.y, w.player.pos.z, w.money); if (b.length > 1 && v != null) v.damage(Float.parseFloat(b[1]), null); }
            case "batzen" -> { var bz = ch.blockcity.economy.Batzen.get(w); System.out.println("[BATZEN] " + b[1] + " " + (b[1].equals("senden") ? bz.senden(n.leute.first(), Integer.parseInt(b[2]), 1) : bz.anfordern(n.leute.first(), Integer.parseInt(b[2]), 2)) + " geld=" + w.money); }
            case "appknopf" -> { float[] xy = new float[2]; boolean da = ch.blockcity.activities.PhoneHud.debugKnopf(Integer.parseInt(b[1]), xy); int y = com.badlogic.gdx.Gdx.graphics.getHeight() - (int) xy[1]; System.out.println("[KNOPF] " + b[1] + " " + da + " geld=" + w.money); if (da) { var tc = ch.blockcity.GameScreen.current.touch; tc.touchDown((int) xy[0], y, 6, 0); tc.touchUp((int) xy[0], y, 6, 0); } }
            case "jet" -> { var a = ch.blockcity.aircraft.Airplane.create(w, ch.blockcity.aircraft.Airplane.F35, w.player.pos.x, w.player.pos.z, w.player.yaw); if (b.length > 1) { a.pos.y += Float.parseFloat(b[1]); a.speed = 120; a.throttle = .7f; a.grounded = false; } w.player.enterVehicle(w, a); w.camera.snapTo(w); auto = a; }
            case "jetkauf" -> ch.blockcity.economy.EconomySystem.get(w).debugJet();
            case "heimat" -> { var o = ch.blockcity.world.Heimat.get(w).ort(); if (o == null) { System.out.println("[HEIMAT] kein Platz"); return; } w.player.pos.set(o.x + Float.parseFloat(b[1]), o.y + .4f, o.z + Float.parseFloat(b[2])); w.player.yaw = 0; w.camera.yaw = 0; w.camera.override = false; if (b.length > 3) { w.camera.override = true; w.camera.overridePos.set(o.x + Float.parseFloat(b[3]), o.y + Float.parseFloat(b[4]), o.z + Float.parseFloat(b[5])); w.camera.overrideLook.set(o.x + Float.parseFloat(b[6]), o.y + 1, o.z + Float.parseFloat(b[7])); w.camera.overrideFov = 60; if (b.length > 8) w.camera.overrideLook.y += Float.parseFloat(b[8]); } w.camera.snapTo(w); }
            case "uhrzeit" -> w.dayTime = Float.parseFloat(b[1]);
            case "treffen" -> ch.blockcity.world.Heimat.get(w).debugTreffen();
            case "wer" -> ch.blockcity.GameScreen.current.wer.schliessen();
            case "rampe" -> { var st = ch.blockcity.activities.Activities.get(w).stunts; int i = st.count - 1; float x = st.rx[i], z = st.rz[i], y = st.ryaw[i]; System.out.printf("[RAMPE] %d bei %.0f/%.0f, %.0f m weg%n", st.count, x, z, (float) Math.hypot(x - w.player.pos.x, z - w.player.pos.z)); if (b.length > 1 && w.player.vehicle instanceof ch.blockcity.entity.Car c) { float d = Float.parseFloat(b[1]); c.pos.set(x - MathUtils.sin(y) * d, 0, z - MathUtils.cos(y) * d); c.pos.y = w.groundHeight(c.pos.x, c.pos.z, 1); c.yaw = w.camera.yaw = y; c.speed = 21; w.player.pos.set(c.pos); } }
            case "knapp" -> { // knapp am nächsten fahrenden Auto vorbei
                Vehicle z = null; float bd = 1e9f; for (Vehicle v : w.vehicles) if (v instanceof ch.blockcity.entity.Car c && v != w.player.vehicle && !v.removed && !v.display && Math.abs(c.speed) > 3) { float d = v.pos.dst2(w.player.pos); if (d < bd) { bd = d; z = v; } }
                if (z != null && w.player.vehicle instanceof ch.blockcity.entity.Car c) { ch.blockcity.entity.Car a = (ch.blockcity.entity.Car) z; float q = (c.width + a.width) / 2 + Float.parseFloat(b[1]), fx = a.forwardX(), fz = a.forwardZ(); c.pos.set(a.pos.x - fx * 9 + fz * q, a.pos.y, a.pos.z - fz * 9 - fx * q); c.yaw = w.camera.yaw = a.yaw; c.speed = 30; w.player.pos.set(c.pos); } }
            case "schwung" -> ch.blockcity.spass.Schwung.plus(w, b[1], Float.parseFloat(b[2]));
            case "gas" -> w.player.vehicle.speed = Float.parseFloat(b[1]);
            case "sprache" -> ch.blockcity.ui.Sprache.setze(b[1].equals("en") ? 1 : 0);
            case "sichern" -> ch.blockcity.economy.SaveSystem.get(w).save();
            case "bestand" -> { var es = ch.blockcity.economy.EconomySystem.get(w); StringBuilder l = new StringBuilder("[BESTAND] geld=" + w.money + " jet=" + es.hatFlugzeug(5) + " "); for (var h : ch.blockcity.home.HomeSystem.get(w).homes) if (h.owned) { l.append(h.id).append(":"); for (int k = 0; k < h.count; k++) l.append(h.gType[k]).append(h.gHeiss[k] ? "(gestohlen) " : " "); } System.out.println(l); ch.blockcity.world.Heimat.get(w).debugTreffen(); }
            case "ausfahrt" -> { for (float r : new float[]{1.1f, 1.6f}) System.out.println("[AUSFAHRT] zu: " + ch.blockcity.home.HomeSystem.get(w).debugAusfahrt(w, r)); }
            case "kacheln" -> { int x0 = Integer.parseInt(b[1]), z0 = Integer.parseInt(b[2]), x1 = Integer.parseInt(b[3]), z1 = Integer.parseInt(b[4]);
                for (int z = z0; z <= z1; z++) { StringBuilder l = new StringBuilder("[KACHEL] " + z + " "); for (int x = x0; x <= x1; x++) { float px = (x + .5f) * 8, pz = (z + .5f) * 8; l.append((char) ('A' + w.city.tile(x, z))); com.badlogic.gdx.math.Vector3 q = new com.badlogic.gdx.math.Vector3(px, w.groundHeight(px, pz, 40), pz); l.append(w.city.resolveCircle(q, 1.1f, null) ? '#' : '.'); l.append(String.format("%02.0f ", w.city.boden(px, pz))); } System.out.println(l); } }
            case "ein" -> { Vehicle best = null; for (Vehicle v : w.vehicles) if (!v.display && !v.removed && Math.abs(v.pos.y - w.player.pos.y) < 2 && (best == null || v.pos.dst2(w.player.pos) < best.pos.dst2(w.player.pos))) best = v; w.player.enterVehicle(w, best); }
            case "bilanz" -> geldprobe(w);
            case "alleinstellen" -> { // jedes Fahrzeug vom Handy aus einstellen und wieder holen
                var hs = ch.blockcity.home.HomeSystem.get(w); var es = ch.blockcity.economy.EconomySystem.get(w); for (var h : hs.homes) h.owned = true; int gut = 0, zahl = 0; float px = w.player.pos.x, pz = w.player.pos.z;
                String[] art = {"compact", "sedan", "wagon", "sports", "supercar", "luxury", "suv", "pickup", "van", "truck", "bus", "taxi", "police", "ambulance", "firetruck", "motorbike", "scooter", "sportbike", "tornado", "gletscher", "armee", "panzer", "traktor", "schlitten", "flink", "kurier", "brise", "grat", "ferien", "keil"};
                for (String a : art) { zahl++; w.wantedLevel = 0; ch.blockcity.entity.Vehicle v;
                    if (a.equals("tornado")) a = ch.blockcity.vehicles.VehicleType.SUPER;
                    v = ch.blockcity.vehicles.VehicleFactory.create(w, a, px, pz, 0);
                    w.player.enterVehicle(w, v); w.wantedLevel = 0; String nein = hs.einstellen(hs.einstellbar()); boolean ok = nein == null && v.removed && w.player.vehicle == null; String holen = "-";
                    if (ok) { ok = false; for (var h : hs.homes) for (int i = 0; i < h.count; i++) if (a.equals(h.gType[i])) { var c = hs.deliver(h, i); if (c == null || c.police) continue; holen = "geholt, Wert " + hs.sellValue(h, i); w.player.enterVehicle(w, c); w.player.exitVehicle(w); hs.returnToGarage(h, i); ok = h.gLive[i] == null && w.wantedLevel == 0; } }
                    if (ok) gut++; w.player.vehicle = null; w.player.pos.set(px, w.groundHeight(px, pz, 1), pz); System.out.println("[EIN] " + a + " " + (ok ? "ok" : "FEHLER") + " " + nein + " / " + holen); }
                System.out.println("[EIN] fertig " + gut + "/" + zahl); }
            case "garage" -> { StringBuilder l = new StringBuilder("[GARAGE] "); for (var h : ch.blockcity.home.HomeSystem.get(w).homes) if (h.count > 0) { int raus = 0; for (int k = 0; k < h.count; k++) if (h.gLive[k] != null) raus++; l.append(h.id).append(' ').append(h.count).append('/').append(h.cap).append(" unterwegs ").append(raus).append("; "); } System.out.printf("%s y=%.1f%n", l, w.player.pos.y); }
            case "nimm" -> { Vehicle best = null; float bd = 1e9f; for (Vehicle v : w.vehicles) if (v instanceof ch.blockcity.netz.FremdAuto && !v.display) { float d = v.pos.dst2(w.player.pos); if (d < bd) { bd = d; best = v; } } System.out.println("[NETZ] nehme " + best); if (best != null) w.player.enterVehicle(w, best); }
            case "mitfahren" -> { for (Vehicle v : w.vehicles) if (v instanceof ch.blockcity.netz.Geist) { w.player.enterVehicle(w, v); break; } }
            case "sterne" -> { w.wantedLevel = Integer.parseInt(b[1]); w.reportCrime("murder", w.player.pos, 3); w.wantedLevel = Integer.parseInt(b[1]); }
            case "waffe" -> WeaponSystem.get(w).giveWeapon(b[1], 500);
            case "halten" -> halten = b.length > 1 ? b[1] : "";
            case "auftrag" -> {
                switch (b[1]) {
                    case "story" -> { var s = ch.blockcity.story.StorySystem.get(w); s.starte(s.naechste(), true); }
                    case "taxi" -> ms.begin(ch.blockcity.missions.Jobs.taxi());
                    case "dienst" -> ch.blockcity.missions.Berufe.starte(w, Integer.parseInt(b[2]));
                    default -> ms.begin(new ch.blockcity.missions.AppJob(ch.blockcity.missions.MissionGen.make(w, 77, 3, Integer.parseInt(b[1]))));
                }
            }
            case "ziel" -> { if (ms.active != null && ms.active.hasTarget) { w.player.pos.set(ms.active.target); w.player.pos.y = w.groundHeight(w.player.pos.x, w.player.pos.z, 9); if (w.player.vehicle != null) { w.player.vehicle.pos.set(w.player.pos); } } }
            case "fertig" -> { if (ms.active != null) ms.active.state = ch.blockcity.missions.Mission.State.SUCCESS; }
            case "abbruch" -> ms.cancelActive();
            case "mitmachen" -> { var a = n.truppe.angebote.size > 0 ? n.truppe.angebote.first() : null; System.out.println("[NETZ] Angebot " + (a == null ? "keins" : a.art + " " + a.name) + " -> " + (a != null && n.truppe.mitmachen(a))); }
            case "zombies" -> mg.debugZombieStart();
            case "rennen" -> mg.debugRaceStart();
            case "spiel" -> mg.mitspielen(b[1], w.player.pos.x, w.player.pos.z);
            case "einladen" -> n.truppe.einladen(b[1]);
            case "route" -> { var g = ch.blockcity.nav.Navigator.get(w); g.setWaypoint(Float.parseFloat(b[1]), Float.parseFloat(b[2]), "Probe"); g.refresh(w); }
            case "routeweg" -> ch.blockcity.nav.Navigator.get(w).clearTarget(w);
            case "teilen" -> n.truppe.teilen(true);
            case "zeigen" -> n.truppe.zeigen(Float.parseFloat(b[1]), Float.parseFloat(b[2]));
            case "folgen" -> n.truppe.folgen(n.leute.first());
            case "karte" -> ms.hud.showBigMap = !ms.hud.showBigMap;
            case "app" -> ch.blockcity.activities.PhoneHud.debugOeffne(b[1]);
            case "zu" -> ch.blockcity.activities.PhoneHud.debugClose();
            case "wetter" -> ch.blockcity.weather.WeatherSystem.get(w).force(Integer.parseInt(b[1]));
            case "cheat" -> ch.blockcity.activities.PhoneHud.debugCode(b[1]);
            case "treff" -> { for (var a : w.npcs) if (a instanceof ch.blockcity.netz.Fremd && !a.dead && a.pos.dst(w.player.pos) < 60) { System.out.println("[NETZ] schlage " + a.getClass().getSimpleName()); a.damage(500, w.player); break; } }
            case "liste" -> {
                // Alle Figuren und Autos in der Nähe mit Besitzer und Nummer, zum Vergleichen der beiden Geräte
                StringBuilder l = new StringBuilder();
                for (var a : w.npcs) if (a.netzNr != 0 || a instanceof ch.blockcity.netz.Fremd) l.append(kennung(a, n));
                for (var a : w.vehicles) if (a.netzNr != 0 || a instanceof ch.blockcity.netz.Fremd) l.append(kennung(a, n));
                System.out.println("[LISTE]" + l);
            }
            case "tueren" -> { if (b.length > 1) { StringBuilder l = new StringBuilder(); for (var d : w.city.tueren.alle) l.append(d.nr).append(' ').append(Math.round(d.x * 10)).append(' ').append(Math.round(d.z * 10)).append(' ').append(d.vorlage).append('\n'); com.badlogic.gdx.Gdx.files.absolute(b[1]).writeString(l.toString(), false); } long h = 7; for (var d : w.city.tueren.alle) h = h * 31 + d.nr * 17L + Math.round(d.x * 10) * 7L + Math.round(d.z * 10) + d.vorlage.ordinal(); System.out.println("[TUEREN] " + w.city.tueren.alle.size + " " + h); }
            case "museum", "garten" -> { var a = ch.blockcity.world.Ausstellung.get(w); var o = b[0].equals("museum") ? a.museum() : a.garten(); w.player.pos.set(o.x + Float.parseFloat(b[1]), o.y + (b.length > 4 ? Float.parseFloat(b[4]) : 0), o.z + Float.parseFloat(b[2])); w.player.yaw = w.camera.yaw = Float.parseFloat(b[3]); w.camera.snapTo(w); }
            // Wahrzeichen ansehen: Nummer, Abstand, Höhe, seitlich
            case "wahr" -> { com.badlogic.gdx.math.Vector3 a = new com.badlogic.gdx.math.Vector3(), z = new com.badlogic.gdx.math.Vector3(); ch.blockcity.world.Landmarks.get(w).debugBlick(Integer.parseInt(b[1]), Float.parseFloat(b[2]), Float.parseFloat(b[3]), b.length > 4 ? Float.parseFloat(b[4]) : 0, a, z); w.camera.overridePos.set(a); w.camera.overrideLook.set(z); w.camera.overrideFov = 60; w.camera.override = true; w.player.pos.set(a.x, w.groundHeight(a.x, a.z, 50), a.z); }
            case "klub" -> { com.badlogic.gdx.math.Vector3 o = ch.blockcity.world.Adressen.get(w).ort(Integer.parseInt(b[1])); w.player.pos.set(o.x + Float.parseFloat(b[2]), o.y, o.z + Float.parseFloat(b[3])); w.camera.overridePos.set(w.player.pos.x, o.y + 2, w.player.pos.z); w.camera.overrideLook.set(o.x, o.y + 1.6f, o.z); w.player.pos.z += 20; w.camera.overrideFov = 60; w.camera.override = true; }
            // Einsteigen in alles, was nicht auf der Strasse fährt: prop, stunt, jet, f35, heli, heligross, boot0 bis boot3
            case "gefaehrt" -> { if (w.player.vehicle != null) { var alt = w.player.vehicle; w.player.exitVehicle(w); alt.removed = true; } float gx = Float.parseFloat(b[2]), gz = Float.parseFloat(b[3]), gy = Float.parseFloat(b[4]), ga = Float.parseFloat(b[5]); w.player.pos.set(gx, 2, gz); ch.blockcity.entity.Vehicle g = b[1].startsWith("heli") ? ch.blockcity.aircraft.Helicopter.create(w, b[1].equals("heligross"), gx, gy, gz, ga) : b[1].startsWith("boot") ? ch.blockcity.boats.Boat.create(w, b[1].charAt(4) - '0', gx, gz, ga) : ch.blockcity.aircraft.Airplane.create(w, b[1].equals("prop") ? ch.blockcity.aircraft.Airplane.PROP : b[1].equals("stunt") ? ch.blockcity.aircraft.Airplane.STUNT : b[1].equals("jet") ? ch.blockcity.aircraft.Airplane.JET : ch.blockcity.aircraft.Airplane.F35, gx, gz, ga);
                if (g instanceof ch.blockcity.aircraft.Airplane q) { q.pos.y = gy; q.grounded = false; q.speed = 60; q.throttle = .7f; q.engineOn = true; } w.player.enterVehicle(w, g); }
            case "halte" -> { var ws = ch.blockcity.combat.WeaponSystem.get(w); ws.giveWeapon(Integer.parseInt(b[1]), 90); ws.current = Integer.parseInt(b[1]); if (w.player.vehicle != null) w.player.exitVehicle(w); }
            // Schaufenster ansehen: alt oder neu, Nummer, Abstand
            case "laden" -> { int nr = Integer.parseInt(b[2]); float weit = Float.parseFloat(b[3]); for (var t : w.city.tueren.alle) { if (t.stock > 0 || t.haus == null) continue; boolean alt = ch.blockcity.city.Bauplan.altstadt(t.haus); if (alt != b[1].equals("alt") || alt && t.nz <= 0 || !alt && !ch.blockcity.render.CityRenderer.markise(w.city, t) || nr-- > 0) continue;
                float sx = b.length > 4 ? Float.parseFloat(b[4]) : 0, ax = t.x - t.nx * weit + t.tx * sx, az = t.z - t.nz * weit + t.tz * sx, y = w.groundHeight(ax, az, 9); w.player.pos.set(ax - t.nx * 3, y, az - t.nz * 3); w.camera.overridePos.set(ax, y + 1.7f, az); w.camera.overrideLook.set(t.x + t.tx * (sx * .3f + 5), y + 1.7f, t.z + t.tz * (sx * .3f + 5)); w.camera.overrideFov = 65; w.camera.override = true; System.out.println("[LADEN] " + t.x + " " + t.z + " " + t.vorlage); break; } }
            case "blick" -> { w.camera.overridePos.set(w.player.pos.x + Float.parseFloat(b[1]), w.player.pos.y + Float.parseFloat(b[2]), w.player.pos.z + Float.parseFloat(b[3])); w.camera.overrideLook.set(w.player.pos.x, w.player.pos.y + 1, w.player.pos.z); w.camera.override = true; }
            case "druecken" -> { mg.debugMain = Float.parseFloat(b[1]); }
            case "fertigspiel" -> mg.debugRaceFinish();
            case "tiere" -> { StringBuilder l = new StringBuilder(); for (var h : ch.blockcity.npc.Tiere.get(w).herden) if (h.tiere != null) for (var q : h.tiere) l.append(String.format(java.util.Locale.ROOT, " %.1f:%.1f", q.x, q.z)); System.out.println("[TIERE]" + l); }
            case "herde" -> { var h = ch.blockcity.npc.Tiere.get(w).herden.get(Integer.parseInt(b[1])); w.player.pos.set(h.x + Float.parseFloat(b[2]), w.city.boden(h.x + Float.parseFloat(b[2]), h.z), h.z); w.camera.snapTo(w); }
            case "wahl" -> ch.blockcity.activities.PhoneHud.debugCode(b[1]);
            case "geld" -> { w.money = Integer.parseInt(b[1]); }
            case "stirb" -> { ch.blockcity.activities.Cheats.god = false; w.player.health = 1; w.player.damage(5000, null); }
            case "insel" -> { com.badlogic.gdx.math.Vector3 o = new com.badlogic.gdx.math.Vector3(); ch.blockcity.minigames.Minigames.get(w).inselStart(o); ch.blockcity.vehicles.VehicleFactory.create(w, b.length > 1 ? b[1] : "sports", o.x, o.z, MathUtils.HALF_PI); w.player.pos.set(o); w.player.enterVehicle(w, w.vehicles.peek()); }
            case "haus" -> ch.blockcity.home.HomeSystem.get(w).debugHaus(w, b[1], b.length > 2 ? b[2] : "frei", b.length > 3 ? Integer.parseInt(b[3]) : 0);
            case "anzug" -> { ch.blockcity.world.Falke.besitzt = true; ch.blockcity.world.Falke.umziehen(w); }
            case "kauf" -> { var g = ch.blockcity.economy.Grundbuch.get(w); int k = Integer.parseInt(b[1]); for (var o : g.alle()) if (k > 0 && !g.mein(o) && g.kaufen(o)) k--; System.out.println("[GRUND] alle=" + g.alle().size + " mein=" + g.anzahl() + " strassen=" + g.strassen() + " proMinute=" + g.proMinute() + " vermoegen=" + g.vermoegen()); }
            case "zoo" -> { var p = w.system(ch.blockcity.world.Tierpark.class); int a = Integer.parseInt(b[1]); var o = p.davor(a); var t0 = p.testOrt(a); float d = Float.parseFloat(b[2]), h = Float.parseFloat(b[3]); w.player.pos.set(o.x, t0.y, o.z); w.camera.overridePos.set(t0.x + d * .75f, t0.y + h, t0.z + d * .75f); w.camera.overrideLook.set(t0.x, t0.y + h * .5f, t0.z); w.camera.override = true; ch.blockcity.GameScreen.current.hud.hideHud = true; }
            case "tierblick" -> { var o = ch.blockcity.tier.Haustier.get(w).testOrt(); float d = Float.parseFloat(b[1]), a = Float.parseFloat(b[2]) * MathUtils.degreesToRadians; if (o != null) { w.camera.overridePos.set(o.x + d * MathUtils.sin(a), o.y + d * .45f, o.z + d * MathUtils.cos(a)); w.camera.overrideLook.set(o.x, o.y + .4f, o.z); w.camera.override = true; ch.blockcity.GameScreen.current.hud.hideHud = true; } }
            case "zugmodell" -> { Modellschau.zug(w, Integer.parseInt(b[1]), Float.parseFloat(b[2]), Float.parseFloat(b[3]), Float.parseFloat(b[4])); }
            case "kartendump" -> { try { java.nio.file.Files.write(java.nio.file.Path.of("/tmp/tiles.bin"), w.city.tiles); StringBuilder q = new StringBuilder(); for (var h : w.city.buildings) if (h != null) q.append(h.x0 + "," + h.z0 + "," + h.x1 + "," + h.z1 + "," + h.height + "," + h.name + "," + h.weg + "\n"); for (var h : w.city.plaetze.alle) q.append("P," + h.x + "," + h.z + "," + h.yaw + "," + h.b + "," + h.t + "," + h.was + "\n"); java.nio.file.Files.writeString(java.nio.file.Path.of("/tmp/bauten.txt"), q); java.nio.ByteBuffer hb = java.nio.ByteBuffer.allocate(896 * 896 * 4); for (int j = 0; j < 896; j++) for (int i = 0; i < 896; i++) hb.putFloat(w.city.boden(i * 8 + 4, j * 8 + 4)); java.nio.file.Files.write(java.nio.file.Path.of("/tmp/hoehe.bin"), hb.array()); System.out.println("[DUMP] ok"); } catch (Exception e) { e.printStackTrace(); } }
            case "blick2" -> { w.camera.yaw = Float.parseFloat(b[1]) * MathUtils.degreesToRadians; w.camera.pitch = Float.parseFloat(b[2]); }
            case "druck" -> { halten = halten + b[1]; }
            case "zahle" -> { var g = ch.blockcity.economy.Grundbuch.get(w); var o = g.finde(b[2]) != null ? g.finde(b[2]) : g.alle().get(Integer.parseInt(b[2])); w.player.pos.set(o.ort.pos.x, w.groundHeight(o.ort.pos.x, o.ort.pos.z, 3), o.ort.pos.z); System.out.println("[GRUND] zahle bei " + o.name + " Besitzer " + (g.besitzer(o) == null ? "-" : g.besitzer(o).name) + " " + w.spendMoney(Integer.parseInt(b[1]), "Sandwich")); }
            case "bietean" -> { var g = ch.blockcity.economy.Grundbuch.get(w); for (var o : g.alle()) if (g.mein(o)) { g.anbieten(n.leute.first(), o, 777); System.out.println("[GRUND] biete " + o.id); break; } }
            case "schenke" -> System.out.println("[GRUND] schenke " + ch.blockcity.economy.Grundbuch.get(w).schenken(n.leute.first(), Integer.parseInt(b[1])));
            case "nimman" -> { var p = ch.blockcity.economy.MenuUi.current(); System.out.println("[GRUND] Fenster " + (p == null ? "-" : p.title)); if (p != null) p.items.first().action.run(p); }
            case "grund" -> { var g = ch.blockcity.economy.Grundbuch.get(w); System.out.println("[GRUND] mein=" + g.anzahl() + " geld=" + w.money + " anteile=" + g.anteile + " andere=" + (n.leute.size > 0 ? n.leute.first().immobilien + "/" + n.leute.first().vermoegen + "/" + n.leute.first().besitz.size() : "-")); }
            case "kartenbild" -> { // Kacheln, Strassen und Höhen als Bild, Ordner als Argument
                int gr = ch.blockcity.city.CityMap.SIZE; var pm = new com.badlogic.gdx.graphics.Pixmap(gr, gr, com.badlogic.gdx.graphics.Pixmap.Format.RGBA8888);
                for (int z = 0; z < gr; z++) for (int x = 0; x < gr; x++) { int k = w.city.tile(x, z); float ho = w.city.boden(ch.blockcity.city.CityMap.cellCenter(x), ch.blockcity.city.CityMap.cellCenter(z)); pm.drawPixel(x, z, (k * 9 & 255) << 24 | (MathUtils.clamp((int) (ho * 3) + 60, 0, 255) << 16) | (k == ch.blockcity.city.CityMap.WATER ? 255 : k == ch.blockcity.city.CityMap.ROAD || k == ch.blockcity.city.CityMap.BRIDGE ? 128 : 0) << 8 | 255); }
                com.badlogic.gdx.graphics.PixmapIO.writePNG(com.badlogic.gdx.Gdx.files.absolute(b[1] + "/karte.png"), pm);
                StringBuilder l = new StringBuilder(); var r = w.city.roads;
                for (int i = 0; i < r.nodeCount; i++) l.append(i).append(' ').append(ch.blockcity.city.CityMap.cellOf(r.nx[i])).append(' ').append(ch.blockcity.city.CityMap.cellOf(r.nz[i])).append('\n');
                com.badlogic.gdx.Gdx.files.absolute(b[1] + "/knoten.txt").writeString(l.toString(), false);
                l.setLength(0); for (var p : w.city.pois) l.append(p.type).append('|').append(p.name).append('|').append(ch.blockcity.city.CityMap.cellOf(p.pos.x)).append('|').append(ch.blockcity.city.CityMap.cellOf(p.pos.z)).append('\n');
                com.badlogic.gdx.Gdx.files.absolute(b[1] + "/orte.txt").writeString(l.toString(), false);
            }
            case "linie" -> ch.blockcity.aircraft.Linienflug.get(w).debugFlug(b[1].equals("hin"));
            case "skybar" -> { var s = ch.blockcity.world.Skybar.get(w); var q = s.platz(Integer.parseInt(b[1])); w.player.pos.set(q); w.player.vel.setZero(); w.camera.snapTo(w); }
            case "skylift" -> ch.blockcity.world.Skybar.get(w).losfahren(b[1].equals("hinauf"));
            case "blickaus" -> w.camera.override = false;
            case "traeger" -> { var tr = ch.blockcity.verkehr.Traeger.get(w); if (b[1].equals("jet")) { var a = tr.jetStellen(); w.player.enterVehicle(w, a); } else if (b[1].equals("kat")) w.controls.actionPressed = true; else if (b[1].equals("anflug")) { var a = (ch.blockcity.aircraft.Airplane) w.player.vehicle; a.pos.set(tr.X - 170, tr.DECK + a.gearH + 8, tr.Z - 5); a.yaw = (float) Math.PI / 2; a.pitch = -.05f; a.roll = 0; a.speed = 48; a.throttle = 0; } var a = w.player.vehicle; System.out.printf("[TRAEGER] %s pos %.0f,%.1f,%.0f tempo %.0f landungen %d%n", b[1], w.player.pos.x, a == null ? w.player.pos.y : a.pos.y, w.player.pos.z, a == null ? 0 : a.speed, tr.landungen); }
            case "reise" -> System.out.println(ch.blockcity.verkehr.Netzplan.get(w).debug(b[1], b.length > 2 ? Float.parseFloat(b[2]) : 0, b.length > 3 ? Float.parseFloat(b[3]) : 0));
            case "bushalt" -> { var bl = ch.blockcity.verkehr.Bus.get(w).linien.get(Integer.parseInt(b[1]) - 1); var bh = bl.halte.get(Integer.parseInt(b[2]) % bl.halte.size).platz; w.player.pos.set(bh.x, bh.y + .5f, bh.z); w.camera.override = b.length > 3; if (w.camera.override) { w.camera.overrideFov = 60; w.camera.overridePos.set(bh.x + 15, bh.y + 11, bh.z + 17); w.camera.overrideLook.set(bh.x, bh.y + 1, bh.z); } }
            case "busfahrt" -> { var bl = ch.blockcity.verkehr.Bus.get(w).linien.get(Integer.parseInt(b[1]) - 1); bl.kaufen(Integer.parseInt(b[2]), Integer.parseInt(b[3]), false); }
            case "seilbahn" -> { var gs = w.system(ch.blockcity.world.Gipfel.class).seil; var ge = b[1].equals("tal") ? gs.first() : gs.peek(); if (!b[1].equals("wo")) w.player.pos.set(ge.x, w.groundHeight(ge.x, ge.z, ge.y + 1), ge.z); System.out.printf("[SEIL] %.0f,%.0f,%.0f tal %.0f berg %.0f%n", w.player.pos.x, w.player.pos.y, w.player.pos.z, w.player.pos.dst(gs.first()), w.player.pos.dst(gs.peek())); }
            case "oevtest" -> { var np = ch.blockcity.verkehr.Netzplan.get(w); var zz = new java.util.Random(5); int alle = 0, kein = 0, weit2 = 0, fuss = 0; double ns = 0; int[] fahrten = new int[8]; double lauf = 0, dauer = 0; var ps = w.city.pois; for (int i = 0; i < 1500; i++) { var von = i < ps.size ? w.player.pos : ps.get(zz.nextInt(ps.size)).pos; var pz = ps.get(i < ps.size ? i : zz.nextInt(ps.size)); long t0 = System.nanoTime(); var l = np.suche(von, pz.pos, pz.name); ns += System.nanoTime() - t0; alle++; if (l.size == 0) { kein++; if (kein < 40) System.out.println("[OEVT] kein Weg nach " + pz.name + " " + Math.round(pz.pos.x) + "," + Math.round(pz.pos.z) + " von " + Math.round(von.x) + "," + Math.round(von.z)); continue; } int f = 0; double g = 0; for (var e : l) if (e.art == 0) { if (e == l.first() || e == l.peek()) g += e.weit; } else f++; if (f == 0) fuss++; fahrten[Math.min(7, f)]++; lauf += g; dauer += ch.blockcity.verkehr.Netzplan.dauer(l); if (g > 900) { weit2++; if (weit2 < 25) System.out.println("[OEVT] weit " + Math.round(g) + " m nach " + pz.name + " " + Math.round(pz.pos.x) + "," + Math.round(pz.pos.z)); } } System.out.printf("[OEVT] alle %d kein %d fuss %d weit %d fahrten %s laufen %.0f m dauer %.0f s rechnen %.1f ms%n", alle, kein, fuss, weit2, java.util.Arrays.toString(fahrten), lauf / alle, dauer / alle, ns / alle / 1e6); }
            case "sicht" -> { for (var bl : ch.blockcity.verkehr.Bus.get(w).linien) if (bl.unterwegs()) bl.debugSicht(); if (ch.blockcity.verkehr.Schiffe.get(w).unterwegs()) ch.blockcity.verkehr.Schiffe.get(w).debugSicht(); if (ch.blockcity.verkehr.Bahn.get(w).unterwegs()) ch.blockcity.verkehr.Bahn.get(w).debugSicht(); }
            case "stunde" -> w.dayTime = Float.parseFloat(b[1]);
            case "gruppe" -> { ch.blockcity.missions.Berufe.starteGruppe(w, Integer.parseInt(b[1])); var am = ch.blockcity.missions.MissionSystem.get(w).active; System.out.println("[GRUPPE] " + b[1] + " " + (am == null ? "Minispiel" : am.title + " | " + am.objective)); }
            case "ab" -> { ch.blockcity.missions.MissionSystem.get(w).cancelActive(); }
            case "beruf" -> { ch.blockcity.missions.Berufe.starte(w, Integer.parseInt(b[1])); }
            case "berufp" -> { ch.blockcity.verkehr.Weitdienst.selbst = true; }
            case "berufs" -> { var mq = ch.blockcity.missions.MissionSystem.get(w); System.out.println("[BERUF] " + (mq.active == null ? "fertig " + mq.bannerText : mq.active.objective + " | " + mq.active.info) + " geld " + Math.round(w.money) + " ort " + Math.round(w.player.pos.x) + "," + Math.round(w.player.pos.y) + "," + Math.round(w.player.pos.z)); }
            case "berufziel" -> { var a = ch.blockcity.missions.MissionSystem.get(w).active; if (a != null && a.hasTarget) { var f = w.player.vehicle; if (f == null) { w.player.pos.set(a.target.x, w.groundHeight(a.target.x, a.target.z, 0), a.target.z); for (var q : w.vehicles) if (q.pos.dst(a.target) < 8 && w.player.vehicle == null && !(q instanceof ch.blockcity.entity.Car)) w.player.enterVehicle(w, q); } else { f.pos.set(a.target.x, f instanceof ch.blockcity.boats.Boat ? f.pos.y : w.groundHeight(a.target.x, a.target.z, 0) + 1.5f, a.target.z); f.vel.setZero(); f.speed = 0; } } }
            case "kaufe" -> { var e = ch.blockcity.economy.EconomySystem.get(w); if (b[1].equals("jet")) { for (var q : w.city.pois) if (q.type.equals("plane_shop")) { e.jetKaufen(q); break; } } else if (b[1].equals("wahl")) ch.blockcity.economy.MenuUi.current().select(Integer.parseInt(b[2])); else if (b[1].equals("da")) e.jetHier(ch.blockcity.verkehr.Traeger.X - 22, ch.blockcity.verkehr.Traeger.DECK, ch.blockcity.verkehr.Traeger.Z - 5); else System.out.println("[HOLEN] " + e.flugzeugHolen(5)); System.out.println("[JET] habe " + e.hatFlugzeug(5) + " geld " + Math.round(w.money) + " steht " + (e.flugzeug(5) == null ? "nirgends" : e.flugzeug(5).pos)); }
            case "lotse" -> { if (w.player.vehicle instanceof ch.blockcity.aircraft.Airplane a) { if (b.length > 1) a.landenLassen(w); System.out.printf("[LOTSE] pos %.0f,%.1f,%.0f v %.0f gas %.2f lotse %d boden %b%n", a.pos.x, a.pos.y, a.pos.z, a.speed, a.throttle, a.lotse, a.grounded); } else System.out.println("[LOTSE] kein Flugzeug, tot=" + w.player.dead); }
            case "knast" -> System.out.println(ch.blockcity.knast.Gefaengnis.get(w).debug(b[1]));
            case "rp" -> System.out.println(ch.blockcity.netz.Raeuber.get(w).debug(b[1]));
            case "tier" -> { ch.blockcity.tier.Haustier.get(w).waehle(Integer.parseInt(b[1])); }
            case "geste" -> { ch.blockcity.tier.Gesten.los(w.player, Integer.parseInt(b[1])); if (ch.blockcity.netz.Netz.zusammen()) n.sende("GE|" + b[1]); }
            case "autoweh" -> { if (w.player.vehicle != null) w.player.vehicle.damage(Float.parseFloat(b[1]), null); }
            case "mpschlag" -> { for (var m : n.leute) if (m.geist != null) m.geist.damage(Float.parseFloat(b[1]), w.player); }
            case "sterben" -> w.player.damage(9999, null);
            case "plauder" -> n.mehr.sage(b[1]);
            case "daneben" -> { for (var m : n.leute) { if (w.player.vehicle != null) w.player.exitVehicle(w); w.player.pos.set(m.pos).add(2, 0, 0); } }
            case "lagebericht" -> { for (var m : n.leute) System.out.println("[STAND] " + m.name + " leben " + m.health + " tot " + m.dead + " auto " + m.autoLeben + " merker " + m.autoMerker + " ping " + m.ping); System.out.println("[STAND] ich leben " + w.player.health + " tot " + w.player.dead + " auto " + (w.player.vehicle == null ? -1 : w.player.vehicle.health / w.player.vehicle.maxHealth)); }
            case "akt" -> w.controls.actionPressed = true;
            case "taxi" -> { var tx = ch.blockcity.verkehr.Taxi.get(w); if (b[1].equals("ziel")) { ch.blockcity.nav.Navigator.get(w).setWaypoint(Float.parseFloat(b[2]), Float.parseFloat(b[3]), "Testziel"); } else if (b[1].equals("log") || b[1].equals("ein") || b[1].equals("an")) System.out.println(tx.debug(b[1])); else System.out.println("[TAXI] " + tx.nach(new com.badlogic.gdx.math.Vector3(Float.parseFloat(b[1]), 0, Float.parseFloat(b[2])), "Test") + " wartet " + tx.wartet); }
            case "metro" -> System.out.println(ch.blockcity.verkehr.Metro.get(w).debug(b[1], b.length > 2 ? Float.parseFloat(b[2]) : 0));
            case "augezu" -> { w.camera.override = false; w.camera.snapTo(w); }
            case "firmaort" -> { var fi = ch.blockcity.firma.Firma.get(w); var o = ch.blockcity.firma.Campus.get(w).ort(fi.platz); System.out.println("[FIRMA] da=" + fi.da + " platz " + fi.platz + " ort " + o); float a = Float.parseFloat(b[1]), c2 = Float.parseFloat(b[2]), d = Float.parseFloat(b[3]); w.camera.overridePos.set(o.x + a, o.y + c2, o.z + d); w.camera.overrideLook.set(o.x + Float.parseFloat(b[4]), o.y + 1.6f, o.z + Float.parseFloat(b[5])); w.camera.overrideFov = 62; w.camera.override = true; w.player.pos.set(o.x - 3, o.y + .2f, o.z - 4); }
            case "handyzu" -> ch.blockcity.activities.PhoneHud.debugClose();
            case "handy" -> ch.blockcity.activities.PhoneHud.debugStart(Integer.parseInt(b[1]));
            case "fracht" -> { var o = ch.blockcity.verkehr.Schiffe.get(w).frachterOrt(); w.camera.overridePos.set(o.x + Float.parseFloat(b[1]), Float.parseFloat(b[2]), o.z + Float.parseFloat(b[3])); w.camera.overrideLook.set(o.x, 9, o.z); w.camera.overrideFov = 60; w.camera.override = true; w.player.pos.set(o.x + 80, 0, o.z + 60); }
            case "aktiv" -> { var tc = ch.blockcity.GameScreen.current.touch; var k = tc.get(b[1]); System.out.println("[AKTIV] " + b[1] + " " + (k != null && tc.active(k)) + " sichtbar " + (k != null && k.visible)); }
            case "haeuser" -> { var c = w.city; for (int i = 0; i < c.buildings.size; i++) { var g = c.buildings.get(i); if (g.weg) continue; float x0 = g.x0 * 8, z0 = g.z0 * 8, x1 = g.x1 * 8, z1 = g.z1 * 8; int tref = 0, alle = 0; for (float x = x0 + .5f; x < x1; x += 1) for (float z = z0 + .5f; z < z1; z += 1) { alle++; if (c.roads.andereFahrbahn(-1, x, z, -.3f)) tref++; } if (tref > 2) System.out.println("[HAUS] " + i + " " + g.name + " zelle " + g.x0 + "," + g.z0 + " bis " + g.x1 + "," + g.z1 + " kind " + g.kind + " hoch " + g.height + " auf der Strasse " + tref + " von " + alle); } }
            case "schau" -> { // schau,ab: vier Autos nebeneinander, schau,ab,1 von hinten
                var l = new com.badlogic.gdx.utils.Array<ch.blockcity.vehicles.VehicleType>(ch.blockcity.vehicles.VehicleType.all()); for (String s : new String[]{"tornado", "gletscher", "traktor"}) if (!l.contains(ch.blockcity.vehicles.VehicleType.get(s), true)) l.add(ch.blockcity.vehicles.VehicleType.get(s)); int ab = Integer.parseInt(b[1]); boolean hint = b.length > 2; for (var v : w.vehicles) v.removed = true; float x = 3130, z = 640, y = w.city.boden(x, z); w.player.pos.set(x, y, z + 40);
                for (int i = 0; i < 4 && ab + i < l.size; i++) { var c = ch.blockcity.vehicles.VehicleFactory.create(w, l.get(ab + i).id, x - 5.4f + i * 3.6f, z, hint ? 2.6f : -.55f); c.display = c.dienst = true; System.out.println("[SCHAU] " + (ab + i) + " " + l.get(ab + i).id); }
                w.camera.override = true; w.camera.overrideFov = 40; ch.blockcity.GameScreen.current.hud.hideHud = true; w.toasts.clear(); w.camera.overridePos.set(x, y + 4.2f, z + 13.5f); w.camera.overrideLook.set(x, y + .7f, z); }
            case "setz" -> { if (b.length > 3) w.player.pos.set(Float.parseFloat(b[2]), w.city.boden(Float.parseFloat(b[2]), Float.parseFloat(b[3])), Float.parseFloat(b[3])); if (w.player.vehicle != null) { var alt = w.player.vehicle; w.player.exitVehicle(w); alt.removed = true; } auto = ch.blockcity.vehicles.VehicleFactory.create(w, b[1], w.player.pos.x, w.player.pos.z, w.player.yaw); w.player.enterVehicle(w, auto); w.camera.snapTo(w); }
            case "modell", "figur", "hunde", "vieh" -> Modellschau.zeige(w, b);
            case "nah" -> { float x = 3130 + Float.parseFloat(b[1]), z = 640, y = w.city.boden(x, z); float a = Float.parseFloat(b[2]); w.camera.overridePos.set(x + MathUtils.sin(a) * 6.4f, y + 1.9f, z + MathUtils.cos(a) * 6.4f); w.camera.overrideLook.set(x, y + .75f, z); }
            case "radio" -> { if (b[1].equals("weiter")) ch.blockcity.audio.AudioSystem.radioWeiter(1); System.out.printf("[RADIO] %s sender %s da %b stelle %.2f um %d%n", b[1], ch.blockcity.audio.AudioSystem.radioName(), ch.blockcity.audio.AudioSystem.radioDa(), ch.blockcity.audio.AudioSystem.radioStelle(), System.currentTimeMillis() % 1000000); }
            case "umsteigen" -> ch.blockcity.verkehr.Netzplan.get(w).debugUmsteigen();
            case "schub" -> { if (w.player.vehicle instanceof ch.blockcity.aircraft.Airplane a) { if (b.length > 1) a.throttle = Float.parseFloat(b[1]); System.out.printf("[SCHUB] gas %.2f v %.0f hoch %.0f boden %b tot %b%n", a.throttle, a.speed, a.altAgl, a.grounded, a.exploded); } }
            case "plaetze" -> { var pl = w.city.plaetze; int schlecht = 0; for (var p : pl.alle) { String s = pl.stoert(p, p); if (s != null) { schlecht++; System.out.println("[PLATZ] " + p.was + " " + Math.round(p.x) + "," + Math.round(p.z) + " steht in: " + s); } } for (int i = 0; i < pl.alle.size; i++) System.out.println("[LISTE] " + i + " " + pl.alle.get(i).was); System.out.println("[PLATZ] " + pl.alle.size + " Plätze, " + schlecht + " schlecht"); var sz = w.system(ch.blockcity.activities.Sprungschanzen.class); if (sz == null) System.out.println("[PLATZ] keine Schanzen"); else for (var l : ch.blockcity.verkehr.Bus.get(w).linien) { float[] o = ch.blockcity.verkehr.Netzplan.get(w).linie(6, l.nr); for (int i = 0; i < sz.n; i++) for (int k = 0; k < o.length; k += 2) if (Math.hypot(o[k] - sz.rx[i], o[k + 1] - sz.rz[i]) < 6) { System.out.println("[PLATZ] Bus " + (l.nr + 1) + " fährt durch Schanze " + i + " " + Math.round(o[k]) + "," + Math.round(o[k + 1])); break; } } }
            case "platzbild" -> { var p = w.city.plaetze.alle.get(Integer.parseInt(b[1])); w.camera.override = true; w.camera.overrideFov = 60; float y = w.city.boden(p.x, p.z); float sx = (float) Math.sin(p.yaw), cz = (float) Math.cos(p.yaw); w.camera.overridePos.set(p.x + sx * 16 + cz * 9, y + 9, p.z + cz * 16 - sx * 9); w.camera.overrideLook.set(p.x, y + 1.5f, p.z); w.player.pos.set(p.x + sx * 12, y + .2f, p.z + cz * 12); w.toast(p.was, 1.5f); }
            case "welten" -> { switch (b[1]) { case "kopie" -> ch.blockcity.Worlds.kopiere(ch.blockcity.Worlds.current, 5); case "neu" -> ch.blockcity.Worlds.create(6, true); case "lade" -> { ch.blockcity.Worlds.load(Integer.parseInt(b[2])); } case "null" -> { ch.blockcity.Worlds.zuruecksetzen(Integer.parseInt(b[2])); } default -> { } } for (int i = 0; i < 8; i++) System.out.println("[WELTEN] " + b[1] + " " + i + " " + ch.blockcity.Worlds.titel(i) + " da=" + ch.blockcity.Worlds.exists(i) + " geld=" + ch.blockcity.Worlds.money(i) + (i == ch.blockcity.Worlds.current ? " AKTIV" : "")); }
            case "jetzu" -> { var a = w.player.vehicle; a.pos.set(Float.parseFloat(b[1]), Float.parseFloat(b[3]), Float.parseFloat(b[2])); a.speed = 60; }
            case "panzer" -> { var hs = ch.blockcity.home.HomeSystem.get(w); ch.blockcity.home.HomeSystem.Home h = null; for (var q : hs.homes) if (q.id.contains(b[2])) h = q; if (h == null) { for (var q : hs.homes) System.out.print(q.id + " "); System.out.println(); break; }
                if (b[1].equals("rein")) { h.owned = true; auto = ch.blockcity.vehicles.VehicleFactory.create(w, b.length > 3 ? b[3] : "panzer", h.garage.x, h.garage.z, 0); w.player.enterVehicle(w, auto); ch.blockcity.police.WantedSystem.clear(w); } else if (b[1].equals("raus")) { w.player.exitVehicle(w); } System.out.println("[PANZER] " + b[1] + " stern " + w.wantedLevel + " plätze " + h.count + "/" + h.cap + " typ " + h.gType[0] + " da=" + (auto != null && !auto.removed)); }
            case "auge" -> { float[] f = new float[6]; for (int i = 0; i < 6; i++) f[i] = Float.parseFloat(b[i + 1]); w.camera.overridePos.set(f[0], f[1], f[2]); w.camera.overrideLook.set(f[3], f[4], f[5]); w.camera.overrideFov = 60; w.camera.override = true; w.player.pos.set(f[0], Math.max(0, w.groundHeight(f[0], f[2], 50)), f[2]); }
            case "plan" -> { var mk = ch.blockcity.nav.MapScreen.instance; if (b[1].equals("zu")) { mk.debugOpen(false); break; } mk.debugOpen(true); if (b[1].equals("filter")) mk.debugFilter(Integer.parseInt(b[2])); else if (b[1].equals("ziel")) mk.debugZiel(Float.parseFloat(b[2]), Float.parseFloat(b[3])); else if (b[1].equals("knopf")) mk.debugKnopf(Integer.parseInt(b[2])); else if (b[1].equals("poi")) mk.debugSelect(w.city.pois.indexOf(w.city.nearestPoi(b[2], w.player.pos), true)); }
            case "fas" -> System.out.println(ch.blockcity.anlass.Fasnacht.get(w).debug(b[1]));
            case "kat" -> System.out.println(ch.blockcity.anlass.Katastrophe.get(w).debug(b[1], b.length > 2 ? Integer.parseInt(b[2]) : 0));
            case "fuss" -> System.out.println(ch.blockcity.fussball.Stadion.get(w).debug(b[1], b.length > 2 ? Integer.parseInt(b[2]) : 0));
            case "rest" -> { System.out.println(ch.blockcity.betrieb.Restaurant.get(w).debug(b[1])); if (b[1].equals("app") || b[1].equals("koch")) { ch.blockcity.activities.PhoneHud.debugOeffne("RESTAURANT"); if (b[1].equals("koch")) ((ch.blockcity.betrieb.RestaurantApp) ch.blockcity.activities.PhoneHud.debugNach("RESTAURANT")).debugKochen(b.length > 2 ? Float.parseFloat(b[2]) : -1); } }
            case "tippen" -> ch.blockcity.activities.PhoneHud.debugDruecke(b[1], Integer.parseInt(b[2]));
            case "resttippe" -> ch.blockcity.activities.PhoneHud.debugDruecke("RESTAURANT", Integer.parseInt(b[1]));
            case "hoftippe" -> { ch.blockcity.activities.PhoneHud.debugDruecke("BAUERNHÖFE", Integer.parseInt(b[1])); System.out.println(ch.blockcity.betrieb.Bauernhof.get(w).debug("stand" + b[2])); }
            case "melkblick" -> { var h = ch.blockcity.betrieb.Bauernhof.get(w).hoefe.get(Integer.parseInt(b[1])); for (var s : w.npcs) if (s instanceof ch.blockcity.world.Statist q && q.name.equals(b[2] + b[1])) { w.camera.override = true; w.camera.overridePos.set(q.pos.x + (b.length > 3 ? -3.4f : 4.2f), q.pos.y + 1.8f, q.pos.z + (b.length > 3 ? 2.6f : 4.2f)); w.camera.overrideLook.set(q.pos.x, q.pos.y + 1, q.pos.z); } }
            case "hof" -> System.out.println(ch.blockcity.betrieb.Bauernhof.get(w).debug(b[1]));
            case "uboot" -> System.out.println(ch.blockcity.verkehr.UBoot.get(w).debug(b[1], b.length > 2 ? Float.parseFloat(b[2]) : 0, b.length > 3 ? Float.parseFloat(b[3]) : 0));
            case "platz" -> Platzsuche.suche(w, Integer.parseInt(b[1]), Integer.parseInt(b[2]), b[3].equals("w"));
            case "falke" -> { ch.blockcity.world.Falke.get(w).debugAn(); if (b.length > 1) { w.player.pos.y += 40; w.player.vel.set(8, 0, 20); w.controls.jump = true; } }
            case "frachter" -> { var o = ch.blockcity.verkehr.Schiffe.get(w).suedFrachter(); w.player.pos.set(o.x + 60, 0, o.z + 30); }
            case "zug", "faehre" -> { ch.blockcity.verkehr.Linie li = b[0].equals("zug") ? ch.blockcity.verkehr.Bahn.get(w) : ch.blockcity.verkehr.Schiffe.get(w); if (w.player.vehicle != null) w.player.exitVehicle(w); switch (b[1]) { case "ort" -> { w.player.pos.set(li.halte.get(Integer.parseInt(b[2])).platz); } case "tief" -> w.player.pos.set(li.halte.get(Integer.parseInt(b[2])).tief); case "nach" -> li.kaufen(Integer.parseInt(b[2]), Integer.parseInt(b[3]), false); case "an" -> li.debugAnkommen(); case "menu" -> li.schalter(Integer.parseInt(b[2])); case "sicht" -> li.debugSicht(); } System.out.printf("[LINIE] %s %.0f,%.1f,%.0f unterwegs=%b zuletzt=%d%n", b[0], w.player.pos.x, w.player.pos.y, w.player.pos.z, li.unterwegs(), li.zuletzt); }
            case "pilot" -> { var ap = ch.blockcity.vehicles.Autopilot.get(w); if (b[1].equals("um")) ap.umschalten(); if (b[1].equals("ziel")) ch.blockcity.nav.Navigator.get(w).setWaypoint(Float.parseFloat(b[2]), Float.parseFloat(b[3]), "TEST"); System.out.printf("[PILOT] an=%b pos=%.1f,%.1f v=%.0f km/h abstand=%.2f%n", ap.an(), w.player.pos.x, w.player.pos.z, w.player.vehicle == null ? 0 : w.player.vehicle.speed * 3.6, ap.abstand()); }
            case "agent" -> { if (b[1].equals("auto")) { var a = (ch.blockcity.entity.Wunderwagen) ch.blockcity.vehicles.VehicleFactory.create(w, "gletscher", w.player.pos.x + 3, w.player.pos.z, 0); a.flugFrei = true; auto = a; w.player.enterVehicle(w, a); } else if (w.player.vehicle instanceof ch.blockcity.entity.Wunderwagen a) { if (b[1].equals("um")) a.umschalten(w); System.out.printf("[AGENT] art=%d pos=%.0f,%.1f,%.0f v=%.1f hoehe=%.1f hp=%.0f%n", a.art, a.pos.x, a.pos.y, a.pos.z, a.speed, a.hoehe, a.health); } if (b[1].equals("fertig")) for (var m : ch.blockcity.story.StorySystem.get(w).agenten) if (m.bx <= Integer.parseInt(b[2])) ms.debugFertig(m.id); }
            case "apero" -> { var ap = ch.blockcity.politik.Weltapero.get(w); if (w.player.vehicle != null && !b[1].equals("tu")) w.player.exitVehicle(w); switch (b[1]) { case "platz" -> { w.player.pos.set(ap.platz(Integer.parseInt(b[2]))); w.player.vel.setZero(); } case "hinauf" -> ap.losfahren(true); case "hinab" -> ap.losfahren(false); case "gib" -> ap.gib(12, "TEST"); case "gast" -> ap.debugGast(Integer.parseInt(b[2])); default -> ap.debugTat(Integer.parseInt(b[2]), Integer.parseInt(b[3])); } }
            case "politik" -> { var po = ch.blockcity.politik.Politik.get(w); if (b[1].equals("urne")) po.debugUrne(); else if (b[1].equals("beliebt")) po.beliebt = Float.parseFloat(b[2]); else if (b[1].equals("amt")) { po.amt = Integer.parseInt(b[2]); po.macht = 9; po.amtBis = 20; } System.out.println("[POLITIK] amt=" + po.amt + " beliebt=" + po.beliebt + " macht=" + po.macht + " zuletzt=" + po.letzte + " neu=" + po.aktuell().titel); }
            case "firma" -> { var fi = ch.blockcity.firma.Firma.get(w); switch (b[1]) { case "tippe" -> ch.blockcity.activities.PhoneHud.debugDruecke("FIRMA", Integer.parseInt(b[2])); case "gruenden" -> fi.gruenden(2, 3, 1, Integer.parseInt(b[2]), b.length > 3 ? Integer.parseInt(b[3]) : 0); case "stufe" -> fi.debugStufe(Integer.parseInt(b[2])); case "waehle" -> fi.waehle(Integer.parseInt(b[2])); case "app" -> ch.blockcity.activities.PhoneHud.debugOeffne("FIRMA"); case "minute" -> fi.debugMinute(Float.parseFloat(b[2])); case "ausbauen" -> System.out.println("[FIRMA] ausbauen: " + fi.ausbauen()); case "auftrag" -> fi.auftrag("Elias Rakete"); case "weg" -> fi.verkaufen(); case "alt" -> fi.debugAlt(b[2].replace('/', ';').replace('_', ',').replace('#', '/')); case "ziel" -> { var mis = ch.blockcity.missions.MissionSystem.get(w); if (mis.active != null && mis.active.hasTarget && w.player.vehicle != null) { var z = mis.active.target; var r = ch.blockcity.missions.Places.nearestRoad(w.city, z.x, z.z, new com.badlogic.gdx.math.Vector3()); w.player.vehicle.pos.set(r.x, w.groundHeight(r.x, r.z, 0), r.z); w.player.vehicle.speed = 0; } } case "rein" -> { com.badlogic.gdx.utils.Array<ch.blockcity.entity.Vehicle> vs = w.vehicles; ch.blockcity.entity.Vehicle nah = null; for (var q : vs) if (q instanceof ch.blockcity.entity.Car c && c.dienst && (nah == null || q.pos.dst2(w.player.pos) < nah.pos.dst2(w.player.pos))) nah = q; if (nah != null) { System.out.println("[FIRMA] Wagen " + Math.round(nah.pos.dst(w.player.pos)) + " m weg"); w.player.pos.set(nah.pos.x + 2, nah.pos.y, nah.pos.z); w.player.enterVehicle(w, nah); } } default -> { } }
                fi = ch.blockcity.firma.Firma.get(w); var ma = ch.blockcity.missions.MissionSystem.get(w).active; System.out.println("[FIRMA] " + fi.name + " da=" + fi.da + " stufe=" + fi.stufe + " baut=" + fi.baut + " gewinn=" + fi.gewinn() + " wert=" + fi.wert() + " anteil=" + fi.meinAnteil() + " gast=" + fi.gastgeber + " kunden=" + fi.kunden + " minuten=" + fi.minuten + " grosskunde=" + fi.grosskunde + " geld=" + w.money + " auftrag=" + (ma == null ? "-" : ma.objective + " / " + ma.info)); }
            case "hohl" -> { hohl = new com.badlogic.gdx.utils.Array<>(); int je = Integer.parseInt(b[1]); int[] zahl = new int[256]; java.util.HashMap<String, Integer> namen = new java.util.HashMap<>();
                for (int k0 = 0, i = 0; k0 < w.city.buildings.size; k0++) { i = (i + 7919) % w.city.buildings.size; var h = w.city.buildings.get(i); if (h.weg || h.height < 2) continue; String k = h.name == null || h.name.isEmpty() ? null : h.name.split(" ")[0]; if (k == null ? zahl[h.kind & 255]++ < je : namen.merge(k, 1, Integer::sum) <= 1) hohl.add(h); }
                System.out.println("[HOHL] " + hohl.size + " von " + w.city.buildings.size); hohlI = 0; hohlT = 0; }
            case "ecken" -> { // Schneidet die nahe Ebene in ein Haus? Ich prüfe viele Stellungen dicht an Wänden, ohne zu zeichnen
                var z = new java.util.Random(4); int bild = 0, loch = 0, drin = 0; float C = ch.blockcity.city.CityMap.CELL; var e = new com.badlogic.gdx.math.Vector3(); boolean wagen = b.length > 1;
                Vehicle v = null; if (wagen) { v = ch.blockcity.vehicles.VehicleFactory.create(w, "sedan", w.player.pos.x, w.player.pos.z, 0); w.player.enterVehicle(w, v); }
                for (int k = 0; k < 1500; k++) { int cx = 480 + z.nextInt(120), cz = 480 + z.nextInt(120); if (w.city.heightAt(cx, cz) <= 0) { k--; continue; } int s = z.nextInt(4), nx = cx + (s == 0 ? 1 : s == 1 ? -1 : 0), nz = cz + (s == 2 ? 1 : s == 3 ? -1 : 0); if (w.city.heightAt(nx, nz) > 0) continue;
                    var pos = wagen ? v.pos : w.player.pos; float ab = wagen ? 1.3f : .4f; pos.set((nx + .5f) * C - (nx - cx) * (C / 2 - ab), 0, (nz + .5f) * C - (nz - cz) * (C / 2 - ab)); if (wagen) { v.yaw = s < 2 ? 0 : MathUtils.HALF_PI; w.player.pos.set(pos); }
                    w.player.yaw = z.nextFloat() * 6.28f; w.camera.snapTo(w); w.camera.pitch = .05f + z.nextFloat() * .4f; w.camera.update(w, 1); float dreh = z.nextFloat() * 4 - 2;
                    for (int f = 0; f < 12; f++) { w.camera.yaw += dreh / 30; w.camera.update(w, 1 / 30f); var c = w.camera.cam; bild++; if (w.camera.schnitt) { drin++; continue; }
                        boolean l = false; for (int q = 0; q < 4; q++) { e.set(c.frustum.planePoints[q]); e.y -= .5f; if (w.city.resolveCircle(e, .02f, null)) l = true; } if (l) loch++; } }
                System.out.println("[PUNKTE] " + (wagen ? "wagen" : "fuss") + " bilder=" + bild + " loecher=" + loch + " hinterWand=" + drin); }
            case "leben" -> w.player.health = Float.parseFloat(b[1]);
            case "ende" -> com.badlogic.gdx.Gdx.app.exit();
            default -> System.out.println("[NETZ] unbekannt: " + b[0]);
        }
    }
    private static String kennung(ch.blockcity.entity.Actor a, Netz n) {
        boolean f = a instanceof ch.blockcity.netz.Fremd;
        int wer = f ? ((ch.blockcity.netz.Fremd) a).spur().wer : n.ich, nummer = f ? ((ch.blockcity.netz.Fremd) a).spur().nr : a.netzNr;
        return String.format(java.util.Locale.ROOT, " %d/%d:%.1f:%.1f", wer, nummer, a.pos.x, a.pos.z);
    }
    /** Alles nach dem Namen des Befehls, mit Doppelpunkten verbunden. */
    private static String rest(String[] b) { return String.join(":", java.util.Arrays.copyOfRange(b, 1, b.length)); }

    /** Lässt Börse, Keller, Geschäfte und Firma im Zeitraffer laufen und schreibt auf, was sie wirklich bringen. */
    private static void geldprobe(GameWorld w) {
        var g = ch.blockcity.economy.Grundbuch.get(w); long preis = 0, roh = 0, voll = 0, kosten = 0; int n = 0; for (var o : g.alle()) { n++; preis += o.preis; roh += g.ertrag(o); int alt = o.stufe; double k = o.preis; for (int s = 1; s < 10; s++) { o.stufe = s; k += g.ausbauPreis(o); } o.stufe = 10; voll += g.ertrag(o) * 2L; kosten += (long) k; o.stufe = alt; }
        System.out.printf("[BILANZ] Geschäfte %d, Preis %d, pro Minute %d, voll ausgebaut mit allen Strassen %d für %d%n", n, preis, roh, voll, kosten);
        var b = ch.blockcity.economy.Boerse.get(w); var m = ch.blockcity.economy.Markt.get(w); int alt = w.money;
        for (int art = 0; art < 2; art++) { double log = 0; int h = 60; for (int s = 0; s < h; s++) { w.money = 1000000; int pos = -1, alter = 0; double kauf = 0; for (int t = 0; t < 720; t++) {
            String vor = b.nachricht; float[] k0 = b.kurs.clone(); m.update(w, 5); b.update(w, 0); int sprung = -1; for (int i = 0; i < k0.length; i++) if (b.kurs[i] > k0[i] * 1.035f) sprung = i;
            if (art == 0) { if (pos >= 0 && ++alter >= 8) { b.verkaufen(pos, 0); pos = -1; } if (pos < 0 && sprung >= 0 && b.kaufen(sprung, 0)) { pos = sprung; alter = 0; } }
            else { if (pos >= 0 && b.kurs[pos] >= kauf * 1.12) { b.verkaufen(pos, 0); pos = -1; } if (pos < 0) { int q = 0; float[] basis = {120, 48, 85, 420, 210, 18, 310, 95, 260, 540, 64}; for (int i = 1; i < 11; i++) if (b.kurs[i] / basis[i] < b.kurs[q] / basis[q]) q = i; if (b.kurs[q] < basis[q] * .87f && b.kaufen(q, 0)) { pos = q; kauf = b.kurs[q]; } } }
            b.update(w, 5); } if (pos >= 0) b.verkaufen(pos, 0); log += Math.log(Math.max(1, w.money) / 1e6); w.wantedLevel = 0; }
            System.out.printf("[BILANZ] Börse, %s: %.2f %% pro Minute%n", art == 0 ? "Meldungen nachlaufen" : "billig kaufen, teuer verkaufen", (Math.exp(log / h / 60) - 1) * 100); }
        var k = ch.blockcity.betrieb.Hinterzimmer.get(w); w.money = 2000000000; k.kaufen(); float px = w.player.pos.x, pz = w.player.pos.z;
        for (int stufe : new int[]{1, 4, 8}) { while (k.stufe < stufe) k.ausbauen(); for (int wer = 0; wer < 3; wer++) for (int schmier = 0; schmier < 2; schmier++) { k.hitze = 0; k.zu = 0; k.lager = 0; w.money = 100000000; int min = 0, fallen = 0, razzien = 0, nein = 0;
            for (int r = 0; r < 200; r++) { for (int t = 0; t < 480; t++) k.update(w, .5f); min += 4; if (schmier == 1 && k.hitze > .3f) k.schmieren(); w.wantedLevel = 0; w.player.pos.set(px, w.groundHeight(px, pz, 1), pz); boolean zu = k.zu > 0; if (k.verkaufen(wer) != null) { nein++; continue; } k.debug("hin"); for (int t = 0; t < 6; t++) k.update(w, .3f); if (w.wantedLevel > 0) { fallen++; min += 2; } if (k.zu > 0 && !zu) razzien++; }
            System.out.printf("[BILANZ] Keller Stufe %d, Kunde %d%s: %d pro Minute, Fallen %d, Razzien %d, nicht verkauft %d%n", stufe, wer, schmier == 1 ? " mit Schmieren" : "", (w.money - 100000000) / min, fallen, razzien, nein); } }
        w.wantedLevel = 0; w.money = alt; w.player.pos.set(px, w.groundHeight(px, pz, 1), pz); System.out.println("[BILANZ] fertig");
    }
}
