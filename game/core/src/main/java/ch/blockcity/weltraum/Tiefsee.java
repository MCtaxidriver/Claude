package ch.blockcity.weltraum;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.entity.Player;
import ch.blockcity.missions.MarkerRenderer;
import ch.blockcity.render.RenderContext;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import java.util.Random;

/** Der Meeresgrund: Korallen, ein Wrack, eine versunkene Stadt, Haie, ein Wal zum Reiten und der Kraken im Graben. */
public final class Tiefsee extends Fremdwelt {
    static final int N = 100, STUECK = 20;
    static final float ZELLE = 4, HALB = N * ZELLE / 2, RAND = 182, OBEN = 66, SICHT = 135;
    /** Orte: x, z, Radius. */
    static final float[] BOOT = {0, 0, 14}, WRACK = {78, 88, 18}, STADT = {88, -72, 34}, GRABEN = {-92, -88, 46};
    static final int PERLEN = 20, PERLE_WERT = 400, SIEGEL = 5, HAIE = 4;
    private static final int ARME = 8, GLIEDER = 7;

    private final float[][] h = new float[N + 1][N + 1];
    final Vector3[] muschel = new Vector3[PERLEN], siegel = new Vector3[SIEGEL], truhe = new Vector3[3];
    final boolean[] siegelAn = new boolean[SIEGEL], truheOffen = new boolean[3];
    int gefunden;
    boolean krakenBesiegt;
    /** 0 schläft, 1 kämpft, 2 ist für diesen Tauchgang vertrieben. */
    int kraken;
    private float krakenT, schutz, zeit;
    final Hai[] haie = new Hai[HAIE];
    final Vector3 wal = new Vector3();
    boolean reitet;
    /** Ein Hai ist in Schlagweite, dann gehört der Knopf ihm. */
    boolean haiNah;
    private float walW;
    private final Array<ModelInstance> stuecke = new Array<>();
    private final Array<Vector3> stueckMitte = new Array<>();
    private final Array<ModelInstance> tiere = new Array<>();
    private ModelInstance bauten, leuchtet, strahlen, muschelU, muschelO, perle, haiI, walI, walFluke, kopf, glied, blase, truheU, truheO, qualle;
    private final float[][] blasen = new float[40][4], quallen = new float[14][4], schwarm = new float[14][6];
    private float blaseT;
    private final Vector3 v = new Vector3(), arm = new Vector3();
    final Environment licht = new Environment();
    static final Color WASSER = new Color(.05f, .33f, .5f, 1);
    private static final Color TUERKIS = new Color(.3f, 1, .9f, 1), GOLD = new Color(1, .8f, .25f, 1);

    /** Ein Hai zieht Kreise, greift an und lässt sich mit einem Schlag vertreiben. */
    static final class Hai {
        final Vector3 pos = new Vector3(), heim = new Vector3(), dir = new Vector3(0, 0, 1);
        float uhr, flucht;
        boolean jagt;
    }

    Tiefsee(float mx, float mz) {
        super(mx, mz);
        for (int j = 0; j <= N; j++) for (int i = 0; i <= N; i++) h[j][i] = form(i * ZELLE - HALB, j * ZELLE - HALB);
        Random z = new Random(20000);
        for (int i = 0; i < PERLEN; i++) {
            float x, q;
            int versuch = 0;
            do { float w = i * 2.4f + z.nextFloat() * .6f, r = 26 + i * 6.6f; x = MathUtils.sin(w) * r; q = MathUtils.cos(w) * r; } while (!frei(x, q, 1) && ++versuch < 40);
            muschel[i] = amGrund(x, q, 0);
        }
        for (int i = 0; i < SIEGEL; i++) { float w = i * MathUtils.PI2 / SIEGEL + .3f; siegel[i] = amGrund(GRABEN[0] + MathUtils.sin(w) * 19, GRABEN[1] + MathUtils.cos(w) * 19, 2.6f); }
        truhe[0] = amGrund(WRACK[0], WRACK[1] - 3, 1.35f); truhe[1] = amGrund(STADT[0], STADT[1], 2.05f); truhe[2] = amGrund(GRABEN[0], GRABEN[1] + 7, 0);
        float[][] revier = {{45, 60}, {60, -40}, {-70, 40}, {-50, -45}};
        for (int i = 0; i < HAIE; i++) { haie[i] = new Hai(); haie[i].heim.set(amGrund(revier[i][0], revier[i][1], 11)); haie[i].pos.set(haie[i].heim); haie[i].uhr = i * 2; }
        for (int i = 0; i < quallen.length; i++) { quallen[i][0] = (z.nextFloat() - .5f) * 280; quallen[i][1] = 28 + z.nextFloat() * 26; quallen[i][2] = (z.nextFloat() - .5f) * 280; quallen[i][3] = z.nextFloat() * 6; }
        for (int i = 0; i < schwarm.length; i++) { float x = (z.nextFloat() - .5f) * 260, q = (z.nextFloat() - .5f) * 260; schwarm[i] = new float[]{x, boden(mx + x, mz + q) + 4 + z.nextFloat() * 14, q, 8 + z.nextFloat() * 16, (z.nextBoolean() ? 1 : -1) * (2 + z.nextFloat() * 2.5f), z.nextFloat() * 6}; }
        licht.set(new ColorAttribute(ColorAttribute.AmbientLight, .56f, .64f, .7f, 1));
        licht.set(new ColorAttribute(ColorAttribute.Fog, WASSER));
        licht.add(new DirectionalLight().set(.6f, .62f, .56f, -.25f, -.9f, .3f));
        feste();
    }

    private Vector3 amGrund(float x, float z, float hoch) { return new Vector3(mx + x, boden(mx + x, mz + z) + hoch, mz + z); }
    private static boolean frei(float x, float z, float r) {
        for (float[] p : new float[][]{BOOT, WRACK, STADT, GRABEN}) if (Math.hypot(x - p[0], z - p[1]) < p[2] + r) return false;
        return true;
    }

    private float form(float x, float z) {
        float r = (float) Math.hypot(x, z);
        float y = 4 + 16 * Himmel.rausch(x * .012f + 3, 2, z * .012f) + 4 * Himmel.rausch(x * .05f, 5, z * .05f) + .8f * Himmel.rausch(x * .2f, 9, z * .2f);
        if (r > 150) { float t = Math.min(1.3f, (r - 150) / 40); y += t * t * 38; }
        y = eben(y, x, z, BOOT, 13); y = eben(y, x, z, WRACK, 11); y = eben(y, x, z, STADT, 12);
        float d = (float) Math.hypot(x - GRABEN[0], z - GRABEN[1]) / GRABEN[2];
        if (d < 1) y = MathUtils.lerp(-16, y, d < .55f ? 0 : (d - .55f) / .45f);
        return y;
    }
    private static float eben(float y, float x, float z, float[] p, float hoch) {
        float d = (float) Math.hypot(x - p[0], z - p[1]) - p[2];
        if (d > 16) return y;
        float t = d <= 0 ? 0 : d / 16;
        return MathUtils.lerp(hoch, y, t * t * (3 - 2 * t));
    }

    @Override public float boden(float x, float z) {
        float u = MathUtils.clamp((x - mx + HALB) / ZELLE, 0, N - .001f), w = MathUtils.clamp((z - mz + HALB) / ZELLE, 0, N - .001f);
        int i = (int) u, j = (int) w;
        u -= i; w -= j;
        float a = h[j][i], b = h[j][i + 1], c = h[j + 1][i], d = h[j + 1][i + 1];
        return u + w < 1 ? a + u * (b - a) + w * (c - a) : d + (1 - u) * (c - d) + (1 - w) * (b - d);
    }
    @Override public float schwerkraft() { return 0; }
    @Override public boolean wasser() { return true; }
    @Override protected boolean rand(Vector3 p) {
        boolean hit = false;
        float dx = p.x - mx, dz = p.z - mz, r = (float) Math.sqrt(dx * dx + dz * dz);
        if (r > RAND) { p.x = mx + dx / r * RAND; p.z = mz + dz / r * RAND; hit = true; }
        float g = boden(p.x, p.z) + .1f;
        if (p.y < g) { p.y = g; hit = true; }
        if (p.y > OBEN) { p.y = OBEN; hit = true; }
        return hit;
    }
    @Override public void aufwachen(Vector3 aus) { aus.set(amGrund(BOOT[0] + 6, BOOT[1] + 3, 4)); }

    /** Neuer Tauchgang. neu: Truhen sind wieder zu, der Kraken ist zurück. */
    void ankunft(boolean neu) { reitet = false; if (neu || kraken != 2) { kraken = 0; java.util.Arrays.fill(siegelAn, false); } if (neu) java.util.Arrays.fill(truheOffen, false); for (Hai x : haie) { x.jagt = false; x.flucht = 4; } }

    // ------------------------------------------------------------------ Bauten

    /** Säulen der versunkenen Stadt: x, z, Höhe. */
    private static final float[][] SAEULEN = new float[24][];
    static {
        Random z = new Random(9);
        for (int i = 0; i < 12; i++) SAEULEN[i] = new float[]{(i % 6 - 2.5f) * 4, i < 6 ? -6 : 6, 8};
        for (int i = 12; i < 24; i++) { float w = (i - 12) * .5236f; SAEULEN[i] = new float[]{MathUtils.sin(w) * 26, MathUtils.cos(w) * 26, z.nextInt(3) == 0 ? 7 : 1.5f + z.nextFloat() * 4}; }
    }

    private void feste() {
        float g = 13; // U-Boot
        fest(0, g + 2.2f, 0, 4.2f, 4.2f, 15); fest(0, g + 5, .5f, 1.8f, 1.8f, 3.4f);
        g = 12;
        for (float[] s : SAEULEN) fest(STADT[0] + s[0], g + s[2] / 2, STADT[1] + s[1], 1.3f, s[2], 1.3f);
        fest(STADT[0], g + .75f, STADT[1], 26, 1.5f, 17); fest(STADT[0], g + 10.2f, STADT[1], 25, 1.6f, 16);
        for (int i = 0; i < 6; i++) { float w = i * 1.047f + .5f; fest(STADT[0] + MathUtils.sin(w) * 19, g + 1.6f, STADT[1] + MathUtils.cos(w) * 17, 5, 3.2f, 4.4f); }
        g = 11; // Wrack: zwei Bordwände, Heck und Mast
        for (int s = -1; s <= 1; s += 2) fest(WRACK[0] + s * 3.6f, g + 2.4f, WRACK[1], .5f, 4.8f, 20);
        fest(WRACK[0], g + 3.6f, WRACK[1] - 10, 7.4f, 7.2f, .6f); fest(WRACK[0], g + .6f, WRACK[1], 7, 1.2f, 20); fest(WRACK[0], g + 8, WRACK[1] + 1, .7f, 14, .7f);
        fest(WRACK[0], g + 4.7f, WRACK[1] - 7.6f, 7, .3f, 4.6f);
    }

    private void bild() {
        Bau b = new Bau(), l = new Bau();
        Random z = new Random(77);
        int[] koralle = {0xf06a80, 0xf09038, 0xc858c8, 0xf0d048, 0x58c8a0, 0xe84848, 0x7a68e0};
        for (int cz = 0; cz < N; cz += STUECK) for (int cx = 0; cx < N; cx += STUECK) {
            for (int j = cz; j < cz + STUECK; j++) for (int i = cx; i < cx + STUECK; i++) {
                float x0 = i * ZELLE - HALB, x1 = x0 + ZELLE, z0 = j * ZELLE - HALB, z1 = z0 + ZELLE, a = h[j][i], e = h[j][i + 1], c = h[j + 1][i], d = h[j + 1][i + 1];
                b.farbe(sand(x0, z0, Math.max(Math.abs(a - e), Math.abs(a - c)), a)).dreieck(x0, a, z0, x0, c, z1, x1, e, z0);
                b.farbe(sand(x1, z1, Math.max(Math.abs(d - e), Math.abs(d - c)), d)).dreieck(x1, e, z0, x0, c, z1, x1, d, z1);
            }
            for (int k = 0; k < 110; k++) {
                float x = (cx + z.nextFloat() * STUECK) * ZELLE - HALB, q = (cz + z.nextFloat() * STUECK) * ZELLE - HALB;
                if (!frei(x, q, -1) || Math.hypot(x, q) > 176) continue;
                float y = boden(mx + x, mz + q) - .15f, garten = Himmel.rausch(x * .03f, 31, q * .03f);
                int f = koralle[z.nextInt(koralle.length)];
                if (k < 3) { float r = 1 + z.nextFloat() * 2.4f; b.brocken(0x5c6a6c, x, y + r * .4f, q, r, z); if (r > 1.4f) fest(x, y + r * .4f, q, r * 1.6f, r * 1.5f, r * 1.6f); }
                else if (garten < .4f) tang(b, x, y, q, 3 + z.nextFloat() * 7, z);
                else if (k % 4 == 0) { float r = .5f + z.nextFloat(); int ff = f; b.kugel((nx, ny, nz) -> ((int) (nx * 9 + 20) + (int) (nz * 9 + 20) + (int) (ny * 7 + 9) & 1) == 0 ? ff : hell(ff, .8f), x, y, q, r, .8f, 10, 7, 0); }
                else if (k % 4 == 1) for (int i = 0; i < 6; i++) { float w = i * 1.05f, r = .3f + z.nextFloat() * .5f, t = .8f + z.nextFloat() * 1.6f; b.rohr(f, x + MathUtils.sin(w) * r, y, q + MathUtils.cos(w) * r, .13f, y + t, .2f, 6).rohr(hell(f, .6f), x + MathUtils.sin(w) * r, y + t, q + MathUtils.cos(w) * r, .13f, y + t + .02f, .13f, 6); }
                else if (k % 4 == 2) ast(b, f, x, y, q, z.nextFloat() * 6, .9f + z.nextFloat(), 3, z);
                else { float r = .7f + z.nextFloat() * .7f; for (int i = 0; i < 3; i++) b.rohr(hell(f, 1 - i * .12f), x + i * .22f, y + i * .42f, q, .15f, y + i * .42f + .22f, r * (1 - i * .22f), 9); }
            }
            ModelInstance s = new ModelInstance(b.modell(Bau.glatt()));
            s.transform.setToTranslation(mx, 0, mz);
            stuecke.add(s);
            float x = (cx + STUECK / 2f) * ZELLE - HALB, q = (cz + STUECK / 2f) * ZELLE - HALB;
            stueckMitte.add(new Vector3(mx + x, 14, mz + q));
        }
        boot(b, l); stadt(b, l, z); wrack(b, z);
        // Leuchtsteine am Grabenrand weisen den Weg nach unten
        for (int i = 0; i < 16; i++) { float w = i * .3927f, r = i % 2 == 0 ? 36 : 27, x = GRABEN[0] + MathUtils.sin(w) * r, q = GRABEN[1] + MathUtils.cos(w) * r; l.brocken(i % 3 == 0 ? 0xc060ff : 0x40e8d0, x, boden(mx + x, mz + q) + .4f, q, .8f, z); }
        bauten = stelle(b.modell(Bau.glatt())); leuchtet = stelle(l.modell(Bau.leuchten(.5f, .5f, .45f)));
        for (int i = 0; i < 16; i++) { // Lichtbahnen von der Oberfläche
            float x = (z.nextFloat() - .5f) * 260, q = (z.nextFloat() - .5f) * 260, r = 1.5f + z.nextFloat() * 2, a = z.nextFloat() * 3;
            float ax = MathUtils.sin(a) * r, az = MathUtils.cos(a) * r;
            b.farbe(0xe8ffff).viereck(x - ax * 2 + 14, 12, q - az * 2, x + ax * 2 + 14, 12, q + az * 2, x + ax, 80, q + az, x - ax, 80, q - az).viereck(x + ax * 2 + 14, 12, q + az * 2, x - ax * 2 + 14, 12, q - az * 2, x - ax, 80, q - az, x + ax, 80, q + az);
        }
        strahlen = stelle(b.modell(Bau.glas(.07f)));
        // Muschel aus zwei Schalen, die obere klappt auf
        for (int s = 0; s < 2; s++) {
            for (int i = 0; i < 7; i++) { float a = -1.2f + i * .4f, c = a + .4f; int f = i % 2 == 0 ? 0xe8c8b8 : 0xc898a8; float y = s == 0 ? -.35f : .35f;
                b.farbe(f).dreieck(0, 0, -.7f, MathUtils.sin(a) * 1.1f, y * .3f, .2f + MathUtils.cos(a) * .8f, MathUtils.sin(c) * 1.1f, y * .3f, .2f + MathUtils.cos(c) * .8f).dreieck(0, 0, -.7f, MathUtils.sin(c) * 1.1f, y * .3f, .2f + MathUtils.cos(c) * .8f, MathUtils.sin(a) * 1.1f, y * .3f, .2f + MathUtils.cos(a) * .8f);
                b.farbe(hell(f, .85f)).dreieck(0, y, -.1f, MathUtils.sin(a) * 1.1f, y * .3f, .2f + MathUtils.cos(a) * .8f, MathUtils.sin(c) * 1.1f, y * .3f, .2f + MathUtils.cos(c) * .8f).dreieck(0, y, -.1f, MathUtils.sin(c) * 1.1f, y * .3f, .2f + MathUtils.cos(c) * .8f, MathUtils.sin(a) * 1.1f, y * .3f, .2f + MathUtils.cos(a) * .8f); }
            ModelInstance m = new ModelInstance(b.modell(Bau.glatt()));
            if (s == 0) muschelU = m; else muschelO = m;
        }
        perle = new ModelInstance(b.kugel((x, y, q) -> 0xfff4f8, 0, .2f, .2f, .24f, 1, 12, 8, -1).modell(Bau.leuchten(.5f, .45f, .5f)));
        b.q(0x7a4a24, 0, .3f, 0, 1.3f, .6f, .8f); for (int i = -1; i <= 1; i++) b.q(0xd8a838, i * .55f, .3f, 0, .1f, .62f, .84f); b.q(0xffd860, 0, .6f, 0, 1.1f, .08f, .6f); for (int i = 0; i < 9; i++) b.brocken(i % 3 == 0 ? 0xff4060 : i % 3 == 1 ? 0xffe070 : 0x50e0a0, -.45f + i * .11f, .68f, -.2f + i % 3 * .2f, .1f, z);
        truheU = new ModelInstance(b.modell(Bau.glatt()));
        b.q(0x8a5a2c, 0, .12f, .4f, 1.34f, .26f, .84f); for (int i = -1; i <= 1; i++) b.q(0xd8a838, i * .55f, .12f, .4f, .1f, .29f, .88f); b.q(0xf0c850, 0, .02f, .84f, .2f, .24f, .06f);
        truheO = new ModelInstance(b.modell(Bau.glatt()));
        blase = new ModelInstance(b.kugel((x, y, q) -> 0xd8f8ff, 0, 0, 0, 1, 1, 7, 5, -1).modell(Bau.glas(.5f)));
        qualle = new ModelInstance(b.kugel((x, y, q) -> y > .7f ? 0xffc0f0 : 0xf080e0, 0, 0, 0, .8f, .8f, 11, 8, 0).rohr(0xffa0f0, -.3f, -1.6f, 0, .02f, 0, .06f, 4).rohr(0xffa0f0, .3f, -1.9f, 0, .02f, 0, .06f, 4).rohr(0xffa0f0, 0, -1.4f, .3f, .02f, 0, .06f, 4).rohr(0xffa0f0, 0, -2.1f, -.3f, .02f, 0, .06f, 4).modell(Bau.leuchten(.45f, .2f, .45f)));
        haiI = new ModelInstance(haiModell(b)); walModell(b); krakenModell(b, l);
        int[][] art = {{0xf08028, 0xffffff}, {0xf0d030, 0x2850b0}, {0x3088e0, 0xf0e040}, {0xc8d8e0, 0x4878a0}, {0xe04868, 0xf8c8d0}, {0x40c890, 0x106048}};
        for (int[] f : art) {
            for (int i = 0; i < 18; i++) { float w = i * 2.4f, r = .4f + i * .17f; fisch(b, f[0], f[1], MathUtils.sin(w) * r, MathUtils.sin(i * 1.7f) * 1.3f, MathUtils.cos(w) * r * 1.4f, .8f + i % 3 * .25f); }
            tiere.add(new ModelInstance(b.modell(Bau.glatt())));
        }
    }
    private ModelInstance stelle(Model m) { ModelInstance i = new ModelInstance(m); i.transform.setToTranslation(mx, 0, mz); return i; }
    private static int hell(int f, float k) { return Math.min(255, (int) ((f >> 16 & 255) * k)) << 16 | Math.min(255, (int) ((f >> 8 & 255) * k)) << 8 | Math.min(255, (int) ((f & 255) * k)); }
    private static int sand(float x, float z, float steil, float y) {
        float t = .9f + .16f * (Himmel.rausch(x * .1f, 41, z * .1f) - .5f) + .06f * Himmel.hash((int) x, 5, (int) z);
        return hell(steil > 3 ? 0x5a6a66 : steil > 1.9f ? 0x8a8a70 : y < 0 ? 0x6a5a80 : 0xc8b484, t);
    }
    private static void tang(Bau b, float x, float y, float z, float hoch, Random r) {
        for (int k = 0; k < 3; k++) {
            float a = r.nextFloat() * 6, px = x + MathUtils.sin(a) * .5f, pz = z + MathUtils.cos(a) * .5f, t = hoch * (.6f + r.nextFloat() * .4f); int n = 6;
            for (int i = 0; i < n; i++) {
                float s0 = MathUtils.sin(i * 1.3f + a) * .35f, s1 = MathUtils.sin((i + 1) * 1.3f + a) * .35f, y0 = y + t * i / n, y1 = y + t * (i + 1) / n, b0 = .24f * (1 - i / 7f), b1 = .24f * (1 - (i + 1) / 7f), c = MathUtils.cos(a), s = MathUtils.sin(a);
                b.farbe(i % 2 == 0 ? 0x2f8a48 : 0x3fa050).viereck(px + s0 - c * b0, y0, pz - s * b0, px + s0 + c * b0, y0, pz + s * b0, px + s1 + c * b1, y1, pz + s * b1, px + s1 - c * b1, y1, pz - s * b1).viereck(px + s0 + c * b0, y0, pz + s * b0, px + s0 - c * b0, y0, pz - s * b0, px + s1 - c * b1, y1, pz - s * b1, px + s1 + c * b1, y1, pz + s * b1);
            }
        }
    }
    private static void ast(Bau b, int f, float x, float y, float z, float w, float lang, int tief, Random r) {
        for (int i = 0; i < 3; i++) {
            float a = w + i * 2.1f, ex = x + MathUtils.sin(a) * lang * .45f, ez = z + MathUtils.cos(a) * lang * .45f, ey = y + lang * .8f, d = .05f * tief, sx = MathUtils.cos(a) * d, sz = -MathUtils.sin(a) * d;
            b.farbe(hell(f, .8f + tief * .08f)).viereck(x - sx, y, z - sz, x + sx, y, z + sz, ex + sx * .7f, ey, ez + sz * .7f, ex - sx * .7f, ey, ez - sz * .7f).viereck(x + sx, y, z + sz, x - sx, y, z - sz, ex - sx * .7f, ey, ez - sz * .7f, ex + sx * .7f, ey, ez + sz * .7f);
            if (tief > 1) ast(b, f, ex, ey, ez, a + 1, lang * .6f, tief - 1, r);
        }
    }
    private static void fisch(Bau b, int f, int g, float x, float y, float z, float k) {
        float l = .34f * k, hh = .15f * k, d = .06f * k;
        for (int s = -1; s <= 1; s += 2) {
            b.farbe(f); seite(b, s, x, y + hh, z, x + s * d, y, z, x, y, z + l); b.farbe(hell(f, .85f)); seite(b, s, x + s * d, y, z, x, y - hh, z, x, y, z + l);
            b.farbe(g); seite(b, s, x, y + hh, z, x, y, z - l, x + s * d, y, z); b.farbe(f); seite(b, s, x + s * d, y, z, x, y, z - l, x, y - hh, z);
            b.farbe(g); seite(b, s, x, y, z - l * .8f, x, y + hh, z - l * 1.5f, x, y - hh, z - l * 1.5f);
            b.q(0x101010, x + s * d * .75f, y + hh * .25f, z + l * .4f, .02f, .035f * k, .035f * k);
        }
    }
    private static void seite(Bau b, int s, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz) { if (s < 0) b.dreieck(ax, ay, az, cx, cy, cz, bx, by, bz); else b.dreieck(ax, ay, az, bx, by, bz, cx, cy, cz); }

    /** Das gelbe U-Boot, es dient auch als Modell am Steg. */
    static void bootForm(Bau b, Bau l, float x, float y, float z) {
        int gelb = 0xf0c020, dunkel = 0x2c343c, rot = 0xd83a2c;
        b.kugel((nx, ny, nz) -> Math.abs(ny) < .12f ? 0xf8f8f0 : ny < -.6f ? 0xc89818 : gelb, x, y, z + 3.4f, 2.1f, 1, 16, 12, -1).kugel((nx, ny, nz) -> ny < -.6f ? 0xc89818 : gelb, x, y, z - 3.4f, 2.1f, 1, 16, 12, -1);
        for (int i = 0; i < 16; i++) { // Rumpf der Länge nach
            float c = MathUtils.PI2 * i / 16, a = MathUtils.PI2 * (i + 1) / 16, r = 2.08f;
            b.farbe(i == 3 || i == 4 || i == 11 || i == 12 ? 0xf8f8f0 : i > 5 && i < 10 ? 0xc89818 : gelb).viereck(x + MathUtils.sin(a) * r, y + MathUtils.cos(a) * r, z + 3.4f, x + MathUtils.sin(a) * r, y + MathUtils.cos(a) * r, z - 3.4f, x + MathUtils.sin(c) * r, y + MathUtils.cos(c) * r, z - 3.4f, x + MathUtils.sin(c) * r, y + MathUtils.cos(c) * r, z + 3.4f);
        }
        b.rohr(gelb, x, y + 1.7f, z + .5f, 1, y + 3.4f, .85f, 12).rohr(rot, x, y + 3.4f, z + .5f, .95f, y + 3.6f, .95f, 12).q(dunkel, x, y + 4.4f, z, .14f, 1.8f, .14f).q(dunkel, x, y + 5.25f, z + .25f, .2f, .22f, .6f);
        for (int s = -1; s <= 1; s += 2) { for (int i = -1; i <= 1; i++) { b.q(dunkel, x + s * 2.02f, y + .25f, z + i * 2.2f, .2f, 1.1f, 1.1f); l.q(0xa8f0ff, x + s * 2.1f, y + .25f, z + i * 2.2f, .14f, .8f, .8f); } b.q(rot, x + s * 2, y, z - 5, 2, .14f, 1.1f); l.q(0xfff8d0, x + s * .9f, y - .5f, z + 5.3f, .5f, .5f, .3f); }
        l.kugel((nx, ny, nz) -> 0xa8f0ff, x, y + .3f, z + 4.2f, 1.5f, .9f, 12, 9, -1);
        b.q(rot, x, y + 1.2f, z - 5, .14f, 2, 1.1f).q(dunkel, x, y, z - 5.8f, .3f, .3f, .8f).q(0xc8a048, x, y, z - 6.2f, 2.2f, .3f, .1f).q(0xc8a048, x, y, z - 6.2f, .3f, 2.2f, .1f);
    }
    private void boot(Bau b, Bau l) { bootForm(b, l, 0, 15.3f, 0); for (int s = -1; s <= 1; s += 2) b.q(0x505a60, s * 1.2f, 13.3f, 0, .4f, .6f, 7); }

    private void stadt(Bau b, Bau l, Random z) {
        float g = 12, x = STADT[0], q = STADT[1]; int stein = 0xc8d0b8, alt = 0x98a890, moos = 0x4a8a60;
        b.q(alt, x, g + .35f, q, 29, .7f, 20).q(stein, x, g + .85f, q, 27.5f, .5f, 18.5f).q(alt, x, g + 1.25f, q, 26, .5f, 17);
        for (float[] s : SAEULEN) {
            b.q(alt, x + s[0], g + 1.7f, q + s[1], 1.6f, .4f, 1.6f).rohr(stein, x + s[0], g, q + s[1], .62f, g + s[2], .5f, 10);
            if (s[2] > 6) b.q(alt, x + s[0], g + s[2] + .2f, q + s[1], 1.6f, .5f, 1.6f); else b.brocken(alt, x + s[0] + 1.8f, g + .5f, q + s[1] + .8f, .8f, z);
            if (z.nextBoolean()) b.rohr(moos, x + s[0], g + s[2] * .5f, q + s[1], .66f, g + s[2] * .72f, .6f, 8);
        }
        b.q(stein, x, g + 9.1f, q, 25, 1, 16).q(alt, x, g + 9.8f, q, 26, .5f, 17);
        b.farbe(stein).dreieck(x + 13, g + 10, q - 8.5f, x + 13, g + 13.2f, q, x + 13, g + 10, q + 8.5f).dreieck(x - 13, g + 10, q + 8.5f, x - 13, g + 13.2f, q, x - 13, g + 10, q - 8.5f);
        b.farbe(0x5a8a90).viereck(x - 13, g + 10, q + 8.5f, x + 13, g + 10, q + 8.5f, x + 13, g + 13.2f, q, x - 13, g + 13.2f, q).viereck(x + 13, g + 10, q - 8.5f, x - 13, g + 10, q - 8.5f, x - 13, g + 13.2f, q, x + 13, g + 13.2f, q);
        for (int s = -1; s <= 1; s += 2) { l.brocken(0x40f0e0, x + s * 9, g + 3, q, .7f, z); b.rohr(alt, x + s * 9, g + 1.5f, q, .8f, g + 2.4f, .5f, 8); b.rohr(0xd8a838, x + s * 4.5f, g + 1.5f, q - 3.5f, .7f, g + 2.2f, .6f, 8).kugel((nx, ny, nz) -> 0xd8b048, x + s * 4.5f, g + 3.6f, q - 3.5f, .6f, 1, 9, 7, -1).q(0xd8b048, x + s * 4.5f, g + 2.7f, q - 3.5f, .9f, 1.2f, .6f); }
        for (int i = 0; i < 6; i++) { // Häuser ohne Dach, aus den Fenstern leuchtet es
            float w = i * 1.047f + .5f, hx = x + MathUtils.sin(w) * 19, hz = q + MathUtils.cos(w) * 17;
            b.q(i % 2 == 0 ? stein : alt, hx, g + 1.6f, hz, 5, 3.2f, 4.4f).q(moos, hx, g + 3.25f, hz, 5.1f, .15f, 4.5f).q(alt, hx - 1.6f, g + 3.8f, hz + 1.2f, 1.6f, 1.2f, 1.8f);
            for (int s = -1; s <= 1; s += 2) { l.q(i % 3 == 0 ? 0xffc060 : 0x50e8e0, hx + s * 1.3f, g + 1.8f, hz + 2.22f, .8f, 1, .08f).q(0x50e8e0, hx + s * 1.3f, g + 1.8f, hz - 2.22f, .8f, 1, .08f); }
        }
    }
    private void wrack(Bau b, Random z) {
        float g = 11, x = WRACK[0], q = WRACK[1]; int holz = 0x6a4a30, dunkel = 0x4a3422, moos = 0x4a8060;
        for (int s = -1; s <= 1; s += 2) for (int r = 0; r < 6; r++) for (int i = 0; i < 10; i++) { if (r > 2 && z.nextInt(5) == 0 || s > 0 && i > 3 && i < 6 && r > 1) continue; b.q(hell(z.nextInt(6) == 0 ? moos : r % 2 == 0 ? holz : dunkel, .85f + z.nextFloat() * .3f), x + s * (3.2f + r * .1f), g + .4f + r * .8f, q - 9 + i * 2, .35f, .74f, 1.95f); }
        b.q(dunkel, x, g + .6f, q, 7, 1.2f, 20);
        for (int i = 0; i < 9; i++) b.q(hell(holz, .8f + z.nextFloat() * .3f), x - 3 + i * .75f, g + 3.6f, q - 10, .7f, 7.2f, .5f);
        for (int i = 0; i < 7; i++) b.q(hell(holz, .9f), x - 3 + i, g + 4.7f, q - 7.6f, .92f, .25f, 4.6f);
        for (int s = -1; s <= 1; s += 2) { b.q(0xd8a838, x + s * 1.6f, g + 5.8f, q - 10.3f, 1.2f, 1.2f, .1f).q(0x203038, x + s * 1.6f, g + 5.8f, q - 10.36f, .9f, .9f, .1f); b.farbe(holz).viereck(x + s * 3.6f, g + .2f, q + 10, x, g + .6f, q + 14, x, g + 5.6f, q + 15, x + s * 3.8f, g + 5, q + 10).viereck(x, g + .6f, q + 14, x + s * 3.6f, g + .2f, q + 10, x + s * 3.8f, g + 5, q + 10, x, g + 5.6f, q + 15); }
        b.rohr(dunkel, x, g, q + 1, .4f, g + 15, .25f, 8).q(dunkel, x, g + 11, q + 1, 9, .3f, .3f).q(dunkel, x, g + 7, q + 1, 7, .3f, .3f);
        for (int i = 0; i < 8; i++) b.q(i % 3 == 0 ? 0x98a898 : 0xb8c0b0, x - 3.6f + i, g + 9.3f - z.nextFloat(), q + 1.1f, .95f, 2 + z.nextFloat() * 1.4f, .06f);
        b.q(0x18181c, x, g + 13.9f, q + 1.8f, .06f, 1.1f, 1.6f).q(0xf4f4f4, x, g + 14, q + 1.8f, .1f, .45f, .5f);
        for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 3; i++) b.q(0x202428, x + s * 2.6f, g + 1.6f, q - 2 + i * 3.4f, 1.7f, .5f, .5f);
    }

    private static Model haiModell(Bau b) {
        int o = 0x607888, u = 0xd8e0e0;
        float[][] r = {{2.1f, .05f, .05f}, {1.5f, .34f, .3f}, {.7f, .55f, .52f}, {-.3f, .5f, .5f}, {-1.4f, .24f, .28f}, {-2.1f, .08f, .12f}};
        for (int k = 0; k + 1 < r.length; k++) for (int i = 0; i < 8; i++) {
            float c = MathUtils.PI2 * i / 8, a = MathUtils.PI2 * (i + 1) / 8;
            b.farbe(i > 1 && i < 6 ? u : o).viereck(MathUtils.sin(a) * r[k][1], MathUtils.cos(a) * r[k][2], r[k][0], MathUtils.sin(a) * r[k + 1][1], MathUtils.cos(a) * r[k + 1][2], r[k + 1][0], MathUtils.sin(c) * r[k + 1][1], MathUtils.cos(c) * r[k + 1][2], r[k + 1][0], MathUtils.sin(c) * r[k][1], MathUtils.cos(c) * r[k][2], r[k][0]);
        }
        for (int s = -1; s <= 1; s += 2) {
            b.farbe(o); seite(b, s, 0, .45f, .7f, 0, 1.25f, -.1f, 0, .4f, -.3f); seite(b, s, 0, 0, -1.8f, 0, .95f, -2.8f, 0, 0, -2.3f); seite(b, s, 0, 0, -2.3f, 0, -.6f, -2.6f, 0, 0, -1.8f);
            b.dreieck(s * .4f, -.15f, .8f, s * 1.5f, -.4f, -.2f, s * .4f, -.15f, .1f).dreieck(s * .4f, -.15f, .8f, s * .4f, -.15f, .1f, s * 1.5f, -.4f, -.2f);
            b.q(0x101010, s * .32f, .14f, 1.45f, .06f, .1f, .1f);
        }
        for (int i = -2; i <= 2; i++) b.q(0xffffff, i * .09f, -.18f, 1.6f - Math.abs(i) * .06f, .06f, .09f, .05f);
        return b.q(0x8a2030, 0, -.23f, 1.5f, .42f, .04f, .3f).modell(Bau.glatt());
    }
    private void walModell(Bau b) {
        int o = 0x38587a, u = 0xb8c8d0;
        float[][] r = {{8, .3f, .3f}, {7, 1.5f, 1.2f}, {4, 2.3f, 2}, {0, 2.3f, 2.1f}, {-4, 1.4f, 1.4f}, {-7, .5f, .6f}};
        for (int k = 0; k + 1 < r.length; k++) for (int i = 0; i < 14; i++) {
            float c = MathUtils.PI2 * i / 14, a = MathUtils.PI2 * (i + 1) / 14;
            b.farbe(i > 3 && i < 10 ? i % 2 == 0 ? u : hell(u, .9f) : o).viereck(MathUtils.sin(a) * r[k][1], MathUtils.cos(a) * r[k][2], r[k][0], MathUtils.sin(a) * r[k + 1][1], MathUtils.cos(a) * r[k + 1][2], r[k + 1][0], MathUtils.sin(c) * r[k + 1][1], MathUtils.cos(c) * r[k + 1][2], r[k + 1][0], MathUtils.sin(c) * r[k][1], MathUtils.cos(c) * r[k][2], r[k][0]);
        }
        for (int s = -1; s <= 1; s += 2) { b.farbe(o).dreieck(s * 2, -.6f, 3.6f, s * 5.4f, -1.8f, .6f, s * 2, -.6f, 1.6f).dreieck(s * 2, -.6f, 3.6f, s * 2, -.6f, 1.6f, s * 5.4f, -1.8f, .6f); b.q(0xffffff, s * 1.75f, .1f, 5.9f, .1f, .3f, .34f).q(0x101010, s * 1.8f, .1f, 5.95f, .1f, .18f, .18f); }
        walI = new ModelInstance(b.modell(Bau.glatt()));
        for (int s = -1; s <= 1; s += 2) b.farbe(o).dreieck(0, 0, .6f, s * 3, .1f, -1.6f, 0, 0, -.7f).dreieck(0, 0, .6f, 0, 0, -.7f, s * 3, .1f, -1.6f);
        walFluke = new ModelInstance(b.modell(Bau.glatt()));
    }
    private void krakenModell(Bau b, Bau l) {
        b.kugel((x, y, z) -> Himmel.rausch(x * 4 + 9, y * 4, z * 4) > .55f ? 0xb03878 : 0x8a2a68, 0, 6.2f, 0, 4.2f, 1.25f, 18, 13, -1).rohr(0x7a2460, 0, -.4f, 0, 5, 3, 3, 14);
        for (int s = -1; s <= 1; s += 2) { l.kugel((x, y, z) -> 0xffe040, s * 1.9f, 4.4f, 3.4f, 1, 1, 12, 9, -1).q(0x100808, s * 1.95f, 4.4f, 4.36f, .28f, 1.2f, .2f); b.ort(s * 1.9f, 5.5f, 3.7f, 0).q(0x6a1c50, 0, 0, 0, 2.2f, .5f, 1.4f).ort(); }
        ModelBuilder mb = new ModelBuilder();
        mb.begin(); b.teil(mb, "haut", Bau.glatt()); l.teil(mb, "auge", Bau.leuchten(.5f, .4f, .1f));
        kopf = new ModelInstance(mb.end());
        glied = new ModelInstance(b.kugel((x, y, z) -> y < -.35f ? 0xf0b8d0 : 0x9a3070, 0, 0, 0, 1, 1, 9, 7, -1).modell(Bau.glatt()));
    }

    // ------------------------------------------------------------------ Ablauf

    @Override public void update(GameWorld w, float dt) {
        zeit += dt; schutz -= dt;
        Player p = w.player;
        float px = p.pos.x, py = p.pos.y + .9f, pz = p.pos.z;
        for (int i = 0; i < PERLEN; i++) {
            if ((gefunden >> i & 1) != 0 || auf(i) < .5f || muschel[i].dst2(px, py - .5f, pz) > 4.4f) continue;
            gefunden |= 1 << i;
            int n = Integer.bitCount(gefunden);
            w.addMoney(PERLE_WERT, "Perle " + n + "/" + PERLEN);
            if (n == PERLEN) w.addMoney(15000, "Alle Perlen gefunden!");
        }
        for (int i = 0; i < truhe.length; i++) if (!truheOffen[i] && (i != 2 || kraken == 2) && truhe[i].dst2(px, py - .5f, pz) < 5) {
            truheOffen[i] = true;
            if (i == 2) { w.addMoney(krakenBesiegt ? 2500 : 10000, krakenBesiegt ? "Krakenschatz" : "Schatz des Kraken!"); krakenBesiegt = true; } else w.addMoney(800, "Schatztruhe");
            AudioSystem.play(w, "erfolg", .8f);
        }
        if (!p.dead) { haieSchwimmen(w, dt); krakenKampf(w, dt); }
        wal(w, dt);
        if ((blaseT -= dt) < 0) {
            blaseT = .12f + (float) Math.random() * .3f;
            for (float[] q : blasen) if (q[3] <= 0) { q[0] = px + MathUtils.random(-.2f, .2f); q[1] = py + .8f; q[2] = pz + MathUtils.random(-.2f, .2f); q[3] = 5; break; }
        }
        for (float[] q : blasen) if (q[3] > 0) { q[3] -= dt; q[1] += 2.4f * dt; q[0] += MathUtils.sin(zeit * 5 + q[1]) * dt * .4f; }
    }
    /** Öffnung einer Muschel von 0 bis 1. */
    private float auf(int i) { return MathUtils.clamp(MathUtils.sin(zeit * .9f + i * 1.7f) * 2 + 1, 0, 1); }

    private void haieSchwimmen(GameWorld w, float dt) {
        Player p = w.player;
        Hai nah = null;
        for (int i = 0; i < HAIE; i++) {
            Hai x = haie[i];
            x.uhr += dt; x.flucht -= dt;
            float d = x.pos.dst(p.pos.x, p.pos.y + .9f, p.pos.z);
            boolean einer = false;
            for (Hai y : haie) einer |= y != x && y.jagt; // nie zwei gleichzeitig
            if (x.flucht > 0 || reitet || d > 40 || kraken == 1 && d > 8) x.jagt = false; else if (d < 24 && !einer) x.jagt = true;
            if (x.jagt) v.set(p.pos.x, p.pos.y + .9f, p.pos.z).sub(x.pos).nor();
            else { v.set(x.heim).add(MathUtils.sin(x.uhr * .3f) * 17, MathUtils.sin(x.uhr * .2f) * 3, MathUtils.cos(x.uhr * .3f) * 17).sub(x.pos).nor(); }
            x.dir.lerp(v, Math.min(1, dt * (x.jagt ? 2.2f : 1.5f))).nor();
            x.pos.mulAdd(x.dir, dt * (x.jagt ? 7.4f : x.flucht > 0 ? 9 : 4.5f));
            x.pos.y = Math.max(x.pos.y, boden(x.pos.x, x.pos.z) + 1.4f);
            if (!x.jagt) continue;
            if (d < 5.5f) nah = x;
            if (d < 1.9f) { x.flucht = 7; x.jagt = false; p.damage(14, null); AudioSystem.play(w, "punch", 1); w.camera.shake(.5f); }
        }
        haiNah = nah != null;
        if (nah != null) {
            p.claimAction("HAI BOXEN");
            if (w.controls.actionPressed) { w.controls.actionPressed = false; nah.jagt = false; nah.flucht = 25; nah.dir.scl(-1); AudioSystem.play(w, "punch", 1); w.addMoney(150, "Hai vertrieben"); }
        }
    }

    private void krakenKampf(GameWorld w, float dt) {
        Player p = w.player;
        float d = (float) Math.hypot(p.pos.x - mx - GRABEN[0], p.pos.z - mz - GRABEN[1]);
        krakenT += dt;
        if (kraken == 0 && d < 30 && p.pos.y < 9) { kraken = 1; krakenT = 0; java.util.Arrays.fill(siegelAn, false); w.toast("Der Kraken ist wach! Berühr alle fünf Leuchtsteine.", 5, GOLD); w.camera.shake(1); }
        if (kraken != 1) return;
        if (d > 52 || p.pos.y > 34) { kraken = 0; return; }
        int an = 0;
        for (int i = 0; i < SIEGEL; i++) {
            if (!siegelAn[i] && siegel[i].dst2(p.pos.x, p.pos.y + .9f, p.pos.z) < 5) { siegelAn[i] = true; AudioSystem.play(w, "pickup", 1); }
            if (siegelAn[i]) an++;
        }
        if (an == SIEGEL) { kraken = 2; krakenT = 0; AudioSystem.play(w, "erfolg", 1); w.camera.shake(1.5f); w.toast("Der Kraken flieht. Hol dir seinen Schatz!", 4, GOLD); return; }
        if (schutz > 0) return;
        for (int a = 0; a < ARME; a++) for (int g = 2; g < GLIEDER; g++) {
            armPunkt(a, g);
            float r = 1.35f - g * .13f;
            if (arm.dst2(p.pos.x, p.pos.y + .9f, p.pos.z) > (r + .6f) * (r + .6f)) continue;
            schutz = 1.6f; p.damage(12, null); AudioSystem.play(w, "punch", 1); w.camera.shake(.6f);
            v.set(p.pos.x - mx - GRABEN[0], 5, p.pos.z - mz - GRABEN[1]).nor(); p.vel.set(v.scl(8));
            return;
        }
    }
    /** Glied g von Arm a in Weltkoordinaten. */
    private void armPunkt(int a, int g) {
        float weg = kraken == 2 ? Math.min(30, krakenT * 9) : 0, w = a * MathUtils.PI2 / ARME + krakenT * .34f + MathUtils.sin(krakenT * 1.1f + a) * .1f * g, r = 3 + g * 3.1f;
        float hoch = 1.2f + MathUtils.sin(krakenT * 1.5f + a * 1.9f + g * .55f) * g * .75f + g * .55f;
        if (kraken == 0) { r = 3 + g * 1.7f; hoch = .9f; w = a * MathUtils.PI2 / ARME + g * .2f + MathUtils.sin(zeit * .4f + a) * .05f * g; }
        arm.set(mx + GRABEN[0] + MathUtils.sin(w) * r, -16 + hoch - weg, mz + GRABEN[1] + MathUtils.cos(w) * r);
    }

    private void wal(GameWorld w, float dt) {
        walW += dt * .042f;
        wal.set(mx + MathUtils.sin(walW) * 105, 42 + MathUtils.sin(walW * 3) * 7, mz + MathUtils.cos(walW) * 105);
        Player p = w.player;
        if (reitet) {
            p.claimAction("ABSTEIGEN");
            p.pos.set(wal.x, wal.y + 1.9f, wal.z); p.vel.setZero(); p.yaw = walW + MathUtils.PI / 2;
            if (w.controls.actionPressed || w.controls.jump || p.dead) { w.controls.actionPressed = false; reitet = false; p.vel.y = 5; }
        } else if (!p.dead && !haiNah && wal.dst2(p.pos.x, p.pos.y, p.pos.z) < 49) {
            p.claimAction("WAL REITEN");
            if (w.controls.actionPressed) { w.controls.actionPressed = false; reitet = true; AudioSystem.play(w, "pickup", 1); }
        }
    }

    // ------------------------------------------------------------------ Bild

    private boolean sicht(RenderContext ctx, float x, float y, float z, float r) { return ctx.cam.position.dst2(x, y, z) < (SICHT + r) * (SICHT + r) && ctx.cam.frustum.sphereInFrustum(x, y, z, r); }

    @Override public void render(GameWorld w, RenderContext ctx) {
        if (bauten == null) bild();
        for (int i = 0; i < stuecke.size; i++) { Vector3 m = stueckMitte.get(i); if (sicht(ctx, m.x, m.y, m.z, 72)) ctx.batch.render(stuecke.get(i), licht); }
        ctx.batch.render(bauten, licht); ctx.batch.render(leuchtet, licht);
        for (int i = 0; i < PERLEN; i++) {
            Vector3 m = muschel[i];
            if (!sicht(ctx, m.x, m.y, m.z, 2)) continue;
            boolean da = (gefunden >> i & 1) == 0;
            float dreh = i * 77;
            muschelU.transform.setToTranslation(m.x, m.y + .4f, m.z).rotate(0, 1, 0, dreh); ctx.batch.render(muschelU, licht);
            muschelO.transform.setToTranslation(m.x, m.y + .4f, m.z).rotate(0, 1, 0, dreh).translate(0, 0, -.7f).rotate(1, 0, 0, -8 - 50 * auf(i)).translate(0, 0, .7f); ctx.batch.render(muschelO, licht);
            if (!da) continue;
            perle.transform.setToTranslation(m.x, m.y + .4f, m.z).rotate(0, 1, 0, dreh); ctx.batch.render(perle, licht);
            MarkerRenderer.get().pillar(ctx, m.x, m.y, m.z, .2f, 10, TUERKIS);
        }
        for (int i = 0; i < truhe.length; i++) if ((i != 2 || kraken == 2) && sicht(ctx, truhe[i].x, truhe[i].y, truhe[i].z, 2)) {
            truheU.transform.setToTranslation(truhe[i]); ctx.batch.render(truheU, licht);
            truheO.transform.setToTranslation(truhe[i]).translate(0, .62f, -.4f).rotate(1, 0, 0, truheOffen[i] ? -100 : 0); ctx.batch.render(truheO, licht);
            if (!truheOffen[i]) MarkerRenderer.get().pillar(ctx, truhe[i].x, truhe[i].y, truhe[i].z, .3f, 9, GOLD);
        }
        for (int i = 0; i < schwarm.length; i++) {
            float[] s = schwarm[i]; float a = s[5] + zeit * s[4] / s[3], x = mx + s[0] + MathUtils.sin(a) * s[3], z = mz + s[2] + MathUtils.cos(a) * s[3], y = s[1] + MathUtils.sin(zeit * .4f + i) * 1.5f;
            y = Math.max(y, boden(x, z) + 2);
            if (!sicht(ctx, x, y, z, 5)) continue;
            ModelInstance m = tiere.get(i % tiere.size);
            m.transform.setToTranslation(x, y, z).rotateRad(Vector3.Y, a + (s[4] > 0 ? 1 : -1) * MathUtils.PI / 2 + MathUtils.sin(zeit * 9 + i) * .07f).scale(1.7f, 1.7f, 1.7f);
            ctx.batch.render(m, licht);
        }
        for (Hai x : haie) if (sicht(ctx, x.pos.x, x.pos.y, x.pos.z, 3)) {
            haiI.transform.setToTranslation(x.pos).rotateRad(Vector3.Y, MathUtils.atan2(x.dir.x, x.dir.z) + MathUtils.sin(x.uhr * (x.jagt ? 9 : 4)) * .13f).rotateRad(Vector3.X, -(float) Math.asin(MathUtils.clamp(x.dir.y, -1, 1))).scale(1.25f, 1.25f, 1.25f);
            ctx.batch.render(haiI, licht);
        }
        if (sicht(ctx, wal.x, wal.y, wal.z, 10)) {
            float yaw = (walW + MathUtils.PI / 2) * MathUtils.radiansToDegrees;
            walI.transform.setToTranslation(wal).rotate(0, 1, 0, yaw); ctx.batch.render(walI, licht);
            walFluke.transform.set(walI.transform).translate(0, 0, -6.8f).rotate(1, 0, 0, MathUtils.sin(zeit * 1.6f) * 24); ctx.batch.render(walFluke, licht);
        }
        float gx = mx + GRABEN[0], gz = mz + GRABEN[1], weg = kraken == 2 ? krakenT * 9 : 0;
        if (weg < 30 && sicht(ctx, gx, -8, gz, 30)) {
            float a = kraken == 1 ? MathUtils.atan2(w.player.pos.x - gx, w.player.pos.z - gz) : .8f, atmen = 1 + .03f * MathUtils.sin(zeit * 1.4f);
            kopf.transform.setToTranslation(gx, -16 - weg, gz).rotateRad(Vector3.Y, a).scale(atmen, kraken == 0 ? .8f : 1, atmen); ctx.batch.render(kopf, licht);
            for (int k = 0; k < ARME; k++) for (int g = 0; g < GLIEDER; g++) for (int halb = 0; halb < 2; halb++) {
                armPunkt(k, g); v.set(arm);
                if (halb == 1) { if (g == GLIEDER - 1) continue; armPunkt(k, g + 1); v.lerp(arm, .5f); }
                float r = 1.5f - (g + halb * .5f) * .17f;
                glied.transform.setToTranslation(v).scale(r, r * .85f, r); ctx.batch.render(glied, licht);
            }
        }
        if (kraken != 2) for (int i = 0; i < SIEGEL; i++) if (sicht(ctx, siegel[i].x, siegel[i].y, siegel[i].z, 2)) {
            MarkerRenderer.get().box(ctx, siegel[i].x, siegel[i].y, siegel[i].z, zeit * 1.5f, .9f, .9f, .9f, siegelAn[i] ? GOLD : TUERKIS);
            if (kraken == 1 && !siegelAn[i]) MarkerRenderer.get().pillar(ctx, siegel[i].x, siegel[i].y, siegel[i].z, .4f, 16, TUERKIS);
        }
        for (float[] q : quallen) if (sicht(ctx, mx + q[0], q[1], mz + q[2], 2)) { float k = 1 + .15f * MathUtils.sin(zeit * 2.2f + q[3]); qualle.transform.setToTranslation(mx + q[0], q[1] + MathUtils.sin(zeit * .5f + q[3]) * 3, mz + q[2]).scale(k, 2 - k, k); ctx.batch.render(qualle, licht); }
        for (float[] q : blasen) if (q[3] > 0 && ctx.cam.position.dst2(q[0], q[1], q[2]) > 6) { float r = .05f + (5 - q[3]) * .015f; blase.transform.setToTranslation(q[0], q[1], q[2]).scale(r, r, r); ctx.batch.render(blase, licht); }
        ctx.batch.render(strahlen, licht);
    }
}
