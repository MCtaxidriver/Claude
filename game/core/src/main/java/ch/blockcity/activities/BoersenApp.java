package ch.blockcity.activities;

import ch.blockcity.economy.Boerse;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.ui.Hud;

/** Handy-App BÖRSE: elf Aktien mit Verlauf, dazu Lotto. */
public final class BoersenApp extends PhoneApp {
    private static final int KAUF = 0, VERKAUF = 20, MENGE = 40, LOS = 50, BLATT = 60;
    private static final int[] STUFE = {1, 10, 100, 1000, 0};
    private int menge = 1, blatt;
    @Override public String title() { return "BÖRSE"; }

    @Override protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        Boerse b = Boerse.get(world);
        hud.drawText("BÖRSE", x + m, y + h - m * .5f, .9f, GOLD, 0);
        fit(hud, "DEPOT CHF " + b.depot(), x + w - m, y + h - m * .5f, w * .3f, .8f, GREEN, 2);
        fit(hud, b.nachricht, x + w * .2f, y + h - m * .5f, w * .48f, .7f, GRAY, 0);
        float oben = y + h - m * .5f - hud.textHeight(.9f) - m * .5f, unten = y + m * 6.2f, gap = m * .25f, rh = (oben - unten - gap * 5) / 6, kw = w * .13f;
        for (int i = blatt * 6; i < Math.min(Boerse.N, blatt * 6 + 6); i++) {
            int k0 = i - blatt * 6; float ry = oben - (k0 + 1) * rh - k0 * gap;
            box(hud, x + m, ry, w - 2 * m, rh, .16f, .2f, .28f, 1);
            float vor = b.verlauf[i][0], pro = (b.kurs[i] / vor - 1) * 100;
            fit(hud, Boerse.FIRMA[i], x + m * 1.5f, ry + rh * .86f, w * .24f, .8f, WHITE, 0);
            fit(hud, b.stueck[i] == 0 ? Boerse.DIVIDENDE[i] > 0 ? "DIVIDENDE " + Math.round(Boerse.DIVIDENDE[i] * 1000) / 10f + " %" : "OHNE DIVIDENDE" : b.stueck[i] + " STÜCK, " + (b.kurs[i] >= b.einstand[i] ? "+" : "") + Math.round((b.kurs[i] / Math.max(.01f, b.einstand[i]) - 1) * 100) + " %", x + m * 1.5f, ry + rh * .42f, w * .24f, .65f, b.stueck[i] == 0 ? GRAY : b.kurs[i] >= b.einstand[i] ? GREEN : RED, 0);
            // Verlauf der letzten fünf Minuten
            float gx = x + w * .3f, gw = w * .22f, min = 1e9f, max = 0; for (float v : b.verlauf[i]) { min = Math.min(min, v); max = Math.max(max, v); }
            for (int k = 0; k < Boerse.VERLAUF; k++) { float t = max - min < .01f ? .5f : (b.verlauf[i][k] - min) / (max - min); box(hud, gx + k * gw / Boerse.VERLAUF, ry + rh * .14f, gw / Boerse.VERLAUF + .5f, rh * (.08f + .64f * t), pro >= 0 ? .2f : .7f, pro >= 0 ? .65f : .25f, .3f, 1); }
            fit(hud, String.valueOf(Math.round(b.kurs[i] * 100) / 100f), x + w * .53f, ry + rh * .86f, w * .12f, .85f, WHITE, 0);
            fit(hud, (pro >= 0 ? "+" : "") + Math.round(pro * 10) / 10f + " %", x + w * .53f, ry + rh * .42f, w * .12f, .7f, pro >= 0 ? GREEN : RED, 0);
            btn(hud, x + w - m * 1.5f - 2 * kw - m * .3f, ry + rh * .13f, kw, rh * .74f, "KAUFEN", .75f, .2f, .52f, .3f, KAUF + i);
            btn(hud, x + w - m * 1.5f - kw, ry + rh * .13f, kw, rh * .74f, "VERKAUFEN", .75f, b.stueck[i] > 0 ? .55f : .3f, .28f, .25f, VERKAUF + i);
        }
        float bh = m * 2.4f, bw = w * .11f, by = y + m * 3.3f;
        fit(hud, "MENGE", x + m, by + bh / 2 + hud.textHeight(.8f) / 2, w * .1f, .8f, WHITE, 0);
        for (int i = 0; i < STUFE.length; i++) btn(hud, x + w * .13f + i * (bw + m * .3f), by, bw, bh, STUFE[i] == 0 ? "ALLES" : String.valueOf(STUFE[i]), .8f, menge == i ? .25f : .16f, menge == i ? .5f : .2f, menge == i ? .4f : .27f, MENGE + i);
        btn(hud, x + w - m - w * .2f, by, w * .2f, bh, "WEITERE AKTIEN " + (blatt + 1) + "/2", .7f, .22f, .32f, .5f, BLATT);
        ch.blockcity.economy.Markt mk = ch.blockcity.economy.Markt.get(world); if (mk.verdacht > 5) fit(hud, "VERDACHT " + Math.round(mk.verdacht) + " / 100", x + w * .7f, by + bh * .75f, w * .1f, .6f, mk.verdacht > 60 ? RED : GOLD, 0);
        by = y + m * .5f;
        fit(hud, "LOTTO: JACKPOT " + MenuUi.chf(b.jackpot) + ", ZIEHUNG IN " + b.bisZiehung() + " MIN, DEINE LOSE: " + b.lose, x + m, by + bh * .92f, w * .58f, .75f, GOLD, 0);
        fit(hud, "LETZTE ZIEHUNG: " + b.ziehung, x + m, by + bh * .4f, w * .58f, .65f, GRAY, 0);
        btn(hud, x + w - m - w * .34f, by, w * .16f, bh, "1 LOS, CHF 100", .75f, .5f, .4f, .12f, LOS); btn(hud, x + w - m - w * .17f, by, w * .17f, bh, "20 LOSE, CHF 2000", .75f, .5f, .4f, .12f, LOS + 1);
    }

    @Override protected void press(int id) {
        Boerse b = Boerse.get(world);
        if (id == BLATT) { blatt = 1 - blatt; return; }
        if (id >= LOS) { say(b.los(id == LOS ? 1 : 20) ? "Viel Glück!" : "Zu wenig Geld", 2); return; }
        if (id >= MENGE) { menge = id - MENGE; return; }
        if (id >= VERKAUF) { int g = b.verkaufen(id - VERKAUF, STUFE[menge]); say(g > 0 ? "Verkauft für CHF " + g + ", 1 % Gebühr ist weg" : "Davon hast du keine", 2); return; }
        say(b.kaufen(id, STUFE[menge]) ? "Gekauft, 1 % Gebühr" : b.stueck[id] >= Boerse.HOECHSTENS ? "Mehr als 10 % einer Firma verkauft dir niemand" : "Zu wenig Geld", 2);
    }
}
