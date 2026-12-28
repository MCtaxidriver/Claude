package ch.blockcity.world;

import ch.blockcity.GameWorld;
import ch.blockcity.Worlds;
import ch.blockcity.city.CityMap;
import ch.blockcity.minigames.Sites;
import ch.blockcity.netz.Netz;
import ch.blockcity.render.Glanz;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.weltraum.Bau;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Tierpark mit vier Gehegen. Am Zaun kann ich füttern, dann kommen die Tiere zu mir. */
public class Tierpark implements GameSystem {
    public static final String PREFS = "blockcity_tierpark";
    private static final int ELEFANT = 0, GIRAFFE = 1, LOEWE = 2, PINGUIN = 3;
    private static final String[] NAME = {"ELEFANTEN", "GIRAFFEN", "LÖWEN", "PINGUINE"}, DANK = {"Der Rüssel ist schneller als du.", "Die Zunge war sehr lang.", "Zum Glück ist da ein Zaun.", "Alle wollen den gleichen Fisch."};
    private static final int[] ZAHL = {2, 2, 3, 7};
    private static final float[] TEMPO = {.9f, 1.1f, 1.2f, .55f}, RAND = {2.2f, 1.8f, 1.6f, .9f}, BEIN_X = {.55f, .3f, .2f, 0}, BEIN_Z = {.85f, .7f, .55f, 0}, BEIN_Y = {1.3f, 2.1f, .72f, 0};
    /** Gehege als {x0, z0, x1, z1} um die Mitte des Parks. */
    private static final float[][] GEHEGE = {{-25, -24, -4, -4}, {4, -24, 25, -4}, {-25, 4, -4, 25}, {4, 4, 25, 25}};
    private static final float TX = 15, TZ = 15.5f, TR = 5;

    private static final class Tier { int art; float x, z, yaw, zx, zz, pause, schritt, vorSchritt, geh, gross = 1; }

    private final GameWorld w;
    private final Vector3 ort = new Vector3(), v = new Vector3();
    private boolean da;
    private final Tier[] tiere;
    private final float[] futter = new float[4];
    private final float[] fx = new float[4], fz = new float[4];
    private int gefuettert;
    private ModelInstance platz, teich;
    private final ModelInstance[] leib = new ModelInstance[4], bein = new ModelInstance[4], knie = new ModelInstance[4], kopf = new ModelInstance[4], schwanz = new ModelInstance[4]; private ModelInstance ruessel, ohr, fluegel;
    /** Drehpunkte: Kopf und Schwanz, dazu die Höhe des Knies unter der Hüfte. */
    private static final float[][] KOPF = new float[4][], SCHWANZ = new float[4][]; private static final float[] KNIE = new float[4];
    static { KOPF[ELEFANT] = new float[]{0, 2.45f, 1.25f}; KOPF[GIRAFFE] = new float[]{0, 2.8f, .8f}; KOPF[LOEWE] = new float[]{0, 1.24f, .72f}; KOPF[PINGUIN] = new float[]{0, .76f, 0}; SCHWANZ[ELEFANT] = new float[]{0, 2.3f, -1.4f}; SCHWANZ[GIRAFFE] = new float[]{0, 2.75f, -.98f}; SCHWANZ[LOEWE] = new float[]{0, 1.12f, -.74f}; KNIE[ELEFANT] = .62f; KNIE[GIRAFFE] = 1.05f; KNIE[LOEWE] = .34f; }
    private final java.util.Random r = new java.util.Random(11);

    public Tierpark(GameWorld w) {
        this.w = w;
        CityMap m = w.city;
        float[] o = new float[2];
        for (int[] g : new int[][]{{CityMap.cellOf(m.playerSpawn.x) + 40, CityMap.cellOf(m.playerSpawn.z) + 40}, {380, 470}, {520, 480}, {600, 400}, {640, 200}, {560, 560}, {645, 610}, {240, 620}, {173, 640}}) {
            if (!Sites.find(m, CityMap.cellCenter(g[0]), CityMap.cellCenter(g[1]), 7, 7, 1, 130, -1, o)) continue;
            float tief = 1e9f, hoch = -1e9f;
            for (int i = -3; i <= 3; i++) for (int j = -3; j <= 3; j++) { float h = w.groundHeight(o[0] + i * 9, o[1] + j * 9, 0); tief = Math.min(tief, h); hoch = Math.max(hoch, h); }
            if (hoch - tief > .5f) continue;
            da = true; break;
        }
        if (System.getenv("BLOCKCITY_SCENARIO") != null) System.out.println("[TIERPARK] " + da + " " + CityMap.cellOf(o[0]) + "," + CityMap.cellOf(o[1]));
        int n = 0; for (int k : ZAHL) n += k;
        tiere = new Tier[n];
        if (!da) return;
        Sites.belegen(m, o, 7, 7, false);
        ort.set(o[0], 0, o[1]); ort.y = Sites.ground(w, ort.x, ort.z) - .06f;
        m.pois.add(new CityMap.PointOfInterest("park", "Tierpark", ort.x, ort.z - 26));
        for (float[] g : GEHEGE) {
            fest(g[0], g[1], g[2], g[1]); fest(g[0], g[3], g[2], g[3]);
            fest(g[0], g[1], g[0], g[3]); fest(g[2], g[1], g[2], g[3]);
        }
        for (int s = -1; s <= 1; s += 2) m.fest(ort.x + s * 3.6f - .5f, ort.y, ort.z - 27.5f, ort.x + s * 3.6f + .5f, ort.y + 4.4f, ort.z - 26.5f);
        n = 0;
        for (int a = 0; a < 4; a++) for (int i = 0; i < ZAHL[a]; i++) {
            Tier t = tiere[n++] = new Tier(); t.art = a; ziel(t); t.x = t.zx; t.z = t.zz; ziel(t); t.yaw = r.nextFloat() * 6;
            if (a < 3 && i == ZAHL[a] - 1) t.gross = .62f; // ein Jungtier
        }
        Preferences p = prefs();
        if (p != null) gefuettert = p.getInteger("gefuettert", 0);
    }

    /** Platz auf dem Weg vor einem Gehege, y ist die Blickrichtung zu den Tieren. */
    public Vector3 davor(int a) { return new Vector3(ort.x + (GEHEGE[a][0] + GEHEGE[a][2]) / 2, a < 2 ? MathUtils.PI : 0, ort.z + (a < 2 ? -2.7f : 2.7f)); }
    /** Nur zum Testen: wo das erste Tier einer Art steht. */
    public Vector3 testOrt(int a) { for (Tier t : tiere) if (t != null && t.art == a) return new Vector3(ort.x + t.x, ort.y, ort.z + t.z); return ort; }
    public int gefuettert() { return gefuettert; }

    private static Preferences prefs() { try { return Gdx.app != null ? Gdx.app.getPreferences(Worlds.prefs(PREFS)) : null; } catch (Throwable t) { return null; } }
    private void fest(float x0, float z0, float x1, float z1) { w.city.fest(ort.x + x0 - .12f, ort.y, ort.z + z0 - .12f, ort.x + x1 + .12f, ort.y + 1.5f, ort.z + z1 + .12f); }

    private boolean imTeich(float x, float z, float dazu) { return Math.hypot(x - TX, z - TZ) < TR + dazu; }
    private void ziel(Tier t) {
        float[] g = GEHEGE[t.art]; float d = RAND[t.art];
        for (int i = 0; i < 12; i++) {
            t.zx = MathUtils.lerp(g[0] + d, g[2] - d, r.nextFloat()); t.zz = MathUtils.lerp(g[1] + d, g[3] - d, r.nextFloat());
            if (Math.hypot(t.zx - (g[0] + g[2]) / 2, t.zz - (g[1] + g[3]) / 2) > 3.6f || t.art == PINGUIN) break; // in der Mitte liegen Felsen oder Bäume
        }
        t.pause = r.nextFloat() < .5f ? 1 + r.nextFloat() * 4 : 0;
    }

    @Override public void update(GameWorld w, float dt) {
        if (!da || Vector3.dst2(w.player.pos.x, 0, w.player.pos.z, ort.x, 0, ort.z) > 110 * 110) return;
        float px = w.player.pos.x - ort.x, pz = w.player.pos.z - ort.z;
        for (int a = 0; a < 4; a++) if (futter[a] > 0) futter[a] -= dt;
        fremd -= dt;
        for (int i = 0; i < tiere.length; i++) laufen(tiere[i], i, dt);
        if (fremd <= 0 && (sendeT -= dt) <= 0 && Netz.zusammen() && Netz.inst.chefBei(ort.x, ort.z, 105)) {
            sendeT = .6f;
            StringBuilder b = new StringBuilder("TP|");
            for (Tier t : tiere) b.append(Math.round(t.x * 20)).append(',').append(Math.round(t.z * 20)).append(',').append(Math.round(t.zx * 20)).append(',').append(Math.round(t.zz * 20)).append(',').append(t.pause > 0 ? 1 : 0).append(';');
            Netz.inst.sende(b.toString());
        }
        if (w.player.vehicle != null || w.player.dead || w.wantedLevel > 0 || Math.abs(w.player.pos.y - ort.y) > 1) return;
        for (int a = 0; a < 4; a++) {
            float[] g = GEHEGE[a];
            float nx = MathUtils.clamp(px, g[0], g[2]), nz = MathUtils.clamp(pz, g[1], g[3]), d = (float) Math.hypot(px - nx, pz - nz);
            if (d < .2f || d > 2.4f || futter[a] > 0) continue;
            w.player.claimAction(NAME[a] + " FÜTTERN");
            if (!w.controls.actionPressed) return;
            w.controls.actionPressed = false;
            futter[a] = 14; fx[a] = nx; fz[a] = nz;
            if (Netz.zusammen()) Netz.inst.sende("TF|" + a + "|" + nx + "|" + nz);
            for (Tier t : tiere) if (t.art == a) t.pause = 0;
            w.player.health = Math.min(w.player.maxHealth, w.player.health + 5);
            w.toast(DANK[a], 3);
            int alt = gefuettert; gefuettert |= 1 << a;
            if (alt != 15 && gefuettert == 15) { w.addMoney(5000, null); w.toast("Alle Tiere gefüttert! +CHF 5000 vom Tierpark", 5, new Color(.5f, 1, .5f, 1)); }
            Preferences p = prefs();
            if (p != null && alt != gefuettert) { p.putInteger("gefuettert", gefuettert); p.flush(); }
            return;
        }
    }

    private float fremd, sendeT;
    /** Stand der Tiere vom Gerät, das sie gerade führt. */
    public void vonNetz(String[] p) {
        if (!da) return;
        String[] s = p[2].split(";");
        fremd = 2.2f;
        for (int i = 0; i < Math.min(s.length, tiere.length); i++) {
            String[] q = s[i].split(","); Tier t = tiere[i];
            float x = Integer.parseInt(q[0]) / 20f, z = Integer.parseInt(q[1]) / 20f, g = Math.hypot(x - t.x, z - t.z) > 5 ? 1 : .35f;
            t.x += (x - t.x) * g; t.z += (z - t.z) * g; t.zx = Integer.parseInt(q[2]) / 20f; t.zz = Integer.parseInt(q[3]) / 20f; t.pause = q[4].equals("1") ? 1 : 0;
        }
    }
    /** Ein Mitspieler füttert. */
    public void gefuettertVon(String[] p) {
        int a = Integer.parseInt(p[2]);
        if (!da || a < 0 || a > 3) return;
        futter[a] = 14; fx[a] = Float.parseFloat(p[3]); fz[a] = Float.parseFloat(p[4]);
        for (Tier t : tiere) if (t.art == a) t.pause = 0;
    }

    private void laufen(Tier t, int nr, float dt) {
        float[] g = GEHEGE[t.art];
        boolean hungrig = futter[t.art] > 0;
        float zx = t.zx, zz = t.zz, d = RAND[t.art] * t.gross;
        if (hungrig) { // nebeneinander an den Zaun, jeder an seinen Platz
            float quer = (nr % 7 - 3) * (t.art == PINGUIN ? .7f : 1.5f * RAND[t.art]) * (t.art == PINGUIN ? 1 : .8f);
            boolean seite = fx[t.art] == g[0] || fx[t.art] == g[2];
            zx = MathUtils.clamp(fx[t.art] + (seite ? 0 : quer), g[0] + d, g[2] - d); zz = MathUtils.clamp(fz[t.art] + (seite ? quer : 0), g[1] + d, g[3] - d);
        } else if (t.pause > 0) { t.pause -= dt; return; }
        float dx = zx - t.x, dz = zz - t.z, l = (float) Math.sqrt(dx * dx + dz * dz);
        if (l < .3f) { if (hungrig) drehen(t, fx[t.art] - t.x, fz[t.art] - t.z, dt); else if (fremd <= 0) ziel(t); return; }
        float s = TEMPO[t.art] * (hungrig ? 2.2f : 1) * (t.art == PINGUIN && imTeich(t.x, t.z, 0) ? 2.5f : 1);
        drehen(t, dx, dz, dt);
        t.x += MathUtils.sin(t.yaw) * Math.min(l, s * dt); t.z += MathUtils.cos(t.yaw) * Math.min(l, s * dt);
        t.x = MathUtils.clamp(t.x, g[0] + d * .8f, g[2] - d * .8f); t.z = MathUtils.clamp(t.z, g[1] + d * .8f, g[3] - d * .8f);
        if (t.art != PINGUIN) { // um die Mitte herum
            float mx = t.x - (g[0] + g[2]) / 2, mz = t.z - (g[1] + g[3]) / 2, m = (float) Math.hypot(mx, mz);
            if (m < 3 && m > .01f) { t.x += mx / m * (3 - m); t.z += mz / m * (3 - m); }
        }
        t.schritt += s * dt * (t.art == PINGUIN ? 14 : t.art == LOEWE ? 5 : 2.6f);
    }
    private static void drehen(Tier t, float dx, float dz, float dt) {
        float soll = MathUtils.atan2(dx, dz), d = MathUtils.atan2(MathUtils.sin(soll - t.yaw), MathUtils.cos(soll - t.yaw));
        t.yaw += MathUtils.clamp(d, -2.6f * dt, 2.6f * dt);
    }

    // ---------------------------------------------------------------- Bilder

    private void bauen() {
        Bau b = new Bau();
        b.q(0x74a858, 0, .03f, 0, 55, .06f, 55).q(0xd4c49c, 0, .06f, 0, 6, .05f, 55).q(0xd4c49c, 0, .065f, 0, 55, .05f, 6);
        int[] grund = {0xc2ad7c, 0x9cba62, 0xceb27a, 0xdde8f0};
        for (int a = 0; a < 4; a++) {
            float[] g = GEHEGE[a]; float mx = (g[0] + g[2]) / 2, mz = (g[1] + g[3]) / 2;
            b.q(grund[a], mx, .07f, mz, g[2] - g[0], .06f, g[3] - g[1]);
            for (int s = 0; s < 4; s++) {
                boolean x = s < 2; float lang = x ? g[2] - g[0] : g[3] - g[1], fest = s == 0 ? g[1] : s == 1 ? g[3] : s == 2 ? g[0] : g[2];
                for (float h : new float[]{.5f, .95f, 1.35f}) b.q(0x8a6238, x ? mx : fest, h, x ? fest : mz, x ? lang : .09f, .12f, x ? .09f : lang);
                for (int i = 0; i <= 7; i++) { float q = (x ? g[0] : g[1]) + lang * i / 7; b.q(0x6a4826, x ? q : fest, .75f, x ? fest : q, .22f, 1.5f, .22f); }
            }
            // Tafel mit der Farbe des Tiers an der Kreuzung
            float tx = a % 2 == 0 ? -3.4f : 3.4f, tz = a < 2 ? -3.4f : 3.4f;
            b.q(0x6a4826, tx, .7f, tz, .12f, 1.4f, .12f).q(0xf4ead0, tx, 1.65f, tz, .9f, .7f, .1f).q(new int[]{0x8c9098, 0xe0b058, 0xb87830, 0x202428}[a], tx, 1.65f, tz, .5f, .4f, .16f);
        }
        java.util.Random z = new java.util.Random(5);
        // Felsen bei Elefanten und Löwen, hohe Bäume bei den Giraffen
        for (int i = 0; i < 5; i++) { b.brocken(0x9a948a, -14.5f + z.nextFloat() * 2.4f - 1.2f, .6f, -14 + z.nextFloat() * 2.4f - 1.2f, .9f + z.nextFloat() * .7f, z); b.brocken(0xb09a70, -14.5f + z.nextFloat() * 2.6f - 1.3f, .5f + i * .25f, 14.5f + z.nextFloat() * 2.6f - 1.3f, 1 + z.nextFloat() * .6f, z); }
        for (int i = 0; i < 3; i++) { float x = 14.5f + MathUtils.sin(i * 2.1f) * 1.5f, q = -14 + MathUtils.cos(i * 2.1f) * 1.5f, h = 4.4f + i * .5f; b.rohr(0x7a5a38, x, 0, q, .22f, h, .14f, 7).q(0x6a9a40, x, h + .1f, q, 3, .5f, 3).q(0x78aa4a, x, h + .55f, q, 1.9f, .45f, 1.9f); }
        // Becken mit Eisschollen
        b.rohr(0xb8c4cc, TX, .05f, TZ, TR + .5f, .22f, TR + .4f, 22);
        b.brocken(0xf0f6fc, 21, .7f, 21, 1.7f, z).brocken(0xe4eef8, 19, .5f, 22.5f, 1.2f, z).brocken(0xf0f6fc, 22.6f, .5f, 18.6f, 1.1f, z);
        // Eingang
        for (int s = -1; s <= 1; s += 2) b.q(0x7a5230, s * 3.6f, 2.2f, -27, 1, 4.4f, 1).q(0x4c9a40, s * 3.6f, 4.7f, -27, 1.7f, .8f, 1.7f);
        b.q(0x8a6238, 0, 4, -27, 6.4f, .9f, .4f);
        for (int i = 0; i < 4; i++) b.q(new int[]{0x8c9098, 0xe8b850, 0xc88030, 0x303438}[i], -2.1f + i * 1.4f, 4, -27, .8f, .6f, .55f);
        for (int i = -1; i <= 1; i += 2) for (int j = -1; j <= 1; j += 2) b.q(0x8a5a30, i * 1.9f, .5f, j * 12, .5f, .1f, 1.9f).q(0x404448, i * 1.9f, .25f, j * 12, .4f, .5f, .1f);
        platz = Glanz.draussen(new ModelInstance(b.modell(Bau.matt())));

        // Der Teich bleibt offen, auch wenn ringsum Schnee liegt
        teich = new ModelInstance(b.rohr(0x2f86c4, TX, .1f, TZ, TR, .24f, TR, 22).q(0xf4faff, TX + 1.4f, .3f, TZ - 1, 1.8f, .16f, 1.5f).q(0xf4faff, TX - 2, .3f, TZ + 1.6f, 1.3f, .16f, 1.6f).modell(Bau.matt()));

        int e = 0x8c9098, e2 = 0x7c8088, zahn = 0xf4f0e4;
        b.q(e, 0, 2.02f, 0, 1.6f, 1.6f, 2.5f).q(e, 0, 2.0f, 0, 1.84f, 1.2f, 2.2f).q(e, 0, 2.3f, .7f, 1.5f, 1.3f, 1.1f).q(e, 0, 2.1f, -1, 1.5f, 1.4f, .8f).q(e2, 0, 1.3f, 0, 1.3f, .16f, 2).q(e2, 0, 2.86f, 0, .5f, .06f, 1.9f);
        leib[ELEFANT] = fertig(b);
        b.q(e, 0, .06f, .4f, 1.1f, 1.1f, .9f).q(e, 0, .42f, .35f, .9f, .5f, .7f).q(e2, 0, -.34f, .8f, .5f, .4f, .3f);
        for (int s = -1; s <= 1; s += 2) b.q(zahn, s * .34f, -.5f, .98f, .13f, .13f, .5f).q(zahn, s * .34f, -.44f, 1.28f, .11f, .12f, .24f).q(0xffffff, s * .555f, .16f, .66f, .02f, .16f, .16f).q(0x181818, s * .565f, .16f, .68f, .02f, .1f, .1f).q(e2, s * .555f, .27f, .66f, .03f, .05f, .2f);
        kopf[ELEFANT] = fertig(b);
        ohr = fertig(b.q(e2, .42f, -.05f, 0, .8f, 1.1f, .1f).q(e2, .36f, -.66f, 0, .5f, .26f, .1f).q(0xb09a9a, .42f, -.05f, .055f, .6f, .8f, .012f));
        ruessel = fertig(b.q(e, 0, -.2f, 0, .36f, .44f, .36f).q(e2, 0, -.1f, .182f, .3f, .04f, .01f).q(e2, 0, -.24f, .182f, .3f, .04f, .01f));
        schwanz[ELEFANT] = fertig(b.q(e2, 0, -.45f, 0, .09f, .9f, .09f).q(0x3a3c42, 0, -.98f, 0, .16f, .24f, .14f));
        bein[ELEFANT] = fertig(b.q(e, 0, -.3f, 0, .56f, .8f, .6f)); knie[ELEFANT] = fertig(b.q(e2, 0, -.3f, 0, .48f, .7f, .5f).q(e2, 0, -.6f, .03f, .54f, .16f, .58f)
                .q(zahn, 0, -.62f, .325f, .13f, .1f, .03f).q(zahn, -.17f, -.62f, .31f, .12f, .1f, .03f).q(zahn, .17f, -.62f, .31f, .12f, .1f, .03f));

        int f = 0xe4b45c, fl = 0x9a5a28, hell = 0xf4e0b8;
        b.q(f, 0, 2.55f, 0, .86f, 1, 1.8f).q(f, 0, 2.5f, 0, .96f, .7f, 1.5f).q(f, 0, 2.78f, .55f, .8f, .8f, .8f).q(hell, 0, 2.03f, 0, .6f, .08f, 1.5f);
        java.util.Random zf = new java.util.Random(11); for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 12; i++) { float q = -.72f + (i % 6) * .29f, h = 2.32f + (i / 6) * .36f; b.q(fl, s * .482f, h + zf.nextFloat() * .06f, q, .012f, .2f + zf.nextFloat() * .1f, .19f + zf.nextFloat() * .05f); } for (int i = 0; i < 5; i++) b.q(fl, (i % 2 - .5f) * .4f, 3.052f, -.7f + i * .32f, .26f, .012f, .22f);
        leib[GIRAFFE] = fertig(b);
        b.q(f, 0, .3f, .02f, .5f, .8f, .56f).q(f, 0, 1.0f, .1f, .42f, .8f, .46f).q(f, 0, 1.75f, .18f, .36f, .9f, .4f).q(fl, 0, 1.1f, -.13f, .11f, 2, .1f).q(f, 0, 2.38f, .34f, .42f, .44f, .5f).q(f, 0, 2.34f, .66f, .34f, .34f, .3f).q(hell, 0, 2.27f, .86f, .3f, .26f, .2f).q(0x6a4020, .07f, 2.33f, .965f, .05f, .05f, .01f).q(0x6a4020, -.07f, 2.33f, .965f, .05f, .05f, .01f).q(0x8a5a40, 0, 2.18f, .87f, .24f, .03f, .19f);
        for (int s = -1; s <= 1; s += 2) { b.q(f, s * .12f, 2.68f, .26f, .07f, .22f, .07f).q(0x4a2c14, s * .12f, 2.82f, .26f, .1f, .1f, .1f).q(0xffffff, s * .212f, 2.44f, .42f, .012f, .12f, .12f).q(0x181818, s * .218f, 2.44f, .44f, .012f, .08f, .08f).q(f, s * .32f, 2.5f, .18f, .28f, .13f, .07f).q(0xe0a090, s * .33f, 2.5f, .217f, .2f, .07f, .006f); for (int i = 0; i < 6; i++) b.q(fl, s * (i < 2 ? .253f : i < 4 ? .213f : .183f), .1f + i * .36f, .06f + (i % 2) * .14f, .012f, .24f, .18f); }
        kopf[GIRAFFE] = fertig(b); schwanz[GIRAFFE] = fertig(b.q(f, 0, -.4f, 0, .07f, .8f, .07f).q(0x3a2414, 0, -.92f, 0, .15f, .36f, .13f));
        bein[GIRAFFE] = fertig(b.q(f, 0, -.35f, 0, .3f, .9f, .36f).q(fl, .152f, -.3f, 0, .012f, .3f, .2f).q(fl, -.152f, -.3f, 0, .012f, .3f, .2f).q(f, 0, -.85f, 0, .22f, .4f, .24f)); knie[GIRAFFE] = fertig(b.q(f, 0, 0, .01f, .25f, .2f, .26f).q(hell, 0, -.45f, 0, .19f, .8f, .2f).q(0x4a3420, 0, -.97f, .02f, .25f, .18f, .29f));

        int l = 0xd8a24c, m = 0x8a4a20, m2 = 0x6e3816, be = 0xecc888;
        b.q(l, 0, .98f, 0, .56f, .56f, 1.4f).q(l, 0, 1.02f, .42f, .64f, .62f, .56f).q(l, 0, .98f, -.46f, .6f, .56f, .5f).q(be, 0, .7f, 0, .44f, .06f, 1.1f).q(l, 0, 1.27f, 0, .3f, .06f, 1.2f);
        leib[LOEWE] = fertig(b);
        b.q(m, 0, .04f, .06f, .96f, .92f, .34f).q(m2, 0, .04f, -.1f, .8f, .82f, .26f).q(m, 0, -.46f, .1f, .56f, .3f, .36f).q(m2, 0, .52f, .02f, .5f, .14f, .3f); for (int s = -1; s <= 1; s += 2) b.q(m2, s * .48f, .04f, .02f, .1f, .56f, .26f);
        b.q(l, 0, .08f, .34f, .52f, .52f, .36f).q(l, 0, .06f, .56f, .28f, .24f, .16f).q(be, 0, -.07f, .58f, .34f, .18f, .2f).q(0x301810, 0, .1f, .655f, .15f, .09f, .04f).q(0x301810, 0, -.02f, .685f, .02f, .1f, .01f).q(0xa84a40, 0, -.17f, .56f, .22f, .03f, .18f).q(m, 0, -.24f, .54f, .16f, .12f, .12f);
        for (int s = -1; s <= 1; s += 2) b.q(0xf8e070, s * .15f, .2f, .525f, .11f, .08f, .02f).q(0x181818, s * .145f, .2f, .538f, .04f, .08f, .01f).q(l, s * .3f, .44f, .16f, .2f, .18f, .1f).q(0x5a3020, s * .3f, .43f, .215f, .11f, .09f, .01f).q(0xffffff, s * .09f, -.2f, .67f, .035f, .07f, .03f).q(m2, s * .15f, .275f, .53f, .13f, .03f, .02f);
        kopf[LOEWE] = fertig(b); schwanz[LOEWE] = fertig(b.q(l, 0, 0, -.32f, .08f, .08f, .66f).q(l, 0, .06f, -.68f, .08f, .16f, .1f).q(m, 0, .17f, -.72f, .18f, .22f, .18f));
        bein[LOEWE] = fertig(b.q(l, 0, -.14f, 0, .22f, .46f, .28f)); knie[LOEWE] = fertig(b.q(l, 0, -.14f, 0, .17f, .36f, .19f).q(be, 0, -.33f, .05f, .23f, .12f, .3f).q(0x5a4030, 0, -.36f, .205f, .16f, .04f, .02f));

        int sw = 0x22262c, we = 0xf6f6f2, or = 0xf0a020;
        b.q(sw, 0, .44f, 0, .38f, .5f, .32f).q(sw, 0, .3f, 0, .42f, .26f, .36f).q(sw, 0, .66f, 0, .3f, .16f, .26f).q(we, 0, .4f, .15f, .28f, .46f, .07f).q(we, 0, .28f, .17f, .32f, .22f, .06f).q(sw, 0, .16f, -.2f, .16f, .08f, .14f);
        for (int s = -1; s <= 1; s += 2) b.q(or, s * .1f, .07f, .05f, .13f, .07f, .16f).q(or, s * .06f, .04f, .16f, .04f, .04f, .1f).q(or, s * .14f, .04f, .16f, .04f, .04f, .1f);
        leib[PINGUIN] = fertig(b);
        b.q(sw, 0, .13f, 0, .28f, .24f, .27f).q(sw, 0, .26f, -.01f, .22f, .06f, .2f).q(or, 0, .1f, .19f, .08f, .05f, .16f).q(0xc87a10, 0, .07f, .17f, .07f, .03f, .11f).q(0xf4c850, 0, -.02f, .1f, .24f, .06f, .12f); for (int s = -1; s <= 1; s += 2) b.q(we, s * .1f, .16f, .135f, .08f, .09f, .02f).q(0x101010, s * .09f, .16f, .147f, .04f, .05f, .01f).q(0xf4c850, s * .142f, .08f, .02f, .012f, .12f, .12f);
        kopf[PINGUIN] = fertig(b); fluegel = fertig(b.q(sw, 0, -.2f, 0, .055f, .42f, .19f).q(sw, 0, -.42f, -.01f, .05f, .08f, .13f));
    }
    private static ModelInstance fertig(Bau b) { return new ModelInstance(b.modell(Bau.matt())); }

    private final com.badlogic.gdx.math.Matrix4 grund = new com.badlogic.gdx.math.Matrix4(), ast = new com.badlogic.gdx.math.Matrix4(); private RenderContext rc; private ModelBatch rs;
    private void teil(ModelInstance m) { m.transform.set(ast); if (rs != null) rs.render(m); else rc.draw(m, v, 4); }
    /** Jedes Tier aus Rumpf, Kopf, Schwanz und vier Beinen mit Knie. Der Rumpf wippt im Schritt mit. */
    private void zeichnen(Tier t, RenderContext ctx, ModelBatch schatten) {
        float x = ort.x + t.x, z = ort.z + t.z, y = ort.y + .1f, takt = t.schritt, zeit = w.time * .9f + t.gross * 40 + t.art; int a = t.art; rc = ctx; rs = schatten; v.set(x, y + 1, z);
        boolean nass = a == PINGUIN && imTeich(t.x, t.z, -.2f); if (schatten == null) { float geh = Math.min(1, Math.abs(takt - t.vorSchritt) * 30); t.vorSchritt = takt; t.geh += (geh - t.geh) * .15f; }
        grund.setToTranslation(x, y - (nass ? .22f : 0) + Math.abs(MathUtils.sin(takt)) * .03f * t.geh, z).rotateRad(Vector3.Y, t.yaw).scale(t.gross, t.gross, t.gross);
        if (a == PINGUIN) grund.rotate(Vector3.Z, nass ? 0 : 9 * MathUtils.sin(takt));
        ast.set(grund); teil(leib[a]);
        float[] k = KOPF[a]; float schau = 16 * MathUtils.sin(zeit * .5f) * (1 - t.geh * .7f), nick = 3 * MathUtils.sin(takt * 2) * t.geh + (a == GIRAFFE ? 7 * MathUtils.sin(zeit * .33f) + 5 : 4 * MathUtils.sin(zeit * .4f));
        ast.set(grund).translate(k[0], k[1], k[2]).rotate(Vector3.Y, schau).rotate(Vector3.X, nick); teil(kopf[a]);
        if (a == ELEFANT) {
            for (int s = -1; s <= 1; s += 2) { ast.set(grund).translate(k[0], k[1], k[2]).rotate(Vector3.Y, schau).rotate(Vector3.X, nick).translate(s * .5f, .2f, .3f).rotate(Vector3.Y, s > 0 ? 0 : 180).rotate(Vector3.Y, s * (24 + 14 * MathUtils.sin(zeit * 1.7f))); teil(ohr); }
            ast.set(grund).translate(k[0], k[1], k[2]).rotate(Vector3.Y, schau).rotate(Vector3.X, nick).translate(0, -.18f, .92f); for (int i = 0; i < 5; i++) { ast.rotate(Vector3.X, -7 + 9 * MathUtils.sin(zeit * 1.1f - i * .6f)).rotate(Vector3.Z, 6 * MathUtils.sin(zeit * .7f - i * .5f)); teil(ruessel); ast.translate(0, -.4f, 0).scale(.88f, .92f, .88f); }
        }
        if (a == PINGUIN) { for (int s = -1; s <= 1; s += 2) { ast.set(grund).translate(s * .21f, .66f, 0).rotate(Vector3.Z, s * (nass ? 50 + 20 * MathUtils.sin(zeit * 9) : 12 + 14 * t.geh + 10 * Math.max(0, MathUtils.sin(zeit * 2.3f)))); teil(fluegel); } return; }
        float[] q = SCHWANZ[a]; ast.set(grund).translate(q[0], q[1], q[2]).rotate(Vector3.Y, a == LOEWE ? 26 * MathUtils.sin(zeit * 1.6f) : 0).rotate(Vector3.Z, a == LOEWE ? 0 : 18 * MathUtils.sin(zeit * 1.9f)).rotate(Vector3.X, a == LOEWE ? -14 : 9); teil(schwanz[a]);
        for (int i = 0; i < 4; i++) {
            float p = takt + (i == 0 || i == 3 ? 0 : MathUtils.PI), heb = Math.max(0, MathUtils.cos(p)) * t.geh;
            ast.set(grund).translate((i & 1) == 0 ? BEIN_X[a] : -BEIN_X[a], BEIN_Y[a], i < 2 ? BEIN_Z[a] : -BEIN_Z[a]).rotate(Vector3.X, -(a == LOEWE ? 28 : 18) * MathUtils.sin(p) * Math.max(.12f, t.geh)); teil(bein[a]);
            ast.translate(0, -KNIE[a], 0).rotate(Vector3.X, (a == LOEWE ? 48 : 30) * heb); teil(knie[a]);
        }
    }

    @Override public void render3d(GameWorld w, RenderContext ctx) {
        float d = da ? ctx.cam.position.dst2(ort) : 1e9f;
        if (d > 330 * 330) return;
        if (platz == null) bauen();
        platz.transform.setToTranslation(ort); ctx.draw(platz, ort, 40);
        teich.transform.setToTranslation(ort); ctx.draw(teich, ort, 40);
        if (d < 130 * 130) for (Tier t : tiere) zeichnen(t, ctx, null);
    }

    public void schatten(ModelBatch batch, Vector3 m, float r) {
        if (platz == null || Vector3.dst2(m.x, 0, m.z, ort.x, 0, ort.z) > r * r) return;
        batch.render(platz);
        for (Tier t : tiere) zeichnen(t, null, batch);
    }
}
