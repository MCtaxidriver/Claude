package ch.blockcity.story;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.innen.Stockwerke;
import ch.blockcity.innen.Tuer;
import ch.blockcity.innen.Vorlage;
import ch.blockcity.missions.Places;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/** Schauplätze der Story. Ich suche sie aus der Karte heraus, darum passt die Story zu jeder Welt. */
final class Orte {
    final GameWorld w;
    private static final java.util.Set<Vorlage> BUEROS = java.util.EnumSet.of(Vorlage.BUERO, Vorlage.GROSSRAUM, Vorlage.CHEFBUERO, Vorlage.ARCHIV, Vorlage.SITZUNG, Vorlage.STUDIO);
    private boolean istBuero(Tuer t, int stock) { return BUEROS.contains(Stockwerke.vorlage(t, stock, w.city.seed)); }
    /** Stock mit Büros, möglichst auf der gewünschten Höhe. */
    private int stock(Tuer t, float hoch) {
        int[] h = Stockwerke.halte(t);
        int best = h[0]; float bw = 1e9f;
        for (int i = 0; i < h.length - 1; i++) { float wert = Math.abs(i / (h.length - 1f) - hoch) + (istBuero(t, h[i]) ? 0 : 5); if (wert < bw) { bw = wert; best = h[i]; } }
        return best;
    }
    private final Vector3 tmp = new Vector3();
    private final Array<Tuer> besetzt = new Array<>();
    final Tuer basis, werkstatt, trudi, pfand, elektro, museum, polizei, bank, buero, versteck, turm;
    final int bueroStock, turmStock, planStock;
    final Vector3 hafen = new Vector3();

    Orte(GameWorld w) {
        this.w = w;
        float x = w.city.playerSpawn.x, z = w.city.playerSpawn.z;
        polizei = ort("police"); bank = ort("bank");
        basis = haus(x, z, 30, Vorlage.BAR, Vorlage.CAFE, Vorlage.RESTAURANT);
        werkstatt = haus(x, z, 60, Vorlage.WERKSTATT, Vorlage.SCHREINEREI, Vorlage.LAGER);
        trudi = haus(x, z, 120, Vorlage.WOHNUNG, Vorlage.FAMILIE, Vorlage.LOFT);
        pfand = haus(x, z, 90, Vorlage.BROCKENHAUS, Vorlage.BUCHLADEN, Vorlage.MUSIKLADEN);
        elektro = haus(x, z, 80, Vorlage.ELEKTRONIK, Vorlage.SPIELZEUG, Vorlage.MUSIKLADEN);
        museum = haus(x, z, 80, Vorlage.MUSEUM, Vorlage.GALERIE, Vorlage.BIBLIOTHEK);
        versteck = haus(x, z, 80, Vorlage.VERSTECK, Vorlage.LAGER);
        turm = hochhaus(x, z, 60);
        buero = hochhaus(turm.x, turm.z, 20);
        int[] k = Stockwerke.halte(turm);
        bueroStock = stock(buero, 0.7f); planStock = stock(turm, 0.5f); turmStock = k[k.length - 1];
        if (ch.blockcity.debug.TestScenario.env() != null) System.out.println("[STORY] Orte: Bar " + basis.vorlage + ", Werkstatt " + werkstatt.vorlage + ", Trudi " + trudi.vorlage + ", Lüthi " + pfand.vorlage + ", Laden " + elektro.vorlage + ", Museum " + museum.vorlage + ", Versteck " + versteck.vorlage + ", Büro " + buero.vorlage + "/" + Stockwerke.vorlage(buero, bueroStock, w.city.seed) + ", Turm " + turm.vorlage + "/" + Stockwerke.vorlage(turm, planStock, w.city.seed) + "/" + Stockwerke.vorlage(turm, turmStock, w.city.seed) + " " + (int) turm.haus.height + " m"); // [DEBUG]
        CityMap.PointOfInterest s = w.city.nearestPoi("boat_slot", w.city.playerSpawn);
        hafen.set(s != null ? s.pos : w.city.playerSpawn);
    }

    /** Stelle auf einer Strasse, min bis max Meter weg von einem Punkt. */
    Vector3 fahrbahn(float x, float z, float min, float max, long schluessel) {
        Vector3 v = new Vector3();
        java.util.Random r = new java.util.Random(w.city.seed * 31 + schluessel);
        if (!Places.randomRoadAround(w.city, r, x, z, min, max, v)) Places.nearestRoad(w.city, x + min, z, v);
        return Places.nearestRoad(w.city, v.x, v.z, v);
    }
    /** Fahrbares Wasser beim Hafen. */
    Vector3 anleger() {
        Vector3 v = new Vector3(hafen);
        float best = 1e9f;
        for (int j = -30; j <= 30; j++) for (int i = -30; i <= 30; i++) { // nächstes offenes Wasser, egal in welcher Richtung
            float d = i * i + j * j, x = hafen.x + i * CityMap.CELL, z = hafen.z + j * CityMap.CELL;
            if (d < best && wasser(x, z, 14)) { best = d; v.set(x, 0, z); }
        }
        return v;
    }
    private boolean wasser(float x, float z, float r) {
        for (int i = 0; i < 8; i++) if (w.city.tileAt(x + r * MathUtils.cosDeg(i * 45), z + r * MathUtils.sinDeg(i * 45)) != CityMap.WATER) return false;
        return w.city.tileAt(x, z) == CityMap.WATER;
    }
    /** Kette von Punkten auf dem Wasser, je mit freier Fahrt zum nächsten. */
    Array<Vector3> bojen(int n, long schluessel) {
        java.util.Random r = new java.util.Random(schluessel);
        Array<Vector3> a = new Array<>();
        Vector3 p = anleger();
        for (int i = 0; i < n; i++) for (int q = 0; q < 400; q++) {
            float g = r.nextFloat() * MathUtils.PI2, d = Math.max(20, 70 + r.nextFloat() * 90 - q * 0.3f), x = p.x + MathUtils.sin(g) * d, z = p.z + MathUtils.cos(g) * d;
            boolean frei = wasser(x, z, 9);
            for (int k = 1; k < 12 && frei; k++) frei = w.city.tileAt(p.x + (x - p.x) * k / 12f, p.z + (z - p.z) * k / 12f) == CityMap.WATER;
            for (Vector3 b : a) if (Places.dist2d(b, x, z) < 40) frei = false;
            if (!frei) continue;
            a.add(p = new Vector3(x, 0, z)); break;
        }
        return a;
    }
    /** Rennstrecke über Strassen, sie endet beim Ziel. */
    Array<Vector3> strecke(Vector3 von, Vector3 nach, int n, long schluessel) {
        java.util.Random r = new java.util.Random(w.city.seed + schluessel);
        Array<Vector3> a = new Array<>();
        for (int i = 1; i < n; i++) {
            Vector3 v = new Vector3();
            float f = i / (float) n, x = von.x + (nach.x - von.x) * f, z = von.z + (nach.z - von.z) * f;
            if (!Places.randomRoadAround(w.city, r, x, z, 20, 110, v)) Places.nearestRoad(w.city, x, z, v);
            a.add(v);
        }
        a.add(new Vector3(nach));
        return a;
    }
    Array<Vector3> verstreut(Vector3 um, int n, float min, float max, long schluessel) {
        Array<Vector3> a = new Array<>();
        for (int i = 0; i < n; i++) a.add(rand(um.x, um.z, min, max, schluessel * 100 + i));
        return a;
    }

    private Tuer ort(String typ) {
        CityMap.PointOfInterest p = w.city.nearestPoi(typ, w.city.playerSpawn);
        Tuer best = null; float bd = 1e18f;
        for (Tuer t : w.city.tueren.alle) {
            float d = p == null ? 0 : (t.x - p.pos.x) * (t.x - p.pos.x) + (t.z - p.pos.z) * (t.z - p.pos.z);
            if (t.ort != null && t.ort.type.equals(typ) && d < bd) { bd = d; best = t; }
        }
        besetzt.add(best);
        return best;
    }

    /** Nächstes freies Haus mit der ersten Einrichtung, die es in dieser Welt gibt. */
    private Tuer haus(float x, float z, float min, Vorlage... arten) {
        for (Vorlage v : arten) {
            Tuer best = null; float bd = 1e18f;
            for (Tuer t : w.city.tueren.alle) {
                if (t.vorlage != v || t.ort != null || besetzt.contains(t, true) || Places.dist2d(Places.nearestRoad(w.city, t.x, t.z, tmp), t.x, t.z) > 60) continue;
                float d = (t.x - x) * (t.x - x) + (t.z - z) * (t.z - z);
                if (d > min * min && d < bd) { bd = d; best = t; }
            }
            if (best != null) { besetzt.add(best); return best; }
        }
        Tuer t = w.city.tueren.alle.first();
        besetzt.add(t);
        return t;
    }

    private Tuer hochhaus(float x, float z, float min) {
        Tuer best = null; float bw = -1e18f;
        for (Tuer t : w.city.tueren.alle) {
            CityMap.Building b = t.haus;
            if (t.ort != null || b.kind != CityMap.D_DOWNTOWN || besetzt.contains(t, true) || !Stockwerke.dach(t) || b.x1 - b.x0 < 3 || b.z1 - b.z0 < 3) continue;
            float d = Places.dist2d(b(t), x, z);
            float wert = b.height * 8 - d + (t.vorlage == Vorlage.LOBBY ? 300 : 0) + (istBuero(t, stock(t, 0.6f)) ? 300 : 0);
            if (d > min && wert > bw) { bw = wert; best = t; }
        }
        besetzt.add(best);
        return best;
    }
    private Vector3 b(Tuer t) { return tmp.set(t.x, 0, t.z); }

    /** Trottoir vor der Tür. */
    static Vector3 vor(Tuer t) { return new Vector3(t.x - t.nx * 2.4f, 0, t.z - t.nz * 2.4f); }
    /** Strasse in der Nähe der Tür. */
    Vector3 strasse(Tuer t) { return Places.nearestRoad(w.city, t.x, t.z, new Vector3()); }
    /** Fester Punkt am Strassenrand in einer bestimmten Entfernung. Gleicher Schlüssel, gleicher Ort. */
    Vector3 rand(float x, float z, float min, float max, long schluessel) {
        Vector3 v = new Vector3();
        java.util.Random r = new java.util.Random(w.city.seed * 31 + schluessel);
        if (!Places.randomCurbAround(w.city, r, x, z, min, max, v)) Places.nearestRoad(w.city, x + min, z, v);
        return v;
    }
}
