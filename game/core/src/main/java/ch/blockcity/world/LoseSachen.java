package ch.blockcity.world;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.city.Mobiliar;
import ch.blockcity.city.Moebel;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Player;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.render.CityRenderer;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.weltraum.Bau;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Quaternion;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.IntMap;

/**
 * Bänke, Kübel, Veloständer, Hydranten, Laternen, Ampeln und Sonnenschirme stehen nur lose da. Fährt ein Auto hinein, nehme ich das Stück aus der Karte
 * und lasse es fliegen, rollen und liegen bleiben. Bin ich weit weg, stellt die Stadt es wieder auf.
 */
public final class LoseSachen implements GameSystem {
    /** Ein Stück, das sich bewegt oder herumliegt. */
    static final class Stueck { int art, x, z, farbe; final Vector3 pos = new Vector3(), v = new Vector3(), achse = new Vector3(1, 0, 0); final Quaternion q = new Quaternion(); float dreh, r, hoch, ruhe, alter; ModelInstance bild; }
    private static final int GRENZE = 60; private static final float FALL = 17;
    private final GameWorld w; private final Array<Stueck> stuecke = new Array<>(); private final IntMap<com.badlogic.gdx.graphics.g3d.Model> modelle = new IntMap<>(); private final float[] aus = new float[4]; private final Vector3 h1 = new Vector3(), n = new Vector3(); private final Quaternion hq = new Quaternion();
    private float brunnenT, brunnenX, brunnenY, brunnenZ, klang; private int gezaehlt; private ModelInstance tropfen;

    public static LoseSachen get(GameWorld w) { return w.system(LoseSachen.class); }
    public LoseSachen(GameWorld w) { this.w = w; }

    /** Wie schnell muss ich sein, damit es nachgibt? 0 heisst: gar nicht lose. */
    private static float widerstand(int art) { return switch (art) { case Mobiliar.BANK, Mobiliar.SCHIRM -> .8f; case Mobiliar.VELO -> 1.2f; case Mobiliar.KUEBEL -> 1.6f; case Mobiliar.HYDRANT -> 7; case Mobiliar.LATERNE, Mobiliar.AMPEL -> 9; case Mobiliar.KIOSK -> 14; default -> 0; }; }
    private static float schwer(int art) { return switch (art) { case Mobiliar.KUEBEL -> .62f; case Mobiliar.LATERNE, Mobiliar.AMPEL -> .5f; case Mobiliar.KIOSK -> .4f; case Mobiliar.HYDRANT -> .8f; default -> 1; }; }

    @Override public void update(GameWorld world, float dt) {
        klang -= dt; if (brunnenT > 0) brunnenT -= dt; if (w.city.fremd != null || w.city.keller != null) return; Player p = w.player; Vehicle c = p.vehicle;
        if (c instanceof Car a && c.pos.y < w.city.boden(c.pos.x, c.pos.z) + 1.2f) losfahren(a, dt);
        for (int i = stuecke.size - 1; i >= 0; i--) {
            Stueck s = stuecke.get(i); s.alter += dt; if (Vector3.dst2(s.pos.x, 0, s.pos.z, p.pos.x, 0, p.pos.z) > 260 * 260 || s.pos.y < -4) { zurueck(i); continue; }
            for (int k = 0; k < w.vehicles.size; k++) { Vehicle v = w.vehicles.get(k); if (v.isAircraft() || Math.abs(v.pos.x - s.pos.x) > 9 || Math.abs(v.pos.z - s.pos.z) > 9 || v.pos.y > s.pos.y + 2 || v.pos.y < s.pos.y - 3) continue; stoss(s, v, v == c); }
            if (c == null && !p.dead && s.v.len2() < 9 && Vector3.dst2(p.pos.x, 0, p.pos.z, s.pos.x, 0, s.pos.z) < (s.r + .42f) * (s.r + .42f) && Math.abs(p.pos.y - s.pos.y) < 1.4f) { h1.set(s.pos.x - p.pos.x, 0, s.pos.z - p.pos.z).nor(); s.v.x += h1.x * 1.9f; s.v.z += h1.z * 1.9f; s.ruhe = 0; } // zu Fuss schiebe ich nur
            bewegen(s, dt);
        }
    }

    /** Steht dicht vor meinem Wagen etwas Loses? */
    private void losfahren(Car c, float dt) {
        float fx = c.worldVx(), fz = c.worldVz(), v = (float) Math.sqrt(fx * fx + fz * fz); if (v < .7f) return; fx /= v; fz /= v;
        int cx = CityMap.cellOf(c.pos.x), cz = CityMap.cellOf(c.pos.z); for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) {
            int x = cx + i, z = cz + j; if (!CityMap.inside(x, z)) continue; int art = Mobiliar.lose(w.city, x, z, aus); float wid = widerstand(art); if (wid == 0) continue; float ax = aus[0], az = aus[1], dx = aus[2], dz = aus[3]; if (!trifft(c, ax, az, art == Mobiliar.BANK || art == Mobiliar.VELO ? 1.05f : art == Mobiliar.KIOSK ? 1.6f : .6f, .45f + v * dt * 2)) continue;
            if (v < wid && c.mass < 3500) continue; Stueck s = loesen(x, z, art, ax, az, dx, dz); if (s == null) continue; float k = Math.min(26, v * 1.15f + 1.5f) * schwer(art); s.v.set(fx * k + MathUtils.random(-.12f, .12f) * k, 1.2f + Math.min(7, v * .28f) * schwer(art), fz * k + MathUtils.random(-.12f, .12f) * k); wirbel(s); krach(s, v);
            if (art == Mobiliar.LATERNE || art == Mobiliar.AMPEL || art == Mobiliar.KIOSK) { c.speed *= art == Mobiliar.KIOSK ? .55f : .8f; c.damage(art == Mobiliar.KIOSK ? 25 : 10, null); w.camera.shake(.3f); } else if (art != Mobiliar.BANK && art != Mobiliar.SCHIRM) c.speed *= .95f;
            if (art == Mobiliar.HYDRANT) { brunnenT = 14; brunnenX = ax; brunnenZ = az; brunnenY = w.city.boden(ax, az); } if (ch.blockcity.netz.Netz.zusammen()) ch.blockcity.netz.Netz.inst.sende("LO|" + x + "|" + z + "|" + z(s.v.x) + "|" + z(s.v.y) + "|" + z(s.v.z));
            gezaehlt++; if (gezaehlt == 25) ch.blockcity.missions.Achievements.gib(w, "Aufräumdienst"); if (v > 6 && art == Mobiliar.KIOSK) w.reportCrime("Kiosk umgefahren", s.pos, 1);
        }
    }
    private static String z(float f) { return String.valueOf(Math.round(f * 10) / 10f); }
    public void vonNetz(String[] p) { int x = Integer.parseInt(p[2]), z = Integer.parseInt(p[3]); if (!CityMap.inside(x, z)) return; int art = Mobiliar.lose(w.city, x, z, aus); if (widerstand(art) == 0) return; Stueck s = loesen(x, z, art, aus[0], aus[1], aus[2], aus[3]); if (s == null) return; s.v.set(Float.parseFloat(p[4]), Float.parseFloat(p[5]), Float.parseFloat(p[6])); wirbel(s); krach(s, 8); }

    /** Berührt das Rechteck des Wagens einen Kreis? */
    private static boolean trifft(Vehicle c, float x, float z, float r, float vor) { float dx = x - c.pos.x, dz = z - c.pos.z, l = dx * c.forwardX() + dz * c.forwardZ(), q = dx * c.forwardZ() - dz * c.forwardX(); float a = Math.max(0, Math.abs(l) - c.length / 2 - vor), b = Math.max(0, Math.abs(q) - c.width / 2 - .15f); return a * a + b * b < r * r; }
    private void stoss(Stueck s, Vehicle c, boolean mein) {
        if (!trifft(c, s.pos.x, s.pos.z, s.r, .1f)) return; float v = c.speed, dx = s.pos.x - c.pos.x, dz = s.pos.z - c.pos.z, l = dx * c.forwardX() + dz * c.forwardZ(), q = dx * c.forwardZ() - dz * c.forwardX(), seite = Math.abs(l) / c.length > Math.abs(q) / c.width ? 0 : Math.signum(q);
        float nx = seite == 0 ? c.forwardX() * Math.signum(l) : c.forwardZ() * seite, nz = seite == 0 ? c.forwardZ() * Math.signum(l) : -c.forwardX() * seite, soll = (c.forwardX() * nx + c.forwardZ() * nz) * v * 1.12f + 1.4f, ist = s.v.x * nx + s.v.z * nz; if (ist >= soll) return;
        s.v.x += nx * (soll - ist); s.v.z += nz * (soll - ist); s.pos.x += nx * .05f; s.pos.z += nz * .05f; if (Math.abs(v) > 5) { s.v.y = Math.max(s.v.y, Math.min(4.5f, Math.abs(v) * .2f)); if (s.ruhe > 0) { wirbel(s); krach(s, Math.abs(v)); } } s.ruhe = 0;
    }
    private void wirbel(Stueck s) { s.achse.set(s.v.z, 0, -s.v.x); if (s.achse.len2() < .01f) s.achse.set(1, 0, 0); s.achse.nor(); s.achse.y = MathUtils.random(-.5f, .5f); s.achse.nor(); s.dreh = Math.min(620, 45 * (float) Math.sqrt(s.v.x * s.v.x + s.v.z * s.v.z)) * (s.art == Mobiliar.LATERNE || s.art == Mobiliar.AMPEL ? .22f : s.art == Mobiliar.KIOSK ? .3f : 1); }
    private void krach(Stueck s, float v) { if (klang > 0) return; klang = .12f; AudioSystem.playAt(s.art == Mobiliar.BANK || s.art == Mobiliar.KIOSK || s.art == Mobiliar.SCHIRM ? "door" : "crash", s.pos, Math.min(1, .3f + v * .04f)); }

    private Stueck loesen(int x, int z, int art, float ax, float az, float dx, float dz) {
        while (stuecke.size >= GRENZE) zurueck(0); Stueck s = new Stueck(); s.art = art; s.x = x; s.z = z; s.r = art == Mobiliar.BANK || art == Mobiliar.VELO ? .85f : art == Mobiliar.KIOSK ? 1.3f : .55f; s.hoch = mitte(art); s.pos.set(ax, w.city.boden(ax, az) + s.hoch, az); s.q.setFromAxisRad(0, 1, 0, dx == 0 && dz == 0 ? 0 : MathUtils.atan2(dx, dz) + (art == Mobiliar.KIOSK ? MathUtils.PI : 0)); s.bild = new ModelInstance(modell(art, x, z));
        w.city.loesen(x, z, ax, az, art == Mobiliar.KIOSK || art == Mobiliar.SCHIRM ? 2 : 1.3f); if (CityRenderer.letzter != null) CityRenderer.letzter.neuBauenUm(x, z); stuecke.add(s); return s;
    }
    /** Die Stadt räumt auf: Das Stück steht wieder an seinem Platz. */
    private void zurueck(int i) { Stueck s = stuecke.removeIndex(i); w.city.aufstellen(s.x, s.z); if (CityRenderer.letzter != null) CityRenderer.letzter.neuBauenUm(s.x, s.z); }
    public static float mitte(int art) { return switch (art) { case Mobiliar.LATERNE -> 3.1f; case Mobiliar.AMPEL -> 2.6f; case Mobiliar.KIOSK -> 1.3f; case Mobiliar.SCHIRM -> 1.5f; case Mobiliar.KUEBEL -> .75f; default -> .6f; }; }

    private void bewegen(Stueck s, float dt) {
        if (s.ruhe > .6f) return; s.v.y -= FALL * dt; s.pos.mulAdd(s.v, dt); hq.setFromAxis(s.achse, s.dreh * dt); s.q.mulLeft(hq).nor();
        // Der tiefste Punkt der gedrehten Kiste bestimmt, wann das Stück aufliegt
        float hx = halb(s.art, 0), hy = halb(s.art, 1), hz = halb(s.art, 2); s.q.transform(h1.set(1, 0, 0)); float t = Math.abs(h1.y) * hx; s.q.transform(h1.set(0, 1, 0)); t += Math.abs(h1.y) * hy; s.q.transform(h1.set(0, 0, 1)); t += Math.abs(h1.y) * hz; float g = w.groundHeight(s.pos.x, s.pos.z, s.pos.y + .3f); if (w.city.wasser(s.pos.x, s.pos.z)) g = -6;
        boolean liegt = s.pos.y - t <= g; if (liegt) { s.pos.y = g + t; if (s.v.y < -3) { s.v.y *= -.32f; krach(s, -s.v.y * 3); } else s.v.y = 0; float f = (float) Math.exp(-dt * 2.6f); s.v.x *= f; s.v.z *= f; s.dreh *= (float) Math.exp(-dt * 3.4f); }
        h1.set(s.pos.x, s.pos.y - Math.min(t, .5f), s.pos.z); if (w.city.resolveCircle(h1, Math.min(.6f, s.r), n)) { s.pos.x = h1.x; s.pos.z = h1.z; float a = s.v.x * n.x + s.v.z * n.z; if (a < 0) { s.v.x -= 1.4f * a * n.x; s.v.z -= 1.4f * a * n.z; } }
        float v2 = s.v.x * s.v.x + s.v.z * s.v.z; if (liegt && v2 < .5f) { legen(s, dt); s.ruhe += dt; } else if (liegt && v2 < 4) legen(s, dt); else s.ruhe = 0;
    }
    /** Kurz vor der Ruhe kippt das Stück auf die nächste flache Seite. */
    private void legen(Stueck s, float dt) {
        float best = 0; int a = 1; for (int i = 0; i < 3; i++) { s.q.transform(h1.set(i == 0 ? 1 : 0, i == 1 ? 1 : 0, i == 2 ? 1 : 0)); if (Math.abs(h1.y) > best) { best = Math.abs(h1.y); a = i; } } if ((s.art == Mobiliar.LATERNE || s.art == Mobiliar.AMPEL) && a == 1) { a = 2; } s.q.transform(h1.set(a == 0 ? 1 : 0, a == 1 ? 1 : 0, a == 2 ? 1 : 0)); float z = h1.y >= 0 ? 1 : -1; n.set(0, z, 0); hq.setFromCross(h1, n); hq.slerp(new Quaternion(), 1 - Math.min(1, dt * 7)); s.q.mulLeft(hq).nor(); s.dreh *= .8f;
    }
    private static float halb(int art, int i) { return switch (art) { case Mobiliar.BANK -> i == 0 ? .95f : i == 1 ? .6f : .28f; case Mobiliar.VELO -> i == 0 ? .84f : i == 1 ? .42f : .5f; case Mobiliar.KUEBEL -> i == 1 ? .75f : .6f; case Mobiliar.HYDRANT -> i == 1 ? .4f : .24f; case Mobiliar.LATERNE -> i == 1 ? 3.1f : .3f; case Mobiliar.AMPEL -> i == 1 ? 2.6f : .3f; case Mobiliar.KIOSK -> i == 0 ? 1.5f : i == 1 ? 1.35f : 1.2f; default -> i == 1 ? 1.45f : 1.3f; }; }

    // ---------------------------------------------------------------- Bild
    /** Auch das Versteckis leiht sich hier seine Bänke. */
    public com.badlogic.gdx.graphics.g3d.Model modell(int art, int x, int z) {
        int f = art == Mobiliar.KUEBEL ? (int) (Mobiliar.hash(x, z, 8) * 3) : art == Mobiliar.KIOSK ? (int) (Mobiliar.hash(x, z, 73) * 3) % 3 : art == Mobiliar.SCHIRM ? (int) (Mobiliar.hash(x, z, 19) * 1000) % 4 : 0, k = art * 10 + f; com.badlogic.gdx.graphics.g3d.Model m = modelle.get(k); if (m != null) return m; Bau b = new Bau(); float o = -mitte(art);
        Moebel.baue((rgb, px, py, pz, bw, bh, bd) -> b.q(rgb, px, py + o, pz, bw, bh, bd), art, f); if (art == Mobiliar.LATERNE) b.q(0x2b2f35, 0, 6.33f + o, 0, .7f, .26f, .7f); // kein Strom mehr, also ganz dunkel
        m = b.modell(Bau.matt()); modelle.put(k, m); return m;
    }
    @Override public void render3d(GameWorld world, RenderContext ctx) {
        if (w.city.fremd != null || w.city.keller != null) return; Vector3 c = ctx.cam.position; boolean was = false;
        for (Stueck s : stuecke) { if (s.pos.dst2(c) > 150 * 150 || !ctx.cam.frustum.sphereInFrustum(s.pos, s.art == Mobiliar.LATERNE || s.art == Mobiliar.AMPEL ? 4 : 2)) continue; s.bild.transform.set(s.pos, s.q); ctx.batch.render(s.bild, ctx.env); was = true; }
        if (brunnenT > 0 && Vector3.dst2(brunnenX, brunnenY, brunnenZ, c.x, c.y, c.z) < 120 * 120) { // Hydrant spritzt
            if (tropfen == null) tropfen = new ModelInstance(new Bau().q(0x9fd4f4, 0, 0, 0, .26f, .34f, .26f).modell(Bau.leuchten(.1f, .16f, .2f))); float st = Math.min(1, brunnenT / 3); for (int i = 0; i < 34; i++) { float t = (w.time * 1.1f + i * .0615f) % 1, a = i * 2.4f, r = t * (.6f + (i % 5) * .32f) * st; tropfen.transform.setToTranslation(brunnenX + MathUtils.cos(a) * r, brunnenY + .4f + (t * 9.6f - t * t * 9.4f) * st, brunnenZ + MathUtils.sin(a) * r); ctx.batch.render(tropfen, ctx.env); ctx.batch.flush(); } was = true;
        }
        if (was) ctx.batch.flush();
    }
    /** Nur für Tests. */
    public String debug(String a) { if (a.equals("mast") || a.equals("ampel")) { int want = a.equals("mast") ? Mobiliar.LATERNE : Mobiliar.AMPEL, lx = CityMap.cellOf(w.player.pos.x), lz = CityMap.cellOf(w.player.pos.z); for (int r = 0; r < 40; r++) for (int i = -r; i <= r; i++) for (int j = -r; j <= r; j++) { if (Math.max(Math.abs(i), Math.abs(j)) != r || Mobiliar.art(w.city, lx + i, lz + j, aus) != Mobiliar.NICHTS || Mobiliar.lose(w.city, lx + i, lz + j, aus) != want) continue; float mx = aus[0], mz = aus[1]; w.player.pos.set(mx + 5, w.city.boden(mx + 5, mz + 5), mz + 5); w.player.yaw = w.camera.yaw = MathUtils.atan2(-1, -1); w.camera.snapTo(w); if (w.time > 12) vonNetz(new String[]{"", "", "" + (lx + i), "" + (lz + j), "3", "2", "1"}); return "[LOSE] " + a + " " + mx + "," + mz; } return "[LOSE] kein " + a; } if (a.equals("laterne")) { int lx = CityMap.cellOf(w.player.pos.x), lz = CityMap.cellOf(w.player.pos.z); for (int r = 0; r < 9; r++) for (int i = -r; i <= r; i++) for (int j = -r; j <= r; j++) if (Mobiliar.lose(w.city, lx + i, lz + j, aus) == Mobiliar.LATERNE) { vonNetz(new String[]{"", "", "" + (lx + i), "" + (lz + j), "3", "2", "1"}); return "[LOSE] Laterne " + aus[0] + "," + aus[1]; } } if (a.equals("hin")) { Player p = w.player; int cx = CityMap.cellOf(p.pos.x), cz = CityMap.cellOf(p.pos.z); for (int r = 1; r < 14; r++) for (int i = -r; i <= r; i++) for (int j = -r; j <= r; j++) { int art = Mobiliar.lose(w.city, cx + i, cz + j, aus); if (art == Mobiliar.BANK || art == Mobiliar.KUEBEL) return "[LOSE] art " + art + " bei " + aus[0] + "," + aus[1] + " dx " + aus[2] + " dz " + aus[3]; } } StringBuilder s = new StringBuilder("[LOSE] " + stuecke.size); for (Stueck q : stuecke) s.append(" art").append(q.art).append("@").append(q.pos).append(" v").append(Math.round(q.v.len() * 10) / 10f).append(" ruhe").append(Math.round(q.ruhe * 10) / 10f); return s.toString(); }
}
