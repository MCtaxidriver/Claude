package ch.blockcity.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.ObjectMap;

/**
 * Gemeinsame Klötzchen-Modelle. Alle Modelle: vorwärts = +Z, Boden bei y=0.
 * Materialien mit IDs ("shirt", "pants", "skin", "paint" ...) können pro ModelInstance umgefärbt werden:
 * instance.getMaterial("paint").set(ColorAttribute.createDiffuse(farbe)).
 */
public class Models implements Disposable {
    public static final long ATTR = Usage.Position | Usage.Normal;

    private final ObjectMap<String, Model> models = new ObjectMap<>();
    private final ModelBuilder mb = new ModelBuilder();

    public Model get(String name) {
        Model m = models.get(name);
        if (m == null) {
            m = build(name);
            models.put(name, m);
        }
        return m;
    }

    /** Eigene Modelle anderer Module registrieren (Name muss eindeutig sein). */
    public void register(String name, Model model) { models.put(name, model); }

    public ModelBuilder builder() { return mb; }

    private Model build(String name) {
        switch (name) {
            case "human": return humanoid();
            case "car": return car(4.2f, 1.8f, 1.0f, 0.65f);
            case "box": return box();
            case "human_lod": return humanoidLod();
            default: throw new IllegalArgumentException("Unbekanntes Modell: " + name);
        }
    }

    public static Material mat(String id, Color c) {
        Material m = new Material(id, ColorAttribute.createDiffuse(c));
        return m;
    }

    /** Hilfsfunktion: Box als eigener Node (für Animation) mit Pivot bei (px,py,pz). */
    public static Node boxNode(ModelBuilder mb, String id, Material mat, float px, float py, float pz,
                               float ox, float oy, float oz, float w, float h, float d) {
        Node n = mb.node();
        n.id = id;
        n.translation.set(px, py, pz);
        MeshPartBuilder b = mb.part(id, GL20.GL_TRIANGLES, ATTR, mat);
        BoxShapeBuilder.build(b, ox, oy, oz, w, h, d);
        return n;
    }

    /** Mensch aus Klötzen. Nodes: hips (Wurzel), torso, head, armL, armR, legL, legR. Materialien: skin, shirt, pants, hair. */
    private Model humanoid() {
        Material skin = mat("skin", new Color(0.93f, 0.76f, 0.6f, 1));
        Material shirt = mat("shirt", new Color(0.2f, 0.4f, 0.8f, 1));
        Material pants = mat("pants", new Color(0.2f, 0.2f, 0.3f, 1));
        Material hair = mat("hair", new Color(0.25f, 0.15f, 0.08f, 1));
        mb.begin();
        boxNode(mb, "legL", pants, -0.13f, 0.9f, 0, 0, -0.45f, 0, 0.22f, 0.9f, 0.26f);
        boxNode(mb, "legR", pants, 0.13f, 0.9f, 0, 0, -0.45f, 0, 0.22f, 0.9f, 0.26f);
        boxNode(mb, "torso", shirt, 0, 0.9f, 0, 0, 0.35f, 0, 0.56f, 0.7f, 0.3f);
        boxNode(mb, "armL", shirt, -0.36f, 1.52f, 0, 0, -0.33f, 0, 0.16f, 0.7f, 0.18f);
        boxNode(mb, "armR", shirt, 0.36f, 1.52f, 0, 0, -0.33f, 0, 0.16f, 0.7f, 0.18f);
        boxNode(mb, "head", skin, 0, 1.6f, 0, 0, 0.2f, 0, 0.36f, 0.4f, 0.36f);
        boxNode(mb, "hair", hair, 0, 1.6f, 0, 0, 0.42f, -0.02f, 0.38f, 0.1f, 0.4f);
        return mb.end();
    }

    /** Fern-Modell des Menschen: statisch, 3 Teile (shirt, pants, skin) = 3 Draw Calls statt 7. */
    private Model humanoidLod() {
        mb.begin();
        mb.node().id = "lod";
        MeshPartBuilder b = mb.part("pants", GL20.GL_TRIANGLES, ATTR, mat("pants", new Color(0.2f, 0.2f, 0.3f, 1)));
        BoxShapeBuilder.build(b, -0.13f, 0.45f, 0, 0.22f, 0.9f, 0.26f);
        BoxShapeBuilder.build(b, 0.13f, 0.45f, 0, 0.22f, 0.9f, 0.26f);
        b = mb.part("shirt", GL20.GL_TRIANGLES, ATTR, mat("shirt", new Color(0.2f, 0.4f, 0.8f, 1)));
        BoxShapeBuilder.build(b, 0, 1.25f, 0, 0.56f, 0.7f, 0.3f);
        BoxShapeBuilder.build(b, -0.36f, 1.2f, 0, 0.16f, 0.7f, 0.18f);
        BoxShapeBuilder.build(b, 0.36f, 1.2f, 0, 0.16f, 0.7f, 0.18f);
        b = mb.part("skin", GL20.GL_TRIANGLES, ATTR, mat("skin", new Color(0.93f, 0.76f, 0.6f, 1)));
        BoxShapeBuilder.build(b, 0, 1.8f, 0, 0.36f, 0.4f, 0.36f);
        return mb.end();
    }

    /** Auto aus Klötzen. Material "paint" für Lack, "glass", "tire", "light". Nodes: body, cabin, wheel0..3. */
    public Model car(float length, float width, float bodyH, float cabinH) {
        Material paint = mat("paint", new Color(0.8f, 0.1f, 0.1f, 1));
        Material glass = mat("glass", new Color(0.15f, 0.2f, 0.28f, 1));
        Material tire = mat("tire", new Color(0.08f, 0.08f, 0.08f, 1));
        Material light = mat("light", new Color(1f, 0.95f, 0.7f, 1));
        mb.begin();
        boxNode(mb, "body", paint, 0, 0.35f, 0, 0, bodyH / 2f, 0, width, bodyH, length);
        boxNode(mb, "cabin", glass, 0, 0.35f + bodyH, -length * 0.08f, 0, cabinH / 2f, 0, width * 0.86f, cabinH, length * 0.5f);
        float wx = width / 2f - 0.05f, wz = length * 0.32f;
        boxNode(mb, "wheel0", tire, -wx, 0.35f, wz, 0, 0, 0, 0.3f, 0.7f, 0.7f);
        boxNode(mb, "wheel1", tire, wx, 0.35f, wz, 0, 0, 0, 0.3f, 0.7f, 0.7f);
        boxNode(mb, "wheel2", tire, -wx, 0.35f, -wz, 0, 0, 0, 0.3f, 0.7f, 0.7f);
        boxNode(mb, "wheel3", tire, wx, 0.35f, -wz, 0, 0, 0, 0.3f, 0.7f, 0.7f);
        boxNode(mb, "lights", light, 0, 0.35f + bodyH * 0.6f, length / 2f, 0, 0, 0, width * 0.8f, 0.15f, 0.05f);
        return mb.end();
    }

    /** Einheitswürfel 1x1x1, Mitte unten bei y=0. Material "color". */
    private Model box() {
        mb.begin();
        boxNode(mb, "box", mat("color", Color.WHITE), 0, 0, 0, 0, 0.5f, 0, 1, 1, 1);
        return mb.end();
    }

    @Override
    public void dispose() {
        for (Model m : models.values()) m.dispose();
        models.clear();
    }
}
