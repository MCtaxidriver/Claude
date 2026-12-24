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
        float r = WeatherSystem.rain;
        if (r < 0.02f || ch.blockcity.innen.InnenSystem.kameraDrin || w.camera.override && w.camera.overridePos.x > ch.blockcity.city.CityMap.WORLD_SIZE) return;
        int n = (int) (MAX * r);
        float dt = Math.min(Gdx.graphics.getDeltaTime(), 0.05f);
        float W = hud.W(), H = hud.H();
        float wind = 0.12f;
        hud.begin();
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        ShapeRenderer sr = hud.shapes;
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
