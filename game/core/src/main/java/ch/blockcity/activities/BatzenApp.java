package ch.blockcity.activities;

import ch.blockcity.economy.Batzen;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.netz.Mitspieler;
import ch.blockcity.netz.Netz;
import ch.blockcity.ui.Hud;

/** Handy-App BATZEN: Geld an Mitspieler schicken oder anfordern. Links die Leute, in der Mitte die Zahlen, rechts der Verlauf. */
public final class BatzenApp extends PhoneApp {
    private static final int WER = 0, ZIFFER = 20, WEG = 31, ALLES = 32, ZWECK = 33, SENDEN = 34, BITTEN = 35;
    private int wer = -1, zweck;
    private long betrag;
    @Override public String title() { return "BATZEN"; }
    @Override public void onOpen() { super.onOpen(); betrag = 0; }

    private Mitspieler ziel() {
        Netz n = Netz.inst;
        if (n == null || !Netz.zusammen()) return null;
        Mitspieler m = n.finde(wer);
        if (m == null && n.leute.size > 0) { m = n.leute.first(); wer = m.nr; }
        return m;
    }

    @Override protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        Batzen b = Batzen.get(world); Mitspieler ziel = ziel();
        hud.drawText("BATZEN", x + m, y + h - m * .5f, .9f, GOLD, 0);
        fit(hud, "DEIN KONTO: " + MenuUi.chf(world.money), x + w - m, y + h - m * .5f, w * .4f, .8f, GREEN, 2);
        float oben = y + h - m * .5f - hud.textHeight(.9f) - m * .6f, unten = y + m * 1.8f, hoch = oben - unten, lw = w * .27f, mw = w * .36f, mx = x + m + lw + m * .6f, rx = mx + mw + m * .6f, rw = x + w - m - rx;
        fit(hud, "AN WEN?", x + m, oben, lw, .75f, GRAY, 0);
        float ly = oben - m * 1.3f, rh = Math.min(h * .12f, (ly - unten) / 7 - m * .2f);
        if (ziel == null) { String[] t = {"NOCH NIEMAND DA.", "ÖFFNE EINE STADT ODER", "TRITT EINER BEI:", "HANDY, FREUNDE."}; for (int i = 0; i < t.length; i++) fit(hud, t[i], x + m, ly - m * .5f - i * m * 1.5f, lw, .7f, WHITE, 0); }
        else for (int i = 0; i < Netz.inst.leute.size && i < 7; i++) {
            Mitspieler p = Netz.inst.leute.get(i); boolean an = p == ziel; float ry = ly - (i + 1) * rh - i * m * .2f;
            btn(hud, x + m, ry, lw, rh, p.name, .85f, an ? .16f : .16f, an ? .5f : .2f, an ? .42f : .28f, WER + i);
            box(hud, x + m, ry, m * .3f, rh, p.farbe.r, p.farbe.g, p.farbe.b, 1);
        }
        // Betrag und Ziffernblock
        box(hud, mx, oben - m * 2.7f, mw, m * 2.7f, .08f, .11f, .15f, 1);
        fit(hud, MenuUi.chf((int) betrag), mx + mw / 2, oben - m * .7f, mw * .92f, 1.3f, betrag > world.money ? RED : WHITE, 1);
        float zy = oben - m * 3.1f, zh = h * .115f, bh = (zy - unten - 2 * zh - m * .7f) / 4 - m * .2f, bw = (mw - m * .5f) / 3;
        String[] k = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "000", "0"};
        for (int i = 0; i < 12; i++) { float bx = mx + i % 3 * (bw + m * .25f), by = zy - (i / 3 + 1) * bh - i / 3 * m * .2f; if (i < 11) btn(hud, bx, by, bw, bh, k[i], 1, .2f, .25f, .34f, ZIFFER + i); else btn(hud, bx, by, bw, bh, "C", 1, .45f, .25f, .25f, WEG); }
        btn(hud, mx, unten + zh + m * .3f, mw * .68f, zh, "FÜR: " + Batzen.ZWECK[zweck], .75f, .28f, .26f, .45f, ZWECK); btn(hud, mx + mw * .7f, unten + zh + m * .3f, mw * .3f, zh, "ALLES", .75f, .4f, .33f, .14f, ALLES);
        boolean geht = ziel != null && betrag > 0;
        btn(hud, mx, unten, mw * .56f, zh, "SENDEN", 1, geht ? .15f : .25f, geht ? .6f : .3f, geht ? .35f : .3f, SENDEN); btn(hud, mx + mw * .58f, unten, mw * .42f, zh, "ANFORDERN", .8f, geht ? .18f : .25f, geht ? .4f : .3f, geht ? .65f : .3f, BITTEN);
        // Verlauf
        fit(hud, "VERLAUF", rx, oben, rw, .75f, GRAY, 0);
        if (b.verlauf.size == 0) fit(hud, "NOCH KEINE ZAHLUNGEN", rx, oben - m * 1.8f, rw, .65f, GRAY, 0);
        for (int i = 0; i < b.verlauf.size; i++) { Batzen.Zeile z = b.verlauf.get(i); String[] t = z.text.split(": ", 2); fit(hud, t[0], rx, oben - m * (1.7f + i * 2.5f), rw, .7f, WHITE, 0); fit(hud, (z.rein ? "+ " : "- ") + t[1], rx, oben - m * (2.8f + i * 2.5f), rw, .62f, z.rein ? GREEN : RED, 0); }
    }

    @Override protected void press(int id) {
        if (id < ZIFFER) { if (id < Netz.inst.leute.size) wer = Netz.inst.leute.get(id).nr; return; }
        if (id < WEG) { int z = id - ZIFFER; betrag = Math.min(GameWorldMax(), z == 9 ? betrag * 1000 : betrag * 10 + (z == 10 ? 0 : z + 1)); return; }
        Batzen b = Batzen.get(world); Mitspieler m = ziel();
        switch (id) {
            case WEG -> betrag = 0;
            case ALLES -> betrag = Math.max(0, world.money);
            case ZWECK -> zweck = (zweck + 1) % Batzen.ZWECK.length;
            case SENDEN -> { if (m == null) say("Noch niemand da", 2); else if (betrag <= 0) say("Tippe zuerst einen Betrag", 2); else if (b.senden(m, (int) betrag, zweck)) { say(MenuUi.chf((int) betrag) + " an " + m.name + " geschickt", 3); betrag = 0; } else say("Zu wenig Geld", 2); }
            case BITTEN -> { if (m == null) say("Noch niemand da", 2); else if (betrag <= 0) say("Tippe zuerst einen Betrag", 2); else if (b.anfordern(m, (int) betrag, zweck)) { say("Anfrage an " + m.name + " geschickt", 3); betrag = 0; } }
            default -> { }
        }
    }
    private static long GameWorldMax() { return ch.blockcity.GameWorld.MAX_GELD; }
}
