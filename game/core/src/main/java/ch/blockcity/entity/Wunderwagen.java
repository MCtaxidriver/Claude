package ch.blockcity.entity;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.input.Controls;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Der Dienstwagen vom Amt: fährt auf der Strasse, schwimmt, sobald Wasser kommt, und klappt auf Knopfdruck Flügel aus. */
public final class Wunderwagen extends Car {
    public static final String TYP = "gletscher";
    public static final int FAEHRT = 0, SCHWIMMT = 1, FLIEGT = 2;
    public int art;
    /** Flugfreigabe, 0 bis 1 ausgeklappte Flügel und Kufen, Neigung in der Luft. */
    public boolean flugFrei; public float fluegel, kufen, nick, roll, hoehe; private float vy, wogen, luftMax = 98;

    @Override public boolean isAircraft() { return art == FLIEGT; }
    @Override public boolean isAircraftAirborne() { return art == FLIEGT && hoehe > 2; }
    @Override public float cameraDistance() { return art == FLIEGT ? 12.5f : art == SCHWIMMT ? 9.5f : super.cameraDistance(); }
    private static boolean nass(GameWorld w, float x, float z) { byte t = w.city.tileAt(x, z); return t == CityMap.WATER; }
    private boolean bleibtNass(GameWorld w, float x, float z) { byte t = w.city.tileAt(x, z); return t == CityMap.WATER || art == SCHWIMMT && t == CityMap.BRIDGE; }

    /** Knopf FLIEGEN oder LANDEN. */
    public void umschalten(GameWorld w) {
        if (exploded) return;
        if (art == FLIEGT) { vy = -14; sinkt = true; return; }
        art = FLIEGT; vy = 13; sinkt = false; slip = 0; nick = roll = 0; AudioSystem.play(w, "tuer_auf", .9f);
    }
    private boolean sinkt; public boolean landet() { return sinkt; }

    @Override public void updateDriven(GameWorld world, Controls c, float dt) {
        this.world = world; float t = dt * 2.6f; fluegel = MathUtils.clamp(fluegel + (art == FLIEGT ? t : -t), 0, 1); kufen = MathUtils.clamp(kufen + (art == SCHWIMMT ? t : -t), 0, 1);
        if (art == FLIEGT) { lastUsedTime = world.time; trafficOwned = false; fliegen(world, c, dt); return; }
        float m = maxSpeed, a = accel, g = grip; if (art == SCHWIMMT) { maxSpeed = 30; accel = 10; grip = 11; }
        super.updateDriven(world, c, dt); maxSpeed = m; accel = a; grip = g; nass(world, dt);
    }
    @Override public void updateIdle(GameWorld world, float dt) {
        this.world = world; if (art == FLIEGT) { Controls leer = LEER; sinkt = true; fliegen(world, leer, dt); fluegel = 1; return; }
        fluegel = Math.max(0, fluegel - dt * 2); super.updateIdle(world, dt); nass(world, dt); if (art == SCHWIMMT && Math.abs(speed) < .1f) nass(world, dt);
    }
    private static final Controls LEER = new Controls();
    private void nass(GameWorld w, float dt) {
        if (exploded) return; boolean n = bleibtNass(w, pos.x, pos.z); if (n && art == FAEHRT) { art = SCHWIMMT; AudioSystem.playAt("platsch", pos, .9f, 1); }
        if (!n && art == SCHWIMMT) { art = FAEHRT; pos.y = Math.max(pos.y, w.groundHeight(pos.x, pos.z, 2)); }
        if (art == SCHWIMMT) { wogen += dt; float gleit = MathUtils.clamp(Math.abs(speed) / 26, 0, 1); 
            // Es taucht bis zu den Kufen ein, die Räder sind unter Wasser. In Fahrt hebt sich der Bug aus dem Wasser
            taucht += (1 - taucht) * Math.min(1, dt * 2.5f); float welle = 1 - .6f * gleit; pos.y = TIEF * taucht - .62f * (1 - taucht) + .07f * MathUtils.sin(wogen * 1.7f) * welle + .2f * gleit;
            pitchVis = -.085f * gleit + .028f * MathUtils.sin(wogen * 1.25f + .8f) * welle; rollVis = .04f * MathUtils.sin(wogen * 1.05f) * welle; } else taucht = 0; }
    /** So tief liegen die Räder, wenn der Wagen schwimmt. Der Wasserspiegel ist bei -0.6. */
    private static final float TIEF = -1.14f; private float taucht;

    @Override protected void integrate(GameWorld w, float dt) {
        float vx = worldVx(), vz = worldVz(), nx = pos.x + vx * dt, nz = pos.z + vz * dt;
        if (art != SCHWIMMT && !nass(w, nx, nz)) { super.integrate(w, dt); return; }
        // Im Wasser gibt es keine Bordsteine, nur Mauern
        vel.set(vx, 0, vz); float rand = 12, gross = CityMap.WORLD_SIZE; float ox = pos.x, oz = pos.z; pos.x = MathUtils.clamp(nx, rand, gross - rand); pos.z = MathUtils.clamp(nz, rand, gross - rand);
        if (w.city.resolveCircle(pos, 1.3f, stoss)) { float vn = vx * stoss.x + vz * stoss.z; if (vn < 0) { setWorldVel(vx - 1.2f * vn * stoss.x, vz - 1.2f * vn * stoss.z); if (-vn > 12) damage((-vn - 12) * 2, null); } if (pos.dst2(ox, pos.y, oz) > 9) { pos.x = ox; pos.z = oz; } }
    }
    private final Vector3 stoss = new Vector3();

    private void fliegen(GameWorld w, Controls c, float dt) {
        dt = Math.min(dt, .05f); boolean schnell = c.sprint; float soll = c.moveY > .05f ? c.moveY * (schnell ? luftMax * 1.5f : luftMax) : c.moveY < -.05f ? c.moveY * 14 : 0;
        speed += MathUtils.clamp(soll - speed, -(Math.abs(soll) < 1 ? 16 : 34) * dt, 30 * dt); float tempo = MathUtils.clamp(Math.abs(speed) / 60, 0, 1);
        yaw -= c.moveX * (1.75f - .75f * tempo) * dt * (speed < -1 ? -1 : 1); roll += (c.moveX * (.25f + .6f * tempo) - roll) * Math.min(1, 4 * dt);
        if (c.up || c.down) sinkt = c.down && hoehe < 4; float hoch = c.up ? 30 : c.down ? -30 : sinkt ? hoehe > 25 ? -26 : -Math.max(3.5f, hoehe * .9f) : 0; vy += (hoch - vy) * Math.min(1, 3 * dt); nick += (MathUtils.clamp(vy / 60 + (soll > 1 ? -.06f : 0), -.6f, .6f) - nick) * Math.min(1, 4 * dt);
        float fx = forwardX(), fz = forwardZ(), rand = 30, gross = CityMap.WORLD_SIZE; int n = Math.max(1, MathUtils.ceil(Math.abs(speed) * dt / 1.6f));
        for (int i = 0; i < n; i++) {
            pos.x = MathUtils.clamp(pos.x + fx * speed * dt / n, rand, gross - rand); pos.z = MathUtils.clamp(pos.z + fz * speed * dt / n, rand, gross - rand); pos.y += vy * dt / n;
            if (w.city.resolveCircle(pos, 1.7f, stoss)) { float vn = (fx * stoss.x + fz * stoss.z) * speed; if (vn < -6) { damage((-vn - 6) * 1.6f, null); speed *= .35f; } else speed *= .9f; }
        }
        if (pos.y > 420) { pos.y = 420; vy = Math.min(0, vy); }
        boolean wasser = nass(w, pos.x, pos.z); float boden = wasser ? -.62f : w.groundHeight(pos.x, pos.z, pos.y); hoehe = pos.y - boden; vel.set(fx * speed, vy, fz * speed); rollVis = roll; pitchVis = -nick; wheelSpin += speed * .02f * dt;
        if (hoehe <= .05f && vy <= 0) { if (vy < -20) damage(-vy, null); pos.y = boden; hoehe = 0; if (vy < -1 || sinkt || Math.abs(speed) < 3) { art = wasser ? SCHWIMMT : FAEHRT; sinkt = false; speed = Math.min(speed, 60); AudioSystem.play(w, wasser ? "platsch" : "landen", .8f); } vy = 0; }
    }
    /** Nur für Aufträge und Tests: sofort in der Luft. */
    public void inDieLuft(float y) { art = FLIEGT; sinkt = false; vy = 0; fluegel = 1; pos.y = y; }
}
