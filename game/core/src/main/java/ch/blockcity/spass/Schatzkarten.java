package ch.blockcity.spass;

import ch.blockcity.GameWorld;
import ch.blockcity.Worlds;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Player;
import ch.blockcity.missions.Achievements;
import ch.blockcity.nav.Navigator;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.weltraum.Bau;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import java.util.Random;

/**
 * Schatzkarten: ein Fetzen Papier mit einer Zeichnung der Gegend von oben und einem roten Kreuz, ohne einen einzigen Namen.
 * Den Ort muss ich selber erkennen. In jeder Truhe liegt die Karte zum nächsten Schatz.
 */
public final class Schatzkarten implements GameSystem {
    public static final String PREFS = "blockcity-schatz"; private static final int ZELLEN = 46, P = 5, TIPP = 250; private static final Color GOLD = new Color(1, .85f, .3f, 1);
    private final GameWorld w; private final Preferences prefs; public int nr, tipps; private final Vector3 ort = new Vector3(), v = new Vector3(); private boolean gesucht; private int mx, mz; private Texture karte; private float grabT, truheT = -1; private final Vector3 truhe = new Vector3(); private float truheYaw; private ModelInstance kreuz, loch, kiste, deckel, schein;

    public static Schatzkarten get(GameWorld w) { return w.system(Schatzkarten.class); }
    public Schatzkarten(GameWorld w) { this.w = w; Preferences p = null; try { p = Gdx.app == null ? null : Gdx.app.getPreferences(Worlds.prefs(PREFS)); } catch (RuntimeException ignored) { } prefs = p; if (p != null) { nr = p.getInteger("nr", 0); tipps = p.getInteger("tipps", 0); } }
    private void merke() { if (prefs == null) return; prefs.putInteger("nr", nr); prefs.putInteger("tipps", tipps); prefs.flush(); }
    public int lohn() { return Math.min(6000, 1000 + nr * 400); }
    /** Der Schatz liegt in der Nähe von etwas, das man auf der Zeichnung wiederfinden kann: Ufer, Strassen, Häuser, Wald. */
    private void suche() {
        if (gesucht) return; gesucht = true; CityMap m = w.city; Random r = new Random(m.seed * 77L + nr * 1013L + 5); float bw = -1; for (int i = 0; i < 260; i++) {
            CityMap.PointOfInterest o = m.pois.get(r.nextInt(m.pois.size)); float g = r.nextFloat() * MathUtils.PI2, d = 16 + r.nextFloat() * 60, x = o.pos.x + MathUtils.sin(g) * d, z = o.pos.z + MathUtils.cos(g) * d; int cx = CityMap.cellOf(x), cz = CityMap.cellOf(z); if (cx < 30 || cz < 30 || cx > CityMap.SIZE - 30 || cz > CityMap.SIZE - 30) continue; byte t = m.tile(cx, cz); if (t != CityMap.GRASS && t != CityMap.BEACH && t != CityMap.PARK) continue; if (m.oben(x, z, 1e6f) > -500 || m.plaetze.belegt(x, z, 2) || Math.abs(m.boden(x + 2, z) - m.boden(x - 2, z)) > 1.2f || m.boden(x, z) < 0) continue;
            int[] art = new int[5]; for (int a = -18; a <= 18; a += 2) for (int b = -18; b <= 18; b += 2) art[klasse(m.tile(cx + a, cz + b))]++; float wert = Math.min(60, art[1]) + Math.min(50, art[2]) + Math.min(50, art[3]) * .8f + Math.min(50, art[4]) * .5f - Math.max(0, art[2] - 110) + r.nextFloat() * 30; if (nr < 3) wert -= Vector3.dst(x, 0, z, m.playerSpawn.x, 0, m.playerSpawn.z) * .03f; if (wert > bw) { bw = wert; ort.set(CityMap.cellCenter(cx), 0, CityMap.cellCenter(cz)); mx = cx + r.nextInt(17) - 8; mz = cz + r.nextInt(17) - 8; }
        } ort.y = m.boden(ort.x, ort.z); if (karte != null) karte.dispose(); karte = null;
    }
    /** 0 Wiese, 1 Wasser, 2 Strasse und Platz, 3 Haus, 4 Wald. */
    private int klasse(byte t) { return t == CityMap.WATER ? 1 : CityMap.roadTile(t) || t == CityMap.SIDEWALK || t == CityMap.PLAZA || t == CityMap.BRIDGE ? 2 : t == CityMap.TREE ? 4 : t == CityMap.GRASS || t == CityMap.BEACH || t == CityMap.PARK ? 0 : 3; }

    /** Die Zeichnung: Tinte auf vergilbtem Papier, jede Fläche mit eigener Schraffur, die Ränder ausgerissen. */
    public Texture karte() {
        suche(); if (karte != null) return karte; int n = ZELLEN * P; Pixmap p = new Pixmap(n, n, Pixmap.Format.RGBA8888); p.setBlending(Pixmap.Blending.None); Random r = new Random(nr * 31L + 7); CityMap m = w.city; int tinte = 0x5a3a1eff; boolean[][] haus = new boolean[ZELLEN + 2][ZELLEN + 2]; int[][] kl = new int[ZELLEN + 2][ZELLEN + 2]; for (int j = 0; j < ZELLEN + 2; j++) for (int i = 0; i < ZELLEN + 2; i++) { int cx = mx - ZELLEN / 2 + i - 1, cz = mz - ZELLEN / 2 + j - 1; byte t = m.tile(cx, cz); kl[j][i] = klasse(t); haus[j][i] = CityMap.inside(cx, cz) && m.buildingId[CityMap.idx(cx, cz)] >= 0; if (haus[j][i]) kl[j][i] = 3; else if (kl[j][i] == 3) kl[j][i] = 0; }
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) { float f = .93f + r.nextFloat() * .07f - .1f * MathUtils.sin(x * .031f) * MathUtils.sin(y * .043f); float rx = Math.min(x, n - 1 - x), ry = Math.min(y, n - 1 - y), rand = Math.min(rx, ry); f *= rand < 16 ? .74f + rand * .016f : 1; float riss = 4 + 3 * MathUtils.sin((x + y * 3) * .11f) + 2.4f * MathUtils.sin((x * 3 - y) * .23f + nr); if (rand < riss) { p.drawPixel(x, y, 0); continue; }
            int i = x / P + 1, j = y / P + 1, k = kl[j][i], fx = x % P, fy = y % P; float cr = .93f * f, cg = .84f * f, cb = .63f * f; boolean strich = false; switch (k) { case 1 -> { cr *= .72f; cg *= .84f; cb *= 1.05f; strich = (y + (int) (2 * MathUtils.sin(x * .22f))) % 9 == 0; } case 2 -> { cr = .97f * f; cg = .92f * f; cb = .78f * f; } case 3 -> { cr *= .74f; cg *= .5f; cb *= .38f; strich = (x + y) % 6 == 0; } case 4 -> { cr *= .78f; cg *= .88f; cb *= .66f; strich = fy == 1 && fx > 0 && fx < 4 || fy == 2 && (fx == 1 || fx == 3) || fy == 3 && fx == 2; } default -> strich = (x * 7 + y * 13) % 97 == 0; }
            cr = Math.min(1, cr); cg = Math.min(1, cg); cb = Math.min(1, cb); boolean kante = fx == 0 && kl[j][i - 1] != k && (k == 1 || k == 3 || kl[j][i - 1] == 1 || kl[j][i - 1] == 3 || k == 2 || kl[j][i - 1] == 2) || fy == 0 && kl[j - 1][i] != k && (k == 1 || k == 3 || kl[j - 1][i] == 1 || kl[j - 1][i] == 3 || k == 2 || kl[j - 1][i] == 2); if (kante && r.nextFloat() < .93f) p.drawPixel(x, y, tinte); else if (strich) p.drawPixel(x, y, Color.rgba8888(cr * .68f, cg * .64f, cb * .58f, 1)); else p.drawPixel(x, y, Color.rgba8888(cr, cg, cb, 1)); }
        int kx = (int) ((ort.x / CityMap.CELL - (mx - ZELLEN / 2)) * P), ky = (int) ((ort.z / CityMap.CELL - (mz - ZELLEN / 2)) * P); for (int q = -8; q <= 8; q++) for (int d = -1; d <= 1; d++) { p.drawPixel(kx + q + d, ky + q, 0xc02818ff); p.drawPixel(kx + q + d, ky - q, 0xc02818ff); }
        // Gestrichelter Weg zum Kreuz, damit das Auge es findet
        float a = r.nextFloat() * MathUtils.PI2; for (int s = 14; s < 66; s++) if (s % 8 < 5) { a += .012f; int x = kx + (int) (MathUtils.sin(a) * s), y = ky + (int) (MathUtils.cos(a) * s); if (x > 9 && y > 9 && x < n - 10 && y < n - 10) { p.drawPixel(x, y, 0x8a3018ff); p.drawPixel(x + 1, y, 0x8a3018ff); } }
        karte = new Texture(p); p.dispose(); karte.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest); return karte;
    }
    /** Erster Tipp: die Gegend. Zweiter Tipp: ein Kreis auf der Karte. */
    public String gegend() { suche(); CityMap.PointOfInterest b = null; float bd = 1e18f; for (int i = 0; i < w.city.pois.size; i++) { CityMap.PointOfInterest o = w.city.pois.get(i); if (o.name == null || o.name.length() < 3) continue; float d = o.pos.dst2(ort.x, o.pos.y, ort.z); if (d < bd) { bd = d; b = o; } } String o = ch.blockcity.verkehr.Ortstafel.name(w, ort.x, ort.z); return tipps == 0 ? null : tipps == 1 ? "IRGENDWO BEI " + (o == null ? "DER KÜSTE" : o.toUpperCase(java.util.Locale.ROOT)) : "GANZ NAH BEI " + (b == null ? "DIR" : b.name.toUpperCase(java.util.Locale.ROOT)); }
    public boolean tippen() { if (tipps >= 2 || !w.spendMoney(TIPP, "Tipp")) return false; tipps++; merke(); if (tipps == 2) { suche(); Navigator g = Navigator.get(w); if (g != null) { Random r = new Random(nr); g.setWaypoint(ort.x + r.nextInt(80) - 40, ort.z + r.nextInt(80) - 40, "Schatz in der Nähe"); } } return true; }
    public static int tippPreis() { return TIPP; }

    @Override public void update(GameWorld world, float dt) {
        if (truheT >= 0) { truheT += dt; if (truheT > 9) truheT = -1; } Player p = w.player; if (p.dead || p.vehicle != null || w.city.fremd != null || w.city.keller != null) { grabT = 0; return; } suche(); float d = Vector3.dst2(ort.x, 0, ort.z, p.pos.x, 0, p.pos.z); if (d > 2.6f * 2.6f || truheT >= 0) { grabT = 0; return; }
        p.claimAction(grabT > 0 ? "WEITER GRABEN" : "GRABEN"); if (!w.controls.actionPressed) return; w.controls.actionPressed = false; p.geste = 7; p.gesteT = .8f; grabT++; AudioSystem.playAt("klack", p.pos, 1); w.camera.shake(.1f); if (grabT < 3) return; heben();
    }
    private void heben() {
        grabT = 0; truhe.set(ort); truheYaw = w.player.yaw * MathUtils.radiansToDegrees + 180; truheT = 0; int g = lohn(); w.addMoney(g, "Schatz gefunden"); AudioSystem.play("erfolg", .9f, 1); nr++; tipps = 0; gesucht = false; merke(); w.toast("In der Truhe liegt schon die nächste Karte. Handy, FREIZEIT, ABENTEUER", 6, GOLD); if (nr >= 5) Achievements.gib(w, "Kartenleser");
    }
    @Override public void render3d(GameWorld world, RenderContext ctx) {
        if (w.city.fremd != null || w.city.keller != null) return; Vector3 c = ctx.cam.position; if (gesucht && ort.dst2(c) < 70 * 70) { if (kreuz == null) modelle(); if (grabT > 0) { loch.transform.setToTranslation(ort).scale(.6f + grabT * .3f, 1, .6f + grabT * .3f); ctx.batch.render(loch, ctx.env); } else { kreuz.transform.setToTranslation(ort); ctx.batch.render(kreuz, ctx.env); } }
        if (truheT >= 0) { if (kreuz == null) modelle(); float auf = MathUtils.clamp((truheT - .7f) * 1.6f, 0, 1), hoch = MathUtils.clamp(truheT * 1.6f, 0, 1) - 1, weg = truheT > 8 ? 9 - truheT : 1; loch.transform.setToTranslation(truhe).scale(1.6f, 1, 1.6f); ctx.batch.render(loch, ctx.env); kiste.transform.setToTranslation(truhe.x, truhe.y + hoch * .9f, truhe.z).rotate(0, 1, 0, truheYaw).scale(weg, weg, weg); ctx.batch.render(kiste, ctx.env); deckel.transform.set(kiste.transform).translate(0, .62f, -.42f).rotate(1, 0, 0, -105 * auf); ctx.batch.render(deckel, ctx.env); if (auf > .2f) { schein.transform.setToTranslation(truhe.x, truhe.y + .8f, truhe.z).rotate(0, 1, 0, truheT * 40).scale(1, auf, 1); ctx.batch.render(schein, ctx.env); } }
    }
    private void modelle() {
        Bau b = new Bau(); b.ort(0, 0, 0, 38).q(0xa8321e, 0, .07f, 0, 2.1f, .06f, .3f).ort(0, 0, 0, -52).q(0xa8321e, 0, .075f, 0, 2.1f, .06f, .3f).ort(); b.q(0x7a5a38, 1.1f, .06f, .7f, .5f, .12f, .4f).q(0x7a5a38, -.9f, .05f, -.8f, .4f, .1f, .5f); kreuz = new ModelInstance(b.modell(Bau.matt()));
        loch = new ModelInstance(new Bau().rohr(0x4a3422, 0, .02f, 0, .9f, .1f, .75f, 10).rohr(0x2a1c12, 0, .1f, 0, .62f, .115f, .6f, 10).modell(Bau.matt())); b = new Bau(); b.q(0x7a4a22, 0, .3f, 0, 1.3f, .6f, .84f).q(0xd8a830, 0, .3f, .43f, .22f, .26f, .04f).q(0xffd050, 0, .6f, 0, 1.14f, .08f, .68f); for (int s = -1; s <= 1; s += 2) b.q(0xc08a28, s * .5f, .3f, 0, .1f, .63f, .88f); for (int i = 0; i < 7; i++) b.q(i % 2 == 0 ? 0xffe070 : 0xf0b429, -.42f + i * .14f, .67f, (i % 3 - 1) * .18f, .13f, .09f, .13f); kiste = new ModelInstance(b.modell(Bau.matt()));
        b = new Bau(); b.q(0x8a5428, 0, .13f, .42f, 1.32f, .26f, .86f).q(0xd8a830, 0, .06f, .86f, .24f, .16f, .05f); for (int s = -1; s <= 1; s += 2) b.q(0xc08a28, s * .5f, .14f, .42f, .1f, .29f, .9f); deckel = new ModelInstance(b.modell(Bau.matt())); b = new Bau(); for (int i = 0; i < 6; i++) { float a = i * MathUtils.PI2 / 6; b.farbe(0xffe890); b.dreieck(0, 0, 0, MathUtils.sin(a) * .9f, 2.6f, MathUtils.cos(a) * .9f, MathUtils.sin(a + .35f) * .9f, 2.6f, MathUtils.cos(a + .35f) * .9f); b.dreieck(0, 0, 0, MathUtils.sin(a + .35f) * .9f, 2.6f, MathUtils.cos(a + .35f) * .9f, MathUtils.sin(a) * .9f, 2.6f, MathUtils.cos(a) * .9f); } com.badlogic.gdx.graphics.g3d.Material mat = Bau.glas(.28f); mat.set(com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute.createEmissive(.8f, .7f, .3f, 1)); schein = new ModelInstance(b.modell(mat));
    }
    /** Nur für Tests. */
    public String debug(String a) { suche(); if (a.equals("hin")) { w.player.pos.set(ort.x + 1.8f, ort.y + .1f, ort.z + 1.8f); w.player.yaw = w.camera.yaw = -2.36f; w.camera.snapTo(w); } else if (a.equals("heben")) heben(); else if (a.equals("tipp")) tippen(); return "[SCHATZ] nr " + nr + " ort " + ort + " Tipp " + gegend() + " Lohn " + lohn(); }
}
