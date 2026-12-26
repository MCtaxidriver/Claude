package ch.blockcity.verkehr;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.activities.Challenges;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.city.RoadNetwork;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.HumanLook;
import ch.blockcity.entity.Player;
import ch.blockcity.input.TouchControls;
import ch.blockcity.minigames.Minigames;
import ch.blockcity.missions.Places;
import ch.blockcity.nav.Navigator;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.ui.Hud;
import ch.blockcity.vehicles.VehicleFactory;
import ch.blockcity.vehicles.VehicleType;
import ch.blockcity.weather.WeatherSystem;
import ch.blockcity.weltraum.Bau;
import ch.blockcity.world.Lichter;
import ch.blockcity.world.Statist;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/**
 * Taxis nach Inseln. Auf jeder Insel fährt genau eine Firma, und nur dort bringt sie mich an jeden Ort. Auf die Nachbarinsel geht es bis zum
 * Taxipunkt an der Brücke, dort übernimmt die nächste Firma. Es kostet Grundtaxe, Weg, Nacht, Regen und Andrang. Ich stelle mich an die Strasse,
 * das Taxi fährt vor, ich steige selber ein, und es fährt den ganzen Weg über die Strassen bis zum Strassenrand beim Ziel.
 */
public final class Taxi implements GameSystem, Hud.Overlay {
    public static final class Firma { public String insel, name, spruch; public int farbe; public float faktor; final Vector3 mitte = new Vector3(); int zellen; public final Array<Punkt> punkte = new Array<>(); }
    public static final class Punkt { public Firma von; public Firma nach; public final Vector3 ort = new Vector3(); float yaw; ModelInstance schild; Array<ModelInstance> licht; ModelInstance[] wagen; Statist fahrer; }
    /** Mitte der Orte in Zellen, danach Firma, Spruch, Farbe und Preis. */
    private static final Object[][] ORTE = {{"BLOCK CITY", 250, 290, "STADTFLITZER", "Ich kenne eine Abkürzung. Sie ist länger.", 0xf0c020, 1f}, {"SEEBURG", 640, 190, "SEESTERN TAXI", "Mit Seeblick kostet es gleich viel. Ausnahmsweise.", 0x3a90d0, 1.35f}, {"HOCHWIL", 828, 170, "CHAUFFEUR HOCHWIL", "Bitte nicht auf das Leder atmen.", 0x202028, 1.7f}, {"SCHNEEHORN", 816, 460, "GEMSENTAXI", "Schneeketten sind dabei. Irgendwo.", 0xc83028, 1.45f}, {"TANNFELS", 596, 434, "WALDKAUZ", "Nachts sehe ich besser. Sagt man.", 0x3a8a4a, 1.15f}, {"EISENAU", 446, 616, "RUESSEL UND SOHN", "Der Sohn fährt. Ich bin der Rüssel.", 0xd07020, .85f}, {"KORNRIED", 640, 650, "LANDTAXI ÄHRE", "Das Huhn fährt mit. Es bezahlt extra.", 0xa8c040, .9f}, {"WESTFELD", 172, 680, "ROLLFELD TAXI", "Bitte anschnallen, wir heben nicht ab.", 0x7a50c0, 1.1f}, {"KURVENTAL", 640, 826, "BOXENSTOPP", "In 3,9 Sekunden auf hundert. Danach Rotlicht.", 0xe02860, 1.25f}, {"WEHRAU", 450, 812, "GAMELLE EXPRESS", "Achtung, steht! Und einsteigen!", 0x6a7a4a, .95f}};
    public static final float GRUND = 14, PRO_100M = 6.5f, BRUECKE = 35; private static final Color GOLD = new Color(1, .85f, .3f, 1), ROT = new Color(1, .5f, .4f, 1);
    private final GameWorld w; public final Array<Firma> firmen = new Array<>(); public final Array<Punkt> punkte = new Array<>(); private short[] insel;
    /** Bestellt: wie lange noch bis es da ist oder wieder fährt, sonst -1. Wohin und was es kostet. */
    public float wartet = -1; private float andrang; private int preis; private Firma firma; private String zielName = ""; private final Vector3 ziel = new Vector3(), wo = new Vector3(), v = new Vector3();
    public static Taxi get(GameWorld w) { return w.system(Taxi.class); }
    public Taxi(GameWorld w) { this.w = w; }

    // ---------------------------------------------------------------- Inseln und Taxipunkte
    public void aufstellen() {
        CityMap m = w.city; int n = CityMap.SIZE; insel = new short[n * n]; java.util.Arrays.fill(insel, (short) -1); int[] stapel = new int[n * n]; Array<Firma> alle = new Array<>(); int nr = 0; short[] stueck = new short[n * n]; java.util.Arrays.fill(stueck, (short) -1); Array<Integer> groesse = new Array<>();
        for (int s = 0; s < n * n; s++) { if (stueck[s] >= 0 || !land(m.tiles[s])) continue; int k = 0, z = 0; stapel[k++] = s; stueck[s] = (short) nr; while (k > 0) { int i = stapel[--k], x = i % n, y = i / n; z++; for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) { int q = x + a, r = y + b; if (q < 0 || r < 0 || q >= n || r >= n) continue; int j = r * n + q; if (stueck[j] < 0 && land(m.tiles[j])) { stueck[j] = (short) nr; stapel[k++] = j; } } } groesse.add(z); nr++; if (nr > 32000) break; }
        this.stueck = stueck;
        // Jeder Ort bekommt die Insel, auf der er steht. Teilen sich zwei Orte eine Insel, gehört jede Zelle zum näheren.
        Array<int[]> orte = new Array<>(); for (Object[] o : ORTE) { Firma f = new Firma(); f.insel = (String) o[0]; f.name = (String) o[3]; f.spruch = (String) o[4]; f.farbe = (Integer) o[5]; f.faktor = (Float) o[6]; int x = (Integer) o[1], y = (Integer) o[2]; f.mitte.set(x * 8, 0, y * 8); firmen.add(f); int best = -1; for (int r = 0; r < 60 && best < 0; r++) for (int a = -r; a <= r && best < 0; a++) for (int b = -r; b <= r; b++) if (Math.max(Math.abs(a), Math.abs(b)) == r) { int j = (y + b) * n + x + a; if (j >= 0 && j < n * n && stueck[j] >= 0 && groesse.get(stueck[j]) > 500) { best = stueck[j]; break; } } orte.add(new int[]{x, y, best}); }
        for (int i = 0; i < n * n; i++) { if (stueck[i] < 0) continue; int x = i % n, y = i / n; float bd = 1e18f; int b = -1; for (int k = 0; k < orte.size; k++) { int[] o = orte.get(k); float d = (o[0] - x) * (o[0] - x) + (o[1] - y) * (o[1] - y); if (o[2] != stueck[i]) d += 4e6f; if (d < bd) { bd = d; b = k; } } insel[i] = (short) b; firmen.get(b).zellen++; }
        // Brücken: von jedem Brückenkopf breitet sich seine Insel aus. Wo zwei zusammentreffen, sind sie Nachbarn.
        int[] quelle = new int[n * n]; java.util.Arrays.fill(quelle, -1); int kopf = 0, ende = 0; for (int i = n + 1; i < n * n - n - 1; i++) if (insel[i] >= 0 && CityMap.roadTile(m.tiles[i])) for (int d : new int[]{1, -1, n, -n}) if (m.tiles[i + d] == CityMap.BRIDGE) { quelle[i] = i; stapel[ende++] = i; break; }
        java.util.HashSet<Integer> paare = new java.util.HashSet<>(); while (kopf < ende) { int i = stapel[kopf++], x = i % n, y = i / n; if (x < 1 || y < 1 || x >= n - 1 || y >= n - 1) continue; for (int d : new int[]{1, -1, n, -n}) { int k = i + d; if (m.tiles[k] != CityMap.BRIDGE) continue; if (quelle[k] < 0) { quelle[k] = quelle[i]; stapel[ende++] = k; } else { int a = insel[quelle[i]], b = insel[quelle[k]]; if (a != b && paare.add(a * 64 + b)) { paare.add(b * 64 + a); punkt(firmen.get(a), firmen.get(b), new int[]{quelle[i] % n, quelle[i] / n}); punkt(firmen.get(b), firmen.get(a), new int[]{quelle[k] % n, quelle[k] / n}); } } } }
        // Grenzen auf dem gleichen Land
        for (int y = 2; y < n - 2; y += 2) for (int x = 2; x < n - 2; x += 2) { int i = y * n + x; if (insel[i] < 0 || !CityMap.roadTile(m.tiles[i])) continue; for (int d : new int[]{1, n}) if (insel[i + d] >= 0 && insel[i + d] != insel[i] && CityMap.roadTile(m.tiles[i + d])) { punkt(firmen.get(insel[i]), firmen.get(insel[i + d]), new int[]{x, y}); punkt(firmen.get(insel[i + d]), firmen.get(insel[i]), new int[]{x, y}); } }
        if (System.getenv("BLOCKCITY_SCENARIO") != null) for (Firma f : firmen) { StringBuilder b = new StringBuilder("[TAXI] " + f.insel + " " + f.zellen + " Zellen:"); for (Punkt p : f.punkte) b.append(" ").append(p.nach.insel).append("@").append(Math.round(p.ort.x)).append(",").append(Math.round(p.ort.z)); System.out.println(b); }
    }
    private static boolean land(byte t) { return t != CityMap.WATER && t != CityMap.BRIDGE; }
    /** Taxipunkt auf der Insel a für alle, die von b kommen, neben der Strasse gleich hinter der Brücke. */
    private void punkt(Firma a, Firma b, int[] zelle) {
        for (Punkt p : a.punkte) if (p.nach == b) return; CityMap m = w.city; Punkt p = new Punkt(); p.von = a; p.nach = b; float zx = zelle[0] * 8 + 4, zz = zelle[1] * 8 + 4, bd = 1e18f; int sx = zelle[0], sz = zelle[1];
        Array<float[]> wahl = new Array<>(); for (int i = -18; i <= 18; i++) for (int j = -18; j <= 18; j++) { int x = sx + i, z = sz + j; if (x < 2 || z < 2 || x >= CityMap.SIZE - 2 || z >= CityMap.SIZE - 2 || insel[z * CityMap.SIZE + x] < 0 || firmen.get(insel[z * CityMap.SIZE + x]) != a) continue; byte t = m.tile(x, z); if (CityMap.roadTile(t) || t == CityMap.WATER || t == CityMap.BUILDING || t == CityMap.BRIDGE) continue; float q = x * 8 + 4, r = z * 8 + 4; if (m.oben(q, r, 99) > m.boden(q, r) + .4f) continue; Places.nearestRoad(m, q, r, v); float zur = v.dst(q, v.y, r), d = (float) Math.hypot(i, j) * 3 + zur * 2 + Math.abs(m.boden(q, r) - m.boden(v.x, v.z)) * 30; if (zur < 5) continue; for (Punkt o : punkte) if (o.ort.dst2(q, o.ort.y, r) < 24 * 24) d += 500; wahl.add(new float[]{d, q, r, MathUtils.atan2(v.x - q, v.z - r)}); }
        wahl.sort((c, d) -> Float.compare(c[0], d[0])); int k = 0; while (k < wahl.size && m.plaetze.stoert(flaeche(a, wahl.get(k)[1], wahl.get(k)[2], wahl.get(k)[3]), null) != null) k++; if (k == wahl.size && k > 0) { k = 0; if (System.getenv("BLOCKCITY_SCENARIO") != null) System.out.println("[PLATZ] Taxipunkt " + a.insel + " nach " + b.insel + " findet nichts Freies"); } if (k < wahl.size) { float[] q = wahl.get(k); bd = q[0]; p.ort.set(q[1], m.boden(q[1], q[2]), q[2]); p.yaw = q[3]; m.plaetze.reserviere(flaeche(a, q[1], q[2], q[3])); }
        if (bd > 1e17f) return; a.punkte.add(p); punkte.add(p); CityMap.PointOfInterest o = new CityMap.PointOfInterest("landmark", "Taxipunkt " + Linie.schoen(a.insel), p.ort.x, p.ort.z); o.pos.y = p.ort.y; m.pois.add(o);
    }
    /** Schild, Bank, Fahrer und das Taxi daneben. */
    private static ch.blockcity.city.Plaetze.Platz flaeche(Firma a, float x, float z, float yaw) { return ch.blockcity.city.Plaetze.platz("Taxipunkt " + a.insel, x, z, yaw, -1.9f, 0, 5.8f, 2.7f); }
    private short[] stueck;
    /** Nummer der Landmasse, auf der das liegt, oder der nächsten. Wer auf der gleichen steht, kommt zu Fuss hin. -1 mitten im Wasser. */
    public int land(float x, float z) { if (stueck == null) return -1; int n = CityMap.SIZE, cx = MathUtils.clamp((int) (x / 8), 0, n - 1), cz = MathUtils.clamp((int) (z / 8), 0, n - 1), i = stueck[cz * n + cx]; for (int r = 1; r < 14 && i < 0; r++) for (int a = -r; a <= r && i < 0; a++) for (int b = -r; b <= r; b++) { int q = cx + a, k = cz + b; if (Math.max(Math.abs(a), Math.abs(b)) == r && q >= 0 && k >= 0 && q < n && k < n && stueck[k * n + q] >= 0) { i = stueck[k * n + q]; break; } } return i; }
    public Firma hier(float x, float z) { if (insel == null) return null; int cx = MathUtils.clamp((int) (x / 8), 0, CityMap.SIZE - 1), cz = MathUtils.clamp((int) (z / 8), 0, CityMap.SIZE - 1); int i = insel[cz * CityMap.SIZE + cx]; if (i < 0) for (int r = 1; r < 14 && i < 0; r++) for (int a = -r; a <= r && i < 0; a++) for (int b = -r; b <= r; b++) { int q = cx + a, k = cz + b; if (q >= 0 && k >= 0 && q < CityMap.SIZE && k < CityMap.SIZE && insel[k * CityMap.SIZE + q] >= 0) { i = insel[k * CityMap.SIZE + q]; break; } } return i < 0 ? null : firmen.get(i); }

    // ---------------------------------------------------------------- Preise und Etappen
    /** Eine Etappe: Firma, wohin, Taxipunkt oder genaues Ziel, Preis. */
    public static final class Etappe { public Firma firma; public String nach; public final Vector3 ziel = new Vector3(); public int preis; }
    public static boolean nacht(GameWorld w) { return w.dayTime >= 22 || w.dayTime < 6; }
    private int preis(Firma f, float weit, boolean ueber) { WeatherSystem ws = WeatherSystem.get(w); float p = GRUND + weit / 100 * PRO_100M * f.faktor + (ueber ? BRUECKE : 0); if (nacht(w)) p *= 1.25f; if (ws != null && ws.state() >= 2) p *= 1.15f; return Math.round(p * (1 + andrang * .2f)); }
    /** Alles, was den Preis hebt, als kurzer Text. */
    public String zuschlaege() { StringBuilder b = new StringBuilder("GRUNDTAXE " + MenuUi.chf(Math.round(GRUND))); WeatherSystem ws = WeatherSystem.get(w); if (nacht(w)) b.append(", NACHT +25 %"); if (ws != null && ws.state() >= 2) b.append(", REGEN +15 %"); if (andrang >= .5f) b.append(", ANDRANG +").append(Math.round(andrang * 20)).append(" %"); return b.toString(); }
    /** Weg von hier bis zum Ziel, Insel für Insel. Leer, wenn keine Strasse hinführt. */
    public Array<Etappe> plan(Vector3 von, Vector3 nach, String name) {
        Array<Etappe> l = new Array<>(); Firma a = hier(von.x, von.z), b = hier(nach.x, nach.z); if (a == null || b == null) return l; java.util.HashMap<Firma, Punkt> kam = new java.util.HashMap<>(); java.util.HashMap<Firma, Float> weit = new java.util.HashMap<>(); java.util.HashMap<Firma, Vector3> ort = new java.util.HashMap<>(); weit.put(a, 0f); ort.put(a, von); java.util.HashSet<Firma> fertig = new java.util.HashSet<>();
        while (true) { Firma f = null; for (var e : weit.entrySet()) if (!fertig.contains(e.getKey()) && (f == null || e.getValue() < weit.get(f))) f = e.getKey(); if (f == null || f == b) break; fertig.add(f); for (Punkt p : f.punkte) for (Punkt q : p.nach.punkte) if (q.nach == f) { float d = weit.get(f) + ort.get(f).dst(q.ort) + 300; if (d < weit.getOrDefault(p.nach, 1e18f)) { weit.put(p.nach, d); kam.put(p.nach, q); ort.put(p.nach, q.ort); } } }
        if (a != b && !kam.containsKey(b)) return l; Array<Punkt> weg = new Array<>(); for (Firma f = b; f != a; f = kam.get(f).nach) weg.insert(0, kam.get(f)); Vector3 s = von; Firma f = a; for (Punkt q : weg) { Etappe e = new Etappe(); e.firma = f; e.nach = "TAXIPUNKT " + q.von.insel; e.ziel.set(q.ort); e.preis = preis(f, s.dst(q.ort), true); l.add(e); s = q.ort; f = q.von; } Etappe e = new Etappe(); e.firma = f; e.nach = name; e.ziel.set(nach); e.preis = preis(f, s.dst(nach), false); l.add(e); return l;
    }
    int preis(Firma f, float weit) { return preis(f, weit, false); }
    /** Preis der nächsten Etappe Richtung v. */
    public int preisBis(Vector3 v) { Array<Etappe> l = plan(w.player.pos, v, ""); return l.size == 0 ? 0 : l.first().preis; }
    // ---------------------------------------------------------------- Bestellen, vorfahren, einsteigen, fahren
    /** Das Auto steht als Kulisse in der Welt. Der Verkehr wartet dahinter, lenken kann es nur die Firma. */
    private static final class Wagen extends Car { Wagen(GameWorld w, Firma f) { VehicleFactory.fuellen(this, w, VehicleType.get("taxi"), new Color((f.farbe >> 16 & 255) / 255f, (f.farbe >> 8 & 255) / 255f, (f.farbe & 255) / 255f, 1)); display = dienst = true; displayName = f.name; } @Override public void updateIdle(GameWorld world, float dt) { animieren(dt); } @Override public void damage(float menge, ch.blockcity.entity.Actor quelle) { } }
    private static final int NICHTS = 0, KOMMT = 1, STEHT = 2, FAEHRT = 3, WEG = 4; private static final float TAKT = 4.2f, GEDULD = 25, KURZ = 300;
    private static final String[] REDEN = {"HIER WAR FRÜHER ALLES FELD. UND DAVOR WASSER.", "DEN GANZEN TAG NUR ROT. ICH NEHME ES PERSÖNLICH.", "MEINE FRAU SAGT, ICH FAHRE ZU LANGSAM. SIE FLIEGT.", "DAS RADIO IST KAPUTT. ICH SINGE ABER GERN.", "SIE HABEN EIN EHRLICHES GESICHT. ANSCHNALLEN BITTE.", "GESTERN HATTE ICH EINE ZIEGE HINTEN. SEHR HÖFLICH.", "WENN SIE HUNGER HABEN: IM HANDSCHUHFACH LIEGT EIN BIBERLI.", "ICH FAHRE SEIT DREISSIG JAHREN. MEISTENS IM KREIS."}; private static final Color DUNKEL = new Color(.08f, .1f, .14f, 1); private int satz;
    private int phase; private Wagen auto; private Fahrweg weg; private float s, zeit, dunkel, drehung; private int sicht; private boolean karte; private TouchControls.TouchButton bRaus, bSicht; private final RoadNetwork.Hit hit = new RoadNetwork.Hit();
    /** Sitze ich gerade im Taxi? */
    public boolean faehrt() { return phase == FAEHRT; }
    /** Warum gerade keines kommt, sonst null. */
    public String grund() {
        Player p = w.player; String g = Minigames.taxiBlock(w); if (g != null) return g; if (phase == KOMMT || phase == STEHT || phase == FAEHRT) return "Dein Taxi ist schon unterwegs."; if (p.vehicle != null) return "Steig zuerst aus."; if (Netzplan.get(w).unterwegs()) return "Du sitzt schon in einem Fahrzeug."; if (p.swimPose || w.city.wasser(p.pos.x, p.pos.z)) return "Schwimmende Taxis gibt es nicht."; if (w.city.fremd != null || w.city.keller != null || w.city.etage != null) return "Hier findet dich kein Taxi."; if (hier(p.pos.x, p.pos.z) == null) return "Hier fährt keine Firma.";
        if (p.pos.y > w.city.boden(p.pos.x, p.pos.z) + 5 || !w.city.roads.nearestEdgePoint(p.pos.x, p.pos.z, 26, hit) || w.city.roads.strecke(hit.edge)) return "Stell dich an die Strasse, dann hält eines."; return null;
    }
    /** Bestellt die Etappe. Gibt den Grund zurück, wenn es nicht geht. */
    public String bestelle(Etappe e) {
        String g = grund(); if (g != null) return g; float weit = Vector3.dst(e.ziel.x, 0, e.ziel.z, w.player.pos.x, 0, w.player.pos.z); if (weit < KURZ && !e.nach.startsWith("TAXIPUNKT")) return "Nur " + Math.round(weit / 10) * 10 + " M? Dafür fährt keiner los."; if (w.money < e.preis) return "Zu wenig Geld.";
        wo.set(hit.x, w.player.pos.y, hit.z); float nah = 1e9f; for (Punkt p : e.firma.punkte) nah = Math.min(nah, p.ort.dst(w.player.pos)); float soll = nah < 22 ? 90 : Math.min(330, 230 + 40 * andrang), best = 1e9f; Fahrweg an = null; for (int i = 0; i < 9 && best > 45; i++) { float a = w.rnd.nextFloat() * MathUtils.PI2; if (!w.city.roads.nearestEdgePoint(wo.x + MathUtils.sin(a) * soll * .75f, wo.z + MathUtils.cos(a) * soll * .75f, 90, hit) || w.city.roads.strecke(hit.edge)) continue; Fahrweg f = Fahrweg.suche(w, v.set(hit.x, 0, hit.z), wo); if (f == null || f.meter < 40) continue; float d = Math.abs(f.meter - soll); if (d < best) { best = d; an = f; } }
        if (an == null || an.meter > 900) return "Hier kommt kein Taxi durch."; if (Fahrweg.suche(w, wo, e.ziel) == null) return "Dorthin fährt kein Taxi."; raeumen(); firma = e.firma; preis = e.preis; zielName = e.nach; ziel.set(e.ziel); weg = an; s = 0; phase = KOMMT; auto = new Wagen(w, firma); stellen(); w.vehicles.add(auto); wartet = rest(); w.toast(firma.name + ": Wir fahren los. Warte am Strassenrand.", 4, GOLD); return null;
    }
    private float rest() { return Math.max(0, (weg.n - 1 - s) / TAKT); }
    private void stellen() { weg.punkt(s, auto.pos); auto.yaw = auto.turmYaw = weg.yaw(s); auto.speed = s >= weg.n - 1.01f ? 0 : weg.schritt(s) * TAKT; auto.health = auto.maxHealth; auto.removed = false; }
    /** Steht einer vor uns? Dann bremsen wir, nach drei Sekunden drängelt sich der Fahrer vorbei. */
    private float bremse(float dt) {
        float sn = MathUtils.sin(auto.yaw), cs = MathUtils.cos(auto.yaw), nah = 99; if (draengt > 0) draengt -= dt; else for (var c : w.vehicles) { if (c == auto || c.removed || c.isAircraft()) continue; float dx = c.pos.x - auto.pos.x, dz = c.pos.z - auto.pos.z, vor = dx * sn + dz * cs; if (vor > 1 && vor < 14 && Math.abs(dx * cs - dz * sn) < 1.7f && Math.abs(c.pos.y - auto.pos.y) < 3) nah = Math.min(nah, vor); }
        float will = nah < 14 ? MathUtils.clamp((nah - 6.5f) / 7, 0, 1) : 1; tempo += MathUtils.clamp(will - tempo, -dt * 3, dt * .9f); if (tempo < .15f) { if ((staut += dt) > 3) { staut = 0; draengt = 3; } } else staut = 0; return tempo;
    }
    private float tempo = 1, staut, draengt;
    private void raeumen() { if (auto != null) auto.removed = true; auto = null; weg = null; wartet = -1; phase = NICHTS; }
    private void wegfahren() { wartet = -1; if (auto == null) { phase = NICHTS; return; } if (phase == KOMMT) { raeumen(); return; } phase = WEG; zeit = 9; Fahrweg f = Fahrweg.suche(w, auto.pos, v.set(firma.mitte)); if (f == null || f.n < 12) { raeumen(); return; } weg = f; s = 0; }
    private void gebuehr(String was) { int b = Math.min(w.money, 10); if (b > 0) w.spendMoney(b, was); }
    public void abbestellen() { if (wartet < 0) return; gebuehr("Taxi abbestellt"); wegfahren(); }
    /** Für andere Apps: nächste Etappe Richtung v. */
    public String nach(Vector3 v, String name) { Array<Etappe> l = plan(w.player.pos, v, name); if (l.size == 0) return "DORTHIN FÄHRT KEIN TAXI"; String s = bestelle(l.first()); if (s == null && l.size > 1) w.toast("Es geht zuerst zum " + Linie.schoen(l.first().nach) + ". Dort steigst du um.", 5, GOLD); return s; }

    @Override public void update(GameWorld world, float dt) {
        andrang = Math.max(0, andrang - dt / 90); if (dunkel > 0) dunkel -= dt * 1.5f; Player p = w.player; belebe(dt); float q = Math.min(dt, .1f);
        switch (phase) {
            case KOMMT -> { if (!bleibt(p)) return; s = Math.min(weg.n - 1, s + TAKT * q * bremse(q)); stellen(); auto.speed *= tempo; wartet = rest(); if (s >= weg.n - 1.02f) { phase = STEHT; zeit = GEDULD; wartet = GEDULD; AudioSystem.play(w, "hupe_limo", .8f); w.toast("Dein Taxi ist da. Es wartet nicht lange.", 4, GOLD); } }
            case STEHT -> { if (!bleibt(p)) return; auto.speed = 0; auto.removed = false; wartet = zeit -= q; if (zeit <= 0) { gebuehr("Leerfahrt Taxi"); w.toast(firma.name + ": Niemand da? Dann halt nicht.", 4, ROT); wegfahren(); return; } if (p.vehicle == null && !MenuUi.isOpen() && auto.pos.dst2(p.pos) < 5.6f * 5.6f) { p.claimAction("EINSTEIGEN"); if (w.controls.actionPressed) { w.controls.actionPressed = false; einsteigen(); } return; } }
            case FAEHRT -> { fahren(q); return; }
            case WEG -> { s = Math.min(weg.n - 1, s + TAKT * q); stellen(); if ((zeit -= q) <= 0 && auto.pos.dst2(p.pos) > 60 * 60 || zeit < -20 || s >= weg.n - 1.02f) raeumen(); }
            default -> { }
        }
        // Am Taxipunkt
        if ((phase == NICHTS || phase == WEG) && p.vehicle == null && !p.dead && !MenuUi.isOpen()) for (Punkt k : punkte) if (k.ort.dst2(p.pos) < 6.5f * 6.5f) { p.claimAction("TAXI"); if (w.controls.actionPressed) { w.controls.actionPressed = false; ch.blockcity.nav.MapScreen.taxi(w); } break; }
    }
    private boolean bleibt(Player p) { if (!p.dead && w.wantedLevel == 0 && w.city.fremd == null && p.pos.dst2(wo) < 160 * 160) return true; w.toast(w.wantedLevel > 0 ? "Das Taxi hat die Polizei gesehen und dreht um." : "Du bist weggelaufen. Das Taxi auch.", 4, ROT); wegfahren(); return false; }
    private void einsteigen() {
        if (w.money < preis) { w.toast("Ohne Geld fährt keiner.", 3, ROT); wegfahren(); return; } Fahrweg f = Fahrweg.suche(w, auto.pos, ziel); if (f == null) { w.toast(firma.name + ": Dorthin? Nein.", 3, ROT); wegfahren(); return; }
        if (!zielName.startsWith("TAXIPUNKT") && f.meter > 200) { float d = 0; int i = f.n - 1; while (i > 0 && d < 35) { d += f.schritt(i - 1); i--; } Fahrweg k = Fahrweg.suche(w, auto.pos, f.punkt(i, new Vector3())); if (k != null && k.meter < f.meter + 60) f = k; } // vor die Tür fährt keiner
        satz = w.rnd.nextInt(REDEN.length); weg = f; s = 0; phase = FAEHRT; zeit = 0; wartet = -1; sicht = 0; karte = false; andrang = Math.min(3, andrang + 1); Challenges.bump(Challenges.TAXI); dunkel = 1; stellen(); drehung = auto.yaw; Player p = w.player; p.verreist = true; p.vel.setZero(); knopf(true); AudioSystem.play(w, "autotuer_pkw", .9f); w.toast(firma.name + ": " + firma.spruch, 5, GOLD);
    }
    private void knopf(boolean an) { GameScreen g = GameScreen.current; if (g == null) return; if (bRaus == null || g.touch.get("taxiAn") != bRaus) { bRaus = g.touch.addButton("taxiAn", "HALT", -.2f, .3f, .08f, TouchControls.FOOT); bSicht = g.touch.addButton("taxiSicht", "SICHT", -.4f, .16f, .075f, TouchControls.FOOT); } bRaus.visible = bSicht.visible = an; g.touch.fahrt = an; }
    private int uhr() { return Math.round(Math.max(Math.min(preis, GRUND), preis * MathUtils.clamp(s / (weg.n - 1), 0, 1))); }
    private void fahren(float dt) {
        Player p = w.player; Netzplan np = Netzplan.get(w); if (p.dead) { aussteigen(false); return; } if (karte) { if (np.karte.laeuft()) return; karte = false; dunkel = 1; } zeit += dt; s = Math.min(weg.n - 1, s + TAKT * dt * bremse(dt)); stellen(); auto.speed *= tempo; p.pos.set(auto.pos.x, auto.pos.y + .4f, auto.pos.z); p.yaw = auto.yaw; p.vel.setZero(); p.onGround = true; var c = w.controls; c.moveX = c.moveY = 0; c.jump = c.fire = false; kamera(dt);
        if (w.wantedLevel > 0) { w.toast("Polizei? Raus hier!", 3, ROT); aussteigen(true); return; } if (bSicht != null && bSicht.getippt || c.camPressed) sicht = (sicht + 1) % 3; if (bRaus != null && bRaus.getippt) { aussteigen(true); return; }
        if (s >= weg.n - 1.02f) { aussteigen(true); return; } if (zeit > 7 && rest() > 11) { p.claimAction("SCHNELLER"); if (c.actionPressed) { c.actionPressed = false; schneller(); } }
    }
    /** Den Rest zeigt die Karte. Die letzten Sekunden fahre ich wieder selber mit. */
    private void schneller() { Netzplan np = Netzplan.get(w); int a = (int) s, b = weg.n; float[] o = new float[(b - a) * 2]; for (int i = a; i < b; i++) { o[(i - a) * 2] = weg.x[i]; o[(i - a) * 2 + 1] = weg.z[i]; } np.karte.neu(); np.karte.stueck(Netzplan.TAXI, firma.farbe == 0x202028 ? 0xf0c020 : firma.farbe, "TAXI", o); s = Math.max(s, weg.n - 1 - 6.5f * TAKT); stellen(); w.player.pos.set(auto.pos.x, auto.pos.y + .4f, auto.pos.z); drehung = auto.yaw; kamera(1); karte = true; np.karte.los(zielName, () -> { }); }
    private void kamera(float dt) {
        var c = w.camera; c.override = true; Vector3 a = auto.pos; float r = auto.yaw; drehung = MathUtils.lerpAngle(drehung, r, Math.min(1, dt * 3)); float sn = MathUtils.sin(drehung), cs = MathUtils.cos(drehung), s1 = MathUtils.sin(r), c1 = MathUtils.cos(r);
        if (sicht == 0) { c.overrideFov = 66; c.overridePos.set(a.x - sn * 9.5f, a.y + 4.2f, a.z - cs * 9.5f); c.overrideLook.set(a.x + sn * 12, a.y + .8f, a.z + cs * 12); } else if (sicht == 1) { c.overrideFov = 74; c.overridePos.set(a.x + s1 * 1.9f, a.y + 1.5f, a.z + c1 * 1.9f); c.overrideLook.set(a.x + s1 * 40, a.y + 1, a.z + c1 * 40); } else { c.overrideFov = 62; c.overridePos.set(a.x - cs * 8 + sn * 7, a.y + 2.4f, a.z + sn * 8 + cs * 7); c.overrideLook.set(a.x, a.y + .9f, a.z); }
    }
    /** Steigt am Strassenrand aus und zahlt, was auf der Uhr steht. */
    private void aussteigen(boolean lebt) {
        Player p = w.player; boolean da = s >= weg.n - 1.02f; int b = Math.min(w.money, da ? preis : uhr()); Netzplan.get(w).karte.abbruch(); karte = false; p.verreist = false; w.camera.override = false; knopf(false); if (!lebt) { raeumen(); return; } float r = auto.yaw, x = auto.pos.x - MathUtils.cos(r) * 4.6f, z = auto.pos.z + MathUtils.sin(r) * 4.6f; Places.nearestWalkable(w.city, x, z, v); if (v.dst(x, v.y, z) > 14) v.set(auto.pos.x - MathUtils.cos(r) * 2.4f, 0, auto.pos.z + MathUtils.sin(r) * 2.4f); p.pos.set(v.x, w.groundHeight(v.x, v.z, w.city.boden(v.x, v.z) + 1), v.z); p.vel.setZero(); p.yaw = w.camera.yaw = r; w.camera.snapTo(w); dunkel = 1; if (b > 0) w.spendMoney(b, firma.name); AudioSystem.play(w, "autotuer_pkw", .9f); phase = STEHT; wegfahren(); if (da) angekommen();
    }
    /** Lässt mich sofort hinaus, zum Beispiel weil ein Auftrag beginnt. */
    void raus() { if (phase == FAEHRT) aussteigen(true); }
    private void angekommen() { Navigator n = Navigator.get(w); if (n == null || !n.hasWp) return; if (zielName.startsWith("TAXIPUNKT")) { Array<Etappe> l = plan(w.player.pos, v.set(n.wpX, 0, n.wpZ), n.wpName); if (l.size > 0) w.toast("Umsteigen: " + l.first().firma.name + ", " + MenuUi.chf(l.first().preis) + ". Tippe hier auf TAXI.", 6, GOLD); } else { float d = Vector3.dst(w.player.pos.x, 0, w.player.pos.z, ziel.x, 0, ziel.z); if (d > 25) w.toast("Weiter fahre ich nicht. Noch " + Math.round(d / 5) * 5 + " Meter zu Fuss.", 5, GOLD); } n.refresh(w); }
    /** Nur für Tests: log, ein stellt mich neben das Taxi, an stellt mich an die nächste Strasse. */
    public String debug(String a) { Player p = w.player; if (a.equals("ein") && auto != null) { v.set(auto.pos.x + 2.5f, auto.pos.y + .5f, auto.pos.z); p.pos.set(v); } if (a.equals("an")) { w.city.roads.nearestEdgePoint(p.pos.x, p.pos.z, 900, hit); Places.nearestWalkable(w.city, hit.x + 8, hit.z + 8, v); p.pos.set(v.x, w.groundHeight(v.x, v.z, w.city.boden(v.x, v.z) + 1), v.z); w.camera.snapTo(w); } return String.format("[TAXI] %s phase %d s %.0f von %d, %.0f m, wartet %.0f, geld %d, bei %.0f/%.0f/%.0f, bis Ziel %.0f m, karte %b", a, phase, s, weg == null ? 0 : weg.n, weg == null ? 0 : weg.meter, wartet, w.money, p.pos.x, p.pos.y, p.pos.z, Vector3.dst(p.pos.x, 0, p.pos.z, ziel.x, 0, ziel.z), Netzplan.get(w).karte.laeuft()); }
    /** Was gerade läuft, für die Leiste im Handy. */
    String jetzt() { return "TAXI NACH " + zielName + ", NOCH " + MathUtils.ceil(rest()) + " S"; }

    // ---------------------------------------------------------------- Bild
    private void belebe(float dt) { for (Punkt p : punkte) { boolean nah = p.ort.dst2(w.player.pos) < 90 * 90 && w.city.fremd == null; if (nah && p.fahrer == null) { float s = MathUtils.sin(p.yaw), c = MathUtils.cos(p.yaw); int i = punkte.indexOf(p, true); p.fahrer = new Statist(w, "taxi" + i, p.von.farbe, 0x20242c, i % 3 == 0 ? 0x8a5a3c : 0xf0c8a0, new int[]{0x2a1c14, 0x9a6a3a, 0x8a8a88}[i % 3], HumanLook.CAP, i % 2 == 0, i % 4 == 1, i % 2 == 1, p.ort.x + c * 2.4f + s, p.ort.y, p.ort.z - s * 2.4f + c, p.yaw, i % 2 == 0 ? Statist.STEHT : Statist.REDET); p.fahrer.sagt(p.von.spruch, "Bis zur Insel nebenan, dann übernimmt der Kollege.", p.von.name + ", einsteigen bitte!"); w.npcs.add(p.fahrer); } else if (!nah && p.fahrer != null) { p.fahrer.removed = true; p.fahrer = null; } if (p.fahrer != null) p.fahrer.lauf(w, dt); } }
    private void bauen(Punkt p) {
        Bau b = new Bau(); Lichter l = new Lichter(); int f = p.von.farbe; b.q(0x3a3e44, 0, .06f, 0, 7.4f, .12f, 5).q(f, 0, .13f, 2.3f, 7.4f, .04f, .3f).q(0x8a9098, -3, 1.7f, -1.6f, .16f, 3.4f, .16f).q(0x8a9098, 3, 1.7f, -1.6f, .16f, 3.4f, .16f).q(f, 0, 3.15f, .02f, 6.6f, 1.2f, .2f).q(0x2a2e36, 0, 2.5f, -.9f, 6.6f, .12f, 1.8f).q(0x8a6440, 0, .55f, -1.3f, 3.6f, .12f, .7f).q(0x5a6068, -1.4f, .3f, -1.3f, .12f, .5f, .6f).q(0x5a6068, 1.4f, .3f, -1.3f, .12f, .5f, .6f); l.schrift("TAXI", 0, 2.72f, .02f, .12f, f == 0xf0c020 || f == 0xa8c040 ? 0x101010 : 0xffffff);
        p.schild = new ModelInstance(b.modell(Bau.matt())); p.schild.transform.setToTranslation(p.ort).rotateRad(Vector3.Y, p.yaw); p.licht = l.fertig(); for (ModelInstance m : p.licht) m.transform.set(p.schild.transform); VehicleType t = VehicleType.get("taxi"); VehicleFactory.ensureModel(w, t); p.wagen = new ModelInstance[1]; for (int i = 0; i < p.wagen.length; i++) { ModelInstance m = p.wagen[i] = new ModelInstance(w.models.get(t.modelName())); var mat = m.getMaterial("paint"); if (mat != null) mat.set(ColorAttribute.createDiffuse(new Color((f >> 16 & 255) / 255f, (f >> 8 & 255) / 255f, (f & 255) / 255f, 1))); for (String s : new String[]{"smoke0", "smoke1", "smoke2", "flame0", "flame1", "cone", "wheelsFar"}) { var k = m.getNode(s); if (k != null) k.scale.set(.001f, .001f, .001f); } m.calculateTransforms(); float s = MathUtils.sin(p.yaw), c = MathUtils.cos(p.yaw); m.transform.setToTranslation(p.ort.x - c * 6.4f, p.ort.y, p.ort.z + s * 6.4f).rotateRad(Vector3.Y, p.yaw); }
    }
    @Override public void render3d(GameWorld world, RenderContext ctx) { if (w.city.fremd != null || w.city.keller != null) return; Vector3 c = ctx.cam.position; for (Punkt p : punkte) if (p.ort.dst2(c) < 200 * 200 && ctx.cam.frustum.sphereInFrustum(p.ort, 11)) { if (p.schild == null) bauen(p); ctx.batch.render(p.schild, ctx.env); for (ModelInstance m : p.licht) ctx.batch.render(m, ctx.env); for (ModelInstance m : p.wagen) ctx.batch.render(m, ctx.env); } }
    @Override public void draw(GameWorld world, Hud hud) {
        float W = hud.W(), H = hud.H(), q = hud.scale; if (dunkel > 0 && !Netzplan.get(w).karte.laeuft()) hud.box(0, 0, W, H, 0, 0, 0, Math.min(1, dunkel)); if (w.paused || hud.hideHud || ch.blockcity.activities.PhoneHud.istOffen()) return;
        if (phase == KOMMT || phase == STEHT) { int m = Math.round(auto.pos.dst(w.player.pos)); String t = phase == KOMMT ? firma.name + " KOMMT IN " + MathUtils.ceil(wartet) + " S, NOCH " + m + " M" : m < 6 ? "STEIG EIN, NACH " + zielName : "DEIN TAXI WARTET NOCH " + MathUtils.ceil(wartet) + " S, " + m + " M WEG"; float b = hud.textWidth(t, .85f) + 18 * q; hud.box(W / 2 - b / 2, H * .58f - 14 * q, b, 20 * q, .05f, .06f, .08f, .85f); hud.drawText(t, W / 2, H * .58f, .85f, GOLD, 1); return; }
        if (phase != FAEHRT) return; String r = zeit > 2.5f && zeit < 7 ? REDEN[satz % REDEN.length] : zeit > 11 && zeit < 16 ? REDEN[(satz + 3) % REDEN.length] : null; if (r != null) { String t = "CHAUFFEUR: " + r; float tb = hud.textWidth(t, .75f) + 18 * q, ty = H * .025f + 54 * q; hud.box(W / 2 - tb / 2, ty, tb, 19 * q, .95f, .95f, .92f, .94f); hud.drawText(t, W / 2, ty + 9.5f * q + hud.textHeight(.75f) / 2, .75f, DUNKEL, 1); } float b = W * .42f, y = H * .025f; hud.box(W / 2 - b / 2, y, b, 46 * q, .04f, .06f, .1f, .88f); hud.drawText("NACH " + zielName, W / 2, y + 40 * q, hud.textWidth(zielName, .95f) > b * .7f ? .65f : .95f, GOLD, 1); hud.drawText("TAXAMETER " + MenuUi.chf(uhr()), W / 2 - b / 2 + 9 * q, y + 21 * q, .8f, Color.WHITE, 0); hud.drawText("NOCH " + MathUtils.ceil(rest()) + " S", W / 2 + b / 2 - 9 * q, y + 21 * q, .8f, Color.WHITE, 2); hud.box(W / 2 - b / 2, y, b * s / (weg.n - 1), 4 * q, 1, .85f, .3f, 1);
    }
}
