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
        if (w.wantedLevel >= 5) { // bei fünf Sternen fliegt die Armee
            instance.getMaterial("paint").set(com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute.createDiffuse(0.3f, 0.34f, 0.19f, 1f));
            instance.getMaterial("white").set(com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute.createDiffuse(0.2f, 0.23f, 0.13f, 1f));
        }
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
        WantedSystem ws = WantedSystem.get(w);
        boolean contact = ws == null || ws.contact;
        float cx = contact || ws == null ? p.pos.x : ws.targetX, cz = contact || ws == null ? p.pos.z : ws.targetZ;
        ang += (contact ? 0.3f : 0.15f) * dt;
        float tx = cx + MathUtils.cos(ang) * (contact ? 30f : 45f), tz = cz + MathUtils.sin(ang) * (contact ? 30f : 45f), ty = Math.max(p.pos.y + 26f, w.city.boden(pos.x, pos.z) + 18f);
        float k = Math.min(1f, 1.2f * dt);
        float ox = pos.x, oz = pos.z;
        float sx = (tx - pos.x) * k, sz = (tz - pos.z) * k, sy = (ty - pos.y) * k;
        float stepLen = (float) Math.sqrt(sx * sx + sz * sz), maxStep = 36f * dt; // max ca. 130 km/h: schnelle Autos entkommen
        if (stepLen > maxStep) { sx *= maxStep / stepLen; sz *= maxStep / stepLen; }
        pos.x += sx; pos.z += sz; pos.y += sy;
        float mx = pos.x - ox, mz = pos.z - oz;
        float faceX = cx - pos.x, faceZ = cz - pos.z;
        yaw = ch.blockcity.entity.Character.lerpAngle(yaw, MathUtils.atan2(faceX, faceZ), Math.min(1f, 2f * dt));
        losTimer -= dt;
        if (losTimer <= 0) {
            losTimer = 0.4f;
            los = !p.dead && NpcNav.canSee(w.city, pos.x, pos.y, pos.z, p.pos.x, p.pos.y + 1.2f, p.pos.z);
        }
        fireTimer -= dt;
        if (los && contact && fireTimer <= 0 && !p.dead) {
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
