package ch.blockcity.debug;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.profiling.GLProfiler;
import java.util.HashMap;

/** Optionaler Profiler: Env BLOCKCITY_PROFILE=1 (Desktop) oder Einstellung "FPS anzeigen" (Handy). Loggt 1x/s nach stdout/Logcat. */
public final class Profiler {
    private Profiler() {}
    public static boolean on;
    private static boolean forced;
    private static GLProfiler gl;
    private static float acc; private static int frames;
    private static long frameStart, updNs, renNs, hudNs, maxFrameNs;
    private static final HashMap<String, long[]> sys = new HashMap<>();

    private static Object mx; private static java.lang.reflect.Method allocM; private static long allocLast;
    private static long allocBytes() {
        try {
            if (allocM == null) {
                Class<?> mf = Class.forName("java.lang.management.ManagementFactory");
                mx = mf.getMethod("getThreadMXBean").invoke(null);
                allocM = Class.forName("com.sun.management.ThreadMXBean").getMethod("getThreadAllocatedBytes", long.class);
                allocM.setAccessible(true);
            }
            return (Long) allocM.invoke(mx, Thread.currentThread().getId());
        } catch (Throwable t) { return -1; }
    }

    public static void init() {
        String e = System.getenv("BLOCKCITY_PROFILE");
        forced = e != null && !e.isEmpty() && Gdx.app.getType() == Application.ApplicationType.Desktop;
    }

    /** Pro Frame aufrufen: schaltet je nach Einstellung ein/aus. */
    public static void frameBegin() {
        boolean want = forced || ch.blockcity.ui.Settings.showFps;
        if (want != on) {
            on = want;
            if (on) { gl = new GLProfiler(Gdx.graphics); gl.enable(); }
            else if (gl != null) { gl.disable(); gl = null; }
            acc = 0; frames = 0;
        }
        if (on) frameStart = System.nanoTime();
    }

    public static long t() { return on ? System.nanoTime() : 0L; }
    public static void addUpdate(long t0) { if (on) updNs += System.nanoTime() - t0; }
    public static void addRender(long t0) { if (on) renNs += System.nanoTime() - t0; }
    public static void addHud(long t0) { if (on) hudNs += System.nanoTime() - t0; }

    public static void addSystem(Object s, long t0) {
        if (!on) return;
        String n = s.getClass().getSimpleName();
        long[] a = sys.get(n);
        if (a == null) { a = new long[1]; sys.put(n, a); }
        a[0] += System.nanoTime() - t0;
    }

    public static void frameEnd(float delta) {
        if (!on) return;
        long f = System.nanoTime() - frameStart;
        if (f > maxFrameNs) maxFrameNs = f;
        acc += delta; frames++;
        if (acc < 1f) return;
        float n = frames;
        StringBuilder sb = new StringBuilder(256);
        sb.append(String.format("[PROF] fps=%.0f cpu/frame=%.1fms (upd %.1f render %.1f hud %.1f) max=%.1fms | calls=%.0f draw=%.0f tex=%.0f shader=%.0f verts=%.0f | heap=%dMB",
                n / acc, (updNs + renNs + hudNs) / n / 1e6, updNs / n / 1e6, renNs / n / 1e6, hudNs / n / 1e6, maxFrameNs / 1e6,
                gl.getCalls() / n, gl.getDrawCalls() / n, gl.getTextureBindings() / n, gl.getShaderSwitches() / n,
                gl.getVertexCount().total / n, Gdx.app.getJavaHeap() / (1024 * 1024)));
        if (Gdx.app.getType() == Application.ApplicationType.Desktop) {
            long a = allocBytes();
            if (a >= 0) { sb.append(String.format(" alloc=%.0fKB/frame", (a - allocLast) / n / 1024.0)); allocLast = a; }
        }
        sb.append(String.format(" chunks=%d cverts=%dk maxBuild=%.0fms", ch.blockcity.render.CityRenderer.statLive, ch.blockcity.render.CityRenderer.statVerts / 1000, ch.blockcity.render.CityRenderer.statMaxBuildMs));
        sb.append(" | sys(ms):");
        for (java.util.Map.Entry<String, long[]> e : sys.entrySet()) {
            float ms = e.getValue()[0] / n / 1e6f;
            if (ms >= 0.05f) sb.append(' ').append(e.getKey()).append('=').append(String.format("%.2f", ms));
            e.getValue()[0] = 0;
        }
        System.out.println(sb);
        gl.reset();
        acc = 0; frames = 0; updNs = renNs = hudNs = maxFrameNs = 0;
    }
}
