package ch.blockcity;

import ch.blockcity.city.*;
import ch.blockcity.innen.*;
import com.badlogic.gdx.math.Vector3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import static ch.blockcity.city.CityMap.*;
import static org.junit.jupiter.api.Assertions.*;

/** Was ich auf Dächern zeichne, muss auch fest sein: Ich laufe mit dem Bauplan über jedes Haus und stosse überall an. */
class DachTest {
    static CityMap m;

    @BeforeAll static void karte() {
        m = new CityGenerator(20261215L).generate();
        m.tueren = new Tueren(m);
        Feinschliff.anwenden(m);
        Gelaende.anwenden(m);
        m.koerperNeu();
    }

    /** Merkt sich die Quader eines Hauses. */
    static class Liste implements Stift {
        final ArrayList<float[]> k = new ArrayList<>();
        public void box(float x, float y, float z, float w, float h, float d) { k.add(new float[]{x, y, z, w, h, d}); }
        public void roh(float x, float y, float z, float w, float h, float d) { box(x, y, z, w, h, d); }
        public void huelle(float x, float y, float z, float w, float h, float d) { box(x, y, z, w, h, d); }
        public void giebel(float x, float y, float z, float w, float h, float d, boolean l) { }
        public void stumpf(float x, float z, float a, float b, float y, float nx, float nz, float na, float nb, float ny) { }
        public void farbe(float r, float g, float b) { }
        public void flat(float a, float b, float c, float d, float y) { }
        public void rotor(float x, float y, float z, float dx, float dy) { }
    }

    @Test void aufbautenHaltenMichAufUndTragenMich() {
        var l = new Liste();
        var plan = new Bauplan(l);
        var p = new Vector3();
        int n = 0, niedrig = 0;
        for (var b : m.buildings) {
            if (b.weg) continue;
            l.k.clear(); plan.dach(b); plan.tafel(b);
            for (float[] k : l.k) {
                float unten = k[1] - k[4] / 2, oben = k[1] + k[4] / 2;
                if (unten < b.height + 2 && !"Stadion".equals(b.name)) { // steht auf dem Dach
                    float y = Math.max(unten, b.height + .6f);
                    if (oben - y < .5f) continue;
                    for (int s = 0; s < 4; s++) {
                        p.set(k[0] + (s == 0 ? k[3] / 2 : s == 1 ? -k[3] / 2 : 0), y, k[2] + (s == 2 ? k[5] / 2 : s == 3 ? -k[5] / 2 : 0));
                        assertTrue(m.resolveCircle(p, .35f, null), "durchlässig: " + b.name + " " + b.x0 + "," + b.z0);
                    }
                    n++;
                    if (oben - b.height - .6f < 1.06f + Koerper.STUFE) niedrig++;
                }
                float o = m.oben(k[0], k[2], oben + 20);
                assertTrue(o >= oben - .01f, "kein Halt: " + b.name + " " + b.x0 + "," + b.z0 + " " + o + " statt " + oben);
                // Eine Kugel von oben und eine von der Seite bleiben stecken
                float t = m.raycast(p.set(k[0], oben + 5, k[2]), new Vector3(0, -1, 0), 20);
                assertTrue(t <= 5.01f, "Kugel fällt durch " + b.x0 + "," + b.z0);
                t = m.raycast(p.set(k[0] + k[3] / 2 + 1, Math.min(oben - .1f, k[1]), k[2]), new Vector3(-1, 0, 0), 20);
                assertTrue(t <= 1.31f, "Kugel fliegt durch " + b.x0 + "," + b.z0 + " " + t);
            }
        }
        System.out.println("Aufbauten " + n + ", davon niedrig " + niedrig);
        assertTrue(n > 1500 && niedrig > 300);
    }

    @Test void daecherTragenWoIchSieZeichneUndTerrassenSindFrei() {
        int stufen = 0;
        for (var b : m.buildings) {
            if (b.weg || b.name != null || b.kind != D_DOWNTOWN) continue;
            float[][] s = Stockwerke.stufen(b);
            float mz = (b.z0 + b.z1) * 4 + 1.7f;
            for (int i = 0; i + 1 < s.length; i++) {
                float x = b.x0 * CELL + (s[i][0] + .3f + s[i + 1][0]) / 2; // auf dem Absatz
                assertEquals(s[i][2] + .6f, m.oben(x, mz, s[i][2] + .6f), .01f);
                assertEquals(s[i][2] + .6f, m.oben(x, mz, b.height + 9), .01f, "unsichtbares Dach über dem Absatz");
                var p = new Vector3(x, s[i][2] + .6f, mz);
                if (s[i + 1][0] - s[i][0] > .8f) assertFalse(m.resolveCircle(p, .35f, null) && Math.abs(p.x - x) > .5f, "unsichtbare Wand");
                stufen++;
            }
        }
        assertTrue(stufen > 50, "" + stufen);
    }

    /** Lift, Heli und Geschichte setzen mich auf die Dachmitte. Dort darf ich nie in einem Kasten stecken. */
    @Test void ankunftAufDemDachIstFrei() {
        int n = 0;
        for (var t : m.tueren.alle) {
            if (!Stockwerke.dach(t)) continue;
            n++;
            var b = t.haus;
            m.lifthaus = t.nr;
            float h = b.height + .6f, hx = (b.x1 - b.x0) * CELL / 2, hz = (b.z1 - b.z0) * CELL / 2, x = Stockwerke.dachX(t) + Math.min(3, hx - 1), z = Stockwerke.dachZ(t) + Math.min(2.5f, hz - 1);
            var p = new Vector3(x, h, z);
            for (int i = 0; i < 3; i++) m.resolveCircle(p, .35f, null);
            assertFalse(m.resolveCircle(p, .34f, null), "eingeklemmt " + b.x0 + "," + b.z0);
            assertEquals(h, m.oben(p.x, p.z, b.height), .01f, "nicht auf dem Dach " + b.x0 + "," + b.z0);
            if (Math.min(hx, hz) >= 12) { // Landeplatz der Geschichte
                m.lifthaus = -1;
                p.set(Stockwerke.dachX(t), h, Stockwerke.dachZ(t));
                assertFalse(m.resolveCircle(p, 2.4f, null), "Heli stösst an " + b.x0 + "," + b.z0);
            }
            m.lifthaus = -1;
        }
        assertTrue(n > 200, "" + n);
    }

    @Test void ichKommeZuFussNichtInHaeuser() {
        var p = new Vector3();
        for (var b : m.buildings) {
            if (b.weg || m.schmal(b) || b.name != null) continue;
            p.set((b.x0 + b.x1) * 4, 0, b.z0 * CELL + .1f);
            assertTrue(m.resolveCircle(p, .35f, null));
            assertEquals(b.z0 * CELL - .35f, p.z, .02f);
        }
    }
}
