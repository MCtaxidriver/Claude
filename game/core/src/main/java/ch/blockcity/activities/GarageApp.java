package ch.blockcity.activities;

import ch.blockcity.home.HomeSystem;
import ch.blockcity.ui.Hud;
import ch.blockcity.vehicles.VehicleType;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;

/** Handy-App AUTOS: jedes Fahrzeug in die Garage bringen, eigene holen, verschieben, verkaufen und Händler finden. */
public class GarageApp extends PhoneApp {
    private static final int LIST = 0, DETAIL = 1, MOVE = 2, BUY = 3;
    private static final int B_PREV = 1, B_NEXT = 2, B_BUY = 3, B_BACK = 4, B_FETCH = 5, B_RETURN = 6, B_MOVE = 7, B_SELL = 8, B_MOVESEITE = 9, B_HEIL = 10, B_REIN = 11, B_ROW0 = 100, B_HOME0 = 200;
    private static final int ROWS = 5;
    final CarShopApp shop = new CarShopApp();
    void zumKatalog() { press(B_BUY); }
    private int mode = LIST, page, selHome, selSlot;
    private boolean sellConfirm;
    // Liste: (Haus, Platz) aller eigenen Autos
    private final int[] lh = new int[80], lk = new int[80];
    private int ln, movePage;
    private final Color sw = new Color();

    @Override public String title() { return "AUTOS"; }

    /** ZURÜCK führt zuerst aus Katalog und Einzelansicht zur Liste. */
    @Override public boolean back() { if (mode == LIST) return false; press(B_BACK); return true; }
    @Override public void onOpen() { super.onOpen(); mode = LIST; page = 0; child = null; sellConfirm = false; }

    private HomeSystem hs() { return world == null ? null : HomeSystem.get(world); }

    private void rebuild(HomeSystem hs) {
        ln = 0;
        for (int i = 0; i < hs.homes.length; i++) {
            HomeSystem.Home h = hs.homes[i];
            if (!h.owned) continue;
            for (int k = 0; k < h.count && ln < lh.length; k++) { lh[ln] = i; lk[ln] = k; ln++; }
        }
    }

    @Override
    protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        HomeSystem hs = hs();
        if (hs == null) return;
        if (mode == BUY) {
            shop.closePhone = closePhone;
            shop.render(world, hud, x, y, w, h, m);
            float bw = w * 0.22f, bh = hud.textHeight(1f) * 1.8f;
            btn(hud, x + w - m - bw, y + h - m * 0.3f - bh, bw, bh, "GARAGE", 0.8f, 0.4f, 0.25f, 0.25f, B_BACK);
            return;
        }
        rebuild(hs);
        if (mode != LIST && (selHome >= hs.homes.length || selSlot >= hs.homes[selHome].count)) mode = LIST;
        float bb = h * 0.125f;
        if (mode == LIST) drawList(hud, hs, x, y, w, h, m, bb);
        else if (mode == DETAIL) drawDetail(hud, hs, x, y, w, h, m, bb);
        else drawMove(hud, hs, x, y, w, h, m, bb);
    }

    private void drawList(Hud hud, HomeSystem hs, float x, float y, float w, float h, float m, float bb) {
        hud.drawText("MEINE FAHRZEUGE", x + m, y + h - m * 0.5f, 0.9f, GOLD, 0);
        sb.setLength(0); sb.append("GARAGENPLÄTZE ").append(hs.usedSlots()).append(" / ").append(hs.totalSlots());
        hud.drawText(sb.toString(), x + m, y + h - m * 0.5f - hud.textHeight(0.9f) * 1.6f, 0.8f, GRAY, 0);
        float listTop = y + h - m * 0.5f - hud.textHeight(0.9f) * 3.1f;
        var neu = hs.einstellbar();
        if (neu != null) { // egal was es ist und wo ich bin: ab in die Garage
            listTop -= bb;
            btn(hud, x + m, listTop, w - 2 * m, bb, neu.displayName.toUpperCase() + " IN DIE GARAGE" + (hs.einstellPreis(neu) > 0 ? ", PAPIERE " + ch.blockcity.economy.MenuUi.chf(hs.einstellPreis(neu)) : ""), 0.85f, 0.15f, 0.45f, 0.6f, B_REIN);
            listTop -= m * 0.4f;
        }
        float rowH = (listTop - y - bb - m * 2f) / ROWS - m * 0.4f;
        int pages = Math.max(1, (ln + ROWS - 1) / ROWS);
        page = MathUtils.clamp(page, 0, pages - 1);
        if (ln == 0) {
            fit(hud, "NOCH LEER. STEIG IN IRGENDEIN FAHRZEUG UND ÖFFNE DAS HIER NOCHMALS.", x + w / 2, listTop - rowH, w - 2 * m, 0.85f, GRAY, 1);
        }
        for (int r = 0; r < ROWS; r++) {
            int i = page * ROWS + r;
            if (i >= ln) break;
            HomeSystem.Home hm = hs.homes[lh[i]];
            int k = lk[i];
            VehicleType t = VehicleType.get(hm.gType[k]);
            boolean out = hm.gLive[k] != null;
            float ry = listTop - (r + 1) * (rowH + m * 0.4f) + m * 0.4f;
            box(hud, x + m, ry, w - 2 * m, rowH, 0.18f, 0.24f, 0.32f, 1f);
            Color.rgba8888ToColor(sw, hm.gPaint[k]);
            box(hud, x + m * 1.4f, ry + m * 0.5f, rowH * 0.3f, rowH - m, sw.r, sw.g, sw.b, 1f);
            float tx = x + m * 1.4f + rowH * 0.3f + m * 0.8f;
            fit(hud, (t != null ? t.displayName : hm.gType[k]).toUpperCase(), tx, ry + rowH - m * 0.5f, w * 0.55f, 0.85f, WHITE, 0);
            fit(hud, hm.name.toUpperCase(), tx, ry + rowH * 0.46f, w * 0.5f, 0.75f, GRAY, 0);
            hud.drawText(out ? "UNTERWEGS" : "IN GARAGE", x + w - m * 1.6f, ry + rowH / 2 + hud.textHeight(0.8f) / 2, 0.8f, out ? GOLD : GREEN, 2);
            region(x + m, ry, w - 2 * m, rowH, B_ROW0 + i);
        }
        float py0 = y + m * 0.3f, pw0 = (w - 4 * m) / 4f;
        if (pages > 1) {
            btn(hud, x + m, py0, pw0 * 0.7f, bb, "<", 1f, 0.25f, 0.3f, 0.4f, B_PREV);
            btn(hud, x + w - m - pw0 * 0.7f, py0, pw0 * 0.7f, bb, ">", 1f, 0.25f, 0.3f, 0.4f, B_NEXT);
        }
        btn(hud, x + w / 2 - pw0 * 1.1f, py0, pw0 * 2.2f, bb, "HÄNDLER", 0.85f, 0.2f, 0.5f, 0.3f, B_BUY);
    }

    private void drawDetail(Hud hud, HomeSystem hs, float x, float y, float w, float h, float m, float bb) {
        HomeSystem.Home hm = hs.homes[selHome];
        int k = selSlot;
        VehicleType t = VehicleType.get(hm.gType[k]);
        boolean out = hm.gLive[k] != null;
        hud.drawText((t != null ? t.displayName : hm.gType[k]).toUpperCase(), x + m, y + h - m * 0.5f, 0.9f, GOLD, 0);
        float ly = y + h - m * 0.5f - hud.textHeight(0.9f) * 1.7f, st = hud.textHeight(0.8f) * 1.7f;
        hud.drawText("GARAGE: " + hm.name.toUpperCase(), x + m, ly, 0.8f, WHITE, 0);
        hud.drawText(out ? "STATUS: UNTERWEGS" : "STATUS: IN DER GARAGE", x + m, ly - st, 0.8f, out ? GOLD : GREEN, 0);
        sb.setLength(0); sb.append("ZUSTAND: ").append(hs.condition(hm, k)).append(" %"); if (hm.gHeiss[k]) sb.append(", GESTOHLEN");
        hud.drawText(sb.toString(), x + m, ly - 2 * st, 0.8f, WHITE, 0);
        int val = hs.sellValue(hm, k);
        float bw = w - 2 * m, gap = m * 0.4f;
        float by0 = y + m * 0.3f;
        btn(hud, x + m, by0, bw, bb, "ZURÜCK", 0.8f, 0.3f, 0.3f, 0.35f, B_BACK);
        by0 += bb + gap;
        btn(hud, x + m, by0, bw, bb, sellConfirm ? "SICHER? NOCHMAL TIPPEN" : hm.gHeiss[k] ? "WEGGEBEN (GESTOHLEN, BRINGT NICHTS)" : "VERKAUFEN  " + ch.blockcity.economy.MenuUi.chf(val), 0.8f, 0.6f, 0.22f, 0.2f, B_SELL);
        by0 += bb + gap;
        float hw = out ? (bw - gap) / 2 : bw;
        btn(hud, x + m, by0, hw, bb, out ? "ANDERE GARAGE" : "IN ANDERE GARAGE VERSCHIEBEN", 0.8f, 0.25f, 0.35f, 0.55f, B_MOVE);
        if (out) btn(hud, x + m + hw + gap, by0, hw, bb, "ZURÜCK IN GARAGE", 0.8f, 0.25f, 0.45f, 0.4f, B_RETURN);
        by0 += bb + gap;
        int rep = hs.garageRepairPrice(hm, k); // 200 fürs Bringen, dazu die Reparatur
        btn(hud, x + m, by0, bw, bb, rep == 0 ? "BRINGEN UND REPARIEREN: IST HEIL" : "BRINGEN UND REPARIEREN  " + ch.blockcity.economy.MenuUi.chf(CarShopApp.bringen(t) + rep), 0.8f, rep == 0 ? 0.24f : 0.15f, rep == 0 ? 0.27f : 0.45f, rep == 0 ? 0.3f : 0.55f, B_HEIL);
        by0 += bb + gap;
        btn(hud, x + m, by0, bw, bb, "HIERHER BRINGEN  " + ch.blockcity.economy.MenuUi.chf(CarShopApp.bringen(t)), 0.8f, 0.2f, 0.5f, 0.3f, B_FETCH);
    }

    private void drawMove(Hud hud, HomeSystem hs, float x, float y, float w, float h, float m, float bb) {
        hud.drawText("VERSCHIEBEN NACH", x + m, y + h - m * 0.5f, 0.9f, GOLD, 0);
        float top = y + h - m * 0.5f - hud.textHeight(0.9f) * 2.2f, gap = m * 0.4f;
        int n = 0, alle = 0, pro = Math.max(1, (int) ((top - y - bb - m * 0.7f) / (bb + gap)));
        for (int i = 0; i < hs.homes.length; i++) if (hs.homes[i].owned && i != selHome) alle++;
        int seiten = Math.max(1, (alle + pro - 1) / pro), k = -1;
        if (movePage >= seiten) movePage = 0;
        for (int i = 0; i < hs.homes.length; i++) {
            HomeSystem.Home hm = hs.homes[i];
            if (!hm.owned || i == selHome || ++k / pro != movePage) continue;
            boolean free = hm.count < hm.cap;
            float ry = top - (n + 1) * (bb + gap);
            sb.setLength(0); sb.append(hm.name.toUpperCase()).append("  ").append(hm.count).append("/").append(hm.cap);
            btn(hud, x + m, ry, w - 2 * m, bb, sb.toString(), 0.8f, free ? 0.25f : 0.2f, free ? 0.4f : 0.2f, free ? 0.5f : 0.22f, free ? B_HOME0 + i : 0);
            n++;
        }
        if (n == 0) fit(hud, "DU HAST KEIN ANDERES HAUS. HÄUSER KANNST DU VOR ORT KAUFEN.", x + w / 2, top - bb, w - 2 * m, 0.8f, GRAY, 1);
        float zw = seiten > 1 ? (w - 3 * m) / 2 : w - 2 * m;
        btn(hud, x + m, y + m * 0.3f, zw, bb, "ZURÜCK", 0.8f, 0.3f, 0.3f, 0.35f, B_BACK);
        if (seiten > 1) btn(hud, x + 2 * m + zw, y + m * 0.3f, zw, bb, "SEITE " + (movePage + 1) + "/" + seiten + "  >", 0.8f, 0.25f, 0.3f, 0.45f, B_MOVESEITE);
    }

    @Override
    protected void press(int id) {
        HomeSystem hs = hs();
        if (hs == null || id == 0) return;
        if (id != B_SELL) sellConfirm = false;
        switch (id) {
            case B_PREV: page = Math.max(0, page - 1); return;
            case B_NEXT: page++; return;
            case B_BUY: mode = BUY; shop.world = world; shop.onOpen(); child = shop; return;
            case B_BACK: child = null; mode = mode == MOVE ? DETAIL : LIST; return;
            case B_REIN: {
                var v = hs.einstellbar();
                if (v == null) return;
                String nein = hs.einstellen(v);
                if (nein == null) { if (closePhone != null) closePhone.run(); } else world.toast(nein, 4f, RED);
                return;
            }
            default: break;
        }
        if (id >= B_HOME0) {
            if (hs.move(hs.homes[selHome], selSlot, hs.homes[id - B_HOME0])) { say("Verschoben", 2f); mode = LIST; }
            else say("Kein Platz frei", 2f);
            return;
        }
        if (id >= B_ROW0) { int i = id - B_ROW0; if (i < ln) { selHome = lh[i]; selSlot = lk[i]; mode = DETAIL; } return; }
        HomeSystem.Home hm = hs.homes[selHome];
        switch (id) {
            case B_FETCH:
                if (hm.gLive[selSlot] != null && world.player.vehicle == hm.gLive[selSlot]) { say("Du sitzt schon drin", 2f); return; }
                if (!world.spendMoney(CarShopApp.bringen(VehicleType.get(hm.gType[selSlot])), "Auto geliefert")) { say("Zu wenig Geld", 2f); return; }
                hs.deliver(hm, selSlot);
                world.toast("Dein Auto steht auf der Strasse bereit.", 3f, GREEN);
                if (closePhone != null) closePhone.run();
                return;
            case B_HEIL: {
                int rep = hs.garageRepairPrice(hm, selSlot);
                if (rep == 0) { say("Das Auto ist heil. Nimm HIERHER BRINGEN.", 2.5f); return; }
                boolean drin = hm.gLive[selSlot] != null && world.player.vehicle == hm.gLive[selSlot];
                if (!world.spendMoney(CarShopApp.bringen(VehicleType.get(hm.gType[selSlot])) + rep, "Auto repariert und geliefert")) { say("Zu wenig Geld", 2f); return; }
                hs.heilen(hm, selSlot);
                if (!drin) hs.deliver(hm, selSlot);
                world.toast(drin ? "Der Mechaniker hat dein Auto gleich hier repariert." : "Dein Auto steht repariert auf der Strasse bereit.", 3f, GREEN);
                if (closePhone != null) closePhone.run();
                return;
            }
            case B_RETURN: hs.returnToGarage(hm, selSlot); say("Zurück in der Garage", 2f); return;
            case B_MOVE: mode = MOVE; movePage = 0; return;
            case B_MOVESEITE: movePage++; return;
            case B_SELL:
                if (!sellConfirm) { sellConfirm = true; return; }
                sellConfirm = false;
                hs.sell(hm, selSlot); say("Verkauft", 2f); mode = LIST;
                return;
            default:
        }
    }
}
