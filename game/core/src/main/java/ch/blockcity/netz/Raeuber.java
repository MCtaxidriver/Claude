package ch.blockcity.netz;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Player;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.missions.MarkerRenderer;
import ch.blockcity.missions.Places;
import ch.blockcity.missions.VehicleSpawner;
import ch.blockcity.nav.Navigator;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/** Räuber und Polizei: Ein Team holt vier Beuten und bringt sie ins Versteck, das andere jagt. Danach wird getauscht, zwei Runden, am Schluss die Rangliste. */
public final class Raeuber implements GameSystem, Hud.Overlay {
    private static final float ZEIT = 210; private static final int BEUTEN = 4; private static final Color BLAU = new Color(.35f, .65f, 1, 1), ROT = new Color(1, .45f, .3f, 1), GOLD = new Color(1, .85f, .3f, 1), GRUEN = new Color(.4f, 1, .5f, 1);
    private final GameWorld w; public boolean laeuft; private int runde, letzte = -99; private float zeit, start, halten, sperre, zeigen; private final Vector3 versteck = new Vector3(), v = new Vector3();
    /** Beute: Ort und Zustand. 0 liegt da, sonst trägt sie Spieler n, -1 ist im Versteck. */
    private final Vector3[] beute = new Vector3[BEUTEN]; private final int[] wer = new int[BEUTEN]; private final String[] was = new String[BEUTEN];
    /** Punkte pro Mannschaft: A sind die, die zuerst Räuber waren. */
    private final int[] punkte = new int[2]; private String[] schluss; private float schlussT; private Vehicle auto; private final java.util.HashMap<Integer, Integer> gruppe = new java.util.HashMap<>();
    public static Raeuber get(GameWorld w) { return w.system(Raeuber.class); }
    public Raeuber(GameWorld w) { this.w = w; for (int i = 0; i < BEUTEN; i++) beute[i] = new Vector3(); }
    private int ich() { return Netz.inst.ich; }
    private boolean raeuber(int nr) { return (gruppe.getOrDefault(nr, 0) + runde) % 2 == 0; }
    private boolean binRaeuber() { return raeuber(ich()); }

    // ---------------------------------------------------------------- Start und Ende
    public void starten() {
        if (!Netz.zusammen() || laeuft) return; StringBuilder b = new StringBuilder("RS|0"); Array<CityMap.PointOfInterest> gut = new Array<>(); Vector3 p = w.player.pos;
        for (float weit = 700; gut.size < BEUTEN + 1 && weit < 4000; weit += 400) { gut.clear(); for (CityMap.PointOfInterest o : w.city.pois) if (o.name != null && o.pos.y < 6 && o.pos.dst(p) < weit && o.pos.dst(p) > 90 && !CityMap.roadTile(w.city.tileAt(o.pos.x, o.pos.z)) && w.city.tileAt(o.pos.x, o.pos.z) != CityMap.WATER) { boolean nah = false; for (CityMap.PointOfInterest q : gut) nah |= q.pos.dst(o.pos) < 90; if (!nah) gut.add(o); } } if (gut.size < BEUTEN + 1) { w.toast("Hier gibt es zu wenig zu holen. Geht in die Stadt.", 3, ROT); return; }
        gut.shuffle(); for (int i = 0; i <= BEUTEN; i++) { Places.nearestWalkable(w.city, gut.get(i).pos.x, gut.get(i).pos.z, v); b.append('|').append(Math.round(v.x)).append('|').append(Math.round(v.z)).append('|').append(i == BEUTEN ? "Versteck" : gut.get(i).name.replace('|', ' ')); }
        Array<Integer> alle = new Array<>(); alle.add(ich()); for (Mitspieler m : Netz.inst.leute) alle.add(m.nr); alle.shuffle(); b.append('|'); for (int i = 0; i < alle.size; i++) b.append(i > 0 ? "," : "").append(alle.get(i)).append(':').append(i % 2); String s = b.toString(); Netz.inst.sende(s); lies(null, ("0|" + s).split("\\|", -1));
    }
    public void stoppen() { if (!laeuft) return; Netz.inst.sende("RX"); fertig(true); }
    private void rundeStarten() {
        ruhe.clear(); zeit = ZEIT; start = 5; halten = 0; sperre = 0; java.util.Arrays.fill(wer, 0); laeuft = true; schluss = null; Player p = w.player; boolean r = binRaeuber(); ch.blockcity.police.WantedSystem.clear(w); w.toast(r ? "RUNDE " + (runde + 1) + ": DU BIST RÄUBER. Hol die Beute und bring sie ins Versteck." : "RUNDE " + (runde + 1) + ": DU BIST POLIZEI. Fahr hin, halte sie auf.", 6, r ? ROT : BLAU); AudioSystem.play("gong", .8f, 1.1f);
        if (p.vehicle == null || p.vehicle == auto) { if (p.vehicle != null) p.exitVehicle(w); if (auto != null) auto.removed = true; v.set(r ? versteck : beute[MathUtils.random(BEUTEN - 1)]); Places.nearestRoad(w.city, v.x + MathUtils.random(-30, 30), v.z + MathUtils.random(-30, 30), v); p.pos.set(v.x, w.groundHeight(v.x, v.z, 9), v.z); auto = VehicleSpawner.spawnCar(w, r ? "sports" : "police", v.x, v.z, Places.roadYaw(w.city, v.x, v.z), null); if (auto != null) { auto.dienst = true; p.enterVehicle(w, auto); } w.camera.snapTo(w); } letzte = -99;
    }
    private void fertig(boolean abbruch) {
        laeuft = false; Navigator g = Navigator.get(w); if (g != null) g.clearWaypoint(); if (auto != null) auto.dienst = false; if (abbruch) { w.toast("Räuber und Polizei abgebrochen", 3); return; }
        int meine = gruppe.getOrDefault(ich(), 0), a = punkte[meine], b = punkte[1 - meine]; String erg = a > b ? "GEWONNEN" : a < b ? "VERLOREN" : "UNENTSCHIEDEN"; schluss = new String[]{erg, "DEIN TEAM " + a + ", DIE ANDEREN " + b}; schlussT = 9; AudioSystem.play(a >= b ? "erfolg" : "gescheitert", .9f, 1); w.addMoney(a > b ? 3000 : a == b ? 1500 : 800, "Räuber und Polizei");
        merke(Netz.inst.meinName(), a > b); for (Mitspieler m : Netz.inst.leute) if (gruppe.containsKey(m.nr)) { int q = gruppe.get(m.nr); merke(m.name, punkte[q] > punkte[1 - q]); }
    }

    // ---------------------------------------------------------------- Rangliste, bleibt auf diesem Gerät
    private static void merke(String name, boolean sieg) { var p = Netz.prefs(); if (p == null) return; String[] z = p.getString("rang-" + name, "0,0").split(","); p.putString("rang-" + name, (Integer.parseInt(z[0]) + (sieg ? 1 : 0)) + "," + (Integer.parseInt(z[1]) + 1)); p.flush(); }
    /** Name, Siege, Spiele, sortiert nach Siegen. */
    public static Array<String[]> rangliste() { Array<String[]> a = new Array<>(); var p = Netz.prefs(); if (p != null) for (var e : p.get().entrySet()) if (e.getKey().startsWith("rang-")) { String[] z = String.valueOf(e.getValue()).split(","); if (z.length == 2) a.add(new String[]{e.getKey().substring(5), z[0], z[1]}); } a.sort((x, y) -> Integer.parseInt(y[1]) != Integer.parseInt(x[1]) ? Integer.parseInt(y[1]) - Integer.parseInt(x[1]) : Integer.parseInt(x[2]) - Integer.parseInt(y[2])); return a; }

    // ---------------------------------------------------------------- Netz
    /** RS Start, RB Beute i gehört n, RF gefasst n, RN nächste Runde, RX Abbruch. */
    void lies(Mitspieler m, String[] p) {
        switch (p[1]) {
            case "RS" -> { for (int i = 0; i < BEUTEN; i++) { beute[i].set(Netz.f(p[3 + i * 3]), 0, Netz.f(p[4 + i * 3])); beute[i].y = w.city.boden(beute[i].x, beute[i].z); was[i] = p[5 + i * 3]; } int k = 3 + BEUTEN * 3; versteck.set(Netz.f(p[k]), 0, Netz.f(p[k + 1])); versteck.y = w.city.boden(versteck.x, versteck.z); gruppe.clear(); for (String s : p[k + 3].split(",")) { String[] q = s.split(":"); gruppe.put(Integer.parseInt(q[0]), Integer.parseInt(q[1])); } punkte[0] = punkte[1] = 0; runde = 0; if (gruppe.containsKey(ich())) rundeStarten(); }
            case "RB" -> { if (!laeuft) return; setze(Integer.parseInt(p[2]), Integer.parseInt(p[3]), m == null ? ich() : m.nr); }
            case "RF" -> { if (laeuft) gefasst(Integer.parseInt(p[2]), m == null ? ich() : m.nr); }
            case "RN" -> { if (laeuft) naechste(); }
            case "RX" -> { if (laeuft) fertig(true); }
            default -> { }
        }
    }
    private void setze(int i, int n, int von) {
        if (i < 0 || i >= BEUTEN || wer[i] == n) return; wer[i] = n; String name = von == ich() ? "Du" : Netz.inst.nameVon(von); if (n == -1) { punkte[gruppe.getOrDefault(von, 0)]++; w.toast(name + (von == ich() ? " hast" : " hat") + " eine Beute ins Versteck gebracht!", 4, ROT); AudioSystem.play("kasse", .9f, 1); } else if (n > 0) { w.toast(name + (von == ich() ? " hast" : " hat") + " geplündert: " + was[i], 4, GOLD); AudioSystem.play("fahndung", .5f, 1); } letzte = -99;
    }
    /** Bis wann ein Gefasster Ruhe hat: acht Sekunden Zelle und acht Sekunden Vorsprung. */
    private final java.util.HashMap<Integer, Float> ruhe = new java.util.HashMap<>();
    private void gefasst(int nr, int von) {
        if (w.time < ruhe.getOrDefault(nr, -1f)) return; ruhe.put(nr, w.time + 16);
        punkte[gruppe.getOrDefault(von, 1)]++; for (int i = 0; i < BEUTEN; i++) if (wer[i] == nr) wer[i] = 0; letzte = -99; w.toast((von == ich() ? "Du hast " : Netz.inst.nameVon(von) + " hat ") + (nr == ich() ? "dich" : Netz.inst.nameVon(nr)) + " gefasst!", 4, BLAU); AudioSystem.play("pfeife", .8f, 1);
        if (nr == ich()) { sperre = 8; Player p = w.player; if (p.vehicle != null) p.exitVehicle(w); Places.nearestRoad(w.city, versteck.x + 40, versteck.z, v); p.pos.set(v.x, w.groundHeight(v.x, v.z, 9), v.z); p.vel.setZero(); w.camera.snapTo(w); }
    }
    private void naechste() { if (runde == 0) { runde = 1; w.toast("Seitenwechsel!", 4, GOLD); rundeStarten(); } else fertig(false); }
    private void sende(String s) { Netz.inst.sende(s); lies(null, ("0|" + s).split("\\|", -1)); }

    @Override public void update(GameWorld world, float dt) {
        if (schlussT > 0) schlussT -= dt; if (!laeuft) return; if (!Netz.zusammen()) { fertig(true); return; } Player p = w.player; if (w.wantedLevel > 0) ch.blockcity.police.WantedSystem.clear(w); if (start > 0) { start -= dt; if (!binRaeuber()) halt(p); return; } zeit -= dt;
        int offen = 0; for (int i = 0; i < BEUTEN; i++) if (wer[i] != -1) offen++; if ((zeit <= 0 || offen == 0) && Netz.inst.fuehre()) { sende("RN"); return; } if (zeit < -6) { naechste(); return; } if (sperre > 0) { sperre -= dt; halt(p); return; } if (p.dead) return;
        if (binRaeuber()) {
            int hab = 0; for (int n : wer) if (n == ich()) hab++; boolean an = false; if (hab < 2) for (int i = 0; i < BEUTEN; i++) if (wer[i] == 0 && nah(beute[i], 5) && p.vehicle == null) { an = true; if ((halten += dt / 4) >= 1) { halten = 0; sende("RB|" + i + "|" + ich()); } break; } if (!an) halten = Math.max(0, halten - dt);
            if (hab > 0 && nah(versteck, 9)) for (int i = 0; i < BEUTEN; i++) if (wer[i] == ich()) { sende("RB|" + i + "|-1"); break; }
        } else {
            boolean an = false; for (Mitspieler m : Netz.inst.leute) { if (!gruppe.containsKey(m.nr) || !raeuber(m.nr) || m.dead || w.time < ruhe.getOrDefault(m.nr, -1f)) continue; float r = (p.vehicle != null ? p.vehicle.length * .5f : .5f) + (m.geist != null ? m.geist.length * .5f : .5f) + 2.2f; if (m.pos.dst2(p.pos) < r * r) { an = true; if ((halten += dt / 1.4f) >= 1) { halten = 0; sende("RF|" + m.nr); } break; } } if (!an) halten = Math.max(0, halten - dt * .7f);
        }
        if ((zeigen -= dt) <= 0) { zeigen = 2; ziel(); }
    }
    private void halt(Player p) { p.vel.setZero(); w.controls.moveX = w.controls.moveY = 0; if (p.vehicle != null) { p.vehicle.speed = 0; p.vehicle.vel.setZero(); } }
    private boolean nah(Vector3 q, float r) { float dx = q.x - w.player.pos.x, dz = q.z - w.player.pos.z; return dx * dx + dz * dz < r * r; }
    /** Der Wegweiser zeigt Räubern die nächste Beute oder das Versteck, der Polizei die Räuber mit Beute, sonst die nächste offene Beute. */
    private void ziel() {
        Vector3 b = null; String n = ""; float bd = 1e18f; int k = 0; if (binRaeuber()) { int hab = 0, da = 0; for (int q : wer) { if (q == ich()) hab++; if (q == 0) da++; } if (hab == 2 || hab > 0 && da == 0) { b = versteck; n = "Versteck"; k = 9; } } else for (Mitspieler m : Netz.inst.leute) for (int i = 0; i < BEUTEN; i++) if (wer[i] == m.nr) { b = m.pos; n = m.name; k = -1; }
        if (b == null) for (int i = 0; i < BEUTEN; i++) if (wer[i] == 0) { float d = beute[i].dst2(w.player.pos); if (d < bd) { bd = d; b = beute[i]; n = was[i]; k = i; } } if (b == null || k == letzte && k >= 0) return; letzte = k; Navigator g = Navigator.get(w); if (g != null) { g.setWaypoint(b.x, b.z, n); g.refresh(w); }
    }
    @Override public void render3d(GameWorld world, RenderContext ctx) {
        if (!laeuft || w.city.fremd != null) return; MarkerRenderer mr = MarkerRenderer.get(); for (int i = 0; i < BEUTEN; i++) if (wer[i] == 0) { mr.pillar(ctx, beute[i].x, beute[i].y, beute[i].z, 1.2f, 60, GOLD); mr.groundRing(ctx, beute[i].x, beute[i].y, beute[i].z, 5, GOLD); mr.moneyBag(ctx, beute[i].x, beute[i].y + .4f, beute[i].z, w.time); }
        if (binRaeuber()) { mr.pillar(ctx, versteck.x, versteck.y, versteck.z, 1.6f, 80, GRUEN); mr.groundRing(ctx, versteck.x, versteck.y, versteck.z, 9, GRUEN); } for (Mitspieler m : Netz.inst.leute) if (gruppe.containsKey(m.nr)) { mr.arrow(ctx, m.pos.x, m.pos.y + 3.2f, m.pos.z, .8f, raeuber(m.nr) ? ROT : BLAU); }
    }
    @Override public void draw(GameWorld world, Hud hud) {
        float W = hud.W(), H = hud.H(), s = hud.scale; if (schluss != null && schlussT > 0 && !w.paused) { hud.box(W * .25f, H * .4f, W * .5f, H * .26f, .05f, .07f, .12f, .9f); hud.drawText(schluss[0], W / 2, H * .62f, 2, GOLD, 1); hud.drawText(schluss[1], W / 2, H * .49f, 1, Color.WHITE, 1); }
        if (!laeuft || w.paused || hud.hideHud || ch.blockcity.activities.PhoneHud.istOffen()) return; boolean r = binRaeuber(); float bw = 300 * s, bx = W / 2 - bw / 2, by = H * .05f; int m = gruppe.getOrDefault(ich(), 0), t = Math.max(0, MathUtils.ceil(zeit)); hud.box(bx, by, bw, 42 * s, r ? .3f : .06f, .09f, r ? .08f : .3f, .88f);
        hud.drawText(r ? "RÄUBER" : "POLIZEI", bx + 10 * s, by + 32 * s, 1, r ? ROT : BLAU, 0); hud.drawText(t / 60 + ":" + (t % 60 < 10 ? "0" : "") + t % 60, W / 2, by + 32 * s, 1, Color.WHITE, 1); hud.drawText(punkte[m] + " ZU " + punkte[1 - m], bx + bw - 10 * s, by + 32 * s, 1, GOLD, 2); hud.box(bx + 10 * s, by + 7 * s, bw - 20 * s, 6 * s, .2f, .23f, .3f, 1); hud.box(bx + 10 * s, by + 7 * s, (bw - 20 * s) * MathUtils.clamp(halten, 0, 1), 6 * s, 1, .85f, .3f, 1);
        String x = start > 0 ? "START IN " + MathUtils.ceil(start) : sperre > 0 ? "IN DER ZELLE: " + MathUtils.ceil(sperre) + " S" : r ? "ZU FUSS IN DEN GOLDENEN KREIS, DANN ZUM GRÜNEN VERSTECK" : "BLEIB NAH AN EINEM RÄUBER, BIS DER BALKEN VOLL IST"; hud.drawText(x, W / 2, by + 56 * s, .72f, Color.WHITE, 1);
    }
    /** Nur für Tests. */
    public String debug(String a) { if (a.equals("start")) starten(); else if (a.equals("beute")) { w.player.exitVehicle(w); for (int i = 0; i < BEUTEN; i++) if (wer[i] == 0) { w.player.pos.set(beute[i]); break; } } else if (a.equals("heim")) w.player.pos.set(versteck); else if (a.equals("jag")) { for (Mitspieler m : Netz.inst.leute) if (raeuber(m.nr)) { if (w.player.vehicle != null) w.player.exitVehicle(w); w.player.pos.set(m.pos).add(1.5f, 0, 0); } } else if (a.equals("ende")) zeit = .5f; return "[RAEUBER] " + a + " laeuft=" + laeuft + " runde=" + runde + " raeuber=" + (laeuft && binRaeuber()) + " wer=" + java.util.Arrays.toString(wer) + " punkte=" + punkte[0] + ":" + punkte[1] + " zeit=" + Math.round(zeit); }
}
