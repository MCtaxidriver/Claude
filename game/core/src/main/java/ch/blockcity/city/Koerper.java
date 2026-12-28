package ch.blockcity.city;

import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.IntArray;
import com.badlogic.gdx.utils.IntIntMap;
import static ch.blockcity.city.CityMap.*;

/**
 * Feste Körper mit Unter- und Oberkante. Ich lasse {@link Bauplan} einmal durchlaufen und merke mir jeden Quader,
 * den der Renderer zeichnet. Gesucht wird nur über das Haus unter mir und die Zellen, die ich berühre.
 */
public final class Koerper {
    /** So hoch steige ich ohne Sprung. */
    public static final float STUFE = .35f;
    /** Merkmale: First längs x oder z, nur ab mittlerer Grafik, nur für mich fest, nur mit sichtbarem Lifthaus, dünn (hält die Kamera nicht auf). */
    static final int FIRST_X = 1, FIRST_Z = 2, HOCH = 4, LEICHT = 8, LIFT = 16, DUENN = 32;
    /** Lifthäuschen auf dem Dach: Breite, Höhe, Tiefe und Unterkante über der Dachkante. */
    public static final float LIFT_B = 2.4f, LIFT_H = 3f, LIFT_T = 2f, LIFT_Y = .5f;

    static final int N = 8;
    /** x0, y0, z0, x1, y1, z1, Stufe, Merkmale. */
    final FloatArray k = new FloatArray();
    private final CityMap m;
    final ch.blockcity.innen.Tueren tueren;
    /** Körper von Haus i: von[i] bis von[i + 1]. */
    private final int[] von;
    /** Teile, die über das eigene Haus hinausragen, und alles ohne Haus: Ketten pro Zelle. */
    private final IntIntMap kopf = new IntIntMap();
    private final IntArray weiter = new IntArray(), nummer = new IntArray();

    Koerper(CityMap m) {
        this.m = m;
        tueren = m.tueren;
        von = new int[m.buildings.size + 1];
        Sammler s = new Sammler();
        Bauplan plan = new Bauplan(s);
        for (int i = 0; i < m.buildings.size; i++) {
            Building b = m.buildings.get(i);
            von[i] = k.size / N;
            if (b.weg) continue;
            s.haus = i; s.b = b; s.merkmal = 0;
            ch.blockcity.innen.Tuer t = s.t = m.tueren == null ? null : m.tueren.nachHaus[i];
            plan.koerper(b);
            plan.dach(b);
            s.merkmal = HOCH;
            plan.tafel(b);
            if (t != null && ch.blockcity.innen.Stockwerke.dach(t)) {
                s.merkmal = LIFT;
                s.box(ch.blockcity.innen.Stockwerke.dachX(t), b.height + LIFT_Y + LIFT_H / 2, ch.blockcity.innen.Stockwerke.dachZ(t), LIFT_B, LIFT_H, LIFT_T);
            }
        }
        von[m.buildings.size] = k.size / N;
        float[] f = m.festeTeile.items;
        for (int i = 0; i < m.festeTeile.size; i += 6) add(f[i], f[i + 1], f[i + 2], f[i + 3], f[i + 4], f[i + 5], 0);
        for (float[] q : m.kisten) kiste(q);
        frei = new Freisammler();
        bild = new Strassenbild(m, frei);
        for (int i = 0; i < m.buildings.size; i++) {
            Building b = m.buildings.get(i);
            if (b.weg || b.kind != D_SUBURB || b.name != null && plan.eigen(b)) continue;
            bild.zaun(b, m.tueren == null ? null : m.tueren.nachHaus[i]);
        }
    }

    // ------------------------------------------------------------------ Strassenmöbel

    private static final int CHUNK = 16, CHUNKS = SIZE / CHUNK;
    private final byte[] stand = new byte[CHUNKS * CHUNKS];
    private final Strassenbild bild;
    private final Freisammler frei;
    private final int[] segmente = new int[2048];
    private final float[] mast = new float[2];

    /** Möbel merke ich mir erst, wenn jemand in die Nähe kommt, samt den Nachbarfeldern, weil Teile hinüberragen. */
    private void bereit(int cx, int cz) {
        int x = cx / CHUNK, z = cz / CHUNK;
        if (stand[z * CHUNKS + x] == 2) return;
        for (int j = Math.max(0, z - 1); j <= Math.min(CHUNKS - 1, z + 1); j++) for (int i = Math.max(0, x - 1); i <= Math.min(CHUNKS - 1, x + 1); i++) {
            if (stand[j * CHUNKS + i] != 0) continue;
            stand[j * CHUNKS + i] = 1;
            int x0 = i * CHUNK, z0 = j * CHUNK;
            for (int b = z0; b < z0 + CHUNK; b++) for (int a = x0; a < x0 + CHUNK; a++) {
                frei.x = a; frei.z = b;
                if (a >= 512 || b >= 512) bild.fern(a, b);
                bild.zelle(a, b);
                bild.extra(a, b);
            }
            for (float[] q : m.masten) if (cellOf(q[0]) / CHUNK == i && cellOf(q[1]) / CHUNK == j && !m.umgefahren(cellOf(q[0]), cellOf(q[1]))) pfahl(q[0], q[1]);
            if (m.roads == null) continue;
            int n = m.roads.segmentsInCells(x0, z0, x0 + CHUNK, z0 + CHUNK, segmente);
            for (int s = 0; s < n; s++) if (Strassenbild.laterne(m, segmente[s], mast)) {
                float y = m.boden(mast[0], mast[1]);
                add(mast[0] - .11f, y, mast[1] - .11f, mast[0] + .11f, y + 6.2f, mast[1] + .11f, LEICHT);
            }
        }
        stand[z * CHUNKS + x] = 2;
    }

    /** Merkt sich Teile auf dem Boden, am Hang um dessen Höhe versetzt. */
    private final class Freisammler implements Stift {
        int x, z, art;
        @Override public void art(int a) { art = a; }
        @Override public void box(float cx, float cy, float cz, float w, float h, float d) {
            // Flache Dinge und was hoch über den Köpfen hängt, stört niemanden
            if (art == WEICH || cy + h / 2 <= .3f || art == LEICHT && cy - h / 2 > 3) return;
            float y = m.boden(cx, cz);
            add(cx - w / 2, y + cy - h / 2, cz - d / 2, cx + w / 2, y + cy + h / 2, cz + d / 2, art == LEICHT ? Koerper.LEICHT : 0);
        }
        @Override public void roh(float cx, float cy, float cz, float w, float h, float d) { box(cx, cy, cz, w, h, d); }
        @Override public void huelle(float cx, float cy, float cz, float w, float h, float d) { box(cx, cy, cz, w, h, d); }
        @Override public void giebel(float cx, float y, float cz, float w, float h, float d, boolean laengs) { }
        @Override public void stumpf(float x, float z, float a, float b, float y, float nx, float nz, float na, float nb, float ny) { }
        @Override public void farbe(float r, float g, float b) { }
        @Override public void flat(float x0, float z0, float x1, float z1, float y) { }
        @Override public void rotor(float x, float y, float z, float dx, float dy) { }
    }

    int haeuser() { return von.length - 1; }
    int anzahl(int haus) { return von[haus + 1] - von[haus]; }
    int erster(int haus) { return von[haus]; }

    /** Hängt einen Körper in alle Zellen ein, die er berührt, ausser in die des Hauses ohne. */
    private void einhaengen(int nr, int ohne) {
        float[] a = k.items;
        int i = nr * N;
        for (int cz = cellOf(a[i + 2]); cz <= cellOf(a[i + 5]); cz++) for (int cx = cellOf(a[i]); cx <= cellOf(a[i + 3]); cx++) {
            if (!inside(cx, cz) || ohne >= 0 && m.buildingId[idx(cx, cz)] == ohne) continue;
            int z = idx(cx, cz);
            nummer.add(nr);
            weiter.add(kopf.get(z, 0));
            kopf.put(z, nummer.size);
        }
    }

    /** Freier Körper ohne Haus, mit Höhen über dem Meer. */
    public void add(float x0, float y0, float z0, float x1, float y1, float z1, int merkmal) {
        if (Math.min(y1 - y0, Math.min(x1 - x0, z1 - z0)) < .5f) merkmal |= DUENN;
        k.addAll(x0, y0, z0, x1); k.addAll(y1, z1, STUFE, merkmal);
        einhaengen(k.size / N - 1, -1);
    }

    /** Nimmt lose Möbel aus der Welt, deren Mitte nahe bei (x,z) liegt. Der Körper bleibt in der Liste, trifft aber nichts mehr. */
    void entferne(float x, float z, float r) { int c = idx(cellOf(x), cellOf(z)); bereit(cellOf(x), cellOf(z)); for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) for (int n = kopf.get(c + j * SIZE + i, 0); n > 0; n = weiter.items[n - 1]) { int o = nummer.items[n - 1] * N; float[] a = k.items; float mx = (a[o] + a[o + 3]) / 2 - x, mz = (a[o + 2] + a[o + 5]) / 2 - z; if (((int) a[o + 7] & LEICHT) == 0 && r < 2 || mx * mx + mz * mz > r * r) continue; leer(o); } }
    private void leer(int o) { float[] a = k.items; a[o + 3] = a[o] - 1; a[o + 5] = a[o + 2] - 1; a[o + 1] = a[o + 4] = -1000; }
    void wieder(int x, int z) { if (stand[z / CHUNK * CHUNKS + x / CHUNK] == 0) return; frei.x = x; frei.z = z; bild.zelle(x, z); bild.extra(x, z); int a = Masten.hier(m, x, z, mast4); if (a != Mobiliar.NICHTS) pfahl(mast4[0], mast4[1]); }
    private final float[] mast4 = new float[4];
    private void pfahl(float x, float z) { float y = m.boden(x, z); add(x - .11f, y, z - .11f, x + .11f, y + 5.2f, z + .11f, LEICHT); }
    private final com.badlogic.gdx.utils.ObjectIntMap<float[]> kistenNr = new com.badlogic.gdx.utils.ObjectIntMap<>();
    void kiste(float[] q) { add(q[0], q[1], q[2], q[3], q[4], q[5], 0); kistenNr.put(q, k.size / N - 1); }
    void ohneKiste(float[] q) { int n = kistenNr.remove(q, -1); if (n >= 0) leer(n * N); }

    private boolean gilt(int f, int haus) {
        return ((f & HOCH) == 0 || ch.blockcity.ui.Settings.quality > 0) && ((f & LIFT) == 0 || haus >= 0 && m.lifthaus == haus);
    }

    /** Oberkante an dieser Stelle. Beim Satteldach zählt die Schräge. */
    private static float kante(float[] a, int i, int f, float x, float z) {
        if ((f & (FIRST_X | FIRST_Z)) == 0) return a[i + 4];
        boolean l = (f & FIRST_X) != 0;
        float p = l ? z : x, lo = l ? a[i + 2] : a[i], hi = l ? a[i + 5] : a[i + 3], u = 1 - Math.abs(2 * p - lo - hi) / (hi - lo);
        return a[i + 1] + (a[i + 4] - a[i + 1]) * Math.max(0, Math.min(1, u));
    }

    // ------------------------------------------------------------------ Boden

    /** Höchste Fläche, auf der ich an (x,z) mit den Füssen auf Höhe y stehe, oder -1000. */
    float oben(float x, float z, float y) {
        int cx = cellOf(x), cz = cellOf(z);
        if (!inside(cx, cz)) return -1000;
        bereit(cx, cz);
        float best = -1000;
        int c = idx(cx, cz), nr = m.buildingId[c];
        if (nr >= 0) { boolean hohl = m.hohlesHaus(nr, y); for (int j = von[nr]; j < von[nr + 1]; j++) if (!hohl || !m.imHohlen(k.items, j * N)) best = Math.max(best, oben(j, nr, x, z, y)); }
        for (int n = kopf.get(c, 0); n > 0; n = weiter.items[n - 1]) best = Math.max(best, oben(nummer.items[n - 1], -1, x, z, y));
        return best;
    }
    private float oben(int j, int haus, float x, float z, float y) {
        float[] a = k.items;
        int i = j * N;
        if (x < a[i] || x > a[i + 3] || z < a[i + 2] || z > a[i + 5]) return -1000;
        int f = (int) a[i + 7];
        if (!gilt(f, haus)) return -1000;
        float o = kante(a, i, f, x, z);
        return y >= o - a[i + 6] ? o : -1000;
    }

    // ------------------------------------------------------------------ Stoss

    /** Schiebt einen Kreis aus allem, was höher als eine Stufe ist. leicht: auch Laternen, Bänke und Ähnliches zählen. */
    boolean stoss(Vector3 pos, float radius, boolean leicht) {
        boolean hit = false;
        int cx0 = cellOf(pos.x - radius), cx1 = cellOf(pos.x + radius), cz0 = cellOf(pos.z - radius), cz1 = cellOf(pos.z + radius);
        int a = -1, b = -1, c = -1;
        for (int cz = cz0; cz <= cz1; cz++) for (int cx = cx0; cx <= cx1; cx++) {
            if (!inside(cx, cz)) continue;
            bereit(cx, cz);
            int z = idx(cx, cz), nr = m.buildingId[z];
            if (nr >= 0 && nr != a && nr != b && nr != c) {
                c = b; b = a; a = nr;
                boolean hohl = m.hohlesHaus(nr, pos.y); for (int j = von[nr]; j < von[nr + 1]; j++) if (!hohl || !m.imHohlen(k.items, j * N)) hit |= stoss(j, nr, pos, radius, leicht);
            }
            for (int n = kopf.get(z, 0); n > 0; n = weiter.items[n - 1]) hit |= stoss(nummer.items[n - 1], -1, pos, radius, leicht);
        }
        return hit;
    }
    /** Tiefste Unterkante zwischen altem und neuem Scheitel, sonst MAX_VALUE. */
    float decke(float x, float z, float alt, float neu, float r) {
        float best = Float.MAX_VALUE;
        int cx = cellOf(x), cz = cellOf(z);
        for (int j = cz - 1; j <= cz + 1; j++) for (int i = cx - 1; i <= cx + 1; i++) {
            if (!inside(i, j)) continue;
            bereit(i, j);
            int q = idx(i, j), nr = m.buildingId[q];
            if (nr >= 0) { boolean hohl = m.hohlesHaus(nr, alt - 1.7f); for (int n = von[nr]; n < von[nr + 1]; n++) if (!hohl || !m.imHohlen(k.items, n * N)) best = Math.min(best, unten(n, nr, x, z, alt, neu, r)); }
            for (int n = kopf.get(q, 0); n > 0; n = weiter.items[n - 1]) best = Math.min(best, unten(nummer.items[n - 1], -1, x, z, alt, neu, r));
        }
        return best;
    }
    private float unten(int j, int haus, float x, float z, float alt, float neu, float r) {
        float[] a = k.items;
        int i = j * N, f = (int) a[i + 7];
        if (a[i + 1] < alt - .05f || a[i + 1] > neu || x <= a[i] - r || x >= a[i + 3] + r || z <= a[i + 2] - r || z >= a[i + 5] + r) return Float.MAX_VALUE;
        return (f & LEICHT) != 0 || !gilt(f, haus) ? Float.MAX_VALUE : a[i + 1];
    }
    private boolean stoss(int j, int haus, Vector3 pos, float r, boolean leicht) {
        float[] a = k.items;
        int i = j * N;
        if (pos.y >= a[i + 4] - a[i + 6] || pos.y + 1.7f <= a[i + 1] || pos.x <= a[i] - r || pos.x >= a[i + 3] + r || pos.z <= a[i + 2] - r || pos.z >= a[i + 5] + r) return false;
        int f = (int) a[i + 7];
        if ((f & LEICHT) != 0 && !leicht || !gilt(f, haus)) return false;
        if ((f & (FIRST_X | FIRST_Z)) != 0 && pos.y >= kante(a, i, f, Math.max(a[i], Math.min(a[i + 3], pos.x)), Math.max(a[i + 2], Math.min(a[i + 5], pos.z))) - a[i + 6]) return false;
        return m.boxPush(pos, r, a[i], a[i + 2], a[i + 3], a[i + 5]);
    }

    // ------------------------------------------------------------------ Strahl

    /** Trifft der Strahl etwas in dieser Zelle? alt ist das Haus der vorigen Zelle, das ich schon geprüft habe. */
    float strahl(int zelle, int alt, float yTief, float ox, float oy, float oz, float dx, float dy, float dz, float best, boolean kamera) {
        bereit(zelle % SIZE, zelle / SIZE);
        int nr = m.buildingId[zelle];
        if (nr >= 0 && (nr != alt || m.innen != null) ) { boolean hohl = m.hohlesHaus(nr, yTief); for (int j = von[nr]; j < von[nr + 1]; j++) if (!hohl || !m.imHohlen(k.items, j * N)) best = strahl(j, nr, ox, oy, oz, dx, dy, dz, best, kamera); }
        for (int n = kopf.get(zelle, 0); n > 0; n = weiter.items[n - 1]) best = strahl(nummer.items[n - 1], -1, ox, oy, oz, dx, dy, dz, best, kamera);
        return best;
    }
    private float strahl(int j, int haus, float ox, float oy, float oz, float dx, float dy, float dz, float best, boolean kamera) {
        float[] a = k.items;
        int i = j * N, f = (int) a[i + 7];
        if (kamera && (f & DUENN) != 0 || !gilt(f, haus)) return best;
        float t = ch.blockcity.innen.Raum.quader(ox, oy, oz, dx, dy, dz, a[i], a[i + 1], a[i + 2], a[i + 3], a[i + 4], a[i + 5], best);
        if (t >= best || (f & (FIRST_X | FIRST_Z)) == 0) return t;
        // Satteldach: Ich gehe vom Eintritt in kleinen Schritten weiter, bis der Strahl unter die Schräge taucht
        for (; t < best; t += .4f) {
            float x = ox + dx * t, y = oy + dy * t, z = oz + dz * t;
            if (x < a[i] - .01f || x > a[i + 3] + .01f || z < a[i + 2] - .01f || z > a[i + 5] + .01f || y > a[i + 4] + .01f || y < a[i + 1] - .01f) return best;
            if (y <= kante(a, i, f, x, z)) return t;
        }
        return best;
    }

    // ------------------------------------------------------------------ Mitschreiben

    private final class Sammler implements Stift {
        int haus, merkmal;
        Building b;
        ch.blockcity.innen.Tuer t;

        private void neu(float x0, float y0, float z0, float x1, float y1, float z1, float stufe, int f) {
            f |= merkmal;
            if (Math.min(x1 - x0, z1 - z0) < .5f) f |= DUENN;
            // Verkleidungen und Fensterbänder, die kaum aus der Wand schauen, brauche ich nicht doppelt
            float[] a = k.items;
            if (f == 0) for (int i = von[haus] * N; i < k.size; i += N)
                if ((int) a[i + 7] == 0 && x0 >= a[i] - .3f && x1 <= a[i + 3] + .3f && z0 >= a[i + 2] - .3f && z1 <= a[i + 5] + .3f && y0 >= a[i + 1] - .3f && y1 <= a[i + 4] + .05f) return;
            k.addAll(x0, y0, z0, x1); k.addAll(y1, z1, stufe, f);
            float hx0 = b.x0 * CELL - .7f, hz0 = b.z0 * CELL - .7f, hx1 = b.x1 * CELL + .7f, hz1 = b.z1 * CELL + .7f;
            if (x0 < hx0 || z0 < hz0 || x1 > hx1 || z1 > hz1) einhaengen(k.size / N - 1, haus);
        }
        private void quader(float cx, float cy, float cz, float w, float h, float d) {
            neu(cx - w / 2, cy - h / 2, cz - d / 2, cx + w / 2, cy + h / 2, cz + d / 2, STUFE, 0);
        }
        @Override public void box(float cx, float cy, float cz, float w, float h, float d) {
            if (t == null || !Bauplan.vorDerTuer(t, this, cx, cy, cz, w, h, d)) quader(cx, cy, cz, w, h, d);
        }
        @Override public void roh(float cx, float cy, float cz, float w, float h, float d) { quader(cx, cy, cz, w, h, d); }
        @Override public void huelle(float cx, float cy, float cz, float w, float h, float d) { quader(cx, cy, cz, w, h, d); }
        @Override public void platte(float cx, float cy, float cz, float w, float h, float d) {
            neu(cx - w / 2, cy - h / 2, cz - d / 2, cx + w / 2, cy + h / 2, cz + d / 2, h + STUFE, 0);
        }
        @Override public void giebel(float cx, float y, float cz, float w, float h, float d, boolean laengs) {
            neu(cx - w / 2, y, cz - d / 2, cx + w / 2, y + h, cz + d / 2, .5f, laengs ? FIRST_X : FIRST_Z);
        }
        @Override public void stumpf(float x, float z, float a, float b, float y, float nx, float nz, float na, float nb, float ny) {
            quader((x + nx) / 2, (y + ny) / 2, (z + nz) / 2, a + na, ny - y, b + nb);
        }
        @Override public void farbe(float r, float g, float b) { }
        @Override public void flat(float x0, float z0, float x1, float z1, float y) { }
        @Override public void rotor(float x, float y, float z, float dx, float dy) { }
    }

    /** Hilfe beim Suchen: schreibt die freien Teile rund um einen Punkt auf. */
    public void zeige(float x, float z, float r) {
        for (int j = von[m.buildings.size]; j < k.size / N; j++) {
            float[] a = k.items; int i = j * N;
            if (a[i] < x + r && a[i + 3] > x - r && a[i + 2] < z + r && a[i + 5] > z - r)
                System.out.printf("PRUEF   Teil %.2f..%.2f  %.2f..%.2f  y %.2f..%.2f  %d  (Punkt %.2f %.2f, Boden %d)%n", a[i], a[i + 3], a[i + 2], a[i + 5], a[i + 1], a[i + 4], (int) a[i + 7], x, z, m.tileAt(x, z));
        }
    }
}
