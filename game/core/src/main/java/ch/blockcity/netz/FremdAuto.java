package ch.blockcity.netz;

import ch.blockcity.GameWorld;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Character;
import ch.blockcity.input.Controls;
import ch.blockcity.police.Officer;
import ch.blockcity.vehicles.VehicleFactory;
import ch.blockcity.vehicles.VehicleType;
import com.badlogic.gdx.graphics.Color;

/** Auto aus der Stadt eines Mitspielers: Verkehr, Streifenwagen oder sein parkiertes Auto. Steige ich ein, gehört es danach mir. */
public final class FremdAuto extends Car implements Fremd {
    final Spur spur;
    final Color lack;
    /** Für das Licht, für Kollisionen und damit ich jemanden aus dem Auto werfen kann. */
    private final Character fahrer;
    private float alt;

    FremdAuto(GameWorld w, Spur s, VehicleType t, Color farbe, boolean polizei, boolean gesperrt, String name) {
        spur = s; lack = farbe;
        VehicleFactory.fuellen(this, w, t, farbe);
        police = polizei; display = gesperrt; displayName = name;
        fahrer = polizei ? new Officer() : new Character();
        fahrer.vehicle = this;
    }
    @Override public Spur spur() { return spur; }

    /** nr x y z yaw tempo merker leben turm */
    @Override public void setze(String[] p) {
        float v = Umfeld.zahl(p, 5) / 10f, yaw = Umfeld.zahl(p, 4) / 500f;
        spur.stand(Umfeld.zahl(p, 1) / 20f, Umfeld.zahl(p, 2) / 20f, Umfeld.zahl(p, 3) / 20f, yaw, (float) Math.sin(yaw) * v, (float) Math.cos(yaw) * v);
        if (spur.frei <= 0) { speed = v; slip = 0; }
        int m = Umfeld.zahl(p, 6);
        driver = (m & 1) != 0 ? fahrer : null;
        sirenOn = (m & 2) != 0;
        health = Umfeld.zahl(p, 7);
        if (p.length > 8) turmYaw = Umfeld.zahl(p, 8) / 500f;
        if ((m & 16) != 0 && hornTimer <= 0) honk(false);
        if ((m & 4) != 0 && !exploded) knall();
        if ((m & 4) == 0) dead = (m & 8) != 0;
    }

    @Override public void schritt(GameWorld w, float dt) {
        world = w; removed = false;
        if (spur.frei > 0) { pos.x += worldVx() * dt; pos.z += worldVz() * dt; }
        spur.ziehen(this, dt, 11);
        if (hornTimer > 0) hornTimer -= dt;
        if (exploded) wreckAge = Math.min(wreckAge + dt, 50); // wegräumen darf es nur sein Besitzer
        fahrer.pos.set(pos);
        animieren(dt);
        if (police) blaulicht(sirenOn, w.time);
    }

    /** Es explodiert auch bei mir: meine Leute und ich bekommen die Wucht ab, die anderen rechnet jeder selber. */
    private void knall() {
        exploded = dead = true; health = 0; sirenOn = false; driver = null; wreckAge = 0;
        verbrannt();
        ch.blockcity.combat.WeaponSystem ws = ch.blockcity.combat.WeaponSystem.get(world);
        if (ws != null) ws.fremdeExplosion(pos, 5);
        wucht();
    }

    @Override public void damage(float menge, Actor quelle) { if (!dead) Umfeld.trifft(world, spur, menge, quelle); }
    @Override public void explode(Actor quelle) { }
    @Override public void drive(GameWorld w, float gas, float lenken, boolean hand, float dt) { }
    @Override public void updateDriven(GameWorld w, Controls c, float dt) { }
    @Override public void updateIdle(GameWorld w, float dt) { }
}
