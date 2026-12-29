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
    /** Leuchtschrift, von beiden Seiten lesbar. y ist die Unterkante, vier g sind die Breite eines Buchstabens samt Abstand. Es ist dieselbe Schrift wie in den Menüs. */
    public void schrift(String s, float x, float y, float z, float g, int farbe) { schrift(ch.blockcity.ui.Sprache.schild(s), x, y, z, g, farbe, -1, 1); }
    /** Nur auf der Seite gegen Norden (kleineres z), für Tafeln und Wände. */
    public void tafel(String s, float x, float y, float z, float g, int farbe) { schrift(ch.blockcity.ui.Sprache.schild(s), x, y, z, g, farbe, -1, -1); }
    /** Freistehende Schrift: Sie bekommt immer eine dunkle Tafel mit Rahmen, damit sie bei Tag und Nacht lesbar ist. */
    public void schild(Bau b, String s, float x, float y, float z, float g, int farbe) { s = ch.blockcity.ui.Sprache.schild(s); float w = s.length() * 4 * g + 5 * g, h = 9 * g; b.q(0x12181f, x, y + 2.4f * g, z, w, h, .14f).q(0xc8ced4, x, y + 2.4f * g + h / 2 + .03f, z, w + .1f, .08f, .2f).q(0xc8ced4, x, y + 2.4f * g - h / 2 - .03f, z, w + .1f, .08f, .2f); schrift(s, x, y, z, g, farbe, -1, 1); }
    /** Jeder Buchstabe ist flach und nur von vorn zu sehen. Früher schien die gespiegelte Rückseite durch, dann war nichts mehr zu lesen. */
    private void schrift(String s, float x, float y, float z, float g, int farbe, int von, int bis) {
        Bau b = von(farbe); b.farbe(farbe); float p = g * 2 / 3, u = y + (5 * g - 7 * p) / 2;
        for (int seite = von; seite <= bis; seite += 2) {
            float q = x - seite * (s.length() * 6 - 1) * p / 2, f = z + seite * .12f;
            for (int k = 0; k < s.length(); k++, q += seite * 6 * p) {
                char c = s.charAt(k); String[] r = ch.blockcity.ui.PixelFont.muster(c); if (r == null) continue;
                for (int j = 0; j < 7; j++) for (int i = 0; i < 5; i++) { if (r[j].charAt(i) != '#') continue; int e = i; while (e < 5 && r[j].charAt(e) == '#') e++; strich(b, q + seite * i * p, q + seite * e * p, u + (6 - j) * p, p, f, seite); i = e; }
                if (ch.blockcity.ui.PixelFont.punkte(c)) for (int i = 1; i < 5; i += 2) strich(b, q + seite * i * p, q + seite * (i + 1) * p, u + 7.6f * p, p, f, seite);
            }
        }
    }
    private static void strich(Bau b, float x0, float x1, float y, float p, float z, int seite) { b.viereck(x0, y, z, x1, y, z, x1, y + p * 1.02f, z, x0, y + p * 1.02f, z); }
}
