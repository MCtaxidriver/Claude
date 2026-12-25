package ch.blockcity.city;

import java.util.Random;
import static ch.blockcity.city.CityMap.*;

/**
 * Das Land, das mit Version 2.6 im Osten und Süden dazukam: die Hochhausstadt Hochwil, das Bergdorf Schneehorn,
 * die Rennstrecke Kurvental und die Kaserne Wehrau. Ich baue es erst, wenn die alte Karte fertig ist, damit deren Häuser ihre Nummern behalten.
 */
public final class Neuland {
    /** Rechtecke in Zellen: x0, z0, x1, z1. */
    public static final int[] HOCHWIL = {794, 110, 861, 231}, SCHNEEHORN = {790, 330, 882, 640}, STRECKE = {552, 778, 734, 878}, KASERNE = {362, 782, 528, 874};
    /** Stellplätze für Panzer und Geländewagen der Kaserne: x, z in Zellen. */
    public static final int[][] PANZER = {{446, 826}, {451, 826}, {456, 826}}, JEEPS = {{464, 826}, {468, 826}, {472, 826}, {476, 826}};
    /** Rundkurs in Zellen, im Uhrzeigersinn ab der Zielgeraden. */
    static final float[][] KURS = {{598, 860}, {630, 861}, {664, 861}, {696, 858}, {714, 844}, {709, 826}, {691, 818}, {672, 827}, {654, 840}, {634, 836}, {626, 820}, {606, 812}, {584, 816}, {571, 834}, {578, 853}};

    public static boolean in(int[] r, int x, int z) { return x >= r[0] && z >= r[1] && x <= r[2] && z <= r[3]; }
    public static boolean in(int[] r, float x, float z) { return in(r, cellOf(x), cellOf(z)); }

    private final CityMap m;
    private final RoadNetwork net;
    private final CityGenerator gen;
    private final Erweiterung e;
    private final Random zufall;

    Neuland(CityGenerator gen, CityMap m, Erweiterung e) {
        this.gen = gen; this.m = m; this.e = e;
        net = m.roads;
        zufall = new Random(m.seed ^ 260);
    }

    void bauen() {
        land();
        int ab = net.edgeCount;
        strassen();
        freimachen(ab);
        net.markBridges(m, ab);
        net.rasterize(m, ab);
        net.finish();
        m.fusswege.markieren();
        hochwil();
        schneehorn();
        rennstrecke();
        kaserne();
        saum();
    }

    // ------------------------------------------------------------------ Land

    private void land() {
        insel(D_SUBURB, 415, 829, 172, 47, 88, 827, 100, 34, 40, 832, 262, 38, 44, 846, 60, 18, 22);
        insel(D_FOREST, 77, 832, 420, 48, 86, 830, 520, 44, 80, 834, 600, 36, 48, 822, 355, 30, 28);
        insel(D_SUBURB, 540, 640, 830, 92, 46, 578, 826, 44, 42, 700, 832, 44, 42);
        insel(D_INDUSTRIAL, 231, 445, 828, 88, 45, 392, 822, 44, 38, 500, 826, 40, 40);
        for (int[] p : new int[][]{{60, 812, 15}, {118, 846, 10}, {196, 818, 17}, {262, 852, 11}, {318, 838, 9}, {842, 700, 14}, {806, 738, 9}, {848, 826, 19}, {790, 862, 10}})
            insel(D_RESORT, p[0] * 7 + p[1], p[0], p[1], p[2], p[2]);
        // Kap mit dem Raketenplatz. Auch die beiden Abzweigungen liegen auf festem Boden, nicht auf der Brücke
        ganz = true;
        insel(D_AIRPORT, 803, 803, 808, 44, 40, 774, 764, 24, 20, 808, 728, 20, 22, 790, 780, 26, 22);
        ganz = false;
        if (System.getenv("OHNE33") == null) Klippe.land(m);
    }

    /** Wie bei den älteren Inseln, aber nur dort, wo noch Meer ist, und mit dem Kartenrand der grösseren Karte. */
    /** Das Kap darf auch über die alte Kartengrenze hinaus ins Meer wachsen. */
    private boolean ganz;
    private void insel(byte art, int salt, int... teile) {
        for (int z = 6; z < SIZE - 6; z++) for (int x = 6; x < SIZE - 6; x++) {
            if (!ganz && x < 766 && z < 766 || m.tile(x, z) != WATER) continue;
            float rand = gen.fbm(x * .047f, z * .047f, salt) - .5f, tiefe = -100;
            for (int i = 0; i < teile.length; i += 4) {
                float dx = (x - teile[i]) / (float) teile[i + 2], dz = (z - teile[i + 1]) / (float) teile[i + 3];
                float d = (1 - (float) Math.sqrt(dx * dx + dz * dz)) * Math.min(teile[i + 2], teile[i + 3]);
                tiefe = Math.max(tiefe, d + rand * (i == 0 ? 8 : 20));
            }
            tiefe = Math.min(tiefe, SIZE - Math.max(x, z) - 11 + rand * 14);
            if (tiefe <= 0) continue;
            m.tiles[idx(x, z)] = tiefe < (art == D_RESORT ? 5 : 3.2f) ? BEACH : GRASS;
            m.district[idx(x, z)] = art;
        }
    }

    // ------------------------------------------------------------------ Strassen

    private int knoten(float x, float z) {
        int b = 0; float d = 1e18f;
        for (int i = 0; i < net.nodeCount; i++) {
            float dx = net.nx[i] - x * CELL, dz = net.nz[i] - z * CELL;
            if (dx * dx + dz * dz < d) { d = dx * dx + dz * dz; b = i; }
        }
        return b;
    }

    /** Weiche Landstrasse durch alle Punkte. Eckige Knicke auf Brücken hätten Lücken im Geländer. */
    private void bogen(int a, int b, int... punkte) {
        int n = punkte.length / 2 + 2;
        float[] x = new float[n], z = new float[n];
        x[0] = net.nx[a]; z[0] = net.nz[a]; x[n - 1] = net.nx[b]; z[n - 1] = net.nz[b];
        for (int i = 1; i < n - 1; i++) { x[i] = cellCenter(punkte[i * 2 - 2]); z[i] = cellCenter(punkte[i * 2 - 1]); }
        int vor = a;
        float tx = 0, tz = 0;
        for (int i = 0; i < n - 1; i++) {
            float l = (float) Math.hypot(x[i + 1] - x[i], z[i + 1] - z[i]);
            // Richtung an beiden Enden, mit der Länge dieses Stücks gewichtet
            float ax = i == 0 ? x[1] - x[0] : x[i + 1] - x[i - 1], az = i == 0 ? z[1] - z[0] : z[i + 1] - z[i - 1];
            float bx = i == n - 2 ? x[i + 1] - x[i] : x[i + 2] - x[i], bz = i == n - 2 ? z[i + 1] - z[i] : z[i + 2] - z[i];
            float al = l / (float) Math.hypot(ax, az), bl = l / (float) Math.hypot(bx, bz);
            ax *= al; az *= al; bx *= bl; bz *= bl;
            if (i == 0) { tx = ax; tz = az; }
            int teile = Math.max(1, Math.round(l / 96));
            for (int k = 1; k <= teile; k++) {
                float t = k / (float) teile, t2 = t * t, t3 = t2 * t;
                float px = (2 * t3 - 3 * t2 + 1) * x[i] + (t3 - 2 * t2 + t) * ax + (3 * t2 - 2 * t3) * x[i + 1] + (t3 - t2) * bx;
                float pz = (2 * t3 - 3 * t2 + 1) * z[i] + (t3 - 2 * t2 + t) * az + (3 * t2 - 2 * t3) * z[i + 1] + (t3 - t2) * bz;
                float rx = (6 * t2 - 6 * t) * (x[i] - x[i + 1]) + (3 * t2 - 4 * t + 1) * ax + (3 * t2 - 2 * t) * bx;
                float rz = (6 * t2 - 6 * t) * (z[i] - z[i + 1]) + (3 * t2 - 4 * t + 1) * az + (3 * t2 - 2 * t) * bz;
                int ziel = i == n - 2 && k == teile ? b : net.addNode(px, pz);
                net.addCurve(vor, ziel, tx, tz, rx, rz, 9, 17, false);
                vor = ziel; tx = rx; tz = rz;
            }
        }
    }

    /** Auf anderen Zufallskarten kann ein altes Haus genau auf der neuen Strasse stehen. Es behält seine Nummer, verschwindet aber. */
    private void freimachen(int ab) {
        for (int e = ab; e < net.edgeCount; e++) for (int i = net.ePt0[e]; i < net.ePt0[e] + net.ePtN[e]; i++) {
            int cx = cellOf(net.ptX[i]), cz = cellOf(net.ptZ[i]);
            for (int z = cz - 1; z <= cz + 1; z++) for (int x = cx - 1; x <= cx + 1; x++) {
                if (!inside(x, z) || m.tile(x, z) != BUILDING) continue;
                Building h = m.buildings.get(m.buildingId[idx(x, z)]);
                if (Math.abs(cellCenter(x) - net.ptX[i]) > 9 || Math.abs(cellCenter(z) - net.ptZ[i]) > 9) continue;
                h.weg = true; if (System.getenv("BLOCKCITY_SCENARIO") != null) System.out.println("[NEULAND] Haus weg bei " + x + "," + z);
                for (int b = h.z0; b < h.z1; b++) for (int a = h.x0; a < h.x1; a++) { m.tiles[idx(a, b)] = GRASS; m.buildingId[idx(a, b)] = -1; }
            }
        }
    }

    private void strassen() {
        int seeburg = knoten(718, 214), blick = knoten(724, 340), kornried = knoten(617, 727), eisenau = knoten(470, 709), westfeld = knoten(252, 716);
        int[][] stadt = e.gitter(796, 112, 8, 14, 9);
        int[][] dorf = e.gitter(796, 440, 4, 4, 12);
        // Hochwil
        bogen(seeburg, stadt[0][10], 736, 217, 764, 206);
        int nord = e.punkt(812, 366);
        bogen(stadt[4][13], nord, 834, 262, 826, 300, 812, 332);
        bogen(stadt[2][0], stadt[5][0], 812, 92, 826, 82, 841, 92);
        // Schneehorn
        bogen(blick, nord, 752, 344, 784, 356);
        bogen(nord, dorf[1][0], 814, 392, 804, 418);
        int sued = e.punkt(822, 632);
        bogen(dorf[2][3], sued, 824, 500, 812, 536, 816, 580);
        // Rennstrecke: Die Zufahrt führt nördlich vorbei, eine kurze Boxengasse verbindet sie mit dem Kurs
        int tor = e.punkt(617, 790), box = e.punkt(600, 792);
        bogen(kornried, tor, 616, 752);
        bogen(tor, box);
        int osttor = e.punkt(690, 794);
        bogen(tor, osttor, 654, 790);
        bogen(osttor, sued, 738, 786, 790, 748, 818, 690);
        // Kaserne
        int wache = e.punkt(470, 800), ost = e.punkt(516, 803), west = e.punkt(382, 806);
        bogen(eisenau, wache, 472, 752);
        bogen(wache, ost); bogen(wache, west);
        bogen(ost, box, 548, 802, 572, 796);
        bogen(west, westfeld, 340, 800, 290, 776, 262, 748);
        // Der Kurs selber
        int n = KURS.length;
        int[] k = new int[n];
        for (int i = 0; i < n; i++) k[i] = e.punkt((int) KURS[i][0], (int) KURS[i][1]);
        net.streckeVon = net.edgeCount;
        for (int i = 0; i < n; i++) {
            float[] v = KURS[(i + n - 1) % n], a = KURS[i], b = KURS[(i + 1) % n], q = KURS[(i + 2) % n];
            net.addCurve(k[i], k[(i + 1) % n], b[0] - v[0], b[1] - v[1], q[0] - a[0], q[1] - a[1], 13, 30, false);
        }
        net.addStraight(box, k[11], 8, 9, false);
        net.streckeBis = net.edgeCount;
        // Rundstrasse über das Kap, sie kommt zuletzt, damit die anderen Strassen ihre Nummern behalten
        int abWest = knoten(766, 768), abOst = knoten(808, 718);
        bogen(abWest, abOst, 772, 792, 780, 822, 802, 834, 826, 822, 832, 794, 822, 764);
        if (System.getenv("OHNE33") == null) inselrunde();
    }

    /** Erste Kante der Ringstrasse und die erste danach. Die Kanten folgen sich im Uhrzeigersinn und bilden einen geschlossenen Kreis. */
    public static int ringVon, ringBis;
    /**
     * Mittellinie der Ringstrasse in Zellen: Geraden und Kreisbögen mit mindestens 380 m Radius. So fährt auch der schnellste
     * Wagen mit Vollgas durch. Sie beginnt auf dem Inselchen der Nordbrücke.
     */
    private static final int[] RING = {
            244, 38, 268, 42, 288, 54, 313, 75, 339, 96, 364, 118, 383, 131, 406, 138, 429, 139, 461, 135, 479, 127, 495, 115, 519, 93, 542, 71, 566, 50,
            584, 37, 605, 29, 627, 26, 651, 26, 674, 26, 695, 28, 715, 35, 733, 47, 748, 62, 760, 80, 767, 100, 769, 121, 769, 163, 769, 206, 769, 248,
            769, 291, 769, 333, 769, 376, 769, 418, 769, 461, 769, 503, 769, 546, 769, 588, 769, 631, 769, 673, 767, 694, 760, 714, 748, 732, 733, 747, 715, 759,
            695, 766, 674, 768, 631, 768, 588, 768, 545, 768, 502, 768, 459, 768, 416, 768, 374, 768, 331, 768, 288, 768, 245, 768, 202, 768, 159, 768, 116, 768,
            95, 766, 75, 759, 57, 747, 42, 732, 30, 714, 23, 694, 21, 673, 21, 639, 21, 604, 21, 570, 21, 535, 22, 520, 24, 505, 32, 464, 41, 422,
            49, 381, 58, 340, 60, 318, 60, 296, 58, 269, 55, 241, 56, 221, 63, 201, 76, 184, 107, 152, 138, 121, 170, 89, 201, 57, 221, 44};

    /**
     * Die Ringstrasse aus Version 3.3 führt einmal um die ganze Karte, aussen an allen Dörfern vorbei. Sie hängt hinten an,
     * damit die alten Strassen ihre Nummern behalten. Kurze Zufahrten verbinden sie mit den Inseln.
     */
    private void inselrunde() {
        int n = RING.length / 2, neu = net.nodeCount;
        float[] x = new float[n], z = new float[n];
        for (int i = 0; i < n; i++) { x[i] = cellCenter(RING[i * 2]); z[i] = cellCenter(RING[i * 2 + 1]); }
        int[] alt = new int[8];
        int[][] ziele = {{136, 140}, {379, 125}, {590, 53}, {764, 206}, {764, 348}, {617, 765}, {471, 764}, {290, 776}};
        for (int i = 0; i < ziele.length; i++) alt[i] = knoten(ziele[i][0], ziele[i][1]);
        int westfeld = knoten(51, 571);
        for (int i = 0; i < n; i++) net.addNode(x[i], z[i]);
        ringVon = net.edgeCount;
        for (int i = 0; i < n; i++) {
            int a = (i + n - 1) % n, c = (i + 1) % n, d = (i + 2) % n;
            float l = (float) Math.hypot(x[c] - x[i], z[c] - z[i]), ax = x[c] - x[a], az = z[c] - z[a], bx = x[d] - x[i], bz = z[d] - z[i], al = l / (float) Math.hypot(ax, az), bl = l / (float) Math.hypot(bx, bz);
            net.addCurve(neu + i, neu + c, ax * al, az * al, bx * bl, bz * bl, 13, 30, false);
        }
        ringBis = net.edgeCount;
        for (int k : alt) zufahrt(k, neu, n);
        zufahrt(westfeld, neu, n);
        int k = ringnah(cellCenter(58), cellCenter(341), neu, n);
        bogen(k, e.punkt(Klippe.LX + 4, 341), 50, 341, 40, 341);
    }
    private int ringnah(float x, float z, int neu, int n) {
        int b = neu; double bd = 1e18;
        for (int i = neu; i < neu + n; i++) { double d = Math.hypot(net.nx[i] - x, net.nz[i] - z); if (d < bd) { bd = d; b = i; } }
        return b;
    }
    private void zufahrt(int k, int neu, int n) { net.addStraight(k, ringnah(net.nx[k], net.nz[k], neu, n), 9, 13, false); }

    /** Kleine Raststätten auf den Inselchen, die vorher nur Sand waren. Die Häuser kommen wie beim Kap ganz am Schluss dazu. */
    void raststaetten() {
        Klippe.platz(m);
        Object[][] o = {{"Raststätte Nordbrücke", 225, 37}, {"Raststätte Westbrücke", 46, 224}, {"Raststätte Krabbeninsel", 70, 301}, {"Raststätte Sandbank", 41, 400}};
        for (Object[] r : o) {
            Building b = e.platz("Raststätte", (Integer) r[1] - 1, (Integer) r[2] - 6, 4, 3, 6);
            if (b == null) b = e.platz("Raststätte", (Integer) r[1] + 4, (Integer) r[2] + 3, 3, 3, 6);
            if (b == null) continue;
            b.name = (String) r[0]; b.sign = gen.signFor("food"); b.color = 0xf0e0c0ff;
            m.pois.add(new PointOfInterest("food", b.name, cellCenter(b.x0 + 1), cellCenter(b.z0 - 1)));
        }
    }

    // ------------------------------------------------------------------ Hochwil

    private void hochwil() {
        String[] dienst = {"bank", "hospital", "police", "clothes_shop", "car_shop", "weapon_shop", "gas_station", "bike_shop"};
        String[] name = {"Bank", "Spital", "Polizei", "Mode", "Autohaus", "Waffen", "Tankstelle", "Töff"};
        int nr = 0;
        for (int j = 0; j < 13; j++) for (int i = 0; i < 7; i++) {
            int x = 797 + i * 9, z = 113 + j * 9, ix = x + 1, iz = z + 1;
            for (int b = z; b < z + 8; b++) for (int a = x; a < x + 8; a++) {
                boolean rand = a == x || b == z || a == x + 7 || b == z + 7;
                m.tiles[idx(a, b)] = rand ? SIDEWALK : PLAZA;
                m.district[idx(a, b)] = D_DOWNTOWN;
            }
            float mitte = Math.max(Math.abs(i - 3) / 3.5f, Math.abs(j - 6) / 6.5f);
            if (i == 3 && (j == 3 || j == 9)) { gen.bigPark(ix, iz, true); continue; }
            if (i == 3 && j == 6) {
                Building t = gen.building(ix + 1, iz + 1, 4, 4, 168, D_DOWNTOWN);
                t.name = "Hochwil Tower"; t.color = 0x7fa6b8ff;
                m.pois.add(new PointOfInterest("landmark", "Hochwil Tower", cellCenter(ix + 3), cellCenter(iz)));
                continue;
            }
            if ((i * 5 + j * 3) % 11 == 0) { gen.park(ix, iz, 6, 6); continue; }
            if ((i + 2 * j) % 7 == 3 && nr < dienst.length && mitte < .9f) {
                Building b = gen.building(ix + 1, iz + 1, 4, 3, 9 + 3 * (nr % 3), D_DOWNTOWN);
                b.name = name[nr] + " Hochwil"; b.sign = gen.signFor(dienst[nr]);
                m.pois.add(new PointOfInterest(dienst[nr], b.name, cellCenter(ix + 3), cellCenter(iz)));
                nr++;
                continue;
            }
            float hoch = 1.25f - mitte;
            int art = zufall.nextInt(4);
            if (art == 0) gen.building(ix, iz, 6, 6, 24 + hoch * (50 + zufall.nextInt(60)), D_DOWNTOWN);
            else if (art == 1) gen.building(ix + 1, iz + 1, 4, 4, 30 + hoch * (60 + zufall.nextInt(70)), D_DOWNTOWN);
            else if (art == 2) {
                gen.building(ix, iz, 3, 6, 18 + hoch * (30 + zufall.nextInt(60)), D_DOWNTOWN);
                gen.building(ix + 4, iz + 1, 2, 4, 9 + hoch * (10 + zufall.nextInt(24)), D_DOWNTOWN);
            } else {
                gen.building(ix, iz, 6, 3, 18 + hoch * (30 + zufall.nextInt(50)), D_DOWNTOWN);
                gen.building(ix, iz + 4, 6, 2, 9 + hoch * (10 + zufall.nextInt(30)), D_DOWNTOWN);
            }
        }
        // Badestrand vor der Stadt
        for (int z = 118; z < 225; z++) for (int x = 862; x < SIZE - 6; x++) if (m.tile(x, z) == BEACH && m.tile(x + 1, z) != WATER) m.tiles[idx(x, z)] = BADESTRAND;
        for (int[] p : new int[][]{{812, 84}, {834, 78}, {834, 250}, {826, 284}, {822, 316}, {846, 88}}) e.weiler(p[0], p[1], D_SUBURB);
    }

    private void schneehorn() {
        e.quartier("Schneehorn", 796, 440, 3, 3, 12, D_FOREST);
        for (int[] p : new int[][]{{812, 392}, {804, 420}, {822, 498}, {812, 540}, {816, 584}}) e.weiler(p[0], p[1], D_FOREST);
    }

    private void rennstrecke() {
        // Tribünen an der Zielgeraden, Fahrerlager neben der Boxengasse
        for (int i = 0; i < 5; i++) haus("Tribüne", 606 + i * 13, 866, 10, 3, 12, 0xc4ccd4ff);
        haus("Tribüne", 630, 855, 9, 3, 12, 0xc4ccd4ff);
        haus("Tribüne", 646, 855, 9, 3, 12, 0xc4ccd4ff);
        e.boden(604, 795, 26, 9, PARKPLATZ);
        haus("Rennleitung", 634, 796, 6, 4, 12, 0xe8e4daff);
        m.pois.add(new PointOfInterest("landmark", "Rennstrecke Kurvental", cellCenter(637), cellCenter(795)));
        e.boden(633, 795, 8, 1, PLAZA);
    }

    private void kaserne() {
        for (int z = 806; z < 860; z++) for (int x = 376; x < 522; x++) if (m.tile(x, z) == GRASS) m.district[idx(x, z)] = D_AIRPORT;
        e.boden(386, 844, 124, 6, RUNWAY);
        e.boden(396, 838, 3, 6, ROLLWEG); e.boden(496, 838, 3, 6, ROLLWEG);
        e.boden(436, 820, 66, 18, VORFELD);
        e.boden(462, 803, 16, 17, VORFELD);
        for (int j = 0; j < 2; j++) for (int i = 0; i < 4; i++) haus("Kaserne", 384 + i * 12, 814 + j * 10, 9, 4, 9, 0x6f7552ff);
        for (int i = 0; i < 3; i++) haus("Flughalle", 482 + i * 9, 812, 7, 5, 12, 0x6f7552ff);
        haus("Kommando", 446, 811, 8, 5, 15, 0x7b8060ff);
        for (int[] p : new int[][]{{378, 811}, {378, 838}, {512, 838}, {458, 805}, {481, 805}}) haus("Wachturm", p[0], p[1], 2, 2, 12, 0x6f7552ff);
        m.pois.add(new PointOfInterest("landmark", "Kaserne Wehrau", cellCenter(450), cellCenter(810)));
        e.boden(445, 810, 10, 1, PLAZA);
    }

    /** Raketenplatz mit Kontrollzentrum, Montagehalle und Turm. Die Häuser kommen ganz am Schluss dazu. */
    void kap() {
        e.boden(792, 804, 17, 17, VORFELD);
        e.boden(809, 810, 15, 3, VORFELD);
        haus("Montagehalle", 789, 790, 9, 7, 24, 0xd8dce0ff);
        haus("Raumfahrtzentrum", 804, 790, 8, 5, 15, 0xc8d4deff);
        haus("Kontrollturm", 814, 797, 3, 3, 36, 0xe4e8ecff);
        haus("Treibstofflager", 812, 816, 6, 4, 9, 0xb8bec4ff);
        haus("Astronautenhaus", 784, 812, 4, 6, 12, 0xe9dcc2ff);
        m.pois.add(new PointOfInterest("rocket", "Raketenplatz Kap", cellCenter(800), cellCenter(812)));
    }

    /** Ein Haus auf freiem Grund. Liegt etwas im Weg, lasse ich es weg, damit andere Zufallskarten nicht stolpern. */
    private void haus(String name, int x, int z, int w, int d, int h, int farbe) {
        for (int j = z; j < z + d; j++) for (int i = x; i < x + w; i++) {
            byte t = m.tile(i, j);
            if (t == ROAD || t == BRIDGE || t == BUILDING || t == WATER || t == RUNWAY) { if (System.getenv("BLOCKCITY_SCENARIO") != null) System.out.println("[NEULAND] kein Platz: " + name + " " + x + "," + z); return; }
        }
        Building b = gen.building(x, z, w, d, h, D_AIRPORT);
        b.name = name; b.color = farbe;
    }

    /** Trottoirs, Bäume und Leuchtturm. */
    private void saum() {
        e.platz("Leuchtturm", 850, 824, 2, 2, 33);
        for (int z = 12; z < SIZE - 12; z++) for (int x = 12; x < SIZE - 12; x++) {
            if (x < 766 && z < 766) continue;
            int k = idx(x, z);
            if (m.tiles[k] != GRASS) continue;
            boolean rand = m.isRoad(x - 1, z) || m.isRoad(x + 1, z) || m.isRoad(x, z - 1) || m.isRoad(x, z + 1);
            if (rand) { if (m.fusswege.dichte(x, z) > 0) m.tiles[k] = SIDEWALK; continue; }
            if (m.district[k] == D_AIRPORT || in(STRECKE, x, z) && z > 806 && kursNah(x, z)) continue;
            float hain = gen.fbm(x * .05f, z * .05f, 61);
            int dichte = m.district[k] == D_FOREST ? hain > .4f ? 9 : 2 : m.district[k] == D_RESORT ? 6 : hain > .5f ? 5 : 0;
            if (zufall.nextInt(24) < dichte) m.tiles[k] = TREE;
        }
    }

    private boolean kursNah(int x, int z) {
        for (int j = -2; j <= 2; j++) for (int i = -2; i <= 2; i++) if (m.isRoad(x + i, z + j)) return true;
        return false;
    }
}
