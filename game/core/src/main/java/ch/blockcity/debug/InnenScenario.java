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
        if (schritt == 0) {
            if (t < 1) return;
            tuer = waehlen(w);
            if (tuer == null) { System.out.println("[INNEN] keine Tür gefunden"); schritt = 99; return; }
            ch.blockcity.activities.Cheats.noPolice = !name.equals("innen_raub");
            w.money = 2000000; w.player.maxHealth = 200; w.player.health = 90;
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

    private static Tuer suche(GameWorld w, String e) {
        int skip = 0;
        if (e.contains("+")) { skip = Integer.parseInt(e.substring(e.indexOf('+') + 1)); e = e.substring(0, e.indexOf('+')); }
        for (Tuer t : w.city.tueren.alle) if ((t.vorlage.name().equals(e) || String.valueOf(t.nr).equals(e) || e.equals(t.haus.name)) && skip-- == 0) return t;
        return null;
    }

    private static void stelle(GameWorld w, float u, float v, float grad, float neigung) {
        w.player.pos.set(tuer.weltX(u, v), 0, tuer.weltZ(u, v));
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
}
