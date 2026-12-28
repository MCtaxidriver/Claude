package ch.blockcity.render;

import ch.blockcity.city.CityMap;
import ch.blockcity.innen.Tuer;
import ch.blockcity.world.Winter;
import static ch.blockcity.city.CityMap.*;

/** Was ein Haus wohnlich macht: Fensterrahmen, Simse, Vorhänge, Blumenkisten, Sockel, Efeu, Töpfe und Lichterketten. Alles nur Zierde, nichts davon ist fest. */
final class Fassade {
    private final CityRenderer r; private final CityMap city; private boolean winter;
    Fassade(CityRenderer r, CityMap city) { this.r = r; this.city = city; }
    private static final int[] BLUMEN = {0xe04a4a, 0xf08ab0, 0xf4c542, 0xffffff, 0xc06ad0, 0xf07a30}, STOFF = {0xf2e8d4, 0xe8c9b0, 0xc9d8e2, 0xd8b0b0, 0xe6dc9c};
    private static float hash(int a, int b, int s) { return ch.blockcity.city.Mobiliar.hash(a, b, s); }
    private static int wahl(int[] f, float h) { return f[(int) (h * f.length) % f.length]; }
    private void rgb(int f, float k) { r.col((f >> 16 & 255) / 255f * k, (f >> 8 & 255) / 255f * k, (f & 255) / 255f * k); }
    /** Zeigt diese Wand nach plus? Seite 0 ist plus Z, 1 minus Z, 2 plus X, 3 minus X. */
    private static float vor(int dir) { return (dir & 1) == 0 ? 1 : -1; }

    /** Leiste an der Wand mit Vorderseite, Ober und Unterseite. */
    private void leiste(int dir, float wand, float a0, float a1, float y0, float y1, float tief) {
        float v = vor(dir), f = wand + v * tief; r.vface(dir, f, a0, a1, y0, y1);
        if (dir < 2) { float z0 = Math.min(wand, f), z1 = Math.max(wand, f); r.p.rect(a0, y1, z1, a1, y1, z1, a1, y1, z0, a0, y1, z0, 0, 1, 0); r.p.rect(a0, y0, z0, a1, y0, z0, a1, y0, z1, a0, y0, z1, 0, -1, 0); r.vface(2, a1, z0, z1, y0, y1); r.vface(3, a0, z0, z1, y0, y1); }
        else { float x0 = Math.min(wand, f), x1 = Math.max(wand, f); r.p.rect(x0, y1, a1, x1, y1, a1, x1, y1, a0, x0, y1, a0, 0, 1, 0); r.p.rect(x0, y0, a0, x1, y0, a0, x1, y0, a1, x0, y0, a1, 0, -1, 0); r.vface(0, a1, x0, x1, y0, y1); r.vface(1, a0, x0, x1, y0, y1); }
    }

    /** Kleines Teil, von dem man nur die Vorderseite und die Oberseite sieht. */
    private void bluete(int dir, float wand, float a0, float a1, float y0, float y1, float tief) { float f = wand + vor(dir) * tief, u = Math.min(wand, f), o = Math.max(wand, f); r.vface(dir, f, a0, a1, y0, y1); if (dir < 2) r.p.rect(a0, y1, o, a1, y1, o, a1, y1, u, a0, y1, u, 0, 1, 0); else r.p.rect(u, y1, a1, o, y1, a1, o, y1, a0, u, y1, a0, 0, 1, 0); }

    /** Um eine Fensterscheibe herum. einzel: Das Haus hat schon Läden. */
    void fenster(CityMap.Building b, int dir, float fixed, float a0, float a1, float y0, float y1, boolean einzel, boolean glas) {
        float v = vor(dir), wand = fixed - v * .07f, br = a1 - a0; int n = (int) (a0 * 3) + dir * 31, e = (int) (y0 * 3);
        if (city.tile(cellOf(dir < 2 ? (a0 + a1) / 2 : wand + v * 2), cellOf(dir < 2 ? wand + v * 2 : (a0 + a1) / 2)) == BUILDING) return; // hier steht das Nachbarhaus davor
        if (!einzel && !glas) { rgb(0xf0ebdf, 1); r.vface(dir, wand + v * .045f, a0 - .16f, a1 + .16f, y0 - .1f, y1 + .16f); }
        if (br > 2.6f) { rgb(glas ? 0x5a6470 : 0xf0ebdf, 1); int k = Math.max(1, Math.round(br / 1.7f)); for (int i = 1; i < k; i++) { float m = a0 + br * i / k; r.vface(dir, fixed + v * .02f, m - .05f, m + .05f, y0, y1); } } // Sprossen
        if (glas || y0 > (ch.blockcity.ui.Settings.quality > 1 ? 14 : 9) || b.kind == D_DOWNTOWN && b.height > 24) return; // weiter oben sieht das von der Strasse niemand
        if (br < 2 && y1 - y0 < 2 && y0 < 9) { // Vorhänge links und rechts
            if (hash(n, e + b.x0, 61) < .7f) { rgb(wahl(STOFF, hash(b.x0, e / 9 + n / 60, 62)), 1); r.vface(dir, fixed + v * .02f, a0, a0 + br * .2f, y0, y1); r.vface(dir, fixed + v * .02f, a1 - br * .2f, a1, y0, y1); }
            rgb(0xf0ebdf, 1); r.vface(dir, fixed + v * .025f, (a0 + a1) / 2 - .035f, (a0 + a1) / 2 + .035f, y0, y1);
        }
        if (y0 < .8f || br > 5) return;
        rgb(0xe4ddce, 1); bluete(dir, wand, a0 - .12f, a1 + .12f, y0 - .16f, y0 - .04f, .2f);
        if (y0 < 9 && br < 3.4f && hash(n, e, 63) < (b.kind == D_SUBURB || b.kind == D_FOREST ? .75f : .45f)) { // Blumenkiste
            rgb(0x8a5636, 1); bluete(dir, wand, a0 + .05f, a1 - .05f, y0 - .04f, y0 + .2f, .36f); rgb(winter ? 0x2f5c3a : 0x4f9a3c, 1); bluete(dir, wand + v * .03f, a0 + .1f, a1 - .1f, y0 + .2f, y0 + .36f, .3f);
            int q = Math.max(2, Math.round(br / .75f)), f = wahl(BLUMEN, hash(b.x0, b.z0, 64)), g = wahl(BLUMEN, hash(n, e, 65)); for (int i = 0; i < q; i++) { rgb(winter ? i % 2 == 0 ? 0xc03030 : 0xe8c050 : i % 2 == 0 ? f : g, 1); float m = a0 + br * (i + .5f) / q, s = winter ? .07f : .12f; bluete(dir, wand + v * .1f, m - s, m + s, y0 + .3f, y0 + .3f + s * 2, .3f); }
        }
    }

    /** Alles am Haus, was nicht zu einem Fenster gehört. */
    void haus(CityMap.Building b, Tuer t, float[][] stufen, int stil) {
        winter = Winter.an(); if (b.kind == D_INDUSTRIAL || b.name != null && (b.name.equals("Silo") || b.name.equals("Fernsehturm"))) return;
        boolean klein = b.kind == D_SUBURB || b.kind == D_FOREST, stadt = !klein && b.height <= 26; int td = t == null ? -1 : t.nz < 0 ? 0 : t.nz > 0 ? 1 : t.nx < 0 ? 2 : 3;
        for (int k = 0; k < stufen.length; k++) for (int dir = 0; dir < 4; dir++) {
            float in = stufen[k][0], a0 = (dir < 2 ? b.x0 : b.z0) * CELL + in, a1 = (dir < 2 ? b.x1 : b.z1) * CELL - in, wand = dir == 0 ? b.z1 * CELL - in : dir == 1 ? b.z0 * CELL + in : dir == 2 ? b.x1 * CELL - in : b.x0 * CELL + in, v = vor(dir);
            if (zu(b, dir)) continue;
            if (k == 0) { // Sockel, vor der Tür unterbrochen
                rgb(stadt ? 0x8d877c : klein ? 0x9a8f80 : 0x5c6066, 1); if (dir == td) { float m = dir < 2 ? t.x : t.z, h = t.breite / 2 + .2f; if (m - h > a0) r.vface(dir, wand + v * .018f, a0, m - h, 0, .55f); if (m + h < a1) r.vface(dir, wand + v * .018f, m + h, a1, 0, .55f); } else r.vface(dir, wand + v * .018f, a0, a1, 0, .55f);
            }
            if (!klein) { rgb(stadt ? 0xe9e2d2 : 0xb8bcc2, 1); leiste(dir, wand, a0 - .2f, a1 + .2f, stufen[k][2] - .32f, stufen[k][2] + .06f, .26f); }
            if (stadt && k == 0 && b.height > 8 && stil != 1 && stil != 4) { rgb(0xe9e2d2, .96f); leiste(dir, wand, a0, a1, 3.38f, 3.54f, .13f); }
            if (stadt && k == 0 && hash(b.x0, b.z0, 66) < .55f) { rgb(0xe9e2d2, .93f); for (float y = .6f; y < Math.min(13, stufen[0][2] - .9f); y += 1.1f) { r.vface(dir, wand + v * .025f, a0, a0 + .75f, y, y + .7f); r.vface(dir, wand + v * .025f, a1 - .75f, a1, y, y + .7f); } } // Ecksteine
            if (k == 0 && dir != td && hash(b.x0 + dir, b.z0, 67) < (klein ? .3f : stadt ? .2f : 0)) { // Efeu klettert an einer Ecke hoch
                float hoch = Math.min(b.height - 1, 2.4f + b.height * .5f); for (int i = 0; i < 3; i++) for (float y = 0; y < hoch * (1 - i * .24f); y += .62f) { float q = hash(b.x0 * 5 + i, (int) (y * 7) + dir, 68); if (q < .16f + .5f * y / hoch * (i + 1) * .5f) continue; int[] g = winter ? new int[]{0x55683f, 0x47583a, 0x6a6444} : new int[]{0x4a9440, 0x3f7f35, 0x63a84c}; rgb(wahl(g, q * 7 % 1), 1); float m = a0 + .08f + i * .42f + (q - .5f) * .16f; leiste(dir, wand, m, m + .44f, y, y + .62f, .08f + .12f * q); }
            }
            if (k == 0 && klein && dir != td) beet(b, dir, wand, a0 + 1, a1 - 1);
        }
        if (t != null && (klein || b.kind == D_RESIDENTIAL || b.kind == D_BEACH)) eingang(b, t, klein);
    }

    /** Steht auf dieser Seite Wand an Wand das Nachbarhaus? */
    private boolean zu(CityMap.Building b, int dir) { int n = dir < 2 ? b.x1 - b.x0 : b.z1 - b.z0, voll = 0; for (int i = 0; i < n; i++) if (city.tile(dir < 2 ? b.x0 + i : dir == 2 ? b.x1 : b.x0 - 1, dir < 2 ? dir == 0 ? b.z1 : b.z0 - 1 : b.z0 + i) == BUILDING) voll++; return voll == n; }

    /** Blumenbeet vor der Hauswand, wo Garten ist. */
    private void beet(CityMap.Building b, int dir, float wand, float a0, float a1) {
        if (hash(b.x0 + dir * 7, b.z0, 69) > .6f) return; float v = vor(dir); int nx = cellOf(dir < 2 ? (a0 + a1) / 2 : wand + v * 2), nz = cellOf(dir < 2 ? wand + v * 2 : (a0 + a1) / 2); byte t = city.tile(nx, nz); if (t != LOT && t != GRASS && t != PARK) return;
        rgb(0x6b4a32, 1); leiste(dir, wand, a0, a1, 0, .16f, .95f); int n = 0; for (float a = a0 + .4f; a < a1 - .3f; a += .75f, n++) { float h = .3f + .3f * hash(n, b.x0, 71), q = .25f + .3f * hash(n, b.z0, 72); rgb(winter ? 0x3a5a3a : 0x4a9440, 1); leiste(dir, wand + v * q, a - .2f, a + .2f, .16f, .16f + h, .36f); if (!winter) { rgb(wahl(BLUMEN, hash(n, b.x0 + b.z0, 73)), 1); bluete(dir, wand + v * (q + .04f), a - .14f, a + .14f, .16f + h, .34f + h, .28f); } }
    }

    /** Fussmatte, zwei Töpfe und bei kleinen Häusern ein Vordach. */
    private void eingang(CityMap.Building b, Tuer t, boolean klein) {
        int dir = t.nz < 0 ? 0 : t.nz > 0 ? 1 : t.nx < 0 ? 2 : 3; float v = vor(dir), wand = (dir < 2 ? t.z - t.nz * t.vor : t.x - t.nx * t.vor), m = dir < 2 ? t.x : t.z, h = t.breite / 2;
        rgb(hash(b.x0, b.z0, 74) < .5f ? 0x8a3a34 : 0x4a6a4a, 1); leiste(dir, wand + v * .5f, m - .55f, m + .55f, .15f, .19f, .6f);
        for (int s = -1; s <= 1; s += 2) { float a = m + s * (h + .75f); rgb(0xb06a44, 1); leiste(dir, wand + v * .15f, a - .26f, a + .26f, 0, .5f, .52f); rgb(winter ? 0x2f5c3a : 0x3f8a3a, 1); leiste(dir, wand + v * .08f, a - .32f, a + .32f, .5f, 1.15f, .64f); rgb(winter ? 0xe8c050 : wahl(BLUMEN, hash(b.x0, b.z0, 75)), 1); leiste(dir, wand + v * .25f, a - .1f, a + .1f, 1.15f, 1.32f, .25f); }
        if (klein && t.ort == null) { rgb(0x7a4a34, 1); leiste(dir, wand, m - h - .7f, m + h + .7f, t.hoehe + .3f, t.hoehe + .46f, 1.3f); for (int s = -1; s <= 1; s += 2) leiste(dir, wand + v * 1.1f, m + s * (h + .55f) - .07f, m + s * (h + .55f) + .07f, 0, t.hoehe + .3f, .14f); }
    }

    /** Leuchtendes: Lampe neben der Haustür und Lichterketten unter den Markisen. */
    void licht(CityMap.Building b, Tuer t) {
        if (t == null || b.kind == D_INDUSTRIAL) return; int dir = t.nz < 0 ? 0 : t.nz > 0 ? 1 : t.nx < 0 ? 2 : 3; float v = vor(dir), wand = (dir < 2 ? t.z - t.nz * t.vor : t.x - t.nx * t.vor), m = dir < 2 ? t.x : t.z;
        r.col(1, .86f, .55f); for (int s = -1; s <= 1; s += 2) leiste(dir, wand + v * .06f, m + s * (t.breite / 2 + .45f) - .1f, m + s * (t.breite / 2 + .45f) + .1f, 1.75f, 2.1f, .2f);
        if (b.kind != D_SUBURB && b.kind != D_FOREST || !Winter.an() || hash(b.x0, b.z0, 76) > .6f) return;
        for (int d = 0; d < 4; d++) { float a0 = (d < 2 ? b.x0 : b.z0) * CELL, a1 = (d < 2 ? b.x1 : b.z1) * CELL, w = d == 0 ? b.z1 * CELL : d == 1 ? b.z0 * CELL : d == 2 ? b.x1 * CELL : b.x0 * CELL; int n = 0; for (float a = a0 + .3f; a < a1; a += 1.05f, n++) { if (n % 3 == 0) r.col(1, .8f, .4f); else if (n % 3 == 1) r.col(1, .45f, .35f); else r.col(.6f, .9f, 1); r.vface(d, w + vor(d) * .5f, a - .08f, a + .08f, b.height - .25f - .16f * (n % 2), b.height - .09f - .16f * (n % 2)); } } // Lichterkette an der Dachkante
    }
    /** Birnen unter einer Markise. */
    void kette(int dir, float wand, float a0, float a1) { float v = vor(dir), f = wand + v * 1.84f; r.col(1, .85f, .5f); for (float a = a0 + .4f; a < a1; a += 1.1f) r.vface(dir, f, a - .08f, a + .08f, 2.34f, 2.5f); }
}
