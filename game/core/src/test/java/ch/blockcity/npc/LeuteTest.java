package ch.blockcity.npc;

import static org.junit.jupiter.api.Assertions.*;

import ch.blockcity.city.CityMap;
import ch.blockcity.innen.Vorlage;
import java.util.EnumMap;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** Prüft Tagesablauf, Kleiderschrank und Sprüche ohne Grafik. */
public class LeuteTest {
    private static EnumMap<Rolle, Integer> ziehen(byte gebiet, byte boden, float h, boolean regen) {
        EnumMap<Rolle, Integer> n = new EnumMap<>(Rolle.class);
        Random r = new Random(3);
        for (int i = 0; i < 3000; i++) n.merge(Tageslauf.rolle(gebiet, boden, h, regen, r), 1, Integer::sum);
        return n;
    }
    private static int z(EnumMap<Rolle, Integer> n, Rolle r) { return n.getOrDefault(r, 0); }

    @Test public void strasseIstMorgensVollUndNachtsLeer() {
        assertTrue(Tageslauf.menge(7.5f, false) > 0.9f);
        assertTrue(Tageslauf.menge(12.3f, false) > 0.9f);
        assertTrue(Tageslauf.menge(3f, false) < 0.2f);
        assertTrue(Tageslauf.menge(12f, true) < Tageslauf.menge(12f, false));
        for (float h = 0; h <= 24; h += 0.1f) { float m = Tageslauf.menge(h, false); assertTrue(m > 0.05f && m <= 1f, "Uhrzeit " + h); }
        assertEquals(Tageslauf.menge(0f, false), Tageslauf.menge(24f, false), 0.01f);
    }

    @Test public void nachtsSindKeineKinderUnterwegs() {
        for (float h : new float[]{0f, 3f, 5.5f, 6.9f, 20f, 22f, 23.9f})
            for (byte g = 0; g <= CityMap.D_BRACHE; g++) for (byte t : new byte[]{CityMap.SIDEWALK, CityMap.PARK, CityMap.BEACH, CityMap.GRASS})
                assertEquals(0, z(ziehen(g, t, h, false), Rolle.KIND), "Uhrzeit " + h + " Gebiet " + g);
        assertTrue(z(ziehen(CityMap.D_RESIDENTIAL, CityMap.SIDEWALK, 16f, false), Rolle.KIND) > 100);
    }

    @Test public void jederOrtHatSeineLeute() {
        assertTrue(z(ziehen(CityMap.D_ACKER, CityMap.GRASS, 10, false), Rolle.BAUER) > 1000);
        assertTrue(z(ziehen(CityMap.D_FOREST, CityMap.GRASS, 10, false), Rolle.WANDERER) > 1000);
        assertTrue(z(ziehen(CityMap.D_BEACH, CityMap.BEACH, 14, false), Rolle.STRAND) > 1000);
        assertEquals(0, z(ziehen(CityMap.D_BEACH, CityMap.BEACH, 14, true), Rolle.STRAND), "Im Regen liegt niemand am Strand");
        assertTrue(z(ziehen(CityMap.D_INDUSTRIAL, CityMap.SIDEWALK, 10, false), Rolle.BAU) > 500);
        assertTrue(z(ziehen(CityMap.D_DOWNTOWN, CityMap.SIDEWALK, 8, false), Rolle.BUERO) > 3 * z(ziehen(CityMap.D_DOWNTOWN, CityMap.SIDEWALK, 22, false), Rolle.BUERO));
        for (byte g = 0; g <= CityMap.D_BRACHE; g++) for (Rolle r : new Rolle[]{Rolle.POLIZIST, Rolle.RAEUBER, Rolle.WACHE, Rolle.HAEFTLING}) assertEquals(0, z(ziehen(g, CityMap.SIDEWALK, 12, false), r));
    }

    @Test public void abendsLockenDieBars() {
        assertTrue(Tageslauf.tuerLust(Vorlage.BAR, Rolle.PASSANT, 21) > Tageslauf.tuerLust(Vorlage.BAR, Rolle.PASSANT, 10));
        assertTrue(Tageslauf.tuerLust(Vorlage.BUERO, Rolle.BUERO, 7.5f) > Tageslauf.tuerLust(Vorlage.BUERO, Rolle.BUERO, 21));
        for (Vorlage v : Vorlage.values()) for (Rolle r : Rolle.values()) for (int h = 0; h < 24; h++) { float l = Tageslauf.tuerLust(v, r, h); assertTrue(l >= 0 && l <= 1); }
    }

    @Test public void regenZiehtDieJackeAn() {
        Random r = new Random(1);
        for (int i = 0; i < 200; i++) {
            assertTrue(Aussehen.warm(Tageslauf.variante(Rolle.PASSANT, 12, true, r)));
            assertTrue(Aussehen.warm(Tageslauf.variante(Rolle.PASSANT, 23, false, r)));
        }
        for (int nr = 1; nr < Rolle.PASSANT.varianten; nr += 2) assertTrue(Aussehen.kleid(Rolle.PASSANT, nr).jacke >= 0);
    }

    @Test public void nurKinderSindKinder() {
        for (Rolle rolle : Rolle.values()) for (int nr = 0; nr < rolle.varianten; nr++) {
            Aussehen.Kleid k = Aussehen.kleid(rolle, nr);
            assertEquals(rolle == Rolle.KIND, k.kind, rolle + " " + nr);
            if (k.kind) { assertTrue(k.groesse <= 0.72f); assertFalse(k.oben_ohne); assertEquals(0, k.bart); }
            else assertTrue(k.groesse >= 0.8f, rolle + " " + nr + " ist " + k.groesse);
        }
    }

    @Test public void jedesAussehenPasstInDieTabelle() {
        for (Rolle rolle : Rolle.values()) for (int nr = 0; nr < rolle.varianten; nr++) {
            int q = Aussehen.zaehleQuader(Aussehen.kleid(rolle, nr));
            assertTrue(q <= Aussehen.MAX_QUADER, rolle + " " + nr + " braucht " + q);
        }
    }

    @Test public void spruecheSindKurzUndLesbar() {
        String[] zeilen = new String[4];
        int zahl = 0;
        for (Sprueche.Anlass a : Sprueche.Anlass.values()) {
            String[] alle = Sprueche.alle(a);
            assertNotNull(alle, "Keine Sprüche für " + a);
            for (String s : alle) {
                zahl++;
                assertTrue(s.length() <= 60, s);
                assertFalse(s.contains("ß"), s);
                for (char c : s.toCharArray()) assertTrue(c < 128 || "äöüÄÖÜ".indexOf(c) >= 0, s);
                int n = Sprechblasen.umbruch(s, zeilen);
                StringBuilder b = new StringBuilder();
                for (int i = 0; i < n; i++) { assertTrue(zeilen[i].length() <= 22, s); b.append(i > 0 ? " " : "").append(zeilen[i]); }
                assertEquals(s, b.toString());
            }
        }
        assertTrue(zahl >= 150, "Nur " + zahl);
    }

    @Test public void derselbeSpruchKommtNieZweimalHintereinander() {
        Random r = new Random(5);
        String vorher = "";
        for (int i = 0; i < 300; i++) { String s = Sprueche.fuer(Sprueche.Anlass.GRUSS, r); assertNotEquals(vorher, s); vorher = s; }
    }
}
