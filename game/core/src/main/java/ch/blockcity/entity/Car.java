package ch.blockcity.entity;

import ch.blockcity.GameWorld;
import ch.blockcity.input.Controls;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Einfaches Arcade-Auto. Das Fahrzeug-Modul erweitert/ersetzt die Fahrphysik. */
public class Car extends Vehicle {
    public float maxSpeed = 38f;      // m/s (~137 km/h)
    public float accel = 14f;
    public float brakeDecel = 30f;
    public float turnRate = 2.2f;     // rad/s bei voller Lenkung
    public String modelName = "car";
    private final Vector3 normal = new Vector3();

    public Car() { radius = 1.6f; displayName = "Auto"; }

    public Car initModel(GameWorld world, Color paint) {
        instance = new ModelInstance(world.models.get(modelName));
        if (paint != null) instance.getMaterial("paint").set(ColorAttribute.createDiffuse(paint));
        return this;
    }

    @Override
    public void updateDriven(GameWorld world, Controls c, float dt) {
        drive(world, c.moveY, c.moveX, c.brake, dt);
    }

    /** Fahrlogik, auch für KI nutzbar. throttle -1..1, steer -1..1 (positiv = rechts). */
    public void drive(GameWorld world, float throttle, float steer, boolean handbrake, float dt) {
        if (exploded) { updateIdle(world, dt); return; }
        if (throttle > 0.05f) {
            if (speed < 0) speed += brakeDecel * dt * throttle; else speed += accel * dt * throttle;
        } else if (throttle < -0.05f) {
            if (speed > 0.5f) speed -= brakeDecel * dt * -throttle; else speed += accel * 0.6f * dt * throttle;
        } else {
            speed *= Math.max(0, 1 - 0.6f * dt);
        }
        if (handbrake) speed *= Math.max(0, 1 - 3f * dt);
        speed = MathUtils.clamp(speed, -maxSpeed * 0.35f, maxSpeed);
        float steerFactor = MathUtils.clamp(Math.abs(speed) / 6f, 0, 1) * (1f - 0.45f * Math.abs(speed) / maxSpeed);
        yaw -= steer * turnRate * steerFactor * Math.signum(speed) * dt * (handbrake ? 1.6f : 1f);
        integrate(world, dt);
    }

    protected void integrate(GameWorld world, float dt) {
        pos.x += forwardX() * speed * dt;
        pos.z += forwardZ() * speed * dt;
        pos.y = world.groundHeight(pos.x, pos.z, pos.y);
        if (world.city.resolveCircle(pos, radius, normal)) {
            float impact = Math.abs(speed);
            if (impact > 8f) damage((impact - 8f) * 2.5f, null);
            speed *= -0.25f;
        }
    }

    @Override
    public void updateIdle(GameWorld world, float dt) {
        speed *= Math.max(0, 1 - 1.5f * dt);
        integrate(world, dt);
    }
}
