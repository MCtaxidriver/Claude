package ch.blockcity.world;

import ch.blockcity.GameWorld;
import ch.blockcity.Worlds;
import ch.blockcity.city.CityMap;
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
    private boolean steht, geholt;
    private ModelInstance baum, lichter, geschenke;
    private float uhr;

    /** Liegt gerade Schnee? Automatisch nach Kalender, in der Wetter-App kann ich es umstellen. */
    public static boolean an() { return Settings.winter == 1 || Settings.winter == 0 && (monat() == 12 || monat() <= 2); }

    private static long tag() { return Math.floorDiv(System.currentTimeMillis() + 3600000L, 86400000L); }
    /** Monat und Tag aus den Tagen seit 1970, weil die Kalenderklassen im Browser viel Platz brauchen. */
    static int datum(long tage) {
        long z = tage + 719468, e = z - Math.floorDiv(z, 146097L) * 146097L, j = (e - e / 1460 + e / 36524 - e / 146096) / 365, t = e - (365 * j + j / 4 - j / 100), m = (5 * t + 2) / 153;
        return (int) ((m < 10 ? m + 3 : m - 9) * 100 + t - (153 * m + 2) / 5 + 1);
    }
    private static long gemerkt = -1; private static int datum;
    private static int heute() { long t = tag(); if (t != gemerkt) { gemerkt = t; datum = datum(t); } return datum; }
    private static int monat() { return heute() / 100; }

    public Winter(GameWorld w) {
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
