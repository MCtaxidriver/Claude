package ch.blockcity.activities;

import ch.blockcity.GameWorld;
import ch.blockcity.entity.Vehicle;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;

/** Cheat-Schalter (Handy, Seite CHEATS). Statisch, persistiert in Preferences "blockcity-settings". */
public final class Cheats {
    private Cheats() {}

    public static boolean god, carGod, ammo, noPolice;
    public static GameWorld world;
    private static boolean loaded;

    public static boolean any() { return god || carGod || ammo || noPolice; }

    /** Schadenfrei? (Fahrzeug des Spielers oder eigenes Auto bei AUTO UNZERSTÖRBAR). */
    public static boolean protects(Vehicle v) {
        if (!carGod) return false;
        if (v.driver != null && world != null && v.driver == world.player) return true;
        if (world == null) return false;
        ch.blockcity.economy.EconomySystem eco = ch.blockcity.economy.EconomySystem.get(world);
        return eco != null && eco.isMine(v);
    }

    private static Preferences prefs() {
        try { return Gdx.app != null ? Gdx.app.getPreferences(ch.blockcity.Worlds.prefs(ch.blockcity.economy.SaveSystem.PREFS)) : null; } catch (Throwable t) { return null; }
    }

    public static void load() {
        if (loaded) return;
        loaded = true;
        if (System.getenv("BLOCKCITY_MENU") != null) System.out.println("[WORLD] current=" + ch.blockcity.Worlds.current + " cheatsOn=" + ch.blockcity.Worlds.cheatsOn());
        if (!ch.blockcity.Worlds.cheatsOn()) { god = carGod = ammo = noPolice = false; return; }
        Preferences p = prefs();
        if (p == null) return;
        god = p.getBoolean("cheatGod", false);
        carGod = p.getBoolean("cheatCarGod", false);
        ammo = p.getBoolean("cheatAmmo", false);
        noPolice = p.getBoolean("cheatNoPolice", false);
    }

    public static void save() {
        Preferences p = prefs();
        if (p == null) return;
        try {
            p.putBoolean("cheatGod", god); p.putBoolean("cheatCarGod", carGod);
            p.putBoolean("cheatAmmo", ammo); p.putBoolean("cheatNoPolice", noPolice);
            p.flush();
        } catch (Throwable ignored) { }
    }
}
