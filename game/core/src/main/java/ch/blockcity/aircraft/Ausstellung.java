package ch.blockcity.aircraft;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.economy.EconomySystem;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.weltraum.Bau;
import ch.blockcity.world.Lichter;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/** Eine F-35 zum Anschauen vor beiden Flugzeughändlern, mit Schild, Preis und Kaufknopf. */
public final class Ausstellung implements GameSystem {
    private static final float[][] ORT = {{3400, 507, -MathUtils.HALF_PI}, {1292, 4838, MathUtils.PI}};
    private final GameWorld w; private final CityMap.PointOfInterest[] laden = new CityMap.PointOfInterest[2]; private final ModelInstance[] jet = new ModelInstance[2], tafel = new ModelInstance[2]; @SuppressWarnings("unchecked") private final Array<ModelInstance>[] licht = new Array[2]; private final Vector3 v = new Vector3();
    public Ausstellung(GameWorld w) {
        this.w = w; for (int i = 0; i < 2; i++) { v.set(ORT[i][0], 0, ORT[i][1]); CityMap.PointOfInterest p = w.city.nearestPoi("plane_shop", v); if (p == null || p.pos.dst2(v) > 60 * 60) continue; laden[i] = p; boolean quer = Math.abs(MathUtils.sin(ORT[i][2])) > .5f; float a = quer ? 7 : 2, b = quer ? 2 : 7; w.city.fest(v.x - a, 0, v.z - b, v.x + a, 2.4f, v.z + b); }
    }
    @Override public void update(GameWorld world, float dt) {
        if (w.player.vehicle != null || w.player.dead || MenuUi.isOpen()) return; for (int i = 0; i < 2; i++) { if (laden[i] == null || w.player.pos.y > 4 || v.set(ORT[i][0], 0, ORT[i][1]).dst2(w.player.pos) > 11 * 11 || laden[i].pos.dst2(w.player.pos) < 25) continue; EconomySystem e = EconomySystem.get(w); boolean mein = e.hatFlugzeug(5); w.player.claimAction(mein ? "HERHOLEN" : "KAUFEN"); if (w.controls.actionPressed) { w.controls.actionPressed = false; if (mein) w.toast(e.flugzeugHolen(5), 4); else e.jetKaufen(laden[i]); } }
    }
    private void bauen(int i) {
        AircraftModels.registerAll(w.models); jet[i] = new ModelInstance(w.models.get("ac_f35")); jet[i].transform.setToTranslation(ORT[i][0], Airplane.F35.gear + .12f, ORT[i][1]).rotateRad(Vector3.Y, ORT[i][2]); Bau b = new Bau(); Lichter l = new Lichter();
        b.rohr(0x2a3038, 0, .02f, 0, 9, .12f, 9, 28).rohr(0xf2c018, 0, .1f, 0, 9.2f, .13f, 9.2f, 28).rohr(0x2a3038, 0, .12f, 0, 8.7f, .15f, 8.7f, 28); for (int k = -1; k <= 1; k += 2) b.q(0xa8b0b8, k * 3.6f, 2, 8.4f, .2f, 4, .2f); b.q(0x14202e, 0, 4.4f, 8.4f, 9.6f, 3, .3f); l.tafel("F-35", 0, 4.55f, 8.14f, .22f, 0xffd040); l.tafel("FESTPREIS 6 MIO", 0, 3.25f, 8.14f, .13f, 0xffffff);
        tafel[i] = new ModelInstance(b.modell(Bau.glatt())); licht[i] = l.fertig(); tafel[i].transform.setToTranslation(ORT[i][0], 0, ORT[i][1]); for (ModelInstance m : licht[i]) m.transform.set(tafel[i].transform);
    }
    @Override public void render3d(GameWorld world, RenderContext ctx) {
        if (w.city.fremd != null) return; for (int i = 0; i < 2; i++) { if (laden[i] == null) continue; v.set(ORT[i][0], 0, ORT[i][1]); float weit = ctx.viewDistance + 20; if (ctx.cam.position.dst2(v) > weit * weit) continue; if (jet[i] == null) bauen(i); ctx.batch.render(tafel[i], ctx.env); for (ModelInstance m : licht[i]) ctx.batch.render(m, ctx.env); ctx.batch.render(jet[i], ctx.env); }
    }
}
