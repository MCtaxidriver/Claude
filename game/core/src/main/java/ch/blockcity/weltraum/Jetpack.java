package ch.blockcity.weltraum;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.entity.Player;
import ch.blockcity.render.RenderContext;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Jetpack vom Raketenplatz: SPRUNG halten und ich steige. Beim Loslassen sinke ich sanft, ein Sturz tut damit nie weh. */
public final class Jetpack {
    public static final int PREIS = 150000;
    private static Model modell;
    private static ModelInstance flamme;
    private Node pack;
    private ModelInstance an;

    void update(GameWorld w) {
        Player p = w.player;
        boolean soll = p.jetpack && p.jetpackAn && w.city.fremd == null && p.instance != null;
        if (an != null && (!soll || an != p.instance)) { an.getNode("torso").removeChild(pack); an = null; }
        if (soll && an == null) {
            if (modell == null) {
                Bau b = new Bau();
                for (int s = -1; s <= 1; s += 2) b.rohr(0xd8dce2, s * .15f, .08f, -.3f, .13f, .66f, .13f, 10).rohr(0xd83a2c, s * .15f, .66f, -.3f, .13f, .84f, .02f, 10).rohr(0x40464e, s * .15f, -.04f, -.3f, .12f, .08f, .07f, 10).q(0xd83a2c, s * .15f, .3f, -.3f, .28f, .06f, .28f);
                b.q(0x30363e, 0, .4f, -.2f, .42f, .4f, .08f).q(0xf0c020, 0, .42f, -.42f, .1f, .24f, .06f);
                ModelBuilder mb = new ModelBuilder();
                mb.begin(); mb.node().id = "jetpack"; b.teil(mb, "jetpack", Bau.glatt());
                modell = mb.end();
                flamme = new ModelInstance(b.rohr(0xffb030, 0, -.7f, 0, 0, 0, .1f, 7).rohr(0xfff0a0, 0, -.4f, 0, 0, .01f, .06f, 7).modell(Bau.leuchten(.7f, .5f, .15f)));
            }
            pack = modell.getNode("jetpack").copy();
            p.instance.getNode("torso").addChild(pack);
            an = p.instance;
        }
        if (p.duese) AudioSystem.triebwerk(.3f);
    }

    void render(GameWorld w, RenderContext ctx) {
        Player p = w.player;
        if (an == null || !p.duese || p.dead || p.vehicle != null || w.camera.firstPerson(w)) return;
        for (int s = -1; s <= 1; s += 2) {
            float g = .8f + MathUtils.random(.7f);
            flamme.transform.setToTranslation(p.pos).rotateRad(Vector3.Y, p.yaw).translate(s * .15f, .82f, -.3f).scale(1, g, 1);
            ctx.batch.render(flamme, ctx.env);
        }
    }
}
