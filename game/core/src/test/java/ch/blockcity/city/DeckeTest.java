package ch.blockcity.city;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class DeckeTest {
    /** Mit dem Jetpack stosse ich unter einem Vordach den Kopf an und werde nicht hinausgeschoben. */
    @Test void kopfFindetDieUnterkante() {
        CityMap m = new CityMap();
        m.fest(100, 60, 100, 110, 60.4f, 110);
        assertEquals(60, m.decke(105, 105, 59.8f, 60.2f, .35f), .001f);
        assertEquals(Float.MAX_VALUE, m.decke(105, 105, 58, 59, .35f), "noch zu tief");
        assertEquals(Float.MAX_VALUE, m.decke(105, 105, 62, 63, .35f), "schon darüber");
        assertEquals(Float.MAX_VALUE, m.decke(120, 105, 59.8f, 60.2f, .35f), "daneben");
    }
}
