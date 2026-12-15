package ch.blockcity.city;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/**
 * Rasterkarte der Stadt. Eine Zelle ist CELL Meter gross, Weltkoordinaten x/z laufen von 0 bis SIZE*CELL.
 * Boden liegt bei y=0. Gebäude füllen ganze Zellen.
 */
public class CityMap {
    public static final float CELL = 8f;
    /** Anzahl Zellen pro Seite. 384 * 8 m = 3072 m, also gut 3 x 3 km. */
    public static final int SIZE = 384;
    public static final float WORLD_SIZE = SIZE * CELL;

    // Zelltypen
    public static final byte GRASS = 0;
    public static final byte ROAD = 1;
    public static final byte SIDEWALK = 2;
    public static final byte BUILDING = 3;
    public static final byte PARK = 4;
    public static final byte WATER = 5;
    public static final byte BEACH = 6;
    public static final byte RUNWAY = 7;
    public static final byte PLAZA = 8;
    public static final byte LOT = 9;      // Hof/Parkplatz/Garten zwischen Gebäuden
    public static final byte TREE = 10;    // Baum (blockiert wie ein dünnes Hindernis)

    // Bezirke
    public static final byte D_DOWNTOWN = 0;
    public static final byte D_RESIDENTIAL = 1;
    public static final byte D_INDUSTRIAL = 2;
    public static final byte D_PARK = 3;
    public static final byte D_AIRPORT = 4;
    public static final byte D_BEACH = 5;
    public static final byte D_SUBURB = 6;

    public final byte[] tiles = new byte[SIZE * SIZE];
    public final byte[] district = new byte[SIZE * SIZE];
    /** Gebäudehöhe pro Zelle (0 = kein Gebäude). */
    public final float[] height = new float[SIZE * SIZE];
    /** Index in buildings pro Zelle, -1 wenn keins. */
    public final int[] buildingId = new int[SIZE * SIZE];
    public final Array<Building> buildings = new Array<>();
    /** Interessante Orte (Shops, Spawn, Spital, Flughafen ...), von Generator und Systemen genutzt. */
    public final Array<PointOfInterest> pois = new Array<>();
    public final Vector3 playerSpawn = new Vector3();
    public long seed;

    public static class Building {
        public int x0, z0, x1, z1; // Zellen, x1/z1 exklusiv
        public float height;
        public int color;   // RGBA8888
        public byte kind;   // Bezirk des Gebäudes
        public String name; // optional (Shop-Name usw.)
        public int sign;    // Schildfarbe RGBA8888 ueber dem Eingang (0 = keins)
    }

    public static class PointOfInterest {
        public String type;   // z.B. "weapon_shop", "car_shop", "hospital", "police", "airport", "spawn"
        public String name;
        public final Vector3 pos = new Vector3();
        public PointOfInterest(String type, String name, float x, float z) {
            this.type = type; this.name = name; pos.set(x, 0, z);
        }
    }

    public CityMap() {
        java.util.Arrays.fill(buildingId, -1);
    }

    public static int idx(int cx, int cz) { return cz * SIZE + cx; }
    public static boolean inside(int cx, int cz) { return cx >= 0 && cz >= 0 && cx < SIZE && cz < SIZE; }
    public static int cellOf(float w) { return MathUtils.floor(w / CELL); }
    public static float cellCenter(int c) { return (c + 0.5f) * CELL; }

    public byte tile(int cx, int cz) { return inside(cx, cz) ? tiles[idx(cx, cz)] : WATER; }
    public byte tileAt(float x, float z) { return tile(cellOf(x), cellOf(z)); }
    public byte districtAt(float x, float z) {
        int cx = cellOf(x), cz = cellOf(z);
        return inside(cx, cz) ? district[idx(cx, cz)] : D_BEACH;
    }
    public float heightAt(int cx, int cz) { return inside(cx, cz) ? height[idx(cx, cz)] : 0f; }

    public boolean isRoad(int cx, int cz) { byte t = tile(cx, cz); return t == ROAD; }
    public boolean isWalkable(int cx, int cz) {
        byte t = tile(cx, cz);
        return t != BUILDING && t != WATER && t != TREE;
    }

    /** Ist die Zelle für einen Körper auf Höhe y blockiert? (Gebäude höher als y, Wasser zählt nicht als Wand). */
    public boolean isSolid(int cx, int cz, float y) {
        if (!inside(cx, cz)) return true;
        int i = idx(cx, cz);
        byte t = tiles[i];
        if (t == BUILDING) return height[i] > y + 0.3f;
        if (t == TREE) return y < 5f;
        return false;
    }

    /**
     * Schiebt einen Kreis (Spieler, Auto, NPC) aus Gebäuden heraus. Gibt true zurück, wenn es eine Kollision gab.
     * normalOut (optional) erhält die Richtung, in die geschoben wurde.
     */
    public boolean resolveCircle(Vector3 pos, float radius, Vector3 normalOut) {
        boolean hit = false;
        int cx0 = cellOf(pos.x - radius), cx1 = cellOf(pos.x + radius);
        int cz0 = cellOf(pos.z - radius), cz1 = cellOf(pos.z + radius);
        float nx = 0, nz = 0;
        for (int cz = cz0; cz <= cz1; cz++) {
            for (int cx = cx0; cx <= cx1; cx++) {
                if (!isSolid(cx, cz, pos.y)) continue;
                boolean tree = inside(cx, cz) && tiles[idx(cx, cz)] == TREE;
                float minX, maxX, minZ, maxZ;
                if (tree) { // Baumstamm: kleines Quadrat in der Zellmitte
                    float c = 0.6f;
                    minX = cellCenter(cx) - c; maxX = cellCenter(cx) + c;
                    minZ = cellCenter(cz) - c; maxZ = cellCenter(cz) + c;
                } else {
                    minX = cx * CELL; maxX = minX + CELL; minZ = cz * CELL; maxZ = minZ + CELL;
                }
                float qx = MathUtils.clamp(pos.x, minX, maxX);
                float qz = MathUtils.clamp(pos.z, minZ, maxZ);
                float dx = pos.x - qx, dz = pos.z - qz;
                float d2 = dx * dx + dz * dz;
                if (d2 >= radius * radius) continue;
                if (d2 < 1e-6f) {
                    // Mittelpunkt im Block: zur nächsten Kante raus
                    float l = pos.x - minX, r = maxX - pos.x, b = pos.z - minZ, f = maxZ - pos.z;
                    float m = Math.min(Math.min(l, r), Math.min(b, f));
                    if (m == l) { pos.x = minX - radius; nx -= 1; }
                    else if (m == r) { pos.x = maxX + radius; nx += 1; }
                    else if (m == b) { pos.z = minZ - radius; nz -= 1; }
                    else { pos.z = maxZ + radius; nz += 1; }
                } else {
                    float d = (float) Math.sqrt(d2);
                    float push = radius - d;
                    pos.x += dx / d * push; pos.z += dz / d * push;
                    nx += dx / d; nz += dz / d;
                }
                hit = true;
            }
        }
        if (normalOut != null) {
            float l = (float) Math.sqrt(nx * nx + nz * nz);
            if (l > 0) normalOut.set(nx / l, 0, nz / l); else normalOut.setZero();
        }
        return hit;
    }

    /** Einfacher Raycast gegen Gebäude (für Schüsse/Kamera). Gibt die Distanz bis zum Treffer zurück oder maxDist. */
    public float raycast(Vector3 origin, Vector3 dir, float maxDist) {
        float step = 0.5f;
        for (float t = 0; t < maxDist; t += step) {
            float x = origin.x + dir.x * t, y = origin.y + dir.y * t, z = origin.z + dir.z * t;
            if (y < 0) return t;
            if (isSolid(cellOf(x), cellOf(z), y)) return t;
        }
        return maxDist;
    }

    /** Nächster Punkt eines bestimmten Typs. */
    public PointOfInterest nearestPoi(String type, Vector3 from) {
        PointOfInterest best = null; float bd = Float.MAX_VALUE;
        for (PointOfInterest p : pois) {
            if (!p.type.equals(type)) continue;
            float d = p.pos.dst2(from);
            if (d < bd) { bd = d; best = p; }
        }
        return best;
    }

    /** Sucht eine zufällige Strassenzelle (für Verkehr/Spawns). */
    public boolean randomRoadCell(Vector3 out, java.util.Random rnd) {
        for (int i = 0; i < 200; i++) {
            int cx = rnd.nextInt(SIZE), cz = rnd.nextInt(SIZE);
            if (tile(cx, cz) == ROAD) { out.set(cellCenter(cx), 0, cellCenter(cz)); return true; }
        }
        return false;
    }

    /** Sucht eine zufällige Trottoir-Zelle in der Nähe (für Fussgänger). */
    public boolean randomSidewalkNear(Vector3 out, Vector3 near, float radius, java.util.Random rnd) {
        for (int i = 0; i < 60; i++) {
            float x = near.x + (rnd.nextFloat() * 2 - 1) * radius;
            float z = near.z + (rnd.nextFloat() * 2 - 1) * radius;
            int cx = cellOf(x), cz = cellOf(z);
            byte t = tile(cx, cz);
            if (t == SIDEWALK || t == PLAZA || t == PARK) { out.set(x, 0, z); return true; }
        }
        return false;
    }
}
