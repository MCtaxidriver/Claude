package ch.blockcity.missions;

import ch.blockcity.GameWorld;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Vehicle;
import com.badlogic.gdx.graphics.Color;

/**
 * Erzeugt Fahrzeuge für Missionen und Shops. Nutzt die Basisklasse Car mit angepassten Werten.
 * Arten: "car", "sport", "van", "taxi", "armored", "pickup".
 */
public final class VehicleSpawner {
    private VehicleSpawner() {}

    public static Car spawnCar(GameWorld w, String kind, float x, float z, float yaw, Color paint) {
        Car c = new Car();
        switch (kind) {
            case "sport": c.maxSpeed = 50f; c.accel = 20f; c.turnRate = 2.5f; c.displayName = "Sportwagen"; c.price = 45000; break;
            case "van": c.maxSpeed = 30f; c.accel = 10f; c.turnRate = 1.9f; c.displayName = "Lieferwagen"; c.price = 12000; c.maxHealth = c.health = 160; break;
            case "taxi": c.displayName = "Taxi"; c.price = 9000; break;
            case "armored": c.maxSpeed = 24f; c.accel = 8f; c.turnRate = 1.6f; c.displayName = "Geldtransporter"; c.price = 80000;
                c.maxHealth = c.health = 260; break;
            case "pickup": c.maxSpeed = 34f; c.accel = 13f; c.displayName = "Pick-up"; c.price = 15000; c.maxHealth = c.health = 140; break;
            default: break;
        }
        c.initModel(w, paint);
        c.pos.set(x, w.groundHeight(x, z, 0), z);
        c.yaw = yaw;
        w.vehicles.add(c);
        return c;
    }

    public static boolean isTaxi(Vehicle v) { return v != null && v.displayName != null && v.displayName.toLowerCase().contains("taxi"); }

    public static boolean isAmbulance(Vehicle v) {
        if (v == null || v.displayName == null) return false;
        String n = v.displayName.toLowerCase();
        return n.contains("ambulanz") || n.contains("kranken") || n.contains("rettung");
    }

    public static boolean isScooter(Vehicle v) {
        if (v == null || v.displayName == null) return false;
        String n = v.displayName.toLowerCase();
        return n.contains("roller") || n.contains("scooter") || n.contains("töff") || n.contains("moped") || n.contains("pizza");
    }
}
