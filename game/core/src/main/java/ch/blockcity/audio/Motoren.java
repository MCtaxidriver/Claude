package ch.blockcity.audio;

/** Motoren, Räder, Rotoren: alle Klänge rund um Fahrzeuge. */
final class Motoren {
    private Motoren() {}

    /**
     * Bauplan eines Motors. Jede Zündung ist ein Druckstoss, der durch ein Auspuffrohr läuft und am offenen Ende
     * zurückgeworfen wird. So entsteht der Klang aus Zündfolge und Rohrlänge und nicht aus gefiltertem Rauschen.
     */
    private record Bau(float[] zuend, int[] bank, int takte, float rohr1, float rohr2, float echo, float ungleich, float saug, float hell, float druck, float nagel, float luft, float klar) {}
    private static float[] gleich(int n) { float[] f = new float[n]; for (int i = 0; i < n; i++) f[i] = i / (float) n; return f; }
    private static int[] wechsel(int n) { int[] f = new int[n]; for (int i = 0; i < n; i++) f[i] = i & 1; return f; }
    private static int[] eine(int n) { return new int[n]; }

    private static Bau bau(String k) {
        return switch (k) {
            //                      Zündfolge    Bänke            Takte Rohr m      Echo  ungl. saug hell  druck nagel luft
            case "drei" -> new Bau(gleich(3), eine(3), 4, 1.5f, 0.62f, 0.62f, 0.34f, 210, 1500, 1.5f, 0, 0.05f, 0.75f);
            case "vier" -> new Bau(gleich(4), eine(4), 4, 2.1f, 0.8f, 0.55f, 0.24f, 160, 1150, 1.3f, 0, 0.04f, 0.6f);
            case "diesel" -> new Bau(gleich(4), eine(4), 4, 2.6f, 1.1f, 0.5f, 0.3f, 110, 800, 1.5f, 0.55f, 0.05f, 0.6f);
            case "sechs" -> new Bau(gleich(6), new int[]{0, 0, 0, 1, 1, 1}, 4, 1.7f, 1.35f, 0.66f, 0.16f, 240, 1900, 1.8f, 0, 0.05f, 0.95f);
            case "boxer" -> new Bau(new float[]{0, 0.17f, 0.333f, 0.5f, 0.67f, 0.833f}, wechsel(6), 4, 1.25f, 0.88f, 0.7f, 0.3f, 330, 2600, 2.6f, 0.05f, 0.07f, 1.15f);
            // Kreuzwelle: Jede Bank zündet ungleich, das gibt das Blubbern
            case "v8" -> new Bau(gleich(8), new int[]{0, 1, 1, 0, 1, 0, 0, 1}, 4, 2.3f, 1.9f, 0.7f, 0.3f, 130, 1500, 2.2f, 0, 0.05f, 0.85f);
            case "renn" -> new Bau(gleich(8), wechsel(8), 4, 0.95f, 0.78f, 0.72f, 0.2f, 420, 3400, 3f, 0, 0.07f, 1.5f);
            case "v10" -> new Bau(new float[]{0, 0.1f, 0.2f, 0.3f, 0.4f, 0.5f, 0.6f, 0.7f, 0.8f, 0.9f}, wechsel(10), 4, 0.8f, 0.62f, 0.74f, 0.22f, 520, 4200, 3.4f, 0, 0.07f, 1.7f);
            case "zwoelf" -> new Bau(gleich(12), new int[]{0, 1, 0, 1, 0, 1, 0, 1, 0, 1, 0, 1}, 4, 2f, 1.6f, 0.5f, 0.12f, 180, 1050, 1.1f, 0, 0.03f, 0.45f);
            case "laster" -> new Bau(gleich(6), eine(6), 4, 3.4f, 1.5f, 0.55f, 0.26f, 80, 720, 2f, 0.5f, 0.07f, 0.45f);
            case "zwei" -> new Bau(new float[]{0, 0.4375f}, new int[]{0, 1}, 4, 1.1f, 0.85f, 0.66f, 0.16f, 190, 2100, 2.6f, 0.06f, 0.06f, 1.05f); // V2, der stolpert
            case "toeff" -> new Bau(gleich(4), eine(4), 4, 0.72f, 0.4f, 0.7f, 0.22f, 480, 4300, 2.8f, 0, 0.06f, 2.1f);
            case "roller" -> new Bau(new float[]{0}, eine(1), 2, 0.55f, 0.3f, 0.6f, 0.1f, 520, 2500, 2f, 0, 0.1f, 1.7f);
            case "boot" -> new Bau(gleich(8), new int[]{0, 1, 1, 0, 1, 0, 0, 1}, 4, 2f, 1.3f, 0.5f, 0.34f, 110, 900, 1.8f, 0, 0.14f, 0.6f);
            default -> new Bau(gleich(2), eine(2), 2, 0.9f, 0.5f, 0.6f, 0.2f, 620, 1700, 2.2f, 0, 0.3f, 1.2f); // jetski
        };
    }

    /** Druckwelle im Rohr: Am offenen Ende kommt sie umgekehrt und etwas dumpfer zurück. Dreimal im Kreis, dann ist die Schleife eingeschwungen. */
    private static float[] rohr(Synth s, float[] e, float meter, float echo) {
        int n = e.length; float weg = 2 * meter / 480 * s.sr, lp = 0;
        int d = (int) weg; float r = weg - d;
        float[] y = new float[n];
        for (int k = 0; k < 3; k++) for (int i = 0; i < n; i++) {
            float z = y[Math.floorMod(i - d, n)] * (1 - r) + y[Math.floorMod(i - d - 1, n)] * r;
            lp += (z - lp) * 0.55f;
            y[i] = e[i] - echo * lp;
        }
        return y;
    }

    /** Leerlauf, Drehzahl der mittleren und der hohen Aufnahme. */
    static float[] drehzahlen(String k) {
        return switch (k) {
            case "drei" -> new float[]{880, 2700, 4600}; case "vier" -> new float[]{780, 2500, 4300}; case "diesel" -> new float[]{800, 1900, 3200};
            case "sechs" -> new float[]{720, 2700, 5000}; case "boxer" -> new float[]{820, 3200, 6000}; case "v8" -> new float[]{640, 2100, 4000};
            case "renn" -> new float[]{900, 3800, 6900}; case "v10" -> new float[]{980, 4200, 7600}; case "zwoelf" -> new float[]{620, 2200, 4200};
            case "laster" -> new float[]{560, 1050, 1750}; case "zwei" -> new float[]{950, 2600, 4600}; case "toeff" -> new float[]{1300, 5200, 9200};
            case "roller" -> new float[]{1700, 4200, 6600}; case "boot" -> new float[]{680, 2000, 3600}; default -> new float[]{1200, 3900, 6400};
        };
    }

    /** zustand: leer (Leerlauf), last (Gas), hoch (Gas bei hoher Drehzahl), schub (Fuss vom Gas). */
    static float[] motor(Synth s, String klasse, String zustand) {
        if (klasse.equals("elektro")) return strom(s, zustand);
        boolean leer = zustand.equals("leer"), schub = zustand.equals("schub"), hoch = zustand.equals("hoch");
        return s.rund(motor(s, bau(klasse), drehzahlen(klasse)[leer ? 0 : hoch ? 2 : 1], leer, schub, hoch), leer ? 0.2f : schub ? 0.15f : 0.22f);
    }
    private static float[] motor(Synth s, Bau b, float drehzahl, boolean leer, boolean schub, boolean hoch) {
        double spiel = s.sr * 60.0 * b.takte / 2 / drehzahl; // Samples pro Arbeitsspiel
        int k = (int) Math.max(1, Math.round((leer ? 1.6 : 1.25) * s.sr / spiel)), n = (int) Math.round(k * spiel), z = b.zuend.length;
        spiel = n / (double) k;
        float[][] stoss = new float[2][n]; float[] luft = new float[n], saug = new float[n], nagel = new float[n];
        float[] kraft = new float[z];
        for (int j = 0; j < z; j++) kraft[j] = 1 + b.ungleich * s.z(-1, 1); // kein Zylinder ist wie der andere, das hört man als Grollen
        float breit = (float) Math.min(0.2 * spiel * Math.min(1, 5f / z + 0.35f), 0.0085 * s.sr), wackel = leer ? 0.05f : 0.02f;
        for (int c = 0; c < k; c++) for (int j = 0; j < z; j++) {
            double p = (c + b.zuend[j]) * spiel + s.w() * spiel * (leer ? 0.0035 : 0.0012);
            int a = (int) Math.floor(p); float rest = (float) (p - a), amp = kraft[j] * (1 + wackel * s.w()), zisch = 0;
            float[] e = stoss[b.bank[j]];
            for (int i = 0; i < breit; i++) {
                float x = (i + 1 - rest) / breit, q = x < 0.16f ? x / 0.16f : (1 - x) / 0.84f;
                q = Math.max(0, q); q *= x < 0.16f ? (2 - q) : q;
                int m = Math.floorMod(a + i, n);
                e[m] += q * amp; zisch += (s.w() - zisch) * 0.5f; luft[m] += zisch * q * amp;
            }
            // Ansaugen: weicher Zug eine halbe Zündung später
            int sa = a + (int) (spiel / z * 0.5), sn = (int) Math.min(spiel * 0.22, 0.012 * s.sr);
            for (int i = 0; i < sn; i++) saug[Math.floorMod(sa + i, n)] -= Synth.sin(0.5 * i / sn) * kraft[(j + 1) % z];
            if (b.nagel > 0) { // Diesel: harte Verbrennung klopft am Block
                float tk = b.takte == 4 && z == 6 && b.rohr1 > 3 ? 0.52f : 1, h = b.nagel * (0.7f + 0.6f * s.z()) * (leer ? 1.5f : 1);
                for (int i = 0; i < s.sr / 60; i++) { float t = i / (float) s.sr; nagel[Math.floorMod(a + i, n)] += h * Synth.exp(-t * 420) * (Synth.sin(t * 930 * tk) + 0.7f * Synth.sin(t * 1720 * tk) + 0.4f * Synth.sin(t * 2660 * tk)); }
            }
        }
        float[] r1 = rohr(s, stoss[0], b.rohr1, b.echo), r2 = rohr(s, z > 1 && b.bank[z / 2] + b.bank[1] > 0 ? stoss[1] : stoss[0], b.rohr2, b.echo);
        s.kreis(saug, s.new Filter(b.saug, 2.2f), 'b');
        s.kreis(luft, s.new Filter(Math.min(2400, b.hell), 0.7f), 'b');
        float m1 = Synth.effektiv(r1) + 1e-6f, m2 = Synth.effektiv(r2) + 1e-6f, ms = Synth.effektiv(saug) + 1e-6f, ml = Synth.effektiv(luft) + 1e-6f;
        float zug = leer ? 0.15f : schub ? 0.1f : hoch ? 0.75f : 0.5f;
        float[] o = new float[n];
        for (int i = 0; i < n; i++) o[i] = r1[i] / m1 + r2[i] / m2 * 0.7f + saug[i] / ms * zug + luft[i] / ml * b.luft * (schub ? 0.5f : 1);
        Synth.ohneGleich(o);
        s.kreis(o, s.new Filter(42, 0.7f), 'h');
        Synth.satt(o, leer ? 1 : schub ? 0.8f : b.druck);
        float hell = b.hell * (leer ? 0.55f : schub ? 0.42f : hoch ? 1.15f : 0.85f);
        s.kreis(o, s.new Filter(hell, 0.7f), 't');
        float mo = Synth.effektiv(o);
        if (b.nagel > 0) for (int i = 0; i < n; i++) o[i] += nagel[i] * mo * (schub ? 0.4f : z == 6 ? 0.8f : 1.2f);
        // Bauch: eine Oktave Fülle unten, damit es auf dem Handy nicht dünn wird
        float[] tief = o.clone(), oben = o.clone();
        s.kreis(tief, s.new Filter(150, 0.9f), 'b');
        // Mitten: Ein Handylautsprecher gibt unter 300 Hz kaum etwas wieder, die Obertöne müssen den Motor tragen
        s.kreis(oben, s.new Filter(340, 0.8f), 'h');
        float hub = b.klar * (leer ? 0.55f : schub ? 0.4f : hoch ? 1.15f : 1) * Synth.effektiv(o) / Synth.effektiv(oben);
        for (int i = 0; i < n; i++) o[i] += tief[i] * 0.6f + oben[i] * hub;
        if (schub && b.druck > 2.4f) { // Fuss vom Gas: unverbranntes Benzin patscht im Auspuff
            float m = Synth.spitze(o);
            for (int j = 0; j < 4; j++) {
                int a = (int) (s.z() * n); Synth.Filter f = s.new Filter(200 + 260 * s.z(), 1.8f);
                for (int i = 0; i < s.sr / 12; i++) o[(a + i) % n] += f.band(s.w()) * m * 1.1f * Synth.exp(-i * 60f / s.sr) * Math.min(1, i / 12f);
            }
        }
        return o;
    }

    /** Elektromotor: singende Ordnungen und ein leiser Umrichter, kein Auspuff. */
    private static float[] strom(Synth s, String zustand) {
        boolean leer = zustand.equals("leer"), hoch = zustand.equals("hoch"), schub = zustand.equals("schub");
        int n = (int) (1.5f * s.sr), g = Math.round((hoch ? 330 : 190) * 1.5f);
        float[] o = new float[n];
        if (leer) { for (int i = 0; i < n; i++) { double t = i / (double) n; o[i] = Synth.sin(t * 150) + 0.5f * Synth.sin(t * 300) + 0.12f * Synth.sin(t * 900); } return s.rund(o, 0.08f); }
        for (int i = 0; i < n; i++) {
            double t = i / (double) n, w = 0.04 * Synth.sin(t * 9);
            o[i] = Synth.sin(t * g) + 0.55f * Synth.sin(t * g * 2 + w) + (schub ? 0.15f : 0.3f) * Synth.sin(t * g * 3) + (schub ? 0.04f : 0.16f) * Synth.sin(t * g * 5 + 0.3 * Synth.sin(t * 14)) + (schub ? 0 : 0.05f) * Synth.sin(t * g * 8);
        }
        return s.rund(o, schub ? 0.09f : 0.12f);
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
        float[] o = motor(s, new Bau(gleich(4), eine(4), 4, 1.1f, 0.7f, 0.6f, 0.3f, 180, 1900, 2.6f, 0, 0.15f, 1), 2300, false, false, false);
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
    /**
     * Rollgeräusch. Asphalt und Nässe rauschen dumpf und leise. Auf losem Boden entsteht der Klang aus einzelnen
     * Körnern: Kies knirscht Stein für Stein, Gras streift, Sand rieselt. Vorher war das ein breites Rauschen und klang nach Staubsauger.
     */
    static float[] rollen(Synth s, String art) {
        Synth.Filter a, b;
        float[] o;
        switch (art) {
            case "kies" -> {
                o = new float[(int) (2.2f * s.sr)];
                koerner(s, o, 120, 520, 2300, 200, 1f, 3.6f);
                koerner(s, o, 45, 320, 900, 130, 1.5f, 2.2f);
                grollen(s, o, 85, 1.3f);
            }
            case "gras" -> {
                o = new float[(int) (2.2f * s.sr)];
                koerner(s, o, 55, 380, 1100, 42, 0.36f, 1.2f);
                koerner(s, o, 26, 180, 420, 60, 1.3f, 1.4f);
                grollen(s, o, 75, 1.8f);
            }
            case "sand" -> {
                o = new float[(int) (2.2f * s.sr)];
                koerner(s, o, 200, 380, 1200, 190, 0.4f, 1.4f);
                grollen(s, o, 100, 1.5f);
            }
            case "nass" -> { a = s.new Filter(2600, 0.6f); b = s.new Filter(160, 0.8f); float[] k = {0.6f, 0.6f}; o = s.schleife(1.9f, 0.3f, (i, t) -> { if ((i & 1023) == 0) k[1] = s.z(0.45f, 1); k[0] += (k[1] - k[0]) * 0.003f; float w = s.w(); return a.band(w) * 0.5f * k[0] + b.tief(w) * 3f; }); }
            case "wasser" -> {
                a = s.new Filter(520, 0.6f); b = s.new Filter(1900, 0.8f);
                float[] k = {0.5f, 0.5f};
                o = s.schleife(2f, 0.4f, (i, t) -> { if ((i & 1023) == 0) k[1] = s.z(0.2f, 1); k[0] += (k[1] - k[0]) * 0.002f; float w = s.w(); return a.tief(w) * (0.6f + 0.6f * k[0]) + b.band(w) * k[0] * 0.5f; });
            }
            case "wind" -> { // Fahrtwind: tief und wogend
                a = s.new Filter(330, 0.7f); float[] k = {0.6f, 0.6f};
                o = s.schleife(2.4f, 0.4f, (i, t) -> { if ((i & 2047) == 0) k[1] = s.z(0.4f, 1); k[0] += (k[1] - k[0]) * 0.0015f; if ((i & 63) == 0) a.stell(240 + 220 * k[0], 0.8f); return a.tief(s.w()) * k[0]; });
            }
            default -> { a = s.new Filter(95, 0.9f); b = s.new Filter(300, 1.1f); o = s.schleife(1.9f, 0.3f, (i, t) -> { float w = s.w(); return a.tief(w) * 3.4f + b.band(w) * 0.55f; }); }
        }
        return s.rund(o, 0.16f);
    }
    /** Viele kurze Einzelstösse pro Sekunde, jeder mit eigener Höhe und Stärke. Über die Naht hinweg im Kreis gelegt. */
    private static void koerner(Synth s, float[] o, int proSek, float f0, float f1, float ab, float laut, float q) {
        int zahl = (int) (proSek * o.length / (float) s.sr), len = (int) (5 / ab * s.sr);
        for (int k = 0; k < zahl; k++) {
            int a = (int) (s.z() * o.length); float l = s.z(); l = laut * (0.15f + 0.85f * l * l * l);
            Synth.Filter f = s.new Filter(s.z(f0, f1), q);
            for (int i = 0; i < len; i++) o[(a + i) % o.length] += f.band(s.w()) * l * Synth.exp(-i * ab / s.sr) * Math.min(1, i / 6f);
        }
    }
    private static void grollen(Synth s, float[] o, float hz, float laut) {
        float[] r = new float[o.length];
        for (int i = 0; i < r.length; i++) r[i] = s.w();
        s.kreis(r, s.new Filter(hz, 1.1f), 'b');
        float a = Synth.effektiv(o) / Synth.effektiv(r) * laut;
        for (int i = 0; i < o.length; i++) { float w = 0.55f + 0.45f * Synth.wiege(i, o.length, 7, 0) * Synth.wiege(i, o.length, 11, 0.3f); o[i] += r[i] * a * w; }
    }
    /** Ein Rad schlägt in ein Loch: dumpfer Stoss aus dem Fahrwerk, etwas Klappern. */
    static float[] holper(Synth s, int v) {
        float[] o = s.neu(0.34f);
        float f = s.z(78, 104);
        s.bumm(o, 0, f * 1.5f, f * 0.7f, 17, 1);
        s.bumm(o, 0.05f + 0.02f * s.z(), f * 1.2f, f * 0.62f, 21, 0.5f);
        s.stoss(o, 0, 0.09f, 620, 210, 0.9f, 42, 0.55f, 't');
        if (v > 0) s.metall(o, 0.012f, s.z(300, 460), 48, 0.09f);
        return s.fertig(o, 0.5f);
    }
    /** Ein Stein klackt gegen den Unterboden. */
    static float[] stein(Synth s) {
        float[] o = s.neu(0.12f);
        s.metall(o, 0, s.z(640, 1150), 75, 0.5f);
        s.stoss(o, 0, 0.02f, 2600, 1500, 1.4f, 260, 0.7f, 'b');
        return s.fertig(o, 0.32f);
    }
    /** Überdruck vom Turbolader beim Schalten. */
    static float[] turbo(Synth s) {
        float[] o = s.neu(0.42f);
        s.stoss(o, 0, 0.4f, 2700, 1200, 1.6f, 9, 1, 'b');
        s.ton(o, 0, 0.3f, 2300, 900, 7, 12, 0.12f);
        return s.fertig(o, 0.3f);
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
