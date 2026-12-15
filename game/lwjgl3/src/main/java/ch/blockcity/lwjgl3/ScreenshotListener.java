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
    private final float[] times;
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
    }

    @Override
    public void create() {
        long t0 = System.nanoTime();
        delegate.create();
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

    @Override
    public void render() {
        delegate.render();
        frames++;
        if (exiting || next >= times.length) return;
        float elapsed = (System.nanoTime() - startNanos) / 1e9f;
        // always render at least a few frames before the first shot
        if (elapsed >= times[next] && frames >= 3) {
            String out = times.length == 1 ? path : numbered(path, next + 1);
            write(out, elapsed);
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
