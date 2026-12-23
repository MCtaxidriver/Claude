package ch.blockcity.activities.spiele;

/** Aussehen eines Handyspiels. Hier steht nur das Zeichnen, die Regeln stehen in {@link Spiel}. */
abstract class Bild<S extends Spiel> {
    final S s;
    /** Laufende Zeit für kleine Bewegungen, auch in der Pause. */
    float uhr;
    private static final String[] ZAHL = new String[200];

    Bild(S spiel) { s = spiel; }
    abstract void male(Stift p);
    /** Hintergrund hinter allem, füllt die ganze Fläche. */
    abstract int grund();

    /** Kleine Zahlen ohne neue Texte pro Bild. */
    static String zahl(int n) {
        if (n < 0 || n >= ZAHL.length) return String.valueOf(n);
        if (ZAHL[n] == null) ZAHL[n] = String.valueOf(n);
        return ZAHL[n];
    }
}
