package ch.blockcity.vehicles;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.RoadNetwork;
import ch.blockcity.entity.Car;
import ch.blockcity.input.Controls;
import ch.blockcity.input.TouchControls;
import ch.blockcity.nav.Navigator;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;

/** Autopilot im Superauto: Das Auto hängt wie auf Schienen in der Strassenmitte und folgt dem GPS. Gas und Bremse stellen nur das Tempo ein. Ohne Ziel fährt es geradeaus, Lenken wählt die nächste Abzweigung. */
public final class Autopilot implements GameSystem {
    private static final Color TUERKIS = new Color(.4f, .95f, 1, 1), GELB = new Color(1, .85f, .3f, 1);
    /** Halbe Länge, über die ich Ecken runde, und so weit plane ich voraus. */
    private static final float RUND = 7, VORAUS = 60; private static final int MAX = 64;
    private final GameWorld w; private Car auto; private boolean an; private float s, wunsch, rein, zx, zz, stoppS = -1; private boolean ziel;
    /** Geplante Kanten: Index 0 liegt hinter mir, auf 1 fahre ich. */
    private final int[] kante = new int[MAX], richtung = new int[MAX], knoten = new int[ch.blockcity.city.CityMap.SIZE * 2]; private int n;
    private final RoadNetwork.Hit h = new RoadNetwork.Hit(), ende = new RoadNetwork.Hit(); private float px, pz, lenk; private int wahl; private TouchControls.TouchButton knopf;

    public static Autopilot get(GameWorld w) { return w.system(Autopilot.class); }
    public Autopilot(GameWorld w) { this.w = w; }
    /** Fährt dieses Auto gerade auf Schienen? Dann stösst es mit niemandem zusammen. */
    public static boolean faehrt(Car c) { GameWorld w = c.world; Autopilot a = w == null ? null : get(w); return a != null && a.an && a.auto == c; }
    private RoadNetwork netz() { return w.city.roads; }

    public void umschalten() {
        if (an) { aus("Autopilot aus", GELB); return; }
        if (!(w.player.vehicle instanceof Car c) || c.type == null || !c.type.id.equals(VehicleType.SUPER) || c.exploded) return; if (!netz().nearestEdgePoint(c.pos.x, c.pos.z, 45, h)) { w.toast("Autopilot: Hier ist keine Strasse", 3, GELB); return; }
        auto = c; int e = h.edge, d = c.forwardX() * h.tx + c.forwardZ() * h.tz >= 0 ? 0 : 1; s = d == 0 ? h.s : netz().eLen[e] - h.s; suchZiel();
        // Liegt das Ziel klar hinter mir, wende ich gleich
        if (ziel && e != ende.edge) { float vor = netz().eLen[e] - s + weg(nach(e, d)), zurueck = s + weg(nach(e, 1 - d)); if (zurueck + 40 < vor) { d = 1 - d; s = netz().eLen[e] - s; } } else if (ziel) { float es = d == 0 ? ende.s : netz().eLen[e] - ende.s; if (es < s - 4) { d = 1 - d; s = netz().eLen[e] - s; } }
        kante[0] = kante[1] = e; richtung[0] = richtung[1] = d; n = 2; an = true; rein = 0; px = c.pos.x; pz = c.pos.z; wunsch = Math.max(22, c.speed); c.slip = 0; AudioSystem.play(w, "schloss_ok", .8f); w.toast(ziel ? "Autopilot: folgt dem GPS. Gas und Bremse stellen das Tempo" : "Autopilot: kein Ziel, ich bleibe auf der Strasse. Lenken wählt die Abzweigung", 4, TUERKIS);
    }
    private void aus(String text, Color f) { an = false; if (text != null) w.toast(text, 2.5f, f); if (auto != null) auto.slip = 0; auto = null; }
    private int nach(int e, int d) { return d == 0 ? netz().eTo[e] : netz().eFrom[e]; }
    private float laenge(int[] k, int m) { float l = 0; for (int i = 0; i + 1 < m; i++) { int e = netz().edgeBetween(k[i], k[i + 1]); if (e >= 0) l += netz().eLen[e]; } return l; }
    /** Weg vom Knoten bis zum Ziel in Metern. */
    private float weg(int von) { float b = 1e9f; for (int k = 0; k < 2; k++) { int m = netz().route(von, k == 0 ? netz().eFrom[ende.edge] : netz().eTo[ende.edge], knoten); if (m > 0) b = Math.min(b, laenge(knoten, m) + (k == 0 ? ende.s : netz().eLen[ende.edge] - ende.s)); } return b; }
    private void suchZiel() { Navigator g = Navigator.get(w); boolean da = g != null && g.active; if (da && netz().nearestEdgePoint(g.tx, g.tz, 260, ende)) { ziel = true; zx = g.tx; zz = g.tz; } else ziel = false; }

    /** Hängt die nächste Kante an. */
    private boolean weiter() {
        int e = kante[n - 1], d = richtung[n - 1], k = nach(e, d), best = -1; if (n >= MAX) return false; RoadNetwork r = netz();
        if (ziel) {
            if (e == ende.edge && n > 2) return false; if (r.eFrom[ende.edge] == k || r.eTo[ende.edge] == k) best = ende.edge;
            else { int m0 = r.route(k, r.eFrom[ende.edge], knoten); float a = m0 > 1 ? laenge(knoten, m0) + ende.s : 1e9f; int k0 = m0 > 1 ? knoten[1] : -1; int m1 = r.route(k, r.eTo[ende.edge], knoten); float b = m1 > 1 ? laenge(knoten, m1) + r.eLen[ende.edge] - ende.s : 1e9f; int k1 = m1 > 1 ? knoten[1] : -1; int q = a <= b ? k0 : k1; if (q >= 0) best = r.edgeBetween(k, q); }
        }
        if (best < 0) { // geradeaus, oder dorthin, wohin ich lenke
            r.sample(e, d, r.eLen[e], h); float tx = h.tx, tz = h.tz, bw = -9;
            for (int i = 0; i < r.degree(k); i++) { int f = r.edgeAt(k, i); if (f == e && r.degree(k) > 1 || r.strecke(f)) continue; r.sample(f, r.eFrom[f] == k ? 0 : 1, 1, h); float ge = tx * h.tx + tz * h.tz, re = tz * -h.tx + tx * h.tz, v = wahl == 0 ? ge : ge * .3f + re * wahl; if (f == e) v = -5; if (v > bw) { bw = v; best = f; } } wahl = 0;
        }
        if (best < 0) return false; kante[n] = best; richtung[n] = r.eFrom[best] == k ? 0 : 1; if (best == e) richtung[n] = 1 - d; n++; return true;
    }
    /** Punkt auf der Linie, m Meter vor mir. */
    private void linie(float m) {
        float q = s + m; int i = 1; RoadNetwork r = netz(); if (q < 0) { i = 0; q += r.eLen[kante[0]]; if (kante[0] == kante[1] && richtung[0] == richtung[1]) { i = 1; q = 0; } } while (q > r.eLen[kante[i]] && i < n - 1) { q -= r.eLen[kante[i]]; i++; } r.sample(kante[i], richtung[i], MathUtils.clamp(q, 0, r.eLen[kante[i]]), h);
    }
    private void rund(float m, float[] o) { float x = 0, z = 0; for (int i = -3; i <= 3; i++) { linie(m + i * RUND / 3); x += h.x; z += h.z; } o[0] = x / 7; o[1] = z / 7; }
    private final float[] a = new float[2], b = new float[2], c0 = new float[2];

    /** Fährt das Auto, wenn der Autopilot an ist. */
    public boolean fahre(Car c, Controls c1, float dt) {
        if (!an || c != auto) return false; if (c.exploded || w.city.fremd != null) { aus(null, GELB); return false; } dt = Math.min(dt, .1f); RoadNetwork r = netz(); Navigator g = Navigator.get(w);
        boolean neu = g != null && g.active != ziel && !(ziel && !g.active) || ziel && g.active && Math.hypot(g.tx - zx, g.tz - zz) > 12; if (neu) { suchZiel(); n = 2; } if (Math.abs(c1.moveX) > .4f && !ziel) { int q = c1.moveX > 0 ? 1 : -1; if (q != wahl) { wahl = q; float l = r.eLen[kante[1]] - s; if (l > RUND + 2) n = 2; } }
        // Tempo wie ein Tempomat: Gas erhöht, Bremse senkt, sonst bleibt es
        float max = c.maxSpeed * ch.blockcity.activities.Faehigkeiten.fahrer(); if (c1.moveY > .05f) wunsch = Math.min(max, Math.max(wunsch, c.speed) + 26 * dt * c1.moveY); else if (c1.moveY < -.05f || c1.brake) wunsch = Math.max(0, Math.min(wunsch, c.speed) - (c1.brake ? 80 : 48) * dt);
        float soll = wunsch, rest = 1e9f; float plan = r.eLen[kante[1]] - s; for (int i = 2; i < n; i++) plan += r.eLen[kante[i]]; float brems = c.speed * c.speed / 100 + VORAUS; while (plan < brems && weiter()) plan += r.eLen[kante[n - 1]];
        if (ziel) { float bis = -s; for (int i = 1; i < n; i++) { if (kante[i] == ende.edge) { float es = richtung[i] == 0 ? ende.s : r.eLen[ende.edge] - ende.s; if (i > 1 || es > s - 3) { rest = bis + es; break; } } bis += r.eLen[kante[i]]; } } else if (plan < brems) rest = plan - 2;
        if (rest < 1e8f) soll = Math.min(soll, (float) Math.sqrt(Math.max(0, rest - 1) * 2 * 42)); c.speed += MathUtils.clamp(soll - c.speed, -75 * dt, c.accel * 1.5f * dt); if (rest < 4 && c.speed < 7) { c.speed = 0; Navigator q = g; if (ziel && q != null && q.isWp) q.clearWaypoint(); aus(ziel ? "Autopilot: Ziel erreicht. Bitte aussteigen, das Auto wartet" : "Autopilot: Hier endet die Strasse", TUERKIS); return true; }
        s += Math.max(0, c.speed) * dt; while (s > r.eLen[kante[1]] && n > 2) { s -= r.eLen[kante[1]]; System.arraycopy(kante, 1, kante, 0, n - 1); System.arraycopy(richtung, 1, richtung, 0, n - 1); n--; } s = Math.min(s, r.eLen[kante[1]]);
        rund(0, a); rund(-1.6f, b); rund(2.2f, c0); rein = Math.min(1, rein + dt * 1.5f); float k = rein * rein * (3 - 2 * rein), ox = c.pos.x, oz = c.pos.z; px += (a[0] - px) * k; pz += (a[1] - pz) * k; if (rein >= 1) { px = a[0]; pz = a[1]; }
        c.pos.x = px; c.pos.z = pz; c.pos.y = w.groundHeight(px, pz, c.pos.y + .6f); float yaw = Math.abs(c0[0] - b[0]) + Math.abs(c0[1] - b[1]) < .05f ? c.yaw : MathUtils.atan2(c0[0] - b[0], c0[1] - b[1]), alt = c.yaw; c.yaw = rein >= 1 ? yaw : ch.blockcity.entity.Character.lerpAngle(c.yaw, yaw, Math.min(1, 6 * dt)); c.slip = 0; c.stAir = false; float dd = c.yaw - alt; while (dd > MathUtils.PI) dd -= MathUtils.PI2; while (dd < -MathUtils.PI) dd += MathUtils.PI2; lenk = MathUtils.clamp(-dd / Math.max(dt, .001f), -1, 1); if (dt > 0) c.vel.set((c.pos.x - ox) / dt, 0, (c.pos.z - oz) / dt); return true;
    }
    public float lenkung() { return lenk; } public boolean an() { return an; }
    /** Für Tests: Abstand zur Mittellinie. */
    public float abstand() { return netz().nearestEdgePoint(auto == null ? w.player.pos.x : auto.pos.x, auto == null ? w.player.pos.z : auto.pos.z, 60, h) ? h.dist : -1; }

    @Override public void update(GameWorld world, float dt) { if (an && w.player.vehicle != auto) aus(null, GELB); var in = com.badlogic.gdx.Gdx.input; if (w.player.vehicle != null && (knopf != null && knopf.visible && knopf.getippt || in != null && in.isKeyJustPressed(com.badlogic.gdx.Input.Keys.O))) umschalten(); }
    public static void install(GameScreen g) {
        Autopilot a = get(g.world); a.knopf = g.touch.addButton("autopilot", "AUTOPILOT", -.44f, .56f, .068f, TouchControls.VEHICLE); a.knopf.visible = false;
        g.hud.overlays.add(new Hud.Overlay() { @Override public void draw(GameWorld w, Hud hud) { a.knopf.visible = w.player.vehicle instanceof Car c && c.type != null && c.type.id.equals(VehicleType.SUPER) && !c.exploded; a.knopf.progress = a.an ? 1 : 0; if (!a.an || w.paused || hud.hideHud) return; hud.begin(); hud.drawText("AUTOPILOT " + Math.round(a.wunsch * 3.6f) + " KM/H" + (a.ziel ? ", GPS" : ""), hud.W() / 2, hud.H() * .12f, .9f, TUERKIS, 1); } });
    }
}
