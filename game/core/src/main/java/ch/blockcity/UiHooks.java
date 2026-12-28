package ch.blockcity;

/**
 * Hier registrieren Module ihre HUD-Overlays und Touch-Knöpfe, wenn sie Zugriff auf GameScreen brauchen.
 * Jeder Bereich hat seinen eigenen Abschnitt.
 */
public final class UiHooks {
    private UiHooks() {}

    public static void install(GameScreen s) {
        // [UI]
        s.hud.overlays.insert(0, new ch.blockcity.npc.Sprechblasen()); // unter allen anderen Anzeigen
        // [MISSIONS]
        ch.blockcity.missions.MissionHud.install(s);
        // [ECONOMY]
        ch.blockcity.economy.EconomyHud.install(s);
        ch.blockcity.innen.InnenHud.install(s);
        ch.blockcity.story.StoryHud.install(s);
        ch.blockcity.agent.Agentur.install(s);
        ch.blockcity.vehicles.Autopilot.install(s);
        ch.blockcity.verkehr.Bahn.install(s);
        ch.blockcity.verkehr.Schiffe.install(s);
        s.hud.overlays.add(ch.blockcity.verkehr.Taxi.get(s.world));
        ch.blockcity.verkehr.UBoot.install(s);
        ch.blockcity.verkehr.Metro.install(s);
        ch.blockcity.verkehr.Bus.install(s);
        ch.blockcity.verkehr.Ortstafel.install(s);
        ch.blockcity.verkehr.Netzplan.install(s);
        ch.blockcity.fussball.Stadion.install(s);
        ch.blockcity.betrieb.Bauernhof.install(s);
        ch.blockcity.betrieb.Hinterzimmer.install(s);
        ch.blockcity.verkehr.Hafenkran.install(s);
        ch.blockcity.world.Adressen.install(s);
        ch.blockcity.spass.Luft.install(s);
        ch.blockcity.spass.Versteckis.install(s);
        ch.blockcity.spass.Abriss.install(s);
        ch.blockcity.anlass.Fasnacht.install(s);
        ch.blockcity.anlass.Katastrophe.install(s);
        ch.blockcity.knast.Gefaengnis.install(s);
        s.hud.overlays.add(ch.blockcity.netz.Raeuber.get(s.world));
        // [HOME]
        ch.blockcity.home.HomeHud.install(s);
        ch.blockcity.weather.WeatherHud.install(s);
        // [COMBAT]
        ch.blockcity.combat.CombatHud.install(s.hud, s.touch);
        // [AIRCRAFT]
        ch.blockcity.aircraft.AircraftHud.install(s.hud, s.touch);
        // [POLICE]
        ch.blockcity.police.PoliceHud.install(s.hud);
        // [MINIGAMES]
        ch.blockcity.minigames.Minigames.install(s);
        { ch.blockcity.world.Heimat h = ch.blockcity.world.Heimat.get(s.world); if (h != null) s.hud.overlays.add(h); }
        s.hud.overlays.add(ch.blockcity.aircraft.Linienflug.get(s.world));
        // [NAV]
        ch.blockcity.nav.MapScreen.install(s);
        { ch.blockcity.weltraum.Weltraum a = ch.blockcity.weltraum.Weltraum.get(s.world); if (a != null) s.hud.overlays.insert(1, a); }
        // [ACTIVITIES]
        ch.blockcity.activities.PhoneHud.install(s);
        { ch.blockcity.activities.Challenges c = ch.blockcity.activities.Challenges.get(s.world); if (c != null) s.hud.overlays.add(c); }
    }
}
