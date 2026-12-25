package ch.blockcity.world;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AusstellungTest {
    @Test void irrgartenHatEinenWeg() { assertTrue(new Ausstellung().loesbar()); }
}
