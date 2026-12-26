package ch.blockcity.city;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Random;

import static ch.blockcity.city.CityMap.*;

/**
 * Erzeugt die Inselwelt prozedural aus einem Seed.
 * Hauptinsel: Downtown mit Strassenraster (BLOCK/BORDER), Vororte und Ringstrasse mit Kurven, Hafen im Süden.
 * Weitere Inseln: Waldinsel (See, Berge), Wüsteninsel (Canyon, Kakteen), Ferieninsel (Palmen, Hotels),
 * Flughafeninsel und kleine Inselchen. Brücken verbinden die Inseln; alle Strassen sind im {@link RoadNetwork}.
 */
public class CityGenerator {
    public static final int BLOCK = 9;      // Abstand der Rasterstrassen in Zellen (1 Strasse + 8 Block)
    public static final int BORDER = 6;     // Wasserrand der Welt (Zellen); Gitter-Ursprung der Rasterstrassen

    // Hauptinsel
    public static final int CX = 262, CZ = 262;
    /** Kartenanteile (0..1) von Orten (Places) werden auf dieses Rechteck der Hauptinsel abgebildet. */
    public static final int MAIN_X0 = 170, MAIN_W = 190, MAIN_Z0 = 165, MAIN_H = 190;

    // Flughafen-Rechteck (Zellen); Flughafeninsel liegt im Nordosten
    public static final int AP_X0 = 385, AP_X1 = 503, AP_Z0 = 30, AP_Z1 = 118;

    // Inseln: {cx, cz, r (Zellen)}
    private static final int I_MAIN = 0, I_FOREST = 1, I_DESERT = 2, I_RESORT = 3, I_AIRPORT = 4, I_ISLET = 5;
    private static final float[][] ISL = {
            {CX, CZ, 125}, {95, 100, 70}, {462, 215, 48}, {400, 415, 58},
            {(AP_X0 + AP_X1) / 2f, (AP_Z0 + AP_Z1) / 2f, 0},
            {70, 300, 14}, {45, 225, 10}, {205, 470, 17}, {300, 487, 12}, {485, 335, 14}, {320, 55, 12}, {225, 35, 18}, {40, 400, 13},
    };

    private final Random rnd;
    private final CityMap m;
    private final long seed;
    private final byte[] owner = new byte[SIZE * SIZE];   // Insel-Index + 1 (0 = Wasser)
    private final byte[] shore = new byte[SIZE * SIZE];   // Abstand zum Wasser (Zellen, max 9)
    private final boolean[] lakeCell = new boolean[SIZE * SIZE];
    private RoadNetwork net;
    private final HashSet<Long> builtBlocks = new HashSet<>();
    private final HashSet<Long> usedBlocks = new HashSet<>();
    private final HashMap<Long, Integer> special = new HashMap<>();
    private final int[] curvy = new int[4096];
    private int curvyN;
    private int hotels;
    private int[] hubNodes = new int[ISL.length];

    public CityGenerator(long seed) {
        this.seed = seed;
        this.rnd = new Random(seed);
        this.m = new CityMap();
        m.seed = seed;
    }

    public CityMap generate() {
        net = new RoadNetwork();
        m.roads = net;
        terrain();
        districts();
        airportGround();
        roadsMain();
        roadsIslands();
        roadsBridges();
        Erweiterung neu = new Erweiterung(this, m);
        neu.strassen(nearestOf(ringsOf[I_DESERT], 520 * CELL, 215 * CELL),
                nearestOf(ringsOf[I_RESORT], 400 * CELL, 510 * CELL));
        net.markBridges(m);
        net.rasterize(m);
        if (System.getenv("BLOCKCITY_SCENARIO") != null) System.out.println("[CITY] Brückenlücken: " + net.bridgeGaps(m)); // [DEBUG]
        net.finish();
        m.fusswege.markieren();
        pickSpecials();
        blocks();
        harbor();
        biomes();
        housesAlongRoads();
        poisAndSpawn();
        neu.bauen();
        werkstatt(299,214,"Tuning-Werkstatt");
        werkstatt(462,215,"Wüsten-Tuning");
        werkstatt(460,625,"Tuning Eisenau");
        m.altHaeuser = m.buildings.size; m.altOrte = m.pois.size;
        Neuland neuland = new Neuland(this, m, neu);
        neuland.bauen();
        new Laeden(this, m).bauen();
        neuland.kap();
        if (System.getenv("OHNE33") == null) neuland.raststaetten();
        strassenFrei(m);
        return m;
    }

    /** Was mit einer Ecke auf einer schrägen Strasse steht, kommt weg. Es behält seine Nummer, darum verrutscht nichts anderes. */
    private static void strassenFrei(CityMap m) {
        for (CityMap.Building h : m.buildings) {
            if (h.weg || h.name != null && !h.name.equals("Container")) continue;
            int auf = 0;
            for (float x = h.x0 * CityMap.CELL + .5f; x < h.x1 * CityMap.CELL; x++) for (float z = h.z0 * CityMap.CELL + .5f; z < h.z1 * CityMap.CELL; z++) if (m.roads.andereFahrbahn(-1, x, z, -.3f)) auf++;
            if (auf < 3) continue;
            h.weg = true;
            for (int z = h.z0; z < h.z1; z++) for (int x = h.x0; x < h.x1; x++) { m.tiles[CityMap.idx(x, z)] = CityMap.GRASS; m.buildingId[CityMap.idx(x, z)] = -1; }
        }
    }

    // ------------------------------------------------------------------ Hilfen

    private static float hash2(int x, int z, int s) {
        int h = x * 374761393 + z * 668265263 + s * 1442695041;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xffff) / 65535f;
    }

    private static float smooth(float t) { return t * t * (3 - 2 * t); }

    private float vnoise(float x, float z, int s) {
        int x0 = MathUtils.floor(x), z0 = MathUtils.floor(z);
        float fx = smooth(x - x0), fz = smooth(z - z0);
        float a = hash2(x0, z0, s), b = hash2(x0 + 1, z0, s), c = hash2(x0, z0 + 1, s), d = hash2(x0 + 1, z0 + 1, s);
        return MathUtils.lerp(MathUtils.lerp(a, b, fx), MathUtils.lerp(c, d, fx), fz);
    }

    float fbm(float x, float z, int s) {
        return (vnoise(x, z, s) * 0.55f + vnoise(x * 2.1f, z * 2.1f, s + 7) * 0.3f + vnoise(x * 4.3f, z * 4.3f, s + 13) * 0.15f);
    }

    private int sd() { return (int) (seed & 0xffff); }

    private boolean land(int x, int z) { return inside(x, z) && owner[idx(x, z)] != 0; }
    private int shoreAt(int x, int z) { return inside(x, z) ? shore[idx(x, z)] : 0; }
    private boolean landW(float wx, float wz) { return land(cellOf(wx), cellOf(wz)); }
    private boolean marginW(float wx, float wz, int mg) { int cx = cellOf(wx), cz = cellOf(wz); return land(cx, cz) && shoreAt(cx, cz) >= mg; }

    private static float W(float cell) { return cell * CELL; }

    // ------------------------------------------------------------------ Gelände

    private void terrain() {
        int s = sd();
        float hw = (AP_X1 - AP_X0) / 2f + 6, hh = (AP_Z1 - AP_Z0) / 2f + 6;
        for (int z = 0; z < SIZE; z++)
            for (int x = 0; x < SIZE; x++) {
                int i = idx(x, z);
                float best = 0; int who = 0;
                if (x >= BORDER && z >= BORDER && x < 506 && z < 506) {
                    for (int k = 0; k < ISL.length; k++) {
                        float v;
                        if (k == I_AIRPORT) {
                            float dx = Math.max(Math.abs(x - ISL[k][0]) - hw, 0), dz = Math.max(Math.abs(z - ISL[k][1]) - hh, 0);
                            if (dx > 30 || dz > 30) continue;
                            v = 1f - (float) Math.sqrt(dx * dx + dz * dz) / 16f + 1.5f * (fbm(x * 0.045f, z * 0.045f, s + 31) - 0.5f);
                        } else {
                            float dx = x - ISL[k][0], dz = z - ISL[k][1];
                            float d = (float) Math.sqrt(dx * dx + dz * dz) / ISL[k][2];
                            if (d > 1.45f) continue;
                            float amp = k == I_MAIN ? 0.6f : 0.75f;
                            v = 1f - d + amp * (fbm(x * 0.03f, z * 0.03f, s + k * 5) - 0.5f);
                        }
                        if (v > best) { best = v; who = k + 1; }
                    }
                }
                owner[i] = (byte) who;
                m.tiles[i] = who != 0 ? GRASS : WATER;
            }
        // Küstenabstand (BFS vom Wasser)
        int[] q = new int[SIZE * SIZE];
        int qh = 0, qt = 0;
        java.util.Arrays.fill(shore, (byte) 9);
        for (int i = 0; i < SIZE * SIZE; i++) if (owner[i] == 0) { shore[i] = 0; q[qt++] = i; }
        while (qh < qt) {
            int i = q[qh++];
            int x = i % SIZE, z = i / SIZE;
            int nd = shore[i] + 1;
            if (nd >= 9) continue;
            for (int d = 0; d < 4; d++) {
                int nx = x + (d == 0 ? 1 : d == 1 ? -1 : 0), nz = z + (d == 2 ? 1 : d == 3 ? -1 : 0);
                if (!inside(nx, nz)) continue;
                int ni = idx(nx, nz);
                if (shore[ni] > nd) { shore[ni] = (byte) nd; q[qt++] = ni; }
            }
        }
        // Strand
        for (int z = 0; z < SIZE; z++)
            for (int x = 0; x < SIZE; x++) {
                int i = idx(x, z);
                if (owner[i] == 0) continue;
                int bw = owner[i] - 1 == I_RESORT || owner[i] - 1 >= I_ISLET ? 4 : 2;
                if (owner[i] - 1 == I_DESERT) bw = 1;
                if (shore[i] <= bw) m.tiles[i] = BEACH;
            }
    }

    private void districts() {
        for (int z = 0; z < SIZE; z++)
            for (int x = 0; x < SIZE; x++) {
                int i = idx(x, z);
                int k = owner[i] - 1;
                byte d;
                if (k < 0) d = D_BEACH;
                else if (m.tiles[i] == BEACH) d = D_BEACH;
                else switch (k) {
                    case I_MAIN: {
                        float dx = x - CX, dz = z - CZ, dd = (float) Math.sqrt(dx * dx + dz * dz);
                        if (dd < 45) d = D_DOWNTOWN;
                        else if ((dx < -50 && Math.abs(dz) < 75 && dd < 105) || z > CZ + 88) d = D_INDUSTRIAL;
                        else if (dd < 100) d = D_RESIDENTIAL;
                        else d = D_SUBURB;
                        break;
                    }
                    case I_FOREST: d = D_FOREST; break;
                    case I_DESERT: d = D_DESERT; break;
                    case I_RESORT: d = D_RESORT; break;
                    case I_AIRPORT: d = (x >= AP_X0 && x <= AP_X1 && z >= AP_Z0 && z <= AP_Z1) ? D_AIRPORT : D_SUBURB; break;
                    default: d = D_RESORT;
                }
                m.district[i] = d;
            }
    }

    // ------------------------------------------------------------------ Strassen: Hilfen

    private int node(float cellX, float cellZ) { return net.addNode(cellX * CELL, cellZ * CELL); }

    /** Fügt eine Kurve hinzu, falls sie ganz an Land liegt (margin Zellen Abstand zum Wasser); sonst wird sie verworfen. */
    private int tryCurve(int a, int b, float tax, float taz, float tbx, float tbz, float width, float speed, int margin, boolean markCurvy) {
        int e0 = net.edgeCount, p0 = net.ptCount;
        int e = net.addCurve(a, b, tax, taz, tbx, tbz, width, speed, false);
        for (int i = p0; i < net.ptCount; i++)
            if (!marginW(net.ptX[i], net.ptZ[i], margin)) { net.edgeCount = e0; net.ptCount = p0; return -1; }
        if (markCurvy && curvyN < curvy.length) curvy[curvyN++] = e;
        return e;
    }

    private int tryStraight(int a, int b, float width, float speed, int margin, boolean grid) {
        int e0 = net.edgeCount, p0 = net.ptCount;
        int e = net.addStraight(a, b, width, speed, grid);
        for (int i = p0; i < net.ptCount; i++)
            if (!marginW(net.ptX[i], net.ptZ[i], margin)) { net.edgeCount = e0; net.ptCount = p0; return -1; }
        return e;
    }

    /** Ring von Knoten um (cx,cz); gibt die Knoten-IDs zurück (-1 = nicht möglich) und verbindet sie. */
    private int[] ring(float cx, float cz, float r0, int n, int margin, float jitter, float speed, boolean cv) {
        int[] ids = new int[n];
        float[] px = new float[n], pz = new float[n];
        for (int i = 0; i < n; i++) {
            float a = (i + (rnd.nextFloat() - 0.5f) * jitter) * MathUtils.PI2 / n;
            float r = r0 * (0.9f + rnd.nextFloat() * 0.2f);
            while (r > 9 && !(land(Math.round(cx + MathUtils.sin(a) * r), Math.round(cz + MathUtils.cos(a) * r))
                    && shoreAt(Math.round(cx + MathUtils.sin(a) * r), Math.round(cz + MathUtils.cos(a) * r)) >= margin)) r -= 3f;
            if (r <= 9) { ids[i] = -1; continue; }
            px[i] = cx + MathUtils.sin(a) * r; pz[i] = cz + MathUtils.cos(a) * r;
            ids[i] = node(px[i], pz[i]);
        }
        for (int i = 0; i < n; i++) {
            if (ids[i] < 0) continue;
            int j = (i + 1) % n;
            if (ids[j] < 0) continue;
            int p = (i + n - 1) % n, q = (j + 1) % n;
            float tax = ids[p] >= 0 ? px[j] - px[p] : px[j] - px[i], taz = ids[p] >= 0 ? pz[j] - pz[p] : pz[j] - pz[i];
            float tbx = ids[q] >= 0 ? px[q] - px[i] : px[j] - px[i], tbz = ids[q] >= 0 ? pz[q] - pz[i] : pz[j] - pz[i];
            tryCurve(ids[i], ids[j], tax, taz, tbx, tbz, 8f, speed, 1, cv);
        }
        return ids;
    }

    private int nearestOf(int[] ids, float x, float z) {
        int best = -1; float bd = Float.MAX_VALUE;
        for (int id : ids) {
            if (id < 0) continue;
            float dx = net.nx[id] - x, dz = net.nz[id] - z, d = dx * dx + dz * dz;
            if (d < bd) { bd = d; best = id; }
        }
        return best;
    }

    private void link(int a, int b, float speed, boolean cv) {
        if (a < 0 || b < 0 || a == b) return;
        float dx = net.nx[b] - net.nx[a], dz = net.nz[b] - net.nz[a];
        if (tryCurve(a, b, dx, dz, dx, dz, 8f, speed, 1, cv) < 0) tryStraight(a, b, 8f, speed, 1, false);
    }

    // ------------------------------------------------------------------ Strassen: Hauptinsel

    private int[][] gridNode;
    private int gridN0;   // Index des ersten Gitters
    private int[] mainRing;

    private void roadsMain() {
        int n = (SIZE - 2 * BORDER) / BLOCK + 1;
        gridN0 = 0;
        gridNode = new int[n][n];
        for (int[] r : gridNode) java.util.Arrays.fill(r, -1);
        for (int j = 0; j < n; j++)
            for (int i = 0; i < n; i++) {
                int gx = BORDER + i * BLOCK, gz = BORDER + j * BLOCK;
                if (!land(gx, gz) || owner[idx(gx, gz)] - 1 != I_MAIN) continue;
                float dx = gx - CX, dz = gz - CZ;
                if (dx * dx + dz * dz > 100f * 100f) continue;
                if (shoreAt(gx, gz) < 4) continue;
                gridNode[i][j] = node(gx + 0.5f, gz + 0.5f);
            }
        for (int j = 0; j < n; j++)
            for (int i = 0; i < n; i++) {
                int a = gridNode[i][j];
                if (a < 0) continue;
                if (i + 1 < n && gridNode[i + 1][j] >= 0) tryStraight(a, gridNode[i + 1][j], 8f, 11f, 3, true);
                if (j + 1 < n && gridNode[i][j + 1] >= 0) tryStraight(a, gridNode[i][j + 1], 8f, 11f, 3, true);
            }
        // Ringstrasse um die Stadt (Kurven)
        mainRing = ring(CX, CZ, 116, 22, 4, 0.6f, 15f, true);
        // Zufahrten Raster -> Ring: Randknoten, jeder zweite
        int cnt = 0;
        for (int j = 0; j < n; j++)
            for (int i = 0; i < n; i++) {
                int a = gridNode[i][j];
                if (a < 0) continue;
                boolean edgeNode = i == 0 || j == 0 || i == n - 1 || j == n - 1 || gridNode[i + 1][j] < 0 || gridNode[i - 1][j] < 0
                        || gridNode[i][j + 1] < 0 || gridNode[i][j - 1] < 0;
                if (!edgeNode) continue;
                float dx = net.nx[a] / CELL - CX, dz = net.nz[a] / CELL - CZ;
                if (dx * dx + dz * dz < 70f * 70f) continue;
                if ((cnt++ & 1) == 1) continue;
                int r = nearestOf(mainRing, net.nx[a], net.nz[a]);
                if (r < 0) continue;
                float rx = net.nx[a] - CX * CELL, rz = net.nz[a] - CZ * CELL;
                if (tryCurve(a, r, rx, rz, rx, rz, 8f, 14f, 2, true) < 0) tryStraight(a, r, 8f, 14f, 2, false);
            }
        // Nebenstrasse im Wald/Hügel: innerer Zusatzring in den Vororten
        int[] outer = ring(CX, CZ, 90, 14, 4, 0.8f, 13f, true);
        for (int k = 0; k < outer.length; k += 2) link(outer[k], nearestOf(mainRing, net.nx[Math.max(0, outer[k])], net.nz[Math.max(0, outer[k])]), 13f, true);
        hubNodes[I_MAIN] = nearestOf(mainRing, CX * CELL, CZ * CELL);
        harborPlan();
    }

    private final int[] pierX = new int[5], pierZ = new int[5];
    private int pierN;

    /** Stegbasen an der Südküste der Hauptinsel und Küstenstrasse (Graph). */
    private void harborPlan() {
        int prev = -1;
        for (int i = 0; i < 5; i++) {
            int x = CX - 50 + i * 24;
            int z = CZ + 30;
            while (z < SIZE - BORDER - 2 && land(x, z + 1)) z++;
            if (z >= SIZE - BORDER - 24 || owner[idx(x, z)] - 1 != I_MAIN) continue;
            boolean ok = true;
            for (int zz = z + 1; zz <= z + 16 && ok; zz++) if (inside(x, zz) && land(x, zz)) ok = false;
            if (!ok || !marginW((x + 3) * CELL, (z - 8) * CELL, 1)) continue;
            pierX[pierN] = x; pierZ[pierN] = z; pierN++;
            int a = node(x + 3.5f, z - 8.5f);
            if (prev >= 0) {
                float dx = net.nx[a] - net.nx[prev], dz = net.nz[a] - net.nz[prev];
                if (tryCurve(prev, a, dx, dz, dx, dz, 8f, 12f, 1, false) < 0) tryStraight(prev, a, 8f, 12f, 1, false);
            }
            // Anschluss ans Raster: nächster Knoten der bisherigen Hauptinsel (ohne Hafenknoten)
            int best = -1; float bd = Float.MAX_VALUE;
            for (int n = 0; n < a; n++) {
                float ddx = net.nx[n] - net.nx[a], ddz = net.nz[n] - net.nz[a], d = ddx * ddx + ddz * ddz;
                if (net.nz[n] < net.nz[a] && d < bd && d > 400f) { bd = d; best = n; }
            }
            if (best >= 0 && bd < 120f * 120f * CELL) link(a, best, 12f, false);
            prev = a;
        }
    }

    // ------------------------------------------------------------------ Strassen: andere Inseln

    private final int[][] ringsOf = new int[ISL.length][];

    private void roadsIslands() {
        for (int k = 1; k < ISL.length; k++) {
            if (k == I_AIRPORT) { airportRoads(); continue; }
            if (k >= I_ISLET) continue;
            float cx = ISL[k][0], cz = ISL[k][1], r = ISL[k][2];
            int[] rg = ring(cx, cz, r * 0.55f, k == I_DESERT ? 9 : 12, 4, 0.8f, 14f, true);
            ringsOf[k] = rg;
            // Speichen zu einem Zentrumsknoten
            int hub = node(cx, cz);
            int linked = 0;
            if (shoreAt(Math.round(cx), Math.round(cz)) >= 4) {
                for (int i = 0; i < rg.length; i += 3) if (rg[i] >= 0) {
                    float dx = net.nx[hub] - net.nx[rg[i]], dz = net.nz[hub] - net.nz[rg[i]];
                    if (tryCurve(rg[i], hub, -dx, -dz, dx, dz, 8f, 13f, 3, true) >= 0) linked++;
                }
            }
            hubNodes[k] = linked > 0 ? hub : nearestOf(rg, cx * CELL, cz * CELL);
            if (k == I_FOREST) {
                // See im Wald abseits der Strasse
                int lx = Math.round(cx + r * 0.22f), lz = Math.round(cz - r * 0.2f);
                lake(lx, lz, 9, 6);
            }
        }
    }

    private void lake(int lx, int lz, float rx, float rz) {
        for (int z = lz - 12; z <= lz + 12; z++)
            for (int x = lx - 14; x <= lx + 14; x++) {
                if (!inside(x, z) || !land(x, z)) continue;
                float dx = (x - lx) / rx, dz = (z - lz) / rz;
                float d = dx * dx + dz * dz + 0.5f * (fbm(x * 0.2f, z * 0.2f, 99) - 0.5f);
                if (d < 1f && m.tiles[idx(x, z)] != BEACH) {
                    m.tiles[idx(x, z)] = WATER; owner[idx(x, z)] = 0; lakeCell[idx(x, z)] = true;
                } else if (d < 1.5f && m.tiles[idx(x, z)] == GRASS) m.tiles[idx(x, z)] = BEACH;
            }
    }

    private int apLanding = -1;

    private void airportRoads() {
        int s = node(AP_X0 - 6, AP_Z1 + 7), t = node(AP_X0 - 6, AP_Z0 + 33.5f), e = node(AP_X0 + 7, AP_Z0 + 33.5f);
        int n2 = node(AP_X0 - 6, (AP_Z0 + 33.5f + AP_Z1 + 7) / 2f);
        tryCurve(s, n2, 0, -1, 0, -1, 8f, 16f, 1, false);
        tryCurve(n2, t, 0, -1, 0, -1, 8f, 16f, 1, false);
        tryStraight(t, e, 8f, 12f, 1, false);
        // Rundweg nördlich zum Frachtbereich
        int nn = node(AP_X0 - 6, AP_Z0 + 2);
        tryCurve(t, nn, 0, -1, 0, -1, 8f, 14f, 1, false);
        apLanding = s;
        hubNodes[I_AIRPORT] = s;
    }

    // ------------------------------------------------------------------ Strassen: Brücken

    private void roadsBridges() {
        bridge(I_MAIN, I_FOREST);
        bridge(I_MAIN, I_DESERT);
        bridge(I_MAIN, I_RESORT);
        bridge(I_DESERT, I_AIRPORT);
    }

    private int coast(int island, float fromX, float fromZ, float dirX, float dirZ, boolean wantEnd) {
        // marschiert von (fromX,fromZ) in Richtung dir bis zum Wasser, gibt Knoten ca. 5 Zellen landeinwärts zurück
        float x = fromX, z = fromZ;
        float lastX = x, lastZ = z;
        for (int i = 0; i < 400; i++) {
            x += dirX; z += dirZ;
            int cx = Math.round(x), cz = Math.round(z);
            if (!land(cx, cz) && !(inside(cx, cz) && lakeCell[idx(cx, cz)])) break;
            if (land(cx, cz) && shoreAt(cx, cz) >= 5) { lastX = x; lastZ = z; }
            else if (shoreAt(cx, cz) < 5 && shoreAt(cx, cz) >= 3) { /* Küstennähe: nicht mehr tiefer */ }
            // Wasserzelle im Inneren (See) -> ignorieren: weiter
        }
        return node(lastX, lastZ);
    }

    private void bridge(int ia, int ib) {
        float ax = ia == I_AIRPORT ? ISL[ia][0] : ISL[ia][0], az = ISL[ia][1];
        float bx = ISL[ib][0], bz = ISL[ib][1];
        float dx = bx - ax, dz = bz - az, dd = (float) Math.sqrt(dx * dx + dz * dz);
        dx /= dd; dz /= dd;
        int a, b;
        if (ib == I_AIRPORT) {
            // von der Wüste nordwärts zur Flughafeninsel (Landung im Süden)
            a = coast(ia, ax, az, 0, -1, true);
            b = apLanding;
        } else {
            a = coast(ia, ax, az, dx, dz, true);
            b = coast(ib, bx, bz, -dx, -dz, true);
        }
        if (a < 0 || b < 0) return;
        // Anschluss an das eigene Netz
        connectToIsland(a, ia);
        connectToIsland(b, ib);
        float mx = (net.nx[a] + net.nx[b]) / 2f, mz = (net.nz[a] + net.nz[b]) / 2f;
        float ex = net.nx[b] - net.nx[a], ez = net.nz[b] - net.nz[a], el = (float) Math.sqrt(ex * ex + ez * ez);
        float off = el * 0.06f * (rnd.nextBoolean() ? 1 : -1);
        int mid = net.addNode(mx - ez / el * off, mz + ex / el * off);
        net.addCurve(a, mid, ex, ez, ex, ez, 9f, 20f, false);
        net.addCurve(mid, b, ex, ez, ex, ez, 9f, 20f, false);
    }

    private void connectToIsland(int node, int isl) {
        if (isl == I_AIRPORT) return;
        int[] rg = isl == I_MAIN ? mainRing : ringsOf[isl];
        if (rg == null) return;
        int r = nearestOf(rg, net.nx[node], net.nz[node]);
        if (r >= 0) link(node, r, 14f, false);
    }

    // ------------------------------------------------------------------ Flughafen

    private void airportGround() {
        for (int z = AP_Z0; z <= AP_Z1; z++)
            for (int x = AP_X0; x <= AP_X1; x++) {
                int i = idx(x, z);
                if (!land(x, z)) { owner[i] = (byte) (I_AIRPORT + 1); shore[i] = 5; }
                m.tiles[i] = GRASS;
                m.district[i] = D_AIRPORT;
            }
        // Pisten
        int[] runwayZ = {AP_Z0 + 20, AP_Z0 + 55};
        for (int rz : runwayZ)
            for (int z = rz; z < rz + 5; z++)
                for (int x = AP_X0 + 6; x <= AP_X1 - 6; x++) m.tiles[idx(x, z)] = RUNWAY;
        for (int z = AP_Z0 + 32; z < AP_Z0 + 46; z++)
            for (int x = AP_X0 + 10; x < AP_X0 + 60; x++) m.tiles[idx(x, z)] = PLAZA;
        Building t = building(AP_X0 + 12, AP_Z0 + 36, 20, 6, 15, D_AIRPORT);
        t.name = "Terminal"; t.color = Color.rgba8888(0.8f, 0.85f, 0.9f, 1);
        Building h1 = building(AP_X0 + 40, AP_Z0 + 36, 8, 8, 12, D_AIRPORT);
        h1.name = "Hangar"; h1.color = Color.rgba8888(0.55f, 0.6f, 0.65f, 1);
        m.pois.add(new PointOfInterest("airport", "Flughafen", cellCenter(AP_X0 + 25), cellCenter(AP_Z0 + 34)));
    }

    // ------------------------------------------------------------------ Blöcke (Raster)

    private static long key(int bx, int bz) { return ((long) bx << 20) | bz; }

    private void pickSpecials() {
        int kx = Math.round((CX - BORDER - 1 - 4) / (float) BLOCK), kz = Math.round((CZ - BORDER - 1 - 4) / (float) BLOCK);
        int bx = BORDER + 1 + kx * BLOCK, bz = BORDER + 1 + kz * BLOCK;
        special.put(key(bx, bz), 1);                  // Fernsehturm
        special.put(key(bx - 2 * BLOCK, bz + BLOCK), 2); // Stadion
        special.put(key(bx + BLOCK, bz), 3);          // Park mit Teich
        special.put(key(bx + BLOCK, bz + BLOCK), 4);
        special.put(key(bx + 2 * BLOCK, bz + BLOCK), 4);
        special.put(key(bx + BLOCK, bz - BLOCK), 4);
        for (Long k : special.keySet()) usedBlocks.add(k);
    }

    private boolean blockFree(int bx, int bz) {
        for (int z = bz - 1; z <= bz + 8; z++)
            for (int x = bx - 1; x <= bx + 8; x++) {
                if (!inside(x, z)) return false;
                boolean border = x == bx - 1 || x == bx + 8 || z == bz - 1 || z == bz + 8;
                byte t = m.tiles[idx(x, z)];
                if (border) { if (t != ROAD) { if (!((x == bx - 1 || x == bx + 8) && (z == bz - 1 || z == bz + 8))) return false; } }
                else if (t != GRASS) return false;
            }
        return true;
    }

    private void blocks() {
        for (int bz = BORDER + 1; bz + 8 < SIZE - BORDER; bz += BLOCK) {
            for (int bx = BORDER + 1; bx + 8 < SIZE - BORDER; bx += BLOCK) {
                if (m.district[idx(bx + 4, bz + 4)] == D_AIRPORT) continue;
                if (!blockFree(bx, bz)) continue;
                builtBlocks.add(key(bx, bz));
                byte d = m.district[idx(bx + 4, bz + 4)];
                for (int z = bz; z < bz + 8; z++)
                    for (int x = bx; x < bx + 8; x++) {
                        boolean ring = x == bx || z == bz || x == bx + 7 || z == bz + 7;
                        m.tiles[idx(x, z)] = ring ? SIDEWALK : LOT;
                    }
                int ix = bx + 1, iz = bz + 1;
                Integer sp = special.get(key(bx, bz));
                if (sp != null) {
                    switch (sp) {
                        case 1: tvTower(ix, iz); break;
                        case 2: stadium(ix, iz); break;
                        case 3: bigPark(ix, iz, true); break;
                        default: bigPark(ix, iz, false); break;
                    }
                    continue;
                }
                float r = rnd.nextFloat();
                if (r < 0.07f || d == D_PARK) { park(ix, iz, 6, 6); continue; }
                switch (d) {
                    case D_DOWNTOWN: downtown(ix, iz); break;
                    case D_INDUSTRIAL: industrial(ix, iz); break;
                    case D_BEACH: beachBlock(ix, iz); break;
                    case D_SUBURB: suburb(ix, iz); break;
                    default: residential(ix, iz); break;
                }
            }
        }
    }

    void bigPark(int x0, int z0, boolean pond) {
        for (int z = z0; z < z0 + 6; z++)
            for (int x = x0; x < x0 + 6; x++) {
                int i = idx(x, z);
                m.district[i] = D_PARK;
                int lx = x - x0, lz = z - z0;
                if (pond && lx >= 1 && lx <= 4 && lz >= 1 && lz <= 4) { m.tiles[i] = WATER; continue; }
                if (!pond && (lx == 2 || lz == 2)) { m.tiles[i] = PLAZA; continue; }
                m.tiles[i] = (rnd.nextFloat() < 0.16f && !(pond && (lx == 0 || lz == 0))) ? TREE : PARK;
            }
    }

    private void stadium(int x0, int z0) {
        for (int z = z0; z < z0 + 6; z++)
            for (int x = x0; x < x0 + 6; x++) m.tiles[idx(x, z)] = PLAZA;
        Building b = building(x0, z0, 6, 6, 15, D_RESIDENTIAL);
        b.name = "Stadion"; b.color = Color.rgba8888(0.78f, 0.78f, 0.8f, 1);
    }

    private void tvTower(int x0, int z0) {
        for (int z = z0; z < z0 + 6; z++)
            for (int x = x0; x < x0 + 6; x++) m.tiles[idx(x, z)] = PLAZA;
        Building b = building(x0 + 2, z0 + 2, 2, 2, 39, D_DOWNTOWN);
        b.name = "Fernsehturm"; b.color = Color.rgba8888(0.85f, 0.85f, 0.85f, 1);
    }

    void park(int x0, int z0, int w, int h) {
        for (int z = z0; z < z0 + h; z++)
            for (int x = x0; x < x0 + w; x++) {
                m.tiles[idx(x, z)] = (rnd.nextFloat() < 0.18f) ? TREE : PARK;
            }
    }

    void downtown(int x0, int z0) {
        int n = rnd.nextInt(3);
        if (n == 0) building(x0, z0, 6, 6, 40 + rnd.nextFloat() * 70, D_DOWNTOWN);
        else if (n == 1) {
            building(x0, z0, 6, 3, 25 + rnd.nextFloat() * 50, D_DOWNTOWN);
            building(x0, z0 + 3, 6, 3, 25 + rnd.nextFloat() * 50, D_DOWNTOWN);
        } else {
            building(x0, z0, 3, 3, 20 + rnd.nextFloat() * 60, D_DOWNTOWN);
            building(x0 + 3, z0, 3, 3, 20 + rnd.nextFloat() * 60, D_DOWNTOWN);
            building(x0, z0 + 3, 3, 3, 20 + rnd.nextFloat() * 60, D_DOWNTOWN);
            building(x0 + 3, z0 + 3, 3, 3, 20 + rnd.nextFloat() * 60, D_DOWNTOWN);
        }
    }

    private void residential(int x0, int z0) {
        building(x0, z0, 3, 2, 9 + rnd.nextFloat() * 14, D_RESIDENTIAL);
        building(x0 + 3, z0, 3, 2, 9 + rnd.nextFloat() * 14, D_RESIDENTIAL);
        building(x0, z0 + 4, 3, 2, 9 + rnd.nextFloat() * 14, D_RESIDENTIAL);
        building(x0 + 3, z0 + 4, 3, 2, 9 + rnd.nextFloat() * 14, D_RESIDENTIAL);
    }

    private void suburb(int x0, int z0) {
        for (int i = 0; i < 4; i++) {
            int hx = x0 + (i % 2) * 4, hz = z0 + (i / 2) * 4;
            if (rnd.nextFloat() < 0.85f) building(hx, hz, 2, 2, 4.5f + rnd.nextFloat() * 3, D_SUBURB);
            if (rnd.nextFloat() < 0.4f) m.tiles[idx(hx + (rnd.nextBoolean() ? 2 : 0), hz + 1)] = TREE;
        }
    }

    private void industrial(int x0, int z0) {
        if (rnd.nextBoolean()) {
            building(x0, z0, 6, 4, 8 + rnd.nextFloat() * 6, D_INDUSTRIAL);
            for (int k = 0; k < 6; k += 2)
                if (rnd.nextFloat() < 0.6f) {
                    Building c = building(x0 + k, z0 + 5, 2, 1, rnd.nextBoolean() ? 3 : 6, D_INDUSTRIAL);
                    c.name = "Container";
                }
        } else {
            building(x0, z0, 3, 6, 7 + rnd.nextFloat() * 8, D_INDUSTRIAL);
            building(x0 + 4, z0, 2, 3, 12 + rnd.nextFloat() * 10, D_INDUSTRIAL);
        }
    }

    private void beachBlock(int x0, int z0) {
        if (rnd.nextFloat() < 0.5f) park(x0, z0, 6, 6);
        else building(x0 + 1, z0 + 1, 4, 3, 6 + rnd.nextFloat() * 10, D_BEACH);
    }

    Building building(int x0, int z0, int w, int h, float height, byte kind) {
        Building b = new Building();
        b.x0 = x0; b.z0 = z0; b.x1 = x0 + w; b.z1 = z0 + h;
        b.height = Math.round(height / 3f) * 3f; // Stockwerke à 3 m
        if (b.height < 3) b.height = 3;
        b.kind = kind;
        b.color = buildingColor(kind);
        int id = m.buildings.size;
        m.buildings.add(b);
        for (int z = z0; z < z0 + h; z++)
            for (int x = x0; x < x0 + w; x++) {
                int i = idx(x, z);
                m.tiles[i] = BUILDING;
                m.buildingId[i] = id;
            }
        return b;
    }

    private int buildingColor(byte kind) {
        Color c = new Color();
        switch (kind) {
            case D_DOWNTOWN: {
                float g = 0.45f + rnd.nextFloat() * 0.35f;
                c.set(g, g + rnd.nextFloat() * 0.08f, g + 0.05f + rnd.nextFloat() * 0.12f, 1);
                break;
            }
            case D_INDUSTRIAL: {
                float g = 0.4f + rnd.nextFloat() * 0.25f;
                c.set(g + 0.1f, g, g - 0.05f, 1);
                break;
            }
            case D_BEACH: c.set(0.95f, 0.85f + rnd.nextFloat() * 0.1f, 0.6f + rnd.nextFloat() * 0.3f, 1); break;
            case D_FOREST: c.set(0.5f + rnd.nextFloat() * 0.15f, 0.34f + rnd.nextFloat() * 0.08f, 0.2f, 1); break;
            case D_DESERT: c.set(0.85f + rnd.nextFloat() * 0.08f, 0.68f + rnd.nextFloat() * 0.1f, 0.45f + rnd.nextFloat() * 0.08f, 1); break;
            case D_RESORT: {
                float[][] pal = {{0.98f, 0.98f, 0.95f}, {0.98f, 0.85f, 0.7f}, {0.7f, 0.9f, 0.95f}, {0.98f, 0.75f, 0.75f}};
                float[] p = pal[rnd.nextInt(pal.length)];
                c.set(p[0], p[1], p[2], 1);
                break;
            }
            default: {
                float[][] pal = {{0.85f, 0.55f, 0.45f}, {0.9f, 0.82f, 0.6f}, {0.7f, 0.78f, 0.85f},
                        {0.75f, 0.6f, 0.5f}, {0.95f, 0.95f, 0.9f}, {0.6f, 0.7f, 0.55f}};
                float[] p = pal[rnd.nextInt(pal.length)];
                c.set(p[0], p[1], p[2], 1);
            }
        }
        return Color.rgba8888(c);
    }

    // ------------------------------------------------------------------ Hafen (Süden der Hauptinsel)

    private void harbor() {
        int n = pierN;
        for (int k = 0; k < n; k++) {
            int x = pierX[k], z = pierZ[k];
            for (int zz = z - 6; zz <= z + 14; zz++)
                for (int xx = x; xx < x + 2; xx++) {
                    if (!inside(xx, zz)) continue;
                    int i = idx(xx, zz);
                    if (m.tiles[i] == ROAD || m.tiles[i] == BUILDING) continue;
                    m.tiles[i] = PLAZA;
                }
            if (areaIs(x + 2, z - 3, 1, 1, GRASS, BEACH)) {
                Building crane = building(x + 2, z - 3, 1, 1, 24, D_INDUSTRIAL);
                crane.name = "Crane"; crane.color = Color.rgba8888(0.9f, 0.55f, 0.1f, 1);
            }
            if (rnd.nextFloat() < 0.8f && m.tile(x + 3, z + 10) == WATER && m.tile(x + 4, z + 14) == WATER && m.tile(x + 3, z + 8) == WATER) {
                Building ship = building(x + 3, z + 8, 2, 5, 6, D_BEACH);
                ship.name = "Ship";
                float[][] pal = {{0.7f, 0.15f, 0.12f}, {0.15f, 0.25f, 0.5f}, {0.2f, 0.4f, 0.3f}, {0.25f, 0.25f, 0.28f}};
                float[] c = pal[rnd.nextInt(pal.length)];
                ship.color = Color.rgba8888(c[0], c[1], c[2], 1);
            }
            m.pois.add(new PointOfInterest("boat_slot", "Steg", cellCenter(x - 3), cellCenter(z + 8)));
            m.pois.add(new PointOfInterest("boat_slot", "Steg", cellCenter(x - 3), cellCenter(z + 12)));
            for (int zz = z - 14; zz < z - 4; zz += 2)
                for (int xx = x - 8; xx < x + 8; xx += 3) {
                    if (rnd.nextFloat() > 0.35f) continue;
                    if (!areaIs(xx, zz, 2, 1, GRASS, GRASS)) continue;
                    Building c = building(xx, zz, 2, 1, rnd.nextBoolean() ? 3 : 6, D_INDUSTRIAL);
                    c.name = "Container";
                }
        }
        if (n == 0) {
            for (int x = CX - 40; x <= CX + 40; x += 20) {
                int z = CZ + 40;
                while (z < SIZE - BORDER - 2 && land(x, z)) z++;
                m.pois.add(new PointOfInterest("boat_slot", "Strand", cellCenter(x), cellCenter(z + 3)));
            }
        }
        addBeachBoats(I_RESORT, 3);
        addBeachBoats(I_FOREST, 2);
        addBeachBoats(I_DESERT, 1);
    }

    private void addBeachBoats(int isl, int count) {
        int found = 0;
        for (int t = 0; t < 400 && found < count; t++) {
            float a = rnd.nextFloat() * MathUtils.PI2;
            float x = ISL[isl][0], z = ISL[isl][1];
            int px = Math.round(x), pz = Math.round(z);
            for (int r = 0; r < 150; r++) {
                int cx = Math.round(x + MathUtils.sin(a) * r), cz = Math.round(z + MathUtils.cos(a) * r);
                if (!inside(cx, cz)) break;
                if (!land(cx, cz)) {
                    int bx = Math.round(x + MathUtils.sin(a) * (r + 3)), bz = Math.round(z + MathUtils.cos(a) * (r + 3));
                    if (m.tile(bx, bz) == WATER && m.tile(bx + 2, bz) == WATER && m.tile(bx - 2, bz) == WATER
                            && m.tile(bx, bz + 2) == WATER && m.tile(bx, bz - 2) == WATER) {
                        m.pois.add(new PointOfInterest("boat_slot", "Strand", cellCenter(bx), cellCenter(bz)));
                        found++;
                    }
                    break;
                }
            }
        }
    }

    private boolean areaIs(int x0, int z0, int w, int h, byte a, byte b) {
        for (int z = z0; z < z0 + h; z++)
            for (int x = x0; x < x0 + w; x++) {
                if (!inside(x, z)) return false;
                byte t = m.tiles[idx(x, z)];
                if (t != a && t != b) return false;
            }
        return true;
    }

    // ------------------------------------------------------------------ Biome

    private void rock(int x, int z, int w, int h, float height, byte kind) {
        if (!areaIs(x, z, w, h, GRASS, GRASS)) return;
        for (int zz = z - 1; zz <= z + h; zz++) for (int xx = x - 1; xx <= x + w; xx++)
            if (inside(xx, zz) && roadTile(m.tiles[idx(xx, zz)])) return;
        Building b = building(x, z, w, h, height, kind);
        b.height = Math.max(3f, height);
        b.name = "Rock";
        float g = 0.45f + rnd.nextFloat() * 0.15f;
        if (kind == D_DESERT) b.color = Color.rgba8888(0.78f + rnd.nextFloat() * 0.1f, 0.45f + g * 0.1f, 0.28f, 1);
        else b.color = Color.rgba8888(g, g * 0.97f, g * 0.9f, 1);
    }

    private void biomes() {
        int s = sd();
        for (int z = 0; z < SIZE; z++)
            for (int x = 0; x < SIZE; x++) {
                int i = idx(x, z);
                if (m.tiles[i] != GRASS) continue;
                int k = owner[i] - 1;
                if (k < 0) continue;
                float r = hash2(x, z, 77);
                float cl = fbm(x * 0.09f, z * 0.09f, s + 3);
                byte d = m.district[i];
                switch (d) {
                    case D_FOREST:
                        if (shore[i] < 3) { if (r < 0.04f) m.tiles[i] = TREE; }
                        else if (cl > 0.5f && r < 0.5f) m.tiles[i] = TREE;
                        else if (cl < 0.35f) m.tiles[i] = r < 0.6f ? PARK : TREE;
                        else if (r < 0.12f) m.tiles[i] = TREE;
                        break;
                    case D_DESERT:
                        if (r < 0.035f) m.tiles[i] = TREE; // Kaktus
                        break;
                    case D_RESORT:
                        if (r < 0.05f) m.tiles[i] = TREE; // Palme
                        break;
                    case D_SUBURB: case D_RESIDENTIAL: case D_INDUSTRIAL: case D_DOWNTOWN:
                        if (k == I_MAIN) {
                            if (cl > 0.55f && r < 0.35f) m.tiles[i] = TREE;
                            else if (r < 0.02f) m.tiles[i] = TREE;
                            else if (cl < 0.3f && r < 0.7f) m.tiles[i] = PARK;
                        } else if (k >= I_ISLET && r < 0.1f) m.tiles[i] = TREE;
                        break;
                    default: break;
                }
            }
        // Felsen: Waldinsel = Berge/Hügel, Wüste = Mesas + Canyon
        for (int isl = 0; isl < 3; isl++) {
            int k = isl == 0 ? I_FOREST : isl == 1 ? I_DESERT : I_MAIN;
            float cx = ISL[k][0], cz = ISL[k][1], r = ISL[k][2] * 1.2f;
            int tries = k == I_MAIN ? 500 : 2200;
            for (int t = 0; t < tries; t++) {
                int x = Math.round(cx + (rnd.nextFloat() * 2 - 1) * r), z = Math.round(cz + (rnd.nextFloat() * 2 - 1) * r);
                if (!land(x, z) || owner[idx(x, z)] - 1 != k) continue;
                if (shore[idx(x, z)] < 3) continue;
                if (k == I_FOREST) {
                    if (rnd.nextFloat() > 0.45f) continue;
                    rock(x, z, 1 + rnd.nextInt(2), 1 + rnd.nextInt(2), 4 + rnd.nextInt(3) * 3, D_FOREST);
                } else if (k == I_DESERT) {
                    int w = 1 + rnd.nextInt(3), h = 1 + rnd.nextInt(5);
                    if (rnd.nextBoolean()) { int tt = w; w = h; h = tt; }
                    rock(x, z, w, h, 6 + rnd.nextInt(4) * 3, D_DESERT);
                } else if (m.district[idx(x, z)] == D_SUBURB && rnd.nextFloat() < 0.3f) rock(x, z, 1, 1, 3, D_SUBURB);
            }
        }
        // Berge auf der Waldinsel: mehrere gestapelte Felsmassive
        for (int t = 0; t < 6; t++) {
            float a = rnd.nextFloat() * MathUtils.PI2, rr = 8 + rnd.nextFloat() * 25;
            int mx = Math.round(ISL[I_FOREST][0] + MathUtils.sin(a) * rr - 6), mz = Math.round(ISL[I_FOREST][1] + MathUtils.cos(a) * rr - 6);
            rock(mx, mz, 6, 5, 6, D_FOREST);
            rock(mx + 1, mz + 1, 4, 3, 12, D_FOREST);
            rock(mx + 2, mz + 1, 2, 2, 18, D_FOREST);
        }
        // Canyon-Mesas der Wüste
        for (int t = 0; t < 4; t++) {
            int mx = Math.round(ISL[I_DESERT][0] + (rnd.nextFloat() - 0.5f) * 60), mz = Math.round(ISL[I_DESERT][1] + (rnd.nextFloat() - 0.5f) * 60);
            rock(mx, mz, 7, 3, 9, D_DESERT);
            rock(mx + 1, mz, 4, 3, 15, D_DESERT);
        }
        // Dorfplaetze (Fussgaengerzonen) auf den Biom-Inseln, Hotelturm auf der Ferieninsel
        for (int k = I_FOREST; k <= I_RESORT; k++) {
            int hx = Math.round(ISL[k][0]), hz = Math.round(ISL[k][1]);
            for (int dz = -4; dz <= 4; dz++)
                for (int dx = -4; dx <= 4; dx++) {
                    int i = idx(hx + dx, hz + dz);
                    byte t = m.tiles[i];
                    if (t == GRASS || t == TREE || t == PARK) { m.tiles[i] = PLAZA; }
                }
            if (k == I_RESORT) {
                for (int t = 0; t < 40; t++) {
                    int bx = hx + rnd.nextInt(41) - 20, bz = hz + rnd.nextInt(41) - 20;
                    if (!areaOk(bx - 1, bz - 1, 5, 5)) continue;
                    Building b = building(bx, bz, 3, 3, 21 + rnd.nextInt(3) * 3, D_RESORT);
                    b.name = "Hotel";
                    if (hotels++ >= 3) break;
                }
            }
        }
        // Inselchen: Palmen und Strand
        for (int z = 0; z < SIZE; z++) for (int x = 0; x < SIZE; x++) {
            int i = idx(x, z);
            if (owner[i] - 1 >= I_ISLET && m.tiles[i] == BEACH && hash2(x, z, 5) < 0.12f && shore[i] > 1) m.tiles[i] = TREE;
        }
    }

    // ------------------------------------------------------------------ Häuser entlang der Kurven

    private void housesAlongRoads() {
        RoadNetwork.Hit h = new RoadNetwork.Hit();
        for (int k = 0; k < curvyN; k++) {
            int e = curvy[k];
            float len = net.eLen[e];
            for (float s = 18f; s < len - 14f; s += 19f + rnd.nextFloat() * 12f) {
                net.sampleForward(e, s, h);
                for (int side = -1; side <= 1; side += 2) {
                    if (rnd.nextFloat() < 0.25f) continue;
                    float ox = h.x - h.tz * side * 14f, oz = h.z + h.tx * side * 14f;
                    int cx = cellOf(ox) - 1, cz = cellOf(oz) - 1;
                    if (!inside(cx, cz)) continue;
                    int own = owner[idx(Math.max(0, cx), Math.max(0, cz))] - 1;
                    byte d = m.district[idx(Math.max(0, cx), Math.max(0, cz))];
                    // Zellen frei (Gras/Park/Baum), Abstand zu Strassen
                    boolean ok = true;
                    for (int zz = cz - 1; zz <= cz + 2 && ok; zz++)
                        for (int xx = cx - 1; xx <= cx + 2 && ok; xx++) {
                            if (!inside(xx, zz)) { ok = false; break; }
                            byte t = m.tiles[idx(xx, zz)];
                            boolean core = xx >= cx && xx < cx + 2 && zz >= cz && zz < cz + 2;
                            if (core && t != GRASS && t != PARK && t != TREE) ok = false;
                            if (!core && (t == BUILDING || t == WATER || t == ROAD || t == BRIDGE)) ok = false;
                        }
                    if (!ok) continue;
                    if (d != D_SUBURB && d != D_FOREST && d != D_DESERT && d != D_RESORT && d != D_RESIDENTIAL) continue;
                    byte kind = d == D_RESIDENTIAL ? D_SUBURB : d;
                    float height = kind == D_RESORT ? 6 + rnd.nextInt(3) * 3 : 4.5f + rnd.nextFloat() * 2f;
                    int w = kind == D_RESORT && rnd.nextBoolean() ? 3 : 2;
                    Building b = building(cx, cz, w, 2, height, kind);
                    if (kind == D_FOREST) b.name = "Huette";
                }
            }
        }
    }

    // ------------------------------------------------------------------ Orte

    private long[] blockOf(int cx, int cz) {
        int bx = BORDER + 1 + Math.floorDiv(cx - BORDER - 1, BLOCK) * BLOCK;
        int bz = BORDER + 1 + Math.floorDiv(cz - BORDER - 1, BLOCK) * BLOCK;
        return new long[]{bx, bz};
    }

    /** Nächster gebauter, nicht benutzter Block zu (cx,cz); null wenn keiner. */
    private int[] nearestBlock(int cx, int cz) {
        long[] b0 = blockOf(cx, cz);
        int bx0 = (int) b0[0], bz0 = (int) b0[1];
        for (int r = 0; r < 14; r++)
            for (int dz = -r; dz <= r; dz++)
                for (int dx = -r; dx <= r; dx++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    int bx = bx0 + dx * BLOCK, bz = bz0 + dz * BLOCK;
                    long k = key(bx, bz);
                    if (builtBlocks.contains(k) && !usedBlocks.contains(k)) return new int[]{bx, bz};
                }
        return null;
    }

    /** Freier Hauptinsel-Block mit möglichst kleinem Abstand zum Wasser (Bootshändler braucht Wasser in der Nähe). */
    private int[] coastBlock() {
        int[] best = null; int bs = 99999;
        for (int a = 0; a < 360; a += 6) for (int r = 70; r <= 135; r += 3) {
            int x = CX + Math.round(MathUtils.cosDeg(a) * r), z = CZ + Math.round(MathUtils.sinDeg(a) * r);
            if (!land(x, z) || owner[idx(x, z)] - 1 != I_MAIN) continue;
            int[] bk = nearestBlock(x, z);
            if (bk == null) continue;
            if (shoreAt(bk[0] + 3, bk[1] + 3) < 4) continue;
            int wd = 99999;
            for (int dz = -30; dz <= 30; dz += 2) for (int dx = -30; dx <= 30; dx += 2)
                if (inside(bk[0] + 3 + dx, bk[1] + 3 + dz) && owner[idx(bk[0] + 3 + dx, bk[1] + 3 + dz)] == 0) wd = Math.min(wd, dx * dx + dz * dz);
            if (wd < bs) { bs = wd; best = bk; }
        }
        return best;
    }

    private void poisAndSpawn() {
        String[][] places = {
                {"weapon_shop", "Waffen Bruno", "0.40", "0.45"},
                {"weapon_shop", "Ammo Express", "0.20", "0.25"},
                {"weapon_shop", "Kaliber Kurt", "0.70", "0.70"},
                {"car_shop", "Autohaus Turbo", "0.55", "0.35"},
                {"car_shop", "Occasionen Meier", "0.25", "0.75"},
                {"bike_shop", "Töff-Laden Rocky", "0.35", "0.55"},
                {"boat_shop", "Bootshändler Seeblick", "0.50", "0.88"},
                {"hospital", "Kantonsspital", "0.48", "0.58"},
                {"hospital", "Klinik Nord", "0.30", "0.20"},
                {"police", "Polizeiposten Mitte", "0.42", "0.40"},
                {"police", "Polizeiposten Ost", "0.75", "0.45"},
                {"clothes_shop", "Mode Moritz", "0.50", "0.50"},
                {"bank", "Kantonalbank", "0.46", "0.48"},
                {"gas_station", "Tankstelle", "0.60", "0.62"},

        };
        for (String[] p : places) {
            float fx = Float.parseFloat(p[2]), fz = Float.parseFloat(p[3]);
            int[] bk = p[0].equals("boat_shop") ? coastBlock() : null;
            if (bk == null) bk = nearestBlock(MAIN_X0 + Math.round(fx * MAIN_W), MAIN_Z0 + Math.round(fz * MAIN_H));
            if (bk == null) continue;
            usedBlocks.add(key(bk[0], bk[1]));
            int cx = bk[0] - 1 + 1, cz = bk[1];
            float px = cellCenter(cx + 4), pz = cellCenter(cz);
            Building b = m.buildingId[idx(cx + 2, cz + 2)] >= 0 ? m.buildings.get(m.buildingId[idx(cx + 2, cz + 2)]) : null;
            if (b == null || b.name != null) {
                byte dd = m.district[idx(cx + 4, cz + 4)];
                for (int z = cz + 1; z < cz + 7; z++) for (int x = cx + 1; x < cx + 7; x++) { m.tiles[idx(x, z)] = LOT; m.buildingId[idx(x, z)] = -1; }
                b = building(cx + 1, cz + 1, 6, 5, 9 + rnd.nextFloat() * 6, dd);
            }
            b.name = p[1];
            b.sign = signFor(p[0]);
            if (p[0].equals("bike_shop") || p[0].equals("boat_shop")) b.color = signFor(p[0]);
            m.pois.add(new PointOfInterest(p[0], p[1], px, pz));
        }
        // Läden auf den anderen Inseln (am Strassenrand)
        islandShop(I_DESERT, "car_shop", "Wüsten-Autohaus");
        islandShop(I_DESERT, "gas_station", "Wüsten-Tankstelle");
        islandShop(I_DESERT, "weapon_shop", "Dune Munition");
        islandShop(I_RESORT, "clothes_shop", "Strandmode Mona");
        islandShop(I_RESORT, "car_shop", "Cabrio Palace");
        islandShop(I_RESORT, "luxury_shop", "Luxus-Autohaus Royal");
        islandShop(I_RESORT, "weapon_shop", "Strand Arsenal");
        islandShop(I_FOREST, "car_shop", "Waldgarage Autohaus");
        islandShop(I_FOREST, "weapon_shop", "Jäger Waffen");
        airportPlaneShop();
        islandShop(I_FOREST, "gas_station", "Waldtankstelle");
        islandShop(I_RESORT, "hospital", "Klinik Palmenhain");

        // Spawn: Trottoir nahe Zentrum
        int[] sb = nearestBlock(CX, CZ);
        if (sb != null) m.playerSpawn.set(cellCenter(sb[0] + 3), 0, cellCenter(sb[1]));
        else m.playerSpawn.set(CX * CELL, 0, CZ * CELL);
        freeSpawn();
        m.pois.add(new PointOfInterest("spawn", "Start", m.playerSpawn.x, m.playerSpawn.z));
    }

    /** Spawn auf ein freies Trottoir/Platz-Feld verschieben: 2 Zellen Abstand zu Gebaeuden (Vordaecher/Schilder verdecken sonst die Kamera), Strasse in der Naehe. */
    private void freeSpawn() {
        int sx = CityMap.cellOf(m.playerSpawn.x), sz = CityMap.cellOf(m.playerSpawn.z);
        int bestX = -1, bestZ = -1, best = Integer.MAX_VALUE;
        for (int dz = -60; dz <= 60; dz++)
            for (int dx = -60; dx <= 60; dx++) {
                int x = sx + dx, z = sz + dz;
                byte t = m.tile(x, z);
                if (t != CityMap.SIDEWALK && t != CityMap.PLAZA && t != CityMap.PARK && t != CityMap.LOT) continue;
                boolean ok = true, road = false;
                for (int zz = -2; zz <= 2 && ok; zz++)
                    for (int xx = -2; xx <= 2; xx++) {
                        byte n = m.tile(x + xx, z + zz);
                        if (n == CityMap.BUILDING || n == CityMap.TREE || n == CityMap.WATER) { ok = false; break; }
                        if (CityMap.roadTile(n)) road = true;
                    }
                if (!ok) continue;
                int score = dx * dx + dz * dz + (road ? 0 : 400);
                if (score < best) { best = score; bestX = x; bestZ = z; }
            }
        if (bestX >= 0) m.playerSpawn.set(cellCenter(bestX), 0, cellCenter(bestZ));
    }

    int signFor(String type) {
        switch (type) {
            case "weapon_shop": return Color.rgba8888(0.8f, 0.12f, 0.1f, 1);
            case "car_shop": return Color.rgba8888(0.15f, 0.4f, 0.85f, 1);
            case "luxury_shop": return Color.rgba8888(0.55f, 0.2f, 0.85f, 1);
            case "bike_shop": return Color.rgba8888(0.95f, 0.5f, 0.1f, 1);
            case "boat_shop": return Color.rgba8888(0.1f, 0.5f, 0.8f, 1);
            case "plane_shop": return Color.rgba8888(0.3f, 0.8f, 0.9f, 1);
            case "hospital": return Color.rgba8888(1f, 1f, 1f, 1);
            case "police": return Color.rgba8888(0.1f, 0.15f, 0.55f, 1);
            case "clothes_shop": return Color.rgba8888(0.85f, 0.2f, 0.65f, 1);
            case "bank": return Color.rgba8888(0.9f, 0.7f, 0.1f, 1);
            case "tuning_shop": return Color.rgba8888(0.95f, 0.45f, 0.05f, 1);
            case "food": return Color.rgba8888(0.3f, 0.65f, 0.25f, 1);
            default: return Color.rgba8888(0.95f, 0.85f, 0.15f, 1);
        }
    }

    /** Flugzeughändler auf dem Flughafen-Vorfeld zwischen Terminal und Hangar. */
    private void airportPlaneShop() {
        Building b = building(AP_X0 + 34, AP_Z0 + 36, 4, 4, 7, D_AIRPORT);
        b.name = "Flugzeughändler Skyline"; b.sign = signFor("plane_shop"); b.color = signFor("plane_shop");
        m.pois.add(new PointOfInterest("plane_shop", b.name, cellCenter(AP_X0 + 36), cellCenter(AP_Z0 + 34)));
    }

    private void werkstatt(int x,int z,String name) {
        float[] o=new float[2];
        if (!ch.blockcity.minigames.Sites.find(m,cellCenter(x),cellCenter(z),3,4,1,85,-1,o)) return;
        ch.blockcity.minigames.Sites.belegen(m,o,3,4,false);
        int bx=cellOf(o[0])-1, bz=cellOf(o[1]);
        Building b=building(bx,bz,3,2,6,D_INDUSTRIAL);
        b.name=name;
        b.sign=signFor("tuning_shop");
        m.pois.add(new PointOfInterest("tuning_shop",name,o[0],o[1]-8));
    }

    private void islandFail(String name, int a, int b, int c, int d) { System.out.println("[GEN] islandShop FAILED " + name + " " + a + " " + b + " " + c + " " + d); }
    /** Setzt ein kleines Geschäft neben eine Strasse der Insel. */
    private void islandShop(int isl, String type, String name) {
        RoadNetwork.Hit h = new RoadNetwork.Hit();
        int c1 = 0, c2 = 0, c3 = 0, c4 = 0;
        for (int t = 0; t < 4000; t++) {
            shoreMin = t < 1500 ? 3 : 1; // zweiter Anlauf: Küstenabstand lockern, damit jede Insel ihre Läden bekommt
            float a = rnd.nextFloat() * MathUtils.PI2, rr = ISL[isl][2] * (0.1f + rnd.nextFloat() * 0.8f);
            float x = (ISL[isl][0] + MathUtils.sin(a) * rr) * CELL, z = (ISL[isl][1] + MathUtils.cos(a) * rr) * CELL;
            if (!net.nearestEdgePoint(x, z, 160f, h)) { c1++; continue; }
            if (!land(cellOf(h.x), cellOf(h.z))) { c2++; continue; }
            // Gebäude 4x3 südlich der Strasse: Eingang an der -z-Seite
            for (int side = -1; side <= 3; side += 2) for (int off = 0; off < (shoreMin < 3 ? 8 : 4); off++) {
                int sd = side > 1 ? 1 : -1;
                float dist = 16f + off * 5f;
                float ox = h.x - h.tz * sd * dist, oz = h.z + h.tx * sd * dist;
                int cx = cellOf(ox) - 2, cz = cellOf(oz) - 1;
                if (!areaOk(cx - 1, cz - 2, 6, 6)) { c3++; continue; }
                if (owner[idx(cx, cz)] - 1 != isl) { c4++; continue; }
                byte kind = m.district[idx(cx, cz)];
                for (int zz = cz; zz < cz + 3; zz++) for (int xx = cx; xx < cx + 4; xx++) { m.tiles[idx(xx, zz)] = GRASS; m.buildingId[idx(xx, zz)] = -1; }
                for (int xx = cx - 1; xx < cx + 5; xx++) m.tiles[idx(xx, cz - 1)] = PLAZA;
                Building b = building(cx, cz, 4, 3, 6, kind);
                b.name = name; b.sign = signFor(type);
                if (type.equals("luxury_shop")) b.color = signFor(type);
                m.pois.add(new PointOfInterest(type, name, cellCenter(cx + 2), cellCenter(cz - 1)));
                shoreMin = 3;
                return;
            }
        }
        shoreMin = 3;
        islandFail(name, c1, c2, c3, c4);
    }

    private int shoreMin = 3;
    private boolean areaOk(int x0, int z0, int w, int h) {
        for (int z = z0; z < z0 + h; z++)
            for (int x = x0; x < x0 + w; x++) {
                if (!inside(x, z) || shore[idx(x, z)] < shoreMin) return false;
                byte t = m.tiles[idx(x, z)];
                if (t != GRASS && t != PARK && t != TREE && t != LOT && !(shoreMin < 3 && t == SIDEWALK)) return false;
            }
        return true;
    }
}
