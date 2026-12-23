package ch.blockcity.lwjgl3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.zip.Deflater;

import com.badlogic.gdx.ApplicationListener;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.utils.BufferUtils;
import com.badlogic.gdx.utils.ScreenUtils;

/**
 * Wraps the real game: delegates everything, and after the configured wall-clock time(s) reads the
 * back buffer, writes it as PNG and finally exits the application. Desktop-only test helper.
 */
public class ScreenshotListener implements ApplicationListener {
    private final ApplicationListener delegate;
    private final String path;
    private float[] times;
    private int next;
    private long startNanos;
    private long frames;
    private boolean exiting;

    public ScreenshotListener(ApplicationListener delegate, String path, String after) {
        this.delegate = delegate;
        this.path = path;
        List<Float> list = new ArrayList<>();
        for (String s : after.split(",")) {
            s = s.trim();
            if (s.isEmpty()) continue;
            try {
                list.add(Float.parseFloat(s));
            } catch (NumberFormatException e) {
                System.err.println("[screenshot] bad BLOCKCITY_SCREENSHOT_AFTER value: " + s);
            }
        }
        if (list.isEmpty()) list.add(5f);
        times = new float[list.size()];
        for (int i = 0; i < times.length; i++) times[i] = list.get(i);
        java.util.Arrays.sort(times);
        if (tour != null && times.length == 1 && tour.length > 1) { // Ohne eigene Zeiten mache ich ein Bild pro Station
            float t = times[0];
            times = new float[tour.length];
            java.util.Arrays.fill(times, t);
        }
    }

    @Override
    public void create() {
        long t0 = System.nanoTime();
        delegate.create();
        if (tour != null && System.getenv("BLOCKCITY_TOUR_MASS") != null) {
            mass = new com.badlogic.gdx.graphics.profiling.GLProfiler(Gdx.graphics);
            mass.enable();
        }
        System.out.printf(Locale.ROOT, "[screenshot] create() took %.2fs, GL: %s / %s%n",
                (System.nanoTime() - t0) / 1e9,
                Gdx.gl.glGetString(com.badlogic.gdx.graphics.GL20.GL_RENDERER),
                Gdx.gl.glGetString(com.badlogic.gdx.graphics.GL20.GL_VERSION));
        startNanos = System.nanoTime();
    }

    @Override
    public void resize(int width, int height) {
        delegate.resize(width, height);
    }

    // Ich lese pro Bild die Zelle, die Blickrichtung in Grad und optional Höhe und Neigung.
    // Mit @datei lese ich die Stationen zeilenweise aus einer Datei.
    private final String[] tour = stationen(System.getenv("BLOCKCITY_TOUR"));
    /** Mit BLOCKCITY_TOUR_PAAR=1 rücke ich die Kamera um 2 cm und mache ein zweites Bild, damit flackernde Flächen auffallen. */
    private final boolean paar = System.getenv("BLOCKCITY_TOUR_PAAR") != null;

    /** Mit BLOCKCITY_TOUR_MASS=1 schreibe ich Zeichenaufrufe und Vertices jeder Station ins Protokoll. */
    private com.badlogic.gdx.graphics.profiling.GLProfiler mass;

    private static String[] stationen(String s) {
        if (s == null) return null;
        if (!s.startsWith("@")) return s.split(";");
        return new FileHandle(new java.io.File(s.substring(1))).readString("UTF-8").trim().split("\\s*\\n\\s*");
    }
    private int stand = -1;
    private int bilder;

    private void aufstellen() {
        if (next == stand || ch.blockcity.GameScreen.current == null) return;
        stand = next;
        bilder = 0;
        String[] f = tour[next].split(",");
        float x = (Float.parseFloat(f[0]) + .5f) * 8;
        float z = (Float.parseFloat(f[1]) + .5f) * 8;
        float a = Float.parseFloat(f[2]) * com.badlogic.gdx.math.MathUtils.degreesToRadians;
        float h = f.length > 3 ? Float.parseFloat(f[3]) : 1.72f;
        float neigung = f.length > 4 ? Float.parseFloat(f[4]) : -1;
        float dx = (float)Math.sin(a), dz = (float)Math.cos(a);
        var w = ch.blockcity.GameScreen.current.world;
        h += w.city.boden(x, z); // Höhe über dem Hang
        w.player.pos.set(x - 1.5f*dx,w.groundHeight(x - 1.5f*dx, z - 1.5f*dz, 0),z - 1.5f*dz);
        w.player.vel.setZero();
        w.camera.orbit = false;
        w.camera.override = true;
        w.camera.overridePos.set(x,h,z);
        w.camera.overrideLook.set(x+dx,h+(float)Math.tan(Math.toRadians(neigung)),z+dz);
        w.camera.update(w,1);
    }

    @Override
    public void render() {
        if (tour != null && !exiting) aufstellen();
        if (mass != null) mass.reset();
        delegate.render();
        frames++;
        if (exiting || next >= times.length) return;
        float elapsed = (System.nanoTime() - startNanos) / 1e9f;
        // Szenarien lösen Fotos selber aus und melden, wenn sie fertig sind
        String foto = System.getProperty("blockcity.foto");
        if (foto != null) { System.clearProperty("blockcity.foto"); write(path.replaceAll("\\.png$", "") + "-" + foto + ".png", elapsed); }
        if (System.getProperty("blockcity.fertig") != null) elapsed = Float.MAX_VALUE;
        // always render at least a few frames before the first shot
        if (elapsed >= times[next] && frames >= 3 && (tour == null || ++bilder >= 26)) {
            String out = times.length == 1 ? path : numbered(path, next + 1);
            write(out, elapsed);
            if (mass != null) System.out.printf(Locale.ROOT, "[MASS] %d %s draw=%d verts=%.0f%n", next, tour[next], mass.getDrawCalls(), mass.getVertexCount().total);
            if (tour != null && paar) {
                var w = ch.blockcity.GameScreen.current.world;
                w.camera.overridePos.add(.02f, .01f, .02f);
                w.camera.overrideLook.add(.02f, .01f, .02f);
                boolean p = w.paused;
                w.paused = true;
                delegate.render();
                w.paused = p;
                write(out.replace(".png", "b.png"), elapsed);
            }
            next++;
            if (next >= times.length) {
                exiting = true;
                Gdx.app.exit();
            }
        }
    }

    private void write(String out, float elapsed) {
        int w = Gdx.graphics.getBackBufferWidth();
        int h = Gdx.graphics.getBackBufferHeight();
        byte[] pixels = ScreenUtils.getFrameBufferPixels(0, 0, w, h, true);
        for (int i = 3; i < pixels.length; i += 4) pixels[i] = (byte) 255; // opaque
        Pixmap pixmap = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        try {
            BufferUtils.copy(pixels, 0, pixmap.getPixels(), pixels.length);
            FileHandle fh = Gdx.files.absolute(new java.io.File(out).getAbsolutePath());
            PixmapIO.writePNG(fh, pixmap, Deflater.DEFAULT_COMPRESSION, false); // already flipped above
        } finally {
            pixmap.dispose();
        }
        System.out.printf(Locale.ROOT, "[screenshot] wrote %s (%dx%d) at t=%.1fs, frames=%d, avg fps=%.1f, current fps=%d%n",
                out, w, h, elapsed, frames, frames / Math.max(elapsed, 0.001f), Gdx.graphics.getFramesPerSecond());
    }

    private static String numbered(String p, int idx) {
        int dot = p.lastIndexOf('.');
        int slash = Math.max(p.lastIndexOf('/'), p.lastIndexOf('\\'));
        if (dot > slash) return p.substring(0, dot) + "-" + idx + p.substring(dot);
        return p + "-" + idx + ".png";
    }

    @Override
    public void pause() {
        delegate.pause();
    }

    @Override
    public void resume() {
        delegate.resume();
    }

    @Override
    public void dispose() {
        delegate.dispose();
    }
}
