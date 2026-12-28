package ch.blockcity;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Spielstände merken sich Häuser und Türen über ihre Nummer. Darum darf sich die Reihenfolge der Häuser nie ändern. */
class HausspurTest {
    static final float VILLA = 15; // so hoch war die Villa früher, sonst darf sich kein Haus geändert haben
    @Test void haeuserBleibenGleich() {
        var m = new ch.blockcity.city.CityGenerator(20261215).generate();
        long h = 17;
        for (int i = 0; i < m.altHaeuser; i++) { var b = m.buildings.get(i); h = h * 1000003 + b.x0 * 7L + b.z0 * 1009L + b.x1 * 31L + b.z1 * 524287L + Math.round(("Villa".equals(b.name) ? VILLA : b.height) * 10); }
        assertEquals(3157, m.altHaeuser); // neues Land hängt hinten an
        for (int i = 0; i < 3157; i++) { var b = m.buildings.get(i); org.junit.jupiter.api.Assertions.assertTrue(b.x1 <= ch.blockcity.city.CityMap.ALT && b.z1 <= ch.blockcity.city.CityMap.ALT); }
        assertEquals(-1377512298468976224L, h);
    }
}
