package ch.blockcity.city;

import com.badlogic.gdx.math.MathUtils;

import java.util.Random;

/**
 * Fährt auf dem {@link RoadNetwork}: merkt sich Kante, Richtung und Bogenlänge, wählt an Knoten die nächste Kante
 * und liefert einen Zielpunkt in der rechten Spur (Pure Pursuit). Allokationsfrei nach der Konstruktion.
 */
public final class RoadFollower {
    public int edge = -1, dir;
    public float s;
    public int nextEdge = -1, nextDir;
    private final RoadNetwork.Hit h = new RoadNetwork.Hit(), h2 = new RoadNetwork.Hit();
    public boolean hasChase; public float chX, chZ; // Verfolgungsziel: Kante mit bester Richtung zum Ziel wählen
    public float tx, tz; // Zielpunkt (nach target())
    public float curve;  // Richtungswechsel (rad) der nächsten ~18 m (nach target())

    public boolean attached() { return edge >= 0; }

    /** Setzt auf die nächste Kante, Richtung passend zu (fx, fz). */
    public boolean attach(RoadNetwork n, float x, float z, float fx, float fz, float maxDist) {
        if (!n.nearestEdgePoint(x, z, maxDist, h)) return false;
        edge = h.edge;
        dir = (h.tx * fx + h.tz * fz) >= 0 ? 0 : 1;
        s = dir == 0 ? h.s : n.eLen[edge] - h.s;
        nextEdge = -1;
        return true;
    }

    public void attach(RoadNetwork.Hit hit, int dir) {
        edge = hit.edge; this.dir = dir;
    }

    public void attachAt(RoadNetwork n, RoadNetwork.Hit hit, int d) {
        edge = hit.edge; dir = d;
        s = d == 0 ? hit.s : n.eLen[edge] - hit.s;
        nextEdge = -1;
    }

    public float remaining(RoadNetwork n) { return edge < 0 ? 0 : n.eLen[edge] - s; }

    /** Knoten am Ende der aktuellen Fahrt. */
    public int endNode(RoadNetwork n) { return dir == 0 ? n.eTo[edge] : n.eFrom[edge]; }

    /**
     * Fortschritt nachführen (Position x,z) und ggf. nächste Kante wählen/wechseln.
     * flee: wenn hasFlee, Wahl der Kante, die vom Punkt wegführt (sonst Zufall).
     */
    public void update(RoadNetwork n, float x, float z, Random rnd, boolean hasFlee, float fleeX, float fleeZ) {
        if (edge < 0) return;
        // Projektion in Fenster [s-4, s+25]
        float len = n.eLen[edge];
        float f0 = dir == 0 ? s : len - s;
        float lo = Math.max(0f, f0 - 4f), hi = Math.min(len, f0 + 25f);
        if (dir == 1) { lo = Math.max(0f, f0 - 25f); hi = Math.min(len, f0 + 4f); }
        float best = Float.MAX_VALUE, bf = f0;
        int p0 = n.ePt0[edge], pn = n.ePtN[edge];
        for (int i = 0; i < pn - 1; i++) {
            float sa = n.ptS[p0 + i], sb = n.ptS[p0 + i + 1];
            if (sb < lo || sa > hi) continue;
            float ax = n.ptX[p0 + i], az = n.ptZ[p0 + i], dx = n.ptX[p0 + i + 1] - ax, dz = n.ptZ[p0 + i + 1] - az;
            float l2 = dx * dx + dz * dz;
            float t = l2 > 1e-6f ? MathUtils.clamp(((x - ax) * dx + (z - az) * dz) / l2, 0f, 1f) : 0f;
            float qx = ax + dx * t - x, qz = az + dz * t - z;
            float d2 = qx * qx + qz * qz;
            if (d2 < best) { best = d2; bf = sa + (sb - sa) * t; }
        }
        s = dir == 0 ? bf : len - bf;
        // Nächste Kante wählen
        if (nextEdge < 0 && len - s < 40f) chooseNext(n, rnd, hasFlee, fleeX, fleeZ);
        // Wechsel
        if (len - s < 2.5f && nextEdge >= 0) {
            edge = nextEdge; dir = nextDir; nextEdge = -1;
            s = 0;
        }
    }

    private void chooseNext(RoadNetwork n, Random rnd, boolean hasFlee, float fx, float fz) {
        int node = endNode(n);
        int deg = n.degree(node);
        if (deg <= 1) { nextEdge = edge; nextDir = 1 - dir; return; } // Sackgasse: wenden
        float bestScore = -1e9f; int be = -1;
        for (int k = 0; k < deg; k++) {
            int e = n.edgeAt(node, k);
            if (e == edge || n.strecke(e) && !n.strecke(edge)) continue;
            float score = rnd.nextFloat() * 2f;
            if (hasChase && !hasFlee) {
                int o = n.otherNode(e, node);
                float ox = n.nx[o] - n.nx[node], oz = n.nz[o] - n.nz[node];
                float tx2 = chX - n.nx[node], tz2 = chZ - n.nz[node];
                float ll = (float) Math.sqrt((ox * ox + oz * oz) * (tx2 * tx2 + tz2 * tz2));
                if (ll > 1e-3f) score += 6f * (ox * tx2 + oz * tz2) / ll;
            }
            if (hasFlee) {
                int o = n.otherNode(e, node);
                float d0 = (n.nx[node] - fx) * (n.nx[node] - fx) + (n.nz[node] - fz) * (n.nz[node] - fz);
                float d1 = (n.nx[o] - fx) * (n.nx[o] - fx) + (n.nz[o] - fz) * (n.nz[o] - fz);
                score += ((float) Math.sqrt(d1) - (float) Math.sqrt(d0)) / 30f;
            }
            if (score > bestScore) { bestScore = score; be = e; }
        }
        if (be < 0) { nextEdge = edge; nextDir = 1 - dir; return; }
        nextEdge = be;
        nextDir = n.eFrom[be] == node ? 0 : 1;
    }

    /** Folgt einer vorgegebenen Route: wählt als nächste Kante die zum Knoten target hin (direkter Nachbar), sonst Zufall. */
    public void forceNext(RoadNetwork n, int e) {
        int node = endNode(n);
        if (e < 0 || (n.eFrom[e] != node && n.eTo[e] != node)) return;
        nextEdge = e; nextDir = n.eFrom[e] == node ? 0 : 1;
    }

    /**
     * Zielpunkt in der rechten Spur look Meter voraus (nach tx/tz). Berechnet auch {@link #curve}.
     * lane = seitlicher Versatz nach rechts.
     */
    public void target(RoadNetwork n, float look, float lane) {
        float len = n.eLen[edge];
        float ss = s + look;
        int e = edge, d = dir;
        if (ss > len) {
            if (nextEdge >= 0) { ss -= len; e = nextEdge; d = nextDir; ss = Math.min(ss, n.eLen[e]); }
            else ss = len;
        }
        n.sample(e, d, ss, h);
        tx = h.x - h.tz * lane;
        tz = h.z + h.tx * lane;
        // Krümmung: Tangenten bei s und s+18
        n.sample(edge, dir, Math.min(s, len), h2);
        float ax = h2.tx, az = h2.tz;
        float s2 = s + 18f;
        int e2 = edge, d2 = dir;
        if (s2 > len) {
            if (nextEdge >= 0) { s2 -= len; e2 = nextEdge; d2 = nextDir; s2 = Math.min(s2, n.eLen[e2]); }
            else s2 = len;
        }
        n.sample(e2, d2, s2, h2);
        float cr = ax * h2.tz - az * h2.tx, dt = ax * h2.tx + az * h2.tz;
        curve = Math.abs((float) Math.atan2(cr, dt));
    }
}
