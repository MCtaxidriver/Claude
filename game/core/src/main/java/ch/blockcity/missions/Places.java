package ch.blockcity.missions;

import ch.blockcity.city.CityGenerator;
import ch.blockcity.city.CityMap;
import ch.blockcity.city.RoadNetwork;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

import java.util.Random;

/** Hilfsfunktionen für Orte auf der Karte (Strassen, Trottoirs, Blockecken, Kreuzungen). */
public final class Places {
    private Places() {}

    public static final int N = 0, E = 1, S = 2, W = 3;

    /** Erste Zelle des Blocks (Trottoir-Ring), in dem die Zelle c liegt. */
    private static int blockOf(int c) {
        return CityGenerator.BORDER + 1 + Math.floorDiv(c - CityGenerator.BORDER - 1, CityGenerator.BLOCK) * CityGenerator.BLOCK;
    }

    /**
     * Trottoir-Position an der Mitte einer Blockseite (N/E/S/W) fuer den Block nahe dem Kartenanteil (fx, fz)
     * (bezogen auf die Hauptinsel). Liegt dort kein Trottoir, wird die naechste begehbare Zelle gesucht.
     */
    public static Vector3 blockSide(CityMap city, float fx, float fz, int side, Vector3 out) {
        int tx = CityGenerator.MAIN_X0 + Math.round(fx * CityGenerator.MAIN_W), tz = CityGenerator.MAIN_Z0 + Math.round(fz * CityGenerator.MAIN_H);
        int bx = blockOf(tx), bz = blockOf(tz);
        outer:
        for (int r = 0; r < 60; r++)
            for (int dz = -r; dz <= r; dz++)
                for (int dx = -r; dx <= r; dx++) {
                    if (Math.abs(dx) != r && Math.abs(dz) != r) continue;
                    if (city.tile(tx + dx, tz + dz) == CityMap.SIDEWALK) { bx = blockOf(tx + dx); bz = blockOf(tz + dz); break outer; }
                }
        int cx, cz;
        switch (side) {
            case N: cx = bx + 4; cz = bz; break;
            case E: cx = bx + 7; cz = bz + 4; break;
            case S: cx = bx + 3; cz = bz + 7; break;
            default: cx = bx; cz = bz + 3; break;
        }
        setze(city, CityMap.cellCenter(cx), CityMap.cellCenter(cz), out);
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
                        return setze(city, CityMap.cellCenter(cx + dx), CityMap.cellCenter(cz + dz), out);
                    }
                }
        }
        return setze(city, x, z, out);
    }

    private static Vector3 setze(CityMap city, float x, float z, Vector3 out) { return out.set(x, city.boden(x, z), z); }

    private static final RoadNetwork.Hit HIT = new RoadNetwork.Hit();

    /** Naechster Punkt auf der Strassenmittellinie. */
    public static Vector3 nearestRoad(CityMap city, float x, float z, Vector3 out) {
        if (city.roads != null && city.roads.nearestEdgePoint(x, z, 400f, HIT)) return setze(city, HIT.x, HIT.z, out);
        int cx = CityMap.cellOf(x), cz = CityMap.cellOf(z);
        for (int r = 0; r < 40; r++) {
            for (int dz = -r; dz <= r; dz++)
                for (int dx = -r; dx <= r; dx++) {
                    if (Math.abs(dx) != r && Math.abs(dz) != r) continue;
                    if (city.isRoad(cx + dx, cz + dz))
                        return setze(city, CityMap.cellCenter(cx + dx), CityMap.cellCenter(cz + dz), out);
                }
        }
        return setze(city, x, z, out);
    }

    /** Richtung (yaw) entlang der Strasse an dieser Stelle. */
    public static float roadYaw(CityMap city, float x, float z) {
        if (city.roads != null && city.roads.nearestEdgePoint(x, z, 60f, HIT)) return MathUtils.atan2(HIT.tx, HIT.tz);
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
        if (city.roads != null) {
            for (int i = 0; i < 6; i++) {
                if (!city.roads.randomPointNear(x, z, minD, maxD, rnd, HIT)) continue;
                if (HIT.x < 60 || HIT.z < 60 || HIT.x > CityMap.WORLD_SIZE - 60 || HIT.z > CityMap.WORLD_SIZE - 60) continue;
                setze(city, HIT.x, HIT.z, out);
                return true;
            }
        }
        return false;
    }

    private static boolean curbOk(byte t) {
        return t == CityMap.SIDEWALK || t == CityMap.GRASS || t == CityMap.PLAZA || t == CityMap.BEACH || t == CityMap.PARK || t == CityMap.LOT;
    }

    /**
     * Zufälliger Abhol-/Zielpunkt direkt neben einer Strasse (Trottoir oder Wiese), im Ring [minD, maxD] um (x, z).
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
                    setze(city, CityMap.cellCenter(cx + o[0]), CityMap.cellCenter(cz + o[1]), out);
                    return true;
                }
            }
            // Kurvenstrasse ohne Trottoir: seitlich neben der Fahrbahn
            if (city.roads != null && city.roads.nearestEdgePoint(out.x, out.z, 20f, HIT)) {
                float side = rnd.nextBoolean() ? 1f : -1f;
                for (int k = 0; k < 2; k++, side = -side) {
                    float px = HIT.x - HIT.tz * side * 6.5f, pz = HIT.z + HIT.tx * side * 6.5f;
                    if (curbOk(city.tileAt(px, pz)) && !city.isSolid(CityMap.cellOf(px), CityMap.cellOf(pz), 0.5f)) { setze(city, px, pz, out); return true; }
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
            if (city.tile(cx, cz) == type) { setze(city, CityMap.cellCenter(cx), CityMap.cellCenter(cz), out); return true; }
        }
        return false;
    }

    public static float dist2d(Vector3 a, float x, float z) {
        float dx = a.x - x, dz = a.z - z;
        return (float) Math.sqrt(dx * dx + dz * dz);
    }
}
