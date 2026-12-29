package ch.blockcity;

import ch.blockcity.city.CityGenerator;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Player;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.input.Controls;
import ch.blockcity.render.CameraController;
import ch.blockcity.render.Models;
import ch.blockcity.systems.GameListener;
import ch.blockcity.systems.GameSystem;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

import java.util.Random;

/**
 * Zentraler Spielzustand. Systeme (Verkehr, Polizei, Waffen, Missionen ...) werden in registerSystems() eingetragen.
 * Regeln für parallele Arbeit: in dieser Datei nur kleine, gezielte Änderungen in "eurem" Abschnitt machen.
 */
public class GameWorld {
    /** Steht im Startmenü und in der Begrüssung. Muss zu versionName in android/build.gradle passen. */
    public static final String VERSION = "6.7";
    public final Models models;
    public final CityMap city;
    public final Controls controls;
    public final CameraController camera;
    public final Random rnd = new Random();
    public final Player player;

    public final Array<Vehicle> vehicles = new Array<>();
    /** Alle NPC-Figuren (Fussgänger, Polizisten, Gangster). Der Spieler ist NICHT in dieser Liste. */
    public final Array<Character> npcs = new Array<>();
    public final Array<GameSystem> systems = new Array<>();
    public final Array<GameListener> listeners = new Array<>();

    /** Geld des Spielers in CHF. Nur über addMoney/spendMoney ändern. */
    public int money = 500;
    /** Fahndungslevel 0..5 (wird vom Polizeisystem verwaltet). */
    public int wantedLevel;
    /** Spielzeit in Sekunden seit Start. */
    public float time;
    /** Tageszeit 0..24 (wird von einem Tag/Nacht-System fortgeschrieben, Standard Mittag). */
    public float dayTime = 12f;
    /** true, solange ein Vollbild-Menü (Shop, Karte, Pause) offen ist: Welt pausiert. */
    public boolean paused;

    // Hinweis-Meldungen für das HUD
    public final Array<Toast> toasts = new Array<>();
    /** Mehr Meldungen stehen nie gleichzeitig auf dem Bild. */
    public static final int MELDUNGEN = 3;

    public static class Toast {
        float wartet;
        public String text; public float time; public Color color;
        Toast(String t, float s, Color c) { text = ch.blockcity.ui.Hud.geld(t); time = s; color = c; }
    }

    private final Vector3 tmp = new Vector3();

    public GameWorld(Controls controls, long seed) {
        this.controls = controls; ch.blockcity.render.CityRenderer.neueWelt();
        this.models = new Models();
        this.city = new CityGenerator(seed).generate();
        this.camera = new CameraController();
        this.player = new Player(this);
        player.pos.set(city.playerSpawn);
        city.ich = player.pos;
        player.yaw = (float) Math.PI; // Blick zur Strasse (Norden)
        camera.snapTo(this);
        // Ein Startauto neben dem Spawn
        ch.blockcity.vehicles.VehicleFactory.create(this, "sports", city.playerSpawn.x + 6, city.playerSpawn.z - 6,
                (float) Math.PI / 2f, new Color(0.9f, 0.75f, 0.1f, 1));
        registerSystems();
        toast("Willkommen in Block City " + VERSION + "!", 4f);
    }

    /** Hier tragen die Module ihre Systeme ein. Jeder Bereich hat seinen eigenen Abschnitt. */
    private void registerSystems() {
        // [CITY]
        // [VEHICLES]
        systems.add(new ch.blockcity.vehicles.TrafficSystem());
        // [NPCS]
        systems.add(new ch.blockcity.npc.PickupSystem());
        systems.add(new ch.blockcity.npc.PedestrianSystem());
        systems.add(new ch.blockcity.npc.Staende());
        // [COMBAT]
        systems.add(new ch.blockcity.combat.WeaponSystem(this));
        // [POLICE]
        systems.add(new ch.blockcity.police.WantedSystem(this));
        systems.add(new ch.blockcity.police.PoliceSystem(this));
        // [MISSIONS]
        systems.add(new ch.blockcity.missions.MissionSystem(this));
        systems.add(new ch.blockcity.missions.Achievements(this));
        systems.add(new ch.blockcity.spass.Schwung(this));
        systems.add(new ch.blockcity.story.StorySystem(this));
        // [ECONOMY]
        systems.add(new ch.blockcity.economy.EconomySystem(this));
        systems.add(new ch.blockcity.innen.InnenSystem(this));
        systems.add(new ch.blockcity.economy.TuningShop(this));
        systems.add(new ch.blockcity.economy.ServicePoints());
        systems.add(new ch.blockcity.economy.Immobilien(this));
        systems.add(new ch.blockcity.economy.SaveSystem(this));
        // [HOME]
        systems.add(new ch.blockcity.home.HomeSystem(this));
        systems.add(new ch.blockcity.weather.WeatherSystem(this));
        // [BOATS]
        systems.add(new ch.blockcity.boats.BoatSystem());
        // [AIRCRAFT]
        systems.add(new ch.blockcity.aircraft.AircraftSystem());
        // [ACTIVITIES]
        systems.add(new ch.blockcity.activities.Activities(this));
        systems.add(new ch.blockcity.activities.Challenges(this));
        // [MINIGAMES]
        systems.add(new ch.blockcity.minigames.Minigames(this));
        systems.add(new ch.blockcity.nav.Navigator());
        systems.add(new ch.blockcity.world.Landmarks(this));
        ch.blockcity.activities.Sprungschanzen schanzen = new ch.blockcity.activities.Sprungschanzen(this);
        systems.add(schanzen);
        systems.add(new ch.blockcity.world.Gipfel());
        systems.add(new ch.blockcity.world.Aussenposten(this));
        systems.add(new ch.blockcity.world.Orte(this));
        systems.add(new ch.blockcity.world.Winter(this));
        systems.add(new ch.blockcity.world.Tierpark(this));
        systems.add(new ch.blockcity.npc.Tiere());
        systems.add(new ch.blockcity.weltraum.Weltraum(this));
        if (System.getenv("BLOCKCITY_OHNE_AUSSTELLUNG") == null) systems.add(new ch.blockcity.world.Ausstellung(this));
        ch.blockcity.home.HomeSystem.get(this).neueHaeuser();
        systems.add(new ch.blockcity.world.Heimat(this)); // zuletzt, damit kein anderer Ort verrutscht
        systems.add(new ch.blockcity.economy.Grundbuch(this));
        systems.add(new ch.blockcity.world.Falke(this));
        systems.add(new ch.blockcity.aircraft.Linienflug(this));
        systems.add(new ch.blockcity.world.Skybar(this));
        systems.add(new ch.blockcity.economy.Boerse(this));
        systems.add(new ch.blockcity.economy.Markt(this));
        systems.add(new ch.blockcity.firma.Firma(this));
        systems.add(new ch.blockcity.firma.Campus(this));
        systems.add(new ch.blockcity.politik.Politik(this));
        systems.add(new ch.blockcity.politik.Weltapero(this));
        systems.add(new ch.blockcity.agent.Agentur(this));
        systems.add(new ch.blockcity.vehicles.Autopilot(this));
        systems.add(new ch.blockcity.npc.Finanztyp(this));
        systems.add(new ch.blockcity.aircraft.Ausstellung(this));
        systems.add(new ch.blockcity.verkehr.Bahn(this));
        systems.add(new ch.blockcity.verkehr.Traeger(this));
        systems.add(new ch.blockcity.verkehr.Schiffe(this));
        systems.add(new ch.blockcity.verkehr.UBoot(this));
        systems.add(new ch.blockcity.verkehr.Metro(this));
        systems.add(new ch.blockcity.verkehr.Bus(this));
        systems.add(new ch.blockcity.verkehr.Netzplan(this));
        systems.add(new ch.blockcity.fussball.Stadion(this));
        systems.add(new ch.blockcity.betrieb.Restaurant(this));
        systems.add(new ch.blockcity.betrieb.Bauernhof(this));
        systems.add(new ch.blockcity.betrieb.Hinterzimmer(this));
        systems.add(new ch.blockcity.innen.Leitern(this));
        systems.add(new ch.blockcity.verkehr.Hafenkran(this));
        systems.add(new ch.blockcity.world.LoseSachen(this));
        systems.add(new ch.blockcity.world.Adressen(this));
        systems.add(new ch.blockcity.world.Geheim(this));
        systems.add(new ch.blockcity.spass.Luft(this));
        systems.add(new ch.blockcity.spass.Schatzkarten(this));
        systems.add(new ch.blockcity.spass.Fotojagd(this));
        systems.add(new ch.blockcity.spass.Versteckis(this));
        systems.add(new ch.blockcity.spass.Abriss(this));
        systems.add(new ch.blockcity.anlass.Fasnacht(this));
        systems.add(new ch.blockcity.vehicles.Driftspur(this));
        systems.add(new ch.blockcity.anlass.Katastrophe(this));
        systems.add(new ch.blockcity.verkehr.Taxi(this));
        systems.add(new ch.blockcity.verkehr.Ortstafel(this));
        systems.add(new ch.blockcity.knast.Gefaengnis(this));
        systems.add(new ch.blockcity.netz.Raeuber(this));
        systems.add(new ch.blockcity.tier.Haustier(this));
        systems.add(new ch.blockcity.economy.Batzen(this));
        systems.add(new ch.blockcity.world.Blitzer(this));
        // [DEBUG]
        { ch.blockcity.debug.TestScenario ts = ch.blockcity.debug.TestScenario.create(this); if (ts != null) systems.add(ts); }
        // [UI]
        systems.add(new ch.blockcity.audio.AudioSystem(this));
        for (GameSystem s : systems) if (s instanceof GameListener) listeners.add((GameListener) s);
        tueren();
        ch.blockcity.city.Feinschliff.anwenden(city);
        for (int i = 0; i < schanzen.n; i++) city.fest(schanzen.rx[i], schanzen.rz[i], 4);
        ch.blockcity.betrieb.Bauernhof.get(this).planen();
        ch.blockcity.city.Gelaende.anwenden(city);
        ch.blockcity.world.Gipfel.get(this).aufstellen(this);
        ch.blockcity.politik.Weltapero.get(this).aufstellen();
        ch.blockcity.verkehr.Bahn.get(this).aufstellen();
        ch.blockcity.verkehr.Traeger.get(this).aufstellen();
        ch.blockcity.verkehr.Schiffe.get(this).aufstellen();
        ch.blockcity.knast.Gefaengnis.get(this).aufstellen();
        ch.blockcity.verkehr.Metro.get(this).aufstellen();
        ch.blockcity.fussball.Stadion.get(this).aufstellen();
        ch.blockcity.betrieb.Restaurant.get(this).aufstellen();
        ch.blockcity.betrieb.Bauernhof.get(this).aufstellen();
        ch.blockcity.world.Adressen.get(this).aufstellen();
        ch.blockcity.verkehr.Hafenkran.get(this).aufstellen();
        ch.blockcity.spass.Luft.get(this).aufstellen();
        ch.blockcity.spass.Abriss.get(this).aufstellen();
        ch.blockcity.verkehr.Taxi.get(this).aufstellen();
        ch.blockcity.verkehr.Bus.get(this).aufstellen();
        ch.blockcity.world.Geheim.get(this).aufstellen();
        ch.blockcity.npc.Tiere.get(this).aufstellen(city);
        city.koerperNeu();
    }

    /** Türen erst setzen, wenn alle Orte und Mauern stehen. Kartenziele rücken vor die richtige Tür. */
    private void tueren() {
        city.tueren = new ch.blockcity.innen.Tueren(city);
        ch.blockcity.world.Orte.get(this).nachTueren();
        for (ch.blockcity.innen.Tuer t : city.tueren.alle) {
            // In die Werkstatt fahre ich mit dem Auto, ihr Kreis bleibt auf der Strasse
            if (t.ort != null && !t.ort.type.equals("tuning_shop")) t.ort.pos.set(t.x - t.nx * 2.2f, 0, t.z - t.nz * 2.2f);
        }
        ch.blockcity.npc.Staende.get(this).aufstellen(this);
    }

    /** Liefert ein registriertes System nach Klasse (oder null). */
    @SuppressWarnings("unchecked")
    public <T extends GameSystem> T system(Class<T> type) {
        for (int i = 0; i < systems.size; i++) { GameSystem s = systems.get(i); if (type.isInstance(s)) return (T) s; }
        return null;
    }

    public void update(float dt) {
        boolean imAll = city.fremd != null;
        if (!paused) {
            time += dt;
            player.update(this, controls, dt);
            for (int i = 0; i < vehicles.size; i++) {
                Vehicle v = vehicles.get(i);
                if (imAll && v.pos.x < CityMap.WORLD_SIZE) continue; // auf der Erde steht alles still
                if (v.driver == null && !v.amHaken) v.updateIdle(this, dt);
            }
            for (int i = 0; i < systems.size; i++) {
                if (imAll && !systems.get(i).auchImAll()) continue;
                long p0 = ch.blockcity.debug.Profiler.t();
                systems.get(i).update(this, dt);
                ch.blockcity.debug.Profiler.addSystem(systems.get(i), p0);
            }
            // Entfernen, was markiert ist
            aufraeumen();
        } else if (!imAll && ch.blockcity.netz.Netz.zusammen()) nurStadt(dt);
        camera.update(this, dt);
        for (int i = toasts.size - 1; i >= 0; i--) {
            Toast q = toasts.get(i); if (i < MELDUNGEN) q.time -= dt; else q.wartet += dt; // die unteren warten, bis Platz ist
            if (q.time <= 0 || i >= MELDUNGEN && q.wartet > 5) toasts.removeIndex(i);
        }
    }

    private void aufraeumen() {
        for (int i = vehicles.size - 1; i >= 0; i--) if (vehicles.get(i).removed) vehicles.removeIndex(i);
        for (int i = npcs.size - 1; i >= 0; i--) if (npcs.get(i).removed) npcs.removeIndex(i);
    }

    /** Habe ich ein Menü offen, während andere da sind, leben meine Passanten und Autos weiter. Sonst stünden sie bei allen still. */
    private void nurStadt(float dt) {
        time += dt;
        for (int i = 0; i < vehicles.size; i++) { Vehicle v = vehicles.get(i); if (v.driver == null && !v.amHaken) v.updateIdle(this, dt); }
        for (int i = 0; i < systems.size; i++) {
            GameSystem s = systems.get(i);
            if (s instanceof ch.blockcity.vehicles.TrafficSystem || s instanceof ch.blockcity.npc.PedestrianSystem || s instanceof ch.blockcity.police.PoliceSystem && wantedLevel == 0 || s instanceof ch.blockcity.weather.WeatherSystem) s.update(this, dt);
        }
        aufraeumen();
    }

    /** Schlafen und Kino drehen die Uhr vor. In einer gemeinsamen Stadt läuft sie für alle normal weiter. */
    public void zeitVor(float stunden) {
        if (ch.blockcity.netz.Netz.zusammen()) toast("Zusammen läuft die Uhr normal weiter", 3f); else dayTime = (dayTime + stunden) % 24f;
    }

    // ---------- Hilfsfunktionen für alle Module ----------

    /** Bodenhöhe an (x,z) für einen Körper auf Höhe y (Dächer zählen, wenn man darüber ist). */
    public float groundHeight(float x, float z, float y) {
        int cx = CityMap.cellOf(x), cz = CityMap.cellOf(z);
        float h = city.etagenboden(x, y, z);
        if (h > -900) return h;
        h = city.oben(x, z, y);
        if (h > -500f) return Math.max(h, city.tile(cx, cz) == CityMap.WATER ? -0.6f : city.boden(x, z));
        if (city.innen != null) { float b = city.innen.bodenhoehe(x, y, z); if (b >= 0) return b; }
        if (city.wasser(x, z)) return -0.6f;
        return city.boden(x, z);
    }

    public Vehicle nearestVehicle(Vector3 p, float maxDist) {
        Vehicle best = null; float bd = maxDist * maxDist;
        for (int i = 0; i < vehicles.size; i++) {
            Vehicle v = vehicles.get(i);
            float d = v.pos.dst2(p);
            if (d < bd) { bd = d; best = v; }
        }
        return best;
    }

    public void toast(String text, float seconds) { toast(text, seconds, Color.WHITE); }

    public void toast(String text, float seconds, Color color) {
        if (toasts.size > 6) toasts.removeIndex(0);
        toasts.add(new Toast(text, seconds, color));
    }

    /** Mehr passt nicht aufs Konto, sonst läuft die Zahl über. */
    public static final int MAX_GELD = 2000000000;

    public void addMoney(int amount, String reason) {
        money = (int) Math.max(Integer.MIN_VALUE, Math.min(MAX_GELD, (long) money + amount));
        if (reason != null) toast("+" + amount + " CHF  " + reason, 2.5f, new Color(0.4f, 1f, 0.4f, 1));
        for (int li = 0; li < listeners.size; li++) listeners.get(li).onMoneyChanged(this, amount);
    }

    /** Gibt false zurück, wenn zu wenig Geld da ist. */
    public boolean spendMoney(int amount, String reason) {
        if (money < amount) { toast("Zu wenig Geld (" + amount + " CHF nötig)", 2.5f, new Color(1f, 0.4f, 0.4f, 1)); return false; }
        money -= amount;
        if (reason != null) toast("-" + amount + " CHF  " + reason, 2.5f, new Color(1f, 0.8f, 0.3f, 1));
        for (int li = 0; li < listeners.size; li++) listeners.get(li).onMoneyChanged(this, -amount);
        ch.blockcity.economy.Grundbuch.bezahlt(this, amount, reason);
        return true;
    }

    /** Ein Verbrechen wurde begangen (für Polizei/Fussgänger-Reaktion). severity 1..5. */
    public void reportCrime(String type, Vector3 where, int severity) {
        for (int li = 0; li < listeners.size; li++) listeners.get(li).onCrime(this, type, where, severity);
    }

    public void onActorKilled(Actor victim, Actor killer) {
        for (int li = 0; li < listeners.size; li++) listeners.get(li).onActorKilled(this, victim, killer);
    }

    public void onPlayerEnteredVehicle(Vehicle v) {
        v.benutzt = true;
        for (int li = 0; li < listeners.size; li++) listeners.get(li).onPlayerEnteredVehicle(this, v);
    }

    public void onCarjack(Vehicle v, Character previousDriver) {
        if (v.dienst) return; // mein eigener Dienstwagen
        reportCrime("carjack", v.pos, v.police ? 3 : 1);
        for (int li = 0; li < listeners.size; li++) listeners.get(li).onCarjack(this, v, previousDriver);
    }

    public void respawnPlayer() {
        if (city.fremd != null) { // Auf dem Mond gibt es kein Spital, dafür kostet es nichts
            city.fremd.aufwachen(player.pos);
            player.dead = false; player.health = player.maxHealth; player.knockdownTimer = 0;
            toast("Die Bordapotheke hat dich zusammengeflickt.", 4f, new Color(0.6f, 0.9f, 1f, 1));
            camera.snapTo(this);
            return;
        }
        CityMap.PointOfInterest h = city.nearestPoi("hospital", player.pos);
        player.pos.set(h != null ? h.pos : city.playerSpawn);
        player.dead = false;
        player.health = player.maxHealth;
        player.knockdownTimer = 0;
        int fee = Math.min(money, Math.min(20000, Math.max(100, money / 20)));
        money -= fee;
        int sterne = wantedLevel; wantedLevel = 0;
        toast(fee > 0 ? "Spital: -" + fee + " CHF Behandlungskosten" : "Spital: kostenlos behandelt", 4f, new Color(1f, 0.6f, 0.6f, 1));
        camera.snapTo(this);
        ch.blockcity.activities.Erbe.gestorben(this);
        var auftrag = ch.blockcity.missions.MissionSystem.get(this); if (sterne >= 3 && (auftrag == null || auftrag.active == null) && ch.blockcity.debug.TestScenario.env() == null) ch.blockcity.knast.Gefaengnis.get(this).einsperren(sterne); // die Polizei wartet schon am Bett
        for (int li = 0; li < listeners.size; li++) listeners.get(li).onPlayerRespawn(this);
    }

    public void dispose() {
        models.dispose();
    }
}
