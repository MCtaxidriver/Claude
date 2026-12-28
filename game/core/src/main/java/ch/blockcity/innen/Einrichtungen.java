package ch.blockcity.innen;

import ch.blockcity.innen.Ding.Art;

/** Zweite Möbelsammlung: Zwischenwände, Fachgeschäfte, Kulturhäuser und alles für die oberen Stockwerke. */
class Einrichtungen extends Einrichter {
    Einrichtungen(Raum r) { super(r); }

    // ---------- Raumteiler ----------
    /** Zieht eine Wand mit Durchgang quer durch den Raum. */
    boolean trennwand(float v, int farbe) {
        float mitte = r.u0 + 1.6f + z.nextFloat() * Math.max(0, r.u1 - r.u0 - 3.2f), b = 0.72f, h = Math.min(r.h, 5);
        if (v < 3.2f || v > r.d - 2.8f) return false;
        if (!r.passt(r.u0, v, mitte - b, v + 0.14f, new float[]{mitte - b, v - 0.8f, mitte + b, v + 0.9f})) return false;
        if (!r.passt(mitte + b, v, r.u1, v + 0.14f, null)) return false;
        platte(r.u0, 0.07f, v, mitte - b, h, v + 0.14f, farbe); platte(mitte + b, 0.07f, v, r.u1, h, v + 0.14f, farbe); platte(mitte - b, 2.2f, v, mitte + b, h, v + 0.14f, farbe);
        r.koerper(r.u0, 0, v, mitte - b, h, v + 0.14f); r.koerper(mitte + b, 0, v, r.u1, h, v + 0.14f); r.koerper(mitte - b, 2.2f, v, mitte + b, h, v + 0.14f);
        for (int s = -1; s <= 1; s += 2) platte(mitte + s * b - 0.05f, 0.07f, v - 0.03f, mitte + s * b + 0.05f, 2.25f, v + 0.17f, HOLZ);
        platte(mitte - b, 2.17f, v - 0.03f, mitte + b, 2.25f, v + 0.17f, HOLZ);
        return true;
    }
    void zimmer() { trennwand(r.d * (0.48f + z.nextFloat() * 0.12f), heller(r.wand, 0.96f)); }

    void teppich(float w, float t) {
        float a = (r.u0 + r.u1) / 2, m = r.d * 0.55f; int f = heller(WAREN[z.nextInt(8)], 0.75f);
        platte(a - w / 2, 0.075f, m - t / 2, a + w / 2, 0.085f, m + t / 2, f); platte(a - w / 2 + 0.2f, 0.085f, m - t / 2 + 0.2f, a + w / 2 - 0.2f, 0.09f, m + t / 2 - 0.2f, heller(f, 1.2f));
    }

    // ---------- Wohnen ----------
    void bad() {
        if (!wand(2.8f, 1.1f, 0.8f, ALLE)) return;
        int f = wahl(0x9ac8d8, 0xe8e8e8, 0xa8d8b8, 0xe8c8a8);
        q(0, 2.8f, 0, 0.04f, 0.07f, 2.1f, f); q(0, 2.8f, 0.04f, 1.1f, 0.075f, 0.09f, heller(f, 0.85f));
        q(-0.95f, 0.85f, 0.04f, 1f, 0.09f, 0.2f, WEISS); q(-0.5f, 0.03f, 0.04f, 1f, 0.2f, 2f, 0xb8dce8); q(-0.95f, 0.06f, 0.04f, 0.1f, 1f, 2f, GRAU); q(-0.95f, 0.24f, 0.08f, 0.3f, 1.95f, 2f, GRAU);
        q(0.05f, 0.42f, 0.05f, 0.3f, 0.35f, 0.95f, WEISS); q(0.05f, 0.4f, 0.2f, 0.72f, 0.1f, 0.45f, WEISS); q(0.05f, 0.42f, 0.28f, 0.74f, 0.45f, 0.5f, heller(WEISS, 0.92f));
        q(0.95f, 0.7f, 0.04f, 0.5f, 0.7f, 0.88f, WEISS); q(0.95f, 0.16f, 0.1f, 0.3f, 0.1f, 0.7f, WEISS); q(0.95f, 0.05f, 0.1f, 0.28f, 0.88f, 1.05f, GRAU); q(0.95f, 0.6f, 0.04f, 0.06f, 1.2f, 1.85f, 0xc8e0e8);
        fest(-0.95f, 0.9f, 0, 1.02f, 2f); fest(0.45f, 1.7f, 0, 0.74f, 0.9f);
        ding(Art.DURCHSUCHEN, 7, 0.95f, 0.2f, 1.4f, 0.7f, 0.9f, 0.4f, 1.3f);
    }
    /** Bett zum Ausruhen, wahlweise gross. */
    void ruhebett(boolean gross) {
        float w = gross ? 2f : 1.2f;
        if (!wand(w + 1f, 2.3f, 0.7f, HINTEN | SEITEN)) return;
        int d = wahl(0x3a68a8, 0xb04a4a, 0x5a8a5a, 0xd8c8a0, 0x7a5a98, 0x384858);
        q(0, w + 0.1f, 0, 0.12f, 0.1f, 1.25f, gross ? 0x5a4a3c : HOLZ); q(0, w, 0.12f, 2.2f, 0.12f, 0.4f, HOLZ); q(0, w - 0.08f, 0.15f, 2.14f, 0.4f, 0.6f, WEISS); q(0, w - 0.02f, 0.8f, 2.18f, 0.46f, 0.67f, d); q(0, w, 0.8f, 1.05f, 0.6f, 0.69f, WEISS);
        for (int s = gross ? -1 : 0; s <= (gross ? 1 : 0); s += 2) q(s * 0.48f, 0.7f, 0.2f, 0.6f, 0.6f, 0.74f, WEISS);
        for (int s = -1; s <= 1; s += 2) { q(s * (w / 2 + 0.28f), 0.4f, 0.05f, 0.45f, 0.05f, 0.55f, HOLZ); q(s * (w / 2 + 0.28f), 0.06f, 0.2f, 0.26f, 0.55f, 0.8f, DUNKEL); q(s * (w / 2 + 0.28f), 0.26f, 0.12f, 0.36f, 0.8f, 1f, 0xffe8b0, true); }
        fest(0, w + 1f, 0, 0.5f, 0.6f); fest(0, w, 0.5f, 2.2f, 0.65f);
        ding(Art.TRAINIEREN, 2, 0, 1.1f, 0.6f, w, 0.5f, 2f, 2.6f);
    }
    void kajuete() { // Etagenbett
        if (!wand(1.1f, 2.1f, 0.7f, HINTEN | SEITEN)) return;
        int f = wahl(0xd84a3a, 0x3a78c8, 0x3a9a58);
        for (int s = -1; s <= 1; s += 2) for (int e = 0; e < 2; e++) q(s * 0.48f, 0.08f, 0.05f + e * 1.9f, 0.15f + e * 1.9f, 0, 1.9f, HOLZ);
        for (int e = 0; e < 2; e++) { q(0, 1f, 0.05f, 2.05f, 0.35f + e * 1f, 0.45f + e * 1f, HOLZ); q(0, 0.9f, 0.1f, 2f, 0.45f + e * 1f, 0.58f + e * 1f, e == 0 ? f : heller(f, 1.3f)); q(0, 0.7f, 0.12f, 0.45f, 0.58f + e * 1f, 0.68f + e * 1f, WEISS); }
        for (int i = 0; i < 5; i++) q(0.3f, 0.4f, 2.05f, 2.1f, 0.3f + i * 0.3f, 0.35f + i * 0.3f, HOLZ);
        fest(0, 1.1f, 0, 2.1f, 1.8f);
    }
    void cheminee() {
        if (!wand(1.8f, 0.7f, 1f, ALLE)) return;
        q(0, 1.7f, 0, 0.55f, 0, 1.1f, 0x9a8a7a); q(0, 0.9f, 0.55f, 0.56f, 0.2f, 0.85f, 0x1a1614); q(0, 0.6f, 0.5f, 0.6f, 0.2f, 0.32f, 0x5a3a24);
        q(-0.12f, 0.2f, 0.57f, 0.58f, 0.32f, 0.6f, 0xff9030, true); q(0.12f, 0.18f, 0.57f, 0.585f, 0.32f, 0.5f, 0xffc040, true); q(0, 1.85f, 0, 0.65f, 1.1f, 1.18f, 0x5a4030); q(0, 1f, 0, 0.4f, 1.18f, r.h, 0x9a8a7a);
        q(-0.6f, 0.14f, 0.2f, 0.34f, 1.18f, 1.45f, r.akzent); fest(0, 1.75f, 0, 0.62f, 1.4f);
    }
    void klavier() {
        if (!wand(1.6f, 1.3f, 0.3f, ALLE)) return;
        q(0, 1.5f, 0.05f, 0.4f, 0, 1.25f, 0x1c1614); q(0, 1.5f, 0.4f, 0.68f, 0.62f, 0.74f, 0x1c1614); q(0, 1.36f, 0.46f, 0.66f, 0.74f, 0.77f, WEISS);
        for (int i = 0; i < 12; i++) if (i % 7 != 2 && i % 7 != 6) q(-0.6f + i * 0.11f, 0.05f, 0.46f, 0.57f, 0.77f, 0.8f, 0x101010);
        q(0, 0.7f, 0.9f, 1.2f, 0.4f, 0.48f, 0x7a2028); q(0, 0.6f, 0.95f, 1.15f, 0, 0.4f, DUNKEL); q(0, 0.5f, 0.38f, 0.42f, 0.9f, 1.2f, WEISS);
        fest(0, 1.5f, 0, 0.7f, 1.25f); fest(0, 0.7f, 0.9f, 1.2f, 0.45f);
    }
    void stehlampe() {
        if (!wand(0.5f, 0.5f, 0, ALLE)) return;
        q(0, 0.32f, 0.1f, 0.42f, 0, 0.05f, DUNKEL); q(0, 0.05f, 0.24f, 0.29f, 0.05f, 1.5f, DUNKEL); q(0, 0.4f, 0.06f, 0.46f, 1.45f, 1.8f, 0xffe8b8, true); fest(0, 0.3f, 0.1f, 0.42f, 1.7f);
    }
    void aquarium() {
        if (!wand(1.6f, 0.6f, 0.7f, ALLE)) return;
        q(0, 1.5f, 0.05f, 0.5f, 0, 0.8f, DUNKEL); q(0, 1.5f, 0.05f, 0.5f, 0.8f, 0.9f, 0xd8c080); q(0, 1.5f, 0.05f, 0.48f, 0.9f, 1.5f, 0x48a8d8, true); q(0, 1.52f, 0.04f, 0.52f, 1.5f, 1.58f, DUNKEL);
        for (int i = 0; i < 5; i++) q(-0.6f + i * 0.28f, 0.14f, 0.48f, 0.5f, 1f + (i * 37 % 40) / 100f, 1.08f + (i * 37 % 40) / 100f, WAREN[z.nextInt(2)]);
        for (int i = 0; i < 3; i++) q(-0.5f + i * 0.5f, 0.06f, 0.48f, 0.495f, 0.9f, 1.15f + i % 2 * 0.15f, 0x2f8a48);
        fest(0, 1.55f, 0, 0.52f, 1.55f);
    }
    void wandtresor() {
        if (!wand(1f, 0.5f, 1f, ALLE)) return;
        q(0, 0.9f, 0, 0.45f, 0, 1.1f, 0x4a5258); q(0, 0.76f, 0.45f, 0.5f, 0.12f, 1f, 0x6a747c); q(0.15f, 0.2f, 0.5f, 0.56f, 0.5f, 0.7f, 0xd8b050); q(-0.2f, 0.16f, 0.5f, 0.52f, 0.62f, 0.72f, 0x60e080, true);
        fest(0, 0.9f, 0, 0.5f, 1.1f);
        ding(Art.DURCHSUCHEN, 6, 0, 0.4f, 0.6f, 0.8f, 1f, 0.4f, 1.1f);
    }

    // ---------- Arbeiten ----------
    void pultinsel(boolean besetzt) {
        if (!insel(3.2f, 3.6f)) return;
        for (int s = -1; s <= 1; s += 2) for (int e = 0; e < 2; e++) {
            float a = s * 0.8f, b = e == 0 ? 1f : 1.85f; int k = e == 0 ? 1 : -1;
            q(a, 1.55f, b, b + 0.78f, 0.7f, 0.76f, HELL); q(a, 0.56f, b + (e == 0 ? 0.5f : 0.2f), b + (e == 0 ? 0.56f : 0.26f), 0.86f, 1.2f, 0x1c1e22);
            q(a, 0.5f, e == 0 ? b + 0.49f : b + 0.26f, e == 0 ? b + 0.5f : b + 0.27f, 0.9f, 1.17f, wahl(0x4a90d8, 0x68b888, 0xd8d8e8, 0xd89048), true);
            q(a, 0.44f, b + (e == 0 ? 0.12f : 0.5f), b + (e == 0 ? 0.28f : 0.66f), 0.76f, 0.785f, DUNKEL); q(a + 0.5f, 0.2f, b + 0.25f, b + 0.5f, 0.76f, 0.8f + z.nextInt(3) * 0.04f, WEISS);
            stuhl(a, e == 0 ? 0.35f : 3.25f, k);
            if (besetzt && mal(0.55f)) { Raum.Platz p = figur(a, e == 0 ? 0.6f : 3f, false); p.sitzt = true; if (e == 1) p.yaw += PI; }
        }
        q(0, 3.2f, 1.78f, 1.84f, 0.5f, 1.25f, heller(r.akzent, 0.9f)); for (int s = -1; s <= 1; s++) q(s * 1.5f, 0.08f, 1.1f, 2.5f, 0, 0.7f, STAHL);
        fest(0, 3.2f, 1f, 2.63f, 1.2f);
    }
    void konferenz(int plaetze) {
        float l = plaetze * 0.8f + 0.4f;
        if (!insel(2.9f, l) ) { tisch(2, true, HOLZ); return; }
        q(0, 1.3f, 0, l, 0.7f, 0.78f, 0x6a4630); q(0, 0.3f, 0.4f, l - 0.4f, 0, 0.7f, DUNKEL); q(0, 0.3f, l / 2 - 0.2f, l / 2 + 0.2f, 0.78f, 0.86f, DUNKEL);
        fest(0, 1.3f, 0, l, 0.78f);
        for (int i = 0; i < plaetze; i++) for (int s = -1; s <= 1; s += 2) {
            float b = 0.4f + i * 0.8f; int f = heller(r.akzent, 0.6f);
            q(s * 1.05f, 0.45f, b - 0.2f, b + 0.24f, 0.4f, 0.47f, f); q(s * 1.25f, 0.06f, b - 0.2f, b + 0.24f, 0.47f, 1.05f, f); q(s * 1.05f, 0.08f, b - 0.02f, b + 0.06f, 0, 0.4f, DUNKEL); q(s * 0.4f, 0.22f, b - 0.12f, b + 0.16f, 0.78f, 0.79f, WEISS);
            if (mal(0.4f)) { Raum.Platz p = figur(s * 0.98f, b, false); p.sitzt = true; p.yaw += s > 0 ? -PI / 2 : PI / 2; }
        }
    }
    void bildschirmwand(float w) {
        if (!wand(w, 0.25f, 1f, SEITEN)) return;
        q(0, w, 0, 0.08f, 0.9f, 2.3f, 0x15171a); q(0, w - 0.12f, 0.08f, 0.09f, 0.96f, 2.24f, 0x2a5a98, true);
        for (int i = 0; i < 4; i++) q(-w / 2 + 0.4f + i * (w - 0.6f) / 4, 0.3f, 0.09f, 0.095f, 1.05f, 1.3f + (i * 29 % 7) * 0.1f, wahl(0x58c878, 0xe8b040, 0xe86048), true);
    }
    void serverschrank() {
        if (!insel(0.9f, 2.4f) && !wand(0.8f, 1f, 0.8f, SEITEN)) return;
        q(0, 0.8f, 0, 0.95f, 0, 2.1f, 0x20242a); fest(0, 0.82f, 0, 0.95f, 2.1f);
        for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 9; i++) { q(s * 0.4f, 0.02f, 0.08f, 0.87f, 0.15f + i * 0.21f, 0.3f + i * 0.21f, 0x343a42); for (int k = 0; k < 3; k++) q(s * 0.415f, 0.01f, 0.15f + k * 0.12f, 0.2f + k * 0.12f, 0.2f + i * 0.21f, 0.24f + i * 0.21f, wahl(0x40f080, 0x40a0ff, 0xf0b030), true); }
    }
    void serverreihen() { for (int i = 0; i < 7; i++) serverschrank(); }
    void aktenschrank() {
        if (!wand(2f, 0.6f, 0.9f, ALLE)) return;
        for (int i = 0; i < 4; i++) { q(-0.75f + i * 0.5f, 0.47f, 0.02f, 0.55f, 0, 1.4f, wahl(0x7a868e, 0x8a969e)); for (int e = 0; e < 4; e++) { q(-0.75f + i * 0.5f, 0.41f, 0.55f, 0.57f, 0.06f + e * 0.34f, 0.36f + e * 0.34f, 0x98a4ac); q(-0.75f + i * 0.5f, 0.14f, 0.57f, 0.59f, 0.22f + e * 0.34f, 0.25f + e * 0.34f, DUNKEL); } }
        for (int i = 0; i < 3; i++) q(-0.6f + i * 0.6f, 0.4f, 0.1f, 0.45f, 1.4f, 1.65f, 0xc09058);
        fest(0, 2f, 0, 0.58f, 1.6f);
        ding(Art.DURCHSUCHEN, 8, 0, 0.4f, 0.8f, 1.8f, 1.3f, 0.5f, 1.1f);
    }
    void whiteboard() {
        if (!wand(2.4f, 0.12f, 0.8f, SEITEN)) return;
        q(0, 2.4f, 0, 0.04f, 0.95f, 2.15f, GRAU); q(0, 2.28f, 0.04f, 0.05f, 1.01f, 2.09f, WEISS);
        for (int i = 0; i < 6; i++) q(-0.9f + i % 3 * 0.65f, 0.4f, 0.05f, 0.055f, 1.25f + i / 3 * 0.4f, 1.28f + i / 3 * 0.4f, wahl(0xd03030, 0x3050c0, 0x209040));
    }
    void mischpult() {
        if (!wand(2.6f, 1.8f, 0.5f, ALLE)) return;
        q(0, 2.5f, 0.05f, 0.95f, 0.6f, 0.82f, 0x24272c); q(0, 2.3f, 0.3f, 0.95f, 0.82f, 0.86f, 0x3a3e46); q(-1f, 0.3f, 0.05f, 0.9f, 0, 0.6f, DUNKEL); q(1f, 0.3f, 0.05f, 0.9f, 0, 0.6f, DUNKEL);
        for (int i = 0; i < 14; i++) { q(-1.05f + i * 0.16f, 0.04f, 0.45f + i * 7 % 4 * 0.08f, 0.52f + i * 7 % 4 * 0.08f, 0.86f, 0.9f, WEISS); q(-1.05f + i * 0.16f, 0.05f, 0.34f, 0.38f, 0.86f, 0.875f, wahl(0x40f080, 0xf0b030, 0xf04040), true); }
        for (int s = -1; s <= 1; s += 2) { q(s * 0.8f, 0.4f, 0.08f, 0.38f, 0.86f, 1.45f, 0x181a1e); q(s * 0.8f, 0.26f, 0.38f, 0.39f, 0.92f, 1.18f, GRAU); }
        q(0, 0.8f, 0.1f, 0.15f, 0.95f, 1.4f, 0x4090d0, true); stuhl(0, 1.65f, -1);
        fest(0, 2.5f, 0, 0.95f, 1.1f); if (mal(0.7f)) { Raum.Platz p = figur(0, 1.4f, false); p.sitzt = true; p.yaw += PI; }
    }
    void schlagzeug() {
        if (!insel(2.2f, 1.9f)) return;
        q(0, 0.7f, 0.9f, 1.4f, 0.05f, 0.75f, r.akzent); q(0, 0.55f, 1.4f, 1.42f, 0.12f, 0.68f, WEISS);
        for (int s = -1; s <= 1; s += 2) { q(s * 0.3f, 0.38f, 0.75f, 1.1f, 0.78f, 1f, r.akzent); q(s * 0.75f, 0.45f, 0.3f, 0.75f, 0.45f, 0.72f, r.akzent); q(s * 0.95f, 0.5f, 0.9f, 1.4f, 1.25f, 1.28f, 0xe0c060); q(s * 0.95f, 0.04f, 1.12f, 1.16f, 0, 1.25f, GRAU); }
        q(0, 0.4f, 0.1f, 0.5f, 0.45f, 0.52f, DUNKEL); q(0, 0.1f, 0.25f, 0.35f, 0, 0.45f, GRAU); fest(0, 2.1f, 0.2f, 1.45f, 1f);
    }
    void gitarren() {
        if (!wand(2.4f, 0.4f, 0.9f, ALLE)) return;
        q(0, 2.4f, 0, 0.05f, 0.5f, 2.2f, 0x6a4a34);
        for (int i = 0; i < 4; i++) { float a = -0.88f + i * 0.58f; int f = WAREN[(i * 3 + z.nextInt(3)) % 8]; q(a, 0.36f, 0.08f, 0.16f, 0.8f, 1.05f, f); q(a, 0.28f, 0.08f, 0.16f, 1.05f, 1.25f, f); q(a, 0.07f, 0.1f, 0.15f, 1.25f, 1.85f, 0x4a2c18); q(a, 0.12f, 0.1f, 0.15f, 1.85f, 2f, DUNKEL); q(a, 0.1f, 0.16f, 0.165f, 0.95f, 1.1f, 0x101010); }
        fest(0, 2.4f, 0, 0.2f, 2.2f);
    }
    void staffelei() {
        if (!insel(1f, 1.4f)) return;
        for (int s = -1; s <= 1; s += 2) q(s * 0.35f, 0.05f, 0.6f, 0.65f, 0, 1.7f, HOLZ); q(0, 0.05f, 0.35f, 0.4f, 0, 1.6f, HOLZ); q(0, 0.8f, 0.65f, 0.72f, 0.75f, 0.8f, HOLZ);
        q(0, 0.75f, 0.65f, 0.68f, 0.8f, 1.5f, WEISS); for (int i = 0; i < 4; i++) q(-0.22f + i % 2 * 0.36f, 0.22f + i * 0.05f, 0.68f, 0.685f, 0.9f + i * 0.12f, 1.05f + i * 0.12f, WAREN[z.nextInt(8)]);
        fest(0, 0.8f, 0.35f, 0.72f, 1.5f);
    }

    // ---------- Läden ----------
    void vitrine(int inhalt) {
        if (!wand(1.8f, 0.7f, 0.9f, ALLE) && !insel(1.8f, 0.7f)) return;
        q(0, 1.7f, 0.05f, 0.65f, 0, 0.55f, HELL); q(0, 1.66f, 0.07f, 0.63f, 0.55f, 0.58f, 0xd8e8f0); q(0, 1.7f, 0.05f, 0.65f, 1.15f, 1.19f, GRAU);
        for (int s = -1; s <= 1; s += 2) for (int e = 0; e < 2; e++) q(s * 0.83f, 0.04f, 0.05f + e * 0.56f, 0.09f + e * 0.56f, 0.55f, 1.15f, GRAU);
        for (int i = 0; i < 5; i++) {
            float a = -0.64f + i * 0.32f; int f = WAREN[z.nextInt(8)];
            switch (inhalt) {
                case 0 -> { q(a, 0.22f, 0.22f, 0.46f, 0.58f, 0.7f, 0xd8a058); q(a, 0.18f, 0.25f, 0.43f, 0.7f, 0.76f, f); q(a, 0.05f, 0.32f, 0.37f, 0.76f, 0.81f, 0xd02838); }
                case 1 -> { q(a, 0.14f, 0.3f, 0.36f, 0.58f, 0.86f, 0x181a20); q(a, 0.12f, 0.36f, 0.365f, 0.61f, 0.83f, f, true); }
                default -> { q(a, 0.1f, 0.3f, 0.4f, 0.58f, 0.68f, GRAU); q(a, 0.07f, 0.31f, 0.39f, 0.68f, 0.78f, f); }
            }
        }
        fest(0, 1.75f, 0.03f, 0.67f, 1.18f);
    }
    void brotregal() {
        if (!wand(2.4f, 0.5f, 0.9f, ALLE)) return;
        gestell(2.4f, HOLZ);
        for (int e = 1; e < 4; e++) for (int i = 0; i < 5; i++) { float a = -0.95f + i * 0.47f; int f = wahl(0xc88a48, 0xb87838, 0xd8a868); q(a, 0.34f, 0.12f, 0.36f, 0.12f + e * 0.5f, 0.28f + e * 0.5f, f); q(a, 0.24f, 0.36f, 0.37f, 0.18f + e * 0.5f, 0.24f + e * 0.5f, heller(f, 1.25f)); }
        fest(0, 2.4f, 0, 0.45f, 2.1f);
    }
    void backofen() {
        if (!wand(1.4f, 0.9f, 0.9f, ALLE)) return;
        q(0, 1.4f, 0.02f, 0.85f, 0, 2f, STAHL); for (int e = 0; e < 3; e++) { q(0, 1.1f, 0.85f, 0.86f, 0.35f + e * 0.52f, 0.72f + e * 0.52f, 0xffa040, true); q(0, 1f, 0.86f, 0.92f, 0.76f + e * 0.52f, 0.8f + e * 0.52f, GRAU); }
        fest(0, 1.4f, 0, 0.88f, 2f);
    }
    void pizzaofen() {
        if (!wand(2.2f, 1.6f, 0.9f, ALLE)) return;
        q(0, 2.1f, 0.05f, 1.5f, 0, 0.95f, 0xa05840); q(0, 2f, 0.05f, 1.4f, 0.95f, 1.6f, 0xb86848); q(0, 1.5f, 0.15f, 1.2f, 1.6f, 1.95f, 0xa85c40); q(0, 0.4f, 0.4f, 0.8f, 1.95f, r.h, 0x7a4a38);
        q(0, 0.9f, 1.4f, 1.41f, 1f, 1.4f, 0x201410); q(0, 0.6f, 1.41f, 1.42f, 1.02f, 1.2f, 0xff8020, true); q(0, 1.2f, 1.4f, 1.6f, 0.93f, 1f, 0xd8c8b0); fest(0, 2.1f, 0, 1.55f, 1.9f);
    }
    void frisierplatz() {
        if (!wand(1.4f, 1.7f, 0.5f, HINTEN | SEITEN)) return;
        q(0, 1.1f, 0, 0.05f, 0.95f, 2.05f, HOLZ); q(0, 0.98f, 0.05f, 0.06f, 1.01f, 1.99f, 0xc0dce6); q(0, 1.2f, 0, 0.35f, 0.82f, 0.88f, WEISS); for (int i = 0; i < 4; i++) q(-0.4f + i * 0.2f, 0.07f, 0.12f, 0.2f, 0.88f, 1.05f, WAREN[z.nextInt(8)]);
        q(0, 0.56f, 0.95f, 1.45f, 0.5f, 0.62f, 0xa82838); q(0, 0.56f, 1.42f, 1.54f, 0.62f, 1.25f, 0xa82838); q(0, 0.14f, 1.12f, 1.28f, 0.06f, 0.5f, GRAU); q(0, 0.5f, 0.95f, 1.45f, 0, 0.06f, GRAU);
        fest(0, 1.2f, 0, 0.35f, 0.9f); fest(0, 0.56f, 0.95f, 1.5f, 0.9f);
        if (mal(0.35f)) { Raum.Platz p = figur(0, 1.2f, false); p.sitzt = true; p.yaw += PI; }
        else ding(Art.ANGEBOT, 0, 0, 1.2f, 0.8f, 0.7f, 0.9f, 0.7f, 2f);
    }
    void blumenstand() {
        if (!wand(1.8f, 1f, 0.8f, ALLE)) return;
        for (int e = 0; e < 3; e++) { q(0, 1.8f, 0.05f + (2 - e) * 0.3f, 0.35f + (2 - e) * 0.3f, 0, 0.3f + e * 0.3f, HOLZ); for (int i = 0; i < 6; i++) { float a = -0.75f + i * 0.3f, b = 0.12f + (2 - e) * 0.3f, y = 0.3f + e * 0.3f; q(a, 0.16f, b, b + 0.16f, y, y + 0.16f, 0xb06040); q(a, 0.05f, b + 0.05f, b + 0.1f, y + 0.16f, y + 0.3f, 0x3f8a48); q(a, 0.2f, b - 0.02f, b + 0.18f, y + 0.28f, y + 0.4f, WAREN[z.nextInt(8)]); } }
        fest(0, 1.8f, 0, 0.98f, 1.1f);
    }
    void bildschirme() {
        if (!wand(2.8f, 0.5f, 1f, ALLE)) return;
        q(0, 2.8f, 0.02f, 0.45f, 0, 0.5f, DUNKEL);
        for (int i = 0; i < 2; i++) for (int e = 0; e < 2; e++) { float a = -0.7f + i * 1.4f, y = 0.6f + e * 0.85f; q(a, 1.25f, 0.1f, 0.18f, y, y + 0.75f, 0x101214); q(a, 1.15f, 0.18f, 0.19f, y + 0.05f, y + 0.7f, wahl(0x3a78c8, 0x48a878, 0xc86a3a, 0x9a4ab0), true); q(a + 0.2f, 0.3f, 0.19f, 0.195f, y + 0.15f, y + 0.4f, 0xf0e080, true); }
        fest(0, 2.8f, 0, 0.46f, 2.2f);
    }
    void paketregal() {
        if (!wand(2.4f, 0.6f, 0.9f, ALLE)) return;
        gestell(2.4f, STAHL);
        for (int e = 0; e < 4; e++) for (int i = 0; i < 4; i++) if (mal(0.8f)) { float hh = 0.18f + z.nextFloat() * 0.2f, a = -0.88f + i * 0.58f; q(a, 0.46f, 0.08f, 0.42f, 0.12f + e * 0.5f, 0.12f + e * 0.5f + hh, 0xc09058); q(a, 0.08f, 0.42f, 0.425f, 0.12f + e * 0.5f, 0.12f + e * 0.5f + hh, 0xe8d8a0); }
        fest(0, 2.4f, 0, 0.45f, 2.1f);
        ding(Art.DURCHSUCHEN, 9, 0, 0.3f, 1.2f, 2.2f, 1.6f, 0.4f, 1f);
    }
    void spielzeugregal() {
        if (!wand(2.2f, 0.5f, 0.9f, ALLE)) return;
        gestell(2.2f, wahl(0xf0c030, 0x58c0c8, 0xe87898));
        for (int e = 0; e < 4; e++) for (int i = 0; i < 4; i++) {
            float a = -0.78f + i * 0.52f, y = 0.12f + e * 0.5f; int f = WAREN[z.nextInt(8)];
            if ((i + e) % 3 == 0) { q(a, 0.2f, 0.15f, 0.32f, y, y + 0.2f, 0x9a6a40); q(a, 0.16f, 0.16f, 0.31f, y + 0.2f, y + 0.34f, 0xa87848); q(a - 0.08f, 0.05f, 0.2f, 0.26f, y + 0.34f, y + 0.38f, 0x9a6a40); q(a + 0.08f, 0.05f, 0.2f, 0.26f, y + 0.34f, y + 0.38f, 0x9a6a40); }
            else if ((i + e) % 3 == 1) { q(a, 0.34f, 0.15f, 0.32f, y + 0.05f, y + 0.14f, f); q(a, 0.18f, 0.16f, 0.31f, y + 0.14f, y + 0.22f, 0x304858); q(a - 0.1f, 0.08f, 0.14f, 0.33f, y, y + 0.08f, 0x181818); q(a + 0.1f, 0.08f, 0.14f, 0.33f, y, y + 0.08f, 0x181818); }
            else for (int k = 0; k < 3; k++) q(a, 0.22f - k * 0.06f, 0.15f, 0.34f - k * 0.04f, y + k * 0.1f, y + 0.1f + k * 0.1f, WAREN[(k * 3 + i) % 8]);
        }
        fest(0, 2.2f, 0, 0.45f, 2.1f);
    }
    void gehege(boolean wasser) {
        if (wasser) { aquarium(); return; }
        if (!wand(1.8f, 0.8f, 0.8f, ALLE)) return;
        q(0, 1.7f, 0.05f, 0.75f, 0, 0.7f, HOLZ); q(0, 1.66f, 0.07f, 0.73f, 0.7f, 0.78f, 0xe0c878); for (int i = 0; i <= 12; i++) q(-0.84f + i * 0.14f, 0.02f, 0.73f, 0.75f, 0.78f, 1.35f, GRAU); q(0, 1.7f, 0.05f, 0.75f, 1.35f, 1.4f, HOLZ);
        for (int i = 0; i < 3; i++) { float a = -0.5f + i * 0.5f, b = 0.3f + z.nextFloat() * 0.2f; int f = wahl(WEISS, 0x9a6a40, 0x505050); q(a, 0.24f, b, b + 0.16f, 0.78f, 0.93f, f); q(a + 0.12f, 0.12f, b + 0.02f, b + 0.14f, 0.88f, 1f, f); q(a + 0.12f, 0.03f, b + 0.03f, b + 0.06f, 1f, 1.12f, heller(f, 1.1f)); q(a + 0.12f, 0.03f, b + 0.1f, b + 0.13f, 1f, 1.12f, heller(f, 1.1f)); }
        fest(0, 1.75f, 0, 0.77f, 1.38f);
    }

    // ---------- Kultur und Sport ----------
    void sockel(int stueck) {
        if (!insel(1.2f, 1.2f)) return;
        q(0, 0.8f, 0.2f, 1f, 0, 0.9f, WEISS); int f = WAREN[z.nextInt(8)];
        switch (stueck % 5) {
            case 0 -> { q(0, 0.2f, 0.5f, 0.7f, 0.9f, 1f, 0xb87838); q(0, 0.4f, 0.4f, 0.8f, 1f, 1.35f, 0xc88848); q(0, 0.22f, 0.49f, 0.71f, 1.35f, 1.5f, 0xb87838); q(0, 0.34f, 0.43f, 0.77f, 1.5f, 1.56f, 0xc88848); }
            case 1 -> { q(0, 0.24f, 0.48f, 0.72f, 0.95f, 1.2f, 0x60d8f0, true); q(0, 0.14f, 0.53f, 0.67f, 1.2f, 1.4f, 0x90f0ff, true); }
            case 2 -> { q(0, 0.4f, 0.45f, 0.75f, 0.9f, 1.35f, 0xd8d8d0); q(0, 0.26f, 0.47f, 0.73f, 1.35f, 1.7f, 0xe4e4dc); q(0, 0.06f, 0.73f, 0.78f, 1.48f, 1.56f, 0xe4e4dc); }
            case 3 -> { for (int i = 0; i < 4; i++) q(-0.15f + i * 0.1f, 0.12f, 0.5f - i * 0.03f, 0.7f, 0.9f + i * 0.2f, 1.12f + i * 0.2f, WAREN[(i * 3 + stueck) % 8]); }
            default -> { q(0, 0.1f, 0.55f, 0.65f, 0.9f, 1.5f, STAHL); q(0, 0.6f, 0.57f, 0.63f, 1.1f, 1.2f, f); q(0.1f, 0.4f, 0.57f, 0.63f, 1.4f, 1.5f, f); }
        }
        fest(0, 0.8f, 0.2f, 1f, 1.5f);
    }
    /** Vitrine für das, was ich selber gefunden habe. */
    void sammlung() {
        if (!wand(3, 0.7f, 1.1f, ALLE)) return;
        q(0, 3, 0, 0.6f, 0, 0.9f, 0x4a3426); q(0, 2.9f, 0.05f, 0.55f, 0.9f, 1.9f, 0xb8e0f0, true); q(0, 3, 0, 0.62f, 1.9f, 2f, 0x4a3426); q(0, 2.2f, 0.62f, 0.64f, 0.35f, 0.65f, 0xf0c850);
        q(-1, 0.3f, 0.2f, 0.4f, 0.95f, 1.3f, 0x80e0ff, true); q(-0.3f, 0.25f, 0.2f, 0.4f, 0.95f, 1.2f, 0xf4f0f8); q(0.4f, 0.2f, 0.2f, 0.4f, 0.95f, 1.5f, 0xe8e0c8); q(1.05f, 0.35f, 0.2f, 0.4f, 0.95f, 1.25f, 0xf0c030);
        fest(0, 3, 0, 0.6f, 2); ding(Art.ANGEBOT, 5, 0, 0.6f, 1.2f, 2.8f, 0.8f, 1f, 1.5f);
    }
    void saurier() {
        if (!insel(2.2f, 6f)) { sockel(0); return; }
        int k = 0xe8e0c8; q(0, 2.1f, 0, 5.8f, 0.07f, 0.25f, 0x5a4a3a);
        for (int i = 0; i < 12; i++) { float b = 0.3f + i * 0.36f, y = i < 4 ? 0.7f + i * 0.28f : i < 9 ? 1.75f : 1.8f + (i - 8) * 0.3f; q(0, 0.16f, b, b + 0.28f, y, y + 0.2f, k); if (i > 3 && i < 9) for (int s = -1; s <= 1; s += 2) { q(s * 0.35f, 0.5f, b + 0.08f, b + 0.16f, y - 0.05f, y + 0.05f, k); q(s * 0.58f, 0.07f, b + 0.08f, b + 0.16f, y - 0.7f, y, k); } }
        q(0, 0.4f, 4.6f, 5.5f, 2.95f, 3.3f, k); q(0, 0.34f, 4.7f, 5.4f, 2.7f, 2.82f, k); for (int i = 0; i < 5; i++) q(0, 0.36f, 4.8f + i * 0.13f, 4.84f + i * 0.13f, 2.82f, 2.95f, WEISS);
        for (int s = -1; s <= 1; s += 2) { q(s * 0.32f, 0.2f, 1.7f, 1.95f, 0.25f, 1.8f, k); q(s * 0.32f, 0.3f, 1.7f, 2.3f, 0.25f, 0.38f, k); q(s * 0.4f, 0.1f, 3.2f, 3.7f, 1.2f, 1.32f, k); }
        fest(0, 2.1f, 0, 5.8f, 2f);
    }
    void gemaelde(int n) {
        for (int i = 0; i < n; i++) {
            if (!wand(1.7f, 0.1f, 0.7f, HINTEN | SEITEN)) return;
            q(0, 1.5f, 0, 0.05f, 0.95f, 2.15f, wahl(0xc8a040, 0x3a2c20, WEISS)); q(0, 1.34f, 0.05f, 0.06f, 1.03f, 2.07f, WAREN[z.nextInt(8)]);
            for (int k = 0; k < 5; k++) { float w = 0.2f + z.nextFloat() * 0.5f, a = (z.nextFloat() - 0.5f) * (1.3f - w), y = 1.05f + z.nextFloat() * 0.6f; q(a, w, 0.06f, 0.063f + k * 0.001f, y, y + 0.1f + z.nextFloat() * 0.3f, WAREN[z.nextInt(8)]); }
        }
    }
    void kinosaal() {
        float a = (r.u0 + r.u1) / 2, w = Math.min(9, r.u1 - r.u0 - 1), h = Math.min(r.h - 0.3f, 4.2f);
        dekor(0, a, w, 1f, h, 0.06f, 0x101014, false); dekor(0, a, w - 0.3f, 1.12f, h - 0.12f, 0.08f, 0xd8e4f0, true); dekor(0, a - 1.2f, 1.6f, 1.12f, 2.1f, 0.09f, 0x4a8a58, true); dekor(0, a + 1.4f, 1.1f, h - 1.1f, h - 0.4f, 0.09f, 0xf8d048, true);
        for (int s = -1; s <= 1; s += 2) dekor(0, a + s * (w / 2 + 0.25f), 0.5f, 0.1f, h + 0.1f, 0.2f, 0x9a1c2c, false);
        for (int i = 0; i < 6; i++) if (insel(Math.min(5.5f, r.u1 - r.u0 - 3), 0.9f)) {
            float b = Math.min(5.5f, r.u1 - r.u0 - 3); int n = (int) (b / 0.7f);
            for (int k = 0; k < n; k++) { float x = -b / 2 + 0.35f + k * 0.7f; q(x, 0.56f, 0.1f, 0.6f, 0.3f, 0.45f, 0xa82030); q(x, 0.56f, 0.62f, 0.76f, 0.3f, 1.05f, 0x8a1828); q(x - 0.32f, 0.06f, 0.1f, 0.7f, 0, 0.65f, DUNKEL); if (mal(0.14f)) { Raum.Platz p = figur(x, 0.4f, false); p.sitzt = true; p.yaw += PI; } }
            fest(0, b, 0.1f, 0.76f, 1f);
        }
    }
    void kinokasse() {
        if (!wand(0.9f, 0.6f, 0.8f, ALLE)) return;
        q(0, 0.6f, 0.1f, 0.45f, 0, 1.1f, 0x8a1828); q(0, 0.8f, 0.1f, 0.2f, 1.1f, 1.75f, DUNKEL); q(0, 0.7f, 0.2f, 0.21f, 1.16f, 1.69f, 0xf0c040, true); fest(0, 0.8f, 0.05f, 0.5f, 1.75f);
        ding(Art.ANGEBOT, 1, 0, 0.25f, 1.2f, 0.8f, 1f, 0.4f, 1.1f);
    }
    void boxring() {
        if (!insel(5f, 5f) && !insel(4.2f, 4.2f)) return;
        float b = 2.1f; q(0, 2 * b, 0, 2 * b, 0, 0.35f, 0x3058a8); q(0, 2 * b - 0.2f, 0.1f, 2 * b - 0.1f, 0.35f, 0.38f, 0xd8d8d0);
        for (int s = -1; s <= 1; s += 2) { for (int e = 0; e < 2; e++) q(s * (b - 0.1f), 0.12f, e * (2 * b - 0.2f) + 0.04f, e * (2 * b - 0.2f) + 0.16f, 0.35f, 1.6f, s > 0 ^ e > 0 ? 0xd03030 : 0x3060d0); for (int k = 0; k < 3; k++) q(s * (b - 0.1f), 0.04f, 0.1f, 2 * b - 0.1f, 0.75f + k * 0.35f, 0.79f + k * 0.35f, k == 1 ? WEISS : 0xd03030); }
        for (int e = 0; e < 2; e++) for (int k = 0; k < 3; k++) q(0, 2 * b - 0.2f, e * (2 * b - 0.2f) + 0.08f, e * (2 * b - 0.2f) + 0.12f, 0.75f + k * 0.35f, 0.79f + k * 0.35f, k == 1 ? WEISS : 0xd03030);
        fest(0, 2 * b, 0, 2 * b, 1.5f);
        ding(Art.SPIELTISCH, 2, 0, b, 1f, 2 * b, 1.6f, 2 * b, -0.6f);
    }
    void sandsack() {
        if (!insel(0.7f, 0.7f)) return;
        q(0, 0.42f, 0.14f, 0.56f, 0.75f, 1.75f, wahl(0xa82828, 0x282828)); q(0, 0.44f, 0.13f, 0.57f, 1.2f, 1.28f, WEISS); q(0, 0.04f, 0.33f, 0.37f, 1.75f, r.h, GRAU); fest(0, 0.42f, 0.14f, 0.56f, 1.75f);
        ding(Art.TRAINIEREN, 4, 0, 0.35f, 1.2f, 0.5f, 1f, 0.5f, -0.5f);
    }
    void altar() {
        if (!wand(2.4f, 1.4f, 1.3f, HINTEN)) return;
        q(0, 2.4f, 0, 1.3f, 0.07f, 0.2f, 0xb8b0a0); q(0, 1.5f, 0.35f, 0.95f, 0.2f, 1.05f, 0xd8d0c0); q(0, 1.7f, 0.3f, 1f, 1.05f, 1.12f, WEISS); q(0, 0.12f, 0.02f, 0.1f, 1.7f, 3.1f, 0xc8a040); q(0, 0.75f, 0.02f, 0.1f, 2.55f, 2.68f, 0xc8a040);
        for (int s = -1; s <= 1; s += 2) { q(s * 0.6f, 0.08f, 0.6f, 0.68f, 1.12f, 1.4f, WEISS); q(s * 0.6f, 0.05f, 0.62f, 0.66f, 1.4f, 1.47f, 0xffc040, true); }
        fest(0, 1.7f, 0.3f, 1f, 1.1f); ding(Art.ANGEBOT, 3, 0, 0.65f, 1.2f, 1.6f, 0.7f, 0.6f, 1.6f);
    }
    void kirchenbaenke() {
        float w = (r.u1 - r.u0 - 3.2f) / 2, m = (r.u0 + r.u1) / 2; int n = 0;
        for (float v = 3.4f; v < r.d - 3.4f; v += 1.35f) for (int s = -1; s <= 1; s += 2) {
            float a = m + s * (0.75f + w / 2);
            if (!r.passt(a - w / 2, v, a + w / 2, v + 0.6f, null)) continue;
            platte(a - w / 2, 0.4f, v + 0.1f, a + w / 2, 0.47f, v + 0.55f, HOLZ); platte(a - w / 2, 0.1f, v, a + w / 2, 0.95f, v + 0.08f, HOLZ); r.koerper(a - w / 2, 0, v, a + w / 2, 0.95f, v + 0.55f);
            if (mal(0.25f)) { dreh = 0; pu = a; pv = v; Raum.Platz p = figur(0, 0, false); p.v = v + 0.35f; p.sitzt = true; p.yaw += PI; }
        }
        for (float v = 2.2f; v < r.d - 1; v += 2.6f) for (int s = 2; s <= 3; s++) { dekor(s, v, 0.9f, 1.4f, Math.min(r.h - 0.5f, 3.4f), 0.03f, 0x4a4038, false); for (int k = 0; k < 4; k++) dekor(s, v - 0.2f + k % 2 * 0.4f, 0.36f, 1.5f + k / 2 * 0.85f, 2.25f + k / 2 * 0.85f, 0.04f, WAREN[z.nextInt(8)], true); }
    }
    void parkfeld() {
        if (!wand(2.5f, 4.8f, 1.2f, ALLE)) return;
        int f = wahl(WAREN); for (int s = -1; s <= 1; s += 2) q(s * 1.2f, 0.08f, 0, 4.6f, 0.075f, 0.085f, 0xe8d040);
        if (mal(0.25f)) return;
        q(0, 1.75f, 0.3f, 4.4f, 0.35f, 0.82f, f); q(0, 1.5f, 1.1f, 3.3f, 0.82f, 1.32f, 0x26343c); q(0, 1.46f, 1.2f, 3.2f, 1.32f, 1.38f, f);
        for (int s = -1; s <= 1; s += 2) { for (int e = 0; e < 2; e++) q(s * 0.8f, 0.2f, 0.8f + e * 2.6f, 1.42f + e * 2.6f, 0.05f, 0.62f, 0x181a1c); q(s * 0.62f, 0.3f, 4.4f, 4.43f, 0.55f, 0.7f, 0xf8f0c0, true); q(s * 0.62f, 0.3f, 0.27f, 0.3f, 0.55f, 0.7f, 0xc02020); }
        fest(0, 1.85f, 0.25f, 4.45f, 1.4f);
    }
    void braukessel() {
        if (!wand(1.8f, 1.8f, 0.8f, ALLE)) return;
        int f = wahl(0xc87840, 0xb8c0c8); q(0, 1.4f, 0.2f, 1.6f, 0.4f, 1.9f, f); q(0, 1.5f, 0.3f, 1.5f, 0.6f, 1.7f, heller(f, 1.1f)); q(0, 0.9f, 0.45f, 1.35f, 1.9f, 2.3f, f); q(0, 0.25f, 0.78f, 1.02f, 2.3f, Math.min(r.h, 4.2f), f);
        for (int s = -1; s <= 1; s += 2) for (int e = 0; e < 2; e++) q(s * 0.55f, 0.12f, 0.35f + e, 0.47f + e, 0, 0.4f, STAHL); q(0, 0.4f, 1.6f, 1.64f, 1f, 1.4f, DUNKEL); q(0, 0.16f, 1.64f, 1.65f, 1.15f, 1.28f, 0x60e080, true);
        fest(0, 1.5f, 0.2f, 1.62f, 2.2f);
    }
    void hobelbank() {
        if (!insel(1f, 2.2f)) return;
        q(0, 0.8f, 0.1f, 2.1f, 0.78f, 0.9f, 0xc89a60); for (int s = -1; s <= 1; s += 2) for (int e = 0; e < 2; e++) q(s * 0.3f, 0.12f, 0.2f + e * 1.68f, 0.32f + e * 1.68f, 0, 0.78f, 0xa87848);
        q(0.1f, 0.16f, 0.5f, 0.85f, 0.9f, 1.02f, 0x8a4a28); q(-0.1f, 0.3f, 1.1f, 1.9f, 0.9f, 0.95f, 0xe0c088); q(0.2f, 0.1f, 1.2f, 1.25f, 0.9f, 0.93f, 0xc83030); fest(0, 0.85f, 0.1f, 2.1f, 0.95f);
    }
    void holzstapel() {
        if (!wand(2.6f, 1f, 0.6f, ALLE)) return;
        for (int e = 0; e < 5; e++) for (int i = 0; i < 4; i++) q(0, 2.5f - (e * 7 + i * 3) % 4 * 0.12f, 0.08f + i * 0.22f, 0.28f + i * 0.22f, e * 0.17f, 0.15f + e * 0.17f, wahl(0xd0a468, 0xc09458, 0xb88848)); fest(0, 2.6f, 0, 1f, 0.85f);
    }

    // ---------- Klinik und Wellness ----------
    void optisch() {
        if (!insel(1.6f, 2.6f)) return;
        q(0, 0.7f, 0.3f, 2.3f, 0.8f, 0.95f, 0x70b0b8); q(0, 0.3f, 1f, 1.6f, 0, 0.8f, GRAU); q(0, 0.5f, 0.35f, 0.7f, 0.95f, 1.05f, WEISS); q(0, 0.12f, 1.24f, 1.36f, 2.5f, r.h, GRAU); q(0, 0.9f, 0.9f, 1.7f, 2.35f, 2.5f, WEISS); q(0, 0.7f, 1f, 1.6f, 2.32f, 2.35f, 0xfffbe8, true);
        fest(0, 0.75f, 0.3f, 2.3f, 1f); for (int s = -1; s <= 1; s += 2) if (mal(0.7f)) { Raum.Platz p = figur(s * 0.75f, 1.3f, true); p.yaw += s > 0 ? -PI / 2 : PI / 2; }
    }
    void monitor() {
        if (!wand(0.8f, 0.7f, 0.5f, ALLE)) return;
        q(0, 0.6f, 0.1f, 0.6f, 0, 0.9f, HELL); q(0, 0.55f, 0.2f, 0.3f, 1f, 1.45f, DUNKEL); q(0, 0.48f, 0.3f, 0.31f, 1.04f, 1.41f, 0x103828, true); q(0, 0.4f, 0.31f, 0.312f, 1.2f, 1.23f, 0x50f090, true); fest(0, 0.65f, 0.05f, 0.62f, 1.4f);
    }
    void labortisch() {
        if (!wand(2.4f, 0.75f, 0.9f, ALLE) && !insel(2.4f, 0.8f)) return;
        q(0, 2.4f, 0.05f, 0.72f, 0.82f, 0.9f, 0x384048); q(0, 2.3f, 0.08f, 0.68f, 0, 0.82f, WEISS);
        for (int i = 0; i < 7; i++) { float a = -1f + i * 0.3f; int f = WAREN[z.nextInt(8)]; if (i % 3 == 0) { q(a, 0.16f, 0.3f, 0.46f, 0.9f, 1f, f, true); q(a, 0.06f, 0.35f, 0.41f, 1f, 1.14f, 0xd0e8f0); } else if (i % 3 == 1) { q(a, 0.12f, 0.25f, 0.45f, 0.9f, 0.95f, DUNKEL); q(a, 0.07f, 0.3f, 0.36f, 0.95f, 1.25f, WEISS); q(a, 0.06f, 0.34f, 0.5f, 1.2f, 1.26f, DUNKEL); } else q(a, 0.2f, 0.3f, 0.36f, 0.9f, 1.08f, 0xb8dce8); }
        fest(0, 2.4f, 0, 0.74f, 1f);
    }
    void whirlpool() {
        if (!insel(2.8f, 2.8f)) return;
        q(0, 2.8f, 0, 2.8f, 0, 0.55f, 0xb8a890); q(0, 2.3f, 0.25f, 2.55f, 0.55f, 0.57f, 0x40b8d8, true); for (int i = 0; i < 12; i++) q(-0.9f + z.nextFloat() * 1.8f, 0.14f, 0.5f + z.nextFloat() * 1.6f, 0.62f + z.nextFloat() * 1.6f, 0.57f, 0.6f, 0xe0f4f8);
        fest(0, 2.8f, 0, 2.8f, 0.58f); ding(Art.ANGEBOT, 2, 0, 1.4f, 0.6f, 2.4f, 0.5f, 2.4f, 3.3f);
    }
    void sauna() {
        if (!wand(2.4f, 2f, 0.8f, HINTEN | SEITEN)) return;
        q(-1.17f, 0.06f, 0, 1.9f, 0, 2.3f, 0xc89a68); q(1.17f, 0.06f, 0, 1.9f, 0, 2.3f, 0xc89a68); q(0, 2.4f, 0, 1.9f, 2.3f, 2.38f, 0xb88858); q(0, 2.3f, 0.05f, 0.7f, 0.8f, 0.9f, 0xd8b080); q(0, 2.3f, 0.7f, 1.3f, 0.4f, 0.5f, 0xd8b080); q(-0.85f, 0.5f, 1.86f, 1.9f, 0, 2.3f, 0xc89a68); q(0.85f, 0.6f, 1.86f, 1.9f, 0, 2.3f, 0xc89a68); q(0, 0.8f, 0.03f, 0.05f, 1.6f, 1.8f, 0xffb060, true);
        fest(0, 2.4f, 0, 1.9f, 2.38f);
    }
    void liege() {
        if (!wand(0.9f, 2.1f, 0.5f, HINTEN | SEITEN)) return;
        q(0, 0.7f, 0.6f, 2f, 0.32f, 0.4f, WEISS); q(0, 0.7f, 0.1f, 0.65f, 0.4f, 0.75f, WEISS); q(0, 0.6f, 0.7f, 1.9f, 0.4f, 0.44f, r.akzent); q(0, 0.5f, 0.2f, 0.3f, 0, 0.32f, HOLZ); q(0, 0.5f, 1.7f, 1.8f, 0, 0.32f, HOLZ); fest(0, 0.75f, 0.1f, 2f, 0.6f);
    }
    void bartresen() {
        if (!insel(4f, 2f)) { theke(4f, true, true, 0x3a2a48); return; }
        q(0, 4f, 1f, 1.6f, 0, 1f, 0x2a2438); q(0, 4.1f, 0.95f, 1.65f, 1f, 1.07f, 0xd8b050); q(0, 3.9f, 0.97f, 0.98f, 0.2f, 0.26f, 0xf060a0, true); fest(0, 4f, 1f, 1.6f, 1.07f);
        for (int i = 0; i < 5; i++) { float a = -1.6f + i * 0.8f; q(a, 0.36f, 0.35f, 0.7f, 0.7f, 0.78f, 0xa02848); q(a, 0.07f, 0.49f, 0.56f, 0, 0.7f, GRAU); }
        ding(Art.ANGEBOT, 4, 0, 1.3f, 1.15f, 2f, 0.4f, 0.6f, 0.2f);
    }

    // ---------- Räume ----------
    void bilder(int n) { for (int i = 0; i < n; i++) bild(); }

    /** Sitzgruppe mitten im Raum. */
    boolean sofainsel() {
        if (!insel(3.2f, 3f)) return false;
        int f = wahl(0x4a5a78, 0x8a4038, 0x6a7a50, 0x8a8078, 0xc07838, 0x3c4450);
        q(0, 3.1f, 0.1f, 2.9f, 0.07f, 0.082f, heller(WAREN[z.nextInt(8)], 0.8f)); q(0, 2.7f, 0.35f, 2.65f, 0.082f, 0.09f, heller(r.akzent, 1.2f));
        for (int e = 0; e < 2; e++) {
            float ruecken = e == 0 ? 0 : 2.7f, sitz = e == 0 ? 0.25f : 2.1f;
            q(0, 2f, ruecken, ruecken + 0.25f, 0.1f, 0.85f, f); q(0, 2f, sitz, sitz + 0.6f, 0.1f, 0.44f, heller(f, 1.12f)); q(-0.55f, 0.4f, sitz + 0.1f, sitz + 0.5f, 0.44f, 0.54f, r.akzent);
            for (int s = -1; s <= 1; s += 2) q(s * 0.95f, 0.18f, Math.min(ruecken, sitz), Math.max(ruecken + 0.25f, sitz + 0.6f), 0.1f, 0.6f, f);
        }
        fest(0, 2.08f, 0, 0.85f, 0.6f); fest(0, 2.08f, 2.1f, 2.95f, 0.6f);
        q(0, 1f, 1.2f, 1.75f, 0.34f, 0.4f, HOLZ); for (int s = -1; s <= 1; s += 2) q(s * 0.42f, 0.08f, 1.25f, 1.7f, 0, 0.34f, DUNKEL); q(0.2f, 0.26f, 1.38f, 1.56f, 0.4f, 0.43f, WAREN[z.nextInt(8)]); fest(0, 1f, 1.2f, 1.75f, 0.42f);
        if (mal(0.3f)) { Raum.Platz p = figur(0.4f, 0.6f, false); p.sitzt = true; }
        return true;
    }
    boolean kuecheninsel() {
        if (!insel(2.2f, 1.6f)) return false;
        q(0, 2.1f, 0.5f, 1.3f, 0, 0.88f, HELL); q(0, 2.2f, 0.45f, 1.35f, 0.88f, 0.94f, 0x4a4440); q(0.5f, 0.6f, 0.7f, 1.15f, 0.94f, 0.95f, 0x181818); q(-0.55f, 0.34f, 0.75f, 1.05f, 0.94f, 1.02f, WEISS); for (int i = 0; i < 3; i++) q(-0.63f + i * 0.08f, 0.1f, 0.8f + i % 2 * 0.1f, 0.9f + i % 2 * 0.1f, 1.02f, 1.12f, wahl(0xd83020, 0xe8a020, 0x60b040));
        for (int i = -1; i <= 1; i++) { q(i * 0.7f, 0.34f, 0.05f, 0.38f, 0.62f, 0.7f, r.akzent); q(i * 0.7f, 0.07f, 0.18f, 0.25f, 0, 0.62f, GRAU); }
        fest(0, 2.2f, 0.45f, 1.35f, 0.94f); return true;
    }
    boolean lounge() {
        if (!insel(1.8f, 1.8f)) return false;
        int f = heller(r.akzent, 0.8f); q(0, 1.7f, 0.05f, 1.75f, 0.05f, 0.42f, f); q(0, 0.7f, 0.55f, 1.25f, 0.42f, 0.8f, heller(f, 0.85f)); q(0, 0.5f, 0.65f, 1.15f, 0.8f, 1.05f, 0x6a4a34); q(0, 0.7f, 0.55f, 1.25f, 1.05f, 1.5f, 0x3f8a48); q(0.08f, 0.4f, 0.7f, 1.1f, 1.5f, 1.8f, 0x55a458);
        fest(0, 1.7f, 0.05f, 1.75f, 0.45f); fest(0, 0.7f, 0.55f, 1.25f, 1.6f); return true;
    }
    boolean sessel() {
        if (!insel(1f, 1f)) return false;
        int f = WAREN[z.nextInt(8)]; q(0, 0.8f, 0.05f, 0.25f, 0.1f, 0.95f, f); q(0, 0.8f, 0.25f, 0.85f, 0.1f, 0.42f, heller(f, 1.12f)); for (int s = -1; s <= 1; s += 2) q(s * 0.4f, 0.14f, 0.05f, 0.85f, 0.1f, 0.6f, f); fest(0, 0.94f, 0.05f, 0.88f, 0.6f); return true;
    }
    /** Grosse Räume bekommen Stücke in die Mitte, damit sie nicht wie eine leere Halle wirken. */
    void mitte() {
        float fl = (r.u1 - r.u0) * r.d;
        int n = Math.min(5, (int) (fl / 55));
        Vorlage v = r.t.vorlage;
        for (int i = 0; i < n; i++) {
            if (v.privat()) { switch ((i + z.nextInt(2)) % 5) { case 0 -> sofainsel(); case 1 -> { if (v == Vorlage.HOTELZIMMER || v == Vorlage.SUITE || v == Vorlage.SCHLAFZIMMER) sessel(); else kuecheninsel(); } case 2 -> tisch(2, mal(0.3f), HOLZ); case 3 -> { sessel(); sessel(); } default -> billard(); } }
            else switch (v) {
                case SITZUNG, CHEFBUERO, LOBBY, WARTEHALLE, GALERIE, MUSEUM, SKYBAR, STATION, WELLNESS, STUDIO -> { if (i % 2 == 0) lounge(); else sofainsel(); }
                case BUERO, POST, GROSSRAUM -> { if (i % 2 == 0) pultinsel(true); else lounge(); }
                case OP, LABOR, SERVER, ARCHIV -> { if (v == Vorlage.LABOR || v == Vorlage.OP) labortisch(); else if (v == Vorlage.ARCHIV) gondel(); }
                case BLUMEN -> lounge();
                case COIFFEUR, PRAXIS, APOTHEKE -> { sessel(); lounge(); }
                case ELEKTRONIK -> vitrine(1);
                case BAECKEREI, PIZZERIA, CAFE, RESTAURANT, KANTINE, BAR, BRAUEREI, VEREIN -> tisch(2, mal(0.5f), HOLZ);
                case KITA, BIBLIOTHEK, BUCHLADEN -> { sessel(); sessel(); }
                case ZOOLADEN, SPIELZEUG, SUPERMARKT, BROCKENHAUS, MUSIKLADEN -> gondel();
                default -> { }
            }
        }
    }

    @Override void einrichten() {
        super.einrichten();
        mitte();
        // Kleinigkeiten zum Schluss machen auch gleiche Vorlagen unverwechselbar
        if (r.t.vorlage.halle() || r.t.vorlage == Vorlage.SERVER || r.t.vorlage == Vorlage.OP) return;
        if (mal(0.5f)) stehlampe();
        if (mal(0.4f)) pflanze();
        if (r.t.vorlage.privat()) { if (mal(0.35f)) klavier(); if (mal(0.3f)) aquarium(); if (mal(0.3f)) cheminee(); if (mal(0.6f)) teppich(3, 2); }
    }

    @Override void vorab() {
        switch (r.t.vorlage) {
            case WOHNUNG -> { if (mal(0.65f)) zimmer(); bad(); }
            case WG, FAMILIE, SCHLAFZIMMER, SUITE, CHEFBUERO, KITA, VEREIN -> { if (mal(0.55f)) zimmer(); }
            case LOFT -> { if (mal(0.5f)) bad(); }
            default -> { }
        }
    }

    @Override void weitere(boolean gross) {
        switch (r.t.vorlage) {
            case BAECKEREI -> { theke(3.2f, true, true, 0xb87840); brotregal(); brotregal(); backofen(); vitrine(0); if (gross) tisch(2, true, HOLZ); tisch(2, mal(0.5f), HOLZ); gaeste(1); }
            case COIFFEUR -> { theke(2f, true, false, 0xa83858); for (int i = 0; i < 4; i++) frisierplatz(); bank2(0xa83858); pflanze(); bild(); gaeste(1); }
            case BLUMEN -> { theke(2.2f, true, false, 0x3f8a48); for (int i = 0; i < 4; i++) blumenstand(); for (int i = 0; i < 5; i++) pflanze(); }
            case BUCHLADEN -> { theke(2.2f, true, false, 0x5a4030); for (int i = 0; i < 6; i++) buecher(); gondel(); sofa(); tisch(2, true, HOLZ); gaeste(1); }
            case ELEKTRONIK -> { theke(2.6f, true, false, 0x2848a0); bildschirme(); bildschirme(); bildschirme(); vitrine(1); vitrine(1); vitrine(1); maschine(0x78a8c8); maschine(0x78a8c8); gaeste(2); }
            case POST -> { theke(4.2f, true, false, 0xe8b820); paketregal(); paketregal(); paketregal(); bank2(0xe8b820); automat(); schreibtisch(true, ALLE); gaeste(2); }
            case MUSEUM -> { theke(2f, true, false, 0x6a5040); sammlung(); saurier(); for (int i = 0; i < 5; i++) sockel(i + z.nextInt(3)); gemaelde(5); vitrine(2); vitrine(2); bank2(0x6a2830); wachmann(); gaeste(2); }
            case KINO -> { theke(2.4f, true, true, 0x8a1828); kinokasse(); kinosaal(); automat(); }
            case PIZZERIA -> { theke(3f, true, true, 0x3a7a50); pizzaofen(); for (int i = 0; i < (gross ? 6 : 3); i++) tisch(2, mal(0.6f), 0xc83830); fass(); bild(); bild(); }
            case APOTHEKE -> { theke(3f, true, false, 0x3a9a58); for (int i = 0; i < 4; i++) medikamente(); verbandregal(); bank2(0x3a9a58); pflanze(); gaeste(1); }
            case MUSIKLADEN -> { theke(2.2f, true, false, 0x7a3a98); gitarren(); gitarren(); klavier(); schlagzeug(); gitarren(); spielkasten(); gaeste(1); }
            case GALERIE -> { theke(1.8f, false, false, WEISS); for (int i = 0; i < 4; i++) sockel(i); gemaelde(7); bank2(0x303438); gaeste(3); }
            case BOXCLUB -> { boxring(); for (int i = 0; i < 3; i++) sandsack(); hanteln(); hantelbank(); bank2(0xa82828); automat(); bild(); gaeste(2); }
            case KAPELLE -> { altar(); kirchenbaenke(); klavier(); pflanze(); pflanze(); }
            case ZOOLADEN -> { theke(2.2f, true, false, 0x58a058); for (int i = 0; i < 3; i++) gehege(true); for (int i = 0; i < 3; i++) gehege(false); regal(false, ALLE); gondel(); gaeste(1); }
            case EINSTELLHALLE -> { for (int i = 0; i < 9; i++) parkfeld(); automat(); werkbank(); kisten(); gaeste(1); }
            case SPIELZEUG -> { theke(2.2f, true, false, 0xe87898); for (int i = 0; i < 5; i++) spielzeugregal(); gondel(); spielkasten(); teppich(3, 3); gaeste(1); }
            case SCHREINEREI -> { hobelbank(); hobelbank(); hobelbank(); werkbank(); werkbank(); holzstapel(); holzstapel(); holzstapel(); kisten(); gaeste(2); }
            case BRAUEREI -> { theke(2.8f, true, true, 0x8a5a30); for (int i = 0; i < 5; i++) braukessel(); fass(); fass(); fass(); konsole(); tisch(2, true, HOLZ); gaeste(1); }
            case KITA -> { teppich(4, 3); spielzeugregal(); spielzeugregal(); kajuete(); kajuete(); tisch(2, false, 0xf0c030); tisch(2, false, 0x58c0c8); kueche(); tafel(0x2f5f48); gaeste(2); }
            case BROCKENHAUS -> { theke(2.2f, true, false, 0x7a6a50); sofa(); klavier(); buecher(); schrank(); kommode(); gitarren(); spielzeugregal(); vitrine(2); fernseher(); stehlampe(); stehlampe(); kisten(); gemaelde(2); gaeste(2); }
            case VEREIN -> { theke(3f, true, true, 0x5a4030); konferenz(3); billard(); dartscheibe(); vitrine(2); schrank(); bilder(3); tisch(2, true, HOLZ); gaeste(1); }

            case VERSTECK -> { wandtresor(); wandtresor(); sofainsel(); billard(); fass(); fass(); kisten(); kisten(); kisten(); spielkasten(); int vor = r.plaetze.size; gaeste(5); for (int i = vor; i < r.plaetze.size; i++) { r.plaetze.get(i).wache = true; r.plaetze.get(i).personal = false; } }
            case GROSSRAUM -> { for (int i = 0; i < 4; i++) pultinsel(true); whiteboard(); automat(); aktenschrank(); kueche(); pflanze(); pflanze(); pflanze(); gaeste(2); }
            case SITZUNG -> { konferenz(5); bildschirmwand(2.8f); whiteboard(); kommode(); pflanze(); pflanze(); }
            case SERVER -> { serverreihen(); konsole(); schreibtisch(mal(0.5f), ALLE); }
            case KANTINE -> { theke(4.5f, true, true, 0x9aa6ac); for (int i = 0; i < 8; i++) tisch(2, mal(0.55f), wahl(HELL, HOLZ)); automat(); automat(); pflanze(); gaeste(2); }
            case ARCHIV -> { for (int i = 0; i < 5; i++) aktenschrank(); for (int i = 0; i < 3; i++) paketregal(); schreibtisch(mal(0.5f), ALLE); }
            case CHEFBUERO -> { schreibtisch(mal(0.7f), ALLE); wandtresor(); sofa(); buecher(); vitrine(2); konferenz(3); aquarium(); gemaelde(2); pflanze(); pflanze(); }
            case STUDIO -> { mischpult(); schlagzeug(); gitarren(); klavier(); sofa(); for (int s = 2; s <= 3; s++) for (float v = 0.8f; v < r.d - 0.6f; v += 1.1f) dekor(s, v, 0.7f, 2.3f, 2.9f, 0.08f, heller(r.akzent, 0.5f), false); }
            case WG -> { kueche(); bad(); ruhebett(false); ruhebett(false); kajuete(); sofa(); fernseher(); spielkasten(); schrank(); schreibtisch(mal(0.5f), ALLE); tisch(2, false, HOLZ); bild(); }
            case FAMILIE -> { kueche(); bad(); ruhebett(true); kajuete(); sofa(); fernseher(); spielzeugregal(); schrank(); kommode(); tisch(2, true, HOLZ); bild(); bild(); }
            case ATELIER -> { for (int i = 0; i < 3; i++) staffelei(); gemaelde(3); sockel(3); werkbank(); ruhebett(false); kueche(); pflanze(); }
            case HOTELZIMMER -> { ruhebett(true); bad(); fernseher(); schrank(); schreibtisch(false, ALLE); bild(); }
            case SUITE -> { ruhebett(true); bad(); sofa(); fernseher(); whirlpool(); kommode(); schrank(); cheminee(); wandtresor(); bild(); bild(); pflanze(); }
            case WELLNESS -> { whirlpool(); sauna(); for (int i = 0; i < 4; i++) liege(); bad(); pflanze(); pflanze(); pflanze(); gaeste(1); }
            case STATION -> { for (int i = 0; i < 5; i++) { krankenbett(false); if (i % 2 == 0) monitor(); } theke(2.4f, false, false, 0xb8d0d4); medikamente(); medikamente(); pflanze(); gaeste(2); }
            case OP -> { optisch(); monitor(); monitor(); medikamente(); medikamente(); labortisch(); }
            case LABOR -> { for (int i = 0; i < 5; i++) labortisch(); medikamente(); whiteboard(); schreibtisch(true, ALLE); monitor(); gaeste(2); }
            case PENTHOUSE, VILLA -> { ruhebett(true); bad(); kueche(); sofa(); fernseher(); klavier(); whirlpool(); cheminee(); billard(); aquarium(); wandtresor(); sockel(3); gemaelde(2); pflanze(); pflanze(); }
            case SKYBAR -> { bartresen(); theke(3f, true, true, 0x3a2a48); for (int i = 0; i < 4; i++) tisch(2, mal(0.7f), 0x302838); klavier(); sofa(); sofa(); pflanze(); pflanze(); gaeste(3); }
            case SCHLAFZIMMER -> { ruhebett(true); bad(); schrank(); kommode(); if (mal(0.6f)) kajuete(); else schreibtisch(false, ALLE); if (mal(0.5f)) buecher(); bild(); bild(); }
            default -> { }
        }
    }

    void wachmann() { int vor = r.plaetze.size; gaeste(1); if (r.plaetze.size > vor) { r.plaetze.peek().wache = true; r.plaetze.peek().personal = true; } }
    void verbandregal() {
        if (!wand(1f, 0.45f, 0.8f, ALLE)) return;
        q(0, 1f, 0, 0.42f, 0, 0.9f, WEISS); q(0, 0.42f, 0.08f, 0.34f, 0.9f, 1.2f, WEISS); q(0, 0.24f, 0.34f, 0.35f, 1.02f, 1.08f, 0xd02828); q(0, 0.07f, 0.34f, 0.35f, 0.94f, 1.16f, 0xd02828); fest(0, 1f, 0, 0.42f, 0.95f);
        ding(Art.VERBAND, 0, 0, 0.25f, 1.05f, 0.6f, 0.45f, 0.4f, 1f);
    }
}
