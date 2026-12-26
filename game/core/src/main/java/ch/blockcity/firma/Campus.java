package ch.blockcity.firma;
import ch.blockcity.GameWorld;
import ch.blockcity.systems.GameSystem;
public final class Campus implements GameSystem {
    public Campus(GameWorld w) { }
    public static Campus get(GameWorld w) { return w.system(Campus.class); }
    public String name(int i) { return "INDUSTRIEPARK"; } public int anzahl() { return 1; }
    @Override public void update(GameWorld world, float dt) { }
    @Override public void render3d(GameWorld world, ch.blockcity.render.RenderContext ctx) { }
}
