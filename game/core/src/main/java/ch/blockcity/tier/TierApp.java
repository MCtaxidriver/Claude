package ch.blockcity.tier;

import ch.blockcity.activities.PhoneApp;
import ch.blockcity.netz.Netz;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;

/** App FREUND: links die sechs Tiere, rechts Pflege und Tricks. App GESTEN: neun Bewegungen. */
public final class TierApp extends PhoneApp {
    private final boolean gesten; public TierApp(boolean gesten) { this.gesten = gesten; }
    @Override public String title() { return gesten ? "GESTEN" : "HAUSTIER"; }
    @Override public boolean gross() { return true; }
    @Override protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        m = Math.max(m, hud.textHeight(.8f)); x += m; w -= 2 * m; y += m * .6f; h -= m * 1.4f; float g = m * .5f;
        if (gesten) { float bw = (w - 2 * g) / 3, bh = (h - 2 * g) / 3; for (int i = 0; i < 9; i++) btn(hud, x + i % 3 * (bw + g), y + h - (i / 3 + 1) * bh - i / 3 * g, bw, bh, Gesten.NAME[i], 1.05f, .16f + i % 3 * .1f, .34f, .5f - i / 3 * .08f, 100 + i); return; }
        Haustier t = Haustier.get(world); float lw = w * .5f, zh = (h - 5 * g * .6f) / 6; for (int i = 0; i < 6; i++) { float zy = y + h - (i + 1) * zh - i * g * .6f; boolean mein = (t.besitz >> i & 1) != 0, an = t.art == i; box(hud, x, zy, lw, zh, an ? .14f : .16f, an ? .4f : .21f, an ? .26f : .29f, 1); fit(hud, Haustier.ART[i], x + g, zy + zh * .82f, lw * .5f, .95f, WHITE, 0); fit(hud, Haustier.SATZ[i], x + g, zy + zh * .4f, lw * .56f, .62f, GRAY, 0); btn(hud, x + lw * .64f, zy + zh * .14f, lw * .34f, zh * .72f, an ? "HEIM SCHICKEN" : mein ? "MITNEHMEN" : "CHF " + Haustier.PREIS[i], .8f, an ? .4f : .15f, mein ? .42f : .5f, .3f, i); }
        float rx = x + lw + m, rw = w - lw - m, o = y + h; if (t.art < 0) { fit(hud, "NIMM EIN TIER MIT.", rx, o - m, rw, 1, GOLD, 0); String[] z = {"ES LÄUFT DIR NACH,", "FINDET UNTERWEGS GELD", "UND WARNT VOR BANDEN."}; for (int i = 0; i < 3; i++) fit(hud, z[i], rx, o - m * (3.4f + i * 1.8f), rw, .8f, WHITE, 0); return; }
        fit(hud, t.wie(), rx, o, rw, 1.3f, GOLD, 0); fit(hud, "ZUNEIGUNG " + t.herzen() + " VON 10", rx, o - m * 2.4f, rw, .8f, WHITE, 0); balken(hud, rx, o - m * 4.2f, rw, m * .7f, t.herzen() / 10f, 1, .45f, .6f); fit(hud, "SATT", rx, o - m * 5, rw, .8f, WHITE, 0); balken(hud, rx, o - m * 6.8f, rw, m * .7f, t.hunger, .5f, .85f, .4f);
        float bh = Math.min(m * 2.6f, (h - m * 8) / 3 - g), by = o - m * 7.6f - bh, bw = (rw - g) / 2; btn(hud, rx, by, bw, bh, "FÜTTERN", .9f, .2f, .5f, .3f, 20); btn(hud, rx + bw + g, by, bw, bh, "NAME", .9f, .28f, .33f, .45f, 21); by -= bh + g; float b3 = (rw - 2 * g) / 3; for (int i = 0; i < 3; i++) btn(hud, rx + i * (b3 + g), by, b3, bh, new String[]{"SITZ", "ROLLE", "MÄNNCHEN"}[i], .8f, .45f, .3f, .15f, 31 + i);
    }
    private static void balken(Hud hud, float x, float y, float w, float h, float f, float r, float g, float b) { box(hud, x, y, w, h, .1f, .12f, .16f, 1); box(hud, x, y, w * Math.max(.02f, Math.min(1, f)), h, r, g, b, 1); }
    @Override protected void press(int id) {
        if (id >= 100) { if (world.player.vehicle != null) { say("DAFÜR MUSST DU AUSSTEIGEN", 2); return; } closePhone.run(); Gesten.los(world.player, id - 100); if (Netz.zusammen()) Netz.inst.sende("GE|" + (id - 100)); return; }
        Haustier t = Haustier.get(world); if (id < 6) t.waehle(id); else if (id == 20) say(t.fuettern(), 2); else if (id == 21) Gdx.input.getTextInput(new Input.TextInputListener() { @Override public void input(String s) { Gdx.app.postRunnable(() -> t.nenne(s)); } @Override public void canceled() { } }, ch.blockcity.ui.Sprache.t("Wie soll dein Tier heissen?"), t.name, ch.blockcity.ui.Sprache.t("Höchstens 12 Zeichen")); else if (id > 30) { closePhone.run(); t.trick(id - 30); }
    }
}
