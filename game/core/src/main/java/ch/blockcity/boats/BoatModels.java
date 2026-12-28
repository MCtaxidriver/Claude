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
        Material holz = mat("holzB", .56f, .36f, .19f), chrom = mat("chrom", .72f, .75f, .79f), leder = mat("lederB", .93f, .9f, .82f), schein = mat("schein", .32f, .5f, .64f), rotL = mat("rotL", 1f, .15f, .1f), gruenL = mat("gruenL", .15f, 1f, .3f), orange = mat("orangeB", 1f, .5f, .1f);
        if (name.equals(SPEED)) {
            L = 6.2f;
            // Rumpf läuft in Stufen zu einem spitzen Bug zusammen, unten ein Kiel
            float[][] r = {{-3, .9f, 2.1f}, {.9f, 1.7f, 1.9f}, {1.7f, 2.3f, 1.56f}, {2.3f, 2.8f, 1.12f}, {2.8f, 3.2f, .66f}, {3.2f, 3.5f, .26f}};
            for (int k = 0; k < r.length; k++) { float z = (r[k][0] + r[k][1]) / 2, l = r[k][1] - r[k][0], w = r[k][2], h = .02f * k; s.box(hull, 0, -.16f + h, z, w * .72f, .5f, l); s.box(hull, 0, .1f + h, z, w, .3f, l); s.box(paint, 0, .3f + h, z, w + .07f, .13f, l + .02f); s.paar(chrom, w / 2 + .04f, .22f + h, z, .02f, .03f, l); }
            s.paar(paint, 1.056f, .1f, -1, .014f, .1f, 3.6f);
            for (int k = 0; k < 4; k++) s.box(holz, -.54f + k * .36f, .4f, -.9f, .33f, .05f, 3.2f); s.box(dark, 0, .37f, -.9f, 1.8f, .06f, 3.3f); // Holzdeck
            s.box(paint, 0, .46f, 1.5f, 1.5f, .16f, 1.2f); s.box(paint, 0, .44f, 2.4f, .9f, .12f, .7f); s.box(holz, 0, .55f, 1.6f, .5f, .02f, 1);
            for (int x = -1; x <= 1; x += 2) { s.box(leder, x * .46f, .6f, -.35f, .62f, .24f, .6f); s.box(leder, x * .46f, .88f, -.62f, .62f, .5f, .14f); s.box(paint, x * .46f, .92f, -.71f, .5f, .3f, .05f); } s.box(leder, 0, .58f, -1.75f, 1.6f, .24f, .55f); s.box(leder, 0, .84f, -2.05f, 1.6f, .4f, .14f); for (int k = -2; k <= 2; k++) s.box(paint, k * .32f, .706f, -1.75f, .02f, .012f, .5f);
            s.box(dark, 0, .78f, .78f, 1.6f, .42f, .3f); s.box(chrom, .46f, .95f, .6f, .34f, .34f, .03f); s.box(dark, .46f, .95f, .58f, .24f, .24f, .03f); s.paar(chrom, .1f, .93f, .62f, .12f, .12f, .02f);
            s.box(glass, 0, 1.18f, .98f, 1.56f, .42f, .05f); s.paar(glass, .8f, 1.12f, .66f, .04f, .34f, .6f); s.box(chrom, 0, 1.4f, .98f, 1.62f, .04f, .07f); s.paar(chrom, .8f, 1.3f, .66f, .05f, .04f, .62f); s.box(schein, -.42f, 1.18f, 1.008f, .1f, .3f, .006f);
            for (int x = -1; x <= 1; x += 2) { s.box(chrom, x * .3f, .62f, 2.75f, .04f, .3f, .04f); s.box(chrom, x * .62f, .62f, 1.95f, .04f, .3f, .04f); s.box(chrom, x * .46f, .78f, 2.35f, .36f, .04f, .04f); s.box(chrom, x * .46f, .78f, 2.35f, .04f, .04f, .84f); } // Reling
            // Aussenborder
            s.box(dark, 0, .74f, -3.42f, .5f, .52f, .6f); s.box(paint, 0, .78f, -3.42f, .52f, .12f, .62f); s.box(dark, 0, 1.02f, -3.42f, .38f, .08f, .46f); s.box(chrom, 0, .2f, -3.4f, .2f, .7f, .3f); s.box(dark, 0, -.35f, -3.5f, .14f, .5f, .4f); s.box(chrom, 0, -.5f, -3.74f, .5f, .08f, .05f); s.box(chrom, 0, -.5f, -3.74f, .08f, .5f, .05f); s.box(hull, 0, .2f, -3.1f, 1.9f, .1f, .24f);
            s.box(rotL, .5f, .5f, 2.95f, .08f, .08f, .12f); s.box(gruenL, -.5f, .5f, 2.95f, .08f, .08f, .12f); s.box(light, 0, .52f, 3.36f, .2f, .1f, .06f); s.box(tail, 0, .5f, -3.02f, .5f, .08f, .05f); s.box(chrom, .7f, 1.2f, -2.2f, .03f, 1.1f, .03f); s.box(paint, .7f, 1.62f, -2.42f, .012f, .26f, .42f); s.box(hull, .7f, 1.62f, -2.42f, .016f, .16f, .06f); s.box(hull, .7f, 1.62f, -2.42f, .016f, .06f, .2f);
        } else if (name.equals(JET)) {
            L = 2.6f;
            s.box(hull, 0, -.16f, -.05f, .72f, .26f, 2.2f); s.box(hull, 0, 0, -.1f, 1.02f, .2f, 2.2f); s.box(hull, 0, .02f, 1.12f, .8f, .2f, .3f); s.box(hull, 0, .05f, 1.36f, .5f, .18f, .24f); s.box(dark, 0, .12f, -.1f, 1.06f, .06f, 2.24f);
            s.box(paint, 0, .26f, .9f, .74f, .22f, .74f); s.box(paint, 0, .3f, 1.32f, .46f, .18f, .28f); s.box(paint, 0, .46f, .82f, .56f, .22f, .5f); s.box(paint, 0, .62f, .68f, .4f, .14f, .32f); s.paar(paint, .34f, .3f, -.1f, .14f, .24f, 1.4f); s.paar(hull, .415f, .3f, .0f, .012f, .07f, 1.3f); s.paar(orange, .285f, .3f, 1.05f, .18f, .06f, .36f);
            s.box(paint, 0, .3f, -.55f, .5f, .26f, 1.2f); s.box(dark, 0, .47f, -.25f, .38f, .12f, .6f); s.box(dark, 0, .54f, -.78f, .36f, .12f, .5f); s.box(paint, 0, .47f, -1.06f, .34f, .1f, .2f); s.box(chrom, 0, .62f, -1.08f, .34f, .04f, .04f);
            s.box(dark, 0, .74f, .52f, .12f, .2f, .2f); s.box(dark, 0, .86f, .48f, .74f, .05f, .05f); s.paar(orange, .32f, .86f, .48f, .12f, .07f, .07f); s.box(glass, 0, .8f, .74f, .4f, .2f, .04f); s.box(glass, 0, .72f, .84f, .34f, .1f, .12f); s.paar(dark, .4f, .6f, .84f, .14f, .1f, .06f); s.paar(chrom, .4f, .6f, .806f, .11f, .07f, .01f);
            s.box(dark, 0, .02f, -1.22f, .8f, .16f, .1f); s.box(chrom, 0, -.12f, -1.24f, .24f, .2f, .16f); s.box(dark, 0, -.12f, -1.33f, .16f, .14f, .02f); s.box(light, 0, .32f, 1.47f, .3f, .1f, .03f); s.box(tail, 0, .34f, -1.16f, .4f, .08f, .05f);
        } else {
            L = 5.0f;
            // Fischkutter: bauchiger Rumpf, hoher Bug, Steuerhaus, Mast mit Netzwinde
            float[][] r = {{-2.2f, 1, 2.1f, 0}, {1, 1.7f, 1.9f, .06f}, {1.7f, 2.2f, 1.5f, .14f}, {2.2f, 2.6f, 1, .22f}, {2.6f, 2.95f, .46f, .3f}};
            for (float[] a : r) { float z = (a[0] + a[1]) / 2, l = a[1] - a[0], w = a[2], h = a[3]; s.box(mat("antifouling", .5f, .14f, .1f), 0, -.42f, z, w * .7f, .36f, l); s.box(hull, 0, -.05f + h / 2, z, w, .62f + h, l); s.box(paint, 0, .3f + h, z, w + .05f, .16f, l + .02f); s.box(holz, 0, .44f + h, z, w + .1f, .1f, l + .03f); }
            for (int k = 0; k < 5; k++) s.box(holz, -.72f + k * .36f, .4f, -.9f, .34f, .05f, 2.5f);
            s.box(paint, 0, .92f, .55f, 1.5f, 1.04f, 1.5f); s.box(hull, 0, .62f, .55f, 1.54f, .16f, 1.54f); s.box(glass, 0, 1.2f, 1.31f, 1.3f, .42f, .03f); s.paar(glass, .755f, 1.2f, .7f, .03f, .42f, 1); for (float x : new float[]{-.3f, .3f}) s.box(hull, x, 1.2f, 1.33f, .06f, .44f, .02f); s.box(schein, -.46f, 1.2f, 1.328f, .1f, .3f, .006f); s.box(dark, -.3f, .9f, -.21f, .56f, .96f, .02f); s.box(chrom, -.1f, .9f, -.23f, .05f, .08f, .03f);
            s.box(hull, 0, 1.5f, .55f, 1.76f, .12f, 1.8f); s.box(dark, 0, 1.58f, .55f, 1.6f, .05f, 1.6f); s.box(chrom, 0, 1.72f, 1, .5f, .24f, .14f); s.box(dark, .5f, 1.72f, .3f, .22f, .4f, .22f); s.box(paint, .5f, 1.84f, .3f, .235f, .08f, .235f);
            s.box(holz, 0, 2.3f, -.15f, .1f, 1.7f, .1f); s.box(holz, 0, 2.6f, -.75f, .06f, .06f, 1.3f); s.box(dark, 0, 2.2f, -1.36f, .02f, .8f, .02f); s.box(orange, 0, 1.76f, -1.36f, .16f, .16f, .16f); s.box(light, 0, 3.2f, -.15f, .16f, .16f, .16f); for (int k = 0; k < 9; k++) { float f = (k + .5f) / 9; s.box(k % 3 == 0 ? paint : k % 3 == 1 ? hull : mat("netz", .2f, .45f, .4f), 0, 3.02f - 2.2f * f, -.05f + 2.85f * f, .02f, .17f, .13f); } // Wimpelkette
            s.box(mat("netz", .2f, .45f, .4f), -.5f, .58f, -1.5f, .8f, .3f, .9f); s.box(mat("netz2", .26f, .55f, .48f), -.45f, .76f, -1.45f, .5f, .14f, .6f); for (int k = 0; k < 3; k++) s.box(orange, -.75f + k * .24f, .78f, -1.1f, .12f, .12f, .12f); s.box(holz, .55f, .58f, -1.5f, .5f, .3f, .7f); s.box(mat("fisch", .66f, .74f, .8f), .55f, .74f, -1.5f, .42f, .06f, .6f); s.box(chrom, .55f, .78f, -1.35f, .1f, .05f, .3f); s.box(chrom, 0, .62f, -.5f, .7f, .2f, .2f);
            for (int x = -1; x <= 1; x += 2) { for (int k = 0; k < 3; k++) { s.box(orange, x * 1.12f, .12f, -1.5f + k * 1.1f, .14f, .34f, .3f); s.box(dark, x * 1.12f, .12f, -1.5f + k * 1.1f, .15f, .14f, .12f); } s.box(hull, x * .78f, 1.02f, .1f, .05f, .4f, .4f); s.box(rotL, x * .78f, 1.02f, .1f, .06f, .12f, .41f); s.box(chrom, x * .5f, .86f, 2.1f, .04f, .5f, .04f); } s.box(chrom, 0, 1.1f, 2.3f, .9f, .04f, .04f); s.box(dark, 0, .62f, 2.35f, .3f, .2f, .3f);
            s.box(light, 0, .62f, 2.93f, .2f, .1f, .05f); s.box(tail, 0, .55f, -2.23f, .4f, .08f, .05f); s.box(dark, 0, -.3f, -2.3f, .1f, .6f, .3f);
        }
        mb.begin();
        s.build(mb, "shell");
        for (int i = 0; i < 3; i++) Models.boxNode(mb, "smoke" + i, smoke, 0, 0.8f, -L * 0.3f, 0, 0, 0, 0.6f, 0.6f, 0.6f);
        for (int i = 0; i < 2; i++) Models.boxNode(mb, "flame" + i, flame, 0, 0.8f, 0, 0, 0, 0, 0.5f, 0.5f, 0.5f);
        return mb.end();
    }
}
