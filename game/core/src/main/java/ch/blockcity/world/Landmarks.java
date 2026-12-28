package ch.blockcity.world;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Player;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.weather.WeatherSystem;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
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
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;

import com.badlogic.gdx.utils.Array;
import java.util.Random;

/**
 * Einzigartige Wahrzeichen (Riesenrad, Leuchtturm, Stadion ...) und 40 versteckte Geldkoffer.
 * Statische Teile sind je Wahrzeichen ein Mesh (Vertexfarben), animierte Teile eigene Instanzen.
 */
public class Landmarks implements GameSystem {
    /** 40 alte Koffer (Indizes bleiben für alte Spielstände gleich) plus 4 in den begehbaren Gebäuden ab Index 40. */
    public static final int KOFFER_BASE = 12, KOFFER = 16; // selten: 12 in der Stadt, 4 in begehbaren Gebäuden
    private static final long RESPAWN_MS = 24L * 3600L * 1000L;
    private static final long ATTR = Usage.Position | Usage.Normal | Usage.ColorPacked;

    // Typen
    static final int WHEEL = 0, LIGHTHOUSE = 1, STADIUM = 2, CHURCH = 3, WATERTOWER = 4, WINDMILLS = 5, RADIO = 6, STATUE = 7, WAREHOUSE = 8, GARAGE = 9, CLUB = 10, MARKET = 11, FIRE = 12, BURGER = 13;
    static final String[] NAMES = {"Riesenrad", "Leuchtturm", "Stadion", "Kirche", "Wasserturm", "Windpark", "Funkturm", "Statue", "Lagerhalle", "Garage", "Nachtclub", "Supermarkt", "Feuerwache", "Burger-Bude"};
    static final int[] RADIUS = {4, 2, 5, 3, 2, 3, 2, 2, 3, 2, 2, 2, 2, 2};

    public static class Lm {
        public int type; public float x, y, z, yaw, radius;
        public String name;
        Model anim; com.badlogic.gdx.utils.Array<ModelInstance> lichter; ch.blockcity.entity.Car wagen; ModelInstance bodyI, animI;
        final Vector3 c = new Vector3();
    }

    public final Array<Lm> list = new Array<>();
    private Model gondolaM, kofferM;
    private ModelInstance[] gondolas = new ModelInstance[8];
    private ModelInstance[] blades = new ModelInstance[3];
    private ModelInstance koffer;
    private final Matrix4 tmpM = new Matrix4();
    private final Vector3 tmpV = new Vector3();

    // Geldkoffer
    public final float[] kx = new float[KOFFER], ky = new float[KOFFER], kz = new float[KOFFER];
    final int[] kval = new int[KOFFER];
    final long[] kgot = new long[KOFFER];
    public int kfound;
    private float saveT;

    // Geldbuendel (kleine Beute in Gassen/Parks)
    public static final int BUN = 0; // Geldbündel abgeschafft, nur noch seltene Geldkoffer
    final float[] bx = new float[BUN], by = new float[BUN], bz = new float[BUN];
    final int[] bval = new int[BUN];
    final long[] bgot = new long[BUN];
    private ModelInstance bundle;

    public static Landmarks get(GameWorld w) { return w.system(Landmarks.class); }

    // ---------------------------------------------------------------- Aufbau
    private final ModelBuilder mb = new ModelBuilder();
    private MeshPartBuilder p;
    private final Matrix4 m = new Matrix4();
    private final Color col = new Color();

    /** Fest Gebautes entsteht im Baukasten der Stadt: Körnung, Nässe, Schnee, Schatten und Fenster sind damit überall gleich. */
    private ch.blockcity.weltraum.Bau stadt; private Lichter leucht; private static final int GLAS = 0xaad8f0, KIRCHENGLAS = 0x5a78b8;
    private void begin(boolean glow) {
        mb.begin();
        Material mat = new Material("lm", ColorAttribute.createDiffuse(Color.WHITE));
        if (glow) mat.set(ColorAttribute.createEmissive(1f, 0.92f, 0.55f, 1f));
        p = mb.part("p", GL20.GL_TRIANGLES, ATTR, mat);
    }
    private Model end() { p.setVertexTransform(null); return mb.end(); }

    private void box(float x, float y0, float z, float sx, float sy, float sz, int rgb) {
        if (stadt != null) stadt.q(rgb, x, y0 + sy * .5f, z, sx, sy, sz); else {
        Color.rgba8888ToColor(col, (rgb << 8) | 0xff);
        p.setColor(col);
        m.setToTranslation(x, y0 + sy * 0.5f, z);
        p.setVertexTransform(m);
        BoxShapeBuilder.build(p, sx, sy, sz); }
        fest(x, y0 + sy * .5f, z, sx, sy, sz);
    }
    /** Wahrzeichen, das ich gerade baue. Jede gezeichnete Kiste wird an derselben Stelle fest, ausser Waren und Zierleisten. */
    private Lm bau; private CityMap karte;
    private void fest(float x, float yc, float z, float sx, float sy, float sz) {
        if (bau == null || yc + sy * .5f <= .2f || Math.max(sx, sz) < .6f && sy < .85f || Math.min(sx, sz) <= .1f && sy < 1) return;
        toWorld(bau, x, z, eck);
        boolean quer = Math.abs(MathUtils.sin(bau.yaw)) > .7f;
        float w = (quer ? sz : sx) * .5f, d = (quer ? sx : sz) * .5f, y = bau.y + yc;
        karte.fest(eck.x - w, y - sy * .5f, eck.z - d, eck.x + w, y + sy * .5f, eck.z + d);
    }
    private final Vector3 eck = new Vector3();
    /** Gedrehte Box um Achse (ax,ay,az) mit Mittelpunkt (x,yc,z). */
    private void rbox(float x, float yc, float z, float sx, float sy, float sz, float ax, float ay, float az, float deg, int rgb) {
        m.setToTranslation(x, yc, z).rotate(ax, ay, az, deg);
        if (stadt != null) stadt.lage(m).q(rgb, 0, 0, 0, sx, sy, sz).lage(null); else {
        Color.rgba8888ToColor(col, (rgb << 8) | 0xff);
        p.setColor(col);
        p.setVertexTransform(m);
        BoxShapeBuilder.build(p, sx, sy, sz); }
        if (bau == null) return;
        // Schräge Balken und Dachflächen lege ich als Treppe aus kurzen Stücken an
        float s = az == 1 ? MathUtils.sinDeg(deg) : 0, c = az == 1 ? MathUtils.cosDeg(deg) : 1;
        int n = Math.abs(s) < .01f ? 1 : Math.max(1, (int) Math.ceil(sy / .6f));
        float l = sy / n, bx = Math.abs(sx * c) + Math.abs(l * s), by = Math.abs(sx * s) + Math.abs(l * c);
        for (int i = 0; i < n; i++) { float o = (i + .5f) * l - sy * .5f; fest(x - s * o, yc + c * o, z, bx, by, sz); }
    }
    /** Pyramide aus Stufen (quadratisch). */
    private void pyramid(float x, float y0, float z, float base, float h, int steps, int rgb) {
        for (int i = 0; i < steps; i++) {
            float k = 1f - i / (float) steps;
            box(x, y0 + h * i / steps, z, base * k, h / steps + 0.02f, base * k, rgb);
        }
    }

    /** Gemeinsame Halle 15x13 offen nach +Z, Rueckwand z=-6, Seitenwaende x=+-7. */
    private void shell(int wall, int trim, int floor, float h) {
        box(0, 0, 0, 15, 0.25f, 13, floor);
        box(0, 0.25f, -6f, 14f, h, 0.5f, wall); box(-7f, 0.25f, 0, 0.5f, h, 12f, wall); box(7f, 0.25f, 0, 0.5f, h, 12f, wall);
        box(0, 0.25f, -5.7f, 14f, 0.5f, 0.1f, trim); box(-6.7f, 0.25f, 0, 0.1f, 0.5f, 12f, trim); box(6.7f, 0.25f, 0, 0.1f, 0.5f, 12f, trim);
    }

    /** Dach, Vordach, Sims, seitliche Fenster und Schild für die offenen Hallen. */
    private void halle(int wand, int band, float h, String name, int schrift) {
        box(0, .25f + h, 0, 14.6f, .35f, 12.8f, 0x4a5058); for (int k = -1; k <= 1; k += 2) { box(k * 7.2f, .6f + h, 0, .25f, .45f, 12.8f, wand); box(0, .6f + h, k * 6.3f, 14.6f, .45f, .25f, wand); for (int i = 0; i < 3; i++) box(k * 7.27f, 2.6f, -3.6f + i * 3.4f, .06f, 1.5f, 1.8f, GLAS); }
        box(0, h - .75f, 6.1f, 14.3f, 1f, .3f, wand); box(0, h - .85f, 6.9f, 14.3f, .16f, 1.9f, band); box(3.4f, .6f + h, -3f, 2.2f, 1f, 1.7f, 0xb8bcc0);
        leucht.schild(stadt, name, 0, h + .75f, 6.5f, .17f, schrift);
    }
    private ModelInstance buildBody(int type) {
        stadt = new ch.blockcity.weltraum.Bau().scheiben(GLAS, KIRCHENGLAS); leucht = new Lichter();
        switch (type) {
            case WHEEL: {
                box(0, 0, 0, 22, 0.3f, 7, 0x8a8a8a);
                float ang = MathUtils.atan2(7f, 15.5f) * MathUtils.radDeg;
                for (int s = -1; s <= 1; s += 2) {
                    rbox(-3.5f, 7.75f, s * 2.6f, 0.9f, 16.9f, 0.9f, 0, 0, 1, -ang, 0xd8d8e0);
                    rbox(3.5f, 7.75f, s * 2.6f, 0.9f, 16.9f, 0.9f, 0, 0, 1, ang, 0xd8d8e0);
                    box(-7f, 0.3f, s * 2.6f, 1.6f, 0.6f, 1.6f, 0x555555); box(7f, 0.3f, s * 2.6f, 1.6f, 0.6f, 1.6f, 0x555555);
                }
                box(0, 15f, 0, 1.2f, 1.2f, 6.4f, 0xc03030);
                box(-9f, 0.3f, 0, 3f, 3.1f, 3f, 0xe8c040); box(-9f, 3.4f, 0, 3.4f, 0.4f, 3.4f, 0xc03030);
                break;
            }
            case LIGHTHOUSE: {
                ch.blockcity.city.Moebel.leuchtturm((f, px, py, pz, lb, lh, lt) -> box(px, py - lh / 2, pz, lb, lh, lt, f)); // derselbe wie auf den anderen Inseln
                break;
            }
            case STADIUM: {
                // Spielfeld
                box(0, 0, 0, 42, 0.15f, 30, 0x3a9a3a);
                box(0, 0.16f, 0, 0.4f, 0.02f, 28, 0xf0f0f0); box(0, 0.16f, 0, 6f, 0.03f, 6f, 0x4aa84a);
                box(0, 0.16f, -14f, 40f, 0.03f, 0.3f, 0xf0f0f0); box(0, 0.16f, 14f, 40f, 0.03f, 0.3f, 0xf0f0f0);
                box(-20f, 0.16f, 0, 0.3f, 0.03f, 28.3f, 0xf0f0f0); box(20f, 0.16f, 0, 0.3f, 0.03f, 28.3f, 0xf0f0f0);
                // Tribünen (3 Stufen) auf allen vier Seiten, in den Ecken Ovalecken
                for (int t = 0; t < 4; t++) {
                    float h = 1.1f + t * 1.2f, off = 17f + t * 2.2f, offX = 23f + t * 2.2f;
                    int c = t % 2 == 0 ? 0xb83030 : 0xe0e0e0;
                    box(0, 0, -off, 2 * offX, h, 2.2f, c); box(-offX / 2f - 3f, 0, off, offX - 6f, h, 2.2f, c); box(offX / 2f + 3f, 0, off, offX - 6f, h, 2.2f, c);
                    box(-offX, 0, 0, 2.2f, h, 2 * off, c); box(offX, 0, 0, 2.2f, h, 2 * off, c);
                }
                // Aussenwand + Dach vorn/hinten
                box(0, 0, -29f, 66, 9f, 1f, 0xc8c4b8); box(-19f, 0, 29f, 28, 9f, 1f, 0xc8c4b8); box(19f, 0, 29f, 28, 9f, 1f, 0xc8c4b8); box(0, 7f, 29f, 10, 2f, 1f, 0xc8c4b8);
                box(-34f, 0, 0, 1f, 9f, 59, 0xc8c4b8); box(34f, 0, 0, 1f, 9f, 59, 0xc8c4b8);
                box(0, 9f, -25f, 66, 0.6f, 9f, 0x606878); box(0, 9f, 25f, 66, 0.6f, 9f, 0x606878);
                // Tore (Lücken wirken durch dunkle Fläche) und Flutlichtmasten
                for (int i = 0; i < 4; i++) {
                    float fx = (i % 2 == 0 ? -1 : 1) * 36f, fz = (i < 2 ? -1 : 1) * 30f;
                    box(fx, 0, fz, 1.2f, 22f, 1.2f, 0x888890); box(fx, 22f, fz, 5f, 2.5f, 1f, 0x50565e); for (int a = 0; a < 5; a++) for (int e = 0; e < 2; e++) stadt.lampe(fx - 1.9f + a * .95f, 22.65f + e * 1.15f, fz - Math.signum(fz) * .55f, .7f, .8f, .14f);
                }
                box(-21.5f, 0, 0, 0.3f, 2.4f, 7.3f, 0xeeeeee); box(21.5f, 0, 0, 0.3f, 2.4f, 7.3f, 0xeeeeee);
                break;
            }
            case CHURCH: {
                box(0, 0, 0, 12, 0.3f, 22, 0xa8a49a);
                // Schiff mit offenem Portal, innen Bänke und Altar
                box(-4.25f, 0.3f, 2f, .5f, 9f, 16f, 0xe6dccb); box(4.25f, 0.3f, 2f, .5f, 9f, 16f, 0xe6dccb);
                box(0, 0.3f, -5.75f, 8f, 9f, .5f, 0xe6dccb); box(0, 4.3f, 9.75f, 2.6f, 5f, .5f, 0xe6dccb);
                box(-2.65f, 0.3f, 9.75f, 2.7f, 9f, .5f, 0xe6dccb); box(2.65f, 0.3f, 9.75f, 2.7f, 9f, .5f, 0xe6dccb);
                box(0, 9.1f, 2f, 9f, .2f, 16f, 0x8a6a4a);
                for (int i = 0; i < 4; i++) for (int s = -1; s <= 1; s += 2) { box(s * 2.4f, 0.3f, -1f + i * 2.2f, 2.4f, .5f, .5f, 0x6a4426); box(s * 2.4f, 0.8f, -.8f + i * 2.2f, 2.4f, .5f, .12f, 0x6a4426); }
                box(0, 0.3f, -4f, 2.2f, 1f, .9f, 0xc8c0b0);
                // Satteldach
                rbox(-2.4f, 11.2f, 2f, 0.5f, 6f, 17f, 0, 0, 1, -40, 0x9a3a2a); rbox(2.4f, 11.2f, 2f, 0.5f, 6f, 17f, 0, 0, 1, 40, 0x9a3a2a);
                // Turm mit Uhr
                box(0, 0.3f, -8f, 5f, 20f, 5f, 0xe6dccb);
                box(0, 20.3f, -8f, 5.4f, 0.5f, 5.4f, 0x806050);
                pyramid(0, 20.8f, -8f, 5.2f, 9f, 6, 0x405060);
                box(0, 24f, -10.55f, 3f, 3f, 0.2f, 0xf6f6f0); box(0, 25.3f, -10.7f, 0.15f, 1.2f, 0.1f, 0x202020); box(0.5f, 25.5f, -10.7f, 1f, 0.15f, 0.1f, 0x202020);
                box(0, 24f, -5.45f, 3f, 3f, 0.2f, 0xf6f6f0);
                box(2.55f, 24f, -8f, 0.2f, 3f, 3f, 0xf6f6f0); box(-2.55f, 24f, -8f, 0.2f, 3f, 3f, 0xf6f6f0);
                // Fenster, Portal (offen, +Z)
                for (int i = 0; i < 3; i++) { box(4.55f, 3f, -1f + i * 5f, 0.1f, 4f, 1.4f, 0x5a78b8); box(-4.55f, 3f, -1f + i * 5f, 0.1f, 4f, 1.4f, 0x5a78b8); for (int k = -1; k <= 1; k += 2) { stadt.q(0xb8ae9c, k * 4.62f, 2.9f, -1f + i * 5f, .2f, .2f, 1.8f).q(0xb8ae9c, k * 4.62f, 5, -1f + i * 5f, .06f, 4, .1f); } }
                box(-1.95f, 0.3f, 10.1f, 1.3f, 4f, 0.2f, 0x5a3a20); box(1.95f, 0.3f, 10.1f, 1.3f, 4f, 0.2f, 0x5a3a20);
                box(0, 0.3f, 12f, 3.5f, 0.3f, 3f, 0x9a948a);
                // Kreuz
                box(0, 29.8f, -8f, 0.3f, 2.4f, 0.3f, 0xe8c040); box(0, 30.8f, -8f, 1.4f, 0.3f, 0.3f, 0xe8c040);
                break;
            }
            case WATERTOWER: {
                for (int i = 0; i < 4; i++) { float sx = (i % 2 == 0 ? -1 : 1) * 2.2f, sz = (i < 2 ? -1 : 1) * 2.2f; box(sx, 0, sz, 0.7f, 13f, 0.7f, 0x808890); }
                box(0, 5f, 0, 5f, 0.3f, 0.3f, 0x808890); box(0, 9f, 0, 0.3f, 0.3f, 5f, 0x808890);
                box(0, 13f, 0, 7f, 0.5f, 7f, 0x606068);
                box(0, 13.5f, 0, 6.4f, 5f, 6.4f, 0x4a7ab0); box(0, 13.5f, 0, 6.8f, 0.6f, 6.8f, 0xe8e8e8); box(0, 17.5f, 0, 6.8f, 0.6f, 6.8f, 0xe8e8e8);
                pyramid(0, 18.5f, 0, 6.4f, 3.5f, 4, 0x303840);
                box(0, 22f, 0, 0.2f, 2f, 0.2f, 0xc03030);
                break;
            }
            case WINDMILLS: {
                for (int i = 0; i < 3; i++) {
                    float[] pos = windPos(i);
                    for (int k = 0; k < 5; k++) { float w = 1.3f - k * 0.12f; box(pos[0], k * 5f, pos[1], w, 5f, w, 0xf0f0f0); }
                    box(pos[0], 25f, pos[1] + 0.2f, 1.6f, 1.6f, 3.4f, 0xd8d8d8);
                }
                break;
            }
            case RADIO: {
                box(0, 0, 0, 8, 0.3f, 8, 0x7a7a72);
                for (int k = 0; k < 8; k++) {
                    float w = 5f - k * 0.45f;
                    for (int i = 0; i < 4; i++) { float sx = (i % 2 == 0 ? -1 : 1) * w * 0.5f, sz = (i < 2 ? -1 : 1) * w * 0.5f; box(sx, 0.3f + k * 6f, sz, 0.35f, 6f, 0.35f, k % 2 == 0 ? 0xd83a30 : 0xf2f2f2); }
                    box(0, 0.3f + k * 6f + 2.8f, 0, w, 0.25f, 0.25f, 0xc0c0c8); box(0, 0.3f + k * 6f + 2.8f, 0, 0.25f, 0.25f, w, 0xc0c0c8);
                }
                box(0, 48.3f, 0, 0.4f, 16f, 0.4f, 0xd83a30);
                box(0, 40f, 0, 3.5f, 1f, 3.5f, 0x404048); box(0, 41f, 0, 2f, 1.2f, 2f, 0xe8e8e8);
                box(0, 64f, 0, 0.7f, 0.7f, 0.7f, 0xff2020);
                break;
            }
            case STATUE: {
                box(0, 0, 0, 12, 0.3f, 12, 0xc8c0b0);
                box(0, 0.3f, 0, 6, 1.2f, 6, 0x9a9488); box(0, 1.5f, 0, 4.4f, 1.2f, 4.4f, 0xb8b0a0); box(0, 2.7f, 0, 3.2f, 3f, 3.2f, 0xa8a090);
                int g = 0x4aa89a; // grünspan
                box(-0.6f, 5.7f, 0, 0.9f, 4.2f, 0.9f, g); box(0.6f, 5.7f, 0, 0.9f, 4.2f, 0.9f, g);
                box(0, 9.9f, 0, 2.6f, 4.6f, 1.6f, g);
                box(0, 14.5f, 0, 1.6f, 1.7f, 1.6f, g);
                box(-1.8f, 11.5f, 0, 1f, 3f, 1f, g);
                box(1.9f, 11.5f, 0, 1f, 5.5f, 1f, g); // erhobener Arm
                box(1.9f, 17f, 0, 1.4f, 0.4f, 1.4f, 0x806040); box(1.9f, 17.4f, 0, 0.8f, 1.6f, 0.8f, 0xf0a020);
                for (int i = 0; i < 5; i++) { rbox(MathUtils.cosDeg(i * 72f + 90) * 0.9f, 15.9f, MathUtils.sinDeg(i * 72f + 90) * 0.9f, 0.25f, 1.4f, 0.25f, 0, 0, 1, 0, g); }
                break;
            }
            case WAREHOUSE: {
                // 24 x 20, offen nach +Z; Ground y=0
                box(0, 0, 0, 25, 0.25f, 21, 0x8c8c88);
                box(0, 0.25f, -10f, 24f, 8f, 0.6f, 0xb0b8c0); box(-12f, 0.25f, 0, 0.6f, 8f, 20f, 0xa8b0b8); box(12f, 0.25f, 0, 0.6f, 8f, 20f, 0xa8b0b8);
                box(0, 8.2f, 0, 25.6f, 0.5f, 21f, 0x5a6a80);
                box(-10.5f, 0.25f, 9.6f, 0.8f, 8f, 0.8f, 0x707880); box(10.5f, 0.25f, 9.6f, 0.8f, 8f, 0.8f, 0x707880);
                box(0, 0.25f, 9.6f, 0.8f, 8f, 0.8f, 0x707880);
                // Regale + Kisten
                for (int i = 0; i < 3; i++) {
                    box(-9f + i * 0.0f, 0.25f, -7f + i * 5f, 3f, 5f, 0.4f, 0xe08020);
                    for (int k = 0; k < 3; k++) { box(-9.3f, 0.25f + k * 1.7f, -7f + i * 5f, 1.4f, 1.4f, 1.8f, k % 2 == 0 ? 0xc89050 : 0xa07040); box(-8.3f, 0.25f + k * 1.7f, -7f + i * 5f, 1.1f, 1.2f, 1.6f, 0xb88040); }
                }
                box(5f, 0.25f, -6f, 3f, 2f, 3f, 0xc89050); box(5f, 2.25f, -6f, 2f, 1.5f, 2f, 0xa07040); box(8f, 0.25f, -3f, 2.4f, 2.4f, 2.4f, 0x4a78c0); for (int k = -1; k <= 1; k += 2) for (int i = 0; i < 5; i++) box(k * 12.32f, 5.4f, -7.4f + i * 3.7f, .06f, 1.5f, 2.2f, GLAS); for (int i = 0; i < 5; i++) box(-8.8f + i * 4.4f, 5.4f, -10.32f, 2.6f, 1.5f, .06f, GLAS); for (int i = 0; i < 9; i++) stadt.q(0x98a2ac, -11 + i * 2.75f, 4.2f, -10.36f, .12f, 7.9f, .1f); leucht.schild(stadt, "LAGERHAUS", 0, 8.75f, 10.4f, .18f, 0xffe0b0);
                box(4f, 0.25f, 0f, 1.8f, 1.2f, 3.4f, 0xf0c030); box(4f, 1.45f, 1.2f, 0.2f, 3f, 0.2f, 0x404040); // Hubstapler
                for (int i = 0; i < 3; i++) leucht.q(0xfff4d8, -3f + i * 3f, 8.05f, 0, 0.3f, 0.1f, 14f);
                break;
            }
            case CLUB: {
                shell(0x2a1a3a, 0x15101e, 0x1a1a24, 5.2f);
                int[] tc = {0xff2a9a, 0x2affff, 0xffe02a, 0x8a2aff, 0x2aff6a};
                for (int i = 0; i < 6; i++) for (int j = 0; j < 4; j++) leucht.q(tc[(i + j * 2) % 5], -3.5f + i * 1.4f, 0.28f, -0.5f + j * 1.4f, 1.3f, 0.06f, 1.3f);
                box(0, 0.25f, -4.8f, 4.4f, 1.1f, 1.1f, 0x333340); box(0, 1.35f, -4.8f, 4.5f, 0.1f, 1.2f, 0x111118);
                box(-1.1f, 1.45f, -4.8f, 1.1f, 0.12f, 0.9f, 0xcccccc); box(1.1f, 1.45f, -4.8f, 1.1f, 0.12f, 0.9f, 0xcccccc); box(0, 1.45f, -4.7f, 0.5f, 0.3f, 0.5f, 0x2affff);
                box(-3.6f, 0.25f, -5.2f, 1.1f, 2.2f, 0.9f, 0x151515); box(3.6f, 0.25f, -5.2f, 1.1f, 2.2f, 0.9f, 0x151515);
                box(5.6f, 0.25f, -1f, 1.2f, 1.1f, 7f, 0x6a3a20); box(5.6f, 1.35f, -1f, 1.4f, 0.12f, 7.2f, 0x222222);
                for (int i = 0; i < 4; i++) { box(4.2f, 0.25f, -3.5f + i * 1.8f, 0.5f, 0.8f, 0.5f, 0xc03030); }
                for (int i = 0; i < 5; i++) box(6.8f, 1.6f + (i % 2) * 0.9f, -3.5f + i * 1.5f, 0.2f, 0.5f, 0.3f, tc[i]);
                halle(0x2a1a3a, 0x15101e, 5.2f, "TANZLOKAL", 0xff50b0);
                leucht.q(0xff2a9a, -6.9f, 2.8f, 6.35f, .12f, 5, .12f).q(0x2affff, 6.9f, 2.8f, 6.35f, .12f, 5, .12f);
                break;
            }
            case MARKET: {
                shell(0xe8e8e0, 0x4aa04a, 0xc8c8c0, 5.2f);
                int[] pc = {0xe84a4a, 0x4a8ae8, 0xf0c030, 0x4ac870, 0xe87ab0, 0xf08a30};
                for (int r = 0; r < 3; r++) {
                    float z = -4.2f + r * 2.3f;
                    box(0, 0.25f, z, 10.5f, 0.1f, 0.9f, 0x707880); box(0, 0.25f, z, 10.5f, 2f, 0.12f, 0x909aa4);
                    for (int lvl = 0; lvl < 3; lvl++) { box(0, 0.5f + lvl * 0.65f, z, 10.5f, 0.06f, 0.9f, 0xaab4be);
                        for (int k = 0; k < 11; k++) box(-5f + k * 1f, 0.56f + lvl * 0.65f, z + ((k % 2) * 0.2f - 0.1f), 0.7f, 0.5f, 0.5f, pc[(k + lvl * 2 + r) % 6]); }
                }
                for (int i = 0; i < 2; i++) { float x = -4.5f + i * 3.5f; box(x, 0.25f, 3.6f, 2.6f, 1f, 0.9f, 0x555a60); box(x, 1.25f, 3.6f, 2.4f, 0.06f, 0.6f, 0x222222); box(x + 1.6f, 0.25f, 3.6f, 0.4f, 1.5f, 0.4f, 0x2a6ac0); }
                for (int i = 0; i < 3; i++) { float x = 3.8f + i * 0.9f; box(x, 0.2f, 4.2f, 0.7f, 0.12f, 0.9f, 0x333333); box(x, 0.32f, 4.2f, 0.7f, 0.5f, 0.9f, 0xb0b8c0); box(x - 0.3f, 0.8f, 3.7f, 0.1f, 0.8f, 0.1f, 0xb0b8c0); }
                halle(0xe8e8e0, 0x4aa04a, 5.2f, "DORFLADEN", 0x80ff90); for (int i = 0; i < 3; i++) leucht.q(0xf4f8ff, -4.2f + i * 4.2f, 5.12f, -.6f, .3f, .08f, 7);
                break;
            }
            case FIRE: {
                // Zwei Tore nach vorn, Schlauchturm links hinten, oben Mannschaftsräume
                int rot = 0xb03a30, hell = 0xe8e0d0, dk = 0x3a4048;
                box(0, 0, 0, 15, 0.25f, 13, 0x8c8c88);
                box(0, .25f, -6f, 14f, 7.4f, .5f, rot); box(-6.75f, .25f, 0, .5f, 7.4f, 12.5f, rot); box(6.75f, .25f, 0, .5f, 7.4f, 12.5f, rot);
                box(0, .25f, 6f, .9f, 4.3f, .5f, rot); box(-6.3f, .25f, 6f, .5f, 4.3f, .5f, rot); box(6.3f, .25f, 6f, .5f, 4.3f, .5f, rot);
                box(0, 4.55f, 6f, 14f, 3.1f, .5f, rot); box(0, 4.55f, 6.3f, 14.2f, .3f, .2f, hell); box(0, 7.2f, 6.3f, 14.2f, .25f, .2f, hell);
                box(0, 4.2f, 0, 13f, .25f, 11.8f, 0xd8d4c8); box(0, 7.65f, 0, 14.6f, .35f, 13.2f, dk); for (int k = -1; k <= 1; k += 2) { box(0, 8f, k * 6.4f, 14.6f, .5f, .3f, hell); box(k * 7.15f, 8f, 0, .3f, .5f, 13.1f, hell); }
                for (int i = 0; i < 6; i++) { float x = -5.6f + i * 2.24f; box(x, 5.15f, 6.27f, 1.3f, 1.45f, .06f, GLAS); box(x, 5.05f, 6.32f, 1.5f, .1f, .14f, hell); box(x, 5.15f, -6.27f, 1.3f, 1.45f, .06f, GLAS); }
                for (int k = -1; k <= 1; k += 2) for (int i = 0; i < 4; i++) box(k * 7.02f, 5.15f, -4.2f + i * 2.8f, .06f, 1.45f, 1.3f, GLAS);
                for (int k = -1; k <= 1; k += 2) { stadt.q(0xd8dce0, k * 3.3f, 4.05f, 5.6f, 5.4f, .5f, .5f); box(k * 3.3f, .26f, 6.6f, 5.2f, .02f, .16f, 0xe8c040); box(k * 6.98f, .25f, 0, .14f, .5f, 12.4f, hell); } // aufgerollte Tore, Sockel
                // Turm zum Trocknen der Schläuche
                box(-5.3f, 8f, -4.4f, 3.2f, 6.4f, 3.2f, rot); box(-5.3f, 14.4f, -4.4f, 3.7f, .35f, 3.7f, dk); for (int k = 0; k < 2; k++) { box(-5.3f, 9.4f + k * 2.4f, -2.77f, 1f, 1.4f, .06f, GLAS); box(-3.67f, 9.4f + k * 2.4f, -4.4f, .06f, 1.4f, 1f, GLAS); } box(-5.3f, 14.75f, -4.4f, .12f, 2f, .12f, 0xd8d8d8); leucht.q(0xff3030, -5.3f, 16.85f, -4.4f, .25f, .25f, .25f);
                box(3f, 8f, -2f, 2.4f, 1.1f, 1.8f, 0xb8bcc0); box(3f, 9.1f, -2f, 2.6f, .12f, 2f, dk);
                // innen: Spinde, Helme, Schläuche, Rutschstange, Werkbank
                for (int i = 0; i < 6; i++) { box(6.2f, .25f, -4.6f + i * 1.1f, .6f, 2f, 1.02f, i % 2 == 0 ? 0xc03a30 : 0xa83028); stadt.q(0xf0c030, 6.2f, 2.4f, -4.6f + i * 1.1f, .4f, .26f, .46f).q(0x2a3038, 5.88f, 1.4f, -4.3f + i * 1.1f, .04f, .3f, .06f); }
                for (int i = 0; i < 4; i++) { stadt.q(0xe8e0c8, -6.35f, 1.5f, -3.6f + i * 1.3f, .3f, .8f, .8f).q(0x3a4048, -6.3f, 1.5f, -3.6f + i * 1.3f, .32f, .3f, .3f); }
                box(3.2f, .25f, -5.2f, 3.4f, .95f, .9f, 0x6a5a4a); stadt.q(0xc03030, 2.4f, 1.4f, -5.2f, .7f, .35f, .4f).q(0xd8d8d8, 3.8f, 1.3f, -5.2f, .9f, .12f, .3f); box(0, .25f, -4.2f, .14f, 3.95f, .14f, 0xe0c060);
                stadt.q(0xe8c040, .9f, .5f, 3.6f, .5f, .5f, .5f).q(0xe8c040, 5.2f, .5f, 3.9f, .5f, .5f, .5f);
                for (int k = -1; k <= 1; k += 2) { leucht.q(0xfff0d0, k * 3.3f, 4.14f, .5f, .3f, .08f, 6); leucht.q(0x3a80ff, k * 6.3f, 4.75f, 6.5f, .3f, .3f, .3f); }
                leucht.schild(stadt, "FEUERWEHR", 0, 7.7f, 6.62f, .16f, 0xffe0b0);
                fest(-3.3f, 1.8f, .6f, 2.5f, 3f, 8f);
                break;
            }
            case BURGER: {
                box(0, 0, 0, 13, 0.25f, 14, 0x9a9a92);
                box(0, 0.25f, -6f, 11f, 3.6f, 0.4f, 0xe8c040); box(-5.5f, 0.25f, -3.5f, 0.4f, 3.6f, 5f, 0xe8c040); box(5.5f, 0.25f, -3.5f, 0.4f, 3.6f, 5f, 0xe8c040);
                box(0, 3.85f, -4f, 12f, 0.35f, 4.4f, 0xc03030);
                box(-2.2f, 0.25f, -2.0f, 6.4f, 1.1f, 0.9f, 0xd8d8d0); box(-2.2f, 1.35f, -2.0f, 6.6f, 0.1f, 1.0f, 0xc03030);
                box(1.4f, 0.25f, -3.8f, 2.6f, 1.0f, 1.2f, 0x555a60); box(1.4f, 1.25f, -3.8f, 2.2f, 0.1f, 0.9f, 0x151515); box(-0.8f, 0.25f, -5.2f, 1.2f, 1.9f, 0.9f, 0xb0b8c0);
                box(0, 2.0f, -5.7f, 5f, 1.4f, 0.1f, 0x222222); for (int i = 0; i < 4; i++) { box(-1.8f + i * 1.2f, 2.9f - i * 0.0f, -5.6f, 0.9f, 0.15f, 0.05f, 0xf0f0f0); box(-1.8f + i * 1.2f, 2.5f, -5.6f, 0.9f, 0.15f, 0.05f, 0xe8c040); box(-1.8f + i * 1.2f, 2.1f, -5.6f, 0.9f, 0.15f, 0.05f, 0xe84a4a); }
                box(0, 4.2f, -4f, 3.4f, 0.5f, 3.2f, 0xd89a40); box(0, 4.7f, -4f, 3.4f, 0.3f, 3.2f, 0x4aa84a); box(0, 5.0f, -4f, 3.4f, 0.4f, 3.2f, 0x6a3a20); box(0, 5.4f, -4f, 3.4f, 0.6f, 3.2f, 0xd89a40);
                for (int i = 0; i < 3; i++) { float x = -4.2f + i * 4.2f; box(x, 0.25f, 3.5f, 1.5f, 0.1f, 1.5f, 0xe84a4a); box(x, 0.25f, 3.5f, 0.15f, 0.9f, 0.15f, 0x333333); box(x, 1.15f, 3.5f, 1.7f, 0.1f, 1.7f, 0xf2f2f2);
                    for (int k = 0; k < 2; k++) { float sx = x + (k == 0 ? -1.3f : 1.3f); box(sx, 0.25f, 3.5f, 0.15f, 0.6f, 0.15f, 0x333333); box(sx, 0.85f, 3.5f, 0.55f, 0.12f, 0.55f, 0xc03030); } }
                break;
            }
            case GARAGE: {
                box(0, 0, 0, 13, 0.25f, 11, 0x7c7c78);
                box(0, 0.25f, -5f, 12f, 4.6f, 0.5f, 0xd8d0b8); box(-6f, 0.25f, 0, 0.5f, 4.6f, 10f, 0xd0c8b0); box(6f, 0.25f, 0, 0.5f, 4.6f, 10f, 0xd0c8b0);
                box(0, 4.85f, 0, 13.4f, 0.4f, 11f, 0xb04030);
                box(0, 0.25f, 4f, 10f, 0.3f, 1f, 0x555555);
                box(-3.5f, 0.25f, -1f, 1f, 1.1f, 3.2f, 0x505860); box(-3.5f, 1.35f, -1f, 0.5f, 0.6f, 2.6f, 0xf0c030);   // Hebebuehne
                box(3.5f, 0.25f, -3.8f, 2.4f, 1.6f, 0.9f, 0xc03030); box(3.5f, 1.85f, -3.8f, 2.2f, 0.2f, 0.8f, 0x303030); // Werkbank/Werkzeugkasten
                box(0, 3.7f, -4.6f, 6f, 1f, 0.1f, 0xf0f0f0); box(0, 3.9f, -4.7f, 5f, 0.6f, 0.1f, 0xc03030);
                box(2f, 0.25f, 1.5f, 1.2f, 0.9f, 1.2f, 0x3a3a3a);
                break;
            }
        }
        ModelInstance fertig = stadt.haus(); stadt = null; return fertig;
    }

    /** In der Feuerwache steht derselbe Wagen, der auch durch die Stadt fährt. */
    private void wagen(GameWorld w, Lm l) {
        var t = ch.blockcity.vehicles.VehicleType.get("firetruck"); l.wagen = new ch.blockcity.entity.Car(); ch.blockcity.vehicles.VehicleFactory.fuellen(l.wagen, w, t, new Color(t.paints[0]));
        toWorld(l, -3.3f, .6f, tmpV); l.wagen.pos.set(tmpV.x, l.y + .25f, tmpV.z); l.wagen.yaw = l.yaw; l.wagen.syncInstance();
    }
    private static float[] windPos(int i) { return new float[]{(i - 1) * 15f, (i % 2 == 0 ? -4f : 6f)}; }

    private Model buildAnim(int type) {
        switch (type) {
            case WHEEL: {
                begin(false);
                float R = 13f;
                for (int s = -1; s <= 1; s += 2) {
                    for (int i = 0; i < 24; i++) {
                        float a = i * 15f;
                        rbox(MathUtils.cosDeg(a) * R, MathUtils.sinDeg(a) * R, s * 1.6f, 0.5f, 3.6f, 0.5f, 0, 0, 1, a, i % 2 == 0 ? 0xe84a4a : 0xf0f0f0);
                    }
                    for (int i = 0; i < 8; i++) rbox(0, 0, s * 1.6f, 0.3f, 2 * R, 0.3f, 0, 0, 1, i * 22.5f, 0xd0d0d8);
                }
                for (int i = 0; i < 8; i++) { float a = i * 45f; rbox(MathUtils.cosDeg(a) * R, MathUtils.sinDeg(a) * R, 0, 0.3f, 0.3f, 3.4f, 0, 0, 1, 0, 0x808890); }
                box(0, -0.8f, 0, 1.6f, 1.6f, 4.6f, 0xe8c040);
                return end();
            }
            case LIGHTHOUSE: {
                begin(true);
                box(0, -1.2f, 0, 3.74f, 2.4f, 3.74f, 0xfff0a0);
                return end();
            }
            case WINDMILLS: {
                begin(false);
                box(0, -0.5f, 0.4f, 1f, 1f, 1.4f, 0xd8d8d8);
                for (int i = 0; i < 3; i++) rbox(0, 0, 0.4f, 0.7f, 11f, 0.15f, 0, 0, 1, 0, 0xf4f4f4);
                for (int i = 0; i < 3; i++) rbox(0, 0, 0.4f, 0.7f, 11f, 0.15f, 0, 0, 1, i * 120f, 0xf4f4f4);
                return end();
            }
        }
        return null;
    }

    // ---------------------------------------------------------------- Platzierung
    private boolean freeTile(byte t) { return t == CityMap.GRASS || t == CityMap.PARK || t == CityMap.LOT || t == CityMap.PLAZA || t == CityMap.SIDEWALK || t == CityMap.BEACH; }

    private boolean freeArea(CityMap c, int cx, int cz, int r) {
        float h0 = c.heightAt(cx, cz);
        for (int dz = -r; dz <= r; dz++) for (int dx = -r; dx <= r; dx++) {
            int x = cx + dx, z = cz + dz;
            if (!CityMap.inside(x, z) || !freeTile(c.tile(x, z))) return false;
            if (Math.abs(c.heightAt(x, z) - h0) > 0.35f) return false;
            if (c.districtAt(CityMap.cellCenter(x), CityMap.cellCenter(z)) == CityMap.D_AIRPORT) return false;
        }
        return true;
    }

    private static final int[] DX = {0, 1, 0, -1}, DZ = {1, 0, -1, 0};

    /** Richtung (0..3) zur naechsten Strasse oder -1. */
    private int roadDir(CityMap c, int cx, int cz, int r) {
        for (int k = r + 1; k <= r + 5; k++) for (int d = 0; d < 4; d++) if (c.isRoad(cx + DX[d] * k, cz + DZ[d] * k)) return d;
        return -1;
    }
    private int waterDir(CityMap c, int cx, int cz, int r) {
        for (int k = r + 1; k <= r + 4; k++) for (int d = 0; d < 4; d++) if (c.tile(cx + DX[d] * k, cz + DZ[d] * k) == CityMap.WATER) return d;
        return -1;
    }

    private void place(GameWorld w) {
        CityMap c = w.city;
        Random r = new Random(c.seed * 131 + 977);
        int[] order = {STADIUM, WHEEL, LIGHTHOUSE, CHURCH, WAREHOUSE, GARAGE, WINDMILLS, RADIO, WATERTOWER, STATUE, CLUB, MARKET, FIRE, BURGER};
        for (int type : order) {
            int rad = RADIUS[type];
            for (int tries = 0; tries < 60000; tries++) {
                int cx = 14 + r.nextInt(CityMap.ALT - 28), cz = 14 + r.nextInt(CityMap.ALT - 28);
                if (!freeArea(c, cx, cz, rad)) continue;
                int rd = roadDir(c, cx, cz, rad), wd = waterDir(c, cx, cz, rad);
                if (type == LIGHTHOUSE) { if (wd < 0) continue; }
                else if (type != WINDMILLS && type != RADIO && rd < 0) continue;
                else if ((type == WINDMILLS || type == RADIO) && rd >= 0 && tries < 20000) continue; // gern abseits
                float px = CityMap.cellCenter(cx), pz = CityMap.cellCenter(cz);
                boolean near = false;
                for (Lm o : list) { float dx = o.x - px, dz = o.z - pz; if (dx * dx + dz * dz < 260f * 260f) { near = true; break; } }
                if (near && type < CLUB) continue;
                if (type >= CLUB) {
                    boolean close = false;
                    for (Lm o : list) { float dx = o.x - px, dz = o.z - pz; if (dx * dx + dz * dz < 120f * 120f) { close = true; break; } }
                    if (close) continue;
                    byte dist = c.districtAt(px, pz);
                    boolean good = type == CLUB ? dist == CityMap.D_DOWNTOWN : type == MARKET ? (dist == CityMap.D_RESIDENTIAL || dist == CityMap.D_SUBURB) : type == FIRE ? (dist == CityMap.D_DOWNTOWN || dist == CityMap.D_RESIDENTIAL) : (dist == CityMap.D_BEACH || dist == CityMap.D_RESORT || dist == CityMap.D_DOWNTOWN);
                    if (!good && tries < 40000) continue;
                }
                Lm l = new Lm();
                l.type = type; l.x = px; l.z = pz; l.y = c.heightAt(cx, cz); l.name = NAMES[type];
                int fd = type == LIGHTHOUSE ? (wd >= 0 ? wd : 0) : (rd >= 0 ? rd : 0);
                l.yaw = MathUtils.atan2(DX[fd], DZ[fd]);
                l.radius = (rad + 1) * CityMap.CELL;
                if (type >= CLUB) { l.radius = 14f; l.yaw = MathUtils.atan2(DX[fd], DZ[fd]); }
                if (type == STADIUM) l.yaw = (fd % 2 == 0) ? 0f : MathUtils.PI * 0.5f;
                bau = l; karte = c;
                l.bodyI = buildBody(type);
                bau = null; l.lichter = leucht.fertig();
                l.bodyI.transform.setToTranslation(l.x, l.y, l.z).rotate(Vector3.Y, l.yaw * MathUtils.radDeg);
                for (ModelInstance q : l.lichter) q.transform.set(l.bodyI.transform);
                ch.blockcity.render.CityRenderer.steht(null, l.bodyI);
                l.anim = buildAnim(type);
                if (l.anim != null) l.animI = new ModelInstance(l.anim);
                if (type == LIGHTHOUSE) l.radius = 40f;
                if (type == RADIO) l.radius = 70f;
                l.c.set(l.x, l.y + (type >= CLUB ? 3f : 12f), l.z);
                list.add(l);
                c.pois.add(poiFor(l));
                addColliders(c, l);
                break;
            }
        }
    }

    /** Box in lokalen Koordinaten (x0,z0)-(x1,z1) als Platzhalter für die Planung. Fest sind die gezeichneten Kisten. */
    private void lbox(CityMap c, Lm l, float x0, float z0, float x1, float z1, float h) {
        float s = MathUtils.sin(l.yaw), co = MathUtils.cos(l.yaw);
        float ax = l.x + x0 * co + z0 * s, az = l.z - x0 * s + z0 * co;
        float bx = l.x + x1 * co + z1 * s, bz = l.z - x1 * s + z1 * co;
        c.addBox(Math.min(ax, bx), Math.min(az, bz), Math.max(ax, bx), Math.max(az, bz), CityMap.PLAN);
    }

    private void addColliders(CityMap c, Lm l) {
        switch (l.type) {
            case STADIUM:
                lbox(c, l, -33f, -29.6f, 33f, -28.4f, 9f);
                lbox(c, l, -33f, 28.4f, -5f, 29.6f, 9f); lbox(c, l, 5f, 28.4f, 33f, 29.6f, 9f);
                lbox(c, l, -34.6f, -29.6f, -33.4f, 29.6f, 9f); lbox(c, l, 33.4f, -29.6f, 34.6f, 29.6f, 9f);
                for (int i = 0; i < 4; i++) { float fx = (i % 2 == 0 ? -1 : 1) * 36f, fz = (i < 2 ? -1 : 1) * 30f; lbox(c, l, fx - 0.6f, fz - 0.6f, fx + 0.6f, fz + 0.6f, 24f); }
                break;
            case WAREHOUSE:
                lbox(c, l, -12.3f, -10.3f, 12.3f, -9.7f, 8f); lbox(c, l, -12.3f, -10f, -11.7f, 10f, 8f); lbox(c, l, 11.7f, -10f, 12.3f, 10f, 8f);
                break;
            case CLUB:
                lbox(c, l, -7.3f, -6.3f, 7.3f, -5.7f, 5.5f); lbox(c, l, -7.3f, -6f, -6.7f, 6f, 5.5f); lbox(c, l, 6.7f, -6f, 7.3f, 6f, 5.5f);
                lbox(c, l, -2.2f, -5.4f, 2.2f, -4.2f, 1.4f); lbox(c, l, 5f, -4.5f, 6.2f, 2.5f, 1.4f);
                break;
            case MARKET:
                lbox(c, l, -7.3f, -6.3f, 7.3f, -5.7f, 5.5f); lbox(c, l, -7.3f, -6f, -6.7f, 6f, 5.5f); lbox(c, l, 6.7f, -6f, 7.3f, 6f, 5.5f);
                for (int i = 0; i < 3; i++) lbox(c, l, -5.3f, -4.6f + i * 2.3f, 5.3f, -3.8f + i * 2.3f, 2.4f);
                break;
            case FIRE:
                lbox(c, l, -7.3f, -6.3f, 7.3f, -5.7f, 5.8f); lbox(c, l, -7.3f, -6f, -6.7f, 6f, 5.8f); lbox(c, l, 6.7f, -6f, 7.3f, 6f, 5.8f);
                lbox(c, l, -1.4f, -5.5f, 1.4f, 3.4f, 3f);
                break;
            case BURGER:
                lbox(c, l, -5.7f, -6.2f, 5.7f, -5.8f, 4f); lbox(c, l, -5.7f, -6f, -5.3f, -1f, 4f); lbox(c, l, 5.3f, -6f, 5.7f, -1f, 4f);
                lbox(c, l, -5.5f, -2.5f, 1f, -1.5f, 1.4f); lbox(c, l, 0f, -4.5f, 2.8f, -3.1f, 1.4f);
                break;
            case GARAGE:
                lbox(c, l, -6.25f, -5.25f, 6.25f, -4.75f, 4.6f); lbox(c, l, -6.25f, -5f, -5.75f, 5f, 4.6f); lbox(c, l, 5.75f, -5f, 6.25f, 5f, 4.6f);
                break;
            case CHURCH:
                lbox(c, l, -4.5f, -6f, -4f, 10f, 9f); lbox(c, l, 4f, -6f, 4.5f, 10f, 9f);
                lbox(c, l, -4.5f, 9.8f, -1.3f, 10.2f, 9f); lbox(c, l, 1.3f, 9.8f, 4.5f, 10.2f, 9f);
                lbox(c, l, -2.5f, -10.5f, 2.5f, -5.5f, 20f);
                break;
            case LIGHTHOUSE:
                lbox(c, l, -6.4f, -6.4f, 6.4f, 6.4f, 28f);
                break;
            case RADIO:
                lbox(c, l, -2.5f, -2.5f, 2.5f, 2.5f, 20f);
                break;
            case WATERTOWER:
                for (int i = 0; i < 4; i++) { float sx = (i % 2 == 0 ? -1 : 1) * 2.2f, sz = (i < 2 ? -1 : 1) * 2.2f; lbox(c, l, sx - 0.35f, sz - 0.35f, sx + 0.35f, sz + 0.35f, 13f); }
                break;
            case STATUE:
                lbox(c, l, -3f, -3f, 3f, 3f, 6f);
                break;
            case WHEEL:
                lbox(c, l, -10.5f, -1.5f, -7.5f, 1.5f, 3.4f);
                for (int sg = -1; sg <= 1; sg += 2) { lbox(c, l, -7.8f, sg * 2.6f - 0.8f, -6.2f, sg * 2.6f + 0.8f, 1f); lbox(c, l, 6.2f, sg * 2.6f - 0.8f, 7.8f, sg * 2.6f + 0.8f, 1f); }
                break;
            case WINDMILLS:
                for (int i = 0; i < 3; i++) { float[] pp = windPos(i); lbox(c, l, pp[0] - 0.65f, pp[1] - 0.65f, pp[0] + 0.65f, pp[1] + 0.65f, 25f); }
                break;
            default: break;
        }
    }

    private CityMap.PointOfInterest poiFor(Lm l) { return new CityMap.PointOfInterest("landmark", l.name, l.x, l.z); }

    /** Lokale Koordinaten in Welt umrechnen. */
    private void toWorld(Lm l, float lx, float lz, Vector3 out) {
        float s = MathUtils.sin(l.yaw), co = MathUtils.cos(l.yaw);
        out.set(l.x + lx * co + lz * s, l.y, l.z - lx * s + lz * co);
    }

    private void placeKoffer(GameWorld w) {
        CityMap c = w.city;
        Random r = new Random(c.seed * 17 + 5);
        int n = 0;
        // Innenräume
        float[][] lagerhalle = {{-8f, -2f}, {8f, -8f}, {-2f, 4f}};
        float[][] garage = {{4f, 2f}, {-3.5f, -4f}};
        float[][] stadion = {{0f, 0f}, {-15f, 8f}, {15f, -8f}, {-19.5f, -10f}};
        float[][] kirche = {{0f, 6f}, {0f, -8f}};
        for (Lm l : list) {
            if (l.type >= CLUB) continue; // neue Gebäude erst ab Index KOFFER_BASE
            float[][] spots = l.type == WAREHOUSE ? lagerhalle : l.type == GARAGE ? garage : l.type == STADIUM ? stadion : l.type == CHURCH ? kirche : l.type == WHEEL ? new float[][]{{-9f, 2f}} : l.type == LIGHTHOUSE ? new float[][]{{5f, 3f}} : l.type == CLUB ? new float[][]{{-5f, 2f}} : l.type == MARKET ? new float[][]{{0f, 1.6f}} : l.type == FIRE ? new float[][]{{4.5f, 1.5f}} : l.type == BURGER ? new float[][]{{3.5f, 0.5f}} : null;
            if (spots == null) continue;
            for (float[] s : spots) {
                if (n >= KOFFER) break;
                toWorld(l, s[0], s[1], tmpV);
                kx[n] = tmpV.x; ky[n] = l.y; kz[n] = tmpV.z; if (l.type >= CLUB) kval[n] = -(150 + 50 * (l.type - CLUB)); n++;
            }
        }
        int guard = 0;
        while (n < KOFFER_BASE && guard++ < 200000) {
            int cx = 8 + r.nextInt(CityMap.ALT - 16), cz = 8 + r.nextInt(CityMap.ALT - 16);
            byte t = c.tile(cx, cz);
            int cat = n % 4; // 0 Gasse/Hof, 1 Park, 2 Strand, 3 Plaza/Gehsteig an Gebaeude
            boolean ok;
            if (cat == 0) ok = t == CityMap.LOT;
            else if (cat == 1) ok = t == CityMap.PARK;
            else if (cat == 2) ok = t == CityMap.BEACH;
            else ok = (t == CityMap.PLAZA || t == CityMap.SIDEWALK) && c.tile(cx + 1, cz) == CityMap.BUILDING;
            if (!ok || c.districtAt(CityMap.cellCenter(cx), CityMap.cellCenter(cz)) == CityMap.D_AIRPORT) continue;
            float px = CityMap.cellCenter(cx), pz = CityMap.cellCenter(cz);
            boolean close = false;
            for (int k = 0; k < n; k++) { float dx = kx[k] - px, dz = kz[k] - pz; if (dx * dx + dz * dz < 220f * 220f) { close = true; break; } } // weit verteilt
            if (close) continue;
            kx[n] = px; ky[n] = c.heightAt(cx, cz); kz[n] = pz; n++;
        }
        for (; n < KOFFER_BASE; n++) { kx[n] = 0; ky[n] = -999f; kz[n] = 0; kgot[n] = Long.MAX_VALUE; }
        // begehbare Gebäude: je ein Koffer mit festem Wert
        for (Lm l : list) {
            if (l.type < CLUB || n >= KOFFER) continue;
            float[] s = l.type == CLUB ? new float[]{-5f, 2f} : l.type == MARKET ? new float[]{0f, 1.6f} : l.type == FIRE ? new float[]{4.5f, 1.5f} : l.type == BURGER ? new float[]{3.5f, 0.5f} : null;
            if (s == null) continue;
            toWorld(l, s[0], s[1], tmpV);
            kx[n] = tmpV.x; ky[n] = l.y; kz[n] = tmpV.z; kval[n] = -(150 + 50 * (l.type - CLUB)); n++;
        }
        for (; n < KOFFER; n++) { kx[n] = 0; ky[n] = -999f; kz[n] = 0; kgot[n] = Long.MAX_VALUE; }
        for (int i = 0; i < KOFFER; i++) if (kval[i] >= 0) kval[i] = 100 + (int) (Math.pow((i * 7919 + 13) % 100 / 100.0, 2) * 500 / 50) * 50; else kval[i] = -kval[i];
    }

    private void placeBundles(GameWorld w) {
        CityMap c = w.city;
        Random r = new Random(c.seed * 31 + 7);
        int n = 0, guard = 0;
        while (n < BUN && guard++ < 200000) {
            int cx = 8 + r.nextInt(CityMap.ALT - 16), cz = 8 + r.nextInt(CityMap.ALT - 16);
            byte t = c.tile(cx, cz);
            boolean ok = (n % 2 == 0) ? t == CityMap.LOT : t == CityMap.PARK;
            if (!ok || c.districtAt(CityMap.cellCenter(cx), CityMap.cellCenter(cz)) == CityMap.D_AIRPORT) continue;
            float px = CityMap.cellCenter(cx), pz = CityMap.cellCenter(cz);
            boolean close = false;
            for (int k = 0; k < n; k++) { float dx = bx[k] - px, dz = bz[k] - pz; if (dx * dx + dz * dz < 30f * 30f) { close = true; break; } }
            for (int k = 0; k < KOFFER && !close; k++) { float dx = kx[k] - px, dz = kz[k] - pz; if (dx * dx + dz * dz < 12f * 12f) close = true; }
            if (close) continue;
            bx[n] = px; by[n] = c.heightAt(cx, cz); bz[n] = pz; bval[n] = 50 + 10 * r.nextInt(16); n++;
        }
        for (; n < BUN; n++) { by[n] = -999f; bgot[n] = Long.MAX_VALUE; }
    }

    private void buildShared() {
        begin(false);
        box(0, 0, 0, 0.5f, 0.14f, 0.3f, 0x3c9a4c); box(0, 0.14f, 0, 0.52f, 0.05f, 0.12f, 0xe8d890);
        bundle = new ModelInstance(end());
        begin(false);
        box(0, 0, 0, 0.8f, 0.55f, 0.22f, 0x1f8a3a); box(0, 0.55f, 0, 0.3f, 0.12f, 0.12f, 0x145a28);
        box(0, 0.22f, 0.12f, 0.12f, 0.12f, 0.04f, 0xf0c030); box(0.25f, 0.28f, 0.12f, 0.1f, 0.06f, 0.04f, 0xf0c030); box(-0.25f, 0.28f, 0.12f, 0.1f, 0.06f, 0.04f, 0xf0c030);
        kofferM = end();
        koffer = new ModelInstance(kofferM);
        // Lichtsaeule
        begin(true);
        box(0, 0, 0, 0.06f, 3.6f, 0.06f, 0x40ff80);
        gondolaM = end(); // (Name irrefuehrend: Saeule)
        gondolaM.materials.get(0).set(ColorAttribute.createEmissive(0.1f, 1f, 0.3f, 1f));
        pillar = new ModelInstance(gondolaM);
        begin(false);
        box(0, -2.2f, 0, 2.4f, 1.9f, 2.0f, 0xffffff); box(0, -0.3f, 0, 2.6f, 0.25f, 2.2f, 0x505058); box(-0.9f, -0.5f, 0, 0.1f, 0.5f, 0.1f, 0x505058); box(0.9f, -0.5f, 0, 0.1f, 0.5f, 0.1f, 0x505058);
        gondM = end();
        int[] gc = {0xe84a4a, 0x4a8ae8, 0xf0c030, 0x4ac870, 0xe87ab0, 0xf08a30, 0x8a5ae8, 0x40c8d8};
        for (int i = 0; i < 8; i++) {
            gondolas[i] = new ModelInstance(gondM);
            gondolas[i].materials.get(0).set(ColorAttribute.createDiffuse(new Color((gc[i] << 8) | 0xff)));
        }
    }
    private Model gondM; private ModelInstance pillar;

    // ---------------------------------------------------------------- System
    public Landmarks(GameWorld w) {
        place(w);
        placeKoffer(w);
        placeBundles(w);
        buildShared();
        load();
        System.out.println("[LM] Geldkoffer platziert: " + kofferTotal());
    }

    private Preferences prefs() { try { return Gdx.app != null ? Gdx.app.getPreferences(ch.blockcity.Worlds.prefs("blockcity_landmarks")) : null; } catch (Throwable t) { return null; } }

    private void load() {
        Preferences pr = prefs();
        if (pr == null) return;
        String bs = pr.getString("buendel", "");
        if (!bs.isEmpty()) {
            String[] bp = bs.split(",");
            long nw = System.currentTimeMillis();
            for (int i = 0; i < BUN && i < bp.length; i++) {
                try { long t = Long.parseLong(bp[i]); if (t > 0 && nw - t < RESPAWN_MS && bgot[i] != Long.MAX_VALUE) bgot[i] = t; } catch (NumberFormatException e) { }
            }
        }
        String s = pr.getString("koffer", "");
        if (s.isEmpty()) return;
        String[] parts = s.split(",");
        long now = System.currentTimeMillis();
        for (int i = 0; i < KOFFER && i < parts.length; i++) {
            try {
                long t = Long.parseLong(parts[i]);
                if (t > 0 && now - t < RESPAWN_MS && kgot[i] != Long.MAX_VALUE) { kgot[i] = t; kfound++; }
            } catch (NumberFormatException e) { }
        }
    }

    private void save() {
        Preferences pr = prefs();
        if (pr == null) return;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < KOFFER; i++) { if (i > 0) sb.append(','); sb.append(kgot[i] == Long.MAX_VALUE ? 0 : kgot[i]); }
        pr.putString("koffer", sb.toString());
        StringBuilder sb2 = new StringBuilder();
        for (int i = 0; i < BUN; i++) { if (i > 0) sb2.append(','); sb2.append(bgot[i] == Long.MAX_VALUE ? 0 : bgot[i]); }
        pr.putString("buendel", sb2.toString());
        pr.flush();
    }

    private boolean avail(int i) { return kgot[i] == 0 || (kgot[i] != Long.MAX_VALUE && false); }

    private boolean geprueft;
    /** Liegt ein Fund in einem festen Teil, schiebe ich ihn daneben, damit ich ihn erreiche. */
    private void ausKisten(CityMap c) {
        for (int i = 0; i < KOFFER + BUN; i++) {
            boolean k = i < KOFFER; int j = k ? i : i - KOFFER;
            float[] x = k ? kx : bx, y = k ? ky : by, z = k ? kz : bz;
            if (y[j] < -900) continue;
            tmpV.set(x[j], y[j] + .3f, z[j]);
            for (int n = 0; n < 4 && c.resolveCircle(tmpV, .5f, null); n++) { x[j] = tmpV.x; z[j] = tmpV.z; }
        }
    }

    @Override
    public void update(GameWorld w, float dt) {
        Player p = w.player;
        if (!geprueft) { geprueft = true; ausKisten(w.city); }
        if (p.dead) return;
        float r = p.vehicle != null ? 2.8f : 1.6f;
        for (int i = 0; i < KOFFER; i++) {
            if (kgot[i] != 0) continue;
            float dx = kx[i] - p.pos.x, dz = kz[i] - p.pos.z, dy = ky[i] - p.pos.y;
            if (dx * dx + dz * dz < r * r && dy < 3f && dy > -3f) {
                kgot[i] = System.currentTimeMillis(); kfound++;
                w.addMoney(kval[i], null);
                Gdx.app.log("LM", "Geldkoffer " + i + " eingesammelt CHF " + kval[i]);
                w.toast("+CHF " + kval[i] + " Geldkoffer (" + kfound + "/" + KOFFER + ")", 3f, new Color(0.4f, 1f, 0.5f, 1));
                save();
            }
        }
        for (int i = 0; i < BUN; i++) {
            if (bgot[i] != 0) continue;
            float dx = bx[i] - p.pos.x, dz = bz[i] - p.pos.z, dy = by[i] - p.pos.y;
            if (dx * dx + dz * dz < r * r && dy < 3f && dy > -3f) {
                bgot[i] = System.currentTimeMillis();
                w.addMoney(bval[i], null);
                w.toast("+CHF " + bval[i] + " Geldbündel", 2.5f, new Color(0.6f, 1f, 0.6f, 1));
                save();
            }
        }
        saveT += dt;
        if (saveT > 30f) { saveT = 0; respawnCheck(); }
    }

    private void respawnCheck() {
        long now = System.currentTimeMillis();
        for (int i = 0; i < KOFFER; i++) if (kgot[i] != 0 && kgot[i] != Long.MAX_VALUE && now - kgot[i] > RESPAWN_MS) { kgot[i] = 0; kfound--; }
        for (int i = 0; i < BUN; i++) if (bgot[i] != 0 && bgot[i] != Long.MAX_VALUE && now - bgot[i] > RESPAWN_MS) bgot[i] = 0;
    }

    @Override
    public void render3d(GameWorld w, RenderContext ctx) {
        float t = w.time;
        float dark = WeatherSystem.dark;
        Vector3 cam = ctx.cam.position;
        for (int i = 0; i < list.size; i++) {
            Lm l = list.get(i);
            float lim = ctx.viewDistance + l.radius;
            if (l.c.dst2(cam) > lim * lim) continue;
            if (!ctx.cam.frustum.sphereInFrustum(l.c, l.radius + 8f)) continue;
            ctx.batch.render(l.bodyI, ctx.env); for (ModelInstance q : l.lichter) ctx.batch.render(q, ctx.env);
            if (l.type == FIRE && l.c.dst2(cam) < 170 * 170) { if (l.wagen == null) wagen(w, l); ctx.batch.render(l.wagen.instance, ctx.env); }
            float yawDeg = l.yaw * MathUtils.radDeg;
            switch (l.type) {
                case WHEEL: {
                    l.animI.transform.setToTranslation(l.x, l.y, l.z).rotate(Vector3.Y, yawDeg).translate(0, 15.5f, 0).rotate(Vector3.Z, -t * 4f);
                    ctx.batch.render(l.animI, ctx.env);
                    for (int g = 0; g < 8; g++) {
                        float a = -t * 4f * MathUtils.degRad + g * MathUtils.PI2 / 8f;
                        gondolas[g].transform.setToTranslation(l.x, l.y, l.z).rotate(Vector3.Y, yawDeg).translate(MathUtils.cos(a) * 13f, 15.5f + MathUtils.sin(a) * 13f, 0);
                        ctx.batch.render(gondolas[g], ctx.env);
                    }
                    break;
                }
                case LIGHTHOUSE: {
                    if (dark > 0.15f) {
                        ch.blockcity.render.CityRenderer.leuchtturm(l.x, l.y + ch.blockcity.city.Moebel.FEUER, l.z);
                        l.animI.transform.setToTranslation(l.x, l.y + ch.blockcity.city.Moebel.FEUER, l.z).rotate(Vector3.Y, t * 60f);
                        ctx.batch.render(l.animI, ctx.env);
                    }
                    break;
                }
                case WINDMILLS: {
                    for (int k = 0; k < 3; k++) {
                        float[] pos = windPos(k);
                        l.animI.transform.setToTranslation(l.x, l.y, l.z).rotate(Vector3.Y, yawDeg).translate(pos[0], 25.8f, pos[1] + 1.6f).rotate(Vector3.Z, t * (40f + k * 9f));
                        ctx.batch.render(l.animI, ctx.env);
                    }
                    break;
                }
                default: break;
            }
        }
        // Geldkoffer
        float maxD = Math.min(ctx.viewDistance, 130f);
        Player p = w.player;
        for (int i = 0; i < KOFFER; i++) {
            if (kgot[i] != 0) continue;
            float dx = kx[i] - p.pos.x, dz = kz[i] - p.pos.z;
            float d2 = dx * dx + dz * dz;
            if (d2 > maxD * maxD) continue;
            tmpV.set(kx[i], ky[i] + 0.8f, kz[i]);
            if (!ctx.cam.frustum.sphereInFrustum(tmpV, 2f)) continue;
            float bob = MathUtils.sin(t * 2.2f + i) * 0.12f;
            koffer.transform.setToTranslation(kx[i], ky[i] + 0.7f + bob, kz[i]).rotate(Vector3.Y, (t * 100f + i * 40f) % 360f).translate(0, -0.1f, 0);
            ctx.batch.render(koffer, ctx.env);
            if (d2 < 70f * 70f) {
                pillar.transform.setToTranslation(kx[i], ky[i], kz[i]);
                ctx.batch.render(pillar, ctx.env);
            }
        }
        for (int i = 0; i < BUN; i++) {
            if (bgot[i] != 0) continue;
            float dx = bx[i] - p.pos.x, dz = bz[i] - p.pos.z;
            if (dx * dx + dz * dz > 60f * 60f) continue;
            tmpV.set(bx[i], by[i] + 0.4f, bz[i]);
            if (!ctx.cam.frustum.sphereInFrustum(tmpV, 1f)) continue;
            bundle.transform.setToTranslation(bx[i], by[i] + 0.35f + MathUtils.sin(t * 2f + i) * 0.08f, bz[i]).rotate(Vector3.Y, (t * 70f + i * 50f) % 360f);
            ctx.batch.render(bundle, ctx.env);
        }
    }

    /** Für Tests: Kamera vor ein Wahrzeichen dieser Art stellen. */
    public void debugBlick(int typ, float weit, float hoch, float seit, Vector3 auge, Vector3 ziel) { for (Lm l : list) if (l.type == typ) { toWorld(l, seit, weit, auge); auge.y = l.y + hoch; ziel.set(l.x, l.y + 4, l.z); return; } }
    /** Fuer Tests: Position vor einem Wahrzeichen (Index) schreiben, Rueckgabe false wenn nicht vorhanden. */
    public boolean debugViewpoint(int idx, Vector3 pos, float[] yawOut) {
        if (idx < 0 || idx >= list.size) return false;
        Lm l = list.get(idx);
        float dist = l.type == RADIO ? 90f : l.type == STADIUM ? 70f : l.type == WHEEL ? 50f : 36f;
        // von der Frontseite (+Z lokal) her anschauen
        float fx = MathUtils.sin(l.yaw), fz = MathUtils.cos(l.yaw);
        pos.set(l.x + fx * dist, l.y, l.z + fz * dist);
        yawOut[0] = MathUtils.atan2(-fx, -fz);
        return true;
    }

    // Fuer die Schatzsuche-App
    public int kofferValueFound() { int s = 0; for (int i = 0; i < KOFFER; i++) if (kgot[i] != 0 && kgot[i] != Long.MAX_VALUE) s += kval[i]; return s; }
    public boolean kofferAvail(int i) { return kgot[i] == 0 && ky[i] > -900f; }
    public int kofferTotal() { int n = 0; for (int i = 0; i < KOFFER; i++) if (kgot[i] != Long.MAX_VALUE) n++; return n; }

    public boolean debugKofferNear(int i, Vector3 pos) {
        if (i < 0 || i >= KOFFER || ky[i] < -900f) return false;
        pos.set(kx[i] + 4f, ky[i], kz[i]);
        return true;
    }

    /** Test: Position naechst dem Geldbuendel i (aktiviert es neu). */
    public boolean debugBundle(int i, Vector3 pos, boolean on) {
        if (i < 0 || i >= BUN || by[i] < -900f) return false;
        bgot[i] = 0;
        if (on) pos.set(bx[i], by[i], bz[i]); else pos.set(bx[i] + 5f, by[i], bz[i]);
        return true;
    }
}
