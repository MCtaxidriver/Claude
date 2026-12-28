package ch.blockcity.combat;

import ch.blockcity.GameWorld;
import com.badlogic.gdx.graphics.Color;
import ch.blockcity.entity.Actor;
import ch.blockcity.input.TouchControls;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Vector3;

/**
 * HUD für den Kampf: Waffenname + Munition, Fadenkreuz, Ziel-Markierung, Treffer-Feedback, Schadens-Blitz,
 * Waffenladen-Hinweis und grosses Touch-Menü (Waffen/Munition/Weste kaufen).
 * Installation: {@code CombatHud.install(screen.hud, screen.touch)}.
 */
public class CombatHud implements Hud.Overlay {
    @Override public boolean zeigtImAll() { return !touch.film && !touch.kino && !touch.schwebt; }
    private String geldStr; private final StringBuilder geldTmp = new StringBuilder(24);
    private int geldShown;
    private final TouchControls touch;
    private final Vector3 tmp = new Vector3();
    private final StringBuilder sb = new StringBuilder(48);
    private String ammoText = "";
    private int lastClip = -1, lastReserve = -1, lastWeapon = -1;
    // Menü-Layout (Pixel, y nach oben), wird beim Zeichnen berechnet
    private float px, py, pw, ph, cw, chh, gx, gy, closeX, closeY, closeR;
    private static final int NW = Weapon.ALL.length - 1, NCELL = NW + 2;
    private static final int COLS = 3, ROWS = 2;
    /** Zellen des offenen Ladens: Waffen-IDs, dann -1 = Schutzweste, -2 = Erste Hilfe. */
    private final int[] cells = new int[8];
    private int ncell;

    private void buildCells(WeaponSystem ws) {
        int[] st = WeaponShops.stock(ws.shopOpen.name);
        ncell = 0;
        for (int id : st) cells[ncell++] = id;
        cells[ncell++] = -2; // Schutzweste gibt es nicht mehr
    }

    private CombatHud(TouchControls touch) { this.touch = touch; }

    public static void install(Hud hud, TouchControls touch) {
        hud.overlays.add(new CombatHud(touch));
    }

    private boolean onMenuTouch(float x, float y) {
        WeaponSystem ws = lastWs;
        if (ws == null || ws.shopOpen == null) return false;
        float dx = x - closeX, dy = y - closeY;
        if (dx * dx + dy * dy < closeR * closeR * 1.4f) { ws.closeShop(); return true; }
        // Sortiment des Ladens + Erste Hilfe
        buildCells(ws);
        for (int i = 0; i < ncell; i++) {
            float bx = px + gx + (i % COLS) * (cw + gx), by = py + ph - 90f * s() - gy - chh - (i / COLS) * (chh + gy);
            if (x >= bx && x <= bx + cw && y >= by && y <= by + chh) {
                int id = cells[i];
                if (id == -1) ws.buyArmor(); else if (id == -2) ws.buyMedkit(); else ws.buy(id, true);
                return true;
            }
        }
        if (x < px || x > px + pw || y < py || y > py + ph) { ws.closeShop(); }
        return true; // Menü schluckt alle Touches
    }

    public static void fernrohr(GameWorld w, ShapeRenderer sh, float W, float H, float s) { WeaponSystem ws = WeaponSystem.get(w); if (ws != null && ws.fernrohr() && ws.crosshair && w.player.vehicle == null && !w.player.dead) fernrohr(sh, W, H, s, ws); }
    /** Zielfernrohr: runder Ausschnitt, feines Kreuz mit Strichen und roter Punkt, sobald jemand im Kreuz steht. */
    private static void fernrohr(ShapeRenderer sh, float W, float H, float s, WeaponSystem ws) {
        float cx = W * WeaponSystem.CROSS_X, cy = H * WeaponSystem.CROSS_Y, r = H * .42f; int n = 64;
        sh.setColor(.015f, .02f, .025f, .97f); sh.rect(0, 0, cx - r, H); sh.rect(cx + r, 0, W - cx - r, H); sh.rect(cx - r, cy + r, 2 * r, H - cy - r); sh.rect(cx - r, 0, 2 * r, cy - r);
        for (int i = 0; i < n; i++) { // Ecken zwischen Quadrat und Kreis füllen
            float a = i * com.badlogic.gdx.math.MathUtils.PI2 / n, b = (i + 1) * com.badlogic.gdx.math.MathUtils.PI2 / n, ax = cx + r * com.badlogic.gdx.math.MathUtils.cos(a), ay = cy + r * com.badlogic.gdx.math.MathUtils.sin(a), bx = cx + r * com.badlogic.gdx.math.MathUtils.cos(b), by = cy + r * com.badlogic.gdx.math.MathUtils.sin(b), m = (a + b) / 2;
            float ex = cx + Math.signum(com.badlogic.gdx.math.MathUtils.cos(m)) * r, ey = cy + Math.signum(com.badlogic.gdx.math.MathUtils.sin(m)) * r; sh.triangle(ax, ay, bx, by, ex, ey);
            sh.setColor(.12f, .14f, .16f, 1); sh.rectLine(ax, ay, bx, by, 5 * s); sh.setColor(.015f, .02f, .025f, .97f);
        }
        boolean z = ws.target != null; sh.setColor(0, 0, 0, .8f); float d = 1.3f * s, l = 14 * s; sh.rect(cx - r, cy - d / 2, r - l, d); sh.rect(cx + l, cy - d / 2, r - l, d); sh.rect(cx - d / 2, cy - r, d, r - l); sh.rect(cx - d / 2, cy + l, d, r - l);
        for (int i = 1; i < 7; i++) { float q = l + i * (r - l) / 7, t = (i % 2 == 0 ? 6 : 4) * s; sh.rect(cx - q, cy - t, d, 2 * t); sh.rect(cx + q, cy - t, d, 2 * t); sh.rect(cx - t, cy - q, 2 * t, d); }
        sh.rect(cx - r, cy - 2.5f * s, r * .4f, 5 * s); sh.rect(cx + r * .6f, cy - 2.5f * s, r * .4f, 5 * s); sh.rect(cx - 2.5f * s, cy - r, 5 * s, r * .4f);
        sh.setColor(1, z ? .15f : .35f, z ? .1f : .3f, z ? 1 : .6f); sh.circle(cx, cy, (z ? 3.2f : 2) * s, 12);
        if (ws.hitMarker > 0 || ws.hitMarkerKill > 0) { if (ws.hitMarkerKill > 0) sh.setColor(1f, 0.15f, 0.1f, 1f); else sh.setColor(1f, 1f, 1f, 1f); float g = 20 * s; for (int i = -1; i <= 1; i += 2) for (int k = -1; k <= 1; k += 2) sh.rectLine(cx + i * g, cy + k * g, cx + i * g * .5f, cy + k * g * .5f, 2.6f * s); }
    }

    private static final Color RED = new Color();
    private WeaponSystem lastWs;
    private final TouchControls.MenuTouchHandler handler = this::onMenuTouch;
    private float sc = 1f;
    private float s() { return sc; }

    private String upName = "";
    private static final String[] UP_NAMES = new String[Weapon.ALL.length];
    static { for (int i = 0; i < UP_NAMES.length; i++) UP_NAMES[i] = Weapon.ALL[i].name.toUpperCase(java.util.Locale.ROOT); }
    @Override
    public void draw(GameWorld w, Hud hud) {
        WeaponSystem ws = WeaponSystem.get(w);
        if (ws == null) return;
        sc = hud.scale;
        lastWs = ws; if (touch.fahrt && ws.shopOpen == null) return; // im Zug und auf der Fähre brauche ich keine Waffenanzeige
        float W = hud.W(), H = hud.H(), s = hud.scale;
        if (ws.shopOpen != null) {
            touch.menuHandler = handler;
            if (w.controls.menuPressed) { w.controls.menuPressed = false; ws.closeShop(); }
        } else if (touch.menuHandler == handler) {
            touch.menuHandler = null;
        }
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        ShapeRenderer sh = hud.shapes;
        Weapon wpn = ws.weapon();
        // Zielmodus endet bei Pause/Handy/Karte/Shop
        if (w.paused || hud.showBigMap || ws.shopOpen != null || hud.hideHud) ws.aimMode = false;
        ch.blockcity.input.TouchControls.TouchButton ab = touch.get("aim");
        if (ab != null) ab.visible = !hud.hideHud && ws.shopOpen == null && !w.player.dead;
        ch.blockcity.input.TouchControls.TouchButton fb = touch.get("fire");
        if (fb != null) fb.visible = !hud.hideHud && ws.shopOpen == null;
        boolean panel = !hud.hideHud && ws.shopOpen == null && !w.player.dead && !w.paused && (w.player.vehicle == null || touch.mitfahrt);
        String[] pn = {"wprev", "wnext", "wammo"};
        for (String id : pn) { ch.blockcity.input.TouchControls.TouchButton pb = touch.get(id); if (pb != null) pb.visible = panel; }

        // Schadens-Blitz (Ränder rot)
        if (ws.damageFlash > 0.01f) {
            float a = ws.damageFlash * 0.45f, e = 40f * s;
            sh.begin(ShapeRenderer.ShapeType.Filled);
            sh.setColor(0.9f, 0f, 0f, a);
            sh.rect(0, 0, W, e); sh.rect(0, H - e, W, e); sh.rect(0, e, e, H - 2 * e); sh.rect(W - e, e, e, H - 2 * e);
            sh.end();
        }

        lebensbalken(w, hud, sh, s);

        if (panel) { // Waffenfeld: Kasten mit Waffen-Piktogramm (Lauf in Waffenfarbe)
            ch.blockcity.input.TouchControls.TouchButton pb = touch.get("wammo");
            sh.begin(ShapeRenderer.ShapeType.Filled);
            sh.setColor(0, 0, 0, pb.held ? 0.7f : 0.5f); sh.rect(pb.x - pb.rw, pb.y - pb.rh, pb.rw * 2f, pb.rh * 2f);
            sh.setColor(Math.min(1f, wpn.r + 0.35f), Math.min(1f, wpn.g + 0.35f), Math.min(1f, wpn.b + 0.35f), 1f);
            float gl = Math.min(pb.rw * 1.6f, (6f + wpn.length * 26f) * s), gy = pb.y + pb.rh * 0.35f;
            sh.rect(pb.x - gl / 2, gy, gl, 4 * s); sh.rect(pb.x - gl * 0.25f, gy - 6 * s, 3.5f * s, 7 * s);
            sh.end();
        }
        boolean live = !w.player.dead && w.player.vehicle == null || w.player.vehicle != null && ws.crosshair;
        if (live && ws.shopOpen == null) {
            sh.begin(ShapeRenderer.ShapeType.Filled);
            // Fadenkreuz: fest auf dem Bildschirm (leicht ueber der Mitte)
            if (ws.fernrohr() && ws.crosshair && w.player.vehicle == null) { }
            else if (ws.crosshair) {
                float cx = W * WeaponSystem.CROSS_X, cy = H * WeaponSystem.CROSS_Y;
                float g = (ws.firing ? 10f : 6f) * s, l = 8f * s, th = 1.8f * s;
                boolean onT = ws.target != null;
                sh.setColor(0f, 0f, 0f, 0.45f);
                sh.rect(cx - g - l - 1, cy - th / 2 - 1, l + 2, th + 2); sh.rect(cx + g - 1, cy - th / 2 - 1, l + 2, th + 2);
                sh.rect(cx - th / 2 - 1, cy - g - l - 1, th + 2, l + 2); sh.rect(cx - th / 2 - 1, cy + g - 1, th + 2, l + 2);
                sh.setColor(1f, onT ? 0.3f : 1f, onT ? 0.3f : 1f, 0.95f);
                sh.rect(cx - g - l, cy - th / 2, l, th); sh.rect(cx + g, cy - th / 2, l, th);
                sh.rect(cx - th / 2, cy - g - l, th, l); sh.rect(cx - th / 2, cy + g, th, l);
                sh.rect(cx - th / 2, cy - th / 2, th, th);
                // Treffer-Markierung
                if (ws.hitMarker > 0 || ws.hitMarkerKill > 0) {
                    if (ws.hitMarkerKill > 0) sh.setColor(1f, 0.15f, 0.1f, 1f); else sh.setColor(1f, 1f, 1f, 1f);
                    float d = 13f * s;
                    sh.rectLine(cx - d, cy - d, cx - d * 0.45f, cy - d * 0.45f, th * 1.5f);
                    sh.rectLine(cx + d, cy - d, cx + d * 0.45f, cy - d * 0.45f, th * 1.5f);
                    sh.rectLine(cx - d, cy + d, cx - d * 0.45f, cy + d * 0.45f, th * 1.5f);
                    sh.rectLine(cx + d, cy + d, cx + d * 0.45f, cy + d * 0.45f, th * 1.5f);
                }
            }
            // Nachlade-Balken
            if (ws.reloading && touch.get("wammo").visible) {
                ch.blockcity.input.TouchControls.TouchButton pnl = touch.get("wammo");
                float bw = pnl.rw * 2f, bx = pnl.x - pnl.rw, by = pnl.y - pnl.rh - 8 * s;
                sh.setColor(0, 0, 0, 0.55f); sh.rect(bx - 2, by - 2, bw + 4, 8 * s);
                sh.setColor(1f, 0.8f, 0.2f, 0.95f); sh.rect(bx, by, bw * ws.reloadProgress(), 4 * s);
            }
            sh.end();
        }

        // Waffe + Munition (rechts oben unter den Sternen)
        if (ws.shopOpen == null && !w.player.dead) {
            if (ws.current != lastWeapon || ws.clip[ws.current] != lastClip || ws.reserve[ws.current] != lastReserve) {
                lastWeapon = ws.current; lastClip = ws.clip[ws.current]; lastReserve = ws.reserve[ws.current];
                sb.setLength(0);
                if (wpn.usesAmmo()) sb.append(lastClip).append("/").append(lastReserve);
                ammoText = sb.toString();
                upName = wpn.shortName;
            }
            hud.batch.begin();
            int kombo = ws.kombo();
            if (kombo > 1 && w.player.vehicle == null) hud.drawText("KOMBO " + kombo, W * WeaponSystem.CROSS_X, H * WeaponSystem.CROSS_Y + 48 * s, 0.9f, hud.tmpColor.set(1f, 0.85f, 0.3f, 0.95f), 1);
            if (panel) {
                ch.blockcity.input.TouchControls.TouchButton pb = touch.get("wammo");
                hud.drawText(upName, pb.x, pb.y + pb.rh - 5 * s, 0.6f, hud.tmpColor.set(1f, 1f, 1f, 0.95f), 1);
                if (wpn.usesAmmo()) {
                    if (lastClip + lastReserve == 0) hud.tmpColor.set(1f, 0.4f, 0.3f, 1f); else if (ws.reloading) hud.tmpColor.set(0.6f, 0.8f, 1f, 1f); else hud.tmpColor.set(1f, 0.9f, 0.4f, 1f);
                    hud.drawText(ws.reloading ? "LÄDT" : ammoText, pb.x, pb.y - pb.rh * 0.1f + 0f, 0.8f, hud.tmpColor, 1);
                }
            }
            hud.batch.end();
        }

        if (ws.shopOpen != null) drawShop(w, hud, ws);
    }

    private void drawShop(GameWorld w, Hud hud, WeaponSystem ws) {
        buildCells(ws);
        float W = hud.W(), H = hud.H(), s = hud.scale;
        pw = W * 0.86f; ph = H * 0.9f; px = (W - pw) / 2; py = (H - ph) / 2;
        gx = 10f * s; gy = 10f * s;
        cw = (pw - gx * (COLS + 1)) / COLS;
        chh = (ph - 90f * s - gy * (ROWS + 1)) / ROWS;
        closeR = 26f * s; closeX = px + pw - closeR - 8 * s; closeY = py + ph - closeR - 8 * s;
        ShapeRenderer sh = hud.shapes;
        sh.begin(ShapeRenderer.ShapeType.Filled);
        sh.setColor(0, 0, 0, 0.6f); sh.rect(0, 0, W, H);
        sh.setColor(0.12f, 0.13f, 0.16f, 0.97f); sh.rect(px, py, pw, ph);
        sh.setColor(0.8f, 0.2f, 0.15f, 1f); sh.rect(px, py + ph - 6 * s, pw, 6 * s);
        for (int i = 0; i < ncell; i++) {
            float bx = px + gx + (i % COLS) * (cw + gx), by = py + ph - 90f * s - gy - chh - (i / COLS) * (chh + gy);
            int id = cells[i];
            boolean armor = id < 0;
            boolean owned = !armor && ws.owned[id];
            boolean afford = w.money >= cost(ws, id);
            if (owned) sh.setColor(0.18f, 0.34f, 0.22f, 1f); else if (afford) sh.setColor(0.22f, 0.26f, 0.34f, 1f); else sh.setColor(0.2f, 0.2f, 0.22f, 1f);
            sh.rect(bx, by, cw, chh);
            if (!armor) { Weapon wp = Weapon.get(id); sh.setColor(wp.r, wp.g, wp.b, 1f); }
            else if (id == -2) sh.setColor(1f, 0.35f, 0.35f, 1f); else sh.setColor(0.3f, 0.6f, 1f, 1f);
            sh.rect(bx, by, 6 * s, chh);
        }
        sh.setColor(0.75f, 0.2f, 0.2f, 1f); sh.circle(closeX, closeY, closeR, 24);
        sh.setColor(1, 1, 1, 1);
        sh.rectLine(closeX - closeR * 0.45f, closeY - closeR * 0.45f, closeX + closeR * 0.45f, closeY + closeR * 0.45f, 3 * s);
        sh.rectLine(closeX - closeR * 0.45f, closeY + closeR * 0.45f, closeX + closeR * 0.45f, closeY - closeR * 0.45f, 3 * s);
        sh.end();

        hud.batch.begin();
        Color tc = hud.tmpColor;
        if (ws.shopOpen != titleFor) { titleFor = ws.shopOpen; title = ws.shopOpen.name.toUpperCase(java.util.Locale.ROOT); }
        hud.drawText(title, px + 16 * s, py + ph - 14 * s, 1.3f, tc.set(1f, 1f, 1f, 1f), 0);
        if (w.money != geldShown || geldStr == null) { geldShown = w.money; Hud.fmtMoney(geldTmp, w.money); geldStr = "DEIN GELD: " + geldTmp; }
        hud.drawText(geldStr, px + 16 * s, py + ph - 14 * s - hud.textHeight(1.3f) - 8 * s, 0.8f, tc.set(0.4f, 1f, 0.45f, 1f), 0);
        float l1 = hud.textHeight(0.9f) + 10 * s, lh = hud.textHeight(0.75f) + 8 * s;
        for (int i = 0; i < ncell; i++) {
            float bx = px + gx + (i % COLS) * (cw + gx) + 14 * s, by = py + ph - 90f * s - gy - (i / COLS) * (chh + gy) - 10 * s;
            int id = cells[i];
            boolean arm = id < 0;
            Weapon wp = arm ? null : Weapon.get(id);
            boolean owned = !arm && ws.owned[id];
            int cost = cost(ws, id);
            boolean afford = w.money >= cost;
            boolean full = id == -1 ? w.player.armor >= 99f : id == -2 && w.player.health >= w.player.maxHealth - 0.5f;
            boolean noAmmo = owned && !wp.usesAmmo();
            hud.drawText(id == -1 ? "SCHUTZWESTE" : id == -2 ? "ERSTE HILFE" : UP_NAMES[id], bx, by, 0.9f, tc.set(1f, 1f, 1f, 1f), 0);
            String l2, l3; Color c2, c3;
            if (full || noAmmo) { l2 = id == -2 ? "VOLL GESUND" : "GEKAUFT"; c2 = tc.set(1f, 0.85f, 0.25f, 1f); l3 = null; c3 = null; }
            else {
                l2 = arm ? (id == -2 ? "HEILEN CHF " : "KAUFEN CHF ") + cost : owned ? "MUNITION +" + wp.ammoPack + " CHF " + cost : "KAUFEN CHF " + cost;
                c2 = afford ? tc.set(1f, 0.95f, 0.6f, 1f) : tc.set(0.6f, 0.6f, 0.6f, 1f);
                l3 = !afford ? "FEHLT CHF " + (cost - w.money) : owned ? "IM BESITZ: " + ws.totalAmmo(wp.id) + " SCHUSS" : arm ? null : wp.usesAmmo() ? "+" + wp.ammoPack + " SCHUSS" : null;
                c3 = !afford ? RED.set(1f, 0.5f, 0.45f, 1f) : null;
            }
            hud.drawText(l2, bx, by - l1, 0.75f, c2, 0);
            if (l3 != null) hud.drawText(l3, bx, by - l1 - lh, 0.7f, c3 != null ? c3 : tc.set(0.8f, 0.85f, 0.8f, 1f), 0);
        }
        hud.batch.end();
    }

    /** Balken über allen, die ich vor Kurzem getroffen habe. So sehe ich, dass Treffer zählen. */
    private void lebensbalken(GameWorld w, Hud hud, ShapeRenderer sh, float s) {
        if (hud.hideHud || w.player.dead) return;
        float dt = w.paused ? 0 : Gdx.graphics.getDeltaTime();
        com.badlogic.gdx.graphics.PerspectiveCamera cam = w.camera.cam;
        boolean offen = false;
        for (int i = 0, n = w.npcs.size; i < n; i++) {
            ch.blockcity.entity.Character c = w.npcs.get(i);
            if (c.balkenZeit <= 0 || c.dead || c.removed || c.vehicle != null) continue;
            c.balkenZeit -= dt;
            tmp.set(c.pos).add(0, c.knockdownTimer > 0 ? 0.9f : 2.15f, 0);
            float dx = tmp.x - cam.position.x, dy = tmp.y - cam.position.y, dz = tmp.z - cam.position.z;
            float tief = dx * cam.direction.x + dy * cam.direction.y + dz * cam.direction.z;
            if (tief < 0.4f || tief > 90f) continue;
            cam.project(tmp, 0, 0, hud.W(), hud.H());
            if (!offen) { offen = true; sh.begin(ShapeRenderer.ShapeType.Filled); }
            float a = Math.min(1f, c.balkenZeit * 2f), k = Math.max(0f, Math.min(1f, c.health / Math.max(1f, c.maxHealth)));
            float b = Math.max(26f, Math.min(80f, 320f / tief)) * s, h = 6f * s, x = tmp.x - b / 2;
            sh.setColor(0f, 0f, 0f, 0.65f * a); sh.rect(x - 2 * s, tmp.y - 2 * s, b + 4 * s, h + 4 * s);
            sh.setColor(k > 0.5f ? 0.35f + (1 - k) * 1.2f : 0.95f, k > 0.5f ? 0.85f : 0.25f + k, 0.2f, a); sh.rect(x, tmp.y, b * k, h);
        }
        if (offen) sh.end();
    }

    private Object titleFor;
    private String title = "";

    /** Ladenpreis einer Zelle (Waffe, Munition, Weste, Erste Hilfe). */
    private static int cost(WeaponSystem ws, int id) {
        if (id == -1) return WeaponSystem.ARMOR_PRICE;
        if (id == -2) return WeaponSystem.MEDKIT_PRICE;
        Weapon wp = Weapon.get(id);
        return WeaponShops.shopPrice(ws.owned[id] ? wp.ammoPrice : wp.price);
    }
}
