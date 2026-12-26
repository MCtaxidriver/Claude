package ch.blockcity.verkehr;

import ch.blockcity.GameWorld;
import ch.blockcity.city.RoadNetwork;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.IntArray;

/** Ein Weg über das Strassennetz in der rechten Spur, mit runden Ecken. Die Punkte liegen in Kurven dichter, darum fährt jeder dort von selbst langsamer. */
final class Fahrweg {
    float[] x, y, z; int n; float meter;

    /** Weg von a nach b für ein einzelnes Auto. null, wenn keine Strasse hinführt. */
    static Fahrweg suche(GameWorld w, Vector3 a, Vector3 b) {
        RoadNetwork r = w.city.roads; RoadNetwork.Hit ha = new RoadNetwork.Hit(), hb = new RoadNetwork.Hit(); if (!r.nearestEdgePoint(a.x, a.z, 400, ha) || !r.nearestEdgePoint(b.x, b.z, 400, hb)) return null; int ea = ha.edge, eb = hb.edge; float sa = ha.s, sb = hb.s; IntArray l = new IntArray(); float s1;
        if (ea == eb && Math.abs(sa - sb) > 4) { int d = sb > sa ? 0 : 1; l.add(ea * 2 + d); s1 = d == 0 ? sb : r.eLen[eb] - sb; }
        else {
            int m = r.edgeCount * 2; float[] g = new float[m]; int[] kam = new int[m]; java.util.Arrays.fill(g, 1e9f); java.util.PriorityQueue<float[]> p = new java.util.PriorityQueue<>((q, k) -> Float.compare(q[0], k[0])); for (int d = 0; d < 2; d++) { int s = ea * 2 + d; g[s] = d == 0 ? r.eLen[ea] - sa : sa; kam[s] = -1; p.add(new float[]{g[s], s}); } float best = 1e9f; int ende = -1, letzte = -1;
            while (!p.isEmpty()) { float[] c = p.poll(); int s = (int) c[1], e = s / 2, hier = s % 2 == 0 ? r.eTo[e] : r.eFrom[e]; if (c[0] > g[s]) continue; if (c[0] >= best) break; for (int k = 0; k < r.degree(hier); k++) { int f = r.edgeAt(hier, k); if (f >= r.streckeVon && f < r.streckeBis && f != eb) continue; int t = f * 2 + (r.eFrom[f] == hier ? 0 : 1); float zu = f == e ? 400 : dreh(r, s, t) * .5f; if (f == eb) { float d = g[s] + zu + (t % 2 == 0 ? sb : r.eLen[eb] - sb); if (d < best) { best = d; ende = s; letzte = t; } } float d = g[s] + r.eLen[f] + zu; if (d < g[t]) { g[t] = d; kam[t] = s; p.add(new float[]{d, t}); } } }
            if (ende < 0) return null; l.add(letzte); for (int s = ende; s >= 0; s = kam[s]) l.insert(0, s); s1 = letzte % 2 == 0 ? sb : r.eLen[eb] - sb;
        }
        float s0 = l.first() % 2 == 0 ? sa : r.eLen[ea] - sa; Fahrweg f = ziehen(r, l, false, s0, s1); if (f.n < 3) return null; f.hoehe(w); return f;
    }
    void hoehe(GameWorld w) { y = new float[n]; for (int i = 0; i < n; i++) y[i] = w.groundHeight(x[i], z[i], w.city.boden(x[i], z[i]) + 1); }
    private static final RoadNetwork.Hit ha0 = new RoadNetwork.Hit(), hb0 = new RoadNetwork.Hit();
    /** Was Abbiegen kostet. So geht es lieber geradeaus und nie durch eine Spitzkehre. */
    static float dreh(RoadNetwork r, int s, int t) { r.sample(s / 2, s % 2, r.eLen[s / 2], ha0); r.sample(t / 2, t % 2, 0, hb0); float p = ha0.tx * hb0.tx + ha0.tz * hb0.tz; return p < -.2f ? 450 : p < .7f ? 45 : 0; }
    private static float eck(float punkt, float a, float b) { return punkt > .96f ? 0 : Math.min(punkt < -.7f ? 2 : 11, Math.min(a, b) * .42f); }

    /** kante enthält Kante mal zwei plus Richtung. rund: am Ende geht es wieder von vorn los, sonst von s0 auf der ersten bis s1 auf der letzten Kante. */
    static Fahrweg ziehen(RoadNetwork r, IntArray kante, boolean rund, float s0, float s1) {
        FloatArray d = new FloatArray(); RoadNetwork.Hit h = new RoadNetwork.Hit(), h2 = new RoadNetwork.Hit(); int m = kante.size; float spur = RoadNetwork.LANE;
        for (int i = 0; i < m; i++) {
            int e = kante.get(i) / 2, dir = kante.get(i) % 2, e2 = kante.get((i + 1) % m) / 2, dir2 = kante.get((i + 1) % m) % 2, e0 = kante.get((i + m - 1) % m) / 2, dir0 = kante.get((i + m - 1) % m) % 2; boolean erste = !rund && i == 0, letzte = !rund && i == m - 1; float len = r.eLen[e]; r.sample(e, dir, len, h); r.sample(e2, dir2, 0, h2); float punkt = h.tx * h2.tx + h.tz * h2.tz; float ab = letzte ? 0 : eck(punkt, len, r.eLen[e2]); r.sample(e0, dir0, r.eLen[e0], h2); float hx = h2.tx, hz = h2.tz; r.sample(e, dir, 0, h2); float an = erste ? Math.min(s0, len - ab) : eck(hx * h2.tx + hz * h2.tz, r.eLen[e0], len);
            for (float s = an; s <= (letzte ? Math.max(an + 1, s1) : len - ab + .01f); s += 1) { r.sample(e, dir, Math.min(s, len), h); d.add(h.x - h.tz * spur, h.z + h.tx * spur); }
            if (ab > 0) { r.sample(e, dir, len - ab, h); float x0 = h.x - h.tz * spur, z0 = h.z + h.tx * spur, tx = h.tx, tz = h.tz; r.sample(e2, dir2, eck(punkt, len, r.eLen[e2]), h2); float x1 = h2.x - h2.tz * spur, z1 = h2.z + h2.tx * spur; float zug = punkt < -.7f ? 9 : (float) Math.hypot(x1 - x0, z1 - z0) * .38f; int n = Math.max(6, Math.round((float) Math.hypot(x1 - x0, z1 - z0) * 1.2f) + (punkt < -.7f ? 10 : 0));
                for (int k = 1; k < n; k++) { float t = k / (float) n, u = 1 - t, b0 = u * u * u, b1 = 3 * u * u * t, b2 = 3 * u * t * t, b3 = t * t * t; d.add(x0 * b0 + (x0 + tx * zug) * b1 + (x1 - h2.tx * zug) * b2 + x1 * b3, z0 * b0 + (z0 + tz * zug) * b1 + (z1 - h2.tz * zug) * b2 + z1 * b3); } }
        }
        Fahrweg f = new Fahrweg(); int n = d.size / 2; float[] ab = new float[n]; for (int i = 0; i < n; i++) { int a = rund ? Math.floorMod(i - 5, n) : Math.max(0, i - 5), c = rund ? (i + 5) % n : Math.min(n - 1, i + 5); float ax = d.get(i * 2) - d.get(a * 2), az = d.get(i * 2 + 1) - d.get(a * 2 + 1), bx = d.get(c * 2) - d.get(i * 2), bz = d.get(c * 2 + 1) - d.get(i * 2 + 1); float w0 = Math.abs(MathUtils.atan2(ax * bz - az * bx, ax * bx + az * bz)); ab[i] = MathUtils.clamp(6 - w0 * 6.5f, 1.7f, 6); }
        if (!rund) { ab[0] = ab[n - 1] = .4f; } int um = rund ? n * 2 : n; for (int k = 0; k < 2; k++) { for (int i = 1; i < um; i++) ab[i % n] = Math.min(ab[i % n], ab[(i - 1) % n] + .13f); for (int i = um - 1; i > 0; i--) ab[(i - 1) % n] = Math.min(ab[(i - 1) % n], ab[i % n] + .13f); }
        FloatArray o = new FloatArray(); float rest = 0; if (!rund) o.add(d.get(0), d.get(1)); for (int i = 0; i < (rund ? n : n - 1); i++) { int c = (i + 1) % n; float l = (float) Math.hypot(d.get(c * 2) - d.get(i * 2), d.get(c * 2 + 1) - d.get(i * 2 + 1)); f.meter += l; rest += l / ab[i]; while (rest >= 1) { rest -= 1; float t = l < .001f ? 0 : 1 - rest * ab[i] / l; t = MathUtils.clamp(t, 0, 1); o.add(MathUtils.lerp(d.get(i * 2), d.get(c * 2), t), MathUtils.lerp(d.get(i * 2 + 1), d.get(c * 2 + 1), t)); } }
        if (!rund) o.add(d.get(n * 2 - 2), d.get(n * 2 - 1)); f.n = o.size / 2; f.x = new float[f.n]; f.z = new float[f.n]; for (int i = 0; i < f.n; i++) { f.x[i] = o.get(i * 2); f.z[i] = o.get(i * 2 + 1); } return f;
    }
    float[] flach() { float[] o = new float[n * 2]; for (int i = 0; i < n; i++) { o[i * 2] = x[i]; o[i * 2 + 1] = z[i]; } return o; }
    /** Stelle auf dem Weg, s zählt Punkte. */
    Vector3 punkt(float s, Vector3 o) { s = MathUtils.clamp(s, 0, n - 1.001f); int i = (int) s; float q = s - i; return o.set(MathUtils.lerp(x[i], x[i + 1], q), MathUtils.lerp(y[i], y[i + 1], q), MathUtils.lerp(z[i], z[i + 1], q)); }
    float yaw(float s) { int i = MathUtils.clamp((int) s, 0, n - 2), a = Math.max(0, i - 1), b = Math.min(n - 1, i + 2); return MathUtils.atan2(x[b] - x[a], z[b] - z[a]); }
    /** Abstand zweier Punkte an dieser Stelle, das Mass für das Tempo. */
    float schritt(float s) { int i = MathUtils.clamp((int) s, 0, n - 2); return (float) Math.hypot(x[i + 1] - x[i], z[i + 1] - z[i]); }
}
