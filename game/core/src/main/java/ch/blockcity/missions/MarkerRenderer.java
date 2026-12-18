package ch.blockcity.missions;

import ch.blockcity.render.RenderContext;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.DepthTestAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.IntAttribute;
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder;
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.CylinderShapeBuilder;
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.EllipseShapeBuilder;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;

/**
 * Leuchtende 3D-Marker für Missionen und Shops: Lichtsäule, Bodenring, Ring (Checkpoint/Flugring),
 * schwebender Pfeil, Gartenzwerg, Kiste. Instanzen werden pro Frame aus einem Pool genommen (keine Allokationen).
 * Gemeinsame Instanz für alle Systeme über {@link #get()}.
 */
public class MarkerRenderer implements Disposable {
    public static final int PILLAR = 0, GROUND_RING = 1, RING = 2, ARROW = 3, GNOME = 4, BOX = 5, BAG = 6;
    private static MarkerRenderer instance;

    private final Model[] models = new Model[7];
    @SuppressWarnings("unchecked")
    private final Array<Slot>[] pools = new Array[7];
    private final int[] used = new int[7];
    private long frame = -1;
    private final Vector3 tmp = new Vector3();

    private static class Slot {
        ModelInstance inst;
        ColorAttribute diffuse, emissive;
        BlendingAttribute blend;
    }

    public static MarkerRenderer get() {
        if (instance == null) instance = new MarkerRenderer();
        return instance;
    }

    private MarkerRenderer() {
        ModelBuilder mb = new ModelBuilder();
        long attr = Usage.Position | Usage.Normal;
        // Lichtsäule: Zylinder Höhe 1 (Mitte bei 0), Radius 1, durchscheinend, beidseitig
        mb.begin();
        MeshPartBuilder b = mb.part("p", GL20.GL_TRIANGLES, attr, glowMat(0.38f, true));
        CylinderShapeBuilder.build(b, 2f, 1f, 2f, 18);
        models[PILLAR] = mb.end();
        // Bodenring: flacher Kreisring, Radius 1
        mb.begin();
        b = mb.part("g", GL20.GL_TRIANGLES, attr, glowMat(0.6f, true));
        EllipseShapeBuilder.build(b, 2f, 2f, 1.6f, 1.6f, 28, 0, 0, 0, 0, 1, 0);
        models[GROUND_RING] = mb.end();
        // Ring aus Klötzen in der XY-Ebene (Durchflug in Z-Richtung), Radius 1
        mb.begin();
        b = mb.part("r", GL20.GL_TRIANGLES, attr, glowMat(0.8f, false));
        int seg = 16;
        for (int i = 0; i < seg; i++) {
            float a = i * MathUtils.PI2 / seg;
            float cx = MathUtils.cos(a), cy = MathUtils.sin(a);
            BoxShapeBuilder.build(b, cx, cy, 0, 0.32f, 0.32f, 0.32f);
            float a2 = (i + 0.5f) * MathUtils.PI2 / seg;
            BoxShapeBuilder.build(b, MathUtils.cos(a2) * 0.98f, MathUtils.sin(a2) * 0.98f, 0, 0.24f, 0.24f, 0.24f);
        }
        models[RING] = mb.end();
        // Pfeil nach unten (Spitze bei y=0), Höhe ca. 3
        mb.begin();
        b = mb.part("a", GL20.GL_TRIANGLES, attr, glowMat(1f, false));
        BoxShapeBuilder.build(b, 0, 2.3f, 0, 0.55f, 1.4f, 0.55f);
        BoxShapeBuilder.build(b, 0, 1.45f, 0, 1.7f, 0.35f, 1.7f);
        BoxShapeBuilder.build(b, 0, 1.1f, 0, 1.25f, 0.35f, 1.25f);
        BoxShapeBuilder.build(b, 0, 0.75f, 0, 0.8f, 0.35f, 0.8f);
        BoxShapeBuilder.build(b, 0, 0.42f, 0, 0.4f, 0.32f, 0.4f);
        BoxShapeBuilder.build(b, 0, 0.15f, 0, 0.15f, 0.25f, 0.15f);
        models[ARROW] = mb.end();
        // Gartenzwerg
        mb.begin();
        b = mb.part("gb", GL20.GL_TRIANGLES, attr, new Material("color", ColorAttribute.createDiffuse(new Color(0.2f, 0.35f, 0.85f, 1))));
        BoxShapeBuilder.build(b, 0, 0.3f, 0, 0.5f, 0.6f, 0.4f);
        b = mb.part("gs", GL20.GL_TRIANGLES, attr, new Material(ColorAttribute.createDiffuse(new Color(0.95f, 0.78f, 0.62f, 1))));
        BoxShapeBuilder.build(b, 0, 0.78f, 0, 0.36f, 0.34f, 0.34f);
        b = mb.part("gw", GL20.GL_TRIANGLES, attr, new Material(ColorAttribute.createDiffuse(Color.WHITE)));
        BoxShapeBuilder.build(b, 0, 0.66f, 0.12f, 0.34f, 0.2f, 0.14f);
        b = mb.part("gh", GL20.GL_TRIANGLES, attr, new Material(ColorAttribute.createDiffuse(new Color(0.9f, 0.1f, 0.1f, 1))));
        BoxShapeBuilder.build(b, 0, 1.0f, 0, 0.4f, 0.14f, 0.4f);
        BoxShapeBuilder.build(b, 0, 1.13f, 0, 0.28f, 0.14f, 0.28f);
        BoxShapeBuilder.build(b, 0, 1.25f, 0, 0.16f, 0.14f, 0.16f);
        models[GNOME] = mb.end();
        // Kiste / Paket (1x1x1, Boden bei 0), einfärbbar
        mb.begin();
        b = mb.part("b", GL20.GL_TRIANGLES, attr, new Material("color", ColorAttribute.createDiffuse(Color.BROWN)));
        BoxShapeBuilder.build(b, 0, 0.5f, 0, 1, 1, 1);
        models[BOX] = mb.end();
        // Geldsack
        mb.begin();
        b = mb.part("s", GL20.GL_TRIANGLES, attr, new Material("color", ColorAttribute.createDiffuse(new Color(0.55f, 0.45f, 0.25f, 1))));
        BoxShapeBuilder.build(b, 0, 0.3f, 0, 0.6f, 0.6f, 0.6f);
        BoxShapeBuilder.build(b, 0, 0.68f, 0, 0.3f, 0.18f, 0.3f);
        b = mb.part("d", GL20.GL_TRIANGLES, attr, new Material(ColorAttribute.createDiffuse(new Color(0.2f, 0.8f, 0.2f, 1)),
                ColorAttribute.createEmissive(new Color(0.1f, 0.5f, 0.1f, 1))));
        BoxShapeBuilder.build(b, 0, 0.35f, 0.31f, 0.3f, 0.22f, 0.02f);
        models[BAG] = mb.end();
        for (int i = 0; i < pools.length; i++) pools[i] = new Array<>();
    }

    private static Material glowMat(float alpha, boolean twoSided) {
        Material m = new Material("glow", ColorAttribute.createDiffuse(Color.WHITE), ColorAttribute.createEmissive(Color.WHITE));
        if (alpha < 1f) {
            m.set(new BlendingAttribute(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA, alpha));
            m.set(new DepthTestAttribute(GL20.GL_LEQUAL, false));
        }
        if (twoSided) m.set(IntAttribute.createCullFace(GL20.GL_NONE));
        return m;
    }

    private Slot slot(int type) {
        long f = Gdx.graphics != null ? Gdx.graphics.getFrameId() : 0;
        if (f != frame) { frame = f; for (int i = 0; i < used.length; i++) used[i] = 0; }
        Array<Slot> pool = pools[type];
        if (used[type] >= pool.size) {
            Slot s = new Slot();
            s.inst = new ModelInstance(models[type]);
            if (s.inst.materials.size > 0) {
                Material m = s.inst.materials.get(0);
                s.diffuse = (ColorAttribute) m.get(ColorAttribute.Diffuse);
                s.emissive = (ColorAttribute) m.get(ColorAttribute.Emissive);
                s.blend = (BlendingAttribute) m.get(BlendingAttribute.Type);
            }
            pool.add(s);
        }
        return pool.get(used[type]++);
    }

    private void tint(Slot s, Color c, float glow) {
        if (c == null) return;
        if (s.diffuse != null) s.diffuse.color.set(c.r, c.g, c.b, 1);
        if (s.emissive != null) s.emissive.color.set(c.r * glow, c.g * glow, c.b * glow, 1);
    }

    private float pulse() {
        return 0.75f + 0.25f * MathUtils.sin((Gdx.graphics != null ? Gdx.graphics.getFrameId() : 0) * 0.08f);
    }

    /** Ziel-/Startpunkt: nur ein klarer Bodenpunkt (Ring + flacher Kreis), keine Lichtsäule mehr. */
    public void pillar(RenderContext ctx, float x, float y, float z, float radius, float height, Color c) {
        float r = Math.max(1.6f, Math.min(radius * 1.6f, 10f));
        groundRing(ctx, x, y, z, r, c);
        Slot s = slot(PILLAR);
        tint(s, c, 0.6f * pulse());
        s.inst.transform.setToTranslationAndScaling(x, y + 0.12f, z, r * 0.85f, 0.06f, r * 0.85f);
        tmp.set(x, y, z);
        ctx.draw(s.inst, tmp, r);
    }

    /** Flacher leuchtender Ring am Boden. */
    public void groundRing(RenderContext ctx, float x, float y, float z, float radius, Color c) {
        Slot s = slot(GROUND_RING);
        tint(s, c, 0.9f);
        s.inst.transform.setToTranslation(x, y + 0.15f, z).rotate(Vector3.Y, (Gdx.graphics.getFrameId() % 360) * 0.6f).scale(radius, 1, radius);
        tmp.set(x, y, z);
        ctx.draw(s.inst, tmp, radius);
    }

    /** Senkrechter Ring (Checkpoint/Flugring). yaw = Durchflugrichtung. */
    public void ring(RenderContext ctx, float x, float y, float z, float yaw, float radius, Color c) {
        Slot s = slot(RING);
        tint(s, c, 0.7f * pulse());
        s.inst.transform.setToTranslation(x, y, z).rotate(Vector3.Y, yaw * MathUtils.radiansToDegrees).scale(radius, radius, radius);
        tmp.set(x, y, z);
        ctx.draw(s.inst, tmp, radius * 1.3f);
    }

    /** Schwebender, drehender Pfeil, Spitze zeigt auf (x, y, z). */
    public void arrow(RenderContext ctx, float x, float y, float z, float size, Color c) {
        Slot s = slot(ARROW);
        tint(s, c, 0.8f);
        long f = Gdx.graphics.getFrameId();
        float bob = 0.5f + 0.5f * MathUtils.sin(f * 0.1f);
        s.inst.transform.setToTranslation(x, y + bob * size * 0.5f, z).rotate(Vector3.Y, (f * 3) % 360).scale(size, size, size);
        tmp.set(x, y + size, z);
        ctx.draw(s.inst, tmp, size * 3f);
    }

    public void gnome(RenderContext ctx, float x, float y, float z, float yaw) {
        Slot s = slot(GNOME);
        s.inst.transform.setToTranslation(x, y, z).rotate(Vector3.Y, yaw * MathUtils.radiansToDegrees).scale(1.4f, 1.4f, 1.4f);
        tmp.set(x, y + 0.8f, z);
        ctx.draw(s.inst, tmp, 1.5f);
    }

    /** Kiste (Paket, Pizza, Ware). */
    public void box(RenderContext ctx, float x, float y, float z, float yaw, float sx, float sy, float sz, Color c) {
        Slot s = slot(BOX);
        if (s.diffuse != null && c != null) s.diffuse.color.set(c);
        s.inst.transform.setToTranslation(x, y, z).rotate(Vector3.Y, yaw * MathUtils.radiansToDegrees).scale(sx, sy, sz);
        tmp.set(x, y + sy / 2, z);
        ctx.draw(s.inst, tmp, Math.max(sx, Math.max(sy, sz)));
    }

    public void moneyBag(RenderContext ctx, float x, float y, float z, float yaw) {
        Slot s = slot(BAG);
        s.inst.transform.setToTranslation(x, y, z).rotate(Vector3.Y, yaw * MathUtils.radiansToDegrees).scale(1.3f, 1.3f, 1.3f);
        tmp.set(x, y + 0.5f, z);
        ctx.draw(s.inst, tmp, 1.2f);
    }

    @Override
    public void dispose() {
        for (Model m : models) if (m != null) m.dispose();
        instance = null;
    }
}
