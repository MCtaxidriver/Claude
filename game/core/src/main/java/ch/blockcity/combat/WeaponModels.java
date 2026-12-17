package ch.blockcity.combat;

import ch.blockcity.render.Models;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder;

/**
 * Klötzchen-Modelle für Waffen und Effekte. Waffen: Ursprung = Griff/Hand, Lauf zeigt nach +Z, oben = +Y.
 * Namen in Models: "combat_fx" (zentrierter Einheitswürfel mit Diffuse+Emissive), "combat_w_<key>".
 */
final class WeaponModels {
    private WeaponModels() {}

    static final String FX = "combat_fx";

    static void registerAll(Models models) {
        ModelBuilder mb = models.builder();
        Material fx = new Material("fx", ColorAttribute.createDiffuse(Color.WHITE), ColorAttribute.createEmissive(Color.BLACK));
        models.register(FX, mb.createBox(1f, 1f, 1f, fx, Models.ATTR));
        for (Weapon w : Weapon.ALL) {
            if (w.id == Weapon.FISTS) continue;
            models.register("combat_w_" + w.key, build(mb, w));
        }
    }

    private static Model build(ModelBuilder mb, Weapon w) {
        Material metal = new Material("metal", ColorAttribute.createDiffuse(new Color(w.r, w.g, w.b, 1)));
        Material dark = new Material("dark", ColorAttribute.createDiffuse(new Color(0.08f, 0.08f, 0.09f, 1)));
        Material wood = new Material("wood", ColorAttribute.createDiffuse(new Color(0.5f, 0.32f, 0.16f, 1)));
        float L = w.length;
        float[] m, d, h; // Boxen je Material: cx, cy, cz, w, h, d
        switch (w.id) {
            case Weapon.BAT:
                m = new float[0];
                d = new float[]{0, 0, 0.02f, 0.05f, 0.05f, 0.14f};
                h = new float[]{0, 0, 0.25f, 0.06f, 0.06f, 0.36f, 0, 0, 0.62f, 0.09f, 0.09f, 0.42f};
                break;
            case Weapon.PISTOL:
                m = new float[]{0, 0.05f, 0.07f, 0.06f, 0.07f, L};
                d = new float[]{0, -0.03f, 0, 0.05f, 0.13f, 0.06f, 0, 0.05f, 0.07f + L / 2f, 0.03f, 0.03f, 0.03f};
                h = new float[0];
                break;
            case Weapon.SMG:
                m = new float[]{0, 0.05f, 0.1f, 0.07f, 0.09f, L};
                d = new float[]{0, -0.04f, 0, 0.05f, 0.13f, 0.06f, 0, -0.08f, 0.14f, 0.04f, 0.18f, 0.05f,
                        0, 0.05f, 0.1f + L / 2f + 0.06f, 0.03f, 0.03f, 0.12f};
                h = new float[0];
                break;
            case Weapon.SHOTGUN:
                m = new float[]{0, 0.06f, 0.2f + L * 0.25f + 0.15f, 0.05f, 0.05f, L * 0.6f};
                d = new float[]{0, 0.04f, 0.2f, 0.07f, 0.08f, L * 0.5f};
                h = new float[]{0, -0.03f, -0.12f, 0.06f, 0.1f, 0.3f, 0, 0.0f, 0.36f, 0.06f, 0.05f, 0.18f};
                break;
            case Weapon.RIFLE:
                m = new float[]{0, 0.05f, 0.18f, 0.07f, 0.1f, L * 0.55f};
                d = new float[]{0, -0.02f, -0.15f, 0.06f, 0.1f, 0.26f, 0, -0.08f, 0.2f, 0.05f, 0.2f, 0.07f,
                        0, 0.06f, 0.18f + L * 0.4f, 0.035f, 0.035f, L * 0.35f, 0, 0.12f, 0.15f, 0.03f, 0.04f, 0.12f};
                h = new float[0];
                break;
            case Weapon.SNIPER:
                m = new float[]{0, 0.05f, 0.2f, 0.06f, 0.08f, L * 0.45f};
                d = new float[]{0, 0.06f, 0.2f + L * 0.45f, 0.03f, 0.03f, L * 0.55f, 0, 0.14f, 0.15f, 0.05f, 0.05f, 0.26f};
                h = new float[]{0, -0.02f, -0.15f, 0.06f, 0.11f, 0.3f};
                break;
            case Weapon.ROCKET_LAUNCHER:
                m = new float[]{0, 0.1f, 0.15f, 0.16f, 0.16f, L};
                d = new float[]{0, -0.06f, 0, 0.05f, 0.14f, 0.06f, 0, 0.1f, 0.15f + L / 2f, 0.18f, 0.18f, 0.06f,
                        0, 0.21f, 0.1f, 0.04f, 0.06f, 0.1f};
                h = new float[0];
                break;
            case Weapon.KATANA:
                m = new float[]{0, 0, 0.5f, 0.02f, 0.07f, 0.8f};
                d = new float[]{0, 0, 0.08f, 0.05f, 0.05f, 0.2f, 0, 0, 0.17f, 0.04f, 0.14f, 0.03f};
                h = new float[0];
                break;
            case Weapon.MINIGUN:
                m = new float[]{0, 0.05f, 0.3f, 0.05f, 0.05f, L, 0.06f, 0.05f, 0.3f, 0.05f, 0.05f, L, -0.06f, 0.05f, 0.3f, 0.05f, 0.05f, L,
                        0, 0.11f, 0.3f, 0.05f, 0.05f, L, 0, -0.01f, 0.3f, 0.05f, 0.05f, L};
                d = new float[]{0, -0.04f, 0, 0.05f, 0.13f, 0.06f, 0, 0.05f, 0.1f, 0.2f, 0.2f, 0.2f, 0, 0.05f, 0.3f + L / 2f, 0.16f, 0.16f, 0.04f,
                        0, 0.2f, 0.1f, 0.03f, 0.1f, 0.12f};
                h = new float[0];
                break;
            case Weapon.REVOLVER:
                m = new float[]{0, 0.05f, 0.07f, 0.05f, 0.05f, L + 0.1f};
                d = new float[]{0, -0.03f, 0, 0.05f, 0.14f, 0.06f, 0, 0.05f, 0.03f, 0.08f, 0.09f, 0.09f};
                h = new float[0];
                break;
            case Weapon.GRENADE:
            default:
                m = new float[]{0, 0.02f, 0.03f, 0.1f, 0.12f, 0.1f};
                d = new float[]{0, 0.1f, 0.03f, 0.04f, 0.04f, 0.04f};
                h = new float[0];
                break;
        }
        mb.begin();
        emit(mb, "metal", metal, m);
        emit(mb, "dark", dark, d);
        emit(mb, "wood", wood, h);
        return mb.end();
    }

    /** Ein Part pro Material, nacheinander (MeshBuilder verträgt keine verschachtelten Parts). */
    private static void emit(ModelBuilder mb, String id, Material mat, float[] boxes) {
        if (boxes.length == 0) return;
        MeshPartBuilder b = mb.part(id, GL20.GL_TRIANGLES, Models.ATTR, mat);
        for (int i = 0; i + 5 < boxes.length; i += 6)
            BoxShapeBuilder.build(b, boxes[i], boxes[i + 1], boxes[i + 2], boxes[i + 3], boxes[i + 4], boxes[i + 5]);
    }
}
