package ch.blockcity.missions;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityGenerator;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Character;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/**
 * Einfache Fahr-KI für Missionsautos: fährt von Kreuzung zu Kreuzung auf dem Strassenraster.
 * Optional flüchtet sie vor einem Punkt (Verfolgungsjagd).
 */
public class RoadDriver {
    public final Car car;
    /** Zielgeschwindigkeit in m/s. */
    public float cruise = 16f;
    public int gx, gz;      // Ziel-Kreuzung (Zellen)
    private int dirX, dirZ; // aktuelle Fahrrichtung
    private float stuckTimer, reverseTimer;
    private final Vector3 tmp = new Vector3();

    public RoadDriver(Car car) {
        this.car = car;
        int cx = CityMap.cellOf(car.pos.x), cz = CityMap.cellOf(car.pos.z);
        gx = Places.snapGrid(cx);
        gz = Places.snapGrid(cz);
        dirX = Math.round(MathUtils.sin(car.yaw));
        dirZ = Math.round(MathUtils.cos(car.yaw));
        if (dirX != 0 && dirZ != 0) dirZ = 0;
        if (dirX == 0 && dirZ == 0) dirZ = 1;
        // Erste Kreuzung in Fahrtrichtung voraus
        gx = Places.snapGrid(cx + dirX * 5);
        gz = Places.snapGrid(cz + dirZ * 5);
        if (dirX != 0) gz = Places.snapGrid(cz); else gx = Places.snapGrid(cx);
    }

    /** Setzt einen Fahrer (für Optik), der nicht in world.npcs ist. */
    public static Character makeDriver(GameWorld w, Car car) {
        Character d = new Character();
        d.vehicle = car;
        car.driver = d;
        return d;
    }

    /**
     * Ein Fahrschritt. flee = Position, vor der geflüchtet wird (oder null). speedScale skaliert die Zielgeschwindigkeit.
     */
    public void update(GameWorld w, float dt, Vector3 flee, float speedScale) {
        if (car.dead || car.exploded) { car.updateIdle(w, dt); return; }
        float tx = CityMap.cellCenter(gx), tz = CityMap.cellCenter(gz);
        float dx = tx - car.pos.x, dz = tz - car.pos.z;
        float d2 = dx * dx + dz * dz;
        if (d2 < 7f * 7f) {
            chooseNext(w, flee);
            tx = CityMap.cellCenter(gx); tz = CityMap.cellCenter(gz);
            dx = tx - car.pos.x; dz = tz - car.pos.z;
        }
        float desired = MathUtils.atan2(dx, dz);
        float diff = desired - car.yaw;
        while (diff > MathUtils.PI) diff -= MathUtils.PI2;
        while (diff < -MathUtils.PI) diff += MathUtils.PI2;
        float steer = MathUtils.clamp(-diff * 2.2f, -1f, 1f);
        float target = cruise * speedScale * (Math.abs(diff) > 0.6f ? 0.45f : 1f);
        float throttle = car.speed < target ? 1f : (car.speed > target + 3 ? -0.6f : 0.1f);
        // Festgefahren? kurz rückwärts
        if (Math.abs(car.speed) < 1.2f && throttle > 0) stuckTimer += dt; else stuckTimer = 0;
        if (stuckTimer > 1.2f) { reverseTimer = 1.0f; stuckTimer = 0; }
        if (reverseTimer > 0) {
            reverseTimer -= dt;
            car.drive(w, -1f, -steer, false, dt);
            return;
        }
        car.drive(w, throttle, steer, false, dt);
    }

    private void chooseNext(GameWorld w, Vector3 flee) {
        CityMap city = w.city;
        int b = CityGenerator.BLOCK;
        int bestX = 0, bestZ = 0;
        float bestScore = -1e9f;
        int[] dxs = {1, -1, 0, 0}, dzs = {0, 0, 1, -1};
        for (int i = 0; i < 4; i++) {
            int ddx = dxs[i], ddz = dzs[i];
            if (!Places.segmentOpen(city, gx, gz, ddx, ddz)) continue;
            float score = w.rnd.nextFloat() * 2f;
            if (ddx == -dirX && ddz == -dirZ) score -= 6f; // keine Wende, ausser Sackgasse
            if (ddx == dirX && ddz == dirZ) score += 1f;
            if (flee != null) {
                float nx = CityMap.cellCenter(gx + ddx * b), nz = CityMap.cellCenter(gz + ddz * b);
                float dNow = Places.dist2d(flee, CityMap.cellCenter(gx), CityMap.cellCenter(gz));
                float dNext = Places.dist2d(flee, nx, nz);
                score += (dNext - dNow) / 20f;
            }
            if (score > bestScore) { bestScore = score; bestX = ddx; bestZ = ddz; }
        }
        if (bestScore < -1e8f) { // keine offene Strasse: umdrehen
            bestX = -dirX; bestZ = -dirZ;
        }
        dirX = bestX; dirZ = bestZ;
        gx += dirX * b; gz += dirZ * b;
    }
}
