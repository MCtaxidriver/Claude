package ch.blockcity.innen;

import ch.blockcity.city.CityMap;

/** Eingang eines Gebäudes. (x,z) liegt mitten in der Türöffnung auf der Fassade, (nx,nz) zeigt ins Haus. */
public final class Tuer {
    /** Dicke der Aussenwand in Metern. */
    public static final float WAND = 0.35f;
    public int nr;
    public CityMap.Building haus;
    public int nx, nz, tx, tz;
    public float x, z;
    /** Umriss des Baukörpers. Bei Turmbauten ist er kleiner als die belegten Zellen. */
    public float x0, z0, x1, z1;
    public float breite = 1.6f, hoehe = 2.4f;
    /** So weit steht der Türrahmen vor der Fassade. */
    public float vor = 0.3f;
    /** Bodenhöhe des Raums und Stockwerk. Oben ist diese Tür der Lift oder das Treppenhaus, unten zeigt auf die Haustür. */
    public float basis;
    public int stock;
    public Tuer unten;
    /** Aufschrift über der Tür, vom Schildermaler zwischengespeichert. */
    String schild;
    boolean markise;
    public boolean lift;
    public Vorlage vorlage;
    public CityMap.PointOfInterest ort;
    /** Tiefe des Raums hinter dieser Tür. 0 = die Vorlage bestimmt sie. */
    public float raumTiefe;
    /** Treppenhaus des Hauses, im Erdgeschoss über {@link Treppenhaus#fuer} gesucht. */
    public Treppenhaus treppe;
    boolean treppeGesucht;
    public int rahmen = 0x4a3524, blatt = 0x7a5030;

    public float weltX(float u, float v) { return x + u * tx + (v + WAND) * nx; }
    public float weltZ(float u, float v) { return z + u * tz + (v + WAND) * nz; }
    public float u(float wx, float wz) { return (wx - x) * tx + (wz - z) * tz; }
    public float v(float wx, float wz) { return (wx - x) * nx + (wz - z) * nz - WAND; }
    /** Blickrichtung für jemanden, der ins Haus schaut. */
    public float yaw() { return (float) Math.atan2(nx, nz); }
}
