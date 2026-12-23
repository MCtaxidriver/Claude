package ch.blockcity.weltraum;

import ch.blockcity.entity.Player;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;

/** Raumanzug: färbt die Figur weiss und hängt Helm und Tornister an. Beim Ausziehen sieht alles aus wie vorher. */
final class Anzug {
    private static final String[] STOFF = {"shirt", "pants", "skin"};
    private static final Color[] WEISS = {new Color(.93f, .94f, .96f, 1), new Color(.88f, .89f, .92f, 1), new Color(.95f, .6f, .2f, 1)};
    private static Model modell;
    private final Color[] vorher = {new Color(), new Color(), new Color()};
    private Node helm, tornister;
    private Player an;

    void anziehen(Player p) {
        if (an != null || p.instance == null) return;
        an = p;
        for (int i = 0; i < 3; i++) {
            Material m = p.instance.getMaterial(STOFF[i]);
            ColorAttribute c = m == null ? null : (ColorAttribute) m.get(ColorAttribute.Diffuse);
            if (c != null) { vorher[i].set(c.color); m.set(ColorAttribute.createDiffuse(WEISS[i])); }
        }
        if (modell == null) {
            Bau b = new Bau();
            ModelBuilder mb = new ModelBuilder();
            mb.begin();
            mb.node().id = "helm";
            b.kugel((x, y, z) -> z > .52f && y > -.45f && y < .6f ? 0xe0a030 : 0xf2f4f6, 0, .24f, 0, .4f, .95f, 16, 10, -1).rohr(0xc0c4ca, 0, -.1f, 0, .3f, 0, .3f, 12).q(0xd22a22, 0, .63f, 0, .1f, .05f, .5f);
            b.teil(mb, "helm", Bau.matt());
            mb.node().id = "tornister";
            b.q(0xe6e8ec, 0, .4f, -.3f, .5f, .66f, .3f).q(0x8a9098, 0, .4f, -.47f, .34f, .4f, .06f).q(0xd22a22, 0, .62f, .165f, .16f, .16f, .03f).q(0xffffff, 0, .62f, .185f, .11f, .035f, .02f).q(0xffffff, 0, .62f, .185f, .035f, .11f, .02f).q(0x50606c, 0, .3f, .17f, .26f, .18f, .06f).q(0x50e080, -.06f, .32f, .205f, .06f, .05f, .02f);
            b.teil(mb, "tornister", Bau.matt());
            modell = mb.end();
        }
        helm = modell.getNode("helm").copy(); tornister = modell.getNode("tornister").copy();
        p.instance.getNode("head").addChild(helm);
        p.instance.getNode("torso").addChild(tornister);
    }

    void ausziehen() {
        if (an == null) return;
        for (int i = 0; i < 3; i++) {
            Material m = an.instance.getMaterial(STOFF[i]);
            if (m != null) m.set(ColorAttribute.createDiffuse(vorher[i]));
        }
        an.instance.getNode("head").removeChild(helm);
        an.instance.getNode("torso").removeChild(tornister);
        an = null;
    }
}
