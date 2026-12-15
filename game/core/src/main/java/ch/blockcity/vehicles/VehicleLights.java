package ch.blockcity.vehicles;

import com.badlogic.gdx.math.MathUtils;

/** Nacht-Faktor (0 Tag .. 1 Nacht) aus der Tageszeit, gleiche Kurve wie WorldRenderer.applyDayNight. */
public final class VehicleLights {
    private VehicleLights() {}

    public static float night(float hour) {
        float e = MathUtils.sin((hour - 6f) / 12f * MathUtils.PI);
        float t = MathUtils.clamp(e / 0.4f, 0f, 1f);
        return 1f - t * t * (3f - 2f * t);
    }
}
