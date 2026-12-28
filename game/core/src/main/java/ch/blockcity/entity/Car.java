package ch.blockcity.entity;

import ch.blockcity.GameWorld;
import ch.blockcity.input.Controls;
import ch.blockcity.vehicles.VehicleType;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Quaternion;
import com.badlogic.gdx.math.Vector3;

/**
 * Arcade-Auto: Längs-/Quergeschwindigkeit (Drift mit Handbremse), drehende Räder, Lenkung, Karosserie-Neigung,
 * Schaden (Rauch unter 40 %, Explosion bei 0). Wird von {@code ch.blockcity.vehicles.VehicleFactory} erzeugt.
 */
public class Car extends Vehicle {
    public float maxSpeed = 38f;      // m/s (~137 km/h)
    public float accel = 14f;
    public float brakeDecel = 30f;
    public float turnRate = 2.2f;     // rad/s bei voller Lenkung
    /** Max. Querbeschleunigung (m/s^2), danach rutscht das Auto. */
    public float grip = 24f;
    public float mass = 1300f;
    public float wheelRadius = 0.34f;
    public String modelName = "car";
    public VehicleType type;
    public GameWorld world;
    /** Querschlupf (m/s, positiv = nach links). */
    public float slip;
    /** true = Sirene/Blaulicht blinkt. */
    public boolean sirenOn;
    /** Nur für Taxi: Dachschild leuchtet. */
    public boolean taxiFree = true;
    /** Wird vom Verkehrssystem gesetzt. */
    public boolean trafficOwned;
    public Object ai;               // TrafficSystem-Zustand
    public float lastUsedTime = -999f;
    public float hornTimer;
    /** Sekunden seit der Explosion. */
    public float wreckAge;

    // Darstellung
    public float wheelSpin, steerVis, rollVis, pitchVis;
    /** Sprungschanzen-Zustand (activities/Stunts): in der Luft, vertikale Geschwindigkeit, auf Rampe. */
    public boolean stAir, stOnRamp; public float stVy, grundV;
    /** Sprungknopf: Sekunden bis zum nächsten Sprung. Drift 0..1, Meter im laufenden Drift, letzte Landung in m/s. */
    public float hoppT, drift, driftWeg, landung; private float driftRuhe;
    public boolean kannSpringen() { return type != null && type.style != VehicleType.STYLE_PANZER && type.style != VehicleType.STYLE_TRUCK && type.style != VehicleType.STYLE_BUS; }
    /** Das Auto federt ein und springt ab. Leichte Wagen kommen höher, das Superauto am höchsten. */
    public boolean springen() {
        if (stAir || hoppT > 0 || exploded || dead || !kannSpringen()) return false;
        stAir = true; stOnRamp = false; hoppT = .35f; stVy = type.schutz < 1 ? 12.5f : type.style == VehicleType.STYLE_BIKE ? 9.2f : mass > 2200 ? 7.4f : 8.4f; feder = -.12f;
        if (world != null) ch.blockcity.audio.AudioSystem.playAt("springen", pos, .9f, .8f);
        return true;
    }
    private float prevSpeed, steerIn, latAcc;
    private final Node[] wheels = new Node[6];
    private Node aufbau, tuer, tuerloch; private float tuerT, feder; private static final float TUER = .85f;
    @Override public float dachHoehe() { return type == null ? 2f : type.style == VehicleType.STYLE_TRUCK ? 3.7f : type.style == VehicleType.STYLE_BUS ? 3.3f : type.wheelR + type.bodyH + type.cabinH + .2f; }
    /** Die Fahrertüre geht kurz auf und wieder zu. */
    @Override public void tuerAuf() { tuerT = TUER; }
    private final Node[] smoke = new Node[3];
    private final Node[] flame = new Node[2];
    private Node barR, barB, turm;
    /** Richtung des Panzerturms in Weltkoordinaten. */
    public float turmYaw;
    public boolean panzer() { return type != null && type.style == VehicleType.STYLE_PANZER; }
    /** Dreht den Turm mit begrenztem Tempo. Gibt den restlichen Winkel zurück. */
    public float turmNach(float ziel, float dt) {
        float d = ziel - turmYaw;
        while (d > MathUtils.PI) d -= MathUtils.PI2;
        while (d < -MathUtils.PI) d += MathUtils.PI2;
        float s = MathUtils.clamp(d, -1.5f * dt, 1.5f * dt);
        turmYaw += s;
        return Math.abs(d - s);
    }
    /** Mündung der Kanone. */
    public Vector3 muendung(Vector3 out) { return out.set(pos.x - forwardX() * 0.25f + MathUtils.sin(turmYaw) * 5f, pos.y + 1.8f, pos.z - forwardZ() * 0.25f + MathUtils.cos(turmYaw) * 5f); }
    @Override public void damage(float menge, Actor quelle) { if (type != null) menge *= type.schutz; super.damage(panzer() && menge < 30f ? menge * 0.12f : menge, quelle); }
    private boolean burntApplied;
    // Aussehen: Schaden, Licht
    private final Color basePaint = new Color(0.8f, 0.1f, 0.1f, 1f);
    private Material paintM, lightM, tailM, signM, coneM;
    private Node coneNode, wheelsFar;
    private boolean farWheels, farGlow;
    private final com.badlogic.gdx.utils.Array<com.badlogic.gdx.graphics.g3d.model.NodePart> glowParts = new com.badlogic.gdx.utils.Array<>();
    private float lastHp = -1f, lastLight = -1f, lastSign = -1f;
    private boolean lastBroken, lastCone;
    private final Vector3 normal = new Vector3();
    private final Quaternion qa = new Quaternion(), qb = new Quaternion();

    public Car() { radius = 1.6f; displayName = "Auto"; }

    /** Gestohlen und im Spritzwerk neu lackiert: In der eigenen Garage gehört es mir. */
    public boolean umlackiert;
    public Color lack() { return basePaint; }
    /** Neu lackieren (Spritzwerk). */
    public void repaint(Color c) {
        basePaint.set(c);
        Material m = instance.getMaterial("paint");
        if (m != null) m.set(ColorAttribute.createDiffuse(c));
        paintM = m;
    }

    public Car initModel(GameWorld world, Color paint) {
        this.world = world;
        instance = new ModelInstance(world.models.get(modelName));
        if (paint != null) instance.getMaterial("paint").set(ColorAttribute.createDiffuse(paint));
        Material pm = instance.getMaterial("paint");
        if (pm != null && pm.get(ColorAttribute.Diffuse) != null) basePaint.set(((ColorAttribute) pm.get(ColorAttribute.Diffuse)).color);
        bindNodes();
        return this;
    }

    /** Übernimmt Modell + Werte aus dem Typ (von der Factory aufgerufen, Modell muss bereits gesetzt sein). */
    public void bindNodes() {
        if (instance == null) return;
        for (int i = 0; i < 6; i++) wheels[i] = instance.getNode("wheel" + i);
        aufbau = instance.getNode("shell"); tuer = instance.getNode("tuer"); tuerloch = instance.getNode("tuerloch"); if (type != null && type.style == VehicleType.STYLE_BIKE) aufbau = null; tuerZeigen(false);
        for (int i = 0; i < 3; i++) smoke[i] = instance.getNode("smoke" + i);
        for (int i = 0; i < 2; i++) flame[i] = instance.getNode("flame" + i);
        turm = instance.getNode("turm");
        barR = instance.getNode("barR");
        barB = instance.getNode("barB");
        paintM = instance.getMaterial("paint");
        lightM = instance.getMaterial("light");
        tailM = instance.getMaterial("tail");
        signM = instance.getMaterial("sign");
        coneM = instance.getMaterial("cone");
        coneNode = instance.getNode("cone");
        wheelsFar = instance.getNode("wheelsFar");
        if (wheelsFar != null) for (int i = 0; i < wheelsFar.parts.size; i++) wheelsFar.parts.get(i).enabled = false;
        glowParts.clear();
        for (Node n : instance.nodes) collectGlow(n);
        if (coneNode != null) coneNode.scale.set(0.001f, 0.001f, 0.001f);
        for (Node n : smoke) if (n != null) n.scale.set(0.001f, 0.001f, 0.001f);
        for (Node n : flame) if (n != null) n.scale.set(0.001f, 0.001f, 0.001f);
    }

    // ---------------- Fahren ----------------

    @Override
    public void updateDriven(GameWorld world, Controls c, float dt) {
        this.world = world;
        lastUsedTime = world.time;
        trafficOwned = false;
        if (c.hornPressed) honk(true);
        if (type != null && type.schutz < 1 && health < maxHealth) health = Math.min(maxHealth, health + maxHealth * .01f * dt); // das Superauto flickt sich selber
        ch.blockcity.vehicles.Autopilot ap = ch.blockcity.vehicles.Autopilot.get(world);
        if (ap != null && ap.fahre(this, c, dt)) { latAcc = 0; steerIn = ap.lenkung(); animate(world, dt); return; }
        if (hoppT > 0 && !stAir) hoppT -= dt;
        if (c.hopp) springen();
        drive(world, c.moveY, c.moveX, c.brake, dt);
    }

    public void honk(boolean toast) {
        if (hornTimer > 0) return;
        hornTimer = 0.8f;
        if (world != null) ch.blockcity.audio.AudioSystem.hupe(this);
        if (toast && world != null) world.toast("HUP!", 0.8f, new Color(1f, 0.9f, 0.4f, 1));
    }

    /** Fahrlogik, auch für KI nutzbar. throttle -1..1, steer -1..1 (positiv = rechts). */
    public void drive(GameWorld world, float throttle, float steer, boolean handbrake, float dt) {
        if (exploded || dead) { updateIdle(world, dt); return; }
        if (hornTimer > 0) hornTimer -= dt;
        float fx = forwardX(), fz = forwardZ();
        float lx = fz, lz = -fx; // links
        if (stAir && world.city.fremd == null) { fliegend(world, throttle, steer, dt); return; }
        // Handbremse und Lenken stellt den Wagen quer. Solange ich danach Gas gebe und lenke, rutscht er weiter
        boolean lenkt = Math.abs(steer) > .2f, quer = handbrake && lenkt && speed > 7 && !panzer();
        drift = MathUtils.clamp(drift + (quer ? 5 : lenkt && throttle > .1f && speed > 7 ? -.5f : -3) * dt, 0, 1);
        float maxSpeed = this.maxSpeed, accel = this.accel;
        if (throttle > 0.05f) {
            if (speed < 0) speed += brakeDecel * dt * throttle; else if (speed < maxSpeed) speed += accel * dt * throttle * (1f - 0.55f * speed / maxSpeed);
        } else if (throttle < -0.05f) {
            if (speed > 0.5f) speed -= brakeDecel * dt * -throttle; else speed += accel * 0.6f * dt * throttle;
        } else {
            speed *= Math.max(0, 1 - rollwiderstand * dt);
        }
        if (speed > maxSpeed) speed -= (speed - maxSpeed) * Math.min(1f, 2f * dt);
        if (handbrake) speed *= Math.max(0, 1 - (0.9f - .7f * drift) * dt);
        speed = Math.max(speed, -maxSpeed * 0.35f);

        // Weltgeschwindigkeit aus Längs/Quer (nach Gas/Bremse)
        float vx = fx * speed + lx * slip, vz = fz * speed + lz * slip;

        float g = grip * (type != null && type.schutz < 1 ? 1 : ch.blockcity.weather.WeatherSystem.gripFactor) * (drift > 0 ? 1 - .66f * drift : handbrake ? 0.22f : 1f);
        float sp = Math.abs(speed);
        float spN = Math.min(1f, sp / maxSpeed);
        float steerFactor = MathUtils.clamp(sp / 5f, 0, 1) * (1f - 0.62f * spN * spN - 0.1f * spN);
        float rate = -steer * turnRate * steerFactor * Math.signum(speed);
        // Maximal erlaubte Gierrate ohne Rutschen
        float maxRate = g * 0.98f / Math.max(sp, 1f);
        if (drift > 0) {
            // Je weiter der Wagen schon quer steht, desto weniger dreht er noch ein. So gibt es keinen Dreher
            float winkel = MathUtils.atan2(Math.abs(slip), Math.max(1, speed)), rest = steer * slip > 0 ? MathUtils.clamp((.78f - winkel) / .3f, 0, 1) : 1.25f;
            float soll = -steer * turnRate * .85f * rest; rate += (soll - rate) * drift; maxRate = Math.max(maxRate, turnRate * drift);
        } else if (handbrake) maxRate = Math.max(maxRate, 1.4f * turnRate * steerFactor);
        rate = MathUtils.clamp(rate, -maxRate, maxRate);
        float dyaw = rate * dt;
        yaw += dyaw;

        // Geschwindigkeit in das neue Fahrzeug-Koordinatensystem drehen
        fx = forwardX(); fz = forwardZ(); lx = fz; lz = -fx;
        speed = vx * fx + vz * fz;
        slip = vx * lx + vz * lz;
        // Seitenhaftung
        float cut = g * dt;
        slip -= MathUtils.clamp(slip, -cut, cut);
        if (drift > 0 && speed > 0) { // die Reifen lenken den Schwung um, statt ihn zu fressen
            float ganz = vx * vx + vz * vz - slip * slip; if (ganz > speed * speed) speed += ((float) Math.sqrt(ganz) - speed) * .88f * drift;
        } else if (handbrake && Math.abs(slip) > 1f) speed *= Math.max(0, 1 - 0.4f * dt);
        if (driver == world.player) driftZaehlen(world, dt);
        latAcc = sp * rate;
        steerIn = steer;
        bergkraft(world, dt);
        // Sehr schnelle Autos gehen in Teilschritten, sonst springen sie durch dünne Mauern
        int n = Math.max(1, MathUtils.ceil((float) Math.sqrt(speed * speed + slip * slip) * dt / 2.6f));
        for (int i = 0; i < n; i++) integrate(world, dt / n);
        animate(world, dt);
    }

    /** In der Luft greift kein Reifen: Der Schwung bleibt, ich drehe den Wagen nur ein wenig. */
    private void fliegend(GameWorld world, float throttle, float steer, float dt) {
        float vx = worldVx(), vz = worldVz(); yaw -= steer * turnRate * .42f * dt; setWorldVel(vx, vz);
        latAcc = 0; steerIn = steer; int n = Math.max(1, MathUtils.ceil((float) Math.sqrt(speed * speed + slip * slip + stVy * stVy) * dt / 2.6f));
        for (int i = 0; i < n; i++) integrate(world, dt / n);
        animate(world, dt);
    }
    /** Zählt die Meter im Drift. Wer lange quer fährt, bekommt beim Geradestellen einen Schubs. */
    private void driftZaehlen(GameWorld world, float dt) {
        if (Math.abs(slip) > 2.6f && speed > 6) { driftWeg += (float) Math.sqrt(speed * speed + slip * slip) * dt; driftRuhe = .35f; }
        else if (driftWeg > 0 && (driftRuhe -= dt) <= 0) { ch.blockcity.vehicles.Driftspur.fertig(world, this, driftWeg); driftWeg = 0; }
    }
    /** Von Sprungschanzen.applyY: Die Räder sind wieder am Boden. v ist die Fallgeschwindigkeit. */
    public void aufgesetzt(GameWorld world, float v) {
        landung = v; feder = -Math.min(.2f, v * .014f); if (v < 3) return;
        if (driver == world.player) { world.camera.shake(Math.min(.55f, v * .022f)); ch.blockcity.vehicles.Driftspur.staub(world, this, v); }
        ch.blockcity.audio.AudioSystem.playAt("landen", pos, Math.min(1, .3f + v * .035f), 1.1f);
        if (v > 19) damage((v - 19) * 3.2f, null); // etwa ab elf Metern Höhe
    }

    public float rollwiderstand = 0.5f, hangkraft = 7f;
    /** Bergauf verliere ich Tempo, bergab gewinne ich welches. */
    private void bergkraft(GameWorld world, float dt) {
        float fx = forwardX(), fz = forwardZ();
        float g = (world.city.boden(pos.x + fx, pos.z + fz) - world.city.boden(pos.x - fx, pos.z - fz)) / 2;
        if (stAir || g == 0) return;
        if (Math.abs(speed) < 1 && Math.abs(g) < .5f) return; // stehende Autos rollen nicht weg
        speed -= MathUtils.clamp(g, -1, 1) * hangkraft * dt;
    }

    protected void integrate(GameWorld world, float dt) {
        float fx = forwardX(), fz = forwardZ();
        float vx = fx * speed + fz * slip, vz = fz * speed - fx * slip;
        vel.set(vx, 0, vz);
        float ox = pos.x, oz = pos.z;
        pos.x += vx * dt;
        pos.z += vz * dt;
        if (world.city.wasser(pos.x, pos.z) && !world.city.wasser(ox, oz)) {
            pos.x = ox; pos.z = oz; // Autos fahren nicht ins Meer (Bruecken/Stege sind befahrbar)
            speed *= -0.25f; slip = 0; vx = vz = 0;
        }
        ch.blockcity.activities.Sprungschanzen.applyY(world, this, world.groundHeight(pos.x, pos.z, pos.y), dt);
        float dreh = world.city.resolveWagen(pos, yaw, length, width, ox, oz, driver != null && driver == world.player, normal);
        if (!Float.isNaN(dreh)) {
            yaw += dreh;
            float vn = vx * normal.x + vz * normal.z;
            if (vn < 0) {
                float impact = -vn;
                if (impact > 6f) damage((impact - 6f) * 3.5f, null);
                vx -= 1.25f * vn * normal.x;
                vz -= 1.25f * vn * normal.z;
                speed = vx * fx + vz * fz;
                slip = vx * fz - vz * fx;
            }
        }
    }

    @Override
    public void updateIdle(GameWorld world, float dt) {
        this.world = world;
        if (hornTimer > 0) hornTimer -= dt;
        if (exploded) wreckAge += dt;
        drift = driftWeg = 0;
        if (Math.abs(speed) < 0.03f && Math.abs(slip) < 0.03f && !stAir) {
            speed = slip = 0;
            vel.setZero();
        } else {
            float k = Math.max(0, 1 - (exploded ? 3f : 1.5f) * dt);
            speed *= k;
            float cut = grip * 0.5f * dt;
            slip -= MathUtils.clamp(slip, -cut, cut);
            latAcc = 0; steerIn = 0;
            integrate(world, dt);
        }
        animate(world, dt);
    }

    // ---------------- Kollisionen (von TrafficSystem aufgerufen) ----------------

    /** Weltgeschwindigkeit setzen (nach Stössen). */
    public void setWorldVel(float vx, float vz) {
        float fx = forwardX(), fz = forwardZ();
        speed = vx * fx + vz * fz;
        slip = vx * fz - vz * fx;
    }

    public float worldVx() { return forwardX() * speed + forwardZ() * slip; }
    public float worldVz() { return forwardZ() * speed - forwardX() * slip; }

    /** Radius der beiden Stosskreise (vorn/hinten). */
    public float bumperRadius() { return width * 0.5f * 0.95f; }

    /** Löst die Kollision zweier Autos (zwei Kreise pro Auto). Gibt die Aufprallstärke zurück (0 = keine). */
    public static float collide(Car a, Car b) {
        float ra = a.bumperRadius(), rb = b.bumperRadius();
        float oa = Math.max(0, a.length * 0.5f - ra), ob = Math.max(0, b.length * 0.5f - rb);
        float afx = a.forwardX(), afz = a.forwardZ(), bfx = b.forwardX(), bfz = b.forwardZ();
        float best = 0, bnx = 0, bnz = 0;
        for (int i = -1; i <= 1; i += 2) {
            float ax = a.pos.x + afx * oa * i, az = a.pos.z + afz * oa * i;
            for (int j = -1; j <= 1; j += 2) {
                float bx = b.pos.x + bfx * ob * j, bz = b.pos.z + bfz * ob * j;
                float dx = ax - bx, dz = az - bz;
                float rr = ra + rb;
                float d2 = dx * dx + dz * dz;
                if (d2 >= rr * rr) continue;
                float d = (float) Math.sqrt(d2);
                float pen = rr - d;
                if (pen > best) {
                    best = pen;
                    if (d < 1e-4f) { bnx = 1; bnz = 0; } else { bnx = dx / d; bnz = dz / d; }
                }
            }
        }
        if (best <= 0) return 0;
        float ma = a.mass, mb = b.mass, mt = ma + mb;
        float push = Math.min(best, 1.2f);
        a.pos.x += bnx * push * mb / mt; a.pos.z += bnz * push * mb / mt;
        b.pos.x -= bnx * push * ma / mt; b.pos.z -= bnz * push * ma / mt;
        float avx = a.worldVx(), avz = a.worldVz(), bvx = b.worldVx(), bvz = b.worldVz();
        float vrel = (avx - bvx) * bnx + (avz - bvz) * bnz;
        if (vrel >= 0) return 0;
        float e = 0.3f;
        float j = -(1 + e) * vrel / (1f / ma + 1f / mb);
        a.setWorldVel(avx + bnx * j / ma, avz + bnz * j / ma);
        b.setWorldVel(bvx - bnx * j / mb, bvz - bnz * j / mb);
        float impact = -vrel;
        if (impact > 4f) {
            float dmg = (impact - 4f) * 2.6f;
            a.damage(dmg * 2f * mb / mt, b);
            b.damage(dmg * 2f * ma / mt, a);
        }
        return impact;
    }

    // ---------------- Schaden ----------------

    @Override
    protected void onDeath(Actor source) {
        explode(source);
    }

    public void explode(Actor source) {
        if (exploded) return;
        exploded = true;
        dead = true;
        health = 0;
        sirenOn = false;
        speed *= 0.4f;
        applyBurnt();
        final GameWorld w = world;
        if (w == null) return;
        // Insassen
        Character d = driver;
        if (d != null) {
            if (!(d instanceof Player)) { driver = null; d.vehicle = null; d.pos.set(pos); }
            // Spieler ueberlebt die Explosion meist (wird aus dem Wrack geschleudert), NPCs nicht
            d.damage(d instanceof Player ? 65f : 1000f, source);
            if (d.dead) w.onActorKilled(d, source);
        }
        // Umgebung
        float r = 7f;
        if (!w.player.dead && w.player.vehicle != this) blast(w.player, r);
        for (int i = 0; i < w.npcs.size; i++) {
            Character c = w.npcs.get(i);
            if (c.vehicle == null && !c.dead && !c.kind && !(w.city.innen != null && w.city.innen.drin(c.pos))) blast(c, r);
        }
        for (int i = 0; i < w.vehicles.size; i++) {
            Vehicle v = w.vehicles.get(i);
            if (v == this || v.dead) continue;
            float dx = v.pos.x - pos.x, dz = v.pos.z - pos.z;
            float d2 = dx * dx + dz * dz;
            if (d2 < 36f) {
                float dd = (float) Math.sqrt(d2) + 0.01f;
                v.damage(30f * (1f - dd / 6f), this);
                if (v instanceof Car) {
                    Car cv = (Car) v;
                    cv.setWorldVel(cv.worldVx() + dx / dd * 4f, cv.worldVz() + dz / dd * 4f);
                }
            }
        }
    }

    private void blast(Actor a, float r) {
        float dx = a.pos.x - pos.x, dz = a.pos.z - pos.z;
        float d2 = dx * dx + dz * dz;
        if (d2 > r * r) return;
        float d = (float) Math.sqrt(d2);
        a.damage(80f * (1f - d / r), this);
        if (a instanceof Character) {
            Character c = (Character) a;
            c.knockdownTimer = Math.max(c.knockdownTimer, 2.5f);
            if (d > 0.01f) { c.vel.x += dx / d * 6f; c.vel.z += dz / d * 6f; }
            c.vel.y = 4f;
        }
        if (a.dead && world != null && a != world.player) world.onActorKilled(a, this);
    }

    private void applyBurnt() {
        if (burntApplied || instance == null) return;
        burntApplied = true;
        setMat("paint", 0.06f, 0.055f, 0.05f);
        setMat("glass", 0.02f, 0.02f, 0.02f);
        setMat("cargo", 0.08f, 0.07f, 0.06f);
        setMat("accent", 0.1f, 0.09f, 0.08f);
    }

    private void setMat(String id, float r, float g, float b) {
        com.badlogic.gdx.graphics.g3d.Material m = instance.getMaterial(id);
        if (m != null) m.set(ColorAttribute.createDiffuse(r, g, b, 1f));
    }

    // ---------------- Darstellung ----------------

    /** Für Autos von Mitspielern: Räder drehen und Karosserie neigen, ohne selber zu fahren. */
    protected final void animieren(float dt) { animate(world, dt); }
    protected final void verbrannt() { applyBurnt(); }
    /** Wucht der Explosion auf mich und auf alles, was dieses Gerät rechnet. */
    protected final void wucht() {
        if (!world.player.dead && world.player.vehicle != this) blast(world.player, 7);
        for (int i = 0; i < world.npcs.size; i++) { Character c = world.npcs.get(i); if (!(c instanceof ch.blockcity.netz.Fremd) && !(c instanceof ch.blockcity.netz.Mitspieler) && c.vehicle == null && !c.dead && !c.kind) blast(c, 7); }
        for (int i = 0; i < world.vehicles.size; i++) {
            Vehicle v = world.vehicles.get(i);
            float d = v.pos.dst(pos);
            if (v != this && !v.dead && d < 6 && !(v instanceof ch.blockcity.netz.Fremd) && !(v instanceof ch.blockcity.netz.Geist)) v.damage(30 * (1 - d / 6), this);
        }
    }
    private Material blauL, blauR; private boolean blauGesucht;
    protected final void blaulicht(boolean an, float zeit) {
        if (!blauGesucht && instance != null) { blauGesucht = true; blauL = instance.getMaterial("sirenL"); blauR = instance.getMaterial("sirenR"); }
        if (blauL != null && blauR != null) ch.blockcity.police.PoliceSystem.blinken(blauL, blauR, an, zeit);
    }

    private void animate(GameWorld world, float dt) {
        if (dt <= 0) return;
        float acc = (speed - prevSpeed) / dt;
        prevSpeed = speed;
        wheelSpin += speed / wheelRadius * dt;
        if (wheelSpin > 1000f) wheelSpin -= 1000f; else if (wheelSpin < -1000f) wheelSpin += 1000f;
        float k = Math.min(1f, 8f * dt);
        steerVis += (-steerIn * 0.5f - steerVis) * k;
        float rollTarget = MathUtils.clamp(latAcc * 0.0045f, -0.1f, 0.1f);
        float pitchTarget = MathUtils.clamp(-acc * 0.0025f, -0.06f, 0.06f);
        if (stAir) pitchTarget = -MathUtils.clamp(MathUtils.atan2(stVy, Math.max(Math.abs(speed), 4f)), -0.45f, 0.45f); // Nase folgt der Flugbahn (nur Optik)
        float k2 = Math.min(1f, (stAir ? 3f : 6f) * dt);
        // Die Karosserie federt: im Stand zittert der Motor, auf der Fahrt nicken die Unebenheiten mit
        float unruhe = Math.abs(speed) < 1 ? driver != null ? .0035f * MathUtils.sin(world.time * 41f) : 0 : Math.min(.016f, Math.abs(speed) * .0009f) * MathUtils.sin(pos.x * .9f + pos.z * 1.1f) * MathUtils.sin(pos.x * .31f - pos.z * .23f);
        feder += (unruhe - Math.abs(rollVis) * .12f - feder) * Math.min(1f, 14f * dt);
        rollVis += (rollTarget - rollVis) * k2;
        pitchVis += (pitchTarget - pitchVis) * k2;
    }

    private void tuerZeigen(boolean ja) { for (int k = 0; k < 2; k++) { Node n = k == 0 ? tuer : tuerloch; if (n != null) for (int i = 0; i < n.parts.size; i++) n.parts.get(i).enabled = ja; } }

    private void collectGlow(Node n) {
        for (int i = 0; i < n.parts.size; i++) {
            Material m = n.parts.get(i).material;
            if (m != null && (m == lightM || m == tailM)) glowParts.add(n.parts.get(i));
        }
        for (Node c : n.getChildren()) collectGlow(c);
    }

    /** Nodes, die per Skalierung 0.001 ausgeblendet sind, gar nicht erst zeichnen (spart Draw Calls). */
    private static void vis(Node n) {
        if (n == null) return;
        boolean on = n.scale.x > 0.01f;
        for (int i = 0; i < n.parts.size; i++) n.parts.get(i).enabled = on;
    }

    private float hangNick, hangRoll;
    /** Auf Hängen stelle ich das Auto auf die Höhe seiner vier Räder. */
    private void neigung() {
        float nick = 0, roll = 0;
        if (world != null && !stAir) {
            ch.blockcity.city.CityMap m = world.city;
            float fx = forwardX(), fz = forwardZ(), l = length * .36f, b = width * .45f;
            float vorn = m.boden(pos.x + fx * l, pos.z + fz * l), hinten = m.boden(pos.x - fx * l, pos.z - fz * l);
            float links = m.boden(pos.x + fz * b, pos.z - fx * b), rechts = m.boden(pos.x - fz * b, pos.z + fx * b);
            if (Math.abs(pos.y - m.boden(pos.x, pos.z)) < 1) {
                nick = -MathUtils.atan2(vorn - hinten, 2 * l);
                roll = MathUtils.atan2(links - rechts, 2 * b);
                // Auf einer Kuppe sinkt sonst der Bauch in den Boden
                instance.transform.val[com.badlogic.gdx.math.Matrix4.M13] += Math.max(0, (vorn + hinten) / 2 - pos.y);
            }
        }
        float k = Math.min(1, 12 * com.badlogic.gdx.Gdx.graphics.getDeltaTime());
        hangNick += (nick - hangNick) * k; hangRoll += (roll - hangRoll) * k;
        if (Math.abs(hangRoll) > .002f) instance.transform.rotate(Vector3.Z, hangRoll * MathUtils.radiansToDegrees);
        if (Math.abs(hangNick) > .002f) instance.transform.rotate(Vector3.X, hangNick * MathUtils.radiansToDegrees);
    }

    @Override
    public void syncInstance() {
        if (instance == null) return;
        float t = world != null ? world.time : 0f;
        instance.transform.setToTranslation(pos).rotate(Vector3.Y, yaw * MathUtils.radiansToDegrees);
        neigung();
        if (exploded) instance.transform.translate(0, -0.06f, 0).rotate(Vector3.Z, 7f).rotate(Vector3.X, 3f).scale(1f, 0.82f, 1f);
        else {
            if (aufbau != null && !stAir && !isAircraft()) { // nur der Aufbau neigt sich, die Räder stehen auf der Strasse
                qa.setFromAxisRad(Vector3.Z, rollVis); qb.setFromAxisRad(Vector3.X, pitchVis); aufbau.rotation.set(qa).mul(qb); aufbau.translation.set(0, feder, 0);
            } else {
                if (aufbau != null) { aufbau.rotation.idt(); aufbau.translation.setZero(); }
                if (rollVis != 0) instance.transform.rotate(Vector3.Z, rollVis * MathUtils.radiansToDegrees);
                if (pitchVis != 0) instance.transform.rotate(Vector3.X, pitchVis * MathUtils.radiansToDegrees);
            }
            if (tuerT > 0 && tuer != null) {
                tuerT -= Math.min(.05f, com.badlogic.gdx.Gdx.graphics.getDeltaTime()); tuerZeigen(tuerT > 0);
                float o = MathUtils.sin(MathUtils.PI * MathUtils.clamp(1 - tuerT / TUER, 0, 1)); tuer.rotation.setFromAxis(Vector3.Y, -66f * Math.min(1, o * 1.25f));
            }
        }
        float spinDeg = wheelSpin * MathUtils.radiansToDegrees;
        for (int i = 0; i < 6; i++) {
            Node n = wheels[i];
            if (n == null) continue;
            qa.setFromAxis(Vector3.X, spinDeg);
            if (i < 2 || type != null && type.style == VehicleType.STYLE_BIKE && i == 0) {
                qb.setFromAxis(Vector3.Y, steerVis * MathUtils.radiansToDegrees);
                n.rotation.set(qb).mul(qa);
            } else n.rotation.set(qa);
        }
        if (turm != null) turm.rotation.set(Vector3.Y, (turmYaw - yaw) * MathUtils.radiansToDegrees);
        // Rauch
        float hp = maxHealth > 0 ? health / maxHealth : 1f;
        boolean smoking = !exploded && hp < 0.4f && hp > 0;
        boolean fire = exploded;
        float hy = type != null ? 0.35f + type.bodyH : 1f;
        float hz = length * 0.28f;
        for (int i = 0; i < 3; i++) {
            Node n = smoke[i];
            if (n == null) continue;
            if (smoking || fire) {
                float ph = (t * (fire ? 1.1f : 0.8f) + i / 3f) % 1f;
                float s = (fire ? 0.6f : 0.25f) + ph * (fire ? 1.3f : 0.7f);
                n.translation.set((i - 1) * 0.35f * (fire ? 1.6f : 1f), hy + ph * (fire ? 3.5f : 2.2f), hz - i * (fire ? 0.9f : 0.2f));
                n.scale.set(s, s, s);
            } else n.scale.set(0.001f, 0.001f, 0.001f);
        }
        for (int i = 0; i < 2; i++) {
            Node n = flame[i];
            if (n == null) continue;
            if (fire) {
                float f = 0.5f + 0.5f * MathUtils.sin(t * (14f + i * 5f) + i * 2f);
                float s = 0.5f + f * 0.6f;
                n.translation.set(i == 0 ? -0.3f : 0.3f, hy + 0.1f + f * 0.3f, hz * (i == 0 ? 0.5f : -0.5f));
                n.scale.set(s, s * (1f + f), s);
            } else n.scale.set(0.001f, 0.001f, 0.001f);
        }
        // Blaulicht
        if (barR != null && barB != null) {
            boolean ph = ((int) (t * 6f) & 1) == 0;
            boolean on = sirenOn && !exploded;
            float sr = on && ph ? 1f : 0.001f, sb = on && !ph ? 1f : 0.001f;
            if (!on) { sr = 1f; sb = 1f; }
            barR.scale.set(sr, sr, sr);
            barB.scale.set(sb, sb, sb);
        }
        if (wheelsFar != null && world != null) {
            boolean far = pos.dst2(world.camera.cam.position) > 40f * 40f;
            if (far != farWheels) {
                farWheels = far;
                for (int i = 0; i < wheelsFar.parts.size; i++) wheelsFar.parts.get(i).enabled = far;
                for (Node n : wheels) if (n != null) for (int i = 0; i < n.parts.size; i++) n.parts.get(i).enabled = !far;
            }
        }
        if (world != null && glowParts.size > 0) { // tagsueber: Scheinwerfer/Ruecklichter in der Ferne weglassen (Draw Calls)
            boolean off = world.dayTime > 7f && world.dayTime < 17f && pos.dst2(world.camera.cam.position) > 70f * 70f;
            if (off != farGlow) { farGlow = off; for (int i = 0; i < glowParts.size; i++) glowParts.get(i).enabled = !off; }
        }
        vis(coneNode); vis(barR); vis(barB);
        for (Node n : smoke) vis(n);
        for (Node n : flame) vis(n);
        updateLooks();
        ch.blockcity.npc.Leib.rechne(instance);
    }

    /** Lage der Karosserie samt Federung und Neigung, für alles, was daran angeschraubt ist. */
    public com.badlogic.gdx.math.Matrix4 karosserie(com.badlogic.gdx.math.Matrix4 aus) { aus.set(instance.transform); return aufbau == null ? aus : aus.mul(aufbau.globalTransform); }

    @Override
    public boolean showsRider() { return type != null && type.style == VehicleType.STYLE_BIKE && !exploded; }

    /** Lack dunkler/rostiger bei Schaden, Scheinwerfer + Lichtkegel nachts, kaputte Lichter bei wenig Leben. */
    private void updateLooks() {
        if (world == null) return;
        float hp = maxHealth > 0 ? health / maxHealth : 1f;
        if (paintM != null && !burntApplied) {
            float b = Math.round(hp * 8f) / 8f;
            if (b != lastHp) {
                lastHp = b;
                float k = 0.5f + 0.5f * b, rust = Math.max(0f, 0.75f - b) * 0.9f;
                ColorAttribute ca = (ColorAttribute) paintM.get(ColorAttribute.Diffuse);
                if (ca != null) ca.color.set(basePaint.r * k, basePaint.g * k, basePaint.b * k, 1f).lerp(0.22f, 0.17f, 0.13f, 1f, rust);
            }
        }
        float n = ch.blockcity.vehicles.VehicleLights.night(world.dayTime);
        boolean broken = exploded || hp < 0.3f;
        float level = driver != null && !broken ? Math.round(Math.min(1f, n * 1.6f) * 16f) / 16f : 0f;
        if (level != lastLight || broken != lastBroken) {
            lastLight = level; lastBroken = broken;
            if (lightM != null) {
                ColorAttribute d = (ColorAttribute) lightM.get(ColorAttribute.Diffuse), e = (ColorAttribute) lightM.get(ColorAttribute.Emissive);
                if (broken) d.color.set(0.22f, 0.22f, 0.22f, 1f); else d.color.set(1f, 0.95f, 0.7f, 1f);
                if (e != null) e.color.set(level, level * 0.95f, level * 0.7f, 1f);
            }
            if (tailM != null) {
                ColorAttribute d = (ColorAttribute) tailM.get(ColorAttribute.Diffuse), e = (ColorAttribute) tailM.get(ColorAttribute.Emissive);
                if (broken) d.color.set(0.2f, 0.05f, 0.05f, 1f); else d.color.set(0.8f, 0.05f, 0.05f, 1f);
                if (e != null) e.color.set(level * 0.75f, 0f, 0f, 1f);
            }
            if (coneM != null) {
                BlendingAttribute ba = (BlendingAttribute) coneM.get(BlendingAttribute.Type);
                if (ba != null) ba.opacity = 0.55f * level;
            }
        }
        if (coneNode != null) {
            boolean on = lastLight > 0f && world.player.pos.dst2(pos) < 90f * 90f;
            if (on != lastCone) { lastCone = on; float sc = on ? 1f : 0.001f; coneNode.scale.set(sc, sc, sc); }
        }
        if (signM != null) {
            float sn = exploded ? 0f : Math.round(n * 8f) / 8f;
            if (sn != lastSign) {
                lastSign = sn;
                ColorAttribute e = (ColorAttribute) signM.get(ColorAttribute.Emissive);
                if (e != null) e.color.set(sn, sn * 0.9f, sn * 0.5f, 1f);
            }
        }
    }

    @Override
    public float cameraDistance() { return type != null ? 7.5f + length * 0.35f : 9f; }

    @Override
    public float cameraHeight() { return type != null ? 2.6f + type.bodyH + type.cabinH * 0.5f : 3.5f; }

    /** Steht auf dieser Seite eine Wand oder ein Geländer, steige ich auf der anderen aus. */
    @Override public Vector3 exitPosition(Vector3 out) {
        super.exitPosition(out);
        if (world == null) return out;
        float dx = out.x - pos.x, dz = out.z - pos.z, l = (float) Math.sqrt(dx * dx + dz * dz);
        aus.set(pos.x, pos.y + .6f, pos.z);
        if (world.city.raycast(aus, richtung.set(dx / l, 0, dz / l), l + .3f) < l + .3f && world.city.raycast(aus, richtung.scl(-1), l + .3f) >= l + .3f) { out.x = pos.x - dx; out.z = pos.z - dz; }
        return out;
    }
    private static final Vector3 aus = new Vector3(), richtung = new Vector3();
}
