package ch.blockcity.audio;

import ch.blockcity.GameWorld;
import ch.blockcity.aircraft.Helicopter;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.systems.GameListener;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.ui.Settings;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.ObjectMap;

import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Alle Sounds werden zur Laufzeit synthetisiert (Synth), als WAV in lokalen Speicher geschrieben und als Sound geladen.
 * Statische API: {@link #play}, {@link #playAt}. Alles ist abgesichert: ohne Audio-Gerät passiert einfach nichts.
 */
public class AudioSystem implements GameSystem, GameListener {
    private static final String VER = "v1";
    private static AudioSystem inst;

    private final GameWorld world;
    private final boolean enabled;
    private final ObjectMap<String, Sound> sounds = new ObjectMap<>();
    private final ObjectMap<String, Long> lastPlayed = new ObjectMap<>();
    private final ConcurrentLinkedQueue<String> ready = new ConcurrentLinkedQueue<>();
    private Music music;
    private boolean musicReady;

    private long engineId = -1, rotorId = -1, sirenId = -1;
    private Sound engineSnd, rotorSnd, sirenSnd;
    private float sirenScan, stepTimer;
    private final Vector3 tmp = new Vector3();

    public AudioSystem(GameWorld w) {
        this.world = w;
        boolean ok = false;
        try { ok = Gdx.audio != null && Gdx.files != null; } catch (Throwable ignored) {}
        enabled = ok;
        inst = this;
        if (!enabled) return;
        Thread t = new Thread(this::generate, "sfx-gen");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }

    private static String file(String name) { return "sfx/" + name + "_" + VER + ".wav"; }

    private void generate() {
        try {
            String[] names = new String[Synth.NAMES.length + 2];
            System.arraycopy(Synth.NAMES, 0, names, 0, Synth.NAMES.length);
            names[names.length - 2] = "rotor";
            names[names.length - 1] = "music";
            for (String n : names) {
                try {
                    com.badlogic.gdx.files.FileHandle fh = Gdx.files.local(file(n));
                    if (!fh.exists() || fh.length() < 100) {
                        Synth s = new Synth();
                        float[] data = n.equals("music") ? s.music() : s.make(n);
                        fh.writeBytes(Synth.wav(data), false);
                    }
                    ready.add(n);
                } catch (Throwable t) { /* diesen Sound überspringen */ }
            }
        } catch (Throwable ignored) {}
    }

    /** Auf dem Haupt-Thread: pro Frame höchstens einen fertigen Sound laden. */
    private void loadOne() {
        String n = ready.poll();
        if (n == null) return;
        try {
            if (n.equals("music")) {
                music = Gdx.audio.newMusic(Gdx.files.local(file(n)));
                music.setLooping(true);
                musicReady = true;
            } else {
                Sound s = Gdx.audio.newSound(Gdx.files.local(file(n)));
                sounds.put(n, s);
                if (n.equals("engine")) engineSnd = s;
                else if (n.equals("rotor")) rotorSnd = s;
                else if (n.equals("siren")) sirenSnd = s;
            }
        } catch (Throwable ignored) {}
    }

    private static String alias(String n) {
        switch (n) {
            case "shotgun": return "shot_heavy";
            case "punch": return "hit";
            case "footstep": return "step";
            case "ding": return "cash";
            default: return n;
        }
    }

    // ------------------------------------------------------------ statische API

    /** Einmaliger Sound ohne Position (UI, Geld ...). Namen: shot, shotgun, explosion, punch, horn, cash, click, step ... */
    public static void play(GameWorld w, String name, float volume) {
        AudioSystem a = inst;
        if (a != null) a.playInternal(name, volume, 0f, 1f);
    }

    /** Wie {@link #play(GameWorld, String, float)} mit eigener Tonhöhe (1 = normal). */
    public static void play(String name, float volume, float pitch) {
        AudioSystem a = inst;
        if (a != null) a.playInternal(name, volume, 0f, pitch);
    }

    /** Sound an einer Weltposition: Lautstärke fällt mit der Distanz zur Kamera, Stereo-Panning. */
    public static void playAt(String name, Vector3 pos, float volume) {
        AudioSystem a = inst;
        if (a == null || !a.enabled || pos == null) return;
        try {
            Vector3 c = a.world.camera.cam.position;
            float dx = pos.x - c.x, dy = pos.y - c.y, dz = pos.z - c.z;
            float d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            float maxD = name.equals("explosion") ? 170f : 100f;
            if (d >= maxD) return;
            float k = 1f - d / maxD;
            Vector3 dir = a.world.camera.cam.direction;
            float rx = dir.z, rz = -dir.x, rl = (float) Math.sqrt(rx * rx + rz * rz);
            float pan = rl > 1e-3f && d > 1f ? Math.max(-1f, Math.min(1f, (dx * rx + dz * rz) / rl / d)) : 0f;
            a.playInternal(name, volume * k * k, pan * 0.8f, 1f);
            if (name.equals("explosion")) a.world.camera.shakeAt(pos, 0.9f, 70f);
        } catch (Throwable ignored) {}
    }

    private void playInternal(String name, float volume, float pan, float pitch) {
        if (!enabled) return;
        try {
            name = alias(name);
            Sound s = sounds.get(name);
            if (s == null) return;
            long now = System.nanoTime();
            Long last = lastPlayed.get(name);
            if (last != null && now - last < 45_000_000L) return;
            lastPlayed.put(name, now);
            float v = volume * Settings.volume;
            if (v > 0.01f) s.play(Math.min(1f, v), pitch, pan);
        } catch (Throwable ignored) {}
    }

    /** Pro Frame vom GameScreen aufgerufen (auch bei Pause: dann Schleifen leise). */
    public static void tick(GameWorld w, float dt) {
        AudioSystem a = inst;
        if (a != null && a.enabled) {
            try { a.tickInternal(w, dt); } catch (Throwable ignored) {}
        }
    }

    private void tickInternal(GameWorld w, float dt) {
        loadOne();
        boolean paused = w.paused;
        float vol = Settings.volume;
        // Musik
        if (musicReady && music != null) {
            if (Settings.music && vol > 0.01f) {
                music.setVolume(vol * (paused ? 0.25f : 0.3f));
                if (!music.isPlaying()) music.play();
            } else if (music.isPlaying()) music.pause();
        }
        Vehicle v = w.player.vehicle;
        // Motor / Rotor
        boolean heli = v instanceof Helicopter;
        boolean wantEngine = v != null && !paused && !heli && engineSnd != null;
        boolean wantRotor = heli && !paused && rotorSnd != null;
        if (wantEngine) {
            if (engineId < 0) engineId = engineSnd.loop(0f, 0.7f, 0f);
            float sp = Math.abs(v.speed);
            float pitch = v.isAircraft() ? 1.1f + Math.min(0.6f, sp / 120f) : 0.7f + Math.min(1.5f, sp / 24f);
            engineSnd.setPitch(engineId, pitch);
            engineSnd.setVolume(engineId, Math.min(1f, 0.28f * vol));
        } else if (engineId >= 0) { try { engineSnd.stop(engineId); } catch (Throwable ignored) {} engineId = -1; }
        if (wantRotor) {
            if (rotorId < 0) rotorId = rotorSnd.loop(0f, 1f, 0f);
            rotorSnd.setPitch(rotorId, 0.9f + Math.min(0.4f, Math.abs(v.speed) / 60f));
            rotorSnd.setVolume(rotorId, Math.min(1f, 0.45f * vol));
        } else if (rotorId >= 0) { try { rotorSnd.stop(rotorId); } catch (Throwable ignored) {} rotorId = -1; }
        // Sirene: nächster Polizeiwagen mit Blaulicht
        sirenScan -= dt;
        if (paused) {
            if (sirenId >= 0 && sirenSnd != null) sirenSnd.setVolume(sirenId, 0f);
        } else if (sirenSnd != null && sirenScan <= 0f) {
            sirenScan = 0.2f;
            float best = 80f * 80f;
            for (int i = 0; i < w.vehicles.size; i++) {
                Vehicle c = w.vehicles.get(i);
                if (c instanceof Car && ((Car) c).sirenOn && !((Car) c).exploded) {
                    float d2 = c.pos.dst2(w.player.pos);
                    if (d2 < best) best = d2;
                }
            }
            if (best < 80f * 80f) {
                float k = 1f - (float) Math.sqrt(best) / 80f;
                if (sirenId < 0) sirenId = sirenSnd.loop(0f, 1f, 0f);
                sirenSnd.setVolume(sirenId, Math.min(1f, k * k * 0.5f * vol + 0.02f));
            } else if (sirenId >= 0) { sirenSnd.stop(sirenId); sirenId = -1; }
        }
        // Schritte
        if (!paused && v == null && !w.player.dead && w.player.onGround) {
            float sp = (float) Math.sqrt(w.player.vel.x * w.player.vel.x + w.player.vel.z * w.player.vel.z);
            if (sp > 1.5f) {
                stepTimer -= dt;
                if (stepTimer <= 0f) { stepTimer = sp > 5f ? 0.28f : 0.42f; playInternal("step", 0.35f, 0f, 0.9f + w.rnd.nextFloat() * 0.25f); }
            } else stepTimer = 0.05f;
        }
    }

    // ------------------------------------------------------------ Ereignisse

    @Override public void update(GameWorld world, float dt) {}

    @Override
    public void onMoneyChanged(GameWorld w, int delta) {
        if (delta > 0) playInternal("cash", 0.6f, 0f, 1f);
    }

    @Override
    public void onPlayerEnteredVehicle(GameWorld w, Vehicle v) { playInternal("door", 0.6f, 0f, 1f); }

    @Override
    public void onCarjack(GameWorld w, Vehicle v, ch.blockcity.entity.Character previousDriver) { playInternal("door", 0.6f, 0f, 1f); }

    public static void dispose() {
        AudioSystem a = inst;
        inst = null;
        if (a == null) return;
        try {
            for (Sound s : a.sounds.values()) s.dispose();
            if (a.music != null) a.music.dispose();
        } catch (Throwable ignored) {}
    }
}
