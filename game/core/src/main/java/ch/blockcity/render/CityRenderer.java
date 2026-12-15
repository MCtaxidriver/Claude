package ch.blockcity.render;

import ch.blockcity.city.CityMap;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.math.collision.BoundingBox;
import com.badlogic.gdx.utils.Disposable;

import static ch.blockcity.city.CityMap.*;

/**
 * Zeichnet die Stadt in Chunks (CHUNK x CHUNK Zellen pro Mesh, Vertex-Farben).
 * Chunks werden bei Bedarf gebaut (max. ein paar pro Frame) und nur in Sichtweite gezeichnet.
 */
public class CityRenderer implements Disposable {
    public static final int CHUNK = 16;
    public static final int CHUNKS = SIZE / CHUNK;

    private final CityMap city;
    private final Model[] models = new Model[CHUNKS * CHUNKS];
    private final ModelInstance[] instances = new ModelInstance[CHUNKS * CHUNKS];
    private final BoundingBox[] bounds = new BoundingBox[CHUNKS * CHUNKS];
    private final ModelBuilder mb = new ModelBuilder();
    private final Color c = new Color();
    private final Vector3 center = new Vector3(), dims = new Vector3();
    private final Material material = new Material(ColorAttribute.createDiffuse(Color.WHITE));

    public CityRenderer(CityMap city) {
        this.city = city;
        for (int cz = 0; cz < CHUNKS; cz++)
            for (int cx = 0; cx < CHUNKS; cx++) {
                float maxH = 1;
                for (int z = cz * CHUNK; z < (cz + 1) * CHUNK; z++)
                    for (int x = cx * CHUNK; x < (cx + 1) * CHUNK; x++) maxH = Math.max(maxH, city.height[idx(x, z)]);
                bounds[cz * CHUNKS + cx] = new BoundingBox(
                        new Vector3(cx * CHUNK * CELL, -1, cz * CHUNK * CELL),
                        new Vector3((cx + 1) * CHUNK * CELL, maxH + 12, (cz + 1) * CHUNK * CELL));
            }
    }

    /** Baut alle Chunks im Voraus (Ladebildschirm). */
    public void buildAll() {
        for (int i = 0; i < models.length; i++) if (models[i] == null) build(i % CHUNKS, i / CHUNKS);
    }

    public void render(RenderContext ctx) {
        int built = 0;
        float vd = ctx.viewDistance + CHUNK * CELL;
        for (int i = 0; i < models.length; i++) {
            BoundingBox b = bounds[i];
            b.getCenter(center);
            float dx = center.x - ctx.cam.position.x, dz = center.z - ctx.cam.position.z;
            if (dx * dx + dz * dz > vd * vd) continue;
            if (!ctx.cam.frustum.boundsInFrustum(b)) continue;
            if (instances[i] == null) {
                if (built >= 3) continue;
                build(i % CHUNKS, i / CHUNKS);
                built++;
            }
            ctx.batch.render(instances[i], ctx.env);
        }
    }

    private void build(int chX, int chZ) {
        int i = chZ * CHUNKS + chX;
        mb.begin();
        MeshPartBuilder b = mb.part("c", GL20.GL_TRIANGLES, Usage.Position | Usage.Normal | Usage.ColorPacked, material);
        int x0 = chX * CHUNK, z0 = chZ * CHUNK;
        for (int z = z0; z < z0 + CHUNK; z++)
            for (int x = x0; x < x0 + CHUNK; x++) ground(b, x, z);
        // Gebäude: jedes Gebäude im Chunk seiner Ecke (x0,z0)
        for (CityMap.Building bd : city.buildings) {
            if (bd.x0 < x0 || bd.x0 >= x0 + CHUNK || bd.z0 < z0 || bd.z0 >= z0 + CHUNK) continue;
            building(b, bd);
        }
        models[i] = mb.end();
        instances[i] = new ModelInstance(models[i]);
    }

    private float noise(int x, int z) {
        int h = x * 374761393 + z * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xff) / 255f;
    }

    private void ground(MeshPartBuilder b, int x, int z) {
        byte t = city.tiles[idx(x, z)];
        float n = noise(x, z) * 0.04f;
        float y = 0;
        switch (t) {
            case ROAD: c.set(0.22f + n, 0.22f + n, 0.24f + n, 1); break;
            case SIDEWALK: c.set(0.62f + n, 0.62f + n, 0.6f + n, 1); y = 0.12f; break;
            case PLAZA: c.set(0.55f + n, 0.53f + n, 0.5f + n, 1); y = 0.05f; break;
            case PARK: case TREE: c.set(0.3f + n, 0.6f + n, 0.25f, 1); break;
            case WATER: c.set(0.15f, 0.4f + n, 0.7f + n, 1); y = -0.6f; break;
            case BEACH: c.set(0.93f + n, 0.85f + n, 0.6f, 1); y = 0.02f; break;
            case RUNWAY: c.set(0.18f + n, 0.18f + n, 0.2f, 1); break;
            case LOT: c.set(0.45f + n, 0.55f + n, 0.38f, 1); y = 0.08f; break;
            case BUILDING: c.set(0.4f, 0.4f, 0.4f, 1); y = 0.05f; break;
            default: c.set(0.35f + n, 0.58f + n, 0.3f, 1);
        }
        b.setColor(c);
        float wx = x * CELL, wz = z * CELL;
        b.rect(wx, y, wz + CELL, wx + CELL, y, wz + CELL, wx + CELL, y, wz, wx, y, wz, 0, 1, 0);
        // Mittellinie auf Strassen (gestrichelt)
        if (t == ROAD) {
            boolean horiz = city.tile(x - 1, z) == ROAD && city.tile(x + 1, z) == ROAD && city.tile(x, z - 1) != ROAD;
            boolean vert = city.tile(x, z - 1) == ROAD && city.tile(x, z + 1) == ROAD && city.tile(x - 1, z) != ROAD;
            b.setColor(0.95f, 0.85f, 0.2f, 1);
            float yy = 0.02f;
            if (horiz) b.rect(wx + 1, yy, wz + CELL / 2 + 0.1f, wx + 5, yy, wz + CELL / 2 + 0.1f, wx + 5, yy, wz + CELL / 2 - 0.1f, wx + 1, yy, wz + CELL / 2 - 0.1f, 0, 1, 0);
            if (vert) b.rect(wx + CELL / 2 - 0.1f, yy, wz + 5, wx + CELL / 2 + 0.1f, yy, wz + 5, wx + CELL / 2 + 0.1f, yy, wz + 1, wx + CELL / 2 - 0.1f, yy, wz + 1, 0, 1, 0);
        }
        if (t == TREE) {
            float cx = wx + CELL / 2, cz = wz + CELL / 2;
            b.setColor(0.4f, 0.27f, 0.15f, 1);
            BoxShapeBuilder.build(b, cx, 1.5f, cz, 0.6f, 3f, 0.6f);
            b.setColor(0.18f + n, 0.45f + n * 2, 0.15f, 1);
            BoxShapeBuilder.build(b, cx, 4.2f, cz, 3.2f, 2.8f, 3.2f);
        }
    }

    private void building(MeshPartBuilder b, CityMap.Building bd) {
        Color.rgba8888ToColor(c, bd.color);
        float w = (bd.x1 - bd.x0) * CELL, d = (bd.z1 - bd.z0) * CELL;
        float cx = bd.x0 * CELL + w / 2, cz = bd.z0 * CELL + d / 2;
        b.setColor(c);
        BoxShapeBuilder.build(b, cx, bd.height / 2f, cz, w, bd.height, d);
        // Dachkante
        b.setColor(c.r * 0.7f, c.g * 0.7f, c.b * 0.7f, 1);
        BoxShapeBuilder.build(b, cx, bd.height + 0.3f, cz, w - 0.6f, 0.6f, d - 0.6f);
        // Fensterbänder (dunkle Streifen) pro Stockwerk
        b.setColor(0.18f, 0.22f, 0.3f, 1);
        for (float y = 1.6f; y < bd.height - 1f; y += 3f) {
            BoxShapeBuilder.build(b, cx, y, cz, w + 0.08f, 1.1f, d + 0.08f);
        }
    }

    @Override
    public void dispose() {
        for (Model m : models) if (m != null) m.dispose();
    }
}
