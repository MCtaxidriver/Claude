package ch.blockcity.missions;

import ch.blockcity.GameWorld;
import ch.blockcity.economy.MenuPanel;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.economy.SaveSystem;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameListener;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Vector3;

import java.util.HashSet;

/**
 * Missionen und Nebenjobs: Startmarker auf der Karte (Story-Kette), laufende Mission, Erfolg/Misserfolg, Jobliste.
 * Start: in den Marker laufen/fahren. JOB-Knopf öffnet die Liste.
 */
public class MissionSystem implements GameSystem, GameListener {
    public final GameWorld world;
    public final Mission[] story;
    public final Vector3[] starts;
    public final HashSet<String> completed = new HashSet<>();
    public Mission active;
    /** Wird von MissionHud gesetzt (für Minimap-Marker). */
    public Hud hud;

    // Banner nach Ende
    public float bannerTimer;
    public String bannerTitle = "", bannerText = "";
    public boolean bannerOk;

    private boolean wasInZone;
    private float cooldown = 2f;
    private Vehicle hintVehicle;
    private final float[][] markerPool = new float[20][5];
    private int markerUsed;
    private final Color gold = new Color(1f, 0.85f, 0.1f, 1);
    private final Vector3 tmp = new Vector3();

    private static MissionSystem cached;

    public static MissionSystem get(GameWorld w) {
        if (cached != null && cached.world == w) return cached;
        cached = w.system(MissionSystem.class);
        return cached;
    }

    public MissionSystem(GameWorld w) {
        this.world = w;
        // [MINIGAMES] Keine Story-Missionen mehr: Aktivitaeten laufen ueber ch.blockcity.minigames.Minigames
        story = new Mission[0];
        float[][] pos = {
                {0.47f, 0.52f, 0}, {0.35f, 0.55f, 3}, {0.60f, 0.45f, 2}, {0.30f, 0.35f, 1}, {0.65f, 0.60f, 3},
                {0.50f, 0.70f, 0}, {0.20f, 0.60f, 1}, {0.70f, 0.35f, 2}, {0.40f, 0.80f, 0}, {0.46f, 0.44f, 3},
                {0.55f, 0.30f, 1}, {0.25f, 0.45f, 2}, {0.62f, 0.72f, 0}, {0.78f, 0.55f, 3},
                {0.38f, 0.25f, 1}, {0.30f, 0.70f, 2}, {0.55f, 0.58f, 3}, {0.60f, 0.20f, 0}
        };
        starts = new Vector3[story.length];
        for (int i = 0; i < story.length; i++) {
            starts[i] = new Vector3();
            Places.blockSide(w.city, pos[i][0], pos[i][1], (int) pos[i][2], starts[i]);
            starts[i].y = w.groundHeight(starts[i].x, starts[i].z, 0);
        }
    }

    /** [MINIGAMES] true, wenn gerade ein Job (z.B. Taxi) laeuft. */
    public boolean jobActive() { return active != null; }

    // ---------- Fortschritt ----------
    public void debugFertig(String id) { completed.add(id); }
    public boolean isCompleted(String id) { return completed.contains(id); }

    public int nextIndex() {
        for (int i = 0; i < story.length; i++) if (!completed.contains(story[i].id)) return i;
        return -1;
    }

    public int completedCount() {
        int n = 0;
        for (Mission m : story) if (completed.contains(m.id)) n++;
        return n;
    }

    public String completedCsv() {
        StringBuilder sb = new StringBuilder();
        for (String s : completed) { if (sb.length() > 0) sb.append(','); sb.append(s); }
        return sb.toString();
    }

    public void loadCompleted(String csv) {
        completed.clear();
        if (csv == null || csv.isEmpty()) return;
        for (String s : csv.split(",")) if (!s.isEmpty()) completed.add(s);
    }

    // ---------- Ablauf ----------
    public void begin(Mission m) {
        MenuUi.close(); ch.blockcity.verkehr.Netzplan.frei(world);
        if (active != null) { active.cleanup(); active = null; }
        bannerTimer = 0;
        m.start(this, world);
        active = m;
        world.toast(m.title, 3f, gold);
        ch.blockcity.audio.AudioSystem.play(world, "auftrag", 0.8f);
    }

    public void cancelActive() {
        if (active != null) { active.failReason = "Der Auftrag wurde abgebrochen."; ch.blockcity.netz.Truppe.auftragFertig(active, false); active.cleanup(); active = null; world.toast("Auftrag abgebrochen.", 2f); }
    }

    private void finish(boolean ok) {
        Mission m = active;
        active = null;
        ch.blockcity.netz.Truppe.auftragFertig(m, ok);
        bannerOk = ok;
        ch.blockcity.audio.AudioSystem.play(world, ok ? "mission" : "gescheitert", 0.9f);
        bannerTimer = 5f;
        if (ok) {
            bannerTitle = m.isJob ? "AUFTRAG ERLEDIGT" : "MISSION ERFÜLLT";
            bannerText = m.successText != null ? m.successText : "";
            if (m.payout > 0) world.addMoney(m.payout, m.title);
            if (!m.isJob) completed.add(m.id);
            m.cleanup();
            SaveSystem ss = SaveSystem.get(world);
            if (ss != null) ss.save();
            if (!m.isJob && nextIndex() >= 0) world.toast("Neue Mission freigeschaltet!", 3f, gold);
        } else {
            bannerTitle = m.isJob ? "AUFTRAG BEENDET" : "MISSION GESCHEITERT";
            bannerText = m.failReason;
            m.cleanup();
        }
        cooldown = 4f;
        wasInZone = true;
    }

    @Override
    public void update(GameWorld w, float dt) {
        if (bannerTimer > 0) bannerTimer -= dt;
        if (cooldown > 0) cooldown -= dt;
        if (w.controls.missionPressed && !MenuUi.isOpen()) {
            w.controls.missionPressed = false;
            ch.blockcity.minigames.Minigames mg = ch.blockcity.minigames.Minigames.get(w);
            if (mg != null) mg.openMenu(); else openJobMenu();
            return;
        }
        Mission m = active;
        if (m != null) {
            m.elapsed += dt;
            m.keepAlive();
            if (w.player.dead && !(m instanceof TeamMission)) m.fail("Du wurdest ausgeschaltet.");
            else {
                m.update(dt);
                if (m.timer >= 0 && m.state == Mission.State.RUNNING && !(m instanceof TeamMission)) {
                    m.timer -= dt;
                    if (m.timer <= 0) { m.timer = 0; m.fail("Die Zeit ist abgelaufen!"); }
                }
            }
            if (m.state == Mission.State.SUCCESS) finish(true);
            else if (m.state == Mission.State.FAILED) finish(false);
            return;
        }
        checkStartZone(w);
    }

    private void checkStartZone(GameWorld w) {
        int ni = nextIndex();
        if (ni < 0 || cooldown > 0 || MenuUi.isOpen()) return;
        Vector3 s = starts[ni];
        Vehicle v = w.player.vehicle;
        float r = v != null ? 7f : 3.5f;
        boolean in = !w.player.dead && (v == null || !v.isAircraft()) && Places.dist2d(w.player.pos, s.x, s.z) < r;
        if (in && !wasInZone) {
            Mission m = story[ni];
            if (w.wantedLevel > 0 && !(m instanceof StoryMissions.Escape || m instanceof Chapter2.PoliceSurvive)) {
                w.toast("Zu heiss! Erst die Fahndung loswerden.", 2.5f, Color.ORANGE);
            } else openDialog(m);
        }
        wasInZone = in;
    }

    private void openDialog(Mission m) {
        MenuPanel p = new MenuPanel(m.title);
        p.text = m.giver + ":\n" + m.intro + "\n\nBelohnung: " + MenuUi.chf(m.reward);
        p.footer = (completedCount() >= 10 ? "Kapitel 2: " : "") + "Mission " + (completedCount() + 1) + " von " + story.length;
        p.add("Auftrag annehmen", MenuUi.chf(m.reward), pp -> begin(m));
        p.add("Später", null, pp -> MenuUi.close());
        MenuUi.open(p);
    }

    private void openJobMenu() {
        GameWorld w = world;
        MenuPanel p = new MenuPanel("Aufträge");
        int ni = nextIndex();
        p.footer = "Story: " + completedCount() + " / " + story.length + " erledigt";
        if (active != null) {
            p.text = "Läuft: " + active.title + "\n" + active.objective;
            p.add("Weiter machen", null, pp -> MenuUi.close());
            p.add("Auftrag abbrechen", null, pp -> { cancelActive(); MenuUi.close(); });
        } else {
            if (ni >= 0) {
                Mission m = story[ni];
                p.text = "Nächste Mission: " + m.title + " (" + m.giver + "). Der goldene Marker auf der Karte zeigt den Treffpunkt.";
                p.add("Mission: " + m.title, MenuUi.chf(m.reward), pp -> MenuUi.close()).highlight = true;
            } else p.text = "Alle Missionen erledigt. Du bist die Legende der Stadt!";
            Vehicle v = w.player.vehicle;
            boolean car = v != null && !v.isAircraft();
            addJob(p, "Taxi-Schicht", "Taxi nötig", VehicleSpawner.isTaxi(v), Jobs::taxi);
            addJob(p, "Paketdienst", "Lieferwagen nötig", VehicleSpawner.isVan(v), Jobs::parcel);
            addJob(p, "Ambulanz-Dienst", "Ambulanz nötig", VehicleSpawner.isAmbulance(v), Jobs::ambulance);
            addJob(p, "Strassenrennen", "Auto nötig", car, Jobs::streetRace);
        }
        MenuUi.open(p);
    }

    private interface JobFactory { Mission make(); }

    private void addJob(MenuPanel p, String label, String need, boolean ok, JobFactory f) {
        MenuPanel.Item it = p.add(label, ok ? "Los!" : need, pp -> {
            Mission j = f.make();
            begin(j);
            if (j.intro != null) world.toast(j.intro, 4f);
        });
        it.enabled = ok;
    }

    // ---------- Ereignisse ----------
    @Override
    public void onActorKilled(GameWorld w, Actor victim, Actor killer) {
        if (active != null) active.onActorKilled(victim, killer);
    }

    @Override
    public void onCrime(GameWorld w, String type, Vector3 where, int severity) {
        if (active != null) active.onCrime(type, where, severity);
    }

    @Override
    public void onPlayerEnteredVehicle(GameWorld w, Vehicle v) {
        if (active != null) { active.onPlayerEnteredVehicle(v); return; }
        if (v == hintVehicle) return;
        hintVehicle = v;
        if (VehicleSpawner.isTaxi(v)) w.toast("Taxi-Schicht starten: Handy, MISSIONEN, LEUTE FAHREN", 3.5f);
        else if (VehicleSpawner.isAmbulance(v)) w.toast("Ambulanz-Dienst starten: Handy, MISSIONEN, RETTUNG", 3.5f);
        else if (VehicleSpawner.isVan(v)) w.toast("Paketdienst starten: Handy, MISSIONEN, LIEFERN", 3.5f);
    }

    // ---------- 3D + Karte ----------
    /** true, wenn m ein Marker des laufenden Auftrags ist (nur diese peilt das GPS ohne Wegpunkt an). */
    public boolean isJobMarker(float[] m) {
        if (active == null) return false;
        for (int i = 0; i < markerUsed; i++) if (markerPool[i] == m) return true;
        return false;
    }

    private void marker(float x, float z, float r, float g, float b) {
        if (hud == null || markerUsed >= markerPool.length) return;
        float[] m = markerPool[markerUsed++];
        m[0] = x; m[1] = z; m[2] = r; m[3] = g; m[4] = b;
        hud.markers.add(m);
    }

    @Override
    public void render3d(GameWorld w, RenderContext ctx) {
        markerUsed = 0;
        MarkerRenderer mr = MarkerRenderer.get();
        Mission m = active;
        if (m == null) {
            int ni = nextIndex();
            if (ni >= 0) {
                Vector3 s = starts[ni];
                mr.pillar(ctx, s.x, s.y, s.z, 1.4f, 90f, gold);
                marker(s.x, s.z, 1f, 0.85f, 0.1f);
            }
            return;
        }
        if (m.hasTarget) {
            Vector3 t = m.target;
            if (m.targetPillar) mr.pillar(ctx, t.x, t.y, t.z, Math.max(1f, m.targetRadius * 0.5f), 70f, m.targetColor);
            mr.arrow(ctx, t.x, t.y + 5f, t.z, 1.5f, m.targetColor);
            marker(t.x, t.z, m.targetColor.r, m.targetColor.g, m.targetColor.b);
        }
        for (int i = 0; i < m.extra.size; i++) {
            Vector3 e = m.extra.get(i);
            marker(e.x, e.z, 1f, 1f, 1f);
        }
        m.render3d(ctx, mr);
    }
}
