package ch.blockcity.missions;

import ch.blockcity.city.CityGenerator;
import ch.blockcity.city.CityMap;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

import java.util.Random;

/** Hilfsfunktionen für Orte auf der Karte (Strassen, Trottoirs, Blockecken, Kreuzungen). */
public final class Places {
    private Places() {}

    public static final int N = 0, E = 1, S = 2, W = 3;

    /** Erste Zelle des Blocks (Trottoir-Ring), in dem der Kartenanteil (fx, fz) liegt. */
    public static int blockCell(float f) {
        int c = MathUtils.round(f * CityMap.SIZE);
        return CityGenerator.BORDER + 1 + Math.max(0, (c - CityGenerator.BORDER - 1)) / CityGenerator.BLOCK * CityGenerator.BLOCK;
    }

    /**
     * Trottoir-Position an der Mitte einer Blockseite (N/E/S/W) für den Block bei Kartenanteil (fx, fz).
     * Liegt dort kein Trottoir (z.B. Flughafen), wird die nächste begehbare Zelle gesucht.
     */
    public static Vector3 blockSide(CityMap city, float fx, float fz, int side, Vector3 out) {
        int bx = blockCell(fx), bz = blockCell(fz);
        int cx, cz;
        switch (side) {
            case N: cx = bx + 4; cz = bz; break;
            case E: cx = bx + 7; cz = bz + 4; break;
            case S: cx = bx + 3; cz = bz + 7; break;
            default: cx = bx; cz = bz + 3; break;
        }
        out.set(CityMap.cellCenter(cx), 0, CityMap.cellCenter(cz));
        byte t = city.tile(cx, cz);
        if (t != CityMap.SIDEWALK && t != CityMap.PLAZA) nearestWalkable(city, out.x, out.z, out);
        return out;
    }

    /** Nächste begehbare Nicht-Strassen-Zelle (Trottoir, Platz, Park, Wiese, Strand). */
    public static Vector3 nearestWalkable(CityMap city, float x, float z, Vector3 out) {
        int cx = CityMap.cellOf(x), cz = CityMap.cellOf(z);
        for (int r = 0; r < 30; r++) {
            for (int dz = -r; dz <= r; dz++)
                for (int dx = -r; dx <= r; dx++) {
                    if (Math.abs(dx) != r && Math.abs(dz) != r) continue;
                    byte t = city.tile(cx + dx, cz + dz);
                    if (t == CityMap.SIDEWALK || t == CityMap.PLAZA || t == CityMap.PARK || t == CityMap.BEACH || t == CityMap.GRASS) {
                        if (!CityMap.inside(cx + dx, cz + dz)) continue;
                        return out.set(CityMap.cellCenter(cx + dx), 0, CityMap.cellCenter(cz + dz));
                    }
                }
        }
        return out.set(x, 0, z);
    }

    /** Nächste Strassenzelle (Mitte). */
    public static Vector3 nearestRoad(CityMap city, float x, float z, Vector3 out) {
        int cx = CityMap.cellOf(x), cz = CityMap.cellOf(z);
        for (int r = 0; r < 40; r++) {
            for (int dz = -r; dz <= r; dz++)
                for (int dx = -r; dx <= r; dx++) {
                    if (Math.abs(dx) != r && Math.abs(dz) != r) continue;
                    if (city.tile(cx + dx, cz + dz) == CityMap.ROAD)
                        return out.set(CityMap.cellCenter(cx + dx), 0, CityMap.cellCenter(cz + dz));
                }
        }
        return out.set(x, 0, z);
    }

    /** Richtung (yaw) entlang der Strasse an dieser Stelle (x- oder z-Achse). */
    public static float roadYaw(CityMap city, float x, float z) {
        int cx = CityMap.cellOf(x), cz = CityMap.cellOf(z);
        boolean alongX = city.isRoad(cx - 1, cz) && city.isRoad(cx + 1, cz);
        return alongX ? MathUtils.HALF_PI : 0f;
    }

    /** Ist die Zelle eine Kreuzung des Strassenrasters? */
    public static boolean isGridRoad(int c) { return (c - CityGenerator.BORDER) % CityGenerator.BLOCK == 0; }

    /** Nächste Rasterkoordinate (Zelle) einer Kreuzung. */
    public static int snapGrid(int c) {
        int k = Math.round((c - CityGenerator.BORDER) / (float) CityGenerator.BLOCK);
        return CityGenerator.BORDER + Math.max(0, k) * CityGenerator.BLOCK;
    }

    /** Führt von der Kreuzung (gx, gz) eine befahrbare Strasse in Richtung (dx, dz) zur nächsten Kreuzung? */
    public static boolean segmentOpen(CityMap city, int gx, int gz, int dx, int dz) {
        int b = CityGenerator.BLOCK;
        return city.isRoad(gx + dx, gz + dz) && city.isRoad(gx + dx * (b / 2), gz + dz * (b / 2)) && city.isRoad(gx + dx * b, gz + dz * b);
    }

    /**
     * Zufälliger Strassenpunkt in einem Ring [minD, maxD] um (x, z). Gibt false zurück, wenn nichts gefunden.
     */
    public static boolean randomRoadAround(CityMap city, Random rnd, float x, float z, float minD, float maxD, Vector3 out) {
        for (int i = 0; i < 80; i++) {
            float a = rnd.nextFloat() * MathUtils.PI2;
            float d = minD + rnd.nextFloat() * (maxD - minD);
            float px = x + MathUtils.cos(a) * d, pz = z + MathUtils.sin(a) * d;
            if (px < 60 || pz < 60 || px > CityMap.WORLD_SIZE - 60 || pz > CityMap.WORLD_SIZE - 60) continue;
            int cx = CityMap.cellOf(px), cz = CityMap.cellOf(pz);
            // auf die nächste Rasterstrasse schnappen
            if (rnd.nextBoolean()) cx = snapGrid(cx); else cz = snapGrid(cz);
            if (city.tile(cx, cz) == CityMap.ROAD) { out.set(CityMap.cellCenter(cx), 0, CityMap.cellCenter(cz)); return true; }
        }
        return false;
    }

    /**
     * Zufälliger Abhol-/Zielpunkt: Trottoirzelle direkt neben einer Strasse, im Ring [minD, maxD] um (x, z).
     */
    public static boolean randomCurbAround(CityMap city, Random rnd, float x, float z, float minD, float maxD, Vector3 out) {
        for (int i = 0; i < 12; i++) {
            if (!randomRoadAround(city, rnd, x, z, minD, maxD, out)) return false;
            int cx = CityMap.cellOf(out.x), cz = CityMap.cellOf(out.z);
            int[][] d = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            int s = rnd.nextInt(4);
            for (int k = 0; k < 4; k++) {
                int[] o = d[(s + k) % 4];
                if (city.tile(cx + o[0], cz + o[1]) == CityMap.SIDEWALK) {
                    out.set(CityMap.cellCenter(cx + o[0]), 0, CityMap.cellCenter(cz + o[1]));
                    return true;
                }
            }
        }
        return false;
    }

    /** Zufällige Zelle eines bestimmten Typs im Ring [minD, maxD] um (x, z). */
    public static boolean randomTileAround(CityMap city, Random rnd, byte type, float x, float z, float minD, float maxD, Vector3 out) {
        for (int i = 0; i < 300; i++) {
            float a = rnd.nextFloat() * MathUtils.PI2;
            float d = minD + rnd.nextFloat() * (maxD - minD);
            float px = x + MathUtils.cos(a) * d, pz = z + MathUtils.sin(a) * d;
            int cx = CityMap.cellOf(px), cz = CityMap.cellOf(pz);
            if (!CityMap.inside(cx, cz)) continue;
            if (city.tile(cx, cz) == type) { out.set(CityMap.cellCenter(cx), 0, CityMap.cellCenter(cz)); return true; }
        }
        return false;
    }

    public static float dist2d(Vector3 a, float x, float z) {
        float dx = a.x - x, dz = a.z - z;
        return (float) Math.sqrt(dx * dx + dz * dz);
    }
}
