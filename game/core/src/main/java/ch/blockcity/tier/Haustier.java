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
    private boolean test; /** Nur zum Testen. */ public Vector3 testOrt() { test = true; return mein.pos; }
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
    private ModelInstance m(Bau b) { return new ModelInstance(b.modell(Bau.glatt())); }
    private void bauen() {
        bild = new ModelInstance[ART.length][]; Bau b = new Bau(); int sw = 0x1c1c20, we = 0xf4f0e8, br = 0x9a5426, au = 0x101010; ModelInstance r, k, s;
        // Berner Sennenhund
        b.q(sw, 0, .62f, 0, .42f, .42f, .92f).q(sw, 0, .64f, .3f, .47f, .46f, .36f).q(sw, 0, .62f, -.32f, .45f, .42f, .3f).q(we, 0, .54f, .475f, .24f, .36f, .06f).q(we, 0, .41f, .38f, .2f, .08f, .2f).q(br, .15f, .56f, .47f, .08f, .16f, .05f).q(br, -.15f, .56f, .47f, .08f, .16f, .05f); r = m(b);
        b.q(sw, 0, 0, 0, .32f, .3f, .24f).q(sw, 0, .1f, .12f, .36f, .33f, .34f).q(we, 0, .15f, .295f, .09f, .26f, .02f).q(we, 0, .01f, .36f, .2f, .15f, .2f).q(au, 0, .07f, .465f, .1f, .07f, .03f).q(0xd86a70, 0, -.08f, .38f, .1f, .03f, .16f).q(0xd02828, 0, -.1f, 0, .37f, .07f, .3f).q(0xe0b840, 0, -.16f, .16f, .07f, .08f, .03f);
        for (int e = -1; e <= 1; e += 2) b.q(br, e * .11f, .2f, .295f, .08f, .05f, .02f).q(au, e * .11f, .13f, .295f, .06f, .06f, .02f).q(we, e * .1f, .145f, .306f, .018f, .018f, .006f).q(br, e * .14f, 0, .3f, .07f, .09f, .06f).q(sw, e * .2f, .1f, .06f, .06f, .28f, .17f); k = m(b);
        b.q(sw, 0, .06f, -.14f, .12f, .13f, .3f).q(sw, 0, .16f, -.3f, .13f, .2f, .16f).q(we, 0, .28f, -.33f, .11f, .12f, .13f); s = m(b); b.q(sw, 0, -.12f, 0, .16f, .3f, .18f).q(br, 0, -.26f, .01f, .15f, .1f, .16f).q(we, 0, -.33f, .03f, .165f, .08f, .21f); bild[0] = new ModelInstance[]{r, m(b), k, s};
        // Mops
        int be = 0xd8b488, ma = 0x2a2420; b.q(be, 0, .34f, 0, .34f, .3f, .5f).q(be, 0, .36f, .1f, .38f, .33f, .3f).q(0xe8cca4, 0, .24f, .16f, .26f, .1f, .26f); r = m(b);
        b.q(be, 0, .02f, 0, .3f, .24f, .22f).q(be, 0, .1f, .08f, .36f, .3f, .26f).q(ma, 0, .03f, .215f, .22f, .17f, .07f).q(au, 0, .09f, .255f, .08f, .05f, .02f).q(0xe88088, 0, -.05f, .25f, .06f, .06f, .02f).q(ma, 0, .19f, .215f, .14f, .02f, .01f).q(ma, 0, .225f, .213f, .1f, .02f, .01f).q(0x3070c0, 0, -.08f, .0f, .33f, .06f, .25f); for (int e = -1; e <= 1; e += 2) b.q(0xf4f0ec, e * .11f, .12f, .215f, .09f, .09f, .02f).q(au, e * .105f, .12f, .227f, .07f, .07f, .01f).q(0xffffff, e * .09f, .14f, .234f, .02f, .02f, .004f).q(ma, e * .17f, .2f, .06f, .07f, .11f, .12f); k = m(b);
        b.q(be, 0, .05f, -.04f, .09f, .14f, .08f).q(be, .03f, .11f, -.02f, .12f, .06f, .07f); s = m(b); b.q(be, 0, -.07f, 0, .115f, .2f, .13f).q(ma, 0, -.165f, .02f, .12f, .04f, .16f); bild[1] = new ModelInstance[]{r, m(b), k, s};
        // Büsi, getigert
        int gr = 0x8a8a90, st = 0x5a5a60; b.q(gr, 0, .35f, 0, .2f, .22f, .52f).q(gr, 0, .36f, .12f, .22f, .24f, .22f).q(gr, 0, .35f, -.18f, .22f, .23f, .2f).q(we, 0, .25f, .14f, .14f, .05f, .2f); for (int i = 0; i < 4; i++) b.q(st, 0, .38f, -.2f + i * .12f, .228f, .2f, .035f); r = m(b);
        b.q(gr, 0, .05f, .05f, .24f, .21f, .21f).q(we, 0, 0, .165f, .13f, .09f, .04f).q(0xe08a90, 0, .035f, .19f, .035f, .025f, .012f).q(st, 0, .15f, .157f, .03f, .06f, .006f).q(0xd8d8dc, 0, .0f, .185f, .3f, .008f, .006f).q(0xd8d8dc, 0, .02f, .185f, .28f, .008f, .006f); for (int e = -1; e <= 1; e += 2) b.q(0x60d070, e * .065f, .08f, .157f, .06f, .055f, .012f).q(au, e * .065f, .08f, .165f, .018f, .055f, .006f).q(gr, e * .08f, .17f, .04f, .08f, .08f, .06f).q(gr, e * .085f, .22f, .04f, .045f, .05f, .05f).q(0xe0a0a4, e * .08f, .17f, .073f, .045f, .05f, .006f).q(st, e * .06f, .15f, .157f, .03f, .05f, .006f); k = m(b);
        b.q(gr, 0, .04f, -.08f, .06f, .06f, .18f).q(gr, 0, .14f, -.17f, .06f, .24f, .06f).q(st, 0, .12f, -.17f, .064f, .04f, .064f).q(gr, 0, .3f, -.15f, .058f, .12f, .058f).q(st, 0, .37f, -.14f, .06f, .06f, .06f); s = m(b); b.q(gr, 0, -.08f, 0, .08f, .2f, .09f).q(we, 0, -.2f, .015f, .085f, .05f, .11f); bild[2] = new ModelInstance[]{r, m(b), k, s};
        // Huhn
        b.q(we, 0, .38f, 0, .28f, .28f, .36f).q(we, 0, .34f, .02f, .32f, .2f, .28f).q(we, 0, .48f, .12f, .2f, .18f, .18f).q(0xe0dcd0, .165f, .4f, -.02f, .03f, .18f, .26f).q(0xe0dcd0, -.165f, .4f, -.02f, .03f, .18f, .26f).q(0xd0ccbe, .175f, .35f, -.08f, .02f, .06f, .18f).q(0xd0ccbe, -.175f, .35f, -.08f, .02f, .06f, .18f); r = m(b);
        b.q(we, 0, .04f, 0, .15f, .22f, .15f).q(we, 0, .14f, .02f, .17f, .13f, .17f).q(0xe02828, 0, .235f, .05f, .04f, .07f, .06f).q(0xe02828, 0, .25f, -.01f, .04f, .09f, .06f).q(0xe02828, 0, .225f, -.06f, .04f, .06f, .05f).q(0xf0a020, 0, .13f, .13f, .06f, .045f, .08f).q(0xe02828, 0, .06f, .11f, .05f, .08f, .035f); for (int e = -1; e <= 1; e += 2) b.q(au, e * .087f, .16f, .05f, .008f, .04f, .04f); k = m(b);
        b.q(we, 0, .06f, -.03f, .16f, .2f, .07f).q(0xe0dcd0, .05f, .16f, -.05f, .05f, .14f, .06f).q(0xe0dcd0, -.05f, .16f, -.05f, .05f, .14f, .06f).q(we, 0, .19f, -.06f, .05f, .16f, .06f); s = m(b); b.q(0xf0a020, 0, -.12f, 0, .035f, .24f, .035f).q(0xf0a020, 0, -.23f, .05f, .03f, .025f, .13f).q(0xf0a020, .045f, -.23f, .035f, .03f, .025f, .1f).q(0xf0a020, -.045f, -.23f, .035f, .03f, .025f, .1f); bild[3] = new ModelInstance[]{r, m(b), k, s};
        // Geiss
        b.q(we, 0, .66f, 0, .34f, .38f, .78f).q(we, 0, .64f, -.05f, .4f, .3f, .5f).q(br, 0, .67f, .24f, .38f, .41f, .34f).q(0xe8b8a8, 0, .45f, -.18f, .2f, .1f, .2f).q(0xd8d4c8, 0, .86f, -.08f, .1f, .03f, .6f); r = m(b);
        b.q(we, 0, .05f, 0, .2f, .36f, .22f).q(br, 0, .24f, .1f, .2f, .22f, .24f).q(br, 0, .2f, .26f, .16f, .15f, .14f).q(we, 0, .2f, .336f, .1f, .11f, .02f).q(au, .035f, .22f, .348f, .025f, .02f, .006f).q(au, -.035f, .22f, .348f, .025f, .02f, .006f).q(we, 0, .08f, .26f, .07f, .16f, .06f).q(0x7a3a20, 0, .0f, .02f, .23f, .05f, .25f).q(0xd8a838, 0, -.06f, .13f, .1f, .12f, .1f); for (int e = -1; e <= 1; e += 2) b.q(0x6a6050, e * .06f, .4f, .06f, .05f, .14f, .06f).q(0x6a6050, e * .075f, .5f, .01f, .045f, .1f, .06f).q(0x5a5040, e * .09f, .55f, -.06f, .04f, .06f, .1f).q(0xe8c860, e * .102f, .27f, .13f, .01f, .06f, .07f).q(au, e * .107f, .27f, .13f, .01f, .025f, .06f).q(br, e * .17f, .29f, .02f, .15f, .06f, .08f); k = m(b);
        b.q(we, 0, .07f, -.03f, .08f, .15f, .07f); s = m(b); b.q(we, 0, -.12f, 0, .12f, .28f, .14f).q(we, 0, -.32f, 0, .08f, .2f, .09f).q(0x3a342c, 0, -.44f, .01f, .1f, .07f, .12f); bild[4] = new ModelInstance[]{r, m(b), k, s};
        // Pinguin mit Fliege
        b.q(sw, 0, .42f, 0, .34f, .56f, .3f).q(sw, 0, .3f, 0, .38f, .28f, .34f).q(we, 0, .4f, .145f, .26f, .5f, .05f).q(we, 0, .28f, .165f, .28f, .22f, .04f).q(sw, .215f, .46f, 0, .05f, .4f, .17f).q(sw, -.215f, .46f, 0, .05f, .4f, .17f).q(0xd02828, .06f, .62f, .17f, .09f, .08f, .04f).q(0xd02828, -.06f, .62f, .17f, .09f, .08f, .04f).q(0xa01818, 0, .62f, .18f, .05f, .05f, .04f); r = m(b);
        b.q(sw, 0, .1f, 0, .28f, .24f, .27f).q(sw, 0, .23f, -.01f, .2f, .05f, .2f).q(we, 0, .08f, .13f, .2f, .12f, .03f).q(0xf0a020, 0, .07f, .19f, .08f, .05f, .13f).q(0xf4c850, .142f, .06f, .02f, .01f, .1f, .12f).q(0xf4c850, -.142f, .06f, .02f, .01f, .1f, .12f); for (int e = -1; e <= 1; e += 2) b.q(au, e * .07f, .13f, .147f, .045f, .05f, .01f).q(0xffffff, e * .062f, .145f, .154f, .015f, .015f, .004f); k = m(b);
        b.q(sw, 0, .02f, -.05f, .14f, .07f, .12f); s = m(b); b.q(0xf0a020, 0, -.06f, .03f, .13f, .06f, .2f); bild[5] = new ModelInstance[]{r, m(b), k, s};
    }
    /** Drehpunkte von Kopf und Schwanz: Höhe und Tiefe. */
    private static final float[][] KOPF = {{.84f, .48f}, {.5f, .24f}, {.5f, .27f}, {.55f, .14f}, {.84f, .4f}, {.7f, 0}}, SCHWANZ = {{.74f, -.46f}, {.48f, -.25f}, {.42f, -.26f}, {.48f, -.18f}, {.8f, -.39f}, {.2f, -.17f}};
    private static final float[][] BEINE = {{.15f, .34f, .43f}, {.11f, .17f, .2f}, {.07f, .2f, .26f}, {.08f, 0, .26f}, {.13f, .3f, .48f}, {.09f, 0, .1f}};
    @Override public void render3d(GameWorld world, RenderContext ctx) { if (w.city.fremd != null) return; if (mein.da && (!w.camera.override || test)) bild(mein, ctx); for (Lauf l : fremde.values()) if (l.da && l.art >= 0) bild(l, ctx); }
    private void bild(Lauf l, RenderContext ctx) {
        if (l.pos.dst2(ctx.cam.position) > 90 * 90 || !ctx.cam.frustum.sphereInFrustum(l.pos, 1.5f)) return; if (bild == null) bauen(); boolean vier = l.art != 3 && l.art != 5, sitzt = l.trick == 1 || l.still > 6 && vier; float hub = Math.abs(MathUtils.sin(l.takt)) * Math.min(.09f, l.tempo * .03f), kipp = l.trick == 3 ? -55 : sitzt ? -24 : 0, roll = l.trick == 2 ? 360 * MathUtils.clamp(1 - l.trickT / 1.6f, 0, 1) : l.art == 5 ? 10 * MathUtils.sin(l.takt) * Math.min(1, l.tempo) : 0; ModelInstance r = bild[l.art][0], b = bild[l.art][1]; float[] f = BEINE[l.art];
        r.transform.setToTranslation(l.pos.x, l.pos.y + hub - (sitzt ? f[2] * .28f : 0), l.pos.z).rotateRad(Vector3.Y, l.yaw); if (roll != 0) r.transform.translate(0, .3f, 0).rotate(Vector3.Z, roll).translate(0, -.3f, 0); if (kipp != 0) r.transform.translate(0, .1f, -f[1]).rotate(Vector3.X, kipp).translate(0, -.1f, f[1]); com.badlogic.gdx.math.Matrix4 t = r.transform.cpy(); ctx.batch.render(r, ctx.env);
        float zeit = w.time, geh = Math.min(1, l.tempo), froh = l.trickT > 0 || l.tempo > 3 ? 1 : .35f; ModelInstance k = bild[l.art][2], s2 = bild[l.art][3]; float[] kp = KOPF[l.art], sp = SCHWANZ[l.art];
        float pick = l.art == 3 && geh < .2f ? 62 * Math.max(0, MathUtils.sin(zeit * 1.3f)) * Math.max(0, MathUtils.sin(zeit * 9)) : 0; // das Huhn pickt
        k.transform.set(t).translate(0, kp[0], kp[1] + (l.art == 3 ? .04f * MathUtils.sin(l.takt * 2) * geh : 0)).rotate(Vector3.Y, 26 * MathUtils.sin(zeit * .8f) * MathUtils.sin(zeit * .31f) * (1 - geh * .8f)).rotate(Vector3.X, -kipp * .7f + pick + 5 * MathUtils.sin(l.takt * 2) * geh); ctx.batch.render(k, ctx.env);
        s2.transform.set(t).translate(0, sp[0], sp[1]); if (l.art < 2 || l.art == 4) s2.transform.rotate(Vector3.Y, 34 * froh * MathUtils.sin(zeit * (l.art == 0 ? 9 : 14))); else if (l.art == 2) s2.transform.rotate(Vector3.Z, 16 * MathUtils.sin(zeit * 1.9f)).rotate(Vector3.X, 8 * MathUtils.sin(zeit * 1.2f)); else s2.transform.rotate(Vector3.Z, 9 * MathUtils.sin(zeit * 5) * geh); ctx.batch.render(s2, ctx.env);
        for (int s = -1; s <= 1; s += 2) for (int v = -1; v <= 1; v += 2) { if (!vier && v < 0) continue; float a = MathUtils.sin(l.takt + (s * v > 0 ? 0 : MathUtils.PI)) * Math.min(36, l.tempo * 14); if (sitzt && v < 0) a = -60; b.transform.set(t).translate(s * f[0], f[2], v * f[1]).rotate(Vector3.X, a); ctx.batch.render(b, ctx.env); }
    }
    public void zeigeNamen(ch.blockcity.ui.Hud hud) { }
}
