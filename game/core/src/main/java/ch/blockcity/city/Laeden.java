package ch.blockcity.city;

import ch.blockcity.minigames.Sites;
import com.badlogic.gdx.math.MathUtils;
import static ch.blockcity.city.CityMap.*;

/**
 * Ladenstrassen auf den äusseren Inseln. Alles kommt hinter die bestehenden Häuser, damit alte Spielstände passen.
 * Findet ein Laden keinen freien Platz an einer Strasse, lasse ich ihn weg.
 */
final class Laeden {
    private static final int HAUS = 0xe9dcc2ff, ZIEGEL = 0xc98d66ff, HELL = 0xf2f2eeff, BLAU = 0xb9d2dcff, HOLZ = 0xa8713fff, STAHL = 0x8e9aa4ff;

    private final CityMap m;
    private final CityGenerator gen;
    private final float[] o = new float[2];
    int gesetzt, verpasst;

    Laeden(CityGenerator gen, CityMap m) { this.gen = gen; this.m = m; }

    void bauen() {
        gebiet(640, 190, 60, D_RESIDENTIAL, HELL, "luxury_shop:Autosalon Seeburg", "tuning_shop:Tuning Seeburg", "food:Restaurant Seeblick", "food:Bäckerei Seeburg", "food:Pizzeria Lago",
                "food:Quartierladen Seeburg", "food:Bar Matrose", "clothes_shop:Bademode Seeburg", "weapon_shop:Waffen Hafen");
        gebiet(596, 434, 70, D_FOREST, HOLZ, "tuning_shop:Tuning Tannfels", "food:Restaurant Alpenblick", "food:Bäckerei Tannfels", "food:Quartierladen Tannfels", "food:Bar Steinbock", "clothes_shop:Wandermode Tannfels");
        gebiet(446, 616, 75, D_INDUSTRIAL, ZIEGEL, "luxury_shop:Exklusiv Garage Eisenau", "food:Restaurant Hochofen", "food:Pizzeria Schicht 3", "food:Kaffeebar Kran", "food:Quartierladen Eisenau", "food:Bar Zum Amboss", "bike_shop:Töff Werk Eisenau");
        gebiet(640, 650, 80, D_SUBURB, HAUS, "tuning_shop:Tuning Kornried", "food:Restaurant Ähre", "food:Bäckerei Kornried", "food:Hofladen Kornried", "food:Pizzeria Mulino", "food:Bar Zur Scheune", "clothes_shop:Landmode Kornried");
        gebiet(172, 680, 75, D_SUBURB, BLAU, "tuning_shop:Tuning Westfeld", "luxury_shop:Prestige Westfeld", "food:Restaurant Startbahn", "food:Bäckerei Westfeld", "food:Quartierladen Westfeld", "food:Pizzeria Volo", "food:Bar Cockpit");
        gebiet(828, 170, 62, D_DOWNTOWN, HELL, "luxury_shop:Hochwil Motors", "tuning_shop:Tuning Hochwil", "food:Restaurant Skyline", "food:Pizzeria Nordstern", "food:Kaffeebar Hochwil", "food:Markthalle Hochwil", "food:Bar 88");
        gebiet(816, 460, 70, D_FOREST, HOLZ, "clothes_shop:Bergmode Schneehorn", "tuning_shop:Tuning Schneehorn", "food:Fonduestube Schneehorn", "food:Bäckerei Schneehorn", "food:Dorfladen Schneehorn", "food:Bar Zur Lawine");
        gebiet(640, 826, 70, D_AIRPORT, STAHL, "luxury_shop:Rennsportwagen Kurvental", "tuning_shop:Boxenstopp Tuning", "gas_station:Tankstelle Kurvental", "food:Restaurant Zielgerade", "food:Kaffeebar Boxengasse", "bike_shop:Rennmaschinen Kurvental", "hospital:Streckenarzt");
        gebiet(450, 812, 70, D_AIRPORT, STAHL, "weapon_shop:Armee-Ausschuss Wehrau", "food:Restaurant Gamelle", "food:Kaffeebar Zapfenstreich", "gas_station:Tankstelle Wehrau", "car_shop:Occasionen Wehrau");
        gebiet(828, 278, 45, D_SUBURB, HAUS, "food:Restaurant Leuchtturm", "food:Quartierladen Südhafen");
        for (int[] p : new int[][]{{818, 150}, {808, 470}, {630, 806}, {620, 200}, {180, 690}}) spritzwerk(p[0], p[1]);
        // Kleine alte Inseln
        gebiet(94, 90, 60, D_SUBURB, HAUS, "food:Restaurant Waldinsel", "food:Quartierladen Waldinsel");
        gebiet(454, 214, 60, D_RESORT, HELL, "food:Strandbar Koralle", "food:Restaurant Wüstenwind");
        gebiet(400, 415, 60, D_RESORT, HELL, "food:Restaurant Palmenhain", "food:Pizzeria Marea", "food:Bar Sonnendeck");
        if (System.getenv("BLOCKCITY_SCENARIO") != null) System.out.println("[LADEN] gesetzt " + gesetzt + ", kein Platz " + verpasst);
    }

    private void gebiet(int x, int z, int weit, byte art, int farbe, String... laeden) {
        for (int i = 0; i < laeden.length; i++) {
            int k = laeden[i].indexOf(':');
            // Ich verteile sie rund um die Mitte, sonst stehen alle in derselben Ecke
            float w = i * 2.4f, r = Math.min(weit * .45f, 6 + i * 4);
            laden(laeden[i].substring(0, k), laeden[i].substring(k + 1), x + Math.round(MathUtils.sin(w) * r), z + Math.round(MathUtils.cos(w) * r), weit, art, farbe);
        }
    }

    private void laden(String typ, String name, int x, int z, int weit, byte art, int farbe) {
        boolean gross = typ.equals("luxury_shop") || typ.equals("car_shop");
        int b = gross ? 5 : 4;
        if (!platz(x, z, b, 3, weit)) { verpasst++; if (System.getenv("BLOCKCITY_SCENARIO") != null) System.out.println("[LADEN] kein Platz bei " + x + "," + z + " " + gesetzt); return; }
        int x0 = Math.round(o[0] / CELL - b * .5f), z0 = Math.round(o[1] / CELL - 1.5f);
        for (int j = z0; j < z0 + 3; j++) for (int i = x0; i < x0 + b; i++) { m.tiles[idx(i, j)] = GRASS; m.buildingId[idx(i, j)] = -1; }
        for (int i = x0; i < x0 + b; i++) m.tiles[idx(i, z0 - 1)] = PLAZA;
        CityMap.Building h = gen.building(x0, z0, b, 3, 6 + (gesetzt * 7 + x0) % 3 * 3, art);
        h.name = name; h.color = farbe; h.sign = gen.signFor(typ);
        m.pois.add(new PointOfInterest(typ, name, cellCenter(x0 + b / 2), cellCenter(z0 - 1)));
        gesetzt++;
    }

    private void spritzwerk(int x, int z) {
        if (!Sites.suche(m, cellCenter(x), cellCenter(z), 3, 2, 1, 60, -1, o, true)) { verpasst++; if (System.getenv("BLOCKCITY_SCENARIO") != null) System.out.println("[LADEN] kein Platz bei " + x + "," + z + " " + gesetzt); return; }
        int x0 = Math.round(o[0] / CELL - 1.5f), z0 = Math.round(o[1] / CELL - 1);
        for (int i = x0; i < x0 + 3; i++) { m.tiles[idx(i, z0)] = HOF; m.tiles[idx(i, z0 + 1)] = HOF; m.tiles[idx(i, z0 + 2)] = EINFAHRT; }
        m.pois.add(new PointOfInterest("garage", "Spritzwerk", cellCenter(x0 + 1), cellCenter(z0 + 2)));
        gesetzt++;
    }

    private boolean platz(int x, int z, int b, int t, int weit) {
        return Sites.find(m, cellCenter(x), cellCenter(z), b, t, 0, weit, -1, o) && gleicheInsel(x, z);
    }
    /** Die Suche springt sonst über einen schmalen Kanal auf die Nachbarinsel. */
    private boolean gleicheInsel(int x, int z) {
        float dx = o[0] / CELL - x, dz = o[1] / CELL - z;
        int n = Math.max(1, (int) Math.max(Math.abs(dx), Math.abs(dz))), nass = 0;
        for (int i = 0; i <= n; i++) if (m.tile(Math.round(x + dx * i / n), Math.round(z + dz * i / n)) == WATER) nass++;
        return nass < 6;
    }
}
