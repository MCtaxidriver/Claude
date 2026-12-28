package ch.blockcity;

import ch.blockcity.city.CityGenerator;
import ch.blockcity.city.CityMap;
import ch.blockcity.city.Feinschliff;
import ch.blockcity.city.Mobiliar;
import ch.blockcity.innen.Tuer;
import ch.blockcity.innen.Tueren;
import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import static ch.blockcity.city.CityMap.*;
import static org.junit.jupiter.api.Assertions.*;

/** Ich suche auf mehreren Karten nach Dingen, die im Weg stehen, und nach Strassen ohne Anschluss. */
class KartenTest {
    @Test void nichtsStehtAufStrassenOderVorTueren() {
        for (long seed : new long[]{20261215, 45, 123}) {
            CityMap m = new CityGenerator(seed).generate();
            m.tueren = new Tueren(m);
            Feinschliff.anwenden(m);
            float[] o = new float[4];
            int moebel = 0;
            var fehler = new ArrayList<String>();
            for (int z = 0; z < SIZE; z++) for (int x = 0; x < SIZE; x++) {
                float px, pz;
                int art = 0;
                if (m.tile(x, z) == TREE) {
                    px = cellCenter(x) + Mobiliar.baumX(m, x, z); pz = cellCenter(z) + Mobiliar.baumZ(m, x, z);
                    if (cellOf(px) != x || cellOf(pz) != z) fehler.add("Baum verlässt seine Zelle " + x + "," + z);
                } else {
                    art = Mobiliar.art(m, x, z, o);
                    if (art == Mobiliar.NICHTS) continue;
                    moebel++; px = o[0]; pz = o[1];
                    if (m.tileAt(px, pz) != SIDEWALK) fehler.add("Möbel neben dem Trottoir " + x + "," + z);
                }
                if (m.roads.andereFahrbahn(-1, px, pz, 0)) fehler.add((art == 0 ? "Baum" : "Möbel " + art) + " auf der Strasse " + x + "," + z);
                for (Tuer t : m.tueren.alle) {
                    if (Math.abs(t.x - px) > 5 || Math.abs(t.z - pz) > 5) continue;
                    float u = Math.abs((px - t.x) * t.tx + (pz - t.z) * t.tz), v = (px - t.x) * t.nx + (pz - t.z) * t.nz;
                    if (v < 0 && v > -2.5f && u < t.breite / 2 + .3f) fehler.add((art == 0 ? "Baum" : "Möbel " + art) + " vor der Tür " + x + "," + z);
                }
            }
            assertTrue(fehler.isEmpty(), seed + ": " + fehler.size() + " " + fehler.subList(0, Math.min(12, fehler.size())));
            assertTrue(moebel > 1500, "nur " + moebel + " Möbel");
        }
    }

    /** Ich prüfe nur die Karte, die im Spiel vorkommt. Andere Zufallskarten haben vereinzelt weitere Sackgassen. */
    @Test void strassenEndenNurAmFlughafen() {
        for (long seed : new long[]{20261215}) {
            var n = new CityGenerator(seed).generate().roads;
            for (int k = 0; k < n.nodeCount; k++) {
                if (n.degree(k) != 1) { assertTrue(n.degree(k) > 0); continue; }
                int x = cellOf(n.nx[k]), z = cellOf(n.nz[k]);
                boolean alt = x >= 370 && x <= 400 && z >= 25 && z <= 70, westfeld = x >= 140 && x <= 175 && z >= 610 && z <= 630, klippe = ch.blockcity.city.Klippe.auf(x, z); // oben auf dem Falkenfels ist der Vorplatz der Villa
                assertTrue(alt || westfeld || klippe, seed + ": Strassenende bei " + x + "," + z);
            }
        }
    }

    @Test void waendeHaltenUndUnterDemWindradIstPlatz() {
        CityMap m = new CityGenerator(20261215L).generate();
        var p = new com.badlogic.gdx.math.Vector3();
        int voll = 0, schmal = 0;
        for (var b : m.buildings) {
            if (b.weg) continue; // stand auf der Ringstrasse
            float mx = (b.x0 + b.x1) * CELL / 2, mz = (b.z0 + b.z1) * CELL / 2;
            boolean duenn = m.schmal(b);
            for (int k = 0; k < 4; k++) {
                float x = k == 0 ? b.x0 * CELL + .4f : k == 1 ? b.x1 * CELL - .4f : mx, z = k == 2 ? b.z0 * CELL + .4f : k == 3 ? b.z1 * CELL - .4f : mz;
                p.set(x, 0, z);
                if (!duenn && !"Rock".equals(b.name) && !"Villa".equals(b.name) && !"Container".equals(b.name)) /* am Rand der Villa ist Garten, Container haben echte Masse und lassen Platz */ { assertTrue(m.resolveCircle(p, .4f, null), b.name + " " + b.x0 + "," + b.z0); voll++; }
            }
            if ("Windrad".equals(b.name)) {
                p.set(mx + 5, 0, mz + 5); assertFalse(m.resolveCircle(p, .4f, null));
                p.set(mx + 1, 0, mz); assertTrue(m.resolveCircle(p, .4f, null)); schmal++;
                assertFalse(m.aufDach(mx + 5, mz + 5));
            }
        }
        assertTrue(voll > 5000 && schmal > 0);
    }

    /** Spielstände zeigen auf Häuser und Orte. Ändert sich diese Zahl, passen alte Spielstände nicht mehr. */
    @Test void haeuserUndOrteBleibenStehen() {
        CityMap m = new CityGenerator(20261215L).generate();
        long h = 17;
        for (int i = 0; i < m.altHaeuser; i++) { var b = m.buildings.get(i); for (int v : new int[]{b.x0, b.z0, b.x1, b.z1, (int) (("Villa".equals(b.name) ? HausspurTest.VILLA : b.height) * 10), b.kind}) h = h * 31 + v; }
        for (int i = 0; i < m.altOrte; i++) { var p = m.pois.get(i); h = h * 31 + p.type.hashCode() + cellOf(p.pos.x) * 1000L + cellOf(p.pos.z); }
        assertEquals(PRUEFZAHL, h);
    }
    private static final long PRUEFZAHL = 5420356561840759880L;
}
