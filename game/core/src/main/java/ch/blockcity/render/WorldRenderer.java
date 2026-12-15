package ch.blockcity.render;

import ch.blockcity.GameWorld;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Vehicle;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight;
import com.badlogic.gdx.utils.Disposable;

/** Zeichnet die 3D-Welt: Stadt, Fahrzeuge, Figuren, dann die render3d-Teile der Systeme. */
public class WorldRenderer implements Disposable {
    public final ModelBatch batch = new ModelBatch();
    public final Environment env = new Environment();
    public final CityRenderer city;
    public final RenderContext ctx = new RenderContext();
    public final Color sky = new Color(0.55f, 0.75f, 0.95f, 1);
    public final DirectionalLight sun = new DirectionalLight();
    private final ColorAttribute ambient = new ColorAttribute(ColorAttribute.AmbientLight, 0.42f, 0.42f, 0.47f, 1f);
    private final ColorAttribute fog = new ColorAttribute(ColorAttribute.Fog, sky);

    public WorldRenderer(GameWorld world) {
        city = new CityRenderer(world.city);
        env.set(ambient);
        env.set(fog);
        sun.set(0.7f, 0.68f, 0.62f, -0.45f, -1f, -0.3f);
        env.add(sun);
        ctx.batch = batch;
        ctx.env = env;
    }

    /** Für ein Tag/Nacht-System: Licht- und Himmelfarben setzen. */
    public void setLighting(Color skyColor, float ambientLevel, Color sunColor) {
        sky.set(skyColor);
        fog.color.set(skyColor);
        ambient.color.set(ambientLevel, ambientLevel, ambientLevel * 1.05f, 1);
        sun.color.set(sunColor);
    }

    public void render(GameWorld w) {
        Gdx.gl.glClearColor(sky.r, sky.g, sky.b, 1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT);
        ctx.cam = w.camera.cam;
        ctx.cam.far = ctx.viewDistance + 40f;
        ctx.cam.update();
        batch.begin(ctx.cam);
        city.render(ctx);
        for (Vehicle v : w.vehicles) {
            if (v.instance == null) continue;
            if (v.pos.dst2(ctx.cam.position) > ctx.viewDistance * ctx.viewDistance) continue;
            v.syncInstance();
            ctx.draw(v.instance, v.pos, Math.max(v.length, 4f));
        }
        for (Character c : w.npcs) {
            if (c.instance == null || c.vehicle != null) continue;
            if (c.pos.dst2(ctx.cam.position) > 160f * 160f) continue;
            c.syncInstance();
            ctx.draw(c.instance, c.pos, 2f);
        }
        if (w.player.vehicle == null) {
            w.player.syncInstance();
            batch.render(w.player.instance, env);
        }
        for (int i = 0; i < w.systems.size; i++) w.systems.get(i).render3d(w, ctx);
        batch.end();
    }

    @Override
    public void dispose() {
        batch.dispose();
        city.dispose();
    }
}
