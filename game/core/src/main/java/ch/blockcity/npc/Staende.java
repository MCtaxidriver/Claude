package ch.blockcity.npc;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Player;
import ch.blockcity.innen.Tuer;
import ch.blockcity.render.CityRenderer;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder;
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import java.util.Random;

/** Verkaufsstände auf dem Trottoir: Marroni, Bratwurst, Glace und Kaffee. Eine Person verkauft, ab und zu steht jemand an. */
public final class Staende implements GameSystem {
    private static final String[] NAME = {"Marroni", "Bratwurst", "Glace", "Kaffee"};
    private static final int[] PREIS = {5, 8, 4, 5};
    private static final float[] GUT = {0.15f, 0.3f, 0.12f, 0.15f};
    private static final int[] ESSEN = {Handsachen.BECHER, Handsachen.WURST, Handsachen.GLACE, Handsachen.BECHER};
    private static final int[] DACH = {0xb03a2a, 0xe0a030, 0x58b0d8, 0x4a7a4a}, THEKE = {0x5a3a24, 0xb8342c, 0xf0ece0, 0x3a2c24};
    private static final float TIEF = 1.1f, BREIT = 2.2f;

    public static final class Stand {
        public int art; public float x, z, yaw; float y = Float.NaN;
        Pedestrian wirt; final Pedestrian[] gaeste = new Pedestrian[3];
        ModelInstance bild;
    }
    public final Array<Stand> alle = new Array<>();
    private Array<Model> modelle;
    private float suche, satt;
    private Stand nah;
    private final Vector3 v = new Vector3();

    public static Staende get(GameWorld w) { return w.system(Staende.class); }

    /** Erst wenn alle Haustüren stehen, damit kein Stand einen Eingang versperrt. */
    public void aufstellen(GameWorld w) {
        CityMap c = w.city;
        Random r = new Random(c.seed * 7 + 5);
        float[] o = new float[4];
        for (int versuch = 0; versuch < 60000 && alle.size < 70; versuch++) {
            int cx = 3 + r.nextInt(CityMap.SIZE - 6), cz = 3 + r.nextInt(CityMap.SIZE - 6), dir = -1;
            if (c.tile(cx, cz) != CityMap.SIDEWALK) continue;
            // Genau eine Strassenseite, die anderen Nachbarn sind Trottoir oder Haus: so steht der Stand nie an einer Ecke
            int strassen = 0;
            for (int d = 0; d < 4; d++) if (c.isRoad(cx + Pedestrian.DX[d], cz + Pedestrian.DZ[d])) { strassen++; dir = d; }
            if (strassen != 1) continue;
            boolean frei = true;
            for (int i = -1; i <= 1 && frei; i++) for (int k = -1; k <= 1; k++) if (CityRenderer.busStopSpot(c, cx + i, cz + k, o) || CityRenderer.sidewalkBenchSeat(c, cx + i, cz + k, o)) frei = false;
            float x = CityMap.cellCenter(cx) - Pedestrian.DX[dir] * 0.4f, z = CityMap.cellCenter(cz) - Pedestrian.DZ[dir] * 0.4f;
            for (Tuer t : c.tueren.alle) if (Math.abs(t.x - x) < 7 && Math.abs(t.z - z) < 7) { frei = false; break; }
            for (int i = -1; i <= 1 && frei; i++) for (int k = -1; k <= 1; k++) if (ch.blockcity.city.Mobiliar.art(c, cx + i, cz + k, o) != 0 && Math.abs(o[0] - x) < 3 && Math.abs(o[1] - z) < 3) frei = false;
            for (CityMap.PointOfInterest p : c.pois) if (Math.abs(p.pos.x - x) < 9 && Math.abs(p.pos.z - z) < 9) { frei = false; break; }
            for (Stand s : alle) if (Math.abs(s.x - x) < 90 && Math.abs(s.z - z) < 90) { frei = false; break; }
            for (int i = 0; i + 4 < c.extraBoxes.size && frei; i += 5)
                if (x > c.extraBoxes.get(i) - 2 && x < c.extraBoxes.get(i + 2) + 2 && z > c.extraBoxes.get(i + 1) - 2 && z < c.extraBoxes.get(i + 3) + 2) frei = false;
            if (!frei || !ch.blockcity.city.Mobiliar.frei(c, x, z, 1.4f)) continue;
            Stand s = new Stand();
            s.art = c.districtAt(x, z) == CityMap.D_BEACH || c.districtAt(x, z) == CityMap.D_RESORT ? 2 : r.nextInt(NAME.length);
            s.x = x; s.z = z; s.yaw = MathUtils.atan2(Pedestrian.DX[dir], Pedestrian.DZ[dir]); // Theke schaut zur Strasse
            alle.add(s);
            boolean quer = Pedestrian.DX[dir] != 0;
            float hx = (quer ? TIEF : BREIT) / 2, hz = (quer ? BREIT : TIEF) / 2;
            c.addBox(x - hx, z - hz, x + hx, z + hz, 1.1f);
        }
    }

    private static float px(Stand s, float vor, float seite) { return s.x + MathUtils.sin(s.yaw) * vor + MathUtils.cos(s.yaw) * seite; }
    private static float pz(Stand s, float vor, float seite) { return s.z + MathUtils.cos(s.yaw) * vor - MathUtils.sin(s.yaw) * seite; }

    @Override public void update(GameWorld w, float dt) {
        Player p = w.player;
        satt -= dt;
        if ((suche -= dt) <= 0) { suche = 0.5f; personal(w); }
        if (nah == null || p.vehicle != null || p.dead || p.pos.y > w.groundHeight(nah.x, nah.z, 0.5f) + 2) return;
        float dx = p.pos.x - nah.x, dz = p.pos.z - nah.z;
        if (dx * dx + dz * dz > 2.6f * 2.6f || nah.wirt == null || nah.wirt.dead || nah.wirt.state != Pedestrian.State.SCRIPTED) return;
        if (p.reachVehicle != null) return;
        p.claimAction(NAME[nah.art].toUpperCase(java.util.Locale.ROOT));
        if (!w.controls.actionPressed) return;
        w.controls.actionPressed = false;
        if (satt > 0) { w.toast("Zuerst fertig essen.", 1.5f); return; }
        if (!w.spendMoney(PREIS[nah.art], NAME[nah.art])) return;
        satt = 3;
        p.health = Math.min(p.maxHealth, p.health + GUT[nah.art] * p.maxHealth);
        AudioSystem.play(w, "cash", 0.6f);
        w.toast("\"En Guete!\" +" + Math.round(GUT[nah.art] * 100) + " % Gesundheit", 2.5f, new Color(0.5f, 1f, 0.6f, 1));
    }

    /** Verkäufer und Kundschaft gibt es nur in meiner Nähe. */
    private void personal(GameWorld w) {
        PedestrianSystem ps = w.system(PedestrianSystem.class);
        float best = 1e9f; nah = null;
        for (Stand s : alle) {
            float d = v.set(s.x, 0, s.z).dst(w.player.pos.x, 0, w.player.pos.z);
            if (d < best) { best = d; nah = s; }
            if (d < 75) {
                if (s.wirt == null) {
                    s.wirt = ps.spawnAt(w, px(s, -0.95f, 0), pz(s, -0.95f, 0), s.art == 1 ? Rolle.KOCH : Rolle.VERKAUF);
                    s.wirt.setScripted(true); s.wirt.accessory = 0; s.wirt.dogType = -1; s.wirt.yaw = s.yaw;
                }
                // Über Mittag und am Feierabend steht eine kleine Schlange davor, sonst kommt ab und zu jemand
                float h = w.dayTime;
                boolean stoss = h > 11.4f && h < 13.6f || h > 17.5f && h < 19f;
                for (int i = 0; i < s.gaeste.length; i++) {
                    Pedestrian g = s.gaeste[i];
                    if (g != null && !g.removed && !g.dead && g.state == Pedestrian.State.ANSTEHEN) continue;
                    s.gaeste[i] = null;
                    if (d < 26 || w.rnd.nextFloat() > (stoss ? 0.3f : i == 0 && Tageslauf.menge(h, false) > 0.5f ? 0.04f : 0f)) continue;
                    float vor = 1.2f + i * 0.35f, seite = 0.35f - i * 0.85f;
                    if (ps.sichtbar(w, px(s, vor, seite), pz(s, vor, seite))) continue;
                    Rolle r = Tageslauf.rolle(w.city.districtAt(s.x, s.z), CityMap.SIDEWALK, h, false, w.rnd);
                    g = s.gaeste[i] = ps.spawnAt(w, px(s, vor, seite), pz(s, vor, seite), r == Rolle.KIND || r == Rolle.JOGGER ? Rolle.PASSANT : r);
                    g.anstehen(g.pos.x, g.pos.z, s.yaw + MathUtils.PI + i * 0.25f, ESSEN[s.art], 25 + w.rnd.nextFloat() * 30);
                }
            } else if (d > 95 && s.wirt != null) { s.wirt.removed = true; s.wirt = null; java.util.Arrays.fill(s.gaeste, null); }
        }
    }

    // ---------- Bild ----------
    private static void quader(MeshPartBuilder b, int farbe, float x, float y, float z, float sx, float sy, float sz) {
        b.setColor((farbe >> 16 & 255) / 255f, (farbe >> 8 & 255) / 255f, (farbe & 255) / 255f, 1);
        BoxShapeBuilder.build(b, x, y, z, sx, sy, sz);
    }

    private void bauen(GameWorld w) {
        modelle = new Array<>();
        for (int a = 0; a < NAME.length; a++) {
            var mb = w.models.builder();
            mb.begin();
            MeshPartBuilder b = mb.part("stand", GL20.GL_TRIANGLES, Usage.Position | Usage.Normal | Usage.ColorPacked, new Material(ColorAttribute.createDiffuse(Color.WHITE)));
            quader(b, THEKE[a], 0, 0.55f, 0, BREIT, 0.8f, TIEF);
            quader(b, 0xd8d2c4, 0, 0.98f, 0, BREIT + 0.1f, 0.07f, TIEF + 0.1f);
            for (int i = -1; i <= 1; i += 2) {
                quader(b, 0x22242a, i * 0.8f, 0.16f, 0.56f, 0.34f, 0.32f, 0.1f); // Räder
                quader(b, 0x8a8c90, i * (BREIT / 2 - 0.05f), 1.6f, 0.45f, 0.06f, 1.2f, 0.06f);
                quader(b, 0x8a8c90, i * (BREIT / 2 - 0.05f), 1.6f, -0.45f, 0.06f, 1.2f, 0.06f);
            }
            for (int i = 0; i < 6; i++) quader(b, i % 2 == 0 ? DACH[a] : 0xf4f0e6, -1.05f + i * 0.42f, 2.24f, 0.1f, 0.42f, 0.1f, 1.7f);
            for (int i = 0; i < 6; i++) quader(b, i % 2 == 0 ? DACH[a] : 0xf4f0e6, -1.05f + i * 0.42f, 2.1f, 0.94f, 0.42f, 0.2f, 0.04f);
            switch (a) {
                case 0 -> { quader(b, 0x2a2a2e, 0, 1.12f, 0, 0.8f, 0.22f, 0.7f); for (int i = 0; i < 9; i++) quader(b, i % 2 == 0 ? 0x6a3418 : 0x824420, -0.24f + i % 3 * 0.24f, 1.27f, -0.2f + i / 3 * 0.2f, 0.14f, 0.1f, 0.13f); }
                case 1 -> { quader(b, 0x3a3c42, 0, 1.08f, 0, 1.1f, 0.14f, 0.7f); for (int i = 0; i < 6; i++) quader(b, 0xc07838, -0.42f + i * 0.17f, 1.19f, 0, 0.1f, 0.09f, 0.42f); quader(b, 0xe8c030, 0.85f, 1.14f, 0.2f, 0.12f, 0.26f, 0.12f); quader(b, 0xc02a20, 0.85f, 1.14f, 0, 0.12f, 0.26f, 0.12f); }
                case 2 -> { int[] g = {0xf4c0d0, 0xf4ecd0, 0x7a4a30, 0xa8d8a0}; for (int i = 0; i < 4; i++) quader(b, g[i], -0.6f + i * 0.4f, 1.06f, 0, 0.32f, 0.12f, 0.6f); quader(b, 0xd8a050, 0.92f, 1.2f, 0, 0.12f, 0.36f, 0.12f); quader(b, 0xf4ecd0, 0.92f, 1.44f, 0, 0.2f, 0.16f, 0.2f); }
                default -> { quader(b, 0xb8bcc4, -0.4f, 1.24f, 0, 0.8f, 0.46f, 0.5f); quader(b, 0x2a2a2e, -0.4f, 1.2f, 0.27f, 0.6f, 0.16f, 0.06f); for (int i = 0; i < 4; i++) quader(b, 0xf4f0e6, 0.3f + i % 2 * 0.2f, 1.08f, -0.1f + i / 2 * 0.2f, 0.11f, 0.13f, 0.11f); }
            }
            modelle.add(mb.end());
        }
    }

    @Override public void render3d(GameWorld w, RenderContext ctx) {
        if (alle.size == 0) return;
        if (modelle == null) bauen(w);
        for (Stand s : alle) {
            if (Float.isNaN(s.y)) s.y = w.groundHeight(s.x, s.z, 0.5f);
            v.set(s.x, s.y + 1.2f, s.z);
            if (v.dst2(ctx.cam.position) > 130f * 130f) continue;
            if (s.bild == null) { s.bild = new ModelInstance(modelle.get(s.art)); s.bild.transform.setToRotationRad(Vector3.Y, s.yaw).setTranslation(s.x, s.y + 0.02f, s.z); }
            ctx.draw(s.bild, v, 2f);
        }
    }
}
