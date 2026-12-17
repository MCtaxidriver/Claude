package ch.blockcity.missions;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.city.RoadFollower;
import ch.blockcity.city.RoadNetwork;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Character;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/**
 * Einfache Fahr-KI für Missionsautos: folgt dem Strassengraph (Kurven, Kreuzungen, Brücken) in der rechten Spur.
 * Optional flüchtet sie vor einem Punkt (Verfolgungsjagd).
 */
public class RoadDriver {
    public final Car car;
    /** Zielgeschwindigkeit in m/s. */
    public float cruise = 16f;
    private final RoadFollower fol = new RoadFollower();
    private float stuckTimer, reverseTimer, reattachT;

    public RoadDriver(Car car) {
        this.car = car;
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
    /** Verfolgungsziel (z.B. Spieler); null = normale Fahrt. */
    public Vector3 chase;

    public void update(GameWorld w, float dt, Vector3 flee, float speedScale) {
        if (car.dead || car.exploded) { car.updateIdle(w, dt); return; }
        RoadNetwork net = w.city.roads;
        if (net == null) { car.drive(w, 0f, 0f, true, dt); return; }
        reattachT -= dt;
        if (!fol.attached() || reattachT <= 0f) {
            // alle paar Sekunden prüfen, ob wir noch auf der Strasse sind (z.B. nach Rammen)
            boolean off = true;
            if (fol.attached()) {
                net.sample(fol.edge, fol.dir, fol.s, tmpHit);
                float dx = tmpHit.x - car.pos.x, dz = tmpHit.z - car.pos.z;
                off = dx * dx + dz * dz > 30f * 30f;
            }
            reattachT = 3f;
            if (off && !fol.attach(net, car.pos.x, car.pos.z, car.forwardX(), car.forwardZ(), 200f)) { car.drive(w, 0f, 0f, true, dt); return; }
        }
        fol.hasChase = chase != null;
        if (chase != null) { fol.chX = chase.x; fol.chZ = chase.z; }
        fol.update(net, car.pos.x, car.pos.z, w.rnd, flee != null, flee != null ? flee.x : 0f, flee != null ? flee.z : 0f);
        float look = 7f + Math.min(Math.abs(car.speed), 18f) * 0.55f;
        fol.target(net, look, RoadNetwork.LANE);
        float dx = fol.tx - car.pos.x, dz = fol.tz - car.pos.z;
        if (chase != null) {
            float cx = chase.x - car.pos.x, cz = chase.z - car.pos.z;
            // nah am Ziel oder Ziel abseits der Strasse: direkt darauf zu
            if (cx * cx + cz * cz < 40f * 40f) { dx = cx; dz = cz; }
        }
        float desired = MathUtils.atan2(dx, dz);
        float diff = desired - car.yaw;
        while (diff > MathUtils.PI) diff -= MathUtils.PI2;
        while (diff < -MathUtils.PI) diff += MathUtils.PI2;
        float steer = MathUtils.clamp(-diff * 2.2f, -1f, 1f);
        float target = cruise * speedScale * (Math.abs(diff) > 0.6f ? 0.45f : 1f) / (1f + fol.curve * 1.6f);
        if (fol.remaining(net) < 12f) target = Math.min(target, 9f);
        float throttle = car.speed < target ? 1f : (car.speed > target + 3 ? -0.6f : 0.1f);
        // Festgefahren? kurz rückwärts
        if (Math.abs(car.speed) < 1.2f && throttle > 0) stuckTimer += dt; else stuckTimer = 0;
        if (stuckTimer > 1.2f) { reverseTimer = 1.0f; stuckTimer = 0; reattachT = 0f; }
        if (reverseTimer > 0) {
            reverseTimer -= dt;
            car.drive(w, -1f, -steer, false, dt);
            return;
        }
        car.drive(w, throttle, steer, false, dt);
    }

    private final RoadNetwork.Hit tmpHit = new RoadNetwork.Hit();
}
