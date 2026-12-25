package ch.blockcity.weather;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;

/** Regen als billige Bildschirm-Streifen (ein Batch, vorab angelegte Tropfen, keine Allokationen). */
public class WeatherHud implements Hud.Overlay {
    private static final int MAX = 260;
    private final float[] x = new float[MAX], y = new float[MAX], spd = new float[MAX], len = new float[MAX];

    public static void install(GameScreen s) { s.hud.overlays.insert(0, new WeatherHud()); }

    private WeatherHud() {
        for (int i = 0; i < MAX; i++) reset(i, true);
    }

    private void reset(int i, boolean anywhere) {
        x[i] = MathUtils.random(-0.2f, 1f);
        y[i] = anywhere ? MathUtils.random() : 1.05f;
        spd[i] = MathUtils.random(1.1f, 1.8f);
        len[i] = MathUtils.random(0.02f, 0.05f);
    }

    @Override
    public void draw(GameWorld w, Hud hud) {
        boolean schnee = ch.blockcity.world.Winter.an();
        float r = WeatherSystem.rain;
        // Im Winter schneit es auch bei Wolken und in der ersten Minute ein wenig
        if (schnee) r = Math.max(r, Math.max(Math.min(1, WeatherSystem.dark * 2) * .3f, MathUtils.clamp((75 - w.time) / 20, 0, 1) * .4f));
        if (r < 0.02f || w.city.keller != null || w.city.etage != null || ch.blockcity.home.HomeSystem.daheim(w) || ch.blockcity.innen.InnenSystem.kameraDrin || w.camera.override && w.camera.overridePos.x > ch.blockcity.city.CityMap.WORLD_SIZE) return;
        int n = (int) (MAX * r);
        float dt = Math.min(Gdx.graphics.getDeltaTime(), 0.05f);
        float W = hud.W(), H = hud.H();
        float wind = 0.12f;
        hud.begin();
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        ShapeRenderer sr = hud.shapes;
        if (schnee) {
            sr.begin(ShapeRenderer.ShapeType.Filled);
            for (int i = 0; i < n; i++) {
                float tief = len[i] * 20; // 0.4 weit weg bis 1 ganz nah
                if (!w.paused) {
                    y[i] -= spd[i] * dt * .13f * (.5f + tief);
                    x[i] += MathUtils.sin(w.time * .9f + i) * dt * .02f - dt * .03f * WeatherSystem.rain;
                    if (y[i] < -0.02f) reset(i, false);
                }
                float g = H * .0085f * tief;
                sr.setColor(1, 1, 1, .35f + .5f * tief);
                sr.rect(x[i] * W, y[i] * H, g, g);
            }
            sr.end();
            return;
        }
        sr.begin(ShapeRenderer.ShapeType.Line);
        sr.setColor(0.78f, 0.84f, 0.95f, 0.38f);
        for (int i = 0; i < n; i++) {
            if (!w.paused) {
                y[i] -= spd[i] * dt;
                x[i] -= spd[i] * dt * wind;
                if (y[i] < -0.06f) reset(i, false);
            }
            float px = x[i] * W, py = y[i] * H, l = len[i] * H;
            sr.line(px, py, px - l * wind, py - l);
        }
        sr.end();
    }
}
