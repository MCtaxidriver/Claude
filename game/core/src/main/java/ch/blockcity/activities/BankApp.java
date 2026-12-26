package ch.blockcity.activities;

import ch.blockcity.GameWorld;
import ch.blockcity.economy.EconomySystem;
import ch.blockcity.economy.Markt;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.ui.Hud;

/** Handy-App BANK: links Konto und Zinsen, in der Mitte der eigene Betrag, rechts ein- und auszahlen, Kredit nehmen und tilgen. */
public class BankApp extends PhoneApp {
    private static final int ZIFFER = 20, WEG = 31, VIERTEL = 40, EIN = 50, AB = 51, NIMM = 52, TILGE = 53;
    private static final String[] TEIL = {"ALLES BAR", "HALBES BAR", "ALLES KONTO", "HALBES KONTO"};
    private long betrag;

    @Override public String title() { return "BANK"; }
    @Override public void onOpen() { super.onOpen(); betrag = 0; }

    @Override
    protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        EconomySystem e = EconomySystem.get(world); Markt k = Markt.get(world);
        hud.drawText("BANK", x + m, y + h - m * 0.5f, .9f, GOLD, 0);
        fit(hud, "LEITZINS DER NATIONALBANK: " + Markt.prozent(k.leitzins), x + w - m, y + h - m * .5f, w * .5f, .75f, GRAY, 2);
        float oben = y + h - m * .5f - hud.textHeight(.9f) - m * .6f, unten = y + m * 1.8f, lw = w * .32f, mw = w * .32f, mx = x + m + lw + m * .5f, rx = mx + mw + m * .5f, rw = x + w - m - rx;
        String[][] z = {{"BARGELD", MenuUi.chf(world.money)}, {"KONTO", MenuUi.chf(e.bank)}, {"SPARZINS", Markt.prozent(k.sparzins())}, {"EINNAHMEN", MenuUi.chf(e.incomePerMinute()) + " / MIN"}, {"KREDIT", MenuUi.chf(k.kredit)}, {"KREDITZINS", Markt.prozent(k.kreditzins())}, {"KREDITLIMITE", MenuUi.chf(k.kreditLimite())}};
        float zh = (oben - unten - m * 3.4f) / z.length;
        for (int i = 0; i < z.length; i++) {
            float ty = oben - i * zh;
            box(hud, x + m, ty - zh + m * .15f, lw, zh - m * .15f, .12f, .16f, .22f, 1);
            fit(hud, z[i][0], x + m * 1.4f, ty - zh * .3f, lw * .4f, .65f, GRAY, 0);
            fit(hud, z[i][1], x + m * .7f + lw, ty - zh * .25f, lw * .56f, .8f, i == 1 ? GREEN : i == 4 && k.kredit > 0 ? RED : WHITE, 2);
        }
        // Verlauf des Leitzinses
        float gy = unten, gh = m * 2.6f, max = .5f, min = 0; for (float v : k.zinsVerlauf) { max = Math.max(max, v); min = Math.min(min, v); }
        for (int i = 0; i < k.zinsVerlauf.length; i++) box(hud, x + m + i * lw / k.zinsVerlauf.length, gy, lw / k.zinsVerlauf.length + .5f, gh * (.06f + .9f * (k.zinsVerlauf[i] - min) / (max - min)), .25f, .5f, .7f, 1);
        // Betrag und Ziffernblock
        box(hud, mx, oben - m * 2.4f, mw, m * 2.4f, .08f, .11f, .15f, 1);
        fit(hud, MenuUi.chf((int) betrag), mx + mw / 2, oben - m * .6f, mw * .92f, 1.2f, WHITE, 1);
        float zy = oben - m * 2.8f, th = h * .085f, bh = (zy - unten - 2 * th - m * .8f) / 4 - m * .2f, bw = (mw - m * .5f) / 3;
        String[] t = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "000", "0", "C"};
        for (int i = 0; i < 12; i++) { float bx = mx + i % 3 * (bw + m * .25f), by = zy - (i / 3 + 1) * bh - i / 3 * m * .2f; btn(hud, bx, by, bw, bh, t[i], 1, i < 11 ? .2f : .45f, .25f, i < 11 ? .34f : .25f, ZIFFER + i); }
        for (int i = 0; i < 4; i++) btn(hud, mx + i % 2 * (mw * .51f), unten + (1 - i / 2) * (th + m * .3f), mw * .49f, th, TEIL[i], .7f, .4f, .33f, .14f, VIERTEL + i);
        // Aktionen
        float ah = (oben - unten - m * 1.5f) / 4; boolean da = betrag > 0;
        aktion(hud, rx, oben - ah, rw, ah, "EINZAHLEN", "BAR AUFS KONTO", da && betrag <= world.money, .15f, .55f, .35f, EIN);
        aktion(hud, rx, oben - 2 * ah - m * .5f, rw, ah, "ABHEBEN", "VOM KONTO IN BAR", da && betrag <= e.bank, .2f, .4f, .65f, AB);
        aktion(hud, rx, oben - 3 * ah - m, rw, ah, "KREDIT NEHMEN", "MONATLICH " + MenuUi.chf(Math.round((k.kredit + betrag) * k.kreditzins() / 1200)), da && k.kredit + betrag <= k.kreditLimite(), .5f, .34f, .14f, NIMM);
        aktion(hud, rx, oben - 4 * ah - m * 1.5f, rw, ah, "KREDIT TILGEN", k.kredit > 0 ? "SCHULD " + MenuUi.chf(k.kredit) : "KEINE SCHULD", da && k.kredit > 0, .45f, .25f, .4f, TILGE);
    }
    private void aktion(Hud hud, float x, float y, float w, float h, String a, String b, boolean an, float r, float g, float bl, int id) {
        box(hud, x, y, w, h, an ? r : .2f, an ? g : .22f, an ? bl : .26f, 1);
        fit(hud, a, x + w / 2, y + h * .74f, w * .92f, .95f, an ? WHITE : GRAY, 1);
        fit(hud, b, x + w / 2, y + h * .36f, w * .92f, .6f, GRAY, 1);
        region(x, y, w, h, id);
    }

    @Override
    protected void press(int id) {
        EconomySystem e = EconomySystem.get(world); Markt k = Markt.get(world);
        if (id >= ZIFFER && id < WEG) { int z = id - ZIFFER; betrag = Math.min(GameWorld.MAX_GELD, z == 9 ? betrag * 1000 : betrag * 10 + (z == 10 ? 0 : z + 1)); return; }
        switch (id) {
            case WEG -> betrag = 0;
            case VIERTEL -> betrag = Math.max(0, world.money);
            case VIERTEL + 1 -> betrag = Math.max(0, world.money / 2);
            case VIERTEL + 2 -> betrag = e.bank;
            case VIERTEL + 3 -> betrag = e.bank / 2;
            case EIN -> {
                int n = (int) Math.min(betrag, (long) GameWorld.MAX_GELD - e.bank);
                if (n <= 0) say(betrag <= 0 ? "Tippe zuerst einen Betrag" : "Mehr passt nicht aufs Konto", 2);
                else if (world.money < n) say("So viel Bargeld hast du nicht", 2);
                else { world.money -= n; e.bank += n; fertig(MenuUi.chf(n) + " eingezahlt"); }
            }
            case AB -> {
                int n = (int) Math.min(betrag, (long) GameWorld.MAX_GELD - world.money);
                if (n <= 0) say("Tippe zuerst einen Betrag", 2);
                else if (e.bank < n) say("So viel ist nicht auf dem Konto", 2);
                else { world.money += n; e.bank -= n; fertig(MenuUi.chf(n) + " abgehoben"); }
            }
            case NIMM -> { if (betrag <= 0) say("Tippe zuerst einen Betrag", 2); else if (k.aufnehmen((int) betrag)) fertig("Kredit ausbezahlt: " + MenuUi.chf((int) betrag)); else say("Die Bank gibt dir höchstens " + MenuUi.chf(k.kreditLimite()), 3); }
            case TILGE -> { if (betrag <= 0) say("Tippe zuerst einen Betrag", 2); else { int n = k.tilgen((int) betrag); if (n > 0) fertig(MenuUi.chf(n) + " zurückbezahlt"); else say(k.kredit == 0 ? "Du hast keine Schulden" : "Dafür fehlt dir Bargeld", 2); } }
            default -> { }
        }
    }
    private void fertig(String s) { say(s, 3); betrag = 0; ch.blockcity.audio.AudioSystem.play(world, "kasse", .7f); ch.blockcity.economy.SaveSystem s0 = ch.blockcity.economy.SaveSystem.get(world); if (s0 != null) s0.save(); }
}
