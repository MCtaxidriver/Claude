package ch.blockcity.missions;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BerufeTest {
    @Test void stufenSteigen() {
        assertEquals(0, Berufe.stufeBei(0));
        assertEquals(0, Berufe.stufeBei(7));
        assertEquals(1, Berufe.stufeBei(8));
        assertEquals(5, Berufe.stufeBei(99999));
        assertEquals(Berufe.STUFE.length - 1, Berufe.stufeBei(Integer.MAX_VALUE));
    }
    @Test void alleListenGleichLang() {
        for (Object[] l : new Object[][]{Berufe.ID, Berufe.NAME, Berufe.TEXT, Berufe.LOHN}) assertEquals(Berufe.N, l.length);
        assertEquals(Berufe.N, Berufe.ICON.length);
        assertEquals(Berufe.N, Berufe.FARBE.length);
        for (int i = 0; i < Berufe.N; i++) assertEquals(i, Berufe.von(Berufe.ID[i]));
    }
}
