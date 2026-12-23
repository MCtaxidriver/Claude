package ch.blockcity;

import org.junit.jupiter.api.Test;
import static ch.blockcity.entity.Character.sturzSchaden;
import static org.junit.jupiter.api.Assertions.*;

class SturzTest {
    @Test void einStockTutNichtWehEinHochhausSchon() {
        assertEquals(0f, sturzSchaden(1.1f));  // Sprung
        assertEquals(0f, sturzSchaden(3f));    // ein Stockwerk
        assertTrue(sturzSchaden(6f) > 0.05f && sturzSchaden(6f) < 0.25f);
        assertTrue(sturzSchaden(12f) < 1f);
        assertEquals(1f, sturzSchaden(20f), 0.001f);
        assertEquals(1f, sturzSchaden(60f), 0.001f);
        for (float h = 4.6f; h < 25; h += 0.2f) assertTrue(sturzSchaden(h + 0.2f) >= sturzSchaden(h));
    }
}
