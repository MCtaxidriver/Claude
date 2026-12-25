package ch.blockcity.police;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.combat.CombatUtil;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Character;
import ch.blockcity.npc.NpcNav;
import com.badlogic.gdx.math.MathUtils;

/** Polizist zu Fuss: verhaftet bei 1 Stern, schiesst ab 2 Sternen. */
public class Officer extends Character {
    public final NpcNav nav = new NpcNav();
    public float fireTimer, arrestTimer, losTimer, deadTimer, aimTimer, age;
    public boolean los;
    /** Bleibt stehen (Strassensperre). */
    public boolean standGuard;
    /** Gehört zu einer Strassensperre. */
    public boolean block;
    public int variant;
    /** Soldat der Armee, kommt erst bei fünf Sternen. */
    public boolean soldat;
    private int salve;
    private float seite, wechsel, zielT;
    /** Hinter wem er her ist. */
    public Character ziel;

    public Officer() {
        maxHealth = health = 70f;
        radius = 0.35f;
    }

    public Officer init(GameWorld w) {
        variant = w.rnd.nextInt(1000);
        anziehen(ch.blockcity.npc.Aussehen.fuer(w, ch.blockcity.npc.Rolle.POLIZIST, variant));
        return this;
    }

    public Officer initSoldat(GameWorld w) {
        soldat = true; variant = w.rnd.nextInt(1000);
        maxHealth = health = 100f;
        anziehen(ch.blockcity.npc.Aussehen.fuer(w, ch.blockcity.npc.Rolle.SOLDAT, variant));
        return this;
    }

    @Override
    protected boolean aimingPose() { return aimTimer > 0; }

    @Override
    protected void onDeath(Actor source) { deadTimer = 0; }

    /** Liefert true, wenn die Verhaftung abgeschlossen ist. */
    public boolean update(GameWorld w, float dt, int stars) {
        age += dt;
        if (dead) {
            deadTimer += dt;
            moveWithVelocity(w, 0, 0, dt);
            return false;
        }
        if (knockdownTimer > 0) {
            knockdownTimer -= dt;
            moveWithVelocity(w, 0, 0, dt);
            return false;
        }
        aimTimer -= dt;
        // Gesucht sind vielleicht auch Mitspieler. Ich nehme den, der am nächsten ist
        zielT -= dt;
        if (ziel == null || zielT <= 0 || ziel.dead || ziel.removed) { zielT = .5f; ziel = ch.blockcity.netz.Netz.gejagt(w, this, ziel); }
        Character p = ziel;
        boolean fremd = p != w.player;
        if (fremd) stars = ch.blockcity.netz.Netz.sterneVon(w, p);
        if (p.dead) { moveWithVelocity(w, 0, 0, dt); return false; }
        WantedSystem ws = WantedSystem.get(w);
        boolean contact = fremd || ws == null || ws.contact;
        abstand(w);
        float tx = p.pos.x, tz = p.pos.z;
        // Im Treppenhaus gehe ich den Schritten nach und bleibe nicht direkt unter dem Spieler stehen
        boolean treppe = w.city.innen != null && w.city.innen.aufTreppe(pos) && w.city.innen.drin(p.pos);
        if (!contact && !treppe) { // Suche: um die letzte bekannte Position herum laufen
            float a = variant * 2.399f + age * 0.12f, rr = 4f + (variant % 7) * 4.5f;
            tx = ws.targetX + MathUtils.cos(a) * rr;
            tz = ws.targetZ + MathUtils.sin(a) * rr;
        }
        boolean drinnen = w.city.innen != null && w.city.innen.drin(p.pos);
        // Ab drei Sternen kommen sie von mehreren Seiten und wechseln immer wieder die Stellung
        boolean flanke = contact && los && stars >= 3 && !standGuard && !drinnen;
        if (flanke) {
            wechsel -= dt;
            if (wechsel <= 0) { wechsel = 2.5f + w.rnd.nextFloat() * 3f; seite = (variant % 2 == 0 ? 1 : -1) * (0.25f + 0.75f * w.rnd.nextFloat()); }
            float a = MathUtils.atan2(pos.z - p.pos.z, pos.x - p.pos.x) + seite * 0.7f, r = 13f + (variant % 4) * 3f;
            float fx = p.pos.x + MathUtils.cos(a) * r, fz = p.pos.z + MathUtils.sin(a) * r;
            if (walkable(w.city, fx, fz)) { tx = fx; tz = fz; } else { flanke = false; seite = -seite; }
        }
        float dx = tx - pos.x, dz = tz - pos.z;
        float d = (float) Math.sqrt(dx * dx + dz * dz);
        float pdx = p.pos.x - pos.x, pdz = p.pos.z - pos.z;
        float dp = (float) Math.sqrt(pdx * pdx + pdz * pdz);
        float pSpeed;
        if (p.vehicle != null) pSpeed = Math.abs(p.vehicle.speed);
        else pSpeed = (float) Math.sqrt(p.vel.x * p.vel.x + p.vel.z * p.vel.z);
        losTimer -= dt;
        if (losTimer <= 0) {
            losTimer = 0.3f + w.rnd.nextFloat() * 0.2f;
            los = dp < 70f && NpcNav.canSee(w.city, pos.x, pos.y + 1.5f, pos.z, p.pos.x, p.pos.y + 1.2f, p.pos.z);
        }
        if (stars <= 1 && !standGuard) {
            if (d > 1.0f || treppe && Math.abs(p.pos.y - pos.y) > 0.8f) nav.moveTo(w, this, tx, tz, 6.4f, 1.0f, dt);
            else {
                moveWithVelocity(w, 0, 0, dt);
                yaw = lerpAngle(yaw, MathUtils.atan2(dx, dz), Math.min(1f, 10f * dt));
            }
            if (dp < 2.3f && pSpeed < 3.5f && Math.abs(p.pos.y - pos.y) < 2.5f) arrestTimer += dt;
            else arrestTimer = Math.max(0f, arrestTimer - dt * 1.5f);
            return arrestTimer >= 2f;
        }
        arrestTimer = 0;
        float hold = standGuard ? 0f : contact ? 14f + (variant % 4) * 3f : 2f;
        if (flanke) hold = 1.5f;
        if (!standGuard && drinnen) hold = treppe && w.city.innen.aufStufen(pos) ? 0.9f : los ? 3.5f : 1.5f; // ins Haus folgen, auf den Stufen nicht stehen bleiben
        if (!standGuard && (d > hold || treppe && Math.abs(p.pos.y - pos.y) > 0.8f)) nav.moveTo(w, this, tx, tz, 6.8f, hold, dt);
        else {
            moveWithVelocity(w, 0, 0, dt);
            if (los && contact) yaw = lerpAngle(yaw, MathUtils.atan2(pdx, pdz), Math.min(1f, 10f * dt));
        }
        fireTimer -= dt;
        if (stars >= 2 && contact && los && dp < 55f && fireTimer <= 0f) {
            // Soldaten schiessen kurze Salven, dafür ist die einzelne Kugel schwächer
            if (soldat && salve <= 0) salve = 3;
            fireTimer = soldat && --salve > 0 ? 0.13f : (1.9f - 0.22f * stars) + w.rnd.nextFloat() * 0.6f + (soldat ? 0.5f : 0f);
            aimTimer = 0.4f;
            // 2 Sterne: sehr ungenau, 5 Sterne: genau
            float acc = stars <= 2 ? 2.4f : stars == 3 ? 1.6f : stars == 4 ? 1.15f : 0.8f;
            float spread = (0.03f + dp * 0.0016f) * acc;
            CombatUtil.shootAt(w, this, p, soldat ? 3.4f : 2f + stars * 0.9f, soldat ? spread * 1.3f : spread);
        }
        return false;
    }

    /** Polizisten stehen nicht ineinander, sie schieben sich auseinander. */
    private void abstand(GameWorld w) {
        boolean geschoben = false;
        for (int i = 0, n = w.npcs.size; i < n; i++) {
            if (!(w.npcs.get(i) instanceof Officer o) || o == this || o.dead || o.vehicle != null || Math.abs(o.pos.y - pos.y) > 0.9f) continue;
            float dx = pos.x - o.pos.x, dz = pos.z - o.pos.z, d2 = dx * dx + dz * dz;
            if (d2 > 0.75f * 0.75f) continue;
            float d = (float) Math.sqrt(d2);
            if (d < 0.01f) { float a = variant * 2.399f; dx = MathUtils.cos(a); dz = MathUtils.sin(a); d = 1f; }
            float s = Math.min(0.03f, (0.75f - Math.min(d, 0.75f)) * 0.3f + 0.004f);
            pos.x += dx / d * s; pos.z += dz / d * s; geschoben = true;
        }
        if (geschoben) w.city.resolveCircle(pos, radius, null);
    }

    /** Ground y an der aktuellen Stelle (für Spawns). */
    public void placeAt(GameWorld w, float x, float z) {
        pos.set(x, w.groundHeight(x, z, 0.5f), z);
        nav.reset();
    }

    static boolean walkable(CityMap c, float x, float z) { return c.isWalkable(CityMap.cellOf(x), CityMap.cellOf(z)); }
}
