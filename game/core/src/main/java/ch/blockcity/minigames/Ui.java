package ch.blockcity.minigames;

import ch.blockcity.ui.Hud;
import com.badlogic.gdx.graphics.Color;

/** Kleine Zeichenhilfen fuer die Minigame-Oberflaechen (Koordinaten y-oben wie im Hud). */
final class Ui {
    private Ui() {}
    static final Color WHITE = new Color(1, 1, 1, 1), GOLD = new Color(1f, 0.85f, 0.2f, 1), GREEN = new Color(0.45f, 1f, 0.5f, 1),
            RED = new Color(1f, 0.4f, 0.35f, 1), GREY = new Color(0.8f, 0.82f, 0.88f, 1);

    static void setRect(float[] r, float x0, float y0, float x1, float y1) { r[0] = x0; r[1] = y0; r[2] = x1; r[3] = y1; }
    static void clearRect(float[] r) { r[0] = r[1] = r[2] = r[3] = -1000f; }

    static void button(Hud hud, float[] r, String label, boolean down, boolean primary, float size) {
        if (r[2] < 0) return;
        float x = r[0], y = r[1], w = r[2] - r[0], h = r[3] - r[1], e = 3 * hud.scale;
        hud.box(x - e, y - e, w + 2 * e, h + 2 * e, .05f, .07f, .1f, .8f);
        if (primary) hud.box(x, y, w, h, down ? 0.15f : 0.2f, down ? 0.45f : 0.6f, down ? 0.2f : 0.28f, 0.95f);
        else hud.box(x, y, w, h, down ? 0.14f : 0.2f, down ? 0.2f : 0.27f, down ? 0.3f : 0.4f, 0.95f);
        hud.box(x, y + h * 0.62f, w, h * 0.38f, 1, 1, 1, 0.12f);
        hud.drawText(label, x + w / 2, y + h / 2 + hud.textHeight(size) / 2, size, WHITE, 1);
    }

    static void panel(Hud hud, float x, float y, float w, float h) {
        float e = 3 * hud.scale;
        hud.box(x - e, y - e, w + 2 * e, h + 2 * e, .05f, .07f, .1f, .8f);
        hud.box(x, y, w, h, .05f, .07f, .1f, .8f);
    }

    /** Waagrechter/senkrechter Balken 0..1 mit Marke und optionalem Zielband (band<0 = keins). */
    static void meter(Hud hud, float x, float y, float w, float h, float v, float bandC, float bandW, boolean vertical) {
        hud.box(x - 3, y - 3, w + 6, h + 6, .05f, .07f, .1f, .8f);
        hud.box(x, y, w, h, 0.15f, 0.17f, 0.22f, 0.95f);
        if (bandC >= 0) {
            if (vertical) hud.box(x, y + h * (bandC - bandW), w, h * bandW * 2, 0.2f, 0.85f, 0.3f, 0.9f);
            else hud.box(x + w * (bandC - bandW), y, w * bandW * 2, h, 0.2f, 0.85f, 0.3f, 0.9f);
        }
        if (vertical) {
            hud.box(x - 5, y + h * v - 3, w + 10, 6, 1f, 1f, 1f, 1f);
            hud.box(x, y, w, h * v, 1f, 0.8f, 0.2f, 0.35f);
        } else {
            hud.box(x + w * v - 3, y - 5, 6, h + 10, 1f, 1f, 1f, 1f);
        }
    }
}
