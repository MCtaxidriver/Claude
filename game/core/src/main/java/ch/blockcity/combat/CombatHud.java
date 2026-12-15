package ch.blockcity.combat;

import ch.blockcity.GameWorld;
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
    private final TouchControls touch;
    private final Vector3 tmp = new Vector3();
    private final StringBuilder sb = new StringBuilder(48);
    private String ammoText = "";
    private int lastClip = -1, lastReserve = -1, lastWeapon = -1;
    // Menü-Layout (Pixel, y nach oben), wird beim Zeichnen berechnet
    private float px, py, pw, ph, cw, chh, gx, gy, closeX, closeY, closeR;
    private static final int COLS = 3, ROWS = 3;

    private CombatHud(TouchControls touch) { this.touch = touch; }

    public static void install(Hud hud, TouchControls touch) {
        hud.overlays.add(new CombatHud(touch));
    }

    private boolean onMenuTouch(float x, float y) {
        WeaponSystem ws = lastWs;
        if (ws == null || ws.shopOpen == null) return false;
        float dx = x - closeX, dy = y - closeY;
        if (dx * dx + dy * dy < closeR * closeR * 1.4f) { ws.closeShop(); return true; }
        // 8 Waffen (BAT..GRENADE) + Weste
        for (int i = 0; i < COLS * ROWS; i++) {
            float bx = px + gx + (i % COLS) * (cw + gx), by = py + ph - 90f * s() - gy - chh - (i / COLS) * (chh + gy);
            if (x >= bx && x <= bx + cw && y >= by && y <= by + chh) {
                if (i == 8) ws.buyArmor(); else ws.buy(Weapon.BAT + i);
                return true;
            }
        }
        if (x < px || x > px + pw || y < py || y > py + ph) { ws.closeShop(); }
        return true; // Menü schluckt alle Touches
    }

    private WeaponSystem lastWs;
    private final TouchControls.MenuTouchHandler handler = this::onMenuTouch;
    private float sc = 1f;
    private float s() { return sc; }

    @Override
    public void draw(GameWorld w, Hud hud) {
        WeaponSystem ws = WeaponSystem.get(w);
        if (ws == null) return;
        sc = hud.scale;
        lastWs = ws;
        float W = hud.W(), H = hud.H(), s = hud.scale;
        if (ws.shopOpen != null) {
            touch.menuHandler = handler;
            if (w.controls.menuPressed) ws.closeShop();
        } else if (touch.menuHandler == handler) {
            touch.menuHandler = null;
        }
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        ShapeRenderer sh = hud.shapes;
        Weapon wpn = ws.weapon();

        // Schadens-Blitz (Ränder rot)
        if (ws.damageFlash > 0.01f) {
            float a = ws.damageFlash * 0.45f, e = 40f * s;
            sh.begin(ShapeRenderer.ShapeType.Filled);
            sh.setColor(0.9f, 0f, 0f, a);
            sh.rect(0, 0, W, e); sh.rect(0, H - e, W, e); sh.rect(0, e, e, H - 2 * e); sh.rect(W - e, e, e, H - 2 * e);
            sh.end();
        }

        boolean live = !w.player.dead && w.player.vehicle == null || w.player.vehicle != null && ws.crosshair;
        if (live && ws.shopOpen == null) {
            sh.begin(ShapeRenderer.ShapeType.Filled);
            // Ziel-Markierung
            Actor t = ws.target;
            if (t != null && !t.dead) {
                tmp.set(t.pos).add(0, 2.1f, 0);
                w.camera.cam.project(tmp);
                if (tmp.z < 1f && tmp.x > 0 && tmp.x < W && tmp.y > 0 && tmp.y < H) {
                    float m = 7f * s;
                    sh.setColor(1f, 0.2f, 0.15f, 0.9f);
                    sh.triangle(tmp.x - m, tmp.y + m, tmp.x + m, tmp.y + m, tmp.x, tmp.y);
                }
            }
            // Fadenkreuz
            if (ws.crosshair) {
                tmp.set(ws.aimPoint);
                w.camera.cam.project(tmp);
                if (tmp.z < 1f) {
                    float cx = tmp.x, cy = tmp.y, g = (ws.firing ? 9f : 6f) * s, l = 7f * s, th = 1.6f * s;
                    sh.setColor(1f, ws.target != null ? 0.3f : 1f, ws.target != null ? 0.3f : 1f, 0.9f);
                    sh.rect(cx - g - l, cy - th / 2, l, th); sh.rect(cx + g, cy - th / 2, l, th);
                    sh.rect(cx - th / 2, cy - g - l, th, l); sh.rect(cx - th / 2, cy + g, th, l);
                    // Treffer-Markierung
                    if (ws.hitMarker > 0 || ws.hitMarkerKill > 0) {
                        if (ws.hitMarkerKill > 0) sh.setColor(1f, 0.15f, 0.1f, 1f); else sh.setColor(1f, 1f, 1f, 1f);
                        float d = 12f * s;
                        sh.rectLine(cx - d, cy - d, cx - d * 0.45f, cy - d * 0.45f, th * 1.5f);
                        sh.rectLine(cx + d, cy - d, cx + d * 0.45f, cy - d * 0.45f, th * 1.5f);
                        sh.rectLine(cx - d, cy + d, cx - d * 0.45f, cy + d * 0.45f, th * 1.5f);
                        sh.rectLine(cx + d, cy + d, cx + d * 0.45f, cy + d * 0.45f, th * 1.5f);
                    }
                }
            }
            // Nachlade-Balken
            if (ws.reloading) {
                float bw = 90f * s, bx = W - 10 * s - bw, by = H - 96 * s;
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
                if (wpn.usesAmmo()) sb.append(lastClip).append(" / ").append(lastReserve);
                ammoText = sb.toString();
            }
            hud.batch.begin();
            hud.font.setColor(1f, 1f, 1f, 0.95f);
            // Nicht im Titel/Menue und nicht in Flugzeugen/Booten (dort kann man nicht schiessen)
            ch.blockcity.entity.Vehicle pv = w.player.vehicle;
            boolean showLabel = !w.paused && !(pv != null && (pv.isAircraft() || pv instanceof ch.blockcity.boats.Boat));
            if (showLabel) hud.text(wpn.name, W - 10 * s, H - 62 * s, true);
            if (showLabel && wpn.usesAmmo()) {
                if (lastClip + lastReserve == 0) hud.font.setColor(1f, 0.4f, 0.3f, 1f); else hud.font.setColor(1f, 0.9f, 0.4f, 1f);
                hud.text(ammoText, W - 10 * s, H - 80 * s, true);
            }
            if (ws.shopNearby != null && w.player.vehicle == null) {
                hud.font.setColor(1f, 1f, 0.5f, 1f);
                hud.layout.setText(hud.font, "E: Waffenladen");
                hud.font.draw(hud.batch, "E: Waffenladen", (W - hud.layout.width) / 2, H * 0.3f);
            }
            hud.batch.end();
        }

        if (ws.shopOpen != null) drawShop(w, hud, ws);
    }

    private void drawShop(GameWorld w, Hud hud, WeaponSystem ws) {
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
        for (int i = 0; i < COLS * ROWS; i++) {
            float bx = px + gx + (i % COLS) * (cw + gx), by = py + ph - 90f * s - gy - chh - (i / COLS) * (chh + gy);
            boolean armor = i == 8;
            int id = Weapon.BAT + i;
            boolean owned = !armor && ws.owned[id];
            boolean afford = armor ? w.money >= WeaponSystem.ARMOR_PRICE
                    : w.money >= (owned ? Weapon.get(id).ammoPrice : Weapon.get(id).price);
            if (owned) sh.setColor(0.18f, 0.34f, 0.22f, 1f); else if (afford) sh.setColor(0.22f, 0.26f, 0.34f, 1f); else sh.setColor(0.2f, 0.2f, 0.22f, 1f);
            sh.rect(bx, by, cw, chh);
            if (!armor) { Weapon wp = Weapon.get(id); sh.setColor(wp.r, wp.g, wp.b, 1f); sh.rect(bx, by, 6 * s, chh); }
            else { sh.setColor(0.3f, 0.6f, 1f, 1f); sh.rect(bx, by, 6 * s, chh); }
        }
        sh.setColor(0.75f, 0.2f, 0.2f, 1f); sh.circle(closeX, closeY, closeR, 24);
        sh.setColor(1, 1, 1, 1);
        sh.rectLine(closeX - closeR * 0.45f, closeY - closeR * 0.45f, closeX + closeR * 0.45f, closeY + closeR * 0.45f, 3 * s);
        sh.rectLine(closeX - closeR * 0.45f, closeY + closeR * 0.45f, closeX + closeR * 0.45f, closeY - closeR * 0.45f, 3 * s);
        sh.end();

        hud.batch.begin();
        hud.font.setColor(1f, 1f, 1f, 1f);
        hud.font.getData().setScale(hud.font.getData().scaleX * 1.4f);
        hud.font.draw(hud.batch, "WAFFENLADEN", px + 16 * s, py + ph - 18 * s);
        hud.font.getData().setScale(hud.font.getData().scaleX / 1.4f);
        hud.font.setColor(0.4f, 1f, 0.45f, 1f);
        hud.font.draw(hud.batch, "Dein Geld: CHF " + w.money, px + 16 * s, py + ph - 52 * s);
        for (int i = 0; i < COLS * ROWS; i++) {
            float bx = px + gx + (i % COLS) * (cw + gx) + 14 * s, by = py + ph - 90f * s - gy - (i / COLS) * (chh + gy);
            hud.font.setColor(1f, 1f, 1f, 1f);
            if (i == 8) {
                hud.font.draw(hud.batch, "Schutzweste", bx, by - 10 * s);
                hud.font.setColor(0.9f, 0.9f, 0.9f, 1f);
                hud.font.draw(hud.batch, "CHF " + WeaponSystem.ARMOR_PRICE, bx, by - 34 * s);
                hud.font.draw(hud.batch, w.player.armor >= 99f ? "voll" : "Kaufen", bx, by - 58 * s);
                continue;
            }
            Weapon wp = Weapon.get(Weapon.BAT + i);
            boolean owned = ws.owned[wp.id];
            hud.font.draw(hud.batch, wp.name, bx, by - 10 * s);
            hud.font.setColor(0.9f, 0.9f, 0.9f, 1f);
            if (!owned) {
                hud.font.draw(hud.batch, "CHF " + wp.price, bx, by - 34 * s);
                hud.font.draw(hud.batch, "Kaufen", bx, by - 58 * s);
            } else if (wp.usesAmmo()) {
                hud.font.draw(hud.batch, "Munition: " + ws.totalAmmo(wp.id), bx, by - 34 * s);
                hud.font.draw(hud.batch, "+" + wp.ammoPack + " Schuss  CHF " + wp.ammoPrice, bx, by - 58 * s);
            } else {
                hud.font.draw(hud.batch, "Im Besitz", bx, by - 34 * s);
            }
        }
        hud.batch.end();
    }
}
