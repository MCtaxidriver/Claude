package ch.blockcity.debug;

import ch.blockcity.GameWorld;
import ch.blockcity.combat.Weapon;
import ch.blockcity.combat.WeaponSystem;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.innen.*;
import ch.blockcity.input.Controls;

/**
 * Prüfläufe für Innenräume. BLOCKCITY_INNEN wählt die Vorlage (z.B. BANK) oder die Hausnummer.
 * innen_tuer: hinlaufen, Tür öffnen, eintreten. innen_schau: Kamerapunkte aus BLOCKCITY_SCHAU "u,v,grad,neigung;...".
 * innen_kauf: jeden Gegenstand anvisieren und benutzen. innen_rund: Liste aus BLOCKCITY_INNEN
 * abklappern, je 2 s Tür zu, Tür offen und Blick in den Raum. innen_raub: Laden ausrauben und hinauslaufen.
 */
final class InnenScenario {
    private static int schritt, nr, gut, schlecht;
    private static float seit, warten;
    private static Tuer tuer;
    private static int geld;

    static void lauf(GameWorld w, Controls c, String name, float t, float dt) {
        InnenSystem in = InnenSystem.get(w);
        seit += dt;
        if (name.equals("innen_rund")) { rund(w, in); return; }
        if (name.equals("innen_oben")) { obenRund(w, in); return; }
        if (name.equals("innen_wohn")) { wohnRund(w, in); return; }
        if (schritt == 0) {
            if (t < 1) return;
            tuer = waehlen(w);
            if (tuer == null) { System.out.println("[INNEN] keine Tür gefunden"); schritt = 99; return; }
            ch.blockcity.activities.Cheats.noPolice = !name.equals("innen_raub") && !name.equals("innen_kampf") && !name.equals("innen_nah");
            w.money = 2000000; w.player.maxHealth = 200; w.player.health = 90;
            String st = System.getenv("BLOCKCITY_STOCK");
            if (st != null) { in.fahre(tuer, Integer.parseInt(st)); if (!st.equals("999")) tuer = Stockwerke.tuer(tuer, Integer.parseInt(st), w.city.seed); naechster(1); return; }
            stelle(w, 0, name.equals("innen_tuer") ? -5f : -1.6f, 0, 0.2f);
            System.out.println("[INNEN] " + tuer.vorlage + " Haus " + tuer.nr + " " + tuer.haus.name + " bei " + (int) tuer.x + "," + (int) tuer.z);
            naechster(1);
            return;
        }
        Raum r = in.raum();
        switch (name) {
            case "innen_tuer" -> {
                if (schritt == 1 && seit > 2) naechster(2);
                else if (schritt == 2) { c.moveY = tuer.v(w.player.pos.x, w.player.pos.z) < -2.3f ? 0.6f : 0; if (seit > 3) { System.out.println("[INNEN] Knopf=" + w.player.actionContextLabel); c.actionPressed = true; naechster(3); } }
                else if (schritt == 3 && seit > 3) naechster(4);
                else if (schritt == 4) { if (seit < 2.2f) c.moveY = 0.7f; if (seit > 3) { System.out.println("[INNEN] drin=" + in.spielerDrin() + " v=" + tuer.v(w.player.pos.x, w.player.pos.z)); naechster(5); } }
                else if (schritt == 5) c.lookDX = 60 * dt;
            }
            case "innen_schau" -> {
                if (!ch.blockcity.npc.Sprechblasen.letzter.equals(gehoert)) System.out.println("[INNEN] Spruch: " + (gehoert = ch.blockcity.npc.Sprechblasen.letzter));
                String e = System.getenv("BLOCKCITY_SCHAU");
                String[] p = (e == null ? "0,1,0,0.15" : e).split(";");
                if (seit > (schritt == 1 ? 1 : 3) && nr < p.length) {
                    String[] q = p[nr++].split(",");
                    stelle(w, Float.parseFloat(q[0]), Float.parseFloat(q[1]), Float.parseFloat(q[2]), Float.parseFloat(q[3]));
                    naechster(2);
                }
            }
            case "innen_kauf" -> kauf(w, c, in, r);
            case "innen_raub" -> raub(w, c, in, r);
            case "innen_kampf" -> kampf(w, c, in, r, dt);
            case "innen_nah" -> nah(w, r, dt);
            case "innen_bande" -> { // Bandenkrieg draussen vor der Tür, ich schiesse zurück
                if (schritt == 1 && seit > 1) {
                    WeaponSystem.get(w).giveWeapon(Weapon.PISTOL, 900); WeaponSystem.get(w).select(Weapon.PISTOL);
                    com.badlogic.gdx.math.Vector3 z = new com.badlogic.gdx.math.Vector3();
                    ch.blockcity.activities.Gangs g = ch.blockcity.activities.Activities.get(w).gangs;
                    g.findTerritory(w, 0, w.player.pos.x, w.player.pos.z, z);
                    w.player.pos.set(z.x, 0, z.z); w.camera.snapTo(w);
                    for (var m : g.spawnWar(w, 0, z.x + 10, z.z, 5)) m.armed = m.pos.x > z.x + 9;
                    minus = 0; naechster(2);
                }
                if (schritt == 2) { minus += w.player.maxHealth - w.player.health; kampf(w, c, in, r, dt); if (seit > 20) { System.out.println("[KAMPF] tote=" + tote + " Schaden an mir=" + minus + " Sterne=" + w.wantedLevel); naechster(3); } }
            }
            case "innen_treppe" -> treppe(w, c, in, r);
            case "innen_lift" -> liftfahrt(w, c, in, r);
            default -> { }
        }
    }

    private static void naechster(int s) { schritt = s; seit = 0; }

    private static Tuer waehlen(GameWorld w) {
        String e = System.getenv("BLOCKCITY_INNEN");
        return suche(w, e == null ? "WOHNUNG" : e);
    }

    private static long start;
    /** Läuft nach echter Uhr, damit die Bilder zum richtigen Haus passen. */
    private static void rund(GameWorld w, InnenSystem in) {
        if (start == 0) start = System.nanoTime();
        ch.blockcity.activities.Cheats.noPolice = true;
        w.player.health = w.player.maxHealth;
        String[] e = System.getenv("BLOCKCITY_INNEN").split(",");
        int k = (int) ((System.nanoTime() - start) / 2000000000L), n = k / 3;
        if (n >= e.length) return;
        if (k + 1 != schritt) {
            schritt = k + 1;
            if (k % 3 == 0) {
                tuer = suche(w, e[n]);
                if (tuer == null) { System.out.println("[INNEN] fehlt: " + e[n]); return; }
                System.out.println("[INNEN] " + n + " " + tuer.vorlage + " Haus " + tuer.nr + " " + tuer.haus.name + " bei " + (int) tuer.x + "," + (int) tuer.z);
                stelle(w, 0.8f, -5.5f, 0, 0.12f);
            }
            if (k % 3 == 2 && tuer != null) stelle(w, 0.4f, 1.8f, 0, 0.12f);
        }
        if (k % 3 == 1 && in.raum() != null && in.raum().t == tuer) in.raum().tuerRuf = true;
    }

    private static String gehoert = "";
    private static Tuer suche(GameWorld w, String e) {
        int skip = 0;
        if (e.contains("+")) { skip = Integer.parseInt(e.substring(e.indexOf('+') + 1)); e = e.substring(0, e.indexOf('+')); }
        for (Tuer t : w.city.tueren.alle) if ((t.vorlage.name().equals(e) || String.valueOf(t.nr).equals(e) || e.equals(t.haus.name)) && skip-- == 0) return t;
        return null;
    }

    private static void stelle(GameWorld w, float u, float v, float grad, float neigung) {
        w.player.pos.set(tuer.weltX(u, v), tuer.basis, tuer.weltZ(u, v));
        w.player.vel.setZero();
        w.player.yaw = tuer.yaw() + grad * 0.0174533f;
        w.camera.snapTo(w);
        w.camera.pitch = neigung;
    }

    private static void kauf(GameWorld w, Controls c, InnenSystem in, Raum r) {
        if (schritt == 1) { if (seit > 1 && r != null) { if (r.t != tuer) System.out.println("[INNEN] !!! falscher Raum"); naechster(2); } return; }
        if (r == null) { if (schritt != 9) { System.out.println("[INNEN] !!! Raum weg"); schritt = 9; } return; }
        if (nr >= r.dinge.size) { if (schritt != 9) { schritt = 9; System.out.println("[KAUF] fertig " + tuer.vorlage + " gut=" + gut + " schlecht=" + schlecht); } return; }
        Ding d = r.dinge.get(nr);
        if (schritt == 2) {
            if (d.weg) { nr++; return; }
            float u = tuer.u(d.x, d.z), v = tuer.v(d.x, d.z);
            float dx = tuer.weltX(u, v) - tuer.weltX(d.vorU, d.vorV), dz = tuer.weltZ(u, v) - tuer.weltZ(d.vorU, d.vorV);
            stelle(w, d.vorU, d.vorV, 0, Math.max(-0.1f, Math.min(0.6f, (1.6f - d.y) / 2.6f)));
            w.player.yaw = w.camera.yaw = (float) Math.atan2(dx, dz);
            // einen halben Schritt nach rechts, damit die Ware in der Bildmitte links neben der Figur liegt
            float sx = -(float) Math.cos(w.camera.yaw) * 0.55f, sz = (float) Math.sin(w.camera.yaw) * 0.55f;
            if (r.erreichbar(tuer.u(w.player.pos.x + sx, w.player.pos.z + sz), tuer.v(w.player.pos.x + sx, w.player.pos.z + sz))) { w.player.pos.x += sx; w.player.pos.z += sz; }
            w.player.health = 60; w.player.armor = 0; geld = w.money;
            naechster(3);
        } else if (schritt == 3 && seit > 0.6f) {
            boolean ok = in.ziel == d;
            if (ok) gut++; else schlecht++;
            if (!ok) System.out.printf("[KAUF] !!! figur u=%.2f v=%.2f soll u=%.2f v=%.2f ware u=%.2f v=%.2f y=%.2f blick=%.0f kam u=%.2f v=%.2f y=%.2f%n", tuer.u(w.player.pos.x, w.player.pos.z), tuer.v(w.player.pos.x, w.player.pos.z), d.vorU, d.vorV, tuer.u(d.x, d.z), tuer.v(d.x, d.z), d.y, Math.toDegrees(w.camera.yaw - tuer.yaw()), tuer.u(w.camera.cam.position.x, w.camera.cam.position.z), tuer.v(w.camera.cam.position.x, w.camera.cam.position.z), w.camera.cam.position.y);
            System.out.println("[KAUF] " + (ok ? "ok " : "!!! ziel=" + (in.ziel == null ? "-" : in.ziel.art + "/" + in.ziel.wert) + " statt ") + d.art + "/" + d.wert + " '" + in.titel + "' " + in.detail + " Knopf=" + w.player.actionContextLabel);
            c.actionPressed = true; c.actionHeld = true;
            naechster(4);
        } else if (schritt == 4) {
            c.actionHeld = seit < (d.art == Ding.Art.TRAINIEREN ? 4.5f : 1.5f);
            if (c.actionHeld && !MenuUi.isOpen() && d.art != Ding.Art.TRAINIEREN && d.art != Ding.Art.DURCHSUCHEN) c.actionHeld = false;
            if (MenuUi.isOpen()) {
                String titel = MenuUi.current().title; int n = MenuUi.current().items.size;
                System.out.println("[KAUF]    Menü '" + titel + "' " + n + " Einträge");
                if (d.art == Ding.Art.BOOT || d.art == Ding.Art.FLUGZEUG || d.art == Ding.Art.VERTRAG || d.art == Ding.Art.SCHALTER) MenuUi.current().select(0);
                if (MenuUi.isOpen()) MenuUi.close();
            }
            if (seit > (d.art == Ding.Art.TRAINIEREN ? 4.6f : d.art == Ding.Art.DURCHSUCHEN ? 1.6f : 0.4f)) {
                System.out.println("[KAUF]    Geld " + (w.money - geld) + " Leben " + (int) w.player.health + " Weste " + (int) w.player.armor);
                nr++; naechster(2);
            }
        }
    }

    private static void raub(GameWorld w, Controls c, InnenSystem in, Raum r) {
        WeaponSystem ws = WeaponSystem.get(w);
        w.player.health = w.player.maxHealth;
        if (schritt == 1) { if (seit > 1 && r != null) { ws.giveWeapon(Weapon.PISTOL, 200); ws.select(Weapon.PISTOL); w.money = 0; nr = -1; naechster(2); } return; }
        if (r == null) return;
        if (seit - warten > 2 || seit < warten) { warten = seit; System.out.println("[RAUB] s=" + schritt + " t=" + (int) seit + " Geld=" + w.money + " Sterne=" + w.wantedLevel + " Titel=" + in.titel + " Knopf=" + w.player.actionContextLabel + " Leute=" + leute(in) + " Polizei=" + polizei(w, r)); }
        Ding.Art[] folge = {Ding.Art.KASSE, Ding.Art.KASSE, Ding.Art.TRESOR, Ding.Art.BUENDEL, Ding.Art.BUENDEL, Ding.Art.BUENDEL, Ding.Art.BUENDEL, Ding.Art.BUENDEL, Ding.Art.ZELLE, Ding.Art.WAFFE, Ding.Art.OBERTEIL, Ding.Art.ESSEN};
        if (schritt == 2) { // nächstes Ziel suchen
            Ding d = null;
            while (d == null && ++nr < folge.length) for (Ding q : r.dinge) if (q.art == folge[nr] && !q.weg) { d = q; break; }
            if (d == null) { naechster(5); stelle(w, 0, 1.2f, 180, 0.2f); return; }
            stelle(w, d.vorU, d.vorV, 0, 0.12f);
            w.player.yaw = w.camera.yaw = (float) Math.atan2(d.x - w.player.pos.x, d.z - w.player.pos.z);
            naechster(3);
        } else if (schritt == 3) {
            if (seit > 0.6f && seit < 0.65f + dt(w)) c.actionPressed = true;
            boolean lang = nr == 1 || folge[nr] == Ding.Art.TRESOR || folge[nr] == Ding.Art.ZELLE;
            c.actionHeld = lang && seit > 0.6f;
            if (seit > (folge[nr] == Ding.Art.TRESOR ? 11 : nr == 1 ? 5 : folge[nr] == Ding.Art.ZELLE ? 8 : 1.6f)) naechster(2);
        } else if (schritt == 5) { // hinaus
            if (seit > 0.5f && seit < 0.55f + dt(w)) c.actionPressed = true;
            if (seit > 1.5f && seit < 5) c.moveY = 0.8f;
            if (seit > 9) { System.out.println("[RAUB] fertig Geld=" + w.money + " drin=" + in.spielerDrin() + " Sterne=" + w.wantedLevel); naechster(6); }
        }
    }
    private static float dt(GameWorld w) { return Math.min(0.1f, com.badlogic.gdx.Gdx.graphics.getDeltaTime()); }
    private static String leute(InnenSystem in) { StringBuilder s = new StringBuilder(); for (Insasse q : in.leute()) s.append(q.lage()).append(' '); return s.toString(); }
    private static String polizei(GameWorld w, Raum r) { int n = 0, d = 0; for (var q : w.npcs) if (q instanceof ch.blockcity.police.Officer && !q.dead) { n++; if (r.drin(q.pos)) d++; } return d + "/" + n; }

    // ---------- Gefecht ----------
    private static ch.blockcity.entity.Character feind;
    private static float feindZeit, logZeit;
    private static int schuesse, tote;
    /** Ich ziele mit dem Fadenkreuz wie ein Spieler auf jeden Bewaffneten in Sicht und schiesse, bis er liegt. */
    private static void kampf(GameWorld w, Controls c, InnenSystem in, Raum r, float dt) {
        WeaponSystem ws = WeaponSystem.get(w);
        w.player.health = w.player.maxHealth;
        if (schritt == 1) {
            if (seit < 1 || r == null) return;
            ws.giveWeapon(Weapon.PISTOL, 900); ws.select(Weapon.PISTOL);
            stelle(w, 0, Math.min(4, r.d - 1), 0, 0.1f);
            ch.blockcity.police.WantedSystem.addHeat(w, 5f);
            for (Insasse q : in.leute()) q.damage(1, w.player);
            naechster(2);
            return;
        }
        if (feind == null || feind.dead || feind.removed || !sicht(w, feind)) {
            if (feind != null && feind.dead) { tote++; System.out.printf("[KAMPF] tot nach %.1f s: %s%n", feindZeit, feind.getClass().getSimpleName()); }
            feind = null; feindZeit = 0;
            float bd = 30 * 30;
            for (ch.blockcity.entity.Character q : w.npcs) {
                boolean boese = q instanceof ch.blockcity.police.Officer || q instanceof ch.blockcity.activities.Gangster || q instanceof Insasse && ((Insasse) q).kaempft();
                float d = q.pos.dst2(w.player.pos);
                if (boese && !q.dead && q.vehicle == null && d < bd && sicht(w, q)) { bd = d; feind = q; }
            }
        }
        if (feind == null) return;
        feindZeit += dt;
        var cam = w.camera.cam;
        float dx = feind.pos.x - cam.position.x, dy = feind.pos.y + 1.2f - cam.position.y, dz = feind.pos.z - cam.position.z;
        float sollYaw = (float) Math.atan2(dx, dz), istYaw = (float) Math.atan2(ws.aimDirection().x, ws.aimDirection().z);
        float a = sollYaw - istYaw; a = (float) Math.atan2(Math.sin(a), Math.cos(a));
        float sollP = (float) Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)), istP = (float) Math.asin(ws.aimDirection().y);
        w.camera.yaw += a * Math.min(1, 9 * dt); w.camera.pitch -= (sollP - istP) * Math.min(1, 9 * dt);
        boolean drauf = Math.abs(a) < 0.03f && Math.abs(sollP - istP) < 0.06f;
        ws.dbgFire = drauf;
        if ((logZeit += dt) > 0.7f) {
            logZeit = 0;
            System.out.printf("[KAMPF] t=%.0f %s leben=%.0f dist=%.1f drauf=%b ziel=%s zeit=%.1f tote=%d drin=%b%n", seit, feind.getClass().getSimpleName(), feind.health, feind.pos.dst(w.player.pos), drauf, ws.target == null ? "-" : ws.target == feind ? "FEIND" : ws.target.getClass().getSimpleName(), feindZeit, tote, r != null && r.drin(feind.pos));
        }
    }
    private static boolean sicht(GameWorld w, ch.blockcity.entity.Character q) {
        return ch.blockcity.npc.NpcNav.canSee(w.city, w.player.pos.x, 1.5f, w.player.pos.z, q.pos.x, q.pos.y + 1.2f, q.pos.z);
    }

    // ---------- Schüsse aus nächster Nähe ----------
    private static final float[] ABSTAND = {0.75f, 1f, 1.3f, 1.6f, 2f, 3f};
    private static final int[] WAFFEN = {Weapon.PISTOL, Weapon.SMG, Weapon.SHOTGUN, Weapon.RIFLE};
    private static int fall;
    private static boolean gestellt;
    private static final StringBuilder zeile = new StringBuilder();
    /** Eine Wache steht still vor mir. Ich messe je Waffe und Abstand, wie viel Schaden in 1,2 s ankommt. */
    private static void nah(GameWorld w, Raum r, float dt) {
        if (r == null || fall >= ABSTAND.length * WAFFEN.length) return;
        WeaponSystem ws = WeaponSystem.get(w);
        w.player.health = w.player.maxHealth;
        for (ch.blockcity.entity.Character q : w.npcs) if (q != feind && !(q instanceof Insasse && !((Insasse) q).kaempft() && feind == null)) { if (q != feind) q.pos.y = q.pos.y > -50 ? -60 : q.pos.y; }
        int waffe = WAFFEN[fall / ABSTAND.length];
        float ab = ABSTAND[fall % ABSTAND.length];
        if (!gestellt) {
            gestellt = true; feindZeit = 0;
            if (feind == null) feind = InnenSystem.get(w).leute().first();
            ws.giveWeapon(waffe, 900); ws.select(waffe);
            feind.maxHealth = feind.health = 5000;
            stelle(w, 0, 1.2f, 0, 0.1f);
        }
        feind.pos.set(r.t.weltX(0, 1.2f + ab), 0, r.t.weltZ(0, 1.2f + ab)); feind.vel.setZero();
        w.player.pos.set(r.t.weltX(0, 1.2f), 0, r.t.weltZ(0, 1.2f));
        com.badlogic.gdx.math.Vector3 cam = w.camera.cam.position, ziel = ws.aimDirection();
        float dx = feind.pos.x - cam.x, dz = feind.pos.z - cam.z;
        float a = (float) (Math.atan2(dx, dz) - Math.atan2(ziel.x, ziel.z)); a = (float) Math.atan2(Math.sin(a), Math.cos(a));
        w.camera.yaw += a * Math.min(1, 10 * dt);
        float hoch = (float) (Math.atan2(1.2f - cam.y, Math.hypot(dx, dz)) - Math.asin(ziel.y));
        w.camera.pitch -= hoch * Math.min(1, 10 * dt);
        feindZeit += dt;
        ws.dbgFire = feindZeit > 0.8f;
        if (feindZeit > 2f) {
            zeile.append(String.format(" %.2fm=%.0f", ab, 5000 - feind.health));
            ws.dbgFire = false; gestellt = false; fall++;
            if (fall % ABSTAND.length == 0) { System.out.println("[NAH] " + Weapon.ALL[waffe].name + zeile); zeile.setLength(0); }
        }
    }

    /** Zwei Bilder je Vorlage: vom Lift aus und von hinten. BLOCKCITY_INNEN = Vorlagen oder Haus:Stock. */
    private static void obenRund(GameWorld w, InnenSystem in) {
        if (start == 0) start = System.nanoTime();
        ch.blockcity.activities.Cheats.noPolice = true;
        w.dayTime = 11;
        String[] e = System.getenv("BLOCKCITY_INNEN").split(",");
        int k = (int) ((System.nanoTime() - start) / 2000000000L), n = k / 2;
        if (n >= e.length || k + 1 == schritt) return;
        schritt = k + 1;
        if (k % 2 == 1) { Raum r = in.raum(); if (r != null) stelle(w, r.u1 - 1.2f, r.d - 1.2f, (float) Math.toDegrees(Math.atan2(r.u0 - r.u1 + 2.4f, 2f - r.d)), 0.2f); return; }
        Tuer erd = null; int stock = 1;
        if (e[n].contains(":")) { erd = suche(w, e[n].substring(0, e[n].indexOf(':'))); stock = Integer.parseInt(e[n].substring(e[n].indexOf(':') + 1)); }
        else such: for (Tuer t : w.city.tueren.alle) for (int s : Stockwerke.halte(t)) if (Stockwerke.vorlage(t, s, w.city.seed).name().equals(e[n])) { erd = t; stock = s; break such; }
        if (erd == null) { System.out.println("[INNEN] fehlt: " + e[n]); return; }
        in.fahre(erd, stock);
        tuer = Stockwerke.tuer(erd, stock, w.city.seed);
        System.out.println("[INNEN] " + n + " " + tuer.vorlage + " Haus " + erd.nr + " Stock " + stock + " von " + Stockwerke.anzahl(erd));
    }

    // ---------- Wohnungen fotografieren ----------
    private static final com.badlogic.gdx.utils.Array<int[]> besuch = new com.badlogic.gdx.utils.Array<>();
    private static final com.badlogic.gdx.utils.Array<float[]> blicke = new com.badlogic.gdx.utils.Array<>();
    private static int bilder;
    /**
     * Geht durch Wohnungen und legt je Blick ein Bild nach BLOCKCITY_ORDNER. BLOCKCITY_INNEN = Liste aus Haus:Stock oder
     * reihe:Anfang:Anzahl für jede dritte Wohnung der Stadt. BLOCKCITY_BLICKE = so viele Zimmer je Wohnung.
     */
    private static void wohnRund(GameWorld w, InnenSystem in) {
        ch.blockcity.activities.Cheats.noPolice = true;
        w.player.health = w.player.maxHealth; w.dayTime = 11;
        if (schritt == 0) {
            if (seit < 1) return;
            for (String e : System.getenv("BLOCKCITY_INNEN").split(",")) {
                String[] q = e.split(":");
                if (!q[0].equals("reihe")) { besuch.add(new int[]{Integer.parseInt(q[0]), Integer.parseInt(q[1])}); continue; }
                int von = Integer.parseInt(q[1]), zahl = Integer.parseInt(q[2]), i = 0;
                for (Tuer t : w.city.tueren.alle) for (int s = 0; s <= Stockwerke.anzahl(t) && zahl > 0; s++) {
                    if (!(s == 0 ? t : Stockwerke.tuer(t, s, w.city.seed)).vorlage.privat() || i++ < von || (i - von) % 3 != 1) continue;
                    besuch.add(new int[]{t.nr, s}); zahl--;
                }
            }
            naechster(1);
        } else if (schritt == 1) {
            if (nr >= besuch.size) { if (nr == besuch.size) { System.out.println("[WOHN] fertig " + bilder); nr++; com.badlogic.gdx.Gdx.app.exit(); } return; }
            int[] b = besuch.get(nr);
            Tuer erd = suche(w, String.valueOf(b[0]));
            if (b[1] > 0) in.fahre(erd, b[1]);
            tuer = b[1] > 0 ? Stockwerke.tuer(erd, b[1], w.city.seed) : erd;
            stelle(w, 0, b[1] > 0 ? 1f : -1.6f, 0, 0.12f);
            blicke.clear();
            naechster(2);
        } else if (schritt == 2 && seit > 1.2f && in.raum() != null) {
            Raum r = in.raum();
            tuer = r.t;
            System.out.println("[WOHN] " + nr + " Haus " + tuer.nr + " Stock " + tuer.stock + " " + tuer.vorlage + " " + r.grundriss + " " + (r.bereiche.size == 0 ? "" : r.bereiche.peek().stil) + " " + (r.u1 - r.u0) + "x" + r.d + " Quader " + r.kaesten.size);
            blicke.add(new float[]{0, 1.1f, 0});
            com.badlogic.gdx.utils.Array<Raum.Bereich> alle = new com.badlogic.gdx.utils.Array<>(r.bereiche);
            alle.sort((x, y) -> Float.compare((y.u1 - y.u0) * (y.v1 - y.v0), (x.u1 - x.u0) * (x.v1 - x.v0)));
            int zahl = System.getenv("BLOCKCITY_BLICKE") == null ? 2 : Integer.parseInt(System.getenv("BLOCKCITY_BLICKE"));
            for (int i = 0; i < Math.min(zahl, alle.size); i++) {
                Raum.Bereich q = alle.get(i);
                float best = -1, bu = 0, bv = 0, grad = 0;
                for (float u = q.u0 + 0.5f; u < q.u1 - 0.4f; u += 0.25f) for (float v = q.v0 + 0.5f; v < q.v1 - 0.4f; v += 0.25f) {
                    if (!r.begehbar(u, v)) continue;
                    for (int k = 0; k < 4; k++) {
                        float zu = k % 2 == 0 ? q.u0 : q.u1, zv = k / 2 == 0 ? q.v0 : q.v1, du = zu - u, dv = zv - v, l = (float) Math.sqrt(du * du + dv * dv), ho = l;
                        float yaw = (float) Math.atan2(du * r.t.tx + dv * r.t.nx, du * r.t.tz + dv * r.t.nz);
                        float hinten = r.strahl(r.t.weltX(u, v), r.t.basis + 1.7f, r.t.weltZ(u, v), -(float) Math.sin(yaw), 0, -(float) Math.cos(yaw), 2.7f, true, true);
                        ho = Math.min(l, 6) + hinten * 1.6f;
                        if (ho > best) { best = ho; bu = u; bv = v; grad = (float) Math.toDegrees(yaw - r.t.yaw()); }
                    }
                }
                if (best > 0) blicke.add(new float[]{bu, bv, grad});
            }
            blick = 0;
            naechster(3);
        } else if (schritt == 3) {
            if (blick >= blicke.size) { nr++; naechster(1); return; }
            float[] b = blicke.get(blick);
            stelle(w, b[0], b[1], b[2], 0.16f);
            naechster(4);
        } else if (schritt == 4 && seit > 0.7f) {
            com.badlogic.gdx.graphics.Pixmap p = com.badlogic.gdx.graphics.Pixmap.createFromFrameBuffer(0, 0, com.badlogic.gdx.Gdx.graphics.getBackBufferWidth(), com.badlogic.gdx.Gdx.graphics.getBackBufferHeight());
            com.badlogic.gdx.graphics.PixmapIO.writePNG(new com.badlogic.gdx.files.FileHandle(String.format("%s/w%02d-%d.png", System.getenv("BLOCKCITY_ORDNER"), nr, blick)), p, 1, true);
            p.dispose(); bilder++; blick++;
            naechster(3);
        }
    }
    private static int blick;
    private static void foto(String name) {
        if (System.getenv("BLOCKCITY_ORDNER") == null) return;
        com.badlogic.gdx.graphics.Pixmap p = com.badlogic.gdx.graphics.Pixmap.createFromFrameBuffer(0, 0, com.badlogic.gdx.Gdx.graphics.getBackBufferWidth(), com.badlogic.gdx.Gdx.graphics.getBackBufferHeight());
        com.badlogic.gdx.graphics.PixmapIO.writePNG(new com.badlogic.gdx.files.FileHandle(System.getenv("BLOCKCITY_ORDNER") + "/" + name + ".png"), p, 1, true);
        p.dispose();
    }

    private static final com.badlogic.gdx.math.Vector3 ecke = new com.badlogic.gdx.math.Vector3(), punkt = new com.badlogic.gdx.math.Vector3();
    /** Steuert den Spieler mit Stick und Kamera zu einem Podest. true = angekommen. */
    private static boolean gehe(GameWorld w, Controls c, Raum r, int stock) {
        r.treppe.podest(0, 1.2f, stock, ecke);
        r.verfolgt = ecke;
        float x = w.player.pos.x, z = w.player.pos.z;
        if (Math.abs(w.player.pos.y - ecke.y) < 0.3f && Math.abs(x - ecke.x) + Math.abs(z - ecke.z) < 0.8f) return true;
        r.wegpunkt(w.player.pos, ecke.x, ecke.z, punkt);
        float soll = (float) Math.atan2(punkt.x - x, punkt.z - z);
        w.camera.yaw = ch.blockcity.entity.Character.lerpAngle(w.camera.yaw, soll, 0.12f);
        w.camera.pitch = 0.15f;
        float a = soll - w.camera.yaw;
        c.moveY = 0.55f * (float) Math.cos(a); c.moveX = -0.55f * (float) Math.sin(a);
        return false;
    }
    private static void bericht(GameWorld w, InnenSystem in, String was) {
        int n = 0, d = 0; StringBuilder h = new StringBuilder();
        for (var q : w.npcs) if (q instanceof ch.blockcity.police.Officer && !q.dead) { n++; if (in.raum() != null && in.raum().drin(q.pos)) { d++; h.append(String.format(" [y %.1f u %.2f v %.2f tempo %.1f]", q.pos.y, tuer.u(q.pos.x, q.pos.z), tuer.v(q.pos.x, q.pos.z), Math.hypot(q.vel.x, q.vel.z))); } }
        System.out.printf("[TREPPE] %s t=%.1f y=%.2f raum=%s drin=%b leben=%.0f Polizei im Haus %d/%d%s%n", was, seit, w.player.pos.y, in.raum() == null ? "-" : in.raum().t.vorlage + "/" + in.raum().t.stock, in.spielerDrin(), w.player.health, d, n, h);
    }
    /** Zu Fuss bis zuoberst, wieder hinunter, noch einmal hinauf mit der Polizei im Rücken, danach im Treppenhaus sterben. */
    private static void treppe(GameWorld w, Controls c, InnenSystem in, Raum r) {
        if (seit - warten > 0.8f || seit < warten) { warten = seit; bericht(w, in, "s" + schritt); foto(String.format("t%02d", nr++)); }
        if (schritt < 5) w.player.health = w.player.maxHealth;
        if (r == null && schritt < 6) return;
        int oben = Stockwerke.anzahl(tuer);
        if (schritt == 1) { if (seit < 1) return; if (r.treppe == null) { System.out.println("[TREPPE] !!! kein Treppenhaus"); naechster(9); return; } stelle(w, 0, 0.8f, 0, 0.15f); naechster(2); }
        else if (schritt == 2) { if (gehe(w, c, r, oben)) { bericht(w, in, "oben angekommen"); naechster(3); } else if (seit > 60) { System.out.println("[TREPPE] !!! komme nicht hinauf"); naechster(9); } }
        else if (schritt == 3) { if (seit > 1 && gehe(w, c, r, 0)) { bericht(w, in, "unten angekommen"); ch.blockcity.activities.Cheats.noPolice = false; ch.blockcity.police.WantedSystem.addHeat(w, 5f);
            naechster(4); } else if (seit > 60) { System.out.println("[TREPPE] !!! komme nicht hinunter"); naechster(9); } }
        else if (schritt == 4) { ch.blockcity.police.WantedSystem.addHeat(w, 0.05f); if (seit > 8 && gehe(w, c, r, oben) && seit > 42) { bericht(w, in, "warte oben"); naechster(5); } }
        else if (schritt == 5 && seit > 1) { w.player.damage(9999, null); naechster(6); }
        else if (schritt == 6 && seit > 12) { bericht(w, in, "nach dem Tod"); naechster(9); com.badlogic.gdx.Gdx.app.exit(); }
    }

    private static float minus;
    private static Tuer unten;
    private static void lage(GameWorld w, InnenSystem in, String was) {
        System.out.printf("[LIFT] %s: y=%.2f boden=%.2f raum=%s drin=%b knopf=%s kamera=%.1f menü=%b%n", was, w.player.pos.y, w.groundHeight(w.player.pos.x, w.player.pos.z, w.player.pos.y + 0.3f),
            in.raum() == null ? "-" : in.raum().t.vorlage + "/" + in.raum().t.stock, in.spielerDrin(), w.player.actionContextLabel, w.camera.cam.position.y, ch.blockcity.economy.MenuUi.isOpen());
    }
    /** Liftmenü, Polizei mit dem Lift, Dach und wieder hinunter. */
    private static void liftfahrt(GameWorld w, Controls c, InnenSystem in, Raum r) {
        w.player.health = w.player.maxHealth;
        if (schritt == 1 && seit > 1 && r != null) {
            unten = tuer;
            for (Ding d : r.dinge) if (d.art == Ding.Art.LIFT) stelle(w, d.vorU, d.vorV, (float) Math.toDegrees(d.yaw - tuer.yaw()) + 180, 0.1f);
            naechster(2);
        } else if (schritt == 2 && seit > 2) { lage(w, in, "vor dem Lift"); c.actionPressed = true; naechster(3); }
        else if (schritt == 3 && seit > 2) { lage(w, in, "Menü"); ch.blockcity.economy.MenuUi.close(); in.fahre(unten, Stockwerke.halte(unten)[1]); naechster(4); }
        else if (schritt == 4 && seit > 2.5f) {
            lage(w, in, "oben");
            ch.blockcity.activities.Cheats.noPolice = false;
            ch.blockcity.police.WantedSystem.addHeat(w, 5f);
            for (int i = 0; i < 3; i++) { var o = new ch.blockcity.police.Officer().init(w); o.placeAt(w, unten.weltX(i - 1, -4), unten.weltZ(i - 1, -4)); w.npcs.add(o); }
            naechster(5);
        } else if (schritt == 5 && seit > 12) {
            int n = 0; for (var q : w.npcs) if (q instanceof ch.blockcity.police.Officer && r != null && r.drin(q.pos)) n++;
            lage(w, in, "Polizei oben: " + n + ", Fahndung " + w.wantedLevel);
            ch.blockcity.activities.Cheats.noPolice = true; in.fahre(unten, Stockwerke.DACH); naechster(6);
        } else if (schritt == 6 && seit > 3) { lage(w, in, "Dach"); c.actionPressed = true; naechster(7); }
        else if (schritt == 7 && seit > 2) { lage(w, in, "Dachmenü"); ch.blockcity.economy.MenuUi.close(); in.fahre(unten, 0); naechster(8); }
        else if (schritt == 8 && seit > 2.5f) { lage(w, in, "wieder unten"); naechster(9); }
    }
}
