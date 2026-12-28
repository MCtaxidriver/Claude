package ch.blockcity.render;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.city.Mobiliar;
import ch.blockcity.city.Strassenbild;
import ch.blockcity.entity.Vehicle;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;

/**
 * Echtes Licht in der Nacht: Die zehn nächsten Laternen und die Scheinwerfer von drei Autos beleuchten Hauswände, Autos und Leute.
 * Ich rechne die Orte einmal pro Bild aus, der Shader der Stadt liest sie hier ab. Alles steht relativ zur Kamera, sonst wird es weit draussen ungenau.
 */
final class Licht {
    static final int LAMPEN = 10, KEGEL = 3;
    final float[] ort = new float[96 * 3], ton = new float[96 * 3], abstand = new float[96]; private final float[] farben = new float[LAMPEN * 3], lampen = new float[LAMPEN * 4], kegel = new float[KEGEL * 4], richt = new float[KEGEL * 4], h = new float[4];
    private final int[] segmente = new int[512], wahl = new int[LAMPEN + 1];
    private final Vehicle[] autos = new Vehicle[KEGEL]; private final float[] weg = new float[KEGEL];
    int n; private float warte; float nacht; private final com.badlogic.gdx.utils.IntSet haeuser = new com.badlogic.gdx.utils.IntSet(); private final com.badlogic.gdx.graphics.Color c1 = new com.badlogic.gdx.graphics.Color();

    /** Laternen, die nicht im Strassenplan stehen: Firmengelände, Haltestellen, Höfe. {x, y, z} des Lichts. */
    private static final com.badlogic.gdx.utils.Array<float[]> EXTRA = new com.badlogic.gdx.utils.Array<>();
    static void extra(float x, float y, float z) { for (float[] e : EXTRA) if (Math.abs(e[0] - x) < .5f && Math.abs(e[2] - z) < .5f) { e[1] = y; return; } EXTRA.add(new float[]{x, y, z}); }
    static void leer() { EXTRA.clear(); }

    void sammeln(GameWorld w, PerspectiveCamera c, float dt) {
        nacht = ch.blockcity.ui.Settings.effekte() > 0 && w.city.fremd == null ? ch.blockcity.vehicles.VehicleLights.night(w.dayTime) : 0;
        if (nacht <= .02f || c.position.y > 200) { nacht = 0; return; }
        float fx = c.position.x + c.direction.x * 14, fz = c.position.z + c.direction.z * 14; CityMap m = w.city;
        if ((warte -= dt) <= 0) {
            warte = .3f; n = 0; int cx = CityMap.cellOf(fx), cz = CityMap.cellOf(fz);
            for (int z = cz - 8; z <= cz + 8; z++) for (int x = cx - 8; x <= cx + 8; x++) if (m.tile(x, z) == CityMap.SIDEWALK && Mobiliar.art(m, x, z, h) == Mobiliar.LATERNE) dazu(m, h[0] + h[2] * .5f, h[1] + h[3] * .5f);
            if (m.roads != null) { int k = Math.min(segmente.length, m.roads.segmentsInCells(cx - 8, cz - 8, cx + 8, cz + 8, segmente)); for (int i = 0; i < k; i++) if (Strassenbild.laterne(m, segmente[i], h)) dazu(m, h[0], h[1]); }
            for (float[] q : m.masten) if (Math.abs(q[0] - fx) < 64 && Math.abs(q[1] - fz) < 64 && !m.umgefahren(CityMap.cellOf(q[0]), CityMap.cellOf(q[1]))) dazu(m, q[0], q[1]);
            // Ladenschilder leuchten in ihrer Farbe auf das Trottoir davor
            haeuser.clear(); for (int z = cz - 7; z <= cz + 7; z++) for (int x = cx - 7; x <= cx + 7; x++) if (m.tile(x, z) == CityMap.BUILDING) { int id = m.buildingId[CityMap.idx(x, z)]; if (id < 0 || !haeuser.add(id)) continue; CityMap.Building b = m.buildings.get(id); if (b.weg || b.sign == 0 || n >= abstand.length) continue; com.badlogic.gdx.graphics.Color.rgba8888ToColor(c1, b.sign); float g = Math.max(.2f, Math.max(c1.r, Math.max(c1.g, c1.b))), lx = (b.x0 + b.x1) * CityMap.CELL / 2f, lz = b.z0 * CityMap.CELL - 2.2f; neu(lx, m.boden(lx, lz) + 4.4f, lz, .25f + .75f * c1.r / g, .25f + .75f * c1.g / g, .25f + .75f * c1.b / g); }
            for (float[] e : EXTRA) if (n < abstand.length && Math.abs(e[0] - fx) < 64 && Math.abs(e[2] - fz) < 64) neu(e[0], e[1], e[2], 1, .74f, .42f);
        }
        // Die nächsten zehn. Die elfte sagt, wo das Licht ausläuft, damit keine Laterne plötzlich anspringt
        for (int i = 0; i < n; i++) { float dx = ort[i * 3] - fx, dz = ort[i * 3 + 2] - fz; abstand[i] = (float) Math.sqrt(dx * dx + dz * dz); }
        int g = 0; for (int i = 0; i < n; i++) { int k = g < wahl.length ? g++ : abstand[wahl[g - 1]] > abstand[i] ? g - 1 : -1; if (k < 0) continue; while (k > 0 && abstand[wahl[k - 1]] > abstand[i]) { wahl[k] = wahl[k - 1]; k--; } wahl[k] = i; }
        float ende = g > LAMPEN ? Math.min(60, abstand[wahl[LAMPEN]]) : 60;
        for (int i = 0; i < LAMPEN; i++) { int o = i * 4; if (i >= g) { lampen[o + 3] = 0; continue; } int k = wahl[i]; lampen[o] = ort[k * 3] - c.position.x; lampen[o + 1] = ort[k * 3 + 1] - c.position.y; lampen[o + 2] = ort[k * 3 + 2] - c.position.z; lampen[o + 3] = MathUtils.clamp((ende - abstand[k]) / 10, 0, 1) * nacht; System.arraycopy(ton, k * 3, farben, i * 3, 3); }
        for (int i = 0; i < KEGEL; i++) { autos[i] = null; weg[i] = 1e9f; }
        for (int i = 0; i < w.vehicles.size; i++) {
            Vehicle v = w.vehicles.get(i); if (v.driver == null || v.instance == null || !(v instanceof ch.blockcity.entity.Car) || v.health <= 0) continue;
            float d = v == w.player.vehicle ? 0 : v.pos.dst(c.position); if (d > 70) continue; int k = KEGEL - 1; if (weg[k] <= d) continue; while (k > 0 && weg[k - 1] > d) { weg[k] = weg[k - 1]; autos[k] = autos[k - 1]; k--; } weg[k] = d; autos[k] = v;
        }
        for (int i = 0; i < KEGEL; i++) {
            int o = i * 4; Vehicle v = autos[i]; if (v == null) { kegel[o + 3] = 0; continue; } float s = MathUtils.sin(v.yaw), k = MathUtils.cos(v.yaw), l = v.length * .5f;
            kegel[o] = v.pos.x + s * l - c.position.x; kegel[o + 1] = v.pos.y + .8f - c.position.y; kegel[o + 2] = v.pos.z + k * l - c.position.z; kegel[o + 3] = MathUtils.clamp((70 - weg[i]) / 15, 0, 1) * Math.min(1, nacht * 1.6f);
            richt[o] = s * .996f; richt[o + 1] = -.085f; richt[o + 2] = k * .996f; richt[o + 3] = 0;
        }
    }
    private void dazu(CityMap m, float x, float z) { neu(x, m.boden(x, z) + 6, z, 1, .74f, .42f); }
    private void neu(float x, float y, float z, float r, float g, float b) { if (n >= abstand.length) return; int o = n++ * 3; ort[o] = x; ort[o + 1] = y; ort[o + 2] = z; ton[o] = r; ton[o + 1] = g; ton[o + 2] = b; }

    void setzen(ShaderProgram s) {
        s.setUniformf("u_nachtlicht", nacht); if (nacht <= 0) return;
        s.setUniform4fv("u_lampen", lampen, 0, lampen.length); s.setUniform3fv("u_farben", farben, 0, farben.length); s.setUniform4fv("u_kegel", kegel, 0, kegel.length); s.setUniform4fv("u_richt", richt, 0, richt.length);
    }

    /** Steht im Eckenshader für Leute und Kleinteile und im Punktshader für Häuser, Boden und Autos. */
    static String funktion(String genau) {
        return "uniform float u_nachtlicht;\nuniform vec3 u_farben[" + LAMPEN + "];\nuniform " + genau + " vec4 u_lampen[" + LAMPEN + "];\nuniform " + genau + " vec4 u_kegel[" + KEGEL + "];\nuniform vec4 u_richt[" + KEGEL + "];\n"
                + "vec3 lampenlicht(" + genau + " vec3 p, vec3 n) {\n if (u_nachtlicht <= 0.0) return vec3(0.0);\n vec3 a = vec3(0.0); float b = 0.0; float boden = n.y > 0.8 ? 0.4 : 0.8;\n"
                + " for (int i = 0; i < " + LAMPEN + "; i++) { " + genau + " vec3 l = u_lampen[i].xyz - p; " + genau + " float d = dot(l, l); float k = max(1.0 - d * 0.0036, 0.0); a += k * k * max(dot(n, l) / sqrt(d + 0.01) * 0.85 + 0.15, 0.0) * u_lampen[i].w * smoothstep(-2.0, 1.5, l.y) * u_farben[i]; }\n"
                + " for (int i = 0; i < " + KEGEL + "; i++) { " + genau + " vec3 l = u_kegel[i].xyz - p; " + genau + " float d = length(l) + 0.01; float c = -dot(l, u_richt[i].xyz) / d; b += smoothstep(0.84, 0.97, c) * max(1.0 - d * 0.02, 0.0) / (1.0 + d * 0.05) * (0.3 + 0.7 * max(dot(n, l) / d, 0.0)) * smoothstep(0.3, 2.5, d) * u_kegel[i].w; }\n"
                + " return a / max(1.0, max(a.r, max(a.g, a.b)) * 1.85) * boden * 1.2 + vec3(1.0, 0.95, 0.82) * b * 1.5;\n}\n";
    }
}
