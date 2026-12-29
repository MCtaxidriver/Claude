package ch.blockcity.economy;

import ch.blockcity.firma.Firma;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Hält die Geldquellen im Rahmen: stark darf sein, von allein ins Endlose wachsen nicht. */
class BilanzTest {
    private static int[] tabelle(Class<?> c, String n) throws Exception { var f = c.getDeclaredField(n); f.setAccessible(true); return (int[]) f.get(null); }
    /** Jede Stufe ist frühestens nach min und spätestens nach max Minuten bezahlt, und jede höhere dauert länger als die vorige. */
    private static void rueckzahlung(int[] ertrag, int[] preis, double mal, int min, int max) {
        double vor = 0; for (int i = 2; i < ertrag.length; i++) { double t = preis[i] / ((ertrag[i] - ertrag[i - 1]) * mal); assertTrue(t >= min && t <= max, "Stufe " + i + ": " + t); assertTrue(t > vor, "Stufe " + i); vor = t; }
    }
    @Test void firma() throws Exception { int[] g = tabelle(Firma.class, "GEWINN"); rueckzahlung(g, tabelle(Firma.class, "AUSBAU"), 1, 20, 130); assertTrue(g[Firma.STUFEN] <= 50000); }
    @Test void keller() throws Exception { Class<?> k = ch.blockcity.betrieb.Hinterzimmer.class; int[] g = tabelle(k, "WERT"); rueckzahlung(g, tabelle(k, "AUSBAU"), 2.4, 12, 90); assertTrue(g[g.length - 1] * 3.6 < 55000); }
}
