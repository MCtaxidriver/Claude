package ch.blockcity.combat;

import ch.blockcity.GameWorld;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Player;
import ch.blockcity.entity.Vehicle;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/**
 * Öffentliche Kampf-Hilfsfunktionen, auch für andere Module (Polizei, Gangs, Missionen).
 * <ul>
 *   <li>{@link #shootAt(GameWorld, Actor, Actor, float)}: NPC schiesst (Hitscan mit Effekten) auf ein Ziel.</li>
 *   <li>{@link #fireBullet}: beliebiger Schuss von origin in Richtung dir.</li>
 *   <li>{@link #applyDamage}: Schaden mit Tod-Meldung (world.onActorKilled).</li>
 *   <li>{@link #raycast}: Strahl gegen Gebäude, Figuren und Fahrzeuge.</li>
 * </ul>
 * Nicht threadsicher (wie das ganze Spiel): Rückgabeobjekte werden wiederverwendet.
 */
public final class CombatUtil {
    private CombatUtil() {}

    /** Ergebnis eines Strahls. Wird wiederverwendet: sofort auswerten. */
    public static final class Hit {
        /** Getroffene Figur/Fahrzeug oder null (Wand/Boden/nichts). */
        public Actor actor;
        public float dist;
        public final Vector3 point = new Vector3();
        /** true, wenn eine Wand oder der Boden getroffen wurde (sonst Luft oder Actor). */
        public boolean solid;
    }

    private static final Hit hit = new Hit();
    private static final Vector3 o = new Vector3(), d = new Vector3(), t = new Vector3(), m = new Vector3();
    private static final java.util.Random rnd = new java.util.Random();

    /** Höhe der Fahrzeug-Trefferbox. */
    static float vehicleHeight(Vehicle v) { return v instanceof ch.blockcity.entity.Car c && c.panzer() ? 2.3f : v.isAircraft() ? 2.6f : 1.7f; }

    /**
     * Strahl von origin in Richtung dir (normalisiert) bis maxDist gegen Gebäude/Boden, NPCs, Spieler und Fahrzeuge.
     * ignoreA/ignoreB (dürfen null sein) werden übersprungen (Schütze und sein Fahrzeug).
     */
    public static Hit raycast(GameWorld w, Vector3 origin, Vector3 dir, float maxDist, Actor ignoreA, Actor ignoreB) {
        float best = w.city.raycast(origin, dir, maxDist);
        best = w.city.raycastBoxes(origin.x, origin.y, origin.z, dir.x, dir.y, dir.z, best);
        boolean solid = best < maxDist;
        Actor bestActor = null;
        float ox = origin.x, oy = origin.y, oz = origin.z, dx = dir.x, dy = dir.y, dz = dir.z;
        // Figuren
        for (int i = 0, n = w.npcs.size; i <= n; i++) {
            Character c = i < n ? w.npcs.get(i) : w.player;
            if (c == ignoreA || c == ignoreB || c.kind || c.dead || c.removed || c.vehicle != null) continue;
            float cy = c.pos.y + 0.9f;
            if (!nearRay(ox, oy, oz, dx, dy, dz, c.pos.x, cy, c.pos.z, 1.3f, best)) continue;
            float tt;
            if (c.knockdownTimer > 0) {
                tt = rayBox(ox, oy, oz, dx, dy, dz, c.pos.x - 0.8f, c.pos.y, c.pos.z - 0.8f, c.pos.x + 0.8f, c.pos.y + 0.45f, c.pos.z + 0.8f);
            } else {
                tt = rayBox(ox, oy, oz, dx, dy, dz, c.pos.x - 0.34f, c.pos.y, c.pos.z - 0.34f, c.pos.x + 0.34f, c.pos.y + 1.85f, c.pos.z + 0.34f);
            }
            if (tt >= 0 && tt < best) { best = tt; bestActor = c; }
        }
        // Fahrzeuge (gedrehte Box)
        for (int i = 0, n = w.vehicles.size; i < n; i++) {
            Vehicle v = w.vehicles.get(i);
            if (v == ignoreA || v == ignoreB || v.removed) continue;
            float hgt = vehicleHeight(v);
            float rad = Math.max(v.length, v.width) * 0.5f + hgt;
            if (!nearRay(ox, oy, oz, dx, dy, dz, v.pos.x, v.pos.y + hgt * 0.5f, v.pos.z, rad, best)) continue;
            float s = MathUtils.sin(v.yaw), co = MathUtils.cos(v.yaw);
            float rx = ox - v.pos.x, rz = oz - v.pos.z;
            float lox = rx * co - rz * s, loz = rx * s + rz * co;
            float ldx = dx * co - dz * s, ldz = dx * s + dz * co;
            float hw = v.width * 0.5f, hl = v.length * 0.5f;
            float tt = rayBox(lox, oy, loz, ldx, dy, ldz, -hw, v.pos.y, -hl, hw, v.pos.y + hgt, hl);
            if (tt >= 0 && tt < best) { best = tt; bestActor = v; }
        }
        hit.actor = bestActor;
        hit.dist = best;
        hit.solid = bestActor == null && solid;
        hit.point.set(origin).mulAdd(dir, best);
        return hit;
    }

    /** Schneller Vortest: Kugel (cx,cy,cz,r) nahe am Strahl innerhalb [0, maxT]? */
    private static boolean nearRay(float ox, float oy, float oz, float dx, float dy, float dz,
                                   float cx, float cy, float cz, float r, float maxT) {
        float px = cx - ox, py = cy - oy, pz = cz - oz;
        float tp = px * dx + py * dy + pz * dz;
        if (tp < -r || tp > maxT + r) return false;
        float d2 = px * px + py * py + pz * pz - tp * tp;
        return d2 <= r * r;
    }

    /** Strahl gegen achsenparallele Box. Gibt t >= 0 oder -1 zurück. */
    static float rayBox(float ox, float oy, float oz, float dx, float dy, float dz,
                        float x0, float y0, float z0, float x1, float y1, float z1) {
        float tmin = 0f, tmax = Float.MAX_VALUE;
        // X
        if (Math.abs(dx) < 1e-7f) { if (ox < x0 || ox > x1) return -1; }
        else {
            float a = (x0 - ox) / dx, b = (x1 - ox) / dx;
            if (a > b) { float q = a; a = b; b = q; }
            tmin = Math.max(tmin, a); tmax = Math.min(tmax, b);
            if (tmin > tmax) return -1;
        }
        if (Math.abs(dy) < 1e-7f) { if (oy < y0 || oy > y1) return -1; }
        else {
            float a = (y0 - oy) / dy, b = (y1 - oy) / dy;
            if (a > b) { float q = a; a = b; b = q; }
            tmin = Math.max(tmin, a); tmax = Math.min(tmax, b);
            if (tmin > tmax) return -1;
        }
        if (Math.abs(dz) < 1e-7f) { if (oz < z0 || oz > z1) return -1; }
        else {
            float a = (z0 - oz) / dz, b = (z1 - oz) / dz;
            if (a > b) { float q = a; a = b; b = q; }
            tmin = Math.max(tmin, a); tmax = Math.min(tmax, b);
            if (tmin > tmax) return -1;
        }
        return tmin;
    }

    /**
     * Schaden zufügen. Meldet Tötungen über world.onActorKilled (für Polizei/Fussgänger/Missionen).
     * Sitzt der Spieler im getroffenen Fahrzeug, bekommt er einen Teil des Schadens ab.
     * @return true, wenn das Opfer durch diesen Schaden gestorben ist.
     */
    public static boolean applyDamage(GameWorld w, Actor victim, float amount, Actor source) {
        if (victim == null || victim.dead) return false;
        victim.damage(amount, source);
        boolean killed = victim.dead;
        if (victim instanceof Vehicle) {
            Vehicle v = (Vehicle) victim;
            if (v.driver == w.player && source != w.player && !w.player.dead) w.player.damage(amount * 0.25f, source);
            return killed;
        }
        if (killed && victim instanceof Character && !(victim instanceof ch.blockcity.npc.Pedestrian) && source != null) w.onActorKilled(victim, source);
        return killed;
    }

    /**
     * Ein Schuss mit Effekten (Mündungsfeuer, Leuchtspur, Einschlag, Blut) und Schaden.
     * @param muzzle Startpunkt der Leuchtspur (optisch), origin = Startpunkt des Strahls (z.B. Brust).
     * @return Treffer (wiederverwendetes Objekt).
     */
    public static Hit fireBullet(GameWorld w, Actor shooter, Vector3 origin, Vector3 muzzle, Vector3 dir, float range,
                                 float damage, Actor ignoreB) {
        Hit h = raycast(w, origin, dir, range, shooter, ignoreB);
        WeaponSystem ws = WeaponSystem.get(w);
        boolean killed = false;
        Actor a = h.actor;
        if (a != null) killed = applyDamage(w, a, damage, shooter);
        if (ws != null) {
            CombatEffects fx = ws.effects;
            fx.tracer(muzzle, h.point, 1f, 0.85f, 0.45f, 0.035f, 0.07f);
            if (a instanceof Character) {
                fx.blood(h.point, dir, killed ? 9 : 4);
                if (a instanceof Player) ws.onPlayerShot();
            } else if (a instanceof Vehicle) fx.sparks(h.point, dir);
            else if (h.solid) fx.impact(h.point, dir);
            if (shooter == w.player) ch.blockcity.netz.Netz.schuss(muzzle, h.point); else ch.blockcity.netz.Netz.npcSchuss(shooter, muzzle, h.point);
            if (shooter == w.player && a != null) ws.onPlayerHit(a, killed);
            ch.blockcity.audio.AudioSystem.einschlag(w, shooter, h);
        }
        // Rückstoss bei Figuren
        if (a instanceof Character && !a.dead) {
            a.vel.x += dir.x * Math.min(4f, damage * 0.06f);
            a.vel.z += dir.z * Math.min(4f, damage * 0.06f);
        }
        return h;
    }

    /** NPC schiesst auf target mit Standard-Streuung. Siehe {@link #shootAt(GameWorld, Actor, Actor, float, float)}. */
    public static boolean shootAt(GameWorld w, Actor shooter, Actor target, float damage) {
        return shootAt(w, shooter, target, damage, 0.05f);
    }

    /**
     * NPC (Polizist, Gangster, Fahrzeug) schiesst einmal auf target. Mit Mündungsfeuer, Leuchtspur und Treffereffekten.
     * Feuerrate/Munition steuert der Aufrufer. Sitzt das Ziel in einem Fahrzeug, wird auf das Fahrzeug gezielt.
     * Hindernisse (Gebäude, andere Figuren, Autos) fangen die Kugel ab.
     * @param spread Streuung in Radiant (0 = perfekt, 0.05 = normal, 0.15 = schlecht)
     * @return true, wenn das Ziel (oder sein Fahrzeug) getroffen wurde.
     */
    public static boolean shootAt(GameWorld w, Actor shooter, Actor target, float damage, float spread) {
        if (shooter == null || target == null || target.dead) return false;
        Actor tgt = target;
        if (target instanceof Character && ((Character) target).vehicle != null) tgt = ((Character) target).vehicle;
        // Ursprung
        Vehicle shooterVehicle = null;
        if (shooter instanceof Character && ((Character) shooter).vehicle != null) shooterVehicle = ((Character) shooter).vehicle;
        if (shooterVehicle != null) o.set(shooterVehicle.pos).add(0, 1.3f, 0);
        else if (shooter instanceof Vehicle) o.set(shooter.pos).add(0, 1.0f, 0);
        else o.set(shooter.pos).add(0, 1.42f, 0);
        // Zielpunkt
        if (tgt instanceof Vehicle) t.set(tgt.pos).add(0, vehicleHeight((Vehicle) tgt) * 0.5f, 0);
        else if (tgt instanceof Character && ((Character) tgt).knockdownTimer > 0) t.set(tgt.pos).add(0, 0.25f, 0);
        else t.set(tgt.pos).add(0, 1.15f, 0);
        d.set(t).sub(o);
        float dist = d.len();
        if (dist < 0.01f) return false;
        d.scl(1f / dist);
        // zum Ziel drehen
        if (shooter instanceof Character && shooterVehicle == null) shooter.yaw = MathUtils.atan2(d.x, d.z);
        // Mündung etwas vor dem Körper
        float fx = d.x, fz = d.z, fl = (float) Math.sqrt(fx * fx + fz * fz);
        if (fl > 1e-4f) { fx /= fl; fz /= fl; }
        if (shooterVehicle != null) {
            float side = shooterVehicle.width * 0.5f + 0.2f;
            m.set(o.x + fx * side, o.y, o.z + fz * side);
            o.set(m); // aus dem eigenen Fahrzeug heraus schiessen
        } else {
            m.set(o.x + fx * 0.7f, o.y + 0.05f, o.z + fz * 0.7f);
        }
        scatter(d, spread);
        Hit h = fireBullet(w, shooter, o, m, d, Math.min(dist + 6f, 200f), damage, shooterVehicle);
        WeaponSystem ws = WeaponSystem.get(w);
        if (ws != null) ws.effects.muzzleFlash(m, d, waffeVon(shooter, damage));
        return h.actor == tgt;
    }

    /** Womit ein NPC schiesst, nur für den Klang. */
    private static int waffeVon(Actor a, float damage) {
        if (a instanceof ch.blockcity.police.PoliceHeli) return Weapon.RIFLE;
        if (a instanceof ch.blockcity.police.Officer) return damage > 5.5f ? Weapon.RIFLE : damage > 4.3f ? Weapon.SMG : Weapon.PISTOL;
        int z = System.identityHashCode(a) >>> 4 & 7;
        return z == 0 ? Weapon.SHOTGUN : z == 1 ? Weapon.REVOLVER : z < 4 ? Weapon.SMG : Weapon.PISTOL;
    }

    /** Streut eine normalisierte Richtung zufällig um maximal spread Radiant (Kegel). */
    public static Vector3 scatter(Vector3 dir, float spread) {
        if (spread <= 0) return dir;
        float a = rnd.nextFloat() * MathUtils.PI2, r = (float) Math.sqrt(rnd.nextFloat()) * spread;
        // zwei Achsen senkrecht zu dir
        float ux, uy, uz;
        if (Math.abs(dir.y) < 0.9f) { ux = -dir.z; uy = 0; uz = dir.x; } else { ux = 1; uy = 0; uz = 0; }
        float ul = (float) Math.sqrt(ux * ux + uy * uy + uz * uz);
        ux /= ul; uy /= ul; uz /= ul;
        float vx = dir.y * uz - dir.z * uy, vy = dir.z * ux - dir.x * uz, vz = dir.x * uy - dir.y * ux;
        float ca = MathUtils.cos(a) * r, sa = MathUtils.sin(a) * r;
        dir.x += ux * ca + vx * sa; dir.y += uy * ca + vy * sa; dir.z += uz * ca + vz * sa;
        return dir.nor();
    }
}
