package ch.blockcity.activities;

import ch.blockcity.economy.SaveSystem;
import ch.blockcity.ui.Hud;

/** Handy-App SPEICHERN: Der Spielstand (Geld, Käufe, Häuser, Garagen, Waffen) wird nur hier gespeichert. */
public class SpeichernApp extends PhoneApp {
    private static final int SAVE = 1;

    @Override public String title() { return "SPEICHERN"; }

    /** Text "zuletzt gespeichert" für App und Pausemenü. */
    public static String status(ch.blockcity.GameWorld w) {
        SaveSystem ss = SaveSystem.get(w);
        if (ss == null || ss.lastSaved < 0) return "IN DIESER SITZUNG NOCH NICHT GESPEICHERT";
        int min = (int) ((w.time - ss.lastSaved) / 60f);
        return min < 1 ? "GERADE GESPEICHERT" : "ZULETZT GESPEICHERT VOR " + min + " MIN";
    }

    @Override
    protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        hud.drawText("SPIELSTAND SPEICHERN", x + m, y + h - m * 0.5f, 0.9f, GOLD, 0);
        float ty = y + h - m * 0.5f - hud.textHeight(0.9f) * 2.6f, lh = hud.textHeight(0.8f) * 1.9f;
        fit(hud, "GELD, KÄUFE, HÄUSER UND GARAGEN SPEICHERST DU NUR HIER.", x + m, ty, w - 2 * m, 0.8f, WHITE, 0);
        fit(hud, "OHNE SPEICHERN IST ES NACH DEM BEENDEN WEG.", x + m, ty - lh, w - 2 * m, 0.8f, WHITE, 0);
        fit(hud, status(world), x + m, ty - lh * 2.6f, w - 2 * m, 0.85f, GREEN, 0);
        float bh = h * 0.26f, bw = w * 0.7f;
        btn(hud, x + (w - bw) / 2, y + h * 0.14f, bw, bh, "JETZT SPEICHERN", 1.3f, 0.2f, 0.55f, 0.3f, SAVE);
    }

    @Override
    protected void press(int id) {
        if (id != SAVE) return;
        SaveSystem ss = SaveSystem.get(world);
        if (ss != null && ss.saveNow()) say("Gespeichert", 2.5f);
        else say("Speichern geht gerade nicht", 2.5f);
    }
}
