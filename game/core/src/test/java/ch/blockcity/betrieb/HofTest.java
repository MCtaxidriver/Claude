package ch.blockcity.betrieb;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** Der Hof soll ohne mich ungefähr das bringen, was im Handy steht. */
class HofTest {
    private static Hof hof(boolean gross, int stufe, int leute) { Hof h = gross ? new Hof(0, "A", 90000, 11, 9, 6) : new Hof(1, "B", 60000, 12, 8, 5); h.mein = true; h.stufe = stufe; for (int i = 0; i < 4; i++) h.da[i] = (leute >> i & 1) == 1; return h; }
    private static float proMinute(Hof h, int minuten) { int g = 0; for (int i = 0; i < 5 * 60 * 20; i++) h.lauf(100000, .05f, () -> { }); for (int i = 0; i < minuten * 60 * 20; i++) g += h.lauf(100000, .05f, () -> { }); return g / (float) minuten; }

    @Test void ertragStimmtMitAnzeige() {
        for (int art = 0; art < 2; art++) for (int stufe = 0; stufe <= 4; stufe += 2) { Hof h = hof(art == 0, stufe, 15); float g = proMinute(h, 40); System.out.println("HOF " + art + " Stufe " + stufe + ": " + g + " pro Minute, Anzeige " + h.proMinute() + ", Wert " + h.verkaufswert()); assertEquals(h.proMinute(), g, h.proMinute() * .15f); }
        for (int leute : new int[]{1, 14}) { Hof h = hof(false, 0, leute); float g = proMinute(h, 40); System.out.println("Leute " + leute + ": " + g + " Anzeige " + h.proMinute()); assertEquals(h.proMinute(), g, 60); }
    }
    @Test void ohneGeldStreiken() { Hof h = hof(false, 0, 15); for (int i = 0; i < 20 * 70; i++) h.lauf(10, .05f, () -> { }); assertTrue(h.streik); int g = 0; for (int i = 0; i < 20 * 55; i++) g += h.lauf(10, .05f, () -> { }); assertEquals(0, g); for (int i = 0; i < 20 * 30; i++) h.lauf(5000, .05f, () -> { }); assertFalse(h.streik); }
    @Test void ohneLeuteKeinGeld() { Hof h = hof(true, 4, 0); assertEquals(0, proMinute(h, 5), .01f); assertEquals(0, h.proMinute()); }
}
