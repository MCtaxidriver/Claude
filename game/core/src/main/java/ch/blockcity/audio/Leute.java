package ch.blockcity.audio;

/** Schritte, Stimmen und Tiere. */
final class Leute {
    private Leute() {}

    static float[] schritt(Synth s, String boden) {
        float[] o = s.neu(boden.equals("wasser") ? 0.34f : boden.equals("kies") || boden.equals("sand") || boden.equals("gras") ? 0.2f : 0.15f);
        float v = s.z(0.88f, 1.12f);
        switch (boden) {
            // Gras und Sand: weicher Tritt, darüber viele winzige Halme oder Körner. Kein Rauschen mit wandernder Tonhöhe, das klang nach Trickfilm
            case "gras" -> { s.stoss(o, 0, 0.1f, 210 * v, 210 * v, 0.6f, 42, 1.1f, 't'); koerner(s, o, 0, 0.09f, 26, 1700, 5200, 0.42f); s.stoss(o, 0.075f, 0.09f, 260 * v, 260 * v, 0.6f, 46, 0.5f, 't'); koerner(s, o, 0.07f, 0.1f, 20, 2100, 6000, 0.3f); s.tiefpass(o, 5200); return s.fertig(o, 0.24f); }
            case "sand" -> { s.stoss(o, 0, 0.12f, 240 * v, 240 * v, 0.6f, 34, 1, 't'); koerner(s, o, 0, 0.13f, 60, 1100, 3600, 0.3f); koerner(s, o, 0.08f, 0.1f, 40, 1400, 4200, 0.2f); return s.fertig(o, 0.26f); }
            case "kies" -> { for (int i = 0; i < 11; i++) s.stoss(o, s.z(0, 0.13f), 0.02f, s.z(1500, 4600), 1300, 2.5f, 160, s.z(0.4f, 1), 'b'); s.stoss(o, 0, 0.15f, 1500, 700, 0.7f, 25, 0.4f, 'b'); }
            case "holz" -> { float g = 175 * v; s.ton(o, 0, 0.13f, g, g * 0.86f, 22, 30, 1); s.ton(o, 0, 0.09f, g * 2.6f, g * 2.4f, 22, 48, 0.35f); s.stoss(o, 0, 0.03f, 2400, 900, 0.9f, 110, 0.7f, 'b'); s.stoss(o, 0.055f, 0.03f, 2000, 900, 0.9f, 120, 0.35f, 'b'); }
            case "teppich" -> { s.stoss(o, 0, 0.13f, 520 * v, 260, 0.7f, 30, 1, 't'); s.bumm(o, 0, 85, 55, 42, 0.6f); }
            case "fliesen" -> { s.stoss(o, 0, 0.02f, 4300 * v, 2600, 1.1f, 210, 1.1f, 'b'); s.ton(o, 0, 0.05f, 1150 * v, 1080, 30, 95, 0.35f); s.bumm(o, 0, 170, 95, 60, 0.45f); s.stoss(o, 0.05f, 0.02f, 3600 * v, 2400, 1.1f, 220, 0.5f, 'b'); s.hall(o, 0.3f, 0.4f, 0.16f, 0.3f); }
            case "metall" -> { s.metall(o, 0, 310 * v, 38, 0.8f); s.stoss(o, 0, 0.03f, 3000, 1400, 0.9f, 120, 0.7f, 'b'); s.bumm(o, 0, 140, 80, 45, 0.5f); }
            case "wasser" -> { s.stoss(o, 0, 0.3f, 1300 * v, 600, 0.8f, 13, 1, 'b'); s.ton(o, 0.05f, 0.12f, 380 * v, 760, 12, 26, 0.25f); s.ton(o, 0.13f, 0.12f, 520 * v, 980, 12, 30, 0.18f); s.stoss(o, 0.02f, 0.25f, 4200, 2600, 0.7f, 18, 0.35f, 'b'); }
            default -> { s.stoss(o, 0, 0.05f, 2300 * v, 900, 0.8f, 75, 0.9f, 'b'); s.bumm(o, 0, 125 * v, 68, 46, 0.7f); s.stoss(o, 0.045f, 0.05f, 1700, 800, 0.8f, 90, 0.4f, 'b'); }
        }
        return s.fertig(o, 0.42f);
    }
    /** Viele sehr kurze, leise Knister, am Anfang dichter als am Schluss. */
    private static void koerner(Synth s, float[] o, float t0, float dauer, int zahl, float tief, float hoch, float laut) {
        for (int i = 0; i < zahl; i++) { float x = s.z() * s.z(), f = s.z(tief, hoch); s.stoss(o, t0 + x * dauer, 0.012f, f, f, 0.9f, 260, laut * s.z(0.3f, 1) * (1 - 0.6f * x), 'b'); }
    }
    static float[] springen(Synth s) { float[] o = s.neu(0.16f); s.stoss(o, 0, 0.12f, 900, 900, 0.6f, 30, 0.6f, 'b'); s.stoss(o, 0, 0.08f, 180, 180, 0.6f, 45, 0.9f, 't'); return s.fertig(o, 0.22f); }
    static float[] landen(Synth s) { float[] o = s.neu(0.26f); s.bumm(o, 0, 130, 48, 22, 1); s.stoss(o, 0, 0.12f, 1500, 350, 0.7f, 32, 0.8f, 't'); s.stoss(o, 0.05f, 0.12f, 1900, 900, 0.8f, 32, 0.25f, 'b'); return s.fertig(o, 0.55f); }

    // ---------- Stimmen ----------
    /** Drei Resonanzen des Mundraums je Selbstlaut (Männerstimme). */
    private static float[] laut(char v) {
        return switch (v) {
            case 'a' -> new float[]{740, 1180, 2500}; case 'e' -> new float[]{480, 1850, 2550}; case 'i' -> new float[]{280, 2250, 2950};
            case 'o' -> new float[]{470, 820, 2450}; case 'u' -> new float[]{320, 720, 2300}; case 'y' -> new float[]{290, 1750, 2250};
            default -> new float[]{500, 1450, 2450};
        };
    }
    /**
     * Stimme: ein Impulszug aus dem Kehlkopf läuft durch drei wandernde Mundresonanzen.
     * vokale gibt den Verlauf an, hoehe die Tonhöhen (gleichmässig verteilt), hauch den Atemanteil.
     */
    private static void stimme(Synth s, float[] o, float t0, float dauer, String vokale, float[] hoehe, float mund, float hauch, float rau, float laut) {
        int a = (int) (t0 * s.sr), n = Math.min(o.length - a, (int) (dauer * s.sr));
        Synth.Filter[] f = {s.new Filter(500, 7), s.new Filter(1500, 10), s.new Filter(2500, 11)};
        Synth.Filter luft = s.new Filter(1900 * mund, 0.7f);
        double p = 0;
        float zitter = 0, glatt = 0, m = 0;
        float[] roh = new float[n];
        for (int i = 0; i < n; i++) {
            float x = i / (float) n;
            if ((i & 63) == 0) {
                float q = x * (vokale.length() - 1);
                int j = Math.min(vokale.length() - 1, (int) q);
                float[] v = laut(vokale.charAt(j)), w = laut(vokale.charAt(Math.min(vokale.length() - 1, j + 1)));
                float b = q - j; b = b * b * (3 - 2 * b);
                for (int k = 0; k < 3; k++) f[k].stell((v[k] + (w[k] - v[k]) * b) * mund, 6 + 2.5f * k);
                zitter += (s.w() - zitter) * 0.3f;
            }
            float q = x * (hoehe.length - 1); int j = Math.min(hoehe.length - 2, (int) q);
            float hz = hoehe[j] + (hoehe[j + 1] - hoehe[j]) * (q - j);
            p += hz * (1 + rau * zitter) / s.sr;
            float z = (float) (p % 1), kehle = z < 0.55f ? Synth.sin(z / 1.1f) * z * 1.6f : -0.9f * Synth.exp(-(z - 0.55f) * 16);
            glatt += (kehle - glatt) * 0.6f;
            float quelle = glatt + s.w() * hauch;
            roh[i] = f[0].band(quelle) + f[1].band(quelle) * 0.75f + f[2].band(quelle) * 0.4f + luft.band(s.w()) * hauch * 0.5f;
            float t = i / (float) s.sr, r = (n - i) / (float) s.sr;
            roh[i] *= Math.min(1, t / 0.025f) * Math.min(1, r / 0.07f);
            m = Math.max(m, Math.abs(roh[i]));
        }
        for (int i = 0; i < n; i++) o[a + i] += roh[i] / Math.max(m, 1e-5f) * laut;
    }
    private static float[] mal(float k, float... h) { for (int i = 0; i < h.length; i++) h[i] *= k; return h; }

    /** register: tief oder hoch. */
    static float[] stimme(Synth s, String register, String art, int nr) {
        boolean hoch = register.equals("hoch");
        float g = hoch ? 215 : 118, m = hoch ? 1.17f : 1;
        float[] o;
        switch (art) {
            case "schreck" -> {
                o = s.neu(nr == 0 ? 0.55f : 0.42f);
                if (nr == 0) stimme(s, o, 0, 0.55f, "eaa", mal(g, 1.5f, 2.5f, 2.2f, 1.5f), m, 0.08f, 0.05f, 1);
                else stimme(s, o, 0, 0.42f, hoch ? "iii" : "uoa", mal(g, 1.7f, 2.8f, 2.6f, 2.1f), m, 0.1f, 0.04f, 1);
            }
            case "schmerz" -> {
                o = s.neu(nr == 0 ? 0.42f : 0.26f);
                if (nr == 0) stimme(s, o, 0, 0.42f, "aau", mal(g, 1.7f, 1.55f, 1.1f, 0.85f), m, 0.1f, 0.1f, 1);
                else stimme(s, o, 0, 0.26f, "ou", mal(g, 1.35f, 1.1f, 0.8f), m, 0.16f, 0.14f, 1);
            }
            case "tod" -> { o = s.neu(0.85f); stimme(s, o, 0, 0.85f, "aaou", mal(g, 1.8f, 1.7f, 1.2f, 0.8f, 0.6f), m, 0.14f, 0.12f, 1); }
            case "gruss" -> {
                o = s.neu(nr == 0 ? 0.42f : 0.55f);
                if (nr == 0) { s.stoss(o, 0, 0.07f, 1400, 1000, 0.8f, 12, 0.18f, 'b'); stimme(s, o, 0.045f, 0.37f, "ooi", mal(g, 1.1f, 1.35f, 1.15f, 0.95f), m, 0.04f, 0.02f, 1); } // Hoi
                else { stimme(s, o, 0.01f, 0.2f, "ye", mal(g, 1.05f, 1.3f, 1.25f), m, 0.04f, 0.02f, 1); s.stoss(o, 0.205f, 0.1f, 5200, 4600, 1, 14, 0.5f, 'b'); stimme(s, o, 0.29f, 0.25f, "ii", mal(g, 1.2f, 1.05f, 0.9f), m, 0.04f, 0.02f, 0.85f); } // Grüezi
            }
            case "ruf" -> { o = s.neu(0.3f); s.stoss(o, 0, 0.05f, 1600, 1200, 0.8f, 18, 0.3f, 'b'); stimme(s, o, 0.03f, 0.27f, "eee", mal(g, 1.6f, 1.9f, 1.4f), m, 0.07f, 0.06f, 1); }
            default -> { // plaudern: unverständliche Silben
                o = s.neu(1.5f); String v = "aeiouyx"; float t = 0.02f;
                while (t < 1.25f) { float d = s.z(0.11f, 0.21f); String w = "" + v.charAt((int) (s.z() * 7)) + v.charAt((int) (s.z() * 7)); float h = s.z(0.88f, 1.25f); stimme(s, o, t, d, w, mal(g, h, h * s.z(0.9f, 1.15f), h * 0.92f), m, 0.05f, 0.02f, s.z(0.6f, 1)); if (s.z() < 0.4f) s.stoss(o, t + d, 0.05f, s.z(2500, 5000), 2500, 1.2f, 40, 0.25f, 'b'); t += d + s.z(0.01f, 0.07f); }
            }
        }
        return s.fertig(o, art.equals("plaudern") || art.equals("gruss") ? 0.5f : 0.7f);
    }

    // ---------- Tiere ----------
    static float[] hund(Synth s, int nr) {
        float[] o = s.neu(nr == 2 ? 0.55f : 0.26f);
        float g = s.z(0.9f, 1.15f);
        for (int k = 0; k < (nr == 2 ? 2 : 1); k++) {
            float t = k * 0.28f;
            stimme(s, o, t, 0.2f, "eax", mal(g, 330, 560, 430, 260), 1.15f, 0.35f, 0.2f, 1);
            s.stoss(o, t, 0.13f, 1500, 700, 1, 22, 0.4f, 'b');
        }
        return s.fertig(Synth.satt(o, 2), 0.62f);
    }
    static float[] vogel(Synth s, int nr) {
        float[] o = s.neu(1.1f);
        float t = 0.01f, grund = s.z(2600, 4200);
        int n = 3 + (int) (s.z() * 5);
        for (int k = 0; k < n && t < 0.95f; k++) {
            float d = nr == 0 ? 0.09f : nr == 1 ? s.z(0.04f, 0.16f) : 0.055f, a = grund * s.z(0.85f, 1.2f), b = nr == 0 ? a * 0.62f : a * s.z(0.7f, 1.5f), l = s.z(0.5f, 1);
            int st = (int) (t * s.sr), m = Math.min(o.length - st, (int) (d * s.sr));
            double p = 0;
            for (int i = 0; i < m; i++) { float x = i / (float) m; p += (a + (b - a) * x + (nr == 3 ? 380 * Synth.sin(x * 4) : 0)) / s.sr; float h = Synth.sin(x * 0.5f); o[st + i] += (Synth.sin(p) + 0.12f * Synth.sin(p * 2)) * h * l; }
            t += d + (nr == 2 ? 0.03f : s.z(0.04f, 0.12f));
        }
        s.hall(o, 0.8f, 0.5f, 0.14f, 0.5f);
        return s.fertig(o, 0.35f);
    }
    static float[] moewe(Synth s) {
        float[] o = s.neu(1.3f);
        for (int k = 0; k < 3; k++) {
            int a = (int) ((0.02f + k * 0.4f) * s.sr), n = Math.min(o.length - a, (int) (0.34f * s.sr)); double p = 0; float g = s.z(0.95f, 1.08f);
            for (int i = 0; i < n; i++) { float x = i / (float) n; p += g * (1050 + 520 * Synth.sin(x * 0.42f) - 330 * x) / s.sr; o[a + i] += (Synth.sin(p) + 0.7f * Synth.sin(p * 2) + 0.4f * Synth.sin(p * 3)) * Synth.sin(x * 0.5f) * (0.9f - 0.2f * k); }
        }
        return s.fertig(o, 0.36f);
    }
    static float[] muh(Synth s) { float[] o = s.neu(1.7f); stimme(s, o, 0, 1.7f, "uuoaou", new float[]{92, 118, 138, 134, 112, 84}, 0.62f, 0.06f, 0.03f, 1); s.hall(o, 0.9f, 0.8f, 0.12f, 0.6f); return s.fertig(o, 0.5f); }
    /** Alphorn: kann nur Naturtöne. Eine eigene kleine Weise, das Echo kommt vom Berg. */
    static float[] alphorn(Synth s) {
        float[] o = s.neu(8.2f); float t = .05f, g = 46.25f;
        float[][] w = {{4, .5f}, {6, .5f}, {8, .9f}, {10, .45f}, {9, .45f}, {8, .7f}, {6, .5f}, {8, .35f}, {9, .35f}, {6, 1.5f}};
        for (float[] n : w) {
            double p = 0; int ab = (int) (t * s.sr), l = (int) ((n[1] + .12f) * s.sr);
            for (int i = 0; i < l && ab + i < o.length; i++) {
                float z = i / (float) s.sr, h = Math.min(1, z / .07f) * Math.min(1, (n[1] + .12f - z) / .12f), x = 0; p += g * n[0] * (1 + .004f * Synth.sin(z * 4.6)) / s.sr;
                for (int k = 1; k <= 6; k++) x += Synth.sin(p * k) * new float[]{0, 1, .62f, .4f, .2f, .1f, .05f}[k];
                o[ab + i] += x * h * .3f;
            }
            t += n[1];
        }
        int e = (int) (.62f * s.sr); for (int i = o.length - 1; i >= e; i--) o[i] += o[i - e] * .3f;
        s.tiefpass(o, 1500);
        return s.fertig(o, .6f);
    }
    /** Kuhglocke: getriebenes Blech, zwei starke Töne und viel Geklapper. */
    static float[] kuhglocke(Synth s) {
        float[] o = s.neu(2f); float g = s.z(480, 760);
        float t = 0;
        while (t < 1.4f) { float l = s.z(0.4f, 1); for (float[] q : new float[][]{{1, 1, 5}, {1.48f, 0.8f, 7}, {2.31f, 0.4f, 11}, {3.17f, 0.3f, 16}, {4.6f, 0.2f, 24}}) s.ton(o, t, 0.6f, g * q[0], g * q[0], 5, q[2], l * q[1]); s.stoss(o, t, 0.02f, 3800, 2500, 1, 160, l * 0.5f, 'b'); t += s.z(0.16f, 0.5f); }
        return s.fertig(o, 0.42f);
    }
}
