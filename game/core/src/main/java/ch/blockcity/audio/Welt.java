package ch.blockcity.audio;

/** Umgebung, Innenräume und Oberfläche. */
final class Welt {
    private Welt() {}

    // ---------- Umgebung (Schleifen) ----------
    static float[] gegend(Synth s, String art) {
        switch (art) {
            case "stadt" -> { // fernes Rauschen vieler Strassen, einzelne Autos schwellen an
                Synth.Filter a = s.new Filter(170, 0.6f), b = s.new Filter(520, 0.8f); int n = 6 * s.sr;
                return s.rund(s.schleife(6, 1, (i, t) -> { float w = s.w(); return a.tief(w) * 1.8f + b.band(w) * (0.25f + 0.55f * hoch4(Synth.wiege(i, n, 1, 0.2f)) + 0.45f * hoch4(Synth.wiege(i, n, 2, 0.7f))); }), 0.12f);
            }
            case "gugge" -> { // Pauke, Trommel und schräges Blech, sechzehn Schläge
                float schlag = .46f; int n = (int) (schlag * 32 * s.sr); float[] o = new float[n]; int[] mel = {0, 4, 7, 4, 9, 9, 7, -99, 5, 9, 12, 9, 7, 4, 2, -99, 0, 4, 7, 4, 9, 12, 14, 12, 11, 7, 9, 11, 12, -99, 12, -99}, bass = {0, 7, 0, 7, 5, 0, 7, 7};
                double[] p = new double[7]; for (int i = 0; i < n; i++) { float t = i / (float) s.sr, b = t / schlag; int k = (int) b % 32; float f = b - (int) b, e = Math.min(1, f * 14) * Math.min(1, (1 - f) * 5), y = 0; if (mel[k] > -50) for (int j = 0; j < 4; j++) { double hz = 349.2 * Math.pow(2, (mel[k] + (j == 2 ? -5 : j == 3 ? -12 : 0)) / 12.0) * (1 + (j - 1.4) * .0065 + .004 * Math.sin(t * 33 + j)); p[j] += hz / s.sr; double q = p[j] - Math.floor(p[j]); y += (float) (Math.tanh((2 * q - 1) * 1.6) * .17 * e); }
                    double bz = 87.3 * Math.pow(2, bass[k / 4 % 8] / 12.0) * (k % 2 == 0 ? 1 : 1.498); p[5] += bz / s.sr; y += .32f * e * (Synth.sin(p[5]) + .4f * Synth.sin(p[5] * 2) + .25f * Synth.sin(p[5] * 3)); p[6] += (48 + 60 * Math.exp(-f * 16)) / s.sr; if (k % 2 == 0) y += .8f * (float) Math.exp(-f * 7) * Synth.sin(p[6]); float g = k % 2 == 1 ? f : k % 4 == 2 && f > .5f ? f - .5f : 9; if (g < 1) y += .34f * s.w() * (float) Math.exp(-g * 16); o[i] = y; }
                return s.fertig(o, .8f);
            }
            case "wald" -> { // Wind in den Blättern
                Synth.Filter a = s.new Filter(1500, 0.6f), b = s.new Filter(3900, 0.6f); int n = 6 * s.sr;
                return s.rund(s.schleife(6, 1, (i, t) -> { float w = s.w(), h = 0.35f + 0.65f * Synth.wiege(i, n, 1, 0) * (0.6f + 0.4f * Synth.wiege(i, n, 3, 0.4f)); return a.band(w) * h * 0.7f + b.band(w) * h * h; }), 0.075f);
            }
            case "meer" -> { // zwei Wellen laufen an, brechen und ziehen sich zurück
                Synth.Filter a = s.new Filter(330, 0.6f), b = s.new Filter(1500, 0.5f); int n = 8 * s.sr;
                return s.rund(s.schleife(8, 1, (i, t) -> { float w = s.w(), x = (i * 2f / n + 0.35f) % 1, h = x < 0.35f ? x / 0.35f : Synth.exp(-(x - 0.35f) * 4.5f); h = h * h * (3 - 2 * h); return a.tief(w) * (0.7f + 0.9f * h) + b.band(w) * h * 1.4f; }), 0.13f);
            }
            case "wind" -> {
                Synth.Filter a = s.new Filter(400, 3); int n = 7 * s.sr;
                Synth.Filter b = s.new Filter(150, 0.6f);
                return s.rund(s.schleife(7, 1, (i, t) -> { float h = Synth.wiege(i, n, 1, 0) * 0.6f + 0.4f * Synth.wiege(i, n, 3, 0.3f); if ((i & 31) == 0) a.stell(260 + 520 * h, 2.6f); float w = s.w(); return a.band(w) * (0.3f + h) * 1.6f + b.tief(w); }), 0.13f);
            }
            case "grillen" -> { // drei Grillen in verschiedenen Tonhöhen
                int n = 4 * s.sr; float[] o = new float[n];
                float[][] g = {{4150, 24, 0, 1}, {4620, 16, 0.4f, 0.6f}, {3780, 20, 0.7f, 0.45f}};
                for (float[] q : g) for (int i = 0; i < n; i++) { float z = (i * q[1] / n + q[2]) % 1; if (z > 0.55f) continue; float puls = Synth.sin(z / 0.55f * 3.5f); o[i] += Synth.sin(i * (double) (q[0] * 4) / n) * puls * puls * Synth.sin(z / 1.1f) * q[3]; }
                for (int i = 0; i < n; i++) o[i] += s.w() * 0.008f;
                return s.rund(o, 0.05f);
            }
            case "feld" -> { // Sommerwiese: leichter Wind und Insekten
                Synth.Filter a = s.new Filter(700, 0.6f); int n = 5 * s.sr;
                float[] o = s.schleife(5, 0.8f, (i, t) -> a.band(s.w()) * (0.4f + 0.6f * Synth.wiege(i, n, 1, 0.1f)));
                for (int i = 0; i < n; i++) { float z = Synth.wiege(i, n, 40, 0) * Synth.wiege(i, n, 2, 0.3f); o[i] += 0.012f * z * z * Synth.sin(i * (double) (4800 * 5) / n) + 0.004f * Synth.sin(i * (double) (215 * 5) / n + 0.4 * Synth.sin(i * 7.0 / n)) * hoch4(Synth.wiege(i, n, 1, 0.6f)); }
                return s.rund(o, 0.05f);
            }
            case "regen" -> { // Rauschen aus vielen Tropfen, dazu einzelne deutliche
                Synth.Filter a = s.new Filter(3200, 0.5f), b = s.new Filter(900, 0.6f); float[] k = {0, 0};
                Synth.Filter c = s.new Filter(2100, 3);
                return s.rund(s.schleife(4, 0.4f, (i, t) -> { float w = s.w(); if (s.z() < 0.0035f) k[0] = s.z(0.3f, 1); k[0] *= 0.985f; return a.band(w) + b.tief(w) * 0.35f + c.band(s.w()) * k[0] * 2.2f; }), 0.13f);
            }
            case "regen_drin" -> { // gedämpft durch Dach und Scheibe
                Synth.Filter a = s.new Filter(480, 0.6f), c = s.new Filter(750, 4); float[] k = {0};
                return s.rund(s.schleife(4, 0.4f, (i, t) -> { if (s.z() < 0.004f) k[0] = s.z(0.3f, 1); k[0] *= 0.97f; return a.tief(s.w()) + c.band(s.w()) * k[0] * 2.5f; }), 0.1f);
            }
            case "raum" -> { // Lüftung und Kühlschrank
                int n = 4 * s.sr; Synth.Filter a = s.new Filter(210, 0.6f);
                float[] o = s.schleife(4, 0.6f, (i, t) -> a.tief(s.w()) * 1.5f);
                for (int i = 0; i < n; i++) o[i] += 0.1f * Synth.sin(i * 400.0 / n) + 0.05f * Synth.sin(i * 800.0 / n) + 0.02f * Synth.sin(i * 1200.0 / n);
                return s.rund(o, 0.05f);
            }
            default -> { // alarm
                int n = (int) (1.2f * s.sr); float[] o = new float[n]; double p = 0;
                int hz = 0; for (int i = 0; i < n; i++) hz += i < n / 2 ? 940 : 1250;
                double runden = Math.round(hz / (double) s.sr), k = runden / (hz / (double) s.sr);
                for (int i = 0; i < n; i++) { p += (i < n / 2 ? 940 : 1250) * k / s.sr; o[i] = Synth.sin(p) + 0.4f * Synth.sin(p * 3) + 0.2f * Synth.sin(p * 5); }
                return s.rund(o, 0.2f);
            }
        }
    }
    private static float hoch4(float x) { x *= x; return x * x; }

    static float[] donner(Synth s, int nr) {
        float[] o = s.neu(3.6f);
        if (nr == 0) { s.stoss(o, 0, 0.5f, 5200, 700, 0.7f, 9, 1.2f, 't'); for (int i = 0; i < 6; i++) s.stoss(o, s.z(0, 0.25f), 0.05f, 4200, 1500, 0.8f, 70, 0.8f, 'b'); }
        for (int i = 0; i < 9; i++) { float t = s.z(0, 1.9f); s.stoss(o, t, 3.55f - t, s.z(180, 420), 70, 0.7f, s.z(1.5f, 3), s.z(0.4f, 1) * Synth.exp(-t * 0.5f), 't'); }
        return s.fertig(Synth.satt(o, 1.6f), 0.85f);
    }
    /** Kirchenglocke, ein Schlag. */
    static float[] kirche(Synth s) {
        float[] o = s.neu(3.4f); float g = 233;
        for (float[] q : new float[][]{{0.5f, 0.5f, 0.8f}, {1, 1, 1.1f}, {1.19f, 0.7f, 1.4f}, {1.5f, 0.4f, 1.9f}, {2, 0.7f, 1.8f}, {2.52f, 0.3f, 3}, {3.01f, 0.25f, 3.6f}, {4.1f, 0.2f, 5}}) { s.ton(o, 0, 3.4f, g * q[0], g * q[0], 1, q[2], q[1] * 0.6f); s.ton(o, 0, 3.4f, g * q[0] * 1.003f, g * q[0] * 1.003f, 1, q[2], q[1] * 0.35f); }
        s.stoss(o, 0, 0.03f, 2500, 1200, 0.8f, 110, 0.5f, 'b');
        s.tiefpass(o, 1900);
        return s.fertig(o, 0.45f);
    }
    static float[] platsch(Synth s) { float[] o = s.neu(1.1f); s.bumm(o, 0, 130, 55, 16, 0.8f); s.stoss(o, 0, 0.9f, 2600, 500, 0.7f, 6, 1.2f, 'b'); for (int i = 0; i < 12; i++) { float f = s.z(350, 900); s.ton(o, s.z(0.12f, 0.9f), 0.09f, f, f * 1.9f, 14, 32, 0.2f); } return s.fertig(o, 0.65f); }

    // ---------- Innenräume ----------
    /** Billardkugeln, Dartpfeil, Ringglocke und reissende Leine. */
    static float[] spiel(Synth s, String art) {
        float[] o;
        switch (art) {
            case "klack" -> { o = s.neu(0.12f); s.klick(o, 0, s.z(2300, 2700), 1); s.ton(o, 0, 0.05f, 3100, 2900, 3, 90, 0.5f); }
            case "versenkt" -> { o = s.neu(0.7f); s.klick(o, 0, 900, 0.8f); s.bumm(o, 0.03f, 190, 110, 22, 0.6f); for (int i = 0; i < 6; i++) s.klick(o, 0.12f + i * 0.07f, 620 - i * 40, 0.3f); }
            case "dart" -> { o = s.neu(0.2f); s.klick(o, 0, 1500, 0.8f); s.bumm(o, 0, 240, 130, 45, 0.9f); }
            case "gong" -> { o = s.neu(1.8f); for (int i = 0; i < 2; i++) { s.metall(o, i * 0.32f, 830, 4, 0.8f); s.klick(o, i * 0.32f, 2400, 0.5f); } }
            default -> { o = s.neu(0.3f); s.klick(o, 0, 3200, 1); s.stoss(o, 0, 0.2f, 5000, 1200, 1, 22, 0.8f, 'b'); }
        }
        return s.fertig(o, 0.5f);
    }
    static float[] ding(Synth s, String art) {
        float[] o;
        switch (art) {
            case "tuer_auf" -> { // Klinke, dann leises Knarren
                o = s.neu(0.62f); s.klick(o, 0, 1300, 0.7f); s.klick(o, 0.07f, 850, 0.6f);
                double p = 0; Synth.Filter f = s.new Filter(1100, 3);
                for (int i = (int) (0.13f * s.sr); i < o.length; i++) { float t = i / (float) s.sr - 0.13f; p += (46 + 38 * t + 9 * Synth.sin(t * 5)) / s.sr; float z = (float) (p % 1); o[i] += f.band(z < 0.08f ? 1 : 0) * 1.3f * Synth.sin(Math.min(0.5f, t)) + 0.05f * s.w() * Synth.exp(-t * 5); }
                return s.fertig(o, 0.42f);
            }
            case "tuer_zu" -> { o = s.neu(0.4f); s.bumm(o, 0.02f, 150, 62, 22, 1); s.stoss(o, 0.02f, 0.14f, 1200, 280, 0.7f, 32, 1, 't'); s.klick(o, 0.05f, 1050, 0.45f); s.hall(o, 0.4f, 0.45f, 0.15f, 0.4f); return s.fertig(o, 0.55f); }
            case "treppe" -> { o = s.neu(1.3f); for (int i = 0; i < 5; i++) { s.bumm(o, 0.03f + i * 0.23f, 150, 80, 42, 0.8f); s.stoss(o, 0.03f + i * 0.23f, 0.05f, 2000, 900, 0.8f, 80, 0.8f, 'b'); } s.hall(o, 0.6f, 0.8f, 0.2f, 0.35f); return s.fertig(o, 0.42f); }
            case "zug_vorbei" -> { // zwei Töne vom Horn, darunter das Rollen und der Takt der Achsen
                o = s.neu(3.2f); Synth.Filter f = s.new Filter(260, 1.1f), g = s.new Filter(1400, .8f); double p = 0, q = 0; for (int i = 0; i < o.length; i++) { float t = i / (float) s.sr, h = Math.min(1, t * 1.4f) * Math.min(1, (3.2f - t) * .9f), a = (t % .42f) / .42f, takt = (float) Math.exp(-a * 14) + .7f * (float) Math.exp(-Math.abs(a - .3f) * 26), horn = t < .9f ? Math.min(1, t * 20) * Math.min(1, (.9f - t) * 8) : 0; p += (t < .42f ? 311 : 392) / (double) s.sr; q += (t < .42f ? 370 : 466) / (double) s.sr; o[i] = h * (f.tief(s.w()) * 2.2f * (.45f + takt) + g.band(s.w()) * .16f * (.3f + takt)) + horn * .22f * (Synth.sin(p) + .5f * Synth.sin(p * 2) + Synth.sin(q) + .4f * Synth.sin(q * 2)); } return s.fertig(o, .7f); }
            case "pfeife" -> { o = s.neu(.7f); double p = 0; for (int i = 0; i < o.length; i++) { float t = i / (float) s.sr, h = Math.min(1, t * 40) * Math.min(1, (.7f - t) * 9); p += (2350 + 90 * (float) Math.sin(t * 210)) / s.sr; o[i] = h * (.6f * Synth.sin(p) + .12f * s.w()); } return s.fertig(o, .6f); }
            case "miau", "maeh", "gack", "jodeln" -> { // Stimmen aus einem Ton mit Obertönen, dessen Höhe wandert
                float d = art.equals("miau") ? .7f : art.equals("maeh") ? .9f : art.equals("gack") ? .5f : 3.4f; o = s.neu(d); double p = 0; Synth.Filter f = s.new Filter(art.equals("maeh") ? 900 : 1500, 2f); int[] jodel = {392, 523, 659, 523, 784, 659, 523, 392, 523, 784}; for (int i = 0; i < o.length; i++) { float t = i / (float) s.sr, q = t / d, h = Math.min(1, t * 30) * Math.min(1, (d - t) * 12), hz; switch (art) { case "miau" -> hz = 520 + 330 * (float) Math.sin(q * Math.PI) - 120 * q; case "maeh" -> { hz = 330 + 14 * (float) Math.sin(t * 95); h *= .75f + .25f * (float) Math.sin(t * 95); } case "gack" -> { float a = t % .16f; hz = 480 + (t > .32f ? 420 : 60) - a * 900; h *= Math.max(0, 1 - a * 5); } default -> { hz = jodel[Math.min(9, (int) (q * 10))]; h *= .7f + .3f * Math.min(1, (t % (d / 10)) * 30); } } p += hz / s.sr; float r = 0; for (int k = 1; k < 8; k++) r += Synth.sin(p * k) / k; o[i] = h * f.band(r) * .9f; } return s.fertig(o, .6f); }
            case "sonar" -> { o = s.neu(2.2f); double p = 0; for (int i = 0; i < o.length; i++) { float t = i / (float) s.sr, e = t % .55f, h = Math.min(1, e * 90) * (float) Math.exp(-e * 7) * (float) Math.exp(-(int) (t / .55f) * 1.1f); p += 880.0 / s.sr; o[i] = h * (Synth.sin(p) + .3f * Synth.sin(p * 2)); } return s.fertig(o, .6f); }
            case "schiffshorn" -> { // tiefes Schiffshorn
                o = s.neu(2.8f); double p = 0; Synth.Filter f = s.new Filter(380, .9f); for (int i = 0; i < o.length; i++) { float t = i / (float) s.sr, h = Math.min(1, t * 6) * Math.min(1, (2.8f - t) * 1.6f); p += 87.0 / s.sr; float r = 0; for (int k = 1; k < 7; k++) r += Synth.sin(p * k) / k; o[i] = h * (r * .6f + f.tief(s.w()) * .35f); } return s.fertig(o, .7f); }
            case "lift_tuer" -> { o = s.neu(0.75f); s.stoss(o, 0, 0.7f, 700, 1100, 1.2f, 1.5f, 0.6f, 'b'); s.ton(o, 0, 0.65f, 140, 210, 3, 1.2f, 0.3f); s.bumm(o, 0.6f, 150, 80, 30, 0.9f); s.klick(o, 0.6f, 700, 0.5f); return s.fertig(o, 0.42f); }
            case "lift_fahrt" -> { o = s.neu(1.4f); double p = 0; Synth.Filter f = s.new Filter(420, 1); for (int i = 0; i < o.length; i++) { float t = i / (float) s.sr, h = Math.min(1, t * 4) * Math.min(1, (1.4f - t) * 4); p += (70 + 85 * h) / s.sr; o[i] = (Synth.sin(p) + 0.5f * Synth.sin(p * 2) + 0.25f * Synth.sin(p * 6) + f.band(s.w()) * 0.8f) * h; } return s.fertig(o, 0.38f); }
            case "lift_gong" -> { o = s.neu(1.3f); glocke(s, o, 0, 988, 3.4f, 0.9f); glocke(s, o, 0.24f, 784, 2.9f, 1); return s.fertig(o, 0.45f); }
            case "kasse" -> { o = s.neu(0.85f); s.klick(o, 0, 900, 0.6f); s.klick(o, 0.05f, 1300, 0.5f); glocke(s, o, 0.1f, 2093, 6, 0.9f); glocke(s, o, 0.1f, 2637, 7, 0.5f); s.stoss(o, 0.15f, 0.22f, 700, 1200, 1.2f, 9, 0.6f, 'b'); for (int i = 0; i < 6; i++) s.metall(o, 0.34f + s.z(0, 0.2f), s.z(1900, 3000), 40, 0.18f); s.bumm(o, 0.36f, 180, 100, 40, 0.5f); return s.fertig(o, 0.5f); }
            case "geld" -> { o = s.neu(0.5f); for (int i = 0; i < 3; i++) { float f = s.z(3100, 4300); s.ton(o, i * 0.055f, 0.4f, f, f, 5, 13, 0.6f); s.ton(o, i * 0.055f, 0.3f, f * 1.53f, f * 1.53f, 5, 20, 0.3f); } s.stoss(o, 0, 0.2f, 2600, 1500, 0.8f, 18, 0.4f, 'b'); return s.fertig(o, 0.45f); }
            case "tresor" -> { o = s.neu(1.6f); for (int i = 0; i < 4; i++) s.klick(o, i * 0.08f, 1700, 0.3f); s.bumm(o, 0.38f, 110, 45, 9, 1); s.metall(o, 0.38f, 180, 7, 0.7f); s.klick(o, 0.38f, 500, 1); s.stoss(o, 0.55f, 0.95f, 260, 480, 2.5f, 2.4f, 1.1f, 'b'); s.hall(o, 0.6f, 0.9f, 0.18f, 0.4f); return s.fertig(o, 0.72f); }
            case "gitter" -> { o = s.neu(1.2f); s.metall(o, 0, 240, 6, 1); s.metall(o, 0.05f, 410, 8, 0.7f); s.klick(o, 0, 600, 1); for (int i = 0; i < 9; i++) s.metall(o, 0.2f + i * 0.045f, s.z(500, 900), 40, 0.28f); s.metall(o, 0.68f, 270, 8, 0.9f); s.hall(o, 0.7f, 0.9f, 0.18f, 0.3f); return s.fertig(o, 0.62f); }
            case "schloss_ok" -> { o = s.neu(0.16f); s.klick(o, 0, 2500, 0.9f); s.ton(o, 0.02f, 0.13f, 1250, 1250, 5, 34, 0.35f); return s.fertig(o, 0.5f); }
            case "schloss_falsch" -> { o = s.neu(0.28f); s.klick(o, 0, 700, 0.9f); s.metall(o, 0, 330, 24, 0.5f); s.stoss(o, 0.03f, 0.16f, 1900, 800, 2, 20, 0.7f, 'b'); return s.fertig(o, 0.5f); }
            case "schloss_auf" -> { o = s.neu(0.6f); s.klick(o, 0, 1800, 0.6f); s.klick(o, 0.09f, 900, 0.9f); s.bumm(o, 0.1f, 190, 80, 28, 0.7f); glocke(s, o, 0.16f, 1319, 7, 0.4f); return s.fertig(o, 0.55f); }
            case "bohren" -> { o = s.neu(0.8f); double p = 0; Synth.Filter f = s.new Filter(2600, 1.5f); for (int i = 0; i < o.length; i++) { float t = i / (float) s.sr; p += (310 + 22 * Synth.sin(t * 7)) / s.sr; o[i] = ((float) (p % 1) - 0.5f + f.band(s.w()) * 1.4f) * Math.min(1, t * 20) * Math.min(1, (0.8f - t) * 12); } return s.fertig(o, 0.45f); }
            case "schere" -> { o = s.neu(0.75f); for (int i = 0; i < 4; i++) { s.stoss(o, i * 0.17f, 0.06f, 3600, 5200, 1.4f, 60, 0.5f, 'b'); s.klick(o, i * 0.17f + 0.055f, 2600, 0.6f); } return s.fertig(o, 0.3f); }
            case "rascheln" -> { o = s.neu(0.45f); for (int i = 0; i < 7; i++) s.stoss(o, s.z(0, 0.3f), 0.1f, s.z(1800, 5000), 2500, 0.9f, 35, s.z(0.3f, 1), 'b'); return s.fertig(o, 0.34f); }
            case "essen" -> { o = s.neu(0.7f); for (int i = 0; i < 3; i++) for (int k = 0; k < 5; k++) s.stoss(o, i * 0.22f + s.z(0, 0.06f), 0.03f, s.z(1200, 3400), 1000, 2, 90, s.z(0.4f, 1), 'b'); return s.fertig(o, 0.4f); }
            default -> { o = s.neu(1.4f); for (int i = 0; i < 3; i++) glocke(s, o, i * 0.16f, 523.25f * (i == 0 ? 1 : i == 1 ? 1.26f : 1.5f), 4, 0.8f); return s.fertig(o, 0.4f); } // heilen
        }
    }
    static void glocke(Synth s, float[] o, float t, float hz, float ab, float laut) { s.ton(o, t, o.length / (float) s.sr - t, hz, hz, 1, ab, laut); if (hz * 2.76f < s.sr * 0.45f) s.ton(o, t, 0.5f, hz * 2.76f, hz * 2.76f, 1, ab * 3, laut * 0.3f); if (hz * 2 < s.sr * 0.45f) s.ton(o, t, 0.8f, hz * 2, hz * 2, 1, ab * 1.8f, laut * 0.2f); }

    // ---------- Oberfläche ----------
    static float[] zeichen(Synth s, String art) {
        float[] o;
        switch (art) {
            case "click" -> { o = s.neu(0.05f); s.ton(o, 0, 0.05f, 1700, 1250, 60, 85, 1); s.stoss(o, 0, 0.01f, 4500, 3000, 0.8f, 350, 0.4f, 'b'); return s.fertig(o, 0.42f); }
            case "back" -> { o = s.neu(0.07f); s.ton(o, 0, 0.07f, 1050, 700, 50, 60, 1); return s.fertig(o, 0.42f); }
            case "tippen" -> { o = s.neu(0.045f); s.ton(o, 0, 0.045f, 950, 820, 60, 110, 1); s.stoss(o, 0, 0.02f, 2400, 1500, 1, 200, 0.8f, 'b'); return s.fertig(o, 0.36f); }
            case "handy_auf" -> { o = s.neu(0.22f); s.ton(o, 0, 0.12f, 660, 990, 25, 18, 0.8f); s.ton(o, 0.07f, 0.15f, 1320, 1320, 5, 22, 0.6f); return s.fertig(o, 0.36f); }
            case "handy_zu" -> { o = s.neu(0.2f); s.ton(o, 0, 0.1f, 1320, 990, 25, 22, 0.7f); s.ton(o, 0.06f, 0.14f, 660, 620, 9, 24, 0.7f); return s.fertig(o, 0.36f); }
            case "app_auf" -> { o = s.neu(0.17f); s.ton(o, 0, 0.16f, 520, 1240, 14, 17, 1); return s.fertig(o, 0.34f); }
            case "app_zu" -> { o = s.neu(0.17f); s.ton(o, 0, 0.16f, 1180, 480, 14, 17, 1); return s.fertig(o, 0.34f); }
            case "nachricht" -> { o = s.neu(0.8f); glocke(s, o, 0, 1175, 7, 0.8f); glocke(s, o, 0.13f, 1568, 5.5f, 1); return s.fertig(o, 0.45f); }
            case "foto" -> { o = s.neu(0.25f); s.klick(o, 0, 2600, 0.9f); s.stoss(o, 0.01f, 0.06f, 5000, 2500, 0.8f, 45, 0.7f, 'b'); s.klick(o, 0.12f, 1900, 0.8f); return s.fertig(o, 0.45f); }
            case "pickup" -> { o = s.neu(0.35f); folge(s, o, new float[]{880, 1109, 1319}, 0.055f, 13); return s.fertig(o, 0.42f); }
            case "auftrag" -> { o = s.neu(0.7f); folge(s, o, new float[]{392, 523, 659}, 0.1f, 6); return s.fertig(o, 0.5f); }
            case "mission" -> { // kleiner Tusch in C-Dur mit Schlussakkord
                o = s.neu(1.9f); folge(s, o, new float[]{523, 659, 784}, 0.12f, 9);
                for (float f : new float[]{523, 659, 784, 1047, 1319}) blech(s, o, 0.4f, 1.45f, f, 0.42f);
                s.hall(o, 0.6f, 0.9f, 0.15f, 0.4f); return s.fertig(o, 0.62f);
            }
            case "gescheitert" -> { o = s.neu(1.6f); float[] f = {330, 311, 294, 233}; for (int i = 0; i < 4; i++) blech(s, o, i * 0.24f, i == 3 ? 0.85f : 0.24f, f[i], 1); blech(s, o, 0.72f, 0.85f, 117, 0.8f); return s.fertig(o, 0.55f); }
            case "erfolg" -> { o = s.neu(1.4f); for (int i = 0; i < 6; i++) glocke(s, o, i * 0.075f, new float[]{784, 988, 1175, 1568, 1976, 2349}[i], 4.5f, 0.6f + 0.08f * i); s.hall(o, 0.5f, 0.8f, 0.15f, 0.3f); return s.fertig(o, 0.5f); }
            case "fahndung" -> { o = s.neu(0.7f); for (int i = 0; i < 2; i++) { blech(s, o, i * 0.3f, 0.14f, 880, 1); blech(s, o, i * 0.3f + 0.14f, 0.14f, 622, 1); } return s.fertig(o, 0.45f); }
            default -> { o = s.neu(0.16f); blech(s, o, 0, 0.14f, 156, 1); return s.fertig(o, 0.4f); } // verboten
        }
    }
    private static void folge(Synth s, float[] o, float[] noten, float schritt, float ab) { for (int i = 0; i < noten.length; i++) { float t = i * schritt; s.ton(o, t, o.length / (float) s.sr - t, noten[i], noten[i], 1, i == noten.length - 1 ? ab * 0.7f : ab * 1.6f, 0.8f); s.ton(o, t, 0.1f, noten[i] * 3, noten[i] * 3, 1, 30, 0.16f); } }
    /** Bläserähnlicher Ton mit weichem Einsatz. */
    private static void blech(Synth s, float[] o, float t0, float dauer, float hz, float laut) {
        int a = (int) (t0 * s.sr), n = Math.min(o.length - a, (int) (dauer * s.sr)); double p = 0;
        for (int i = 0; i < n; i++) { float t = i / (float) s.sr; p += hz * (1 + 0.004f * Synth.sin(t * 5.5f)) / s.sr; float x = 0, off = Math.min(1, t * 22); for (int h = 1; h <= 6 && h * hz < s.sr * 0.42f; h++) x += Synth.sin(p * h) / h * (h == 1 ? 1 : off * Synth.exp(-t * h * 0.5f)); o[a + i] += x * laut * 0.5f * Math.min(1, t * 70) * Math.min(1, (n - i) / (0.05f * s.sr)); }
    }
}
