package ch.blockcity.police;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;

/** HUD der Polizei: blinkende Sterne beim Untertauchen, grosse Meldungen "VERHAFTET" / "Fahndung eingestellt". */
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
            for (int i = 0; i < w.wantedLevel; i++) sh.circle(W - hud.safeX() - 0.53f * H - (20 + i * 18) * s, H - 40 * s, 9f * s, 14);
            sh.end();
        }
        if (ws.searching && w.wantedLevel > 0 && !w.player.dead && hud.miniSize > 0) searchCircle(w, hud, ws);
        if (ws.arrestNotice > 0) big(hud, "VERHAFTET", W, H, ws.arrestNotice, ((int) (w.time * 6)) % 2 == 0 ? 0.3f : 1f,
                0.35f, ((int) (w.time * 6)) % 2 == 0 ? 1f : 0.3f);
        else if (ws.lostNotice > 0) big(hud, "Fahndung eingestellt", W, H, ws.lostNotice, 0.5f, 1f, 0.5f);
    }

    /** Roter, halbtransparenter Suchkreis auf der Minimap (auf deren Rand zugeschnitten). */
    private void searchCircle(GameWorld w, Hud hud, WantedSystem ws) {
        float size = hud.miniSize, cells = hud.miniCells, k = size / (cells * 2f);
        float ox = ((ws.lastX - w.player.pos.x) / CityMap.CELL) * k, oy = -((ws.lastZ - w.player.pos.z) / CityMap.CELL) * k;
        float rc = (float) Math.cos(hud.miniRot), rs = (float) Math.sin(hud.miniRot); // Minimap kann gedreht sein
        float cx = hud.miniX + size / 2 + ox * rc - oy * rs;
        float cy = hud.miniY + size / 2 + ox * rs + oy * rc;
        float r = ws.searchRadius / CityMap.CELL * k;
        Gdx.gl.glEnable(GL20.GL_SCISSOR_TEST);
        Gdx.gl.glScissor((int) hud.miniX, (int) hud.miniY, (int) size, (int) size);
        ShapeRenderer sh = hud.shapes;
        sh.setProjectionMatrix(hud.cam.combined);
        sh.begin(ShapeRenderer.ShapeType.Filled);
        float pulse = 0.28f + 0.1f * (float) Math.sin(w.time * 4f);
        sh.setColor(1f, 0.1f, 0.1f, pulse);
        sh.circle(cx, cy, r, 40);
        sh.end();
        sh.begin(ShapeRenderer.ShapeType.Line);
        sh.setColor(1f, 0.2f, 0.2f, 0.9f);
        sh.circle(cx, cy, r, 40);
        sh.end();
        Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST);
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
