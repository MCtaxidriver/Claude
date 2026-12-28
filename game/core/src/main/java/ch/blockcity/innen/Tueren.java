package ch.blockcity.innen;

import ch.blockcity.city.CityMap;
import com.badlogic.gdx.utils.Array;
import java.util.Random;
import static ch.blockcity.city.CityMap.*;

/** Ich suche für jedes Haus einen begehbaren Eingang und wähle die Einrichtung. Gleicher Seed ergibt gleiche Räume. */
public final class Tueren {
    /** Diese Bauten haben kein Inneres: Felsen, Masten, Tanks, offene Anlagen. */
    private static final java.util.Set<String> KEIN_HAUS = java.util.Set.of("Rock", "Container", "Crane", "Ship", "Silo", "Getreidesilo", "Stadion",
            "Fernsehturm", "Windrad", "Rebberg", "Camping", "Hochkamin", "Öltank", "Brecher", "Kieshalde", "Holzlager", "Funkfeuer", "Tribüne", "Wachturm");

    private final CityMap m;
    private final boolean[] erreichbar;
    static final int GLAS = 0x9cc8d8;
    public final Array<Tuer> alle = new Array<>();
    public final Tuer[] nachHaus;
    /** Häuser, bei denen keine Seite frei zugänglich ist. */
    public int ohneZugang, haeuser;

    public Tueren(CityMap m) {
        this.m = m;
        nachHaus = new Tuer[m.buildings.size];
        erreichbar = zugang();
        CityMap.PointOfInterest[] orte = new CityMap.PointOfInterest[m.buildings.size];
        for (CityMap.PointOfInterest p : m.pois) if (vorlageFuer(p) != null && !p.type.equals("property")) zuordnen(p, orte);
        for (CityMap.PointOfInterest p : m.pois) if (p.type.equals("property")) zuordnen(p, orte);
        for (int i = 0; i < nachHaus.length; i++) {
            if (m.buildings.get(i).weg || !istHaus(m.buildings.get(i))) continue; // abgerissen für die Ringstrasse
            haeuser++;
            Tuer t = eingang(i, orte[i]);
            if (t == null) { ohneZugang++; continue; }
            einrichten(t);
            nachHaus[i] = t;
            alle.add(t);
        }
    }

    public static boolean istHaus(Building b) { return b.name == null || !KEIN_HAUS.contains(b.name); }

    static Vorlage vorlageFuer(CityMap.PointOfInterest p) {
        return switch (p.type) {
            case "weapon_shop" -> Vorlage.WAFFEN;
            case "car_shop", "luxury_shop", "bike_shop" -> Vorlage.AUTOS;
            case "boat_shop" -> Vorlage.BOOTE;
            case "plane_shop" -> Vorlage.FLUGZEUGE;
            case "clothes_shop" -> Vorlage.KLEIDER;
            case "gas_station" -> Vorlage.TANKSTELLE;
            case "bank" -> Vorlage.BANK;
            case "hospital" -> Vorlage.SPITAL;
            case "police" -> Vorlage.POLIZEI;
            case "tuning_shop" -> Vorlage.TUNING;
            case "food" -> essen(p.name);
            case "property" -> geschaeft(p.name);
            default -> null;
        };
    }

    /** Kaufbare Geschäfte richte ich nach ihrem Namen ein. */
    private static Vorlage geschaeft(String n) {
        if (n.startsWith("Kiosk")) return Vorlage.KIOSK;
        if (n.startsWith("Wasch")) return Vorlage.WASCHSTRASSE;
        if (n.startsWith("Nacht")) return Vorlage.CLUB;
        if (n.startsWith("Brauerei")) return Vorlage.BRAUEREI;
        if (n.startsWith("Kino")) return Vorlage.KINO;
        if (n.startsWith("Weingut")) return Vorlage.WEINKELLER;
        if (n.startsWith("Spielsalon")) return Vorlage.SPIELSALON;
        if (n.startsWith("Boxclub")) return Vorlage.BOXCLUB;
        if (n.startsWith("Wellness")) return Vorlage.WELLNESS;
        if (n.startsWith("Schreinerei")) return Vorlage.SCHREINEREI;
        if (n.startsWith("Galerie")) return Vorlage.GALERIE;
        return Vorlage.HOTEL;
    }

    /** Beim Essen sagt der Name, was drin ist. */
    private static Vorlage essen(String n) {
        if (n.startsWith("Bäckerei")) return Vorlage.BAECKEREI;
        if (n.startsWith("Pizzeria")) return Vorlage.PIZZERIA;
        if (n.startsWith("Kaffee")) return Vorlage.CAFE;
        if (n.startsWith("Bar") || n.startsWith("Strandbar")) return Vorlage.BAR;
        return n.contains("laden") || n.startsWith("Markthalle") ? Vorlage.SUPERMARKT : Vorlage.RESTAURANT;
    }

    /** Ort und Haus gehören zusammen, wenn der Name stimmt. Sonst nehme ich das nächste freie Haus mit Eingang. */
    private void zuordnen(CityMap.PointOfInterest p, CityMap.PointOfInterest[] orte) {
        int best = -1; float bd = p.type.equals("property") ? 90f : 30f;
        int cx = cellOf(p.pos.x), cz = cellOf(p.pos.z);
        for (int z = cz - 12; z <= cz + 12; z++) for (int x = cx - 12; x <= cx + 12; x++) {
            int id = inside(x, z) ? m.buildingId[idx(x, z)] : -1;
            if (id < 0 || orte[id] != null) continue;
            Building b = m.buildings.get(id);
            if (b.weg || !istHaus(b)) continue;
            float dx = Math.max(0, Math.max(b.x0 * CELL - p.pos.x, p.pos.x - b.x1 * CELL)), dz = Math.max(0, Math.max(b.z0 * CELL - p.pos.z, p.pos.z - b.z1 * CELL));
            float d = (float) Math.sqrt(dx * dx + dz * dz) + (p.name.equals(b.name) ? -25f : b.sign != 0 ? 40f : 0f);
            if (d < bd && eingang(id, p) != null) { bd = d; best = id; }
        }
        if (best >= 0) orte[best] = p;
    }

    /** Alle Zellen, die zu einer grösseren zusammenhängenden Fläche gehören. Eingeschlossene Höfe fallen weg. */
    private boolean[] zugang() {
        boolean[] gut = new boolean[SIZE * SIZE];
        byte[] besucht = new byte[SIZE * SIZE];
        int[] liste = new int[SIZE * SIZE];
        int[] nachbar = {-1, 1, -SIZE, SIZE};
        for (int s = 0; s < besucht.length; s++) {
            if (besucht[s] != 0 || !m.isWalkable(s % SIZE, s / SIZE)) continue;
            int n = 1; liste[0] = s; besucht[s] = 1;
            for (int i = 0; i < n; i++) for (int d : nachbar) {
                int k = liste[i] + d;
                if (k < 0 || k >= besucht.length || besucht[k] != 0 || Math.abs(k % SIZE - liste[i] % SIZE) > 1 || !m.isWalkable(k % SIZE, k / SIZE)) continue;
                besucht[k] = 1; liste[n++] = k;
            }
            if (n > 150) for (int i = 0; i < n; i++) gut[liste[i]] = true;
        }
        return gut;
    }

    private Tuer eingang(int nr, CityMap.PointOfInterest ort) {
        Building b = m.buildings.get(nr);
        float x0 = b.x0 * CELL, z0 = b.z0 * CELL, x1 = b.x1 * CELL, z1 = b.z1 * CELL;
        float rand = "Leuchtturm".equals(b.name) ? 2f : "Flugleitung".equals(b.name) ? 4f : "Villa".equals(b.name) && b.x0 >= 512 ? 8f : 0f;
        x0 += rand; z0 += rand; x1 -= rand; z1 -= rand;
        Tuer best = null; float bs = Float.MAX_VALUE;
        for (int seite = 0; seite < 4; seite++) {
            int nx = seite == 2 ? 1 : seite == 3 ? -1 : 0, nz = seite == 0 ? 1 : seite == 1 ? -1 : 0;
            int tx = nz, tz = -nx;
            float fx = nx > 0 ? x0 : nx < 0 ? x1 : (x0 + x1) / 2, fz = nz > 0 ? z0 : nz < 0 ? z1 : (z0 + z1) / 2;
            float halb = (nz != 0 ? x1 - x0 : z1 - z0) / 2 - 1.6f;
            for (float o = 0; o <= halb; o += 2) for (int s = -1; s <= 1; s += 2) {
                if (o == 0 && s > 0) continue;
                float x = fx + tx * o * s, z = fz + tz * o * s;
                float preis = o * 1.2f + (seite == 0 ? 0 : seite == 1 ? 8 : 10);
                // Beim Empfang stehen in der Mitte Glastüren und Säulen, darum gehe ich seitlich hinein
                if ("Empfang".equals(b.name) && Math.abs(o - 18) > 0.1f) continue;
                int boden = platz(x, z, nx, nz, tx, tz, rand);
                if (boden < 0) continue;
                preis += boden;
                if (ort != null) preis += 0.8f * (float) Math.hypot(x - nx * 3 - ort.pos.x, z - nz * 3 - ort.pos.z);
                if (preis >= bs) continue;
                bs = preis;
                best = new Tuer();
                best.nr = nr; best.haus = b; best.ort = ort;
                best.nx = nx; best.nz = nz; best.tx = tx; best.tz = tz; best.x = x; best.z = z;
                best.x0 = x0; best.z0 = z0; best.x1 = x1; best.z1 = z1;
            }
        }
        return best;
    }

    /** Zuschlag für den Boden vor der Tür oder -1, wenn dort jemand anstösst. */
    private int platz(float x, float z, int nx, int nz, int tx, int tz, float rand) {
        int zuschlag = 0;
        for (float aus = rand + 0.5f; aus <= rand + 2.6f; aus += 1f) for (float q = -1f; q <= 1f; q += 1f) {
            float px = x - nx * aus + tx * q, pz = z - nz * aus + tz * q;
            int cx = cellOf(px), cz = cellOf(pz);
            if (!inside(cx, cz) || !m.isWalkable(cx, cz) || !erreichbar[idx(cx, cz)]) return -1;
            byte t = m.tile(cx, cz);
            if (t == HOF || t == EINFAHRT) return -1;
            zuschlag = Math.max(zuschlag, t == SIDEWALK || t == PLAZA ? 0 : roadTile(t) ? 14 : 5);
        }
        float ax = x - nx * 1.3f, az = z - nz * 1.3f;
        float bx0 = ax - 1.2f, bx1 = ax + 1.2f, bz0 = az - 1.2f, bz1 = az + 1.2f;
        return kasten(m.extraBoxes, bx0, bz0, bx1, bz1) ? -1 : zuschlag;
    }

    private static boolean kasten(com.badlogic.gdx.utils.FloatArray b, float x0, float z0, float x1, float z1) {
        for (int i = 0; i < b.size; i += 5) if (b.items[i] < x1 && b.items[i + 2] > x0 && b.items[i + 1] < z1 && b.items[i + 3] > z0) return true;
        return false;
    }

    private static final Vorlage[] ZENTRUM = {Vorlage.BUERO, Vorlage.LOBBY, Vorlage.LOBBY, Vorlage.CAFE, Vorlage.RESTAURANT, Vorlage.SUPERMARKT, Vorlage.FITNESS, Vorlage.BIBLIOTHEK, Vorlage.BAR, Vorlage.PRAXIS, Vorlage.LOFT,
            Vorlage.BAECKEREI, Vorlage.COIFFEUR, Vorlage.BUCHLADEN, Vorlage.ELEKTRONIK, Vorlage.POST, Vorlage.MUSEUM, Vorlage.KINO, Vorlage.PIZZERIA, Vorlage.APOTHEKE, Vorlage.MUSIKLADEN, Vorlage.GALERIE, Vorlage.BOXCLUB, Vorlage.SPIELZEUG, Vorlage.EINSTELLHALLE};
    private static final Vorlage[] WOHNEN = {Vorlage.WOHNUNG, Vorlage.WOHNUNG, Vorlage.WG, Vorlage.FAMILIE, Vorlage.LOFT, Vorlage.CAFE, Vorlage.SUPERMARKT, Vorlage.WASCHKUECHE, Vorlage.BAR, Vorlage.SCHULZIMMER, Vorlage.SPIELSALON, Vorlage.PRAXIS, Vorlage.BUERO,
            Vorlage.BAECKEREI, Vorlage.COIFFEUR, Vorlage.BLUMEN, Vorlage.PIZZERIA, Vorlage.APOTHEKE, Vorlage.ZOOLADEN, Vorlage.KITA, Vorlage.BROCKENHAUS, Vorlage.VEREIN, Vorlage.BOXCLUB, Vorlage.POST, Vorlage.VERSTECK};
    private static final Vorlage[] VORORT = {Vorlage.WOHNUNG, Vorlage.WOHNUNG, Vorlage.FAMILIE, Vorlage.FAMILIE, Vorlage.WG, Vorlage.LOFT, Vorlage.LOFT, Vorlage.ATELIER, Vorlage.CAFE, Vorlage.WASCHKUECHE, Vorlage.PRAXIS, Vorlage.BAECKEREI, Vorlage.BLUMEN, Vorlage.VEREIN, Vorlage.KAPELLE, Vorlage.KITA, Vorlage.VERSTECK};
    private static final Vorlage[] FERIEN = {Vorlage.WOHNUNG, Vorlage.LOFT, Vorlage.BAR, Vorlage.RESTAURANT, Vorlage.CAFE, Vorlage.SPIELSALON, Vorlage.PIZZERIA, Vorlage.SUITE, Vorlage.WELLNESS, Vorlage.GALERIE, Vorlage.BAECKEREI, Vorlage.BLUMEN};
    private static final Vorlage[] INDUSTRIE = {Vorlage.LAGER, Vorlage.LAGER, Vorlage.WERKSTATT, Vorlage.WERKSTATT, Vorlage.BUERO, Vorlage.SCHREINEREI, Vorlage.BRAUEREI, Vorlage.EINSTELLHALLE, Vorlage.SERVER, Vorlage.BOXCLUB, Vorlage.VERSTECK, Vorlage.VERSTECK};
    private Vorlage letzte;

    /** Zufällig, aber zum Baukörper passend und nie zweimal hintereinander dasselbe. */
    private Vorlage auslosen(Vorlage[] liste, Building b, Random z) {
        float klein = Math.min(b.x1 - b.x0, b.z1 - b.z0) * CELL, gross = Math.max(b.x1 - b.x0, b.z1 - b.z0) * CELL;
        Vorlage v = liste[0];
        for (int i = 0; i < 12; i++) {
            v = liste[z.nextInt(liste.length)];
            if (v != letzte && v.breite <= gross + 3 && Math.min(v.breite, v.tiefe) <= klein + 1) break;
        }
        return letzte = v;
    }

    private void einrichten(Tuer t) {
        Random z = new Random(m.seed * 31 + t.nr * 7919L);
        z.nextInt();
        Building b = t.haus;
        t.vorlage = t.ort != null ? vorlageFuer(t.ort) : nachName(b.name);
        if (t.vorlage == null) {
            Vorlage[] liste = switch (b.kind) {
                case D_DOWNTOWN -> ZENTRUM;
                case D_RESIDENTIAL -> WOHNEN;
                case D_INDUSTRIAL -> INDUSTRIE;
                case D_RESORT, D_BEACH -> FERIEN;
                default -> VORORT;
            };
            t.vorlage = auslosen(liste, b, z);
        }
        int[] holz = {0x7a4c2c, 0x5a3a28, 0x8a2f2a, 0x2f5f4a, 0x2a4a7a, 0x8a6a3a};
        t.blatt = holz[z.nextInt(holz.length)];
        t.rahmen = 0xd8d2c4;
        if (t.vorlage.halle()) { t.breite = 2f; t.blatt = 0x56646e; t.rahmen = 0xe0a020; }
        else if (!t.vorlage.privat() && t.vorlage != Vorlage.KAPELLE) { t.breite = 1.9f; t.blatt = GLAS; t.rahmen = farbe(t.vorlage); }
        // Auf den neuen Inseln und an Hallentoren stehen Bretter und Tore weiter vor der Wand
        if ((b.x0 >= 512 || b.z0 >= 512) && t.vorlage != Vorlage.VILLA) t.vor = 0.6f;
    }

    /** Rahmenfarbe als Hinweis, was hinter der Tür liegt. */
    static int farbe(Vorlage v) {
        return switch (v) {
            case CAFE, RESTAURANT, BAR, KIOSK, SUPERMARKT, TANKSTELLE, BAECKEREI, PIZZERIA, BRAUEREI -> 0xe8902c;
            case BLUMEN, APOTHEKE, ZOOLADEN -> 0x38a058;
            case POST -> 0xe8b820;
            case KINO, BOXCLUB -> 0xa81c30;
            case ELEKTRONIK, MUSIKLADEN -> 0x7a3aa8;
            case COIFFEUR, SPIELZEUG -> 0xe06a98;
            case MUSEUM, GALERIE, KAPELLE -> 0xc8b890;
            case WAFFEN -> 0xc8301c;
            case SPITAL, PRAXIS, STATION, OP, LABOR -> 0xf2f2f2;
            case POLIZEI -> 0x2848b8;
            case BANK -> 0xe0b020;
            case KLEIDER, CLUB -> 0xd83a9a;
            case AUTOS, BOOTE, FLUGZEUGE -> 0x2f7ad0;
            default -> 0x46525c;
        };
    }

    private static Vorlage nachName(String n) {
        if (n == null) return null;
        return switch (n) {
            case "Scheune" -> Vorlage.STALL;
            case "Hangar", "Flughalle" -> Vorlage.HANGAR;
            case "Terminal", "Empfang", "Seilbahnstation" -> Vorlage.WARTEHALLE;
            case "Hotel", "Flughafenhotel" -> Vorlage.LOBBY;
            case "Sägerei" -> Vorlage.WERKSTATT;
            case "Uferkiosk" -> Vorlage.CAFE;
            case "Leuchtturm", "Flugleitung" -> Vorlage.KONTROLLRAUM;
            case "Villa" -> Vorlage.VILLA;
            case "Mietwagen", "Kommando", "Rennleitung" -> Vorlage.BUERO;
            case "Kaserne" -> Vorlage.WOHNUNG;
            case "Huette", "Berghütte", "Wärterhaus" -> Vorlage.WOHNUNG;
            default -> null;
        };
    }
}
