package ch.blockcity.aircraft;

import ch.blockcity.render.Models;
import ch.blockcity.vehicles.ShellBuilder;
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
        models.register("ac_f35", tarnkappe());
        models.register("ac_linie", linienjet());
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

    private static Material hell() { return mat("schein", new Color(.32f, .5f, .64f, 1)); }
    private static Material rot() { return mat("rotL", new Color(1f, .15f, .1f, 1)); }
    private static Material gruen() { return mat("gruenL", new Color(.15f, 1f, .3f, 1)); }
    private static Material weiss() { return mat("weissL", new Color(.96f, .96f, .97f, 1)); }
    /** Fahrwerk: Räder mit Felge, Strebe und Verkleidung. Der Knoten "gear" klappt ein. */
    private static void raeder(ModelBuilder mb, Material reifen, Material felge, Material strebe, float unten, float[]... rad) {
        ShellBuilder s = new ShellBuilder();
        for (float[] r : rad) { float q = r[2], b = r[3], y = -unten + q; s.scheibe(reifen, r[0] - b / 2, y, r[1], q, b); s.scheibe(felge, r[0] - b / 2 - .012f, y, r[1], q * .55f, b + .024f); s.box(strebe, r[0], (y + r[4]) / 2, r[1], b * .45f, Math.abs(r[4] - y), b * .5f); }
        s.build(mb, "gear");
    }

    /** Kleines Propellerflugzeug, Tiefdecker. gearHeight 1.5, Spannweite 10.5, Länge ~8.6. */
    private static Model propPlane(ModelBuilder mb) {
        Material paint = paint(), trim = trim(), glass = glass(), dark = dark(), metal = metal(), hell = hell();
        mb.begin(); ShellBuilder s = new ShellBuilder();
        s.rumpf(paint, new float[]{2.1f, 3.2f, 1.12f, 1.1f, -.02f}, new float[]{.2f, 2.1f, 1.26f, 1.24f, 0}, new float[]{-1.7f, .2f, 1.2f, 1.2f, .02f}, new float[]{-2.7f, -1.7f, .98f, 1, .08f}, new float[]{-3.6f, -2.7f, .74f, .8f, .14f}, new float[]{-4.5f, -3.6f, .46f, .56f, .2f});
        s.box(trim, 0, -.05f, 3.28f, 1.02f, 1, .3f); s.box(trim, 0, -.05f, 3.46f, .8f, .8f, .12f); s.paar(dark, .3f, -.02f, 3.44f, .24f, .3f, .02f); s.box(dark, 0, -.42f, 3.44f, .34f, .12f, .02f); s.paar(dark, .57f, -.3f, 2.5f, .02f, .12f, .5f); s.box(metal, .42f, -.62f, 2.3f, .09f, .09f, .5f);
        s.paar(trim, .634f, .06f, .3f, .012f, .22f, 3.8f); s.paar(trim, .5f, .1f, -2.2f, .02f, .18f, 1); s.paar(trim, .634f, -.14f, .3f, .012f, .06f, 3.8f);
        // Kanzel mit Rahmen
        s.box(glass, 0, .78f, 1.32f, .92f, .34f, .5f); s.box(glass, 0, .92f, .5f, 1.02f, .62f, 1.24f); s.box(glass, 0, .82f, -.4f, .88f, .42f, .6f); s.box(paint, 0, 1.25f, .5f, .84f, .05f, 1.1f); for (float z : new float[]{1.1f, .5f, -.1f}) s.box(paint, 0, .93f, z, 1.05f, .66f, .06f); s.paar(hell, .515f, .98f, .84f, .006f, .4f, .1f); s.box(hell, -.2f, .82f, 1.574f, .1f, .22f, .006f);
        // Flügel mit Klappen und Randlichtern
        s.fluegel(paint, new float[]{.5f, 2.2f, -.46f, .6f, 1.9f, .2f}, new float[]{2.2f, 4, -.4f, .58f, 1.65f, .16f}, new float[]{4, 4.7f, -.35f, .55f, 1.4f, .13f}); s.fluegel(trim, new float[]{4.7f, 5.25f, -.33f, .5f, 1.2f, .13f}); s.paar(dark, 2.4f, -.33f, -.16f, 2.6f, .02f, .02f); s.paar(dark, 4.02f, -.34f, .0f, .02f, .15f, .9f);
        s.box(rot(), 5.27f, -.33f, .9f, .06f, .1f, .2f); s.box(gruen(), -5.27f, -.33f, .9f, .06f, .1f, .2f); s.box(weiss(), 1.6f, -.45f, 1.56f, .24f, .1f, .03f); s.box(dark, -1.05f, -.35f, .7f, .5f, .012f, .9f);
        // Leitwerk
        s.fluegel(paint, new float[]{.15f, 1.2f, .24f, -4.1f, .95f, .12f}, new float[]{1.2f, 1.8f, .24f, -4.18f, .72f, .1f}); s.fluegel(trim, new float[]{.3f, 1.75f, .245f, -4.6f, .16f, .09f});
        s.box(trim, 0, .62f, -4.05f, .14f, .4f, 1); s.box(trim, 0, 1, -4.22f, .13f, .4f, .82f); s.box(trim, 0, 1.4f, -4.36f, .12f, .42f, .62f); s.box(paint, 0, 1.68f, -4.42f, .13f, .14f, .54f); s.box(paint, 0, .98f, -4.68f, .1f, .8f, .1f); s.box(rot(), 0, 1.79f, -4.4f, .08f, .08f, .08f); s.box(metal, 0, .98f, -1.2f, .03f, .5f, .03f);
        s.build(mb, "body");
        ShellBuilder q = new ShellBuilder(); q.box(dark, 0, .62f, 0, .2f, 1.16f, .05f); q.box(dark, 0, -.62f, 0, .2f, 1.16f, .05f); q.box(trim, 0, 1.2f, 0, .2f, .16f, .055f); q.box(trim, 0, -1.2f, 0, .2f, .16f, .055f); q.box(metal, 0, 0, .06f, .36f, .36f, .2f); q.box(metal, 0, 0, .2f, .24f, .24f, .14f); q.box(metal, 0, 0, .3f, .12f, .12f, .1f); q.build(mb, "prop").translation.set(0, -.05f, 3.6f);
        raeder(mb, dark, metal, metal, 1.5f, new float[]{1.35f, .4f, .29f, .22f, -.4f}, new float[]{-1.35f, .4f, .29f, .22f, -.4f}, new float[]{0, 2.7f, .26f, .2f, -.5f});
        return mb.end();
    }

    /** Doppeldecker für Kunstflug. gearHeight 1.3, Spannweite 8.4. */
    private static Model stuntPlane(ModelBuilder mb) {
        Material paint = paint(), trim = trim(), glass = glass(), dark = dark(), metal = metal(), leder = mat("leder", new Color(.36f, .2f, .1f, 1));
        Material skin = mat("skin", new Color(0.93f, 0.76f, 0.6f, 1));
        mb.begin(); ShellBuilder s = new ShellBuilder();
        s.rumpf(paint, new float[]{1.2f, 2.45f, .98f, .98f, 0}, new float[]{-1.4f, 1.2f, .94f, 1, 0}, new float[]{-2.4f, -1.4f, .76f, .84f, .06f}, new float[]{-3.3f, -2.4f, .54f, .62f, .13f}, new float[]{-3.95f, -3.3f, .34f, .42f, .19f});
        // Sternmotor: Ring mit neun Zylindern
        s.scheibeZ(trim, 0, 0, 2.45f, .56f, .5f); s.scheibeZ(dark, 0, 0, 2.93f, .47f, .03f); for (int k = 0; k < 8; k++) s.box(metal, .31f * MathUtilsSin(k * 45), .31f * MathUtilsSin(k * 45 + 90), 2.95f, .13f, .13f, .1f); s.paar(metal, .36f, -.52f, 1.9f, .09f, .09f, .9f);
        for (int k = 0; k < 5; k++) s.paar(k % 2 == 0 ? trim : weiss(), .474f, .12f, .6f - k * .42f, .012f, .34f, .42f); s.paar(trim, .385f, .14f, -1.9f, .012f, .26f, .9f);
        // Flügel mit Sonnenstrahlen, Streben und Spanndrähten
        s.fluegel(paint, new float[]{.4f, 3.3f, -.42f, .5f, 1.4f, .13f}, new float[]{3.3f, 4, -.38f, .46f, 1.1f, .11f}); s.box(trim, 0, 1.25f, .7f, 5.6f, .13f, 1.4f); s.paar(trim, 3.3f, 1.25f, .68f, 1, .12f, 1.2f); s.paar(trim, 4, 1.25f, .64f, .42f, .1f, .84f);
        for (int k = -2; k <= 2; k++) s.box(weiss(), k * 1.35f, 1.322f, .7f, .42f, .012f, 1.38f); s.paar(trim, 2.2f, -.35f, .5f, .4f, .012f, 1.36f); s.paar(trim, 3.1f, -.35f, .5f, .3f, .012f, 1.36f);
        for (float z : new float[]{.15f, .95f}) { s.paar(metal, 2.9f, .42f, z, .07f, 1.56f, .1f); s.paar(metal, .4f, .84f, z, .06f, .74f, .07f); }
        // Offenes Cockpit mit Pilot
        s.box(dark, 0, .51f, -.7f, .66f, .03f, .9f); s.box(leder, 0, .54f, -.24f, .7f, .07f, .07f); s.box(leder, 0, .54f, -1.16f, .7f, .07f, .07f); s.paar(leder, .34f, .54f, -.7f, .07f, .07f, .92f); s.box(glass, 0, .68f, -.18f, .56f, .28f, .04f); s.paar(glass, .27f, .66f, -.28f, .03f, .22f, .2f); s.box(paint, 0, .56f, -1.5f, .5f, .22f, .6f);
        s.box(leder, 0, .56f, -.76f, .5f, .2f, .28f); s.box(skin, 0, .82f, -.75f, .3f, .32f, .3f); s.box(leder, 0, .92f, -.78f, .34f, .2f, .34f); s.box(leder, 0, .8f, -.88f, .34f, .2f, .12f); s.paar(glass, .075f, .85f, -.59f, .12f, .09f, .03f); s.box(weiss(), 0, .66f, -.95f, .2f, .1f, .3f);
        // Leitwerk
        s.fluegel(paint, new float[]{.1f, 1.1f, .24f, -3.6f, .85f, .1f}, new float[]{1.1f, 1.5f, .24f, -3.66f, .6f, .09f}); s.box(trim, 0, .62f, -3.55f, .11f, .44f, .84f); s.box(trim, 0, 1.02f, -3.66f, .11f, .4f, .74f); s.box(trim, 0, 1.36f, -3.74f, .1f, .32f, .52f); s.box(weiss(), 0, 1, -3.66f, .115f, .14f, .74f); s.box(metal, 0, -.55f, -3.7f, .08f, .5f, .14f); s.box(dark, 0, -.76f, -3.78f, .1f, .2f, .2f);
        s.build(mb, "body");
        ShellBuilder q = new ShellBuilder(); Material holz = mat("holzP", new Color(.5f, .3f, .14f, 1)); q.box(holz, 0, .55f, 0, .2f, 1.04f, .05f); q.box(holz, 0, -.55f, 0, .2f, 1.04f, .05f); q.box(metal, 0, 1.04f, 0, .2f, .12f, .055f); q.box(metal, 0, -1.04f, 0, .2f, .12f, .055f); q.box(trim, 0, 0, .08f, .3f, .3f, .2f); q.box(trim, 0, 0, .2f, .18f, .18f, .12f); q.build(mb, "prop").translation.set(0, 0, 3.08f);
        raeder(mb, dark, trim, metal, 1.3f, new float[]{.9f, 1, .31f, .2f, -.4f}, new float[]{-.9f, 1, .31f, .2f, -.4f});
        return mb.end();
    }
    private static float MathUtilsSin(float grad) { return com.badlogic.gdx.math.MathUtils.sinDeg(grad); }

    /** Frachtjet mit T-Leitwerk und zwei Triebwerken. gearHeight 2.2, Spannweite 20, Länge ~17.5. */
    private static Model cargoJet(ModelBuilder mb) {
        Material paint = paint(), trim = trim(), glass = glass(), dark = dark(), metal = metal(), hell = hell();
        mb.begin(); ShellBuilder s = new ShellBuilder();
        // Runder Rumpf aus drei ineinander steckenden Klötzen pro Abschnitt
        for (float[] a : new float[][]{{5.6f, 6.7f, 1.22f, .02f}, {-6, 5.6f, 1.36f, 0}, {-7.4f, -6, 1.16f, .22f}, {-8.6f, -7.4f, .86f, .5f}, {-9.4f, -8.6f, .5f, .8f}, {6.7f, 7.5f, .98f, -.12f}, {7.5f, 8.1f, .68f, -.24f}, {8.1f, 8.5f, .36f, -.32f}}) { float R = a[2]; s.rumpf(paint, new float[]{a[0], a[1], R * 2, R * 1.1f, a[3]}, new float[]{a[0], a[1], R * 1.1f, R * 2, a[3]}, new float[]{a[0], a[1], R * 1.66f, R * 1.62f, a[3]}); }
        s.box(metal, 0, -1.2f, -.4f, 1.9f, .5f, 8); s.paar(trim, 1.366f, .3f, -.2f, .012f, .26f, 11.4f); s.paar(trim, 1.366f, .04f, -.2f, .012f, .08f, 11.4f);
        s.box(glass, 0, .52f, 7.12f, 1.74f, .36f, .82f); s.box(paint, 0, .52f, 7.535f, .06f, .38f, .02f); s.paar(paint, .5f, .52f, 7.535f, .06f, .38f, .02f); s.paar(paint, .872f, .52f, 7.2f, .02f, .38f, .07f); s.box(hell, -.26f, .54f, 7.535f, .1f, .24f, .012f); s.box(paint, 0, .74f, 7.1f, 1.5f, .1f, .8f);
        for (int k = 0; k < 4; k++) s.paar(glass, 1.36f, .42f + .16f, 4.7f - k * .55f, .03f, .22f, .24f); s.box(dark, 1.366f, .1f, 3.0f, .012f, 1.36f, .03f); s.box(dark, 1.366f, .1f, .8f, .012f, 1.36f, .03f); s.box(dark, 1.3f, .8f, 1.9f, .03f, .03f, 2.2f); s.box(dark, -1.366f, .05f, 5.0f, .012f, 1.2f, .8f); s.box(paint, -1.372f, .05f, 5.0f, .012f, 1.1f, .7f); // Frachttor und Türe
        // Gepfeilte Flügel mit Winglets, Klappenschienen
        s.fluegel(paint, new float[]{1, 3.2f, -.82f, .7f, 4.4f, .4f}, new float[]{3.2f, 5.4f, -.72f, .1f, 3.6f, .32f}, new float[]{5.4f, 7.6f, -.62f, -.6f, 2.8f, .26f}, new float[]{7.6f, 9.8f, -.52f, -1.3f, 2.1f, .2f}); s.fluegel(trim, new float[]{9.8f, 9.98f, -.1f, -1.6f, 1.4f, .9f}); s.paar(trim, 9.92f, .5f, -1.85f, .12f, .4f, .9f);
        s.paar(dark, 4.2f, -.55f, -1.4f, 6, .02f, .03f); for (float x : new float[]{2.6f, 6.4f}) s.paar(metal, x, -.95f, -1.2f - x * .16f, .16f, .2f, 1.4f); s.box(rot(), 9.92f, -.5f, -.6f, .16f, .12f, .24f); s.box(gruen(), -9.92f, -.5f, -.6f, .16f, .12f, .24f);
        for (int x = -1; x <= 1; x += 2) { float e = x * 4.3f; s.scheibeZ(metal, e, -1.75f, .1f, .56f, 1.2f); s.scheibeZ(paint, e, -1.75f, 1.3f, .7f, 2); s.scheibeZ(metal, e, -1.75f, 3.3f, .73f, .16f); s.scheibeZ(dark, e, -1.75f, 3.44f, .6f, .04f); s.box(weiss(), e + .12f, -1.65f, 3.49f, .2f, .12f, .02f); for (int k = 0; k < 4; k++) s.box(metal, e + .34f * MathUtilsSin(k * 45), -1.75f + .34f * MathUtilsSin(k * 45 + 90), 3.48f, .1f, .1f, .012f); s.scheibeZ(trim, e, -1.75f, 2.5f, .712f, .24f); s.scheibeZ(dark, e, -1.75f, -.1f, .4f, .22f); s.box(paint, e, -1.05f, 1.3f, .24f, .6f, 2.4f); }
        // T-Leitwerk
        s.box(trim, 0, 1.9f, -7.3f, .34f, 1.2f, 3.2f); s.box(trim, 0, 3, -7.9f, .32f, 1.2f, 2.8f); s.box(trim, 0, 4.1f, -8.4f, .3f, 1.2f, 2.4f); s.box(weiss(), 0, 3.05f, -7.9f, .33f, .3f, 1.7f); s.box(weiss(), 0, 3.05f, -7.9f, .335f, 1, .34f); s.box(paint, 0, 4.78f, -8.6f, .5f, .3f, 2.2f); s.fluegel(paint, new float[]{.2f, 2.2f, 4.82f, -8.7f, 1.9f, .2f}, new float[]{2.2f, 4, 4.86f, -9, 1.4f, .16f}); s.box(rot(), 0, 5, -8, .12f, .12f, .12f);
        s.build(mb, "body");
        raeder(mb, dark, metal, metal, 2.2f, new float[]{1.6f, -.4f, .36f, .42f, -1.1f}, new float[]{1.6f, -1.3f, .36f, .42f, -1.1f}, new float[]{-1.6f, -.4f, .36f, .42f, -1.1f}, new float[]{-1.6f, -1.3f, .36f, .42f, -1.1f}, new float[]{.18f, 5.6f, .33f, .2f, -1}, new float[]{-.18f, 5.6f, .33f, .2f, -1});
        return mb.end();
    }

    /** Passagierjet: achteckiger Rumpf, gepfeilte Flügel, zwei Triebwerke. Rot und weiss mit eigenem Bergzeichen am Leitwerk. */
    private static Model linienjet() {
        ch.blockcity.weltraum.Bau b = new ch.blockcity.weltraum.Bau();
        int we = 0xf4f5f7, ro = 0xd22a24, gr = 0xb8bec6, du = 0x1c222a;
        // Rumpf: z, Radius, Mitte y
        float[][] r = {{16.4f, .25f, -.5f}, {15.6f, .85f, -.4f}, {14, 1.5f, -.15f}, {12, 1.95f, 0}, {-8, 1.95f, 0}, {-12.5f, 1.45f, .4f}, {-16.4f, .4f, 1.1f}};
        for (int i = 0; i < r.length - 1; i++) for (int k = 0; k < 12; k++) {
            float a0 = k * com.badlogic.gdx.math.MathUtils.PI2 / 12, a1 = (k + 1) * com.badlogic.gdx.math.MathUtils.PI2 / 12; float[] p = r[i], q = r[i + 1];
            float s0 = com.badlogic.gdx.math.MathUtils.sin(a0), c0 = com.badlogic.gdx.math.MathUtils.cos(a0), s1 = com.badlogic.gdx.math.MathUtils.sin(a1), c1 = com.badlogic.gdx.math.MathUtils.cos(a1);
            b.farbe(i >= 4 && k > 0 && k < 11 ? ro : c0 + c1 < -1.1f ? gr : we);
            b.viereck(s0 * p[1], p[2] + c0 * p[1], p[0], s1 * p[1], p[2] + c1 * p[1], p[0], s1 * q[1], q[2] + c1 * q[1], q[0], s0 * q[1], q[2] + c0 * q[1], q[0]);
        }
        for (int s = -1; s <= 1; s += 2) {
            for (int i = 0; i < 22; i++) b.q(du, s * 1.9f, .55f, 11 - i * .92f, .1f, .5f, .4f);
            b.q(ro, s * 1.94f, -.15f, 2, .06f, .22f, 20); b.q(gr, s * 1.9f, .15f, 11.9f, .12f, 1.7f, .85f);
            platte(b, gr, 1.5f * s, -.9f, 4.6f, 14.6f * s, .1f, -3.6f, 14.6f * s, .1f, -5.2f, 1.5f * s, -.9f, -2.2f, .34f); // Flügel
            platte(b, ro, 14.5f * s, .1f, -3.6f, 15.2f * s, 1.7f, -4.7f, 15.2f * s, 1.7f, -5.5f, 14.5f * s, .1f, -5.2f, .16f);
            platte(b, gr, .5f * s, 1.1f, -12.2f, 5.6f * s, 1.5f, -15.4f, 5.6f * s, 1.5f, -16.6f, .5f * s, 1.1f, -15.4f, .2f);
            b.q(we, 5.2f * s, -1.75f, 2.6f, 1.7f, 1.7f, 3.6f); b.q(du, 5.2f * s, -1.75f, 4.42f, 1.4f, 1.4f, .08f); b.q(gr, 5.2f * s, -1.75f, 4.48f, .5f, .5f, .1f); b.q(du, 5.2f * s, -1.75f, .7f, 1.1f, 1.1f, .3f); b.q(gr, 5.2f * s, -.9f, 1.9f, .3f, .7f, 2.2f);
            b.q(du, 2.3f * s, -2.5f, -1.4f, .6f, 1.1f, 1.1f); b.q(du, 2.3f * s, -2.5f, -2.6f, .6f, 1.1f, 1.1f); b.q(gr, 2.1f * s, -1.6f, -2, .3f, 1.4f, .3f);
            b.q(du, .85f * s, .55f, 13.35f, .9f, .55f, .9f);
            b.q(we, .14f * s, 4.1f, -15.1f, .06f, .9f, .5f); b.q(we, .14f * s, 3.7f, -15.1f, .06f, .5f, 1.4f); // Berg
        }
        platte(b, ro, 0, 1.4f, -11.4f, 0, 5.9f, -14.6f, 0, 5.9f, -16.6f, 0, 1.4f, -16, .26f);
        b.q(du, 0, -2.6f, 11.4f, .5f, .9f, .9f); b.q(gr, 0, -1.9f, 11.4f, .25f, 1, .25f);
        ModelBuilder mb = new ModelBuilder(); mb.begin(); Material m = ch.blockcity.weltraum.Bau.glatt(); m.id = "rumpf"; mb.node().id = "body"; b.teil(mb, "f", m);
        return mb.end();
    }

    /** Tarnkappenjet aus schrägen Flächen, zwei schräge Leitwerke, eine Düse. Eigener Entwurf, kein genaues Vorbild. */
    private static Model tarnkappe() {
        ch.blockcity.weltraum.Bau b = new ch.blockcity.weltraum.Bau(), l = new ch.blockcity.weltraum.Bau();
        int o = 0x6a727c, u = 0x4e555e, k = 0x5c646e, d = 0x1c2026;
        // Querschnitte von vorn nach hinten: z, halbe Breite, oben, Kante, unten
        float[][] q = {{7.3f, .06f, .02f, -.05f, -.1f}, {5.6f, .62f, .42f, .02f, -.42f}, {3.6f, .95f, .78f, .05f, -.62f}, {1.6f, 1.75f, .85f, .1f, -.78f}, {-2.6f, 1.8f, .82f, .1f, -.76f}, {-5.6f, 1.15f, .6f, .08f, -.56f}, {-6.6f, .72f, .48f, .05f, -.46f}};
        for (int i = 0; i < q.length - 1; i++) for (int s = -1; s <= 1; s += 2) {
            float[] a = q[i], c = q[i + 1]; float ax = a[1] * s, cx = c[1] * s, am = a[1] * .42f * s, cm = c[1] * .42f * s;
            seite(b, o, s, am, a[2], a[0], ax, a[3], a[0], cx, c[3], c[0], cm, c[2], c[0]); seite(b, u, s, ax, a[3], a[0], am, a[4], a[0], cm, c[4], c[0], cx, c[3], c[0]);
            if (s > 0) { seite(b, o, -1, am, a[2], a[0], -am, a[2], a[0], -cm, c[2], c[0], cm, c[2], c[0]); seite(b, u, 1, am, a[4], a[0], -am, a[4], a[0], -cm, c[4], c[0], cm, c[4], c[0]); }
        }
        for (int s = -1; s <= 1; s += 2) {
            platte(b, k, 1.6f * s, .1f, 1.5f, 5.4f * s, .05f, -2.4f, 5.4f * s, .05f, -3.3f, 1.6f * s, .1f, -3.6f, .16f); // Flügel
            platte(b, k, 1.0f * s, .08f, -4.4f, 3.3f * s, .05f, -6.2f, 3.3f * s, .05f, -7, 1.0f * s, .08f, -6.6f, .12f); // Höhenruder
            platte(b, o, 1.05f * s, .5f, -3.4f, 1.95f * s, 2.35f, -5.1f, 1.95f * s, 2.35f, -6, 1.0f * s, .5f, -5.6f, .13f); // Seitenruder
            seite(b, d, s, 1.0f * s, .42f, 2.9f, 1.62f * s, .1f, 2.5f, 1.45f * s, -.55f, 2.4f, .95f * s, -.45f, 2.8f); // Lufteinlass
            b.q(0xb8342c, 1.02f * s, .45f, -1, .5f, .02f, .5f); b.q(0xf4f4f4, 1.02f * s, .47f, -1, .34f, .02f, .1f); b.q(0xf4f4f4, 1.02f * s, .47f, -1, .1f, .02f, .34f); // Schweizerkreuz
            b.q(d, 1.25f * s, -1.4f, -1.4f, .28f, .7f, .7f); b.q(0x9aa2aa, 1.25f * s, -.95f, -1.4f, .14f, .6f, .14f); // Fahrwerk
        }
        b.q(d, 0, -1.45f, 4.2f, .24f, .6f, .6f); b.q(0x9aa2aa, 0, -.95f, 4.2f, .12f, .7f, .12f);
        b.rohr(0x3a3e44, 0, 0, 0, 0, .001f, 0, 8);
        for (int i = 0; i < 12; i++) { float a = i * com.badlogic.gdx.math.MathUtils.PI2 / 12; b.q(i % 2 == 0 ? 0x30343a : 0x454a52, com.badlogic.gdx.math.MathUtils.sin(a) * .56f, com.badlogic.gdx.math.MathUtils.cos(a) * .5f + .02f, -6.9f, .3f, .28f, .8f); }
        // Kanzel mit goldenem Schimmer
        b.farbe(0x8a7434); float[][] g = {{4.9f, .3f, .36f, .4f}, {3.9f, .46f, .98f, .62f}, {2.6f, .5f, 1.12f, .76f}, {1.4f, .3f, .9f, .82f}};
        for (int i = 0; i < 3; i++) { float[] a = g[i], c = g[i + 1]; for (int s = -1; s <= 1; s += 2) seite(b, 0x8a7434, s, 0, a[2], a[0], a[1] * s, a[3], a[0], c[1] * s, c[3], c[0], 0, c[2], c[0]); }
        ModelBuilder mb = new ModelBuilder(); mb.begin();
        Material m = ch.blockcity.weltraum.Bau.glatt(); m.id = "paint"; mb.node().id = "body"; b.teil(mb, "f", m);
        com.badlogic.gdx.graphics.g3d.model.Node n = mb.node(); n.id = "brenner"; n.translation.set(0, .02f, -7.1f);
        for (int i = 0; i < 10; i++) { float a = i * com.badlogic.gdx.math.MathUtils.PI2 / 10, c = (i + 1) * com.badlogic.gdx.math.MathUtils.PI2 / 10, r = .42f; l.farbe(i % 2 == 0 ? 0x70c8ff : 0xffb060); l.dreieck(com.badlogic.gdx.math.MathUtils.sin(a) * r, com.badlogic.gdx.math.MathUtils.cos(a) * r, 0, com.badlogic.gdx.math.MathUtils.sin(c) * r, com.badlogic.gdx.math.MathUtils.cos(c) * r, 0, 0, 0, -3.4f); l.dreieck(com.badlogic.gdx.math.MathUtils.sin(c) * r, com.badlogic.gdx.math.MathUtils.cos(c) * r, 0, com.badlogic.gdx.math.MathUtils.sin(a) * r, com.badlogic.gdx.math.MathUtils.cos(a) * r, 0, 0, 0, -3.4f); }
        l.teil(mb, "g", ch.blockcity.weltraum.Bau.leuchten(.7f, .6f, .5f));
        return mb.end();
    }
    /** Viereck, das auf der linken und rechten Seite nach aussen zeigt. */
    private static void seite(ch.blockcity.weltraum.Bau b, int f, int s, float... p) { b.farbe(f); if (s > 0) b.viereck(p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7], p[8], p[9], p[10], p[11]); else b.viereck(p[9], p[10], p[11], p[6], p[7], p[8], p[3], p[4], p[5], p[0], p[1], p[2]); }
    /** Dünne Platte mit Dicke t, von beiden Seiten sichtbar. */
    private static void platte(ch.blockcity.weltraum.Bau b, int f, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz, float t) {
        float h = t / 2; boolean steil = Math.abs(by - ay) > Math.abs(bx - ax); float x = steil ? h : 0, y = steil ? 0 : h;
        for (int s = -1; s <= 1; s += 2) seite(b, s > 0 ? f : ch.blockcity.weltraum.Bau.heller(f, .85f), s, ax + s * x, ay + s * y, az, bx + s * x, by + s * y, bz, cx + s * x, cy + s * y, cz, dx + s * x, dy + s * y, dz);
        for (int s = -1; s <= 1; s += 2) seite(b, s < 0 ? f : ch.blockcity.weltraum.Bau.heller(f, .85f), -s, ax + s * x, ay + s * y, az, bx + s * x, by + s * y, bz, cx + s * x, cy + s * y, cz, dx + s * x, dy + s * y, dz);
    }

    /** Rotorblätter mit Knick und heller Spitze. Der Knoten dreht um die Hochachse. */
    public static void rotor(ModelBuilder mb, String id, Material blatt, Material spitze, Material nabe, float r, float tief, int zahl, float y, float z) {
        ShellBuilder s = new ShellBuilder(); s.box(nabe, 0, .02f, 0, tief * 1.7f, .2f, tief * 1.7f); s.box(nabe, 0, .16f, 0, tief, .14f, tief);
        for (int k = 0; k < zahl; k++) { int v = k < 2 ? 0 : 1, sx = k % 2 == 0 ? 1 : -1; for (int i = 0; i < 3; i++) { float a = i == 0 ? tief : i == 1 ? r * .4f : r * .9f, b = i == 0 ? r * .4f : i == 1 ? r * .9f : r, d = i == 0 ? tief * .7f : tief, h = -i * .05f; Material m = i == 2 ? spitze : blatt; if (v == 0) s.box(m, sx * (a + b) / 2, h, 0, b - a, .06f, d); else s.box(m, 0, h, sx * (a + b) / 2, d, .06f, b - a); } }
        s.build(mb, id).translation.set(0, y, z);
    }
    /** Heckrotor, dreht um die Querachse. */
    public static void heckrotor(ModelBuilder mb, Material blatt, Material spitze, Material nabe, float r, float x, float y, float z) {
        ShellBuilder s = new ShellBuilder(); s.box(nabe, 0, 0, 0, .16f, .16f, .16f); for (int k = -1; k <= 1; k += 2) { s.box(blatt, 0, k * r * .45f, 0, .045f, r * .8f, .17f); s.box(spitze, 0, k * r * .92f, 0, .05f, r * .16f, .17f); s.box(blatt, 0, 0, k * r * .45f, .045f, .17f, r * .8f); s.box(spitze, 0, 0, k * r * .92f, .05f, .17f, r * .16f); } s.build(mb, "tailrotor").translation.set(x, y, z);
    }

    /** Kleiner Helikopter mit Kufen. gearHeight 1.2, Rotor 9.5 m. */
    private static Model heliSmall(ModelBuilder mb) {
        Material paint = paint(), trim = trim(), glass = glass(), dark = dark(), metal = metal(), hell = hell();
        mb.begin(); ShellBuilder s = new ShellBuilder(); koerperKlein(s, paint, trim, glass, dark, metal, hell, 0); s.build(mb, "body");
        rotor(mb, "rotor", dark, mat("gelbS", new Color(.96f, .8f, .1f, 1)), metal, 4.75f, .3f, 4, 1.5f, .3f);
        heckrotor(mb, dark, mat("gelbS2", new Color(.96f, .8f, .1f, 1)), metal, .75f, .3f, 1, -5.6f);
        return mb.end();
    }
    /** Der leichte Helikopter: Glaskanzel, Motorhaube, Heckausleger, Kufen. Auch die Polizei fliegt ihn, dann um h höher. */
    public static void koerperKlein(ShellBuilder s, Material paint, Material trim, Material glass, Material dark, Material metal, Material hell, float h) {
        s.rumpf(paint, new float[]{-1.1f, 1.2f, 1.9f, .74f, h - .52f}, new float[]{1.2f, 2, 1.7f, .52f, h - .6f}, new float[]{2, 2.4f, 1.3f, .3f, h - .64f}, new float[]{-1.9f, -1.1f, 1.5f, .9f, h - .1f}, new float[]{-1.1f, -.2f, 1.86f, 1.2f, h + .3f}, new float[]{-2.6f, -1.9f, .9f, .7f, h + .16f}); s.box(paint, 0, h + .88f, .35f, 1.6f, .12f, 1.7f);
        s.box(glass, 0, h + .3f, .6f, 1.8f, 1.06f, 1.5f); s.box(glass, 0, h + .16f, 1.55f, 1.6f, 1.0f, .5f); s.box(glass, 0, h - .02f, 1.98f, 1.36f, .8f, .42f); s.box(glass, 0, h - .22f, 2.3f, 1.0f, .5f, .3f);
        for (float z : new float[]{1.32f, .5f, -.12f}) { s.paar(paint, .91f, h + .3f, z, .05f, 1.1f, .09f); } s.paar(paint, .6f, h + .16f, 1.81f, .06f, 1.02f, .03f); s.box(paint, 0, h + .16f, 1.81f, .05f, 1.0f, .03f); s.paar(hell, .905f, h + .4f, .92f, .012f, .6f, .1f); s.box(hell, -.34f, h + .24f, 1.806f, .1f, .5f, .012f);
        s.paar(trim, .956f, h - .42f, .05f, .012f, .22f, 2.3f); s.paar(trim, .756f, h - .06f, -1.5f, .012f, .2f, .8f); s.paar(dark, .955f, h - .5f, .5f, .014f, .66f, .025f); s.paar(dark, .955f, h - .5f, -.14f, .014f, .66f, .025f); s.paar(metal, .965f, h - .28f, .32f, .03f, .04f, .16f);
        s.stumpf(paint, 0, h + .9f, -.35f, 1.1f, .36f, 1.9f, .14f, .5f, .3f); s.box(metal, 0, h + 1.2f, .3f, .3f, .5f, .3f); s.paar(dark, .5f, h + 1.02f, .3f, .1f, .16f, .3f); s.paar(metal, .38f, h + .98f, -1.35f, .2f, .2f, .5f); s.paar(dark, .38f, h + .98f, -1.61f, .14f, .14f, .02f);
        // Heckausleger mit Leitwerk
        s.rumpf(paint, new float[]{-3.8f, -2.6f, .5f, .5f, h + .3f}, new float[]{-5.1f, -3.8f, .4f, .4f, h + .36f}, new float[]{-5.9f, -5.1f, .3f, .32f, h + .42f}); s.box(trim, 0, h + .36f, -4.1f, .53f, .3f, .34f);
        s.box(trim, 0, h + .74f, -5.6f, .13f, .5f, .7f); s.box(trim, 0, h + 1.2f, -5.78f, .12f, .5f, .56f); s.box(trim, 0, h + 1.54f, -5.9f, .12f, .24f, .4f); s.box(trim, 0, h + .02f, -5.7f, .12f, .5f, .46f); s.box(dark, 0, h - .26f, -5.75f, .05f, .1f, .4f); s.fluegel(trim, new float[]{.1f, .8f, h + .42f, -4.9f, .46f, .08f}); s.paar(trim, .82f, h + .5f, -4.94f, .06f, .5f, .5f); s.box(rot(), 0, h + 1.7f, -5.86f, .08f, .08f, .08f);
        // Kufen
        s.paar(dark, .95f, h - 1.13f, .15f, .13f, .13f, 3.3f); s.paar(dark, .95f, h - 1.04f, 1.9f, .13f, .16f, .3f); s.paar(dark, .95f, h - .92f, 2.08f, .12f, .16f, .14f); for (float z : new float[]{-.6f, 1.1f}) { s.paar(metal, .9f, h - .98f, z, .08f, .34f, .1f); s.box(metal, 0, h - .84f, z, 1.8f, .08f, .1f); } s.box(weiss(), 0, h - .86f, 1.6f, .24f, .16f, .2f); s.box(dark, 0, h - .98f, 2.2f, .04f, .04f, .7f);
        s.box(rot(), .99f, h - .1f, -.6f, .04f, .08f, .14f); s.box(gruen(), -.99f, h - .1f, -.6f, .04f, .08f, .14f);
    }

    /** Grosser Transport-Helikopter mit Rädern. gearHeight 1.6, Rotor 14 m. */
    private static Model heliBig(ModelBuilder mb) {
        Material paint = paint(), trim = trim(), glass = glass(), dark = dark(), metal = metal(), hell = hell();
        mb.begin(); ShellBuilder s = new ShellBuilder();
        s.rumpf(paint, new float[]{-3, 2.6f, 2.66f, 1.9f, -.1f}, new float[]{-3, 2.6f, 2.2f, 2.5f, 0}, new float[]{2.6f, 3.5f, 2.3f, .9f, -.66f}, new float[]{3.5f, 4, 1.8f, .6f, -.72f}, new float[]{-3.9f, -3, 2, 1.7f, .28f}, new float[]{-4.7f, -3.9f, 1.3f, 1.2f, .5f}); s.box(paint, 0, 1.12f, 2.9f, 1.9f, .2f, .9f);
        s.box(glass, 0, .42f, 2.96f, 2.16f, 1.24f, .72f); s.box(glass, 0, .3f, 3.46f, 1.86f, .96f, .36f); s.box(glass, 0, .06f, 3.8f, 1.5f, .52f, .34f); s.box(paint, 0, .5f, 3.33f, .08f, 1.3f, .03f); s.paar(paint, .72f, .5f, 3.33f, .08f, 1.2f, .03f); s.paar(paint, 1.08f, .42f, 3.3f, .06f, 1.26f, .06f); s.box(hell, -.4f, .44f, 3.65f, .12f, .6f, .012f); s.paar(dark, .4f, -.16f, 3.65f, .6f, .03f, .02f);
        s.paar(dark, 1.336f, -.02f, 1.3f, .014f, 1.6f, 1.7f); s.paar(paint, 1.345f, -.02f, 1.3f, .02f, 1.5f, 1.6f); s.paar(glass, 1.352f, .34f, 1.3f, .02f, .56f, 1.1f); s.paar(metal, 1.36f, -.2f, .7f, .03f, .08f, .2f); s.paar(dark, 1.35f, .82f, .4f, .03f, .04f, 3.6f); for (int k = 0; k < 3; k++) s.paar(glass, 1.336f, .34f, -.3f - k * .8f, .02f, .5f, .5f);
        s.paar(trim, 1.336f, -.72f, -.2f, .014f, .34f, 5.5f); s.paar(trim, 1.336f, -.46f, -.2f, .014f, .07f, 5.5f); s.paar(paint, 1.5f, -1.05f, -1, .5f, .56f, 2.5f); s.paar(trim, 1.755f, -1.05f, -1, .012f, .16f, 2.3f);
        s.stumpf(metal, 0, 1.2f, -.2f, 1.7f, .56f, 3.9f, .14f, .4f, .5f); s.paar(dark, .5f, 1.5f, 1.72f, .4f, .3f, .1f); s.paar(dark, .87f, 1.42f, -1.3f, .3f, .26f, .7f); s.box(metal, 0, 1.86f, .2f, .5f, .5f, .5f);
        s.rumpf(paint, new float[]{-6.3f, -4.7f, .8f, .8f, .66f}, new float[]{-8, -6.3f, .6f, .62f, .74f}, new float[]{-8.8f, -8, .44f, .5f, .84f}); s.box(trim, 0, .7f, -5.6f, .83f, .4f, .5f); s.box(trim, 0, 1.4f, -8.1f, .22f, .9f, 1.3f); s.box(trim, 0, 2.1f, -8.4f, .2f, .8f, 1); s.box(trim, 0, 2.62f, -8.6f, .18f, .34f, .7f); s.box(weiss(), 0, 1.9f, -8.35f, .225f, .2f, .8f); s.box(weiss(), 0, 1.9f, -8.35f, .23f, .7f, .2f); s.fluegel(trim, new float[]{.2f, 1.5f, .82f, -7.6f, .8f, .1f}); s.box(rot(), 0, 2.84f, -8.5f, .12f, .12f, .12f);
        s.box(rot(), 1.77f, -.86f, .2f, .05f, .1f, .18f); s.box(gruen(), -1.77f, -.86f, .2f, .05f, .1f, .18f); s.paar(weiss(), .5f, -.9f, 4, .3f, .18f, .04f); s.box(dark, 1.5f, 1.12f, 1.2f, .2f, .16f, .5f);
        for (float[] a : new float[][]{{1.05f, 2.3f, .3f}, {1.5f, -1.5f, .36f}}) for (int x = -1; x <= 1; x += 2) { s.scheibe(dark, x * a[0] - .13f, -1.6f + a[2], a[1], a[2], .26f); s.scheibe(metal, x * a[0] - .14f, -1.6f + a[2], a[1], a[2] * .5f, .28f); s.box(metal, x * a[0], -1.1f, a[1], .12f, .4f, .14f); }
        s.build(mb, "body");
        rotor(mb, "rotor", dark, mat("gelbS", new Color(.96f, .8f, .1f, 1)), metal, 7, .44f, 4, 2.05f, .2f);
        heckrotor(mb, dark, mat("gelbS2", new Color(.96f, .8f, .1f, 1)), metal, 1.2f, .35f, 1.9f, -8.2f);
        return mb.end();
    }

    /** Fallschirm über dem Spieler (Ursprung bei den Füssen). */
    private static Model parachute(ModelBuilder mb) {
        Material a = mat("paint", new Color(1f, 0.45f, 0.1f, 1));
        Material b = mat("trim", new Color(1f, 1f, 1f, 1));
        Material cord = mat("dark", new Color(0.2f, 0.2f, 0.2f, 1));
        mb.begin(); ShellBuilder s = new ShellBuilder(); Material c = mat("dunkelS", new Color(.75f, .28f, .05f, 1));
        for (int k = -4; k <= 4; k++) { float x = k * .66f, y = 4.72f - k * k * .062f; s.box(k % 2 == 0 ? a : b, x, y, 0, .68f, .26f, 2.6f); s.box(k % 2 == 0 ? a : b, x, y + .1f, .2f, .68f, .2f, 1.8f); s.box(c, x, y - .02f, 1.31f, .56f, .16f, .03f); }
        for (int e = -1; e <= 1; e += 2) for (int l = 0; l < 3; l++) for (int k = 0; k < 7; k++) { float f = (k + .5f) / 7, ox = e * (.6f + l * .95f), oz = l == 1 ? -.9f : .9f; s.box(cord, e * .22f + (ox - e * .22f) * f, 1.55f + (4.3f - l * .2f - 1.55f) * f, oz * f, .025f, .42f, .025f); }
        s.paar(cord, .2f, 1.3f, 0, .06f, .5f, .3f); s.box(cord, 0, 1.2f, -.2f, .4f, .5f, .14f); s.build(mb, "canopy");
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
