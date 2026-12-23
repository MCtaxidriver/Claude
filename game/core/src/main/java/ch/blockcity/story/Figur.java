package ch.blockcity.story;

import ch.blockcity.GameWorld;
import ch.blockcity.activities.Gangster;
import ch.blockcity.combat.CombatUtil;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.HumanLook;
import ch.blockcity.entity.Player;
import ch.blockcity.innen.Insasse;
import ch.blockcity.npc.NpcNav;
import ch.blockcity.police.Officer;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.math.MathUtils;

/** Figur aus der Story. Sie wartet an einem Ort oder begleitet mich, steigt mit ins Auto und schiesst zurück. */
public final class Figur extends Character {
    public final Person wer;
    boolean folgt;
    /** Die Mission ist vorbei, die Figur verschwindet, sobald ich weg bin. */
    boolean geht;
    private float gehtSeit, zielT, schuss = 1, zielen;
    private Character gegner;
    private final NpcNav nav = new NpcNav();

    Figur(GameWorld w, Person p, float x, float y, float z) {
        wer = p;
        initModel(w, p.hemd, p.hose, p.haut);
        HumanLook.apply(instance, p.haarart, p.bart, p.brille, HumanLook.HAT_NONE, 1f, p.frau);
        if (instance.getMaterial("hair") != null) instance.getMaterial("hair").set(ColorAttribute.createDiffuse(p.haar));
        pos.set(x, y, z);
        maxHealth = health = 500;
    }

    /** Freunde stecken Treffer weg, sonst scheitert eine Mission an einer verirrten Kugel. */
    @Override public void damage(float menge, Actor quelle) { }
    @Override protected boolean aimingPose() { return zielen > 0; }

    public boolean bewaffnet() { return folgt && wer != Person.TRUDI && zielen > 0; }

    void update(GameWorld w, float dt) {
        zielen -= dt;
        Player p = w.player;
        float dx = p.pos.x - pos.x, dz = p.pos.z - pos.z, d = (float) Math.sqrt(dx * dx + dz * dz);
        if (geht) {
            vehicle = null;
            gehtSeit += dt;
            if (d > 30 || gehtSeit > 25 || p.vehicle != null) removed = true;
        }
        if (!folgt || p.dead) {
            if (vehicle == null) { moveWithVelocity(w, 0, 0, dt); if (d < 8) yaw = lerpAngle(yaw, MathUtils.atan2(dx, dz), Math.min(1, 5 * dt)); }
            return;
        }
        if (p.vehicle != null) {
            if (vehicle != null || d < 8 || d > 45) { vehicle = p.vehicle; pos.set(p.vehicle.pos); vel.setZero(); }
            else nav.moveTo(w, this, p.pos.x, p.pos.z, 7f, 1f, dt);
            return;
        }
        if (vehicle != null) { vehicle = null; hinter(w, 1.6f); return; }
        // Lift, Dach oder abgehängt: gleich wieder neben mir
        if (d > 40 || Math.abs(p.pos.y - pos.y) > 2.2f && p.onGround) { hinter(w, 1.3f); return; }
        kampf(w, dt);
        if (gegner != null && d < 14) {
            moveWithVelocity(w, 0, 0, dt);
            yaw = lerpAngle(yaw, MathUtils.atan2(gegner.pos.x - pos.x, gegner.pos.z - pos.z), Math.min(1, 9 * dt));
        } else nav.moveTo(w, this, p.pos.x, p.pos.z, d > 7 ? 7.2f : 4f, 2.2f, dt);
    }

    private void hinter(GameWorld w, float weit) {
        Player p = w.player;
        float s = p.yaw + MathUtils.PI + (wer.ordinal() % 3 - 1) * 0.8f;
        pos.set(p.pos.x + MathUtils.sin(s) * weit, p.pos.y, p.pos.z + MathUtils.cos(s) * weit);
        vel.setZero(); yaw = p.yaw; nav.reset();
        w.city.resolveCircle(pos, radius, null);
    }

    private void kampf(GameWorld w, float dt) {
        if (wer == Person.TRUDI) return;
        if ((zielT -= dt) <= 0) {
            zielT = 0.5f; gegner = null;
            float best = 28f * 28f;
            for (int i = 0; i < w.npcs.size; i++) {
                Character c = w.npcs.get(i);
                if (c.dead || c.removed || c.vehicle != null || !feind(w, c)) continue;
                float q = c.pos.dst2(pos);
                if (q < best && NpcNav.canSee(w.city, pos.x, pos.y + 1.5f, pos.z, c.pos.x, c.pos.y + 1.2f, c.pos.z)) { best = q; gegner = c; }
            }
        }
        if (gegner != null && (gegner.dead || gegner.removed)) gegner = null;
        schuss -= dt;
        if (gegner == null) return;
        zielen = 0.4f;
        if (schuss <= 0) { schuss = 0.9f + MathUtils.random(0.6f); recoilTimer = 0.14f; CombatUtil.shootAt(w, this, gegner, 13f, 0.06f); }
    }

    private static boolean feind(GameWorld w, Character c) {
        if (c instanceof Officer) return w.wantedLevel >= 2;
        if (c instanceof Gangster g) return g.feindlich();
        return c instanceof Insasse q && q.kaempft();
    }
}
