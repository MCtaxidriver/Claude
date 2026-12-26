package ch.blockcity.verkehr;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.city.Plaetze;
import ch.blockcity.city.RoadNetwork;
import ch.blockcity.entity.Car;
import ch.blockcity.input.TouchControls;
import ch.blockcity.missions.Places;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.ui.Hud;
import ch.blockcity.vehicles.VehicleFactory;
import ch.blockcity.vehicles.VehicleType;
import ch.blockcity.weltraum.Bau;
import ch.blockcity.world.Lichter;
import ch.blockcity.world.Statist;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.IntArray;

/** Das Busnetz: siebzehn Linien auf den richtigen Strassen, hin und auf der anderen Strassenseite zurück. Die Haltestellen haben Dach, Bank und Schild. */
public final class Bus implements GameSystem, Hud.Overlay {
    /** Je Linie die Halte der Reihe nach. Ohne Namen ist es nur ein Punkt, durch den der Weg führt. */
    private static final Object[][] NETZ = {
            {"HAUPTBAHNHOF", 2404, 2760, "SÜDGASSE", 2380, 2610, "KALIBERGASSE", 2380, 2400, "STADTPARK", 2250, 2200, "ZENTRUM", 2090, 2060, "BANKENPLATZ", 1990, 1950, "AUTOHAUS", 2164, 1840, "KUPFERGASSE", 2440, 1580, "NORDRING", 2116, 1400, "KLINIK NORD", 1830, 1600, "PARKTOR", 1580, 1660},
            {"WESTEND", 1360, 1990, "WESTGASSE", 1530, 1990, "MUSEUM", 1700, 2020, "BANKENPLATZ", 1990, 1950, "ZENTRUM", 2090, 2060, "OSTGASSE", 2310, 2020, "POLIZEI OST", 2520, 2020, "GOLDENE RÖSTI", 2740, 1990, "BAHNHOF OST", 2830, 1850},
            {"VERGNÜGUNGSPARK", 1510, 2460, "OCCASIONEN MEIER", 1740, 2430, "DORFPLATZ", 1950, 2240, "KANTONSSPITAL", 2110, 2190, "IRRGARTEN", 1960, 2690, "SÜDPLATZ", 2030, 2850, "HAUPTBAHNHOF", 2404, 2760, "TIERPARK", 2600, 2470, "INDUSTRIEPARK", 2690, 2290, "POLIZEI OST", 2520, 2020, "OSTHAFEN", 2690, 1760},
            {"ZENTRUM", 2090, 2060, "POLIZEI OST", 2520, 2020, "BAHNHOF OST", 2830, 1850, "WÜSTENSTRASSE", 3384, 1780, "WÜSTENMARKT", 3680, 1720, "STRANDBAR", 3730, 1500, "GEFÄNGNISBLICK", 3240, 1170, "BAHNHOF FLUGHAFEN", 3036, 850, "FLUGHAFEN", 3140, 510},
            {"HAUPTBAHNHOF", 2404, 2760, "SEEGASSE", 2720, 2790, "PALMENHAIN NORD", 2980, 3150, "PALMENHAIN", 3200, 3320, "PALMENHAIN SÜD", 3250, 3570, "EISENAU NORD", 3250, 4620, "EISENAU MARKT", 3510, 4870, "EISENAU SÜD", 3250, 5250, "BAHNHOF EISENAU", 2772, 5610},
            {"BAHNHOF SEEBURG", 4320, 1740, "SEEBURG WEST", 4700, 1720, "SEEPROMENADE", 5060, 1860, "SEEBURG MARKT", 5060, 1510, "SEEBURG NORD", 4920, 1220, "CASINO SEEROSE", 5480, 1290, "SEEBURG OST", 5480, 1720, "LEUCHTTURM", 5890, 1740, "HOCHWIL", 6390, 1630, "HOCHWIL TOWER", 6620, 1330, "TECHNOPARK", 6450, 970},
            {"TECHNOPARK", 6450, 970, "HOCHWIL TOWER", 6620, 1330, "SÜDHAFEN", 6450, 1840, "BAHNHOF HOCHWIL SÜD", 5990, 2740, "SCHNEEHORN TAL", 6500, 3000, "SCHNEEHORN MARKT", 6480, 3630, "SCHNEEHORN SÜD", 6560, 3820, "OSTKÜSTE", 6570, 5140, "OSTDAMM", 6500, 5680, "SONNHALDE", 6170, 6130},
            {"BAHNHOF KURVENTAL", 4604, 6360, "RENNSTRECKE", 5080, 6320, "SONNHALDE", 6170, 6130, "RAKETENPLATZ", 6420, 6670},
            {"SEEBURG MARKT", 5060, 1510, "SEEBURG SÜD", 4840, 1860, "ROTSTOCK", 4600, 2420, "FÄHRE TANNFELS", 4720, 2960, "TANNFELS MARKT", 4740, 3490, "BUCHENWALD", 4910, 3900, "KORNRIED NORD", 4920, 4920, "KORNRIED MARKT", 5060, 5210, "KORNRIED SÜD", 4940, 5820, "BAHNHOF KURVENTAL", 4604, 6360},
            {"TANNFELS MARKT", 4740, 3490, "TANNFELS OST", 5010, 3300, "SEEWEG", 5220, 3110, "FELSENBLICK", 5790, 2930, "BAHNHOF HOCHWIL SÜD", 5990, 2740},
            {"EISENAU SÜD", 3250, 5250, "EISENAU MARKT", 3510, 4870, "EISENAU OST", 4010, 4620, "FÄHRE EISENAU", 4210, 4400, "STADION", 5290, 4410, "KORNRIED OST", 5490, 4900, "KORNRIED MARKT", 5060, 5210, "KIRCHE", 4540, 5020, "HAFENZONE", 4100, 5000},
            {"EISENAU SÜD", 3250, 5250, "EISENAU WEST", 3120, 5130, "WESTDAMM", 2600, 5095, "BAHNHOF WESTFELD", 2124, 5190, "WESTFELD OST", 1660, 5360, "WESTFELD MITTE", 1310, 5270, "FLUGHAFEN WESTFELD", 1180, 5010, "WESTFELD MARKT", 1396, 5450, "WELTAPERO", 610, 5450, "WINDPARK", 420, 4570, "RIESENRAD", 860, 4405, "WESTFELD NORD", 1880, 4405},
            {"BAHNHOF WESTFELD", 2124, 5190, "WESTFELD OST", 1660, 5360, "WESTFELD MARKT", 1396, 5450, "WESTFELD SÜD", 1310, 5640, "GEWERBEGEBIET", 1670, 5640, "BAHNHOF EISENAU", 2772, 5610, null, 2020, 5730, "WEHRAU WEST", 2830, 6420, "WEHRAU", 3560, 6420, "BAHNHOF KURVENTAL", 4604, 6360},
            {"PARKTOR", 1580, 1660, "WALDBRÜCKE", 1100, 1110, "WALDINSEL", 780, 800, "WALDINSEL NORD", 780, 520},
            {"BAHNHOF FLUGHAFEN", 3036, 850, "NORDBRÜCKE", 1810, 330, "WALDRING", 1100, 960, "WESTBRÜCKE", 440, 1760, "KRABBENINSEL", 480, 2360, "FALKENHORST", 470, 2720, "SANDBANK", 350, 3190, "WINDPARK", 420, 4570},
            {"SEEBURG NORD", 4920, 1220, "SÜDHANG", 4690, 1300, "WESTHÜGEL", 4430, 690, "VILLENHÜGEL", 4720, 420, "FEUERWACHE", 5510, 420, "OSTHÜGEL", 5790, 690, "CASINO SEEROSE", 5480, 1290},
            {"KORNRIED SÜD", 4940, 5820, "SÜDDEICH", 4200, 5820, "SÜDDAMM", 3760, 5680, "EISENAU SÜDOST", 3630, 5250, "EISENAU MARKT", 3510, 4870}};
    private static final int RING = 14; private static boolean ringAuf;
    public static final int N = NETZ.length, FARBE = 0x28a050; private static final Color GRUEN = new Color(.16f, .63f, .31f, .94f);
    private final GameWorld w; public final Array<BusLinie> linien = new Array<>(); private final Array<Haus> haeuser = new Array<>(); private TouchControls.TouchButton bAn, bSicht; private final Vector3 v = new Vector3(), v2 = new Vector3(); private String tafel;
    /** Eine Haltestelle in der Welt. Mehrere Linien teilen sie sich. */
    private static final class Haus { String name; final Vector3 pos = new Vector3(); float yaw; final Array<ModelInstance> bild = new Array<>(); boolean fertig; final IntArray linie = new IntArray(), halt = new IntArray(); final Array<Statist> leute = new Array<>(); float leer, steigt; }

    public static Bus get(GameWorld w) { return w.system(Bus.class); }
    public Bus(GameWorld w) { this.w = w; for (int i = 0; i < N; i++) linien.add(new BusLinie(w, i)); }

    /** Nach dem Gelände: Wege suchen, Halte setzen, Fahrpläne rechnen. */
    public void aufstellen() { long t0 = System.nanoTime(); for (BusLinie l : linien) l.legen(); if (System.getenv("BLOCKCITY_SCENARIO") != null) System.out.println("[BUS] gelegt in " + (System.nanoTime() - t0) / 1000000 + " ms, " + haeuser.size + " Haltestellen"); if (System.getenv("BLOCKCITY_SCENARIO") != null) schreiben(); }
    private void schreiben() { for (BusLinie l : linien) System.out.println("[BUS] " + (l.nr + 1) + " Runde " + Math.round(l.runde) + " s, " + l.halte.size + " Halte, " + l.anzahl + " Busse, " + Math.round(l.meter) + " m"); }
    private Haus haus(String name, Vector3 p, float yaw) { for (Haus h : haeuser) if (h.name.equals(name) && h.pos.dst2(p) < 16 * 16 && Math.abs(MathUtils.sin((h.yaw - yaw) / 2)) < .5f) return h; Haus h = new Haus(); h.name = name; h.pos.set(p); h.yaw = yaw; haeuser.add(h); w.city.plaetze.reserviere(flaeche(name, p.x, p.z, yaw)); return h; }
    /** Dach, Schild und Bank. */
    private static Plaetze.Platz flaeche(String name, float x, float z, float yaw) { return Plaetze.platz("Bus " + name, x, z, yaw + MathUtils.PI, .85f, -.1f, 3.3f, 1.3f); }

    /** Steht als Auto in der Welt, damit der Verkehr dahinter wartet und niemand hindurchläuft. Fahren kann ihn nur der Fahrplan. */
    private static final class Wagen extends Car {
        Wagen(GameWorld w) { VehicleFactory.fuellen(this, w, VehicleType.get("bus"), new Color(.16f, .6f, .3f, 1)); display = dienst = true; displayName = "Linienbus"; }
        @Override public void updateIdle(GameWorld world, float dt) { animieren(dt); }
        @Override public void damage(float menge, ch.blockcity.entity.Actor quelle) { }
    }

    /** Eine Linie. */
    public static final class BusLinie extends Linie {
        public final int nr; float meter; private Wagen[] wagen; private ModelInstance[] nummer; private Array<ModelInstance> ziffer; private final Vector3 a = new Vector3(), b = new Vector3();
        BusLinie(GameWorld w, int nr) { super(w); this.nr = nr; tempo = 20; schub = 3.4f; steht = 6; }
        @Override protected String was() { return "Bus"; } @Override protected String nummer() { return "" + (nr + 1); } @Override protected float preisFaktor() { return .3f; } @Override protected String ton() { return "autotuer_pkw"; }
        @Override protected float reichweite() { return 6.5f; } @Override protected boolean still() { return true; }
        @Override protected String spruch(int i) { return new String[]{"BITTE HINTEN DURCHRÜCKEN. HINTEN IST ES AUCH SCHÖN.", "DER CHAUFFEUR SPRICHT NICHT WÄHREND DER FAHRT. DANACH AUCH NICHT.", "ZUM HALTEN DRÜCKEN. NICHT NOCHMALS. ES REICHT.", "HUNDE ZAHLEN HALB. KATZEN LAUFEN."}[i % 4]; }

        // ------------------------------------------------------------ Weg über das Strassennetz
        private void legen() {
            ringAuf = nr == RING; Object[] q = NETZ[nr]; int k = q.length / 3; RoadNetwork r = w.city.roads; IntArray ziel = new IntArray(); for (int i = 0; i < k; i++) ziel.add(knoten(r, zahl(q[i * 3 + 1]), zahl(q[i * 3 + 2]))); for (int i = k - 2; i > 0; i--) ziel.add(ziel.get(i));
            IntArray kante = new IntArray(), weg = new IntArray(); weg.add(ziel.first()); int letzte = -1; for (int i = 1; i <= ziel.size; i++) { int von = weg.peek(), bis = ziel.get(i % ziel.size); if (von == bis) continue; letzte = suche(r, von, bis, letzte, weg, kante); }
            linieZiehen(r, weg, kante);
            for (int i = 0; i < k; i++) { if (q[i * 3] == null) continue; Vector3 zu = anschluss((String) q[i * 3]); if (zu != null) { if (umsteigeort((String) q[i * 3], zu)) continue; } halte((String) q[i * 3], r.nx[ziel.get(i)], r.nz[ziel.get(i)]); }
            anzahl = 1; fahrplan(); anzahl = MathUtils.clamp(Math.round(runde / 110), 2, 6); wagen = new Wagen[anzahl]; Bus bus = get(w); for (int i = 0; i < halte.size; i++) { Halt h = halte.get(i); Haus hs = bus.haus(h.name, h.platz, h.yaw); h.platz.set(hs.pos); h.tief.set(hs.pos); hs.linie.add(nr); hs.halt.add(i); }
        }
        private static float zahl(Object o) { return ((Number) o).floatValue(); }
        private static int knoten(RoadNetwork r, float x, float z) { int b = -1; float bd = 1e18f; for (int i = 0; i < r.nodeCount; i++) { boolean gut = false; for (int k = 0; k < r.degree(i) && !gut; k++) gut = !gesperrt(r, r.edgeAt(i, k)); if (!gut) continue; float d = (r.nx[i] - x) * (r.nx[i] - x) + (r.nz[i] - z) * (r.nz[i] - z); if (d < bd) { bd = d; b = i; } } return b; }
        private static boolean gesperrt(RoadNetwork r, int e) { return !ringAuf && RoadNetwork.ring(e) || e >= r.streckeVon && e < r.streckeBis; }
        /** Kürzester Weg. Wenden auf der Stelle kostet so viel wie eine Runde um den Block. */
        private static int suche(RoadNetwork r, int von, int bis, int letzte, IntArray weg, IntArray kante) {
            // Zustand ist die Kante, über die ich gekommen bin, samt Richtung. So kann ich das Wenden verbieten.
            int n = r.edgeCount * 2; float[] g = new float[n]; int[] kam = new int[n]; java.util.Arrays.fill(g, 1e9f); java.util.Arrays.fill(kam, -2); java.util.PriorityQueue<float[]> p = new java.util.PriorityQueue<>((a, b) -> Float.compare(a[0], b[0]));
            for (int k = 0; k < r.degree(von); k++) { int e = r.edgeAt(von, k); if (gesperrt(r, e)) continue; int s = e * 2 + (r.eFrom[e] == von ? 0 : 1); g[s] = r.eLen[e] + (e == letzte ? 500 : 0); kam[s] = -1; p.add(new float[]{g[s], s}); }
            int ende = -1; while (!p.isEmpty()) { float[] c = p.poll(); int s = (int) c[1], e = s / 2, hier = s % 2 == 0 ? r.eTo[e] : r.eFrom[e]; if (c[0] > g[s]) continue; if (hier == bis) { ende = s; break; } for (int k = 0; k < r.degree(hier); k++) { int f = r.edgeAt(hier, k); if (gesperrt(r, f)) continue; int t = f * 2 + (r.eFrom[f] == hier ? 0 : 1); float d = g[s] + r.eLen[f] + (f == e ? 500 : Fahrweg.dreh(r, s, t)) + 6; if (d < g[t]) { g[t] = d; kam[t] = s; p.add(new float[]{d, t}); } } }
            if (ende < 0) return letzte; IntArray l = new IntArray(); for (int s = ende; s >= 0; s = kam[s]) l.insert(0, s); for (int i = 0; i < l.size; i++) { int s = l.get(i), e = s / 2; kante.add(s); weg.add(s % 2 == 0 ? r.eTo[e] : r.eFrom[e]); } return ende / 2;
        }
        private void linieZiehen(RoadNetwork r, IntArray weg, IntArray kante) { Fahrweg f = Fahrweg.ziehen(r, kante, true, 0, 0); meter = f.meter; st = new Strecke(f.flach(), true); for (int i = 0; i < st.n; i++) st.y[i] = w.groundHeight(st.x[i], st.z[i], w.city.boden(st.x[i], st.z[i]) + 1); st.glatt(3); }
        /** Setzt den Halt in jede Richtung einmal, ein Stück neben der Kreuzung und auf dem Trottoir. */
        private void halte(String name, float x, float z) {
            int n = st.n; boolean drin = false; int best = -1; float bd = 1e9f; IntArray wo = new IntArray(); int start = 0; while (start < n && nah(start, x, z) < 40) start++;
            for (int j = 0; j <= n; j++) { int i = (start + j) % n; float d = nah(i, x, z); if (d < 40 && j < n) { drin = true; if (d < bd) { bd = d; best = i; } } else if (drin) { wo.add(best); drin = false; bd = 1e9f; } }
            Array<Halt> da = new Array<>(); for (int k = 0; k < wo.size; k++) { int i = wo.get(k); float yaw = st.yaw(i * Strecke.SCHRITT); boolean doppelt = false; for (Halt h : da) doppelt |= MathUtils.cos(h.yaw + MathUtils.HALF_PI - yaw) > .3f; if (doppelt) continue;
                Halt h = new Halt(); h.name = name; Bus bus = get(w); Haus alt = null; int bei = -1; for (Haus q : bus.haeuser) if (q.name.equals(name) && Math.abs(MathUtils.sin((q.yaw + MathUtils.HALF_PI - yaw) / 2)) < .5f && nah(i, q.pos.x, q.pos.z) < 75) { float nd = 12; for (int e = -14; e <= 14; e++) { int o = Math.floorMod(i + e, n); float d = nah(o, q.pos.x, q.pos.z), sy = st.yaw(o * Strecke.SCHRITT); if (d < nd && (q.pos.x - st.x[o]) * -MathUtils.cos(sy) + (q.pos.z - st.z[o]) * MathUtils.sin(sy) > 0) { nd = d; bei = o; alt = q; } } }
                if (alt != null) { h.s = bei * Strecke.SCHRITT; h.yaw = alt.yaw; h.platz.set(alt.pos); } else if (!platzSuchen(h, i, name)) continue; bus.haus(name, h.platz, h.yaw); h.tief.set(h.platz); da.add(h); halte.add(h); }
        }
        /** Wo man an diesem Halt umsteigen kann. */
        private Vector3 anschluss(String n) {
            Bahn b = Bahn.get(w); String z = n.equals("HAUPTBAHNHOF") ? "BLOCK CITY HB" : n.equals("BAHNHOF OST") ? "BLOCK CITY OST" : n.startsWith("BAHNHOF ") ? n.substring(8) : null; if (z != null && b.halt(z) != null) return b.halt(z).tief; if (n.startsWith("FÄHRE ")) { Halt h = Schiffe.get(w).halt(n.substring(6)); return h == null ? null : h.platz; }
            if (n.startsWith("FLUGHAFEN")) return ch.blockcity.aircraft.Linienflug.get(w).schalter(n.equals("FLUGHAFEN") ? 0 : 1); String m = n.equals("VERGNÜGUNGSPARK") ? "ZOLLHAUS" : n; for (int i = 0; i < Metro.NAME.length; i++) if (Metro.NAME[i].equals(m)) return new Vector3(Metro.EIN[i][0], 0, Metro.EIN[i][1] + 5); return null;
        }
        /** Setzt den Halt in beide Richtungen so nahe wie möglich an Bahnhof, Steg, Metro oder Schalter. */
        private boolean umsteigeort(String name, Vector3 zu) {
            Bus bus = get(w); Array<Halt> da = new Array<>(); Array<float[]> wahl = new Array<>(); for (int i = 0; i < st.n; i++) { if (nah(i, zu.x, zu.z) > 280 || krumm(i)) continue; float yaw = st.yaw(i * Strecke.SCHRITT); for (float q = 3.6f; q < 11; q += 1.2f) { float x = st.x[i] - MathUtils.cos(yaw) * q, z = st.z[i] + MathUtils.sin(yaw) * q; wahl.add(new float[]{(float) Math.hypot(x - zu.x, z - zu.z) + q, i, x, z, yaw - MathUtils.HALF_PI}); } } wahl.sort((a, b) -> Float.compare(a[0], b[0]));
            for (int lauf = 0; lauf < 2; lauf++) for (float[] a : wahl) { if (da.size > 1) break; /* zuerst ein Wartehaus teilen, das schon steht */ boolean doppelt = false; for (Halt h : da) doppelt |= MathUtils.cos(h.yaw - a[4]) > .3f; if (doppelt) continue; Haus alt = null; for (Haus h : bus.haeuser) if (h.name.equals(name) && Math.hypot(h.pos.x - a[2], h.pos.z - a[3]) < 9 && Math.abs(MathUtils.sin((h.yaw - a[4]) / 2)) < .5f) alt = h; if (alt == null && lauf == 0) continue; if (alt == null && w.city.plaetze.stoert(flaeche(name, a[2], a[3], a[4]), null) != null) continue; Halt h = new Halt(); h.name = name; h.s = a[1] * Strecke.SCHRITT; h.yaw = a[4]; if (alt != null) h.platz.set(alt.pos); else h.platz.set(a[2], w.groundHeight(a[2], a[3], w.city.boden(a[2], a[3]) + 1), a[3]); bus.haus(name, h.platz, h.yaw); h.tief.set(h.platz); da.add(h); halte.add(h); }
            return da.size > 0;
        }
        /** Geht die Strasse auf und ab, bis das Wartehaus wirklich frei steht. */
        private boolean platzSuchen(Halt h, int i, String name) {
            CityMap m = w.city; int n = st.n; for (int streng = 0; streng < 3; streng++) for (int k = 0; k < 60; k++) for (int s = 1; s >= -1; s -= 2) { if (k == 0 && s < 0) continue; int o = Math.floorMod(i + s * k, n); if (streng == 0 && krumm(o)) continue; float yaw = st.yaw(o * Strecke.SCHRITT) + (streng == 2 ? MathUtils.PI : 0), rx = -MathUtils.cos(yaw), rz = MathUtils.sin(yaw); /* nur im Notfall auf der anderen Seite */ for (float q = streng == 2 ? 6.6f : 3.6f; q < 13; q += .6f) { float x = st.x[o] + rx * q, z = st.z[o] + rz * q; if (m.plaetze.stoert(flaeche(name, x, z, yaw - MathUtils.HALF_PI), null) != null) continue; h.s = o * Strecke.SCHRITT; h.yaw = yaw - MathUtils.HALF_PI; h.platz.set(x, w.groundHeight(x, z, m.boden(x, z) + 1), z); return true; } }
            for (Haus q : get(w).haeuser) if (q.name.equals(name)) return false; // hier ist es zu eng, der Halt auf der anderen Seite genügt
            float yaw = st.yaw(i * Strecke.SCHRITT); h.s = i * Strecke.SCHRITT; h.yaw = yaw - MathUtils.HALF_PI; Places.nearestWalkable(m, st.x[i] - MathUtils.cos(yaw) * 5, st.z[i] + MathUtils.sin(yaw) * 5, h.platz); h.platz.y = w.groundHeight(h.platz.x, h.platz.z, m.boden(h.platz.x, h.platz.z) + 1); if (System.getenv("BLOCKCITY_SCENARIO") != null) System.out.println("[PLATZ] Bus " + (nr + 1) + " " + name + " bei " + Math.round(h.platz.x) + "," + Math.round(h.platz.z) + " findet nichts Freies, dort steht " + m.plaetze.stoert(flaeche(name, h.platz.x, h.platz.z, h.yaw), null)); return true;
        }
        private boolean krumm(int j) { float a = 0; for (int q = -3; q < 3; q++) a = Math.max(a, 6.2f - abstand(j + q)); return a >= .9f; }
        private float nah(int i, float x, float z) { return (float) Math.hypot(st.x[i] - x, st.z[i] - z); }
        private float abstand(int i) { int a = Math.floorMod(i, st.n), b = (a + 1) % st.n; return (float) Math.hypot(st.x[b] - st.x[a], st.z[b] - st.z[a]); }

        // ------------------------------------------------------------ Fahrt
        /** Echtes Tempo auf der Strasse. */
        @Override protected float schnell(int fz) { float s = ort(fz); return super.schnell(fz) * abstand((int) (s / Strecke.SCHRITT)) / Strecke.SCHRITT; }
        private void lage(int fz, Vector3 o) { float s = ort(fz), k = abstand((int) (s / Strecke.SCHRITT)) / Strecke.SCHRITT, l = 4.2f / Math.max(.25f, k); st.punkt(s + l, a); st.punkt(s - l, b); o.set((a.x + b.x) / 2, (a.y + b.y) / 2, (a.z + b.z) / 2); }
        private float richtung() { return MathUtils.atan2(a.x - b.x, a.z - b.z); }
        @Override protected void sitz(int fz, Vector3 o) { lage(fz, o); o.y += .9f; w.player.yaw = richtung(); }
        private float drehung; private boolean neu = true;
        @Override protected void blick(int fz, float dt) {
            var c = w.camera; c.override = true; lage(fz, v); float r = richtung(); if (neu) { drehung = r; neu = false; } drehung = MathUtils.lerpAngle(drehung, r, Math.min(1, dt * 2.6f)); float sn = MathUtils.sin(drehung), cs = MathUtils.cos(drehung), s1 = MathUtils.sin(r), c1 = MathUtils.cos(r);
            if (sicht == 0) { c.overrideFov = 66; c.overridePos.set(v.x - sn * 17, v.y + 7.4f, v.z - cs * 17); c.overrideLook.set(v.x + sn * 14, v.y + 1.2f, v.z + cs * 14); }
            else if (sicht == 1) { c.overrideFov = 74; c.overridePos.set(v.x + s1 * 5.75f, v.y + 2, v.z + c1 * 5.75f); c.overrideLook.set(v.x + s1 * 40, v.y + 1, v.z + c1 * 40); }
            else { c.overrideFov = 62; c.overridePos.set(v.x - cs * 13 + sn * 12, v.y + 4, v.z + sn * 13 + cs * 12); c.overrideLook.set(v.x, v.y + 1.5f, v.z); }
        }
        @Override protected void tick(float dt) {
            if (faehrt < 0) neu = true; Vector3 p = w.player.pos; boolean draussen = w.city.fremd == null && w.city.keller == null && !(nr == RING && w.city.roads.ringFrei); for (int i = 0; i < anzahl; i++) { lage(i, v); float d = (v.x - p.x) * (v.x - p.x) + (v.z - p.z) * (v.z - p.z); Wagen q = wagen[i]; if (!draussen || d > 260 * 260) { if (q != null) { q.removed = true; wagen[i] = null; } continue; } if (q == null) { q = wagen[i] = new Wagen(w); w.vehicles.add(q); } q.pos.set(v); q.yaw = q.turmYaw = richtung(); q.speed = schnell(i); q.health = q.maxHealth; q.removed = false; }
        }
        void malen(RenderContext ctx) {
            for (int i = 0; i < anzahl; i++) { Wagen q = wagen == null ? null : wagen[i]; if (q == null || i == faehrt && sicht == 1 || q.pos.dst2(ctx.cam.position) > 150 * 150 || !ctx.cam.frustum.sphereInFrustum(q.pos, 8)) continue; if (ziffer == null) { Bau t = new Bau(); Lichter l = new Lichter(); String s = "BUS " + (nr + 1); float g = .09f, b0 = s.length() * 4 * g + .3f; t.q(0x101418, 0, 0, 0, b0, .68f, .12f); l.schrift(s, 0, -.22f, 0, g, 0xffd040); ziffer = new Array<>(); ziffer.add(new ModelInstance(t.modell(Bau.matt()))); ziffer.addAll(l.fertig()); } for (int k = -1; k <= 1; k += 2) for (ModelInstance m : ziffer) { m.transform.setToTranslation(q.pos.x + MathUtils.sin(q.yaw) * 5.62f * k, q.pos.y + HOCH, q.pos.z + MathUtils.cos(q.yaw) * 5.62f * k).rotateRad(Vector3.Y, q.yaw); ctx.batch.render(m, ctx.env); } }
        }
        private static final float HOCH = 2.62f;
        /** Der Bus, der gerade an diesem Halt steht. */
        Wagen da(int halt) { if (wagen != null) for (int i = 0; i < anzahl; i++) if (wagen[i] != null && stehtBei(i) == halt) return wagen[i]; return null; }
        void ende() { if (wagen != null) for (Wagen q : wagen) if (q != null) q.removed = true; }
    }

    // ---------------------------------------------------------------- Ablauf
    @Override public void update(GameWorld world, float dt) {
        tafel = null; for (BusLinie l : linien) l.update(world, dt); for (Haus h : haeuser) warten(h, Math.min(dt, .1f)); var p = w.player; if (p.dead || p.verreist || p.vehicle != null || w.city.fremd != null || w.city.keller != null || Netzplan.get(w).bei >= 0) return; for (BusLinie l : linien) if (l.unterwegs() || l.wartend()) return; Haus b = null; float bd = 11 * 11; for (Haus h : haeuser) { float d = h.pos.dst2(p.pos); if (d < bd) { bd = d; b = h; } } if (b == null) return;
        StringBuilder t = new StringBuilder(b.name); for (int i = 0; i < b.linie.size; i++) { BusLinie l = linien.get(b.linie.get(i)); int h = b.halt.get(i); float s = l.naechste(h); t.append("   BUS ").append(l.nr + 1).append(s < 1 ? " JETZT" : " IN " + MathUtils.ceil(s) + " S"); } tafel = t.toString();
    }
    // ---------------------------------------------------------------- Leute am Halt
    private static final String[] REDEN = {"Der Bus kommt gleich. Er weiss es nur noch nicht.", "Ich warte seit Montag. Es ist schön hier.", "Haben Sie Kleingeld? Ich auch nicht.", "Bitte hinten einsteigen. Oder vorne. Einfach einsteigen.", "Mein Enkel sagt, es gibt eine App. Ich habe eine Bank.", "Mit dem Bus sieht man mehr von der Stadt.", "Nach mir. Nein, nach Ihnen. Nein, nach mir.", "Früher kam er pünktlich. Heute auch. Schrecklich.", "Ich fahre bis zur Endstation und wieder zurück. Wegen der Aussicht.", "Der Chauffeur hat heute gute Laune. Er hat gehupt."}; private static final float[][] WO = {{-1, -.5f}, {.5f, -.5f}, {1.7f, .25f}, {4.1f, -.2f}};
    /** Am Halt wartet jemand, redet ein wenig und steigt ein, wenn der Bus da ist. */
    private void warten(Haus h, float dt) {
        float d = h.pos.dst2(w.player.pos); boolean nah = d < 75 * 75 && w.city.fremd == null && w.city.keller == null; if (h.leer > 0) h.leer -= dt; if (!nah) { if (h.leute.size > 0 && d > 90 * 90 || w.city.fremd != null) { for (Statist s : h.leute) s.removed = true; h.leute.clear(); } return; } float y = h.yaw + MathUtils.PI, sn = MathUtils.sin(y), cs = MathUtils.cos(y);
        if (h.leute.size == 0) { if (h.leer > 0 || d < 28 * 28 && h.leer != 0) return; h.leer = .01f; int nr = haeuser.indexOf(h, true); java.util.Random r = new java.util.Random(nr * 71L + (long) w.dayTime); int n = w.dayTime < 5.5f || w.dayTime > 23 ? r.nextInt(2) : 1 + r.nextInt(3), ab = r.nextInt(2); int[] hemd = {0x3a5a8a, 0xb0453a, 0x4a7a5a, 0xc89a40, 0x6a5a8a, 0xd8d0c0, 0x2f8a90}; for (int k = 0; k < n; k++) { int i = (ab + k) % 4; boolean sitzt = i < 2; float[] o = WO[i]; Statist s = new Statist(w, "halt" + nr + "_" + i, hemd[r.nextInt(7)], hemd[r.nextInt(5)], new int[]{0xf0c8a0, 0x8a5a3c, 0xd8a880}[r.nextInt(3)], new int[]{0x2a1c14, 0x9a6a3a, 0x8a8a88, 0xd8b060}[r.nextInt(4)], new int[]{ch.blockcity.entity.HumanLook.CAP, ch.blockcity.entity.HumanLook.SHORT, ch.blockcity.entity.HumanLook.DUTT}[r.nextInt(3)], r.nextInt(4) == 0, r.nextInt(3) == 0, r.nextBoolean(), h.pos.x + cs * o[0] + sn * o[1], h.pos.y + (sitzt ? .12f : 0), h.pos.z - sn * o[0] + cs * o[1], y, sitzt ? Statist.SITZT : Statist.STEHT); s.sagt(REDEN[r.nextInt(REDEN.length)], REDEN[r.nextInt(REDEN.length)]); w.npcs.add(s); h.leute.add(s); } if (n == 0) h.leer = 40; }
        Wagen bus = null; for (int i = 0; i < h.linie.size && bus == null; i++) bus = linien.get(h.linie.get(i)).da(h.halt.get(i)); h.steigt = bus == null ? 0 : h.steigt + dt;
        for (int i = h.leute.size - 1; i >= 0; i--) { Statist s = h.leute.get(i); s.lauf(w, dt); if (h.steigt < .7f + i * .5f) continue; float dx = bus.pos.x - s.pos.x, dz = bus.pos.z - s.pos.z, l = (float) Math.sqrt(dx * dx + dz * dz); if (l < 1.9f || h.steigt > 5) { s.removed = true; h.leute.removeIndex(i); h.leer = 45; continue; } s.art = Statist.REDET; s.sitPose = false; s.pos.y = h.pos.y; s.vel.set(dx / l * 2.6f, 0, dz / l * 2.6f); s.pos.mulAdd(s.vel, dt); s.yaw = s.ruhe = MathUtils.atan2(dx, dz); }
    }
    private void bauen(Haus h) {
        h.fertig = true; Bau b = new Bau(), g = new Bau(); Lichter l = new Lichter(); int gr = FARBE, st = 0x8a929a; // z zeigt zur Strasse
        b.q(st, -2.1f, 1.25f, -.9f, .12f, 2.5f, .12f).q(st, 2.1f, 1.25f, -.9f, .12f, 2.5f, .12f).q(st, -2.1f, 1.25f, .5f, .12f, 2.5f, .12f).q(st, 2.1f, 1.25f, .5f, .12f, 2.5f, .12f).q(gr, 0, 2.6f, -.15f, 4.8f, .16f, 2).q(0xf0f2f0, 0, 2.7f, -.15f, 4.5f, .06f, 1.7f).q(0x8a6440, 0, .5f, -.6f, 3, .1f, .5f).q(st, -1.2f, .25f, -.6f, .1f, .5f, .4f).q(st, 1.2f, .25f, -.6f, .1f, .5f, .4f);
        b.q(st, 3.2f, 1.7f, .6f, .12f, 3.4f, .12f).q(gr, 3.2f, 3.5f, .6f, 1.5f, 1.1f, .16f); l.schrift("BUS", 3.2f, 3.27f, .6f, .1f, 0xffffff); float gn = Math.min(.09f, 4.2f / (h.name.length() * 4)); b.q(0xf4f4f0, 0, 2.95f, .84f, h.name.length() * 4 * gn + .4f, gn * 5 + .22f, .1f); l.schrift(h.name, 0, 2.95f - gn * 2.5f, .84f, gn, 0x103818); g.q(0x9ad0e8, 0, 1.4f, -.9f, 4.1f, 1.7f, .05f).q(0x9ad0e8, -2.1f, 1.4f, -.2f, .05f, 1.7f, 1.3f);
        b.q(0xf4f4f0, -1.75f, 1.55f, -.8f, .62f, .95f, .06f).q(gr, -1.75f, 1.95f, -.76f, .56f, .16f, .04f); for (int i = 0; i < 5; i++) b.q(0x8a929a, -1.75f, 1.78f - i * .13f, -.76f, .46f, .04f, .03f); b.rohr(0x3a4a44, 2.75f, 0, -.7f, .24f, .85f, .27f, 10).rohr(gr, 2.75f, .85f, -.7f, .3f, .95f, .3f, 10); b.q(0x8a6440, 3.55f, .24f, -.75f, .9f, .48f, .5f).q(0x4a3a2a, 3.55f, .47f, -.75f, .78f, .06f, .38f); int[] bl = {0xe04858, 0xf0c040, 0xd870c0, 0xffffff}; for (int i = 0; i < 6; i++) b.q(0x3c8a44, 3.24f + i * .125f, .58f, -.75f + (i % 2) * .12f - .06f, .1f, .2f, .1f).q(bl[(i + h.name.length()) % 4], 3.24f + i * .125f, .72f, -.75f + (i % 2) * .12f - .06f, .13f, .12f, .13f); l.q(0xfff0c8, 0, 2.5f, -.15f, 3.4f, .05f, .16f);
        h.bild.add(new ModelInstance(b.modell(Bau.matt()))); h.bild.addAll(l.fertig()); h.bild.add(new ModelInstance(g.modell(Bau.glas(.3f)))); float hy = h.pos.y; for (ModelInstance m : h.bild) m.transform.setToTranslation(h.pos.x, hy, h.pos.z).rotateRad(Vector3.Y, h.yaw + MathUtils.PI);
    }
    @Override public void render3d(GameWorld world, RenderContext ctx) {
        if (w.city.fremd != null || w.city.keller != null) return; Vector3 c = ctx.cam.position; int neu = 0; for (Haus h : haeuser) { if (h.pos.dst2(c) > 170 * 170 || !ctx.cam.frustum.sphereInFrustum(h.pos, 6)) continue; if (!h.fertig) { if (neu++ > 0) continue; bauen(h); } for (ModelInstance m : h.bild) ctx.batch.render(m, ctx.env); } for (BusLinie l : linien) l.malen(ctx);
    }
    public static void install(GameScreen s) { Bus b = get(s.world); b.linien.first().anmelden(s, "bus"); for (BusLinie l : b.linien) l.knoepfeVon(b.linien.first()); s.hud.overlays.removeValue(b.linien.first(), true); s.hud.overlays.add(b); }
    @Override public void draw(GameWorld world, Hud hud) {
        BusLinie l = linien.first(); for (BusLinie q : linien) if (q.zeigt()) l = q; l.draw(world, hud); if (tafel == null || w.paused || hud.hideHud || ch.blockcity.activities.PhoneHud.istOffen()) return; float s = hud.scale, W = hud.W(), b = hud.textWidth(tafel, .8f) + 20 * s, y = hud.H() * .7f; hud.box(W / 2 - b / 2, y - 14 * s, b, 20 * s, GRUEN.r, GRUEN.g, GRUEN.b, GRUEN.a); hud.drawText(tafel, W / 2, y, .8f, Color.WHITE, 1);
    }
}
