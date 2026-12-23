package ch.blockcity.debug;

import ch.blockcity.GameWorld;
import ch.blockcity.input.Controls;
import ch.blockcity.city.CityMap;
import ch.blockcity.npc.Aussehen;
import ch.blockcity.npc.Pedestrian;
import ch.blockcity.npc.PedestrianSystem;
import ch.blockcity.npc.Rolle;
import com.badlogic.gdx.math.MathUtils;

/** Prüfläufe für die Leute: Musterbogen der Kleider (leute_bogen), Haltungen (leute_pose) und Reaktionen (leute_probe). */
final class LeuteScenario {
    private LeuteScenario() {}
    private static int schritt;
    private static float seit;
    private static Pedestrian p;
    private static Pedestrian[] reihe;

    static void lauf(GameWorld w, Controls c, String name, float t, float dt, int arg) {
        seit += dt;
        switch (name) {
            case "bogen" -> bogen(w, arg);
            case "pose" -> pose(w, arg);
            case "nah" -> { if (!dort) { dort = true; reisen(w, arg); } nah(w, t); }
            case "probe" -> probe(w, c, arg);
            default -> { }
        }
    }

    private static PedestrianSystem ps(GameWorld w) { return w.system(PedestrianSystem.class); }

    private static void kamera(GameWorld w, float x, float y, float z, float tx, float ty, float tz, float fov) {
        w.toasts.clear(); ch.blockcity.GameScreen.current.hud.hideHud = true;
        w.camera.override = true; w.camera.overrideFov = fov;
        w.camera.overridePos.set(x, y, z); w.camera.overrideLook.set(tx, ty, tz);
    }

    private static float ox, oz;
    /** Freie Wiese ohne Häuser und Bäume in der Nähe. */
    private static void platz(GameWorld w) {
        if (ox != 0) return;
        for (int r = 5; r < 300; r++) for (int i = -r; i <= r; i++) for (int s = 0; s < 4; s++) {
            int cx = CityMap.cellOf(w.player.pos.x) + (s < 2 ? i : s == 2 ? r : -r), cz = CityMap.cellOf(w.player.pos.z) + (s < 2 ? (s == 0 ? r : -r) : i);
            boolean frei = true;
            for (int a = -2; a <= 2 && frei; a++) for (int b = -2; b <= 3; b++) if (w.city.tile(cx + a, cz + b) != CityMap.GRASS) { frei = false; break; }
            if (frei) { ox = CityMap.cellCenter(cx); oz = CityMap.cellCenter(cz); return; }
        }
    }

    /** Zwölf Leute in zwei Reihen. arg / 10 = Rolle, arg % 10 = Seite, ab 1000 von hinten. */
    private static void bogen(GameWorld w, int arg) {
        platz(w); float x = ox, z = oz, y = w.groundHeight(x, z, 0.5f);
        if (schritt == 0) {
            schritt = 1;
            Rolle r = Rolle.values()[arg % 1000 / 10 % Rolle.values().length];
            for (int i = 0; i < 12; i++) {
                Pedestrian q = ps(w).spawnAt(w, x + (i % 6 - 2.5f) * 1.25f, z - (i / 6) * 2.2f, r);
                q.setScripted(true); q.umziehen(r, arg % 10 * 12 + i); q.yaw = arg >= 1000 ? MathUtils.PI + 0.4f : (i % 3 - 1) * 0.35f;
            }
            w.player.pos.set(x, y, z - 28);
        }
        kamera(w, x, y + 2.3f, z + 5.4f, x, y + 0.8f, z - 1f, 40);
    }

    /** Alle Haltungen nebeneinander. */
    private static void pose(GameWorld w, int arg) {
        platz(w); float x = ox, z = oz, y = w.groundHeight(x, z, 0.5f);
        if (schritt == 0) {
            schritt = 1; reihe = new Pedestrian[12];
            for (int i = 0; i < 12; i++) {
                Pedestrian q = reihe[i] = ps(w).spawnAt(w, x + (i % 6 - 2.5f) * 1.3f, z - (i / 6) * 2.4f, i == 6 && arg % 10 == 1 ? Rolle.STRAND : Rolle.PASSANT);
                q.persistent = true; q.dogType = -1; q.accessory = 0;
            }
        }
        for (int i = 0; i < 12; i++) reihe[i].debugPose(arg % 10 * 12 + i, x + (i % 6 - 2.5f) * 1.3f, z - (i / 6) * 2.4f + (arg >= 10 && i < 6 ? 9 : 0), 0.5f);
        w.player.pos.set(x, y, z - 25);
        if (arg >= 10) kamera(w, x, y + 1.7f, z + 2.4f, x, y + 0.85f, z - 2.4f, 48); else kamera(w, x, y + 1.7f, z + 4.8f, x, y + 0.8f, z, 48);
    }

    private static boolean dort;
    /** 0 Zentrum, 1 Strand, 2 Wald, 3 Feld, 4 Park, 5 Wohnquartier, 6 Industrie, 7 Ferienort. Ich suche ein Feld, um das herum viel vom Gesuchten liegt. */
    private static void reisen(GameWorld w, int wo) {
        java.util.Random r = new java.util.Random(4);
        byte[] g = {CityMap.D_DOWNTOWN, -1, CityMap.D_FOREST, CityMap.D_ACKER, CityMap.D_PARK, CityMap.D_RESIDENTIAL, CityMap.D_INDUSTRIAL, CityMap.D_RESORT};
        int best = -1, bx = 0, bz = 0;
        for (int i = 0; i < 20000; i++) {
            int x = 20 + r.nextInt(CityMap.SIZE - 40), z = 20 + r.nextInt(CityMap.SIZE - 40), n = 0;
            if (!w.city.isWalkable(x, z) || w.city.tile(x, z) == CityMap.WATER) continue;
            for (int a = -4; a <= 4; a++) for (int b = -4; b <= 4; b++) {
                byte t = w.city.tile(x + a * 2, z + b * 2), d = w.city.district[CityMap.idx(x + a * 2, z + b * 2)];
                if (wo == 1 ? t == CityMap.BEACH || t == CityMap.BADESTRAND : d == g[wo] && (wo == 2 || wo == 3 || wo == 4 || wo == 7 || t == CityMap.SIDEWALK)) n++;
            }
            if (n > best) { best = n; bx = x; bz = z; }
        }
        float x = CityMap.cellCenter(bx), z = CityMap.cellCenter(bz);
        System.out.println("[LEUTE] Reise nach " + bx + "," + bz + " Güte " + best);
        w.player.pos.set(x, w.groundHeight(x, z, 0.5f), z); w.camera.snapTo(w);
    }

    /** Stellt sich dorthin, wo gerade am meisten Leute sind, und schaut sie an. */
    private static void nah(GameWorld w, float t) {
        if (schritt == 0 && t > 14) {
            schritt = 1;
            Pedestrian n = null; int viele = -1;
            for (Pedestrian q : ps(w).peds) { int k = 0; for (Pedestrian r : ps(w).peds) if (r.pos.dst2(q.pos) < 250) k++; if (k > viele && q.state == Pedestrian.State.WALK) { viele = k; n = q; } }
            if (n == null && ps(w).peds.size > 0) n = ps(w).peds.first();
            System.out.println("[LEUTE] Zahl " + ps(w).peds.size + " beisammen " + viele);
            StringBuilder s = new StringBuilder();
            for (Pedestrian q : ps(w).peds) s.append(q.rolle).append(':').append(q.state).append(' ');
            System.out.println("[LEUTE] " + s);
            if (n == null) return;
            float x = n.pos.x + MathUtils.sin(n.yaw) * 8, z = n.pos.z + MathUtils.cos(n.yaw) * 8;
            w.player.pos.set(x, w.groundHeight(x, z, n.pos.y + 0.5f), z); w.player.yaw = n.yaw + MathUtils.PI; w.camera.yaw = w.player.yaw; w.camera.snapTo(w);
            if (System.getenv("BLOCKCITY_FREI") != null) { // ohne mich im Bild, etwas von oben
                w.player.pos.set(x + 14, w.player.pos.y, z + 14);
                float y = w.groundHeight(x, z, n.pos.y + 0.5f);
                kamera(w, x + MathUtils.cos(n.yaw) * 2, y + 3.2f, z - MathUtils.sin(n.yaw) * 2, n.pos.x, n.pos.y + 0.8f, n.pos.z, 62);
            }
        }
    }

    /** Alle Zweiräder in allen Lackfarben nebeneinander. */
    private static void toeffs(GameWorld w) {
        if (schritt == 0) {
            platz(w); schritt = 1; int n = 0;
            for (String art : new String[]{"motorbike", "scooter", "sportbike"}) {
                var typ = ch.blockcity.vehicles.VehicleType.get(art);
                for (int i = 0; i < typ.paints.length; i++, n++) {
                    var v = ch.blockcity.vehicles.VehicleFactory.create(w, art, ox, oz, 0.9f, typ.paints[i]);
                    v.pos.set(ox + (i - 3.5f) * 1.7f, w.groundHeight(ox, oz, 1), oz - n / 8 * 2.6f);
                }
            }
        }
        float y = w.groundHeight(ox, oz, 1);
        if (System.getenv("BLOCKCITY_NAH") != null) { // Fahren von hinten, wie im Spiel
            if (schritt == 1) { schritt = 2; w.player.pos.y = y; w.player.enterVehicle(w, w.vehicles.get(w.vehicles.size - 8 * Integer.parseInt(System.getenv("BLOCKCITY_NAH")) + 2)); }
            var v = w.player.vehicle; w.camera.yaw = v.yaw;
            kamera(w, v.pos.x - v.forwardX() * 4f, y + 2f, v.pos.z - v.forwardZ() * 4f, v.pos.x, y + 0.9f, v.pos.z, 45); return;
        }
        w.player.pos.set(ox, w.player.pos.y, oz - 20);
        kamera(w, ox, y + 4.2f, oz + 7f, ox, y + 0.3f, oz - 2.5f, 55);
    }

    private static final float[] TIEFEN = {3, 6, 10, 15, 30};
    /** Aus verschiedenen Höhen auf die Strasse und zuletzt aufs Dach eines Hochhauses fallen. */
    private static void sturz(GameWorld w) {
        var ich = w.player;
        if (schritt >= 2 * TIEFEN.length + 2) { System.setProperty("blockcity.fertig", "1"); return; }
        int n = schritt / 2;
        if (schritt % 2 == 0) {
            if (ich.dead) return;
            if (seit - sprungZeit < 1.5f) return;
            w.city.randomRoadCell(sp, new java.util.Random(7));
            if (n == TIEFEN.length) { // 60 m über ein Dach: Ich muss auf dem Dach landen, nicht im Haus
                for (var b : w.city.buildings) if (b.height > 40 && b.x1 - b.x0 > 2 && !b.weg) { sp.set((b.x0 + b.x1) * 4, 0, (b.z0 + b.z1) * 4); System.out.println("[LEUTE] Dach auf " + b.height); break; }
            }
            ich.health = ich.maxHealth; ich.armor = 50; ich.vel.setZero(); ich.onGround = false; ich.knockdownTimer = 0;
            float grund = w.groundHeight(sp.x, sp.z, 500);
            ich.pos.set(sp.x, grund + (n == TIEFEN.length ? 60 : TIEFEN[n]), sp.z); w.camera.snapTo(w);
            ich.fallschirme = System.getenv("BLOCKCITY_SCHIRM") == null ? 0 : 1;
            abX = grund; hoechste = 0; sprungZeit = seit; schritt++;
        } else if (ich.dead || ich.onGround && seit - sprungZeit > 0.3f) {
            if (n >= TIEFEN.length && ich.fallschirme >= 0) sag("Schirme " + ich.fallschirme);
            sag("Sturz " + (n == TIEFEN.length ? 60 : TIEFEN[n]) + " m: Leben " + ich.health + "/" + ich.maxHealth + " Weste " + ich.armor + " liegt=" + ich.knockdownTimer + " tot=" + ich.dead + " y über Grund=" + (ich.pos.y - abX));
            System.setProperty("blockcity.foto", "sturz" + n); schritt++; sprungZeit = seit;
        }
    }

    private static float sprungZeit, hoechste, abX, abZ;
    private static float sx, sz; private static final com.badlogic.gdx.math.Vector3 sp = new com.badlogic.gdx.math.Vector3();
    private static boolean unterwegs;
    /** Joystick mit dem einen Finger halten, mit dem anderen Sprung antippen: stehend, gehend, rennend, zielend, je kurz und lang. */
    private static void sprung(GameWorld w) {
        var tc = TestScenario.touchRef; var j = tc.get("jump");
        int hoehe = com.badlogic.gdx.Gdx.graphics.getHeight(), n = schritt / 3, art = n / 2;
        boolean kurz = n % 2 == 0;
        var ich = w.player;
        if (n >= 8) { System.setProperty("blockcity.fertig", "1"); return; }
        hoechste = Math.max(hoechste, ich.pos.y - w.groundHeight(ich.pos.x, ich.pos.z, ich.pos.y));
        if (schritt % 3 == 0) {
            if (!unterwegs) {
                unterwegs = true; if (sx == 0) { w.city.randomRoadCell(sp, new java.util.Random(7)); sx = sp.x; sz = sp.z; }
                ich.pos.set(sx, 0, sz); ich.pos.y = w.groundHeight(sx, sz, 1); w.camera.yaw = ch.blockcity.missions.Places.roadYaw(w.city, sx, sz); ich.yaw = w.camera.yaw; ich.vel.setZero(); w.camera.snapTo(w);
                tc.loslassen();
                if (art == 3 && kurz) tc.get("aim").pressed = true;
                if (art > 0) { tc.touchDown(200, hoehe - 150, 1, 0); tc.touchDragged(200, hoehe - 150 - (int) (tc.joyRadius * (art == 1 ? 0.6f : 1.5f)), 1); }
            }
            if (seit - sprungZeit > 1.2f) { // Sprung antippen
                hoechste = 0; abX = ich.pos.x; abZ = ich.pos.z;
                tc.touchDown((int) j.x, hoehe - (int) j.y, 2, 0);
                if (kurz) tc.touchUp((int) j.x, hoehe - (int) j.y, 2, 0); // Finger ist im selben Bild wieder oben
                schritt++; sprungZeit = seit;
            }
        } else if (schritt % 3 == 1 && seit - sprungZeit > 0.3f) {
            if (!kurz) tc.touchUp((int) j.x, hoehe - (int) j.y, 2, 0);
            System.setProperty("blockcity.foto", "sprung" + n); schritt++;
        } else if (schritt % 3 == 2 && seit - sprungZeit > 1) {
            sag("Sprung " + new String[]{"stehend", "gehend", "rennend", "zielend"}[art] + (kurz ? " kurz" : " lang") + ": Höhe " + hoechste + ", Weg in 1 s " + Math.hypot(ich.pos.x - abX, ich.pos.z - abZ));
            schritt++; unterwegs = false; sprungZeit = seit;
        }
    }

    private static ch.blockcity.entity.Schlag letzterSchlag;
    private static final com.badlogic.gdx.utils.Array<Pedestrian> boxer = new com.badlogic.gdx.utils.Array<>();
    private static void sag(String s) { System.out.println("[LEUTE] " + s); }

    /** arg 0 zielen, 1 kleine Tat mit Anruf, 2 Blechschaden, 3 Kind unter Beschuss und Auto, 4 REDEN, 5 anrempeln, 6 Auto klauen. */
    private static void probe(GameWorld w, Controls c, int arg) {
        float x = w.player.pos.x, z = w.player.pos.z;
        if (arg < 9) { w.camera.yaw = 0; w.player.yaw = 0; }
        switch (arg) {
            case 0 -> {
                if (schritt == 0) { schritt = 1; p = vor(w, 6, Rolle.PASSANT); p.brave = false; ch.blockcity.combat.WeaponSystem.get(w).select(2); }
                if (seit > 1 && schritt == 1 || seit > 6 && schritt == 2) { schritt++; c.aimPressed = true; }
                if (seit < 6) { p.pos.x = x; }
                protokoll("zielt=" + w.player.aiming + " Zustand=" + p.state);
            }
            case 7, 8 -> { // 7 mit Fäusten zielen und boxen, 8 dasselbe mit dem Schläger
                var ws = ch.blockcity.combat.WeaponSystem.get(w);
                if (schritt == 0) { schritt = 1; p = vor(w, 3.6f, Rolle.PASSANT); p.setScripted(true); if (arg == 8) ws.giveWeapon(1, 0); ws.select(arg == 8 ? 1 : 0); }
                if (schritt == 1 && seit > 1) { schritt = 2; c.aimPressed = true; }
                if (seit > 4) { c.fire = true; w.camera.yaw = MathUtils.atan2(p.pos.x - x, p.pos.z - z); }
                protokoll("zielt=" + w.player.aiming + " Modus=" + ws.aimMode + " Ziel=" + (ws.target == p) + " Abstand=" + w.player.pos.dst(p.pos) + " Leben=" + p.health + " Boden=" + (p.knockdownTimer > 0));
            }
            case 9 -> sprung(w);
            case 10 -> { sturz(w); if ("FALLSCHIRM".equals(w.player.actionContextLabel) && w.player.actionContext) c.actionPressed = true; }
            case 11 -> toeffs(w);
            case 12 -> { // alle Schläge nebeneinander, von der Seite, im gleichen Takt
                var alle = ch.blockcity.entity.Schlag.values();
                if (schritt == 0) { platz(w); schritt = 1; for (int i = 0; i < alle.length; i++) { p = vor(w, 6, Rolle.PASSANT); p.setScripted(true); boxer.add(p); } }
                float y = w.groundHeight(ox, oz, 1);
                w.player.pos.set(ox, w.player.pos.y, oz - 25);
                String e = System.getenv("BLOCKCITY_PHASE"); float ph = e == null ? 0.42f : Float.parseFloat(e);
                for (int i = 0; i < boxer.size; i++) {
                    var q = boxer.get(i); int n = i % 6;
                    q.pos.set(ox + (n - 2.5f) * 1.9f, y, oz - i / 6 * 3.2f); q.yaw = 1.1f; q.vel.setZero(); q.nahkampf = i >= 9 ? 2 : 1;
                    q.schlagen(alle[i]); q.punchTimer = alle[i].dauer * (1 - ph) + 0.016f;
                }
                kamera(w, ox, y + 3.4f, oz + 6.2f, ox, y + 0.6f, oz - 1.5f, 48);
            }
            case 13 -> { // Kombo am lebenden Gegner
                var ws = ch.blockcity.combat.WeaponSystem.get(w);
                if (schritt == 0) { schritt = 1; p = vor(w, 2.6f, Rolle.PASSANT); p.setScripted(true); p.maxHealth = p.health = 900; ws.select(0); }
                if (schritt == 1 && seit > 1) { schritt = 2; if (System.getenv("BLOCKCITY_FREI") == null) c.aimPressed = true; }
                if (seit > 2) { c.fire = true; w.camera.yaw = MathUtils.atan2(p.pos.x - x, p.pos.z - z); if (p.pos.dst(w.player.pos) > 2.4f) c.moveY = 1; c.sprint = true; }
                var s = w.player.schlag();
                if (s != letzterSchlag) { letzterSchlag = s; if (s != null) sag(s + " Kombo " + ws.kombo() + " Leben " + (int) p.health + " Abstand " + w.player.pos.dst(p.pos) + " liegt " + p.knockdownTimer); }
            }
            case 1 -> {
                if (schritt == 0) { schritt = 1; p = vor(w, 9, Rolle.PASSANT); p.startIdleDebug(); w.reportCrime("carjack", w.player.pos, 1); }
                protokoll("Sterne=" + w.wantedLevel + " Zeuge=" + (ps(w).zeuge() == null ? "-" : ps(w).zeuge().state + " " + ps(w).zeuge().stateTimer));
            }
            case 2 -> {
                var ts = w.system(ch.blockcity.vehicles.TrafficSystem.class);
                if (schritt == 0) for (var v : w.vehicles) if (v instanceof ch.blockcity.entity.Car a && a.ai != null && v.pos.dst2(w.player.pos) < 90 * 90) {
                    schritt = 1; auto = a; x = a.pos.x - a.forwardX() * 9; z = a.pos.z - a.forwardZ() * 9;
                    w.player.pos.set(x, w.groundHeight(x, z, a.pos.y + 0.5f), z); w.camera.yaw = a.yaw; w.camera.snapTo(w); ts.debugRammen(w, a); break;
                }
                if (auto != null) {
                    w.camera.yaw = MathUtils.atan2(auto.pos.x - w.player.pos.x, auto.pos.z - w.player.pos.z);
                    Pedestrian q = null; for (Pedestrian r : ps(w).peds) if (r.state == Pedestrian.State.AERGER || r.state == Pedestrian.State.ZUM_AUTO) q = r;
                    protokoll("Fahrer=" + (q == null ? "-" : q.state + " " + (int) q.pos.dst(w.player.pos) + "m") + " Auto fährt=" + (auto.ai != null) + " v=" + (int) auto.speed + " Spruch=" + ch.blockcity.npc.Sprechblasen.letzter);
                }
            }
            case 3 -> {
                if (schritt == 0) { schritt = 1; p = vor(w, 6, Rolle.KIND); }
                if (seit > 1 && schritt == 1) {
                    schritt = 2;
                    var v = new com.badlogic.gdx.math.Vector3(p.pos).sub(w.player.pos).nor(); var o = new com.badlogic.gdx.math.Vector3(w.player.pos).add(0, 0.9f, 0);
                    sag("Strahl trifft Kind: " + (ch.blockcity.combat.CombatUtil.raycast(w, o, v, 20, w.player, null).actor == p));
                    p.damage(500, w.player); sag("nach Schaden Leben=" + p.health + " tot=" + p.dead);
                    var a = ch.blockcity.vehicles.VehicleFactory.create(w, "sedan", p.pos.x, p.pos.z - 3, 0); a.speed = 14; auto = a;
                }
                if (schritt == 2) protokoll("Kind " + p.state + " liegt=" + (p.knockdownTimer > 0) + " tot=" + p.dead + " Abstand Auto=" + auto.pos.dst(p.pos));
            }
            case 4 -> {
                if (schritt == 0) { schritt = 1; p = vor(w, 1.8f, Rolle.PASSANT); p.anliegen = 1 + (int) (w.time * 10) % 3; p.startIdleDebug(); }
                if (seit > 2 && schritt == 1 || seit > 5 && schritt == 2) { schritt++; sag("Knopf " + w.player.actionContextLabel); c.actionPressed = true; }
                protokoll("Zustand=" + p.state + " Anliegen=" + p.anliegen + " Spruch=" + ch.blockcity.npc.Sprechblasen.letzter + " Geld=" + w.money);
            }
            case 5 -> {
                if (schritt == 0) { schritt = 1; p = vor(w, 7, Rolle.PASSANT); p.startIdleDebug(); }
                c.moveY = seit > 1 && seit < 3 ? 1 : 0; c.sprint = true;
                protokoll("Zustand=" + p.state + " liegt=" + p.knockdownTimer + " stolpert=" + p.stolperTimer + " Spruch=" + ch.blockcity.npc.Sprechblasen.letzter);
            }
            case 6 -> {
                if (schritt == 0) for (var v : w.vehicles) if (v instanceof ch.blockcity.entity.Car a && a.ai != null && v.pos.dst2(w.player.pos) < 90 * 90) {
                    schritt = 1; auto = a; a.speed = 0; seit = 0; a.exitPosition(w.player.pos); w.camera.snapTo(w); w.player.enterVehicle(w, a); break;
                }
                Pedestrian q = null; for (Pedestrian r : ps(w).peds) if (auto != null && r.pos.dst2(auto.pos) < 400 && (r.state == Pedestrian.State.AERGER || r.knockdownTimer > 0 || r.state == Pedestrian.State.ANRUF)) q = r;
                protokoll("Beklauter=" + (q == null ? "-" : q.state + " liegt=" + (q.knockdownTimer > 0)) + " Sterne=" + w.wantedLevel + " Spruch=" + ch.blockcity.npc.Sprechblasen.letzter);
            }
            default -> { }
        }
    }

    private static ch.blockcity.entity.Car auto;
    private static float zuletzt = -1;
    private static void protokoll(String s) { if (seit - zuletzt > 0.7f) { zuletzt = seit; sag(String.format("%.1f ", seit) + s); } }

    private static Pedestrian vor(GameWorld w, float d, Rolle r) {
        Pedestrian q = ps(w).spawnAt(w, w.player.pos.x, w.player.pos.z + d, r);
        q.dogType = -1; q.yaw = MathUtils.PI;
        return q;
    }
}
