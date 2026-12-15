package ch.blockcity.police;

import ch.blockcity.GameWorld;
import ch.blockcity.combat.CombatUtil;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Player;
import ch.blockcity.npc.NpcNav;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Polizeihelikopter (nur bei 5 Sternen): kreist um den Spieler und schiesst. */
public class PoliceHeli extends Actor {
    private float ang, fireTimer, losTimer, rotorAng, leave;
    private boolean los;
    private Node rotor, tail;
    public boolean gone;

    public PoliceHeli(GameWorld w, float x, float z) {
        PoliceModels.ensure(w.models);
        instance = new ModelInstance(w.models.get("police_heli"));
        rotor = instance.getNode("rotor");
        tail = instance.getNode("tailrotor");
        pos.set(x, 32f, z);
        ang = MathUtils.atan2(z - w.player.pos.z, x - w.player.pos.x);
        radius = 3f;
    }

    public void update(GameWorld w, float dt, boolean stay) {
        Player p = w.player;
        if (!stay) {
            leave += dt;
            pos.y += 6f * dt;
            pos.x += MathUtils.sin(yaw) * 20f * dt;
            pos.z += MathUtils.cos(yaw) * 20f * dt;
            if (leave > 7f) gone = true;
            return;
        }
        ang += 0.3f * dt;
        float tx = p.pos.x + MathUtils.cos(ang) * 30f, tz = p.pos.z + MathUtils.sin(ang) * 30f, ty = p.pos.y + 26f;
        float k = Math.min(1f, 1.2f * dt);
        float ox = pos.x, oz = pos.z;
        pos.x += (tx - pos.x) * k; pos.z += (tz - pos.z) * k; pos.y += (ty - pos.y) * k;
        float mx = pos.x - ox, mz = pos.z - oz;
        float faceX = p.pos.x - pos.x, faceZ = p.pos.z - pos.z;
        yaw = ch.blockcity.entity.Character.lerpAngle(yaw, MathUtils.atan2(faceX, faceZ), Math.min(1f, 2f * dt));
        losTimer -= dt;
        if (losTimer <= 0) {
            losTimer = 0.4f;
            los = !p.dead && NpcNav.canSee(w.city, pos.x, pos.y, pos.z, p.pos.x, p.pos.y + 1.2f, p.pos.z);
        }
        fireTimer -= dt;
        if (los && fireTimer <= 0 && !p.dead) {
            fireTimer = 0.6f + w.rnd.nextFloat() * 0.3f;
            CombatUtil.shootAt(w, this, p, 3.5f, 0.07f);
        }
    }

    public void draw(GameWorld w, ch.blockcity.render.RenderContext ctx, float sirenPhase) {
        rotorAng += 30f * (1f / 60f);
        syncInstance();
        if (rotor != null) rotor.rotation.set(Vector3.Y, rotorAng * 57.2958f);
        if (tail != null) tail.rotation.set(Vector3.X, rotorAng * 57.2958f * 1.5f);
        instance.calculateTransforms();
        boolean on = sirenPhase < 0.5f;
        PoliceModels.setSiren(instance.getMaterial("sirenL"), true, on);
        PoliceModels.setSiren(instance.getMaterial("sirenR"), false, !on);
        ctx.draw(instance, pos, 8f);
    }
}
