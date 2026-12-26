package ch.blockcity.city;

import static ch.blockcity.city.CityMap.*;

import java.util.Arrays;

/**
 * Höhenfeld der Landschaft. Ich speichere eine Höhe pro Zellenecke. Häuser, Wasser, Pisten und das Strassenraster bleiben auf null,
 * damit Türen, Innenräume und alte Spielstände passen. Dazwischen wachsen Hügel und Berge mit dem Abstand zu diesen Flächen.
 * Landstrassen folgen den sanften Hügeln, steile Hänge beginnen erst neben der Fahrbahn.
 */
public final class Gelaende {
    /** Ecken pro Seite. */
    public static final int N = SIZE + 1;
    /** Steigung, die Strassen höchstens haben. */
    public static final float STRASSE = .13f;
    private final float[] h = new float[N * N];
    /** Höchster Punkt, für Karten und Tests. */
    public float gipfelX, gipfelZ, gipfelH;

    private Gelaende() { }

    /** Erst aufrufen, wenn alle Häuser, Plätze und Mauern stehen. */
    public static Gelaende anwenden(CityMap m) {
        Gelaende g = new Gelaende();
        g.bauen(m);
        m.gelaende = g;
        return g;
    }

    /** Höhe genau auf dem gezeichneten Dreieck. */
    public float hoehe(float x, float z) {
        float u = x / CELL, v = z / CELL;
        int i = (int) u, j = (int) v;
        if (u < 0 || v < 0 || i >= SIZE || j >= SIZE) return 0;
        u -= i; v -= j;
        int k = j * N + i;
        float b = h[k + 1], c = h[k + N];
        if (u + v < 1) { float a = h[k]; return a + u * (b - a) + v * (c - a); }
        float d = h[k + N + 1];
        return d + (1 - u) * (c - d) + (1 - v) * (b - d);
    }

    public float ecke(int i, int j) { return i < 0 || j < 0 || i >= N || j >= N ? 0 : h[j * N + i]; }
    public float mitte(int x, int z) { return (ecke(x + 1, z) + ecke(x, z + 1)) / 2; }
    /** Gefälle der Zelle nach x und z in Metern pro Meter. */
    public float gx(int x, int z) { return (ecke(x + 1, z) + ecke(x + 1, z + 1) - ecke(x, z) - ecke(x, z + 1)) / (2 * CELL); }
    public float gz(int x, int z) { return (ecke(x, z + 1) + ecke(x + 1, z + 1) - ecke(x, z) - ecke(x + 1, z)) / (2 * CELL); }
    public boolean flach(int x, int z) { return ecke(x, z) == 0 && ecke(x + 1, z) == 0 && ecke(x, z + 1) == 0 && ecke(x + 1, z + 1) == 0; }
    public float steil(int x, int z) { float a = gx(x, z), b = gz(x, z); return (float) Math.sqrt(a * a + b * b); }

    // ------------------------------------------------------------------ Aufbau

    private void bauen(CityMap m) {
        felsenAufloesen(m);
        float[] fest = new float[N * N], weg = new float[N * N];
        Arrays.fill(fest, 1e9f);
        for (int z = 0; z < SIZE; z++) for (int x = 0; x < SIZE; x++) if (eben(m, x, z)) zelle(fest, x, z, m.tile(x, z) == BUILDING ? 1 : 0);
        for (int j = 0; j < N; j++) for (int i = 0; i < N; i++) if (i == 0 || j == 0 || i == SIZE || j == SIZE) fest[j * N + i] = 0;
        for (PointOfInterest p : m.pois) zelle(fest, cellOf(p.pos.x), cellOf(p.pos.z), 3);
        for (int i = 0; i < m.extraBoxes.size; i += 5) kasten(fest, m.extraBoxes.items, i);
        for (int i = 0; i < m.npcBoxes.size; i += 4) kasten(fest, m.npcBoxes.items, i);
        for (int i = 0; i < m.feste.size; i += 3) zelle(fest, m.feste.get(i), m.feste.get(i + 1), m.feste.get(i + 2));
        RoadNetwork n = m.roads;
        for (int e = 0; e < n.edgeCount; e++) if (n.eGrid[e])
            for (int i = n.ePt0[e]; i < n.ePt0[e] + n.ePtN[e]; i++) zelle(fest, cellOf(n.ptX[i]), cellOf(n.ptZ[i]), 1);
        System.arraycopy(fest, 0, weg, 0, fest.length);
        for (int e = 0; e < n.edgeCount; e++)
            for (int i = n.ePt0[e]; i < n.ePt0[e] + n.ePtN[e]; i++) zelle(weg, cellOf(n.ptX[i]), cellOf(n.ptZ[i]), 1);
        abstand(fest);
        abstand(weg);
        float[] sanft = new float[N * N], steil = new float[N * N];
        for (int j = 0; j < N; j++) for (int i = 0; i < N; i++) {
            int k = j * N + i;
            float d = Math.max(0, fest[k] - 3) * CELL, w = Math.max(0, weg[k] - 1.2f) * CELL;
            float welle = rauschen(i * .021f, j * .021f, 5);
            boolean wald = m.district[idx(Math.min(SIZE - 1, i), Math.min(SIZE - 1, j))] == D_FOREST;
            sanft[k] = Math.min(d * STRASSE * (wald ? 1 : .8f), wald ? 22 + 40 * welle : 8 + 34 * welle);
            steil[k] = w == 0 ? 0 : berg(m, i, j, w);
        }
        for (int r = 0; r < 3; r++) glaetten(sanft, 1);
        glaetten(steil, 1);
        for (int k = 0; k < h.length; k++) {
            float s = fest[k] <= 0 ? 0 : sanft[k];
            if (weg[k] > 0) s += steil[k];
            h[k] = s < .02f ? 0 : s;
        }
        for (int j = 0; j < N; j++) for (int i = 0; i < 64; i++) { float k = Klippe.hoehe(m, i, j); if (k >= 0) h[j * N + i] = k; }
        for (int[] b : BERGE) gipfelweg(m, weg, b);
        weltapero();
        // Über der Baumgrenze stehen nur noch einzelne Tannen
        for (int z = 0; z < SIZE; z++) for (int x = 0; x < SIZE; x++) if (m.tiles[idx(x, z)] == TREE) {
            float y = mitte(x, z);
            if (y > 60 && wert(x, z, 77) < (y - 60) / 32) m.tiles[idx(x, z)] = GRASS;
        }
        for (int k = 0; k < h.length; k++) if (h[k] > gipfelH) { gipfelH = h[k]; gipfelX = (k % N) * CELL; gipfelZ = (k / N) * CELL; }
    }

    /** Plateau fürs Gipfeltreffen und eine gleichmässig steigende Strasse hinauf. */
    private void weltapero() {
        int cx = ch.blockcity.politik.Weltapero.CX, cz = ch.blockcity.politik.Weltapero.CZ, hx = ch.blockcity.politik.Weltapero.HX, hz = ch.blockcity.politik.Weltapero.HZ; float hoch = ch.blockcity.politik.Weltapero.HOCH; float[] weg = ch.blockcity.politik.Weltapero.WEG;
        for (int j = cz - hz - 7; j <= cz + hz + 7; j++) for (int i = cx - hx - 7; i <= cx + hx + 7; i++) { float d = Math.max(0, Math.max(Math.abs(i - cx) - hx, Math.abs(j - cz) - hz)) / 6f, s = d >= 1 ? 0 : 1 - d * d * (3 - 2 * d); int k = j * N + i; h[k] += (hoch - h[k]) * s; }
        int teile = weg.length / 2 - 1; float ganz = 0; float[] bis = new float[teile + 1]; for (int q = 0; q < teile; q++) bis[q + 1] = ganz += (float) Math.hypot(weg[q * 2 + 2] - weg[q * 2], weg[q * 2 + 3] - weg[q * 2 + 1]);
        float unten = h[Math.round(weg[1]) * N + Math.round(weg[0])];
        for (int j = (int) Math.min(weg[1], weg[weg.length - 1]) - 8; j <= weg[1] + 6; j++) for (int i = (int) weg[0] - 6; i <= weg[weg.length - 2] + 6; i++) {
            float nah = 1e9f, t = 0; for (int q = 0; q < teile; q++) { float ax = weg[q * 2], az = weg[q * 2 + 1], dx = weg[q * 2 + 2] - ax, dz = weg[q * 2 + 3] - az, l = dx * dx + dz * dz, u = Math.max(0, Math.min(1, ((i - ax) * dx + (j - az) * dz) / l)), d = (float) Math.hypot(i - ax - u * dx, j - az - u * dz); if (d < nah) { nah = d; t = (bis[q] + u * (float) Math.sqrt(l)) / ganz; } }
            float s = 1 - Math.max(0, Math.min(1, (nah - 1.1f) / 3.2f)); s = s * s * (3 - 2 * s); int k = j * N + i; if (h[k] > .01f || nah < 1.2f) h[k] += (unten + (hoch - unten) * t - h[k]) * s;
        }
    }
    /** Gebiete mit einem Gipfelweg: x0, z0, x1, z1 in Zellen. */
    private static final int[][] BERGE = {{620, 385, 735, 490}, {545, 265, 645, 400}, {10, 10, 180, 175}, {790, 340, 882, 640}};
    /** Gipfel mit Weg: x, z in Metern. */
    public final java.util.List<float[]> gipfel = new java.util.ArrayList<>();
    /** Gerundete Mittellinien der Wege als x, z, x, z ... */
    public final java.util.List<float[]> linien = new java.util.ArrayList<>();
    /** Wege als Folge von Eckenindizes, vom Tal zum Gipfel. */
    public final java.util.List<int[]> wege = new java.util.ArrayList<>();

    /** Ich suche vom höchsten Punkt aus den Weg zur Strasse, der am wenigsten steigt, und trage ihn in den Hang ein. */
    private void gipfelweg(CityMap m, float[] weg, int[] b) {
        int start = -1;
        for (int j = b[1]; j <= b[3]; j++) for (int i = b[0]; i <= b[2]; i++) if (start < 0 || h[j * N + i] > h[start]) start = j * N + i;
        // Kleiner flacher Gipfelplatz
        float oben = h[start] - 1;
        for (int j = -2; j <= 2; j++) for (int i = -2; i <= 2; i++) h[start + j * N + i] = oben;
        float[] kosten = new float[N * N];
        int[] von = new int[N * N];
        Arrays.fill(kosten, 1e9f);
        Arrays.fill(von, -1);
        var offen = new java.util.PriorityQueue<long[]>((p, q) -> Long.compare(p[0], q[0]));
        kosten[start] = 0;
        offen.add(new long[]{0, start});
        int ziel = -1;
        while (!offen.isEmpty()) {
            long[] a = offen.poll();
            int k = (int) a[1], i = k % N, j = k / N;
            float c = a[0] / 1000f;
            if (c > kosten[k] + .01f) continue;
            if (h[k] < 45 && strasseBei(m, i, j)) { ziel = k; break; }
            for (int dj = -2; dj <= 2; dj++) for (int di = -2; di <= 2; di++) {
                if (di == 0 && dj == 0 || di % 2 == 0 && dj % 2 == 0) continue;
                int x = i + di, z = j + dj;
                if (x < b[0] || z < b[1] || x > b[2] || z > b[3]) continue;
                byte t = m.tile(x, z);
                if (t == WATER || t == BUILDING || t == BRIDGE || t == HOF) continue;
                int q = z * N + x;
                float l = (float) Math.sqrt(di * di + dj * dj), s = Math.abs(h[q] - h[k]) / (l * CELL);
                float n = c + l * (1 + 60 * Math.max(0, s - .24f) + 260 * Math.max(0, s - .36f));
                if (n >= kosten[q]) continue;
                kosten[q] = n; von[q] = k;
                offen.add(new long[]{(long) (n * 1000), q});
            }
        }
        if (ziel < 0) return;
        var liste = new java.util.ArrayList<Integer>();
        for (int k = ziel; k >= 0; k = von[k]) {
            if (!liste.isEmpty()) { // halbe Schritte ergänzen, damit der Weg keine Zelle überspringt
                int v = liste.get(liste.size() - 1);
                int mi = (v % N + k % N) / 2, mj = (v / N + k / N) / 2;
                int mk = mj * N + mi;
                if (mk != v && mk != k) liste.add(mk);
            }
            liste.add(k);
        }
        int n = liste.size();
        int[] pfad = new int[n];
        float[] y = new float[n];
        for (int i = 0; i < n; i++) { pfad[i] = liste.get(i); y[i] = h[pfad[i]]; }
        for (int r = 0; r < 30; r++) { float vor = y[0]; for (int i = 1; i < n - 1; i++) { float alt = y[i]; y[i] = (vor + 2 * alt + y[i + 1]) / 4; vor = alt; } }
        // Entlang des Wegs ziehe ich den Hang auf die Höhe des Wegs und lasse die Änderung nach aussen auslaufen
        float[] summe = new float[N * N], gewicht = new float[N * N];
        for (int p = 0; p < n; p++) {
            int i = pfad[p] % N, j = pfad[p] / N;
            for (int dj = -3; dj <= 3; dj++) for (int di = -3; di <= 3; di++) {
                int k = pfad[p] + dj * N + di;
                float d = (float) Math.sqrt(di * di + dj * dj), g = d <= 1.5f ? 40 / (1 + d * d * 4) : Math.max(0, 3.4f - d) * .12f;
                summe[k] += g * y[p]; gewicht[k] += g;
            }
            if (p < n - 1) weg(m, i, j);
        }
        for (int k = 0; k < h.length; k++) if (gewicht[k] > 0 && weg[k] > 0) {
            float a = Math.min(1, gewicht[k] / 3);
            h[k] = h[k] * (1 - a) + summe[k] / gewicht[k] * a;
        }
        wege.add(pfad);
        // Mittellinie für die Zeichnung: Ecken abrunden, ein Punkt alle zwei Meter
        float[] mx = new float[n], mz = new float[n];
        for (int p = 0; p < n; p++) { mx[p] = pfad[p] % N * CELL; mz[p] = pfad[p] / N * CELL; }
        for (int r = 0; r < 2; r++) { float vx = mx[0], vz = mz[0]; for (int p = 1; p < n - 1; p++) { float ax = mx[p], az = mz[p]; mx[p] = (vx + 2 * ax + mx[p + 1]) / 4; mz[p] = (vz + 2 * az + mz[p + 1]) / 4; vx = ax; vz = az; } }
        var linie = new com.badlogic.gdx.utils.FloatArray();
        for (int p = 0; p < n - 1; p++) for (int q = 0; q < 4; q++) { linie.add(mx[p] + (mx[p + 1] - mx[p]) * q / 4); linie.add(mz[p] + (mz[p + 1] - mz[p]) * q / 4); }
        linien.add(linie.toArray());
        gipfel.add(new float[]{(start % N) * CELL, (start / N) * CELL});
    }

    private static boolean strasseBei(CityMap m, int i, int j) {
        for (int z = j - 2; z <= j + 1; z++) for (int x = i - 2; x <= i + 1; x++) if (m.tile(x, z) == ROAD) return true;
        return false;
    }

    /** Zellen, durch die ein Gipfelweg führt, für die Karte. */
    public final java.util.BitSet wegzellen = new java.util.BitSet();

    private void weg(CityMap m, int i, int j) {
        if (m.tile(i, j) == HECKE) m.tiles[idx(i, j)] = GRASS;
        wegzellen.set(idx(i, j));
        for (int z = j - 1; z <= j + 1; z++) for (int x = i - 1; x <= i + 1; x++) if (m.tile(x, z) == TREE) m.tiles[idx(x, z)] = GRASS;
    }

    /** Steiler Anteil. Er hängt vom Abstand zur nächsten Strasse oder ebenen Fläche ab. */
    private static float berg(CityMap m, int i, int j, float w) {
        int x = Math.min(SIZE - 1, i), z = Math.min(SIZE - 1, j);
        byte d = m.district[idx(x, z)];
        float grob = rauschen(i * .045f, j * .045f, 11), fein = rauschen(i * .19f, j * .19f, 23);
        float grat = 1 - Math.abs(2 * rauschen(i * .06f, j * .06f, 31) - 1);
        if (d == D_FOREST) {
            float decke = (x > 520 ? 60 : 40) + (x > 520 ? 130 : 60) * grob * (.6f + .4f * grat);
            return decke * (1 - (float) Math.exp(-w * .72f / decke)) + Math.min(1, w / 40) * fein * 8;
        }
        if (d == D_DESERT) return Math.min(w * .8f, 5 + 16 * grob) * (.55f + .45f * fein);
        return Math.min(w * .3f, 4 + 24 * grob);
    }

    /** Die alten Klotzfelsen der Bergregion ersetze ich durch richtige Hänge. Im Hausverzeichnis bleiben sie, sonst verrutschen alte Spielstände. */
    private static void felsenAufloesen(CityMap m) {
        for (int k = 0; k < m.buildings.size; k++) {
            Building b = m.buildings.get(k);
            if (!"Rock".equals(b.name) || b.kind != D_FOREST) continue;
            boolean kueste = false, strasse = false; // Am Ufer bleiben sie stehen, ausser sie ragen auf eine Strasse
            for (int z = b.z0 - 2; z < b.z1 + 2; z++) for (int x = b.x0 - 2; x < b.x1 + 2; x++) {
                byte t = m.tile(x, z);
                kueste |= t == WATER || t == BEACH;
                strasse |= t == ROAD && x >= b.x0 - 1 && x <= b.x1 && z >= b.z0 - 1 && z <= b.z1;
            }
            if (kueste && !strasse) continue;
            b.weg = true;
            for (int z = b.z0; z < b.z1; z++) for (int x = b.x0; x < b.x1; x++) {
                int i = idx(x, z);
                if (m.buildingId[i] != k) continue;
                m.buildingId[i] = -1;
                m.tiles[i] = (x * 31 + z * 17 + x * z) % 9 == 0 ? TREE : GRASS;
            }
        }
    }

    private static boolean eben(CityMap m, int x, int z) {
        int i = idx(x, z);
        if (m.district[i] == D_AIRPORT) return true;
        return switch (m.tiles[i]) {
            case GRASS, TREE, PARK, ROAD, SIDEWALK, FELDWEG, HECKE, SCHLEPPER -> false;
            default -> true;
        };
    }

    private static void zelle(float[] f, int x, int z, int rand) {
        for (int j = z - rand; j <= z + 1 + rand; j++) for (int i = x - rand; i <= x + 1 + rand; i++)
            if (i >= 0 && j >= 0 && i < N && j < N) f[j * N + i] = 0;
    }

    private static void kasten(float[] f, float[] b, int k) {
        for (int z = cellOf(b[k + 1]); z <= cellOf(b[k + 3]); z++) for (int x = cellOf(b[k]); x <= cellOf(b[k + 2]); x++) zelle(f, x, z, 1);
    }

    /** Abstand in Zellen zur nächsten Ecke mit null, zwei Durchgänge mit kleiner Maske. */
    private static void abstand(float[] f) {
        for (int k = 0; k < f.length; k++) if (f[k] > 0) f[k] = 1e6f;
        final float g = 1.4142f, s = 2.2361f;
        for (int j = 0; j < N; j++) for (int i = 0; i < N; i++) {
            int k = j * N + i;
            float v = f[k];
            if (v == 0) continue;
            v = Math.min(v, nimm(f, i - 1, j) + 1); v = Math.min(v, nimm(f, i, j - 1) + 1);
            v = Math.min(v, nimm(f, i - 1, j - 1) + g); v = Math.min(v, nimm(f, i + 1, j - 1) + g);
            v = Math.min(v, nimm(f, i - 2, j - 1) + s); v = Math.min(v, nimm(f, i + 2, j - 1) + s);
            v = Math.min(v, nimm(f, i - 1, j - 2) + s); v = Math.min(v, nimm(f, i + 1, j - 2) + s);
            f[k] = v;
        }
        for (int j = N - 1; j >= 0; j--) for (int i = N - 1; i >= 0; i--) {
            int k = j * N + i;
            float v = f[k];
            if (v == 0) continue;
            v = Math.min(v, nimm(f, i + 1, j) + 1); v = Math.min(v, nimm(f, i, j + 1) + 1);
            v = Math.min(v, nimm(f, i + 1, j + 1) + g); v = Math.min(v, nimm(f, i - 1, j + 1) + g);
            v = Math.min(v, nimm(f, i + 2, j + 1) + s); v = Math.min(v, nimm(f, i - 2, j + 1) + s);
            v = Math.min(v, nimm(f, i + 1, j + 2) + s); v = Math.min(v, nimm(f, i - 1, j + 2) + s);
            f[k] = v;
        }
    }
    private static float nimm(float[] f, int i, int j) { return i < 0 || j < 0 || i >= N || j >= N ? 1e6f : f[j * N + i]; }

    private static void glaetten(float[] f, int r) {
        float[] t = new float[f.length];
        for (int j = r; j < N - r; j++) for (int i = r; i < N - r; i++) {
            float s = 0;
            for (int b = -r; b <= r; b++) for (int a = -r; a <= r; a++) s += f[(j + b) * N + i + a];
            t[j * N + i] = s / ((2 * r + 1) * (2 * r + 1));
        }
        System.arraycopy(t, 0, f, 0, f.length);
    }

    private static float wert(int x, int z, int s) {
        int q = x * 374761393 + z * 668265263 + s * 1442695041;
        q = (q ^ (q >>> 13)) * 1274126177;
        return ((q ^ (q >>> 16)) & 0xffff) / 65535f;
    }
    private static float rauschen(float x, float z, int s) {
        int i = (int) Math.floor(x), j = (int) Math.floor(z);
        float u = x - i, v = z - j;
        u = u * u * (3 - 2 * u); v = v * v * (3 - 2 * v);
        float a = wert(i, j, s) * (1 - u) + wert(i + 1, j, s) * u, b = wert(i, j + 1, s) * (1 - u) + wert(i + 1, j + 1, s) * u;
        return a * (1 - v) + b * v;
    }
}
