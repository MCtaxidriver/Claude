package ch.blockcity.nav;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.input.TouchControls;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;

/**
 * Vollbild-Kartenansicht: Spiel pausiert, Pinch-Zoom, Ziehen, Wegpunkt setzen (Tippen), Zielliste, Legende.
 * Wird ueber hud.showBigMap geoeffnet/geschlossen (KARTE-Knopf, Pausemenue, Taste M, Zurueck).
 */
public class MapScreen implements Hud.Overlay, TouchControls.MapTouchHandler {
    public static MapScreen instance;

    // Legende: Typ-Index -> Name, Symbol, Farbe, Gruppe (0 Shop, 1 Aktivitaet, 2 Wichtig)
    public static final String[] NAMES = {"Waffenladen", "Autohaus", "Spital", "Polizei", "Kleider", "Bank", "Tankstelle", "Flughafen", "Mein Haus", "Autoverwertung", "Basketball", "Bowling", "Tuning", "Schiessstand", "Luxus-Autohaus", "Töff-Laden", "Bootshändler", "Flugzeughändler", "Wahrzeichen", "Sprungschanze", "Haus zu kaufen", "Geschäft", "Spritzwerk", "Strassenrennen", "Casino", "Zombie-Labor", "Stunt-Rampe", "Essen und Trinken", "Raketenplatz", "Minigolf", "Angelplatz", "U-Boot", "Skirennen", "Coiffeur", "Museum", "Park", "Mietobjekt"};
    public static final String[] LET = {"W", "A", "+", "P", "K", "B", "T", "F", "H", "V", "BA", "BO", "TU", "S", "LA", "TÖ", "BH", "FH", "WZ", "SC", "HK", "G", "SW", "RE", "CA", "ZL", "ST", "ES", "RA", "MG", "AN", "UB", "SK", "CO", "MU", "PA", "MO"};
    public static final float[][] COL = {{1f, .3f, .2f}, {.2f, .6f, 1f}, {.9f, .15f, .3f}, {.15f, .25f, .9f}, {.9f, .3f, .7f}, {.8f, .62f, .1f},
            {.95f, .8f, .1f}, {.1f, .75f, .8f}, {.3f, .72f, .35f}, {.62f, .42f, .22f}, {1f, .5f, .12f}, {.65f, .3f, .9f}, {.95f, .45f, .05f}, {.45f, .5f, .55f},
            {.75f, .35f, 1f}, {.95f, .6f, .2f}, {.2f, .45f, .95f}, {.4f, .85f, .95f}, {.6f, .62f, .66f}, {.95f, .8f, .1f}, {.62f, .64f, .6f}, {.85f, .7f, .15f}, {.55f, .3f, .8f}, {.85f, .2f, .2f}, {.1f, .5f, .28f}, {.3f, .55f, .15f}, {.95f, .5f, .1f}, {.3f, .65f, .25f}, {.25f, .35f, .75f}, {.25f, .75f, .4f}, {.2f, .55f, .85f}, {.1f, .5f, .65f}, {.35f, .65f, .95f}, {.9f, .4f, .55f}, {.55f, .4f, .3f}, {.25f, .65f, .3f}, {.9f, .7f, .2f}};
    static final int[] GRP = {0, 0, 2, 2, 0, 2, 0, 2, 2, 0, 1, 1, 0, 1, 0, 0, 0, 0, 1, 1, 2, 0, 2, 1, 1, 1, 1, 0, 1, 1, 1, 1, 1, 0, 1, 1, 0};
    static final String[] FILTERS = {"ALLE", "SHOPS", "FREIZEIT", "WICHTIG", "HÄUSER", "ÖV"};
    static final String[] GROUP_NAMES = {"SHOPS", "AKTIVITÄTEN", "WICHTIG"};
    static final int NT = NAMES.length;

    public static boolean minor(int t) { return t == 20 || t == 21 || t == 10 || t == 11 || t == 13 || t == 6 || t == 27 || t == 33 || t == 36; }

    public static int typeIdx(String t) {
        switch (t) {
            case "weapon_shop": return 0;
            case "car_shop": return 1;
            case "hospital": return 2;
            case "police": return 3;
            case "clothes_shop": return 4;
            case "bank": return 5;
            case "gas_station": return 6;
            case "airport": return 7;
            case "home": return 8;
            case "garage": return 22;
            case "home_sale": return 20;
            case "property": return 21;
            case "chop_shop": return 9;
            case "basketball": return 10;
            case "bowling": return 11;
            case "tuning_shop": return 12;
            case "range": return 13;
            case "luxury_shop": return 14;
            case "bike_shop": return 15;
            case "boat_shop": return 16;
            case "plane_shop": return 17;
            case "landmark": case "gipfel": return 18;
            case "casino": return 24;
            case "lab": return 25;
            case "ramp": return 19;
            case "stunt": return 26;
            case "food": return 27;
            case "rocket": return 28;
            case "minigolf": return 29;
            case "angeln": return 30;
            case "tauchen": return 31;
            case "ski": return 32;
            case "coiffeur": return 33;
            case "museum": return 34;
            case "park": return 35;
            case "miete": return 36;
            case "race": return 23;
            default: return -1;
        }
    }

    private static final int B_CLOSE = 1, B_ZIN = 2, B_ZOUT = 3, B_ME = 4, B_GOALS = 5, B_DEL = 6, B_LIST = 7, B_TEILEN = 8, B_FOLGE = 9, B_F0 = 10, B_ROUTE = 16, B_OEV = 17, B_TAXI = 18, B_HALT = 19, OEV = 5;

    private final GameScreen gs;
    private final Hud hud;
    private final TouchControls touch;
    private final MapXf xf = new MapXf();
    private static final float[] VERSATZ = {0f, 2.2f, -2.2f, 4.4f, -4.4f, 6.6f, -6.6f};
    private static final String[] ORTE = {"SEEBURG","TANNFELS","EISENAU","KORNRIED","WESTFELD","HOCHWIL","SCHNEEHORN","KURVENTAL","WEHRAU"};
    private static final int[] ORT_X = {637,600,443,645,173,828,836,640,450}, ORT_Z = {135,397,555,594,633,165,500,832,830};
    private float[] gangX, gangZ;
    private final Color gangC = new Color();
    private static final String[] GANG_UP = new String[ch.blockcity.activities.Gangs.MAP_NAMES.length];
    static { for (int i = 0; i < GANG_UP.length; i++) GANG_UP[i] = "REVIER " + ch.blockcity.activities.Gangs.MAP_NAMES[i].toUpperCase(java.util.Locale.ROOT); }

    /** Schwerpunkt jedes Bandenreviers (einmal berechnet). */
    private void gangCenters(GameWorld w) {
        int n = GANG_UP.length;
        gangX = new float[n]; gangZ = new float[n];
        float[] sx = new float[n], sz = new float[n]; int[] cnt = new int[n];
        for (int z = 0; z < CityMap.SIZE; z += 2)
            for (int x = 0; x < CityMap.SIZE; x += 2) {
                byte t = w.city.tile(x, z);
                if (t == CityMap.WATER) continue;
                int g = ch.blockcity.activities.Gangs.gangOfDistrict(w.city.district[CityMap.idx(x, z)]);
                if (g < 0) continue;
                sx[g] += x; sz[g] += z; cnt[g]++;
            }
        for (int g = 0; g < n; g++) {
            if (cnt[g] == 0) { gangX[g] = -1; continue; }
            gangX[g] = CityMap.cellCenter(Math.round(sx[g] / cnt[g])); gangZ[g] = CityMap.cellCenter(Math.round(sz[g] / cnt[g]));
        }
    }
    private final Color tc = new Color();

    public boolean open;
    private boolean pausedByMe;
    public float cx, cz;   // Kartenmitte in Zellen
    private final float[] labR = new float[64 * 4];
    public float zoom;     // Pixel pro Zelle
    private boolean goalsOpen;
    private int filter;
    private CityMap.PointOfInterest sel;
    /** Angetippter Mitspieler und Zeitpunkt des Antippens, für die Markierung mit langem Druck. */
    private ch.blockcity.netz.Mitspieler freund;
    private long druckSeit;
    private boolean gedrueckt;
    private static ch.blockcity.netz.Netz netz() { return ch.blockcity.netz.Netz.zusammen() ? ch.blockcity.netz.Netz.inst : null; }
    /** Langer Druck auf die Karte: alle sehen die Stelle. */
    private void langerDruck() {
        if (gedrueckt || nDown != 1 || moved || gestured || uiConsumed || listActive || goalsOpen || netz() == null || System.currentTimeMillis() - druckSeit < 450) return;
        gedrueckt = true;
        netz().truppe.zeigen(Math.max(0, Math.min(CityMap.WORLD_SIZE, wx(startX))), Math.max(0, Math.min(CityMap.WORLD_SIZE, wz(startY))));
    }
    /** Mitspieler mit Pfeil und Name, ihre Ziele und alles, was jemand zeigt. */
    private void freundeFormen(GameWorld w, ShapeRenderer sh, float s) {
        ch.blockcity.netz.Netz n = netz();
        if (n == null) return;
        for (var m : n.leute) {
            if (!m.hier(w) || m.moebel > 0) continue;
            Color f = m.farbe;
            xf.apply(m.pos.x, m.pos.z);
            float x = xf.x, y = xf.y;
            if (m.hatZiel) {
                xf.apply(m.zielX, m.zielZ);
                float dx = xf.x - x, dy = xf.y - y, l = (float) Math.sqrt(dx * dx + dy * dy), st = 12 * s;
                sh.setColor(f.r, f.g, f.b, .75f);
                for (float d = 12 * s; d < l && d < 4000; d += st) sh.circle(x + dx * d / l, y + dy * d / l, 1.8f * s, 8);
                Navigator.drawPin(sh, xf.x, xf.y, 5.5f * s, f.r, f.g, f.b);
            }
            float fx = (float) Math.sin(m.yaw), fy = -(float) Math.cos(m.yaw), nx = -fy, ny = fx;
            for (int k = 0; k < 2; k++) {
                float r = k == 0 ? 2 * s : 0;
                if (k == 0) sh.setColor(0, 0, 0, .9f); else sh.setColor(f.r, f.g, f.b, 1);
                sh.triangle(x + fx * (15 * s + r), y + fy * (15 * s + r), x + fx * 3 * s + nx * (7 * s + r), y + fy * 3 * s + ny * (7 * s + r), x + fx * 3 * s - nx * (7 * s + r), y + fy * 3 * s - ny * (7 * s + r));
                sh.circle(x, y, 7 * s + r, 18);
            }
        }
        for (var q : n.truppe.zeichen) {
            xf.apply(q.x, q.z);
            Color f = q.wer == null ? Color.WHITE : q.wer.farbe;
            float t = System.nanoTime() / 1e9f % 1.2f / 1.2f;
            sh.setColor(f.r, f.g, f.b, .55f * (1 - t)); sh.circle(xf.x, xf.y, (6 + 26 * t) * s, 26);
            sh.setColor(0, 0, 0, .9f); sh.circle(xf.x, xf.y, 6.5f * s, 16); sh.setColor(f.r, f.g, f.b, 1); sh.circle(xf.x, xf.y, 5 * s, 16);
        }
    }
    private void freundeNamen(GameWorld w, float s) {
        ch.blockcity.netz.Netz n = netz();
        if (n == null) return;
        for (var m : n.leute) if (m.hier(w) && m.moebel == 0) { xf.apply(m.pos.x, m.pos.z); hud.drawText(m.name, xf.x, xf.y + 21 * s + hud.textHeight(.6f), .6f, m.farbe, 1); }
    }
    // Zielliste (gruppiert), wird beim Oeffnen gebaut
    private CityMap.PointOfInterest[] rowPoi = new CityMap.PointOfInterest[0];
    private int[] rowKind = new int[0];   // <0: Kopfzeile (-1 - Gruppe), 0: Ort
    private float[] rowDist = new float[0];
    private int nRows;
    private float listScroll;
    private boolean listActive;
    private final float[] drawnX = new float[256], drawnY = new float[256];
    private final CityMap.PointOfInterest[] drawnP = new CityMap.PointOfInterest[256];
    private int lastNd;

    // Buttons (Layout pro Frame)
    private final float[] bx = new float[32], by = new float[32], bw = new float[32], bh = new float[32];
    private final int[] bid = new int[32];
    private final String[] bl = new String[32];
    private final boolean[] ben = new boolean[32];
    private final int[] bty = new int[32];
    private int nb;

    // Buchstaben-Warteschlange
    private final float[] lqx = new float[256], lqy = new float[256];
    private final int[] lqt = new int[256];
    private int nlq;

    // Touch
    private final float[] px = new float[16], py = new float[16];
    private final boolean[] dn = new boolean[16];
    private int nDown;
    private float startX, startY, pmx, pmy, pd = -1f;
    private boolean moved, gestured, uiConsumed;
    private final StringBuilder sb = new StringBuilder(24);
    private final StringBuilder sb2 = new StringBuilder(48);

    private MapScreen(GameScreen gs) { this.gs = gs; this.hud = gs.hud; this.touch = gs.touch; }

    public static void install(GameScreen gs) {
        instance = new MapScreen(gs);
        gs.hud.overlays.add(instance);
    }

    private float minZoom() { return (hud.H() - 58f * hud.scale) / CityMap.SIZE; }
    private float maxZoom() { return 16f * hud.scale / 1.8f; }

    private void openMap(GameWorld w) {
        if (w.paused || w.player.dead) { hud.showBigMap = false; return; }
        open = true;
        pausedByMe = true; w.paused = true;
        touch.mapHandler = this;
        hud.hideHud = true;
        goalsOpen = false;
        nDown = 0; for (int i = 0; i < dn.length; i++) dn[i] = false;
        uiConsumed = false; pd = -1f;
        rX = -1; cx = w.player.pos.x / CityMap.CELL; cz = w.player.pos.z / CityMap.CELL;
        zoom = Math.max(minZoom(), hud.H() / 100f);
        gs.controls.mapPressed = false;
        if (wunsch != null) { filter = 4; sel = wunsch; cx = wunsch.pos.x / CityMap.CELL; cz = wunsch.pos.z / CityMap.CELL; clampCenter(); wunsch = null; }
    }

    private void closeMap(GameWorld w) {
        open = false;
        hud.showBigMap = false;
        if (pausedByMe) { w.paused = false; pausedByMe = false; }
        if (touch.mapHandler == this) touch.mapHandler = null;
        hud.hideHud = false;
        goalsOpen = false;
    }

    // ---------------- Eingabe ----------------

    private float clampZoom(float z) { return Math.max(minZoom(), Math.min(maxZoom(), z)); }

    private void zoomAround(float mx, float my, float factor) {
        float W = hud.W(), H = hud.H();
        float wx = cx + (mx - W / 2) / zoom, wz = cz - (my - H / 2) / zoom;
        zoom = clampZoom(zoom * factor);
        cx = wx - (mx - W / 2) / zoom; cz = wz + (my - H / 2) / zoom;
        clampCenter();
    }

    private void clampCenter() {
        cx = Math.max(0f, Math.min(CityMap.SIZE, cx));
        cz = Math.max(0f, Math.min(CityMap.SIZE, cz));
    }

    @Override
    public void down(float x, float y, int p) {
        if (p < 0 || p >= 16) return;
        px[p] = x; py[p] = y; dn[p] = true; nDown++;
        if (nDown == 1) {
            druckSeit = System.currentTimeMillis(); gedrueckt = false;
            startX = x; startY = y; moved = false; gestured = false; uiConsumed = false; pd = -1f;
            int id = hitUi(x, y);
            if (id != 0) { uiConsumed = true; onUi(id); }
        } else {
            gestured = true; pd = -1f;
        }
    }

    @Override
    public void drag(float x, float y, int p) {
        if (p < 0 || p >= 16) return;
        if (listActive && dn[p] && nDown == 1) {
            listScroll += y - py[p]; clampList();
            px[p] = x; py[p] = y;
            float dx = x - startX, dy = y - startY;
            if (dx * dx + dy * dy > (10f * hud.scale) * (10f * hud.scale)) moved = true;
            return;
        }
        if (!dn[p] || uiConsumed) { px[p] = x; py[p] = y; return; }
        float ox = px[p], oy = py[p];
        px[p] = x; py[p] = y;
        if (nDown >= 2) {
            int a = -1, b = -1;
            for (int i = 0; i < 16; i++) if (dn[i]) { if (a < 0) a = i; else if (b < 0) b = i; }
            if (b < 0) return;
            float mx = (px[a] + px[b]) / 2, my = (py[a] + py[b]) / 2;
            float dx = px[a] - px[b], dy = py[a] - py[b];
            float d = (float) Math.sqrt(dx * dx + dy * dy);
            if (pd > 10f && d > 10f) {
                zoomAround(mx, my, d / pd);
                cx -= (mx - pmx) / zoom; cz += (my - pmy) / zoom; clampCenter();
            }
            pd = d; pmx = mx; pmy = my;
            return;
        }
        if (gestured) return; // nach dem Zoomen mit zwei Fingern: verbleibender Finger verschiebt nicht ruckartig
        if (!moved) {
            float dx = x - startX, dy = y - startY;
            if (dx * dx + dy * dy > (10f * hud.scale) * (10f * hud.scale)) moved = true; else return;
            ox = startX; oy = startY;
        }
        if (!goalsOpen) { cx -= (x - ox) / zoom; cz += (y - oy) / zoom; clampCenter(); }
    }

    @Override
    public void up(float x, float y, int p) {
        if (p < 0 || p >= 16 || !dn[p]) return;
        if (listActive) { if (!moved) listTap(x, y); listActive = false; }
        else if (nDown == 1 && !moved && !gestured && !uiConsumed && !gedrueckt) mapTap(x, y);
        dn[p] = false; nDown = Math.max(0, nDown - 1);
        pd = -1f;
        if (nDown == 0) uiConsumed = false;
    }

    // Zielliste: Geometrie
    private float lpW(float s) { return Math.min(hud.W() * 0.82f, 340 * s); }
    private float lpH() { return hud.H() * 0.86f; }
    private float rowH(float s) { return 26 * s; }
    private void clampList() {
        float s = hud.scale;
        float max = Math.max(0f, nRows * rowH(s) - (lpH() - 32 * s));
        listScroll = Math.max(0f, Math.min(max, listScroll));
    }
    private boolean inList(float x, float y) {
        float s = hud.scale, pw = lpW(s), ph = lpH(), x0 = (hud.W() - pw) / 2, y0 = (hud.H() - ph) / 2;
        return x >= x0 && x <= x0 + pw && y >= y0 && y <= y0 + ph;
    }
    private void listTap(float x, float y) {
        float s = hud.scale, ph = lpH(), y0 = (hud.H() - ph) / 2, top = y0 + ph - 26 * s;
        if (y > top || y < y0 + 4 * s) return;
        int i = (int) Math.floor((top + listScroll - y) / rowH(s));
        if (i < 0 || i >= nRows || rowKind[i] != 0) return;
        routeTo(rowPoi[i], true);
        goalsOpen = false;
    }

    private void routeTo(CityMap.PointOfInterest poi, boolean center) {
        GameWorld w = gs.world;
        Navigator nav = Navigator.get(w);
        if (poi == null || nav == null) return;
        nav.setWaypoint(poi.pos.x, poi.pos.z, poi.name);
        nav.refresh(w);
        sel = null;
        if (center) {
            cx = poi.pos.x / CityMap.CELL; cz = poi.pos.z / CityMap.CELL;
            zoom = clampZoom(Math.max(zoom, Math.min(maxZoom(), hud.H() / 150f)));
        }
    }

    private int hitUi(float x, float y) {
        for (int i = nb - 1; i >= 0; i--) {
            if (ben[i] && x >= bx[i] && x <= bx[i] + bw[i] && y >= by[i] && y <= by[i] + bh[i]) return bid[i];
        }
        if (goalsOpen) return inList(x, y) ? B_LIST : -1; // Tippen neben das Panel: schliesst es
        if ((sel != null || freund != null || Navigator.get(gs.world) != null && Navigator.get(gs.world).hasWp) && x >= cardX && x <= cardX + cardW && y >= cardY && y <= cardY + cardH) return B_LIST + 100;
        return 0;
    }

    private void onUi(int id) {
        GameWorld w = gs.world;
        Navigator nav = Navigator.get(w);
        if (id == -1) { goalsOpen = false; return; }
        if (id == B_LIST) { listActive = true; moved = false; return; }
        if (id >= B_F0 && id < B_F0 + 6) { filter = id - B_F0; if (filter == OEV && zoom > minZoom() * 1.6f) { zoom = minZoom() * 1.6f; clampCenter(); } if (sel != null && !shown(typeIdx(sel.type))) sel = null; return; }
        switch (id) {
            case B_CLOSE: if (goalsOpen) goalsOpen = false; else closeMap(w); break;
            case B_ZIN: zoomAround(hud.W() / 2, hud.H() / 2, 1.6f); break;
            case B_ZOUT: zoomAround(hud.W() / 2, hud.H() / 2, 1f / 1.6f); break;
            case B_ME: cx = w.player.pos.x / CityMap.CELL; cz = w.player.pos.z / CityMap.CELL; clampCenter(); break;
            case B_GOALS: goalsOpen = !goalsOpen; sel = null; if (goalsOpen) buildGoals(w); break;
            case B_DEL: ch.blockcity.verkehr.Netzplan.get(w).beenden(); if (nav != null) nav.clearTarget(w); break;
            case B_ROUTE: ch.blockcity.verkehr.Netzplan.get(w).beenden(); routeTo(sel, false); closeMap(w); break;
            case B_HALT: ch.blockcity.verkehr.Netzplan.get(w).beenden(); break;
            case B_OEV: { if (!zielDa(nav)) break; if (weg.size == 0) { w.toast("Dorthin fährt nichts. Nimm Auto, Boot oder Heli.", 3.5f); break; } if (ch.blockcity.verkehr.Netzplan.get(w).preis(weg) > w.money) { w.toast("Zu wenig Geld für das Billett", 3); break; } var l = new com.badlogic.gdx.utils.Array<>(weg); String n = zName; setze(nav, w); closeMap(w); ch.blockcity.verkehr.Netzplan.get(w).los(l, n); break; }
            case B_TAXI: { var taxi = ch.blockcity.verkehr.Taxi.get(w); if (taxi.wartet >= 0) { taxi.abbestellen(); break; } if (!zielDa(nav)) break; setze(nav, w); String f = taxi.nach(new com.badlogic.gdx.math.Vector3(zX, 0, zZ), zName); if (f != null) w.toast(f, 3.5f); else { ch.blockcity.verkehr.Netzplan.get(w).beenden(); closeMap(w); ch.blockcity.missions.Achievements.gib(w, "Bitte einsteigen"); } break; }
            case B_TEILEN: if (netz() != null) { var t = netz().truppe; t.teilen(!t.teilen); w.toast(t.teilen ? "Alle, die auch teilen, haben jetzt das gleiche Ziel" : "Du teilst deine Route nicht mehr", 3f); } break;
            case B_FOLGE: if (freund != null && netz() != null) netz().truppe.folgen(freund); freund = null; break;
            default: break;
        }
    }

    public static boolean nearPoi(GameWorld w, float x, float z) {
        for (int k = 0; k < w.city.pois.size; k++) {
            CityMap.PointOfInterest p = w.city.pois.get(k);
            if (typeIdx(p.type) < 0) continue;
            float dx = p.pos.x - x, dz = p.pos.z - z;
            if (dx * dx + dz * dz < 30f * 30f) return true;
        }
        return false;
    }

    /** Platz für ein Symbol frei (kein schon gezeichnetes Symbol zu nah)? */
    private boolean free(float x, float y, int nd, float ir) {
        for (int q = 0; q < nd; q++) { float dx = drawnX[q] - x, dy = drawnY[q] - y; if (dx * dx + dy * dy < ir * ir * 2.6f) return false; }
        return true;
    }

    private boolean shown(int t) { return t >= 0 && filter != OEV && (filter == 0 || (filter == 4 ? immobilie(t) : GRP[t] == filter - 1)); }
    private static boolean immobilie(int t) { return t == 8 || t == 20 || t == 21 || t == 36; }
    private CityMap.PointOfInterest wunsch;
    /** Karte beim nächsten Bild öffnen und diesen Ort gleich auswählen. */
    public void zeige(CityMap.PointOfInterest p) { wunsch = p; hud.showBigMap = true; }

    private void buildGoals(GameWorld w) {
        int cnt = 0;
        for (int k = 0; k < w.city.pois.size; k++) if (typeIdx(w.city.pois.get(k).type) >= 0) cnt++;
        int cap = cnt + 3;
        if (rowPoi.length < cap) { rowPoi = new CityMap.PointOfInterest[cap]; rowKind = new int[cap]; rowDist = new float[cap]; }
        nRows = 0; listScroll = 0f;
        float px0 = w.player.pos.x, pz0 = w.player.pos.z;
        for (int g = 0; g < 3; g++) {
            rowKind[nRows] = -1 - g; rowPoi[nRows] = null; nRows++;
            int start = nRows;
            for (int k = 0; k < w.city.pois.size; k++) {
                CityMap.PointOfInterest p = w.city.pois.get(k);
                int t = typeIdx(p.type);
                if (t < 0 || GRP[t] != g) continue;
                float dx = p.pos.x - px0, dz = p.pos.z - pz0, d = (float) Math.sqrt(dx * dx + dz * dz);
                int i = nRows++;
                while (i > start && rowDist[i - 1] > d) { rowPoi[i] = rowPoi[i - 1]; rowDist[i] = rowDist[i - 1]; rowKind[i] = 0; i--; }
                rowPoi[i] = p; rowDist[i] = d; rowKind[i] = 0;
            }
            if (nRows == start) nRows--; // leere Gruppe: Kopf entfernen
        }
    }

    private float cardX, cardY, cardW, cardH;
    /** Mein Ziel auf der Karte (gewählter Ort oder Wegpunkt) und wie ich hinkomme. Gerechnet wird nur, wenn es wechselt. */
    private float zX = -1, zZ, rX = -1, rZ; private String zName = "", oevText = "", taxiText = ""; private com.badlogic.gdx.utils.Array<ch.blockcity.verkehr.Netzplan.Schritt> weg = new com.badlogic.gdx.utils.Array<>(); private final float[][] linien = new float[5][];
    private boolean zielDa(Navigator nav) { if (sel != null) { zX = sel.pos.x; zZ = sel.pos.z; zName = sel.name; return true; } if (nav == null || !nav.hasWp) return false; zX = nav.wpX; zZ = nav.wpZ; zName = nav.wpName; return true; }
    /** Gibt es eine Fahrt zu zeigen? */
    private boolean kette(GameWorld w) { return weg.size > 1 || sel == null && ch.blockcity.verkehr.Netzplan.get(w).bei >= 0; }
    private void setze(Navigator nav, GameWorld w) { nav.setWaypoint(zX, zZ, zName); nav.refresh(w); sel = null; }
    private void rechne(GameWorld w) {
        if (rX == zX && rZ == zZ) return; rX = zX; rZ = zZ; var np = ch.blockcity.verkehr.Netzplan.get(w); var v = new com.badlogic.gdx.math.Vector3(zX, w.city.boden(zX, zZ), zZ); if (ch.blockcity.verkehr.Traeger.get(w).anDeck(v.set(zX, 20, zZ))) v.y = 20; else v.y = w.city.boden(zX, zZ); weg = np.suche(w.player.pos, v, zName); float t = ch.blockcity.verkehr.Netzplan.dauer(weg); int g = np.preis(weg);
        oevText = weg.size == 0 ? "KEIN ÖV" : (weg.size > 1 ? "ÖV  " : "ZU FUSS  ") + (t < 90 ? Math.max(5, Math.round(t / 5) * 5) + " S" : Math.round(t / 60) + " MIN") + (g > 0 ? "  CHF " + g : ""); var l = ch.blockcity.verkehr.Taxi.get(w).plan(w.player.pos, v, zName); int p = 0; for (var e : l) p += e.preis; taxiText = l.size == 0 ? "KEIN TAXI" : "TAXI  CHF " + p;
    }
    /** Am Taxistand: Karte auf und ein Ziel wählen. */
    public static void taxi(GameWorld w) { if (instance == null) return; instance.hud.showBigMap = true; Navigator n = Navigator.get(w); if (n == null || !n.hasWp) w.toast("Tippe dein Ziel an, dann auf TAXI", 4); }
    private final String[] labN = new String[64];
    private final float[][] busse = new float[ch.blockcity.verkehr.Bus.N][];
    private void linieMalen(ShapeRenderer sh, float[] l, float d, int f) { sh.setColor((f >> 16 & 255) / 255f, (f >> 8 & 255) / 255f, (f & 255) / 255f, 1); int st = zoom < minZoom() * 1.8f ? 6 : 2; xf.apply(l[0], l[1]); float ax = xf.x, ay = xf.y, W = hud.W(), H = hud.H(); for (int k = st; ; k += st) { int i = Math.min(k, l.length - 2); xf.apply(l[i], l[i + 1]); if (Math.max(ax, xf.x) > 0 && Math.min(ax, xf.x) < W && Math.max(ay, xf.y) > 0 && Math.min(ay, xf.y) < H) sh.rectLine(ax, ay, xf.x, xf.y, d); ax = xf.x; ay = xf.y; if (i == l.length - 2) break; } }
    /** An einer Haltestelle: Karte mit dem Netz auf, ich tippe nur noch mein Ziel an. */
    public static void oev(GameWorld w) { if (instance == null) return; instance.filter = OEV; instance.hud.showBigMap = true; }
    /** Zug, Metro, Fähre und Linienflug als farbige Linien mit ihren Halten. */
    private void netzFormen(GameWorld w, ShapeRenderer sh, float s) {
        var np = ch.blockcity.verkehr.Netzplan.get(w); if (filter == OEV) {
            for (int run = 0; run < 2; run++) for (int b = 0; b < ch.blockcity.verkehr.Bus.N; b++) { if (busse[b] == null) busse[b] = np.linie(ch.blockcity.verkehr.Netzplan.BUS, b); linieMalen(sh, busse[b], (run == 0 ? 3.6f : 2) * s, run == 0 ? 0x0c2818 : ch.blockcity.verkehr.Netzplan.FARBE[ch.blockcity.verkehr.Netzplan.BUS]); }
            for (int i = 4; i > 0; i--) { if (linien[i] == null) linien[i] = np.linie(i); int f = ch.blockcity.verkehr.Netzplan.FARBE[i]; if (i < 4) for (int run = 0; run < 2; run++) linieMalen(sh, linien[i], (run == 0 ? 5.5f : 3.5f) * s, run == 0 ? 0 : f); else { float[] l = linien[i]; xf.apply(l[0], l[1]); float ax = xf.x, ay = xf.y; xf.apply(l[2], l[3]); sh.setColor((f >> 16 & 255) / 255f, (f >> 8 & 255) / 255f, (f & 255) / 255f, 1); for (int q = 0; q < 24; q += 2) sh.rectLine(ax + (xf.x - ax) * q / 24f, ay + (xf.y - ay) * q / 24f, ax + (xf.x - ax) * (q + 1.2f) / 24f, ay + (xf.y - ay) * (q + 1.2f) / 24f, 3.5f * s); } }
            for (var o : np.orte()) { boolean bus = o.art == ch.blockcity.verkehr.Netzplan.BUS; if (bus && zoom < minZoom() * 1.5f) continue; float r = bus ? 3.4f * s : 6 * s; int f = ch.blockcity.verkehr.Netzplan.FARBE[o.art]; xf.apply(o.pos.x, o.pos.z); if (xf.x < -9 || xf.y < -9 || xf.x > hud.W() + 9 || xf.y > hud.H() + 9) continue; sh.setColor(0, 0, 0, 1); sh.circle(xf.x, xf.y, r + s, 16); sh.setColor(1, 1, 1, 1); sh.circle(xf.x, xf.y, r, 16); sh.setColor((f >> 16 & 255) / 255f, (f >> 8 & 255) / 255f, (f & 255) / 255f, 1); sh.circle(xf.x, xf.y, r * .6f, 12); }
        }
        if (np.bei >= 0) for (var e : np.reise) { int f = e.art == ch.blockcity.verkehr.Netzplan.FUSS ? 0xffffff : ch.blockcity.verkehr.Netzplan.FARBE[e.art]; xf.apply(e.start.x, e.start.z); float ax = xf.x, ay = xf.y; xf.apply(e.ziel.x, e.ziel.z); sh.setColor((f >> 16 & 255) / 255f, (f >> 8 & 255) / 255f, (f & 255) / 255f, 1); for (int q = 0; q < 20; q += 2) sh.rectLine(ax + (xf.x - ax) * q / 20f, ay + (xf.y - ay) * q / 20f, ax + (xf.x - ax) * (q + 1) / 20f, ay + (xf.y - ay) * (q + 1) / 20f, 4 * s); }
    }

    private float wx(float sx) { return (cx + (sx - hud.W() / 2) / zoom) * CityMap.CELL; }
    private float wz(float sy) { return (cz - (sy - hud.H() / 2) / zoom) * CityMap.CELL; }

    /** Tipp auf die Karte: Ort antippen = Karte mit ROUTE-Knopf, sonst Wegpunkt setzen. Auch fuer Tests. */
    public void mapTap(float sx, float sy) {
        GameWorld w = gs.world;
        Navigator nav = Navigator.get(w);
        if (nav == null) return;
        float s = hud.scale;
        updateXf(hud.W(), hud.H());
        if (nav.hasWp) {
            xf.apply(nav.wpX, nav.wpZ);
            if (Math.abs(sx - xf.x) < 15 * s && sy > xf.y - 8 * s && sy < xf.y + 30 * s) { nav.clearWaypoint(); nav.refresh(w); return; }
        }
        if (freund != null) { freund = null; return; }
        if (netz() != null) for (var m : netz().leute) {
            if (!m.hier(w) || m.moebel > 0) continue;
            xf.apply(m.pos.x, m.pos.z);
            if (Math.abs(xf.x - sx) < 16 * s && Math.abs(xf.y - sy) < 16 * s) { freund = m; sel = null; return; }
        }
        if (filter == OEV) { ch.blockcity.verkehr.Netzplan.Ort hier = null; float hd = 18 * s * 18 * s; for (var o : ch.blockcity.verkehr.Netzplan.get(w).orte()) { xf.apply(o.pos.x, o.pos.z); float d = (xf.x - sx) * (xf.x - sx) + (xf.y - sy) * (xf.y - sy); if (d < hd) { hd = d; hier = o; } } if (hier != null) { nav.setWaypoint(hier.pos.x, hier.pos.z, ch.blockcity.verkehr.Netzplan.LANG[hier.art] + " " + hier.name); nav.refresh(w); return; } }
        var geheim = ch.blockcity.world.Geheim.get(w); if (geheim != null) for (int i = 0; i < ch.blockcity.world.Geheim.N; i++) if (geheim.aufKarte(i)) { xf.apply(geheim.ort(i).x, geheim.ort(i).z); if (Math.abs(xf.x - sx) < 15 * s && Math.abs(xf.y - sy) < 15 * s) { sel = null; nav.setWaypoint(geheim.ort(i).x, geheim.ort(i).z, geheim.kennt(i) ? ch.blockcity.world.Geheim.NAME[i] : "Gerücht"); nav.refresh(w); return; } }
        CityMap.PointOfInterest best = null; float bd = (20 * s) * (20 * s);
        for (int k = 0; k < lastNd; k++) { // gezeichnete Symbole (auch daneben verschobene)
            float dx = drawnX[k] - sx, dy = drawnY[k] - sy, d = dx * dx + dy * dy;
            if (d < bd) { bd = d; best = drawnP[k]; }
        }
        if (best == null) for (int k = 0; k < w.city.pois.size; k++) {
            CityMap.PointOfInterest p = w.city.pois.get(k);
            if (!shown(typeIdx(p.type))) continue;
            xf.apply(p.pos.x, p.pos.z);
            float dx = xf.x - sx, dy = xf.y - sy, d = dx * dx + dy * dy;
            if (d < bd) { bd = d; best = p; }
        }
        if (best != null) { sel = best; return; }
        if (sel != null) { sel = null; return; }
        nav.setWaypoint(Math.max(0, Math.min(CityMap.WORLD_SIZE, wx(sx))), Math.max(0, Math.min(CityMap.WORLD_SIZE, wz(sy))), "Wegpunkt");
        nav.refresh(w);
    }

    // ---------------- Zeichnen ----------------

    private void updateXf(float W, float H) { xf.set(cx * CityMap.CELL, cz * CityMap.CELL, W / 2, H / 2, zoom / CityMap.CELL, 0f); }

    private void queueLetter(float x, float y, int t) {
        if (nlq >= lqt.length) return;
        lqx[nlq] = x; lqy[nlq] = y; lqt[nlq] = t; nlq++;
    }

    /** Abgerundetes Quadrat (Halbkante r) in der Typfarbe; wird auch von der Minimap benutzt. */
    public static void drawIcon(ShapeRenderer sh, float x, float y, float r, int t) {
        float c = Math.max(1f, r * 0.3f), bo = Math.max(1.2f, r * 0.2f);
        float R = r + bo;
        sh.setColor(0f, 0f, 0f, 0.9f);
        sh.rect(x - R + c, y - R, 2 * (R - c), 2 * R); sh.rect(x - R, y - R + c, 2 * R, 2 * (R - c));
        sh.setColor(COL[t][0], COL[t][1], COL[t][2], 1f);
        sh.rect(x - r + c, y - r, 2 * (r - c), 2 * r); sh.rect(x - r, y - r + c, 2 * r, 2 * (r - c));
        sh.setColor(1f, 1f, 1f, 0.3f);
        sh.rect(x - r + c, y + r - Math.max(1f, r * 0.18f), 2 * (r - c), Math.max(1f, r * 0.18f));
    }

    private void icon(ShapeRenderer sh, float x, float y, float r, int t) {
        drawIcon(sh, x, y, r, t);
        ch.blockcity.ui.Icons.draw(sh, ch.blockcity.ui.Icons.MAP + t, x, y, r * 1.45f);
    }

    private void flushLetters(float size) {
        float th = hud.textHeight(size);
        nlq = 0;
    }

    private void btn(int id, float x, float y, float w, float h, String label, boolean enabled, int ty) {
        if (nb >= bid.length) return;
        bx[nb] = x; by[nb] = y; bw[nb] = w; bh[nb] = h; bid[nb] = id; bl[nb] = label; ben[nb] = enabled; bty[nb] = ty; nb++;
    }

    @Override
    public void draw(GameWorld w, Hud h) {
        if (hud.showBigMap && !open) openMap(w);
        else if (!hud.showBigMap && open) closeMap(w);
        if (!open) { drawGpsInfo(w); return; }
        touch.clearHitW = 0f;
        if (gs.controls.menuPressed) { gs.controls.menuPressed = false; if (goalsOpen) goalsOpen = false; else { closeMap(w); return; } }
        hud.hideHud = true;
        Navigator nav = Navigator.get(w);
        float W = hud.W(), H = hud.H(), s = hud.scale;
        zoom = clampZoom(zoom);
        if (zoom <= minZoom()) {
            // Ich lasse oben Platz für die Filter und zeige beim Herauszoomen alle Inseln.
            cx = CityMap.SIZE * .5f;
            cz = CityMap.SIZE * .5f - 29f * s / zoom;
        }
        updateXf(W, H);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        ShapeRenderer sh = hud.shapes;
        com.badlogic.gdx.graphics.g2d.SpriteBatch batch = hud.batch;
        hud.begin();

        // Hintergrund (Wasserfarbe) + Kartentextur
        sh.begin(ShapeRenderer.ShapeType.Filled);
        sh.setColor(0.1f, 0.2f, 0.34f, 1f); sh.rect(0, 0, W, H);
        sh.end();
        float size = CityMap.SIZE * zoom;
        float left = W / 2 - cx * zoom, bottom = H / 2 + cz * zoom - size;
        batch.begin();
        batch.setColor(1, 1, 1, 1);
        batch.draw(hud.mapTexture, left, bottom, size, size, 0, 0, hud.mapTexture.getWidth(), hud.mapTexture.getHeight(), false, false);
        batch.end();

        // Karten-Ebene: Route, Orte, Marker, Wegpunkt, Spieler (SpriteBatch.end schaltet Blending ab)
        Gdx.gl.glEnable(GL20.GL_BLEND);
        sh.begin(ShapeRenderer.ShapeType.Filled);
        if (nav != null) nav.drawRoute(sh, xf, Math.max(4f, 3.4f * s));
        netzFormen(w, sh, s);
        float ir = Math.max(7f * s, Math.min(12f * s, zoom * 1.6f));
        int nd = 0;
        // Gewaehlter Ort zuerst in die Kollisionsliste, damit er immer erscheint
        for (int pass = 0; pass < 2; pass++) {
            for (int k = 0; k < w.city.pois.size; k++) {
                CityMap.PointOfInterest p = w.city.pois.get(k);
                int t = typeIdx(p.type);
                if (!shown(t)) continue;
                if ((p == sel) != (pass == 0)) continue;
                if (zoom < minZoom()*1.7f && filter==0 && p!=sel && t!=7 && t!=8 && t!=16 && t!=18 && t!=28 && t!=31 && t!=32) continue;
                xf.apply(p.pos.x, p.pos.z);
                if (xf.x < -ir || xf.x > W + ir || xf.y < -ir || xf.y > H + ir) continue;
                if (nd >= drawnX.length) continue;
                // Überlappt das Symbol ein anderes, schiebe ich es daneben (mit Linie zum echten Ort), statt es wegzulassen
                float ox = xf.x, oy = xf.y, ix = ox, iy = oy;
                boolean placed = free(ix, iy, nd, ir);
                for (int ring = 1; ring <= 3 && !placed; ring++) {
                    for (int a = 0; a < 8 && !placed; a++) {
                        float ang = a * 0.7853982f + ring * 0.39f, dd = ir * 2.1f * ring;
                        ix = ox + (float) Math.cos(ang) * dd; iy = oy + (float) Math.sin(ang) * dd;
                        placed = free(ix, iy, nd, ir);
                    }
                }
                if (!placed) continue;
                drawnX[nd] = ix; drawnY[nd] = iy; drawnP[nd] = p; nd++;
                if (ix != ox || iy != oy) { sh.setColor(0f, 0f, 0f, 0.85f); sh.rectLine(ox, oy, ix, iy, Math.max(2f, 2.2f * s)); sh.circle(ox, oy, Math.max(2.5f, 3f * s), 10); }
                if (p == sel) { sh.setColor(1f, 1f, 1f, 0.95f); sh.circle(ix, iy, ir * 1.7f, 20); sh.setColor(0f, 0f, 0f, 0.6f); sh.circle(ix, iy, ir * 1.45f, 20); }
                icon(sh, ix, iy, p == sel ? ir * 1.2f : ir, t);
            }
        }
        lastNd = nd;
        for (int i = 0; i < hud.markers.size; i++) {
            float[] m = hud.markers.get(i);
            if (m.length > 5 && m[5] > 0f) continue; // nur Minikarte
            if (nearPoi(w, m[0], m[1])) continue; // Ort hat schon ein Symbol: kein zusätzlicher namenloser Punkt
            xf.apply(m[0], m[1]);
            Navigator.drawPin(sh, xf.x, xf.y, 5f * s, m[2], m[3], m[4]); // Ziel als Stecknadel statt namenlosem Punkt
        }
        var geheim = ch.blockcity.world.Geheim.get(w); if (geheim != null) for (int i = 0; i < ch.blockcity.world.Geheim.N; i++) if (geheim.aufKarte(i)) { xf.apply(geheim.ort(i).x, geheim.ort(i).z); geheim.zeichen(sh, i, xf.x, xf.y, 9 * s); }
        if (freund != null && (netz() == null || !netz().leute.contains(freund, true) || !freund.hier(w))) freund = null;
        langerDruck();
        freundeFormen(w, sh, s); com.badlogic.gdx.math.Vector3 gugge = ch.blockcity.anlass.Fasnacht.get(w).mitte(); if (gugge != null) { xf.apply(gugge.x, gugge.z); sh.setColor(.1f, .05f, .1f, 1); sh.circle(xf.x, xf.y, 13 * s, 20); sh.setColor(1, .45f, .75f, 1); sh.circle(xf.x, xf.y, 11 * s, 20); sh.setColor(1, 1, 1, 1); sh.rect(xf.x + 1.5f * s, xf.y - 4 * s, 2 * s, 10 * s); sh.rect(xf.x - 1 * s, xf.y + 4 * s, 4.5f * s, 2.4f * s); sh.circle(xf.x - .5f * s, xf.y - 4 * s, 3 * s, 12); }
        // Spieler: pulsierender Ring, blauer Punkt, Richtungspfeil
        xf.apply(w.player.pos.x, w.player.pos.z);
        float ppx = xf.x, ppy = xf.y;
        float pulse = 0.5f + 0.5f * (float) Math.sin(System.nanoTime() * 4e-9);
        sh.setColor(0.2f, 0.5f, 1f, 0.28f); sh.circle(ppx, ppy, (11f + 6f * pulse) * s, 24);
        float fx = (float) Math.sin(w.player.yaw), fy = -(float) Math.cos(w.player.yaw); // Bildschirmrichtung
        float nx = -fy, ny = fx;
        float tl = 17f * s, bl2 = 4f * s, bwid = 8f * s;
        sh.setColor(0f, 0f, 0f, 0.9f);
        sh.triangle(ppx + fx * (tl + 2 * s), ppy + fy * (tl + 2 * s), ppx + fx * bl2 + nx * (bwid + 2 * s), ppy + fy * bl2 + ny * (bwid + 2 * s), ppx + fx * bl2 - nx * (bwid + 2 * s), ppy + fy * bl2 - ny * (bwid + 2 * s));
        sh.circle(ppx, ppy, 9.5f * s, 20);
        sh.setColor(1f, 1f, 1f, 1f);
        sh.triangle(ppx + fx * tl, ppy + fy * tl, ppx + fx * bl2 + nx * bwid, ppy + fy * bl2 + ny * bwid, ppx + fx * bl2 - nx * bwid, ppy + fy * bl2 - ny * bwid);
        sh.circle(ppx, ppy, 8f * s, 20);
        sh.setColor(0.15f, 0.45f, 1f, 1f); sh.circle(ppx, ppy, 5.8f * s, 20);
        if (nav != null && nav.hasWp) { xf.apply(nav.wpX, nav.wpZ); Navigator.drawPin(sh, xf.x, xf.y, 6.5f * s); }
        sh.end();
        batch.begin();
        flushLetters(0.55f);
        // Ortsnamen schon bei mittlerem Zoom (Kollisionen werden uebersprungen); der gewaehlte Ort zuerst
        int nlab = 0;
        if (zoom >= 2.4f * s / 1.8f) {
            for (int pass = 0; pass < 2; pass++) {
                for (int k = 0; k < w.city.pois.size; k++) {
                    CityMap.PointOfInterest p = w.city.pois.get(k);
                    if (!shown(typeIdx(p.type))) continue;
                    if ((p == sel) != (pass == 0)) continue;
                    xf.apply(p.pos.x, p.pos.z);
                    if (xf.x < 0 || xf.x > W || xf.y < 0 || xf.y > H) continue;
                    boolean has = false;
                    for (int q = 0; q < nd && !has; q++) if (drawnX[q] == xf.x && drawnY[q] == xf.y) has = true;
                    if (!has) continue; // Symbol wurde wegen Kollision nicht gezeichnet
                    float lw = hud.textWidth(p.name, 0.5f), lh2 = hud.textHeight(0.5f), lx0 = xf.x - lw / 2, ly0 = xf.y - ir - 3 * s - lh2;
                    boolean clash = false;
                    for (int q = 0; q < nlab && !clash; q++)
                        if (lx0 < labR[q * 4 + 2] && lx0 + lw > labR[q * 4] && ly0 < labR[q * 4 + 3] && ly0 + lh2 > labR[q * 4 + 1]) clash = true;
                    for (int q = 0; q < nd && !clash; q++) if (drawnX[q] > lx0 - ir && drawnX[q] < lx0 + lw + ir && drawnY[q] > ly0 - ir && drawnY[q] < ly0 + lh2 + ir && (drawnX[q] != xf.x || drawnY[q] != xf.y)) clash = true;
                    if (clash || nlab >= 64) continue;
                    labR[nlab * 4] = lx0; labR[nlab * 4 + 1] = ly0; labR[nlab * 4 + 2] = lx0 + lw; labR[nlab * 4 + 3] = ly0 + lh2; nlab++;
                    hud.drawText(p.name, xf.x, xf.y - ir - 3 * s, 0.5f, tc.set(1f, 1f, 1f, 1f), 1);
                }
            }
        }
        // Bandenreviere zuletzt beschriften: nur an einer freien Stelle nahe der Bezirksmitte,
        // nie über Symbolen oder Ortsnamen (sonst lieber weglassen)
        if (gangX == null) gangCenters(w);
        float gh = hud.textHeight(0.7f);
        boolean weit = zoom < minZoom()*1.7f;
        if (weit && filter==0) for (int i=0; i<ORTE.length; i++) {
            xf.apply(CityMap.cellCenter(ORT_X[i]),CityMap.cellCenter(ORT_Z[i]));
            if (xf.y < H - 50*s) hud.drawText(ORTE[i],xf.x,xf.y,0.65f,tc.set(1,1,1,1),1);
        }
        for (int g = 0; g < gangX.length; g++) {
            if (weit || gangX[g] < 0 || w.city.tileAt(gangX[g],gangZ[g])==CityMap.WATER) continue;
            xf.apply(gangX[g], gangZ[g]);
            String txt = GANG_UP[g];
            float lw = hud.textWidth(txt, 0.7f);
            for (float o : VERSATZ) {
                float ty = xf.y + o * gh, lx0 = xf.x - lw / 2, ly0 = ty - gh;
                if (lx0 < 0 || lx0 + lw > W || ly0 < 0 || ty > H - 48 * s) continue; // nicht unter die Filterleiste oben
                boolean clash = false;
                for (int q = 0; q < nlab && !clash; q++)
                    if (lx0 < labR[q * 4 + 2] && lx0 + lw > labR[q * 4] && ly0 < labR[q * 4 + 3] && ly0 + gh > labR[q * 4 + 1]) clash = true;
                for (int q = 0; q < nd && !clash; q++) if (drawnX[q] > lx0 - ir && drawnX[q] < lx0 + lw + ir && drawnY[q] > ly0 - ir && drawnY[q] < ly0 + gh + ir) clash = true;
                if (clash) continue;
                if (nlab < 64) { labR[nlab * 4] = lx0; labR[nlab * 4 + 1] = ly0; labR[nlab * 4 + 2] = lx0 + lw; labR[nlab * 4 + 3] = ly0 + gh; nlab++; }
                int rgb = ch.blockcity.activities.Gangs.MAP_COLORS[g];
                hud.drawText(txt, xf.x, ty, 0.7f, gangC.set(((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f, 0.95f), 1);
                break;
            }
        }
        if (filter == OEV) { int nl = 0; for (int run = 0; run < 2; run++) for (var o : ch.blockcity.verkehr.Netzplan.get(w).orte()) { boolean bus = o.art == ch.blockcity.verkehr.Netzplan.BUS; if (bus != (run == 1) || zoom < minZoom() * (bus ? 2.2f : 1.3f) || nl >= 64) continue; xf.apply(o.pos.x, o.pos.z); float g = bus ? .45f : .5f, b = hud.textWidth(o.name, g) / 2, h0 = hud.textHeight(g), y0 = xf.y - (bus ? 6 : 9) * s; if (xf.x + b < 0 || xf.x - b > W || y0 < 0 || y0 > H) continue; boolean zu = false; for (int q = 0; q < nl && !zu; q++) zu = o.name.equals(labN[q]) && Math.abs((labR[q * 4] + labR[q * 4 + 2]) / 2 - xf.x) < 90 * s || xf.x - b < labR[q * 4 + 2] && xf.x + b > labR[q * 4] && y0 - h0 < labR[q * 4 + 3] && y0 > labR[q * 4 + 1]; if (zu) continue; labR[nl * 4] = xf.x - b; labR[nl * 4 + 1] = y0 - h0; labR[nl * 4 + 2] = xf.x + b; labR[nl * 4 + 3] = y0; labN[nl] = o.name; nl++; hud.drawText(o.name, xf.x, y0, g, tc.set(1, 1, 1, 1), 1); } }
        freundeNamen(w, s); { gugge = ch.blockcity.anlass.Fasnacht.get(w).mitte(); if (gugge != null) { xf.apply(gugge.x, gugge.z); hud.drawText("GUGGENMUSIK", xf.x, xf.y + 16 * s + hud.textHeight(.6f), .6f, new com.badlogic.gdx.graphics.Color(1, .55f, .8f, 1), 1); } }
        batch.end();

        // UI-Ebene
        nb = 0;
        layoutUi(w, nav, W, H, s);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        sh.begin(ShapeRenderer.ShapeType.Filled);
        drawUiShapes(sh, w, nav, W, H, s);
        sh.end();
        batch.begin();
        flushLetters(0.55f);
        drawUiText(w, nav, W, H, s);
        batch.end();
    }

    private void layoutUi(GameWorld w, Navigator nav, float W, float H, float s) {
        float b = 28 * s, g = 6 * s;
        btn(B_CLOSE, W - b - 8 * s, H - b - 8 * s, b, b, "X", true, 0);
        btn(B_ZIN, W - b - 8 * s, H / 2 + g / 2 + 4 * s, b, b, "+", true, 0);
        btn(B_ZOUT, W - b - 8 * s, H / 2 - g / 2 - b + 4 * s, b, b, "-", true, 0);
        btn(B_ME, W - b - 8 * s, H / 2 - g * 1.5f - 2 * b + 4 * s, b, b, "ICH", true, 2);
        float gw = 58 * s;
        btn(B_GOALS, W - gw - 8 * s, H - b - 8 * s - g - 26 * s, gw, 26 * s, "ZIELE", true, 0);
        if (netz() != null) btn(B_TEILEN, W - 96 * s - 8 * s, 10 * s, 96 * s, 26 * s, netz().truppe.teilen ? "ROUTE GETEILT" : "ROUTE TEILEN", true, 2);
        if (goalsOpen) return;
        // Filterleiste oben
        float fw = 76 * s, fh = 28 * s, fx0 = (W - 6 * fw + 16 * s - 5 * g) / 2;
        for (int i = 0; i < 6; i++) { float ww = i == OEV ? fw - 16 * s : fw; btn(B_F0 + i, fx0, H - fh - 8 * s, ww, fh, FILTERS[i], true, 3); fx0 += ww + g; }
        if (freund == null && zielDa(nav)) {
            rechne(w); boolean reist = sel == null && ch.blockcity.verkehr.Netzplan.get(w).bei >= 0, wartet = ch.blockcity.verkehr.Taxi.get(w).wartet >= 0; cardW = Math.min(W * .72f, 430 * s); cardH = (kette(w) ? 94 : 72) * s; cardX = (W - cardW) / 2; cardY = 10 * s; float q = (cardW - 24 * s) / 3, by0 = cardY + 6 * s, bh0 = 34 * s;
            if (sel != null) btn(B_ROUTE, cardX + 6 * s, by0, q, bh0, "SELBER HIN", true, 4); else btn(B_DEL, cardX + 6 * s, by0, q, bh0, "ZIEL LÖSCHEN", true, 4);
            btn(reist ? B_HALT : B_OEV, cardX + 12 * s + q, by0, q, bh0, reist ? "ÖV BEENDEN" : oevText, true, 4); btn(B_TAXI, cardX + 18 * s + 2 * q, by0, q, bh0, wartet ? "TAXI ABBESTELLEN" : taxiText, true, 4);
        } else if (freund != null) {
            cardW = Math.min(W * 0.5f, 260 * s); cardH = 52 * s; cardX = (W - cardW) / 2; cardY = 10 * s;
            btn(B_FOLGE, cardX + cardW - 92 * s, cardY + 6 * s, 86 * s, cardH - 12 * s, "HINFAHREN", true, 4);
        }
    }

    /** Zeilenhöhe der Legende. Bei vielen Ortsarten rücken die Zeilen zusammen, damit der Massstab unten frei bleibt. */
    private float reihe(float th, float H, float s) {
        int n = 0; for (int i = 0; i < NT; i++) if (shown(i)) n++;
        return Math.min(Math.max(th + 4 * s, 12 * s), (H - 52 * s) / Math.max(1, n));
    }
    private void drawUiShapes(ShapeRenderer sh, GameWorld w, Navigator nav, float W, float H, float s) {
        // Legende links (nur Typen des Filters)
        float th = hud.textHeight(0.5f);
        float row = reihe(th, H, s);
        float lx = 8 * s, ly = H - 8 * s;
        int nl = 0; if (filter != 0) for (int i = 0; i < NT; i++) if (shown(i)) nl++; // unter ALLE stehen die Namen schon bei den Symbolen
        float lh = nl * row + 8 * s;
        if (nl > 0) { sh.setColor(0f, 0f, 0f, 0.55f); sh.rect(lx, ly - lh, 116 * s, lh); }
        int li = 0;
        if (filter != 0) for (int i = 0; i < NT; i++) if (shown(i)) { icon(sh, lx + 11 * s, ly - 4 * s - li * row - row / 2, Math.min(5.5f * s, row * .46f), i); li++; }
        if (filter == OEV) { sh.setColor(0, 0, 0, .55f); sh.rect(lx, ly - 89 * s, 116 * s, 89 * s); for (int i = 1; i < 6; i++) { int f = ch.blockcity.verkehr.Netzplan.FARBE[i == 5 ? 6 : i]; sh.setColor((f >> 16 & 255) / 255f, (f >> 8 & 255) / 255f, (f & 255) / 255f, 1); sh.rect(lx + 5 * s, ly - 15 * s - (i - 1) * 17 * s, 12 * s, 7 * s); } }
        // Massstab
        float mpp = CityMap.CELL / zoom; // Meter pro Pixel
        float len = 100; float[] opts = {50, 100, 200, 500, 1000, 2000};
        for (float o : opts) if (o / mpp <= W * 0.22f) len = o;
        float barPx = len / mpp;
        sh.setColor(0f, 0f, 0f, 0.6f); sh.rect(8 * s - 2, 10 * s - 2, barPx + 4, 5 * s + 4 + 12 * s);
        sh.setColor(1f, 1f, 1f, 1f); sh.rect(8 * s, 10 * s, barPx, 3 * s);
        scaleLen = len;
        if (goalsOpen) drawListShapes(sh, W, H, s);
        else if (freund == null && zielDa(nav)) {
            sh.setColor(0f, 0f, 0f, 0.85f); sh.rect(cardX - 2 * s, cardY - 2 * s, cardW + 4 * s, cardH + 4 * s);
            sh.setColor(0.12f, 0.16f, 0.24f, 1f); sh.rect(cardX, cardY, cardW, cardH);
            if (sel != null) icon(sh, cardX + 18 * s, cardY + cardH - 16 * s, 9 * s, typeIdx(sel.type)); else Navigator.drawPin(sh, cardX + 18 * s, cardY + cardH - 24 * s, 5 * s);
        } else if (freund != null) {
            sh.setColor(0f, 0f, 0f, 0.85f); sh.rect(cardX - 2 * s, cardY - 2 * s, cardW + 4 * s, cardH + 4 * s);
            sh.setColor(0.12f, 0.16f, 0.24f, 1f); sh.rect(cardX, cardY, cardW, cardH);
            sh.setColor(freund.farbe); sh.circle(cardX + 20 * s, cardY + cardH / 2, 9 * s, 20);
        }
        // Buttons
        for (int i = 0; i < nb; i++) {
            int id = bid[i];
            float a = ben[i] ? 0.92f : 0.45f;
            if (id == B_DEL) sh.setColor(0.7f, 0.15f, 0.15f, a);
            else if (id == B_OEV) sh.setColor(.15f, .4f, .7f, weg.size == 0 ? .4f : 1); else if (id == B_TAXI) sh.setColor(.72f, .55f, .08f, 1); else if (id == B_HALT) sh.setColor(.7f, .15f, .15f, a);
            else if (id == B_CLOSE) sh.setColor(0.65f, 0.15f, 0.15f, a);
            else if (id == B_ROUTE || id == B_FOLGE || id == B_TEILEN && netz() != null && netz().truppe.teilen) sh.setColor(0.15f, 0.6f, 0.25f, 1f);
            else if (id >= B_F0 && id < B_F0 + 6) { if (id - B_F0 == filter) sh.setColor(0.85f, 0.65f, 0.1f, 1f); else sh.setColor(0.18f, 0.24f, 0.36f, a); }
            else sh.setColor(0.18f, 0.24f, 0.36f, a);
            sh.rect(bx[i], by[i], bw[i], bh[i]);
            sh.setColor(1f, 1f, 1f, 0.35f);
            sh.rect(bx[i], by[i] + bh[i] - 2, bw[i], 2); // Glanzkante
        }
    }

    private void drawListShapes(ShapeRenderer sh, float W, float H, float s) {
        float pw = lpW(s), ph = lpH(), x0 = (W - pw) / 2, y0 = (H - ph) / 2, rh = rowH(s), top = y0 + ph - 26 * s;
        sh.setColor(0f, 0f, 0f, 0.85f); sh.rect(x0 - 3 * s, y0 - 3 * s, pw + 6 * s, ph + 6 * s);
        sh.setColor(0.12f, 0.16f, 0.24f, 1f); sh.rect(x0, y0, pw, ph);
        for (int i = 0; i < nRows; i++) {
            float yt = top + listScroll - i * rh;
            if (yt > top + 0.5f || yt - rh < y0 + 4 * s) continue;
            if (rowKind[i] < 0) { sh.setColor(0.25f, 0.33f, 0.5f, 1f); sh.rect(x0 + 3 * s, yt - rh + 2 * s, pw - 6 * s, rh - 4 * s); }
            else {
                if ((i & 1) == 0) { sh.setColor(1f, 1f, 1f, 0.06f); sh.rect(x0 + 3 * s, yt - rh + 1, pw - 6 * s, rh - 2); }
                icon(sh, x0 + 18 * s, yt - rh / 2, 8f * s, typeIdx(rowPoi[i].type));
            }
        }
        if (nRows * rh > ph - 32 * s) { // Scrollbalken
            float tot = nRows * rh, vis = ph - 32 * s, bh2 = vis * vis / tot, by2 = top - bh2 - (vis - bh2) * (listScroll / (tot - vis));
            sh.setColor(1f, 1f, 1f, 0.35f); sh.rect(x0 + pw - 5 * s, by2, 3 * s, bh2);
        }
    }

    private float scaleLen = 100f;

    private void drawListText(float W, float H, float s) {
        float pw = lpW(s), ph = lpH(), x0 = (W - pw) / 2, y0 = (H - ph) / 2, rh = rowH(s), top = y0 + ph - 26 * s;
        float th = hud.textHeight(0.6f), th2 = hud.textHeight(0.5f);
        hud.drawText("ZIELE: TIPPEN = ROUTE", W / 2, y0 + ph - 5 * s, 0.6f, tc.set(1f, 0.9f, 0.4f, 1f), 1);
        for (int i = 0; i < nRows; i++) {
            float yt = top + listScroll - i * rh;
            if (yt > top + 0.5f || yt - rh < y0 + 4 * s) continue;
            if (rowKind[i] < 0) {
                hud.drawText(GROUP_NAMES[-1 - rowKind[i]], x0 + 10 * s, yt - rh / 2 + th2 / 2, 0.55f, tc.set(1f, 1f, 1f, 1f), 0);
            } else {
                CityMap.PointOfInterest p = rowPoi[i];
                hud.drawText(p.name, x0 + 32 * s, yt - rh / 2 + th / 2, 0.6f, tc.set(1f, 1f, 1f, 1f), 0);
                Navigator.fmtDist(sb2, rowDist[i]);
                hud.drawText(sb2.toString(), x0 + pw - 12 * s, yt - rh / 2 + th2 / 2, 0.5f, tc.set(1f, 0.9f, 0.4f, 1f), 2);
            }
        }
    }

    private void drawUiText(GameWorld w, Navigator nav, float W, float H, float s) {
        float th = hud.textHeight(0.5f);
        float row = reihe(th, H, s);
        float lx = 8 * s, ly = H - 8 * s;
        int li = 0;
        if (filter != 0) for (int i = 0; i < NT; i++) if (shown(i)) {
            hud.drawText(NAMES[i], lx + 22 * s, ly - 4 * s - li * row - row / 2 + th / 2, 0.5f, tc.set(1f, 1f, 1f, 1f), 0); li++;
        }
        if (filter == OEV) for (int i = 1; i < 6; i++) hud.drawText(ch.blockcity.verkehr.Netzplan.LANG[i == 5 ? 6 : i], lx + 22 * s, ly - 6 * s - (i - 1) * 17 * s, .5f, tc.set(1, 1, 1, 1), 0);
        sb.setLength(0);
        sb.append((int) scaleLen).append(" M");
        hud.drawText(sb.toString(), 8 * s, 10 * s + 3 * s + 4 * s + hud.textHeight(0.5f), 0.5f, tc.set(1f, 1f, 1f, 1f), 0);
        for (int i = 0; i < nb; i++) {
            float ts = bty[i] == 2 ? 0.5f : (bty[i] == 3 ? 0.55f : (bw[i] < 40 * s ? 0.9f : 0.6f));
            if (bty[i] == 4) while (ts > .35f && hud.textWidth(bl[i], ts) > bw[i] - 6 * s) ts -= .03f;
            float t = hud.textHeight(ts);
            tc.set(1f, 1f, 1f, ben[i] ? 1f : 0.5f);
            if (bty[i] == 3 && bid[i] - B_F0 == filter) tc.set(0.1f, 0.08f, 0f, 1f);
            hud.drawText(bl[i], bx[i] + bw[i] / 2, by[i] + bh[i] / 2 + t / 2, ts, tc, 1);
        }
        if (goalsOpen) { drawListText(W, H, s); return; }
        if (freund == null && zielDa(nav)) {
            hud.drawText(zName.toUpperCase(java.util.Locale.ROOT), cardX + 36 * s, cardY + cardH - 10 * s, 0.7f, tc.set(1f, 1f, 1f, 1f), 0);
            float dx = zX - w.player.pos.x, dz = zZ - w.player.pos.z; Navigator.fmtDist(sb2, (float) Math.sqrt(dx * dx + dz * dz)); hud.drawText(sb2.toString(), cardX + cardW - 8 * s, cardY + cardH - 10 * s, 0.7f, tc.set(1f, 0.9f, 0.4f, 1f), 2);
            if (kette(w)) { var np = ch.blockcity.verkehr.Netzplan.get(w); boolean reist = sel == null && np.bei >= 0; ch.blockcity.verkehr.Netzplan.kette(hud, reist ? np.reise : weg, reist ? np.bei : -1, cardX + cardW / 2, cardY + 48 * s, 16 * s, cardW - 16 * s); }
        }
        else if (freund != null) {
            hud.drawText(freund.name, cardX + 38 * s, cardY + cardH - 9 * s, 0.7f, freund.farbe, 0);
            Navigator.fmtDist(sb2, (float) Math.hypot(freund.pos.x - w.player.pos.x, freund.pos.z - w.player.pos.z));
            hud.drawText(sb2.toString(), cardX + 38 * s, cardY + 17 * s, 0.5f, tc.set(1f, 0.9f, 0.4f, 1f), 0);
        }
        float hy = H - 8 * s - 28 * s - 8 * s;
        if (!zielDa(nav)) {
            { String hin = netz() != null ? "TIPPE DEIN ZIEL AN.  LANGE DRÜCKEN: DEN ANDEREN ZEIGEN" : "TIPPE DEIN ZIEL AN"; float gr = .8f, hb = hud.textWidth(hin, gr) + 20 * s; hud.box(W / 2 - hb / 2, 12 * s, hb, 26 * s, .05f, .07f, .1f, .8f); hud.drawText(hin, W / 2, 25 * s + hud.textHeight(gr) / 2, gr, tc.set(1, .9f, .4f, 1), 1); }
        }
    }

    /** GPS-Anzeige unter der Minimap (Ziel + Distanz + Loeschen-Knopf), nur mit aktivem Ziel. */
    private void drawGpsInfo(GameWorld w) {
        touch.clearHitW = 0f;
        Navigator nav = Navigator.get(w);
        if (touch.clearTap) {
            touch.clearTap = false;
            if (nav != null && nav.active) nav.clearTarget(w);
        }
        if (hud.hideHud || hud.miniSize <= 0f) return;
        if (nav == null || !nav.active) return;
        float s = hud.scale;
        Navigator.fmtDist(sb2, nav.remaining > 0 ? nav.remaining : nav.direct);
        float bh2 = 24 * s, y = hud.miniY - 4 * s, xw = bh2;
        float bw2 = hud.miniSize - xw - 3 * s;
        hud.box(hud.miniX, y - bh2, bw2, bh2, .05f, .07f, .1f, .8f);
        hud.drawText(nav.isWp ? "ZIEL" : "AUFTRAG", hud.miniX + 3 * s, y - 3 * s, 0.45f, tc.set(1f, 0.9f, 0.4f, 1f), 0);
        hud.drawText(sb2.toString(), hud.miniX + bw2 - 3 * s, y - bh2 + 3 * s + hud.textHeight(0.65f), 0.65f, tc.set(1f, 1f, 1f, 1f), 2);
        float xx = hud.miniX + bw2 + 3 * s, yy = y - bh2;
        hud.box(xx, yy, xw, bh2, 0.75f, 0.15f, 0.15f, 0.95f);
        hud.drawText("X", xx + xw / 2, yy + bh2 / 2 + hud.textHeight(0.8f) / 2, 0.8f, tc.set(1f, 1f, 1f, 1f), 1);
        touch.clearHitX = xx - 4 * s; touch.clearHitY = yy - 4 * s; touch.clearHitW = xw + 8 * s; touch.clearHitH = bh2 + 8 * s;
    }

    // ---------------- Debug (Szenarien) ----------------
    public void debugOpen(boolean on) { hud.showBigMap = on; }
    public void debugZoom(float z) { zoom = clampZoom(z); }
    public void debugCenter(float wxm, float wzm) { cx = wxm / CityMap.CELL; cz = wzm / CityMap.CELL; clampCenter(); }
    public void debugGoals(boolean on) { goalsOpen = on; if (on) buildGoals(gs.world); }
    public void debugZiel(float x, float z) { Navigator n = Navigator.get(gs.world); n.setWaypoint(x, z, "Wegpunkt"); n.refresh(gs.world); }
    /** Drückt einen Knopf und sagt, was darauf stand. 17 ÖV, 18 Taxi. */
    public void debugKnopf(int id) { zielDa(Navigator.get(gs.world)); System.out.println("[KARTE] " + zName + " | " + oevText + " | " + taxiText); onUi(id); }
    public void debugFilter(int f) { filter = f; }
    public void debugSelect(int k) { sel = k < 0 ? null : gs.world.city.pois.get(k); }
}
