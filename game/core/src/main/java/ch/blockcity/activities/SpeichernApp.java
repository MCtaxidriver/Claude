package ch.blockcity.activities;

import ch.blockcity.economy.SaveSystem;
import ch.blockcity.ui.Hud;

/** Handy-App SPEICHERN: Der Spielstand (Geld, Käufe, Häuser, Garagen, Waffen) speichert sich selbst, hier geht es zusätzlich von Hand. */
public class SpeichernApp extends PhoneApp {
    private static final int SAVE = 1, WEG = 2; private float sicher;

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
        hud.drawText(ch.blockcity.Worlds.titel(ch.blockcity.Worlds.current), x + m, y + h - m * 0.5f, 0.9f, GOLD, 0);
        float ty = y + h - m * 0.5f - hud.textHeight(0.9f) * 2.6f, lh = hud.textHeight(0.8f) * 1.9f;
        fit(hud, ch.blockcity.ui.Settings.autosave ? "DAS SPIEL SPEICHERT ALLE 30 SEKUNDEN VON SELBST." : "AUTOSPEICHERN IST IN DEN EINSTELLUNGEN AUSGESCHALTET.", x + m, ty, w - 2 * m, 0.8f, WHITE, 0);
        fit(hud, "AUCH NACH KÄUFEN UND BEIM VERLASSEN DER APP.", x + m, ty - lh, w - 2 * m, 0.8f, WHITE, 0);
        fit(hud, status(world), x + m, ty - lh * 2.6f, w - 2 * m, 0.85f, GREEN, 0);
        if (sicher > 0) sicher -= com.badlogic.gdx.Gdx.graphics.getDeltaTime();
        float bh = h * 0.22f, bw = w * 0.7f; btn(hud, x + (w - bw) / 2, y + h * .06f, bw, bh * .62f, sicher > 0 ? "WIRKLICH? ALLES IN DIESEM SPIELSTAND IST DANN WEG" : "SPIELSTAND ZURÜCKSETZEN", .85f, sicher > 0 ? .7f : .4f, .22f, .22f, WEG);
        btn(hud, x + (w - bw) / 2, y + h * 0.27f, bw, bh, "JETZT SPEICHERN", 1.3f, 0.2f, 0.55f, 0.3f, SAVE);
    }

    @Override
    protected void press(int id) {
        if (id == WEG) { if (sicher > 0) { sicher = 0; closePhone.run(); ch.blockcity.Worlds.zuruecksetzen(ch.blockcity.Worlds.current); } else sicher = 5; return; }
        if (id != SAVE) return;
        SaveSystem ss = SaveSystem.get(world);
        if (ss != null && ss.saveNow()) say("Gespeichert", 2.5f);
        else say("Speichern geht gerade nicht", 2.5f);
    }
}
