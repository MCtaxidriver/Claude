package ch.blockcity.innen;

/** Etwas im Raum, das ich anschauen und benutzen kann. Position und Halbmasse stehen in Weltkoordinaten. */
public final class Ding {
    public enum Art { WAFFE, VERBAND, ESSEN, AUTO, KATALOG, BOOT, FLUGZEUG, OBERTEIL, HOSE, HUT, BRILLE, STANDARD,
        KASSE, SCHALTER, HEILEN, VERTRAG, TRESOR, BUENDEL, ZELLE, TUNING, DURCHSUCHEN, SPIELEN, ZIMMER, TRAINIEREN, LIFT, ANGEBOT, FALLSCHIRM, SPIELTISCH }

    public final Art art;
    /** Waffe, Farbe, Bootstyp usw., je nach Art. */
    public int wert;
    public String typ;
    public float x, y, z, hx, hy, hz;
    /** Hier stehe ich beim Benutzen (Raumkoordinaten). */
    public float vorU, vorV;
    /** Ausrichtung eines Ausstellungsstücks in Radiant. */
    public float yaw;
    /** Grösste erlaubte Länge eines verkleinerten Modells in Metern. */
    public float mass;
    public boolean weg;

    Ding(Art art, int wert) { this.art = art; this.wert = wert; }
}
