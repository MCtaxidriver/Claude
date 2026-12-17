package ch.blockcity.economy;

import ch.blockcity.GameWorld;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.Gdx;

/**
 * Ein Vollbild-Menü mit grossen, fingerfreundlichen Knöpfen (Shops, Missionsliste, Dialoge).
 * Öffnen/Schliessen über {@link MenuUi}. Einträge können jederzeit neu aufgebaut werden (z.B. nach einem Kauf).
 */
public class MenuPanel {
    public interface Action { void run(MenuPanel panel); }

    public static class Item {
        public String label;
        /** Rechtsbündiger Zusatz, z.B. Preis. */
        public String detail;
        /** Optionales Farbfeld links (Kleider, Autofarben). */
        public Color swatch;
        public boolean enabled = true;
        /** Hervorgehoben (z.B. aktuelle Auswahl / Besitz). */
        public boolean highlight;
        public Action action;
        /** Optionale zweite Zeile (kleiner), z.B. "Es fehlen 200 CHF". */
        public String sub;
        /** Optionaler Balken 0..1 (z.B. Höchstgeschwindigkeit), -1 = keiner. */
        public float bar = -1f;
        /** Schon gekauft: zeigt GEKAUFT statt Preis. */
        public boolean owned;
        public Item(String label, String detail, Action action) { this.label = label; this.detail = detail; this.action = action; }
    }

    public String title = "";
    /** Optionaler Fliesstext unter dem Titel (wird umgebrochen). */
    public String text;
    public final Color accent = new Color(1f, 0.65f, 0.1f, 1f);
    public final Array<Item> items = new Array<>();
    /** Wird beim Schliessen aufgerufen (optional). */
    public Runnable onClose;
    /** Wird jeden Frame vor dem Zeichnen aufgerufen (optional, z.B. für Live-Werte). */
    public Runnable onRefresh;
    public int scroll;
    /** Fusszeile (z.B. Kontostand). null = Kontostand anzeigen. */
    public String footer;

    // Layout (Pixel, y-oben), beim Zeichnen berechnet
    float px, py, pw, ph, rowH, rowsTop, closeX, closeY, closeR;
    float upX, upY, downX, downY, arrowR;
    int visibleRows;
    private final Color tmpC = new Color();

    public MenuPanel(String title) { this.title = title; }

    public Item add(String label, String detail, Action action) {
        Item it = new Item(label, detail, action);
        items.add(it);
        return it;
    }

    public MenuPanel clear() { items.clear(); scroll = 0; return this; }

    void draw(GameWorld w, Hud hud) {
        if (onRefresh != null) onRefresh.run();
        float W = hud.W(), H = hud.H();
        float lh = hud.font.getLineHeight();
        pw = Math.min(W * 0.86f, Math.max(H * 1.25f, W * 0.6f));
        ph = H * 0.9f;
        px = (W - pw) / 2f; py = (H - ph) / 2f;
        closeR = Math.max(H * 0.06f, lh * 1.1f);
        closeX = px + pw - closeR * 1.2f; closeY = py + ph - closeR * 1.2f;
        rowH = Math.max(H * 0.105f, lh * 2.1f);
        for (int i = 0; i < items.size; i++) if (items.get(i).sub != null || items.get(i).bar >= 0f) { rowH = Math.max(H * 0.15f, lh * 3.1f); break; }

        // Textblock messen
        float textH = 0;
        float textW = pw - closeR * 2f - lh * 2;
        if (text != null && !text.isEmpty()) {
            hud.layout.setText(hud.font, text, Color.WHITE, textW, Align.left, true);
            textH = hud.layout.height + lh * 0.8f;
        }
        float headerH = closeR * 2.4f + textH;
        float footerH = lh * 1.8f;
        rowsTop = py + ph - headerH;
        float avail = rowsTop - (py + footerH);
        visibleRows = Math.max(1, (int) (avail / rowH));
        int maxScroll = Math.max(0, items.size - visibleRows);
        if (scroll > maxScroll) scroll = maxScroll;
        if (scroll < 0) scroll = 0;
        boolean scrolling = items.size > visibleRows;
        arrowR = closeR * 0.9f;
        upX = px + pw - arrowR * 1.3f; upY = rowsTop - arrowR * 1.1f;
        downX = upX; downY = py + footerH + arrowR * 1.1f;
        float rowW = pw - lh * 1.6f - (scrolling ? arrowR * 2.8f : 0);
        float rowX = px + lh * 0.8f;

        hud.begin();
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        ShapeRenderer sr = hud.shapes;
        sr.begin(ShapeRenderer.ShapeType.Filled);
        sr.setColor(0, 0, 0, 0.55f); sr.rect(0, 0, W, H);
        sr.setColor(0.07f, 0.08f, 0.11f, 0.95f); sr.rect(px, py, pw, ph);
        sr.setColor(accent); sr.rect(px, py + ph - lh * 0.35f, pw, lh * 0.35f);
        // Schliessen-Knopf
        sr.setColor(0.75f, 0.15f, 0.15f, 1f); sr.circle(closeX, closeY, closeR, 24);
        for (int i = 0; i < visibleRows && i + scroll < items.size; i++) {
            Item it = items.get(i + scroll);
            float ry = rowsTop - (i + 1) * rowH;
            if (it.highlight) sr.setColor(accent.r * 0.5f, accent.g * 0.5f, accent.b * 0.5f, 0.9f);
            else if (it.enabled) sr.setColor(1, 1, 1, 0.13f);
            else sr.setColor(1, 1, 1, 0.05f);
            sr.rect(rowX, ry + rowH * 0.07f, rowW, rowH * 0.86f);
            if (it.swatch != null) {
                sr.setColor(0, 0, 0, 1);
                sr.rect(rowX + rowH * 0.15f - 2, ry + rowH * 0.2f - 2, rowH * 0.6f + 4, rowH * 0.6f + 4);
                sr.setColor(it.swatch);
                sr.rect(rowX + rowH * 0.15f, ry + rowH * 0.2f, rowH * 0.6f, rowH * 0.6f);
            }
            if (it.bar >= 0f) {
                float bx = rowX + (it.swatch != null ? rowH * 0.95f : lh * 0.6f), bw = rowW * 0.32f, bh = rowH * 0.12f;
                sr.setColor(0, 0, 0, 0.5f); sr.rect(bx, ry + rowH * 0.12f, bw, bh);
                sr.setColor(it.enabled ? 0.4f : 0.5f, it.enabled ? 0.85f : 0.5f, it.enabled ? 1f : 0.5f, 1f);
                sr.rect(bx, ry + rowH * 0.12f, bw * Math.min(1f, it.bar), bh);
            }
        }
        if (scrolling) {
            sr.setColor(1, 1, 1, scroll > 0 ? 0.3f : 0.08f); sr.circle(upX, upY, arrowR, 20);
            sr.setColor(1, 1, 1, scroll < maxScroll ? 0.3f : 0.08f); sr.circle(downX, downY, arrowR, 20);
            sr.setColor(1, 1, 1, 0.9f);
            float a = arrowR * 0.45f;
            sr.triangle(upX - a, upY - a * 0.5f, upX + a, upY - a * 0.5f, upX, upY + a * 0.7f);
            sr.triangle(downX - a, downY + a * 0.5f, downX + a, downY + a * 0.5f, downX, downY - a * 0.7f);
        }
        sr.end();

        hud.batch.begin();
        // Titel (grösser)
        float oldX = hud.font.getData().scaleX, oldY = hud.font.getData().scaleY;
        hud.font.getData().setScale(oldX * 1.35f, oldY * 1.35f);
        hud.font.setColor(accent);
        hud.font.draw(hud.batch, title, px + lh, py + ph - closeR * 0.6f);
        hud.font.getData().setScale(oldX, oldY);
        hud.font.setColor(Color.WHITE);
        hud.layout.setText(hud.font, "X");
        hud.font.draw(hud.batch, "X", closeX - hud.layout.width / 2, closeY + hud.layout.height / 2);
        if (text != null && !text.isEmpty()) {
            hud.font.setColor(0.92f, 0.92f, 0.88f, 1f);
            hud.font.draw(hud.batch, text, px + lh, py + ph - closeR * 2.3f, textW, Align.left, true);
        }
        for (int i = 0; i < visibleRows && i + scroll < items.size; i++) {
            Item it = items.get(i + scroll);
            float ry = rowsTop - (i + 1) * rowH;
            float ty = ry + rowH / 2f + lh * 0.35f;
            float tx = rowX + (it.swatch != null ? rowH * 0.95f : lh * 0.6f);
            if (it.enabled) hud.font.setColor(Color.WHITE); else hud.font.setColor(0.6f, 0.6f, 0.6f, 1f);
            String num = (i < 9) ? (i + 1) + "  " : "";
            boolean two = it.sub != null || it.bar >= 0f;
            if (two) ty = ry + rowH * 0.9f;
            hud.font.draw(hud.batch, num + it.label, tx, ty);
            String det = it.owned ? "GEKAUFT" : it.detail;
            if (det != null) {
                if (it.owned) hud.font.setColor(1f, 0.85f, 0.25f, 1f);
                else if (it.enabled) hud.font.setColor(0.5f, 1f, 0.55f, 1f); else hud.font.setColor(1f, 0.5f, 0.45f, 0.9f);
                hud.layout.setText(hud.font, det);
                hud.font.draw(hud.batch, det, rowX + rowW - hud.layout.width - lh * 0.6f, ty);
            }
            if (it.sub != null) {
                hud.font.setColor(it.enabled ? 0.8f : 1f, it.enabled ? 0.8f : 0.55f, it.enabled ? 0.8f : 0.5f, 0.95f);
                hud.font.draw(hud.batch, it.sub, tx, ry + rowH * 0.58f);
            }
        }
        hud.font.setColor(0.5f, 1f, 0.55f, 1f);
        String foot = footer != null ? footer : "Kontostand: " + MenuUi.chf(w.money);
        hud.font.draw(hud.batch, foot, px + lh, py + lh * 1.2f);
        hud.batch.end();
        hud.font.setColor(Color.WHITE);
    }

    /** Touch (y-oben). Gibt immer true zurück (Menü ist modal). */
    boolean touch(float x, float y) {
        if (dist2(x, y, closeX, closeY) <= closeR * closeR * 1.4f) { MenuUi.close(); return true; }
        if (items.size > visibleRows) {
            if (dist2(x, y, upX, upY) <= arrowR * arrowR * 1.4f) { scroll = Math.max(0, scroll - Math.max(1, visibleRows - 1)); return true; }
            if (dist2(x, y, downX, downY) <= arrowR * arrowR * 1.4f) { scroll = Math.min(items.size - visibleRows, scroll + Math.max(1, visibleRows - 1)); return true; }
        }
        if (x < px || x > px + pw) return true;
        for (int i = 0; i < visibleRows && i + scroll < items.size; i++) {
            float ry = rowsTop - (i + 1) * rowH;
            if (y >= ry && y < ry + rowH) { select(i + scroll); return true; }
        }
        return true;
    }

    public void select(int index) {
        if (index < 0 || index >= items.size) return;
        Item it = items.get(index);
        if (!it.enabled || it.action == null) return;
        it.action.run(this);
    }

    private static float dist2(float ax, float ay, float bx, float by) { float dx = ax - bx, dy = ay - by; return dx * dx + dy * dy; }
}
