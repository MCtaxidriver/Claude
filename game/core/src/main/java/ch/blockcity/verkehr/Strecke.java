package ch.blockcity.verkehr;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Geschlossene, weiche Linie durch gegebene Punkte (x und z abwechselnd), in gleichen Schritten abgetastet. */
final class Strecke {
    static final float SCHRITT = 6;
    final float[] x, y, z; final int n; final float laenge;
    Strecke(float[] p) {
        int k = p.length / 2; com.badlogic.gdx.utils.FloatArray a = new com.badlogic.gdx.utils.FloatArray(); float rest = 0, lx = p[0], lz = p[1]; a.add(lx, lz);
        for (int i = 0; i < k; i++) {
            float x0 = p[(i + k - 1) % k * 2], z0 = p[(i + k - 1) % k * 2 + 1], x1 = p[i * 2], z1 = p[i * 2 + 1], x2 = p[(i + 1) % k * 2], z2 = p[(i + 1) % k * 2 + 1], x3 = p[(i + 2) % k * 2], z3 = p[(i + 2) % k * 2 + 1];
            for (int j = 1; j <= 400; j++) { float t = j / 400f, qx = cr(x0, x1, x2, x3, t), qz = cr(z0, z1, z2, z3, t), d = (float) Math.hypot(qx - lx, qz - lz); rest += d; lx = qx; lz = qz; if (rest >= SCHRITT) { a.add(qx, qz); rest -= SCHRITT; } }
        }
        if (Math.hypot(a.get(0) - a.get(a.size - 2), a.get(1) - a.get(a.size - 1)) < SCHRITT * .6f) a.size -= 2;
        n = a.size / 2; x = new float[n]; y = new float[n]; z = new float[n]; for (int i = 0; i < n; i++) { x[i] = a.get(i * 2); z[i] = a.get(i * 2 + 1); } laenge = n * SCHRITT;
    }
    /** Fertige Punkte im Kreis, genau so wie sie sind. */
    Strecke(float[] p, boolean fertig) { n = p.length / 2; x = new float[n]; y = new float[n]; z = new float[n]; for (int i = 0; i < n; i++) { x[i] = p[i * 2]; z[i] = p[i * 2 + 1]; } laenge = n * SCHRITT; }
    private static float cr(float a, float b, float c, float d, float t) { return .5f * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t * t * t); }
    Vector3 punkt(float s, Vector3 o) { s = ((s % laenge) + laenge) % laenge; float q = s / SCHRITT; int i = (int) q % n, k = (i + 1) % n; q -= (int) q; return o.set(x[i] + (x[k] - x[i]) * q, y[i] + (y[k] - y[i]) * q, z[i] + (z[k] - z[i]) * q); }
    float yaw(float s) { int i = Math.floorMod(Math.round(s / SCHRITT), n), a = Math.floorMod(i - 1, n), b = (i + 1) % n; return MathUtils.atan2(x[b] - x[a], z[b] - z[a]); }
    /** Weg bis zur Stelle, die am nächsten bei x, z liegt. */
    float bei(float px, float pz) { float bd = 1e18f; int b = 0; for (int i = 0; i < n; i++) { float d = (x[i] - px) * (x[i] - px) + (z[i] - pz) * (z[i] - pz); if (d < bd) { bd = d; b = i; } } return b * SCHRITT; }
    void glatt(int mal) { float[] q = new float[n]; for (int r = 0; r < mal; r++) { for (int i = 0; i < n; i++) q[i] = y[i] * .4f + (y[(i + 1) % n] + y[(i + n - 1) % n]) * .3f; System.arraycopy(q, 0, y, 0, n); } }
}
