package ch.blockcity.activities.spiele;

/** Wanderweg mit Tiefe: Berge, Wiese, Weg und alles, was mir entgegenkommt. */
final class GrueziBild extends Bild<GrueziLauf> {
    private static final int[][] LAND = {{0x8ccbf0, 0x6fae52, 0x4c8a3c, 0xd8c08c}, {0xa8d8f4, 0x8fb858, 0x6c9440, 0xd6c49a}, {0xf6c890, 0x88a848, 0x5c8238, 0xdcb880}, {0xb0dcf8, 0x5f9c58, 0x3c7848, 0xc8b08c}};
    private static final int[] HEMD = {0xd83838, 0x3878c8, 0xe8a828, 0x8848a8, 0x38a070, 0xe86898, 0x505860}, HAUT = {0xf0c8a0, 0xd8a078, 0x9a6844}, HAAR = {0x3a2418, 0xd8b060, 0x909090, 0x181414, 0x8a4a20};
    GrueziBild(GrueziLauf s) { super(s); }
    @Override int grund() { return 0x6fae52; }
    private static final float H = 62;
    private static float k(float d) { return 1 / (1 + Math.max(-2, d) * .17f); }
    private float y(float d) { return H - 50 * k(d); }
    private float x(float spur, float d) { return s.breite / 2 + spur * 27 * k(d) + kurve(d); }
    private float kurve(float d) { float a = (float) Math.sin((s.strecke + d * 2) * .011f) - (float) Math.sin(s.strecke * .011f); return a * d * .55f * k(d) * 3; }

    @Override void male(Stift p) {
        int[] f = LAND[s.land()]; float b = s.breite;
        for (int i = 0; i < 8; i++) p.r(0, H + i * 5, b, 5.1f, Stift.misch(f[0], 0xffffff, .55f - i * .07f));
        p.kreis(b * .8f, 90, 4.5f, 0xfff0b0);
        // Berge in zwei Reihen
        for (int r = 0; r < 2; r++) for (int i = -1; i < 7; i++) {
            float w = b / (r == 0 ? 3.4f : 2.6f), px = i * w * .75f - (s.strecke * (r == 0 ? .05f : .11f)) % (w * .75f), h = (r == 0 ? 23 : 14) + ((i + (int) (s.strecke * (r == 0 ? .05f : .11f) / (w * .75f))) * 37 % 5) * 1.8f;
            int c = r == 0 ? 0x8a9ab4 : Stift.misch(f[2], 0x486078, .45f), n = 9;
            for (int q = 0; q < n; q++) { float t = q / (float) n; p.r(px + w * .5f * t, H + h * t, w * (1 - t), h / n + .2f, r == 0 && t > .6f ? 0xf4f8fc : Stift.misch(c, 0xffffff, t * .12f)); }
        }
        // Wiese und Weg in Streifen, von hinten nach vorn
        p.r(0, 0, b, H, f[1]);
        for (float d = 70; d > -2.4f; d -= Math.max(.5f, d * .09f)) {
            float d2 = d - Math.max(.5f, d * .09f), ya = y(d), yb = y(d2), g = ((int) Math.floor((s.strecke + d) / 5) & 1);
            p.r(0, yb, b, ya - yb + .3f, g == 0 ? f[1] : Stift.misch(f[1], f[2], .35f));
            float w = 46 * k(d2), m = x(0, d2); p.r(m - w - 1.4f * k(d2), yb, 2 * w + 2.8f * k(d2), ya - yb + .3f, Stift.misch(f[3], 0x503818, .35f)); p.r(m - w, yb, 2 * w, ya - yb + .3f, g == 0 ? f[3] : Stift.misch(f[3], 0, .05f));
        }
        // Zaun, Tannen und Wegweiser am Rand
        float ab = s.strecke % 6;
        for (int i = 11; i >= 0; i--) {
            float d = i * 6 - ab; if (d < -1.5f) continue; int nr = (int) (s.strecke / 6) + i; float q = k(d);
            for (int sd = -1; sd <= 1; sd += 2) { float px = x(0, d) + sd * 66 * q, py = y(d); if ((nr * 7 + sd) % 3 == 0) tanne(p, px + sd * 24 * q, py, q, f[2]); else { p.r(px - .8f * q, py, 1.6f * q, 11 * q, 0x7a5a38); p.r(px - 9 * q, py + 7 * q, 18 * q, 1.3f * q, 0x8a6a44); } }
            if (nr % 9 == 4) { float px = x(0, d) - 57 * q, py = y(d); p.r(px - q, py, 2 * q, 26 * q, 0x909498); p.r(px - 1 * q, py + 19 * q, 17 * q, 5 * q, 0xf6d020); p.r(px + 15 * q, py + 20 * q, 3 * q, 3 * q, 0xf6d020); p.r(px + 2 * q, py + 21 * q, 9 * q, 1.2f * q, 0x202020); }
        }
        // Dinge von hinten nach vorn
        for (float grenze = 80; grenze > -3; grenze -= 1) for (int i = 0; i < s.weg.size(); i++) { GrueziLauf.Ding o = s.weg.get(i); if (o.d <= grenze && o.d > grenze - 1) ding(p, o); }
        ich(p);
        // Knöpfe und Anzeigen
        knopf(p, s.knopfE, GrueziLauf.EINER[s.land()], false); knopf(p, s.knopfA, GrueziLauf.ALLE[s.land()], true);
        for (int i = 0; i < 3; i++) herz(p, 42 + i * 8, 91, 3, i < s.herzen ? 0xe83848 : 0x505860);
        p.text(GrueziLauf.LAND[s.land()], b / 2, 84, 3.4f, 60, 0xffffff, 1);
        if (s.rufT > 0) { p.deck = Math.min(1, s.rufT * 2); p.text(s.ruf, b / 2, 77 + (1.3f - s.rufT) * 3, 5.4f, b * .7f, s.unwillig > 0 ? 0xffb0a0 : 0xffe27a, 1); p.deck = 1; }
    }
    private void knopf(Stift p, float[] r, String t, boolean an) {
        GrueziLauf.Ding v = s.vorMir(); boolean jetzt = v != null && (v.art == GrueziLauf.GRUPPE) == an;
        p.taste(r[0], r[1], r[2], r[3], jetzt ? 0x2f9a50 : 0x35507a, false); p.text(t, r[0] + r[2] / 2, r[1] + r[3] - 1.6f, 4.2f, r[2] - 4, 0xffffff, 1);
        int n = an ? 3 : 1; for (int i = 0; i < n; i++) { float x = r[0] + r[2] / 2 + (i - (n - 1) / 2f) * 4; p.kreis(x, r[1] + 6.6f, 1, 0xffffff); p.r(x - 1.2f, r[1] + 2.4f, 2.4f, 3, 0xffffff); }
    }
    static void herz(Stift p, float x, float y, float g, int c) { p.kreis(x - g * .5f, y + g * .3f, g * .62f, c); p.kreis(x + g * .5f, y + g * .3f, g * .62f, c); for (int i = 0; i < 5; i++) p.r(x - g * (1 - i * .2f), y - g * (.02f + i * .22f), 2 * g * (1 - i * .2f), g * .26f, c); }
    private static void tanne(Stift p, float x, float y, float q, int c) { p.r(x - 1.5f * q, y, 3 * q, 6 * q, 0x6a4a2c); for (int i = 0; i < 6; i++) p.r(x - (12 - i * 2) * q, y + (5 + i * 5) * q, (24 - i * 4) * q, 5.2f * q, Stift.misch(c, 0, .12f + (i & 1) * .1f)); }

    private void ding(Stift p, GrueziLauf.Ding o) {
        float q = k(o.d), px = x(o.spur - 1, o.d), py = y(o.d), t = uhr * 7 + o.aussehen;
        p.deck = o.d > 45 ? Math.max(0, (62 - o.d) / 17) : 1;
        switch (o.art) {
            case GrueziLauf.MENSCH -> mensch(p, px, py, q, o.aussehen, t, o);
            case GrueziLauf.GRUPPE -> { mensch(p, px - 8 * q, py + 1.2f * q, q * .96f, o.aussehen + 3, t + 1, o); mensch(p, px + 8 * q, py + 1.2f * q, q * .92f, o.aussehen + 11, t + 2, o); mensch(p, px, py, q, o.aussehen, t, o); }
            case GrueziLauf.KUH -> {
                int br = o.aussehen % 3 == 0 ? 0x8a5a38 : 0xf2efe6, fl = o.aussehen % 3 == 0 ? 0x7a4c2e : 0x2a2624;
                p.deck *= .3f; p.r(px - 13 * q, py - .8f * q, 26 * q, 2 * q, 0); p.deck = 1;
                for (int i = 0; i < 4; i++) p.r(px + (-9 + i * 5.4f) * q, py, 2.4f * q, 7 * q, Stift.misch(br, 0, .25f));
                p.kiste(px - 11 * q, py + 6 * q, 21 * q, 11 * q, q, br); p.r(px - 7 * q, py + 10 * q, 6 * q, 5 * q, fl); p.r(px + 3 * q, py + 8 * q, 5 * q, 5 * q, fl);
                float ky = py + (13 + (float) Math.sin(uhr * 2 + o.aussehen)) * q; p.kiste(px + 7 * q, ky, 8 * q, 8 * q, q, br); p.r(px + 8 * q, ky, 6 * q, 3 * q, 0xf0b0a0); p.r(px + 8.4f * q, ky + 4.6f * q, 1.3f * q, 1.6f * q, 0x181414); p.r(px + 12.2f * q, ky + 4.6f * q, 1.3f * q, 1.6f * q, 0x181414); p.r(px + 6.4f * q, ky + 8 * q, 1.4f * q, 3 * q, 0xe8e0c8); p.r(px + 14 * q, ky + 8 * q, 1.4f * q, 3 * q, 0xe8e0c8); p.kiste(px + 9.4f * q, ky - 3.4f * q, 3.2f * q, 3.2f * q, .5f * q, 0xe8b830);
            }
            case GrueziLauf.STEIN -> { p.kiste(px - 8 * q, py, 16 * q, 7 * q, 2 * q, 0x7c7a74); p.kiste(px - 5 * q, py + 3 * q, 10 * q, 7 * q, 2 * q, 0x94928a); p.r(px - 3 * q, py + 8 * q, 4 * q, 1.2f * q, 0xb0aea6); }
            case GrueziLauf.SCHOGGI -> { float h = (3 + 1.2f * (float) Math.sin(uhr * 5 + o.d)) * q; p.kiste(px - 4 * q, py + h, 8 * q, 6 * q, .6f * q, 0x4a2814); for (int i = 0; i < 2; i++) for (int j = 0; j < 3; j++) p.r(px + (-3.2f + j * 2.3f) * q, py + h + (.8f + i * 2.5f) * q, 1.8f * q, 1.9f * q, 0x7a4828); }
            default -> herz(p, px, py + (8 + (float) Math.sin(uhr * 4)) * q, 5 * q, 0xe83848);
        }
        p.deck = 1;
    }
    private void mensch(Stift p, float x, float y, float q, int nr, float t, GrueziLauf.Ding o) {
        int he = HEMD[nr % 7], ha = HAUT[nr / 7 % 3], hr = HAAR[nr / 3 % 5]; float g = (float) Math.sin(t) * 1.6f; boolean froh = o.froh > 0;
        p.deck *= .3f; p.r(x - 5 * q, y - .6f * q, 10 * q, 1.6f * q, 0); p.deck = 1;
        p.r(x - 3.4f * q, y + Math.max(0, g) * q, 2.8f * q, 8 * q, 0x3a4658); p.r(x + .6f * q, y + Math.max(0, -g) * q, 2.8f * q, 8 * q, 0x3a4658); p.r(x - 3.8f * q, y + Math.max(0, g) * q, 3.4f * q, 2 * q, 0x7a4a28); p.r(x + .4f * q, y + Math.max(0, -g) * q, 3.4f * q, 2 * q, 0x7a4a28);
        p.kiste(x - 4.6f * q, y + 7.6f * q, 9.2f * q, 9.4f * q, q, he); p.r(x - 4.4f * q, y + 8 * q, 1.4f * q, 8.4f * q, Stift.misch(he, 0, .3f)); p.r(x + 3 * q, y + 8 * q, 1.4f * q, 8.4f * q, Stift.misch(he, 0, .3f));
        p.r(x - 6.6f * q, y + 8.4f * q, 2.2f * q, 7.6f * q, Stift.misch(he, 0, .12f)); if (froh) { p.r(x + 4.6f * q, y + 14 * q, 2.2f * q, 7.4f * q, Stift.misch(he, 0, .12f)); p.r(x + (4.6f + .8f * (float) Math.sin(uhr * 14)) * q, y + 21 * q, 2.4f * q, 2.4f * q, ha); } else p.r(x + 4.4f * q, y + 8.4f * q, 2.2f * q, 7.6f * q, Stift.misch(he, 0, .12f));
        p.kiste(x - 3.4f * q, y + 17.4f * q, 6.8f * q, 6.6f * q, q, ha); p.r(x - 2 * q, y + 20.4f * q, 1.1f * q, 1.3f * q, 0x181818); p.r(x + .9f * q, y + 20.4f * q, 1.1f * q, 1.3f * q, 0x181818); p.r(x - 1.5f * q, y + (froh ? 18.4f : 18.8f) * q, 3 * q, (froh ? 1.2f : .6f) * q, 0x8a3028);
        if (nr % 4 == 0) { p.r(x - 5 * q, y + 23 * q, 10 * q, 1.2f * q, 0x7a5a30); p.kiste(x - 3 * q, y + 24 * q, 6 * q, 2.6f * q, .5f * q, 0x7a5a30); } else p.kiste(x - 3.7f * q, y + 22.6f * q, 7.4f * q, 2.6f * q, .6f * q, hr);
        p.r(x + 7.6f * q, y, .8f * q, 15 * q, 0x98a0a8);
        if (!o.fertig && o.d < GrueziLauf.WEIT) p.text("!", x, y + 34 * q, 8 * q, 10, 0xffe27a, 1);
    }
    /** Ich von hinten, mit Rucksack und Stöcken. */
    private void ich(Stift p) {
        float h = s.sprung >= 0 ? 17 * (float) Math.sin(Math.PI * s.sprung) : 0, x = s.breite / 2 + s.x * 27, y = 12 + h, g = s.sprung >= 0 || s.zustand != Spiel.LAUF ? .8f : (float) Math.sin(s.strecke * 1.5f) * 2.2f, w = s.stolpert > 0 ? (float) Math.sin(uhr * 40) * 1.2f : 0;
        p.deck = .3f; float f = 1 - h * .025f; p.r(x - 7 * f, 11, 14 * f, 2, 0); p.deck = 1; x += w;
        p.r(x - 4.4f, y + Math.max(0, g), 3.6f, 10, 0x4a5a44); p.r(x + .8f, y + Math.max(0, -g), 3.6f, 10, 0x4a5a44); p.r(x - 4.8f, y + Math.max(0, g), 4.4f, 2.6f, 0x5a3418); p.r(x + .4f, y + Math.max(0, -g), 4.4f, 2.6f, 0x5a3418); p.r(x - 4.4f, y + 2.6f + Math.max(0, g), 3.6f, 2, 0xd83030); p.r(x + .8f, y + 2.6f + Math.max(0, -g), 3.6f, 2, 0xd83030);
        p.kiste(x - 6, y + 9.6f, 12, 12, 1.2f, 0xe8e4da); p.r(x - 8.6f, y + 11 + g * .5f, 2.8f, 9, 0xd8d4ca); p.r(x + 5.8f, y + 11 - g * .5f, 2.8f, 9, 0xd8d4ca);
        p.kiste(x - 5, y + 10, 10, 11.6f, 1.4f, 0xc83a30); p.kiste(x - 3.6f, y + 10.6f, 7.2f, 5, .8f, 0xa82c24); p.r(x - 1.5f, y + 17, 3, 3, 0xffffff); p.r(x - .5f, y + 17.4f, 1, 2.2f, 0xc83a30); p.r(x - 1.1f, y + 18, 2.2f, 1, 0xc83a30); p.kiste(x - 5.4f, y + 21, 10.8f, 2.4f, .8f, 0x4878a8);
        p.kiste(x - 4, y + 22.4f, 8, 7.4f, 1.2f, 0xf0c8a0); p.kiste(x - 4.3f, y + 25, 8.6f, 5.4f, 1.2f, 0xd83030); p.r(x - 5.6f, y + 25, 11.2f, 1.2f, 0xb02424);
        p.r(x - 10, y - 1 + g, .9f, 17, 0x98a0a8); p.r(x + 9.1f, y - 1 - g, .9f, 17, 0x98a0a8);
        if (s.gruss > 0) { float b = Math.min(s.breite * .46f, 10 + s.blase.length() * 3.1f), bx = Math.max(2, Math.min(s.breite - b - 2, x + 6)); p.kiste(bx, y + 31, b, 8.4f, 1.4f, 0xffffff); p.r(bx + 3, y + 29.4f, 2.4f, 2, 0xffffff); p.text(s.blase, bx + b / 2, y + 38, 4.6f, b - 4, 0x182030, 1); }
    }
}
