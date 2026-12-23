package ch.blockcity.audio;

/** Schüsse, Nachladen, Einschläge und Explosionen. */
final class Waffen {
    private Waffen() {}

    /**
     * Ein Schuss besteht aus Knall (Stosswelle), Körper (Rauschen, das schnell dumpf wird), Druck im Bauch
     * und einem Ausklang mit Rückwürfen von den Häusern.
     */
    private static float[] schuss(Synth s, float len, float knall, float hell, float koerperAb, float druckHz, float druck, float druckAb, float nach, float drall) {
        float[] o = s.neu(len);
        float v = s.z(0.92f, 1.08f);
        s.stoss(o, 0, 0.012f, 7500 * v, 3500, 0.7f, 260, knall, 'h');
        s.stoss(o, 0, Math.min(len, 5 / koerperAb), hell * v, hell * 0.12f, 0.7f, koerperAb, 1.25f, 't');
        s.bumm(o, 0, druckHz * 2.6f * v, druckHz, druckAb, druck);
        float[] weg = {s.z(0.045f, 0.07f), s.z(0.1f, 0.15f), s.z(0.19f, 0.27f)};
        for (int i = 0; i < 3; i++) if (weg[i] < len * 0.7f) s.stoss(o, weg[i], len - weg[i], hell * 0.35f / (i + 1), 260, 0.6f, nach + i, 0.3f / (1 + i * 0.6f), 't');
        return Synth.satt(o, drall);
    }

    static float[] schuss(Synth s, String waffe) {
        float[] o = switch (waffe) {
            case "pistole" -> schuss(s, 0.55f, 0.9f, 5200, 30, 95, 0.8f, 26, 8, 2.6f);
            case "mp" -> schuss(s, 0.34f, 0.7f, 4300, 44, 120, 0.55f, 40, 13, 2.2f);
            case "gewehr" -> schuss(s, 0.55f, 1.3f, 6800, 27, 82, 0.85f, 24, 8.5f, 3.4f);
            case "minigun" -> schuss(s, 0.24f, 0.6f, 3600, 52, 105, 0.7f, 46, 18, 2.4f);
            case "revolver" -> schuss(s, 0.85f, 1.1f, 6000, 17, 68, 1.2f, 15, 6, 3.6f);
            case "scharf" -> schuss(s, 1.5f, 1.6f, 7600, 14, 58, 1.2f, 12, 3.4f, 4.2f);
            default -> schuss(s, 1.1f, 0.8f, 3600, 12, 50, 1.5f, 11, 5, 4f); // schrot
        };
        switch (waffe) { // Mechanik nach dem Schuss
            case "pistole", "revolver" -> s.klick(o, 0.055f, 2300, 0.1f);
            case "mp", "gewehr" -> s.klick(o, 0.035f, 1900, 0.13f);
            case "schrot" -> { s.klick(o, 0.42f, 900, 0.24f); s.klick(o, 0.56f, 1150, 0.3f); }
            case "scharf" -> { s.klick(o, 0.55f, 1500, 0.13f); s.klick(o, 0.68f, 1100, 0.12f); s.klick(o, 0.88f, 1700, 0.16f); }
            default -> { }
        }
        return s.fertig(o, 0.93f);
    }
    /** Schuss aus der Ferne: ohne Knall, dumpf und lang. */
    static float[] fern(Synth s, boolean gross) {
        float[] o = s.neu(gross ? 1.5f : 1f);
        s.stoss(o, 0.004f, 0.3f, gross ? 700 : 1100, 260, 0.7f, gross ? 12 : 20, 1, 't');
        s.bumm(o, 0, 130, gross ? 48 : 70, gross ? 10 : 18, 0.8f);
        for (int i = 0; i < 5; i++) { float t = 0.07f + i * s.z(0.07f, 0.13f); s.stoss(o, t, o.length / (float) s.sr - t, 520 - 60 * i, 150, 0.6f, 4.5f + i * 0.5f, 0.34f / (1 + i * 0.4f), 't'); }
        s.tiefpass(o, gross ? 900 : 1300);
        return s.fertig(o, 0.75f);
    }
    /** Nachhall im Zimmer, wird zusätzlich zum Schuss gespielt. */
    static float[] raumhall(Synth s) {
        float[] o = s.neu(0.9f);
        s.stoss(o, 0, 0.03f, 4200, 1500, 0.6f, 90, 1, 't');
        s.hall(o, 0.55f, 0.85f, 1, 0.35f);
        s.hochpass(o, 160);
        return s.fertig(o, 0.6f);
    }
    /** Laser: kurzer, schnell fallender Ton. */
    static float[] laser(Synth s) { float[] o = s.neu(0.24f); s.ton(o, 0, 0.22f, 1900, 260, 9, 15, 1); s.ton(o, 0, 0.16f, 2900, 500, 9, 22, 0.5f); return s.fertig(o, 0.4f); }

    static float[] leer(Synth s) { float[] o = s.neu(0.09f); s.klick(o, 0, 2100, 0.8f); s.klick(o, 0.022f, 1300, 0.4f); return s.fertig(o, 0.45f); }

    /** Nachladen, zeitlich passend zur Dauer der Waffe. */
    static float[] laden(Synth s, String w) {
        float[] o;
        switch (w) {
            case "pistole" -> { o = s.neu(1.1f); s.klick(o, 0.02f, 1500, 0.5f); s.stoss(o, 0.04f, 0.16f, 1800, 900, 1, 18, 0.25f, 'b'); s.klick(o, 0.52f, 760, 0.9f); s.klick(o, 0.84f, 1700, 0.6f); s.klick(o, 0.94f, 2300, 0.9f); }
            case "mp" -> { o = s.neu(1.5f); s.klick(o, 0.04f, 1300, 0.6f); s.stoss(o, 0.08f, 0.2f, 1500, 800, 1, 14, 0.25f, 'b'); s.klick(o, 0.72f, 640, 1); s.klick(o, 0.79f, 980, 0.5f); s.klick(o, 1.2f, 1500, 0.7f); s.klick(o, 1.33f, 2000, 0.9f); }
            case "gewehr" -> { o = s.neu(1.8f); s.klick(o, 0.05f, 1050, 0.6f); s.stoss(o, 0.1f, 0.25f, 1300, 700, 1, 12, 0.3f, 'b'); s.klick(o, 0.85f, 520, 1.1f); s.klick(o, 0.93f, 850, 0.6f); s.klick(o, 1.42f, 1250, 0.8f); s.klick(o, 1.57f, 1650, 1); }
            case "schrot" -> { o = s.neu(2.1f); for (int i = 0; i < 4; i++) { s.stoss(o, 0.1f + 0.36f * i, 0.09f, 1100, 600, 1, 30, 0.35f, 'b'); s.klick(o, 0.2f + 0.36f * i, 700 + 40 * i, 0.7f); } s.klick(o, 1.66f, 820, 1); s.klick(o, 1.83f, 1080, 1.1f); }
            case "scharf" -> { o = s.neu(2.3f); s.klick(o, 0.05f, 1400, 0.7f); s.klick(o, 0.2f, 900, 0.8f); s.stoss(o, 0.5f, 0.2f, 1200, 700, 1, 14, 0.3f, 'b'); s.klick(o, 1.1f, 560, 1); s.stoss(o, 1.6f, 0.14f, 1700, 1100, 1, 14, 0.4f, 'b'); s.klick(o, 1.8f, 950, 0.9f); s.klick(o, 1.98f, 1600, 1); }
            case "revolver" -> { o = s.neu(1.9f); s.klick(o, 0.03f, 1900, 0.7f); for (int i = 0; i < 6; i++) s.klick(o, 0.35f + 0.17f * i, 2300 + 110 * i, 0.4f); for (int i = 0; i < 7; i++) s.klick(o, 1.42f + 0.035f * i * (1 + 0.1f * i), 3000, 0.18f); s.klick(o, 1.78f, 1300, 1); }
            case "minigun" -> { o = s.neu(4.2f); s.klick(o, 0.1f, 600, 0.9f); for (int i = 0; i < 26; i++) s.klick(o, 0.6f + 0.1f * i, 1300 + 300 * s.z(), 0.3f); s.klick(o, 3.4f, 480, 1.1f); s.stoss(o, 3.5f, 0.6f, 500, 1400, 2, 3, 0.35f, 'b'); }
            default -> { o = s.neu(2f); s.stoss(o, 0.1f, 0.5f, 700, 1100, 1, 5, 0.4f, 'b'); s.klick(o, 0.72f, 420, 1); s.metall(o, 0.72f, 290, 12, 0.5f); s.klick(o, 1.55f, 700, 0.9f); s.klick(o, 1.72f, 1500, 0.6f); } // panzerfaust
        }
        s.hall(o, 0.1f, 0.25f, 0.08f, 0.4f);
        return s.fertig(o, 0.5f);
    }
    static float[] rakete(Synth s) { float[] o = s.neu(1.5f); s.stoss(o, 0, 0.25f, 3500, 500, 0.7f, 16, 1.4f, 't'); s.bumm(o, 0, 140, 45, 10, 1.1f); s.stoss(o, 0.03f, 1.45f, 3800, 420, 0.7f, 2.4f, 1.1f, 'b'); s.stoss(o, 0.03f, 1.4f, 380, 130, 0.7f, 2.6f, 1, 't'); return s.fertig(Synth.satt(o, 2), 0.85f); }
    static float[] schwung(Synth s, boolean schwer) { float[] o = s.neu(0.26f); Synth.Filter f = s.new Filter(700, 1.6f); for (int i = 0; i < o.length; i++) { float t = i / (float) o.length, h = Synth.sin(t * 0.5f); f.stell((schwer ? 380 : 700) + (schwer ? 700 : 1700) * h, 1.6f); o[i] = f.band(s.w()) * h * h; } return s.fertig(o, 0.4f); }
    static float[] granate(Synth s) { float[] o = s.neu(0.3f); s.klick(o, 0, 950, 0.8f); s.metall(o, 0, s.z(560, 720), 26, 0.7f); return s.fertig(o, 0.45f); }

    // ---------- Schläge ----------
    static float[] schlag(Synth s, String art) {
        float[] o = s.neu(art.equals("klinge") ? 0.4f : 0.26f);
        switch (art) {
            case "faust" -> { s.bumm(o, 0, 165, 62, 26, 1); s.stoss(o, 0, 0.07f, 2100, 500, 0.7f, 60, 1, 't'); }
            case "knueppel" -> { s.bumm(o, 0, 240, 85, 30, 1); s.ton(o, 0, 0.14f, 410, 380, 20, 38, 0.6f); s.ton(o, 0, 0.1f, 930, 900, 20, 60, 0.35f); s.stoss(o, 0, 0.06f, 3200, 700, 0.7f, 70, 0.9f, 't'); }
            default -> { s.stoss(o, 0, 0.13f, 5200, 1800, 0.9f, 28, 1, 'b'); s.ton(o, 0, 0.38f, 2650, 2600, 9, 13, 0.3f); s.ton(o, 0, 0.3f, 4170, 4120, 9, 18, 0.2f); s.bumm(o, 0.01f, 130, 60, 32, 0.7f); }
        }
        return s.fertig(Synth.satt(o, 1.3f), 0.72f);
    }

    // ---------- Einschläge ----------
    static float[] einschlag(Synth s, String art) {
        float[] o;
        switch (art) {
            case "mensch" -> { o = s.neu(0.22f); s.stoss(o, 0, 0.12f, 900, 260, 0.9f, 38, 1.2f, 't'); s.bumm(o, 0, 150, 70, 36, 0.8f); s.stoss(o, 0.012f, 0.08f, 1700, 700, 2, 50, 0.4f, 'b'); }
            case "blech" -> { o = s.neu(0.4f); float g = s.z(420, 760); s.stoss(o, 0, 0.03f, 6000, 2500, 0.8f, 160, 1, 'b'); s.metall(o, 0, g, 17, 0.7f); s.bumm(o, 0, 230, 120, 40, 0.5f); }
            case "glas" -> { o = s.neu(0.7f); s.stoss(o, 0, 0.05f, 7000, 3500, 0.7f, 70, 1, 'h'); Motoren.scherben(s, o, 0.004f, 30, 0.45f); }
            case "beton" -> { o = s.neu(0.35f); s.stoss(o, 0, 0.05f, 4500 * s.z(0.85f, 1.15f), 1100, 0.8f, 75, 1.3f, 'b'); s.stoss(o, 0.01f, 0.3f, 2600, 900, 0.7f, 17, 0.35f, 'b'); s.bumm(o, 0, 190, 90, 50, 0.5f); for (int i = 0; i < 5; i++) s.stoss(o, s.z(0.04f, 0.25f), 0.02f, s.z(2000, 4200), 1500, 3, 200, 0.3f, 'b'); }
            case "holz" -> { o = s.neu(0.25f); float g = s.z(260, 340); s.ton(o, 0, 0.16f, g, g * 0.95f, 20, 34, 0.9f); s.ton(o, 0, 0.1f, g * 2.7f, g * 2.6f, 20, 52, 0.5f); s.stoss(o, 0, 0.05f, 3000, 900, 0.8f, 75, 0.9f, 'b'); }
            case "erde" -> { o = s.neu(0.28f); s.stoss(o, 0, 0.26f, 700 * s.z(0.85f, 1.15f), 240, 0.7f, 22, 1.2f, 't'); s.stoss(o, 0.02f, 0.2f, 2400, 1200, 0.7f, 26, 0.3f, 'b'); s.bumm(o, 0, 110, 60, 34, 0.6f); }
            case "wasser" -> { o = s.neu(0.4f); s.stoss(o, 0, 0.35f, 1500, 500, 0.8f, 14, 1, 'b'); s.ton(o, 0.03f, 0.2f, 420, 900, 9, 22, 0.3f); }
            case "quer" -> { // Querschläger: singt weg und wird tiefer
                o = s.neu(0.65f); float f = s.z(2300, 3400); double p = 0; Synth.Filter b = s.new Filter(3000, 3);
                for (int i = 0; i < o.length; i++) { float t = i / (float) s.sr; p += f * (1 - 0.62f * Math.min(1, t * 1.7f)) * (1 + 0.02f * Synth.sin(t * 41)) / s.sr; o[i] = (Synth.sin(p) + 0.35f * Synth.sin(p * 2.01) + b.band(s.w()) * 0.5f) * Math.min(1, t * 130) * Synth.exp(-t * 6.5f); }
                s.stoss(o, 0, 0.02f, 5000, 2500, 0.8f, 180, 1, 'b');
            }
            default -> { // vorbei: Kugel pfeift am Ohr vorbei
                o = s.neu(0.2f); Synth.Filter b = s.new Filter(4000, 4);
                for (int i = 0; i < o.length; i++) { float t = i / (float) o.length; if ((i & 15) == 0) b.stell(5200 - 3600 * t, 4); float h = Synth.sin(t * 0.5f); o[i] = b.band(s.w()) * h * h * h; }
                s.stoss(o, 0.07f, 0.012f, 6500, 5000, 0.8f, 260, 0.6f, 'h');
            }
        }
        return s.fertig(o, 0.62f);
    }

    static float[] explosion(Synth s, boolean fern) {
        float[] o = s.neu(fern ? 2.6f : 2.3f);
        if (fern) {
            s.stoss(o, 0, 2.5f, 420, 90, 0.7f, 2, 1.3f, 't');
            s.bumm(o, 0, 75, 34, 3.2f, 1);
            for (int i = 0; i < 4; i++) { float t = 0.15f + 0.28f * i + s.z(0, 0.1f); s.stoss(o, t, 2.4f - t, 260, 90, 0.6f, 2.6f, 0.5f / (1 + i * 0.5f), 't'); }
            return s.fertig(Synth.satt(o, 1.4f), 0.85f);
        }
        s.stoss(o, 0, 0.02f, 7000, 3000, 0.7f, 150, 1.3f, 'h');
        s.stoss(o, 0, 0.8f, 5200, 320, 0.7f, 6, 1.6f, 't');
        s.stoss(o, 0.02f, 2.2f, 800, 110, 0.7f, 2.1f, 1.3f, 't');
        s.bumm(o, 0, 105, 31, 3, 1.5f);
        for (int i = 0; i < 26; i++) { float t = s.z(0.15f, 1.9f); s.stoss(o, t, 0.05f, s.z(1200, 4200), 800, 1.5f, 70, 0.6f * Synth.exp(-t), 'b'); }
        s.hall(o, 0.9f, 1.3f, 0.15f, 0.6f);
        return s.fertig(Synth.satt(o, 3), 0.97f);
    }
}
