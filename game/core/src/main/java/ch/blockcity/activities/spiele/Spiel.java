package ch.blockcity.activities.spiele;

import java.util.Random;

/**
 * Regeln eines Handyspiels ohne jede Grafik, darum kann ich sie mit JUnit testen. Das Spielfeld ist immer 100 Einheiten
 * hoch und {@link #breite} Einheiten breit, y zeigt nach oben. Berührungen kommen in denselben Einheiten an.
 */
public abstract class Spiel {
    public static final int START = 0, LAUF = 1, PAUSE = 2, ENDE = 3;
    /** Zustand im Rahmen. Die Regeln laufen nur in LAUF. */
    public int zustand = START;
    public int punkte, rekord;
    /** Die Runde ist vorbei, {@link #grund} sagt warum. */
    public boolean aus;
    public String grund = "";
    public float breite = 160;
    final Random z = new Random();
    /** Nächster Ton für den Rahmen, null heisst Ruhe. */
    String ton;
    float tonLaut, tonHoehe;

    /** Kurzer Schlüssel für den gespeicherten Rekord. */
    abstract String id();
    public abstract String titel();
    abstract String[] anleitung();
    /** Neue Runde. */
    abstract void neu();
    abstract void schritt(float dt);

    /** Ich lege hier Raster und Tasten fest, sobald ich die Breite kenne. */
    void masse(float b) { breite = b; }
    void runter(float x, float y, int finger) { }
    void gezogen(float x, float y, int finger) { }
    void los(float x, float y, int finger) { }
    /** Laufspiele nutzen die ganze Breite und bekommen die Punkte oben statt in der Seitenleiste. */
    boolean breit() { return false; }
    /** Stufe für die Seitenleiste. */
    int stufe() { return 1; }

    final void ton(String name, float laut, float hoehe) { ton = name; tonLaut = laut; tonHoehe = hoehe; }

    final void vorbei(String warum) {
        if (aus) return;
        aus = true; grund = warum;
        ton("fail", 0.5f, 1f);
    }

    static boolean drin(float[] r, float x, float y) { return x >= r[0] && y >= r[1] && x <= r[0] + r[2] && y <= r[1] + r[3]; }
    static void setze(float[] r, float x, float y, float w, float h) { r[0] = x; r[1] = y; r[2] = w; r[3] = h; }
}
