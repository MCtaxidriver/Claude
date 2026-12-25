package ch.blockcity.activities;

import ch.blockcity.GameWorld;
import ch.blockcity.combat.CombatUtil;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Character;
import ch.blockcity.npc.NpcNav;
import com.badlogic.gdx.math.MathUtils;

/** Bandenmitglied: steht in der Gruppe herum, wird bei Provokation feindlich (schiesst oder schlägt zu). */
public class Gangster extends Character {
    public Gangs.Group group;
    public boolean armed;
    /** Damit prügeln sich die Leute auf der Strasse. */
    public static final ch.blockcity.entity.Schlag[] NAHKAMPF = {ch.blockcity.entity.Schlag.LINKS, ch.blockcity.entity.Schlag.RECHTS, ch.blockcity.entity.Schlag.HAKEN, ch.blockcity.entity.Schlag.TRITT};
    public final NpcNav nav = new NpcNav();
    public float fireTimer, schlagPause, deadTimer, aimTimer, losTimer, lookTimer;
    public boolean los;
    private float idleYaw;

    public Gangster() { maxHealth = health = 60f; radius = 0.35f; }

    public Gangster init(GameWorld w, Gangs.Def def) {
        anziehen(ch.blockcity.npc.Aussehen.bande(w, def.name, def.shirt, def.pants, def.bandana, w.rnd.nextInt(5)));
        armed = w.rnd.nextFloat() < 0.65f;
        fireTimer = 0.5f + w.rnd.nextFloat();
        idleYaw = w.rnd.nextFloat() * MathUtils.PI2;
        yaw = idleYaw;
        return this;
    }

    public boolean feindlich() { return group != null && group.hostile && !dead; }

    @Override
    protected boolean aimingPose() { return aimTimer > 0 || !armed && feindlich(); }

    @Override
    protected void onDeath(Actor source) { deadTimer = 0; }

    void update(GameWorld w, float dt) {
        if (dead) {
            deadTimer += dt;
            moveWithVelocity(w, 0, 0, dt);
            if (deadTimer > 20f) removed = true;
            return;
        }
        if (knockdownTimer > 0) {
            knockdownTimer -= dt;
            moveWithVelocity(w, 0, 0, dt);
            return;
        }
        aimTimer -= dt;
        Character p = group.hostile ? ch.blockcity.netz.Netz.naechster(w, pos, false) : w.player;
        float dx = p.pos.x - pos.x, dz = p.pos.z - pos.z;
        float d = (float) Math.sqrt(dx * dx + dz * dz);
        if (!group.hostile || p.dead) {
            moveWithVelocity(w, 0, 0, dt);
            lookTimer -= dt;
            if (lookTimer <= 0) { lookTimer = 2f + w.rnd.nextFloat() * 3f; idleYaw = w.rnd.nextFloat() * MathUtils.PI2; }
            float ty = d < 9f && !p.dead ? MathUtils.atan2(dx, dz) : idleYaw;
            yaw = lerpAngle(yaw, ty, Math.min(1f, 3f * dt));
            return;
        }
        losTimer -= dt;
        if (losTimer <= 0) {
            losTimer = 0.3f + w.rnd.nextFloat() * 0.2f;
            los = d < 60f && NpcNav.canSee(w.city, pos.x, pos.y + 1.5f, pos.z, p.pos.x, p.pos.y + 1.2f, p.pos.z);
            if (los) group.lastSeen = w.time;
        }
        float hold = armed ? 11f + (hashCode() & 3) * 2f : 1.2f;
        if (d > hold) nav.moveTo(w, this, p.pos.x, p.pos.z, armed ? 5.2f : 6f, hold, dt);
        else {
            moveWithVelocity(w, 0, 0, dt);
            if (los || !armed) yaw = lerpAngle(yaw, MathUtils.atan2(dx, dz), Math.min(1f, 10f * dt));
        }
        fireTimer -= dt;
        nahkampf = armed ? 0 : 1;
        schlagPause -= dt;
        if (armed && los && d < 45f && fireTimer <= 0f) {
            fireTimer = 1.0f + w.rnd.nextFloat() * 0.9f;
            aimTimer = 0.4f;
            CombatUtil.shootAt(w, this, p, 3.5f, 0.05f + d * 0.002f);
        } else if (!armed && d < 1.7f && Math.abs(p.pos.y - pos.y) < 1.5f && p.vehicle == null && schlagPause <= 0f) {
            schlagPause = 0.9f;
            ch.blockcity.entity.Schlag s = NAHKAMPF[MathUtils.random(NAHKAMPF.length - 1)];
            schlagen(s);
            ch.blockcity.audio.AudioSystem.playAt("faust", p.pos, 0.8f);
            p.damage(5f * s.kraft, this);
            p.vel.x += dx / Math.max(d, 0.1f) * 2f; p.vel.z += dz / Math.max(d, 0.1f) * 2f;
        }
    }
}
