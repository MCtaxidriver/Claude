package ch.blockcity.economy;

import ch.blockcity.GameWorld;
import ch.blockcity.combat.Weapon;
import ch.blockcity.combat.WeaponSystem;
import ch.blockcity.missions.MissionSystem;
import ch.blockcity.systems.GameSystem;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;

/** Speichert/lädt Spielstand (Preferences "blockcity-save"): Geld, Missionen, Immobilien, Kleider, Waffen. Autosave alle 60 s. */
public class SaveSystem implements GameSystem {
    public static final String PREFS = "blockcity-save";
    private final GameWorld world;
    private float timer;
    private final StringBuilder sb = new StringBuilder();
    /** Grundbuch aus dem Spielstand. Es entsteht nach mir und holt sich den Text selber. */
    String grund = "";

    public static SaveSystem get(GameWorld w) { return w.system(SaveSystem.class); }

    public SaveSystem(GameWorld w) {
        this.world = w;
        ch.blockcity.activities.Erbe.neu(); ch.blockcity.world.Falke.neu();
        try { load(); } catch (Throwable t) { /* kaputter Spielstand: ignorieren */ }
    }

    private Preferences prefs() {
        String sc = ch.blockcity.debug.TestScenario.env();
        if (sc != null && !"saveload".equals(sc)) return null; // [DEBUG] Testlaeufe nicht speichern
        return Gdx.app != null ? Gdx.app.getPreferences("saveload".equals(sc) ? PREFS + "-test" : ch.blockcity.Worlds.prefs(PREFS)) : null;
    }

    /** Nach einem Kauf, beim Verlassen und alle 30 Sekunden. Abschalten kann ich es in den Einstellungen. */
    public void save() {
        if (!ch.blockcity.ui.Settings.autosave) return;
        try { saveNow(); } catch (RuntimeException e) { Gdx.app.error("SaveSystem", "Autospeichern fehlgeschlagen", e); }
    }

    /** Spieltag-Zeit (world.time) des letzten Speicherns, -1 = in dieser Sitzung noch nie. */
    public float lastSaved = -1f;

    /** Spielstand jetzt schreiben (Geld, Käufe, Häuser, Garagen, Waffen). Gibt false, wenn nicht möglich. */
    public boolean saveNow() {
        if (world.player.dead) return false;
        write();
        ch.blockcity.home.HomeSystem hs = ch.blockcity.home.HomeSystem.get(world);
        if (hs != null) hs.writePrefs();
        ch.blockcity.firma.Firma f = ch.blockcity.firma.Firma.erste(world);
        if (f != null && !ch.blockcity.Worlds.weg) f.schreibePrefs();
        lastSaved = world.time;
        return true;
    }

    private void write() {
        Preferences p = prefs();
        if (p == null) return;
        if (ch.blockcity.Worlds.weg) return;
        if (ch.blockcity.debug.TestScenario.env() == null && !ch.blockcity.Worlds.exists(ch.blockcity.Worlds.current)) return; // keine Welt gewählt
        GameWorld w = world;
        p.putInteger("version", 1);
        p.putInteger("money", w.money);
        MissionSystem ms = MissionSystem.get(w);
        if (ms != null) p.putString("missions", ms.completedCsv());
        EconomySystem es = EconomySystem.get(w);
        if (es != null) {
            p.putString("props", es.ownedCsv());
            p.putInteger("shirt", es.shirt);
            p.putInteger("pants", es.pants);
            p.putInteger("hatsOwned", es.hatsOwned); p.putInteger("glassesOwned", es.glassesOwned);
            p.putInteger("hat", es.hat); p.putInteger("glasses", es.glasses);
            p.putInteger("bank", es.bank);
            p.putString("mycars", es.carsCsv());
            p.putInteger("boats", es.boatMask); p.putInteger("aircraft", es.acMask);
        }
        ch.blockcity.economy.Immobilien im = ch.blockcity.economy.Immobilien.get(w);
        if (im != null) p.putInteger("immo", im.mask());
        p.putInteger("mgBb", ch.blockcity.minigames.Minigames.bestBasket);
        p.putInteger("mgBowl", ch.blockcity.minigames.Minigames.bestBowl);
        p.putInteger("mgWave", ch.blockcity.minigames.Minigames.bestWave);
        ch.blockcity.weltraum.Weltraum all = ch.blockcity.weltraum.Weltraum.get(w);
        if (all != null) { p.putInteger("mondKristalle", all.kristalle); p.putBoolean("ufo", all.ufoMein); p.putInteger("mondRennen", all.kraterMs); p.putInteger("mondGolf", all.golfRekord); p.putInteger("schoggi", all.stationRekord); p.putInteger("perlen", all.perlen); p.putBoolean("kraken", all.krakenBesiegt); }
        p.putInteger("jobsDone", ch.blockcity.activities.MissionenApp.done);
        p.putInteger("haare", w.player.haarfarbe); p.putInteger("museum", ch.blockcity.world.Sammlung.gezeigt); p.putInteger("frisur", w.player.frisur); p.putInteger("bart", w.player.bart);
        WeaponSystem ws = WeaponSystem.get(w);
        p.putInteger("boxStufe", ch.blockcity.minigames.Freizeit.boxStufe);
        p.putInteger("schirme", w.player.fallschirme);
        p.putBoolean("jetpack", w.player.jetpack); p.putBoolean("jetpackAn", w.player.jetpackAn);
        if (ws != null) {
            sb.setLength(0);
            for (int i = 0; i < WeaponSystem.N; i++) {
                boolean leih = i == Weapon.PISTOL && ws.eigenePistole != -2;
                if (!ws.owned[i] || i == Weapon.FISTS || leih && ws.eigenePistole < 0) continue;
                if (sb.length() > 0) sb.append(',');
                sb.append(i).append(':').append(leih ? ws.eigenePistole : ws.totalAmmo(i));
            }
            p.putString("weapons", sb.toString());
        }
        ch.blockcity.activities.Erbe.schreiben(p);
        Grundbuch g = Grundbuch.get(w);
        if (g != null) p.putString("grund", g.speichern());
        p.putInteger("falke", (ch.blockcity.world.Falke.besitzt ? 1 : 0) + (ch.blockcity.world.Falke.an ? 2 : 0));
        p.flush();
    }

    /** Fortschritt im All. Der Weltraum entsteht nach mir und holt sich seine Werte selber. */
    public void ladeWeltraum(ch.blockcity.weltraum.Weltraum all) {
        Preferences p = prefs();
        if (p == null || !p.contains("version")) return;
        all.kristalle = p.getInteger("mondKristalle", 0); all.ufoMein = p.getBoolean("ufo", false); all.kraterMs = p.getInteger("mondRennen", 0);
        all.golfRekord = p.getInteger("mondGolf", 0); all.stationRekord = p.getInteger("schoggi", 0); all.perlen = p.getInteger("perlen", 0); all.krakenBesiegt = p.getBoolean("kraken", false);
    }

    /** Es gab noch keinen Stand: Diese Welt ist ganz neu. */
    public boolean neueWelt;
    public void load() {
        Preferences p = prefs();
        if (p == null || !p.contains("version")) { neueWelt = true; return; }
        GameWorld w = world;
        w.money = p.getInteger("money", w.money);
        ch.blockcity.activities.Erbe.lesen(p);
        grund = p.getString("grund", "");
        int fa = p.getInteger("falke", 0); ch.blockcity.world.Falke.besitzt = (fa & 1) != 0; ch.blockcity.world.Falke.an = fa == 3;
        MissionSystem ms = MissionSystem.get(w);
        if (ms != null) ms.loadCompleted(p.getString("missions", ""));
        EconomySystem es = EconomySystem.get(w);
        if (es != null) { es.load(p.getString("props", ""), p.getInteger("shirt", 0), p.getInteger("pants", 0), p.getInteger("bank", 0)); es.loadCars(p.getString("mycars", "")); es.boatMask = p.getInteger("boats", 0); es.acMask = p.getInteger("aircraft", 0); es.loadAcc(p.getInteger("hatsOwned", 0), p.getInteger("glassesOwned", 0), p.getInteger("hat", 0), p.getInteger("glasses", 0)); }
        ch.blockcity.economy.Immobilien im = ch.blockcity.economy.Immobilien.get(w);
        if (im != null) im.setMask(p.getInteger("immo", 0));
        ch.blockcity.minigames.Minigames.bestBasket = Math.max(ch.blockcity.minigames.Minigames.bestBasket, p.getInteger("mgBb", 0));
        ch.blockcity.minigames.Minigames.bestBowl = Math.max(ch.blockcity.minigames.Minigames.bestBowl, p.getInteger("mgBowl", 0));
        ch.blockcity.activities.MissionenApp.done = Math.max(ch.blockcity.activities.MissionenApp.done, p.getInteger("jobsDone", 0));
        ch.blockcity.minigames.Minigames.bestWave = Math.max(ch.blockcity.minigames.Minigames.bestWave, p.getInteger("mgWave", 0));
        ch.blockcity.minigames.Freizeit.boxStufe = p.getInteger("boxStufe", 0);
        w.player.fallschirme = p.getInteger("schirme", 0);
        w.player.jetpack = p.getBoolean("jetpack", false); w.player.jetpackAn = p.getBoolean("jetpackAn", true);
        w.player.haare(p.getInteger("haare", -1));
        ch.blockcity.world.Sammlung.gezeigt = p.getInteger("museum", 0);
        w.player.frisieren(p.getInteger("frisur", ch.blockcity.entity.HumanLook.SHORT), p.getInteger("bart", 0));
        w.player.armor = 0f; // Schutzweste gibt es nicht mehr, alte Spielstände starten ohne
        WeaponSystem ws = WeaponSystem.get(w);
        String wp = p.getString("weapons", "");
        if (ws != null && !wp.isEmpty()) {
            for (String s : wp.split(",")) {
                String[] kv = s.split(":");
                if (kv.length == 2) ws.giveWeapon(Integer.parseInt(kv[0]), Integer.parseInt(kv[1]));
            }
        }
    }

    /** Alles löschen (neues Spiel). */
    public void wipe() {
        Preferences p = prefs();
        if (p != null) { p.clear(); p.flush(); }
    }

    @Override
    public void update(GameWorld w, float dt) {
        if ((timer += dt) < 30) return;
        timer = 0;
        save();
    }
}
