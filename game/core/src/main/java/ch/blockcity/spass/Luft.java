package ch.blockcity.spass;

import ch.blockcity.GameWorld;
import ch.blockcity.aircraft.AircraftSystem;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.city.Plaetze;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Player;
import ch.blockcity.input.Controls;
import ch.blockcity.input.TouchControls;
import ch.blockcity.missions.Achievements;
import ch.blockcity.missions.MarkerRenderer;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.ui.Hud;
import ch.blockcity.weltraum.Bau;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/**
 * Zwei Arten zu fliegen, die beide keinen Motor haben. Der Wingsuit geht von jedem Gipfel und vom Fernsehturm und führt durch zehn Ringe.
 * Der Heissluftballon hat nur einen Brenner: Wohin es geht, bestimmt der Wind, und der weht in jeder Höhe anders.
 */
public final class Luft implements GameSystem, Hud.Overlay {
    private static final Color GOLD = new Color(1, .85f, .3f, 1), GRUEN = new Color(.45f, 1, .6f, 1), HELL = new Color(.8f, .95f, 1, 1), ROT = new Color(1, .5f, .4f, 1);
    private static final int RINGE = 10, RINGLOHN = 60, ALLE = 1000;
    static final class Start { String name; float x, y, z, gierig; Array<Vector3> ringe; }
    static final class Ballon { float x, y, z, vy, waerme, ausX, ausZ, dreh; int nr; }
    private final GameWorld w; final Array<Start> starts = new Array<>(); final Array<Ballon> ballone = new Array<>(); private final Vector3 v = new Vector3(), n = new Vector3();
    // Wingsuit
    private static boolean fliegt; private Start kurs; private float tempo, steig, kipp, neigung, knappT, flugT; private int naechster, geschafft; private ModelInstance angezogen; private static com.badlogic.gdx.graphics.g3d.Model fluegel;
    // Ballon
    private Ballon korb; private boolean feuer, wurf; private final Vector3 ziel = new Vector3(), sack = new Vector3(), sackV = new Vector3(); private boolean zielDa, sackDa; private int treffer; private float gruss, lohnT; private String lohn = "";
    private ModelInstance[] huelle; private ModelInstance korbBild, flamme, sackBild, kreuz, rampe;
    private TouchControls.TouchButton bFeuer, bSack;

    public static Luft get(GameWorld w) { return w.system(Luft.class); }
    public Luft(GameWorld w) { this.w = w; fliegt = false; }
    public static void install(ch.blockcity.GameScreen s) { s.hud.overlays.add(get(s.world)); }
    public static boolean fliegt() { return fliegt; }
    public boolean imBallon() { return korb != null; }
    public Vector3 start(int i) { Start s = starts.get(i); return new Vector3(s.x, s.y, s.z); }
    public Vector3 ballon(int i) { Ballon b = ballone.get(i); return new Vector3(b.ausX + 4, w.city.boden(b.ausX + 4, b.ausZ), b.ausZ); }

    // ---------------------------------------------------------------- Aufstellen
    public void aufstellen() {
        CityMap m = w.city; for (var b : ch.blockcity.world.Gipfel.get(w).alle) { float best = -1e9f, bx = 0, bz = 0; for (int i = 0; i < 16; i++) { float a = i * MathUtils.PI2 / 16, x = b.x + MathUtils.sin(a) * 11, z = b.z + MathUtils.cos(a) * 11, tief = m.boden(b.x, b.z) - m.boden(b.x + MathUtils.sin(a) * 90, b.z + MathUtils.cos(a) * 90) - Math.abs(m.boden(x, z) - b.y) * 4; if (tief > best) { best = tief; bx = x; bz = z; } } start(b.name, bx, m.boden(bx, bz), bz); }
        for (CityMap.Building b : m.buildings) if ("Fernsehturm".equals(b.name)) start("Fernsehturm", (b.x0 + b.x1) * CityMap.CELL / 2 + 5.2f, 104.5f, (b.z0 + b.z1) * CityMap.CELL / 2);
        feld(m, 2300, 2500); feld(m, 4700, 1700); feld(m, 3500, 3900);
    }
    private void start(String name, float x, float y, float z) { Start s = new Start(); s.name = name; s.x = x; s.y = y; s.z = z; starts.add(s); }
    /** Eine Wiese für einen Ballon, möglichst eben und frei. */
    private void feld(CityMap m, float x, float z) {
        int cx = CityMap.cellOf(x), cz = CityMap.cellOf(z); for (int r = 0; r < 70; r++) for (int i = -r; i <= r; i++) for (int j = -r; j <= r; j += Math.abs(i) == r ? 1 : Math.max(1, 2 * r)) {
            boolean gut = true; float px = CityMap.cellCenter(cx + i), pz = CityMap.cellCenter(cz + j), h = m.boden(px, pz); for (int a = -2; a <= 2 && gut; a++) for (int b = -2; b <= 2; b++) { byte t = m.tile(cx + i + a, cz + j + b); if (t != CityMap.GRASS && t != CityMap.PARK || Math.abs(m.boden(px + a * 8, pz + b * 8) - h) > 1.2f || m.oben(px + a * 8, pz + b * 8, 1e6f) > -500) { gut = false; break; } }
            if (!gut || m.plaetze.belegt(px, pz, 9)) continue; m.plaetze.reserviere(Plaetze.platz("Ballon", px, pz, 0, 0, 0, 7, 7)); Ballon b = new Ballon(); b.nr = ballone.size; b.ausX = b.x = px; b.ausZ = b.z = pz; b.y = h; ballone.add(b); m.pois.add(new CityMap.PointOfInterest("landmark", "Ballonwiese", px + 4, pz)); return;
        }
    }

    // ---------------------------------------------------------------- Wingsuit
    /** Zehn Ringe die beste Richtung hinunter. Jeder liegt so hoch, dass man ihn im normalen Gleitflug erreicht und nirgends anstösst. */
    private Array<Vector3> kurs(Start s) {
        Array<Vector3> best = new Array<>(); float bw = -1e9f; for (int g = 0; g < 24; g++) for (int k = -1; k <= 1; k++) {
            Array<Vector3> a = new Array<>(); float r = g * MathUtils.PI2 / 24, x = s.x, z = s.z, y = s.y + 88, wert = 0; for (int i = 0; i < RINGE; i++) {
                float schritt = i == 0 ? 96 : 58; boolean frei = true; for (float q = 0; q < schritt; q += 8) { x += MathUtils.sin(r) * 8; z += MathUtils.cos(r) * 8; y -= 8 * .3f; r += k * .012f + MathUtils.sin(i * 1.3f) * .008f; if (!CityMap.inside(CityMap.cellOf(x), CityMap.cellOf(z)) || hoehe(x, z) > y - 9) { frei = false; break; } } if (!frei) break; a.add(new Vector3(x, y, z)); wert += 10 - Math.min(6, (y - hoehe(x, z)) * .04f); }
            if (wert > bw) { bw = wert; best = a; }
        } return best;
    }
    private float hoehe(float x, float z) { return Math.max(w.city.boden(x, z), w.city.oben(x, z, 1e6f)); }
    private void abspringen(Start s) {
        if (s.ringe == null) s.ringe = kurs(s); kurs = s; Player p = w.player; Vector3 r = s.ringe.size > 0 ? s.ringe.first() : v.set(s.x + 40, 0, s.z); p.yaw = MathUtils.atan2(r.x - s.x, r.z - s.z); p.pos.set(s.x + MathUtils.sin(p.yaw) * 1.5f, s.y + 2.2f, s.z + MathUtils.cos(p.yaw) * 1.5f); fliegt = true; tempo = 60; steig = 1.32f; kipp = 0; naechster = geschafft = 0; flugT = knappT = 0; w.camera.yaw = p.yaw; w.camera.pitch = .2f; w.camera.snapTo(w); kleiden(true); AudioSystem.play(w, "nitro", .9f); w.camera.shake(.35f);
        w.toast(s.ringe.size > 0 ? "Das Katapult schiesst dich hoch. Joystick lenkt, nach vorn heisst schneller. Flieg durch die Ringe." : "Joystick lenkt. Nach vorn heisst schneller, nach hinten fängst du ab.", 6, GOLD); w.controls.actionPressed = false;
    }
    /** Wird aus Player.update gerufen, vor dem Laufen. Wahr heisst: Ich bewege die Figur. */
    public static boolean steuern(GameWorld w, Player p, Controls c, float dt) { Luft l = get(w); if (l == null) return false; if (l.korb != null) { l.fahren(p, c, dt); return true; } if (!fliegt) return false; l.gleiten(p, c, Math.min(dt, .05f)); return true; }
    private void gleiten(Player p, Controls c, float dt) {
        if (p.dead || p.vehicle != null || w.city.fremd != null) { ende(); return; } flugT += dt; float mx = c.moveX, my = c.moveY; if (Math.abs(mx) < .06f) mx = 0;
        float soll = -.3f - (my > 0 ? .75f * my : .62f * my); if (tempo < 17) soll = Math.min(soll, -.42f); if (flugT < 1.75f) soll = 1.32f; steig += (soll - steig) * Math.min(1, dt * 2.6f); tempo += (-9.8f * MathUtils.sin(steig) - .0028f * tempo * tempo) * dt; tempo = MathUtils.clamp(tempo, 12, 62);
        kipp += (mx - kipp) * Math.min(1, dt * 4); p.yaw -= kipp * dt * 1.15f; w.camera.yaw = Character.lerpAngle(w.camera.yaw, p.yaw, Math.min(1, dt * 3.4f)); w.camera.pitch += (.16f - steig * .35f - w.camera.pitch) * Math.min(1, dt * 1.6f); w.camera.fovOffset += (tempo - 24) * .45f;
        float eben = MathUtils.cos(steig) * tempo; p.vel.set(MathUtils.sin(p.yaw) * eben, MathUtils.sin(steig) * tempo, MathUtils.cos(p.yaw) * eben); float weg = p.vel.len() * dt; int teile = Math.max(1, MathUtils.ceil(weg / .5f)); boolean an = false; for (int i = 0; i < teile; i++) { p.pos.mulAdd(p.vel, dt / teile); if (w.city.resolveCircle(p.pos, .5f, n)) { an = true; break; } }
        p.pos.x = MathUtils.clamp(p.pos.x, 20, CityMap.WORLD_SIZE - 20); p.pos.z = MathUtils.clamp(p.pos.z, 20, CityMap.WORLD_SIZE - 20); p.onGround = p.swimming = p.swimPose = false; neigung += (MathUtils.clamp(80 - steig * 50, 14, 100) - neigung) * Math.min(1, dt * 5); AudioSystem.triebwerk(Math.min(.3f, tempo * .005f));
        if (an) { w.camera.shake(.5f); AudioSystem.play(w, "crash", .8f); p.damage(tempo > 30 ? 60 : 25, null); schirm(p, "Autsch. Der Schirm geht auf."); return; }
        float g = w.groundHeight(p.pos.x, p.pos.z, p.pos.y), h = p.pos.y - g; if (h < 7 && flugT > 2) { if ((knappT += dt) > .8f) { knappT = -1.5f; w.addMoney(30, "Knapp"); } } else if (knappT > 0) knappT = 0;
        if (kurs.ringe != null && naechster < kurs.ringe.size) { Vector3 r = kurs.ringe.get(naechster); float vor = (r.x - p.pos.x) * MathUtils.sin(p.yaw) + (r.z - p.pos.z) * MathUtils.cos(p.yaw), d = r.dst(p.pos.x, p.pos.y + .5f, p.pos.z); if (d < 9.5f) { naechster++; geschafft++; w.addMoney(RINGLOHN, null); AudioSystem.play("kasse", .8f, .9f + geschafft * .06f); tempo = Math.min(58, tempo + 3); if (geschafft == kurs.ringe.size) { w.addMoney(ALLE, "Alle Ringe"); Achievements.gib(w, "Flughörnchen"); AudioSystem.play("erfolg", .9f, 1); } } else if (vor < -12) naechster++; }
        ch.blockcity.GameScreen gs = ch.blockcity.GameScreen.current; if (gs != null) gs.touch.fahrt = true; c.fire = false;
        p.claimAction("SCHIRM"); boolean auf = c.actionPressed || c.jump && flugT > .8f; c.actionPressed = false; if (auf || h < 5 + Math.max(0, -p.vel.y) * .75f && p.vel.y < -3 && flugT > 2.5f) schirm(p, null);
    }
    private void schirm(Player p, String text) { ende(); p.vel.scl(.35f); p.vel.y = Math.max(p.vel.y, -3); p.pos.y = Math.max(p.pos.y, w.groundHeight(p.pos.x, p.pos.z, p.pos.y + .5f) + .4f); AircraftSystem.get(w).schirm(); if (text != null) w.toast(text, 3, ROT); else if (geschafft > 0) w.toast(geschafft + " von " + kurs.ringe.size + " Ringen", 4, GOLD); }
    private void ende() { ch.blockcity.GameScreen gs = ch.blockcity.GameScreen.current; if (gs != null) gs.touch.fahrt = false; fliegt = false; neigung = 0; kleiden(false); }
    /** Körperneigung in Grad, damit die Figur waagrecht fliegt. */
    public static float neigung(GameWorld w) { Luft l = fliegt ? get(w) : null; return l == null ? 0 : l.neigung; }
    /** Seitenlage in Grad, für die Kurven. */
    public static float schraeg(GameWorld w) { Luft l = fliegt ? get(w) : null; return l == null ? 0 : l.kipp * 38; }
    private void kleiden(boolean ja) {
        ModelInstance i = ja ? w.player.instance : angezogen; if (i == null) return; Node t = i.getNode("torso"); if (t == null) return; for (int k = t.getChildCount() - 1; k >= 0; k--) if ("wsuit".equals(t.getChild(k).id)) t.removeChild(t.getChild(k)); angezogen = ja ? i : null; if (!ja) return;
        if (fluegel == null) { Bau b = new Bau(); for (int s = -1; s <= 1; s += 2) for (int e = 0; e < 2; e++) { b.farbe(e == 0 ? 0xe8562a : 0xc23c18); flach(b, s * .2f, .62f, -.02f, s * .86f, .5f, -.04f, s * .34f, -.55f, -.02f, s * .16f, -.1f, -.02f, e == 0); } b.farbe(0xf4f0e6); flach(b, -.12f, -.08f, -.02f, .12f, -.08f, -.02f, .3f, -.86f, -.03f, -.3f, -.86f, -.03f, true); flach(b, -.12f, -.08f, -.02f, .12f, -.08f, -.02f, .3f, -.86f, -.03f, -.3f, -.86f, -.03f, false); b.q(0x2a3038, 0, .4f, -.24f, .38f, .5f, .16f); fluegel = b.modell(Bau.matt()); }
        Node q = fluegel.nodes.first().copy(); q.id = "wsuit"; t.addChild(q);
    }
    private static void flach(Bau b, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz, boolean vorn) { if (vorn) b.viereck(ax, ay, az, bx, by, bz, cx, cy, cz, dx, dy, dz); else b.viereck(dx, dy, dz, cx, cy, cz, bx, by, bz, ax, ay, az); }

    // ---------------------------------------------------------------- Ballon
    /** Der Wind dreht mit der Höhe, alle vierzig Meter um etwa einen Viertel. Unten ist er schwach. */
    private void wind(float hoch, Vector3 aus) { float s = Math.max(0, hoch) / 42, a = 1.1f + s * 1.45f + .5f * MathUtils.sin(w.time * .01f), t = Math.min(15, 2.5f + hoch * .075f) * MathUtils.clamp(hoch / 5, 0, 1); aus.set(MathUtils.sin(a) * t, 0, MathUtils.cos(a) * t); }
    private void einsteigen(Ballon b) { korb = b; b.waerme = .5f; treffer = 0; zielDa = sackDa = false; w.player.vel.setZero(); AudioSystem.play(w, "door", .8f); w.toast("FEUER halten steigt, loslassen sinkt. In jeder Höhe weht der Wind anders.", 7, GOLD); w.camera.pitch = .3f; }
    private void knoepfe(boolean an) {
        ch.blockcity.GameScreen g = ch.blockcity.GameScreen.current; if (g == null) return; if (bFeuer == null || g.touch.get("feuerAn") != bFeuer) { bFeuer = g.touch.addButton("feuerAn", "FEUER", -.2f, .3f, .11f, TouchControls.FOOT); bSack = g.touch.addButton("sackAn", "ABWERFEN", -.46f, .16f, .075f, TouchControls.FOOT); }
        bFeuer.visible = bSack.visible = an; g.touch.fahrt = an; feuer = an && bFeuer.held; if (an && bSack.getippt) wurf = true;
    }
    private void fahren(Player p, Controls c, float dt) {
        Ballon b = korb; if (p.dead || p.vehicle != null) { korb = null; knoepfe(false); return; } knoepfe(true); boolean brennt = feuer || c.jump || c.fire; c.jump = c.fire = false; float grund = grund(b.x, b.z, b.y), hoch = b.y - w.city.boden(b.x, b.z); boolean amBoden = b.y - grund < .3f;
        b.waerme = MathUtils.clamp(b.waerme + (brennt ? .42f : -.1f) * dt, 0, 1); float soll = (b.waerme - .5f) * 14; soll = MathUtils.clamp(soll, -3.6f, 6.5f); if (hoch > 230) soll = Math.min(soll, -1); b.vy += (soll - b.vy) * Math.min(1, dt * 1.4f); wind(hoch, v); if (amBoden && b.vy < .3f) v.setZero(); b.dreh += dt * 3;
        float nx = b.x + v.x * dt, nz = b.z + v.z * dt, dort = grund(nx, nz, b.y); if (dort > b.y + .2f && b.y - grund < 60) { b.vy = Math.max(b.vy, 3); if (gruss <= 0) { gruss = 3; w.camera.shake(.25f); AudioSystem.play(w, "crash", .4f); } } else { b.x = MathUtils.clamp(nx, 60, CityMap.WORLD_SIZE - 60); b.z = MathUtils.clamp(nz, 60, CityMap.WORLD_SIZE - 60); }
        gruss -= dt; b.y += b.vy * dt; if (b.y < grund) { if (b.vy < -2.4f) { w.camera.shake(.3f); AudioSystem.play(w, "crash", .5f); } b.y = grund; b.vy = 0; }
        p.pos.set(b.x, b.y + .35f, b.z); p.vel.setZero(); p.onGround = true; p.swimming = p.swimPose = false; p.yaw = w.camera.yaw; if (brennt) AudioSystem.triebwerk(.35f); w.camera.fovOffset += 6;
        boolean ueberWasser = w.city.wasser(b.x, b.z) && w.groundHeight(b.x, b.z, b.y + 1) < 0; p.claimAction(hoch < 1.2f && !ueberWasser ? "AUSSTEIGEN" : hoch > 14 ? "ABSPRINGEN" : "ZU TIEF"); if (c.actionPressed) { c.actionPressed = false; if (hoch < 1.2f && !ueberWasser) { korb = null; knoepfe(false); p.pos.set(b.x + 2.4f, b.y + .1f, b.z); return; } if (hoch > 14) { korb = null; knoepfe(false); p.pos.set(b.x + 2.6f, b.y, b.z); p.onGround = false; p.vel.set(3, 1, 0); AircraftSystem.get(w).schirm(); return; } }
        if (!zielDa && hoch > 25) ziel(b, hoch); if (zielDa && (Vector3.dst(ziel.x, 0, ziel.z, b.x, 0, b.z) > 700)) zielDa = false; boolean wirft = wurf || c.reloadPressed; wurf = false; if (wirft && !sackDa) { sackDa = true; sack.set(b.x, b.y - .4f, b.z); sackV.set(v.x, b.vy, v.z); AudioSystem.play(w, "klack", .8f); }
        if (sackDa) { sackV.y -= 11 * dt; sack.mulAdd(sackV, dt); float g = hoehe(sack.x, sack.z); if (sack.y < g) { sackDa = false; AudioSystem.playAt("crash", sack, .5f); if (zielDa) { float d = Vector3.dst(ziel.x, 0, ziel.z, sack.x, 0, sack.z); int geld = d < 6 ? 500 : d < 14 ? 250 : d < 28 ? 100 : 0; if (geld > 0) { w.addMoney(geld, null); lohn = d < 6 ? "VOLLTREFFER  +" + geld : Math.round(d) + " M DANEBEN  +" + geld; treffer++; zielDa = false; AudioSystem.play(d < 6 ? "erfolg" : "kasse", .8f, 1); if (d < 6) Achievements.gib(w, "Vom Winde verweht"); } else lohn = Math.round(d) + " M DANEBEN"; lohnT = 3.5f; } } }
        if (lohnT > 0) lohnT -= dt;
    }
    private float grund(float x, float z, float y) { float o = w.city.oben(x, z, 1e6f), b = w.city.wasser(x, z) ? -.55f : w.city.boden(x, z); return o > b && o < y + 25 ? Math.max(o, b) : b; }
    /** Das nächste Kreuz liegt dort, wohin mich eine der Windschichten trägt. */
    private void ziel(Ballon b, float hoch) { for (int i = 0; i < 12; i++) { wind(MathUtils.random(20, 150), n); n.nor(); float d = MathUtils.random(170, 330), x = b.x + n.x * d, z = b.z + n.z * d; int cx = CityMap.cellOf(x), cz = CityMap.cellOf(z); if (!CityMap.inside(cx, cz) || w.city.wasser(x, z) || w.city.oben(x, z, 1e6f) > -500) continue; ziel.set(x, w.city.boden(x, z), z); zielDa = true; return; } }

    @Override public void update(GameWorld world, float dt) {
        Player p = w.player; if (korb != null || fliegt || p.dead || p.vehicle != null || w.city.fremd != null || w.city.keller != null || p.reachVehicle != null) return;
        for (Start s : starts) { float dx = p.pos.x - s.x, dz = p.pos.z - s.z; if (dx * dx + dz * dz < 2.6f * 2.6f && Math.abs(p.pos.y - s.y) < 2.5f) { p.claimAction("WINGSUIT"); if (w.controls.actionPressed) { w.controls.actionPressed = false; abspringen(s); } return; } }
        for (Ballon b : ballone) { float dx = p.pos.x - b.x, dz = p.pos.z - b.z, d = dx * dx + dz * dz; if (d < 3.4f * 3.4f && Math.abs(p.pos.y - b.y) < 2.5f) { p.claimAction("BALLON"); if (w.controls.actionPressed) { w.controls.actionPressed = false; einsteigen(b); } return; } if (d > 420 * 420 || b.y - w.city.boden(b.x, b.z) > 1) { if (d > 420 * 420) { b.x = b.ausX; b.z = b.ausZ; b.y = w.city.boden(b.x, b.z); b.vy = 0; } else { b.y = Math.max(grund(b.x, b.z, b.y), b.y - 3 * dt); } } }
    }

    // ---------------------------------------------------------------- Bild
    private static final int[][] STREIFEN = {{0xd8342a, 0xf6ead0, 0xf0b429}, {0x2a6ab8, 0xf6f6f2, 0x58b8e0}, {0x3a8c4e, 0xf4e8c0, 0xe07a2c}};
    private void modelle() {
        huelle = new ModelInstance[3]; for (int i = 0; i < 3; i++) { int[] f = STREIFEN[i]; Bau b = new Bau(); b.kugel((nx, ny, nz) -> { int k = (int) Math.floor((MathUtils.atan2(nx, nz) / MathUtils.PI2 + 1) * 12); return ny > .28f && ny < .5f ? f[2] : k % 2 == 0 ? f[0] : f[1]; }, 0, 15.2f, 0, 6.6f, 1.12f, 24, 12, -.62f); b.rohr(f[0], 0, 8.3f, 0, 1.7f, 10.8f, 5.1f, 24); b.rohr(0x3a2c24, 0, 8.05f, 0, 1.55f, 8.35f, 1.75f, 24); huelle[i] = new ModelInstance(b.modell(Bau.matt())); }
        Bau b = new Bau(); int h = 0x9a6a3a, d = 0x6e4826; b.q(d, 0, .15f, 0, 2.3f, .3f, 2.3f); for (int s = -1; s <= 1; s += 2) { for (int r = 0; r < 4; r++) b.q(r % 2 == 0 ? h : 0xb07e48, s * 1.1f, .42f + r * .24f, 0, .14f, .24f, 2.34f).q(r % 2 == 0 ? h : 0xb07e48, 0, .42f + r * .24f, s * 1.1f, 2.34f, .24f, .14f); b.q(0x3a2418, s * 1.1f, 1.32f, 0, .22f, .14f, 2.44f).q(0x3a2418, 0, 1.32f, s * 1.1f, 2.44f, .14f, .22f); for (int e = -1; e <= 1; e += 2) { b.q(0x2c2c30, s * 1.02f, 2.1f, e * 1.02f, .07f, 1.6f, .07f); seil(b, s * 1.02f, 2.9f, e * 1.02f, s * 1.15f, 8.1f, e * 1.15f); b.q(0xd8c8a0, s * 1.28f, .75f, e * .55f, .22f, .42f, .34f); } } b.q(0x2c2c30, 0, 2.9f, 0, 2.1f, .08f, .16f).q(0x2c2c30, 0, 2.9f, 0, .16f, .08f, 2.1f).q(0xc8ccd0, 0, 3.1f, 0, .5f, .4f, .5f); korbBild = new ModelInstance(b.modell(Bau.matt()));
        flamme = new ModelInstance(new Bau().rohr(0xffb040, 0, 0, 0, .3f, 1, 0, 6).rohr(0xfff0a0, 0, .02f, 0, .16f, .6f, 0, 6).modell(Bau.leuchten(.9f, .5f, .15f))); sackBild = new ModelInstance(new Bau().q(0xd8c8a0, 0, 0, 0, .4f, .55f, .4f).q(0x8a6a3a, 0, .32f, 0, .2f, .14f, .2f).modell(Bau.matt()));
        b = new Bau(); b.ort(0, 0, 0, 45).q(0xf03a2a, 0, .12f, 0, 9, .1f, 1.3f).q(0xf03a2a, 0, .125f, 0, 1.3f, .1f, 9).ort(); kreuz = new ModelInstance(b.modell(Bau.leuchten(.45f, .08f, .05f)));
        b = new Bau(); for (int i = 0; i < 6; i++) b.q(i % 2 == 0 ? 0x9a6a3a : 0x84582e, 0, .16f, -1.25f + i * .5f, 2.2f, .12f, .46f); b.q(0xe8562a, 0, .23f, 1.6f, 2.2f, .06f, .3f).q(0xc8ccd0, 0, .3f, .1f, 1.1f, .12f, 1.1f).q(0xf0b429, 0, .38f, .1f, .8f, .06f, .8f); b.q(0x6a4526, -1.3f, .9f, -1.1f, .12f, 1.8f, .12f).q(0x6a4526, 1.3f, .9f, -1.1f, .12f, 1.8f, .12f).q(0x12181f, 0, 1.75f, -1.1f, 2.8f, .62f, .1f); rampe = ch.blockcity.render.Glanz.draussen(new ModelInstance(b.modell(Bau.matt()))); ch.blockcity.world.Lichter l = new ch.blockcity.world.Lichter(); l.schrift("WINGSUIT", 0, 1.56f, -1.1f, .076f, 0xffa060); schrift = l.fertig();
    }
    private Array<ModelInstance> schrift;
    private static void seil(Bau b, float ax, float ay, float az, float bx, float by, float bz) { b.farbe(0x2c2c30); b.viereck(ax - .03f, ay, az, ax + .03f, ay, az, bx + .03f, by, bz, bx - .03f, by, bz); b.viereck(bx - .03f, by, bz, bx + .03f, by, bz, ax + .03f, ay, az, ax - .03f, ay, az); }
    @Override public void render3d(GameWorld world, RenderContext ctx) {
        if (w.city.fremd != null || w.city.keller != null) return; Vector3 c = ctx.cam.position; if (huelle == null) modelle();
        for (Ballon b : ballone) { if (Vector3.dst2(b.x, 0, b.z, c.x, 0, c.z) > ctx.viewDistance * ctx.viewDistance) continue; v.set(b.x, b.y + 10, b.z); if (!ctx.cam.frustum.sphereInFrustum(v, 14)) continue; float s = b == korb ? 1 : 1 + .006f * MathUtils.sin(w.time * 1.4f + b.nr), k = b == korb ? MathUtils.sin(w.time * .9f) * 1.2f : 0; huelle[b.nr % 3].transform.setToTranslation(b.x, b.y, b.z).rotate(0, 0, 1, k).rotate(0, 1, 0, b.dreh).scale(s, s, s); ctx.batch.render(huelle[b.nr % 3], ctx.env); korbBild.transform.setToTranslation(b.x, b.y, b.z).rotate(0, 0, 1, k); ctx.batch.render(korbBild, ctx.env); if (b == korb && (feuer || b.waerme > .52f)) { float f = 1.2f + 1.6f * b.waerme + .4f * MathUtils.sin(w.time * 31); flamme.transform.setToTranslation(b.x, b.y + 3.3f, b.z).scale(1, f, 1); ctx.batch.render(flamme, ctx.env); } ctx.batch.flush(); }
        if (sackDa) { sackBild.transform.setToTranslation(sack).rotate(1, 0, 0, w.time * 90); ctx.batch.render(sackBild, ctx.env); }
        for (Start s : starts) if (Vector3.dst2(s.x, s.y, s.z, c.x, c.y, c.z) < 90 * 90) { if (s.gierig == 0) { if (s.ringe == null) s.ringe = kurs(s); s.gierig = s.ringe.size == 0 ? .01f : MathUtils.atan2(s.ringe.first().x - s.x, s.ringe.first().z - s.z) * MathUtils.radiansToDegrees + .01f; } rampe.transform.setToTranslation(s.x, s.y, s.z).rotate(0, 1, 0, s.gierig); ctx.batch.render(rampe, ctx.env); for (ModelInstance m : schrift) { m.transform.set(rampe.transform); ctx.batch.render(m, ctx.env); } }
        MarkerRenderer mr = MarkerRenderer.get(); if (korb != null && zielDa) { kreuz.transform.setToTranslation(ziel); ctx.batch.render(kreuz, ctx.env); mr.groundRing(ctx, ziel.x, ziel.y, ziel.z, 14, GOLD); mr.pillar(ctx, ziel.x, ziel.y, ziel.z, .8f, 70, GOLD); }
        if (fliegt && kurs.ringe != null) for (int i = naechster; i < Math.min(kurs.ringe.size, naechster + 4); i++) { Vector3 r = kurs.ringe.get(i), q = i > 0 ? kurs.ringe.get(i - 1) : v.set(kurs.x, 0, kurs.z); mr.ring(ctx, r.x, r.y, r.z, MathUtils.atan2(r.x - q.x, r.z - q.z), 8, i == naechster ? GOLD : HELL); }
    }
    private static final String[] RICHTUNG = {"SÜDEN", "SÜDOSTEN", "OSTEN", "NORDOSTEN", "NORDEN", "NORDWESTEN", "WESTEN", "SÜDWESTEN"};
    private static String richtung(Vector3 q) { return RICHTUNG[(int) (((MathUtils.atan2(q.x, q.z) / MathUtils.PI2 + 1) * 8 + .5f) % 8)]; }
    @Override public void draw(GameWorld world, Hud hud) {
        if (w.paused || hud.hideHud || korb == null && !fliegt) return; float s = hud.scale, W = hud.W(); if (fliegt) { float h = w.player.pos.y - w.groundHeight(w.player.pos.x, w.player.pos.z, w.player.pos.y); Spass.tafel(hud, Math.round(tempo * 3.6f) + " KM/H   " + Math.round(h) + " M", kurs.ringe.size == 0 ? "FREIER FLUG" : "RING " + Math.min(naechster + 1, kurs.ringe.size) + " VON " + kurs.ringe.size + ", GESCHAFFT " + geschafft, GOLD); return; }
        Ballon b = korb; float hoch = b.y - w.city.boden(b.x, b.z); wind(Math.max(6, hoch), v); String hier = richtung(v); wind(hoch + 40, v); String oben = richtung(v); Spass.tafel(hud, Math.round(hoch) + " M   " + (b.vy > .4f ? "STEIGT" : b.vy < -.4f ? "SINKT" : "SCHWEBT") + "   WIND NACH " + hier, "40 M WEITER OBEN: NACH " + oben + (zielDa ? "    KREUZ: " + Math.round(Vector3.dst(ziel.x, 0, ziel.z, b.x, 0, b.z)) + " M" : ""), GOLD);
        if (lohnT > 0) hud.drawText(lohn, W / 2, hud.H() * .7f, 1.4f, GRUEN, 1);
        // Kompass: Pfeil für den Wind hier und für das Kreuz, von der Kamera aus gesehen
    }
    /** Nur für Tests. */
    public String debug(String a) { String[] q = a.split(":"); switch (q[0]) { case "anzug" -> { Start s = starts.get(Integer.parseInt(q[1])); w.player.pos.set(s.x, s.y + .05f, s.z); abspringen(s); return "[LUFT] " + s.name + " Ringe " + s.ringe.size; } case "hin" -> { Start s = starts.get(Integer.parseInt(q[1])); w.player.pos.set(s.x - 5, s.y + .5f, s.z - 3); w.player.yaw = w.camera.yaw = .8f; w.camera.snapTo(w); return "[LUFT] " + s.name; } case "ballon" -> { Ballon b = ballone.get(Integer.parseInt(q[1])); w.player.pos.set(b.x + 9, b.y + .1f, b.z + 9); w.player.yaw = w.camera.yaw = -2.35f; w.camera.snapTo(w); return "[LUFT] Ballon " + b.x + " " + b.z; } case "rein" -> einsteigen(ballone.get(Integer.parseInt(q[1]))); case "warm" -> { korb.waerme = Float.parseFloat(q[1]); korb.y += 60; } case "wurf" -> { if (zielDa && q.length > 1) { korb.x = ziel.x; korb.z = ziel.z; } wurf = true; } default -> { } } return "[LUFT] fliegt " + fliegt + " Ring " + naechster + "/" + geschafft + " Tempo " + tempo + " Ballon " + (korb == null ? "-" : korb.y + " vy " + korb.vy) + " Ziel " + zielDa + " Treffer " + treffer + " " + w.player.pos; }
    /** Der Autopilot der Tests lenkt zum nächsten Ring. */
    public void probe() { if (!fliegt || naechster >= kurs.ringe.size) return; Vector3 r = kurs.ringe.get(naechster); Player p = w.player; float a = MathUtils.atan2(r.x - p.pos.x, r.z - p.pos.z) - p.yaw; while (a > MathUtils.PI) a -= MathUtils.PI2; while (a < -MathUtils.PI) a += MathUtils.PI2; w.controls.moveX = MathUtils.clamp(-a * 3, -1, 1); float d = Vector3.dst(r.x, 0, r.z, p.pos.x, 0, p.pos.z), g = MathUtils.atan2(r.y - p.pos.y, Math.max(8, d)); w.controls.moveY = MathUtils.clamp((-.3f - g) * 2.2f, -1, 1); }
}
