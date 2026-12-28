package ch.blockcity.weltraum;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.missions.MarkerRenderer;
import ch.blockcity.render.RenderContext;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import java.util.Random;

/** Raumstation im Orbit. Ich schwebe durch vier Module und durch die Schleuse nach draussen. */
final class Station extends Fremdwelt {
    static final int TAFELN = 14, LECKS = 5;
    static final float ZEIT = 60, WEIT = 95;
    /** Module: x0, y0, z0, x1, y1, z1. */
    private static final float[] KNOTEN = {-5, -3, -5, 5, 3, 5}, LABOR = {5, -2.6f, -2.8f, 21, 2.6f, 2.8f}, KOJEN = {-21, -2.6f, -2.8f, -5, 2.6f, 2.8f},
            KUPPEL = {-3, -2.6f, 5, 3, 2.6f, 14}, SCHLEUSE = {-3, -2.6f, -14, 3, 2.6f, -5};
    /** Wo die Schoggitafeln schweben. */
    private static final float[][] RAEUME = {KNOTEN, LABOR, KOJEN, KUPPEL, SCHLEUSE, LABOR, KOJEN};
    static final Vector3 PULT = new Vector3(3.6f, -2, 3.6f);
    /** Defekte Stellen an der Aussenhaut. */
    static final Vector3[] LECK = {new Vector3(13, 3.4f, 0), new Vector3(-34, 6, 0), new Vector3(34, 6, 0), new Vector3(-13, -4.2f, 0), new Vector3(0, 7.5f, 0)};

    final boolean[] dicht = new boolean[LECKS];
    float flicken;
    int amLeck = -1;
    boolean jagd;
    float rest;
    int gefangen, rekord;
    private final Vector3[] tafel = new Vector3[TAFELN], schub = new Vector3[TAFELN];
    private final boolean[] weg = new boolean[TAFELN];
    private float zeit;
    private ModelInstance bau, glas, schoggi;
    private final Vector3 v = new Vector3();
    private final Color rot = new Color(1, .25f, .15f, 1), gruen = new Color(.3f, 1, .5f, 1);

    Station(float mx, float mz) {
        super(mx, mz);
        for (int i = 0; i < TAFELN; i++) { tafel[i] = new Vector3(); schub[i] = new Vector3(); }
        huelle(null);
        for (int s = -1; s <= 1; s += 2) { fest(s * 34, 6, 0, 16, .3f, 6); fest(s * 34, 6, 12, 16, .3f, 6); }
        fest(0, 6, 0, 84, .8f, .8f); fest(0, 4.4f, 0, .8f, 3, .8f);
    }

    @Override public float boden(float x, float z) { return -10000; }
    @Override public float schwerkraft() { return 0; }
    /** Die Sicherungsleine reicht 95 m weit. */
    @Override protected boolean rand(Vector3 p) {
        float dx = p.x - mx, dz = p.z - mz, d = (float) Math.sqrt(dx * dx + p.y * p.y + dz * dz);
        if (d <= WEIT) return false;
        p.set(mx + dx / d * WEIT, p.y / d * WEIT, mz + dz / d * WEIT);
        return true;
    }
    @Override public void aufwachen(Vector3 aus) { aus.set(mx, -1, mz); }
    static boolean in(float[] m, float x, float y, float z) { return x > m[0] && x < m[3] && y > m[1] && y < m[4] && z > m[2] && z < m[5]; }
    boolean drinnen(Vector3 p) {
        float x = p.x - mx, y = p.y + .9f, z = p.z - mz;
        return in(KNOTEN, x, y, z) || in(LABOR, x, y, z) || in(KOJEN, x, y, z) || in(KUPPEL, x, y, z) || in(SCHLEUSE, x, y, z);
    }

    /** Alle Wände. Ohne Bau setze ich nur die festen Quader, mit Bau zeichne ich dieselben. */
    private void huelle(Bau b) {
        int w = 0xe2e5ea, a = 0xc4c9d0;
        // Knoten: Öffnungen nach allen vier Seiten
        platte(b, w, -5, -3, -5, 5, -3, 5, false); platte(b, w, -5, 3, -5, 5, 3, 5, false);
        platte(b, w, -5, -3, -5, 5, 3, -5, true); platte(b, w, -5, -3, 5, 5, 3, 5, true);
        platte(b, w, -5, -3, -5, -5, 3, 5, true); platte(b, w, 5, -3, -5, 5, 3, 5, true);
        for (int s = -1; s <= 1; s += 2) { // Labor und Kojen
            float x0 = s > 0 ? 5 : -21, x1 = s > 0 ? 21 : -5;
            platte(b, a, x0, -2.6f, -2.8f, x1, -2.6f, 2.8f, false); platte(b, a, x0, 2.6f, -2.8f, x1, 2.6f, 2.8f, false);
            platte(b, w, x0, -2.6f, -2.8f, x1, 2.6f, -2.8f, false); platte(b, w, x0, -2.6f, 2.8f, x1, 2.6f, 2.8f, false);
            platte(b, w, s * 21, -2.6f, -2.8f, s * 21, 2.6f, 2.8f, false);
        }
        // Schleuse, hinten offen
        platte(b, a, -3, -2.6f, -14, 3, -2.6f, -5, false); platte(b, a, -3, 2.6f, -14, 3, 2.6f, -5, false);
        platte(b, w, -3, -2.6f, -14, -3, 2.6f, -5, false); platte(b, w, 3, -2.6f, -14, 3, 2.6f, -5, false);
        platte(b, 0xe0a020, -3, -2.6f, -14, 3, 2.6f, -14, true);
        // Aussichtskuppel: Scheiben sind fest, gezeichnet werden sie als Glas
        platte(b, a, -3, -2.6f, 5, 3, -2.6f, 7, false); platte(b, a, -3, 2.6f, 5, 3, 2.6f, 7, false);
        platte(null, 0, -3, -2.6f, 7, 3, -2.6f, 14, false); platte(null, 0, -3, 2.6f, 7, 3, 2.6f, 14, false);
        platte(null, 0, -3, -2.6f, 5, -3, 2.6f, 14, false); platte(null, 0, 3, -2.6f, 5, 3, 2.6f, 14, false); platte(null, 0, -3, -2.6f, 14, 3, 2.6f, 14, false);
        // Möbel, an denen ich mich stosse
        kiste(b, 0x9aa2ac, 13, -2, -2.2f, 9, 1, 1); kiste(b, 0x9aa2ac, 13, 2, 2.2f, 9, 1, 1);
        kiste(b, 0x505a64, 3.6f, -2.3f, 3.6f, 1.6f, 1.2f, 1.6f);
    }
    /** Dünne Platte zwischen zwei Ecken, auf Wunsch mit einer Luke von 2,8 m in der Mitte. */
    private void platte(Bau b, int farbe, float x0, float y0, float z0, float x1, float y1, float z1, boolean luke) {
        float d = .15f;
        if (!luke) { kiste(b, farbe, (x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2, Math.max(x1 - x0, 2 * d), Math.max(y1 - y0, 2 * d), Math.max(z1 - z0, 2 * d)); return; }
        float l = 1.4f;
        boolean laengsX = x1 > x0;
        float m = laengsX ? (x0 + x1) / 2 : (z0 + z1) / 2, halb = (laengsX ? x1 - x0 : z1 - z0) / 2, c = laengsX ? z0 : x0;
        for (int s = -1; s <= 1; s += 2) {
            float breit = halb - l, mitte = m + s * (l + breit / 2);
            if (laengsX) kiste(b, farbe, mitte, (y0 + y1) / 2, c, breit, y1 - y0, 2 * d); else kiste(b, farbe, c, (y0 + y1) / 2, mitte, 2 * d, y1 - y0, breit);
            float hoch = (y1 - y0) / 2 - l, my = s * (l + hoch / 2);
            if (laengsX) kiste(b, farbe, m, my, c, 2 * l, hoch, 2 * d); else kiste(b, farbe, c, my, m, 2 * d, hoch, 2 * l);
        }
        if (b != null) for (int s = -1; s <= 1; s += 2) { // gelber Rahmen um die Luke
            if (laengsX) b.q(0xe8b020, m + s * 1.42f, 0, c, .1f, 2.9f, .42f).q(0xe8b020, m, s * 1.42f, c, 2.9f, .1f, .42f);
            else b.q(0xe8b020, c, 0, m + s * 1.42f, .42f, 2.9f, .1f).q(0xe8b020, c, s * 1.42f, m, .42f, .1f, 2.9f);
        }
    }
    private void kiste(Bau b, int farbe, float x, float y, float z, float sx, float sy, float sz) {
        if (b == null) fest(x, y, z, sx, sy, sz); else b.q(farbe, x, y, z, sx, sy, sz);
    }

    private Model modell() {
        Bau b = new Bau();
        Random z = new Random(3);
        huelle(b);
        int dunkel = 0x2c343c, gold = 0xd8a838, rotF = 0xd22a22;
        // Labor: Schränke, Schirme, Pflanzen
        for (int i = 0; i < 6; i++) {
            float x = 7.5f + i * 2.2f;
            b.q(i % 2 == 0 ? 0xf2f4f6 : 0xd4dae0, x, .2f, -2.5f, 2, 2.6f, .3f).q(dunkel, x, .7f, -2.32f, 1.5f, .9f, .06f).q(new int[]{0x30c070, 0x2a8ad0, 0xe0a020}[i % 3], x, .7f, -2.28f, 1.34f, .75f, .04f);
            b.q(0x606a74, x, -.5f, -2.3f, 1.4f, .5f, .08f).q(i % 2 == 0 ? 0xf0d040 : 0x50e080, x + .5f, -.5f, -2.24f, .1f, .1f, .04f);
            b.q(i % 2 == 0 ? 0xe4e8ec : 0xf2f4f6, x, -.6f, 2.5f, 2, 2.6f, .3f).q(0x8a5a34, x, -1.2f, 2.25f, 1.6f, .3f, .3f);
            for (int k = 0; k < 4; k++) b.q(k % 2 == 0 ? 0x3f9f4c : 0x66c060, x - .6f + k * .4f, -.8f + z.nextFloat() * .3f, 2.2f, .2f, .5f + z.nextFloat() * .5f, .2f);
            b.q(0xe880ff, x, .2f, 2.25f, 1.5f, .08f, .2f);
        }
        for (int i = 0; i < 5; i++) b.rohr(new int[]{0x50e0a0, 0xe06060, 0x60a0f0, 0xf0d050, 0xc080f0}[i], 10 + i * 1.5f, -1.5f, -2.2f, .16f, -1, .1f, 8);
        // Kojen: Schlafsäcke an der Wand, Küche, Laufband
        for (int i = 0; i < 4; i++) {
            float x = -8 - i * 2.4f;
            b.q(0xeef0f2, x, 0, -2.5f, 2.1f, 3.6f, .3f).q(new int[]{0x3a6ea8, 0xb04838, 0x3a8a58, 0x8a58a8}[i], x, -.1f, -2.25f, 1.1f, 2.6f, .25f).q(0xf6f6f2, x, 1.05f, -2.12f, .8f, .5f, .1f);
            b.q(0xc07840, x + .8f, .9f, -2.3f, .3f, .4f, .06f);
        }
        b.q(0xb8c0c8, -9, -.3f, 2.4f, 4, 3.6f, .5f).q(dunkel, -9.8f, .3f, 2.12f, 1.2f, .9f, .06f).q(rotF, -8, .5f, 2.12f, .9f, .9f, .06f).q(0xffffff, -8, .5f, 2.07f, .6f, .18f, .04f).q(0xffffff, -8, .5f, 2.07f, .18f, .6f, .04f);
        for (int i = 0; i < 6; i++) b.q(new int[]{0xe8c040, 0xd05030, 0x50a060}[i % 3], -10.4f + i * .5f, -.7f, 2.1f, .34f, .5f, .2f);
        b.q(dunkel, -16, -2.3f, 1.4f, 3.4f, .3f, 1.4f).q(gold, -17.6f, -1.2f, 1.4f, .1f, 2, 1.2f);
        b.q(0x303c60, -20.8f, .2f, 0, .1f, 2.6f, 3.6f).q(0xffffff, -20.72f, .4f, .6f, .04f, .5f, .5f).q(0xe0a060, -20.72f, .1f, -.7f, .04f, .9f, .9f);
        // Knoten: Lichter, Pult für die Schoggijagd, Fahnen
        for (int s = -1; s <= 1; s += 2) { b.q(0xfffae8, s * 3, 2.8f, 0, .4f, .08f, 7).q(0xfffae8, s * 13, 2.4f, 0, 11, .08f, .35f); b.q(gold, s * 4.8f, -.2f, 3.4f, .12f, 3, .12f); }
        b.q(0x101418, 3.6f, -1.2f, 4.2f, 1.4f, 1, .1f).q(0xc07830, 3.6f, -1.2f, 4.14f, 1.2f, .8f, .04f).q(0xffffff, 3.6f, -1.2f, 4.1f, .8f, .16f, .03f);
        b.q(rotF, -3.6f, 1, 4.8f, 1.6f, 1.6f, .06f).q(0xffffff, -3.6f, 1, 4.75f, 1.05f, .32f, .04f).q(0xffffff, -3.6f, 1, 4.75f, .32f, 1.05f, .04f);
        // Schleuse: Anzüge
        for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 2; i++) { float q = -7.5f - i * 2.4f; b.q(0xf0f2f4, s * 2.6f, -.4f, q, .4f, 1.9f, .9f).q(gold, s * 2.45f, .85f, q, .5f, .5f, .55f).q(rotF, s * 2.4f, .1f, q, .1f, .12f, .92f); }
        // Rahmen der Kuppel
        for (int s = -1; s <= 1; s += 2) for (int t = -1; t <= 1; t += 2) b.q(0xa8b0b8, s * 3, t * 2.6f, 9.5f, .25f, .25f, 9).q(0xa8b0b8, s * 1, t * 2.6f, 10.5f, .12f, .12f, 7).q(0xa8b0b8, s * 3, 0, 5 + 4.5f + t * 4.5f, .25f, 5.2f, .25f);
        for (int s = -1; s <= 1; s += 2) b.q(0xa8b0b8, 0, s * 2.6f, 14, 6, .25f, .25f).q(0xa8b0b8, s * 3, 0, 9.5f, .12f, .12f, 9);
        b.q(0x3a5a78, 0, -2.35f, 9, 2, .3f, 4);
        // Aussen: Träger, Solarfelder, Kühler, Antennen
        b.q(0xb0b6bc, 0, 6, 0, 84, .5f, .5f).q(0xb0b6bc, 0, 4.4f, 0, .8f, 3, .8f);
        for (int i = -20; i <= 20; i++) b.q(0x8a9098, i * 2.05f, 6, 0, .12f, .8f, .8f);
        for (int s = -1; s <= 1; s += 2) {
            for (int k = 0; k < 2; k++) {
                b.q(gold, s * 34, 6, k * 12, 16, .12f, 6);
                for (int i = 0; i < 8; i++) for (int j = 0; j < 3; j++) b.q((i + j) % 2 == 0 ? 0x1c3c80 : 0x24509c, s * 34 - 7 + i * 2, 6.08f, k * 12 - 2 + j * 2, 1.85f, .08f, 1.85f);
                b.q(0xb0b6bc, s * 34, 6, 6, .4f, .3f, 7);
            }
            for (int k = 0; k < 3; k++) b.q(0xf4f4f4, s * (14 + k * 2.2f), 8.2f, 0, 1.9f, 4, .12f);
            b.q(rotF, s * 13, 0, s * 2.98f, 3, 1.2f, .06f).q(0xffffff, s * 13, 0, s * 3.02f, .8f, .26f, .05f).q(0xffffff, s * 13, 0, s * 3.02f, .26f, .8f, .05f);
        }
        b.rohr(0xf0f2f4, 4, 6, 3.4f, .1f, 8, .1f, 6).rohr(0xf0f2f4, 4, 8, 3.4f, .2f, 8.8f, 1.6f, 14);
        // Dockluke im Boden, darunter hängt die Rakete
        b.rohr(0xe8b020, 0, -2.86f, 0, 1.5f, -2.78f, 1.5f, 16).rohr(0x505a64, 0, -2.8f, 0, 1.25f, -2.72f, 1.25f, 16).rohr(0xc4c9d0, 0, -4.4f, 0, .9f, -3, 1.6f, 12);
        ModelBuilder mb = new ModelBuilder();
        mb.begin(); b.teil(mb, "station", Bau.glatt());
        return mb.end();
    }

    // ------------------------------------------------------------------ Ablauf

    void ankunft(boolean neu) { jagd = false; flicken = 0; if (neu) java.util.Arrays.fill(dicht, false); }

    void jagdStarten(GameWorld w) {
        jagd = true; rest = ZEIT; gefangen = 0;
        Random z = new Random();
        for (int i = 0; i < TAFELN; i++) {
            float[] r = RAEUME[i % 7];
            weg[i] = false;
            tafel[i].set(r[0] + 1 + z.nextFloat() * (r[3] - r[0] - 2), r[1] + 1 + z.nextFloat() * (r[4] - r[1] - 2.2f), r[2] + 1 + z.nextFloat() * (r[5] - r[2] - 2));
            schub[i].set(z.nextFloat() - .5f, z.nextFloat() - .5f, z.nextFloat() - .5f).scl(.6f);
        }
        w.toast("Fang alle " + TAFELN + " Schoggitafeln in 60 Sekunden!", 3, new Color(1, .85f, .4f, 1));
    }

    @Override public void update(GameWorld w, float dt) {
        zeit += dt;
        Vector3 p = w.player.pos;
        if (jagd) {
            rest -= dt;
            for (int i = 0; i < TAFELN; i++) {
                if (weg[i]) continue;
                float[] r = RAEUME[i % 7];
                tafel[i].mulAdd(schub[i], dt);
                if (tafel[i].x < r[0] + .8f || tafel[i].x > r[3] - .8f) schub[i].x *= -1;
                if (tafel[i].y < r[1] + .8f || tafel[i].y > r[4] - .8f) schub[i].y *= -1;
                if (tafel[i].z < r[2] + .8f || tafel[i].z > r[5] - .8f) schub[i].z *= -1;
                tafel[i].x = MathUtils.clamp(tafel[i].x, r[0] + .7f, r[3] - .7f); tafel[i].y = MathUtils.clamp(tafel[i].y, r[1] + .7f, r[4] - .7f); tafel[i].z = MathUtils.clamp(tafel[i].z, r[2] + .7f, r[5] - .7f);
                if (tafel[i].dst2(p.x - mx, p.y + .9f, p.z - mz) < 1.7f) { weg[i] = true; gefangen++; AudioSystem.play(w, "pickup", .8f); }
            }
            if (gefangen == TAFELN || rest <= 0) {
                jagd = false;
                int geld = gefangen * 60 + (gefangen == TAFELN ? 400 + (int) rest * 20 : 0);
                boolean neu = gefangen > rekord;
                rekord = Math.max(rekord, gefangen);
                w.addMoney(geld, gefangen + " von " + TAFELN + " Tafeln" + (neu ? ", neuer Rekord!" : ""));
            }
        }
        amLeck = -1;
        for (int i = 0; i < LECKS; i++) if (!dicht[i] && v.set(LECK[i]).add(mx, 0, mz).dst2(p.x, p.y + .9f, p.z) < 6.5f) amLeck = i;
        if (amLeck < 0) flicken = 0;
        else if ((flicken += dt / 1.8f) >= 1) {
            dicht[amLeck] = true; flicken = 0;
            int n = offen();
            AudioSystem.play(w, "erfolg", .8f);
            w.addMoney(n == 0 ? 2500 : 400, n == 0 ? "Alles geflickt!" : "Geflickt, noch " + n);
        }
    }
    int offen() { int n = 0; for (boolean d : dicht) if (!d) n++; return n; }

    @Override public void render(GameWorld w, RenderContext ctx) {
        if (bau == null) {
            bau = new ModelInstance(modell()); bau.transform.setToTranslation(mx, 0, mz);
            Bau b = new Bau();
            int g = 0x9fd4ee;
            b.q(g, 0, -2.6f, 10.5f, 6, .05f, 7).q(g, 0, 2.6f, 10.5f, 6, .05f, 7).q(g, -3, 0, 9.5f, .05f, 5.2f, 9).q(g, 3, 0, 9.5f, .05f, 5.2f, 9).q(g, 0, 0, 14, 6, 5.2f, .05f);
            b.q(0x4090ff, 0, 0, -14, 2.8f, 2.8f, .05f);
            glas = new ModelInstance(b.modell(Bau.glas(.2f))); glas.transform.setToTranslation(mx, 0, mz);
            b.q(0xc02a22, 0, 0, 0, .62f, .32f, .08f).q(0xffffff, 0, 0, 0, .3f, .1f, .1f).q(0x5a3018, .36f, 0, 0, .14f, .3f, .06f);
            schoggi = new ModelInstance(b.modell(Bau.leuchten(.18f, .1f, .08f)));
        }
        ctx.batch.render(bau, ctx.env);
        if (jagd) for (int i = 0; i < TAFELN; i++) if (!weg[i]) {
            schoggi.transform.setToTranslation(mx + tafel[i].x, tafel[i].y, mz + tafel[i].z).rotate(.4f, 1, .3f, zeit * 50 + i * 77);
            ctx.batch.render(schoggi, ctx.env);
        }
        MarkerRenderer mr = MarkerRenderer.get();
        for (int i = 0; i < LECKS; i++) {
            float x = mx + LECK[i].x, z = mz + LECK[i].z;
            if (!dicht[i]) mr.box(ctx, x, LECK[i].y - .3f, z, zeit * 2, .5f, .5f, .5f, (int) (zeit * 4) % 2 == 0 ? rot : gruen);
        }
        ctx.batch.render(glas, ctx.env);
    }
}
