package ch.blockcity;

import ch.blockcity.city.*;
import ch.blockcity.innen.*;
import com.badlogic.gdx.math.Vector3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Möbel sind fest, stehen aber weder in einer Fahrspur noch vor einer Haustür. */
class StrassenbildTest {
    static CityMap m;
    @BeforeAll static void karte() { m = new CityGenerator(20261215L).generate(); m.tueren = new Tueren(m); Gelaende.anwenden(m); }

    @Test void spurenSindFreiFuerMeinenWagen() {
        RoadNetwork r = m.roads;
        int n = 0, fehler = 0; long t0 = System.nanoTime(), lang = 0;
        StringBuilder wo = new StringBuilder();
        var nor = new Vector3();
        float[] t = new float[2];
        for (int e = 0; e < r.edgeCount; e++) for (int i = r.ePt0[e]; i < r.ePt0[e] + r.ePtN[e]; i++) {
            Gelaender.tangente(r, e, i, t);
            for (int s = -1; s <= 1; s += 2) {
                float o = r.eWidth[e] * .25f * s, x = r.ptX[i] - t[1] * o, z = r.ptZ[i] + t[0] * o;
                var p = new Vector3(x, m.boden(x, z), z);
                n++;
                float yaw = (float) Math.atan2(t[0], t[1]);
                if (Float.isNaN(m.resolveWagen(p, yaw, 4.4f, 1.9f, x, z, false, nor))) {
                    long a = System.nanoTime();
                    boolean frei = Float.isNaN(m.resolveWagen(p, yaw, 4.4f, 1.9f, x, z, true, nor));
                    lang = Math.max(lang, System.nanoTime() - a);
                    if (!frei) { fehler++; m.koerper().zeige(x, z, 6); if (fehler < 25) wo.append(String.format(" %.1f,%.1f", x / 8, z / 8)); }
                }
            }
        }
        System.out.println("PRUEF Spuren " + n + ", Möbel im Weg " + fehler + wo + ", " + (System.nanoTime() - t0) / 1000000 + " ms");
        assertEquals(0, fehler, wo.toString());
    }

    @Test void vorJederTuerIstPlatz() {
        int n = 0, fehler = 0;
        StringBuilder wo = new StringBuilder();
        for (Tuer t : m.tueren.nachHaus) {
            if (t == null) continue;
            n++;
            for (float d = .8f; d < 2.5f; d += .4f) {
                float x = t.x - t.nx * d, z = t.z - t.nz * d;
                var p = new Vector3(x, m.boden(x, z), z);
                m.ich = p;
                if (m.resolveCircle(p, .35f, null)) { fehler++; m.koerper().zeige(x, z, 1.5f); System.out.println("PRUEF Tür " + t.haus.name + " " + t.haus.x0 + "," + t.haus.z0 + ".." + t.haus.x1 + "," + t.haus.z1 + " n " + t.nx + "," + t.nz + " bei " + t.x + "," + t.z + " Nachbar " + m.buildingId[CityMap.idx(CityMap.cellOf(x), CityMap.cellOf(z))]); if (fehler < 25) wo.append(String.format(" %.1f,%.1f(%.1f)", x / 8, z / 8, d)); break; }
            }
        }
        System.out.println("PRUEF Türen " + n + ", verstellt " + fehler + wo);
        assertEquals(0, fehler, wo.toString());
    }

    @Test void ladenEinerGegendGehtSchnell() {
        m.koerperNeu(); m.koerper();
        long max = 0, summe = 0; int k = 0;
        for (int z = 8; z < 768; z += 16) for (int x = 8; x < 768; x += 16) {
            long a = System.nanoTime(); m.oben(x * 8, z * 8, 0); long d = System.nanoTime() - a;
            if (k++ > 200) max = Math.max(max, d); summe += d;
        }
        System.out.printf("PRUEF Möbel ganze Karte %d ms, längster Schritt %.1f ms%n", summe / 1000000, max / 1e6);
    }
}
