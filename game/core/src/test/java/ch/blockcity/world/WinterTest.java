package ch.blockcity.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class WinterTest {
    @Test void meinKalenderStimmtMitDemVonJavaUeberein() {
        for (long t = -1000; t < 60000; t++) {
            LocalDate d = LocalDate.ofEpochDay(t);
            assertEquals(d.getMonthValue() * 100 + d.getDayOfMonth(), Winter.datum(t), d.toString());
        }
    }
}
