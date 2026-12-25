package ch.blockcity.world;

import ch.blockcity.GameWorld;
import ch.blockcity.Worlds;
import ch.blockcity.city.CityMap;
import ch.blockcity.minigames.Sites;
import ch.blockcity.missions.MarkerRenderer;
import ch.blockcity.missions.Mission;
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

/** Zwei Ausflugsziele: das Verkehrsmuseum mit acht grossen Stücken unter freiem Himmel und ein Irrgarten aus Hecken. */
public final class Ausstellung implements GameSystem {
    public static final String PREFS = "blockcity-ausstellung";
    private static final float HALB = 27.5f;
    /** Stücke im Museum: Platz um die Mitte. Die Reihenfolge ist auch die Nummer im Speicherstand. */
    private static final float[][] PLATZ = {{-12, -14}, {12.5f, -14}, {-12, 2}, {12, 2}, {-12, 16}, {12, 16}, {0, 5}, {0, 19}};
    private static final String[] STUECK = {"DAMPFLOK", "DOPPELDECKER", "ERSTES AUTO", "HOCHRAD", "TRAM", "TAUCHERGLOCKE", "MONDKAPSEL", "SEGELSCHIFF"};
    private static final String[] TEXT = {
            "Dampflok, 1902. Der Heizer schaufelt pro Stunde eine Tonne Kohle.",
            "Doppeldecker, 1916. Zwei Flügel, weil einer nicht genug getragen hätte.",
            "Motorwagen, 1888. 16 km/h, und trotzdem hatten alle Angst.",
            "Hochrad, 1878. Wer bremst, fliegt über den Lenker.",
            "Tram Nummer 3, 1931. Der Wagenführer musste im Stehen fahren.",
            "Taucherglocke, 1820. Unten offen, die Luft hält das Wasser draussen.",
            "Mondkapsel, 1969. Der Computer kann weniger als dein Handy.",
            "Handelsschiff, 1650, verkleinert. Nach Indien dauerte es acht Monate."};
    /** Irrgarten: so viele Felder pro Seite, Feldgrösse in Metern. */
    private static final int N = 11;
    private static final float F = 4.7f;

    private final GameWorld w;
    private final Vector3 museum = new Vector3(), garten = new Vector3(), v = new Vector3();
    private boolean hatMuseum, hatGarten;
    private ModelInstance museumBild, gartenBild, stern;
    /** Wände des Irrgartens: rechts[x][z] und oben[x][z] trennen Feld x,z vom nächsten. */
    private final boolean[][] rechts = new boolean[N][N], oben = new boolean[N][N];
    private int gesehen, bestMs;
    private float lauf = -1, uhr, ruhe;

    public static Ausstellung get(GameWorld w) { return w.system(Ausstellung.class); }

    /** Nur der Plan vom Irrgarten, für die Prüfung. */
    Ausstellung() { w = null; irrgarten(); }

    public Ausstellung(GameWorld w) {
        this.w = w;
        CityMap m = w.city;
        int px = CityMap.cellOf(m.playerSpawn.x), pz = CityMap.cellOf(m.playerSpawn.z);
        hatMuseum = platz(m, museum, new int[][]{{px - 40, pz - 20}, {px + 30, pz - 50}, {400, 420}, {500, 420}, {560, 500}, {600, 400}, {645, 610}, {173, 640}});
        if (hatMuseum) {
            m.pois.add(new CityMap.PointOfInterest("museum", "Verkehrsmuseum", museum.x, museum.z - HALB + 1));
            for (int s = -1; s <= 1; s += 2) fest(museum, s * 4.2f - .7f, -27.2f, s * 4.2f + .7f, -25.8f, 5);
            float[][] gross = {{2.2f, 6}, {2, 3.4f}, {1.3f, 2}, {.6f, 1.2f}, {1.7f, 6}, {1.7f, 1.7f}, {2.4f, 2.4f}, {2.2f, 5}};
            for (int i = 0; i < PLATZ.length; i++) fest(museum, PLATZ[i][0] - gross[i][0], PLATZ[i][1] - gross[i][1], PLATZ[i][0] + gross[i][0], PLATZ[i][1] + gross[i][1], 4);
        }
        hatGarten = platz(m, garten, new int[][]{{px + 20, pz + 60}, {px - 60, pz + 30}, {380, 520}, {520, 520}, {600, 400}, {450, 560}, {240, 620}, {828, 180}});
        irrgarten();
        if (hatGarten) {
            m.pois.add(new CityMap.PointOfInterest("park", "Irrgarten", garten.x, garten.z - HALB + .5f));
            hecken((x0, z0, x1, z1) -> fest(garten, x0, z0, x1, z1, 2.7f));
        }
        if (System.getenv("BLOCKCITY_SCENARIO") != null) System.out.println("[AUSSTELLUNG] museum " + hatMuseum + " " + museum + " irrgarten " + hatGarten + " " + garten);
        Preferences p = prefs();
        if (p != null) { gesehen = p.getInteger("gesehen", 0); bestMs = p.getInteger("irrgarten", 0); }
    }
    public Vector3 museum() { return hatMuseum ? museum : null; }
    public Vector3 garten() { return hatGarten ? garten : null; }
    private static Preferences prefs() { try { return Gdx.app != null ? Gdx.app.getPreferences(Worlds.prefs(PREFS)) : null; } catch (Throwable t) { return null; } }

    /** Sucht einen flachen freien Platz von 7 mal 7 Feldern an einer Strasse und reserviert ihn. */
    private boolean platz(CityMap m, Vector3 aus, int[][] orte) {
        float[] o = new float[2];
        for (int[] g : orte) {
            if (!Sites.find(m, CityMap.cellCenter(g[0]), CityMap.cellCenter(g[1]), 7, 7, 1, 130, -1, o)) continue;
            float tief = 1e9f, hoch = -1e9f;
            for (int i = -3; i <= 3; i++) for (int j = -3; j <= 3; j++) { float h = w.groundHeight(o[0] + i * 9, o[1] + j * 9, 0); tief = Math.min(tief, h); hoch = Math.max(hoch, h); }
            if (hoch - tief > .5f) continue;
            Sites.belegen(m, o, 7, 7, false);
            aus.set(o[0], 0, o[1]); aus.y = Sites.ground(w, aus.x, aus.z) - .06f;
            return true;
        }
        return false;
    }
    private void fest(Vector3 um, float x0, float z0, float x1, float z1, float h) { w.city.fest(um.x + x0, um.y, um.z + z0, um.x + x1, um.y + h, um.z + z1); }

    // ---------------------------------------------------------------- Irrgarten

    /** Gänge mit Tiefensuche und festem Startwert, darum hat jeder den gleichen Irrgarten. */
    private void irrgarten() {
        for (boolean[] a : rechts) java.util.Arrays.fill(a, true);
        for (boolean[] a : oben) java.util.Arrays.fill(a, true);
        boolean[][] da = new boolean[N][N];
        java.util.Random r = new java.util.Random(4711);
        int[] weg = new int[N * N]; int n = 0, x = N / 2, z = N / 2;
        da[x][z] = true; weg[n++] = x * N + z;
        while (n > 0) {
            x = weg[n - 1] / N; z = weg[n - 1] % N;
            int start = r.nextInt(4); boolean weiter = false;
            for (int k = 0; k < 4 && !weiter; k++) {
                int d = (start + k) % 4, nx = x + (d == 0 ? 1 : d == 1 ? -1 : 0), nz = z + (d == 2 ? 1 : d == 3 ? -1 : 0);
                if (nx < 0 || nz < 0 || nx >= N || nz >= N || da[nx][nz]) continue;
                if (d == 0) rechts[x][z] = false; else if (d == 1) rechts[nx][z] = false; else if (d == 2) oben[x][z] = false; else oben[x][nz] = false;
                da[nx][nz] = true; weg[n++] = nx * N + nz; weiter = true;
            }
            if (!weiter) n--;
        }
        for (int i = 0; i < 9; i++) { int a = 1 + r.nextInt(N - 2), b = 1 + r.nextInt(N - 2); if (Math.abs(a - N / 2) + Math.abs(b - N / 2) > 2) rechts[a][b] = false; } // ein paar Rundwege
    }
    private interface Wand { void setze(float x0, float z0, float x1, float z1); }
    private void hecken(Wand wand) {
        float a = -N * F / 2, d = .45f;
        for (int i = 0; i < N; i++) { // Aussenwand, Eingang in der Mitte vorn
            float p = a + i * F;
            if (i != N / 2) wand.setze(p - d, a - d, p + F + d, a + d);
            wand.setze(p - d, -a - d, p + F + d, -a + d); wand.setze(a - d, p - d, a + d, p + F + d); wand.setze(-a - d, p - d, -a + d, p + F + d);
        }
        for (int x = 0; x < N; x++) for (int z = 0; z < N; z++) {
            float x1 = a + (x + 1) * F, z1 = a + (z + 1) * F;
            if (x + 1 < N && rechts[x][z]) wand.setze(x1 - d, z1 - F - d, x1 + d, z1 + d);
            if (z + 1 < N && oben[x][z]) wand.setze(x1 - F - d, z1 - d, x1 + d, z1 + d);
        }
    }
    /** Kommt man vom Eingang in die Mitte? Für die Prüfung. */
    public boolean loesbar() {
        boolean[][] da = new boolean[N][N]; int[] q = new int[N * N]; int n = 0, i = 0;
        q[n++] = N / 2 * N; da[N / 2][0] = true;
        while (i < n) {
            int x = q[i] / N, z = q[i++] % N;
            if (x == N / 2 && z == N / 2) return true;
            if (x + 1 < N && !rechts[x][z] && !da[x + 1][z]) { da[x + 1][z] = true; q[n++] = (x + 1) * N + z; }
            if (x > 0 && !rechts[x - 1][z] && !da[x - 1][z]) { da[x - 1][z] = true; q[n++] = (x - 1) * N + z; }
            if (z + 1 < N && !oben[x][z] && !da[x][z + 1]) { da[x][z + 1] = true; q[n++] = x * N + z + 1; }
            if (z > 0 && !oben[x][z - 1] && !da[x][z - 1]) { da[x][z - 1] = true; q[n++] = x * N + z - 1; }
        }
        return false;
    }

    // ---------------------------------------------------------------- Ablauf

    @Override public void update(GameWorld w, float dt) {
        uhr += dt; if (ruhe > 0) ruhe -= dt;
        Vector3 p = w.player.pos;
        if (w.player.dead || w.player.vehicle != null || w.wantedLevel > 0) { lauf = -1; return; }
        if (hatMuseum && Math.abs(p.x - museum.x) < 30 && Math.abs(p.z - museum.z) < 30 && Math.abs(p.y - museum.y) < 2) schauen(p.x - museum.x, p.z - museum.z);
        if (hatGarten && Math.abs(p.x - garten.x) < 40 && Math.abs(p.z - garten.z) < 40) laufen(p.x - garten.x, p.z - garten.z, p.y - garten.y, dt); else lauf = -1;
    }

    private void schauen(float x, float z) {
        int best = -1; float bd = 7.4f * 7.4f;
        for (int i = 0; i < PLATZ.length; i++) { float d = Vector3.dst2(x, 0, z, PLATZ[i][0], 0, PLATZ[i][1]); if (d < bd) { bd = d; best = i; } }
        if (best < 0 || ruhe > 0) return;
        w.player.claimAction(STUECK[best]);
        if (!w.controls.actionPressed) return;
        w.controls.actionPressed = false; ruhe = 1;
        int alt = gesehen; gesehen |= 1 << best;
        w.toast(TEXT[best], 5.5f);
        ch.blockcity.audio.AudioSystem.play(w, "click", .8f);
        if (gesehen == alt) return;
        w.addMoney(150, null);
        if (gesehen == (1 << PLATZ.length) - 1) { w.addMoney(3000, null); w.toast("Alles gesehen! Das Museum schenkt dir CHF 3000", 6, new Color(.5f, 1, .5f, 1)); }
        Preferences q = prefs(); if (q != null) { q.putInteger("gesehen", gesehen); q.flush(); }
    }

    private void laufen(float x, float z, float y, float dt) {
        boolean drin = Math.abs(x) < N * F / 2 && Math.abs(z) < N * F / 2 && y < 2;
        if (lauf < 0) { if (drin && z < -N * F / 2 + F && ruhe <= 0) { lauf = 0; w.toast("Irrgarten: Finde den Stern in der Mitte!" + (bestMs > 0 ? " Bestzeit " + Mission.fmtTime(bestMs / 1000f) : ""), 3.5f); } return; }
        lauf += dt;
        if (!drin) { if (y > 2 || Math.abs(x) > HALB + 3 || Math.abs(z) > HALB + 3) lauf = -1; return; } // über die Hecke gilt nicht
        if (Math.abs(x) > 1.5f || Math.abs(z) > 1.5f) return;
        int ms = Math.round(lauf * 1000); boolean neu = bestMs == 0 || ms < bestMs, erst = bestMs == 0;
        lauf = -1; ruhe = 25;
        int geld = erst ? 800 : neu ? 400 : 100;
        w.addMoney(geld, null);
        w.toast((neu && !erst ? "Neue Bestzeit! " : "Geschafft! ") + Mission.fmtTime(ms / 1000f) + ", +CHF " + geld + ". Und jetzt wieder hinaus ...", 5, new Color(1, .85f, .3f, 1));
        ch.blockcity.audio.AudioSystem.play("mission", .8f, 1);
        if (neu) { bestMs = ms; Preferences q = prefs(); if (q != null) { q.putInteger("irrgarten", ms); q.flush(); } }
    }

    // ---------------------------------------------------------------- Bilder

    private static void rad(Bau b, int rgb, float x, float y, float z, float r, float dick) {
        // Rad quer zur Fahrtrichtung aus kurzen Klötzen
        for (int i = 0; i < 12; i++) { float a = i * MathUtils.PI2 / 12; b.q(rgb, x, y + MathUtils.sin(a) * r, z + MathUtils.cos(a) * r, dick, r * .34f, r * .34f); }
        b.q(rgb, x, y, z, dick * .7f, r * 1.8f, r * .12f).q(rgb, x, y, z, dick * .7f, r * .12f, r * 1.8f).q(Bau.heller(rgb, 1.4f), x, y, z, dick * 1.2f, r * .3f, r * .3f);
    }
    private void museumBauen() {
        Bau b = new Bau();
        b.q(0xb8b4a8, 0, .03f, 0, 55, .06f, 55).q(0xcac6ba, 0, .07f, 0, 7, .04f, 54);
        for (int i = -3; i <= 3; i++) b.q(0xa29e92, 0, .075f, i * 7.4f, 54, .04f, .16f).q(0xa29e92, i * 7.4f, .075f, 0, .16f, .04f, 54);
        // Tor und niedrige Mauer
        for (int s = -1; s <= 1; s += 2) b.q(0x8a3a30, s * 4.2f, 2.5f, -26.5f, 1.4f, 5, 1.4f).q(0x8a3a30, s * 16, .45f, -26.8f, 22, .9f, .5f).q(0x8a3a30, s * 27, .45f, 0, .5f, .9f, 54);
        b.q(0x8a3a30, 0, .45f, 27, 54, .9f, .5f).q(0x30343c, 0, 4.7f, -26.5f, 9.8f, 1.3f, .6f);
        for (int i = 0; i < 6; i++) b.q(new int[]{0xf0c030, 0xe0e4e8}[i % 2], -3.4f + i * 1.36f, 4.7f, -26.85f, .8f, .7f, .14f);
        for (float[] p : PLATZ) b.q(0x5a5e66, p[0] - Math.signum(p[0]) * 4.4f + (p[0] == 0 ? 3.4f : 0), .6f, p[1] - (p[0] == 0 ? 3.4f : 0), .12f, 1.2f, .12f).q(0xf4f0e0, p[0] - Math.signum(p[0]) * 4.4f + (p[0] == 0 ? 3.4f : 0), 1.25f, p[1] - (p[0] == 0 ? 3.4f : 0), .9f, .55f, .9f);
        // Fahnen, Laternen, Bänke und Blumentröge füllen den Rand
        for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 4; i++) {
            float z = -19 + i * 13; int f = new int[]{0xd02a2a, 0x2a68b0, 0xf0c030, 0x2f8a4c}[i];
            b.rohr(0xc8ccd0, s * 24, 0, z, .1f, 6.4f, .06f, 7).q(f, s * 24 - s * .75f, 5.6f, z, 1.4f, 1.3f, .06f).q(0xffffff, s * 24 - s * .75f, 5.6f, z, .8f, .24f, .08f).q(0xffffff, s * 24 - s * .75f, 5.6f, z, .24f, .8f, .08f);
            float q = z + 6.5f;
            b.q(0x8a5a30, s * 23.6f, .5f, q, .5f, .1f, 2).q(0x8a5a30, s * 23.9f, .85f, q, .08f, .45f, 2).q(0x404448, s * 23.6f, .25f, q, .4f, .5f, .12f);
            b.q(0x7a7268, s * 5.2f, .35f, z + 6, 1.1f, .7f, 1.1f).q(0x4c9a40, s * 5.2f, .85f, z + 6, .95f, .45f, .95f);
            for (int k = 0; k < 4; k++) b.q(f, s * 5.2f - .28f + k % 2 * .56f, 1.12f, z + 5.72f + k / 2 * .56f, .24f, .16f, .24f);
        }
        for (float[] p : PLATZ) if (p[0] != 0) b.q(0x6a3a34, p[0], .09f, p[1], 8.6f, .1f, 13).q(0x7c4840, p[0], .11f, p[1], 8, .1f, 12.4f);
        // Dampflok auf Schienen
        b.ort(PLATZ[0][0], .08f, PLATZ[0][1], 0);
        for (int i = 0; i < 12; i++) b.q(0x5a4030, 0, .06f, -6 + i * 1.1f, 3, .12f, .35f);
        for (int s = -1; s <= 1; s += 2) { b.q(0x8a8e94, s * .85f, .2f, 0, .12f, .16f, 13); for (int i = 0; i < 3; i++) rad(b, 0xa82820, s * .98f, .95f, -1.8f + i * 1.7f, .62f, .18f); rad(b, 0xa82820, s * .98f, .62f, 4, .36f, .16f); b.q(0xc0c4c8, s * 1.12f, .95f, -.1f, .1f, .14f, 3.8f); }
        for (int i = 0; i < 10; i++) { float a = i * MathUtils.PI2 / 10; b.q(0x1c2024, MathUtils.sin(a) * .62f, 2 + MathUtils.cos(a) * .62f, 1.6f, .62f, .62f, 6); }
        b.q(0x2a3a30, 0, 1.2f, 0, 2.1f, .3f, 10).q(0x2a3a30, 0, 2.5f, -2.9f, 2.4f, 2.6f, 2.3f).q(0x1c2024, 0, 3.9f, -2.9f, 2.8f, .16f, 2.9f).q(0xb8e0f0, 0, 3.1f, -2.9f, 2.45f, .7f, 1).rohr(0x1c2024, 0, 2.6f, 3.7f, .28f, 4, .42f, 10).rohr(0xd8b040, 0, 2.6f, 1.6f, .42f, 3.4f, .36f, 10).q(0xffe8a0, 0, 2.7f, 4.7f, .4f, .4f, .2f).q(0x2a3a30, 0, 1.9f, -5, 2.2f, 1.3f, 1.6f).q(0x181818, 0, 2.6f, -5, 1.9f, .3f, 1.3f).q(0xa82820, 0, .75f, 5.1f, 2.4f, .5f, .3f);
        // Doppeldecker
        b.ort(PLATZ[1][0], .08f, PLATZ[1][1], 25);
        b.q(0xc83028, 0, 1.75f, -.4f, .9f, .95f, 5.6f).q(0xc83028, 0, 1.5f, 0, 9, .14f, 1.5f).q(0xd84038, 0, 3.2f, .3f, 9.6f, .14f, 1.5f).q(0x303438, 0, 1.8f, 2.6f, 1, 1, .7f).q(0x8a5a30, 0, 1.8f, 3.05f, .26f, 2.7f, .1f).q(0xc83028, 0, 2.5f, -3, .12f, 1.3f, .9f).q(0xc83028, 0, 1.95f, -3, 2.9f, .1f, .9f).q(0x5a3820, 0, 2.3f, -.6f, .6f, .3f, .8f);
        for (int s = -1; s <= 1; s += 2) { rad(b, 0x202428, s * .85f, .45f, 1.2f, .38f, .14f); b.q(0x8a5a30, s * .7f, .9f, 1.2f, .1f, .9f, .1f); for (int i = 0; i < 2; i++) b.q(0x8a5a30, s * (2 + i * 2), 2.35f, .5f, .09f, 1.7f, .09f).q(0x8a5a30, s * (2 + i * 2), 2.35f, -.3f, .09f, 1.7f, .09f); b.q(0xf4f4f0, s * 3.4f, 3.29f, .3f, 1.3f, .05f, 1.3f).q(0xc83028, s * 3.4f, 3.32f, .3f, .8f, .05f, .3f).q(0xc83028, s * 3.4f, 3.32f, .3f, .3f, .05f, .8f); }
        // Erstes Auto mit drei Rädern
        b.ort(PLATZ[2][0], .08f, PLATZ[2][1], 90);
        for (int s = -1; s <= 1; s += 2) rad(b, 0x2a2018, s * .95f, .85f, -.8f, .75f, .08f);
        rad(b, 0x2a2018, 0, .6f, 1.4f, .5f, .08f);
        b.q(0x3a2a1c, 0, .8f, .1f, .9f, .12f, 2.6f).q(0x6a1c1c, 0, 1.25f, -.3f, 1.3f, .3f, .7f).q(0x6a1c1c, 0, 1.6f, -.62f, 1.3f, .6f, .14f).q(0x50545a, 0, .95f, -1.2f, .9f, .4f, .7f).q(0xd8b040, 0, 1.4f, .7f, .06f, 1.1f, .06f).q(0xd8b040, 0, 1.95f, .6f, .5f, .06f, .06f);
        // Hochrad
        b.ort(PLATZ[3][0], .08f, PLATZ[3][1], 90);
        rad(b, 0x202428, 0, 1.05f, .4f, .95f, .05f); rad(b, 0x202428, 0, .32f, -1, .25f, .05f);
        b.q(0x303840, 0, 1.6f, -.45f, .06f, .06f, 1.3f).q(0x303840, 0, 1, -.98f, .06f, 1.2f, .06f).q(0x6a3a1c, 0, 2.15f, .15f, .3f, .1f, .5f).q(0x303840, 0, 2.3f, .55f, .8f, .05f, .05f).q(0x5a5e66, .4f, .4f, .2f, .06f, .9f, .06f).q(0x5a5e66, -.4f, .4f, .2f, .06f, .9f, .06f);
        // Tram
        b.ort(PLATZ[4][0], .08f, PLATZ[4][1], 0);
        for (int s = -1; s <= 1; s += 2) { b.q(0x8a8e94, s * .75f, .06f, 0, .12f, .1f, 13); for (int i = 0; i < 2; i++) rad(b, 0x303438, s * .85f, .45f, -2.6f + i * 5.2f, .36f, .16f); }
        b.q(0x2a68b0, 0, 1.2f, 0, 2.3f, 1.1f, 10).q(0xf4f0e0, 0, 2.05f, 0, 2.3f, .6f, 10).q(0xb8e0f0, 0, 2.6f, 0, 2.34f, .8f, 9.2f).q(0xf4f0e0, 0, 3.2f, 0, 2.5f, .3f, 10.4f).q(0x404448, 0, 3.6f, 0, .8f, .4f, 1.6f).q(0x404448, 0, 4.1f, .6f, 1.3f, .08f, .08f).q(0xfff0b0, 0, 1.4f, 5.05f, .4f, .4f, .1f).q(0xffffff, 0, 3.2f, 5.25f, .8f, .5f, .06f).q(0xc02a1c, 0, 3.2f, 5.29f, .16f, .36f, .04f);
        for (int i = -4; i <= 4; i++) b.q(0xf4f0e0, 0, 2.6f, i * 1.15f, 2.38f, .85f, .12f);
        // Taucherglocke am Galgen
        b.ort(PLATZ[5][0], .08f, PLATZ[5][1], 0);
        b.rohr(0xb87830, 0, .9f, 0, 1.25f, 2.7f, .95f, 14).rohr(0xa86820, 0, 2.7f, 0, .95f, 3.1f, .35f, 14).rohr(0x8a5a20, 0, .75f, 0, 1.35f, .95f, 1.35f, 14).q(0x404448, 0, 3.6f, 0, .1f, 1.1f, .1f);
        for (int i = 0; i < 4; i++) { float a = i * MathUtils.HALF_PI + .7f; b.q(0x80c8e8, MathUtils.sin(a) * 1.08f, 1.9f, MathUtils.cos(a) * 1.08f, .4f, .4f, .4f); }
        for (int s = -1; s <= 1; s += 2) b.q(0x6a4a30, s * 1.6f, 2.1f, 0, .2f, 4.2f, .2f); b.q(0x6a4a30, 0, 4.2f, 0, 3.6f, .2f, .25f);
        // Mondkapsel auf einem Sockel
        b.ort(PLATZ[6][0], .08f, PLATZ[6][1], 0);
        b.rohr(0x8a8e96, 0, 0, 0, 2.6f, .5f, 2.4f, 18).rohr(0x5a4a3a, 0, .6f, 0, 1.9f, .95f, 2, 18).rohr(0xc8ccd4, 0, .95f, 0, 2, 3.2f, .7f, 18).rohr(0xe0a030, 0, 3.2f, 0, .7f, 3.6f, .4f, 12);
        for (int i = 0; i < 3; i++) { float a = i * 2.1f; b.q(0x203040, MathUtils.sin(a) * 1.36f, 2.1f, MathUtils.cos(a) * 1.36f, .5f, .5f, .5f); }
        // Segelschiff
        b.ort(PLATZ[7][0], .08f, PLATZ[7][1], 90);
        b.q(0x5a3a22, 0, .5f, 0, .5f, .9f, 7).q(0x7a4a2a, 0, 1.25f, 0, 2.2f, .8f, 7.4f).q(0x7a4a2a, 0, 1.3f, 4.1f, 1.2f, .7f, 1).q(0x8a5a34, 0, 1.75f, 0, 2.4f, .16f, 7.8f).q(0x7a4a2a, 0, 2.2f, -3, 2.2f, .9f, 1.6f).q(0xd8b040, 0, 2.2f, -3.85f, 1.6f, .4f, .1f).q(0x5a3a22, 0, 2.2f, 5, .16f, .16f, 1.8f);
        for (int i = 0; i < 3; i++) { float z = -2.4f + i * 2.4f, h = i == 1 ? 6.2f : 5.2f; b.rohr(0x5a3a22, 0, 1.8f, z, .12f, h, .07f, 7); for (int k = 0; k < 2; k++) b.q(0xf4eed8, 0, h - .9f - k * 1.55f, z + .16f, 2.4f + k * .7f, 1.25f, .08f).q(0x5a3a22, 0, h - .22f - k * 1.55f, z, 2.8f + k * .7f, .08f, .08f); b.q(0xc02a1c, 0, h + .15f, z - .35f, .04f, .3f, .7f); }
        b.ort();
        museumBild = Glanz.draussen(new ModelInstance(b.modell(Bau.matt())));
    }
    private void gartenBauen() {
        Bau b = new Bau();
        java.util.Random r = new java.util.Random(9);
        b.q(0x74a858, 0, .03f, 0, 55, .06f, 55).q(0xdccfa8, 0, .06f, 0, N * F, .05f, N * F).q(0xdccfa8, 0, .06f, -26.5f, 4, .05f, 3);
        hecken((x0, z0, x1, z1) -> {
            int f = new int[]{0x2f7a34, 0x34823a, 0x2a7030}[r.nextInt(3)];
            float mx = (x0 + x1) / 2, mz = (z0 + z1) / 2;
            b.q(f, mx, 1.3f, mz, x1 - x0, 2.6f, z1 - z0).q(Bau.heller(f, 1.18f), mx, 2.66f, mz, x1 - x0 - .2f, .14f, z1 - z0 - .2f);
            if (r.nextInt(4) == 0) for (int i = 0; i < 3; i++) b.q(r.nextBoolean() ? 0xf0b0c8 : 0xffffff, MathUtils.lerp(x0, x1, r.nextFloat()), .8f + r.nextFloat() * 1.6f, MathUtils.lerp(z0, z1, r.nextFloat()), x1 - x0 < z1 - z0 ? 1 : .2f, .2f, x1 - x0 < z1 - z0 ? .2f : 1);
        });
        // Rosenbogen am Eingang und Pavillon in der Mitte
        for (int s = -1; s <= 1; s += 2) b.q(0xf0ece0, s * 2, 1.6f, -26.2f, .25f, 3.2f, .25f);
        b.q(0xf0ece0, 0, 3.2f, -26.2f, 4.4f, .25f, .4f);
        for (int i = 0; i < 14; i++) b.q(i % 3 == 0 ? 0xe84868 : 0x4c9a40, -2.1f + i * .32f, 3.35f + (i % 2) * .15f, -26.2f, .34f, .34f, .5f);
        b.rohr(0xb8b4a8, 0, .05f, 0, 1.7f, .16f, 1.7f, 16).rohr(0xe8e4d8, 0, .1f, 0, .5f, .9f, .4f, 10);
        gartenBild = Glanz.draussen(new ModelInstance(b.modell(Bau.matt())));
        for (int i = 0; i < 5; i++) { float a = i * MathUtils.PI2 / 5, c = a + MathUtils.PI2 / 10, d = a - MathUtils.PI2 / 10; for (int s = -1; s <= 1; s += 2) { float t = s * .12f; if (s > 0) b.farbe(0xffd030).viereck(0, 0, t, MathUtils.sin(d) * .3f, MathUtils.cos(d) * .3f, t, MathUtils.sin(a) * .75f, MathUtils.cos(a) * .75f, 0, MathUtils.sin(c) * .3f, MathUtils.cos(c) * .3f, t); else b.farbe(0xf0b818).viereck(MathUtils.sin(c) * .3f, MathUtils.cos(c) * .3f, t, MathUtils.sin(a) * .75f, MathUtils.cos(a) * .75f, 0, MathUtils.sin(d) * .3f, MathUtils.cos(d) * .3f, t, 0, 0, t); } }
        stern = new ModelInstance(b.modell(Bau.leuchten(.5f, .4f, .1f)));
    }

    public void schatten(ModelBatch batch, Vector3 m, float r) {
        if (museumBild != null && Vector3.dst2(m.x, 0, m.z, museum.x, 0, museum.z) < (r + 30) * (r + 30)) { museumBild.transform.setToTranslation(museum); batch.render(museumBild); }
        if (gartenBild != null && Vector3.dst2(m.x, 0, m.z, garten.x, 0, garten.z) < (r + 30) * (r + 30)) { gartenBild.transform.setToTranslation(garten); batch.render(gartenBild); }
    }
    @Override public void render3d(GameWorld w, RenderContext ctx) {
        Vector3 k = ctx.cam.position;
        if (hatMuseum && Vector3.dst2(museum.x, 0, museum.z, k.x, 0, k.z) < 340 * 340) {
            if (museumBild == null) museumBauen();
            museumBild.transform.setToTranslation(museum); ctx.draw(museumBild, museum, 40);
            if (Vector3.dst2(museum.x, 0, museum.z, k.x, 0, k.z) < 70 * 70) for (int i = 0; i < PLATZ.length; i++) if ((gesehen & 1 << i) == 0) {
                float x = museum.x + PLATZ[i][0] - Math.signum(PLATZ[i][0]) * 5.4f + (PLATZ[i][0] == 0 ? 4.6f : 0), z = museum.z + PLATZ[i][1] - (PLATZ[i][0] == 0 ? 3 : 0);
                MarkerRenderer.get().groundRing(ctx, x, museum.y + .12f, z, .9f, Color.GOLD);
            }
        }
        if (hatGarten && Vector3.dst2(garten.x, 0, garten.z, k.x, 0, k.z) < 340 * 340) {
            if (gartenBild == null) gartenBauen();
            gartenBild.transform.setToTranslation(garten); ctx.draw(gartenBild, garten, 40);
            v.set(garten.x, garten.y + 1.9f + .12f * MathUtils.sin(uhr * 2), garten.z);
            stern.transform.setToTranslation(v).rotateRad(Vector3.Y, uhr * 1.4f); ctx.draw(stern, v, 1);
        }
    }
}
