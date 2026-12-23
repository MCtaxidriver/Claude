package ch.blockcity.activities;

import ch.blockcity.combat.Weapon;
import ch.blockcity.combat.WeaponShops;
import ch.blockcity.combat.WeaponSystem;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.math.MathUtils;

/** Ich zeige meinen Bestand und finde den nächsten Laden mit der passenden Ware. */
public class WaffenApp extends PhoneApp {
    private static final int PREV = 1, NEXT = 2, W0 = 100, ROWS = 4;
    private int page;

    @Override public String title() { return "WAFFEN"; }

    private final ch.blockcity.city.CityMap.PointOfInterest[] ziel = new ch.blockcity.city.CityMap.PointOfInterest[Weapon.ALL.length];
    private final String[] preis = new String[Weapon.ALL.length];

    @Override public void onOpen() {
        super.onOpen();
        page = 0;
        java.util.Arrays.fill(ziel, null);
        for (var ort : world.city.pois) {
            if (!"weapon_shop".equals(ort.type)) continue;
            for (int id : WeaponShops.stock(ort.name)) {
                if (ziel[id] == null || ort.pos.dst2(world.player.pos) < ziel[id].pos.dst2(world.player.pos))
                    ziel[id] = ort;
            }
        }
        WeaponSystem ws = WeaponSystem.get(world);
        for (int i = 1; i < Weapon.ALL.length; i++) {
            Weapon wp = Weapon.ALL[i];
            int betrag = ws.owned[wp.id] ? wp.ammoPrice : wp.price;
            preis[wp.id] = ch.blockcity.economy.MenuUi.chf(WeaponShops.shopPrice(betrag));
        }
    }

    @Override
    protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        WeaponSystem ws = WeaponSystem.get(world);
        if (ws == null) return;
        hud.drawText("WAFFEN", x + m, y + h - m * 0.5f, 0.9f, GOLD, 0);
        fit(hud, "TIPPE AUF EINE WAFFE FÜR DIE ROUTE ZUM LADEN", x + m, y + h - m * 0.5f - hud.textHeight(0.9f) * 1.5f, w - 2 * m, 0.55f, GRAY, 0);
        float pagerH = hud.textHeight(1f) * 2.2f;
        float listTop = y + h - m * 0.5f - hud.textHeight(0.9f) * 2.6f;
        float rowH = (listTop - y - pagerH - m * 2.5f) / ROWS - m * 0.4f;
        int n = Weapon.ALL.length - 1, pages = (n + ROWS - 1) / ROWS;
        page = MathUtils.clamp(page, 0, pages - 1);
        for (int r = 0; r < ROWS; r++) {
            int k = page * ROWS + r;
            if (k >= n) break;
            Weapon wp = Weapon.ALL[k + 1];
            boolean own = ws.owned[wp.id], done = own && !wp.usesAmmo();
            int cost = WeaponShops.shopPrice(own ? wp.ammoPrice : wp.price);
            boolean ok = !done && world.money >= cost;
            float ry = listTop - (r + 1) * (rowH + m * 0.4f) + m * 0.4f;
            box(hud, x + m, ry, w - 2 * m, rowH, own ? 0.17f : 0.2f, own ? 0.32f : 0.24f, own ? 0.22f : 0.3f, 1f);
            box(hud, x + m, ry, m * 0.5f, rowH, wp.r, wp.g, wp.b, 1f);
            float tx = x + m * 2f;
            fit(hud, wp.name.toUpperCase(java.util.Locale.ROOT), tx, ry + rowH - m * 0.5f, w * 0.5f, 0.72f, WHITE, 0);
            sb.setLength(0);
            if (done) sb.append("GEKAUFT");
            else { if (own) sb.append("MUNITION +").append(wp.ammoPack).append("  "); sb.append(preis[wp.id]); }
            hud.drawText(sb.toString(), x + w - m * 1.6f, ry + rowH - m * 0.5f, 0.6f, done ? GOLD : ok ? GOLD : RED, 2);
            sb.setLength(0); sb.append("LADEN  ").append(ziel[wp.id] == null ? "Kein Standort" : ziel[wp.id].name);
            fit(hud, sb.toString(), tx, ry + rowH * 0.42f, w - 2 * m - (tx - x) - m, 0.5f, GRAY, 0);
            if (own && wp.usesAmmo()) {
                sb.setLength(0); sb.append("IM BESITZ: ").append(ws.totalAmmo(wp.id)).append(" SCHUSS");
                hud.drawText(sb.toString(), x + w - m * 1.6f, ry + rowH * 0.42f + hud.textHeight(0.5f) * 1.6f, 0.5f, GRAY, 2);
            }
            if (ziel[wp.id] != null) region(x + m, ry, w - 2 * m, rowH, W0 + wp.id);
        }
        float pw0 = (w - 4 * m) / 4f, py0 = y + m * 0.3f;
        if (pages > 1) {
            btn(hud, x + m, py0, pw0, pagerH, "<", 1f, 0.25f, 0.3f, 0.4f, PREV);
            btn(hud, x + w - m - pw0, py0, pw0, pagerH, ">", 1f, 0.25f, 0.3f, 0.4f, NEXT);
            sb.setLength(0); sb.append(page + 1).append(" / ").append(pages);
            hud.drawText(sb.toString(), x + w / 2, py0 + pagerH / 2 + hud.textHeight(0.8f) / 2, 0.8f, WHITE, 1);
        }
    }

    @Override
    protected void press(int id) {
        if (id == PREV) { page = Math.max(0, page - 1); return; }
        if (id == NEXT) { page++; return; }
        if (id >= W0 && id - W0 < ziel.length) routeZumLaden(ziel[id - W0]);
    }

    void ersteRoute() { press(W0 + Weapon.ALL[1].id); }
}
