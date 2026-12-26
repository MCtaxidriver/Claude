package ch.blockcity;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;

/**
 * Fünf getrennte Welten. Jede Welt hat eigene Preferences (Geld, Häuser, Autos, Erfolge ...).
 * Welt 1 (Index 0) nutzt die alten Namen, damit bestehende Spielstände erhalten bleiben.
 * Ein Wechsel startet die App neu, damit kein statischer Zustand aus der alten Welt übrig bleibt.
 */
public final class Worlds {
    private Worlds() {}

    public static final int N = 5;
    /** Gerade geladene Welt. */
    public static int current;
    /** Von der Android-Seite gesetzt: startet die App neu. Ohne (Desktop) wird der GameScreen neu gebaut. */
    public static Runnable restarter;

    private static final String[] BASES = {
            ch.blockcity.economy.SaveSystem.PREFS, ch.blockcity.activities.Activities.PREFS,
            ch.blockcity.activities.Challenges.PREFS, ch.blockcity.missions.Achievements.PREFS,
            ch.blockcity.minigames.Minigames.PREFS, "blockcity_landmarks", ch.blockcity.activities.spiele.SpieleApp.PREFS,
            ch.blockcity.story.StorySystem.PREFS, ch.blockcity.world.Gipfel.PREFS, ch.blockcity.world.Winter.PREFS, ch.blockcity.world.Tierpark.PREFS, ch.blockcity.world.Heimat.PREFS, ch.blockcity.economy.Markt.PREFS, ch.blockcity.firma.Firma.PREFS, ch.blockcity.politik.Politik.PREFS, ch.blockcity.missions.Berufe.PREFS, ch.blockcity.world.Ausstellung.PREFS, ch.blockcity.economy.Boerse.PREFS, ch.blockcity.world.Blitzer.PREFS};

    private static Preferences g() {
        try { return Gdx.app != null ? Gdx.app.getPreferences("blockcity-worlds") : null; } catch (Throwable t) { return null; }
    }

    /** Preferences-Name einer Basis für die aktuelle Welt. */
    public static String prefs(String base) { return name(base, current); }

    private static String name(String base, int slot) { return slot == 0 ? base : base + "-w" + slot; }

    public static void init() {
        Preferences p = g();
        if (p == null) return;
        current = Math.max(0, Math.min(N - 1, p.getInteger("current", 0)));
        if (!p.contains("exists0")) {
            // Alter Spielstand vor den Welten: wird zu Welt 1, mit Cheats wie bisher
            boolean old = false;
            try { old = Gdx.app.getPreferences(ch.blockcity.economy.SaveSystem.PREFS).contains("money"); } catch (Throwable ignored) { }
            p.putBoolean("exists0", old);
            p.putBoolean("cheats0", true);
            p.flush();
        }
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
        Preferences p = g();
        if (p != null) { p.putInteger("current", slot); p.putBoolean("autostart", true); p.flush(); }
        if (restarter != null) { restarter.run(); return; }
        Gdx.app.postRunnable(() -> {
            GameScreen old = GameScreen.current;
            current = slot;
            old.game.setScreen(new GameScreen(old.game));
            old.dispose();
        });
    }

    /** Nach einem Wechsel: Titel überspringen? (nur einmal) */
    public static boolean consumeAutostart() {
        Preferences p = g();
        if (p == null || !p.getBoolean("autostart", false)) return false;
        p.putBoolean("autostart", false); p.flush();
        return true;
    }
}
