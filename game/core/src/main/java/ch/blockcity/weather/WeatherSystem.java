package ch.blockcity.weather;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.systems.GameSystem;
import com.badlogic.gdx.math.MathUtils;

/**
 * Wetter: sonnig, bewölkt, Nebel, Regen, Gewitter. Wechselt alle paar Spielstunden mit weichen Übergängen.
 * Statische Ausgabewerte werden von WorldRenderer (Licht/Nebel), Car (Grip) und WeatherHud (Regen) gelesen.
 */
public class WeatherSystem implements GameSystem {
    public static final int SUNNY = 0, CLOUDY = 1, FOG = 2, RAIN = 3, STORM = 4;
    private static final String[] NAMES = {"Sonnig", "Bewölkt", "Nebel", "Regen", "Gewitter"};
    private static final float[] DARK = {0f, 0.35f, 0.3f, 0.6f, 0.85f};
    private static final float[] FOGM = {1f, 0.85f, 0.3f, 0.6f, 0.45f};
    private static final float[] RAINI = {0f, 0f, 0f, 0.7f, 1f};

    /** Wetter ein/aus. */
    public static boolean enabled = true;
    /** 0..1: Himmel/Licht abdunkeln. */
    public static float dark;
    /** Faktor auf die Sichtweite (Nebel). */
    public static float fogMul = 1f;
    /** 0..1: kurzer Blitz-Aufheller. */
    public static float flash;
    /** 0..1: Regenstärke. */
    public static float rain;
    /** Wie nass der Boden ist. Er wird im Regen schnell nass und trocknet danach langsam. */
    public static float naesse;
    /** Faktor auf den Autogrip (nass = weniger). */
    public static float gripFactor = 1f;

    private static final boolean FAST = System.getenv("BLOCKCITY_WEATHER_FAST") != null; // Debug
    private int state = SUNNY;
    private float timer = 90f;
    private float flashTimer = 6f, thunderIn = -1f, flashAge = 99f;
    private float flashPeak;

    public static WeatherSystem get(GameWorld w) { return w.system(WeatherSystem.class); }

    public WeatherSystem(GameWorld w) {
        dark = 0f; fogMul = 1f; flash = 0f; rain = 0f; naesse = 0f; gripFactor = 1f;
        enabled = ch.blockcity.ui.Settings.weather;
        String dbg = System.getenv("BLOCKCITY_WEATHER"); // nur Desktop-Debug
        if (dbg != null) {
            try { state = MathUtils.clamp(Integer.parseInt(dbg), 0, 4); timer = 1e9f; dark = DARK[state]; fogMul = FOGM[state]; rain = naesse = RAINI[state]; } catch (RuntimeException ignored) { }
        }
    }

    public String name() { return NAMES[state]; }
    public int state() { return state; }
    /** Handy: Wetter setzen (Werte werden im update sanft angeglichen). */
    public void force(int s) { if (fremd) return; state = MathUtils.clamp(s, 0, 4); timer = 240f; }

    /** In einer gemeinsamen Stadt gibt ein Gerät das Wetter vor, die anderen folgen. */
    private boolean fremd;
    public void vorgabe(int s, float nass) { fremd = true; state = MathUtils.clamp(s, 0, 4); if (Math.abs(nass - naesse) > .25f) naesse = nass; }
    public void frei() { if (fremd) { fremd = false; timer = 60f + MathUtils.random(100f); } }
    public void blitz(float hell, float donner) { flashAge = 0f; flashPeak = hell; thunderIn = donner; }

    /** Nach dem Schlafen: neues Wetter wählen. */
    public void reroll() { if (fremd || ch.blockcity.netz.Netz.zusammen()) return; pickNext(); timer = 120f + MathUtils.random(120f); }

    private void pickNext() {
        float r = MathUtils.random();
        int n;
        switch (state) {
            case SUNNY: n = r < 0.75f ? CLOUDY : (r < 0.9f ? FOG : SUNNY); break;
            case CLOUDY: n = r < 0.35f ? SUNNY : (r < 0.55f ? FOG : (r < 0.9f ? RAIN : STORM)); break;
            case FOG: n = r < 0.6f ? SUNNY : CLOUDY; break;
            case RAIN: n = r < 0.25f ? STORM : (r < 0.6f ? CLOUDY : SUNNY); break;
            default: n = r < 0.6f ? RAIN : CLOUDY; break;
        }
        state = n;
    }

    @Override
    public void update(GameWorld w, float dt) {
        if (!enabled && !fremd) {
            state = SUNNY;
        } else {
            // 1 Spielstunde = 50 s; Wechsel alle 2-4 Spielstunden
            if (!fremd) timer -= FAST ? dt * 25f : dt;
            if (timer <= 0) { pickNext(); timer = 100f + MathUtils.random(100f); }
        }
        float k = Math.min(1f, dt * 0.35f);
        dark += (DARK[state] - dark) * k;
        fogMul += (FOGM[state] - fogMul) * k;
        rain += (RAINI[state] - rain) * k;
        naesse += MathUtils.clamp((ch.blockcity.world.Winter.an() ? 0 : rain) - naesse, -dt / 45f, dt / 12f);
        gripFactor = 1f - 0.22f * rain;
        if (state == STORM && rain > 0.6f && !fremd && !ch.blockcity.world.Winter.an()) {
            flashTimer -= dt;
            if (flashTimer <= 0) {
                flashTimer = 5f + MathUtils.random(12f);
                flashAge = 0f;
                flashPeak = 0.8f + MathUtils.random(0.2f);
                thunderIn = 0.4f + MathUtils.random(2.5f);
                ch.blockcity.netz.Netz.blitz(flashPeak, thunderIn);
            }
        }
        flashAge += dt;
        float f = 0f;
        if (flashAge < 0.1f) f = 1f;
        else if (flashAge < 0.18f) f = 0.2f;
        else if (flashAge < 0.3f) f = 0.9f;
        else if (flashAge < 0.8f) f = 0.9f * (1f - (flashAge - 0.3f) / 0.5f);
        flash = f * flashPeak;
        if (thunderIn >= 0f) {
            thunderIn -= dt;
            if (thunderIn < 0f) { AudioSystem.play(w, "thunder", 0.9f); thunderIn = -1f; }
        }
    }
}
