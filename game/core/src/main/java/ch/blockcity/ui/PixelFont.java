package ch.blockcity.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Disposable;

/**
 * Blockschrift 5x7 (nur Grossbuchstaben, Kleinbuchstaben werden gross gezeichnet), zur Laufzeit in eine Textur gebaut.
 * Umlaute (Ä Ö Ü) haben zwei Punkte über dem Buchstaben (Zelle 5x9, die oberen 2 Zeilen sind Akzente).
 */
public class PixelFont implements Disposable {
    public static final int GW = 5, GH = 7, ACC = 2, ADV = 6, LINE = 11;
    private static final String[] G = {
        "A", ".###./#...#/#...#/#####/#...#/#...#/#...#",
        "B", "####./#...#/#...#/####./#...#/#...#/####.",
        "C", ".###./#...#/#..../#..../#..../#...#/.###.",
        "D", "####./#...#/#...#/#...#/#...#/#...#/####.",
        "E", "#####/#..../#..../####./#..../#..../#####",
        "F", "#####/#..../#..../####./#..../#..../#....",
        "G", ".###./#...#/#..../#.###/#...#/#...#/.###.",
        "H", "#...#/#...#/#...#/#####/#...#/#...#/#...#",
        "I", ".###./..#../..#../..#../..#../..#../.###.",
        "J", "..###/...#./...#./...#./...#./#..#./.##..",
        "K", "#...#/#..#./#.#../##.../#.#../#..#./#...#",
        "L", "#..../#..../#..../#..../#..../#..../#####",
        "M", "#...#/##.##/#.#.#/#.#.#/#...#/#...#/#...#",
        "N", "#...#/##..#/#.#.#/#..##/#...#/#...#/#...#",
        "O", ".###./#...#/#...#/#...#/#...#/#...#/.###.",
        "P", "####./#...#/#...#/####./#..../#..../#....",
        "Q", ".###./#...#/#...#/#...#/#.#.#/#..#./.##.#",
        "R", "####./#...#/#...#/####./#.#../#..#./#...#",
        "S", ".####/#..../#..../.###./....#/....#/####.",
        "T", "#####/..#../..#../..#../..#../..#../..#..",
        "U", "#...#/#...#/#...#/#...#/#...#/#...#/.###.",
        "V", "#...#/#...#/#...#/#...#/#...#/.#.#./..#..",
        "W", "#...#/#...#/#...#/#.#.#/#.#.#/##.##/#...#",
        "X", "#...#/#...#/.#.#./..#../.#.#./#...#/#...#",
        "Y", "#...#/#...#/.#.#./..#../..#../..#../..#..",
        "Z", "#####/....#/...#./..#../.#.../#..../#####",
        "0", ".###./#...#/#..##/#.#.#/##..#/#...#/.###.",
        "1", "..#../.##../..#../..#../..#../..#../.###.",
        "2", ".###./#...#/....#/...#./..#../.#.../#####",
        "3", ".###./#...#/....#/..##./....#/#...#/.###.",
        "4", "...#./..##./.#.#./#..#./#####/...#./...#.",
        "5", "#####/#..../####./....#/....#/#...#/.###.",
        "6", "..##./.#.../#..../####./#...#/#...#/.###.",
        "7", "#####/....#/...#./..#../.#.../.#.../.#...",
        "8", ".###./#...#/#...#/.###./#...#/#...#/.###.",
        "9", ".###./#...#/#...#/.####/....#/...#./.##..",
        ".", "...../...../...../...../...../.##../.##..",
        ",", "...../...../...../...../.##../..#../.#...",
        ":", "...../.##../.##../...../.##../.##../.....",
        ";", "...../.##../.##../...../.##../..#../.#...",
        "!", "..#../..#../..#../..#../..#../...../..#..",
        "?", ".###./#...#/....#/...#./..#../...../..#..",
        "-", "...../...../...../#####/...../...../.....",
        "+", "...../..#../..#../#####/..#../..#../.....",
        "'", "..#../..#../.#.../...../...../...../.....",
        "/", "....#/....#/...#./..#../.#.../#..../#....",
        "(", "...#./..#../.#.../.#.../.#.../..#../...#.",
        ")", ".#.../..#../...#./...#./...#./..#../.#...",
        "%", "##..#/##..#/...#./..#../.#.../#..##/#..##",
        "_", "...../...../...../...../...../...../#####",
        "\"", ".#.#./.#.#./.#.#./...../...../...../.....",
        "=", "...../...../#####/...../#####/...../.....",
        "<", "...#./..#../.#.../#..../.#.../..#../...#.",
        ">", ".#.../..#../...#./....#/...#./..#../.#...",
        "*", "...../#.#.#/.###./#####/.###./#.#.#/.....",
        "#", ".#.#./#####/.#.#./.#.#./.#.#./#####/.#.#.",
        "&", ".##../#..#./#.#../.#.../#.#.#/#..#./.##.#",
        "|", "..#../..#../..#../..#../..#../..#../..#..",
        "ä", ".###./#...#/#...#/#####/#...#/#...#/#...#",
        "ö", ".###./#...#/#...#/#...#/#...#/#...#/.###.",
        "ü", "#...#/#...#/#...#/#...#/#...#/#...#/.###.",
    };
    private static final int COLS = 16, CW = 8, CH = 12;

    private Texture tex;
    private Pixmap pixmap;
    private final TextureRegion[] reg = new TextureRegion[256];
    private final boolean[] umlaut = new boolean[256];
    private final TextureRegion white;
    private final Color tmp = new Color();

    public PixelFont() {
        int n = G.length / 2;
        int rows = (n + 2 + COLS - 1) / COLS;
        Pixmap pm = new Pixmap(COLS * CW, rows * CH, Pixmap.Format.RGBA8888);
        pm.setColor(0, 0, 0, 0); pm.fill();
        pm.setColor(1, 1, 1, 1);
        for (int i = 0; i < n; i++) {
            char ch = G[i * 2].charAt(0);
            String[] r = G[i * 2 + 1].split("/");
            int ox = (i % COLS) * CW, oy = (i / COLS) * CH + ACC;
            for (int y = 0; y < GH; y++) for (int x = 0; x < GW; x++) if (r[y].charAt(x) == '#') pm.drawPixel(ox + x, oy + y);
            umlaut[ch] = ch == 'ä' || ch == 'ö' || ch == 'ü';
            if (umlaut[ch]) { pm.drawPixel(ox + 1, oy - 2); pm.drawPixel(ox + 3, oy - 2); }
        }
        // weisser Block (für Kästen) in der letzten Zelle
        int wi = n, wx = (wi % COLS) * CW, wy = (wi / COLS) * CH;
        for (int y = 0; y < 3; y++) for (int x = 0; x < 3; x++) pm.drawPixel(wx + 2 + x, wy + 2 + y);
        tex = new Texture(new com.badlogic.gdx.graphics.glutils.PixmapTextureData(pm, null, false, false, true));
        tex.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        pixmap = pm; // bleibt fuer managed Texture (GL-Kontext-Wiederherstellung)
        for (int i = 0; i < n; i++) {
            char ch = G[i * 2].charAt(0);
            reg[ch] = new TextureRegion(tex, (i % COLS) * CW, (i / COLS) * CH, GW, GH + ACC);
        }
        white = new TextureRegion(tex, wx + 3, wy + 3, 1, 1);
        // Gross/klein Zuordnung
        for (char c = 'a'; c <= 'z'; c++) reg[c] = reg[c - 32];
        reg['Ä'] = reg['ä']; reg['Ö'] = reg['ö']; reg['Ü'] = reg['ü'];
        umlaut['Ä'] = umlaut['Ö'] = umlaut['Ü'] = true;
    }

    /** Die sieben Zeilen eines Zeichens, auch für Leuchtschriften in der Welt. */
    public static String[] muster(char c) { return c < 256 ? MUSTER[c] : null; }
    public static boolean punkte(char c) { return "äöüÄÖÜ".indexOf(c) >= 0; }
    private static final String[][] MUSTER = new String[256][];
    static { for (int i = 0; i < G.length; i += 2) MUSTER[G[i].charAt(0)] = G[i + 1].split("/"); for (char c = 'a'; c <= 'z'; c++) MUSTER[c] = MUSTER[c - 32]; MUSTER['Ä'] = MUSTER['ä']; MUSTER['Ö'] = MUSTER['ö']; MUSTER['Ü'] = MUSTER['ü']; }

    public Texture textur() { return tex; }
    public TextureRegion weiss() { return white; }
    public TextureRegion zeichen(char c) { return c < 256 ? reg[c] : null; }

    /** Pixelgrösse (ganzzahlig, damit scharf). */
    public static int px(float scale, float sizeMul) { return Math.max(1, Math.round(scale * 1.5f * sizeMul)); }

    public float width(String s, int px) {
        int n = s.length();
        return n == 0 ? 0 : (n * ADV - 1) * px;
    }

    public float height(int px) { return GH * px; }

    /** Zeichnet Text ohne Schatten. x = linke Kante, y = Oberkante. Batch muss laufen. */
    public void draw(SpriteBatch b, String s, float x, float y, int px, Color c, float alpha) {
        b.setColor(c.r, c.g, c.b, c.a * alpha);
        float cx = x;
        float top = y;
        for (int i = 0, n = s.length(); i < n; i++) {
            char ch = s.charAt(i);
            if (ch < 256) {
                TextureRegion r = reg[ch];
                if (r != null) {
                    // Region enthält ACC Zeilen oben; Zeichenkörper beginnt darunter
                    b.draw(r, cx, top - GH * px, GW * px, (GH + ACC) * px);
                }
            }
            cx += ADV * px;
        }
    }

    /** Gefülltes Rechteck mit dem Batch (für Kästen im selben Batch-Durchlauf). */
    public void rect(SpriteBatch b, float x, float y, float w, float h, Color c, float a) {
        b.setColor(c.r, c.g, c.b, a);
        b.draw(white, x, y, w, h);
    }

    @Override
    public void dispose() { if (tex != null) tex.dispose(); if (pixmap != null) { pixmap.dispose(); pixmap = null; } }
}
