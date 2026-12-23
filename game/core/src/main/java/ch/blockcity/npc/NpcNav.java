package ch.blockcity.npc;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Character;
import com.badlogic.gdx.math.MathUtils;

/**
 * Wiederverwendbare Fuss-Navigation für NPCs (Fussgänger, Polizisten zu Fuss, Missionsziele, Gangster).
 *
 * Nutzung: pro Figur ein {@code NpcNav nav = new NpcNav();} halten und jeden Frame
 * {@code nav.moveTo(world, figur, zielX, zielZ, tempo, dt)} oder {@code nav.fleeFrom(...)} aufrufen.
 * Die Figur wird dabei über {@link Character#moveWithVelocity} bewegt (Schwerkraft + Gebäudekollision inklusive).
 *
 * Ablauf von moveTo: freie Sichtlinie -> direkt laufen; sonst A*-Pfad über die Stadtzellen
 * (Fenster max. 72x72 Zellen = 576 m, 8 Richtungen), Abkürzungen per Sichtlinie, Neuplanung höchstens alle 1.2 s.
 * Bleibt die Figur hängen, weicht sie seitlich aus und plant neu.
 * Keine Allokationen im Update; die A*-Puffer sind statisch (nur Hauptthread).
 */
public class NpcNav {
    private static final int MAX_PATH = 96;
    private final int[] path = new int[MAX_PATH]; // Zellindizes (CityMap.idx), path[0] = erstes Ziel
    private int pathLen, pathIdx;
    private float planTimer, losTimer, shortcutTimer;
    private boolean losClear;
    private float goalX = Float.NaN, goalZ;
    private float checkTimer = 1f, checkX, checkZ;
    private float sidestepTimer;
    private int sidestepSign = 1;
    private boolean forcePath;
    private float forcePathTimer;
    // Flucht
    private float fleeTimer;
    private float fleeDX, fleeDZ;
    /** Letzte gewählte Laufrichtung (normiert), z.B. für Animation/Debug. */
    public float dirX, dirZ;

    private static final com.badlogic.gdx.math.Vector3 tuerPunkt = new com.badlogic.gdx.math.Vector3();

    /** Vergisst Pfad und Zustand (z.B. nach Teleport oder Zielwechsel). */
    public void reset() {
        pathLen = pathIdx = 0;
        planTimer = losTimer = shortcutTimer = 0;
        goalX = Float.NaN;
        sidestepTimer = 0;
        forcePath = false;
        fleeTimer = 0;
        checkTimer = 1f;
    }

    public boolean hasPath() { return pathLen > 0 && pathIdx < pathLen; }

    /**
     * Läuft Richtung (tx, tz) mit Tempo speed (m/s). Gibt die verbleibende Distanz (xz) zurück.
     * Ist man näher als stopDist, bleibt die Figur stehen (sanft abbremsen).
     */
    public float moveTo(GameWorld w, Character c, float tx, float tz, float speed, float dt) {
        return moveTo(w, c, tx, tz, speed, 0.4f, dt);
    }

    public float moveTo(GameWorld w, Character c, float tx, float tz, float speed, float stopDist, float dt) {
        float dx = tx - c.pos.x, dz = tz - c.pos.z;
        float dist = (float) Math.sqrt(dx * dx + dz * dz);
        if (dist <= stopDist && !(w.city.innen != null && w.city.innen.andereHoehe(c.pos, tx, tz))) {
            c.moveWithVelocity(w, 0, 0, dt);
            return dist;
        }
        CityMap city = w.city;
        if (city.innen != null) { // Haustür und Möbel des offenen Hauses umgehen
            int weg = city.innen.wegpunkt(c.pos, tx, tz, tuerPunkt);
            if (weg == 2) { tx = tuerPunkt.x; tz = tuerPunkt.z; }
            else if (weg == 1) {
                float gx = tuerPunkt.x - c.pos.x, gz = tuerPunkt.z - c.pos.z, gl = (float) Math.sqrt(gx * gx + gz * gz);
                float tempo = Math.min(speed, 3.4f);
                if (gl > 0.05f) c.moveWithVelocity(w, gx / gl * tempo, gz / gl * tempo, dt); else c.moveWithVelocity(w, 0, 0, dt);
                pathLen = pathIdx = 0;
                return dist;
            }
        }
        planTimer -= dt; losTimer -= dt; shortcutTimer -= dt;
        if (forcePath) { forcePathTimer -= dt; if (forcePathTimer <= 0) forcePath = false; }
        // Ziel hat sich deutlich bewegt -> Pfad ungültig
        if (pathLen > 0 && (goalX - tx) * (goalX - tx) + (goalZ - tz) * (goalZ - tz) > 64f) {
            pathLen = pathIdx = 0;
            planTimer = Math.min(planTimer, 0.3f);
        }
        float aimX = tx, aimZ = tz;
        if (pathLen == 0) {
            if (losTimer <= 0) {
                losClear = dist < 4f || lineClear(city, c.pos.x, c.pos.z, tx, tz);
                losTimer = 0.35f;
            }
            if ((!losClear || forcePath) && planTimer <= 0) {
                plan(city, c.pos.x, c.pos.z, tx, tz);
                planTimer = 1.2f;
            }
        }
        if (pathLen > 0) {
            // Wegpunkt erreicht? -> nächster
            while (pathIdx < pathLen) {
                int cell = path[pathIdx];
                float px = CityMap.cellCenter(cell % CityMap.SIZE), pz = CityMap.cellCenter(cell / CityMap.SIZE);
                float ddx = px - c.pos.x, ddz = pz - c.pos.z;
                if (ddx * ddx + ddz * ddz < 9f) pathIdx++; else break;
            }
            // Abkürzung: übernächster Punkt bzw. Ziel direkt sichtbar?
            if (shortcutTimer <= 0 && pathIdx < pathLen) {
                shortcutTimer = 0.3f;
                if (lineClear(city, c.pos.x, c.pos.z, tx, tz)) pathIdx = pathLen;
                else if (pathIdx + 1 < pathLen) {
                    int cell = path[pathIdx + 1];
                    if (lineClear(city, c.pos.x, c.pos.z, CityMap.cellCenter(cell % CityMap.SIZE), CityMap.cellCenter(cell / CityMap.SIZE)))
                        pathIdx++;
                }
            }
            if (pathIdx >= pathLen) {
                pathLen = pathIdx = 0;
            } else {
                int cell = path[pathIdx];
                aimX = CityMap.cellCenter(cell % CityMap.SIZE);
                aimZ = CityMap.cellCenter(cell / CityMap.SIZE);
            }
        }
        float ax = aimX - c.pos.x, az = aimZ - c.pos.z;
        float al = (float) Math.sqrt(ax * ax + az * az);
        if (al < 1e-4f) { c.moveWithVelocity(w, 0, 0, dt); return dist; }
        ax /= al; az /= al;
        // Hängen geblieben? seitlich ausweichen
        if (sidestepTimer > 0) {
            sidestepTimer -= dt;
            float sx = -az * sidestepSign, sz = ax * sidestepSign;
            ax = ax * 0.3f + sx; az = az * 0.3f + sz;
            float l = (float) Math.sqrt(ax * ax + az * az);
            ax /= l; az /= l;
        }
        // Am Ziel langsamer werden
        float sp = speed;
        if (dist < 1.5f) sp *= Math.max(0.35f, dist / 1.5f);
        dirX = ax; dirZ = az;
        c.moveWithVelocity(w, ax * sp, az * sp, dt);
        updateStuck(c, speed, dist, dt);
        return dist;
    }

    private void updateStuck(Character c, float speed, float dist, float dt) {
        checkTimer -= dt;
        if (checkTimer > 0) return;
        float mx = c.pos.x - checkX, mz = c.pos.z - checkZ;
        float moved = (float) Math.sqrt(mx * mx + mz * mz);
        if (moved < speed * 0.25f && dist > 1.5f && speed > 0.5f) {
            // kaum vorwärts gekommen: ausweichen und Pfadsuche erzwingen
            sidestepTimer = 0.7f;
            sidestepSign = -sidestepSign;
            forcePath = true;
            forcePathTimer = 4f;
            planTimer = 0;
            pathLen = pathIdx = 0;
        }
        checkX = c.pos.x; checkZ = c.pos.z;
        checkTimer = 1f;
    }

    /**
     * Rennt weg von (fx, fz). Wählt alle ~0.6 s die beste der 8 Richtungen (weg vom Bedroher, freie Zellen bevorzugt).
     * Gibt die aktuelle Distanz zum Bedroher zurück.
     */
    public float fleeFrom(GameWorld w, Character c, float fx, float fz, float speed, float dt) {
        float ax = c.pos.x - fx, az = c.pos.z - fz;
        float d = (float) Math.sqrt(ax * ax + az * az);
        fleeTimer -= dt;
        if (fleeTimer <= 0) {
            fleeTimer = 0.6f;
            if (d > 1e-3f) { ax /= d; az /= d; } else { ax = 1; az = 0; }
            CityMap city = w.city;
            float best = -1e9f;
            for (int i = 0; i < 8; i++) {
                float a = i * MathUtils.PI / 4f;
                float cx = MathUtils.cos(a), cz = MathUtils.sin(a);
                float score = cx * ax + cz * az;
                if (!walkableAt(city, c.pos.x + cx * 3f, c.pos.z + cz * 3f)) score -= 4f;
                else if (!walkableAt(city, c.pos.x + cx * 9f, c.pos.z + cz * 9f)) score -= 1.2f;
                // Richtung beibehalten (kein Zappeln)
                score += 0.35f * (cx * fleeDX + cz * fleeDZ);
                score += w.rnd.nextFloat() * 0.2f;
                if (score > best) { best = score; dirX = cx; dirZ = cz; }
            }
            fleeDX = dirX; fleeDZ = dirZ;
        }
        c.moveWithVelocity(w, fleeDX * speed, fleeDZ * speed, dt);
        return d;
    }

    // ---------------- statische Helfer ----------------

    /** Ist die Zelle an (x,z) begehbar (kein Gebäude, Wasser, Baum)? */
    public static boolean walkableAt(CityMap city, float x, float z) {
        return city.isWalkable(CityMap.cellOf(x), CityMap.cellOf(z));
    }

    /** Freie Linie zwischen zwei Punkten am Boden (in 1.5-m-Schritten über die Zellen geprüft)? */
    public static boolean lineClear(CityMap city, float x0, float z0, float x1, float z1) {
        float dx = x1 - x0, dz = z1 - z0;
        float len = (float) Math.sqrt(dx * dx + dz * dz);
        int steps = (int) (len / 1.5f) + 1;
        int lastCell = -1;
        for (int i = 1; i <= steps; i++) {
            float t = (float) i / steps;
            int cx = CityMap.cellOf(x0 + dx * t), cz = CityMap.cellOf(z0 + dz * t);
            int id = cz * CityMap.SIZE + cx;
            if (id == lastCell) continue;
            lastCell = id;
            if (!city.isWalkable(cx, cz)) return false;
        }
        return true;
    }

    /** Sichtlinie auf Augenhöhe (für Schüsse/Sehen): keine Gebäude zwischen den Punkten. */
    public static boolean canSee(CityMap city, float x0, float y0, float z0, float x1, float y1, float z1) {
        float dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-3f) return true;
        int steps = (int) (len / 2f) + 1;
        for (int i = 1; i < steps; i++) {
            float t = (float) i / steps;
            float x = x0 + dx * t, y = y0 + dy * t, z = z0 + dz * t;
            int cx = CityMap.cellOf(x), cz = CityMap.cellOf(z);
            if (city.tile(cx, cz) == CityMap.BUILDING && city.isSolid(cx, cz, y)) return false;
            if (y < city.boden(x, z) - 0.2f) return false; // ein Hang steht dazwischen
        }
        if (city.innen != null && city.innen.strahl(x0, y0, z0, dx / len, dy / len, dz / len, len, true, city.innenZu) < len - 0.3f) return false;
        // Hauswände und Wahrzeichen (keine Zellen-Gebäude)
        return city.raycastBoxes(x0, y0, z0, dx / len, dy / len, dz / len, len) >= len - 0.3f;
    }

    // ---------------- A* ----------------
    private static final int WIN = 72;
    private static final int[] stamp = new int[WIN * WIN];
    private static final float[] gCost = new float[WIN * WIN];
    private static final int[] parent = new int[WIN * WIN];
    private static final boolean[] closed = new boolean[WIN * WIN];
    private static final int HEAP_MAX = 12000;
    private static final int[] heapNode = new int[HEAP_MAX];
    private static final float[] heapF = new float[HEAP_MAX];
    private static int heapSize;
    private static int curStamp;
    private static final int[] NDX = {1, -1, 0, 0, 1, 1, -1, -1};
    private static final int[] NDZ = {0, 0, 1, -1, 1, -1, 1, -1};
    private static final float[] NCOST = {1, 1, 1, 1, 1.4142f, 1.4142f, 1.4142f, 1.4142f};

    /** Plant einen Pfad von (sx,sz) nach (tx,tz) in Weltkoordinaten. Ergebnis in path/pathLen. */
    private void plan(CityMap city, float sxw, float szw, float txw, float tzw) {
        pathLen = pathIdx = 0;
        goalX = txw; goalZ = tzw;
        int n = findPath(city, CityMap.cellOf(sxw), CityMap.cellOf(szw), CityMap.cellOf(txw), CityMap.cellOf(tzw), path, MAX_PATH);
        if (n > 0) {
            pathLen = n;
            pathIdx = 0;
        }
    }

    /**
     * A* über Stadtzellen (8 Richtungen, keine Ecken schneiden). Liefert die Anzahl Zellen im Pfad (ohne Startzelle)
     * und schreibt sie in out (out[0] = erste Zelle nach dem Start, Indizes wie CityMap.idx).
     * Ist das Ziel unerreichbar oder ausserhalb des Suchfensters, endet der Pfad an der dem Ziel nächsten erreichbaren Zelle.
     * Gibt 0 zurück, wenn der Start blockiert ist oder Start = Ziel.
     */
    public static int findPath(CityMap city, int sx, int sz, int tx, int tz, int[] out, int maxLen) {
        if (!CityMap.inside(sx, sz)) return 0;
        // Suchfenster bestimmen
        int half = WIN / 2;
        int x0, z0;
        int mx = (sx + tx) / 2, mz = (sz + tz) / 2;
        if (Math.abs(tx - sx) < WIN - 8 && Math.abs(tz - sz) < WIN - 8) { x0 = mx - half; z0 = mz - half; }
        else {
            // Ziel zu weit: Fenster vom Start Richtung Ziel
            float dx = tx - sx, dz = tz - sz;
            float l = (float) Math.sqrt(dx * dx + dz * dz);
            x0 = (int) (sx + dx / l * (half - 6)) - half;
            z0 = (int) (sz + dz / l * (half - 6)) - half;
        }
        int gx = MathUtils.clamp(tx, x0, x0 + WIN - 1), gz = MathUtils.clamp(tz, z0, z0 + WIN - 1);
        int lsx = sx - x0, lsz = sz - z0;
        if (lsx < 0 || lsz < 0 || lsx >= WIN || lsz >= WIN) return 0;
        if (sx == gx && sz == gz) return 0;
        curStamp++;
        if (curStamp == Integer.MAX_VALUE) { java.util.Arrays.fill(stamp, 0); curStamp = 1; }
        heapSize = 0;
        int start = lsz * WIN + lsx;
        stamp[start] = curStamp; gCost[start] = 0; parent[start] = -1; closed[start] = false;
        push(start, heur(lsx, lsz, gx - x0, gz - z0));
        int best = start; float bestH = heur(lsx, lsz, gx - x0, gz - z0);
        int goal = (gz - z0) * WIN + (gx - x0);
        int expansions = 0;
        while (heapSize > 0 && expansions < 3500) {
            int cur = pop();
            if (closed[cur] && stamp[cur] == curStamp) continue;
            closed[cur] = true;
            expansions++;
            if (cur == goal) { best = cur; break; }
            int cxl = cur % WIN, czl = cur / WIN;
            float h = heur(cxl, czl, gx - x0, gz - z0);
            if (h < bestH) { bestH = h; best = cur; }
            for (int k = 0; k < 8; k++) {
                int nxl = cxl + NDX[k], nzl = czl + NDZ[k];
                if (nxl < 0 || nzl < 0 || nxl >= WIN || nzl >= WIN) continue;
                int wx = nxl + x0, wz = nzl + z0;
                if (!city.isWalkable(wx, wz)) continue;
                if (k >= 4 && (!city.isWalkable(cxl + x0 + NDX[k], czl + z0) || !city.isWalkable(cxl + x0, czl + z0 + NDZ[k]))) continue;
                int ni = nzl * WIN + nxl;
                float cost = NCOST[k];
                byte t = city.tile(wx, wz);
                if (t == CityMap.ROAD) cost *= 1.3f; // Trottoirs leicht bevorzugen
                float ng = gCost[cur] + cost;
                if (stamp[ni] == curStamp) {
                    if (closed[ni] || ng >= gCost[ni]) continue;
                } else {
                    stamp[ni] = curStamp;
                    closed[ni] = false;
                }
                gCost[ni] = ng;
                parent[ni] = cur;
                if (!push(ni, ng + heur(nxl, nzl, gx - x0, gz - z0))) break;
            }
        }
        if (best == start) return 0;
        // Länge zählen
        int len = 0;
        for (int c = best; c != start && c >= 0; c = parent[c]) len++;
        // Bei zu langen Pfaden: hinteren Teil weglassen
        int skip = Math.max(0, len - maxLen);
        int c = best;
        for (int i = 0; i < skip; i++) c = parent[c];
        int n = len - skip;
        for (int i = n - 1; i >= 0; i--) {
            int lx = c % WIN, lz = c / WIN;
            out[i] = CityMap.idx(lx + x0, lz + z0);
            c = parent[c];
        }
        return n;
    }

    private static float heur(int x, int z, int gx, int gz) {
        int dx = Math.abs(x - gx), dz = Math.abs(z - gz);
        return Math.max(dx, dz) + 0.4142f * Math.min(dx, dz);
    }

    private static boolean push(int node, float f) {
        if (heapSize >= HEAP_MAX) return false;
        int i = heapSize++;
        while (i > 0) {
            int p = (i - 1) >> 1;
            if (heapF[p] <= f) break;
            heapNode[i] = heapNode[p]; heapF[i] = heapF[p];
            i = p;
        }
        heapNode[i] = node; heapF[i] = f;
        return true;
    }

    private static int pop() {
        int top = heapNode[0];
        heapSize--;
        if (heapSize > 0) {
            int node = heapNode[heapSize]; float f = heapF[heapSize];
            int i = 0;
            while (true) {
                int l = 2 * i + 1;
                if (l >= heapSize) break;
                int r = l + 1;
                int m = (r < heapSize && heapF[r] < heapF[l]) ? r : l;
                if (heapF[m] >= f) break;
                heapNode[i] = heapNode[m]; heapF[i] = heapF[m];
                i = m;
            }
            heapNode[i] = node; heapF[i] = f;
        }
        return top;
    }
}
