package ch.blockcity.police;

import ch.blockcity.render.Models;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder;

import static ch.blockcity.render.Models.boxNode;
import static ch.blockcity.render.Models.mat;

/**
 * Klötzchen-Modelle der Polizei: Streifenwagen, Helikopter, Spritzwerk (Garage), Leuchtspur, Blaulichtbalken.
 * Werden einmal pro Models-Instanz registriert (Namen mit Präfix "police_").
 */
final class PoliceModels {
    private PoliceModels() {}

    private static Models registeredFor;

    static final float CAR_L = 4.6f, CAR_W = 1.9f, CAR_BODY_H = 0.95f, CAR_CABIN_H = 0.7f;
    /** Höhe der Dachkante (Unterseite Blaulichtbalken) beim eigenen Streifenwagen. */
    static final float CAR_ROOF_Y = 0.35f + CAR_BODY_H + CAR_CABIN_H + 0.06f;

    static void ensure(Models models) {
        if (registeredFor == models) return;
        registeredFor = models;
        ModelBuilder mb = models.builder();
        models.register("police_car", car(mb));
        models.register("police_heli", heli(mb));
        models.register("police_garage", garage(mb));
        models.register("police_tracer", tracer(mb));
        models.register("police_lightbar", lightbar(mb));
    }

    static Material glow(String id, Color diffuse) {
        return new Material(id, ColorAttribute.createDiffuse(diffuse), ColorAttribute.createEmissive(0, 0, 0, 1));
    }

    /** Streifenwagen: weiss mit blauem Seitenstreifen, Blaulichtbalken (Materialien sirenL/sirenR blinken). */
    private static Model car(ModelBuilder mb) {
        float L = CAR_L, W = CAR_W, bodyH = CAR_BODY_H, cabinH = CAR_CABIN_H;
        Material paint = mat("paint", new Color(0.95f, 0.95f, 0.97f, 1));
        Material stripe = mat("stripe", new Color(0.12f, 0.22f, 0.62f, 1));
        Material neon = mat("neon", new Color(0.95f, 0.8f, 0.1f, 1));
        Material glass = mat("glass", new Color(0.12f, 0.16f, 0.24f, 1));
        Material tire = mat("tire", new Color(0.08f, 0.08f, 0.08f, 1));
        Material light = mat("light", new Color(1f, 0.95f, 0.7f, 1));
        Material tail = mat("tail", new Color(0.8f, 0.08f, 0.06f, 1));
        Material bar = mat("lightbar", new Color(0.15f, 0.15f, 0.17f, 1));
        Material sl = glow("sirenL", new Color(0.35f, 0.05f, 0.05f, 1));
        Material sr = glow("sirenR", new Color(0.05f, 0.08f, 0.35f, 1));
        mb.begin();
        boxNode(mb, "body", paint, 0, 0.35f, 0, 0, bodyH / 2f, 0, W, bodyH, L);
        boxNode(mb, "stripe", stripe, 0, 0.35f, 0, 0, bodyH * 0.48f, 0, W + 0.04f, 0.26f, L * 0.96f);
        boxNode(mb, "stripe2", neon, 0, 0.35f, 0, 0, bodyH * 0.48f - 0.17f, 0, W + 0.03f, 0.08f, L * 0.96f);
        boxNode(mb, "hood", stripe, 0, 0.35f + bodyH, L * 0.32f, 0, 0.01f, 0, W * 0.5f, 0.03f, L * 0.3f);
        boxNode(mb, "cabin", glass, 0, 0.35f + bodyH, -L * 0.08f, 0, cabinH / 2f, 0, W * 0.86f, cabinH, L * 0.5f);
        boxNode(mb, "roof", paint, 0, 0.35f + bodyH + cabinH, -L * 0.08f, 0, 0.03f, 0, W * 0.88f, 0.06f, L * 0.5f);
        float wx = W / 2f - 0.05f, wz = L * 0.32f;
        boxNode(mb, "wheel0", tire, -wx, 0.35f, wz, 0, 0, 0, 0.3f, 0.7f, 0.7f);
        boxNode(mb, "wheel1", tire, wx, 0.35f, wz, 0, 0, 0, 0.3f, 0.7f, 0.7f);
        boxNode(mb, "wheel2", tire, -wx, 0.35f, -wz, 0, 0, 0, 0.3f, 0.7f, 0.7f);
        boxNode(mb, "wheel3", tire, wx, 0.35f, -wz, 0, 0, 0, 0.3f, 0.7f, 0.7f);
        boxNode(mb, "lights", light, 0, 0.35f + bodyH * 0.6f, L / 2f, 0, 0, 0, W * 0.8f, 0.15f, 0.05f);
        boxNode(mb, "taillights", tail, 0, 0.35f + bodyH * 0.6f, -L / 2f, 0, 0, 0, W * 0.8f, 0.15f, 0.05f);
        float ry = CAR_ROOF_Y, bz = -L * 0.05f;
        boxNode(mb, "lightbar", bar, 0, ry, bz, 0, 0.05f, 0, W * 0.72f, 0.1f, 0.34f);
        boxNode(mb, "sirenL", sl, -W * 0.19f, ry + 0.1f, bz, 0, 0.08f, 0, W * 0.32f, 0.16f, 0.3f);
        boxNode(mb, "sirenR", sr, W * 0.19f, ry + 0.1f, bz, 0, 0.08f, 0, W * 0.32f, 0.16f, 0.3f);
        return mb.end();
    }

    /** Eigenständiger Blaulichtbalken (für Polizeiautos anderer Module ohne eigenes Blaulicht). Pivot unten Mitte. */
    private static Model lightbar(ModelBuilder mb) {
        Material bar = mat("lightbar", new Color(0.15f, 0.15f, 0.17f, 1));
        Material sl = glow("sirenL", new Color(0.35f, 0.05f, 0.05f, 1));
        Material sr = glow("sirenR", new Color(0.05f, 0.08f, 0.35f, 1));
        mb.begin();
        boxNode(mb, "lightbar", bar, 0, 0, 0, 0, 0.05f, 0, 1.35f, 0.1f, 0.34f);
        boxNode(mb, "sirenL", sl, -0.36f, 0.1f, 0, 0, 0.08f, 0, 0.6f, 0.16f, 0.3f);
        boxNode(mb, "sirenR", sr, 0.36f, 0.1f, 0, 0, 0.08f, 0, 0.6f, 0.16f, 0.3f);
        return mb.end();
    }

    /** Polizeihelikopter. Nodes: rotor (dreht um Y), tailrotor (dreht um X). Material "paint". */
    private static Model heli(ModelBuilder mb) {
        Material paint = mat("paint", new Color(0.12f, 0.2f, 0.5f, 1));
        Material white = mat("white", new Color(0.95f, 0.95f, 0.97f, 1));
        Material glass = mat("glass", new Color(0.15f, 0.22f, 0.3f, 1));
        Material dark = mat("dark", new Color(0.12f, 0.12f, 0.13f, 1));
        Material blade = mat("blade", new Color(0.2f, 0.2f, 0.22f, 1));
        Material sl = glow("sirenL", new Color(0.35f, 0.05f, 0.05f, 1));
        Material sr = glow("sirenR", new Color(0.05f, 0.08f, 0.35f, 1));
        mb.begin();
        boxNode(mb, "body", paint, 0, 0.5f, 0, 0, 0.95f, 0, 2.1f, 1.9f, 4.3f);
        boxNode(mb, "stripe", white, 0, 0.5f, 0, 0, 0.75f, 0, 2.14f, 0.35f, 4.1f);
        boxNode(mb, "nose", glass, 0, 0.5f, 2.15f, 0, 0.9f, 0.45f, 1.9f, 1.4f, 0.9f);
        boxNode(mb, "boom", paint, 0, 1.3f, -2.1f, 0, 0, -2.3f, 0.45f, 0.45f, 4.6f);
        boxNode(mb, "fin", white, 0, 1.3f, -6.2f, 0, 0.55f, 0, 0.14f, 1.4f, 0.8f);
        boxNode(mb, "skidL", dark, -0.95f, 0, 0, 0, 0.06f, 0, 0.12f, 0.12f, 3.8f);
        boxNode(mb, "skidR", dark, 0.95f, 0, 0, 0, 0.06f, 0, 0.12f, 0.12f, 3.8f);
        boxNode(mb, "strutF", dark, 0, 0.1f, 1.0f, 0, 0.2f, 0, 1.9f, 0.1f, 0.12f);
        boxNode(mb, "strutB", dark, 0, 0.1f, -1.0f, 0, 0.2f, 0, 1.9f, 0.1f, 0.12f);
        boxNode(mb, "mast", dark, 0, 2.4f, 0.2f, 0, 0.15f, 0, 0.3f, 0.3f, 0.3f);
        boxNode(mb, "sirenL", sl, -0.5f, 0.42f, 0.5f, 0, 0, 0, 0.3f, 0.12f, 0.3f);
        boxNode(mb, "sirenR", sr, 0.5f, 0.42f, 0.5f, 0, 0, 0, 0.3f, 0.12f, 0.3f);
        Node rotor = mb.node();
        rotor.id = "rotor";
        rotor.translation.set(0, 2.62f, 0.2f);
        MeshPartBuilder b = mb.part("rotorA", GL20.GL_TRIANGLES, Models.ATTR, blade);
        BoxShapeBuilder.build(b, 0, 0, 0, 10.5f, 0.06f, 0.35f);
        b = mb.part("rotorB", GL20.GL_TRIANGLES, Models.ATTR, blade);
        BoxShapeBuilder.build(b, 0, 0, 0, 0.35f, 0.06f, 10.5f);
        Node tr = mb.node();
        tr.id = "tailrotor";
        tr.translation.set(0.12f, 1.9f, -6.3f);
        b = mb.part("tailrotorA", GL20.GL_TRIANGLES, Models.ATTR, blade);
        BoxShapeBuilder.build(b, 0, 0, 0, 0.05f, 1.6f, 0.18f);
        return mb.end();
    }

    /** Spritzwerk-Schuppen, offen nach +Z. Breite 5.4, Tiefe 7.4, Höhe 4.2. */
    private static Model garage(ModelBuilder mb) {
        float W = 5.4f, D = 7.4f, H = 4.2f;
        Material wall = mat("wall", new Color(0.78f, 0.77f, 0.72f, 1));
        Material roof = mat("roof", new Color(0.28f, 0.3f, 0.34f, 1));
        Material sign = glow("sign", new Color(1f, 0.55f, 0.1f, 1));
        Material door = mat("door", new Color(0.55f, 0.57f, 0.62f, 1));
        Material stripe = mat("stripe", new Color(0.95f, 0.8f, 0.1f, 1));
        Material floor = mat("floor", new Color(0.32f, 0.32f, 0.34f, 1));
        mb.begin();
        boxNode(mb, "wallL", wall, -W / 2f, 0, 0, 0, H / 2f, 0, 0.3f, H, D);
        boxNode(mb, "wallR", wall, W / 2f, 0, 0, 0, H / 2f, 0, 0.3f, H, D);
        boxNode(mb, "wallB", wall, 0, 0, -D / 2f, 0, H / 2f, 0, W, H, 0.3f);
        boxNode(mb, "roof", roof, 0, H, 0, 0, 0.15f, 0, W + 0.5f, 0.3f, D + 0.4f);
        boxNode(mb, "door", door, 0, H - 0.75f, D / 2f - 0.1f, 0, 0.35f, 0, W - 0.3f, 0.7f, 0.12f);
        boxNode(mb, "stripeL", stripe, -W / 2f, 0, D / 2f, 0, H / 2f, 0, 0.34f, H, 0.08f);
        boxNode(mb, "stripeR", stripe, W / 2f, 0, D / 2f, 0, H / 2f, 0, 0.34f, H, 0.08f);
        boxNode(mb, "floor", floor, 0, 0.02f, 0, 0, 0, 0, W - 0.3f, 0.04f, D - 0.3f);
        boxNode(mb, "sign", sign, 0, H + 0.3f, D / 2f - 0.2f, 0, 0.45f, 0, W * 0.8f, 0.9f, 0.2f);
        return mb.end();
    }

    /** Leuchtspur: Einheitsbox von z=0 bis z=1, in x/y zentriert. */
    private static Model tracer(ModelBuilder mb) {
        Material m = new Material("color", ColorAttribute.createDiffuse(1f, 0.9f, 0.4f, 1f),
                ColorAttribute.createEmissive(1f, 0.85f, 0.3f, 1f));
        mb.begin();
        boxNode(mb, "t", m, 0, 0, 0, 0, 0, 0.5f, 1, 1, 1);
        return mb.end();
    }

    /** Setzt die Farbe eines Blaulicht-Materials (an/aus). */
    static void setSiren(Material m, boolean red, boolean on) {
        if (m == null) return;
        ColorAttribute d = (ColorAttribute) m.get(ColorAttribute.Diffuse);
        ColorAttribute e = (ColorAttribute) m.get(ColorAttribute.Emissive);
        if (red) {
            if (d != null) d.color.set(on ? 1f : 0.35f, on ? 0.15f : 0.05f, on ? 0.12f : 0.05f, 1);
            if (e != null) e.color.set(on ? 0.9f : 0f, on ? 0.05f : 0f, on ? 0.05f : 0f, 1);
        } else {
            if (d != null) d.color.set(on ? 0.2f : 0.05f, on ? 0.35f : 0.08f, on ? 1f : 0.35f, 1);
            if (e != null) e.color.set(on ? 0.05f : 0f, on ? 0.2f : 0f, on ? 1f : 0f, 1);
        }
    }
}
