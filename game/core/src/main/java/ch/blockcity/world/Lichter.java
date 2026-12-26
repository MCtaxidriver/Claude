package ch.blockcity.world;

import ch.blockcity.weltraum.Bau;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.utils.Array;

/** Sammelt Leuchtendes nach Farbe. Jede Farbe strahlt auch in der Nacht als sie selbst, dazu Leuchtschrift aus Punkten. */
public final class Lichter {
    private final java.util.LinkedHashMap<Integer, Bau> nach = new java.util.LinkedHashMap<>();
    public Bau von(int farbe) { return nach.computeIfAbsent(farbe, f -> new Bau()); }
    public Lichter q(int f, float x, float y, float z, float a, float b, float c) { von(f).q(f, x, y, z, a, b, c); return this; }
    public Lichter rohr(int f, float x, float y0, float z, float r0, float y1, float r1, int n) { von(f).rohr(f, x, y0, z, r0, y1, r1, n); return this; }
    public Array<ModelInstance> fertig() {
        Array<ModelInstance> a = new Array<>();
        for (var e : nach.entrySet()) { int f = e.getKey(); a.add(new ModelInstance(e.getValue().modell(Bau.leuchten((f >> 16 & 255) / 330f, (f >> 8 & 255) / 330f, (f & 255) / 330f)))); }
        return a;
    }
    private static final String[] ZEICHEN = {"A010101111101101", "B110101110101110", "C011100100100011", "D110101101101110", "E111100110100111", "F111100110100100", "G011100101101011", "H101101111101101", "I111010010010111", "J001001001101010", "K101101110101101", "L100100100100111", "M101111111101101", "N110101101101101",
            "O010101101101010", "P110101110100100", "Q010101101110011", "R110101110101101", "S011100010001110", "T111010010010010", "U101101101101111", "V101101101101010", "W101101111111101", "X101101010101101", "Y101101010010010", "Z111001010100111", "Ä101000111101101", "Ö101010101101010", "Ü101000101101111",
            "0111101101101111", "1010110010010111", "2110001010100111", "3110001010001110", "4101101111001001", "5111100110001110", "6011100111101111", "7111001010010010", "8111101111101111", "9111101111001110", ".000000000000010", "-000000111000000", "!010010010000010"};
    /** Leuchtschrift, von beiden Seiten lesbar. y ist die Unterkante, g die Grösse eines Punktes. */
    public void schrift(String s, float x, float y, float z, float g, int farbe) { schrift(s, x, y, z, g, farbe, -1, 1); }
    /** Nur auf der Seite gegen Norden (kleineres z), für Tafeln und Wände. */
    public void tafel(String s, float x, float y, float z, float g, int farbe) { schrift(s, x, y, z, g, farbe, -1, -1); }
    private void schrift(String s, float x, float y, float z, float g, int farbe, int von, int bis) {
        Bau b = von(farbe);
        for (int seite = von; seite <= bis; seite += 2) {
            float q = x - seite * (s.length() * 4 - 1) * g / 2 + seite * g / 2;
            for (char c : s.toCharArray()) { for (String a : ZEICHEN) if (a.charAt(0) == c) for (int i = 0; i < 15; i++) if (a.charAt(i + 1) == '1') b.q(farbe, q + seite * (i % 3) * g, y + (4 - i / 3) * g, z + (seite > 0 ? .08f : -.08f), g * .92f, g * .92f, .08f); q += seite * 4 * g; }
        }
    }
}
