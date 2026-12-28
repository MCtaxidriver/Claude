package ch.blockcity;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;

/**
 * Fünf Welten zum Alleinspielen und drei Spielstände für den Mehrspieler, streng getrennt. Jede Welt hat eigene Preferences (Geld, Häuser, Autos, Erfolge ...).
 * Welt 1 (Index 0) nutzt die alten Namen, damit bestehende Spielstände erhalten bleiben.
 * Ein Wechsel startet die App neu, damit kein statischer Zustand aus der alten Welt übrig bleibt.
 */
public final class Worlds {
    private Worlds() {}

    public static final int N = 5;
    /** Plätze ab hier gehören dem Mehrspieler. Allein kommt man nicht hinein, und aus den Welten 1 bis 5 kommt niemand ins Netz. */
    public static final int MEHR = 5, NM = 3, ALLE = MEHR + NM;
    public static boolean istMehr(int slot) { return slot >= MEHR; }
    public static boolean istMehr() { return istMehr(current); }
    /** Darf diese Welt ins Netz? Tests ohne Menü dürfen immer. */
    public static boolean netzErlaubt() { return istMehr() || ch.blockcity.debug.TestScenario.env() != null; }
    /** Im Browser über den QR-Code eines Freundes: gleich mit dem Mehrspieler Spielstand starten. */
    public static boolean nurMehr;
    public static String titel(int slot) { return istMehr(slot) ? "MEHRSPIELER, SPIELSTAND " + (slot - MEHR + 1) : "EINZELSPIELER, WELT " + (slot + 1); }
    /** Zuletzt gewählter Spielstand für den Mehrspieler, sonst der erste, der da ist, sonst -1. */
    public static int mehrSlot() { Preferences p = g(); if (p == null) return -1; int s = p.getInteger("mehr", MEHR); if (istMehr(s) && s < ALLE && exists(s)) return s; for (int i = MEHR; i < ALLE; i++) if (exists(i)) return i; return -1; }
    public static void waehleMehr(int slot) { Preferences p = g(); if (p != null) { p.putInteger("mehr", slot); p.flush(); } }
    /** Neuer Spielstand als Kopie einer anderen Welt. Danach laufen beide getrennt weiter. */
    public static void kopiere(int von, int nach) {
        create(nach, false);
        for (String b : BASES) try { Preferences a = Gdx.app.getPreferences(name(b, von)), c = Gdx.app.getPreferences(name(b, nach)); for (java.util.Map.Entry<String, ?> e : a.get().entrySet()) { Object o = e.getValue(); if (o instanceof Boolean x) c.putBoolean(e.getKey(), x); else if (o instanceof Integer x) c.putInteger(e.getKey(), x); else if (o instanceof Long x) c.putLong(e.getKey(), x); else if (o instanceof Float x) c.putFloat(e.getKey(), x); else c.putString(e.getKey(), String.valueOf(o)); } c.flush(); } catch (Throwable ignored) { }
    }
    /** Gerade geladene Welt. */
    public static int current;
    /** Von der Android-Seite gesetzt: startet die App neu. Ohne (Desktop) wird der GameScreen neu gebaut. */
    public static Runnable restarter;

    private static final String[] BASES = {
            ch.blockcity.economy.SaveSystem.PREFS, ch.blockcity.activities.Activities.PREFS,
            ch.blockcity.activities.Challenges.PREFS, ch.blockcity.missions.Achievements.PREFS,
            ch.blockcity.minigames.Minigames.PREFS, "blockcity_landmarks", ch.blockcity.activities.spiele.SpieleApp.PREFS,
            ch.blockcity.story.StorySystem.PREFS, ch.blockcity.world.Gipfel.PREFS, ch.blockcity.spass.Schatzkarten.PREFS, ch.blockcity.spass.Fotojagd.PREFS, ch.blockcity.world.Winter.PREFS, ch.blockcity.world.Tierpark.PREFS, ch.blockcity.betrieb.Hinterzimmer.PREFS, ch.blockcity.world.Heimat.PREFS, ch.blockcity.tier.Haustier.PREFS, ch.blockcity.verkehr.UBoot.PREFS, ch.blockcity.fussball.Stadion.PREFS, ch.blockcity.betrieb.Restaurant.PREFS, ch.blockcity.betrieb.Bauernhof.PREFS, ch.blockcity.anlass.Fasnacht.PREFS, ch.blockcity.anlass.Katastrophe.PREFS, ch.blockcity.economy.Markt.PREFS, ch.blockcity.firma.Firma.PREFS, ch.blockcity.politik.Politik.PREFS, ch.blockcity.missions.Berufe.PREFS, ch.blockcity.world.Ausstellung.PREFS, ch.blockcity.economy.Boerse.PREFS, ch.blockcity.world.Blitzer.PREFS};

    private static Preferences g() {
        try { return Gdx.app != null ? Gdx.app.getPreferences("blockcity-worlds") : null; } catch (Throwable t) { return null; }
    }

    /** Preferences-Name einer Basis für die aktuelle Welt. */
    public static String prefs(String base) { return name(base, current); }

    private static String name(String base, int slot) { return slot == 0 ? base : base + "-w" + slot; }

    public static void init() {
        Preferences p = g();
        if (p == null) return;
        current = Math.max(0, Math.min(ALLE - 1, p.getInteger("current", 0)));
        if (!p.contains("exists0")) {
            // Alter Spielstand vor den Welten: wird zu Welt 1, mit Cheats wie bisher
            boolean old = false;
            try { old = Gdx.app.getPreferences(ch.blockcity.economy.SaveSystem.PREFS).contains("money"); } catch (Throwable ignored) { }
            p.putBoolean("exists0", old);
            p.putBoolean("cheats0", true);
            p.flush();
        }
        if (nurMehr && !istMehr()) { nurMehr = false; int s = mehrSlot(); if (s < 0) create(s = MEHR, false); current = s; p.putInteger("current", s); p.flush(); }
    }

    public static boolean exists(int slot) { Preferences p = g(); return p != null && p.getBoolean("exists" + slot, false); }

    public static boolean cheats(int slot) { Preferences p = g(); return p == null || p.getBoolean("cheats" + slot, false); }

    /** Cheats in der geladenen Welt erlaubt? Ohne gespeicherte Welt (Desktop-Tests) ja. */
    public static boolean cheatsOn() { return !ch.blockcity.activities.Cheats.gesperrt && (!exists(current) || cheats(current)); }

    /** Geld der Welt für die Liste (Bargeld + Bank). */
    public static int money(int slot) {
        try {
            Preferences s = Gdx.app.getPreferences(name(ch.blockcity.economy.SaveSystem.PREFS, slot));
            return s.getInteger("money", 0) + s.getInteger("bank", 0);
        } catch (Throwable t) { return 0; }
    }

    private static void clear(int slot) {
        for (String b : BASES) {
            try { Preferences s = Gdx.app.getPreferences(name(b, slot)); s.clear(); s.flush(); } catch (Throwable ignored) { }
        }
    }

    public static void create(int slot, boolean cheats) {
        Preferences p = g();
        if (p == null) return;
        clear(slot);
        p.putBoolean("exists" + slot, true);
        p.putBoolean("cheats" + slot, cheats);
        p.flush();
    }

    public static void delete(int slot) {
        Preferences p = g();
        if (p == null) return;
        clear(slot);
        p.putBoolean("exists" + slot, false);
        p.flush();
    }

    /** Welt laden: merken, direkt ins Spiel starten lassen und neu starten. */
    public static void load(int slot) {
        Preferences p = g(); if (!istMehr(slot) && ch.blockcity.netz.Netz.leitung != null) { if (ch.blockcity.netz.Netz.inst != null) ch.blockcity.netz.Netz.inst.mehr.trennen(); else ch.blockcity.netz.Netz.leitung.schliessen(); } if (istMehr(slot)) waehleMehr(slot);
        if (p != null) { p.putInteger("current", slot); p.putBoolean("autostart", true); p.flush(); }
        if (restarter != null) { restarter.run(); return; }
        Gdx.app.postRunnable(() -> {
            GameScreen old = GameScreen.current;
            current = slot;
            old.game.setScreen(new GameScreen(old.game));
            old.dispose();
        });
    }

    /** Mehrspieler Spielstand auf Anfang. Ist er gerade geladen, starte ich neu ins Hauptmenü, sonst speichert die alte Stadt wieder darüber. */
    public static void zuruecksetzen(int slot) {
        boolean mitCheats = cheats(slot); if (slot != current) { create(slot, mitCheats); return; } if (ch.blockcity.netz.Netz.leitung != null) { if (ch.blockcity.netz.Netz.inst != null) ch.blockcity.netz.Netz.inst.mehr.trennen(); else ch.blockcity.netz.Netz.leitung.schliessen(); } weg = true; create(slot, mitCheats); if (restarter != null) { restarter.run(); return; }
        Gdx.app.postRunnable(() -> { GameScreen old = GameScreen.current; weg = false; old.game.setScreen(new GameScreen(old.game)); old.dispose(); });
    }
    /** Der geladene Stand ist gelöscht, nichts mehr speichern. */
    public static boolean weg;

    /** Nach einem Wechsel: Titel überspringen? (nur einmal) */
    public static boolean consumeAutostart() {
        Preferences p = g();
        if (p == null || !p.getBoolean("autostart", false)) return false;
        p.putBoolean("autostart", false); p.flush();
        return true;
    }
}
