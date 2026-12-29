package ch.blockcity.vehicles;

import ch.blockcity.GameWorld;
import ch.blockcity.entity.Car;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.IntAttribute;
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Reifenspuren und Rauch beim Driften, Staub bei der Landung. Alle Spuren liegen in einem einzigen Netz. */
public final class Driftspur implements GameSystem {
    private static final int FELDER = 260, WOLKEN = 26;
    private final GameWorld w; private Model netz; private ModelInstance spur; private float[] ecken; private int breite, naechstes; private final float[][] letzt = new float[2][4]; private boolean lief; private float bestWeite, rauchT, hinweis;
    private final ModelInstance[] wolke = new ModelInstance[WOLKEN]; private final float[][] wo = new float[WOLKEN][8]; private int naechste;

    public static Driftspur get(GameWorld w) { return w.system(Driftspur.class); }
    public Driftspur(GameWorld w) { this.w = w; for (float[] q : wo) q[6] = -1; }

    private void bauen() {
        ModelBuilder mb = new ModelBuilder(); mb.begin();
        MeshPartBuilder p = mb.part("s", GL20.GL_TRIANGLES, Usage.Position | Usage.Normal | Usage.ColorPacked, new Material(ColorAttribute.createDiffuse(Color.WHITE), IntAttribute.createCullFace(GL20.GL_NONE)));
        p.setColor(new Color(.07f, .07f, .08f, 1)); Vector3 n = new Vector3(0, 1, 0), a = new Vector3(0, -900, 0);
        for (int i = 0; i < FELDER; i++) p.rect(a, a, a, a, n);
        netz = mb.end(); spur = new ModelInstance(netz); Mesh m = netz.meshes.first(); breite = m.getVertexSize() / 4; ecken = new float[4 * breite]; m.getVertices(0, ecken.length, ecken);
        for (int k = 0; k < 2; k++) { mb.begin(); p = mb.part("w", GL20.GL_TRIANGLES, Usage.Position | Usage.Normal, new Material(ColorAttribute.createDiffuse(k == 0 ? new Color(.86f, .87f, .89f, 1) : new Color(.74f, .69f, .6f, 1)))); p.box(1, .7f, 1); Model q = mb.end(); for (int i = k; i < WOLKEN; i += 2) wolke[i] = new ModelInstance(q); }
    }
    /** Ein Stück Spur von der letzten zur jetzigen Stelle eines Hinterrads. */
    private void stueck(float ax, float ay, float az, float bx, float by, float bz, float b) {
        float dx = bx - ax, dz = bz - az, l = (float) Math.sqrt(dx * dx + dz * dz); if (l < .01f || l > 6) return; float qx = -dz / l * b, qz = dx / l * b;
        setz(0, ax - qx, ay, az - qz); setz(1, ax + qx, ay, az + qz); setz(2, bx + qx, by, bz + qz); setz(3, bx - qx, by, bz - qz);
        netz.meshes.first().updateVertices(naechstes * ecken.length, ecken); naechstes = (naechstes + 1) % FELDER;
    }
    private void setz(int i, float x, float y, float z) { ecken[i * breite] = x; ecken[i * breite + 1] = y; ecken[i * breite + 2] = z; }
    private void puff(boolean staub, float x, float y, float z, float vx, float vy, float vz, float gross) {
        int i = naechste * 2 % WOLKEN + (staub ? 1 : 0); naechste++; float[] q = wo[i]; q[0] = x; q[1] = y; q[2] = z; q[3] = vx; q[4] = vy; q[5] = vz; q[6] = 0; q[7] = gross;
    }

    @Override public void update(GameWorld world, float dt) {
        for (float[] q : wo) if (q[6] >= 0) { q[6] += dt * 1.9f; q[0] += q[3] * dt; q[1] += q[4] * dt; q[2] += q[5] * dt; q[3] *= 1 - Math.min(1, 2 * dt); q[5] *= 1 - Math.min(1, 2 * dt); if (q[6] >= 1) q[6] = -1; }
        if (!(w.player.vehicle instanceof Car c) || c.stAir || c.exploded || c.type == null || Math.abs(c.slip) < 2.4f || c.isAircraft() || w.city.fremd != null || w.city.wasser(c.pos.x, c.pos.z)) { lief = false; return; }
        float fx = c.forwardX(), fz = c.forwardZ(), hinten = -c.length * .32f, seite = c.width * .4f; byte t = w.city.tileAt(c.pos.x, c.pos.z); boolean fest = ch.blockcity.city.CityMap.roadTile(t) || t == ch.blockcity.city.CityMap.RUNWAY || t == ch.blockcity.city.CityMap.SIDEWALK || t == ch.blockcity.city.CityMap.PLAZA || t == ch.blockcity.city.CityMap.BRIDGE || c.pos.y > w.city.boden(c.pos.x, c.pos.z) + 1;
        if (netz == null) bauen(); rauchT -= dt; boolean winter = ch.blockcity.world.Winter.an();
        boolean weit = !lief; for (int k = 0; k < 2; k++) { float s = k == 0 ? seite : -seite, x = c.pos.x + fx * hinten + fz * s, z = c.pos.z + fz * hinten - fx * s; if (lief && Vector3.dst2(x, 0, z, letzt[k][0], 0, letzt[k][2]) > .45f * .45f) weit = true; }
        for (int k = 0; k < 2; k++) {
            float s = k == 0 ? seite : -seite, x = c.pos.x + fx * hinten + fz * s, z = c.pos.z + fz * hinten - fx * s, y = Math.max(c.pos.y, w.groundHeight(x, z, c.pos.y + .3f)) + .075f;
            if (weit) { if (lief && fest) stueck(letzt[k][0], letzt[k][1], letzt[k][2], x, y, z, c.type.style == VehicleType.STYLE_BIKE ? .07f : .13f); letzt[k][0] = x; letzt[k][1] = y; letzt[k][2] = z; }
            if (rauchT <= 0) puff(!fest && !winter, x, y + .2f, z, c.worldVx() * .15f + MathUtils.random(-1f, 1f), MathUtils.random(.7f, 1.6f), c.worldVz() * .15f + MathUtils.random(-1f, 1f), .2f + Math.min(.26f, Math.abs(c.slip) * .025f));
        }
        if (rauchT <= 0) rauchT = .045f; lief = true;
    }
    /** Staub unter allen vier Rädern nach einem Sprung. */
    public static void staub(GameWorld w, Car c, float v) {
        Driftspur d = get(w); if (d == null) return; if (d.netz == null) d.bauen(); int n = v > 9 ? 10 : 6;
        for (int i = 0; i < n; i++) { float a = i * MathUtils.PI2 / n, s = 1.2f + v * .12f; d.puff(true, c.pos.x + MathUtils.sin(a) * 1.2f, c.pos.y + .15f, c.pos.z + MathUtils.cos(a) * 1.2f, MathUtils.sin(a) * s, .5f, MathUtils.cos(a) * s, .18f + v * .014f); }
    }
    /** Der Wagen steht wieder gerade: kleiner Schub nach vorne und die Weite, wenn sie sich sehen lässt. */
    public static void fertig(GameWorld w, Car c, float meter) {
        Driftspur d = get(w); if (d == null || meter < 18 || c.stAir) return; if (w.controls.moveY > .1f && c.speed > 5) c.speed = Math.min(c.maxSpeed * 1.04f, c.speed + Math.min(7, 2 + meter * .06f));
        ch.blockcity.spass.Schwung.plus(w, "DRIFT " + Math.round(meter) + " M", Math.min(40, meter * .45f));
        boolean neu = meter > d.bestWeite + 1; if (neu) d.bestWeite = meter; if (meter > 30) w.toast("Drift " + Math.round(meter) + " m" + (neu && meter > 45 ? ", neuer Rekord!" : ""), 1.8f, new Color(1, .85f, .3f, 1)); if (meter > 150) ch.blockcity.missions.Achievements.gib(w, "Querfahrer");
    }
    @Override public void render3d(GameWorld world, RenderContext ctx) {
        if (netz == null || w.city.fremd != null) return; ctx.batch.render(spur, ctx.env);
        for (int i = 0; i < WOLKEN; i++) { float[] q = wo[i]; if (q[6] < 0) continue; float s = q[7] * (.45f + 1.5f * q[6]) * (q[6] > .6f ? (1 - q[6]) / .4f : 1); if (s < .02f) continue; wolke[i].transform.setToTranslation(q[0], q[1], q[2]).rotate(Vector3.Y, i * 40 + q[6] * 60).rotate(Vector3.X, i * 23).scale(s, s, s); ctx.batch.render(wolke[i], ctx.env); }
        ctx.batch.flush();
    }
}
