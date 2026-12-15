package ch.blockcity.police;

import ch.blockcity.GameWorld;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;

/** HUD der Polizei: blinkende Sterne beim Untertauchen, grosse Meldungen "VERHAFTET" / "Fahndung verloren". */
public class PoliceHud implements Hud.Overlay {
    private PoliceHud() {}

    public static void install(Hud hud) { hud.overlays.add(new PoliceHud()); }

    @Override
    public void draw(GameWorld w, Hud hud) {
        WantedSystem ws = WantedSystem.get(w);
        if (ws == null) return;
        float W = hud.W(), H = hud.H(), s = hud.scale;
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        if (ws.evading && w.wantedLevel > 0 && (w.time * 2.5f) % 1f < 0.5f) {
            ShapeRenderer sh = hud.shapes;
            sh.setProjectionMatrix(hud.cam.combined);
            sh.begin(ShapeRenderer.ShapeType.Filled);
            sh.setColor(0.08f, 0.1f, 0.16f, 0.8f);
            for (int i = 0; i < w.wantedLevel; i++) sh.circle(W - (20 + i * 18) * s, H - 40 * s, 9f * s, 14);
            sh.end();
        }
        if (ws.arrestNotice > 0) big(hud, "VERHAFTET", W, H, ws.arrestNotice, ((int) (w.time * 6)) % 2 == 0 ? 0.3f : 1f,
                0.35f, ((int) (w.time * 6)) % 2 == 0 ? 1f : 0.3f);
        else if (ws.lostNotice > 0) big(hud, "Fahndung verloren", W, H, ws.lostNotice, 0.5f, 1f, 0.5f);
    }

    private void big(Hud hud, String text, float W, float H, float left, float r, float g, float b) {
        BitmapFont f = hud.font;
        float sx = f.getData().scaleX, sy = f.getData().scaleY;
        f.getData().setScale(sx * 2.4f, sy * 2.4f);
        float a = Math.min(1f, left * 2f);
        hud.batch.setProjectionMatrix(hud.cam.combined);
        hud.batch.begin();
        hud.layout.setText(f, text);
        f.setColor(0, 0, 0, a * 0.8f);
        f.draw(hud.batch, text, (W - hud.layout.width) / 2 + 3, H * 0.62f - 3);
        f.setColor(r, g, b, a);
        f.draw(hud.batch, text, (W - hud.layout.width) / 2, H * 0.62f);
        hud.batch.end();
        f.getData().setScale(sx, sy);
        f.setColor(1, 1, 1, 1);
    }
}
