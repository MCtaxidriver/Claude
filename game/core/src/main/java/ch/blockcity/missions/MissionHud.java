package ch.blockcity.missions;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.Align;

/** HUD für laufende Missionen: Titel, Auftrag, Timer, Distanz, Fortschritt, Ergebnis-Banner. */
public class MissionHud implements Hud.Overlay {
    private MissionSystem ms;
    private int lastSec = -1, lastDist = -1;
    private String timerStr = "", distStr = "";
    private final Color gold = new Color(1f, 0.85f, 0.1f, 1);

    public static void install(GameScreen s) {
        MissionSystem ms = s.world.system(MissionSystem.class);
        if (ms == null) return;
        ms.hud = s.hud;
        MissionHud h = new MissionHud();
        h.ms = ms;
        s.hud.overlays.add(h);
    }

    /** Text einzeilig zeichnen; zu lange Zeilen werden verkleinert (min. 55 %). */
    private static void fitDraw(Hud hud, String t, float x, float y, float maxW) {
        hud.layout.setText(hud.font, t);
        float k = hud.layout.width > maxW ? Math.max(0.5f, maxW / hud.layout.width) : 1f;
        if (k < 1f) {
            float ox = hud.font.getData().scaleX, oy = hud.font.getData().scaleY;
            hud.font.getData().setScale(ox * k, oy * k);
            hud.font.draw(hud.batch, t, x, y);
            hud.font.getData().setScale(ox, oy);
        } else hud.font.draw(hud.batch, t, x, y);
    }

    @Override
    public void draw(GameWorld w, Hud hud) {
        Mission m = ms.active;
        boolean banner = ms.bannerTimer > 0;
        if (m == null && !banner) return;
        float W = hud.W(), H = hud.H(), s = hud.scale;
        hud.begin();
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        float lh = hud.font.getLineHeight();
        if (m != null) {
            float bw = Math.min(W * 0.5f, 520f * s), bh = lh * (m.info != null ? 4.3f : 3.5f) + (m.progress >= 0 ? lh * 0.5f : 0);
            float bx = (W - bw) / 2f, by = H - bh - 6 * s;
            // Nicht ueber Geld/Sterne (rechts oben, Anker W-0.53H) und Minimap (links) legen
            float moneyLeft = W - 0.53f * H - hud.textWidth("CHF 0'000'000", 1.25f) - 8 * s;
            float minX = 0.35f * H;
            if (bx + bw > moneyLeft) { bx = Math.max(minX, moneyLeft - bw); bw = Math.min(bw, moneyLeft - bx); }
            hud.shapes.begin(ShapeRenderer.ShapeType.Filled);
            hud.shapes.setColor(0, 0, 0, 0.55f); hud.shapes.rect(bx, by, bw, bh);
            hud.shapes.setColor(gold); hud.shapes.rect(bx, by + bh - lh * 0.2f, bw, lh * 0.2f);
            if (m.progress >= 0) {
                hud.shapes.setColor(1, 1, 1, 0.2f); hud.shapes.rect(bx + 6 * s, by + 5 * s, bw - 12 * s, lh * 0.35f);
                hud.shapes.setColor(0.4f, 1f, 0.45f, 0.9f); hud.shapes.rect(bx + 6 * s, by + 5 * s, (bw - 12 * s) * Math.min(1f, m.progress), lh * 0.35f);
            }
            hud.shapes.end();
            hud.batch.begin();
            float y = by + bh - lh * 0.45f;
            hud.font.setColor(gold);
            hud.font.draw(hud.batch, m.title, bx + 8 * s, y);
            y -= lh * 1.05f;
            hud.font.setColor(Color.WHITE);
            fitDraw(hud, m.objective, bx + 8 * s, y, bw - 16 * s);
            y -= lh * 1.05f;
            // Timer + Distanz
            if (m.timer >= 0) {
                int sec = (int) Math.ceil(m.timer);
                if (sec != lastSec) { lastSec = sec; timerStr = Mission.fmtTime(m.timer); }
                if (m.timer < 15f) hud.font.setColor(1f, 0.3f, 0.3f, 1); else hud.font.setColor(0.7f, 0.9f, 1f, 1);
                hud.font.draw(hud.batch, "Zeit " + timerStr, bx + 8 * s, y);
            }
            if (m.hasTarget) {
                int d = (int) m.target.dst(w.player.pos.x, m.target.y, w.player.pos.z);
                if (d != lastDist) { lastDist = d; distStr = d + " m"; }
                hud.font.setColor(1f, 0.9f, 0.5f, 1);
                hud.layout.setText(hud.font, distStr);
                hud.font.draw(hud.batch, distStr, bx + bw - hud.layout.width - 8 * s, y);
            }
            if (m.info != null) {
                y -= lh * 1.0f;
                hud.font.setColor(0.8f, 0.8f, 0.8f, 1);
                fitDraw(hud, m.info, bx + 8 * s, y, bw - 16 * s);
            }
            hud.batch.end();
        }
        if (banner) {
            float a = Math.min(1f, ms.bannerTimer);
            hud.batch.begin();
            float ox = hud.font.getData().scaleX, oy = hud.font.getData().scaleY;
            hud.font.getData().setScale(ox * 2.2f, oy * 2.2f);
            if (ms.bannerOk) hud.font.setColor(0.4f, 1f, 0.45f, a); else hud.font.setColor(1f, 0.35f, 0.3f, a);
            hud.layout.setText(hud.font, ms.bannerTitle);
            hud.font.draw(hud.batch, ms.bannerTitle, (W - hud.layout.width) / 2f, H * 0.66f);
            hud.font.getData().setScale(ox, oy);
            hud.font.setColor(1, 1, 1, a);
            float tw = W * 0.7f;
            hud.font.draw(hud.batch, ms.bannerText, (W - tw) / 2f, H * 0.66f - lh * 2.6f, tw, Align.center, true);
            hud.batch.end();
        }
        hud.font.setColor(Color.WHITE);
    }
}
