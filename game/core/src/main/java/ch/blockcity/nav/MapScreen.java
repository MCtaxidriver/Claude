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

    // Legende: Typ-Index -> Name, Buchstabe, Farbe
    static final String[] NAMES = {"Waffen", "Autohaus", "Spital", "Polizei", "Kleider", "Bank", "Tankstelle", "Flughafen", "Wohnung", "Autoverwertung", "Basketball", "Bowling", "Tuning"};
    static final String[] LET = {"W", "A", "+", "P", "K", "B", "T", "F", "H", "V", "C", "L", "U"};
    static final float[][] COL = {{1f, .3f, .2f}, {.2f, .6f, 1f}, {.9f, .15f, .3f}, {.15f, .25f, .9f}, {.9f, .3f, .7f}, {.8f, .62f, .1f},
            {.95f, .8f, .1f}, {.1f, .75f, .8f}, {.3f, .72f, .35f}, {.62f, .42f, .22f}, {1f, .5f, .12f}, {.65f, .3f, .9f}, {.95f, .45f, .05f}};
    static final int NT = NAMES.length;

    static int typeIdx(String t) {
        switch (t) {
            case "weapon_shop": return 0;
            case "car_shop": return 1;
            case "hospital": return 2;
            case "police": return 3;
            case "clothes_shop": return 4;
            case "bank": return 5;
            case "gas_station": return 6;
            case "airport": return 7;
            case "home": case "property": case "garage": return 8;
            case "chop_shop": return 9;
            case "basketball": return 10;
            case "bowling": return 11;
            case "tuning_shop": return 12;
            default: return -1;
        }
    }

    private static final int B_CLOSE = 1, B_ZIN = 2, B_ZOUT = 3, B_ME = 4, B_GOALS = 5, B_DEL = 6, B_GOAL0 = 100;

    private final GameScreen gs;
    private final Hud hud;
    private final TouchControls touch;
    private final MapXf xf = new MapXf();
    private final Color tc = new Color();

    public boolean open;
    private boolean pausedByMe;
    public float cx, cz;   // Kartenmitte in Zellen
    private final float[] labR = new float[64 * 4];
    public float zoom;     // Pixel pro Zelle
    private boolean goalsOpen;
    private final CityMap.PointOfInterest[] goalPoi = new CityMap.PointOfInterest[NT];
    private final float[] goalDist = new float[NT];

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

    private float minZoom() { return Math.max(0.5f, hud.H() / CityMap.SIZE); }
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
        cx = w.player.pos.x / CityMap.CELL; cz = w.player.pos.z / CityMap.CELL;
        zoom = Math.max(minZoom(), hud.H() / 130f);
        gs.controls.mapPressed = false;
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
            startX = x; startY = y; moved = false; gestured = false; uiConsumed = false; pd = -1f;
            int id = hitUi(x, y);
            if (id != 0) { uiConsumed = true; onUi(id); }
        } else {
            gestured = true; pd = -1f;
        }
    }

    @Override
    public void drag(float x, float y, int p) {
        if (p < 0 || p >= 16 || !dn[p] || uiConsumed) { if (p >= 0 && p < 16) { px[p] = x; py[p] = y; } return; }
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
        if (nDown == 1 && !moved && !gestured && !uiConsumed) mapTap(x, y);
        dn[p] = false; nDown = Math.max(0, nDown - 1);
        pd = -1f;
        if (nDown == 0) uiConsumed = false;
    }

    private int hitUi(float x, float y) {
        for (int i = nb - 1; i >= 0; i--) {
            if (ben[i] && x >= bx[i] && x <= bx[i] + bw[i] && y >= by[i] && y <= by[i] + bh[i]) return bid[i];
        }
        if (goalsOpen) return -1; // Tippen neben das Panel: schliesst es
        return 0;
    }

    private void onUi(int id) {
        GameWorld w = gs.world;
        Navigator nav = Navigator.get(w);
        if (id == -1) { goalsOpen = false; return; }
        switch (id) {
            case B_CLOSE: if (goalsOpen) goalsOpen = false; else closeMap(w); break;
            case B_ZIN: zoomAround(hud.W() / 2, hud.H() / 2, 1.6f); break;
            case B_ZOUT: zoomAround(hud.W() / 2, hud.H() / 2, 1f / 1.6f); break;
            case B_ME: cx = w.player.pos.x / CityMap.CELL; cz = w.player.pos.z / CityMap.CELL; clampCenter(); break;
            case B_GOALS: goalsOpen = !goalsOpen; if (goalsOpen) buildGoals(w); break;
            case B_DEL: if (nav != null) { nav.clearWaypoint(); nav.refresh(w); } break;
            default:
                if (id >= B_GOAL0 && id < B_GOAL0 + NT) {
                    int i = id - B_GOAL0;
                    CityMap.PointOfInterest poi = goalPoi[i];
                    if (poi != null && nav != null) {
                        nav.setWaypoint(poi.pos.x, poi.pos.z, poi.name);
                        nav.refresh(w);
                        cx = poi.pos.x / CityMap.CELL; cz = poi.pos.z / CityMap.CELL;
                        zoom = Math.max(zoom, Math.min(maxZoom(), hud.H() / 150f));
                    }
                    goalsOpen = false;
                }
        }
    }

    private void buildGoals(GameWorld w) {
        for (int i = 0; i < NT; i++) { goalPoi[i] = null; goalDist[i] = 1e18f; }
        for (int k = 0; k < w.city.pois.size; k++) {
            CityMap.PointOfInterest p = w.city.pois.get(k);
            int t = typeIdx(p.type);
            if (t < 0) continue;
            float dx = p.pos.x - w.player.pos.x, dz = p.pos.z - w.player.pos.z, d = dx * dx + dz * dz;
            if (d < goalDist[t]) { goalDist[t] = d; goalPoi[t] = p; }
        }
        for (int i = 0; i < NT; i++) goalDist[i] = goalPoi[i] == null ? -1f : (float) Math.sqrt(goalDist[i]);
    }

    private float wx(float sx) { return (cx + (sx - hud.W() / 2) / zoom) * CityMap.CELL; }
    private float wz(float sy) { return (cz - (sy - hud.H() / 2) / zoom) * CityMap.CELL; }

    /** Tipp auf die Karte: Pin entfernen, sonst Wegpunkt setzen (rastet auf Orte ein). Auch fuer Tests. */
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
        CityMap.PointOfInterest best = null; float bd = (16 * s) * (16 * s);
        for (int k = 0; k < w.city.pois.size; k++) {
            CityMap.PointOfInterest p = w.city.pois.get(k);
            if (typeIdx(p.type) < 0) continue;
            xf.apply(p.pos.x, p.pos.z);
            float dx = xf.x - sx, dy = xf.y - sy, d = dx * dx + dy * dy;
            if (d < bd) { bd = d; best = p; }
        }
        if (best != null) nav.setWaypoint(best.pos.x, best.pos.z, best.name);
        else nav.setWaypoint(Math.max(0, Math.min(CityMap.WORLD_SIZE, wx(sx))), Math.max(0, Math.min(CityMap.WORLD_SIZE, wz(sy))), "Wegpunkt");
        nav.refresh(w);
    }

    // ---------------- Zeichnen ----------------

    private void updateXf(float W, float H) { xf.set(cx * CityMap.CELL, cz * CityMap.CELL, W / 2, H / 2, zoom / CityMap.CELL, 0f); }

    private void queueLetter(float x, float y, int t) {
        if (nlq >= lqt.length) return;
        lqx[nlq] = x; lqy[nlq] = y; lqt[nlq] = t; nlq++;
    }

    private void icon(ShapeRenderer sh, float x, float y, float r, int t) {
        sh.setColor(0f, 0f, 0f, 0.85f); sh.circle(x, y, r + Math.max(1.5f, r * 0.2f), 16);
        sh.setColor(COL[t][0], COL[t][1], COL[t][2], 1f); sh.circle(x, y, r, 16);
        queueLetter(x, y, t);
    }

    private void flushLetters(float size) {
        float th = hud.textHeight(size);
        for (int i = 0; i < nlq; i++) hud.drawText(LET[lqt[i]], lqx[i], lqy[i] + th / 2, size, tc.set(1f, 1f, 1f, 1f), 1);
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
        if (gs.controls.menuPressed) { gs.controls.menuPressed = false; if (goalsOpen) goalsOpen = false; else { closeMap(w); return; } }
        hud.hideHud = true;
        Navigator nav = Navigator.get(w);
        float W = hud.W(), H = hud.H(), s = hud.scale;
        zoom = clampZoom(zoom);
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
        float ir = Math.max(3.8f * s, Math.min(10f * s, zoom * 1.4f));
        for (int k = 0; k < w.city.pois.size; k++) {
            CityMap.PointOfInterest p = w.city.pois.get(k);
            int t = typeIdx(p.type);
            if (t < 0) continue;
            xf.apply(p.pos.x, p.pos.z);
            if (xf.x < -ir || xf.x > W + ir || xf.y < -ir || xf.y > H + ir) continue;
            icon(sh, xf.x, xf.y, ir, t);
        }
        for (int i = 0; i < hud.markers.size; i++) {
            float[] m = hud.markers.get(i);
            xf.apply(m[0], m[1]);
            sh.setColor(1f, 1f, 1f, 1f); sh.circle(xf.x, xf.y, 6.5f * s, 12);
            sh.setColor(m[2], m[3], m[4], 1f); sh.circle(xf.x, xf.y, 4.5f * s, 12);
        }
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
        flushLetters(0.5f);
        // Ortsnamen bei starkem Zoom
        if (zoom >= 4f * s / 1.8f) {
            int nlab = 0;
            for (int k = 0; k < w.city.pois.size; k++) {
                CityMap.PointOfInterest p = w.city.pois.get(k);
                if (typeIdx(p.type) < 0) continue;
                xf.apply(p.pos.x, p.pos.z);
                if (xf.x < 0 || xf.x > W || xf.y < 0 || xf.y > H) continue;
                // Namen, die sich mit einem schon gezeichneten Namen ueberlappen, weglassen
                float lw = hud.textWidth(p.name, 0.5f), lh2 = hud.textHeight(0.5f), lx0 = xf.x - lw / 2, ly0 = xf.y - ir - 3 * s - lh2;
                boolean clash = false;
                for (int q = 0; q < nlab && !clash; q++)
                    if (lx0 < labR[q * 4 + 2] && lx0 + lw > labR[q * 4] && ly0 < labR[q * 4 + 3] && ly0 + lh2 > labR[q * 4 + 1]) clash = true;
                if (clash || nlab >= 64) continue;
                labR[nlab * 4] = lx0; labR[nlab * 4 + 1] = ly0; labR[nlab * 4 + 2] = lx0 + lw; labR[nlab * 4 + 3] = ly0 + lh2; nlab++;
                hud.drawText(p.name, xf.x, xf.y - ir - 3 * s, 0.5f, tc.set(1f, 1f, 1f, 1f), 1);
            }
        }
        batch.end();

        // UI-Ebene
        nb = 0;
        layoutUi(w, nav, W, H, s);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        sh.begin(ShapeRenderer.ShapeType.Filled);
        drawUiShapes(sh, w, nav, W, H, s);
        sh.end();
        batch.begin();
        flushLetters(0.5f);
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
        btn(B_GOALS, W - gw - 8 * s, H - b - 8 * s - g - 24 * s, gw, 24 * s, "ZIELE", true, 0);
        if (nav != null && nav.hasWp) {
            float dw = 150 * s;
            btn(B_DEL, (W - dw) / 2, 10 * s, dw, 24 * s, "WEGPUNKT LÖSCHEN", true, 0);
        }
        if (goalsOpen) {
            float pw = Math.min(W * 0.84f, 330 * s), cols = 3, rows = (NT + 2) / 3;
            float cw = (pw - (cols + 1) * g) / cols, ch = 26 * s;
            float ph = rows * (ch + g) + g + 20 * s;
            float x0 = (W - pw) / 2, y0 = (H - ph) / 2;
            for (int i = 0; i < NT; i++) {
                int col = i % 3, row = i / 3;
                btn(B_GOAL0 + i, x0 + g + col * (cw + g), y0 + ph - 20 * s - g - (row + 1) * (ch + g) + g, cw, ch, NAMES[i], goalPoi[i] != null, 1);
            }
        }
    }

    private void drawUiShapes(ShapeRenderer sh, GameWorld w, Navigator nav, float W, float H, float s) {
        // Legende links
        float th = hud.textHeight(0.5f);
        float row = Math.max(th + 4 * s, 12 * s);
        float lx = 8 * s, ly = H - 8 * s, lw = 96 * s, lh = NT * row + 8 * s;
        sh.setColor(0f, 0f, 0f, 0.55f); sh.rect(lx, ly - lh, lw, lh);
        for (int i = 0; i < NT; i++) icon(sh, lx + 10 * s, ly - 4 * s - i * row - row / 2, 5f * s, i);
        // Massstab
        float mpp = CityMap.CELL / zoom; // Meter pro Pixel
        float len = 100; float[] opts = {50, 100, 200, 500, 1000, 2000};
        for (float o : opts) if (o / mpp <= W * 0.22f) len = o;
        float barPx = len / mpp;
        sh.setColor(0f, 0f, 0f, 0.6f); sh.rect(8 * s - 2, 10 * s - 2, barPx + 4, 5 * s + 4 + 12 * s);
        sh.setColor(1f, 1f, 1f, 1f); sh.rect(8 * s, 10 * s, barPx, 3 * s);
        scaleLen = len;
        // Buttons
        for (int i = 0; i < nb; i++) {
            int id = bid[i];
            if (id >= B_GOAL0) {
                if (i == 0 || bid[i - 1] < B_GOAL0) {
                    // Panel-Hintergrund einmal vor dem ersten Ziel-Knopf
                    float pw = Math.min(W * 0.84f, 330 * s), g = 6 * s, ph = ((NT + 2) / 3) * (26 * s + g) + g + 20 * s;
                    sh.setColor(0f, 0f, 0f, 0.8f); sh.rect((W - pw) / 2 - 3 * s, (H - ph) / 2 - 3 * s, pw + 6 * s, ph + 6 * s);
                    sh.setColor(0.12f, 0.16f, 0.24f, 1f); sh.rect((W - pw) / 2, (H - ph) / 2, pw, ph);
                }
            }
            float a = ben[i] ? 0.92f : 0.45f;
            if (id == B_DEL) sh.setColor(0.7f, 0.15f, 0.15f, a);
            else if (id == B_CLOSE) sh.setColor(0.65f, 0.15f, 0.15f, a);
            else sh.setColor(0.18f, 0.24f, 0.36f, a);
            sh.rect(bx[i], by[i], bw[i], bh[i]);
            sh.setColor(1f, 1f, 1f, 0.35f);
            sh.rect(bx[i], by[i] + bh[i] - 2, bw[i], 2); // Glanzkante
            if (bty[i] == 1 && id >= B_GOAL0) {
                int t = id - B_GOAL0;
                icon(sh, bx[i] + 10 * s, by[i] + bh[i] / 2, 5f * s, t);
            }
        }
    }

    private float scaleLen = 100f;

    private void drawUiText(GameWorld w, Navigator nav, float W, float H, float s) {
        float th = hud.textHeight(0.5f);
        float row = Math.max(th + 4 * s, 12 * s);
        float lx = 8 * s, ly = H - 8 * s;
        for (int i = 0; i < NT; i++)
            hud.drawText(NAMES[i], lx + 19 * s, ly - 4 * s - i * row - row / 2 + th / 2, 0.5f, tc.set(1f, 1f, 1f, 1f), 0);
        sb.setLength(0);
        sb.append((int) scaleLen).append(" M");
        hud.drawText(sb.toString(), 8 * s, 10 * s + 3 * s + 4 * s + hud.textHeight(0.5f), 0.5f, tc.set(1f, 1f, 1f, 1f), 0);
        for (int i = 0; i < nb; i++) {
            float ts = bty[i] == 2 ? 0.5f : (bw[i] < 40 * s ? 0.9f : 0.6f);
            float t = hud.textHeight(ts);
            tc.set(1f, 1f, 1f, ben[i] ? 1f : 0.5f);
            if (bid[i] >= B_GOAL0) {
                int ti = bid[i] - B_GOAL0;
                hud.drawText(bl[i], bx[i] + 19 * s, by[i] + bh[i] / 2 + t / 2 + (goalPoi[ti] != null ? 5 * s : 0), 0.5f, tc, 0);
                if (goalPoi[ti] != null) {
                    Navigator.fmtDist(sb2, goalDist[ti]);
                    hud.drawText(sb2.toString(), bx[i] + 19 * s, by[i] + bh[i] / 2 + th / 2 - 5 * s, 0.45f, tc.set(1f, 0.9f, 0.4f, 1f), 0);
                } else hud.drawText("KEINES", bx[i] + 19 * s, by[i] + bh[i] / 2 + th / 2 - 5 * s, 0.45f, tc.set(0.7f, 0.7f, 0.7f, 1f), 0);
            } else hud.drawText(bl[i], bx[i] + bw[i] / 2, by[i] + bh[i] / 2 + t / 2, ts, tc, 1);
        }
        // Kopfzeile
        if (goalsOpen) {
            float pw = Math.min(W * 0.84f, 330 * s), g = 6 * s, ph = ((NT + 2) / 3) * (26 * s + g) + g + 20 * s;
            hud.drawText("ZIEL WÄHLEN", W / 2, (H + ph) / 2 - 4 * s, 0.7f, tc.set(1f, 0.9f, 0.4f, 1f), 1);
        } else if (nav != null && nav.hasWp) {
            Navigator.fmtDist(sb2, nav.remaining > 0 ? nav.remaining : nav.direct);
            sb2.insert(0, ": ").insert(0, nav.wpName.toUpperCase());
            hud.drawText(sb2.toString(), W / 2, H - 10 * s, 0.75f, tc.set(1f, 0.9f, 0.4f, 1f), 1);
        } else {
            hud.drawText("TIPPEN: WEGPUNKT SETZEN  -  ZWEI FINGER: ZOOM", W / 2, 10 * s + 24 * s + 4 * s + hud.textHeight(0.55f), 0.55f, tc.set(0.9f, 0.9f, 0.9f, 0.9f), 1);
        }
    }

    /** GPS-Anzeige unter der Minimap (Ziel + Distanz), solange das HUD sichtbar ist. */
    private void drawGpsInfo(GameWorld w) {
        if (hud.hideHud || hud.miniSize <= 0f) return;
        Navigator nav = Navigator.get(w);
        if (nav == null || !nav.active) return;
        float s = hud.scale;
        Navigator.fmtDist(sb2, nav.remaining > 0 ? nav.remaining : nav.direct);
        float y = hud.miniY - 5 * s;
        hud.box(hud.miniX, y - hud.textHeight(0.7f) - 4 * s, hud.miniSize, hud.textHeight(0.7f) + 8 * s, 0f, 0f, 0f, 0.55f);
        hud.drawText(nav.isWp ? "WEGPUNKT" : "ZIEL", hud.miniX + 3 * s, y, 0.5f, tc.set(1f, 0.9f, 0.4f, 1f), 0);
        hud.drawText(sb2.toString(), hud.miniX + hud.miniSize - 3 * s, y, 0.7f, tc.set(1f, 1f, 1f, 1f), 2);
    }

    // ---------------- Debug (Szenarien) ----------------
    public void debugOpen(boolean on) { hud.showBigMap = on; }
    public void debugZoom(float z) { zoom = clampZoom(z); }
    public void debugCenter(float wxm, float wzm) { cx = wxm / CityMap.CELL; cz = wzm / CityMap.CELL; clampCenter(); }
    public void debugGoals(boolean on) { goalsOpen = on; if (on) buildGoals(gs.world); }
}
