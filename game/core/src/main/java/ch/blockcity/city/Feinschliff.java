package ch.blockcity.city;

import static ch.blockcity.city.CityMap.*;

/**
 * Letzter Schritt nach allen Orten und Türen. Ich ändere hier nur Wiesen, damit kein Standort und kein Spielstand verrutscht.
 */
public final class Feinschliff {
    private Feinschliff() { }

    public static void anwenden(CityMap m) {
        int x0 = CityGenerator.AP_X0, z0 = CityGenerator.AP_Z0;
        // Zufahrt vom Strassenende auf das Vorfeld des alten Flughafens
        belag(m, x0 + 6, z0 + 32, 4, 4, VORFELD);
        // Rollwege zwischen Vorfeld und beiden Pisten
        belag(m, x0 + 10, z0 + 28, 98, 1, ROLLWEG);
        for (int x : new int[]{x0 + 15, x0 + 55}) {
            belag(m, x, z0 + 25, 1, 7, ROLLWEG);
            belag(m, x, z0 + 46, 1, 9, ROLLWEG);
        }
        belag(m, x0 + 107, z0 + 25, 1, 30, ROLLWEG);
        belag(m, x0 + 9, z0 + 25, 1, 4, ROLLWEG);
    }

    private static void belag(CityMap m, int x, int z, int w, int d, byte t) {
        for (int j = z; j < z + d; j++) for (int i = x; i < x + w; i++) if (m.tile(i, j) == GRASS) m.tiles[idx(i, j)] = t;
    }
}
