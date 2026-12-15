package ch.blockcity.city;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;

import java.util.Random;

import static ch.blockcity.city.CityMap.*;

/**
 * Erzeugt die Stadt prozedural aus einem Seed.
 * Aufbau: Strassenraster (alle BLOCK Zellen eine Strasse), Blöcke mit Trottoir-Rand und Grundstücken,
 * Bezirke nach Lage (Zentrum = Downtown, Rand = Vororte, Nordosten = Flughafen, Süden = Strand/Meer).
 */
public class CityGenerator {
    public static final int BLOCK = 9;      // Abstand der Strassen in Zellen (1 Strasse + 8 Block)
    public static final int BORDER = 6;     // Wasserrand
    public static final int BEACH_START = SIZE - 34; // ab hier Strand im Süden (z gross)

    // Flughafen-Rechteck (Zellen)
    public static final int AP_X0 = 250, AP_X1 = SIZE - BORDER - 2, AP_Z0 = BORDER + 2, AP_Z1 = 95;

    private final Random rnd;
    private final CityMap m;

    public CityGenerator(long seed) {
        this.rnd = new Random(seed);
        this.m = new CityMap();
        m.seed = seed;
    }

    public CityMap generate() {
        baseLayout();
        districts();
        blocks();
        harbor();
        airport();
        poisAndSpawn();
        return m;
    }

    private void baseLayout() {
        for (int z = 0; z < SIZE; z++) {
            for (int x = 0; x < SIZE; x++) {
                int i = idx(x, z);
                boolean edge = x < BORDER || z < BORDER || x >= SIZE - BORDER;
                if (edge || z >= SIZE - BORDER - 8) { m.tiles[i] = WATER; continue; }
                if (z >= BEACH_START) { m.tiles[i] = BEACH; continue; }
                boolean road = (x - BORDER) % BLOCK == 0 || (z - BORDER) % BLOCK == 0;
                m.tiles[i] = road ? ROAD : GRASS;
            }
        }
        // Küstenstrasse direkt vor dem Strand
        for (int x = BORDER; x < SIZE - BORDER; x++) {
            int z = BEACH_START - 1;
            m.tiles[idx(x, z)] = ROAD;
        }
    }

    private void districts() {
        float cx = SIZE * 0.45f, cz = SIZE * 0.5f;
        for (int z = 0; z < SIZE; z++) {
            for (int x = 0; x < SIZE; x++) {
                int i = idx(x, z);
                float d = (float) Math.sqrt((x - cx) * (x - cx) + (z - cz) * (z - cz));
                byte dist;
                if (x >= AP_X0 && x <= AP_X1 && z >= AP_Z0 && z <= AP_Z1) dist = D_AIRPORT;
                else if (z >= BEACH_START - 18) dist = D_BEACH;
                else if (d < 55) dist = D_DOWNTOWN;
                else if (x < 110 && z < 150) dist = D_INDUSTRIAL;
                else if (d < 120) dist = D_RESIDENTIAL;
                else dist = D_SUBURB;
                m.district[i] = dist;
            }
        }
    }

    private void blocks() {
        for (int bz = BORDER + 1; bz + 8 <= BEACH_START - 1; bz += BLOCK) {
            for (int bx = BORDER + 1; bx + 8 <= SIZE - BORDER; bx += BLOCK) {
                byte d = m.district[idx(bx + 4, bz + 4)];
                if (d == D_AIRPORT) continue;
                // Trottoir-Ring
                for (int z = bz; z < bz + 8; z++)
                    for (int x = bx; x < bx + 8; x++) {
                        boolean ring = x == bx || z == bz || x == bx + 7 || z == bz + 7;
                        m.tiles[idx(x, z)] = ring ? SIDEWALK : LOT;
                    }
                int ix = bx + 1, iz = bz + 1; // Innenfläche 6x6
                if (bigPark(bx, bz)) { bigPark(ix, iz, bx == 178 && bz == 196); continue; }
                if (bx == 79 && bz == 187) { stadium(ix, iz); continue; }
                if (bx == 160 && bz == 169) { tvTower(ix, iz); continue; }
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

    private boolean bigPark(int bx, int bz) {
        return (bx == 178 && bz == 187) || (bz == 196 && (bx == 169 || bx == 178 || bx == 187));
    }

    private void bigPark(int x0, int z0, boolean pond) {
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
        Building b = building(x0 + 2, z0 + 2, 2, 2, 39, D_DOWNTOWN); // <40 m: kein Heli-Pad; Turm ist optisch hoeher
        b.name = "Fernsehturm"; b.color = Color.rgba8888(0.85f, 0.85f, 0.85f, 1);
    }

    private void harbor() {
        int[] piers = {214, 234, 254, 274, 294};
        for (int px : piers) {
            for (int z = BEACH_START + 2; z <= SIZE - BORDER - 3; z++)
                for (int x = px; x < px + 2; x++) m.tiles[idx(x, z)] = PLAZA;
            Building crane = building(px + 2, BEACH_START + 4, 1, 1, 24, D_BEACH);
            crane.name = "Crane"; crane.color = Color.rgba8888(0.9f, 0.55f, 0.1f, 1);
            if (rnd.nextFloat() < 0.8f) {
                Building ship = building(px + 2, SIZE - BORDER - 7, 2, 5, 6, D_BEACH);
                ship.name = "Ship";
                float[][] pal = {{0.7f, 0.15f, 0.12f}, {0.15f, 0.25f, 0.5f}, {0.2f, 0.4f, 0.3f}, {0.25f, 0.25f, 0.28f}};
                float[] c = pal[rnd.nextInt(pal.length)];
                ship.color = Color.rgba8888(c[0], c[1], c[2], 1);
            }
        }
        // Containerstapel auf dem Hafengelände
        for (int z = BEACH_START + 2; z < BEACH_START + 14; z += 2)
            for (int x = 210; x < 306; x += 3) {
                boolean free = true;
                for (int px : piers) if (x + 2 >= px - 1 && x <= px + 4) free = false;
                if (!free || z < BEACH_START + 6 && false) continue;
                if (rnd.nextFloat() < 0.35f) {
                    Building c = building(x, z, 2, 1, rnd.nextBoolean() ? 3 : 6, D_INDUSTRIAL);
                    c.name = "Container";
                }
            }
    }

    private void park(int x0, int z0, int w, int h) {
        for (int z = z0; z < z0 + h; z++)
            for (int x = x0; x < x0 + w; x++) {
                m.tiles[idx(x, z)] = (rnd.nextFloat() < 0.18f) ? TREE : PARK;
            }
    }

    private void downtown(int x0, int z0) {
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
        // Hof in der Mitte bleibt LOT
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
            Building w = building(x0, z0, 6, 4, 8 + rnd.nextFloat() * 6, D_INDUSTRIAL);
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
        else {
            building(x0 + 1, z0 + 1, 4, 3, 6 + rnd.nextFloat() * 10, D_BEACH);
        }
    }

    private Building building(int x0, int z0, int w, int h, float height, byte kind) {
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
                m.height[i] = b.height;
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
            default: {
                float[][] pal = {{0.85f, 0.55f, 0.45f}, {0.9f, 0.82f, 0.6f}, {0.7f, 0.78f, 0.85f},
                        {0.75f, 0.6f, 0.5f}, {0.95f, 0.95f, 0.9f}, {0.6f, 0.7f, 0.55f}};
                float[] p = pal[rnd.nextInt(pal.length)];
                c.set(p[0], p[1], p[2], 1);
            }
        }
        return Color.rgba8888(c);
    }

    private void airport() {
        for (int z = AP_Z0; z <= AP_Z1; z++)
            for (int x = AP_X0; x <= AP_X1; x++) {
                int i = idx(x, z);
                m.tiles[i] = GRASS;
                m.height[i] = 0; m.buildingId[i] = -1;
            }
        // Pistengürtel: zwei Pisten in x-Richtung
        int[] runwayZ = {AP_Z0 + 20, AP_Z0 + 55};
        for (int rz : runwayZ)
            for (int z = rz; z < rz + 5; z++)
                for (int x = AP_X0 + 6; x <= AP_X1 - 6; x++) m.tiles[idx(x, z)] = RUNWAY;
        // Rollfeld/Vorfeld
        for (int z = AP_Z0 + 32; z < AP_Z0 + 46; z++)
            for (int x = AP_X0 + 10; x < AP_X0 + 60; x++) m.tiles[idx(x, z)] = PLAZA;
        // Terminal und Hangars
        Building t = building(AP_X0 + 12, AP_Z0 + 36, 20, 6, 15, D_AIRPORT);
        t.name = "Terminal"; t.color = Color.rgba8888(0.8f, 0.85f, 0.9f, 1);
        Building h1 = building(AP_X0 + 40, AP_Z0 + 36, 8, 8, 12, D_AIRPORT);
        h1.name = "Hangar"; h1.color = Color.rgba8888(0.55f, 0.6f, 0.65f, 1);
        // Zufahrt zum Strassennetz (nach Westen)
        for (int x = AP_X0 - 2; x < AP_X0 + 12; x++) m.tiles[idx(x, AP_Z0 + 33)] = ROAD;
        m.pois.add(new PointOfInterest("airport", "Flughafen", cellCenter(AP_X0 + 25), cellCenter(AP_Z0 + 34)));
    }

    /** Wählt Blöcke für Shops/Spital/Polizei und setzt den Spieler-Spawn. */
    private void poisAndSpawn() {
        String[][] places = {
                {"weapon_shop", "Waffen Bruno", "0.40", "0.45"},
                {"weapon_shop", "Ammo Express", "0.20", "0.25"},
                {"weapon_shop", "Kaliber Kurt", "0.70", "0.70"},
                {"car_shop", "Autohaus Turbo", "0.55", "0.35"},
                {"car_shop", "Occasionen Meier", "0.25", "0.75"},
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
            int cx = BORDER + 1 + (MathUtils.round(fx * SIZE) - BORDER - 1) / BLOCK * BLOCK;
            int cz = BORDER + 1 + (MathUtils.round(fz * SIZE) - BORDER - 1) / BLOCK * BLOCK;
            // Eingang: Trottoirzelle an der Nordkante des Blocks, Mitte
            float px = cellCenter(cx + 4), pz = cellCenter(cz);
            Building b = m.buildingId[idx(cx + 2, cz + 2)] >= 0 ? m.buildings.get(m.buildingId[idx(cx + 2, cz + 2)]) : null;
            if (b == null) {
                byte dd = m.district[idx(cx + 4, cz + 4)];
                for (int z = cz + 1; z < cz + 7; z++) for (int x = cx + 1; x < cx + 7; x++) m.tiles[idx(x, z)] = LOT;
                b = building(cx + 1, cz + 1, 6, 5, 9 + rnd.nextFloat() * 6, dd);
            }
            b.name = p[1];
            switch (p[0]) {
                case "weapon_shop": b.sign = Color.rgba8888(0.8f, 0.12f, 0.1f, 1); break;
                case "car_shop": b.sign = Color.rgba8888(0.15f, 0.4f, 0.85f, 1); break;
                case "hospital": b.sign = Color.rgba8888(1f, 1f, 1f, 1); break;
                case "police": b.sign = Color.rgba8888(0.1f, 0.15f, 0.55f, 1); break;
                case "clothes_shop": b.sign = Color.rgba8888(0.85f, 0.2f, 0.65f, 1); break;
                case "bank": b.sign = Color.rgba8888(0.9f, 0.7f, 0.1f, 1); break;
                default: b.sign = Color.rgba8888(0.95f, 0.85f, 0.15f, 1); break;
            }
            m.pois.add(new PointOfInterest(p[0], p[1], px, pz));
        }
        // Spawn: Trottoir nahe Zentrum
        int sx = BORDER + 1 + (int) (SIZE * 0.45f - BORDER - 1) / BLOCK * BLOCK;
        int sz = BORDER + 1 + (int) (SIZE * 0.5f - BORDER - 1) / BLOCK * BLOCK;
        m.playerSpawn.set(cellCenter(sx + 3), 0, cellCenter(sz));
        m.pois.add(new PointOfInterest("spawn", "Start", m.playerSpawn.x, m.playerSpawn.z));
    }
}
