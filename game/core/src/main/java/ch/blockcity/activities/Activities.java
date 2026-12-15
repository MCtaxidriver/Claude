package ch.blockcity.activities;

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

    private final float[][] markerPool = new float[48][5];
    private int markerUsed;
    private int prevWanted;
    private boolean clearHeat;
    private float saveTimer;
    private boolean dirty;

    public Activities(GameWorld w) {
        Preferences p = prefs();
        if (p != null) respect = p.getInteger("respect", 0);
        gangs = new Gangs(this);
        collectibles = new Collectibles(this, w);
        stunts = new Stunts(this, w);
        events = new StreetEvents(this);
    }

    public static Activities get(GameWorld w) { return w.system(Activities.class); }


    static Preferences prefs() {
        try { return Gdx.app != null ? Gdx.app.getPreferences(PREFS) : null; } catch (Throwable t) { return null; }
    }

    void markDirty() { dirty = true; }

    void addRespect(int n) { respect += n; dirty = true; }

    /** Kartenmarker (vorallokiert). */
    void marker(float x, float z, float r, float g, float b) {
        if (hud == null || markerUsed >= markerPool.length) return;
        float[] m = markerPool[markerUsed++];
        m[0] = x; m[1] = z; m[2] = r; m[3] = g; m[4] = b;
        hud.markers.add(m);
    }

    @Override
    public void update(GameWorld w, float dt) {
        if (clearHeat) { clearHeat = false; WantedSystem.clear(w); }
        prevWanted = w.wantedLevel;
        gangs.update(w, dt);
        collectibles.update(w, dt);
        stunts.update(w, dt);
        events.update(w, dt);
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

    @Override
    public void render3d(GameWorld w, RenderContext ctx) {
        markerUsed = 0;
        collectibles.render(w, ctx);
        stunts.render(w, ctx);
        events.render(w, ctx);
    }
}
