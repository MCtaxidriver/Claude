package ch.blockcity.missions;

import ch.blockcity.GameWorld;
import ch.blockcity.activities.Activities;
import ch.blockcity.activities.Gangster;
import ch.blockcity.aircraft.AircraftSystem;
import ch.blockcity.aircraft.Airplane;
import ch.blockcity.aircraft.Helicopter;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.boats.Boat;
import ch.blockcity.economy.EconomySystem;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.systems.GameListener;
import ch.blockcity.systems.GameSystem;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.Color;

/** Erfolge: ca. 22 Stück, per Ereignissen und Polling verfolgt, in Preferences "blockcity-ach" gespeichert. */
public class Achievements implements GameSystem, GameListener {
    public static final String PREFS = "blockcity-ach";

    // Zähler (Indizes in stat[])
    private static final int S_DRIVE = 0, S_FLY = 1, S_BOAT = 2, S_FOOT = 3, S_EARN = 4, S_JACK = 5, S_GANG = 6, S_BOATS_SUNK = 7,
            S_CHUTE = 8, S_DEATH = 9, S_KILLS = 10, S_HELI = 11, S_STAR5 = 12, N_STATS = 13;

    private static final String[] NAME = {
            "Erster Diebstahl", "Kilometerfresser", "Stuntlehrling", "Stuntprofi", "Schatzsucher", "Schatzkönig",
            "Fünf Sterne Hölle", "Millionär", "Reich", "Korbjäger", "Strike!", "Pilot", "Langstreckenflieger",
            "Bootsversenker", "Seebär", "Fallschirmspringer", "Bandenschreck", "Immobilienhai", "Erste Pleite", "Marathon",
            "Heli-Held", "Dreisternemenü", "Zombiejäger", "Autoverwerter",
            "Inselrunde", "Monopolist", "Falkenhorst", "Alleskönner", "Halbe Stadt", "Börsenfuchs", "Lottokönig", "Geblitzt", "Höhenflug", "Milliardär",
            "Über den Wolken", "Gründer", "Weltneuheit", "Industriekapitän", "Ausgeliefert", "Selbstläufer", "Bitte einsteigen", "Weltgewandt", "Multiple Hundert", "Nullkommasieben", "Trägerlandung", "Alles fährt", "Ausbrecher", "Fluchthelfer", "Bester Freund", "Tiefenrausch", "Schatztaucher", "Untergetaucht", "Pendler", "Tambour", "Maskensammler", "Lebensretter", "Schutzengel", "Erster Sieg", "Kanterniederlage", "Schweizermeister", "Wirt", "Fünf Sterne", "Landei", "Käsebaron", "Vom Hof auf den Tisch", "Konzernchef", "Hausarmee", "Schluss mit lustig", "Querfahrer", "Fast echt", "Kofferträger", "Landratte ahoi", "Untertauchen mit Stil", "Falsch verbunden", "Walbekanntschaft", "Schwindelfrei", "Aufräumdienst", "Kranführerin", "Flughörnchen", "Vom Winde verweht", "Stille Post", "Spürnase", "Der grosse Coup", "Hafenmeisterin", "Kein Stein auf dem andern", "Kartenleser", "Drei Bilder am Tag", "Nochmal!", "Gleis null", "Steter Tropfen", "Am Bart gezupft", "Königlich gelöchert", "Nicht gefunden", "Sie waren hier", "Nichts bleibt verborgen"};
    private static final String[] DESC = {
            "Ein Auto klauen", "100 km mit dem Auto fahren", "Einen Stuntsprung schaffen", "10 Stuntsprünge schaffen",
            "5 Geldkoffer finden", "Alle Geldkoffer finden", "30 s mit 5 Sternen überleben", "1000000 CHF insgesamt verdienen",
            "100000 CHF gleichzeitig besitzen", "10 Punkte in einer Basketball-Runde", "Im Bowling einen Strike werfen",
            "Mit einem Flugzeug abheben", "50 km fliegen", "Ein Boot versenken", "5 km mit dem Boot fahren",
            "Mit dem Fallschirm abspringen", "10 Bandenmitglieder ausschalten", "Eine Immobilie kaufen", "Zum ersten Mal ausgeschaltet werden",
            "10 km zu Fuss laufen", "10 km mit dem Heli fliegen", "3 Sterne Fahndung erreichen", "Welle 5 im Zombie-Modus erreichen", "5 Autos in der Autoverwertung verkaufen",
            "Einmal um die ganze Karte fahren", "Eine ganze Strasse besitzen", "Die Villa auf dem Falkenfelsen kaufen", "In allen sechs Jobs arbeiten", "50 Immobilien besitzen", "50000 CHF Gewinn mit einem Aktienverkauf", "Den Jackpot knacken", "Mit 250 km/h in den Radarkasten fahren", "Mit dem Fluganzug über 600 km/h fliegen", "1000000000 CHF besitzen",
            "In die Skybar auf dem Hochwil Tower fahren", "Eine Firma gründen", "Eine Firma auf Stufe 10 ausbauen", "Eine Firma auf Stufe 7 ausbauen", "30 Kunden mit dem Lastwagen der Firma beliefern", "Eine Firma zwölf Minuten lang laufen lassen", "Auf der Karte ein Taxi bestellen", "Mit allen Gästen am Gipfeltreffen reden", "Dem Finanztyp zuhören, bis er fertig ist", "Den Fall Nullkommasieben abschliessen", "Auf dem Flugzeugträger landen", "Alle Einsätze auf Schiene, Wasser und in der Luft", "Von der Insel Sturmfels fliehen", "Einen Mitspieler aus dem Gefängnis holen", "Ein Haustier aufnehmen", "Vier Roboterhaie versenken", "Zehn Schatztruhen bergen", "In der Metro alle Sterne loswerden", "Fünf Mal Metro fahren", "In der Guggenmusik den Takt halten", "Alle sechs Masken besitzen", "Bei einer Katastrophe alle acht retten", "25 Leute retten", "Ein Fussballspiel gewinnen", "Mit fünf Toren Unterschied gewinnen", "Mit dem eigenen Club Meister werden", "Das Restaurant kaufen", "Fünf Sterne vom Kritiker", "Den Bauernhof kaufen", "Dreissig Laib Käse verkaufen", "Hofkäse ins eigene Restaurant liefern", "Drei Firmen gleichzeitig führen", "Einen Kampfpanzer in der eigenen Garage parkieren", "Alle drei Tyrannen besiegen", "150 Meter am Stück driften", "Den Keller mit Hinterausgang auf Stufe 5 ausbauen", "Zum ersten Mal Ware ausliefern, die fast echt ist", "An Bord der Jacht Seerösli gehen", "Im Tiefblau unter dem Meer essen", "Das Passwort für den Klub Nummer 13 wissen", "Im Tiefblau höflich ans Glas klopfen", "Über eine Leiter auf mehr als 40 Meter klettern", "25 Bänke, Kübel und Hydranten umfahren", "Ein Schiff mit dem Hafenkran beladen", "Mit dem Wingsuit durch alle zehn Ringe fliegen", "Einen Sandsack vom Ballon genau aufs Kreuz werfen", "Beim Versteckis bis zum Schluss unentdeckt bleiben", "Beim Versteckis alle finden", "Den grossen Coup durchziehen", "Ein Kranduell gewinnen", "Ein ganzes Haus mit der Abrissbirne umhauen", "Fünf Schätze nach Karte ausgraben", "An einem Tag alle drei Motive fotografieren", "Eine Wiederholung anschauen", "Geheim: Eine Uhr ohne Bahnhof", "Geheim: Beim dritten Franken", "Geheim: Jemand im Vorgarten ist kitzlig", "Geheim: In den Bergen hineinbeissen", "Geheim: Diese Kachel flackert", "Geheim: Mitternacht im Kornfeld", "Alle sechs Geheimnisse finden"};
    public static final int N = NAME.length;

    private final GameWorld world;
    private final boolean[] done = new boolean[N];
    private final float[] stat = new float[N_STATS];
    private float lastX, lastZ, star5, slow, saveT;
    private boolean init, dirty, wasChute;
    private final Boat[] seenBoats = new Boat[48];
    private int seenN;
    private Preferences prefs;

    public static Achievements get(GameWorld w) { return w.system(Achievements.class); }

    public Achievements(GameWorld w) {
        world = w;
        try {
            prefs = Gdx.app != null ? Gdx.app.getPreferences(ch.blockcity.Worlds.prefs(PREFS)) : null;
            if (prefs != null) {
                for (int i = 0; i < N; i++) done[i] = prefs.getBoolean("a" + i, false);
                for (int i = 0; i < N_STATS; i++) stat[i] = prefs.getFloat("s" + i, 0f);
            }
        } catch (Throwable ignored) { }
    }

    public String name(int i) { return NAME[i]; }
    public String desc(int i) { return DESC[i]; }
    public boolean unlocked(int i) { return done[i]; }

    public int unlockedCount() {
        int n = 0;
        for (boolean b : done) if (b) n++;
        return n;
    }

    /** Erfolg nach Namen freischalten, für die neueren Systeme. */
    public static void gib(GameWorld w, String name) { Achievements a = get(w); if (a != null) for (int i = 0; i < N; i++) if (NAME[i].equals(name)) a.unlock(i); }
    private float seltenT;
    private void selten(GameWorld w) {
        ch.blockcity.economy.Grundbuch g = ch.blockcity.economy.Grundbuch.get(w);
        if (g == null) return;
        if (!done[25]) for (int s = 0; s < g.strassen(); s++) if (g.monopol(s)) { unlock(25); break; }
        if (ch.blockcity.home.HomeSystem.get(w).hatFalkenhorst()) unlock(26);
        if (g.anzahl() >= 50) unlock(28);
        if (w.money >= 1000000000) unlock(33);
        if (ch.blockcity.minigames.Minigames.bestInselMs > 0) unlock(24);
    }

    private void unlock(int i) {
        if (done[i]) return;
        done[i] = true; dirty = true;
        world.toast("ERFOLG: " + NAME[i], 4f, new Color(1f, 0.85f, 0.2f, 1));
        AudioSystem.play(world, "erfolg", 0.9f);
        save();
    }

    private void save() {
        dirty = false;
        if (prefs == null) return;
        for (int i = 0; i < N; i++) prefs.putBoolean("a" + i, done[i]);
        for (int i = 0; i < N_STATS; i++) prefs.putFloat("s" + i, stat[i]);
        prefs.flush();
    }

    // ---------------- Ereignisse ----------------
    @Override public void onCarjack(GameWorld w, Vehicle v, Character prev) { stat[S_JACK]++; unlock(0); }

    @Override public void onMoneyChanged(GameWorld w, int delta) {
        if (delta > 0) { stat[S_EARN] += delta; dirty = true; if (stat[S_EARN] >= 1000000f) unlock(7); }
    }

    @Override public void onActorKilled(GameWorld w, Actor victim, Actor killer) {
        if (killer != w.player) return;
        stat[S_KILLS]++;
        if (victim instanceof Gangster && ++stat[S_GANG] >= 10) unlock(16);
        dirty = true;
    }

    @Override public void onPlayerRespawn(GameWorld w) { stat[S_DEATH]++; unlock(18); }

    // ---------------- Polling ----------------
    @Override public void update(GameWorld w, float dt) {
        if (dt <= 0) return;
        float px = w.player.pos.x, pz = w.player.pos.z;
        if (!init) { init = true; lastX = px; lastZ = pz; }
        float dx = px - lastX, dz = pz - lastZ;
        lastX = px; lastZ = pz;
        float d = (float) Math.sqrt(dx * dx + dz * dz);
        if (d < 60f && !w.player.dead) {
            Vehicle v = w.player.vehicle;
            if (v == null) { stat[S_FOOT] += d; if (stat[S_FOOT] >= 10000f) unlock(19); }
            else if (v instanceof ch.blockcity.aircraft.Aircraft) {
                if (v.isAircraftAirborne()) {
                    stat[S_FLY] += d;
                    if (v instanceof Helicopter) { stat[S_HELI] += d; if (stat[S_HELI] >= 10000f) unlock(20); }
                    else if (v instanceof Airplane) unlock(11);
                    if (stat[S_FLY] >= 50000f) unlock(12);
                }
            } else if (v instanceof Boat) { stat[S_BOAT] += d; if (stat[S_BOAT] >= 5000f) unlock(14); }
            else { stat[S_DRIVE] += d; if (stat[S_DRIVE] >= 100000f) unlock(1); }
        }
        if ((seltenT -= dt) < 0) { seltenT = 3; selten(w); }
        if (ch.blockcity.world.Falke.nitro() && w.player.vel.len() > 167) unlock(32);
        // Wanted
        if (w.wantedLevel >= 3) unlock(21);
        if (w.wantedLevel >= 5 && !w.player.dead) {
            star5 += dt;
            if (star5 >= 30f) unlock(6);
        } else star5 = 0f;
        // Fallschirm
        AircraftSystem as = AircraftSystem.get(w);
        boolean chute = as != null && as.isParachuting();
        if (chute && !wasChute) { stat[S_CHUTE]++; unlock(15); }
        wasChute = chute;
        // Geld
        if (w.money >= 100000) unlock(8);

        slow += dt;
        if (slow >= 0.5f) {
            slow = 0f;
            Activities a = Activities.get(w);
            if (a != null) {
                if (a.stunts.stuntsDone >= 1) unlock(2);
                if (a.stunts.stuntsDone >= 10) unlock(3);
            }
            ch.blockcity.world.Landmarks lm = ch.blockcity.world.Landmarks.get(w);
            if (lm != null) {
                if (lm.kfound >= 5) unlock(4);
                if (lm.kfound >= lm.kofferTotal()) unlock(5);
            }
            // [MINIGAMES] Minigame-Erfolge
            if (ch.blockcity.minigames.Minigames.bestBasket >= 10) unlock(9);
            if (ch.blockcity.minigames.Minigames.strikesTotal >= 1) unlock(10);
            if (ch.blockcity.minigames.Minigames.bestWave >= 5) unlock(22);
            if (ch.blockcity.minigames.Minigames.carsSold >= 5) unlock(23);
            pollBoats(w);
            saveT += 0.5f;
            if (!done[17] && saveT >= 2f) {
                EconomySystem es = EconomySystem.get(w);
                ch.blockcity.home.HomeSystem hs = ch.blockcity.home.HomeSystem.get(w);
                if ((es != null && !es.ownedCsv().isEmpty()) || (hs != null && hs.boughtCount() > 0)) unlock(17);
                saveT = 0f;
            }
        }
        if (dirty && (int) (w.time) % 30 == 0 && slow < 0.05f) save();
    }

    private void pollBoats(GameWorld w) {
        for (int i = 0; i < w.vehicles.size; i++) {
            Vehicle v = w.vehicles.get(i);
            if (!(v instanceof Boat) || !(v.exploded || v.dead)) continue;
            boolean seen = false;
            for (int k = 0; k < seenN; k++) if (seenBoats[k] == v) { seen = true; break; }
            if (seen) continue;
            if (seenN >= seenBoats.length) seenN = 0;
            seenBoats[seenN++] = (Boat) v;
            float dx = v.pos.x - w.player.pos.x, dz = v.pos.z - w.player.pos.z;
            if (dx * dx + dz * dz < 90f * 90f) { stat[S_BOATS_SUNK]++; unlock(13); }
        }
    }
}
