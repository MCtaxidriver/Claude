package ch.blockcity.city;

import ch.blockcity.innen.Tuer;
import static ch.blockcity.city.CityMap.*;

/**
 * Ich entscheide hier einmal, was auf einer Trottoirzelle steht. Zeichnen, Kollision und Passanten fragen
 * dieselbe Regel, damit niemand auf einer Bank sitzt, die es nicht gibt.
 */
public final class Mobiliar {
    private Mobiliar() { }
    public static final int NICHTS = 0, LATERNE = 1, BANK = 2, BUSCH = 3, HALTESTELLE = 4, KIOSK = 5, KUEBEL = 6, VELO = 7, HYDRANT = 8, SCHIRM = 9, AMPEL = 10;
    private static final int BL = 9, BO = 6;

    public static float hash(int a, int b, int s) {
        int h = a * 374761393 + b * 668265263 + s * 1442695041;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xffff) / 65535f;
    }

    /** Was steht in der Zelle? aus = {x, z, dx, dz}, (dx,dz) zeigt vom Trottoir zur Strasse. */
    public static int art(CityMap m, int x, int z, float[] aus) {
        if (x < BO + 1 || z < BO + 1 || m.tile(x, z) != SIDEWALK || m.umgefahren(x, z)) return NICHTS;
        float mx = cellCenter(x), mz = cellCenter(z);
        int dx = 0, dz = 0, art = NICHTS;
        float weg; // Abstand von der Zellmitte zur Strasse hin
        if (x < 512 && z < 512) {
            int lx = (x - BO - 1) % BL, lz = (z - BO - 1) % BL;
            if (lx > 7 || lz > 7) return NICHTS;
            boolean quer = lz == 0 || lz == 7, laengs = lx == 0 || lx == 7;
            if (quer == laengs) return NICHTS;
            int k = quer ? lx : lz;
            if (quer) dz = lz == 0 ? -1 : 1; else dx = lx == 0 ? -1 : 1;
            if (k == 2 || k == 5) art = LATERNE;
            else if (k == 3) art = hash(x, z, quer ? 3 : 4) > .55f ? BANK : kleinkram(x, z);
            else if (k == 4 && quer) { float h = hash(x, z, 72); art = h < .94f ? kleinkram(x, z) : KIOSK; } // Haltestellen gibt es nur noch echte
            else art = kleinkram(x, z);
        } else {
            if (m.fusswege == null || m.fusswege.dichte(x, z) == 0) return NICHTS;
            if (m.tile(x, z - 1) == ROAD) dz = -1; else if (m.tile(x, z + 1) == ROAD) dz = 1;
            else if (m.tile(x - 1, z) == ROAD) dx = -1; else if (m.tile(x + 1, z) == ROAD) dx = 1;
            else return NICHTS;
            if (m.roads.schraegeNaehe(x, z, 2.6f)) return NICHTS;
            float h = hash(x, z, 3);
            art = h > .84f ? BANK : h > .825f ? KIOSK : h > .7f ? KUEBEL : NICHTS;
            if (dx != 0 && (art == HALTESTELLE || art == KIOSK)) art = NICHTS;
        }
        if (art == NICHTS || m.tile(x + dx, z + dz) != ROAD) return NICHTS;
        // Lampen und Kübel stehen am Randstein, Bänke hinten an der Hauswand
        weg = art == LATERNE ? 3.2f : art == BANK ? -2.6f : art == HALTESTELLE || art == KIOSK ? 2.5f : 2.9f;
        float r = art == HALTESTELLE ? 2.3f : art == KIOSK ? 1.6f : art == BANK || art == VELO ? 1f : .5f;
        aus[0] = mx + dx * weg; aus[1] = mz + dz * weg; aus[2] = dx; aus[3] = dz;
        return frei(m, aus[0], aus[1], r) ? art : NICHTS;
    }

    /** Was sich in dieser Zelle wegschieben lässt, auch Parkbänke am Platz und Sonnenschirme am Strand. */
    public static int lose(CityMap m, int x, int z, float[] aus) {
        int a = art(m, x, z, aus); if (a != NICHTS || m.umgefahren(x, z)) return a; byte t = m.tile(x, z); float wx = x * CELL, wz = z * CELL;
        if (t == PLAZA) { if (m.tile(x, z - 1) == PARK && hash(x, z, 12) > .5f) { aus[0] = wx + 4; aus[1] = wz + 1.5f; aus[2] = 0; aus[3] = 1; return BANK; } if (m.tile(x, z + 1) == PARK && hash(x, z, 13) > .5f) { aus[0] = wx + 4; aus[1] = wz + 6.5f; aus[2] = 0; aus[3] = -1; return BANK; } }
        if (t == BEACH) { float h = hash(x, z, 19); if (h >= .035f && h < .06f && m.tile(x + 1, z) == BEACH && m.tile(x, z + 1) == BEACH && m.tile(x + 1, z + 1) == BEACH) { aus[0] = wx + 1 + hash(x, z, 21) * 6; aus[1] = wz + 1 + hash(x, z, 22) * 6; aus[2] = 0; aus[3] = 1; return SCHIRM; } }
        if (t == PLAZA && x >= 615 && x < 684 && z == 238 && m.tile(x, z + 1) == WATER) { if (x % 4 == 0) { aus[0] = wx + 1; aus[1] = wz + 6; aus[2] = 0; aus[3] = 1; return LATERNE; } if (x % 4 == 2) { aus[0] = wx + 4; aus[1] = wz + 4; aus[2] = 0; aus[3] = 1; return BANK; } }
        if (t == PLAZA && z >= 363 && z <= 371 && (x == 727 && z % 3 == 0 || x == 729 && z == 368)) { aus[0] = wx + 4; aus[1] = wz + 4; aus[2] = 1; aus[3] = 0; return BANK; }
        return Masten.hier(m, x, z, aus);
    }

    private static int kleinkram(int x, int z) {
        float h = hash(x, z, 6);
        return h > .86f ? KUEBEL : h > .8f ? VELO : h > .77f ? HYDRANT : NICHTS;
    }

    /** Kein Hindernis vor einer Tür, in einer Mauer oder auf einer Fahrbahn. */
    public static boolean frei(CityMap m, float x, float z, float r) {
        if (vorTuer(m, x, z, r) || m.plaetze.belegt(x, z, r + .3f)) return false;
        float[] b = m.extraBoxes.items;
        for (int i = 0; i < m.extraBoxes.size; i += 5)
            if (x > b[i] - r && x < b[i + 2] + r && z > b[i + 1] - r && z < b[i + 3] + r) return false;
        return m.roads == null || !m.roads.andereFahrbahn(-1, x, z, r * .5f);
    }

    /** Steht (x,z) im Zugang einer Haustür? Ich halte fünf Meter vor jeder Schwelle frei. */
    public static boolean vorTuer(CityMap m, float x, float z, float r) {
        if (m.tueren == null) return false;
        int cx = cellOf(x), cz = cellOf(z);
        for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) {
            if (!inside(cx + i, cz + j)) continue;
            int nr = m.buildingId[idx(cx + i, cz + j)];
            if (nr < 0) continue;
            Tuer t = m.tueren.nachHaus[nr];
            if (t == null) continue;
            float u = Math.abs((x - t.x) * t.tx + (z - t.z) * t.tz), v = -((x - t.x) * t.nx + (z - t.z) * t.nz);
            if (v > -r && v < 5 + r && u < t.breite / 2 + .7f + r) return true;
        }
        return false;
    }

    /** Verschiebung eines Baums aus der Zellmitte. Neben Häusern und Strassen rücke ich ihn auf die andere Seite. */
    public static float baumX(CityMap m, int x, int z) { return versatz(m, x, z, 1, 0, 5); }
    public static float baumZ(CityMap m, int x, int z) { return versatz(m, x, z, 0, 1, 6); }
    private static float versatz(CityMap m, int x, int z, int dx, int dz, int s) {
        float v = (hash(x, z, 40 + s) - .5f) * 4.8f;
        boolean minus = eng(m.tile(x - dx, z - dz)), plus = eng(m.tile(x + dx, z + dz));
        return minus && plus ? 0 : minus ? Math.abs(v) : plus ? -Math.abs(v) : v;
    }
    private static boolean eng(byte t) { return t == BUILDING || roadTile(t) || t == WATER || t == BRIDGE || t == RUNWAY || t == HOF || t == EINFAHRT || t == GLEIS; }
}
