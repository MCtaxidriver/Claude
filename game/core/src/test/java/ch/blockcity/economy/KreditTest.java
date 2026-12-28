package ch.blockcity.economy;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Bis 25'000 leiht die Bank einmal das Guthaben, ab 100'000 das Anderthalbfache. */
class KreditTest {
    @Test void limiteSteigtMitDemGuthaben() {
        assertEquals(500, Markt.kreditLimite(500, 500)); assertEquals(10000, Markt.kreditLimite(10000, 10000)); assertEquals(25000, Markt.kreditLimite(25000, 25000));
        assertEquals(62500 * 1.25, Markt.kreditLimite(62500, 62500), 1); assertEquals(150000, Markt.kreditLimite(100000, 100000)); assertEquals(1500000, Markt.kreditLimite(1000000, 1000000));
        assertEquals(0, Markt.kreditLimite(-5000, 20000)); int alt = 0; for (int g = 0; g < 200000; g += 500) { int n = Markt.kreditLimite(g, g); assertTrue(n >= alt); alt = n; }
    }
}
