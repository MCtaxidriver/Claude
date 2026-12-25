package ch.blockcity.world;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.city.Neuland;
import ch.blockcity.city.RoadNetwork;
import ch.blockcity.netz.Netz;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.weltraum.Bau;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Sechs Radarkästen an der Ringstrasse. Sie messen das Tempo, blitzen und belohnen jeden neuen Rekord. Zu mehreren sehen alle, wer der Schnellste ist. */
public final class Blitzer implements GameSystem {
    public static final String PREFS = "blockcity-blitzer";
    private static final int N = 6;
    private static final String[] NAME = {"NORDBRÜCKE", "SEEBURG", "OSTBRÜCKE", "SÜDBRÜCKE", "WESTFELD", "WESTBRÜCKE"};
    private final float[] x = new float[N], z = new float[N], tx = new float[N], tz = new float[N], seite = new float[N];
    public final int[] rekord = new int[N];
    private final Vector3 v = new Vector3();
    private float blitz; private int wo; private ModelInstance kasten, licht;
    private final Preferences p;

    public Blitzer(GameWorld w) {
        p = Gdx.app == null ? null : Gdx.app.getPreferences(ch.blockcity.Worlds.prefs(PREFS));
        RoadNetwork n = w.city.roads;
        RoadNetwork.Hit h = new RoadNetwork.Hit();
        int zahl = Neuland.ringBis - Neuland.ringVon;
        for (int i = 0; i < N; i++) {
            if (p != null) rekord[i] = p.getInteger("r" + i, 0);
            if (zahl <= 0) continue;
            n.sample(Neuland.ringVon + (i * zahl / N + 5) % zahl, 0, 40, h);
            x[i] = h.x; z[i] = h.z; tx[i] = h.tx; tz[i] = h.tz;
        }
    }

    @Override public void update(GameWorld w, float dt) {
        if (blitz > 0) blitz -= dt;
        if (w.player.vehicle == null || w.player.vehicle.isAircraft() || w.city.fremd != null) return;
        Vector3 q = w.player.pos;
        for (int i = 0; i < N; i++) {
            if (x[i] == 0) continue;
            float dx = q.x - x[i], dz = q.z - z[i], s = dx * tx[i] + dz * tz[i], alt = seite[i];
            seite[i] = Math.abs(dx * tz[i] - dz * tx[i]) < 9 && Math.abs(s) < 40 ? s : 0;
            if (alt == 0 || seite[i] == 0 || alt > 0 == s > 0) continue;
            int kmh = Math.round(Math.abs(w.player.vehicle.speed) * 3.6f);
            if (kmh < 100) continue;
            blitz = .25f; wo = i;
            AudioSystem.play(w, "foto", 1);
            boolean neu = kmh > rekord[i];
            w.toast("BLITZ " + NAME[i] + ": " + kmh + " KM/H" + (neu ? ", NEUER REKORD!" : ", REKORD " + rekord[i]), 3, neu ? new Color(1, .85f, .25f, 1) : Color.WHITE);
            if (!neu) continue;
            w.addMoney(kmh * 5, "Tempobonus"); rekord[i] = kmh;
            if (kmh >= 250) ch.blockcity.missions.Achievements.gib(w, "Geblitzt");
            if (Netz.zusammen()) Netz.inst.sende("$R|" + i + "|" + kmh);
            if (p != null && ch.blockcity.debug.TestScenario.env() == null) { p.putInteger("r" + i, kmh); p.flush(); }
        }
    }
    public static void vonNetz(GameWorld w, ch.blockcity.netz.Mitspieler m, String[] q) { int i = MathUtils.clamp(Integer.parseInt(q[2]), 0, N - 1); w.toast(m.name + " WURDE MIT " + Integer.parseInt(q[3]) + " KM/H GEBLITZT, " + NAME[i], 3, m.farbe); }

    @Override public void render3d(GameWorld w, RenderContext ctx) {
        if (kasten == null) {
            kasten = new ModelInstance(new Bau().q(0x50555c, 0, 1.3f, 0, .16f, 2.6f, .16f).q(0xd8dce0, 0, 2.9f, 0, .8f, 1, .6f).q(0x16181c, 0, 3.05f, -.31f, .5f, .35f, .04f).q(0xf0c020, 0, 2.6f, -.31f, .7f, .14f, .03f).modell(Bau.matt()));
            licht = new ModelInstance(new Bau().q(0xffffff, 0, 3.05f, -.5f, 2.4f, 1.8f, .1f).modell(Bau.leuchten(1, 1, 1)));
        }
        for (int i = 0; i < N; i++) {
            if (x[i] == 0 || v.set(x[i], 0, z[i]).dst2(ctx.cam.position) > 200 * 200) continue;
            float bx = x[i] - tz[i] * 7.2f, bz = z[i] + tx[i] * 7.2f; v.set(bx, w.city.boden(bx, bz), bz);
            kasten.transform.setToTranslation(v).rotateRad(Vector3.Y, MathUtils.atan2(tx[i], tz[i])); ctx.draw(kasten, v, 3);
            if (blitz > 0 && wo == i) { licht.transform.set(kasten.transform); ctx.batch.render(licht, ctx.env); }
        }
    }
}
