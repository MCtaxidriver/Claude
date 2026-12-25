package ch.blockcity;

import ch.blockcity.city.*;
import com.badlogic.gdx.math.Vector3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static ch.blockcity.city.CityMap.*;
import static org.junit.jupiter.api.Assertions.*;

/** Autos und Leute bleiben an jedem Geländer stehen, genau dort, wo ich es zeichne. Der Verkehr kommt ungestört durch. */
class BrueckenTest {
    static CityMap m;
    @BeforeAll static void karte() { m = new CityGenerator(20261215L).generate(); m.tueren = new ch.blockcity.innen.Tueren(m); Gelaende.anwenden(m); }

    /** Wie weit ragt der Wagen über das Geländer i? Ich messe alle vier Ecken gegen die Strecke. */
    static float ueber(float[] g, int i, Vector3 p, float yaw, float l, float b) {
        float fx = (float) Math.sin(yaw), fz = (float) Math.cos(yaw), max = -99;
        for (int k = 0; k < 4; k++) {
            float o = (k < 2 ? 1 : -1) * l / 2, q = ((k & 1) == 0 ? 1 : -1) * b / 2, x = p.x + fx * o + fz * q, z = p.z + fz * o - fx * q;
            float dx = g[i + 2] - g[i], dz = g[i + 3] - g[i + 1], t = ((x - g[i]) * dx + (z - g[i + 1]) * dz) / (dx * dx + dz * dz);
            if (t >= 0 && t <= 1) max = Math.max(max, -((x - g[i]) * g[i + 4] + (z - g[i + 1]) * g[i + 5]) + Gelaender.HALB);
        }
        return max;
    }

    /** Durch die Öffnung einer Einmündung oder am Brückenende darf ein Wagen hinaus, dort steht er auf Strasse oder Land. */
    private boolean daneben(Vector3 p) { byte t = m.tileAt(p.x, p.z); if (t != CityMap.WATER && t != CityMap.BRIDGE || kreuzung(p)) return true;
        for (int i = 0; i < 9; i++) { byte q = m.tileAt(p.x + (i % 3 - 1) * 8, p.z + (i / 3 - 1) * 8); if (q != CityMap.WATER && q != CityMap.BRIDGE) return true; } // das Geländer endet am Ufer
        return false; }
    private boolean kreuzung(Vector3 p) {
        int n = 0; RoadNetwork r = m.roads;
        for (int e = 0; e < r.edgeCount && n < 2; e++) for (int i = r.ePt0[e]; i < r.ePt0[e] + r.ePtN[e]; i++) if (Math.hypot(r.ptX[i] - p.x, r.ptZ[i] - p.z) < r.eWidth[e] / 2 + 9) { n++; break; }
        return n > 1 && ch.blockcity.city.Neuland.ringBis > 0;
    }

    @Test void keinWagenRagtDurchsGelaender() {
        var ge = m.gelaender();
        float[] g = ge.g.items;
        int n = ge.g.size / 6, stoesse = 0;
        assertTrue(n > 300, "" + n);
        float weit = -99;
        String wo = "";
        var nor = new Vector3();
        for (int s = 3; s < n - 3; s += 3) {
            int i = s * 6;
            float mx = (g[i] + g[i + 2]) / 2, mz = (g[i + 1] + g[i + 3]) / 2;
            float aussen = (float) Math.atan2(-g[i + 4], -g[i + 5]);
            for (float[] wagen : new float[][]{{4.4f, 1.9f}, {2.1f, .7f}, {9f, 2.5f}}) for (float w : new float[]{-1.4f, -1, -.5f, 0, .3f, .8f, 1.2f}) {
                if (wagen[0] > 6 && Math.abs(w) < .9f) continue; // ein Bus passt nicht quer auf die Brücke
                float yaw = aussen + w, fx = (float) Math.sin(yaw), fz = (float) Math.cos(yaw);
                float weg = wagen[0] / 2 + 1.4f;
                var p = new Vector3(mx + g[i + 4] * 3.8f - fx * .5f, 0, mz + g[i + 5] * 3.8f - fz * .5f);
                float v = 1.3f; // 40 m/s bei 30 Bildern
                boolean traf = false;
                for (int k = 0; k < 12; k++) {
                    float ax = p.x, az = p.z;
                    p.x += (float) Math.sin(yaw) * v; p.z += (float) Math.cos(yaw) * v;
                    if (m.wasser(p.x, p.z)) { p.x = ax; p.z = az; v = .1f; } // wie Car.integrate am offenen Ende
                    float d = m.resolveWagen(p, yaw, wagen[0], wagen[1], ax, az, true, nor);
                    if (!Float.isNaN(d)) { traf = true; yaw += d; v = .1f; }
                    for (int q = Math.max(0, s - 6); q < Math.min(n, s + 7); q++) if (k > 2) { float u = ueber(g, q * 6, p, yaw, wagen[0], wagen[1]); if (u > weit && !(u > .1f && daneben(p))) { weit = u; wo = " Länge " + wagen[0] + " Winkel " + w + " Schritt " + k + " bei " + p; } }
                    assertFalse(m.wasser(p.x, p.z), "Wagen neben der Brücke bei " + p);
                }
                if (traf) stoesse++;
            }
            // Zu Fuss: Ich stehe dicht am Geländer, aber nie darin, und davor ist nichts
            var f = new Vector3(mx + g[i + 4] * .2f, 0, mz + g[i + 5] * .2f);
            assertTrue(m.resolveCircle(f, .35f, null));
            f.set(mx + g[i + 4] * .47f, 0, mz + g[i + 5] * .47f);
            assertFalse(m.resolveCircle(f, .35f, null), "unsichtbare Wand bei " + f);
        }
        System.out.println("PRUEF Geländer " + n + ", Stösse " + stoesse + ", ragt höchstens " + weit + wo);
        assertTrue(stoesse > 1000);
        assertTrue(weit < .2f, "ragt " + weit);
    }

    @Test void verkehrStreiftKeinGelaender() {
        RoadNetwork r = m.roads;
        int n = 0, fehler = 0;
        String wo = "";
        var nor = new Vector3();
        float[] t = new float[2];
        for (int e = 0; e < r.edgeCount; e++) if (r.eBridge[e]) for (int i = r.ePt0[e]; i < r.ePt0[e] + r.ePtN[e]; i++) {
            Gelaender.tangente(r, e, i, t);
            for (int s = -1; s <= 1; s += 2) {
                float o = r.eWidth[e] * .25f * s;
                var p = new Vector3(r.ptX[i] - t[1] * o, 0, r.ptZ[i] + t[0] * o);
                n++;
                for (float rand = 0; rand < r.eWidth[e] * .5f; rand += .5f) assertFalse(m.wasser(r.ptX[i] - t[1] * rand * s, r.ptZ[i] + t[0] * rand * s), "Loch in der Brücke bei " + p);
                boolean haus = false; // bei 606,530 steht seit jeher ein Haus halb auf der Strasse
                for (int c = -1; c <= 1; c++) for (int d = -1; d <= 1; d++) haus |= m.tile(cellOf(p.x) + c, cellOf(p.z) + d) == BUILDING;
                if (haus) continue;
                float px = p.x, pz = p.z;
                if (!Float.isNaN(m.resolveWagen(p, (float) Math.atan2(t[0], t[1]), 9, 2.5f, p.x, p.z, false, nor))) { fehler++; wo += " " + px / 8 + "," + pz / 8 + " Kante " + e + " um " + (float) Math.hypot(p.x - px, p.z - pz) + " Knoten " + r.degree(r.eFrom[e]) + r.degree(r.eTo[e]) + " Rest " + (r.ptS[i] - r.ptS[r.ePt0[e]]) + "/" + r.eLen[e]; }
            }
        }
        System.out.println("PRUEF Spurpunkte " + n + ", gestreift " + fehler + wo);
        assertTrue(n > 500);
        assertEquals(0, fehler, wo);
    }
}
