package ch.blockcity.minigames;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.render.RenderContext;
import ch.blockcity.weltraum.Bau;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.Vector3;

/** Freizeitspiele: Minigolfanlagen und Angelplätze auf der Karte, dazu Billard, Darts und Boxen in den Lokalen. */
public final class Freizeit {
    public static int billardSiege, dartSiege, dartRunden, boxStufe, golfRekord, fische, arten;
    public static float fischRekord;
    static float golfX, golfZ, golfUhr, angelX, angelZ, angelDx, angelDz;

    final Minigames mg;
    final GameWorld w;
    final Billard billard;
    final Darts darts;
    final Boxen boxen;
    final Minigolf minigolf;
    final Angeln angeln;
    /** Anlagen: Mitte. Angelplätze: Standort und Richtung zum Wasser. */
    final float[][] golf = new float[5][2], ufer = new float[14][4];
    int nGolf, nUfer;
    private Model anlage;
    private ModelInstance bild, fluegel, schieber, platz;
    private final Vector3 v = new Vector3();

    Freizeit(Minigames mg) {
        this.mg = mg; w = mg.w;
        billard = new Billard(mg); darts = new Darts(mg); boxen = new Boxen(mg); minigolf = new Minigolf(mg); angeln = new Angeln(mg);
        CityMap c = w.city;
        float[] o = new float[2];
        for (int[] p : new int[][]{{CityMap.cellOf(c.playerSpawn.x) + 12, CityMap.cellOf(c.playerSpawn.z)}, {640, 660}, {170, 600}, {825, 175}, {600, 400}}) {
            if (!Sites.find(c, CityMap.cellCenter(p[0]), CityMap.cellCenter(p[1]), 3, 3, 1, 110, -1, o)) continue;
            boolean nah = false;
            for (int i = 0; i < nGolf; i++) nah |= Vector3.dst(o[0], 0, o[1], golf[i][0], 0, golf[i][1]) < 500;
            if (nah) continue;
            Sites.belegen(c, o, 3, 3, false);
            golf[nGolf][0] = o[0]; golf[nGolf++][1] = o[1];
            c.pois.add(new CityMap.PointOfInterest("minigolf", "Minigolf", o[0], o[1] - 11));
            float y = Sites.ground(w, o[0], o[1]) - .06f;
            for (int s = -1; s <= 1; s += 2) { c.fest(o[0] + s * .765f - 7 - .49f, y, o[1] - 10.4f + 4.2f, o[0] + s * .765f - 7 + .49f, y + 2, o[1] - 10.4f + 5); c.fest(o[0] + s * 1.6f - .13f, y, o[1] - 11.85f, o[0] + s * 1.6f + .13f, y + 2.6f, o[1] - 11.35f); }
        }
        for (int[] p : new int[][]{{448, 470}, {380, 440}, {500, 420}, {637, 135}, {600, 397}, {443, 555}, {645, 594}, {173, 633}, {828, 165}, {836, 500}, {450, 830}, {800, 812}, {700, 150}, {200, 690}}) uferSuchen(c, p[0], p[1]);
        if (System.getenv("BLOCKCITY_SCENARIO") != null) System.out.println("[FREIZEIT] minigolf " + nGolf + ", angelplaetze " + nUfer);
    }

    /** Nächste Landzelle am offenen Wasser, die flach liegt und nicht zu nahe bei einem anderen Angelplatz ist. */
    private void uferSuchen(CityMap c, int cx, int cz) {
        for (int r = 0; r < 90; r++) for (int j = -r; j <= r; j++) for (int i = -r; i <= r; i += Math.abs(j) == r ? 1 : Math.max(1, 2 * r)) {
            int x = cx + i, z = cz + j; byte t = c.tile(x, z);
            if (t != CityMap.GRASS && t != CityMap.BEACH && t != CityMap.PARK && t != CityMap.PLAZA && t != CityMap.BADESTRAND) continue;
            for (int k = 0; k < 4; k++) {
                int dx = k == 0 ? 1 : k == 1 ? -1 : 0, dz = k == 2 ? 1 : k == 3 ? -1 : 0;
                boolean gut = true;
                for (int q = 1; q <= 4 && gut; q++) gut = c.tile(x + dx * q, z + dz * q) == CityMap.WATER && (q > 3 || c.tile(x + dx * q + dz, z + dz * q + dx) == CityMap.WATER && c.tile(x + dx * q - dz, z + dz * q - dx) == CityMap.WATER);
                if (!gut || c.tile(x + dz, z + dx) == CityMap.WATER || c.tile(x - dz, z - dx) == CityMap.WATER || c.tile(x - dx, z - dz) == CityMap.WATER) continue;
                float px = CityMap.cellCenter(x) + dx * 2.6f, pz = CityMap.cellCenter(z) + dz * 2.6f, y = w.groundHeight(px, pz, 0);
                if (y < -.45f || y > 1.2f) continue;
                for (int u = 0; u < nUfer; u++) if (Vector3.dst(px, 0, pz, ufer[u][0], 0, ufer[u][1]) < 320) return;
                float[] p = ufer[nUfer++];
                p[0] = px; p[1] = pz; p[2] = dx; p[3] = dz;
                c.pois.add(new CityMap.PointOfInterest("angeln", "Angelplatz", px, pz));
                return;
            }
        }
    }

    static void laden(Preferences p) {
        billardSiege = p.getInteger("billard", 0); dartSiege = p.getInteger("darts", 0); dartRunden = p.getInteger("dartrunden", 0); boxStufe = p.getInteger("boxen", 0);
        golfRekord = p.getInteger("minigolf", 0); fische = p.getInteger("fische", 0); arten = p.getInteger("fischarten", 0); fischRekord = p.getFloat("fischkg", 0);
    }
    static void sichern(Preferences p) {
        p.putInteger("billard", billardSiege); p.putInteger("darts", dartSiege); p.putInteger("dartrunden", dartRunden); p.putInteger("boxen", boxStufe);
        p.putInteger("minigolf", golfRekord); p.putInteger("fische", fische); p.putInteger("fischarten", arten); p.putFloat("fischkg", fischRekord);
    }

    /** Tisch, Scheibe oder Ring im Haus: 0 Billard, 1 Darts, 2 Boxen. */
    public void starte(int nr) { mg.startGame(nr == 0 ? billard : nr == 1 ? darts : boxen); }

    int golfNah() { return nah(golf, nGolf); }
    int uferNah() { return nah(ufer, nUfer); }
    private int nah(float[][] o, int n) {
        int b = -1; float bd = Float.MAX_VALUE;
        for (int i = 0; i < n; i++) { float d = Vector3.dst2(o[i][0], 0, o[i][1], w.player.pos.x, 0, w.player.pos.z); if (d < bd) { bd = d; b = i; } }
        return b;
    }

    /** Knopf anbieten, wenn ich auf der Anlage oder am Angelplatz stehe. Gibt true zurück, wenn ein Spiel beginnt. */
    boolean update(float dt) {
        golfUhr += dt;
        Vector3 p = w.player.pos;
        int g = golfNah();
        if (g >= 0) {
            float x = p.x - golf[g][0], z = p.z - golf[g][1];
            if (Math.abs(x) < 11.4f && Math.abs(z) < 11.8f && Math.abs(p.y - w.groundHeight(golf[g][0], golf[g][1], 0)) < 2) {
                w.player.claimAction("MINIGOLF");
                if (w.controls.actionPressed) { w.controls.actionPressed = false; golfX = golf[g][0]; golfZ = golf[g][1]; mg.startGame(minigolf); return true; }
            }
        }
        int u = uferNah();
        if (u >= 0 && Vector3.dst2(p.x, 0, p.z, ufer[u][0], 0, ufer[u][1]) < 2.6f * 2.6f && !w.player.swimming) {
            w.player.claimAction("ANGELN");
            if (w.controls.actionPressed) { w.controls.actionPressed = false; angelX = ufer[u][0]; angelZ = ufer[u][1]; angelDx = ufer[u][2]; angelDz = ufer[u][3]; mg.startGame(angeln); return true; }
        }
        return false;
    }

    void render3d(RenderContext ctx) {
        if (bild == null) {
            anlage = Minigolf.anlage(); bild = new ModelInstance(anlage); fluegel = new ModelInstance(Minigolf.fluegelModell());
            schieber = new ModelInstance(new Bau().q(0xf0b020, 0, .18f, 0, .84f, .34f, .25f).q(0x202020, -.2f, .18f, 0, .12f, .345f, .255f).q(0x202020, .2f, .18f, 0, .12f, .345f, .255f).modell(Bau.matt()));
            platz = new ModelInstance(new Bau().q(0x7a5030, 0, .02f, 0, 2.2f, .06f, 2).q(0x2f6a48, .7f, .42f, -.3f, .5f, .05f, .45f).q(0x2f6a48, .7f, .7f, -.52f, .5f, .5f, .04f)
                    .q(0x505050, .5f, .2f, -.3f, .03f, .42f, .4f).q(0x505050, .9f, .2f, -.3f, .03f, .42f, .4f).rohr(0x3a78b8, -.8f, .04f, -.4f, .15f, .36f, .19f, 10).rohr(0x9ad0e8, -.8f, .3f, -.4f, .17f, .33f, .17f, 10)
                    .q(0x7a5030, -.95f, .8f, .5f, .08f, 1.6f, .08f).q(0x2a68b0, -.95f, 1.45f, .5f, .6f, .42f, .05f).q(0xffffff, -.98f, 1.45f, .47f, .28f, .12f, .02f).q(0xffffff, -.8f, 1.45f, .47f, .06f, .22f, .02f).modell(Bau.matt()));
        }
        Vector3 p = ctx.cam.position;
        for (int i = 0; i < nGolf; i++) {
            float x = golf[i][0], z = golf[i][1], d = Vector3.dst2(x, 0, z, p.x, 0, p.z);
            if (d > 260 * 260) continue;
            float y = Sites.ground(w, x, z) - .06f;
            bild.transform.setToTranslation(x, y, z); ctx.draw(bild, v.set(x, y, z), 17);
            if (d > 90 * 90) continue;
            fluegel.transform.setToTranslation(x - 7, y + 1.55f, z - 10.4f + 4.05f).rotateRad(Vector3.Z, golfUhr * .9f); ctx.draw(fluegel, v.set(x - 7, y + 1.5f, z - 6.3f), 2);
            schieber.transform.setToTranslation(x + 7 + Minigolf.schieberX(golfUhr), y + Minigolf.HOCH, z + 1.4f + 4.52f); ctx.draw(schieber, v.set(x + 7, y, z + 6), 2);
        }
        for (int i = 0; i < nUfer; i++) {
            float[] u = ufer[i];
            if (Vector3.dst2(u[0], 0, u[1], p.x, 0, p.z) > 110 * 110) continue;
            float y = w.groundHeight(u[0], u[1], 0);
            platz.transform.setToTranslation(u[0], y, u[1]).rotateRad(Vector3.Y, (float) Math.atan2(u[2], u[3]));
            ctx.draw(platz, v.set(u[0], y, u[1]), 2);
        }
    }
}
