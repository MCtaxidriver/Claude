package ch.blockcity.audio;

/** Motoren, Räder, Rotoren: alle Klänge rund um Fahrzeuge. */
final class Motoren {
    private Motoren() {}

    /**
     * Baut einen Verbrennungsmotor aus einzelnen Zündungen und schickt sie durch zwei Auspuffresonanzen.
     * Die Schleife enthält nur ganze Arbeitsspiele, darum gibt es keine Naht.
     */
    private static float[] motor(Synth s, float sekunden, float drehzahl, float[] zuendung, int takte, float rohr1, float rohr2,
                                 float rau, float zisch, float zischHz, float hell, float druck) {
        double spiel = s.sr * 60.0 * takte / 2 / drehzahl; // Samples pro Arbeitsspiel
        int k = (int) Math.max(1, Math.round(sekunden * s.sr / spiel)), n = (int) Math.round(k * spiel);
        spiel = n / (double) k;
        float[] o = new float[n], luft = new float[n];
        float abkling = 1 / (0.0011f * s.sr), zischAb = 1 / (0.004f * s.sr);
        for (int c = 0; c < k; c++) for (int j = 0; j < zuendung.length; j++) {
            double p = (c + zuendung[j]) * spiel + s.w() * rau * spiel * 0.012;
            int a = (int) Math.floor(p);
            float rest = (float) (p - a), amp = (1 + rau * s.w()) * (j == 0 ? 1.12f : 1);
            for (int i = 0; i < s.sr / 90; i++) {
                int q = Math.floorMod(a + i, n);
                float t = i + 1 - rest;
                o[q] += amp * (Synth.exp(-t * abkling) - 0.42f * Synth.exp(-t * abkling * 0.42f)) * Math.min(1, t / 5);
                luft[q] += amp * s.w() * Synth.exp(-t * zischAb) * Math.min(1, t / 8);
            }
        }
        float[] a = o.clone(), b = o.clone();
        s.kreis(a, s.new Filter(rohr1, 1.8f), 'b');
        s.kreis(b, s.new Filter(rohr2, 2.4f), 'b');
        s.kreis(luft, s.new Filter(zischHz, 0.9f), 'b');
        s.kreis(o, s.new Filter(hell, 0.6f), 't');
        float ma = Synth.spitze(a), mb = Synth.spitze(b), mo = Synth.spitze(o), ml = Synth.spitze(luft);
        for (int i = 0; i < n; i++) o[i] = a[i] / ma + b[i] / mb * 0.55f + o[i] / mo * 0.6f + luft[i] / ml * zisch;
        Synth.satt(o, druck);
        s.kreis(o, s.new Filter(hell, 0.7f), 't');
        s.kreis(o, s.new Filter(38, 0.7f), 'h');
        return o;
    }
    private static float[] gleich(int n) { float[] f = new float[n]; for (int i = 0; i < n; i++) f[i] = i / (float) n; return f; }
    /** V8 mit Kreuzwelle: Die Bänke zünden ungleich, das gibt das Blubbern. */
    private static final float[] V8 = {0, 0.118f, 0.252f, 0.371f, 0.5f, 0.632f, 0.748f, 0.881f};

    /** zustand: leer (Leerlauf), last (Gas), schub (Fuss vom Gas). */
    static float[] motor(Synth s, String klasse, String zustand) {
        boolean leer = zustand.equals("leer"), schub = zustand.equals("schub");
        float e = leer ? 0.2f : schub ? 0.16f : 0.24f;
        float[] o = switch (klasse) {
            case "klein" -> motor(s, 1.1f, leer ? 900 : 3000, gleich(3), 4, leer ? 120 : 190, leer ? 340 : 560, leer ? 0.3f : 0.12f, leer ? 0.12f : schub ? 0.1f : 0.3f, 1500, leer ? 700 : schub ? 850 : 2600, schub ? 1 : 2.2f);
            case "limo" -> motor(s, 1.1f, leer ? 800 : 3000, gleich(4), 4, leer ? 95 : 150, leer ? 240 : 420, leer ? 0.2f : 0.07f, leer ? 0.07f : schub ? 0.07f : 0.2f, 1100, leer ? 520 : schub ? 600 : 1700, schub ? 0.8f : 1.6f);
            case "sport" -> motor(s, 1.25f, leer ? 850 : 3900, V8, 4, leer ? 85 : 240, leer ? 300 : 930, leer ? 0.4f : 0.14f, leer ? 0.18f : schub ? 0.3f : 0.4f, 2200, leer ? 900 : schub ? 1300 : 4200, schub ? 1.6f : 4f);
            case "laster" -> motor(s, 1.3f, leer ? 600 : 1250, gleich(6), 4, leer ? 70 : 88, leer ? 210 : 290, leer ? 0.35f : 0.22f, leer ? 0.4f : schub ? 0.22f : 0.42f, leer ? 1200 : 800, leer ? 1000 : schub ? 650 : 1350, 2.4f);
            case "toeff" -> motor(s, 1.1f, leer ? 1300 : 5600, new float[]{0, 0.27f, 0.5f, 0.77f}, 4, leer ? 170 : 380, leer ? 600 : 1250, leer ? 0.3f : 0.1f, leer ? 0.2f : schub ? 0.2f : 0.4f, 3000, leer ? 1500 : schub ? 1700 : 5200, schub ? 1.6f : 3.6f);
            case "roller" -> motor(s, 1f, leer ? 1700 : 4500, new float[]{0}, 2, leer ? 260 : 430, leer ? 800 : 1500, leer ? 0.45f : 0.18f, 0.3f, 2600, leer ? 1700 : schub ? 1600 : 3600, 2.4f);
            case "boot" -> motor(s, 1.3f, leer ? 750 : 2600, V8, 4, leer ? 75 : 130, leer ? 210 : 380, 0.25f, leer ? 0.5f : 0.45f, 650, leer ? 700 : schub ? 700 : 1500, 2.2f);
            default -> motor(s, 1.1f, leer ? 1200 : 4700, gleich(2), 2, leer ? 150 : 270, leer ? 480 : 800, 0.25f, leer ? 0.4f : 0.55f, 1400, leer ? 1100 : schub ? 1100 : 2700, 2.6f); // jetski
        };
        // Fuss vom Gas: Beim Sportwagen und Töff patscht unverbranntes Benzin im Auspuff
        if (schub && (klasse.equals("sport") || klasse.equals("toeff"))) {
            float m = Synth.spitze(o);
            for (int j = 0; j < 3; j++) {
                int a = (int) (s.z() * o.length);
                Synth.Filter f = s.new Filter(500 + 500 * s.z(), 1.2f);
                for (int i = 0; i < s.sr / 14; i++) o[(a + i) % o.length] += f.band(s.w()) * m * 1.5f * Synth.exp(-i * 70f / s.sr) * Math.min(1, i / 12f);
            }
        }
        return s.rund(o, e);
    }

    /** Rotor eines Helis: schwere Blattschläge, darüber das Pfeifen der Turbine. */
    static float[] rotor(Synth s) {
        int n = s.sr * 12 / 11, schlaege = 12;
        float[] o = new float[n], r = new float[n];
        for (int i = 0; i < n; i++) r[i] = s.w();
        s.kreis(r, s.new Filter(170, 0.8f), 'b');
        float[] h = new float[n];
        for (int i = 0; i < n; i++) h[i] = s.w();
        s.kreis(h, s.new Filter(1300, 0.7f), 'b');
        for (int i = 0; i < n; i++) {
            float p = (i * (float) schlaege / n) % 1f, h1 = Math.min(1, p * 14) * Synth.exp(-p * 5.5f);
            double t = i / (double) n;
            o[i] = r[i] * 5 * h1 + Synth.sin(t * schlaege * 5) * h1 * 0.9f + h[i] * (0.25f + 0.8f * h1) + 0.07f * Synth.sin(t * 1180) + 0.05f * Synth.sin(t * 2371 + 0.02 * Synth.sin(t * 7)) + 0.12f * Synth.sin(t * schlaege * 9);
        }
        return s.rund(Synth.satt(o, 1.5f), 0.24f);
    }

    /** Propeller: Blattfrequenz mit vielen Obertönen und rauer Motor. */
    static float[] propeller(Synth s) {
        float[] o = motor(s, 1.2f, 2300, gleich(4), 4, 105, 320, 0.2f, 0.5f, 800, 1900, 2.6f);
        float m = Synth.spitze(o);
        int n = o.length, blatt = Math.round(76.7f * n / s.sr);
        for (int i = 0; i < n; i++) {
            float p = (i * (float) blatt / n) % 1f;
            o[i] = o[i] / m + (p < 0.3f ? Synth.sin(p / 0.6f) : 0) * 0.9f + s.w() * 0.05f;
        }
        s.kreis(o, s.new Filter(2600, 0.7f), 't');
        return s.rund(o, 0.24f);
    }

    /** Düse: breites Grollen, Zischen und zwei Verdichtertöne. */
    static float[] duese(Synth s) {
        Synth.Filter a = s.new Filter(260, 0.6f), b = s.new Filter(1900, 0.6f);
        float[] o = s.schleife(1.8f, 0.4f, (i, t) -> { float w = s.w(); return a.tief(w) * 2.4f + b.band(w) * 0.7f; });
        int n = o.length;
        for (int i = 0; i < n; i++) { double t = i / (double) n; o[i] += 0.16f * Synth.sin(t * 4300 + 0.3 * Synth.sin(t * 5)) + 0.09f * Synth.sin(t * 7450) ; }
        return s.rund(o, 0.22f);
    }

    /** Fliegende Untertasse: wabernder Doppelton mit leisem Flirren. */
    static float[] ufo(Synth s) {
        int n = s.sr * 2;
        float[] o = new float[n];
        for (int i = 0; i < n; i++) {
            double t = i / (double) n;
            float w = Synth.sin(t * 6);
            o[i] = Synth.sin(t * 300 + 0.25 * w) * (0.7f + 0.3f * w) + 0.5f * Synth.sin(t * 452 + 0.4 * Synth.sin(t * 10)) + 0.16f * Synth.sin(t * 1210) * (0.5f + 0.5f * Synth.sin(t * 22));
        }
        return s.rund(o, 0.16f);
    }

    // ---------- Räder ----------
    /** Rollgeräusch: asphalt, natur (Kies und Wiese), nass, wasser (Bugwelle). */
    static float[] rollen(Synth s, String art) {
        Synth.Filter a, b;
        float[] o;
        switch (art) {
            case "natur" -> {
                a = s.new Filter(420, 0.7f); b = s.new Filter(1700, 1.4f);
                float[] k = {0, 0};
                o = s.schleife(1.6f, 0.2f, (i, t) -> { if (s.z() < 0.006f) k[0] = s.z(0.3f, 1); k[0] *= 0.988f; float w = s.w(); return a.tief(w) * 1.2f + b.band(w) * k[0] * 2.6f; });
            }
            case "nass" -> { a = s.new Filter(3400, 0.6f); b = s.new Filter(700, 0.6f); o = s.schleife(1.5f, 0.3f, (i, t) -> { float w = s.w(); return a.band(w) + b.tief(w) * 0.35f; }); }
            case "wasser" -> {
                a = s.new Filter(900, 0.6f); b = s.new Filter(2800, 0.8f);
                float[] k = {0.5f, 0.5f};
                o = s.schleife(2f, 0.4f, (i, t) -> { if ((i & 1023) == 0) k[1] = s.z(0.3f, 1); k[0] += (k[1] - k[0]) * 0.002f; float w = s.w(); return a.tief(w) + b.band(w) * k[0]; });
            }
            default -> { a = s.new Filter(240, 0.8f); b = s.new Filter(850, 0.8f); o = s.schleife(1.5f, 0.3f, (i, t) -> { float w = s.w(); return a.tief(w) * 1.5f + b.band(w) * 0.8f; }); }
        }
        return s.rund(o, 0.16f);
    }

    /** Reifenquietschen: drei dicht liegende, zitternde Töne und etwas Rauschen. Auf losem Boden nur Scharren. */
    static float[] rutschen(Synth s, boolean lose) {
        if (lose) {
            Synth.Filter a = s.new Filter(650, 0.7f), b = s.new Filter(2400, 1);
            float[] k = {1};
            return s.rund(s.schleife(1.2f, 0.2f, (i, t) -> { if (s.z() < 0.01f) k[0] = s.z(0.5f, 1.4f); k[0] += (0.6f - k[0]) * 0.004f; float w = s.w(); return (a.band(w) + b.band(w) * 0.5f) * k[0]; }), 0.2f);
        }
        double[] p = new double[3];
        float[] f = {770, 925, 1130}, z = {0, 0, 0}, ziel = {0, 0, 0};
        Synth.Filter r = s.new Filter(2100, 1.5f);
        float[] o = s.schleife(1.3f, 0.12f, (i, t) -> {
            float x = 0;
            for (int j = 0; j < 3; j++) {
                if (i % 240 == j * 80) ziel[j] = s.w();
                z[j] += (ziel[j] - z[j]) * 0.012f;
                p[j] += f[j] * (1 + 0.035f * z[j]) / s.sr;
                float q = Synth.sin(p[j]);
                x += (q + 0.45f * Synth.sin(p[j] * 2) + 0.2f * Synth.sin(p[j] * 3)) * (0.6f + 0.4f * z[(j + 1) % 3]) / (1 + 0.4f * j);
            }
            return x + r.band(s.w()) * 0.9f;
        });
        return s.rund(Synth.satt(o, 1.2f), 0.18f);
    }

    /** Aufprall: stufe 0 leicht, 1 mittel, 2 schwer mit Glas und Nachscheppern. */
    static float[] aufprall(Synth s, int stufe) {
        float[] o = s.neu(stufe == 0 ? 0.35f : stufe == 1 ? 0.75f : 1.35f);
        s.bumm(o, 0, 120, stufe == 0 ? 75 : 48, stufe == 0 ? 26 : 13 - 3 * stufe, 1);
        s.stoss(o, 0, stufe == 0 ? 0.12f : 0.4f, 2600 + 900 * stufe, 350, 0.8f, stufe == 0 ? 34 : 13, 1.1f, 't');
        s.metall(o, 0.002f, s.z(210, 330), stufe == 0 ? 26 : 11, 0.5f);
        if (stufe > 0) {
            s.metall(o, s.z(0.02f, 0.05f), s.z(480, 700), 13, 0.4f);
            for (int i = 0; i < 4 + 4 * stufe; i++) { float t = s.z(0.05f, 0.25f + 0.35f * stufe); s.metall(o, t, s.z(500, 1500), 34, 0.32f * (1 - t)); s.stoss(o, t, 0.04f, 2500, 900, 1, 80, 0.4f, 'b'); }
        }
        if (stufe == 2) scherben(s, o, 0.06f, 22, 0.35f);
        s.hall(o, 0.3f, 0.5f, 0.12f, 0.5f);
        return s.fertig(Synth.satt(o, 1.5f), 0.6f + 0.15f * stufe);
    }
    static void scherben(Synth s, float[] o, float t0, int zahl, float laut) {
        float ende = o.length / (float) s.sr - 0.08f;
        for (int i = 0; i < zahl; i++) { float t = t0 + s.z() * s.z() * (ende - t0); float f = s.z(2300, 6800); s.ton(o, t, 0.07f, f, f * 0.99f, 9, 55, laut * s.z(0.3f, 1)); s.ton(o, t, 0.05f, f * 1.47f, f * 1.47f, 9, 80, laut * 0.4f); }
    }

    // ---------- Kleinteile ----------
    static float[] hupe(Synth s, String art) {
        float[] f; float len = 0.5f, hell = 2600;
        switch (art) {
            case "klein" -> f = new float[]{466, 554};
            case "sport" -> { f = new float[]{440, 554, 659}; hell = 3400; }
            case "laster" -> { f = new float[]{147, 185, 220}; len = 0.95f; hell = 1700; }
            case "toeff" -> { f = new float[]{587}; hell = 3800; len = 0.35f; }
            case "roller" -> { f = new float[]{740, 755}; hell = 3000; len = 0.3f; }
            case "boot" -> { f = new float[]{196, 247}; len = 0.9f; hell = 1300; }
            default -> f = new float[]{392, 494}; // limo
        }
        float[] o = s.neu(len);
        for (float g : f) { double p = s.z(); for (int i = 0; i < o.length; i++) { p += g / s.sr; float x = 0; for (int h = 1; h <= 9 && h * g < s.sr * 0.42f; h++) x += Synth.sin(p * h) / (h * 0.8f + 0.2f) * ((h & 1) == 1 ? 1 : 0.55f); o[i] += x; } }
        for (int i = 0; i < o.length; i++) { float t = i / (float) s.sr; o[i] *= Math.min(1, t / 0.018f) * Math.min(1, (len - t) / 0.06f); }
        s.tiefpass(o, hell);
        return s.fertig(Synth.satt(o, 1.4f), 0.62f);
    }

    /** Autotür: Falle, dumpfer Schlag, etwas Blech. Lastwagen schwerer, beim Töff nur der Ständer. */
    static float[] tuer(Synth s, String art) {
        float[] o = s.neu(0.42f);
        if (art.equals("toeff")) { s.klick(o, 0, 900, 0.8f); s.klick(o, 0.11f, 620, 1); s.metall(o, 0.11f, 380, 22, 0.5f); return s.fertig(o, 0.5f); }
        boolean l = art.equals("laster");
        s.klick(o, 0, 1500, 0.35f);
        s.bumm(o, 0.07f, l ? 95 : 130, l ? 48 : 68, l ? 17 : 24, 1);
        s.stoss(o, 0.07f, 0.16f, 1300, 260, 0.7f, 30, 1.1f, 't');
        s.metall(o, 0.075f, l ? 170 : 260, 30, 0.2f);
        s.klick(o, 0.085f, 1100, 0.3f);
        return s.fertig(o, 0.62f);
    }

    /** Anlasser dreht, dann springt der Motor an. */
    static float[] anlassen(Synth s, String art) {
        boolean l = art.equals("laster"), t2 = art.equals("toeff");
        float kurbel = l ? 0.75f : t2 ? 0.35f : 0.5f, hz = l ? 6.5f : t2 ? 13 : 9.5f;
        float[] o = s.neu(kurbel + 0.75f);
        int n = (int) (kurbel * s.sr);
        double p = 0;
        Synth.Filter f = s.new Filter(l ? 900 : 1500, 1.2f);
        for (int i = 0; i < n; i++) {
            float t = i / (float) s.sr, last = 0.6f + 0.4f * Synth.sin(t * hz);
            p += (l ? 210 : t2 ? 470 : 330) * (0.8f + 0.2f * last) / s.sr;
            float heul = (Synth.sin(p) + 0.6f * Synth.sin(p * 2) + 0.4f * Synth.sin(p * 5)) * 0.35f;
            o[i] = (heul + f.band(s.w()) * 0.9f) * (1.4f - last) * Math.min(1, t * 60) * Math.min(1, (n - i) / 200f);
        }
        float g = l ? 62 : t2 ? 145 : 100;
        double q = 0;
        Synth.Filter a = s.new Filter(l ? 700 : 1300, 0.7f);
        for (int i = n - s.sr / 40; i < o.length; i++) {
            float t = (i - n) / (float) s.sr + 0.025f;
            q += g * (0.55f + 1.25f * Synth.exp(-Math.abs(t - 0.16f) * 7)) / s.sr;
            float z = (float) (q % 1);
            o[i] += a.tief(Synth.exp(-z * 6) * 2 - 0.5f + s.w() * 0.7f * Synth.exp(-z * 5)) * Math.min(1, t * 18) * Synth.exp(-t * 2.6f) * 1.3f;
        }
        return s.fertig(Synth.satt(o, 1.4f), 0.58f);
    }

    /** Druckluftbremse der Lastwagen. */
    static float[] druckluft(Synth s) { float[] o = s.neu(0.7f); s.stoss(o, 0, 0.12f, 2500, 5200, 0.9f, 4, 0.7f, 'b'); s.stoss(o, 0.1f, 0.58f, 5200, 2300, 0.7f, 6.5f, 1.2f, 'b'); return s.fertig(o, 0.45f); }
    static float[] bremsen(Synth s) {
        float[] o = s.neu(0.5f); double p = 0; Synth.Filter f = s.new Filter(2600, 3);
        for (int i = 0; i < o.length; i++) { float t = i / (float) s.sr; p += (2350 - 260 * t + 25 * Synth.sin(t * 31)) / s.sr; o[i] = (Synth.sin(p) * 0.6f + Synth.sin(p * 2) * 0.15f + f.band(s.w()) * 0.4f) * Math.min(1, t * 9) * Math.min(1, (0.5f - t) * 7); }
        return s.fertig(o, 0.32f);
    }
    static float[] schalten(Synth s) { float[] o = s.neu(0.12f); s.klick(o, 0, 420, 0.7f); s.klick(o, 0.045f, 640, 0.5f); s.stoss(o, 0, 0.1f, 900, 300, 0.8f, 40, 0.5f, 'b'); return s.fertig(o, 0.35f); }
    static float[] nitro(Synth s) { float[] o = s.neu(1.3f); s.stoss(o, 0, 1.3f, 700, 4600, 0.8f, 1.6f, 1, 'b'); s.stoss(o, 0, 0.9f, 260, 120, 0.7f, 3, 1.3f, 't'); s.ton(o, 0, 1.1f, 500, 1500, 2.5f, 2.2f, 0.14f); return s.fertig(o, 0.6f); }

    /** Zweiklanghorn wie bei uns, vier Töne pro Schleife. */
    static float[] sirene(Synth s) {
        int seg = (int) (0.55f * s.sr), n = seg * 4;
        float[] o = new float[n];
        int[] zyklen = {Math.round(435 * 0.55f), Math.round(580 * 0.55f)};
        double p = 0;
        for (int i = 0; i < n; i++) { p += zyklen[i / seg % 2] / (double) seg; float x = 0; for (int h = 1; h < 8; h++) x += Synth.sin(p * h) / h * ((h & 1) == 1 ? 1 : 0.4f); o[i] = x; }
        s.kreis(o, s.new Filter(2300, 0.8f), 't');
        return s.rund(o, 0.2f);
    }
}
