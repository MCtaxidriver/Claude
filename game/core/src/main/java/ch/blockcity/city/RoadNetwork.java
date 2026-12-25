package ch.blockcity.city;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

import java.util.Random;

/**
 * Strassengraph: Knoten = Kreuzungen/Enden, Kanten = Polylinien (alle 2-4 m ein Punkt), Kurven per Hermite-Spline.
 * Wird vom CityGenerator gebaut ({@link #finish()} am Schluss) und danach nur noch gelesen (allokationsfrei).
 * Rechtsverkehr: Spur = Mittellinie + {@link #LANE} nach rechts der Fahrtrichtung, rechts = (-tz, tx).
 */
public class RoadNetwork {
    public static final float LANE = 1.6f;
    private static final float BIN = 64f;
    private static final int BINS = (int) Math.ceil(CityMap.WORLD_SIZE / BIN);
    public static final float STEP = 3f;

    // ---- Knoten ----
    public float[] nx = new float[256], nz = new float[256];
    public int nodeCount;
    // ---- Kanten ----
    public int[] eFrom = new int[512], eTo = new int[512], ePt0 = new int[512], ePtN = new int[512];
    public float[] eLen = new float[512], eWidth = new float[512], eSpeed = new float[512];
    public boolean[] eBridge = new boolean[512], eGrid = new boolean[512];
    public int edgeCount;
    /** Kanten der Rennstrecke. Verkehr und Zufallsziele lassen sie aus. */
    public int streckeVon = -1, streckeBis = -1;
    public boolean strecke(int e) { return e >= streckeVon && e < streckeBis || ringFrei && ring(e); }
    /** Ringstrasse um die Karte. Während der Inselrunde ist sie für den Verkehr gesperrt. */
    public boolean ringFrei;
    public static boolean ring(int e) { return e >= Neuland.ringVon && e < Neuland.ringBis; }
    // ---- Punkte (alle Kanten hintereinander) ----
    public float[] ptX = new float[8192], ptZ = new float[8192], ptS = new float[8192];
    public int ptCount;

    // ---- Adjazenz (nach finish) ----
    private int[] adjStart, adj;
    // ---- Segment-Index (nach finish) ----
    private int[] binStart, binSegs; // Segment-ID = globaler Punktindex i (Segment i -> i+1 innerhalb einer Kante)
    private boolean[] segValid;
    private int[] segMark; private int markStamp;
    private boolean finished;
    // ---- A* ----
    private float[] aG;
    private int[] aParent, aStamp, heapN;
    private float[] heapF;
    private int stamp;

    public static final class Hit {
        public int edge = -1;
        public float s;        // Bogenlänge ab Kantenanfang (Vorwärtsrichtung from->to)
        public float x, z;     // Punkt auf der Mittellinie
        public float tx, tz;   // Tangente in Vorwärtsrichtung (normiert)
        public float dist;     // Abstand Suchpunkt -> Mittellinie
    }

    // ------------------------------------------------------------------ Aufbau

    public int addNode(float x, float z) {
        if (nodeCount == nx.length) { nx = java.util.Arrays.copyOf(nx, nodeCount * 2); nz = java.util.Arrays.copyOf(nz, nodeCount * 2); }
        nx[nodeCount] = x; nz[nodeCount] = z;
        return nodeCount++;
    }

    /** Gerade Kante. */
    public int addStraight(int a, int b, float width, float speed, boolean grid) {
        float dx = nx[b] - nx[a], dz = nz[b] - nz[a];
        float len = (float) Math.sqrt(dx * dx + dz * dz);
        int n = Math.max(1, Math.round(len / STEP));
        int e = beginEdge(a, b, width, speed, grid);
        for (int i = 0; i <= n; i++) addPoint(nx[a] + dx * i / n, nz[a] + dz * i / n);
        return endEdge(e);
    }

    /**
     * Kurve von a nach b (Hermite). (ta*, tb*) = Richtungen am Anfang/Ende (werden normiert);
     * k = Tangentenstärke relativ zur Distanz (ca. 1.0).
     */
    public int addCurve(int a, int b, float tax, float taz, float tbx, float tbz, float width, float speed, boolean grid) {
        float dx = nx[b] - nx[a], dz = nz[b] - nz[a];
        float chord = (float) Math.sqrt(dx * dx + dz * dz);
        float la = (float) Math.sqrt(tax * tax + taz * taz), lb = (float) Math.sqrt(tbx * tbx + tbz * tbz);
        if (la < 1e-4f) { tax = dx; taz = dz; la = Math.max(chord, 1e-3f); }
        if (lb < 1e-4f) { tbx = dx; tbz = dz; lb = Math.max(chord, 1e-3f); }
        float m = chord * 1.0f;
        float m0x = tax / la * m, m0z = taz / la * m, m1x = tbx / lb * m, m1z = tbz / lb * m;
        int n = Math.max(2, Math.round(chord * 1.12f / STEP));
        int e = beginEdge(a, b, width, speed, grid);
        for (int i = 0; i <= n; i++) {
            float t = (float) i / n, t2 = t * t, t3 = t2 * t;
            float h00 = 2 * t3 - 3 * t2 + 1, h10 = t3 - 2 * t2 + t, h01 = -2 * t3 + 3 * t2, h11 = t3 - t2;
            addPoint(h00 * nx[a] + h10 * m0x + h01 * nx[b] + h11 * m1x, h00 * nz[a] + h10 * m0z + h01 * nz[b] + h11 * m1z);
        }
        // Endpunkte exakt auf die Knoten legen
        ptX[ePt0[e]] = nx[a]; ptZ[ePt0[e]] = nz[a];
        ptX[ptCount - 1] = nx[b]; ptZ[ptCount - 1] = nz[b];
        return endEdge(e);
    }

    private int beginEdge(int a, int b, float width, float speed, boolean grid) {
        if (edgeCount == eFrom.length) {
            int n = edgeCount * 2;
            eFrom = java.util.Arrays.copyOf(eFrom, n); eTo = java.util.Arrays.copyOf(eTo, n);
            ePt0 = java.util.Arrays.copyOf(ePt0, n); ePtN = java.util.Arrays.copyOf(ePtN, n);
            eLen = java.util.Arrays.copyOf(eLen, n); eWidth = java.util.Arrays.copyOf(eWidth, n);
            eSpeed = java.util.Arrays.copyOf(eSpeed, n);
            eBridge = java.util.Arrays.copyOf(eBridge, n); eGrid = java.util.Arrays.copyOf(eGrid, n);
        }
        int e = edgeCount++;
        eFrom[e] = a; eTo[e] = b; eWidth[e] = width; eSpeed[e] = speed; eGrid[e] = grid; eBridge[e] = false;
        ePt0[e] = ptCount; ePtN[e] = 0;
        return e;
    }

    private void addPoint(float x, float z) {
        if (ptCount == ptX.length) {
            int n = ptCount * 2;
            ptX = java.util.Arrays.copyOf(ptX, n); ptZ = java.util.Arrays.copyOf(ptZ, n); ptS = java.util.Arrays.copyOf(ptS, n);
        }
        ptX[ptCount] = x; ptZ[ptCount] = z; ptS[ptCount] = 0;
        ptCount++;
    }

    private int endEdge(int e) {
        int p0 = ePt0[e];
        ePtN[e] = ptCount - p0;
        float s = 0;
        ptS[p0] = 0;
        for (int i = p0 + 1; i < ptCount; i++) {
            float dx = ptX[i] - ptX[i - 1], dz = ptZ[i] - ptZ[i - 1];
            s += (float) Math.sqrt(dx * dx + dz * dz);
            ptS[i] = s;
        }
        eLen[e] = s;
        return e;
    }

    /** Alle Kanten, die über Wasser führen, als Brücke markieren (nach dem Geländebau aufrufen). */
    public void markBridges(CityMap m) { markBridges(m, 0); }
    void markBridges(CityMap m, int ab) {
        for (int e = ab; e < edgeCount; e++) {
            boolean br = false;
            for (int i = ePt0[e]; i < ePt0[e] + ePtN[e]; i++) {
                int cx = CityMap.cellOf(ptX[i]), cz = CityMap.cellOf(ptZ[i]);
                if (m.tile(cx, cz) == CityMap.WATER || m.tile(cx, cz) == CityMap.BRIDGE) { br = true; break; }
            }
            eBridge[e] = br;
        }
    }

    /** Alle Kanten in die Zellkarte schreiben: ROAD (an Land) bzw. BRIDGE (über Wasser). Gebäude/Piste bleiben. */
    public void rasterize(CityMap m) { rasterize(m, 0); }
    void rasterize(CityMap m, int ab) {
        for (int e = ab; e < edgeCount; e++) {
            float r = eWidth[e] * 0.5f + 1.2f;
            // Über Wasser grosszügiger: jede Zelle, die die Fahrbahn auch nur streift, wird Brücke.
            // Sonst entstehen bei schrägen/kurvigen Brücken Lücken, an denen Autos wie an einer Wand abprallen.
            boolean overWater = false;
            for (int i = ePt0[e]; i < ePt0[e] + ePtN[e] && !overWater; i++) {
                byte t0 = m.tile(CityMap.cellOf(ptX[i]), CityMap.cellOf(ptZ[i]));
                overWater = t0 == CityMap.WATER || t0 == CityMap.BRIDGE;
            }
            float rw = overWater ? eWidth[e] * 0.5f + 6.5f : r, rmax = Math.max(r, rw);
            for (int i = ePt0[e]; i < ePt0[e] + ePtN[e]; i++) {
                float x = ptX[i], z = ptZ[i];
                int c0x = CityMap.cellOf(x - rmax), c1x = CityMap.cellOf(x + rmax), c0z = CityMap.cellOf(z - rmax), c1z = CityMap.cellOf(z + rmax);
                for (int cz = c0z; cz <= c1z; cz++)
                    for (int cx = c0x; cx <= c1x; cx++) {
                        if (!CityMap.inside(cx, cz)) continue;
                        float dx = CityMap.cellCenter(cx) - x, dz = CityMap.cellCenter(cz) - z;
                        float d2 = dx * dx + dz * dz;
                        if (d2 > rmax * rmax) continue;
                        int id = CityMap.idx(cx, cz);
                        byte t = m.tiles[id];
                        if (t == CityMap.WATER) { if (d2 <= rw * rw) m.tiles[id] = CityMap.BRIDGE; continue; }
                        if (d2 > r * r) continue;
                        else if (t == CityMap.BUILDING || t == CityMap.RUNWAY || t == CityMap.BRIDGE || t == CityMap.ROAD) continue;
                        else m.tiles[id] = CityMap.ROAD;
                    }
            }
        }
    }

    /** [DEBUG] Zählt Wasserzellen auf der Fahrbahn von Brücken (Mitte und 3.5 m seitlich). Sollte 0 sein. */
    public int bridgeGaps(CityMap m) {
        int gaps = 0;
        for (int e = 0; e < edgeCount; e++) {
            if (!eBridge[e]) continue;
            for (int i = ePt0[e]; i < ePt0[e] + ePtN[e] - 1; i++) {
                float dx = ptX[i + 1] - ptX[i], dz = ptZ[i + 1] - ptZ[i], l = (float) Math.sqrt(dx * dx + dz * dz);
                if (l < 1e-3f) continue;
                for (float t = 0; t < l; t += 1f)
                    for (int k = -1; k <= 1; k++) {
                        float x = ptX[i] + dx / l * t - dz / l * 3.5f * k, z = ptZ[i] + dz / l * t + dx / l * 3.5f * k;
                        if (m.tileAt(x, z) == CityMap.WATER) gaps++;
                    }
            }
        }
        return gaps;
    }

    /** Adjazenz und Suchindex aufbauen. */
    public void finish() {
        int[] deg = new int[nodeCount + 1];
        for (int e = 0; e < edgeCount; e++) { deg[eFrom[e]]++; deg[eTo[e]]++; }
        adjStart = new int[nodeCount + 1];
        for (int i = 0; i < nodeCount; i++) adjStart[i + 1] = adjStart[i] + deg[i];
        adj = new int[adjStart[nodeCount]];
        int[] fill = new int[nodeCount];
        for (int e = 0; e < edgeCount; e++) {
            adj[adjStart[eFrom[e]] + fill[eFrom[e]]++] = e;
            adj[adjStart[eTo[e]] + fill[eTo[e]]++] = e;
        }
        // Segment-Index in Bins
        segValid = new boolean[ptCount];
        segMark = new int[ptCount];
        int[] cnt = new int[BINS * BINS + 1];
        for (int pass = 0; pass < 2; pass++) {
            int[] pos = new int[BINS * BINS];
            for (int e = 0; e < edgeCount; e++) {
                for (int i = ePt0[e]; i < ePt0[e] + ePtN[e] - 1; i++) {
                    segValid[i] = true;
                    int b0x = binOf(Math.min(ptX[i], ptX[i + 1]) - eWidth[e]), b1x = binOf(Math.max(ptX[i], ptX[i + 1]) + eWidth[e]);
                    int b0z = binOf(Math.min(ptZ[i], ptZ[i + 1]) - eWidth[e]), b1z = binOf(Math.max(ptZ[i], ptZ[i + 1]) + eWidth[e]);
                    for (int bz = b0z; bz <= b1z; bz++)
                        for (int bx = b0x; bx <= b1x; bx++) {
                            int b = bz * BINS + bx;
                            if (pass == 0) cnt[b + 1]++;
                            else binSegs[binStart[b] + pos[b]++] = i;
                        }
                }
            }
            if (pass == 0) {
                for (int i = 0; i < BINS * BINS; i++) cnt[i + 1] += cnt[i];
                binStart = cnt;
                binSegs = new int[cnt[BINS * BINS]];
            }
        }
        aG = new float[nodeCount]; aParent = new int[nodeCount]; aStamp = new int[nodeCount];
        heapN = new int[edgeCount * 2 + nodeCount + 16]; heapF = new float[heapN.length];
        finished = true;
    }

    private static int binOf(float w) { return MathUtils.clamp((int) (w / BIN), 0, BINS - 1); }

    // ------------------------------------------------------------------ Abfragen

    public int degree(int node) { return adjStart[node + 1] - adjStart[node]; }
    public int edgeAt(int node, int k) { return adj[adjStart[node] + k]; }
    public int otherNode(int e, int node) { return eFrom[e] == node ? eTo[e] : eFrom[e]; }

    /** Punkt und Tangente (Vorwärtsrichtung from->to) bei Bogenlänge f auf Kante e. Ergebnis in out (x,z,tx,tz). */
    public void sampleForward(int e, float f, Hit out) {
        int p0 = ePt0[e], n = ePtN[e];
        f = MathUtils.clamp(f, 0f, eLen[e]);
        int lo = 0, hi = n - 1;
        while (hi - lo > 1) {
            int mid = (lo + hi) >>> 1;
            if (ptS[p0 + mid] <= f) lo = mid; else hi = mid;
        }
        int i = p0 + lo;
        float seg = ptS[i + 1] - ptS[i];
        float t = seg > 1e-4f ? (f - ptS[i]) / seg : 0f;
        out.x = ptX[i] + (ptX[i + 1] - ptX[i]) * t;
        out.z = ptZ[i] + (ptZ[i + 1] - ptZ[i]) * t;
        float tx = ptX[i + 1] - ptX[i], tz = ptZ[i + 1] - ptZ[i];
        float l = (float) Math.sqrt(tx * tx + tz * tz);
        if (l < 1e-5f) { tx = 0; tz = 1; l = 1; }
        out.tx = tx / l; out.tz = tz / l;
        out.edge = e; out.s = f;
    }

    /** Wie sampleForward, aber in Fahrtrichtung dir (0 = from->to, 1 = to->from) und Bogenlänge s ab Fahrtbeginn. */
    public void sample(int e, int dir, float s, Hit out) {
        if (dir == 0) { sampleForward(e, s, out); return; }
        sampleForward(e, eLen[e] - s, out);
        out.tx = -out.tx; out.tz = -out.tz;
        out.s = s;
    }

    /** Nächster Punkt auf dem Strassennetz innerhalb maxDist. */
    public boolean nearestEdgePoint(float x, float z, float maxDist, Hit out) {
        if (!finished) return false;
        float best = maxDist * maxDist;
        int bi = -1; float bt = 0;
        int rings = Math.max(1, (int) Math.ceil(maxDist / BIN));
        int cbx = binOf(x), cbz = binOf(z);
        for (int bz = Math.max(0, cbz - rings); bz <= Math.min(BINS - 1, cbz + rings); bz++)
            for (int bx = Math.max(0, cbx - rings); bx <= Math.min(BINS - 1, cbx + rings); bx++) {
                int b = bz * BINS + bx;
                for (int k = binStart[b]; k < binStart[b + 1]; k++) {
                    int i = binSegs[k];
                    float ax = ptX[i], az = ptZ[i], dx = ptX[i + 1] - ax, dz = ptZ[i + 1] - az;
                    float l2 = dx * dx + dz * dz;
                    float t = l2 > 1e-6f ? MathUtils.clamp(((x - ax) * dx + (z - az) * dz) / l2, 0f, 1f) : 0f;
                    float qx = ax + dx * t - x, qz = az + dz * t - z;
                    float d2 = qx * qx + qz * qz;
                    if (d2 < best) { best = d2; bi = i; bt = t; }
                }
            }
        if (bi < 0) return false;
        int e = edgeOfPoint(bi);
        float seg = ptS[bi + 1] - ptS[bi];
        sampleForward(e, ptS[bi] + seg * bt, out);
        out.dist = (float) Math.sqrt(best);
        return true;
    }

    private int edgeOfPoint(int pt) {
        int lo = 0, hi = edgeCount - 1; // ePt0 ist aufsteigend
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (ePt0[mid] <= pt) lo = mid; else hi = mid - 1;
        }
        return lo;
    }

    /** Zufälliger Punkt auf einer Strasse (Mittellinie). */
    public boolean randomPointOnRoad(Vector3 out, Random rnd) {
        if (edgeCount == 0) return false;
        for (int t = 0; t < 20; t++) {
            int e = rnd.nextInt(edgeCount);
            if (strecke(e) || eBridge[e] && t < 10) continue;
            if (eLen[e] < 6f) continue;
            float f = rnd.nextFloat() * eLen[e];
            int p0 = ePt0[e], n = ePtN[e], lo = 0, hi = n - 1;
            while (hi - lo > 1) { int mid = (lo + hi) >>> 1; if (ptS[p0 + mid] <= f) lo = mid; else hi = mid; }
            out.set(ptX[p0 + lo], 0, ptZ[p0 + lo]);
            return true;
        }
        return false;
    }

    private final Hit tmpHit = new Hit();

    /** Zufälliger Strassenpunkt im Ring [minD, maxD] um (x, z); out = Mittellinie. */
    public boolean randomPointNear(float x, float z, float minD, float maxD, Random rnd, Hit out) {
        for (int i = 0; i < 24; i++) {
            float a = rnd.nextFloat() * MathUtils.PI2, d = minD + rnd.nextFloat() * (maxD - minD);
            float px = x + MathUtils.sin(a) * d, pz = z + MathUtils.cos(a) * d;
            if (px < 0 || pz < 0 || px > CityMap.WORLD_SIZE || pz > CityMap.WORLD_SIZE) continue;
            if (nearestEdgePoint(px, pz, 30f, out) && !strecke(out.edge)) {
                float dx = out.x - x, dz = out.z - z, dd = (float) Math.sqrt(dx * dx + dz * dz);
                if (dd >= minD * 0.8f && dd <= maxD * 1.2f) return true;
            }
        }
        return false;
    }

    /** Route von Weltpunkt A nach Weltpunkt B (Knotenfolge wie {@link #route}); -1 wenn kein Weg. */
    public int routeBetween(float ax, float az, float bx, float bz, int[] outNodes) {
        return route(nearestNode(ax, az), nearestNode(bx, bz), outNodes);
    }

    /** Nächster Knoten mit mindestens einer Kante (linear, ~500 Knoten). -1 wenn leer. */
    public int nearestNode(float x, float z) {
        int best = -1; float bd = Float.MAX_VALUE;
        for (int i = 0; i < nodeCount; i++) {
            if (finished && degree(i) == 0) continue;
            float dx = nx[i] - x, dz = nz[i] - z, d = dx * dx + dz * dz;
            if (d < bd) { bd = d; best = i; }
        }
        return best;
    }

    /**
     * A*-Route von Knoten from nach to. Schreibt die Knoten-IDs (from ... to) nach outNodes und gibt die Anzahl zurück,
     * -1 wenn kein Weg (oder outNodes zu klein). Allokationsfrei.
     */
    public int route(int from, int to, int[] outNodes) {
        if (!finished || from < 0 || to < 0 || from >= nodeCount || to >= nodeCount) return -1;
        if (from == to) { if (outNodes.length > 0) { outNodes[0] = from; return 1; } return -1; }
        stamp++;
        int hs = 0;
        aStamp[from] = stamp; aG[from] = 0; aParent[from] = -1;
        hs = push(hs, from, h(from, to));
        // closed-Markierung: negativer Stamp-Trick vermeiden, wir nutzen g-Vergleich (Lazy-Deletion)
        while (hs > 0) {
            int cur = heapN[0];
            float cf = heapF[0];
            hs = pop(hs);
            if (cf > aG[cur] + h(cur, to) + 1e-3f) continue;
            if (cur == to) {
                int n = 0, c = to;
                while (c != -1) { n++; c = aParent[c]; }
                if (n > outNodes.length) return -1;
                c = to;
                for (int i = n - 1; i >= 0; i--) { outNodes[i] = c; c = aParent[c]; }
                return n;
            }
            for (int k = adjStart[cur]; k < adjStart[cur + 1]; k++) {
                int e = adj[k];
                int o = eFrom[e] == cur ? eTo[e] : eFrom[e];
                float g = aG[cur] + eLen[e] * (eBridge[e] ? 0.9f : 1f);
                if (aStamp[o] != stamp || g < aG[o]) {
                    aStamp[o] = stamp; aG[o] = g; aParent[o] = cur;
                    if (hs >= heapN.length) return -1;
                    hs = push(hs, o, g + h(o, to));
                }
            }
        }
        return -1;
    }

    /** Kante zwischen zwei benachbarten Knoten oder -1. */
    public int edgeBetween(int a, int b) {
        for (int k = adjStart[a]; k < adjStart[a + 1]; k++) {
            int e = adj[k];
            if ((eFrom[e] == a && eTo[e] == b) || (eFrom[e] == b && eTo[e] == a)) return e;
        }
        return -1;
    }

    private float h(int a, int b) {
        float dx = nx[a] - nx[b], dz = nz[a] - nz[b];
        return (float) Math.sqrt(dx * dx + dz * dz) * 0.9f;
    }

    private int push(int hs, int node, float f) {
        int i = hs;
        heapN[i] = node; heapF[i] = f;
        while (i > 0) {
            int p = (i - 1) >> 1;
            if (heapF[p] <= heapF[i]) break;
            swap(i, p); i = p;
        }
        return hs + 1;
    }

    private int pop(int hs) {
        hs--;
        heapN[0] = heapN[hs]; heapF[0] = heapF[hs];
        int i = 0;
        while (true) {
            int l = i * 2 + 1, r = l + 1, m = i;
            if (l < hs && heapF[l] < heapF[m]) m = l;
            if (r < hs && heapF[r] < heapF[m]) m = r;
            if (m == i) break;
            swap(i, m); i = m;
        }
        return hs;
    }

    private void swap(int a, int b) {
        int tn = heapN[a]; heapN[a] = heapN[b]; heapN[b] = tn;
        float tf = heapF[a]; heapF[a] = heapF[b]; heapF[b] = tf;
    }

    // ------------------------------------------------------------------ Rendering-Hilfe

    /**
     * Ruft für alle Segment-IDs, deren Mittelpunkt im Zellbereich [cx0,cx1) x [cz0,cz1) liegt, die ID auf out ab.
     * Gibt die Anzahl zurück; out wird nicht über seine Grösse hinaus gefüllt.
     */
    public int segmentsInCells(int cx0, int cz0, int cx1, int cz1, int[] out) {
        if (!finished) return 0;
        float x0 = cx0 * CityMap.CELL, z0 = cz0 * CityMap.CELL, x1 = cx1 * CityMap.CELL, z1 = cz1 * CityMap.CELL;
        int n = 0;
        markStamp++;
        for (int bz = binOf(z0 - 16); bz <= binOf(z1 + 16); bz++)
            for (int bx = binOf(x0 - 16); bx <= binOf(x1 + 16); bx++) {
                int b = bz * BINS + bx;
                for (int k = binStart[b]; k < binStart[b + 1]; k++) {
                    int i = binSegs[k];
                    float mx = (ptX[i] + ptX[i + 1]) * 0.5f, mz = (ptZ[i] + ptZ[i + 1]) * 0.5f;
                    if (mx < x0 || mx >= x1 || mz < z0 || mz >= z1) continue;
                    if (segMark[i] == markStamp) continue;
                    segMark[i] = markStamp;
                    if (n < out.length) out[n++] = i;
                }
            }
        return n;
    }

    public int edgeOfSegment(int seg) { return edgeOfPoint(seg); }

    /** Zwei Strassen treffen sich hier in einer Ecke statt in einem Bogen. */
    public boolean scharf(int node) {
        if (degree(node) != 2) return false;
        float ax = 0, az = 0, dot = 0;
        for (int k = 0; k < 2; k++) {
            int e = edgeAt(node, k), p0 = ePt0[e], q = eFrom[e] == node ? p0 + 1 : p0 + ePtN[e] - 2;
            float dx = ptX[q] - nx[node], dz = ptZ[q] - nz[node], l = (float) Math.sqrt(dx * dx + dz * dz);
            if (l < 1e-4f) return false;
            if (k == 0) { ax = dx / l; az = dz / l; } else dot = ax * dx / l + az * dz / l;
        }
        return dot > -0.9f;
    }

    private float abstand2(int i, float x, float z) {
        float ax = ptX[i], az = ptZ[i], dx = ptX[i + 1] - ax, dz = ptZ[i + 1] - az, l2 = dx * dx + dz * dz;
        float t = l2 > 1e-6f ? MathUtils.clamp(((x - ax) * dx + (z - az) * dz) / l2, 0f, 1f) : 0f;
        float qx = ax + dx * t - x, qz = az + dz * t - z;
        return qx * qx + qz * qz;
    }

    /** Geht die Strasse f an einem Bogen in e über? Dann gehören beide zur selben Fahrbahn. */
    private boolean fortsetzung(int e, int f) {
        for (int k = 0; k < 2; k++) {
            int a = k == 0 ? eFrom[e] : eTo[e];
            if ((eFrom[f] == a || eTo[f] == a) && degree(a) == 2 && !scharf(a)) return true;
        }
        return false;
    }

    /** Liegt (x,z) auf einer anderen Fahrbahn als der von e? rand verbreitert sie auf beiden Seiten. */
    public boolean andereFahrbahn(int e, float x, float z, float rand) {
        if (!finished) return false;
        int b = binOf(z) * BINS + binOf(x);
        for (int k = binStart[b]; k < binStart[b + 1]; k++) {
            int i = binSegs[k];
            float d2 = abstand2(i, x, z);
            if (d2 > 144f) continue;
            int f = edgeOfPoint(i);
            float r = eWidth[f] * .5f + rand;
            if (f == e || r <= 0 || d2 >= r * r || e >= 0 && fortsetzung(e, f)) continue;
            return true;
        }
        return false;
    }

    /** Verläuft das Segment genau auf einer Zellreihe? Dann passt das gekachelte Trottoir daneben. */
    public boolean achsig(int i) {
        float dx = Math.abs(ptX[i + 1] - ptX[i]), dz = Math.abs(ptZ[i + 1] - ptZ[i]);
        float quer = dx < .02f ? ptX[i] : dz < .02f ? ptZ[i] : -1;
        return quer >= 0 && Math.abs(quer - CityMap.cellCenter(CityMap.cellOf(quer))) < .4f;
    }

    /** Kommt eine schräge Strasse mit rand Metern Trottoir der Zelle in die Quere? */
    public boolean schraegeNaehe(int cx, int cz, float rand) {
        if (!finished) return false;
        float x0 = cx * CityMap.CELL, z0 = cz * CityMap.CELL, h = CityMap.CELL * .5f;
        int b = binOf(z0 + h) * BINS + binOf(x0 + h);
        for (int k = binStart[b]; k < binStart[b + 1]; k++) {
            int i = binSegs[k];
            float mx = (ptX[i] + ptX[i + 1]) * .5f, mz = (ptZ[i] + ptZ[i + 1]) * .5f;
            float dx = Math.max(0, Math.abs(mx - x0 - h) - h), dz = Math.max(0, Math.abs(mz - z0 - h) - h);
            if (dx > 9 || dz > 9) continue;
            float r = eWidth[edgeOfPoint(i)] * .5f + rand;
            if (dx * dx + dz * dz < r * r && !achsig(i)) return true;
        }
        return false;
    }
}
