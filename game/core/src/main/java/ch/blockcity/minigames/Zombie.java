package ch.blockcity.minigames;

import ch.blockcity.GameWorld;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Vehicle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;

/** Zombie: gruenhaeutiger Mensch, schlurft (frueh) oder rennt (spaet), greift im Nahkampf an. */
public final class Zombie extends Character {
    float speed, dmg, attackCd, deadT, stuckT, avoidT, avoidSign = 1f, lastX, lastZ, moanT, wob;
    boolean counted;

    Zombie(GameWorld w, int wave) {
        float v = 0.85f + w.rnd.nextFloat() * 0.3f;
        Color shirt = new Color(0.3f + w.rnd.nextFloat() * 0.3f, 0.3f + w.rnd.nextFloat() * 0.2f, 0.25f, 1f);
        initModel(w, shirt, new Color(0.18f, 0.2f, 0.24f, 1f), new Color(0.42f, 0.62f, 0.35f, 1f));
        speed = Math.min(5.6f, (1.1f + 0.45f * (wave - 1)) * v);
        maxHealth = health = Math.min(170f, 38f + 11f * wave);
        dmg = 6f + 1.5f * wave;
        twoHanded = true;
        radius = 0.38f;
        wob = w.rnd.nextFloat() * 6f;
    }

    @Override protected boolean aimingPose() { return !dead && knockdownTimer <= 0f; }

    @Override protected void onDeath(Actor source) { deadT = 6f; }

    void tick(GameWorld w, float dt) {
        if (dead) { deadT -= dt; if (deadT <= 0) removed = true; vel.x *= 0.9f; vel.z *= 0.9f; return; }
        if (knockdownTimer > 0) { knockdownTimer -= dt; moveWithVelocity(w, 0, 0, dt); return; }
        attackCd -= dt;
        Character ziel = ch.blockcity.netz.Netz.naechster(w, pos, true); // zusammen: wer am nächsten steht
        Vehicle pv = ziel.vehicle;
        float tx = pv != null ? pv.pos.x : ziel.pos.x, tz = pv != null ? pv.pos.z : ziel.pos.z;
        float dx = tx - pos.x, dz = tz - pos.z;
        float d = (float) Math.sqrt(dx * dx + dz * dz);
        float reach = pv != null ? 0.9f + pv.length * 0.45f : 1.15f;
        float want = 0f, ang = MathUtils.atan2(dx, dz);
        wob += dt;
        if (d > reach * 0.85f && !ziel.dead) {
            want = speed * (1f + 0.18f * MathUtils.sin(wob * 2.3f));
            // haengt fest? seitlich ausweichen
            float moved = (pos.x - lastX) * (pos.x - lastX) + (pos.z - lastZ) * (pos.z - lastZ);
            if (moved < (want * dt * 0.25f) * (want * dt * 0.25f)) stuckT += dt; else stuckT = Math.max(0f, stuckT - dt);
            lastX = pos.x; lastZ = pos.z;
            if (stuckT > 0.45f && avoidT <= 0f) { avoidT = 0.9f + w.rnd.nextFloat(); avoidSign = w.rnd.nextBoolean() ? 1f : -1f; stuckT = 0f; }
            if (avoidT > 0f) { avoidT -= dt; ang += avoidSign * 1.15f; }
        }
        moveWithVelocity(w, MathUtils.sin(ang) * want, MathUtils.cos(ang) * want, dt);
        if (want == 0f) yaw = lerpAngle(yaw, MathUtils.atan2(dx, dz), Math.min(1f, 8f * dt));
        // Angriff
        if (d < reach && attackCd <= 0f && !ziel.dead && Math.abs(pos.y - ziel.pos.y) < 2.2f) {
            attackCd = 0.95f;
            punchTimer = 0.28f;
            ziel.damage(pv != null ? dmg * 0.4f : dmg, this);
            if (ziel == w.player) w.camera.shake(0.15f);
        }
    }
}
