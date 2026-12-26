package ch.blockcity.tier;

import ch.blockcity.GameWorld;
import ch.blockcity.Worlds;
import ch.blockcity.activities.Gangster;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.entity.Character;
import ch.blockcity.missions.Achievements;
import ch.blockcity.netz.Mitspieler;
import ch.blockcity.netz.Netz;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.weltraum.Bau;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Mein Haustier: läuft mit, findet Geld, warnt vor Banden und kann Tricks. Die Tiere der Mitspieler laufen bei mir auch mit. */
public final class Haustier implements GameSystem {
    public static final String PREFS = "blockcity_haustier"; public static final String[] ART = {"BERNER", "MOPS", "BÜSI", "HUHN", "GEISS", "PINGUIN"}, SATZ = {"Gross, treu, haart", "Klein, schnarcht laut", "Kommt mit, wenn es will", "Legt jeden Tag ein Ei", "Frisst auch Billette", "Niemand weiss, woher"}; public static final int[] PREIS = {1500, 900, 600, 200, 1200, 8000};
    private static final Color GOLD = new Color(1, .85f, .3f, 1), ROSA = new Color(1, .6f, .75f, 1); private final GameWorld w; private final Preferences p; private ModelInstance[][] bild;
    public int art = -1, besitz, liebe; public String name = ""; public float hunger = 1; private float funde = 70, warn, ei = 200, schreib, sendeT;
    /** Ein laufendes Tier. trick: 0 keiner, 1 Sitz, 2 Rolle, 3 Männchen. */
    static final class Lauf { int art; String name = ""; final Vector3 pos = new Vector3(), ziel = new Vector3(); float yaw, tempo, takt, still, trickT; int trick; boolean da; }
    private final Lauf mein = new Lauf(); private final java.util.HashMap<Integer, Lauf> fremde = new java.util.HashMap<>();
    public static Haustier get(GameWorld w) { return w.system(Haustier.class); }
    public Haustier(GameWorld w) { this.w = w; Preferences q = null; try { q = Gdx.app == null ? null : Gdx.app.getPreferences(Worlds.prefs(PREFS)); } catch (RuntimeException ignored) { } p = q; if (p != null) { art = p.getInteger("art", -1); besitz = p.getInteger("besitz", 0); liebe = p.getInteger("liebe", 0); name = p.getString("name", ""); hunger = p.getFloat("hunger", 1); } }
    private void merke() { if (p == null) return; p.putInteger("art", art); p.putInteger("besitz", besitz); p.putInteger("liebe", liebe); p.putString("name", name); p.putFloat("hunger", hunger); p.flush(); sendeT = 0; }
    public int herzen() { return Math.min(10, liebe / 12); }
    public String wie() { return name.isEmpty() ? ART[Math.max(0, art)] : name; }
    public void waehle(int i) { if ((besitz >> i & 1) == 0) { if (!w.spendMoney(PREIS[i], "Haustier")) return; besitz |= 1 << i; Achievements.gib(w, "Bester Freund"); if (name.isEmpty()) name = new String[]{"BÄRI", "WURSTLI", "MINKA", "BERTA", "HEIDI", "HERR FROST"}[i]; } art = art == i ? -1 : i; mein.da = false; merke(); }
    public void nenne(String s) { s = s.toUpperCase(java.util.Locale.ROOT).replaceAll("[^A-ZÄÖÜ0-9 ]", "").trim(); if (!s.isEmpty()) { name = s.length() > 12 ? s.substring(0, 12) : s; merke(); } }
    public String fuettern() { if (hunger > .92f) return wie() + " IST SATT"; if (!w.spendMoney(15, "Futter")) return "ZU WENIG GELD"; hunger = 1; liebe += 6; laut(mein); merke(); return wie() + " IST GLÜCKLICH"; }
    public void trick(int i) { mein.trick = i; mein.trickT = i == 1 ? 6 : 1.6f; liebe++; laut(mein); if (Netz.zusammen()) Netz.inst.sende("HR|" + i); }
    private void laut(Lauf l) { AudioSystem.playAt(new String[]{"hund", "hund", "miau", "gack", "maeh", "moewe"}[l.art], l.pos, .9f, l.art == 1 ? 1.35f : l.art == 0 ? .8f : 1); }
    /** HA Art und Name, HR Trick. */
    public void vonNetz(Mitspieler m, String[] q) { Lauf l = fremde.computeIfAbsent(m.nr, k -> new Lauf()); if (q[1].equals("HA")) { l.art = MathUtils.clamp(Integer.parseInt(q[2]), -1, ART.length - 1); l.name = q.length > 3 ? q[3] : ""; } else { l.trick = MathUtils.clamp(Integer.parseInt(q[2]), 0, 3); l.trickT = l.trick == 1 ? 6 : 1.6f; } }

    @Override public void update(GameWorld world, float dt) {
        if (w.city.fremd != null) return; mein.art = art; mein.name = name; if (Netz.zusammen() && (sendeT -= dt) <= 0) { sendeT = 6; Netz.inst.sende("HA|" + art + "|" + name); }
        if (art >= 0) { lauf(mein, w.player, dt); hunger = Math.max(0, hunger - dt / 900); if ((schreib -= dt) <= 0) { schreib = 60; merke(); } if (mein.da && w.player.vehicle == null) kann(dt); } else mein.da = false;
        for (var e : fremde.entrySet()) { Mitspieler m = Netz.inst == null ? null : Netz.inst.finde(e.getKey()); if (m == null || e.getValue().art < 0 || !m.hier(w) || m.pos.dst2(w.player.pos) > 120 * 120) e.getValue().da = false; else lauf(e.getValue(), m, dt); }
    }
    private void kann(float dt) {
        if ((warn -= dt) <= 0) { warn = 1.5f; for (int i = 0; i < w.npcs.size; i++) if (w.npcs.get(i) instanceof Gangster g && !g.dead && g.pos.dst2(mein.pos) < 30 * 30) { warn = 14; laut(mein); w.toast(wie() + " knurrt. Hier ist eine Bande in der Nähe.", 3, ROSA); break; } }
        if (hunger > .15f && (funde -= dt) <= 0) { funde = MathUtils.random(110, 200) - herzen() * 6; int g = MathUtils.random(2, 12) * 10 * (1 + herzen() / 3); laut(mein); w.addMoney(g, wie() + " hat etwas gefunden"); mein.trick = 3; mein.trickT = 1.6f; } if (art == 3 && (ei -= dt) <= 0) { ei = 400; w.addMoney(50, "Ein frisches Ei"); laut(mein); }
    }
    private void lauf(Lauf l, Character c, float dt) {
        if (c.vehicle != null || c.dead || w.city.etage != null || w.city.keller != null || c.pos.y > w.city.boden(c.pos.x, c.pos.z) + 40) { l.da = false; return; } float sn = MathUtils.sin(c.yaw), cs = MathUtils.cos(c.yaw); l.ziel.set(c.pos.x - sn * 1.3f + cs * 1.15f, c.pos.y, c.pos.z - cs * 1.3f - sn * 1.15f); if (!l.da || l.pos.dst2(l.ziel) > 26 * 26) { l.pos.set(l.ziel); l.da = true; l.yaw = c.yaw; } if (l.trickT > 0) l.trickT -= dt; else l.trick = 0;
        float dx = l.ziel.x - l.pos.x, dz = l.ziel.z - l.pos.z, d = (float) Math.sqrt(dx * dx + dz * dz), soll = l.trick == 1 ? 0 : d > 1.4f ? Math.min(11, 1.6f + d * 1.7f) : d > .5f && l.tempo > .4f ? 1.4f : 0; l.tempo += (soll - l.tempo) * Math.min(1, 7 * dt); if (l.tempo > .15f && d > .1f) { l.pos.x += dx / d * l.tempo * dt; l.pos.z += dz / d * l.tempo * dt; float a = MathUtils.atan2(dx, dz) - l.yaw; while (a > MathUtils.PI) a -= MathUtils.PI2; while (a < -MathUtils.PI) a += MathUtils.PI2; l.yaw += a * Math.min(1, 9 * dt); l.still = 0; } else l.still += dt; l.takt += l.tempo * dt * (l.art == 0 ? 3.4f : 5.5f);
        float g = w.groundHeight(l.pos.x, l.pos.z, c.pos.y + .6f); l.pos.y += (g - l.pos.y) * Math.min(1, 14 * dt); if (Math.abs(l.pos.y - g) > 2) l.pos.y = g;
    }

    // ---------------------------------------------------------------- Bild: Rumpf und vier Beine (oder zwei)
    private ModelInstance m(Bau b) { return new ModelInstance(b.modell(Bau.matt())); }
    private void bauen() {
        bild = new ModelInstance[ART.length][]; Bau b = new Bau(); int sw = 0x1c1c20, we = 0xf4f0e8, br = 0x9a5426;
        b.q(sw, 0, .62f, 0, .44f, .42f, .95f).q(we, 0, .54f, .47f, .3f, .34f, .06f).q(sw, 0, .92f, .58f, .36f, .36f, .36f).q(we, 0, .88f, .78f, .15f, .3f, .1f).q(we, 0, .8f, .84f, .2f, .14f, .16f).q(0x101010, 0, .85f, .93f, .1f, .07f, .04f).q(br, .12f, 1.0f, .77f, .07f, .05f, .03f).q(br, -.12f, 1.0f, .77f, .07f, .05f, .03f).q(0x101010, .1f, .94f, .77f, .05f, .05f, .03f).q(0x101010, -.1f, .94f, .77f, .05f, .05f, .03f).q(sw, .22f, .94f, .54f, .07f, .28f, .16f).q(sw, -.22f, .94f, .54f, .07f, .28f, .16f).q(sw, 0, .76f, -.6f, .11f, .12f, .36f).q(we, 0, .8f, -.8f, .1f, .1f, .12f).q(0xd02828, 0, .76f, .5f, .4f, .07f, .34f); ModelInstance r = m(b); b.q(sw, 0, -.15f, 0, .14f, .3f, .15f).q(br, 0, -.32f, 0, .15f, .12f, .17f); bild[0] = new ModelInstance[]{r, m(b)};
        int be = 0xd8b488; b.q(be, 0, .36f, 0, .34f, .3f, .55f).q(be, 0, .58f, .3f, .34f, .3f, .28f).q(0x2a2420, 0, .53f, .45f, .2f, .16f, .06f).q(0x101010, .09f, .62f, .45f, .07f, .07f, .03f).q(0x101010, -.09f, .62f, .45f, .07f, .07f, .03f).q(0x2a2420, .16f, .72f, .28f, .08f, .1f, .1f).q(0x2a2420, -.16f, .72f, .28f, .08f, .1f, .1f).q(be, 0, .54f, -.29f, .1f, .1f, .08f).q(0x3070c0, 0, .46f, .2f, .32f, .05f, .22f); r = m(b); b.q(be, 0, -.09f, 0, .1f, .2f, .11f); bild[1] = new ModelInstance[]{r, m(b)};
        int gr = 0x8a8a90; b.q(gr, 0, .36f, 0, .22f, .22f, .55f).q(0x5a5a60, 0, .475f, -.05f, .1f, .02f, .5f).q(gr, 0, .54f, .32f, .24f, .22f, .22f).q(we, 0, .49f, .43f, .12f, .08f, .03f).q(0x50c060, .06f, .56f, .435f, .05f, .05f, .02f).q(0x50c060, -.06f, .56f, .435f, .05f, .05f, .02f).q(gr, .08f, .68f, .32f, .07f, .09f, .05f).q(gr, -.08f, .68f, .32f, .07f, .09f, .05f).q(gr, 0, .56f, -.34f, .06f, .4f, .06f).q(we, 0, .77f, -.34f, .065f, .08f, .065f); r = m(b); b.q(gr, 0, -.1f, 0, .07f, .2f, .07f).q(we, 0, -.21f, .01f, .075f, .05f, .09f); bild[2] = new ModelInstance[]{r, m(b)};
        b.q(we, 0, .4f, 0, .3f, .3f, .38f).q(we, 0, .5f, -.22f, .2f, .26f, .1f).q(we, 0, .66f, .16f, .16f, .26f, .16f).q(0xe02828, 0, .83f, .16f, .05f, .1f, .16f).q(0xf0a020, 0, .67f, .28f, .07f, .05f, .1f).q(0xe02828, 0, .59f, .25f, .05f, .09f, .04f).q(0x101010, .085f, .71f, .19f, .01f, .04f, .04f).q(0x101010, -.085f, .71f, .19f, .01f, .04f, .04f).q(0xe0dcd0, .16f, .42f, -.02f, .03f, .2f, .28f).q(0xe0dcd0, -.16f, .42f, -.02f, .03f, .2f, .28f); r = m(b); b.q(0xf0a020, 0, -.12f, 0, .04f, .24f, .04f).q(0xf0a020, 0, -.23f, .04f, .12f, .03f, .14f); bild[3] = new ModelInstance[]{r, m(b)};
        b.q(we, 0, .66f, 0, .36f, .38f, .8f).q(br, 0, .68f, .22f, .37f, .39f, .37f).q(we, 0, .96f, .46f, .2f, .36f, .22f).q(br, 0, 1.06f, .58f, .2f, .22f, .32f).q(we, 0, .9f, .7f, .08f, .16f, .06f).q(0x6a6050, .07f, 1.26f, .46f, .05f, .24f, .06f).q(0x6a6050, -.07f, 1.26f, .46f, .05f, .24f, .06f).q(br, .16f, 1.08f, .48f, .14f, .06f, .08f).q(br, -.16f, 1.08f, .48f, .14f, .06f, .08f).q(we, 0, .84f, -.42f, .08f, .14f, .08f).q(0xd8a838, 0, .8f, .5f, .1f, .12f, .1f); r = m(b); b.q(we, 0, -.22f, 0, .09f, .46f, .1f).q(0x3a342c, 0, -.44f, 0, .1f, .06f, .12f); bild[4] = new ModelInstance[]{r, m(b)};
        b.q(sw, 0, .42f, 0, .36f, .6f, .32f).q(we, 0, .4f, .15f, .26f, .5f, .06f).q(sw, 0, .8f, .02f, .28f, .24f, .28f).q(we, 0, .78f, .15f, .2f, .12f, .04f).q(0xf0a020, 0, .77f, .22f, .08f, .06f, .14f).q(0x101010, .07f, .83f, .165f, .04f, .04f, .02f).q(0x101010, -.07f, .83f, .165f, .04f, .04f, .02f).q(sw, .21f, .46f, 0, .05f, .4f, .18f).q(sw, -.21f, .46f, 0, .05f, .4f, .18f).q(0xd02828, 0, .68f, .02f, .32f, .07f, .32f).q(0xd02828, .1f, .56f, .18f, .07f, .2f, .04f); r = m(b); b.q(0xf0a020, 0, -.06f, .03f, .13f, .06f, .2f); bild[5] = new ModelInstance[]{r, m(b)};
    }
    private static final float[][] BEINE = {{.15f, .34f, .43f}, {.11f, .17f, .2f}, {.07f, .2f, .26f}, {.08f, 0, .26f}, {.13f, .3f, .48f}, {.09f, 0, .1f}};
    @Override public void render3d(GameWorld world, RenderContext ctx) { if (w.city.fremd != null) return; if (mein.da && !w.camera.override) bild(mein, ctx); for (Lauf l : fremde.values()) if (l.da && l.art >= 0) bild(l, ctx); }
    private void bild(Lauf l, RenderContext ctx) {
        if (l.pos.dst2(ctx.cam.position) > 90 * 90 || !ctx.cam.frustum.sphereInFrustum(l.pos, 1.5f)) return; if (bild == null) bauen(); boolean vier = l.art != 3 && l.art != 5, sitzt = l.trick == 1 || l.still > 6 && vier; float hub = Math.abs(MathUtils.sin(l.takt)) * Math.min(.09f, l.tempo * .03f), kipp = l.trick == 3 ? -55 : sitzt ? -24 : 0, roll = l.trick == 2 ? 360 * MathUtils.clamp(1 - l.trickT / 1.6f, 0, 1) : l.art == 5 ? 10 * MathUtils.sin(l.takt) * Math.min(1, l.tempo) : 0; ModelInstance r = bild[l.art][0], b = bild[l.art][1]; float[] f = BEINE[l.art];
        r.transform.setToTranslation(l.pos.x, l.pos.y + hub - (sitzt ? f[2] * .28f : 0), l.pos.z).rotateRad(Vector3.Y, l.yaw); if (roll != 0) r.transform.translate(0, .3f, 0).rotate(Vector3.Z, roll).translate(0, -.3f, 0); if (kipp != 0) r.transform.translate(0, .1f, -f[1]).rotate(Vector3.X, kipp).translate(0, -.1f, f[1]); com.badlogic.gdx.math.Matrix4 t = r.transform.cpy(); ctx.batch.render(r, ctx.env); ctx.batch.flush();
        for (int s = -1; s <= 1; s += 2) for (int v = -1; v <= 1; v += 2) { if (!vier && v < 0) continue; float a = MathUtils.sin(l.takt + (s * v > 0 ? 0 : MathUtils.PI)) * Math.min(36, l.tempo * 14); if (sitzt && v < 0) a = -60; b.transform.set(t).translate(s * f[0], f[2], v * f[1]).rotate(Vector3.X, a); ctx.batch.render(b, ctx.env); ctx.batch.flush(); }
    }
    public void zeigeNamen(ch.blockcity.ui.Hud hud) { }
}
