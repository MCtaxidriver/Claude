package ch.blockcity.aircraft;

import ch.blockcity.render.Models;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder;

import static ch.blockcity.render.Models.boxNode;
import static ch.blockcity.render.Models.mat;

/**
 * Klötzchen-Modelle für Flugzeuge, Helikopter, Fallschirm, Helipad und Effekte.
 * Alle Luftfahrzeuge haben den Ursprung im Schwerpunkt (Rumpfmitte), vorwärts = +Z, links = +X.
 * Die Unterkante des Fahrwerks liegt bei y = -gearHeight (siehe PlaneType/HeliType).
 * Materialien: "paint" (Lack), "trim" (Zweitfarbe), "glass", "dark" (Räder/Kufen), "metal".
 * Animierte Nodes: "prop" (dreht um Z), "gear" (wird beim Einfahren skaliert), "rotor" (um Y), "tailrotor" (um X).
 */
public final class AircraftModels {
    private AircraftModels() {}

    static boolean registered(Models models) {
        try { models.get("ac_prop"); return true; } catch (IllegalArgumentException e) { return false; }
    }

    /** Baut alle Modelle einmal und registriert sie bei world.models. */
    public static void registerAll(Models models) {
        if (registered(models)) return;
        ModelBuilder mb = models.builder();
        models.register("ac_prop", propPlane(mb));
        models.register("ac_stunt", stuntPlane(mb));
        models.register("ac_jet", cargoJet(mb));
        models.register("ac_heli", heliSmall(mb));
        models.register("ac_heli_big", heliBig(mb));
        models.register("ac_chute", parachute(mb));
        models.register("ac_pad", helipad(mb));
        models.register("ac_lift", liftMarker(mb));
        models.register("ac_particle", particle(mb));
    }

    private static void box(ModelBuilder mb, String id, Material m, float x, float y, float z, float w, float h, float d) {
        MeshPartBuilder b = mb.part(id, GL20.GL_TRIANGLES, Models.ATTR, m);
        BoxShapeBuilder.build(b, x, y, z, w, h, d);
    }

    private static Material paint() { return mat("paint", new Color(0.9f, 0.9f, 0.92f, 1)); }
    private static Material trim() { return mat("trim", new Color(0.85f, 0.15f, 0.1f, 1)); }
    private static Material glass() { return mat("glass", new Color(0.12f, 0.18f, 0.26f, 1)); }
    private static Material dark() { return mat("dark", new Color(0.07f, 0.07f, 0.08f, 1)); }
    private static Material metal() { return mat("metal", new Color(0.55f, 0.57f, 0.6f, 1)); }

    /** Kleines Propellerflugzeug, Tiefdecker. gearHeight 1.5, Spannweite 10.5, Länge ~8.6. */
    private static Model propPlane(ModelBuilder mb) {
        Material paint = paint(), trim = trim(), glass = glass(), dark = dark(), metal = metal();
        mb.begin();
        boxNode(mb, "body", paint, 0, 0, 0, 0, 0, -0.25f, 1.3f, 1.4f, 6.5f);
        box(mb, "tailcone", paint, 0, 0.15f, -4.0f, 0.75f, 0.85f, 1.1f);
        box(mb, "cowl", trim, 0, -0.05f, 3.35f, 1.15f, 1.15f, 0.8f);
        box(mb, "stripe", trim, 0, 0.1f, -0.6f, 1.34f, 0.22f, 5.6f);
        box(mb, "canopy", glass, 0, 0.95f, 0.75f, 1.0f, 0.55f, 1.9f);
        box(mb, "wing", paint, 0, -0.45f, 0.6f, 10.5f, 0.16f, 1.7f);
        box(mb, "tipL", trim, 4.95f, -0.45f, 0.6f, 0.62f, 0.18f, 1.72f);
        box(mb, "tipR", trim, -4.95f, -0.45f, 0.6f, 0.62f, 0.18f, 1.72f);
        box(mb, "hstab", paint, 0, 0.2f, -4.1f, 3.6f, 0.12f, 0.9f);
        box(mb, "vfin", trim, 0, 1.05f, -4.15f, 0.14f, 1.5f, 1.0f);
        boxNode(mb, "prop", dark, 0, -0.05f, 3.8f, 0, 0, 0.05f, 0.22f, 2.5f, 0.06f);
        box(mb, "spinner", metal, 0, 0, 0.1f, 0.38f, 0.38f, 0.3f);
        boxNode(mb, "gear", dark, 0, 0, 0, 1.3f, -1.2f, 0.4f, 0.26f, 0.6f, 0.6f);
        box(mb, "wheelR", dark, -1.3f, -1.2f, 0.4f, 0.26f, 0.6f, 0.6f);
        box(mb, "wheelN", dark, 0, -1.2f, 2.7f, 0.22f, 0.55f, 0.55f);
        box(mb, "strutL", metal, 1.3f, -0.7f, 0.4f, 0.12f, 0.45f, 0.12f);
        box(mb, "strutR", metal, -1.3f, -0.7f, 0.4f, 0.12f, 0.45f, 0.12f);
        box(mb, "strutN", metal, 0, -0.85f, 2.7f, 0.12f, 0.35f, 0.12f);
        return mb.end();
    }

    /** Doppeldecker für Kunstflug. gearHeight 1.3, Spannweite 8.4. */
    private static Model stuntPlane(ModelBuilder mb) {
        Material paint = paint(), trim = trim(), glass = glass(), dark = dark(), metal = metal();
        Material skin = mat("skin", new Color(0.93f, 0.76f, 0.6f, 1));
        mb.begin();
        boxNode(mb, "body", paint, 0, 0, 0, 0, 0, -0.3f, 1.0f, 1.1f, 5.4f);
        box(mb, "tailcone", paint, 0, 0.15f, -3.5f, 0.6f, 0.7f, 1.0f);
        box(mb, "cowl", trim, 0, 0, 2.7f, 1.05f, 1.05f, 0.7f);
        box(mb, "stripe", trim, 0, 0.2f, -0.8f, 1.04f, 0.2f, 4.2f);
        box(mb, "wingLow", paint, 0, -0.4f, 0.5f, 8.0f, 0.14f, 1.4f);
        box(mb, "wingTop", trim, 0, 1.25f, 0.7f, 8.4f, 0.14f, 1.4f);
        box(mb, "strutL", metal, 3.0f, 0.42f, 0.6f, 0.1f, 1.55f, 0.1f);
        box(mb, "strutR", metal, -3.0f, 0.42f, 0.6f, 0.1f, 1.55f, 0.1f);
        box(mb, "cabL", metal, 0.42f, 0.85f, 0.7f, 0.08f, 0.7f, 0.08f);
        box(mb, "cabR", metal, -0.42f, 0.85f, 0.7f, 0.08f, 0.7f, 0.08f);
        box(mb, "shield", glass, 0, 0.7f, -0.15f, 0.7f, 0.3f, 0.08f);
        box(mb, "pilot", skin, 0, 0.75f, -0.75f, 0.36f, 0.4f, 0.36f);
        box(mb, "helmet", dark, 0, 0.98f, -0.77f, 0.4f, 0.14f, 0.4f);
        box(mb, "hstab", paint, 0, 0.2f, -3.55f, 3.0f, 0.12f, 0.8f);
        box(mb, "vfin", trim, 0, 0.95f, -3.6f, 0.12f, 1.3f, 0.9f);
        boxNode(mb, "prop", dark, 0, 0, 3.1f, 0, 0, 0.05f, 0.2f, 2.2f, 0.06f);
        box(mb, "spinner", trim, 0, 0, 0.12f, 0.32f, 0.32f, 0.3f);
        boxNode(mb, "gear", dark, 0, 0, 0, 0.9f, -1.0f, 1.0f, 0.24f, 0.6f, 0.6f);
        box(mb, "wheelR", dark, -0.9f, -1.0f, 1.0f, 0.24f, 0.6f, 0.6f);
        box(mb, "gstrutL", metal, 0.75f, -0.6f, 1.0f, 0.1f, 0.4f, 0.1f);
        box(mb, "gstrutR", metal, -0.75f, -0.6f, 1.0f, 0.1f, 0.4f, 0.1f);
        box(mb, "skid", metal, 0, -0.45f, -3.7f, 0.1f, 0.3f, 0.3f);
        return mb.end();
    }

    /** Frachtjet mit T-Leitwerk und zwei Triebwerken. gearHeight 2.2, Spannweite 20, Länge ~17.5. */
    private static Model cargoJet(ModelBuilder mb) {
        Material paint = paint(), trim = trim(), glass = glass(), dark = dark(), metal = metal();
        mb.begin();
        boxNode(mb, "body", paint, 0, 0, 0, 0, 0, -0.5f, 2.6f, 2.8f, 13f);
        box(mb, "nose", paint, 0, -0.2f, 6.9f, 2.0f, 2.1f, 1.8f);
        box(mb, "nosetip", paint, 0, -0.3f, 8.0f, 1.2f, 1.2f, 0.6f);
        box(mb, "cockpit", glass, 0, 0.55f, 7.0f, 2.05f, 0.45f, 1.3f);
        box(mb, "tailcone", paint, 0, 0.45f, -8.2f, 1.6f, 1.8f, 2.4f);
        box(mb, "stripe", trim, 0, 0.35f, -0.5f, 2.64f, 0.35f, 13.1f);
        box(mb, "belly", metal, 0, -1.25f, -0.5f, 2.3f, 0.4f, 9f);
        box(mb, "wingIn", paint, 0, -0.8f, 0.3f, 10f, 0.32f, 4.2f);
        box(mb, "wingOutL", paint, 7.5f, -0.75f, -0.9f, 5.2f, 0.26f, 3.0f);
        box(mb, "wingOutR", paint, -7.5f, -0.75f, -0.9f, 5.2f, 0.26f, 3.0f);
        box(mb, "tipL", trim, 10.05f, -0.4f, -1.5f, 0.2f, 0.9f, 1.6f);
        box(mb, "tipR", trim, -10.05f, -0.4f, -1.5f, 0.2f, 0.9f, 1.6f);
        box(mb, "engL", metal, 4.3f, -1.75f, 1.6f, 1.3f, 1.3f, 3.6f);
        box(mb, "engR", metal, -4.3f, -1.75f, 1.6f, 1.3f, 1.3f, 3.6f);
        box(mb, "intakeL", dark, 4.3f, -1.75f, 3.42f, 1.0f, 1.0f, 0.06f);
        box(mb, "intakeR", dark, -4.3f, -1.75f, 3.42f, 1.0f, 1.0f, 0.06f);
        box(mb, "vfin", trim, 0, 3.0f, -8.0f, 0.32f, 3.6f, 3.0f);
        box(mb, "hstab", paint, 0, 4.8f, -8.7f, 8f, 0.22f, 1.8f);
        boxNode(mb, "gear", dark, 0, 0, 0, 1.6f, -1.85f, -0.4f, 0.5f, 0.7f, 0.7f);
        box(mb, "w2", dark, 1.6f, -1.85f, -1.3f, 0.5f, 0.7f, 0.7f);
        box(mb, "w3", dark, -1.6f, -1.85f, -0.4f, 0.5f, 0.7f, 0.7f);
        box(mb, "w4", dark, -1.6f, -1.85f, -1.3f, 0.5f, 0.7f, 0.7f);
        box(mb, "wn", dark, 0, -1.85f, 5.6f, 0.4f, 0.7f, 0.7f);
        box(mb, "sn", metal, 0, -1.5f, 5.6f, 0.15f, 0.3f, 0.15f);
        return mb.end();
    }

    /** Kleiner Helikopter mit Kufen. gearHeight 1.2, Rotor 9.5 m. */
    private static Model heliSmall(ModelBuilder mb) {
        Material paint = paint(), trim = trim(), glass = glass(), dark = dark(), metal = metal();
        mb.begin();
        boxNode(mb, "body", paint, 0, 0, 0, 0, 0, 0.3f, 2.0f, 1.9f, 3.2f);
        box(mb, "nose", glass, 0, -0.1f, 2.15f, 1.8f, 1.3f, 0.9f);
        box(mb, "side", glass, 0, 0.35f, 0.9f, 2.04f, 0.6f, 1.0f);
        box(mb, "stripe", trim, 0, -0.45f, 0.2f, 2.04f, 0.3f, 3.0f);
        box(mb, "boom", paint, 0, 0.4f, -3.5f, 0.45f, 0.45f, 4.6f);
        box(mb, "fin", trim, 0, 1.0f, -5.6f, 0.12f, 1.3f, 0.7f);
        box(mb, "hfin", trim, 0, 0.45f, -5.0f, 1.4f, 0.08f, 0.5f);
        box(mb, "mast", metal, 0, 1.2f, 0.3f, 0.3f, 0.5f, 0.3f);
        box(mb, "skidL", dark, 0.95f, -1.12f, 0.2f, 0.14f, 0.14f, 3.8f);
        box(mb, "skidR", dark, -0.95f, -1.12f, 0.2f, 0.14f, 0.14f, 3.8f);
        box(mb, "s1", dark, 0.85f, -1.0f, -0.5f, 0.1f, 0.25f, 0.1f);
        box(mb, "s2", dark, -0.85f, -1.0f, -0.5f, 0.1f, 0.25f, 0.1f);
        box(mb, "s3", dark, 0.85f, -1.0f, 1.2f, 0.1f, 0.25f, 0.1f);
        box(mb, "s4", dark, -0.85f, -1.0f, 1.2f, 0.1f, 0.25f, 0.1f);
        boxNode(mb, "rotor", dark, 0, 1.5f, 0.3f, 0, 0, 0, 9.5f, 0.07f, 0.32f);
        box(mb, "rotor2", dark, 0, 0, 0, 0.32f, 0.07f, 9.5f);
        box(mb, "hub", metal, 0, 0.05f, 0, 0.45f, 0.18f, 0.45f);
        boxNode(mb, "tailrotor", dark, 0.3f, 1.0f, -5.6f, 0, 0, 0, 0.05f, 1.5f, 0.2f);
        return mb.end();
    }

    /** Grosser Transport-Helikopter mit Rädern. gearHeight 1.6, Rotor 14 m. */
    private static Model heliBig(ModelBuilder mb) {
        Material paint = paint(), trim = trim(), glass = glass(), dark = dark(), metal = metal();
        mb.begin();
        boxNode(mb, "body", paint, 0, 0, 0, 0, 0, 0, 2.7f, 2.5f, 6.0f);
        box(mb, "nose", glass, 0, 0.1f, 3.45f, 2.3f, 1.6f, 0.9f);
        box(mb, "chin", paint, 0, -0.85f, 3.4f, 2.3f, 0.8f, 1.0f);
        box(mb, "door", glass, 1.36f, 0.3f, 0.6f, 0.05f, 0.8f, 2.6f);
        box(mb, "door2", glass, -1.36f, 0.3f, 0.6f, 0.05f, 0.8f, 2.6f);
        box(mb, "stripe", trim, 0, -0.6f, 0, 2.74f, 0.4f, 6.04f);
        box(mb, "hump", metal, 0, 1.5f, 0.2f, 1.6f, 0.6f, 3.2f);
        box(mb, "boom", paint, 0, 0.6f, -5.6f, 0.7f, 0.8f, 5.6f);
        box(mb, "fin", trim, 0, 1.7f, -8.2f, 0.16f, 2.0f, 1.1f);
        box(mb, "hfin", trim, 0, 0.7f, -7.6f, 2.4f, 0.1f, 0.7f);
        box(mb, "w1", dark, 1.2f, -1.35f, 1.8f, 0.3f, 0.6f, 0.6f);
        box(mb, "w2", dark, -1.2f, -1.35f, 1.8f, 0.3f, 0.6f, 0.6f);
        box(mb, "w3", dark, 1.5f, -1.35f, -1.6f, 0.35f, 0.6f, 0.6f);
        box(mb, "w4", dark, -1.5f, -1.35f, -1.6f, 0.35f, 0.6f, 0.6f);
        boxNode(mb, "rotor", dark, 0, 2.05f, 0.2f, 0, 0, 0, 14f, 0.09f, 0.45f);
        box(mb, "rotor2", dark, 0, 0, 0, 0.45f, 0.09f, 14f);
        box(mb, "hub", metal, 0, 0.06f, 0, 0.6f, 0.22f, 0.6f);
        boxNode(mb, "tailrotor", dark, 0.35f, 1.9f, -8.2f, 0, 0, 0, 0.06f, 2.4f, 0.26f);
        return mb.end();
    }

    /** Fallschirm über dem Spieler (Ursprung bei den Füssen). */
    private static Model parachute(ModelBuilder mb) {
        Material a = mat("paint", new Color(1f, 0.45f, 0.1f, 1));
        Material b = mat("trim", new Color(1f, 1f, 1f, 1));
        Material cord = mat("dark", new Color(0.2f, 0.2f, 0.2f, 1));
        mb.begin();
        boxNode(mb, "canopy", a, 0, 0, 0, 0, 4.6f, 0, 1.4f, 0.35f, 2.8f);
        box(mb, "c2", b, 1.35f, 4.5f, 0, 1.3f, 0.35f, 2.8f);
        box(mb, "c3", b, -1.35f, 4.5f, 0, 1.3f, 0.35f, 2.8f);
        box(mb, "c4", a, 2.45f, 4.2f, 0, 0.9f, 0.35f, 2.8f);
        box(mb, "c5", a, -2.45f, 4.2f, 0, 0.9f, 0.35f, 2.8f);
        box(mb, "cordL", cord, 0.33f, 2.9f, 0, 0.04f, 2.6f, 0.04f);
        box(mb, "cordR", cord, -0.33f, 2.9f, 0, 0.04f, 2.6f, 0.04f);
        return mb.end();
    }

    /** Helipad: dunkle Platte mit gelbem H. */
    private static Model helipad(ModelBuilder mb) {
        Material base = mat("paint", new Color(0.22f, 0.23f, 0.25f, 1));
        Material h = mat("trim", new Color(1f, 0.85f, 0.15f, 1));
        mb.begin();
        boxNode(mb, "pad", base, 0, 0, 0, 0, 0.04f, 0, 9f, 0.08f, 9f);
        box(mb, "h1", h, 1.4f, 0.09f, 0, 0.6f, 0.04f, 4.2f);
        box(mb, "h2", h, -1.4f, 0.09f, 0, 0.6f, 0.04f, 4.2f);
        box(mb, "h3", h, 0, 0.09f, 0, 2.2f, 0.04f, 0.6f);
        box(mb, "ringN", h, 0, 0.09f, 4.2f, 8.4f, 0.04f, 0.3f);
        box(mb, "ringS", h, 0, 0.09f, -4.2f, 8.4f, 0.04f, 0.3f);
        box(mb, "ringE", h, 4.2f, 0.09f, 0, 0.3f, 0.04f, 8.4f);
        box(mb, "ringW", h, -4.2f, 0.09f, 0, 0.3f, 0.04f, 8.4f);
        return mb.end();
    }

    /** Leuchtender Lift-Rahmen (Dachlift). */
    private static Model liftMarker(ModelBuilder mb) {
        Material c = mat("paint", new Color(0.3f, 0.95f, 1f, 1));
        mb.begin();
        boxNode(mb, "frameL", c, 0, 0, 0, 0.75f, 1.25f, 0, 0.14f, 2.5f, 0.14f);
        box(mb, "frameR", c, -0.75f, 1.25f, 0, 0.14f, 2.5f, 0.14f);
        box(mb, "frameT", c, 0, 2.5f, 0, 1.64f, 0.14f, 0.14f);
        box(mb, "floor", c, 0, 0.03f, 0, 1.64f, 0.06f, 1.64f);
        box(mb, "arrow", c, 0, 3.1f, 0, 0.4f, 0.4f, 0.4f);
        return mb.end();
    }

    /** Partikel (Einheitswürfel, Mitte im Ursprung) für Feuer/Rauch. Material "color". */
    private static Model particle(ModelBuilder mb) {
        mb.begin();
        boxNode(mb, "p", mat("color", Color.WHITE), 0, 0, 0, 0, 0, 0, 1, 1, 1);
        return mb.end();
    }
}
