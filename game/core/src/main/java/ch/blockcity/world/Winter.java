package ch.blockcity.world;

import ch.blockcity.GameWorld;
import ch.blockcity.Worlds;
import ch.blockcity.city.CityMap;
import ch.blockcity.combat.CombatUtil;
import ch.blockcity.entity.Character;
import ch.blockcity.minigames.Sites;
import ch.blockcity.render.Glanz;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.ui.Settings;
import ch.blockcity.weltraum.Bau;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Von Dezember bis Februar liegt Schnee. Im Stadtpark beim Start stehen dann ein Christbaum mit einem Geschenk pro Tag und ein Schneemann. */
public class Winter implements GameSystem {
    public static final String PREFS = "blockcity_winter";
    private static final float BX = -10.5f, BZ = -9.5f, SX = 5.5f, SZ = 1.8f;
    private static final int[] FARBEN = {0xe03838, 0xf0c030, 0x3878e0, 0x40b050, 0xd050c0};
    private final Vector3 ort = new Vector3();
    private boolean steht, geholt, gesagt;
    private ModelInstance baum, lichter, geschenke;
    private float uhr;

    /** Zusammen liegt überall gleich viel Schnee: -1 = ich entscheide selber, 0 = keiner, 1 = Schnee. */
    public static int vorgabe = -1;
    /** Liegt gerade Schnee? Automatisch nach Kalender, in der Wetter-App kann ich es umstellen. */
    public static boolean an() { return vorgabe >= 0 ? vorgabe == 1 : Settings.winter == 1 || Settings.winter == 0 && (monat() == 12 || monat() <= 2); }

    private static long tag() { return Math.floorDiv(System.currentTimeMillis() + 3600000L, 86400000L); }
    /** Monat und Tag aus den Tagen seit 1970, weil die Kalenderklassen im Browser viel Platz brauchen. */
    static int datum(long tage) {
        long z = tage + 719468, e = z - Math.floorDiv(z, 146097L) * 146097L, j = (e - e / 1460 + e / 36524 - e / 146096) / 365, t = e - (365 * j + j / 4 - j / 100), m = (5 * t + 2) / 153;
        return (int) ((m < 10 ? m + 3 : m - 9) * 100 + t - (153 * m + 2) / 5 + 1);
    }
    private static long gemerkt = -1; private static int datum;
    private static int heute() { long t = tag(); if (t != gemerkt) { gemerkt = t; datum = datum(t); } return datum; }
    private static int monat() { return heute() / 100; }

    private final GameWorld w;

    public Winter(GameWorld w) {
        this.w = w;
        Orte o = Orte.get(w);
        if (!an() || o == null || !o.ersterPark(ort)) return;
        steht = true;
        float y = ort.y = Sites.ground(w, ort.x, ort.z) - .06f;
        w.city.fest(ort.x + BX - .6f, y, ort.z + BZ - .6f, ort.x + BX + .6f, y + 9, ort.z + BZ + .6f);
        w.city.fest(ort.x + SX - .5f, y, ort.z + SZ - .5f, ort.x + SX + .5f, y + 1.9f, ort.z + SZ + .5f);
        w.city.pois.add(new CityMap.PointOfInterest("park", "Christbaum", ort.x + BX, ort.z + BZ + 4));
        Preferences p = prefs();
        geholt = p != null && p.getLong("geschenk", 0) >= tag();
    }

    private static Preferences prefs() { try { return Gdx.app != null ? Gdx.app.getPreferences(Worlds.prefs(PREFS)) : null; } catch (Throwable t) { return null; } }

    @Override public void update(GameWorld w, float dt) {
        uhr += dt;
        if (baelle.size > 0 || raecher != null) fliegen(dt);
        if (steht && !geholt && !gesagt && w.time > 40 && w.wantedLevel == 0) { gesagt = true; w.toast("Unter dem Christbaum im Stadtpark liegt ein Geschenk", 5f, new Color(1f, .85f, .4f, 1)); }
        if (!steht || geholt || w.player.dead || w.player.vehicle != null) return;
        if (Vector3.dst2(w.player.pos.x, 0, w.player.pos.z, ort.x + BX, 0, ort.z + BZ + 2.6f) > 2.8f * 2.8f || Math.abs(w.player.pos.y - ort.y) > 2) return;
        geholt = true;
        int d = heute(), wert = d >= 1224 && d <= 1226 ? 5000 : 1000;
        w.addMoney(wert, null);
        w.toast((wert == 5000 ? "Frohe Weihnachten! " : "Ein Geschenk! ") + "+CHF " + wert, 4f, new Color(1f, .85f, .4f, 1));
        ch.blockcity.audio.AudioSystem.play(w, "cash", .9f);
        Preferences p = prefs();
        if (p != null) { p.putLong("geschenk", tag()); p.flush(); }
    }

    // ---------------------------------------------------------------- Schneebälle

    private static final class Ball { final Vector3 pos = new Vector3(), vel = new Vector3(); Character wer; String name; boolean fremd, krume; float zeit; }
    private static final String[] AUA = {"He!", "Na warte!", "Daneben ist auch vorbei. Ach nein.", "Kalt!", "Das gibt Rache!", "Im Kragen! Im Kragen!", "Guter Wurf."};
    private final com.badlogic.gdx.utils.Array<Ball> baelle = new com.badlogic.gdx.utils.Array<>();
    private ModelInstance ball;
    private Character raecher; private float rache, ruhe;
    private final Vector3 v1 = new Vector3(), v2 = new Vector3();
    private static final float FALL = 14;

    private Ball neu(Character wer, Vector3 von) {
        while (baelle.size > 90) baelle.removeIndex(0);
        Ball b = new Ball(); b.pos.set(von); b.wer = wer; b.zeit = 4; baelle.add(b); return b;
    }
    public void werfen(Character wer, Vector3 von, Vector3 nach) {
        Ball b = neu(wer, von);
        float d = Vector3.dst(von.x, 0, von.z, nach.x, 0, nach.z), t = MathUtils.clamp(d / 24, .15f, 1.5f), k = Math.min(1, 36 / Math.max(1, d));
        b.vel.set((nach.x - von.x) * k / t, (nach.y - von.y) * k / t + .5f * FALL * t, (nach.z - von.z) * k / t);
        ch.blockcity.audio.AudioSystem.playAt("schwung", von, .7f);
        ch.blockcity.netz.Netz n = ch.blockcity.netz.Netz.inst;
        if (wer == w.player && n != null) n.schneeball(b.pos, b.vel);
    }
    /** Ein Freund wirft. Ob mich der Ball trifft, entscheide ich bei mir. */
    public void fremderBall(Character wer, String name, float x, float y, float z, float vx, float vy, float vz) {
        Ball b = neu(wer, v1.set(x, y, z)); b.vel.set(vx, vy, vz); b.name = name; b.fremd = true;
    }

    private void fliegen(float dt) {
        ruhe -= dt;
        if (raecher != null && (rache -= dt) < 0) {
            Character r = raecher; raecher = null;
            if (!r.dead && !r.removed && r.knockdownTimer <= 0 && r.vehicle == null && r.pos.dst2(w.player.pos) < 28 * 28) {
                r.yaw = MathUtils.atan2(w.player.pos.x - r.pos.x, w.player.pos.z - r.pos.z); r.punchTimer = .28f;
                werfen(r, v2.set(r.pos.x + r.forwardX() * .5f, r.pos.y + 1.6f, r.pos.z + r.forwardZ() * .5f), v1.set(w.player.pos.x + MathUtils.random(-.7f, .7f), w.player.pos.y + 1.2f, w.player.pos.z + MathUtils.random(-.7f, .7f)));
            }
        }
        for (int i = baelle.size - 1; i >= 0; i--) {
            Ball b = baelle.get(i);
            b.vel.y -= FALL * dt; b.zeit -= dt;
            if (b.krume) { b.pos.mulAdd(b.vel, dt); if (b.zeit <= 0) baelle.removeIndex(i); continue; }
            float weg = b.vel.len() * dt;
            CombatUtil.Hit h = CombatUtil.raycast(w, b.pos, v1.set(b.vel).nor(), weg, b.wer, b.wer == null ? null : b.wer.vehicle);
            Vector3 p = w.player.pos;
            boolean ich = b.wer != w.player && !w.player.dead && Math.hypot(b.pos.x - p.x, b.pos.z - p.z) < .7f && b.pos.y > p.y && b.pos.y < p.y + 1.9f;
            boolean treffer = ich || h.actor != null || h.solid;
            if (treffer) v2.set(ich ? b.pos : h.point);
            else { b.pos.mulAdd(b.vel, dt); if (b.pos.y < w.groundHeight(b.pos.x, b.pos.z, b.pos.y)) { treffer = true; v2.set(b.pos); } }
            if (!treffer) { if (b.zeit <= 0) baelle.removeIndex(i); continue; }
            baelle.removeIndex(i);
            ch.blockcity.audio.AudioSystem.playAt("schritt_sand", v2, 1);
            for (int k = 0; k < 9; k++) { Ball s = neu(null, v2); s.krume = true; s.zeit = .3f + MathUtils.random(.3f); s.vel.set(MathUtils.random(-2.4f, 2.4f), MathUtils.random(.5f, 3.4f), MathUtils.random(-2.4f, 2.4f)); }
            if (ich) { if (ruhe <= 0) { ruhe = 2.5f; w.toast(b.name == null ? "Voll erwischt!" : b.name + " trifft dich mit einem Schneeball", 2); Settings.vibrate(30); } }
            if (System.getenv("BLOCKCITY_SCENARIO") != null) System.out.println("[BALL] ich=" + ich + " " + (h.actor == null ? "Boden" : h.actor.getClass().getSimpleName()) + " fremd=" + b.fremd);
            if (!ich && b.wer == w.player && h.actor instanceof Character c && !c.dead && !(c instanceof ch.blockcity.netz.Mitspieler)) {
                ch.blockcity.npc.Sprechblasen.sag(w, c, AUA[MathUtils.random(AUA.length - 1)], true);
                if (raecher == null && c instanceof ch.blockcity.npc.Pedestrian && MathUtils.randomBoolean(.6f)) { raecher = c; rache = .9f; }
            }
        }
    }

    private void bauen() {
        Bau b = new Bau(), l = new Bau();
        b.rohr(0x6a4a30, BX, 0, BZ, .45f, 1.4f, .4f, 8);
        for (int i = 0; i < 6; i++) {
            float br = 5.2f - i * .8f, y = 1.6f + i * 1.15f;
            b.q(i % 2 == 0 ? 0x2f6e38 : 0x37803f, BX, y, BZ, br, .75f, br).q(0x2a6434, BX, y + .55f, BZ, br - .7f, .4f, br - .7f);
            for (int k = 0; k < 4; k++) for (int s = -1; s <= 1; s++) {
                float q = s * br * .33f, r = br / 2 + .06f;
                l.q(FARBEN[(i + k + s + 5) % 5], BX + (k == 0 ? r : k == 1 ? -r : q), y - .1f + (s == 0 ? -.12f : .1f), BZ + (k == 2 ? r : k == 3 ? -r : q), .2f, .2f, .2f);
            }
        }
        l.q(0xffe070, BX, 8.75f, BZ, .35f, 1.1f, .35f).q(0xffe070, BX, 8.8f, BZ, 1.1f, .35f, .35f).q(0xffe070, BX, 8.8f, BZ, .35f, .35f, 1.1f);
        // Schneemann mit Zylinder
        b.q(0xf4f8fc, SX, .4f, SZ, .95f, .8f, .95f).q(0xf4f8fc, SX, 1.05f, SZ, .72f, .6f, .72f).q(0xf4f8fc, SX, 1.55f, SZ, .5f, .45f, .5f)
                .q(0x202024, SX, 1.82f, SZ, .66f, .08f, .66f).q(0x202024, SX, 2.02f, SZ, .42f, .36f, .42f).q(0xf08020, SX, 1.53f, SZ - .36f, .09f, .09f, .3f)
                .q(0x202024, SX - .12f, 1.65f, SZ - .26f, .07f, .07f, .04f).q(0x202024, SX + .12f, 1.65f, SZ - .26f, .07f, .07f, .04f)
                .q(0xc83030, SX, 1.32f, SZ, .6f, .12f, .6f).q(0x6a4a30, SX, 1.15f, SZ, 1.9f, .07f, .07f);
        baum = Glanz.draussen(new ModelInstance(b.modell(Bau.matt())));
        lichter = new ModelInstance(l.modell(Bau.leuchten(.35f, .3f, .2f)));
        Bau g = new Bau();
        float[][] pl = {{-1.1f, 2.7f, .8f}, {0, 2.9f, .6f}, {1.1f, 2.6f, .9f}, {.4f, 3.7f, .5f}, {-.6f, 3.6f, .55f}};
        for (int i = 0; i < pl.length; i++) {
            float x = BX + pl[i][0], z = BZ + pl[i][1], s = pl[i][2];
            g.q(FARBEN[i], x, .1f + s / 2, z, s, s, s).q(FARBEN[(i + 1) % 5], x, .12f + s / 2, z, s * .2f, s * 1.04f, s * 1.04f).q(FARBEN[(i + 1) % 5], x, .12f + s / 2, z, s * 1.04f, s * 1.04f, s * .2f);
        }
        geschenke = new ModelInstance(g.modell(Bau.matt()));
    }

    @Override public void render3d(GameWorld w, RenderContext ctx) {
        if (baelle.size > 0 && ball == null) ball = new ModelInstance(new Bau().q(0xffffff, 0, 0, 0, .17f, .17f, .17f).q(0xf0f6ff, 0, 0, 0, .21f, .11f, .11f).q(0xf0f6ff, 0, 0, 0, .11f, .21f, .11f).modell(Bau.matt()));
        for (Ball b : baelle) { float g = b.krume ? .38f : 1; ball.transform.setToTranslation(b.pos).scale(g, g, g); ctx.draw(ball, b.pos, .3f); }
        if (!steht || ctx.cam.position.dst2(ort) > 300 * 300) return;
        if (baum == null) bauen();
        baum.transform.setToTranslation(ort); ctx.draw(baum, ort, 18);
        float h = (.75f + .25f * MathUtils.sin(uhr * 2.4f)) * (w.dayTime < 7 || w.dayTime > 18.5f ? 1.7f : 1);
        ((com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute) lichter.materials.first().get(com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute.Emissive)).color.set(.5f * h, .42f * h, .28f * h, 1);
        lichter.transform.setToTranslation(ort); ctx.draw(lichter, ort, 18);
        if (!geholt) { geschenke.transform.setToTranslation(ort); ctx.draw(geschenke, ort, 18); }
    }

    public void schatten(com.badlogic.gdx.graphics.g3d.ModelBatch batch, Vector3 m, float r) {
        if (baum != null && Vector3.dst2(m.x, 0, m.z, ort.x, 0, ort.z) < r * r) batch.render(baum);
    }
}
