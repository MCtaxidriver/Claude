package ch.blockcity.verkehr;

import ch.blockcity.GameWorld;
import ch.blockcity.activities.Challenges;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.entity.HumanLook;
import ch.blockcity.entity.Player;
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
 * Taxipunkt an der Brücke, dort übernimmt die nächste Firma. Es kostet Grundtaxe, Weg, Nacht, Regen und Andrang, und man wartet, bis es kommt.
 */
public final class Taxi implements GameSystem, Hud.Overlay {
    public static final class Firma { public String insel, name, spruch; public int farbe; public float faktor; final Vector3 mitte = new Vector3(); int zellen; public final Array<Punkt> punkte = new Array<>(); }
    public static final class Punkt { public Firma von; public Firma nach; public final Vector3 ort = new Vector3(); float yaw; ModelInstance schild; Array<ModelInstance> licht; ModelInstance[] wagen; Statist fahrer; }
    /** Mitte der Orte in Zellen, danach Firma, Spruch, Farbe und Preis. */
    private static final Object[][] ORTE = {{"BLOCK CITY", 250, 290, "STADTFLITZER", "Ich kenne eine Abkürzung. Sie ist länger.", 0xf0c020, 1f}, {"SEEBURG", 640, 190, "SEESTERN TAXI", "Mit Seeblick kostet es gleich viel. Ausnahmsweise.", 0x3a90d0, 1.35f}, {"HOCHWIL", 828, 170, "CHAUFFEUR HOCHWIL", "Bitte nicht auf das Leder atmen.", 0x202028, 1.7f}, {"SCHNEEHORN", 816, 460, "GEMSENTAXI", "Schneeketten sind dabei. Irgendwo.", 0xc83028, 1.45f}, {"TANNFELS", 596, 434, "WALDKAUZ", "Nachts sehe ich besser. Sagt man.", 0x3a8a4a, 1.15f}, {"EISENAU", 446, 616, "RUESSEL UND SOHN", "Der Sohn fährt. Ich bin der Rüssel.", 0xd07020, .85f}, {"KORNRIED", 640, 650, "LANDTAXI ÄHRE", "Das Huhn fährt mit. Es bezahlt extra.", 0xa8c040, .9f}, {"WESTFELD", 172, 680, "ROLLFELD TAXI", "Bitte anschnallen, wir heben nicht ab.", 0x7a50c0, 1.1f}, {"KURVENTAL", 640, 826, "BOXENSTOPP", "In 3,9 Sekunden auf hundert. Danach Rotlicht.", 0xe02860, 1.25f}, {"WEHRAU", 450, 812, "GAMELLE EXPRESS", "Achtung, steht! Und einsteigen!", 0x6a7a4a, .95f}};
    public static final float GRUND = 14, PRO_100M = 6.5f, BRUECKE = 35; private static final Color GOLD = new Color(1, .85f, .3f, 1), ROT = new Color(1, .5f, .4f, 1);
    private final GameWorld w; public final Array<Firma> firmen = new Array<>(); public final Array<Punkt> punkte = new Array<>(); private short[] insel;
    /** Bestellt: wie lange noch, wohin, was es kostet. fahrt läuft von 1 bis 0. */
    public float wartet = -1; private float fahrt, fahrtDauer, andrang; private int preis; private Firma firma; private String zielName = ""; private final Vector3 ziel = new Vector3(), wo = new Vector3(), v = new Vector3(); private boolean gesetzt;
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
        for (int i = -14; i <= 14; i++) for (int j = -14; j <= 14; j++) { int x = sx + i, z = sz + j; if (x < 2 || z < 2 || x >= CityMap.SIZE - 2 || z >= CityMap.SIZE - 2 || insel[z * CityMap.SIZE + x] < 0 || firmen.get(insel[z * CityMap.SIZE + x]) != a) continue; byte t = m.tile(x, z); if (CityMap.roadTile(t) || t == CityMap.WATER || t == CityMap.BUILDING || t == CityMap.BRIDGE) continue; float q = x * 8 + 4, r = z * 8 + 4; if (m.oben(q, r, 99) > m.boden(q, r) + .4f) continue; Places.nearestRoad(m, q, r, v); float zur = v.dst(q, v.y, r), d = (float) Math.hypot(i, j) * 3 + zur * 2 + Math.abs(m.boden(q, r) - m.boden(v.x, v.z)) * 30; if (zur < 5) continue; for (Punkt o : punkte) if (o.ort.dst2(q, o.ort.y, r) < 24 * 24) d += 500; if (d < bd) { bd = d; p.ort.set(q, m.boden(q, r), r); p.yaw = MathUtils.atan2(v.x - q, v.z - r); } }
        if (bd > 1e17f) return; a.punkte.add(p); punkte.add(p); CityMap.PointOfInterest o = new CityMap.PointOfInterest("landmark", "Taxipunkt " + Linie.schoen(a.insel), p.ort.x, p.ort.z); o.pos.y = p.ort.y; m.pois.add(o);
    }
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
    /** Warum gerade keines kommt, sonst null. */
    public String grund() { Player p = w.player; String s = Minigames.taxiBlock(w); if (s != null) return s; if (p.vehicle != null) return "Steig zuerst aus."; if (p.swimPose || w.city.wasser(p.pos.x, p.pos.z)) return "Schwimmende Taxis gibt es nicht."; if (w.city.fremd != null || w.city.keller != null || w.city.etage != null) return "Hier findet dich kein Taxi."; if (hier(p.pos.x, p.pos.z) == null) return "Hier fährt keine Firma."; Places.nearestRoad(w.city, p.pos.x, p.pos.z, v); if (v.dst(p.pos.x, v.y, p.pos.z) > 140 || p.pos.y > w.city.boden(p.pos.x, p.pos.z) + 12) return "Zu weit von der Strasse. Geh näher heran."; if (wartet >= 0 || fahrt > 0) return "Dein Taxi ist schon unterwegs."; return null; }
    /** Bestellt die Etappe. Gibt den Grund zurück, wenn es nicht geht. */
    public String bestelle(Etappe e) {
        String s = grund(); if (s != null) return s; if (w.money < e.preis) return "Zu wenig Geld."; firma = e.firma; preis = e.preis; zielName = e.nach; ziel.set(e.ziel); wo.set(w.player.pos); float nah = 1e9f; for (Punkt p : e.firma.punkte) nah = Math.min(nah, p.ort.dst(wo)); wartet = nah < 22 ? 1 : MathUtils.clamp(6 + nah / 110, 7, 24) * (nacht(w) ? 1.4f : 1); w.toast(firma.name + ": Wir sind in " + MathUtils.ceil(wartet) + " Sekunden da. Bleib stehen.", 4, GOLD); return null;
    }
    public void abbestellen() { if (wartet < 0) return; wartet = -1; int b = Math.min(w.money, 10); if (b > 0) w.spendMoney(b, "Taxi abbestellt"); }
    /** Für andere Apps: nächste Etappe Richtung v. */
    public String nach(Vector3 v, String name) { Array<Etappe> l = plan(w.player.pos, v, name); if (l.size == 0) return "DORTHIN FÄHRT KEIN TAXI"; String s = bestelle(l.first()); if (s == null && l.size > 1) w.toast("Es geht zuerst zum " + Linie.schoen(l.first().nach) + ". Dort steigst du um.", 5, GOLD); return s; }

    @Override public void update(GameWorld world, float dt) {
        andrang = Math.max(0, andrang - dt / 90); Player p = w.player; belebe(dt); if (fahrt > 0) { fahrt -= dt / fahrtDauer; w.controls.moveX = w.controls.moveY = 0; p.vel.setZero(); if (!gesetzt && fahrt < .5f) { gesetzt = true; Places.nearestRoad(w.city, ziel.x, ziel.z, v); Places.nearestWalkable(w.city, v.x + (ziel.x - v.x) * .4f, v.z + (ziel.z - v.z) * .4f, v); p.pos.set(v.x, w.groundHeight(v.x, v.z, w.city.boden(v.x, v.z) + 1), v.z); w.camera.snapTo(w); if (!ch.blockcity.netz.Netz.zusammen()) w.zeitVor(ziel.dst(wo) / 1000 * .08f); } if (fahrt <= 0) angekommen(); return; }
        if (wartet >= 0) { if (p.dead || p.vehicle != null || w.wantedLevel > 0 || p.pos.dst2(wo) > 32 * 32) { wartet = -1; w.toast(w.wantedLevel > 0 ? "Das Taxi hat die Polizei gesehen und dreht um." : "Du warst nicht mehr da. Das Taxi ist weg.", 4, ROT); return; } if ((wartet -= dt) < 0) { if (!w.spendMoney(preis, firma.name)) { w.toast("Ohne Geld fährt keiner.", 3, ROT); return; } andrang = Math.min(3, andrang + 1); Challenges.bump(Challenges.TAXI); fahrt = 1; fahrtDauer = MathUtils.clamp(2.6f + ziel.dst(wo) / 900, 2.6f, 6); gesetzt = false; AudioSystem.play(w, "autotuer_pkw", .9f); } return; }
        // Am Taxipunkt
        if (p.vehicle == null && !p.dead && !MenuUi.isOpen()) for (Punkt q : punkte) if (q.ort.dst2(p.pos) < 6.5f * 6.5f) { p.claimAction("TAXI"); if (w.controls.actionPressed) { w.controls.actionPressed = false; ch.blockcity.nav.MapScreen.taxi(w); } break; }
    }
    private void angekommen() { AudioSystem.play(w, "autotuer_pkw", .9f); w.toast(firma.name + ": " + firma.spruch, 5, GOLD); Navigator n = Navigator.get(w); if (n != null && n.hasWp) { Array<Etappe> l = plan(w.player.pos, v.set(n.wpX, 0, n.wpZ), n.wpName); if (l.size > 0 && zielName.startsWith("TAXIPUNKT")) w.toast("Umsteigen: " + l.first().firma.name + ", " + MenuUi.chf(l.first().preis) + ". Tippe hier auf TAXI.", 6, GOLD); n.refresh(w); } }

    // ---------------------------------------------------------------- Bild
    private void belebe(float dt) { for (Punkt p : punkte) { boolean nah = p.ort.dst2(w.player.pos) < 90 * 90 && w.city.fremd == null; if (nah && p.fahrer == null) { float s = MathUtils.sin(p.yaw), c = MathUtils.cos(p.yaw); int i = punkte.indexOf(p, true); p.fahrer = new Statist(w, "taxi" + i, p.von.farbe, 0x20242c, i % 3 == 0 ? 0x8a5a3c : 0xf0c8a0, new int[]{0x2a1c14, 0x9a6a3a, 0x8a8a88}[i % 3], HumanLook.CAP, i % 2 == 0, i % 4 == 1, i % 2 == 1, p.ort.x + c * 2.4f + s, p.ort.y, p.ort.z - s * 2.4f + c, p.yaw, i % 2 == 0 ? Statist.STEHT : Statist.REDET); p.fahrer.sagt(p.von.spruch, "Bis zur Insel nebenan, dann übernimmt der Kollege.", p.von.name + ", einsteigen bitte!"); w.npcs.add(p.fahrer); } else if (!nah && p.fahrer != null) { p.fahrer.removed = true; p.fahrer = null; } if (p.fahrer != null) p.fahrer.lauf(w, dt); } }
    private void bauen(Punkt p) {
        Bau b = new Bau(); Lichter l = new Lichter(); int f = p.von.farbe; b.q(0x3a3e44, 0, .06f, 0, 7.4f, .12f, 5).q(f, 0, .13f, 2.3f, 7.4f, .04f, .3f).q(0x8a9098, -3, 1.7f, -1.6f, .16f, 3.4f, .16f).q(0x8a9098, 3, 1.7f, -1.6f, .16f, 3.4f, .16f).q(f, 0, 3.15f, .02f, 6.6f, 1.2f, .2f).q(0x2a2e36, 0, 2.5f, -.9f, 6.6f, .12f, 1.8f).q(0x8a6440, 0, .55f, -1.3f, 3.6f, .12f, .7f).q(0x5a6068, -1.4f, .3f, -1.3f, .12f, .5f, .6f).q(0x5a6068, 1.4f, .3f, -1.3f, .12f, .5f, .6f); l.schrift("TAXI", 0, 2.72f, .02f, .12f, f == 0xf0c020 || f == 0xa8c040 ? 0x101010 : 0xffffff);
        p.schild = new ModelInstance(b.modell(Bau.matt())); p.schild.transform.setToTranslation(p.ort).rotateRad(Vector3.Y, p.yaw); p.licht = l.fertig(); for (ModelInstance m : p.licht) m.transform.set(p.schild.transform); VehicleType t = VehicleType.get("taxi"); VehicleFactory.ensureModel(w, t); p.wagen = new ModelInstance[1]; for (int i = 0; i < p.wagen.length; i++) { ModelInstance m = p.wagen[i] = new ModelInstance(w.models.get(t.modelName())); var mat = m.getMaterial("paint"); if (mat != null) mat.set(ColorAttribute.createDiffuse(new Color((f >> 16 & 255) / 255f, (f >> 8 & 255) / 255f, (f & 255) / 255f, 1))); for (String s : new String[]{"smoke0", "smoke1", "smoke2", "flame0", "flame1", "cone", "wheelsFar"}) { var k = m.getNode(s); if (k != null) k.scale.set(.001f, .001f, .001f); } m.calculateTransforms(); float s = MathUtils.sin(p.yaw), c = MathUtils.cos(p.yaw); m.transform.setToTranslation(p.ort.x - c * 6.4f, p.ort.y, p.ort.z + s * 6.4f).rotateRad(Vector3.Y, p.yaw); }
    }
    @Override public void render3d(GameWorld world, RenderContext ctx) { if (w.city.fremd != null || w.city.keller != null) return; Vector3 c = ctx.cam.position; for (Punkt p : punkte) if (p.ort.dst2(c) < 200 * 200 && ctx.cam.frustum.sphereInFrustum(p.ort, 11)) { if (p.schild == null) bauen(p); ctx.batch.render(p.schild, ctx.env); for (ModelInstance m : p.licht) ctx.batch.render(m, ctx.env); for (ModelInstance m : p.wagen) ctx.batch.render(m, ctx.env); } }
    @Override public void draw(GameWorld world, Hud hud) {
        float W = hud.W(), H = hud.H(), s = hud.scale; if (fahrt > 0) { float a = MathUtils.clamp(Math.min((1 - fahrt) * 8, fahrt * 8), 0, 1); hud.box(0, 0, W, H, .03f, .04f, .06f, a); if (a > .6f) { float q = 1 - fahrt, x = W * .2f + W * .6f * q; hud.drawText(firma.name, W / 2, H * .66f, 1.6f, GOLD, 1); hud.drawText("NACH " + zielName.toUpperCase(java.util.Locale.ROOT), W / 2, H * .56f, .95f, Color.WHITE, 1); hud.box(W * .2f, H * .44f, W * .6f, 4 * s, .4f, .42f, .48f, 1); for (int i = 0; i < 12; i++) hud.box(W * .2f + W * .6f * i / 12, H * .4f, W * .025f, 3 * s, .8f, .8f, .8f, 1); hud.box(x - 16 * s, H * .45f, 32 * s, 9 * s, (firma.farbe >> 16 & 255) / 255f, (firma.farbe >> 8 & 255) / 255f, (firma.farbe & 255) / 255f, 1); hud.box(x - 8 * s, H * .45f + 9 * s, 17 * s, 7 * s, .6f, .8f, .9f, 1); hud.box(x - 11 * s, H * .45f - 4 * s, 7 * s, 7 * s, .08f, .08f, .08f, 1); hud.box(x + 5 * s, H * .45f - 4 * s, 7 * s, 7 * s, .08f, .08f, .08f, 1); hud.drawText("TAXAMETER " + MenuUi.chf(Math.round(preis * Math.min(1, q * 1.1f))), W / 2, H * .32f, 1.1f, Color.WHITE, 1); } return; }
        if (wartet >= 0 && !w.paused) { String t = firma.name + " KOMMT IN " + MathUtils.ceil(wartet) + " S. BLEIB STEHEN"; float b = hud.textWidth(t, .85f) + 18 * s; hud.box(W / 2 - b / 2, H * .7f - 14 * s, b, 20 * s, .05f, .06f, .08f, .85f); hud.drawText(t, W / 2, H * .7f, .85f, GOLD, 1); }
    }
}
