package ch.blockcity.activities.spiele;

import ch.blockcity.ui.Hud;
import ch.blockcity.ui.PixelFont;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;

/**
 * Zeichnet in Feldeinheiten (Höhe 100). Kästen und Schrift kommen aus derselben Textur, darum geht ein ganzes Spielbild
 * in einem einzigen Zeichenaufruf hinaus. Farben gebe ich als 0xRRGGBB an.
 */
final class Stift {
    Hud hud;
    private SpriteBatch b;
    private TextureRegion weiss;
    /** Ursprung in Pixeln, Pixel pro Einheit. */
    float ox, oy, k;
    /** Rand in Einheiten, darüber hinaus zeichne ich nichts. */
    float x0, y0, x1, y1;
    private final Color farbe = new Color(), dunkel = new Color(0, 0, 0, 0.55f);
    /** Deckkraft für alles Folgende. */
    float deck = 1;

    void setze(Hud h, float px, float py, float einheit, float breite) {
        hud = h; b = h.batch; weiss = h.pf.weiss();
        ox = px; oy = py; k = einheit; deck = 1;
        rand(0, 0, breite, 100);
    }
    void rand(float a, float c, float d, float e) { x0 = a; y0 = c; x1 = d; y1 = e; }

    private void nimm(int rgb) { b.setColor((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, deck); }

    void r(float x, float y, float w, float h, int rgb) {
        float a = Math.max(x, x0), c = Math.max(y, y0), d = Math.min(x + w, x1), e = Math.min(y + h, y1);
        if (d <= a || e <= c) return;
        nimm(rgb);
        // Auf ganze Pixel gerundet, sonst flimmern schmale Fugen
        float l = Math.round(ox + a * k), u = Math.round(oy + c * k), o = Math.round(ox + d * k), t = Math.round(oy + e * k);
        b.draw(weiss, l, u, Math.max(1, o - l), Math.max(1, t - u));
    }

    /** Kasten mit gebrochenen Ecken wie die übrigen Tafeln im Spiel. */
    void kiste(float x, float y, float w, float h, float ecke, int rgb) {
        r(x + ecke, y, w - 2 * ecke, h, rgb);
        r(x, y + ecke, ecke, h - 2 * ecke, rgb);
        r(x + w - ecke, y + ecke, ecke, h - 2 * ecke, rgb);
    }

    /** Taste mit heller Oberkante und Schattenkante. */
    void taste(float x, float y, float w, float h, int rgb, boolean gedrueckt) {
        kiste(x, y, w, h, 1, misch(rgb, 0, 0.45f));
        float d = gedrueckt ? 0 : 1.2f;
        kiste(x, y + d, w, h - d, 1, rgb);
        r(x + 1.5f, y + h - 1.6f, w - 3, 0.8f, misch(rgb, 0xffffff, 0.35f));
    }

    /** Runde Scheibe aus waagrechten Streifen. */
    void kreis(float cx, float cy, float rad, int rgb) {
        int n = Math.max(5, Math.min(22, Math.round(rad * k / 2.5f)));
        float h = 2 * rad / n;
        for (int i = 0; i < n; i++) {
            float m = -rad + (i + 0.5f) * h, w = (float) Math.sqrt(Math.max(0, rad * rad - m * m));
            r(cx - w, cy - rad + i * h, 2 * w, h, rgb);
        }
    }

    /** Schräge Linie, ohne Randprüfung. */
    void linie(float ax, float ay, float bx, float by, float dick, int rgb) {
        float dx = (bx - ax) * k, dy = (by - ay) * k, l = (float) Math.sqrt(dx * dx + dy * dy), d = dick * k;
        nimm(rgb);
        b.draw(weiss, ox + ax * k, oy + ay * k - d / 2, 0, d / 2, l, d, 1, 1, (float) Math.toDegrees(Math.atan2(dy, dx)));
    }

    /** Dreieckiger Pfeil aus Streifen: 0 rechts, 1 hoch, 2 links, 3 runter. */
    void pfeil(float cx, float cy, float g, int richtung, int rgb) {
        int n = Math.max(4, Math.min(16, Math.round(g * k / 3)));
        for (int i = 0; i < n; i++) {
            float a = -g / 2 + i * g / n, l = g * (n - i) / n, d = g / n + 0.02f;
            switch (richtung) {
                case 0 -> r(cx + a, cy - l / 2, d, l, rgb);
                case 2 -> r(cx - a - d, cy - l / 2, d, l, rgb);
                case 1 -> r(cx - l / 2, cy + a, l, d, rgb);
                default -> r(cx - l / 2, cy - a - d, l, d, rgb);
            }
        }
    }

    /** Schrift mit Höhe hoch in Einheiten, y ist die Oberkante. Zu lange Texte mache ich kleiner, bis sie in maxB passen. */
    void text(String s, float x, float y, float hoch, float maxB, int rgb, int align) {
        if (s == null || s.isEmpty()) return;
        PixelFont f = hud.pf; s = ch.blockcity.ui.Sprache.t(s);
        int px = Math.max(1, Math.round(hoch * k / PixelFont.GH));
        while (px > 1 && f.width(s, px) > maxB * k) px--;
        float w = f.width(s, px), l = ox + x * k - (align == 1 ? w / 2 : align == 2 ? w : 0), t = oy + y * k;
        // Die kleiner gewordene Zeile rückt in die Mitte der vorgesehenen Höhe
        t -= Math.max(0, hoch * k - f.height(px)) / 2;
        l = Math.round(l); t = Math.round(t);
        int so = Math.max(1, px / 2);
        f.draw(b, s, l + so, t - so, px, dunkel, deck);
        farbe.set((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, 1);
        f.draw(b, s, l, t, px, farbe, deck);
    }

    /** Bricht Sätze um, jeder Satz beginnt auf einer neuen Zeile. Nur beim Öffnen aufrufen. */
    String[] umbrechen(String[] saetze, float hoch, float maxB) {
        int px = Math.max(1, Math.round(hoch * k / PixelFont.GH));
        java.util.ArrayList<String> aus = new java.util.ArrayList<>();
        for (String s : saetze) {
            s = ch.blockcity.ui.Sprache.t(s);
            String z = "";
            for (String w : s.split(" ")) {
                String n = z.isEmpty() ? w : z + " " + w;
                if (!z.isEmpty() && hud.pf.width(n, px) > maxB * k) { aus.add(z); z = w; } else z = n;
            }
            aus.add(z);
        }
        return ch.blockcity.ui.Sprache.fertig(aus.toArray(new String[0]));
    }

    static int misch(int a, int c, float t) {
        int r = Math.round((a >> 16 & 255) * (1 - t) + (c >> 16 & 255) * t), g = Math.round((a >> 8 & 255) * (1 - t) + (c >> 8 & 255) * t),
                bl = Math.round((a & 255) * (1 - t) + (c & 255) * t);
        return r << 16 | g << 8 | bl;
    }
}
