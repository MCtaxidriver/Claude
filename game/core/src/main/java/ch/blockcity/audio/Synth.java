package ch.blockcity.audio;

/**
 * Werkzeuge für die Klangsynthese: Rauschen, Sinus, Filter, Hall, Pegel und WAV. Reines Java ohne libGDX, damit alles
 * im Hintergrund und im Test läuft. Jeder Klang bekommt seinen eigenen Synth mit festem Startwert, darum klingt er auf
 * jedem Gerät gleich.
 */
final class Synth {
    /** Normale Abtastrate. Für dumpfe Schleifen reicht die halbe. */
    static final int SR = 22050, HALB = 11025;
    final int sr;
    private int saat;

    Synth(int sr, int saat) { this.sr = sr; this.saat = saat * 0x9E3779B9 | 1; }

    // ---------- Quellen ----------
    private static final int TN = 4096;
    private static final float[] TAFEL = new float[TN + 1];
    static { for (int i = 0; i <= TN; i++) TAFEL[i] = (float) Math.sin(i * 2 * Math.PI / TN); }

    /** Sinus aus der Tafel, die Phase zähle ich in Umdrehungen. Auf dem Handy viel schneller als Math.sin. */
    static float sin(double phase) {
        float p = (float) (phase - Math.floor(phase)) * TN;
        int i = (int) p;
        if (i >= TN) i = TN - 1;
        return TAFEL[i] + (TAFEL[i + 1] - TAFEL[i]) * (p - i);
    }
    static float exp(float x) { return (float) Math.exp(x); }

    /** Zufall 0..1. */
    float z() { return (r() >>> 8) / 16777216f; }
    /** Zufall von a bis b. */
    float z(float a, float b) { return a + (b - a) * z(); }
    /** Weisses Rauschen -1..1. */
    float w() { return r() * 4.6566e-10f; }
    private int r() { saat ^= saat << 13; saat ^= saat >>> 17; saat ^= saat << 5; return saat; }

    float[] neu(float sekunden) { return new float[(int) (sekunden * sr)]; }

    // ---------- Filter ----------
    /** Zweipoliges Filter, stabil auch bei wandernder Frequenz. Nach nimm() liegen Tief-, Band- und Hochpass bereit. */
    final class Filter {
        float g, k, a1, a2, a3, s1, s2, tief, band, hoch;
        Filter(float hz, float q) { stell(hz, q); }
        void stell(float hz, float q) {
            g = (float) Math.tan(Math.PI * Math.min(hz, sr * 0.47f) / sr); k = 1 / q;
            a1 = 1 / (1 + g * (g + k)); a2 = g * a1; a3 = g * a2;
        }
        void nimm(float x) {
            float v3 = x - s2;
            band = a1 * s1 + a2 * v3; tief = s2 + a2 * s1 + a3 * v3; hoch = x - k * band - tief;
            s1 = 2 * band - s1; s2 = 2 * tief - s2;
        }
        float tief(float x) { nimm(x); return tief; }
        float hoch(float x) { nimm(x); return hoch; }
        /** Bandpass mit Spitze 1. */
        float band(float x) { nimm(x); return band * k; }
    }

    void tiefpass(float[] o, float hz) { Filter f = new Filter(hz, 0.7f); for (int i = 0; i < o.length; i++) o[i] = f.tief(o[i]); }
    void hochpass(float[] o, float hz) { Filter f = new Filter(hz, 0.7f); for (int i = 0; i < o.length; i++) o[i] = f.hoch(o[i]); }
    /** Filtert eine Schleife im Kreis: Beim zweiten Durchgang passt der Filterzustand am Ende zum Anfang. */
    void kreis(float[] o, Filter f, char art) {
        for (int d = 0; d < 2; d++) for (int i = 0; i < o.length; i++) {
            f.nimm(o[i]);
            if (d == 1) o[i] = art == 't' ? f.tief : art == 'h' ? f.hoch : f.band * f.k;
        }
    }

    // ---------- Bausteine für einzelne Ereignisse ----------
    /** Rauschstoss ab Sekunde t0, Filterfrequenz läuft von f0 nach f1, danach klingt er mit ab pro Sekunde ab. */
    void stoss(float[] o, float t0, float dauer, float f0, float f1, float q, float ab, float laut, char art) {
        Filter f = new Filter(f0, q);
        int a = (int) (t0 * sr), n = Math.min(o.length - a, (int) (dauer * sr));
        for (int i = 0; i < n; i++) {
            float t = i / (float) sr;
            if ((i & 31) == 0) f.stell(f1 + (f0 - f1) * exp(-t * 6 / dauer), q);
            f.nimm(w());
            float x = art == 't' ? f.tief : art == 'h' ? f.hoch : f.band * f.k;
            o[a + i] += x * laut * Math.min(1, t * 1500) * exp(-t * ab) * aus(i, n);
        }
    }
    /** Ton ab t0, gleitet von f0 nach f1 (Zeitkonstante gleit pro Sekunde). */
    void ton(float[] o, float t0, float dauer, float f0, float f1, float gleit, float ab, float laut) {
        int a = (int) (t0 * sr), n = Math.min(o.length - a, (int) (dauer * sr));
        double p = 0;
        for (int i = 0; i < n; i++) {
            float t = i / (float) sr;
            p += (f1 + (f0 - f1) * exp(-t * gleit)) / sr;
            o[a + i] += sin(p) * laut * Math.min(1, t * 700) * exp(-t * ab) * aus(i, n);
        }
    }
    /** Metallischer Körper: schiefe Teiltöne, hohe klingen schneller aus. */
    void metall(float[] o, float t0, float grund, float ab, float laut) {
        float[] v = {1, 1.51f, 2.27f, 3.13f, 4.09f};
        for (int i = 0; i < v.length; i++) {
            float f = grund * v[i] * z(0.97f, 1.03f);
            if (f < sr * 0.45f) ton(o, t0, Math.min(6 / ab, o.length / (float) sr - t0), f, f, 1, ab * (1 + 0.35f * i), laut / (1 + 0.6f * i));
        }
    }
    /** Kurzes mechanisches Klicken wie von einem Verschluss oder Schalter. */
    void klick(float[] o, float t0, float hz, float laut) {
        stoss(o, t0, 0.012f, hz * 1.6f, hz, 1.2f, 380, laut, 'b');
        metall(o, t0, hz, 110, laut * 0.5f);
        stoss(o, t0, 0.03f, 500, 260, 0.8f, 150, laut * 0.8f, 'b');
    }
    /** Dumpfer Schlag. */
    void bumm(float[] o, float t0, float f0, float f1, float ab, float laut) { ton(o, t0, Math.min(5 / ab, o.length / (float) sr - t0), f0, f1, 28, ab, laut); }

    private static float aus(int i, int n) { int l = Math.min(256, n / 4 + 1), r = n - i; if (r >= l) return 1; float x = r / (float) l; return x * x * (3 - 2 * x); }

    // ---------- Schleifen ----------
    interface Welle { float an(int i, float t); }
    /** Schleife aus fortlaufendem Material: Den Überhang blende ich mit gleicher Leistung in den Anfang ein. */
    float[] schleife(float sekunden, float blende, Welle q) {
        int n = (int) (sekunden * sr), x = (int) (blende * sr);
        float[] o = new float[n], rest = new float[x];
        for (int i = 0; i < n + x; i++) { float v = q.an(i, i / (float) sr); if (i < n) o[i] = v; else rest[i - n] = v; }
        for (int i = 0; i < x; i++) { float a = (i + 0.5f) / x * 0.25f; o[i] = o[i] * sin(a) + rest[i] * sin(a + 0.25f); }
        return o;
    }
    /** Schwankung 0..1, die in n Samples genau aufgeht. */
    static float wiege(int i, int n, int mal, float phase) { return 0.5f + 0.5f * sin(i * (double) mal / n + phase); }

    // ---------- Nachbearbeitung ----------
    /** Raum: vier Kämme und ein Allpass. gross 0..1, nach in Sekunden bis -60 dB. */
    void hall(float[] o, float gross, float nach, float anteil, float dumpf) {
        int[] l = {(int) (sr * (0.021f + 0.03f * gross)), (int) (sr * (0.0253f + 0.034f * gross)), (int) (sr * (0.0291f + 0.041f * gross)), (int) (sr * (0.0337f + 0.047f * gross))};
        float[] nass = new float[o.length];
        for (int k = 0; k < 4; k++) {
            float[] b = new float[l[k]];
            float rueck = (float) Math.pow(0.001, l[k] / (double) sr / nach), lp = 0;
            for (int i = 0, p = 0; i < o.length; i++) {
                float y = b[p];
                lp += (y - lp) * dumpf;
                b[p] = o[i] + lp * rueck;
                nass[i] += y * 0.3f;
                if (++p == b.length) p = 0;
            }
        }
        float[] b = new float[(int) (sr * 0.0053f)];
        for (int i = 0, p = 0; i < o.length; i++) {
            float y = b[p], x = nass[i] + y * -0.6f;
            b[p] = nass[i] = x;
            nass[i] = y + x * 0.6f;
            if (++p == b.length) p = 0;
        }
        for (int i = 0; i < o.length; i++) o[i] = o[i] * (1 - anteil) + nass[i] * anteil * 1.6f;
    }
    /** Weiche Sättigung, macht dicht und druckvoll. */
    static float[] satt(float[] o, float druck) {
        float m = spitze(o);
        for (int i = 0; i < o.length; i++) { float x = o[i] / m * druck; o[i] = x / (1 + Math.abs(x)) * (1 + druck) / druck; }
        return o;
    }
    static float spitze(float[] o) { float m = 1e-6f; for (float v : o) m = Math.max(m, Math.abs(v)); return m; }
    static float effektiv(float[] o) { double s = 0; for (float v : o) s += v * v; return (float) Math.sqrt(s / o.length); }
    static void ohneGleich(float[] o) { double s = 0; for (float v : o) s += v; float m = (float) (s / o.length); for (int i = 0; i < o.length; i++) o[i] -= m; }
    static void mal(float[] o, float k) { for (int i = 0; i < o.length; i++) o[i] *= k; }

    /** Einzelklang abschliessen: Gleichanteil weg, Enden weich, Spitze auf den gewünschten Pegel. */
    float[] fertig(float[] o, float pegel) {
        hochpass(o, 28);
        int ein = Math.min(o.length, sr / 2000), aus = Math.min(o.length / 3, sr / 50);
        for (int i = 0; i < ein; i++) o[i] *= i / (float) ein;
        for (int i = 0; i < aus; i++) o[o.length - 1 - i] *= i / (float) aus;
        ohneGleich(o); // über die ganze Länge verteilt, die Enden bleiben unhörbar klein
        mal(o, pegel / spitze(o));
        return o;
    }
    /** Schleife abschliessen: Pegel nach Effektivwert, damit alle Schleifen ähnlich laut sind. Spitzen bleiben unter 0.95. */
    float[] rund(float[] o, float effektiv) {
        ohneGleich(o);
        float k = effektiv / effektiv(o), s = spitze(o);
        if (s * k > 0.95f) { // Spitzen weich kappen statt alles leiser zu machen
            mal(o, k);
            for (int i = 0; i < o.length; i++) { float a = Math.abs(o[i]); if (a > 0.6f) o[i] = Math.signum(o[i]) * (0.6f + 0.35f * (float) Math.tanh((a - 0.6f) / 0.35f)); }
            ohneGleich(o);
        } else mal(o, k);
        return o;
    }

    // ---------- WAV ----------
    static byte[] wav(float[] s, int sr) {
        int daten = s.length * 2;
        byte[] b = new byte[44 + daten];
        text(b, 0, "RIFF"); lang(b, 4, 36 + daten); text(b, 8, "WAVE");
        text(b, 12, "fmt "); lang(b, 16, 16); kurz(b, 20, 1); kurz(b, 22, 1);
        lang(b, 24, sr); lang(b, 28, sr * 2); kurz(b, 32, 2); kurz(b, 34, 16);
        text(b, 36, "data"); lang(b, 40, daten);
        for (int i = 0; i < s.length; i++) kurz(b, 44 + i * 2, Math.round(Math.max(-1f, Math.min(1f, s[i])) * 32767f));
        return b;
    }
    private static void text(byte[] b, int o, String s) { for (int i = 0; i < 4; i++) b[o + i] = (byte) s.charAt(i); }
    private static void lang(byte[] b, int o, int v) { kurz(b, o, v); kurz(b, o + 2, v >> 16); }
    private static void kurz(byte[] b, int o, int v) { b[o] = (byte) v; b[o + 1] = (byte) (v >> 8); }
}
