package ch.blockcity.city;

import static ch.blockcity.city.CityMap.*;

/**
 * Laternen an Landstrassen, auf Firmenhöfen und Ampeln an Kreuzungen. Sie stehen nicht auf dem Raster der Trottoirs, sollen aber
 * genauso umfallen wie alle anderen. Darum weiss ich hier, zu welcher Zelle jeder Mast gehört.
 */
public final class Masten {
    private Masten() { }
    private static final int[] nahe = new int[512];
    private static final float[] p = new float[4];

    /** Laterne, die jemand selber aufstellt, etwa auf einem Firmenhof. Danach die Körper neu bauen. */
    public static void stelle(CityMap m, float x, float z) { for (float[] q : m.masten) if (Math.abs(q[0] - x) < .5f && Math.abs(q[1] - z) < .5f) return; m.masten.add(new float[]{x, z}); }
    public static void weg(CityMap m, float x0, float z0, float x1, float z1) { for (int i = m.masten.size - 1; i >= 0; i--) { float[] q = m.masten.get(i); if (q[0] > x0 && q[0] < x1 && q[1] > z0 && q[1] < z1) m.masten.removeIndex(i); } }

    /** Welcher Mast steht in dieser Zelle? aus = {x, z, dx, dz} */
    public static int hier(CityMap m, int x, int z, float[] aus) {
        if (m.umgefahren(x, z)) return Mobiliar.NICHTS;
        for (float[] q : m.masten) if (cellOf(q[0]) == x && cellOf(q[1]) == z) { aus[0] = q[0]; aus[1] = q[1]; aus[2] = 0; aus[3] = 1; return Mobiliar.LATERNE; }
        if (m.roads != null) {
            int n = Math.min(nahe.length, m.roads.segmentsInCells(x - 2, z - 2, x + 3, z + 3, nahe));
            for (int i = 0; i < n; i++) if (Strassenbild.laterne(m, nahe[i], p) && cellOf(p[0]) == x && cellOf(p[1]) == z) { aus[0] = p[0]; aus[1] = p[1]; aus[2] = 0; aus[3] = 1; return Mobiliar.LATERNE; }
        }
        if (m.tile(x, z) == SIDEWALK) for (int dx = -1; dx <= 1; dx += 2) for (int dz = -1; dz <= 1; dz += 2)
            if (Strassenbild.isIntersection(m, x - dx, z - dz) && Strassenbild.ampel(m, x - dx, z - dz, dx, dz)) { aus[0] = dx > 0 ? x * CELL + .6f : (x + 1) * CELL - .6f; aus[1] = dz > 0 ? z * CELL + .6f : (z + 1) * CELL - .6f; aus[2] = -dx; aus[3] = -dz; return Mobiliar.AMPEL; }
        return Mobiliar.NICHTS;
    }
}
