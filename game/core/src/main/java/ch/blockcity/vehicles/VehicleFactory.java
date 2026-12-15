package ch.blockcity.vehicles;

import ch.blockcity.GameWorld;
import ch.blockcity.entity.Car;
import ch.blockcity.render.Models;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.math.MathUtils;

/**
 * Erzeugt Fahrzeuge aus {@link VehicleType}. IDs: compact, sedan, wagon, sports, supercar, luxury, suv, pickup,
 * van, truck, bus, taxi, police, ambulance, firetruck, motorbike.
 * {@code create} fügt das Auto bereits zu {@code world.vehicles} hinzu.
 */
public final class VehicleFactory {
    private VehicleFactory() {}

    /** Auto mit zufälliger Lackfarbe aus dem Typ. */
    public static Car create(GameWorld w, String typeId, float x, float z, float yaw) {
        return create(w, typeId, x, z, yaw, null);
    }

    /** Auto mit bestimmter Lackfarbe (null = zufällig). Wird zu w.vehicles hinzugefügt. */
    public static Car create(GameWorld w, String typeId, float x, float z, float yaw, Color paint) {
        VehicleType t = VehicleType.get(typeId);
        if (t == null) t = VehicleType.get("sedan");
        Car c = new Car();
        c.world = w;
        c.type = t;
        c.modelName = t.modelName();
        ensureModel(w, t);
        if (paint == null) paint = t.randomPaint(w.rnd);
        c.initModel(w, paint);
        c.displayName = t.displayName;
        c.price = t.price;
        c.maxSpeed = t.maxSpeed;
        c.accel = t.accel;
        c.brakeDecel = t.brake;
        c.grip = t.grip;
        c.turnRate = t.turnRate;
        c.mass = t.mass;
        c.maxHealth = c.health = t.health;
        c.length = t.length;
        c.width = t.width;
        c.wheelRadius = t.wheelR;
        c.police = t.police;
        c.radius = MathUtils.clamp(Math.max(t.width * 0.5f + 0.15f, t.length * 0.26f), 0.8f, 2.2f);
        c.pos.set(x, w.groundHeight(x, z, 0f), z);
        c.yaw = yaw;
        w.vehicles.add(c);
        return c;
    }

    /** Registriert das Modell des Typs in world.models (einmalig). */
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

    private static Model build(Models M, VehicleType t) {
        ModelBuilder mb = M.builder();
        Material paint = mat("paint", 0.8f, 0.1f, 0.1f);
        Material glass = mat("glass", 0.13f, 0.18f, 0.25f);
        Material tire = mat("tire", 0.07f, 0.07f, 0.07f);
        Material light = mat("light", 1f, 0.95f, 0.7f);
        Material tail = mat("tail", 0.8f, 0.05f, 0.05f);
        Color ac = t.accent != null ? t.accent : new Color(0.9f, 0.9f, 0.9f, 1f);
        Material accent = Models.mat("accent", ac);
        Material cargo = Models.mat("cargo", t.id.equals("firetruck") ? new Color(t.paints[0]) : new Color(0.88f, 0.88f, 0.86f, 1f));
        Material dark = mat("dark", 0.1f, 0.1f, 0.11f);
        Material smoke = mat("smoke", 0.13f, 0.13f, 0.13f);
        Material flame = mat("flame", 1f, 0.5f, 0.06f);
        Material barRm = mat("barRm", 1f, 0.1f, 0.08f);
        Material barBm = mat("barBm", 0.15f, 0.3f, 1f);
        Material sign = mat("sign", 1f, 0.95f, 0.6f);

        float L = t.length, W = t.width, R = t.wheelR, y0 = R, bh = t.bodyH, ch = t.cabinH;
        float top = y0 + bh;
        mb.begin();
        boolean bike = t.style == VehicleType.STYLE_BIKE;
        // Räder
        float wxo = W / 2f - 0.14f, wf = L * 0.32f, wr = -L * 0.32f;
        if (t.style == VehicleType.STYLE_TRUCK || t.style == VehicleType.STYLE_BUS) { wf = L * 0.34f; wr = -L * 0.3f; }
        float ww = bike ? 0.16f : Math.max(0.3f, R * 0.7f);
        if (bike) {
            box(mb, "wheel0", tire, 0, R, L * 0.36f, ww, R * 2, R * 2);
            box(mb, "wheel2", tire, 0, R, -L * 0.36f, ww, R * 2, R * 2);
        } else {
            box(mb, "wheel0", tire, -wxo, R, wf, ww, R * 2, R * 2);
            box(mb, "wheel1", tire, wxo, R, wf, ww, R * 2, R * 2);
            box(mb, "wheel2", tire, -wxo, R, wr, ww, R * 2, R * 2);
            box(mb, "wheel3", tire, wxo, R, wr, ww, R * 2, R * 2);
        }

        switch (t.style) {
            case VehicleType.STYLE_PICKUP: {
                box(mb, "body", paint, 0, y0 + bh / 2f, 0, W, bh, L);
                float cl = L * 0.34f, cz = L * 0.17f;
                box(mb, "cabin", glass, 0, top + ch * 0.5f, cz, W * 0.88f, ch, cl);
                box(mb, "roof", paint, 0, top + ch + 0.03f, cz, W * 0.88f, 0.07f, cl * 0.92f);
                box(mb, "bedL", paint, -W / 2f + 0.05f, top + 0.15f, -L * 0.18f, 0.1f, 0.3f, L * 0.6f);
                box(mb, "bedR", paint, W / 2f - 0.05f, top + 0.15f, -L * 0.18f, 0.1f, 0.3f, L * 0.6f);
                box(mb, "bedB", paint, 0, top + 0.15f, -L / 2f + 0.05f, W, 0.3f, 0.1f);
                box(mb, "bedF", paint, 0, top + 0.15f, cz - cl / 2f - 0.05f, W, 0.3f, 0.1f);
                break;
            }
            case VehicleType.STYLE_VAN: {
                box(mb, "body", paint, 0, y0 + bh / 2f, 0, W, bh, L);
                box(mb, "box", paint, 0, top + ch * 0.5f, -L * 0.16f, W * 0.98f, ch, L * 0.68f);
                box(mb, "cabin", glass, 0, top + ch * 0.31f, L * 0.28f, W * 0.9f, ch * 0.62f, L * 0.2f);
                if (t.stripe) box(mb, "band", accent, 0, top + ch * 0.35f, -L * 0.16f, W * 0.98f + 0.03f, 0.22f, L * 0.68f);
                break;
            }
            case VehicleType.STYLE_TRUCK: {
                box(mb, "body", dark, 0, y0 + 0.12f, 0, W * 0.8f, 0.3f, L);
                float cz = L * 0.37f, cl = L * 0.26f;
                box(mb, "cab", paint, 0, y0 + (bh + 0.55f) / 2f + 0.1f, cz, W, bh + 0.55f, cl);
                box(mb, "cabin", glass, 0, top + 0.3f, cz + 0.05f, W + 0.02f, 0.5f, cl * 0.6f);
                box(mb, "cargo", cargo, 0, y0 + 0.3f + (bh + ch * 0.9f) / 2f, -L * 0.16f, W, bh + ch * 0.9f, L * 0.64f);
                if (t.siren) box(mb, "ladder", accent, 0, y0 + 0.3f + bh + ch * 0.9f + 0.08f, -L * 0.16f, 0.5f, 0.12f, L * 0.55f);
                break;
            }
            case VehicleType.STYLE_BUS: {
                box(mb, "body", paint, 0, y0 + bh / 2f, 0, W, bh, L);
                box(mb, "cabin", glass, 0, y0 + bh * 0.62f, 0, W + 0.03f, bh * 0.36f, L * 0.9f);
                box(mb, "band", accent, 0, y0 + bh * 0.28f, 0, W + 0.03f, 0.16f, L);
                box(mb, "roofac", accent, 0, y0 + bh + 0.1f, -L * 0.15f, W * 0.6f, 0.2f, L * 0.3f);
                box(mb, "wshield", glass, 0, y0 + bh * 0.6f, L / 2f + 0.01f, W * 0.9f, bh * 0.42f, 0.04f);
                break;
            }
            case VehicleType.STYLE_BIKE: {
                box(mb, "body", paint, 0, y0 + 0.3f, 0.1f, 0.3f, 0.3f, L * 0.45f);
                box(mb, "seat", dark, 0, y0 + 0.5f, -0.25f, 0.28f, 0.1f, 0.6f);
                box(mb, "fork", dark, 0, y0 + 0.3f, L * 0.36f, 0.08f, 0.7f, 0.08f);
                box(mb, "bar", dark, 0, y0 + 0.7f, L * 0.34f, 0.7f, 0.06f, 0.06f);
                box(mb, "cabin", glass, 0, y0 + 0.65f, L * 0.26f, 0.3f, 0.3f, 0.06f);
                break;
            }
            default: {
                box(mb, "body", paint, 0, y0 + bh / 2f, 0, W, bh, L);
                float cl = L * t.cabinLen, cz = L * t.cabinShift;
                box(mb, "cabin", glass, 0, top + ch / 2f, cz, W * 0.86f, ch, cl);
                box(mb, "roof", paint, 0, top + ch + 0.03f, cz, W * 0.86f, 0.07f, cl * 0.9f);
                if (t.spoiler) {
                    box(mb, "wing", paint, 0, top + 0.45f, -L / 2f + 0.25f, W * 0.92f, 0.06f, 0.45f);
                    box(mb, "wingL", dark, -W * 0.3f, top + 0.22f, -L / 2f + 0.25f, 0.06f, 0.4f, 0.1f);
                    box(mb, "wingR", dark, W * 0.3f, top + 0.22f, -L / 2f + 0.25f, 0.06f, 0.4f, 0.1f);
                }
                if (t.stripe && !t.police) box(mb, "stripe", accent, 0, top + 0.012f, 0, W * 0.3f, 0.02f, L * 0.98f);
                if (t.police) {
                    box(mb, "sideL", accent, -W / 2f - 0.006f, y0 + bh * 0.5f, 0, 0.02f, bh * 0.4f, L * 0.82f);
                    box(mb, "sideR", accent, W / 2f + 0.006f, y0 + bh * 0.5f, 0, 0.02f, bh * 0.4f, L * 0.82f);
                }
                break;
            }
        }
        if (t.taxiSign) box(mb, "sign", sign, 0, top + ch + 0.2f, L * t.cabinShift, 0.55f, 0.18f, 0.28f);
        if (t.siren && !bike) {
            float by = t.style == VehicleType.STYLE_CAR ? top + ch + 0.12f
                    : t.style == VehicleType.STYLE_TRUCK ? y0 + 0.3f + bh + ch * 0.9f + 0.3f : top + ch + 0.12f;
            float bz = t.style == VehicleType.STYLE_CAR ? L * t.cabinShift : t.style == VehicleType.STYLE_TRUCK ? L * 0.37f : L * 0.2f;
            if (t.style == VehicleType.STYLE_TRUCK) by = y0 + (bh + 0.55f) + 0.2f;
            box(mb, "barBase", dark, 0, by - 0.02f, bz, W * 0.5f, 0.06f, 0.3f);
            box(mb, "barR", barRm, -W * 0.13f, by + 0.06f, bz, W * 0.22f, 0.12f, 0.26f);
            box(mb, "barB", barBm, W * 0.13f, by + 0.06f, bz, W * 0.22f, 0.12f, 0.26f);
        }
        // Scheinwerfer / Rücklichter
        if (!bike) {
            float ly = y0 + bh * 0.55f;
            box(mb, "lightL", light, -W * 0.33f, ly, L / 2f + 0.01f, W * 0.22f, 0.16f, 0.05f);
            box(mb, "lightR", light, W * 0.33f, ly, L / 2f + 0.01f, W * 0.22f, 0.16f, 0.05f);
            box(mb, "tailL", tail, -W * 0.33f, ly, -L / 2f - 0.01f, W * 0.22f, 0.14f, 0.05f);
            box(mb, "tailR", tail, W * 0.33f, ly, -L / 2f - 0.01f, W * 0.22f, 0.14f, 0.05f);
        } else {
            box(mb, "lightL", light, 0, y0 + 0.62f, L * 0.4f, 0.16f, 0.14f, 0.05f);
            box(mb, "tailL", tail, 0, y0 + 0.45f, -L * 0.48f, 0.16f, 0.1f, 0.05f);
        }
        // Rauch / Feuer (anfangs unsichtbar)
        for (int i = 0; i < 3; i++) box(mb, "smoke" + i, smoke, 0, top, L * 0.28f, 0.6f, 0.6f, 0.6f);
        for (int i = 0; i < 2; i++) box(mb, "flame" + i, flame, 0, top, 0, 0.5f, 0.5f, 0.5f);
        return mb.end();
    }
}
