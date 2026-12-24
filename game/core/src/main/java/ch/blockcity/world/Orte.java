package ch.blockcity.world;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.economy.Immobilien;
import ch.blockcity.economy.MenuPanel;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.innen.Tuer;
import ch.blockcity.innen.Vorlage;
import ch.blockcity.minigames.Sites;
import ch.blockcity.missions.MarkerRenderer;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.weltraum.Bau;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Stadtpärke mit Trampolinen und Ententeich, dazu Kartensymbole für Coiffeur, Museum und Mietobjekte. */
public class Orte implements GameSystem {
    /** Zellen, bei denen ich ein passendes Haus für das Mietobjekt suche. Reihenfolge wie {@link Immobilien#NAMES}. */
    private static final int[][] MIET = {{430, 440}, {470, 470}, {500, 500}, {455, 425}, {410, 470}, {520, 440}, {637, 135}, {443, 555}, {645, 594}, {836, 500}, {828, 165}, {640, 832}};
    private static final float RAND = 20;
    private static final float[][] TRAMPOLIN = {{9, -10}, {13.5f, -10}, {11.2f, -5.5f}};
    public final CityMap.PointOfInterest[] miet = new CityMap.PointOfInterest[Immobilien.N];
    private final GameWorld w;
    private final float[][] park = new float[7][2];
    private int nPark;
    private ModelInstance bild, ente;
    private float uhr, futter;
    private final Vector3 v = new Vector3();

    public static Orte get(GameWorld w) { return w.system(Orte.class); }

    public Orte(GameWorld w) {
        this.w = w;
        CityMap m = w.city;
        float[] o = new float[2];
        for (int[] g : new int[][]{{CityMap.cellOf(m.playerSpawn.x), CityMap.cellOf(m.playerSpawn.z) + 8}, {380, 470}, {520, 480}, {637, 160}, {600, 400}, {450, 560}, {645, 610}, {173, 640}, {828, 180}}) {
            if (nPark == park.length || !Sites.find(m, CityMap.cellCenter(g[0]), CityMap.cellCenter(g[1]), 5, 5, 1, 90, -1, o)) continue;
            float tief = 1e9f, hoch = -1e9f; boolean nah = false;
            for (int i = -2; i <= 2; i++) for (int j = -2; j <= 2; j++) { float h = w.groundHeight(o[0] + i * 9.8f, o[1] + j * 9.8f, 0); tief = Math.min(tief, h); hoch = Math.max(hoch, h); }
            for (int i = 0; i < nPark; i++) nah |= Vector3.dst(o[0], 0, o[1], park[i][0], 0, park[i][1]) < 350;
            if (nah || hoch - tief > .4f) continue;
            Sites.belegen(m, o, 5, 5, false);
            float x = park[nPark][0] = o[0], z = park[nPark++][1] = o[1], y = Sites.ground(w, x, z) - .06f;
            m.pois.add(new CityMap.PointOfInterest("park", "Stadtpark", x, z - 17));
            m.fest(x - .9f, y, z - 9.9f, x + .9f, y + 2.4f, z - 8.1f);
            for (float[] b : BAUM) m.fest(x + b[0] - .3f, y, z + b[1] - .3f, x + b[0] + .3f, y + 4, z + b[1] + .3f);
        }
        if (System.getenv("BLOCKCITY_SCENARIO") != null) for (int i = 0; i < nPark; i++) System.out.println("[PARK] " + CityMap.cellOf(park[i][0]) + "," + CityMap.cellOf(park[i][1]));
    }

    boolean ersterPark(Vector3 aus) { if (nPark == 0) return false; aus.set(park[0][0], 0, park[0][1]); return true; }

    /** Erst wenn alle Haustüren stehen, kann ich Coiffeur, Museum und Mietobjekte eintragen. */
    public void nachTueren() {
        CityMap m = w.city;
        if (m.tueren != null) {
            orte(m, Vorlage.COIFFEUR, "coiffeur", "Coiffeur", 320, 40);
            orte(m, Vorlage.MUSEUM, "museum", "Museum", 600, 6);
            for (int i = 0; i < miet.length; i++) {
                Tuer t = naechste(m, CityMap.cellCenter(MIET[i][0]), CityMap.cellCenter(MIET[i][1]), i);
                if (t == null) continue;
                miet[i] = new CityMap.PointOfInterest("miete", Immobilien.schoen(i), t.x - t.nx * 1.8f, t.z - t.nz * 1.8f);
                m.pois.add(miet[i]);
            }
        }
    }

    private static void orte(CityMap m, Vorlage art, String typ, String name, float abstand, int hoechstens) {
        int n0 = m.pois.size;
        for (Tuer t : m.tueren.alle) {
            if (t.vorlage != art || m.pois.size - n0 >= hoechstens) continue;
            boolean nah = false;
            for (int i = n0; i < m.pois.size; i++) nah |= Vector3.dst(t.x, 0, t.z, m.pois.get(i).pos.x, 0, m.pois.get(i).pos.z) < abstand;
            if (!nah) m.pois.add(new CityMap.PointOfInterest(typ, name, t.x - t.nx * 1.5f, t.z - t.nz * 1.5f));
        }
    }
    private Tuer naechste(CityMap m, float x, float z, int bis) {
        Tuer best = null; float bd = Float.MAX_VALUE;
        for (Tuer t : m.tueren.alle) {
            float d = Vector3.dst2(t.x, 0, t.z, x, 0, z);
            if (d >= bd || t.ort != null) continue;
            boolean nah = false;
            for (int i = 0; i < bis; i++) nah |= miet[i] != null && Vector3.dst2(t.x, 0, t.z, miet[i].pos.x, 0, miet[i].pos.z) < 60 * 60;
            if (!nah) { bd = d; best = t; }
        }
        return best;
    }

    @Override public void update(GameWorld w, float dt) {
        uhr += dt; if (futter > 0) futter -= dt;
        if (w.player.vehicle != null || w.player.dead) return;
        Vector3 p = w.player.pos;
        for (int i = 0; i < nPark; i++) {
            float x = p.x - park[i][0], z = p.z - park[i][1];
            if (Math.abs(x) > RAND || Math.abs(z) > RAND) continue;
            float y = Sites.ground(w, park[i][0], park[i][1]) - .06f;
            for (float[] t : TRAMPOLIN) if (Math.hypot(x - t[0], z - t[1]) < 1.75f && p.y < y + .12f && w.player.vel.y <= 0) {
                w.player.vel.y = w.controls.jump ? 14.4f : 10.5f; w.player.onGround = false; // unter 15 m/s tut die Landung nicht weh
                ch.blockcity.audio.AudioSystem.play(w, "springen", .8f);
            }
            if (Math.hypot(x + 9, z - 7) < 8.6f && futter <= 0) {
                w.player.claimAction("ENTEN FÜTTERN");
                if (w.controls.actionPressed) { w.controls.actionPressed = false; futter = 14; w.player.health = Math.min(w.player.maxHealth, w.player.health + 5); w.toast("Quak!", 2f); }
            }
            return;
        }
        Immobilien im = Immobilien.get(w);
        if (im == null || w.wantedLevel > 0) return;
        for (int i = 0; i < miet.length; i++) {
            if (miet[i] == null || Vector3.dst2(p.x, 0, p.z, miet[i].pos.x, 0, miet[i].pos.z) > 2.4f * 2.4f || im.owns(i) || Math.abs(p.y - w.groundHeight(miet[i].pos.x, miet[i].pos.z, 0)) > 2) continue;
            w.player.claimAction("KAUFEN");
            if (w.controls.actionPressed) { w.controls.actionPressed = false; angebot(im, i); }
        }
    }
    private void angebot(Immobilien im, int i) {
        MenuPanel m = new MenuPanel(Immobilien.schoen(i));
        m.text = "Mietobjekt. Bringt " + MenuUi.chf(Immobilien.INCOME[i]) + " pro Spieltag, automatisch.";
        MenuUi.priceTag(m.add("Kaufen", MenuUi.chf(Immobilien.PRICE[i]), pp -> { if (im.buy(i)) { ch.blockcity.economy.SaveSystem s = ch.blockcity.economy.SaveSystem.get(w); if (s != null) s.save(); MenuUi.close(); } }), w.money, Immobilien.PRICE[i]);
        MenuUi.open(m);
    }

    private static final float[][] BAUM = {{-16, -15}, {-7, -16}, {7, -16}, {17, -16}, {-17, -4}, {17, 2}, {17, 11}, {9, 17}, {0, 17}, {-17, 16}, {3.5f, 11}, {-17, 6}};

    private void bauen() {
        Bau b = new Bau();
        b.q(0x6aa84c, 0, .03f, 0, 39.6f, .06f, 39.6f).q(0xd8c8a0, 0, .07f, -14, 3, .04f, 11).q(0xd8c8a0, 0, .07f, 4, 2.4f, .04f, 24).q(0xd8c8a0, 0, .075f, -2, 34, .04f, 2.4f).rohr(0xd8c8a0, 0, .04f, -9, 4, .1f, 4, 20);
        // Brunnen
        b.rohr(0xb0aca4, 0, 0, -9, 2, .5f, 2, 16).rohr(0x4aa0d8, 0, .4f, -9, 1.75f, .53f, 1.75f, 16).rohr(0xb0aca4, 0, .4f, -9, .35f, 1.7f, .25f, 10).rohr(0xb0aca4, 0, 1.6f, -9, .4f, 1.85f, .95f, 12).rohr(0x8ad0f0, 0, 1.8f, -9, .85f, 1.88f, .85f, 12);
        // Teich mit Steinen
        b.rohr(0x3a88c0, -9, .05f, 7, 7, .1f, 7, 26);
        java.util.Random r = new java.util.Random(7);
        for (int i = 0; i < 26; i++) { float a = i * MathUtils.PI2 / 26; b.brocken(i % 3 == 0 ? 0x989488 : 0xa8a498, -9 + MathUtils.sin(a) * 7.1f, .12f, 7 + MathUtils.cos(a) * 7.1f, .42f + r.nextFloat() * .2f, r); }
        for (int i = 0; i < 9; i++) { float a = r.nextFloat() * 6.28f, d = 5 + r.nextFloat() * 1.4f; b.rohr(0x48a040, -9 + MathUtils.sin(a) * d, .1f, 7 + MathUtils.cos(a) * d, .45f, .14f, .45f, 7); if (i % 3 == 0) b.q(0xf8b0d0, -9 + MathUtils.sin(a) * d, .22f, 7 + MathUtils.cos(a) * d, .2f, .14f, .2f); }
        for (float[] t : BAUM) {
            float g = .85f + r.nextFloat() * .4f; int f = new int[]{0x3f8a3a, 0x4c9a40, 0x357a38, 0xe890b8}[r.nextInt(4)], h = Bau.heller(f, 1.12f);
            b.rohr(0x6a4a30, t[0], 0, t[1], .28f, 2.6f * g, .2f, 7).q(f, t[0], 3.2f * g, t[1], 3 * g, 1.6f * g, 3 * g).q(h, t[0] + .2f, 4.5f * g, t[1] - .1f, 2 * g, 1.3f * g, 2 * g);
        }
        for (float[] t : TRAMPOLIN) { b.rohr(0x2858c0, t[0], .1f, t[1], 2.1f, .2f, 2.1f, 20).rohr(0x202028, t[0], .15f, t[1], 1.75f, .23f, 1.75f, 20).rohr(0xf0f0f0, t[0], .2f, t[1], .3f, .24f, .3f, 10); }
        for (int i = 0; i < 4; i++) { // Bänke
            float x = new float[]{-4.6f, 4.6f, 1.9f, 1.9f}[i], z = new float[]{-9, -9, 3, 8}[i], g = i == 0 ? -90 : i == 1 ? 90 : 90;
            b.ort(x, 0, z, g).q(0x8a5a30, 0, .5f, 0, 1.8f, .1f, .5f).q(0x8a5a30, 0, .85f, .25f, 1.8f, .4f, .08f).q(0x404448, -.7f, .25f, 0, .1f, .5f, .45f).q(0x404448, .7f, .25f, 0, .1f, .5f, .45f).ort();
        }
        // Spielplatz mit Sand, Rutschbahn und Schaukel
        b.q(0xe8d49a, 10, .08f, 7, 11, .06f, 8);
        for (int i = 0; i < 4; i++) b.q(0xe04040, 7 + (i % 2) * 1.4f, 1.6f, 9 + (i / 2) * 1.4f, .12f, 3.2f, .12f);
        b.q(0xffc030, 7.7f, 1.7f, 9.7f, 1.6f, .12f, 1.6f).q(0x3070d0, 7.7f, 3.3f, 9.7f, 2, .2f, 2);
        b.farbe(0x40b0e0).viereck(7.2f, .15f, 5.4f, 7.2f, 1.75f, 9, 8.2f, 1.75f, 9, 8.2f, .15f, 5.4f).viereck(8.2f, .15f, 5.4f, 8.2f, 1.75f, 9, 7.2f, 1.75f, 9, 7.2f, .15f, 5.4f);
        b.q(0xe04040, 11, 1.4f, 7, .12f, 2.8f, .12f).q(0xe04040, 15, 1.4f, 7, .12f, 2.8f, .12f).q(0xe04040, 13, 2.8f, 7, 4.2f, .12f, .12f);
        for (int i = 0; i < 2; i++) { float x = 12.2f + i * 1.6f; b.q(0x303030, x, .55f, 7, .6f, .08f, .3f).q(0x909090, x - .27f, 1.7f, 7, .03f, 2.2f, .03f).q(0x909090, x + .27f, 1.7f, 7, .03f, 2.2f, .03f); }
        for (int i = 0; i < 60; i++) { float x = -18 + r.nextFloat() * 36, z = r.nextBoolean() ? 14.5f + r.nextFloat() * 4 : -18.5f + r.nextFloat() * 3; if (Math.abs(x) < 2) continue; b.q(new int[]{0xf04848, 0xffd040, 0xf0f0f0, 0xb060e0}[r.nextInt(4)], x, .16f, z, .16f, .2f, .16f); }
        bild = ch.blockcity.render.Glanz.draussen(new ModelInstance(b.modell(Bau.matt())));
        ente = new ModelInstance(b.q(0xf4f0e4, 0, .14f, 0, .3f, .22f, .5f).q(0x2f7a48, 0, .36f, .2f, .18f, .26f, .18f).q(0xf0a020, 0, .36f, .34f, .1f, .06f, .14f).q(0xe0dccc, 0, .22f, -.28f, .2f, .1f, .12f).modell(Bau.matt()));
    }

    public void schatten(com.badlogic.gdx.graphics.g3d.ModelBatch batch, Vector3 m, float r) {
        if (bild != null) for (int i = 0; i < nPark; i++) if (Vector3.dst2(m.x, 0, m.z, park[i][0], 0, park[i][1]) < r * r) { bild.transform.setToTranslation(park[i][0], Sites.ground(w, park[i][0], park[i][1]) - .06f, park[i][1]); batch.render(bild); }
    }

    @Override public void render3d(GameWorld w, RenderContext ctx) {
        Vector3 k = ctx.cam.position;
        for (int i = 0; i < nPark; i++) {
            float x = park[i][0], z = park[i][1], d = Vector3.dst2(x, 0, z, k.x, 0, k.z);
            if (d > 330 * 330) continue;
            if (bild == null) bauen();
            float y = Sites.ground(w, x, z) - .06f;
            bild.transform.setToTranslation(x, y, z); ctx.draw(bild, v.set(x, y, z), 29);
            if (d > 80 * 80) continue;
            for (int e = 0; e < 5; e++) { // Die Enten ziehen ihre Kreise und kommen zum Futter
                float a = uhr * (.12f + e * .03f) + e * 1.3f, r = futter > 0 ? 1.2f + e * .5f : 2 + e * .9f, ex = -9 + MathUtils.sin(a) * r, ez = 7 + MathUtils.cos(a) * r;
                if (futter > 0) { float lx = w.player.pos.x - x + 9, lz = w.player.pos.z - z - 7, l = Math.max(.1f, (float) Math.hypot(lx, lz)), g = Math.min(1, Math.min(futter, 14 - futter)); ex += lx / l * 4 * g; ez += lz / l * 4 * g; }
                ente.transform.setToTranslation(x + ex, y + .08f + .02f * MathUtils.sin(uhr * 3 + e), z + ez).rotateRad(Vector3.Y, a + MathUtils.PI / 2); ctx.draw(ente, v.set(x + ex, y, z + ez), 1);
            }
        }
        Immobilien im = Immobilien.get(w);
        for (int i = 0; i < miet.length; i++) if (miet[i] != null && (im == null || !im.owns(i)) && miet[i].pos.dst2(k) < 60 * 60)
            MarkerRenderer.get().groundRing(ctx, miet[i].pos.x, w.groundHeight(miet[i].pos.x, miet[i].pos.z, 0) + .05f, miet[i].pos.z, 1.4f, Color.GOLD);
    }
}
