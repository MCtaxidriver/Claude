package ch.blockcity.activities.spiele;

import static ch.blockcity.activities.spiele.Stift.misch;

/** Aussehen aller Handyspiele. Jedes Spiel hat eigene Farben und Formen aus der Stadt. */
final class Bilder {
    private Bilder() { }

    static Bild<?> zu(Spiel s) {
        if (s instanceof GrueziLauf a) return new GrueziBild(a);
        if (s instanceof Tram a) return new TramBild(a);
        if (s instanceof Lagerhaus a) return new LagerBild(a);
        if (s instanceof Abriss a) return new AbrissBild(a);
        if (s instanceof Geldstapel a) return new GeldBild(a);
        if (s instanceof Blindgaenger a) return new BombenBild(a);
        if (s instanceof Stadttaube a) return new TaubenBild(a);
        if (s instanceof Hochhaus a) return new TurmBild(a);
        if (s instanceof Viererreihe a) return new ViererBild(a);
        return new EggBild((EggRace) s);
    }

    // ---------- TRÄMLI ----------
    static final class TramBild extends Bild<Tram> {
        TramBild(Tram s) { super(s); }
        @Override int grund() { return 0x3d6b45; }
        @Override void male(Stift p) {
            float c = s.c, b = Tram.B * c, h = Tram.H * c;
            p.r(s.ox - 1.2f, s.oy - 1.2f, b + 2.4f, h + 2.4f, 0x2a2f38);
            for (int y = 0; y < Tram.H; y++) for (int x = 0; x < Tram.B; x++)
                p.r(s.ox + x * c, s.oy + y * c, c, c, (x + y) % 2 == 0 ? 0xc9c4b4 : 0xbfb9a8);
            for (int y = 0; y < Tram.H; y++) for (int x = 0; x < Tram.B; x++) if (s.feld[y * Tram.B + x] == Tram.HAUS) haus(p, s.ox + x * c, s.oy + y * c, c, (x * 7 + y * 3) % 3);
            // Schienen unter dem Tram
            for (int i = 0; i < s.laenge; i++) {
                float x = s.ox + s.xs[i] * c, y = s.oy + s.ys[i] * c;
                int nx = i > 0 ? s.xs[i - 1] - s.xs[i] : Tram.DX[s.richtung];
                if (nx != 0) { p.r(x, y + c * 0.22f, c, c * 0.08f, 0x77736a); p.r(x, y + c * 0.7f, c, c * 0.08f, 0x77736a); }
                else { p.r(x + c * 0.22f, y, c * 0.08f, c, 0x77736a); p.r(x + c * 0.7f, y, c * 0.08f, c, 0x77736a); }
            }
            float huepf = Math.abs((float) Math.sin(uhr * 5)) * c * 0.12f;
            gast(p, s.ox + s.gastX * c, s.oy + s.gastY * c, c, huepf, s.gaeste % 4);
            if (s.goldX >= 0 && (s.goldZeit > 2 || (int) (uhr * 8) % 2 == 0)) {
                float x = s.ox + s.goldX * c, y = s.oy + s.goldY * c;
                p.kiste(x + c * 0.12f, y + c * 0.14f, c * 0.76f, c * 0.56f, c * 0.08f, 0x8a5a14);
                p.kiste(x + c * 0.17f, y + c * 0.19f, c * 0.66f, c * 0.46f, c * 0.06f, 0xffc93c);
                p.r(x + c * 0.36f, y + c * 0.7f, c * 0.28f, c * 0.12f, 0x8a5a14);
                p.r(x + c * 0.46f, y + c * 0.19f, c * 0.08f, c * 0.46f, 0x8a5a14);
            }
            float f = s.aus ? 1 : Math.min(1, s.t / s.takt);
            for (int i = s.laenge - 1; i >= 0; i--) {
                int vx = i + 1 < s.laenge ? s.xs[i + 1] : s.altX, vy = i + 1 < s.laenge ? s.ys[i + 1] : s.altY;
                float x = s.ox + (vx + (s.xs[i] - vx) * f) * c, y = s.oy + (vy + (s.ys[i] - vy) * f) * c;
                int dx = s.xs[i] - vx, dy = s.ys[i] - vy;
                wagen(p, x, y, c, i, dx, dy);
            }
        }
        private void wagen(Stift p, float x, float y, float c, int i, int dx, int dy) {
            int rot = i == 0 ? 0xd8262c : i % 2 == 0 ? 0xc9252b : 0xb91f26;
            boolean quer = dx != 0;
            float l = c * 0.04f, q = c * 0.14f;
            float ax = quer ? l : q, ay = quer ? q : l, w = c - 2 * ax, h = c - 2 * ay;
            p.kiste(x + ax, y + ay, w, h, c * 0.09f, 0x4a0f13);
            p.kiste(x + ax + c * 0.05f, y + ay + c * 0.05f, w - c * 0.1f, h - c * 0.1f, c * 0.07f, rot);
            if (quer) p.r(x + ax + c * 0.05f, y + c * 0.44f, w - c * 0.1f, c * 0.12f, 0xf4efe4); else p.r(x + c * 0.44f, y + ay + c * 0.05f, c * 0.12f, h - c * 0.1f, 0xf4efe4);
            for (int k = 0; k < 2; k++) for (int m = 0; m < 2; m++) {
                float a = c * (0.2f + k * 0.36f), b = c * (m == 0 ? 0.23f : 0.63f);
                p.r(x + (quer ? a : b), y + (quer ? b : a), quer ? c * 0.24f : c * 0.14f, quer ? c * 0.14f : c * 0.24f, 0x9ad8ee);
            }
            if (i > 0) return;
            float vx = x + c / 2 + dx * c * 0.42f, vy = y + c / 2 + dy * c * 0.42f;
            if (dx == 0 && dy == 0) return;
            for (int m = -1; m <= 1; m += 2) p.r(vx - c * 0.06f + dy * m * c * 0.22f, vy - c * 0.06f + dx * m * c * 0.22f, c * 0.13f, c * 0.13f, 0xfff2a0);
        }
        private void gast(Stift p, float x, float y, float c, float hoch, int art) {
            p.r(x + c * 0.25f, y + c * 0.05f, c * 0.5f, c * 0.08f, 0x99947f);
            y += hoch;
            int hemd = art == 0 ? 0x2f6fd0 : art == 1 ? 0x2c9a57 : art == 2 ? 0x8a3fb0 : 0xe08a1e;
            p.r(x + c * 0.36f, y + c * 0.1f, c * 0.11f, c * 0.2f, 0x2a2f45); p.r(x + c * 0.53f, y + c * 0.1f, c * 0.11f, c * 0.2f, 0x2a2f45);
            p.r(x + c * 0.32f, y + c * 0.3f, c * 0.36f, c * 0.28f, hemd);
            p.r(x + c * 0.22f, y + c * 0.44f, c * 0.1f, c * 0.32f, hemd);
            p.r(x + c * 0.36f, y + c * 0.58f, c * 0.28f, c * 0.24f, 0xf0c39a);
            p.r(x + c * 0.34f, y + c * 0.78f, c * 0.32f, c * 0.1f, 0x4a2f1a);
        }
        private void haus(Stift p, float x, float y, float c, int art) {
            int dach = art == 0 ? 0x5a6b86 : art == 1 ? 0x86604a : 0x4f7a78;
            p.r(x + c * 0.04f, y + c * 0.02f, c * 0.92f, c * 0.92f, 0x2f333d);
            p.r(x + c * 0.04f, y + c * 0.16f, c * 0.92f, c * 0.8f, dach);
            p.r(x + c * 0.12f, y + c * 0.24f, c * 0.76f, c * 0.64f, misch(dach, 0xffffff, 0.18f));
            p.r(x + c * 0.2f, y + c * 0.5f, c * 0.24f, c * 0.24f, 0x3a3f4c); p.r(x + c * 0.56f, y + c * 0.34f, c * 0.2f, c * 0.14f, 0xe8e4d8);
        }
    }

    // ---------- LAGERHAUS ----------
    static final class LagerBild extends Bild<Lagerhaus> {
        private static final int[] F = {0, 0x3aa7c9, 0xe5b53a, 0x8d5fc2, 0xd9772b, 0x3f6fd1, 0x54a94a, 0xc9433f, 0xece4d0};
        LagerBild(Lagerhaus s) { super(s); }
        @Override int grund() { return 0x2a2320; }
        private void kiste(Stift p, float x, float y, float c, int art) {
            int f = F[art];
            p.r(x, y, c, c, misch(f, 0, 0.5f));
            p.r(x + c * 0.07f, y + c * 0.09f, c * 0.86f, c * 0.84f, f);
            p.r(x + c * 0.07f, y + c * 0.8f, c * 0.86f, c * 0.13f, misch(f, 0xffffff, 0.4f));
            p.r(x + c * 0.2f, y + c * 0.22f, c * 0.6f, c * 0.5f, misch(f, 0, 0.2f));
            p.r(x + c * 0.2f, y + c * 0.42f, c * 0.6f, c * 0.1f, misch(f, 0xffffff, 0.22f));
        }
        @Override void male(Stift p) {
            float c = s.c, b = Lagerhaus.B * c, h = Lagerhaus.H * c;
            // Wellblech im Hintergrund, Regal aus Stahl
            for (float x = 0; x < s.breite; x += 6) p.r(x, 0, 3, 100, 0x302824);
            p.r(s.ox - 2, s.oy - 2, b + 4, h + 4, 0xb5632a);
            p.r(s.ox - 1, s.oy - 1, b + 2, h + 3, 0x6e3a17);
            p.r(s.ox, s.oy, b, h, 0x15171c);
            for (int x = 1; x < Lagerhaus.B; x++) p.r(s.ox + x * c - 0.12f, s.oy, 0.24f, h, 0x23262e);
            for (int y = 1; y < Lagerhaus.H; y++) p.r(s.ox, s.oy + y * c - 0.12f, b, 0.24f, 0x23262e);
            for (int y = 0; y < Lagerhaus.H; y++) for (int x = 0; x < Lagerhaus.B; x++) {
                if (s.regal[y][x] == 0) continue;
                if (s.voll[y] && (int) (s.blink * 24) % 2 == 0) p.r(s.ox + x * c, s.oy + y * c, c, c, 0xfff6cf);
                else kiste(p, s.ox + x * c, s.oy + y * c, c, s.regal[y][x]);
            }
            if (s.blink <= 0 && s.zustand != Spiel.START) {
                int u = s.schatten();
                for (int i = 0; i < s.zellen; i++) {
                    float x = s.ox + (s.px + s.stein[i * 2]) * c, y = s.oy + (u + s.stein[i * 2 + 1]) * c;
                    p.deck = 0.3f; p.r(x + c * 0.08f, y + c * 0.08f, c * 0.84f, c * 0.84f, F[s.art + 1]); p.deck = 1;
                }
                for (int i = 0; i < s.zellen; i++) if (s.py + s.stein[i * 2 + 1] < Lagerhaus.H) kiste(p, s.ox + (s.px + s.stein[i * 2]) * c, s.oy + (s.py + s.stein[i * 2 + 1]) * c, c, s.art + 1);
            }
            float[] v = s.vorschau;
            p.kiste(v[0], v[1], v[2], v[3], 1, 0x15171c);
            p.text("NÄCHSTE", v[0] + 3, v[1] + v[3] - 2.5f, 3.6f, v[2] - 4, 0xc9bfae, 0);
            int n = Lagerhaus.KANTE[s.naechste], z = Lagerhaus.FORM[s.naechste].length / 2;
            float g = 5.2f, mx = 0, my = 0, ix = 9, iy = 9;
            for (int i = 0; i < z; i++) { int x = Lagerhaus.FORM[s.naechste][i * 2], y = Lagerhaus.FORM[s.naechste][i * 2 + 1]; mx = Math.max(mx, x + 1); my = Math.max(my, y + 1); ix = Math.min(ix, x); iy = Math.min(iy, y); }
            for (int i = 0; i < z && n > 0; i++)
                kiste(p, v[0] + v[2] / 2 + (Lagerhaus.FORM[s.naechste][i * 2] - (mx + ix) / 2) * g, v[1] + 9.5f + (Lagerhaus.FORM[s.naechste][i * 2 + 1] - (my + iy) / 2) * g, g, s.naechste + 1);
            taste(p, s.links, 0x3f6fb5, s.halt == 1); p.pfeil(m(s.links, 0), m(s.links, 1), 11, 2, 0xffffff);
            taste(p, s.rechts, 0x3f6fb5, s.halt == 2); p.pfeil(m(s.rechts, 0), m(s.rechts, 1), 11, 0, 0xffffff);
            taste(p, s.drehen, 0x3c8f55, false); drehpfeil(p, m(s.drehen, 0), m(s.drehen, 1) + 3);
            p.text("DREHEN", m(s.drehen, 0), s.drehen[1] + 7, 3.8f, s.drehen[2] - 2, 0xffffff, 1);
            taste(p, s.fallen, 0xb5532f, false); p.r(m(s.fallen, 0) - 2, m(s.fallen, 1) + 6, 4, 7, 0xffffff); p.pfeil(m(s.fallen, 0), m(s.fallen, 1) + 3, 9, 3, 0xffffff);
            p.text("ABWURF", m(s.fallen, 0), s.fallen[1] + 7, 3.8f, s.fallen[2] - 2, 0xffffff, 1);
        }
        private static void taste(Stift p, float[] r, int f, boolean an) { p.taste(r[0], r[1], r[2], r[3], f, an); }
        private static float m(float[] r, int a) { return r[a] + r[a + 2] / 2; }
        private static void drehpfeil(Stift p, float x, float y) {
            p.kreis(x, y, 7, 0xffffff); p.kreis(x, y, 4.2f, 0x3c8f55);
            p.r(x, y - 7.2f, 8, 7, 0x3c8f55); p.pfeil(x + 5.4f, y - 1.5f, 6.5f, 3, 0xffffff);
        }
    }

    // ---------- ABRISS ----------
    static final class AbrissBild extends Bild<Abriss> {
        private static final int[] F = {0xb5523f, 0xc98a4a, 0xd6b35c, 0x7a9a5c, 0x5b8fa8, 0x8a6aa5, 0xb5523f, 0xc98a4a};
        AbrissBild(Abriss s) { super(s); }
        @Override int grund() { return 0x1d2733; }
        private Stift p;
        private void q(float x, float y, float w, float h, int f) { p.r(s.ox + x * s.k, s.oy + y * s.k, w * s.k, h * s.k, f); }
        @Override void male(Stift stift) {
            p = stift;
            // Abendhimmel und Baustelle
            q(0, 0, Abriss.W, Abriss.H, 0x37566f);
            q(0, 0, Abriss.W, 46, 0x5d7484); q(0, 0, Abriss.W, 26, 0xa08a78);
            for (int i = 0; i < 10; i++) { float h = 14 + i * 37 % 19; q(i * 15.5f, 3, 12, h, 0x4a5560); for (int j = 0; j < 3; j++) q(i * 15.5f + 2 + j * 3.4f, h - 3, 1.6f, 2, 0xd8b878); }
            q(0, 0, Abriss.W, 3, 0x6b5138);
            for (int i = 0; i < 15; i++) q(i * 10 + (i % 3), 2, 5, 1.4f, 0x8a6a48);
            for (int i = 0; i < s.stein.length; i++) {
                if (s.stein[i] <= 0) continue;
                float x = Abriss.SX + i % Abriss.SPALTEN * Abriss.SW, y = Abriss.SY - (i / Abriss.SPALTEN + 1) * Abriss.SH;
                boolean beton = s.stein[i] > 1;
                int f = beton ? 0x9aa0a6 : F[i / Abriss.SPALTEN];
                q(x, y, Abriss.SW, Abriss.SH, 0x1d2027);
                q(x + 0.3f, y + 0.3f, Abriss.SW - 0.6f, Abriss.SH - 0.6f, f);
                q(x + 0.3f, y + Abriss.SH - 1.1f, Abriss.SW - 0.6f, 0.8f, misch(f, 0xffffff, 0.35f));
                if (beton) { q(x + 2, y + 1.6f, 8, 0.6f, 0x70767d); q(x + 2, y + 3.1f, 8, 0.6f, 0x70767d); }
                else for (int k = 0; k < 2; k++) { q(x + 2 + k * 4.8f, y + 1.3f, 3.2f, 2.6f, 0x27313f); q(x + 2 + k * 4.8f, y + 1.3f, 1.4f, 2.6f, 0xffe29a); }
            }
            for (int i = 0; i < Abriss.GABEN; i++) if (s.ga[i] >= 0) {
                int f = s.ga[i] == Abriss.BREIT ? 0x3f8fd8 : s.ga[i] == Abriss.ZWEI ? 0xd85a3f : 0x3fa45a;
                float x = s.gx[i], y = s.gy[i];
                q(x - 3.4f, y - 2.6f, 6.8f, 5.2f, 0x14181f); q(x - 2.9f, y - 2.1f, 5.8f, 4.2f, f);
                if (s.ga[i] == Abriss.BREIT) { q(x - 2, y - 0.4f, 4, 0.8f, 0xffffff); q(x - 2.2f, y - 1, 0.7f, 2, 0xffffff); q(x + 1.5f, y - 1, 0.7f, 2, 0xffffff); }
                else if (s.ga[i] == Abriss.ZWEI) { q(x - 2, y - 0.8f, 1.6f, 1.6f, 0xffffff); q(x + 0.4f, y - 0.8f, 1.6f, 1.6f, 0xffffff); }
                else { q(x - 0.6f, y - 1.5f, 1.2f, 3, 0xffe27a); q(x - 1.6f, y - 0.5f, 3.2f, 1, 0xffe27a); }
            }
            // Bagger mit Schaufel über die ganze Breite
            float b = s.baggerBreite(), x = s.bagger - b / 2, y = Abriss.PY;
            q(x, y, b, 1.7f, 0x20242c); q(x + 0.4f, y + 0.4f, b - 0.8f, 1.1f, s.breitZeit > 0 && s.breitZeit < 3 && (int) (uhr * 8) % 2 == 0 ? 0xffffff : 0xffc428);
            for (int i = 0; i < b / 4; i++) q(x + 0.8f + i * 4, y + 0.4f, 1.6f, 1.1f, 0x2a2a2a);
            q(s.bagger - 6, y - 3.6f, 12, 3.6f, 0xd99a12); q(s.bagger - 2, y - 3, 5, 2.4f, 0x9ad8ee); q(s.bagger - 7, y - 5.4f, 14, 1.9f, 0x262a31);
            for (int i = 0; i < 5; i++) q(s.bagger - 6 + i * 2.6f, y - 5, 1.2f, 1.2f, 0x59606b);
            for (int i = 0; i < Abriss.KUGELN; i++) if (s.da[i]) {
                p.kreis(s.ox + s.kx[i] * s.k, s.oy + s.ky[i] * s.k, Abriss.R * 1.15f * s.k, 0x14181f);
                p.kreis(s.ox + s.kx[i] * s.k, s.oy + s.ky[i] * s.k, Abriss.R * 0.9f * s.k, 0xc9d2dc);
                q(s.kx[i] - 0.9f, s.ky[i] + 0.3f, 0.8f, 0.8f, 0xffffff);
            }
            for (int i = 0; i < s.leben - (s.klebt ? 1 : 0); i++) p.kreis(s.ox + (4 + i * 5) * s.k, s.oy + 95.3f * s.k, 1.6f * s.k, 0xc9d2dc);
            if (s.pause > 0) p.text("ALLES ABGERISSEN", s.breite / 2, 58, 7, s.breite - 10, 0xffe27a, 1);
            else if (s.klebt && s.zustand == Spiel.LAUF) p.text("ZIEHEN UND LOSLASSEN", s.breite / 2, 34, 4.6f, s.breite - 10, 0xffffff, 1);
        }
    }

    // ---------- GELDSTAPEL ----------
    static final class GeldBild extends Bild<Geldstapel> {
        private static final int[] F = {0, 0xb9a37a, 0xe2b13c, 0xd0463c, 0x3f9d57, 0x3a6fc4, 0x8f6b3f, 0xb04a97, 0x7a55b8, 0x1f8f9c, 0xd9702a, 0x2f3b52, 0xc23a6b, 0x3f7d3a, 0xe0c040};
        private static final String[] T = new String[Geldstapel.WERT.length];
        static { for (int i = 1; i < T.length; i++) T[i] = String.valueOf(Geldstapel.WERT[i]); }
        GeldBild(Geldstapel s) { super(s); }
        @Override int grund() { return 0x3b2618; }
        @Override void male(Stift p) {
            float c = s.c, b = 4 * c;
            // Holztisch mit Filzmatte
            for (float y = 0; y < 100; y += 12.5f) { p.r(0, y, s.breite, 12.1f, ((int) (y / 12.5f)) % 2 == 0 ? 0x4a3120 : 0x432c1c); }
            p.kiste(s.ox - 1.8f, s.oy - 1.8f, b + 3.6f, b + 3.6f, 1.5f, 0x12301f);
            p.r(s.ox - 0.6f, s.oy - 0.6f, b + 1.2f, b + 1.2f, 0x1d5136);
            for (int i = 0; i < 16; i++) p.kiste(s.ox + i % 4 * c + 1, s.oy + i / 4 * c + 1, c - 2, c - 2, 1, 0x19452e);
            float f = s.weg > 0 ? 1 - s.weg / 0.1f : 1;
            boolean rutscht = s.weg > 0;
            for (int i = 0; i < 16; i++) {
                int v = s.feld[i];
                if (v == 0) continue;
                float x = s.ox + i % 4 * c, y = s.oy + i / 4 * c;
                if (rutscht) {
                    if (s.von[i] < 0) continue; // frisch gelegt, erscheint nach dem Rutschen
                    if (s.von2[i] >= 0) { rutsch(p, s.von2[i], x, y, f, s.alt[s.von2[i]]); rutsch(p, s.von[i], x, y, f, s.alt[s.von[i]]); }
                    else rutsch(p, s.von[i], x, y, f, v);
                } else note(p, x, y, c, v);
            }
        }
        private void rutsch(Stift p, int von, float x, float y, float f, int v) {
            float a = s.ox + von % 4 * s.c, b = s.oy + von / 4 * s.c;
            note(p, a + (x - a) * f, b + (y - b) * f, s.c, v);
        }
        private void note(Stift p, float x, float y, float c, int v) {
            if (v < 0) { // Rechnung mit verbleibenden Zügen
                p.r(x + 3.5f, y + 1.6f, c - 7, c - 3.2f, 0x9a958a); p.r(x + 3.9f, y + 2, c - 7.8f, c - 4, 0xf3efe4);
                p.r(x + 3.9f, y + c - 7.4f, c - 7.8f, 5.4f, 0xc93a32); p.text("RECHNUNG", x + c / 2, y + c - 3.2f, 3, c - 9, 0xffffff, 1);
                p.text(zahl(-v), x + c / 2, y + c / 2 + 3, 7, c - 9, 0x3a3a3a, 1);
                for (int i = 0; i < 2; i++) p.r(x + 6, y + 3.6f + i * 1.8f, c - 12 - i * 3, 0.7f, 0xb0aa9c);
                return;
            }
            int f = F[v], lagen = Math.min(5, (v + 1) / 2);
            for (int i = 0; i < lagen; i++) p.r(x + 1.6f, y + 3.2f + i * 0.9f, c - 3.2f, 0.7f, i % 2 == 0 ? misch(f, 0, 0.5f) : misch(f, 0xffffff, 0.45f));
            float u = y + 3.2f + lagen * 0.9f, h = c - 6 - lagen * 0.9f;
            p.r(x + 1.6f, u, c - 3.2f, h, misch(f, 0, 0.4f));
            p.r(x + 2.1f, u + 0.5f, c - 4.2f, h - 1, misch(f, 0xffffff, 0.12f));
            p.r(x + 3.1f, u + 1.5f, c - 6.2f, h - 3, f);
            p.r(x + 3.1f, u + h - 3.6f, 3.2f, 1.8f, misch(f, 0xffffff, 0.55f)); p.r(x + c - 6.3f, u + 1.8f, 3.2f, 1.8f, misch(f, 0xffffff, 0.55f));
            p.kreis(x + c / 2, u + h / 2, Math.min(h / 2 - 2, 6.2f), misch(f, 0, 0.18f));
            p.text(T[v], x + c / 2, u + h / 2 + 3.3f, 6.6f, c - 6, 0xffffff, 1);
        }
    }

    // ---------- BLINDGÄNGER ----------
    static final class BombenBild extends Bild<Blindgaenger> {
        private static final int[] F = {0, 0x1f5fc0, 0x2c8a3c, 0xc9332c, 0x5a2f9a, 0x8a3a1a, 0x1a8a8a, 0x222222, 0x666666};
        BombenBild(Blindgaenger s) { super(s); }
        @Override int grund() { return 0x4b5f3a; }
        @Override void male(Stift p) {
            float c = s.c;
            for (int i = 0; i < 26; i++) p.r(i * 37 % s.breite, i * 23 % 100, 2.5f, 1, 0x587047);
            p.r(s.ox - 1, s.oy - 1, Blindgaenger.B * c + 2, Blindgaenger.H * c + 2, 0x33261a);
            for (int i = 0; i < Blindgaenger.N; i++) {
                float x = s.ox + i % Blindgaenger.B * c, y = s.oy + i / Blindgaenger.B * c;
                boolean zeig = s.aus && s.bombe[i];
                if (s.offen[i] || zeig) {
                    p.r(x, y, c, c, 0x5a4128); p.r(x + 0.25f, y + 0.25f, c - 0.5f, c - 0.5f, i == s.getroffen ? 0xe0492e : 0xb08c5e);
                    if (!zeig) { p.r(x + c * 0.15f, y + c * 0.12f, c * 0.14f, c * 0.08f, 0x9a784c); p.r(x + c * 0.66f, y + c * 0.78f, c * 0.18f, c * 0.08f, 0x9a784c); }
                    if (zeig) bombe(p, x, y, c);
                    else if (s.zahl[i] > 0) p.text(zahl(s.zahl[i]), x + c / 2 + 0.3f, y + c * 0.79f, c * 0.6f, c, F[s.zahl[i]], 1);
                } else {
                    boolean hell = (i % Blindgaenger.B + i / Blindgaenger.B) % 2 == 0;
                    p.r(x, y, c, c, 0x2f4a22); p.r(x + 0.25f, y + 0.9f, c - 0.5f, c - 1.15f, hell ? 0x6fa648 : 0x659a41);
                    p.r(x + 0.25f, y + c - 1.4f, c - 0.5f, 1.1f, 0x8fc463);
                    p.r(x + c * (0.2f + i * 13 % 5 * 0.1f), y + c * 0.36f, c * 0.06f, c * 0.16f, 0x4f8030); p.r(x + c * (0.3f + i * 7 % 4 * 0.12f), y + c * 0.56f, c * 0.06f, c * 0.14f, 0x4f8030);
                    if (s.flagge[i]) flagge(p, x + c * 0.5f, y + c * 0.5f, c);
                }
            }
            taste(p, s.graben, !s.setzen, 0x9a6a36, "GRABEN");
            taste(p, s.markieren, s.setzen, 0xb8362f, "FLAGGE");
            if (s.pause > 0) { p.kiste(s.breite / 2 - 42, 42, 84, 17, 1.5f, 0x1c2a18); p.text("BAUSTELLE GERÄUMT", s.breite / 2, 54, 6, 78, 0xffe27a, 1); }
        }
        private void taste(Stift p, float[] r, boolean an, int f, String t) {
            if (an) p.kiste(r[0] - 0.8f, r[1] - 0.8f, r[2] + 1.6f, r[3] + 1.6f, 1.2f, 0xffe27a);
            p.taste(r[0], r[1], r[2], r[3], an ? f : misch(f, 0x3a3f3a, 0.55f), an);
            boolean hoch = r[3] > 20;
            float x = hoch ? r[0] + r[2] / 2 : r[0] + 9, y = hoch ? r[1] + r[3] * 0.62f : r[1] + r[3] / 2;
            if (r == s.markieren) flagge(p, x, y, 13);
            else { p.linie(x - 4.5f, y - 4.5f, x + 3, y + 3, 1.6f, 0xe8d0a0); p.kiste(x - 6.5f, y - 6.5f, 5.5f, 5.5f, 1, 0xc9d2dc); p.r(x + 1.6f, y + 2.4f, 4, 1.6f, 0xe8d0a0); }
            if (hoch) p.text(t, x, r[1] + 7, 3.8f, r[2] - 2, 0xffffff, 1); else p.text(t, r[0] + 17, y + 2.2f, 4.4f, r[2] - 18, 0xffffff, 0);
        }
        private static void flagge(Stift p, float x, float y, float c) {
            p.r(x - c * 0.18f, y - c * 0.32f, c * 0.08f, c * 0.66f, 0x2a2018); p.r(x - c * 0.28f, y - c * 0.34f, c * 0.3f, c * 0.08f, 0x2a2018);
            p.r(x - c * 0.1f, y + c * 0.02f, c * 0.36f, c * 0.3f, 0xe23b31); p.r(x - c * 0.1f, y + c * 0.24f, c * 0.36f, c * 0.08f, 0xff7a66);
        }
        private static void bombe(Stift p, float x, float y, float c) {
            p.kreis(x + c * 0.5f, y + c * 0.44f, c * 0.3f, 0x23272e); p.r(x + c * 0.42f, y + c * 0.7f, c * 0.16f, c * 0.12f, 0x59606b);
            p.r(x + c * 0.36f, y + c * 0.5f, c * 0.1f, c * 0.1f, 0xc9d2dc); p.r(x + c * 0.28f, y + c * 0.38f, c * 0.44f, c * 0.07f, 0xe0a62e);
        }
    }

    // ---------- STADTTAUBE ----------
    static final class TaubenBild extends Bild<Stadttaube> {
        /** Himmel oben, Himmel unten, ferne Häuser für Tag, Abend und Nacht. */
        private static final int[][] H = {{0x6fb7e8, 0xcfeaf5, 0x9fbfd2}, {0x5b5f9e, 0xf0a878, 0x8a6f94}, {0x141a38, 0x32406e, 0x27315a}};
        TaubenBild(Stadttaube s) { super(s); }
        @Override int grund() { return 0x6fb7e8; }
        @Override void male(Stift p) {
            float w = s.breite, zeit = Math.min(2, s.haeuser / 12f);
            int a = Math.min(1, (int) zeit); float t = zeit - a;
            int oben = misch(H[a][0], H[a + 1][0], t), unten = misch(H[a][1], H[a + 1][1], t), fern = misch(H[a][2], H[a + 1][2], t);
            for (int i = 0; i < 10; i++) p.r(0, i * 10, w, 10.2f, misch(unten, oben, i / 9f));
            p.kreis(w * 0.78f, 78, 6, zeit > 1.4f ? 0xe8ecff : 0xfff2b0);
            for (int e = 0; e < 2; e++) {
                float v = e == 0 ? 0.12f : 0.3f, b = e == 0 ? 15 : 21;
                int n = (int) (w / b) + 2, start = (int) (s.strecke * v / b);
                int f = e == 0 ? fern : misch(fern, 0x2a3040, 0.35f);
                for (int i = start; i < start + n; i++) {
                    float x = i * b - s.strecke * v, h = (e == 0 ? 34 : 18) + i * 47 % 23;
                    p.r(x, 0, b - 1.5f, h, f);
                    if (e == 1) for (int j = 0; j < 3; j++) for (int k = 0; k < (int) (h / 8); k++) if ((i * 5 + j * 3 + k) % 4 != 0) p.r(x + 2.5f + j * 6, k * 7 + 6, 2.6f, 3, misch(f, 0xffe29a, 0.2f + 0.35f * zeit / 2));
                }
            }
            for (int i = 0; i < Stadttaube.N; i++) {
                float x = s.hx[i] - Stadttaube.HB / 2, b = Stadttaube.HB, u = s.mitte[i] - s.luecke[i] / 2, o = s.mitte[i] + s.luecke[i] / 2;
                if (x > w || x + b < 0) { brot(p, i); continue; }
                int f = i % 3 == 0 ? 0xb5674a : i % 3 == 1 ? 0x5f7f98 : 0xa88f5e;
                p.r(x, 0, b, u, 0x20252e); p.r(x + 0.6f, 0, b - 1.2f, u - 0.6f, f);
                p.r(x - 1, u - 3, b + 2, 3, 0x20252e); p.r(x - 0.4f, u - 2.4f, b + 0.8f, 1.8f, misch(f, 0xffffff, 0.35f));
                for (float y = u - 8; y > 6; y -= 6) for (int k = 0; k < 3; k++) p.r(x + 2 + k * 4.2f, y, 2.6f, 3.4f, (i + k + (int) y) % 3 == 0 ? 0xffe29a : 0x2c3a4a);
                // Kranlast am Seil
                p.r(x + b / 2 - 0.4f, o + 9, 0.8f, 100 - o, 0x20252e);
                p.r(x, o, b, 9, 0x20252e); p.r(x + 0.6f, o + 0.6f, b - 1.2f, 7.8f, 0xf0b429);
                for (int k = 0; k < 4; k++) p.r(x + 0.6f + k * 3.8f, o + 0.6f, 1.9f, 7.8f, 0x2a2a2a);
                p.linie(x + 1, o + 9, x + b / 2, o + 15, 0.6f, 0x20252e); p.linie(x + b - 1, o + 9, x + b / 2, o + 15, 0.6f, 0x20252e);
                for (float y = o + 18; y < 100; y += 8) p.r(x + b / 2 - 1.2f, y, 2.4f, 1, 0x20252e);
                brot(p, i);
            }
            p.r(0, 0, w, Stadttaube.BODEN, 0x4a4f59); p.r(0, Stadttaube.BODEN - 0.9f, w, 0.9f, 0x9aa1ad);
            for (float x = -s.strecke % 12; x < w; x += 12) p.r(x, 1.6f, 6, 0.8f, 0xe8e4d8);
            taube(p, Stadttaube.X, s.y);
        }
        private void brot(Stift p, int i) {
            if (!s.brot[i]) return;
            float x = s.hx[i] + Stadttaube.ABSTAND / 2, y = s.brotY(i) + (float) Math.sin(uhr * 4 + i);
            p.kiste(x - 3, y - 2.2f, 6, 4.4f, 1, 0x7a4a1c); p.kiste(x - 2.5f, y - 1.7f, 5, 3.6f, 0.8f, 0xe0a050); p.r(x - 1.4f, y - 0.2f, 0.8f, 1.6f, 0xf6d49a); p.r(x + 0.6f, y - 0.2f, 0.8f, 1.6f, 0xf6d49a);
        }
        private void taube(Stift p, float x, float y) {
            float n = Math.max(-1.4f, Math.min(1.4f, s.vy / 45)); // Kopf hoch oder runter
            p.r(x - 7, y - 0.8f - n, 3.4f, 1.8f, 0x4a5468);
            p.kiste(x - 4.4f, y - 2.8f, 8.4f, 5.4f, 1.3f, 0x2f3646); p.kiste(x - 3.9f, y - 2.3f, 7.4f, 4.5f, 1.1f, 0x8d99ad);
            p.r(x + 0.6f, y + 0.4f + n, 3.2f, 2.4f, 0x3f9a7a); p.r(x + 0.6f, y - 0.6f + n * 0.6f, 3.2f, 1.2f, 0x8a5fae);
            p.kiste(x + 1.4f, y + 1.6f + n, 4.2f, 3.8f, 0.8f, 0x2f3646); p.kiste(x + 1.8f, y + 2 + n, 3.4f, 3, 0.6f, 0x6b7890);
            p.r(x + 3.4f, y + 3.4f + n, 1.1f, 1.1f, 0xffffff); p.r(x + 3.8f, y + 3.4f + n, 0.7f, 0.8f, 0xc93a22);
            p.r(x + 5.4f, y + 2.5f + n, 1.9f, 1, 0xf0a030);
            float f = s.fluegel > 0.11f ? 2.8f : s.fluegel > 0 ? -2.6f : (float) Math.sin(uhr * 9) * 1.2f;
            p.kiste(x - 3.4f, y + Math.min(f, 0) - 0.6f, 4.4f, Math.abs(f) + 1.6f, 0.5f, 0x4a5468); p.r(x - 3, y + f * 0.6f, 3.4f, 0.8f, 0xc3cbd8);
            p.r(x - 1.4f, y - 3.8f, 0.7f, 1.2f, 0xe06a5a); p.r(x + 0.4f, y - 3.8f, 0.7f, 1.2f, 0xe06a5a);
        }
    }

    // ---------- HOCHHAUS ----------
    static final class TurmBild extends Bild<Hochhaus> {
        private static final int[] F = {0xd65a4a, 0xe08a3c, 0xe5b83e, 0x7fae4e, 0x3f9d8a, 0x3f7fc0, 0x6a62bd, 0xa857a8, 0xc94f7c};
        TurmBild(Hochhaus s) { super(s); }
        @Override int grund() { return 0x86c5ea; }
        @Override void male(Stift p) {
            float w = s.breite, m = w / 2, kam = s.kamera, hoehe = Math.min(1, s.stock / 45f);
            for (int i = 0; i < 10; i++) p.r(0, i * 10, w, 10.2f, misch(misch(0xd8eef6, 0x6d5f9e, hoehe), misch(0x6fb7e8, 0x141a38, hoehe), i / 9f));
            if (hoehe > 0.5f) for (int i = 0; i < 24; i++) { float y = (i * 41 % 100 - kam * 0.1f) % 100; p.r(i * 53 % w, y < 0 ? y + 100 : y, 0.7f, 0.7f, 0xffffff); }
            for (int i = 0; i < 5; i++) { // Wolken ziehen langsam nach unten weg
                float y = 60 + i * 34 - kam * 0.35f, x = (i * 61 + uhr * 1.5f) % (w + 40) - 20;
                y = (y % 170 + 170) % 170 - 30;
                p.kiste(x, y, 20, 4, 1.4f, misch(0xffffff, 0x8a90b8, hoehe)); p.kiste(x + 4, y + 2.5f, 11, 4, 1.4f, misch(0xffffff, 0x8a90b8, hoehe));
            }
            float basis = 14 - kam;
            for (int i = 0; i < (int) (w / 13) + 1; i++) p.r(i * 13, 0, 11.5f, 26 + i * 29 % 21 - kam * 0.6f, misch(0x8fb0c4, 0x3a3f66, hoehe));
            p.r(0, 0, w, basis, 0x5a5f69); p.r(0, basis - 1.4f, w, 1.4f, 0xa7adb8);
            int ab = Math.max(0, (int) ((kam - 24) / Hochhaus.SH));
            for (int i = ab; i < s.stock; i++) stock(p, m + s.sx[i], basis + i * Hochhaus.SH, s.sw[i], i);
            if (s.rw > 0) stock(p, m + s.rx, basis + s.ry, s.rw, s.stock);
            // Kran: Ausleger, Laufkatze und Seil
            p.r(0, 95.4f, w, 1.3f, 0xd99a12); p.r(0, 91.8f, w, 0.9f, 0xd99a12);
            for (float x = 0; x < w; x += 6) p.linie(x, 92.4f, x + 3, 95.6f, 0.6f, 0xb57f0c);
            if (!s.aus) {
                float y = basis + s.stock * Hochhaus.SH + s.hoch, x = m + s.x;
                p.r(x - 3, 90.4f, 6, 2.4f, 0x2a2f38);
                if (!s.faellt) { p.r(x - 0.35f, y + Hochhaus.SH + 3, 0.7f, 90.4f - y - Hochhaus.SH - 3, 0x2a2f38);
                    p.linie(x, y + Hochhaus.SH + 4, x - s.w * 0.4f, y + Hochhaus.SH, 0.5f, 0x2a2f38); p.linie(x, y + Hochhaus.SH + 4, x + s.w * 0.4f, y + Hochhaus.SH, 0.5f, 0x2a2f38); }
                stock(p, x, y, s.w, s.stock);
            }
            if (s.jubel > 0) {
                float y = basis + (s.stock - 1) * Hochhaus.SH, b = s.sw[s.stock - 1] / 2 + (0.6f - s.jubel) * 14;
                p.deck = s.jubel / 0.6f;
                p.r(m + s.sx[s.stock - 1] - b, y - 0.5f, 2 * b, 1, 0xffffff);
                p.text(s.serie >= 3 ? "GENAU! BREITER" : "GENAU!", m + s.sx[s.stock - 1], y + 30 - s.jubel * 8, 5.4f, 90, 0xfff2a0, 1);
                p.deck = 1;
            }
        }
        private static void stock(Stift p, float cx, float y, float b, int i) {
            int f = F[i % F.length]; float x = cx - b / 2, h = Hochhaus.SH;
            p.r(x, y, b, h, 0x232833);
            if (b < 1) return;
            p.r(x + 0.5f, y + 0.4f, b - 1, h - 0.8f, f); p.r(x + 0.5f, y + h - 1.5f, b - 1, 1.1f, misch(f, 0xffffff, 0.4f)); p.r(x + 0.5f, y + 0.4f, b - 1, 0.8f, misch(f, 0, 0.3f));
            int n = (int) ((b - 2) / 5);
            float r = (b - n * 5 + 1.8f) / 2;
            for (int k = 0; k < n; k++) { p.r(x + r + k * 5, y + 2.1f, 3.2f, 3.6f, (i * 3 + k * 5) % 4 == 0 ? 0x2c3a4a : 0xffe9a8); p.r(x + r + k * 5 + 1.4f, y + 2.1f, 0.4f, 3.6f, 0x232833); }
        }
    }

    // ---------- VIERERREIHE ----------
    static final class ViererBild extends Bild<Viererreihe> {
        ViererBild(Viererreihe s) { super(s); }
        @Override int grund() { return 0x4a1f2c; }
        @Override void male(Stift p) {
            float c = s.c, b = Viererreihe.B * c, h = Viererreihe.H * c;
            for (int i = 0; i * 14 < s.breite; i++) p.r(i * 14, 0, 7, 100, 0x521f30); // Tapete wie in der Beiz
            p.r(0, 0, s.breite, s.oy + 2, 0x6b4526); p.r(0, s.oy + 1.4f, s.breite, 0.8f, 0x8a5c34);
            int sp = s.zeiger;
            if (sp >= 0 && s.ichDran()) { p.deck = 0.16f; p.r(s.ox + sp * c, s.oy, c, h + c, 0xffffff); p.deck = 1; }
            p.r(s.ox - 1, s.oy, b + 2, h + 1, 0x20303a);
            // Loch für Loch: dunkle Rückwand, dann die Münze, der Rahmen deckt die Ecken
            for (int i = 0; i < Viererreihe.B * Viererreihe.H; i++) {
                float x = s.ox + (i % 7 + 0.5f) * c, y = s.oy + (i / 7 + 0.5f) * c;
                p.r(x - c / 2 + 0.2f, y - c / 2 + 0.2f, c - 0.4f, c - 0.4f, 0x2f7f8c); p.r(x - c / 2 + 0.2f, y + c / 2 - 1, c - 0.4f, 0.8f, 0x58abb8);
                p.kreis(x, y, c * 0.42f, 0x173c44); p.kreis(x, y - 0.3f, c * 0.38f, 0x14202a);
                if (s.feld[i] != 0) muenze(p, x, y, c * 0.38f, s.feld[i]);
            }
            if (s.faelltSpalte >= 0) muenze(p, s.ox + (s.faelltSpalte + 0.5f) * c, s.oy + (s.faelltZeile + s.hoehe + 0.5f) * c, c * 0.38f, s.faelltWer);
            else if (s.ichDran() && s.zustand != Spiel.START) {
                float x = sp >= 0 ? s.ox + (sp + 0.5f) * c : s.breite / 2;
                muenze(p, x, s.oy + h + c * 0.52f + (sp >= 0 ? 0 : (float) Math.sin(uhr * 4) * 0.8f), c * 0.38f, Viererreihe.ICH);
            } else if (s.denkt > 0) muenze(p, s.breite / 2 + (float) Math.sin(uhr * 6) * c * 2, s.oy + h + c * 0.52f, c * 0.38f, Viererreihe.ER);
            if (s.ende > 0 && s.sieger != 0 && (int) (uhr * 6) % 2 == 0) for (int i : s.linie) ring(p, s.ox + (i % 7 + 0.5f) * c, s.oy + (i / 7 + 0.5f) * c, c);
            if (s.ende > 0) p.text(s.sieger == Viererreihe.ICH ? "RUNDE GEWONNEN" : s.sieger == 0 ? "UNENTSCHIEDEN" : "VIER FÜR " + s.gegner(), s.breite / 2, s.oy + h + c * 0.75f, 6, s.breite - 6, 0xffe27a, 1);
        }
        private static void ring(Stift p, float x, float y, float c) {
            float a = c / 2 - 0.3f;
            p.r(x - a, y - a, 2 * a, 1.1f, 0xffffff); p.r(x - a, y + a - 1.1f, 2 * a, 1.1f, 0xffffff); p.r(x - a, y - a, 1.1f, 2 * a, 0xffffff); p.r(x + a - 1.1f, y - a, 1.1f, 2 * a, 0xffffff);
        }
        /** Meine Münze ist golden mit Kreuz, die des Computers violett mit Balken. So geht es auch ohne Farbensehen. */
        private static void muenze(Stift p, float x, float y, float r, int wer) {
            int f = wer == Viererreihe.ICH ? 0xffc42e : 0xa04fd0;
            p.kreis(x, y, r, misch(f, 0, 0.35f)); p.kreis(x, y + 0.2f, r * 0.84f, f); p.kreis(x, y + 0.1f, r * 0.62f, misch(f, 0, 0.14f));
            int h = misch(f, 0xffffff, 0.65f);
            p.r(x - r * 0.38f, y - r * 0.13f, r * 0.76f, r * 0.26f, h);
            if (wer == Viererreihe.ICH) p.r(x - r * 0.13f, y - r * 0.38f, r * 0.26f, r * 0.76f, h);
        }
    }

    // ---------- EGG RACE ----------
    static final class EggBild extends Bild<EggRace> {
        private static final int INK = 0x192840, CREAM = 0xfff6db, GELB = 0xffc34b, ORANGE = 0xf25742;
        private Stift p;
        EggBild(EggRace s) { super(s); }
        @Override int grund() { return 0xffce93; }
        /** Strassenmass: y ab Trottoir. */
        private void block(float x, float y, float w, float h, int f) { p.r(x / EggRace.M, (y + EggRace.BODEN) / EggRace.M, w / EggRace.M, h / EggRace.M, f); }

        private void egg(float x, float y, boolean braun) {
            int schale = braun ? 0xb46130 : 0xfffdf3;
            block(x - 9, y - 8, 18, 15, INK); block(x - 6, y - 11, 12, 22, INK);
            block(x - 7, y - 6, 14, 11, schale); block(x - 4, y - 9, 8, 18, schale); block(x - 4, y + 1, 3, 4, 0xffdf90);
        }

        @Override void male(Stift stift) {
            p = stift;
            float w = s.breite * EggRace.M, weg = s.distance;
            block(w * 0.76f, 165, 72, 72, CREAM);
            for (int i = 0; i < 14; i++) {
                float x = i * 76 - weg * 0.16f % 1064;
                if (x < -76) x += 1064;
                int dach = 72 + i * 47 % 109;
                block(x, 0, 69, dach, 0xb68b90); block(x + 8, dach, 34, 9, 0xb68b90);
                for (int j = 28; j < dach - 8; j += 25) for (int k = 9; k < 60; k += 21) block(x + k, j, 9, 12, 0xffddaf);
            }
            block(0, 0, w, 44, 0x566583); block(0, 0, w, 6, INK); block(0, -60, w, 60, INK); block(0, -9, w, 9, 0x92a3b5);
            for (float x = -weg % 64; x < w; x += 64) block(x, -9, 3, 9, INK);
            for (float x = -weg % 128; x < w; x += 128) block(x, -36, 60, 5, 0xe8e4d8);
            for (EggRace.Section q : s.track) {
                float x = q.position - weg;
                if (q.obstacle == 1) {
                    block(x - 36, 74, 5, 226, INK); block(x + 31, 74, 5, 226, INK); block(x - 42, 32, 84, 42, INK); block(x - 38, 36, 76, 34, ORANGE);
                    block(x - 4, 50, 8, 16, CREAM);
                    for (int i = 0; i < 5; i++) block(x - 15 + i * 3, 53 - i * 3, 30 - i * 6, 3, CREAM);
                } else {
                    int h = q.obstacle == 2 ? 104 : 38;
                    block(x - 24, 0, 48, h, INK); block(x - 20, 4, 40, h - 8, ORANGE);
                    for (int i = 12; i < h - 6; i += 25) block(x - 20, i, 40, 8, CREAM);
                }
                for (int i = 0; i < 4; i++) if ((q.taken & (1 << i)) == 0) egg(x + EggRace.offset(i), q.eggHeight(i), i == 2 && q.obstacle == 2);
            }
            figur();
            p.taste(s.ducken[0], s.ducken[1], s.ducken[2], s.ducken[3], 0x08797d, s.duck > 0);
            p.pfeil(s.ducken[0] + 7, s.ducken[1] + 9, 7, 3, 0xffffff);
            p.text("DUCKEN", s.ducken[0] + 14, s.ducken[1] + 11.6f, 4.6f, 28, 0xffffff, 0);
        }

        private void figur() {
            float y = s.height;
            int schritt = y > 0 ? 7 : (int) (s.distance / 25) % 2 == 0 ? 4 : -3;
            if (s.duck > 0) {
                block(119, y, 35, 10, INK); block(124, y + 6, 25, 14, 0x008b91); block(144, y + 4, 17, 19, INK); block(151, y + 8, 10, 8, CREAM);
                return;
            }
            block(131 - schritt, y, 9, 16, INK); block(142 + schritt, y, 10, 16, INK); block(128 - schritt, y, 13, 5, GELB); block(142 + schritt, y, 13, 5, GELB);
            block(128, y + 14, 23, 20, 0x00777f); block(120, y + 18, 10, 12, INK); block(129, y + 31, 24, 19, INK); block(136, y + 33, 17, 12, CREAM);
            block(147, y + 38, 4, 6, INK); block(127, y + 46, 31, 5, GELB); block(130, y + 51, 18, 4, GELB);
        }
    }
}
