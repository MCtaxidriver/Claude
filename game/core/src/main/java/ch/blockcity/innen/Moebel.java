package ch.blockcity.innen;

import ch.blockcity.innen.Ding.Art;

/** Dritte Möbelsammlung, nur für Wohnungen. Alle Stücke nehmen ihre Farben vom Einrichtungsstil. */
class Moebel extends Einrichtungen {
    Stil s = Stil.MODERN;
    /** Hauptfarbe der Polster in dieser Wohnung. */
    int polster = 0x8a9098;
    /** Schon belegte Stellen an den Wänden dieses Zimmers: Seite, von, bis. */
    final com.badlogic.gdx.utils.Array<float[]> behang = new com.badlogic.gdx.utils.Array<>();

    Moebel(Raum r) { super(r); }

    int stoff() { return s.stoff[z.nextInt(s.stoff.length)]; }
    int deko() { return s.deko[z.nextInt(s.deko.length)]; }
    float zufall(float a, float b) { return a + z.nextFloat() * (b - a); }

    /** Wandplatz für hohe Möbel, nicht vor einem Fenster. */
    boolean hoheWand(float w, float tief, float frei, int seiten) {
        hohesStueck = true;
        boolean ok = wand(w, tief, frei, seiten);
        hohesStueck = false;
        return ok;
    }
    /** Möglichst genau gegenüber dem letzten Möbel, zum Beispiel der Fernseher gegenüber dem Sofa. */
    boolean gegenueber(int alt, float u, float v, float w, float tief, float frei) {
        int n = alt ^ 1;
        for (int i = 0; i < 9; i++) {
            float o = (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * 0.25f, m = (n < 2 ? u : v) + o;
            if (m - w / 2 < (n < 2 ? zu0 : zv0) || m + w / 2 > (n < 2 ? zu1 : zv1)) continue;
            dreh = n; pu = n < 2 ? m : n == 2 ? zu0 : zu1; pv = n == 0 ? zv1 : n == 1 ? zv0 : m;
            if (!vorLuecke(n, m - w / 2, m + w / 2) && rechteck(w, tief, frei)) return true;
        }
        return false;
    }
    /** Freie Stelle an der Wand zum Aufhängen. Danach zeichne ich mit q von der Wand weg. */
    boolean haengen(float w) {
        for (int k = 0; k < 10; k++) {
            int seite = z.nextInt(4);
            float lo = (seite < 2 ? zu0 : zv0) + w / 2 + 0.15f, hi = (seite < 2 ? zu1 : zv1) - w / 2 - 0.15f;
            if (hi <= lo) continue;
            float m = zufall(lo, hi);
            if (vorFenster(seite, m - w / 2 - 0.2f, m + w / 2 + 0.2f) || belegtBehang(seite, m - w / 2, m + w / 2)) continue;
            behang.add(new float[]{seite, m - w / 2 - 0.12f, m + w / 2 + 0.12f});
            dreh = seite; pu = seite < 2 ? m : seite == 2 ? zu0 : zu1; pv = seite == 0 ? zv1 : seite == 1 ? zv0 : m;
            return true;
        }
        return false;
    }
    private boolean belegtBehang(int seite, float a, float b) {
        for (float[] f : behang) if (f[0] == seite && a < f[2] && b > f[1]) return true;
        return false;
    }
    /** Die Wand hinter dem zuletzt gestellten Möbel gilt als belegt. */
    void wandBelegen(float w) { float m = dreh < 2 ? pu : pv; behang.add(new float[]{dreh, m - w / 2 - 0.05f, m + w / 2 + 0.05f}); }

    void beine(float a, float w, float b0, float b1, float y, int f) {
        for (int i = -1; i <= 1; i += 2) { q(a + i * (w / 2 - 0.05f), 0.06f, b0, b0 + 0.06f, 0.07f, y, f); q(a + i * (w / 2 - 0.05f), 0.06f, b1 - 0.06f, b1, 0.07f, y, f); }
    }

    // ---------- Stube ----------
    void vorleger(float w, float b0, float b1) {
        int f = s == Stil.CHALET ? 0xe8dcc8 : deko(), g = stoff();
        q(0, w, b0, b1, 0.074f, 0.088f, f);
        if (s == Stil.OMA || s == Stil.ALTBAU || s == Stil.LUXUS) { q(0, w - 0.3f, b0 + 0.15f, b1 - 0.15f, 0.088f, 0.093f, g); q(0, w - 0.7f, b0 + 0.35f, b1 - 0.35f, 0.093f, 0.098f, heller(f, 0.9f)); q(0, w * 0.3f, (b0 + b1) / 2 - 0.25f, (b0 + b1) / 2 + 0.25f, 0.098f, 0.102f, g); }
        else if (s == Stil.SIEBZIGER || s == Stil.POP) for (int i = 0; i < 3; i++) q(0, w * (0.8f - i * 0.25f), b0 + (b1 - b0) * (0.1f + i * 0.125f), b1 - (b1 - b0) * (0.1f + i * 0.125f), 0.088f + i * 0.005f, 0.093f + i * 0.005f, s.deko[i % s.deko.length]);
        else for (float a = -w / 2 + 0.2f; a < w / 2 - 0.15f; a += 0.45f) q(a, 0.16f, b0, b1, 0.088f, 0.093f, g);
    }
    /** Sofa an der Wand mit Tisch davor. Je nach Stil Ecksofa, Zweisitzer, Paletten oder Sitzsäcke. */
    boolean sitzgruppe(boolean leute) {
        boolean ecke = zu1 - zu0 > 4.2f && zv1 - zv0 > 4.2f && (s == Stil.MODERN || s == Stil.LUXUS || s == Stil.DSCHUNGEL || s == Stil.GAMER || s == Stil.INDUSTRIE) && mal(0.75f);
        float w = ecke ? 2.9f : zu1 - zu0 > 3.6f ? 2.3f : 1.7f;
        if (!wand(w, 2.35f, 0.45f, ALLE) && !wand(w = 1.7f, 1.9f, 0.4f, ALLE)) return false;
        int f = polster, g = heller(f, 1.14f), alt = dreh; float au = pu, av = pv;
        wandBelegen(0); vorleger(w + 0.3f, 0.75f, 2.4f);
        if (s == Stil.STUDENT || s == Stil.UMZUG && mal(0.4f)) { // Palettensofa
            for (int i = 0; i < 2; i++) { q(0, w, 0.05f, 0.95f, 0.07f + i * 0.15f, 0.17f + i * 0.15f, 0xc09a60); q(0, w - 0.1f, 0.1f, 0.94f, 0.17f + i * 0.15f, 0.22f + i * 0.15f, 0x7a5c38); }
            q(0, w - 0.05f, 0.08f, 0.92f, 0.37f, 0.52f, f); q(-w / 4, w / 2 - 0.12f, 0.06f, 0.24f, 0.52f, 0.95f, g); q(w / 4, w / 2 - 0.12f, 0.06f, 0.24f, 0.52f, 0.9f, heller(f, 0.85f));
        } else if (s == Stil.OMA || s == Stil.ALTBAU) { // geschwungen, mit Holz und Deckchen
            q(0, w, 0.05f, 0.25f, 0.2f, 1.05f, f); q(0, w * 0.6f, 0.05f, 0.25f, 1.05f, 1.15f, f); q(0, w + 0.06f, 0.04f, 0.27f, 0.16f, 0.2f, s.holz); q(0, w - 0.3f, 0.25f, 0.9f, 0.22f, 0.5f, g);
            for (int i = -1; i <= 1; i += 2) { q(i * (w / 2 - 0.1f), 0.2f, 0.25f, 0.9f, 0.2f, 0.68f, f); q(i * (w / 2 - 0.1f), 0.22f, 0.25f, 0.92f, 0.68f, 0.72f, s.holz); q(i * w / 4, 0.4f, 0.24f, 0.27f, 0.75f, 1.02f, 0xf4efe2); }
            beine(0, w, 0.1f, 0.88f, 0.2f, s.holz);
        } else {
            boolean tief = s == Stil.LUXUS || s == Stil.MODERN || s == Stil.GAMER;
            q(0, w, 0.05f, 0.3f, 0.12f, tief ? 0.78f : 0.95f, f); q(0, w - 0.1f, 0.3f, 0.95f, 0.12f, 0.45f, g);
            for (int i = -1; i <= 1; i += 2) q(i * (w / 2 - 0.09f), 0.18f, 0.3f, 0.95f, 0.12f, tief ? 0.55f : 0.65f, f);
            int k = w > 2 ? 3 : 2; for (int i = 0; i < k; i++) q(-w / 2 + 0.2f + (i + 0.5f) * (w - 0.4f) / k, (w - 0.4f) / k - 0.04f, 0.3f, 0.93f, 0.45f, 0.5f, heller(f, 1.2f));
            if (s == Stil.SIEBZIGER) q(0, w + 0.05f, 0.03f, 0.97f, 0.1f, 0.14f, s.holz);
        }
        for (int i = 0; i < 2; i++) q(-w / 2 + 0.45f + i * (w - 0.9f), 0.4f, 0.32f, 0.46f, 0.5f, 0.84f, s.deko[(i + z.nextInt(3)) % s.deko.length]);
        fest(0, w, 0, 0.95f, 0.6f);
        if (ecke) { int e = mal(0.5f) ? 1 : -1; q(e * (w / 2 - 0.42f), 0.84f, 0.95f, 1.75f, 0.12f, 0.45f, g); q(e * (w / 2 - 0.42f), 0.74f, 0.95f, 1.7f, 0.45f, 0.5f, heller(f, 1.2f)); fest(e * (w / 2 - 0.42f), 0.84f, 0.95f, 1.75f, 0.5f); couchtisch(-e * 0.45f, 1.35f, 1f); }
        else couchtisch(0, w > 2 ? 1.5f : 1.3f, w > 2 ? 1.15f : 0.9f);
        if (leute && mal(0.55f)) { Raum.Platz p = figur(mal(0.5f) ? 0.4f : -0.4f, 0.72f, false); p.sitzt = true; }
        unterhaltung(alt, au, av);
        return true;
    }
    private void couchtisch(float a, float b, float w) {
        int h = s.holz;
        switch (s) {
            case LUXUS -> { q(a, w, b, b + 0.6f, 0.36f, 0.42f, 0xf0eee6); beine(a, w - 0.1f, b + 0.05f, b + 0.55f, 0.36f, 0xd0a848); }
            case SIEBZIGER, POP -> { q(a, w * 0.8f, b, b + 0.65f, 0.36f, 0.42f, s == Stil.POP ? 0xffffff : h); q(a, w * 0.94f, b + 0.12f, b + 0.53f, 0.362f, 0.418f, s == Stil.POP ? 0xffffff : h); q(a, 0.2f, b + 0.24f, b + 0.42f, 0.07f, 0.36f, s == Stil.POP ? 0xf0c030 : 0xe8e0d0); }
            case STUDENT, UMZUG -> { q(a, w * 0.7f, b, b + 0.5f, 0.07f, 0.42f, 0xd8432f); q(a, w * 0.6f, b - 0.01f, b + 0.51f, 0.16f, 0.32f, 0x9a2c20); }
            case CHALET -> { q(a, w * 0.75f, b, b + 0.6f, 0.07f, 0.4f, 0x9a6a3c); q(a, w * 0.65f, b + 0.06f, b + 0.54f, 0.4f, 0.405f, 0xd0a068); }
            case INDUSTRIE -> { q(a, w, b, b + 0.6f, 0.36f, 0.42f, h); q(a, w - 0.1f, b + 0.05f, b + 0.55f, 0.16f, 0.2f, h); beine(a, w, b, b + 0.6f, 0.36f, 0x18191b); }
            default -> { q(a, w, b, b + 0.55f, 0.36f, 0.42f, h); beine(a, w, b + 0.03f, b + 0.52f, 0.36f, heller(h, 0.75f)); }
        }
        // Was gerade auf dem Tisch liegt
        float y = 0.42f;
        switch (z.nextInt(5)) {
            case 0 -> { q(a - 0.15f, 0.3f, b + 0.15f, b + 0.38f, y, y + 0.03f, deko()); q(a - 0.13f, 0.28f, b + 0.16f, b + 0.36f, y + 0.03f, y + 0.055f, deko()); q(a + 0.25f, 0.09f, b + 0.2f, b + 0.29f, y, y + 0.1f, WEISS); }
            case 1 -> { q(a, 0.14f, b + 0.2f, b + 0.34f, y, y + 0.16f, deko()); q(a, 0.24f, b + 0.15f, b + 0.39f, y + 0.16f, y + 0.36f, 0x4f9a50); q(a + 0.03f, 0.12f, b + 0.2f, b + 0.32f, y + 0.34f, y + 0.42f, 0xe86080); }
            case 2 -> { q(a, 0.36f, b + 0.12f, b + 0.46f, y, y + 0.04f, 0xd8c8a0); q(a, 0.3f, b + 0.15f, b + 0.43f, y + 0.04f, y + 0.05f, 0xe0a040); q(a + 0.05f, 0.06f, b + 0.22f, b + 0.28f, y + 0.05f, y + 0.06f, 0xc03020); }
            case 3 -> { for (int i = 0; i < 3; i++) q(a - 0.22f + i * 0.18f, 0.07f, b + 0.15f + i % 2 * 0.12f, b + 0.22f + i % 2 * 0.12f, y, y + 0.2f, i == 1 ? 0x4a8a4a : 0x8a5a28); }
            default -> { q(a, 0.3f, b + 0.16f, b + 0.4f, y, y + 0.07f, WEISS); for (int i = 0; i < 3; i++) q(a - 0.08f + i * 0.08f, 0.09f, b + 0.22f + i % 2 * 0.07f, b + 0.31f + i % 2 * 0.07f, y + 0.07f, y + 0.14f, wahl(0xd83020, 0xe8a020, 0x60b040)); }
        }
        fest(a, w, b, b + 0.55f, 0.42f);
    }
    /** Was dem Sofa gegenüber steht: Fernseher, Cheminee, Ofen, Musikanlage oder gar nichts. */
    private void unterhaltung(int alt, float au, float av) {
        if (s == Stil.CHALET || (s == Stil.LUXUS || s == Stil.ALTBAU) && mal(0.6f)) { if (gegenueber(alt, au, av, 1.8f, 0.7f, 0.6f)) { kamin(); return; } }
        if (s == Stil.OMA && mal(0.6f) || s == Stil.CHALET) { if (gegenueber(alt, au, av, 1.1f, 0.9f, 0.6f)) { ofen(); return; } }
        if (s == Stil.UMZUG) { if (gegenueber(alt, au, av, 1.2f, 0.6f, 0.5f)) { q(0, 0.7f, 0.05f, 0.5f, 0.07f, 0.5f, 0xc09058); q(0, 0.6f, 0.08f, 0.46f, 0.5f, 0.95f, 0x2c2c30); q(0, 0.48f, 0.46f, 0.47f, 0.56f, 0.9f, 0x5a88a0, true); fest(0, 0.8f, 0, 0.5f, 0.95f); wandBelegen(0.8f); } return; }
        if (gegenueber(alt, au, av, 2f, 0.5f, 0.6f)) fernsehwand(); else if (wand(1.5f, 0.5f, 0.6f, ALLE)) fernsehwand();
    }
    private void fernsehwand() {
        wandBelegen(1.9f);
        int h = s.holz, bild = wahl(0x3a78c8, 0x48a878, 0xc86a3a, 0x9a4ab0);
        switch (s) {
            case OMA, SIEBZIGER, ALTBAU -> { // Röhrengerät auf Holzmöbel
                q(0, 1.5f, 0.05f, 0.45f, 0.2f, 0.62f, h); beine(0, 1.5f, 0.08f, 0.42f, 0.2f, heller(h, 0.7f)); q(-0.38f, 0.66f, 0.45f, 0.46f, 0.25f, 0.57f, heller(h, 1.15f)); q(0.38f, 0.66f, 0.45f, 0.46f, 0.25f, 0.57f, heller(h, 1.15f));
                q(-0.15f, 0.85f, 0.06f, 0.45f, 0.62f, 1.2f, heller(h, 0.85f)); q(-0.22f, 0.6f, 0.45f, 0.465f, 0.68f, 1.12f, bild, true); q(0.17f, 0.08f, 0.45f, 0.48f, 0.95f, 1.03f, 0xd8d0b8); q(0.17f, 0.08f, 0.45f, 0.48f, 0.8f, 0.88f, 0xd8d0b8);
                q(-0.3f, 0.02f, 0.2f, 0.22f, 1.2f, 1.6f, GRAU); q(0f, 0.02f, 0.2f, 0.22f, 1.2f, 1.55f, GRAU); q(0.52f, 0.2f, 0.15f, 0.35f, 0.62f, 0.9f, deko());
                fest(0, 1.5f, 0, 0.47f, 1.2f);
            }
            case GAMER -> {
                q(0, 2f, 0.05f, 0.45f, 0.07f, 0.45f, 0x18181e); q(0, 1.96f, 0.45f, 0.46f, 0.4f, 0.43f, 0xe040c0, true); q(0, 1.9f, 0, 0.05f, 0.7f, 1.8f, 0x101014); q(0, 1.8f, 0.05f, 0.06f, 0.75f, 1.75f, bild, true);
                for (int i = 0; i < 4; i++) q(-0.7f + i * 0.45f, 0.3f, 0.061f, 0.065f, 0.9f + i % 2 * 0.3f, 1.05f + i % 3 * 0.2f, deko(), true); for (int i = 0; i < 3; i++) q(-0.7f + i * 0.35f, 0.28f, 0.12f, 0.4f, 0.45f, 0.53f, i == 0 ? WEISS : 0x2a2a34);
                fest(0, 2f, 0, 0.47f, 0.6f);
            }
            case STUDENT -> { for (int i = 0; i < 3; i++) q(-0.55f + i * 0.55f, 0.5f, 0.05f, 0.45f, 0.07f, 0.42f, i == 1 ? 0x3a78c8 : 0xd8432f); q(0, 1.75f, 0.03f, 0.48f, 0.42f, 0.46f, 0xc09a60); q(0, 1.1f, 0.2f, 0.26f, 0.5f, 1.15f, 0x15171a); q(0, 1f, 0.26f, 0.27f, 0.55f, 1.1f, bild, true); q(-0.7f, 0.2f, 0.15f, 0.4f, 0.46f, 0.55f, 0x202024); fest(0, 1.75f, 0, 0.48f, 1.1f); }
            default -> {
                q(0, 1.95f, 0.04f, 0.42f, 0.22f, 0.52f, h); for (int i = 0; i < 3; i++) q(-0.64f + i * 0.64f, 0.6f, 0.42f, 0.43f, 0.25f, 0.49f, heller(h, 1.12f)); q(0, 1.6f, 0.08f, 0.38f, 0.07f, 0.22f, DUNKEL);
                q(0, 1.55f, 0, 0.06f, 0.78f, 1.65f, 0x15171a); q(0, 1.47f, 0.06f, 0.07f, 0.82f, 1.61f, bild, true); q(0.3f, 0.5f, 0.07f, 0.072f, 0.9f, 1.2f, heller(bild, 1.4f), true); q(-0.8f, 0.16f, 0.12f, 0.28f, 0.52f, 0.76f, deko()); q(0.75f, 0.2f, 0.1f, 0.3f, 0.52f, 0.62f, WEISS);
                fest(0, 1.95f, 0, 0.43f, 0.6f);
            }
        }
    }
    private void kamin() {
        wandBelegen(1.8f);
        int stein = s == Stil.CHALET ? 0x8a8a84 : s == Stil.LUXUS ? 0xf0eee6 : 0xe8e0d0;
        q(0, 1.7f, 0, 0.5f, 0.07f, 1.1f, stein); q(0, 0.9f, 0.5f, 0.51f, 0.2f, 0.85f, 0x1a1614); q(0, 0.6f, 0.45f, 0.56f, 0.2f, 0.3f, 0x5a3a24); q(-0.12f, 0.2f, 0.51f, 0.53f, 0.3f, 0.62f, 0xff9030, true); q(0.12f, 0.18f, 0.51f, 0.535f, 0.3f, 0.5f, 0xffc040, true);
        q(0, 1.9f, 0, 0.6f, 1.1f, 1.18f, s == Stil.LUXUS ? 0xd0a848 : s.holz);
        if (s == Stil.CHALET) { for (int i = 0; i < 14; i++) q(-0.75f + (i * 37 % 100) * 0.015f, 0.26f, 0.5f, 0.515f, 0.1f + (i % 2) * 0.88f, 0.2f + (i % 2) * 0.88f, heller(stein, 0.8f + i % 3 * 0.15f)); q(0, 1.2f, 0, 0.42f, 1.18f, r.h - hoch, stein); geweih(1.95f, 0.42f); }
        else { q(0, 1f, 0, 0.05f, 1.35f, 2.2f, 0xd0a848); q(0, 0.88f, 0.05f, 0.06f, 1.41f, 2.14f, 0xc0d8e0); for (int i = -1; i <= 1; i += 2) { q(i * 0.7f, 0.1f, 0.2f, 0.3f, 1.18f, 1.3f, 0xd0a848); q(i * 0.7f, 0.05f, 0.22f, 0.27f, 1.3f, 1.5f, WEISS); } }
        for (int i = 0; i < 4; i++) q(1.02f, 0.1f, 0.1f + i % 2 * 0.14f, 0.22f + i % 2 * 0.14f, 0.07f + i / 2 * 0.12f, 0.18f + i / 2 * 0.12f, 0x7a5030);
        fest(0, 1.75f, 0, 0.6f, 1.4f);
    }
    void geweih(float y, float b) {
        q(0, 0.26f, b, b + 0.04f, y - 0.2f, y + 0.15f, 0x5a3820); q(0, 0.12f, b + 0.04f, b + 0.14f, y - 0.1f, y + 0.06f, 0xe8dcc4);
        for (int i = -1; i <= 1; i += 2) { q(i * 0.16f, 0.24f, b + 0.06f, b + 0.1f, y + 0.06f, y + 0.1f, 0xd8c8a8); q(i * 0.27f, 0.04f, b + 0.06f, b + 0.1f, y + 0.1f, y + 0.36f, 0xd8c8a8); q(i * 0.16f, 0.04f, b + 0.06f, b + 0.1f, y + 0.1f, y + 0.26f, 0xd8c8a8); }
    }
    private void ofen() { // Kachelofen mit Bank
        wandBelegen(1.1f);
        int f = wahl(0x3a7a58, 0x3a5a88, 0xa86a38);
        q(0, 1f, 0.02f, 0.75f, 0.07f, 0.45f, heller(f, 0.8f)); q(0, 0.86f, 0.05f, 0.65f, 0.45f, 1.7f, f); q(0, 0.94f, 0.02f, 0.7f, 1.7f, 1.8f, heller(f, 0.8f));
        for (int i = 0; i < 3; i++) for (int k = 0; k < 4; k++) q(-0.27f + i * 0.27f, 0.23f, 0.65f, 0.665f, 0.5f + k * 0.3f, 0.75f + k * 0.3f, heller(f, 1.15f + (i + k) % 2 * 0.12f));
        q(0, 0.3f, 0.75f, 0.76f, 0.16f, 0.36f, 0x201a18); q(0, 0.2f, 0.76f, 0.765f, 0.2f, 0.3f, 0xff8030, true); fest(0, 1f, 0, 0.77f, 1.8f);
    }
    /** Einzelsessel mit Leselampe, je nach Stil ein Schaukelstuhl, Sitzsack oder Ohrensessel. */
    boolean leseecke() {
        if (!wand(1.5f, 1.2f, 0.3f, ALLE)) return false;
        int f = stoff();
        if (s == Stil.STUDENT || s == Stil.POP || s == Stil.GAMER) { q(-0.2f, 0.95f, 0.15f, 1.05f, 0.07f, 0.4f, f); q(-0.2f, 0.75f, 0.12f, 0.7f, 0.4f, 0.72f, heller(f, 1.12f)); }
        else if (s == Stil.OMA || s == Stil.CHALET) { for (int i = -1; i <= 1; i += 2) { q(-0.2f + i * 0.3f, 0.05f, 0.1f, 1.1f, 0.07f, 0.13f, s.holz); q(-0.2f + i * 0.3f, 0.05f, 0.3f, 0.36f, 0.13f, 1.15f, s.holz); q(-0.2f + i * 0.3f, 0.05f, 0.85f, 0.9f, 0.13f, 0.65f, s.holz); } q(-0.2f, 0.6f, 0.3f, 0.9f, 0.4f, 0.48f, f); for (int i = 0; i < 4; i++) q(-0.2f, 0.56f, 0.31f, 0.35f, 0.55f + i * 0.16f, 0.64f + i * 0.16f, s.holz); }
        else { q(-0.2f, 0.85f, 0.1f, 0.32f, 0.15f, 1.12f, f); q(-0.2f, 0.7f, 0.32f, 0.95f, 0.15f, 0.46f, heller(f, 1.12f)); for (int i = -1; i <= 1; i += 2) q(-0.2f + i * 0.4f, 0.14f, 0.2f, 0.92f, 0.15f, 0.65f, f); beine(-0.2f, 0.8f, 0.14f, 0.9f, 0.15f, s.holz); }
        q(0.55f, 0.28f, 0.1f, 0.38f, 0.07f, 0.1f, DUNKEL); q(0.55f, 0.04f, 0.22f, 0.26f, 0.1f, 1.55f, s == Stil.LUXUS ? 0xd0a848 : DUNKEL); q(0.55f, 0.36f, 0.06f, 0.42f, 1.5f, 1.8f, s == Stil.SIEBZIGER ? 0xff9a40 : s == Stil.GAMER ? 0x40e0f0 : 0xffe8b8, true);
        fest(-0.2f, 0.9f, 0.1f, 1f, 0.6f); fest(0.55f, 0.3f, 0.1f, 0.4f, 1.7f);
        return true;
    }
    boolean buecherwand(float w) {
        if (!hoheWand(w, 0.42f, 0.7f, ALLE)) return false;
        wandBelegen(w);
        int h = s.holz; float top = s == Stil.ALTBAU || s == Stil.LUXUS ? 2.45f : 2.05f; int fach = Math.round((top - 0.1f) / 0.39f);
        boolean metall = s == Stil.INDUSTRIE;
        q(0, w, 0, 0.03f, 0.07f, top, metall ? heller(s.wand, 0.9f) : heller(h, 0.7f));
        int spalten = Math.max(1, Math.round(w / 0.8f)); float sb = w / spalten;
        for (int i = 0; i <= spalten; i++) q(Math.max(-w / 2 + 0.025f, Math.min(w / 2 - 0.025f, -w / 2 + i * sb)), 0.05f, 0.03f, 0.36f, 0.07f, top, metall ? 0x1c1e20 : h);
        for (int e = 0; e <= fach; e++) q(0, w, 0.03f, 0.36f, 0.09f + e * (top - 0.14f) / fach, 0.13f + e * (top - 0.14f) / fach, h);
        for (int e = 0; e < fach; e++) for (int i = 0; i < spalten; i++) {
            float x0 = -w / 2 + i * sb + 0.05f, y = 0.13f + e * (top - 0.14f) / fach, a = x0; int was = z.nextInt(6);
            if (was == 0) { q(x0 + sb * 0.4f, 0.16f, 0.12f, 0.28f, y, y + 0.2f, deko()); continue; }
            if (was == 1) { q(x0 + sb * 0.45f, 0.14f, 0.12f, 0.26f, y, y + 0.12f, deko()); q(x0 + sb * 0.45f, 0.24f, 0.08f, 0.32f, y + 0.12f, y + 0.26f, 0x4f9a50); continue; }
            if (was == 2) { q(x0 + sb * 0.4f, sb * 0.5f, 0.1f, 0.32f, y, y + 0.22f, heller(deko(), 0.9f)); continue; }
            float ende = x0 + (sb - 0.1f) * (was == 3 ? 0.55f : 0.98f);
            while (a < ende - 0.06f) { float b = zufall(0.05f, 0.11f); q(a + b / 2, b - 0.008f, 0.08f, 0.28f, y, y + zufall(0.2f, 0.3f), mal(0.6f) ? WAREN[z.nextInt(8)] : deko()); a += b; }
        }
        fest(0, w, 0, 0.38f, top);
        return true;
    }
    void plattenspieler() {
        if (!wand(1.4f, 0.5f, 0.6f, ALLE)) return;
        q(0, 1.35f, 0.04f, 0.46f, 0.18f, 0.72f, s.holz); beine(0, 1.35f, 0.08f, 0.42f, 0.18f, heller(s.holz, 0.7f)); for (int i = 0; i < 16; i++) q(-0.58f + i * 0.04f, 0.035f, 0.44f, 0.47f, 0.24f, 0.56f, WAREN[(i * 5 + z.nextInt(3)) % 8]);
        q(-0.2f, 0.5f, 0.1f, 0.42f, 0.72f, 0.8f, heller(s.holz, 0.8f)); q(-0.24f, 0.32f, 0.12f, 0.4f, 0.8f, 0.81f, 0x141414); q(-0.24f, 0.1f, 0.21f, 0.31f, 0.81f, 0.815f, deko()); q(0.42f, 0.26f, 0.1f, 0.36f, 0.72f, 1.15f, 0x2a2320); q(0.42f, 0.18f, 0.36f, 0.365f, 0.76f, 0.94f, 0x8a8278);
        fest(0, 1.35f, 0, 0.47f, 1f);
    }
    void standuhr() {
        if (!hoheWand(0.6f, 0.4f, 0.5f, ALLE)) return;
        wandBelegen(0.6f);
        q(0, 0.52f, 0.02f, 0.36f, 0.07f, 0.5f, s.dunkel); q(0, 0.4f, 0.03f, 0.33f, 0.5f, 1.6f, s.holz); q(0, 0.56f, 0.02f, 0.37f, 1.6f, 2.15f, s.dunkel); q(0, 0.4f, 0.37f, 0.38f, 1.68f, 2.08f, 0xf4eeda); q(0, 0.02f, 0.38f, 0.385f, 1.87f, 2.04f, 0x202020); q(0.05f, 0.12f, 0.38f, 0.385f, 1.87f, 1.89f, 0x202020);
        q(0, 0.26f, 0.33f, 0.34f, 0.6f, 1.5f, 0x2a1c14); q(0, 0.03f, 0.34f, 0.35f, 0.85f, 1.45f, 0xd0a848); q(0, 0.14f, 0.34f, 0.355f, 0.72f, 0.86f, 0xd0a848); fest(0, 0.56f, 0, 0.38f, 2.1f);
    }
    /** Geschirrschrank mit Glastüren. */
    void vertiko() {
        if (!hoheWand(1.4f, 0.55f, 0.7f, ALLE)) return;
        wandBelegen(1.4f);
        q(0, 1.4f, 0.03f, 0.5f, 0.07f, 0.95f, s.holz); q(-0.34f, 0.6f, 0.5f, 0.52f, 0.15f, 0.85f, heller(s.holz, 1.15f)); q(0.34f, 0.6f, 0.5f, 0.52f, 0.15f, 0.85f, heller(s.holz, 1.15f)); q(0, 1.36f, 0.03f, 0.06f, 0.95f, 2f, heller(s.holz, 0.7f)); q(0, 1.44f, 0.02f, 0.44f, 2f, 2.1f, s.holz);
        for (int i = -1; i <= 1; i++) q(i * 0.67f, 0.05f, 0.06f, 0.4f, 0.95f, 2f, s.holz);
        for (int e = 0; e < 3; e++) { q(0, 1.34f, 0.06f, 0.36f, 1.2f + e * 0.3f, 1.22f + e * 0.3f, s.holz); for (int i = 0; i < 6; i++) q(-0.54f + i * 0.21f, 0.13f, 0.12f, 0.25f, 0.96f + e * 0.3f - (e == 0 ? 0 : -0.0f) + (e > 0 ? -0.04f + 0.0f : 0) + 0.0f, 1.08f + e * 0.3f + i % 2 * 0.05f, i % 3 == 0 ? deko() : WEISS); }
        fest(0, 1.4f, 0, 0.52f, 2.1f);
        ding(Art.DURCHSUCHEN, 0, 0, 0.4f, 0.6f, 1.3f, 0.8f, 0.4f, 1f);
    }

    // ---------- Pflanzen und Tiere ----------
    void topf(int art) {
        if (!wand(0.7f, 0.7f, 0, ALLE)) return;
        int t = wahl(0xb06040, WEISS, deko(), 0x505860);
        switch (art % 5) {
            case 0 -> { q(0, 0.4f, 0.15f, 0.55f, 0.07f, 0.42f, t); q(0, 0.08f, 0.31f, 0.39f, 0.42f, 1.1f, 0x6a4a30); for (int i = 0; i < 6; i++) q(-0.24f + (i * 29 % 50) * 0.01f, 0.3f, 0.12f + (i * 17 % 30) * 0.01f, 0.4f + (i * 17 % 30) * 0.01f, 0.8f + i * 0.16f, 0.88f + i * 0.16f, i % 2 == 0 ? 0x2f7a40 : 0x48984e); }
            case 1 -> { q(0, 0.36f, 0.17f, 0.53f, 0.07f, 0.36f, t); q(0, 0.2f, 0.25f, 0.45f, 0.36f, 1.3f, 0x4a8a50); q(0.17f, 0.16f, 0.29f, 0.41f, 0.7f, 0.82f, 0x4a8a50); q(0.22f, 0.12f, 0.29f, 0.41f, 0.82f, 1.08f, 0x4a8a50); q(-0.17f, 0.16f, 0.29f, 0.41f, 0.88f, 1f, 0x4a8a50); q(-0.22f, 0.12f, 0.29f, 0.41f, 1f, 1.2f, 0x4a8a50); q(0, 0.1f, 0.3f, 0.4f, 1.3f, 1.36f, 0xe86090); }
            case 2 -> { q(0, 0.44f, 0.13f, 0.57f, 0.07f, 0.45f, t); for (int i = 0; i < 7; i++) q((i % 3 - 1) * 0.12f, 0.05f, 0.2f + i % 4 * 0.09f, 0.25f + i % 4 * 0.09f, 0.45f, 1f + i % 3 * 0.18f, i % 2 == 0 ? 0x5aa04a : 0x3a7a3a); }
            case 3 -> { q(0, 0.5f, 0.1f, 0.6f, 0.07f, 0.4f, 0xc8a068); q(0, 0.62f, 0.04f, 0.66f, 0.4f, 0.75f, 0x2f7a40); q(0.05f, 0.44f, 0.14f, 0.56f, 0.75f, 1.05f, 0x4f9a50); q(-0.05f, 0.24f, 0.2f, 0.44f, 1.05f, 1.25f, 0x68b058); }
            default -> { q(0, 0.4f, 0.15f, 0.55f, 0.07f, 0.4f, t); q(0, 0.07f, 0.32f, 0.38f, 0.4f, 1.55f, 0x7a5a38); q(0, 0.7f, 0.05f, 0.65f, 1.5f, 1.7f, 0x3f8a48); q(0, 0.5f, 0.12f, 0.6f, 1.7f, 1.95f, 0x55a458); }
        }
        fest(0, 0.5f, 0.1f, 0.6f, 1.1f);
    }
    void haengepflanze() {
        if (!haengen(0.5f)) return;
        q(0, 0.4f, 0.02f, 0.26f, 1.95f, 1.99f, s.holz); q(0, 0.22f, 0.04f, 0.24f, 1.99f, 2.15f, wahl(0xb06040, WEISS)); q(0, 0.36f, 0.02f, 0.3f, 2.15f, 2.3f, 0x4f9a50);
        for (int i = 0; i < 4; i++) q(-0.17f + i * 0.11f, 0.05f, 0.22f, 0.27f, 1.95f - zufall(0.2f, 0.7f), 2.15f, i % 2 == 0 ? 0x3f8a48 : 0x60a850);
    }
    void kratzbaum() {
        if (!wand(0.9f, 0.8f, 0.3f, ALLE)) return;
        q(0, 0.7f, 0.1f, 0.65f, 0.07f, 0.13f, 0xa89880); q(-0.15f, 0.12f, 0.25f, 0.37f, 0.13f, 1.4f, 0xd0b888); q(0.18f, 0.12f, 0.4f, 0.52f, 0.13f, 0.75f, 0xd0b888); q(0.15f, 0.42f, 0.25f, 0.65f, 0.75f, 0.82f, 0xa89880); q(-0.1f, 0.44f, 0.12f, 0.52f, 1.4f, 1.47f, 0xa89880);
        katze(0.12f, 0.35f, 0.82f); fest(0, 0.7f, 0.1f, 0.65f, 1.3f);
    }
    void katze(float a, float b, float y) {
        int f = wahl(0x3a3634, 0xc88040, 0xd8d4cc, 0x7a746c);
        q(a, 0.3f, b, b + 0.16f, y, y + 0.16f, f); q(a + 0.15f, 0.14f, b + 0.01f, b + 0.15f, y + 0.1f, y + 0.24f, f); for (int i = 0; i < 2; i++) q(a + 0.15f, 0.03f, b + 0.02f + i * 0.09f, b + 0.05f + i * 0.09f, y + 0.24f, y + 0.29f, f); q(a - 0.2f, 0.12f, b + 0.05f, b + 0.09f, y + 0.02f, y + 0.06f, heller(f, 0.8f));
    }
    void hundekorb() {
        if (!wand(1f, 0.8f, 0.2f, ALLE)) return;
        int f = stoff(), h = wahl(0x8a5a30, 0xe0d0b0, 0x2c2826);
        q(0, 0.9f, 0.05f, 0.7f, 0.07f, 0.16f, heller(f, 0.8f)); q(0, 0.7f, 0.15f, 0.6f, 0.16f, 0.2f, f); q(0, 0.9f, 0.05f, 0.14f, 0.16f, 0.3f, heller(f, 0.8f)); q(-0.05f, 0.42f, 0.25f, 0.5f, 0.2f, 0.4f, h); q(0.22f, 0.2f, 0.28f, 0.47f, 0.28f, 0.47f, h); q(0.35f, 0.1f, 0.33f, 0.42f, 0.28f, 0.36f, heller(h, 0.8f)); fest(0, 0.9f, 0, 0.7f, 0.4f);
    }

    // ---------- Küche und Essen ----------
    /** Küchenzeile über die freie Wand: Unterschränke, Herd, Spüle, Oberschränke und Kühlschrank im Stil der Wohnung. */
    boolean zeile() {
        float w = 0; boolean oben = false;
        for (float b = Math.min(4.2f, Math.max(zu1 - zu0, zv1 - zv0) - 0.1f); b >= 2.3f && w == 0; b -= 0.4f) if (hoheWand(b, 0.72f, 0.75f, ALLE)) { w = b; oben = true; }
        for (float b = 3f; b >= 1.9f && w == 0; b -= 0.4f) if (wand(b, 0.72f, 0.6f, ALLE)) w = b;
        if (w == 0) return false;
        wandBelegen(w);
        int front = switch (s) { case MODERN -> wahl(0xf4f4f2, 0x3a4a4c); case ALTBAU -> 0xd8dcc8; case SIEBZIGER -> wahl(0xe07828, 0x9a9a38); case INDUSTRIE -> 0x2c2e30; case CHALET -> 0xa87444; case OMA -> 0xe8e0c8; case LUXUS -> 0x1f3a3c; case GAMER -> 0x2a2a36; case POP -> wahl(0x38b0b0, 0xe85a78, 0xf0c030); case SUEDEN -> 0x2f7aa0; case DSCHUNGEL -> 0x7a9a78; default -> 0xe8e8e4; };
        int platte = switch (s) { case MODERN, LUXUS -> 0xf0eee8; case INDUSTRIE, GAMER -> 0x505458; case SIEBZIGER, OMA, CHALET, ALTBAU, STUDENT, DSCHUNGEL -> heller(s.holz, 1.1f); default -> 0xc8b490; };
        int griff = s == Stil.LUXUS || s == Stil.ALTBAU || s == Stil.OMA ? 0xd0a848 : s == Stil.INDUSTRIE ? 0xb87838 : DUNKEL;
        float k = 0.72f, von = -w / 2 + k + 0.04f, rest = w / 2 - von; int n = Math.max(2, Math.round(rest / 0.6f)); float sb = rest / n;
        q(von + rest / 2, rest, 0.02f, 0.6f, 0.17f, 0.88f, front); q(von + rest / 2, rest - 0.06f, 0.05f, 0.54f, 0.07f, 0.17f, DUNKEL); q(von + rest / 2, rest + 0.02f, 0, 0.65f, 0.88f, 0.94f, platte);
        int herd = 1 + z.nextInt(Math.max(1, n - 1)), spuele = herd == n - 1 ? 0 : n - 1;
        for (int i = 0; i < n; i++) {
            float a = von + (i + 0.5f) * sb;
            if (i == herd) { q(a, sb - 0.04f, 0.6f, 0.62f, 0.2f, 0.84f, 0x2a2c30); q(a, sb - 0.16f, 0.62f, 0.625f, 0.3f, 0.62f, 0x5a3a20, true); q(a, sb - 0.14f, 0.62f, 0.65f, 0.67f, 0.7f, GRAU); q(a, sb - 0.06f, 0.08f, 0.58f, 0.94f, 0.95f, 0x141618);
                for (int j = 0; j < 4; j++) q(a + (j % 2 - 0.5f) * sb * 0.45f, 0.14f, 0.15f + j / 2 * 0.22f, 0.29f + j / 2 * 0.22f, 0.95f, 0.955f, 0x3a3c40); q(a - sb * 0.2f, 0.2f, 0.36f, 0.54f, 0.955f, 1.09f, deko()); q(a - sb * 0.2f, 0.22f, 0.35f, 0.55f, 1.09f, 1.11f, GRAU);
                if (oben) { q(a, sb, 0, 0.4f, 1.62f, 1.72f, STAHL); q(a, 0.24f, 0, 0.26f, 1.72f, Math.min(2.5f, r.h - hoch), STAHL); }
            } else {
                q(a, sb - 0.03f, 0.6f, 0.615f, i % 2 == 0 ? 0.2f : 0.55f, 0.85f, heller(front, 1.06f)); if (i % 2 == 1) q(a, sb - 0.03f, 0.6f, 0.615f, 0.2f, 0.53f, heller(front, 1.06f));
                q(a, sb * 0.4f, 0.615f, 0.64f, 0.76f, 0.785f, griff);
                if (i == spuele) { q(a, sb * 0.75f, 0.12f, 0.52f, 0.935f, 0.945f, GRAU); q(a, sb * 0.6f, 0.17f, 0.48f, 0.945f, 0.947f, 0x5a6268); q(a, 0.04f, 0.08f, 0.12f, 0.94f, 1.25f, 0xc8ccd0); q(a, 0.04f, 0.12f, 0.28f, 1.21f, 1.25f, 0xc8ccd0); }
                else { q(a, 0.16f, 0.15f, 0.31f, 0.94f, 1.14f, deko()); if (mal(0.5f)) q(a + 0.17f, 0.1f, 0.12f, 0.22f, 0.94f, 1.2f, wahl(0x8a5a28, 0x4a8a4a, WEISS)); }
                if (oben) {
                    if (s == Stil.INDUSTRIE || s == Stil.DSCHUNGEL || s == Stil.STUDENT || s == Stil.SUEDEN) { for (int e = 0; e < 2; e++) { q(a, sb, 0, 0.26f, 1.5f + e * 0.4f, 1.54f + e * 0.4f, s.holz); for (int j = 0; j < 3; j++) q(a - sb * 0.3f + j * sb * 0.3f, 0.1f, 0.06f, 0.18f, 1.54f + e * 0.4f, 1.64f + e * 0.4f + zufall(0, 0.12f), mal(0.5f) ? deko() : WEISS); } }
                    else { q(a, sb - 0.02f, 0, 0.33f, 1.48f, 2.15f, heller(front, 0.97f)); q(a, sb - 0.08f, 0.33f, 0.34f, 1.52f, 2.11f, heller(front, 1.06f)); q(a + sb * 0.3f, 0.025f, 0.34f, 0.36f, 1.55f, 1.72f, griff); }
                }
            }
        }
        // Rückwand mit Plättli
        int pl = switch (s) { case SUEDEN -> 0x58a8c8; case SIEBZIGER -> 0xd8a050; case INDUSTRIE -> 0xe8e8e4; case LUXUS -> 0xe8e4da; case POP -> 0xf8f8f4; case CHALET -> 0xb88a5c; default -> heller(s.zweit, 1.4f); };
        for (float a = von; a < w / 2 - 0.1f; a += 0.2f) for (int e = 0; e < 3; e++) if ((Math.round((a - von) / 0.2f) + e) % 2 == 0) q(a + 0.1f, 0.19f, 0, 0.012f, 0.95f + e * 0.18f, 1.12f + e * 0.18f, pl);
        // Kühlschrank
        float a = -w / 2 + k / 2; int kf = switch (s) { case SIEBZIGER -> 0xf0c040; case POP -> 0xe85a78; case OMA -> 0xf4f0e4; case STUDENT, UMZUG -> 0xf0f0ee; case LUXUS, INDUSTRIE -> 0x3a3e42; case SUEDEN -> 0x9ad0d8; case GAMER -> 0x18181e; default -> 0xd4d8dc; };
        float kh = s == Stil.OMA || s == Stil.SUEDEN ? 1.55f : 1.95f;
        q(a, k, 0.02f, 0.64f, 0.1f, kh, kf); q(a, k - 0.03f, 0.64f, 0.67f, 0.14f, kh * 0.62f, heller(kf, 1.05f)); q(a, k - 0.03f, 0.64f, 0.67f, kh * 0.64f, kh - 0.03f, heller(kf, 1.05f)); q(a + 0.26f, 0.03f, 0.67f, 0.7f, kh * 0.4f, kh * 0.6f, GRAU); q(a + 0.26f, 0.03f, 0.67f, 0.7f, kh * 0.67f, kh * 0.8f, GRAU);
        for (int i = 0; i < 4; i++) if (mal(0.6f)) q(a - 0.2f + i * 0.1f, 0.08f, 0.67f, 0.675f, kh * 0.7f + i % 2 * 0.14f, kh * 0.7f + 0.1f + i % 2 * 0.14f, WAREN[z.nextInt(8)]);
        fest(von + rest / 2, rest, 0, 0.65f, 0.94f); fest(a, k, 0, 0.68f, kh);
        ding(Art.DURCHSUCHEN, 2, a, 0.5f, 1.05f, k, 1.5f, 0.4f, 1.25f);
        return true;
    }
    /** Esstisch mit Stühlen. plaetze 2, 4 oder 6. */
    boolean esstisch(int plaetze, boolean leute) {
        float l = plaetze <= 2 ? 0.9f : plaetze <= 4 ? 1.3f : 2f;
        dreh = 0;
        if (!insel(1.9f, l + 0.1f)) { if (plaetze > 4) return esstisch(4, leute); if (plaetze > 2) return esstisch(2, leute); return anWand(); }
        int h = s.holz; float b0 = 0.05f, b1 = b0 + l;
        if (s == Stil.LUXUS) { q(0, 0.95f, b0, b1, 0.7f, 0.76f, 0xf0eee6); q(0, 0.4f, b0 + 0.3f, b1 - 0.3f, 0.07f, 0.7f, 0xd0a848); }
        else if (s == Stil.POP || s == Stil.SIEBZIGER) { q(0, 0.85f, b0, b1, 0.71f, 0.76f, WEISS); q(0, 0.98f, b0 + 0.14f, b1 - 0.14f, 0.712f, 0.758f, WEISS); q(0, 0.12f, (b0 + b1) / 2 - 0.06f, (b0 + b1) / 2 + 0.06f, 0.07f, 0.71f, WEISS); q(0, 0.5f, (b0 + b1) / 2 - 0.25f, (b0 + b1) / 2 + 0.25f, 0.07f, 0.1f, WEISS); }
        else if (s == Stil.UMZUG) { q(0, 0.95f, b0, b1, 0.72f, 0.76f, 0xd8b888); for (int i = 0; i < 2; i++) for (int j = -1; j <= 1; j += 2) q(j * 0.3f, 0.07f, b0 + 0.15f + i * (l - 0.4f), b0 + 0.25f + i * (l - 0.4f), 0.07f, 0.72f, 0xc09a60); }
        else { q(0, 0.92f, b0, b1, 0.7f, 0.76f, h); beine(0, 0.88f, b0 + 0.04f, b1 - 0.04f, 0.7f, s == Stil.INDUSTRIE ? 0x18191b : heller(h, 0.85f)); if (s == Stil.OMA || s == Stil.CHALET || s == Stil.SUEDEN) { q(0, 0.94f, b0 - 0.01f, b1 + 0.01f, 0.76f, 0.765f, deko()); q(0, 0.4f, b0 + 0.02f, b1 - 0.02f, 0.765f, 0.769f, WEISS); } }
        fest(0, 0.92f, b0, b1, 0.76f);
        int reihen = plaetze <= 2 ? 1 : plaetze <= 4 ? 2 : 3;
        for (int i = 0; i < reihen; i++) for (int j = -1; j <= 1; j += 2) {
            float b = b0 + (i + 0.5f) * l / reihen; int f = s == Stil.POP ? s.deko[(i * 2 + j + 1) % 4] : s == Stil.MODERN || s == Stil.LUXUS ? polster : heller(h, 0.9f);
            q(j * 0.68f, 0.42f, b - 0.21f, b + 0.21f, 0.42f, 0.47f, f); q(j * 0.87f, 0.05f, b - 0.21f, b + 0.21f, 0.47f, 0.95f, f); for (int e = -1; e <= 1; e += 2) { q(j * 0.52f, 0.04f, b + e * 0.17f - 0.02f, b + e * 0.17f + 0.02f, 0.07f, 0.42f, heller(h, 0.7f)); q(j * 0.85f, 0.04f, b + e * 0.17f - 0.02f, b + e * 0.17f + 0.02f, 0.07f, 0.42f, heller(h, 0.7f)); }
            if (mal(0.7f)) { q(j * 0.27f, 0.24f, b - 0.12f, b + 0.12f, 0.768f, 0.785f, WEISS); q(j * 0.12f, 0.07f, b + 0.12f, b + 0.19f, 0.768f, 0.88f, s == Stil.OMA ? 0xd8a8b0 : 0xc8e0e8); }
        }
        float m = (b0 + b1) / 2;
        if (mal(0.5f)) { q(0, 0.12f, m - 0.06f, m + 0.06f, 0.77f, 0.95f, deko()); q(0, 0.24f, m - 0.12f, m + 0.12f, 0.95f, 1.15f, 0x5aa050); q(0.04f, 0.1f, m - 0.05f, m + 0.05f, 1.12f, 1.2f, wahl(0xe85070, 0xf0c030, 0xf4f4f0)); }
        else for (int i = 0; i < 2; i++) { q(0, 0.06f, m - 0.1f + i * 0.18f, m - 0.04f + i * 0.18f, 0.77f, 0.98f, WEISS); q(0, 0.03f, m - 0.085f + i * 0.18f, m - 0.055f + i * 0.18f, 0.98f, 1.03f, 0xffc050, true); }
        if (leute && mal(0.5f)) { int j = mal(0.5f) ? 1 : -1; Raum.Platz p = figur(j * 0.66f, b0 + 0.5f * l / reihen, false); p.sitzt = true; p.yaw += j > 0 ? -PI / 2 : PI / 2; }
        return true;
    }
    /** Schmaler Klapptisch, wenn die Küche klein ist. */
    private boolean anWand() {
        if (!wand(1.5f, 0.7f, 0.4f, ALLE)) return false;
        q(0, 0.7f, 0.02f, 0.55f, 0.7f, 0.75f, s.holz); q(0, 0.05f, 0.45f, 0.5f, 0.07f, 0.7f, DUNKEL); for (int j = -1; j <= 1; j += 2) { q(j * 0.55f, 0.32f, 0.12f, 0.44f, 0.42f, 0.47f, deko()); q(j * 0.55f, 0.06f, 0.25f, 0.31f, 0.07f, 0.42f, DUNKEL); }
        q(0, 0.2f, 0.2f, 0.4f, 0.75f, 0.77f, WEISS); q(0.2f, 0.08f, 0.15f, 0.23f, 0.75f, 0.85f, deko()); fest(0, 1.45f, 0, 0.56f, 0.75f);
        return true;
    }
    boolean theke() {
        if (!insel(1.9f, 1.3f)) return false;
        int f = s == Stil.LUXUS ? 0x1f3a3c : s == Stil.INDUSTRIE ? 0x8a4434 : s.zweit;
        q(0, 1.8f, 0.55f, 1.2f, 0.07f, 0.92f, f); q(0, 1.95f, 0.45f, 1.25f, 0.92f, 0.98f, s == Stil.LUXUS || s == Stil.MODERN ? 0xf0eee8 : heller(s.holz, 1.1f));
        for (int i = -1; i <= 1; i++) { q(i * 0.6f, 0.34f, 0.05f, 0.37f, 0.66f, 0.72f, stoff()); q(i * 0.6f, 0.05f, 0.18f, 0.23f, 0.07f, 0.66f, s == Stil.LUXUS ? 0xd0a848 : DUNKEL); q(i * 0.6f, 0.28f, 0.08f, 0.34f, 0.07f, 0.09f, DUNKEL); }
        q(0.5f, 0.4f, 0.75f, 1.05f, 0.98f, 1f, 0xb88850); q(0.5f, 0.12f, 0.8f, 0.95f, 1f, 1.08f, 0xd88a40); q(-0.5f, 0.3f, 0.72f, 1f, 0.98f, 1.06f, WEISS); for (int i = 0; i < 3; i++) q(-0.58f + i * 0.08f, 0.09f, 0.78f + i % 2 * 0.09f, 0.87f + i % 2 * 0.09f, 1.06f, 1.14f, wahl(0xd83020, 0xe8a020, 0x60b040));
        fest(0, 1.9f, 0.45f, 1.25f, 0.98f);
        return true;
    }

    // ---------- Schlafen ----------
    boolean schlafplatz(boolean doppelt) {
        float w = doppelt ? 1.9f : 1.05f, breit = doppelt ? 2.9f : 1.6f;
        boolean tische = true;
        if (!wand(breit, 2.25f, 0.6f, HINTEN | SEITEN) && !wand(breit, 2.25f, 0.45f, ALLE)) { tische = false; if (!wand(w, 2.2f, 0.5f, ALLE) && !(doppelt && wand(w = 1.45f, 2.1f, 0.45f, ALLE))) return false; }
        wandBelegen(w);
        int d = stoff(), k = s.holz; float o = doppelt || !tische ? 0 : -0.25f;
        vorlegerBett(o, w);
        float y;
        switch (s) {
            case STUDENT, UMZUG -> { // Matratze auf Paletten oder am Boden
                y = s == Stil.STUDENT ? 0.24f : 0.08f;
                if (s == Stil.STUDENT) { q(o, w + 0.1f, 0.05f, 2.15f, 0.07f, 0.13f, 0xc09a60); q(o, w, 0.1f, 2.1f, 0.13f, 0.19f, 0x7a5c38); q(o, w + 0.1f, 0.05f, 2.15f, 0.19f, 0.24f, 0xc09a60); }
            }
            case LUXUS -> { y = 0.42f; q(o, w + 0.5f, 0, 0.12f, 0.07f, 1.75f, polster); for (int i = 0; i < 4; i++) q(o - w * 0.45f + i * w * 0.3f, w * 0.28f, 0.12f, 0.15f, 0.6f, 1.65f, heller(polster, 1.12f)); q(o, w + 0.08f, 0.12f, 2.2f, 0.1f, 0.42f, polster); q(o, w + 0.1f, 0.12f, 2.22f, 0.07f, 0.1f, 0xd0a848); }
            case ALTBAU -> { y = 0.42f; for (int i = 0; i <= 8; i++) q(o - w / 2 + i * w / 8, 0.035f, 0.03f, 0.065f, 0.4f, 1.15f, 0x2a2622); q(o, w + 0.04f, 0.02f, 0.075f, 1.15f, 1.2f, 0x2a2622); for (int i = -1; i <= 1; i += 2) { q(o + i * w / 2, 0.06f, 0.02f, 0.08f, 0.07f, 1.35f, 0x2a2622); q(o + i * w / 2, 0.06f, 2.12f, 2.18f, 0.07f, 0.85f, 0x2a2622); q(o + i * w / 2, 0.1f, 0f, 0.1f, 1.35f, 1.43f, 0xd0a848); } q(o, w, 0.08f, 2.16f, 0.32f, 0.42f, 0x2a2622); }
            case DSCHUNGEL, SUEDEN -> { // Himmelbett
                y = 0.42f; for (int i = -1; i <= 1; i += 2) for (int e = 0; e < 2; e++) q(o + i * w / 2, 0.07f, 0.03f + e * 2.1f, 0.1f + e * 2.1f, 0.07f, 2.1f, k); for (int i = -1; i <= 1; i += 2) q(o + i * w / 2, 0.06f, 0.03f, 2.2f, 2.05f, 2.11f, k); q(o, w, 0.03f, 0.09f, 2.05f, 2.11f, k); q(o, w, 2.13f, 2.19f, 2.05f, 2.11f, k); q(o, w - 0.05f, 0.02f, 0.05f, 0.5f, 2.05f, 0xf4f0e6); for (int i = -1; i <= 1; i += 2) q(o + i * (w / 2 + 0.01f), 0.03f, 0.1f, 0.5f, 0.3f, 2.05f, 0xf4f0e6); q(o, w, 0.1f, 2.15f, 0.25f, 0.42f, k);
            }
            case INDUSTRIE, GAMER -> { y = 0.38f; q(o, w + 0.1f, 0, 0.08f, 0.07f, 1f, s == Stil.GAMER ? 0x18181e : 0x7a4a2c); q(o, w + 0.06f, 0.08f, 2.2f, 0.2f, 0.38f, s.dunkel); if (s == Stil.GAMER) q(o, w + 0.02f, 0.1f, 2.18f, 0.14f, 0.2f, deko(), true); else beine(o, w, 0.1f, 2.18f, 0.2f, s.dunkel); }
            default -> { y = 0.4f; q(o, w + 0.1f, 0, 0.1f, 0.07f, s == Stil.OMA || s == Stil.CHALET ? 1.35f : 1.05f, k); if (s == Stil.OMA || s == Stil.CHALET) { q(o, w * 0.6f, 0, 0.1f, 1.35f, 1.5f, k); q(o, w + 0.1f, 2.14f, 2.22f, 0.07f, 0.75f, k); q(o, 0.16f, 0.1f, 0.11f, 1.15f, 1.3f, s.deko[1]); } q(o, w + 0.04f, 0.1f, 2.16f, 0.14f, 0.4f, k); }
        }
        q(o, w - 0.06f, 0.14f, 2.12f, y, y + 0.2f, WEISS); q(o, w, 0.78f, 2.15f, y + 0.03f, y + 0.27f, d); q(o, w + 0.01f, 0.78f, 1.02f, y + 0.2f, y + 0.29f, s == Stil.OMA ? 0xf4e8ea : heller(d, 1.3f));
        if (s == Stil.CHALET || s == Stil.OMA || s == Stil.POP) for (int i = 0; i < 6; i++) q(o - w * 0.36f + i % 3 * w * 0.36f, w * 0.16f, 1.15f + i / 3 * 0.5f, 1.4f + i / 3 * 0.5f, y + 0.27f, y + 0.276f, deko()); else q(o, w + 0.02f, 1.6f, 2.0f, y + 0.05f, y + 0.285f, deko());
        for (int i = doppelt ? -1 : 0; i <= (doppelt ? 1 : 0); i += 2) { q(o + i * w * 0.24f, doppelt ? w * 0.42f : w * 0.7f, 0.18f, 0.56f, y + 0.2f, y + 0.34f, WEISS); if (doppelt) q(o + i * w * 0.24f, w * 0.26f, 0.5f, 0.66f, y + 0.2f, y + 0.42f, deko()); }
        fest(o, w, 0, 2.2f, 0.65f);
        if (s == Stil.UMZUG) q(o + w / 2 + 0.15f, 0.2f, 0.6f, 0.9f, 0.07f, 0.14f, 0x202024);
        if (tische) for (int i = doppelt ? -1 : 1; i <= 1; i += 2) {
            float a = doppelt ? i * (w / 2 + 0.27f) : 0.55f; int nt = s == Stil.STUDENT || s == Stil.UMZUG ? 0xc09058 : k;
            q(a, 0.4f, 0.04f, 0.42f, 0.12f, 0.52f, nt); q(a, 0.32f, 0.42f, 0.43f, 0.3f, 0.48f, heller(nt, 1.15f)); q(a, 0.1f, 0.14f, 0.24f, 0.52f, 0.72f, deko()); q(a, 0.24f, 0.08f, 0.32f, 0.72f, 0.92f, s == Stil.GAMER ? 0xe060d0 : 0xffe4b0, true); fest(a, 0.42f, 0, 0.43f, 0.7f);
        }
        if (doppelt) ding(Art.TRAINIEREN, 2, o, 1.1f, 0.5f, w, 0.45f, 2f, 2.6f);
        return true;
    }
    private void vorlegerBett(float o, float w) { if (s != Stil.UMZUG) { q(o, w + 0.9f, 1.3f, 2.55f, 0.074f, 0.088f, deko()); q(o, w + 0.6f, 1.45f, 2.4f, 0.088f, 0.092f, heller(stoff(), 1.2f)); } }
    void kleiderschrank(float w) {
        if (!hoheWand(w, 0.62f, 0.7f, ALLE)) return;
        wandBelegen(w);
        int f = switch (s) { case MODERN, UMZUG -> 0xf0f0ec; case STUDENT -> 0xe0d0b0; case LUXUS -> 0x3a2620; case GAMER -> 0x24242c; case POP -> 0xffffff; default -> s.holz; };
        int n = Math.max(2, Math.round(w / 0.55f)); float b = w / n, top = s == Stil.LUXUS || s == Stil.MODERN ? 2.4f : 2.05f;
        q(0, w, 0.02f, 0.56f, 0.07f, top, f); if (s == Stil.OMA || s == Stil.ALTBAU || s == Stil.CHALET) q(0, w + 0.08f, 0.0f, 0.62f, top, top + 0.1f, heller(f, 0.8f));
        for (int i = 0; i < n; i++) { float a = -w / 2 + (i + 0.5f) * b; boolean sp = i == n / 2 && s != Stil.STUDENT; q(a, b - 0.03f, 0.56f, 0.585f, 0.14f, top - 0.05f, sp ? 0xb8d0d8 : heller(f, s == Stil.POP ? 1 : 1.1f)); if (s == Stil.POP) q(a, b - 0.03f, 0.585f, 0.59f, 0.14f, 0.9f, s.deko[i % 4]); q(a + (i % 2 == 0 ? 1 : -1) * (b / 2 - 0.07f), 0.025f, 0.585f, 0.61f, 0.95f, 1.2f, s == Stil.LUXUS || s == Stil.ALTBAU ? 0xd0a848 : GRAU); }
        fest(0, w, 0, 0.6f, top);
        ding(Art.DURCHSUCHEN, 0, 0, 0.4f, 1.2f, w - 0.1f, 1.6f, 0.5f, 1.1f);
    }
    void kleiderstange() {
        if (!wand(1.5f, 0.55f, 0.6f, ALLE)) return;
        for (int i = -1; i <= 1; i += 2) { q(i * 0.68f, 0.04f, 0.26f, 0.3f, 0.07f, 1.6f, DUNKEL); q(i * 0.68f, 0.04f, 0.08f, 0.48f, 0.07f, 0.11f, DUNKEL); } q(0, 1.36f, 0.26f, 0.3f, 1.56f, 1.6f, DUNKEL);
        for (int i = 0; i < 9; i++) q(-0.55f + i * 0.13f, 0.08f, 0.1f, 0.46f, 0.85f + z.nextInt(3) * 0.1f, 1.5f, mal(0.5f) ? WAREN[z.nextInt(8)] : stoff()); for (int i = 0; i < 3; i++) q(-0.4f + i * 0.35f, 0.2f, 0.15f, 0.42f, 0.07f, 0.17f, WAREN[z.nextInt(8)]);
        fest(0, 1.45f, 0.05f, 0.5f, 1.5f); wandBelegen(1.4f);
    }
    void lade() {
        if (!wand(1.2f, 0.5f, 0.6f, ALLE)) return;
        wandBelegen(1.2f);
        int f = s == Stil.LUXUS ? 0x3a2620 : s == Stil.POP ? 0xffffff : s.holz;
        q(0, 1.15f, 0.02f, 0.46f, 0.12f, 0.88f, f); beine(0, 1.15f, 0.05f, 0.44f, 0.12f, heller(f, 0.7f)); for (int i = 0; i < 3; i++) { q(0, 1.08f, 0.46f, 0.475f, 0.16f + i * 0.24f, 0.37f + i * 0.24f, s == Stil.POP ? s.deko[i] : heller(f, 1.14f)); q(0, 0.18f, 0.475f, 0.5f, 0.25f + i * 0.24f, 0.28f + i * 0.24f, s == Stil.LUXUS ? 0xd0a848 : DUNKEL); }
        q(0, 0.7f, 0, 0.04f, 1.1f, 1.8f, f); q(0, 0.6f, 0.04f, 0.045f, 1.15f, 1.75f, 0xbcd4dc); q(-0.4f, 0.1f, 0.15f, 0.25f, 0.88f, 1.05f, deko()); q(-0.25f, 0.08f, 0.2f, 0.28f, 0.88f, 0.98f, deko()); q(0.38f, 0.22f, 0.12f, 0.34f, 0.88f, 0.98f, deko());
        fest(0, 1.2f, 0, 0.48f, 0.95f); ding(Art.DURCHSUCHEN, 1, 0, 0.35f, 0.55f, 1.1f, 0.7f, 0.4f, 1f);
    }

    // ---------- Arbeiten und Freizeit ----------
    boolean arbeitsplatz(boolean leute) {
        float w = s == Stil.GAMER ? 1.9f : 1.5f;
        if (!wand(w, 1.55f, 0.35f, ALLE)) return false;
        int h = s == Stil.STUDENT || s == Stil.UMZUG ? 0xd8b888 : s.holz;
        q(0, w, 0.03f, 0.7f, 0.7f, 0.75f, h);
        if (s == Stil.STUDENT || s == Stil.UMZUG) for (int i = -1; i <= 1; i += 2) { q(i * (w / 2 - 0.2f), 0.05f, 0.1f, 0.62f, 0.07f, 0.7f, 0xb08850); q(i * (w / 2 - 0.35f), 0.05f, 0.1f, 0.62f, 0.07f, 0.7f, 0xb08850); }
        else { q(-w / 2 + 0.04f, 0.06f, 0.06f, 0.66f, 0.07f, 0.7f, s.dunkel); q(w / 2 - 0.22f, 0.4f, 0.06f, 0.64f, 0.07f, 0.7f, heller(h, 0.85f)); for (int i = 0; i < 3; i++) q(w / 2 - 0.22f, 0.32f, 0.64f, 0.65f, 0.12f + i * 0.19f, 0.28f + i * 0.19f, heller(h, 1.1f)); }
        if (s == Stil.ALTBAU || s == Stil.OMA || s == Stil.CHALET && mal(0.5f)) { // Schreibmaschine und Bankerlampe
            q(-0.1f, 0.36f, 0.2f, 0.48f, 0.75f, 0.88f, 0x2f5048); q(-0.1f, 0.42f, 0.2f, 0.26f, 0.88f, 0.93f, 0x202020); q(-0.1f, 0.24f, 0.21f, 0.22f, 0.93f, 1.12f, WEISS); q(0.45f, 0.1f, 0.2f, 0.3f, 0.75f, 0.79f, 0xd0a848); q(0.45f, 0.03f, 0.24f, 0.27f, 0.79f, 1.05f, 0xd0a848); q(0.45f, 0.3f, 0.18f, 0.32f, 1.05f, 1.13f, 0x40b070, true);
        } else {
            int bs = s == Stil.GAMER ? 3 : mal(0.3f) ? 2 : 1;
            for (int i = 0; i < bs; i++) { float a = (i - (bs - 1) / 2f) * 0.6f; q(a, 0.56f, 0.14f, 0.18f, 0.9f, 1.26f, 0x18191c); q(a, 0.52f, 0.18f, 0.185f, 0.92f, 1.24f, s == Stil.GAMER ? s.deko[i] : wahl(0x4a90d8, 0x68b888, 0xd8d8e8), true); q(a, 0.1f, 0.12f, 0.2f, 0.75f, 0.9f, 0x18191c); }
            q(0, 0.46f, 0.38f, 0.54f, 0.75f, 0.775f, s == Stil.GAMER ? 0xe040c0 : DUNKEL, s == Stil.GAMER); q(0.34f, 0.07f, 0.42f, 0.52f, 0.75f, 0.78f, DUNKEL);
            if (s == Stil.GAMER) { q(w / 2 - 0.2f, 0.24f, 0.1f, 0.6f, 0.75f, 1.2f, 0x101014); q(w / 2 - 0.2f, 0.2f, 0.6f, 0.61f, 0.8f, 1.15f, 0x30c8e8, true); }
        }
        q(-w / 2 + 0.25f, 0.24f, 0.35f, 0.62f, 0.75f, 0.77f + z.nextInt(3) * 0.03f, WEISS);
        int f = s == Stil.GAMER ? 0xe040c0 : polster; // Drehstuhl
        q(0, 0.5f, 0.95f, 1.4f, 0.42f, 0.5f, f); q(0, 0.48f, 1.38f, 1.47f, 0.5f, s == Stil.GAMER ? 1.35f : 1.02f, f); if (s == Stil.GAMER) q(0, 0.3f, 1.36f, 1.38f, 0.6f, 1.3f, 0x18181e); q(0, 0.06f, 1.14f, 1.2f, 0.12f, 0.42f, DUNKEL); q(0, 0.5f, 1.14f, 1.2f, 0.07f, 0.12f, DUNKEL); q(0, 0.06f, 0.93f, 1.42f, 0.07f, 0.12f, DUNKEL);
        fest(0, w, 0, 0.72f, 0.9f); wandBelegen(w);
        if (leute && mal(0.5f)) { Raum.Platz p = figur(0, 1.2f, false); p.sitzt = true; p.yaw += PI; } else fest(0, 0.5f, 0.95f, 1.45f, 0.5f);
        return true;
    }
    void naehtisch() {
        if (!wand(1.2f, 0.6f, 0.7f, ALLE)) return;
        q(0, 1.1f, 0.05f, 0.55f, 0.68f, 0.73f, s.holz); beine(0, 1.1f, 0.08f, 0.52f, 0.68f, 0x2a2622); q(0, 0.8f, 0.2f, 0.4f, 0.12f, 0.16f, 0x2a2622); q(0.05f, 0.45f, 0.2f, 0.36f, 0.73f, 0.79f, 0x1c1a18); q(0.22f, 0.1f, 0.22f, 0.34f, 0.79f, 1.02f, 0x1c1a18); q(0.02f, 0.42f, 0.24f, 0.33f, 1.02f, 1.12f, 0x1c1a18); q(-0.15f, 0.06f, 0.25f, 0.32f, 0.85f, 1.02f, 0x1c1a18); q(-0.3f, 0.4f, 0.15f, 0.6f, 0.735f, 0.745f, deko()); for (int i = 0; i < 4; i++) q(0.38f + i % 2 * 0.08f, 0.06f, 0.12f + i / 2 * 0.1f, 0.18f + i / 2 * 0.1f, 0.73f, 0.82f, WAREN[z.nextInt(8)]);
        fest(0, 1.15f, 0, 0.57f, 1.1f);
    }
    void heimtrainer() {
        if (!wand(1f, 1.5f, 0.4f, ALLE)) return;
        q(0, 0.3f, 0.2f, 1.3f, 0.07f, 0.14f, DUNKEL); q(0, 0.14f, 0.35f, 0.85f, 0.2f, 0.7f, 0xd83a2a); q(0, 0.06f, 0.9f, 0.96f, 0.14f, 0.95f, GRAU); q(0, 0.26f, 0.82f, 1.1f, 0.95f, 1.03f, 0x181a1c); q(0, 0.06f, 0.4f, 0.46f, 0.6f, 1.2f, GRAU); q(0, 0.5f, 0.38f, 0.44f, 1.16f, 1.22f, 0x181a1c); q(0, 0.2f, 0.3f, 0.33f, 1.2f, 1.36f, 0x40c0e0, true); q(0.8f - 0.38f, 0.12f, 0.2f, 0.45f, 0.07f, 0.19f, 0x3a78c8);
        fest(0, 0.55f, 0.2f, 1.3f, 1f); ding(Art.TRAINIEREN, 0, 0, 0.8f, 0.9f, 0.6f, 0.8f, 0.9f, 1.75f);
    }
    void velo() {
        if (!haengen(1.7f)) return;
        int f = WAREN[z.nextInt(8)]; float y = 1.55f;
        for (int i = -1; i <= 1; i += 2) for (int k = 0; k < 8; k++) { double w = k * Math.PI / 4; q(i * 0.52f + (float) Math.cos(w) * 0.29f, 0.16f, 0.12f, 0.16f, y + (float) Math.sin(w) * 0.29f - 0.06f, y + (float) Math.sin(w) * 0.29f + 0.06f, 0x181a1c); }
        q(0.05f, 0.75f, 0.12f, 0.16f, y + 0.32f, y + 0.37f, f); q(-0.2f, 0.05f, 0.12f, 0.16f, y - 0.05f, y + 0.45f, f); q(0.1f, 0.55f, 0.12f, 0.16f, y + 0.08f, y + 0.13f, f); q(0.46f, 0.05f, 0.12f, 0.16f, y, y + 0.5f, f); q(-0.36f, 0.35f, 0.12f, 0.16f, y - 0.02f, y + 0.03f, f); q(-0.22f, 0.24f, 0.1f, 0.18f, y + 0.45f, y + 0.5f, 0x181a1c); q(0.5f, 0.1f, 0.04f, 0.3f, y + 0.48f, y + 0.52f, 0x181a1c); q(0, 0.06f, 0, 0.14f, y + 0.34f, y + 0.4f, DUNKEL);
    }
    void gitarrenstaender() {
        if (!wand(0.6f, 0.5f, 0.3f, ALLE)) return;
        int f = wahl(0xb86a30, 0xb02828, 0x2a2a30); q(0, 0.4f, 0.16f, 0.26f, 0.15f, 0.45f, f); q(0, 0.32f, 0.16f, 0.26f, 0.45f, 0.65f, f); q(0, 0.12f, 0.26f, 0.265f, 0.4f, 0.52f, 0x201814); q(0, 0.06f, 0.18f, 0.23f, 0.65f, 1.2f, 0x4a2c18); q(0, 0.1f, 0.18f, 0.23f, 1.2f, 1.34f, 0x201814); q(0, 0.4f, 0.1f, 0.36f, 0.07f, 0.12f, DUNKEL); fest(0, 0.45f, 0.08f, 0.38f, 1.2f);
    }
    void konzertfluegel() {
        if (!insel(1.7f, 1.9f)) return;
        int f = s == Stil.LUXUS ? 0x141416 : 0x4a2818;
        q(0, 1.5f, 0.6f, 1.1f, 0.62f, 0.92f, f); q(-0.15f, 1.2f, 1.1f, 1.5f, 0.62f, 0.92f, f); q(-0.35f, 0.8f, 1.5f, 1.9f, 0.62f, 0.92f, f); q(0, 1.36f, 0.45f, 0.66f, 0.68f, 0.74f, WEISS); for (int i = 0; i < 14; i++) if (i % 7 != 2 && i % 7 != 6) q(-0.62f + i * 0.095f, 0.045f, 0.54f, 0.66f, 0.74f, 0.77f, 0x101010);
        for (int i = 0; i < 7; i++) q(0.72f - i * 0.13f, 0.14f, 0.95f, 1.85f - Math.max(0, 5 - i) * 0.12f, 0.95f + i * 0.09f, 0.99f + i * 0.09f, f); // Deckel
        q(0, 0.5f, 0.72f, 0.75f, 0.92f, 1.18f, 0xf4f0e4); for (int i = -1; i <= 1; i += 2) q(i * 0.62f, 0.1f, 0.7f, 0.8f, 0.07f, 0.62f, f); q(-0.4f, 0.1f, 1.7f, 1.8f, 0.07f, 0.62f, f); q(0, 0.75f, 0.0f, 0.32f, 0.4f, 0.48f, stoff()); beine(0, 0.7f, 0.04f, 0.28f, 0.4f, f);
        fest(0, 1.5f, 0.45f, 1.9f, 1f); fest(0, 0.75f, 0, 0.32f, 0.48f);
    }
    void schachtisch() {
        if (!insel(1.7f, 0.7f)) return;
        q(0, 0.6f, 0.05f, 0.65f, 0.62f, 0.67f, s.holz); q(0, 0.08f, 0.31f, 0.39f, 0.07f, 0.62f, s.holz); q(0, 0.4f, 0.15f, 0.55f, 0.07f, 0.1f, s.holz);
        for (int i = 0; i < 4; i++) for (int k = 0; k < 4; k++) if ((i + k) % 2 == 0) q(-0.18f + i * 0.12f, 0.12f, 0.11f + k * 0.12f, 0.23f + k * 0.12f, 0.67f, 0.674f, 0xf0e4c8); for (int i = 0; i < 7; i++) q(-0.2f + (i * 31 % 40) * 0.01f, 0.04f, 0.12f + (i * 17 % 44) * 0.01f, 0.16f + (i * 17 % 44) * 0.01f, 0.674f, 0.76f + i % 3 * 0.02f, i % 2 == 0 ? WEISS : 0x201814);
        for (int i = -1; i <= 1; i += 2) { q(i * 0.62f, 0.36f, 0.17f, 0.53f, 0.42f, 0.48f, stoff()); q(i * 0.62f, 0.3f, 0.2f, 0.5f, 0.07f, 0.42f, heller(s.holz, 0.8f)); } fest(0, 1.6f, 0.05f, 0.65f, 0.67f);
    }
    void yogaecke() {
        if (!insel(1.2f, 1.8f)) return;
        q(0, 0.65f, 0, 1.8f, 0.075f, 0.09f, deko()); q(0.55f, 0.24f, 0.1f, 0.34f, 0.07f, 0.3f, stoff()); q(-0.52f, 0.12f, 0.3f, 0.7f, 0.07f, 0.18f, 0x3a78c8); q(-0.52f, 0.16f, 0.28f, 0.36f, 0.07f, 0.22f, DUNKEL); q(-0.52f, 0.16f, 0.64f, 0.72f, 0.07f, 0.22f, DUNKEL);
    }
    void haengematte() {
        if (!insel(1f, 2.4f)) return;
        int f = stoff(); for (int e = 0; e < 2; e++) { q(0, 0.7f, e * 2.3f, e * 2.3f + 0.08f, 0.07f, 0.13f, s.holz); q(0, 0.08f, e * 2.3f, e * 2.3f + 0.08f, 0.13f, 1.3f, s.holz); } q(0, 0.08f, 0, 2.38f, 0.07f, 0.13f, s.holz);
        for (int i = 0; i < 7; i++) { float t = i / 6f, y = 0.55f + (t - 0.5f) * (t - 0.5f) * 2.2f; q(0, 0.8f - Math.abs(t - 0.5f) * 0.9f, 0.15f + i * 0.3f, 0.45f + i * 0.3f, y, y + 0.06f, i % 2 == 0 ? f : WEISS); } fest(0, 0.8f, 0, 2.38f, 0.8f);
    }

    // ---------- Kinder ----------
    void spielteppich() {
        if (!insel(2f, 1.8f)) return;
        q(0, 2f, 0, 1.8f, 0.074f, 0.088f, 0x68b058); q(0, 1.7f, 0.75f, 1f, 0.088f, 0.092f, 0x5a5e64); q(0.3f, 0.25f, 0.1f, 1.7f, 0.088f, 0.0925f, 0x5a5e64); for (int i = 0; i < 6; i++) q(-0.7f + i * 0.28f, 0.14f, 0.86f, 0.89f, 0.093f, 0.095f, WEISS);
        q(-0.5f, 0.26f, 0.8f, 0.94f, 0.1f, 0.2f, 0xd83a2a); q(-0.5f, 0.14f, 0.81f, 0.93f, 0.2f, 0.27f, 0x304858); for (int i = 0; i < 5; i++) q(-0.75f + i * 0.09f % 0.5f, 0.1f, 0.2f + i % 2 * 0.12f, 0.3f + i % 2 * 0.12f, 0.09f + i / 3 * 0.1f, 0.19f + i / 3 * 0.1f, WAREN[(i * 3 + z.nextInt(3)) % 8]);
        q(0.72f, 0.24f, 1.3f, 1.5f, 0.09f, 0.32f, 0xa87848); q(0.72f, 0.18f, 1.31f, 1.48f, 0.32f, 0.48f, 0xb88858); q(0.65f, 0.05f, 1.36f, 1.42f, 0.48f, 0.53f, 0xa87848); q(0.79f, 0.05f, 1.36f, 1.42f, 0.48f, 0.53f, 0xa87848);
    }
    void tipi() {
        if (!wand(1.3f, 1.3f, 0.4f, ALLE)) return;
        int f = wahl(0xf0e4d0, 0x9ad0d8, 0xf0b8c0); for (int i = 0; i < 6; i++) { float b = 1.2f - i * 0.18f; q(0, b, 0.65f - b / 2, 0.65f + b / 2 - (i < 5 ? 0.02f : 0), 0.07f + i * 0.27f, 0.34f + i * 0.27f, i % 2 == 0 ? f : heller(f, 0.9f)); } q(0, 0.5f, 1.2f, 1.26f, 0.07f, 0.75f, 0x4a3a34); for (int i = -1; i <= 1; i++) q(i * 0.08f, 0.03f, 0.63f, 0.66f, 1.69f, 1.95f, s.holz);
        fest(0, 1.2f, 0.05f, 1.25f, 1.5f);
    }
    void etagenbett() { kajuete(); }

    // ---------- Bad ----------
    void badezimmer() {
        int f = WEISS; if (s == Stil.SIEBZIGER) f = wahl(0xd8b058, 0x9a9a58); else if (s == Stil.OMA) f = 0xf0c8cc; else if (s == Stil.INDUSTRIE || s == Stil.GAMER) f = 0xd8dadc;
        int metall = s == Stil.LUXUS || s == Stil.ALTBAU ? 0xd0a848 : s == Stil.INDUSTRIE ? 0xb87838 : 0xb8c0c4, akz = s.zweit;
        boolean wanne = s == Stil.LUXUS || s == Stil.ALTBAU || s == Stil.OMA || s == Stil.CHALET || mal(0.35f);
        if (wanne && wand(1.75f, 0.85f, 0.55f, ALLE)) {
            wandBelegen(1.7f);
            boolean fuesse = s == Stil.LUXUS || s == Stil.ALTBAU; float y = fuesse ? 0.2f : 0.07f;
            q(0, 1.65f, 0.06f, 0.78f, y, 0.62f, f); q(0, 1.5f, 0.13f, 0.71f, 0.62f, 0.625f, 0x9ad0e0); q(0, 1.68f, 0.04f, 0.13f, 0.6f, 0.66f, f); q(0, 1.68f, 0.71f, 0.8f, 0.6f, 0.66f, f); for (int i = -1; i <= 1; i += 2) { q(i * 0.8f, 0.09f, 0.04f, 0.8f, 0.6f, 0.66f, f); if (fuesse) for (int e = 0; e < 2; e++) q(i * 0.65f, 0.08f, 0.12f + e * 0.5f, 0.2f + e * 0.5f, 0.07f, 0.2f, metall); }
            q(-0.7f, 0.05f, 0.05f, 0.1f, 0.66f, 0.95f, metall); q(-0.6f, 0.2f, 0.05f, 0.1f, 0.9f, 0.95f, metall); for (int i = 0; i < 6; i++) q(0.2f + i % 3 * 0.17f, 0.15f, 0.25f + i / 3 * 0.2f, 0.4f + i / 3 * 0.2f, 0.625f, 0.68f + i % 2 * 0.05f, 0xf4fafc); q(0.62f, 0.12f, 0.3f, 0.42f, 0.66f, 0.76f, 0xf0c830); fest(0, 1.7f, 0, 0.8f, 0.66f);
        } else if (hoheWand(1f, 1f, 0.5f, ALLE)) {
            wandBelegen(1f);
            q(0, 0.95f, 0.02f, 0.95f, 0.07f, 0.13f, f); q(0, 0.12f, 0.45f, 0.55f, 0.13f, 0.135f, GRAU); q(0, 0.05f, 0, 0.05f, 1.1f, 2.05f, metall); q(0, 0.28f, 0.05f, 0.33f, 2.02f, 2.06f, metall); q(0, 0.12f, 0.02f, 0.08f, 1.05f, 1.12f, metall);
            for (int i = -1; i <= 1; i += 2) { q(i * 0.47f, 0.03f, 0.02f, 0.95f, 0.13f, 0.18f, metall); q(i * 0.47f, 0.03f, 0.9f, 0.95f, 0.13f, 2f, metall); q(i * 0.47f, 0.02f, 0.02f, 0.92f, 1.97f, 2f, metall); }
            if (s == Stil.STUDENT || s == Stil.POP || s == Stil.OMA) for (int i = 0; i < 5; i++) q(0.45f - i * 0.1f, 0.08f, 0.93f, 0.97f, 0.35f, 1.95f, i % 2 == 0 ? deko() : WEISS);
            q(-0.35f, 0.14f, 0.03f, 0.14f, 1.2f, 1.24f, metall); q(-0.38f, 0.05f, 0.05f, 0.1f, 1.24f, 1.4f, deko()); q(-0.31f, 0.05f, 0.05f, 0.1f, 1.24f, 1.36f, deko()); fest(0, 0.95f, 0, 0.95f, 2f);
        }
        if (wand(0.65f, 0.75f, 0.45f, ALLE)) { q(0, 0.42f, 0.04f, 0.26f, 0.4f, 0.98f, f); q(0, 0.44f, 0.03f, 0.27f, 0.98f, 1.02f, heller(f, 0.95f)); q(0, 0.28f, 0.2f, 0.55f, 0.07f, 0.35f, f); q(0, 0.4f, 0.22f, 0.7f, 0.35f, 0.47f, f); q(0, 0.42f, 0.26f, 0.72f, 0.47f, 0.51f, s == Stil.CHALET || s == Stil.OMA ? s.holz : heller(f, 0.93f)); q(0.12f, 0.08f, 0.1f, 0.16f, 1.02f, 1.04f, metall); q(0.3f, 0.1f, 0.03f, 0.13f, 0.7f, 0.8f, WEISS); fest(0, 0.5f, 0, 0.72f, 0.95f); wandBelegen(0.5f); }
        if (hoheWand(0.95f, 0.55f, 0.55f, ALLE)) {
            wandBelegen(0.95f);
            int m = s == Stil.LUXUS ? 0x1f3a3c : s == Stil.MODERN ? 0x3a4a4c : s.holz; q(0, 0.88f, 0.03f, 0.48f, 0.3f, 0.78f, m); q(0, 0.4f, 0.48f, 0.49f, 0.34f, 0.74f, heller(m, 1.15f)); q(0, 0.92f, 0.02f, 0.5f, 0.78f, 0.88f, f); q(0, 0.5f, 0.12f, 0.42f, 0.88f, 0.885f, heller(f, 0.85f)); q(0, 0.05f, 0.05f, 0.1f, 0.88f, 1.06f, metall); q(0, 0.05f, 0.1f, 0.24f, 1.02f, 1.06f, metall);
            q(0, 0.8f, 0, 0.03f, 1.2f, 1.95f, s == Stil.LUXUS || s == Stil.ALTBAU || s == Stil.OMA ? 0xd0a848 : heller(m, 0.9f)); q(0, 0.72f, 0.03f, 0.035f, 1.24f, 1.91f, 0xc0dae2); q(0, 0.6f, 0, 0.1f, 2f, 2.08f, 0xfff4d8, true); q(0.33f, 0.07f, 0.1f, 0.17f, 0.88f, 1f, deko()); q(0.36f, 0.02f, 0.12f, 0.14f, 1f, 1.1f, WAREN[z.nextInt(8)]); q(-0.35f, 0.09f, 0.1f, 0.19f, 0.88f, 1.02f, deko());
            fest(0, 0.92f, 0, 0.5f, 0.9f); ding(Art.DURCHSUCHEN, 7, 0, 0.2f, 1.2f, 0.85f, 1.1f, 0.4f, 1.05f);
        }
        if (mal(0.55f) && wand(0.65f, 0.65f, 0.5f, ALLE)) { q(0, 0.6f, 0.03f, 0.6f, 0.07f, 0.9f, 0xf4f4f2); q(0, 0.4f, 0.6f, 0.62f, 0.3f, 0.7f, STAHL); q(0, 0.3f, 0.62f, 0.625f, 0.35f, 0.65f, 0x6a98b8); q(0.18f, 0.16f, 0.6f, 0.615f, 0.78f, 0.86f, 0x50d080, true); q(-0.1f, 0.3f, 0.12f, 0.45f, 0.9f, 1.05f, stoff()); fest(0, 0.62f, 0, 0.62f, 1f); wandBelegen(0.6f); }
        else if (wand(0.5f, 0.5f, 0.3f, ALLE)) { q(0, 0.4f, 0.08f, 0.42f, 0.07f, 0.6f, 0xc8a470); q(0, 0.42f, 0.07f, 0.43f, 0.6f, 0.65f, 0xb89058); fest(0, 0.42f, 0.05f, 0.45f, 0.65f); }
        if (haengen(0.7f)) { q(0, 0.7f, 0.04f, 0.07f, 1.4f, 1.43f, metall); q(-0.12f, 0.3f, 0.03f, 0.08f, 0.85f, 1.44f, deko()); q(0.2f, 0.24f, 0.03f, 0.08f, 1f, 1.44f, stoff()); }
        float mu = (zu0 + zu1) / 2, mv = (zv0 + zv1) / 2; platte(mu - 0.42f, 0.0745f, mv - 0.28f, mu + 0.42f, 0.095f, mv + 0.28f, akz);
    }

    // ---------- Flur ----------
    void garderobe() {
        if (!hoheWand(1.4f, 0.4f, 0.75f, ALLE)) { if (haengen(1f)) haken(1f); return; }
        wandBelegen(1.4f);
        haken(1.3f); q(0, 1.3f, 0.02f, 0.34f, 0.35f, 0.4f, s.holz); q(-0.62f, 0.05f, 0.03f, 0.33f, 0.07f, 0.35f, s.holz); q(0.62f, 0.05f, 0.03f, 0.33f, 0.07f, 0.35f, s.holz); for (int i = 0; i < 4; i++) { int f = WAREN[z.nextInt(8)]; q(-0.45f + i * 0.28f, 0.09f, 0.06f, 0.3f, 0.07f, 0.17f, f); q(-0.34f + i * 0.28f, 0.09f, 0.06f, 0.3f, 0.07f, 0.17f, f); }
        fest(0, 1.35f, 0, 0.36f, 1f);
    }
    private void haken(float w) {
        q(0, w, 0, 0.03f, 1.6f, 1.75f, s.holz);
        for (int i = 0; i < 4; i++) { float a = -w / 2 + (i + 0.5f) * w / 4; q(a, 0.03f, 0.03f, 0.09f, 1.66f, 1.7f, GRAU); if (mal(0.7f)) { int f = mal(0.5f) ? stoff() : WAREN[z.nextInt(8)]; q(a, 0.22f, 0.04f, 0.16f, zufall(0.8f, 1.1f), 1.68f, f); q(a, 0.12f, 0.16f, 0.17f, 1.2f, 1.6f, heller(f, 0.8f)); } }
        if (mal(0.5f)) q(w / 2 - 0.15f, 0.26f, 0.02f, 0.2f, 1.75f, 1.87f, deko());
    }
    void spiegel() {
        if (!haengen(0.6f)) return;
        q(0, 0.6f, 0, 0.03f, 0.5f, 1.95f, s == Stil.LUXUS || s == Stil.OMA || s == Stil.ALTBAU ? 0xd0a848 : s.holz); q(0, 0.5f, 0.03f, 0.035f, 0.55f, 1.9f, 0xc0dae2); q(-0.08f, 0.06f, 0.035f, 0.037f, 0.9f, 1.8f, 0xe0eef2);
    }
    void konsoltisch() {
        if (!wand(1f, 0.36f, 0.7f, ALLE)) return;
        wandBelegen(1f);
        q(0, 0.95f, 0.02f, 0.32f, 0.72f, 0.77f, s.holz); beine(0, 0.95f, 0.04f, 0.3f, 0.72f, s == Stil.LUXUS ? 0xd0a848 : heller(s.holz, 0.8f)); q(-0.28f, 0.2f, 0.08f, 0.26f, 0.77f, 0.84f, s == Stil.OMA ? 0x3a6a48 : 0xb02828); q(-0.28f, 0.26f, 0.12f, 0.22f, 0.86f, 0.9f, s == Stil.OMA ? 0x3a6a48 : 0xb02828); q(0.25f, 0.12f, 0.1f, 0.22f, 0.77f, 0.98f, deko()); q(0.25f, 0.24f, 0.06f, 0.28f, 0.98f, 1.16f, 0x5aa050); q(0.02f, 0.16f, 0.12f, 0.24f, 0.77f, 0.79f, 0xd0a848);
        fest(0, 0.95f, 0, 0.32f, 0.9f);
    }

    // ---------- Wandschmuck ----------
    void schmuck() {
        switch (s) {
            case MODERN, INDUSTRIE, UMZUG -> grossesBild();
            case ALTBAU, LUXUS -> { if (mal(0.5f)) goldrahmen(); else galerie(); }
            case SIEBZIGER -> { if (mal(0.5f)) sonnenuhr(); else grossesBild(); }
            case CHALET -> { switch (z.nextInt(3)) { case 0 -> { if (haengen(0.8f)) geweih(1.75f, 0); } case 1 -> ski(); default -> goldrahmen(); } }
            case STUDENT, GAMER -> { if (mal(0.35f)) neon(); else plakat(); }
            case OMA -> { switch (z.nextInt(3)) { case 0 -> teller(); case 1 -> kuckucksuhr(); default -> galerie(); } }
            case DSCHUNGEL -> { if (mal(0.7f)) haengepflanze(); else grossesBild(); }
            case SUEDEN -> { if (mal(0.5f)) teller(); else grossesBild(); }
            case POP -> { if (mal(0.5f)) plakat(); else galerie(); }
            default -> goldrahmen();
        }
    }
    void grossesBild() {
        if (!haengen(1.5f)) return;
        q(0, 1.4f, 0, 0.04f, 1.15f, 2.15f, s == Stil.INDUSTRIE ? 0x1c1e20 : heller(s.holz, 0.8f)); q(0, 1.32f, 0.04f, 0.045f, 1.19f, 2.11f, 0xf4f0e6);
        if (mal(0.5f)) { q(-0.25f, 0.6f, 0.045f, 0.048f, 1.4f, 1.95f, deko()); q(0.25f, 0.5f, 0.045f, 0.05f, 1.28f, 1.65f, deko()); q(0.1f, 0.2f, 0.045f, 0.052f, 1.6f, 1.9f, deko()); q(-0.35f, 0.5f, 0.045f, 0.051f, 1.3f, 1.34f, DUNKEL); }
        else { q(0, 1.32f, 0.045f, 0.047f, 1.19f, 1.5f, wahl(0x3a6a88, 0x4a7a48, 0xc89a58)); q(0, 1.32f, 0.045f, 0.046f, 1.5f, 2.11f, wahl(0xf0c890, 0xa8d0e8, 0xe89a80)); for (int i = 0; i < 5; i++) q(-0.5f + i * 0.25f, 0.27f, 0.045f, 0.048f, 1.5f, 1.56f + (i * 7 % 4) * 0.08f, wahl(0x5a6a88, 0x6a7a70)); q(0.35f, 0.16f, 0.045f, 0.048f, 1.85f, 2.01f, 0xfff0c0); }
    }
    private void goldrahmen() {
        if (!haengen(1f)) return;
        int g = s == Stil.CHALET ? 0x7a5030 : 0xd0a848; q(0, 0.95f, 0, 0.06f, 1.15f, 2.2f, g); q(0, 0.79f, 0.06f, 0.065f, 1.23f, 2.12f, 0x3a2c24); q(0, 0.36f, 0.065f, 0.068f, 1.23f, 1.55f, deko()); q(0, 0.2f, 0.065f, 0.07f, 1.55f, 1.85f, 0xe8c0a0); q(0, 0.24f, 0.065f, 0.072f, 1.78f, 1.92f, wahl(0x5a3a20, 0xd8d0c8, 0x201814));
    }
    private void galerie() {
        if (!haengen(1.7f)) return;
        for (int i = 0; i < 7; i++) { float a = -0.62f + i % 4 * 0.4f + i / 4 * 0.15f, y = 1.25f + i / 4 * 0.5f, w = 0.26f + (i * 13 % 3) * 0.04f, ho = 0.3f + (i * 7 % 3) * 0.05f; int g = i % 3 == 0 ? 0xd0a848 : i % 3 == 1 ? s.dunkel : WEISS; q(a, w, 0, 0.03f, y, y + ho, g); q(a, w - 0.06f, 0.03f, 0.034f, y + 0.03f, y + ho - 0.03f, heller(0xe8dcc8, 0.9f + i % 2 * 0.1f)); q(a, w * 0.35f, 0.034f, 0.037f, y + 0.05f, y + ho * 0.65f, mal(0.5f) ? deko() : 0x6a5a4a); }
    }
    private void plakat() {
        if (!haengen(0.8f)) return;
        int f = mal(0.5f) ? deko() : wahl(0x181820, 0xf0e8d0); q(0, 0.75f, 0, 0.008f, 1.05f, 2.1f, f);
        switch (z.nextInt(4)) {
            case 0 -> { for (int i = 0; i < 5; i++) q(0, 0.6f - i * 0.1f, 0.008f, 0.011f, 1.3f + i * 0.13f, 1.4f + i * 0.13f, deko()); q(0, 0.5f, 0.008f, 0.011f, 1.12f, 1.2f, WEISS); }
            case 1 -> { q(0, 0.34f, 0.008f, 0.011f, 1.5f, 1.85f, 0xe8c0a0); q(0, 0.42f, 0.008f, 0.012f, 1.75f, 1.95f, 0x201814); q(0, 0.5f, 0.008f, 0.011f, 1.25f, 1.5f, deko()); q(-0.08f, 0.05f, 0.012f, 0.014f, 1.66f, 1.7f, 0x201814); q(0.08f, 0.05f, 0.012f, 0.014f, 1.66f, 1.7f, 0x201814); }
            case 2 -> { q(0, 0.55f, 0.008f, 0.011f, 1.35f, 1.5f, 0xd83a2a); q(0.03f, 0.3f, 0.008f, 0.011f, 1.5f, 1.62f, 0x304858); for (int i = -1; i <= 1; i += 2) q(i * 0.17f, 0.13f, 0.011f, 0.014f, 1.29f, 1.42f, 0x101010); q(0, 0.6f, 0.008f, 0.011f, 1.85f, 2f, WEISS); }
            default -> { for (int i = 0; i < 12; i++) q(-0.24f + i % 4 * 0.16f, 0.12f, 0.008f, 0.011f, 1.25f + i / 4 * 0.24f, 1.42f + i / 4 * 0.24f, WAREN[(i * 5 + z.nextInt(2)) % 8]); }
        }
    }
    private void neon() {
        if (!haengen(1.2f)) return;
        int f = deko(), g = deko();
        if (mal(0.5f)) { q(0, 0.06f, 0.02f, 0.05f, 1.35f, 2.05f, f, true); q(-0.2f, 0.4f, 0.02f, 0.05f, 1.66f, 1.72f, f, true); q(-0.4f, 0.06f, 0.02f, 0.05f, 1.35f, 1.72f, f, true); q(0.3f, 0.36f, 0.02f, 0.05f, 1.99f, 2.05f, g, true); q(0.3f, 0.36f, 0.02f, 0.05f, 1.35f, 1.41f, g, true); }
        else { q(0, 0.5f, 0.02f, 0.05f, 1.5f, 1.56f, f, true); q(0, 0.06f, 0.02f, 0.05f, 1.3f, 1.5f, f, true); q(0, 0.3f, 0.02f, 0.05f, 1.26f, 1.3f, f, true); for (int i = 0; i < 4; i++) for (int j = -1; j <= 1; j += 2) q(j * (0.06f + i * 0.09f), 0.1f, 0.02f, 0.05f, 1.56f + i * 0.12f, 1.66f + i * 0.12f, g, true); }
    }
    private void sonnenuhr() { if (!haengen(0.9f)) return; for (int k = 0; k < 12; k++) { double w = k * Math.PI / 6; float l = k % 2 == 0 ? 0.38f : 0.28f; for (int i = 0; i < 3; i++) q((float) Math.cos(w) * (0.16f + i * l / 3.4f), 0.07f, 0.01f, 0.04f, 1.65f + (float) Math.sin(w) * (0.16f + i * l / 3.4f) - 0.035f, 1.65f + (float) Math.sin(w) * (0.16f + i * l / 3.4f) + 0.035f, 0xd0a040); } q(0, 0.28f, 0.01f, 0.06f, 1.51f, 1.79f, 0xf4e8d0); q(0, 0.02f, 0.06f, 0.065f, 1.65f, 1.76f, 0x201814); q(0.04f, 0.08f, 0.06f, 0.065f, 1.64f, 1.66f, 0x201814); }
    private void ski() { if (!haengen(0.8f)) return; for (int i = -1; i <= 1; i += 2) { q(i * 0.12f, 0.1f, 0.03f, 0.06f, 0.5f, 2.3f, 0xc03028); q(i * 0.12f, 0.1f, 0.03f, 0.1f, 2.3f, 2.38f, 0xc03028); q(i * 0.12f, 0.08f, 0.06f, 0.09f, 1.25f, 1.45f, DUNKEL); q(i * 0.32f, 0.03f, 0.04f, 0.07f, 0.9f, 2.1f, GRAU); q(i * 0.32f, 0.12f, 0.03f, 0.08f, 1f, 1.02f, DUNKEL); } }
    private void teller() { if (!haengen(1.1f)) return; for (int i = 0; i < 5; i++) { float a = -0.4f + i % 3 * 0.4f + i / 3 * 0.2f, y = 1.45f + i / 3 * 0.42f; int f = deko(); q(a, 0.32f, 0, 0.02f, y + 0.05f, y + 0.27f, WEISS); q(a, 0.22f, 0, 0.0205f, y, y + 0.32f, WEISS); q(a, 0.16f, 0.02f, 0.025f, y + 0.08f, y + 0.24f, f); } }
    private void kuckucksuhr() { if (!haengen(0.6f)) return; q(0, 0.36f, 0, 0.18f, 1.6f, 1.95f, 0x5a3420); for (int i = 0; i < 3; i++) q(0, 0.5f - i * 0.16f, 0, 0.22f, 1.95f + i * 0.07f, 2.02f + i * 0.07f, 0x3c2214); q(0, 0.2f, 0.18f, 0.19f, 1.64f, 1.84f, 0xf0e4c8); q(0, 0.02f, 0.19f, 0.195f, 1.74f, 1.82f, 0x201814); q(0, 0.09f, 0.18f, 0.26f, 1.87f, 1.94f, 0xe8a030); for (int i = -1; i <= 1; i += 2) { q(i * 0.08f, 0.015f, 0.08f, 0.095f, 1.05f, 1.6f, 0xb09050); q(i * 0.08f, 0.06f, 0.06f, 0.12f, 0.95f + i * 0.08f, 1.12f + i * 0.08f, 0x5a4a30); } }
    void lichterkette() {
        int seite = z.nextInt(4); float lo = seite < 2 ? zu0 : zv0, hi = seite < 2 ? zu1 : zv1;
        dreh = seite; pu = seite < 2 ? 0 : seite == 2 ? zu0 : zu1; pv = seite == 0 ? zv1 : seite == 1 ? zv0 : 0;
        int i = 0; for (float m = lo + 0.2f; m < hi - 0.1f; m += 0.3f, i++) { if (seite < 2) pu = m; else pv = m; float y = 2.62f - 0.18f * (float) Math.abs(Math.sin(i * 0.5f)); q(0, 0.05f, 0.03f, 0.08f, y, y + 0.07f, s == Stil.GAMER || s == Stil.POP ? s.deko[i % 4] : 0xffe090, true); q(0.15f, 0.3f, 0.04f, 0.05f, y + 0.07f, y + 0.08f, 0x2a3a2a); }
    }

    // ---------- Kleinkram am Boden, ohne Kollision ----------
    void kram(int n) {
        for (int i = 0; i < n; i++) {
            float a = zufall(zu0 + 0.5f, zu1 - 0.5f), b = zufall(zv0 + 0.5f, zv1 - 0.5f);
            if (!r.stehplatz(a, b)) continue;
            dreh = z.nextInt(4); pu = a; pv = b;
            switch (s == Stil.UMZUG ? 6 + z.nextInt(2) : z.nextInt(6)) {
                case 0 -> { int f = WAREN[z.nextInt(8)]; q(0, 0.5f, 0, 0.35f, 0.074f, 0.12f, f); q(0.1f, 0.3f, 0.1f, 0.4f, 0.12f, 0.17f, stoff()); q(-0.2f, 0.18f, 0.2f, 0.42f, 0.074f, 0.14f, heller(f, 0.8f)); }
                case 1 -> { for (int k = 0; k < 3; k++) q(k * 0.12f, 0.07f, k % 2 * 0.1f, 0.07f + k % 2 * 0.1f, 0.074f, 0.3f, k == 1 ? 0x4a8a4a : 0x8a5a28); q(-0.2f, 0.22f, 0.05f, 0.11f, 0.074f, 0.135f, 0x4a8a4a); }
                case 2 -> { q(0, 0.42f, 0, 0.42f, 0.074f, 0.11f, 0xe8dcc0); q(0, 0.36f, 0.03f, 0.39f, 0.11f, 0.114f, 0xd89a38); for (int k = 0; k < 4; k++) q(-0.1f + k % 2 * 0.18f, 0.06f, 0.1f + k / 2 * 0.15f, 0.16f + k / 2 * 0.15f, 0.114f, 0.12f, 0xc03020); }
                case 3 -> { for (int k = 0; k < 3 + z.nextInt(4); k++) q(k % 2 * 0.03f, 0.3f, 0.02f * (k % 3), 0.22f + 0.02f * (k % 3), 0.074f + k * 0.045f, 0.116f + k * 0.045f, WAREN[z.nextInt(8)]); }
                case 4 -> { for (int k = 0; k < 2; k++) { int f = wahl(WEISS, 0xd84a3a, 0x202024); q(-0.1f + k * 0.2f, 0.1f, k * 0.12f, 0.28f + k * 0.12f, 0.074f, 0.16f, f); q(-0.1f + k * 0.2f, 0.1f, k * 0.12f, 0.12f + k * 0.12f, 0.16f, 0.21f, f); } }
                case 5 -> { q(0, 0.34f, 0, 0.3f, 0.074f, 0.36f, stoff()); q(0, 0.26f, 0.3f, 0.36f, 0.12f, 0.28f, heller(polster, 0.8f)); q(0, 0.2f, 0.12f, 0.16f, 0.36f, 0.42f, DUNKEL); }
                case 6 -> { q(0, 0.5f, 0, 0.42f, 0.074f, 0.44f, 0xc09058); q(0, 0.51f, 0.18f, 0.24f, 0.08f, 0.445f, 0xe0cc98); q(0.05f, 0.4f, 0.04f, 0.38f, 0.445f, 0.74f, 0xb48650); }
                default -> { q(0, 0.24f, 0, 0.24f, 0.074f, 0.34f, WEISS); q(0, 0.2f, 0.02f, 0.22f, 0.34f, 0.345f, s.zweit); q(0.35f, 0.12f, 0, 0.4f, 0.074f, 0.1f, 0xc09a60); q(0.35f, 0.16f, 0.36f, 0.42f, 0.074f, 0.16f, s.zweit); }
            }
        }
    }
    void kartonstapel() {
        if (!wand(1.5f, 0.8f, 0.4f, ALLE)) return;
        for (int i = 0; i < 3; i++) { int e = 1 + z.nextInt(3); for (int k = 0; k < e; k++) { int f = wahl(0xc09058, 0xb48650, 0xc89a64); float a = -0.48f + i * 0.48f + zufall(-0.02f, 0.02f); q(a, 0.45f, 0.08f, 0.6f, 0.074f + k * 0.42f, 0.48f + k * 0.42f, f); q(a, 0.455f, 0.3f, 0.37f, 0.08f + k * 0.42f, 0.485f + k * 0.42f, 0xe0cc98); q(a, 0.2f, 0.6f, 0.605f, 0.2f + k * 0.42f, 0.3f + k * 0.42f, 0x3a3a3a); } }
        fest(0, 1.45f, 0.05f, 0.62f, 1f); wandBelegen(1.4f);
        if (mal(0.3f)) ding(Art.DURCHSUCHEN, 3, 0, 0.35f, 0.5f, 1.3f, 0.8f, 0.5f, 1.1f);
    }
    void leiter() {
        if (!insel(0.8f, 1.1f)) return;
        for (int i = 0; i < 5; i++) { q(0, 0.5f - i * 0.03f, 0.1f + i * 0.08f, 0.24f + i * 0.08f, 0.35f + i * 0.3f, 0.39f + i * 0.3f, 0xc8ccd0); for (int j = -1; j <= 1; j += 2) { q(j * (0.27f - i * 0.015f), 0.04f, 0.12f + i * 0.08f, 0.18f + i * 0.08f, 0.07f + i * 0.3f, 0.38f + i * 0.3f, 0xb8bcc0); q(j * (0.27f - i * 0.015f), 0.04f, 0.92f - i * 0.08f, 0.98f - i * 0.08f, 0.07f + i * 0.3f, 0.38f + i * 0.3f, 0xb8bcc0); } }
        q(0, 0.44f, 0.42f, 0.66f, 1.6f, 1.65f, 0xd83a2a); q(0.55f, 0.26f, 0.2f, 0.46f, 0.07f, 0.35f, WEISS); q(0.55f, 0.22f, 0.22f, 0.44f, 0.35f, 0.355f, s.zweit); fest(0, 0.6f, 0.1f, 1f, 1.6f);
    }
    void waeschestaender() {
        if (!insel(1.6f, 0.7f)) return;
        for (int i = -1; i <= 1; i += 2) { q(i * 0.7f, 0.03f, 0.05f, 0.08f, 0.07f, 0.95f, WEISS); q(i * 0.7f, 0.03f, 0.6f, 0.63f, 0.07f, 0.95f, WEISS); } for (int i = 0; i < 5; i++) { q(0, 1.4f, 0.06f + i * 0.13f, 0.08f + i * 0.13f, 0.93f, 0.95f, WEISS); if (i % 2 == 0) for (int k = 0; k < 3; k++) q(-0.45f + k * 0.45f, 0.36f, 0.055f + i * 0.13f, 0.09f + i * 0.13f, zufall(0.4f, 0.6f), 0.95f, WAREN[z.nextInt(8)]); } fest(0, 1.45f, 0, 0.68f, 0.95f);
    }
    /** Halbhohes Regal als Raumteiler, zum Beispiel zwischen Bett und Stube. */
    boolean raumteiler(float w) {
        if (!wand(0.42f, w, 0, SEITEN)) return false;
        float top = 1.55f;
        for (int e = 0; e <= 4; e++) q(0, 0.38f, 0.02f, w, 0.07f + e * 0.36f, 0.11f + e * 0.36f, s.holz); int n = Math.round(w / 0.42f); for (int i = 0; i <= n; i++) q(0, 0.38f, Math.max(0.02f, i * w / n - 0.04f), Math.max(0.06f, i * w / n), 0.07f, top, s.holz);
        for (int e = 0; e < 4; e++) for (int i = 0; i < n; i++) if (mal(0.75f)) { float b = (i + 0.5f) * w / n; if (mal(0.5f)) for (int k = 0; k < 3; k++) q(0, 0.24f, b - 0.13f + k * 0.08f, b - 0.06f + k * 0.08f, 0.11f + e * 0.36f, 0.32f + e * 0.36f + k * 0.03f, WAREN[z.nextInt(8)]); else q(0, 0.28f, b - 0.12f, b + 0.12f, 0.11f + e * 0.36f, 0.34f + e * 0.36f, deko()); }
        q(0, 0.2f, w * 0.3f, w * 0.3f + 0.2f, top, top + 0.16f, deko()); q(0, 0.34f, w * 0.3f - 0.07f, w * 0.3f + 0.27f, top + 0.16f, top + 0.4f, 0x4f9a50);
        fest(0, 0.4f, 0, w, top);
        return true;
    }
    void weinregal() {
        if (!hoheWand(1f, 0.4f, 0.6f, ALLE)) return;
        wandBelegen(1f); q(0, 1f, 0.02f, 0.05f, 0.07f, 1.9f, heller(s.holz, 0.7f)); for (int i = 0; i <= 5; i++) { q(-0.48f + i * 0.192f, 0.03f, 0.05f, 0.34f, 0.07f, 1.9f, s.holz); } for (int e = 0; e <= 9; e++) q(0, 1f, 0.05f, 0.34f, 0.07f + e * 0.2f, 0.09f + e * 0.2f, s.holz); for (int i = 0; i < 5; i++) for (int e = 0; e < 9; e++) if (mal(0.65f)) q(-0.384f + i * 0.192f, 0.09f, 0.1f, 0.36f, 0.1f + e * 0.2f, 0.19f + e * 0.2f, wahl(0x2a4a2a, 0x3a1c20, 0x1c2a1c)); fest(0, 1f, 0, 0.36f, 1.9f);
    }
}
