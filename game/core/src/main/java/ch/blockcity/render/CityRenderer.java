package ch.blockcity.render;

import ch.blockcity.city.CityMap;
import ch.blockcity.city.Mobiliar;
import ch.blockcity.city.RoadNetwork;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.graphics.g3d.model.NodePart;
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.math.collision.BoundingBox;
import com.badlogic.gdx.utils.Disposable;

import static ch.blockcity.city.CityMap.*;

/**
 * Zeichnet die Stadt in Chunks (CHUNK x CHUNK Zellen). Pro Chunk zwei Modelle:
 * "base" (Boden, Gebaeude-Koerper, Baeume) fuer alle Distanzen und "detail" (Strassenmobiliar, Fenster, Lampen,
 * Dachdetails) nur in der Naehe (LOD). Fenster und Lampen nutzen je EIN gemeinsames Material (Tag/Nacht).
 */
public class CityRenderer implements Disposable {
    public static final int CHUNK = 16;
    public static final int CHUNKS = SIZE / CHUNK;
    private static final int BL = 9, BO = 6; // wie CityGenerator.BLOCK / BORDER

    private final CityMap city;
    private final Model[] models = new Model[CHUNKS * CHUNKS];
    private final Model[] detailModels = new Model[CHUNKS * CHUNKS];
    private final ModelInstance[] instances = new ModelInstance[CHUNKS * CHUNKS];
    private final ModelInstance[] details = new ModelInstance[CHUNKS * CHUNKS];
    private final BoundingBox[] bounds = new BoundingBox[CHUNKS * CHUNKS];
    /** Entfernte Baeume: sehr einfache Boxen, statt der vollen Baeume des Detail-Modells. */
    private final Model[] farModels = new Model[CHUNKS * CHUNKS];
    private final ModelInstance[] fars = new ModelInstance[CHUNKS * CHUNKS];
    private final int[] baseVerts = new int[CHUNKS * CHUNKS], detailVerts = new int[CHUNKS * CHUNKS];
    @SuppressWarnings("unchecked")
    private final java.util.ArrayList<CityMap.Building>[] chunkBd = new java.util.ArrayList[CHUNKS * CHUNKS];
    private int evictCursor;
    /** Profiler-Statistik: aktuell gebaute Chunks, Vertices, laengste Build-Zeit (ms). */
    public static int statLive, statVerts;
    public static float statMaxBuildMs;
    private final ModelBuilder mb = new ModelBuilder();
    private final Color c = new Color();
    private final Vector3 center = new Vector3();
    private final Material material = new Material("base", ColorAttribute.createDiffuse(Color.WHITE));
    private final Material propMat = new Material("props", ColorAttribute.createDiffuse(Color.WHITE));
    /** Gemeinsame Materialien: Farben werden zur Laufzeit gesetzt (siehe setNight). */
    public final Material windowMat = new Material("win", ColorAttribute.createDiffuse(0.2f, 0.26f, 0.4f, 1f),
            ColorAttribute.createEmissive(0, 0, 0, 1));
    public final Material lampMat = new Material("lamp", ColorAttribute.createDiffuse(0.4f, 0.4f, 0.4f, 1f),
            ColorAttribute.createEmissive(0, 0, 0, 1));
    private final Color dayWin = new Color(0.27f, 0.37f, 0.54f, 1), nightWin = new Color(1f, 0.82f, 0.45f, 1);
    public float lodDistance = 190f;
    public long lastBuildNanos, maxBuildNanos;
    private MeshPartBuilder p;
    private final InselBauten inseln = new InselBauten(this);
    private final int[] segBuf = new int[2048];
    private Model seaModel;
    private ModelInstance seaInst;

    public CityRenderer(CityMap city) {
        this.city = city;
        float pad = 34f;
        for (int cz = 0; cz < CHUNKS; cz++)
            for (int cx = 0; cx < CHUNKS; cx++) {
                float maxH = 1;
                for (int z = cz * CHUNK; z < (cz + 1) * CHUNK; z++)
                    for (int x = cx * CHUNK; x < (cx + 1) * CHUNK; x++) maxH = Math.max(maxH, Math.max(city.heightAt(x, z), city.gelaende == null ? 0 : city.gelaende.ecke(x, z)));
                bounds[cz * CHUNKS + cx] = new BoundingBox(
                        new Vector3(cx * CHUNK * CELL - pad, -1, cz * CHUNK * CELL - pad),
                        new Vector3((cx + 1) * CHUNK * CELL + pad, maxH + 14, (cz + 1) * CHUNK * CELL + pad));
            }
        for (CityMap.Building bd : city.buildings) {
            if (bd.weg) continue;
            int ci = (bd.z0 / CHUNK) * CHUNKS + bd.x0 / CHUNK;
            if (chunkBd[ci] == null) chunkBd[ci] = new java.util.ArrayList<>();
            chunkBd[ci].add(bd);
        }
        for (CityMap.Building bd : city.buildings)
            if ("Fernsehturm".equals(bd.name)) bounds[(bd.z0 / CHUNK) * CHUNKS + bd.x0 / CHUNK].max.y = 165;
        for (CityMap.Building bd : city.buildings)
            if (bd.height + 14 > bounds[(bd.z0 / CHUNK) * CHUNKS + bd.x0 / CHUNK].max.y)
                bounds[(bd.z0 / CHUNK) * CHUNKS + bd.x0 / CHUNK].max.y = bd.height + 14;
        // grosse Meeresflaeche bis zum Horizont
        mb.begin();
        MeshPartBuilder sp = mb.part("sea", GL20.GL_TRIANGLES, Usage.Position | Usage.Normal | Usage.ColorPacked, material);
        sp.setColor(0.15f, 0.42f, 0.72f, 1);
        // Der Nebel wird pro Ecke gerechnet. Darum reise ich mit einem Gitter um die Kamera statt mit einer einzigen Riesenfläche.
        float[] g = {-6000, -1400, -750, -520, -400, -300, -200, -100, 0, 100, 200, 300, 400, 520, 750, 1400, 6000};
        for (int j = 0; j + 1 < g.length; j++) for (int i = 0; i + 1 < g.length; i++)
            sp.rect(g[i], -1.1f, g[j + 1], g[i + 1], -1.1f, g[j + 1], g[i + 1], -1.1f, g[j], g[i], -1.1f, g[j], 0, 1, 0);
        seaModel = mb.end();
        seaInst = new ModelInstance(seaModel);
    }

    /** nightFactor 0 = Tag, 1 = Nacht: Fenster- und Lampenfarben. */
    public void setNight(float n) {
        ColorAttribute d = (ColorAttribute) windowMat.get(ColorAttribute.Diffuse);
        ColorAttribute e = (ColorAttribute) windowMat.get(ColorAttribute.Emissive);
        d.color.set(dayWin).lerp(nightWin, n);
        e.color.set(nightWin.r * 0.8f * n, nightWin.g * 0.75f * n, nightWin.b * 0.6f * n, 1);
        ColorAttribute ld = (ColorAttribute) lampMat.get(ColorAttribute.Diffuse);
        ColorAttribute le = (ColorAttribute) lampMat.get(ColorAttribute.Emissive);
        float g = 0.35f + 0.65f * n;
        ld.color.set(g, g, g, 1);
        le.color.set(1f * n, 0.9f * n, 0.6f * n, 1);
    }

    /** Baut alle Chunks im Voraus (Ladebildschirm). */
    public void buildAll() {
        for (int i = 0; i < models.length; i++) if (models[i] == null) build(i % CHUNKS, i / CHUNKS);
    }

    private int frameNo;
    private final int[] candKey = new int[4];
    private final float[] candD = new float[4];
    private int candN;

    private void cand(int key, float d) {
        int k;
        if (candN < candKey.length) k = candN++;
        else { if (candD[candKey.length - 1] <= d) return; k = candKey.length - 1; }
        // sortiert einfuegen (kleinste Distanz zuerst)
        while (k > 0 && candD[k - 1] > d) { candD[k] = candD[k - 1]; candKey[k] = candKey[k - 1]; k--; }
        candD[k] = d; candKey[k] = key;
    }

    public void render(RenderContext ctx) {
        frameNo++;
        candN = 0;
        seaInst.transform.setToTranslation(ctx.cam.position.x, 0, ctx.cam.position.z);
        ctx.batch.render(seaInst, ctx.env);
        float vd = ctx.viewDistance + CHUNK * CELL;
        float far = ctx.viewDistance + 40f, far2 = far * far, half = CHUNK * CELL * 0.5f;
        float lod = Math.min(lodDistance, ctx.viewDistance * 0.75f);
        float l = lod + CHUNK * CELL * 0.5f, l2 = l * l, vd2 = vd * vd;
        float camX = ctx.cam.position.x, camZ = ctx.cam.position.z;
        float breite = CHUNK * CELL;
        int links = Math.max(0, (int)((camX-vd)/breite)), rechts = Math.min(CHUNKS-1,(int)((camX+vd)/breite));
        int oben = Math.max(0, (int)((camZ-vd)/breite)), unten = Math.min(CHUNKS-1,(int)((camZ+vd)/breite));
        for (int z = oben; z <= unten; z++) for (int x = links; x <= rechts; x++) {
            int i = z*CHUNKS+x;
            BoundingBox b = bounds[i];
            b.getCenter(center);
            float dx = center.x - camX, dz = center.z - camZ;
            float d2 = dx * dx + dz * dz;
            if (d2 > vd2) continue;
            float ex = Math.max(0f, Math.abs(dx) - half), ez = Math.max(0f, Math.abs(dz) - half);
            if (ex * ex + ez * ez > far2) continue; // jenseits des Nebelendes
            if (!ctx.cam.frustum.boundsInFrustum(b)) continue;
            if (instances[i] == null) { // fehlt noch: naechste zuerst bauen
                cand(i * 2, d2);
                continue;
            }
            ctx.batch.render(instances[i], ctx.env);
            if (d2 < l2) {
                if (details[i] == null) {
                    cand(i * 2 + 1, d2 + 40000f);
                    if (fars[i] != null) ctx.batch.render(fars[i], ctx.env); // bis das Detail da ist
                } else ctx.batch.render(details[i], ctx.env);
            } else if (fars[i] != null) ctx.batch.render(fars[i], ctx.env);
        }
        // Builds: nach dem Start mehr, danach knapp pro Frame (Ruckler auf dem Handy vermeiden)
        long budget = frameNo < 120 ? 40_000_000L : 7_000_000L;
        long t0 = System.nanoTime();
        for (int k = 0; k < candN; k++) {
            if (k > 0 && System.nanoTime() - t0 > budget) break;
            int key = candKey[k], i = key >> 1;
            if ((key & 1) == 0) build(i % CHUNKS, i / CHUNKS); else buildDetail(i % CHUNKS, i / CHUNKS);
        }
        evict(camX, camZ, vd);
    }

    /** Gibt weit entfernte Chunk-Modelle frei (Speicher), 48 Chunks pro Frame geprueft. */
    private void evict(float camX, float camZ, float vd) {
        float lim = vd + CHUNK * CELL * 2f;
        lim *= lim;
        for (int n = 0; n < 48; n++) {
            int i = evictCursor;
            evictCursor = (evictCursor + 1) % models.length;
            if (models[i] == null) continue;
            bounds[i].getCenter(center);
            float dx = center.x - camX, dz = center.z - camZ;
            if (dx * dx + dz * dz < lim) continue;
            statLive--; statVerts -= baseVerts[i] + detailVerts[i];
            models[i].dispose(); models[i] = null; instances[i] = null;
            if (detailModels[i] != null) { detailModels[i].dispose(); detailModels[i] = null; details[i] = null; }
            if (farModels[i] != null) { farModels[i].dispose(); farModels[i] = null; fars[i] = null; }
            baseVerts[i] = detailVerts[i] = 0;
        }
    }

    private static int vertsOf(Model m) {
        int n = 0;
        for (int k = 0; k < m.meshes.size; k++) n += m.meshes.get(k).getNumVertices();
        return n;
    }

    // ------------------------------------------------------------------ build

    private void build(int chX, int chZ) {
        long t0 = System.nanoTime();
        int i = chZ * CHUNKS + chX;
        mb.begin();
        p = mb.part("c", GL20.GL_TRIANGLES, Usage.Position | Usage.Normal | Usage.ColorPacked, material);
        int x0 = chX * CHUNK, z0 = chZ * CHUNK;
        boolean anyWater = false;
        for (int z = z0; z < z0 + CHUNK && !anyWater; z++)
            for (int x = x0; x < x0 + CHUNK; x++) { byte t = city.tiles[idx(x, z)]; if (t == WATER || t == BRIDGE) { anyWater = true; break; } }
        if (anyWater) {
            p.setColor(0.15f, 0.42f, 0.72f, 1);
            p.rect(x0 * CELL, -0.6f, (z0 + CHUNK) * CELL, (x0 + CHUNK) * CELL, -0.6f, (z0 + CHUNK) * CELL,
                    (x0 + CHUNK) * CELL, -0.6f, z0 * CELL, x0 * CELL, -0.6f, z0 * CELL, 0, 1, 0);
        }
        for (int z = z0; z < z0 + CHUNK; z++)
            for (int x = x0; x < x0 + CHUNK; x++) { ground(x,z); if (x>=512 || z>=512) { hang(x, z); inseln.boden(city,x,z,false); gerade(); } }
        if (city.roads != null) roadRibbons(x0, z0);
        if (city.gelaende != null) gipfelwege(x0 * CELL, z0 * CELL, (x0 + CHUNK) * CELL, (z0 + CHUNK) * CELL);
        java.util.ArrayList<CityMap.Building> bl = chunkBd[i];
        if (bl != null) for (int k = 0; k < bl.size(); k++) { haus(bl.get(k)); shell(bl.get(k)); tuer = null; }
        models[i] = mb.end();
        instances[i] = new ModelInstance(models[i]);
        baseVerts[i] = vertsOf(models[i]);
        statLive++; statVerts += baseVerts[i];
        buildFar(chX, chZ);
        lastBuildNanos = System.nanoTime() - t0;
        maxBuildNanos = Math.max(maxBuildNanos, lastBuildNanos);
        statMaxBuildMs = Math.max(statMaxBuildMs, lastBuildNanos / 1e6f);
        if (lastBuildNanos > 25_000_000L) Gdx.app.log("CityRenderer", "slow chunk build " + lastBuildNanos / 1_000_000 + " ms");
    }

    private void buildDetail(int chX, int chZ) {
        long t0 = System.nanoTime();
        int i = chZ * CHUNKS + chX;
        int x0 = chX * CHUNK, z0 = chZ * CHUNK;
        int attr = Usage.Position | Usage.Normal | Usage.ColorPacked;
        mb.begin();
        p = mb.part("props", GL20.GL_TRIANGLES, attr, propMat);
        for (int z = z0; z < z0 + CHUNK; z++) for (int x = x0; x < x0 + CHUNK; x++) { hang(x, z); groundProps(x, z); gerade(); }
        if (city.roads != null) roadProps(x0, z0);
        for (int z = z0; z < z0 + CHUNK; z++) for (int x = x0; x < x0 + CHUNK; x++) { hang(x, z); extraGround(x, z); gerade(); }
        java.util.ArrayList<CityMap.Building> bl = chunkBd[i];
        if (bl != null) for (int k = 0; k < bl.size(); k++) { haus(bl.get(k)); buildingProps(bl.get(k)); extraRoof(bl.get(k)); haustuer(bl.get(k)); }
        dunkel = true; // Räume ohne Licht gehören zu den Kleinteilen, damit sie nachts nicht mitleuchten
        if (bl != null) for (int k = 0; k < bl.size(); k++) windows(bl.get(k));
        dunkel = false;
        p = mb.part("win", GL20.GL_TRIANGLES, attr, windowMat);
        if (bl != null) for (int k = 0; k < bl.size(); k++) windows(bl.get(k));
        p = mb.part("lamp", GL20.GL_TRIANGLES, attr, lampMat);
        for (int z = z0; z < z0 + CHUNK; z++) for (int x = x0; x < x0 + CHUNK; x++) { hang(x, z); lamps(x, z); gerade(); }
        if (city.roads != null) roadLamps(x0, z0);
        if (bl != null) for (int k = 0; k < bl.size(); k++) glow(bl.get(k));
        detailModels[i] = mb.end();
        detailVerts[i] = vertsOf(detailModels[i]);
        statVerts += detailVerts[i];
        ModelInstance inst = new ModelInstance(detailModels[i]);
        for (Node n : inst.nodes)
            for (NodePart np : n.parts) {
                if ("win".equals(np.material.id)) np.material = windowMat;
                else if ("lamp".equals(np.material.id)) np.material = lampMat;
            }
        details[i] = inst;
        lastBuildNanos = System.nanoTime() - t0;
        maxBuildNanos = Math.max(maxBuildNanos, lastBuildNanos);
        statMaxBuildMs = Math.max(statMaxBuildMs, lastBuildNanos / 1e6f);
        if (lastBuildNanos > 25_000_000L) Gdx.app.log("CityRenderer", "slow chunk build " + lastBuildNanos / 1_000_000 + " ms");
    }

    // ------------------------------------------------------------------ helpers

    private final com.badlogic.gdx.math.Matrix4 schraeg = new com.badlogic.gdx.math.Matrix4();
    /** Alles in dieser Zelle kippe ich mit dem Hang, damit Hecken und Wege aufliegen. */
    private void hang(int x, int z) {
        ch.blockcity.city.Gelaende g = city.gelaende;
        if (g == null || g.flach(x, z)) return;
        float a = g.gx(x, z), b = g.gz(x, z);
        schraeg.idt();
        schraeg.val[com.badlogic.gdx.math.Matrix4.M10] = a;
        schraeg.val[com.badlogic.gdx.math.Matrix4.M12] = b;
        schraeg.val[com.badlogic.gdx.math.Matrix4.M13] = g.mitte(x, z) - a * cellCenter(x) - b * cellCenter(z);
        p.setVertexTransform(schraeg);
    }
    /** Bäume und Masten stehen senkrecht auf ihrer Stelle. */
    private void hebe(float x, float z) {
        float y = city.boden(x, z);
        if (y != 0) p.setVertexTransform(schraeg.setToTranslation(0, y, 0)); else gerade();
    }
    private void gerade() { p.setVertexTransform(null); }

    private final MeshPartBuilder.VertexInfo[] eck = {new MeshPartBuilder.VertexInfo(), new MeshPartBuilder.VertexInfo(), new MeshPartBuilder.VertexInfo(), new MeshPartBuilder.VertexInfo()};
    private MeshPartBuilder.VertexInfo eck(int k, int i, int j, float y) {
        ch.blockcity.city.Gelaende g = city.gelaende;
        float nx = (g.ecke(i - 1, j) - g.ecke(i + 1, j)) / (2 * CELL), nz = (g.ecke(i, j - 1) - g.ecke(i, j + 1)) / (2 * CELL);
        float l = (float) Math.sqrt(nx * nx + nz * nz + 1);
        return eck[k].setPos(i * CELL, g.ecke(i, j) + y, j * CELL).setNor(nx / l, 1 / l, nz / l).setCol(null).setUV(null);
    }
    /** Je höher und steiler, desto mehr Fels, oben liegt Schnee. */
    private void bergfarbe(int x, int z, float n) {
        ch.blockcity.city.Gelaende g = city.gelaende;
        float h = g.mitte(x, z), st = g.steil(x, z), w = hash(x, z, 91);
        boolean wald = city.district[idx(x, z)] == D_FOREST;
        if (!wald) { if (st > .5f) c.lerp(.5f, .47f, .4f, 1, .5f); return; }
        float fels = Math.min(1, Math.max(0, (st - .5f) * 3.4f) + Math.max(0, (h - 58) / 40f) * (.4f + w * .6f));
        float grau = .43f + (w - .5f) * .1f;
        c.lerp(grau, grau * .98f, grau * .97f, 1, fels);
        // Grosse weiche Flecken statt Zelle für Zelle, sonst sieht die Schneegrenze wie ein Schachbrett aus
        float grenze = 86 + (bodenton(x + 40, z + 40) - .1f) * 90 + (st > .75f ? 12 : 0), schnee = Math.min(1, Math.max(0, (h - grenze) / 16 + .5f));
        if (schnee > 0) { float w2 = .93f + (w - .5f) * .03f - Math.min(.2f, st * .16f); c.lerp(w2, w2 + .03f, w2 + .08f, 1, schnee); }
    }

    static float hash(int a, int b, int s) {
        int h = a * 374761393 + b * 668265263 + s * 1442695041;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xffff) / 65535f;
    }

    private float noise(int x, int z) { return hash(x, z, 1) * 0.04f * 6.38f; }

    /** Ruhiger Boden: wenig Unterschied von Zelle zu Zelle, dafür grosse weiche Flecken. */
    private float bodenton(int x, int z) {
        int gx = Math.floorDiv(x, 7), gz = Math.floorDiv(z, 7);
        float u = (x - gx * 7) / 7f, v = (z - gz * 7) / 7f;
        u = u * u * (3 - 2 * u); v = v * v * (3 - 2 * v);
        float weich = (hash(gx, gz, 9) * (1 - u) + hash(gx + 1, gz, 9) * u) * (1 - v) + (hash(gx, gz + 1, 9) * (1 - u) + hash(gx + 1, gz + 1, 9) * u) * v;
        return (x > 520 || z > 510 ? .047f : .127f) + (hash(x, z, 1) - .5f) * .05f + (weich - .5f) * .15f;
    }

    /** Unter Bäumen, Felsen und Zelten malt der Boden der Umgebung weiter. */
    private byte umgebung(int x, int z) {
        byte t = city.tile(x, z);
        for (int w = 1; w <= 5; w++) for (int k = 0; k < 4; k++) {
            byte q = city.tile(x + (k == 0 ? w : k == 1 ? -w : 0), z + (k == 2 ? w : k == 3 ? -w : 0));
            if (q == GRASS || q == PARK || q == BEACH) return q;
        }
        return t == BUILDING ? GRASS : t;
    }

    /** Naturbauten ohne Sockelplatte. */
    private boolean aufWiese(CityMap.Building b) {
        return b.name != null && (b.name.equals("Rock") || b.name.equals("Camping") || b.name.equals("Rebberg") || b.name.equals("Windrad"));
    }

    private boolean ort(int x, int z) { return city.fusswege != null && city.fusswege.dichte(x, z) > 0; }

    void col(float r, float g, float b) { p.setColor(r, g, b, 1); }

    void rotor(float x,float y,float z,float dx,float dy) {
        for (int i=0;i<2;i++) {
            float a=i==0?0:12,b=i==0?12:14;
            col(1,i==0?.97f:.24f,i==0?.89f:.12f);
            for (int s=-1;s<=1;s+=2)
                p.rect(x+a*dx-s*dy,y+a*dy+s*dx,z,x+a*dx+s*dy,y+a*dy-s*dx,z,
                        x+b*dx+s*dy*.55f,y+b*dy-s*dx*.55f,z,x+b*dx-s*dy*.55f,y+b*dy+s*dx*.55f,z,0,0,s);
        }
    }

    /** Eingang des Hauses, das ich gerade baue. */
    private ch.blockcity.innen.Tuer tuer;
    private void haus(CityMap.Building b) {
        tuer = null;
        if (b == null || city.tueren == null) return;
        int nr = city.buildingId[idx(b.x0, b.z0)];
        if (nr >= 0) tuer = city.tueren.nachHaus[nr];
    }

    /** Quader. Bretter, Tore und Schaufenster vor der Haustür schneide ich auf, damit sie den Eingang nicht verdecken. */
    void box(float cx, float cy, float cz, float w, float h, float d) {
        ch.blockcity.innen.Tuer t = tuer;
        if (t != null) {
            // Sockel und Zwischenböden, die im Raum enden, spare ich dort aus
            float y1i = cy + h / 2, y0i = cy - h / 2;
            if (y1i > 0.04f && y0i < 3.4f && (y1i < 4.6f || y0i > 0.3f)) {
                float ax = Math.max(cx - w / 2, t.x0 + 0.12f), bx = Math.min(cx + w / 2, t.x1 - 0.12f), az = Math.max(cz - d / 2, t.z0 + 0.12f), bz = Math.min(cz + d / 2, t.z1 - 0.12f);
                if (bx - ax > 0.05f && bz - az > 0.05f) {
                    tuer = null;
                    float x0 = cx - w / 2, x1 = cx + w / 2, z0 = cz - d / 2, z1 = cz + d / 2;
                    if (y1i > 4.6f) teil(x0, x1, 4.6f, y1i, z0, z1);
                    float oben = Math.min(y1i, 4.6f);
                    tuer = t;
                    teil(x0, ax, y0i, oben, z0, z1); teil(bx, x1, y0i, oben, z0, z1);
                    teil(ax, bx, y0i, oben, z0, az); teil(ax, bx, y0i, oben, bz, z1);
                    return;
                }
            }
            boolean x = t.tx != 0;
            float um = t.u(cx, cz), vm = t.v(cx, cz) + ch.blockcity.innen.Tuer.WAND, hu = (x ? w : d) / 2, hv = (x ? d : w) / 2;
            float a = t.breite / 2 + 0.2f, oben = t.hoehe + 0.2f, y0 = cy - h / 2, y1 = cy + h / 2;
            if (vm + hv < 0.6f && vm - hv > -2.4f && vm + hv > -2f && um - hu < a && um + hu > -a && y0 < oben) {
                if (um - hu < -a) stueck(x, um - hu, -a, y0, y1, cx, cz, w, d, um);
                if (um + hu > a) stueck(x, a, um + hu, y0, y1, cx, cz, w, d, um);
                if (y1 > oben) stueck(x, Math.max(um - hu, -a), Math.min(um + hu, a), oben, y1, cx, cz, w, d, um);
                return;
            }
        }
        BoxShapeBuilder.build(p, cx, cy, cz, w, h, d);
    }
    private void teil(float x0, float x1, float y0, float y1, float z0, float z1) {
        if (x1 - x0 > 0.02f && y1 - y0 > 0.005f && z1 - z0 > 0.02f) box((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2, x1 - x0, y1 - y0, z1 - z0);
    }
    private void stueck(boolean x, float u0, float u1, float y0, float y1, float cx, float cz, float w, float d, float um) {
        float m = (u0 + u1) / 2 - um;
        BoxShapeBuilder.build(p, x ? cx + m * tuer.tx : cx, (y0 + y1) / 2, x ? cz : cz + m * tuer.tz, x ? u1 - u0 : w, y1 - y0, x ? d : u1 - u0);
    }

    /** Rahmen und geschlossenes Türblatt. Das Blatt ist nur von aussen sichtbar, innen steht der bewegliche Flügel. */
    private void haustuer(CityMap.Building b) {
        haus(b);
        ch.blockcity.innen.Tuer t = tuer;
        tuer = null;
        if (t == null) return;
        boolean x = t.tx != 0;
        float a = t.breite / 2, h = t.hoehe, vor = t.vor;
        float mx = t.x - t.nx * (vor / 2 - .01f), mz = t.z - t.nz * (vor / 2 - .01f);
        rgb(t.rahmen, 1);
        for (int s = -1; s <= 1; s += 2) box(mx + s * (a + .09f) * t.tx, h / 2 + .08f, mz + s * (a + .09f) * t.tz, x ? .18f : vor + .02f, h + .16f, x ? vor + .02f : .18f);
        box(mx, h + .09f, mz, x ? 2 * a : vor + .02f, .18f, x ? vor + .02f : 2 * a);
        if (t.ort != null) { // Leuchtstreifen über Ladentüren
            box(t.x - t.nx * (vor + .25f), h + .3f, t.z - t.nz * (vor + .25f), x ? 2 * a + .9f : .7f, .14f, x ? .7f : 2 * a + .9f);
        }
        blatt(t, -a, a, .02f, h, .1f, t.blatt, 1);
        if (t.breite > 1.7f) {
            blatt(t, -.05f, .05f, .02f, h, .11f, t.rahmen, .8f);
            for (int s = -1; s <= 1; s += 2) { blatt(t, s * (a - .05f) - .05f, s * (a - .05f) + .05f, .02f, h, .11f, t.rahmen, .8f); blatt(t, s * .16f - .03f, s * .16f + .03f, .95f, 1.3f, .13f, 0xe0c060, 1); }
            blatt(t, -a, a, .02f, .24f, .11f, t.rahmen, .8f); blatt(t, -a, a, h - .12f, h, .11f, t.rahmen, .8f);
        } else {
            blatt(t, -a * .7f, a * .7f, .25f, 1.05f, .11f, t.blatt, .8f); blatt(t, -a * .7f, a * .7f, 1.25f, 2.05f, .11f, t.blatt, .8f);
            blatt(t, a - .22f, a - .14f, .95f, 1.15f, .13f, 0xe0c060, 1);
        }
        float s0 = t.x - t.nx * .75f, s1 = t.z - t.nz * .75f;
        col(.55f, .55f, .57f); box(s0, .1f, s1, x ? 2 * a + .6f : 1.4f, .1f, x ? 1.4f : 2 * a + .6f); // Schwelle
    }
    private void rgb(int f, float k) { col((f >> 16 & 255) / 255f * k, (f >> 8 & 255) / 255f * k, (f & 255) / 255f * k); }
    private void blatt(ch.blockcity.innen.Tuer t, float u0, float u1, float y0, float y1, float vor, int f, float k) {
        rgb(f, k);
        int dir = t.nz > 0 ? 1 : t.nz < 0 ? 0 : t.nx > 0 ? 3 : 2;
        float fest = t.tx != 0 ? t.z - t.nz * vor : t.x - t.nx * vor;
        float p0 = t.tx != 0 ? t.x + u0 * t.tx : t.z + u0 * t.tz, p1 = t.tx != 0 ? t.x + u1 * t.tx : t.z + u1 * t.tz;
        vface(dir, fest, Math.min(p0, p1), Math.max(p0, p1), y0, y1);
    }

    void box(float cx, float cy, float cz, float w, float h, float d, float r, float g, float b) {
        p.setColor(r, g, b, 1);
        box(cx, cy, cz, w, h, d);
    }

    /** Senkrechte Flaeche. dir: 0=+z, 1=-z, 2=+x, 3=-x; fixed = Koordinate der Achse, a0..a1 entlang der anderen. */
    private void vface(int dir, float fixed, float a0, float a1, float y0, float y1) {
        switch (dir) {
            case 0: p.rect(a0, y0, fixed, a1, y0, fixed, a1, y1, fixed, a0, y1, fixed, 0, 0, 1); break;
            case 1: p.rect(a1, y0, fixed, a0, y0, fixed, a0, y1, fixed, a1, y1, fixed, 0, 0, -1); break;
            case 2: p.rect(fixed, y0, a1, fixed, y0, a0, fixed, y1, a0, fixed, y1, a1, 1, 0, 0); break;
            default: p.rect(fixed, y0, a0, fixed, y0, a1, fixed, y1, a1, fixed, y1, a0, -1, 0, 0); break;
        }
    }

    void flat(float x0, float z0, float x1, float z1, float y) {
        p.rect(x0, y, z1, x1, y, z1, x1, y, z0, x0, y, z0, 0, 1, 0);
    }

    // ------------------------------------------------------------------ base: Boden

    private float tileY(byte t) {
        switch (t) {
            case SIDEWALK: return 0.12f;
            case HOF: case EINFAHRT: case PLAZA: return 0.05f;
            case WATER: return -0.6f;
            case BEACH: return 0.02f;
            case LOT: return 0.08f;
            case BUILDING: return 0.05f;
            default: return 0f;
        }
    }

    private void grassColor(int x, int z, float n) {
        switch (city.district[idx(x, z)]) {
            case D_ACKER: case D_RAPS: case D_MAIS: case D_KLEE: case D_BRACHE: c.set(ackerfarbe(city.district[idx(x,z)])); c.mul(1f-(x%2)*0.08f,1f-(x%2)*0.08f,1f,1f); break;
            case D_DESERT: c.set(0.84f + n, 0.7f + n, 0.46f, 1); break;
            case D_FOREST: c.set(0.19f + n, 0.4f + n * 1.5f, 0.2f, 1); break;
            case D_RESORT: c.set(0.38f + n, 0.7f + n, 0.3f, 1); break;
            default: c.set(0.35f + n, 0.58f + n, 0.3f, 1);
        }
    }

    private void ground(int x, int z) {
        byte t = city.tiles[idx(x, z)];
        if (t == WATER || t == BRIDGE) return; // Wasserflaeche je Chunk, Bruecke aus Band-Mesh
        float n = bodenton(x, z);
        int bau = t == BUILDING ? city.buildingId[idx(x, z)] : -1;
        if (t == TREE || bau >= 0 && aufWiese(city.buildings.get(bau))) t = umgebung(x, z);
        boolean flach = t == SIDEWALK && city.roads != null && city.roads.schraegeNaehe(x, z, 2.1f);
        float y = flach ? 0 : tileY(t);
        if (t == SIDEWALK && !ort(x, z) && (flach || x >= 512 || z >= 512)) { t = city.district[idx(x, z)] == D_FOREST || city.district[idx(x, z)] == D_DESERT ? GRASS : PARK; y = 0; }
        else if (t == ROAD && (x >= 512 || z >= 512) && ort(x, z)) t = SIDEWALK; // Trottoir reicht bis an die schmale Fahrbahn
        switch (t) {
            case SIDEWALK: c.set(0.62f + n, 0.62f + n, 0.6f + n, 1); break;
            case HOF: case EINFAHRT: c.set(.34f,.37f,.42f,1); break;
            case PLAZA: { float q = ort(x, z) ? ((x + z & 1) == 0 ? .025f : -.025f) : 0; c.set(0.66f + n + q, 0.6f + n + q, 0.5f + n + q, 1); break; }
            case PARK: c.set(0.3f + n, 0.6f + n, 0.25f, 1); if (city.district[idx(x, z)] == D_FOREST) c.set(0.28f + n, 0.52f + n, 0.2f, 1); break;
            case BADESTRAND: case BEACH: c.set(0.93f + n, 0.85f + n, 0.6f, 1); break;
            case FELDWEG: case SCHLEPPER: c.set(0xc9ac7cff); break;
            case HECKE: c.set(0x607e35ff); break;
            case AUSSICHT: c.set(0xb8946bff); break;
            case WERKHOF: case GLEIS: c.set(.47f+n,.45f+n,.43f+n,1); break;
            case VORFELD: c.set(.38f+n,.41f+n,.45f+n,1); break;
            case PARKPLATZ: case ROLLWEG: c.set(.29f+n,.31f+n,.35f+n,1); break;
            case RUNWAY: c.set(0.14f + n * .7f, 0.15f + n * .7f, 0.17f + n * .7f, 1); break;
            case LOT: c.set(0.45f + n, 0.55f + n, 0.38f, 1); break;
            case BUILDING: c.set(0.4f, 0.4f, 0.4f, 1); break;
            default: grassColor(x, z, n); // GRASS und ROAD (Asphalt kommt aus den Band-Meshes)
        }
        float wx = x * CELL, wz = z * CELL;
        if (city.gelaende != null && !city.gelaende.flach(x, z)) {
            if (t != ROAD && t != FELDWEG) bergfarbe(x, z, n);
            p.setColor(c);
            p.rect(eck(0, x, z + 1, y), eck(1, x + 1, z + 1, y), eck(2, x + 1, z, y), eck(3, x, z, y));
            return;
        }
        p.setColor(c);
        p.rect(wx, y, wz + CELL, wx + CELL, y, wz + CELL, wx + CELL, y, wz, wx, y, wz, 0, 1, 0);
        if (y>0) {
            if (t==SIDEWALK) p.setColor(.8f,.8f,.78f,1); else p.setColor(c.r*.94f,c.g*.94f,c.b*.94f,1); // eine dunkle Kante würde in der Ferne flimmern
            for (int seite=0;seite<4;seite++) {
                int dx=seite<2?0:seite==2?1:-1, dz=seite>=2?0:seite==0?1:-1;
                byte neben=city.tile(x+dx,z+dz);
                float tief=neben==SIDEWALK && city.roads!=null && ((x+dx>=512 || z+dz>=512) && !ort(x+dx,z+dz) || city.roads.schraegeNaehe(x+dx,z+dz,2.1f)) ? 0 : tileY(neben);
                if (neben==WATER || tief>=y) continue;
                float a=seite<2?wx:wz;
                vface(seite,(seite<2?wz:wx)+((seite&1)==0?CELL:0),a,a+CELL,tief,y);
            }
        }
        p.setColor(0.42f, 0.4f, 0.38f, 1); // Uferkante
        if (city.tile(x, z + 1) == WATER) vface(0, wz + CELL, wx, wx + CELL, -0.6f, y);
        if (city.tile(x, z - 1) == WATER) vface(1, wz, wx, wx + CELL, -0.6f, y);
        if (city.tile(x + 1, z) == WATER) vface(2, wx + CELL, wz, wz + CELL, -0.6f, y);
        if (city.tile(x - 1, z) == WATER) vface(3, wx, wz, wz + CELL, -0.6f, y);
    }

    /** Voller Baum (Detail-Modell, nur in der Naehe). */
    private void treeNear(int x, int z) {
        float wx = x * CELL, wz = z * CELL, n = noise(x, z);
        float cx = wx + CELL / 2 + Mobiliar.baumX(city, x, z), cz = wz + CELL / 2 + Mobiliar.baumZ(city, x, z);
        hebe(cx, cz);
        float v = hash(x, z, 5);
        byte d = city.district[idx(x, z)];
        if (d == D_DESERT) { cactus(cx, cz, v); return; }
        if (d == D_RESORT || d == D_BEACH) { palm(cx, cz, v); return; }
        p.setColor(0.4f, 0.27f, 0.15f, 1);
        boxNB(cx, 1.5f, cz, 0.6f, 3f, 0.6f);
        if (d == D_FOREST) { // Tanne aus Stufen
            p.setColor(0.1f + n, 0.33f + n * 2, 0.15f, 1);
            BoxShapeBuilder.build(p, cx, 3.0f, cz, 3.6f + v, 1.6f, 3.6f + v);
            BoxShapeBuilder.build(p, cx, 4.6f, cz, 2.6f, 1.6f, 2.6f);
            BoxShapeBuilder.build(p, cx, 6.2f, cz, 1.5f, 1.6f, 1.5f);
            BoxShapeBuilder.build(p, cx, 7.5f, cz, 0.7f, 1.2f, 0.7f);
            return;
        }
        p.setColor(0.18f + n, 0.45f + n * 2, 0.15f, 1);
        BoxShapeBuilder.build(p, cx, 4.2f, cz, 3.2f + v, 2.8f, 3.2f + v);
        p.setColor(0.22f + n, 0.52f + n * 2, 0.17f, 1);
        BoxShapeBuilder.build(p, cx, 6.0f, cz, 2.0f, 1.6f, 2.0f);
    }

    /** Einfacher Fern-Baum: 1-2 Boxen ohne Unterseite (wenige Vertices fuer dichte Waelder). */
    private void treeFar(int x, int z) {
        float wx = x * CELL, wz = z * CELL, n = noise(x, z);
        float cx = wx + CELL / 2 + Mobiliar.baumX(city, x, z), cz = wz + CELL / 2 + Mobiliar.baumZ(city, x, z);
        hebe(cx, cz);
        float v = hash(x, z, 5);
        byte d = city.district[idx(x, z)];
        if (d == D_DESERT) { p.setColor(0.25f, 0.55f + v * 0.1f, 0.25f, 1); boxNB(cx, 1.8f, cz, 0.9f, 3.6f, 0.9f); return; }
        if (d == D_RESORT || d == D_BEACH) {
            float px = cx, pz = cz;
            p.setColor(0.5f, 0.38f, 0.22f, 1); boxNB(px, 3.4f, pz, 0.55f, 6.8f, 0.55f);
            p.setColor(0.2f, 0.55f, 0.2f, 1); boxNB(px, 7.2f, pz, 5.2f, 0.4f, 5.2f);
            return;
        }
        if (d == D_FOREST) {
            p.setColor(0.1f + n, 0.33f + n * 2, 0.15f, 1);
            boxNB(cx, 3.0f, cz, 3.6f + v, 1.6f, 3.6f + v);
            boxNB(cx, 5.9f, cz, 2.0f, 4.2f, 2.0f);
            return;
        }
        p.setColor(0.4f, 0.27f, 0.15f, 1);
        boxNB(cx, 1.5f, cz, 0.6f, 3f, 0.6f);
        p.setColor(0.2f + n, 0.48f + n * 2, 0.16f, 1);
        boxNB(cx, 4.4f, cz, 3.0f + v, 3.2f, 3.0f + v);
    }

    /** Baut das Fern-Baum-Modell eines Chunks (nur wenn er Baumzellen hat). */
    private void buildFar(int chX, int chZ) {
        int i = chZ * CHUNKS + chX;
        int x0 = chX * CHUNK, z0 = chZ * CHUNK;
        boolean any = false;
        for (int z = z0; z < z0 + CHUNK && !any; z++)
            for (int x = x0; x < x0 + CHUNK; x++) if (city.tiles[idx(x, z)] == TREE) { any = true; break; }
        if (!any) return;
        mb.begin();
        p = mb.part("far", GL20.GL_TRIANGLES, Usage.Position | Usage.Normal | Usage.ColorPacked, propMat);
        for (int z = z0; z < z0 + CHUNK; z++)
            for (int x = x0; x < x0 + CHUNK; x++) if (city.tiles[idx(x, z)] == TREE) { treeFar(x, z); gerade(); }
        farModels[i] = mb.end();
        fars[i] = new ModelInstance(farModels[i]);
        int vv = vertsOf(farModels[i]);
        baseVerts[i] += vv; statVerts += vv;
    }

    /** Box ohne Unterseite (4 Seiten + Deckel = 20 statt 24 Vertices). */
    private void boxNB(float cx, float cy, float cz, float w, float h, float d) {
        float x0 = cx - w / 2, x1 = cx + w / 2, y0 = cy - h / 2, y1 = cy + h / 2, z0 = cz - d / 2, z1 = cz + d / 2;
        p.rect(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0, 1, 0);
        p.rect(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0, 0, 1);
        p.rect(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0, 0, -1);
        p.rect(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1, 0, 0);
        p.rect(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1, 0, 0);
    }

    private void cactus(float cx, float cz, float v) {
        p.setColor(0.25f, 0.55f + v * 0.1f, 0.25f, 1);
        BoxShapeBuilder.build(p, cx, 1.8f, cz, 0.9f, 3.6f, 0.9f);
        BoxShapeBuilder.build(p, cx + 0.8f, 2.4f, cz, 0.7f, 0.5f, 0.5f);
        BoxShapeBuilder.build(p, cx + 1.05f, 3.0f, cz, 0.45f, 1.5f, 0.45f);
        if (v > 0.4f) {
            BoxShapeBuilder.build(p, cx - 0.8f, 1.9f, cz, 0.7f, 0.5f, 0.5f);
            BoxShapeBuilder.build(p, cx - 1.05f, 2.5f, cz, 0.45f, 1.2f, 0.45f);
        }
    }

    // ------------------------------------------------------------------ Strassenbaender (Graph)

    private static final float RY = 0.06f;
    private float rtx, rtz;

    /** Tangente am Punkt j der Kante e (gemittelt). */
    private void ptTangent(RoadNetwork n, int e, int j) {
        int p0 = n.ePt0[e], pe = p0 + n.ePtN[e] - 1;
        int a = Math.max(p0, j - 1), b = Math.min(pe, j + 1);
        // Ich verbinde beide Strassenbänder an der Kurve mit derselben Querkante.
        if (j==p0 || j==pe) {
            int k=j==p0 ? n.eFrom[e] : n.eTo[e];
            if (n.degree(k)==2 && !n.scharf(k)) {
                int f=n.edgeAt(k,0)==e ? n.edgeAt(k,1) : n.edgeAt(k,0);
                int nachbar=n.ePt0[f]+(n.eFrom[f]==k ? 1 : n.ePtN[f]-2);
                if (j==p0) a=nachbar; else b=nachbar;
            }
        }
        float tx = n.ptX[b] - n.ptX[a], tz = n.ptZ[b] - n.ptZ[a];
        float l = (float) Math.sqrt(tx * tx + tz * tz);
        if (l < 1e-5f) { tx = 0; tz = 1; l = 1; }
        rtx = tx / l; rtz = tz / l;
    }

    private void quadXZ(float ax, float az, float bx, float bz, float cx, float cz, float dx, float dz, float y) {
        float cr = (bx - ax) * (cz - az) - (bz - az) * (cx - ax);
        float a = y + city.boden(ax, az), b = y + city.boden(bx, bz), c = y + city.boden(cx, cz), d = y + city.boden(dx, dz);
        if (cr > 0) p.rect(ax, a, az, dx, d, dz, cx, c, cz, bx, b, bz, 0, 1, 0);
        else p.rect(ax, a, az, bx, b, bz, cx, c, cz, dx, d, dz, 0, 1, 0);
    }

    /** Senkrechte Flaeche von A nach B, beidseitig sichtbar. */
    private void vquad(float ax, float az, float bx, float bz, float y0, float y1) {
        float rx = bx - ax, rz = bz - az, l = (float) Math.sqrt(rx * rx + rz * rz);
        if (l < 1e-5f) return;
        float nx = -rz / l, nz = rx / l;
        float a = city.boden(ax, az), b = city.boden(bx, bz);
        p.rect(ax, y0 + a, az, bx, y0 + b, bz, bx, y1 + b, bz, ax, y1 + a, az, nx, 0, nz);
        p.rect(bx, y0 + b, bz, ax, y0 + a, az, ax, y1 + a, az, bx, y1 + b, bz, -nx, 0, -nz);
    }

    /** Wanderwege auf die Berge, in schmalen Stücken, damit sie auf dem Hang aufliegen. */
    private void gipfelwege(float x0, float z0, float x1, float z1) {
        for (float[] l : city.gelaende.linien) for (int i = 2; i + 5 < l.length; i += 2) {
            float ax = l[i], az = l[i + 1], bx = l[i + 2], bz = l[i + 3];
            if (ax < x0 || az < z0 || ax >= x1 || az >= z1) continue;
            float ux = bx - l[i - 2], uz = bz - l[i - 1], vx = l[i + 4] - ax, vz = l[i + 5] - az;
            float lu = (float) Math.hypot(ux, uz) + 1e-4f, lv = (float) Math.hypot(vx, vz) + 1e-4f;
            for (int k = -2; k < 2; k++) {
                float a = k * 1.05f, b = a + 1.05f, f = (k == -2 || k == 1 ? .86f : 1) * (.96f + hash(i, k, 3) * .08f);
                p.setColor(.72f * f, .6f * f, .43f * f, 1);
                quadXZ(ax - uz / lu * a, az + ux / lu * a, bx - vz / lv * a, bz + vx / lv * a, bx - vz / lv * b, bz + vx / lv * b, ax - uz / lu * b, az + ux / lu * b, .07f);
            }
        }
    }

    private void roadRibbons(int x0, int z0) {
        RoadNetwork n = city.roads;
        int cnt = n.segmentsInCells(x0, z0, x0 + CHUNK, z0 + CHUNK, segBuf);
        for (int k = 0; k < cnt; k++) {
            int i = segBuf[k];
            int e = n.edgeOfSegment(i);
            int p0 = n.ePt0[e];
            float hw = n.eWidth[e] * 0.5f;
            boolean bridge = n.eBridge[e] && (city.tileAt(n.ptX[i], n.ptZ[i]) == BRIDGE || city.tileAt(n.ptX[i + 1], n.ptZ[i + 1]) == BRIDGE
                    || city.tileAt(n.ptX[i], n.ptZ[i]) == WATER);
            boolean grid = n.eGrid[e];
            ptTangent(n, e, i);
            float t0x = rtx, t0z = rtz;
            ptTangent(n, e, i + 1);
            float t1x = rtx, t1z = rtz;
            float ax = n.ptX[i], az = n.ptZ[i], bx = n.ptX[i + 1], bz = n.ptZ[i + 1];
            // links = (-tz, tx)
            float l0x = ax - t0z * hw, l0z = az + t0x * hw, r0x = ax + t0z * hw, r0z = az - t0x * hw;
            float l1x = bx - t1z * hw, l1z = bz + t1x * hw, r1x = bx + t1z * hw, r1z = bz - t1x * hw;
            float g = 0.23f; // ein Ton, damit sich kreuzende Bänder nicht flimmern
            if (bridge) g = 0.3f;
            p.setColor(g, g, g + 0.02f, 1);
            if (!bridge && !grid) {
                rand(n, e, i, hw, 1, ax, az, t0x, t0z, bx, bz, t1x, t1z);
                rand(n, e, i, hw, -1, ax, az, t0x, t0z, bx, bz, t1x, t1z);
                p.setColor(g,g,g+.02f,1);
            }
            boolean holz=bridge && ax>675*CELL && ax<728*CELL && az>319*CELL && az<363*CELL;
            if (holz) p.setColor(.52f,.32f,.17f,1);
            quadXZ(l0x, l0z, l1x, l1z, r1x, r1z, r0x, r0z, RY);
            if (bridge) {
                p.setColor(0.58f, 0.58f, 0.6f, 1);
                if (holz) p.setColor(.45f,.25f,.12f,1);
                vquad(l0x, l0z, l1x, l1z, -0.55f, RY);
                vquad(r1x, r1z, r0x, r0z, -0.55f, RY);
                p.setColor(0.78f, 0.78f, 0.8f, 1);
                if (holz) p.setColor(.45f,.25f,.12f,1);
                vquad(l0x, l0z, l1x, l1z, RY, 1.0f); // Geländer genau auf der Kante, sonst blitzt Wasser durch
                vquad(r1x, r1z, r0x, r0z, RY, 1.0f);
                p.setColor(0.4f, 0.4f, 0.42f, 1);
                if (holz) p.setColor(.45f,.25f,.12f,1);
                float ox = -t0z * 0.1f, oz = t0x * 0.1f;
                quadXZ(l0x + ox, l0z + oz, l1x + ox, l1z + oz, l1x - ox, l1z - oz, l0x - ox, l0z - oz, 1.0f);
                quadXZ(r0x + ox, r0z + oz, r1x + ox, r1z + oz, r1x - ox, r1z - oz, r0x - ox, r0z - oz, 1.0f);
                if (((i - p0) & 7) == 0) { // Stuetze
                    p.setColor(0.55f, 0.55f, 0.57f, 1);
                    BoxShapeBuilder.build(p, ax, -0.3f, az, hw * 2f - 1.5f, 0.5f, 1.6f);
                }
            }
            float s0 = n.ptS[i] - n.ptS[p0], s1 = n.ptS[i + 1] - n.ptS[p0], len = n.eLen[e];
            boolean nearA = s0 < 6f && n.degree(n.eFrom[e]) >= 3, nearB = s1 > len - 6f && n.degree(n.eTo[e]) >= 3;
            if (!grid || bridge) {
                if (!nearA && !nearB) {
                    p.setColor(0.92f, 0.92f, 0.9f, 1);
                    float e0 = hw - 0.55f, w = 0.09f;
                    for (int sd = -1; sd <= 1; sd += 2) {
                        float o1 = (e0 - w) * sd, o2 = (e0 + w) * sd;
                        if (n.andereFahrbahn(e, ax - t0z * o1, az + t0x * o1, .2f) || n.andereFahrbahn(e, bx - t1z * o1, bz + t1x * o1, .2f)) continue;
                        quadXZ(ax - t0z * o1, az + t0x * o1, bx - t1z * o1, bz + t1x * o1, bx - t1z * o2, bz + t1x * o2, ax - t0z * o2, az + t0x * o2, RY + 0.012f);
                    }
                }
            }
            if (((i - p0) & 3) < 2 && s0 > 6f && s1 < len - 6f && !n.andereFahrbahn(e, (ax + bx) / 2, (az + bz) / 2, 1.2f)) {
                if (grid && !bridge) p.setColor(0.95f, 0.85f, 0.2f, 1); else p.setColor(0.95f, 0.95f, 0.9f, 1);
                float w = 0.11f;
                quadXZ(ax - t0z * w, az + t0x * w, bx - t1z * w, bz + t1x * w, bx + t1z * w, bz - t1x * w, ax + t0z * w, az - t0x * w, RY + 0.02f);
            }
        }
        // Knotenflecken an Kurven-Kreuzungen
        for (int nd = 0; nd < n.nodeCount; nd++) {
            float x = n.nx[nd], z = n.nz[nd];
            if (x < x0 * CELL || x >= (x0 + CHUNK) * CELL || z < z0 * CELL || z >= (z0 + CHUNK) * CELL) continue;
            if (n.scharf(nd)) { ecke(n, nd); continue; }
            if (n.degree(nd) == 1) { if (city.tileAt(x, z + 12) != PARKPLATZ) achteck(x, z, 7.5f); continue; } // Wendeplatte
            if (n.degree(nd) < 3) continue;
            boolean allGrid = true; float hw = 4f;
            for (int q = 0; q < n.degree(nd); q++) { int e = n.edgeAt(nd, q); if (!n.eGrid[e]) allGrid = false; hw = Math.max(hw, n.eWidth[e] * 0.5f); }
            if (allGrid) continue;
            achteck(x, z, hw);
        }
    }

    /** Strassenrand neben einem schrägen Band: im Ort ein Trottoir mit Randstein, auf dem Land ein Kiesstreifen. */
    private void rand(RoadNetwork n, int e, int i, float hw, int sd, float ax, float az, float t0x, float t0z, float bx, float bz, float t1x, float t1z) {
        boolean ort = (ax >= 512 * CELL || az >= 512 * CELL) && ort(cellOf(ax), cellOf(az));
        if (ort && n.achsig(i)) return;
        float in = hw * sd, aus = (hw + (ort ? 2.1f : .9f)) * sd, y = ort ? .12f : .024f;
        float ix = ax - t0z * in, iz = az + t0x * in, jx = bx - t1z * in, jz = bz + t1x * in;
        float ox = ax - t0z * aus, oz = az + t0x * aus, qx = bx - t1z * aus, qz = bz + t1x * aus;
        byte neben = city.tileAt((ox + qx) / 2, (oz + qz) / 2);
        if (!ort && (neben == PARKPLATZ || neben == VORFELD || neben == WERKHOF || neben == PLAZA || neben == ROLLWEG || neben == HOF || neben == EINFAHRT || neben == BUILDING)) return;
        if (n.andereFahrbahn(e, ox, oz, .1f) || n.andereFahrbahn(e, qx, qz, .1f) || n.andereFahrbahn(e, ix, iz, .1f) || n.andereFahrbahn(e, jx, jz, .1f)) return;
        if (ort) { float f = .7f + ((i & 1) == 0 ? .02f : -.02f); p.setColor(f, f, f - .02f, 1); } else p.setColor(.45f, .42f, .34f, 1);
        quadXZ(ix, iz, jx, jz, qx, qz, ox, oz, y);
        if (!ort) return;
        p.setColor(.8f, .8f, .78f, 1);
        vquad(ix, iz, jx, jz, 0, y);
        vquad(ox, oz, qx, qz, 0, y);
    }

    /** Asphalt in der Ecke, wo zwei Strassen ohne Bogen aufeinandertreffen. */
    private void ecke(RoadNetwork n, int nd) {
        int e = n.edgeAt(nd, 0), f = n.edgeAt(nd, 1);
        float hw = Math.min(n.eWidth[e], n.eWidth[f]) * .5f, x = n.nx[nd], z = n.nz[nd];
        int pe = n.eFrom[e] == nd ? n.ePt0[e] : n.ePt0[e] + n.ePtN[e] - 2;
        p.setColor(.23f, .23f, .25f, 1);
        if (n.achsig(pe)) { flat(x - hw, z - hw, x + hw, z + hw, RY); return; }
        achteck(x, z, hw);
    }

    private void achteck(float x, float z, float r) {
        p.setColor(.23f, .23f, .25f, 1);
        float d = r * .383f, g = r * .924f;
        quadXZ(x - d, z - g, x + d, z - g, x + g, z - d, x - g, z - d, RY);
        quadXZ(x - g, z - d, x + g, z - d, x + g, z + d, x - g, z + d, RY);
        quadXZ(x - g, z + d, x + g, z + d, x + d, z + g, x - d, z + g, RY);
    }

    /** Markierung der alten Landebahnen: Mittellinie, Rand und Schwellen. */
    private void piste(int x, int z) {
        float wx = x * CELL, wz = z * CELL;
        boolean nord = city.tile(x, z - 1) != RUNWAY, sued = city.tile(x, z + 1) != RUNWAY;
        p.setColor(.93f, .93f, .9f, 1);
        if (nord) flat(wx, wz + .6f, wx + CELL, wz + 1f, .05f);
        if (sued) flat(wx, wz + CELL - 1f, wx + CELL, wz + CELL - .6f, .05f);
        boolean west = city.tile(x - 2, z) != RUNWAY, ost = city.tile(x + 2, z) != RUNWAY;
        if (west || ost) {
            for (int k = 0; k < 3; k++) flat(wx, wz + 1.6f + k * 2f, wx + CELL, wz + 2.6f + k * 2f, .051f);
        } else if ((x & 3) < 2 && city.tile(x, z - 2) == RUNWAY && city.tile(x, z + 2) == RUNWAY) flat(wx, wz + 3.7f, wx + CELL, wz + 4.3f, .05f);
    }

    private final float[] mob = new float[4];

    private void mobiliar(int x, int z) {
        int art = Mobiliar.art(city, x, z, mob);
        if (art == Mobiliar.NICHTS) return;
        float px = mob[0], pz = mob[1], dx = mob[2], dz = mob[3];
        boolean alongX = dz != 0;
        switch (art) {
            case Mobiliar.LATERNE: box(px, 3.1f, pz, .2f, 6.2f, .2f, .18f, .18f, .2f); break;
            case Mobiliar.BANK: bank(px, pz, dx, dz); break;
            case Mobiliar.KUEBEL: {
                float h = hash(x, z, 8);
                box(px, .4f, pz, 1.1f, .8f, 1.1f, .5f, .47f, .43f);
                box(px, 1.15f, pz, 1.2f + h * .3f, .8f, 1.2f + h * .3f, .2f, .46f + h * .15f, .2f);
                break;
            }
            case Mobiliar.VELO: // Veloständer
                for (int k = -1; k <= 1; k++) box(px + (alongX ? k * .8f : 0), .55f, pz + (alongX ? 0 : k * .8f), alongX ? .08f : 1f, .85f, alongX ? 1f : .08f, .6f, .63f, .67f);
                break;
            case Mobiliar.HYDRANT:
                box(px, .5f, pz, .34f, .8f, .34f, .82f, .16f, .12f);
                box(px, .75f, pz, alongX ? .62f : .26f, .2f, alongX ? .26f : .62f, .92f, .9f, .85f);
                break;
            default: break;
        }
    }

    /** Sitzbank mit der Lehne von der Strasse weg. */
    private void bank(float x, float z, float dx, float dz) {
        boolean q = dz != 0;
        float w = q ? 1.9f : .55f, d = q ? .55f : 1.9f;
        box(x, .65f, z, w, .12f, d, .5f, .33f, .18f);
        box(x - dx * .22f, 1f, z - dz * .22f, q ? w : .1f, .5f, q ? .1f : d);
        for (int s = -1; s <= 1; s += 2) box(x + (q ? s * .8f : 0), .35f, z + (q ? 0 : s * .8f), q ? .1f : w, .5f, q ? d : .1f);
    }

    /** Zebrastreifen an Rasterkreuzungen und Lampenmasten an Kurvenstrassen (Detail-Pass, Props-Material). */
    private void roadProps(int x0, int z0) {
        RoadNetwork n = city.roads;
        int cnt = n.segmentsInCells(x0, z0, x0 + CHUNK, z0 + CHUNK, segBuf);
        for (int k = 0; k < cnt; k++) {
            int i = segBuf[k];
            if (n.ptX[i]>663*CELL && n.ptX[i]<682*CELL && Math.abs(n.ptZ[i]-cellCenter(325))<6) continue;
            int e = n.edgeOfSegment(i);
            int p0 = n.ePt0[e];
            float len = n.eLen[e];
            float s0 = n.ptS[i] - n.ptS[p0], s1 = n.ptS[i + 1] - n.ptS[p0];
            float hw = n.eWidth[e] * 0.5f;
            if (n.eGrid[e]) {
                for (int end = 0; end < 2; end++) {
                    float sc = end == 0 ? ch.blockcity.city.Fusswege.ABSTAND : len - ch.blockcity.city.Fusswege.ABSTAND;
                    if (sc < s0 || sc >= s1) continue;
                    int node = end == 0 ? n.eFrom[e] : n.eTo[e];
                    if (n.degree(node) < 3) continue;
                    ptTangent(n, e, i);
                    float f = (sc - s0) / Math.max(1e-3f, s1 - s0);
                    float cx = n.ptX[i] + (n.ptX[i + 1] - n.ptX[i]) * f, cz = n.ptZ[i] + (n.ptZ[i + 1] - n.ptZ[i]) * f;
                    p.setColor(0.9f, 0.9f, 0.9f, 1);
                    if (n.andereFahrbahn(e, cx, cz, 0)) continue;
                    for (int q = 0; q < 7; q++) {
                        float o = -3.3f + q * 1.1f;
                        float px = cx - rtz * o, pz = cz + rtx * o;
                        float ux = rtx * 1.3f, uz = rtz * 1.3f, vx = -rtz * 0.27f, vz = rtx * 0.27f;
                        quadXZ(px - ux - vx, pz - uz - vz, px + ux - vx, pz + uz - vz, px + ux + vx, pz + uz + vz, px - ux + vx, pz - uz + vz, 0.075f);
                    }
                }
            } else if (((i - p0) % 14) == 7 && s0 > 8f && s1 < len - 8f) {
                ptTangent(n, e, i);
                int side = ((i - p0) / 14 & 1) == 0 ? 1 : -1;
                float o = (hw + 1.4f) * side;
                float px = n.ptX[i] - rtz * o, pz = n.ptZ[i] + rtx * o;
                if (!Mobiliar.frei(city, px, pz, .4f)) continue;
                boolean bridge = city.tileAt(n.ptX[i], n.ptZ[i]) == BRIDGE;
                hebe(px, pz);
                box(px, 3.1f, pz, 0.22f, 6.2f, 0.22f, 0.18f, 0.18f, 0.2f);
                box(px - rtz * -0.0f, 6.0f, pz, 0.4f, 0.2f, 0.4f, 0.18f, 0.18f, 0.2f);
                gerade();
            }
        }
    }

    private void roadLamps(int x0, int z0) {
        RoadNetwork n = city.roads;
        int cnt = n.segmentsInCells(x0, z0, x0 + CHUNK, z0 + CHUNK, segBuf);
        for (int k = 0; k < cnt; k++) {
            int i = segBuf[k];
            if (n.ptX[i]>663*CELL && n.ptX[i]<682*CELL && Math.abs(n.ptZ[i]-cellCenter(325))<6) continue;
            int e = n.edgeOfSegment(i);
            if (n.eGrid[e]) continue;
            int p0 = n.ePt0[e];
            float len = n.eLen[e];
            float s0 = n.ptS[i] - n.ptS[p0], s1 = n.ptS[i + 1] - n.ptS[p0];
            if (((i - p0) % 14) != 7 || s0 <= 8f || s1 >= len - 8f) continue;
            ptTangent(n, e, i);
            int side = ((i - p0) / 14 & 1) == 0 ? 1 : -1;
            float o = (n.eWidth[e] * 0.5f + 1.4f) * side;
            float px = n.ptX[i] - rtz * o, pz = n.ptZ[i] + rtx * o;
            if (!Mobiliar.frei(city, px, pz, .4f)) continue;
            p.setColor(1f, 0.95f, 0.75f, 1);
            hebe(px, pz);
            box(px, 6.35f, pz, 0.9f, 0.3f, 0.9f);
            gerade();
        }
    }

    // ------------------------------------------------------------------ base: Gebaeude-Koerper

    private static final int SIGN_NONE = 0;

    private void shell(CityMap.Building bd) {
        if (inseln.eigen(bd)) { inseln.bau(bd); return; }
        wandfarbe(bd);
        float w = (bd.x1 - bd.x0) * CELL, d = (bd.z1 - bd.z0) * CELL;
        float cx = bd.x0 * CELL + w / 2, cz = bd.z0 * CELL + d / 2;
        String nm = bd.name;
        if (nm != null) {
            switch (nm) {
                case "Silo":
                    for (int k=0;k<3;k++) {
                        float f=k/3f;
                        box(cx,bd.height*.5f,cz,w*(1-f*.53f),bd.height,d*(.64f+.18f*k),.79f,.76f,.65f);
                    }
                    box(cx,bd.height+.6f,cz,w*.8f,1.2f,d*.82f,.28f,.42f,.48f);
                    box(cx,bd.height+1.65f,cz,w*.5f,.9f,d*.55f,.7f,.29f,.2f);
                    return;
                case "Stadion": stadium(bd, cx, cz, w, d); return;
                case "Fernsehturm": tvTower(cx, cz); return;
                case "Crane": crane(cx, cz); return;
                case "Ship": ship(bd, cx, cz, w, d); return;
                case "Container": containers(bd, cx, cz, w, d); return;
                case "Rock": rock(bd, cx, cz, w, d); return;
                default: break;
            }
        }
        float[][] tiers = tiers(bd, w, d);
        float cr = c.r, cg = c.g, cb = c.b;
        for (int k = 0; k < tiers.length; k++) {
            float inset = tiers[k][0], y0 = tiers[k][1], y1 = tiers[k][2];
            float tw = w - 2 * inset, td = d - 2 * inset;
            float shade = 1f - 0.05f * k;
            p.setColor(cr * shade, cg * shade, cb * shade, 1);
            boxNB(cx, (y0 + y1) / 2, cz, tw, y1 - y0, td);
            p.setColor(cr * 0.7f, cg * 0.7f, cb * 0.7f, 1);
            boxNB(cx, y1 + 0.3f, cz, tw - 0.6f, 0.6f, td - 0.6f);
        }
        if (altstadt(bd)) {
            float rot=.47f+hash(bd.x0,bd.z0,27)*.3f;
            if (hash(bd.x0,bd.z0,28)<.55f) {
                p.setColor(rot,.23f+rot*.1f,.17f,1);
                giebel(cx,bd.height+.1f,cz,w+1.2f,4.6f,d+1.2f,true);
            } else for (int i=0;i<4;i++) {
                float dach=d+1-i*(d*.23f);
                box(cx,bd.height+.65f+i*1.1f,cz,w+.6f,1.1f,dach,rot,.23f,.16f);
            }
            box(cx+w*.29f,bd.height+4,cz,1.3f,4,1.3f,.44f,.31f,.24f);
        } else if (bd.kind == D_SUBURB || bd.kind == D_FOREST) { // Satteldach aus Stufen
            float h = bd.height;
            float r = 0.55f + hash(bd.x0, bd.z0, 7) * 0.2f;
            int[] q = ZIEGEL[(int) (hash(bd.x0, bd.z0, 8) * ZIEGEL.length) % ZIEGEL.length];
            p.setColor(r * q[0] / 100f, r * q[1] / 100f, r * q[2] / 100f, 1);
            float form = hash(bd.x0, bd.z0, 29);
            if (h < 12 && form < .5f) giebel(cx, h + .1f, cz, w + 1.6f, 3.6f, d + 1.6f, w >= d);
            else if (h < 12 && form < .72f) {
                boolean q2 = w >= d;
                for (int k = 0; k < 3; k++) { float f = 1 - k * .33f; BoxShapeBuilder.build(p, cx, h + .8f + k, cz, q2 ? w + 1.2f : (w + 1.2f) * f, 1, q2 ? (d + 1.2f) * f : d + 1.2f); }
            } else {
            BoxShapeBuilder.build(p, cx, h + 0.9f, cz, w + 1.2f, 1.2f, d + 1.2f);
            BoxShapeBuilder.build(p, cx, h + 1.9f, cz, w - 2f, 1.0f, d - 2f);
            BoxShapeBuilder.build(p, cx, h + 2.8f, cz, w - 5f, 0.9f, d - 5f);
            }
        }
    }

    /** Dachziegel als Anteile von Rot, Grün und Blau. */
    private static final int[][] ZIEGEL = {{100, 45, 35}, {100, 45, 35}, {78, 52, 40}, {58, 60, 66}, {92, 62, 42}, {55, 62, 56}, {72, 38, 36}};
    private static final int[] PUTZ = {0xe9dfc8, 0xd9b48a, 0xc77d5c, 0xb9c7cc, 0xdedfda, 0xa9b89a, 0xe2c677, 0x9fb4c8, 0xcf9a94};

    /** Farbe der Aussenwand: Ich mische den Grundton des Hauses mit einem hellen Putz oder Stein. */
    private void wandfarbe(CityMap.Building b) {
        Color.rgba8888ToColor(c, b.color);
        if (b.name != null || b.kind == D_FOREST) return;
        int q = PUTZ[(int) (hash(b.x0, b.z0, 24) * PUTZ.length) % PUTZ.length];
        float k = b.kind == D_INDUSTRIAL ? .25f : .3f + hash(b.x0, b.z0, 25) * .4f;
        c.r += ((q >> 16 & 255) / 255f - c.r) * k; c.g += ((q >> 8 & 255) / 255f - c.g) * k; c.b += ((q & 255) / 255f - c.b) * k;
    }

    /** Satteldach mit schrägen Flächen. laengs: Der First läuft in X-Richtung. */
    private void giebel(float cx, float y, float cz, float w, float h, float d, boolean laengs) {
        float x0 = cx - w / 2, x1 = cx + w / 2, z0 = cz - d / 2, z1 = cz + d / 2, o = y + h;
        float l = (float) Math.sqrt(h * h + (laengs ? d * d : w * w) / 4), ny = (laengs ? d : w) / 2 / l, nh = h / l;
        if (laengs) {
            p.rect(x0, y, z1, x1, y, z1, x1, o, cz, x0, o, cz, 0, ny, nh);
            p.rect(x1, y, z0, x0, y, z0, x0, o, cz, x1, o, cz, 0, ny, -nh);
            p.rect(x1, y, z1, x1, y, z0, x1, o, cz, x1, o, cz, 1, 0, 0);
            p.rect(x0, y, z0, x0, y, z1, x0, o, cz, x0, o, cz, -1, 0, 0);
        } else {
            p.rect(x1, y, z1, x1, y, z0, cx, o, z0, cx, o, z1, nh, ny, 0);
            p.rect(x0, y, z0, x0, y, z1, cx, o, z1, cx, o, z0, -nh, ny, 0);
            p.rect(x0, y, z1, x1, y, z1, cx, o, z1, cx, o, z1, 0, 0, 1);
            p.rect(x1, y, z0, x0, y, z0, cx, o, z0, cx, o, z0, 0, 0, -1);
        }
        p.rect(x0, y, z0, x1, y, z0, x1, y, z1, x0, y, z1, 0, -1, 0);
    }

    /** Stufenplan: {inset, y0, y1}. Wolkenkratzer bekommen Rücksprünge; Obergeschoss bleibt gross genug fuer Heli-Pads. */
    private float[][] tiers(CityMap.Building bd, float w, float d) {
        return ch.blockcity.innen.Stockwerke.stufen(bd);
    }


    private void rock(CityMap.Building bd, float cx, float cz, float w, float d) {
        Color.rgba8888ToColor(c, bd.color);
        float h = bd.height;
        float j = hash(bd.x0, bd.z0, 21);
        p.setColor(c.r, c.g, c.b, 1);
        if (bd.x0>=535 && bd.z0>265 && bd.z0<510 && h>=12) {
            float u=cx,v=cz,a=w*.5f,b=d*.5f,y=0;
            for (int k=1;k<=5;k++) {
                float f=k*.2f, ny=h*f;
                float na=w*(.5f-.45f*f*f), nb=d*(.5f-.46f*f*f);
                float nx=cx+(j-.5f)*w*.54f*f, nz=cz+(hash(bd.z0,bd.x0,k)-.5f)*d*.19f*f;
                float grau=.34f+k*.052f;
                if (h>54 && k>=4) p.setColor(.91f,.94f,.98f,1);
                else p.setColor(grau*.93f,grau,grau*1.05f,1);
                p.rect(u-a,y,v+b,u+a,y,v+b,nx+na,ny,nz+nb,nx-na,ny,nz+nb,0,.4f,.92f);
                p.rect(u+a,y,v-b,u-a,y,v-b,nx-na,ny,nz-nb,nx+na,ny,nz-nb,0,.4f,-.92f);
                p.rect(u+a,y,v+b,u+a,y,v-b,nx+na,ny,nz-nb,nx+na,ny,nz+nb,.92f,.4f,0);
                p.rect(u-a,y,v-b,u-a,y,v+b,nx-na,ny,nz+nb,nx-na,ny,nz-nb,-.92f,.4f,0);
                u=nx; v=nz; a=na; b=nb; y=ny;
            }
            flat(u-a,v-b,u+a,v+b,h);
            return;
        }
        BoxShapeBuilder.build(p, cx, h * 0.3f, cz, w - 0.5f - j, h * 0.6f, d - 0.5f);
        if (bd.x0>520 && h>=12) {
            for (int k=0; k<4; k++) {
                float grau=0.49f+k*.055f;
                if (h>60 && k>=2) p.setColor(.91f,.94f,.98f,1);
                else p.setColor(grau*.93f,grau,grau*1.05f,1);
                float sk=.87f-.18f*k;
                BoxShapeBuilder.build(p,cx+(j-.5f)*w*k*.09f,h*(.65f+.1f*k),cz,w*sk,h*.1f,d*sk);
            }
            return;
        }
        if (h > 4f) {
            p.setColor(c.r * 0.92f, c.g * 0.9f, c.b * 0.88f, 1);
            BoxShapeBuilder.build(p, cx + (j - 0.5f), h * 0.72f, cz, Math.max(1.5f, w - 2.4f), h * 0.44f, Math.max(1.5f, d - 2.0f));
        }
        if (h > 9f && Math.min(w, d) > 5f) {
            p.setColor(c.r * 0.85f, c.g * 0.83f, c.b * 0.8f, 1);
            BoxShapeBuilder.build(p, cx, h * 0.9f, cz, Math.max(1.5f, w - 4.8f), h * 0.2f, Math.max(1.5f, d - 4.4f));
        }
    }

    private void stadium(CityMap.Building bd, float cx, float cz, float w, float d) {
        // Rasen mit Streifen
        for (int s = 0; s < 8; s++) {
            float f = (s % 2 == 0) ? 0.3f : 0.34f;
            p.setColor(f, 0.62f + (s % 2) * 0.04f, 0.28f, 1);
            flat(cx - 13 + s * 3.25f, cz - 13, cx - 13 + (s + 1) * 3.25f, cz + 13, 0.2f);
        }
        p.setColor(1, 1, 1, 1);
        flat(cx - 13, cz - 13, cx + 13, cz - 12.7f, 0.22f);
        flat(cx - 13, cz + 12.7f, cx + 13, cz + 13, 0.22f);
        flat(cx - 0.15f, cz - 13, cx + 0.15f, cz + 13, 0.22f);
        // Tribuenen: drei Ringe
        float[][] rings = {{0, 15f}, {4, 11f}, {8, 7f}};
        for (int k = 0; k < 3; k++) {
            float in = rings[k][0], h = rings[k][1], th = 4.2f;
            float shade = 0.78f - k * 0.1f;
            p.setColor(shade, shade, shade + 0.03f, 1);
            box(cx, h / 2, cz - d / 2 + in + th / 2, w - 2 * in, h, th);
            box(cx, h / 2, cz + d / 2 - in - th / 2, w - 2 * in, h, th);
            box(cx - w / 2 + in + th / 2, h / 2, cz, th, h, d - 2 * (in + th));
            box(cx + w / 2 - in - th / 2, h / 2, cz, th, h, d - 2 * (in + th));
        }
    }

    private void tvTower(float cx, float cz) {
        p.setColor(0.55f, 0.55f, 0.58f, 1);
        BoxShapeBuilder.build(p, cx, 5, cz, 16, 10, 16);
        p.setColor(0.8f, 0.8f, 0.82f, 1);
        BoxShapeBuilder.build(p, cx, 55, cz, 4.5f, 100, 4.5f);
        BoxShapeBuilder.build(p, cx, 20, cz, 7, 20, 7);
        p.setColor(0.7f, 0.2f, 0.18f, 1);
        BoxShapeBuilder.build(p, cx, 102, cz, 13, 5, 13);
        BoxShapeBuilder.build(p, cx, 106.5f, cz, 9, 4, 9);
        p.setColor(0.85f, 0.85f, 0.88f, 1);
        BoxShapeBuilder.build(p, cx, 118, cz, 2f, 20, 2f);
        for (int k = 0; k < 4; k++) {
            p.setColor(k % 2 == 0 ? 0.85f : 0.9f, k % 2 == 0 ? 0.15f : 0.9f, k % 2 == 0 ? 0.12f : 0.9f, 1);
            BoxShapeBuilder.build(p, cx, 130 + k * 6.5f, cz, 1.2f - k * 0.2f, 6.5f, 1.2f - k * 0.2f);
        }
    }

    private void crane(float cx, float cz) {
        p.setColor(0.92f, 0.55f, 0.1f, 1);
        for (int a = -1; a <= 1; a += 2)
            for (int b = -1; b <= 1; b += 2) BoxShapeBuilder.build(p, cx + a * 3.2f, 11, cz + b * 3.2f, 1f, 22, 1f);
        BoxShapeBuilder.build(p, cx, 22.5f, cz, 8.4f, 1.6f, 8.4f);
        BoxShapeBuilder.build(p, cx, 24.5f, cz + 10, 3f, 2.4f, 36f); // Ausleger ueber die Mole
        p.setColor(0.4f, 0.4f, 0.42f, 1);
        BoxShapeBuilder.build(p, cx, 24.5f, cz - 8, 4f, 3f, 6f);
        p.setColor(0.2f, 0.2f, 0.22f, 1);
        BoxShapeBuilder.build(p, cx, 20.5f, cz + 20, 0.3f, 6f, 0.3f);
    }

    private void ship(CityMap.Building bd, float cx, float cz, float w, float d) {
        Color.rgba8888ToColor(c, bd.color);
        p.setColor(c);
        BoxShapeBuilder.build(p, cx, 1.3f, cz, w - 1.5f, 3.6f, d - 1f);
        BoxShapeBuilder.build(p, cx, 1.0f, cz + d / 2 - 0.2f, w - 5f, 3f, 3f); // Bug
        p.setColor(0.25f, 0.25f, 0.28f, 1);
        BoxShapeBuilder.build(p, cx, 3.2f, cz, w - 2f, 0.4f, d - 2f);
        p.setColor(0.93f, 0.93f, 0.95f, 1);
        BoxShapeBuilder.build(p, cx, 6.5f, cz - d / 2 + 8, w - 4f, 6f, 8f);
        p.setColor(c.r * 0.8f, c.g * 0.8f, c.b * 0.8f, 1);
        BoxShapeBuilder.build(p, cx, 11f, cz - d / 2 + 8, 3f, 3.5f, 3f);
        for (int k = 0; k < 3; k++)
            for (int j = 0; j < 2; j++) {
                float r = hash(bd.x0 + k, bd.z0 + j, 9);
                p.setColor(0.3f + r * 0.6f, 0.25f + (1 - r) * 0.4f, 0.2f + r * 0.2f, 1);
                BoxShapeBuilder.build(p, cx - 3.2f + j * 6.4f, 5.2f, cz + 4 + k * 5.5f, 5.6f, 2.4f, 4.8f);
            }
    }

    private void containers(CityMap.Building bd, float cx, float cz, float w, float d) {
        int layers = Math.max(1, Math.round(bd.height / 3f));
        float[][] pal = {{0.75f, 0.2f, 0.15f}, {0.15f, 0.35f, 0.7f}, {0.2f, 0.55f, 0.3f}, {0.9f, 0.55f, 0.1f},
                {0.85f, 0.85f, 0.8f}, {0.9f, 0.8f, 0.2f}, {0.45f, 0.3f, 0.2f}};
        for (int l = 0; l < layers; l++)
            for (int j = 0; j < 2; j++) {
                float[] q = pal[(int) (hash(bd.x0 + j, bd.z0 * 3 + l, 11) * pal.length)];
                p.setColor(q[0], q[1], q[2], 1);
                BoxShapeBuilder.build(p, cx, 1.4f + l * 2.9f, cz - d / 4 + j * d / 2, w - 0.6f, 2.8f, d / 2 - 0.5f);
            }
    }

    // ------------------------------------------------------------------ detail: Boden-Props

    private boolean isIntersection(int x, int z) {
        return (x - BO) % BL == 0 && (z - BO) % BL == 0 && city.tile(x, z) == ROAD && city.tile(x - 1, z) == ROAD && city.tile(x + 1, z) == ROAD
                && city.tile(x, z - 1) == ROAD && city.tile(x, z + 1) == ROAD;
    }

    private void groundProps(int x, int z) {
        byte t = city.tiles[idx(x, z)];
        float wx = x * CELL, wz = z * CELL;
        if (t==PARK && x>520 && city.tile(x-1,z)==GRASS && city.tile(x,z-1)==GRASS) {
            box(wx+4,.62f,wz+.44f,7.9f,1.24f,.82f,.18f,.43f,.17f);
        }
        if (x>=512 || z>=512) inseln.boden(city,x,z,true);
        if (t==PLAZA && z==238 && x>=615 && x<684) {
            if (x%4==0 && city.tile(x,z+1)==WATER) {
                bench(wx+4,wz+4,true);
                box(wx+1,2.5f,wz+6,.24f,5,.24f,.15f,.2f,.25f);
                box(wx+1,5.2f,wz+6,.8f,.65f,.8f,1,.85f,.45f);
            }
            if (city.tile(x,z+1)==WATER) box(wx+4,.32f,wz+7.7f,8,.56f,.5f,.78f,.7f,.59f);
        }
        if (t==PLAZA && x>=726 && x<=732 && z>=363 && z<=371) {
            if (x==727 && z%3==0) bench(wx+4,wz+4,false);
            if (x==729 && z==368) {
                for (int i=-1;i<=1;i+=2) for (int j=-1;j<=1;j+=2)
                    box(wx+4+i*3,2,wz+4+j*3,.36f,4,.36f,.38f,.25f,.16f);
                box(wx+4,4.1f,wz+4,8,.4f,8,.65f,.27f,.18f);
                box(wx+4,4.55f,wz+4,6,.5f,6,.74f,.34f,.2f);
                bench(wx+4,wz+4,false);
            }
            if (x==732) box(wx+7.5f,.56f,wz+4,.42f,1.1f,8,.49f,.33f,.21f);
        }
        if (t==PLAZA && z>520 && city.district[idx(x,z)]==D_INDUSTRIAL && city.tile(x,z+1)==SIDEWALK) {
            col(.94f,.91f,.73f);
            for (int i=0;i<2;i++) flat(wx+4*i,wz+1,wx+4*i+.15f,wz+6,.076f);
        }
        switch (t) {
            case HOF: {
                for (int k=0;k<4;k++) {
                    int dx=k==0 ? -1 : k==1 ? 1 : 0, dz=k==2 ? -1 : k==3 ? 1 : 0;
                    if (!city.hofMauer(x+dx,z+dz)) continue;
                    float mx=wx+4+dx*3.87f, mz=wz+4+dz*3.87f;
                    box(mx,.5f,mz,dx==0?7.98f:.24f,1,dz==0?7.98f:.24f,.32f,.37f,.42f);
                    box(mx,1.07f,mz,dx==0?8:.26f,.15f,dz==0?8:.26f,.78f,.8f,.79f);
                }
                break;
            }
            case EINFAHRT: {
                if (city.tile(x,z+1)==ROAD && city.tile(x-1,z)!=EINFAHRT) {
                    box(wx+2,1.85f,wz+1,.21f,3.7f,.21f,.2f,.22f,.26f);
                    box(wx+2,3.45f,wz+1,2.6f,1.35f,.25f,.17f,.23f,.33f);
                    for (int i=0;i<3;i++) box(wx+1.27f+i*.73f,3.45f,wz+1.15f,.6f,.82f,.1f,1,.43f+i*.2f,.11f);
                }
                if (city.tile(x-1,z)!=EINFAHRT || city.tile(x+1,z)!=EINFAHRT) {
                    float px=wx+(city.tile(x-1,z)!=EINFAHRT?1:7);
                    box(px,.65f,wz+4,.44f,1.3f,.44f,.25f,.29f,.35f);
                    box(px,1.14f,wz+4,.46f,.2f,.46f,1f,.72f,.16f);
                    col(.96f,.91f,.71f);
                    flat(px-.08f,wz+.4f,px+.08f,wz+3,.074f);
                }
                break;
            }
            case SIDEWALK: {
                mobiliar(x, z);
                break;
            }
            case ROAD: {
                boolean hr = city.tile(x - 1, z) == ROAD && city.tile(x + 1, z) == ROAD && city.tile(x, z - 1) != ROAD && city.tile(x, z + 1) != ROAD;
                boolean vr = city.tile(x, z - 1) == ROAD && city.tile(x, z + 1) == ROAD && city.tile(x - 1, z) != ROAD && city.tile(x + 1, z) != ROAD;
                p.setColor(0.9f, 0.9f, 0.9f, 1);
                if (hr) {
                    boolean l = isIntersection(x - 1, z), r = isIntersection(x + 1, z);
                    if (l || r) for (int k = 0; k < 7; k++) {
                        float zz = wz + 0.7f + k * 1.1f;
                        if (l) flat(wx + 0.5f, zz, wx + 3.3f, zz + 0.55f, 0.03f);
                        if (r) flat(wx + 4.7f, zz, wx + 7.5f, zz + 0.55f, 0.03f);
                    }
                } else if (vr) {
                    boolean l = isIntersection(x, z - 1), r = isIntersection(x, z + 1);
                    if (l || r) for (int k = 0; k < 7; k++) {
                        float xx = wx + 0.7f + k * 1.1f;
                        if (l) flat(xx, wz + 0.5f, xx + 0.55f, wz + 3.3f, 0.03f);
                        if (r) flat(xx, wz + 4.7f, xx + 0.55f, wz + 7.5f, 0.03f);
                    }
                }
                if (isIntersection(x, z)) {
                    for (int dx = -1; dx <= 1; dx += 2)
                        for (int dz = -1; dz <= 1; dz += 2) {
                            if (city.tile(x + dx, z + dz) != SIDEWALK) continue;
                            float px = dx > 0 ? wx + CELL + 0.6f : wx - 0.6f, pz = dz > 0 ? wz + CELL + 0.6f : wz - 0.6f;
                            box(px, 2.6f, pz, 0.25f, 5.2f, 0.25f, 0.25f, 0.27f, 0.3f);
                            box(px - dx * 0.35f, 4.8f, pz - dz * 0.35f, 0.5f, 1.3f, 0.5f, 0.08f, 0.08f, 0.09f);
                        }
                }
                break;
            }
            case PLAZA: {
                if (city.tile(x, z - 1) == PARK && hash(x, z, 12) > 0.5f) bench(wx + 4, wz + 1.5f, true);
                else if (city.tile(x, z + 1) == PARK && hash(x, z, 13) > 0.5f) bench(wx + 4, wz + 6.5f, true);
                break;
            }
            case PARK: {
                float h = hash(x, z, 14);
                if (h < 0.07f) bush(wx + 2 + h * 40, wz + 3 + h * 30, h * 9);
                else if (h > 0.97f) { // Blumenbeet
                    box(wx + 4, 0.2f, wz + 4, 3f, 0.4f, 3f, 0.9f, 0.3f + h * 0.2f, 0.4f);
                }
                break;
            }
            case LOT: {
                if (city.district[idx(x, z)] != D_INDUSTRIAL && hash(x, z, 15) < 0.3f)
                    bush(wx + 1.5f + hash(x, z, 16) * 5, wz + 1.5f + hash(x, z, 17) * 5, hash(x, z, 18));
                break;
            }
            case RUNWAY: if (x < 512 && z < 512) piste(x, z); break;
            case ROLLWEG: if (x < 512 && z < 512) {
                boolean q = city.tile(x - 1, z) != ROLLWEG && city.tile(x + 1, z) != ROLLWEG;
                p.setColor(.95f, .75f, .15f, 1);
                if (q) flat(wx + 3.85f, wz, wx + 4.15f, wz + CELL, .05f); else if (city.tile(x, z - 1) != ROLLWEG && city.tile(x, z + 1) != ROLLWEG) flat(wx, wz + 3.85f, wx + CELL, wz + 4.15f, .05f);
                break;
            } break;
            case TREE: treeNear(x, z); break;
            case BEACH: {
                float h = hash(x, z, 19);
                {
                    if (h < 0.035f) palm(wx + 1 + h * 100, wz + 1 + hash(x, z, 20) * 6, h);
                    else if (h < 0.06f && city.tile(x + 1, z) == BEACH && city.tile(x, z + 1) == BEACH && city.tile(x + 1, z + 1) == BEACH) umbrella(wx + 1 + hash(x, z, 21) * 6, wz + 1 + hash(x, z, 22) * 6, h);
                }
                break;
            }
            default: break;
        }
    }


    // ------------------------------------------------------------------ Belebung: Brunnen, Bushaltestellen, Kioske, Werbetafeln

    private void extraGround(int x, int z) {
        byte t = city.tiles[idx(x, z)];
        float wx = x * CELL, wz = z * CELL;
        if (t == PLAZA && city.district[idx(x, z)] == D_PARK && city.tile(x - 1, z) == PLAZA && city.tile(x + 1, z) == PLAZA
                && city.tile(x, z - 1) == PLAZA && city.tile(x, z + 1) == PLAZA) {
            float fx = wx + 4, fz = wz + 4;
            box(fx, 0.3f, fz, 6.4f, 0.6f, 6.4f, 0.72f, 0.72f, 0.74f);
            box(fx, 0.55f, fz, 5.4f, 0.12f, 5.4f, 0.25f, 0.55f, 0.85f);
            box(fx, 1.2f, fz, 0.9f, 2.4f, 0.9f, 0.8f, 0.8f, 0.82f);
            box(fx, 2.5f, fz, 2.6f, 0.25f, 2.6f, 0.75f, 0.75f, 0.78f);
            box(fx, 3.0f, fz, 0.35f, 1.0f, 0.35f, 0.6f, 0.82f, 0.95f);
            city.addPropBox(x, z, fx - 3.2f, fz - 3.2f, fx + 3.2f, fz + 3.2f, 0.6f + 2f);
            return;
        }
        if (t == PARK && ch.blockcity.ui.Settings.quality > 0 && hash(x, z, 70) > 0.9f) { // bunte Blumenbeete (nicht auf Niedrig)
            float[][] pal = {{0.95f, 0.25f, 0.3f}, {0.98f, 0.8f, 0.2f}, {0.85f, 0.35f, 0.8f}, {1f, 1f, 1f}};
            for (int k = 0; k < 4; k++) {
                float[] q = pal[(int) (hash(x, z, 71 + k) * 4) % 4];
                if (Mobiliar.vorTuer(city, wx + 2.2f + (k % 2) * 3.4f, wz + 2.2f + (k / 2) * 3.4f, .8f)) continue;
                box(wx + 2.2f + (k % 2) * 3.4f, 0.25f, wz + 2.2f + (k / 2) * 3.4f, 1.6f, 0.5f, 1.6f, q[0], q[1], q[2]);
            }
            return;
        }
        if (t == SIDEWALK) {
            int art = Mobiliar.art(city, x, z, mob);
            if (art != Mobiliar.HALTESTELLE && art != Mobiliar.KIOSK) return;
            float zc = mob[1], sg = mob[3];
            if (art == Mobiliar.HALTESTELLE) { // Bushaltestelle
                box(wx + 4, 2.7f, zc, 4.4f, 0.2f, 1.5f, 0.15f, 0.45f, 0.8f);
                box(wx + 2.0f, 1.3f, zc, 0.15f, 2.6f, 0.15f, 0.3f, 0.3f, 0.34f);
                box(wx + 6.0f, 1.3f, zc, 0.15f, 2.6f, 0.15f, 0.3f, 0.3f, 0.34f);
                box(wx + 4, 1.5f, zc - sg * 0.6f, 4.2f, 2.4f, 0.1f, 0.7f, 0.85f, 0.95f);
                box(wx + 4, 0.6f, zc, 3f, 0.12f, 0.6f, 0.5f, 0.33f, 0.18f);
                box(wx + 6.4f, 3.2f, zc + sg * 0.9f, 0.9f, 0.9f, 0.1f, 0.95f, 0.8f, 0.1f);
                city.addPropBox(x, z, wx + 1.9f, zc - 0.8f, wx + 6.1f, zc + 0.8f, 2.7f);
            } else { // Kiosk
                float[][] pal = {{0.85f, 0.25f, 0.2f}, {0.2f, 0.6f, 0.4f}, {0.25f, 0.5f, 0.85f}};
                float[] q = pal[(int) (hash(x, z, 73) * 3) % 3];
                box(wx + 4, 1.2f, zc, 2.6f, 2.4f, 2f, q[0], q[1], q[2]);
                box(wx + 4, 2.6f, zc, 3.2f, 0.3f, 2.6f, 0.95f, 0.95f, 0.9f);
                box(wx + 4, 1.5f, zc - sg * 1.02f, 1.8f, 0.9f, 0.08f, 0.15f, 0.2f, 0.3f);
                box(wx + 4, 0.95f, zc - sg * 1.1f, 2.2f, 0.12f, 0.35f, 0.5f, 0.33f, 0.18f);
                city.addPropBox(x, z, wx + 2.6f, zc - 1.1f, wx + 5.4f, zc + 1.1f, 2.7f);
            }
        }
    }

    private boolean altstadt(CityMap.Building b) {
        return b.x0>520 && b.z0<260 && b.kind==D_RESIDENTIAL;
    }

    private void extraRoof(CityMap.Building bd) {
        if (inseln.eigen(bd)) { return; }
        if (altstadt(bd)) return;
        if (ch.blockcity.ui.Settings.quality <= 0 || bd.name != null || bd.kind == D_SUBURB || bd.height < 9) return;
        if (bd.kind != D_DOWNTOWN && bd.kind != D_RESIDENTIAL && bd.kind != D_INDUSTRIAL) return;
        float hh = hash(bd.x0, bd.z0, 80);
        if (hh > 0.4f) return;
        float w = (bd.x1 - bd.x0) * CELL, d = (bd.z1 - bd.z0) * CELL;
        float cx = bd.x0 * CELL + w / 2, cz = bd.z0 * CELL + d / 2;
        float h = bd.height;
        boolean alongX = w >= d;
        float pw = Math.min(10f, (alongX ? w : d) * 0.55f);
        float oz = alongX ? 0 : 0;
        float[][] pal = {{0.9f, 0.2f, 0.2f}, {0.2f, 0.55f, 0.9f}, {0.98f, 0.8f, 0.15f}, {0.25f, 0.75f, 0.4f}, {0.9f, 0.4f, 0.8f}};
        float[] q = pal[(int) (hash(bd.x0, bd.z0, 81) * 5) % 5];
        float px = alongX ? cx : cx + w * 0.3f, pz = alongX ? cz + d * 0.3f : cz;
        float sx = alongX ? pw : 0.4f, sz = alongX ? 0.4f : pw;
        box(px, h + 1.2f, pz, sx, 2.4f, sz, 0.25f, 0.25f, 0.28f);
        box(px, h + 4.2f, pz, sx, 4f, sz, q[0], q[1], q[2]);
        box(px + (alongX ? 0 : 0.25f), h + 4.2f, pz + (alongX ? 0.25f : 0), alongX ? pw * 0.7f : 0.15f, 2.6f, alongX ? 0.15f : pw * 0.7f, 1f, 1f, 1f);
    }

    private static final float[] out4 = new float[4];

    /** Sitzbank auf dem Trottoir in Zelle (x,z)? out = {sitzX, sitzZ, blickYaw}. Gleiche Regeln wie beim Zeichnen. */
    public static boolean sidewalkBenchSeat(CityMap city, int x, int z, float[] out) {
        if (Mobiliar.art(city, x, z, out4) != Mobiliar.BANK) return false;
        out[0] = out4[0]; out[1] = out4[1]; out[2] = (float) Math.atan2(out4[2], out4[3]);
        return true;
    }

    /** Bushaltestelle in Zelle (x,z)? out = {stehX, stehZ, blickYaw zur Strasse}. Gleiche Regeln wie extraGround(). */
    public static boolean busStopSpot(CityMap city, int x, int z, float[] out) {
        if (Mobiliar.art(city, x, z, out4) != Mobiliar.HALTESTELLE) return false;
        float zc = out4[1];
        out[0] = x * CELL + 3.2f + hash(x, z, 74) * 1.6f; out[1] = zc + out4[3] * .8f; out[2] = out4[3] < 0 ? (float) Math.PI : 0f;
        return true;
    }

    private void bench(float x, float z, boolean alongX) {
        float w = alongX ? 1.9f : 0.55f, d = alongX ? 0.55f : 1.9f;
        box(x, 0.65f, z, w, 0.12f, d, 0.5f, 0.33f, 0.18f);
        if (alongX) { box(x, 1.0f, z + (z % CELL > 4 ? 0.22f : -0.22f), w, 0.5f, 0.1f); box(x - 0.8f, 0.3f, z, 0.1f, 0.6f, d); box(x + 0.8f, 0.3f, z, 0.1f, 0.6f, d); }
        else { box(x + (x % CELL > 4 ? 0.22f : -0.22f), 1.0f, z, 0.1f, 0.5f, d); box(x, 0.3f, z - 0.8f, w, 0.6f, 0.1f); box(x, 0.3f, z + 0.8f, w, 0.6f, 0.1f); }
    }

    private void bush(float x, float z, float h) {
        if (!Mobiliar.frei(city, x, z, .9f)) return;
        float s = 1.3f + (h % 1) * 0.9f;
        box(x, s * 0.45f + 0.1f, z, s, s * 0.9f, s, 0.15f + (h % 0.3f) * 0.2f, 0.45f + (h % 0.5f) * 0.2f, 0.18f);
    }

    private void palm(float x, float z, float h) {
        box(x, 3.4f, z, 0.55f, 6.8f, 0.55f, 0.5f, 0.38f, 0.22f);
        col(0.2f, 0.55f, 0.2f);
        box(x, 7.1f, z, 5.6f, 0.25f, 1.3f);
        box(x, 7.25f, z, 1.3f, 0.25f, 5.6f);
        box(x, 6.8f, z, 0.9f, 0.7f, 0.9f, 0.35f, 0.25f, 0.12f);
    }

    private void umbrella(float x, float z, float h) {
        box(x, 1.4f, z, 0.14f, 2.8f, 0.14f, 0.85f, 0.85f, 0.85f);
        float[][] pal = {{0.9f, 0.2f, 0.2f}, {0.2f, 0.5f, 0.9f}, {0.95f, 0.8f, 0.2f}, {0.2f, 0.75f, 0.5f}};
        float[] q = pal[(int) (h * 1000) % 4];
        box(x, 2.85f, z, 3.2f, 0.18f, 3.2f, q[0], q[1], q[2]);
        box(x, 3.05f, z, 1.8f, 0.18f, 1.8f, q[0] * 0.9f, q[1] * 0.9f, q[2] * 0.9f);
        box(x + 2.8f, 0.07f, z + 1.4f, 1.3f, 0.06f, 2.2f, 1f, 1f, 0.95f);
    }

    // ------------------------------------------------------------------ detail: Gebaeude-Props

    private void buildingProps(CityMap.Building bd) {
        if (inseln.eigen(bd)) { return; }
        String nm = bd.name;
        float w = (bd.x1 - bd.x0) * CELL, d = (bd.z1 - bd.z0) * CELL;
        float cx = bd.x0 * CELL + w / 2, cz = bd.z0 * CELL + d / 2;
        if (nm != null && (nm.equals("Stadion") || nm.equals("Fernsehturm") || nm.equals("Crane") || nm.equals("Ship") || nm.equals("Container") || nm.equals("Rock"))) {
            if (nm.equals("Stadion"))
                for (int a = -1; a <= 1; a += 2) for (int b = -1; b <= 1; b += 2)
                    box(cx + a * (w / 2 + 1.2f), 11f, cz + b * (d / 2 + 1.2f), 1.1f, 22f, 1.1f, 0.5f, 0.5f, 0.55f);
            if (nm.equals("Stadion")) for (int dir = 0; dir < 4; dir++) { // Eingänge, Fensterreihe und Vereinsfarbe an der Aussenwand
                float f = dir == 0 ? cz + d / 2 + .06f : dir == 1 ? cz - d / 2 - .06f : dir == 2 ? cx + w / 2 + .06f : cx - w / 2 - .06f;
                float a = dir < 2 ? cx : cz, b = (dir < 2 ? w : d) / 2;
                rgb(0xb8323a, 1); vface(dir, f, a - b, a + b, 12.4f, 14.2f);
                for (int k = -2; k <= 2; k++) {
                    float m = a + k * b * .38f;
                    rgb(0x27323f, 1); vface(dir, f, m - 1.9f, m + 1.9f, .05f, 4.4f);
                    rgb(0x3a5270, 1); vface(dir, f, m - 2.3f, m + 2.3f, 6.4f, 10.6f);
                }
            }
            return;
        }
        float h = bd.height;
        float[][] tiers = tiers(bd, w, d);
        float[] top = tiers[tiers.length - 1];
        float tw = w - 2 * top[0], td = d - 2 * top[0];
        if ("Silo".equals(nm)) return;
        if (altstadt(bd) || bd.kind==D_FOREST && bd.x0>520) {
            float v=bd.z0*CELL;
            box(cx,1.45f,v-.13f,2.6f,2.9f,.26f,.29f,.18f,.13f);
            for (int seite=-1;seite<=1;seite+=2) {
                float x=cx+seite*w*.27f;
                box(x,1.65f,v-.11f,w*.29f,2.45f,.22f,.12f,.33f,.43f);
                box(x,1.65f,v-.25f,.16f,2.45f,.18f,.94f,.84f,.64f);
                box(x,3.3f,v-.94f,w*.32f,.34f,1.9f,.14f,.42f,.42f);
                for (float y=6.15f;y<h-2;y+=6) {
                    box(x,y,v-.84f,5.6f,.28f,1.7f,.9f,.82f,.7f);
                    box(x,y+.66f,v-1.62f,5.6f,1,.18f,.32f,.22f,.18f);
                    box(x,y+1.2f,v-1.63f,4,.26f,.35f,.29f,.51f,.2f);
                }
            }
            if (bd.sign!=0) {
                Color.rgba8888ToColor(c,bd.sign);
                box(cx,4,v-.2f,3.8f,1.3f,.4f,c.r,c.g,c.b);
            }
            return;
        }
        if (bd.z0>510 && w>=48 && (bd.kind==D_INDUSTRIAL || bd.kind==D_AIRPORT)) {
            for (int i=-1;i<=1;i++) {
                float tx=cx+i*w*.26f;
                box(tx,3.4f,bd.z1*CELL+.15f,10,6.8f,.3f,.29f,.39f,.48f);
                box(tx,7.1f,bd.z1*CELL+1.4f,11,.44f,3,.9f,.51f,.12f);
                box(tx,4.3f,bd.z1*CELL+.32f,9,.88f,.08f,.58f,.8f,.82f);
            }
        }
        if (bd.kind==D_INDUSTRIAL && bd.sign!=0 && w==24 && d==16) {
            for (int i=-1; i<=1; i++) {
                box(cx+7*i,2.2f,bd.z0*CELL-.12f,5.8f,4.4f,.24f,.18f,.24f,.3f);
                box(cx+7*i,3.1f,bd.z0*CELL-.27f,5.2f,.8f,.08f,.4f,.65f,.76f);
            }
            box(cx,4.6f,bd.z0*CELL-1.4f,23,.28f,3,.96f,.47f,.09f);
        }
        laeden(bd);
        balkone(bd, tuer);
        if (bd.kind == D_INDUSTRIAL && nm == null && bd.sign == 0) halle(bd, cx, cz, w, d);
        // Dach-Aufbauten: Klimaanlagen, Wassertank, Antenne
        if (bd.kind != D_SUBURB && bd.kind != D_FOREST) {
            int n = 1 + (int) (hash(bd.x0, bd.z0, 31) * 3);
            for (int k = 0; k < n; k++) {
                float fx = (hash(bd.x0, bd.z0, 32 + k) < 0.5f ? -1 : 1) * 0.3f, fz = (hash(bd.x0, bd.z0, 40 + k) < 0.5f ? -1 : 1) * 0.3f;
                if (tw < 14) fx = fz = 0.28f;
                box(cx + fx * tw, h + 1.5f, cz + fz * td, 2.4f, 1.8f, 2.4f, 0.7f, 0.72f, 0.74f);
            }
            if (bd.kind == D_DOWNTOWN && h >= 33 && tw >= 14) {
                box(cx + tw * 0.38f, h + 4f, cz - td * 0.38f, 0.3f, 7f, 0.3f, 0.3f, 0.3f, 0.32f);
                box(cx + tw * 0.38f, h + 6.5f, cz - td * 0.38f, 2f, 0.2f, 0.2f, 0.3f, 0.3f, 0.32f);
            }
            if (bd.kind == D_RESIDENTIAL && hash(bd.x0, bd.z0, 50) < 0.45f) { // Wassertank
                box(cx, h + 2.4f, cz - td * 0.3f, 2.6f, 2.8f, 2.6f, 0.5f, 0.35f, 0.25f);
                box(cx, h + 4.1f, cz - td * 0.3f, 3f, 0.5f, 3f, 0.35f, 0.25f, 0.2f);
            }
        }
        if (bd.kind == D_INDUSTRIAL && h >= 11 && hash(bd.x0, bd.z0, 51) < 0.7f) {
            float chx = cx + w * 0.3f, chz = cz - d * 0.25f;
            box(chx, h + 7f, chz, 2.6f, 14f, 2.6f, 0.62f, 0.3f, 0.25f);
            box(chx, h + 13.2f, chz, 3f, 1.2f, 3f, 0.25f, 0.25f, 0.27f);
            box(chx, h + 11f, chz, 2.8f, 0.8f, 2.8f, 0.9f, 0.9f, 0.9f);
        }
        if (bd.kind == D_SUBURB) {
            box(cx + w * 0.25f, h + 3.6f, cz, 1.2f, 2.4f, 1.2f, 0.5f, 0.3f, 0.25f);
            if (tuer == null) box(cx, 1.2f, bd.z0 * CELL - 0.06f, 1.4f, 2.4f, 0.12f, 0.4f, 0.25f, 0.15f); // Haustuer
            if (city.tile(bd.x0 - 1, bd.z0) == LOT || city.tile(bd.x1, bd.z0) == LOT || city.tile(bd.x0, bd.z0 - 1) == LOT || city.tile(bd.x0, bd.z1) == LOT) fence(bd);
        }
        // Schild
        if (bd.sign != SIGN_NONE) {
            Color.rgba8888ToColor(c, bd.sign);
            float sz = bd.z0 * CELL - 0.3f;
            box(cx, 5.3f, sz, 7f, 1.6f, 0.5f, c.r, c.g, c.b);
            box(cx, 5.3f, sz - 0.1f, 6.2f, 0.5f, 0.35f, 1f, 1f, 1f);
            if (bd.sign == 0xffffffff) {
                box(cx, 5.3f, sz - 0.2f, 1.2f, 1.2f, 0.3f, 0.85f, 0.1f, 0.1f);
                box(cx, 5.3f, sz - 0.25f, 0.4f, 1.0f, 0.3f, 1f, 1f, 1f);
            }
        }
        // Markisen
        if (bd.kind == D_DOWNTOWN || bd.kind == D_RESIDENTIAL || bd.kind == D_BEACH)
            for (int dir = 0; dir < 4; dir++) {
                int n = faceCells(bd, dir);
                for (int s = 0; s < n; s += 2) {
                    if (!shopAt(bd, dir, s)) continue;
                    int len = Math.min(2, n - s);
                    float[] seg = segCenter(bd, dir, s, len);
                    float aw = len * CELL - 1.4f;
                    float hs = hash(bd.x0 + s, bd.z0 + dir, 60);
                    float[][] pal = {{0.85f, 0.2f, 0.2f}, {0.2f, 0.45f, 0.8f}, {0.2f, 0.65f, 0.35f}, {0.95f, 0.7f, 0.15f}, {0.8f, 0.3f, 0.65f}};
                    float[] q = pal[(int) (hs * pal.length) % pal.length];
                    float ox = dir == 2 ? 0.9f : dir == 3 ? -0.9f : 0, oz = dir == 0 ? 0.9f : dir == 1 ? -0.9f : 0;
                    boolean alongX = dir < 2;
                    box(seg[0] + ox, 3.1f, seg[1] + oz, alongX ? aw : 1.8f, 0.3f, alongX ? 1.8f : aw, q[0], q[1], q[2]);
                    box(seg[0] + ox * 1.9f, 2.85f, seg[1] + oz * 1.9f, alongX ? aw : 0.12f, 0.6f, alongX ? 0.12f : aw, q[0] * 0.8f, q[1] * 0.8f, q[2] * 0.8f);
                }
            }
    }

    private void fence(CityMap.Building bd) {
        float bx0 = ((bd.x0 - 1) / BL * BL + BO + 1 + 1) * CELL; // Innenflaeche des Blocks
        int ix = BO + 1 + 1 + ((bd.x0 - BO - 2) / BL) * BL, iz = BO + 1 + 1 + ((bd.z0 - BO - 2) / BL) * BL;
        float ax = ix * CELL, az = iz * CELL, bx = ax + 6 * CELL, bz = az + 6 * CELL;
        float fx0 = Math.max(ax, bd.x0 * CELL - 4), fx1 = Math.min(bx, bd.x1 * CELL + 4);
        float fz0 = Math.max(az, bd.z0 * CELL - 4), fz1 = Math.min(bz, bd.z1 * CELL + 4);
        col(0.92f, 0.9f, 0.85f);
        box((fx0 + fx1) / 2, 0.6f, fz1 - 0.1f, fx1 - fx0, 0.9f, 0.12f);
        box((fx0 + fx1) / 2, 0.6f, fz0 + 0.1f, fx1 - fx0, 0.9f, 0.12f);
        box(fx0 + 0.1f, 0.6f, (fz0 + fz1) / 2, 0.12f, 0.9f, fz1 - fz0);
        box(fx1 - 0.1f, 0.6f, (fz0 + fz1) / 2, 0.12f, 0.9f, fz1 - fz0);
    }

    private int faceCells(CityMap.Building bd, int dir) { return dir < 2 ? bd.x1 - bd.x0 : bd.z1 - bd.z0; }

    /** Mitte eines Fassadenabschnitts (ab Zelle s, len Zellen) knapp an der Wand. */
    private float[] segCenter(CityMap.Building bd, int dir, int s, int len) {
        float[] r = new float[2];
        if (dir < 2) {
            r[0] = (bd.x0 + s + len / 2f) * CELL;
            r[1] = dir == 0 ? bd.z1 * CELL : bd.z0 * CELL;
        } else {
            r[1] = (bd.z0 + s + len / 2f) * CELL;
            r[0] = dir == 2 ? bd.x1 * CELL : bd.x0 * CELL;
        }
        return r;
    }

    /** Hängt über dieser Haustür eine Markise? Dann gehört das Ladenschild davor statt dahinter. */
    public static boolean markise(CityMap city, ch.blockcity.innen.Tuer t) {
        CityMap.Building bd = t.haus;
        if (bd != null && bd.kind == D_RESIDENTIAL && bd.x0 > 520 && bd.z0 < 260 || bd != null && bd.kind == D_FOREST && bd.x0 > 520) return t.nz > 0;
        if (bd == null || bd.height < 6 || bd.kind != D_DOWNTOWN && bd.kind != D_RESIDENTIAL && bd.kind != D_BEACH) return false;
        int dir = t.nz < 0 ? 0 : t.nz > 0 ? 1 : t.nx < 0 ? 2 : 3;
        int s = (dir < 2 ? (int) Math.floor(t.x / CELL) - bd.x0 : (int) Math.floor(t.z / CELL) - bd.z0) & ~1;
        int nx = dir == 2 ? bd.x1 : dir == 3 ? bd.x0 - 1 : bd.x0 + s, nz = dir == 0 ? bd.z1 : dir == 1 ? bd.z0 - 1 : bd.z0 + s;
        return city.tile(nx, nz) == SIDEWALK && hash(nx, nz, 70 + dir) < 0.6f;
    }

    private boolean shopAt(CityMap.Building bd, int dir, int s) {
        if (bd.height < 6) return false;
        int nx, nz;
        switch (dir) {
            case 0: nx = bd.x0 + s; nz = bd.z1; break;
            case 1: nx = bd.x0 + s; nz = bd.z0 - 1; break;
            case 2: nx = bd.x1; nz = bd.z0 + s; break;
            default: nx = bd.x0 - 1; nz = bd.z0 + s; break;
        }
        return city.tile(nx, nz) == SIDEWALK && hash(nx, nz, 70 + dir) < 0.6f;
    }

    // ------------------------------------------------------------------ detail: Fenster (gemeinsames Material)

    private static final int BAND = 0, STREIFEN = 1, EINZEL = 2, VERSETZT = 3, GLASFRONT = 4;

    /** Jedes Haus bekommt eine von fünf Fassaden. */
    private int stil(CityMap.Building b) {
        float h = hash(b.x0, b.z0, 91);
        if (b.kind == D_DOWNTOWN) return b.height >= 27 ? h < .3f ? BAND : h < .65f ? STREIFEN : GLASFRONT : h < .25f ? BAND : h < .5f ? VERSETZT : h < .75f ? GLASFRONT : EINZEL;
        if (b.kind == D_RESIDENTIAL) return h < .2f ? BAND : h < .6f ? EINZEL : h < .8f ? VERSETZT : STREIFEN;
        if (b.kind == D_SUBURB) return b.height < 10 || h < .6f ? EINZEL : h < .8f ? BAND : VERSETZT;
        return h < .4f ? BAND : h < .7f ? VERSETZT : EINZEL;
    }

    private boolean dunkel, scheibeDunkel;

    private void licht(CityMap.Building bd, int s, int dir, float y) {
        float hv = hash(bd.x0 * 7 + s + dir * 3, (int) (y * 0.33f) + bd.z0 * 5, 90);
        scheibeDunkel = hv > .68f;
        if (scheibeDunkel) p.setColor(.11f, .15f, .22f, 1);
        else { float lit = hv < .45f ? 1f : .7f; p.setColor(lit, lit, lit, 1); }
    }

    private void scheibe(int dir, float fixed, float a0, float a1, float y0, float y1) {
        if (scheibeDunkel == dunkel) vface(dir, fixed, a0, a1, y0, y1);
    }

    /** Liegt dieses Stück Wand im Erdgeschoss hinter der Haustür? */
    private boolean anTuer(int dir, float a0, float a1, float y) {
        ch.blockcity.innen.Tuer t = tuer;
        if (t == null || y > 2.7f || dir != (t.nz < 0 ? 0 : t.nz > 0 ? 1 : t.nx < 0 ? 2 : 3)) return false;
        float m = dir < 2 ? t.x : t.z, r = t.breite / 2 + .25f;
        return a1 > m - r && a0 < m + r;
    }

    private void fenster(CityMap.Building bd, int stil, int dir, int s, int len, float a0, float a1, float fixed, float fy, float y1) {
        float m = (a0 + a1) / 2;
        if (stil == STREIFEN) { // Hohe Fensterstreifen, die über mehrere Stockwerke laufen
            for (float y = fy; y + 1.6f < y1 - .4f; ) {
                int st = 1;
                float t = hash(bd.x0 + s, (int) y + dir, 92);
                while (st < 2 + (int) (t * 3) && y + st * 3 + 1.6f < y1 - .4f) st++;
                float o = y + st * 3 - 1.3f;
                for (int q = 0; q < len; q++) {
                    float b = m + (q - (len - 1) / 2f) * Math.min(4.2f, (a1 - a0) * .55f);
                    if (anTuer(dir, b - .9f, b + .9f, y)) continue;
                    licht(bd, s + q * 5, dir, y);
                    scheibe(dir, fixed, b - .9f, b + .9f, y, o);
                }
                y += st * 3;
            }
            return;
        }
        for (float y = fy; y + 1.6f < y1 - 0.4f; y += 3f) {
            licht(bd, s, dir, y);
            if (stil == BAND) scheibe(dir, fixed, a0, a1, y, y + 1.4f);
            else if (stil == GLASFRONT) scheibe(dir, fixed, a0 - 1.1f, a1 + 1.1f, y - .3f, Math.min(y + 2.1f, y1 - .4f));
            else if (stil == VERSETZT) {
                int st = (int) (y * .34f);
                boolean links = ((st + s / 2) & 1) == 0;
                float br = (a1 - a0) * .58f, v0 = links ? a0 : a1 - br;
                if (anTuer(dir, v0, v0 + br, y)) v0 = links ? a1 - br : a0;
                if (!anTuer(dir, v0, v0 + br, y)) scheibe(dir, fixed, v0, v0 + br, y - .1f, y + 1.6f);
            } else for (int q = 0; q < len; q++) {
                float b = m + (q - (len - 1) / 2f) * Math.min(4.6f, (a1 - a0) * .6f);
                if (!anTuer(dir, b - 1.1f, b + 1.1f, y)) scheibe(dir, fixed, b - .85f, b + .85f, y, y + 1.5f);
            }
        }
    }

    /** Fensterläden und Rahmen: eine breitere Fläche hinter jedem Einzelfenster. */
    private void laeden(CityMap.Building bd) {
        if (bd.kind == D_INDUSTRIAL || stil(bd) != EINZEL || bd.height > 14 || ch.blockcity.ui.Settings.quality <= 0) return;
        int[] f = {0x3f6b4a, 0x7c3b32, 0x3d5877, 0xeee9dc, 0xeee9dc, 0x6a5138};
        int farbe = f[(int) (hash(bd.x0, bd.z0, 93) * f.length) % f.length];
        float br = farbe == 0xeee9dc ? 1.05f : 1.45f, r = farbe == 0xeee9dc ? .2f : 0;
        rgb(farbe, 1);
        for (int dir = 0; dir < 4; dir++) {
            float fixed = dir == 0 ? bd.z1 * CELL + .04f : dir == 1 ? bd.z0 * CELL - .04f : dir == 2 ? bd.x1 * CELL + .04f : bd.x0 * CELL - .04f;
            int n = faceCells(bd, dir);
            for (int s = 0; s < n; s += 2) {
                int len = Math.min(2, n - s);
                float[] seg = segCenter(bd, dir, s, len);
                float m = dir < 2 ? seg[0] : seg[1], weit = len * CELL - 2.6f;
                for (float y = shopAt(bd, dir, s) ? 3.6f : 1f; y + 1.6f < bd.height - .4f; y += 3)
                    for (int q = 0; q < len; q++) {
                        float b = m + (q - (len - 1) / 2f) * Math.min(4.6f, weit * .6f);
                        if (!anTuer(dir, b - 1.1f, b + 1.1f, y)) vface(dir, fixed, b - br, b + br, y - r, y + 1.5f + r);
                    }
            }
        }
    }

    /** Balkone an Wohnhäusern, immer auf der Seite der Haustür. */
    private void balkone(CityMap.Building bd, ch.blockcity.innen.Tuer t) {
        if (t == null || bd.kind != D_RESIDENTIAL || bd.height < 9 || bd.height > 26 || hash(bd.x0, bd.z0, 94) > .55f || ch.blockcity.ui.Settings.quality <= 0) return;
        int dir = t.nz < 0 ? 0 : t.nz > 0 ? 1 : t.nx < 0 ? 2 : 3;
        float a = hash(bd.x0, bd.z0, 95);
        for (int s = 0; s + 1 < faceCells(bd, dir); s += 2) {
            float[] seg = segCenter(bd, dir, s, 2);
            float ox = dir == 2 ? .8f : dir == 3 ? -.8f : 0, oz = dir == 0 ? .8f : dir == 1 ? -.8f : 0;
            for (float y = 6.6f; y + 2.6f < bd.height; y += 3) {
                if (a < .5f) col(.86f, .85f, .81f); else col(.4f, .43f, .47f);
                balkon(seg[0] + ox, y, seg[1] + oz, dir < 2 ? 5f : 1.6f, .95f, dir < 2 ? 1.6f : 5f);
            }
        }
    }

    /** Geschlossene Brüstung, von unten sichtbar. */
    private void balkon(float cx, float y, float cz, float w, float h, float d) {
        boxNB(cx, y + h / 2, cz, w, h, d);
        p.rect(cx - w / 2, y, cz - d / 2, cx + w / 2, y, cz - d / 2, cx + w / 2, y, cz + d / 2, cx - w / 2, y, cz + d / 2, 0, -1, 0);
    }

    /** Hallen: Farbstreifen rundum und Rolltore, dazu Oberlichter in windows(). */
    private void halle(CityMap.Building bd, float cx, float cz, float w, float d) {
        int[] f = {0xd9822b, 0x2f6f9f, 0xb8413a, 0x4c8a5b, 0xd8c04a};
        rgb(f[(int) (hash(bd.x0, bd.z0, 96) * f.length) % f.length], .95f);
        float h = bd.height, x0 = bd.x0 * CELL, x1 = bd.x1 * CELL, z0 = bd.z0 * CELL, z1 = bd.z1 * CELL, y = h - .9f;
        vface(0, z1 + .05f, x0, x1, y, y + .5f); vface(1, z0 - .05f, x0, x1, y, y + .5f);
        vface(2, x1 + .05f, z0, z1, y, y + .5f); vface(3, x0 - .05f, z0, z1, y, y + .5f);
        if (h < 6) return;
        for (int dir = 0; dir < 4; dir++) {
            int n = faceCells(bd, dir);
            for (int s = 1; s < n; s += 3) {
                float[] seg = segCenter(bd, dir, s, 1);
                float a = dir < 2 ? seg[0] : seg[1], fest = (dir < 2 ? seg[1] : seg[0]) + ((dir & 1) == 0 ? .06f : -.06f);
                if (anTuer(dir, a - 3.2f, a + 3.2f, 0)) continue;
                rgb(0x8f979c, .9f); vface(dir, fest, a - 2.6f, a + 2.6f, .05f, 4.2f);
                rgb(0x6d757b, .9f); vface(dir, fest + ((dir & 1) == 0 ? .03f : -.03f), a - 2.4f, a + 2.4f, 1.6f, 1.9f);
            }
        }
    }

    private void windows(CityMap.Building bd) {
        if (inseln.eigen(bd)) { return; }
        String nm = bd.name;
        scheibeDunkel = false;
        float w = (bd.x1 - bd.x0) * CELL, d = (bd.z1 - bd.z0) * CELL;
        float cx = bd.x0 * CELL + w / 2, cz = bd.z0 * CELL + d / 2;
        if (nm != null) {
            if (nm.equals("Fernsehturm")) {
                p.setColor(1, 1, 1, 1);
                for (int dir = 0; dir < 4; dir++) {
                    float f = dir == 0 ? cz + 6.55f : dir == 1 ? cz - 6.55f : dir == 2 ? cx + 6.55f : cx - 6.55f;
                    float a = dir < 2 ? cx : cz;
                    scheibe(dir, f, a - 5.5f, a + 5.5f, 100.6f, 103.4f);
                }
                return;
            }
            if (nm.equals("Stadion") || nm.equals("Crane") || nm.equals("Ship") || nm.equals("Container") || nm.equals("Rock")) return;
        }
        if (bd.kind == D_INDUSTRIAL) { // Oberlichter
            if (bd.height < 5 || "Silo".equals(nm)) return;
            for (int dir = 0; dir < 4; dir++) {
                float f = dir == 0 ? cz + d / 2 + .06f : dir == 1 ? cz - d / 2 - .06f : dir == 2 ? cx + w / 2 + .06f : cx - w / 2 - .06f;
                float a = dir < 2 ? cx : cz, b = (dir < 2 ? w : d) / 2 - 1.5f;
                for (int k = -1; k <= 1; k++) { licht(bd, k + 1, dir, 1); scheibe(dir, f, a + k * b * .68f - b * .3f, a + k * b * .68f + b * .3f, bd.height - 2.9f, bd.height - 1.4f); }
            }
            return;
        }
        if (altstadt(bd) || bd.kind==D_FOREST && bd.x0>520 && !"Rock".equals(nm)) {
            p.setColor(.85f,.9f,1,1);
            for (int dir=0;dir<4;dir++) {
                float f=dir==0 ? cz+d/2+.06f : dir==1 ? cz-d/2-.06f : dir==2 ? cx+w/2+.06f : cx-w/2-.06f;
                float a=dir<2?cx:cz, breite=dir<2?w:d;
                for (float x=a-breite/2+2.5f;x<a+breite/2-1;x+=4)
                    for(float y=dir==1?4:1;y<bd.height-1.5f;y+=3) { licht(bd,(int)x,dir,y); scheibe(dir,f,x-1,x+1,y,y+1.6f); }
            }
            return;
        }
        float[][] tiers = tiers(bd, w, d);
        int stil = stil(bd);
        haus(bd);
        for (int k = 0; k < tiers.length; k++) {
            float inset = tiers[k][0], y0 = tiers[k][1], y1 = tiers[k][2];
            for (int dir = 0; dir < 4; dir++) {
                int n = faceCells(bd, dir);
                float off = 0.07f;
                for (int s = 0; s < n; s += 2) {
                    int len = Math.min(2, n - s);
                    float[] seg = segCenter(bd, dir, s, len);
                    float a0, a1, fixed;
                    float half = len * CELL / 2f;
                    if (dir < 2) { a0 = seg[0] - half + 1.3f; a1 = seg[0] + half - 1.3f; fixed = (dir == 0 ? bd.z1 * CELL - inset + off : bd.z0 * CELL + inset - off); }
                    else { a0 = seg[1] - half + 1.3f; a1 = seg[1] + half - 1.3f; fixed = (dir == 2 ? bd.x1 * CELL - inset + off : bd.x0 * CELL + inset - off); }
                    if (inset > 0) { // schmaler bei Ruecksprung
                        if (dir < 2) { a0 = Math.max(a0, bd.x0 * CELL + inset + 1); a1 = Math.min(a1, bd.x1 * CELL - inset - 1); }
                        else { a0 = Math.max(a0, bd.z0 * CELL + inset + 1); a1 = Math.min(a1, bd.z1 * CELL - inset - 1); }
                        if (a1 - a0 < 1.5f) continue;
                    }
                    boolean shop = k == 0 && shopAt(bd, dir, s);
                    if (shop) {
                        scheibeDunkel = false;
                        float lit = hash(bd.x0 + s, bd.z0 + dir, 80) < 0.7f ? 1f : 0.5f;
                        p.setColor(0.55f * lit + 0.3f, 0.7f * lit + 0.2f, 0.85f, 1);
                        scheibe(dir, fixed, a0 + 0.3f, a1 - 0.3f, 0.5f, 2.6f);
                    }
                    fenster(bd, stil, dir, s, len, a0, a1, fixed, (k == 0) ? (shop ? 3.6f : 1.0f) : y0 + 1f, y1);
                }
            }
        }
    }

    // ------------------------------------------------------------------ detail: leuchtende Teile (Lampen)

    private void lamps(int x, int z) {
        byte t = city.tiles[idx(x, z)];
        float wx = x * CELL, wz = z * CELL;
        if (t == SIDEWALK) {
            if (Mobiliar.art(city, x, z, mob) != Mobiliar.LATERNE) return;
            p.setColor(1f, 0.95f, 0.75f, 1);
            box(mob[0] + mob[2] * .5f, 6.3f, mob[1] + mob[3] * .5f, mob[2] != 0 ? 0.5f : 1.0f, 0.3f, mob[3] != 0 ? 0.5f : 1.0f);
        } else if (t == ROAD && isIntersection(x, z)) {
            for (int dx = -1; dx <= 1; dx += 2)
                for (int dz = -1; dz <= 1; dz += 2) {
                    if (city.tile(x + dx, z + dz) != SIDEWALK) continue;
                    float px = dx > 0 ? wx + CELL + 0.6f : wx - 0.6f, pz = dz > 0 ? wz + CELL + 0.6f : wz - 0.6f;
                    if (dx * dz > 0) p.setColor(1f, 0.15f, 0.1f, 1); else p.setColor(0.2f, 1f, 0.3f, 1);
                    box(px - dx * 0.35f, 5.2f, pz - dz * 0.35f, 0.3f, 0.3f, 0.3f);
                }
        }
    }

    private void glow(CityMap.Building bd) {
        if (inseln.eigen(bd)) { return; }
        String nm = bd.name;
        float w = (bd.x1 - bd.x0) * CELL, d = (bd.z1 - bd.z0) * CELL;
        float cx = bd.x0 * CELL + w / 2, cz = bd.z0 * CELL + d / 2;
        p.setColor(1f, 0.95f, 0.8f, 1);
        if ("Stadion".equals(nm)) {
            for (int a = -1; a <= 1; a += 2) for (int b = -1; b <= 1; b += 2)
                box(cx + a * (w / 2 + 1.2f), 22.5f, cz + b * (d / 2 + 1.2f), 3.2f, 1.6f, 3.2f);
        } else if ("Fernsehturm".equals(nm)) {
            p.setColor(1f, 0.1f, 0.1f, 1);
            box(cx, 150.8f, cz, 1.1f, 1.6f, 1.1f);
        } else if ("Crane".equals(nm)) {
            p.setColor(1f, 0.3f, 0.2f, 1);
            box(cx, 26.2f, cz + 26, 0.8f, 0.8f, 0.8f);
        } else if (nm == null || !(nm.equals("Ship") || nm.equals("Container") || nm.equals("Rock"))) {
            if (bd.kind == D_DOWNTOWN && bd.height >= 33) {
                p.setColor(1f, 0.15f, 0.1f, 1);
                float[][] tiers = tiers(bd, w, d);
                float tw = w - 2 * tiers[tiers.length - 1][0];
                box(cx + tw * 0.38f, bd.height + 7.8f, cz - (d - 2 * tiers[tiers.length - 1][0]) * 0.38f, 0.6f, 0.6f, 0.6f);
            }
            if (bd.sign != SIGN_NONE) { // Leuchtleiste unter dem Schild
                p.setColor(1f, 0.95f, 0.85f, 1);
                box(cx, 4.35f, bd.z0 * CELL - 0.3f, 6.4f, 0.12f, 0.2f);
            }
        }
    }

    @Override
    public void dispose() {
        for (Model m : models) if (m != null) m.dispose();
        for (Model m : detailModels) if (m != null) m.dispose();
        for (Model m : farModels) if (m != null) m.dispose();
        if (seaModel != null) seaModel.dispose();
    }
}
