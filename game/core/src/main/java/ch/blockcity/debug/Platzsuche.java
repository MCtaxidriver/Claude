package ch.blockcity.debug;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.missions.Places;
import ch.blockcity.verkehr.Bahn;
import com.badlogic.gdx.math.Vector3;

/** Nur zum Planen: sucht auf der fertigen Karte freie, flache Flächen für neue Orte. */
final class Platzsuche {
    private Platzsuche() { }
    static void suche(GameWorld w, int breite, int tiefe, boolean see) {
        CityMap m = w.city; int n = CityMap.SIZE, bw = breite / 8, bt = tiefe / 8, rr = see ? 5 : 2; int[][] s = new int[n + 1][n + 1]; boolean[][] weg = new boolean[n][n]; float[] st = see ? Bahn.debugWege(w) : Bahn.debugGleis(w);
        for (int i = 0; i < st.length; i += 2) sperre(weg, st[i], st[i + 1], rr); if (!see) for (var q : m.pois) sperre(weg, q.pos.x, q.pos.z, 2);
        for (int z = 0; z < n; z++) for (int x = 0; x < n; x++) { byte y = m.tile(x, z); float q = x * 8 + 4, r = z * 8 + 4; boolean gut = !weg[x][z] && (see ? y == CityMap.WATER : (y == CityMap.GRASS || y == CityMap.TREE) && Math.abs(m.boden(q, r)) < .4f && m.oben(q, r, 99) < .3f); s[z + 1][x + 1] = s[z][x + 1] + s[z + 1][x] - s[z][x] + (gut ? 0 : 1); }
        StringBuilder a = new StringBuilder("[PLATZ] " + breite + "x" + tiefe); int k = 0; java.util.ArrayList<int[]> da = new java.util.ArrayList<>();
        for (int z = 0; z + bt <= n && k < 70; z += 2) for (int x = 0; x + bw <= n && k < 70; x += 2) { if (s[z + bt][x + bw] - s[z][x + bw] - s[z + bt][x] + s[z][x] != 0) continue; boolean nah = false; for (int[] d : da) nah |= Math.abs(x - d[0]) < 30 && Math.abs(z - d[1]) < 30; if (nah) continue; da.add(new int[]{x, z}); float mx = (x + bw / 2f) * 8, mz = (z + bt / 2f) * 8; Vector3 r = Places.nearestRoad(m, mx, mz, new Vector3()); a.append(' ').append(Math.round(mx)).append(',').append(Math.round(mz)).append('/').append(Math.round(r.dst(mx, r.y, mz))); k++; }
        System.out.println(a);
    }
    private static void sperre(boolean[][] weg, float px, float pz, int r) { int n = CityMap.SIZE; for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) { int cx = (int) (px / 8) + x, cz = (int) (pz / 8) + z; if (cx >= 0 && cz >= 0 && cx < n && cz < n) weg[cx][cz] = true; } }
}
