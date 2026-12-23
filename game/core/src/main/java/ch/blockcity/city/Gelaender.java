package ch.blockcity.city;

import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.IntArray;
import com.badlogic.gdx.utils.IntIntMap;
import static ch.blockcity.city.CityMap.*;

/** Geländer aller Brücken als Strecken. Der Renderer zeichnet genau diese Strecken, und an genau diesen halte ich alle auf. */
public final class Gelaender {
    public static final float HOCH = 1f, HALB = .1f;
    /** ax, az, bx, bz und die Richtung (nx, nz) zur Fahrbahn. */
    public final FloatArray g = new FloatArray();
    private final IntIntMap nachSegment = new IntIntMap(), kopf = new IntIntMap();
    private final IntArray weiter = new IntArray(), nummer = new IntArray();
    private final RoadNetwork n;
    private final float[] t = new float[2];

    Gelaender(CityMap m) {
        n = m.roads;
        if (n == null) return;
        for (int e = 0; e < n.edgeCount; e++) if (n.eBridge[e]) for (int i = n.ePt0[e]; i < n.ePt0[e] + n.ePtN[e] - 1; i++) {
            if (!bruecke(m, e, i)) continue;
            float hw = n.eWidth[e] * .5f, ax = n.ptX[i], az = n.ptZ[i], bx = n.ptX[i + 1], bz = n.ptZ[i + 1];
            tangente(n, e, i, t); float t0x = t[0], t0z = t[1];
            tangente(n, e, i + 1, t); float t1x = t[0], t1z = t[1];
            for (int s = -1; s <= 1; s += 2) {
                float px = ax - t0z * hw * s, pz = az + t0x * hw * s, qx = bx - t1z * hw * s, qz = bz + t1x * hw * s;
                // Wo eine andere Strasse einmündet, bleibt das Geländer offen
                if (n.andereFahrbahn(e, px, pz, 1f) || n.andereFahrbahn(e, qx, qz, 1f)) continue;
                float dx = qx - px, dz = qz - pz, l = (float) Math.sqrt(dx * dx + dz * dz);
                if (l < .01f) continue;
                nachSegment.put(i * 2 + (s > 0 ? 1 : 0), g.size / 6 + 1);
                g.addAll(px, pz, qx, qz); g.addAll(dz / l * s, -dx / l * s);
                int nr = g.size / 6 - 1;
                for (int cz = cellOf(Math.min(pz, qz) - HALB); cz <= cellOf(Math.max(pz, qz) + HALB); cz++)
                    for (int cx = cellOf(Math.min(px, qx) - HALB); cx <= cellOf(Math.max(px, qx) + HALB); cx++) {
                        if (!inside(cx, cz)) continue;
                        nummer.add(nr); weiter.add(kopf.get(idx(cx, cz), 0)); kopf.put(idx(cx, cz), nummer.size);
                    }
            }
        }
    }

    /** Führt dieses Strassenstück über Wasser? */
    public static boolean bruecke(CityMap m, int e, int i) {
        RoadNetwork n = m.roads;
        byte a = m.tileAt(n.ptX[i], n.ptZ[i]);
        return n.eBridge[e] && (a == BRIDGE || a == WATER || m.tileAt(n.ptX[i + 1], n.ptZ[i + 1]) == BRIDGE);
    }
    /** Steht am Stück i ein Geländer auf dieser Seite (+1 links, -1 rechts)? */
    public boolean da(int i, int seite) { return nachSegment.containsKey(i * 2 + (seite > 0 ? 1 : 0)); }

    /** Gemittelte Richtung am Punkt j der Kante e. */
    public static void tangente(RoadNetwork n, int e, int j, float[] aus) {
        int p0 = n.ePt0[e], pe = p0 + n.ePtN[e] - 1;
        int a = Math.max(p0, j - 1), b = Math.min(pe, j + 1);
        // Ich verbinde beide Strassenbänder an der Kurve mit derselben Querkante.
        if (j == p0 || j == pe) {
            int k = j == p0 ? n.eFrom[e] : n.eTo[e];
            if (n.degree(k) == 2 && !n.scharf(k)) {
                int f = n.edgeAt(k, 0) == e ? n.edgeAt(k, 1) : n.edgeAt(k, 0);
                int nachbar = n.ePt0[f] + (n.eFrom[f] == k ? 1 : n.ePtN[f] - 2);
                if (j == p0) a = nachbar; else b = nachbar;
            }
        }
        float tx = n.ptX[b] - n.ptX[a], tz = n.ptZ[b] - n.ptZ[a];
        float l = (float) Math.sqrt(tx * tx + tz * tz);
        if (l < 1e-5f) { tx = 0; tz = 1; l = 1; }
        aus[0] = tx / l; aus[1] = tz / l;
    }

    /** Schiebt einen Kreis vom Geländer weg, immer auf die Seite, auf der (sx,sz) liegt. So springt kein schnelles Auto hindurch. */
    boolean stoss(CityMap m, Vector3 pos, float r, float sx, float sz) {
        if (pos.y < -.3f || pos.y > HOCH - .15f || g.size == 0) return false;
        boolean hit = false;
        float w = r + 1.5f; // auch wer schon ein Stück zu weit ist, kommt zurück
        for (int cz = cellOf(pos.z - w); cz <= cellOf(pos.z + w); cz++) for (int cx = cellOf(pos.x - w); cx <= cellOf(pos.x + w); cx++) {
            if (!inside(cx, cz)) continue;
            for (int k = kopf.get(idx(cx, cz), 0); k > 0; k = weiter.items[k - 1]) {
                float[] a = g.items;
                int i = nummer.items[k - 1] * 6;
                float ax = a[i], az = a[i + 1], dx = a[i + 2] - ax, dz = a[i + 3] - az, nx = a[i + 4], nz = a[i + 5];
                float s = (sx - ax) * nx + (sz - az) * nz < 0 ? -1 : 1;
                float t = ((pos.x - ax) * dx + (pos.z - az) * dz) / (dx * dx + dz * dz), ab = ((pos.x - ax) * nx + (pos.z - az) * nz) * s;
                if (t >= 0 && t <= 1) {
                    if (ab >= r + HALB || ab < -1.5f) continue;
                    m.schub(pos, nx * s, nz * s, r + HALB - ab);
                } else {
                    float ex = t < 0 ? ax : a[i + 2], ez = t < 0 ? az : a[i + 3], qx = pos.x - ex, qz = pos.z - ez, d = (float) Math.sqrt(qx * qx + qz * qz);
                    if (d >= r + HALB || d < 1e-3f) continue;
                    m.schub(pos, qx / d, qz / d, r + HALB - d);
                }
                hit = true;
            }
        }
        return hit;
    }

    float strahl(int zelle, float ox, float oy, float oz, float dx, float dy, float dz, float best) {
        for (int k = kopf.get(zelle, 0); k > 0; k = weiter.items[k - 1]) {
            float[] a = g.items;
            int i = nummer.items[k - 1] * 6;
            float nx = a[i + 4], nz = a[i + 5], v = dx * nx + dz * nz;
            if (Math.abs(v) < 1e-5f) continue;
            float t = ((a[i] - ox) * nx + (a[i + 1] - oz) * nz) / v, y = oy + dy * t;
            if (t < 0 || t >= best || y > HOCH || y < -.55f) continue;
            float ex = a[i + 2] - a[i], ez = a[i + 3] - a[i + 1], u = (ox + dx * t - a[i]) * ex + (oz + dz * t - a[i + 1]) * ez;
            if (u >= 0 && u <= ex * ex + ez * ez) best = t;
        }
        return best;
    }
}
