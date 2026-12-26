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
        if (t.style == VehicleType.STYLE_BIKE) { c.riderY = 0.09f; c.riderZ = -0.25f; c.riderLegDeg = -60f; c.riderArmDeg = -55f; }
        if (t.id.equals("schlitten")) { c.riderY = -0.32f; c.riderZ = -0.3f; c.riderLegDeg = -82f; c.riderArmDeg = -40f; c.rollwiderstand = 0.05f; c.hangkraft = 10.5f; }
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

    /** Achteckiges Rad mit Felge, die sich mitdreht. Je teurer der Wagen, desto feiner die Speichen. */
    private static void rad(ModelBuilder mb, String id, int seite, float x, float z, float r, float breit, VehicleType t, int klasse) {
        ShellBuilder s = new ShellBuilder(); Material gummi = mat("tire", 0.075f, 0.075f, 0.08f), flanke = mat("tire2", 0.13f, 0.13f, 0.14f), dunkel = mat("dark", 0.1f, 0.1f, 0.11f), scheibe = mat("brems", 0.36f, 0.37f, 0.4f); boolean sport = t.id.equals("sports") || t.id.equals("supercar") || t.id.equals("keil") || t.id.equals(VehicleType.SUPER), arbeit = t.style == VehicleType.STYLE_TRUCK || t.style == VehicleType.STYLE_BUS || t.style == VehicleType.STYLE_VAN || t.style == VehicleType.STYLE_PICKUP;
        Material felge = sport ? mat("felge", 0.2f, 0.21f, 0.24f) : arbeit ? mat("felge", 0.72f, 0.73f, 0.74f) : klasse >= 1 ? mat("felge", 0.8f, 0.82f, 0.86f) : mat("felge", 0.58f, 0.6f, 0.63f), nabe = sport ? mat("nabe", 0.95f, 0.72f, 0.1f) : mat("nabe", 0.3f, 0.32f, 0.35f);
        float a = seite * breit / 2, rf = r * (klasse >= 2 ? .72f : klasse == 1 ? .66f : .6f);
        s.scheibe(gummi, -breit / 2, 0, 0, r, breit, 8); s.scheibe(flanke, Math.min(a, a + seite * .012f), 0, 0, r * .88f, .012f, 8);
        aussen(s, dunkel, a, .012f, .014f, seite, rf);
        if (klasse == 0 || arbeit) { aussen(s, felge, a, .024f, .018f, seite, rf * .94f); for (int k = 0; k < 4; k++) { float w = k * MathUtils.PI / 2 + MathUtils.PI / 4, q = rf * .6f; s.box(dunkel, a + seite * .044f, MathUtils.cos(w) * q, MathUtils.sin(w) * q, .008f, r * .17f, r * .17f); } } // Stahlfelge mit vier Löchern
        else {
            aussen(s, scheibe, a, .024f, .01f, seite, rf * .62f); if (sport || klasse == 3) s.box(mat("sattel", .9f, .16f, .1f), a + seite * .032f, rf * .42f, rf * .36f, .02f, rf * .34f, rf * .34f);
            int n = sport ? 5 : klasse >= 2 ? 8 : 5; float dick = r * (sport ? .15f : klasse >= 2 ? .09f : .2f); for (int k = 0; k < n; k++) speiche(s, felge, a + seite * .034f, seite * .022f, k * MathUtils.PI2 / n, rf * .97f, dick);
            for (int k = 0; k < 8; k++) { float w0 = MathUtils.PI / 8 + k * MathUtils.PI / 4, w1 = w0 + MathUtils.PI / 4; ring(s, felge, a + seite * .03f, seite * .026f, w0, w1, rf * .86f, rf); }
        }
        aussen(s, nabe, a, .05f, .014f, seite, r * .17f);
        s.build(mb, id).translation.set(seite * x, r, z);
    }
    private static void aussen(ShellBuilder s, Material m, float a, float ab, float dick, int seite, float r) { float x = a + seite * ab; s.scheibe(m, Math.min(x, x + seite * dick), 0, 0, r, dick, 8); }
    private static void speiche(ShellBuilder s, Material m, float x, float dx, float w, float r, float dick) { float c = MathUtils.cos(w), q = MathUtils.sin(w), h = dick / 2, x1 = x + dx; s.form(m, x, -q * h, c * h, x, q * h, -c * h, x, c * r + q * h, q * r - c * h, x, c * r - q * h, q * r + c * h, x1, -q * h, c * h, x1, q * h, -c * h, x1, c * r + q * h, q * r - c * h, x1, c * r - q * h, q * r + c * h); }
    private static void ring(ShellBuilder s, Material m, float x, float dx, float w0, float w1, float ri, float ra) { float a = MathUtils.cos(w0), b = MathUtils.sin(w0), c = MathUtils.cos(w1), d = MathUtils.sin(w1), x1 = x + dx; s.form(m, x, a * ri, b * ri, x, a * ra, b * ra, x, c * ra, d * ra, x, c * ri, d * ri, x1, a * ri, b * ri, x1, a * ra, b * ra, x1, c * ra, d * ra, x1, c * ri, d * ri); }
    /** Radlauf: ein Bogen über dem Rad, der etwas vorsteht. */
    private static void bogen(ShellBuilder s, Material m, float x, float vor, float y, float z, float ri, float ra) { for (int sx = -1; sx <= 1; sx += 2) for (int k = 0; k < 5; k++) { float w0 = -MathUtils.PI * .5f + MathUtils.PI * k / 5, w1 = w0 + MathUtils.PI / 5, a = MathUtils.cos(w0), b = MathUtils.sin(w0), c = MathUtils.cos(w1), d = MathUtils.sin(w1), xa = sx * x, xb = sx * (x + vor); s.form(m, xa, y + a * ri, z + b * ri, xa, y + a * ra, z + b * ra, xa, y + c * ra, z + d * ra, xa, y + c * ri, z + d * ri, xb, y + a * ri, z + b * ri, xb, y + a * ra, z + b * ra, xb, y + c * ra, z + d * ra, xb, y + c * ri, z + d * ri); } }

    /** Kampfpanzer: Wanne, Ketten mit Rollen und ein Turm (Knoten "turm"), der sich unabhängig dreht. */
    private static Model panzer(ModelBuilder mb, VehicleType t, Material paint, Material dark, Material tire, Material light, Material tail, Material smoke, Material flame) {
        float L = t.length, W = t.width;
        ShellBuilder s = new ShellBuilder();
        Material fleck = mat("accent", 0.22f, 0.25f, 0.14f);
        s.box(paint, 0, 0.95f, 0, W * 0.62f, 0.7f, L * 0.94f);
        s.box(paint, 0, 1.32f, -L * 0.04f, W, 0.24f, L * 0.9f);
        s.box(paint, 0, 1.12f, L * 0.45f, W * 0.62f, 0.4f, L * 0.1f);
        for (int x = -1; x <= 1; x += 2) {
            float kx = x * W * 0.4f;
            s.box(tire, kx, 0.62f, 0, W * 0.2f, 1.02f, L * 0.74f); s.box(tire, kx, 0.74f, L * 0.4f, W * 0.2f, 0.72f, L * 0.12f); s.box(tire, kx, 0.74f, -L * 0.4f, W * 0.2f, 0.72f, L * 0.12f);
            for (int k = 0; k < 6; k++) { float z = -L * 0.33f + k * L * 0.132f; s.box(paint, x * (W * 0.5f + 0.01f), 0.46f, z, 0.04f, 0.56f, 0.56f); s.box(dark, x * (W * 0.5f + 0.03f), 0.46f, z, 0.03f, 0.2f, 0.2f); }
            s.box(fleck, x * (W * 0.5f + 0.005f), 1.32f, -L * 0.2f, 0.02f, 0.25f, 1.3f); s.box(fleck, x * (W * 0.5f + 0.005f), 1.32f, L * 0.22f, 0.02f, 0.25f, 0.8f);
            s.box(light, x * W * 0.4f, 1.34f, L * 0.415f, 0.3f, 0.16f, 0.06f); s.box(tail, x * W * 0.4f, 1.34f, -L * 0.495f, 0.3f, 0.12f, 0.06f);
        }
        s.box(fleck, W * 0.2f, 1.445f, L * 0.26f, 1f, 0.02f, 0.9f); s.box(dark, 0, 1.46f, -L * 0.36f, W * 0.55f, 0.05f, L * 0.16f);
        s.build(mb, "shell");
        com.badlogic.gdx.graphics.g3d.model.Node n = mb.node(); n.id = "turm"; n.translation.set(0, 1.44f, -0.25f);
        MeshPartBuilder b = mb.part("turmP", GL20.GL_TRIANGLES, Models.ATTR, paint);
        BoxShapeBuilder.build(b, 0, 0.34f, -0.1f, 2.1f, 0.62f, 2.6f); BoxShapeBuilder.build(b, 0, 0.3f, 1.35f, 1.4f, 0.46f, 0.4f); BoxShapeBuilder.build(b, 0, 0.32f, 2.9f, 0.24f, 0.24f, 2.9f);
        b = mb.part("turmF", GL20.GL_TRIANGLES, Models.ATTR, fleck);
        BoxShapeBuilder.build(b, -0.6f, 0.66f, -0.5f, 0.7f, 0.03f, 1.1f); BoxShapeBuilder.build(b, 1.055f, 0.34f, 0.3f, 0.02f, 0.5f, 0.9f); BoxShapeBuilder.build(b, -1.055f, 0.34f, -0.6f, 0.02f, 0.5f, 0.9f);
        b = mb.part("turmD", GL20.GL_TRIANGLES, Models.ATTR, dark);
        BoxShapeBuilder.build(b, 0, 0.32f, 4.42f, 0.36f, 0.36f, 0.42f); BoxShapeBuilder.build(b, 0.5f, 0.72f, -0.4f, 0.62f, 0.14f, 0.62f); BoxShapeBuilder.build(b, -0.8f, 1.1f, -1.2f, 0.04f, 1.5f, 0.04f); BoxShapeBuilder.build(b, 0, 0.3f, -1.5f, 1.7f, 0.4f, 0.3f);
        for (int i = 0; i < 3; i++) box(mb, "smoke" + i, smoke, 0, 1.6f, -L * 0.3f, 0.6f, 0.6f, 0.6f);
        for (int i = 0; i < 2; i++) box(mb, "flame" + i, flame, 0, 1.6f, 0, 0.5f, 0.5f, 0.5f);
        return mb.end();
    }

    // Höhe der Haube, damit Streifen und Hutzen dem Gefälle folgen. Gilt für den Wagen, der gerade gebaut wird.
    private static float hTop, hDrop, hVorn, hAb;
    private static float haube(float z) { return z <= hAb || hDrop == 0 ? hTop : hTop - hDrop * (z - hAb) / (hVorn - hAb); }
    /** Flaches Teil, das der Haube oder dem Heckdeckel folgt. */
    private static void auf(ShellBuilder s, Material m, float x, float w, float z0, float z1, float ueber, float dick) { if (z1 <= z0) return; float a = haube(z0) + ueber, b = haube(z1) + ueber, x0 = x - w / 2, x1 = x + w / 2; s.form(m, x0, a - .01f, z0, x1, a - .01f, z0, x1, b - .01f, z1, x0, b - .01f, z1, x0, a + dick, z0, x1, a + dick, z0, x1, b + dick, z1, x0, b + dick, z1); }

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
        float ww = bike ? 0.16f : Math.max(0.3f, R * 0.7f), wxo = W / 2f + 0.035f - ww / 2;
        boolean gross = t.style == VehicleType.STYLE_TRUCK || t.style == VehicleType.STYLE_BUS;
        int klasse = t.police || t.siren ? 1 : t.price >= 120000 && !gross ? 3 : t.price >= 60000 && !gross ? 2 : t.price >= 25000 && !gross ? 1 : 0;
        if (bike) {
            toeffrad(mb, "wheel0", tire, paint, chrome, R, L * 0.36f, ww);
            toeffrad(mb, "wheel2", tire, paint, chrome, R, -L * 0.36f, ww);
        } else {
            for (int k = 0; k < 4; k++) rad(mb, "wheel" + k, k % 2 == 0 ? -1 : 1, wxo, k < 2 ? wf : wr, R, ww, t, klasse);
            for (float z : new float[]{wf, wr}) for (int sx = -1; sx <= 1; sx += 2) s.scheibe(dark, sx * (W / 2f - 0.2f) - 0.206f, R, z, R * 1.17f, 0.412f, 10); // dunkler Radkasten
        }

        { // Fern-Raeder: ein einziger Part statt 4 (nur bei weit entfernten Autos sichtbar, siehe Car.syncInstance)
            if (!bike) { ShellBuilder f = new ShellBuilder(); for (float z : new float[]{wf, wr}) for (int sx = -1; sx <= 1; sx += 2) { f.scheibe(tire, sx * wxo - ww / 2, R, z, R, ww, 8); f.scheibe(chrome, sx * (wxo + ww / 2) - .01f, R, z, R * .56f, .02f, 8); } f.build(mb, "wheelsFar"); }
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
                float pv = cz + cl / 2f + .18f, ph = cz - cl / 2f, px = W * .45f; s.stumpf(glass, 0, top, (pv + ph) / 2, px * 2, ch, pv - ph, .08f, .42f, .03f); s.stumpf(paint, 0, top + ch - .01f, (pv - .42f + ph + .03f) / 2, px * 2 - .1f, .09f, pv - ph - .4f, .05f, .06f, .03f);
                s.balken(paint, px, top, pv - .04f, px - .08f, top + ch, pv - .46f, .07f, .09f); s.balken(paint, px, top, ph + .05f, px - .08f, top + ch, ph + .08f, .07f, .14f); s.balken(dark, px, top, cz - .04f, px - .08f, top + ch, cz - .06f, .06f, .07f);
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
                float vz = L * .4f, vs = L * .15f, vh = ch * .98f; s.stumpf(paint, 0, top, (L * .17f + vz) / 2, W * .98f, vh, vz - L * .17f, .04f, vs, 0); // Führerhaus mit schräger Scheibe
                float fa = .1f, fb = .8f, ga = vz - vs * fa + .012f, gb = vz - vs * fb + .012f, wa = W * .43f, wb = W * .4f; s.form(glass, -wa, top + vh * fa, ga - .05f, wa, top + vh * fa, ga - .05f, wa, top + vh * fa, ga, -wa, top + vh * fa, ga, -wb, top + vh * fb, gb - .05f, wb, top + vh * fb, gb - .05f, wb, top + vh * fb, gb, -wb, top + vh * fb, gb);
                for (int sx = -1; sx <= 1; sx += 2) { float xa = sx * W * .485f, xb = sx * (W * .497f), xc = sx * (W * .497f - .03f), xd = sx * (W * .485f - .03f); s.form(glass, xa, top + vh * .1f, L * .19f, xb, top + vh * .1f, L * .19f, xb, top + vh * .1f, vz - vs * .1f - .1f, xa, top + vh * .1f, vz - vs * .1f - .1f, xd, top + vh * .66f, L * .19f, xc, top + vh * .66f, L * .19f, xc, top + vh * .66f, vz - vs * .66f - .1f, xd, top + vh * .66f, vz - vs * .66f - .1f); s.box(chrome, sx * (W / 2f + .015f), y0 + bh * .82f, L * .15f, .035f, .04f, .18f); s.box(dark, sx * (W / 2f + .004f), y0 + bh * .5f, L * .36f, .014f, bh * .9f, .025f); s.box(dark, sx * (W / 2f + .004f), y0 + bh * .5f, L * .1f, .014f, bh * .9f, .025f); s.box(dark, sx * (W / 2f + .012f), y0 + bh * .34f, -L * .02f, .03f, .1f, L * .3f); }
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
                if (t.id.equals("ambulance")) { // Kreuze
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
                s.box(dark, 0, y0 + 0.12f, 0, W * 0.8f, 0.3f, L);
                float cz = L * 0.37f, cl = L * 0.26f;
                float cabTop = y0 + bh + 0.65f;
                s.box(paint, 0, y0 + (bh + 0.55f) / 2f + 0.1f, cz, W, bh + 0.55f, cl);
                s.box(glass, 0, top + 0.3f, cz + 0.05f, W + 0.02f, 0.5f, cl * 0.6f);
                s.box(paint, 0, cabTop - 0.03f, cz + cl * 0.3f, W + 0.04f, 0.06f, 0.25f); // Sonnenblende
                if (!t.siren) { s.stumpf(paint, 0, cabTop + .02f, cz - .1f, W * .94f, .5f, cl * .8f, .12f, .75f, .02f); for (int k = -2; k <= 2; k++) s.box(mat("orange", 1f, .55f, .1f), k * W * .16f, cabTop + .06f, cz + cl * .36f, .13f, .07f, .1f); }
                for (int k = 0; k < 4; k++) s.box(chrome, 0, y0 + .6f + k * .11f, frontZ + .04f, W * .56f, .035f, .03f);
                for (int sx = -1; sx <= 1; sx += 2) { s.box(dark, sx * (W / 2f + .004f), y0 + .72f, cz - .1f, .014f, 1.1f, .025f); s.box(chrome, sx * (W / 2f + .02f), y0 + .9f, cz - cl * .28f, .035f, .05f, .22f); s.box(dark, sx * (W / 2f - .1f), y0 - .06f, cz - cl * .42f, .3f, .08f, .4f); s.box(chrome, sx * (W / 2f - .06f), y0 + .14f, -L * .08f, .05f, .22f, L * .24f); }
                float chH = bh + ch * 0.9f;
                float cargoY = y0 + 0.3f + chH / 2f, cargoZ = -L * 0.16f, cargoL = L * 0.64f;
                s.box(cargo, 0, cargoY, cargoZ, W, chH, cargoL);
                s.box(dark, 0, cargoY, cargoZ - cargoL / 2f - 0.005f, 0.04f, chH, 0.02f);
                s.box(dark, 0, y0 + 0.3f + 0.02f, cargoZ, W + 0.02f, 0.05f, cargoL);
                if (t.siren) {
                    s.box(accent, 0, y0 + 0.3f + chH + 0.08f, cargoZ, 0.5f, 0.12f, L * 0.55f);
                    for (int sx = -1; sx <= 1; sx += 2) for (int k = 0; k < 3; k++)
                        s.box(dark, sx * (W / 2f + 0.006f), cargoY - 0.1f, cargoZ + (k - 1) * cargoL * 0.3f, 0.02f, chH * 0.55f, cargoL * 0.24f);
                } else if (!t.id.equals("firetruck")) {
                    s.box(accent, 0, cargoY + chH * 0.15f, cargoZ, W + 0.03f, 0.3f, cargoL * 0.9f);
                }
                for (int sx = -1; sx <= 1; sx += 2) {
                    s.box(chrome, sx * (W / 2f - 0.15f), cabTop + 0.55f, cz - cl / 2f - 0.12f, 0.12f, 1.4f, 0.12f); // Auspuff
                    s.box(chrome, sx * W * 0.46f, y0 + 0.05f, L * 0.08f, 0.4f, 0.45f, 1.2f);                       // Tank
                    s.box(dark, sx * (W / 2f + 0.12f), y0 + bh + 0.3f, frontZ - 0.35f, 0.1f, 0.5f, 0.2f);
                }
                s.box(dark, 0, y0 + 0.28f, frontZ + 0.09f, W + 0.02f, 0.3f, 0.2f);
                s.box(dark, 0, y0 + 0.75f, frontZ + 0.01f, W * 0.6f, 0.5f, 0.05f);
                frontZ = L / 2f; lightY = y0 + 0.5f;
                break;
            }
            case VehicleType.STYLE_BUS: {
                s.box(paint, 0, y0 + bh / 2f, 0, W, bh, L);
                s.box(glass, 0, y0 + bh * 0.62f, 0, W + 0.03f, bh * 0.36f, L * 0.9f);
                s.box(accent, 0, y0 + bh * 0.28f, 0, W + 0.03f, 0.16f, L);
                s.stumpf(paint, 0, y0 + bh, 0, W, .13f, L, .16f, .2f, .2f); s.stumpf(accent, 0, y0 + bh + 0.1f, -L * 0.15f, W * 0.62f, 0.2f, L * 0.3f, .06f, .2f, .2f); lightY = y0 + bh * .17f; heckY = y0 + bh * .3f; s.box(dark, 0, lightY, frontZ + .004f, W * .96f, .26f, .03f); s.box(chrome, 0, y0 + bh * .335f, frontZ + .015f, W * .3f, .05f, .03f); s.box(glass, 0, y0 + bh * .68f, -frontZ - .01f, W * .74f, bh * .26f, .04f);
                s.box(glass, 0, y0 + bh * 0.6f, L / 2f + 0.01f, W * 0.9f, bh * 0.42f, 0.04f);
                for (int i = 0; i < 6; i++)
                    for (int sx = -1; sx <= 1; sx += 2) s.box(paint, sx * (W / 2f + 0.02f), y0 + bh * 0.62f, -L * 0.4f + i * L * 0.16f, 0.03f, bh * 0.38f, 0.1f);
                s.box(dark, -W / 2f - 0.02f, y0 + bh * 0.4f, L * 0.3f, 0.04f, bh * 0.72f, 1.0f);
                s.box(dark, -W / 2f - 0.02f, y0 + bh * 0.4f, -L * 0.1f, 0.04f, bh * 0.72f, 1.0f);
                s.box(sign, 0, y0 + bh * 0.92f, L / 2f + 0.03f, W * 0.7f, 0.22f, 0.04f);
                for (int sx = -1; sx <= 1; sx += 2) s.box(dark, sx * (W / 2f + 0.15f), y0 + bh * 0.78f, L / 2f - 0.15f, 0.1f, 0.5f, 0.15f);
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
                if (t.id.equals("scooter")) {
                    s.box(paint, 0, y0 + 0.22f, -0.2f, 0.34f, 0.3f, 0.8f);      // Heck
                    s.box(paint, 0, y0 + 0.12f, 0.18f, 0.3f, 0.1f, 0.5f);       // Trittbrett
                    s.box(paint, 0, y0 + 0.45f, L * 0.3f, 0.3f, 0.5f, 0.2f);    // Beinschild
                    s.box(dark, 0, y0 + 0.43f, -0.25f, 0.3f, 0.1f, 0.5f);       // Sitz
                    s.box(dark, 0, y0 + 0.78f, L * 0.3f, 0.6f, 0.06f, 0.06f);   // Lenker
                    s.box(glass, 0, y0 + 0.72f, L * 0.38f, 0.2f, 0.12f, 0.05f);
                    s.box(paint, 0, y0 + 0.3f, -L * 0.34f, 0.42f, 0.34f, 0.5f);   // runde Backen am Heck
                    s.box(paint, 0, R * 2 + 0.03f, L * 0.37f, 0.22f, 0.08f, 0.42f); // Schutzblech
                    s.box(accent, 0, y0 + 0.45f, L * 0.3f + 0.105f, 0.08f, 0.44f, 0.02f);
                    s.paar(accent, 0.215f, y0 + 0.34f, -L * 0.34f, 0.01f, 0.06f, 0.46f);
                    break;
                }
                s.box(paint, 0, y0 + 0.3f, 0.1f, 0.3f, 0.3f, L * 0.45f);
                s.box(paint, 0, y0 + 0.56f, 0.3f, 0.3f, 0.2f, 0.5f);       // Tank
                s.box(dark, 0, y0 + 0.5f, -0.25f, 0.28f, 0.1f, 0.6f);      // Sitz
                s.box(dark, 0, y0 + 0.3f, L * 0.36f, 0.08f, 0.7f, 0.08f);  // Gabel
                s.box(dark, 0, y0 + 0.7f, L * 0.34f, 0.7f, 0.06f, 0.06f);  // Lenker
                s.box(glass, 0, y0 + 0.65f, L * 0.26f, 0.3f, 0.3f, 0.06f);
                s.box(dark, 0, y0 + 0.15f, 0.1f, 0.3f, 0.25f, 0.35f);      // Motor
                s.box(chrome, 0.22f, y0 + 0.12f, -0.35f, 0.08f, 0.1f, 0.8f); // Auspuff
                s.box(paint, 0, y0 + 0.5f, -L * 0.4f, 0.2f, 0.06f, 0.5f);  // Schutzblech
                boolean sport = t.id.equals("sportbike");
                s.box(paint, 0, R * 2 + 0.04f, L * 0.36f, 0.22f, 0.06f, 0.5f);                 // Schutzblech vorn
                s.box(paint, 0, y0 + (sport ? 0.6f : 0.5f), -L * 0.38f, 0.32f, 0.16f, 0.46f);  // Höcker, von hinten gut zu sehen
                s.paar(paint, 0.18f, y0 + 0.36f, -0.28f, 0.05f, 0.24f, 0.56f);                 // Seitendeckel
                s.box(accent, 0, y0 + 0.665f, 0.3f, 0.1f, 0.02f, 0.5f);                        // Streifen über Tank und Höcker
                s.box(accent, 0, y0 + (sport ? 0.685f : 0.585f), -L * 0.38f, 0.1f, 0.02f, 0.46f);
                s.paar(chrome, 0.06f, y0 + 0.22f, L * 0.35f, 0.035f, 0.55f, 0.05f);            // Gabelholme
                if (sport) { // Verschalung
                    s.box(paint, 0, y0 + 0.46f, L * 0.32f, 0.38f, 0.36f, 0.3f);
                    s.paar(paint, 0.17f, y0 + 0.2f, 0.22f, 0.05f, 0.42f, 0.72f);
                    s.paar(accent, 0.2f, y0 + 0.26f, 0.22f, 0.015f, 0.07f, 0.66f);
                }
                s.box(dark, -0.38f, y0 + 0.78f, L * 0.34f, 0.1f, 0.1f, 0.06f);
                s.box(dark, 0.38f, y0 + 0.78f, L * 0.34f, 0.1f, 0.1f, 0.06f);
                break;
            }
            default: {
                float cl = L * t.cabinLen, cz = L * t.cabinShift;
                float cw = W * 0.86f;
                boolean offen=t.id.equals("brise"), zweituerer = offen || sportlich || t.id.equals("compact") || t.id.equals("flink") || t.id.equals("grat") || t.id.equals(VehicleType.SUPER), schraeg = t.id.equals("wagon") || t.id.equals("suv") || t.id.equals("compact") || t.id.equals("flink") || t.id.equals("grat");
                // Schräge von Frontscheibe und Heckscheibe, Gefälle der Haube
                float ws = switch (t.id) { case "grat" -> .12f; case "suv" -> .34f; case "flink" -> .3f; case "compact" -> .4f; case "sports" -> .6f; case "supercar", "keil" -> .72f; case "luxury" -> .5f; default -> .46f; }, rs = switch (t.id) { case "grat" -> .04f; case "suv", "wagon", "flink" -> .16f; case "compact" -> .24f; case "sports" -> .7f; case "supercar", "keil" -> .85f; case "luxury" -> .5f; default -> .42f; };
                float drop = t.id.equals(VehicleType.AGENT) || t.id.equals(VehicleType.SUPER) || t.id.equals("grat") ? 0 : t.id.equals("supercar") || t.id.equals("keil") ? .15f : t.id.equals("sports") || offen ? .12f : t.id.equals("suv") ? .06f : .085f;
                zh = cz + cl / 2 + ws / 2; zt = schraeg ? -L / 2 + (t.id.equals("suv") || t.id.equals("grat") ? .16f : .1f) : Math.max(-L / 2 + .06f, cz - cl / 2 - rs / 2); /* Kombi und Kleinwagen haben kein Stufenheck */ hTop = top; hAb = zh; hDrop = drop; hVorn = L / 2 - .05f; float y1 = y0 + bh * .68f, dach = top + ch, rv = zh - .02f - ws, rh = zt + rs, rz = (rv + rh) / 2, rl = rv - rh;
                s.box(paint, 0, (y0 + y1) / 2, 0, W, y1 - y0, L); float a5 = W / 2 - .05f, a7 = W / 2 - .08f, hv = top - drop;
                s.stumpf(paint, 0, y1, (zh - L / 2) / 2, W, top - y1, zh + L / 2, .05f, 0, .05f); // Schulter
                s.form(paint, -W / 2, y1, zh, W / 2, y1, zh, W / 2, y1, L / 2, -W / 2, y1, L / 2, -a5, top, zh, a5, top, zh, a7, hv, hVorn, -a7, hv, hVorn); // Haube
                auf(s, dark, 0, W * .88f, zh + .02f, zh + .05f, .003f, .01f); if (zt > -L / 2 + .3f) auf(s, dark, 0, W * .84f, zt - .06f, zt - .035f, .003f, .01f);
                if (!t.stripe && klasse < 3) auf(s, paint, 0, W * .5f, zh + .12f, L / 2 - .3f, 0, .028f);
                if (offen) {
                    s.form(glass, -cw / 2, top, zh - .1f, cw / 2, top, zh - .1f, cw / 2, top, zh - .05f, -cw / 2, top, zh - .05f, -cw * .45f, dach - .06f, zh - .46f, cw * .45f, dach - .06f, zh - .46f, cw * .45f, dach - .06f, zh - .41f, -cw * .45f, dach - .06f, zh - .41f);
                    s.balken(chrome, cw / 2, top, zh - .075f, cw * .45f, dach - .04f, zh - .435f, .05f, .07f); s.box(chrome, 0, dach - .04f, zh - .435f, cw * .92f, .05f, .07f);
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
            } else s.box(dark, 0, bumpY, -L / 2f - 0.03f, W + 0.02f, bumpH, 0.14f);
            if (mirrorY > 0) for (int sx = -1; sx <= 1; sx += 2) {
                s.box(paint, sx * mirrorX, mirrorY, mirrorZ, 0.14f, 0.1f, 0.2f);
                s.box(dark, sx * (mirrorX - 0.05f), mirrorY - 0.03f, mirrorZ - 0.02f, 0.08f, 0.04f, 0.05f);
            }
            s.box(plate, 0, bumpY + 0.02f, frontZ + 0.115f, 0.44f, 0.12f, 0.02f);
            s.box(plateY, 0, bumpY + 0.02f, -L / 2f - 0.115f, 0.44f, 0.12f, 0.02f);
            // Scheinwerfer / Ruecklichter (Material mit Emissive, nachts hell)
            Material orange = mat("orange", 1f, .55f, .1f); boolean schmal = sportlich || t.id.equals(VehicleType.SUPER), klein = t.id.equals("compact") || t.id.equals("flink"); float lh = schmal ? .08f : .16f;
            s.paar(t.id.equals("luxury") ? chrome : dark, W * .345f, lightY, frontZ + .003f, W * .27f, lh + .05f, .03f);
            if (schmal) s.paar(light, W * .35f, lightY, frontZ + .018f, W * .24f, lh, .03f); else if (klein) s.paar(light, W * .345f, lightY, frontZ + .018f, .19f, .19f, .03f); else { s.paar(light, W * .4f, lightY, frontZ + .018f, W * .105f, lh, .03f); s.paar(light, W * .28f, lightY, frontZ + .018f, W * .105f, lh, .03f); }
            if (!schmal) s.paar(orange, W * .468f, lightY, frontZ + .012f, W * .032f, lh * .8f, .03f);
            s.paar(dark, W * .345f, heckY, -L / 2f - .003f, W * .27f, .18f, .03f); s.paar(tail, W * .375f, heckY, -L / 2f - .018f, W * .17f, .13f, .03f); s.paar(plate, W * .262f, heckY, -L / 2f - .016f, W * .045f, .1f, .03f); if (!schmal) s.paar(orange, W * .232f, heckY, -L / 2f - .016f, W * .02f, .1f, .03f);
        } else {
            s.box(light, 0, y0 + 0.62f, L * 0.4f, 0.16f, 0.14f, 0.05f);
            s.box(tail, 0, y0 + 0.45f, -L * 0.48f, 0.16f, 0.1f, 0.05f);
            s.box(plateY, 0, y0 + 0.36f, -L * 0.5f - 0.02f, 0.2f, 0.12f, 0.02f);
        }
        s.build(mb, "shell");
        // Blaulicht (eigene Nodes, blinken)
        if (t.siren && !bike) {
            float by = t.style == VehicleType.STYLE_CAR ? top + ch + 0.12f
                    : t.style == VehicleType.STYLE_TRUCK ? y0 + 0.3f + bh + ch * 0.9f + 0.3f : top + ch + 0.12f;
            float bz = t.style == VehicleType.STYLE_CAR ? L * t.cabinShift : t.style == VehicleType.STYLE_TRUCK ? L * 0.37f : L * 0.2f;
            if (t.style == VehicleType.STYLE_TRUCK) by = y0 + (bh + 0.55f) + 0.2f;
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
        return mb.end();
    }
}
