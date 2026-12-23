package ch.blockcity;

import static org.junit.jupiter.api.Assertions.*;

import ch.blockcity.city.CityGenerator;
import ch.blockcity.city.CityMap;
import ch.blockcity.innen.*;
import com.badlogic.gdx.math.Vector3;
import java.util.EnumMap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Ich prüfe jedes Haus: Tür zugänglich, Einrichtung vollständig, alles Benutzbare zu Fuss erreichbar. */
@org.junit.jupiter.api.parallel.Execution(org.junit.jupiter.api.parallel.ExecutionMode.CONCURRENT)
class InnenraumTest {
    @ParameterizedTest
    @ValueSource(longs = {20261215L, 45L, 123L, 846L, 9001L})
    void jederRaumIstBegehbar(long seed) {
        CityMap m = new CityGenerator(seed).generate();
        Tueren tueren = new Tueren(m);
        System.out.println("[INNEN] seed=" + seed + " Häuser=" + tueren.haeuser + " Türen=" + tueren.alle.size + " ohne Zugang=" + tueren.ohneZugang);
        assertTrue(tueren.ohneZugang <= tueren.haeuser / 50, "Zu viele Häuser ohne Tür: " + tueren.ohneZugang + " von " + tueren.haeuser);
        m.tueren = tueren;
        StringBuilder fehler = new StringBuilder();
        EnumMap<Vorlage, Integer> anzahl = new EnumMap<>(Vorlage.class);
        Vector3 p = new Vector3();
        for (Tuer t : tueren.alle) {
            Raum r = new Raum(t, seed);
            anzahl.merge(t.vorlage, 1, Integer::sum);
            String wo = t.vorlage + " Haus " + t.nr + " " + t.haus.name + " " + (r.u1 - r.u0) + "x" + r.d + ": ";
            if (r.h < t.hoehe + 0.1f) fehler.append(wo).append("Decke zu tief\n");
            for (Ding d : r.dinge) if (!r.erreichbar(d.vorU, d.vorV)) fehler.append(wo).append(d.art).append(" nicht erreichbar\n");
            // Von draussen durch die offene Tür laufen
            m.innen = r; m.innenZu = false;
            p.set(t.weltX(0, -1.6f), 0, t.weltZ(0, -1.6f));
            for (int i = 0; i < 60; i++) { p.x += t.nx * 0.05f; p.z += t.nz * 0.05f; m.resolveCircle(p, 0.35f, null); }
            if (!r.drin(p)) fehler.append(wo).append("Eingang versperrt bei v=").append(t.v(p.x, p.z)).append('\n');
            m.innenZu = true;
            p.set(t.weltX(0, -1.6f), 0, t.weltZ(0, -1.6f));
            for (int i = 0; i < 60; i++) { p.x += t.nx * 0.05f; p.z += t.nz * 0.05f; m.resolveCircle(p, 0.35f, null); }
            if (r.drin(p)) fehler.append(wo).append("Geschlossene Tür hält nicht\n");
            m.innen = null;
        }
        System.out.println("[INNEN] " + anzahl);
        assertEquals("", fehler.length() > 3000 ? fehler.substring(0, 3000) : fehler.toString());
    }

    @ParameterizedTest
    @ValueSource(longs = {20261215L, 45L, 846L})
    void ladenHatAllesDrin(long seed) {
        CityMap m = new CityGenerator(seed).generate();
        Tueren tueren = new Tueren(m);
        StringBuilder fehler = new StringBuilder();
        for (CityMap.PointOfInterest p : m.pois) {
            Ding.Art[] soll = switch (p.type) {
                case "weapon_shop" -> new Ding.Art[]{Ding.Art.WAFFE, Ding.Art.VERBAND, Ding.Art.KASSE};
                case "car_shop", "luxury_shop", "bike_shop" -> new Ding.Art[]{Ding.Art.AUTO, Ding.Art.KATALOG, Ding.Art.KASSE};
                case "boat_shop" -> new Ding.Art[]{Ding.Art.BOOT, Ding.Art.KASSE};
                case "plane_shop" -> new Ding.Art[]{Ding.Art.FLUGZEUG, Ding.Art.KASSE};
                case "clothes_shop" -> new Ding.Art[]{Ding.Art.OBERTEIL, Ding.Art.HOSE, Ding.Art.HUT, Ding.Art.BRILLE, Ding.Art.STANDARD, Ding.Art.KASSE};
                case "gas_station" -> new Ding.Art[]{Ding.Art.ESSEN, Ding.Art.KASSE};
                case "bank" -> new Ding.Art[]{Ding.Art.SCHALTER, Ding.Art.KASSE, Ding.Art.TRESOR};
                case "hospital" -> new Ding.Art[]{Ding.Art.HEILEN};
                case "police" -> new Ding.Art[]{Ding.Art.ZELLE};
                case "tuning_shop" -> new Ding.Art[]{Ding.Art.TUNING, Ding.Art.KASSE};
                default -> null;
            };
            if (soll == null) continue;
            Tuer t = null;
            for (Tuer q : tueren.alle) if (q.ort == p) t = q;
            if (t == null) { fehler.append(p.type).append(' ').append(p.name).append(" hat kein Haus\n"); continue; }
            Raum r = new Raum(t, seed);
            java.util.Map<Ding.Art, Integer> da = new java.util.EnumMap<>(Ding.Art.class);
            for (Ding d : r.dinge) da.merge(d.art, 1, Integer::sum);
            float weg = (float) Math.hypot(t.x - p.pos.x, t.z - p.pos.z);
            System.out.println("[LADEN] " + seed + " " + p.name + " " + t.haus.name + " " + (r.u1 - r.u0) + "x" + r.d + " Weg=" + Math.round(weg) + " " + da);
            for (Ding.Art a : soll) if (!da.containsKey(a)) fehler.append(p.name).append(" fehlt ").append(a).append(" in ").append(r.u1 - r.u0).append('x').append(r.d).append('\n');
            if (weg > 30) fehler.append(p.name).append(" zu weit weg: ").append(weg).append('\n');
        }
        assertEquals("", fehler.toString());
    }
}
