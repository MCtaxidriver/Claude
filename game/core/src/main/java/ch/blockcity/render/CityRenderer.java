package ch.blockcity.render;

import ch.blockcity.city.CityMap;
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
    private final Color dayWin = new Color(0.2f, 0.27f, 0.42f, 1), nightWin = new Color(1f, 0.82f, 0.45f, 1);
    public float lodDistance = 190f;
    public long lastBuildNanos, maxBuildNanos;
    private MeshPartBuilder p;

    public CityRenderer(CityMap city) {
        this.city = city;
        float pad = 34f;
        for (int cz = 0; cz < CHUNKS; cz++)
            for (int cx = 0; cx < CHUNKS; cx++) {
                float maxH = 1;
                for (int z = cz * CHUNK; z < (cz + 1) * CHUNK; z++)
                    for (int x = cx * CHUNK; x < (cx + 1) * CHUNK; x++) maxH = Math.max(maxH, city.height[idx(x, z)]);
                bounds[cz * CHUNKS + cx] = new BoundingBox(
                        new Vector3(cx * CHUNK * CELL - pad, -1, cz * CHUNK * CELL - pad),
                        new Vector3((cx + 1) * CHUNK * CELL + pad, maxH + 14, (cz + 1) * CHUNK * CELL + pad));
            }
        for (CityMap.Building bd : city.buildings)
            if ("Fernsehturm".equals(bd.name)) bounds[(bd.z0 / CHUNK) * CHUNKS + bd.x0 / CHUNK].max.y = 165;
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

    public void render(RenderContext ctx) {
        int built = 0;
        // Nach dem Start nur 1 Chunk-Build pro Frame (vermeidet Ruckler auf dem Handy)
        int maxBuilds = ++frameNo < 120 ? 4 : 1;
        float vd = ctx.viewDistance + CHUNK * CELL;
        float lod = Math.min(lodDistance, ctx.viewDistance * 0.75f);
        for (int i = 0; i < models.length; i++) {
            BoundingBox b = bounds[i];
            b.getCenter(center);
            float dx = center.x - ctx.cam.position.x, dz = center.z - ctx.cam.position.z;
            float d2 = dx * dx + dz * dz;
            if (d2 > vd * vd) continue;
            if (!ctx.cam.frustum.boundsInFrustum(b)) continue;
            if (instances[i] == null) {
                if (built >= maxBuilds) continue;
                build(i % CHUNKS, i / CHUNKS);
                built++;
            }
            ctx.batch.render(instances[i], ctx.env);
            float l = lod + CHUNK * CELL * 0.5f;
            if (d2 < l * l) {
                if (details[i] == null) {
                    if (built >= maxBuilds) continue;
                    buildDetail(i % CHUNKS, i / CHUNKS);
                    built++;
                }
                ctx.batch.render(details[i], ctx.env);
            }
        }
    }

    // ------------------------------------------------------------------ build

    private void build(int chX, int chZ) {
        long t0 = System.nanoTime();
        int i = chZ * CHUNKS + chX;
        mb.begin();
        p = mb.part("c", GL20.GL_TRIANGLES, Usage.Position | Usage.Normal | Usage.ColorPacked, material);
        int x0 = chX * CHUNK, z0 = chZ * CHUNK;
        for (int z = z0; z < z0 + CHUNK; z++)
            for (int x = x0; x < x0 + CHUNK; x++) ground(x, z);
        for (CityMap.Building bd : city.buildings) {
            if (!inChunk(bd, x0, z0)) continue;
            shell(bd);
        }
        models[i] = mb.end();
        instances[i] = new ModelInstance(models[i]);
        lastBuildNanos = System.nanoTime() - t0;
        maxBuildNanos = Math.max(maxBuildNanos, lastBuildNanos);
        if (lastBuildNanos > 25_000_000L) Gdx.app.log("CityRenderer", "slow chunk build " + lastBuildNanos / 1_000_000 + " ms");
    }

    private void buildDetail(int chX, int chZ) {
        long t0 = System.nanoTime();
        int i = chZ * CHUNKS + chX;
        int x0 = chX * CHUNK, z0 = chZ * CHUNK;
        int attr = Usage.Position | Usage.Normal | Usage.ColorPacked;
        mb.begin();
        p = mb.part("props", GL20.GL_TRIANGLES, attr, propMat);
        for (int z = z0; z < z0 + CHUNK; z++) for (int x = x0; x < x0 + CHUNK; x++) groundProps(x, z);
        for (CityMap.Building bd : city.buildings) if (inChunk(bd, x0, z0)) buildingProps(bd);
        p = mb.part("win", GL20.GL_TRIANGLES, attr, windowMat);
        for (CityMap.Building bd : city.buildings) if (inChunk(bd, x0, z0)) windows(bd);
        p = mb.part("lamp", GL20.GL_TRIANGLES, attr, lampMat);
        for (int z = z0; z < z0 + CHUNK; z++) for (int x = x0; x < x0 + CHUNK; x++) lamps(x, z);
        for (CityMap.Building bd : city.buildings) if (inChunk(bd, x0, z0)) glow(bd);
        detailModels[i] = mb.end();
        ModelInstance inst = new ModelInstance(detailModels[i]);
        for (Node n : inst.nodes)
            for (NodePart np : n.parts) {
                if ("win".equals(np.material.id)) np.material = windowMat;
                else if ("lamp".equals(np.material.id)) np.material = lampMat;
            }
        details[i] = inst;
        lastBuildNanos = System.nanoTime() - t0;
        maxBuildNanos = Math.max(maxBuildNanos, lastBuildNanos);
        if (lastBuildNanos > 25_000_000L) Gdx.app.log("CityRenderer", "slow chunk build " + lastBuildNanos / 1_000_000 + " ms");
    }

    private static boolean inChunk(CityMap.Building bd, int x0, int z0) {
        return bd.x0 >= x0 && bd.x0 < x0 + CHUNK && bd.z0 >= z0 && bd.z0 < z0 + CHUNK;
    }

    // ------------------------------------------------------------------ helpers

    private static float hash(int a, int b, int s) {
        int h = a * 374761393 + b * 668265263 + s * 1442695041;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xffff) / 65535f;
    }

    private float noise(int x, int z) { return hash(x, z, 1) * 0.04f * 6.38f; }

    private void col(float r, float g, float b) { p.setColor(r, g, b, 1); }

    private void box(float cx, float cy, float cz, float w, float h, float d) {
        BoxShapeBuilder.build(p, cx, cy, cz, w, h, d);
    }

    private void box(float cx, float cy, float cz, float w, float h, float d, float r, float g, float b) {
        p.setColor(r, g, b, 1);
        BoxShapeBuilder.build(p, cx, cy, cz, w, h, d);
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

    private void flat(float x0, float z0, float x1, float z1, float y) {
        p.rect(x0, y, z1, x1, y, z1, x1, y, z0, x0, y, z0, 0, 1, 0);
    }

    // ------------------------------------------------------------------ base: Boden

    private float tileY(byte t) {
        switch (t) {
            case SIDEWALK: return 0.12f;
            case PLAZA: return 0.05f;
            case WATER: return -0.6f;
            case BEACH: return 0.02f;
            case LOT: return 0.08f;
            case BUILDING: return 0.05f;
            default: return 0f;
        }
    }

    private void ground(int x, int z) {
        byte t = city.tiles[idx(x, z)];
        float n = noise(x, z);
        float y = tileY(t);
        switch (t) {
            case ROAD: c.set(0.22f + n, 0.22f + n, 0.24f + n, 1); break;
            case SIDEWALK: c.set(0.62f + n, 0.62f + n, 0.6f + n, 1); break;
            case PLAZA: c.set(0.66f + n, 0.6f + n, 0.5f + n, 1); break;
            case PARK: case TREE: c.set(0.3f + n, 0.6f + n, 0.25f, 1); break;
            case WATER: c.set(0.15f, 0.4f + n, 0.7f + n, 1); break;
            case BEACH: c.set(0.93f + n, 0.85f + n, 0.6f, 1); break;
            case RUNWAY: c.set(0.18f + n, 0.18f + n, 0.2f, 1); break;
            case LOT: c.set(0.45f + n, 0.55f + n, 0.38f, 1); break;
            case BUILDING: c.set(0.4f, 0.4f, 0.4f, 1); break;
            default: c.set(0.35f + n, 0.58f + n, 0.3f, 1);
        }
        p.setColor(c);
        float wx = x * CELL, wz = z * CELL;
        p.rect(wx, y, wz + CELL, wx + CELL, y, wz + CELL, wx + CELL, y, wz, wx, y, wz, 0, 1, 0);
        if (t != WATER) { // Uferkante
            p.setColor(0.42f, 0.4f, 0.38f, 1);
            if (city.tile(x, z + 1) == WATER) vface(0, wz + CELL, wx, wx + CELL, -0.6f, y);
            if (city.tile(x, z - 1) == WATER) vface(1, wz, wx, wx + CELL, -0.6f, y);
            if (city.tile(x + 1, z) == WATER) vface(2, wx + CELL, wz, wz + CELL, -0.6f, y);
            if (city.tile(x - 1, z) == WATER) vface(3, wx, wz, wz + CELL, -0.6f, y);
        }
        if (t == ROAD) {
            boolean horiz = city.tile(x - 1, z) == ROAD && city.tile(x + 1, z) == ROAD && city.tile(x, z - 1) != ROAD;
            boolean vert = city.tile(x, z - 1) == ROAD && city.tile(x, z + 1) == ROAD && city.tile(x - 1, z) != ROAD;
            p.setColor(0.95f, 0.85f, 0.2f, 1);
            float yy = 0.02f;
            if (horiz) p.rect(wx + 1, yy, wz + CELL / 2 + 0.1f, wx + 5, yy, wz + CELL / 2 + 0.1f, wx + 5, yy, wz + CELL / 2 - 0.1f, wx + 1, yy, wz + CELL / 2 - 0.1f, 0, 1, 0);
            if (vert) p.rect(wx + CELL / 2 - 0.1f, yy, wz + 5, wx + CELL / 2 + 0.1f, yy, wz + 5, wx + CELL / 2 + 0.1f, yy, wz + 1, wx + CELL / 2 - 0.1f, yy, wz + 1, 0, 1, 0);
        }
        if (t == TREE) {
            float cx = wx + CELL / 2, cz = wz + CELL / 2;
            float v = hash(x, z, 5);
            p.setColor(0.4f, 0.27f, 0.15f, 1);
            BoxShapeBuilder.build(p, cx, 1.5f, cz, 0.6f, 3f, 0.6f);
            p.setColor(0.18f + n, 0.45f + n * 2, 0.15f, 1);
            BoxShapeBuilder.build(p, cx, 4.2f, cz, 3.2f + v, 2.8f, 3.2f + v);
            p.setColor(0.22f + n, 0.52f + n * 2, 0.17f, 1);
            BoxShapeBuilder.build(p, cx, 6.0f, cz, 2.0f, 1.6f, 2.0f);
        }
    }

    // ------------------------------------------------------------------ base: Gebaeude-Koerper

    private static final int SIGN_NONE = 0;

    private void shell(CityMap.Building bd) {
        Color.rgba8888ToColor(c, bd.color);
        float w = (bd.x1 - bd.x0) * CELL, d = (bd.z1 - bd.z0) * CELL;
        float cx = bd.x0 * CELL + w / 2, cz = bd.z0 * CELL + d / 2;
        String nm = bd.name;
        if (nm != null) {
            switch (nm) {
                case "Stadion": stadium(bd, cx, cz, w, d); return;
                case "Fernsehturm": tvTower(cx, cz); return;
                case "Crane": crane(cx, cz); return;
                case "Ship": ship(bd, cx, cz, w, d); return;
                case "Container": containers(bd, cx, cz, w, d); return;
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
            BoxShapeBuilder.build(p, cx, (y0 + y1) / 2, cz, tw, y1 - y0, td);
            p.setColor(cr * 0.7f, cg * 0.7f, cb * 0.7f, 1);
            BoxShapeBuilder.build(p, cx, y1 + 0.3f, cz, tw - 0.6f, 0.6f, td - 0.6f);
        }
        if (bd.kind == D_SUBURB) { // Satteldach aus Stufen
            float h = bd.height;
            float r = 0.55f + hash(bd.x0, bd.z0, 7) * 0.2f;
            p.setColor(r, r * 0.45f, r * 0.35f, 1);
            BoxShapeBuilder.build(p, cx, h + 0.9f, cz, w + 1.2f, 1.2f, d + 1.2f);
            BoxShapeBuilder.build(p, cx, h + 1.9f, cz, w - 2f, 1.0f, d - 2f);
            BoxShapeBuilder.build(p, cx, h + 2.8f, cz, w - 5f, 0.9f, d - 5f);
        }
    }

    /** Stufenplan: {inset, y0, y1}. Wolkenkratzer bekommen Rücksprünge; Obergeschoss bleibt gross genug fuer Heli-Pads. */
    private float[][] tiers(CityMap.Building bd, float w, float d) {
        float h = bd.height;
        if (bd.kind == D_DOWNTOWN && h >= 45 && Math.min(w, d) >= 24)
            return new float[][]{{0, 0, snap(h * 0.45f)}, {2.5f, snap(h * 0.45f), snap(h * 0.78f)}, {5f, snap(h * 0.78f), h}};
        if (bd.kind == D_DOWNTOWN && h >= 27 && Math.min(w, d) >= 24)
            return new float[][]{{0, 0, snap(h * 0.65f)}, {3f, snap(h * 0.65f), h}};
        return new float[][]{{0, 0, h}};
    }

    private static float snap(float v) { return Math.max(3f, Math.round(v / 3f) * 3f); }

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
        return city.tile(x, z) == ROAD && city.tile(x - 1, z) == ROAD && city.tile(x + 1, z) == ROAD
                && city.tile(x, z - 1) == ROAD && city.tile(x, z + 1) == ROAD;
    }

    private void groundProps(int x, int z) {
        byte t = city.tiles[idx(x, z)];
        float wx = x * CELL, wz = z * CELL;
        switch (t) {
            case SIDEWALK: {
                p.setColor(0.8f, 0.8f, 0.78f, 1); // Randstein-Streifen zur Strasse
                if (city.tile(x, z + 1) == ROAD) vface(0, wz + CELL, wx, wx + CELL, 0, 0.12f);
                if (city.tile(x, z - 1) == ROAD) vface(1, wz, wx, wx + CELL, 0, 0.12f);
                if (city.tile(x + 1, z) == ROAD) vface(2, wx + CELL, wz, wz + CELL, 0, 0.12f);
                if (city.tile(x - 1, z) == ROAD) vface(3, wx, wz, wz + CELL, 0, 0.12f);
                if (x >= BO + 1 && z >= BO + 1) {
                    int lx = (x - BO - 1) % BL, lz = (z - BO - 1) % BL;
                    if (lx < 8 && lz < 8 && (lz == 0 || lz == 7) && lx == 3 && hash(x, z, 3) > 0.55f)
                        bench(wx + 4, lz == 0 ? wz + 6.6f : wz + 1.4f, true);
                    if (lx < 8 && lz < 8 && (lx == 0 || lx == 7) && lz == 3 && hash(x, z, 4) > 0.55f)
                        bench(lx == 0 ? wx + 6.6f : wx + 1.4f, wz + 4, false);
                    if (lx < 8 && lz < 8) {
                        if ((lz == 0 || lz == 7) && (lx == 2 || lx == 5)) box(wx + 4, 3.1f, lz == 0 ? wz + 0.8f : wz + CELL - 0.8f, 0.2f, 6.2f, 0.2f, 0.18f, 0.18f, 0.2f);
                        else if ((lx == 0 || lx == 7) && (lz == 2 || lz == 5)) box(lx == 0 ? wx + 0.8f : wx + CELL - 0.8f, 3.1f, wz + 4, 0.2f, 6.2f, 0.2f, 0.18f, 0.18f, 0.2f);
                    }
                    if (lx < 8 && lz < 8 && (lx == 6 || lx == 1) && (lz == 6 || lz == 1) && hash(x, z, 6) > 0.8f)
                        bush(wx + 4, wz + 4, hash(x, z, 8));
                }
                // Hydrant-aehnlicher Poller selten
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
            case BEACH: {
                float h = hash(x, z, 19);
                if (z > BEACH_Z0 + 1) {
                    if (h < 0.035f) palm(wx + 1 + h * 100, wz + 1 + hash(x, z, 20) * 6, h);
                    else if (h < 0.06f) umbrella(wx + 1 + hash(x, z, 21) * 6, wz + 1 + hash(x, z, 22) * 6, h);
                }
                break;
            }
            default: break;
        }
    }

    private static final int BEACH_Z0 = SIZE - 34;

    private void bench(float x, float z, boolean alongX) {
        float w = alongX ? 1.9f : 0.55f, d = alongX ? 0.55f : 1.9f;
        box(x, 0.65f, z, w, 0.12f, d, 0.5f, 0.33f, 0.18f);
        if (alongX) { box(x, 1.0f, z + (z % CELL > 4 ? 0.22f : -0.22f), w, 0.5f, 0.1f); box(x - 0.8f, 0.3f, z, 0.1f, 0.6f, d); box(x + 0.8f, 0.3f, z, 0.1f, 0.6f, d); }
        else { box(x + (x % CELL > 4 ? 0.22f : -0.22f), 1.0f, z, 0.1f, 0.5f, d); box(x, 0.3f, z - 0.8f, w, 0.6f, 0.1f); box(x, 0.3f, z + 0.8f, w, 0.6f, 0.1f); }
    }

    private void bush(float x, float z, float h) {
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
        String nm = bd.name;
        float w = (bd.x1 - bd.x0) * CELL, d = (bd.z1 - bd.z0) * CELL;
        float cx = bd.x0 * CELL + w / 2, cz = bd.z0 * CELL + d / 2;
        if (nm != null && (nm.equals("Stadion") || nm.equals("Fernsehturm") || nm.equals("Crane") || nm.equals("Ship") || nm.equals("Container"))) {
            if (nm.equals("Stadion"))
                for (int a = -1; a <= 1; a += 2) for (int b = -1; b <= 1; b += 2)
                    box(cx + a * (w / 2 + 1.2f), 11f, cz + b * (d / 2 + 1.2f), 1.1f, 22f, 1.1f, 0.5f, 0.5f, 0.55f);
            return;
        }
        float h = bd.height;
        float[][] tiers = tiers(bd, w, d);
        float[] top = tiers[tiers.length - 1];
        float tw = w - 2 * top[0], td = d - 2 * top[0];
        // Dach-Aufbauten: Klimaanlagen, Wassertank, Antenne
        if (bd.kind != D_SUBURB) {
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
                box(cx - tw * 0.25f, h + 2.4f, cz + td * 0.25f, 2.6f, 2.8f, 2.6f, 0.5f, 0.35f, 0.25f);
                box(cx - tw * 0.25f, h + 4.1f, cz + td * 0.25f, 3f, 0.5f, 3f, 0.35f, 0.25f, 0.2f);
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
            box(cx, 1.2f, bd.z0 * CELL - 0.06f, 1.4f, 2.4f, 0.12f, 0.4f, 0.25f, 0.15f); // Haustuer
            fence(bd);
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

    private void windows(CityMap.Building bd) {
        String nm = bd.name;
        float w = (bd.x1 - bd.x0) * CELL, d = (bd.z1 - bd.z0) * CELL;
        float cx = bd.x0 * CELL + w / 2, cz = bd.z0 * CELL + d / 2;
        if (nm != null) {
            if (nm.equals("Fernsehturm")) {
                p.setColor(1, 1, 1, 1);
                for (int dir = 0; dir < 4; dir++) {
                    float f = dir == 0 ? cz + 6.55f : dir == 1 ? cz - 6.55f : dir == 2 ? cx + 6.55f : cx - 6.55f;
                    float a = dir < 2 ? cx : cz;
                    vface(dir, f, a - 5.5f, a + 5.5f, 100.6f, 103.4f);
                }
                return;
            }
            if (nm.equals("Stadion") || nm.equals("Crane") || nm.equals("Ship") || nm.equals("Container")) return;
        }
        if (bd.kind == D_INDUSTRIAL) return;
        float[][] tiers = tiers(bd, w, d);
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
                        float lit = hash(bd.x0 + s, bd.z0 + dir, 80) < 0.7f ? 1f : 0.5f;
                        p.setColor(0.55f * lit + 0.3f, 0.7f * lit + 0.2f, 0.85f, 1);
                        vface(dir, fixed, a0 + 0.3f, a1 - 0.3f, 0.5f, 2.6f);
                    }
                    float fy = (k == 0) ? (shop ? 3.6f : 1.0f) : y0 + 1f;
                    for (float y = fy; y + 1.6f < y1 - 0.4f; y += 3f) {
                        float hv = hash(bd.x0 * 7 + s + dir * 3, (int) (y * 0.33f) + bd.z0 * 5, 90);
                        float lit = hv < 0.45f ? 1f : (hv < 0.8f ? 0.55f : 0.25f);
                        p.setColor(lit, lit, lit, 1);
                        vface(dir, fixed, a0, a1, y, y + 1.4f);
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ detail: leuchtende Teile (Lampen)

    private void lamps(int x, int z) {
        byte t = city.tiles[idx(x, z)];
        float wx = x * CELL, wz = z * CELL;
        if (t == SIDEWALK && x >= BO + 1 && z >= BO + 1) {
            int lx = (x - BO - 1) % BL, lz = (z - BO - 1) % BL;
            if (lx >= 8 || lz >= 8) return;
            float px = -1, pz = -1, hx = 0, hz = 0;
            if ((lz == 0 || lz == 7) && (lx == 2 || lx == 5)) {
                px = wx + 4; pz = lz == 0 ? wz + 0.8f : wz + CELL - 0.8f; hz = lz == 0 ? -0.5f : 0.5f;
            } else if ((lx == 0 || lx == 7) && (lz == 2 || lz == 5)) {
                pz = wz + 4; px = lx == 0 ? wx + 0.8f : wx + CELL - 0.8f; hx = lx == 0 ? -0.5f : 0.5f;
            }
            if (px < 0) return;
            p.setColor(1f, 0.95f, 0.75f, 1);
            box(px + hx, 6.3f, pz + hz, hx != 0 ? 0.5f : 1.0f, 0.3f, hz != 0 ? 0.5f : 1.0f);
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
        } else if (nm == null || !(nm.equals("Ship") || nm.equals("Container"))) {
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
    }
}
