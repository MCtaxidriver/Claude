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

    public boolean has(String name) { return models.containsKey(name); }
    /** Unter diesem Namen steht das Modell hier, leer wenn es niemand angemeldet hat. */
    public String nameVon(Model m) { String n = models.findKey(m, true); return n == null ? "" : n; }

    /** Eigene Modelle anderer Module registrieren (Name muss eindeutig sein). */
    public void register(String name, Model model) { models.put(name, model); }

    public ModelBuilder builder() { return mb; }

    private Model build(String name) {
        switch (name) {
            case "human": return humanoid();
            case "car": return car(4.2f, 1.8f, 1.0f, 0.65f);
            case "box": return box();
            case "human_lod": return humanoidLod();
            case "human_lod2": return humanoidLod2();
            default: throw new IllegalArgumentException("Unbekanntes Modell: " + name);
        }
    }

    public static Material mat(String id, Color c) {
        Material m = new Material(id, ColorAttribute.createDiffuse(c));
        if (id.equals("glass")) Glanz.auf(m, Glanz.AUTO);
        else if (id.equals("paint")) Glanz.auf(m, Glanz.LACK);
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

    /** Fügt dem letzten Node einen weiteren Part (eigenes Material) mit Boxen {x,y,z,w,h,d} hinzu. */
    private void boxes(String id, Material m, float[]... bx) {
        MeshPartBuilder b = mb.part(id, GL20.GL_TRIANGLES, ATTR, m);
        for (float[] f : bx) BoxShapeBuilder.build(b, f[0], f[1], f[2], f[3], f[4], f[5]);
    }

    /**
     * Mensch aus Klötzen. Nodes: legL, legR, torso, armL, armR, head, hair. Materialien: skin, shirt, pants, hair, dark (Schuhe, Brille), acc (Hut).
     * Der Node "hair" enthält alle Frisuren/Bart/Hüte als Parts (h_short, h_long, h_pony, h_buzz, h_afro, h_cap, h_beard, a_glasses,
     * a_beanie, a_hat); nicht benötigte Parts sind pro Instanz abgeschaltet (siehe entity.HumanLook).
     */
    private Model humanoid() {
        Material skin = mat("skin", new Color(0.93f, 0.76f, 0.6f, 1));
        Material shirt = mat("shirt", new Color(0.2f, 0.4f, 0.8f, 1));
        Material pants = mat("pants", new Color(0.2f, 0.2f, 0.3f, 1));
        Material hair = mat("hair", new Color(0.25f, 0.15f, 0.08f, 1));
        Material dark = mat("dark", new Color(0.09f, 0.08f, 0.08f, 1));
        Material acc = mat("acc", new Color(0.55f, 0.15f, 0.15f, 1));
        Material weiss = mat("augweiss", new Color(0.97f, 0.97f, 0.96f, 1)), sohle = mat("sohle", new Color(0.86f, 0.86f, 0.84f, 1)), leder = mat("guertel", new Color(0.24f, 0.15f, 0.09f, 1)), mund = mat("mund", new Color(0.62f, 0.32f, 0.27f, 1)), schnalle = mat("schnalle", new Color(0.8f, 0.7f, 0.4f, 1));
        mb.begin();
        for (int i = 0; i < 2; i++) {
            float x = i == 0 ? -0.13f : 0.13f, s = i == 0 ? -1 : 1;
            boxNode(mb, i == 0 ? "legL" : "legR", pants, x, 0.9f, 0, 0, -0.215f, 0, 0.225f, 0.49f, 0.25f);
            boxNode(mb, i == 0 ? "kneeL" : "kneeR", pants, 0, -0.45f, 0, 0, -0.17f, -0.005f, 0.195f, 0.34f, 0.215f);
            boxes("saum" + i, pants, new float[]{0, -0.325f, -0.005f, 0.215f, 0.05f, 0.235f}, new float[]{0, 0, 0.02f, 0.205f, 0.13f, 0.21f}); // Hosensaum und Knie
            boxNode(mb, i == 0 ? "footL" : "footR", dark, 0, -0.36f, 0, 0, -0.01f, 0.035f, 0.205f, 0.1f, 0.3f);
            boxes("kappe" + i, dark, new float[]{0, -0.025f, 0.2f, 0.19f, 0.07f, 0.06f}, new float[]{0, 0.045f, -0.02f, 0.17f, 0.05f, 0.18f});
            boxes("sohle" + i, sohle, new float[]{0, -0.075f, 0.045f, 0.22f, 0.03f, 0.345f}, new float[]{0, 0.045f, 0.09f, 0.1f, 0.012f, 0.1f});
        }
        // Rumpf: breite Brust, schmalere Taille, Kragen, Saum und Gürtel
        boxNode(mb, "torso", shirt, 0, 0.9f, 0, 0, 0.51f, 0, 0.55f, 0.37f, 0.29f);
        boxes("taille", shirt, new float[]{0, 0.21f, 0, 0.5f, 0.26f, 0.265f}, new float[]{0, 0.7f, -0.03f, 0.27f, 0.06f, 0.2f}, new float[]{-0.09f, 0.675f, 0.14f, 0.1f, 0.05f, 0.03f}, new float[]{0.09f, 0.675f, 0.14f, 0.1f, 0.05f, 0.03f}, new float[]{0.145f, 0.52f, 0.15f, 0.13f, 0.12f, 0.02f});
        boxes("huefte", pants, new float[]{0, 0, 0, 0.485f, 0.08f, 0.262f});
        boxes("guertelT", leder, new float[]{0, 0.065f, 0, 0.51f, 0.055f, 0.28f});
        boxes("schnalleT", schnalle, new float[]{0, 0.065f, 0.143f, 0.08f, 0.055f, 0.012f}, new float[]{0, 0.56f, 0.147f, 0.022f, 0.022f, 0.01f}, new float[]{0, 0.45f, 0.147f, 0.022f, 0.022f, 0.01f}, new float[]{0, 0.34f, 0.147f, 0.022f, 0.022f, 0.01f});
        for (int i = 0; i < 2; i++) {
            float x = i == 0 ? -0.36f : 0.36f, s = i == 0 ? 1 : -1;
            boxNode(mb, i == 0 ? "armL" : "armR", shirt, x, 0.62f, 0, 0, -0.13f, 0, 0.175f, 0.38f, 0.2f);
            boxNode(mb, i == 0 ? "ellL" : "ellR", shirt, 0, -0.32f, 0, 0, -0.085f, 0, 0.15f, 0.19f, 0.17f);
            boxes("manschette" + i, shirt, new float[]{0, -0.175f, 0, 0.165f, 0.045f, 0.185f});
            boxes("hand" + i, skin, new float[]{0, -0.28f, 0, 0.12f, 0.17f, 0.15f}, new float[]{s * 0.055f, -0.255f, 0.075f, 0.055f, 0.1f, 0.05f});
        }
        boxNode(mb, "head", skin, 0, 0.7f, 0, 0, 0.2f, 0, 0.36f, 0.4f, 0.36f);
        boxes("gesicht", skin, new float[]{0, -0.02f, -0.01f, 0.17f, 0.08f, 0.17f}, new float[]{0, 0.165f, 0.195f, 0.065f, 0.085f, 0.05f}, new float[]{-0.19f, 0.19f, -0.01f, 0.03f, 0.1f, 0.08f}, new float[]{0.19f, 0.19f, -0.01f, 0.03f, 0.1f, 0.08f});
        boxes("augweissT", weiss, new float[]{-0.088f, 0.232f, 0.18f, 0.085f, 0.06f, 0.012f}, new float[]{0.088f, 0.232f, 0.18f, 0.085f, 0.06f, 0.012f});
        boxes("augen", dark, new float[]{-0.078f, 0.23f, 0.187f, 0.042f, 0.056f, 0.012f}, new float[]{0.078f, 0.23f, 0.187f, 0.042f, 0.056f, 0.012f});
        boxes("brauen", hair, new float[]{-0.09f, 0.292f, 0.184f, 0.1f, 0.024f, 0.018f}, new float[]{0.09f, 0.292f, 0.184f, 0.1f, 0.024f, 0.018f});
        boxes("mundT", mund, new float[]{0, 0.082f, 0.182f, 0.12f, 0.022f, 0.01f});
        boxNode(mb, "hair", hair, 0, 0, 0, 0, 0.42f, -0.02f, 0.385f, 0.1f, 0.4f); // Part 0 = Oberseite
        boxes("h_short_b", hair, new float[]{0, 0.27f, -0.175f, 0.385f, 0.26f, 0.06f}, new float[]{-0.185f, 0.33f, -0.05f, 0.03f, 0.14f, 0.24f}, new float[]{0.185f, 0.33f, -0.05f, 0.03f, 0.14f, 0.24f}, new float[]{-0.06f, 0.385f, 0.175f, 0.22f, 0.07f, 0.04f}, new float[]{0.1f, 0.4f, 0.17f, 0.14f, 0.05f, 0.04f}, new float[]{0.03f, 0.48f, 0.03f, 0.26f, 0.05f, 0.26f});
        boxes("h_long", hair, new float[]{0, 0.1f, -0.2f, 0.4f, 0.6f, 0.08f},
                new float[]{-0.2f, 0.12f, -0.04f, 0.05f, 0.5f, 0.3f}, new float[]{0.2f, 0.12f, -0.04f, 0.05f, 0.5f, 0.3f});
        boxes("h_pony", hair, new float[]{0, 0.18f, -0.26f, 0.12f, 0.34f, 0.12f});
        boxes("h_afro", hair, new float[]{0, 0.45f, -0.03f, 0.52f, 0.34f, 0.52f}, new float[]{0, 0.2f, -0.2f, 0.5f, 0.3f, 0.12f});
        boxes("h_cap", hair, new float[]{0, 0.45f, 0, 0.4f, 0.12f, 0.4f}, new float[]{0, 0.4f, 0.26f, 0.34f, 0.03f, 0.16f});
        boxes("h_beard", hair, new float[]{0, 0.03f, 0.17f, 0.3f, 0.16f, 0.05f}, new float[]{0, 0.14f, 0.185f, 0.2f, 0.04f, 0.03f});
        boxes("h_iro", hair, new float[]{0, 0.55f, -0.02f, 0.08f, 0.26f, 0.42f}, new float[]{0, 0.4f, -0.2f, 0.08f, 0.3f, 0.08f});
        boxes("h_dutt", hair, new float[]{0, 0.56f, -0.1f, 0.18f, 0.18f, 0.18f});
        boxes("h_locken", hair, new float[]{-0.14f, 0.47f, 0.12f, 0.16f, 0.14f, 0.14f}, new float[]{0.02f, 0.5f, 0.12f, 0.16f, 0.16f, 0.14f}, new float[]{0.16f, 0.46f, 0.1f, 0.12f, 0.14f, 0.16f},
                new float[]{-0.18f, 0.38f, -0.08f, 0.12f, 0.22f, 0.3f}, new float[]{0.18f, 0.38f, -0.08f, 0.12f, 0.22f, 0.3f}, new float[]{0, 0.34f, -0.2f, 0.4f, 0.34f, 0.12f});
        boxes("h_schnauz", hair, new float[]{0, 0.125f, 0.19f, 0.2f, 0.045f, 0.03f});
        boxes("a_glasses", dark, new float[]{0, 0.24f, 0.185f, 0.4f, 0.08f, 0.02f});
        boxes("a_beanie", acc, new float[]{0, 0.46f, 0, 0.4f, 0.14f, 0.42f}, new float[]{0, 0.35f, 0, 0.4f, 0.06f, 0.42f});
        boxes("a_hat", acc, new float[]{0, 0.5f, 0, 0.4f, 0.14f, 0.4f}, new float[]{0, 0.43f, 0, 0.64f, 0.03f, 0.64f});
        Material xr = mat("x_red", new Color(0.8f, 0.12f, 0.12f, 1)), xbr = mat("x_brown", new Color(0.5f, 0.32f, 0.15f, 1));
        Material xbl = mat("x_black", new Color(0.05f, 0.05f, 0.06f, 1)), xg = mat("x_grey", new Color(0.55f, 0.58f, 0.62f, 1));
        Material xgo = mat("x_gold", new Color(1f, 0.8f, 0.15f, 1)), xo = mat("x_orange", new Color(1f, 0.5f, 0.1f, 1));
        boxes("x_cap", xr, new float[]{0, 0.46f, 0, 0.4f, 0.12f, 0.4f}, new float[]{0, 0.42f, 0.27f, 0.34f, 0.03f, 0.18f});
        boxes("x_cowboy", xbr, new float[]{0, 0.52f, 0, 0.38f, 0.18f, 0.38f}, new float[]{0, 0.43f, 0, 0.8f, 0.03f, 0.7f});
        boxes("x_top", xbl, new float[]{0, 0.68f, 0, 0.34f, 0.4f, 0.34f}, new float[]{0, 0.44f, 0, 0.56f, 0.03f, 0.56f});
        boxes("x_helm", xg, new float[]{0, 0.5f, 0, 0.44f, 0.22f, 0.44f}, new float[]{0, 0.3f, 0, 0.44f, 0.2f, 0.44f}, new float[]{0, 0.6f, 0, 0.1f, 0.1f, 0.3f});
        boxes("x_crown", xgo, new float[]{0, 0.46f, 0, 0.4f, 0.1f, 0.4f}, new float[]{-0.15f, 0.58f, 0.15f, 0.07f, 0.14f, 0.07f},
                new float[]{0.15f, 0.58f, 0.15f, 0.07f, 0.14f, 0.07f}, new float[]{-0.15f, 0.58f, -0.15f, 0.07f, 0.14f, 0.07f},
                new float[]{0.15f, 0.58f, -0.15f, 0.07f, 0.14f, 0.07f}, new float[]{0, 0.6f, 0, 0.08f, 0.18f, 0.08f});
        boxes("x_sun", xbl, new float[]{-0.09f, 0.24f, 0.19f, 0.15f, 0.1f, 0.02f}, new float[]{0.09f, 0.24f, 0.19f, 0.15f, 0.1f, 0.02f},
                new float[]{0, 0.26f, 0.19f, 0.04f, 0.03f, 0.02f});
        boxes("x_ski", xo, new float[]{0, 0.25f, 0.2f, 0.4f, 0.16f, 0.03f}, new float[]{0, 0.25f, 0, 0.4f, 0.04f, 0.4f});
        Material xw = mat("x_weiss", new Color(0.95f, 0.95f, 0.95f, 1)), xp = mat("x_pink", new Color(1f, 0.3f, 0.6f, 1)), xt = mat("x_tuerkis", new Color(0.15f, 0.8f, 0.8f, 1));
        for (int i = 0; i < 4; i++) { // Rahmenbrillen: Lesebrille, Pilot, Disco, Party
            Material q = i == 0 ? xbl : i == 1 ? xgo : i == 2 ? xp : xw;
            String id = i == 0 ? "x_lese" : i == 1 ? "x_pilot" : i == 2 ? "x_disco" : "x_party";
            float b = i == 1 ? 0.17f : 0.15f, h = i == 2 ? 0.13f : i == 3 ? 0.11f : 0.1f, z = 0.19f, y = 0.24f;
            boxes(id, q, new float[]{-0.09f, y + h / 2, z, b, 0.018f, 0.02f}, new float[]{0.09f, y + h / 2, z, b, 0.018f, 0.02f}, new float[]{-0.09f, y - h / 2, z, b, 0.018f, 0.02f}, new float[]{0.09f, y - h / 2, z, b, 0.018f, 0.02f},
                    new float[]{-0.09f - b / 2, y, z, 0.018f, h, 0.02f}, new float[]{-0.09f + b / 2, y, z, 0.018f, h, 0.02f}, new float[]{0.09f - b / 2, y, z, 0.018f, h, 0.02f}, new float[]{0.09f + b / 2, y, z, 0.018f, h, 0.02f},
                    new float[]{-0.19f, y + 0.02f, 0.09f, 0.015f, 0.025f, 0.2f}, new float[]{0.19f, y + 0.02f, 0.09f, 0.015f, 0.025f, 0.2f});
            if (i > 0) boxes(id, i == 1 ? xbl : i == 2 ? xt : xbl, new float[]{-0.09f, y, z - 0.004f, b - 0.02f, h - 0.02f, 0.012f}, new float[]{0.09f, y, z - 0.004f, b - 0.02f, h - 0.02f, 0.012f});
        }
        Model m = mb.end();
        // Gelenke: Unterschenkel und Fuss am Bein, Arme und Kopf am Rumpf. So dreht sich alles mit
        for (String[] k : new String[][]{{"legL", "kneeL"}, {"kneeL", "footL"}, {"legR", "kneeR"}, {"kneeR", "footR"}, {"armL", "ellL"}, {"armR", "ellR"}, {"torso", "armL"}, {"torso", "armR"}, {"torso", "head"}, {"head", "hair"}}) {
            Node oben = m.getNode(k[0]), unten = m.getNode(k[1]);
            m.nodes.removeValue(unten, true);
            oben.addChild(unten);
        }
        m.calculateTransforms();
        // Standard: nur kurze Haare (Part 0 + 1)
        Node n = m.getNode("hair");
        for (int i = 0; i < n.parts.size; i++) n.parts.get(i).enabled = i < 2;
        return m;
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
        b = mb.part("hair", GL20.GL_TRIANGLES, ATTR, mat("hair", new Color(0.25f, 0.15f, 0.08f, 1)));
        BoxShapeBuilder.build(b, 0, 2.02f, -0.02f, 0.38f, 0.1f, 0.4f);
        return mb.end();
    }

    /** Sehr fernes Modell des Menschen: 2 Teile (pants, shirt) = 2 Draw Calls. */
    private Model humanoidLod2() {
        mb.begin();
        mb.node().id = "lod2";
        MeshPartBuilder b = mb.part("pants", GL20.GL_TRIANGLES, ATTR, mat("pants", new Color(0.2f, 0.2f, 0.3f, 1)));
        BoxShapeBuilder.build(b, 0, 0.45f, 0, 0.5f, 0.9f, 0.26f);
        b = mb.part("shirt", GL20.GL_TRIANGLES, ATTR, mat("shirt", new Color(0.2f, 0.4f, 0.8f, 1)));
        BoxShapeBuilder.build(b, 0, 1.25f, 0, 0.9f, 0.7f, 0.3f);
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
