package ch.blockcity.render;

import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.g3d.Renderable;
import com.badlogic.gdx.graphics.g3d.Shader;
import com.badlogic.gdx.graphics.g3d.shaders.DefaultShader;
import com.badlogic.gdx.graphics.g3d.utils.DefaultShaderProvider;

/** Der normale Shader, dazu die Laternen und Scheinwerfer aus Licht und die Spiegelbilder aus Spiegel. */
final class StadtShader extends DefaultShader {
    private final Quelle q;
    private StadtShader(Renderable r, Config c, Quelle q) { super(r, c); this.q = q; Nass.ablegen(program); }
    @Override public void begin(Camera camera, com.badlogic.gdx.graphics.g3d.utils.RenderContext context) {
        super.begin(camera, context);
        if (program.hasUniform("u_nachtlicht")) q.licht.setzen(program);
        if (program.hasUniform("u_fein")) program.setUniformf("u_fein", Glanz.aus || ch.blockcity.ui.Settings.quality <= 0 ? 0 : 1);
        if (program.hasUniform("u_rand")) program.setUniformf("u_rand", Fernsicht.rand);
        if (program.hasUniform("u_dunst")) program.setUniformf("u_dunst", Fernsicht.dunst); if (program.hasUniform("u_nachts")) program.setUniformf("u_nachts", Fernsicht.nacht);
        if (program.hasUniform("u_wetter")) program.setUniformf("u_wetter", Nass.zeit, Nass.regen, Nass.tau);
        if (program.hasUniform("u_spiegelAn")) q.spiegel.setzen(program, context, camera);
    }
    static final class Quelle extends DefaultShaderProvider {
        final Licht licht; final Spiegel spiegel;
        Quelle(Config c, Licht l, Spiegel s) { super(c); licht = l; spiegel = s; }
        @Override protected Shader createShader(Renderable r) { return new StadtShader(r, config, this); }
    }
}
