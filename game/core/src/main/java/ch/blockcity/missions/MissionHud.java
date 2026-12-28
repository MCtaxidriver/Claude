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
    private String auftrag = "";
    private String[] zeilen = {""};
    private float auftragBreite;
    private final Color tmp = new Color();
    private static float fit(Hud hud, String t, float mul, float maxW) {
        float wd = hud.textWidth(t, mul);
        return wd > maxW ? Math.max(0.4f, mul * maxW / wd) : mul;
    }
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
        float lh = hud.textHeight(0.85f) * 1.45f;
        if (m != null) {
            float bw = Math.min(W * 0.5f, 520f * s), bx = (W - bw) / 2f;
            // Nicht ueber Geld/Sterne (rechts oben, Anker W-0.53H) und Minimap (links) legen
            float moneyLeft = W - hud.safeX() - 0.53f * H - hud.textWidth("CHF 0'000'000", 1.25f) - 8 * s;
            float minX = Math.max(hud.miniX + hud.miniSize, Math.max(30 * s, hud.safeX() + 14 * s) + 100 * s) + 10 * s; minX = Math.max(minX, hud.safeX() + .43f * H); // rechts neben dem Knopf 1P
            if (bx < minX) bx = minX; if (bx + bw > moneyLeft) { bx = Math.max(minX, moneyLeft - bw); bw = Math.min(bw, moneyLeft - bx); }
            // Lange Aufträge brechen um, statt unlesbar klein zu werden
            if (!m.objective.equals(auftrag) || bw != auftragBreite) { auftrag = m.objective; auftragBreite = bw; zeilen = ch.blockcity.story.StoryHud.umbruch(hud, m.objective, bw - 16 * s, 0.75f); }
            boolean unten = m.timer >= 0 || m.hasTarget;
            float bh = lh * (1.5f + zeilen.length + (unten ? 1 : 0) + (m.info != null ? 1 : 0)) + (m.progress >= 0 ? lh * 0.5f : 0), by = H - bh - 6 * s;
            hud.box(bx, by, bw, bh, .05f, .07f, .1f, .8f);
            hud.box(bx, by + bh - lh * 0.2f, bw, lh * 0.2f, gold.r, gold.g, gold.b, 1f);
            if (m.progress >= 0) {
                hud.box(bx + 6 * s, by + 5 * s, bw - 12 * s, lh * 0.35f, 1, 1, 1, 0.2f);
                hud.box(bx + 6 * s, by + 5 * s, (bw - 12 * s) * Math.min(1f, m.progress), lh * 0.35f, 0.4f, 1f, 0.45f, 0.9f);
            }
            float y = by + bh - lh * 0.4f;
            hud.drawText(m.title, bx + 8 * s, y, fit(hud, m.title, 0.85f, bw - 16 * s), gold, 0);
            y -= lh;
            for (String z : zeilen) { hud.drawText(z, bx + 8 * s, y, fit(hud, z, 0.75f, bw - 16 * s), Color.WHITE, 0); y -= lh; }
            // Timer + Distanz
            if (m.timer >= 0) {
                int sec = (int) Math.ceil(m.timer);
                if (sec != lastSec) { lastSec = sec; timerStr = "ZEIT " + Mission.fmtTime(m.timer); }
                if (m.timer < 15f) tmp.set(1f, 0.3f, 0.3f, 1); else tmp.set(0.7f, 0.9f, 1f, 1);
                hud.drawText(timerStr, bx + 8 * s, y, 0.75f, tmp, 0);
            }
            if (m.hasTarget) {
                int d = (int) m.target.dst(w.player.pos.x, m.target.y, w.player.pos.z);
                if (d != lastDist) { lastDist = d; distStr = d + " m"; }
                tmp.set(1f, 0.9f, 0.5f, 1);
                hud.drawText(distStr, bx + bw - 8 * s, y, 0.75f, tmp, 2);
            }
            if (m.info != null) {
                if (unten) y -= lh;
                tmp.set(0.8f, 0.8f, 0.8f, 1);
                hud.drawText(m.info, bx + 8 * s, y, fit(hud, m.info, 0.7f, bw - 16 * s), tmp, 0);
            }
        }
        if (banner) {
            float a = Math.min(1f, ms.bannerTimer);
            if (ms.bannerOk) tmp.set(0.4f, 1f, 0.45f, a); else tmp.set(1f, 0.35f, 0.3f, a);
            hud.drawText(ms.bannerTitle, W / 2, H * 0.66f, fit(hud, ms.bannerTitle, 2f, W * 0.8f), tmp, 1);
            tmp.set(1, 1, 1, a);
            hud.drawText(ms.bannerText, W / 2, H * 0.66f - hud.textHeight(2f) - 10 * s, fit(hud, ms.bannerText, 0.9f, W * 0.8f), tmp, 1);
        }
    }
}
