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
        float wxo = W / 2f - 0.14f, wf = L * 0.32f, wr = -L * 0.32f;
        if (t.style == VehicleType.STYLE_TRUCK || t.style == VehicleType.STYLE_BUS) { wf = L * 0.34f; wr = -L * 0.3f; }
        float ww = bike ? 0.16f : Math.max(0.3f, R * 0.7f);
        if (bike) {
            toeffrad(mb, "wheel0", tire, paint, chrome, R, L * 0.36f, ww);
            toeffrad(mb, "wheel2", tire, paint, chrome, R, -L * 0.36f, ww);
        } else {
            box(mb, "wheel0", tire, -wxo, R, wf, ww, R * 2, R * 2);
            box(mb, "wheel1", tire, wxo, R, wf, ww, R * 2, R * 2);
            box(mb, "wheel2", tire, -wxo, R, wr, ww, R * 2, R * 2);
            box(mb, "wheel3", tire, wxo, R, wr, ww, R * 2, R * 2);
            if (t.style != VehicleType.STYLE_TRUCK) { // Radkaesten
                float[] wz = {wf, wr};
                for (float z : wz) for (int sx = -1; sx <= 1; sx += 2)
                    s.box(dark, sx * (W / 2f + 0.004f), R + 0.02f, z, 0.02f, R * 2.05f, R * 2.3f);
            }
        }

        { // Fern-Raeder: ein einziger Part statt 4 (nur bei weit entfernten Autos sichtbar, siehe Car.syncInstance)
            mb.node().id = "wheelsFar";
            MeshPartBuilder fb = mb.part("wheelsFar", GL20.GL_TRIANGLES, Models.ATTR, tire);
            if (bike) {
                BoxShapeBuilder.build(fb, 0, R, L * 0.36f, ww, R * 2, R * 2);
                BoxShapeBuilder.build(fb, 0, R, -L * 0.36f, ww, R * 2, R * 2);
            } else {
                BoxShapeBuilder.build(fb, -wxo, R, wf, ww, R * 2, R * 2);
                BoxShapeBuilder.build(fb, wxo, R, wf, ww, R * 2, R * 2);
                BoxShapeBuilder.build(fb, -wxo, R, wr, ww, R * 2, R * 2);
                BoxShapeBuilder.build(fb, wxo, R, wr, ww, R * 2, R * 2);
            }
        }
        float mirrorZ = L * 0.1f, mirrorY = top + 0.2f, mirrorX = W / 2f + 0.1f;
        float bumpY = y0 + Math.min(bh * 0.2f, 0.25f), bumpH = Math.max(0.2f, bh * 0.32f);
        float frontZ = L / 2f, lightY = y0 + bh * 0.55f;
        switch (t.style) {
            case VehicleType.STYLE_PICKUP: {
                s.box(paint, 0, y0 + bh / 2f, 0, W, bh, L);
                float cl = L * 0.34f, cz = L * 0.17f;
                s.box(glass, 0, top + ch * 0.5f, cz, W * 0.88f, ch, cl);
                s.box(paint, 0, top + ch + 0.03f, cz, W * 0.88f, 0.07f, cl * 0.92f);
                s.box(paint, -W / 2f + 0.05f, top + 0.15f, -L * 0.18f, 0.1f, 0.3f, L * 0.6f);
                s.box(paint, W / 2f - 0.05f, top + 0.15f, -L * 0.18f, 0.1f, 0.3f, L * 0.6f);
                s.box(paint, 0, top + 0.15f, -L / 2f + 0.05f, W, 0.3f, 0.1f);
                s.box(paint, 0, top + 0.15f, cz - cl / 2f - 0.05f, W, 0.3f, 0.1f);
                s.box(dark, 0, top + 0.02f, -L * 0.18f, W - 0.2f, 0.03f, L * 0.58f); // Ladeflaeche
                for (int sx = -1; sx <= 1; sx += 2) { // Pfosten der Kabine
                    s.box(paint, sx * W * 0.44f, top + ch * 0.5f, cz + cl / 2f - 0.04f, 0.06f, ch, 0.08f);
                    s.box(paint, sx * W * 0.44f, top + ch * 0.5f, cz - cl / 2f + 0.04f, 0.06f, ch, 0.08f);
                }
                s.box(dark, 0, top + ch + 0.12f, cz - cl * 0.3f, W * 0.7f, 0.06f, 0.1f); // Rollbuegel-Lichtleiste
                mirrorZ = cz + cl / 2f; mirrorY = top + ch * 0.35f;
                s.box(dark, 0, y0 + bh * 0.45f, frontZ + 0.01f, W * 0.5f, bh * 0.3f, 0.05f);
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
                s.box(glass, 0, top + ch * 0.31f, L * 0.28f, W * 0.9f, ch * 0.62f, L * 0.2f);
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
                mirrorZ = L * 0.36f; mirrorY = top + ch * 0.35f; mirrorX = W / 2f + 0.12f;
                break;
            }
            case VehicleType.STYLE_TRUCK: {
                s.box(dark, 0, y0 + 0.12f, 0, W * 0.8f, 0.3f, L);
                float cz = L * 0.37f, cl = L * 0.26f;
                float cabTop = y0 + bh + 0.65f;
                s.box(paint, 0, y0 + (bh + 0.55f) / 2f + 0.1f, cz, W, bh + 0.55f, cl);
                s.box(glass, 0, top + 0.3f, cz + 0.05f, W + 0.02f, 0.5f, cl * 0.6f);
                s.box(paint, 0, cabTop - 0.03f, cz + cl * 0.3f, W + 0.04f, 0.06f, 0.25f); // Sonnenblende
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
                s.box(accent, 0, y0 + bh + 0.1f, -L * 0.15f, W * 0.6f, 0.2f, L * 0.3f);
                s.box(glass, 0, y0 + bh * 0.6f, L / 2f + 0.01f, W * 0.9f, bh * 0.42f, 0.04f);
                for (int i = 0; i < 6; i++)
                    for (int sx = -1; sx <= 1; sx += 2) s.box(paint, sx * (W / 2f + 0.02f), y0 + bh * 0.62f, -L * 0.4f + i * L * 0.16f, 0.03f, bh * 0.38f, 0.1f);
                s.box(dark, -W / 2f - 0.02f, y0 + bh * 0.4f, L * 0.3f, 0.04f, bh * 0.72f, 1.0f);
                s.box(dark, -W / 2f - 0.02f, y0 + bh * 0.4f, -L * 0.1f, 0.04f, bh * 0.72f, 1.0f);
                s.box(sign, 0, y0 + bh * 0.92f, L / 2f + 0.03f, W * 0.7f, 0.22f, 0.04f);
                s.box(dark, 0, y0 + bh * 0.2f, frontZ + 0.01f, W * 0.8f, bh * 0.12f, 0.05f);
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
                s.box(paint, 0, y0 + bh / 2f, 0, W, bh, L);
                float cl = L * t.cabinLen, cz = L * t.cabinShift;
                float cw = W * 0.86f;
                boolean offen=t.id.equals("brise");
                if (offen) {
                    s.box(glass,0,top+ch*.5f,cz+cl*.48f,cw,ch,.09f);
                    s.box(chrome,0,top+ch,cz+cl*.48f,cw,.06f,.13f);
                    s.box(dark,0,top+.02f,cz,cw,.06f,cl*.9f);
                    s.paar(cargo,W*.21f,top+.24f,cz-.27f,.48f,.48f,.19f);
                    s.paar(dark,W*.21f,top+.47f,cz-.3f,.29f,.22f,.2f);
                } else {
                    s.box(glass,0,top+ch*.5f,cz,cw,ch,cl);
                    s.box(t.id.equals("flink")?accent:paint,0,top+ch+.045f,cz,cw+.04f,.1f,cl);
                    s.paar(paint,cw*.5f,top+ch*.5f,cz-cl*.5f+.06f,.08f,ch,.15f);
                    s.paar(dark,cw*.5f,top+ch*.5f,cz,.055f,ch,.09f);
                    s.paar(chrome,cw*.5f,top+.035f,cz,.04f,.065f,cl*.97f);
                }
                s.paar(paint,cw*.5f,top+ch*.5f,cz+cl*.5f-.05f,.08f,ch,.12f);
                if (t.id.equals("suv") || t.id.equals("wagon") || t.id.equals("grat"))
                    s.paar(dark,W*.36f,top+ch+.15f,cz,.06f,.11f,cl*.84f);
                if (t.id.equals("grat")) {
                    s.box(dark,0,top+ch+.23f,cz,W*.79f,.09f,cl*.78f);
                    s.box(cargo,0,top+ch+.39f,cz-.42f,W*.68f,.26f,cl*.37f);
                    s.box(tire,0,top,-L*.5f-.12f,.81f,.81f,.26f);
                    s.box(chrome,0,top,-L*.5f-.26f,.42f,.42f,.04f);
                    s.paar(light,.38f,top+ch+.34f,cz+cl*.38f,.44f,.16f,.14f);
                }
                if (t.id.equals("keil")) {
                    for (int i=0;i<3;i++) {
                        s.box(dark,0,top+.29f-i*.09f,cz-cl*.5f-.11f-i*.2f,cw-.06f,.12f,.28f);
                        s.box(glass,0,top+.11f+i*.11f,cz+cl*.5f+.37f-i*.15f,cw,.19f,.19f);
                    }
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
                if (t.stripe && !t.police && !t.id.equals("ambulance")) s.box(accent, 0, top + 0.012f, 0, W * 0.3f, 0.02f, L * 0.98f);
                if (t.police) {
                    s.box(accent, -W / 2f - 0.006f, y0 + bh * 0.5f, 0, 0.02f, bh * 0.4f, L * 0.82f);
                    s.box(accent, W / 2f + 0.006f, y0 + bh * 0.5f, 0, 0.02f, bh * 0.4f, L * 0.82f);
                    s.box(accent, 0, top + 0.012f, L * 0.3f, W * 0.9f, 0.02f, 0.5f); // Haube blau
                }
                boolean lux = t.id.equals("luxury");
                s.box(lux ? chrome : dark, 0, y0 + bh * 0.42f, frontZ + 0.01f, W * (lux ? 0.42f : 0.5f), bh * 0.28f, 0.05f); // Kuehlergrill
                s.box(dark, W * 0.3f, y0 + 0.08f, -L / 2f - 0.06f, 0.1f, 0.08f, 0.14f); // Auspuff
                // Ausstattung nach Preisklasse: je teurer, desto mehr Details
                if (!t.police && t.siren == false) {
                    int tier = t.price >= 120000 ? 3 : t.price >= 60000 ? 2 : t.price >= 25000 ? 1 : 0;
                    if (tier >= 1) {
                        float[] wzf = {wf, wr};
                        for (float z : wzf) for (int sx = -1; sx <= 1; sx += 2) // breite Kotflügel
                            s.box(paint, sx * (W / 2f + 0.05f), y0 + bh * 0.42f, z, 0.1f, bh * 0.8f, R * 2.5f);
                        for (int sx = -1; sx <= 1; sx += 2) { // Chrom-Fensterrahmen

                            if (!offen) s.box(chrome, sx * (cw / 2f + 0.01f), top + ch - 0.02f, cz, 0.03f, 0.04f, cl * 0.9f);
                        }
                        for (int sx = -1; sx <= 1; sx += 2) s.box(dark, sx * (W / 2f + 0.01f), y0 + 0.06f, 0, 0.05f, 0.12f, L * 0.42f); // Seitenschweller
                        s.box(chrome, -W * 0.3f, y0 + 0.08f, -L / 2f - 0.06f, 0.1f, 0.08f, 0.14f); // Doppelauspuff
                    }
                    if (tier >= 2) {
                        Material neon = emissiveMat("neon" + tier, tier == 3 ? 1f : 0.2f, tier == 3 ? 0.25f : 0.85f, 1f);
                        for (int sx = -1; sx <= 1; sx += 2) s.box(neon, sx * (W / 2f - 0.1f), 0.1f, 0, 0.08f, 0.04f, L * 0.7f); // Unterbodenbeleuchtung
                        s.box(chrome, 0, top + 0.01f, frontZ - 0.25f, W * 0.7f, 0.03f, 0.05f); // Chromleiste
                    }
                    boolean luxT = t.id.equals("luxury"), sporty = t.id.equals("sports") || t.id.equals("supercar");
                    if (luxT) { // Zweifarbig, Chromstossstangen, Kühlerfigur
                        for (int sx = -1; sx <= 1; sx += 2) s.box(dark, sx * (W / 2f + 0.012f), y0 + bh * 0.2f, 0, 0.02f, bh * 0.4f, L * 0.9f);
                        for (int sx = -1; sx <= 1; sx += 2) s.box(chrome, sx * (W / 2f + 0.015f), y0 + bh * 0.42f, 0, 0.02f, 0.05f, L * 0.9f);
                        s.box(chrome, 0, y0 + bh * 0.12f, frontZ + 0.06f, W + 0.04f, 0.14f, 0.12f);
                        s.box(chrome, 0, y0 + bh * 0.12f, -L / 2f - 0.06f, W + 0.04f, 0.14f, 0.12f);
                        s.box(chrome, 0, top + 0.12f, frontZ - 0.15f, 0.08f, 0.22f, 0.12f);
                        s.box(chrome, 0, top + 0.015f, L * 0.2f, 0.06f, 0.02f, L * 0.4f);
                    }
                    if (sporty) { // Hutze, Diffusor, Seitenstreifen, Vierrohr-Auspuff
                        s.box(dark, 0, top + 0.06f, frontZ - L * 0.16f, W * 0.34f, 0.12f, L * 0.16f);
                        s.box(dark, 0, y0 + 0.02f, -L / 2f - 0.08f, W * 0.8f, 0.12f, 0.18f);
                        for (int i = -1; i <= 1; i++) s.box(dark, i * W * 0.22f, y0 + 0.1f, -L / 2f - 0.12f, 0.04f, 0.16f, 0.2f);
                        for (int sx = -1; sx <= 1; sx += 2) s.box(accent, sx * (W / 2f + 0.012f), y0 + bh * 0.55f, 0, 0.02f, 0.08f, L * 0.85f);
                        for (int sx = -1; sx <= 1; sx += 2) { s.box(chrome, sx * W * 0.12f, y0 + 0.1f, -L / 2f - 0.1f, 0.09f, 0.09f, 0.12f); s.box(chrome, sx * W * 0.22f, y0 + 0.1f, -L / 2f - 0.1f, 0.09f, 0.09f, 0.12f); }
                    }
                    if (tier >= 3) {
                        s.box(accent, -W * 0.13f, top + 0.014f, 0, W * 0.1f, 0.02f, L * 0.98f); // Doppelstreifen
                        s.box(accent, W * 0.13f, top + 0.014f, 0, W * 0.1f, 0.02f, L * 0.98f);
                        s.box(tail, 0, lightY, -L / 2f - 0.012f, W * 0.4f, 0.05f, 0.04f); // Leuchtband hinten
                    }
                }
                if (t.taxiSign || t.id.equals("taxi")) { // Schachbrett-Streifen
                    s.box(dark, 0, y0 + bh * 0.55f, 0, W + 0.01f, 0.07f, L * 0.55f);
                }
                mirrorZ = cz + cl / 2f - 0.02f; mirrorY = top + 0.14f; mirrorX = cw / 2f + 0.1f;
                break;
            }
        }
        if (t.taxiSign) s.box(sign, 0, top + ch + 0.2f, L * t.cabinShift, 0.55f, 0.18f, 0.28f);
        if (!bike) {
            float rand=wxo+ww*.5f+.012f;
            for (float z : new float[]{wf,wr}) {
                s.paar(chrome,rand,R,z,.04f,R*1.18f,R*1.18f);
                s.paar(dark,rand+.024f,R,z,.018f,R*.58f,R*.58f);
            }
            s.paar(chrome,mirrorX,mirrorY,mirrorZ-.106f,.145f,.095f,.022f);
            s.paar(dark,mirrorX-.14f,mirrorY-.035f,mirrorZ,.3f,.06f,.09f);
            if (t.style==VehicleType.STYLE_CAR) {
                s.paar(light,W*.437f,lightY-.04f,frontZ+.015f,.05f,.23f,.055f);
                s.box(chrome,0,bumpY-.05f,frontZ+.103f,W*.82f,.034f,.025f);
            }
            // Stossstangen, Spiegel, Kennzeichen
            boolean truckLike = t.style == VehicleType.STYLE_TRUCK;
            if (!truckLike) {
                s.box(dark, 0, bumpY, frontZ + 0.03f, W + 0.02f, bumpH, 0.14f);
            }
            s.box(dark, 0, bumpY, -L / 2f - 0.03f, W + 0.02f, bumpH, 0.14f);
            if (mirrorY > 0) for (int sx = -1; sx <= 1; sx += 2) {
                s.box(paint, sx * mirrorX, mirrorY, mirrorZ, 0.14f, 0.1f, 0.2f);
                s.box(dark, sx * (mirrorX - 0.05f), mirrorY - 0.03f, mirrorZ - 0.02f, 0.08f, 0.04f, 0.05f);
            }
            s.box(plate, 0, bumpY + 0.02f, frontZ + 0.115f, 0.44f, 0.12f, 0.02f);
            s.box(plateY, 0, bumpY + 0.02f, -L / 2f - 0.115f, 0.44f, 0.12f, 0.02f);
            // Scheinwerfer / Ruecklichter (Material mit Emissive, nachts hell)
            s.box(light, -W * 0.33f, lightY, frontZ + 0.01f, W * 0.22f, 0.16f, 0.05f);
            s.box(light, W * 0.33f, lightY, frontZ + 0.01f, W * 0.22f, 0.16f, 0.05f);
            s.box(tail, -W * 0.33f, lightY, -L / 2f - 0.01f, W * 0.22f, 0.14f, 0.05f);
            s.box(tail, W * 0.33f, lightY, -L / 2f - 0.01f, W * 0.22f, 0.14f, 0.05f);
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
