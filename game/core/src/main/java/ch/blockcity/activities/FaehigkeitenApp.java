package ch.blockcity.activities;

import ch.blockcity.economy.MenuUi;
import ch.blockcity.ui.Hud;

/** Handy-App FÄHIGKEITEN: alle Stufen, wie ich sie lerne, und Training gegen Punkte oder Geld. */
public final class FaehigkeitenApp extends PhoneApp {
    private static final int PRO = 8, WEITER = 100, ANZUG = 101;
    private int seite;
    @Override public String title() { return "FÄHIGKEITEN"; }

    @Override protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        hud.drawText("FÄHIGKEITEN", x + m, y + h - m * .5f, .9f, GOLD, 0);
        fit(hud, "STUFEN " + Faehigkeiten.gesamt() + (Faehigkeiten.punkte > 0 ? "   PUNKTE FREI: " + Faehigkeiten.punkte : "   NACH OBEN OFFEN"), x + w - m, y + h - m * .5f, w * .6f, .75f, Faehigkeiten.punkte > 0 ? GREEN : GRAY, 2);
        float oben = y + h - m * .5f - hud.textHeight(.9f) - m * .5f, unten = y + m * 3.2f, gap = m * .35f, bw = (w - 2 * m - gap) / 2, rh = (oben - unten - gap * 3) / 4;
        for (int k = 0; k < PRO; k++) {
            int i = seite * PRO + k;
            if (i >= Faehigkeiten.N) break;
            float bx = x + m + k % 2 * (bw + gap), by = oben - (k / 2 + 1) * rh - k / 2 * gap, kw = bw * .27f;
            box(hud, bx, by, bw, rh, .16f, .2f, .28f, 1);
            float f = Faehigkeiten.fortschritt(i), lw = bw - kw - m * 1.6f;
            box(hud, bx + m * .5f, by + rh * .09f, lw, rh * .12f, .08f, .1f, .14f, 1);
            if (f > .02f) box(hud, bx + m * .5f, by + rh * .09f, lw * f, rh * .12f, .3f, .7f, 1f, 1);
            fit(hud, Faehigkeiten.NAME[i] + "  " + Faehigkeiten.stufe(i), bx + m * .5f, by + rh * .92f, lw, .8f, WHITE, 0);
            fit(hud, Faehigkeiten.wirkung(i), bx + m * .5f, by + rh * .64f, lw, .65f, GREEN, 0);
            fit(hud, Faehigkeiten.WIE[i], bx + m * .5f, by + rh * .42f, lw, .6f, GRAY, 0);
            boolean punkt = Faehigkeiten.punkte > 0, geht = punkt || world.money >= Faehigkeiten.trainingspreis(i);
            btn(hud, bx + bw - kw - m * .4f, by + rh * .15f, kw, rh * .7f, punkt ? "1 PUNKT" : MenuUi.chf(Faehigkeiten.trainingspreis(i)).replace("CHF ", ""), .75f, geht ? .2f : .3f, geht ? .52f : .3f, geht ? .32f : .34f, i);
        }
        btn(hud, x + w - m - w * .3f, y + m * .3f, w * .3f, m * 2.6f, "SEITE " + (seite + 1) + "/2  >", .8f, .25f, .3f, .45f, WEITER);
        if (ch.blockcity.world.Falke.besitzt) btn(hud, x + m, y + m * .3f, w * .34f, m * 2.6f, ch.blockcity.world.Falke.an ? "FLUGANZUG ABLEGEN" : "FLUGANZUG ANZIEHEN", .8f, .1f, .45f, .5f, ANZUG);
    }

    @Override protected void press(int id) {
        if (id == WEITER) { seite = 1 - seite; return; }
        if (id == ANZUG) { ch.blockcity.world.Falke.umziehen(world); if (closePhone != null) closePhone.run(); return; }
        if (id < 0 || id >= Faehigkeiten.N) return;
        if (Faehigkeiten.trainieren(world, id)) { say(Faehigkeiten.NAME[id] + " STUFE " + Faehigkeiten.stufe(id), 2); ch.blockcity.audio.AudioSystem.play(world, "ding", .8f); }
        else say("Zu wenig Geld für das Training", 2);
    }
}
