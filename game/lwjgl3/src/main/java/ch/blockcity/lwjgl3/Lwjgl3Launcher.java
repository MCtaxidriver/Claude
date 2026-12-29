package ch.blockcity.lwjgl3;

import com.badlogic.gdx.ApplicationListener;
import com.badlogic.gdx.Files;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;

import ch.blockcity.BlockCityGame;

/**
 * Launches the desktop (LWJGL3) application.
 *
 * <p>Environment variables / system properties (system property wins, e.g. -Dblockcity.screenshot=...):
 * <ul>
 *   <li>BLOCKCITY_SCREENSHOT=path.png - write a screenshot of the framebuffer, then exit</li>
 *   <li>BLOCKCITY_SCREENSHOT_AFTER=seconds - when to take it (default 5). A comma separated
 *       list ("2,5,8") takes several shots named path-1.png, path-2.png, ... and exits after the last</li>
 *   <li>BLOCKCITY_WINDOW=WIDTHxHEIGHT - window size (default 1280x720)</li>
 *   <li>BLOCKCITY_AUDIO=0/1 - disable/enable audio (default: off in screenshot mode, on otherwise)</li>
 *   <li>BLOCKCITY_AUTOPILOT etc. are simply passed through in the environment for the core game</li>
 * </ul>
 */
public class Lwjgl3Launcher {
    public static void main(String[] args) {
        String shot = setting("BLOCKCITY_SCREENSHOT", null);
        boolean screenshotMode = shot != null && !shot.isEmpty();

        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("Block City");
        int[] size = parseSize(setting("BLOCKCITY_WINDOW", "1280x720"));
        config.setWindowedMode(size[0], size[1]);
        config.setResizable(!screenshotMode);
        config.useVsync(!screenshotMode);
        // capped at 60 so software GL under Xvfb does not starve parallel builds
        config.setForegroundFPS(60);
        config.setIdleFPS(screenshotMode ? 60 : 30);
        config.setPauseWhenMinimized(!screenshotMode);
        config.setPauseWhenLostFocus(false);
        config.setBackBufferConfig(8, 8, 8, 8, 24, 8, 0);
        config.setWindowIcon(Files.FileType.Classpath,
                "icons/blockcity128.png", "icons/blockcity64.png", "icons/blockcity32.png", "icons/blockcity16.png");
        String audio = setting("BLOCKCITY_AUDIO", screenshotMode ? "0" : "1");
        if ("0".equals(audio) || "false".equalsIgnoreCase(audio)) {
            config.disableAudio(true);
        }

        String web = setting("BLOCKCITY_WEB", "../web/build/dist/js/webapp");
        ch.blockcity.netz.WlanLeitung netz = new ch.blockcity.netz.WlanLeitung(p -> com.badlogic.gdx.Gdx.files.absolute(new java.io.File(web, p).getAbsolutePath()));
        ch.blockcity.netz.Netz.leitung = netz;
        String mit = setting("BLOCKCITY_NETZ", null); // "oeffnen" oder die Adresse einer offenen Stadt
        if (mit != null) { if (mit.equals("oeffnen")) netz.oeffnen(); else netz.beitreten(mit); }

        ch.blockcity.spass.Clip.geraet = new ch.blockcity.spass.Clip.Geraet() {
            private final java.io.File ordner = new java.io.File(System.getProperty("user.home"), "BlockCity Clips");
            @Override public ch.blockcity.spass.Clip.Schreiber oeffnen(String name, int bps) throws java.io.IOException { ordner.mkdirs(); return new ch.blockcity.clip.Mp4Schreiber(new java.io.File(ordner, name), bps); }
            @Override public boolean ablegen(String name) { return false; }
            @Override public void teilen() { }
        };
        ApplicationListener game = new BlockCityGame();
        if (screenshotMode) {
            game = new ScreenshotListener(game, shot, setting("BLOCKCITY_SCREENSHOT_AFTER", "5"));
        }
        new Lwjgl3Application(game, config);
    }

    /** Reads a setting from a system property (blockcity.foo_bar) or an environment variable (BLOCKCITY_FOO_BAR). */
    static String setting(String envName, String def) {
        String prop = System.getProperty(envName.toLowerCase().replaceFirst("_", "."));
        if (prop != null) return prop;
        String env = System.getenv(envName);
        return env != null ? env : def;
    }

    private static int[] parseSize(String s) {
        try {
            String[] p = s.toLowerCase().split("x");
            return new int[] {Integer.parseInt(p[0].trim()), Integer.parseInt(p[1].trim())};
        } catch (RuntimeException e) {
            return new int[] {1280, 720};
        }
    }
}
