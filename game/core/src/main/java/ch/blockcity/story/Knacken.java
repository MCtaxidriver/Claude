package ch.blockcity.story;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;

/** Zwei kleine Spiele: ein Schloss mit Stiften öffnen (richtiger Moment) und einen Code merken (richtige Reihenfolge). */
final class Knacken {
    static final Color HELL = new Color(1, 1, 1, 1), GOLD = new Color(1f, 0.85f, 0.25f, 1), GRAU = new Color(0.75f, 0.78f, 0.85f, 1);
    private static final int[] FARBEN = {0xd84a4a, 0x4a9ad8, 0x58b858, 0xe0b040, 0xa868d0, 0xe08a3a};

    final boolean code;
    final int stufe;
    boolean fertig, zu;
    int fehler;
    // Schloss
    int stift;
    private float zeit;
    private float mitte = 0.5f;
    // Code
    private final int[] folge = new int[8];
    int laenge, gezeigt, getippt;
    private float zeigen;
    private float leuchtet;
    private int leuchtTaste = -1;
    // Tippflächen aus dem letzten Bild
    private final float[][] taste = new float[7][4];

    Knacken(boolean code, int stufe) {
        this.code = code; this.stufe = stufe;
        laenge = 3; neueFolge(); neueZone();
    }

    private void neueZone() { mitte = MathUtils.random(0.2f, 0.8f); }
    private void neueFolge() { for (int i = 0; i < folge.length; i++) folge[i] = MathUtils.random(5); gezeigt = 0; getippt = 0; zeigen = -0.6f; }

    int stifte() { return 3 + stufe; }
    int runden() { return 2 + stufe; }
    private float breite() { return Math.max(0.13f, 0.25f - stift * 0.02f - stufe * 0.02f); }
    /** Nadel zwischen 0 und 1. */
    float nadel() { float x = zeit * (0.55f + stift * 0.08f + stufe * 0.06f) % 2f; return x < 1 ? x : 2 - x; }
    boolean trifft() { return Math.abs(nadel() - mitte) < breite() / 2; }
    boolean zeigtNoch() { return gezeigt < laenge; }
    int naechste() { return folge[getippt]; }

    void update(GameWorld w, float dt) {
        zeit += dt;
        leuchtet = Math.max(0, leuchtet - dt);
        w.controls.moveX = w.controls.moveY = 0;
        if (code && zeigtNoch()) {
            zeigen += dt;
            if (zeigen > 0.62f) { zeigen = 0; gezeigt++; }
        }
        if (!code && w.controls.actionPressed) { w.controls.actionPressed = false; schloss(w); }
    }

    private void schloss(GameWorld w) {
        if (trifft()) {
            stift++;
            AudioSystem.play(w, "schloss_ok", 0.7f);
            if (stift >= stifte()) { fertig = true; AudioSystem.play(w, "schloss_auf", 0.9f); }
        } else { fehler++; stift = Math.max(0, stift - 1); AudioSystem.play(w, "schloss_falsch", 0.8f); }
        neueZone();
    }

    void tippe(GameWorld w, int k) {
        if (zeigtNoch() || fertig) return;
        leuchtTaste = k; leuchtet = 0.18f;
        if (folge[getippt] != k) { fehler++; AudioSystem.play(w, "schloss_falsch", 0.8f); neueFolge(); return; }
        AudioSystem.play("tippen", 0.8f, 0.8f + 0.1f * k);
        if (++getippt < laenge) return;
        if (laenge - 2 >= runden()) { fertig = true; AudioSystem.play(w, "schloss_auf", 0.9f); return; }
        laenge++; neueFolge();
    }

    boolean tippen(GameWorld w, float x, float y) {
        for (int i = 0; i < taste.length; i++) {
            float[] f = taste[i];
            if (f[2] <= 0 || x < f[0] || x > f[0] + f[2] || y < f[1] || y > f[1] + f[3]) continue;
            if (i == 6) zu = true; else if (code) tippe(w, i); else schloss(w);
            return true;
        }
        return true; // Berührungen daneben sollen weder schiessen noch laufen
    }

    private void flaeche(int i, float x, float y, float b, float h) { float[] f = taste[i]; f[0] = x; f[1] = y; f[2] = b; f[3] = h; }

    void draw(Hud hud) {
        float W = hud.W(), H = hud.H(), b = Math.min(W * 0.7f, H * 1.0f), h = H * 0.62f, x = (W - b) / 2, y = H * 0.17f, r = H * 0.03f;
        hud.box(0, 0, W, H, 0, 0, 0, 0.35f);
        hud.box(x, y, b, h, 0.09f, 0.1f, 0.13f, 0.95f);
        hud.box(x, y + h - H * 0.01f, b, H * 0.01f, 1f, 0.75f, 0.2f, 1f);
        hud.drawText(code ? "CODE MERKEN" : "SCHLOSS KNACKEN", x + r, y + h - r, 1.1f, GOLD, 0);
        hud.drawText(code ? "Runde " + (laenge - 2) + " / " + runden() : "Stift " + Math.min(stift + 1, stifte()) + " / " + stifte(), x + b - r - H * 0.09f, y + h - r, 0.85f, HELL, 2);
        float zg = H * 0.07f;
        hud.box(x + b - zg - r * 0.5f, y + h - zg - r * 0.5f, zg, zg, 0.45f, 0.16f, 0.16f, 1);
        hud.drawText("X", x + b - zg / 2 - r * 0.5f, y + h - r * 0.5f - zg / 2 + hud.textHeight(1) / 2, 1f, HELL, 1);
        flaeche(6, x + b - zg - r * 0.5f, y + h - zg - r * 0.5f, zg, zg);
        if (code) {
            hud.drawText(zeigtNoch() ? "Schau gut zu" : "Jetzt du: gleiche Reihenfolge", x + b / 2, y + h - H * 0.1f, 0.8f, GRAU, 1);
            float g = H * 0.17f, a = H * 0.025f, x0 = x + (b - 3 * g - 2 * a) / 2, y0 = y + r;
            int an = zeigtNoch() ? (zeigen > 0 && zeigen < 0.42f ? folge[gezeigt] : -1) : leuchtet > 0 ? leuchtTaste : -1;
            for (int i = 0; i < 6; i++) {
                float kx = x0 + i % 3 * (g + a), ky = y0 + (1 - i / 3) * (g + a), f = i == an ? 1f : 0.38f;
                int c = FARBEN[i];
                hud.box(kx, ky, g, g, (c >> 16 & 255) / 255f * f, (c >> 8 & 255) / 255f * f, (c & 255) / 255f * f, 1);
                if (i == an) hud.box(kx + g * 0.3f, ky + g * 0.3f, g * 0.4f, g * 0.4f, 1, 1, 1, 0.85f);
                hud.drawText("" + (i + 1), kx + g / 2, ky + g / 2 + hud.textHeight(1f) / 2, 1f, HELL, 1);
                flaeche(i, kx, ky, g, g);
            }
        } else {
            hud.drawText("Tippe, wenn die Nadel im grünen Feld ist", x + b / 2, y + h - H * 0.1f, 0.8f, GRAU, 1);
            int n = stifte();
            float sb = b * 0.09f, ab = b * 0.04f, sx = x + (b - n * sb - (n - 1) * ab) / 2, sy = y + h * 0.42f, sh = h * 0.3f;
            for (int i = 0; i < n; i++) {
                float px = sx + i * (sb + ab);
                hud.box(px, sy, sb, sh, 0.2f, 0.22f, 0.27f, 1);
                float hoch = i < stift ? sh * 0.78f : sh * 0.35f;
                hud.box(px + sb * 0.15f, sy + sh - hoch, sb * 0.7f, hoch - sh * 0.05f, i < stift ? 0.45f : 0.8f, i < stift ? 0.8f : 0.65f, i < stift ? 0.45f : 0.3f, 1);
            }
            float bx = x + r, by = y + h * 0.12f, bb = b - 2 * r, bh = h * 0.16f, br = breite() * bb;
            hud.box(bx, by, bb, bh, 0.2f, 0.22f, 0.27f, 1);
            hud.box(bx + mitte * bb - br / 2, by, br, bh, 0.3f, 0.75f, 0.35f, 1);
            hud.box(bx + nadel() * bb - H * 0.006f, by - H * 0.015f, H * 0.012f, bh + H * 0.03f, 1f, 0.95f, 0.8f, 1);
            flaeche(0, x, y, b, h - zg - r);
        }
    }
}
