package ch.blockcity.audio;

import java.util.Random;

/**
 * Erzeugt alle Spielgeräusche per Code-Synthese (keine Audio-Dateien). Reines Java, ohne libGDX,
 * damit es in einem Hintergrund-Thread laufen kann. Ergebnis: 16-Bit-Mono-WAV-Bytes.
 */
final class Synth {
    static final int SR = 22050;
    private static final float TAU = (float) (Math.PI * 2);
    private final Random rnd = new Random(1234);

    /** Alle Effekt-Namen, die {@link #make(String)} kennt. */
    static final String[] NAMES = {
            "shot", "shot_heavy", "explosion", "engine", "horn", "siren", "cash", "click", "back", "step",
            "hit", "crash", "door", "pickup", "mission", "fail", "wanted", "reload", "empty", "rocket", "splash", "thunder"
    };

    float[] make(String name) {
        switch (name) {
            case "shot": return shot(0.2f, 30f, 0.55f, 0.5f);
            case "shot_heavy": return shot(0.5f, 9f, 0.35f, 1f);
            case "explosion": return explosion();
            case "engine": return engine();
            case "horn": return horn();
            case "siren": return siren();
            case "cash": return cash();
            case "click": return click(1500f, 0.035f);
            case "back": return click(900f, 0.04f);
            case "step": return step();
            case "hit": return hit();
            case "crash": return crash();
            case "door": return door();
            case "pickup": return arp(new float[]{880f, 1108.7f, 1318.5f}, 0.06f, 0.25f, 0.25f);
            case "mission": return arp(new float[]{523.3f, 659.3f, 784f, 1046.5f}, 0.11f, 1.0f, 0.5f);
            case "fail": return fail();
            case "wanted": return wanted();
            case "reload": return reload();
            case "empty": return click(520f, 0.05f);
            case "rocket": return rocket();
            case "splash": return splash();
            case "thunder": return thunder();
            case "rotor": return rotor();
        }
        return new float[SR / 10];
    }

    // ---------------------------------------------------------------- Effekte

    private float[] shot(float len, float decay, float bright, float bass) {
        int n = (int) (len * SR);
        float[] o = new float[n];
        float lp = 0, lp2 = 0, ph = 0;
        for (int i = 0; i < n; i++) {
            float t = i / (float) SR;
            float noise = rnd.nextFloat() * 2 - 1;
            float a = bright * (float) Math.exp(-t * 14) + 0.06f;
            lp += (noise - lp) * a;
            lp2 += (lp - lp2) * 0.5f;
            float env = t < 0.002f ? t / 0.002f : (float) Math.exp(-(t - 0.002f) * decay);
            float f = 50f + 140f * (float) Math.exp(-t * 30);
            ph += TAU * f / SR;
            float thump = (float) Math.sin(ph) * (float) Math.exp(-t * 18) * bass;
            o[i] = lp2 * env * 1.2f + thump * 0.8f;
        }
        reverb(o, 0.25f);
        return normalize(o, 0.95f);
    }

    private float[] thunder() {
        int n = (int) (3.5f * SR);
        float[] o = new float[n];
        float brown = 0, lp = 0;
        for (int i = 0; i < n; i++) {
            float t = i / (float) SR;
            float noise = rnd.nextFloat() * 2 - 1;
            brown = (brown + noise * 0.06f) * 0.99f;
            lp += (noise - lp) * 0.08f;
            float env = (t < 0.25f ? t / 0.25f : 1f) * (float) Math.exp(-t * 1.0f);
            float roll = 0.6f + 0.4f * (float) Math.sin(t * 9f + 3f * (float) Math.sin(t * 2.3f));
            o[i] = (brown * 3f + lp * 0.8f) * env * roll;
        }
        lowpass(o, 0.35f);
        reverb(o, 0.3f);
        return normalize(o, 0.9f);
    }

    private float[] explosion() {
        int n = (int) (2.0f * SR);
        float[] o = new float[n];
        float brown = 0, lp = 0, ph = 0;
        for (int i = 0; i < n; i++) {
            float t = i / (float) SR;
            float noise = rnd.nextFloat() * 2 - 1;
            brown = (brown + noise * 0.08f) * 0.985f;
            float a = 0.35f * (float) Math.exp(-t * 3) + 0.03f;
            lp += (noise - lp) * a;
            float env = t < 0.006f ? t / 0.006f : (float) Math.exp(-(t - 0.006f) * 2.4f);
            float f = 28f + 45f * (float) Math.exp(-t * 4);
            ph += TAU * f / SR;
            float rumble = (float) Math.sin(ph) * (float) Math.exp(-t * 2.5f);
            float crackle = 0;
            if (rnd.nextFloat() < 0.004f * (float) Math.exp(-t * 2)) crackle = (rnd.nextFloat() * 2 - 1) * 2f;
            o[i] = (lp * 1.3f + brown * 2.2f) * env + rumble * 0.9f + crackle * env;
        }
        lowpass(o, 0.5f);
        reverb(o, 0.35f);
        return normalize(o, 0.98f);
    }

    /** Nahtlos loopbarer Motor (1 s, Grundfrequenz 45 Hz). Tonhöhe wird beim Abspielen verändert. */
    private float[] engine() {
        int n = SR; // 1 s
        int period = 490; // 22050 / 45
        float[] o = new float[n];
        float[] phases = new float[8];
        for (int k = 0; k < phases.length; k++) phases[k] = rnd.nextFloat() * TAU;
        for (int i = 0; i < n; i++) {
            float t = i / (float) SR;
            float s = 0;
            for (int k = 1; k <= 8; k++) s += (float) Math.sin(TAU * 45f * k * t + phases[k - 1]) / (k * 0.8f + 0.4f);
            float p = (i % period) / (float) period;
            float pulse = (float) Math.exp(-p * 9) * (rnd.nextFloat() * 2 - 1) * (0.7f + rnd.nextFloat() * 0.3f);
            o[i] = s * 0.45f + pulse * 0.9f;
        }
        // Tiefpass zweimal durchlaufen lassen, damit der Filterzustand am Loop-Ende zum Anfang passt
        float y = 0;
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < n; i++) {
                y += (o[i] - y) * 0.25f;
                if (pass == 1) o[i] = y;
            }
        }
        return normalize(o, 0.8f);
    }

    /** Hubschrauber-Rotor: 1 s Schleife, 11 Blattschläge. */
    private float[] rotor() {
        int n = SR;
        float[] o = new float[n];
        int beats = 11;
        float lp = 0;
        for (int i = 0; i < n; i++) {
            float t = i / (float) SR;
            float p = (t * beats) % 1f;
            float env = (float) Math.exp(-p * 7f);
            float noise = rnd.nextFloat() * 2 - 1;
            lp += (noise - lp) * 0.12f;
            o[i] = lp * env * 1.6f + (float) Math.sin(TAU * 55f * t) * 0.25f + (float) Math.sin(TAU * beats * t) * 0.15f;
        }
        return normalize(o, 0.8f);
    }

    private float[] horn() {
        int n = (int) (0.45f * SR);
        float[] o = new float[n];
        float p1 = 0, p2 = 0;
        for (int i = 0; i < n; i++) {
            float t = i / (float) SR;
            p1 += 392f / SR; p2 += 494f / SR;
            float s1 = (p1 % 1f) < 0.5f ? 1 : -1, s2 = (p2 % 1f) < 0.5f ? 1 : -1;
            float env = Math.min(1f, t / 0.012f) * Math.min(1f, (0.45f - t) / 0.05f);
            o[i] = (s1 + s2) * 0.5f * env;
        }
        lowpass(o, 0.22f);
        lowpass(o, 0.35f);
        return normalize(o, 0.75f);
    }

    /** Zweiklang-Horn (tief/hoch), nahtlos loopbar (2.2 s). */
    private float[] siren() {
        float seg = 0.55f;
        float[] freqs = {440f, 585.4545f}; // ganze Zahl Schwingungen pro Segment
        int segN = (int) (seg * SR);
        int n = segN * 4;
        float[] o = new float[n];
        double ph = 0;
        for (int i = 0; i < n; i++) {
            int segI = i / segN;
            float f = freqs[segI % 2];
            ph += f / SR;
            float x = (float) Math.sin(ph * TAU);
            float s = (float) Math.tanh(x * 3) * 0.6f + (float) Math.sin(ph * TAU * 2) * 0.15f;
            o[i] = s;
        }
        return normalize(o, 0.7f);
    }

    private float[] cash() {
        int n = (int) (0.55f * SR);
        float[] o = new float[n];
        addTone(o, 1568f, 0f, 0.35f, 9f, 0.6f);
        addTone(o, 2093f, 0.075f, 0.45f, 6f, 0.8f);
        addTone(o, 4186f, 0.075f, 0.2f, 18f, 0.15f);
        return normalize(o, 0.7f);
    }

    private float[] click(float f, float len) {
        int n = (int) (len * SR);
        float[] o = new float[n];
        for (int i = 0; i < n; i++) {
            float t = i / (float) SR;
            o[i] = (float) Math.sin(TAU * f * t) * (float) Math.exp(-t * 120) + (rnd.nextFloat() * 2 - 1) * 0.15f * (float) Math.exp(-t * 400);
        }
        return normalize(o, 0.55f);
    }

    private float[] step() {
        int n = (int) (0.08f * SR);
        float[] o = new float[n];
        float lp = 0;
        for (int i = 0; i < n; i++) {
            float t = i / (float) SR;
            lp += ((rnd.nextFloat() * 2 - 1) - lp) * 0.12f;
            o[i] = lp * (float) Math.exp(-t * 55) + (float) Math.sin(TAU * 80 * t) * 0.3f * (float) Math.exp(-t * 60);
        }
        return normalize(o, 0.4f);
    }

    private float[] hit() {
        int n = (int) (0.18f * SR);
        float[] o = new float[n];
        float ph = 0, lp = 0;
        for (int i = 0; i < n; i++) {
            float t = i / (float) SR;
            ph += TAU * (45f + 70f * (float) Math.exp(-t * 30)) / SR;
            lp += ((rnd.nextFloat() * 2 - 1) - lp) * 0.3f;
            o[i] = (float) Math.sin(ph) * (float) Math.exp(-t * 22) + lp * (float) Math.exp(-t * 50) * 0.7f;
        }
        return normalize(o, 0.8f);
    }

    private float[] crash() {
        int n = (int) (0.7f * SR);
        float[] o = new float[n];
        float[] f = {310f, 467f, 733f, 1150f, 1720f};
        float lp = 0, ph = 0;
        for (int i = 0; i < n; i++) {
            float t = i / (float) SR;
            float noise = rnd.nextFloat() * 2 - 1;
            lp += (noise - lp) * 0.4f;
            float metal = 0;
            for (int k = 0; k < f.length; k++) metal += (float) Math.sin(TAU * f[k] * t + k) * (float) Math.exp(-t * (6 + k * 2));
            ph += TAU * (40f + 60f * (float) Math.exp(-t * 20)) / SR;
            o[i] = lp * (float) Math.exp(-t * 9) * 1.2f + metal * 0.25f * noiseMod(t) + (float) Math.sin(ph) * (float) Math.exp(-t * 14) * 0.8f;
        }
        reverb(o, 0.2f);
        return normalize(o, 0.9f);
    }

    private float noiseMod(float t) { return 0.6f + 0.4f * (float) Math.sin(t * 90); }

    private float[] door() {
        int n = (int) (0.22f * SR);
        float[] o = new float[n];
        float lp = 0;
        for (int i = 0; i < n; i++) {
            float t = i / (float) SR;
            lp += ((rnd.nextFloat() * 2 - 1) - lp) * 0.2f;
            o[i] = (float) Math.sin(TAU * 75 * t) * (float) Math.exp(-t * 28) + lp * (float) Math.exp(-t * 45) * 0.8f;
            if (t < 0.01f) o[i] += (float) Math.sin(TAU * 2200 * t) * 0.3f * (1 - t / 0.01f);
        }
        return normalize(o, 0.7f);
    }

    private float[] arp(float[] notes, float step, float len, float sustain) {
        int n = (int) (len * SR);
        float[] o = new float[n];
        for (int k = 0; k < notes.length; k++) {
            boolean last = k == notes.length - 1;
            float start = k * step;
            float dur = last ? Math.max(sustain, len - start) : step * 2.2f;
            addSquare(o, notes[k], start, dur, last ? 3.5f : 14f, 0.5f);
        }
        lowpass(o, 0.45f);
        return normalize(o, 0.6f);
    }

    private float[] fail() {
        int n = (int) (0.9f * SR);
        float[] o = new float[n];
        float[] notes = {392f, 370f, 349.2f, 329.6f};
        for (int k = 0; k < notes.length; k++) addSquare(o, notes[k], k * 0.17f, k == 3 ? 0.4f : 0.2f, 4f, 0.5f);
        lowpass(o, 0.3f);
        return normalize(o, 0.6f);
    }

    private float[] wanted() {
        int n = (int) (0.4f * SR);
        float[] o = new float[n];
        addSquare(o, 988f, 0f, 0.12f, 6f, 0.5f);
        addSquare(o, 988f, 0.18f, 0.12f, 6f, 0.5f);
        lowpass(o, 0.4f);
        return normalize(o, 0.5f);
    }

    private float[] reload() {
        int n = (int) (0.36f * SR);
        float[] o = new float[n];
        clickAt(o, 0f, 2400f, 0.6f);
        clickAt(o, 0.05f, 1500f, 0.4f);
        clickAt(o, 0.26f, 1900f, 0.9f);
        return normalize(o, 0.6f);
    }

    private void clickAt(float[] o, float start, float f, float amp) {
        int s = (int) (start * SR);
        for (int i = s; i < Math.min(o.length, s + SR / 20); i++) {
            float t = (i - s) / (float) SR;
            o[i] += ((float) Math.sin(TAU * f * t) + (rnd.nextFloat() * 2 - 1) * 0.6f) * (float) Math.exp(-t * 140) * amp;
        }
    }

    private float[] rocket() {
        int n = (int) (0.9f * SR);
        float[] o = new float[n];
        float lp = 0;
        for (int i = 0; i < n; i++) {
            float t = i / (float) SR;
            float a = 0.05f + 0.3f * (float) Math.sin(Math.PI * t / 0.9f);
            lp += ((rnd.nextFloat() * 2 - 1) - lp) * a;
            float env = Math.min(1f, t / 0.03f) * (float) Math.exp(-t * 2.5f);
            o[i] = lp * env;
        }
        return normalize(o, 0.75f);
    }

    private float[] splash() {
        int n = (int) (0.6f * SR);
        float[] o = new float[n];
        float lp = 0;
        for (int i = 0; i < n; i++) {
            float t = i / (float) SR;
            lp += ((rnd.nextFloat() * 2 - 1) - lp) * (0.5f * (float) Math.exp(-t * 4) + 0.05f);
            o[i] = lp * (float) Math.exp(-t * 6) * (0.7f + 0.3f * (float) Math.sin(t * 160));
        }
        return normalize(o, 0.6f);
    }

    // ---------------------------------------------------------------- Musik

    /** Ruhige Chiptune-Schleife (16 s, 120 BPM, Am-F-C-G). */
    float[] music() {
        float bpm = 120f, beat = 60f / bpm;
        int bars = 8;
        int n = (int) (bars * 4 * beat * SR);
        float[] o = new float[n];
        int[][] chords = {{57, 60, 64}, {53, 57, 60}, {48, 52, 55}, {55, 59, 62}}; // Am F C G (MIDI)
        // Melodie (2. Hälfte), Achtel, -1 = Pause
        int[] melody = {
                76, -1, 72, 74, 76, -1, 79, 76,  72, -1, 69, 72, 74, -1, -1, -1,
                72, -1, 67, 69, 72, -1, 76, 74,  71, -1, 67, 69, 71, 74, -1, -1};
        float sixteenth = beat / 4f;
        for (int bar = 0; bar < bars; bar++) {
            int[] ch = chords[bar % 4];
            float barT = bar * 4 * beat;
            // Bass: Achtel, Grundton und Oktave
            for (int e = 0; e < 8; e++) {
                int note = ch[0] - 12 + ((e % 4 == 3) ? 12 : 0);
                addTriangle(o, midi(note), barT + e * beat / 2f, beat / 2f * 0.9f, 3f, 0.42f);
            }
            // Arpeggio: Sechzehntel, leise Rechteckwelle
            for (int s = 0; s < 16; s++) {
                int note = ch[s % 3] + 12 + ((s / 3) % 2 == 1 && s % 3 == 0 ? 12 : 0);
                addSquare(o, midi(note), barT + s * sixteenth, sixteenth * 0.8f, 18f, bar < 2 ? 0.07f : 0.1f);
            }
            // Schlagzeug
            for (int b = 0; b < 4; b++) {
                float bt = barT + b * beat;
                if (b % 2 == 0) kick(o, bt); else snare(o, bt);
                hat(o, bt + beat / 2f);
                if (bar >= 4) hat(o, bt);
            }
            if (bar >= 4) {
                for (int e = 0; e < 8; e++) {
                    int note = melody[(bar - 4) * 8 + e];
                    if (note < 0) continue;
                    addPulse(o, midi(note), barT + e * beat / 2f, beat / 2f * 0.95f, 2.2f, 0.16f);
                }
            }
        }
        lowpass(o, 0.6f);
        return normalize(o, 0.75f);
    }

    private static float midi(int note) { return 440f * (float) Math.pow(2, (note - 69) / 12.0); }

    private void kick(float[] o, float start) {
        int s = (int) (start * SR);
        double ph = 0;
        for (int i = s; i < Math.min(o.length, s + SR / 6); i++) {
            float t = (i - s) / (float) SR;
            ph += (45 + 90 * Math.exp(-t * 35)) / SR;
            o[i] += (float) Math.sin(ph * TAU) * (float) Math.exp(-t * 14) * 0.55f;
        }
    }

    private void snare(float[] o, float start) {
        int s = (int) (start * SR);
        float lp = 0;
        for (int i = s; i < Math.min(o.length, s + SR / 7); i++) {
            float t = (i - s) / (float) SR;
            float noise = rnd.nextFloat() * 2 - 1;
            lp += (noise - lp) * 0.55f;
            o[i] += (lp * 0.22f + (float) Math.sin(TAU * 190 * t) * 0.12f) * (float) Math.exp(-t * 22);
        }
    }

    private void hat(float[] o, float start) {
        int s = (int) (start * SR);
        float prev = 0;
        for (int i = s; i < Math.min(o.length, s + SR / 30); i++) {
            float t = (i - s) / (float) SR;
            float noise = rnd.nextFloat() * 2 - 1;
            float hp = noise - prev; prev = noise;
            o[i] += hp * 0.05f * (float) Math.exp(-t * 90);
        }
    }

    // ---------------------------------------------------------------- Bausteine

    private void addTone(float[] o, float f, float start, float dur, float decay, float amp) {
        int s = (int) (start * SR), e = Math.min(o.length, s + (int) (dur * SR));
        for (int i = s; i < e; i++) {
            float t = (i - s) / (float) SR;
            float env = Math.min(1f, t / 0.003f) * (float) Math.exp(-t * decay);
            o[i] += ((float) Math.sin(TAU * f * t) + 0.25f * (float) Math.sin(TAU * f * 2 * t)) * env * amp;
        }
    }

    private void addSquare(float[] o, float f, float start, float dur, float decay, float amp) {
        int s = (int) (start * SR), e = Math.min(o.length, s + (int) (dur * SR));
        float ph = 0;
        for (int i = s; i < e; i++) {
            float t = (i - s) / (float) SR;
            ph += f / SR; if (ph >= 1) ph -= 1;
            float env = Math.min(1f, t / 0.004f) * (float) Math.exp(-t * decay) * Math.min(1f, (e - i) / (SR * 0.005f));
            o[i] += (ph < 0.5f ? 1 : -1) * env * amp;
        }
    }

    private void addPulse(float[] o, float f, float start, float dur, float decay, float amp) {
        int s = (int) (start * SR), e = Math.min(o.length, s + (int) (dur * SR));
        float ph = 0;
        for (int i = s; i < e; i++) {
            float t = (i - s) / (float) SR;
            ph += f * (1f + 0.004f * (float) Math.sin(t * 30)) / SR; if (ph >= 1) ph -= 1;
            float env = Math.min(1f, t / 0.01f) * (float) Math.exp(-t * decay) * Math.min(1f, (e - i) / (SR * 0.01f));
            o[i] += (ph < 0.25f ? 1 : -0.33f) * env * amp;
        }
    }

    private void addTriangle(float[] o, float f, float start, float dur, float decay, float amp) {
        int s = (int) (start * SR), e = Math.min(o.length, s + (int) (dur * SR));
        float ph = 0;
        for (int i = s; i < e; i++) {
            float t = (i - s) / (float) SR;
            ph += f / SR; if (ph >= 1) ph -= 1;
            float tri = ph < 0.5f ? ph * 4 - 1 : 3 - ph * 4;
            float env = Math.min(1f, t / 0.005f) * (float) Math.exp(-t * decay) * Math.min(1f, (e - i) / (SR * 0.006f));
            o[i] += tri * env * amp;
        }
    }

    private static void lowpass(float[] o, float a) {
        float y = 0;
        for (int i = 0; i < o.length; i++) { y += (o[i] - y) * a; o[i] = y; }
    }

    /** Einfacher Hall (zwei Kammfilter). */
    private static void reverb(float[] o, float mix) {
        int d1 = (int) (0.037f * SR), d2 = (int) (0.053f * SR);
        float[] c = o.clone();
        for (int i = 0; i < c.length; i++) {
            float v = 0;
            if (i >= d1) v += c[i - d1] * 0.45f;
            if (i >= d2) v += c[i - d2] * 0.35f;
            c[i] += v;
        }
        for (int i = 0; i < o.length; i++) o[i] = o[i] * (1 - mix) + c[i] * mix;
    }

    private static float[] normalize(float[] o, float peak) {
        float m = 1e-6f;
        for (float v : o) m = Math.max(m, Math.abs(v));
        float k = peak / m;
        for (int i = 0; i < o.length; i++) o[i] *= k;
        return o;
    }

    /** float-Samples -> WAV-Datei (PCM 16 Bit mono). */
    static byte[] wav(float[] s) {
        int dataLen = s.length * 2;
        byte[] b = new byte[44 + dataLen];
        putStr(b, 0, "RIFF"); putInt(b, 4, 36 + dataLen); putStr(b, 8, "WAVE");
        putStr(b, 12, "fmt "); putInt(b, 16, 16); putShort(b, 20, 1); putShort(b, 22, 1);
        putInt(b, 24, SR); putInt(b, 28, SR * 2); putShort(b, 32, 2); putShort(b, 34, 16);
        putStr(b, 36, "data"); putInt(b, 40, dataLen);
        for (int i = 0; i < s.length; i++) {
            int v = Math.round(Math.max(-1f, Math.min(1f, s[i])) * 32767f);
            b[44 + i * 2] = (byte) v;
            b[45 + i * 2] = (byte) (v >> 8);
        }
        return b;
    }

    private static void putStr(byte[] b, int o, String s) { for (int i = 0; i < 4; i++) b[o + i] = (byte) s.charAt(i); }
    private static void putInt(byte[] b, int o, int v) { b[o] = (byte) v; b[o + 1] = (byte) (v >> 8); b[o + 2] = (byte) (v >> 16); b[o + 3] = (byte) (v >> 24); }
    private static void putShort(byte[] b, int o, int v) { b[o] = (byte) v; b[o + 1] = (byte) (v >> 8); }
}
