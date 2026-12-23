package ch.blockcity;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Spielstände merken sich Häuser und Türen über ihre Nummer. Darum darf sich die Reihenfolge der Häuser nie ändern. */
class HausspurTest {
    @Test void haeuserBleibenGleich() {
        var m = new ch.blockcity.city.CityGenerator(20261215).generate();
        long h = 17;
        for (var b : m.buildings) h = h * 1000003 + b.x0 * 7L + b.z0 * 1009L + b.x1 * 31L + b.z1 * 524287L + Math.round(b.height * 10);
        assertEquals(3157, m.buildings.size);
        assertEquals(-1377512298468976224L, h);
    }
}
