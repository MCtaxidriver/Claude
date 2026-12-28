package ch.blockcity.city;

import ch.blockcity.weltraum.Bau;

/**
 * Alle Strassenmöbel an einer einzigen Stelle. Die Stadt, umgefahrene Stücke, Haltestellen, Pärke und das Versteckis holen sie von hier,
 * darum sieht eine Bank überall gleich aus. Lokal zeigt die Vorderseite nach +z, der Boden liegt auf y = 0.
 */
public final class Moebel {
    private Moebel() { }
    public interface Kasten { void q(int rgb, float x, float y, float z, float breit, float hoch, float tief); }
    public static final int HOLZ = 0x9a6436, HOLZ2 = 0x875429, METALL = 0x2e3238, STEIN = 0x8c8378, LAUB = 0x3a8a3e, LAUB2 = 0x2f7535;
    private static final int[] BLUETE = {0xf0503c, 0xf7c23c, 0xe884b8}, KIOSK = {0xd94033, 0x339966, 0x4080d9}, STOFF = {0xe63333, 0x3380e6, 0xf2cc33, 0x33bf80};

    /** @param f Spielart: Blumenfarbe beim Kübel, Farbe von Kiosk und Schirm. */
    public static void baue(Kasten k, int art, int f) {
        switch (art) {
            case Mobiliar.BANK -> { for (int s = -1; s <= 1; s += 2) { k.q(METALL, s * .78f, .3f, 0, .08f, .6f, .46f); k.q(METALL, s * .78f, .86f, -.235f, .08f, .6f, .06f); } for (int i = -1; i <= 1; i++) k.q(i == 0 ? HOLZ2 : HOLZ, 0, .66f, i * .175f, 1.9f, .09f, .15f); for (int i = 0; i < 2; i++) k.q(i == 0 ? HOLZ : HOLZ2, 0, .88f + i * .21f, -.2f, 1.9f, .16f, .06f); }
            case Mobiliar.KUEBEL -> { k.q(STEIN, 0, .36f, 0, 1.02f, .72f, 1.02f); k.q(Bau.heller(STEIN, 1.15f), 0, .75f, 0, 1.16f, .12f, 1.16f); k.q(LAUB2, 0, 1, 0, 1, .42f, 1); k.q(LAUB, 0, 1.24f, 0, .78f, .34f, .78f); int b = BLUETE[(f % 3 + 3) % 3]; for (int i = 0; i < 4; i++) k.q(i % 3 == 0 ? b : Bau.heller(b, 1.2f), (i % 2 - .5f) * .78f, 1.24f + (i == 1 ? .05f : 0), (i / 2 - .5f) * .78f, .26f, .2f, .26f); k.q(b, 0, 1.46f, 0, .28f, .18f, .28f); }
            case Mobiliar.HYDRANT -> { k.q(0xb02018, 0, .08f, 0, .46f, .16f, .46f); k.q(0xd1291f, 0, .46f, 0, .32f, .66f, .32f); k.q(0xb02018, 0, .83f, 0, .38f, .1f, .38f); k.q(0xd1291f, 0, .93f, 0, .22f, .12f, .22f); k.q(0xebe6d9, 0, .6f, 0, .62f, .18f, .18f); k.q(0xebe6d9, 0, .6f, .2f, .18f, .18f, .12f); }
            case Mobiliar.VELO -> { for (int i = -1; i <= 1; i++) { for (int s = -1; s <= 1; s += 2) k.q(0x99a1ab, i * .8f, .42f, s * .45f, .08f, .84f, .08f); k.q(0x99a1ab, i * .8f, .86f, 0, .08f, .08f, .98f); } }
            case Mobiliar.LATERNE -> { k.q(METALL, 0, .25f, 0, .36f, .5f, .36f); k.q(METALL, 0, 3.3f, 0, .2f, 5.8f, .2f); k.q(METALL, 0, 6.17f, 0, .5f, .08f, .5f); k.q(METALL, 0, 6.5f, 0, .9f, .1f, .9f); k.q(METALL, 0, 6.58f, 0, .4f, .08f, .4f); }
            case Mobiliar.AMPEL -> { k.q(0x40454d, 0, 2.6f, 0, .25f, 5.2f, .25f); k.q(0x141416, 0, 4.8f, .45f, .5f, 1.3f, .5f); k.q(0x3a1614, 0, 5.2f, .69f, .3f, .3f, .08f); k.q(0x16301a, 0, 4.5f, .69f, .3f, .3f, .08f); }
            case Mobiliar.KIOSK -> { int c = KIOSK[(f % 3 + 3) % 3]; k.q(c, 0, 1.2f, 0, 2.6f, 2.4f, 2); k.q(0xf2f2e6, 0, 2.55f, -.1f, 3, .26f, 2.4f); for (int i = 0; i < 6; i++) k.q(i % 2 == 0 ? c : 0xf4f0e4, -1.25f + i * .5f, 2.28f, 1.3f, .5f, .14f, .62f); k.q(0x26334d, 0, 1.5f, 1.02f, 1.8f, .9f, .08f); k.q(HOLZ, 0, .95f, 1.12f, 2.2f, .1f, .35f); }
            case Mobiliar.SCHIRM -> { int c = STOFF[(f % 4 + 4) % 4]; k.q(0xd9d9d9, 0, 1.4f, 0, .14f, 2.8f, .14f); k.q(0xf4f0e4, 0, 2.79f, 0, 3.2f, .3f, 3.2f); k.q(c, 0, 2.87f, 0, 3.26f, .17f, 3.26f); k.q(Bau.heller(c, 1.12f), 0, 3.03f, 0, 1.8f, .18f, 1.8f); }
            default -> { }
        }
    }
    /** Die Farben aller Container, am Hafen, auf dem Schiff, auf der Bahn und im Gewerbegebiet. */
    public static final int[] CONTAINER = {0xc03a2c, 0x2a5ab0, 0x3a8c4e, 0xe08a1c, 0xd8d6cc, 0xe0c233, 0x7a4c34};
    public static final int SUED = 1, NORD = 2, TUER = 4, ENDE = 8, DECKEL = 16, ALLE = 31;
    /** Container, lang in X, Unterkante auf 0. seiten sagt, welche Seiten man sieht. Im Stapel zeichne ich nur diese mit Rillen, Rahmen, Türen und Schild. */
    public static void container(Kasten k, int f, float l, float b, float h, int seiten) {
        int d = Bau.heller(f, .8f), r = Bau.heller(f, 1.12f); k.q(f, 0, h / 2, 0, l - .1f, h - .1f, b - .1f); float t = b / 2.9f;
        for (int s = -1; s <= 1; s += 2) {
            if ((seiten & (s > 0 ? SUED : NORD)) != 0) { for (float x = -l / 2 + .7f; x < l / 2 - .5f; x += .8f) k.q(d, x, h / 2, s * (b / 2 - .02f), .34f, h - .5f, .06f); for (int e = -1; e <= 1; e += 2) { k.q(r, 0, h / 2 + e * (h / 2 - .1f), s * (b / 2 - .08f), l, .2f, .18f); k.q(r, e * (l / 2 - .1f), h / 2, s * (b / 2 - .1f), .22f, h, .22f); } k.q(0xf0f0ea, -s * l * .123f, h * .62f, s * (b / 2 + .02f), l * .28f, h * .25f, .05f); }
            if ((seiten & (s > 0 ? TUER : ENDE)) != 0) for (int e = -1; e <= 1; e += 2) { k.q(r, s * (l / 2 - .08f), h / 2 + e * (h / 2 - .1f), 0, .18f, .2f, b); k.q(r, s * (l / 2 - .1f), h / 2, e * (b / 2 - .1f), .22f, h, .22f); if (s > 0) { k.q(d, l / 2, h / 2, e * .68f * t, .06f, h - .5f, 1.2f * t); for (int g = 0; g < 2; g++) k.q(0xd8dade, l / 2 + .05f, h / 2, e * (.4f + g * .6f) * t, .06f, h - .5f, .07f); } }
        }
        if ((seiten & DECKEL) != 0) { for (float x = -l / 2 + .7f; x < l / 2 - .5f; x += .8f) k.q(r, x, h - .05f, 0, .34f, .06f, b - .5f); for (int s = -1; s <= 1; s += 2) k.q(r, 0, h - .1f, s * (b / 2 - .08f), l, .2f, .18f); }
    }
    /** So hoch über dem Boden dreht sich das Feuer im Leuchtturm. */
    public static final float FEUER = 31.3f;
    /** Der Leuchtturm, überall derselbe: weisses Wärterhaus, darauf der schlanke Turm mit Galerie und Laterne. Tür im Westen. */
    public static void leuchtturm(Kasten k) {
        int weiss = 0xf2efe6, rot = 0xd13a2e, dunkel = 0x33383f, glas = 0xaad8f0; k.q(0x8c8378, 0, .15f, 0, 13, .3f, 13); k.q(weiss, 0, 2.6f, 0, 12, 5.2f, 12); k.q(rot, 0, 5.35f, 0, 12.8f, .5f, 12.8f); k.q(rot, 0, 5.8f, 0, 10, .5f, 10);
        for (int i = 0; i < 6; i++) { float b = 7.2f - i * .42f; k.q(i % 2 == 0 ? weiss : rot, 0, 7.9f + i * 3.7f, 0, b, 3.72f, b); if (i % 2 == 0) for (int s = -1; s <= 1; s += 2) { k.q(dunkel, s * (b / 2 + .02f), 8.2f + i * 3.7f, 0, .1f, 1.3f, .8f); k.q(dunkel, 0, 8.2f + i * 3.7f, s * (b / 2 + .02f), .8f, 1.3f, .1f); } }
        k.q(dunkel, 0, 28.4f, 0, 7.8f, .5f, 7.8f); for (int s = -1; s <= 1; s += 2) { k.q(dunkel, s * 3.75f, 29.6f, 0, .1f, .1f, 7.6f); k.q(dunkel, 0, 29.6f, s * 3.75f, 7.6f, .1f, .1f); for (int i = -2; i <= 2; i++) { k.q(dunkel, s * 3.75f, 29.1f, i * 1.87f, .1f, 1, .1f); k.q(dunkel, i * 1.87f, 29.1f, s * 3.75f, .1f, 1, .1f); } for (int e = -1; e <= 1; e += 2) k.q(dunkel, s * 1.95f, 30.6f, e * 1.95f, .22f, 3.9f, .22f); }
        k.q(weiss, 0, 29, 0, 3.9f, .8f, 3.9f); k.q(glas, 0, 31, 0, 3.7f, 3.2f, 3.7f); k.q(rot, 0, 32.8f, 0, 5, .5f, 5); k.q(rot, 0, 33.3f, 0, 3.6f, .6f, 3.6f); k.q(rot, 0, 33.9f, 0, 2.2f, .7f, 2.2f); k.q(dunkel, 0, 34.8f, 0, .3f, 1.4f, .3f); k.q(dunkel, -6, 2, 0, .4f, 4, 2.5f);
    }
    /** Einzelnes Stück in ein Modell setzen, zum Beispiel eine Bank an einer Haltestelle. */
    public static void baue(Bau b, int art, int f, float x, float y, float z, float grad) { float s = com.badlogic.gdx.math.MathUtils.sinDeg(grad), c = com.badlogic.gdx.math.MathUtils.cosDeg(grad); boolean quer = Math.abs(s) > .7f; baue((rgb, px, py, pz, w, h, d) -> b.q(rgb, x + px * c + pz * s, y + py, z - px * s + pz * c, quer ? d : w, h, quer ? w : d), art, f); }
    public static void bank(Bau b, float x, float y, float z, float grad) { baue(b, Mobiliar.BANK, 0, x, y, z, grad); }
}
