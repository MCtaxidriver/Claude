package ch.blockcity.weltraum;

import ch.blockcity.GameWorld;
import ch.blockcity.entity.Car;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;

/** Offener Mondrover. Er fährt wie ein Auto, nur dass er bei jeder Kuppe lange in der Luft bleibt. */
public final class Rover extends Car {
    private static Model modell;

    Rover(GameWorld w, float x, float z, float yaw) {
        world = w;
        displayName = "Mondrover";
        maxSpeed = 24; accel = 11; turnRate = 2.4f; grip = 17; mass = 700; wheelRadius = .5f; hangkraft = 3;
        maxHealth = health = 900;
        length = 3.8f; width = 2.5f; radius = 1.6f;
        riderY = .28f; riderZ = -.25f; riderLegDeg = -75; riderArmDeg = -50;
        instance = new ModelInstance(modell());
        bindNodes();
        pos.set(x, w.city.boden(x, z), z);
        this.yaw = turmYaw = yaw;
        w.vehicles.add(this);
    }
    @Override public boolean showsRider() { return !exploded; }
    @Override public float cameraDistance() { return 10; }
    @Override public float cameraHeight() { return 4; }

    public static Model modell() {
        if (modell != null) return modell;
        Bau b = new Bau();
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        mb.node().id = "rumpf";
        int weiss = 0xe8eaee, grau = 0x7c848c, gold = 0xd8a838;
        b.q(grau, 0, .62f, 0, 1.5f, .18f, 3.5f).q(weiss, 0, .8f, 1.2f, 1.4f, .22f, .9f).q(gold, 0, .82f, -1.2f, 1.5f, .3f, 1);
        b.q(0x30363e, 0, .85f, -.35f, 1.3f, .12f, .6f).q(0x30363e, 0, 1.2f, -.65f, 1.3f, .7f, .1f);
        b.q(grau, 0, 1.05f, .55f, .1f, .5f, .1f).q(0x30363e, 0, 1.3f, .5f, .5f, .3f, .08f).q(0x40d0a0, 0, 1.3f, .45f, .4f, .2f, .02f);
        for (int s = -1; s <= 1; s += 2) { b.q(weiss, s * .72f, 1.55f, -.7f, .08f, 1.5f, .08f); for (int t = -1; t <= 1; t += 2) b.q(weiss, s * .95f, 1.08f, t * 1.25f, .55f, .07f, 1.1f).q(grau, s * .85f, .5f, t * 1.25f, .5f, .1f, .1f); }
        b.q(weiss, 0, 2.3f, -.7f, 1.5f, .08f, .1f).q(0xfff4c0, -.4f, 2.38f, -.64f, .3f, .18f, .1f).q(0xfff4c0, .4f, 2.38f, -.64f, .3f, .18f, .1f);
        b.rohr(weiss, .5f, 1, -1.45f, .03f, 2.4f, .03f, 5).rohr(weiss, .5f, 2.4f, -1.45f, .06f, 2.65f, .5f, 10);
        b.q(0xd22a22, 0, .8f, 1.67f, .4f, .4f, .04f).q(0xffffff, 0, .8f, 1.7f, .26f, .08f, .03f).q(0xffffff, 0, .8f, 1.7f, .08f, .26f, .03f);
        b.teil(mb, "rumpf", Bau.glatt());
        for (int i = 0; i < 4; i++) {
            Node n = mb.node();
            n.id = "wheel" + i;
            n.translation.set(i % 2 == 0 ? -1.02f : 1.02f, .5f, i < 2 ? 1.25f : -1.25f);
            for (int k = 0; k < 10; k++) {
                float a = k * .6283f, c = a + .6283f, r = .5f;
                float ya = (float) Math.cos(a) * r, za = (float) Math.sin(a) * r, yb = (float) Math.cos(c) * r, zb = (float) Math.sin(c) * r;
                b.farbe(k % 2 == 0 ? 0x5a6068 : 0x40464e).viereck(-.2f, ya, za, -.2f, yb, zb, .2f, yb, zb, .2f, ya, za);
                b.farbe(0xb8bec4).dreieck(.18f, 0, 0, .18f, ya, za, .18f, yb, zb).dreieck(-.18f, 0, 0, -.18f, yb, zb, -.18f, ya, za);
            }
            b.teil(mb, "rad" + i, Bau.glatt());
        }
        return modell = mb.end();
    }
}
