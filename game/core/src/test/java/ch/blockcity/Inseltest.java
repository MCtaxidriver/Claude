package ch.blockcity;

import ch.blockcity.city.CityGenerator;
import ch.blockcity.city.CityMap;
import org.junit.jupiter.api.Test;
import static ch.blockcity.city.CityMap.*;
import static org.junit.jupiter.api.Assertions.*;

class Inseltest {
    @Test void ichErreicheDieNeuenOrteVomStart() {
        for (long seed : new long[]{20261215, 45, 123, 846, 9001}) {
            CityMap karte = new CityGenerator(seed).generate();
            var netz = karte.roads;
            assertEquals(0, netz.bridgeGaps(karte));
            for (int i = 0; i < netz.ptCount; i++) {
                float x = netz.ptX[i], z = netz.ptZ[i];
                if (x >= 512 * CELL || z >= 512 * CELL) assertTrue(roadTile(karte.tileAt(x, z)));
            }
            for (int j = 0; j < karte.buildings.size; j++) {
                var haus = karte.buildings.get(j);
                for (int z = haus.z0; z < haus.z1; z++)
                    for (int x = haus.x0; x < haus.x1; x++) {
                        assertEquals(j, karte.buildingId[idx(x, z)]);
                        assertEquals(haus.height, karte.heightAt(x, z));
                    }
            }
            var start = karte.playerSpawn;
            int[] weg = new int[1536];
            boolean[] erreichbar = fusswege(karte, cellOf(start.x), cellOf(start.z));
            int anzahl = 0;
            for (var ort : karte.pois) {
                float x = ort.pos.x, z = ort.pos.z;
                if (x < 512 * CELL && z < 512 * CELL) continue;
                anzahl++;
                assertTrue(netz.routeBetween(start.x, start.z, x, z, weg) > 0, ort.name);
                if (ort.type.equals("boat_slot")) assertEquals(WATER, karte.tileAt(x, z));
                else assertTrue(erreichbar[idx(cellOf(x), cellOf(z))], ort.name);
            }
            assertTrue(anzahl >= 59);
        }
    }

    private boolean[] fusswege(CityMap karte, int sx, int sz) {
        int[] offen = new int[SIZE * SIZE];
        boolean[] besucht = new boolean[offen.length];
        int[] richtungen = {-1, 1, -SIZE, SIZE};
        offen[0] = idx(sx, sz);
        besucht[offen[0]] = true;
        int n = 1;
        for (int i = 0; i < n; i++) for (int d : richtungen) {
            int k = offen[i] + d;
            if (k < 0 || k >= offen.length || besucht[k]) continue;
            if (Math.abs(k % SIZE - offen[i] % SIZE) > 1 || !karte.isWalkable(k % SIZE, k / SIZE)) continue;
            besucht[k] = true;
            offen[n++] = k;
        }
        return besucht;
    }
}
