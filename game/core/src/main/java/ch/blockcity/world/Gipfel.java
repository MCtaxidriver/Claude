package ch.blockcity.world;

import static ch.blockcity.city.CityMap.CELL;

import ch.blockcity.GameWorld;
import ch.blockcity.Worlds;
import ch.blockcity.aircraft.AircraftSystem;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Player;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder;
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/** Gipfelkreuze mit Gleitschirmstart und die Seilbahn von Tannfels aufs Tannhorn. */
public final class Gipfel implements GameSystem {
    public static final String PREFS = "blockcity_gipfel";
    private static final String[] NAME = {"Tannhorn", "Rotstock", "Nebelgrat", "Schneehorn"};
    private static final int LOHN = 400, PREIS = 10;
    /** Fahrt und Halt der Kabinen in Sekunden. */
    private static final float FAHRT = 38, HALT = 9;

    public static final class Berg { public String name; public float x, y, z; boolean oben; ModelInstance kreuz; }
    public final Array<Berg> alle = new Array<>();
    /** Seil als Stützpunkte vom Tal zum Gipfel. */
    public final Array<Vector3> seil = new Array<>();
    private float seilLaenge, uhr;
    private int dabei = -1; // Kabine, in der ich fahre
    private ModelInstance bahn;
    private final ModelInstance[] kabine = new ModelInstance[2];
    private final Vector3 v = new Vector3(), a = new Vector3();

    public static Gipfel get(GameWorld w) { return w.system(Gipfel.class); }
    public boolean faehrt() { return dabei >= 0; }

    private static Preferences prefs() {
        try { return Gdx.app == null ? null : Gdx.app.getPreferences(Worlds.prefs(PREFS)); } catch (RuntimeException e) { return null; }
    }

    /** Nach dem Gelände aufrufen. */
    public void aufstellen(GameWorld w) {
        CityMap m = w.city;
        Preferences p = prefs();
        for (int i = 0; i < m.gelaende.gipfel.size(); i++) {
            float[] g = m.gelaende.gipfel.get(i);
            Berg b = new Berg();
            b.name = NAME[i % NAME.length]; b.x = g[0]; b.z = g[1]; b.y = m.boden(b.x, b.z);
            b.oben = p != null && p.getBoolean("oben" + i, false);
            alle.add(b);
            CityMap.PointOfInterest o = new CityMap.PointOfInterest("gipfel", b.name, b.x, b.z);
            o.pos.y = b.y;
            m.pois.add(o);
        }
        if (alle.size > 0) seilbahn(m);
    }

    private void seilbahn(CityMap m) {
        Berg b = alle.first();
        CityMap.Building tal = null;
        for (CityMap.Building h : m.buildings) if ("Seilbahnstation".equals(h.name) && (tal == null || h.x0 < tal.x0)) tal = h;
        if (tal == null) return;
        int bx = -1, bz = 0; float best = 1e9f;
        for (int z = tal.z0 - 5; z <= tal.z1 + 4; z++) for (int x = tal.x0 - 5; x <= tal.x1 + 4; x++) {
            boolean frei = m.gelaende.steil(x, z) < .12f;
            for (int j = -1; j <= 1 && frei; j++) for (int i = -1; i <= 1; i++) {
                byte t = m.tile(x + i, z + j);
                if (t != CityMap.GRASS && t != CityMap.TREE && t != CityMap.PARK && t != CityMap.PLAZA) { frei = false; break; }
            }
            if (!frei) continue;
            float d = (float) Math.hypot(x * CELL - b.x, z * CELL - b.z);
            if (d < best) { best = d; bx = x; bz = z; }
        }
        if (bx < 0) return;
        for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) if (m.tile(bx + i, bz + j) == CityMap.TREE) m.tiles[CityMap.idx(bx + i, bz + j)] = CityMap.GRASS;
        float x0 = CityMap.cellCenter(bx), z0 = CityMap.cellCenter(bz), dx = b.x - x0, dz = b.z - z0, l = (float) Math.sqrt(dx * dx + dz * dz);
        float x1 = b.x - dx / l * 13, z1 = b.z - dz / l * 13;
        int n = 48;
        float[] y = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            float t = i / (float) n, h = 0;
            for (int s = -1; s <= 1; s++) h = Math.max(h, m.boden(x0 + (x1 - x0) * t + dz / l * 3 * s, z0 + (z1 - z0) * t - dx / l * 3 * s));
            y[i] = h + (i == 0 || i == n ? .15f : 9);
        }
        // Obere Hülle: Das Seil spannt sich über die Kuppen, an den Knicken stehen Masten
        int i = 0, letzt = 0;
        seil.add(new Vector3(x0, y[0], z0));
        while (i < n) {
            int naechst = i + 1; float steil = -1e9f;
            for (int k = i + 1; k <= n; k++) { float s = (y[k] - y[i]) / (k - i); if (s >= steil) { steil = s; naechst = k; } }
            i = naechst;
            float t = i / (float) n;
            if (i < n && (i - letzt < 7 || n - i < 5)) continue; // nicht an jedem kleinen Knick ein Mast
            letzt = i;
            seil.add(new Vector3(x0 + (x1 - x0) * t, y[i], z0 + (z1 - z0) * t));
        }
        for (int k = 1; k < seil.size; k++) seilLaenge += seil.get(k).dst(seil.get(k - 1));
    }

    /** Boden der Kabine nach Anteil s der Strecke, seite trennt Hin- und Rückseil. */
    private Vector3 punkt(float s, float seite, Vector3 out) {
        float d = MathUtils.clamp(s, 0, 1) * seilLaenge;
        int k = 1;
        while (k < seil.size - 1 && d > seil.get(k).dst(seil.get(k - 1))) { d -= seil.get(k).dst(seil.get(k - 1)); k++; }
        Vector3 p = seil.get(k - 1), q = seil.get(k);
        out.set(p).lerp(q, Math.min(1, d / p.dst(q)));
        Vector3 u = seil.first(), o = seil.peek();
        float dx = o.x - u.x, dz = o.z - u.z, l = (float) Math.sqrt(dx * dx + dz * dz);
        return out.add(dz / l * seite, 0, -dx / l * seite);
    }
    /** Stelle der Kabine, die zweite fährt immer entgegengesetzt. */
    private float lage(int k) {
        float t = uhr % (2 * (FAHRT + HALT)), s;
        if (t < HALT) s = 0;
        else if (t < HALT + FAHRT) s = (t - HALT) / FAHRT;
        else if (t < 2 * HALT + FAHRT) s = 1;
        else s = 1 - (t - 2 * HALT - FAHRT) / FAHRT;
        s = s * s * (3 - 2 * s) * .5f + s * .5f; // sanft anfahren
        return k == 0 ? s : 1 - s;
    }
    private boolean haelt() { float t = uhr % (FAHRT + HALT); return t < HALT; }

    public final Schlittelrennen rennen = new Schlittelrennen();

    @Override public void update(GameWorld w, float dt) {
        uhr += dt;
        Player p = w.player;
        if (rennen.update(w, dt)) return;
        if (dabei >= 0) { fahren(w, p); return; }
        if (p.dead || p.vehicle != null || !p.onGround) return;
        for (int i = 0; i < alle.size; i++) {
            Berg b = alle.get(i);
            float d = p.pos.dst2(b.x, b.y, b.z);
            if (d > 20 * 20) continue;
            if (!b.oben) {
                b.oben = true;
                Preferences pr = prefs();
                if (pr != null) { pr.putBoolean("oben" + i, true); pr.flush(); }
                w.addMoney(LOHN, null);
                AudioSystem.play(w, "mission", .8f);
                w.toast(b.name.toUpperCase(java.util.Locale.ROOT) + ", " + Math.round(b.y) + " M! +CHF " + LOHN, 4, new Color(1, .85f, .2f, 1));
            }
            if (d < 7 * 7 && p.reachVehicle == null) {
                p.claimAction("GLEITSCHIRM");
                if (w.controls.actionPressed) {
                    w.controls.actionPressed = false;
                    AircraftSystem.get(w).gleiten(w);
                    w.toast("Lenk mit dem Blick!", 2.5f);
                }
                return;
            }
        }
        if (seil.size < 2) return;
        boolean unten = p.pos.dst2(seil.first()) < 36, oben = p.pos.dst2(seil.peek()) < 36;
        if (!unten && !oben) return;
        int k = -1;
        if (haelt()) k = lage(0) < .5f == unten ? 0 : 1;
        p.claimAction("SEILBAHN");
        if (!w.controls.actionPressed) return;
        w.controls.actionPressed = false;
        if (!w.spendMoney(PREIS, "Seilbahn")) return;
        if (k < 0) { uhr += FAHRT + HALT - uhr % (FAHRT + HALT) + HALT * .5f; k = lage(0) < .5f == unten ? 0 : 1; } // sie kommt sofort, niemand wartet eine Minute
        dabei = k;
        AudioSystem.play(w, "cash", .6f);
    }

    private void fahren(GameWorld w, Player p) {
        if (p.dead || p.vehicle != null) { dabei = -1; return; }
        float s = lage(dabei);
        punkt(s, dabei == 0 ? 2.6f : -2.6f, v);
        p.pos.set(v.x, v.y + .3f, v.z);
        p.vel.setZero();
        p.onGround = true;
        boolean warten = haelt() && uhr % (FAHRT + HALT) < HALT * .9f;
        p.claimAction(warten ? "AUSSTEIGEN" : "ANS ZIEL");
        if (!warten && !haelt() && fuhr && w.controls.actionPressed) { uhr += FAHRT + HALT - uhr % (FAHRT + HALT) + .1f; s = lage(dabei); }
        boolean angekommen = haelt() && fuhr;
        if (!haelt()) fuhr = true;
        if (angekommen || warten && w.controls.actionPressed) {
            Vector3 e = s < .5f ? seil.first() : seil.peek();
            float a = MathUtils.random(-1f, 1f);
            p.pos.set(e.x + a, w.groundHeight(e.x + a, e.z, e.y + 1), e.z);
            dabei = -1; fuhr = false;
        }
        w.controls.actionPressed = false;
    }
    private boolean fuhr;

    // ---------- Bild ----------
    private static void q(MeshPartBuilder b, int c, float x, float y, float z, float sx, float sy, float sz) {
        b.setColor((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, 1);
        BoxShapeBuilder.build(b, x, y, z, sx, sy, sz);
    }
    private static MeshPartBuilder teil(com.badlogic.gdx.graphics.g3d.utils.ModelBuilder mb) {
        mb.begin();
        return mb.part("t", GL20.GL_TRIANGLES, Usage.Position | Usage.Normal | Usage.ColorPacked, new Material(ColorAttribute.createDiffuse(Color.WHITE)));
    }

    private void bauen(GameWorld w) {
        var mb = w.models.builder();
        MeshPartBuilder b = teil(mb);
        q(b, 0x8a8880, 0, .3f, 0, 2.2f, .7f, 2.2f); q(b, 0x74726c, .3f, .8f, .1f, 1.2f, .5f, 1.3f);
        q(b, 0x6b4526, 0, 3.4f, 0, .38f, 5.4f, .38f); q(b, 0x6b4526, 0, 4.7f, 0, 2.9f, .38f, .38f);
        q(b, 0xd8b040, 0, 4.7f, .2f, .6f, .6f, .1f);
        for (int s = -1; s <= 1; s += 2) { q(b, 0x7a5230, s * 3.4f, .55f, 0, .6f, .12f, 2.4f); q(b, 0x4a3220, s * 3.4f, .25f, .9f, .5f, .5f, .15f); q(b, 0x4a3220, s * 3.4f, .25f, -.9f, .5f, .5f, .15f); }
        q(b, 0xc8302a, -4.4f, 1.4f, 2.6f, .1f, 2.8f, .1f); q(b, 0xf07028, -4.4f, 2.6f, 2.0f, .3f, .4f, 1.3f); // Windsack
        Model kreuz = mb.end();
        for (Berg g : alle) { g.kreuz = new ModelInstance(kreuz); g.kreuz.transform.setToTranslation(g.x, g.y - .2f, g.z); }
        if (seil.size < 2) return;
        b = teil(mb);
        q(b, 0x2c2f36, 0, .1f, 0, 2.7f, .2f, 2.7f); q(b, 0xc02a24, 0, .65f, 1.3f, 2.7f, .9f, .08f); q(b, 0xc02a24, 0, .65f, -1.3f, 2.7f, .9f, .08f);
        q(b, 0xc02a24, 1.3f, .65f, 0, .08f, .9f, 2.7f); q(b, 0xc02a24, -1.3f, .65f, 0, .08f, .9f, 2.7f);
        for (int i = -1; i <= 1; i += 2) for (int j = -1; j <= 1; j += 2) q(b, 0xe8e4da, i * 1.3f, 1.7f, j * 1.3f, .12f, 1.4f, .12f);
        q(b, 0xe8e4da, 0, 2.45f, 0, 2.8f, .16f, 2.8f); q(b, 0x3a3d44, 0, 3.6f, 0, .14f, 2.2f, .14f); q(b, 0x3a3d44, 0, 4.7f, 0, .3f, .3f, 1.1f);
        Model kab = mb.end();
        for (int i = 0; i < 2; i++) kabine[i] = new ModelInstance(kab);
        // Seile, Masten und Stationen in Weltkoordinaten
        b = teil(mb);
        Vector3 u = seil.first(), o = seil.peek();
        float dx = o.x - u.x, dz = o.z - u.z, l = (float) Math.sqrt(dx * dx + dz * dz), nx = dz / l, nz = -dx / l;
        for (int k = 1; k < seil.size; k++) for (int s = -1; s <= 1; s += 2) seilstueck(b, seil.get(k - 1), seil.get(k), nx * 2.6f * s, nz * 2.6f * s);
        for (int k = 0; k < seil.size; k++) {
            Vector3 q = seil.get(k);
            float unten = w.city.boden(q.x, q.z), hoch = q.y + 4.9f - unten;
            q(b, 0x7c828c, q.x, unten + hoch / 2, q.z, .7f, hoch, .7f);
            for (int s = -5; s <= 5; s++) q(b, 0x6a7078, q.x + nx * .55f * s, q.y + 4.95f, q.z + nz * .55f * s, .6f, .3f, .6f);
        }
        Model fest = mb.end();
        bahn = new ModelInstance(fest);
    }

    private void seilstueck(MeshPartBuilder b, Vector3 p, Vector3 q, float ox, float oz) {
        b.setColor(.16f, .16f, .18f, 1);
        float y = 4.75f, d = .06f;
        b.rect(p.x + ox, p.y + y - d, p.z + oz, q.x + ox, q.y + y - d, q.z + oz, q.x + ox, q.y + y + d, q.z + oz, p.x + ox, p.y + y + d, p.z + oz, 0, 1, 0);
        b.rect(q.x + ox, q.y + y - d, q.z + oz, p.x + ox, p.y + y - d, p.z + oz, p.x + ox, p.y + y + d, p.z + oz, q.x + ox, q.y + y + d, q.z + oz, 0, 1, 0);
        float l = (float) Math.hypot(q.x - p.x, q.z - p.z), sx = (q.z - p.z) / l * d, sz = -(q.x - p.x) / l * d;
        b.rect(p.x + ox - sx, p.y + y, p.z + oz - sz, q.x + ox - sx, q.y + y, q.z + oz - sz, q.x + ox + sx, q.y + y, q.z + oz + sz, p.x + ox + sx, p.y + y, p.z + oz + sz, 0, 1, 0);
        b.rect(q.x + ox - sx, q.y + y, q.z + oz - sz, p.x + ox - sx, p.y + y, p.z + oz - sz, p.x + ox + sx, p.y + y, p.z + oz + sz, q.x + ox + sx, q.y + y, q.z + oz + sz, 0, -1, 0);
    }

    @Override public void render3d(GameWorld w, RenderContext ctx) {
        if (alle.size == 0) return;
        rennen.render3d(w, ctx);
        if (alle.first().kreuz == null) bauen(w);
        float weit = ctx.viewDistance * ctx.viewDistance;
        for (Berg b : alle) {
            v.set(b.x, b.y + 2, b.z);
            if (v.dst2(ctx.cam.position) < weit) ctx.draw(b.kreuz, v, 6);
        }
        if (bahn == null) return;
        a.set(seil.first()).lerp(seil.peek(), .5f);
        float r = seilLaenge / 2 + 20;
        if (a.dst(ctx.cam.position) > ctx.viewDistance + r) return;
        ctx.draw(bahn, a, r);
        for (int k = 0; k < 2; k++) {
            punkt(lage(k), k == 0 ? 2.6f : -2.6f, v);
            Vector3 u = seil.first(), o = seil.peek();
            kabine[k].transform.setToTranslation(v).rotateRad(Vector3.Y, MathUtils.atan2(o.x - u.x, o.z - u.z));
            ctx.draw(kabine[k], v, 5);
        }
    }
}
