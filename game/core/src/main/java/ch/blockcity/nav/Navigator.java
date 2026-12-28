package ch.blockcity.nav;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.city.RoadNetwork;
import ch.blockcity.missions.MarkerRenderer;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/**
 * GPS: Wegpunkt (von der Karte gesetzt) oder aktives Auftragsziel (hud.markers), Route entlang des Strassennetzes,
 * 3D-Leitpfeil ueber dem Spieler und Distanz. Die Route wird alle ~1.5 s neu berechnet (allokationsfrei).
 */
public class Navigator implements GameSystem {
    public static final float ARRIVE = 25f;
    private static final int MAXPTS = 12000;

    public static Navigator get(GameWorld w) { return w.system(Navigator.class); }

    // Wegpunkt
    public boolean hasWp;
    public float wpX, wpZ;
    public String wpName = "";
    // aktives Ziel (Wegpunkt oder Auftrag)
    public boolean active;
    public boolean isWp;
    public float tx, tz;
    // Route (Weltkoordinaten, Meter): rx/rz[0..rn), rs = kumulierte Laenge
    public final float[] rx = new float[MAXPTS], rz = new float[MAXPTS], rs = new float[MAXPTS];
    public int rn;
    public boolean routeOk;
    /** Restdistanz (Meter, entlang der Route) und Luftlinie zum Ziel. */
    public float remaining, direct;
    public float arrowYaw;

    private final int[] nodes = new int[CityMap.SIZE * 2];
    private int routeIdx;
    private float recomputeT;
    private float jobX, jobZ; private boolean jobSeen, jobSeenNow;
    private float lastTx = Float.NaN, lastTz;
    private float aimX, aimZ;
    private boolean arrowInit;
    private Model arrowModel;
    private ModelInstance arrowInst;
    private final Vector3 tmp = new Vector3();
    private final Color wpColor = new Color(1f, 0.25f, 0.2f, 1f);

    /** Habe ich das letzte Ziel selber gelöscht? Dann löschen es auch die, mit denen ich die Route teile. */
    public boolean vonHand;

    public void setWaypoint(float x, float z, String name) {
        vonHand = false;
        hasWp = true; wpX = x; wpZ = z; wpName = name == null ? "Wegpunkt" : name;
        recomputeT = 0f;
    }

    private boolean svHas; private float svX, svZ; private String svName = "";
    /** Minispiel setzt eigenes Ziel: Spieler-Wegpunkt merken (nur wenn nicht schon ein Minispiel-Ziel). */
    public void pushWaypoint(String mgPrefix) {
        svHas = false;
        if (hasWp && !wpName.startsWith(mgPrefix)) { svHas = true; svX = wpX; svZ = wpZ; svName = wpName; }
    }
    /** Minispiel-Ziel entfernen und gemerkten Wegpunkt des Spielers wiederherstellen. */
    public void popWaypoint(GameWorld w, String mgPrefix) {
        if (hasWp && !wpName.startsWith(mgPrefix)) { svHas = false; return; }
        clearWaypoint();
        if (svHas) { svHas = false; setWaypoint(svX, svZ, svName); }
        refresh(w);
    }

    public void clearWaypoint() { hasWp = false; recomputeT = 0f; rn = 0; active = false; }

    private boolean jobMuted;
    /** Aktuelles Ziel loeschen (Wegpunkt, oder Auftragsziel bis es verschwindet). */
    public void clearTarget(GameWorld w) {
        svHas = false;
        if (hasWp) { clearWaypoint(); vonHand = true; } else if (jobSeen) { jobMuted = true; active = false; rn = 0; }
        refresh(w);
    }

    @Override
    public void update(GameWorld w, float dt) {
        jobSeen = jobSeenNow;
        tick(w, dt);
    }

    /** Sofort neu rechnen (z.B. wenn auf der Karte bei pausiertem Spiel ein Wegpunkt gesetzt wurde). */
    public void refresh(GameWorld w) {
        recomputeT = 0f; lastTx = Float.NaN;
        tick(w, 0f);
    }

    public boolean jobSeen() { return jobSeen; }
    public float jobX() { return jobX; }
    public float jobZ() { return jobZ; }

    private void tick(GameWorld w, float dt) {
        float px = w.player.pos.x, pz = w.player.pos.z;
        if (w.player.dead) { hasWp = false; svHas = false; active = false; rn = 0; return; }
        if (!jobSeen) jobMuted = false;
        if (hasWp) { active = true; isWp = true; tx = wpX; tz = wpZ; }
        else if (jobSeen && !jobMuted) { active = true; isWp = false; tx = jobX; tz = jobZ; }
        else { active = false; rn = 0; return; }
        float ddx = tx - px, ddz = tz - pz;
        direct = (float) Math.sqrt(ddx * ddx + ddz * ddz);
        if (isWp && direct < ARRIVE && !w.player.dead && ch.blockcity.verkehr.Netzplan.get(w).bei < 0) {
            w.toast("Ziel erreicht", 3f, new Color(0.5f, 1f, 0.5f, 1f));
            clearWaypoint();
            return;
        }
        recomputeT -= dt;
        boolean moved = Float.isNaN(lastTx) || Math.abs(lastTx - tx) > 1f || Math.abs(lastTz - tz) > 1f;
        if (moved || recomputeT <= 0f || (rn > 1 && distToRoute(px, pz) > 40f)) {
            recomputeT = 1.5f;
            lastTx = tx; lastTz = tz;
            recompute(w, px, pz);
        }
        advance(px, pz);
    }

    private float distToRoute(float px, float pz) {
        float best = 1e18f;
        for (int i = 0; i < rn; i += 2) { float dx = rx[i] - px, dz = rz[i] - pz; float d = dx * dx + dz * dz; if (d < best) best = d; }
        return (float) Math.sqrt(best);
    }

    private final float[] bx = new float[MAXPTS], bz = new float[MAXPTS];
    private int bn;

    private void addB(float x, float z) {
        if (bn >= MAXPTS) return;
        bx[bn] = x; bz[bn] = z; bn++;
    }

    private void recompute(GameWorld w, float px, float pz) {
        RoadNetwork rd = w.city.roads;
        rn = 0; bn = 0; routeOk = false;
        int n = rd == null ? -1 : rd.routeBetween(px, pz, tx, tz, nodes);
        if (n >= 1) {
            int first = nodes[0];
            addB(rd.nx[first], rd.nz[first]);
            for (int i = 0; i + 1 < n; i++) {
                int a = nodes[i], b = nodes[i + 1];
                int e = rd.edgeBetween(a, b);
                if (e < 0) { addB(rd.nx[b], rd.nz[b]); continue; }
                int p0 = rd.ePt0[e], cnt = rd.ePtN[e];
                if (rd.eFrom[e] == a) for (int k = 1; k < cnt; k++) addB(rd.ptX[p0 + k], rd.ptZ[p0 + k]);
                else for (int k = cnt - 2; k >= 0; k--) addB(rd.ptX[p0 + k], rd.ptZ[p0 + k]);
            }
            // naechster Strassenpunkt zum Spieler (Start) und zum Ziel (Ende)
            int iS = 0; float bs = 1e18f;
            for (int i = 0; i < bn; i++) { float dx = bx[i] - px, dz = bz[i] - pz, d = dx * dx + dz * dz; if (d < bs) { bs = d; iS = i; } }
            int iE = bn - 1; float be = 1e18f;
            for (int i = iS; i < bn; i++) { float dx = bx[i] - tx, dz = bz[i] - tz, d = dx * dx + dz * dz; if (d < be) { be = d; iE = i; } }
            rx[0] = px; rz[0] = pz; rn = 1;
            for (int i = iS; i <= iE && rn < MAXPTS - 1; i++) { rx[rn] = bx[i]; rz[rn] = bz[i]; rn++; }
            rx[rn] = tx; rz[rn] = tz; rn++;
            routeOk = true;
        } else {
            rx[0] = px; rz[0] = pz; rx[1] = tx; rz[1] = tz; rn = 2;
        }
        rs[0] = 0;
        for (int i = 1; i < rn; i++) { float dx = rx[i] - rx[i - 1], dz = rz[i] - rz[i - 1]; rs[i] = rs[i - 1] + (float) Math.sqrt(dx * dx + dz * dz); }
        routeIdx = 0;
    }

    /** Fortschritt auf der Route, Restdistanz und Zielpunkt fuer den Pfeil. */
    private void advance(float px, float pz) {
        if (rn < 2) { remaining = direct; aimX = tx; aimZ = tz; return; }
        int best = routeIdx; float bd = 1e18f;
        for (int i = 0; i < rn; i++) { float dx = rx[i] - px, dz = rz[i] - pz, d = dx * dx + dz * dz; if (d < bd) { bd = d; best = i; } }
        routeIdx = best;
        remaining = (rs[rn - 1] - rs[best]) + (float) Math.sqrt(bd);
        int j = best;
        while (j < rn - 1) {
            float dx = rx[j] - px, dz = rz[j] - pz;
            if (dx * dx + dz * dz > 14f * 14f) break;
            j++;
        }
        aimX = tx; aimZ = tz; // Pfeil zeigt immer direkt aufs Ziel (Luftlinie), die Route auf der Karte folgt den Strassen
    }

    /** Distanz fuer die Anzeige, z.B. "850 M" / "1.2 KM". */
    public static void fmtDist(StringBuilder sb, float m) {
        sb.setLength(0);
        if (m < 1000f) { sb.append(Math.max(0, Math.round(m / 5f) * 5)).append(" M"); }
        else { int t = Math.round(m / 100f); sb.append(t / 10).append('.').append(t % 10).append(" KM"); }
    }

    // ---------- Zeichnen auf Karten ----------

    /** Route als dicke Linie (Shapes muessen im Filled-Modus laufen). width in Pixeln. */
    /** Wer im Zug sitzt, braucht keinen Pfeil und keinen Fussweg. */
    private static boolean faehrt() { GameScreen g = GameScreen.current; return g != null && ch.blockcity.verkehr.Netzplan.get(g.world).unterwegs(); }
    public void drawRoute(ShapeRenderer sh, MapXf xf, float width) {
        if (!active || rn < 2 || faehrt()) return;
        float ax = 0, ay = 0;
        for (int pass = 0; pass < 2; pass++) {
            if (pass == 0) sh.setColor(0.1f, 0.05f, 0f, 0.75f);
            else if (routeOk) sh.setColor(1f, 0.82f, 0.1f, 1f); else sh.setColor(1f, 0.82f, 0.1f, 0.55f);
            float wd = pass == 0 ? width + Math.max(2f, width * 0.5f) : width;
            for (int i = 0; i < rn; i++) {
                xf.apply(rx[i], rz[i]);
                if (i > 0) {
                    if (routeOk || ((i & 1) == 0)) sh.rectLine(ax, ay, xf.x, xf.y, wd);
                }
                ax = xf.x; ay = xf.y;
            }
        }
    }

    /** Wegpunkt-Pin: Kopf-Mittelpunkt liegt (headDy) ueber dem Bildschirmpunkt. */
    public static void drawPin(ShapeRenderer sh, float x, float y, float r) { drawPin(sh, x, y, r, 1f, 0.25f, 0.2f); }

    /** Stecknadel in eigener Farbe (Ziele von Aufträgen und Aktivitäten). */
    public static void drawPin(ShapeRenderer sh, float x, float y, float r, float cr, float cg, float cb) {
        sh.setColor(0f, 0f, 0f, 0.7f);
        sh.circle(x, y + r * 1.9f, r * 1.2f, 16);
        sh.triangle(x - r * 0.95f, y + r * 1.4f, x + r * 0.95f, y + r * 1.4f, x, y - r * 0.15f);
        sh.setColor(cr, cg, cb, 1f);
        sh.circle(x, y + r * 1.9f, r, 16);
        sh.triangle(x - r * 0.8f, y + r * 1.45f, x + r * 0.8f, y + r * 1.45f, x, y);
        sh.setColor(1f, 1f, 1f, 1f);
        sh.circle(x, y + r * 1.9f, r * 0.38f, 10);
    }

    // ---------- 3D ----------

    private void buildArrow() {
        ModelBuilder mb = new ModelBuilder();
        Material m = new Material("navarrow", ColorAttribute.createDiffuse(1f, 0.85f, 0.1f, 1f), ColorAttribute.createEmissive(0.3f, 0.22f, 0f, 1f),
                new com.badlogic.gdx.graphics.g3d.attributes.DepthTestAttribute(GL20.GL_LEQUAL, 0f, 0.02f, true)); // liegt vor allem anderen, weder der eigene Lastwagen noch ein Haus verdeckt ihn
        mb.begin();
        MeshPartBuilder b = mb.part("a", GL20.GL_TRIANGLES, com.badlogic.gdx.graphics.VertexAttributes.Usage.Position | com.badlogic.gdx.graphics.VertexAttributes.Usage.Normal, m);
        // Pfeil nach +Z: Schaft + Kopf aus Stufen, die zur Spitze schmaler und flacher werden
        BoxShapeBuilder.build(b, 0f, 0f, -0.4f, 0.22f, 0.22f, 0.6f);
        float[][] st = {{0.05f, 0.95f, 0.3f}, {0.3f, 0.7f, 0.26f}, {0.55f, 0.45f, 0.22f}, {0.78f, 0.2f, 0.18f}};
        for (float[] r : st) BoxShapeBuilder.build(b, 0f, 0f, r[0], r[1], r[2], 0.26f);
        arrowModel = mb.end();
        arrowInst = new ModelInstance(arrowModel);
    }

    private final com.badlogic.gdx.utils.ObjectMap<Model, Float> hoehen = new com.badlogic.gdx.utils.ObjectMap<>();
    /** So hoch ist das Fahrzeug wirklich, vom Töff bis zum Lastwagen. Der Pfeil schwebt darüber. */
    private float hoehe(ch.blockcity.entity.Vehicle v) {
        if (v.instance == null) return 2;
        Float h = hoehen.get(v.instance.model);
        if (h == null) {
            com.badlogic.gdx.math.collision.BoundingBox b = new com.badlogic.gdx.math.collision.BoundingBox();
            com.badlogic.gdx.graphics.g3d.model.Node n = v.instance.model.getNode("shell"); if (n == null) n = v.instance.model.getNode("body");
            if (n != null) n.calculateBoundingBox(b.inf(), true); else v.instance.model.calculateBoundingBox(b);
            hoehen.put(v.instance.model, h = MathUtils.clamp(b.max.y, .5f, 6f));
        }
        return h;
    }

    @Override
    public void render3d(GameWorld w, RenderContext ctx) {
        // Auftragsziel aus den Karten-Markern (von allen anderen Systemen in render3d gesetzt)
        jobSeenNow = false;
        GameScreen gs = GameScreen.current;
        if (gs != null) {
            Hud hud = gs.hud;
            float px = w.player.pos.x, pz = w.player.pos.z, bd = 1e18f;
            ch.blockcity.missions.MissionSystem ms = ch.blockcity.missions.MissionSystem.get(w);
            for (int i = 0; i < hud.markers.size; i++) {
                float[] m = hud.markers.get(i);
                // Ohne Wegpunkt nur das Ziel eines laufenden Auftrags anpeilen, keine festen Orte
                if (ms == null || !ms.isJobMarker(m)) continue;
                float dx = m[0] - px, dz = m[1] - pz, d = dx * dx + dz * dz;
                if (d < bd) { bd = d; jobX = m[0]; jobZ = m[1]; jobSeenNow = true; }
            }
        }
        if (!active) return;
        if (isWp) {
            float gy = w.groundHeight(wpX, wpZ, 0f);
            MarkerRenderer.get().pillar(ctx, wpX, gy, wpZ, 1.2f, 80f, wpColor);
        }
        if (w.player.dead || faehrt() || direct < (ch.blockcity.verkehr.Netzplan.get(w).bei >= 0 ? 7 : ARRIVE)) return;
        if (arrowInst == null) buildArrow();
        float px = w.player.pos.x, pz = w.player.pos.z;
        float want = MathUtils.atan2(aimX - px, aimZ - pz);
        if (!arrowInit) { arrowYaw = want; arrowInit = true; }
        float d = want - arrowYaw;
        while (d > MathUtils.PI) d -= MathUtils.PI2;
        while (d < -MathUtils.PI) d += MathUtils.PI2;
        arrowYaw += d * 0.25f;
        if (!ch.blockcity.ui.Settings.gpsArrow) return;
        boolean veh = w.player.vehicle != null;
        float bob = MathUtils.sin(w.time * 3.5f) * 0.1f;
        float ax = px, az = pz, y;
        float sc;
        if (veh) {
            ch.blockcity.entity.Vehicle v = w.player.vehicle;
            float hoch = hoehe(v), weit = tmp.set(v.pos).dst(ctx.cam.position);
            ax = v.pos.x; az = v.pos.z; y = v.pos.y + Math.max(2.1f, hoch) + .55f + bob; sc = MathUtils.clamp(weit * .115f, 1.1f, 2.4f);
        } else { y = w.player.pos.y + 2.65f + bob; sc = 0.8f; }
        if (w.camera.firstPerson(w)) { // aus den eigenen Augen: gut sichtbar vor mir, etwas über der Blickmitte
            tmp.set(ctx.cam.direction.x, 0, ctx.cam.direction.z).nor(); ax = ctx.cam.position.x + tmp.x * 4.2f; az = ctx.cam.position.z + tmp.z * 4.2f; y = ctx.cam.position.y + 1.15f + bob * .5f; sc = .6f;
        }
        arrowInst.transform.setToTranslation(ax, y, az).rotate(Vector3.Y, arrowYaw * MathUtils.radiansToDegrees).rotate(Vector3.X, 12f).scale(sc, sc, sc);
        tmp.set(ax, y, az);
        ctx.draw(arrowInst, tmp, 3f);
    }
}
