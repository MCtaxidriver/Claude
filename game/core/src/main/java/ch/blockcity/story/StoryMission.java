package ch.blockcity.story;

import ch.blockcity.GameWorld;
import ch.blockcity.missions.MarkerRenderer;
import ch.blockcity.missions.Mission;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.render.RenderContext;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/** Mission aus der Story. Sie läuft als Kette von Schritten mit Zwischenständen. */
public final class StoryMission extends Mission {
    interface Bau { void bau(StoryMission m, Orte o); }

    public final int kapitel;
    public final boolean coup;
    public final Person von;
    private final Bau bau;
    StorySystem sys;
    /** Agentenbaum: Welche Fälle vorher fertig sein müssen, Spalte und Zeile im Baum. */
    public String[] vor = {}; public float bx, by;
    StoryMission baum(float x, float y, String... vor) { bx = x; by = y; this.vor = vor; return this; }
    private final Array<Schritt> schritte = new Array<>();
    private int nr;
    /** Hier beginne ich, 0 ist der Anfang. */
    int ab;
    /** Fahrzeug der Mission. */
    Vehicle wagen;
    /** Aufbauten der Mission, die in jedem Schritt zu sehen sind. */
    java.util.function.Consumer<RenderContext> kulisse;
    /** Letzter Schauplatz, zum Beispiel wo der Transporter liegen blieb. */
    final Vector3 ort = new Vector3();
    final Array<Figur> figuren = new Array<>();

    StoryMission(String id, int kapitel, boolean coup, String titel, Person von, int lohn, String worum, String schluss, Bau bau) {
        super(id, titel);
        this.kapitel = kapitel; this.coup = coup; this.von = von; this.bau = bau;
        giver = von.name; intro = worum; successText = schluss; reward = lohn;
    }

    GameWorld welt() { return w; }
    Schritt schritt() { return nr < schritte.size ? schritte.get(nr) : null; }
    public int schrittNr() { return nr; }
    public int anzahl() { return schritte.size; }

    /** Trümmerplatz: n Punkte rund um den letzten Schauplatz. */
    Array<Vector3> rundum(int n, float r) {
        Array<Vector3> a = new Array<>();
        for (int i = 0; i < n; i++) a.add(ch.blockcity.missions.Places.nearestWalkable(w.city, ort.x + (float) Math.cos(i * 6.283 / n) * r, ort.z + (float) Math.sin(i * 6.283 / n) * r, new Vector3()));
        return a;
    }

    /** Hängt einen Schritt an. */
    StoryMission s(Schritt x) { schritte.add(x); return this; }

    @Override protected void onStart() {
        schritte.clear(); figuren.clear(); wagen = null; kulisse = null;
        bau.bau(this, sys.orte());
        nr = Math.min(ab, schritte.size - 1);
        if (nr > 0) sys.ladeTruppe(this);
        else sys.neueMission(this);
        ab = 0;
        beginne();
    }

    private void beginne() {
        while (nr < schritte.size - 1 && schritt().falls != null && !schritt().falls.getAsBoolean()) nr++;
        Schritt x = schritt();
        objective = "";
        if (x.halt) sys.zwischenstand(this, nr);
        x.los(this);
    }

    /** Nur für Tests: direkt zu einem Schritt springen. */
    void springe(int schritt) { sys.stoppe(); nr = schritt; beginne(); }

    @Override public void update(float dt) {
        Schritt x = schritt();
        x.t += dt;
        boolean fertig = x.lauf(dt);
        if (!fertig || state != State.RUNNING) return;
        x.ende();
        nr++;
        if (nr >= schritte.size) { nr = schritte.size - 1; keinZiel(); succeed(); return; }
        beginne();
    }

    @Override public void render3d(RenderContext ctx, MarkerRenderer mr) { if (kulisse != null) kulisse.accept(ctx); Schritt x = schritt(); if (x != null) x.zeichne(ctx, mr); }

    @Override public void cleanup() {
        Schritt x = schritt();
        if (x != null) x.ende();
        for (Figur f : figuren) { f.folgt = false; f.geht = true; }
        figuren.clear();
        sys.stoppe();
        super.cleanup();
    }

    // ---------- Für die Schritte ----------
    void scheitern(String grund) { fail(grund); }
    void ziel(float x, float z, float r) { setTarget(x, z, r); }
    void ziel(float x, float y, float z, float r) { setTarget(x, z, r); target.y = y; }
    void keinZiel() { clearTarget(); }
    void merke(Vehicle v) { wagen = v; ownVehicles.add(v); }
    void nebenbei(Vehicle v) { ownVehicles.add(v); }
    float weit(float x, float z) { return playerDist(x, z); }
    float tempo() { return playerSpeed(); }

    Figur figur(Person p) { for (Figur f : figuren) if (f.wer == p && !f.removed) return f; return null; }
    Figur stelle(Person p, float x, float y, float z) {
        Figur f = figur(p);
        if (f == null) { f = new Figur(w, p, x, y, z); figuren.add(f); w.npcs.add(f); }
        else f.pos.set(x, y, z);
        return f;
    }
    /** Nimmt jemanden in die Truppe auf. */
    void mit(Person p) {
        Figur f = figur(p);
        if (f == null) {
            Vector3 q = w.player.pos;
            f = stelle(p, q.x - (float) Math.sin(w.player.yaw) * 1.6f, q.y, q.z - (float) Math.cos(w.player.yaw) * 1.6f);
            w.city.resolveCircle(f.pos, f.radius, null);
        }
        f.folgt = true;
    }
    /** Jemand verlässt die Truppe. */
    void ohne(Person p) { Figur f = figur(p); if (f != null) { f.folgt = false; f.geht = true; figuren.removeValue(f, true); } }
}
