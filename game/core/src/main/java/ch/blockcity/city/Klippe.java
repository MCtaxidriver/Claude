package ch.blockcity.city;

import static ch.blockcity.city.CityMap.*;

/**
 * Der Falkenfelsen vor der Westküste. Die Insel fällt auf drei Seiten senkrecht ins Meer, oben steht die teuerste Villa der Karte.
 * Von der Westbrücke führt eine Rampe hinauf. Alle Masse in Zellen, die Höhe in Metern.
 */
public final class Klippe {
    /** Mitte der Hochfläche und halbe Ausdehnung. */
    public static final int X = 23, Z = 346, RX = 14, RZ = 9;
    public static final float H = 20;
    /** Rampe: von hier (unten) bis hier (oben), Strasse auf dieser Zeile. */
    private static final int UNTEN = 57, OBEN = 34, STRASSE = 341;
    /** Grundstück der Villa: erste Zelle und Zellen pro Seite. */
    public static final int LX = 19, LZ = 345, L = 8;
    private Klippe() { }

    private static float rand(int x, int z) { return ((x * 73 ^ z * 151) & 15) / 15f * .14f; }
    private static boolean fels(int x, int z) {
        float a = (x - X) / (float) RX, b = (z - Z) / (float) RZ;
        return a * a + b * b < 1 - rand(x, z) || x > X && x <= 62 && z >= STRASSE - 5 + (x * 7 % 3 == 0 ? 1 : 0) && z <= STRASSE + 6 - (x * 5 % 3 == 0 ? 1 : 0);
    }

    static void land(CityMap m) {
        for (int z = Z - RZ - 1; z <= Z + RZ + 1; z++) for (int x = 7; x <= 62; x++) {
            if (!inside(x, z) || m.tile(x, z) != WATER || !fels(x, z)) continue;
            m.tiles[idx(x, z)] = GRASS;
            m.district[idx(x, z)] = D_SUBURB;
        }
    }

    /** Vorplatz und Grundstück, sobald alle Strassen gezeichnet sind. */
    static void platz(CityMap m) {
        for (int z = STRASSE - 2; z <= LZ - 1; z++) for (int x = LX; x < LX + L + 2; x++) if (m.tile(x, z) == GRASS) m.tiles[idx(x, z)] = PLAZA;
        for (int z = LZ; z < LZ + L; z++) for (int x = LX; x < LX + L; x++) m.tiles[idx(x, z)] = HOF;
        for (int x = LX; x < LX + L; x++) m.tiles[idx(x, LZ - 1)] = EINFAHRT; // vorne offen, sonst steht dort eine Hofmauer ohne Ausgang
    }

    public static boolean auf(int x, int z) { return x >= 7 && x <= 62 && Math.abs(z - Z) <= RZ + 1; }

    /** Höhe an der Ecke (i, j), oder unter null, wenn die Ecke nicht zum Felsen gehört. */
    static float hoehe(CityMap m, int i, int j) {
        if (i < 7 || i > 62 || Math.abs(j - Z) > RZ + 2) return -1;
        for (int b = j - 1; b <= j; b++) for (int a = i - 1; a <= i; a++) if (m.tile(a, b) == WATER || m.tile(a, b) == BRIDGE) return -1;
        float t = Math.max(0, Math.min(1, (UNTEN - i) / (float) (UNTEN - OBEN)));
        return H * t * t * (3 - 2 * t);
    }
}
