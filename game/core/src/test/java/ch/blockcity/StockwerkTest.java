package ch.blockcity;

import static org.junit.jupiter.api.Assertions.*;

import ch.blockcity.city.CityGenerator;
import ch.blockcity.city.CityMap;
import ch.blockcity.innen.*;
import com.badlogic.gdx.math.Vector3;
import java.util.EnumMap;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Ich fahre jedes Haus vom ersten Stock bis unters Dach ab. */
@org.junit.jupiter.api.parallel.Execution(org.junit.jupiter.api.parallel.ExecutionMode.CONCURRENT)
class StockwerkTest {
    @ParameterizedTest
    @ValueSource(longs = {20261215L, 846L})
    void jederStockIstBegehbar(long seed) {
        CityMap m = new CityGenerator(seed).generate();
        m.tueren = new Tueren(m);
        StringBuilder fehler = new StringBuilder();
        EnumMap<Vorlage, Integer> anzahl = new EnumMap<>(Vorlage.class);
        int haeuser = 0, ohneLift = 0, raeume = 0, hoch = 0, mitTreppe = 0;
        Vector3 p = new Vector3(), q = new Vector3();
        for (Tuer erd : m.tueren.alle) {
            int n = Stockwerke.anzahl(erd);
            if (n == 0) continue;
            haeuser++; hoch = Math.max(hoch, n);
            boolean da = false;
            Raum unten = new Raum(erd, seed);
            for (Ding d : unten.dinge) da |= d.art == Ding.Art.LIFT;
            if (unten.treppe != null) { // Die Treppe ersetzt das Liftmenü, also muss ich ihre Tür zu Fuss erreichen
                mitTreppe++;
                assertFalse(da, "Lift und Treppe im selben Raum, Haus " + erd.nr);
                da = unten.erreichbar(unten.treppeU, unten.d - 0.7f);
            }
            if (!da) { ohneLift++; System.out.println("[STOCK] kein Aufgang: " + erd.vorlage + " " + erd.haus.name + " Haus " + erd.nr); }
            for (int s : Stockwerke.halte(erd)) {
                Tuer t = Stockwerke.tuer(erd, s, seed);
                Raum r = new Raum(t, seed);
                raeume++;
                anzahl.merge(t.vorlage, 1, Integer::sum);
                String wo = t.vorlage + " Haus " + t.nr + " Stock " + s + " " + (r.u1 - r.u0) + "x" + r.d + ": ";
                if (t.basis + r.h > erd.haus.height) fehler.append(wo).append("ragt übers Dach\n");
                if (r.h < t.hoehe + 0.1f) fehler.append(wo).append("Decke zu tief ").append(r.h).append('\n');
                if (r.u1 - r.u0 < 4 || r.d < 4) fehler.append(wo).append("zu klein\n");
                for (Ding d : r.dinge) {
                    if (!r.erreichbar(d.vorU, d.vorV)) fehler.append(wo).append(d.art).append(" nicht erreichbar\n");
                    if (d.y < t.basis) fehler.append(wo).append(d.art).append(" liegt zu tief\n");
                }
                // Vom Lift in alle Richtungen gegen die Wände laufen: Ich darf nie hinausfallen
                m.innen = r; m.innenZu = true;
                for (int k = 0; k < 8; k++) {
                    p.set(t.weltX(0, 1.2f), t.basis, t.weltZ(0, 1.2f));
                    double a = k * Math.PI / 4;
                    for (int i = 0; i < 300; i++) { p.x += (float) Math.sin(a) * 0.1f; p.z += (float) Math.cos(a) * 0.1f; m.resolveCircle(p, 0.35f, null); }
                    if (!r.drin(p)) { fehler.append(wo).append("Wand undicht, Richtung ").append(k).append('\n'); break; }
                }
                // Ein Blick nach unten endet am Boden
                p.set(t.weltX(0, 1.2f), t.basis + 1.6f, t.weltZ(0, 1.2f)); q.set(0, -1, 0);
                float weg = m.raycast(p, q, 50);
                if (Math.abs(weg - 1.6f) > 0.05f) fehler.append(wo).append("Boden bei ").append(weg).append('\n');
                m.innen = null;
            }
        }
        System.out.println("[STOCK] seed=" + seed + " Häuser mit Obergeschoss=" + haeuser + " Räume=" + raeume + " höchstes=" + hoch + " ohne Aufgang=" + ohneLift + " Treppenhäuser=" + mitTreppe + " " + anzahl);
        assertEquals("", fehler.length() > 3000 ? fehler.substring(0, 3000) : fehler.toString());
        assertTrue(ohneLift <= haeuser / 50, ohneLift + " Häuser ohne Aufgang");
    }
}
