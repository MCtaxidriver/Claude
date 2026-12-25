package ch.blockcity.activities;

import ch.blockcity.entity.Player;
import com.badlogic.gdx.utils.Array;
import ch.blockcity.GameWorld;
import ch.blockcity.entity.Actor;
import ch.blockcity.police.WantedSystem;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameListener;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;

/**
 * Aktivitäten und Zusatzinhalt: Banden, Sammelobjekte (Gartenzwerge), Stuntsprünge, Strassen-Ereignisse
 * und das Handy mit Cheat-Codes. Persistenz über Preferences "blockcity-activities".
 */
public class Activities implements GameSystem, GameListener {
    public static final String PREFS = "blockcity-activities";

    public final Boxes boxes = new Boxes();
    public final Gangs gangs;
    public final Collectibles collectibles;
    public final Stunts stunts;
    public final StreetEvents events;
    public Hud hud;
    public int respect;
    /** Mondgravitation (Cheat). */
    public boolean moon;

    private final float[][] markerPool = new float[48][6];
    private int markerUsed;
    private int prevWanted;
    private boolean clearHeat;
    private float saveTimer;
    /** Zählt jede Mitternacht, damit es Belohnungen nur einmal pro Spieltag gibt. */
    public int spieltag;
    private float tagZeit;
    private boolean wartetAufTag;
    private float letzteZeit = -1;
    private boolean dirty;

    public Activities(GameWorld w) {
        Preferences p = prefs();
        if (p != null) { respect = p.getInteger("respect", 0); spieltag = p.getInteger("spieltag", 0); }
        gangs = new Gangs(this);
        collectibles = new Collectibles(this, w);
        stunts = new Stunts(this, w);
        events = new StreetEvents(this);
    }

    public static Activities get(GameWorld w) { return w.system(Activities.class); }


    static Preferences prefs() {
        try { return Gdx.app != null ? Gdx.app.getPreferences(ch.blockcity.Worlds.prefs(PREFS)) : null; } catch (Throwable t) { return null; }
    }

    void markDirty() { dirty = true; }

    public void addRespect(int n) { respect += n; dirty = true; }

    /** Kartenmarker (vorallokiert). */
    void marker(float x, float z, float r, float g, float b) {
        if (hud == null || markerUsed >= markerPool.length) return;
        float[] m = markerPool[markerUsed++];
        m[0] = x; m[1] = z; m[2] = r; m[3] = g; m[4] = b; m[5] = 0f;
        hud.markers.add(m);
    }

    /** Marker nur für die Minikarte (z.B. Gartenzwerg in der Nähe), nicht auf der grossen Karte. */
    void markerMini(float x, float z, float r, float g, float b) {
        if (hud == null || markerUsed >= markerPool.length) return;
        marker(x, z, r, g, b);
        markerPool[markerUsed - 1][5] = 1f;
    }

    @Override
    public void update(GameWorld w, float dt) {
        Erbe.tick(dt);
        if (clearHeat) { clearHeat = false; WantedSystem.clear(w); }
        prevWanted = w.wantedLevel;
        tagZeit += dt;
        if (letzteZeit >= 0 && w.dayTime < letzteZeit - 12f) { // Ein neuer Tag zählt erst nach zehn gespielten Minuten, sonst wäre Schlafen eine Geldmaschine
            if (tagZeit > 600) { wartetAufTag = false; tagZeit = 0; spieltag++; dirty = true; }
            else wartetAufTag = true;
        } else if (wartetAufTag && tagZeit > 600) { wartetAufTag = false; tagZeit = 0; spieltag++; dirty = true; }
        letzteZeit = w.dayTime;
        gangs.update(w, dt);
        stunts.update(w, dt);
        // Strassenereignisse (Unfall, Bankräuber, Sonderangebot ...) aus: Aufträge gibt es nur noch im Handy
        // events.update(w, dt);
        if (moon && w.player.vehicle == null && !w.player.onGround && !w.player.dead) w.player.vel.y += 16f * dt;
        if (dirty) {
            saveTimer += dt;
            if (saveTimer > 2f) { saveTimer = 0; dirty = false; save(); }
        }
    }

    void save() {
        Preferences p = prefs();
        if (p == null) return;
        p.putInteger("respect", respect);
        p.putInteger("spieltag", spieltag);
        collectibles.save(p);
        stunts.save(p);
        p.flush();
    }

    @Override
    public void onActorKilled(GameWorld w, Actor victim, Actor killer) {
        if (victim instanceof Gangster && killer == w.player) {
            gangs.onKilled(w, (Gangster) victim);
            if (prevWanted == 0) clearHeat = true; // Bandenmitglieder zählen nicht als Mord
        }
    }

    // ---------- Debug (Testszenario "misc"/"gang"/"event") ----------
    private int dbgStep; private float dbgT;
    public void debugRun(GameWorld w, String sc, float dt) {
        dbgT += dt;
        Player p = w.player;
        if (sc.equals("misc")) {
            if (dbgStep == 0) {
                for (String c : new String[] {"1337", "4711", "0800", "8888", "5150", "7007", "1969", "1969", "2400", "9999"}) { PhoneHud.debugCode(c); w.paused = false; }
                System.out.println("[SCN2] cheats done money=" + w.money + " veh#=" + w.vehicles.size);
                dbgStep = 1; dbgT = 0;
            } else if (dbgStep == 1 && dbgT > 1f) {
                int before = collectibles.collected;
                p.pos.set(collectibles.x[0], collectibles.y[0] + 0.1f, collectibles.z[0]); w.camera.snapTo(w);
                dbgStep = 2; dbgT = 0; dbgN = before;
            } else if (dbgStep == 2 && dbgT > 1.5f) {
                System.out.println("[SCN2] gnome collected " + dbgN + " -> " + collectibles.collected + " money=" + w.money);
                dbgStep = 3; dbgT = 0;
                int i = 0; float rx = stunts.rx[i], rz = stunts.rz[i], yaw = stunts.ryaw[i];
                float cx = rx - com.badlogic.gdx.math.MathUtils.sin(yaw) * 30f, cz = rz - com.badlogic.gdx.math.MathUtils.cos(yaw) * 30f;
                ch.blockcity.entity.Car car = ch.blockcity.vehicles.VehicleFactory.create(w, "sports", cx, cz, yaw);
                p.pos.set(cx, 0, cz); p.enterVehicle(w, car); w.camera.snapTo(w);
                dbgN = stunts.stuntsDone;
            } else if (dbgStep == 3) {
                w.controls.moveY = 1f;
                if (dbgT > 8f) { System.out.println("[SCN2] stunts " + dbgN + " -> " + stunts.stuntsDone + " pos=" + p.pos); dbgStep = 4; }
            }
        } else if (sc.equals("gang")) {
            if (dbgStep == 0) {
                com.badlogic.gdx.math.Vector3 t = new com.badlogic.gdx.math.Vector3();
                if (gangs.findTerritory(w, 0, p.pos.x, p.pos.z, t)) {
                    p.pos.set(t.x - 12f, w.groundHeight(t.x - 12f, t.z, 0), t.z); w.camera.snapTo(w);
                    Array<Gangster> crew = gangs.spawnWar(w, 0, t.x, t.z, 5);
                    System.out.println("[SCN2] gang spawned " + crew.size + " at " + t);
                }
                dbgStep = 1; dbgT = 0; dbgF = p.health;
            } else if (dbgStep == 1 && dbgT > 12f) { System.out.println("[SCN2] gang fight: hp " + dbgF + " -> " + p.health + " wanted=" + w.wantedLevel); dbgStep = 2; }
        } else if (sc.startsWith("event")) {
            if (dbgStep == 0) { events.debugStart(w, sc.equals("events") ? 2 + Math.max(1, Math.min(4, Integer.parseInt(ch.blockcity.debug.TestScenario.wert("BLOCKCITY_SCN_ARG", "1")))) : sc.length() > 5 ? sc.charAt(5) - '0' : 0); events.debugFocus(w); dbgStep = 1; dbgT = 0; System.out.println("[SCN2] event active=" + events.active()); }
            if (dbgStep >= 1) events.debugTick(w, dt, System.getenv("BLOCKCITY_SCN_WIN") != null);
            else if (dbgStep == 1 && dbgT > 6f) { System.out.println("[SCN2] event still active=" + events.active()); dbgStep = 2; }
        }
    }
    private int dbgN; private float dbgF;

    @Override
    public void render3d(GameWorld w, RenderContext ctx) {
        markerUsed = 0;
        stunts.render(w, ctx);
        events.render(w, ctx);
    }
}
