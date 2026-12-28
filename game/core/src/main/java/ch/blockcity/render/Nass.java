package ch.blockcity.render;

import ch.blockcity.GameWorld;
import ch.blockcity.weather.WeatherSystem;
import com.badlogic.gdx.math.MathUtils;

/** Was der Shader über das Wetter wissen muss: die Uhr für die Ringe in den Pfützen, wie stark es regnet und wie feucht die Nacht ist. */
final class Nass {
    static float zeit, regen, tau;
    private Nass() { }
    private static final String ORDNER = System.getenv("BLOCKCITY_SHADER"); private static int nr;
    /** Nur für Tests: legt den Text der Shader ab, damit ich sie mit den strengeren Regeln der Handys prüfen kann. */
    static com.badlogic.gdx.graphics.glutils.ShaderProgram ablegen(com.badlogic.gdx.graphics.glutils.ShaderProgram s) { if (ORDNER != null && s != null) { com.badlogic.gdx.Gdx.files.absolute(ORDNER + "/s" + ++nr + ".vert").writeString(s.getVertexShaderSource(), false); com.badlogic.gdx.Gdx.files.absolute(ORDNER + "/s" + nr + ".frag").writeString(s.getFragmentShaderSource(), false); } return s; }
    static void takt(GameWorld w, float dt, float nacht) {
        zeit = (zeit + (w.paused ? 0 : Math.min(dt, .05f))) % 600; boolean schnee = ch.blockcity.world.Winter.an(); regen = schnee || WorldRenderer.sparen ? 0 : WeatherSystem.rain;
        float soll = ch.blockcity.ui.Settings.effekte() > 0 && !WorldRenderer.sparen ? nacht * .55f : 0; tau += MathUtils.clamp(soll - tau, -dt * .2f, dt * .2f);
    }
}
