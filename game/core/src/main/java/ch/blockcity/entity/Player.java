package ch.blockcity.entity;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.input.Controls;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Die Spielfigur. Laufen relativ zur Kamera, Ein-/Aussteigen, Tod und Respawn. */
public class Player extends Character {
    /** Läuft ab, nachdem ich einen Schlag abgefangen habe. Schlage ich in dieser Zeit zurück, ist es ein Konter. */
    public float konterZeit;
    /** So viele Fallschirme trage ich bei mir. */
    public int fallschirme;
    /** Jetpack gekauft, umgeschnallt und gerade am Schieben. */
    public boolean jetpack, jetpackAn = true, duese;
    private float luftzeit;
    private boolean jumpHeld;
    private float jumpBuffer, coyote;
    public float walkSpeed = 4.5f, runSpeed = 8.5f;
    public float respawnTimer;
    /** Wird vom Waffensystem gesetzt, wenn gerade gezielt/geschossen wird. */
    public boolean aiming;
    public float armor; // 0..100
    /** Beim Coiffeur gewählte Haarfarbe, -1 = noch nie dort gewesen. */
    public int haarfarbe = -1;

    /** Schnitt aus HumanLook, Bart 0 bis 2. Hut und Brille merke ich mir hier, damit der Coiffeur sie nicht verliert. */
    public int frisur = HumanLook.SHORT, bart, hut, brille;
    public void frisieren(int schnitt, int neuerBart) { frisur = schnitt; bart = neuerBart; HumanLook.kopf(instance, frisur, bart, hut, brille); }
    public void aufsetzen(int neuerHut, int neueBrille) { hut = neuerHut; brille = neueBrille; HumanLook.kopf(instance, frisur, bart, hut, brille); }

    public void haare(int rgb) {
        haarfarbe = rgb;
        var m = rgb < 0 || instance == null ? null : instance.getMaterial("hair");
        if (m != null) m.set(com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute.createDiffuse((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, 1));
    }

    /** Von Systemen jeden Frame gesetzt, wenn E gerade für etwas anderes gebraucht wird (Shop, Missionsmarker). */
    public boolean actionClaimed;
    /** Beschriftung des Aktionsknopfs, wenn ein System die Aktion beansprucht (z.B. "LADEN"). */
    public String actionLabel;
    /** Aus dem Vorframe: Aktion ist beansprucht (fuer den Touch-Knopf) und deren Label. */
    public boolean actionContext;
    public String actionContextLabel;
    /** Fahrzeug in Reichweite zum Einsteigen (zu Fuss) oder null. */
    public Vehicle reachVehicle;
    public static final float ENTER_RANGE = 4.5f, ENTER_MAX_SPEED = 19.5f;
    /** Schwimmt gerade (Wasserzelle, zu Fuss). */
    public boolean swimming;
    public float swimTime;
    private boolean swimWarned;
    /** Ich sitze in der Rakete oder spiele Mondgolf: unsichtbar für Treffer, die Eingaben landen in steuerX, steuerY und steuerFeuer. */
    public boolean verreist;
    public float steuerX, steuerY;
    public boolean steuerFeuer;
    private final Vector3 tmp = new Vector3();

    public Player(GameWorld world) {
        initModel(world, new Color(0.9f, 0.9f, 0.95f, 1), new Color(0.15f, 0.25f, 0.55f, 1), null);
        instance.getMaterial("hair").set(com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute.createDiffuse(new Color(0.1f, 0.07f, 0.05f, 1)));
        maxHealth = health = 200f; // +100 %
    }

    /** Systeme rufen das statt actionClaimed = true auf: Aktion beanspruchen, Knopf zeigt dann das Label. */
    public void claimAction(String label) { actionClaimed = true; actionLabel = label; }

    /** Naechstes einsteigbares Fahrzeug (auch fahrende bis ca. 70 km/h; Position leicht vorausgesagt). */
    public Vehicle findEnterable(GameWorld world) {
        Vehicle best = null; float bd = ENTER_RANGE * ENTER_RANGE;
        for (int i = 0, n = world.vehicles.size; i < n; i++) {
            Vehicle v = world.vehicles.get(i);
            if (v.dead || v.removed || v == vehicle || v.display) continue;
            if (Math.abs(v.speed) > ENTER_MAX_SPEED) continue;
            float look = 0.35f * v.speed;
            float cx = v.pos.x + v.forwardX() * look, cz = v.pos.z + v.forwardZ() * look;
            float dx = cx - pos.x, dz = cz - pos.z;
            float d2 = dx * dx + dz * dz;
            float dy = v.pos.y - pos.y;
            if (dy > 3f || dy < -3f) continue;
            float d0x = v.pos.x - pos.x, d0z = v.pos.z - pos.z;
            d2 = Math.min(d2, d0x * d0x + d0z * d0z);
            // Abstand zur Fahrzeugkarosserie (Rechteck) statt zur Mitte: lange Fahrzeuge (Bus, Laster) sind auch am Ende erreichbar
            float fxv = v.forwardX(), fzv = v.forwardZ();
            float lz = -d0x * fxv - d0z * fzv, lx = -d0x * fzv + d0z * fxv;
            float ex = Math.max(0f, Math.abs(lx) - v.width * 0.5f), ez = Math.max(0f, Math.abs(lz) - v.length * 0.5f);
            float e2 = (ex * ex + ez * ez) * 1.0f;
            float edge = 3.2f;
            if (e2 < edge * edge) d2 = Math.min(d2, e2);
            if (d2 < bd) { bd = d2; best = v; }
        }
        return best;
    }

    @Override
    protected boolean aimingPose() { return aiming; }

    @Override
    public void damage(float amount, Actor source) {
        if (dead || verreist) return;
        if (ch.blockcity.activities.Cheats.god) return;
        amount *= ch.blockcity.world.Falke.schutz(source, this);
        if (nahkampf == 1 && aiming && punchTimer <= 0f && source instanceof Character && source != this && source.pos.dst2(pos) < 6.5f) {
            // Deckung mit den Fäusten: Schläge von vorn kommen nur noch schwach durch
            float dx = source.pos.x - pos.x, dz = source.pos.z - pos.z;
            if (dx * forwardX() + dz * forwardZ() > 0.4f * (float) Math.sqrt(dx * dx + dz * dz)) { amount *= 0.35f; konterZeit = 0.7f; }
        }
        if (armor > 0) {
            float absorbed = Math.min(armor, amount * 0.6f);
            armor -= absorbed;
            amount -= absorbed;
        }
        super.damage(amount, source);
    }

    /** Ein Sturz geht direkt auf die Gesundheit, die Weste hilft nicht. */
    @Override
    protected void aufprall(GameWorld world, float hoehe) {
        if (ch.blockcity.activities.Cheats.god) return;
        float weste = armor;
        armor = 0;
        super.aufprall(world, hoehe);
        armor = weste;
        if (hoehe > STURZ_FREI) world.camera.shake(Math.min(0.7f, hoehe * 0.04f));
    }

    /** Ein Freund ist nah genug, um mir aufzuhelfen. */
    public boolean wartetAufHilfe;
    @Override
    protected void onDeath(Actor source) {
        respawnTimer = 4f;
        if (ch.blockcity.debug.TestScenario.instance != null) { System.out.println("[SCN] PLAYER DIED at " + pos + " source=" + (source == null ? "null" : source.getClass().getSimpleName()) + " veh=" + vehicle); new Throwable().printStackTrace(System.out); } // [DEBUG]
    }

    public void update(GameWorld world, Controls c, float dt) {
        boolean claimed = actionClaimed;
        actionContext = claimed; actionContextLabel = actionLabel;
        actionClaimed = false; actionLabel = null;
        reachVehicle = null;
        duese = false;
        if (verreist) {
            steuerX = c.moveX; steuerY = c.moveY; steuerFeuer = c.fire;
            c.fire = c.aimPressed = c.weaponNextPressed = c.weaponPrevPressed = c.reloadPressed = c.jump = false;
            vel.setZero();
            return;
        }
        if (dead) {
            if (vehicle != null) exitVehicle(world);
            respawnTimer -= dt;
            vel.setZero();
            if (respawnTimer <= 0) world.respawnPlayer();
            return;
        }
        if (vehicle != null) {
            swimPose = false;
            vehicle.updateDriven(world, c, dt);
            pos.set(vehicle.pos);
            yaw = vehicle.yaw;
            if (c.actionPressed && !claimed && !vehicle.isAircraftAirborne()) {
                if (Math.abs(vehicle.speed) < 8f) { exitVehicle(world); c.actionPressed = false; } // sonst steige ich beim Freund im selben Bild wieder ein
                else world.toast("Zu schnell zum Aussteigen!", 1.2f);
            }
            if (vehicle != null && vehicle.dead) exitVehicle(world);
            return;
        }
        if (knockdownTimer > 0) { // Nach einem harten Sturz liege ich kurz am Boden
            knockdownTimer -= dt;
            moveWithVelocity(world, 0, 0, dt);
            return;
        }
        if (world.city.fremd != null && world.city.fremd.schwerkraft() == 0) { schweben(world, c, dt); return; }
        if (ch.blockcity.spass.Luft.steuern(world, this, c, dt)) { reachVehicle = null; return; }
        boolean drin = world.city.innen != null && world.city.innen.drin(pos);
        Vehicle reach = drin ? null : findEnterable(world); // im Haus erreiche ich kein Auto durch die Wand
        reachVehicle = reach;
        if (c.actionPressed && !claimed && reach != null) { enterVehicle(world, reach); return; }
        // Laufen relativ zur Kamera
        float mx = c.moveX, my = c.moveY;
        float len = (float) Math.sqrt(mx * mx + my * my);
        if (len > 1) { mx /= len; my /= len; len = 1; }
        if (ch.blockcity.world.Falke.steuern(world, this, c, dt, drin)) return;
        boolean run = c.sprint || len > 0.85f;
        // Auf einem Deck, Steg oder Ponton über dem Wasser stehe ich und schwimme nicht
        swimming = world.city.tileAt(pos.x, pos.z) == CityMap.WATER && pos.y < 0.5f && world.city.oben(pos.x, pos.z, pos.y + .45f) < pos.y - .4f;
        swimPose = swimming;
        float speed = (run ? runSpeed : walkSpeed) * len * (swimming ? 0.38f : 1f) * (drin ? 0.62f : 1f);
        if (drin) speed = Math.min(speed, 7f);
        float cy = world.camera.yaw;
        // Kamera schaut in Richtung (sin(cy), cos(cy)); rechts davon ist (-cos(cy), sin(cy))
        float fx = MathUtils.sin(cy), fz = MathUtils.cos(cy);
        float rx = -fz, rz = fx;
        float wx = 0, wz = 0;
        if (len > 0.05f) {
            float dx = fx * my + rx * mx, dz = fz * my + rz * mx;
            float dl = (float) Math.sqrt(dx * dx + dz * dz);
            // Steile Hänge kosten Tempo
            float steig = onGround ? (world.city.boden(pos.x + dx / dl, pos.z + dz / dl) - world.city.boden(pos.x, pos.z)) : 0;
            speed *= MathUtils.clamp(1 - .55f * steig, .35f, 1.12f);
            wx = dx / dl * speed; wz = dz / dl * speed;
        }
        // Sprung: nur beim Drücken (nicht Dauerhüpfen beim Halten), kurz gepuffert und mit Kulanz an Kanten,
        // damit ein Tipp auf unebenem Boden (Trottoirkante, Brücke, Rampe) nicht verloren geht
        if (c.jump && !jumpHeld) jumpBuffer = 0.18f;
        jumpHeld = c.jump;
        if (onGround) coyote = 0.12f; else coyote -= dt;
        if (jumpBuffer > 0f) jumpBuffer -= dt;
        if (jumpBuffer > 0f && coyote > 0f && !swimming && vel.y <= 0.5f) { 
            vel.y = 7.5f; onGround = false; jumpBuffer = 0f; coyote = 0f;
            if (len > 0.05f) { vel.x = wx * 1.12f; vel.z = wz * 1.12f; } // Schwung aus dem Lauf mitnehmen
        }
        // Jetpack: antippen heisst springen, halten heisst fliegen
        luftzeit = onGround || swimming ? 0 : luftzeit + dt;
        duese = false;
        if (jetpack && jetpackAn && !drin && world.city.fremd == null && !swimming) {
            if (c.jump && luftzeit > .22f) {
                duese = true;
                vel.y = Math.min(vel.y + 48 * dt, pos.y > world.city.boden(pos.x, pos.z) + 170 ? 0 : 9);
            }
            if (!onGround && luftzeit > .22f) { float fl = 2.1f; wx *= fl; wz *= fl; if (vel.y < -9) vel.y = Math.min(-9, vel.y + 60 * dt); }
        }
        moveWithVelocity(world, wx, wz, dt);
        if (aiming || world.camera.firstPerson(world)) yaw = cy; // beim Zielen und in der Ego-Perspektive in Blickrichtung drehen
        // Im Wasser: schwimmen (langsam), erst nach ~30 s Erschöpfung gibt es Schaden
        if (swimming) {
            swimTime += dt;
            if (swimTime > 22f && !swimWarned) { swimWarned = true; world.toast("Deine Kräfte lassen nach! Schwimm ans Ufer!", 3f); }
            if (swimTime > 30f) damage(8f * dt, null);
        } else { swimTime = Math.max(0f, swimTime - 4f * dt); if (swimTime < 5f) swimWarned = false; }
    }

    /** Schwerelos: Der Joystick schiebt mich in Blickrichtung, SPRUNG hebt mich an. */
    private void schweben(GameWorld world, Controls c, float dt) {
        c.fire = c.aimPressed = c.weaponNextPressed = c.weaponPrevPressed = false;
        boolean nass = world.city.fremd.wasser();
        float cy = world.camera.yaw, cp = -world.camera.pitch + (world.camera.firstPerson(world) ? 0 : .3f);
        float fx = MathUtils.sin(cy), fz = MathUtils.cos(cy), schub = (nass ? 15 : 9) * dt, vor = MathUtils.cos(cp) * c.moveY;
        vel.add((fx * vor - fz * c.moveX) * schub, MathUtils.sin(cp) * c.moveY * schub + (c.jump ? schub * .8f : 0), (fz * vor + fx * c.moveX) * schub);
        vel.scl(1 - Math.min(1, 1.1f * dt));
        vel.limit(nass ? 11 : 7);
        pos.mulAdd(vel, dt);
        world.city.fremd.schweben(pos, vel, .55f);
        onGround = false; swimming = false; swimPose = nass && vel.len2() > 4;
        yaw = lerpAngle(yaw, cy, Math.min(1, 5 * dt));
    }

    public void enterVehicle(GameWorld world, Vehicle v) {
        if (v instanceof ch.blockcity.netz.FremdAuto f && ch.blockcity.netz.Netz.inst != null) v = ch.blockcity.netz.Netz.inst.umfeld.nehmen(f);
        if (v.driver != null && v.driver != this) {
            // Fahrer rauswerfen (Carjacking)
            Character d = v.driver;
            d.vehicle = null;
            v.exitPosition(d.pos);
            d.knockdownTimer = 1.5f;
            world.onCarjack(v, d);
        }
        vehicle = v;
        v.driver = this; v.tuerAuf();
        world.onPlayerEnteredVehicle(v);
    }

    public void exitVehicle(GameWorld world) {
        if (vehicle == null) return;
        Vehicle v = vehicle; v.tuerAuf();
        v.exitPosition(tmp);
        v.driver = null;
        vehicle = null;
        pos.set(tmp.x, tmp.y, tmp.z);
        world.city.resolveCircle(pos, radius, null);
        vel.setZero();
    }

    @Override
    public void syncInstance() {
        if (swimming && vehicle == null) { // tief im Wasser: Körper abgesenkt, leichtes Wippen
            float oy = pos.y;
            pos.y -= 0.85f - 0.04f * MathUtils.sin(swimTime * 3f);
            super.syncInstance();
            pos.y = oy;
            return;
        }
        super.syncInstance();
        GameWorld welt = ch.blockcity.activities.Cheats.world; float neig = ch.blockcity.world.Falke.neigung(welt) + ch.blockcity.spass.Luft.neigung(welt);
        if (neig > .5f && vehicle == null && instance != null) instance.transform.translate(0, .9f, 0).rotate(Vector3.Z, ch.blockcity.spass.Luft.schraeg(welt)).rotate(Vector3.X, neig).translate(0, -.9f, 0);
    }

    /** Im Flug mit dem Anzug: Arme nach hinten, Beine gestreckt. */
    /** Läuft ab, solange ich giesse: beide Hände an der Kanne, leicht vorgebeugt. */
    public float giesst;
    @Override protected void stellen(float t, float tempo) {
        if (giesst > 0) {
            giesst -= com.badlogic.gdx.Gdx.graphics.getDeltaTime();
            pose[ARM_L] = -52; pose[ARM_R] = -56; pose[ELL_L] = -38; pose[ELL_R] = -30; pose[SEIT_L] = pose[SEIT_R] = -13; pose[BEUGE] = 13; pose[DREH] = 7 * com.badlogic.gdx.math.MathUtils.sin(t * 3.4f); pose[KNIE_L] = pose[KNIE_R] = 9; pose[BEIN_L] = pose[BEIN_R] = -6; pose[HOCH] = -.015f;
            return;
        }
        if (ch.blockcity.spass.Luft.fliegt() && vehicle == null) { // Wingsuit: Arme und Beine gespreizt
            float z = MathUtils.sin(t * 9) * 2; pose[ARM_L] = pose[ARM_R] = z; pose[SEIT_L] = pose[SEIT_R] = 62 + z; pose[ELL_L] = pose[ELL_R] = 0; pose[BEIN_L] = pose[BEIN_R] = 6; pose[KNIE_L] = pose[KNIE_R] = 6; pose[BEUGE] = 0; nickZiel = -30; return;
        }
        if (!ch.blockcity.world.Falke.fliegt() || vehicle != null) return;
        float k = Math.min(1, tempo / 25), w = MathUtils.sin(t * 5) * 3;
        pose[ARM_L] = pose[ARM_R] = 8 + 14 * k + w; pose[SEIT_L] = pose[SEIT_R] = 34 - 14 * k; pose[ELL_L] = pose[ELL_R] = -14 + 8 * k;
        pose[BEIN_L] = 6 + w; pose[BEIN_R] = 2 - w; pose[KNIE_L] = 14 - 10 * k; pose[KNIE_R] = 22 - 16 * k; pose[BEUGE] = 0;
        nickZiel = 0;
    }
}
