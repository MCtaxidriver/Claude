package ch.blockcity.vehicles;

import ch.blockcity.GameWorld;
import ch.blockcity.entity.Car;
import ch.blockcity.render.Models;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.DepthTestAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.IntAttribute;
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder;
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.math.MathUtils;

/**
 * Erzeugt Fahrzeuge aus {@link VehicleType}. IDs: compact, sedan, wagon, sports, supercar, luxury, suv, pickup,
 * van, truck, bus, taxi, police, ambulance, firetruck, motorbike.
 * {@code create} fügt das Auto bereits zu {@code world.vehicles} hinzu.
 */
public final class VehicleFactory {
    /** Auto-Leben +400 % (x5). */
    public static final float HP_MULT = 5f;
    private VehicleFactory() {}

    /** Auto mit zufälliger Lackfarbe aus dem Typ. */
    public static Car create(GameWorld w, String typeId, float x, float z, float yaw) {
        return create(w, typeId, x, z, yaw, null);
    }

    /** Auto mit bestimmter Lackfarbe (null = zufällig). Wird zu w.vehicles hinzugefügt. */
    public static Car create(GameWorld w, String typeId, float x, float z, float yaw, Color paint) {
        VehicleType t = VehicleType.get(typeId);
        if (t == null) t = VehicleType.get("sedan");
        Car c = t.id.equals(ch.blockcity.entity.Wunderwagen.TYP) ? new ch.blockcity.entity.Wunderwagen() : new Car();
        if (paint == null) paint = t.randomPaint(w.rnd);
        fuellen(c, w, t, paint);
        if (findSafeSpot(w, x, z, c.radius, spot)) { x = spot.x; z = spot.z; }
        c.pos.set(x, w.groundHeight(x, z, 0f), z);
        c.yaw = c.turmYaw = yaw;
        w.vehicles.add(c);
        return c;
    }

    /** Modell und Werte des Typs in ein leeres Auto füllen. */
    public static void fuellen(Car c, GameWorld w, VehicleType t, Color paint) {
        c.world = w;
        c.type = t;
        c.modelName = t.modelName();
        ensureModel(w, t);
        c.initModel(w, paint);
        c.displayName = t.displayName;
        c.price = t.price;
        c.maxSpeed = t.maxSpeed;
        c.accel = t.accel;
        c.brakeDecel = t.brake;
        c.grip = t.grip;
        c.turnRate = t.turnRate;
        c.mass = t.mass;
        c.maxHealth = c.health = t.health * HP_MULT;
        c.length = t.length;
        c.width = t.width;
        c.wheelRadius = t.wheelR;
        c.police = t.police;
        if (t.style == VehicleType.STYLE_BIKE) { c.riderY = 0.09f; c.riderZ = -0.25f; c.riderLegDeg = -66f; c.riderKnieDeg = 86f; c.riderArmDeg = -62f; c.riderEllDeg = -14f; c.riderBeuge = 14f; if (t.id.equals("sportbike")) { c.riderBeuge = 34f; c.riderArmDeg = -84f; c.riderKnieDeg = 100f; } if (t.id.equals("scooter")) { c.riderY = .02f; c.riderZ = -.32f; c.riderLegDeg = -80f; c.riderKnieDeg = 62f; c.riderBeuge = 2f; c.riderArmDeg = -50f; } }
        if (t.id.equals("schlitten")) { c.riderY = -0.32f; c.riderZ = -0.3f; c.riderLegDeg = -82f; c.riderKnieDeg = 6f; c.riderBeuge = -8f; c.riderArmDeg = -40f; c.rollwiderstand = 0.05f; c.hangkraft = 10.5f; }
        c.radius = MathUtils.clamp(Math.max(t.width * 0.5f + 0.15f, t.length * 0.26f), 0.8f, 2.2f);
    }

    /** Registriert das Modell des Typs in world.models (einmalig). */
    private static final com.badlogic.gdx.math.Vector3 spot = new com.badlogic.gdx.math.Vector3();
    private static final com.badlogic.gdx.math.Vector3 probe = new com.badlogic.gdx.math.Vector3();

    /**
     * Sucht in einer kleinen Spirale (bis ca. 40 m) die naechste Stelle ohne Gebaeude/Baum/Wasser fuer einen
     * Kreis mit dem Radius. Schreibt das Ergebnis in out (x,z). false, wenn nichts gefunden (out unveraendert).
     */
    public static boolean findSafeSpot(GameWorld w, float x, float z, float radius, com.badlogic.gdx.math.Vector3 out) {
        float step = 2f;
        for (int ring = 0; ring <= 20; ring++) {
            int n = ring == 0 ? 1 : ring * 8;
            for (int i = 0; i < n; i++) {
                float ox, oz;
                if (ring == 0) { ox = 0; oz = 0; }
                else {
                    float ang = i * (MathUtils.PI2 / n);
                    ox = MathUtils.cos(ang) * ring * step; oz = MathUtils.sin(ang) * ring * step;
                }
                float px = x + ox, pz = z + oz;
                if (!w.city.isWalkable(ch.blockcity.city.CityMap.cellOf(px), ch.blockcity.city.CityMap.cellOf(pz))) continue;
                probe.set(px, w.groundHeight(px, pz, 0f), pz);
                if (w.city.resolveCircle(probe, radius, null)) continue;
                out.set(px, 0, pz);
                return true;
            }
        }
        return false;
    }

    public static void ensureModel(GameWorld w, VehicleType t) {
        String name = t.modelName();
        try {
            w.models.get(name);
        } catch (IllegalArgumentException e) {
            w.models.register(name, build(w.models, t));
        }
    }

    // ---------------- Modelle ----------------

    private static Material mat(String id, float r, float g, float b) { return Models.mat(id, new Color(r, g, b, 1f)); }

    private static void box(ModelBuilder mb, String id, Material m, float cx, float cy, float cz, float w, float h, float d) {
        Models.boxNode(mb, id, m, cx, cy, cz, 0, 0, 0, w, h, d);
    }

    private static float hrKennzeichen(float L) { return -L * .36f - .262f; }
    private static Material gelbStange() { return mat("stange", .98f, .82f, .12f); }
    private static Material emissiveMat(String id, float r, float g, float b) {
        Material m = Models.mat(id, new Color(r, g, b, 1f));
        m.set(ColorAttribute.createEmissive(0, 0, 0, 1));
        return m;
    }

    /** Rundes Rad mit Felge in Lackfarbe, dreht um die Querachse. */
    private static void toeffrad(ModelBuilder mb, String id, Material reifen, Material felge, Material nabe, float r, float z, float breit) {
        com.badlogic.gdx.graphics.g3d.model.Node n = mb.node();
        n.id = id;
        n.translation.set(0, r, z);
        scheibe(mb.part(id, GL20.GL_TRIANGLES, Models.ATTR, reifen), r, breit);
        scheibe(mb.part(id + "_felge", GL20.GL_TRIANGLES, Models.ATTR, felge), r * 0.66f, breit + 0.02f);
        scheibe(mb.part(id + "_innen", GL20.GL_TRIANGLES, Models.ATTR, reifen), r * 0.5f, breit + 0.03f);
        MeshPartBuilder b = mb.part(id + "_nabe", GL20.GL_TRIANGLES, Models.ATTR, nabe);
        BoxShapeBuilder.build(b, 0, 0, 0, breit + 0.05f, r * 1.1f, r * 0.14f);
        BoxShapeBuilder.build(b, 0, 0, 0, breit + 0.05f, r * 0.14f, r * 1.1f);
    }
    private static void scheibe(MeshPartBuilder b, float r, float breit) {
        b.setVertexTransform(new com.badlogic.gdx.math.Matrix4().rotate(com.badlogic.gdx.math.Vector3.Z, 90));
        com.badlogic.gdx.graphics.g3d.utils.shapebuilders.CylinderShapeBuilder.build(b, r * 2, breit, r * 2, 12);
        b.setVertexTransform(null);
    }

    /** Rad aus Klötzen mit Felge, die sich mitdreht. Je teurer der Wagen, desto feiner die Speichen. */
    private static void rad(ModelBuilder mb, String id, int seite, float x, float z, float r, float breit, VehicleType t, int klasse) {
        ShellBuilder s = new ShellBuilder(); Material gummi = mat("tire", 0.075f, 0.075f, 0.08f), flanke = mat("tire2", 0.13f, 0.13f, 0.14f), dunkel = mat("dark", 0.1f, 0.1f, 0.11f), scheibe = mat("brems", 0.36f, 0.37f, 0.4f); boolean sport = t.id.equals("sports") || t.id.equals("supercar") || t.id.equals("keil") || t.id.equals(VehicleType.SUPER), arbeit = t.style == VehicleType.STYLE_TRUCK || t.style == VehicleType.STYLE_BUS || t.style == VehicleType.STYLE_VAN || t.style == VehicleType.STYLE_PICKUP;
        Material felge = sport ? mat("felge", 0.2f, 0.21f, 0.24f) : arbeit ? mat("felge", 0.72f, 0.73f, 0.74f) : klasse >= 1 ? mat("felge", 0.8f, 0.82f, 0.86f) : mat("felge", 0.58f, 0.6f, 0.63f), nabe = sport ? mat("nabe", 0.95f, 0.72f, 0.1f) : mat("nabe", 0.3f, 0.32f, 0.35f);
        float a = seite * breit / 2, rf = r * (klasse >= 2 ? .72f : klasse == 1 ? .66f : .6f);
        s.scheibe(gummi, -breit / 2, 0, 0, r, breit); s.scheibe(flanke, Math.min(a, a + seite * .012f), 0, 0, r * .88f, .012f);
        aussen(s, dunkel, a, .012f, .014f, seite, rf);
        if (klasse == 0 || arbeit) { aussen(s, felge, a, .024f, .018f, seite, rf * .94f); for (int k = 0; k < 4; k++) { float w = k * MathUtils.PI / 2 + MathUtils.PI / 4, q = rf * .6f; s.box(dunkel, a + seite * .044f, MathUtils.cos(w) * q, MathUtils.sin(w) * q, .008f, r * .17f, r * .17f); } } // Stahlfelge mit vier Löchern
        else {
            aussen(s, scheibe, a, .024f, .01f, seite, rf * .62f); if (sport || klasse == 3) s.box(mat("sattel", .9f, .16f, .1f), a + seite * .032f, rf * .42f, rf * .36f, .02f, rf * .34f, rf * .34f);
            float xf = a + seite * .044f, q = rf * .84f, d = r * (sport ? .16f : klasse >= 2 ? .1f : .2f); // Kreuz aus Speichen und ein eckiger Rand
            s.box(felge, xf, 0, 0, .024f, q * 2, d); s.box(felge, xf, 0, 0, .024f, d, q * 2); if (klasse >= 2) for (int k = -1; k <= 1; k += 2) for (int e = -1; e <= 1; e += 2) s.box(felge, xf, k * q * .5f, e * q * .5f, .022f, d * 1.3f, d * 1.3f);
            for (int k = -1; k <= 1; k += 2) { s.box(felge, xf, k * rf * .92f, 0, .026f, rf * .14f, rf * 1.1f); s.box(felge, xf, 0, k * rf * .92f, .026f, rf * 1.1f, rf * .14f); for (int e = -1; e <= 1; e += 2) s.box(felge, xf, k * rf * .72f, e * rf * .72f, .026f, rf * .24f, rf * .24f); }
        }
        aussen(s, nabe, a, .05f, .014f, seite, r * .17f);
        s.build(mb, id).translation.set(seite * x, r, z);
    }
    private static void aussen(ShellBuilder s, Material m, float a, float ab, float dick, int seite, float r) { float x = a + seite * ab; s.scheibe(m, Math.min(x, x + seite * dick), 0, 0, r, dick); }
    /** Radlauf: ein Bogen über dem Rad, der etwas vorsteht. */
    private static void bogen(ShellBuilder s, Material m, float x, float vor, float y, float z, float ri, float ra) {
        float d = ra - ri, xm = x + vor / 2, w = vor; s.paar(m, xm, y + ri + d / 2, z, w, d, ri * 1.1f); for (int k = -1; k <= 1; k += 2) { s.paar(m, xm, y + ri * .86f + d / 2, z + k * ri * .7f, w, d * 1.2f, ri * .34f); s.paar(m, xm, y + ri * .52f, z + k * (ri + d * .3f), w, ri * .86f, d); }
    }

    /** Kampfpanzer: Wanne, Ketten mit Rollen und ein Turm (Knoten "turm"), der sich unabhängig dreht. */
    private static Model panzer(ModelBuilder mb, VehicleType t, Material paint, Material dark, Material tire, Material light, Material tail, Material smoke, Material flame) {
        float L = t.length, W = t.width; ShellBuilder s = new ShellBuilder(); Material fleck = mat("accent", 0.22f, 0.25f, 0.14f), stahl = mat("chrome", .42f, .43f, .42f), holz = mat("holz", .5f, .36f, .2f), hell = mat("hellgruen", .42f, .46f, .28f);
        // Wanne mit schräger Front und schrägem Heck
        s.box(paint, 0, .95f, 0, W * .6f, .62f, L * .86f); s.stumpf(paint, 0, 1.24f, 0, W * .98f, .26f, L * .96f, .06f, .62f, .12f); s.stumpf(paint, 0, .72f, L * .4f, W * .6f, .54f, L * .16f, 0, .12f, 0);
        for (int x = -1; x <= 1; x += 2) {
            float kx = x * W * .4f, kb = W * .2f; // Kette als geschlossenes Band: unten gerade, vorn und hinten rund hochgezogen
            s.box(tire, kx, .09f, 0, kb, .12f, L * .66f); s.box(tire, kx, 1.08f, 0, kb, .1f, L * .78f);
            for (int e = -1; e <= 1; e += 2) { s.scheibe(tire, kx - kb / 2, .74f, e * L * .41f, .4f, kb); s.scheibe(stahl, kx + x * kb / 2 - .02f, .74f, e * L * .41f, .27f, .05f); s.scheibe(dark, kx + x * kb / 2 + .01f, .74f, e * L * .41f, .1f, .05f); for (int k = 0; k < 4; k++) s.box(tire, kx, .14f + k * .13f, e * (L * .335f + k * .105f), kb, .17f, .2f); }
            for (int k = 0; k < 24; k++) { float z = -L * .32f + k * L * .64f / 23; s.box(dark, kx, .035f, z, kb + .03f, .05f, .1f); } // Kettenglieder
            for (int k = 0; k < 6; k++) { float z = -L * .3f + k * L * .12f; s.scheibe(tire, kx - kb * .45f, .46f, z, .33f, kb * .9f); s.scheibe(paint, kx + x * kb * .45f - .02f, .46f, z, .24f, .05f); s.scheibe(stahl, kx + x * kb * .45f + .01f, .46f, z, .1f, .05f); }
            for (int k = 0; k < 6; k++) s.box(k % 3 == 1 ? fleck : paint, x * (W * .5f + .01f), 1.14f, -L * .375f + k * L * .15f, .06f, .36f, L * .143f); // Schürzen
            s.box(dark, x * W * .38f, 1.4f, L * .44f, .42f, .26f, .1f); s.box(light, x * W * .38f, 1.41f, L * .452f, .26f, .16f, .06f); s.box(tail, x * W * .4f, 1.28f, -L * .488f, .3f, .12f, .05f); s.box(stahl, x * W * .22f, 1.0f, L * .475f, .14f, .16f, .16f);
            s.box(hell, x * W * .42f, 1.56f, -L * .1f, W * .13f, .16f, 1.5f); // Staukisten
        }
        s.box(holz, W * .33f, 1.56f, L * .16f, .07f, .06f, 1.3f); s.box(stahl, W * .33f, 1.57f, L * .27f, .2f, .05f, .24f); s.box(fleck, -W * .2f, 1.505f, L * .27f, .9f, .02f, .8f); s.box(dark, W * .1f, 1.54f, L * .33f, .5f, .1f, .4f); s.box(stahl, W * .1f, 1.6f, L * .36f, .4f, .06f, .06f); // Luke des Fahrers
        for (int k = 0; k < 7; k++) s.box(dark, 0, 1.52f, -L * .28f - k * .2f, W * .52f, .06f, .1f); s.box(stahl, -W * .3f, 1.62f, -L * .4f, .22f, .2f, .9f); s.box(dark, -W * .3f, 1.62f, -L * .475f, .16f, .14f, .06f); // Motorgitter und Auspuff
        s.build(mb, "shell");
        com.badlogic.gdx.graphics.g3d.model.Node n = mb.node(); n.id = "turm"; n.translation.set(0, 1.5f, -.25f);
        // Turm: Keil vorn, Kasten hinten, langes Rohr mit Rauchabsauger und Mündungsbremse
        MeshPartBuilder b = mb.part("turmP", GL20.GL_TRIANGLES, Models.ATTR, paint);
        BoxShapeBuilder.build(b, 0, .34f, -.5f, 2.3f, .6f, 2); BoxShapeBuilder.build(b, 0, .34f, .7f, 2, .56f, .5f); BoxShapeBuilder.build(b, 0, .34f, 1.1f, 1.6f, .5f, .4f); BoxShapeBuilder.build(b, 0, .34f, 1.42f, 1, .44f, .34f); BoxShapeBuilder.build(b, 0, .36f, 3f, .2f, .2f, 3.1f); BoxShapeBuilder.build(b, 0, .36f, 2.7f, .3f, .3f, .7f); BoxShapeBuilder.build(b, .5f, .78f, -.4f, .78f, .3f, .78f); BoxShapeBuilder.build(b, -.55f, .7f, -.5f, .66f, .14f, .66f);
        b = mb.part("turmF", GL20.GL_TRIANGLES, Models.ATTR, fleck);
        BoxShapeBuilder.build(b, -.6f, .65f, -1.1f, .7f, .02f, .5f); for (int x = -1; x <= 1; x += 2) { BoxShapeBuilder.build(b, x * 1.17f, .36f, x * .3f - .3f, .06f, .44f, .9f); for (int k = 0; k < 3; k++) BoxShapeBuilder.build(b, x * 1.12f, .5f, .56f + k * .14f, .2f, .1f, .1f); }
        b = mb.part("turmD", GL20.GL_TRIANGLES, Models.ATTR, dark);
        BoxShapeBuilder.build(b, 0, .36f, 4.62f, .32f, .3f, .44f); BoxShapeBuilder.build(b, 0, .36f, 4.62f, .4f, .16f, .3f); BoxShapeBuilder.build(b, .5f, .95f, -.4f, .62f, .06f, .62f); BoxShapeBuilder.build(b, .5f, .8f, .02f, .5f, .12f, .06f); BoxShapeBuilder.build(b, -.8f, 1.3f, -1.3f, .035f, 1.5f, .035f); BoxShapeBuilder.build(b, .9f, 1.1f, -1.3f, .035f, 1.1f, .035f); BoxShapeBuilder.build(b, -.55f, .8f, -.5f, .5f, .06f, .5f);
        BoxShapeBuilder.build(b, .5f, 1.13f, .1f, .09f, .1f, 1.1f); BoxShapeBuilder.build(b, .5f, 1.08f, -.3f, .16f, .2f, .5f); BoxShapeBuilder.build(b, .72f, 1.08f, -.2f, .22f, .2f, .26f); // Maschinengewehr
        for (int k = 0; k < 3; k++) BoxShapeBuilder.build(b, 0, .14f + k * .2f, -2.05f, 2.1f, .04f, .04f); for (int k = -3; k <= 3; k++) BoxShapeBuilder.build(b, k * .34f, .34f, -2.05f, .04f, .44f, .04f); for (int x = -1; x <= 1; x += 2) BoxShapeBuilder.build(b, x * 1.03f, .34f, -1.78f, .04f, .44f, .56f);
        b = mb.part("turmH", GL20.GL_TRIANGLES, Models.ATTR, hell); BoxShapeBuilder.build(b, -.4f, .32f, -1.8f, .9f, .34f, .4f); BoxShapeBuilder.build(b, .55f, .28f, -1.8f, .7f, .26f, .4f);
        for (int i = 0; i < 3; i++) box(mb, "smoke" + i, smoke, 0, 1.6f, -L * 0.3f, 0.6f, 0.6f, 0.6f);
        for (int i = 0; i < 2; i++) box(mb, "flame" + i, flame, 0, 1.6f, 0, 0.5f, 0.5f, 0.5f);
        return mb.end();
    }

    // Höhe der Haube, damit Streifen und Hutzen dem Gefälle folgen. Gilt für den Wagen, der gerade gebaut wird.
    private static float hTop, hDrop, hVorn, hAb;
    private static final int HAUBE = 2;
    private static int absatz(float z) { return hDrop == 0 ? 0 : MathUtils.clamp((int) ((z - hAb) / (hVorn - hAb) * HAUBE), 0, HAUBE - 1); }
    private static float haube(float z) { return hTop - hDrop * absatz(z) / (HAUBE - 1); }
    /** Flaches Teil, das den Absätzen der Haube oder dem Heckdeckel folgt. */
    private static void auf(ShellBuilder s, Material m, float x, float w, float z0, float z1, float ueber, float dick) {
        if (z1 <= z0) return; if (hDrop == 0 || z1 <= hAb) { s.box(m, x, hTop + ueber + dick / 2, (z0 + z1) / 2, w, dick, z1 - z0); return; }
        for (int i = 0; i < HAUBE; i++) { float a = i == 0 ? z0 : hAb + (hVorn - hAb) * i / HAUBE, b = i == HAUBE - 1 ? z1 : hAb + (hVorn - hAb) * (i + 1) / HAUBE; a = Math.max(a, z0); b = Math.min(b, z1); if (b > a + .002f) s.box(m, x, hTop - hDrop * i / (HAUBE - 1) + ueber + dick / 2, (a + b) / 2, w, dick, b - a); }
    }

    private static Model build(Models M, VehicleType t) {
        ModelBuilder mb = M.builder();
        Material paint = mat("paint", 0.8f, 0.1f, 0.1f);
        Material glass = mat("glass", 0.12f, 0.24f, 0.34f);
        Material tire = mat("tire", 0.07f, 0.07f, 0.07f);
        Material light = emissiveMat("light", 1f, 0.95f, 0.7f);
        Material tail = emissiveMat("tail", 0.8f, 0.05f, 0.05f);
        Color ac = t.accent != null ? t.accent : new Color(0.9f, 0.9f, 0.9f, 1f);
        Material accent = Models.mat("accent", ac);
        Material cargo = Models.mat("cargo", t.id.equals("firetruck") ? new Color(t.paints[0]) : new Color(0.88f, 0.88f, 0.86f, 1f));
        Material dark = mat("dark", 0.1f, 0.1f, 0.11f);
        Material chrome = mat("chrome", 0.62f, 0.64f, 0.67f);
        Material plate = mat("plate", 0.95f, 0.95f, 0.95f);
        Material plateY = mat("plateY", 0.95f, 0.8f, 0.1f);
        Material smoke = mat("smoke", 0.13f, 0.13f, 0.13f);
        Material flame = mat("flame", 1f, 0.5f, 0.06f);
        Material barRm = mat("barRm", 1f, 0.1f, 0.08f);
        Material barBm = mat("barBm", 0.15f, 0.3f, 1f);
        Material sign = emissiveMat("sign", 1f, 0.95f, 0.6f);

        float L = t.length, W = t.width, R = t.wheelR, y0 = R, bh = t.bodyH, ch = t.cabinH;
        float top = y0 + bh;
        mb.begin();
        if (t.style == VehicleType.STYLE_PANZER) return panzer(mb, t, paint, dark, tire, light, tail, smoke, flame);
        boolean bike = t.style == VehicleType.STYLE_BIKE;
        ShellBuilder s = new ShellBuilder();
        // Raeder (eigene Nodes, drehen)
        float wf = L * 0.32f, wr = -L * 0.32f;
        if (t.style == VehicleType.STYLE_TRUCK || t.style == VehicleType.STYLE_BUS) { wf = L * 0.34f; wr = -L * 0.3f; }
        float[] achsen = t.id.equals("truck") ? new float[]{wf, wr, wr - R * 2.25f} : new float[]{wf, wr}; // der Lastwagen hat hinten zwei Achsen
        float ww = bike ? 0.16f : Math.max(0.3f, R * 0.7f), wxo = W / 2f + 0.035f - ww / 2;
        boolean gross = t.style == VehicleType.STYLE_TRUCK || t.style == VehicleType.STYLE_BUS;
        int klasse = t.police || t.siren ? 1 : t.price >= 120000 && !gross ? 3 : t.price >= 60000 && !gross ? 2 : t.price >= 25000 && !gross ? 1 : 0;
        if (bike) {
            toeffrad(mb, "wheel0", tire, paint, chrome, R, L * 0.36f, ww);
            toeffrad(mb, "wheel2", tire, paint, chrome, R, -L * 0.36f, ww);
        } else {
            for (int k = 0; k < achsen.length * 2; k++) rad(mb, "wheel" + k, k % 2 == 0 ? -1 : 1, wxo, achsen[k / 2], R, ww, t, klasse);
            for (float z : achsen) for (int sx = -1; sx <= 1; sx += 2) s.scheibe(dark, sx * (W / 2f - 0.2f) - 0.206f, R, z, R * 1.17f, 0.412f); // dunkler Radkasten
        }

        { // Fern-Raeder: ein einziger Part statt 4 (nur bei weit entfernten Autos sichtbar, siehe Car.syncInstance)
            if (!bike) { ShellBuilder f = new ShellBuilder(); for (float z : achsen) for (int sx = -1; sx <= 1; sx += 2) { f.scheibe(tire, sx * wxo - ww / 2, R, z, R, ww); f.scheibe(chrome, sx * (wxo + ww / 2) - .01f, R, z, R * .56f, .02f); } f.build(mb, "wheelsFar"); }
            else {
            mb.node().id = "wheelsFar";
            MeshPartBuilder fb = mb.part("wheelsFar", GL20.GL_TRIANGLES, Models.ATTR, tire);
            BoxShapeBuilder.build(fb, 0, R, L * 0.36f, ww, R * 2, R * 2);
            BoxShapeBuilder.build(fb, 0, R, -L * 0.36f, ww, R * 2, R * 2);
            }
        }
        float zh = 0, zt = 0;
        float mirrorZ = L * 0.1f, mirrorY = top + 0.2f, mirrorX = W / 2f + 0.1f;
        float bumpY = y0 + Math.min(bh * 0.2f, 0.25f), bumpH = gross ? .3f : Math.min(.3f, Math.max(0.2f, bh * 0.32f));
        float frontZ = L / 2f, lightY = y0 + bh * 0.55f, heckY = lightY;
        boolean sportlich = t.id.equals("sports") || t.id.equals("supercar") || t.id.equals("keil"), gelaende = t.id.equals("suv") || t.id.equals("grat") || t.style == VehicleType.STYLE_PICKUP;
        // Unterteil: Schürzen zwischen den Rädern und ein dunkler Unterboden, damit nichts über der Strasse schwebt
        float yu = Math.max(.17f, R * (gelaende ? .72f : .52f)), za = R * 1.16f;
        if (!bike && t.style != VehicleType.STYLE_TRUCK) {
            float hu = y0 - yu + .03f; s.box(dark, 0, (yu + y0) / 2, 0, W - 2 * ww - .12f, y0 - yu, L * .94f);
            s.stumpf(paint, 0, yu, (wf + wr) / 2, W - .1f, hu, wf - wr - 2 * za, -.045f, 0, 0); s.box(dark, 0, yu + .02f, (wf + wr) / 2, W - .07f, .05f, wf - wr - 2 * za - .02f);
            float lv = frontZ - wf - za - .02f, lh = wr - za + frontZ - .02f; if (lv > .05f) s.stumpf(paint, 0, yu + .03f, wf + za + lv / 2 - .05f, W - .16f, hu - .03f, lv - .1f, -.07f, -.1f, 0); if (lh > .05f) s.stumpf(paint, 0, yu + .03f, wr - za - lh / 2 + .05f, W - .16f, hu - .03f, lh - .1f, -.07f, 0, -.1f);
            if (gelaende) for (float z : new float[]{wf, wr}) bogen(s, dark, W / 2f - .02f, .07f, R, z, R * 1.15f, R * 1.36f); else if (klasse > 0 && t.style == VehicleType.STYLE_CAR) for (float z : new float[]{wf, wr}) bogen(s, paint, W / 2f - .02f, .055f, R, z, R * 1.15f, R * 1.3f);
        }
        switch (t.style) {
            case VehicleType.STYLE_PICKUP: {
                s.box(paint, 0, y0 + bh / 2f, 0, W, bh, L);
                float cl = L * 0.34f, cz = L * 0.17f;
                float pv = cz + cl / 2f + .06f, ph = cz - cl / 2f, px = W * .45f; s.stumpf(glass, 0, top, (pv + ph) / 2, px * 2, ch, pv - ph, .08f, .1f, .03f); s.stumpf(paint, 0, top + ch - .01f, (pv - .1f + ph + .03f) / 2, px * 2 - .1f, .09f, pv - ph - .06f, .05f, .06f, .03f);
                s.balken(paint, px, top, pv - .04f, px - .08f, top + ch, pv - .12f, .07f, .09f); s.balken(paint, px, top, ph + .05f, px - .08f, top + ch, ph + .08f, .07f, .14f); s.balken(dark, px, top, cz - .04f, px - .08f, top + ch, cz - .06f, .06f, .07f);
                s.box(dark, 0, top + .004f, pv + .03f, W * .9f, .014f, .03f); s.stumpf(paint, 0, top, (pv + frontZ) / 2 + .02f, W * .56f, .035f, frontZ - pv - .25f, .06f, .08f, .02f);
                for (int sx = -1; sx <= 1; sx += 2) { s.box(dark, sx * (W / 2f + .003f), y0 + bh * .5f, pv - .06f, .012f, bh * .92f, .022f); s.box(dark, sx * (W / 2f + .003f), y0 + bh * .5f, ph + .04f, .012f, bh * .92f, .022f); s.box(chrome, sx * (W / 2f + .02f), y0 + bh * .8f, ph + .26f, .035f, .04f, .18f); }
                s.box(paint, -W / 2f + 0.05f, top + 0.15f, -L * 0.18f, 0.1f, 0.3f, L * 0.6f);
                s.box(paint, W / 2f - 0.05f, top + 0.15f, -L * 0.18f, 0.1f, 0.3f, L * 0.6f);
                s.box(paint, 0, top + 0.15f, -L / 2f + 0.05f, W, 0.3f, 0.1f);
                s.box(paint, 0, top + 0.15f, cz - cl / 2f - 0.05f, W, 0.3f, 0.1f);
                s.box(dark, 0, top + 0.02f, -L * 0.18f, W - 0.2f, 0.03f, L * 0.58f); // Ladeflaeche
                s.box(dark, 0, top + ch + 0.12f, cz - cl * 0.3f, W * 0.7f, 0.06f, 0.1f); // Rollbuegel-Lichtleiste
                mirrorZ = pv - .2f; mirrorY = top + ch * 0.3f; mirrorX = W / 2f + .03f;
                s.box(dark, 0, y0 + bh * 0.52f, frontZ + 0.01f, W * 0.52f, bh * 0.36f, 0.05f); for (int k = -3; k <= 3; k++) s.box(chrome, k * W * .068f, y0 + bh * .52f, frontZ + .04f, .035f, bh * .3f, .02f);
                if (t.id.equals("kurier")) {
                    s.box(cargo,0,top+.42f,-L*.235f,W*.84f,.84f,L*.44f);
                    s.box(dark,0,top+.86f,-L*.235f,W*.88f,.08f,L*.47f);
                    s.paar(accent,W*.3f,top+.43f,-L*.235f,.08f,.9f,L*.45f);
                }
                break;
            }
            case VehicleType.STYLE_VAN: {
                s.box(paint, 0, y0 + bh / 2f, 0, W, bh, L);
                s.box(paint, 0, top + ch * 0.5f, -L * 0.16f, W * 0.98f, ch, L * 0.68f);
                float vz = L * .37f, vh = ch * .98f; s.box(paint, 0, top + vh / 2, (L * .17f + vz) / 2, W * .96f, vh, vz - L * .17f); // Führerhaus: ein Klotz mit grosser Scheibe
                s.box(glass, 0, top + vh * .43f, vz + .005f, W * .84f, vh * .66f, .03f); s.paar(glass, W * .475f, top + vh * .43f, (L * .19f + vz - .14f) / 2, .03f, vh * .66f, vz - .14f - L * .19f);
                for (int sx = -1; sx <= 1; sx += 2) { s.box(chrome, sx * (W / 2f + .015f), y0 + bh * .82f, L * .15f, .035f, .04f, .18f); s.box(dark, sx * (W / 2f + .004f), y0 + bh * .5f, L * .36f, .014f, bh * .9f, .025f); s.box(dark, sx * (W / 2f + .004f), y0 + bh * .5f, L * .1f, .014f, bh * .9f, .025f); s.box(dark, sx * (W / 2f + .012f), y0 + bh * .34f, -L * .02f, .03f, .1f, L * .3f); }
                s.box(dark, 0, y0 + bh * .97f, L * .45f, W * .8f, .02f, .03f); s.stumpf(paint, 0, top, L * .445f, W * .96f, .09f, L * .1f, .04f, .3f, 0);
                if (t.stripe) s.box(accent, 0, top + ch * 0.35f, -L * 0.16f, W * 0.98f + 0.03f, 0.22f, L * 0.68f);
                // Tuerfugen und Hecktueren
                for (int sx = -1; sx <= 1; sx += 2) {
                    s.box(dark, sx * (W * 0.49f + 0.005f), top + ch * 0.5f, L * 0.1f, 0.02f, ch, 0.03f);
                    s.box(dark, sx * (W * 0.49f + 0.005f), top + ch * 0.5f, -L * 0.3f, 0.02f, ch, 0.03f);
                }
                s.box(dark, 0, top + ch * 0.5f, -L / 2f - 0.005f, 0.03f, ch, 0.02f);
                s.box(dark, 0, y0 + bh * 0.4f, frontZ + 0.01f, W * 0.5f, bh * 0.3f, 0.05f);
                if (t.id.equals("ferien")) {
                    s.box(cargo,0,top+ch+.15f,-L*.08f,W,.32f,L*.84f);
                    s.box(dark,0,top+ch+.36f,-L*.22f,W*.68f,.12f,L*.29f);
                    s.paar(glass,W*.49f,top+ch*.72f,-L*.13f,.06f,.46f,L*.24f);
                    s.paar(accent,W*.49f,top+ch+.06f,-L*.16f,.16f,.19f,L*.66f);
                }
                Material zier = mat("zier", .3f, .3f, .32f);
                for (int sx = -1; sx <= 1; sx += 2) { // Schiene der Schiebetür, Griffe, Falz im Blech, Scharniere der Hecktüren
                    s.box(zier, sx * (W * .49f + .012f), top + ch * .06f, -L * .3f, .03f, .035f, L * .34f); s.box(chrome, sx * (W * .49f + .03f), top + ch * .1f, L * .06f, .035f, .16f, .05f); if (!t.id.equals("ferien") && !t.id.equals("ambulance")) for (int k = 0; k < 3; k++) s.box(zier, sx * (W * .49f + .004f), top + ch * .55f, -L * .02f - k * L * .17f, .012f, ch * .6f, .02f);
                    for (int k = 0; k < 2; k++) s.box(chrome, sx * W * .47f, top + ch * (.2f + k * .55f), -L / 2f - .015f, .08f, .07f, .03f); s.box(chrome, sx * .1f, top + ch * .1f, -L / 2f - .03f, .04f, .26f, .04f); s.box(glass, sx * W * .23f, top + ch * .7f, -L / 2f - .006f, W * .3f, ch * .34f, .02f); s.box(zier, sx * W * .36f, top + ch + .02f, -L * .16f, .05f, .05f, L * .6f);
                }
                s.box(zier, 0, y0 + bh * .14f, -L / 2f - .07f, W * .9f, .07f, .16f);
                if (t.id.equals("van")) { for (int k = 0; k < 4; k++) s.box(zier, 0, top + ch + .06f, -L * .4f + k * L * .16f, W * .74f, .04f, .06f); s.box(chrome, W * .18f, top + ch + .12f, -L * .16f, .05f, .06f, L * .58f); s.box(chrome, W * .32f, top + ch + .12f, -L * .16f, .05f, .06f, L * .58f); for (int k = 0; k < 9; k++) s.box(chrome, W * .25f, top + ch + .12f, -L * .43f + k * L * .068f, W * .14f, .04f, .04f); } // Leiter auf dem Dach
                if (t.id.equals("ambulance")) { // Koffer mit Schachbrett, Blaulichtbalken, Kreuze
                    Material gelb = mat("ngelb", .92f, .95f, .2f), weiss = mat("weiss", .95f, .95f, .94f); s.stumpf(weiss, 0, top + ch - .02f, -L * .17f, W * 1.02f, .2f, L * .68f, .08f, .1f, .06f);
                    for (int sx = -1; sx <= 1; sx += 2) { for (int k = 0; k < 14; k++) for (int q = 0; q < 2; q++) s.box((k + q) % 2 == 0 ? gelb : accent, sx * (W / 2f + .006f), y0 + bh * .56f + q * .17f, -L * .47f + k * L * .066f, .014f, .17f, L * .066f); s.box(glass, sx * (W * .49f + .01f), top + ch * .72f, -L * .02f, .02f, ch * .3f, L * .13f); s.box(barBm, sx * W * .4f, top + ch + .22f, -L * .47f, .22f, .12f, .14f); s.box(light, sx * (W * .5f + .02f), top + ch + .05f, -L * .3f, .05f, .1f, .3f); s.box(dark, sx * W * .3f, bumpY + bumpH * .8f, frontZ + .08f, .16f, .12f, .05f); }
                    for (int k = -2; k <= 2; k++) for (int q = 0; q < 2; q++) s.box((k + q & 1) == 0 ? gelb : accent, k * W * .18f, y0 + bh * .62f + q * .17f, -L / 2f - .012f, W * .18f, .17f, .014f); s.box(accent, 0, top + .1f, L * .455f, W * .7f, .02f, .12f);
                    for (int sx = -1; sx <= 1; sx += 2) {
                        s.box(accent, sx * (W * 0.49f + 0.012f), top + ch * 0.55f, -L * 0.2f, 0.02f, 0.5f, 0.14f);
                        s.box(accent, sx * (W * 0.49f + 0.012f), top + ch * 0.55f, -L * 0.2f, 0.02f, 0.14f, 0.5f);
                    }
                    s.box(accent, 0, top + ch * 0.55f, -L / 2f - 0.012f, 0.5f, 0.14f, 0.02f);
                    s.box(accent, 0, top + ch * 0.55f, -L / 2f - 0.012f, 0.14f, 0.5f, 0.02f);
                }
                mirrorZ = L * 0.34f; mirrorY = top + ch * 0.3f; mirrorX = W / 2f + 0.12f; for (int k = 0; k < 3; k++) s.box(chrome, 0, y0 + bh * (.3f + k * .1f), frontZ + .04f, W * .44f, .025f, .02f);
                break;
            }
            case VehicleType.STYLE_TRUCK: {
                boolean feuer = t.siren; Material orange = mat("orange", 1f, .55f, .1f), schein = mat("schein", .3f, .47f, .6f), silber = mat("silber", .74f, .76f, .79f), gelb = mat("gelb", .98f, .84f, .1f);
                // Fahrerhaus: Unterteil mit Radhaus, grosse Scheibe, Dach mit Windabweiser
                float cl = L * (feuer ? .36f : .25f), cz = L / 2 - cl / 2, ch0 = L / 2 - cl, u = y0 + .16f, gurt = y0 + 1.02f, dach = y0 + (feuer ? 2.0f : 2.12f), gh = dach - gurt;
                s.box(dark, 0, y0 + .02f, -.1f, W * .42f, .26f, L * .96f); // Rahmen
                s.box(paint, 0, (u + gurt) / 2 + .1f, cz, W, gurt - u - .2f, cl); s.box(paint, 0, u + .12f, L / 2 - .3f, W, .26f, .58f); s.box(paint, 0, u + .12f, wf - R * 1.24f - (wf - R * 1.24f - ch0) / 2, W, .26f, Math.max(.05f, wf - R * 1.24f - ch0));
                s.box(paint, 0, gurt + gh / 2, cz - .06f, W - .06f, gh, cl - .12f); s.stumpf(paint, 0, dach, cz - .08f, W - .1f, .1f, cl - .16f, .05f, .08f, .04f);
                s.box(dark, 0, gurt + gh * .47f, L / 2 - .115f, W * .9f, gh * .78f, .03f); s.box(glass, 0, gurt + gh * .47f, L / 2 - .095f, W * .86f, gh * .7f, .03f); // Frontscheibe
                s.box(schein, -W * .2f, gurt + gh * .56f, L / 2 - .078f, .1f, gh * .46f, .006f); s.box(schein, -W * .13f, gurt + gh * .5f, L / 2 - .078f, .05f, gh * .46f, .006f);
                s.box(dark, -W * .16f, gurt + gh * .16f, L / 2 - .072f, W * .34f, .03f, .02f); s.box(dark, W * .2f, gurt + gh * .16f, L / 2 - .072f, W * .34f, .03f, .02f); // Wischer
                s.box(paint, 0, dach - .06f, L / 2 + .06f, W * .94f, .1f, .26f); s.box(dark, 0, dach - .12f, L / 2 + .07f, W * .9f, .03f, .22f); // Sonnenblende
                int tueren = feuer ? 2 : 1; float tl = feuer ? cl * .44f : cl * .62f;
                for (int k = 0; k < tueren; k++) { float tz = L / 2 - .16f - tl / 2 - k * (tl + .08f); s.paar(dark, W / 2 - .028f, gurt + gh * .45f, tz, .02f, gh * .74f, tl - .02f); s.paar(glass, W / 2 - .02f, gurt + gh * .45f, tz, .02f, gh * .64f, tl - .14f); s.paar(schein, W / 2 - .008f, gurt + gh * .5f, tz + tl * .12f, .006f, gh * .4f, .08f);
                    s.paar(dark, W / 2 + .003f, (u + gurt) / 2 + .1f, tz - tl / 2, .012f, gurt - u - .2f, .024f); s.paar(chrome, W / 2 + .02f, gurt - .16f, tz - tl / 2 + .2f, .04f, .05f, .24f); }
                s.paar(dark, W / 2 + .003f, (u + gurt) / 2 + .1f, L / 2 - .14f, .012f, gurt - u - .2f, .024f);
                for (int k = 0; k < 2; k++) s.paar(dark, W / 2 - .1f, y0 - .18f + k * .24f, L / 2 - .34f, .28f, .05f, .5f); // Trittstufen
                // Front: Grill, Scheinwerfer in der Stossstange, Firmenzeichen
                s.box(dark, 0, y0 + .7f, L / 2 + .012f, W * .72f, .5f, .04f); for (int k = 0; k < 4; k++) s.box(feuer ? chrome : silber, 0, y0 + .53f + k * .115f, L / 2 + .04f, W * .68f, .045f, .03f); s.box(chrome, 0, gurt + .02f, L / 2 + .02f, .3f, .12f, .03f);
                s.box(feuer ? plate : dark, 0, y0 + .12f, L / 2 + .06f, W + .04f, .44f, .22f); s.box(dark, 0, y0 - .1f, L / 2 + .02f, W * .9f, .1f, .16f); s.paar(chrome, W * .16f, y0 + .02f, L / 2 + .178f, .1f, .1f, .02f);
                s.paar(dark, W * .37f, y0 + .16f, L / 2 + .17f, W * .2f, .25f, .02f); s.paar(light, W * .37f, y0 + .2f, L / 2 + .185f, W * .16f, .13f, .02f); s.paar(orange, W * .37f, y0 + .085f, L / 2 + .185f, W * .16f, .05f, .02f);
                for (int sx = -1; sx <= 1; sx += 2) { s.box(dark, sx * (W / 2 + .1f), gurt + gh * .86f, L / 2 - .08f, .24f, .05f, .05f); s.box(dark, sx * (W / 2 + .2f), gurt + gh * .5f, L / 2 - .1f, .1f, .56f, .17f); s.box(chrome, sx * (W / 2 + .2f), gurt + gh * .5f, L / 2 - .19f, .07f, .5f, .012f); }
                bogen(s, dark, W / 2f - .02f, .06f, R, wf, R * 1.17f, R * 1.36f);
                if (!feuer) { // Koffer mit Rahmen, Windabweiser, Tank, Unterfahrschutz
                    float kv = ch0 - .14f, kh = -L / 2 + .06f, kl = kv - kh, kz = (kv + kh) / 2, ku = y0 + .34f, ko = dach + .62f, km = (ku + ko) / 2, kd = ko - ku;
                    s.box(paint, 0, km, kz, W - .04f, kd, kl); // der Koffer trägt die Farbe des Wagens, darum erkennt man die eigene Firma
                    s.box(silber, 0, ku, kz, W + .02f, .1f, kl + .02f); s.box(silber, 0, ko, kz, W, .06f, kl + .02f);
                    for (float z : new float[]{kv - .03f, kh + .03f}) { s.paar(silber, W / 2 - .01f, km, z, .07f, kd, .07f); s.box(silber, 0, ko - .04f, z, W, .07f, .07f); }
                    s.paar(plate, W / 2 - .012f, km + kd * .1f, kz, .012f, kd * .34f, kl * .86f); s.paar(paint, W / 2 - .008f, km + kd * .1f, kz, .012f, kd * .16f, kl * .86f);
                    for (int k = 1; k < 6; k++) s.paar(dark, W / 2 - .016f, km, kh + kl * k / 6, .01f, kd * .96f, .014f);
                    s.stumpf(paint, 0, dach + .1f, L / 2 - .08f - cl * .42f, W * .86f, .5f, cl * .8f, .1f, .62f, 0); s.paar(paint, W * .45f, gurt + gh * .5f, ch0 - .02f, .06f, gh, .24f); for (int k = -2; k <= 2; k++) s.box(orange, k * W * .17f, dach + .13f, L / 2 - .3f, .14f, .07f, .1f);
                    s.box(dark, 0, km, kh - .012f, .03f, kd, .02f); for (int sx = -1; sx <= 1; sx += 2) { s.box(chrome, sx * W * .13f, km, kh - .03f, .035f, kd * .94f, .03f); s.box(chrome, sx * W * .35f, km, kh - .03f, .035f, kd * .94f, .03f); s.box(dark, sx * W * .13f, ku + .5f, kh - .045f, .22f, .05f, .03f); for (int k = 0; k < 4; k++) s.box(silber, sx * (W / 2 - .05f), ku + .25f + k * kd * .26f, kh - .025f, .1f, .09f, .03f); }
                    s.box(silber, .62f, y0 + .02f, .9f, .62f, .5f, 1.3f); s.box(dark, .62f, y0 + .02f, 1.2f, .63f, .52f, .05f); s.box(dark, .62f, y0 + .02f, .6f, .63f, .52f, .05f); s.box(dark, -.7f, y0 + .02f, .8f, .5f, .44f, .7f); s.box(silber, -.72f, y0 + .02f, 1.4f, .44f, .4f, .4f);
                    s.paar(silber, W / 2 - .04f, y0 + .02f, (wf + wr) / 2 - .3f, .03f, .1f, 2.6f); s.paar(silber, W / 2 - .04f, y0 - .16f, (wf + wr) / 2 - .3f, .03f, .1f, 2.6f);
                    s.paar(orange, W / 2 + .004f, ku, kz + kl * .25f, .014f, .06f, .12f); s.paar(orange, W / 2 + .004f, ku, kz - kl * .1f, .014f, .06f, .12f);
                    bumpY = y0 - .1f; heckY = y0 + .1f;
                } else { // Tanklöschfahrzeug: Rollläden, Leiter auf dem Dach, Schlauch und Pumpe am Heck
                    float kv = ch0 - .05f, kh = -L / 2 + .04f, kl = kv - kh, kz = (kv + kh) / 2, ku = y0 + .2f, ko = dach + .12f, km = (ku + ko) / 2, kd = ko - ku;
                    s.box(paint, 0, km, kz, W, kd, kl); s.box(silber, 0, ko + .01f, kz, W * .96f, .04f, kl * .98f); s.paar(silber, W / 2 - .04f, ko + .09f, kz, .05f, .14f, kl);
                    for (int k = 0; k < 3; k++) { float rz = kv - kl * (k + .5f) / 3 + (k == 2 ? .06f : 0), rl = kl / 3 - .14f, ru = k == 2 ? y0 + 1.16f : ku + .1f, rh = ko - .16f - ru; if (k == 1) { ru = y0 + 1.16f; rh = ko - .16f - ru; }
                        s.paar(dark, W / 2 + .002f, ru + rh / 2, rz, .012f, rh + .05f, rl + .05f); s.paar(silber, W / 2 + .01f, ru + rh / 2, rz, .014f, rh, rl); for (int q = 1; q < 7; q++) s.paar(chrome, W / 2 + .018f, ru + rh * q / 7, rz, .006f, .02f, rl); s.paar(dark, W / 2 + .024f, ru + .06f, rz, .012f, .04f, .3f); }
                    s.paar(gelb, W / 2 + .004f, y0 + 1.03f, 0, .012f, .1f, L * .96f); s.paar(plate, W / 2 + .004f, y0 + .93f, 0, .012f, .06f, L * .96f);
                    for (int sx = -1; sx <= 1; sx += 2) s.box(chrome, sx * .34f, ko + .3f, kz + .3f, .07f, .09f, kl + .9f); for (int k = 0; k < 11; k++) s.box(chrome, 0, ko + .3f, kz + .3f - (kl + .8f) / 2 + k * (kl + .8f) / 10, .64f, .05f, .05f); s.box(dark, 0, ko + .16f, kz + kl * .35f, .8f, .18f, .12f); s.box(dark, 0, ko + .16f, kz - kl * .35f, .8f, .18f, .12f); // Leiter
                    s.box(silber, 0, km - .05f, kh - .012f, W * .62f, kd * .72f, .02f); s.box(dark, 0, km - .3f, kh - .03f, W * .5f, .5f, .03f); for (int k = -1; k <= 1; k++) { s.box(chrome, k * .34f, km - .34f, kh - .07f, .15f, .15f, .08f); s.box(mat("rotR", .8f, .1f, .08f), k * .34f, km - .12f, kh - .05f, .1f, .05f, .04f); }
                    for (int k = 0; k < 6; k++) s.box(k % 2 == 0 ? gelb : mat("rotR", .8f, .1f, .08f), (k - 2.5f) * W / 6, y0 + .42f, kh - .016f, W / 6, .12f, .02f); s.box(chrome, W * .4f, km, kh - .06f, .05f, kd * .9f, .05f); // Haltestange
                    s.box(plate, 0, y0 + .5f, L / 2 + .032f, W * .5f, .14f, .035f); s.paar(gelb, W * .4f, gurt - .1f, L / 2 + .012f, .3f, .1f, .02f);
                    bumpY = y0; heckY = y0 + .2f;
                }
                if (feuer) bogen(s, dark, W / 2f - .03f, .06f, R, wr, R * 1.17f, R * 1.3f); else s.paar(dark, W * .39f, R * 2 + .06f, wr - R * 1.12f, .42f, .04f, R * 4.4f);
                s.paar(dark, W * .37f, y0 - .12f, achsen[achsen.length - 1] - R * 1.3f, .4f, .5f, .03f); // Schmutzfänger
                mirrorY = -10f; frontZ = L / 2f + .02f; lightY = -10f;
                break;
            }
            case VehicleType.STYLE_BUS: {
                Material schein = mat("schein", .3f, .47f, .6f), silber = mat("silber", .74f, .76f, .79f), orange = mat("orange", 1f, .55f, .1f); float gu = y0 + bh * .4f, go = y0 + bh * .84f, gm = (gu + go) / 2, gd = go - gu, H = y0 + bh;
                s.box(paint, 0, y0 + bh * .2f, 0, W, bh * .4f, L); s.box(paint, 0, H - bh * .08f, 0, W, bh * .16f, L); s.box(paint, 0, gm, -.1f, W - .1f, gd, L - .24f);
                for (int sx = -1; sx <= 1; sx += 2) for (int k = 0; k <= 7; k++) s.box(k == 0 || k == 7 ? paint : dark, sx * (W / 2 - .04f), gm, -L / 2 + .1f + (L - .2f) * k / 7, .08f, gd, k == 0 || k == 7 ? .2f : .09f); // Säulen
                s.paar(glass, W / 2 - .045f, gm, 0, .04f, gd - .02f, L - .3f); for (int k = 0; k < 7; k++) { float z = -L / 2 + .1f + (L - .2f) * (k + .5f) / 7; s.paar(schein, W / 2 - .022f, gm + .1f, z + .3f, .006f, gd * .6f, .1f); s.paar(schein, W / 2 - .022f, gm, z + .12f, .006f, gd * .6f, .05f); s.paar(dark, W / 2 - .022f, go - gd * .24f, z, .008f, .03f, (L - .2f) / 7 - .1f); } // Klappfenster
                s.paar(accent, W / 2 + .004f, y0 + bh * .3f, 0, .016f, .16f, L - .04f); s.box(accent, 0, y0 + bh * .3f, L / 2 + .004f, W, .16f, .016f); s.box(accent, 0, y0 + bh * .3f, -L / 2 - .004f, W, .16f, .016f); s.box(dark, 0, y0 + .03f, 0, W + .01f, .07f, L + .01f);
                s.stumpf(paint, 0, H, 0, W, .13f, L, .16f, .2f, .2f); s.stumpf(silber, 0, H + .1f, -L * .16f, W * .62f, .26f, L * .26f, .08f, .16f, .16f); s.stumpf(silber, 0, H + .1f, L * .24f, W * .5f, .18f, L * .14f, .08f, .16f, .16f); for (int k = -2; k <= 2; k++) s.box(dark, 0, H + .37f, -L * .16f + k * .36f, W * .4f, .015f, .1f); // Klimaanlage und Batterien
                // Front: grosse Scheibe, Anzeige, Lichter
                s.box(dark, 0, y0 + bh * .6f, L / 2 + .004f, W * .95f, bh * .5f, .03f); s.box(glass, 0, y0 + bh * .58f, L / 2 + .02f, W * .9f, bh * .42f, .03f); s.box(schein, -W * .2f, y0 + bh * .62f, L / 2 + .037f, .12f, bh * .3f, .006f); s.box(schein, -W * .11f, y0 + bh * .58f, L / 2 + .037f, .06f, bh * .3f, .006f); s.paar(dark, W * .2f, y0 + bh * .39f, L / 2 + .045f, W * .34f, .03f, .02f);
                s.box(dark, 0, y0 + bh * .905f, L / 2 + .01f, W * .8f, .32f, .04f); s.box(sign, 0, y0 + bh * .905f, L / 2 + .035f, W * .7f, .22f, .02f); s.box(sign, -W / 2 + .02f, go - .1f, L * .18f, .08f, .16f, .9f); s.box(sign, W * .3f, y0 + bh * .905f, -L / 2 - .02f, .4f, .2f, .02f);
                lightY = y0 + bh * .17f; heckY = y0 + bh * .3f; s.box(dark, 0, lightY, frontZ + .004f, W * .96f, .26f, .03f); s.box(chrome, 0, y0 + bh * .335f, frontZ + .015f, W * .3f, .06f, .03f);
                // Türen mit zwei Flügeln, Fenstern und Griffstangen
                for (float z : new float[]{L * .4f, -L * .02f}) { s.box(dark, -W / 2 - .012f, y0 + bh * .44f, z, .04f, bh * .82f, 1.3f); for (int k = -1; k <= 1; k += 2) { s.box(glass, -W / 2 - .03f, y0 + bh * .47f, z + k * .31f, .02f, bh * .68f, .5f); s.box(schein, -W / 2 - .042f, y0 + bh * .56f, z + k * .31f + .08f, .006f, bh * .4f, .08f); s.box(gelbStange(), -W / 2 - .05f, y0 + bh * .42f, z + k * .06f, .03f, bh * .4f, .03f); } }
                // Heck: Motorklappe, Fenster
                s.box(dark, 0, y0 + bh * .64f, -L / 2 - .004f, W * .82f, bh * .3f, .02f); s.box(glass, 0, y0 + bh * .64f, -L / 2 - .014f, W * .76f, bh * .25f, .02f); for (int k = 0; k < 5; k++) s.box(dark, 0, y0 + bh * .1f + k * .07f, -L / 2 - .01f, W * .5f, .035f, .02f);
                for (float z : new float[]{wf, wr}) bogen(s, dark, W / 2f - .02f, .05f, R, z, R * 1.16f, R * 1.32f);
                for (int sx = -1; sx <= 1; sx += 2) { s.box(dark, sx * (W / 2 + .12f), y0 + bh * .93f, L / 2 + .06f, .3f, .05f, .05f); s.box(dark, sx * (W / 2 + .22f), y0 + bh * .76f, L / 2 + .08f, .1f, .5f, .18f); s.box(chrome, sx * (W / 2 + .22f), y0 + bh * .76f, L / 2 - .015f, .07f, .44f, .012f); s.box(orange, sx * (W / 2 + .006f), y0 + bh * .2f, 0, .014f, .08f, .16f); }
                mirrorY = -10f;
                break;
            }
            case VehicleType.STYLE_BIKE: {
                if (t.id.equals("schlitten")) {
                    for (int k = -1; k <= 1; k++) s.box(paint, k * 0.17f, 0.4f, -0.05f, 0.13f, 0.05f, 1.25f); // Latten
                    for (int sx = -1; sx <= 1; sx += 2) {
                        s.box(paint, sx * 0.25f, 0.05f, 0, 0.07f, 0.08f, 1.5f);  // Kufen
                        s.box(chrome, sx * 0.25f, 0.01f, 0, 0.05f, 0.03f, 1.5f);
                        s.box(paint, sx * 0.25f, 0.2f, 0.78f, 0.07f, 0.32f, 0.08f);
                        for (int k = -1; k <= 1; k++) s.box(paint, sx * 0.25f, 0.22f, k * 0.45f, 0.06f, 0.32f, 0.07f);
                    }
                    s.box(paint, 0, 0.36f, 0.78f, 0.56f, 0.06f, 0.07f);
                    break;
                }
                Material leder = mat("leder", .16f, .1f, .07f), motor = mat("motor", .3f, .31f, .34f); float vr = L * .36f, hr = -L * .36f;
                if (t.id.equals("scooter")) { // Roller: Beinschild, Trittbrett, bauchiges Heck, Bank für zwei
                    s.box(paint, 0, R * 2 + .02f, vr, .2f, .07f, .46f); s.box(paint, 0, R * 1.5f, vr + .2f, .2f, .2f, .07f); s.paar(paint, .085f, R * 1.7f, vr, .035f, .22f, .34f); s.box(chrome, 0, R * 2 + .065f, vr + .06f, .05f, .02f, .3f);
                    s.box(paint, 0, y0 + .16f, L * .22f, .42f, .3f, .1f); s.box(paint, 0, y0 + .46f, L * .235f, .4f, .32f, .09f); s.box(paint, 0, y0 + .68f, L * .25f, .32f, .14f, .1f); s.box(accent, 0, y0 + .42f, L * .235f + .055f, .07f, .4f, .02f); s.paar(chrome, .205f, y0 + .4f, L * .235f, .02f, .5f, .11f);
                    s.box(paint, 0, y0 + .02f, .04f, .36f, .08f, .62f); s.box(dark, 0, y0 + .065f, .04f, .3f, .02f, .54f); s.paar(chrome, .185f, y0 + .03f, .04f, .015f, .05f, .6f);
                    s.box(paint, 0, y0 + .2f, -L * .27f, .26f, .4f, .66f); s.paar(paint, .16f, y0 + .16f, -L * .3f, .12f, .26f, .52f); s.paar(paint, .19f, y0 + .16f, -L * .3f, .1f, .16f, .36f); s.paar(chrome, .245f, y0 + .16f, -L * .3f, .012f, .03f, .34f); s.box(paint, 0, y0 + .3f, -L * .47f, .2f, .2f, .12f);
                    s.box(leder, 0, y0 + .45f, -L * .22f, .28f, .11f, .7f); s.box(leder, 0, y0 + .51f, -L * .34f, .27f, .05f, .3f); s.box(plate, 0, y0 + .41f, -L * .22f, .29f, .02f, .7f); s.box(chrome, 0, y0 + .56f, -L * .5f, .24f, .03f, .03f); s.paar(chrome, .11f, y0 + .5f, -L * .49f, .025f, .12f, .03f);
                    s.box(paint, 0, y0 + .82f, L * .27f, .2f, .15f, .2f); s.box(dark, 0, y0 + .84f, L * .22f, .62f, .045f, .045f); s.paar(leder, .27f, y0 + .84f, L * .22f, .12f, .06f, .06f); s.paar(chrome, .2f, y0 + .98f, L * .22f, .02f, .24f, .02f); s.paar(chrome, .26f, y0 + 1.1f, L * .22f, .13f, .1f, .03f); s.box(glass, 0, y0 + 1.02f, L * .3f, .32f, .3f, .025f);
                    s.box(chrome, 0, y0 + .82f, L * .27f + .105f, .17f, .15f, .015f); s.box(chrome, .15f, R * .7f, -L * .3f, .08f, .08f, .5f); s.box(dark, .15f, R * .7f, -L * .3f - .255f, .05f, .05f, .01f);
                    break;
                }
                boolean sport = t.id.equals("sportbike"); float ly = y0 + (sport ? .62f : .74f), lz = L * .24f;
                for (int k = 0; k < 4; k++) s.paar(k < 2 ? chrome : dark, .1f, R + .04f + k * (ly - R) / 4 + (ly - R) / 8, vr - (vr - lz) * (k + .5f) / 4, .045f, (ly - R) / 4 + .03f, .06f); // schräge Gabel
                s.box(paint, 0, R * 2 + .035f, vr - .02f, .17f, .035f, .44f); s.box(paint, 0, R * 1.75f, vr - .24f, .17f, .16f, .035f); s.paar(chrome, .095f, R, vr, .03f, .09f, .09f); s.paar(motor, .092f, R, vr, .01f, R * .8f, R * .8f); // Schutzblech und Bremsscheiben
                // Motor mit Kühlrippen, Rahmen, Schwinge
                s.box(motor, 0, y0 + .02f, .02f, .3f, .28f, .44f); for (int k = 0; k < 4; k++) s.box(chrome, 0, y0 + .19f + k * .045f, .1f, .27f, .02f, .24f); s.box(motor, 0, y0 + .27f, .1f, .2f, .22f, .2f); s.paar(chrome, .155f, y0 + .02f, .0f, .02f, .17f, .17f); s.paar(motor, .17f, y0 + .02f, .0f, .015f, .09f, .09f);
                s.paar(sport ? chrome : dark, .1f, y0 + .4f, .04f, .04f, .05f, .74f); s.paar(dark, .1f, y0 + .3f, -.22f, .04f, .24f, .05f); s.paar(motor, .11f, R + .02f, hr * .56f, .045f, .07f, Math.abs(hr) * .86f); s.box(dark, .115f, R + .01f, hr * .6f, .015f, .1f, Math.abs(hr) * .7f); s.paar(chrome, .14f, y0 + .24f, -.36f, .035f, .34f, .04f); // Kette, Federbein
                // Tank, Sitzbank, Höcker
                s.box(paint, 0, y0 + .52f, .2f, .27f, .17f, .5f); s.box(paint, 0, y0 + .6f, .24f, .22f, .1f, .36f); s.paar(paint, .14f, y0 + .5f, .24f, .04f, .12f, .3f); s.box(chrome, 0, y0 + .66f, .26f, .07f, .02f, .07f); s.box(accent, 0, y0 + .655f, .36f, .09f, .012f, .1f); s.paar(accent, .162f, y0 + .5f, .24f, .006f, .04f, .26f);
                s.box(leder, 0, y0 + .47f, -.2f, .25f, .1f, .42f); s.box(leder, 0, y0 + (sport ? .56f : .51f), -.46f, .22f, .1f, .26f); s.box(paint, 0, y0 + .4f, -.36f, .2f, .08f, .56f); s.stumpf(paint, 0, y0 + (sport ? .48f : .4f), -.66f, .2f, .13f, .26f, .03f, 0, .02f); s.paar(paint, .125f, y0 + .3f, -.2f, .03f, .16f, .3f);
                s.box(dark, 0, y0 + .28f, hr - .06f, .16f, .03f, .3f); s.box(dark, 0, y0 + .2f, hr - .24f, .15f, .16f, .03f);
                // Auspuff
                s.box(chrome, .1f, y0 - .02f, .3f, .05f, .3f, .05f); s.box(chrome, .15f, y0 - .15f, .06f, .05f, .05f, .5f); s.box(chrome, .18f, y0 - (sport ? .02f : .12f), -.44f, .1f, .11f, .5f); s.box(dark, .18f, y0 - (sport ? .02f : .12f), -.696f, .06f, .07f, .012f); if (!sport) { s.box(chrome, -.15f, y0 - .15f, .06f, .05f, .05f, .5f); s.box(chrome, -.18f, y0 - .12f, -.44f, .1f, .11f, .5f); }
                // Lenker, Spiegel, Instrumente
                s.box(dark, 0, ly + .02f, lz - .03f, sport ? .5f : .68f, .04f, .04f); s.paar(leder, sport ? .23f : .31f, ly + .02f, lz - .05f, .12f, .055f, .055f); s.paar(chrome, sport ? .2f : .28f, ly + .035f, lz + .02f, .12f, .015f, .02f); s.box(motor, 0, ly + .07f, lz + .02f, .2f, .07f, .08f); s.paar(dark, .2f, ly + .1f, lz, .02f, .14f, .02f); s.paar(dark, .25f, ly + .18f, lz, .13f, .075f, .03f); s.paar(chrome, .25f, ly + .18f, lz - .017f, .11f, .06f, .006f);
                s.paar(chrome, .22f, y0 - .13f, .02f, .16f, .03f, .05f);
                if (sport) { // Vollverschalung mit Kuppel
                    s.stumpf(paint, 0, y0 + .4f, L * .3f, .3f, .28f, .34f, .03f, .1f, .02f); s.box(paint, 0, y0 + .3f, L * .3f, .34f, .16f, .26f); s.paar(paint, .165f, y0 + .24f, .3f, .035f, .32f, .42f); s.paar(paint, .16f, y0 + .02f, .2f, .035f, .24f, .56f); s.box(paint, 0, y0 - .12f, .14f, .3f, .08f, .5f); s.paar(accent, .185f, y0 + .2f, .24f, .008f, .08f, .5f); s.paar(accent, .182f, y0 + .06f, .16f, .008f, .05f, .5f); s.paar(dark, .184f, y0 + .3f, .24f, .006f, .05f, .16f);
                    s.stumpf(glass, 0, y0 + .67f, L * .28f, .24f, .2f, .24f, .04f, .14f, .02f);
                } else { s.box(chrome, 0, y0 + .62f, L * .33f, .22f, .2f, .1f); s.box(glass, 0, ly + .13f, lz + .09f, .3f, .17f, .025f); s.box(glass, 0, ly + .23f, lz + .05f, .22f, .06f, .025f); s.box(chrome, 0, y0 + .56f, -.76f, .2f, .03f, .03f); }
                break;
            }
            default: {
                float cl = L * t.cabinLen, cz = L * t.cabinShift;
                float cw = W * 0.86f;
                boolean offen=t.id.equals("brise"), zweituerer = offen || sportlich || t.id.equals("compact") || t.id.equals("flink") || t.id.equals("grat") || t.id.equals(VehicleType.SUPER), schraeg = t.id.equals("wagon") || t.id.equals("suv") || t.id.equals("compact") || t.id.equals("flink") || t.id.equals("grat");
                // Schräge von Frontscheibe und Heckscheibe, Gefälle der Haube
                boolean flach = t.id.equals("sports") || t.id.equals("supercar") || t.id.equals("keil"); float ws = t.id.equals("sports") ? .44f : flach ? .56f : t.id.equals("luxury") ? .16f : .1f, rs = t.id.equals("sports") ? .5f : flach ? .64f : schraeg ? .06f : t.id.equals("luxury") ? .16f : .12f;
                float drop = flach ? .12f : offen ? .08f : 0;
                zh = cz + cl / 2 + ws / 2; zt = schraeg ? -L / 2 + (t.id.equals("suv") || t.id.equals("grat") ? .16f : .1f) : Math.max(-L / 2 + .06f, cz - cl / 2 - rs / 2); /* Kombi und Kleinwagen haben kein Stufenheck */ hTop = top; hAb = zh; hDrop = drop; hVorn = L / 2 - .05f; float y1 = y0 + bh * .68f, dach = top + ch, rv = zh - .02f - ws, rh = zt + rs, rz = (rv + rh) / 2, rl = rv - rh;
                s.box(paint, 0, (y0 + y1) / 2, 0, W, y1 - y0, L); float a5 = W / 2 - .05f, a7 = W / 2 - .08f, hv = top - drop;
                s.stumpf(paint, 0, y1, (zh - L / 2) / 2, W, top - y1, zh + L / 2, .07f, 0, .05f); // Schulter
                for (int i = 0; i < HAUBE; i++) { float a = zh + (hVorn - zh) * i / HAUBE, b = zh + (hVorn - zh) * (i + 1) / HAUBE, h = top - drop * i / (HAUBE - 1) - y1; if (h > .005f) s.box(paint, 0, y1 + h / 2, (a + b) / 2, W - .07f, h, b - a); } // Haube in Absätzen
                auf(s, dark, 0, W * .88f, zh + .02f, zh + .05f, .003f, .01f); if (zt > -L / 2 + .3f) auf(s, dark, 0, W * .84f, zt - .06f, zt - .035f, .003f, .01f);
                if (!t.stripe && klasse < 3) auf(s, paint, 0, W * .5f, zh + .12f, L / 2 - .3f, 0, .028f);
                if (offen) {
                    int gs = 1; for (int i = 0; i < gs; i++) { float h = (ch - .06f) / gs; s.box(glass, 0, top + h * (i + .5f), zh - .075f - .1f * (i + .5f) / gs, cw - .04f, h, .07f); }
                    s.balken(chrome, cw / 2, top, zh - .075f, cw / 2, dach - .06f, zh - .175f, .05f, .1f); s.box(chrome, 0, dach - .04f, zh - .125f, cw + .05f, .05f, .1f);
                    s.box(dark,0,top+.02f,cz-.06f,cw,.06f,cl*.86f); s.stumpf(dark, 0, top + .02f, zh - .28f, cw * .94f, .16f, .3f, .03f, .06f, .1f);
                    for (int sx = -1; sx <= 1; sx += 2) { s.stumpf(cargo, sx * W * .21f, top + .04f, cz - .3f, .46f, .34f, .2f, .04f, .06f, -.05f); s.stumpf(cargo, sx * W * .21f, top + .38f, cz - .35f, .26f, .12f, .12f, .03f, .02f, .02f); s.box(dark, sx * W * .21f, top + .2f, cz - .2f, .24f, .2f, .015f); } s.balken(chrome, W * .21f, top + .04f, cz - .54f, W * .21f, top + .34f, cz - .52f, .3f, .04f);
                    s.box(dark, -W * .21f, top + .22f, zh - .48f, .3f, .05f, .05f); s.box(dark, -W * .21f, top + .32f, zh - .5f, .3f, .04f, .04f);
                } else {
                    float gx = cw / 2 + .025f; s.stumpf(glass, 0, top, (zh - .02f + zt) / 2, gx * 2, ch, zh - .02f - zt, .1f, ws, rs);
                    s.stumpf(t.id.equals("flink") ? accent : paint, 0, dach - .012f, rz, gx * 2 - .16f, .1f, rl + .06f, .07f, .1f, .08f);
                    s.balken(paint, gx, top, zh - .05f, gx - .1f, dach, rv - .02f, .07f, .1f); s.balken(paint, gx, top, zt + .09f, gx - .1f, dach, rh + .06f, .07f, schraeg ? .16f : .22f); if (t.id.equals("wagon") || t.id.equals("suv") || t.id.equals("luxury")) s.balken(paint, gx, top, rh + rl * .2f, gx - .1f, dach, rh + rl * .22f, .06f, .1f);
                    if (!zweituerer || t.id.equals("compact") || t.id.equals("flink") || t.id.equals("grat")) s.balken(dark, gx, top, cz + .02f, gx - .1f, dach, cz, .06f, .08f);
                    s.paar(klasse >= 1 && !t.police ? chrome : dark, gx + .004f, top + .02f, (zh + zt) / 2, .03f, .04f, zh - zt - .1f);
                }
                if (!offen) { // Kleines, das man aus der Nähe sieht: Scheibenwischer, Lichtstreifen auf dem Glas, Tankdeckel, drittes Bremslicht, Antenne, Heckwischer
                    Material glanz = mat("glanz", .34f, .5f, .62f); float gx = cw / 2 + .025f, oben = dach - .05f; s.box(dark, 0, top + .012f, zh + .004f, cw * .94f, .024f, .05f); s.box(dark, -cw * .26f, top + .05f, zh - .012f, cw * .36f, .022f, .03f); s.box(dark, cw * .16f, top + .05f, zh - .012f, cw * .36f, .022f, .03f);
                    if (!flach) for (int i = 0; i < 4; i++) { float q = (i + .5f) / 4; s.box(glanz, cw * (.1f + q * .16f), top + ch * (.14f + q * .7f), zh - .02f + .006f - ws * .5f * (ShellBuilder.stufen(ch, ws) == 1 ? 1 : i < 2 ? 0 : 1), cw * .07f, ch * .18f, .012f); }
                    s.box(dark, W / 2 + .001f, y0 + bh * .72f, wr + .02f, .012f, .17f, .17f); s.box(paint, W / 2 + .005f, y0 + bh * .72f, wr + .02f, .012f, .145f, .145f); s.box(tail, 0, oben, zt + rs - .01f, cw * .3f, .035f, .05f);
                    if (!flach) { s.box(dark, -W * .28f, dach + .1f, rz - rl * .4f, .05f, .03f, .08f); for (int k = 0; k < 3; k++) s.box(dark, -W * .28f, dach + .16f + k * .1f, rz - rl * .4f - k * .03f, .02f, .11f, .02f); } if (schraeg) { s.box(dark, 0, top + .06f, zt - .012f, .07f, .05f, .03f); s.box(dark, cw * .12f, top + .09f, zt - .014f, cw * .26f, .02f, .02f); }
                    for (int k = -3; k <= 3; k++) s.box(dark, k * W * .06f, y0 + .012f, frontZ + .02f, .03f, .06f, .03f); if (klasse >= 1) s.paar(chrome, W * .3f, y0 - .015f, -L / 2 - .05f, .13f, .07f, .1f);
                }
                { // Türen: Fugen, Griffe, Schutzleiste
                    float hy = y0 + bh * .34f, th = bh * .64f, tv = Math.min(zh - .1f, wf - za - .04f), th2 = Math.max(cz - cl * .42f, wr + za * .62f), tm = zweituerer ? th2 : cz; Material griff = klasse >= 1 ? chrome : dark; float gr = y1 - .055f;
                    s.paar(dark, W / 2 + .002f, hy, tv, .012f, th, .022f); s.paar(dark, W / 2 + .002f, hy, tm, .012f, th, .022f); s.paar(griff, W / 2 + .016f, gr, tm + .16f, .034f, .036f, .17f); if (!zweituerer) { s.paar(dark, W / 2 + .002f, y0 + bh * .42f, th2, .012f, th * .7f, .022f); s.paar(griff, W / 2 + .016f, gr, th2 + .14f, .034f, .036f, .17f); }
                    if (klasse == 0) s.paar(dark, W / 2 + .012f, y0 + bh * .24f, (wf + wr) / 2, .026f, .055f, wf - wr - 2 * za - .06f);
                }
                lightY = Math.min(lightY, hv - .1f);
                if (t.id.equals("suv") || t.id.equals("wagon") || t.id.equals("grat"))
                    s.paar(dark,W*.33f,top+ch+.13f,rz,.05f,.07f,rl*.86f);
                if (t.id.equals("grat")) {
                    s.box(dark,0,top+ch+.19f,rz,W*.72f,.05f,rl*.8f); for (int k = -2; k <= 2; k++) s.box(dark,0,top+ch+.225f,rz+k*rl*.18f,W*.7f,.03f,.05f);
                    s.stumpf(cargo,0,top+ch+.22f,rz-rl*.2f,W*.6f,.24f,rl*.36f,.04f,.05f,.05f); s.paar(dark,W*.16f,top+ch+.345f,rz-rl*.2f,.05f,.26f,rl*.38f);
                    s.box(tire,0,top+.02f,-L*.5f-.12f,.8f,.5f,.24f); s.box(tire,0,top+.02f,-L*.5f-.12f,.5f,.8f,.24f); s.box(tire,0,top+.02f,-L*.5f-.12f,.68f,.68f,.24f);
                    s.box(chrome,0,top+.02f,-L*.5f-.25f,.36f,.36f,.03f); s.box(dark,0,top+.02f,-L*.5f-.27f,.13f,.13f,.02f);
                    for (int k = -1; k <= 1; k++) s.box(light,k*.42f,top+ch+.3f,rz+rl*.42f,.3f,.15f,.1f);
                    s.box(dark,0,y0+.1f,frontZ+.2f,W*.62f,.09f,.09f); s.paar(dark,W*.3f,y0+.22f,frontZ+.18f,.08f,.42f,.09f); s.box(dark,0,y0+.44f,frontZ+.18f,W*.62f,.07f,.07f); // Rammschutz
                }
                if (t.id.equals("keil")) {
                    for (int i = 0; i < 4; i++) { float f = (i + .6f) / 4.4f; s.stumpf(dark, 0, top + ch * f, zt + rs * f - .05f, cw - .1f - .18f * f, .035f, .17f, .01f, .02f, .02f); } // Lamellen über der Heckscheibe
                    s.box(dark,0,y0,frontZ,W+.12f,.09f,.25f);
                }
                if (t.id.equals(VehicleType.AGENT)) { // Langer Bug, Chromgrill, Flügelklappen und Düsen
                    s.box(chrome, 0, y0 + bh * .42f, frontZ + .03f, W * .5f, bh * .4f, .06f); for (int i = -3; i <= 3; i++) s.box(dark, i * W * .065f, y0 + bh * .42f, frontZ + .065f, .03f, bh * .34f, .03f);
                    s.box(paint, 0, top + .04f, L * .26f, W * .34f, .09f, L * .34f); s.box(dark, 0, top + .1f, L * .3f, W * .2f, .04f, L * .12f); s.box(chrome, 0, y0 + .02f, frontZ + .1f, W * .96f, .1f, .12f); s.box(chrome, 0, y0 + .02f, -L / 2 - .04f, W * .96f, .1f, .12f);
                    for (int sx = -1; sx <= 1; sx += 2) { s.box(dark, sx * (W / 2 + .004f), y0 + bh * .78f, -L * .04f, .02f, .06f, L * .4f); s.box(chrome, sx * W * .28f, y0 + bh * .3f, -L / 2 - .1f, .2f, .2f, .16f); s.box(dark, sx * W * .28f, y0 + bh * .3f, -L / 2 - .19f, .13f, .13f, .02f); s.box(paint, sx * W * .43f, top + .06f, -L * .4f, .07f, .16f, L * .16f); s.box(chrome, sx * (W / 2 + .09f), top + .12f, L * .1f, .16f, .1f, .06f); }
                }
                if (t.id.equals(VehicleType.SUPER)) { // Finne, Luftkanäle, Keilnase und Lichtbänder
                    Material band = emissiveMat("bandSuper", .25f, .95f, 1f);
                    s.box(paint, 0, y0 + bh * .3f, frontZ + .16f, W * .8f, bh * .5f, .4f); s.box(dark, 0, y0, frontZ + .2f, W + .2f, .07f, .55f);
                    s.box(paint, 0, top + ch * .75f, -L * .26f, .09f, ch * 1.3f, L * .42f); s.box(dark, 0, top + .05f, -L * .3f, cw * .7f, .14f, L * .3f);
                    for (int sx = -1; sx <= 1; sx += 2) { s.box(paint, sx * W * .43f, y0 + bh * .95f, L * .3f, W * .2f, bh * .35f, L * .26f); s.box(paint, sx * W * .45f, y0 + bh * .95f, -L * .3f, W * .2f, bh * .45f, L * .3f); s.box(dark, sx * (W / 2 + .03f), y0 + bh * .45f, -L * .06f, .08f, bh * .5f, L * .26f); s.box(band, sx * (W / 2 + .08f), y0 + bh * .2f, 0, .04f, .05f, L * .5f); s.box(band, sx * W * .32f, y0 + bh * .72f, frontZ + .2f, W * .24f, .05f, .3f); s.box(dark, sx * .3f, y0 + .1f, -L / 2 - .08f, .24f, .2f, .2f); }
                    s.box(band, 0, y0 + bh * .8f, -L / 2 - .02f, W * .9f, .06f, .05f); s.box(dark, 0, y0, -L / 2 - .02f, W * .9f, .14f, .3f);
                }
                if (t.spoiler) {
                    s.box(paint, 0, top + 0.45f, -L / 2f + 0.25f, W * 0.92f, 0.06f, 0.45f);
                    s.box(dark, -W * 0.3f, top + 0.22f, -L / 2f + 0.25f, 0.06f, 0.4f, 0.1f);
                    s.box(dark, W * 0.3f, top + 0.22f, -L / 2f + 0.25f, 0.06f, 0.4f, 0.1f);
                }
                if (t.spoiler || t.id.equals("sports")) {
                    s.box(dark, 0, y0 + 0.04f, frontZ + 0.06f, W * 0.98f, 0.05f, 0.2f); // Frontspoiler
                    for (int sx = -1; sx <= 1; sx += 2) s.box(dark, sx * (W / 2f + 0.005f), y0 + bh * 0.5f, -L * 0.12f, 0.02f, bh * 0.35f, 0.5f); // Lufteinlass
                }
                if (t.stripe && !t.police && !t.id.equals("ambulance")) { auf(s, accent, 0, W * .3f, zh + .06f, hVorn, 0, .014f); if (zt > -L / 2 + .2f) auf(s, accent, 0, W * .3f, -L / 2 + .06f, zt - .02f, 0, .014f); s.box(accent, 0, dach + .092f, rz, W * .3f, .012f, rl * .86f); }
                if (t.police) {
                    float zl = wf - wr - 2 * za; s.paar(accent, W / 2f + .003f, y0 + bh * .42f, (wf + wr) / 2, .012f, bh * .34f, zl - .02f); Material gelb = mat("gelb", 1f, .85f, .1f); for (int k = 0; k < 7; k++) s.paar(k % 2 == 0 ? gelb : accent, W / 2f + .006f, y0 + bh * .12f, wr + za + zl * (k + .5f) / 7, .012f, bh * .16f, zl / 7 - .01f);
                    auf(s, accent, 0, W * .8f, zh + .12f, L / 2 - .3f, .012f, .03f); // Haube blau
                }
                boolean lux = t.id.equals("luxury");
                s.box(lux ? chrome : dark, 0, y0 + bh * 0.42f, frontZ + 0.01f, W * (lux ? 0.4f : sportlich ? .3f : .46f), Math.min(bh * .28f, 2 * (hv - .04f - y0 - bh * .42f)), 0.05f); // Kuehlergrill
                if (!sportlich && !t.id.equals(VehicleType.SUPER) && !t.id.equals(VehicleType.AGENT)) { if (gelaende || lux) for (int k = -3; k <= 3; k++) s.box(lux ? dark : chrome, k * W * .058f, y0 + bh * .42f, frontZ + .04f, .03f, bh * .23f, .02f); else for (int k = -1; k <= 1; k++) s.box(chrome, 0, y0 + bh * (.42f + k * .08f), frontZ + .038f, W * .44f, .018f, .015f); s.box(chrome, 0, Math.min(hv - .05f, y0 + bh * .62f), frontZ + .02f, .1f, .07f, .04f); }
                s.box(chrome, W * 0.3f, yu + 0.07f, -L / 2f - 0.02f, 0.1f, 0.08f, 0.16f); s.box(dark, W * 0.3f, yu + 0.07f, -L / 2f - 0.102f, 0.066f, 0.05f, 0.006f); // Auspuff
                // Ausstattung nach Preisklasse: je teurer, desto mehr Details
                if (!t.police && t.siren == false) {
                    int tier = t.price >= 120000 ? 3 : t.price >= 60000 ? 2 : t.price >= 25000 ? 1 : 0;
                    if (tier >= 1) {
                        s.paar(dark, W / 2f, yu + .06f, (wf + wr) / 2, .06f, .08f, wf - wr - 2 * za - .04f); // Seitenschweller
                        s.box(chrome, -W * 0.3f, yu + 0.07f, -L / 2f - 0.02f, 0.1f, 0.08f, 0.16f); s.box(dark, -W * 0.3f, yu + 0.07f, -L / 2f - 0.102f, 0.066f, 0.05f, 0.006f); // Doppelauspuff
                    }
                    if (tier >= 2) {
                        Material neon = emissiveMat("neon" + tier, tier == 3 ? 1f : 0.2f, tier == 3 ? 0.25f : 0.85f, 1f);
                        for (int sx = -1; sx <= 1; sx += 2) s.box(neon, sx * (W / 2f - 0.1f), 0.1f, 0, 0.08f, 0.04f, L * 0.7f); // Unterbodenbeleuchtung
                        auf(s, chrome, 0, W * .7f, frontZ - .2f, frontZ - .15f, 0, .025f); // Chromleiste
                    }
                    boolean luxT = t.id.equals("luxury"), sporty = t.id.equals("sports") || t.id.equals("supercar");
                    if (luxT) { // Zweifarbig, Chromstossstangen, Kühlerfigur
                        for (int sx = -1; sx <= 1; sx += 2) s.box(dark, sx * (W / 2f + 0.004f), y0 + bh * 0.16f, (wf + wr) / 2, 0.012f, bh * 0.32f, wf - wr - 2 * za);
                        for (int sx = -1; sx <= 1; sx += 2) s.box(chrome, sx * (W / 2f + 0.012f), y0 + bh * 0.34f, (wf + wr) / 2, 0.02f, 0.035f, wf - wr - 2 * za);
                        s.box(chrome, 0, y0 + bh * 0.12f, frontZ + 0.06f, W + 0.04f, 0.14f, 0.12f);
                        s.box(chrome, 0, y0 + bh * 0.12f, -L / 2f - 0.06f, W + 0.04f, 0.14f, 0.12f);
                        s.stumpf(chrome, 0, haube(frontZ - .15f), frontZ - 0.15f, 0.07f, 0.16f, 0.14f, .02f, .09f, .01f);
                        auf(s, chrome, 0, .05f, zh + .1f, frontZ - .24f, .02f, .018f);
                    }
                    if (sporty) { // Hutze, Diffusor, Seitenstreifen, Vierrohr-Auspuff
                        { float hz = (zh + frontZ) / 2 + .05f; s.stumpf(dark, 0, haube(hz) - .02f, hz, W * .3f, .1f, .5f, .04f, .02f, .3f); }
                        s.box(dark, 0, y0 + 0.02f, -L / 2f - 0.08f, W * 0.8f, 0.12f, 0.18f);
                        for (int i = -1; i <= 1; i++) s.box(dark, i * W * 0.22f, y0 + 0.1f, -L / 2f - 0.12f, 0.04f, 0.16f, 0.2f);
                        for (int sx = -1; sx <= 1; sx += 2) s.box(accent, sx * (W / 2f + 0.006f), y0 + bh * 0.3f, (wf + wr) / 2, 0.014f, 0.06f, wf - wr - 2 * za - .04f);
                        for (int sx = -1; sx <= 1; sx += 2) { s.box(chrome, sx * W * 0.12f, y0 + 0.1f, -L / 2f - 0.1f, 0.09f, 0.09f, 0.12f); s.box(chrome, sx * W * 0.22f, y0 + 0.1f, -L / 2f - 0.1f, 0.09f, 0.09f, 0.12f); }
                    }
                    if (tier >= 3) {
                        for (int sx = -1; sx <= 1; sx += 2) { auf(s, accent, sx * W * .1f, W * .085f, zh + .06f, hVorn, 0, .014f); if (zt > -L / 2 + .2f) auf(s, accent, sx * W * .1f, W * .085f, -L / 2 + .06f, zt - .02f, 0, .014f); s.box(accent, sx * W * .1f, dach + .092f, rz, W * .085f, .012f, rl * .86f); } // Doppelstreifen
                        s.box(tail, 0, heckY, -L / 2f - 0.012f, W * 0.4f, 0.05f, 0.04f); // Leuchtband hinten
                    }
                }
                if (t.taxiSign || t.id.equals("taxi")) { // Schachbrett-Streifen
                    float zl = wf - wr - 2 * za; for (int k = 0; k < 12; k++) for (int e = 0; e < 2; e++) s.paar((k + e) % 2 == 0 ? dark : plate, W / 2f + .004f, y0 + bh * (.42f + e * .12f), wr + za + zl * (k + .5f) / 12, .012f, bh * .12f, zl / 12);
                }
                mirrorZ = zh - ws * .3f - .1f; mirrorY = top + 0.13f; mirrorX = cw / 2f + 0.13f;
                break;
            }
        }
        if (t.taxiSign) s.box(sign, 0, top + ch + 0.2f, L * t.cabinShift, 0.55f, 0.18f, 0.28f);
        if (!bike) {
            s.paar(chrome,mirrorX,mirrorY,mirrorZ-.106f,.145f,.095f,.022f);
            s.paar(dark,mirrorX-.14f,mirrorY-.035f,mirrorZ,.3f,.06f,.09f);
            if (t.style==VehicleType.STYLE_CAR) {
                if (klasse > 0 && !sportlich) s.box(chrome,0,bumpY+bumpH*.42f,frontZ+.09f,W*.86f,.03f,.03f);
            }
            // Stossstangen, Spiegel, Kennzeichen
            boolean truckLike = t.style == VehicleType.STYLE_TRUCK;
            if (!truckLike) {
                Material stoss = klasse > 0 && !gelaende && t.style == VehicleType.STYLE_CAR ? paint : dark; s.stumpf(stoss, 0, bumpY - bumpH / 2, frontZ + .03f, W + .02f, bumpH, .15f, .02f, .04f, 0); s.stumpf(stoss, 0, bumpY - bumpH / 2, -L / 2f - .03f, W + .02f, bumpH, .15f, .02f, 0, .04f);
                if (stoss == paint) { s.box(dark, 0, bumpY - .02f, frontZ + .097f, W * .62f, bumpH * .5f, .02f); s.box(dark, 0, bumpY - .03f, -L / 2f - .097f, W * .56f, bumpH * .5f, .02f); }
            } else { s.box(dark, 0, bumpY, -L / 2f, W + .02f, .26f, .16f); for (int k = 0; k < 4; k++) s.paar(k % 2 == 0 ? mat("rotR", .8f, .1f, .08f) : plate, W * (.1f + k * .05f), bumpY - .06f, -L / 2f - .085f, W * .05f, .08f, .01f); }
            if (mirrorY > 0) for (int sx = -1; sx <= 1; sx += 2) {
                s.box(paint, sx * mirrorX, mirrorY, mirrorZ, 0.14f, 0.1f, 0.2f);
                s.box(dark, sx * (mirrorX - 0.05f), mirrorY - 0.03f, mirrorZ - 0.02f, 0.08f, 0.04f, 0.05f);
            }
            s.box(plate, 0, truckLike ? y0 + .02f : bumpY + 0.02f, truckLike ? L / 2 + .18f : frontZ + 0.115f, 0.44f, 0.12f, 0.02f);
            s.box(plateY, 0, bumpY + 0.02f, -L / 2f - 0.115f, 0.44f, 0.12f, 0.02f);
            // Scheinwerfer / Ruecklichter (Material mit Emissive, nachts hell)
            Material orange = mat("orange", 1f, .55f, .1f); boolean schmal = sportlich || t.id.equals(VehicleType.SUPER), klein = t.id.equals("compact") || t.id.equals("flink"); float lh = schmal ? .08f : .16f;
            if (lightY > 0) s.paar(t.id.equals("luxury") ? chrome : dark, W * .345f, lightY, frontZ + .003f, W * .27f, lh + .05f, .03f);
            if (lightY < 0) { /* Lastwagen: Lichter sitzen in der Stossstange */ } else if (schmal) s.paar(light, W * .35f, lightY, frontZ + .018f, W * .24f, lh, .03f); else if (klein) s.paar(light, W * .345f, lightY, frontZ + .018f, .19f, .19f, .03f); else { s.paar(light, W * .4f, lightY, frontZ + .018f, W * .105f, lh, .03f); s.paar(light, W * .28f, lightY, frontZ + .018f, W * .105f, lh, .03f); }
            if (!schmal && lightY > 0) s.paar(orange, W * .468f, lightY, frontZ + .012f, W * .032f, lh * .8f, .03f);
            s.paar(dark, W * .345f, heckY, -L / 2f - .003f, W * .27f, .18f, .03f); s.paar(tail, W * .375f, heckY, -L / 2f - .018f, W * .17f, .13f, .03f); s.paar(plate, W * .262f, heckY, -L / 2f - .016f, W * .045f, .1f, .03f); if (!schmal) s.paar(orange, W * .232f, heckY, -L / 2f - .016f, W * .02f, .1f, .03f);
        } else {
            boolean ro = t.id.equals("scooter"), sp = t.id.equals("sportbike"); if (ro) s.box(light, 0, y0 + .82f, L * .27f + .115f, .13f, .11f, .02f); else if (sp) s.paar(light, .075f, y0 + .5f, L * .3f + .165f, .1f, .07f, .02f); else s.box(light, 0, y0 + .62f, L * .33f + .055f, .17f, .15f, .02f);
            s.box(tail, 0, y0 + (sp ? .53f : ro ? .3f : .46f), ro ? -L * .47f - .07f : -.8f, .14f, .07f, .03f);
            if (!t.id.equals("schlitten")) s.box(plateY, 0, y0 + (ro ? .16f : .22f), ro ? -L * .47f - .07f : hrKennzeichen(L), .19f, .12f, .02f);
        }
        s.build(mb, "shell");
        if (!bike && t.style != VehicleType.STYLE_BUS) tuer(mb, t, paint, glass, dark, wf - za);
        // Blaulicht (eigene Nodes, blinken)
        if (t.siren && !bike) {
            float by = t.style == VehicleType.STYLE_CAR ? top + ch + 0.12f
                    : t.style == VehicleType.STYLE_TRUCK ? y0 + 0.3f + bh + ch * 0.9f + 0.3f : top + ch + 0.12f;
            float bz = t.style == VehicleType.STYLE_CAR ? L * t.cabinShift : t.style == VehicleType.STYLE_TRUCK ? L * 0.37f : L * 0.2f;
            if (t.style == VehicleType.STYLE_TRUCK) { by = y0 + 2.14f; bz = L / 2 - .7f; }
            box(mb, "barBase", dark, 0, by - 0.02f, bz, W * 0.5f, 0.06f, 0.3f);
            box(mb, "barR", barRm, -W * 0.13f, by + 0.06f, bz, W * 0.22f, 0.12f, 0.26f);
            box(mb, "barB", barBm, W * 0.13f, by + 0.06f, bz, W * 0.22f, 0.12f, 0.26f);
        }
        // Lichtkegel auf der Strasse (additiv, nur nachts und nahe am Spieler sichtbar)
        {
            Material cone = new Material("cone", ColorAttribute.createDiffuse(1f, 0.93f, 0.65f, 1f),
                    ColorAttribute.createEmissive(1f, 0.93f, 0.65f, 1f),
                    new BlendingAttribute(GL20.GL_SRC_ALPHA, GL20.GL_ONE, 0.2f),
                    IntAttribute.createCullFace(GL20.GL_NONE), new DepthTestAttribute(GL20.GL_LEQUAL, false));
            float nw = bike ? 0.4f : W * 0.85f, fw = bike ? 4 : W * 3.4f, cl2 = t.style == VehicleType.STYLE_TRUCK || t.style == VehicleType.STYLE_BUS ? 21 : 18;
            float z0 = frontZ + 0.2f;
            mb.node().id = "cone";
            MeshPartBuilder b = mb.part("cone", GL20.GL_TRIANGLES, Models.ATTR | com.badlogic.gdx.graphics.VertexAttributes.Usage.ColorPacked, cone);
            // Zum Rand und in die Ferne wird das Licht schwächer, darum trägt jede Ecke ihre eigene Deckkraft
            MeshPartBuilder.VertexInfo[] e = {new MeshPartBuilder.VertexInfo(), new MeshPartBuilder.VertexInfo(), new MeshPartBuilder.VertexInfo(), new MeshPartBuilder.VertexInfo()};
            float[] weit = {0, .1f, .3f, .6f, 1}, stark = {.35f, 1, .85f, .4f, 0}, quer = {-1, -.6f, 0, .6f, 1}, mitte = {0, .75f, 1, .75f, 0};
            for (int i = 0; i < 4; i++) for (int j = 0; j < 4; j++) {
                for (int k = 0; k < 4; k++) {
                    int a = i + (k == 1 || k == 2 ? 1 : 0), q = j + (k > 1 ? 1 : 0);
                    e[k].setPos(quer[q] * (nw + (fw - nw) * weit[a]) / 2, .17f + .1f * weit[a], z0 + cl2 * weit[a]).setNor(0, 1, 0).setCol(0, 0, 0, stark[a] * mitte[q]).setUV(null);
                }
                b.rect(e[0], e[1], e[2], e[3]);
            }
        }
        // Rauch / Feuer (anfangs unsichtbar)
        for (int i = 0; i < 3; i++) box(mb, "smoke" + i, smoke, 0, top, L * 0.28f, 0.6f, 0.6f, 0.6f);
        for (int i = 0; i < 2; i++) box(mb, "flame" + i, flame, 0, top, 0, 0.5f, 0.5f, 0.5f);
        Model m = mb.end();
        // Türe und Blaulicht hängen an der Karosserie: Sie schaukelt, die Räder bleiben am Boden
        com.badlogic.gdx.graphics.g3d.model.Node schale = m.getNode("shell");
        for (String k : new String[]{"tuerloch", "tuer", "barBase", "barR", "barB"}) { com.badlogic.gdx.graphics.g3d.model.Node n = m.getNode(k); if (n != null && n != schale) { m.nodes.removeValue(n, true); schale.addChild(n); } }
        m.calculateTransforms();
        return m;
    }

    /** Fahrertüre links. Man sieht sie nur, solange sie aufgeht, dahinter liegt ein dunkler Einstieg. */
    private static void tuer(ModelBuilder mb, VehicleType t, Material paint, Material glass, Material dark, float vorRad) {
        float L = t.length, W = t.width, y0 = t.wheelR, top = y0 + t.bodyH, vorn, lang, unten = y0 + t.bodyH * .1f, oben = top, scheibe = t.cabinH * .86f, x = W / 2;
        switch (t.style) {
            case VehicleType.STYLE_TRUCK -> { vorn = L / 2 - .16f; lang = t.siren ? L * .36f * .44f : L * .25f * .62f; unten = y0 + .3f; oben = y0 + 1.02f; scheibe = .9f; }
            case VehicleType.STYLE_VAN -> { vorn = L * .36f; lang = L * .25f; }
            case VehicleType.STYLE_PICKUP -> { vorn = L * .32f; lang = L * .27f; }
            default -> { vorn = Math.min(L * (t.cabinShift + t.cabinLen / 2) - .06f, vorRad - .04f); lang = Math.min(L * .27f, vorn - L * t.cabinShift + L * .06f); }
        }
        ShellBuilder loch = new ShellBuilder(), s = new ShellBuilder(); loch.box(dark, x + .008f, (unten + oben) / 2, vorn - lang / 2, .012f, oben - unten, lang); if (!t.id.equals("brise")) loch.box(dark, x - W * .045f, oben + scheibe / 2, vorn - lang / 2 - .06f, .05f, scheibe, lang - .14f); loch.build(mb, "tuerloch");
        s.box(paint, .03f, (unten + oben) / 2, -lang / 2, .05f, oben - unten, lang); s.box(dark, -.002f, (unten + oben) / 2, -lang / 2, .02f, (oben - unten) * .86f, lang * .9f); if (!t.id.equals("brise")) { s.box(glass, .01f, oben + scheibe * .44f, -lang / 2 - .05f, .025f, scheibe * .88f, lang - .16f); s.box(paint, .01f, oben + scheibe * .9f, -lang / 2 - .05f, .04f, .05f, lang - .1f); }
        s.build(mb, "tuer").translation.set(x, 0, vorn);
    }
}
