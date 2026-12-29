package ch.blockcity.render;

import ch.blockcity.GameWorld;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.ui.Settings;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/**
 * Third-Person-Kamera. yaw = Blickrichtung (gleiche Konvention wie Actor.yaw).
 * Extras: {@link #shake(float)} (Explosionen, Treffer), FOV-Kick bei hoher Geschwindigkeit,
 * Orbit-Modus für den Titelbildschirm ({@link #orbit}).
 */
public class CameraController {
    public final PerspectiveCamera cam;
    public float yaw, pitch = 0.32f;
    public float distance = 6f, height = 2.2f;
    /** Basis-Sichtfeld in Grad (FOV-Kick wird addiert). */
    public float baseFov = 67f;
    /** Zusätzliches FOV, das Module pro Frame setzen können (z.B. Zielen = negativ). Wird jeden Frame auf 0 zurückgesetzt. */
    public float fovOffset;
    /** Vom Waffensystem pro Frame gesetzt: Über-die-Schulter-Kamera (zielen). */
    public boolean shoulderWanted;
    private float shoulder;
    /** 0 = draussen, 1 = im Haus. Dazwischen fährt die Kamera weich heran. */
    private float innen;
    /**
     * Seit 3.3 bleibt die Kamera auch in engen Zimmern auf Abstand und schaut wie bei einem Puppenhaus durch die Wand:
     * alles zwischen ihr und der Figur schneide ich mit der vorderen Bildebene weg. Die Figur ist darum immer zu sehen.
     */
    public boolean schnitt;
    private static final float NAH = 2.15f;
    /** Zielmodus: Sichtfeld-Faktor (1 = normal), vom Waffensystem pro Frame via requestAim gesetzt, geglaettet in aimZoom. */
    private float aimZoomWanted = 1f, aimZoom = 1f;

    /** Zielmodus fuer diesen Frame: Ueber-die-Schulter-Kamera und Zoom (fovMul < 1 = naeher). */
    public void requestAim(float fovMul) { shoulderWanted = true; aimZoomWanted = fovMul; }

    private void updateAimZoom(float dt, boolean onFoot) {
        aimZoom += ((onFoot ? aimZoomWanted : 1f) - aimZoom) * Math.min(1f, 9f * Math.min(dt, 0.1f));
        aimZoomWanted = 1f;
    }

    /** Orbit-Modus (Titelbildschirm): Kamera kreist langsam um orbitCenter. */
    public boolean orbit;
    public final Vector3 orbitCenter = new Vector3();
    public float orbitAngle, orbitRadius = 70f, orbitHeight = 45f, orbitSpeed = 0.05f;

    /** Zeit seit letzter manueller Drehung (für automatisches Ausrichten im Auto). */
    private float sinceLook = 10f;
    private float trauma, shakeTime, fovKick;
    private final Vector3 target = new Vector3(), desired = new Vector3(), dir = new Vector3(), smoothTarget = new Vector3();
    private boolean hasSmooth;

    // [MINIGAMES] Kamera-Override (Basketball/Bowling): feste Kamera statt Verfolgerkamera
    public boolean override;
    public final Vector3 overridePos = new Vector3(), overrideLook = new Vector3(), overrideUp = new Vector3(0, 1, 0);
    public float overrideFov = 60f;

    public CameraController() {
        cam = new PerspectiveCamera(67, 1280, 720);
        cam.near = 0.3f;
        cam.far = 420f;
    }

    public void resize(int w, int h) {
        cam.viewportWidth = w; cam.viewportHeight = h;
        cam.update();
    }

    /**
     * Kamera wackeln lassen. intensity 0..1 (0.2 = leichter Treffer, 0.6 = Explosion in der Nähe, 1 = sehr stark).
     * Mehrere Aufrufe addieren sich (max. 1).
     */
    public void shake(float intensity) {
        trauma = Math.min(1f, trauma + Math.max(0f, intensity));
    }

    public float wackelt() { return trauma; }

    /** Explosion bei pos: Wackeln abhängig von der Distanz zur Kamera. */
    public void shakeAt(Vector3 pos, float intensity, float radius) {
        float d = pos.dst(cam.position);
        if (d < radius) shake(intensity * (1f - d / radius));
    }

    public void snapTo(GameWorld w) {
        yaw = w.player.yaw;
        hasSmooth = false;
        update(w, 10f);
    }

    private static float fakeGx, fakeGy; private static boolean fakeInit;
    private boolean gyroOff;

    /** Gyroskop-Blick (Landscape): addiert Drehraten (rad/s) * dt * Empfindlichkeit zu yaw/pitch, wie das Touch-Ziehen. Debug: Env BLOCKCITY_FAKEGYRO="x,y". */
    private void applyGyro(float dt) {
        if (!fakeInit) {
            fakeInit = true;
            String e = System.getenv("BLOCKCITY_FAKEGYRO");
            if (e != null) try { String[] p = e.split(","); fakeGx = Float.parseFloat(p[0].trim()); fakeGy = Float.parseFloat(p[1].trim()); Settings.gyro = true; } catch (RuntimeException ignored) { }
        }
        if (!Settings.gyro || gyroOff) return; // im Fahrzeug folgt die Kamera dem Auto, Gyro aus
        float gx, gy;
        if (fakeGx != 0f || fakeGy != 0f) { gx = fakeGx; gy = fakeGy; }
        else if (com.badlogic.gdx.Gdx.input.isPeripheralAvailable(com.badlogic.gdx.Input.Peripheral.Gyroscope)) {
            gx = com.badlogic.gdx.Gdx.input.getGyroscopeX(); gy = com.badlogic.gdx.Gdx.input.getGyroscopeY();
        } else return;
        if (com.badlogic.gdx.Gdx.input.getRotation() == 270) { gx = -gx; gy = -gy; } // Handy andersherum gedreht
        if (Math.abs(gx) < 0.02f) gx = 0f;
        if (Math.abs(gy) < 0.02f) gy = 0f;
        float k = dt * Settings.gyroSens;
        yaw += gx * k;                       // Handy nach rechts drehen: gyroX < 0 -> yaw sinkt (wie Ziehen nach rechts)
        pitch = MathUtils.clamp(pitch - gy * k * (Settings.invertGyro ? -1f : 1f), -0.2f, 1.2f); // Handy nach oben kippen: gyroY > 0 -> hochschauen
        if (Math.abs(gx) > 0.4f || Math.abs(gy) > 0.4f) sinceLook = 0f;
    }

    /** Wie knapp der Platz hinter der Figur ist, 0..1. */
    private float eng;

    public void update(GameWorld w, float dt) {
        if (orbit) { updateOrbit(dt); return; }
        if (override) { // [MINIGAMES]
            cam.position.set(overridePos);
            cam.direction.set(overrideLook).sub(overridePos).nor();
            cam.up.set(overrideUp);
            cam.fieldOfView = overrideFov; cam.near = 0.15f;
            hasSmooth = false;
            cam.update();
            return;
        }
        if (w.controls.camPressed) {
            Settings.firstPerson = !Settings.firstPerson;
            Settings.save();
            pitch = Settings.firstPerson ? 0.05f : 0.32f;
            hasSmooth = false;
            w.toast(Settings.firstPerson ? "Ego-Perspektive" : "Kamera hinter der Figur", 1.2f);
        }
        boolean fp = firstPerson(w);
        float sens = 0.005f * Settings.sensitivity * (aimZoom < .4f ? .1f + aimZoom * .7f : 0.4f + 0.6f * aimZoom);
        if (w.controls.lookDX != 0 || w.controls.lookDY != 0 || w.player.vehicle instanceof ch.blockcity.netz.Geist && w.controls.fire) sinceLook = 0; else sinceLook += dt;
        yaw -= w.controls.lookDX * sens;
        float dy = w.controls.lookDY * sens * (Settings.invertLook ? -1f : 1f);
        pitch = MathUtils.clamp(pitch + dy, fp ? -1.3f : -0.2f, fp ? 1.3f : 1.2f);
        Vehicle v = w.player.vehicle;
        gyroOff = v != null;
        applyGyro(dt);
        if (fp) { updateFirstPerson(w, v, dt); return; }
        ch.blockcity.innen.Raum raum = v == null ? w.city.innen : null;
        boolean drin = raum != null && raum.drin(w.player.pos);
        innen += ((drin ? 1f : 0f) - innen) * Math.min(1f, (dt >= 1f ? 1f : 6f * dt));
        cam.near = raum != null && raum.imHaus(cam.position.x, cam.position.z) ? 0.08f : 0.3f;

        float dist = distance, h = height;
        float speedKick = 0f;
        if (v != null) {
            target.set(v.pos).add(0, 1.5f, 0);
            dist = v.cameraDistance(); h = v.cameraHeight();
            // Im Fahrzeug automatisch hinter das Auto schwenken
            if (sinceLook > 1.2f && (Math.abs(v.speed) > 2f || v.isAircraft())) {
                // Im Drift schaue ich dorthin, wohin der Wagen rutscht. So sehe ich, wie quer er steht
                float hin = v instanceof ch.blockcity.entity.Car q && (q.drift > 0 || q.stAir) && q.speed > 4 ? v.yaw + .8f * MathUtils.atan2(q.slip, q.speed) : v.yaw;
                yaw = ch.blockcity.entity.Character.lerpAngle(yaw, hin, Math.min(1f, 2.5f * dt));
            }
            float sp = Math.abs(v.speed);
            if (sp > 14f) speedKick = Math.min(14f, (sp - 14f) * 0.45f);
            // bei hoher Geschwindigkeit etwas weiter weg
            dist += Math.min(2.5f, sp * 0.05f);
        } else {
            target.set(w.player.pos).add(0, 1.6f, 0);
            dist = MathUtils.lerp(dist, 3.1f, shoulder); h = MathUtils.lerp(h, 1.3f, shoulder);
            // Im Haus sitzt die Kamera nah hinter der Schulter
            dist = MathUtils.lerp(dist, MathUtils.lerp(2.7f, 1.8f, shoulder), innen); h = MathUtils.lerp(h, 0.3f, innen);
        }
        // Ziel leicht glätten (gegen Ruckeln bei Stufen/Kollisionen), aber nicht seitlich schwammig
        if (!hasSmooth || dt >= 1f || smoothTarget.dst2(target) > 100f) { smoothTarget.set(target); hasSmooth = true; }
        else {
            boolean flug = v == null && (ch.blockcity.world.Falke.fliegt() || ch.blockcity.spass.Luft.fliegt()); // bei 180 m/s hängt die Kamera sonst weit zurück
            float ky = flug ? 1 : Math.min(1f, 12f * dt), kxz = flug ? 1 : Math.min(1f, 30f * dt);
            smoothTarget.x += (target.x - smoothTarget.x) * kxz;
            smoothTarget.z += (target.z - smoothTarget.z) * kxz;
            smoothTarget.y += (target.y - smoothTarget.y) * ky;
        }
        target.set(smoothTarget);
        shoulder += ((shoulderWanted && v == null ? 1f : 0f) - shoulder) * Math.min(1f, 7f * Math.min(dt, 0.1f));
        shoulderWanted = false;
        if (shoulder > 0.005f) { target.x += MathUtils.cos(yaw) * 0.85f * shoulder; target.z -= MathUtils.sin(yaw) * 0.85f * shoulder; } // Kamera über der Waffenschulter (Waffe bleibt sichtbar)

        if (drin) target.y += 0.26f * eng * innen; // in engen Zimmern schaue ich über die Schulter hinweg
        if (drin) { // Schulterversatz nur so weit, wie neben der Figur Platz ist
            float vx = MathUtils.cos(yaw), vz = -MathUtils.sin(yaw), weit = (0.62f + 0.12f * eng) * innen * (1f - shoulder * 0.4f);
            float ox = smoothTarget.x, oz = smoothTarget.z;
            float frei = raum.strahl(ox, target.y, oz, vx, 0, vz, weit + 0.3f, true, w.city.innenZu) - 0.3f;
            target.x = ox + vx * Math.max(0f, Math.min(weit, frei)); target.z = oz + vz * Math.max(0f, Math.min(weit, frei));
        }
        float cp = MathUtils.cos(pitch), sp = MathUtils.sin(pitch);
        dir.set(-MathUtils.sin(yaw) * cp, sp, -MathUtils.cos(yaw) * cp); // vom Ziel zur Kamera
        float hitDist = w.city.raycastKamera(target, dir, dist + h * 0.5f);
        // Ich berücksichtige auch die Wände begehbarer Gebäude.
        hitDist = w.city.raycastBoxes(target.x, target.y, target.z, dir.x, dir.y, dir.z, hitDist);
        float voll = dist + h * 0.5f, d = Math.max(v != null ? 1.2f : Math.min(NAH, voll), Math.min(voll, hitDist - (drin ? 0.2f : 0.4f)));
        desired.set(target).mulAdd(dir, d);
        float engZiel = drin ? MathUtils.clamp((2.1f - d) / 1.2f, 0f, 1f) : 0f;
        eng += (engZiel - eng) * (dt >= 1f ? 1f : Math.min(1f, 5f * dt));
        float unten = (w.city.keller != null ? w.city.keller.y : w.city.boden(desired.x, desired.z)) + 0.4f; // hinter der Kellerwand liegt sonst wieder die Wiese
        if (desired.y < unten) desired.y = unten;
        if (v != null && !v.isAircraft() && d < v.length * .5f + 1.4f) desired.y = Math.max(desired.y, v.pos.y + v.dachHoehe() + 1.1f); // Wand im Rücken: lieber von oben schauen als in den Laderaum
        float k = dt >= 1f || ch.blockcity.world.Falke.fliegt() || ch.blockcity.spass.Luft.fliegt() ? 1f : Math.min(1f, 18f * dt);
        cam.position.lerp(desired, k);
        if (!drin && w.city.keller == null) cam.position.y = Math.max(cam.position.y, w.city.boden(cam.position.x, cam.position.z) + 0.3f);
        schnitt = false; wandnah = false;
        if (!drin && w.city.keller == null && w.city.etage == null && w.city.fremd == null) freistellen(w, v);
        if (v == null) { // was zwischen Kamera und Figur liegt, schneide ich weg
            dir.set(cam.position).sub(target);
            float weg = dir.len();
            if (weg > 0.6f) {
                dir.scl(1f / weg);
                float bis = w.city.raycastBoxes(target.x, target.y, target.z, dir.x, dir.y, dir.z, w.city.raycastKamera(target, dir, weg + 0.35f));
                schnitt = bis < weg + 0.02f;
                float nah = Math.min(weg - 0.45f, weg - bis + 0.35f);
                if (nah > cam.near) cam.near = nah;
            }
        }
        cam.direction.set(target).sub(cam.position).nor();
        cam.up.set(Vector3.Y);

        // FOV-Kick (geglättet)
        fovKick += (speedKick - fovKick) * Math.min(1f, 3f * Math.min(dt, 0.1f));
        updateAimZoom(dt, v == null);
        cam.fieldOfView = (baseFov + fovKick + fovOffset + innen * (5f + 7f * eng)) * aimZoom;
        fovOffset = 0f;

        applyShake(Math.min(dt, 0.1f));
        cam.update();
    }

    /** Eine Wand steht so nah, dass ich die nahe Schnittebene klein halten muss. */
    public boolean wandnah;
    private final Vector3 probe = new Vector3();
    /**
     * Hält die Kamera eine Handbreite von allen Wänden weg. Streift sie einer Fassade entlang oder rutscht beim Schwenken
     * durch eine Hausecke, schneidet die nahe Ebene sonst ein Loch in die Wand und man sieht ins leere Haus.
     */
    private void freistellen(GameWorld w, Vehicle v) {
        final float r = 0.55f;
        for (int i = 0; i < 2; i++) {
            probe.set(cam.position.x, cam.position.y - 0.6f, cam.position.z);
            if (!w.city.resolveCircle(probe, r, null)) return;
            wandnah = true; cam.near = 0.1f;
            float weg = Vector3.dst(probe.x, 0, probe.z, cam.position.x, 0, cam.position.z);
            if (weg > 0.9f && i == 0) { cam.position.set(desired); continue; } // mitten im Haus: sofort dorthin, wo ich hingehöre
            if (weg <= 0.9f && Vector3.dst(probe.x, cam.position.y, probe.z, target.x, target.y, target.z) > (v != null ? 1.2f : NAH * 0.75f)) { cam.position.x = probe.x; cam.position.z = probe.z; }
            return;
        }
    }

    /** Fliege ich frei, ohne Haus in der Nähe? Nur dann darf die nahe Ebene für mehr Tiefengenauigkeit nach vorn rücken. */
    public boolean freiFlug(GameWorld w) {
        if (override) return cam.position.y > 500;
        if (w.player.vehicle == null ? !ch.blockcity.world.Falke.fliegt() : !w.player.vehicle.isAircraft()) return false;
        int cx = ch.blockcity.city.CityMap.cellOf(cam.position.x), cz = ch.blockcity.city.CityMap.cellOf(cam.position.z);
        for (int z = cz - 4; z <= cz + 4; z++) for (int x = cx - 4; x <= cx + 4; x++)
            if (ch.blockcity.city.CityMap.inside(x, z) && w.city.heightAt(x, z) > 0 && w.city.heightAt(x, z) + (w.city.gelaende == null ? 0 : w.city.gelaende.mitte(x, z)) > cam.position.y - 8) return false;
        return true;
    }

    /** Ego-Perspektive aktiv (nicht im Orbit, nicht bei fester Minigame-Kamera, nicht tot). */
    public boolean firstPerson(GameWorld w) {
        return (Settings.firstPerson || fernrohr(w)) && !orbit && !override && !w.player.dead;
    }

    private static boolean fernrohr(GameWorld w) { if (w.player.vehicle != null) return false; ch.blockcity.combat.WeaponSystem s = ch.blockcity.combat.WeaponSystem.get(w); return s != null && s.fernrohr(); }
    private final Vector3 eye = new Vector3();
    /** Wohin ich im Fahrzeug schaue, von geradeaus gemessen, und wie weit der Kopf aus der Ruhelage ist. */
    private float blick, kopfV, kopfZeit; public final Vector3 kopf = new Vector3(); private final com.badlogic.gdx.math.Matrix4 lage = new com.badlogic.gdx.math.Matrix4(); private final com.badlogic.gdx.math.Quaternion dreh = new com.badlogic.gdx.math.Quaternion(); private float altYaw;
    /** Ich sitze drin: Die Augen hängen fest am Fahrzeug und neigen sich mit ihm. */
    /** Nur für Bilder: Kopf fest in diese Richtung. */
    public static boolean testBlick; public static float testB, testP;
    private void imSitz(GameWorld w, Vehicle v, Cockpit.Sitz s, float dt) {
        v.syncInstance(); float d = Math.min(dt, .1f), sens = 0.005f * Settings.sensitivity; if (!hasSmooth || dt >= 1) { blick = 0; altYaw = v.yaw; kopf.setZero(); kopfV = v.speed; hasSmooth = true; pitch = .04f; }
        boolean pz = s.art == Cockpit.PANZER;
        if (pz) { // Der Turm hält seine Richtung, während die Wanne dreht. Erst wenn ich fahre und eine Weile nicht ziele, schaut er wieder nach vorn
            blick -= w.controls.lookDX * sens + (Float.isNaN(altYaw) ? 0 : ch.blockcity.entity.Character.lerpAngle(altYaw, v.yaw, 1) - altYaw); blick = MathUtils.atan2(MathUtils.sin(blick), MathUtils.cos(blick)); if (w.controls.fire) sinceLook = 0; }
        else blick = MathUtils.clamp(blick - w.controls.lookDX * sens, -2.7f, 2.7f); altYaw = v.yaw; if (testBlick) { blick = testB; pitch = testP; sinceLook = 0; } else if (sinceLook > (pz ? 3 : .9f) && (!pz || Math.abs(v.speed) > 3)) { blick -= blick * Math.min(1, 5 * d); pitch += (.04f - pitch) * Math.min(1, 4 * d); } pitch = MathUtils.clamp(pitch, -1.1f, 1.1f);
        // In der Kurve schaue ich hinein, beim Bremsen nickt der Kopf nach vorn
        float lenkt = v instanceof ch.blockcity.entity.Car c ? c.steerVis * .32f : 0, schub = d > 0 ? MathUtils.clamp((v.speed - kopfV) / Math.max(d, .008f), -30, 30) : 0; kopfV = v.speed; kopfZeit += d * (4 + Math.min(40, Math.abs(v.speed)) * .7f); float zit = Math.min(1, Math.abs(v.speed) / 45) * .0028f;
        eye.set(v instanceof ch.blockcity.entity.Car c ? -c.rollVis * .35f : 0, MathUtils.sin(kopfZeit * 1.9f) * zit, -schub * .0022f); kopf.lerp(eye, Math.min(1, 7 * d));
        if (v instanceof ch.blockcity.entity.Car c) c.karosserie(lage); else lage.set(v.instance.transform); lage.getRotation(dreh, true);
        cam.position.set(s.x, s.y, s.z).add(kopf).mul(lage); float b = blick + lenkt * (1 - Math.min(1, Math.abs(blick))), cp = MathUtils.cos(pitch), sp = MathUtils.sin(pitch);
        cam.direction.set(MathUtils.sin(b) * cp, -sp, MathUtils.cos(b) * cp).mul(dreh).nor(); cam.up.set(0, 1, 0).mul(dreh).nor(); yaw = v.yaw + blick; smoothTarget.set(cam.position); cam.near = .1f; shoulderWanted = false; shoulder = 0;
        float spd = Math.abs(v.speed), kick = spd > 14 ? Math.min(12, (spd - 14) * .3f) : 0; fovKick += (kick - fovKick) * Math.min(1, 3 * d); updateAimZoom(dt, false); cam.fieldOfView = baseFov + 4 + fovKick + fovOffset; fovOffset = 0; Vector3 hoch = eye.set(cam.up); applyShake(d); if (trauma <= 0) cam.up.set(hoch); cam.update();
    }

    /**
     * Ego-Perspektive: Kamera in den Augen der Figur. Zu Fuss dreht sich die Figur mit dem Blick (Player),
     * im Fahrzeug sitzt die Kamera vorne über dem Dach und schwenkt nach dem Umschauen zurück nach vorn.
     */
    private void updateFirstPerson(GameWorld w, Vehicle v, float dt) {
        ch.blockcity.entity.Player p = w.player; Cockpit.Sitz sitz = Cockpit.sitz(v);
        if (sitz != null && v.instance != null) { imSitz(w, v, sitz, dt); return; } kopf.setZero();
        if (v != null) {
            if (sinceLook > 0.8f) {
                yaw = ch.blockcity.entity.Character.lerpAngle(yaw, v.yaw, Math.min(1f, 4f * dt));
                pitch += (0.06f - pitch) * Math.min(1f, 3f * dt);
            }
            float s = MathUtils.sin(v.yaw), c = MathUtils.cos(v.yaw);
            if (v.showsRider()) { // Motorrad/Boot: Kopf des Fahrers
                eye.set(v.pos.x + s * (v.riderZ + 0.2f), v.pos.y + v.riderY + 1.62f, v.pos.z + c * (v.riderZ + 0.2f));
            } else { // Auto/Flugzeug: vorne knapp über dem Dach, Motorhaube bleibt im Bild
                float fwd = v.length * 0.05f, up = v.isAircraft() ? 2.9f : 1.45f;
                if (v instanceof ch.blockcity.entity.Car) {
                    ch.blockcity.vehicles.VehicleType typ=((ch.blockcity.entity.Car)v).type;
                    if (typ!=null) {
                        up=typ.wheelR+typ.bodyH+typ.cabinH+.29f;
                        fwd=v.length*(typ.style==ch.blockcity.vehicles.VehicleType.STYLE_CAR
                                ? typ.cabinShift+typ.cabinLen*.5f+.04f : .36f);
                    }
                }
                eye.set(v.pos.x + s * fwd, v.pos.y + up, v.pos.z + c * fwd);
            }
        } else {
            float eh = p.swimPose ? 0.55f : p.knockdownTimer > 0 ? 0.5f : 1.62f;
            // Schritte: Der Kopf wippt leicht und kippt ein wenig zur Seite
            float lauf = p.onGround && !p.swimPose && !fernrohr(w) ? Math.min(1, (float) Math.sqrt(p.vel.x * p.vel.x + p.vel.z * p.vel.z) / 5) * (p.aiming ? .3f : 1) : 0; kopfV += (lauf - kopfV) * Math.min(1, 8 * Math.min(dt, .1f)); if (kopfV > 1) kopfV = 1;
            float seit = MathUtils.sin(p.walkPhase) * .03f * kopfV; eye.set(p.pos.x + MathUtils.cos(yaw) * seit, p.pos.y + eh - Math.abs(MathUtils.cos(p.walkPhase)) * .055f * kopfV, p.pos.z - MathUtils.sin(yaw) * seit);
        }
        if (!hasSmooth || dt >= 1f || smoothTarget.dst2(eye) > 25f) { smoothTarget.set(eye); hasSmooth = true; }
        else { // nur die Höhe glätten (Treppen, Bordsteine), seitlich direkt folgen
            smoothTarget.x = eye.x; smoothTarget.z = eye.z;
            smoothTarget.y += (eye.y - smoothTarget.y) * Math.min(1f, 16f * dt);
        }
        cam.position.set(smoothTarget);
        float cp = MathUtils.cos(pitch), sp = MathUtils.sin(pitch);
        cam.direction.set(MathUtils.sin(yaw) * cp, -sp, MathUtils.cos(yaw) * cp);
        cam.up.set(Vector3.Y);
        cam.near = 0.08f;
        shoulderWanted = false; shoulder = 0f;
        float speedKick = 0f;
        if (v != null) { float spd = Math.abs(v.speed); if (spd > 14f) speedKick = Math.min(14f, (spd - 14f) * 0.45f); }
        fovKick += (speedKick - fovKick) * Math.min(1f, 3f * Math.min(dt, 0.1f));
        updateAimZoom(dt, v == null);
        cam.fieldOfView = (baseFov + 5f + fovKick + fovOffset) * aimZoom;
        fovOffset = 0f;
        applyShake(Math.min(dt, 0.1f));
        cam.update();
    }

    private void applyShake(float dt) {
        if (trauma <= 0.001f) { trauma = 0; return; }
        shakeTime += dt;
        float s = trauma * trauma;
        float t = shakeTime * 28f;
        float ox = (MathUtils.sin(t * 1.3f) + MathUtils.sin(t * 2.9f + 1.7f) * 0.5f) * 0.25f * s;
        float oy = (MathUtils.sin(t * 1.7f + 0.5f) + MathUtils.sin(t * 3.3f + 0.3f) * 0.5f) * 0.25f * s;
        float roll = MathUtils.sin(t * 1.1f + 2.1f) * 0.05f * s;
        // seitlich zur Blickrichtung verschieben
        float rx = cam.direction.z, rz = -cam.direction.x;
        float rl = (float) Math.sqrt(rx * rx + rz * rz);
        if (rl > 1e-4f) { rx /= rl; rz /= rl; }
        cam.position.add(rx * ox, oy, rz * ox);
        cam.up.set(Vector3.Y).mulAdd(dir.set(rx, 0, rz), roll).nor();
        trauma = Math.max(0f, trauma - dt * 1.4f);
    }

    private void updateOrbit(float dt) {
        orbitAngle += orbitSpeed * Math.min(dt, 0.1f);
        float x = orbitCenter.x + MathUtils.sin(orbitAngle) * orbitRadius;
        float z = orbitCenter.z + MathUtils.cos(orbitAngle) * orbitRadius;
        cam.position.set(x, orbitCenter.y + orbitHeight, z);
        cam.direction.set(orbitCenter).sub(cam.position).nor();
        cam.up.set(Vector3.Y);
        cam.fieldOfView = baseFov;
        hasSmooth = false;
        cam.update();
    }
}
