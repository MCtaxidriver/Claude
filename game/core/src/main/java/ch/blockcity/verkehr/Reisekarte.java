package ch.blockcity.verkehr;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;

/** Statt zu springen reise ich über die Karte: Der Punkt wandert den ganzen Weg entlang, die Orte ziehen vorbei und die Uhr läuft mit. */
public final class Reisekarte {
    /** Ein Stück der Reise in einer Farbe. */
    private static final class Stueck { final FloatArray p = new FloatArray(); final FloatArray weg = new FloatArray(); float laenge; int farbe, art; String was; }
    private static final Color GOLD = new Color(1, .85f, .3f, 1); private static final float SICHT = 1500;
    private final Array<Stueck> alle = new Array<>(); private float laenge, sekunden, zeit = -1, kx, kz, ton; private String ziel = ""; private Runnable fertig; private int bei = -1;

    public boolean laeuft() { return zeit >= 0; }
    void neu() { alle.clear(); laenge = 0; }
    void stueck(int art, int farbe, String was, float[] p) { if (p.length < 4) return; Stueck s = new Stueck(); s.farbe = farbe; s.art = art; s.was = was; float l = 0; for (int i = 0; i < p.length; i += 2) { if (i > 0) l += (float) Math.hypot(p[i] - p[i - 2], p[i + 1] - p[i - 1]); s.p.add(p[i], p[i + 1]); s.weg.add(l); } if (l < 1) return; s.laenge = l; laenge += l; alle.add(s); }
    float laenge() { return laenge; }
    void los(String ziel, Runnable fertig) { this.ziel = ziel; this.fertig = fertig; if (alle.size == 0) { fertig.run(); return; } sekunden = MathUtils.clamp(laenge / 620, 3.8f, 8.5f); zeit = 0; bei = -1; Stueck s = alle.first(); kx = s.p.get(0); kz = s.p.get(1); ton = 0; }
    void abbruch() { zeit = -1; fertig = null; }
    void update(GameWorld w, float dt) {
        if (zeit < 0) return; dt = Math.min(dt, .1f); zeit += dt; if (!ch.blockcity.netz.Netz.zusammen()) w.dayTime = (w.dayTime + laenge / 1000 * .09f * dt / sekunden) % 24; w.controls.moveX = w.controls.moveY = 0; w.controls.jump = w.controls.fire = w.controls.actionPressed = false; w.player.vel.setZero(); if ((ton -= dt) <= 0) { ton = 2.6f; AudioSystem.play(w, "zug_vorbei", .22f); }
        if (zeit >= sekunden) { zeit = -1; Runnable r = fertig; fertig = null; if (r != null) r.run(); }
    }
    private static float sanft(float t) { return t < .15f ? t * t * 3.92f : t > .85f ? 1 - (1 - t) * (1 - t) * 3.92f : .0882f + (t - .15f) * 1.1766f; }
    void draw(GameWorld w, Hud hud) {
        if (zeit < 0) return; float W = hud.W(), H = hud.H(), s = hud.scale, ganz = sanft(MathUtils.clamp(zeit / sekunden, 0, 1)) * laenge, rest = ganz; int nr = 0; while (nr < alle.size - 1 && rest > alle.get(nr).laenge) rest -= alle.get(nr++).laenge; Stueck st = alle.get(nr); int i = 1; while (i < st.weg.size - 1 && st.weg.get(i) < rest) i++; float a = st.weg.get(i - 1), q = MathUtils.clamp((rest - a) / Math.max(.01f, st.weg.get(i) - a), 0, 1), x = MathUtils.lerp(st.p.get(i * 2 - 2), st.p.get(i * 2), q), z = MathUtils.lerp(st.p.get(i * 2 - 1), st.p.get(i * 2 + 1), q);
        if (nr != bei) { bei = nr; if (nr > 0) AudioSystem.play(w, "lift_gong", .5f); } kx = MathUtils.lerp(kx, x, .12f); kz = MathUtils.lerp(kz, z, .12f); float g = H / SICHT, gross = CityMap.WORLD_SIZE * g; boolean war = hud.batch.isDrawing(); if (!war) hud.batch.begin(); hud.batch.setColor(.1f, .2f, .34f, 1); hud.batch.draw(hud.pf.weiss(), 0, 0, W, H); hud.batch.setColor(.86f, .88f, .92f, 1); var t = hud.mapTexture; hud.batch.draw(t, W / 2 - kx * g, H / 2 + kz * g - gross, gross, gross, 0, 0, t.getWidth(), t.getHeight(), false, false);
        boolean nacht = w.dayTime > 20.5f || w.dayTime < 6; float k0 = CityMap.WORLD_SIZE; for (int i2 = 0; i2 < 260; i2++) { float wx = (i2 * 1237.7f + 91) % k0, wz = (i2 * 2971.3f + 557) % k0, ox = W / 2 + (wx - kx) * g, oy = H / 2 - (wz - kz) * g; if (ox < 0 || ox > W || oy < 0 || oy > H || w.city.tileAt(wx, wz) != CityMap.WATER) continue; float h = MathUtils.sin(zeit * 2 + i2); if (h > 0) hud.box(ox + h * 4 * s, oy, 9 * s, 1.6f * s, 1, 1, 1, h * .35f); }
        if (nacht) hud.box(0, 0, W, H, .02f, .03f, .14f, .5f);
        for (int run = 0; run < 2; run++) { float bisher = 0; for (Stueck u : alle) { linie(hud, u, g, W, H, run == 0 ? 7 * s : 4.4f * s, run == 0, ganz - bisher); bisher += u.laenge; } }
        for (Object[] o : Ortstafel.ORTE) { float ox = W / 2 + ((Float) o[1] - kx) * g, oy = H / 2 - ((Float) o[2] - kz) * g; if (ox > -90 * s && ox < W + 90 * s && oy > 0 && oy < H) { hud.drawText((String) o[0], ox + s, oy - s, 1.15f, Color.BLACK, 1); hud.drawText((String) o[0], ox, oy, 1.15f, Color.WHITE, 1); } }
        float px = W / 2 + (x - kx) * g, py = H / 2 - (z - kz) * g, dx = st.p.get(i * 2) - st.p.get(i * 2 - 2); if (Math.abs(dx) > .3f) blick = dx > 0 ? 1 : -1; fahrzeug(hud, st.art, st.farbe, px, py + (1 + MathUtils.sin(zeit * 9)) * 1.2f * s, s, blick); hud.drawText(st.was, px + s, py + 33 * s, .85f, Color.BLACK, 1); hud.drawText(st.was, px, py + 34 * s, .85f, Color.WHITE, 1);
        for (int c = 0; c < 9; c++) { float wx = (c * 911 + 300 + zeit * 38 * (1 + c % 3 * .4f)) % k0, wz = (c * 1777.7f + 420) % k0; for (int r = -1; r <= 0; r++) { float ox = W / 2 + (wx + r * k0 - kx) * g * 1.15f, oy = H / 2 - (wz - kz) * g * 1.15f, q2 = (13 + c % 3 * 5) * s; if (ox < -90 * s || ox > W + 90 * s || oy < -40 * s || oy > H + 40 * s) continue; float a2 = nacht ? .16f : .5f; hud.box(ox - q2 + 9 * s, oy - 22 * s, q2 * 2.6f, q2 * .8f, 0, 0, .05f, .12f); hud.box(ox - q2, oy, q2 * 2.6f, q2 * .8f, 1, 1, 1, a2); hud.box(ox - q2 * .5f, oy + q2 * .5f, q2 * 1.5f, q2 * .8f, 1, 1, 1, a2); } }
        // Oben das Ziel, unten Weg und Uhr, in der Ecke die ganze Welt
        float m = Math.max(0, laenge - ganz); hud.box(0, H - 42 * s, W, 42 * s, .03f, .05f, .09f, .82f); hud.drawText("NACH " + ziel.toUpperCase(java.util.Locale.ROOT), W / 2, H - 9 * s, 1.15f, GOLD, 1); hud.box(0, 0, W, 34 * s, .03f, .05f, .09f, .82f); int mi = (int) (w.dayTime * 60) % 1440; hud.drawText("NOCH " + km(m) + "     " + (mi / 60 < 10 ? "0" : "") + mi / 60 + ":" + (mi % 60 < 10 ? "0" : "") + mi % 60 + " UHR", W / 2, 24 * s, .95f, Color.WHITE, 1); hud.box(0, 0, W * ganz / laenge, 3 * s, 1, .85f, .3f, 1);
        float k = 92 * s, ex = W - k - 10 * s, ey = 44 * s, f = k / CityMap.WORLD_SIZE; hud.box(ex - 2 * s, ey - 2 * s, k + 4 * s, k + 4 * s, 1, 1, 1, .9f); hud.batch.setColor(1, 1, 1, 1); hud.batch.draw(t, ex, ey, k, k, 0, 0, t.getWidth(), t.getHeight(), false, false); for (Stueck u : alle) for (int j = 0; j < u.p.size; j += 2 * Math.max(1, u.p.size / 60)) hud.box(ex + u.p.get(j) * f - s, ey + k - u.p.get(j + 1) * f - s, 2 * s, 2 * s, 1, .9f, .3f, 1); hud.box(ex + x * f - 3 * s, ey + k - z * f - 3 * s, 6 * s, 6 * s, 1, .2f, .2f, 1);
        float rand = Math.max(0, 1 - zeit * 3) + Math.max(0, 1 - (sekunden - zeit) * 3); if (rand > 0) hud.box(0, 0, W, H, 0, 0, 0, Math.min(1, rand)); hud.batch.setColor(Color.WHITE); if (!war) hud.batch.end();
    }
    private int blick = 1;
    /** Das kleine Fahrzeug auf der Karte, von der Seite, mit weissem Rand. */
    private static void fahrzeug(Hud h, int art, int f, float x, float y, float s, int r) {
        for (int k = 0; k < 2; k++) { float d = k == 0 ? 2 * s : 0; boolean w = k == 0; int g = 0x24303c, gl = 0xbfe6f6;
            switch (art) {
                case Netzplan.FAEHRE -> { b(h, x, y, -17, 2, 34, 7, f, w, d, s, r); b(h, x, y, -14, -1, 27, 3, 0x8a2a24, w, d, s, r); b(h, x, y, -11, 9, 19, 6, 0xf6f7f4, w, d, s, r); b(h, x, y, -5, 15, 9, 5, 0xf6f7f4, w, d, s, r); b(h, x, y, -9, 15, 3, 7, 0xd8302c, w, d, s, r); if (!w) for (int i = 0; i < 4; i++) b(h, x, y, -9 + i * 4.4f, 11, 2.6f, 2.4f, g, false, 0, s, r); }
                case Netzplan.FLUG -> { b(h, x, y, -17, 5, 32, 6, 0xf6f7f4, w, d, s, r); b(h, x, y, 15, 5, 4, 4, 0xf6f7f4, w, d, s, r); b(h, x, y, -18, 10, 6, 8, f, w, d, s, r); b(h, x, y, -6, 1, 11, 5, f, w, d, s, r); if (!w) for (int i = 0; i < 6; i++) b(h, x, y, -10 + i * 4, 8, 2, 1.8f, g, false, 0, s, r); }
                case Netzplan.ZUG, Netzplan.METRO -> { b(h, x, y, -21, 1, 42, 11, f, w, d, s, r); b(h, x, y, 21, 1, 3, 6, f, w, d, s, r); if (!w) { b(h, x, y, -21, 1, 45, 2, 0xf0f0ec, false, 0, s, r); for (int i = 0; i < 6; i++) b(h, x, y, -19 + i * 6, 6, 4.4f, 3.6f, gl, false, 0, s, r); b(h, x, y, 18, 6, 4, 4, g, false, 0, s, r); b(h, x, y, -.6f, 1, 1.2f, 11, g, false, 0, s, r); } }
                default -> { boolean t = art == Netzplan.TAXI; float l = t ? 24 : 34; if (t) { b(h, x, y, -12, 2, 24, 6, f, w, d, s, r); b(h, x, y, -7, 8, 13, 5, f, w, d, s, r); b(h, x, y, -2, 13, 5, 2, 0xffffff, w, d, s, r); if (!w) { b(h, x, y, -5.5f, 8.4f, 4.6f, 3.4f, gl, false, 0, s, r); b(h, x, y, .2f, 8.4f, 4.6f, 3.4f, gl, false, 0, s, r); } } else { b(h, x, y, -17, 2, 34, 13, f, w, d, s, r); if (!w) { for (int i = 0; i < 5; i++) b(h, x, y, -15 + i * 6, 8, 4.6f, 4.4f, gl, false, 0, s, r); b(h, x, y, -17, 5, 34, 1.4f, 0xffffff, false, 0, s, r); } } b(h, x, y, -l * .36f, -1, 5, 5, 0x15181c, w, d, s, r); b(h, x, y, l * .2f, -1, 5, 5, 0x15181c, w, d, s, r); }
            } }
    }
    private static void b(Hud h, float x, float y, float x0, float y0, float br, float ho, int f, boolean weiss, float d, float s, int r) { if (r < 0) x0 = -x0 - br; if (weiss) f = 0xffffff; h.box(x + x0 * s - d, y + y0 * s - d, br * s + 2 * d, ho * s + 2 * d, (f >> 16 & 255) / 255f, (f >> 8 & 255) / 255f, (f & 255) / 255f, 1); }
    static String km(float m) { return m < 1000 ? Math.round(m / 10) * 10 + " M" : Math.round(m / 100) / 10f + " KM"; }
    /** Gefahrenes Stück kräftig, was noch kommt blass. */
    private void linie(Hud hud, Stueck u, float g, float W, float H, float d, boolean rand, float bis) {
        int n = u.p.size / 2, sch = Math.max(1, n / 400); for (int i = sch; ; i += sch) { int b = Math.min(i, n - 1), a = i - sch; float ax = W / 2 + (u.p.get(a * 2) - kx) * g, ay = H / 2 - (u.p.get(a * 2 + 1) - kz) * g, bx = W / 2 + (u.p.get(b * 2) - kx) * g, by = H / 2 - (u.p.get(b * 2 + 1) - kz) * g; if (Math.max(ax, bx) > -20 && Math.min(ax, bx) < W + 20 && Math.max(ay, by) > -20 && Math.min(ay, by) < H + 20) { boolean da = u.weg.get(b) <= bis; float dx = bx - ax, dy = by - ay, l = (float) Math.sqrt(dx * dx + dy * dy); if (rand) hud.batch.setColor(0, 0, 0, da ? .85f : .4f); else hud.batch.setColor((u.farbe >> 16 & 255) / 255f, (u.farbe >> 8 & 255) / 255f, (u.farbe & 255) / 255f, da ? 1 : .45f); hud.batch.draw(hud.pf.weiss(), ax, ay - d / 2, 0, d / 2, l + d * .3f, d, 1, 1, MathUtils.atan2(dy, dx) * MathUtils.radiansToDegrees); } if (b == n - 1) break; }
    }
}
