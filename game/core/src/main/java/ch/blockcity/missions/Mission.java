package ch.blockcity.missions;

import ch.blockcity.GameWorld;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.render.RenderContext;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/**
 * Basisklasse für Story-Missionen und Nebenjobs.
 * Ablauf: start() -> onStart(); pro Frame update(dt) (ruft succeed()/fail()); render3d() für Marker; cleanup().
 * Ziel-Marker: setTarget(...) setzt Wegpunkt (Minimap/Karte), 3D-Pfeil und Lichtsäule.
 */
public abstract class Mission {
    public enum State { IDLE, RUNNING, SUCCESS, FAILED }

    public final String id;
    public String title;
    /** Name der Auftraggeberin / des Auftraggebers. */
    public String giver = "";
    /** Einleitungstext im Startdialog. */
    public String intro = "";
    /** Text bei Erfolg. */
    public String successText = "";
    public int reward;
    /** Nebenjob (wiederholbar, keine Story). */
    public boolean isJob;

    // Laufzeit
    public State state = State.IDLE;
    protected MissionSystem ms;
    protected GameWorld w;
    /** Aktueller Auftrag (HUD). */
    public String objective = "";
    /** Zusatzzeile (HUD), z.B. Job-Statistik. */
    public String info;
    /** Restzeit in Sekunden, < 0 = kein Timer. */
    public float timer = -1f;
    /** Fortschrittsbalken 0..1, < 0 = keiner. */
    public float progress = -1f;
    public float elapsed;
    public final Vector3 target = new Vector3();
    public boolean hasTarget;
    public float targetRadius = 5f;
    public final Color targetColor = new Color(1f, 0.85f, 0.1f, 1);
    /** Lichtsäule am Ziel zeichnen (sonst nur Pfeil). */
    public boolean targetPillar = true;
    public String failReason = "";
    /** Zusätzliche Kartenpunkte (z.B. Sammelobjekte), nur Minimap/Karte. */
    public final Array<Vector3> extra = new Array<>();
    protected int stage;
    /** Verdienst, der bei Erfolg ausgezahlt wird (kann während der Mission angepasst werden). */
    public int payout;

    protected final Array<Vehicle> ownVehicles = new Array<>();
    protected final Array<Character> ownPeople = new Array<>();
    protected final Vector3 tmp = new Vector3();

    protected Mission(String id, String title) {
        this.id = id;
        this.title = title;
    }

    public void start(MissionSystem ms, GameWorld w) {
        this.ms = ms;
        this.w = w;
        state = State.RUNNING;
        stage = 0;
        elapsed = 0;
        timer = -1;
        progress = -1;
        hasTarget = false;
        info = null;
        failReason = "";
        payout = reward;
        targetColor.set(1f, 0.85f, 0.1f, 1);
        targetPillar = true;
        targetRadius = 5f;
        ownVehicles.clear();
        ownPeople.clear();
        extra.clear();
        onStart();
    }

    protected abstract void onStart();

    /** Pro Frame (nur während RUNNING). */
    public abstract void update(float dt);

    /** Zusätzliche 3D-Darstellung (Standard: Missionsfiguren). Zielmarker zeichnet das MissionSystem. */
    public void render3d(RenderContext ctx, MarkerRenderer mr) {}

    /** Aufräumen: eigene Fahrzeuge (ohne Spieler) entfernen. */
    public void cleanup() {
        for (Vehicle v : ownVehicles) {
            if (w.player.vehicle == v) continue; // Spieler darf das Auto behalten
            if (v.driver != null && v.driver != w.player) { v.driver.vehicle = null; v.driver = null; }
            if (keepVehicleAfter(v)) continue;
            v.removed = true;
        }
        ownVehicles.clear();
        ownPeople.clear();
    }

    /** Sollen gespawnte Fahrzeuge nach der Mission bleiben (z.B. Belohnungsauto)? */
    protected boolean keepVehicleAfter(Vehicle v) { return false; }

    // ---------- Ereignisse ----------
    public void onActorKilled(Actor victim, Actor killer) {}
    public void onPlayerEnteredVehicle(Vehicle v) {}
    public void onCrime(String type, Vector3 where, int severity) {}

    // ---------- Hilfen ----------
    protected void succeed() { if (state == State.RUNNING) state = State.SUCCESS; }

    protected void fail(String reason) {
        if (state != State.RUNNING) return;
        failReason = reason;
        state = State.FAILED;
    }

    protected void setTarget(float x, float z, float radius) {
        target.set(x, 0, z);
        target.y = w.groundHeight(x, z, 0);
        targetRadius = radius;
        hasTarget = true;
    }

    protected void setTarget(Vector3 p, float radius) { setTarget(p.x, p.z, radius); }

    protected void clearTarget() { hasTarget = false; }

    /** Horizontaler Abstand Spieler -> Punkt. */
    protected float playerDist(float x, float z) {
        return Places.dist2d(w.player.pos, x, z);
    }

    protected float playerDist(Vector3 p) { return playerDist(p.x, p.z); }

    protected boolean playerAtTarget() { return hasTarget && playerDist(target) <= targetRadius; }

    /** Wie {@link #playerDist}, es zählt aber auch, wer mithilft. */
    protected float teamDist(float x, float z) { return Math.min(playerDist(x, z), ch.blockcity.netz.Truppe.helferDistanz(w, x, z, 99)); }
    /** Lohn zwischendurch. Wer mithilft, bekommt gleich viel. */
    protected void lohn(int betrag, String grund) { betrag += ch.blockcity.activities.Faehigkeiten.lohn(betrag); w.addMoney(betrag, grund); ch.blockcity.netz.Truppe.lohn(betrag, grund); }

    protected boolean inCar() {
        Vehicle v = w.player.vehicle;
        return v != null && !v.isAircraft();
    }

    protected float playerSpeed() {
        Vehicle v = w.player.vehicle;
        if (v != null) return Math.abs(v.speed);
        return (float) Math.sqrt(w.player.vel.x * w.player.vel.x + w.player.vel.z * w.player.vel.z);
    }

    /** Spawnt ein Missionsauto (wird beim Aufräumen entfernt, ausser der Spieler sitzt drin). */
    protected Car spawnCar(float x, float z, float yaw, Color paint) {
        Car c = VehicleSpawner.spawnCar(w, "car", x, z, yaw, paint);
        ownVehicles.add(c);
        return c;
    }

    /** Erstellt eine Missionsfigur (nicht in world.npcs, wird von der Mission selbst gezeichnet). */
    protected Character makePerson(float x, float z, Color shirt, Color pants) {
        Character c = new Character();
        c.initModel(w, shirt, pants, null);
        c.pos.set(x, w.groundHeight(x, z, 0), z);
        ownPeople.add(c);
        return c;
    }

    /** Zeichnet eine Figur zu Fuss. */
    protected void drawPerson(RenderContext ctx, Character c) {
        if (c == null || c.instance == null || c.vehicle != null) return;
        if (c.pos.dst2(ctx.cam.position) > 200f * 200f) return;
        c.syncInstance();
        ctx.draw(c.instance, c.pos, 2f);
    }

    /** Lässt eine Figur zur Position laufen (ohne KI-Wegfindung). Gibt true zurück, wenn angekommen. */
    protected boolean walkTo(Character c, float x, float z, float speed, float dt) {
        float dx = x - c.pos.x, dz = z - c.pos.z;
        float d = (float) Math.sqrt(dx * dx + dz * dz);
        if (d < 0.6f) { c.moveWithVelocity(w, 0, 0, dt); return true; }
        c.moveWithVelocity(w, dx / d * speed, dz / d * speed, dt);
        return false;
    }

    /** Hält Missionsfahrzeuge in der Welt, falls ein anderes System sie entfernt hat. */
    void keepAlive() {
        for (int i = 0; i < ownVehicles.size; i++) {
            Vehicle v = ownVehicles.get(i);
            if (v.removed && !v.dead) {
                v.removed = false;
                if (!w.vehicles.contains(v, true)) w.vehicles.add(v);
            }
        }
    }

    /** Gehört dieses Fahrzeug zum Auftrag? */
    public boolean gehoert(Vehicle v) { return ownVehicles.contains(v, true); }

    /** Text für die Missionsliste. */
    public String listLabel() { return title; }

    public static String fmtTime(float s) {
        int t = Math.max(0, (int) Math.ceil(s));
        int m = t / 60, sec = t % 60;
        return m + ":" + (sec < 10 ? "0" : "") + sec;
    }
}
