package ch.blockcity.boats;

import ch.blockcity.render.Models;
import ch.blockcity.vehicles.ShellBuilder;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;

/** Boots-Modelle (Wasserlinie bei y=0, vorwärts +Z). Ein Node "shell" mit wenigen MeshParts + Rauch/Feuer-Nodes. */
final class BoatModels {
    private BoatModels() {}

    static final String SPEED = "boat_speed", JET = "boat_jet", FISH = "boat_fish";

    static void registerAll(Models M) {
        reg(M, SPEED);
        reg(M, JET);
        reg(M, FISH);
    }

    private static void reg(Models M, String name) {
        try { M.get(name); } catch (IllegalArgumentException e) { M.register(name, build(M, name)); }
    }

    private static Material mat(String id, float r, float g, float b) { return Models.mat(id, new Color(r, g, b, 1f)); }

    private static Model build(Models M, String name) {
        ModelBuilder mb = M.builder();
        Material paint = mat("paint", 0.9f, 0.15f, 0.1f);
        Material hull = mat("hull", 0.93f, 0.93f, 0.95f);
        Material glass = mat("glass", 0.16f, 0.25f, 0.34f);
        Material dark = mat("dark", 0.1f, 0.1f, 0.12f);
        Material light = Models.mat("light", new Color(1f, 0.95f, 0.7f, 1f));
        light.set(ColorAttribute.createEmissive(0, 0, 0, 1));
        Material tail = mat("tail", 0.8f, 0.1f, 0.1f);
        Material smoke = mat("smoke", 0.13f, 0.13f, 0.13f);
        Material flame = mat("flame", 1f, 0.5f, 0.06f);
        ShellBuilder s = new ShellBuilder();
        float L;
        if (name.equals(SPEED)) {
            L = 6.2f;
            s.box(hull, 0, -0.05f, -0.4f, 2.1f, 0.7f, 5.2f);
            s.box(hull, 0, -0.05f, 2.55f, 1.5f, 0.7f, 0.7f);
            s.box(hull, 0, -0.05f, 3.0f, 0.8f, 0.7f, 0.4f);
            s.box(paint, 0, 0.33f, -0.4f, 2.18f, 0.14f, 5.3f);
            s.box(paint, 0, 0.33f, 2.55f, 1.58f, 0.14f, 0.76f);
            s.box(paint, 0, 0.33f, 3.0f, 0.88f, 0.14f, 0.46f);
            s.box(dark, 0, 0.42f, -0.8f, 1.7f, 0.04f, 3.0f);
            s.box(dark, 0, 0.5f, -1.0f, 1.6f, 0.26f, 0.55f);
            s.box(dark, 0, 0.75f, -1.3f, 1.6f, 0.4f, 0.12f);
            s.box(paint, 0, 0.7f, 0.55f, 1.5f, 0.5f, 0.5f);
            s.box(dark, 0, 1.0f, 0.55f, 0.5f, 0.1f, 0.25f);
            s.box(glass, 0, 1.15f, 0.95f, 1.5f, 0.45f, 0.07f);
            s.box(dark, -0.76f, 1.15f, 0.95f, 0.05f, 0.5f, 0.1f);
            s.box(dark, 0.76f, 1.15f, 0.95f, 0.05f, 0.5f, 0.1f);
            s.box(dark, 0, 0.35f, -3.4f, 0.5f, 0.9f, 0.55f);
            s.box(dark, 0, -0.35f, -3.6f, 0.12f, 0.5f, 0.3f);
            s.box(light, 0, 0.5f, 3.2f, 0.25f, 0.12f, 0.06f);
            s.box(tail, 0, 0.5f, -3.01f, 0.5f, 0.08f, 0.05f);
        } else if (name.equals(JET)) {
            L = 2.6f;
            s.box(hull, 0, -0.1f, 0, 1.0f, 0.4f, 2.4f);
            s.box(hull, 0, -0.1f, 1.35f, 0.6f, 0.4f, 0.4f);
            s.box(paint, 0, 0.22f, 0.3f, 0.92f, 0.28f, 1.7f);
            s.box(paint, 0, 0.2f, 1.05f, 0.7f, 0.24f, 0.7f);
            s.box(dark, 0, 0.42f, -0.5f, 0.42f, 0.12f, 1.0f);
            s.box(dark, 0, 0.62f, 0.5f, 0.12f, 0.45f, 0.12f);
            s.box(dark, 0, 0.88f, 0.55f, 0.75f, 0.06f, 0.07f);
            s.box(glass, 0, 0.78f, 0.7f, 0.4f, 0.25f, 0.05f);
            s.box(dark, 0, 0.1f, -1.25f, 0.8f, 0.2f, 0.12f);
            s.box(light, 0, 0.34f, 1.43f, 0.3f, 0.1f, 0.05f);
            s.box(tail, 0, 0.3f, -1.21f, 0.4f, 0.08f, 0.05f);
        } else {
            L = 5.0f;
            s.box(hull, 0, -0.1f, -0.2f, 2.0f, 0.9f, 4.0f);
            s.box(hull, 0, -0.1f, 2.1f, 1.4f, 0.9f, 0.7f);
            s.box(hull, 0, -0.1f, 2.6f, 0.7f, 0.9f, 0.4f);
            s.box(paint, 0, 0.42f, -0.2f, 2.08f, 0.14f, 4.1f);
            s.box(paint, 0, 0.42f, 2.1f, 1.48f, 0.14f, 0.78f);
            s.box(dark, 0, 0.4f, -0.5f, 1.7f, 0.04f, 3.4f);
            s.box(paint, 0, 1.0f, 0.5f, 1.6f, 1.1f, 1.5f);
            s.box(glass, 0, 1.25f, 0.5f, 1.64f, 0.45f, 1.1f);
            s.box(glass, 0, 1.25f, 1.26f, 1.2f, 0.45f, 0.05f);
            s.box(dark, 0, 1.62f, 0.5f, 1.8f, 0.1f, 1.8f);
            s.box(hull, 0, 2.25f, 0.2f, 0.08f, 1.2f, 0.08f);
            s.box(light, 0, 2.9f, 0.2f, 0.14f, 0.14f, 0.14f);
            s.box(dark, -0.8f, 0.7f, -1.7f, 0.06f, 0.5f, 0.06f);
            s.box(dark, 0.8f, 0.7f, -1.7f, 0.06f, 0.5f, 0.06f);
            s.box(dark, 0, 0.35f, -2.4f, 0.4f, 0.7f, 0.4f);
            s.box(light, 0, 0.55f, 2.45f, 0.2f, 0.1f, 0.05f);
            s.box(tail, 0, 0.55f, -2.21f, 0.4f, 0.08f, 0.05f);
        }
        mb.begin();
        s.build(mb, "shell");
        for (int i = 0; i < 3; i++) Models.boxNode(mb, "smoke" + i, smoke, 0, 0.8f, -L * 0.3f, 0, 0, 0, 0.6f, 0.6f, 0.6f);
        for (int i = 0; i < 2; i++) Models.boxNode(mb, "flame" + i, flame, 0, 0.8f, 0, 0, 0, 0, 0.5f, 0.5f, 0.5f);
        return mb.end();
    }
}
