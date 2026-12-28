package ch.blockcity.innen;

import ch.blockcity.city.CityMap;
import ch.blockcity.city.CityMap.Building;
import com.badlogic.gdx.math.MathUtils;
import java.util.Random;

/**
 * Obere Stockwerke. Ein Stock liegt alle drei Meter, passend zu den Fensterreihen der Fassade.
 * Für jeden Stock drehe ich den Grundriss um: Der Eingang ist die Lifttür in der Hausmitte, gegenüber liegt die
 * Fassade mit den Fenstern. So funktionieren Einrichtung, Wegsuche und Kamera gleich wie im Erdgeschoss.
 */
public final class Stockwerke {
    private Stockwerke() { }

    public static final float HOCH = 3f;
    /** Mehr Halte passen nicht auf einen Blick ins Liftmenü. */
    static final int HALTE = 8;
    /** Nummer für das Dach. */
    public static final int DACH = 999;

    /** Rücksprünge der Hochhäuser: {Einzug, y unten, y oben}. Die Fassade benutzt denselben Plan. */
    public static float[][] stufen(Building b) {
        float w = (b.x1 - b.x0) * CityMap.CELL, d = (b.z1 - b.z0) * CityMap.CELL, h = b.height;
        if (b.kind == CityMap.D_DOWNTOWN && h >= 45 && Math.min(w, d) >= 24)
            return new float[][]{{0, 0, raster(h * 0.45f)}, {2.5f, raster(h * 0.45f), raster(h * 0.78f)}, {5f, raster(h * 0.78f), h}};
        if (b.kind == CityMap.D_DOWNTOWN && h >= 27 && Math.min(w, d) >= 24)
            return new float[][]{{0, 0, raster(h * 0.65f)}, {3f, raster(h * 0.65f), h}};
        return new float[][]{{0, 0, h}};
    }
    private static float raster(float v) { return Math.max(3f, Math.round(v / 3f) * 3f); }

    private static float einzug(Building b, float y) {
        float e = 0;
        for (float[] s : stufen(b)) if (y >= s[1] - 0.01f) e = s[0];
        return e;
    }

    /** Oberster Stock über dem Erdgeschoss. 0 = nur Erdgeschoss. */
    public static int anzahl(Tuer t) {
        Building b = t.haus;
        if (t.vorlage != null && (t.vorlage.halle() || t.vorlage == Vorlage.WARTEHALLE || t.vorlage == Vorlage.KAPELLE || t.vorlage == Vorlage.TANKSTELLE || t.vorlage == Vorlage.KONTROLLRAUM)) return 0;
        if (b.kind == CityMap.D_INDUSTRIAL) return 0;
        if (b.name != null && t.ort == null && !b.name.contains("otel") && t.vorlage != Vorlage.VILLA) return 0;
        if ((b.x1 - b.x0) * CityMap.CELL < 8 || (b.z1 - b.z0) * CityMap.CELL < 8) return 0;
        return Math.max(0, MathUtils.floor((b.height - 0.35f - 2.6f) / HOCH + 0.001f));
    }

    /** Ab drei Obergeschossen gibt es einen Lift, darunter eine Treppe. */
    public static boolean lift(Tuer t) { return anzahl(t) > 2; }
    public static boolean dach(Tuer t) {
        Building b = t.haus;
        boolean schraeg = b.kind == CityMap.D_SUBURB || b.kind == CityMap.D_FOREST || ch.blockcity.city.Bauplan.altstadt(b); // unter Ziegeln steht niemand
        return lift(t) && b.height >= 12 && !schraeg;
    }

    /** Halte, die ich im Lift anwählen kann, von unten nach oben ohne Erdgeschoss und Dach. */
    public static int[] halte(Tuer t) {
        int n = anzahl(t);
        if (n <= HALTE) { int[] a = new int[n]; for (int i = 0; i < n; i++) a[i] = i + 1; return a; }
        int[] a = new int[HALTE];
        for (int i = 0; i < HALTE; i++) a[i] = 1 + Math.round(i * (n - 1f) / (HALTE - 1));
        return a;
    }

    private static final Vorlage[] ARBEIT = {Vorlage.GROSSRAUM, Vorlage.BUERO, Vorlage.SITZUNG, Vorlage.SERVER, Vorlage.KANTINE, Vorlage.ARCHIV, Vorlage.STUDIO, Vorlage.FITNESS, Vorlage.LABOR, Vorlage.GROSSRAUM, Vorlage.CHEFBUERO};
    private static final Vorlage[] WOHNEN = {Vorlage.WOHNUNG, Vorlage.LOFT, Vorlage.WG, Vorlage.FAMILIE, Vorlage.ATELIER, Vorlage.WOHNUNG, Vorlage.FAMILIE};
    private static final Vorlage[] GAST = {Vorlage.HOTELZIMMER, Vorlage.SUITE, Vorlage.HOTELZIMMER, Vorlage.WELLNESS, Vorlage.KANTINE, Vorlage.SITZUNG};
    private static final Vorlage[] MEDIZIN = {Vorlage.STATION, Vorlage.OP, Vorlage.LABOR, Vorlage.STATION, Vorlage.BUERO, Vorlage.KANTINE};
    private static final Vorlage[] AMT = {Vorlage.BUERO, Vorlage.ARCHIV, Vorlage.SITZUNG, Vorlage.CHEFBUERO, Vorlage.GROSSRAUM};

    public static Vorlage vorlage(Tuer erd, int stock, long seed) {
        int n = anzahl(erd);
        Building b = erd.haus;
        Random z = new Random(seed * 17 + erd.nr * 6007L);
        z.nextInt();
        float art = z.nextFloat();
        int versatz = z.nextInt(32);
        Vorlage[] liste;
        boolean gast = erd.vorlage == Vorlage.HOTEL || erd.vorlage == Vorlage.LOBBY && b.name != null;
        if (gast) liste = GAST;
        else if (erd.vorlage == Vorlage.SPITAL || erd.vorlage == Vorlage.PRAXIS && n > 2) liste = MEDIZIN;
        else if (erd.vorlage == Vorlage.POLIZEI || erd.vorlage == Vorlage.BANK) liste = AMT;
        else if (b.kind == CityMap.D_DOWNTOWN) liste = art < 0.62f ? ARBEIT : art < 0.75f ? GAST : WOHNEN;
        else {
            if (n == 1 && erd.vorlage.privat()) return Vorlage.SCHLAFZIMMER;
            liste = WOHNEN;
        }
        if (stock == n && n >= 6) return liste == ARBEIT || liste == AMT ? (z.nextBoolean() ? Vorlage.CHEFBUERO : Vorlage.SKYBAR) : liste == MEDIZIN ? Vorlage.LABOR : z.nextInt(3) == 0 ? Vorlage.SKYBAR : Vorlage.PENTHOUSE;
        return liste[(versatz + stock * 3 + stock / liste.length) % liste.length];
    }

    /** Eingang eines Stockwerks. */
    public static Tuer tuer(Tuer erd, int stock, long seed) {
        Tuer t = new Tuer();
        Building b = erd.haus;
        t.nr = erd.nr; t.haus = b; t.ort = null; t.unten = erd; t.stock = stock; t.basis = stock * HOCH;
        Treppenhaus h = Treppenhaus.fuer(erd);
        t.lift = h == null && lift(erd);
        t.vorlage = vorlage(erd, stock, seed);
        float e = einzug(b, t.basis);
        t.x0 = b.x0 * CityMap.CELL + e; t.z0 = b.z0 * CityMap.CELL + e; t.x1 = b.x1 * CityMap.CELL - e; t.z1 = b.z1 * CityMap.CELL - e;
        t.nx = -erd.nx; t.nz = -erd.nz; t.tx = -erd.tx; t.tz = -erd.tz;
        if (h != null) { // Die Wohnungstür geht ins Treppenhaus, auf jedem Stock an derselben Stelle
            t.treppe = h; t.raumTiefe = h.raumTiefe;
            t.x = h.a.x + erd.nx * Tuer.WAND; t.z = h.a.z + erd.nz * Tuer.WAND;
            t.breite = 2 * Treppenhaus.TB; t.hoehe = Treppenhaus.TH; t.blatt = h.blatt; t.rahmen = h.rahmen;
            return t;
        }
        float tief = erd.nx != 0 ? t.x1 - t.x0 : t.z1 - t.z0;
        float d = Math.min(Wohnen.tiefe(t), tief - 2 * Tuer.WAND - 0.4f);
        t.raumTiefe = d;
        float ab = d + 2 * Tuer.WAND;
        // Fassade auf der Eingangsseite, von dort um die Raumtiefe ins Haus hinein
        float fx = erd.nx > 0 ? t.x0 : erd.nx < 0 ? t.x1 : (t.x0 + t.x1) / 2, fz = erd.nz > 0 ? t.z0 : erd.nz < 0 ? t.z1 : (t.z0 + t.z1) / 2;
        t.x = fx + erd.nx * ab; t.z = fz + erd.nz * ab;
        t.breite = t.lift ? 1.8f : 1.2f; t.hoehe = 2.3f;
        t.blatt = t.lift ? 0xa4adb5 : 0x7a5030; t.rahmen = t.lift ? 0x59636c : 0x4a3524;
        return t;
    }

    /** Hier kommt der Lift auf dem Dach an. */
    public static float dachX(Tuer erd) { return (erd.haus.x0 + erd.haus.x1) * CityMap.CELL / 2; }
    public static float dachZ(Tuer erd) { return (erd.haus.z0 + erd.haus.z1) * CityMap.CELL / 2; }

    public static String name(int stock) { return stock == 0 ? "Erdgeschoss" : stock == DACH ? "Dach" : stock + ". Stock"; }
}
