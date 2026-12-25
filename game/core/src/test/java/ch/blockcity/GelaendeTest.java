package ch.blockcity;

import ch.blockcity.city.*;
import org.junit.jupiter.api.*;
import static ch.blockcity.city.CityMap.*;
import static org.junit.jupiter.api.Assertions.*;

/** Ich prüfe, dass die Berge keine Häuser, Pisten oder Strassen stören. */
class GelaendeTest {
    static CityMap m;
    @BeforeAll static void karte() throws Exception {
        m = new CityGenerator(20261215L).generate();
        m.tueren = new ch.blockcity.innen.Tueren(m);
        Feinschliff.anwenden(m);
        Gelaende.anwenden(m);
        String datei = System.getenv("BLOCKCITY_HOEHEN");
        if (datei != null) try (var o = new java.io.DataOutputStream(new java.io.BufferedOutputStream(new java.io.FileOutputStream(datei)))) {
            o.write(m.tiles);
            for (int z = 0; z < SIZE; z++) for (int x = 0; x < SIZE; x++) o.writeFloat(m.gelaende.mitte(x, z));
        }
    }

    @Test void haeuserWasserUndPistenBleibenEben() {
        for (int z = 0; z < SIZE; z++) for (int x = 0; x < SIZE; x++) {
            byte t = m.tile(x, z);
            if (ch.blockcity.city.Klippe.auf(x, z)) continue; // der Falkenfels liegt 20 m hoch
            if (t == BUILDING || t == WATER || t == BRIDGE || t == RUNWAY || t == PLAZA || t == HOF) assertTrue(m.gelaende.flach(x, z), t + " bei " + x + "," + z);
        }
        for (var t : m.tueren.alle) assertEquals(0, m.boden(t.x - t.nx * 4, t.z - t.nz * 4), "Tür " + t.nr + " bei " + t.x / 8 + "," + t.z / 8);
        for (var p : m.pois) assertEquals(0, m.boden(p.pos.x, p.pos.z), p.name);
    }

    @Test void gipfelwegeSindBefahrbar() {
        assertEquals(4, m.gelaende.wege.size());
        for (int[] w : m.gelaende.wege) {
            float steil = 0, y0 = 0;
            for (int i = 0; i < w.length; i++) {
                int a = w[i] % Gelaende.N, b = w[i] / Gelaende.N;
                float y = m.gelaende.ecke(a, b);
                if (i > 0) { int c = w[i - 1] % Gelaende.N, d = w[i - 1] / Gelaende.N; steil = Math.max(steil, Math.abs(y - y0) / (8 * (float) Math.hypot(a - c, b - d))); }
                y0 = y;
            }
            System.out.printf("[WEG] %d Punkte auf %.0f m, steilste Stelle %.2f%n", w.length, y0, steil);
            assertTrue(steil < .6f, "zu steil: " + steil);
        }
    }

    @Test void strassenSindFahrbar() {
        var n = m.roads;
        float laengs = 0, quer = 0, hoch = 0;
        for (int e = 0; e < n.edgeCount; e++) for (int i = n.ePt0[e]; i < n.ePt0[e] + n.ePtN[e] - 1; i++) {
            float dx = n.ptX[i + 1] - n.ptX[i], dz = n.ptZ[i + 1] - n.ptZ[i], l = (float) Math.sqrt(dx * dx + dz * dz);
            float a = m.boden(n.ptX[i], n.ptZ[i]);
            laengs = Math.max(laengs, Math.abs(m.boden(n.ptX[i + 1], n.ptZ[i + 1]) - a) / l);
            float w = 4.2f;
            quer = Math.max(quer, Math.abs(m.boden(n.ptX[i] - dz / l * w, n.ptZ[i] + dx / l * w) - m.boden(n.ptX[i] + dz / l * w, n.ptZ[i] - dx / l * w)) / (2 * w));
            hoch = Math.max(hoch, a);
        }
        System.out.printf("[GELÄNDE] Strassen längs %.3f quer %.3f höchster Punkt %.1f m, Gipfel %.1f m bei %.0f,%.0f%n", laengs, quer, hoch, m.gelaende.gipfelH, m.gelaende.gipfelX / 8, m.gelaende.gipfelZ / 8);
        assertTrue(laengs < .2f && quer < .2f, laengs + " " + quer);
        assertTrue(hoch > 8, "Strassen bleiben flach: " + hoch);
        assertTrue(m.gelaende.gipfelH > 60, "Gipfel nur " + m.gelaende.gipfelH);
    }
}
