package ch.blockcity.aircraft;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Character;
import ch.blockcity.input.Controls;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;

/**
 * Arcade-Flugzeug. Stick Y = Höhenruder (zurückziehen = Nase hoch), Stick X = Querneigung mit automatisch
 * koordinierter Kurve, up/down = Gas, down/brake am Boden = Radbremse.
 */
public class Airplane extends Aircraft {
    /** Typdaten. */
    public static final class Spec {
        final String model, name; final float vmax, vTake, vStall, pitchRate, rollMax, turnK, maxPitch, gear, len, span, radius, sinkLimit;
        final int price;
        Spec(String model, String name, float vmax, float vTake, float vStall, float pitchRate, float rollMax, float turnK,
             float maxPitch, float gear, float len, float span, float radius, float sinkLimit, int price) {
            this.model = model; this.name = name; this.vmax = vmax; this.vTake = vTake; this.vStall = vStall;
            this.pitchRate = pitchRate; this.rollMax = rollMax; this.turnK = turnK; this.maxPitch = maxPitch;
            this.gear = gear; this.len = len; this.span = span; this.radius = radius; this.sinkLimit = sinkLimit; this.price = price;
        }
    }
    public static final Spec PROP = new Spec("ac_prop", "Propellerflugzeug", 62f, 32f, 25f, 1.2f, 0.9f, 1.3f, 1.1f, 1.5f, 8.6f, 10.5f, 2.6f, 8f, 90000);
    public static final Spec STUNT = new Spec("ac_stunt", "Kunstflugzeug", 58f, 29f, 21f, 1.9f, 1.25f, 1.7f, 1.45f, 1.3f, 7.4f, 8.4f, 2.4f, 8f, 140000);
    public static final Spec JET = new Spec("ac_jet", "Frachtjet", 105f, 44f, 34f, 0.8f, 0.75f, 0.9f, 0.8f, 2.2f, 17.5f, 20f, 4.5f, 10f, 400000);

    /** Tarnkappenjet mit Nachbrenner, Kanone und Suchraketen. */
    public static final Spec F35 = new Spec("ac_f35", "F-35", 190f, 38f, 28f, 1.7f, 1.3f, 1.5f, 1.4f, 1.75f, 14.6f, 10.8f, 3.2f, 16f, 6000000);

    /** Passagierjet für {@link Linienflug}. */
    static final Spec LINIE = new Spec("ac_linie", "Linienjet", 250f, 60f, 45f, .5f, .5f, .6f, .5f, 3.05f, 33f, 30f, 4.5f, 10f, 0);

    public final Spec spec;
    /** Nachbrenner an, nur bei der F-35. */
    public boolean brenner;
    public boolean duese() { return spec == JET || spec == F35 || spec == LINIE; }
    private com.badlogic.gdx.graphics.g3d.model.Node flamme;
    @Override public void syncInstance() {
        if (spec == F35) {
            if (flamme == null) flamme = instance.getNode("brenner");
            float g = !engineOn || exploded ? .001f : brenner ? 1.5f + MathUtils.random(.3f) : .25f + throttle * .35f + MathUtils.random(.06f);
            flamme.scale.set(g > .01f ? .8f + g * .15f : .001f, g > .01f ? .8f + g * .15f : .001f, g);
        }
        super.syncInstance();
    }
    private float stallToastCd;
    private boolean wasStalled;

    public Airplane(GameWorld w, Spec s) {
        this.spec = s;
        displayName = s.name; price = s.price;
        gearH = s.gear; length = s.len; width = 2.2f; radius = s.radius; exitSide = s.span * 0.3f;
        if (s == F35) health = maxHealth = 2200;
        initModel(w, s.model);
    }

    /** Erzeugt ein geparktes Flugzeug auf dem Boden und fügt es der Welt hinzu. */
    public static Airplane create(GameWorld w, Spec s, float x, float z, float yaw) {
        Airplane a = new Airplane(w, s);
        a.yaw = yaw;
        a.pos.set(x, w.groundHeight(x, z, 0.5f) + a.gearH, z);
        w.vehicles.add(a);
        return a;
    }

    @Override public float cameraDistance() { return spec == JET ? 26f : spec == F35 ? 19f : 16f; }
    @Override public float cameraHeight() { return spec == JET ? 7f : 4.5f; }

    @Override
    public void updateDriven(GameWorld world, Controls c, float dt) {
        this.world = world;
        step(world, dt, c.moveX, c.moveY, c.up, c.down || c.brake, true);
    }

    @Override
    public void updateIdle(GameWorld world, float dt) {
        this.world = world;
        if (wreckStep(dt)) return;
        if (grounded && speed < 0.05f && throttle <= 0f) { speed = 0; vel.setZero(); return; }
        step(world, dt, 0, 0, false, true, false);
    }

    /** Lotse: Nummer der Piste oder -1, Anflugrichtung, schon auf der Piste. */
    public int lotse = -1; float lotseR = 1; boolean lotseEnd;
    public void landenLassen(GameWorld w) { Fluglotse.anfangen(w, this); }
    private void step(GameWorld w, float dt, float mx, float my, boolean up, boolean down, boolean driven) {
        if (exploded) { wreckStep(dt); return; }
        if (dt > 0.05f) dt = 0.05f;
        Spec s = spec;
        if (stallToastCd > 0) stallToastCd -= dt;
        // Gas
        if (driven) {
            if (up) throttle += 0.55f * dt;
            if (down) throttle -= 0.55f * dt;
            throttle = MathUtils.clamp(throttle, 0f, 1f);
        } else {
            throttle = Math.max(0f, throttle - 0.4f * dt);
        }
        engineOn = driven || throttle > 0.02f;
        if (lotse >= 0) { if (driven && Fluglotse.landen(w, this, dt)) return; lotse = -1; }
        boolean hilfe = driven && ch.blockcity.ui.Settings.flughilfe; float hilfeWinkel = hilfe ? Fluglotse.winkel(w, this, my, dt) : Float.NaN;

        float groundY = w.groundHeight(pos.x, pos.z, pos.y - gearH);
        grounded = pos.y - gearH <= groundY + 0.0001f;
        boolean wasAir = !grounded;

        // Geschwindigkeit
        float target = throttle * s.vmax;
        if (brenner && driven) target = s.vmax * 1.75f;
        float thrust = (target - speed) * (spec == F35 ? .34f : grounded ? 0.12f : 0.2f);
        if (target < speed) thrust *= 0.6f;
        speed += (thrust - 9.8f * MathUtils.sin(pitch) * 0.6f) * dt;
        if (grounded) {
            byte t = w.city.tileAt(pos.x, pos.z);
            boolean paved = t == CityMap.RUNWAY || t==CityMap.ROLLWEG || t==CityMap.VORFELD || t == CityMap.PLAZA || CityMap.roadTile(t) || pos.y > 6 && t == CityMap.WATER; // Deck vom Flugzeugträger
            speed -= (paved ? 0.8f : 3.5f) * dt;
            if (down && speed > 0) speed -= 14f * dt;
        }
        if (speed < 0) speed = 0;

        // Höhenruder
        float authority = MathUtils.clamp(speed / s.vStall, 0f, 1f);
        stalled = !grounded && speed < s.vStall;
        float pitchIn = driven ? -my : 0f;
        if (stalled) {
            pitch -= 0.9f * dt;
            pitch += pitchIn * 0.4f * dt;
            if (!wasStalled && driven && stallToastCd <= 0) {
                w.toast("STRÖMUNGSABRISS!", 2f, new Color(1f, 0.3f, 0.2f, 1f));
                stallToastCd = 3f;
            }
        } else if (hilfeWinkel == hilfeWinkel) pitch += (hilfeWinkel - pitch) * Math.min(1, 2.6f * dt);
        else {
            pitch += pitchIn * s.pitchRate * authority * dt;
            if (Math.abs(pitchIn) < 0.1f) pitch -= pitch * (grounded ? 3f : 0.3f) * dt;
        }
        wasStalled = stalled;
        float maxP = grounded ? (speed >= s.vTake ? 0.6f : 0f) : s.maxPitch;
        float minP = grounded ? -0.03f : -s.maxPitch;
        pitch = MathUtils.clamp(pitch, minP, maxP);

        // Querneigung / Kurve
        float rollT = grounded ? 0f : mx * s.rollMax * (stalled ? 0.3f : 1f);
        if (!driven) rollT = 0f;
        roll += (rollT - roll) * Math.min(1f, 3.5f * dt);
        float yawRate;
        if (grounded) yawRate = -mx * 0.9f * MathUtils.clamp(speed / 5f, 0.3f, 1f);
        else yawRate = -MathUtils.sin(roll) * s.turnK * (stalled ? 0.5f : 1f);
        // Kartenrand: zurück zur Mitte
        float margin = 60f + speed * 1.15f, wsz = CityMap.WORLD_SIZE;
        if (!grounded && (pos.x < margin || pos.z < margin || pos.x > wsz - margin || pos.z > wsz - margin)) {
            float want = MathUtils.atan2(wsz * 0.5f - pos.x, wsz * 0.5f - pos.z);
            float d = want - yaw;
            while (d > MathUtils.PI) d -= MathUtils.PI2;
            while (d < -MathUtils.PI) d += MathUtils.PI2;
            yawRate = MathUtils.clamp(d * 2f, -1.2f, 1.2f);
            if (driven && stallToastCd <= 0) { w.toast("KARTENRAND, KEHRE UM!", 2f, new Color(1f, 0.8f, 0.2f, 1f)); stallToastCd = 3f; }
        }
        yaw += yawRate * dt;

        // Bewegung
        float cp = MathUtils.cos(pitch), sp = MathUtils.sin(pitch);
        float vh = speed * cp, vy = speed * sp;
        if (stalled) vy -= (s.vStall - speed) * 0.7f + 2f;
        // Ich lasse die Räder auch bei kleinen Zeitschritten ganz aufsetzen.
        if (pos.y - gearH <= groundY && vy < 0) vy = 0;
        float fx = forwardX(), fz = forwardZ();
        pos.x += fx * vh * dt;
        pos.z += fz * vh * dt;
        pos.y += vy * dt;
        vel.set(fx * vh, vy, fz * vh);
        if (pos.x < 4f) pos.x = 4f; else if (pos.x > wsz - 4f) pos.x = wsz - 4f;
        if (pos.z < 4f) pos.z = 4f; else if (pos.z > wsz - 4f) pos.z = wsz - 4f;
        float decke = spec == F35 ? 700 : 300;
        if (pos.y > decke) { pos.y = decke; if (pitch > 0) pitch = 0; }

        if (hilfe && wasAir && vy < 0 && Fluglotse.gepflastert(w, this)) { float mild = -(2 + altAgl * .4f) * dt, zuviel = vy * dt - mild; if (zuviel < 0) { pos.y -= zuviel; vy = mild / Math.max(.001f, dt); } }
        // Bodenkontakt / Landung
        float g = w.groundHeight(pos.x, pos.z, pos.y - gearH);
        if (pos.y - gearH <= g) {
            // Am Hang zählt, wie schnell der Boden auf mich zukommt
            float steig = (w.city.boden(pos.x + forwardX() * 4, pos.z + forwardZ() * 4) - w.city.boden(pos.x - forwardX() * 4, pos.z - forwardZ() * 4)) / 8;
            if (wasAir && vy < steig * Math.abs(speed)) {
                float sink = steig * Math.abs(speed) - vy;
                if (g < -0.1f || sink > s.sinkLimit || pitch < -0.4f || Math.abs(roll) > 0.6f) { crash(null); return; }
            }
            pos.y = g + gearH;
            grounded = true;
            if (vel.y < 0) vel.y = 0;
            if (wasAir) roll *= 0.3f;
        } else grounded = false;
        altAgl = Math.max(0f, pos.y - gearH - g);

        // Gebäude
        if (hits(w)) {
            if (!grounded || speed > 9f) { crash(null); return; }
            speed *= 0.5f;
        }
        if (grounded) w.city.resolveCircle(pos, radius, null);

        // Propeller / Anzeige
        float pr = engineOn ? 25f + throttle * 45f : 0f;
        spinA += pr * dt;
        if (spinA > 628f) spinA -= 628f;
    }

    /** Prüft Nase, Heck und (in der Luft) Flügelspitzen gegen Gebäude/Bäume. */
    private boolean hits(GameWorld w) {
        CityMap m = w.city;
        float fx = forwardX(), fz = forwardZ(), lx = MathUtils.cos(yaw), lz = -MathUtils.sin(yaw);
        float h = spec.len * 0.5f, cp = MathUtils.cos(pitch);
        float yy = pos.y - gearH * 0.4f;
        if (m.isSolid(CityMap.cellOf(pos.x + fx * h * cp), CityMap.cellOf(pos.z + fz * h * cp), pos.y + MathUtils.sin(pitch) * h - gearH * 0.4f)) return true;
        if (m.isSolid(CityMap.cellOf(pos.x - fx * h * cp), CityMap.cellOf(pos.z - fz * h * cp), pos.y - MathUtils.sin(pitch) * h - gearH * 0.4f)) return true;
        if (m.isSolid(CityMap.cellOf(pos.x), CityMap.cellOf(pos.z), yy)) return true;
        if (!grounded) {
            float sw = spec.span * 0.45f, dy = MathUtils.sin(roll) * sw;
            if (m.isSolid(CityMap.cellOf(pos.x + lx * sw), CityMap.cellOf(pos.z + lz * sw), yy + dy)) return true;
            if (m.isSolid(CityMap.cellOf(pos.x - lx * sw), CityMap.cellOf(pos.z - lz * sw), yy - dy)) return true;
        }
        return false;
    }
}
