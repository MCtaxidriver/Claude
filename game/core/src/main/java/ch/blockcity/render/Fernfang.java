package ch.blockcity.render;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.city.Stift;
import ch.blockcity.systems.GameSystem;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.RenderableProvider;
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.graphics.g3d.model.NodePart;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectSet;
import java.util.ArrayDeque;

/**
 * Macht aus allem Grossen, das nicht zum Stadtplan gehört, leichte Kästen für die Fernsicht: Flugzeugträger, Höfe, Villen, Raketenplatz und so weiter.
 * Ich lasse jedes System einmal in einen Zeichner zeichnen, der nur mitschreibt, und zerlege die Modelle dann in ein grobes Raster. Pro Bild ein
 * kleiner Schritt, damit nichts ruckelt.
 */
final class Fernfang {
    /** Nimmt fertige Kästen entgegen. */
    interface Ziel { void kasten(float x0, float y0, float z0, float x1, float y1, float z1, Color c); }

    private final GameWorld w; private final Ziel ziel; private final ArrayDeque<Runnable> schritte = new ArrayDeque<>();
    private final ObjectSet<String> schon = new ObjectSet<>(); private int gefangen, kaesten; private float ms, laengste; private int pause;

    /** Zeichner, der nichts zeichnet. */
    private final class Mitschreiber extends ModelBatch {
        @Override public void render(RenderableProvider p, Environment e) { nimm(p); }
        @Override public void render(RenderableProvider p) { nimm(p); }
        @Override public void flush() { }
    }
    private static final class Alles extends PerspectiveCamera {
        Alles() { viewportWidth = viewportHeight = 1; for (var e : frustum.planes) { e.normal.setZero(); e.d = 1; } }
        @Override public void update() { } @Override public void update(boolean f) { }
    }
    private final RenderContext ctx = new RenderContext(); private final ModelBatch batch;

    Fernfang(GameWorld w, Ziel ziel) {
        this.w = w; this.ziel = ziel; batch = new Mitschreiber(); ctx.cam = new Alles(); ctx.batch = batch; ctx.env = ctx.envInnen = new Environment(); ctx.viewDistance = 40000; float m = CityMap.WORLD_SIZE / 2f;
        // Diese zeichnen alles, sobald die Sichtweite reicht
        for (Class<? extends GameSystem> c : new Class[]{ch.blockcity.world.Landmarks.class, ch.blockcity.verkehr.Traeger.class, ch.blockcity.betrieb.Bauernhof.class, ch.blockcity.fussball.Stadion.class, ch.blockcity.firma.Campus.class, ch.blockcity.knast.Gefaengnis.class, ch.blockcity.world.Skybar.class, ch.blockcity.world.Adressen.class, ch.blockcity.betrieb.Restaurant.class, ch.blockcity.aircraft.Ausstellung.class})
            schritte.add(() -> fange(c, m, m));
        schritte.add(() -> { var h = ch.blockcity.home.HomeSystem.get(w); if (h != null) h.fern(this::nimm); });
        schritte.add(() -> { var s = ch.blockcity.verkehr.Schiffe.get(w); if (s != null) s.fern(this::nimm); });
        // Und diese haben eine eigene, feste Grenze: Ich gehe die Karte ab
        for (Class<? extends GameSystem> c : new Class[]{ch.blockcity.verkehr.Hafenkran.class, ch.blockcity.world.Heimat.class, ch.blockcity.spass.Abriss.class, ch.blockcity.weltraum.Weltraum.class})
            schritte.add(() -> { float g = c == ch.blockcity.weltraum.Weltraum.class ? 1200 : 420; ctx.viewDistance = 330; for (float z = g / 2; z < CityMap.WORLD_SIZE; z += g) for (float x = g / 2; x < CityMap.WORLD_SIZE; x += g) fange(c, x, z); ctx.viewDistance = 40000; });
    }
    private void fange(Class<? extends GameSystem> c, float x, float z) {
        GameSystem s = w.system(c); if (s == null) return; ctx.cam.position.set(x, 60, z);
        try { s.render3d(w, ctx); } catch (RuntimeException e) { Gdx.app.error("Fernfang", c.getSimpleName() + " " + e); }
    }
    private void nimm(RenderableProvider p) {
        if (!(p instanceof ModelInstance m)) return; float[] t = m.transform.val; if (Math.abs(t[13]) > 600) return; String k = System.identityHashCode(m.model) + "/" + Math.round(t[12] / 3) + "/" + Math.round(t[14] / 3); if (!schon.add(k)) return;
        ModelInstance i = m; Matrix4 lage = new Matrix4(m.transform); gefangen++; schritte.addLast(() -> kaesten += zerlege(i, lage, ziel, w.city));
    }
    /** Ein Schritt weiter. Liefert true, wenn alles da ist. */
    boolean weiter() {
        if (schritte.isEmpty()) { batch.dispose(); if (ch.blockcity.debug.TestScenario.env() != null) System.out.printf("[FERN] %d Bauten gefangen, %d Kästen, %.0f ms, längster Schritt %.0f ms%n", gefangen, kaesten, ms, laengste); return true; }
        if (++pause % 2 == 0) return false; long t0 = System.nanoTime(); do { schritte.poll().run(); } while (!schritte.isEmpty() && System.nanoTime() - t0 < 4_000_000L); float d = (System.nanoTime() - t0) / 1e6f; ms += d; laengste = Math.max(laengste, d); return false;
    }

    // ---------------------------------------------------------------- Modell in Kästen zerlegen
    private static float[] ecken = new float[0]; private static short[] zeiger = new short[0]; private static Mesh letztes;
    private static final Vector3 a = new Vector3(), b = new Vector3(), c = new Vector3(), n = new Vector3();
    /** Dreiecke eines Modells: neun Zahlen Ort, drei Farbe. */
    private static com.badlogic.gdx.utils.FloatArray dreiecke(ModelInstance m, Matrix4 lage) {
        com.badlogic.gdx.utils.FloatArray d = new com.badlogic.gdx.utils.FloatArray(); m.calculateTransforms(); for (Node k : m.nodes) knoten(k, lage, d); letztes = null; return d;
    }
    private static void knoten(Node k, Matrix4 lage, com.badlogic.gdx.utils.FloatArray d) {
        Matrix4 m = new Matrix4(lage).mul(k.globalTransform); if (Math.abs(m.det3x3()) < 1e-4f) return;
        for (NodePart p : k.parts) {
            if (!p.enabled || p.meshPart.primitiveType != GL20.GL_TRIANGLES) continue; Material q = p.material; BlendingAttribute bl = (BlendingAttribute) q.get(BlendingAttribute.Type); if (bl != null && bl.opacity < .6f) continue; if (q.id != null && q.id.startsWith("stadtlampe")) continue;
            ColorAttribute dc = (ColorAttribute) q.get(ColorAttribute.Diffuse); float r = dc == null ? 1 : dc.color.r, g = dc == null ? 1 : dc.color.g, bb = dc == null ? 1 : dc.color.b; if (q.id != null && (q.id.startsWith("stadtfenster") || q.id.startsWith("stadtglas"))) { r = .4f; g = .46f; bb = .56f; }
            Mesh me = p.meshPart.mesh; int gr = me.getVertexSize() / 4; VertexAttribute po = me.getVertexAttribute(VertexAttributes.Usage.Position), co = me.getVertexAttribute(VertexAttributes.Usage.ColorPacked), cu = me.getVertexAttribute(VertexAttributes.Usage.ColorUnpacked); if (po == null) continue;
            if (letztes != me) { if (ecken.length < me.getNumVertices() * gr) ecken = new float[me.getNumVertices() * gr]; me.getVertices(ecken); if (zeiger.length < me.getNumIndices()) zeiger = new short[me.getNumIndices()]; if (me.getNumIndices() > 0) me.getIndices(zeiger); letztes = me; }
            int o = po.offset / 4, oc = co != null ? co.offset / 4 : cu != null ? cu.offset / 4 : -1; boolean ix = me.getNumIndices() > 0; Vector3[] v = {a, b, c};
            for (int i = p.meshPart.offset; i + 2 < p.meshPart.offset + p.meshPart.size; i += 3) {
                float fr = 0, fg = 0, fb = 0; for (int e = 0; e < 3; e++) { int s = (ix ? zeiger[i + e] & 0xffff : i + e) * gr; v[e].set(ecken[s + o], ecken[s + o + 1], ecken[s + o + 2]).mul(m); if (oc < 0) { fr += 1; fg += 1; fb += 1; } else if (co != null) { int f = Float.floatToRawIntBits(ecken[s + oc]); fr += (f & 255) / 255f; fg += (f >> 8 & 255) / 255f; fb += (f >> 16 & 255) / 255f; } else { fr += ecken[s + oc]; fg += ecken[s + oc + 1]; fb += ecken[s + oc + 2]; } }
                d.addAll(a.x, a.y, a.z); d.addAll(b.x, b.y, b.z); d.addAll(c.x, c.y, c.z); d.addAll(fr / 3 * r, fg / 3 * g, fb / 3 * bb);
            }
        }
        for (Node q : k.getChildren()) knoten(q, lage, d);
    }

    /** Raster über das Modell legen und gleichfarbige Zellen zu Kästen verschmelzen. Liefert die Anzahl Kästen. */
    static int zerlege(ModelInstance m, Matrix4 lage, Ziel ziel, CityMap stadt) {
        var d = dreiecke(m, lage); if (d.size == 0) return 0; float[] t = d.items; float ax = 1e9f, ay = 1e9f, az = 1e9f, bx = -1e9f, by = -1e9f, bz = -1e9f;
        for (int i = 0; i < d.size; i += 12) for (int e = 0; e < 9; e += 3) { ax = Math.min(ax, t[i + e]); bx = Math.max(bx, t[i + e]); ay = Math.min(ay, t[i + e + 1]); by = Math.max(by, t[i + e + 1]); az = Math.min(az, t[i + e + 2]); bz = Math.max(bz, t[i + e + 2]); }
        float lx = bx - ax, ly = by - ay, lz = bz - az, gross = Math.max(lx, lz); if (Math.max(gross, ly) < 5 || gross < 1.2f) return 0; float g = MathUtils.clamp(Math.max(gross / 26, ly / 34), 1.6f, 9), gy = MathUtils.clamp(ly / 14, 1.2f, 7);
        int nx = Math.max(1, MathUtils.ceil(lx / g)), ny = Math.max(1, MathUtils.ceil(ly / gy)), nz = Math.max(1, MathUtils.ceil(lz / g)), N = 10; float[] z = new float[nx * ny * nz * N]; for (int i = 0; i < z.length; i += N) { z[i] = z[i + 1] = z[i + 2] = 1e9f; z[i + 3] = z[i + 4] = z[i + 5] = -1e9f; }
        for (int i = 0; i < d.size; i += 12) {
            a.set(t[i], t[i + 1], t[i + 2]); b.set(t[i + 3], t[i + 4], t[i + 5]); c.set(t[i + 6], t[i + 7], t[i + 8]); float k = (float) Math.sqrt(Math.max(a.dst2(b), Math.max(b.dst2(c), a.dst2(c)))); int s = MathUtils.clamp(MathUtils.ceil(k / Math.min(g, gy) * 1.6f), 1, 90); n.set(b).sub(a).crs(c.x - a.x, c.y - a.y, c.z - a.z); float fl = n.len() / (s * s) + 1e-5f;
            for (int p = 0; p <= s; p++) for (int q = 0; q <= s - p; q++) { float u = p / (float) s, v = q / (float) s, o = 1 - u - v, x = a.x * o + b.x * u + c.x * v, y = a.y * o + b.y * u + c.y * v, h = a.z * o + b.z * u + c.z * v; int j = (Math.min(ny - 1, (int) ((y - ay) / gy)) * nz + Math.min(nz - 1, (int) ((h - az) / g))) * nx + Math.min(nx - 1, (int) ((x - ax) / g)); j *= N; z[j] = Math.min(z[j], x); z[j + 1] = Math.min(z[j + 1], y); z[j + 2] = Math.min(z[j + 2], h); z[j + 3] = Math.max(z[j + 3], x); z[j + 4] = Math.max(z[j + 4], y); z[j + 5] = Math.max(z[j + 5], h); z[j + 6] += t[i + 9] * fl; z[j + 7] += t[i + 10] * fl; z[j + 8] += t[i + 11] * fl; z[j + 9] += fl; }
        }
        // 0 leer, 1 belegt, 2 innen, 3 verbraucht
        byte[] w = new byte[nx * ny * nz]; for (int i = 0; i < w.length; i++) if (z[i * N + 9] > 0) { w[i] = 1; for (int e = 6; e < 9; e++) z[i * N + e] /= z[i * N + 9]; }
        for (int y = 0; y < ny; y++) for (int h = 0; h < nz; h++) { int l = -1, r = -1; for (int x = 0; x < nx; x++) if (w[(y * nz + h) * nx + x] == 1) { if (l < 0) l = x; r = x; } for (int x = l + 1; x < r && l >= 0; x++) { int j = (y * nz + h) * nx + x; if (w[j] != 0) continue; boolean v = false, u = false, o = false; for (int e = 0; e < h; e++) v |= w[(y * nz + e) * nx + x] == 1; for (int e = h + 1; e < nz; e++) u |= w[(y * nz + e) * nx + x] == 1; for (int e = y + 1; e < ny; e++) o |= w[(e * nz + h) * nx + x] == 1; if (v && u && o) w[j] = 2; } }
        int zahl = 0; Color f = new Color();
        for (int y = 0; y < ny; y++) for (int h = 0; h < nz; h++) for (int x = 0; x < nx; x++) {
            int j = (y * nz + h) * nx + x; if (w[j] != 1) continue; float r = z[j * N + 6], gg = z[j * N + 7], bb = z[j * N + 8]; int ex = x, eh = h, ey = y;
            while (ex + 1 < nx && passt(w, z, (y * nz + h) * nx + ex + 1, r, gg, bb)) ex++;
            weiterH: while (eh + 1 < nz) { for (int i = x; i <= ex; i++) if (!passt(w, z, (y * nz + eh + 1) * nx + i, r, gg, bb)) break weiterH; eh++; }
            weiterY: while (ey + 1 < ny) { for (int e = h; e <= eh; e++) for (int i = x; i <= ex; i++) if (!passt(w, z, ((ey + 1) * nz + e) * nx + i, r, gg, bb)) break weiterY; ey++; }
            float x0 = 1e9f, y0 = 1e9f, z0 = 1e9f, x1 = -1e9f, y1 = -1e9f, z1 = -1e9f, sr = 0, sg = 0, sb = 0, sn = 0;
            for (int q = y; q <= ey; q++) for (int e = h; e <= eh; e++) for (int i = x; i <= ex; i++) { int k = (q * nz + e) * nx + i; if (w[k] == 1) { int o = k * N; x0 = Math.min(x0, z[o]); y0 = Math.min(y0, z[o + 1]); z0 = Math.min(z0, z[o + 2]); x1 = Math.max(x1, z[o + 3]); y1 = Math.max(y1, z[o + 4]); z1 = Math.max(z1, z[o + 5]); float g0 = z[o + 9]; sr += z[o + 6] * g0; sg += z[o + 7] * g0; sb += z[o + 8] * g0; sn += g0; } w[k] = 3; }
            float bw = x1 - x0, bh = y1 - y0, bt = z1 - z0; if (Math.max(bw, Math.max(bh, bt)) < 1.1f || Math.min(Math.max(bw, bh), Math.max(bt, bh)) < .3f) continue; if (stadt != null && bh < .7f && y1 < Math.max(0, stadt.boden((x0 + x1) / 2, (z0 + z1) / 2)) + 1.2f) continue; // flach am Boden: malt schon die Karte
            float mi = .12f; ziel.kasten(Math.min(x0, x1 - mi), Math.min(y0, y1 - mi), Math.min(z0, z1 - mi), x1, y1, z1, f.set(sr / sn, sg / sn, sb / sn, 1)); zahl++;
        }
        return zahl;
    }
    private static boolean passt(byte[] w, float[] z, int j, float r, float g, float b) { if (w[j] == 2) return true; if (w[j] != 1) return false; int o = j * 10; return Math.abs(z[o + 6] - r) + Math.abs(z[o + 7] - g) + Math.abs(z[o + 8] - b) < .3f; }

    // ---------------------------------------------------------------- Bauten aus dem Stadtplan
    /** Schreibt mit, was der Bauplan zeichnet, und lässt Kleinkram weg. */
    abstract static class Mitzeichner implements Stift {
        final Color farbe = new Color(1, 1, 1, 1); boolean fenster; float u;
        abstract void kasten(float x0, float z0, float x1, float z1, float y0, float y1); abstract void dach(float x0, float z0, float x1, float z1, float y, float h, boolean laengs); abstract void blatt(float ax, float ay, float bx, float by, float cx, float cy, float dx, float dy, float z);
        @Override public void farbe(float r, float g, float b) { farbe.set(r, g, b, 1); fenster = false; }
        @Override public void hauswand(float r, float g, float b) { farbe.set(r, g, b, 1); fenster = true; }
        @Override public void box(float x, float y, float z, float w, float h, float d) { float l = Math.max(w, Math.max(h, d)); if (l < 1.8f || w * h * d < 1.2f && l < 6 || y + h / 2 < .5f) return; kasten(x - w / 2, z - d / 2, x + w / 2, z + d / 2, u + y - h / 2, u + y + h / 2); }
        @Override public void roh(float x, float y, float z, float w, float h, float d) { box(x, y, z, w, h, d); } @Override public void huelle(float x, float y, float z, float w, float h, float d) { box(x, y, z, w, h, d); }
        @Override public void giebel(float x, float y, float z, float w, float h, float d, boolean laengs) { dach(x - w / 2, z - d / 2, x + w / 2, z + d / 2, u + y, h, laengs); }
        @Override public void stumpf(float x, float z, float a, float b, float y, float nx, float nz, float na, float nb, float ny) { float k = (a + na) / 2, l = (b + nb) / 2, mx = (x + nx) / 2, mz = (z + nz) / 2; if (ny - y > .8f) kasten(mx - k, mz - l, mx + k, mz + l, u + y, u + ny); }
        @Override public void flat(float x0, float z0, float x1, float z1, float y) { }
        @Override public void rotor(float x, float y, float z, float dx, float dy) { farbe(.95f, .95f, .93f); blatt(x - dy, y + dx, x + dy, y - dx, x + 14 * dx + dy * .5f, y + 14 * dy - dx * .5f, x + 14 * dx - dy * .5f, y + 14 * dy + dx * .5f, z); }
    }
}
