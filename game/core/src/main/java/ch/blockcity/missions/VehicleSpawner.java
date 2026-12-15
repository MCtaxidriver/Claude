package ch.blockcity.missions;

import ch.blockcity.GameWorld;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.vehicles.VehicleFactory;
import com.badlogic.gdx.graphics.Color;

/**
 * Erzeugt Fahrzeuge für Missionen und Shops (über VehicleFactory).
 * Arten: "car", "sport", "van", "taxi", "armored", "pickup", oder direkt eine VehicleType-ID.
 */
public final class VehicleSpawner {
    private VehicleSpawner() {}

    public static Car spawnCar(GameWorld w, String kind, float x, float z, float yaw, Color paint) {
        String id;
        switch (kind) {
            case "car": id = "sedan"; break;
            case "sport": id = "sports"; break;
            case "armored": id = "van"; break;
            default: id = kind; break;
        }
        Car c = VehicleFactory.create(w, id, x, z, yaw, paint);
        if (kind.equals("armored")) {
            c.displayName = "Geldtransporter";
            c.maxHealth = c.health = 320f;
            c.maxSpeed = Math.min(c.maxSpeed, 24f);
        }
        return c;
    }

    public static boolean isType(Vehicle v, String id) {
        return v instanceof Car && ((Car) v).type != null && ((Car) v).type.id.equals(id);
    }

    public static boolean isTaxi(Vehicle v) { return isType(v, "taxi"); }
    public static boolean isAmbulance(Vehicle v) { return isType(v, "ambulance"); }
    public static boolean isVan(Vehicle v) { return isType(v, "van") || isType(v, "pickup") || isType(v, "truck"); }
}
