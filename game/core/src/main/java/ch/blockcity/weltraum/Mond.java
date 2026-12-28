package ch.blockcity.weltraum;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.missions.MarkerRenderer;
import ch.blockcity.render.RenderContext;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import java.util.Random;

/** Der Mond: 640 m Kraterlandschaft mit Basis, Rovern, Kristallen und einem UFO im grossen Krater. */
public final class Mond extends Fremdwelt {
    static final int N = 160, STUECK = 20;
    static final float ZELLE = 4, HALB = N * ZELLE / 2, RAND = 296;
    /** Flache Plätze: x, z, Radius. */
    static final float[] LANDUNG = {0, 0, 26}, BASIS = {74, -34, 40}, GOLF = {-70, 70, 9}, KRATER = {-165, -150, 34}, START = {40, 44, 10};
    static final int KRISTALLE = 25, KRISTALL_WERT = 500;

    private final float[][] h = new float[N + 1][N + 1];
    final float[][] krater;
    final Vector3[] kristall = new Vector3[KRISTALLE];
    int gefunden; // Bitmaske
    private final Array<ModelInstance> stuecke = new Array<>();
    private final Array<Vector3> stueckMitte = new Array<>();
    private ModelInstance basis, glas, kristallI;
    private float zeit;
    final Vector3 tmp = new Vector3();
    private final Color farbe = new Color();

    Mond(float mx, float mz) {
        super(mx, mz);
        Random z = new Random(1969);
        krater = new float[64][];
        krater[0] = new float[]{KRATER[0], KRATER[1], 62, 13};
        krater[1] = new float[]{170, 130, 48, 10};
        krater[2] = new float[]{-40, 190, 38, 8};
        krater[3] = new float[]{200, -150, 40, 9};
        for (int i = 4; i < krater.length; i++) {
            float r = i < 20 ? 14 + z.nextFloat() * 14 : 5 + z.nextFloat() * 7, x, q;
            int versuch = 0;
            do { x = (z.nextFloat() - .5f) * 520; q = (z.nextFloat() - .5f) * 520; } while (!frei(x, q, r + 6) && ++versuch < 60);
            krater[i] = new float[]{x, q, r, r * .2f};
        }
        for (int j = 0; j <= N; j++) for (int i = 0; i <= N; i++) h[j][i] = form(i * ZELLE - HALB, j * ZELLE - HALB);
        for (int i = 0; i < KRISTALLE; i++) {
            float x, q;
            int versuch = 0;
            if (i < 4) { x = krater[i][0] + (i == 0 ? 26 : 0); q = krater[i][1]; }
            else do { float w = i * 2.4f + z.nextFloat(), r = 55 + (i - 4) * 10.5f; x = MathUtils.sin(w) * r; q = MathUtils.cos(w) * r; } while (!frei(x, q, 4) && ++versuch < 40);
            kristall[i] = new Vector3(mx + x, 0, mz + q);
            kristall[i].y = boden(kristall[i].x, kristall[i].z) + 1.1f;
        }
        bauten();
    }

    private static boolean frei(float x, float z, float r) {
        for (float[] p : new float[][]{LANDUNG, BASIS, GOLF, START}) if (Vector3.dst(x, 0, z, p[0], 0, p[1]) < p[2] + r) return false;
        return true;
    }

    /** Höhe an einem Gitterpunkt relativ zur Mitte. */
    private float form(float x, float z) {
        float r = (float) Math.sqrt(x * x + z * z);
        float y = 9 * Himmel.rausch(x * .008f + 5, 1, z * .008f) + 2.2f * Himmel.rausch(x * .04f, 7, z * .04f) + .5f * Himmel.rausch(x * .16f, 3, z * .16f);
        for (float[] k : krater) {
            float d = (float) Math.hypot(x - k[0], z - k[1]) / k[2];
            if (d < 1) y += k[3] * (d < .55f ? -1 + .12f * (float) Math.cos(d * 5.7f) : MathUtils.lerp(-1, .55f, (d - .55f) / .45f));
            else if (d < 1.55f) { float t = (1.55f - d) / .55f; y += k[3] * .55f * t * t; }
        }
        // Randgebirge, darüber komme ich zu Fuss nicht hinaus
        if (r > 255) { float t = Math.min(1.4f, (r - 255) / 50); y += t * t * 42 * (.6f + .8f * Himmel.rausch(x * .03f, 11, z * .03f)); }
        for (float[] p : new float[][]{LANDUNG, BASIS, GOLF, START}) {
            float d = (float) Math.hypot(x - p[0], z - p[1]) - p[2];
            if (d < 18) { float t = d <= 0 ? 0 : d / 18; t = t * t * (3 - 2 * t); y = MathUtils.lerp(7, y, t); }
        }
        return y;
    }

    @Override public float boden(float x, float z) {
        float u = MathUtils.clamp((x - mx + HALB) / ZELLE, 0, N - .001f), v = MathUtils.clamp((z - mz + HALB) / ZELLE, 0, N - .001f);
        int i = (int) u, j = (int) v;
        u -= i; v -= j;
        float a = h[j][i], b = h[j][i + 1], c = h[j + 1][i], d = h[j + 1][i + 1];
        return u + v < 1 ? a + u * (b - a) + v * (c - a) : d + (1 - u) * (c - d) + (1 - v) * (b - d);
    }
    @Override public float schwerkraft() { return 5.2f; }
    @Override protected boolean rand(Vector3 p) {
        float dx = p.x - mx, dz = p.z - mz, r = (float) Math.sqrt(dx * dx + dz * dz);
        if (r <= RAND) return false;
        p.x = mx + dx / r * RAND; p.z = mz + dz / r * RAND;
        return true;
    }
    @Override public void aufwachen(Vector3 aus) { aus.set(mx + BASIS[0], 0, mz + BASIS[1] + 14); aus.y = boden(aus.x, aus.z); }

    // ------------------------------------------------------------------ Bauten

    private void bauten() {
        float g = 7;
        // Wohnmodul zum Hineingehen: 16 x 9 m, Tür Richtung Landeplatz
        float x = BASIS[0], z = BASIS[1];
        fest(x, g + 1.6f, z - 4.5f, 16, 3.2f, .3f);
        fest(x - 4.8f, g + 1.6f, z + 4.5f, 6.4f, 3.2f, .3f); fest(x + 4.8f, g + 1.6f, z + 4.5f, 6.4f, 3.2f, .3f);
        fest(x, g + 2.9f, z + 4.5f, 3.2f, .6f, .3f);
        fest(x - 8, g + 1.6f, z, .3f, 3.2f, 9); fest(x + 8, g + 1.6f, z, .3f, 3.2f, 9);
        fest(x, g + 3.35f, z, 16.6f, .3f, 9.6f);
        // Möbel darin
        fest(x - 6.6f, g + .4f, z - 2.6f, 2.2f, .8f, 3.2f); fest(x + 6.8f, g + .5f, z - 1, 1.6f, 1, 5); fest(x, g + .5f, z - 3.7f, 5, 1, 1);
        // Gewächshaus, Tanks, Garage für die Rover
        fest(x - 22, g + 1.5f, z - 6, 12, 3, 12); fest(x + 18, g + 2, z - 7, 5, 4, 9);
        for (int s = -1; s <= 1; s += 2) for (int t = -1; t <= 1; t += 2) fest(x + 17 + s * 5, g + 1.6f, z + 12 + t * 3.5f, .4f, 3.2f, .4f);
        fest(x + 17, g + 3.4f, z + 12, 11, .3f, 8);
        // Beine der Rakete
        for (int i = 0; i < 4; i++) fest(MathUtils.sinDeg(45 + i * 90) * 2.6f, g + 1.2f, MathUtils.cosDeg(45 + i * 90) * 2.6f, .7f, 2.4f, .7f);
    }

    private void bild() {
        Bau b = new Bau();
        Random z = new Random(11);
        for (int cz = 0; cz < N; cz += STUECK) for (int cx = 0; cx < N; cx += STUECK) {
            for (int j = cz; j < cz + STUECK; j++) for (int i = cx; i < cx + STUECK; i++) {
                float x0 = i * ZELLE - HALB, x1 = x0 + ZELLE, z0 = j * ZELLE - HALB, z1 = z0 + ZELLE;
                float a = h[j][i], e = h[j][i + 1], c = h[j + 1][i], d = h[j + 1][i + 1];
                b.farbe(grau(x0 + 1, z0 + 1, Math.max(Math.abs(a - e), Math.abs(a - c)))).dreieck(x0, a, z0, x0, c, z1, x1, e, z0);
                b.farbe(grau(x0 + 3, z0 + 3, Math.max(Math.abs(d - e), Math.abs(d - c)))).dreieck(x1, e, z0, x0, c, z1, x1, d, z1);
            }
            for (int k = 0; k < 9; k++) {
                float x = (cx + z.nextFloat() * STUECK) * ZELLE - HALB, q = (cz + z.nextFloat() * STUECK) * ZELLE - HALB, r = k == 0 ? 1.2f + z.nextFloat() * 1.6f : .2f + z.nextFloat() * .5f;
                if (!frei(x, q, r + 2) || Math.hypot(x, q) > 285) continue;
                float y = boden(mx + x, mz + q);
                b.brocken(k % 3 == 0 ? 0x77777c : 0x8d8c90, x, y + r * .3f, q, r, z);
                if (r > 1) fest(x, y + r * .3f, q, r * 1.7f, r * 1.5f, r * 1.7f);
            }
            ModelInstance s = new ModelInstance(b.modell(Bau.glatt()));
            s.transform.setToTranslation(mx, 0, mz);
            stuecke.add(s);
            float x = (cx + STUECK / 2f) * ZELLE - HALB, q = (cz + STUECK / 2f) * ZELLE - HALB;
            stueckMitte.add(new Vector3(mx + x, boden(mx + x, mz + q), mz + q));
        }
        basis = new ModelInstance(basisModell(b));
        basis.transform.setToTranslation(mx + BASIS[0], 7, mz + BASIS[1]);
        b.kugel((x, y, q) -> 0xa8e0f0, -22, 0, -6, 6.4f, .75f, 12, 8, 0);
        glas = new ModelInstance(b.modell(Bau.glas(.32f)));
        glas.transform.set(basis.transform);
        b.rohr(0x60e8ff, 0, -.7f, 0, 0, 0, .42f, 6).rohr(0xa8f8ff, 0, 0, 0, .42f, .75f, 0, 6);
        kristallI = new ModelInstance(b.modell(Bau.leuchten(.15f, .5f, .6f)));
    }

    private int grau(float x, float z, float steil) {
        float t = .47f + .16f * Himmel.rausch(x * .05f, 21, z * .05f) + .05f * Himmel.hash((int) x, 3, (int) z) - Math.min(.12f, steil * .035f);
        for (float[] k : krater) if (Math.hypot(x - k[0], z - k[1]) < k[2] * .6f) { t -= .05f; break; }
        int g = (int) (t * 255);
        return g << 16 | g - 2 << 8 | g + 3;
    }

    private Model basisModell(Bau b) {
        int weiss = 0xe6e8ec, grau = 0x8a9098, gold = 0xd8a838, dunkel = 0x30363e, rot = 0xd22a22;
        // Wohnmodul
        b.q(0x9aa0a8, 0, .06f, 0, 16, .12f, 9);
        b.q(weiss, 0, 1.6f, -4.5f, 16.3f, 3.2f, .3f);
        for (int s = -1; s <= 1; s += 2) { b.q(weiss, s * 4.8f, 1.6f, 4.5f, 6.7f, 3.2f, .3f); b.q(weiss, s * 8, 1.6f, 0, .3f, 3.2f, 9.3f); b.q(0x8fd0e8, s * 5, 1.9f, 4.68f, 3.2f, 1, .06f); b.q(rot, s * 8.17f, 2.7f, 0, .05f, .3f, 9.3f); }
        b.q(weiss, 0, 2.9f, 4.5f, 3.2f, .6f, .3f);
        b.q(grau, 0, 3.35f, 0, 16.6f, .3f, 9.6f); b.q(rot, 0, 2.95f, 4.68f, 3, .25f, .06f);
        for (int i = -3; i <= 3; i++) b.q(0xc0c4ca, i * 2.4f, 3.56f, 0, .3f, .14f, 9.2f);
        // Einrichtung: Kojen, Labor, Küche, Bildschirme
        for (int e = 0; e < 2; e++) { b.q(0x5c6670, -6.6f, .4f + e * 1.25f, -2.6f, 2.2f, .14f, 3.2f); b.q(e == 0 ? 0x3a6ea8 : 0xb04838, -6.6f, .55f + e * 1.25f, -2.4f, 2, .16f, 2.7f); b.q(0xf4f4f0, -6.6f, .68f + e * 1.25f, -3.7f, 1.4f, .16f, .6f); }
        b.q(0xd8dce0, 6.8f, .5f, -1, 1.6f, 1, 5); b.q(dunkel, 6.8f, 1.04f, -1, 1.7f, .08f, 5.1f);
        for (int i = 0; i < 4; i++) { b.rohr(i % 2 == 0 ? 0x60e8a0 : 0xe860c0, 6.8f, 1.08f, -2.8f + i * 1.1f, .14f, 1.5f, .1f, 8); }
        b.q(0xd8dce0, 0, .5f, -3.7f, 5, 1, 1);
        for (int i = -1; i <= 1; i++) { b.q(0x101418, i * 1.7f, 1.95f, -4.26f, 1.5f, .95f, .1f); b.q(i == 0 ? 0x2a8ad0 : 0x30c070, i * 1.7f, 1.95f, -4.2f, 1.34f, .8f, .04f); b.q(0x384048, i * 1.7f, 1.05f, -3.6f, .9f, .06f, .35f); }
        b.q(0x384048, 0, .5f, -2.4f, .6f, .1f, .6f).q(0x384048, 0, .9f, -2.14f, .6f, .8f, .1f).q(grau, 0, .25f, -2.4f, .12f, .5f, .12f);
        b.rohr(0xb06a3a, -2.6f, .1f, -3.9f, .22f, .5f, .3f, 8); for (int i = 0; i < 6; i++) b.q(i % 2 == 0 ? 0x3a9a48 : 0x58b858, -2.6f + MathUtils.sin(i) * .25f, .85f + i % 3 * .2f, -3.9f + MathUtils.cos(i) * .2f, .3f, .4f, .12f);
        for (int i = -2; i <= 2; i++) b.q(0xfff8e0, i * 3, 3.17f, 0, 1.6f, .06f, .3f);
        b.q(0xf4f4f0, -7.8f, 1.8f, 2.2f, .06f, 1, 1.5f).q(rot, -7.76f, 1.8f, 2.2f, .04f, .9f, 1.4f).q(0xffffff, -7.73f, 1.8f, 2.2f, .04f, .5f, .16f).q(0xffffff, -7.73f, 1.8f, 2.2f, .04f, .16f, .5f);
        // Gewächshaus
        b.rohr(grau, -22, 0, -6, 6.6f, .5f, 6.6f, 12).rohr(0x6a4a30, -22, .5f, -6, 6, .62f, 6, 12);
        for (int i = 0; i < 26; i++) {
            float w = i * 2.4f, r = 1 + i * .17f, x = -22 + MathUtils.sin(w) * r, z = -6 + MathUtils.cos(w) * r, hoch = .5f + i * 7 % 5 * .22f;
            b.rohr(i % 3 == 0 ? 0x2f8a3c : 0x54b04a, x, .6f, z, .3f, .6f + hoch, 0, 5);
            if (i % 4 == 0) b.q(0xe03828, x, .7f + hoch * .5f, z + .22f, .16f, .16f, .16f);
        }
        // Tanks und Leitungen
        for (int i = 0; i < 2; i++) { b.rohr(weiss, 16.8f + i * 2.6f, 0, -7, 1.1f, 3.4f, 1.1f, 10).rohr(gold, 16.8f + i * 2.6f, 3.4f, -7, 1.1f, 4.1f, .3f, 10); b.rohr(rot, 16.8f + i * 2.6f, 1.6f, -7, 1.13f, 1.9f, 1.13f, 10); }
        b.q(grau, 12, .3f, -4, 9, .22f, .22f);
        // Garage für die Rover
        for (int s = -1; s <= 1; s += 2) for (int t = -1; t <= 1; t += 2) b.q(grau, 17 + s * 5, 1.6f, 12 + t * 3.5f, .4f, 3.2f, .4f);
        b.q(weiss, 17, 3.4f, 12, 11, .3f, 8).q(gold, 17, 3.6f, 12, 10, .06f, 7);
        // Solarfelder
        for (int i = 0; i < 4; i++) {
            b.ort(-6 + i * 7, 0, -16, 20); b.q(grau, 0, 1, 0, .2f, 2, .2f);
            b.viereck(-2.6f, 1.2f, 1.4f, 2.6f, 1.2f, 1.4f, 2.6f, 3.2f, -1.2f, -2.6f, 3.2f, -1.2f);
            b.farbe(0x1c3c80).viereck(-2.5f, 1.32f, 1.4f, 2.5f, 1.32f, 1.4f, 2.5f, 3.22f, -1.08f, -2.5f, 3.22f, -1.08f);
            b.farbe(0x9aa4b0).viereck(2.6f, 1.2f, 1.36f, -2.6f, 1.2f, 1.36f, -2.6f, 3.2f, -1.24f, 2.6f, 3.2f, -1.24f);
        }
        // Antenne und Fahne
        b.ort(9, 3.5f, -2, 40).q(grau, 0, 1, 0, .2f, 2, .2f).rohr(weiss, 0, 2, 0, .2f, 2.8f, 1.5f, 12).q(rot, 0, 3.1f, 0, .12f, .7f, .12f);
        b.ort(-BASIS[0] + 9, 0, -BASIS[1] + 8, 0).q(0xd0d4d8, 0, 2, 0, .1f, 4, .1f).q(rot, .95f, 3.2f, 0, 1.7f, 1.5f, .06f).q(0xffffff, .95f, 3.2f, 0, .95f, .3f, .1f).q(0xffffff, .95f, 3.2f, 0, .3f, .95f, .1f);
        // Landeplatz
        b.ort(-BASIS[0], 0, -BASIS[1], 0);
        for (int i = 0; i < 16; i++) { float w = i * 22.5f; b.q(i % 2 == 0 ? 0xe0a020 : 0xf4f4f0, MathUtils.sinDeg(w) * 11, .06f, MathUtils.cosDeg(w) * 11, 1.6f, .12f, 1.6f); }
        // Abschlag für das Golf
        b.ort(GOLF[0] - BASIS[0], 0, GOLF[1] - BASIS[1], 0).q(0x3a9a48, 0, .06f, 0, 5, .12f, 5).q(0xffffff, 1.7f, .16f, 1.7f, .2f, .2f, .2f).q(0xffffff, -1.7f, .16f, 1.7f, .2f, .2f, .2f);
        b.q(0xb06a3a, 2, .7f, -1.8f, .5f, 1.3f, .5f).q(0xc8ccd0, 2.1f, 1.7f, -1.8f, .05f, .9f, .05f).q(0xc8ccd0, 1.9f, 1.6f, -1.7f, .05f, .7f, .05f);
        b.ort();
        ModelBuilder mb = new ModelBuilder();
        mb.begin(); b.teil(mb, "basis", Bau.glatt());
        return mb.end();
    }

    // ------------------------------------------------------------------ Ablauf

    @Override public void update(GameWorld w, float dt) {
        zeit += dt;
        Vehicle v = w.player.vehicle;
        Vector3 p = v == null ? w.player.pos : v.pos;
        for (int i = 0; i < KRISTALLE; i++) {
            if ((gefunden >> i & 1) != 0 || kristall[i].dst2(p.x, p.y + 1, p.z) > (v == null ? 4.5f : 14)) continue;
            gefunden |= 1 << i;
            int n = Integer.bitCount(gefunden);
            w.addMoney(KRISTALL_WERT, "Mondkristall " + n + "/" + KRISTALLE);
            AudioSystem.play(w, "geld", 1);
            if (n == KRISTALLE) w.addMoney(20000, "Alle Mondkristalle gefunden!");
        }
    }

    @Override public void render(GameWorld w, RenderContext ctx) {
        if (basis == null) bild();
        for (int i = 0; i < stuecke.size; i++) if (ctx.cam.frustum.sphereInFrustum(stueckMitte.get(i), 75)) ctx.batch.render(stuecke.get(i), ctx.env);
        ctx.batch.render(basis, ctx.env);
        for (int i = 0; i < KRISTALLE; i++) {
            if ((gefunden >> i & 1) != 0 || !ctx.cam.frustum.sphereInFrustum(kristall[i], 1)) continue;
            kristallI.transform.setToTranslation(kristall[i]).translate(0, .15f * MathUtils.sin(zeit * 2 + i), 0).rotate(0, 1, 0, zeit * 70 + i * 40).scale(1.2f, 1.2f, 1.2f);
            ctx.batch.render(kristallI, ctx.env);
            if (kristall[i].dst2(ctx.cam.position) < 160 * 160)
                MarkerRenderer.get().pillar(ctx, kristall[i].x, kristall[i].y - 1, kristall[i].z, .25f, 12, farbe.set(.35f, .9f, 1, 1));
        }
        ctx.batch.render(glas, ctx.env);
    }
}
