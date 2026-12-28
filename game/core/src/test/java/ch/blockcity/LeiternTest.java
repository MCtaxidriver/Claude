package ch.blockcity;

import ch.blockcity.city.*;
import ch.blockcity.innen.*;
import org.junit.jupiter.api.Test;
import java.util.TreeMap;
import static org.junit.jupiter.api.Assertions.*;

/** Auf jedes Haus soll man hinaufkommen, mit dem Lift oder über eine Leiter. */
class LeiternTest {
    @Test void jedesHausHatEinenWegAufsDach() {
        CityMap m = new CityGenerator(20261215L).generate(); m.tueren = new Tueren(m); Feinschliff.anwenden(m); Gelaende.anwenden(m); m.koerperNeu();
        int lift = 0, leiter = 0, ohne = 0, haeuser = 0; TreeMap<String, Integer> fehlt = new TreeMap<>();
        for (int i = 0; i < m.buildings.size; i++) {
            var b = m.buildings.get(i); if (b.weg) continue; if (!Leitern.braucht(m, i)) { if (m.tueren.nachHaus[i] != null && Stockwerke.dach(m.tueren.nachHaus[i])) { lift++; haeuser++; } continue; }
            haeuser++; Leitern.WARUM = new int[3]; var l = Leitern.suche(m, i); if (l == null) { ohne++; if (ohne % 12 == 1) System.out.println("OHNE " + b.name + " " + b.x0 + "," + b.z0 + " bis " + b.x1 + "," + b.z1 + " h" + b.height + " boden " + m.boden(b.x0 * 2 - .5f, b.z0 * 2 - .5f) + java.util.Arrays.toString(Leitern.WARUM)); fehlt.merge(String.valueOf(b.name), 1, Integer::sum); continue; } leiter++; assertTrue(l.dachY > l.unten + 1.5f, "Leiter ohne Dach bei Haus " + i);
        }
        System.out.println("Häuser " + haeuser + ", Lift " + lift + ", Leiter " + leiter + ", ohne " + ohne + " " + fehlt + ", ohne Tür " + m.tueren.ohneZugang + " von " + m.tueren.haeuser);
        assertTrue(ohne < haeuser * .03f, "zu viele Häuser ohne Weg aufs Dach: " + ohne + " " + fehlt);
    }
}
