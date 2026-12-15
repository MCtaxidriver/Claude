package ch.blockcity;

/**
 * Hier registrieren Module ihre HUD-Overlays und Touch-Knöpfe, wenn sie Zugriff auf GameScreen brauchen.
 * Jeder Bereich hat seinen eigenen Abschnitt.
 */
public final class UiHooks {
    private UiHooks() {}

    public static void install(GameScreen s) {
        // [UI]
        // [MISSIONS]
        // [ECONOMY]
        // [COMBAT]
        ch.blockcity.combat.CombatHud.install(s.hud, s.touch);
        // [AIRCRAFT]
        // [POLICE]
        ch.blockcity.police.PoliceHud.install(s.hud);
    }
}
