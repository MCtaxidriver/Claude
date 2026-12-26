package ch.blockcity.audio;

/** Selbst komponierte Musik: das Stück zu Fuss und sechs Radiosender. Töne am Ende klingen am Anfang weiter, so läuft alles endlos. */
final class Musik {
    static final String[] NAMEN = {"musik", "radio_volk", "radio_pop", "radio_rock", "radio_nacht", "radio_funk", "radio_neon"};
    /** Anzeigenamen der Sender, Reihenfolge wie NAMEN ab 1. */
    static final String[] SENDER = {"Radio Alpstein", "Limmat Welle", "Piz Rock", "Nachtbus FM", "Disco Seeland", "Neon 88"};

    private final Synth s;
    private float[] o;
    private float schlag; // Sekunden pro Viertel

    private Musik(Synth s) { this.s = s; }

    static float[] stueck(Synth s, String name) {
        Musik m = new Musik(s);
        switch (name) {
            case "radio_volk" -> m.volk();
            case "radio_pop" -> m.pop();
            case "radio_rock" -> m.rock();
            case "radio_nacht" -> m.nacht();
            case "radio_funk" -> m.funk();
            case "radio_neon" -> m.neon();
            default -> m.stadt();
        }
        s.kreis(m.o, s.new Filter(32, 0.7f), 'h');
        s.rund(m.o, name.equals("musik") ? 0.13f : 0.16f);
        return m.o;
    }
    private void laenge(float bpm, int schlaege) { schlag = 60 / bpm; o = new float[Math.round(schlag * schlaege * s.sr)]; }
    private static float hz(int midi) { return 440 * (float) Math.pow(2, (midi - 69) / 12.0); }

    /**
     * Ein Ton. ober bestimmt die Obertöne (1 weich, 9 scharf), ab das Ausklingen, ein das Einschwingen in Sekunden,
     * schweb verstimmt eine zweite Stimme.
     */
    private void note(float[] z, float beat, float dauer, int midi, float laut, int ober, float ab, float ein, float schweb) {
        int a = Math.round(beat * schlag * s.sr), n = (int) (dauer * schlag * s.sr), aus = (int) Math.min(n * 0.4f, 0.04f * s.sr);
        float f = hz(midi);
        while (ober > 1 && ober * f > s.sr * 0.42f) ober--;
        double p = 0, q = 0.3;
        for (int i = 0; i < n; i++) {
            float t = i / (float) s.sr;
            p += f / s.sr; q += f * (1 + schweb) / s.sr;
            float x = 0;
            for (int h = 1; h <= ober; h++) { x += Synth.sin(p * h) / h; if (schweb != 0) x += Synth.sin(q * h) / h; }
            z[(a + i) % z.length] += x * laut * Math.min(1, t / ein) * Synth.exp(-t * ab) * Math.min(1, (n - i) / (float) aus);
        }
    }
    private void trommel(float beat, float f0, float f1, float ab, float laut) {
        int a = Math.round(beat * schlag * s.sr); double p = 0;
        for (int i = 0; i < 5 / ab * s.sr; i++) { float t = i / (float) s.sr; p += (f1 + (f0 - f1) * Synth.exp(-t * 32)) / s.sr; o[(a + i) % o.length] += Synth.sin(p) * laut * Synth.exp(-t * ab) * Math.min(1, t * 900); }
    }
    private void rausch(float beat, float f, float q, float ab, float laut, char art) {
        int a = Math.round(beat * schlag * s.sr); Synth.Filter g = s.new Filter(f, q);
        for (int i = 0; i < 5 / ab * s.sr; i++) { float t = i / (float) s.sr; g.nimm(s.w()); o[(a + i) % o.length] += (art == 'h' ? g.hoch : g.band * g.k) * laut * Synth.exp(-t * ab) * Math.min(1, t * 900); }
    }
    private void kick(float b, float l) { trommel(b, 150, 46, 13, 0.75f * l); }
    private void snare(float b, float l) { rausch(b, 1900, 0.6f, 21, 0.55f * l, 'b'); trommel(b, 260, 185, 26, 0.3f * l); }
    private void hat(float b, float l) { rausch(b, 7000, 0.7f, 75, 0.13f * l, 'h'); }

    /** Ländler im Dreivierteltakt: Bass, Handorgel und Klarinette. */
    private void volk() {
        laenge(168, 96);
        int[] akk = {0, 0, 7, 7, 7, 7, 0, 0, 0, 0, 5, 5, 0, 7, 0, 0, 7, 7, 0, 0, 7, 7, 0, 0, 5, 5, 0, 0, 7, 7, 0, 0};
        int[][] mel = {{12, 16, 19}, {16, 12, 16}, {14, 17, 14}, {11, 14, 17}, {19, 17, 14}, {17, 14, 11}, {12, 14, 16}, {12, -1, 7},
                {12, 16, 19}, {24, 19, 16}, {21, 17, 21}, {24, 21, 17}, {19, 16, 12}, {14, 11, 14}, {12, 16, 14}, {12, -1, -1},
                {19, 19, 17}, {14, 11, 14}, {16, 16, 19}, {24, 19, 16}, {23, 21, 19}, {17, 14, 11}, {12, 16, 19}, {16, -1, 16},
                {17, 21, 24}, {21, 17, 12}, {16, 19, 24}, {19, 16, 12}, {14, 17, 19}, {23, 19, 17}, {16, 14, 12}, {12, -1, -1}};
        for (int t = 0; t < 32; t++) {
            int g = 48 + akk[t]; boolean dur7 = akk[t] == 7;
            note(o, t * 3, 0.9f, g - 12 + (t % 2 == 1 ? 7 : 0), 0.42f, 3, 2.5f, 0.012f, 0);
            for (int b = 1; b < 3; b++) for (int k : dur7 ? new int[]{4, 7, 10} : new int[]{4, 7, 12}) note(o, t * 3 + b, 0.5f, g + k, 0.075f, 7, 1, 0.02f, 0.006f);
            for (int b = 0; b < 3; b++) {
                int m = mel[t][b]; if (m < 0) continue;
                boolean lauf = (t * 3 + b) % 5 == 2; // ab und zu zwei Achtel mit Nebennote
                note(o, t * 3 + b, lauf ? 0.48f : 0.92f, 60 + m, 0.13f, 6, 0.8f, 0.02f, 0.004f);
                if (lauf) note(o, t * 3 + b + 0.5f, 0.45f, 60 + m + (m % 12 == 4 || m % 12 == 11 ? 1 : 2), 0.12f, 6, 0.8f, 0.02f, 0.004f);
                if (t >= 16) note(o, t * 3 + b, 0.9f, 60 + m - (m % 12 == 0 || m % 12 == 5 || m % 12 == 7 ? 5 : 4) + 0, 0.05f, 4, 0.8f, 0.02f, 0.004f);
            }
            hat(t * 3 + 1, 0.7f); hat(t * 3 + 2, 0.7f);
        }
    }

    /** Sommerlicher Elektropop in a-Moll. */
    private void pop() {
        laenge(112, 64);
        int[][] akk = {{57, 60, 64, 67}, {53, 57, 60, 64}, {48, 55, 60, 64}, {55, 59, 62, 69}};
        int[] mel = {76, -1, 74, 76, -1, 72, -1, 74, 76, -1, 79, -1, 76, 74, 72, -1, 67, -1, 72, 74, -1, 76, -1, 74, 71, -1, 74, -1, 67, 69, 71, -1};
        for (int t = 0; t < 16; t++) {
            int[] a = akk[t % 4]; float b = t * 4;
            for (int k : a) note(o, b, 4.1f, k, 0.045f, 5, 0.12f, 0.12f, 0.007f);
            for (int e = 0; e < 8; e++) if (e != 0 && e != 4 || t < 4) note(o, b + e * 0.5f, 0.42f, a[0] - 24 + (e % 4 == 3 ? 12 : 0), 0.24f, 4, 3, 0.006f, 0);
            for (int e = 0; e < 16; e++) note(o, b + e * 0.25f, 0.2f, a[e * 3 % 4] + 12 + (e % 8 > 4 ? 12 : 0), 0.035f, 4, 9, 0.004f, 0.003f);
            for (int k = 0; k < 4; k++) { if (t >= 2) kick(b + k, 1); if (k % 2 == 1) snare(b + k, t < 2 ? 0.4f : 0.9f); hat(b + k + 0.5f, 1.4f); hat(b + k, 0.6f); hat(b + k + 0.75f, 0.5f); }
            if (t >= 4) for (int e = 0; e < 8; e++) { int m = mel[(t % 4) * 8 + e]; if (m > 0) { note(o, b + e * 0.5f, 0.62f, m + (t >= 12 && e > 3 ? 12 : 0), 0.085f, 5, 1.6f, 0.015f, 0.005f); note(o, b + e * 0.5f + 0.75f, 0.4f, m, 0.025f, 3, 3, 0.015f, 0); } }
        }
    }

    /** Gitarrenrock in e-Moll: Quinten durch einen Verzerrer. */
    private void rock() {
        laenge(138, 64);
        int[] akk = {40, 40, 43, 45, 40, 40, 48, 47, 45, 45, 40, 40, 48, 50, 40, 40};
        int[] solo = {76, 79, 81, 79, 76, 74, 71, 74, 76, -1, 83, 81, 79, 76, 74, -1, 72, 76, 79, 84, 83, 79, 76, 74, 71, 74, 78, 81, 76, -1, 71, -1};
        float[] git = new float[o.length], sol = new float[o.length];
        boolean[] an = {true, true, false, true, true, false, true, true};
        for (int t = 0; t < 16; t++) {
            float b = t * 4; int g = akk[t];
            for (int e = 0; e < 8; e++) if (an[e]) for (int k : new int[]{0, 7, 12}) note(git, b + e * 0.5f, e == 1 || e == 4 ? 0.95f : 0.42f, g + k, 0.3f, 7, e == 1 || e == 4 ? 0.6f : 7, 0.004f, 0.003f);
            for (int e = 0; e < 8; e++) note(o, b + e * 0.5f, 0.46f, g - 12, 0.2f, 4, 1.5f, 0.006f, 0);
            kick(b, 1.1f); kick(b + 1.5f, 0.8f); kick(b + 2.5f, 1); snare(b + 1, 1.1f); snare(b + 3, 1.1f);
            for (int e = 0; e < 8; e++) hat(b + e * 0.5f, e % 2 == 0 ? 1.6f : 1);
            if (t % 8 == 0) rausch(b, 5200, 0.6f, 2.6f, 0.3f, 'h');
            if (t % 8 == 7) for (int e = 0; e < 4; e++) trommel(b + 3 + e * 0.25f, 230 - 35 * e, 130 - 18 * e, 12, 0.5f);
            if (t >= 8) for (int e = 0; e < 8; e++) { int m = solo[(t % 4) * 8 + e]; if (m > 0) note(sol, b + e * 0.5f, 0.55f, m - (t < 12 ? 12 : 0), 0.4f, 6, 0.9f, 0.01f, 0.004f); }
        }
        for (int i = 0; i < git.length; i++) { git[i] = (float) Math.tanh(git[i] * 2.4f); sol[i] = (float) Math.tanh(sol[i] * 2.6f); }
        s.kreis(git, s.new Filter(2900, 0.8f), 't'); s.kreis(git, s.new Filter(120, 0.7f), 'h'); s.kreis(sol, s.new Filter(3300, 0.9f), 't');
        for (int i = 0; i < o.length; i++) o[i] += git[i] * 0.33f + sol[i] * 0.17f;
    }

    /** Gemütlicher Beat für die Nacht: weiches E-Piano, geschleppte Trommeln, Plattenknistern. */
    private void nacht() {
        laenge(82, 64);
        int[][] akk = {{50, 65, 69, 72, 76}, {43, 65, 69, 71, 76}, {48, 64, 67, 71, 74}, {45, 64, 67, 72, 74}};
        int[] mel = {81, -1, -1, 79, 76, -1, 74, -1, 76, -1, 74, 71, -1, -1, 69, -1, 74, -1, 76, -1, 79, -1, 83, -1, 81, 79, -1, 76, -1, 72, -1, -1};
        for (int t = 0; t < 16; t++) {
            int[] a = akk[t % 4]; float b = t * 4;
            for (int i = 1; i < 5; i++) { note(o, b + 0.02f * i, 2.3f, a[i], 0.085f, 3, 1.1f, 0.008f, 0.003f); note(o, b + 2.62f + 0.02f * i, 1.2f, a[i], 0.06f, 3, 1.6f, 0.008f, 0.003f); }
            note(o, b, 1.4f, a[0] - 12, 0.34f, 2, 1.1f, 0.012f, 0); note(o, b + 1.65f, 0.5f, a[0], 0.22f, 2, 2, 0.012f, 0); note(o, b + 2.65f, 1.1f, a[0] - 12, 0.3f, 2, 1.2f, 0.012f, 0);
            kick(b, 0.85f); kick(b + 1.66f, 0.55f); kick(b + 2.66f, 0.8f); snare(b + 1.03f, 0.55f); snare(b + 3.03f, 0.6f);
            for (int e = 0; e < 4; e++) { hat(b + e, 0.8f); hat(b + e + 0.66f, 0.5f); }
            if (t >= 4 && t % 8 < 6) for (int e = 0; e < 8; e++) { int m = mel[(t % 4) * 8 + e]; if (m > 0) note(o, b + e * 0.5f + (e & 1) * 0.16f, 0.8f, m, 0.075f, 2, 1.8f, 0.02f, 0.002f); }
        }
        s.kreis(o, s.new Filter(3400, 0.7f), 't');
        for (int i = 0; i < 260; i++) { int a = (int) (s.z() * o.length); float l = 0.05f * s.z() * s.z(); for (int j = 0; j < 40; j++) o[(a + j) % o.length] += s.w() * l * Synth.exp(-j * 0.12f); }
    }

    /** Disco: Oktavbass, offene Becken auf den Zwischenzählzeiten, kurze Bläser. */
    private void funk() {
        laenge(118, 64);
        int[] grund = {45, 45, 50, 52, 41, 43, 45, 45}; int[][] art = {{0, 3, 7, 10}, {0, 3, 7, 10}, {0, 4, 7, 10}, {0, 4, 7, 10}, {0, 4, 7, 11}, {0, 4, 7, 9}, {0, 3, 7, 10}, {0, 3, 7, 10}};
        int[] mel = {81, -1, 81, 84, -1, 81, 79, -1, 76, -1, 79, -1, 81, -1, -1, -1, 78, -1, 81, 84, -1, 86, 84, -1, 83, -1, 80, 83, 88, -1, -1, -1};
        for (int t = 0; t < 16; t++) {
            int g = grund[t % 8]; int[] a = art[t % 8]; float b = t * 4;
            for (int e = 0; e < 8; e++) note(o, b + e * 0.5f, e % 2 == 0 ? 0.36f : 0.28f, g - 12 + (e % 2) * 12 + (e == 7 ? -2 : 0), 0.33f, 5, 5, 0.004f, 0);
            for (int e = 0; e < 16; e++) if (e % 4 != 0 && (e * 7 + t) % 5 < 3) for (int k : a) note(o, b + e * 0.25f, 0.13f, g + 24 + k, 0.028f, 6, 22, 0.002f, 0);
            for (int e : t % 4 == 3 ? new int[]{0, 3, 6} : new int[]{3, 6}) for (int k : a) note(o, b + e * 0.5f, e == 6 ? 0.6f : 0.25f, g + 12 + k, 0.06f, 7, 3, 0.02f, 0.005f);
            for (int k = 0; k < 4; k++) { kick(b + k, 0.95f); if (k % 2 == 1) snare(b + k, 0.75f); hat(b + k, 0.6f); rausch(b + k + 0.5f, 6800, 0.7f, 17, 0.13f, 'h'); }
            if (t >= 8) for (int e = 0; e < 8; e++) { int m = mel[(t % 4) * 8 + e]; if (m > 0) note(o, b + e * 0.5f, 0.55f, m, 0.07f, 5, 1.6f, 0.03f, 0.006f); }
        }
    }

    /** Schneller Synthesizer für die Autobahn: pulsender Bass, breite Flächen, grosse Snare. */
    private void neon() {
        laenge(124, 64);
        int[][] akk = {{52, 55, 59, 64}, {48, 52, 55, 60}, {50, 54, 57, 62}, {47, 50, 54, 59}};
        int[] mel = {83, -1, -1, 81, 79, -1, 78, 79, 76, -1, -1, -1, 79, -1, 76, -1, 78, -1, -1, 79, 81, -1, 78, 74, 71, -1, 74, -1, 78, -1, 76, -1};
        for (int t = 0; t < 16; t++) {
            int[] a = akk[t / 2 % 4]; float b = t * 4;
            for (int e = 0; e < 8; e++) note(o, b + e * 0.5f + (e % 2 == 0 ? 0.02f : 0), 0.4f, a[0] - 12, 0.27f, 8, 6, 0.004f, 0.004f);
            for (int k : a) note(o, b, 4.1f, k + 12, 0.028f, 7, 0.05f, 0.2f, 0.009f);
            for (int e = 0; e < 16; e++) note(o, b + e * 0.25f, 0.22f, a[(e * 5 + t) % 4] + 24, 0.034f, 6, 8, 0.004f, 0.004f);
            for (int k = 0; k < 4; k++) { kick(b + k, 1); hat(b + k + 0.5f, 1.2f); }
            for (int k = 1; k < 4; k += 2) { snare(b + k, 0.8f); rausch(b + k, 1700, 0.6f, 9, 0.22f, 'b'); }
            if (t % 8 == 7) for (int e = 0; e < 6; e++) trommel(b + 2.5f + e * 0.25f, 260 - 22 * e, 120 - 10 * e, 11, 0.45f);
            if (t >= 4) for (int e = 0; e < 8; e++) { int m = mel[(t % 4) * 8 + e]; if (m > 0) { note(o, b + e * 0.5f, 0.75f, m, 0.075f, 7, 1.1f, 0.02f, 0.007f); note(o, b + e * 0.5f + 0.75f, 0.5f, m, 0.028f, 5, 1.6f, 0.02f, 0.007f); } }
        }
    }

    /** Ruhiges Stück zu Fuss, wie bisher in a-Moll, jetzt mit weicheren Stimmen. */
    private void stadt() {
        laenge(104, 64);
        int[][] akk = {{57, 60, 64}, {53, 57, 60}, {48, 52, 55}, {55, 59, 62}};
        int[] mel = {76, -1, 72, 74, 76, -1, 79, 76, 72, -1, 69, 72, 74, -1, -1, -1, 72, -1, 67, 69, 72, -1, 76, 74, 71, -1, 67, 69, 71, 74, -1, -1};
        for (int t = 0; t < 16; t++) {
            int[] a = akk[t % 4]; float b = t * 4;
            for (int k : a) note(o, b, 4.2f, k, 0.05f, 3, 0.15f, 0.25f, 0.005f);
            for (int e = 0; e < 4; e++) note(o, b + e + (e == 3 ? 0.5f : 0), 0.8f, a[0] - 12 + (e == 3 ? 12 : 0), 0.26f, 2, 2.2f, 0.01f, 0);
            for (int e = 0; e < 8; e++) note(o, b + e * 0.5f, 0.45f, a[e % 3] + 12, 0.055f, 2, 5, 0.005f, 0);
            if (t >= 2) { kick(b, 0.6f); kick(b + 2, 0.6f); rausch(b + 1, 2300, 0.7f, 30, 0.12f, 'b'); rausch(b + 3, 2300, 0.7f, 30, 0.12f, 'b'); for (int e = 0; e < 8; e++) hat(b + e * 0.5f, 0.5f); }
            if (t >= 4 && t % 8 >= 4) for (int e = 0; e < 8; e++) { int m = mel[(t % 4) * 8 + e]; if (m > 0) note(o, b + e * 0.5f, 0.7f, m, 0.09f, 3, 1.8f, 0.02f, 0.004f); }
        }
    }
}
