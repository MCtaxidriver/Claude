package ch.blockcity.render;

import static ch.blockcity.city.CityMap.CELL;

import ch.blockcity.city.Bauplan;
import ch.blockcity.city.CityMap;
import ch.blockcity.city.Gelaende;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.math.collision.BoundingBox;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.ShortArray;

/**
 * Die ganze Welt jenseits der Sichtweite, so leicht wie möglich: Häuser sind Kästen mit gerechneten Fenstern, der Boden ist ein grobes
 * Gitter mit einem Bild, in dem jede Zelle ein Pixel ist. Ich zeichne sie vor der Stadt mit einer eigenen Kamera. Stadt und Ferne
 * verblassen nach derselben Formel, darum sieht man den Übergang kaum.
 */
public final class Fernsicht {
    /** Eins durch die Strecke, nach der noch gut ein Drittel der Farbe übrig ist. 0 heisst: alter Nebel, der an der Sichtgrenze dicht ist. */
    static float dunst, nacht;
    /** Ab dieser Entfernung zeichne ich, davor ist alles Sache der Stadt. 0 heisst: gerade keine Fernsicht. */
    static float rand;
    static float dunst(float klar) { return 1 / (1900 * (float) Math.pow(klar, 2.9f)); }
    /** Fenster aus der Ferne, für den Boden der Stadt wie für die Kästen dieselben. */
    static final String FENSTER = """
            vec3 fernfenster(vec3 farbe, HIGH vec3 o, vec3 n, HIGH float weit, float nacht, vec3 himmel, float da) {
                HIGH vec2 q = vec2((abs(n.z) > 0.5 ? o.x : o.z) * 0.25, (o.y - 0.4) * 0.3333), z = floor(q); vec2 f = q - z;
                float r = fract(sin(dot(z, vec2(12.9898, 78.233)) + n.x * 3.0 + n.z) * 4375.85), fern = smoothstep(500.0, 1200.0, weit);
                float a = mix(step(0.2, f.x) * step(f.x, 0.8) * step(0.3, f.y) * step(f.y, 0.8), 0.3, fern) * da, p = fract(sin(dot(floor(q * 0.5), vec2(12.9898, 78.233)) + n.x) * 4375.85), an = mix(step(0.55, r), step(0.74, p) * 3.0, fern) * (1.0 + weit * 0.0006);
                return mix(farbe, mix(himmel * vec3(0.42, 0.5, 0.66), vec3(0.05, 0.07, 0.12), nacht), a * 0.8) + vec3(1.0, 0.76, 0.42) * a * an * nacht * (0.75 + 0.5 * fract(r * 13.0));
            }
            """;
    private static final int TEILE = 8, SCHRITT = 4;
    private static final float WELT = CityMap.SIZE * CELL, TEIL = WELT / TEILE;
    private final Mesh[] haus = new Mesh[TEILE * TEILE], land = new Mesh[TEILE * TEILE + 1];
    private final BoundingBox[] kasten = new BoundingBox[TEILE * TEILE];
    private final ShaderProgram wand, boden;
    private final Texture karte;
    /** Die Welt von oben, eine Zelle pro Pixel. Der Bildschirm im Auto zeigt sie auch. */
    static Texture bild;
    private final PerspectiveCamera cam = new PerspectiveCamera();
    private final FloatArray[] punkte = new FloatArray[TEILE * TEILE];
    private final ShortArray[] ecken = new ShortArray[TEILE * TEILE];
    private final Integer[] folge = new Integer[TEILE * TEILE]; private final float[] weit = new float[TEILE * TEILE];
    private FloatArray v;
    private ShortArray k;

    private static final String KOPF = "#ifdef GL_ES\n#ifdef GL_FRAGMENT_PRECISION_HIGH\nprecision highp float;\n#define HIGH highp\n#else\nprecision mediump float;\n#define HIGH mediump\n#endif\n#else\n#define HIGH\n#endif\n"
            + "uniform vec3 u_himmel; uniform float u_dunst; uniform float u_nah; uniform float u_nacht; uniform float u_schnee; varying HIGH vec3 v_weg; varying HIGH float v_tief; varying vec3 v_licht;\n";

    // ---------------------------------------------------------------- Bauten, die nicht im Stadtplan stehen, und alles, was fährt
    private final Mesh[] dazu = new Mesh[TEILE * TEILE]; private Fernfang fang; private boolean fertig; private final ch.blockcity.GameWorld welt; private final com.badlogic.gdx.utils.ObjectMap<com.badlogic.gdx.graphics.g3d.Model, Mesh> formen = new com.badlogic.gdx.utils.ObjectMap<>();
    /** Meldet einen fahrenden Körper: Modell, Ort und Richtung. */
    public interface Fahrt { void hier(com.badlogic.gdx.graphics.g3d.ModelInstance form, float x, float y, float z, float yaw); }
    private void sammeln() {
        if (fertig || welt == null || welt.city.fremd != null || welt.city.keller != null) return;
        if (fang == null) { for (int i = 0; i < punkte.length; i++) { punkte[i] = new FloatArray(); ecken[i] = new ShortArray(); } bahn(); Color d = new Color(); fang = new Fernfang(welt, (x0, y0, z0, x1, y1, z1, c) -> { teil((x0 + x1) / 2, (z0 + z1) / 2); if (v.size / 4 < 64000) quader(x0, z0, x1, z1, y0, y1, c, d.set(c).mul(.92f), true); }); }
        if (!fang.weiter()) return; fertig = true; fang = null; int max = 0;
        for (int i = 0; i < dazu.length; i++) { FloatArray p = punkte[i]; ShortArray e = ecken[i]; punkte[i] = null; ecken[i] = null; if (p.size == 0) continue; max = Math.max(max, p.size / 4); dazu[i] = netz(p.items, p.size, e.items, e.size); if (kasten[i] == null) kasten[i] = new BoundingBox().inf(); for (int j = 0; j < p.size; j += 4) kasten[i].ext(p.items[j], p.items[j + 1], p.items[j + 2]); }
        v = null; k = null; if (ch.blockcity.debug.TestScenario.env() != null) System.out.println("[FERN] dazu, grösstes Stück " + max + " Ecken");
    }
    /** Die Bahnlinie als Band auf Pfeilern. */
    private void bahn() {
        var l = ch.blockcity.verkehr.Bahn.get(welt); float[][] p = l == null ? null : l.fernLinie(); if (p == null) return; Color beton = new Color(.7f, .69f, .65f, 1), hell = new Color(.5f, .48f, .45f, 1); int n = p[0].length, s = 4;
        for (int i = 0; i < n; i += s) {
            int j = Math.min(i + s, n) % n; float ax = p[0][i], ay = p[1][i], az = p[2][i], bx = p[0][j], by = p[1][j], bz = p[2][j], dx = bx - ax, dz = bz - az, q = (float) Math.sqrt(dx * dx + dz * dz); if (q < .1f || q > 80) continue; float qx = dz / q * 2.4f, qz = -dx / q * 2.4f; teil(ax, az); int r = Math.abs(dx) > Math.abs(dz) ? 2 : 4;
            rampe(ax - qx, ay, az - qz, bx - qx, by, bz - qz, bx + qx, by, bz + qz, ax + qx, ay, az + qz, f(hell, 5, false)); for (int k = -1; k <= 1; k += 2) rampe(ax + k * qx, ay - 1.2f, az + k * qz, bx + k * qx, by - 1.2f, bz + k * qz, bx + k * qx, by + .4f, bz + k * qz, ax + k * qx, ay + .4f, az + k * qz, f(beton, k * (r == 4 ? qx : qz) > 0 ? r : r - 1, true));
            byte t = welt.city.tileAt(ax, az); if (CityMap.roadTile(t) || t == CityMap.BRIDGE) continue; float u = t == CityMap.WATER ? -2 : welt.city.boden(ax, az) - 1; if (ay - u > 2.5f) quader(ax - 1, az - 1, ax + 1, az + 1, u, ay - 1, beton, beton, true);
        }
    }
    private void rampe(float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz, float f) { int n = v.size / 4; v.addAll(ax, ay, az, f); v.addAll(bx, by, bz, f); v.addAll(cx, cy, cz, f); v.addAll(dx, dy, dz, f); viereck(n); }
    private Mesh form(com.badlogic.gdx.graphics.g3d.ModelInstance m) {
        Mesh g = formen.get(m.model); if (g != null || formen.containsKey(m.model)) return g; FloatArray a = v; ShortArray b = k; v = new FloatArray(); k = new ShortArray(); Color d = new Color();
        Fernfang.zerlege(m, new com.badlogic.gdx.math.Matrix4(), (x0, y0, z0, x1, y1, z1, c) -> quader(x0, z0, x1, z1, y0, y1, c, d.set(c).mul(.92f), true), null); if (v.size > 0) g = netz(v.items, v.size, k.items, k.size); formen.put(m.model, g); v = a; k = b; return g;
    }

    Fernsicht(CityMap m, CityRenderer r, ch.blockcity.GameWorld welt) {
        this.welt = welt;
        String ecke = "uniform mat4 u_p; uniform mat4 u_v; uniform vec3 u_auge; uniform vec3 u_ambient; uniform vec3 u_sonne; uniform vec3 u_strahl; uniform vec3 u_ort; uniform vec2 u_dreh; varying vec3 v_weg; varying float v_tief; varying vec3 v_licht;\nattribute vec3 a_position; attribute vec4 a_color;\n"
                + "void licht(vec3 n) { v_weg = vec3(a_position.x * u_dreh.x + a_position.z * u_dreh.y, a_position.y, a_position.z * u_dreh.x - a_position.x * u_dreh.y) + u_ort - u_auge; gl_Position = u_p * vec4((u_v * vec4(v_weg, 0.0)).xyz, 1.0); v_tief = gl_Position.w; v_licht = u_ambient * (0.93 + 0.15 * n.y + 0.06 * n.x) + u_sonne * max(-dot(n, u_strahl), 0.0); }\n";
        wand = new ShaderProgram(ecke + "varying vec4 v_farbe; varying vec3 v_n;\nvoid main() { float k = floor(a_color.a * 10.0 + 0.5), q = floor((k + 1.0) * 0.5); v_n = q > 4.5 ? vec3(0.0, 1.0, 0.0) : q > 3.5 ? vec3(1.0, 0.0, 0.0) : q > 2.5 ? vec3(-1.0, 0.0, 0.0) : q > 1.5 ? vec3(0.0, 0.0, 1.0) : vec3(0.0, 0.0, -1.0); v_farbe = vec4(a_color.rgb, k < 9.0 && mod(k, 2.0) < 0.5 ? 1.0 : 0.0); licht(v_n); }",
                KOPF + "varying vec4 v_farbe; varying vec3 v_n; uniform vec3 u_auge;\n" + FENSTER
                + "void main() { float w = length(v_weg); if (w < u_nah && v_tief < u_nah) discard; vec3 f = mix(v_farbe.rgb, vec3(0.84, 0.88, 0.95), u_schnee * step(0.5, v_n.y)) * v_licht; if (v_farbe.a > 0.5) f = fernfenster(f, v_weg + u_auge, v_n, w, u_nacht, u_himmel, 1.0); gl_FragColor = vec4(mix(u_himmel, f, exp(-w * u_dunst)), 1.0); }");
        boden = new ShaderProgram(ecke + "void main() { licht(normalize(a_color.rgb * 2.0 - 1.0)); }",
                KOPF + "uniform sampler2D u_karte; uniform vec3 u_auge;\nvoid main() { float w = length(v_weg); if (w < u_nah && v_tief < u_nah) discard; HIGH vec2 u = (v_weg.xz + u_auge.xz) / " + WELT + "; vec4 t = texture2D(u_karte, u); vec2 r = abs(u - 0.5); if (max(r.x, r.y) > 0.499) t = vec4(0.15, 0.42, 0.72, 0.0);\n"
                + "float weg = max(t.a * 2.0 - 1.0, 0.0); vec3 f = mix(t.rgb, vec3(0.84, 0.88, 0.95), u_schnee * (1.0 - weg)) * v_licht; HIGH vec2 z = (v_weg.xz + u_auge.xz) * 0.0625, q = fract(z) - 0.5; z -= q; f += vec3(1.0, 0.7, 0.36) * weg * u_nacht * (0.22 + step(0.6, fract(sin(dot(z, vec2(12.9898, 78.233))) * 4375.85)) * step(dot(q, q), 0.04) * (1.0 + w * 0.0012));\n"
                + "float h = abs(v_weg.y) / w, g = 0.07 + 0.78 * pow(1.0 - h, 3.4); vec3 s = mix(vec3(0.15, 0.42, 0.72) * v_licht, mix(u_himmel, u_himmel * vec3(0.46, 0.7, 0.98), min(h * 1.7, 1.0)), g); f = mix(s, f, smoothstep(0.12, 0.36, t.a)); gl_FragColor = vec4(mix(u_himmel, f, exp(-w * u_dunst)), 1.0); }");
        for (ShaderProgram s : new ShaderProgram[]{wand, boden}) { Nass.ablegen(s); if (!s.isCompiled()) Gdx.app.error("Fernsicht", s.getLog()); }
        for (int i = 0; i < folge.length; i++) folge[i] = i;
        Pixmap pix = new Pixmap(CityMap.SIZE, CityMap.SIZE, Pixmap.Format.RGBA8888); pix.setBlending(Pixmap.Blending.None);
        for (int z = 0; z < CityMap.SIZE; z++) for (int x = 0; x < CityMap.SIZE; x++) pix.drawPixel(x, z, r.fernfarbe(x, z));
        karte = Fernsicht.bild = new Texture(pix, true); karte.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear); pix.dispose();
        landBauen(m);
        for (int i = 0; i < punkte.length; i++) { punkte[i] = new FloatArray(); ecken[i] = new ShortArray(); }
        haeuser(m); schliessen();
    }

    // ---------------------------------------------------------------- Boden
    private void landBauen(CityMap m) {
        Gelaende g = m.gelaende; int n = CityMap.SIZE / SCHRITT, je = (n + TEILE - 1) / TEILE; Color c = new Color();
        for (int tz = 0; tz < TEILE; tz++) for (int tx = 0; tx < TEILE; tx++) {
            int x0 = tx * je, z0 = tz * je, x1 = Math.min(n, x0 + je), z1 = Math.min(n, z0 + je), b = x1 - x0 + 1, h = z1 - z0 + 1; if (b < 2 || h < 2) continue;
            float[] p = new float[b * h * 4]; short[] e = new short[(b - 1) * (h - 1) * 6]; int o = 0, q = 0; BoundingBox k = kasten[tz * TEILE + tx] = new BoundingBox().inf();
            for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) {
                float y = hoch(m, g, x, z), sx = (hoch(m, g, x - 1, z) - hoch(m, g, x + 1, z)) / (2 * SCHRITT * CELL), sz = (hoch(m, g, x, z - 1) - hoch(m, g, x, z + 1)) / (2 * SCHRITT * CELL), l = (float) Math.sqrt(sx * sx + sz * sz + 1);
                p[o++] = x * SCHRITT * CELL; p[o++] = y; p[o++] = z * SCHRITT * CELL; p[o++] = Color.toFloatBits(sx / l * .5f + .5f, 1 / l * .5f + .5f, sz / l * .5f + .5f, 1); k.ext(p[o - 4], y, p[o - 2]);
            }
            for (int z = 0; z + 1 < h; z++) for (int x = 0; x + 1 < b; x++) { int a = z * b + x; e[q++] = (short) a; e[q++] = (short) (a + b); e[q++] = (short) (a + 1); e[q++] = (short) (a + 1); e[q++] = (short) (a + b); e[q++] = (short) (a + b + 1); }
            land[tz * TEILE + tx] = netz(p, p.length, e, e.length);
        }
        // Offenes Meer rund um die Karte
        float u = Color.toFloatBits(.5f, 1, .5f, 1), a = -9000, b = WELT + 9000; float[] p = {a, 0, a, u, b, 0, a, u, b, 0, 0, u, a, 0, 0, u, a, 0, WELT, u, b, 0, WELT, u, b, 0, b, u, a, 0, b, u, a, 0, 0, u, 0, 0, 0, u, 0, 0, WELT, u, a, 0, WELT, u, WELT, 0, 0, u, b, 0, 0, u, b, 0, WELT, u, WELT, 0, WELT, u};
        short[] e = new short[24]; for (int i = 0; i < 4; i++) { int s = i * 4, j = i * 6; e[j] = (short) s; e[j + 1] = (short) (s + 1); e[j + 2] = (short) (s + 2); e[j + 3] = (short) (s + 2); e[j + 4] = (short) (s + 3); e[j + 5] = (short) s; }
        land[TEILE * TEILE] = netz(p, p.length, e, e.length);
    }
    /** Höhe am Gitterpunkt. Wald hebt den Boden an, so bekommt er aus der Ferne einen Rand. */
    private static float hoch(CityMap m, Gelaende g, int x, int z) {
        int cx = x * SCHRITT, cz = z * SCHRITT, n = 0; for (int j = -2; j < 2; j++) for (int i = -2; i < 2; i++) if (m.tile(cx + i, cz + j) == CityMap.TREE) n++;
        return (g == null ? 0 : g.ecke(cx, cz)) + (n > 4 ? Math.min(5, n * .5f) : 0);
    }
    private static Mesh netz(float[] p, int n, short[] e, int k) { Mesh m = new Mesh(true, n / 4, k, VertexAttribute.Position(), VertexAttribute.ColorPacked()); m.setVertices(p, 0, n); m.setIndices(e, 0, k); return m; }

    // ---------------------------------------------------------------- Häuser
    private void haeuser(CityMap m) {
        Color c = new Color(), d = new Color(); int n = 0;
        for (CityMap.Building b : m.buildings) {
            if (b.weg || b.height < 2.5f) continue; String name = b.name == null ? "" : b.name; if (name.equals("Rebberg") || name.equals("Camping")) continue;
            float x0 = b.x0 * CELL, x1 = b.x1 * CELL, z0 = b.z0 * CELL, z1 = b.z1 * CELL, u = m.gelaende == null ? 0 : Math.max(0, m.gelaende.mitte((b.x0 + b.x1) / 2, (b.z0 + b.z1) / 2)); teil((x0 + x1) / 2, (z0 + z1) / 2); n++;
            Bauplan.fernfarbe(b, c); boolean fels = name.equals("Rock"), glatt = fels || !name.isEmpty() && b.sign == 0 && (b.x0 >= 512 || b.z0 >= 512 || name.equals("Silo") || name.equals("Container") || name.equals("Fernsehturm"));
            if (fels) { fels(x0, z0, x1, z1, u, b.height, c); continue; }
            if (genau(m, b, name)) { zeichner.u = u; plan.koerper(b); plan.dach(b); continue; }
            if (m.schmal(b)) { float mx = (x0 + x1) / 2, mz = (z0 + z1) / 2; quader(mx - 1.6f, mz - 1.6f, mx + 1.6f, mz + 1.6f, u, u + b.height, c, c, true); if (name.equals("Fernsehturm")) quader(mx - 6.5f, mz - 6.5f, mx + 6.5f, mz + 6.5f, 99, 108, d.set(.7f, .2f, .18f, 1), d, true); continue; }
            float[][] st = ch.blockcity.innen.Stockwerke.stufen(b); boolean dach = Bauplan.ferndach(b, d) && b.height < 16;
            for (int i = 0; i < st.length; i++) { float e = st[i][0], q = 1 - .05f * i; Color f = new Color(c.r * q, c.g * q, c.b * q, 1); quader(x0 + e, z0 + e, x1 - e, z1 - e, u + st[i][1], u + st[i][2], f, dach ? d : new Color(f.r * .7f, f.g * .7f, f.b * .7f, 1), glatt); }
            if (dach) first(x0 - .6f, z0 - .6f, x1 + .6f, z1 + .6f, u + b.height, 3.8f, x1 - x0 >= z1 - z0, d);
        }
        int max = 0; for (FloatArray a : punkte) max = Math.max(max, a.size / 4); if (max > 65000) Gdx.app.error("Fernsicht", "zu viele Ecken " + max); if (ch.blockcity.debug.TestScenario.env() != null) System.out.println("[FERN] " + n + " Häuser, grösstes Stück " + max + " Ecken");
    }
    /** Türme, Kräne, Schiffe und Inselbauten übernehme ich Klotz für Klotz aus dem Bauplan. */
    private static boolean genau(CityMap m, CityMap.Building b, String name) { return switch (name) { case "Fernsehturm", "Crane", "Ship", "Silo", "Container", "Stadion" -> true; default -> insel.eigen(b); }; }
    private static final ch.blockcity.city.InselBauten insel = new ch.blockcity.city.InselBauten(null);
    private final Fernfang.Mitzeichner zeichner = new Fernfang.Mitzeichner() {
        private final Color d = new Color();
        @Override void kasten(float x0, float z0, float x1, float z1, float y0, float y1) { quader(x0, z0, x1, z1, y0, y1, farbe, d.set(farbe).mul(.88f), !fenster); }
        @Override void dach(float x0, float z0, float x1, float z1, float y, float h, boolean laengs) { first(x0, z0, x1, z1, y, h, laengs, farbe); }
        @Override void blatt(float ax, float ay, float bx, float by, float cx, float cy, float dx, float dy, float z) { rampe(ax, ay, z, bx, by, z, cx, cy, z, dx, dy, z, f(farbe, 2, true)); }
    };
    private final Bauplan plan = new Bauplan(zeichner);
    private static float f(Color c, int richtung, boolean glatt) { return Color.toFloatBits(Math.min(1, c.r), Math.min(1, c.g), Math.min(1, c.b), (richtung * 2 - (glatt ? 1 : 0)) / 10f + .01f); }
    private void quader(float x0, float z0, float x1, float z1, float y0, float y1, Color c, Color dach, boolean glatt) {
        flaeche(x1, z1, x1, z0, y0, y1, f(c, 4, glatt)); flaeche(x0, z0, x0, z1, y0, y1, f(c, 3, glatt)); flaeche(x0, z1, x1, z1, y0, y1, f(c, 2, glatt)); flaeche(x1, z0, x0, z0, y0, y1, f(c, 1, glatt));
        short n = (short) (v.size / 4); float f = f(dach, 5, false); v.addAll(x0, y1, z1, f); v.addAll(x1, y1, z1, f); v.addAll(x1, y1, z0, f); v.addAll(x0, y1, z0, f); viereck(n);
    }
    private void flaeche(float ax, float az, float bx, float bz, float y0, float y1, float f) { short n = (short) (v.size / 4); v.addAll(ax, y0, az, f); v.addAll(bx, y0, bz, f); v.addAll(bx, y1, bz, f); v.addAll(ax, y1, az, f); viereck(n); }
    private void viereck(int n) { eck(n, 0, 1, 2); eck(n, 2, 3, 0); }
    /** Satteldach aus zwei Flächen und zwei Giebeln. */
    private void first(float x0, float z0, float x1, float z1, float y, float h, boolean laengs, Color c) {
        float mx = (x0 + x1) / 2, mz = (z0 + z1) / 2, o = y + h, a = f(c, 5, false), s = f(c, laengs ? 4 : 2, true), t = f(c, laengs ? 3 : 1, true); int n = v.size / 4;
        if (laengs) { v.addAll(x0, y, z1, a); v.addAll(x1, y, z1, a); v.addAll(x1, o, mz, a); v.addAll(x0, o, mz, a); v.addAll(x1, y, z0, a); v.addAll(x0, y, z0, a); v.addAll(x0, o, mz, a); v.addAll(x1, o, mz, a); v.addAll(x1, y, z1, s); v.addAll(x1, y, z0, s); v.addAll(x1, o, mz, s); v.addAll(x0, y, z0, t); v.addAll(x0, y, z1, t); v.addAll(x0, o, mz, t); }
        else { v.addAll(x1, y, z1, a); v.addAll(x1, y, z0, a); v.addAll(mx, o, z0, a); v.addAll(mx, o, z1, a); v.addAll(x0, y, z0, a); v.addAll(x0, y, z1, a); v.addAll(mx, o, z1, a); v.addAll(mx, o, z0, a); v.addAll(x0, y, z1, s); v.addAll(x1, y, z1, s); v.addAll(mx, o, z1, s); v.addAll(x1, y, z0, t); v.addAll(x0, y, z0, t); v.addAll(mx, o, z0, t); }
        viereck(n); viereck(n + 4); eck(n, 8, 9, 10); eck(n, 11, 12, 13);
    }
    /** Felsen: nach oben schmaler, hohe mit Schnee. */
    private void fels(float x0, float z0, float x1, float z1, float u, float h, Color c) {
        float mx = (x0 + x1) / 2, mz = (z0 + z1) / 2; Color s = h > 54 ? new Color(.91f, .94f, .98f, 1) : c; float[] r = {.5f, .36f, .07f}, y = {0, h * .55f, h};
        for (int i = 0; i < 2; i++) { Color q = i == 1 ? s : c; float a = (x1 - x0) * r[i], b = (z1 - z0) * r[i], e = (x1 - x0) * r[i + 1], g = (z1 - z0) * r[i + 1], p = u + y[i], o = u + y[i + 1]; float[][] w = {{mx + a, mz + b, mx + a, mz - b, mx + e, mz - g, mx + e, mz + g, 4}, {mx - a, mz - b, mx - a, mz + b, mx - e, mz + g, mx - e, mz - g, 3}, {mx - a, mz + b, mx + a, mz + b, mx + e, mz + g, mx - e, mz + g, 2}, {mx + a, mz - b, mx - a, mz - b, mx - e, mz - g, mx + e, mz - g, 1}};
            for (float[] f : w) { short n = (short) (v.size / 4); float t = f(q, i == 1 ? 5 : (int) f[8], i == 0); v.addAll(f[0], p, f[1], t); v.addAll(f[2], p, f[3], t); v.addAll(f[4], o, f[5], t); v.addAll(f[6], o, f[7], t); viereck(n); } }
    }
    private void eck(int n, int a, int b, int c) { k.add(n + a); k.add(n + b); k.add(n + c); }
    private void teil(float x, float z) {
        int i = Math.max(0, Math.min(TEILE - 1, (int) (z / TEIL))) * TEILE + Math.max(0, Math.min(TEILE - 1, (int) (x / TEIL)));
        v = punkte[i]; k = ecken[i];
    }
    private void schliessen() {
        for (int i = 0; i < haus.length; i++) {
            v = punkte[i]; k = ecken[i]; punkte[i] = null; ecken[i] = null;
            if (v.size == 0) continue;
            haus[i] = netz(v.items, v.size, k.items, k.size); if (kasten[i] == null) kasten[i] = new BoundingBox().inf();
            for (int j = 0; j < v.size; j += 4) kasten[i].ext(v.items[j], v.items[j + 1], v.items[j + 2]);
        }
        v = null; k = null;
    }

    // ---------------------------------------------------------------- Bild
    void zeichnen(PerspectiveCamera c, Color himmel, Color ambient, Color sonne, Vector3 strahl, float sicht) {
        sammeln(); rand = 0; if (dunst <= 0 || sicht * dunst > 4 || !wand.isCompiled() || !boden.isCompiled()) return;
        cam.position.set(c.position); cam.direction.set(c.direction); cam.up.set(c.up);
        cam.fieldOfView = c.fieldOfView; cam.viewportWidth = c.viewportWidth; cam.viewportHeight = c.viewportHeight;
        cam.near = 40; cam.far = Math.min(9000, 5 / dunst + 600);
        cam.update();
        float nah = rand = sicht - 14; int n = 0; Vector3 p = c.position;
        for (int i = 0; i < kasten.length; i++) {
            BoundingBox b = kasten[i]; if (b == null || !cam.frustum.boundsInFrustum(b)) continue;
            float dx = Math.max(p.x - b.min.x, b.max.x - p.x), dy = Math.max(p.y - b.min.y, b.max.y - p.y), dz = Math.max(p.z - b.min.z, b.max.z - p.z);
            if (dx * dx + dy * dy + dz * dz < nah * nah) continue; // liegt ganz in der normalen Sichtweite
            float ex = Math.max(0, Math.max(b.min.x - p.x, p.x - b.max.x)), ez = Math.max(0, Math.max(b.min.z - p.z, p.z - b.max.z)); weit[i] = ex * ex + ez * ez; if (weit[i] > cam.far * cam.far) continue; folge[n++] = i;
        }
        java.util.Arrays.sort(folge, 0, n, (a, b) -> Float.compare(weit[a], weit[b])); // das Nächste zuerst, dann muss ich weniger übermalen
        GL20 gl = Gdx.gl; gl.glEnable(GL20.GL_DEPTH_TEST); gl.glDepthFunc(GL20.GL_LEQUAL); gl.glDepthMask(true); gl.glDisable(GL20.GL_CULL_FACE); gl.glDisable(GL20.GL_BLEND);
        setzen(wand, c, himmel, ambient, sonne, strahl, nah); for (int i = 0; i < n; i++) { if (haus[folge[i]] != null) haus[folge[i]].render(wand, GL20.GL_TRIANGLES); if (dazu[folge[i]] != null) dazu[folge[i]].render(wand, GL20.GL_TRIANGLES); }
        if (fertig) { Fahrt f = (form, x, y, z, yaw) -> { float e = p.dst2(x, y, z); if (e < nah * nah * .8f || e > 2600 * 2600 || !cam.frustum.sphereInFrustum(x, y, z, 70)) return; Mesh g = form(form); if (g == null) return; wand.setUniformf("u_ort", x, y, z); wand.setUniformf("u_dreh", com.badlogic.gdx.math.MathUtils.cos(yaw), com.badlogic.gdx.math.MathUtils.sin(yaw)); g.render(wand, GL20.GL_TRIANGLES); }; ch.blockcity.verkehr.Schiffe.get(welt).fernFahrt(f); ch.blockcity.verkehr.Bahn.get(welt).fernFahrt(f); }
        setzen(boden, c, himmel, ambient, sonne, strahl, nah); karte.bind(0); boden.setUniformi("u_karte", 0); for (int i = 0; i < n; i++) if (land[folge[i]] != null) land[folge[i]].render(boden, GL20.GL_TRIANGLES);
        land[TEILE * TEILE].render(boden, GL20.GL_TRIANGLES);
        gl.glClear(GL20.GL_DEPTH_BUFFER_BIT);
    }
    private void setzen(ShaderProgram s, PerspectiveCamera c, Color himmel, Color ambient, Color sonne, Vector3 strahl, float nah) {
        s.bind(); s.setUniformMatrix("u_p", cam.projection); s.setUniformMatrix("u_v", cam.view); s.setUniformf("u_auge", c.position); s.setUniformf("u_ort", 0, 0, 0); s.setUniformf("u_dreh", 1, 0); s.setUniformf("u_himmel", himmel.r, himmel.g, himmel.b);
        s.setUniformf("u_ambient", ambient.r, ambient.g, ambient.b); s.setUniformf("u_sonne", sonne.r, sonne.g, sonne.b); s.setUniformf("u_strahl", strahl);
        s.setUniformf("u_dunst", dunst); s.setUniformf("u_nah", nah); s.setUniformf("u_nacht", nacht); s.setUniformf("u_schnee", ch.blockcity.world.Winter.an() ? .9f : 0);
    }

    void dispose() { for (Mesh n : dazu) if (n != null) n.dispose(); for (Mesh n : formen.values()) if (n != null) n.dispose(); for (Mesh n : haus) if (n != null) n.dispose(); for (Mesh n : land) if (n != null) n.dispose(); wand.dispose(); boden.dispose(); if (bild == karte) bild = null; karte.dispose(); }
}
