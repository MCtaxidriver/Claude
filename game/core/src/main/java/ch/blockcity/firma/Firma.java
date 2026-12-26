package ch.blockcity.firma;

import ch.blockcity.GameWorld;
import ch.blockcity.netz.Mitspieler;
import ch.blockcity.systems.GameSystem;

public final class Firma implements GameSystem {
    public static final String PREFS = "blockcity-firma";
    private final GameWorld w;
    public Firma(GameWorld w) { this.w = w; }
    public static Firma get(GameWorld w) { return w.system(Firma.class); }
    public static float schutz(GameWorld w) { return 0; }
    public void lies(Mitspieler m, String[] p) { }
    @Override public void update(GameWorld world, float dt) { }
    @Override public void render3d(GameWorld world, ch.blockcity.render.RenderContext ctx) { }
}
