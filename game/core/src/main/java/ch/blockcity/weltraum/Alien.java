package ch.blockcity.weltraum;

import ch.blockcity.GameWorld;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Character;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Kleines grünes Wesen mit grossem Kopf. Es bewacht das UFO und schiesst langsame Plasmakugeln, denen ich ausweichen kann. */
public final class Alien extends Character {
    private static Model kopf;
    private final float hx, hz;
    private float schuss, seite, wechsel, liegt;
    boolean friedlich;

    Alien(GameWorld w, float x, float z, boolean friedlich) {
        this.friedlich = friedlich;
        initModel(w, new Color(.35f, .4f, .75f, 1), new Color(.25f, .28f, .5f, 1), new Color(.45f, .9f, .4f, 1));
        if (kopf == null) {
            Bau b = new Bau();
            b.kugel((a, c, d) -> 0x74e060, 0, .34f, 0, .42f, .95f, 12, 8, -1);
            for (int s = -1; s <= 1; s += 2) b.kugel((a, c, d) -> 0x0a0c14, s * .17f, .36f, .3f, .15f, 1.35f, 8, 6, -1).rohr(0x58b848, s * .16f, .68f, 0, .025f, 1, .02f, 5).kugel((a, c, d) -> 0xffe060, s * .16f, 1.03f, 0, .06f, 1, 6, 4, -1);
            kopf = b.modell(Bau.glatt());
        }
        Node n = instance.getNode("head");
        for (Node k : kopf.nodes) n.addChild(k.copy());
        Node haar = instance.getNode("hair");
        for (int i = 0; i < haar.parts.size; i++) haar.parts.get(i).enabled = false;
        lod = lod2 = null;
        maxHealth = health = 55;
        radius = .4f;
        hx = x; hz = z;
        pos.set(x, w.city.boden(x, z), z);
        yaw = MathUtils.random(MathUtils.PI2);
        schuss = 1 + MathUtils.random(2f);
        w.npcs.add(this);
    }

    @Override protected boolean aimingPose() { return !dead && !friedlich && schuss < .7f; }
    @Override protected void onDeath(Actor quelle) { liegt = 8; }

    void tick(GameWorld w, Weltraum all, float dt) {
        if (dead) { if ((liegt -= dt) <= 0) removed = true; moveWithVelocity(w, 0, 0, dt); return; }
        if (knockdownTimer > 0) { knockdownTimer -= dt; moveWithVelocity(w, 0, 0, dt); return; }
        Vector3 p = w.player.pos;
        float dx = p.x - pos.x, dz = p.z - pos.z, d = (float) Math.sqrt(dx * dx + dz * dz);
        if ((wechsel -= dt) <= 0) { wechsel = 1 + MathUtils.random(2f); seite = MathUtils.random(-1f, 1f); }
        boolean wach = !friedlich && d < 48 && !w.player.dead;
        float vx, vz;
        if (wach) {
            float vor = d > 18 ? 2.6f : d < 9 ? -2.6f : 0;
            vx = dx / d * vor - dz / d * seite * 2.4f; vz = dz / d * vor + dx / d * seite * 2.4f;
        } else {
            float bx = hx - pos.x, bz = hz - pos.z, b = (float) Math.sqrt(bx * bx + bz * bz);
            vx = b > 6 ? bx / b * 1.4f : seite; vz = b > 6 ? bz / b * 1.4f : MathUtils.cos(seite * 9);
        }
        if (onGround && MathUtils.randomBoolean(.4f * dt)) vel.y = 3.4f; // sie hüpfen gern
        moveWithVelocity(w, vx, vz, dt);
        if (!wach) return;
        yaw = lerpAngle(yaw, MathUtils.atan2(dx, dz), Math.min(1, 9 * dt));
        if ((schuss -= dt) > 0) return;
        schuss = 1.9f + MathUtils.random(1.3f);
        recoilTimer = .15f;
        float ziel = w.player.vehicle != null ? .8f : 1.1f, dy = p.y + ziel - pos.y - 1.3f, l = (float) Math.sqrt(d * d + dy * dy);
        all.plasma(pos.x + dx / d * .7f, pos.y + 1.3f, pos.z + dz / d * .7f, dx / l * 17, dy / l * 17, dz / l * 17);
    }
}
