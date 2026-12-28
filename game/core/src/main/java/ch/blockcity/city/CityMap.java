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
    /** Anzahl Zellen pro Seite, je acht Meter. */
    public static final int SIZE = 896;
    /** So gross war die Karte bis Version 2.5. Was sich Spielstände nach Nummer merken, verteile ich weiter nur in diesem Teil. */
    public static final int ALT = 768;
    /** So viele Häuser standen, bevor im Osten und Süden neues Land dazukam. */
    public int altHaeuser, altOrte;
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
    public static final byte BRIDGE = 11;  // Brücke über Wasser: befahrbar/begehbar wie Strasse

    /** Strasse oder Brücke (befahrbar). */
    public static boolean roadTile(byte t) { return t == ROAD || t == BRIDGE; }

    public static final byte VORFELD = 14, ROLLWEG = 15, PARKPLATZ = 16;
    public static final byte FELDWEG=17, HECKE=18, SCHLEPPER=19;
    public static final byte BADESTRAND=20, AUSSICHT=21;
    public static final byte GLEIS=22, WERKHOF=23;
    public static final byte HOF = 12;
    public static final byte EINFAHRT = 13;

    // Bezirke
    public static final byte D_DOWNTOWN = 0;
    public static final byte D_RESIDENTIAL = 1;
    public static final byte D_INDUSTRIAL = 2;
    public static final byte D_PARK = 3;
    public static final byte D_AIRPORT = 4;
    public static final byte D_BEACH = 5;
    public static final byte D_SUBURB = 6;
    public static final byte D_FOREST = 7;
    public static final byte D_DESERT = 8;
    public static final byte D_RESORT = 9;
    public static final byte D_ACKER = 10;

    public static final byte D_RAPS=11, D_MAIS=12, D_KLEE=13, D_BRACHE=14;
    public static int ackerfarbe(byte art) {
        return switch (art) {
            case D_RAPS -> 0xe8bf39ff;
            case D_MAIS -> 0x98ad42ff;
            case D_KLEE -> 0x679844ff;
            case D_BRACHE -> 0xb78255ff;
            default -> 0xd9a756ff;
        };
    }

    public final byte[] tiles = new byte[SIZE * SIZE];
    public final byte[] district = new byte[SIZE * SIZE];
    /** Index in buildings pro Zelle, -1 wenn keins. */
    public final int[] buildingId = new int[SIZE * SIZE];
    public final Array<Building> buildings = new Array<>();
    /** Wo schon etwas steht, das kein Haus ist. */
    public final Plaetze plaetze = new Plaetze(this);
    /** Interessante Orte (Shops, Spawn, Spital, Flughafen ...), von Generator und Systemen genutzt. */
    public final Array<PointOfInterest> pois = new Array<>();
    public final Vector3 playerSpawn = new Vector3();
    /** Strassengraph (Kreuzungen, Kurven, Brücken); wird vom CityGenerator gebaut. */
    public RoadNetwork roads;
    public final Fusswege fusswege = new Fusswege(this);
    public long seed;
    /** Stellen, die eben bleiben sollen: Zelle x, Zelle z, Rand. */
    final com.badlogic.gdx.utils.IntArray feste = new com.badlogic.gdx.utils.IntArray();
    public void fest(float x, float z, int rand) { feste.addAll(cellOf(x), cellOf(z), rand); }
    /** Mond oder Raumstation, solange ich dort bin. Dann gelten deren Boden und Wände. */
    public ch.blockcity.weltraum.Fremdwelt fremd;
    /** Hügel und Berge, null solange die Karte noch gebaut wird. */
    public Gelaende gelaende;
    /** Bodenhöhe der Landschaft an dieser Stelle, ohne Häuser und Innenräume. */
    public float boden(float x, float z) { if (keller != null && keller.unten(x, z)) return keller.y; return fremd != null ? fremd.boden(x, z) : gelaende == null ? 0 : gelaende.hoehe(x, z); }

    public static class Building {
        public int x0, z0, x1, z1; // Zellen, x1/z1 exklusiv
        public float height;
        public int color;   // RGBA8888
        public byte kind;   // Bezirk des Gebäudes
        public String name; // optional (Shop-Name usw.)
        public int sign;    // Schildfarbe RGBA8888 ueber dem Eingang (0 = keins)
        public boolean weg; // alter Klotzfels, an dem jetzt ein Hang steht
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

    public byte tile(int cx, int cz) { return inside(cx, cz) ? tiles[idx(cx, cz)] : fremd != null ? GRASS : WATER; }
    public byte tileAt(float x, float z) { return tile(cellOf(x), cellOf(z)); }
    public byte districtAt(float x, float z) {
        int cx = cellOf(x), cz = cellOf(z);
        return inside(cx, cz) ? district[idx(cx, cz)] : D_BEACH;
    }
    public float heightAt(int cx, int cz) {
        int id = inside(cx, cz) ? buildingId[idx(cx, cz)] : -1;
        return id < 0 ? 0f : buildings.get(id).height;
    }

    /** Bauten, die ihr Grundstück nicht ausfüllen. */
    static boolean schmal(String name) {
        if (name == null) return false;
        return switch (name) {
            case "Windrad", "Holzlager", "Brecher", "Camping", "Leuchtturm", "Flugleitung", "Hochkamin", "Getreidesilo", "Funkfeuer", "Crane", "Öltank", "Rebberg", "Kieshalde", "Fernsehturm", "Wachturm", "Tribüne" -> true;
            default -> false;
        };
    }
    public boolean schmal(Building b) { return schmal(b.name); }

    private Koerper koerper;
    /** Alle festen Körper der Karte. Kommen Häuser dazu, baue ich sie neu. */
    /** Feste Teile, die nicht aus dem Stadtplan kommen, etwa die Wahrzeichen: x0, y0, z0, x1, y1, z1. */
    final com.badlogic.gdx.utils.FloatArray festeTeile = new com.badlogic.gdx.utils.FloatArray();
    public void fest(float x0, float y0, float z0, float x1, float y1, float z1) { festeTeile.addAll(x0, y0, z0, x1); festeTeile.addAll(y1, z1); koerper = null; }

    /** Für Bauten, die während des Spiels wachsen. Danach {@link #koerperNeu} rufen. */
    public com.badlogic.gdx.utils.FloatArray festeTeile() { return festeTeile; }
    public Koerper koerper() {
        if (koerper == null || koerper.haeuser() != buildings.size || koerper.tueren != tueren) koerper = new Koerper(this);
        return koerper;
    }
    /** Nach dem Setzen der Türen rufe ich das einmal auf, damit auch die Lifthäuser auf den Dächern stehen. */
    // ---------------------------------------------------------------- Dinge, die sich bewegen lassen
    private final com.badlogic.gdx.utils.IntSet umgefahren = new com.badlogic.gdx.utils.IntSet();
    /** Beweglich feste Kisten {x0, y0, z0, x1, y1, z1}, zum Beispiel Container am Kran. */
    /** Laternen ausserhalb des Strassenplans {x, z}, siehe {@link Masten}. */
    public final com.badlogic.gdx.utils.Array<float[]> masten = new com.badlogic.gdx.utils.Array<>();
    final com.badlogic.gdx.utils.Array<float[]> kisten = new com.badlogic.gdx.utils.Array<>();
    /** Steht hier gerade nichts mehr, weil jemand hineingefahren ist? */
    public boolean umgefahren(int x, int z) { return umgefahren.size > 0 && umgefahren.contains(z * SIZE + x); }
    public void loesen(int x, int z, float ax, float az, float r) { umgefahren.add(z * SIZE + x); if (koerper != null) koerper.entferne(ax, az, r); }
    public void aufstellen(int x, int z) { if (umgefahren.remove(z * SIZE + x) && koerper != null) koerper.wieder(x, z); }
    public void stelle(float[] kiste) { kisten.add(kiste); if (koerper != null) koerper.kiste(kiste); }
    public void nimm(float[] kiste) { kisten.removeValue(kiste, true); if (koerper != null) koerper.ohneKiste(kiste); }
    public void koerperNeu() { koerper = new Koerper(this); }
    private Gelaender gelaender;
    public Gelaender gelaender() { return gelaender == null ? gelaender = new Gelaender(this) : gelaender; }
    /** Offenes Wasser, auch neben der Fahrbahn einer Brücke. */
    /** Die Tiefgarage, in der ich gerade stehe. Solange ich unten bin, liegt der Boden dort tiefer. */
    public Keller keller;
    public static final class Keller {
        public final float x0, z0, x1, z1, y, hoch;
        /** Runder Raum: Mitte und Radius. */
        public float rx, rz, r;
        /** Möbel: x0, z0, x1, z1 hintereinander. */
        public float[] fest = {};
        public Keller(float x0, float z0, float x1, float z1, float y, float hoch) { this.x0 = x0; this.z0 = z0; this.x1 = x1; this.z1 = z1; this.y = y; this.hoch = hoch; }
        public boolean unten(float x, float z) { return x > x0 && x < x1 && z > z0 && z < z1; }
        public boolean drin(Vector3 p) { return p.y < y + hoch && unten(p.x, p.z); }
        /** Weg bis zur nächsten Wand, zum Boden oder zur Decke. */
        float strahl(float ox, float oy, float oz, float dx, float dy, float dz, float max) {
            if (dx > 1e-5f) max = Math.min(max, (x1 - ox) / dx); else if (dx < -1e-5f) max = Math.min(max, (x0 - ox) / dx);
            if (dz > 1e-5f) max = Math.min(max, (z1 - oz) / dz); else if (dz < -1e-5f) max = Math.min(max, (z0 - oz) / dz);
            if (dy > 1e-5f) max = Math.min(max, (y + hoch - oy) / dy); else if (dy < -1e-5f) max = Math.min(max, (y - oy) / dy);
            if (r > 0) { // von innen gegen den Zylinder
                float a = dx * dx + dz * dz, b = (ox - rx) * dx + (oz - rz) * dz, c = (ox - rx) * (ox - rx) + (oz - rz) * (oz - rz) - r * r;
                if (a > 1e-7f) max = Math.min(max, c > 0 ? 0 : (-b + (float) Math.sqrt(b * b - a * c)) / a);
            }
            return Math.max(0, max);
        }
        boolean stoss(Vector3 p, float r, Vector3 n) {
            float x = p.x, z = p.z;
            for (int i = 0; i < fest.length; i += 4) {
                float a = x - fest[i] + r, b = fest[i + 2] + r - x, c = z - fest[i + 1] + r, d = fest[i + 3] + r - z;
                if (a <= 0 || b <= 0 || c <= 0 || d <= 0) continue;
                float k = Math.min(Math.min(a, b), Math.min(c, d));
                if (k == a) x -= a; else if (k == b) x += b; else if (k == c) z -= c; else z += d;
            }
            x = MathUtils.clamp(x, x0 + r, x1 - r); z = MathUtils.clamp(z, z0 + r, z1 - r);
            if (this.r > 0) { float dx = x - rx, dz = z - rz, l = (float) Math.sqrt(dx * dx + dz * dz), m = this.r - r; if (l > m) { x = rx + dx / l * m; z = rz + dz / l * m; } }
            boolean hit = x != p.x || z != p.z;
            if (n != null) { n.set(x - p.x, 0, z - p.z); if (hit) n.nor(); }
            p.x = x; p.z = z;
            return hit;
        }
    }
    /** Zimmer im Obergeschoss, in dem ich gerade bin. Anders als beim Keller bleibt der Boden darunter, wo er ist. */
    public Keller etage;
    private boolean inEtage(float x, float y, float z) { return etage != null && y > etage.y - .7f && y < etage.y + etage.hoch && etage.unten(x, z); }
    private Keller zimmer(float x, float y, float z) { return keller != null && y < keller.y + keller.hoch && keller.unten(x, z) ? keller : inEtage(x, y, z) ? etage : null; }
    private boolean imKeller(float x, float y, float z) { return zimmer(x, y, z) != null; }
    /** Boden des Zimmers an dieser Stelle oder -1000. */
    public float etagenboden(float x, float y, float z) { return inEtage(x, y, z) ? etage.y : -1000; }

    public boolean wasser(float x, float z) {
        byte t = tileAt(x, z);
        return t == WATER || t == BRIDGE && roads != null && !roads.andereFahrbahn(-1, x, z, .3f);
    }

    /** Haus, auf dessen Dach das Lifthäuschen gerade sichtbar ist, sonst -1. */
    public int lifthaus = -1;

    /** Höchste feste Fläche unter Füssen auf Höhe y (Dach, Kasten, Terrasse) oder -1000. */
    public float oben(float x, float z, float y) { if (imKeller(x, y, z)) return -1000; return fremd != null ? fremd.oben(x, z, y) : koerper().oben(x, z, y); }
    /** Steht an (x,z) wirklich ein Dach? */
    public boolean aufDach(float x, float z) { return oben(x, z, 1e6f) > 0; }

    public boolean hofMauer(int x, int z) {
        byte t=tile(x,z);
        return t!=HOF && t!=EINFAHRT && t!=BUILDING;
    }

    public boolean isRoad(int cx, int cz) { byte t = tile(cx, cz); return t == ROAD || t == BRIDGE; }
    public boolean isWalkable(int cx, int cz) {
        byte t = tile(cx, cz);
        return t != BUILDING && t != WATER && t != TREE;
    }

    /** Zusaetzliche Kollisionsboxen (minX, minZ, maxX, maxZ, obereKante), z.B. Waende von Wahrzeichen. */
    public final com.badlogic.gdx.utils.FloatArray extraBoxes = new com.badlogic.gdx.utils.FloatArray();
    /** Oberkante für Kästen, die nur Platz freihalten. Fest ist dort, was {@link Koerper} kennt. */
    public static final float PLAN = -1000f;
    public void addBox(float minX, float minZ, float maxX, float maxZ, float top) {
        extraBoxes.add(minX); extraBoxes.add(minZ); extraBoxes.add(maxX); extraBoxes.add(maxZ); extraBoxes.add(top);
    }


    /** Sperrzonen nur für NPCs (minX, minZ, maxX, maxZ), z.B. Innenraum der Wohnhäuser. Der Spieler kommt rein. */
    public final com.badlogic.gdx.utils.FloatArray npcBoxes = new com.badlogic.gdx.utils.FloatArray();
    public void addNpcBox(float minX, float minZ, float maxX, float maxZ) {
        npcBoxes.add(minX); npcBoxes.add(minZ); npcBoxes.add(maxX); npcBoxes.add(maxZ);
    }
    /** Schiebt eine NPC-Figur aus den Sperrzonen. */
    public boolean resolveNpcZones(Vector3 pos, float radius) {
        boolean hit = false;
        float[] b = npcBoxes.items;
        for (int i = 0; i < npcBoxes.size; i += 4) if (boxPush(pos, radius, b[i], b[i + 1], b[i + 2], b[i + 3])) hit = true;
        return hit;
    }

    /** Strahl gegen die Zusatzboxen (Hauswände, Wahrzeichen). Distanz bis zum Treffer oder maxDist. */
    public float raycastBoxes(float ox, float oy, float oz, float dx, float dy, float dz, float maxDist) {
        if (imKeller(ox, oy, oz)) return maxDist;
        float best = maxDist;
        float ex = ox + dx * maxDist, ez = oz + dz * maxDist;
        float rx0 = Math.min(ox, ex), rx1 = Math.max(ox, ex), rz0 = Math.min(oz, ez), rz1 = Math.max(oz, ez);
        float[] b = extraBoxes.items;
        for (int i = 0; i < extraBoxes.size; i += 5) {
            float x0 = b[i], z0 = b[i + 1], x1 = b[i + 2], z1 = b[i + 3], top = b[i + 4];
            if (x1 < rx0 || x0 > rx1 || z1 < rz0 || z0 > rz1) continue;
            float tmin = 0f, tmax = best;
            if (Math.abs(dx) < 1e-6f) { if (ox < x0 || ox > x1) continue; }
            else { float a = (x0 - ox) / dx, c = (x1 - ox) / dx; tmin = Math.max(tmin, Math.min(a, c)); tmax = Math.min(tmax, Math.max(a, c)); }
            if (Math.abs(dz) < 1e-6f) { if (oz < z0 || oz > z1) continue; }
            else { float a = (z0 - oz) / dz, c = (z1 - oz) / dz; tmin = Math.max(tmin, Math.min(a, c)); tmax = Math.min(tmax, Math.max(a, c)); }
            if (tmin > tmax) continue;
            if (Math.min(oy + dy * tmin, oy + dy * tmax) >= top) continue; // über die Wand hinweg
            best = tmin;
        }
        return best;
    }

    /** Türen aller Häuser und der Innenraum, der gerade begehbar ist. */
    public ch.blockcity.innen.Tueren tueren;
    public ch.blockcity.innen.Raum innen;
    /** Haustür des aktiven Raums geschlossen. */
    public boolean innenZu = true;
    /** Geschlossene Haustür des nächsten Safehouses (x0,y0,z0,x1,y1,z1) oder null. */
    public float[] haustuer;

    /** Ist das Haus auf dieser Höhe gerade begehbar? Dann gelten Wände und Möbel des Raums. */
    /** Gehört dieser Teil zum geladenen Haus selbst? Treppen, Hecken und Pools daneben bleiben fest, auch wenn das Haus offen steht. */
    boolean imHohlen(float[] a, int i) { ch.blockcity.innen.Tuer t = innen.t.unten != null ? innen.t.unten : innen.t; return a[i] < t.x1 - .02f && a[i + 3] > t.x0 + .02f && a[i + 2] < t.z1 - .02f && a[i + 5] > t.z0 + .02f; }
    boolean hohlesHaus(int nr, float y) { return innen != null && innen.t.nr == nr && y < buildings.get(nr).height - .6f && innen.hohl(y); }
    private boolean imInnenhaus(int cx, int cz, float y) {
        return innen != null && innen.hohl(y) && buildingId[idx(cx, cz)] == innen.t.nr;
    }
    /** Wände und Möbel des aktiven Raums schieben eine Figur zurück. Fahrzeuge passen nicht durch die Tür. */
    private boolean innenStoss(Vector3 pos, float radius) {
        float[] k = innen.koerper.items;
        boolean hit = false;
        for (int i = 0; i < innen.koerper.size; i += 6) {
            if (pos.y >= k[i + 4] - 0.3f || pos.y + 1.7f <= k[i + 1]) continue;
            hit |= boxPush(pos, radius, k[i], k[i + 2], k[i + 3], k[i + 5]);
        }
        if (innen.treppe != null) {
            float[] g = innen.treppe.gelaender.items;
            for (int i = 0; i < innen.treppe.gelaender.size; i += 6) {
                if (pos.y >= g[i + 4] - 0.3f || pos.y + 1.7f <= g[i + 1]) continue;
                hit |= boxPush(pos, radius, g[i], g[i + 2], g[i + 3], g[i + 5]);
            }
        }
        if (innenZu || radius > 0.6f) {
            ch.blockcity.innen.Tuer t = innen.t;
            float b = t.breite / 2, w = ch.blockcity.innen.Tuer.WAND;
            float xa = t.weltX(-b, -w), xb = t.weltX(b, -0.1f), za = t.weltZ(-b, -w), zb = t.weltZ(b, -0.1f);
            if (pos.y < t.basis + t.hoehe) hit |= boxPush(pos, radius, Math.min(xa, xb), Math.min(za, zb), Math.max(xa, xb), Math.max(za, zb));
        }
        return hit;
    }

    private float pnx, pnz;
    boolean boxPush(Vector3 pos, float radius, float minX, float minZ, float maxX, float maxZ) {
        if (pos.x < minX - radius || pos.x > maxX + radius || pos.z < minZ - radius || pos.z > maxZ + radius) return false;
        float qx = MathUtils.clamp(pos.x, minX, maxX), qz = MathUtils.clamp(pos.z, minZ, maxZ);
        float dx = pos.x - qx, dz = pos.z - qz, d2 = dx * dx + dz * dz;
        if (d2 >= radius * radius) return false;
        if (d2 < 1e-6f) {
            float l = pos.x - minX, r = maxX - pos.x, b = pos.z - minZ, f = maxZ - pos.z;
            float m = Math.min(Math.min(l, r), Math.min(b, f));
            if (m == l) { pos.x = minX - radius; pnx -= 1; }
            else if (m == r) { pos.x = maxX + radius; pnx += 1; }
            else if (m == b) { pos.z = minZ - radius; pnz -= 1; }
            else { pos.z = maxZ + radius; pnz += 1; }
        } else {
            float d = (float) Math.sqrt(d2), push = radius - d;
            pos.x += dx / d * push; pos.z += dz / d * push;
            pnx += dx / d; pnz += dz / d;
        }
        return true;
    }

    /** Ist die Zelle für einen Körper auf Höhe y blockiert? (Gebäude höher als y, Wasser zählt nicht als Wand). */
    public boolean isSolid(int cx, int cz, float y) {
        if (fremd != null) return false;
        return fest(cx, cz, gelaende == null || !inside(cx, cz) ? y : y - gelaende.mitte(cx, cz));
    }
    /** Wie isSolid, aber y zählt ab dem Boden der Zelle. */
    private boolean fest(int cx, int cz, float y) {
        if (!inside(cx, cz)) return true;
        int i = idx(cx, cz);
        byte t = tiles[i];
        if (t == BUILDING) return heightAt(cx, cz) > y + 0.3f && !imInnenhaus(cx, cz, y);
        if (t == TREE) return y < 5f;
        return false;
    }

    /** Halbe Dicke eines Baumstamms. */
    public static final float STAMM = .3f;
    /** Position des Spielers. Nur ihn halten auch Laternen, Bänke und andere Kleinteile auf, Passanten gehen daran vorbei. */
    public Vector3 ich;

    /**
     * Schiebt einen Kreis (Spieler, Auto, NPC) aus Gebäuden heraus. Gibt true zurück, wenn es eine Kollision gab.
     * normalOut (optional) erhält die Richtung, in die geschoben wurde.
     */
    public boolean resolveCircle(Vector3 pos, float radius, Vector3 normalOut) {
        return loesen(pos, radius, normalOut, pos == ich, pos.x, pos.z);
    }

    /** Unterkante, an der ein Kopf auf dem Weg nach oben anschlägt, sonst MAX_VALUE. alt und neu sind die Scheitelhöhen. */
    public float decke(float x, float z, float alt, float neu, float r) {
        Keller r1 = zimmer(x, alt, z); if (r1 != null) return r1.y + r1.hoch;
        return fremd != null ? fremd.decke(x, z, alt, neu, r) : koerper().decke(x, z, alt, neu, r);
    }

    private final Vector3 stelle = new Vector3(), einzel = new Vector3();
    /**
     * Löst ein ganzes Fahrzeug aus allem Festen. Ich lege Kreise über die Karosserie, damit weder Nase noch Heck in einer
     * Mauer stecken. (ax,az) ist die Mitte vor dem Schritt. Gibt die nötige Drehung zurück oder NaN ohne Berührung.
     */
    public float resolveWagen(Vector3 pos, float yaw, float laenge, float breite, float ax, float az, boolean leicht, Vector3 normalOut) {
        float r = breite * .5f, halb = Math.max(.05f, laenge * .5f - r), fx = MathUtils.sin(yaw), fz = MathUtils.cos(yaw);
        int n = Math.min(9, 2 + (int) (halb / r * (leicht ? 2 : 1)));
        float dreh = 0, nx = 0, nz = 0;
        boolean hit = false;
        float klein = Math.min(.3f, r * .5f), vorn = laenge * .5f - klein, quer = r - klein;
        for (int i = 0; i < (leicht ? n + 4 : n); i++) { // bei meinem Wagen kommen die vier Ecken dazu
            boolean ecke = i >= n;
            int j = i - n;
            float o = ecke ? j < 2 ? vorn : -vorn : halb * (2f * i / (n - 1) - 1), q = ecke ? (j & 1) == 0 ? quer : -quer : 0;
            float x = pos.x + fx * o + fz * q, z = pos.z + fz * o - fx * q;
            stelle.set(x, pos.y, z);
            if (!loesen(stelle, ecke ? klein : r, einzel, leicht, ax, az)) continue;
            hit = true;
            float dx = stelle.x - x, dz = stelle.z - z;
            pos.x += dx; pos.z += dz;
            nx += einzel.x; nz += einzel.z;
            dreh += (dx * fz - dz * fx) * o / (halb * halb);
        }
        if (!hit) return Float.NaN;
        float l = (float) Math.sqrt(nx * nx + nz * nz);
        if (l > 1e-4f) normalOut.set(nx / l, 0, nz / l); else normalOut.setZero();
        return MathUtils.clamp(dreh, -.06f, .06f);
    }
    void schub(Vector3 pos, float nx, float nz, float weg) { pos.x += nx * weg; pos.z += nz * weg; pnx += nx; pnz += nz; }

    private boolean loesen(Vector3 pos, float radius, Vector3 normalOut, boolean leicht, float ax, float az) {
        if (fremd != null) return fremd.stoss(pos, radius, normalOut);
        Keller r1 = zimmer(pos.x, pos.y, pos.z); if (r1 != null) return r1.stoss(pos, radius, normalOut);
        boolean hit = false;
        float hoch = pos.y - boden(pos.x, pos.z); // Höhe über dem Hang
        float nx = 0, nz = 0;
        pnx = 0; pnz = 0;
        for (int i = 0; i < extraBoxes.size; i += 5) {
            if (hoch >= extraBoxes.items[i + 4] - 0.3f) continue;
            if (boxPush(pos, radius, extraBoxes.items[i], extraBoxes.items[i + 1], extraBoxes.items[i + 2], extraBoxes.items[i + 3])) hit = true;
        }
        if (innen != null && pos.y < innen.oben() && (innen.treppe != null || innen.t.stock == 0 || pos.y > innen.t.basis - 0.7f)) hit |= innenStoss(pos, radius);
        if (haustuer != null && pos.y < haustuer[4]) hit |= boxPush(pos, radius, haustuer[0], haustuer[2], haustuer[3], haustuer[5]);
        if (koerper().stoss(pos, radius, leicht)) hit = true;
        if (gelaender().stoss(this, pos, radius, ax, az)) hit = true;
        int cx0 = cellOf(pos.x - radius), cx1 = cellOf(pos.x + radius);
        int cz0 = cellOf(pos.z - radius), cz1 = cellOf(pos.z + radius);
        for (int cz = cz0; cz <= cz1; cz++) for (int cx = cx0; cx <= cx1; cx++) {
            if (!inside(cx, cz)) { // Rand der Welt
                hit |= boxPush(pos, radius, cx * CELL, cz * CELL, (cx + 1) * CELL, (cz + 1) * CELL);
            } else if (tiles[idx(cx, cz)] == TREE && hoch < 3f) { // Stamm, wo ich ihn zeichne
                float bx = cellCenter(cx) + Mobiliar.baumX(this, cx, cz), bz = cellCenter(cz) + Mobiliar.baumZ(this, cx, cz), c = district[idx(cx, cz)] == D_DESERT ? .45f : STAMM;
                hit |= boxPush(pos, radius, bx - c, bz - c, bx + c, bz + c);
            }
        }
        nx = pnx; nz = pnz;
        if (normalOut != null) {
            float l = (float) Math.sqrt(nx * nx + nz * nz);
            if (l > 0) normalOut.set(nx / l, 0, nz / l); else normalOut.setZero();
        }
        return hit;
    }

    /** Einfacher Raycast gegen Gebäude (für Schüsse/Kamera). Gibt die Distanz bis zum Treffer zurück oder maxDist. */
    public float raycast(Vector3 origin, Vector3 dir, float maxDist) {
        if (innen != null) maxDist = innen.strahl(origin.x, origin.y, origin.z, dir.x, dir.y, dir.z, maxDist, false, innenZu);
        return raycastZellen(origin, dir, maxDist, false);
    }

    /** Sichtstrahl der Kamera: niedrige Möbel im Raum halten sie nicht auf. */
    public float raycastKamera(Vector3 origin, Vector3 dir, float maxDist) {
        if (innen != null) maxDist = innen.strahl(origin.x, origin.y, origin.z, dir.x, dir.y, dir.z, maxDist, true, innenZu);
        return raycastZellen(origin, dir, maxDist, true);
    }

    private float raycastZellen(Vector3 origin, Vector3 dir, float maxDist, boolean kamera) {
        if (fremd != null) return fremd.strahl(origin, dir, maxDist);
        Keller r1 = zimmer(origin.x, origin.y, origin.z); if (r1 != null) return r1.strahl(origin.x, origin.y, origin.z, dir.x, dir.y, dir.z, maxDist);
        float[] ht = haustuer;
        if (ht != null) maxDist = Math.min(maxDist, ch.blockcity.innen.Raum.quader(origin.x, origin.y, origin.z, dir.x, dir.y, dir.z, ht[0], ht[1], ht[2], ht[3], ht[4], ht[5], maxDist));
        // DDA ueber Zellen (statt 0.5-m-Schritten): pro Zelle ein Test mit der tiefsten Strahlhoehe in der Zelle.
        float ox = origin.x, oy = origin.y, oz = origin.z;
        float dx = dir.x, dy = dir.y, dz = dir.z;
        if (oy < 0) return 0f;
        int cx = cellOf(ox), cz = cellOf(oz);
        int sx = dx > 0 ? 1 : -1, sz = dz > 0 ? 1 : -1;
        float tdx = Math.abs(dx) < 1e-6f ? Float.MAX_VALUE : CELL / Math.abs(dx);
        float tdz = Math.abs(dz) < 1e-6f ? Float.MAX_VALUE : CELL / Math.abs(dz);
        float tmx = Math.abs(dx) < 1e-6f ? Float.MAX_VALUE : ((dx > 0 ? (cx + 1) * CELL - ox : ox - cx * CELL)) / Math.abs(dx);
        float tmz = Math.abs(dz) < 1e-6f ? Float.MAX_VALUE : ((dz > 0 ? (cz + 1) * CELL - oz : oz - cz * CELL)) / Math.abs(dz);
        float tIn = 0f;
        int altesHaus = -1;
        Koerper feste = koerper();
        Gelaender gel = gelaender();
        while (tIn < maxDist) {
            if (!inside(cx, cz)) return tIn;
            int zelle = idx(cx, cz);
            maxDist = feste.strahl(zelle, altesHaus, Math.min(oy + dy * tIn, oy + dy * Math.min(Math.min(tmx, tmz), maxDist)), ox, oy, oz, dx, dy, dz, maxDist, kamera);
            if (tiles[zelle] == BRIDGE || tiles[zelle] == ROAD) maxDist = gel.strahl(zelle, ox, oy, oz, dx, dy, dz, maxDist);
            if (maxDist <= tIn) return maxDist;
            altesHaus = buildingId[zelle];
            if (tiles[zelle] == TREE) maxDist = baumStrahl(cx, cz, ox, oy, oz, dx, dy, dz, maxDist, kamera);
            float tOut = Math.min(Math.min(tmx, tmz), maxDist);
            float yIn = oy + dy * tIn, yLow = Math.min(yIn, oy + dy * tOut);
            if (gelaende != null && !gelaende.flach(cx, cz)) {
                float t0 = tIn, a = yIn - boden(ox + dx * tIn, oz + dz * tIn);
                if (a < -.02f) return tIn;
                for (int k = 1; k <= 3; k++) {
                    float t1 = tIn + (tOut - tIn) * k / 3, b = oy + dy * t1 - boden(ox + dx * t1, oz + dz * t1);
                    if (b < 0) return Math.min(maxDist, t0 + (t1 - t0) * Math.max(0, a) / Math.max(1e-4f, a - b));
                    a = b; t0 = t1;
                }
            } else if (yLow < 0) { // Boden: Schnittpunkt mit y=0 oder Zelleneintritt
                if (yIn < 0) return tIn;
                float tg = dy < 0 ? -oy / dy : tOut;
                return Math.max(tIn, Math.min(tg, maxDist));
            }
            tIn = tOut;
            if (tmx < tmz) { cx += sx; tmx += tdx; } else { cz += sz; tmz += tdz; }
        }
        return maxDist;
    }

    /** Kugeln bleiben im Stamm stecken, die Kamera auch in der Krone. */
    private float baumStrahl(int cx, int cz, float ox, float oy, float oz, float dx, float dy, float dz, float best, boolean kamera) {
        float x = cellCenter(cx) + Mobiliar.baumX(this, cx, cz), z = cellCenter(cz) + Mobiliar.baumZ(this, cx, cz), y = boden(x, z);
        byte d = district[idx(cx, cz)];
        boolean schlank = d == D_DESERT || d == D_RESORT || d == D_BEACH; // Kaktus und Palme
        float c = d == D_DESERT ? .45f : STAMM;
        if (!kamera) return ch.blockcity.innen.Raum.quader(ox, oy, oz, dx, dy, dz, x - c, y, z - c, x + c, y + (schlank ? 3.6f : 3f), z + c, best);
        return schlank ? best : ch.blockcity.innen.Raum.quader(ox, oy, oz, dx, dy, dz, x - 1.7f, y + 2.2f, z - 1.7f, x + 1.7f, y + 6.8f, z + 1.7f, best);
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
        if (roads != null && roads.randomPointOnRoad(out, rnd)) { out.y = boden(out.x, out.z); return true; }
        for (int i = 0; i < 200; i++) {
            int cx = rnd.nextInt(SIZE), cz = rnd.nextInt(SIZE);
            if (roadTile(tile(cx, cz))) { out.set(cellCenter(cx), 0, cellCenter(cz)); return true; }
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
            if (t == SIDEWALK || t == PLAZA || t == PARK) { out.set(x, boden(x, z), z); return true; }
        }
        return false;
    }
}
