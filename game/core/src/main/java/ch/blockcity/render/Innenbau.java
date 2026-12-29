package ch.blockcity.render;

import ch.blockcity.weltraum.Bau;
import com.badlogic.gdx.math.MathUtils;

/** Die festen Teile der Innenräume. Gleicher Raum wie im Cockpit: x nach links, y nach oben, z nach vorn. */
final class Innenbau {
    private Innenbau() { }
    static final int CREME = 0xc4ccb0, CREME2 = 0xa8b294, GUMMI = 0x15171a, LICHT = 0x40e8ff;

    /** Boden, Spritzwand, Seiten und Rückwand bis ganz hinunter. Damit sieht man nirgends mehr auf die Strasse. */
    static void wanne(Bau d, Cockpit.Sitz s, int teppich, int wand, float zv, float zh, boolean tunnel) {
        float br = s.b, bo = s.boden, gu = s.gurt, len = zv - zh, mz = (zv + zh) / 2, hoch = gu - .06f - bo;
        d.q(teppich, 0, bo - .02f, mz, br * 2 + .12f, .04f, len + .06f);
        d.q(wand, 0, bo + hoch / 2, zv, br * 2 + .12f, hoch, .05f).q(wand, 0, bo + hoch / 2, zh, br * 2 + .12f, hoch, .05f);
        d.q(teppich, 0, bo + .1f, zv - .13f, br * 2, .24f, .05f); // Schräge unter den Pedalen
        for (int k = -1; k <= 1; k += 2) {
            d.q(wand, k * (br + .045f), bo + hoch / 2, mz, .05f, hoch, len + .06f);
            d.q(s.zier, k * (br - .01f), bo + .035f, mz, .05f, .03f, len * .96f); // Einstiegsleiste
            d.q(Bau.heller(wand, 1.3f), k * (br + .012f), bo + .24f, s.z + .34f, .03f, .2f, .5f).q(GUMMI, k * (br + .0f), bo + .24f, s.z + .4f, .03f, .14f, .14f); // Türtasche, Lautsprecher
        }
        if (tunnel) d.q(wand, 0, bo + .13f, mz, .26f, .26f, len);
    }
    /** Matte mit Rand im Fussraum. */
    static void matte(Bau d, Cockpit.Sitz s, float x, float z, int f) { d.q(Bau.heller(f, 1.5f), x, s.boden + .004f, z, .42f, .012f, .56f).q(f, x, s.boden + .01f, z, .37f, .012f, .51f); for (int i = 0; i < 5; i++) d.q(Bau.heller(f, 1.5f), x, s.boden + .018f, z - .16f + i * .08f, .28f, .006f, .018f); }
    /** Der Platz unter mir: Kissen, Wangen und Lehne. */
    static void meinSitz(Bau d, Cockpit.Sitz s, int f, float hoehe) {
        float x = s.x, z = s.z, y = s.y - .73f - hoehe, u = y - .07f - s.boden; int h = Bau.heller(f, 1.18f);
        d.q(f, x, y, z + .1f, .46f, .14f, .52f).q(h, x, y + .075f, z + .12f, .28f, .02f, .44f).q(f, x + .2f, y + .05f, z + .1f, .08f, .12f, .48f).q(f, x - .2f, y + .05f, z + .1f, .08f, .12f, .48f);
        d.q(f, x, y + .24f, z - .25f, .46f, .46f, .12f).q(f, x + .2f, y + .24f, z - .19f, .08f, .38f, .12f).q(f, x - .2f, y + .24f, z - .19f, .08f, .38f, .12f);
        if (u > .02f) d.q(0x24262b, x, s.boden + u / 2, z + .08f, .36f, u, .4f);
    }
    /** Sitz für Mitfahrer bis auf den Boden. */
    static void sockel(Bau d, Cockpit.Sitz s, float x, float gu, float z) { float o = gu - .56f, u = o - s.boden; if (u > .02f) d.q(0x24262b, x, s.boden + u / 2, z + .24f, .36f, u, .4f); }

    // ---------------------------------------------------------------- Töff, Roller, Blitzrad
    static void toeff(Bau d, Cockpit.Sitz s) {
        float y = s.y, z = s.z; int l = s.lack, l2 = Bau.heller(l, 1.18f), l3 = Bau.heller(l, .7f), ld = 0x2a1c14, mo = 0x4c4f56, ch = 0xb8bec6; float bo = s.boden;
        if (s.roller) {
            d.q(l, 0, bo - .03f, z + .28f, .4f, .08f, .62f).q(GUMMI, 0, bo + .015f, z + .28f, .32f, .02f, .54f); for (int i = 0; i < 6; i++) d.q(0x3a3c42, 0, bo + .028f, z + .06f + i * .085f, .28f, .01f, .02f);
            d.q(l, 0, bo + .2f, z + .6f, .46f, .44f, .07f).q(l2, 0, bo + .52f, z + .62f, .42f, .26f, .07f).q(l, 0, bo + .67f, z + .64f, .3f, .08f, .08f).q(0xf0ece0, 0, bo + .42f, z + .558f, .36f, .3f, .02f).q(l3, 0, bo + .44f, z + .54f, .26f, .16f, .03f).q(ch, 0, bo + .55f, z + .53f, .05f, .03f, .02f);
            for (int k = -1; k <= 1; k += 2) d.q(ch, k * .235f, bo + .36f, z + .6f, .02f, .7f, .09f).q(l, k * .17f, y - 1.0f, z - .5f, .14f, .3f, .56f).q(ch, k * .245f, y - 1.0f, z - .5f, .012f, .04f, .4f);
            d.q(l, 0, y - 1f, z - .34f, .3f, .36f, .72f).q(ld, 0, y - .79f, z - .1f, .3f, .1f, .5f).q(ld, 0, y - .75f, z - .5f, .28f, .1f, .36f).q(ch, 0, y - .68f, z - .78f, .26f, .03f, .03f); return;
        }
        boolean sp = s.renn;
        // Tank: in Stufen gerundet, Deckel, Kniekissen
        d.q(l, 0, y - .8f, z + .3f, .27f, .2f, .48f).q(l2, 0, y - .7f, z + .3f, .23f, .07f, .42f).q(l2, 0, y - .655f, z + .33f, .16f, .04f, .32f).q(ch, 0, y - .63f, z + .3f, .09f, .02f, .09f).q(GUMMI, 0, y - .617f, z + .3f, .05f, .012f, .05f).q(s.zier, 0, y - .634f, z + .43f, .06f, .006f, .12f);
        for (int k = -1; k <= 1; k += 2) d.q(GUMMI, k * .14f, y - .8f, z + .18f, .02f, .13f, .2f).q(s.zier, k * .137f, y - .76f, z + .42f, .01f, .03f, .2f);
        // Sitzbank, Heck, Rücklicht
        d.q(ld, 0, y - .84f, z - .02f, .25f, .11f, .3f).q(ld, 0, y - .83f, z - .28f, .29f, .1f, .34f).q(ld, 0, y - (sp ? .74f : .79f), z - .56f, .24f, .1f, .28f).q(l, 0, y - .92f, z - .42f, .24f, .1f, .66f).q(l, 0, y - (sp ? .84f : .9f), z - .8f, .18f, .12f, .22f).q(0xd02018, 0, y - .88f, z - .92f, .14f, .05f, .02f).q(GUMMI, 0, y - 1.02f, z - .86f, .17f, .04f, .3f);
        // Rahmen, Motor mit Rippen, Auspuff, Rasten, Schwinge und Hinterrad
        d.q(mo, 0, y - 1.18f, z + .16f, .32f, .3f, .46f); for (int i = 0; i < 4; i++) d.q(ch, 0, y - 1f + i * .03f, z + .24f, .3f, .012f, .28f);
        for (int k = -1; k <= 1; k += 2) {
            d.balken(0x20242a, k * .11f, y - .86f, z + .5f, k * .13f, y - 1.08f, z - .2f, .035f, .045f).q(ch, k * .17f, y - 1.16f, z + .12f, .03f, .16f, .16f).q(0x2a2c31, k * .19f, y - 1.16f, z + .12f, .02f, .09f, .09f);
            d.q(ch, k * .27f, bo, z + .02f, .16f, .03f, .06f).q(GUMMI, k * .28f, bo + .018f, z + .02f, .12f, .012f, .05f).balken(ch, k * .16f, bo, z + .02f, k * .16f, bo + .02f, z + .22f, .02f, .025f);
            d.balken(ch, k * .17f, bo - .02f, z + .3f, k * .2f, bo + .02f, z - .3f, .05f, .05f).balken(ch, k * .2f, bo + .02f, z - .28f, k * .22f, bo + .12f, z - .78f, .1f, .1f);
        }
        rad(d, 0, bo + .03f, z - .72f, .33f, .15f, ch);
        if (sp) { for (int k = -1; k <= 1; k += 2) d.q(l, k * .18f, y - 1.02f, z + .34f, .035f, .34f, .5f).q(l3, k * .185f, y - 1.2f, z + .24f, .03f, .2f, .5f).q(0xf0f0ee, k * .2f, y - 1f, z + .34f, .006f, .06f, .44f); }
    }
    /** Rad auf der Achse quer zur Fahrt. */
    static void rad(Bau d, float x, float y, float z, float r, float breit, int felge) {
        int n = 18; for (int i = 0; i < n; i++) { float a = MathUtils.PI2 * i / n, b = MathUtils.PI2 * (i + 1) / n, q = r - .04f; d.balken(GUMMI, x, y + MathUtils.sin(a) * q, z + MathUtils.cos(a) * q, x, y + MathUtils.sin(b) * q, z + MathUtils.cos(b) * q, breit, .08f); }
        for (int i = 0; i < 5; i++) { float a = MathUtils.PI2 * i / 5; d.balken(felge, x, y, z, x, y + MathUtils.sin(a) * (r - .07f), z + MathUtils.cos(a) * (r - .07f), .05f, .04f); } d.q(felge, x, y, z, breit, .07f, .07f);
    }

    // ---------------------------------------------------------------- Superauto: Glas, Licht und fast keine Knöpfe
    static void superwagen(Bau d, Cockpit.Sitz s) {
        float x = s.x, y = s.y, z = s.z, br = s.b, gu = s.gurt, da = s.dach, zf = z + s.fuss, zk = z + s.kopf, zh = z - s.tief, dz = z + .66f; int w = 0xe4e7ec, g = 0x9aa2ae, k0 = 0x14161c, gl = 0x05070b;
        wanne(d, s, 0x20232b, 0x2a2e38, zf + .1f, zh, false); matte(d, s, x, z + .55f, 0x2c313c); matte(d, s, -x, z + .55f, 0x2c313c);
        // Brett: ein schmaler Flügel, darunter Luft. Darauf steht ein einziges Glas von Tür zu Tür
        d.q(k0, 0, gu - .035f, (dz + zf + .14f) / 2, br * 2 + .06f, .07f, zf + .14f - dz).q(w, 0, gu - .095f, dz + .05f, br * 2, .055f, .16f).q(g, 0, gu - .15f, dz + .1f, br * 1.96f, .06f, .12f).q(k0, 0, gu - .28f, dz + .22f, br * 2, .22f, .08f);
        for (int i = 0; i < 8; i++) { float a = -br * .9f + i * br * 1.8f / 8, c = a + br * 1.8f / 8, za = dz + .05f + .06f * (1 - (a / br) * (a / br)), zc = dz + .05f + .06f * (1 - (c / br) * (c / br)); d.balken(gl, a, gu + .055f, za, c, gu + .055f, zc, .02f, .15f).balken(g, a, gu + .133f, za, c, gu + .133f, zc, .022f, .006f); }
        // Schwebende Brücke mit Kristallwähler und Ladeschale
        d.q(w, 0, gu - .3f, z + .16f, .26f, .05f, .96f).q(gl, 0, gu - .272f, z + .2f, .2f, .012f, .8f).q(g, 0, gu - .37f, z - .2f, .24f, .1f, .22f).q(k0, 0, s.boden + .1f, z + .1f, .2f, .16f, 1.2f).balken(w, 0, gu - .31f, z + .62f, 0, gu - .14f, dz + .06f, .24f, .05f);
        d.q(0xbfeef8, 0, gu - .235f, z + .34f, .045f, .07f, .045f).q(0xffffff, 0, gu - .197f, z + .34f, .03f, .012f, .03f).q(0x24282f, 0, gu - .264f, z + .06f, .13f, .008f, .2f);
        // Türen: geschwungene Schale, Bügel, Spiegelbildschirm auf der Brüstung
        for (int k = -1; k <= 1; k += 2) {
            float t = k * (br + .01f), mz = (zf + zh) / 2, lz = zf - zh; d.q(w, t, gu - .13f, mz, .05f, .2f, lz).q(k0, t, gu - .34f, mz, .05f, .26f, lz).q(w, k * (br - .06f), gu - .31f, z + .12f, .14f, .05f, .62f).q(gl, k * (br - .06f), gu - .28f, z + .22f, .09f, .012f, .26f).q(g, t, gu - .02f, mz, .07f, .03f, lz).balken(g, k * (br - .03f), gu - .17f, z + .12f, k * (br - .03f), gu - .12f, z + .44f, .02f, .03f);
            float[] a = Cockpit.aussen(s, k); d.q(k0, a[0], a[1], a[2] + .014f, a[3] + .024f, a[4] + .024f, .02f).q(g, a[0], a[1] - a[4] / 2 - .02f, a[2] + .02f, .03f, .03f, .03f);
            float bo = br - .1f; d.balken(k0, k * (br + .02f), gu - .02f, zf + .04f, k * bo, da + .015f, zk, .03f, .05f).balken(k0, k * bo, da + .01f, zk, k * bo, da + .01f, zh, .045f, .035f).balken(k0, k * (br + .01f), gu, z - .34f, k * bo, da, z - .4f, .05f, .1f).balken(k0, k * (br + .01f), gu, zh, k * bo, da, zh + .1f, .05f, .1f);
        }
        // Glasdach mit einer Rippe, digitaler Innenspiegel
        d.q(k0, 0, da + .015f, zk, br * 2 - .16f, .03f, .06f).q(k0, 0, da + .02f, (zk + zh) / 2, .07f, .02f, zk - zh).q(k0, 0, da + .02f, z - .42f, br * 1.8f, .02f, .06f).q(k0, Cockpit.SPX * x, da - .065f, zk + .06f, .27f, .075f, .016f).q(k0, Cockpit.SPX * x, da - .02f, zk + .05f, .03f, .06f, .02f);
        // Schalensitze mit Lichtnaht
        for (int k = -1; k <= 1; k += 2) { float px = k * x; if (k < 0) { d.q(w, px, gu - .19f, z - .16f, .42f, .66f, .1f).q(k0, px, gu - .16f, z - .1f, .26f, .54f, .03f).q(w, px, gu + .17f, z - .16f, .22f, .14f, .07f).q(k0, px, gu + .17f, z - .12f, .16f, .09f, .02f); for (int e = -1; e <= 1; e += 2) d.q(w, px + e * .2f, gu - .22f, z - .08f, .07f, .5f, .16f).q(w, px + e * .2f, gu - .47f, z + .16f, .07f, .14f, .44f); d.q(w, px, gu - .52f, z + .14f, .44f, .1f, .48f).q(k0, px, gu - .465f, z + .16f, .3f, .02f, .4f); sockel(d, s, px, gu, z - .1f); } }
        meinSitz(d, s, w, 0); d.q(k0, 0, gu - .3f, zh + .16f, br * 2, .5f, .3f).q(w, 0, gu - .04f, zh + .16f, br * 2, .03f, .32f);
        float[] q = s.haube; if (q != null) { int n = 8; float l = (q[1] - q[0]) / n; for (int i = 0; i < n; i++) { float t = (i + .5f) / n, hy = q[3] + (q[4] - q[3]) * t * t, bb = q[2] * (1 - .1f * t * t); d.q(s.lack, 0, hy - .2f, q[0] + (i + .5f) * l, bb * 2, .4f, l + .004f); for (int k = -1; k <= 1; k += 2) d.q(Bau.heller(s.lack, 1.15f), k * bb * .72f, hy + .02f, q[0] + (i + .5f) * l, bb * .34f, .045f, l + .004f); } d.q(GUMMI, 0, q[3] - .02f, q[0] - .03f, q[2] * 1.9f, .03f, .1f); }
    }

    // ---------------------------------------------------------------- Panzer: Ich stecke in der Kuppel des Turms
    /** Fenster der Kuppel: Mitte und halbe Breite in Grad. Vorn ist es am breitesten. */
    static final float[][] LUKEN = {{0, 38}, {62, 18}, {108, 21}, {156, 21}, {-62, 18}, {-108, 21}, {-156, 21}};
    static final float RING = .46f, UNTEN = -.19f, OBEN = .19f;
    static void panzer(Bau d, Cockpit.Sitz s) {
        float y = s.y, z = s.z, bo = s.boden; int st = 0x3a4030, dk = 0x23281e, me = 0x7c8276;
        // Kranz der Kuppel, unten und oben rundum, dazwischen Pfosten
        int n = 36; for (int i = 0; i < n; i++) { float a = 360f * i / n, b = 360f * (i + 1) / n; ring(d, CREME, y + UNTEN - .06f, z, a, b, RING, .12f, .06f); ring(d, st, y + UNTEN + .008f, z, a, b, RING + .01f, .016f, .12f); ring(d, CREME, y + OBEN + .06f, z, a, b, RING, .12f, .06f); ring(d, st, y + OBEN - .008f, z, a, b, RING + .01f, .016f, .12f); ring(d, CREME2, y + UNTEN - .15f, z, a, b, RING + .1f, .06f, .18f); ring(d, GUMMI, y + OBEN + .02f, z, a, b, RING - .04f, .05f, .03f); }
        for (float[] l : LUKEN) for (int k = -1; k <= 1; k += 2) { float a = l[0] + k * (l[1] + 3), c = MathUtils.sinDeg(a) * RING, e = MathUtils.cosDeg(a) * RING; d.balken(st, c, y + UNTEN, z + e, c, y + OBEN, z + e, .05f, .07f).balken(me, c * .9f, y + OBEN + .05f, z + e * .9f, c * .9f, y + OBEN + .1f, z + e * .9f, .025f, .025f).balken(me, c * .9f, y + UNTEN - .08f, z + e * .9f, c * .9f, y + UNTEN - .04f, z + e * .9f, .025f, .025f); }
        // Klappen zwischen den vorderen Fenstern, Stirnkissen
        d.q(GUMMI, 0, y + OBEN + .075f, z + RING - .06f, .34f, .07f, .05f).q(0xd0a030, .3f, y + OBEN + .07f, z + RING - .13f, .1f, .04f, .01f).q(0xd0a030, -.3f, y + OBEN + .07f, z + RING - .13f, .1f, .04f, .01f);
        // Lukendeckel mit Griff, Scharnier und Leselampe
        d.rohr(CREME, 0, y + .33f, z, .47f, y + .37f, .44f, 24).rohr(CREME2, 0, y + .31f, z, .3f, y + .33f, .34f, 20).balken(0xb03a28, -.1f, y + .29f, z - .06f, .1f, y + .29f, z - .06f, .025f, .025f).q(st, 0, y + .31f, z - .36f, .26f, .05f, .08f);
        // Turmdach und Blech, das vor den Luken sichtbar ist
        int l = s.lack, l2 = Bau.heller(l, 1.12f); d.q(l, 0, y - .34f, z + 1.02f, 2.1f, .1f, .84f).q(l, 0, y - .36f, z + 1.55f, 1.4f, .1f, .3f).q(l, 0, y - .34f, z - 1.2f, 2.1f, .1f, 1.1f).q(l, .84f, y - .34f, z, .5f, .1f, 1.3f).q(l, -.84f, y - .34f, z, .5f, .1f, 1.3f).q(l2, .62f, y - .26f, z + .96f, .34f, .08f, .34f).q(dk, .62f, y - .26f, z + 1.14f, .24f, .05f, .02f).q(l2, -.7f, y - .27f, z + .84f, .5f, .05f, .5f);
        for (int k = -1; k <= 1; k += 2) for (int i = 0; i < 3; i++) d.balken(dk, k * (.86f + i * .06f), y - .27f, z + .9f + i * .1f, k * (.98f + i * .06f), y - .16f, z + 1.04f + i * .1f, .07f, .07f); d.balken(0x111111, -.9f, y - .3f, z - .9f, -.92f, y + 1.2f, z - 1.05f, .015f, .015f);
        // Kampfraum: heller Anstrich, Riffelblech, Drehkranz
        n = 20; for (int i = 0; i < n; i++) { float a = 360f * i / n, b = 360f * (i + 1) / n; ring(d, CREME, (y - .4f + bo) / 2, z, a, b, 1.12f, y - .4f - bo, .05f); ring(d, CREME2, bo + .42f, z, a, b, 1.08f, .09f, .06f); ring(d, me, bo + .5f, z, a, b, 1.07f, .03f, .07f); }
        d.rohr(0x4a4e48, 0, bo - .04f, z, 1.14f, bo, 1.14f, 20); for (int i = -5; i <= 5; i++) for (int k = -5; k <= 5; k++) if (i * i + k * k < 27) d.q(0x5e635b, i * .19f, bo + .004f, z + k * .19f, (i + k & 1) == 0 ? .1f : .025f, .01f, (i + k & 1) == 0 ? .025f : .1f);
        d.q(CREME, 0, y - .395f, z + .8f, 1.7f, .03f, .62f).q(CREME, 0, y - .395f, z - .82f, 1.7f, .03f, .62f);
        // Munition in der Wabe hinter mir, je zwei Sorten
        for (int i = 0; i < 6; i++) for (int k = 0; k < 3; k++) { float px = -.55f + i * .22f, py = bo + .3f + k * .24f, pz = z - .92f; d.rohrX(0x2c3128, px, py, pz, .1f, .04f, false).rohrX(0xb8923a, px, py, pz + .045f, .083f, .03f, false).rohrX(k == 1 ? 0x2a2c30 : 0xd8b050, px, py, pz + .06f, .035f, .02f, false); }
        // Funk links, Sicherungen rechts, Kabel, Löscher, Leuchte
        d.q(0x4c5444, .86f, y - .62f, z + .2f, .2f, .3f, .5f).q(0x4c5444, .84f, y - .95f, z + .2f, .22f, .26f, .5f); for (int i = 0; i < 4; i++) d.q(0x16181a, .75f, y - .54f - i % 2 * .14f, z + .06f + i / 2 * .22f, .02f, .06f, .12f).q(me, .745f, y - .67f, z + .02f + i * .11f, .03f, .035f, .035f);
        d.q(0x565e4e, -.88f, y - .72f, z + .1f, .16f, .4f, .46f); for (int i = 0; i < 8; i++) d.q(i % 3 == 0 ? 0xc03828 : 0xd8d8d0, -.79f, y - .6f - i / 4 * .14f, z - .06f + i % 4 * .1f, .02f, .05f, .025f);
        for (int k = -1; k <= 1; k += 2) d.balken(0x1a1c1e, k * .8f, y - .42f, z + .5f, k * .95f, y - 1.1f, z + .4f, .025f, .025f).balken(0x1a1c1e, k * .74f, y - .42f, z + .46f, k * .98f, y - .9f, z - .3f, .02f, .02f);
        d.rohr(0xc02a20, -.78f, bo + .02f, z - .5f, .07f, bo + .42f, .07f, 10).rohr(0x1a1c1e, -.78f, bo + .42f, z - .5f, .03f, bo + .5f, .03f, 8);
        // Mein Sitz und der des Richtschützen
        d.q(0x3a3428, 0, y - .8f, z - .05f, .4f, .1f, .4f).q(0x3a3428, 0, y - .56f, z - .3f, .38f, .36f, .08f).q(me, 0, (y - .85f + bo) / 2, z - .05f, .08f, y - .85f - bo, .08f).q(0x3a3428, .5f, bo + .4f, z + .3f, .36f, .08f, .36f).q(me, .5f, bo + .2f, z + .3f, .07f, .36f, .07f);
        // Pult unter dem vorderen Fenster
        d.q(st, 0, y - .43f, z + .48f, .66f, .28f, .1f).q(dk, 0, y - .43f, z + .425f, .6f, .23f, .02f).q(me, 0, y - .3f, z + .44f, .7f, .02f, .12f);
        for (int k = -1; k <= 1; k += 2) d.q(st, k * .5f, y - .44f, z + .42f, .24f, .2f, .1f);
    }
    /** Stück eines stehenden Rings um die Hochachse. */
    static void ring(Bau d, int f, float y, float z, float a, float b, float r, float hoch, float dick) {
        float i = r - dick / 2, o = r + dick / 2, u = y - hoch / 2, t = y + hoch / 2, sa = MathUtils.sinDeg(a), ca = MathUtils.cosDeg(a), sb = MathUtils.sinDeg(b), cb = MathUtils.cosDeg(b);
        d.farbe(f).viereck(sb * i, u, z + cb * i, sa * i, u, z + ca * i, sa * i, t, z + ca * i, sb * i, t, z + cb * i).viereck(sa * o, u, z + ca * o, sb * o, u, z + cb * o, sb * o, t, z + cb * o, sa * o, t, z + ca * o);
        d.viereck(sa * i, t, z + ca * i, sa * o, t, z + ca * o, sb * o, t, z + cb * o, sb * i, t, z + cb * i).viereck(sa * o, u, z + ca * o, sa * i, u, z + ca * i, sb * i, u, z + cb * i, sb * o, u, z + cb * o);
    }
}
