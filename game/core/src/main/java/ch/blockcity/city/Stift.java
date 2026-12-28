package ch.blockcity.city;

/**
 * Womit ich Häuser baue. Der Renderer macht aus jedem Aufruf Dreiecke, {@link Koerper} macht daraus feste Körper.
 * So lesen Bild und Kollision dieselben Zahlen.
 */
public interface Stift {
    void farbe(float r, float g, float b);
    /** Farbe einer Hauswand. Aus der Ferne malt der Shader dort Fenster hin. */
    default void hauswand(float r, float g, float b) { farbe(r, g, b); }
    /** Quader um seine Mitte. Der Renderer spart davon die Haustür aus. */
    void box(float cx, float cy, float cz, float w, float h, float d);
    /** Quader ohne Rücksicht auf Türen. */
    void roh(float cx, float cy, float cz, float w, float h, float d);
    /** Quader ohne Unterseite. */
    void huelle(float cx, float cy, float cz, float w, float h, float d);
    /** Flache Dachplatte, auf die ich einfach hinaufsteige. */
    default void platte(float cx, float cy, float cz, float w, float h, float d) { huelle(cx, cy, cz, w, h, d); }
    /** Satteldach. laengs: Der First läuft in X-Richtung. */
    void giebel(float cx, float y, float cz, float w, float h, float d, boolean laengs);
    /** Kegelstumpf mit eckigem Grundriss, a und b sind halbe Breite und Tiefe. */
    void stumpf(float x, float z, float a, float b, float y, float nx, float nz, float na, float nb, float ny);
    void flat(float x0, float z0, float x1, float z1, float y);
    void rotor(float x, float y, float z, float dx, float dy);

    /** Wie fest sind die nächsten Teile? FEST gilt für alle, LEICHT nur für mich und meinen Wagen, durch WEICH läuft man hindurch. */
    int FEST = 0, LEICHT = 1, WEICH = 2;
    default void art(int art) { }
    /** Baum in dieser Zelle. Seinen Stamm kennt die Karte selber. */
    default void baum(int x, int z) { }
}
