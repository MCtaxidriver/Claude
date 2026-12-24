package ch.blockcity.render;

import static ch.blockcity.city.CityMap.CELL;

import ch.blockcity.city.CityMap;
import ch.blockcity.city.Gelaende;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.collision.BoundingBox;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.ShortArray;

/**
 * Berge und Hochhäuser jenseits der Sichtweite, als blasse Umrisse vor dem Himmel. Ich zeichne sie vor der Stadt mit einer eigenen
 * Kamera. Weil hohe Bauteile im Nebel denselben Rest Farbe behalten, sieht man den Übergang nicht.
 */
final class Fernsicht {
    /** Ab dieser Höhe wird etwas aus der Ferne sichtbar, darüber nimmt es bis HOCH zu. */
    static final float TIEF = 18, HOCH = 55, KLAR = .3f;
    private static final int SCHRITT = 3;
    /** Die Welt in 6 mal 6 Stücken, damit ich nur zeichne, was im Blick und weit genug weg ist. */
    private static final int TEILE = 7;
    private static final float TEIL = CityMap.SIZE * CELL / TEILE;
    private final Mesh[] netze = new Mesh[TEILE * TEILE];
    private final BoundingBox[] kasten = new BoundingBox[TEILE * TEILE];
    private final ShaderProgram shader;
    private final PerspectiveCamera cam = new PerspectiveCamera();
    private final FloatArray[] punkte = new FloatArray[TEILE * TEILE];
    private final ShortArray[] ecken = new ShortArray[TEILE * TEILE];
    private FloatArray v;
    private ShortArray k;

    Fernsicht(CityMap m) {
        shader = new ShaderProgram(
                "attribute vec3 a_position; attribute vec4 a_color; uniform mat4 u_pv; uniform vec3 u_auge; varying vec3 v_farbe; varying float v_da; varying float v_weit;\n"
                + "void main() { v_farbe = a_color.rgb; v_da = smoothstep(" + TIEF + ", " + HOCH + ", a_position.y); vec3 d = a_position - u_auge; v_weit = length(d) * 0.001; gl_Position = u_pv * vec4(a_position, 1.0); }",
                "#ifdef GL_ES\nprecision mediump float;\n#endif\nvarying vec3 v_farbe; varying float v_da; varying float v_weit; uniform vec3 u_himmel; uniform vec3 u_licht; uniform float u_klar; uniform float u_nah; uniform float u_schnee;\n"
                + "void main() { if (v_weit < u_nah || v_da < 0.02) discard; gl_FragColor = vec4(mix(u_himmel, mix(v_farbe, vec3(0.86, 0.9, 0.96), u_schnee) * u_licht, v_da * u_klar), 1.0); }");
        if (!shader.isCompiled()) { Gdx.app.error("Fernsicht", shader.getLog()); return; }
        for (int i = 0; i < punkte.length; i++) { punkte[i] = new FloatArray(); ecken[i] = new ShortArray(); }
        Gelaende g = m.gelaende;
        if (g != null) for (int j = 0; j + SCHRITT < Gelaende.N; j += SCHRITT) for (int i = 0; i + SCHRITT < Gelaende.N; i += SCHRITT) {
            float a = g.ecke(i, j), b = g.ecke(i + SCHRITT, j), c = g.ecke(i, j + SCHRITT), d = g.ecke(i + SCHRITT, j + SCHRITT);
            float h = Math.max(Math.max(a, b), Math.max(c, d));
            if (h < TIEF) continue;
            float licht = .8f + Math.max(-.3f, Math.min(.3f, (a + c - b - d) / (4 * CELL * SCHRITT)));
            float f = h > 84 ? Color.toFloatBits(.92f * licht, .95f * licht, licht, 1) : h > 62 ? Color.toFloatBits(.5f * licht, .5f * licht, .5f * licht, 1) : Color.toFloatBits(.25f * licht, .42f * licht, .24f * licht, 1);
            teil(i * CELL, j * CELL);
            short n = (short) (v.size / 4);
            float x = i * CELL, z = j * CELL, s = SCHRITT * CELL;
            v.addAll(x, a, z, f); v.addAll(x + s, b, z, f); v.addAll(x, c, z + s, f); v.addAll(x + s, d, z + s, f);
            eck(n, 0, 1, 2); eck(n, 1, 3, 2);
        }
        for (CityMap.Building b : m.buildings) {
            if (b.weg || b.height < 30) continue;
            Color.rgba8888ToColor(farbe, b.color);
            float f1 = Color.toFloatBits(farbe.r * .8f, farbe.g * .8f, farbe.b * .8f, 1), f2 = Color.toFloatBits(farbe.r * .6f, farbe.g * .6f, farbe.b * .6f, 1);
            float x0 = b.x0 * CELL + 1, x1 = b.x1 * CELL - 1, z0 = b.z0 * CELL + 1, z1 = b.z1 * CELL - 1;
            boolean schmal = m.schmal(b);
            if (schmal) { float mx = (x0 + x1) / 2, mz = (z0 + z1) / 2; x0 = mx - 1.5f; x1 = mx + 1.5f; z0 = mz - 1.5f; z1 = mz + 1.5f; }
            teil((x0 + x1) / 2, (z0 + z1) / 2);
            wand(x0, z0, x1, z0, b.height, f1); wand(x1, z0, x1, z1, b.height, f2); wand(x1, z1, x0, z1, b.height, f1); wand(x0, z1, x0, z0, b.height, f2);
        }
        schliessen();
    }
    private final Color farbe = new Color();

    private void wand(float ax, float az, float bx, float bz, float h, float f) {
        short n = (short) (v.size / 4);
        v.addAll(ax, 0, az, f); v.addAll(bx, 0, bz, f); v.addAll(ax, h, az, f); v.addAll(bx, h, bz, f);
        eck(n, 0, 1, 2); eck(n, 1, 3, 2);
    }
    private void eck(int n, int a, int b, int c) { k.add(n + a); k.add(n + b); k.add(n + c); }
    private void teil(float x, float z) {
        int i = Math.max(0, Math.min(TEILE - 1, (int) (z / TEIL))) * TEILE + Math.max(0, Math.min(TEILE - 1, (int) (x / TEIL)));
        v = punkte[i]; k = ecken[i];
    }
    private void schliessen() {
        for (int i = 0; i < netze.length; i++) {
            v = punkte[i]; k = ecken[i];
            if (v.size == 0) continue;
            Mesh n = netze[i] = new Mesh(true, v.size / 4, k.size, VertexAttribute.Position(), VertexAttribute.ColorPacked());
            n.setVertices(v.items, 0, v.size);
            n.setIndices(k.items, 0, k.size);
            kasten[i] = new BoundingBox().inf();
            for (int j = 0; j < v.size; j += 4) kasten[i].ext(v.items[j], v.items[j + 1], v.items[j + 2]);
            punkte[i] = null; ecken[i] = null;
        }
        v = null; k = null;
    }

    void zeichnen(PerspectiveCamera c, Color himmel, Color licht, float klar, float sicht) {
        if (klar < .01f) return;
        cam.position.set(c.position); cam.direction.set(c.direction); cam.up.set(c.up);
        cam.fieldOfView = c.fieldOfView; cam.viewportWidth = c.viewportWidth; cam.viewportHeight = c.viewportHeight;
        cam.near = 60; cam.far = 7000;
        cam.update();
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);
        Gdx.gl.glDepthFunc(GL20.GL_LEQUAL);
        Gdx.gl.glDepthMask(true);
        Gdx.gl.glDisable(GL20.GL_CULL_FACE);
        Gdx.gl.glDisable(GL20.GL_BLEND);
        shader.bind();
        shader.setUniformMatrix("u_pv", cam.combined);
        shader.setUniformf("u_auge", c.position);
        shader.setUniformf("u_himmel", himmel.r, himmel.g, himmel.b);
        shader.setUniformf("u_licht", licht.r, licht.g, licht.b);
        shader.setUniformf("u_klar", klar);
        shader.setUniformf("u_schnee", ch.blockcity.world.Winter.an() ? .85f : 0);
        shader.setUniformf("u_nah", sicht * .93f * .001f);
        float nah = sicht * .93f;
        for (int i = 0; i < netze.length; i++) {
            BoundingBox b = kasten[i];
            if (b == null || !cam.frustum.boundsInFrustum(b)) continue;
            float dx = Math.max(c.position.x - b.min.x, b.max.x - c.position.x), dy = Math.max(c.position.y - b.min.y, b.max.y - c.position.y), dz = Math.max(c.position.z - b.min.z, b.max.z - c.position.z);
            if (dx * dx + dy * dy + dz * dz < nah * nah) continue; // liegt ganz in der normalen Sichtweite
            netze[i].render(shader, GL20.GL_TRIANGLES);
        }
        Gdx.gl.glClear(GL20.GL_DEPTH_BUFFER_BIT);
    }

    void dispose() { for (Mesh n : netze) if (n != null) n.dispose(); shader.dispose(); }
}
