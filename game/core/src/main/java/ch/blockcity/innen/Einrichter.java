package ch.blockcity.innen;

import ch.blockcity.innen.Ding.Art;
import java.util.Random;

/** Ich stelle die Möbel eines Raums auf. Jede Vorlage wählt Stücke, freie Wände und Farben aus dem Zufall des Hauses. */
class Einrichter {
    static final float PI = (float) Math.PI;
    /** Wandseiten: 0 hinten, 1 vorne, 2 links, 3 rechts. */
    static final int HINTEN = 1, VORNE = 2, LINKS = 4, RECHTS = 8, SEITEN = LINKS | RECHTS, ALLE = 15;
    static final int[] WAREN = {0xd84a3a, 0xe8a838, 0x3a9a58, 0x3a78c8, 0xe8e0c8, 0x9a4ab0, 0x58c0c8, 0xe87898};
    static final int DUNKEL = 0x2c2e34, GRAU = 0x8a929a, STAHL = 0x59636c;
    /** Diese drei Töne gibt der Einrichtungsstil einer Wohnung vor. */
    int HOLZ = 0x9a6a40, HELL = 0xe8e6e0, WEISS = 0xf4f4f2;

    final Raum r;
    final Random z;
    float pu, pv;
    boolean beweglich;
    int dreh;
    /** Zimmer, in dem ich gerade Möbel stelle. Ohne Zwischenwände ist es der ganze Raum. */
    float zu0, zu1, zv0, zv1;
    /** Bodenhöhe dieses Zimmers über dem Raumboden. */
    float hoch;
    /** Hohe Möbel stelle ich nicht vor ein Fenster. Je Eintrag: Seite, von, bis. */
    final com.badlogic.gdx.utils.Array<float[]> fenster = new com.badlogic.gdx.utils.Array<>();
    boolean hohesStueck;
    /** Offene Stellen ohne Wand. Möbel, die eine Wand brauchen, stelle ich nicht davor. */
    final com.badlogic.gdx.utils.Array<float[]> luecken = new com.badlogic.gdx.utils.Array<>();

    Einrichter(Raum r) { this.r = r; z = r.z; ganzerRaum(); }
    void ganzerRaum() { zu0 = r.u0; zu1 = r.u1; zv0 = 0; zv1 = r.d; hoch = 0; }

    int wahl(int... x) { return x[z.nextInt(x.length)]; }
    boolean mal(float p) { return z.nextFloat() < p; }

    // ---------- Ausrichten ----------
    float u(float a, float b) { return dreh == 0 ? pu + a : dreh == 1 ? pu - a : dreh == 2 ? pu + b : pu - b; }
    float v(float a, float b) { return dreh == 0 ? pv - b : dreh == 1 ? pv + b : dreh == 2 ? pv + a : pv - a; }
    /** Blick nach vorne (+b) als Weltwinkel. */
    float blick() {
        float du = dreh == 2 ? 1 : dreh == 3 ? -1 : 0, dv = dreh == 0 ? -1 : dreh == 1 ? 1 : 0;
        return (float) Math.atan2(du * r.t.tx + dv * r.t.nx, du * r.t.tz + dv * r.t.nz);
    }

    /** Quader im Möbel: Mitte a, Breite w, Tiefe b0..b1, Höhe y0..y1. */
    void q(float a, float w, float b0, float b1, float y0, float y1, int farbe) { q(a, w, b0, b1, y0, y1, farbe, false); }
    void q(float a, float w, float b0, float b1, float y0, float y1, int farbe, boolean licht) {
        Raum.Kasten k = new Raum.Kasten(u(a - w / 2, b0), y0 + hoch, v(a - w / 2, b0), u(a + w / 2, b1), y1 + hoch, v(a + w / 2, b1), farbe, licht);
        k.beweglich = beweglich;
        r.kaesten.add(k);
    }
    void fest(float a, float w, float b0, float b1, float top) { fest(a, w, b0, b1, 0, top); }
    void fest(float a, float w, float b0, float b1, float y0, float top) {
        float ua = u(a - w / 2, b0), ub = u(a + w / 2, b1), va = v(a - w / 2, b0), vb = v(a + w / 2, b1);
        r.koerper(Math.min(ua, ub), y0 + hoch, Math.min(va, vb), Math.max(ua, ub), top + hoch, Math.max(va, vb));
    }
    Ding ding(Art art, int wert, float a, float b, float y, float w, float hoch, float tief, float vor) {
        Ding x = new Ding(art, wert);
        x.x = r.t.weltX(u(a, b), v(a, b)); x.z = r.t.weltZ(u(a, b), v(a, b)); x.y = y + hoch + r.t.basis;
        boolean quer = (dreh >= 2) != (r.t.tx == 0);
        x.hx = (quer ? tief : w) / 2; x.hz = (quer ? w : tief) / 2; x.hy = hoch / 2;
        x.vorU = u(a, vor); x.vorV = v(a, vor);
        x.yaw = blick();
        r.dinge.add(x);
        return x;
    }
    Raum.Platz figur(float a, float b, boolean personal) {
        Raum.Platz p = new Raum.Platz();
        p.u = u(a, b); p.v = v(a, b); p.yaw = blick(); p.personal = personal;
        r.plaetze.add(p);
        return p;
    }

    boolean rechteck(float w, float t, float frei) {
        float ua = u(-w / 2, 0), ub = u(w / 2, t), va = v(-w / 2, 0), vb = v(w / 2, t);
        float[] f = null;
        if (frei > 0) {
            float fa = u(-w / 2, t), fb = u(w / 2, t + frei), ga = v(-w / 2, t), gb = v(w / 2, t + frei);
            f = new float[]{Math.min(fa, fb), Math.min(ga, gb), Math.max(fa, fb), Math.max(ga, gb)};
        }
        return r.passt(Math.min(ua, ub), Math.min(va, vb), Math.max(ua, ub), Math.max(va, vb), f);
    }

    /** Sucht einen Platz an einer Wand. frei = Bewegungsraum davor. */
    boolean wand(float w, float tief, float frei, int seiten) {
        int start = z.nextInt(4);
        for (int k = 0; k < 4; k++) {
            int s = (start + k) % 4;
            if ((seiten & (1 << s)) == 0) continue;
            float lo = s < 2 ? zu0 : zv0, hi = s < 2 ? zu1 : zv1;
            int n = (int) ((hi - lo - w) / 0.25f + 0.01f);
            if (n < 0) continue;
            int o = seiten == HINTEN ? n / 2 : mal(0.5f) ? 0 : n;
            for (int i = 0; i <= 2 * n; i++) {
                int stelle = o + (i % 2 == 0 ? i / 2 : -(i + 1) / 2);
                if (stelle < 0 || stelle > n) continue;
                float m = lo + w / 2 + stelle * 0.25f;
                dreh = s;
                pu = s < 2 ? m : s == 2 ? zu0 : zu1;
                pv = s == 0 ? zv1 : s == 1 ? zv0 : m;
                if (hohesStueck && vorFenster(s, m - w / 2, m + w / 2) || vorLuecke(s, m - w / 2, m + w / 2)) continue;
                if (rechteck(w, tief, frei)) return true;
            }
        }
        return false;
    }

    boolean vorFenster(int s, float a, float b) {
        for (float[] f : fenster) if (f[0] == s && a < f[2] - 0.15f && b > f[1] + 0.15f) return true;
        return false;
    }

    boolean vorLuecke(int s, float a, float b) {
        for (int i = 0; i < luecken.size; i++) { float[] f = luecken.get(i); if (f[0] == s && Math.min(b, f[2]) - Math.max(a, f[1]) > 0.3f) return true; }
        return false;
    }

    /** Sucht einen Platz frei im Raum mit Durchgang rundherum. */
    boolean insel(float w, float tief) {
        dreh = 0;
        int nu = (int) ((zu1 - zu0 - w - 1.8f) / 0.5f), nv = (int) ((zv1 - zv0 - tief - 1.8f) / 0.5f);
        if (nu < 0 || nv < 0) return false;
        int start = z.nextInt((nu + 1) * (nv + 1));
        for (int k = 0; k < (nu + 1) * (nv + 1); k++) {
            int i = (start + k * 7) % ((nu + 1) * (nv + 1));
            pu = zu0 + 0.9f + w / 2 + (i % (nu + 1)) * 0.5f;
            pv = zv1 - 0.9f - (i / (nu + 1)) * 0.5f;
            if (r.passt(pu - w / 2 - 0.45f, pv - tief - 0.45f, pu + w / 2 + 0.45f, pv + 0.45f, null)) return true;
        }
        return false;
    }

    void dekor(int s, float m, float w, float y0, float y1, float dick, int farbe, boolean licht) {
        if (s == 0 && r.treppe != null && r.t.stock == 0 && zv1 == r.d && y0 < 2.4f && Math.abs(m - r.treppeU) < w / 2 + 0.75f) return; // dort ist die Tür zum Treppenhaus
        dreh = s;
        pu = s < 2 ? m : s == 2 ? zu0 : zu1;
        pv = s == 0 ? zv1 : s == 1 ? zv0 : m;
        q(0, w, 0.0f, dick, y0, y1, farbe, licht);
    }

    // ---------- Möbel ----------
    void bett() {
        if (!wand(1.7f, 2.2f, 0.7f, HINTEN | SEITEN)) return;
        int d = wahl(0x3a68a8, 0xb04a4a, 0x5a8a5a, 0xd8c8a0, 0x7a5a98);
        q(0, 1.7f, 0, 0.12f, 0.1f, 1.05f, HOLZ); q(0, 1.6f, 0.12f, 2.2f, 0.1f, 0.4f, HOLZ);
        q(0, 1.5f, 0.15f, 2.12f, 0.4f, 0.58f, WEISS); q(0, 1.54f, 0.75f, 2.16f, 0.45f, 0.64f, d);
        q(-0.38f, 0.6f, 0.2f, 0.58f, 0.58f, 0.7f, WEISS); q(0.38f, 0.6f, 0.2f, 0.58f, 0.58f, 0.7f, WEISS);
        fest(0, 1.7f, 0, 2.2f, 0.6f);
    }
    void schrank() {
        if (!wand(1.5f, 0.6f, 0.8f, ALLE)) return;
        int f = wahl(HOLZ, 0x6a4a34, 0xd8d4c8);
        q(0, 1.5f, 0.02f, 0.56f, 0, 2.05f, f); q(-0.37f, 0.7f, 0.56f, 0.6f, 0.08f, 1.98f, heller(f, 1.12f)); q(0.37f, 0.7f, 0.56f, 0.6f, 0.08f, 1.98f, heller(f, 1.12f));
        q(-0.07f, 0.04f, 0.6f, 0.64f, 0.9f, 1.15f, GRAU); q(0.07f, 0.04f, 0.6f, 0.64f, 0.9f, 1.15f, GRAU);
        fest(0, 1.5f, 0, 0.6f, 2.05f);
        ding(Art.DURCHSUCHEN, 0, 0, 0.4f, 1.2f, 1.4f, 1.6f, 0.5f, 1.1f);
    }
    void kommode() {
        if (!wand(1.3f, 0.5f, 0.7f, ALLE)) return;
        int f = wahl(HOLZ, 0x5a4a3c, 0xc8b088);
        q(0, 1.3f, 0.02f, 0.46f, 0.08f, 0.9f, f);
        for (int i = 0; i < 3; i++) { q(0, 1.2f, 0.46f, 0.5f, 0.14f + i * 0.25f, 0.35f + i * 0.25f, heller(f, 1.15f)); q(0, 0.2f, 0.5f, 0.53f, 0.23f + i * 0.25f, 0.27f + i * 0.25f, DUNKEL); }
        q(-0.35f, 0.25f, 0.1f, 0.35f, 0.9f, 1.15f, r.akzent); q(0.3f, 0.35f, 0.15f, 0.2f, 0.9f, 1.25f, 0xd8c070);
        fest(0, 1.3f, 0, 0.5f, 0.95f);
        ding(Art.DURCHSUCHEN, 1, 0, 0.35f, 0.6f, 1.2f, 0.8f, 0.4f, 1f);
    }
    void sofa() {
        if (!wand(2.2f, 2.3f, 0.5f, ALLE)) return;
        int f = wahl(0x4a5a78, 0x8a4038, 0x6a7a50, 0x8a8078, 0xc07838);
        q(0, 2.2f, 0.05f, 0.3f, 0.1f, 0.95f, f); q(0, 2.2f, 0.3f, 0.95f, 0.1f, 0.45f, heller(f, 1.1f));
        q(-1f, 0.2f, 0.3f, 0.95f, 0.1f, 0.65f, f); q(1f, 0.2f, 0.3f, 0.95f, 0.1f, 0.65f, f);
        q(-0.5f, 0.45f, 0.3f, 0.45f, 0.45f, 0.8f, r.akzent);
        fest(0, 2.2f, 0, 0.95f, 0.6f);
        q(0, 2.6f, 0.7f, 2.3f, 0.07f, 0.085f, heller(r.akzent, 0.8f));
        q(0, 1.1f, 1.5f, 2.05f, 0.36f, 0.43f, HOLZ); q(-0.45f, 0.08f, 1.55f, 2f, 0, 0.36f, DUNKEL); q(0.45f, 0.08f, 1.55f, 2f, 0, 0.36f, DUNKEL);
        fest(0, 1.1f, 1.5f, 2.05f, 0.43f);
        if (mal(0.7f)) { Raum.Platz p = figur(0.35f, 0.72f, false); p.sitzt = true; }
    }
    void fernseher() {
        if (!wand(1.7f, 0.5f, 1f, ALLE)) return;
        q(0, 1.7f, 0.05f, 0.45f, 0.05f, 0.5f, 0x4a3a30); q(0, 0.3f, 0.2f, 0.3f, 0.5f, 0.6f, DUNKEL);
        q(0, 1.35f, 0.2f, 0.27f, 0.6f, 1.35f, 0x15171a); q(0, 1.25f, 0.27f, 0.28f, 0.65f, 1.3f, wahl(0x3a78c8, 0x48a878, 0xc86a3a), true);
        fest(0, 1.7f, 0, 0.5f, 1.35f);
    }
    void kueche() {
        if (!wand(2.9f, 0.7f, 0.9f, ALLE)) return;
        int f = wahl(WEISS, 0x5a8078, 0xb84838, 0xd8b868);
        q(0.45f, 2f, 0.02f, 0.62f, 0.08f, 0.88f, f); q(0.45f, 2f, 0, 0.66f, 0.88f, 0.94f, 0x4a4844);
        for (int i = 0; i < 3; i++) q(-0.2f + i * 0.65f, 0.04f, 0.62f, 0.65f, 0.55f, 0.75f, DUNKEL);
        q(0.45f, 2f, 0, 0.35f, 1.45f, 2.05f, heller(f, 0.95f)); q(1.05f, 0.5f, 0.1f, 0.55f, 0.94f, 0.96f, 0x101214); q(0, 0.5f, 0.15f, 0.5f, 0.93f, 0.95f, GRAU);
        q(-1f, 0.75f, 0.02f, 0.66f, 0, 1.9f, 0xd4d8dc); q(-0.7f, 0.04f, 0.66f, 0.7f, 0.9f, 1.4f, STAHL); q(-1f, 0.75f, 0.66f, 0.665f, 1.2f, 1.23f, STAHL);
        fest(0.45f, 2f, 0, 0.66f, 0.94f); fest(-1f, 0.75f, 0, 0.66f, 1.9f);
        ding(Art.DURCHSUCHEN, 2, -1f, 0.5f, 1.1f, 0.7f, 1.4f, 0.4f, 1.2f);
    }
    boolean tisch(int stuehle, boolean gast, int platte) {
        if (!insel(1.3f, stuehle > 2 ? 2.1f : 1.9f)) return false;
        float m = 1f;
        q(0, 1.1f, m - 0.4f, m + 0.4f, 0.7f, 0.76f, platte); q(0, 0.14f, m - 0.07f, m + 0.07f, 0, 0.7f, DUNKEL); q(0, 0.6f, m - 0.25f, m + 0.25f, 0, 0.05f, DUNKEL);
        q(0.2f, 0.12f, m - 0.1f, m + 0.02f, 0.76f, 0.88f, r.akzent); q(-0.25f, 0.24f, m, m + 0.24f, 0.76f, 0.78f, WEISS);
        fest(0, 1.1f, m - 0.4f, m + 0.4f, 0.76f);
        stuhl(0, 0.05f, 1); stuhl(0, 1.95f, -1);
        if (gast) {
            Raum.Platz p = figur(0, 0.28f, false); p.sitzt = true;
            if (mal(0.5f)) { p = figur(0, 1.72f, false); p.sitzt = true; p.yaw += PI; }
        }
        return true;
    }
    /** Stuhl mit Lehne bei b, Sitzfläche in Richtung s. */
    void stuhl(float a, float b, int s) {
        int f = heller(r.akzent, 0.85f);
        q(a, 0.44f, Math.min(b, b + 0.45f * s), Math.max(b, b + 0.45f * s), 0.4f, 0.46f, f); q(a, 0.44f, Math.min(b, b + 0.06f * s), Math.max(b, b + 0.06f * s), 0.46f, 0.92f, f);
        q(a - 0.18f, 0.05f, Math.min(b, b + 0.42f * s), Math.max(b, b + 0.42f * s), 0, 0.4f, DUNKEL); q(a + 0.18f, 0.05f, Math.min(b, b + 0.42f * s), Math.max(b, b + 0.42f * s), 0, 0.4f, DUNKEL);
    }
    boolean schreibtisch(boolean besetzt, int seiten) {
        if (!wand(1.6f, 1.7f, 0.4f, seiten)) return false;
        pult();
        stuhl(0, 1.5f, -1);
        if (besetzt) { Raum.Platz p = figur(0, 1.25f, false); p.sitzt = true; p.yaw += PI; }
        return true;
    }
    void pult() {
        q(0, 1.6f, 0.05f, 0.75f, 0.7f, 0.76f, HOLZ); q(-0.72f, 0.08f, 0.1f, 0.7f, 0, 0.7f, STAHL); q(0.55f, 0.42f, 0.1f, 0.7f, 0.05f, 0.7f, heller(HOLZ, 0.8f));
        q(-0.1f, 0.62f, 0.15f, 0.2f, 0.88f, 1.26f, 0x1c1e22); q(-0.1f, 0.56f, 0.2f, 0.21f, 0.91f, 1.23f, wahl(0x4a90d8, 0x68b888, 0xd8d8e8), true); q(-0.1f, 0.12f, 0.13f, 0.25f, 0.76f, 0.88f, 0x1c1e22);
        q(-0.1f, 0.5f, 0.42f, 0.58f, 0.76f, 0.785f, DUNKEL); q(0.55f, 0.25f, 0.3f, 0.6f, 0.76f, 0.8f, WEISS);
        fest(0, 1.6f, 0.05f, 0.75f, 0.9f);
    }
    void buecher() {
        if (!wand(1.8f, 0.45f, 0.8f, ALLE)) return;
        gestell(1.8f, HOLZ);
        for (int e = 0; e < 4; e++) { float a = -0.82f; while (a < 0.75f) { float b = 0.09f + z.nextFloat() * 0.14f; q(a + b / 2, b - 0.01f, 0.08f, 0.32f, 0.14f + e * 0.5f, 0.44f + e * 0.5f + z.nextFloat() * 0.08f, WAREN[z.nextInt(8)]); a += b; } }
        fest(0, 1.8f, 0, 0.45f, 2.1f);
    }
    void gestell(float w, int f) {
        q(0, w, 0, 0.05f, 0, 2.1f, heller(f, 0.75f)); q(-w / 2 + 0.03f, 0.06f, 0.05f, 0.42f, 0, 2.1f, f); q(w / 2 - 0.03f, 0.06f, 0.05f, 0.42f, 0, 2.1f, f);
        for (int e = 0; e < 5; e++) q(0, w - 0.1f, 0.05f, 0.42f, 0.06f + e * 0.5f, 0.12f + e * 0.5f, f);
    }
    /** Verkaufsregal. mitEssen: die drei Esswaren stehen als eigene Ware auf Augenhöhe. */
    boolean regal(boolean mitEssen, int seiten) {
        if (!wand(2.1f, 0.5f, 1f, seiten)) return false;
        gestell(2.1f, HELL);
        for (int e = 0; e < 4; e++) for (int i = 0; i < 6; i++) {
            if (mitEssen && e == 2) continue;
            q(-0.8f + i * 0.32f, 0.22f, 0.1f, 0.36f, 0.12f + e * 0.5f, 0.3f + e * 0.5f + z.nextFloat() * 0.12f, WAREN[(i / 2 + e * 3) % 8]);
        }
        fest(0, 2.1f, 0, 0.45f, 2.1f);
        if (mitEssen) for (int i = 0; i < 3; i++) { float a = -0.65f + i * 0.65f; essen(i, a, 0.15f, 1.12f); ding(Art.ESSEN, i, a, 0.26f, 1.25f, 0.5f, 0.35f, 0.4f, 1.05f); }
        return true;
    }
    void essen(int i, float a, float b, float y) {
        if (i == 0) { q(a, 0.34f, b, b + 0.2f, y, y + 0.06f, 0xe0b060); q(a, 0.36f, b, b + 0.21f, y + 0.06f, y + 0.09f, 0x58a840); q(a, 0.33f, b, b + 0.19f, y + 0.09f, y + 0.12f, 0xd84838); q(a, 0.34f, b, b + 0.2f, y + 0.12f, y + 0.18f, 0xe0b060); }
        else if (i == 1) { q(a - 0.06f, 0.24f, b, b + 0.2f, y, y + 0.13f, 0xd8a058); q(a - 0.06f, 0.2f, b + 0.02f, b + 0.18f, y + 0.13f, y + 0.2f, 0x8a4a28); q(a - 0.06f, 0.2f, b + 0.05f, b + 0.12f, y + 0.2f, y + 0.23f, 0x68b048); q(a + 0.16f, 0.12f, b + 0.03f, b + 0.15f, y, y + 0.24f, 0xc82828); }
        else { q(a - 0.07f, 0.12f, b, b + 0.12f, y, y + 0.27f, 0x38c8e0); q(a - 0.07f, 0.1f, b, b + 0.125f, y + 0.1f, y + 0.18f, 0xf0e040); q(a + 0.12f, 0.2f, b, b + 0.08f, y, y + 0.08f, 0x7a3a98); }
    }
    /** Theke mit Kasse und Personal dahinter. */
    boolean theke(float w, boolean kasse, boolean glas, int farbe) {
        for (float b = Math.min(w, r.u1 - r.u0 - 1.2f); b >= 1.6f; b -= 0.5f) {
            if (!wand(b, 1.85f, 1f, HINTEN) && !wand(b, 1.85f, 1f, SEITEN)) continue;
            q(0, b, 1.2f, 1.8f, 0, 0.98f, farbe); q(0, b + 0.06f, 1.15f, 1.85f, 0.98f, 1.05f, heller(farbe, 0.6f)); q(0, b - 0.2f, 1.8f, 1.83f, 0.2f, 0.75f, heller(farbe, 1.25f));
            fest(0, b, 1.2f, 1.8f, 1.05f);
            q(0, b, 0, 0.3f, 1.35f, 1.42f, HOLZ);
            for (float a = -b / 2 + 0.2f; a < b / 2 - 0.1f; a += 0.3f) q(a, 0.14f, 0.08f, 0.22f, 1.42f, 1.62f + z.nextFloat() * 0.15f, WAREN[z.nextInt(8)]);
            figur(kasse ? b / 2 - 0.55f : 0, 0.75f, true);
            if (kasse) {
                float a = b / 2 - 0.45f;
                q(a, 0.42f, 1.3f, 1.65f, 1.05f, 1.2f, DUNKEL); q(a, 0.36f, 1.32f, 1.42f, 1.2f, 1.42f, 0x1a2024); q(a, 0.3f, 1.42f, 1.425f, 1.24f, 1.39f, 0x60d890, true);
                ding(Art.KASSE, 0, a, 1.5f, 1.25f, 0.55f, 0.5f, 0.5f, 2.4f);
            }
            if (glas) for (int i = 0; i < 3 && -b / 2 + 0.35f + i * 0.55f < b / 2 - 0.9f; i++) {
                float a = -b / 2 + 0.35f + i * 0.55f;
                q(a, 0.46f, 1.35f, 1.7f, 1.05f, 1.08f, WEISS); essen(i, a, 1.42f, 1.08f);
                ding(Art.ESSEN, i, a, 1.5f, 1.2f, 0.5f, 0.35f, 0.4f, 2.4f);
            }
            return true;
        }
        return false;
    }
    void automat() {
        if (!wand(1f, 0.75f, 0.9f, ALLE)) return;
        int f = wahl(0xc83030, 0x3068c0, 0x30a060);
        q(0, 1f, 0.02f, 0.7f, 0, 1.95f, f); q(-0.12f, 0.62f, 0.7f, 0.72f, 0.6f, 1.75f, 0x203038); q(0.36f, 0.16f, 0.7f, 0.73f, 1.1f, 1.4f, 0x80e0a0, true);
        for (int e = 0; e < 4; e++) for (int i = 0; i < 3; i++) q(-0.32f + i * 0.2f, 0.12f, 0.72f, 0.74f, 0.68f + e * 0.27f, 0.86f + e * 0.27f, WAREN[(e * 3 + i) % 8]);
        q(-0.12f, 0.5f, 0.7f, 0.74f, 0.2f, 0.42f, DUNKEL);
        fest(0, 1f, 0, 0.72f, 1.95f);
        ding(Art.ESSEN, wahl(0, 2), 0, 0.6f, 1.15f, 0.9f, 1.4f, 0.4f, 1.2f);
    }
    void pflanze() {
        if (!wand(0.6f, 0.6f, 0, ALLE)) return;
        q(0, 0.42f, 0.09f, 0.51f, 0, 0.42f, wahl(0xb06040, 0xe0e0e0, 0x505860)); q(0, 0.1f, 0.25f, 0.35f, 0.42f, 0.8f, 0x6a4a30);
        q(0, 0.56f, 0.04f, 0.56f, 0.75f, 1.2f, 0x3f8a48); q(0.05f, 0.36f, 0.12f, 0.46f, 1.2f, 1.55f, 0x55a458);
        fest(0, 0.5f, 0.05f, 0.55f, 1.2f);
    }
    void kisten() { kisten(true); }
    void kisten(boolean durchsuchbar) {
        if (!wand(2f, 1.1f, 0.9f, ALLE)) return;
        q(0, 2f, 0.05f, 1.05f, 0, 0.14f, 0xa07848);
        float a = -0.5f;
        for (int i = 0; i < 2; i++, a += 1f) { int e = 1 + z.nextInt(2); for (int k = 0; k < e; k++) { q(a, 0.86f, 0.12f, 0.98f, 0.14f + k * 0.8f, 0.92f + k * 0.8f, wahl(0xc09058, 0xb08048, 0x587898)); q(a, 0.88f, 0.5f, 0.6f, 0.14f + k * 0.8f, 0.93f + k * 0.8f, 0xe0c890); } fest(a, 0.9f, 0.1f, 1f, 0.14f + e * 0.8f); }
        if (mal(0.35f) && durchsuchbar) ding(Art.DURCHSUCHEN, 3, 0.5f, 0.6f, 0.8f, 0.9f, 1f, 0.8f, 1.5f);
    }
    void hochregal() {
        if (!wand(3f, 0.9f, 1.2f, SEITEN | HINTEN)) return;
        float top = Math.min(r.h - 0.4f, 3.4f);
        for (int s = -1; s <= 1; s++) q(s * 1.45f, 0.1f, 0.05f, 0.85f, 0, top, 0x2f62b0);
        for (float y = 0.15f; y < top - 0.5f; y += 1.05f) { q(0, 3f, 0.05f, 0.85f, y, y + 0.1f, 0xe08828); for (int i = 0; i < 4; i++) if (mal(0.8f)) q(-1.05f + i * 0.7f, 0.56f, 0.15f, 0.75f, y + 0.1f, y + 0.55f + z.nextFloat() * 0.3f, wahl(0xc09058, 0xa87848, 0x90a0a8, 0x587898)); }
        fest(0, 3f, 0, 0.9f, top);
    }
    void werkbank() {
        if (!wand(2.2f, 0.75f, 0.9f, ALLE)) return;
        q(0, 2.2f, 0.05f, 0.75f, 0.82f, 0.92f, 0xb88850); q(-0.7f, 0.6f, 0.1f, 0.7f, 0, 0.82f, 0xb83030); q(0.95f, 0.12f, 0.1f, 0.7f, 0, 0.82f, STAHL);
        q(0, 2.1f, 0, 0.05f, 1.1f, 2f, 0x6a7078);
        for (int i = 0; i < 6; i++) q(-0.85f + i * 0.34f, 0.07f, 0.05f, 0.09f, 1.3f, 1.55f + (i % 3) * 0.12f, wahl(0xd03030, 0xe0b030, 0xc8ccd0));
        q(0.4f, 0.3f, 0.3f, 0.55f, 0.92f, 1.15f, STAHL);
        fest(0, 2.2f, 0, 0.75f, 0.95f);
        ding(Art.DURCHSUCHEN, 4, -0.5f, 0.5f, 0.9f, 1f, 0.6f, 0.5f, 1.25f);
    }
    void laufband() {
        if (!insel(0.9f, 1.8f)) return;
        q(0, 0.8f, 0, 1.8f, 0.05f, 0.18f, DUNKEL); q(0, 0.55f, 0.1f, 1.75f, 0.18f, 0.2f, 0x484c52); q(-0.37f, 0.07f, 1.5f, 1.58f, 0.18f, 1.2f, STAHL); q(0.37f, 0.07f, 1.5f, 1.58f, 0.18f, 1.2f, STAHL);
        q(0, 0.8f, 1.5f, 1.62f, 1.1f, 1.35f, 0x202428); q(0, 0.4f, 1.49f, 1.5f, 1.16f, 1.3f, 0x50c0e0, true);
        fest(0, 0.85f, 1.42f, 1.65f, 1.35f);
        ding(Art.TRAINIEREN, 0, 0, 1.5f, 1.1f, 0.8f, 0.7f, 0.4f, 0.8f);
    }
    void hantelbank() {
        if (!insel(1.7f, 1.5f)) return;
        q(0, 0.4f, 0.1f, 1.4f, 0.38f, 0.5f, 0xb02828); q(0, 0.3f, 0.2f, 1.3f, 0, 0.38f, DUNKEL); q(-0.55f, 0.08f, 0.2f, 0.3f, 0, 1.1f, STAHL); q(0.55f, 0.08f, 0.2f, 0.3f, 0, 1.1f, STAHL);
        q(0, 1.7f, 0.22f, 0.27f, 1.05f, 1.1f, 0xc8ccd0); q(-0.72f, 0.12f, 0.02f, 0.47f, 0.85f, 1.3f, 0x181a1e); q(0.72f, 0.12f, 0.02f, 0.47f, 0.85f, 1.3f, 0x181a1e);
        fest(0, 1.6f, 0.05f, 1.4f, 1f);
        ding(Art.TRAINIEREN, 1, 0, 0.7f, 0.8f, 1.2f, 0.8f, 1f, 1.7f);
    }
    void hanteln() {
        if (!wand(2f, 0.55f, 0.6f, ALLE)) return;
        for (int e = 0; e < 2; e++) { q(0, 2f, 0.1f, 0.5f, 0.35f + e * 0.45f, 0.4f + e * 0.45f, STAHL); for (int i = 0; i < 6; i++) { q(-0.8f + i * 0.32f, 0.2f, 0.14f, 0.46f, 0.4f + e * 0.45f, 0.54f + e * 0.45f, i % 2 == 0 ? 0x202226 : 0xb02828); } }
        q(-0.95f, 0.08f, 0.1f, 0.5f, 0, 0.9f, DUNKEL); q(0.95f, 0.08f, 0.1f, 0.5f, 0, 0.9f, DUNKEL);
        fest(0, 2f, 0.05f, 0.5f, 1f);
    }
    void maschine(int farbe) {
        if (!wand(0.8f, 0.75f, 0.7f, ALLE)) return;
        q(0, 0.76f, 0.03f, 0.7f, 0, 0.95f, WEISS); q(0, 0.48f, 0.7f, 0.73f, 0.25f, 0.72f, STAHL); q(0, 0.36f, 0.73f, 0.74f, 0.31f, 0.66f, farbe); q(0.2f, 0.2f, 0.7f, 0.72f, 0.82f, 0.9f, 0x50d080, true);
        fest(0, 0.8f, 0, 0.72f, 0.95f);
    }
    void spielkasten() {
        if (!wand(0.9f, 0.9f, 0.9f, ALLE)) return;
        int f = WAREN[z.nextInt(8)];
        q(0, 0.85f, 0.05f, 0.55f, 0, 1.95f, f); q(0, 0.85f, 0.55f, 0.88f, 0, 0.95f, f); q(0, 0.7f, 0.55f, 0.57f, 1.05f, 1.6f, wahl(0x40e0c0, 0xf060a0, 0xf0d040), true);
        q(0, 0.75f, 0.55f, 0.6f, 1.68f, 1.9f, 0xf8f0a0, true); q(0, 0.7f, 0.58f, 0.85f, 0.95f, 0.99f, DUNKEL); q(-0.18f, 0.06f, 0.68f, 0.74f, 0.99f, 1.12f, 0xe03030); q(0.15f, 0.08f, 0.68f, 0.76f, 0.99f, 1.02f, 0xf0f040);
        fest(0, 0.9f, 0, 0.88f, 1.95f);
        ding(Art.SPIELEN, 0, 0, 0.7f, 1.2f, 0.8f, 1f, 0.5f, 1.35f);
    }
    void dartscheibe() {
        if (!wand(1.2f, 2.2f, 1.2f, ALLE)) return;
        q(0, 0.95f, 0, 0.05f, 1.2f, 2.15f, 0x3a2416); q(0, 0.6f, 0.05f, 0.08f, 1.38f, 1.98f, 0x141414);
        q(0, 0.46f, 0.08f, 0.085f, 1.45f, 1.91f, 0xe8dcb8); q(0, 0.42f, 0.085f, 0.09f, 1.6f, 1.76f, 0x1f8a48); q(0, 0.16f, 0.086f, 0.092f, 1.47f, 1.89f, 0xb82a22); q(0, 0.08f, 0.09f, 0.1f, 1.64f, 1.72f, 0xf0d040);
        q(0.08f, 0.02f, 0.09f, 0.2f, 1.78f, 1.8f, 0xd8d8e0); q(-0.1f, 0.02f, 0.09f, 0.2f, 1.6f, 1.62f, 0xd8d8e0);
        q(0, 0.9f, 2.05f, 2.1f, 0.075f, 0.08f, 0xf0f0e0);
        ding(Art.SPIELTISCH, 1, 0, 0.1f, 1.65f, 1f, 1f, 0.3f, 1.7f);
    }
    void billard() {
        if (!insel(1.4f, 2.4f)) return;
        q(0, 1.4f, 0, 2.4f, 0.6f, 0.84f, 0x6a3f24); q(0, 1.2f, 0.1f, 2.3f, 0.84f, 0.86f, 0x2f8a55);
        for (int s = -1; s <= 1; s += 2) for (int e = 0; e < 2; e++) q(s * 0.55f, 0.14f, 0.15f + e * 1.95f, 0.3f + e * 1.95f, 0, 0.6f, 0x4a2c18);
        for (int i = 0; i < 7; i++) { float a = -0.4f + z.nextFloat() * 0.8f, b = 0.4f + z.nextFloat() * 1.6f; q(a, 0.08f, b, b + 0.08f, 0.86f, 0.94f, WAREN[i]); }
        fest(0, 1.4f, 0, 2.4f, 0.86f);
        ding(Art.SPIELTISCH, 0, 0, 1.2f, 0.9f, 1.3f, 0.3f, 2.2f, -0.6f);
    }
    boolean krankenbett(boolean heilen) {
        if (!wand(1.3f, 2.2f, 0.7f, HINTEN | SEITEN)) return false;
        q(0, 1f, 0.05f, 2.1f, 0.35f, 0.5f, 0xb8c4cc); q(0, 0.95f, 0.08f, 2.05f, 0.5f, 0.64f, WEISS); q(0, 0.97f, 0.8f, 2.08f, 0.52f, 0.67f, 0x78b8d0); q(0, 0.6f, 0.12f, 0.45f, 0.64f, 0.74f, WEISS);
        for (int s = -1; s <= 1; s += 2) { q(s * 0.45f, 0.06f, 0.1f, 0.2f, 0, 0.35f, GRAU); q(s * 0.45f, 0.06f, 1.9f, 2f, 0, 0.35f, GRAU); }
        q(0.6f, 0.05f, 0.1f, 0.15f, 0, 1.8f, GRAU); q(0.6f, 0.18f, 0.08f, 0.16f, 1.5f, 1.78f, 0xc04050);
        fest(0, 1f, 0, 2.1f, 0.65f);
        if (heilen) ding(Art.HEILEN, 0, 0, 1.1f, 0.65f, 1.1f, 0.5f, 1.9f, 2.6f);
        return true;
    }
    void medikamente() {
        if (!wand(1.2f, 0.45f, 0.8f, ALLE)) return;
        q(0, 1.2f, 0, 0.42f, 0, 2f, WEISS); q(0, 1.05f, 0.42f, 0.43f, 1f, 1.9f, 0xa8d0dc); q(0, 0.3f, 0.43f, 0.45f, 0.45f, 0.55f, 0xd02828); q(0, 0.1f, 0.43f, 0.45f, 0.35f, 0.65f, 0xd02828);
        fest(0, 1.2f, 0, 0.45f, 2f);
        ding(Art.DURCHSUCHEN, 5, 0, 0.35f, 1.2f, 1.1f, 1.6f, 0.4f, 1f);
    }
    void bank2(int farbe) {
        if (!wand(2f, 0.65f, 0.8f, ALLE)) return;
        for (int i = 0; i < 3; i++) { q(-0.65f + i * 0.65f, 0.55f, 0.1f, 0.6f, 0.38f, 0.46f, farbe); q(-0.65f + i * 0.65f, 0.55f, 0.05f, 0.12f, 0.46f, 0.95f, farbe); }
        q(0, 1.9f, 0.3f, 0.4f, 0.28f, 0.38f, STAHL); q(-0.8f, 0.08f, 0.15f, 0.55f, 0, 0.28f, STAHL); q(0.8f, 0.08f, 0.15f, 0.55f, 0, 0.28f, STAHL);
        fest(0, 2f, 0.05f, 0.6f, 0.5f);
        if (mal(0.6f)) { Raum.Platz p = figur(-0.65f + z.nextInt(3) * 0.65f, 0.36f, false); p.sitzt = true; }
    }
    void stroh() {
        if (!wand(2.2f, 1.4f, 0.5f, ALLE)) return;
        for (int e = 0; e < 2; e++) for (int i = 0; i < 2 - e; i++) { float a = (i - (1 - e) * 0.5f) * 1.1f; q(a, 1.05f, 0.1f, 1.3f, e * 0.75f, 0.72f + e * 0.75f, e == 0 ? 0xd8b850 : 0xe4c860); q(a, 1.07f, 0.65f, 0.72f, e * 0.75f, 0.74f + e * 0.75f, 0xa07830); }
        fest(0, 2.2f, 0.1f, 1.3f, 0.75f);
    }
    void fass() {
        if (!wand(1.2f, 1.1f, 0.5f, ALLE)) return;
        q(0, 1.1f, 0.1f, 1f, 0.25f, 1.15f, 0x8a5a34); q(0, 0.9f, 0.05f, 1.05f, 0.15f, 1.25f, 0x9a683c); q(0, 1.12f, 0.25f, 0.33f, 0.23f, 1.17f, STAHL); q(0, 1.12f, 0.77f, 0.85f, 0.23f, 1.17f, STAHL); q(0, 0.1f, 1.05f, 1.15f, 0.4f, 0.5f, 0xc8a040);
        q(-0.4f, 0.15f, 0.2f, 0.9f, 0, 0.25f, HOLZ); q(0.4f, 0.15f, 0.2f, 0.9f, 0, 0.25f, HOLZ);
        fest(0, 1.15f, 0.05f, 1.05f, 1.2f);
    }
    void konsole() {
        if (!wand(2.4f, 0.9f, 1f, ALLE)) return;
        q(0, 2.4f, 0.05f, 0.85f, 0, 0.8f, 0x46525c); q(0, 2.4f, 0.05f, 0.5f, 0.8f, 1f, 0x35404a);
        for (int i = 0; i < 3; i++) { q(-0.75f + i * 0.75f, 0.68f, 0.1f, 0.16f, 1.05f, 1.55f, 0x15181c); q(-0.75f + i * 0.75f, 0.6f, 0.16f, 0.17f, 1.1f, 1.5f, wahl(0x30c080, 0x3890d8, 0xd8a030), true); }
        for (int i = 0; i < 9; i++) q(-0.96f + i * 0.24f, 0.08f, 0.62f, 0.7f, 0.8f, 0.84f, WAREN[z.nextInt(8)], true);
        fest(0, 2.4f, 0, 0.85f, 1f);
    }
    void bild() {
        int s = z.nextInt(4);
        if (s == 1) return;
        float lo = s < 2 ? zu0 : zv0, hi = s < 2 ? zu1 : zv1, m = lo + 0.8f + z.nextFloat() * (hi - lo - 1.6f);
        dekor(s, m, 1.1f, 1.45f, 2.15f, 0.03f, 0x4a3828, false); dekor(s, m, 0.98f, 1.51f, 2.09f, 0.04f, WAREN[z.nextInt(8)], false); dekor(s, m + 0.1f, 0.5f, 1.51f, 1.75f, 0.045f, WAREN[z.nextInt(8)], false);
    }
    void tafel(int farbe) { dekor(0, (r.u0 + r.u1) / 2, Math.min(3f, r.u1 - r.u0 - 1), 1.1f, 2.3f, 0.05f, farbe, false); }

    static int heller(int f, float k) {
        int a = Math.min(255, (int) ((f >> 16 & 255) * k)), b = Math.min(255, (int) ((f >> 8 & 255) * k)), c = Math.min(255, (int) ((f & 255) * k));
        return a << 16 | b << 8 | c;
    }

    // ---------- Hülle ----------
    void huelle() {
        Vorlage v = r.t.vorlage;
        boolean roh = v.halle() || v == Vorlage.SERVER, dunkel = v.dunkel(), oben = r.t.stock > 0, stall = v == Vorlage.STALL;
        boolean klinik = v == Vorlage.SPITAL || v == Vorlage.PRAXIS || v == Vorlage.STATION || v == Vorlage.OP || v == Vorlage.LABOR || v == Vorlage.APOTHEKE;
        r.wand = roh ? wahl(0x9aa0a4, 0xa8a49a, 0x8c989c, 0xa89888) : dunkel ? wahl(0x4a3a4a, 0x5a4030, 0x34405a, 0x2f4a48, 0x5a2c34) : stall ? 0x9a6a44 : klinik ? wahl(0xe4eeec, 0xdce8ee, 0xeef0ea)
                : wahl(0xe6dcc6, 0xd8e0d6, 0xcfdde6, 0xe8d2c4, 0xdcd6e2, 0xe8e2b8, 0xe8e8e4, 0xb8c8b0, 0xd8b8a0, 0xa8bcc8, 0xd8c8a8, 0xc8a8a8);
        r.boden = roh ? wahl(0x74787a, 0x808078, 0x6a6e74) : stall ? 0xa88850 : klinik ? wahl(0xc4d4d4, 0xb8ccd4, 0xd0d8cc) : dunkel ? wahl(0x3a2c28, 0x2c2c3c, 0x3a3030)
                : wahl(0xa87c50, 0x8a6040, 0xb8b0a0, 0x9a9690, 0xc09a68, 0x6a4a34, 0x8a4a3a, 0x5a6a78, 0x7a8a6a);
        r.akzent = WAREN[z.nextInt(8)];
        float a = r.u0, b = r.u1, d = r.d, h = r.h, w = Tuer.WAND, tb = r.t.breite / 2, th = r.t.hoehe;
        int deckfarbe = dunkel ? 0x2a2630 : roh ? 0xb8bcbc : wahl(0xecebe6, 0xecebe6, 0xf2ead8);
        boden(roh ? 0 : klinik ? 1 : z.nextInt(4), a, b, d);
        platte(a - 0.1f, h, 0, b + 0.1f, h + 0.1f, d, deckfarbe);
        platte(a - 0.1f, 0, -w, a, h, d, r.wand); platte(b, 0, -w, b + 0.1f, h, d, r.wand);
        // Vorderwand mit Fenstern. Bei Bauten mit eigener Aussenform lasse ich sie geschlossen
        boolean fenster = !roh && !oben && (r.t.haus.name == null || r.t.ort != null);
        vorderwand(a, -tb, fenster); vorderwand(tb, b, fenster);
        platte(-tb, th, -w + 0.02f, tb, h, 0, r.wand);
        int rahmen = oben && r.t.lift ? STAHL : HOLZ;
        platte(-tb - 0.1f, 0, 0, -tb, th + 0.1f, 0.03f, rahmen); platte(tb, 0, 0, tb + 0.1f, th + 0.1f, 0.03f, rahmen); platte(-tb - 0.1f, th, 0, tb + 0.1f, th + 0.1f, 0.03f, rahmen);
        if (oben) { fassade(v); if (r.treppe == null) kabine(tb, th, w); } else rueckwand(a, b, d, h, heller(r.wand, 0.94f));
        wandkleid(roh || klinik ? 0 : z.nextInt(5), a, b, d, h, oben);
        decke(roh, dunkel, a, b, d, h);
        platte(-0.75f, 0.075f, 0.15f, 0.75f, 0.09f, 1f, heller(r.akzent, 0.6f));
    }

    /** Bodenbelag: 0 grosse Platten, 1 Platten, 2 Dielen, 3 Schachbrett. */
    void boden(int art, float a, float b, float d) {
        r.kaesten.add(new Raum.Kasten(a, r.t.stock > 0 ? -0.1f : 0.02f, -Tuer.WAND, b, 0.07f, d, r.boden, false));
        if (art == 2) { // Dielen laufen in die Tiefe und wechseln den Ton
            int k = 0;
            for (float u = a; u < b - 0.05f; u += 0.5f, k++) if (k % 3 != 0) platte(u, 0.07f, 0, Math.min(b, u + 0.48f), 0.075f, d, heller(r.boden, k % 3 == 1 ? 1.1f : 0.9f));
            return;
        }
        float teil = art == 0 ? 3f : art == 1 ? 1.5f : 1f, ton = art == 3 ? wahl(0, 1) == 0 ? 1.3f : 0.72f : 1.07f;
        for (int i = 0; a + i * teil < b - 0.05f; i++) for (int k = i % 2; k * teil < d - 0.05f; k += 2)
            platte(a + i * teil, 0.07f, k * teil, Math.min(b, a + (i + 1) * teil), 0.075f, Math.min(d, (k + 1) * teil), heller(r.boden, ton));
    }

    /** Rückwand im Erdgeschoss, bei Bedarf mit der Öffnung zum Treppenhaus. */
    void rueckwand(float a, float b, float d, float h, int f) {
        if (r.treppe == null) { platte(a, 0, d, b, h, d + 0.1f, f); return; }
        float m = r.treppeU, tb = Treppenhaus.TB, th = Treppenhaus.TH, w = Tuer.WAND;
        platte(a, 0, d, m - tb, h, d + w, f); platte(m + tb, 0, d, b, h, d + w, f); platte(m - tb, th, d, m + tb, h, d + w, f);
        int k = r.treppe.rahmen;
        platte(m - tb - 0.1f, 0, d - 0.04f, m - tb, th + 0.1f, d, k); platte(m + tb, 0, d - 0.04f, m + tb + 0.1f, th + 0.1f, d, k); platte(m - tb - 0.1f, th, d - 0.04f, m + tb + 0.1f, th + 0.1f, d, k);
    }

    /** Verkleidung an der Rückwand. Vor der Tür zum Treppenhaus spare ich sie aus. */
    private void hinten(float u0, float y0, float v0, float u1, float y1, float v1, int f) {
        float a = r.treppeU - Treppenhaus.TB - 0.1f, b = r.treppeU + Treppenhaus.TB + 0.1f, th = Treppenhaus.TH + 0.1f;
        if (r.treppe == null || u1 <= a || u0 >= b || y0 >= th) { platte(u0, y0, v0, u1, y1, v1, f); return; }
        if (u0 < a) platte(u0, y0, v0, a, y1, v1, f);
        if (u1 > b) platte(b, y0, v0, u1, y1, v1, f);
        if (y1 > th) platte(Math.max(a, u0), th, v0, Math.min(b, u1), y1, v1, f);
    }

    /** Sockel und Wandverkleidung: 1 Täfer, 2 Streifentapete, 3 Bordüre, 4 farbige Rückwand. */
    void wandkleid(int art, float a, float b, float d, float h, boolean oben) {
        int s = heller(r.wand, 0.7f);
        float hoch = art == 1 ? 0.88f : 0.19f;
        if (art == 1) s = wahl(0x9a7048, 0x6a4a34, 0xd8d4c8, 0x5a7078);
        platte(a, 0.07f, 0.02f, a + 0.03f, hoch, d, s); platte(b - 0.03f, 0.07f, 0.02f, b, hoch, d, s);
        if (!oben) hinten(a, 0.07f, d - 0.03f, b, hoch, d, s);
        if (art == 2) {
            int f = heller(r.wand, 0.88f);
            for (float t = 0.4f; t < d - 0.3f; t += 0.9f) { platte(a, 0.19f, t, a + 0.015f, h, t + 0.3f, f); platte(b - 0.015f, 0.19f, t, b, h, t + 0.3f, f); }
            if (!oben) for (float t = a + 0.4f; t < b - 0.3f; t += 0.9f) hinten(t, 0.19f, d - 0.015f, t + 0.3f, h, d, f);
        } else if (art == 3) {
            platte(a, h - 0.45f, 0.02f, a + 0.02f, h - 0.3f, d, r.akzent); platte(b - 0.02f, h - 0.45f, 0.02f, b, h - 0.3f, d, r.akzent);
            if (!oben) hinten(a, h - 0.45f, d - 0.02f, b, h - 0.3f, d, r.akzent);
        } else if (art == 4 && !oben) hinten(a, 0.19f, d - 0.02f, b, h, d, heller(r.akzent, 0.85f));
    }

    void decke(boolean roh, boolean dunkel, float a, float b, float d, float h) {
        int art = roh ? 0 : z.nextInt(3), licht = dunkel ? 0 : 0xfff6dc;
        for (float u = a + 1.8f; u < b - 0.8f; u += 3.4f) for (float t = 1.8f; t < d - 0.8f; t += 3.4f) {
            int f = licht != 0 ? licht : wahl(0xf060a0, 0x60a0f0, 0xf0b050);
            if (art == 0) r.kaesten.add(new Raum.Kasten(u - 0.6f, h - 0.06f, t - 0.15f, u + 0.6f, h, t + 0.15f, f, true));
            else if (art == 1) r.kaesten.add(new Raum.Kasten(u - 0.35f, h - 0.05f, t - 0.35f, u + 0.35f, h, t + 0.35f, f, true));
            else { platte(u - 0.02f, h - 0.4f, t - 0.02f, u + 0.02f, h, t + 0.02f, DUNKEL); platte(u - 0.28f, h - 0.5f, t - 0.28f, u + 0.28f, h - 0.4f, t + 0.28f, DUNKEL); r.kaesten.add(new Raum.Kasten(u - 0.24f, h - 0.54f, t - 0.24f, u + 0.24f, h - 0.5f, t + 0.24f, f, true)); }
        }
        if (roh || !dunkel && r.t.stock == 0 && mal(0.25f)) for (float t = 3f; t < d; t += 3.4f) platte(a, h - 0.25f, t - 0.1f, b, h, t + 0.1f, roh ? STAHL : 0x7a5030);
    }

    /** Fensterfront eines oberen Stockwerks. Dahinter liegt die Stadt. */
    void fassade(Vorlage v) {
        float w = Tuer.WAND, d = r.d, h = r.h, a = r.u0, b = r.u1;
        boolean weit = v == Vorlage.PENTHOUSE || v == Vorlage.VILLA || v == Vorlage.SKYBAR || v == Vorlage.CHEFBUERO || v == Vorlage.GROSSRAUM || v == Vorlage.SUITE;
        boolean zu = v == Vorlage.SERVER || v == Vorlage.STUDIO || v == Vorlage.OP;
        if (zu) { platte(a, 0, d, b, h, d + w - 0.02f, heller(r.wand, 0.94f)); return; }
        float unten = weit ? 0.3f : 0.95f, ob = weit ? h - 0.35f : 2.3f, feld = weit ? 3f : 2.4f, pfosten = weit ? 0.12f : 0.7f;
        int n = Math.max(1, (int) ((b - a) / (feld + pfosten)));
        float ganz = (b - a) / n;
        platte(a, 0, d, b, unten, d + w - 0.02f, r.wand); platte(a, ob, d, b, h, d + w - 0.02f, r.wand);
        for (int i = 0; i <= n; i++) platte(Math.max(a, a + i * ganz - pfosten / 2), unten, d, Math.min(b, a + i * ganz + pfosten / 2), ob, d + w - 0.02f, r.wand);
        for (int i = 0; i < n; i++) platte(a + (i + 0.5f) * ganz - 0.03f, unten, d + 0.14f, a + (i + 0.5f) * ganz + 0.03f, ob, d + 0.2f, weit ? DUNKEL : WEISS);
        platte(a, unten, d - 0.08f, b, unten + 0.05f, d + w, weit ? DUNKEL : WEISS);
    }

    /** Hinter der Lifttür sieht man die Kabine, hinter der Holztür das Treppenhaus. */
    void kabine(float tb, float th, float w) {
        float t = -w - 1.7f;
        int f = r.t.lift ? 0x8a9298 : 0xb8b0a4;
        platte(-tb - 0.15f, 0, t, tb + 0.15f, 0.07f, -w, r.t.lift ? 0x3a4046 : 0x8a8480); platte(-tb - 0.15f, th, t, tb + 0.15f, th + 0.1f, -w, f);
        platte(-tb - 0.15f, 0, t - 0.1f, tb + 0.15f, th, t, f); platte(-tb - 0.25f, 0, t, -tb - 0.15f, th, -w, heller(f, 0.9f)); platte(tb + 0.15f, 0, t, tb + 0.25f, th, -w, heller(f, 0.9f));
        r.kaesten.add(new Raum.Kasten(-0.5f, th - 0.04f, t + 0.5f, 0.5f, th, t + 1.1f, 0xfff6dc, true));
        if (r.t.lift) { // Rufknopf und Stockanzeige
            platte(tb + 0.2f, 1f, 0, tb + 0.38f, 1.35f, 0.04f, STAHL); r.kaesten.add(new Raum.Kasten(tb + 0.25f, 1.14f, 0.04f, tb + 0.33f, 1.22f, 0.05f, 0xffb040, true));
            platte(-0.35f, th + 0.14f, 0, 0.35f, th + 0.36f, 0.05f, 0x15181c); r.kaesten.add(new Raum.Kasten(-0.12f, th + 0.19f, 0.05f, 0.12f, th + 0.31f, 0.06f, 0xff8030, true));
        } else for (int i = 0; i < 6; i++) platte(-tb, 0.07f, t + i * 0.18f, tb, 0.3f + (5 - i) * 0.2f, t + (i + 1) * 0.18f, heller(0x9a9288, 1 - i * 0.05f));
    }

    /** Im Erdgeschoss: Lifttür in der Wand oder eine Treppe nach oben. */
    void aufgang() {
        if (r.t.stock > 0 || r.treppe != null || Stockwerke.anzahl(r.t) == 0) return;
        if (Stockwerke.lift(r.t)) {
            if (!wand(2.1f, 0.25f, 1.2f, HINTEN | SEITEN) && !wand(2.1f, 0.25f, 1f, ALLE)) return;
            q(0, 2.1f, 0, 0.1f, 0, 2.6f, STAHL); q(-0.45f, 0.86f, 0.1f, 0.14f, 0.05f, 2.25f, 0xa4adb5); q(0.45f, 0.86f, 0.1f, 0.14f, 0.05f, 2.25f, 0xa4adb5); q(0, 0.03f, 0.14f, 0.145f, 0.05f, 2.25f, DUNKEL);
            q(0, 0.7f, 0.1f, 0.15f, 2.32f, 2.54f, 0x15181c); q(0, 0.24f, 0.15f, 0.16f, 2.37f, 2.49f, 0xff8030, true); q(0.97f, 0.14f, 0.1f, 0.13f, 1f, 1.35f, DUNKEL); q(0.97f, 0.08f, 0.13f, 0.14f, 1.14f, 1.22f, 0xffb040, true);
            fest(0, 2.1f, 0, 0.16f, 2.6f);
            ding(Art.LIFT, 0, 0, 0.12f, 1.2f, 1.9f, 2.1f, 0.2f, 1f);
            return;
        }
        if (wand(3.2f, 1.1f, 1f, HINTEN | SEITEN)) {
            float oben = Math.min(r.h, 3.2f);
            for (int i = 0; i < 9; i++) q(-1.3f + i * 0.32f, 0.34f, 0.05f, 1.05f, Math.max(0, (i - 1) * oben / 10), (i + 1) * oben / 10, i % 2 == 0 ? HOLZ : heller(HOLZ, 0.88f));
            for (int i = 0; i < 9; i += 2) q(-1.3f + i * 0.32f, 0.05f, 1.02f, 1.07f, (i + 1) * oben / 10, Math.min(r.h - 0.02f, (i + 1) * oben / 10 + 0.9f), DUNKEL);
            q(0.75f, 1.6f, 0, 1.1f, r.h - 0.03f, r.h + 0.02f, 0x1a1816);
            fest(0.15f, 2.9f, 0, 1.08f, 2.4f);
            ding(Art.LIFT, 1, -0.5f, 0.6f, 1.1f, 2f, 1.8f, 1f, 1.55f);
        } else if (wand(1.2f, 0.2f, 1f, ALLE)) { // Kein Platz für Stufen: Tür zum Treppenhaus
            q(0, 1.2f, 0, 0.08f, 0, 2.3f, 0x4a3524); q(0, 1f, 0.08f, 0.12f, 0.05f, 2.2f, 0x7a5030); q(0.38f, 0.06f, 0.12f, 0.17f, 1f, 1.2f, 0xe0c060);
            fest(0, 1.2f, 0, 0.14f, 2.3f);
            ding(Art.LIFT, 1, 0, 0.12f, 1.1f, 1.1f, 2f, 0.2f, 0.95f);
        }
    }
    void platte(float u0, float y0, float v0, float u1, float y1, float v1, int f) { r.kaesten.add(new Raum.Kasten(u0, y0, v0, u1, y1, v1, f, false)); }
    void vorderwand(float a, float b, boolean fenster) {
        float w = Tuer.WAND;
        if (b - a < 0.05f) return;
        if (!fenster || b - a < 2.2f) { platte(a, 0, -w + 0.02f, b, r.h, 0, r.wand); return; }
        float m = (a + b) / 2, f = Math.min(1.1f, (b - a) / 2 - 0.5f);
        if (b - a > 5.4f) { vorderwand(a, m, true); vorderwand(m, b, true); return; }
        platte(a, 0, -w + 0.02f, b, 0.95f, 0, r.wand); platte(a, 2.25f, -w + 0.02f, b, r.h, 0, r.wand);
        platte(a, 0.95f, -w + 0.02f, m - f, 2.25f, 0, r.wand); platte(m + f, 0.95f, -w + 0.02f, b, 2.25f, 0, r.wand);
        platte(m - f, 0.9f, -w, m + f, 0.96f, 0.08f, WEISS); platte(m - 0.03f, 0.96f, -0.2f, m + 0.03f, 2.25f, -0.14f, WEISS); platte(m - f, 1.6f, -0.2f, m + f, 1.65f, -0.14f, WEISS);
    }

    // ---------- Vorlagen ----------
    void einrichten() {
        huelle();
        aufgang();
        vorab();
        boolean gross = (r.u1 - r.u0) * r.d > 70;
        switch (r.t.vorlage) {
            case WOHNUNG -> { kueche(); bett(); sofa(); fernseher(); schrank(); if (mal(0.6f)) kommode(); tisch(2, false, HOLZ); if (gross) buecher(); pflanze(); bild(); bild(); }
            case LOFT -> { sofa(); kueche(); buecher(); schreibtisch(false, ALLE); kommode(); bett(); if (gross) tisch(2, false, HELL); fernseher(); pflanze(); pflanze(); bild(); }
            case BUERO -> { for (int i = 0; i < (gross ? 5 : 2); i++) schreibtisch(mal(0.6f), ALLE); schrank(); automat(); if (mal(0.6f)) tisch(2, true, WEISS); pflanze(); pflanze(); bild(); }
            case CAFE -> { theke(4, true, true, wahl(0x8a5a38, 0x3a7a78, 0xb8584a)); for (int i = 0; i < (gross ? 5 : 3); i++) tisch(2, mal(0.55f), HOLZ); pflanze(); pflanze(); bild(); bild(); }
            case RESTAURANT -> { theke(4.5f, true, true, 0x7a3028); for (int i = 0; i < (gross ? 7 : 3); i++) tisch(2, mal(0.6f), WEISS); pflanze(); bild(); bild(); }
            case SUPERMARKT -> { theke(2.6f, true, false, 0x3a7a50); regal(true, ALLE); for (int i = 0; i < (gross ? 6 : 2); i++) regal(false, ALLE); gondel(); gondel(); gaeste(2); }
            case BIBLIOTHEK -> { schreibtisch(true, HINTEN | SEITEN); for (int i = 0; i < 7; i++) buecher(); tisch(2, true, HOLZ); tisch(2, true, HOLZ); pflanze(); }
            case FITNESS -> { hanteln(); hanteln(); laufband(); laufband(); laufband(); hantelbank(); hantelbank(); automat(); bank2(0x3a78c8); dekor(3, r.d / 2, Math.min(5, r.d - 2), 0.4f, 2.2f, 0.03f, 0xa8c8d8, false); }
            case LOBBY -> { theke(3, false, false, 0x6a5040); sofa(); sofa(); bank2(0x486078); automat(); pflanze(); pflanze(); pflanze(); bild(); gaeste(1); }
            case SCHULZIMMER -> { tafel(0x2f5f48); for (int i = 0; i < 6; i++) tisch(2, mal(0.5f), HOLZ); buecher(); schrank(); }
            case WASCHKUECHE -> { for (int i = 0; i < 6; i++) maschine(wahl(0x5088b8, 0x78a8c8)); bank2(0xc07838); automat(); }
            case BAR -> { theke(4.5f, true, true, 0x5a3420); billard(); dartscheibe(); for (int i = 0; i < 3; i++) tisch(2, mal(0.7f), 0x5a3420); spielkasten(); bild(); gaeste(1); }
            case SPIELSALON -> { dartscheibe(); for (int i = 0; i < 8; i++) spielkasten(); billard(); automat(); gaeste(2); }
            case PRAXIS -> { theke(2.4f, false, false, 0xb8d0d4); krankenbett(true); medikamente(); bank2(0x68a8a8); bank2(0x68a8a8); pflanze(); }
            case LAGER -> { schreibtisch(true, VORNE | SEITEN); for (int i = 0; i < (gross ? 6 : 2); i++) hochregal(); for (int i = 0; i < 4; i++) kisten(); werkbank(); }
            case WERKSTATT -> { werkbank(); werkbank(); kisten(); hebebuehne(gross); hochregal(); kisten(); automat(); gaeste(1); }
            case STALL -> { for (int i = 0; i < 6; i++) stroh(); werkbank(); kisten(); fass(); }
            case HANGAR -> { flugzeug(); werkbank(); werkbank(); for (int i = 0; i < 4; i++) kisten(); hochregal(); gaeste(1); }
            case WARTEHALLE -> { theke(4, false, false, 0x2f62b0); for (int i = 0; i < 7; i++) bank2(0x2f62b0); automat(); automat(); pflanze(); pflanze(); dekor(0, (r.u0 + r.u1) / 2, 4, 2.1f, 2.9f, 0.08f, 0x182838, false); gaeste(2); }
            case KONTROLLRAUM -> { konsole(); konsole(); konsole(); schrank(); schreibtisch(true, ALLE); }
            case WEINKELLER -> { for (int i = 0; i < 5; i++) fass(); buecher(); sofa(); kommode(); tisch(2, false, HOLZ); }
            case WAFFEN -> waffen();
            case AUTOS -> autos();
            case BOOTE -> { theke(2.4f, true, false, 0x2f7ab8); for (int k : new int[]{1, 2, 0, 3}) modell(Art.BOOT, k, 2.6f, 3.4f); pflanze(); bild(); }
            case FLUGZEUGE -> { theke(2.4f, true, false, 0x2f7ab8); for (int k = 0; k < 6; k++) modell(Art.FLUGZEUG, k, 2.8f, 3f); pflanze(); schirmregal(); }
            case KLEIDER -> kleider();
            case TANKSTELLE -> { theke(3, true, false, 0xd07828); regal(true, ALLE); automat(); for (int i = 0; i < 4; i++) regal(false, ALLE); gondel(); gaeste(1); }
            case BANK -> bank();
            case SPITAL -> { theke(3, false, false, 0xb8d0d4); krankenbett(true); krankenbett(true); krankenbett(false); medikamente(); for (int i = 0; i < 3; i++) bank2(0x68a8a8); pflanze(); gaeste(1); }
            case POLIZEI -> polizei();
            case TUNING -> { theke(2.4f, true, false, 0xd06a20); hebebuehne(true); werkbankMitInfo(); kisten(); hochregal(); werkbank(); }
            case KIOSK -> { vertrag(); theke(2.6f, true, true, 0xd87828); regal(false, ALLE); regal(false, ALLE); regal(false, ALLE); gondel(); }
            case WASCHSTRASSE -> { vertrag(); theke(2.2f, true, false, 0x3a88c8); buersten(); automat(); bank2(0x3a88c8); werkbank(); }
            case CLUB -> { vertrag(); theke(5, true, true, 0x4a2a68); tanzflaeche(); for (int i = 0; i < 3; i++) tisch(2, true, 0x302838); bank2(0xa03880); bank2(0xa03880); gaeste(4); }
            default -> weitere(gross);
            case HOTEL -> { vertrag(); theke(3.6f, true, false, 0x6a4028); ding(Art.ZIMMER, 0, 0, 1.6f, 1.1f, 0.8f, 0.4f, 0.6f, 2.4f); sofa(); sofa(); bett(); pflanze(); pflanze(); bild(); bild(); gaeste(1); }
        }
    }

    /** Was vor den Möbeln Platz braucht, zum Beispiel Zwischenwände. */
    void vorab() { }
    void weitere(boolean gross) { }

    void gaeste(int n) {
        for (int i = 0; i < n; i++) for (int k = 0; k < 30; k++) {
            float u = r.u0 + 0.8f + z.nextFloat() * (r.u1 - r.u0 - 1.6f), v = 1.5f + z.nextFloat() * Math.max(0.1f, r.d - 2.3f);
            if (!r.stehplatz(u, v)) continue;
            Raum.Platz p = new Raum.Platz();
            p.u = u; p.v = v; p.yaw = z.nextFloat() * 6.28f;
            r.plaetze.add(p);
            break;
        }
    }
    void gondel() {
        if (!insel(0.9f, 2.6f)) return;
        q(0, 0.9f, 0, 2.6f, 0, 0.12f, HELL); q(0, 0.08f, 0, 2.6f, 0.12f, 1.4f, HELL);
        for (int e = 0; e < 3; e++) { q(0, 0.86f, 0, 2.6f, 0.1f + e * 0.42f, 0.14f + e * 0.42f, HELL); for (int i = 0; i < 6; i++) for (int s = -1; s <= 1; s += 2) q(s * 0.24f, 0.28f, 0.1f + i * 0.41f, 0.42f + i * 0.41f, 0.14f + e * 0.42f, 0.36f + e * 0.42f + z.nextFloat() * 0.1f, WAREN[(i / 2 + e * 2 + s + 1) % 8]); }
        fest(0, 0.9f, 0, 2.6f, 1.4f);
    }

    /** Rucksack mit Fallschirm auf einem Regal. */
    void schirmregal() {
        if (!wand(1f, 0.45f, 0.8f, ALLE)) return;
        q(0, 1f, 0, 0.42f, 0, 0.8f, HOLZ);
        q(0, 0.46f, 0.1f, 0.36f, 0.8f, 1.35f, 0xe07818); q(0, 0.34f, 0.36f, 0.4f, 0.86f, 1.08f, 0xf4c020);
        for (int s = -1; s <= 1; s += 2) q(s * 0.14f, 0.06f, 0.36f, 0.39f, 1.08f, 1.34f, 0x303438);
        fest(0, 1f, 0, 0.42f, 0.9f);
        ding(Art.FALLSCHIRM, 0, 0, 0.25f, 1.05f, 0.6f, 0.6f, 0.4f, 1f);
    }

    void waffen() {
        theke(3, true, false, 0x5a4030);
        int[] ware = ch.blockcity.combat.WeaponShops.stock(r.t.ort == null ? null : r.t.ort.name);
        for (int id : ware) {
            if (!wand(2f, 0.45f, 0.9f, SEITEN | HINTEN) && !wand(2f, 0.45f, 0.9f, VORNE)) continue;
            q(0, 1.95f, 0, 0.06f, 0.95f, 2.1f, 0x6a4a30); q(0, 1.95f, 0.02f, 0.42f, 0, 0.8f, 0x4a3a30); q(0, 1.8f, 0.42f, 0.44f, 0.1f, 0.7f, 0x3a2c24);
            q(0, 1.4f, 0.06f, 0.1f, 1.02f, 1.12f, 0xd8b050);
            for (int s = -1; s <= 1; s += 2) q(s * 0.35f, 0.05f, 0.06f, 0.2f, 1.42f, 1.47f, STAHL);
            fest(0, 2f, 0, 0.44f, 0.85f);
            Ding x = ding(Art.WAFFE, id, 0, 0.2f, 1.55f, 1.8f, 0.8f, 0.4f, 1.05f); x.mass = 1.5f;
        }
        if (wand(1.4f, 0.45f, 0.8f, ALLE)) {
            q(0, 1.4f, 0, 0.42f, 0, 0.9f, STAHL);
            q(-0.35f, 0.42f, 0.08f, 0.34f, 0.9f, 1.2f, WEISS); q(-0.35f, 0.24f, 0.34f, 0.35f, 1.02f, 1.08f, 0xd02828); q(-0.35f, 0.07f, 0.34f, 0.35f, 0.94f, 1.16f, 0xd02828);
            for (int i = 0; i < 3; i++) q(0.2f + i * 0.17f, 0.14f, 0.12f, 0.3f, 0.9f, 1.02f + i % 2 * 0.1f, 0xc8a040); // Munitionsschachteln
            fest(0, 1.4f, 0, 0.42f, 0.95f);
            Ding x = ding(Art.VERBAND, 0, -0.35f, 0.25f, 1.05f, 0.55f, 0.45f, 0.4f, 1f);
            x.vorU = u(0, 1f); x.vorV = v(0, 1f); // nur die Mitte vor dem Regal bleibt sicher frei
        }
        schirmregal();
        kisten(false); // sonst nimmt mir die Kiste das Zielen auf die Ware weg
    }

    void autos() {
        String art = r.t.ort == null ? "car_shop" : r.t.ort.type;
        theke(2.4f, true, false, 0x2f62b0);
        if (wand(1f, 0.6f, 0.8f, ALLE)) {
            q(0, 0.6f, 0.15f, 0.5f, 0, 1f, DUNKEL); q(0, 0.95f, 0.15f, 0.22f, 1f, 1.65f, 0x15181c); q(0, 0.85f, 0.22f, 0.23f, 1.06f, 1.6f, 0x48a0e8, true);
            fest(0, 0.9f, 0.1f, 0.5f, 1.65f);
            ding(Art.KATALOG, 0, 0, 0.3f, 1.25f, 0.95f, 0.9f, 0.4f, 1.1f);
        }
        com.badlogic.gdx.utils.Array<ch.blockcity.vehicles.VehicleType> liste = new com.badlogic.gdx.utils.Array<>();
        com.badlogic.gdx.utils.Array<ch.blockcity.vehicles.VehicleType> typen = ch.blockcity.vehicles.VehicleType.all();
        for (int i = 0; i < typen.size; i++) { // über den Index, weil die Tests mehrere Karten gleichzeitig einrichten
            ch.blockcity.vehicles.VehicleType t = typen.get(i);
            if (ch.blockcity.economy.EconomySystem.sells(art, t) && t.length < 5.6f) liste.add(t);
        }
        int start = liste.size == 0 ? 0 : z.nextInt(liste.size), n = 0;
        for (int i = 0; i < liste.size && n < (art.equals("bike_shop") ? 7 : 6); i++) {
            ch.blockcity.vehicles.VehicleType t = liste.get((start + i * 3) % liste.size);
            if (liste.size % 3 == 0) t = liste.get((start + i) % liste.size);
            float w = t.width + 0.7f, l = t.length + 0.4f;
            if (!wand(w, l, 0.9f, ALLE) && !insel(w, l)) continue;
            n++;
            q(0, w, 0, l, 0.05f, 0.14f, 0xc8ccd0); q(0, w - 0.2f, 0.1f, l - 0.1f, 0.14f, 0.15f, DUNKEL); q(0, w, l - 0.02f, l + 0.02f, 0.06f, 0.13f, 0x60b8f0, true);
            fest(0, t.width + 0.1f, 0.2f, l - 0.2f, t.style == ch.blockcity.vehicles.VehicleType.STYLE_BIKE ? 1.1f : 1.45f);
            Ding x = ding(Art.AUTO, 0, 0, l / 2, 0.75f, t.width, 1.3f, t.length, l + 0.55f); x.typ = t.id;
        }
        pflanze(); pflanze(); gaeste(1);
    }

    void modell(Art art, int k, float w, float t) {
        if (!wand(w, t, 0.9f, ALLE) && !insel(w, t)) return;
        q(0, w - 0.2f, 0.1f, t - 0.1f, 0, 0.55f, HELL); q(0, w - 0.1f, 0.05f, t - 0.05f, 0.55f, 0.62f, STAHL); q(0, w - 0.4f, t - 0.1f, t - 0.07f, 0.15f, 0.4f, art == Art.BOOT ? 0x3a88c8 : 0xe09838, true);
        fest(0, w - 0.1f, 0.05f, t - 0.05f, 0.65f);
        Ding x = ding(art, k, 0, t / 2, 1.0f, w - 0.3f, 1.1f, t - 0.3f, t + 0.55f); x.mass = Math.min(w, t) - 0.2f;
    }

    /** Farben müssen zur Palette im EconomySystem passen. */
    static final int[] STOFF = {0xe6e6f2, 0xd92626, 0x2666d9, 0x33b34d, 0xf2cc1a, 0x1a1a1f, 0xf273b3, 0xf2801a, 0x8033b3, 0x1ab3bf};

    void kleider() {
        theke(2.4f, true, false, 0xc86898);
        for (int teil = 0; teil < 4; teil++) {
            if (!wand(3f, 0.6f, 0.9f, ALLE)) continue;
            boolean hose = teil >= 2;
            q(0, 3f, 0.25f, 0.31f, 1.85f, 1.91f, GRAU); q(-1.45f, 0.07f, 0.05f, 0.5f, 0, 1.9f, GRAU); q(1.45f, 0.07f, 0.05f, 0.5f, 0, 1.9f, GRAU); q(0, 3f, 0, 0.03f, 0.3f, 2.1f, heller(r.wand, 0.85f));
            fest(0, 3f, 0, 0.5f, 1.9f);
            for (int i = 0; i < 5; i++) {
                int k = i + (teil % 2) * 5; float a = -1.12f + i * 0.56f;
                if (hose) { q(a - 0.11f, 0.18f, 0.2f, 0.38f, 0.8f, 1.6f, STOFF[k]); q(a + 0.11f, 0.18f, 0.2f, 0.38f, 0.8f, 1.6f, STOFF[k]); q(a, 0.4f, 0.2f, 0.38f, 1.55f, 1.78f, STOFF[k]); }
                else { q(a, 0.36f, 0.18f, 0.4f, 1.05f, 1.75f, STOFF[k]); q(a - 0.23f, 0.12f, 0.2f, 0.38f, 1.4f, 1.74f, heller(STOFF[k], 0.88f)); q(a + 0.23f, 0.12f, 0.2f, 0.38f, 1.4f, 1.74f, heller(STOFF[k], 0.88f)); }
                q(a, 0.03f, 0.26f, 0.3f, 1.75f, 1.95f, DUNKEL);
                ding(hose ? Art.HOSE : Art.OBERTEIL, k, a, 0.32f, 1.35f, 0.5f, 0.9f, 0.4f, 1.15f);
            }
        }
        if (wand(3.6f, 0.55f, 0.8f, ALLE)) {
            q(0, 3.6f, 0, 0.5f, 0, 1f, HELL); fest(0, 3.6f, 0, 0.5f, 1f);
            for (int i = 1; i <= 7; i++) {
                float a = -1.56f + (i - 1) * 0.52f; int k = i <= 5 ? i : i - 5;
                q(a, 0.1f, 0.2f, 0.3f, 1f, 1.15f, DUNKEL); q(a, 0.26f, 0.12f, 0.38f, 1.15f, 1.41f, 0xd8b898);
                if (i > 5) q(a, 0.28f, 0.38f, 0.41f, 1.27f, 1.34f, k == 1 ? 0x101010 : 0xf08020);
                else if (k == 1) { q(a, 0.29f, 0.1f, 0.4f, 1.41f, 1.51f, 0xc82828); q(a, 0.26f, 0.4f, 0.52f, 1.41f, 1.44f, 0xc82828); }
                else if (k == 2) { q(a, 0.5f, 0.02f, 0.48f, 1.41f, 1.44f, 0x8a5a30); q(a, 0.26f, 0.12f, 0.38f, 1.44f, 1.6f, 0x9a683a); }
                else if (k == 3) { q(a, 0.42f, 0.05f, 0.46f, 1.41f, 1.44f, 0x18181c); q(a, 0.26f, 0.12f, 0.38f, 1.44f, 1.75f, 0x18181c); }
                else if (k == 4) q(a, 0.32f, 0.09f, 0.41f, 1.32f, 1.55f, 0x3068c0);
                else { q(a, 0.29f, 0.1f, 0.4f, 1.41f, 1.5f, 0xf0c030); q(a - 0.1f, 0.06f, 0.36f, 0.4f, 1.5f, 1.58f, 0xf0c030); q(a + 0.1f, 0.06f, 0.36f, 0.4f, 1.5f, 1.58f, 0xf0c030); }
                ding(i <= 5 ? Art.HUT : Art.BRILLE, k, a, 0.28f, 1.38f, 0.48f, 0.55f, 0.4f, 1.1f);
            }
        }
        if (wand(2.3f, 0.5f, 0.8f, ALLE)) { // Brillenständer
            q(0, 2.3f, 0, 0.45f, 0, 1f, HELL); fest(0, 2.3f, 0, 0.45f, 1f);
            for (int i = 0; i < 4; i++) {
                float a = -0.81f + i * 0.54f; int f = i == 0 ? 0x181818 : i == 1 ? 0xf0c030 : i == 2 ? 0xff50a0 : 0xf4f4f4;
                q(a, 0.1f, 0.15f, 0.25f, 1f, 1.15f, DUNKEL); q(a, 0.26f, 0.08f, 0.34f, 1.15f, 1.45f, 0xd8b898);
                q(a, 0.3f, 0.34f, 0.37f, 1.27f, 1.36f, f);
                ding(Art.BRILLE, i + 3, a, 0.25f, 1.35f, 0.48f, 0.5f, 0.4f, 1.1f);
            }
        }
        if (wand(1.2f, 0.4f, 0.9f, ALLE)) {
            q(0, 1.2f, 0, 0.1f, 0.1f, 2.1f, 0xd8b050); q(0, 1.08f, 0.1f, 0.11f, 0.16f, 2.04f, 0xb8d8e4); fest(0, 1.2f, 0, 0.12f, 2.1f);
            ding(Art.STANDARD, 0, 0, 0.15f, 1.3f, 1.1f, 1.6f, 0.3f, 1f);
        }
        bank2(0xc86898); gaeste(1);
    }

    void bank() {
        theke(5, true, false, 0x7a6a4a);
        float a0 = -0.8f;
        q(a0, 0.5f, 1.35f, 1.65f, 1.05f, 1.1f, 0xd8b050); q(a0, 0.4f, 1.8f, 1.84f, 1.1f, 1.45f, 0x182838); q(a0, 0.34f, 1.84f, 1.845f, 1.14f, 1.4f, 0x60c0f0, true);
        ding(Art.SCHALTER, 0, a0, 1.6f, 1.2f, 1f, 0.6f, 0.6f, 2.4f);
        if (wand(3.4f, 2.6f, 1f, ALLE) || wand(3.4f, 2.2f, 0.9f, ALLE)) {
            // Tresorkammer: offene Front mit schwerer Tür
            q(-1.65f, 0.1f, 0, 1.9f, 0, 2.5f, STAHL); q(1.65f, 0.1f, 0, 1.9f, 0, 2.5f, STAHL); q(0, 3.4f, 0, 1.9f, 2.5f, 2.6f, STAHL);
            for (int e = 0; e < 3; e++) q(0, 2.6f, 1f, 1.75f, 0.45f + e * 0.6f, 0.5f + e * 0.6f, GRAU);
            beweglich = true;
            q(0, 1.7f, 1.9f, 2f, 0.2f, 2.3f, 0x9aa6b0); q(0, 0.7f, 2f, 2.06f, 0.95f, 1.65f, 0xb8c2ca); q(0, 0.9f, 2.06f, 2.1f, 1.26f, 1.34f, 0xd8b050); q(0, 0.08f, 2.06f, 2.1f, 0.85f, 1.75f, 0xd8b050);
            beweglich = false;
            for (int s = -1; s <= 1; s += 2) q(s * 1.22f, 0.74f, 1.8f, 1.95f, 0, 2.5f, STAHL);
            fest(0, 3.4f, 0, 2f, 2.6f);
            for (int i = 0; i < 5; i++) { Ding g = ding(Art.BUENDEL, i, -0.6f + (i % 3) * 0.6f, 1.55f, 0.57f + (i / 3) * 0.6f, 0.45f, 0.3f, 0.5f, 2.6f); g.weg = true; }
            ding(Art.TRESOR, 0, 0, 1.95f, 1.3f, 1.7f, 1.8f, 0.4f, 2.6f);
        }
        for (int i = 0; i < 2; i++) bank2(0x7a6a4a);
        schreibtisch(true, ALLE); pflanze(); pflanze();
        wache(); gaeste(2);
    }
    void wache() {
        dreh = 1; int vor = r.plaetze.size; gaeste(1);
        if (r.plaetze.size > vor) { r.plaetze.peek().wache = true; r.plaetze.peek().personal = true; }
    }

    void polizei() {
        theke(3, false, false, 0x2848a0);
        r.plaetze.peek().wache = true;
        for (int i = 0; i < 2; i++) {
            if (!wand(2.4f, 2.2f, 1f, ALLE)) continue;
            // Zelle mit Gitterfront
            q(-1.17f, 0.06f, 0, 2.1f, 0, 2.5f, GRAU); q(1.17f, 0.06f, 0, 2.1f, 0, 2.5f, GRAU); q(0, 2.4f, 0, 2.1f, 2.5f, 2.56f, STAHL);
            beweglich = i == 0;
            for (float a = -1.1f; a <= 1.11f; a += 0.22f) q(a, 0.05f, 2.05f, 2.1f, 0, 2.5f, 0x3a4248);
            q(0, 2.4f, 2.03f, 2.12f, 1.05f, 1.13f, 0x3a4248); q(0.3f, 0.2f, 2.1f, 2.16f, 0.95f, 1.2f, 0xd8b050);
            beweglich = false;
            q(-0.7f, 0.8f, 0.05f, 1.9f, 0.35f, 0.45f, HOLZ); q(-0.7f, 0.76f, 0.1f, 1.85f, 0.45f, 0.53f, 0x9aa4b0);
            fest(0, 2.4f, 0, 2.1f, 2.56f);
            if (i == 0) {
                Raum.Platz p = figur(0.4f, 1.3f, false); p.haeftling = true;
                ding(Art.ZELLE, 0, 0, 2.05f, 1.2f, 2f, 1.8f, 0.3f, 2.7f);
            }
        }
        schreibtisch(true, ALLE); if (r.plaetze.peek().sitzt) r.plaetze.peek().wache = true;
        schreibtisch(false, ALLE); schrank(); bank2(0x2848a0); pflanze(); wache();
    }

    void hebebuehne(boolean auto) {
        if (!insel(2.4f, 4.6f) && !wand(2.4f, 4.7f, 0.6f, ALLE)) return;
        q(-1.1f, 0.16f, 2f, 2.4f, 0, 2f, 0xe0b020); q(1.1f, 0.16f, 2f, 2.4f, 0, 2f, 0xe0b020); q(-0.6f, 0.3f, 0.3f, 4.2f, 0.4f, 0.5f, STAHL); q(0.6f, 0.3f, 0.3f, 4.2f, 0.4f, 0.5f, STAHL); q(0, 2.2f, 2.1f, 2.3f, 0.3f, 0.4f, STAHL);
        int f = WAREN[z.nextInt(8)];
        if (auto) {
            q(0, 1.7f, 0.2f, 4.3f, 0.75f, 1.2f, f); q(0, 1.45f, 1.1f, 3.2f, 1.2f, 1.65f, 0x26343c); q(0, 1.4f, 1.2f, 3.1f, 1.65f, 1.7f, f);
            for (int s = -1; s <= 1; s += 2) for (int e = 0; e < 2; e++) q(s * 0.8f, 0.2f, 0.7f + e * 2.5f, 1.3f + e * 2.5f, 0.52f, 1.05f, 0x181a1c);
            q(0, 1.5f, 4.3f, 4.33f, 0.9f, 1.05f, 0xf8f0c0);
        }
        fest(0, 2.3f, 0.2f, 4.4f, auto ? 1.7f : 0.5f);
    }
    /** Kleiner Doppelsitzer in der Halle. */
    void flugzeug() {
        if (!insel(7f, 6f)) return;
        int f = WAREN[z.nextInt(8)];
        q(0, 1f, 0.6f, 4.9f, 0.8f, 1.7f, WEISS); q(0, 1.02f, 0.7f, 4.8f, 1.1f, 1.25f, f); q(0, 0.6f, 0.1f, 1f, 1f, 1.45f, WEISS); q(0, 7f, 2.7f, 3.8f, 1.7f, 1.82f, f); q(0, 0.9f, 2.9f, 4.1f, 1.45f, 2f, 0x304858);
        q(0, 2.4f, 0.05f, 0.65f, 1.3f, 1.38f, f); q(0, 0.12f, 0.05f, 0.75f, 1.38f, 2.2f, f); q(0, 0.5f, 4.9f, 5.2f, 1f, 1.5f, DUNKEL); q(0, 0.1f, 5.2f, 5.26f, 0.5f, 2.1f, 0x8a5a30);
        for (int s = -1; s <= 1; s += 2) { q(s * 0.7f, 0.18f, 3.3f, 3.8f, 0, 0.5f, 0x181a1c); q(s * 0.6f, 0.08f, 3.45f, 3.6f, 0.4f, 0.9f, STAHL); }
        fest(0, 1.5f, 0.1f, 5.2f, 1.7f); fest(0, 7f, 2.7f, 3.8f, 1.6f, 1.85f);
    }
    void werkbankMitInfo() {
        if (!wand(1.2f, 0.45f, 0.9f, ALLE)) return;
        q(0, 1.2f, 0, 0.08f, 0.9f, 2f, 0x203040); q(0, 1.05f, 0.08f, 0.09f, 1f, 1.9f, 0xe88830, true); q(0, 0.6f, 0.09f, 0.1f, 1.3f, 1.6f, 0x203040); q(0, 0.5f, 0.02f, 0.4f, 0, 0.85f, STAHL);
        fest(0, 1f, 0, 0.42f, 0.9f);
        ding(Art.TUNING, 0, 0, 0.2f, 1.4f, 1.1f, 1.1f, 0.4f, 1.05f);
    }
    void vertrag() {
        if (!wand(1.6f, 1.8f, 0.8f, HINTEN | SEITEN)) return;
        // Hier sitzt die Geschäftsführung hinter dem Pult
        q(0, 1.5f, 1.05f, 1.75f, 0.7f, 0.78f, 0x6a3f24); q(-0.65f, 0.12f, 1.1f, 1.7f, 0, 0.7f, 0x4a2c18); q(0.65f, 0.12f, 1.1f, 1.7f, 0, 0.7f, 0x4a2c18); q(0, 1.2f, 1.68f, 1.73f, 0.2f, 0.7f, 0x5a341c);
        q(0, 0.32f, 1.3f, 1.55f, 0.78f, 0.8f, WEISS); q(0.3f, 0.04f, 1.3f, 1.5f, 0.78f, 0.81f, 0xd8b050);
        stuhl(0, 0.2f, 1); Raum.Platz p = figur(0, 0.45f, true); p.sitzt = true;
        fest(0, 1.5f, 1.05f, 1.75f, 0.8f);
        ding(Art.VERTRAG, 0, 0, 1.45f, 0.95f, 1.1f, 0.5f, 0.6f, 2.3f);
    }
    void buersten() {
        if (!insel(3f, 4.4f)) return;
        for (int s = -1; s <= 1; s += 2) for (int e = 0; e < 2; e++) { q(s * 1.25f, 0.45f, 0.6f + e * 2.4f, 1.05f + e * 2.4f, 0.1f, 2.1f, e == 0 ? 0x3a88d8 : 0xd84a7a); q(s * 1.25f, 0.15f, 0.75f + e * 2.4f, 0.9f + e * 2.4f, 2.1f, 2.4f, STAHL); fest(s * 1.25f, 0.45f, 0.6f + e * 2.4f, 1.05f + e * 2.4f, 2.1f); }
        q(0, 1.7f, 0.3f, 4.1f, 0.35f, 0.8f, 0xe8c030); q(0, 1.45f, 1.2f, 3.1f, 0.8f, 1.3f, 0x26343c); q(0, 1.4f, 1.3f, 3f, 1.3f, 1.35f, 0xe8c030);
        for (int s = -1; s <= 1; s += 2) for (int e = 0; e < 2; e++) q(s * 0.8f, 0.2f, 0.8f + e * 2.3f, 1.4f + e * 2.3f, 0.08f, 0.62f, 0x181a1c);
        fest(0, 1.8f, 0.3f, 4.1f, 1.35f);
    }
    void tanzflaeche() {
        float a = (r.u0 + r.u1) / 2, m = r.d * 0.45f;
        for (int i = 0; i < 4; i++) for (int k = 0; k < 4; k++) r.kaesten.add(new Raum.Kasten(a - 2 + i, 0.075f, m - 2 + k, a - 1.04f + i, 0.09f, m - 1.04f + k, WAREN[(i * 3 + k * 5) % 8], true));
    }
}
